package com.example.saomod.client;

import com.example.saomod.ImmortalObject;
import com.example.saomod.SaoMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix203: the purple "Immortal Object" popup from the supplied
 * reference image (image-834fb6e4.png) -- a wide pointed hexagon
 * banner, purple gradient with a gloss band, honeycomb hexagons
 * fading in at both pointed ends and dark-purple lettering.
 * Shown centre-screen when the player tries to break an
 * Immortal Object (dungeon wall, bedrock, end portal, ...):
 * left-click start / hold on such a block. Holding keeps it up;
 * it pops in, stays about 1.6 s after the last hit, then fades.
 * Procedural scanline drawing, no texture (ZIP不要).
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class ImmortalObjectHud {

    private static final long SHOW_MS = 1600L;
    private static final long FADE_MS = 350L;
    private static long shownAtMs = -100000L;
    private static long lastHitMs = -100000L;
    private static long lastSoundMs = -100000L;

    private ImmortalObjectHud() {
    }

    /** Left-click (start / hold) on an Immortal Object. */
    @SubscribeEvent
    public static void onLeftClickBlock(
            PlayerInteractEvent.LeftClickBlock event) {
        if (!event.getLevel().isClientSide
                || event.getEntity().isCreative()
                || event.getEntity().isSpectator()) {
            return;
        }
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START
                && event.getAction()
                        != PlayerInteractEvent.LeftClickBlock.Action.CLIENT_HOLD) {
            return;
        }
        if (!ImmortalObject.isImmortal(event.getLevel(), event.getPos(),
                event.getLevel().getBlockState(event.getPos()))) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastHitMs > SHOW_MS) {
            shownAtMs = now; // fresh pop-in only after it had faded
        }
        lastHitMs = now;
        if (now - lastSoundMs > 350L) {
            lastSoundMs = now;
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(
                            SoundEvents.NOTE_BLOCK_BASS.value(), 0.7F));
        }
    }

    // fix275: the inner class name must be unique across the mod.
    // Forge's ASM event handler generates its class name from the
    // simple class name + method + event, so this class and
    // EnemyHpBar's overlay holder both being called "Overlay"
    // (fix259) made the second handler invoke this one again:
    // "Overlay already registered: saomod:immortal_object" in the
    // common_setup phase, crashing startup.
    @Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT,
            bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ImmortalOverlay {
        private ImmortalOverlay() {
        }

        @SubscribeEvent
        public static void onRegisterOverlays(
                RegisterGuiOverlaysEvent event) {
            event.registerAboveAll("immortal_object",
                    (gui, guiGraphics, partialTick, screenWidth,
                     screenHeight) ->
                            draw(guiGraphics, screenWidth, screenHeight));
        }
    }

    private static void draw(GuiGraphics g, int screenW, int screenH) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.screen != null) {
            return;
        }
        long now = System.currentTimeMillis();
        long sinceHit = now - lastHitMs;
        if (sinceHit > SHOW_MS + FADE_MS) {
            return;
        }
        float alpha = sinceHit <= SHOW_MS ? 1.0F
                : 1.0F - (sinceHit - SHOW_MS) / (float) FADE_MS;
        // Pop-in: scale 0.85 -> 1.0 over the first 120 ms.
        float pop = Math.min(1.0F, (now - shownAtMs) / 120.0F);
        float scale = 0.85F + 0.15F * pop;

        int w = 236;
        int h = 54;
        int cx = screenW / 2;
        int cy = screenH / 2 - 46;
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(scale, scale, 1.0F);
        g.pose().translate(-cx, -cy, 0);

        // Pointed hexagon banner, scanline by scanline: dark
        // outline pass, then the purple gradient with a gloss
        // band across the upper half (reference image).
        hexagon(g, cx, cy, w / 2 + 2, h / 2 + 2, alpha, true);
        hexagon(g, cx, cy, w / 2, h / 2, alpha, false);
        honeycomb(g, cx - w / 2 + 34, cy, alpha, -1);
        honeycomb(g, cx + w / 2 - 34, cy, alpha, 1);

        String text = "Immortal Object";
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(1.7F, 1.7F, 1.0F);
        int tw = mc.font.width(text);
        g.drawString(mc.font, text, -tw / 2, -4,
                argb(0x4A1E9E, alpha * 0.92F), false);
        g.pose().popPose();
        g.pose().popPose();
    }

    /** One scanline-filled pointed hexagon (points left/right). */
    private static void hexagon(GuiGraphics g, int cx, int cy,
                                int halfW, int halfH, float alpha,
                                boolean outline) {
        int point = halfH; // slanted ends run over halfH px
        for (int dy = -halfH; dy <= halfH; dy++) {
            int inset = Math.abs(dy) * point / Math.max(1, halfH);
            int x0 = cx - halfW + inset;
            int x1 = cx + halfW - inset;
            int colour;
            if (outline) {
                colour = argb(0x5B21B6, alpha);
            } else {
                float t = (dy + halfH) / (2.0F * halfH); // 0 top, 1 bottom
                int base = lerpColour(0xB366FF, 0x8B3DFF, t);
                if (t > 0.18F && t < 0.46F) {
                    // Gloss band.
                    float gloss = 1.0F - Math.abs(t - 0.32F) / 0.14F;
                    base = lerpColour(base, 0xC99AFF, gloss * 0.55F);
                }
                colour = argb(base, alpha * 0.96F);
            }
            g.fill(x0, cy + dy, x1 + 1, cy + dy + 1, colour);
        }
    }

    /** Fading honeycomb cluster at one pointed end. */
    private static void honeycomb(GuiGraphics g, int cx, int cy,
                                  float alpha, int dir) {
        int r = 9;
        // Axial-ish cluster, denser toward the point.
        int[][] cells = {
            {0, -2}, {1, -1}, {0, 0}, {1, 1}, {0, 2},
            {-1, -1}, {-1, 1}, {2, 0}, {-2, 0},
        };
        for (int[] cell : cells) {
            int hx = cx + dir * cell[0] * (r + 4);
            int hy = cy + cell[1] * (r + 2) + (cell[0] % 2 != 0 ? r / 2 : 0);
            float fade = 0.55F - 0.13F * Math.abs(cell[0]);
            if (fade <= 0.05F) {
                continue;
            }
            hexOutline(g, hx, hy, r, argb(0x6D28D9, alpha * fade));
        }
    }

    /** Flat-top hexagon outline, 1 px scanline edges. */
    private static void hexOutline(GuiGraphics g, int cx, int cy,
                                   int r, int colour) {
        for (int dy = -r; dy <= r; dy++) {
            int inset = Math.abs(dy) * r / 2 / Math.max(1, r);
            int half = r - inset;
            if (Math.abs(dy) == r) {
                g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1,
                        colour);
            } else {
                g.fill(cx - half, cy + dy, cx - half + 1, cy + dy + 1,
                        colour);
                g.fill(cx + half, cy + dy, cx + half + 1, cy + dy + 1,
                        colour);
            }
        }
    }

    private static int argb(int rgb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    private static int lerpColour(int from, int to, float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        int r = Math.round(((from >> 16) & 0xFF)
                + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
        int gr = Math.round(((from >> 8) & 0xFF)
                + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
        int b = Math.round((from & 0xFF)
                + ((to & 0xFF) - (from & 0xFF)) * t);
        return (r << 16) | (gr << 8) | b;
    }
}
