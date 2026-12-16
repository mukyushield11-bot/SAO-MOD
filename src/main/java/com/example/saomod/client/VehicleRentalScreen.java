package com.example.saomod.client;

import com.example.saomod.entity.VehicleEntity;
import com.example.saomod.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * fix496: 総督府レンタルターミナル screen. Three vehicle
 * cards (fee + deposit in クレジット) and a return button;
 * the server re-validates terminal / distance / credits /
 * one-rental rule in VehicleRental.
 */
public class VehicleRentalScreen extends Screen {

    private static final int TEAL = 0x12B5A5;
    private static final int TEAL_DARK = 0x0B7C72;
    private static final int CARD = 0xF2F7F7;
    private static final int INK = 0x2D3741;
    private static final int INK_DIM = 0x6B7680;

    private final BlockPos pos;
    private final int credits;

    public VehicleRentalScreen(BlockPos pos, int credits) {
        super(Component.literal("レンタルターミナル"));
        this.pos = pos;
        this.credits = credits;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int panelW() {
        return Math.min(width - 24, 560);
    }

    private int panelX() {
        return (width - panelW()) / 2;
    }

    private int cardW() {
        return (panelW() - 24) / 3;
    }

    private int cardY() {
        return 74;
    }

    private int cardH() {
        return 168;
    }

    private String[] lines(VehicleEntity.Kind kind) {
        return switch (kind) {
            case BUGGY -> new String[]{
                    "二人乗り（後席は",
                    "走行中も全銃OK）",
                    "最高 約16m/s",
                    "Space: ドリフト",
                    "悪路に強い・安定"};
            case BIKE -> new String[]{
                    "一人乗り",
                    "最高 約22m/s",
                    "Space: ウィリー加速",
                    "走行中はHG/SMGのみ",
                    "倒して曲がる"};
            case MECH_HORSE -> new String[]{
                    "一人乗り・最速",
                    "18→24→28m/s",
                    "Spaceをタイミングよく",
                    "押して跳躍を繋ぐ",
                    "ミスで速度ダウン＋熱"};
        };
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(g);
        g.fill(0, 0, width, height, 0xB0101818);
        int px = panelX();
        int pw = panelW();
        g.fill(px - 8, 14, px + pw + 8, height - 14, 0xF0E8EFEF);
        g.fill(px - 8, 14, px + pw + 8, 16, TEAL);
        g.drawString(font, "総督府 レンタルターミナル", px, 24,
                INK, false);
        String balance = "所持クレジット: " + credits;
        g.drawString(font, balance, px + pw - font.width(balance),
                24, TEAL_DARK, false);
        g.drawString(font,
                "料金＋保証金で借りる。端末のそばへ乗ってきて返却すると"
                        + "保証金が戻る（損傷分は差し引き）。時間制限なし。",
                px, 42, INK_DIM, false);

        VehicleEntity.Kind[] kinds = VehicleEntity.Kind.values();
        for (int i = 0; i < kinds.length; i++) {
            VehicleEntity.Kind kind = kinds[i];
            int cx = px + i * (cardW() + 12);
            int cy = cardY();
            boolean hover = mouseX >= cx && mouseX < cx + cardW()
                    && mouseY >= cy && mouseY < cy + cardH();
            int cost = kind.rentFee() + kind.deposit();
            boolean afford = credits >= cost;
            g.fill(cx, cy, cx + cardW(), cy + cardH(),
                    hover && afford ? 0xFFFFFFFF : CARD);
            g.fill(cx, cy, cx + cardW(), cy + 4,
                    afford ? TEAL : 0xB0B8BC);
            g.drawString(font, kind.label(), cx + 10, cy + 12,
                    INK, false);
            int ly = cy + 34;
            for (String line : lines(kind)) {
                g.drawString(font, line, cx + 10, ly, INK_DIM,
                        false);
                ly += 13;
            }
            g.drawString(font, "料金 " + kind.rentFee()
                    + " ＋ 保証金 " + kind.deposit(),
                    cx + 10, cy + cardH() - 34,
                    afford ? TEAL_DARK : 0xC0392B, false);
            g.drawString(font, afford ? "クリックで借りる"
                    : "クレジット不足（計" + cost + "）",
                    cx + 10, cy + cardH() - 18, INK, false);
        }

        int ry = cardY() + cardH() + 16;
        boolean returnHover = mouseX >= px && mouseX < px + pw
                && mouseY >= ry && mouseY < ry + 26;
        g.fill(px, ry, px + pw, ry + 26,
                returnHover ? 0xFFD9F2EF : CARD);
        String returnText = "返却する（借りた車両を端末のそばへ）";
        g.drawString(font, returnText,
                px + (pw - font.width(returnText)) / 2, ry + 8,
                INK, false);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY,
                                int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        int px = panelX();
        VehicleEntity.Kind[] kinds = VehicleEntity.Kind.values();
        for (int i = 0; i < kinds.length; i++) {
            int cx = px + i * (cardW() + 12);
            if (mouseX >= cx && mouseX < cx + cardW()
                    && mouseY >= cardY()
                    && mouseY < cardY() + cardH()) {
                ModNetwork.CHANNEL.sendToServer(
                        new ModNetwork.VehicleRentalPacket(
                                0, pos, i));
                return true;
            }
        }
        int ry = cardY() + cardH() + 16;
        if (mouseX >= px && mouseX < px + panelW()
                && mouseY >= ry && mouseY < ry + 26) {
            ModNetwork.CHANNEL.sendToServer(
                    new ModNetwork.VehicleRentalPacket(1, pos, 0));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
