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
 * fix259: SAO-style enemy HP gauge (user reference images
 * image-11eb0e42.png / image-e7183d55.png) instead of the vanilla
 * boss bar. Every hostile mob in view gets the red SAO cursor
 * (diamond) over its head, its name under the cursor, and a curved
 * arc gauge wrapping its right side -- green, turning yellow then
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

    @Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT,
            bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Overlay {
        private Overlay() {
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

        // --- arc gauge(s) wrapping the right side ---
        if (s.boss) {
            int bars = Math.max(1, (int) Math.ceil(maxHp / HP_PER_BAR));
            double radius = clamp(screenH * 0.46, 16.0, 110.0);
            double step = clamp(screenH * 0.66 / bars, 7.0, 26.0);
            int thick = (int) clamp(step * 0.55, 3.0, 8.0);
            double arcCx = cx + halfW + radius * 0.18;
            for (int i = 0; i < bars; i++) {
                float capacity = Math.min(HP_PER_BAR,
                        maxHp - i * HP_PER_BAR);
                float chunk = clampF((hp - i * HP_PER_BAR) / capacity);
                float chunkGhost = clampF(
                        (ghost - i * HP_PER_BAR) / capacity);
                double cy = midY + ((bars - 1) / 2.0 - i) * step;
                arc(g, arcCx, cy, radius, thick, 0.95, chunk, chunkGhost,
                        alpha, chunk >= 1.0F);
            }
        } else {
            double radius = clamp(screenH * 0.42, 13.0, 84.0);
            int thick = (int) clamp(radius * 0.17, 3.0, 9.0);
            arc(g, cx + halfW + radius * 0.18, midY, radius, thick, 1.25,
                    hp / maxHp, ghost / maxHp, alpha, false);
        }

        // --- red cursor diamond + name over the head ---
        double bob = Math.sin((mc.level.getGameTime() + partialTick)
                * 0.18 + e.getId()) * 1.6;
        int cursorY = (int) Math.round(top[1] - 16 + bob);
        int cursorSize = s.boss ? 7 : 5;
        diamond(g, (int) Math.round(cx), cursorY, cursorSize, alpha);
        String name = e.getDisplayName().getString();
        float nameScale = s.boss ? 1.25F : 1.0F;
        int nameW = mc.font.width(name);
        g.pose().pushPose();
        g.pose().translate(cx, cursorY + cursorSize + 3, 0);
        g.pose().scale(nameScale, nameScale, 1.0F);
        g.drawString(mc.font, name, -nameW / 2, 0,
                withAlpha(0xFFFFFFFF, alpha), true);
        g.pose().popPose();
    }

    /**
     * One curved gauge on the right side: dark track for the whole
     * arc, pale ghost for just-lost HP, coloured fill for what
     * remains. The fill is anchored at the bottom of the arc and
     * empties from the top, with a small red tip at the drain point.
     */
    private static void arc(GuiGraphics g, double cx, double cy,
                            double radius, int thick, double halfSpan,
                            float frac, float ghostFrac, float alpha,
                            boolean fullGreen) {
        int segments = 30;
        int track = withAlpha(0xFF101418, alpha * 0.72F);
        int ghostColor = withAlpha(0xFFE8E0D0, alpha * 0.85F);
        int fill = withAlpha(fullGreen ? 0xFF35D13B : hpColor(frac), alpha);
        int tip = withAlpha(0xFFFF3030, alpha);
        for (int i = 0; i <= segments; i++) {
            // t: 0 at the bottom of the arc, 1 at the top.
            double t = (double) i / segments;
            double angle = halfSpan - 2.0 * halfSpan * t;
            int x = (int) Math.round(cx + Math.cos(angle) * radius);
            int y = (int) Math.round(cy + Math.sin(angle) * radius);
            int color;
            if (t <= frac) {
                color = fill;
            } else if (t <= ghostFrac) {
                color = ghostColor;
            } else {
                color = track;
            }
            int size = thick + 1;
            g.fill(x - size / 2, y - size / 2,
                    x - size / 2 + size, y - size / 2 + size, color);
            // Red drain tip where the remaining HP ends.
            if (frac > 0.0F && frac < 1.0F
                    && Math.abs(t - frac) < 0.5 / segments) {
                g.fill(x - 1, y - thick / 2 - 1,
                        x + 2, y + thick / 2 + 2, tip);
            }
        }
    }

    /** SAO cursor: red diamond with a darker core, over the head. */
    private static void diamond(GuiGraphics g, int cx, int cy, int size,
                                float alpha) {
        int outer = withAlpha(0xFFE02020, alpha);
        int inner = withAlpha(0xFF8F0E0E, alpha);
        int shine = withAlpha(0xFFFF8A6A, alpha);
        for (int row = -size; row <= size; row++) {
            int half = size - Math.abs(row);
            int color = row < 0 ? shine : outer;
            g.fill(cx - half, cy + row, cx + half + 1, cy + row + 1, color);
        }
        int core = Math.max(1, size / 3);
        for (int row = -core; row <= core; row++) {
            int half = core - Math.abs(row);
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
