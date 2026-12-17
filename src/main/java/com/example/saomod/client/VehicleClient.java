package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.VehicleEntity;
import com.example.saomod.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix496: driver input report + vehicle HUD. While riding as
 * driver, WASD / Space state is sent every tick (the server
 * simulates speed / heat / combo / damage); Space press
 * edges are flagged for the mech-horse timing check. The HUD
 * shows speed, vehicle health, and for the horse the stride
 * timing bar (press Space when the marker crosses the
 * centre), combo and heat.
 *
 * fix525: the same input is also handed to the client copy
 * of the vehicle, which runs the actual driving movement on
 * the driver's client (the vehicle is client-controlled via
 * getControllingPassenger, vanilla boat/horse style; before
 * this the client copy never moved and its position reports
 * pinned the server vehicle in place while riding).
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class VehicleClient {

    private static boolean jumpWasDown;
    private static boolean wasDriving;
    private static VehicleEntity lastVehicle;

    private VehicleClient() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        // START so the input is in place before the vehicle
        // entity ticks and moves this tick.
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            wasDriving = false;
            lastVehicle = null;
            return;
        }
        boolean driving = mc.player.getVehicle()
                instanceof VehicleEntity vehicle
                && vehicle.isDriver(mc.player);
        if (!driving) {
            if (wasDriving) {
                // One neutral report so the vehicle does not
                // keep the last input (the server also brakes
                // hard once there is no driver).
                ModNetwork.CHANNEL.sendToServer(
                        new ModNetwork.VehicleInputPacket(
                                false, false, false, false,
                                false, false));
            }
            if (lastVehicle != null) {
                lastVehicle.setClientInput(false, false, false,
                        false, false, false, false);
                lastVehicle = null;
            }
            wasDriving = false;
            jumpWasDown = false;
            return;
        }
        VehicleEntity vehicle =
                (VehicleEntity) mc.player.getVehicle();
        wasDriving = true;
        lastVehicle = vehicle;
        boolean screenOpen = mc.screen != null;
        boolean forward = !screenOpen
                && mc.options.keyUp.isDown();
        boolean back = !screenOpen
                && mc.options.keyDown.isDown();
        boolean left = !screenOpen
                && mc.options.keyLeft.isDown();
        boolean right = !screenOpen
                && mc.options.keyRight.isDown();
        boolean jump = !screenOpen && mc.options.keyJump.isDown();
        boolean jumpPressed = jump && !jumpWasDown;
        jumpWasDown = jump;
        vehicle.setClientInput(true, forward, back, left, right,
                jump, jumpPressed);
        ModNetwork.CHANNEL.sendToServer(
                new ModNetwork.VehicleInputPacket(
                        forward, back, left, right,
                        jump, jumpPressed));
    }

    /** HUD drawn above the hotbar while riding. */
    public static void drawHud(GuiGraphics g, int width,
                               int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null
                || !(mc.player.getVehicle()
                        instanceof VehicleEntity vehicle)) {
            return;
        }
        Font font = mc.font;
        int cx = width / 2;
        int baseY = height - 92;
        float mps = Math.abs(vehicle.speedPerSecond());
        String speedText = String.format("%s  %.0f m/s",
                vehicle.kind().label(), mps);
        g.drawString(font, speedText,
                cx - font.width(speedText) / 2, baseY,
                0xFFFFFFFF, true);
        // Vehicle health bar.
        int barW = 120;
        int x0 = cx - barW / 2;
        float healthFrac = Math.max(0.0F, Math.min(1.0F,
                vehicle.health() / vehicle.kind().maxHealth()));
        g.fill(x0 - 1, baseY + 11, x0 + barW + 1, baseY + 17,
                0xAA101418);
        g.fill(x0, baseY + 12,
                x0 + (int) (barW * healthFrac), baseY + 16,
                healthFrac > 0.35F ? 0xFF2DD4BF : 0xFFF87171);
        if (vehicle.kind() != VehicleEntity.Kind.MECH_HORSE) {
            String hint = vehicle.kind()
                    == VehicleEntity.Kind.BUGGY
                    ? "Space: ドリフト" : "Space: ウィリー加速";
            g.drawString(font, hint, cx - font.width(hint) / 2,
                    baseY + 20, 0xFFB8C4CE, true);
            return;
        }
        // Mech horse: stride timing bar + combo + heat.
        int stride = vehicle.stridePhase();
        int ty = baseY + 22;
        g.fill(x0 - 1, ty - 1, x0 + barW + 1, ty + 9, 0xAA101418);
        // Perfect (centre) and good zones.
        int centre = x0 + barW / 2;
        int goodHalf = (int) (barW * 7.0
                / VehicleEntity.STRIDE_TICKS);
        int perfectHalf = (int) (barW * 3.0
                / VehicleEntity.STRIDE_TICKS);
        g.fill(centre - goodHalf, ty, centre + goodHalf, ty + 8,
                0xFF14532D);
        g.fill(centre - perfectHalf, ty, centre + perfectHalf,
                ty + 8, 0xFF2DD4BF);
        if (stride >= 0) {
            int marker = x0 + (int) (barW
                    * (stride / (double)
                            VehicleEntity.STRIDE_TICKS));
            g.fill(marker - 1, ty - 2, marker + 2, ty + 10,
                    0xFFFFFFFF);
        }
        String comboText = "連続 " + vehicle.combo()
                + (vehicle.combo() >= 6 ? "  28m/s"
                        : vehicle.combo() >= 3 ? "  24m/s"
                                : "  18m/s")
                + "  Spaceを中央で";
        g.drawString(font, comboText,
                cx - font.width(comboText) / 2, ty + 12,
                0xFFD9F2EF, true);
        // Heat bar.
        int hy = ty + 24;
        g.fill(x0 - 1, hy - 1, x0 + barW + 1, hy + 6, 0xAA101418);
        float heat = vehicle.heat();
        g.fill(x0, hy, x0 + (int) (barW * heat), hy + 5,
                vehicle.flag(VehicleEntity.FLAG_OVERHEAT)
                        ? 0xFFFF2222
                        : heat > 0.75F ? 0xFFF97316 : 0xFFFACC15);
        String heatText = vehicle.flag(
                VehicleEntity.FLAG_OVERHEAT)
                ? "オーバーヒート" : "熱";
        g.drawString(font, heatText, x0 + barW + 6, hy - 2,
                0xFFFCA5A5, true);
    }
}
