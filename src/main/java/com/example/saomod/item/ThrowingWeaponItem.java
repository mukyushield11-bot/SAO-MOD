package com.example.saomod.item;

import com.example.saomod.entity.ThrownWeaponEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * Shared throwing behaviour for SAO throwing weapons.
 *
 * Two modes (numbers are placeholders):
 *  - RETURNING （チャクラム / 雙翼刃 / ブーメラン）: trident-like. Hold
 *    right-click to charge (minimum {@link #MIN_CHARGE_TICKS} ticks, full
 *    power at {@link #FULL_CHARGE_TICKS}), release to throw. The weapon
 *    pierces a limited number of entities, then homes back to the owner
 *    (Loyalty-style, through blocks) and returns to the hand/inventory.
 *    Survival: the item leaves the hand while flying and takes 1 durability
 *    per throw; if that exhausts durability it breaks on return instead of
 *    coming back. Creative: the hand item is kept and the flying copy is
 *    discarded on return, so nothing is consumed or duplicated.
 *  - CONSUMABLE （石ころ / 投擲用ピック / スローイングダガー etc.):
 *    right-click throws instantly, one item from the stack is consumed in
 *    survival, and the thrown weapon is recoverable: it sticks into blocks
 *    (walk over it to pick it up) and drops as an item after hitting an
 *    entity. Creative throws do not consume and cannot be picked up.
 */
public interface ThrowingWeaponItem {

    int MIN_CHARGE_TICKS = 10;
    int FULL_CHARGE_TICKS = 20;

    enum Mode { RETURNING, CONSUMABLE }

    /**
     * @param mode           returning (charge + homing return) or consumable
     * @param damage         base thrown damage at full charge / instant throw
     * @param minSpeed       projectile speed at minimum charge (blocks/tick)
     * @param maxSpeed       projectile speed at full charge / instant throw
     * @param gravity        downward acceleration per tick while outbound
     * @param pierce         entities that can be hit outbound before the
     *                       weapon turns back (returning) or drops (consumable,
     *                       always 0 = stops at the first entity)
     * @param maxFlightTicks outbound ticks before a returning weapon turns back
     * @param cooldownTicks  item cooldown after a throw
     * @param stickInBlock   consumable: stick into blocks for walk-over pickup
     *                       (false = drop as an item on block hit, e.g. pebble)
     * @param spinDegrees    renderer spin speed, degrees per tick
     * @param renderScale    renderer item scale
     */
    record ThrowStats(Mode mode, float damage, float minSpeed, float maxSpeed,
                      double gravity, int pierce, int maxFlightTicks, int cooldownTicks,
                      boolean stickInBlock, float spinDegrees, float renderScale) {

        public boolean returning() {
            return mode == Mode.RETURNING;
        }
    }

    ThrowStats throwStats();

    Item asItem();

    /** Right-click entry point shared by both item classes. */
    default InteractionResultHolder<ItemStack> throwUse(Level level, Player player,
                                                        InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(asItem())) {
            return InteractionResultHolder.fail(stack);
        }
        if (throwStats().returning()) {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }
        // Consumable: instant throw.
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            spawnThrown(serverPlayer, hand, stack, 1.0F);
        }
        player.getCooldowns().addCooldown(asItem(), throwStats().cooldownTicks());
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** Release after charging (returning weapons only). */
    default void throwReleaseUsing(ItemStack stack, Level level, LivingEntity entity,
                                   int timeLeft, int useDuration) {
        if (!(entity instanceof ServerPlayer player) || level.isClientSide) {
            return;
        }
        int usedTicks = useDuration - timeLeft;
        if (usedTicks < MIN_CHARGE_TICKS) {
            return; // not charged enough, like a trident
        }
        float power = Math.min(1.0F, usedTicks / (float) FULL_CHARGE_TICKS);
        spawnThrown(player, player.getUsedItemHand(), stack, power);
        player.getCooldowns().addCooldown(asItem(), Math.max(1, throwStats().cooldownTicks()));
    }

    default UseAnim throwUseAnimation() {
        return throwStats().returning() ? UseAnim.SPEAR : UseAnim.NONE;
    }

    /**
     * Server-side spawn. Handles hand removal / stack consumption, durability
     * for returning weapons, and the creative no-consume/no-duplicate rule.
     * The stack passed in is the live hand stack; the entity receives a copy.
     */
    default void spawnThrown(ServerPlayer player, InteractionHand hand,
                             ItemStack handStack, float power) {
        ThrowStats stats = throwStats();
        boolean creative = player.isCreative();
        ItemStack thrown = handStack.copy();
        thrown.setCount(1);

        boolean willBreak = false;
        if (stats.returning()) {
            if (!creative) {
                // 1 durability per throw (Unbreaking applies via hurt()).
                // If this exhausts durability the weapon still flies and
                // breaks when it returns, instead of vanishing mid-throw.
                willBreak = thrown.isDamageableItem()
                        && thrown.hurt(1, player.serverLevel().random, player);
                handStack.shrink(1);
            }
        } else if (!creative) {
            handStack.shrink(1);
        }

        float speed = stats.minSpeed() + (stats.maxSpeed() - stats.minSpeed()) * power;
        float damage = stats.damage() * (0.7F + 0.3F * power);
        ThrownWeaponEntity projectile = new ThrownWeaponEntity(
                player.serverLevel(), player, thrown, damage, creative, willBreak,
                hand == InteractionHand.MAIN_HAND);
        projectile.shootFromRotation(player, player.getXRot(), player.getYRot(),
                0.0F, speed, 0.5F);
        player.serverLevel().addFreshEntity(projectile);
        player.serverLevel().playSound(null, player.blockPosition(),
                stats.returning() ? SoundEvents.TRIDENT_THROW : SoundEvents.SNOWBALL_THROW,
                SoundSource.PLAYERS, 1.0F, stats.returning() ? 1.0F : 0.6F);
        player.awardStat(Stats.ITEM_USED.get(asItem()));
    }
}
