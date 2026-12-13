package com.example.saomod.client;

import com.example.saomod.equipment.EquipmentData;
import com.example.saomod.item.GunAttachmentItem;
import com.example.saomod.item.GunItem;
import com.example.saomod.menu.GgoWorkbenchMenu;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * fix171: 総督府 equipment workbench screen. fix175: mixed with the
 * user's CUSTOMIZE GUI reference (image-ac033df1.png) -- the gun
 * large in the centre over a wireframe silhouette, attachment
 * slots placed around the gun part they belong to (SIGHTS above,
 * STOCK left, UNDER BARREL and BULLET below, BARREL right; the
 * diagonal gun icon is rotated horizontal, muzzle right) with
 * leader lines. fix176: black/green palette per user feedback --
 * the light grey/white centre panel is gone, the gun sits
 * directly on the dark background with only a faint cyan grid
 * and corner brackets; slots are dark green with a dim green X
 * while empty. fix178: recoloured to the GGO reference
 * (image-33d4cc47.png) -- smoky black translucent panels, bright
 * sky-blue header/selection bars with white text, pale cyan
 * wireframe and grid, dim slate empty-slot X. The whole gun
 * silhouette and the enlarged slot
 * frames are clickable (forwarded to the real 16px slots).
 * Drawn entirely in code. fix264: the centre gun was so large
 * it covered the slot captions / info text, so it (and its
 * wireframe) shrank from scale 8.0 to 4.5, and the stale
 * "ステイシアでも可" note (fix254 removed that route) is gone.
 * fix267: the centre gun is the real 3D held model
 * ({@code <item>_3d}, the saomod:held override model) rendered
 * directly, slowly swaying so its thickness shows, instead of
 * the flat diagonal icon rotated horizontal. Non-gun equipment
 * keeps the flat icon.
 */
public class GgoWorkbenchScreen
        extends AbstractContainerScreen<GgoWorkbenchMenu> {

    // fix178: GGO black/blue palette from the reference -- smoky
    // black panels, sky-blue bars, white text, slate secondary.
    private static final int BG_TOP = 0xF2141A20;
    private static final int BG_BOTTOM = 0xF2050709;
    private static final int FRAME = 0xFF35B6F2;
    private static final int FRAME_DIM = 0xFF35505E;
    private static final int PANEL = 0xD81A2128;
    private static final int SLOT_BG = 0xC8141A20;
    private static final int TEXT = 0xFFF2F7FA;
    private static final int TEXT_DIM = 0xFF9FB4C0;
    private static final int ACCENT = 0xFF35B6F2;
    private static final int BLUE_BAR = 0xE81E9BD8;
    private static final int SLOT_FILL = 0xE0141D24;
    private static final int SLOT_EDGE = 0xFF8AA5B2;
    private static final int INK = 0xFFF2F7FA;
    private static final int INK_DIM = 0xFF9FB4C0;
    private static final int WIRE = 0xFF3E7E9E;
    private static final int LEADER = 0xFF35B6F2;
    private static final int EMPTY_X = 0xFF546E7A;

    private static final int PANEL_X = 14;
    private static final int PANEL_Y = 42;
    private static final int PANEL_W = 352;
    private static final int PANEL_H = 130;
    private static final int GUN_CX = 190;
    private static final int GUN_CY = 96;
    /** fix264: centre icon scale for non-gun equipment. */
    private static final float GUN_SCALE = 4.5F;
    /** fix267: centre 3D gun width in GUI pixels (model is 1
     *  unit long, stock left / muzzle right). Kept inside the
     *  leader-line span so captions stay readable (fix264). */
    private static final float GUN_3D_SCALE = 90.0F;
    private static final int BTN_Y = 150;
    private static final int BTN_W = 118;
    private static final int BTN_H = 18;
    private static final int BTN_L_X = 14;
    private static final int BTN_R_X = 248;

    /** English slot captions from the reference, per slot ordinal. */
    private static final String[] SLOT_EN = {
            "SIGHTS", "BARREL", "UNDER BARREL", "BULLET", "STOCK"};
    /** Leader-line target points on the gun, per slot ordinal. */
    private static final int[][] LEADER_TO = {
            {188, 86}, {232, 94}, {214, 102}, {182, 104}, {150, 94}};

    public GgoWorkbenchScreen(GgoWorkbenchMenu menu, Inventory inventory,
                              Component title) {
        super(menu, inventory, title);
        imageWidth = 380;
        imageHeight = 276;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick,
                            int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        for (int i = 0; i < imageHeight; i++) {
            g.fill(x, y + i, x + imageWidth, y + i + 1,
                    lerpColor(BG_TOP, BG_BOTTOM,
                            (float) i / (imageHeight - 1)));
        }
        frame(g, x, y, imageWidth, imageHeight, FRAME_DIM, 2);
        frame(g, x + 4, y + 4, imageWidth - 8, imageHeight - 8, FRAME, 1);

        // Header: bright blue bar (white title) over a dark strip,
        // like the blue selection bars in the reference.
        g.fill(x + 52, y + 8, x + 328, y + 24, BLUE_BAR);
        g.fill(x + 52, y + 24, x + 328, y + 34, PANEL);
        frame(g, x + 52, y + 8, 276, 26, FRAME_DIM, 1);
        frame(g, x + 60, y + 12, 8, 8, TEXT, 1);

        // fix176: no centre panel -- faint green grid and corner
        // brackets only, gun directly on the dark background.
        for (int gx = PANEL_X + 24; gx < PANEL_X + PANEL_W; gx += 24) {
            g.fill(x + gx, y + PANEL_Y + 2, x + gx + 1,
                    y + PANEL_Y + PANEL_H - 2, 0x1435B6F2);
        }
        for (int gy = PANEL_Y + 24; gy < PANEL_Y + PANEL_H; gy += 24) {
            g.fill(x + PANEL_X + 2, y + gy,
                    x + PANEL_X + PANEL_W - 2, y + gy + 1, 0x1435B6F2);
        }
        cornerBrackets(g, x + PANEL_X, y + PANEL_Y, PANEL_W, PANEL_H);
        gunWireframe(g, x, y);

        ItemStack stack = menu.equipmentStack();
        boolean gun = EquipmentData.isAttachableGun(stack);

        // Leader lines from each slot to its gun part.
        for (int i = 0; i < GunAttachmentItem.Slot.values().length; i++) {
            int[] pos = GgoWorkbenchMenu.ATTACH_POS[i];
            line(g, x + pos[0] + 8, y + pos[1] + 8,
                    x + LEADER_TO[i][0], y + LEADER_TO[i][1],
                    gun ? LEADER : 0xFF35505E);
        }

        // Equipment slot frame at the gun centre.
        int sx = x + GgoWorkbenchMenu.EQUIP_X;
        int sy = y + GgoWorkbenchMenu.EQUIP_Y;
        frame(g, sx - 10, sy - 10, 36, 36, FRAME_DIM, 1);
        if (stack.isEmpty()) {
            g.fill(sx - 5, sy - 5, sx + 21, sy + 21, SLOT_FILL);
            emptyX(g, sx - 5, sy - 5, 26);
        }

        // Attachment slots: near-black chips, blue frame when
        // filled, pale slate frame + dim slate X while empty.
        for (int i = 0; i < GunAttachmentItem.Slot.values().length; i++) {
            int[] pos = GgoWorkbenchMenu.ATTACH_POS[i];
            int ax = x + pos[0];
            int ay = y + pos[1];
            g.fill(ax - 5, ay - 5, ax + 21, ay + 21, SLOT_FILL);
            frame(g, ax - 5, ay - 5, 26, 26,
                    menu.slots.get(1 + i).hasItem() ? FRAME : SLOT_EDGE, 1);
            frame(g, ax - 6, ay - 6, 28, 28, FRAME_DIM, 1);
            if (!menu.slots.get(1 + i).hasItem()) {
                emptyX(g, ax - 5, ay - 5, 26);
            }
        }

        // Enhance / repair buttons.
        boolean canEnhance = EquipmentData.canEnhance(stack)
                && EquipmentData.enhanceCost(stack) >= 0;
        boolean canRepair = EquipmentData.repairCost(stack) >= 0;
        button(g, x + BTN_L_X, y + BTN_Y, canEnhance);
        button(g, x + BTN_R_X, y + BTN_Y, canRepair);

        // Inventory slot backdrops.
        for (int i = 6; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            g.fill(x + slot.x - 1, y + slot.y - 1,
                    x + slot.x + 17, y + slot.y + 17, SLOT_BG);
            frame(g, x + slot.x - 1, y + slot.y - 1, 18, 18,
                    FRAME_DIM, 1);
        }
    }

    /** Cyan wireframe gun silhouette behind the real gun
     *  (muzzle right, matching the rotated icon). fix264: shrunk
     *  with the gun so it no longer runs under the captions. */
    private static void gunWireframe(GuiGraphics g, int x, int y) {
        int cy = y + GUN_CY;
        // Stock + receiver + handguard + barrel outline.
        rect(g, x + 150, cy - 5, 88, 9);
        line(g, x + 150, cy - 5, x + 128, cy - 1, WIRE);
        line(g, x + 128, cy - 1, x + 128, cy + 8, WIRE);
        line(g, x + 128, cy + 8, x + 150, cy + 4, WIRE);
        // Front sight + rear sight.
        line(g, x + 232, cy - 5, x + 232, cy - 11, WIRE);
        line(g, x + 188, cy - 5, x + 188, cy - 10, WIRE);
        line(g, x + 180, cy - 10, x + 196, cy - 10, WIRE);
        // Magazine + grip.
        line(g, x + 182, cy + 4, x + 187, cy + 20, WIRE);
        line(g, x + 187, cy + 20, x + 177, cy + 21, WIRE);
        line(g, x + 177, cy + 21, x + 172, cy + 4, WIRE);
        line(g, x + 164, cy + 4, x + 168, cy + 16, WIRE);
        line(g, x + 168, cy + 16, x + 161, cy + 17, WIRE);
        line(g, x + 161, cy + 17, x + 158, cy + 4, WIRE);
        // Trigger guard.
        line(g, x + 164, cy + 8, x + 172, cy + 8, WIRE);
    }

    private static void rect(GuiGraphics g, int x, int y, int w, int h) {
        frame(g, x, y, w, h, WIRE, 2);
    }

    private static void emptyX(GuiGraphics g, int x, int y, int size) {
        line(g, x + 3, y + 3, x + size - 4, y + size - 4, EMPTY_X);
        line(g, x + size - 4, y + 3, x + 3, y + size - 4, EMPTY_X);
    }

    /** Blue corner brackets marking the customize area. */
    private static void cornerBrackets(GuiGraphics g, int x, int y,
                                       int w, int h) {
        int len = 14;
        g.fill(x, y, x + len, y + 2, FRAME);
        g.fill(x, y, x + 2, y + len, FRAME);
        g.fill(x + w - len, y, x + w, y + 2, FRAME);
        g.fill(x + w - 2, y, x + w, y + len, FRAME);
        g.fill(x, y + h - 2, x + len, y + h, FRAME);
        g.fill(x, y + h - len, x + 2, y + h, FRAME);
        g.fill(x + w - len, y + h - 2, x + w, y + h, FRAME);
        g.fill(x + w - 2, y + h - len, x + w, y + h, FRAME);
    }

    /** Stepped 2px line (leader lines / wireframe / red X). */
    private static void line(GuiGraphics g, int x0, int y0,
                             int x1, int y1, int color) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        if (steps == 0) {
            g.fill(x0, y0, x0 + 2, y0 + 2, color);
            return;
        }
        for (int i = 0; i <= steps; i++) {
            int px = x0 + (x1 - x0) * i / steps;
            int py = y0 + (y1 - y0) * i / steps;
            g.fill(px, py, px + 2, py + 2, color);
        }
    }

    private void button(GuiGraphics g, int x, int y, boolean enabled) {
        g.fill(x, y, x + BTN_W, y + BTN_H,
                enabled ? 0xD81E7FB8 : 0xD81A2128);
        frame(g, x, y, BTN_W, BTN_H, enabled ? FRAME : FRAME_DIM, 1);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ItemStack stack = menu.equipmentStack();
        // Header: big CUSTOMIZE GUI over the facility name.
        g.pose().pushPose();
        g.pose().translate(imageWidth / 2.0F, 10, 0);
        g.pose().scale(1.5F, 1.5F, 1.0F);
        String title = "CUSTOMIZE GUI";
        g.drawString(font, title, -font.width(title) / 2, 0, TEXT, false);
        g.pose().popPose();
        drawCentered(g, "総督府 装備強化施設 / GGO EQUIPMENT WORKBENCH",
                imageWidth / 2, 25, TEXT_DIM);

        // The gun in the centre (over its 16px slot icon):
        // fix267 renders the real 3D held model for guns;
        // other equipment keeps the flat icon.
        if (!stack.isEmpty()) {
            if (!EquipmentData.isAttachableGun(stack)
                    || !renderGun3d(g, stack)) {
                g.pose().pushPose();
                g.pose().translate(GUN_CX, GUN_CY, 100);
                g.pose().scale(GUN_SCALE, GUN_SCALE, 1.0F);
                g.renderItem(stack, -8, -8);
                g.pose().popPose();
            }
        } else {
            drawCentered(g, "装備を置く", GUN_CX, GUN_CY + 24, INK_DIM);
        }

        // Equipment info, top-left of the customize area.
        if (!stack.isEmpty()) {
            String name = stack.getHoverName().getString();
            if (font.width(name) > 96) {
                name = font.plainSubstrByWidth(name, 90) + "…";
            }
            g.drawString(font, name, PANEL_X + 8, PANEL_Y + 6, INK, false);
            int level = EquipmentData.enhanceLevel(stack);
            g.drawString(font, "強化 +" + level + " / +"
                    + EquipmentData.MAX_ENHANCE,
                    PANEL_X + 8, PANEL_Y + 18,
                    level > 0 ? ACCENT : INK_DIM, false);
            for (int i = 0; i < EquipmentData.MAX_ENHANCE; i++) {
                int px = PANEL_X + 8 + i * 7;
                g.fill(px, PANEL_Y + 29, px + 5, PANEL_Y + 32,
                        i < level ? ACCENT : 0xFF35505E);
            }
            if (stack.isDamageableItem()) {
                g.drawString(font, "耐久 "
                        + (stack.getMaxDamage() - stack.getDamageValue())
                        + " / " + stack.getMaxDamage(),
                        PANEL_X + 8, PANEL_Y + 36, INK_DIM, false);
            }
        }
        g.drawString(font, EquipmentData.isAttachableGun(stack)
                        ? "アタッチメント付け替え自由"
                        : "銃を置くと付け替え可能",
                PANEL_X + PANEL_W - 8
                        - font.width("アタッチメント付け替え自由"),
                PANEL_Y + 6, INK_DIM, false);

        // Slot captions: English from the reference + Japanese.
        for (GunAttachmentItem.Slot slot
                : GunAttachmentItem.Slot.values()) {
            int[] pos = GgoWorkbenchMenu.ATTACH_POS[slot.ordinal()];
            int cx = pos[0] + 8;
            String en = SLOT_EN[slot.ordinal()];
            if (slot == GunAttachmentItem.Slot.OPTIC) {
                // No room above (panel edge): caption left of the box.
                g.drawString(font, en, pos[0] - 8 - font.width(en),
                        pos[1] + 1, INK, false);
                g.drawString(font, slot.label,
                        pos[0] - 8 - font.width(slot.label),
                        pos[1] + 10, INK_DIM, false);
                continue;
            }
            // Stock caption under its box (info text is top-left),
            // the rest above theirs (buttons at the bottom corners).
            int ly = slot == GunAttachmentItem.Slot.STOCK
                    ? pos[1] + 24 : pos[1] - 18;
            drawCentered(g, en, cx, ly, INK);
            drawCentered(g, slot.label, cx, ly + 9, INK_DIM);
        }

        int enhanceCost = EquipmentData.enhanceCost(stack);
        String enhanceLabel = !EquipmentData.canEnhance(stack)
                ? "[ 強化 ]"
                : enhanceCost < 0 ? "[ 最大強化 ]"
                : "[ 強化 +" + (EquipmentData.enhanceLevel(stack) + 1)
                        + " : " + enhanceCost + "クレジット ]";
        drawCentered(g, enhanceLabel, BTN_L_X + BTN_W / 2, BTN_Y + 5, TEXT);
        int repairCost = EquipmentData.repairCost(stack);
        drawCentered(g, repairCost < 0 ? "[ 修理 ]"
                        : "[ 修理 : " + repairCost + "クレジット ]",
                BTN_R_X + BTN_W / 2, BTN_Y + 5, TEXT);

        // Short effect summary between the buttons.
        String effect = effectLine(stack);
        if (!effect.isEmpty()) {
            if (font.width(effect) > 112) {
                effect = font.plainSubstrByWidth(effect, 106) + "…";
            }
            drawCentered(g, effect, imageWidth / 2, BTN_Y + 1, INK);
        }
        // fix264: "ステイシアでも可" removed (fix254 deleted the
        // Stacia gun-customize route); the short note fits the
        // gap between the buttons without overlapping them.
        drawCentered(g, "商人で購入",
                imageWidth / 2, BTN_Y + 11, INK_DIM);
    }

    /**
     * fix267: draw the gun's 3D held model ({@code <item>_3d},
     * the model the saomod:held override swaps in while held;
     * the predicate is 0 on screens, so fetch it directly, like
     * ThrownWeaponRenderer does for the twin wing blade).
     * The model runs stock (-X) to muzzle (+X) with the
     * magazine below; a slow yaw sway plus a slight roll shows
     * the top and thickness. Returns false (flat-icon fallback)
     * if the model is missing.
     */
    private static boolean renderGun3d(GuiGraphics g, ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) {
            return false;
        }
        BakedModel model = mc.getModelManager().getModel(
                new ModelResourceLocation(id.getNamespace(),
                        id.getPath() + "_3d", "inventory"));
        if (model == mc.getModelManager().getMissingModel()) {
            return false;
        }
        double sway = Math.sin(System.currentTimeMillis() / 900.0);
        g.pose().pushPose();
        g.pose().translate(GUN_CX, GUN_CY - 2, 150);
        // GUI item convention: model units to pixels, Y flipped
        // so model up is screen up.
        g.pose().scale(GUN_3D_SCALE, -GUN_3D_SCALE, GUN_3D_SCALE);
        g.pose().mulPose(Axis.YP.rotationDegrees(
                (float) (-14.0 + sway * 10.0)));
        g.pose().mulPose(Axis.XP.rotationDegrees(12.0F));
        Lighting.setupFor3DItems();
        RenderSystem.enableDepthTest();
        MultiBufferSource.BufferSource buffers =
                mc.renderBuffers().bufferSource();
        mc.getItemRenderer().render(stack, ItemDisplayContext.GUI,
                false, g.pose(), buffers, 15728880,
                OverlayTexture.NO_OVERLAY, model);
        buffers.endBatch();
        Lighting.setupForFlatItems();
        g.pose().popPose();
        return true;
    }

    private static String effectLine(ItemStack stack) {
        int level = EquipmentData.enhanceLevel(stack);
        if (stack.isEmpty()) {
            return "";
        }
        if (stack.getItem() instanceof GunItem gun
                && gun.gunClass() != GunItem.GunClass.LIGHTBLADE) {
            return gun.categoryLabel() + " 威力 "
                    + String.format("%.1f", gun.gunDamage(stack))
                    + " 弾倉 " + GunItem.magazineOf(stack)
                    + "/" + gun.magazineSize(stack);
        }
        if (level > 0) {
            return "強化+" + level + " 武器威力+" + (level * 4)
                    + "% 防具被ダメ-" + level + "%";
        }
        return "強化で威力/軽減アップ";
    }

    private void drawCentered(GuiGraphics g, String text, int cx, int y,
                              int color) {
        g.drawString(font, text, cx - font.width(text) / 2, y, color, false);
    }

    private static void frame(GuiGraphics g, int x, int y, int w, int h,
                              int color, int t) {
        g.fill(x, y, x + w, y + t, color);
        g.fill(x, y + h - t, x + w, y + h, color);
        g.fill(x, y, x + t, y + h, color);
        g.fill(x + w - t, y, x + w, y + h, color);
    }

    private static int lerpColor(int a, int b, float t) {
        int alpha = (int) (((a >>> 24) & 0xFF)
                + (((b >>> 24) & 0xFF) - ((a >>> 24) & 0xFF)) * t);
        int r = (int) (((a >> 16) & 0xFF)
                + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int gg = (int) (((a >> 8) & 0xFF)
                + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bb = (int) ((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (alpha << 24) | (r << 16) | (gg << 8) | bb;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double rx = mouseX - leftPos;
        double ry = mouseY - topPos;
        if (button == 0 && minecraft != null
                && minecraft.gameMode != null
                && ry >= BTN_Y && ry < BTN_Y + BTN_H) {
            if (rx >= BTN_L_X && rx < BTN_L_X + BTN_W) {
                minecraft.gameMode.handleInventoryButtonClick(
                        menu.containerId,
                        GgoWorkbenchMenu.BUTTON_ENHANCE);
                return true;
            }
            if (rx >= BTN_R_X && rx < BTN_R_X + BTN_W) {
                minecraft.gameMode.handleInventoryButtonClick(
                        menu.containerId,
                        GgoWorkbenchMenu.BUTTON_REPAIR);
                return true;
            }
        }
        // Enlarged click areas: the whole gun silhouette acts as the
        // equipment slot, each 26px slot frame as its attachment slot.
        if (button == 0 || button == 1) {
            for (int i = 0; i < GunAttachmentItem.Slot.values().length; i++) {
                int[] pos = GgoWorkbenchMenu.ATTACH_POS[i];
                if (rx >= pos[0] - 6 && rx < pos[0] + 22
                        && ry >= pos[1] - 6 && ry < pos[1] + 22
                        && !(rx >= pos[0] && rx < pos[0] + 16
                                && ry >= pos[1] && ry < pos[1] + 16)) {
                    slotClicked(menu.slots.get(1 + i), 1 + i, button,
                            ClickType.PICKUP);
                    return true;
                }
            }
            if (rx >= GUN_CX - 45 && rx < GUN_CX + 45
                    && ry >= GUN_CY - 18 && ry < GUN_CY + 22
                    && !(rx >= GgoWorkbenchMenu.EQUIP_X
                            && rx < GgoWorkbenchMenu.EQUIP_X + 16
                            && ry >= GgoWorkbenchMenu.EQUIP_Y
                            && ry < GgoWorkbenchMenu.EQUIP_Y + 16)) {
                slotClicked(menu.slots.get(0), 0, button,
                        ClickType.PICKUP);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
