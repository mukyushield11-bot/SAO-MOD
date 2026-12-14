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
 * 別世界の勇者の盾 (fix413): silver shield with a green gem, from the
 * supplied reference art. Plain vanilla {@link ShieldItem} behaviour
 * (right-hold block in either hand, axe-disable, durability wear)
 * with the full-view held model; the blocking model swap is the
 * {@code minecraft:blocking} predicate registered in ClientSetup,
 * same as the Liberator shield. Acquisition route undecided.
 */
public class OtherworldHeroShieldItem extends ShieldItem {

    public OtherworldHeroShieldItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable(
                "tooltip.saomod.otherworld_hero_shield.block")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(
                "tooltip.saomod.otherworld_hero_shield.gem")
                .withStyle(ChatFormatting.GREEN));
    }
}
