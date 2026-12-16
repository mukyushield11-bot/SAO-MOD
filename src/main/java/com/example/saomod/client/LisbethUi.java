package com.example.saomod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * fix489 forge-table / furnace UI, vanilla style. The workshop
 * background image, metal frame, corner plates and the
 * リズベットの鍛冶屋 banner are gone (user instruction); the
 * panel is the vanilla container grey (#C6C6C6) with bevelled
 * edges, sunken slots and dark grey text, like the vanilla
 * anvil / furnace screens. Layout stays 340x224 with the craft
 * slots lower left and the player inventory lower right, so no
 * menu change was needed.
 *
 * <p>The リズベット variants (separate items, same function)
 * get a pink line across the top and under the title, a pink
 * frame on the special slot and pink-tinted buttons; the
 * アインクラッド variants are plain vanilla grey.
 */
public final class LisbethUi {

    public static final int WIDTH = 340;
    public static final int HEIGHT = 224;
    /** Player inventory grid origin, shared by both menus. */
    public static final int INV_X = 168;
    public static final int INV_Y = 138;

    /** Vanilla container panel grey. */
    private static final int PANEL = 0xFFC6C6C6;
    private static final int PANEL_LIGHT = 0xFFFFFFFF;
    private static final int PANEL_DARK = 0xFF555555;
    private static final int SLOT_BG = 0xFF8B8B8B;
    private static final int SLOT_LIGHT = 0xFFFFFFFF;
    private static final int SLOT_DARK = 0xFF373737;
    /** リズベット pink (preview line colour). */
    public static final int PINK = 0xFFF25CA2;
    private static final int PINK_BUTTON = 0xFFB9789B;
    private static final int PINK_BUTTON_HOVER = 0xFFCB8CAF;
    private static final int PINK_BUTTON_OFF = 0xFF9A8B93;

    private LisbethUi() {
    }

    /** Vanilla grey panel; pink top line for リズベット. */
    public static void drawBackground(GuiGraphics g, int x, int y,
                                      boolean lisbeth) {
        g.fill(x, y, x + WIDTH, y + HEIGHT, PANEL);
        // Vanilla bevel: light top/left, dark bottom/right.
        g.fill(x, y, x + WIDTH, y + 1, PANEL_LIGHT);
        g.fill(x, y, x + 1, y + HEIGHT, PANEL_LIGHT);
        g.fill(x, y + HEIGHT - 1, x + WIDTH, y + HEIGHT, PANEL_DARK);
        g.fill(x + WIDTH - 1, y, x + WIDTH, y + HEIGHT, PANEL_DARK);
        g.fill(x + 1, y + HEIGHT - 2, x + WIDTH - 1, y + HEIGHT - 1,
                0xFF8B8B8B);
        g.fill(x + WIDTH - 2, y + 1, x + WIDTH - 1, y + HEIGHT - 1,
                0xFF8B8B8B);
        if (lisbeth) {
            g.fill(x + 1, y + 1, x + WIDTH - 1, y + 4, PINK);
        }
    }

    /** Title top-left like vanilla; pink underline for リズベット. */
    public static void drawTitle(GuiGraphics g, Font font, int x, int y,
                                 Component title, boolean lisbeth) {
        int tx = x + 12;
        int ty = y + (lisbeth ? 10 : 8);
        g.drawString(font, title, tx, ty, 0xFF404040, false);
        if (lisbeth) {
            g.fill(tx, ty + 11, tx + font.width(title) + 24, ty + 13,
                    PINK);
        }
    }

    /** Sunken inset panel behind a slot group. */
    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFFBDBDBD);
        g.fill(x, y, x + w, y + 1, SLOT_DARK);
        g.fill(x, y, x + 1, y + h, SLOT_DARK);
        g.fill(x, y + h - 1, x + w, y + h, PANEL_LIGHT);
        g.fill(x + w - 1, y, x + w, y + h, PANEL_LIGHT);
    }

    /** Inventory panel (lower right), same for both screens. */
    public static void inventoryPanel(GuiGraphics g, int x, int y) {
        panel(g, x + 160, y + 122, 172, 96);
    }

    /** Vanilla sunken slot backdrop; call for every menu slot. */
    public static void slot(GuiGraphics g, int sx, int sy) {
        g.fill(sx - 1, sy - 1, sx + 17, sy + 17, SLOT_BG);
        g.fill(sx - 1, sy - 1, sx + 17, sy, SLOT_DARK);
        g.fill(sx - 1, sy - 1, sx, sy + 17, SLOT_DARK);
        g.fill(sx - 1, sy + 16, sx + 17, sy + 17, SLOT_LIGHT);
        g.fill(sx + 16, sy - 1, sx + 17, sy + 17, SLOT_LIGHT);
    }

    /** Coloured frame around a special slot (result/input/...). */
    public static void slotFrame(GuiGraphics g, int sx, int sy, int color) {
        frame(g, sx - 2, sy - 2, 20, 20, color, 1);
    }

    private static void frame(GuiGraphics g, int x, int y, int w, int h,
                              int color, int t) {
        g.fill(x, y, x + w, y + t, color);
        g.fill(x, y + h - t, x + w, y + h, color);
        g.fill(x, y, x + t, y + h, color);
        g.fill(x + w - t, y, x + w, y + h, color);
    }

    /**
     * Button that stays vanilla grey for アインクラッド and
     * turns pink-tinted for the リズベット variants (preview).
     */
    public static final class ForgeButton extends Button {
        private final boolean pink;

        public ForgeButton(int x, int y, int width, int height,
                           Component message, OnPress onPress,
                           boolean pink) {
            super(x, y, width, height, message, onPress,
                    DEFAULT_NARRATION);
            this.pink = pink;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX,
                                    int mouseY, float partialTick) {
            if (!pink) {
                super.renderWidget(g, mouseX, mouseY, partialTick);
                return;
            }
            int bg = !active ? PINK_BUTTON_OFF
                    : isHoveredOrFocused() ? PINK_BUTTON_HOVER
                            : PINK_BUTTON;
            g.fill(getX(), getY(), getX() + width, getY() + height, bg);
            g.fill(getX(), getY(), getX() + width, getY() + 1,
                    PANEL_LIGHT);
            g.fill(getX(), getY(), getX() + 1, getY() + height,
                    PANEL_LIGHT);
            g.fill(getX(), getY() + height - 1, getX() + width,
                    getY() + height, 0xFF000000);
            g.fill(getX() + width - 1, getY(), getX() + width,
                    getY() + height, 0xFF000000);
            Font font = Minecraft.getInstance().font;
            int textColor = active ? 0xFFFFFFFF : 0xFFD8D0D4;
            g.drawCenteredString(font, getMessage(),
                    getX() + width / 2,
                    getY() + (height - 8) / 2, textColor);
        }
    }
}
