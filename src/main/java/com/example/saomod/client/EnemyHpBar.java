package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.BossEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * fix259/fix261/fix284: SAO-style enemy HP gauge instead of the
 * vanilla boss bar. fix284 (user screenshot image-18599686.png:
 * gauges were huge chevrons, names overlapped into clutter;
 * references image-ede0f985.png / image-63aa7f2f.png: smooth
 * tapered ribbon floating in the world): no name display at all,
 * and the gauge is a small three-dimensional arc ribbon rendered
 * in world space above the enemy's head -- an extruded annulus
 * segment (top / side / bottom faces with simple shading, white
 * outline underlay, tapered ends) on the far side of the enemy
 * from the camera, so it has real perspective and is occluded by
 * the body and terrain like a physical object, instead of a flat
 * screen-space sticker. The look is only a visual reference; no
 * code or images from the referenced mod are used. HP value
 * eases toward the real HP instead of jumping, colour is a
 * continuous green-yellow-red gradient, and a pale trailing
 * ghost shows where damage just landed. Bosses stack many arc
 * ribbons upward (one per 100 max HP, so 3-8 bars for the
 * current 300-800 HP bosses): the lower bars stay full green and
 * only the top bar drains, then the next one. A small red SAO
 * cursor diamond floats over the gauge (screen overlay). The
 * vanilla ServerBossEvent bar was removed from BossEntity. Pure
 * client display; no packets, no protocol change.
 *
 * fix308 (user: make the enemy HP gauge face the player): the
 * arc used to lie in a near-horizontal ring plane over the head,
 * so at eye level it read as a thin sliver. It is now a
 * camera-facing billboard arc: the ribbon plane is spanned by
 * the camera's right/up vectors, so the full arc always faces
 * the player from any angle or height, still extruded in 3D
 * (thickness along the camera forward) and occluded by terrain
 * and bodies. Boss bars become concentric arcs instead of a
 * vertical stack, since upright arcs would overlap.
 *
 * fix310 (user: reverse the gauge horizontally, and make the
 * arc itself visible from this side): the fill is now anchored
 * at the player's right end and drains from the left (the
 * mirror of fix308), and the arc bows toward the camera -- its
 * middle sits nearest the player and the ends recede -- so the
 * curved part of the ribbon presents its front face to the
 * player instead of lying in a flat plane over the head.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class EnemyHpBar {

    /** Boss arc gauges: one stacked bar per this much max HP. */
    static final float HP_PER_BAR = 100.0F;
    private static final int MAX_SHOWN = 14;
    private static final double NORMAL_RANGE = 40.0;
    private static final double BOSS_RANGE = 80.0;
    /** Total angle of the 3D arc ribbon (radians). */
    private static final double ARC_SPAN = 2.6;
    private static final double BOSS_ARC_SPAN = 2.4;
    /** Vertical squash of the facing arc (height = radius * this),
     *  so it stays a shallow SAO arc instead of a tall rainbow. */
    private static final double ARC_RISE = 0.62;
    private static final ResourceLocation WHITE_TEXTURE =
            new ResourceLocation("minecraft",
                    "textures/block/white_concrete.png");

    private static Matrix4f projection;
    private static Matrix4f modelView;
    private static Vec3 cameraPos = Vec3.ZERO;
    /** Camera basis for the facing (billboard) arc, fix308. */
    private static Vec3 cameraRight = new Vec3(1, 0, 0);
    private static Vec3 cameraUp = new Vec3(0, 1, 0);
    private static Vec3 cameraForward = new Vec3(0, 0, 1);
    /** Trailing ghost HP per entity id (damage just taken). */
    private static final Map<Integer, Float> GHOST = new HashMap<>();
    /** Eased display HP per entity id, so the fill drains smoothly. */
    private static final Map<Integer, Float> DISPLAY = new HashMap<>();

    private EnemyHpBar() {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage()
                != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        projection = new Matrix4f(event.getProjectionMatrix());
        modelView = new Matrix4f(event.getPoseStack().last().pose());
        cameraPos = event.getCamera().getPosition();
        cameraForward = new Vec3(event.getCamera().getLookVector())
                .normalize();
        cameraUp = new Vec3(event.getCamera().getUpVector())
                .normalize();
        cameraRight = new Vec3(event.getCamera().getLeftVector())
                .scale(-1.0).normalize();
        renderWorldGauges(event);
    }

    // fix275: unique inner class name -- see ImmortalObjectHud.
    // Two "Overlay" holders with the same handler signature made
    // Forge's ASM handler class collide and crash common_setup
    // with a duplicate overlay registration.
    @Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT,
            bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class EnemyHpOverlay {
        private EnemyHpOverlay() {
        }

        @SubscribeEvent
        public static void onRegisterOverlays(
                RegisterGuiOverlaysEvent event) {
            event.registerAboveAll("enemy_hp_bar",
                    (gui, guiGraphics, partialTick, screenWidth,
                            screenHeight) -> drawCursors(guiGraphics,
                            partialTick, screenWidth, screenHeight));
        }
    }

    private record Shown(LivingEntity entity, boolean boss, double dist) {
    }

    private static List<Shown> collectShown(Minecraft mc) {
        List<Shown> shown = new ArrayList<>();
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living)
                    || !living.isAlive() || living == mc.player
                    || living.isInvisible()) {
                continue;
            }
            boolean boss = living instanceof BossEntity b
                    && !b.isAlliedSummon();
            boolean hostile = boss || living instanceof Enemy
                    || (living instanceof Mob mob
                            && mob.getTarget() == mc.player);
            if (!hostile) {
                continue;
            }
            double dist = mc.player.distanceTo(living);
            if (dist > (boss ? BOSS_RANGE : NORMAL_RANGE)) {
                continue;
            }
            if (!mc.player.hasLineOfSight(living)) {
                continue;
            }
            shown.add(new Shown(living, boss, dist));
        }
        // Bosses first, then nearest; cap the clutter.
        shown.sort((a, b) -> a.boss != b.boss
                ? (a.boss ? -1 : 1)
                : Double.compare(a.dist, b.dist));
        if (shown.size() > MAX_SHOWN) {
            shown = shown.subList(0, MAX_SHOWN);
        }
        return shown;
    }

    private static boolean hidden(Minecraft mc) {
        return mc.player == null || mc.level == null
                || mc.options.hideGui || mc.screen != null
                || !mc.player.isAlive();
    }

    /**
     * The 3D arc ribbons, drawn in world space after translucent
     * blocks so terrain and bodies occlude them naturally.
     */
    private static void renderWorldGauges(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (hidden(mc)) {
            return;
        }
        List<Shown> shown = collectShown(mc);
        if (shown.isEmpty()) {
            return;
        }
        float partialTick = event.getPartialTick();
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        RenderType type = RenderType.entityTranslucent(WHITE_TEXTURE);
        MultiBufferSource.BufferSource buffers =
                mc.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(type);
        // Far to near so nearer translucent gauges sit on top.
        for (int i = shown.size() - 1; i >= 0; i--) {
            drawGauge3D(consumer, matrix, normal, mc, shown.get(i),
                    partialTick, camera);
        }
        buffers.endBatch(type);
        if (GHOST.size() > 128) {
            GHOST.keySet().removeIf(id -> mc.level.getEntity(id) == null);
            DISPLAY.keySet().removeIf(id -> mc.level.getEntity(id) == null);
        }
    }

    private static void drawGauge3D(VertexConsumer consumer,
                                    Matrix4f matrix, Matrix3f normal,
                                    Minecraft mc, Shown s,
                                    float partialTick, Vec3 camera) {
        LivingEntity e = s.entity;
        float alpha = fade(s);
        if (alpha <= 0.02F) {
            return;
        }
        float maxHp = Math.max(1.0F, e.getMaxHealth());
        float hp = Math.max(0.0F, Math.min(maxHp, e.getHealth()));
        // Eased display HP: the fill glides to the real HP instead
        // of jumping a chunk per hit; healing shows at once.
        float shownHp = DISPLAY.getOrDefault(e.getId(), hp);
        if (hp >= shownHp) {
            shownHp = hp;
        } else {
            shownHp += (hp - shownHp) * 0.22F;
            if (shownHp - hp < 0.05F) {
                shownHp = hp;
            }
        }
        DISPLAY.put(e.getId(), shownHp);
        float ghost = GHOST.getOrDefault(e.getId(), hp);
        ghost += (hp - ghost) * 0.05F;
        if (Math.abs(hp - ghost) < 0.05F || ghost < hp) {
            ghost = hp;
        }
        GHOST.put(e.getId(), ghost);

        Vec3 pos = e.getPosition(partialTick);
        double bob = Math.sin((mc.level.getGameTime() + partialTick)
                * 0.15 + e.getId()) * 0.02;
        double radius = clamp(e.getBbWidth() * 0.78, 0.45,
                s.boss ? 2.4 : 0.95);
        double band = clamp(radius * 0.20, 0.085, 0.30);
        double thick = clamp(radius * 0.11, 0.05, 0.13);
        // fix308: billboard arc facing the player -- the ribbon
        // plane is the camera's right/up plane, centred just over
        // the head, so the gauge always presents its full face.
        double span = s.boss ? BOSS_ARC_SPAN : ARC_SPAN;
        Vec3 center = pos.add(0, e.getBbHeight()
                + (s.boss ? 0.30 : 0.22) + bob, 0).subtract(camera);

        int bars = s.boss
                ? Math.max(1, (int) Math.ceil(maxHp / HP_PER_BAR)) : 1;
        for (int i = 0; i < bars; i++) {
            float capacity = s.boss
                    ? Math.min(HP_PER_BAR, maxHp - i * HP_PER_BAR) : maxHp;
            float frac = s.boss
                    ? clampF((shownHp - i * HP_PER_BAR) / capacity)
                    : clampF(shownHp / maxHp);
            float ghostFrac = s.boss
                    ? clampF((ghost - i * HP_PER_BAR) / capacity)
                    : clampF(ghost / maxHp);
            // Boss bars are concentric arcs (outer = later bars).
            double radiusH = radius + i * (band + 0.05);
            gaugeLayers(consumer, matrix, normal, center, radiusH,
                    radiusH * ARC_RISE, band, thick, span, frac,
                    ghostFrac, alpha);
        }
    }

    /**
     * One gauge = white outline underlay, dark track, pale ghost,
     * coloured fill, each a slightly raised extruded ribbon so the
     * layers never z-fight.
     */
    private static void gaugeLayers(VertexConsumer consumer,
                                    Matrix4f matrix, Matrix3f normal,
                                    Vec3 center, double radiusH,
                                    double radiusV, double band,
                                    double thick, double span,
                                    float frac, float ghostFrac,
                                    float alpha) {
        // Layers step toward the camera (outline farthest, fill
        // nearest) so the facing faces never z-fight.
        arcRibbon3D(consumer, matrix, normal,
                center.add(cameraForward.scale(0.012)), radiusH,
                radiusV, band + 0.035, thick + 0.02, span, 1.0F,
                0xFFFFFF, alpha * 0.95F);
        arcRibbon3D(consumer, matrix, normal, center, radiusH,
                radiusV, band, thick, span, 1.0F,
                0x20262B, alpha * 0.88F);
        if (ghostFrac > frac) {
            arcRibbon3D(consumer, matrix, normal,
                    center.add(cameraForward.scale(-0.006)), radiusH,
                    radiusV, band * 0.92, thick, span, ghostFrac,
                    0xD8E8EC, alpha * 0.9F);
        }
        if (frac > 0.0F) {
            arcRibbon3D(consumer, matrix, normal,
                    center.add(cameraForward.scale(-0.012)), radiusH,
                    radiusV, band * 0.92, thick, span, frac,
                    hpColor(frac) & 0x00FFFFFF, alpha);
        }
    }

    /**
     * Extruded annulus segment in the camera-facing plane
     * (fix308): front, back, outer and inner faces with simple
     * per-face shading, band width and thickness tapering toward
     * both ends of the full arc. The arc is centred on the
     * camera-up direction. fix310: fill is anchored at the
     * player's right end and drains from the left (horizontal
     * mirror of fix308), and the arc bows toward the camera so
     * its curved middle is nearest the player and the arc reads
     * from this side. {@code frac} 1 = whole arc.
     */
    private static void arcRibbon3D(VertexConsumer consumer,
                                    Matrix4f matrix, Matrix3f normal,
                                    Vec3 center, double radiusH,
                                    double radiusV, double band,
                                    double thick, double span,
                                    float frac, int rgb, float alpha) {
        if (frac <= 0.0F || alpha <= 0.01F) {
            return;
        }
        int a = (int) Math.round(255 * Math.min(1.0F, alpha));
        int r = (rgb >> 16) & 0xFF;
        int gr = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        // Angle in the right/up plane, 90 degrees = straight up
        // on screen; fix310: start at the right end and fill
        // toward the left, so the remaining HP sits on the
        // player's right and drains from the left.
        double start = Math.PI / 2.0 - span / 2.0;
        double end = start + span * Math.min(1.0F, frac);
        int segments = Math.max(6, (int) Math.round(40 * frac));
        // How far the arc's middle bows toward the player
        // (fix310), so the curved part is visible from this side
        // and the ends recede behind it.
        double bowDepth = clamp(radiusH * 0.38, 0.12, 0.60);
        // Ring points per step: outer-front, inner-front,
        // outer-back, inner-back (front = toward the player).
        Vec3[][] ring = new Vec3[segments + 1][4];
        for (int i = 0; i <= segments; i++) {
            double t = (double) i / segments;
            double angle = start + (end - start) * t;
            // Position along the full arc measured from its left
            // end, so taper and bow stay put as the fill drains.
            double u = 1.0 - frac + frac * t;
            double taper = 0.45 + 0.55
                    * Math.pow(Math.sin(Math.PI * u), 0.7);
            double halfBand = band * taper / 2.0;
            double halfThick = thick * taper / 2.0;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            Vec3 base = center
                    .add(cameraRight.scale(cos * radiusH))
                    .add(cameraUp.scale(sin * radiusV))
                    .add(cameraForward.scale(
                            -bowDepth * Math.sin(Math.PI * u)));
            Vec3 radial = cameraRight.scale(cos)
                    .add(cameraUp.scale(sin)).normalize();
            Vec3 outer = base.add(radial.scale(halfBand));
            Vec3 inner = base.add(radial.scale(-halfBand));
            Vec3 front = cameraForward.scale(-halfThick);
            Vec3 back = cameraForward.scale(halfThick);
            ring[i][0] = outer.add(front);
            ring[i][1] = inner.add(front);
            ring[i][2] = outer.add(back);
            ring[i][3] = inner.add(back);
        }
        for (int i = 0; i < segments; i++) {
            Vec3[] p = ring[i];
            Vec3[] q = ring[i + 1];
            quad(consumer, matrix, normal, p[0], q[0], q[1], p[1],
                    r, gr, b, a, 1.0F);   // front, brightest
            quad(consumer, matrix, normal, p[2], q[2], q[0], p[0],
                    r, gr, b, a, 0.72F);  // outer side
            quad(consumer, matrix, normal, p[1], q[1], q[3], p[3],
                    r, gr, b, a, 0.55F);  // inner side
            quad(consumer, matrix, normal, p[3], q[3], q[2], p[2],
                    r, gr, b, a, 0.40F);  // back
        }
        // End caps.
        Vec3[] first = ring[0];
        Vec3[] last = ring[segments];
        quad(consumer, matrix, normal, first[0], first[1], first[3],
                first[2], r, gr, b, a, 0.8F);
        quad(consumer, matrix, normal, last[1], last[0], last[2],
                last[3], r, gr, b, a, 0.8F);
    }

    /** One shaded quad, both windings (no culling surprises). */
    private static void quad(VertexConsumer consumer, Matrix4f matrix,
                             Matrix3f normal, Vec3 v0, Vec3 v1, Vec3 v2,
                             Vec3 v3, int r, int gr, int b, int alpha,
                             float shade) {
        int sr = Math.min(255, (int) (r * shade));
        int sg = Math.min(255, (int) (gr * shade));
        int sb = Math.min(255, (int) (b * shade));
        Vec3[] quad = { v0, v1, v2, v3 };
        for (int flip = 0; flip < 2; flip++) {
            for (int v = 0; v < 4; v++) {
                Vec3 c = quad[flip == 0 ? v : 3 - v];
                consumer.vertex(matrix, (float) c.x, (float) c.y,
                                (float) c.z)
                        .color(sr, sg, sb, alpha)
                        .uv(0.0F, 0.0F)
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(0xF000F0)
                        .normal(normal, 0.0F, 1.0F, 0.0F)
                        .endVertex();
            }
        }
    }

    /** Small red cursor diamonds over the gauges (no name). */
    private static void drawCursors(GuiGraphics g, float partialTick,
                                    int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (hidden(mc) || projection == null || modelView == null) {
            return;
        }
        for (Shown s : collectShown(mc)) {
            LivingEntity e = s.entity;
            float alpha = fade(s);
            if (alpha <= 0.02F) {
                continue;
            }
            Vec3 pos = e.getPosition(partialTick);
            int bars = s.boss ? Math.max(1, (int) Math.ceil(
                    Math.max(1.0F, e.getMaxHealth()) / HP_PER_BAR)) : 1;
            double radius = clamp(e.getBbWidth() * 0.78, 0.45,
                    s.boss ? 2.4 : 0.95);
            double band = clamp(radius * 0.20, 0.085, 0.30);
            // Top of the outermost facing arc, along camera up;
            // fix310: the arc middle bows toward the player, so
            // the cursor follows it toward the camera too.
            double outerRadius = radius + (bars - 1) * (band + 0.05);
            double arcTop = outerRadius * ARC_RISE + 0.28;
            Vec3 topWorld = pos.add(0, e.getBbHeight()
                    + (s.boss ? 0.30 : 0.22), 0)
                    .add(cameraUp.scale(arcTop))
                    .add(cameraForward.scale(
                            -clamp(outerRadius * 0.38, 0.12, 0.60)));
            double[] top = project(topWorld,
                    screenWidth, screenHeight);
            if (top == null || top[0] < -40 || top[0] > screenWidth + 40
                    || top[1] < -40 || top[1] > screenHeight + 40) {
                continue;
            }
            double bob = Math.sin((mc.level.getGameTime() + partialTick)
                    * 0.15 + e.getId()) * 1.0;
            int cursorY = (int) Math.round(top[1] + bob);
            int cursorSize = s.boss ? 4 : 3;
            diamond(g, (int) Math.round(top[0]), cursorY, cursorSize,
                    alpha);
        }
    }

    /**
     * SAO cursor, after the reference: a tall red diamond (taller
     * than wide) with a faceted top and dark core, drawn as
     * anti-aliased polygons.
     */
    private static void diamond(GuiGraphics g, int cx, int cy, int size,
                                float alpha) {
        double halfW = size;
        double halfH = size * 1.7;
        polygon(g, new double[][] {
                { cx, cy - halfH }, { cx + halfW, cy },
                { cx, cy + halfH }, { cx - halfW, cy } },
                withAlpha(0xFFE02020, alpha));
        polygon(g, new double[][] {
                { cx, cy - halfH }, { cx + halfW, cy },
                { cx, cy }, { cx - halfW, cy } },
                withAlpha(0xFFFF7A4A, alpha * 0.85F));
        double coreW = Math.max(0.8, size / 3.0);
        double coreH = Math.max(1.6, halfH / 3.0);
        polygon(g, new double[][] {
                { cx, cy - coreH }, { cx + coreW, cy },
                { cx, cy + coreH }, { cx - coreW, cy } },
                withAlpha(0xFF8F0E0E, alpha));
    }

    /**
     * Scanline polygon fill with anti-aliased left/right edges:
     * edge pixels get alpha proportional to their coverage.
     */
    private static void polygon(GuiGraphics g, double[][] pts, int color) {
        double minY = Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (double[] p : pts) {
            minY = Math.min(minY, p[1]);
            maxY = Math.max(maxY, p[1]);
        }
        int baseAlpha = (color >>> 24) & 0xFF;
        int rgb = color & 0x00FFFFFF;
        int y0 = (int) Math.floor(minY);
        int y1 = (int) Math.ceil(maxY);
        double[] xs = new double[pts.length];
        for (int y = y0; y < y1; y++) {
            double scan = y + 0.5;
            int n = 0;
            for (int i = 0; i < pts.length; i++) {
                double[] a = pts[i];
                double[] b = pts[(i + 1) % pts.length];
                if ((a[1] <= scan && b[1] > scan)
                        || (b[1] <= scan && a[1] > scan)) {
                    xs[n++] = a[0] + (scan - a[1])
                            * (b[0] - a[0]) / (b[1] - a[1]);
                }
            }
            if (n < 2) {
                continue;
            }
            java.util.Arrays.sort(xs, 0, n);
            for (int i = 0; i + 1 < n; i += 2) {
                fillSpan(g, y, xs[i], xs[i + 1], rgb, baseAlpha);
            }
        }
    }

    /** One anti-aliased horizontal span from x0 to x1 on row y. */
    private static void fillSpan(GuiGraphics g, int y, double x0,
                                 double x1, int rgb, int baseAlpha) {
        if (x1 <= x0 || baseAlpha <= 0) {
            return;
        }
        int leftPx = (int) Math.floor(x0);
        int rightPx = (int) Math.floor(x1);
        if (leftPx == rightPx) {
            int a = (int) Math.round(baseAlpha * (x1 - x0));
            if (a > 0) {
                g.fill(leftPx, y, leftPx + 1, y + 1, (a << 24) | rgb);
            }
            return;
        }
        double leftCover = (leftPx + 1) - x0;
        int la = (int) Math.round(baseAlpha * leftCover);
        if (la > 0) {
            g.fill(leftPx, y, leftPx + 1, y + 1, (la << 24) | rgb);
        }
        if (rightPx > leftPx + 1) {
            g.fill(leftPx + 1, y, rightPx, y + 1,
                    (baseAlpha << 24) | rgb);
        }
        double rightCover = x1 - rightPx;
        int ra = (int) Math.round(baseAlpha * rightCover);
        if (ra > 0) {
            g.fill(rightPx, y, rightPx + 1, y + 1, (ra << 24) | rgb);
        }
    }

    /**
     * Continuous HP colour: red at 0, through yellow at half, to
     * green at full -- no abrupt step when crossing a threshold.
     * Very low HP still pulses gently.
     */
    private static int hpColor(float frac) {
        float f = clampF(frac);
        int r;
        int gr;
        if (f < 0.5F) {
            float t = f / 0.5F;
            r = 0xF0;
            gr = (int) (0x30 + (0xC5 - 0x30) * t);
        } else {
            float t = (f - 0.5F) / 0.5F;
            r = (int) (0xF5 + (0x35 - 0xF5) * t);
            gr = (int) (0xC5 + (0xD1 - 0xC5) * t);
        }
        if (f <= 0.2F) {
            float pulse = 0.8F + 0.2F * (float) Math.sin(
                    System.currentTimeMillis() / 200.0);
            r = (int) (r * pulse);
            gr = (int) (gr * pulse);
        }
        return 0xFF000000 | (r << 16) | (gr << 8) | 0x30;
    }

    private static float fade(Shown s) {
        double full = s.boss ? 48.0 : 16.0;
        double end = s.boss ? BOSS_RANGE : NORMAL_RANGE;
        if (s.dist <= full) {
            return 1.0F;
        }
        return (float) Math.max(0.0, 1.0 - (s.dist - full) / (end - full));
    }

    /** World point -> GUI coords, or null when behind the camera. */
    private static double[] project(Vec3 world, int screenWidth,
                                    int screenHeight) {
        Vector4f v = new Vector4f(
                (float) (world.x - cameraPos.x),
                (float) (world.y - cameraPos.y),
                (float) (world.z - cameraPos.z), 1.0F);
        v.mul(modelView);
        if (v.z > -0.1F) {
            return null;
        }
        v.mul(projection);
        if (v.w == 0.0F) {
            return null;
        }
        double ndcX = v.x / v.w;
        double ndcY = v.y / v.w;
        return new double[] {
                (ndcX * 0.5 + 0.5) * screenWidth,
                (0.5 - ndcY * 0.5) * screenHeight };
    }

    private static int withAlpha(int color, float alpha) {
        int a = (int) (255 * Math.max(0.0F, Math.min(1.0F, alpha)));
        return (a << 24) | (color & 0x00FFFFFF);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static float clampF(float v) {
        return Math.max(0.0F, Math.min(1.0F, v));
    }
}
