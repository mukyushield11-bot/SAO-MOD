package com.example.saomod.client;

import com.example.saomod.ModItems;
import com.example.saomod.entity.GgoMerchantEntity;
import com.example.saomod.item.GunItem;
import com.example.saomod.network.ModNetwork;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * fix348: お手伝いロボットの武器購入画面. The user supplied a
 * reference image of a gun shop wall -- a grid of pale cards, each
 * with a gun silhouette, a teal information box and small coloured
 * markers -- so talking to the robot opens this card wall instead
 * of the vanilla merchant screen (counter merchants keep vanilla).
 * Click a card to buy with クレジット; the server re-validates
 * robot / distance / price (GgoMerchantEntity.buyWeapon).
 */
public class RobotShopScreen extends Screen {

    private static final int TEAL = 0x12B5A5;
    private static final int TEAL_DARK = 0x0B7C72;
    private static final int TEAL_PALE = 0xD9F2EF;
    private static final int CARD = 0xF2F7F7;
    private static final int CARD_DIM = 0xD8DEDE;
    private static final int INK = 0x2D3741;
    private static final int INK_DIM = 0x6B7680;
    private static final int RED = 0xE0483E;
    private static final int WALL = 0xE8EFEF;

    private static final int CARD_H = 66;
    private static final int GAP = 6;

    private final int entityId;
    private final List<GgoMerchantEntity.WeaponOffer> catalog =
            GgoMerchantEntity.weaponCatalog();
    /** Category filter: null = 全部. */
    private GunItem.GunClass filter;
    private int scrollRow;
    private int flashIndex = -1;
    private long flashAt;
    private boolean closed;

    public RobotShopScreen(int entityId) {
        super(Component.literal("お手伝いロボット"));
        this.entityId = entityId;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private List<Integer> visible() {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < catalog.size(); i++) {
            if (filter == null
                    || (catalog.get(i).item() instanceof GunItem gun
                            && gun.gunClass() == filter)) {
                out.add(i);
            }
        }
        return out;
    }

    private int cols() {
        return Math.max(3, Math.min(5, width / 150));
    }

    private int panelW() {
        return Math.min(width - 24, cols() * 148);
    }

    private int panelX() {
        return (width - panelW()) / 2;
    }

    private int gridY() {
        return 58;
    }

    private int rowsVisible() {
        return Math.max(2, (height - gridY() - 34) / (CARD_H + GAP));
    }

    private int credits() {
        if (minecraft == null || minecraft.player == null) {
            return 0;
        }
        int total = 0;
        for (ItemStack stack : minecraft.player.getInventory().items) {
            if (stack.is(ModItems.CREDIT.get())) {
                total += stack.getCount();
            }
        }
        return total;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(g);
        g.fill(0, 0, width, height, 0xB0101818);
        int px = panelX();
        int pw = panelW();
        // The shop wall.
        g.fill(px - 8, 14, px + pw + 8, height - 14, 0xF0E8EFEF);
        g.fill(px - 8, 14, px + pw + 8, 16, TEAL);
        g.drawString(font, "お手伝いロボット  武器購入", px, 22,
                INK, false);
        String balance = "所持クレジット: " + credits();
        g.drawString(font, balance,
                px + pw - font.width(balance), 22, TEAL_DARK, false);

        // Category chips.
        int chipX = px;
        chipX = drawChip(g, chipX, 36, "全部", filter == null,
                mouseX, mouseY);
        for (GunItem.GunClass cls : GunItem.GunClass.values()) {
            chipX = drawChip(g, chipX, 36, chipLabel(cls),
                    filter == cls, mouseX, mouseY);
            if (chipX > px + pw - 40) {
                break;
            }
        }

        List<Integer> vis = visible();
        int cols = cols();
        int cardW = (pw - GAP * (cols - 1)) / cols;
        int maxScroll = Math.max(0,
                (vis.size() + cols - 1) / cols - rowsVisible());
        scrollRow = Math.max(0, Math.min(scrollRow, maxScroll));
        int credits = credits();
        for (int slot = 0; slot < vis.size(); slot++) {
            int row = slot / cols - scrollRow;
            if (row < 0 || row >= rowsVisible()) {
                continue;
            }
            int index = vis.get(slot);
            int x = px + (slot % cols) * (cardW + GAP);
            int y = gridY() + row * (CARD_H + GAP);
            drawCard(g, catalog.get(index), index, x, y, cardW,
                    credits, mouseX, mouseY);
        }

        String hint = "クリックで購入 / ホイールでスクロール / ESCで閉じる"
                + (maxScroll > 0
                        ? "  (" + (scrollRow + 1) + "/"
                                + (maxScroll + 1) + ")" : "");
        g.drawString(font, hint, px, height - 26, INK_DIM, false);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private static String chipLabel(GunItem.GunClass cls) {
        return cls == GunItem.GunClass.LIGHTBLADE
                ? "光剣" : cls.shortLabel();
    }

    private int drawChip(GuiGraphics g, int x, int y, String label,
                         boolean active, int mouseX, int mouseY) {
        int w = font.width(label) + 10;
        boolean hover = mouseX >= x && mouseX < x + w
                && mouseY >= y && mouseY < y + 14;
        g.fill(x, y, x + w, y + 14,
                active ? TEAL : hover ? TEAL_PALE : 0xFFFFFFFF);
        g.drawString(font, label, x + 5, y + 3,
                active ? 0xFFFFFF : INK, false);
        return x + w + 4;
    }

    private void drawCard(GuiGraphics g,
                          GgoMerchantEntity.WeaponOffer offer,
                          int index, int x, int y, int w,
                          int credits, int mouseX, int mouseY) {
        boolean hover = mouseX >= x && mouseX < x + w
                && mouseY >= y && mouseY < y + CARD_H;
        boolean afford = credits >= offer.price()
                || (minecraft != null && minecraft.player != null
                        && minecraft.player.isCreative());
        boolean flash = index == flashIndex
                && System.currentTimeMillis() - flashAt < 350;
        g.fill(x, y, x + w, y + CARD_H,
                flash ? TEAL_PALE : afford ? CARD : CARD_DIM);
        g.fill(x, y, x + w, y + 2, TEAL);
        if (hover) {
            g.fill(x, y, x + w, y + 2, TEAL_DARK);
            g.fill(x, y + CARD_H - 2, x + w, y + CARD_H, TEAL);
            g.fill(x, y, x + 2, y + CARD_H, TEAL);
            g.fill(x + w - 2, y, x + w, y + CARD_H, TEAL);
        }
        ItemStack stack = new ItemStack(offer.item());
        String name = stack.getHoverName().getString();
        if (font.width(name) > w - 26) {
            name = font.plainSubstrByWidth(name, w - 32) + "…";
        }
        g.drawString(font, name, x + 5, y + 5, INK, false);
        // Small coloured markers, top-right (reference image).
        g.fill(x + w - 16, y + 6, x + w - 12, y + 10, RED);
        g.fill(x + w - 10, y + 6, x + w - 6, y + 10, TEAL);

        // Gun silhouette area: the item icon, large and centred.
        g.pose().pushPose();
        g.pose().translate(x + w / 2.0F, y + 28, 100);
        float scale = Math.min(2.4F, (w - 24) / 16.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.renderItem(stack, -8, -8);
        g.pose().popPose();
        if (!afford) {
            g.fill(x, y + 14, x + w, y + CARD_H - 16, 0x55FFFFFF);
        }

        // Teal information box, bottom-left (reference image).
        // Short category tag so it never overlaps the price.
        String category = offer.item() instanceof GunItem gun
                ? gun.gunClass().name().equals("LIGHTBLADE")
                        ? "光剣" : gun.categoryLabel()
                : "対物ライフル";
        if (font.width(category) > w / 2) {
            category = offer.item() instanceof GunItem gun
                    ? gun.gunClass().shortLabel() : "AMR";
        }
        int boxW = Math.min(w - 8, font.width(category) + 12);
        g.fill(x + 4, y + CARD_H - 26, x + 4 + boxW,
                y + CARD_H - 12, TEAL);
        g.drawString(font, category, x + 9, y + CARD_H - 23,
                0xFFFFFF, false);
        String price = offer.price() + " クレジット";
        g.drawString(font, price, x + w - font.width(price) - 5,
                y + CARD_H - 23, afford ? TEAL_DARK : RED, false);

        // Segmented stat bar along the bottom edge.
        float damage = offer.item() instanceof GunItem gun
                ? gun.gunDamage() : 26.0F;
        int segments = 10;
        int filled = Math.max(1, Math.min(segments,
                Math.round(damage / 3.0F)));
        int segW = (w - 8) / segments;
        int[] colors = {0xE0483E, 0xF08A3C, 0xF5C542, 0x9BD45A,
                0x12B5A5};
        for (int i = 0; i < segments; i++) {
            int sx = x + 4 + i * segW;
            g.fill(sx, y + CARD_H - 8, sx + segW - 1,
                    y + CARD_H - 4,
                    i < filled ? colors[i * colors.length / segments]
                            : 0xC9D4D4);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY,
                                int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        int px = panelX();
        // Chips.
        int chipX = px;
        int allW = font.width("全部") + 10;
        if (mouseY >= 36 && mouseY < 50) {
            if (mouseX >= chipX && mouseX < chipX + allW) {
                filter = null;
                scrollRow = 0;
                return true;
            }
            chipX += allW + 4;
            for (GunItem.GunClass cls : GunItem.GunClass.values()) {
                int w = font.width(chipLabel(cls)) + 10;
                if (mouseX >= chipX && mouseX < chipX + w) {
                    filter = cls;
                    scrollRow = 0;
                    return true;
                }
                chipX += w + 4;
                if (chipX > px + panelW() - 40) {
                    break;
                }
            }
        }
        List<Integer> vis = visible();
        int cols = cols();
        int cardW = (panelW() - GAP * (cols - 1)) / cols;
        for (int slot = 0; slot < vis.size(); slot++) {
            int row = slot / cols - scrollRow;
            if (row < 0 || row >= rowsVisible()) {
                continue;
            }
            int x = px + (slot % cols) * (cardW + GAP);
            int y = gridY() + row * (CARD_H + GAP);
            if (mouseX >= x && mouseX < x + cardW
                    && mouseY >= y && mouseY < y + CARD_H) {
                int index = vis.get(slot);
                flashIndex = index;
                flashAt = System.currentTimeMillis();
                ModNetwork.CHANNEL.sendToServer(
                        new ModNetwork.RobotBuyPacket(entityId, index));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY,
                                 double delta) {
        scrollRow += delta < 0 ? 1 : -1;
        if (scrollRow < 0) {
            scrollRow = 0;
        }
        return true;
    }

    @Override
    public void onClose() {
        if (!closed) {
            closed = true;
            // Release the robot so it wanders / serves others again.
            ModNetwork.CHANNEL.sendToServer(
                    new ModNetwork.RobotBuyPacket(entityId, -1));
        }
        super.onClose();
    }
}
