package com.example.saomod.client;

import com.example.saomod.ModItems;
import com.example.saomod.ModSaopItems;
import com.example.saomod.SaoMod;
import com.example.saomod.WeaponCategories;
import com.example.saomod.item.SilvaryEternityItem;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;

/**
 * fix248: inventory item animation, option D (pulsing glow),
 * 神器シリーズ + ユニークアイテム only. The icon itself stays
 * fixed; a soft halo in the weapon's own colour (same colour
 * picking as the sword-skill blade glow, {@link SwordGlowRenderer})
 * breathes behind/around it in container screens (inventory,
 * creative, chests, ステイシアの窓, ...) and on the hotbar.
 * Client only, no protocol change, no new mixin.
 *
 * fix363: the four material ingots （ギガスシダー / 大鏡 / 黒鉄 /
 * クリスタライト) glow the same way in their own colour.
 * fix364: ギガスシダーの原木 too, in glowing-sap teal green.
 * fix367: 転移／回復／解毒結晶 too, in blue / pink / green.
 * fix371: SAコア too, in core cyan.
 * fix375: SAコアは暴走チートコード風。アイコン自体がアニメー
 * ションテクスチャ（浮遊・脈動・グリッチ）で動き、スロットに
 * RGB分離ゴーストと走査線、コンテナ画面の左上にシステム
 * エラーウィンドウ（CHEAT CODE / LIMITER FAIL / RUNAWAY RISK）、
 * ホットバー所持時は上部に小さいエラータグが出る。
 * fix497: 夜空の剣だけ専用演出「星屑の夜空」（月なし）。
 * スロット内が深い紺〜青紫の夜空になり、星雲が漂い、星が
 * 瞬き、約6.4秒に1回流れ星が横切る。アイコン自体は不変で
 * 背景の上に描き直す。ユニークには専用演出を付けない。
 * fix498: 青薔薇の剣は背景透過のまま右下だけ氷結反応。
 * 角から霜と氷結晶が育ち、凍った所だけきらきら光る。
 * fix499: 熾焔弓はC案「火の粉だけ」。背景透過のまま
 * 弓身に小さい炎と舞い上がる火の粉、弦は燃やさない。
 * fix500: 赤薔薇の剣は青薔薇の氷結反応を赤くした版。
 * 配置・周期・結晶は青と完全同一で、色だけ赤。
 * fix501: シルヴァリー・エタニティは白いシステムウィンドウ
 * （A案）。スロット内完結、形態バー実データ連動、
 * 杖形態も赤くせず白・銀・灰だけ、白グリッチ時々。
 * fix502: 背景透過に変更（白パネル塗り廃止、白線＋
 * 細い灰影だけ）。形態バー・グリッチはfix501と同じ。
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class InventoryGlow {

    private InventoryGlow() {
    }

    private static boolean glows(ItemStack stack) {
        return WeaponCategories.isShinki(stack)
                || WeaponCategories.isUniqueItem(stack)
                || materialColor(stack) != 0;
    }

    /** fix363/364: halo colour for the material ingots and the
     *  ギガスシダーの原木, 0 = none of those. Matches each
     *  texture's mid tone, boosted. */
    private static int materialColor(ItemStack stack) {
        if (stack.is(ModItems.GIGAS_CEDAR_LOG.get())) {
            return 0x54E8A8;
        }
        if (stack.is(ModItems.GIGAS_CEDAR_INGOT.get())) {
            // fix368: pitch-black ingot, charcoal halo so the
            // black silhouette still reads in the slot.
            return 0x4A4A55;
        }
        if (stack.is(ModItems.LARGE_MIRROR_INGOT.get())) {
            return 0xBFE8F5;
        }
        if (stack.is(ModItems.BLACK_IRON_INGOT.get())) {
            return 0x8E6AD8;
        }
        if (stack.is(ModItems.CRYSTALLITE_INGOT.get())) {
            return 0x3ED2F5;
        }
        // fix367: 結晶3種も色違いで光る.
        if (stack.is(ModItems.TRANSFER_CRYSTAL.get())) {
            return 0x3E9BF5;
        }
        if (stack.is(ModItems.HEALING_CRYSTAL.get())) {
            return 0xF56AA0;
        }
        if (stack.is(ModItems.ANTIDOTE_CRYSTAL.get())) {
            return 0x3EE08A;
        }
        // fix371: SAコアも核のシアンで光る.
        if (stack.is(ModItems.SA_CORE.get())) {
            return 0x35C8FF;
        }
        // fix373: 雷槌ミョルニルも金の雷色で光る.
        if (stack.is(ModSaopItems.MJOLNIR.get())) {
            return 0xFFC93E;
        }
        return 0;
    }

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        if (!(event.getScreen()
                instanceof AbstractContainerScreen<?> screen)) {
            return;
        }
        GuiGraphics g = event.getGuiGraphics();
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        boolean saCore = false;
        boolean tooltipOpen = screen.getMenu().getCarried().isEmpty()
                && screen.getMenu().slots.stream().anyMatch(slot ->
                        slot.isActive() && !slot.getItem().isEmpty()
                                && event.getMouseX() >= left + slot.x
                                && event.getMouseX() < left + slot.x + 16
                                && event.getMouseY() >= top + slot.y
                                && event.getMouseY() < top + slot.y + 16);
        for (Slot slot : screen.getMenu().slots) {
            if (!slot.isActive()) {
                continue;
            }
            ItemStack stack = slot.getItem();
            if (glows(stack)) {
                int sx = left + slot.x;
                int sy = top + slot.y;
                // While carrying anything (incl. drag-split
                // previews) or hovering, the night-sky backdrop
                // must not cover tooltips / vanilla previews.
                boolean hovered = !screen.getMenu().getCarried()
                        .isEmpty()
                        || (event.getMouseX() >= sx
                        && event.getMouseX() < sx + 16
                        && event.getMouseY() >= sy
                        && event.getMouseY() < sy + 16)
                        // fix501: a tooltip extends over
                        // neighbouring slots, so dim every slot
                        // while any item tooltip is open or the
                        // white lines would cover it.
                        || tooltipOpen;
                drawGlow(g, stack, sx, sy, hovered);
            }
            if (isSaCore(stack)) {
                saCore = true;
                drawSaCoreSlotGlitch(g, stack,
                        left + slot.x, top + slot.y);
            }
        }
        // Item carried on the cursor glows too.
        ItemStack carried = screen.getMenu().getCarried();
        if (glows(carried)) {
            drawGlow(g, carried, event.getMouseX() - 8,
                    event.getMouseY() - 8, false);
        }
        if (isSaCore(carried)) {
            saCore = true;
            drawSaCoreSlotGlitch(g, carried, event.getMouseX() - 8,
                    event.getMouseY() - 8);
        }
        // fix375: SAコアがあると左上にエラーウィンドウが暴走する.
        if (saCore) {
            drawSaCoreErrorWindows(g);
        }
    }

    @SubscribeEvent
    public static void onHotbarRender(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        GuiGraphics g = event.getGuiGraphics();
        boolean saCore = false;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (glows(stack)) {
                drawGlow(g, stack, width / 2 - 90 + i * 20 + 2,
                        height - 19, false);
            }
            if (isSaCore(stack)) {
                saCore = true;
                drawSaCoreSlotGlitch(g, stack,
                        width / 2 - 90 + i * 20 + 2, height - 19);
            }
        }
        // fix375: ホットバーにSAコアがある間、上部にエラータグ.
        if (saCore && mc.screen == null) {
            drawSaCoreHudTag(g, width);
        }
    }

    // ---- fix375: SAコア暴走演出 ----

    private static boolean isSaCore(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ModItems.SA_CORE.get());
    }

    /** Deterministic pseudo-random 0..999 per time bucket. */
    private static int rand(long bucket, int salt) {
        long v = bucket * 6364136223846793005L + salt * 1442695040888963407L;
        v ^= v >>> 33;
        v *= 0xff51afd7ed558ccdL;
        v ^= v >>> 33;
        return (int) Math.floorMod(v, 1000L);
    }

    /** RGB-split ghost icon, jitter corner brackets and a scan
     *  slice over one 16x16 SAコア slot at (x, y). */
    private static void drawSaCoreSlotGlitch(GuiGraphics g,
                                             ItemStack stack,
                                             int x, int y) {
        long now = System.currentTimeMillis();
        long bucket = now / 90L;
        // Occasional RGB-split ghost copies of the icon itself.
        if (bucket % 7L == 0L) {
            int dx = rand(bucket, x) % 3 - 1;
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1.0F, 0.25F, 0.35F, 0.45F);
            g.renderItem(stack, x + 1 + dx, y);
            RenderSystem.setShaderColor(0.3F, 0.9F, 1.0F, 0.45F);
            g.renderItem(stack, x - 1 - dx, y);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        // Jittering corner brackets, cyan one side, red the other.
        int jx = rand(bucket, x + y) % 3 - 1;
        int jy = rand(bucket, x - y) % 3 - 1;
        int cyan = 0xE035C8FF;
        int red = 0xE0FF3355;
        int x0 = x - 2 + jx;
        int y0 = y - 2 + jy;
        int x1 = x + 18 + jx;
        int y1 = y + 18 + jy;
        g.fill(x0, y0, x0 + 5, y0 + 1, cyan);
        g.fill(x0, y0, x0 + 1, y0 + 5, cyan);
        g.fill(x1 - 5, y1 - 1, x1, y1, red);
        g.fill(x1 - 1, y1 - 5, x1, y1, red);
        g.fill(x1 - 5, y0, x1, y0 + 1, red);
        g.fill(x0, y1 - 1, x0 + 5, y1, cyan);
        // Scan slice sweeping down the slot.
        int scanY = y + (int) ((now / 45L + x) % 18L) - 1;
        g.fill(x - 1, scanY, x + 17, scanY + 1, 0x6635C8FF);
        // Random glitch bar.
        if (bucket % 5L == 0L) {
            int gy = y + rand(bucket, 7) % 16;
            g.fill(x - 2, gy, x + 18, gy + 1,
                    rand(bucket, 8) % 2 == 0 ? 0xAAFF3355 : 0xAA35C8FF);
        }
    }

    private static void panel(GuiGraphics g, int x, int y,
                              int w, int h, int border) {
        g.fill(x, y, x + w, y + h, 0xD00A1420);
        g.fill(x, y, x + w, y + 1, border);
        g.fill(x, y + h - 1, x + w, y + h, border);
        g.fill(x, y, x + 1, y + h, border);
        g.fill(x + w - 1, y, x + w, y + h, border);
        // Corner ticks.
        g.fill(x, y, x + 6, y + 2, border);
        g.fill(x + w - 6, y + h - 2, x + w, y + h, border);
    }

    /** Stacked system-error windows at the screen's top-left,
     *  shown while a container screen contains an SAコア. */
    private static void drawSaCoreErrorWindows(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        long now = System.currentTimeMillis();
        long bucket = now / 90L;
        boolean blink = (now / 300L) % 2L == 0L;
        int jx = bucket % 13L == 0L ? rand(bucket, 1) % 3 - 1 : 0;
        int jy = bucket % 13L == 0L ? rand(bucket, 2) % 3 - 1 : 0;
        int w = Math.min(168, sw - 12);
        int x = 6 + jx;
        int y = 6 + jy;
        int h = 78;
        panel(g, x, y, w, h, blink ? 0xFFFF3355 : 0xFF35C8FF);
        // Header bar.
        g.fill(x + 1, y + 1, x + w - 1, y + 13,
                blink ? 0xE05A0E22 : 0xE00E2A3A);
        g.drawString(mc.font, "! SYSTEM ERROR", x + 5, y + 3,
                blink ? 0xFFFF5577 : 0xFF9BE8FF, false);
        String code = String.format("0x%04X",
                rand(now / 700L, 3) * 65 % 0x10000);
        g.drawString(mc.font, code,
                x + w - 5 - mc.font.width(code), y + 3,
                0xFF7FB8CC, false);
        // Scrolling cheat-code lines.
        String[] lines = {
                "SA_CORE // OVERRIDE",
                "CHEAT CODE: ACTIVE",
                "LIMITER ....... FAIL",
                "CODE INJECTION OK",
                "SAFETY LOCK: OFF",
                "OUTPUT x999.9",
        };
        int off = (int) ((now / 700L) % lines.length);
        for (int i = 0; i < 3; i++) {
            String s = lines[(off + i) % lines.length];
            int col = i == 0 ? 0xFFE8FBFF
                    : (i == 1 ? 0xFF9BE8FF : 0xFF5F96AC);
            // Occasional character corruption.
            if (bucket % 11L == 0L && i == 1) {
                s = s.replace('E', '#').replace('A', '@');
            }
            g.drawString(mc.font, "> " + s, x + 5, y + 17 + i * 10,
                    col, false);
        }
        int risk = 940 + rand(now / 400L, 4) % 59;
        String riskS = "RUNAWAY RISK " + (risk / 10) + "."
                + (risk % 10) + "%";
        g.drawString(mc.font, riskS, x + 5, y + 48,
                blink ? 0xFFFF5577 : 0xFFFFC94D, false);
        // Glitching progress bar.
        int bx = x + 5;
        int bw = w - 10;
        g.fill(bx, y + 60, bx + bw, y + 67, 0xFF12222E);
        int fill = bw * risk / 1000;
        for (int sx = 0; sx < fill; sx += 6) {
            int segW = Math.min(4, fill - sx);
            int col = (sx / 6 + bucket) % 9L == 0L
                    ? 0xFF35C8FF : 0xFFFF3355;
            g.fill(bx + sx, y + 61, bx + sx + segW, y + 66, col);
        }
        // Second, smaller warning window that pops in and out.
        if ((now / 1200L) % 3L != 2L && sh > y + h + 52) {
            int wx = x + 16 + (bucket % 17L == 0L
                    ? rand(bucket, 5) % 3 - 1 : 0);
            int wy = y + h + 6;
            int ww = Math.min(140, sw - wx - 6);
            panel(g, wx, wy, ww, 42, 0xFFFFC94D);
            g.drawString(mc.font, "! WARNING", wx + 5, wy + 4,
                    0xFFFFC94D, false);
            g.drawString(mc.font, "CORE UNSTABLE", wx + 5, wy + 16,
                    0xFFE8FBFF, false);
            g.drawString(mc.font, "DO NOT REMOVE", wx + 5, wy + 27,
                    0xFF9BE8FF, false);
        }
    }

    /** Compact error tag at the top while an SAコア sits in the
     *  hotbar (right of the HP bar, so nothing overlaps). */
    private static void drawSaCoreHudTag(GuiGraphics g, int sw) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        boolean blink = (now / 300L) % 2L == 0L;
        int w = 132;
        int x = sw > 330 ? 180 : 6;
        int y = sw > 330 ? 6 : 8 + HpHud.height();
        if (x + w > sw - 4) {
            x = Math.max(4, sw - w - 4);
        }
        panel(g, x, y, w, 24, blink ? 0xFFFF3355 : 0xFF35C8FF);
        g.drawString(mc.font, "! SA_CORE ERROR", x + 5, y + 3,
                blink ? 0xFFFF5577 : 0xFF9BE8FF, false);
        String s = String.format("CHEAT 0x%04X RUNAWAY",
                rand(now / 700L, 6) * 65 % 0x10000);
        g.drawString(mc.font, s, x + 5, y + 13, 0xFF7FB8CC, false);
    }

    /** Pulsing additive halo centred on a 16x16 slot icon at
     *  (x, y). Radius and alpha breathe on a ~1.8s cycle, with a
     *  small per-slot phase offset so a row of 神器 does not pulse
     *  in perfect lockstep. */
    private static void drawGlow(GuiGraphics g, ItemStack stack,
                                 int x, int y, boolean hovered) {
        // fix497: 夜空の剣は共通ハローではなく専用の夜空.
        if (!stack.isEmpty()
                && stack.is(ModItems.NIGHT_SKY_SWORD.get())) {
            drawNightSky(g, stack, x, y, hovered);
            return;
        }
        // fix498: 青薔薇の剣は右下だけ氷結反応（背景透過）.
        if (!stack.isEmpty()
                && stack.is(ModItems.BLUE_ROSE_SWORD.get())) {
            drawRoseFreeze(g, stack, x, y, hovered, false);
            return;
        }
        // fix500: 赤薔薇の剣は同じ氷結反応を赤く（背景透過）.
        if (!stack.isEmpty()
                && stack.is(ModItems.RED_ROSE_SWORD.get())) {
            drawRoseFreeze(g, stack, x, y, hovered, true);
            return;
        }
        // fix499: 熾焔弓は火の粉メイン（C案、背景透過）.
        if (!stack.isEmpty()
                && stack.is(ModItems.SCORCHING_FLAME_BOW.get())) {
            drawScorchingFlameBow(g, stack, x, y, hovered);
            return;
        }
        // fix502: シルヴァリーは透過・白いシステムウィンドウ.
        if (!stack.isEmpty()
                && stack.is(ModItems.SILVARY_ETERNITY.get())) {
            drawSilvary(g, stack, x, y, hovered);
            return;
        }
        int rgb = materialColor(stack);
        if (rgb == 0) {
            rgb = SwordGlowRenderer.colorFor(stack);
        }
        if (rgb == 0) {
            // エリュシデータ glows black in-world (fix140); an
            // additive black halo would be invisible, so use the
            // deep violet of its fringe instead.
            rgb = 0x6A3DF0;
        }
        double phase = (System.currentTimeMillis() % 1800L) / 1800.0
                * Math.PI * 2.0 + (x * 31 + y * 17) % 628 / 100.0;
        double pulse = 0.5 + 0.5 * Math.sin(phase);
        double radius = 11.0 + 3.0 * pulse;
        int maxAlpha = (int) (70 + 80 * pulse);
        int cx = x + 8;
        int cy = y + 8;
        int r = (int) Math.ceil(radius);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        for (int dy = -r; dy <= r; dy++) {
            double dyN = dy / radius;
            if (dyN * dyN >= 1.0) {
                continue;
            }
            int half = (int) Math.floor(
                    radius * Math.sqrt(1.0 - dyN * dyN));
            // Alpha falls off toward the rim; draw the row in
            // three bands so the centre is brighter than the edge.
            for (int band = 0; band < 3; band++) {
                double inner = half * band / 3.0;
                double outer = half * (band + 1) / 3.0;
                double dist = Math.sqrt(
                        Math.pow((inner + outer) / 2.0 / radius, 2)
                                + dyN * dyN);
                double fall = Math.max(0.0, 1.0 - dist);
                int alpha = (int) (maxAlpha * fall * fall);
                if (alpha <= 0) {
                    continue;
                }
                int color = (alpha << 24) | rgb;
                int x0 = cx - (int) Math.ceil(outer);
                int x1 = cx - (int) Math.floor(inner);
                int x2 = cx + (int) Math.floor(inner);
                int x3 = cx + (int) Math.ceil(outer);
                if (x1 > x0) {
                    g.fill(x0, cy + dy, x1, cy + dy + 1, color);
                }
                if (x3 > x2) {
                    g.fill(x2, cy + dy, x3, cy + dy + 1, color);
                }
            }
        }
        RenderSystem.defaultBlendFunc();
    }

    // ---- fix497: 夜空の剣「星屑の夜空」（月なし） ----

    /** Fixed star positions inside the 16x16 slot (x, y pairs),
     *  composed so the diagonal blade stays readable. */
    private static final int[] NIGHT_STARS = {
            1, 2, 4, 0, 7, 3, 10, 1, 13, 2, 15, 5,
            2, 6, 5, 8, 0, 10, 3, 12, 6, 14, 9, 11,
            12, 8, 14, 13, 11, 15, 7, 6, 15, 0, 0, 14,
            8, 15, 13, 5, 5, 4, 10, 13,
    };

    private static int lerpColor(int a, int b, double t) {
        int r = (int) (((a >> 16) & 0xFF)
                + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int gr = (int) (((a >> 8) & 0xFF)
                + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) ((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (gr << 8) | bl;
    }

    /** Soft additive nebula blob, clipped to the slot panel. */
    private static void nebula(GuiGraphics g, int x, int y,
                               double cx, double cy,
                               double rx, double ry,
                               int rgb, int maxAlpha) {
        for (int dy = -(int) ry; dy <= (int) ry; dy++) {
            double ny = dy / ry;
            if (ny * ny >= 1.0) {
                continue;
            }
            double half = rx * Math.sqrt(1.0 - ny * ny);
            int py = y + (int) Math.round(cy) + dy;
            if (py < y - 1 || py > y + 16) {
                continue;
            }
            int x0 = Math.max(x - 1,
                    x + (int) Math.round(cx - half));
            int x1 = Math.min(x + 17,
                    x + (int) Math.round(cx + half));
            if (x1 <= x0) {
                continue;
            }
            int alpha = (int) (maxAlpha * (1.0 - ny * ny));
            if (alpha > 0) {
                g.fill(x0, py, x1, py + 1, (alpha << 24) | rgb);
            }
        }
    }

    /** Night-sky backdrop for one 夜空の剣 slot at (x, y):
     *  deep navy-to-violet gradient, drifting nebulae, twinkling
     *  stars and a shooting star about every 6.4s. No moon.
     *  The icon is redrawn unchanged on top, with its count /
     *  durability decorations. While hovered the backdrop is
     *  dimmed so the tooltip drawn under this overlay stays
     *  readable. */
    private static void drawNightSky(GuiGraphics g, ItemStack stack,
                                     int x, int y, boolean hovered) {
        long now = System.currentTimeMillis();
        double t = now / 1000.0;
        RenderSystem.enableBlend();
        if (hovered) {
            RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            nebula(g, x, y, 8.0, 8.0, 7.0, 5.0, 0x4A3FA8, 26);
            for (int i = 0; i < NIGHT_STARS.length / 2; i++) {
                double tw = 0.5 + 0.5 * Math.sin(
                        t * (Math.PI * 2.0 / 3.2) + i * 1.71);
                int alpha = (int) (50 + 90 * tw);
                g.fill(x + NIGHT_STARS[i * 2],
                        y + NIGHT_STARS[i * 2 + 1],
                        x + NIGHT_STARS[i * 2] + 1,
                        y + NIGHT_STARS[i * 2 + 1] + 1,
                        (alpha << 24) | 0xBFE0FF);
            }
            RenderSystem.defaultBlendFunc();
            return;
        }
        int panelAlpha = 244;
        // Faint violet bleed 1px past the slot, no more.
        g.fill(x - 2, y - 2, x + 18, y + 18,
                (30 << 24) | 0x4A2E8A);
        // Gradient panel covering the slot interior.
        for (int row = 0; row < 18; row++) {
            int rgb = lerpColor(0x0B1238, 0x200E42, row / 17.0);
            g.fill(x - 1, y - 1 + row, x + 17, y + row,
                    (panelAlpha << 24) | rgb);
        }
        // Drifting nebulae (additive, subtle).
        RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        int nebAlpha = 42;
        nebula(g, x, y, 4.5 + Math.sin(t * 0.35) * 1.2,
                4.5 + Math.cos(t * 0.27) * 0.8, 6.5, 3.5,
                0x6A3DF0, nebAlpha);
        nebula(g, x, y, 11.5 + Math.cos(t * 0.30) * 1.1,
                11.0 + Math.sin(t * 0.24) * 0.8, 6.0, 3.2,
                0x1E7FA8, nebAlpha * 3 / 4);
        nebula(g, x, y, 11.0 + Math.sin(t * 0.22 + 2.0),
                2.5, 4.5, 2.4, 0x8A2E7A, nebAlpha / 2);
        // Twinkling stars, each on its own ~3.2s cycle.
        for (int i = 0; i < NIGHT_STARS.length / 2; i++) {
            int sx = x + NIGHT_STARS[i * 2];
            int sy = y + NIGHT_STARS[i * 2 + 1];
            double tw = 0.5 + 0.5 * Math.sin(
                    t * (Math.PI * 2.0 / 3.2) + i * 1.71);
            int alpha = (int) (110 + 130 * tw);
            int rgb = i % 5 == 3 ? 0xFFE9B8
                    : (i % 3 == 1 ? 0xBFE0FF : 0xFFFFFF);
            g.fill(sx, sy, sx + 1, sy + 1, (alpha << 24) | rgb);
            // Brightest stars get a small cross sparkle.
            if (i % 6 == 0 && tw > 0.82) {
                int arm = (int) (150 * (tw - 0.82) / 0.18);
                int col = (arm << 24) | rgb;
                g.fill(sx - 1, sy, sx, sy + 1, col);
                g.fill(sx + 1, sy, sx + 2, sy + 1, col);
                g.fill(sx, sy - 1, sx + 1, sy, col);
                g.fill(sx, sy + 1, sx + 1, sy + 2, col);
            }
        }
        // Shooting star: 0.45s streak once per 6.4s cycle,
        // phase-offset per slot so a row never fires together.
        long cycle = Math.floorMod(now + (x * 977L + y * 613L),
                6400L);
        if (cycle < 450L) {
            double p = cycle / 450.0;
            double hx = 2.0 + p * 11.0;
            double hy = 2.5 + p * 5.0;
            for (int seg = 0; seg < 6; seg++) {
                int px = x + (int) Math.round(hx - seg * 0.9);
                int py = y + (int) Math.round(hy - seg * 0.42);
                int alpha = (int) (230 * (1.0 - seg / 6.0)
                        * Math.sin(Math.PI * Math.min(1.0, p * 1.15)));
                if (alpha > 0 && px >= x && px < x + 16
                        && py >= y && py < y + 16) {
                    g.fill(px, py, px + 1, py + 1,
                            (alpha << 24) | 0xEAF4FF);
                }
            }
        }
        RenderSystem.defaultBlendFunc();
        // Indigo frame with brighter corners.
        int frame = (190 << 24) | 0x4A3FA8;
        g.fill(x - 1, y - 1, x + 17, y, frame);
        g.fill(x - 1, y + 16, x + 17, y + 17, frame);
        g.fill(x - 1, y - 1, x, y + 17, frame);
        g.fill(x + 16, y - 1, x + 17, y + 17, frame);
        // Icon itself unchanged, on top of the night sky.
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        g.renderItem(stack, x, y);
        g.renderItemDecorations(Minecraft.getInstance().font,
                stack, x, y);
    }

    // ---- fix498/fix500: 青薔薇／赤薔薇「右下だけ氷結反応」 ----

    /** Frost cells inside the 16x16 slot (x, y pairs), rooted
     *  at the bottom-right corner: a diagonal main dendrite plus
     *  branches up the right edge and along the bottom edge.
     *  The rest of the slot stays transparent. */
    private static final int[] FROST_CELLS = {
            15, 15, 14, 15, 15, 14, 14, 14, 13, 15, 15, 13, 14, 13, 13, 14, 13, 13, 12, 12, 11, 11, 10, 10, 14, 12, 12, 14, 13, 11, 14, 10, 11, 13, 10, 14, 12, 10, 10, 12, 15, 12, 15, 11, 15, 10, 15, 9, 15, 8, 14, 11, 14, 9, 12, 15, 11, 15, 10, 15, 9, 15, 8, 15, 11, 14, 9, 14,
    };

    /** Sparkle points, all inside the frozen corner. A point
     *  only glitters once the frost has grown out to it. */
    private static final int[] FROST_SPARKLES = {
            14, 10, 11, 13, 13, 14, 10, 11, 15, 12, 12, 15,
    };

    /** Growth threshold of a frost cell: cells near the corner
     *  freeze first, branch tips last. */
    private static double frostThreshold(int cx, int cy) {
        return ((15 - cx) + (15 - cy)) / 16.0 * 0.85;
    }

    /** Bottom-right freeze for one 青薔薇の剣 / 赤薔薇の剣 slot
     *  at (x, y). No backdrop panel: the slot background stays
     *  transparent and only the corner frosts over. ~4s cycle:
     *  frost grows from the corner, holds while the frozen part
     *  sparkles, then melts back a little (the corner itself
     *  never fully thaws). The icon is untouched; frost lies
     *  over its bottom-right edge like ice creeping across it.
     *  fix500: red=true is the 赤薔薇の剣 -- identical cells,
     *  timing and sparkles, only the palette turns red (frost
     *  white to pale pink, bleed red), so transforming from
     *  青薔薇 changes the colour in place and nothing else. */
    private static void drawRoseFreeze(GuiGraphics g,
                                       ItemStack stack,
                                       int x, int y,
                                       boolean hovered,
                                       boolean red) {
        long now = System.currentTimeMillis();
        double t = now / 1000.0;
        double dim = hovered ? 0.45 : 1.0;
        int sheen = red ? 0xFF485C : 0x9FD8F5;
        int frostMid = red ? 0xFFE4E8 : 0xDFF4FF;
        int frostTip = red ? 0xFFB0BC : 0xA8DCF8;
        int sparkAlt = red ? 0xFFD2DA : 0xC8EEFF;
        // Red bleed needs more alpha than the pale blue to read
        // as red on the grey slot (approved preview strength).
        double sheenK = red ? 1.9 : 1.0;
        // Phase-offset per slot so a row never freezes together.
        double p = Math.floorMod(now + (x * 977L + y * 613L),
                4000L) / 4000.0;
        double level;
        if (p < 0.40) {
            double u = p / 0.40;
            level = 0.35 + 0.65 * (u * u * (3.0 - 2.0 * u));
        } else if (p < 0.75) {
            level = 1.0;
        } else {
            double u = (p - 0.75) / 0.25;
            level = 1.0 - 0.65 * (u * u * (3.0 - 2.0 * u));
        }
        RenderSystem.enableBlend();
        // Glassy cold sheen in the corner triangle only; the
        // rest of the slot is left fully transparent.
        for (int py = 7; py < 16; py++) {
            for (int px = 7; px < 16; px++) {
                int s = (px - 7) + (py - 7);
                if (s < 9) {
                    continue;
                }
                int alpha = (int) (58.0 * (s - 9) / 7.0
                        * level * dim * sheenK);
                if (alpha > 0) {
                    g.fill(x + px, y + py, x + px + 1, y + py + 1,
                            (alpha << 24) | sheen);
                }
            }
        }
        // Frost dendrites, white at the root to pale ice-blue
        // at the tips, fading in as the freeze reaches them.
        for (int i = 0; i < FROST_CELLS.length / 2; i++) {
            int cx = FROST_CELLS[i * 2];
            int cy = FROST_CELLS[i * 2 + 1];
            double th = frostThreshold(cx, cy);
            if (level < th) {
                continue;
            }
            double fade = Math.min(1.0,
                    (level - th) / 0.08 + 0.35);
            int alpha = (int) ((150 + 75 * (1.0 - th))
                    * fade * dim);
            int rgb = th < 0.22 ? 0xFFFFFF
                    : (th < 0.45 ? frostMid : frostTip);
            g.fill(x + cx, y + cy, x + cx + 1, y + cy + 1,
                    (alpha << 24) | rgb);
        }
        // Faint cold bleed 1px past the right / bottom edges,
        // lower and right halves only.
        for (int i = 0; i < 7; i++) {
            int alpha = (int) (46.0 * (i + 1) / 7.0
                    * level * dim * sheenK);
            g.fill(x + 16, y + 9 + i, x + 17, y + 10 + i,
                    (alpha << 24) | sheen);
            g.fill(x + 9 + i, y + 16, x + 10 + i, y + 17,
                    (alpha << 24) | sheen);
        }
        // Sparkles: only where the frost has actually reached,
        // each on its own short twinkle so the frozen corner
        // glitters like ice.
        RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        for (int i = 0; i < FROST_SPARKLES.length / 2; i++) {
            int sx = FROST_SPARKLES[i * 2];
            int sy = FROST_SPARKLES[i * 2 + 1];
            if (level < frostThreshold(sx, sy) + 0.05) {
                continue;
            }
            double tw = 0.5 + 0.5 * Math.sin(
                    t * (Math.PI * 2.0 / 0.9) + i * 2.39);
            if (tw < 0.55) {
                continue;
            }
            double k = (tw - 0.55) / 0.45;
            int rgb = i % 2 == 0 ? 0xFFFFFF : sparkAlt;
            int core = (int) (235 * k * dim);
            int arm = (int) (150 * k * dim);
            g.fill(x + sx, y + sy, x + sx + 1, y + sy + 1,
                    (core << 24) | rgb);
            g.fill(x + sx - 1, y + sy, x + sx, y + sy + 1,
                    (arm << 24) | rgb);
            g.fill(x + sx + 1, y + sy, x + sx + 2, y + sy + 1,
                    (arm << 24) | rgb);
            g.fill(x + sx, y + sy - 1, x + sx + 1, y + sy,
                    (arm << 24) | rgb);
            g.fill(x + sx, y + sy + 1, x + sx + 1, y + sy + 2,
                    (arm << 24) | rgb);
        }
        RenderSystem.defaultBlendFunc();
        // Count / durability decorations back on top of the ice.
        g.renderItemDecorations(Minecraft.getInstance().font,
                stack, x, y);
    }

    // ---- fix499: 熾焔弓「火の粉だけ」（C案） ----

    /** Bow-limb arc inside the 16x16 slot (x, y pairs), top
     *  tip to bottom tip through the grip. The string (the
     *  diagonal to the bottom-right) is not part of it and
     *  never burns. */
    private static final int[] BOW_ARC = {
            15, 2, 13, 2, 11, 3, 9, 4, 7, 6, 5, 8, 4, 10, 3, 12, 2, 14,
    };

    /** Base flame-tongue height in px per arc point; the grip
     *  burns a little taller than the tips. Option C keeps
     *  these small: the embers are the main event. */
    private static final double[] BOW_FLAME_H = {
            1.6, 1.9, 2.2, 2.5, 2.9, 2.5, 2.2, 1.9, 1.7,
    };

    /** Embers-first burn for one 熾焔弓 slot at (x, y). No
     *  backdrop panel: the slot stays transparent, small flame
     *  tongues lick along the outside of the limb (deep red to
     *  orange to yellow-white, ~1.6s flicker, phase-offset per
     *  point and per slot) and embers rise off the limb,
     *  drifting left as they cool from yellow-white to deep
     *  red and fade. The icon itself is untouched. */
    private static void drawScorchingFlameBow(GuiGraphics g,
                                              ItemStack stack,
                                              int x, int y,
                                              boolean hovered) {
        long now = System.currentTimeMillis();
        double t = now / 1000.0;
        double dim = hovered ? 0.45 : 1.0;
        RenderSystem.enableBlend();
        // Faint heat shimmer hugging the limb, additive.
        RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        nebula(g, x, y, 5.0, 5.5, 5.5, 4.5, 0xFF5414,
                (int) (15 * dim));
        nebula(g, x, y, 11.5, 1.5, 3.4, 2.2, 0xFF6A1E,
                (int) (11 * dim));
        RenderSystem.defaultBlendFunc();
        // Small flame tongues on the outside of the limb.
        for (int i = 0; i < BOW_ARC.length / 2; i++) {
            int bx = x + BOW_ARC[i * 2] - 2;
            int by = y + BOW_ARC[i * 2 + 1] - 1;
            double flick = 0.72 + 0.52 * (0.5 + 0.5 * Math.sin(
                    t * (Math.PI * 2.0 / 1.6) * 1.7 + i * 2.33
                            + (x * 31 + y * 17) % 628 / 100.0));
            double h = BOW_FLAME_H[i] * flick;
            int rows = Math.max(1, (int) Math.round(h));
            // Tongues lean outward (up-left); the top tip leans
            // right so it does not clip the slot corner.
            int lean = i == 0 ? 1 : -1;
            for (int row = 0; row < rows; row++) {
                double f = rows == 1 ? 0.4
                        : (double) row / (rows - 1);
                int rgb = f < 0.34 ? 0xFFB234
                        : (f < 0.72 ? 0xFF6816 : 0xC6220E);
                int alpha = (int) ((235 - 55 * f) * dim);
                int px = bx + (row >= 2 ? lean : 0);
                int py = by - row;
                g.fill(px, py, px + 1, py + 1,
                        (alpha << 24) | rgb);
                // Wider, deeper-red foot where the tongue
                // leaves the limb.
                if (row == 0) {
                    int foot = (int) (105 * dim);
                    g.fill(px - 1, py, px, py + 1,
                            (foot << 24) | 0xC6220E);
                    g.fill(px + 1, py, px + 2, py + 1,
                            (foot << 24) | 0xFF6816);
                }
            }
        }
        // Embers: the main event. Each rises off a limb point
        // on its own cycle, swaying and drifting left, cooling
        // yellow-white -> orange -> deep red as it fades.
        RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        for (int i = 0; i < 16; i++) {
            int p = i % (BOW_ARC.length / 2);
            double ox = BOW_ARC[p * 2] - 2
                    + (rand(i, 11) % 3 - 1) * 0.6;
            double oy = BOW_ARC[p * 2 + 1] - 2.0;
            long dur = 1600L + (i * 137L) % 900L;
            double prog = Math.floorMod(
                    now + i * 613L + x * 977L + y * 613L, dur)
                    / (double) dur;
            double ex = ox - 1.6 * prog
                    + Math.sin(prog * 9.0 + i * 2.3) * 0.55;
            double ey = oy - 5.2 * prog;
            if (ey < -2.0 || ex < -2.0) {
                continue;
            }
            int alpha = (int) (235 * Math.pow(1.0 - prog, 1.15)
                    * dim);
            if (alpha <= 0) {
                continue;
            }
            int rgb = prog < 0.35 ? 0xFFD66E
                    : (prog < 0.72 ? 0xFF8C3C : 0xE84A1E);
            int px = x + (int) Math.round(ex);
            int py = y + (int) Math.round(ey);
            g.fill(px, py, px + 1, py + 1, (alpha << 24) | rgb);
            // Fresh embers sparkle with a faint cross.
            if (prog < 0.25 && i % 3 == 0) {
                int arm = alpha / 2;
                int col = (arm << 24) | 0xFFECB4;
                g.fill(px - 1, py, px, py + 1, col);
                g.fill(px + 1, py, px + 2, py + 1, col);
                g.fill(px, py - 1, px + 1, py, col);
                g.fill(px, py + 1, px + 1, py + 2, col);
            }
        }
        RenderSystem.defaultBlendFunc();
        // Count / durability decorations back on top.
        g.renderItemDecorations(Minecraft.getInstance().font,
                stack, x, y);
    }

    // ---- fix502: シルヴァリー・エタニティ「透過・白いシステムウィンドウ」 ----

    private static int silvaryAlpha(int rgb, double alpha) {
        int a = Math.max(0, Math.min(255, (int) Math.round(alpha)));
        return (a << 24) | rgb;
    }

    /** One slot-local pixel, clipped to the 16x16 slot. */
    private static void silvaryPx(GuiGraphics g, int x, int y,
                                  int px, int py, int dx, int dy,
                                  int color) {
        int qx = px + dx;
        int qy = py + dy;
        if (qx >= 0 && qx < 16 && qy >= 0 && qy < 16) {
            g.fill(x + qx, y + qy, x + qx + 1, y + qy + 1, color);
        }
    }

    /** Slot-local rectangle (x0,y0)-(x1,y1), clipped. */
    private static void silvaryFill(GuiGraphics g, int x, int y,
                                    int x0, int y0, int x1, int y1,
                                    int dx, int dy, int color) {
        int ax = Math.max(0, Math.min(16, x0 + dx));
        int ay = Math.max(0, Math.min(16, y0 + dy));
        int bx = Math.max(0, Math.min(16, x1 + dx));
        int by = Math.max(0, Math.min(16, y1 + dy));
        if (bx > ax && by > ay) {
            g.fill(x + ax, y + ay, x + bx, y + by, color);
        }
    }

    /** Back layer of the window: ticked circle, two dashed rings
     *  turning against each other, waveform and data column.
     *  Drawn twice -- dark-grey shadow offset by (1,1), then the
     *  white line itself -- so the white reads on the light
     *  vanilla slot background without any panel fill. */
    private static void silvaryBack(GuiGraphics g, int x, int y,
                                    int dx, int dy, int rgb,
                                    double scale, double dim,
                                    double phase) {
        int prevOuter = -1;
        int prevDash = -1;
        for (int i = 0; i < 72; i++) {
            double a = Math.PI * 2.0 * i / 72.0;
            int px = (int) Math.round(7.5 + Math.cos(a) * 5.4);
            int py = (int) Math.round(7.5 + Math.sin(a) * 5.4);
            if (py * 16 + px != prevOuter) {
                prevOuter = py * 16 + px;
                silvaryPx(g, x, y, px, py, dx, dy,
                        silvaryAlpha(rgb, 150 * scale * dim));
            }
            if (i % 6 == 0) {
                int tx = (int) Math.round(
                        7.5 + Math.cos(a) * 6.2);
                int ty = (int) Math.round(
                        7.5 + Math.sin(a) * 6.2);
                silvaryPx(g, x, y, tx, ty, dx, dy,
                        silvaryAlpha(rgb, 190 * scale * dim));
            }
            double dash = (a + phase) % (Math.PI / 4.0);
            if (dash < Math.PI / 7.0) {
                int rx = (int) Math.round(
                        7.5 + Math.cos(a) * 4.3);
                int ry = (int) Math.round(
                        7.5 + Math.sin(a) * 4.3);
                if (ry * 16 + rx != prevDash) {
                    prevDash = ry * 16 + rx;
                    silvaryPx(g, x, y, rx, ry, dx, dy,
                            silvaryAlpha(rgb, 215 * scale * dim));
                }
            }
        }
        // Waveform, top-left under the header line.
        for (int i = 0; i < 6; i++) {
            double v = Math.sin(i * 1.7 + phase * 2.0) * 0.5
                    + Math.sin(i * 3.1) * 0.3;
            int py = 4 + (int) Math.round(v);
            silvaryPx(g, x, y, 1 + i, py, dx, dy,
                    silvaryAlpha(rgb, 170 * scale * dim));
        }
        // Data column down the right edge.
        for (int i = 0; i < 5; i++) {
            int py = 3 + i * 2;
            int w = 1 + (int) Math.round(
                    Math.abs(Math.sin(i * 1.7 + phase)) * 1.6);
            silvaryFill(g, x, y, 16 - w, py, 16, py + 1, dx, dy,
                    silvaryAlpha(rgb, 170 * scale * dim));
        }
    }

    /** Front layer: header segments, form bar, frame and corner
     *  brackets, over the icon. Same shadow-then-white passes. */
    private static void silvaryFront(GuiGraphics g, int x, int y,
                                     int dx, int dy, int rgb,
                                     double scale, double dim,
                                     boolean staff, int formOrdinal,
                                     boolean glitch, long cycle) {
        // Header text as white segments (at slot size the
        // letters themselves would only be lines). Staff form
        // gets the memory-release marker, still white.
        int hx = 1;
        if (staff) {
            silvaryPx(g, x, y, hx, 1, dx, dy,
                    silvaryAlpha(rgb, 255 * scale * dim));
            hx += 2;
        }
        int[] segs = staff
                ? new int[]{3, 1, 2, 1, 2, 1}
                : new int[]{3, 1, 2, 2, 1};
        for (int seg : segs) {
            if (hx + seg > 15) {
                break;
            }
            silvaryFill(g, x, y, hx, 1, hx + seg, 2, dx, dy,
                    silvaryAlpha(rgb, 215 * scale * dim));
            hx += seg + 1;
        }
        silvaryFill(g, x, y, 0, 2, 16, 3, dx, dy,
                silvaryAlpha(rgb, 170 * scale * dim));
        if (glitch) {
            int scanY = 5 + (int) (cycle * 8L / 110L);
            silvaryFill(g, x, y, 0, scanY, 16, scanY + 1, dx, dy,
                    silvaryAlpha(rgb, 170 * scale * dim));
            int barY = 10 - (int) (cycle * 5L / 110L);
            silvaryFill(g, x, y, 0, barY, 16, barY + 1, dx, dy,
                    silvaryAlpha(rgb, 140 * scale * dim));
        }
        // Form segments: current form filled white, the rest
        // white outline only (background stays transparent).
        for (int i = 0; i < 4; i++) {
            int sx = 1 + i * 4;
            if (i == formOrdinal) {
                silvaryFill(g, x, y, sx, 13, sx + 3, 15, dx, dy,
                        silvaryAlpha(rgb, 250 * scale * dim));
            } else {
                // Outline only: at 16px a full 3x2 outline would
                // read as filled, so keep just the lower line
                // and the two upper corners.
                int edge = silvaryAlpha(rgb, 170 * scale * dim);
                silvaryFill(g, x, y, sx, 14, sx + 3, 15, dx, dy, edge);
                silvaryPx(g, x, y, sx, 13, dx, dy, edge);
                silvaryPx(g, x, y, sx + 2, 13, dx, dy, edge);
            }
        }
        // Window frame and corner brackets, all inside.
        int frame = silvaryAlpha(rgb, 150 * scale * dim);
        silvaryFill(g, x, y, 0, 0, 16, 1, dx, dy, frame);
        silvaryFill(g, x, y, 0, 15, 16, 16, dx, dy, frame);
        silvaryFill(g, x, y, 0, 0, 1, 16, dx, dy, frame);
        silvaryFill(g, x, y, 15, 0, 16, 16, dx, dy, frame);
        int bracket = silvaryAlpha(rgb, 250 * scale * dim);
        int[][] corners = {{0, 0, 1, 1}, {15, 0, -1, 1},
                {0, 15, 1, -1}, {15, 15, -1, -1}};
        for (int[] c : corners) {
            silvaryFill(g, x, y,
                    Math.min(c[0], c[0] + c[2] * 2), c[1],
                    Math.max(c[0], c[0] + c[2] * 2) + 1, c[1] + 1,
                    dx, dy, bracket);
            silvaryFill(g, x, y, c[0],
                    Math.min(c[1], c[1] + c[3] * 2), c[0] + 1,
                    Math.max(c[1], c[1] + c[3] * 2) + 1,
                    dx, dy, bracket);
        }
    }

    /** Transparent white system window for one
     *  シルヴァリー・エタニティ slot at (x, y), approved
     *  transparent option A: no panel fill at all, only the
     *  white window lines (header, ticked circle, rotating
     *  dashed ring, waveform, data column, corner brackets)
     *  with a 1px dark-grey shadow so they read on light and
     *  dark slot backgrounds alike. The four form segments at
     *  the bottom read the stack's real form (剣/刀/レイピア/杖);
     *  staff form switches the header to the memory-release
     *  marker but stays white -- no red accent. An occasional
     *  white/grey glitch (ghost copies and a scan line, no RGB
     *  split) keeps the SAコア instability. Everything is
     *  scissored to the 16x16 slot so nothing leaks into
     *  neighbouring slots. The icon itself is unchanged and
     *  redrawn over the back layer; while hovered the icon
     *  redraw is skipped and the lines dim so the tooltip
     *  underneath stays readable. */
    private static void drawSilvary(GuiGraphics g, ItemStack stack,
                                    int x, int y, boolean hovered) {
        long now = System.currentTimeMillis();
        double t = now / 1000.0;
        double dim = hovered ? 0.38 : 1.0;
        SilvaryEternityItem.Form form = SilvaryEternityItem.formOf(stack);
        boolean staff = form == SilvaryEternityItem.Form.STAFF;
        // ~2.4s cycle, phase-offset per slot; the glitch only
        // fires for a short slice of it.
        long cycle = Math.floorMod(now + x * 977L + y * 613L, 2400L);
        boolean glitch = cycle < 110L;
        double phase = t * (Math.PI * 2.0 / 2.4);
        RenderSystem.enableBlend();
        g.enableScissor(x, y, x + 16, y + 16);
        try {
            // Shadow pass, then white pass (transparent bg).
            silvaryBack(g, x, y, 1, 1, 0x2A2C30, 0.45, dim, phase);
            silvaryBack(g, x, y, 0, 0, 0xFFFFFF, 1.0, dim, phase);
            if (!hovered) {
                if (glitch) {
                    // White/grey ghost copies only; the scissor
                    // keeps the offset inside the slot.
                    RenderSystem.setShaderColor(
                            1.0F, 1.0F, 1.0F, 0.34F);
                    g.renderItem(stack, x + 1, y);
                    RenderSystem.setShaderColor(
                            0.42F, 0.44F, 0.48F, 0.34F);
                    g.renderItem(stack, x - 1, y);
                    RenderSystem.setShaderColor(
                            1.0F, 1.0F, 1.0F, 1.0F);
                }
                // Icon itself unchanged, over the back lines.
                g.renderItem(stack, x, y);
            }
            silvaryFront(g, x, y, 1, 1, 0x2A2C30, 0.45, dim,
                    staff, form.ordinal(), glitch, cycle);
            silvaryFront(g, x, y, 0, 0, 0xFFFFFF, 1.0, dim,
                    staff, form.ordinal(), glitch, cycle);
            // Count / durability decorations back on top.
            g.renderItemDecorations(Minecraft.getInstance().font,
                    stack, x, y);
        } finally {
            g.disableScissor();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.defaultBlendFunc();
        }
    }
}
