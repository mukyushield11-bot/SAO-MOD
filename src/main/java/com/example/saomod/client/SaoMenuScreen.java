package com.example.saomod.client;

import com.example.saomod.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * fix192: SAO main menu rebuilt after the look of the SAO UI mod
 * (user-supplied jar, visual reference only - no code or assets
 * reused; every glyph below is drawn procedurally). A vertical
 * rail of dark circular icons; the selected icon turns orange and
 * a white label pill extends to its right, with a light cascade
 * panel further right holding the description / guild members and
 * the open action. Opened/closed with the inventory key (E), the
 * game keeps running and the player can keep moving (InvMove).
 */
public class SaoMenuScreen extends Screen {

    private enum Entry {
        EQUIPMENT("装備", "Equipment",
                "インベントリと装備を開く。"),
        STACIA("ステイシアの窓", "Stacia Window",
                "アイテムのクラス・耐久値・オブジェクトレベル確認。羽のON/OFFもここ。"),
        SKILL("スキル", "Skills",
                "スキルツリーと動作別ソードスキルセット、ユニークスキルの進捗。"),
        GGO("GGOカスタマイズ", "GGO Customize",
                "銃のアタッチメント付け替え、装備の強化と修理（クレジット消費）。"),
        GUILD("ギルド", "Guild",
                "オンラインのギルドメンバーとHP。作成・招待などは /guild コマンド。"),
        SYSTEM("システム", "System",
                "バニラのポーズ／設定画面を開く。");

        final String label;
        final String english;
        final String description;

        Entry(String label, String english, String description) {
            this.label = label;
            this.english = english;
            this.description = description;
        }
    }

    // Hand-drawn 13x13 glyphs (white pixels), one per entry.
    private static final String[][] GLYPHS = {
        { // bag (equipment / items)
            ".....###.....",
            "....#...#....",
            "....#...#....",
            "...#######...",
            "..#########..",
            "..##.###.##..",
            "..##.....##..",
            "..##.....##..",
            "..##.....##..",
            "..#########..",
            "...#######...",
            ".............",
            ".............",
        },
        { // person (stacia / profile)
            ".....###.....",
            "....#####....",
            "....#####....",
            ".....###.....",
            ".............",
            "...#######...",
            "..#########..",
            "..#########..",
            ".###########.",
            ".###########.",
            ".............",
            ".............",
            ".............",
        },
        { // star (skills)
            "......#......",
            "......#......",
            ".....###.....",
            ".....###.....",
            ".###########.",
            "..#########..",
            "...#######...",
            "....#####....",
            "...###.###...",
            "..###...###..",
            "..##.....##..",
            ".............",
            ".............",
        },
        { // crosshair (GGO)
            "......#......",
            "......#......",
            "....#####....",
            "...#.....#...",
            "..#.......#..",
            "..#...#...#..",
            ".##..###..##.",
            "..#...#...#..",
            "..#.......#..",
            "...#.....#...",
            "....#####....",
            "......#......",
            "......#......",
        },
        { // banner (guild)
            "...#.........",
            "...########..",
            "...########..",
            "...###..###..",
            "...###..###..",
            "...########..",
            "...########..",
            "...###..###..",
            "...#....#....",
            "...#.........",
            "...#.........",
            "...#.........",
            "...#.........",
        },
        { // gear (system)
            ".....#.#.....",
            "..#..###..#..",
            "...#######...",
            ".#.#######.#.",
            "..#########..",
            ".####...####.",
            ".###.....###.",
            ".####...####.",
            "..#########..",
            ".#.#######.#.",
            "...#######...",
            "..#..###..#..",
            ".....#.#.....",
        },
    };

    private static final int ICON_D = 30;
    private static final int ICON_GAP = 7;
    private static final int LABEL_W = 122;
    private static final int PANEL_W = 168;
    private static final int ROW_H = 23;

    private static final int DARK = 0x2B2F33;
    private static final int ORANGE = 0xF5A400;
    private static final int PAPER = 0xF4F4F4;
    private static final int PAPER_DIM = 0xE2E2E2;
    private static final int INK = 0x2D3741;
    private static final int INK_DIM = 0x6B7680;

    private int selected = 0;
    private final long openedAt = System.currentTimeMillis();

    public SaoMenuScreen() {
        super(Component.literal("SAOメニュー"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int railX() {
        int total = ICON_D + 8 + LABEL_W + 14 + PANEL_W;
        return Math.max(6, (width - total) / 2);
    }

    private int railY() {
        int total = Entry.values().length * (ICON_D + ICON_GAP)
                - ICON_GAP;
        return Math.max(28, (height - total) / 2);
    }

    private int iconY(int index) {
        return railY() + index * (ICON_D + ICON_GAP);
    }

    /** 0..1 slide/fade progress for one icon (staggered). */
    private float progress(int index) {
        long elapsed = System.currentTimeMillis() - openedAt
                - index * 45L;
        if (elapsed <= 0) {
            return 0.0F;
        }
        float t = Math.min(1.0F, elapsed / 180.0F);
        return 1.0F - (1.0F - t) * (1.0F - t);
    }

    private static int argb(int rgb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255)));
        return (a << 24) | rgb;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY,
                       float partialTick) {
        g.fill(0, 0, width, height, 0x2A06121E);
        drawProfile(g);
        Entry[] entries = Entry.values();
        for (int i = 0; i < entries.length; i++) {
            int y = iconY(i);
            if (mouseX >= railX() && mouseX < railX() + ICON_D + 8
                    + LABEL_W && mouseY >= y
                    && mouseY < y + ICON_D) {
                selected = i;
            }
        }
        for (int i = 0; i < entries.length; i++) {
            drawIcon(g, i);
        }
        drawLabel(g);
        drawPanel(g);
        g.drawCenteredString(font,
                "E：閉じる　↑↓：選択　Enter：開く",
                width / 2, height - 18, 0xC8FFFFFF);
        super.render(g, mouseX, mouseY, partialTick);
    }

    /** Small name + HP plate above the rail, SAO HUD style. */
    private void drawProfile(GuiGraphics g) {
        if (minecraft == null || minecraft.player == null) {
            return;
        }
        var player = minecraft.player;
        int x = railX();
        int y = railY() - 24;
        float a = progress(0);
        g.drawString(font, player.getGameProfile().getName()
                + "  Lv." + player.experienceLevel, x + 2, y,
                argb(0xFFFFFF, a), true);
        float frac = player.getMaxHealth() > 0
                ? Math.max(0.0F, Math.min(1.0F,
                        player.getHealth() / player.getMaxHealth()))
                : 0.0F;
        int w = 130;
        // Slanted HP bar: stepped rows, green -> yellow -> red.
        int colour = frac > 0.5F ? 0x7ED321
                : frac > 0.25F ? 0xF5C400 : 0xE8382A;
        for (int r = 0; r < 6; r++) {
            int inset = (5 - r) / 2;
            g.fill(x + inset, y + 11 + r, x + inset + w, y + 12 + r,
                    argb(0x3A3F44, a * 0.85F));
            g.fill(x + inset, y + 11 + r,
                    x + inset + Math.round(w * frac), y + 12 + r,
                    argb(colour, a));
        }
    }

    private void circle(GuiGraphics g, int cx, int cy, int radius,
                        int colour) {
        for (int dy = -radius; dy <= radius; dy++) {
            int half = (int) Math.sqrt(radius * radius - dy * dy);
            g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1,
                    colour);
        }
    }

    private void drawIcon(GuiGraphics g, int index) {
        float p = progress(index);
        if (p <= 0.0F) {
            return;
        }
        int slide = Math.round((1.0F - p) * -26);
        int cx = railX() + ICON_D / 2 + slide;
        int cy = iconY(index) + ICON_D / 2;
        boolean active = index == selected;
        // Soft shadow, then the dark (or orange) disc.
        circle(g, cx + 1, cy + 2, ICON_D / 2, argb(0x000000, p * 0.35F));
        circle(g, cx, cy, ICON_D / 2,
                argb(active ? ORANGE : DARK, p * 0.94F));
        if (active) {
            // Thin white ring around the selected icon.
            for (int i = 0; i < 40; i++) {
                double ang = Math.PI * 2 * i / 40;
                int px = cx + (int) Math.round(
                        Math.cos(ang) * (ICON_D / 2 + 2));
                int py = cy + (int) Math.round(
                        Math.sin(ang) * (ICON_D / 2 + 2));
                g.fill(px, py, px + 1, py + 1, argb(0xFFFFFF, p));
            }
        }
        // Glyph.
        String[] glyph = GLYPHS[index];
        int gx = cx - 6;
        int gy = cy - 6;
        for (int r = 0; r < glyph.length; r++) {
            for (int c = 0; c < glyph[r].length(); c++) {
                if (glyph[r].charAt(c) == '#') {
                    g.fill(gx + c, gy + r, gx + c + 1, gy + r + 1,
                            argb(0xFFFFFF, p));
                }
            }
        }
    }

    /** White label pill extending right from the selected icon. */
    private void drawLabel(GuiGraphics g) {
        float p = progress(selected);
        int x = railX() + ICON_D + 8;
        int y = iconY(selected) + (ICON_D - ROW_H) / 2;
        int w = Math.round(LABEL_W * p);
        if (w < 8) {
            return;
        }
        // Pointer triangle back to the icon.
        for (int t = 0; t < 7; t++) {
            g.fill(x - 7 + t, y + ROW_H / 2 - t,
                    x - 6 + t, y + ROW_H / 2 + t + 1,
                    argb(PAPER, p * 0.97F));
        }
        g.fill(x + 2, y + 2, x + w + 2, y + ROW_H + 2,
                argb(0x000000, p * 0.30F));
        g.fill(x, y, x + w, y + ROW_H, argb(PAPER, p * 0.97F));
        if (p > 0.75F) {
            Entry entry = Entry.values()[selected];
            g.drawString(font, entry.label, x + 10, y + 4,
                    argb(INK, p), false);
            g.drawString(font, entry.english, x + 10, y + 13,
                    argb(INK_DIM, p), false);
        }
    }

    /** Light cascade panel: header row, body rows, action row. */
    private void drawPanel(GuiGraphics g) {
        float p = progress(selected);
        if (p < 0.35F) {
            return;
        }
        float a = Math.min(1.0F, (p - 0.35F) / 0.65F);
        int x = railX() + ICON_D + 8 + LABEL_W + 14
                + Math.round((1.0F - a) * -14);
        int y = iconY(selected);
        Entry entry = Entry.values()[selected];
        // Header (orange) with a left pointer.
        for (int t = 0; t < 7; t++) {
            g.fill(x - 7 + t, y + ROW_H / 2 - t,
                    x - 6 + t, y + ROW_H / 2 + t + 1,
                    argb(ORANGE, a));
        }
        g.fill(x + 2, y + 2, x + PANEL_W + 2, y + ROW_H + 2,
                argb(0x000000, a * 0.30F));
        g.fill(x, y, x + PANEL_W, y + ROW_H, argb(ORANGE, a));
        g.drawString(font, entry.english, x + 10, y + 7,
                argb(0xFFFFFF, a), false);
        // Body.
        int bodyY = y + ROW_H + 2;
        int bodyH = entry == Entry.GUILD ? 108 : 62;
        g.fill(x + 2, bodyY + 2, x + PANEL_W + 2, bodyY + bodyH + 2,
                argb(0x000000, a * 0.25F));
        g.fill(x, bodyY, x + PANEL_W, bodyY + bodyH,
                argb(PAPER, a * 0.96F));
        g.drawWordWrap(font, Component.literal(entry.description),
                x + 10, bodyY + 7, PANEL_W - 20, argb(INK, a));
        if (entry == Entry.GUILD) {
            drawGuildMembers(g, x, bodyY + 42, a);
        }
        // Action row.
        int ay = bodyY + bodyH + 2;
        g.fill(x, ay, x + PANEL_W, ay + ROW_H,
                argb(PAPER_DIM, a * 0.96F));
        g.drawCenteredString(font, entry == Entry.GUILD
                ? "[ /guild ]" : "[ 開く ]",
                x + PANEL_W / 2, ay + 7, argb(INK, a));
    }

    private void drawGuildMembers(GuiGraphics g, int x, int y,
                                  float a) {
        var members = HpHud.members();
        if (members.isEmpty()) {
            g.drawString(font, "メンバー表示なし", x + 10, y,
                    argb(INK_DIM, a), false);
            return;
        }
        for (HpHud.Member member : members) {
            if (y > iconY(selected) + ROW_H + 2 + 108 - 18) {
                break;
            }
            g.drawString(font, member.name(), x + 10, y,
                    argb(INK, a), false);
            float frac = member.maxHealth() > 0
                    ? Math.max(0.0F, Math.min(1.0F,
                            member.health() / member.maxHealth()))
                    : 0.0F;
            int bw = PANEL_W - 20;
            g.fill(x + 10, y + 10, x + 10 + bw, y + 14,
                    argb(0xC9CED4, a));
            g.fill(x + 10, y + 10, x + 10 + Math.round(bw * frac),
                    y + 14, argb(0x7ED321, a));
            y += 19;
        }
    }

    private void activate(Entry entry) {
        if (minecraft == null || minecraft.player == null) {
            return;
        }
        switch (entry) {
            case EQUIPMENT -> InvMoveClient.openVanillaInventory();
            case STACIA -> ModNetwork.CHANNEL.sendToServer(
                    new ModNetwork.OpenStaciaPacket());
            case SKILL -> {
                StaciaScreen.requestSkillPage();
                ModNetwork.CHANNEL.sendToServer(
                        new ModNetwork.OpenStaciaPacket());
            }
            case GGO -> ModNetwork.CHANNEL.sendToServer(
                    new ModNetwork.OpenGgoPacket());
            case GUILD -> {
                // Panel only; keep the menu open.
            }
            case SYSTEM -> minecraft.setScreen(new PauseScreen(true));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY,
                                int button) {
        if (button == 0) {
            Entry[] entries = Entry.values();
            for (int i = 0; i < entries.length; i++) {
                int y = iconY(i);
                if (mouseX >= railX() - 2
                        && mouseX < railX() + ICON_D + 8 + LABEL_W
                        && mouseY >= y && mouseY < y + ICON_D) {
                    selected = i;
                    activate(entries[i]);
                    return true;
                }
            }
            // Cascade panel action row.
            int px = railX() + ICON_D + 8 + LABEL_W + 14;
            int bodyH = entries[selected] == Entry.GUILD ? 108 : 62;
            int ay = iconY(selected) + ROW_H + 2 + bodyH + 2;
            if (mouseX >= px && mouseX < px + PANEL_W
                    && mouseY >= ay && mouseY < ay + ROW_H) {
                activate(entries[selected]);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode,
                              int modifiers) {
        if (minecraft != null
                && minecraft.options.keyInventory.matches(keyCode,
                        scanCode)) {
            onClose();
            return true;
        }
        Entry[] entries = Entry.values();
        if (keyCode == GLFW.GLFW_KEY_UP) {
            selected = (selected + entries.length - 1)
                    % entries.length;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DOWN) {
            selected = (selected + 1) % entries.length;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER
                || keyCode == GLFW.GLFW_KEY_KP_ENTER
                || keyCode == GLFW.GLFW_KEY_RIGHT) {
            activate(entries[selected]);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
