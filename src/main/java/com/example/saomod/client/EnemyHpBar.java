package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.BossEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * fix259/fix261: SAO-style enemy HP gauge (user reference images
 * image-11eb0e42.png / image-e7183d55.png) instead of the vanilla
 * boss bar. Every hostile mob in view gets the red SAO cursor
 * (tall diamond) over its head, its name under the cursor, and a
 * square-edged arc ribbon gauge on its right side (flat cut ends,
 * sharp corners, black outline -- not a round dotted arc), green,
 * turning yellow then
 * red as HP falls, with a pale trailing ghost where damage just
 * landed. Bosses stack many arc gauges (one per 100 max HP, so
 * 3-8 bars for the current 300-800 HP bosses): the lower bars stay
 * full green and only the top bar drains, then the next one, like
 * the multi-gauge boss HP in SAO. The vanilla ServerBossEvent bar
 * was removed from BossEntity. Pure client display: the matrices
 * are captured from the level render so the gauges track entities
 * through scope zoom / FOV changes; no packets, no protocol change.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class EnemyHpBar {

    /** Boss arc gauges: one stacked bar per this much max HP. */
    static final float HP_PER_BAR = 100.0F;
    private static final int MAX_SHOWN = 20;
    private static final double NORMAL_RANGE = 40.0;
    private static final double BOSS_RANGE = 80.0;

    private static Matrix4f projection;
    private static Matrix4f modelView;
    private static Vec3 cameraPos = Vec3.ZERO;
    /** Trailing ghost HP per entity id (damage just taken). */
    private static final Map<Integer, Float> GHOST = new HashMap<>();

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
                            screenHeight) -> draw(guiGraphics, partialTick,
                            screenWidth, screenHeight));
        }
    }

    private record Shown(LivingEntity entity, boolean boss, double dist) {
    }

    private static void draw(GuiGraphics g, float partialTick,
                             int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui
                || mc.screen != null || !mc.player.isAlive()
                || projection == null || modelView == null) {
            return;
        }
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
        // Draw far to near so nearer gauges sit on top.
        for (int i = shown.size() - 1; i >= 0; i--) {
            drawOne(g, mc, shown.get(i), partialTick,
                    screenWidth, screenHeight);
        }
        if (GHOST.size() > 128) {
            GHOST.keySet().removeIf(id -> mc.level.getEntity(id) == null);
        }
    }

    private static void drawOne(GuiGraphics g, Minecraft mc, Shown s,
                                float partialTick, int screenWidth,
                                int screenHeight) {
        LivingEntity e = s.entity;
        Vec3 pos = e.getPosition(partialTick);
        double height = e.getBbHeight();
        double[] feet = project(pos, screenWidth, screenHeight);
        double[] top = project(pos.add(0, height, 0),
                screenWidth, screenHeight);
        double[] side = project(pos.add(e.getBbWidth() / 2.0, height / 2.0, 0),
                screenWidth, screenHeight);
        if (feet == null || top == null) {
            return;
        }
        double cx = feet[0];
        if (cx < -80 || cx > screenWidth + 80
                || top[1] < -80 || feet[1] > screenHeight + 80) {
            return;
        }
        float alpha = fade(s);
        if (alpha <= 0.02F) {
            return;
        }
        double screenH = Math.max(18.0, Math.min(280.0, feet[1] - top[1]));
        double midY = (feet[1] + top[1]) / 2.0;
        double halfW = side == null ? screenH * 0.22
                : Math.max(6.0, Math.abs(side[0] - cx));

        float maxHp = Math.max(1.0F, e.getMaxHealth());
        float hp = Math.max(0.0F, Math.min(maxHp, e.getHealth()));
        float ghost = GHOST.getOrDefault(e.getId(), hp);
        ghost += (hp - ghost) * 0.06F;
        if (Math.abs(hp - ghost) < 0.05F || ghost < hp) {
            ghost = hp;
        }
        GHOST.put(e.getId(), ghost);

        // --- square arc ribbon gauge(s) on the right side ---
        if (s.boss) {
            int bars = Math.max(1, (int) Math.ceil(maxHp / HP_PER_BAR));
            double rx = clamp(screenH * 0.30, 20.0, 76.0);
            double step = clamp(screenH * 0.62 / bars, 10.0, 30.0);
            double ry = rx * 0.18;
            double thick = clamp(step * 0.30, 3.5, 10.0);
            double arcCx = cx + halfW + rx * 0.16;
            for (int i = 0; i < bars; i++) {
                float capacity = Math.min(HP_PER_BAR,
                        maxHp - i * HP_PER_BAR);
                float chunk = clampF((hp - i * HP_PER_BAR) / capacity);
                float chunkGhost = clampF(
                        (ghost - i * HP_PER_BAR) / capacity);
                double cy = midY + ((bars - 1) / 2.0 - i) * step;
                squareArc(g, arcCx, cy, rx, ry, thick, 1.2, chunk,
                        chunkGhost, alpha, chunk >= 1.0F);
            }
        } else {
            double rx = clamp(screenH * 0.34, 20.0, 84.0);
            double ry = rx * 0.26;
            double thick = clamp(screenH * 0.055, 4.0, 14.0);
            squareArc(g, cx + halfW + rx * 0.16, midY, rx, ry, thick,
                    1.2, hp / maxHp, ghost / maxHp, alpha, false);
        }

        // --- red cursor diamond + name over the head ---
        double bob = Math.sin((mc.level.getGameTime() + partialTick)
                * 0.18 + e.getId()) * 1.6;
        int cursorY = (int) Math.round(top[1] - 24 + bob);
        int cursorSize = s.boss ? 6 : 5;
        diamond(g, (int) Math.round(cx), cursorY, cursorSize, alpha);
        String name = e.getDisplayName().getString();
        float nameScale = s.boss ? 1.25F : 1.0F;
        int nameW = mc.font.width(name);
        g.pose().pushPose();
        g.pose().translate(cx, cursorY + cursorSize * 1.7 + 2, 0);
        g.pose().scale(nameScale, nameScale, 1.0F);
        g.drawString(mc.font, name, -nameW / 2, 0,
                withAlpha(0xFFFFFFFF, alpha), true);
        g.pose().popPose();
    }

    /**
     * One square-edged arc ribbon on the right side, after the
     * reference images: a flat band bent around the body with sharp
     * corners, straight radial cut ends and a black outline -- not
     * a round dotted arc. Dark track for the whole ribbon, pale
     * ghost for just-lost HP, coloured fill anchored at the bottom
     * end and emptying from the top, red tip at the drain point.
     */
    private static void squareArc(GuiGraphics g, double cx, double cy,
                                  double rx, double ry, double thick,
                                  double halfSpan, float frac,
                                  float ghostFrac, float alpha,
                                  boolean fullGreen) {
        // Black outline: same ribbon slightly fatter all round.
        ribbon(g, cx, cy - 1.6, rx + 1.6, ry + 1.6, thick + 3.2,
                halfSpan + 0.05, 1.0F, withAlpha(0xFF0A0A0A, alpha));
        ribbon(g, cx, cy, rx, ry, thick, halfSpan, 1.0F,
                withAlpha(0xFF20262B, alpha * 0.92F));
        if (ghostFrac > frac) {
            ribbon(g, cx, cy, rx, ry, thick, halfSpan, ghostFrac,
                    withAlpha(0xFFD8E8EC, alpha * 0.95F));
        }
        if (frac > 0.0F) {
            int fill = withAlpha(
                    fullGreen ? 0xFF1FA83C : hpColor(frac), alpha);
            ribbon(g, cx, cy, rx, ry, thick, halfSpan, frac, fill);
            // Flat lighter top edge on the fill, like the reference.
            ribbon(g, cx, cy, rx, ry, thick * 0.34,
                    halfSpan, frac, withAlpha(0xFFFFFFFF, alpha * 0.22F));
        }
        // Square red drain tip where the remaining HP ends.
        if (frac > 0.0F && frac < 1.0F) {
            double a = halfSpan - 2.0 * halfSpan * frac;
            double[] t0 = point(cx, cy, rx, ry, a - 0.035);
            double[] t1 = point(cx, cy, rx, ry, a + 0.035);
            double[][] tip = { t0, t1,
                    { t1[0], t1[1] + thick }, { t0[0], t0[1] + thick } };
            polygon(g, tip, withAlpha(0xFFFF2020, alpha));
        }
    }

    /**
     * Arc strip as one polygon, like the reference band: the top
     * edge follows a shallow elliptical arc bulging right, the
     * bottom edge is the same arc shifted straight down by the band
     * thickness, and both ends are straight vertical cuts (square
     * corners). {@code frac} 1 = whole ribbon; the fill is anchored
     * at the bottom end.
     */
    private static void ribbon(GuiGraphics g, double cx, double cy,
                               double rx, double ry, double thick,
                               double halfSpan, float frac, int color) {
        if (frac <= 0.0F) {
            return;
        }
        double aBottom = halfSpan;
        double aTop = halfSpan - 2.0 * halfSpan * Math.min(1.0F, frac);
        int segments = Math.max(4, (int) Math.round(28 * frac));
        double[][] pts = new double[(segments + 1) * 2][];
        for (int i = 0; i <= segments; i++) {
            double a = aTop + (aBottom - aTop) * i / segments;
            double[] top = point(cx, cy, rx, ry, a);
            pts[i] = top;
            pts[pts.length - 1 - i] = new double[] { top[0],
                    top[1] + thick };
        }
        polygon(g, pts, color);
    }

    private static double[] point(double cx, double cy, double rx,
                                  double ry, double angle) {
        return new double[] { cx + Math.cos(angle) * rx,
                cy + Math.sin(angle) * ry };
    }

    /** Scanline polygon fill with axis-aligned rects (sharp edges). */
    private static void polygon(GuiGraphics g, double[][] pts, int color) {
        double minY = Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (double[] p : pts) {
            minY = Math.min(minY, p[1]);
            maxY = Math.max(maxY, p[1]);
        }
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
                int x0 = (int) Math.round(xs[i]);
                int x1 = (int) Math.round(xs[i + 1]);
                if (x1 > x0) {
                    g.fill(x0, y, x1, y + 1, color);
                }
            }
        }
    }

    /**
     * SAO cursor over the head, after the reference: a tall red
     * diamond (taller than wide) with a faceted top and dark core.
     */
    private static void diamond(GuiGraphics g, int cx, int cy, int size,
                                float alpha) {
        int halfW = size;
        int halfH = (int) Math.round(size * 1.7);
        int outer = withAlpha(0xFFE02020, alpha);
        int inner = withAlpha(0xFF8F0E0E, alpha);
        int shine = withAlpha(0xFFFF7A4A, alpha);
        int edge = withAlpha(0xFF5A0808, alpha);
        for (int row = -halfH; row <= halfH; row++) {
            int half = (int) Math.round(
                    halfW * (1.0 - Math.abs(row) / (double) halfH));
            int color = row < -halfH / 3 ? shine : outer;
            g.fill(cx - half, cy + row, cx + half + 1, cy + row + 1, color);
            g.fill(cx - half, cy + row, cx - half + 1, cy + row + 1, edge);
            g.fill(cx + half, cy + row, cx + half + 1, cy + row + 1, edge);
        }
        int coreW = Math.max(1, size / 3);
        int coreH = Math.max(2, halfH / 3);
        for (int row = -coreH; row <= coreH; row++) {
            int half = (int) Math.round(
                    coreW * (1.0 - Math.abs(row) / (double) coreH));
            g.fill(cx - half, cy + row, cx + half + 1, cy + row + 1, inner);
        }
    }

    private static int hpColor(float frac) {
        if (frac > 0.5F) {
            return 0xFF35D13B;
        }
        if (frac > 0.25F) {
            return 0xFFF5C518;
        }
        float pulse = 0.75F + 0.25F * (float) Math.sin(
                System.currentTimeMillis() / 160.0);
        int r = (int) (255 * pulse);
        return 0xFF000000 | (r << 16) | (0x30 << 8) | 0x30;
    }

    private static float fade(Shown s) {
        double full = s.boss ? 48.0 : 20.0;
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
