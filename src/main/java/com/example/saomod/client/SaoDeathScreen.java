package com.example.saomod.client;

import java.util.List;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * fix168: SAO-style death screen, replacing the vanilla red
 * "You died!" screen (hooked in {@link ClientSetup} via
 * {@code ScreenEvent.Opening}).
 *
 * <p>Look: dark system-window panel over a navy/black field, the
 * avatar shattering into drifting blue polygon shards (the SAO death
 * effect), a depleted HP gauge, and a system readout of player /
 * cause of death / score / death coordinates / level. The respawn
 * and title buttons, their 1-second anti-misclick delay, the
 * hardcore spectate variant and the title-screen confirmation are
 * all inherited from vanilla {@link DeathScreen} -- only the
 * rendering and button placement change.
 */
public class SaoDeathScreen extends DeathScreen {

    private final Component causeOfDeath;
    private final boolean hardcore;
    private long openedAtMs;
    private boolean opened;

    public SaoDeathScreen(Component causeOfDeath, boolean hardcore) {
        super(causeOfDeath, hardcore);
        this.causeOfDeath = causeOfDeath;
        this.hardcore = hardcore;
    }

    // ---- layout (shared by init button placement and render) ----

    private int panelW() {
        return Math.min(360, width - 32);
    }

    private int panelH() {
        return height >= 340 ? 178 : 146;
    }

    private int panelX() {
        return (width - panelW()) / 2;
    }

    private int panelY() {
        return Math.max(10, (height - (panelH() + 66)) / 2);
    }

    @Override
    protected void init() {
        super.init(); // vanilla buttons + delay state
        if (!opened) {
            opened = true;
            openedAtMs = System.currentTimeMillis();
        }
        // Move the inherited respawn / title buttons under the panel.
        int buttonW = Math.min(220, width - 32);
        int x = (width - buttonW) / 2;
        int y = panelY() + panelH() + 12;
        int index = 0;
        for (GuiEventListener child : children()) {
            if (child instanceof Button button) {
                button.setWidth(buttonW);
                button.setX(x);
                button.setY(y + index * 26);
                index++;
            }
        }
    }

    // DeathScreen.mouseClicked hit-tests the cause text at the
    // vanilla position; our layout differs, so dispatch to widgets
    // directly (buttons keep their vanilla actions).
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (GuiEventListener child : children()) {
            if (child.mouseClicked(mouseX, mouseY, button)) {
                setFocused(child);
                if (button == 0) {
                    setDragging(true);
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY,
                       float partialTick) {
        long now = System.currentTimeMillis();
        float fadeIn = Math.min(1.0F, (now - openedAtMs) / 700.0F);
        drawBackground(g, now, fadeIn);
        drawPanel(g, fadeIn);
        for (Renderable renderable : renderables) {
            renderable.render(g, mouseX, mouseY, partialTick);
        }
    }

    private void drawBackground(GuiGraphics g, long now, float fadeIn) {
        // Navy-to-black field with a fading red tint (the hit that
        // killed you), faint system grid over it.
        g.fillGradient(0, 0, width, height, 0xFF0B1626, 0xFF02040A);
        int redAlpha = (int) (90 * (1.0F - fadeIn) + 28);
        g.fillGradient(0, 0, width, height,
                (redAlpha << 24) | 0x5A0A12, 0x00000000);
        int grid = 0x142EE6C8;
        for (int x = 0; x < width; x += 32) {
            g.fill(x, 0, x + 1, height, grid);
        }
        for (int y = 0; y < height; y += 32) {
            g.fill(0, y, width, y + 1, grid);
        }
        drawShards(g, now);
    }

    /** Avatar shattering: blue polygon shards drifting out from the
     *  screen centre and fading, looping deterministically. */
    private void drawShards(GuiGraphics g, long now) {
        Random random = new Random(168168L);
        int cx = width / 2;
        int cy = height / 2 - 10;
        double maxDist = Math.max(width, height) * 0.62;
        for (int i = 0; i < 80; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double speed = 14.0 + random.nextDouble() * 42.0; // px/s
            double offset = random.nextDouble() * maxDist;
            int size = 2 + random.nextInt(5);
            int colour = switch (random.nextInt(4)) {
                case 0 -> 0x9FE8FF;
                case 1 -> 0x2EE6C8;
                case 2 -> 0x5AB8FF;
                default -> 0xE8FBFF;
            };
            double dist = (offset + now / 1000.0 * speed) % maxDist;
            double progress = dist / maxDist;
            int alpha = (int) (210 * Math.sin(Math.PI
                    * Math.min(1.0, progress * 1.15)));
            if (alpha <= 4) {
                continue;
            }
            int x = cx + (int) (Math.cos(angle) * dist);
            int y = cy + (int) (Math.sin(angle) * dist * 0.72)
                    - (int) (progress * 26); // shards float upward
            int argb = (alpha << 24) | colour;
            // Diamond shard, drawn as horizontal strips.
            for (int dy = -size; dy <= size; dy++) {
                int half = size - Math.abs(dy);
                g.fill(x - half, y + dy, x + half + 1, y + dy + 1, argb);
            }
        }
    }

    private void drawPanel(GuiGraphics g, float fadeIn) {
        int x = panelX();
        int y = panelY();
        int w = panelW();
        int h = panelH();
        int alpha = (int) (255 * fadeIn);
        int border = (alpha << 24) | 0x2EE6C8;
        int panel = ((int) (216 * fadeIn) << 24) | 0x0A1420;
        g.fill(x, y, x + w, y + h, panel);
        g.renderOutline(x, y, w, h, border);
        g.renderOutline(x + 3, y + 3, w - 6, h - 6,
                ((int) (110 * fadeIn) << 24) | 0x2EE6C8);
        // Corner brackets, system-window style.
        int corner = (alpha << 24) | 0xE8FBFF;
        int len = 14;
        g.fill(x - 2, y - 2, x + len, y, corner);
        g.fill(x - 2, y - 2, x, y + len, corner);
        g.fill(x + w - len, y - 2, x + w + 2, y, corner);
        g.fill(x + w, y - 2, x + w + 2, y + len, corner);
        g.fill(x - 2, y + h, x + len, y + h + 2, corner);
        g.fill(x - 2, y + h - len, x, y + h + 2, corner);
        g.fill(x + w - len, y + h, x + w + 2, y + h + 2, corner);
        g.fill(x + w, y + h - len, x + w + 2, y + h + 2, corner);

        int cx = width / 2;
        int textAlpha = alpha << 24;
        // Header strip.
        g.drawCenteredString(font, "S Y S T E M   W I N D O W", cx, y + 9,
                textAlpha | 0x7FD8CC);
        g.fill(x + 14, y + 21, x + w - 14, y + 22,
                ((int) (150 * fadeIn) << 24) | 0x2EE6C8);

        // Title, scaled up, white over a red offset shadow.
        String title = hardcore ? "GAME OVER" : "YOU ARE DEAD";
        g.pose().pushPose();
        g.pose().translate(cx, y + 30, 0);
        float scale = w >= 320 ? 2.3F : 1.8F;
        g.pose().scale(scale, scale, 1.0F);
        g.drawCenteredString(font, title, 1, 1, textAlpha | 0xC81E2E);
        g.drawCenteredString(font, title, 0, 0, textAlpha | 0xFFFFFF);
        g.pose().popPose();
        g.drawCenteredString(font,
                hardcore ? "アバターは消滅しました" : "HPが0になりました",
                cx, y + 58, textAlpha | 0xFF9AA8);

        // Depleted HP gauge.
        int barX = x + 24;
        int barW = w - 48;
        int barY = y + 72;
        float maxHp = minecraft != null && minecraft.player != null
                ? minecraft.player.getMaxHealth() : 20.0F;
        g.drawString(font, "HP", barX, barY - 1, textAlpha | 0xE8FBFF,
                false);
        String hpText = "0 / " + (int) maxHp;
        g.drawString(font, hpText, barX + barW - font.width(hpText),
                barY - 1, textAlpha | 0xFF5566, false);
        int gaugeX = barX + 22;
        int gaugeW = barW - 22 - font.width(hpText) - 8;
        g.renderOutline(gaugeX - 1, barY - 1, gaugeW + 2, 9,
                textAlpha | 0xC81E2E);
        g.fill(gaugeX, barY, gaugeX + gaugeW, barY + 7,
                ((int) (200 * fadeIn) << 24) | 0x2A0508);
        for (int i = 1; i < 10; i++) {
            int tickX = gaugeX + gaugeW * i / 10;
            g.fill(tickX, barY, tickX + 1, barY + 7,
                    ((int) (140 * fadeIn) << 24) | 0xC81E2E);
        }

        // System readout rows.
        int rowY = barY + 18;
        int labelX = x + 24;
        int valueX = x + 92;
        int labelColour = textAlpha | 0x7FD8CC;
        int valueColour = textAlpha | 0xE8FBFF;
        if (minecraft != null && minecraft.player != null) {
            var player = minecraft.player;
            g.drawString(font, "プレイヤー", labelX, rowY, labelColour,
                    false);
            g.drawString(font, player.getName().getString(), valueX,
                    rowY, valueColour, false);
            rowY += 13;
            g.drawString(font, "死因", labelX, rowY, labelColour, false);
            List<FormattedCharSequence> lines = font.split(causeOfDeath,
                    x + w - 24 - valueX);
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                g.drawString(font, lines.get(i), valueX, rowY,
                        valueColour, false);
                rowY += 11;
            }
            if (lines.size() <= 1) {
                rowY += 2;
            }
            g.drawString(font, "スコア", labelX, rowY, labelColour,
                    false);
            g.drawString(font, String.valueOf(player.getScore()),
                    valueX, rowY, valueColour, false);
            g.drawString(font, "レベル", valueX + 110, rowY, labelColour,
                    false);
            g.drawString(font, String.valueOf(player.experienceLevel),
                    valueX + 152, rowY, valueColour, false);
            rowY += 13;
            g.drawString(font, "座標", labelX, rowY, labelColour, false);
            var pos = player.blockPosition();
            g.drawString(font,
                    pos.getX() + " / " + pos.getY() + " / " + pos.getZ(),
                    valueX, rowY, valueColour, false);
        }
    }
}
