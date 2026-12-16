package com.example.saomod.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** fix512: Taboo Index violation -- a white face emerges in
 *  the system window and records it. No pursuit/bounty. */
public class TabooScreen extends Screen {
    private final int count;

    public TabooScreen(int count) {
        super(Component.literal("禁忌目録"));
        this.count = count;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        g.fill(0, 0, width, height, 0xC0000000);
        int cx = width / 2, cy = height / 2 - 30;
        // White face (code-drawn placeholder).
        for (int dy = -46; dy <= 46; dy++) {
            int half = (int) (34 * Math.sqrt(1.0 - (dy * dy) / (46.0 * 46.0)));
            g.fill(cx - half, cy + dy, cx + half, cy + dy + 1, 0xFFF5F5F5);
        }
        g.fill(cx - 16, cy - 10, cx - 6, cy - 4, 0xFF111111);
        g.fill(cx + 6, cy - 10, cx + 16, cy - 4, 0xFF111111);
        g.fill(cx - 8, cy + 22, cx + 8, cy + 25, 0xFF111111);
        g.drawCenteredString(font, "禁忌目録違反を記録しました",
                cx, cy + 62, 0xFFFFFFFF);
        g.drawCenteredString(font, "違反回数: " + count,
                cx, cy + 78, 0xFFCCCCCC);
        g.drawCenteredString(font, "クリック / Escで閉じる",
                cx, cy + 98, 0xFF888888);
        super.render(g, mouseX, mouseY, pt);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        onClose();
        return true;
    }
}
