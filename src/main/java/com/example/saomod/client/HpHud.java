package com.example.saomod.client;

import com.example.saomod.SaoMod;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix262: own HP bar after the SAO reference (image-5a4e1dee.png) --
 * light silver angular frame, date/time above, name on the left
 * inside the frame, lime bar with a slanted left tip, and two small
 * silver plates below the right end ("HP / max" and "Lv.").
 * Smaller than the fix187 bar (total width 206 -> 164). fix265:
 * the right side has no lower half -- from mid-height the frame
 * (and the inset bar) is cut away diagonally down-left, ending in
 * a point at the right like the reference.
 * Online guild members are listed below in smaller bars (synced by
 * the server, GuildHpSync / GuildHpPacket). Empty-hand right-click
 * on air toggles this indicator ON/OFF (StaciaGestureClient); the
 * ステイシアの窓 itself still opens with the V key / inventory S
 * button. No Welcome banner.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class HpHud {

    public record Member(String name, float health, float maxHealth,
                         int level) {
    }

    private static final int MAX_MEMBERS = 6;
    /** Total width of the own bar frame (was 206 in fix187). */
    static final int BAR_W = 164;
    private static final DateTimeFormatter CLOCK =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static boolean enabled = true;
    private static List<Member> members = List.of();
    private static float shownFrac = -1.0F;

    private HpHud() {
    }

    /** Air right-click toggle; returns the new state. */
    public static boolean toggle() {
        enabled = !enabled;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal(
                    "HPインジケーター " + (enabled ? "ON" : "OFF")), true);
        }
        return enabled;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    /** fix189: guild panel in the SAO menu. */
    public static List<Member> members() {
        return members;
    }

    public static void setMembers(List<Member> list) {
        members = list == null ? List.of() : List.copyOf(list);
    }

    /** Pixels occupied from y=6, so the 心意 gauge and the target
     *  indicator can sit below instead of overlapping. */
    public static int height() {
        if (!enabled) {
            return 0;
        }
        int h = 34;
        int shown = Math.min(members.size(), MAX_MEMBERS);
        h += shown * 11;
        if (members.size() > MAX_MEMBERS) {
            h += 10;
        }
        return h + 4;
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        // registerAboveAll: no ordering dependency on other handlers
        // (fix160 lesson).
        event.registerAboveAll("hp_bar",
                (gui, guiGraphics, partialTick, screenWidth, screenHeight) ->
                        draw(guiGraphics));
    }

    private static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled || mc.player == null || mc.level == null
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

        // Date/time above the frame, like the reference.
        drawSmall(g, mc, LocalDateTime.now().format(CLOCK),
                x + 2, y, 0xFFD8E2E8);
        int fy = y + 8;

        // Silver angular frame: stepped notch at the top-left, name
        // segment on the left, lime bar inset to its right.
        frame(g, x, fy, BAR_W, 15);
        drawFit(g, mc, mc.player.getGameProfile().getName(),
                x + 5, fy + 4, 40, 0xFF3A444C);
        bar(g, x + 48, fy + 3, BAR_W - 52, 9, frac, shownFrac);

        // Two silver plates below the right end: HP numbers / Lv.
        String numbers = (int) Math.ceil(hp) + " / " + (int) max;
        String level = "Lv." + mc.player.experienceLevel;
        int lvW = mc.font.width(level) + 8;
        int numW = mc.font.width(numbers) + 8;
        int py = fy + 16;
        plate(g, x + BAR_W - lvW, py, lvW, 11);
        g.drawString(mc.font, level, x + BAR_W - lvW + 4, py + 2,
                0xFF3A444C, false);
        plate(g, x + BAR_W - lvW - 2 - numW, py, numW, 11);
        g.drawString(mc.font, numbers,
                x + BAR_W - lvW - 2 - numW + 4, py + 2,
                0xFF3A444C, false);

        // Guild members: smaller bars below, same silver style.
        int my = py + 14;
        int shown = Math.min(members.size(), MAX_MEMBERS);
        for (int i = 0; i < shown; i++) {
            Member m = members.get(i);
            float mMax = Math.max(1.0F, m.maxHealth());
            float mFrac = Math.max(0.0F,
                    Math.min(1.0F, m.health() / mMax));
            frame(g, x + 8, my, 132, 10);
            drawFit(g, mc, m.name(), x + 12, my + 1, 34, 0xFF3A444C);
            bar(g, x + 48, my + 2, 88, 6, mFrac, mFrac);
            g.drawString(mc.font,
                    (int) Math.ceil(m.health()) + "/" + (int) mMax,
                    x + 144, my + 1, 0xFFDCE8F0, true);
            my += 11;
        }
        if (members.size() > MAX_MEMBERS) {
            g.drawString(mc.font, "+" + (members.size() - MAX_MEMBERS),
                    x + 12, my, 0xFFDCE8F0, true);
        }
    }

    /** fix265: how much of the right end is cut away on a row --
     *  nothing on the top half, then a diagonal down-left so the
     *  right side has no lower half and ends in a point. */
    private static int rightCut(int row, int h) {
        int cutStart = h / 2;
        return row <= cutStart ? 0 : (row - cutStart) * 3;
    }

    /** Light silver frame with a stepped top-left notch and the
     *  lower half of the right side cut away diagonally (fix265),
     *  after the reference. */
    private static void frame(GuiGraphics g, int x, int y, int w, int h) {
        for (int row = 0; row < h; row++) {
            int left = row < 3 ? 10 - row * 3 : 0;
            int right = rightCut(row, h);
            g.fill(x + left, y + row, x + w - right, y + row + 1,
                    0xE6C9D2D8);
            if (right > 0) {
                // Shade along the diagonal cut.
                g.fill(x + w - right - 1, y + row, x + w - right,
                        y + row + 1, 0xE68A959D);
            }
        }
        // Top highlight + bottom shade for the metal look.
        g.fill(x + 10, y, x + w, y + 1, 0xFFF2F6F8);
        g.fill(x, y + h - 1, x + w - rightCut(h - 1, h), y + h,
                0xE68A959D);
        g.fill(x, y + 3, x + 1, y + h, 0xE68A959D);
        // Right edge only on the top half; below it is the cut.
        g.fill(x + w - 1, y, x + w, y + h / 2 + 1, 0xE68A959D);
    }

    /** Small silver plate (numbers / Lv.) with slanted corners. */
    private static void plate(GuiGraphics g, int x, int y, int w, int h) {
        for (int row = 0; row < h; row++) {
            int slant = row < 2 ? 2 - row : 0;
            g.fill(x + slant, y + row, x + w, y + row + 1, 0xE6C9D2D8);
        }
        g.fill(x + 2, y, x + w, y + 1, 0xFFF2F6F8);
        g.fill(x, y + h - 1, x + w, y + h, 0xE68A959D);
    }

    /** Inset HP bar: dark track, lime fill with a slanted left tip,
     *  green -> yellow -> red, trailing ghost. fix265: the right
     *  end follows the frame -- no lower half, cut diagonally. */
    private static void bar(GuiGraphics g, int x, int y, int w, int h,
                            float frac, float ghostFrac) {
        for (int row = 0; row < h; row++) {
            g.fill(x, y + row, x + w - rightCut(row, h), y + row + 1,
                    0xC04A5450);
        }
        int ghostW = Math.round((w - 2) * Math.max(frac, ghostFrac));
        if (ghostW > 0 && ghostFrac > frac) {
            for (int row = 1; row < h - 1; row++) {
                int end = Math.min(x + 1 + ghostW,
                        x + w - rightCut(row, h) - 1);
                if (end > x + 1) {
                    g.fill(x + 1, y + row, end, y + row + 1,
                            0xAAE8E0D0);
                }
            }
        }
        int fillW = Math.round((w - 2) * frac);
        if (fillW > 0) {
            int color;
            if (frac > 0.5F) {
                color = 0xFF9BE815;
            } else if (frac > 0.25F) {
                color = 0xFFF5C518;
            } else {
                float pulse = 0.75F + 0.25F * (float) Math.sin(
                        System.currentTimeMillis() / 160.0);
                int r = (int) (255 * pulse);
                color = 0xFF000000 | (r << 16) | (0x30 << 8) | 0x30;
            }
            for (int row = 1; row < h - 1; row++) {
                // Slanted left tip: lower rows start further right.
                int tip = Math.min(fillW, (h - 1 - row) / 2);
                // fix265: lower rows also end further left (cut).
                int end = Math.min(x + 1 + fillW,
                        x + w - rightCut(row, h) - 1);
                if (end > x + 1 + tip) {
                    g.fillGradient(x + 1 + tip, y + row,
                            end, y + row + 1,
                            lighten(color), color);
                }
            }
            g.fill(x + 1, y + 1, x + 1 + fillW, y + 2, 0x55FFFFFF);
        }
    }

    private static int lighten(int color) {
        int r = Math.min(255, (int) (((color >> 16) & 0xFF) * 1.25F) + 30);
        int gr = Math.min(255, (int) (((color >> 8) & 0xFF) * 1.25F) + 30);
        int b = Math.min(255, (int) ((color & 0xFF) * 1.25F) + 30);
        return 0xFF000000 | (r << 16) | (gr << 8) | b;
    }

    /** 0.75-scale text for the date/time line. */
    private static void drawSmall(GuiGraphics g, Minecraft mc, String text,
                                  int x, int y, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.75F, 0.75F, 1.0F);
        g.drawString(mc.font, text, 0, 0, color, true);
        g.pose().popPose();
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
