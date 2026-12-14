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
 *
 * fix311 (user: the arc looks creepy, make it like the
 * reference; then: change only the presentation, reference
 * image-aa36db38.png): the arc is gone. Normal enemies get a
 * straight angular SAO ribbon over the head -- slanted silver
 * cap at the left end, white outline, glossy highlight stripe,
 * and a folded tab curling up at the right end, still a
 * camera-facing extruded prism, fill anchored right draining
 * from the left (fix310 direction kept). Bosses change
 * presentation only, front reference image-88747b70.png: red
 * cursor and boss name float over the head, and the stacked
 * angular bars (one per 100 max HP, top bar drains first)
 * extend to the player's right of the boss in world space,
 * left tips staggered (lower bars start further left), the
 * cut-off right ends completed with the folded tab.
 *
 * fix312 (user: same as my own HP bar, the right half has its
 * bottom cut away; reference image-704a86bc.png): the ribbon
 * body now uses the own-HP stepped silhouette -- thick on the
 * left, and at ~55% across the bottom edge steps up diagonally
 * so the right half is thin (top 40% of the height only),
 * matching HpHud's bar shape. Applies to the outline, track,
 * ghost and fill of normal and boss bars alike. The little
 * folded tab poking out at the right end (fix311) is removed.
 *
 * fix313 (user, reference image-9555bf5b.png: remove the cut
 * part on the left): the slanted silver cap / wedge sticking
 * out at the left end is gone and the left edge is now a
 * straight vertical cut, flush with the bar body. Everything
 * else (stepped right half, right-anchored drain, boss stack)
 * is unchanged.
 *
 * fix315 (user, reference image-140446bd.png: make the HP bar
 * look like a semicircle like the image): the straight stepped
 * ribbon becomes a semicircular arc band -- a shallow half-ring
 * (smile curve) with a white outline and glossy highlight, the
 * band stepping thinner near the right tip like the reference.
 * Fill still anchored at the player's right tip and drains
 * along the arc from the left tip (fix310 direction); ghost,
 * colour gradient, boss name/stack presentation, occlusion and
 * ranges are unchanged.
 *
 * fix318 (user, references image-3dc5e0bb.png /
 * image-3a855068.png: keep the second image's material, bent
 * into a semicircle as-is): the straight ribbon of the second
 * reference is wrapped onto the fix315 semicircle without
 * changing its material -- a thick flat vivid fill sitting
 * flush inside a thick white border, near-black empty track,
 * pale blue-grey ghost, a thin pale highlight line near the
 * outer edge, and the stepped silhouette where the right half
 * is cut away to a thin band (diagonal step at ~55% along the
 * arc, not just at the tip). Boss rows lengthen to the left
 * with their right tips aligned, like the straight reference.
 *
 * fix320 (user: the HP bar wobbles and looks creepy): the
 * gauge no longer bobs up and down on a sine wave (world bars,
 * boss name and cursor alike), and the billboard basis is
 * stabilized -- yaw-only right vector with the pitch tilt
 * damped to 35% and capped, so moving the mouse up/down no
 * longer rolls and swings the bar. The HP/ghost easing is now
 * time-based instead of per-frame, so the drain speed does
 * not change with frame rate.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class EnemyHpBar {

    /** Boss arc gauges: one stacked bar per this much max HP. */
    static final float HP_PER_BAR = 100.0F;
    private static final int MAX_SHOWN = 14;
    private static final double NORMAL_RANGE = 40.0;
    private static final double BOSS_RANGE = 80.0;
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
    /** Last render time in ticks, for frame-rate independent easing. */
    private static double lastRenderTick = -1.0;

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
        // fix320: stabilized billboard basis. Using the raw
        // camera right/up vectors made the gauge roll and swing
        // with every mouse movement (the "wobble"). The right
        // vector is now yaw-only (always horizontal) and the
        // pitch tilt is damped to 35% and capped, so the bar
        // stays level and only turns to face the player.
        Vec3 look = new Vec3(event.getCamera().getLookVector())
                .normalize();
        double horiz = Math.hypot(look.x, look.z);
        Vec3 fwdH;
        if (horiz > 1.0E-4) {
            fwdH = new Vec3(look.x / horiz, 0.0, look.z / horiz);
        } else {
            double prev = Math.hypot(cameraForward.x, cameraForward.z);
            fwdH = prev > 1.0E-4
                    ? new Vec3(cameraForward.x / prev, 0.0,
                            cameraForward.z / prev)
                    : new Vec3(0.0, 0.0, -1.0);
        }
        double pitch = Math.asin(clamp(look.y, -1.0, 1.0));
        double tilt = clamp(-pitch * 0.35, -0.30, 0.30);
        double sinT = Math.sin(tilt);
        double cosT = Math.cos(tilt);
        cameraRight = new Vec3(-fwdH.z, 0.0, fwdH.x);
        cameraUp = new Vec3(-fwdH.x * sinT, cosT, -fwdH.z * sinT);
        cameraForward = new Vec3(fwdH.x * cosT, sinT, fwdH.z * cosT);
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
        // fix320: elapsed ticks since the last frame, so the
        // HP/ghost easing runs at the same speed at any fps
        // instead of stepping per rendered frame.
        double nowTick = mc.level.getGameTime() + partialTick;
        double dt = lastRenderTick < 0.0 ? 1.0 / 3.0
                : clamp(nowTick - lastRenderTick, 0.0, 2.0);
        lastRenderTick = nowTick;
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
                    partialTick, camera, dt);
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
                                    float partialTick, Vec3 camera,
                                    double dt) {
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
            shownHp += (hp - shownHp)
                    * (float) (1.0 - Math.exp(-dt * 0.75));
            if (shownHp - hp < 0.05F) {
                shownHp = hp;
            }
        }
        DISPLAY.put(e.getId(), shownHp);
        float ghost = GHOST.getOrDefault(e.getId(), hp);
        ghost += (hp - ghost) * (float) (1.0 - Math.exp(-dt * 0.155));
        if (Math.abs(hp - ghost) < 0.05F || ghost < hp) {
            ghost = hp;
        }
        GHOST.put(e.getId(), ghost);

        if (s.boss) {
            // fix311 front reference: stacked angular bars extend
            // to the player's right of the boss, top bar drains
            // first, lower bars' left tips staggered further left.
            int bars = bossBars(maxHp);
            double halfW = bossHalfW(e);
            double radiusX = halfW * 0.88;
            double radiusY = bossRadiusY(halfW);
            double band = clamp(radiusX * 0.11, 0.12, 0.22);
            double spacing = bossSpacing(halfW);
            Vec3 base = e.getPosition(partialTick)
                    .add(0, e.getBbHeight() + bossBaseLift(maxHp, e), 0)
                    .subtract(camera);
            for (int row = 0; row < bars; row++) {
                int i = bars - 1 - row;
                float capacity = Math.min(HP_PER_BAR,
                        maxHp - i * HP_PER_BAR);
                // fix318: lower rows lengthen to the left with
                // the right tips aligned, like the straight
                // reference bars.
                Vec3 center = base
                        .add(cameraRight.scale(
                                halfW * 0.78 - row * halfW * 0.045))
                        .add(cameraUp.scale(-row * spacing));
                arcLayers(consumer, matrix, normal, center,
                        radiusX + row * halfW * 0.045,
                        radiusY, band,
                        clampF((shownHp - i * HP_PER_BAR) / capacity),
                        clampF((ghost - i * HP_PER_BAR) / capacity),
                        alpha);
            }
            return;
        }
        Vec3 pos = e.getPosition(partialTick);
        double halfW = clamp(e.getBbWidth() * 0.85, 0.50, 1.05);
        double radiusX = halfW * 0.92;
        double radiusY = normalRadiusY(halfW);
        double band = clamp(radiusX * 0.24, 0.10, 0.20);
        // Arc tips sit at center height, the belly of the
        // semicircle dips radiusY below it: lift the center so
        // the belly clears the head.
        Vec3 center = pos.add(0,
                e.getBbHeight() + 0.28 + radiusY, 0)
                .subtract(camera);
        arcLayers(consumer, matrix, normal, center, radiusX, radiusY,
                band, clampF(shownHp / maxHp),
                clampF(ghost / maxHp), alpha);
    }

    // ---- fix315 semicircle layout helpers (shared with HUD) ----

    private static int bossBars(float maxHp) {
        return Math.max(1, (int) Math.ceil(maxHp / HP_PER_BAR));
    }

    private static double bossHalfW(LivingEntity e) {
        return clamp(e.getBbWidth() * 1.05, 1.25, 3.1);
    }

    private static double bossRadiusY(double halfW) {
        return clamp(halfW * 0.30, 0.30, 0.68);
    }

    private static double bossSpacing(double halfW) {
        return bossRadiusY(halfW) * 0.78 + 0.10;
    }

    /** Height of the top boss arc center above the head. */
    private static double bossBaseLift(float maxHp, LivingEntity e) {
        double halfW = bossHalfW(e);
        return 0.55 + bossRadiusY(halfW)
                + (bossBars(maxHp) - 1) * bossSpacing(halfW);
    }

    private static double normalRadiusY(double halfW) {
        return clamp(halfW * 0.62, 0.30, 0.62);
    }

    /**
     * fix315 semicircular HP bar, fix318 material: the straight
     * reference ribbon (image-3a855068.png) bent into a
     * semicircle as-is -- thick white border, near-black track,
     * pale ghost and flat vivid fill flush inside the border
     * (no dark inner margin), thin pale highlight line near the
     * outer edge, and the right half stepped thin. Fill is
     * anchored at the player's right tip and drains along the
     * arc from the left tip (fix310 direction).
     */
    private static void arcLayers(VertexConsumer consumer,
                                  Matrix4f matrix, Matrix3f normal,
                                  Vec3 center, double radiusX,
                                  double radiusY, double band,
                                  float frac, float ghostFrac,
                                  float alpha) {
        double thick = 0.045;
        double stepDrop = band * 0.55;
        // Thick white border, expanded on both edges.
        arcBand(consumer, matrix, normal,
                center.add(cameraForward.scale(0.014)),
                radiusX, radiusY, -0.030, band + 0.030, stepDrop,
                1.0F, 0xFFFFFF, alpha, thick, false);
        // Near-black empty track.
        arcBand(consumer, matrix, normal, center, radiusX, radiusY,
                0.0, band, stepDrop, 1.0F, 0x23272C,
                alpha * 0.97F, thick, false);
        if (ghostFrac > frac) {
            arcBand(consumer, matrix, normal,
                    center.add(cameraForward.scale(-0.007)),
                    radiusX, radiusY, 0.014, band - 0.014, stepDrop,
                    ghostFrac, 0xD7E3EA, alpha * 0.95F, thick,
                    false);
        }
        if (frac > 0.0F) {
            arcBand(consumer, matrix, normal,
                    center.add(cameraForward.scale(-0.014)),
                    radiusX, radiusY, 0.014, band - 0.014, stepDrop,
                    frac, hpColor(frac) & 0x00FFFFFF, alpha, thick,
                    true);
        }
    }

    /**
     * One semicircular arc band clipped to frac. Arc parameter
     * s runs 0 at the left tip, through the belly at the bottom,
     * to 1 at the right tip; the kept part is s >= 1 - frac, so
     * the fill stays anchored at the right tip. The band's inner
     * edge sits at {@code innerInset} on the thick left half and
     * steps up by {@code stepDrop} across s 0.52-0.58, leaving
     * the right half a thin band -- the straight reference's
     * cut-away lower right, wrapped onto the arc. Drawn as short
     * extruded trapezoid segments in the camera right/up plane.
     */
    private static void arcBand(VertexConsumer consumer,
                                Matrix4f matrix, Matrix3f normal,
                                Vec3 center, double radiusX,
                                double radiusY, double outerInset,
                                double innerInset, double stepDrop,
                                float frac, int rgb, float alpha,
                                double thick, boolean decorated) {
        if (frac <= 0.0F || alpha <= 0.01F) {
            return;
        }
        double start = 1.0 - Math.min(1.0F, frac);
        int segments = 64;
        for (int i = 0; i < segments; i++) {
            double s0 = Math.max(start, i / (double) segments);
            double s1 = (i + 1) / (double) segments;
            if (s1 <= start) {
                continue;
            }
            double[][] pts = {
                    arcPoint(s0, radiusX, radiusY, outerInset),
                    arcPoint(s1, radiusX, radiusY, outerInset),
                    arcPoint(s1, radiusX, radiusY,
                            innerAt(s1, innerInset, stepDrop)),
                    arcPoint(s0, radiusX, radiusY,
                            innerAt(s0, innerInset, stepDrop)) };
            polyPrism(consumer, matrix, normal, center, radiusX,
                    radiusY, pts, rgb, alpha, thick, 1.0, 1.0);
            if (decorated) {
                // Thin pale highlight line near the outer edge,
                // running the whole fill like the reference.
                double band = innerInset + 0.014;
                double[][] gloss = {
                        arcPoint(s0, radiusX, radiusY, band * 0.18),
                        arcPoint(s1, radiusX, radiusY, band * 0.18),
                        arcPoint(s1, radiusX, radiusY, band * 0.30),
                        arcPoint(s0, radiusX, radiusY, band * 0.30) };
                polyPrism(consumer, matrix, normal,
                        center.add(cameraForward.scale(-0.006)),
                        radiusX, radiusY, gloss, 0xFFFFFF,
                        alpha * 0.55F, thick * 0.5, 1.0, 1.0);
            }
        }
    }

    /** Inner-edge inset at arc position s (stepped right half). */
    private static double innerAt(double s, double innerInset,
                                  double stepDrop) {
        double t = clamp((s - 0.52) / 0.06, 0.0, 1.0);
        return innerInset - stepDrop * t;
    }

    /**
     * Point on the semicircle in normalized coords (x in
     * radiusX units, y in radiusY units) for polyPrism, inset
     * toward the arc center by {@code inset} blocks.
     */
    private static double[] arcPoint(double s, double radiusX,
                                     double radiusY, double inset) {
        double angle = Math.PI + s * Math.PI;
        double ix = Math.max(0.05, (radiusX - inset) / radiusX);
        double iy = Math.max(0.05, (radiusY - inset) / radiusY);
        return new double[] { Math.cos(angle) * ix,
                Math.sin(angle) * iy };
    }

    /** Extruded polygon prism in the camera right/up plane. */
    private static void polyPrism(VertexConsumer consumer,
                                  Matrix4f matrix, Matrix3f normal,
                                  Vec3 center, double halfW,
                                  double halfH, double[][] pts, int rgb,
                                  float alpha, double thick,
                                  double expandX, double expandY) {
        int a = (int) Math.round(255 * Math.min(1.0F, alpha));
        int r = (rgb >> 16) & 0xFF;
        int gr = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int n = pts.length;
        Vec3[] front = new Vec3[n];
        Vec3[] back = new Vec3[n];
        for (int i = 0; i < n; i++) {
            double x = pts[i][0] * expandX
                    + Math.signum(pts[i][0]) * (expandX - 1.0) * 0.4;
            double y = pts[i][1] * expandY;
            Vec3 base = center.add(cameraRight.scale(x * halfW))
                    .add(cameraUp.scale(y * halfH));
            front[i] = base.add(cameraForward.scale(-thick / 2.0));
            back[i] = base.add(cameraForward.scale(thick / 2.0));
        }
        for (int i = 1; i + 1 < n; i++) {
            tri(consumer, matrix, normal, front[0], front[i],
                    front[i + 1], r, gr, b, a, 1.0F);
            tri(consumer, matrix, normal, back[0], back[i + 1],
                    back[i], r, gr, b, a, 0.40F);
        }
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            quad(consumer, matrix, normal, front[i], front[j], back[j],
                    back[i], r, gr, b, a, 0.65F);
        }
    }

    /** One shaded triangle, both windings. */
    private static void tri(VertexConsumer consumer, Matrix4f matrix,
                            Matrix3f normal, Vec3 v0, Vec3 v1, Vec3 v2,
                            int r, int gr, int b, int alpha, float shade) {
        int sr = Math.min(255, (int) (r * shade));
        int sg = Math.min(255, (int) (gr * shade));
        int sb = Math.min(255, (int) (b * shade));
        Vec3[] tri = { v0, v1, v2 };
        for (int flip = 0; flip < 2; flip++) {
            for (int v = 0; v < 3; v++) {
                Vec3 c = tri[flip == 0 ? v : 2 - v];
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

    /** Red cursor diamonds over normal gauges + boss HUD. */
    private static void drawCursors(GuiGraphics g, float partialTick,
                                    int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (hidden(mc) || projection == null || modelView == null) {
            return;
        }
        boolean bossShown = false;
        for (Shown s : collectShown(mc)) {
            if (s.boss) {
                if (!bossShown) {
                    drawBossHud(g, mc, s, partialTick, screenWidth);
                    bossShown = true;
                }
                continue;
            }
            LivingEntity e = s.entity;
            float alpha = fade(s);
            if (alpha <= 0.02F) {
                continue;
            }
            Vec3 pos = e.getPosition(partialTick);
            double halfW = clamp(e.getBbWidth() * 0.85, 0.50, 1.05);
            Vec3 topWorld = pos.add(0, e.getBbHeight() + 0.52
                    + normalRadiusY(halfW), 0);
            double[] top = project(topWorld,
                    screenWidth, screenHeight);
            if (top == null || top[0] < -40 || top[0] > screenWidth + 40
                    || top[1] < -40 || top[1] > screenHeight + 40) {
                continue;
            }
            diamond(g, (int) Math.round(top[0]),
                    (int) Math.round(top[1]), 3, alpha);
        }
    }

    /**
     * fix311 boss name + cursor over the head (front reference
     * image-88747b70.png); the bars themselves are world ribbons
     * extending to the right (drawGauge3D).
     */
    private static void drawBossHud(GuiGraphics g, Minecraft mc,
                                    Shown s, float partialTick,
                                    int screenWidth) {
        LivingEntity e = s.entity;
        float alpha = fade(s);
        if (alpha <= 0.02F) {
            return;
        }
        Vec3 pos = e.getPosition(partialTick);
        float maxHp = Math.max(1.0F, e.getMaxHealth());
        Vec3 nameWorld = pos.add(0, e.getBbHeight()
                + bossBaseLift(maxHp, e) + 0.42, 0);
        double[] at = project(nameWorld, screenWidth,
                mc.getWindow().getGuiScaledHeight());
        if (at == null) {
            return;
        }
        String name = e.getDisplayName().getString();
        int nameW = mc.font.width(name);
        int nameX = (int) Math.round(at[0] - nameW / 2.0);
        int nameY = (int) Math.round(at[1]);
        diamond(g, (int) Math.round(at[0]), nameY - 14, 4, alpha);
        g.drawString(mc.font, name, nameX, nameY,
                withAlpha(0xFFFFFFFF, alpha), true);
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
            r = 0xF2;
            gr = (int) (0x2E + (0xC8 - 0x2E) * t);
        } else {
            float t = (f - 0.5F) / 0.5F;
            r = (int) (0xF6 + (0x2E - 0xF6) * t);
            gr = (int) (0xC8 + (0xE3 - 0xC8) * t);
        }
        if (f <= 0.2F) {
            float pulse = 0.8F + 0.2F * (float) Math.sin(
                    System.currentTimeMillis() / 200.0);
            r = (int) (r * pulse);
            gr = (int) (gr * pulse);
        }
        return 0xFF000000 | (r << 16) | (gr << 8) | 0x2A;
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
