package com.example.saomod.item;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * fix487: 強化結晶 -- the material consumed by weapon plus
 * enhancement at リズベットの鍛冶台. One crystal per attempt,
 * success or failure (the plus level never drops and a failure
 * does not raise the next chance). Drops from SAO monsters /
 * bosses and dungeon chests (rates provisional, ModEvents /
 * Aincrad).
 */
public class EnhanceCrystalItem extends Item {

    public EnhanceCrystalItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack,
                                @Nullable Level level,
                                List<Component> tooltip,
                                TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable(
                        "tooltip.saomod.enhance_crystal")
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable(
                        "tooltip.saomod.enhance_crystal_2")
                .withStyle(ChatFormatting.GRAY));
    }
}
