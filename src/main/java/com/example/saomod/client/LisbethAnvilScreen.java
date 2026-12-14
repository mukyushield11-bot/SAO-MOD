package com.example.saomod.client;

import com.example.saomod.menu.LisbethAnvilMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * fix131 リズベットの鍛冶台専用UI screen; fix135 puts it on the
 * リズベットの鍛冶屋 background image (LisbethUi, layout after
 * the user's reference mock): banner on top, craft panel lower
 * left (left item + right material = result preview), player
 * inventory lower right. All slots/labels are real UI over the
 * image.
 *
 * <p>fix342: the hammer slot is gone. What is put in the two
 * slots stays on the anvil and is drawn on top of it; the craft
 * is the hammer right-click forging motion in the world (3
 * strikes), so the result slot is a preview only.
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
        LisbethUi.drawBanner(g, font, x, y, title, ACCENT);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        // Sketch operators: left + right = result.
        g.drawString(font, "+", LisbethAnvilMenu.LEFT_X + 22,
                LisbethAnvilMenu.TOP_Y + 4, TEXT, true);
        g.drawString(font, "=", LisbethAnvilMenu.RIGHT_X + 22,
                LisbethAnvilMenu.TOP_Y + 4, TEXT, true);
        // fix342: no hammer slot -- guidance for the in-world
        // forging motion instead.
        g.drawString(font, Component.literal("SAO武器クラフトはこの鍛冶台で"),
                20, 122, DIM, true);
        g.drawString(font, Component.literal("スニーク+右クリックで回収"),
                20, 134, DIM, true);
        Component status;
        if (menu.isForging()) {
            status = Component.literal("作成中…");
        } else if (menu.hasRecipe() && !menu.canForge()) {
            // fix372: 鍛冶（制作）スキル不足。結果プレビューは
            // 見えるが、叩いても加工できない。
            status = Component.literal("鍛冶スキル不足");
        } else if (menu.hasRecipe()) {
            status = Component.literal("閉じてハンマーで右クリック");
        } else {
            status = Component.literal("アイテムと素材を置く");
        }
        g.drawString(font, status, 20, 154,
                menu.hasRecipe() && !menu.isForging() ? WARN : DIM, true);
        if (menu.hasRecipe() && !menu.isForging()) {
            // fix372: 必要段階と現在の段階（マスタースミスは
            // すべて使用可能なので現在表示がそのまま出る）。
            g.drawString(font, Component.literal(
                    "必要：" + menu.requiredStageName()
                            + "（現在：" + menu.currentStageName() + "）"),
                    20, 166, menu.canForge() ? DIM : WARN, true);
        }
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
