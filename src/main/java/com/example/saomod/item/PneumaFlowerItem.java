package com.example.saomod.item;

import com.example.saomod.ability.TameSwitchManager;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * fix435: プネウマの花 -- 47層「思い出の丘」の石碑から
 * ゲーム内1日に1個だけ得られる花。右クリックで使うと、
 * 1分以内に○○の心を使うことで死んだ使い魔を蘇生できる。
 */
public class PneumaFlowerItem extends Item {

    public PneumaFlowerItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level,
                                                  Player player,
                                                  InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide
                && player instanceof ServerPlayer serverPlayer) {
            return activate(serverPlayer, stack)
                    ? InteractionResultHolder.consume(stack)
                    : InteractionResultHolder.fail(stack);
        }
        return InteractionResultHolder.success(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (!context.getLevel().isClientSide
                && player instanceof ServerPlayer serverPlayer) {
            return activate(serverPlayer, context.getItemInHand())
                    ? InteractionResult.CONSUME
                    : InteractionResult.FAIL;
        }
        return InteractionResult.SUCCESS;
    }

    private boolean activate(ServerPlayer player, ItemStack stack) {
        TameSwitchManager.openRevivalWindow(player);
        if (!player.isCreative()) {
            stack.shrink(1);
        }
        player.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER,
                player.getX(), player.getY() + 1.0, player.getZ(),
                36, 0.5, 0.7, 0.5, 0.05);
        player.level().playSound(null, player.blockPosition(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                0.9F, 1.6F);
        player.displayClientMessage(Component.literal(
                "§dプネウマの花が咲いた。1分以内に○○の心を使って")
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable(
                "tooltip.saomod.pneuma_flower")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
