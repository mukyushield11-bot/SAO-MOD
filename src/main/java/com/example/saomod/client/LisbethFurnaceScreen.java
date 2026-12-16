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

    // fix489: vanilla grey panel, dark text; pink only for
    // the リズベット variant.
    private static final int TEXT = 0xFF404040;
    private static final int WARN = 0xFF9A5A00;
    private static final int DIM = 0xFF606060;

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
        boolean pink = menu.isLisbethVariant();
        meltOne = addRenderableWidget(new LisbethUi.ForgeButton(
                leftPos + 46, topPos + 92, 42, 18,
                Component.literal("溶かす"),
                b -> sendButton(LisbethFurnaceMenu.BUTTON_MELT_ONE),
                pink));
        meltAll = addRenderableWidget(new LisbethUi.ForgeButton(
                leftPos + 46, topPos + 116, 42, 18,
                Component.literal("全部"),
                b -> sendButton(LisbethFurnaceMenu.BUTTON_MELT_ALL),
                pink));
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
        boolean pink = menu.isLisbethVariant();
        LisbethUi.drawBackground(g, x, y, pink);
        LisbethUi.panel(g, x + 12, y + 82, 148, 96);
        LisbethUi.inventoryPanel(g, x, y);
        for (var slot : menu.slots) {
            LisbethUi.slot(g, x + slot.x, y + slot.y);
        }
        if (pink) {
            LisbethUi.slotFrame(g, x + LisbethFurnaceMenu.INPUT_X,
                    y + LisbethFurnaceMenu.INPUT_Y, LisbethUi.PINK);
        }
        // Vanilla furnace flame between input and fuel slots.
        int fx = x + LisbethFurnaceMenu.INPUT_X + 4;
        int fy = y + LisbethFurnaceMenu.INPUT_Y + 18;
        g.fill(fx + 3, fy, fx + 6, fy + 3, 0xFFFFC83C);
        g.fill(fx + 1, fy + 3, fx + 8, fy + 6, 0xFFFF8A1E);
        g.fill(fx, fy + 6, fx + 9, fy + 8, 0xFFE85A10);
        LisbethUi.drawTitle(g, font, x, y, title, pink);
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
        // Below the fuel slot: above it is the flame (fix489).
        g.drawString(font, Component.literal("燃料"),
                LisbethFurnaceMenu.FUEL_X,
                LisbethFurnaceMenu.FUEL_Y + 19, WARN, false);
        g.drawString(font, Component.literal("素材"),
                LisbethFurnaceMenu.OUTPUT_X,
                LisbethFurnaceMenu.OUTPUT_Y - 11, TEXT, false);
        // Preview of what the input melts into.
        int textY = 156;
        if (menu.inputStack().isEmpty()) {
            g.drawString(font, Component.literal("溶かすアイテムを入れる"),
                    20, textY, DIM, false);
        } else {
            List<ItemStack> yields = menu.yields(1);
            if (yields.isEmpty()) {
                g.drawString(font,
                        Component.literal("これは溶かせない"),
                        20, textY, WARN, false);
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
                g.drawString(font, text, 20, textY, TEXT, false);
                boolean needsFuel = minecraft != null
                        && minecraft.player != null
                        && !menu.hasFuel(minecraft.player);
                g.drawString(font, Component.literal(needsFuel
                                ? "石炭・木炭を燃料に入れる"
                                : "耐久が減ってると還元も減る"),
                        20, textY + 11, needsFuel ? WARN : DIM, false);
            }
        }
        g.drawString(font, playerInventoryTitle,
                inventoryLabelX, inventoryLabelY, DIM, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
