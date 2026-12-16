package com.example.saomod.item;

import com.example.saomod.ModItems;
import com.example.saomod.currency.ColManager;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * fix490: コル袋 -- itemised Col. The amount lives in NBT
 * (1 bag = 1 slot, up to 10,000,000コル), so it can be handed
 * over, dropped, or stored in a chest. Right-click pays it back
 * into the player's Col balance; if the balance cap would
 * overflow, only the fitting part is paid and the rest stays in
 * the bag.
 */
public class ColBagItem extends Item {

    public static final String TAG_AMOUNT = "saomod_col_amount";

    public ColBagItem(Properties properties) {
        super(properties);
    }

    public static ItemStack create(long amount) {
        ItemStack stack = new ItemStack(ModItems.COL_BAG.get());
        stack.getOrCreateTag().putLong(TAG_AMOUNT,
                Math.max(0L, Math.min(ColManager.BAG_MAX, amount)));
        return stack;
    }

    public static long amountOf(ItemStack stack) {
        return stack.hasTag()
                ? Math.max(0L, Math.min(ColManager.BAG_MAX,
                        stack.getTag().getLong(TAG_AMOUNT)))
                : 0L;
    }

    @Override
    public Component getName(ItemStack stack) {
        long amount = amountOf(stack);
        return Component.translatable(
                "item.saomod.col_bag_named",
                ColManager.format(amount));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return amountOf(stack) >= 100_000L;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level,
            Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.pass(stack);
        }
        long amount = amountOf(stack);
        if (amount <= 0) {
            serverPlayer.displayClientMessage(Component.literal(
                    "空のコル袋"), true);
            return InteractionResultHolder.consume(stack);
        }
        long added = ColManager.add(serverPlayer, amount,
                "コル袋から入金");
        if (added <= 0) {
            serverPlayer.displayClientMessage(Component.literal(
                    "コル残高が上限"), true);
            return InteractionResultHolder.consume(stack);
        }
        long left = amount - added;
        if (left > 0) {
            stack.getOrCreateTag().putLong(TAG_AMOUNT, left);
            serverPlayer.displayClientMessage(Component.literal(
                    ColManager.format(added)
                            + "コル入金（残り" + ColManager.format(left)
                            + "コルは袋の中）"), true);
        } else {
            stack.shrink(1);
            serverPlayer.displayClientMessage(Component.literal(
                    ColManager.format(added) + "コル入金した"), true);
        }
        level.playSound(null, player.blockPosition(),
                SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.PLAYERS, 0.7F, 1.2F);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack,
            @Nullable Level level, List<Component> tooltip,
            TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable(
                        "tooltip.saomod.col_bag")
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable(
                        "tooltip.saomod.col_bag_2")
                .withStyle(ChatFormatting.GRAY));
    }
}
