package com.example.saomod.ability;

import com.example.saomod.SaoMod;
import com.example.saomod.network.ModNetwork;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * fix358: ローリング -- press sneak (Shift) while sprinting to
 * roll forward. The client detects the sneak press edge while
 * sprinting, applies the dash locally for responsiveness and
 * reports the movement direction; the server re-validates speed /
 * ground / cooldown, applies the same dash, grants brief
 * dodge i-frames against attacks, and broadcasts the body
 * somersault visual (reusing the Starburst vertical-spin packet).
 *
 * <p>fix382: もっとくるりんで移動できる感じ -- the roll speed is
 * now sustained for the whole flip (a speed profile re-applied
 * every tick instead of one dash impulse that friction eats, so
 * the body keeps travelling while it turns over and exits still
 * moving), and WASD during the roll steers the travel direction
 * (the client sends RollPacket again as a steering update; the
 * server caps the turn rate). Duration stays
 * {@value #DURATION_TICKS} ticks to stay in sync with Arc
 * Strike's own roll flip (1.6.23).
 *
 * <p>fix457: ローリングはもっと飛距離がほしい、空中回転は
 * ゆっくり -- duration 14 -> 20 ticks to match Arc Strike
 * 1.6.52's slower 20-tick flip, and the speed profile is raised
 * (0.66/0.36 -> 0.72/0.42 blocks/tick) so a full roll travels
 * about 10.6 blocks instead of about 6.6. I-frames scale with
 * the longer roll (12 -> 18) and the cooldown keeps its
 * 6-tick gap after the roll ends (20 -> 26 from roll start);
 * steering per tick drops 0.12 -> 0.09 rad so the total curve
 * over the longer roll stays about a right angle.
 *
 * <p>Numbers are placeholders: {@value #DURATION_TICKS}-tick roll,
 * {@value #IFRAME_TICKS} ticks of attack i-frames,
 * {@value #COOLDOWN_TICKS}-tick cooldown from roll start.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class RollManager {

    public static final int DURATION_TICKS = 20;
    public static final int IFRAME_TICKS = 18;
    public static final int COOLDOWN_TICKS = 26;
    /** fix382: sustained roll speed profile (blocks/tick):
     *  fast entry, still moving at the exit so the roll chains
     *  back into the sprint instead of stalling. */
    public static final double START_SPEED = 0.72;
    public static final double END_SPEED = 0.42;
    /** fix382/fix457: max steering turn per tick (radians,
     *  ~5 degrees over the 20-tick roll, so a full roll can
     *  still curve up to about a right angle). */
    public static final double STEER_RAD_PER_TICK = 0.09;

    /** Roll speed at {@code elapsed} ticks into the roll. */
    public static double speedAt(double elapsed) {
        double t = Math.max(0.0, Math.min(1.0,
                elapsed / DURATION_TICKS));
        // Slight ease-out: most of the speed is kept through the
        // middle of the flip, where the body is upside down.
        double eased = 1.0 - (1.0 - t) * (1.0 - t);
        return START_SPEED + (END_SPEED - START_SPEED) * eased;
    }
    /** Minimum horizontal speed to accept a roll (sprint gate;
     *  sneak may already have cancelled the sprint flag by the
     *  time the packet arrives, so speed is the server check). */
    private static final double MIN_SPEED = 0.24;

    private static final Map<UUID, Long> IFRAME_END =
            new ConcurrentHashMap<>();
    private static final Map<UUID, Long> COOLDOWN_END =
            new ConcurrentHashMap<>();

    /** fix382: live roll state (server mirror of the client's
     *  sustained velocity + steering). */
    private static final class RollState {
        long startTick;
        double dirX;
        double dirZ;
        long lastSteerTick = Long.MIN_VALUE / 2;
    }

    private static final Map<UUID, RollState> ROLLING =
            new ConcurrentHashMap<>();

    private RollManager() {}

    /** ModNetwork.RollPacket: client pressed sneak while sprinting. */
    public static void handleRoll(ServerPlayer player, double dirX,
                                  double dirZ) {
        if (!player.isAlive() || player.isSpectator()
                || player.isSleeping() || player.isPassenger()
                || player.isInWater() || player.isInLava()
                || player.getAbilities().flying
                || player.isFallFlying()) {
            return;
        }
        if (!Double.isFinite(dirX) || !Double.isFinite(dirZ)) {
            return;
        }
        double len = Math.hypot(dirX, dirZ);
        if (len < 0.5 || len > 1.5) {
            return;
        }
        dirX /= len;
        dirZ /= len;
        long now = player.level().getGameTime();
        // fix382: a RollPacket during a live roll is a steering
        // update (WASD curving the travel direction), not a new
        // roll. Cap the turn rate and accept at most one per tick.
        RollState live = ROLLING.get(player.getUUID());
        if (live != null && now - live.startTick < DURATION_TICKS) {
            if (now != live.lastSteerTick) {
                live.lastSteerTick = now;
                double cross = live.dirX * dirZ - live.dirZ * dirX;
                double dot = live.dirX * dirX + live.dirZ * dirZ;
                double turn = Math.atan2(cross, dot);
                turn = Math.max(-STEER_RAD_PER_TICK,
                        Math.min(STEER_RAD_PER_TICK, turn));
                double cos = Math.cos(turn);
                double sin = Math.sin(turn);
                double nx = live.dirX * cos - live.dirZ * sin;
                double nz = live.dirX * sin + live.dirZ * cos;
                live.dirX = nx;
                live.dirZ = nz;
            }
            return;
        }
        // fix474: shared with slide / dual jump, so moves cannot
        // be chained past each other's cooldown.
        if (now < COOLDOWN_END.getOrDefault(player.getUUID(), 0L)
                || MovementManager.onCooldown(player.getUUID(), now)) {
            return;
        }
        var velocity = player.getDeltaMovement();
        double speed = Math.hypot(velocity.x, velocity.z);
        // On the ground (or just leaving it) at sprint speed.
        if (speed < MIN_SPEED
                || (!player.onGround() && player.fallDistance > 1.0F)) {
            return;
        }
        COOLDOWN_END.put(player.getUUID(), now + COOLDOWN_TICKS);
        MovementManager.markCooldown(player.getUUID(),
                now + COOLDOWN_TICKS);
        IFRAME_END.put(player.getUUID(), now + IFRAME_TICKS);
        RollState state = new RollState();
        state.startTick = now;
        state.dirX = dirX;
        state.dirZ = dirZ;
        ROLLING.put(player.getUUID(), state);
        player.setDeltaMovement(dirX * START_SPEED,
                Math.max(velocity.y, 0.05), dirZ * START_SPEED);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        player.setSprinting(true);
        player.causeFoodExhaustion(0.08F);
        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CLOUD,
                    player.getX(), player.getY() + 0.15,
                    player.getZ(), 10, 0.35, 0.1, 0.35, 0.02);
            level.playSound(null, player.getX(), player.getY(),
                    player.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.PLAYERS, 0.55F, 0.7F);
        }
        // Body somersault for trackers (fix298 vertical spin).
        // Self is excluded: the client starts its own visual only
        // when Arc Strike (which plays its own roll flip) is absent.
        ModNetwork.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY.with(() -> player),
                new ModNetwork.StarburstSpinPacket(player.getId(),
                        DURATION_TICKS, true));
    }

    /** Dodge i-frames: attacks (melee / projectile / explosion from
     *  an entity) miss during the roll. Fall / fire / drowning /
     *  void still apply. */
    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        long now = player.level().getGameTime();
        Long end = IFRAME_END.get(player.getUUID());
        if (end == null || now >= end) {
            return;
        }
        DamageSource source = event.getSource();
        if (source.getEntity() != null
                || source.getDirectEntity() != null) {
            event.setCanceled(true);
        }
    }

    /** fix382: keep the server-side velocity on the roll profile
     *  for the whole flip (the client does the same locally; no
     *  hurtMarked here, so this never fights client prediction). */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        RollState state = ROLLING.get(player.getUUID());
        if (state == null) {
            return;
        }
        long now = player.level().getGameTime();
        long elapsed = now - state.startTick;
        if (elapsed >= DURATION_TICKS || !player.isAlive()
                || player.isPassenger() || player.isInWater()) {
            ROLLING.remove(player.getUUID());
            return;
        }
        double speed = speedAt(elapsed);
        var velocity = player.getDeltaMovement();
        player.setDeltaMovement(state.dirX * speed,
                player.onGround() ? Math.max(velocity.y, 0.02)
                        : velocity.y,
                state.dirZ * speed);
        player.fallDistance = 0.0F;
        if (player.level() instanceof ServerLevel level
                && elapsed % 2 == 0) {
            level.sendParticles(ParticleTypes.CLOUD,
                    player.getX(), player.getY() + 0.12,
                    player.getZ(), 3, 0.3, 0.08, 0.3, 0.015);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        IFRAME_END.remove(event.getEntity().getUUID());
        COOLDOWN_END.remove(event.getEntity().getUUID());
        ROLLING.remove(event.getEntity().getUUID());
    }
}
