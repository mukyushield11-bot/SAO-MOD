package com.example.saomod.ability;

import com.example.saomod.SaoMod;
import com.example.saomod.item.GunItem;
import com.example.saomod.network.ModNetwork;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * fix474: gun movement set -- sliding / fixed crouch / prone /
 * dual-pistol big jump + blink.
 *
 * <p>Sprint + sneak (Shift) used to always roll (RollManager).
 * Now the held weapon picks the move, decided client-side for
 * responsiveness and re-validated here:
 * <ul>
 *   <li>gun in hand (not a light blade, not dual pistols):
 *       <b>sliding</b> -- feet-first ground slide, gun stays
 *       usable, no i-frames. Shift still held at the end chains
 *       into a dash; releasing it stops standing.</li>
 *   <li>dual pistols: <b>big jump</b> with a 1.5 s grace window
 *       (slow hang, mint gauge on the client). A fresh direction
 *       key press inside the window <b>blinks</b> up to
 *       {@value #BLINK_DISTANCE} blocks that way; no press means
 *       falling where you jumped.</li>
 *   <li>light blade / anything else: the existing roll.</li>
 * </ul>
 *
 * <p>Standing still, sneak toggles stance instead of needing to
 * be held: stand -&gt; fixed crouch -&gt; prone -&gt; stand.
 * Jump (Space) in crouch / prone stands up at once. Stances use
 * {@link Player#setForcedPose} (CROUCHING / SWIMMING), so the
 * hitbox, eye height and the pose other players see all follow;
 * the client masks the sneak input so crouch speed / edge
 * protection apply while the stance is fixed, and prone crawls
 * slower still. Prone counts as crouching for the bullet circle
 * (GunItem), so a prone sniper is the steady state.
 *
 * <p>Body animation (butt-first slide pose, prone crawl, jump
 * pose) is Arc Strike's side, like the roll flip: SAO supplies
 * the movement, hitbox/eye pose and a visual packet per move so
 * other clients (and Arc, via pose/velocity) can read the state.
 * Without Arc, RollClient tilts the body as a fallback.
 *
 * <p>Numbers are placeholders, quality-first pass: slide
 * {@value #SLIDE_DURATION_TICKS} ticks travelling about 18 blocks
 * decelerating (fix509, user request for a bigger slide; Arc
 * Strike matches its slide演出 to the same 32 ticks), blink
 * grace {@value #BLINK_GRACE_TICKS} ticks.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class MovementManager {

    // ---- shared action cooldown (roll / slide / jump) ----
    private static final Map<UUID, Long> COOLDOWN_END =
            new ConcurrentHashMap<>();

    public static boolean onCooldown(UUID id, long now) {
        return now < COOLDOWN_END.getOrDefault(id, 0L);
    }

    public static void markCooldown(UUID id, long endTick) {
        COOLDOWN_END.put(id, endTick);
    }

    // ---- sliding ----
    public static final int SLIDE_DURATION_TICKS = 32;
    public static final int SLIDE_COOLDOWN_TICKS = 38;
    public static final double SLIDE_START_SPEED = 0.76;
    public static final double SLIDE_END_SPEED = 0.17;
    /** Weak steering while sliding (rad/tick, ~half the roll). */
    public static final double SLIDE_STEER_RAD_PER_TICK = 0.045;

    /** Slide speed at {@code elapsed} ticks: fast entry, long
     *  decelerating tail so the exit state (dash or stop) reads. */
    public static double slideSpeedAt(double elapsed) {
        double t = Math.max(0.0, Math.min(1.0,
                elapsed / SLIDE_DURATION_TICKS));
        double eased = t * t;
        return SLIDE_START_SPEED
                + (SLIDE_END_SPEED - SLIDE_START_SPEED) * eased;
    }

    // ---- dual-pistol big jump + blink ----
    public static final int BLINK_GRACE_TICKS = 30; // 1.5 s
    public static final int JUMP_COOLDOWN_TICKS = 40;
    public static final double JUMP_VELOCITY_Y = 0.72;
    /** Slow-hang fall cap during the grace window, so the full
     *  1.5 s is usable before touching down. */
    public static final double GRACE_MAX_FALL = -0.07;
    public static final double BLINK_DISTANCE = 6.0;

    /** Minimum horizontal speed to accept slide / jump (sprint
     *  gate, same as RollManager: sneak may already have
     *  cancelled the sprint flag when the packet arrives). */
    private static final double MIN_SPEED = 0.24;

    /** Client -> server actions (ModNetwork.MovementPacket). */
    public enum Action {
        SLIDE, SLIDE_STEER, SLIDE_END, DUAL_JUMP, BLINK,
        STANCE_CROUCH, STANCE_PRONE, STANCE_STAND
    }

    /** Server -> clients visual modes (MovementVisualPacket). */
    public enum Visual {
        SLIDE, DUAL_JUMP, BLINK, CROUCH, PRONE, STAND
    }

    public enum Stance { NONE, CROUCH, PRONE }

    private static final class State {
        Stance stance = Stance.NONE;
        long slideStart = Long.MIN_VALUE / 2;
        double slideDirX;
        double slideDirZ;
        long lastSteerTick = Long.MIN_VALUE / 2;
        boolean slideEnded;
        long jumpStart = Long.MIN_VALUE / 2;
        boolean blinkUsed;
    }

    private static final Map<UUID, State> STATES =
            new ConcurrentHashMap<>();

    private MovementManager() {}

    private static State state(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(),
                id -> new State());
    }

    /** A real gun as the main weapon (light blades roll
     *  instead; dual pistols jump instead -- both checked by
     *  callers). Main hand decides, so sword + offhand pistol
     *  still rolls; empty main + offhand pistol slides. */
    public static boolean gunHeld(Player player) {
        if (GunItem.isLightblade(player.getMainHandItem())) {
            return false;
        }
        return isGun(player.getMainHandItem())
                || (player.getMainHandItem().isEmpty()
                        && isGun(player.getOffhandItem()));
    }

    private static boolean isGun(net.minecraft.world.item.ItemStack stack) {
        return stack.getItem() instanceof GunItem gun
                && gun.gunClass() != GunItem.GunClass.LIGHTBLADE;
    }

    /** Prone (forced SWIMMING pose on land) counts as crouching
     *  for gun steadiness. Actual swimming does not. */
    public static boolean proneSteady(Player player) {
        return player.hasPose(Pose.SWIMMING) && player.onGround()
                && !player.isInWater();
    }

    private static boolean invalid(Player player) {
        return !player.isAlive() || player.isSpectator()
                || player.isSleeping() || player.isPassenger()
                || player.isInWater() || player.isInLava()
                || player.getAbilities().flying
                || player.isFallFlying();
    }

    /** ModNetwork.MovementPacket entry point. */
    public static void handle(ServerPlayer player, Action action,
                              double dirX, double dirZ, boolean flag) {
        if (action == Action.STANCE_STAND) {
            setStance(player, Stance.NONE);
            return;
        }
        if (invalid(player)) {
            return;
        }
        switch (action) {
            case SLIDE -> startSlide(player, dirX, dirZ);
            case SLIDE_STEER -> steerSlide(player, dirX, dirZ);
            case SLIDE_END -> endSlide(player, flag);
            case DUAL_JUMP -> startJump(player);
            case BLINK -> blink(player, dirX, dirZ);
            case STANCE_CROUCH -> setStance(player, Stance.CROUCH);
            case STANCE_PRONE -> setStance(player, Stance.PRONE);
            case STANCE_STAND -> { /* handled above */ }
        }
    }

    private static double[] normalize(double dirX, double dirZ) {
        if (!Double.isFinite(dirX) || !Double.isFinite(dirZ)) {
            return null;
        }
        double len = Math.hypot(dirX, dirZ);
        if (len < 0.5 || len > 1.5) {
            return null;
        }
        return new double[] {dirX / len, dirZ / len};
    }

    private static boolean sprintGate(ServerPlayer player) {
        var velocity = player.getDeltaMovement();
        double speed = Math.hypot(velocity.x, velocity.z);
        return speed >= MIN_SPEED
                && (player.onGround() || player.fallDistance <= 1.0F);
    }

    private static void startSlide(ServerPlayer player,
                                   double dirX, double dirZ) {
        double[] dir = normalize(dirX, dirZ);
        long now = player.level().getGameTime();
        State state = state(player);
        if (dir == null || !gunHeld(player)
                || GunItem.isDualPistols(player)
                || onCooldown(player.getUUID(), now)
                || now - state.slideStart < SLIDE_DURATION_TICKS
                || !sprintGate(player)) {
            return;
        }
        markCooldown(player.getUUID(), now + SLIDE_COOLDOWN_TICKS);
        state.stance = Stance.NONE;
        state.slideStart = now;
        state.slideDirX = dir[0];
        state.slideDirZ = dir[1];
        state.slideEnded = false;
        var velocity = player.getDeltaMovement();
        player.setDeltaMovement(dir[0] * SLIDE_START_SPEED,
                Math.max(velocity.y, 0.02),
                dir[1] * SLIDE_START_SPEED);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        player.setSprinting(true);
        player.causeFoodExhaustion(0.08F);
        applyPose(player);
        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CLOUD,
                    player.getX(), player.getY() + 0.12,
                    player.getZ(), 12, 0.4, 0.08, 0.4, 0.02);
            level.playSound(null, player.getX(), player.getY(),
                    player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.PLAYERS, 0.5F, 0.55F);
        }
        broadcast(player, Visual.SLIDE, SLIDE_DURATION_TICKS);
    }

    private static void steerSlide(ServerPlayer player,
                                   double dirX, double dirZ) {
        double[] dir = normalize(dirX, dirZ);
        State state = STATES.get(player.getUUID());
        long now = player.level().getGameTime();
        if (dir == null || state == null
                || now - state.slideStart >= SLIDE_DURATION_TICKS
                || now == state.lastSteerTick) {
            return;
        }
        state.lastSteerTick = now;
        double cross = state.slideDirX * dir[1]
                - state.slideDirZ * dir[0];
        double dot = state.slideDirX * dir[0]
                + state.slideDirZ * dir[1];
        double turn = Math.atan2(cross, dot);
        turn = Math.max(-SLIDE_STEER_RAD_PER_TICK,
                Math.min(SLIDE_STEER_RAD_PER_TICK, turn));
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        double nx = state.slideDirX * cos - state.slideDirZ * sin;
        double nz = state.slideDirX * sin + state.slideDirZ * cos;
        state.slideDirX = nx;
        state.slideDirZ = nz;
    }

    /** Slide exit: Shift held = dash on, released = stop standing. */
    private static void endSlide(ServerPlayer player, boolean dash) {
        State state = STATES.get(player.getUUID());
        long now = player.level().getGameTime();
        if (state == null || state.slideEnded
                || now - state.slideStart < SLIDE_DURATION_TICKS - 4
                || now - state.slideStart > SLIDE_DURATION_TICKS + 6) {
            return;
        }
        state.slideEnded = true;
        var velocity = player.getDeltaMovement();
        if (dash) {
            player.setDeltaMovement(state.slideDirX * 0.42,
                    velocity.y, state.slideDirZ * 0.42);
            player.setSprinting(true);
        } else {
            player.setDeltaMovement(velocity.x * 0.25,
                    velocity.y, velocity.z * 0.25);
            player.setSprinting(false);
        }
        player.hurtMarked = true;
        applyPose(player);
    }

    private static void startJump(ServerPlayer player) {
        long now = player.level().getGameTime();
        State state = state(player);
        if (!GunItem.isDualPistols(player)
                || onCooldown(player.getUUID(), now)
                || !sprintGate(player)) {
            return;
        }
        markCooldown(player.getUUID(), now + JUMP_COOLDOWN_TICKS);
        state.stance = Stance.NONE;
        state.jumpStart = now;
        state.blinkUsed = false;
        var velocity = player.getDeltaMovement();
        player.setDeltaMovement(velocity.x * 0.35, JUMP_VELOCITY_Y,
                velocity.z * 0.35);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        player.causeFoodExhaustion(0.1F);
        applyPose(player);
        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CLOUD,
                    player.getX(), player.getY() + 0.1,
                    player.getZ(), 14, 0.35, 0.05, 0.35, 0.03);
            level.playSound(null, player.getX(), player.getY(),
                    player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.PLAYERS, 0.6F, 1.1F);
        }
        broadcast(player, Visual.DUAL_JUMP, BLINK_GRACE_TICKS);
    }

    private static void blink(ServerPlayer player,
                              double dirX, double dirZ) {
        double[] dir = normalize(dirX, dirZ);
        State state = STATES.get(player.getUUID());
        long now = player.level().getGameTime();
        if (dir == null || state == null || state.blinkUsed
                || now - state.jumpStart > BLINK_GRACE_TICKS
                || now < state.jumpStart) {
            return;
        }
        state.blinkUsed = true;
        Vec3 from = player.position();
        Vec3 dest = blinkDestination(player, dir[0], dir[1]);
        if (player.level() instanceof ServerLevel level) {
            // Mint trail from origin to destination (gauge colour).
            for (int i = 0; i <= 12; i++) {
                double t = i / 12.0;
                level.sendParticles(ParticleTypes.END_ROD,
                        from.x + (dest.x - from.x) * t,
                        from.y + 0.9 + (dest.y - from.y) * t,
                        from.z + (dest.z - from.z) * t,
                        1, 0.05, 0.25, 0.05, 0.0);
            }
            level.playSound(null, from.x, from.y, from.z,
                    SoundEvents.ENDERMAN_TELEPORT,
                    SoundSource.PLAYERS, 0.45F, 1.5F);
            level.playSound(null, dest.x, dest.y, dest.z,
                    SoundEvents.ENDERMAN_TELEPORT,
                    SoundSource.PLAYERS, 0.45F, 1.7F);
        }
        player.connection.teleport(dest.x, dest.y, dest.z,
                player.getYRot(), player.getXRot());
        player.setDeltaMovement(dir[0] * 0.25,
                Math.max(player.getDeltaMovement().y, 0.05),
                dir[1] * 0.25);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        broadcast(player, Visual.BLINK, 0);
    }

    /** Furthest collision-free point up to BLINK_DISTANCE along
     *  the direction (stepped, so walls stop the blink instead
     *  of being passed through). Shared shape with the client
     *  prediction in RollClient. */
    public static Vec3 blinkDestination(Player player,
                                        double dirX, double dirZ) {
        Level level = player.level();
        AABB box = player.getBoundingBox();
        Vec3 pos = player.position();
        double best = 0.0;
        for (double d = 0.25; d <= BLINK_DISTANCE; d += 0.25) {
            AABB moved = box.move(dirX * d, 0.0, dirZ * d);
            if (!level.noCollision(player, moved)) {
                break;
            }
            best = d;
        }
        return new Vec3(pos.x + dirX * best, pos.y,
                pos.z + dirZ * best);
    }

    private static void setStance(ServerPlayer player, Stance stance) {
        State state = state(player);
        if (stance != Stance.NONE
                && (invalid(player) || !player.onGround())) {
            return;
        }
        // 1.6.91 (#5): Restrict prone stance to gun-equipped players only.
        if (stance == Stance.PRONE && !gunHeld(player)) {
            return;
        }
        if (state.stance == stance) {
            return;
        }
        // Standing up into a ceiling: stay prone / crouched
        // instead of suffocating (vanilla crawl rule).
        if (stance == Stance.NONE && state.stance == Stance.PRONE
                && !player.level().noCollision(player,
                        player.getDimensions(Pose.STANDING)
                                .makeBoundingBox(player.position()))) {
            return;
        }
        state.stance = stance;
        if (stance != Stance.NONE) {
            player.setSprinting(false);
        }
        applyPose(player);
        broadcast(player, switch (stance) {
            case CROUCH -> Visual.CROUCH;
            case PRONE -> Visual.PRONE;
            case NONE -> Visual.STAND;
        }, 0);
    }

    /** Forced pose from the live state: slide / prone are low
     *  (SWIMMING dimensions), fixed crouch is CROUCHING. */
    private static void applyPose(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        long now = player.level().getGameTime();
        Pose forced = null;
        if (state != null) {
            if (now - state.slideStart < SLIDE_DURATION_TICKS
                    && !state.slideEnded) {
                forced = Pose.SWIMMING;
            } else if (state.stance == Stance.PRONE) {
                forced = Pose.SWIMMING;
            } else if (state.stance == Stance.CROUCH) {
                forced = Pose.CROUCHING;
            }
        }
        player.setForcedPose(forced);
        if (forced != null) {
            player.setPose(forced);
        }
        if (forced == Pose.SWIMMING && !player.isInWater()) {
            player.setSwimming(true);
        } else if (!player.isInWater()) {
            player.setSwimming(false);
        }
    }

    private static void broadcast(ServerPlayer player, Visual visual,
                                  int durationTicks) {
        ModNetwork.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF
                        .with(() -> player),
                new ModNetwork.MovementVisualPacket(player.getId(),
                        visual.ordinal(), durationTicks));
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        State state = STATES.get(player.getUUID());
        if (state == null) {
            return;
        }
        long now = player.level().getGameTime();
        boolean sliding = now - state.slideStart
                < SLIDE_DURATION_TICKS && !state.slideEnded;
        boolean jumping = now - state.jumpStart <= BLINK_GRACE_TICKS
                && !state.blinkUsed;
        if (invalid(player)) {
            if (state.stance != Stance.NONE || sliding) {
                state.stance = Stance.NONE;
                state.slideEnded = true;
                player.setForcedPose(null);
                player.setSwimming(false);
            }
            return;
        }
        if (sliding) {
            double speed = slideSpeedAt(now - state.slideStart);
            var velocity = player.getDeltaMovement();
            player.setDeltaMovement(state.slideDirX * speed,
                    player.onGround()
                            ? Math.max(velocity.y, 0.02) : velocity.y,
                    state.slideDirZ * speed);
            player.fallDistance = 0.0F;
            if (player.level() instanceof ServerLevel level
                    && (now - state.slideStart) % 2 == 0) {
                level.sendParticles(ParticleTypes.CLOUD,
                        player.getX() - state.slideDirX * 0.5,
                        player.getY() + 0.1,
                        player.getZ() - state.slideDirZ * 0.5,
                        3, 0.25, 0.06, 0.25, 0.015);
            }
        } else if (now - state.slideStart
                == SLIDE_DURATION_TICKS + 6 && !state.slideEnded) {
            // No exit packet arrived (it normally lands within a
            // tick or two of the client-side end): stop standing.
            state.slideEnded = true;
            var velocity = player.getDeltaMovement();
            player.setDeltaMovement(velocity.x * 0.25, velocity.y,
                    velocity.z * 0.25);
            player.setSprinting(false);
        }
        if (jumping && now > state.jumpStart) {
            // Hang: bleed horizontal speed, cap the fall, so the
            // whole grace window is usable and no-input falls in
            // place. Client mirrors this; no hurtMarked, so this
            // never fights client prediction.
            var velocity = player.getDeltaMovement();
            player.setDeltaMovement(velocity.x * 0.8,
                    Math.max(velocity.y, GRACE_MAX_FALL),
                    velocity.z * 0.8);
            player.fallDistance = 0.0F;
        }
        // Falling out of a stance (walked off a ledge prone /
        // crouched) stands the player back up.
        if (state.stance != Stance.NONE && !player.onGround()
                && player.fallDistance > 1.5F) {
            state.stance = Stance.NONE;
            broadcast(player, Visual.STAND, 0);
        }
        applyPose(player);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        STATES.remove(event.getEntity().getUUID());
        COOLDOWN_END.remove(event.getEntity().getUUID());
        event.getEntity().setForcedPose(null);
    }
}
