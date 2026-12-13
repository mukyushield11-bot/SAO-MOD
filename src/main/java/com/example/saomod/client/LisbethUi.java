package com.example.saomod.client;

import com.example.saomod.SaoMod;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * fix135 リズベットの鍛冶屋 UI background, shared by the anvil
 * and furnace screens. The background is the user's workshop
 * image (image-b995a86f.png, downscaled to 1024x576); the second
 * image (image-ab79de28.png) was the layout reference only --
 * banner, frame, panels, slots and buttons are real UI drawn
 * over it in code, nothing is baked into the texture.
 *
 * <p>Panel is 340x224 (same size as StaciaScreen). The image is
 * side-cropped via UV (u 75..949 of 1024) so it fills the panel
 * without stretching. Craft slots sit on a translucent panel at
 * the lower left, the player inventory at the lower right, like
 * the reference mock.
 */
public final class LisbethUi {

    public static final int WIDTH = 340;
    public static final int HEIGHT = 224;
    /** Player inventory grid origin, shared by both menus. */
    public static final int INV_X = 168;
    public static final int INV_Y = 138;

    private static final ResourceLocation BACKGROUND =
            new ResourceLocation(SaoMod.MOD_ID,
                    "textures/gui/lisbeth_blacksmith.png");
    private static final int TEX_W = 1024;
    private static final int TEX_H = 576;
    private static final int CROP_U = 75;
    private static final int CROP_W = 874;

    private static final int PANEL = 0xA50A1420;
    private static final int PANEL_EDGE = 0xC8788C96;
    private static final int SLOT_BG = 0xBE333F4A;
    private static final int SLOT_EDGE = 0xFF141A20;
    private static final int METAL = 0xFF3A4148;
    private static final int METAL_LIGHT = 0xFF5A626A;
    private static final int METAL_DARK = 0xFF282E34;

    private LisbethUi() {
    }

    /** Background image + metal frame with corner plates. */
    public static void drawBackground(GuiGraphics g, int x, int y,
                                      int accent) {
        g.blit(BACKGROUND, x, y, WIDTH, HEIGHT,
                CROP_U, 0, CROP_W, TEX_H, TEX_W, TEX_H);
        // Slight dark wash so translucent panels/text stay readable.
        g.fill(x, y, x + WIDTH, y + HEIGHT, 0x30000000);
        // Metal frame (reference mock): 3px outer, accent inner line.
        frame(g, x, y, WIDTH, HEIGHT, METAL, 3);
        frame(g, x + 3, y + 3, WIDTH - 6, HEIGHT - 6, accent, 1);
        corner(g, x, y);
        corner(g, x + WIDTH - 16, y);
        corner(g, x, y + HEIGHT - 16);
        corner(g, x + WIDTH - 16, y + HEIGHT - 16);
    }

    private static void corner(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 16, y + 16, METAL_LIGHT);
        frame(g, x, y, 16, 16, METAL_DARK, 1);
        g.fill(x + 6, y + 6, x + 10, y + 10, METAL_DARK);
    }

    /** Title plaque at the top centre, like the reference mock. */
    public static void drawBanner(GuiGraphics g, Font font, int x, int y,
                                  Component subtitle, int accent) {
        int bx = x + 95;
        int by = y + 4;
        g.fill(bx, by, bx + 150, by + 26, 0xEB343A40);
        frame(g, bx, by, 150, 26, 0xFF8C969E, 1);
        Component title = Component.literal("リズベットの鍛冶屋");
        g.drawString(font, title,
                bx + (150 - font.width(title)) / 2, by + 3,
                0xFFFFFFFF, true);
        g.drawString(font, subtitle,
                bx + (150 - font.width(subtitle)) / 2, by + 15,
                accent, true);
    }

    /** Translucent panel behind a slot group. */
    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, PANEL);
        frame(g, x, y, w, h, PANEL_EDGE, 1);
    }

    /** Inventory panel (lower right), same for both screens. */
    public static void inventoryPanel(GuiGraphics g, int x, int y) {
        panel(g, x + 160, y + 122, 172, 96);
    }

    /** Slot backdrop; call for every menu slot. */
    public static void slot(GuiGraphics g, int sx, int sy) {
        g.fill(sx - 1, sy - 1, sx + 17, sy + 17, SLOT_BG);
        frame(g, sx - 1, sy - 1, 18, 18, SLOT_EDGE, 1);
    }

    /** Coloured frame around a special slot (result/hammer/...). */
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
}
