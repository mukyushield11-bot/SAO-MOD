package com.example.saomod.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * Sword whose right-click hold charges its ソードスキル (SAOP / base
 * weapons) or 武装完全支配術 (concept weapons). See {@link ChargeAbilityItem}.
 */
public class AbilitySwordItem extends SwordItem implements ChargeAbilityItem {

    public AbilitySwordItem(Tier tier, int damage, float speed, Properties properties) {
        super(tier, damage, speed, properties);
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
