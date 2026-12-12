package com.example.saomod.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

/**
 * 熾焔弓 (神器, fix41): a real bow again. Always carries Flame I
 * (常時フレイム); 武装完全支配術 is on X (AbilityManager) and adds
 * Infinity while active plus the arrow rain on each shot.
 */
public class FlameBowItem extends BowItem {
    public FlameBowItem(Properties properties) { super(properties); }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity,
                              int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);
        if (!level.isClientSide && entity instanceof ServerPlayer
                && EnchantmentHelper.getItemEnchantmentLevel(
                        Enchantments.FLAMING_ARROWS, stack) < 1) {
            stack.enchant(Enchantments.FLAMING_ARROWS, 1);
        }
    }
}
