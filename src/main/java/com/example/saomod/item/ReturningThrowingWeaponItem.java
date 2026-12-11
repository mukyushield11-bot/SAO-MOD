package com.example.saomod.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
public class ReturningThrowingWeaponItem extends SwordItem implements ThrowingWeaponItem {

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

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player,
                                                  InteractionHand hand) {
        return throwUse(level, player, hand);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        throwReleaseUsing(stack, level, entity, timeLeft, getUseDuration(stack));
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return throwUseAnimation();
    }
}
