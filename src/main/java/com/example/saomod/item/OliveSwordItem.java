package com.example.saomod.item;

import com.example.saomod.ability.AbilityManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * 金木犀の剣 (神器, fix41): right-click hold turns the blade into a
 * flower shield (blocking pose, transparent blade + gold petals,
 * damage reduction in AbilityManager; cannot attack while shielding).
 * 武装完全支配術 moved to X; no 記憶解放術.
 */
public class OliveSwordItem extends AbilitySwordItem {
    public OliveSwordItem(Tier tier, int damage, float speed, Properties properties) {
        super(tier, damage, speed, properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player,
                                                  InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity,
                             int timeLeft) {
        // Shield only: releasing does not activate any art.
        if (!level.isClientSide && entity instanceof ServerPlayer player) {
            AbilityManager.onOliveShieldEnd(player);
        }
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack,
                          int remainingTicks) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) {
            return;
        }
        AbilityManager.onOliveShieldTick(player);
        if (remainingTicks % 4 == 0) {
            player.serverLevel().sendParticles(ParticleTypes.WAX_ON,
                    player.getX(), player.getY() + 1.2, player.getZ(),
                    6, 0.6, 0.7, 0.6, 0.02);
        }
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BLOCK;
    }
}
