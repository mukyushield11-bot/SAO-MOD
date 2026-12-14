package com.example.saomod.client;

import com.example.saomod.ModItems;
import com.example.saomod.ModSaopItems;
import com.example.saomod.SaoMod;
import com.example.saomod.WeaponCategories;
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
        for (Slot slot : screen.getMenu().slots) {
            if (!slot.isActive()) {
                continue;
            }
            ItemStack stack = slot.getItem();
            if (glows(stack)) {
                drawGlow(g, stack, left + slot.x, top + slot.y);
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
                    event.getMouseY() - 8);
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
                        height - 19);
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
                                 int x, int y) {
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
}
