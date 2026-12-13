package com.example.saomod.client;

import com.example.saomod.network.ModNetwork;
import com.example.saomod.race.FairyRace;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * fix158: fairy race selection UI -- 3x3 cards in race colours.
 * Click a card to choose; the server validates and syncs the wings.
 * Opened on first login, with /race, and shows the current race.
 * アルフ is shown greyed out as the reserved rebirth target.
 */
public class RaceSelectScreen extends Screen {

    private static final int CARD_W = 150;
    private static final int CARD_H = 64;
    private static final int GAP = 8;

    public RaceSelectScreen() {
        super(Component.literal("妖精種族を選択"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int gridX() {
        return (width - (CARD_W * 3 + GAP * 2)) / 2;
    }

    private int gridY() {
        return Math.max(48, (height - (CARD_H * 3 + GAP * 2)) / 2);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, "妖精種族を選択", width / 2, gridY() - 34,
                0xFFFFFFFF);
        g.drawCenteredString(font,
                "選ぶと羽がもらえる / ジャンプ2回で飛行 / ステイシアの窓で羽ON/OFF・レベル確認 / G=種族スキル",
                width / 2, gridY() - 20, 0xFFC9A6E8);
        FairyRace current = minecraft != null && minecraft.player != null
                ? FairyWingLayer.raceOf(minecraft.player.getUUID()) : null;
        FairyRace[] races = FairyRace.values();
        for (int i = 0; i < 9; i++) {
            FairyRace race = races[i];
            int x = gridX() + (i % 3) * (CARD_W + GAP);
            int y = gridY() + (i / 3) * (CARD_H + GAP);
            boolean hover = mouseX >= x && mouseX < x + CARD_W
                    && mouseY >= y && mouseY < y + CARD_H;
            int colour = race.colour;
            int bg = hover ? 0xE03A2A55 : 0xC81E1433;
            g.fill(x, y, x + CARD_W, y + CARD_H, bg);
            g.fill(x, y, x + CARD_W, y + 3, 0xFF000000 | colour);
            g.fill(x, y + CARD_H - 2, x + CARD_W, y + CARD_H,
                    0xFF000000 | colour);
            if (race == current) {
                g.renderOutline(x - 1, y - 1, CARD_W + 2, CARD_H + 2,
                        0xFFFFFFFF);
            }
            // Wing mark in the race colour.
            g.fill(x + 8, y + 10, x + 22, y + 14, 0xFF000000 | colour);
            g.fill(x + 12, y + 15, x + 24, y + 18, 0xB0000000 | colour);
            g.drawString(font, race.title + " " + race.displayName,
                    x + 30, y + 8, 0xFFFFFFFF, false);
            g.drawString(font, race.trait, x + 8, y + 26, 0xFFD8C8F0, false);
            g.drawWordWrap(font, Component.literal(race.ability),
                    x + 8, y + 38, CARD_W - 16, 0xFF9A86B8);
        }
        g.drawCenteredString(font,
                "光妖精族アルフはグランドクエスト後の転生先として保留（未実装）",
                width / 2, gridY() + CARD_H * 3 + GAP * 2 + 10, 0xFF8A7AA8);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            FairyRace[] races = FairyRace.values();
            for (int i = 0; i < 9; i++) {
                int x = gridX() + (i % 3) * (CARD_W + GAP);
                int y = gridY() + (i / 3) * (CARD_H + GAP);
                if (mouseX >= x && mouseX < x + CARD_W
                        && mouseY >= y && mouseY < y + CARD_H) {
                    ModNetwork.CHANNEL.sendToServer(
                            new ModNetwork.SelectRacePacket(races[i].ordinal()));
                    onClose();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
