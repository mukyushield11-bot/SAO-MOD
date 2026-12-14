package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.ability.RollManager;
import com.example.saomod.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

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
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class RollClient {

    private static boolean prevShift;
    private static boolean prevSprinting;
    private static long rollStartTick = Long.MIN_VALUE / 2;
    private static long cooldownEndTick;
    /** fix382: current travel direction of the live roll. */
    private static double rollDirX;
    private static double rollDirZ;

    private RollClient() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            prevShift = false;
            prevSprinting = false;
            return;
        }
        long now = mc.level.getGameTime();
        boolean shift = mc.options.keyShift.isDown();
        boolean sprinting = player.isSprinting();
        if (shift && !prevShift && mc.screen == null
                && (sprinting || prevSprinting)
                && now >= cooldownEndTick
                && player.onGround() && player.isAlive()
                && !player.isSpectator() && !player.isPassenger()
                && !player.isInWater() && !player.isInLava()
                && !player.getAbilities().flying
                && !player.isFallFlying()) {
            var velocity = player.getDeltaMovement();
            double speed = Math.hypot(velocity.x, velocity.z);
            if (speed > 0.2) {
                double dirX = velocity.x / speed;
                double dirZ = velocity.z / speed;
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
        }
        if (isRolling(now)) {
            player.setSprinting(true);
            tickRollMovement(mc, player, now);
        }
        prevShift = shift;
        prevSprinting = sprinting;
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

    /** During the roll, sneak must not slow the dash. */
    @SubscribeEvent
    public static void onMovementInputUpdate(
            MovementInputUpdateEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null
                || event.getEntity() != mc.player
                || !isRolling(mc.level.getGameTime())) {
            return;
        }
        var input = event.getInput();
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
    }

    private static boolean arcStrikeLoaded() {
        return net.minecraftforge.fml.ModList.get()
                .isLoaded("arcstrike");
    }

    /** First-person camera dip (Arc Strike does its own when
     *  present; a full camera flip is too much). */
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
        if (progress < 0.0 || progress >= 1.0) {
            return;
        }
        double dip = Math.sin(progress * Math.PI);
        // fix382: deeper dip + a side sway through the flip so
        // first person feels the kururin too (SAO-only path;
        // Arc Strike keeps its own camera when present).
        event.setPitch(event.getPitch() + (float) (36.0 * dip));
        event.setRoll(event.getRoll()
                + (float) (10.0 * Math.sin(progress * Math.PI * 2.0)
                        * dip));
    }
}
