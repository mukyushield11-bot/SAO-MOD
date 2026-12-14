package com.example.saomod.item;

import com.example.saomod.ability.TameSwitchManager;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
 * fix435: ○○の心 -- 死んだ使い魔の心。表示名は使い魔の名前
 * （名前を付けていたらその名前）+「の心」。プネウマの花を
 * 使ってから1分以内に右クリックすると使い魔が蘇生する。
 * 使い魔の実体データはNBTに保存されている。
 */
public class FamiliarHeartItem extends Item {

    public static final String TAG_NAME = "saomod_familiar_name";
    public static final String TAG_ENTITY = "saomod_familiar_entity";
    public static final String TAG_OWNER = "saomod_familiar_owner";

    public FamiliarHeartItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public Component getName(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_NAME)) {
            return Component.literal(tag.getString(TAG_NAME) + "の心")
                    .withStyle(ChatFormatting.LIGHT_PURPLE);
        }
        return super.getName(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level,
                                                  Player player,
                                                  InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide
                && player instanceof ServerPlayer serverPlayer) {
            return TameSwitchManager.reviveFromHeart(serverPlayer, stack)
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
            return TameSwitchManager.reviveFromHeart(
                    serverPlayer, context.getItemInHand())
                    ? InteractionResult.CONSUME
                    : InteractionResult.FAIL;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable(
                "tooltip.saomod.familiar_heart")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
