package com.example.saomod.client;

import com.example.saomod.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

/**
 * fix189: SAO main menu, opened with the inventory key (E by
 * default) instead of the vanilla inventory, and closed with the
 * same key (see {@link InvMoveClient}). White cards with an orange
 * highlight, after the user's SAO UI reference (no Welcome banner).
 * Entries route to the existing screens: vanilla inventory
 * (equipment), ステイシアの窓 (item page / SKILL page), the GGO
 * CUSTOMIZE GUI, a guild panel (members from the HP HUD sync) and
 * the vanilla pause/system screen. The game keeps running and the
 * player can keep moving while it is open (InvMoveClient).
 */
public class SaoMenuScreen extends Screen {

    private enum Entry {
        EQUIPMENT("i", "装備", "Equipment",
                "インベントリと装備を開く。Sタブでステイシアの窓、GタブでGGOカスタマイズにも行ける。"),
        STACIA("S", "ステイシアの窓", "Stacia Window",
                "アイテムを置いてクラス・耐久値・オブジェクトレベルを確認。羽のON/OFFもここ。"),
        SKILL("★", "スキル", "Skills",
                "スキルツリーと動作別ソードスキルセット、ユニークスキルの進捗。"),
        GGO("G", "GGOカスタマイズ", "GGO Customize",
                "銃のアタッチメント付け替え、装備の強化と修理（クレジット消費）。"),
        GUILD("!", "ギルド", "Guild",
                "オンラインのギルドメンバーとHP。作成・招待などは /guild コマンド。"),
        SYSTEM("≡", "システム", "System",
                "バニラのポーズ／設定画面を開く。");

        final String icon;
        final String label;
        final String english;
        final String description;

        Entry(String icon, String label, String english,
              String description) {
            this.icon = icon;
            this.label = label;
            this.english = english;
            this.description = description;
        }
    }

    private static final int CARD_W = 96;
    private static final int MENU_W = 150;
    private static final int DETAIL_W = 138;
    private static final int GAP = 12;
    private static final int TOTAL_W = CARD_W + GAP + MENU_W + GAP
            + DETAIL_W;
    private static final int PANEL_H = 196;
    private static final int ROW_H = 26;
    private static final int ROW_GAP = 4;

    private static final int WHITE = 0xF2FCFCFC;
    private static final int WHITE_DIM = 0xE8F0F3F6;
    private static final int ORANGE = 0xFFFFB000;
    private static final int INK = 0xFF2D3741;
    private static final int INK_DIM = 0xFF64707C;
    private static final int ICON_BG = 0xFF46505A;

    private int selected = 0;

    public SaoMenuScreen() {
        super(Component.literal("SAOメニュー"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int startX() {
        return Math.max(4, (width - TOTAL_W) / 2);
    }

    private int startY() {
        return Math.max(10, (height - PANEL_H - 18) / 2);
    }

    private int menuX() {
        return startX() + CARD_W + GAP;
    }

    private int rowY(int index) {
        return startY() + index * (ROW_H + ROW_GAP);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY,
                       float partialTick) {
        // Translucent dim only: the world (and movement) stays visible.
        g.fill(0, 0, width, height, 0x38081A2A);
        int x = startX();
        int y = startY();
        drawPlayerCard(g, x, y);
        drawMenu(g, mouseX, mouseY);
        drawDetail(g, x + CARD_W + GAP + MENU_W + GAP, y);
        g.drawCenteredString(font,
                "E：閉じる　↑↓：選択　Enter：開く　WASD：移動したまま操作可",
                width / 2, y + PANEL_H + 6, 0xE8FFFFFF);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void card(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 3, y + 4, x + w + 3, y + h + 4, 0x40000000);
        g.fill(x, y, x + w, y + h, WHITE);
    }

    private void drawPlayerCard(GuiGraphics g, int x, int y) {
        card(g, x, y, CARD_W, PANEL_H);
        if (minecraft == null || minecraft.player == null) {
            return;
        }
        var player = minecraft.player;
        String name = player.getGameProfile().getName();
        g.drawCenteredString(font, name, x + CARD_W / 2, y + 8, INK);
        g.fill(x + 10, y + 22, x + CARD_W - 10, y + 23, 0xFFB4BEC8);
        // Skin face (base + hat layer) in a pale circle.
        int face = 48;
        int fx = x + (CARD_W - face) / 2;
        int fy = y + 32;
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * 2 * i / 24;
            int px = x + CARD_W / 2 + (int) Math.round(Math.cos(a) * 34);
            int py = fy + face / 2 + (int) Math.round(Math.sin(a) * 34);
            g.fill(px - 1, py - 1, px + 2, py + 2, 0xFFC6D2DC);
        }
        ResourceLocation skin = player.getSkinTextureLocation();
        g.blit(skin, fx, fy, face, face, 8.0F, 8.0F, 8, 8, 64, 64);
        g.blit(skin, fx, fy, face, face, 40.0F, 8.0F, 8, 8, 64, 64);
        // Footer: level + HP bar (no Welcome banner, per instruction).
        g.fill(x, y + PANEL_H - 52, x + CARD_W, y + PANEL_H, WHITE_DIM);
        g.drawCenteredString(font, "Lv. " + player.experienceLevel,
                x + CARD_W / 2, y + PANEL_H - 46, INK);
        float frac = player.getMaxHealth() > 0
                ? Math.max(0.0F, Math.min(1.0F,
                        player.getHealth() / player.getMaxHealth()))
                : 0.0F;
        int barX = x + 10;
        int barW = CARD_W - 20;
        int barY = y + PANEL_H - 32;
        g.fill(barX, barY, barX + barW, barY + 7, 0xFFDCE2E8);
        int hpColour = frac > 0.5F ? 0xFF58C832
                : frac > 0.25F ? 0xFFF2C41C : 0xFFF04438;
        g.fill(barX, barY, barX + Math.round(barW * frac), barY + 7,
                hpColour);
        g.drawCenteredString(font,
                (int) Math.ceil(player.getHealth()) + " / "
                        + (int) player.getMaxHealth(),
                x + CARD_W / 2, y + PANEL_H - 20, INK_DIM);
    }

    private void drawMenu(GuiGraphics g, int mouseX, int mouseY) {
        int x = menuX();
        Entry[] entries = Entry.values();
        for (int i = 0; i < entries.length; i++) {
            int y = rowY(i);
            boolean hover = mouseX >= x && mouseX < x + MENU_W
                    && mouseY >= y && mouseY < y + ROW_H;
            if (hover) {
                selected = i;
            }
            boolean active = i == selected;
            g.fill(x + 2, y + 3, x + MENU_W + 2, y + ROW_H + 3,
                    0x30000000);
            g.fill(x, y, x + MENU_W, y + ROW_H,
                    active ? ORANGE : WHITE);
            if (active) {
                // Cascade arrow pointing at the detail panel.
                for (int t = 0; t < 8; t++) {
                    g.fill(x + MENU_W + t, y + ROW_H / 2 - 6 + t,
                            x + MENU_W + t + 1,
                            y + ROW_H / 2 + 7 - t, ORANGE);
                }
            }
            // Icon disc.
            int cx = x + 16;
            int cy = y + ROW_H / 2;
            for (int dy = -8; dy <= 8; dy++) {
                int half = (int) Math.sqrt(64 - dy * dy);
                g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1,
                        ICON_BG);
            }
            g.drawCenteredString(font, entries[i].icon, cx, cy - 4,
                    0xFFFFFFFF);
            g.drawString(font, entries[i].label, x + 30, y + 5,
                    active ? 0xFFFFFFFF : INK, false);
            g.drawString(font, entries[i].english, x + 30, y + 15,
                    active ? 0xFFFFF0D0 : INK_DIM, false);
        }
    }

    private void drawDetail(GuiGraphics g, int x, int y) {
        card(g, x, y, DETAIL_W, PANEL_H);
        Entry entry = Entry.values()[selected];
        g.drawCenteredString(font, entry.label, x + DETAIL_W / 2,
                y + 10, INK);
        g.drawCenteredString(font, entry.english.toUpperCase(),
                x + DETAIL_W / 2, y + 22, INK_DIM);
        g.fill(x + 10, y + 36, x + DETAIL_W - 10, y + 37, 0xFFB4BEC8);
        g.drawWordWrap(font, Component.literal(entry.description),
                x + 10, y + 44, DETAIL_W - 20, INK_DIM);
        if (entry == Entry.GUILD) {
            int ly = y + 96;
            var members = HpHud.members();
            if (members.isEmpty()) {
                g.drawString(font, "メンバー表示なし", x + 10, ly,
                        INK_DIM, false);
                g.drawString(font, "/guild list で確認", x + 10, ly + 12,
                        INK_DIM, false);
            } else {
                for (HpHud.Member member : members) {
                    if (ly > y + PANEL_H - 34) {
                        break;
                    }
                    g.drawString(font, member.name(), x + 10, ly, INK,
                            false);
                    float frac = member.maxHealth() > 0
                            ? Math.max(0.0F, Math.min(1.0F,
                                    member.health() / member.maxHealth()))
                            : 0.0F;
                    int bw = DETAIL_W - 20;
                    g.fill(x + 10, ly + 10, x + 10 + bw, ly + 14,
                            0xFFDCE2E8);
                    g.fill(x + 10, ly + 10,
                            x + 10 + Math.round(bw * frac), ly + 14,
                            0xFF58C832);
                    ly += 20;
                }
            }
        }
        // Open button (the whole row is clickable too).
        int bx = x + 14;
        int by = y + PANEL_H - 28;
        int bw = DETAIL_W - 28;
        g.renderOutline(bx, by, bw, 18, ORANGE);
        g.drawCenteredString(font, "[ 開く ]", x + DETAIL_W / 2,
                by + 5, 0xFFE68C00);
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
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int x = menuX();
            Entry[] entries = Entry.values();
            for (int i = 0; i < entries.length; i++) {
                int y = rowY(i);
                if (mouseX >= x && mouseX < x + MENU_W
                        && mouseY >= y && mouseY < y + ROW_H) {
                    selected = i;
                    activate(entries[i]);
                    return true;
                }
            }
            // Detail [開く] button.
            int dx = startX() + CARD_W + GAP + MENU_W + GAP;
            int by = startY() + PANEL_H - 28;
            if (mouseX >= dx + 14 && mouseX < dx + DETAIL_W - 14
                    && mouseY >= by && mouseY < by + 18) {
                activate(entries[selected]);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (minecraft != null
                && minecraft.options.keyInventory.matches(keyCode,
                        scanCode)) {
            onClose();
            return true;
        }
        Entry[] entries = Entry.values();
        if (keyCode == GLFW.GLFW_KEY_UP) {
            selected = (selected + entries.length - 1) % entries.length;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DOWN) {
            selected = (selected + 1) % entries.length;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER
                || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            activate(entries[selected]);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
