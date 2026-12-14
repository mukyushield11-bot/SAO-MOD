package com.example.saomod.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * fix171: one GGO gun attachment. Every non-lightblade gun has the
 * same five attachment slots (optic / muzzle / underbarrel /
 * magazine / stock); attachments are swapped in the Customize
 * screen or at the 総督府 equipment workbench (both after the
 * Sinon unlock, fix269). The installed set lives in the gun
 * stack's NBT (see equipment/EquipmentData), so it survives death,
 * trading and storage with the gun itself.
 *
 * <p>fix376: the tooltip spells out the effect (numbers checked
 * against GunItem), which gun genres it fits, and which genres it
 * suits. Compatibility itself is unchanged: every attachment fits
 * every gun genre except the light blade
 * (EquipmentData.isAttachableGun), so "おすすめ" is advice, not a
 * restriction.
 */
public class GunAttachmentItem extends Item {

    public enum Slot {
        OPTIC("照準器"),
        MUZZLE("銃口"),
        UNDERBARREL("下部"),
        MAGAZINE("マガジン"),
        STOCK("ストック");

        public final String label;

        Slot(String label) {
            this.label = label;
        }
    }

    /** Genres every attachment fits (all but 光剣/LB). */
    public static final String COMPATIBLE_GENRES =
            "全ジャンル HG/SMG/AR/BR/SG/SR/AMR/LMG/GL（光剣×）";

    private final Slot slot;
    private final int price;
    private final String recommended;
    private final String[] effectLines;

    public GunAttachmentItem(Slot slot, int price, String recommended,
                             String... effectLines) {
        super(new Item.Properties().stacksTo(1));
        this.slot = slot;
        this.price = price;
        this.recommended = recommended;
        this.effectLines = effectLines;
    }

    public Slot slot() {
        return slot;
    }

    /** Placeholder credit price at the 総督府 item merchant. */
    public int price() {
        return price;
    }

    /** Genres this attachment suits (advice only, not a limit). */
    public String recommended() {
        return recommended;
    }

    public String[] effectLines() {
        return effectLines;
    }

    public String description() {
        return String.join(" / ", effectLines);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("アタッチメント / " + slot.label
                        + "スロット")
                .withStyle(ChatFormatting.AQUA));
        for (int i = 0; i < effectLines.length; i++) {
            tooltip.add(Component.literal(
                    (i == 0 ? "効果: " : "　　　") + effectLines[i]));
        }
        tooltip.add(Component.literal("対応: " + COMPATIBLE_GENRES)
                .withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.literal("おすすめ: " + recommended)
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal(
                "付け替え: カスタマイズ画面・総督府の強化施設"
                        + "（シノン解放後）")
                .withStyle(ChatFormatting.GRAY));
    }
}
