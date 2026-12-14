package com.example.saomod.ability;

import com.example.saomod.ModItems;
import com.example.saomod.ModSaopItems;
import com.example.saomod.WeaponCategories;
import com.example.saomod.item.GunItem;
import com.example.saomod.item.ReturningThrowingWeaponItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

/**
 * 二刀流 (fix13): dual wielding as a general concept, not just the
 * エリュシデータ + ダークリパルサー pair. Common code (no client classes):
 * the client uses it to route left-click entity attacks to the server,
 * the server uses it to validate and alternate hands.
 *
 * <p>"Sword-like" definition:
 * <ul>
 *   <li>Any {@link SwordItem} — concept swords, SAOP swords/rapiers/
 *       daggers/curved/katana/greatswords, ランベントライト, ラディアント・
 *       ライト, スウィープセイバー, and vanilla swords too.</li>
 *   <li>Light blades (GunItem LIGHTBLADE: ムラマサF9, ノサダN2) count as
 *       swords.</li>
 *   <li>雙翼刃 counts as a sword (fix14: one blade per item, the pair is
 *       one in each hand). While dual wielding it, right-click charge =
 *       its 武装完全支配術 instead of throwing; single 雙翼刃
 *       keeps right-click throw + X arts unchanged.</li>
 *   <li>スターバーストストリーム is ONLY for エリュシデータ +
 *       ダークリパルサー (either hand, fix16). Every other dual-wield
 *       pair keeps the main-hand weapon's normal 武装完全支配術 /
 *       ソードスキル on right-click charge; alternating normal attacks
 *       apply to all pairs.</li>
 *   <li>Excluded even though they share the sword class internally:
 *       霜麟鞭 (whip), SAOP axes/hammers/lances/flag/scythe (category
 *       check), and other returning throwing weapons （チャクラム/
 *       ブーメラン — right-click throw takes precedence).</li>
 *   <li>Guns, bows （熾焔弓/アニヒレート・レイ), consumable throwers and
 *       everything else never count.</li>
 * </ul>
 */
public final class DualWield {

    private DualWield() {}

    public static boolean isSwordLike(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof GunItem gun) {
            return gun.gunClass() == GunItem.GunClass.LIGHTBLADE;
        }
        if (stack.is(ModItems.TWIN_WING_BLADE.get())) {
            return true; // fix14: dual-wieldable sword (see class doc)
        }
        if (!(stack.getItem() instanceof SwordItem)
                || stack.getItem() instanceof ReturningThrowingWeaponItem) {
            return false;
        }
        if (stack.is(ModItems.FROST_SCALE_WHIP.get())) {
            return false; // whip, not a sword
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id != null) {
            String category = ModSaopItems.CATEGORY.get(id.getPath());
            if (category != null) {
                return switch (category) {
                    case "SWORD", "RAPIER", "DAGGER", "KNIFE", "CURVED",
                            "KATANA", "GREATSWORD" -> true;
                    default -> false; // AXE/HAMMER/LANCE/FLAG/SCYTHE/THROWING
                };
            }
        }
        return true;
    }

    /** Swords in both hands = dual wielding. fix273: a 大剣枠
     *  greatsword in either hand never dual-wields -- it cannot be
     *  held in the offhand at all, and in the main hand it disables
     *  the offhand, so alternating attacks never use the other
     *  hand's weapon. fix429: a main-hand-only weapon (An
     *  Incarnate of the Radius, one-handed sword category) likewise
     *  never dual-wields in either hand. */
    public static boolean isDualWielding(Player player) {
        return !WeaponCategories.isGreatsword(player.getMainHandItem())
                && !WeaponCategories.isGreatsword(player.getOffhandItem())
                && !WeaponCategories.isMainHandOnly(
                        player.getMainHandItem())
                && !WeaponCategories.isMainHandOnly(
                        player.getOffhandItem())
                && isSwordLike(player.getMainHandItem())
                && isSwordLike(player.getOffhandItem());
    }

    /** fix16: スターバーストストリーム pair — エリュシデータ in one
     *  hand and ダークリパルサー in the other (order does not matter).
     *  No other pair may use it. */
    public static boolean isStarburstPair(Player player) {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        return (main.is(ModSaopItems.ELUCIDATOR.get())
                        && off.is(ModSaopItems.DARK_REPULSER.get()))
                || (main.is(ModSaopItems.DARK_REPULSER.get())
                        && off.is(ModSaopItems.ELUCIDATOR.get()));
    }

    /**
     * Melee attack damage of one stack as if swung from either hand.
     * Vanilla only applies attribute modifiers for the main hand, so the
     * off-hand weapon's damage is computed from its own modifiers
     * (stored under the MAINHAND slot for swords) plus the player's
     * base 1.0. Light blades have no melee modifiers; their registered
     * gun damage is used instead. Enchantment bonus is added by caller.
     */
    public static float weaponDamage(ItemStack stack) {
        if (stack.getItem() instanceof GunItem gun
                && gun.gunClass() == GunItem.GunClass.LIGHTBLADE) {
            return gun.gunDamage();
        }
        return 1.0F + (float) modifierSum(stack, Attributes.ATTACK_DAMAGE);
    }

    /** Attack speed (hits/sec) of one stack; base 4.0 + its modifiers. */
    public static float weaponAttackSpeed(ItemStack stack) {
        if (stack.getItem() instanceof GunItem gun
                && gun.gunClass() == GunItem.GunClass.LIGHTBLADE) {
            return 2.0F; // placeholder, rapier-like
        }
        return Math.max(0.5F,
                4.0F + (float) modifierSum(stack, Attributes.ATTACK_SPEED));
    }

    private static double modifierSum(ItemStack stack, Attribute attribute) {
        double addition = 0.0;
        double multiplyBase = 0.0;
        double multiplyTotal = 1.0;
        for (AttributeModifier modifier : stack.getAttributeModifiers(
                EquipmentSlot.MAINHAND).get(attribute)) {
            switch (modifier.getOperation()) {
                case ADDITION -> addition += modifier.getAmount();
                case MULTIPLY_BASE -> multiplyBase += modifier.getAmount();
                case MULTIPLY_TOTAL -> multiplyTotal *= 1.0 + modifier.getAmount();
            }
        }
        // Base value is folded in by the callers (1.0 damage / 4.0 speed);
        // MULTIPLY_BASE is relative to that base, approximated here on the
        // addition part only (swords in this mod use ADDITION only).
        return (addition + addition * multiplyBase) * multiplyTotal;
    }
}
