package com.example.saomod.client;

import com.example.saomod.SaoMod;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix187: SAO HP gauge, top-left (reference image-bb935adc.png --
 * name plate + long green bar + "HP / max  Lv." plate under its
 * right end). Online guild members are listed below in smaller
 * bars (synced by the server, GuildHpSync / GuildHpPacket, so
 * members out of entity-tracking range still show). Empty-hand
 * right-click on air toggles this indicator ON/OFF
 * (StaciaGestureClient); the ステイシアの窓 itself still opens with
 * the V key / inventory S button. No Welcome banner.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class HpHud {

    public record Member(String name, float health, float maxHealth,
                         int level) {
    }

    private static final int MAX_MEMBERS = 6;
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

    /** Pixels occupied from y=8, so the 心意 gauge and the target
     *  indicator can sit below instead of overlapping. */
    public static int height() {
        if (!enabled) {
            return 0;
        }
        int h = 27;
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
        int x = 8;
        int y = 8;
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

        // Own bar: name plate + long bar, HP/Lv plate under right end.
        plate(g, x, y, 54, 13);
        drawFit(g, mc, mc.player.getGameProfile().getName(),
                x + 5, y + 3, 46, 0xFFFFFFFF);
        bar(g, x + 56, y + 1, 150, 11, frac, shownFrac);
        String numbers = (int) Math.ceil(hp) + " / " + (int) max
                + "   Lv." + mc.player.experienceLevel;
        int numW = mc.font.width(numbers) + 10;
        plate(g, x + 206 - numW, y + 14, numW, 11);
        g.drawString(mc.font, numbers, x + 211 - numW, y + 16,
                0xFFFFFFFF, true);

        // Guild members: smaller bars below.
        int my = y + 29;
        int shown = Math.min(members.size(), MAX_MEMBERS);
        for (int i = 0; i < shown; i++) {
            Member m = members.get(i);
            float mMax = Math.max(1.0F, m.maxHealth());
            float mFrac = Math.max(0.0F,
                    Math.min(1.0F, m.health() / mMax));
            plate(g, x + 12, my, 46, 10);
            drawFit(g, mc, m.name(), x + 16, my + 1, 38, 0xFFDCE8F0);
            bar(g, x + 60, my + 1, 96, 7, mFrac, mFrac);
            g.drawString(mc.font,
                    (int) Math.ceil(m.health()) + "/" + (int) mMax,
                    x + 160, my + 1, 0xFFDCE8F0, true);
            my += 11;
        }
        if (members.size() > MAX_MEMBERS) {
            g.drawString(mc.font, "+" + (members.size() - MAX_MEMBERS),
                    x + 16, my, 0xFFDCE8F0, true);
        }
    }

    /** Dark translucent SAO plate with a slanted right edge. */
    private static void plate(GuiGraphics g, int x, int y, int w, int h) {
        for (int row = 0; row < h; row++) {
            int slant = (h - 1 - row) / 3;
            g.fill(x, y + row, x + w - slant, y + row + 1, 0xB01A222B);
        }
        g.fill(x, y, x + w - h / 3, y + 1, 0xCCB8C8D4);
    }

    /** Slanted HP bar: green -> yellow -> red, trailing ghost. */
    private static void bar(GuiGraphics g, int x, int y, int w, int h,
                            float frac, float ghostFrac) {
        for (int row = 0; row < h; row++) {
            int slant = (h - 1 - row) / 2;
            g.fill(x, y + row, x + w - slant, y + row + 1, 0xC0101418);
        }
        int ghostW = Math.round((w - 2) * Math.max(frac, ghostFrac));
        if (ghostW > 0 && ghostFrac > frac) {
            g.fill(x + 1, y + 1, x + 1 + ghostW, y + h - 1, 0xAAE8E0D0);
        }
        int fillW = Math.round((w - 2) * frac);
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
            g.fillGradient(x + 1, y + 1, x + 1 + fillW, y + h - 1,
                    color, darken(color));
            g.fill(x + 1, y + 1, x + 1 + fillW, y + 2, 0x66FFFFFF);
        }
        g.fill(x, y, x + w - h / 2, y + 1, 0xCCB8C8D4);
    }

    private static int darken(int color) {
        int r = (int) (((color >> 16) & 0xFF) * 0.65F);
        int gr = (int) (((color >> 8) & 0xFF) * 0.65F);
        int b = (int) ((color & 0xFF) * 0.65F);
        return 0xFF000000 | (r << 16) | (gr << 8) | b;
    }

    private static void drawFit(GuiGraphics g, Minecraft mc, String text,
                                int x, int y, int maxW, int color) {
        String shown = text;
        while (shown.length() > 1 && mc.font.width(shown) > maxW) {
            shown = shown.substring(0, shown.length() - 1);
        }
        g.drawString(mc.font, shown, x, y, color, true);
    }
}
