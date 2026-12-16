package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.fx.BulletHoles;
import com.example.saomod.network.ModNetwork;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * fix493: client side of the bullet holes （弾痕）.
 *
 * <p>The decal atlas is generated in code at first use --
 * six material styles (stone / wood / metal / glass / soft /
 * scorch) x four variants, drawn procedurally into a
 * DynamicTexture -- so the feature needs no PNG upload. Each
 * hole is one quad flat on its block face (both windings,
 * normal offset against z-fighting), lit by the light level
 * in front of the face so holes in the dark stay dark, and
 * culled beyond 64 blocks. All holes batch into a single
 * buffer / draw. Alpha is full for the first four minutes
 * and fades over the final minute, matching the server-side
 * expiry the ages were synced with.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class BulletHoleRenderer {

    private BulletHoleRenderer() {
    }

    private record View(BulletHoles.Hole hole, long bornTick) {
    }

    private static final Map<Long, View> HOLES =
            new LinkedHashMap<>();
    private static Object lastLevel;
    private static ResourceLocation atlasLocation;

    private static final int CELL = 128;
    private static final int VARIANTS = 4;
    private static final int STYLES = 6;
    private static final double RENDER_DIST_SQ = 64.0 * 64.0;

    // ------------------------------------------------------------ sync

    /** ModNetwork.BulletHolePacket handler (client thread). */
    public static void apply(int mode,
                             List<BulletHoles.Entry> entries,
                             List<Long> removeIds) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            HOLES.clear();
            lastLevel = null;
            return;
        }
        checkLevel(mc);
        long now = mc.level.getGameTime();
        if (mode == ModNetwork.BulletHolePacket.MODE_SYNC) {
            HOLES.clear();
        }
        for (BulletHoles.Entry entry : entries) {
            HOLES.put(entry.hole().id(), new View(entry.hole(),
                    now - entry.ageTicks()));
        }
        for (Long id : removeIds) {
            HOLES.remove(id);
        }
        while (HOLES.size() > BulletHoles.CAP) {
            Iterator<Long> it = HOLES.keySet().iterator();
            it.next();
            it.remove();
        }
    }

    private static void checkLevel(Minecraft mc) {
        if (lastLevel != mc.level) {
            lastLevel = mc.level;
            HOLES.clear();
        }
    }

    // ------------------------------------------------------------ render

    @SubscribeEvent
    public static void onRenderLevelStage(
            RenderLevelStageEvent event) {
        if (event.getStage()
                != RenderLevelStageEvent.Stage
                        .AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        checkLevel(mc);
        if (mc.level == null || HOLES.isEmpty()) {
            return;
        }
        long now = mc.level.getGameTime();
        float partial = event.getPartialTick();
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        RenderType type = RenderType.entityTranslucent(atlas(mc));
        MultiBufferSource.BufferSource buffers =
                mc.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(type);
        Matrix4f matrix = pose.last().pose();
        Matrix3f normalMatrix = pose.last().normal();
        boolean drew = false;
        Iterator<View> it = HOLES.values().iterator();
        while (it.hasNext()) {
            View view = it.next();
            BulletHoles.Hole hole = view.hole();
            double age = (now - view.bornTick()) + partial;
            if (age >= BulletHoles.LIFE_TICKS) {
                it.remove();
                continue;
            }
            Vec3 centre = new Vec3(
                    hole.pos().getX() + hole.lx(),
                    hole.pos().getY() + hole.ly(),
                    hole.pos().getZ() + hole.lz());
            if (centre.distanceToSqr(camera) > RENDER_DIST_SQ) {
                continue;
            }
            float fade = age <= BulletHoles.LIFE_TICKS
                    - BulletHoles.FADE_TICKS
                    ? 1.0F
                    : (float) ((BulletHoles.LIFE_TICKS - age)
                            / BulletHoles.FADE_TICKS);
            int alpha = Math.round(255.0F * fade);
            if (alpha <= 3) {
                continue;
            }
            Direction face = hole.face();
            Vec3 n = new Vec3(face.getStepX(), face.getStepY(),
                    face.getStepZ());
            // Tangent axes of the face plane.
            Vec3 u = Math.abs(n.y) > 0.5
                    ? new Vec3(1, 0, 0)
                    : new Vec3(0, 1, 0).cross(n).normalize();
            Vec3 v = n.cross(u).normalize();
            double angle = (hole.seed() & 0xFFFF)
                    / 65536.0 * Math.PI * 2.0;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            Vec3 ru = u.scale(cos).add(v.scale(sin));
            Vec3 rv = v.scale(cos).add(u.scale(-sin));
            double r = hole.radius();
            Vec3 c = centre.add(n.scale(0.002)).subtract(camera);
            Vec3[] corners = {
                c.subtract(ru.scale(r)).subtract(rv.scale(r)),
                c.add(ru.scale(r)).subtract(rv.scale(r)),
                c.add(ru.scale(r)).add(rv.scale(r)),
                c.subtract(ru.scale(r)).add(rv.scale(r))};
            int style = Math.max(0, Math.min(STYLES - 1,
                    hole.style()));
            int variant = Math.floorMod(hole.seed() >> 16,
                    VARIANTS);
            float u0 = (variant * CELL + 1) / (float) (VARIANTS * CELL);
            float u1 = ((variant + 1) * CELL - 1)
                    / (float) (VARIANTS * CELL);
            float v0 = (style * CELL + 1) / (float) (STYLES * CELL);
            float v1 = ((style + 1) * CELL - 1)
                    / (float) (STYLES * CELL);
            float[][] uvs = {{u0, v1}, {u1, v1}, {u1, v0}, {u0, v0}};
            BlockPos lightPos = hole.pos().relative(face);
            int light = LevelRenderer.getLightColor(mc.level,
                    lightPos);
            // One winding only: entityTranslucent does not
            // cull, so a second winding would double-blend
            // every translucent pixel (Codex review). The
            // tangent basis satisfies ru x rv = n, so this
            // order faces outward.
            for (int i = 0; i < 4; i++) {
                Vec3 p = corners[i];
                consumer.vertex(matrix, (float) p.x,
                                (float) p.y, (float) p.z)
                        .color(255, 255, 255, alpha)
                        .uv(uvs[i][0], uvs[i][1])
                        .overlayCoords(
                                OverlayTexture.NO_OVERLAY)
                        .uv2(light)
                        .normal(normalMatrix, (float) n.x,
                                (float) n.y, (float) n.z)
                        .endVertex();
            }
            drew = true;
        }
        if (drew) {
            buffers.endBatch(type);
        }
    }

    // ------------------------------------------------------------ atlas

    private static ResourceLocation atlas(Minecraft mc) {
        if (atlasLocation != null) {
            return atlasLocation;
        }
        NativeImage image = new NativeImage(VARIANTS * CELL,
                STYLES * CELL, true);
        for (int style = 0; style < STYLES; style++) {
            for (int variant = 0; variant < VARIANTS; variant++) {
                drawCell(image, variant * CELL, style * CELL,
                        style, new Random(
                                0x5A0L + style * 131L + variant));
            }
        }
        DynamicTexture texture = new DynamicTexture(image);
        atlasLocation = mc.getTextureManager().register(
                "saomod_bullet_holes", texture);
        return atlasLocation;
    }

    /** One 128x128 decal. Centre 64,64; the visible damage
     *  stays inside radius ~58 so neighbouring cells and the
     *  block edge never clip it. */
    private static void drawCell(NativeImage img, int ox, int oy,
                                 int style, Random rnd) {
        double cx = 64.0;
        double cy = 64.0;
        switch (style) {
            case BulletHoles.STYLE_STONE -> {
                // Pale chipped crater, radial cracks, black core.
                disc(img, ox, oy, cx, cy, 34, 178, 182, 188, 150,
                        0.35, rnd);
                disc(img, ox, oy, cx, cy, 24, 150, 152, 158, 170,
                        0.4, rnd);
                cracks(img, ox, oy, cx, cy, 9, 26, 58, 2.2,
                        28, 28, 34, 215, rnd);
                disc(img, ox, oy, cx, cy, 13, 52, 52, 58, 235,
                        0.3, rnd);
                disc(img, ox, oy, cx, cy, 8, 6, 6, 8, 255,
                        0.25, rnd);
                speckles(img, ox, oy, cx, cy, 20, 52, 26,
                        120, 122, 128, 160, rnd);
            }
            case BulletHoles.STYLE_WOOD -> {
                // Splinters along the grain, dark torn hole.
                double grain = rnd.nextDouble() * Math.PI;
                for (int i = 0; i < 16; i++) {
                    double off = (rnd.nextDouble() - 0.5) * 44;
                    double len = 26 + rnd.nextDouble() * 30;
                    double px = cx - Math.sin(grain) * off;
                    double py = cy + Math.cos(grain) * off;
                    boolean light = rnd.nextBoolean();
                    line(img, ox, oy,
                            px - Math.cos(grain) * len / 2,
                            py - Math.sin(grain) * len / 2,
                            px + Math.cos(grain) * len / 2,
                            py + Math.sin(grain) * len / 2,
                            1.6 + rnd.nextDouble() * 1.8,
                            light ? 196 : 92, light ? 158 : 62,
                            light ? 104 : 34, 175);
                }
                cracks(img, ox, oy, cx, cy, 6, 14, 44, 2.0,
                        70, 44, 22, 210, rnd);
                disc(img, ox, oy, cx, cy, 12, 58, 36, 18, 240,
                        0.45, rnd);
                disc(img, ox, oy, cx, cy, 7, 10, 6, 3, 255,
                        0.3, rnd);
            }
            case BulletHoles.STYLE_METAL -> {
                // No through-hole: dent, silver scrape, dark pit.
                disc(img, ox, oy, cx, cy, 30, 96, 100, 108, 130,
                        0.25, rnd);
                arc(img, ox, oy, cx - 4, cy - 5, 20,
                        Math.PI * 0.7, Math.PI * 1.7, 5,
                        214, 220, 228, 200);
                arc(img, ox, oy, cx + 3, cy + 4, 15,
                        Math.PI * 1.8, Math.PI * 2.7, 4,
                        60, 64, 72, 200);
                for (int i = 0; i < 10; i++) {
                    double a = rnd.nextDouble() * Math.PI * 2;
                    double len = 18 + rnd.nextDouble() * 26;
                    line(img, ox, oy, cx, cy,
                            cx + Math.cos(a) * len,
                            cy + Math.sin(a) * len, 1.4,
                            205, 212, 220, 170);
                }
                disc(img, ox, oy, cx, cy, 9, 38, 40, 46, 245,
                        0.3, rnd);
                disc(img, ox, oy, cx - 2, cy - 2, 4,
                        150, 156, 164, 220, 0.2, rnd);
            }
            case BulletHoles.STYLE_GLASS -> {
                // Cracks only -- the pane never breaks.
                cracks(img, ox, oy, cx, cy, 11, 16, 60, 1.7,
                        238, 246, 250, 225, rnd);
                for (int ring = 0; ring < 3; ring++) {
                    double rad = 16 + ring * 13
                            + rnd.nextDouble() * 5;
                    double start = rnd.nextDouble() * Math.PI * 2;
                    arc(img, ox, oy, cx, cy, rad, start,
                            start + 2.2 + rnd.nextDouble() * 2.4,
                            1.6, 230, 240, 246, 190);
                }
                disc(img, ox, oy, cx, cy, 7, 240, 248, 252, 210,
                        0.5, rnd);
                disc(img, ox, oy, cx, cy, 3, 70, 84, 92, 230,
                        0.3, rnd);
            }
            case BulletHoles.STYLE_SOFT -> {
                // Dug-out crater with thrown clumps.
                disc(img, ox, oy, cx, cy, 36, 104, 88, 66, 140,
                        0.45, rnd);
                disc(img, ox, oy, cx, cy, 24, 82, 66, 46, 185,
                        0.45, rnd);
                disc(img, ox, oy, cx, cy, 13, 44, 34, 22, 240,
                        0.4, rnd);
                disc(img, ox, oy, cx, cy, 7, 16, 12, 7, 255,
                        0.3, rnd);
                speckles(img, ox, oy, cx, cy, 24, 58, 40,
                        122, 102, 74, 190, rnd);
                speckles(img, ox, oy, cx, cy, 10, 44, 18,
                        66, 52, 36, 190, rnd);
            }
            default -> {
                // STYLE_SCORCH: GL blast burn, fading edge,
                // ember specks near the centre.
                for (int rad = 58; rad > 8; rad -= 5) {
                    int alpha = (int) (215.0 * (58 - rad) / 50.0)
                            + 30;
                    disc(img, ox, oy, cx, cy, rad, 18, 14, 12,
                            Math.min(235, alpha), 0.3, rnd);
                }
                cracks(img, ox, oy, cx, cy, 8, 20, 56, 2.6,
                        8, 6, 5, 230, rnd);
                disc(img, ox, oy, cx, cy, 12, 5, 4, 4, 250,
                        0.35, rnd);
                speckles(img, ox, oy, cx, cy, 6, 34, 26,
                        255, 122, 40, 210, rnd);
                speckles(img, ox, oy, cx, cy, 18, 54, 30,
                        40, 34, 30, 200, rnd);
            }
        }
    }

    // ------------------------------------------------------------ drawing

    private static void px(NativeImage img, int ox, int oy,
                           int x, int y, int r, int g, int b,
                           int a) {
        if (x < 0 || y < 0 || x >= CELL || y >= CELL || a <= 0) {
            return;
        }
        int dst = img.getPixelRGBA(ox + x, oy + y);
        int da = (dst >>> 24) & 0xFF;
        int dr = dst & 0xFF;
        int dg = (dst >>> 8) & 0xFF;
        int db = (dst >>> 16) & 0xFF;
        // Straight-alpha source-over (Codex review): divide
        // the accumulated colour back out by the resulting
        // alpha, or translucent marks render double-dark.
        double sa = a / 255.0;
        double daFrac = da / 255.0;
        double outAFrac = sa + daFrac * (1.0 - sa);
        int outA = (int) Math.round(outAFrac * 255.0);
        int outR = outAFrac <= 0.0 ? 0 : (int) Math.round(
                (r * sa + dr * daFrac * (1.0 - sa)) / outAFrac);
        int outG = outAFrac <= 0.0 ? 0 : (int) Math.round(
                (g * sa + dg * daFrac * (1.0 - sa)) / outAFrac);
        int outB = outAFrac <= 0.0 ? 0 : (int) Math.round(
                (b * sa + db * daFrac * (1.0 - sa)) / outAFrac);
        img.setPixelRGBA(ox + x, oy + y,
                (outA << 24) | (outB << 16) | (outG << 8) | outR);
    }

    private static void disc(NativeImage img, int ox, int oy,
                             double cx, double cy, double rad,
                             int r, int g, int b, int a,
                             double irregular, Random rnd) {
        double p1 = rnd.nextDouble() * Math.PI * 2;
        double p2 = rnd.nextDouble() * Math.PI * 2;
        int lo = (int) Math.floor(-rad * 1.3);
        int hi = (int) Math.ceil(rad * 1.3);
        for (int dy = lo; dy <= hi; dy++) {
            for (int dx = lo; dx <= hi; dx++) {
                double dist = Math.hypot(dx, dy);
                double ang = Math.atan2(dy, dx);
                double edge = rad * (1.0
                        + irregular * 0.35 * Math.sin(ang * 3 + p1)
                        + irregular * 0.25 * Math.sin(ang * 5 + p2));
                if (dist > edge) {
                    continue;
                }
                double feather = Math.min(1.0,
                        (edge - dist) / Math.max(2.0, rad * 0.18));
                px(img, ox, oy, (int) Math.round(cx + dx),
                        (int) Math.round(cy + dy), r, g, b,
                        (int) Math.round(a * feather));
            }
        }
    }

    private static void line(NativeImage img, int ox, int oy,
                             double x0, double y0, double x1,
                             double y1, double width,
                             int r, int g, int b, int a) {
        double len = Math.hypot(x1 - x0, y1 - y0);
        int steps = Math.max(1, (int) Math.ceil(len * 2));
        int brush = Math.max(0, (int) Math.round(width / 2));
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            int x = (int) Math.round(x0 + (x1 - x0) * t);
            int y = (int) Math.round(y0 + (y1 - y0) * t);
            for (int dy = -brush; dy <= brush; dy++) {
                for (int dx = -brush; dx <= brush; dx++) {
                    if (dx * dx + dy * dy <= brush * brush + 1) {
                        px(img, ox, oy, x + dx, y + dy, r, g, b, a);
                    }
                }
            }
        }
    }

    private static void cracks(NativeImage img, int ox, int oy,
                               double cx, double cy, int count,
                               double minLen, double maxLen,
                               double width, int r, int g, int b,
                               int a, Random rnd) {
        for (int i = 0; i < count; i++) {
            double angle = rnd.nextDouble() * Math.PI * 2;
            double len = minLen
                    + rnd.nextDouble() * (maxLen - minLen);
            double x = cx;
            double y = cy;
            int segments = 3 + rnd.nextInt(3);
            for (int s = 0; s < segments; s++) {
                double segLen = len / segments;
                double nx = x + Math.cos(angle) * segLen;
                double ny = y + Math.sin(angle) * segLen;
                line(img, ox, oy, x, y, nx, ny,
                        width * (1.0 - 0.55 * s / segments),
                        r, g, b, a);
                x = nx;
                y = ny;
                angle += (rnd.nextDouble() - 0.5) * 0.7;
            }
        }
    }

    private static void arc(NativeImage img, int ox, int oy,
                            double cx, double cy, double rad,
                            double start, double end, double width,
                            int r, int g, int b, int a) {
        int steps = Math.max(8,
                (int) Math.ceil(Math.abs(end - start) * rad * 2));
        double px0 = cx + Math.cos(start) * rad;
        double py0 = cy + Math.sin(start) * rad;
        for (int i = 1; i <= steps; i++) {
            double ang = start + (end - start) * i / steps;
            double px1 = cx + Math.cos(ang) * rad;
            double py1 = cy + Math.sin(ang) * rad;
            line(img, ox, oy, px0, py0, px1, py1, width,
                    r, g, b, a);
            px0 = px1;
            py0 = py1;
        }
    }

    private static void speckles(NativeImage img, int ox, int oy,
                                 double cx, double cy,
                                 double minDist, double maxDist,
                                 int count, int r, int g, int b,
                                 int a, Random rnd) {
        for (int i = 0; i < count; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            double dist = minDist
                    + rnd.nextDouble() * (maxDist - minDist);
            int x = (int) Math.round(cx + Math.cos(ang) * dist);
            int y = (int) Math.round(cy + Math.sin(ang) * dist);
            int s = rnd.nextInt(3);
            for (int dy = -s; dy <= s; dy++) {
                for (int dx = -s; dx <= s; dx++) {
                    if (Math.abs(dx) + Math.abs(dy) <= s) {
                        px(img, ox, oy, x + dx, y + dy, r, g, b, a);
                    }
                }
            }
        }
    }
}
