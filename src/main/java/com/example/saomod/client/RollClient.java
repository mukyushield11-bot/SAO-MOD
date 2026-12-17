package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.ability.MovementManager;
import com.example.saomod.ability.RollManager;
import com.example.saomod.item.GunItem;
import com.example.saomod.network.ModNetwork;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/**
 * fix358: ローリング input -- press sneak (Shift) while sprinting.
 * Sneak normally cancels sprint and slows movement, so the press
 * edge is detected against the previous tick's sprint state, the
 * dash is applied locally at once (server re-validates, see
 * RollManager), and during the roll the sneak input is masked so
 * the roll is not slowed. Arc Strike plays its own roll flip +
 * camera dip when present, so the SAO-side visual (body spin +
 * camera dip) only runs without it; other players always see
 * the body spin from the server broadcast.
 *
 * <p>fix382: もっとくるりんで移動できる感じ -- velocity is
 * re-applied on RollManager's speed profile every tick of the
 * flip (no friction stall mid-roll, exits still moving), WASD
 * steers the travel direction while tumbling (turn capped per
 * tick, mirrored to the server as RollPacket steering updates),
 * and a dust trail marks the ground contact. Movement changes
 * apply with or without Arc Strike; only the flip visual /
 * camera stay Arc's when it is present.
 *
 * <p>fix474: the held weapon picks the sprint + sneak move --
 * gun = sliding, dual pistols = big jump + blink, light blade /
 * anything else = the roll above. Standing still, sneak toggles
 * fixed crouch -&gt; prone -&gt; stand, and Space stands up at
 * once. Server mirror / validation is MovementManager; body
 * animation is Arc Strike's side (SAO tilts the body as a
 * fallback only when Arc is absent, same rule as the roll).
 *
 * <p>2026-12-17 gun controls: with a gun held (dual pistols
 * included for stance), the stance key (default Ctrl,
 * rebindable) cycles stand -&gt; crouch -&gt; prone -&gt; stand
 * on each press, and the slide key (default Shift,
 * rebindable) triggers sliding while sprinting under the same
 * conditions as before. Vanilla hold-to-sneak is masked while
 * a gun is held, so Shift no longer toggles stance or sneaks.
 * Light blade / non-gun keeps the old sneak behaviour (roll,
 * stance toggle) and dual pistols keep the sneak big jump +
 * blink.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class RollClient {

    private static boolean prevShift;
    private static boolean prevStanceKey;
    private static boolean prevSlideKey;
    private static boolean prevSprinting;
    private static long rollStartTick = Long.MIN_VALUE / 2;
    private static long cooldownEndTick;
    /** fix382: current travel direction of the live roll. */
    private static double rollDirX;
    private static double rollDirZ;

    // ---- fix474 movement state ----
    private static MovementManager.Stance stance =
            MovementManager.Stance.NONE;
    private static long slideStartTick = Long.MIN_VALUE / 2;
    private static double slideDirX;
    private static double slideDirZ;
    /** Slide key still held after a slide: keep dashing (sneak
     *  input masked) until it is released. */
    private static boolean dashLatch;
    private static long jumpStartTick = Long.MIN_VALUE / 2;
    private static boolean blinkUsed;
    private static boolean prevUp;
    private static boolean prevDown;
    private static boolean prevLeft;
    private static boolean prevRight;
    private static boolean prevJumpInput;

    /** Other players' (and own, via broadcast) movement visuals:
     *  entityId -> {visual ordinal, start tick, duration}. */
    private static final Map<Integer, long[]> VISUALS =
            new HashMap<>();
    private static final Map<Integer, Integer> TILT_PUSHED =
            new HashMap<>();

    private RollClient() {}

    /** ModNetwork.MovementVisualPacket (server -> clients). */
    public static void onMovementVisual(int entityId, int visual,
                                        int durationTicks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        var visuals = MovementManager.Visual.values();
        if (visual < 0 || visual >= visuals.length) {
            return;
        }
        if (visuals[visual] == MovementManager.Visual.STAND) {
            VISUALS.remove(entityId);
            return;
        }
        VISUALS.put(entityId, new long[] {visual,
                mc.level.getGameTime(), durationTicks});
    }

    @SubscribeEvent
    public static void onLogout(
            net.minecraftforge.client.event.ClientPlayerNetworkEvent
                    .LoggingOut event) {
        stance = MovementManager.Stance.NONE;
        slideStartTick = Long.MIN_VALUE / 2;
        jumpStartTick = Long.MIN_VALUE / 2;
        dashLatch = false;
        prevShift = false;
        prevStanceKey = false;
        prevSlideKey = false;
        VISUALS.clear();
        TILT_PUSHED.clear();
    }

    private static void send(MovementManager.Action action,
                             double dirX, double dirZ, boolean flag) {
        ModNetwork.CHANNEL.sendToServer(new ModNetwork.MovementPacket(
                action.ordinal(), dirX, dirZ, flag));
    }

    private static void setLocalVisual(Minecraft mc, LocalPlayer player,
                                       MovementManager.Visual visual,
                                       int durationTicks) {
        if (visual == MovementManager.Visual.STAND) {
            VISUALS.remove(player.getId());
        } else {
            VISUALS.put(player.getId(), new long[] {
                    visual.ordinal(), mc.level.getGameTime(),
                    durationTicks});
        }
    }

    private static void setStance(Minecraft mc, LocalPlayer player,
                                  MovementManager.Stance next) {
        if (stance == next) {
            return;
        }
        stance = next;
        if (next != MovementManager.Stance.NONE) {
            player.setSprinting(false);
        }
        send(switch (next) {
            case CROUCH -> MovementManager.Action.STANCE_CROUCH;
            case PRONE -> MovementManager.Action.STANCE_PRONE;
            case NONE -> MovementManager.Action.STANCE_STAND;
        }, 0.0, 0.0, false);
        setLocalVisual(mc, player, switch (next) {
            case CROUCH -> MovementManager.Visual.CROUCH;
            case PRONE -> MovementManager.Visual.PRONE;
            case NONE -> MovementManager.Visual.STAND;
        }, 0);
        applyLocalPose(player);
    }

    /** Standing up into a ceiling stays prone / crouched
     *  instead of desyncing client stance from the server. */
    private static boolean canStand(LocalPlayer player) {
        return player.level().noCollision(player,
                player.getDimensions(Pose.STANDING)
                        .makeBoundingBox(player.position()));
    }

    private static boolean isSliding(long now) {
        return now - slideStartTick
                < MovementManager.SLIDE_DURATION_TICKS;
    }

    private static boolean inBlinkGrace(long now) {
        return !blinkUsed
                && now - jumpStartTick
                        <= MovementManager.BLINK_GRACE_TICKS
                && jumpStartTick != Long.MIN_VALUE / 2;
    }

    /** Forced pose mirror of MovementManager.applyPose. */
    private static void applyLocalPose(LocalPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        long now = mc.level != null ? mc.level.getGameTime() : 0L;
        Pose forced = null;
        if (isSliding(now) || stance == MovementManager.Stance.PRONE) {
            forced = Pose.SWIMMING;
        } else if (stance == MovementManager.Stance.CROUCH) {
            forced = Pose.CROUCHING;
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

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            prevShift = false;
            prevStanceKey = false;
            prevSlideKey = false;
            prevSprinting = false;
            stance = MovementManager.Stance.NONE;
            slideStartTick = Long.MIN_VALUE / 2;
            jumpStartTick = Long.MIN_VALUE / 2;
            dashLatch = false;
            VISUALS.clear();
            return;
        }
        long now = mc.level.getGameTime();
        boolean shift = mc.options.keyShift.isDown();
        boolean stanceKey = ClientSetup.GUN_STANCE_KEY.isDown();
        boolean slideKey = ClientSetup.GUN_SLIDE_KEY.isDown();
        boolean gun = MovementManager.gunHeld(player);
        boolean dual = GunItem.isDualPistols(player);
        boolean sprinting = player.isSprinting();
        boolean invalid = !player.isAlive() || player.isSpectator()
                || player.isPassenger() || player.isInWater()
                || player.isInLava() || player.getAbilities().flying
                || player.isFallFlying() || player.isSleeping();
        if (invalid) {
            if (stance != MovementManager.Stance.NONE) {
                setStance(mc, player, MovementManager.Stance.NONE);
            }
            slideStartTick = Long.MIN_VALUE / 2;
            jumpStartTick = Long.MIN_VALUE / 2;
            dashLatch = false;
            applyLocalPose(player);
        }
        if (!slideKey) {
            dashLatch = false;
        }
        // Prone is gun-only (fix510): swapping away from a gun
        // while prone stands back up (ceiling permitting).
        if (stance == MovementManager.Stance.PRONE && !gun
                && !invalid && canStand(player)) {
            setStance(mc, player, MovementManager.Stance.NONE);
        }

        boolean shiftEdge = shift && !prevShift && mc.screen == null
                && !invalid && player.onGround();
        boolean stanceEdge = stanceKey && !prevStanceKey
                && mc.screen == null && !invalid
                && player.onGround();
        boolean slideEdge = slideKey && !prevSlideKey
                && mc.screen == null && !invalid
                && player.onGround();
        var velocity = player.getDeltaMovement();
        double speed = Math.hypot(velocity.x, velocity.z);
        boolean sprintMove = (sprinting || prevSprinting)
                && now >= cooldownEndTick && speed > 0.2;
        boolean acted = false;
        if (!isRolling(now) && !isSliding(now)
                && !inBlinkGrace(now)) {
            if (gun && !dual) {
                // Gun: slide key while sprinting slides (same
                // conditions as the old sprint + Shift). Shift
                // at any other time does nothing here -- stance
                // is on the stance key, sneak input is masked.
                if (slideEdge && sprintMove) {
                    if (stance != MovementManager.Stance.NONE) {
                        setStance(mc, player,
                                MovementManager.Stance.NONE);
                    }
                    startSlide(mc, player, now,
                            velocity.x / speed, velocity.z / speed);
                    acted = true;
                }
            } else if (shiftEdge) {
                if (sprintMove) {
                    // Dual pistols: big jump. Light blade / other:
                    // roll. Both unchanged.
                    if (stance != MovementManager.Stance.NONE) {
                        setStance(mc, player,
                                MovementManager.Stance.NONE);
                    }
                    if (dual) {
                        startJump(mc, player, now);
                    } else {
                        startRoll(mc, player, now,
                                velocity.x / speed,
                                velocity.z / speed);
                    }
                    acted = true;
                } else if (!dual) {
                    // Non-gun stance toggle on sneak, unchanged.
                    // (Dual pistols use the stance key instead.)
                    if (stance == MovementManager.Stance.PRONE) {
                        if (canStand(player)) {
                            setStance(mc, player,
                                    MovementManager.Stance.NONE);
                        }
                    } else if (stance
                            == MovementManager.Stance.CROUCH) {
                        if (canStand(player)) {
                            setStance(mc, player,
                                    MovementManager.Stance.NONE);
                        }
                    } else if (!sprinting && !prevSprinting
                            && speed < 0.06) {
                        setStance(mc, player,
                                MovementManager.Stance.CROUCH);
                    }
                    // Walking + Shift stays vanilla hold-to-sneak.
                }
            }
            if (!acted && gun && stanceEdge) {
                // Gun stance cycle, one step per press:
                // stand -> crouch -> prone -> stand. Standing
                // up into a ceiling stays prone.
                switch (stance) {
                    case NONE -> setStance(mc, player,
                            MovementManager.Stance.CROUCH);
                    case CROUCH -> setStance(mc, player,
                            MovementManager.Stance.PRONE);
                    case PRONE -> {
                        if (canStand(player)) {
                            setStance(mc, player,
                                    MovementManager.Stance.NONE);
                        }
                    }
                }
            }
        }
        if (stance != MovementManager.Stance.NONE) {
            // The stance key defaults to Ctrl, which is also
            // vanilla sprint: never let it sprint a fixed
            // crouch / prone stance.
            player.setSprinting(false);
        }

        if (isRolling(now)) {
            player.setSprinting(true);
            tickRollMovement(mc, player, now);
        }
        if (isSliding(now)) {
            player.setSprinting(true);
            tickSlideMovement(mc, player, now, slideKey);
        } else if (slideStartTick != Long.MIN_VALUE / 2
                && now - slideStartTick
                        == MovementManager.SLIDE_DURATION_TICKS) {
            endSlide(mc, player, slideKey);
        }
        if (inBlinkGrace(now) && now > jumpStartTick) {
            tickJump(mc, player, now);
        }
        if (stance != MovementManager.Stance.NONE
                && !player.onGround() && player.fallDistance > 1.5F) {
            setStance(mc, player, MovementManager.Stance.NONE);
        }
        applyLocalPose(player);

        prevShift = shift;
        prevStanceKey = stanceKey;
        prevSlideKey = slideKey;
        prevSprinting = sprinting;
        prevUp = mc.options.keyUp.isDown();
        prevDown = mc.options.keyDown.isDown();
        prevLeft = mc.options.keyLeft.isDown();
        prevRight = mc.options.keyRight.isDown();
    }

    private static void startRoll(Minecraft mc, LocalPlayer player,
                                  long now, double dirX, double dirZ) {
        var velocity = player.getDeltaMovement();
        rollStartTick = now;
        cooldownEndTick = now + RollManager.COOLDOWN_TICKS;
        rollDirX = dirX;
        rollDirZ = dirZ;
        player.setDeltaMovement(
                dirX * RollManager.START_SPEED,
                Math.max(velocity.y, 0.05),
                dirZ * RollManager.START_SPEED);
        player.setSprinting(true);
        if (!arcStrikeLoaded()) {
            SwordGlowRenderer.onStarburstSpin(player.getId(),
                    RollManager.DURATION_TICKS, true);
        }
        ModNetwork.CHANNEL.sendToServer(
                new ModNetwork.RollPacket(dirX, dirZ));
    }

    private static void startSlide(Minecraft mc, LocalPlayer player,
                                   long now, double dirX, double dirZ) {
        slideStartTick = now;
        cooldownEndTick = now
                + MovementManager.SLIDE_COOLDOWN_TICKS;
        slideDirX = dirX;
        slideDirZ = dirZ;
        var velocity = player.getDeltaMovement();
        player.setDeltaMovement(
                dirX * MovementManager.SLIDE_START_SPEED,
                Math.max(velocity.y, 0.02),
                dirZ * MovementManager.SLIDE_START_SPEED);
        player.setSprinting(true);
        player.fallDistance = 0.0F;
        setLocalVisual(mc, player, MovementManager.Visual.SLIDE,
                MovementManager.SLIDE_DURATION_TICKS);
        applyLocalPose(player);
        send(MovementManager.Action.SLIDE, dirX, dirZ, false);
    }

    private static void tickSlideMovement(Minecraft mc,
                                          LocalPlayer player, long now,
                                          boolean shift) {
        // Weak WASD steering, same shape as the roll but half
        // the turn rate: a slide mostly goes where it started.
        if (mc.screen == null && player.isAlive()
                && !player.isPassenger()) {
            double forward = (mc.options.keyUp.isDown() ? 1 : 0)
                    - (mc.options.keyDown.isDown() ? 1 : 0);
            double left = (mc.options.keyLeft.isDown() ? 1 : 0)
                    - (mc.options.keyRight.isDown() ? 1 : 0);
            if (forward != 0 || left != 0) {
                double yaw = Math.toRadians(player.getYRot());
                double wantX = -Math.sin(yaw) * forward
                        + Math.cos(yaw) * left;
                double wantZ = Math.cos(yaw) * forward
                        + Math.sin(yaw) * left;
                double len = Math.hypot(wantX, wantZ);
                wantX /= len;
                wantZ /= len;
                double cross = slideDirX * wantZ - slideDirZ * wantX;
                double dot = slideDirX * wantX + slideDirZ * wantZ;
                double turn = Math.atan2(cross, dot);
                turn = Math.max(
                        -MovementManager.SLIDE_STEER_RAD_PER_TICK,
                        Math.min(
                                MovementManager
                                        .SLIDE_STEER_RAD_PER_TICK,
                                turn));
                if (turn != 0.0) {
                    double cos = Math.cos(turn);
                    double sin = Math.sin(turn);
                    double nx = slideDirX * cos - slideDirZ * sin;
                    double nz = slideDirX * sin + slideDirZ * cos;
                    slideDirX = nx;
                    slideDirZ = nz;
                    send(MovementManager.Action.SLIDE_STEER,
                            slideDirX, slideDirZ, false);
                }
            }
        }
        double speed = MovementManager.slideSpeedAt(
                now - slideStartTick);
        var velocity = player.getDeltaMovement();
        player.setDeltaMovement(slideDirX * speed,
                player.onGround() ? Math.max(velocity.y, 0.02)
                        : velocity.y,
                slideDirZ * speed);
        player.fallDistance = 0.0F;
        if (player.onGround()) {
            mc.level.addParticle(ParticleTypes.CLOUD,
                    player.getX() - slideDirX * 0.5,
                    player.getY() + 0.1,
                    player.getZ() - slideDirZ * 0.5,
                    -slideDirX * 0.03, 0.02, -slideDirZ * 0.03);
        }
    }

    /** Slide exit: slide key held chains into a dash,
     *  released stops standing. */
    private static void endSlide(Minecraft mc, LocalPlayer player,
                                 boolean shift) {
        slideStartTick = Long.MIN_VALUE / 2;
        var velocity = player.getDeltaMovement();
        if (shift) {
            dashLatch = true;
            player.setDeltaMovement(slideDirX * 0.42, velocity.y,
                    slideDirZ * 0.42);
            player.setSprinting(true);
        } else {
            player.setDeltaMovement(velocity.x * 0.25, velocity.y,
                    velocity.z * 0.25);
            player.setSprinting(false);
        }
        VISUALS.remove(player.getId());
        applyLocalPose(player);
        send(MovementManager.Action.SLIDE_END, slideDirX, slideDirZ,
                shift);
    }

    private static void startJump(Minecraft mc, LocalPlayer player,
                                  long now) {
        jumpStartTick = now;
        blinkUsed = false;
        cooldownEndTick = now + MovementManager.JUMP_COOLDOWN_TICKS;
        var velocity = player.getDeltaMovement();
        player.setDeltaMovement(velocity.x * 0.35,
                MovementManager.JUMP_VELOCITY_Y, velocity.z * 0.35);
        player.fallDistance = 0.0F;
        // Keys already held (W from the sprint) do not count as
        // the blink press: snapshot them so only a fresh press
        // inside the grace window blinks.
        prevUp = mc.options.keyUp.isDown();
        prevDown = mc.options.keyDown.isDown();
        prevLeft = mc.options.keyLeft.isDown();
        prevRight = mc.options.keyRight.isDown();
        setLocalVisual(mc, player, MovementManager.Visual.DUAL_JUMP,
                MovementManager.BLINK_GRACE_TICKS);
        send(MovementManager.Action.DUAL_JUMP, 0.0, 0.0, false);
    }

    private static void tickJump(Minecraft mc, LocalPlayer player,
                                 long now) {
        long elapsed = now - jumpStartTick;
        if (player.onGround() && elapsed > 6) {
            // Touched down inside the window: grace is over.
            blinkUsed = true;
            VISUALS.remove(player.getId());
            return;
        }
        // Fresh direction press = blink that way, at whatever
        // point in the 1.5 s window it comes. Direction is every
        // direction key currently held (tap A while holding W
        // blinks diagonally), triggered by the new edge.
        boolean up = mc.options.keyUp.isDown();
        boolean down = mc.options.keyDown.isDown();
        boolean left = mc.options.keyLeft.isDown();
        boolean right = mc.options.keyRight.isDown();
        boolean fresh = (up && !prevUp) || (down && !prevDown)
                || (left && !prevLeft) || (right && !prevRight);
        if (fresh && mc.screen == null) {
            double forward = (up ? 1 : 0) - (down ? 1 : 0);
            double strafe = (left ? 1 : 0) - (right ? 1 : 0);
            if (forward != 0 || strafe != 0) {
                double yaw = Math.toRadians(player.getYRot());
                double dirX = -Math.sin(yaw) * forward
                        + Math.cos(yaw) * strafe;
                double dirZ = Math.cos(yaw) * forward
                        + Math.sin(yaw) * strafe;
                double len = Math.hypot(dirX, dirZ);
                blink(mc, player, dirX / len, dirZ / len);
                return;
            }
        }
        if (elapsed > MovementManager.BLINK_GRACE_TICKS) {
            blinkUsed = true;
            player.fallDistance = 0.0F;
            VISUALS.remove(player.getId());
            return;
        }
        // Hang: bleed horizontal speed, cap the fall, so the
        // whole window is usable and no press falls in place.
        var velocity = player.getDeltaMovement();
        player.setDeltaMovement(velocity.x * 0.8,
                Math.max(velocity.y,
                        MovementManager.GRACE_MAX_FALL),
                velocity.z * 0.8);
        player.fallDistance = 0.0F;
    }

    private static void blink(Minecraft mc, LocalPlayer player,
                              double dirX, double dirZ) {
        blinkUsed = true;
        Vec3 from = player.position();
        Vec3 dest = MovementManager.blinkDestination(player,
                dirX, dirZ);
        for (int i = 0; i <= 12; i++) {
            double t = i / 12.0;
            mc.level.addParticle(ParticleTypes.END_ROD,
                    from.x + (dest.x - from.x) * t,
                    from.y + 0.9 + (dest.y - from.y) * t,
                    from.z + (dest.z - from.z) * t,
                    0.0, 0.0, 0.0);
        }
        player.setPos(dest.x, dest.y, dest.z);
        player.setDeltaMovement(dirX * 0.25,
                Math.max(player.getDeltaMovement().y, 0.05),
                dirZ * 0.25);
        player.fallDistance = 0.0F;
        VISUALS.remove(player.getId());
        send(MovementManager.Action.BLINK, dirX, dirZ, false);
    }

    /** Blink grace gauge: thin mint bar under the crosshair,
     *  shrinking from the right (plan A, no ticks, no colour
     *  change). Only while the window is open. */
    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null
                || mc.options.hideGui || mc.screen != null
                || !inBlinkGrace(mc.level.getGameTime())) {
            return;
        }
        double elapsed = mc.level.getGameTime()
                + event.getPartialTick() - jumpStartTick;
        double frac = 1.0 - elapsed
                / MovementManager.BLINK_GRACE_TICKS;
        if (frac <= 0.0) {
            return;
        }
        var g = event.getGuiGraphics();
        int w = 84;
        int x = g.guiWidth() / 2 - w / 2;
        int y = g.guiHeight() / 2 + 14;
        g.fill(x - 1, y - 1, x + w + 1, y + 4, 0x66000000);
        g.fill(x, y, x + w, y + 3, 0x334DFFC4);
        g.fill(x, y, x + (int) Math.round(w * frac), y + 3,
                0xFF7FFFD4);
    }

    /** Fallback body tilt for slide / prone when Arc Strike is
     *  absent (Arc owns the real animation, same rule as the
     *  roll flip). Prone tips forward flat, slide reclines
     *  feet-first. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRenderLivingPre(
            RenderLivingEvent.Pre<?, ?> event) {
        if (arcStrikeLoaded()
                || !(event.getEntity() instanceof Player player)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        long[] visual = VISUALS.get(player.getId());
        if (visual == null) {
            return;
        }
        var mode = MovementManager.Visual.values()[(int) visual[0]];
        double now = mc.level.getGameTime() + event.getPartialTick();
        double age = now - visual[1];
        double angle;
        if (mode == MovementManager.Visual.PRONE) {
            angle = 84.0 * Math.min(1.0, age / 6.0);
        } else if (mode == MovementManager.Visual.SLIDE) {
            double duration = Math.max(1.0, visual[2]);
            if (age >= duration) {
                VISUALS.remove(player.getId());
                return;
            }
            double easeIn = Math.min(1.0, age / 4.0);
            double easeOut = Math.min(1.0, (duration - age) / 4.0);
            angle = -62.0 * Math.min(easeIn, easeOut);
        } else {
            return;
        }
        double yaw = Math.toRadians(Mth.rotLerp(
                event.getPartialTick(), player.yBodyRotO,
                player.yBodyRot));
        Vector3f right = new Vector3f((float) -Math.cos(yaw), 0.0F,
                (float) -Math.sin(yaw));
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(0.0, 0.25, 0.0);
        pose.mulPose(Axis.of(right).rotationDegrees((float) angle));
        pose.translate(0.0, -0.25, 0.0);
        TILT_PUSHED.merge(player.getId(), 1, Integer::sum);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderLivingPost(
            RenderLivingEvent.Post<?, ?> event) {
        if (event.getEntity() instanceof Player player) {
            Integer pushed = TILT_PUSHED.get(player.getId());
            if (pushed != null && pushed > 0) {
                if (pushed == 1) {
                    TILT_PUSHED.remove(player.getId());
                } else {
                    TILT_PUSHED.put(player.getId(), pushed - 1);
                }
                event.getPoseStack().popPose();
            }
        }
    }

    /** fix382: sustained kururin travel -- steer with WASD
     *  (relative to camera yaw, turn capped per tick) and keep
     *  the velocity on the roll speed profile for the whole
     *  flip, so the body travels while it turns over instead
     *  of dashing once and stalling. */
    private static void tickRollMovement(Minecraft mc,
                                         LocalPlayer player,
                                         long now) {
        if (mc.screen == null && player.isAlive()
                && !player.isPassenger()) {
            double forward = (mc.options.keyUp.isDown() ? 1 : 0)
                    - (mc.options.keyDown.isDown() ? 1 : 0);
            double left = (mc.options.keyLeft.isDown() ? 1 : 0)
                    - (mc.options.keyRight.isDown() ? 1 : 0);
            if (forward != 0 || left != 0) {
                double yaw = Math.toRadians(player.getYRot());
                // Camera forward / left on the ground plane.
                double wantX = -Math.sin(yaw) * forward
                        + Math.cos(yaw) * left;
                double wantZ = Math.cos(yaw) * forward
                        + Math.sin(yaw) * left;
                double len = Math.hypot(wantX, wantZ);
                wantX /= len;
                wantZ /= len;
                double cross = rollDirX * wantZ - rollDirZ * wantX;
                double dot = rollDirX * wantX + rollDirZ * wantZ;
                double turn = Math.atan2(cross, dot);
                turn = Math.max(-RollManager.STEER_RAD_PER_TICK,
                        Math.min(RollManager.STEER_RAD_PER_TICK,
                                turn));
                if (turn != 0.0) {
                    double cos = Math.cos(turn);
                    double sin = Math.sin(turn);
                    double nx = rollDirX * cos - rollDirZ * sin;
                    double nz = rollDirX * sin + rollDirZ * cos;
                    rollDirX = nx;
                    rollDirZ = nz;
                    // Mirror the steering to the server (same
                    // packet; a live roll treats it as a steer).
                    ModNetwork.CHANNEL.sendToServer(
                            new ModNetwork.RollPacket(
                                    rollDirX, rollDirZ));
                }
            }
        }
        double speed = RollManager.speedAt(now - rollStartTick);
        var velocity = player.getDeltaMovement();
        player.setDeltaMovement(rollDirX * speed,
                player.onGround() ? Math.max(velocity.y, 0.02)
                        : velocity.y,
                rollDirZ * speed);
        player.fallDistance = 0.0F;
        // Dust kicked up along the roll path.
        if (player.onGround()) {
            mc.level.addParticle(
                    net.minecraft.core.particles.ParticleTypes.CLOUD,
                    player.getX() - rollDirX * 0.4,
                    player.getY() + 0.12,
                    player.getZ() - rollDirZ * 0.4,
                    -rollDirX * 0.03, 0.02, -rollDirZ * 0.03);
        }
    }

    private static boolean isRolling(long now) {
        return now - rollStartTick < RollManager.DURATION_TICKS;
    }

    /** Input masking per move: sneak must not slow roll / slide /
     *  dash-latch; fixed crouch / prone force sneak input (speed
     *  + edge protection) and Space stands up instead of
     *  jumping; the blink window ignores movement keys (they
     *  are the blink trigger, read in the client tick). */
    @SubscribeEvent
    public static void onMovementInputUpdate(
            MovementInputUpdateEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null
                || event.getEntity() != mc.player) {
            return;
        }
        long now = mc.level.getGameTime();
        var input = event.getInput();
        boolean jumpEdge = input.jumping && !prevJumpInput;
        prevJumpInput = input.jumping;
        if (isRolling(now)) {
            input.shiftKeyDown = false;
            // fix382: impulses along the actual (possibly steered)
            // roll direction, not always camera-forward, so input
            // acceleration never fights the tumble travel.
            double yaw = Math.toRadians(mc.player.getYRot());
            double forwardX = -Math.sin(yaw);
            double forwardZ = Math.cos(yaw);
            double leftX = Math.cos(yaw);
            double leftZ = Math.sin(yaw);
            input.forwardImpulse = (float) (rollDirX * forwardX
                    + rollDirZ * forwardZ);
            input.leftImpulse = (float) (rollDirX * leftX
                    + rollDirZ * leftZ);
            input.up = input.forwardImpulse > 0.3F;
            input.down = input.forwardImpulse < -0.3F;
            input.left = input.leftImpulse > 0.3F;
            input.right = input.leftImpulse < -0.3F;
            input.jumping = false;
            return;
        }
        if (isSliding(now)) {
            input.shiftKeyDown = false;
            double yaw = Math.toRadians(mc.player.getYRot());
            double forwardX = -Math.sin(yaw);
            double forwardZ = Math.cos(yaw);
            double leftX = Math.cos(yaw);
            double leftZ = Math.sin(yaw);
            input.forwardImpulse = (float) (slideDirX * forwardX
                    + slideDirZ * forwardZ);
            input.leftImpulse = (float) (slideDirX * leftX
                    + slideDirZ * leftZ);
            input.up = input.forwardImpulse > 0.3F;
            input.down = input.forwardImpulse < -0.3F;
            input.left = input.leftImpulse > 0.3F;
            input.right = input.leftImpulse < -0.3F;
            input.jumping = false;
            return;
        }
        if (inBlinkGrace(now)) {
            input.shiftKeyDown = false;
            input.forwardImpulse = 0.0F;
            input.leftImpulse = 0.0F;
            input.up = input.down = input.left = input.right = false;
            input.jumping = false;
            return;
        }
        if (stance != MovementManager.Stance.NONE
                && mc.screen == null) {
            if (jumpEdge && canStand(mc.player)) {
                // Space stands up at once (no jump): release and
                // press again to actually jump.
                setStance(mc, mc.player,
                        MovementManager.Stance.NONE);
            }
            input.shiftKeyDown =
                    stance != MovementManager.Stance.NONE;
            if (stance == MovementManager.Stance.PRONE) {
                input.forwardImpulse *= 0.45F;
                input.leftImpulse *= 0.45F;
            }
            input.jumping = false;
            return;
        }
        if (dashLatch && ClientSetup.GUN_SLIDE_KEY.isDown()) {
            // Slide exit dash: the slide key is still held but
            // means "keep dashing", not sneak, until released.
            input.shiftKeyDown = false;
        } else if (MovementManager.gunHeld(mc.player)) {
            // Gun held: vanilla hold-to-sneak is masked -- stance
            // is the Ctrl cycle and Shift is the slide trigger,
            // so neither crouches by holding. (Fixed stance
            // above still forces sneak input for crouch speed /
            // edge protection.)
            input.shiftKeyDown = false;
        }
    }

    private static boolean arcStrikeLoaded() {
        return net.minecraftforge.fml.ModList.get()
                .isLoaded("arcstrike");
    }

    /** First-person camera: roll dip (Arc Strike does its own
     *  when present; a full camera flip is too much) and a small
     *  slide dip / tilt. Third person never moves the camera. */
    @SubscribeEvent
    public static void onComputeCameraAngles(
            ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null
                || arcStrikeLoaded()
                || !mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        double now = mc.level.getGameTime() + event.getPartialTick();
        double progress = (now - rollStartTick)
                / (double) RollManager.DURATION_TICKS;
        if (progress >= 0.0 && progress < 1.0) {
            double dip = Math.sin(progress * Math.PI);
            // fix382: deeper dip + a side sway through the flip so
            // first person feels the kururin too (SAO-only path;
            // Arc Strike keeps its own camera when present).
            event.setPitch(event.getPitch() + (float) (36.0 * dip));
            event.setRoll(event.getRoll()
                    + (float) (10.0 * Math.sin(progress * Math.PI * 2.0)
                            * dip));
            return;
        }
        double slideProgress = (now - slideStartTick)
                / (double) MovementManager.SLIDE_DURATION_TICKS;
        if (slideProgress >= 0.0 && slideProgress < 1.0) {
            double dip = Math.sin(slideProgress * Math.PI);
            event.setPitch(event.getPitch() + (float) (6.0 * dip));
            event.setRoll(event.getRoll() + (float) (4.0 * dip));
        }
    }
}
