package com.example.saomod.client;

import com.example.saomod.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * fix194: transfer-gate floor-select screen, in the same SAO UI look
 * as the main menu (user-supplied jar as visual reference only; no
 * code or assets reused, glyph drawn procedurally): a dark circular
 * gate icon, white label pills for each selectable floor, the
 * hovered/selected pill turning orange, and a cascade panel with the
 * destination detail. Mouse operation: hover to select, click a row
 * (or the orange [転移] button) to travel, wheel to scroll.
 * Selectable floors are server-decided (unlocked gates + one above).
 */
public class GateSelectScreen extends Screen {

    private static final int ROW_H = 21;
    private static final int ROW_GAP = 3;
    private static final int LIST_W = 168;
    private static final int PANEL_W = 150;
    private static final int ICON_D = 34;

    private static final int DARK = 0x2B2F33;
    private static final int ORANGE = 0xF5A400;
    private static final int PAPER = 0xF4F4F4;
    private static final int INK = 0x2D3741;
    private static final int INK_DIM = 0x6B7680;

    // Hand-drawn 13x13 gate/crystal glyph (white pixels).
    private static final String[] GLYPH = {
        "......#......",
        ".....###.....",
        "....#####....",
        "...#######...",
        "..##.###.##..",
        ".##...#...##.",
        ".##...#...##.",
        ".##...#...##.",
        ".##.......##.",
        ".##.......##.",
        ".###########.",
        ".............",
        ".............",
    };

    private final int unlocked;
    private final int current;
    private final String[] names;
    /** Rows: floors 1..names.length, plus return (0) when inside. */
    private final int rowCount;
    private int selected;
    private int scroll;
    private final long openedAt = System.currentTimeMillis();

    public GateSelectScreen(int unlocked, int current, String[] names) {
        super(Component.literal("転移門"));
        this.unlocked = unlocked;
        this.current = current;
        this.names = names;
        this.rowCount = names.length + (current > 0 ? 1 : 0);
        this.selected = Math.max(0, Math.min(rowCount - 1,
                (current > 0 ? current : unlocked) - 1));
        this.scroll = Math.max(0, selected - 4);
    }

    private int floorOf(int row) {
        return row < names.length ? row + 1 : 0;
    }

    private int visibleRows() {
        return Math.max(3, Math.min(12, (height - 110) / (ROW_H + ROW_GAP)));
    }

    private int listX() {
        return width / 2 - (LIST_W + PANEL_W + 70) / 2 + 52;
    }

    private int listY() {
        return Math.max(52, height / 2 - visibleRows() * (ROW_H + ROW_GAP) / 2);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void travel(int row) {
        ModNetwork.CHANNEL.sendToServer(
                new ModNetwork.GateTeleportPacket(floorOf(row)));
        onClose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int row = rowAt(mouseX, mouseY);
            if (row >= 0) {
                travel(row);
                return true;
            }
            // Orange [転移] button in the cascade panel.
            int px = listX() + LIST_W + 14;
            int py = listY() + 64;
            if (mouseX >= px + 10 && mouseX < px + PANEL_W - 10
                    && mouseY >= py && mouseY < py + ROW_H) {
                travel(selected);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int maxScroll = Math.max(0, rowCount - visibleRows());
        scroll = Math.max(0, Math.min(maxScroll,
                scroll + (delta < 0 ? 1 : -1)));
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_DOWN) {
            selected = Math.min(rowCount - 1, selected + 1);
        } else if (keyCode == GLFW.GLFW_KEY_UP) {
            selected = Math.max(0, selected - 1);
        } else if (keyCode == GLFW.GLFW_KEY_ENTER
                || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            travel(selected);
            return true;
        } else {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        scroll = Math.max(0, Math.min(Math.max(0, rowCount - visibleRows()),
                Math.min(scroll, Math.min(selected,
                        selected - visibleRows() + 1))));
        if (selected < scroll) {
            scroll = selected;
        }
        return true;
    }

    private int rowAt(double mouseX, double mouseY) {
        int x = listX();
        int y = listY();
        if (mouseX < x || mouseX >= x + LIST_W) {
            return -1;
        }
        for (int i = 0; i < visibleRows(); i++) {
            int row = scroll + i;
            if (row >= rowCount) {
                break;
            }
            int ry = y + i * (ROW_H + ROW_GAP);
            if (mouseY >= ry && mouseY < ry + ROW_H) {
                return row;
            }
        }
        return -1;
    }

    private static int argb(int rgb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255)));
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    private void circle(GuiGraphics g, int cx, int cy, int radius, int colour) {
        for (int dy = -radius; dy <= radius; dy++) {
            int half = (int) Math.round(
                    Math.sqrt(Math.max(0, radius * radius - dy * dy)));
            g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, colour);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY,
                       float partialTick) {
        float p = Math.min(1.0F,
                (System.currentTimeMillis() - openedAt) / 220.0F);
        g.fill(0, 0, width, height, 0x2A06121E);
        int hovered = rowAt(mouseX, mouseY);
        if (hovered >= 0) {
            selected = hovered;
        }
        int x = listX();
        int y = listY();

        // Header above the list.
        g.drawString(font, "転移門  Transfer Gate", x, y - 30,
                argb(0xFFFFFF, p), true);
        g.drawString(font, "解放済み: 第" + unlocked + "層まで（＋1層）",
                x, y - 18, argb(0xC8FFFFFF, p), true);

        // Dark circular gate icon, orange ring (SAO UI rail look).
        int iconCx = x - 30;
        int iconCy = y + ICON_D / 2;
        circle(g, iconCx + 1, iconCy + 2, ICON_D / 2, argb(0, p * 0.35F));
        circle(g, iconCx, iconCy, ICON_D / 2, argb(DARK, p));
        for (int r = 0; r < GLYPH.length; r++) {
            for (int c = 0; c < GLYPH[r].length(); c++) {
                if (GLYPH[r].charAt(c) == '#') {
                    g.fill(iconCx - 6 + c, iconCy - 6 + r,
                            iconCx - 5 + c, iconCy - 5 + r,
                            argb(0xFFFFFF, p));
                }
            }
        }
        // Pointer from icon to the selected pill.
        int selY = y + (selected - scroll) * (ROW_H + ROW_GAP) + ROW_H / 2;
        if (selected >= scroll && selected < scroll + visibleRows()) {
            for (int t = 0; t < 8; t++) {
                g.fill(x - 8 + t, selY - t / 2, x - 7 + t,
                        selY + t / 2 + 1, argb(ORANGE, p));
            }
        }

        // White label pills; selected turns orange.
        for (int i = 0; i < visibleRows(); i++) {
            int row = scroll + i;
            if (row >= rowCount) {
                break;
            }
            int ry = y + i * (ROW_H + ROW_GAP);
            boolean sel = row == selected;
            g.fill(x + 2, ry + 2, x + LIST_W + 2, ry + ROW_H + 2,
                    argb(0, p * 0.30F));
            g.fill(x, ry, x + LIST_W, ry + ROW_H,
                    argb(sel ? ORANGE : PAPER, p * 0.97F));
            int floor = floorOf(row);
            String label = floor == 0 ? "現実世界へ帰還" : names[row];
            String tag = floor == 0 ? "LOG OUT"
                    : floor == current ? "現在地"
                    : floor <= unlocked ? "解放済み" : "次層";
            g.drawString(font, label, x + 10, ry + 7,
                    argb(sel ? 0xFFFFFF : INK, p), false);
            int tagW = font.width(tag);
            g.drawString(font, tag, x + LIST_W - tagW - 8, ry + 7,
                    argb(sel ? 0xFFFFFF : INK_DIM, p), false);
        }
        if (rowCount > visibleRows()) {
            g.drawString(font, "▲▼ ホイールでスクロール", x,
                    y + visibleRows() * (ROW_H + ROW_GAP) + 4,
                    argb(0xC8FFFFFF, p), true);
        }

        // Cascade panel: orange header + white body + travel button.
        int px = x + LIST_W + 14;
        int floor = floorOf(selected);
        String title = floor == 0 ? "現実世界" : names[selected];
        g.fill(px + 2, y + 2, px + PANEL_W + 2, y + ROW_H + 2,
                argb(0, p * 0.30F));
        g.fill(px, y, px + PANEL_W, y + ROW_H, argb(ORANGE, p));
        g.drawString(font, title, px + 10, y + 7, argb(0xFFFFFF, p), false);
        g.fill(px, y + ROW_H, px + PANEL_W, y + 96, argb(PAPER, p * 0.97F));
        String[] lines = floor == 0
                ? new String[]{"アインクラッドから", "ログアウトして帰還する。"}
                : floor == current
                ? new String[]{"いまいる階層。", "転移門広場へ戻る。"}
                : floor <= unlocked
                ? new String[]{"転移門が解放済みの階層。", "クリックで転移する。"}
                : new String[]{"解放済みの1つ上の階層。", "ボスを倒すと次の門が開く。"};
        for (int i = 0; i < lines.length; i++) {
            g.drawString(font, lines[i], px + 10, y + ROW_H + 8 + i * 12,
                    argb(INK, p), false);
        }
        int by = y + 64;
        g.fill(px + 10, by, px + PANEL_W - 10, by + ROW_H, argb(ORANGE, p));
        String btn = floor == 0 ? "[ 帰還 ]" : "[ 転移 ]";
        g.drawString(font, btn,
                px + (PANEL_W - font.width(btn)) / 2, by + 7,
                argb(0xFFFFFF, p), false);

        g.drawCenteredString(font, "クリックで転移 / Escで閉じる",
                width / 2, height - 18, argb(0xFFFFFF, p * 0.8F));
        super.render(g, mouseX, mouseY, partialTick);
    }
}
