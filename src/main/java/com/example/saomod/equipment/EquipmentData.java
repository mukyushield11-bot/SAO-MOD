package com.example.saomod.equipment;

import com.example.saomod.ModSaopItems;
import com.example.saomod.SaoMod;
import com.example.saomod.WeaponCategories;
import com.example.saomod.item.GunAttachmentItem;
import com.example.saomod.item.GunItem;
import com.example.saomod.item.GunOptic;
import com.example.saomod.item.ReturningThrowingWeaponItem;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * fix171: per-stack equipment data stored in item NBT.
 *
 * <ul>
 *   <li>fix487: weapon plus level (+0..+100), raised at
 *       リズベットの鍛冶台 by consuming 強化結晶 (success is a
 *       roll, failure still eats the crystal). Attack power
 *       +1% per level (ModEvents). 神器 and guns (light blades
 *       excepted) can never be enhanced; an old + value left on
 *       them (or on armour / shields) reads as 0 everywhere.</li>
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
    /** fix487: plus level cap (+100 = attack x2.0). */
    public static final int MAX_ENHANCE = 100;

    /** Weapon categories that take a plus level (fix487):
     *  ユニーク / SAO / 素材武器. HAMMER (鍛冶道具) / SHIELD /
     *  FLAG are deliberately absent. */
    private static final Set<String> ENHANCEABLE_CATEGORIES = Set.of(
            "SWORD", "GREATSWORD", "RAPIER", "DAGGER", "KNIFE",
            "CURVED", "KATANA", "AXE", "LANCE", "SCYTHE",
            "THROWING");

    private EquipmentData() {
    }

    // ------------------------------------------------------------ enhance

    /**
     * fix487: may this stack carry a plus level at all?
     * 神器14種 (both bows included) and guns never can; light
     * blades are melee weapons and can. Returning throwing
     * weapons can, consumable throwing weapons cannot (they
     * stack, so a per-stack plus value would be shared).
     */
    public static boolean canEnhance(ItemStack stack) {
        if (stack.isEmpty()
                || stack.getItem() instanceof GunAttachmentItem
                || WeaponCategories.isShinki(stack)) {
            return false;
        }
        if (stack.getItem() instanceof GunItem gun) {
            return gun.gunClass() == GunItem.GunClass.LIGHTBLADE;
        }
        if (WeaponCategories.isUniqueItem(stack)) {
            return true;
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(
                stack.getItem());
        if (id == null || !SaoMod.MOD_ID.equals(id.getNamespace())
                || "object_eraser_tool".equals(id.getPath())) {
            return false;
        }
        String category = ModSaopItems.CATEGORY.get(id.getPath());
        if (category == null
                || !ENHANCEABLE_CATEGORIES.contains(category)) {
            return false;
        }
        return !"THROWING".equals(category)
                || stack.getItem() instanceof ReturningThrowingWeaponItem;
    }

    /** Plus level 0..100. Ineligible stacks (神器 / guns /
     *  armour / shields with a leftover old + value) read 0, so
     *  the old fix171 bonus is fully invalidated for them. */
    public static int enhanceLevel(ItemStack stack) {
        if (stack.isEmpty() || !stack.hasTag()
                || !canEnhance(stack)) {
            return 0;
        }
        return Math.max(0, Math.min(MAX_ENHANCE,
                stack.getTag().getInt(TAG_ENHANCE)));
    }

    public static void setEnhanceLevel(ItemStack stack, int level) {
        stack.getOrCreateTag().putInt(TAG_ENHANCE,
                Math.max(0, Math.min(MAX_ENHANCE, level)));
    }

    /** Attack multiplier from the plus level: +1% per level. */
    public static float damageMultiplier(ItemStack stack) {
        return 1.0F + 0.01F * enhanceLevel(stack);
    }

    /**
     * fix487 success chance in percent for raising {@code level}
     * to level+1 (user-chosen C curve, deliberately harsh):
     * +0-10:70 / +10-30:60 / +30-50:50 / +50-70:40 /
     * +70-85:30 / +85-95:20 / +95-100:10. The 鍛冶 normal
     * skill adds +2% per rank (always on, no buff needed),
     * capped at 95%. No pity: a failure never raises the next
     * chance, and the crystal is consumed either way.
     */
    public static int successChancePercent(int level,
                                           int smithingRank) {
        if (level >= MAX_ENHANCE) {
            return 0;
        }
        int base = level < 10 ? 70
                : level < 30 ? 60
                : level < 50 ? 50
                : level < 70 ? 40
                : level < 85 ? 30
                : level < 95 ? 20 : 10;
        return Math.min(95, base + 2 * Math.max(0, smithingRank));
    }

    /** Name colour by plus tier: +30 水色 / +60 紫 / +85 金 /
     *  +100 虹 (the rainbow is per-character, see withPlusName). */
    public static ChatFormatting plusColor(int level) {
        if (level >= 85) {
            return ChatFormatting.GOLD;
        }
        if (level >= 60) {
            return ChatFormatting.LIGHT_PURPLE;
        }
        if (level >= 30) {
            return ChatFormatting.AQUA;
        }
        return ChatFormatting.WHITE;
    }

    private static final ChatFormatting[] RAINBOW = {
            ChatFormatting.RED, ChatFormatting.GOLD,
            ChatFormatting.YELLOW, ChatFormatting.GREEN,
            ChatFormatting.AQUA, ChatFormatting.BLUE,
            ChatFormatting.LIGHT_PURPLE};

    /** "エリュシデータ +37" -- base name plus the coloured
     *  plus suffix (unchanged at +0 / for ineligible stacks). */
    public static Component withPlusName(ItemStack stack,
                                         Component base) {
        int level = enhanceLevel(stack);
        if (level <= 0) {
            return base;
        }
        MutableComponent name = base.copy();
        if (level >= MAX_ENHANCE) {
            String suffix = " +" + level;
            for (int i = 0; i < suffix.length(); i++) {
                name.append(Component.literal(
                                suffix.substring(i, i + 1))
                        .withStyle(RAINBOW[i % RAINBOW.length],
                                ChatFormatting.BOLD));
            }
            return name;
        }
        return name.append(Component.literal(" +" + level)
                .withStyle(plusColor(level)));
    }

    /** Tooltip line for an enhanced weapon, or null at +0. */
    @Nullable
    public static Component plusTooltipLine(ItemStack stack) {
        int level = enhanceLevel(stack);
        if (level <= 0) {
            return null;
        }
        return Component.literal("強化 +" + level + " / +"
                        + MAX_ENHANCE + "（攻撃力 +" + level + "%）")
                .withStyle(plusColor(level));
    }

    // Gun shots must not inherit the plus multiplier of a light
    // blade held in the main hand (光剣+ピストル combo): GunItem
    // marks the shooter for the synchronous hurt() call and
    // ModEvents skips the multiplier while marked.
    private static final Set<UUID> PLUS_SUPPRESSED = new HashSet<>();

    public static void suppressPlus(UUID playerId, boolean suppress) {
        if (suppress) {
            PLUS_SUPPRESSED.add(playerId);
        } else {
            PLUS_SUPPRESSED.remove(playerId);
        }
    }

    public static boolean isPlusSuppressed(UUID playerId) {
        return PLUS_SUPPRESSED.contains(playerId);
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

    /** fix476: Ultima Ratio Hécate II always carries the full
     *  fixed attachment set and it can never be removed or
     *  swapped (user spec). The set is virtual: attachment() /
     *  hasAttachment() report it whatever the stack NBT says, so
     *  every acquisition route (drop / shop / Solus transform /
     *  an old stack from before fix476) is fitted, and
     *  setAttachment() refuses to change it. */
    public static boolean isHecateII(ItemStack stack) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(
                stack.getItem());
        return id != null && SaoMod.MOD_ID.equals(id.getNamespace())
                && "hecate_ii".equals(id.getPath());
    }

    /** fix476: Hécate II's fixed set, one per slot (strongest
     *  build from the approved preview): 4-10x digital threat
     *  optic / compensator / bipod / extended magazine /
     *  tactical stock. */
    private static String hecateFixedId(GunAttachmentItem.Slot slot) {
        return switch (slot) {
            case OPTIC -> GunOptic.DIGITAL_THREAT_SNIPER_SCOPE.id();
            case MUZZLE -> "compensator";
            case UNDERBARREL -> "bipod";
            case MAGAZINE -> "extended_magazine";
            case STOCK -> "tactical_stock";
        };
    }

    /** fix476: pre-fix476 fitted optic ids read as the nearest
     *  new optic that fits this gun, so an old SR with a
     *  variable_scope keeps a sniper scope and an old AR with one
     *  gets the AOG instead of losing its sight. */
    @Nullable
    static GunOptic legacyOptic(String id, GunItem.GunClass gunClass) {
        return switch (id) {
            case "red_dot_sight" -> GunOptic.HCOG_CLASSIC;
            case "variable_scope" -> switch (gunClass) {
                case SNIPER, ANTIMATERIEL ->
                        GunOptic.VARIABLE_SNIPER_SCOPE;
                case ASSAULT_RIFLE, BATTLE_RIFLE, LMG ->
                        GunOptic.VARIABLE_AOG;
                default -> GunOptic.VARIABLE_HOLO_SIGHT;
            };
            default -> null;
        };
    }

    private static GunAttachmentItem attachmentById(String id) {
        Item item = ForgeRegistries.ITEMS.getValue(
                new ResourceLocation(SaoMod.MOD_ID, id));
        return item instanceof GunAttachmentItem attachment
                ? attachment : null;
    }

    @Nullable
    public static GunAttachmentItem attachment(ItemStack gun,
                                               GunAttachmentItem.Slot slot) {
        if (!isAttachableGun(gun)) {
            return null;
        }
        if (isHecateII(gun)) {
            return attachmentById(hecateFixedId(slot));
        }
        if (!gun.hasTag()) {
            return null;
        }
        CompoundTag tag = gun.getTag().getCompound(TAG_ATTACHMENTS);
        String id = tag.getString(slot.name());
        if (id.isEmpty()) {
            return null;
        }
        GunItem.GunClass gunClass =
                ((GunItem) gun.getItem()).gunClass();
        GunOptic legacy = slot == GunAttachmentItem.Slot.OPTIC
                ? legacyOptic(id, gunClass) : null;
        if (legacy != null) {
            // Comes back out as the new item (no loss, no dupe:
            // the slot view is this same read).
            return attachmentById(legacy.id());
        }
        GunAttachmentItem attachment = attachmentById(id);
        if (attachment == null || attachment.slot() != slot) {
            return null;
        }
        // fix476: an optic that does not fit this gun class (can
        // only exist via commands / old data) does not count.
        if (attachment.optic() != null
                && !attachment.optic().fits(gunClass)) {
            return null;
        }
        return attachment;
    }

    public static boolean hasAttachment(ItemStack gun, String id) {
        if (!isAttachableGun(gun)) {
            return false;
        }
        if (isHecateII(gun)) {
            for (GunAttachmentItem.Slot slot
                    : GunAttachmentItem.Slot.values()) {
                if (id.equals(hecateFixedId(slot))) {
                    return true;
                }
            }
            return false;
        }
        if (!gun.hasTag()) {
            return false;
        }
        CompoundTag tag = gun.getTag().getCompound(TAG_ATTACHMENTS);
        for (GunAttachmentItem.Slot slot : GunAttachmentItem.Slot.values()) {
            if (id.equals(tag.getString(slot.name()))) {
                return true;
            }
        }
        // fix476: a legacy fitted optic counts as its new
        // equivalent for effect checks.
        GunAttachmentItem optic = attachment(gun,
                GunAttachmentItem.Slot.OPTIC);
        return optic != null && optic.optic() != null
                && id.equals(optic.optic().id());
    }

    /** fix476: may this attachment go on this gun? Optics have
     *  per-class compatibility; Hécate II takes nothing (fixed
     *  set); everything else fits every non-lightblade gun. */
    public static boolean canAttach(ItemStack gun, Item item) {
        if (!isAttachableGun(gun) || isHecateII(gun)
                || !(item instanceof GunAttachmentItem attachment)) {
            return false;
        }
        return attachment.optic() == null
                || attachment.optic().fits(
                        ((GunItem) gun.getItem()).gunClass());
    }

    /** fix476: the fitted optic, or null = iron sights (the
     *  default for every gun). */
    @Nullable
    public static GunOptic optic(ItemStack gun) {
        GunAttachmentItem attachment = attachment(gun,
                GunAttachmentItem.Slot.OPTIC);
        return attachment == null ? null : attachment.optic();
    }

    /** Install (item != null) or remove (item == null) one slot.
     *  fix476: Hécate II's fixed set and incompatible optics are
     *  refused here too, so no menu path can bypass them. */
    public static void setAttachment(ItemStack gun,
                                     GunAttachmentItem.Slot slot,
                                     @Nullable Item item) {
        if (!isAttachableGun(gun) || isHecateII(gun)) {
            return;
        }
        if (item != null && !canAttach(gun, item)) {
            return;
        }
        CompoundTag root = gun.getOrCreateTag();
        CompoundTag tag = root.getCompound(TAG_ATTACHMENTS);
        if (item instanceof GunAttachmentItem attachment
                && attachment.slot() == slot) {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
            if (id != null) {
                // fix476: store the new optic id even when a
                // legacy item was put in.
                tag.putString(slot.name(), attachment.optic() != null
                        ? attachment.optic().id() : id.getPath());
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
