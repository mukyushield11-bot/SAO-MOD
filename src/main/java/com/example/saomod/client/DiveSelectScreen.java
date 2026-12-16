package com.example.saomod.client;

import com.example.saomod.network.ModNetwork;
import com.example.saomod.progression.DiveManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * fix511: dive select opened from an アミュスフィア
 * (ALO / GGO / logout) or a placed メディキュボイド
 * (Aincrad / ALO / GGO / Underworld / logout). The
 * Underworld is stage 2, so its entry is shown disabled
 * (未実装) instead of hidden. Code-drawn placeholder styling
 * (pale green + gold, matching the ALO HP bar) until a
 * supplied texture exists. The server re-validates the
 * device and the choice (DiveManager).
 */
public class DiveSelectScreen extends Screen {

    private static final int PANEL = 0xE61A2420;
    private static final int GOLD = 0xFFC9A227;
    private static final int PALE = 0xFFD8F3DC;
    private static final int DIM = 0xFF8FA89A;
    private static final int CARD = 0xFF24352C;
    private static final int CARD_HOVER = 0xFF2F4A3A;
    private static final int CARD_OFF = 0xFF1E2A24;

    private record Entry(int choice, String title, String sub,
                         boolean enabled, int accent) {
    }

    private final int mode;
    private final BlockPos pos;
    private final List<Entry> entries = new ArrayList<>();

    public DiveSelectScreen(int mode, BlockPos pos) {
        super(Component.literal(mode == DiveManager.MODE_MEDICUBOID
                ? "メディキュボイド" : "アミュスフィア"));
        this.mode = mode;
        this.pos = pos;
        if (mode == DiveManager.MODE_MEDICUBOID) {
            entries.add(new Entry(DiveManager.CHOICE_AINCRAD,
                    "アインクラッド", "解放済み最上層へダイブ",
                    true, 0xFFB8C4CE));
        }
        entries.add(new Entry(DiveManager.CHOICE_ALO,
                "アルヴヘイム (ALO)", "妖精の国・羽と魔法",
                true, 0xFF7ED321));
        entries.add(new Entry(DiveManager.CHOICE_GGO,
                "ガンゲイル・オンライン (GGO)", "総督府・銃の世界",
                true, 0xFF4DA3FF));
        if (mode == DiveManager.MODE_MEDICUBOID) {
            entries.add(new Entry(DiveManager.CHOICE_UNDERWORLD,
                    "アンダーワールド", "未実装（第2段階で実装予定）",
                    false, 0xFF9A6BC8));
        }
        entries.add(new Entry(DiveManager.CHOICE_LOGOUT,
                "ログアウト", "現実世界へ帰還",
                true, 0xFFE8A33D));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int panelW() {
        return Math.min(360, width - 24);
    }

    private int panelX() {
        return (width - panelW()) / 2;
    }

    private int panelY() {
        return Math.max(16, (height - panelH()) / 2);
    }

    private int panelH() {
        return 64 + entries.size() * 48 + 16;
    }

    private int entryY(int i) {
        return panelY() + 56 + i * 48;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(g);
        int px = panelX();
        int py = panelY();
        int pw = panelW();
        g.fill(px, py, px + pw, py + panelH(), PANEL);
        g.fill(px, py, px + pw, py + 2, GOLD);
        g.fill(px, py + panelH() - 2, px + pw, py + panelH(), GOLD);
        g.drawString(font, getTitle().getString(), px + 16, py + 14,
                PALE, false);
        g.drawString(font, "ダイブ先を選択", px + 16, py + 30,
                DIM, false);
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            int ey = entryY(i);
            boolean hover = e.enabled()
                    && mouseX >= px + 12 && mouseX < px + pw - 12
                    && mouseY >= ey && mouseY < ey + 42;
            g.fill(px + 12, ey, px + pw - 12, ey + 42,
                    !e.enabled() ? CARD_OFF
                            : hover ? CARD_HOVER : CARD);
            g.fill(px + 12, ey, px + 16, ey + 42,
                    e.enabled() ? e.accent() : 0xFF55665C);
            g.drawString(font, e.title(), px + 26, ey + 8,
                    e.enabled() ? PALE : DIM, false);
            g.drawString(font, e.sub(), px + 26, ey + 24,
                    DIM, false);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY,
                                int button) {
        int px = panelX();
        int pw = panelW();
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            int ey = entryY(i);
            if (e.enabled() && mouseX >= px + 12
                    && mouseX < px + pw - 12
                    && mouseY >= ey && mouseY < ey + 42) {
                ModNetwork.CHANNEL.sendToServer(
                        new ModNetwork.DiveSelectPacket(mode, pos,
                                e.choice()));
                onClose();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
