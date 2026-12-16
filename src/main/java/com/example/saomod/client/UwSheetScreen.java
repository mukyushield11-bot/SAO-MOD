package com.example.saomod.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** fix512: UW belongings sheet (E key, The Forest style).
 *  No inventory/menu concept in UW: items are laid out on a
 *  blue sheet, click one to take it in hand (hotbar swap).
 *  Centre white cloth is the crafting surface (crafting UI
 *  itself is a later stage -- placeholder label). */
public class UwSheetScreen extends Screen {
    private static final int COLS = 9;
    private static final int CELL = 22;

    public UwSheetScreen() {
        super(Component.literal("持ち物"));
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        addRenderableWidget(net.minecraft.client.gui.components.Button
                .builder(Component.literal("ログアウト"), b -> {
                    if (minecraft != null && minecraft.player != null) {
                        com.example.saomod.network.ModNetwork.CHANNEL
                                .sendToServer(new com.example.saomod.network
                                        .ModNetwork.DiveSelectPacket(
                                        com.example.saomod.progression
                                                .DiveManager.MODE_MEDICUBOID,
                                        minecraft.player.blockPosition(),
                                        com.example.saomod.progression
                                                .DiveManager.CHOICE_LOGOUT));
                        onClose();
                    }
                }).bounds(sheetX() + sheetW() - 92, sheetY() + 6, 84, 18)
                .build());
    }

    private int sheetW() { return COLS * CELL + 24; }
    private int sheetH() { return 5 * CELL + 70; }
    private int sheetX() { return (width - sheetW()) / 2; }
    private int sheetY() { return (height - sheetH()) / 2; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderBackground(g);
        int x = sheetX(), y = sheetY(), w = sheetW(), h = sheetH();
        g.fill(x, y, x + w, y + h, 0xE61B3A5C);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xE6244E7A);
        g.drawCenteredString(font, "持ち物", x + w / 2, y + 8, 0xFFFFFFFF);
        // Centre white crafting cloth (placeholder).
        int clothW = 72, clothH = 40;
        g.fill(x + (w - clothW) / 2, y + 22,
                x + (w + clothW) / 2, y + 22 + clothH, 0xFFF2EFE6);
        g.drawCenteredString(font, "クラフト", x + w / 2, y + 38, 0xFF555555);
        if (minecraft == null || minecraft.player == null) return;
        var inv = minecraft.player.getInventory();
        for (int i = 0; i < 36; i++) {
            int cx = x + 12 + (i % COLS) * CELL;
            int cy = y + 70 + (i / COLS) * CELL;
            boolean hotbar = i < 9;
            g.fill(cx, cy, cx + 20, cy + 20,
                    hotbar && inv.selected == i ? 0xFFC9A227 : 0x663A5F8A);
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty()) {
                g.renderItem(stack, cx + 2, cy + 2);
                g.renderItemDecorations(font, stack, cx + 2, cy + 2);
                if (mouseX >= cx && mouseX < cx + 20
                        && mouseY >= cy && mouseY < cy + 20) {
                    g.renderTooltip(font, stack, mouseX, mouseY);
                }
            }
        }
        g.drawCenteredString(font, "クリックで手に取る / Eで閉じる",
                x + w / 2, y + h - 14, 0xFFBFD4EA);
        super.render(g, mouseX, mouseY, pt);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (minecraft != null && minecraft.player != null) {
            var inv = minecraft.player.getInventory();
            for (int i = 0; i < 36; i++) {
                int cx = sheetX() + 12 + (i % COLS) * CELL;
                int cy = sheetY() + 70 + (i / COLS) * CELL;
                if (mouseX >= cx && mouseX < cx + 20
                        && mouseY >= cy && mouseY < cy + 20) {
                    if (i < 9) {
                        inv.selected = i;
                    } else {
                        ItemStack a = inv.getItem(i);
                        inv.setItem(i, inv.getItem(inv.selected));
                        inv.setItem(inv.selected, a);
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (minecraft != null
                && (minecraft.options.keyInventory.matches(keyCode, scanCode)
                        || keyCode == GLFW.GLFW_KEY_ESCAPE)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
