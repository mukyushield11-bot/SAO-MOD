package com.example.saomod.item;

import com.example.saomod.WeaponCategories;
import com.example.saomod.equipment.EquipmentData;
import com.example.saomod.ability.DualWield;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * Returning throwing weapon that is still a normal sword in melee
 * （チャクラム / ブーメラン / 雙翼刃）: hold right-click to charge like a
 * trident, release to throw, it pierces and homes back to the owner.
 * See {@link ThrowingWeaponItem} for the shared rules.
 */
public class ReturningThrowingWeaponItem extends SwordItem
        implements ThrowingWeaponItem, ChargeAbilityItem {

    private final ThrowStats stats;

    public ReturningThrowingWeaponItem(Tier tier, int damage, float attackSpeed,
                                       Properties properties, ThrowStats stats) {
        super(tier, damage, attackSpeed, properties);
        this.stats = stats;
    }

    @Override
    public ThrowStats throwStats() {
        return stats;
    }

    @Override
    public Item asItem() {
        return this;
    }

    /** fix14: 雙翼刃 in a dual-wield pair charges its 武装完全支配術
     *  on right-click instead of throwing (fix16: not スターバースト) (one blade per hand = the pair).
     *  Single 雙翼刃 (off-hand not a sword) throws as before; X arts are
     *  unchanged either way. チャクラム/ブーメラン always throw. */
    private boolean dualWieldCharge(Player player, InteractionHand hand) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(this);
        return hand == InteractionHand.MAIN_HAND
                && id != null && "twin_wing_blade".equals(id.getPath())
                && DualWield.isDualWielding(player);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player,
                                                  InteractionHand hand) {
        if (dualWieldCharge(player, hand)) {
            return chargeUse(level, player, hand);
        }
        return throwUse(level, player, hand);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (entity instanceof Player player
                && dualWieldCharge(player, player.getUsedItemHand())) {
            chargeReleaseUsing(stack, level, entity, timeLeft);
            return;
        }
        throwReleaseUsing(stack, level, entity, timeLeft, getUseDuration(stack));
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack,
                          int remainingTicks) {
        if (entity instanceof Player player
                && dualWieldCharge(player, player.getUsedItemHand())) {
            chargeOnUseTick(level, entity, stack, remainingTicks);
        }
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return throwUseAnimation();
    }

    /** fix487: plus suffix in the name (雙翼刃 is 神器 and
     *  reads plus 0, so its name never changes). */
    @Override
    public Component getName(ItemStack stack) {
        return EquipmentData.withPlusName(stack, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        Component plus = EquipmentData.plusTooltipLine(stack);
        if (plus != null) {
            tooltip.add(plus);
        }
        // fix134: gold ユニークアイテム line (ヴァリアブル・シックル).
        if (WeaponCategories.isUniqueItem(stack)) {
            tooltip.add(WeaponCategories.uniqueItemLine());
        }
    }

    /** Charge pose while dual wielding 雙翼刃 is handled by the bow-pose
     *  charge input; the spear pose still reads fine, so keep one anim. */
}
