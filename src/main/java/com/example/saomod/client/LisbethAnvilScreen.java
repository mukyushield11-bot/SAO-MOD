package com.example.saomod.client;

import com.example.saomod.menu.LisbethAnvilMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * fix131 リズベットの金床専用UI screen, drawn in code in the same
 * SAO-menu style as StaciaScreen (no texture). Layout follows the
 * user sketch: top row left material + right material = result,
 * hammer slot below the materials.
 */
public class LisbethAnvilScreen extends AbstractContainerScreen<LisbethAnvilMenu> {

    private static final int PANEL = 0xC80A1420;
    private static final int FRAME = 0xFF2EE6C8;
    private static final int SLOT_BG = 0x80333F4A;
    private static final int TEXT = 0xFFE8F4F2;
    private static final int WARN = 0xFFFFC46B;

    public LisbethAnvilScreen(LisbethAnvilMenu menu, Inventory inventory,
                              Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 186;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick,
                            int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, PANEL);
        g.fill(x, y, x + imageWidth, y + 2, FRAME);
        g.fill(x, y + imageHeight - 2, x + imageWidth, y + imageHeight, FRAME);
        g.fill(x, y, x + 2, y + imageHeight, FRAME);
        g.fill(x + imageWidth - 2, y, x + imageWidth, y + imageHeight, FRAME);
        g.fill(x + 8, y + 20, x + imageWidth - 8, y + 21, 0x662EE6C8);
        // Slot backdrops; result slot framed teal, hammer slot gold-ish
        // frame so the sketch's two areas read at a glance.
        for (var slot : menu.slots) {
            g.fill(x + slot.x - 1, y + slot.y - 1,
                    x + slot.x + 17, y + slot.y + 17, SLOT_BG);
        }
        frame(g, x + LisbethAnvilMenu.RESULT_X, y + LisbethAnvilMenu.TOP_Y, FRAME);
        frame(g, x + LisbethAnvilMenu.HAMMER_X, y + LisbethAnvilMenu.HAMMER_Y,
                0xFFFFC46B);
    }

    private static void frame(GuiGraphics g, int sx, int sy, int color) {
        g.fill(sx - 2, sy - 2, sx + 18, sy - 1, color);
        g.fill(sx - 2, sy + 17, sx + 18, sy + 18, color);
        g.fill(sx - 2, sy - 2, sx - 1, sy + 18, color);
        g.fill(sx + 17, sy - 2, sx + 18, sy + 18, color);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 8, FRAME, false);
        // Sketch operators: left + right = result.
        g.drawString(font, "+", LisbethAnvilMenu.LEFT_X + 22,
                LisbethAnvilMenu.TOP_Y + 4, TEXT, false);
        g.drawString(font, "=", LisbethAnvilMenu.RIGHT_X + 22,
                LisbethAnvilMenu.TOP_Y + 4, TEXT, false);
        g.drawString(font, Component.literal("ハンマー"),
                LisbethAnvilMenu.HAMMER_X + 22,
                LisbethAnvilMenu.HAMMER_Y + 4, WARN, false);
        Component status;
        if (menu.needsHammer()) {
            status = Component.literal("ハンマーを入れて加工");
        } else if (menu.hasRecipe()) {
            status = Component.literal("加工でハンマー耐久-1");
        } else {
            status = Component.literal("素材を2つ入れる");
        }
        g.drawString(font, status, LisbethAnvilMenu.HAMMER_X + 22,
                LisbethAnvilMenu.HAMMER_Y + 14,
                menu.needsHammer() ? WARN : 0xFF7FA8A0, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY,
                0xFFBFEFE6, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
