package com.example.saomod.item;

import com.example.saomod.WeaponCategories;
import com.example.saomod.ability.AbilityManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * Bow-like charge input for ソードスキル / 武装完全支配術 (controls changed
 * 2026-12-12): hold right-click to charge (bow pose; vanilla slows movement
 * while using an item), release after {@link AbilityManager#CHARGE_MIN_TICKS}
 * to activate. Releasing too early cancels with no cooldown.
 *
 * Exceptions that do NOT use this: 雙翼刃 (right-click hold = throw, arts on
 * X), throwing weapons (right-click = throw, シングルシュート on X), guns
 * (right-click = fire; light blades charge their sword skill instead).
 */
public interface ChargeAbilityItem {

    int CHARGE_USE_DURATION = 72000;

    /** Right-click entry point: main hand only, starts the charge pose. */
    default InteractionResultHolder<ItemStack> chargeUse(Level level, Player player,
                                                         InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        // fix102: sword + shield behaves like vanilla (right-hold raises
        // the offhand shield to block) instead of the sword charge
        // swallowing the click. Sneak + right-hold still charges the
        // sword skill / art, so nothing is lost. Bows/guns keep their
        // main-hand priority, also like vanilla.
        // fix273: exception -- a 大剣枠 greatsword in the main hand
        // disables the offhand, so the shield never raises and the
        // plain right-hold charges the greatsword skill instead.
        if (stack.getItem() instanceof AbilitySwordItem
                && !WeaponCategories.isGreatsword(stack)
                && !player.isShiftKeyDown()
                && player.getOffhandItem().getItem() instanceof ShieldItem) {
            return InteractionResultHolder.pass(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    /** Release: activate if charged long enough, otherwise cancel silently. */
    default void chargeReleaseUsing(ItemStack stack, Level level, LivingEntity entity,
                                    int timeLeft) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) {
            return;
        }
        int usedTicks = CHARGE_USE_DURATION - timeLeft;
        AbilityManager.handleChargeRelease(player, usedTicks);
    }

    /** Charge-complete feedback (sound + particles) at the threshold tick. */
    default void chargeOnUseTick(Level level, LivingEntity entity, ItemStack stack,
                                 int remainingTicks) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) {
            return;
        }
        int usedTicks = CHARGE_USE_DURATION - remainingTicks;
        // fix448: 大剣は1.5秒溜めなので完了合図もその時刻に。
        if (usedTicks == AbilityManager.requiredChargeTicks(stack)) {
            player.serverLevel().playSound(null, player.blockPosition(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7F, 1.6F);
            player.serverLevel().sendParticles(ParticleTypes.END_ROD,
                    player.getX(), player.getY() + 1.2, player.getZ(),
                    12, 0.4, 0.6, 0.4, 0.02);
        }
    }

    default UseAnim chargeUseAnimation() {
        return UseAnim.BOW;
    }
}
