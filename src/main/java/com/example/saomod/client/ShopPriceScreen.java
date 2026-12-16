package com.example.saomod.client;

import com.example.saomod.currency.ColManager;
import com.example.saomod.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * fix492: price setting (owner, コル袋 in hand + right-click a
 * display) and purchase confirmation (buyer right-clicks a
 * priced display in an open shop). Shows the market estimate
 * so the owner can see whether the price is cheap / fair /
 * expensive -- NPC customers buy bargains fast and barely
 * touch overpriced stock. The server re-validates on submit.
 */
public class ShopPriceScreen extends Screen {

    private final BlockPos pos;
    private final int slot;
    private final boolean buyMode;
    private final String itemName;
    private final long price;
    private final long market;
    private final long balance;
    private final String shopName;
    private EditBox priceBox;

    public ShopPriceScreen(BlockPos pos, int slot, int mode,
                           String itemName, long price, long market,
                           long balance, String shopName) {
        super(Component.literal(mode == 1 ? "購入確認" : "値付け"));
        this.pos = pos;
        this.slot = slot;
        this.buyMode = mode == 1;
        this.itemName = itemName;
        this.price = price;
        this.market = market;
        this.balance = balance;
        this.shopName = shopName;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int panelW() {
        return Math.min(340, width - 16);
    }

    private int panelH() {
        return 190;
    }

    private int panelX() {
        return (width - panelW()) / 2;
    }

    private int panelY() {
        return (height - panelH()) / 2;
    }

    @Override
    protected void init() {
        super.init();
        int x = panelX();
        int y = panelY();
        if (!buyMode) {
            priceBox = new EditBox(font, x + 24, y + 104, 160, 18,
                    Component.literal("価格"));
            priceBox.setMaxLength(12);
            priceBox.setFilter(s -> s.chars()
                    .allMatch(Character::isDigit));
            priceBox.setValue(String.valueOf(
                    price > 0 ? price : market));
            addRenderableWidget(priceBox);
            addRenderableWidget(Button.builder(
                    Component.literal("相場で値付け"),
                    b -> priceBox.setValue(String.valueOf(market)))
                    .bounds(x + 196, y + 104, 110, 18).build());
            addRenderableWidget(Button.builder(
                    Component.literal("値付けする"),
                    b -> {
                        long value = parse();
                        ModNetwork.CHANNEL.sendToServer(
                                new ModNetwork.ShopActionPacket(
                                        2, pos, slot, value,
                                        new int[6], "", false));
                        onClose();
                    }).bounds(x + 24, y + 140, 140, 20).build());
            addRenderableWidget(Button.builder(
                    Component.literal("販売をやめる"),
                    b -> {
                        ModNetwork.CHANNEL.sendToServer(
                                new ModNetwork.ShopActionPacket(
                                        2, pos, slot, 0L,
                                        new int[6], "", false));
                        onClose();
                    }).bounds(x + 176, y + 140, 130, 20).build());
        } else {
            boolean canAfford = balance >= price;
            Button buy = Button.builder(
                    Component.literal(canAfford
                            ? ColManager.format(price)
                                    + "コルで買う"
                            : "コルが足りない"),
                    b -> {
                        ModNetwork.CHANNEL.sendToServer(
                                new ModNetwork.ShopActionPacket(
                                        3, pos, slot, price,
                                        new int[6], itemName, false));
                        onClose();
                    }).bounds(x + 24, y + 140, 160, 20).build();
            buy.active = canAfford;
            addRenderableWidget(buy);
            addRenderableWidget(Button.builder(
                    Component.literal("戻る"), b -> onClose())
                    .bounds(x + 196, y + 140, 110, 20).build());
        }
    }

    private long parse() {
        try {
            return Long.parseLong(priceBox.getValue());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private String verdict(long value) {
        if (value <= 0) {
            return "販売対象外";
        }
        double ratio = (double) value / Math.max(1L, market);
        if (ratio <= 0.7) {
            return "安い（すぐ売れやすい）";
        }
        if (ratio <= 1.1) {
            return "適正";
        }
        if (ratio <= 1.5) {
            return "高い（売れにくい）";
        }
        return "かなり高い（ほぼ売れない）";
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(graphics);
        int x = panelX();
        int y = panelY();
        int w = panelW();
        graphics.fill(x, y, x + w, y + panelH(), 0xE61C2E3C);
        graphics.fill(x, y, x + w, y + 24, 0xFF12222E);
        graphics.drawString(font,
                buyMode ? "購入確認"
                        + (shopName.isEmpty() ? ""
                                : "「" + shopName + "」")
                        : "値付け",
                x + 12, y + 8, 0xFFD7F3EE);
        graphics.drawString(font, itemName, x + 24, y + 36,
                0xFFFFFFFF);
        graphics.drawString(font,
                "相場目安: " + ColManager.format(market) + "コル",
                x + 24, y + 56, 0xFF67E8F0);
        if (buyMode) {
            graphics.drawString(font,
                    "価格: " + ColManager.format(price) + "コル（"
                            + verdict(price) + "）",
                    x + 24, y + 76, 0xFFF5C55C);
            graphics.drawString(font,
                    "残高: " + ColManager.format(balance) + "コル",
                    x + 24, y + 96, 0xFFD7F3EE);
        } else {
            long value = parse();
            graphics.drawString(font,
                    "現在の価格: " + (price > 0
                            ? ColManager.format(price) + "コル"
                            : "未設定"),
                    x + 24, y + 76, 0xFFD7F3EE);
            graphics.drawString(font,
                    "判定: " + verdict(value),
                    x + 24, y + 128 - 4, 0xFFF5C55C);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }
}
