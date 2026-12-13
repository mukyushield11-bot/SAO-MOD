package com.example.saomod.client;

import com.example.saomod.equipment.EquipmentData;
import com.example.saomod.item.GunAttachmentItem;
import com.example.saomod.item.GunItem;
import com.example.saomod.menu.GgoWorkbenchMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * fix171: 総督府 equipment workbench screen -- dark GGO panel with
 * teal accents. Equipment slot (left), five attachment slots
 * (optic / muzzle / underbarrel / magazine / stock), enhancement
 * level + enhance/repair buttons with credit costs, player
 * inventory along the bottom. Drawn entirely in code.
 */
public class GgoWorkbenchScreen
        extends AbstractContainerScreen<GgoWorkbenchMenu> {

    private static final int BG_TOP = 0xF21A1E26;
    private static final int BG_BOTTOM = 0xF20C0E13;
    private static final int FRAME = 0xFF2EE6C8;
    private static final int FRAME_DIM = 0xFF1E7A6C;
    private static final int PANEL = 0xD81E242E;
    private static final int SLOT_BG = 0xC812161D;
    private static final int TEXT = 0xFFE8F4F2;
    private static final int TEXT_DIM = 0xFF9FB8B2;
    private static final int GOLD = 0xFFF0C850;

    private static final int BTN_X = 114;
    private static final int BTN_Y = 118;
    private static final int BTN_W = 118;
    private static final int BTN_H = 20;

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

        // Header.
        g.fill(x + 52, y + 8, x + 328, y + 34, PANEL);
        frame(g, x + 52, y + 8, 276, 26, FRAME, 1);

        // Equipment panel + slot.
        panel(g, x + 14, y + 42, 92, 96);
        int sx = x + GgoWorkbenchMenu.EQUIP_X;
        int sy = y + GgoWorkbenchMenu.EQUIP_Y;
        g.fill(sx - 9, sy - 9, sx + 25, sy + 25, 0xD83A4452);
        frame(g, sx - 9, sy - 9, 34, 34, FRAME, 1);
        g.fill(sx - 5, sy - 5, sx + 21, sy + 21, SLOT_BG);

        // Attachment panel + five slots.
        panel(g, x + 114, y + 42, 252, 62);
        for (int i = 0; i < GunAttachmentItem.Slot.values().length; i++) {
            int ax = x + GgoWorkbenchMenu.ATTACH_X
                    + i * GgoWorkbenchMenu.ATTACH_DX;
            int ay = y + GgoWorkbenchMenu.ATTACH_Y;
            g.fill(ax - 5, ay - 5, ax + 21, ay + 21, SLOT_BG);
            frame(g, ax - 5, ay - 5, 26, 26, FRAME_DIM, 1);
        }

        // Enhance / repair buttons.
        ItemStack stack = menu.equipmentStack();
        boolean canEnhance = EquipmentData.canEnhance(stack)
                && EquipmentData.enhanceCost(stack) >= 0;
        boolean canRepair = EquipmentData.repairCost(stack) >= 0;
        button(g, x + BTN_X, y + BTN_Y, canEnhance);
        button(g, x + BTN_X + BTN_W + 16, y + BTN_Y, canRepair);

        // Inventory slot backdrops.
        for (int i = 6; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            g.fill(x + slot.x - 1, y + slot.y - 1,
                    x + slot.x + 17, y + slot.y + 17, SLOT_BG);
            frame(g, x + slot.x - 1, y + slot.y - 1, 18, 18,
                    FRAME_DIM, 1);
        }
    }

    private void button(GuiGraphics g, int x, int y, boolean enabled) {
        g.fill(x, y, x + BTN_W, y + BTN_H,
                enabled ? 0xD81E5C50 : 0xD82A2E36);
        frame(g, x, y, BTN_W, BTN_H, enabled ? FRAME : FRAME_DIM, 1);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ItemStack stack = menu.equipmentStack();
        drawCentered(g, "総督府 装備強化施設", imageWidth / 2, 11, TEXT);
        drawCentered(g, "GGO EQUIPMENT WORKBENCH", imageWidth / 2, 22,
                TEXT_DIM);

        drawCentered(g, "装備", 60, 47, TEXT_DIM);
        if (!stack.isEmpty()) {
            String name = stack.getHoverName().getString();
            if (font.width(name) > 84) {
                name = font.plainSubstrByWidth(name, 78) + "…";
            }
            drawCentered(g, name, 60, 92, TEXT);
            int level = EquipmentData.enhanceLevel(stack);
            drawCentered(g, "強化 +" + level + " / +"
                    + EquipmentData.MAX_ENHANCE, 60, 104,
                    level > 0 ? GOLD : TEXT_DIM);
            // Enhancement pips.
            for (int i = 0; i < EquipmentData.MAX_ENHANCE; i++) {
                int px = 60 - 35 + i * 7;
                g.fill(px, 118, px + 5, 121,
                        i < level ? GOLD : 0x664A3A14);
            }
            if (stack.isDamageableItem()) {
                drawCentered(g, "耐久 "
                        + (stack.getMaxDamage() - stack.getDamageValue())
                        + " / " + stack.getMaxDamage(), 60, 126, TEXT_DIM);
            }
        } else {
            drawCentered(g, "装備を置く", 60, 92, TEXT_DIM);
        }

        drawCentered(g, EquipmentData.isAttachableGun(stack)
                        ? "アタッチメント（付け替え自由）"
                        : "アタッチメント（銃を置くと付け替え可能）",
                240, 47, TEXT_DIM);
        for (GunAttachmentItem.Slot slot
                : GunAttachmentItem.Slot.values()) {
            int cx = GgoWorkbenchMenu.ATTACH_X
                    + slot.ordinal() * GgoWorkbenchMenu.ATTACH_DX + 8;
            drawCentered(g, slot.label, cx,
                    GgoWorkbenchMenu.ATTACH_Y + 24, TEXT_DIM);
        }

        int enhanceCost = EquipmentData.enhanceCost(stack);
        String enhanceLabel = !EquipmentData.canEnhance(stack)
                ? "[ 強化 ]"
                : enhanceCost < 0 ? "[ 最大強化 ]"
                : "[ 強化 +" + (EquipmentData.enhanceLevel(stack) + 1)
                        + " : " + enhanceCost + "クレジット ]";
        drawCentered(g, enhanceLabel, BTN_X + BTN_W / 2, BTN_Y + 6, TEXT);
        int repairCost = EquipmentData.repairCost(stack);
        drawCentered(g, repairCost < 0 ? "[ 修理 ]"
                        : "[ 修理 : " + repairCost + "クレジット ]",
                BTN_X + BTN_W + 16 + BTN_W / 2, BTN_Y + 6, TEXT);

        // Effect summary under the buttons.
        String effect = effectLine(stack);
        if (!effect.isEmpty()) {
            g.drawString(font, effect, BTN_X, BTN_Y + BTN_H + 8,
                    TEXT_DIM, false);
        }
        g.drawString(font, "アタッチメントは総督府アイテム商人で購入。"
                + "ステイシアの窓でも付け替え可能",
                BTN_X, BTN_Y + BTN_H + 20, TEXT_DIM, false);
    }

    private static String effectLine(ItemStack stack) {
        int level = EquipmentData.enhanceLevel(stack);
        if (stack.isEmpty()) {
            return "";
        }
        if (stack.getItem() instanceof GunItem gun
                && gun.gunClass() != GunItem.GunClass.LIGHTBLADE) {
            return "威力 " + String.format("%.1f", gun.gunDamage(stack))
                    + " / 弾倉 " + GunItem.magazineOf(stack)
                    + "/" + gun.magazineSize(stack)
                    + " / リロード " + gun.reloadTicks(stack) + "tick"
                    + (level > 0 ? "（強化+" + level + "反映済み）" : "");
        }
        if (level > 0) {
            return "強化+" + level + "：武器は威力+"
                    + (level * 4) + "%、防具は被ダメージ-"
                    + level + "%（1部位ごと）";
        }
        return "強化すると武器は威力、防具は被ダメージ軽減が上がる";
    }

    private void drawCentered(GuiGraphics g, String text, int cx, int y,
                              int color) {
        g.drawString(font, text, cx - font.width(text) / 2, y, color, false);
    }

    private void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, PANEL);
        frame(g, x, y, w, h, FRAME, 1);
        g.fill(x, y, x + 14, y + 3, FRAME);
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
        if (button == 0 && minecraft != null
                && minecraft.gameMode != null) {
            double rx = mouseX - leftPos;
            double ry = mouseY - topPos;
            if (ry >= BTN_Y && ry < BTN_Y + BTN_H) {
                if (rx >= BTN_X && rx < BTN_X + BTN_W) {
                    minecraft.gameMode.handleInventoryButtonClick(
                            menu.containerId,
                            GgoWorkbenchMenu.BUTTON_ENHANCE);
                    return true;
                }
                int repairX = BTN_X + BTN_W + 16;
                if (rx >= repairX && rx < repairX + BTN_W) {
                    minecraft.gameMode.handleInventoryButtonClick(
                            menu.containerId,
                            GgoWorkbenchMenu.BUTTON_REPAIR);
                    return true;
                }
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
