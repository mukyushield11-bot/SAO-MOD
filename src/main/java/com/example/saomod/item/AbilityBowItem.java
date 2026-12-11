package com.example.saomod.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * Bow-shaped concept weapon （熾焔弓 / アニヒレート・レイ）: right-click hold
 * charges 武装完全支配術 instead of shooting arrows (the old bow behaviour
 * was a phase-1 placeholder; their ranged attacks are the arts themselves).
 * See {@link ChargeAbilityItem}.
 */
public class AbilityBowItem extends BowItem implements ChargeAbilityItem {

    public AbilityBowItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player,
                                                  InteractionHand hand) {
        return chargeUse(level, player, hand);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        chargeReleaseUsing(stack, level, entity, timeLeft);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingTicks) {
        chargeOnUseTick(level, entity, stack, remainingTicks);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return CHARGE_USE_DURATION;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return chargeUseAnimation();
    }
}
