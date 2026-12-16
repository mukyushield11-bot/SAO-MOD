package com.example.saomod.item;

import com.example.saomod.progression.DiveManager;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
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
 * fix511: アミュスフィア -- crafted from ナーヴギア +
 * ザ・シード (both consumed; this device never loses
 * durability on use). Right-click opens the dive select
 * (ALO / GGO / logout); sneak + right-click logs out directly,
 * mirroring the ナーヴギア.
 */
public class AmuSphereItem extends Item {

    public AmuSphereItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player,
                                                    InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            activate(serverPlayer);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (!context.getLevel().isClientSide
                && player instanceof ServerPlayer serverPlayer) {
            activate(serverPlayer);
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    private void activate(ServerPlayer player) {
        if (player.getCooldowns().isOnCooldown(this)) {
            return;
        }
        player.getCooldowns().addCooldown(this, 10);
        if (player.isShiftKeyDown()) {
            com.example.saomod.aincrad.Aincrad.returnToOverworld(player);
            return;
        }
        DiveManager.openAmusphere(player);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                  List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.saomod.amu_sphere.dive")
                .withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.saomod.amu_sphere.logout")
                .withStyle(ChatFormatting.GRAY));
    }
}
