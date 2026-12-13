package com.example.saomod.client;

import com.example.saomod.menu.LisbethAnvilMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * fix131 リズベットの金床専用UI screen; fix135 puts it on the
 * リズベットの鍛冶屋 background image (LisbethUi, layout after
 * the user's reference mock): banner on top, craft panel lower
 * left (left material + right material = result, hammer slot
 * below), player inventory lower right. All slots/labels are
 * real UI over the image.
 */
public class LisbethAnvilScreen extends AbstractContainerScreen<LisbethAnvilMenu> {

    private static final int ACCENT = 0xFF2EE6C8;
    private static final int TEXT = 0xFFE8F4F2;
    private static final int WARN = 0xFFFFC46B;
    private static final int DIM = 0xFFBFEFE6;

    public LisbethAnvilScreen(LisbethAnvilMenu menu, Inventory inventory,
                              Component title) {
        super(menu, inventory, title);
        imageWidth = LisbethUi.WIDTH;
        imageHeight = LisbethUi.HEIGHT;
        inventoryLabelX = LisbethUi.INV_X;
        inventoryLabelY = 124;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick,
                            int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        LisbethUi.drawBackground(g, x, y, ACCENT);
        LisbethUi.panel(g, x + 12, y + 82, 144, 96);
        LisbethUi.inventoryPanel(g, x, y);
        for (var slot : menu.slots) {
            LisbethUi.slot(g, x + slot.x, y + slot.y);
        }
        LisbethUi.slotFrame(g, x + LisbethAnvilMenu.RESULT_X,
                y + LisbethAnvilMenu.TOP_Y, ACCENT);
        LisbethUi.slotFrame(g, x + LisbethAnvilMenu.HAMMER_X,
                y + LisbethAnvilMenu.HAMMER_Y, WARN);
        LisbethUi.drawBanner(g, font, x, y, title, ACCENT);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        // Sketch operators: left + right = result.
        g.drawString(font, "+", LisbethAnvilMenu.LEFT_X + 22,
                LisbethAnvilMenu.TOP_Y + 4, TEXT, true);
        g.drawString(font, "=", LisbethAnvilMenu.RIGHT_X + 22,
                LisbethAnvilMenu.TOP_Y + 4, TEXT, true);
        g.drawString(font, Component.literal("ハンマー"),
                LisbethAnvilMenu.HAMMER_X + 24,
                LisbethAnvilMenu.HAMMER_Y + 4, WARN, true);
        Component status;
        if (menu.needsHammer()) {
            status = Component.literal("ハンマーを入れて加工");
        } else if (menu.hasRecipe()) {
            status = Component.literal("加工でハンマー耐久-1");
        } else {
            status = Component.literal("素材を2つ入れる");
        }
        g.drawString(font, status, 20, 154,
                menu.needsHammer() ? WARN : DIM, true);
        g.drawString(font, playerInventoryTitle,
                inventoryLabelX, inventoryLabelY, DIM, true);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
