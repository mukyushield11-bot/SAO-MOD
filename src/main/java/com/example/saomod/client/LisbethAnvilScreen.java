package com.example.saomod.client;

import com.example.saomod.menu.LisbethAnvilMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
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

    // fix487: 強化×1 / ×10 buttons under the craft slots.
    private Button enhanceOnce;
    private Button enhanceTen;

    @Override
    protected void init() {
        super.init();
        enhanceOnce = addRenderableWidget(Button.builder(
                        Component.literal("強化×1"),
                        button -> clickEnhance(0))
                .bounds(leftPos + 20, topPos + 144, 62, 16)
                .build());
        enhanceTen = addRenderableWidget(Button.builder(
                        Component.literal("強化×10"),
                        button -> clickEnhance(1))
                .bounds(leftPos + 88, topPos + 144, 62, 16)
                .build());
        updateEnhanceButtons();
    }

    private void clickEnhance(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(
                    menu.containerId, id);
        }
    }

    private void updateEnhanceButtons() {
        boolean ready = menu.enhanceState()
                        == LisbethAnvilMenu.EnhanceState.READY
                && !menu.isForging() && menu.hasHammer();
        if (enhanceOnce != null) {
            enhanceOnce.active = ready;
        }
        if (enhanceTen != null) {
            enhanceTen.active = ready;
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateEnhanceButtons();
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
        // fix487: enhancement info takes the guidance line when
        // a crystal pair is on the anvil.
        if (menu.enhanceState()
                == LisbethAnvilMenu.EnhanceState.READY) {
            g.drawString(font, Component.literal(
                    "+" + menu.enhanceLevel() + " → 成功率"
                            + menu.enhanceChancePercent() + "%"
                            + (menu.smithingRank() > 0
                                    ? "（鍛冶+" + menu.smithingRank()
                                            * 2 + "%込み）"
                                    : "")),
                    20, 134, WARN, true);
        } else if (menu.hasRecipe() && !menu.isForging()) {
            g.drawString(font, Component.literal(
                    "必要：" + menu.requiredStageName()
                            + "（現在：" + menu.currentStageName() + "）"),
                    20, 134, menu.canForge() ? DIM : WARN, true);
        } else {
            g.drawString(font,
                    Component.literal("スニーク+右クリックで回収"),
                    20, 134, DIM, true);
        }
        Component status;
        if (menu.isForging()) {
            status = Component.literal("作成中…");
        } else if (menu.enhanceState()
                == LisbethAnvilMenu.EnhanceState.READY) {
            status = Component.literal(menu.hasHammer()
                    ? "失敗でも結晶は消える"
                    : "ハンマーを持って強化");
        } else if (menu.enhanceState()
                == LisbethAnvilMenu.EnhanceState.FORBIDDEN) {
            status = Component.literal("神器／銃は強化できない");
        } else if (menu.enhanceState()
                == LisbethAnvilMenu.EnhanceState.MAXED) {
            status = Component.literal("すでに+100（上限）");
        } else if (menu.enhanceState()
                == LisbethAnvilMenu.EnhanceState.INELIGIBLE) {
            status = Component.literal("このアイテムは強化できない");
        } else if (menu.hasRecipe() && !menu.canForge()) {
            // fix372: 鍛冶（制作）スキル不足。結果プレビューは
            // 見えるが、叩いても加工できない。
            status = Component.literal("鍛冶スキル不足");
        } else if (menu.hasRecipe()) {
            status = Component.literal("閉じてハンマーで右クリック");
        } else {
            status = Component.literal("アイテムと素材を置く");
        }
        g.drawString(font, status, 20, 166,
                (menu.hasRecipe() || menu.enhanceState()
                        == LisbethAnvilMenu.EnhanceState.READY)
                        && !menu.isForging() ? WARN : DIM, true);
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
