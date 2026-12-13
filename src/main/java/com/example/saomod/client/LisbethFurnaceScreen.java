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
 * fix133 リズベットの炉 screen; fix135 puts it on the
 * リズベットの鍛冶屋 background image (LisbethUi, layout after
 * the user's reference mock): banner on top, craft panel lower
 * left (item slot + fuel slot, melt buttons, material output
 * slots, melt preview), player inventory lower right. All
 * slots/buttons/labels are real UI over the image.
 */
public class LisbethFurnaceScreen
        extends AbstractContainerScreen<LisbethFurnaceMenu> {

    private static final int ACCENT = 0xFFFF9A3C;
    private static final int TEXT = 0xFFE8F4F2;
    private static final int WARN = 0xFFFFC46B;
    private static final int DIM = 0xFFBFEFE6;

    private Button meltOne;
    private Button meltAll;

    public LisbethFurnaceScreen(LisbethFurnaceMenu menu, Inventory inventory,
                                Component title) {
        super(menu, inventory, title);
        imageWidth = LisbethUi.WIDTH;
        imageHeight = LisbethUi.HEIGHT;
        inventoryLabelX = LisbethUi.INV_X;
        inventoryLabelY = 124;
    }

    @Override
    protected void init() {
        super.init();
        meltOne = addRenderableWidget(Button.builder(
                        Component.literal("溶かす"),
                        b -> sendButton(LisbethFurnaceMenu.BUTTON_MELT_ONE))
                .bounds(leftPos + 46, topPos + 92, 42, 18).build());
        meltAll = addRenderableWidget(Button.builder(
                        Component.literal("全部"),
                        b -> sendButton(LisbethFurnaceMenu.BUTTON_MELT_ALL))
                .bounds(leftPos + 46, topPos + 116, 42, 18).build());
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
        LisbethUi.drawBackground(g, x, y, ACCENT);
        LisbethUi.panel(g, x + 12, y + 82, 148, 96);
        LisbethUi.inventoryPanel(g, x, y);
        for (var slot : menu.slots) {
            LisbethUi.slot(g, x + slot.x, y + slot.y);
        }
        // Input slot orange frame, fuel slot dark red frame.
        LisbethUi.slotFrame(g, x + LisbethFurnaceMenu.INPUT_X,
                y + LisbethFurnaceMenu.INPUT_Y, ACCENT);
        LisbethUi.slotFrame(g, x + LisbethFurnaceMenu.FUEL_X,
                y + LisbethFurnaceMenu.FUEL_Y, 0xFFB0402A);
        LisbethUi.drawBanner(g, font, x, y, title, ACCENT);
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

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, Component.literal("燃料"),
                LisbethFurnaceMenu.FUEL_X,
                LisbethFurnaceMenu.FUEL_Y - 11, WARN, true);
        g.drawString(font, Component.literal("素材"),
                LisbethFurnaceMenu.OUTPUT_X,
                LisbethFurnaceMenu.OUTPUT_Y - 11, TEXT, true);
        // Preview of what the input melts into.
        int textY = 156;
        if (menu.inputStack().isEmpty()) {
            g.drawString(font, Component.literal("溶かすアイテムを入れる"),
                    20, textY, DIM, true);
        } else {
            List<ItemStack> yields = menu.yields(1);
            if (yields.isEmpty()) {
                g.drawString(font,
                        Component.literal("これは溶かせない"),
                        20, textY, WARN, true);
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
                if (font.width(text) > 132) {
                    text = font.plainSubstrByWidth(text, 120) + "…";
                }
                g.drawString(font, text, 20, textY, TEXT, true);
                boolean needsFuel = minecraft != null
                        && minecraft.player != null
                        && !menu.hasFuel(minecraft.player);
                g.drawString(font, Component.literal(needsFuel
                                ? "石炭・木炭を燃料に入れる"
                                : "耐久が減ってると還元も減る"),
                        20, textY + 11, needsFuel ? WARN : DIM, true);
            }
        }
        g.drawString(font, playerInventoryTitle,
                inventoryLabelX, inventoryLabelY, DIM, true);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
