package com.example.saomod.item;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

/**
 * fix410: 素材丸盾 (木/石/鉄/金/ダイヤ/ネザライト). Plain vanilla
 * {@link ShieldItem} behaviour (right-hold block in either hand,
 * axe-disable, durability wear) with per-material durability and
 * repair ingredient; the blocking model swap is the
 * {@code minecraft:blocking} predicate registered in ClientSetup,
 * same as the vanilla shield.
 */
public class RoundShieldItem extends ShieldItem {

    private final Ingredient repairIngredient;

    public RoundShieldItem(Properties properties, Ingredient repairIngredient) {
        super(properties);
        this.repairIngredient = repairIngredient;
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return repairIngredient.test(repair)
                || super.isValidRepairItem(stack, repair);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.saomod.round_shield.block")
                .withStyle(ChatFormatting.GRAY));
    }
}
