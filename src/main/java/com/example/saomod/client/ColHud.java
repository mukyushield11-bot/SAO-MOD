package com.example.saomod.client;

import com.example.saomod.SaoMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix490: bottom-right "+N コル" gain popup. No permanent HUD;
 * the balance itself shows in the SAO menu / Col screen /
 * exchange machine. Consecutive gains aggregate in
 * ColClientState.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ColHud {

    private ColHud() {}

    @SubscribeEvent
    public static void onRegisterOverlays(
            RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("col_gain",
                (gui, graphics, partialTick, width, height) ->
                        draw(graphics, width, height));
    }

    private static void draw(GuiGraphics g, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        long amount = ColClientState.popupAmount();
        if (amount <= 0 || mc.player == null || mc.level == null
                || mc.options.hideGui) {
            return;
        }
        float alpha = ColClientState.popupAlpha();
        String text = "+" + ColClientState.format(amount) + " コル";
        int textW = mc.font.width(text);
        int boxW = textW + 30;
        int boxH = 20;
        int x = width - boxW - 8;
        int y = height - boxH - 8;
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255)));
        g.fill(x, y, x + boxW, y + boxH, (a << 24) | 0x14181C);
        g.fill(x, y, x + boxW, y + 1, (a << 24) | 0xF5C55C);
        g.fill(x, y + boxH - 1, x + boxW, y + boxH,
                (a << 24) | 0xF5C55C);
        // Coin: gold disc with a darker C.
        int cx = x + 11;
        int cy = y + boxH / 2;
        for (int dy = -6; dy <= 6; dy++) {
            int dx = (int) Math.sqrt(36 - dy * dy);
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1,
                    (a << 24) | 0xFACC15);
        }
        g.drawString(mc.font, "C", cx - 3, cy - 4,
                (a << 24) | 0x925A0A, false);
        g.drawString(mc.font, text, x + 22, y + 6,
                (a << 24) | 0xF5C55C, false);
    }
}
