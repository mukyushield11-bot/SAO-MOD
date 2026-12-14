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
        for (Slot slot : screen.getMenu().slots) {
            if (!slot.isActive()) {
                continue;
            }
            ItemStack stack = slot.getItem();
            if (glows(stack)) {
                drawGlow(g, stack, left + slot.x, top + slot.y);
            }
        }
        // Item carried on the cursor glows too.
        ItemStack carried = screen.getMenu().getCarried();
        if (glows(carried)) {
            drawGlow(g, carried, event.getMouseX() - 8,
                    event.getMouseY() - 8);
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
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (glows(stack)) {
                drawGlow(g, stack, width / 2 - 90 + i * 20 + 2,
                        height - 19);
            }
        }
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
