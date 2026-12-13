package com.example.saomod.equipment;

import com.example.saomod.SaoMod;
import com.example.saomod.WeaponCategories;
import com.example.saomod.item.GunAttachmentItem;
import com.example.saomod.item.GunItem;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * fix171: per-stack equipment data stored in item NBT.
 *
 * <ul>
 *   <li>Enhancement level (+0..+10), raised at the 総督府 equipment
 *       workbench for credits. Guns gain damage / accuracy / reload /
 *       recoil bonuses (GunItem); other weapons gain damage and
 *       armour gains damage reduction (ModEvents).</li>
 *   <li>Installed gun attachments, one per slot, swapped in
 *       ステイシアの窓 or at the workbench. The attachment item itself
 *       is consumed into the gun while installed and comes back out
 *       when removed -- the menu slots are only a view of this NBT
 *       (menu/AttachmentSlots), never a second copy.</li>
 * </ul>
 * All numbers are placeholders.
 */
public final class EquipmentData {

    public static final String TAG_ENHANCE = "saomod_enhance_level";
    public static final String TAG_ATTACHMENTS = "saomod_attachments";
    public static final int MAX_ENHANCE = 10;

    private EquipmentData() {
    }

    // ------------------------------------------------------------ enhance

    public static int enhanceLevel(ItemStack stack) {
        if (stack.isEmpty() || !stack.hasTag()) {
            return 0;
        }
        return Math.max(0, Math.min(MAX_ENHANCE,
                stack.getTag().getInt(TAG_ENHANCE)));
    }

    public static void setEnhanceLevel(ItemStack stack, int level) {
        stack.getOrCreateTag().putInt(TAG_ENHANCE,
                Math.max(0, Math.min(MAX_ENHANCE, level)));
    }

    /** Equipment that can be enhanced at the workbench: anything
     *  damageable (weapons / armour / tools / guns / shields), plus
     *  the unbreakable 神器・ユニーク weapons. Attachments, credits
     *  and materials are excluded. */
    public static boolean canEnhance(ItemStack stack) {
        if (stack.isEmpty()
                || stack.getItem() instanceof GunAttachmentItem) {
            return false;
        }
        return stack.isDamageableItem()
                || WeaponCategories.isUniqueItem(stack)
                || WeaponCategories.isShinkiNoGlow(stack)
                || stack.getItem() instanceof GunItem;
    }

    /** Credit cost of the next enhancement level (placeholder). */
    public static int enhanceCost(ItemStack stack) {
        int level = enhanceLevel(stack);
        return level >= MAX_ENHANCE ? -1 : 10 * (level + 1);
    }

    /** Credit cost of a full repair at the workbench (placeholder). */
    public static int repairCost(ItemStack stack) {
        if (!stack.isDamageableItem() || stack.getDamageValue() <= 0) {
            return -1;
        }
        float frac = (float) stack.getDamageValue() / stack.getMaxDamage();
        return Math.max(1, Math.round(frac * 24.0F));
    }

    // --------------------------------------------------------- attachments

    /** True for guns that take attachments (all GGO guns + ヘカートⅡ;
     *  light blades are melee weapons and take none). */
    public static boolean isAttachableGun(ItemStack stack) {
        return stack.getItem() instanceof GunItem gun
                && gun.gunClass() != GunItem.GunClass.LIGHTBLADE;
    }

    @Nullable
    public static GunAttachmentItem attachment(ItemStack gun,
                                               GunAttachmentItem.Slot slot) {
        if (!isAttachableGun(gun) || !gun.hasTag()) {
            return null;
        }
        CompoundTag tag = gun.getTag().getCompound(TAG_ATTACHMENTS);
        String id = tag.getString(slot.name());
        if (id.isEmpty()) {
            return null;
        }
        Item item = ForgeRegistries.ITEMS.getValue(
                new ResourceLocation(SaoMod.MOD_ID, id));
        return item instanceof GunAttachmentItem attachment
                && attachment.slot() == slot ? attachment : null;
    }

    public static boolean hasAttachment(ItemStack gun, String id) {
        if (!isAttachableGun(gun) || !gun.hasTag()) {
            return false;
        }
        CompoundTag tag = gun.getTag().getCompound(TAG_ATTACHMENTS);
        for (GunAttachmentItem.Slot slot : GunAttachmentItem.Slot.values()) {
            if (id.equals(tag.getString(slot.name()))) {
                return true;
            }
        }
        return false;
    }

    /** Install (item != null) or remove (item == null) one slot. */
    public static void setAttachment(ItemStack gun,
                                     GunAttachmentItem.Slot slot,
                                     @Nullable Item item) {
        if (!isAttachableGun(gun)) {
            return;
        }
        CompoundTag root = gun.getOrCreateTag();
        CompoundTag tag = root.getCompound(TAG_ATTACHMENTS);
        if (item instanceof GunAttachmentItem attachment
                && attachment.slot() == slot) {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
            if (id != null) {
                tag.putString(slot.name(), id.getPath());
            }
        } else {
            tag.remove(slot.name());
        }
        if (tag.isEmpty()) {
            root.remove(TAG_ATTACHMENTS);
        } else {
            root.put(TAG_ATTACHMENTS, tag);
        }
    }

    /** Installed attachments in slot order (empty slots skipped). */
    public static List<GunAttachmentItem> attachments(ItemStack gun) {
        List<GunAttachmentItem> list = new ArrayList<>();
        for (GunAttachmentItem.Slot slot : GunAttachmentItem.Slot.values()) {
            GunAttachmentItem attachment = attachment(gun, slot);
            if (attachment != null) {
                list.add(attachment);
            }
        }
        return list;
    }
}
