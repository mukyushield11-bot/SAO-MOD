package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * fix521: SAO dive-style screen transition on dimension change
 * (every dimension except the Underworld; the server decides,
 * see fx.DiveTransition). White flash in, colourful tapered
 * wedges radiating out of the centre like the reference GIF
 * (black / magenta / cyan / green / yellow / red on white),
 * then fade out onto the arrival view. Drawn fresh in code --
 * no GIF frame is reused.
 *
 * <p>Total length 1.9 s (placeholder, tune after test play):
 * 0.00-0.30 white fade-in over the departure view,
 * 0.15-1.50 radial wedges (continuous spawn at the centre,
 * rushing outward), 1.50-1.90 fade-out. The teleport itself
 * is not delayed; the effect starts from a packet sent just
 * before the dimension change and keeps drawing over the
 * vanilla loading screen via ScreenEvent.Render.Post, so the
 * loading text is covered too.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class DiveTransitionFx {

    private static final double TOTAL_SECONDS = 1.9;
    private static final int LINE_COUNT = 110;
    /** GIF palette: black heavy, then magenta/cyan/green/
     *  yellow/red, a little dark grey. */
    private static final int[] PALETTE = {
            0x111111, 0x111111, 0x111111, 0x2B2B2B,
            0xE600E6, 0xE600E6, 0x29C7E8, 0x29C7E8,
            0x12C512, 0x12C512, 0xFFE600, 0xFFE600,
            0xF01818,
    };

    private static long startMillis = -1L;
    private static long lastDrawNanos = 0L;
    private static Line[] lines = new Line[0];

    private record Line(double angle, int color, double phase,
                        double speed, double width, double reach) {
    }

    private DiveTransitionFx() {
    }

    /** Packet entry point (ClientPacketHandlers). */
    public static void start() {
        Random random = new Random();
        lines = new Line[LINE_COUNT];
        for (int i = 0; i < LINE_COUNT; i++) {
            lines[i] = new Line(
                    random.nextDouble() * Math.PI * 2.0,
                    PALETTE[random.nextInt(PALETTE.length)],
                    random.nextDouble(),
                    0.85 + random.nextDouble() * 0.65,
                    0.5 + random.nextDouble() * 1.1,
                    0.75 + random.nextDouble() * 0.45);
        }
        startMillis = System.currentTimeMillis();
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        draw(event.getGuiGraphics());
    }

    /** Covers the vanilla "loading terrain" screen shown while
     *  the dimension change completes. */
    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        draw(event.getGuiGraphics());
    }

    @SubscribeEvent
    public static void onLogout(
            ClientPlayerNetworkEvent.LoggingOut event) {
        startMillis = -1L;
    }

    private static void draw(GuiGraphics g) {
        if (startMillis < 0L) {
            return;
        }
        double t = (System.currentTimeMillis() - startMillis)
                / 1000.0;
        if (t >= TOTAL_SECONDS) {
            startMillis = -1L;
            return;
        }
        // RenderGuiEvent and ScreenEvent can both fire in one
        // frame while a screen is open; draw once per frame.
        long now = System.nanoTime();
        if (now - lastDrawNanos < 2_000_000L) {
            return;
        }
        lastDrawNanos = now;

        int w = g.guiWidth();
        int h = g.guiHeight();
        double bgAlpha = envelope(t, 0.0, 0.30, 1.50, TOTAL_SECONDS);
        int bg = ((int) (bgAlpha * 255) << 24) | 0xF4F6F8;
        g.fillGradient(0, 0, w, h, bg,
                ((int) (bgAlpha * 255) << 24) | 0xDDE3E8);

        double lineAlpha = envelope(t, 0.15, 0.45, 1.45,
                TOTAL_SECONDS);
        if (lineAlpha <= 0.0) {
            return;
        }
        double cx = w / 2.0;
        double cy = h / 2.0;
        double diag = Math.hypot(w, h) / 2.0;
        double scale = h / 480.0;
        double elapsed = Math.max(0.0, t - 0.15);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f matrix = g.pose().last().pose();
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS,
                DefaultVertexFormat.POSITION_COLOR);
        for (Line line : lines) {
            double local = frac(line.phase
                    + elapsed * line.speed);
            double grow = local * local;
            double rIn = diag * (0.015 + 0.55 * grow)
                    * line.reach;
            double rOut = rIn + diag * (0.06 + 0.50 * local)
                    * line.reach;
            double wOut = (1.5 + 15.0 * local) * line.width
                    * scale;
            double wIn = wOut * 0.12;
            double alpha = lineAlpha
                    * Math.pow(Math.sin(Math.PI * local), 0.6);
            if (alpha <= 0.01) {
                continue;
            }
            int argb = ((int) (alpha * 255) << 24) | line.color;
            double dx = Math.cos(line.angle);
            double dy = Math.sin(line.angle);
            double px = -dy;
            double py = dx;
            vertex(buffer, matrix,
                    cx + dx * rIn - px * wIn / 2,
                    cy + dy * rIn - py * wIn / 2, argb);
            vertex(buffer, matrix,
                    cx + dx * rIn + px * wIn / 2,
                    cy + dy * rIn + py * wIn / 2, argb);
            vertex(buffer, matrix,
                    cx + dx * rOut + px * wOut / 2,
                    cy + dy * rOut + py * wOut / 2, argb);
            vertex(buffer, matrix,
                    cx + dx * rOut - px * wOut / 2,
                    cy + dy * rOut - py * wOut / 2, argb);
        }
        Tesselator.getInstance().end();
        RenderSystem.disableBlend();
    }

    private static void vertex(BufferBuilder buffer, Matrix4f matrix,
                               double x, double y, int argb) {
        buffer.vertex(matrix, (float) x, (float) y, 0.0F)
                .color((argb >> 16) & 0xFF, (argb >> 8) & 0xFF,
                        argb & 0xFF, (argb >> 24) & 0xFF)
                .endVertex();
    }

    /** 0 before start, ramps to 1 by riseEnd, holds, falls to
     *  0 at fallEnd. */
    private static double envelope(double t, double start,
                                   double riseEnd, double fallStart,
                                   double fallEnd) {
        if (t <= start || t >= fallEnd) {
            return 0.0;
        }
        if (t < riseEnd) {
            double p = (t - start) / (riseEnd - start);
            return p * p * (3.0 - 2.0 * p);
        }
        if (t > fallStart) {
            double p = (t - fallStart) / (fallEnd - fallStart);
            return 1.0 - p * p * (3.0 - 2.0 * p);
        }
        return 1.0;
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }
}
