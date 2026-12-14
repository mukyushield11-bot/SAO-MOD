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
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class RollClient {

    private static boolean prevShift;
    private static boolean prevSprinting;
    private static long rollStartTick = Long.MIN_VALUE / 2;
    private static long cooldownEndTick;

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
                player.setDeltaMovement(
                        dirX * RollManager.DASH_SPEED,
                        Math.max(velocity.y, 0.05),
                        dirZ * RollManager.DASH_SPEED);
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
        }
        prevShift = shift;
        prevSprinting = sprinting;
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
        input.forwardImpulse = 1.0F;
        input.leftImpulse = 0.0F;
        input.up = true;
        input.down = false;
        input.left = false;
        input.right = false;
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
        event.setPitch(event.getPitch() + (float) (28.0 * dip));
        event.setRoll(event.getRoll() + (float) (6.0 * dip));
    }
}
