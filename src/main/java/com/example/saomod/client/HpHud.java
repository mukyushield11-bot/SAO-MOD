package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.world.WorldKind;
import com.mojang.blaze3d.systems.RenderSystem;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix268: own HP bar shape after the reference
 * (image-7c02f268.png): a separate left tab with a C-shaped notch
 * cut out of its left side, name inside the frame, and a lime bar
 * whose lower half steps up diagonally partway across so the
 * right half of the bar is thin. The frame's right end comes to
 * a point; two plates overlap the bottom-right ("HP/ max" and
 * "LV. n").
 * fix271: colours matched to the SAO menu UI (SaoMenuScreen):
 * white paper frame, orange accent tab, #888 text, grey plates,
 * slot-grey bar outline. HP fill keeps green/yellow/red states.
 * Online guild members are listed below in smaller bars of the
 * same style (synced by the server, GuildHpSync / GuildHpPacket).
 * fix504: always ON (the empty-hand right-click toggle is gone;
 * that input now opens the ALO rune ring).
 * fix505: in Aincrad (every floor, and again on returning from
 * ALO) the HP bar is the user's redrawn translucent silver-frame
 * texture (aincrad_hp_bar.png, used unmodified, UV per the
 * supplied UV_MAP.txt) with a date/time line above it. The bar
 * skin is chosen by the dimension the player is in (WorldKind),
 * never by floor or progression. ALO / GGO / Underworld skins
 * are not implemented yet, so those dimensions (and OTHER) keep
 * the fix271 drawing below unchanged.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class HpHud {

    public record Member(String name, float health, float maxHealth,
                         int level) {
    }

    private static final int MAX_MEMBERS = 6;
    /** Total width incl. the left notch tab (fix262: 164). */
    static final int BAR_W = 168;
    /** Frame height. */
    private static final int FRAME_H = 18;
    // fix271: SAO menu UI palette (SaoMenuScreen ORANGE / PAPER /
    // TEXT / DISC / SLOT / PANEL_GREY).
    private static final int FRAME = 0xE6FFFFFF;
    private static final int FRAME_DARK = 0xE68E8E8E;
    private static final int FRAME_LIGHT = 0xE6FFFFFF;
    private static final int ACCENT = 0xE6E8A33D;
    private static final int TEXT = 0xFF888888;
    private static final int PLATE = 0xE6BDBDBD;
    private static final int PLATE_TEXT = 0xFF4A4A4A;
    // fix505: Aincrad texture bar (user-supplied, unmodified).
    private static final ResourceLocation AINCRAD_TEX =
            new ResourceLocation(SaoMod.MOD_ID,
                    "textures/gui/aincrad_hp_bar.png");
    private static final int AINCRAD_W = 236;
    private static final int AINCRAD_H = 38;
    /** Date line above the frame (frame top sits at y=6+13). */
    private static final int AINCRAD_DATE_H = 13;
    private static final int AINCRAD_TEXT = 0xFF2D3C50;
    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static List<Member> members = List.of();
    private static float shownFrac = -1.0F;

    private HpHud() {
    }

    /** fix504: HP bar is always on. */
    public static boolean isEnabled() {
        return true;
    }

    /** fix189: guild panel in the SAO menu. */
    public static List<Member> members() {
        return members;
    }

    public static void setMembers(List<Member> list) {
        members = list == null ? List.of() : List.copyOf(list);
    }

    /** Pixels occupied from y=6, so the gauge and the target
     *  indicator can sit below instead of overlapping. */
    public static int height() {
        Minecraft mc = Minecraft.getInstance();
        boolean aincrad = mc.player != null
                && WorldKind.of(mc.player) == WorldKind.AINCRAD;
        int h = aincrad ? AINCRAD_DATE_H + AINCRAD_H + 3
                : FRAME_H + 10;
        int shown = Math.min(members.size(), MAX_MEMBERS);
        h += shown * 12;
        if (members.size() > MAX_MEMBERS) {
            h += 10;
        }
        return h + 4;
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("hp_bar",
                (gui, guiGraphics, partialTick, screenWidth, screenHeight) ->
                        draw(guiGraphics));
    }

    private static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null
                || mc.options.hideGui || mc.screen != null
                || !mc.player.isAlive() || mc.player.isSpectator()) {
            return;
        }
        int x = 6;
        int y = 6;
        float max = Math.max(1.0F, mc.player.getMaxHealth());
        float hp = Math.max(0.0F, mc.player.getHealth());
        float frac = Math.min(1.0F, hp / max);
        if (shownFrac < 0.0F) {
            shownFrac = frac;
        }
        shownFrac += (frac - shownFrac) * 0.2F;
        if (Math.abs(frac - shownFrac) < 0.005F) {
            shownFrac = frac;
        }

        if (WorldKind.of(mc.player) == WorldKind.AINCRAD) {
            drawAincrad(g, mc, x, y, hp, max, frac);
            return;
        }
        frame(g, x, y, BAR_W, FRAME_H);
        drawFit(g, mc, mc.player.getGameProfile().getName(),
                x + 14, y + 5, 42, TEXT);
        bar(g, x + 58, y + 4, BAR_W - 68, 10, frac, shownFrac);

        String numbers = (int) Math.ceil(hp) + "/ " + (int) max;
        String level = "LV. " + mc.player.experienceLevel;
        int lvW = mc.font.width(level) + 10;
        int numW = mc.font.width(numbers) + 12;
        int py = y + FRAME_H - 4;
        plate(g, x + BAR_W - lvW - 8, py, lvW, 12);
        g.drawString(mc.font, level, x + BAR_W - lvW - 3, py + 2,
                PLATE_TEXT, false);
        plate(g, x + BAR_W - lvW - 9 - numW, py, numW, 12);
        g.drawString(mc.font, numbers,
                x + BAR_W - lvW - 9 - numW + 6, py + 2,
                PLATE_TEXT, false);

        drawMembers(g, mc, x, py + 15);
    }

    /**
     * fix505: Aincrad HP bar from the user's texture, unmodified.
     * Frame u0 v0 236x38 (left C-notch tab + HP/LV plates), fill
     * at frameX+58, frameY+7 clipped to (int)(164 * hpFrac):
     * green >=50% (u58 v44), yellow 20-50% (u58 v64), red <20%
     * (u58 v84), each 164x12. Date/time above the frame, name in
     * x20..54, HP numbers centred on the x150..196 plate, LV on
     * the x205..228 plate. Guild mini bars below keep the
     * existing drawing (no texture supplied for them).
     */
    private static void drawAincrad(GuiGraphics g, Minecraft mc,
                                    int x, int y, float hp,
                                    float max, float frac) {
        g.drawString(mc.font,
                LocalDateTime.now().format(DATE_FMT),
                x + 2, y, 0xFFFFFFFF, true);
        int fy = y + AINCRAD_DATE_H;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(AINCRAD_TEX, x, fy, 0.0F, 0.0F,
                AINCRAD_W, AINCRAD_H, 256, 128);
        int fillW = (int) (164 * frac);
        if (fillW > 0) {
            int v = frac >= 0.5F ? 44 : frac >= 0.2F ? 64 : 84;
            g.blit(AINCRAD_TEX, x + 58, fy + 7, 58.0F, (float) v,
                    fillW, 12, 256, 128);
        }
        // Leave blending enabled: that is the vanilla HUD state
        // other overlays expect (Codex review, fix505).
        drawFit(g, mc, mc.player.getGameProfile().getName(),
                x + 20, fy + 9, 36, AINCRAD_TEXT);
        String numbers = (int) Math.ceil(hp) + " / " + (int) max;
        g.drawString(mc.font, numbers,
                x + 173 - mc.font.width(numbers) / 2, fy + 27,
                AINCRAD_TEXT, false);
        String level = "Lv." + mc.player.experienceLevel;
        g.drawString(mc.font, level,
                x + 216 - mc.font.width(level) / 2, fy + 27,
                AINCRAD_TEXT, false);
        drawMembers(g, mc, x, fy + AINCRAD_H + 3);
    }

    /** Guild member mini bars (existing drawing, unchanged). */
    private static void drawMembers(GuiGraphics g, Minecraft mc,
                                    int x, int my) {
        int shown = Math.min(members.size(), MAX_MEMBERS);
        for (int i = 0; i < shown; i++) {
            Member m = members.get(i);
            float mMax = Math.max(1.0F, m.maxHealth());
            float mFrac = Math.max(0.0F,
                    Math.min(1.0F, m.health() / mMax));
            frame(g, x + 4, my, 136, 11);
            drawFit(g, mc, m.name(), x + 16, my + 1, 32, TEXT);
            bar(g, x + 50, my + 2, 82, 7, mFrac, mFrac);
            g.drawString(mc.font,
                    (int) Math.ceil(m.health()) + "/" + (int) mMax,
                    x + 144, my + 1, 0xFFFFFFFF, true);
            my += 12;
        }
        if (members.size() > MAX_MEMBERS) {
            g.drawString(mc.font, "+" + (members.size() - MAX_MEMBERS),
                    x + 12, my, 0xFFFFFFFF, true);
        }
    }

    /**
     * White paper frame (menu UI): separate left tab (7px) with a C-shaped
     * notch cut out of its left side, a gap, then the main body
     * whose right end tapers to a point.
     */
    private static void frame(GuiGraphics g, int x, int y, int w, int h) {
        int tabW = 7;
        int notchTop = h / 3;
        int notchBot = h - h / 3;
        g.fill(x, y, x + tabW, y + notchTop, ACCENT);
        g.fill(x, y + notchBot, x + tabW, y + h, ACCENT);
        g.fill(x + tabW - 3, y + notchTop, x + tabW, y + notchBot,
                ACCENT);
        g.fill(x, y, x + tabW, y + 1, ACCENT);
        g.fill(x, y + h - 1, x + tabW, y + h, FRAME_DARK);
        int bx = x + tabW + 2;
        int bw = w - tabW - 2;
        for (int row = 0; row < h; row++) {
            int cut = row * 8 / Math.max(1, h - 1);
            g.fill(bx, y + row, bx + bw - cut, y + row + 1, FRAME);
        }
        g.fill(bx, y, bx + bw, y + 1, FRAME_LIGHT);
        g.fill(bx, y + h - 1, bx + bw - 8, y + h, FRAME_DARK);
        g.fill(bx, y, bx + 1, y + h, FRAME_DARK);
    }

    /** Grey plate under the right end (numbers / LV.). */
    private static void plate(GuiGraphics g, int x, int y, int w, int h) {
        for (int row = 0; row < h; row++) {
            int inset = (row == 0 || row == h - 1) ? 2 : 0;
            g.fill(x + inset, y + row, x + w, y + row + 1, PLATE);
        }
        g.fill(x + 2, y, x + w, y + 1, ACCENT);
        g.fill(x + 2, y + h - 1, x + w, y + h, FRAME_DARK);
        g.fill(x + w - 1, y, x + w, y + h, FRAME_DARK);
    }

    /**
     * Inset HP bar: slot-grey outline, grey track, lime fill.
     * Thick on the left; at ~55% the bottom edge steps up
     * diagonally so the right half is thin, slanted tip.
     * Green -> yellow -> red, trailing ghost.
     */
    private static void bar(GuiGraphics g, int x, int y, int w, int h,
                            float frac, float ghostFrac) {
        shape(g, x - 1, y - 1, w + 2, h + 2, w + 2, 0xE68E8E8E);
        shape(g, x, y, w, h, w, 0xC0BDBDBD);
        int ghostW = Math.round(w * Math.max(frac, ghostFrac));
        if (ghostW > 0 && ghostFrac > frac) {
            shape(g, x, y, w, h, ghostW, 0xAAFFFFFF);
        }
        int fillW = Math.round(w * frac);
        if (fillW > 0) {
            int color;
            if (frac > 0.5F) {
                color = 0xFF7ED321;
            } else if (frac > 0.25F) {
                color = 0xFFF5C518;
            } else {
                float pulse = 0.75F + 0.25F * (float) Math.sin(
                        System.currentTimeMillis() / 160.0);
                int r = (int) (255 * pulse);
                color = 0xFF000000 | (r << 16) | (0x30 << 8) | 0x30;
            }
            shapeGradient(g, x, y, w, h, fillW, lighten(color), color);
            int glossEnd = Math.min(fillW, rowRight(w, h, 0) - 2);
            if (glossEnd > 2) {
                g.fill(x + 1, y + 1, x + glossEnd, y + 2, 0x44FFFFFF);
            }
        }
    }

    /** Right boundary of one row of the stepped bar shape. */
    private static int rowRight(int w, int h, int row) {
        int stepX = w * 55 / 100;
        int thinRows = Math.max(2, h * 2 / 5);
        if (row < thinRows) {
            return w - row * 2;
        }
        int below = row - thinRows + 1;
        return stepX + Math.max(0, (h - thinRows - below) * 2);
    }

    private static void shape(GuiGraphics g, int x, int y, int w, int h,
                              int upTo, int color) {
        for (int row = 0; row < h; row++) {
            int end = Math.min(upTo, rowRight(w, h, row));
            if (end > 0) {
                g.fill(x, y + row, x + end, y + row + 1, color);
            }
        }
    }

    private static void shapeGradient(GuiGraphics g, int x, int y, int w,
                                      int h, int upTo, int top,
                                      int bottom) {
        for (int row = 0; row < h; row++) {
            int end = Math.min(upTo, rowRight(w, h, row));
            if (end > 0) {
                float t = h <= 1 ? 0.0F : (float) row / (h - 1);
                g.fill(x, y + row, x + end, y + row + 1,
                        mix(top, bottom, t));
            }
        }
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 0xFF) * (1 - t)
                + ((b >> 16) & 0xFF) * t);
        int gr = (int) (((a >> 8) & 0xFF) * (1 - t)
                + ((b >> 8) & 0xFF) * t);
        int bl = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (gr << 8) | bl;
    }

    private static int lighten(int color) {
        int r = Math.min(255, (int) (((color >> 16) & 0xFF) * 1.25F) + 30);
        int gr = Math.min(255, (int) (((color >> 8) & 0xFF) * 1.25F) + 30);
        int b = Math.min(255, (int) ((color & 0xFF) * 1.25F) + 30);
        return 0xFF000000 | (r << 16) | (gr << 8) | b;
    }

    private static void drawFit(GuiGraphics g, Minecraft mc, String text,
                                int x, int y, int maxW, int color) {
        String shown = text;
        while (shown.length() > 1 && mc.font.width(shown) > maxW) {
            shown = shown.substring(0, shown.length() - 1);
        }
        g.drawString(mc.font, shown, x, y, color, false);
    }
}
