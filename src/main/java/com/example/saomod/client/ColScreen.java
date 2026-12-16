package com.example.saomod.client;

import com.example.saomod.ModItems;
import com.example.saomod.currency.ColManager;
import com.example.saomod.network.ModNetwork;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * fix490: Col wallet (SAO menu Profile &gt; Col) and the
 * 総督府・両替機 exchange screen. Wallet: balance, itemise into
 * a コル袋 (100 / 1,000 / 10,000 / 100,000 or a typed amount),
 * direct transfer to a player within 16m (with a confirm step),
 * and recent history. Exchange: 100コル = 1クレジット both
 * ways, no fee, remainder stays in the balance. All actions are
 * re-validated server-side in ColManager.
 */
public class ColScreen extends Screen {

    private static final int ORANGE = 0xE8A33D;
    private static final int PAPER = 0xFFFFFF;
    private static final int TEXT = 0x888888;
    private static final int DARK = 0x4A4A4A;
    private static final int GOLD = 0xB4780A;
    private static final int TEAL = 0x2DD4BF;
    private static final int TEAL_BG = 0x12222E;
    private static final int TEAL_PANEL = 0x1C2E3C;
    private static final int TEAL_INK = 0xD7F3EE;

    private record Btn(int x, int y, int w, int h, String label,
                       boolean active, Runnable action) {}

    private final boolean exchange;
    private final BlockPos machinePos;
    private final List<Btn> buttons = new ArrayList<>();

    private EditBox itemizeBox;
    private EditBox transferBox;
    private EditBox exchangeBox;
    private UUID transferTarget;
    private long confirmAmount;
    private boolean colToCredit = true;
    private long exchangeAmount = 10_000L;

    private ColScreen(boolean exchange, BlockPos machinePos) {
        super(Component.literal(exchange ? "総督府・両替機" : "コル"));
        this.exchange = exchange;
        this.machinePos = machinePos;
    }

    public static ColScreen wallet() {
        return new ColScreen(false, null);
    }

    public static ColScreen exchange(BlockPos pos) {
        return new ColScreen(true, pos);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int panelW() {
        return Math.min(400, width - 16);
    }

    private int panelH() {
        return Math.min(exchange ? 248 : 292, height - 16);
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
        if (exchange) {
            exchangeBox = amountBox(x + 24, y + 168, 150,
                    String.valueOf(exchangeAmount));
            addRenderableWidget(exchangeBox);
        } else {
            itemizeBox = amountBox(x + 24, y + 104, 110, "10000");
            transferBox = amountBox(x + 216, y + 134, 110, "10000");
            addRenderableWidget(itemizeBox);
            addRenderableWidget(transferBox);
        }
    }

    private EditBox amountBox(int x, int y, int w, String value) {
        EditBox box = new EditBox(font, x, y, w, 18,
                Component.literal("金額"));
        box.setMaxLength(12);
        box.setFilter(s -> s.chars().allMatch(Character::isDigit));
        box.setValue(value);
        return box;
    }

    private static long parse(EditBox box) {
        if (box == null) {
            return 0;
        }
        try {
            return Long.parseLong(box.getValue());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void send(ColManager.Action action, long amount,
                      UUID target) {
        ModNetwork.CHANNEL.sendToServer(new ModNetwork.ColActionPacket(
                action.ordinal(), amount, target, machinePos));
    }

    private int credits() {
        if (minecraft == null || minecraft.player == null) {
            return 0;
        }
        int total = 0;
        for (ItemStack stack
                : minecraft.player.getInventory().items) {
            if (stack.is(ModItems.CREDIT.get())) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private List<Player> nearbyPlayers() {
        List<Player> out = new ArrayList<>();
        if (minecraft == null || minecraft.player == null
                || minecraft.level == null) {
            return out;
        }
        for (Player p : minecraft.level.players()) {
            if (p != minecraft.player && p.isAlive()
                    && !p.isSpectator()
                    && minecraft.player.distanceToSqr(p) <= 256.0) {
                out.add(p);
            }
        }
        out.sort((a, b) -> Double.compare(
                minecraft.player.distanceToSqr(a),
                minecraft.player.distanceToSqr(b)));
        return out.size() > 3 ? out.subList(0, 3) : out;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(g);
        buttons.clear();
        if (exchange) {
            renderExchange(g, mouseX, mouseY);
        } else {
            renderWallet(g, mouseX, mouseY);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void button(GuiGraphics g, int mouseX, int mouseY,
                        int x, int y, int w, int h, String label,
                        boolean active, boolean dark,
                        Runnable action) {
        boolean hover = mouseX >= x && mouseX < x + w
                && mouseY >= y && mouseY < y + h;
        int fill = active ? (dark ? TEAL : ORANGE)
                : hover ? (dark ? 0x2A4456 : 0xF3E2C7)
                : (dark ? TEAL_PANEL : 0xF4F4F4);
        int ink = active ? (dark ? 0x08202A : 0xFFFFFF)
                : (dark ? TEAL_INK : TEXT);
        g.fill(x, y, x + w, y + h, 0xFF000000 | fill);
        g.drawCenteredString(font, label, x + w / 2, y + (h - 8) / 2,
                0xFF000000 | ink);
        buttons.add(new Btn(x, y, w, h, label, active, action));
    }

    private void coin(GuiGraphics g, int cx, int cy, int r) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1,
                    0xFFFACC15);
        }
        g.drawString(font, "C", cx - 3, cy - 4, 0xFF925A0A, false);
    }

    private void renderWallet(GuiGraphics g, int mouseX, int mouseY) {
        int x = panelX();
        int y = panelY();
        int w = panelW();
        g.fill(x + 3, y + 3, x + w + 3, y + panelH() + 3, 0x66000000);
        g.fill(x, y, x + w, y + panelH(), 0xF8FFFFFF);
        g.fill(x, y, x + w, y + 30, 0xFF000000 | ORANGE);
        coin(g, x + 18, y + 15, 8);
        g.drawString(font, "コル", x + 32, y + 11, 0xFFFFFFFF, false);
        String balance = ColClientState.format(
                ColClientState.balance()) + " コル";
        g.drawString(font, balance,
                x + w - 14 - font.width(balance), y + 11,
                0xFFFFFFFF, false);
        g.drawString(font, "所持残高（インベントリを圧迫しない）",
                x + 14, y + 38, 0xFF000000 | TEXT, false);

        // Itemise (left) / transfer (right).
        g.drawString(font, "コル袋にアイテム化", x + 14, y + 56,
                0xFF000000 | DARK, false);
        long[] denominations = {100, 1_000, 10_000, 100_000};
        for (int i = 0; i < denominations.length; i++) {
            long amount = denominations[i];
            button(g, mouseX, mouseY, x + 14 + i * 46, y + 70, 42, 18,
                    ColClientState.format(amount), false, false,
                    () -> send(ColManager.Action.ITEMIZE, amount, null));
        }
        button(g, mouseX, mouseY, x + 140, y + 104, 58, 18,
                "作る", true, false,
                () -> send(ColManager.Action.ITEMIZE,
                        parse(itemizeBox), null));
        g.drawString(font, "右クリックで残高へ戻せる",
                x + 14, y + 128, 0xFF000000 | TEXT, false);
        g.drawString(font, "手渡し・保管可（上限1,000万/袋）",
                x + 14, y + 140, 0xFF000000 | TEXT, false);

        g.drawString(font, "プレイヤーへ送る（16m以内）",
                x + 216, y + 56, 0xFF000000 | DARK, false);
        List<Player> nearby = nearbyPlayers();
        if (nearby.isEmpty()) {
            g.drawString(font, "近くにプレイヤーがいない",
                    x + 216, y + 72, 0xFF000000 | TEXT, false);
        }
        for (int i = 0; i < nearby.size(); i++) {
            Player p = nearby.get(i);
            int dist = (int) Math.round(
                    minecraft.player.distanceTo(p));
            button(g, mouseX, mouseY, x + 216, y + 70 + i * 20,
                    170, 18,
                    p.getGameProfile().getName() + "  " + dist + "m",
                    p.getUUID().equals(transferTarget), false,
                    () -> {
                        transferTarget = p.getUUID();
                        confirmAmount = 0;
                    });
        }
        int sendY = y + 172;
        if (confirmAmount > 0 && transferTarget != null) {
            g.drawString(font,
                    ColClientState.format(confirmAmount)
                            + "コル送る？",
                    x + 216, sendY - 14, 0xFF000000 | GOLD, false);
            button(g, mouseX, mouseY, x + 216, sendY, 82, 18,
                    "確認して送る", true, false, () -> {
                        send(ColManager.Action.TRANSFER,
                                confirmAmount, transferTarget);
                        confirmAmount = 0;
                    });
            button(g, mouseX, mouseY, x + 304, sendY, 82, 18,
                    "戻る", false, false,
                    () -> confirmAmount = 0);
        } else {
            button(g, mouseX, mouseY, x + 332, y + 134, 54, 18,
                    "送る", transferTarget != null, false, () -> {
                        long amount = parse(transferBox);
                        if (transferTarget != null && amount > 0) {
                            confirmAmount = amount;
                        }
                    });
            g.drawString(font, "手数料なし",
                    x + 216, y + 156, 0xFF000000 | TEXT, false);
        }

        // History.
        int hy = y + 204;
        g.fill(x + 14, hy - 6, x + w - 14, hy - 5, 0xFFDDDDDD);
        g.drawString(font, "履歴", x + 14, hy,
                0xFF000000 | DARK, false);
        List<String> history = ColClientState.history();
        if (history.isEmpty()) {
            g.drawString(font, "まだ履歴がない", x + 14, hy + 14,
                    0xFF000000 | TEXT, false);
        }
        for (int i = 0; i < Math.min(5, history.size()); i++) {
            g.drawString(font, history.get(i), x + 14,
                    hy + 14 + i * 12, 0xFF000000 | TEXT, false);
        }
        button(g, mouseX, mouseY, x + w - 74, y + panelH() - 30,
                60, 18, "閉じる", false, false, this::onClose);
    }

    private void renderExchange(GuiGraphics g, int mouseX,
                                int mouseY) {
        int x = panelX();
        int y = panelY();
        int w = panelW();
        g.fill(x + 3, y + 3, x + w + 3, y + panelH() + 3, 0x66000000);
        g.fill(x, y, x + w, y + panelH(), 0xFF000000 | TEAL_BG);
        g.fill(x, y, x + w, y + 2, 0xFF000000 | TEAL);
        g.drawString(font, "総督府・両替機", x + 14, y + 12,
                0xFF000000 | TEAL, false);
        button(g, mouseX, mouseY, x + w - 196, y + 8, 92, 18,
                "コル→クレジット", colToCredit, true,
                () -> setDirection(true));
        button(g, mouseX, mouseY, x + w - 100, y + 8, 92, 18,
                "クレジット→コル", !colToCredit, true,
                () -> setDirection(false));

        int cardW = (w - 40) / 2;
        g.fill(x + 14, y + 40, x + 14 + cardW, y + 86,
                0xFF000000 | TEAL_PANEL);
        coin(g, x + 36, y + 63, 10);
        g.drawString(font, "コル残高", x + 54, y + 48,
                0xFF9FC6D2, false);
        g.drawString(font,
                ColClientState.format(ColClientState.balance())
                        + " コル",
                x + 54, y + 64, 0xFFFFFFFF, false);
        int cx2 = x + 26 + cardW;
        g.fill(cx2, y + 40, cx2 + cardW, y + 86,
                0xFF000000 | TEAL_PANEL);
        if (minecraft != null) {
            g.renderItem(new ItemStack(ModItems.CREDIT.get()),
                    cx2 + 12, y + 55);
        }
        g.drawString(font, "所持クレジット", cx2 + 36, y + 48,
                0xFF9FC6D2, false);
        g.drawString(font, credits() + " 個", cx2 + 36, y + 64,
                0xFFFFFFFF, false);

        g.drawCenteredString(font, "100 コル  =  1 クレジット",
                x + w / 2, y + 96, 0xFFF5C55C);
        g.drawCenteredString(font,
                "手数料なし・端数は残高に残る・満杯分は変換しない",
                x + w / 2, y + 110, 0xFF9FC6D2);

        long[] adds = colToCredit
                ? new long[] {100, 1_000, 10_000}
                : new long[] {1, 10, 100};
        for (int i = 0; i < adds.length; i++) {
            long add = adds[i];
            button(g, mouseX, mouseY, x + 14 + i * 72, y + 128,
                    66, 20, "+" + ColClientState.format(add),
                    false, true, () -> setExchangeAmount(
                            parse(exchangeBox) + add));
        }
        button(g, mouseX, mouseY, x + 230, y + 128, 66, 20,
                "全部", false, true, () -> setExchangeAmount(
                        colToCredit
                                ? ColClientState.balance() / 100 * 100
                                : credits()));
        button(g, mouseX, mouseY, x + 302, y + 128, 84, 20,
                "クリア", false, true,
                () -> setExchangeAmount(0));

        long amount = parse(exchangeBox);
        String summary = colToCredit
                ? ColClientState.format(amount / 100 * 100)
                        + " コル → " + ColClientState.format(amount / 100)
                        + " クレジット"
                : ColClientState.format(amount) + " クレジット → "
                        + ColClientState.format(amount * 100)
                        + " コル";
        g.drawString(font, summary, x + 190, y + 172,
                0xFFF5C55C, false);
        button(g, mouseX, mouseY, x + w - 104, y + panelH() - 36,
                90, 22, "両替する", true, true, () -> send(
                        colToCredit
                                ? ColManager.Action
                                        .EXCHANGE_COL_TO_CREDIT
                                : ColManager.Action
                                        .EXCHANGE_CREDIT_TO_COL,
                        colToCredit ? amount / 100 : amount, null));
        button(g, mouseX, mouseY, x + 14, y + panelH() - 36,
                60, 22, "閉じる", false, true, this::onClose);
    }

    private void setDirection(boolean toCredit) {
        if (colToCredit == toCredit) {
            return;
        }
        colToCredit = toCredit;
        setExchangeAmount(toCredit ? 10_000L : 100L);
    }

    private void setExchangeAmount(long amount) {
        exchangeAmount = Math.max(0L, amount);
        if (exchangeBox != null) {
            exchangeBox.setValue(String.valueOf(exchangeAmount));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY,
                                int button) {
        if (button == 0) {
            for (Btn btn : buttons) {
                if (mouseX >= btn.x() && mouseX < btn.x() + btn.w()
                        && mouseY >= btn.y()
                        && mouseY < btn.y() + btn.h()) {
                    btn.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
