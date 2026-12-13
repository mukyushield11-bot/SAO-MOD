package com.example.saomod.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * fix171: one GGO gun attachment. Every non-lightblade gun has the
 * same five attachment slots (optic / muzzle / underbarrel /
 * magazine / stock); attachments are swapped in ステイシアの窓 or at
 * the 総督府 equipment workbench. The installed set lives in the gun
 * stack's NBT (see equipment/EquipmentData), so it survives death,
 * trading and storage with the gun itself.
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

    private final Slot slot;
    private final int price;
    private final String description;

    public GunAttachmentItem(Slot slot, int price, String description) {
        super(new Item.Properties().stacksTo(1));
        this.slot = slot;
        this.price = price;
        this.description = description;
    }

    public Slot slot() {
        return slot;
    }

    /** Placeholder credit price at the 総督府 item merchant. */
    public int price() {
        return price;
    }

    public String description() {
        return description;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("アタッチメント / " + slot.label));
        tooltip.add(Component.literal(description));
        tooltip.add(Component.literal(
                "ステイシアの窓か総督府の強化施設で付け替え"));
    }
}
