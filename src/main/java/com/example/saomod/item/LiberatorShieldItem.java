package com.example.saomod.item;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * リベレイターの盾 (fix90, fix102): a plain vanilla {@link ShieldItem}
 * for behaviour (right-hold block in either hand, axe-disable, repair,
 * durability wear), with the full-view art model and a usage tooltip.
 * The blocking model swap is the {@code minecraft:blocking} predicate
 * registered in ClientSetup, same as the vanilla shield.
 */
public class LiberatorShieldItem extends ShieldItem {

    public LiberatorShieldItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.saomod.liberator_shield.block")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.saomod.liberator_shield.holy")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.saomod.liberator_shield.taunt")
                .withStyle(ChatFormatting.GRAY));
    }
}
