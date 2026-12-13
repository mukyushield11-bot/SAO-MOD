package com.example.saomod.client;

import com.example.saomod.menu.LisbethFurnaceMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * fix133 リズベットの炉 screen, code-drawn in the same SAO-menu
 * style as the anvil screen (no texture): item slot + fuel slot on
 * the left, melt buttons, material output slots on the right, and
 * a preview of what the item melts into.
 */
public class LisbethFurnaceScreen
        extends AbstractContainerScreen<LisbethFurnaceMenu> {

    private static final int PANEL = 0xC80A1420;
    private static final int FRAME = 0xFFFF9A3C;
    private static final int SLOT_BG = 0x80333F4A;
    private static final int TEXT = 0xFFE8F4F2;
    private static final int WARN = 0xFFFFC46B;
    private static final int DIM = 0xFF7FA8A0;

    private Button meltOne;
    private Button meltAll;

    public LisbethFurnaceScreen(LisbethFurnaceMenu menu, Inventory inventory,
                                Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 196;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        meltOne = addRenderableWidget(Button.builder(
                        Component.literal("溶かす"),
                        b -> sendButton(LisbethFurnaceMenu.BUTTON_MELT_ONE))
                .bounds(leftPos + 50, topPos + 28, 36, 18).build());
        meltAll = addRenderableWidget(Button.builder(
                        Component.literal("全部"),
                        b -> sendButton(LisbethFurnaceMenu.BUTTON_MELT_ALL))
                .bounds(leftPos + 50, topPos + 50, 36, 18).build());
    }

    private void sendButton(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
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
        g.fill(x + 8, y + 20, x + imageWidth - 8, y + 21, 0x66FF9A3C);
        for (var slot : menu.slots) {
            g.fill(x + slot.x - 1, y + slot.y - 1,
                    x + slot.x + 17, y + slot.y + 17, SLOT_BG);
        }
        // Input slot orange frame, fuel slot dark red frame.
        frame(g, x + LisbethFurnaceMenu.INPUT_X,
                y + LisbethFurnaceMenu.INPUT_Y, FRAME);
        frame(g, x + LisbethFurnaceMenu.FUEL_X,
                y + LisbethFurnaceMenu.FUEL_Y, 0xFFB0402A);
        boolean active = minecraft != null && minecraft.player != null
                && menu.canMelt(minecraft.player);
        if (meltOne != null) {
            meltOne.active = active;
        }
        if (meltAll != null) {
            meltAll.active = active
                    && menu.inputStack().getCount() > 1;
        }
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
        g.drawString(font, Component.literal("燃料"),
                LisbethFurnaceMenu.FUEL_X + 20,
                LisbethFurnaceMenu.FUEL_Y + 4, WARN, false);
        g.drawString(font, Component.literal("素材"),
                LisbethFurnaceMenu.OUTPUT_X,
                LisbethFurnaceMenu.OUTPUT_Y - 11, TEXT, false);
        // Preview of what the input melts into.
        int textY = 74;
        if (menu.inputStack().isEmpty()) {
            g.drawString(font, Component.literal("溶かすアイテムを入れる"),
                    8, textY, DIM, false);
        } else {
            List<ItemStack> yields = menu.yields(1);
            if (yields.isEmpty()) {
                g.drawString(font,
                        Component.literal("これは溶かせない"),
                        8, textY, WARN, false);
            } else {
                StringBuilder line = new StringBuilder("→ ");
                for (int i = 0; i < yields.size(); i++) {
                    if (i > 0) {
                        line.append(" / ");
                    }
                    ItemStack stack = yields.get(i);
                    line.append(stack.getHoverName().getString())
                            .append("×").append(stack.getCount());
                }
                String text = line.toString();
                if (font.width(text) > imageWidth - 16) {
                    text = font.plainSubstrByWidth(text,
                            imageWidth - 28) + "…";
                }
                g.drawString(font, text, 8, textY, TEXT, false);
                boolean needsFuel = minecraft != null
                        && minecraft.player != null
                        && !menu.hasFuel(minecraft.player);
                g.drawString(font, Component.literal(needsFuel
                                ? "石炭・木炭を燃料に入れる"
                                : "耐久が減ってると還元も減る"),
                        8, textY + 11, needsFuel ? WARN : DIM, false);
            }
        }
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY,
                0xFFBFEFE6, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
