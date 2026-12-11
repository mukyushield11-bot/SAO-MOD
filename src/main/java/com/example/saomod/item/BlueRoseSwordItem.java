package com.example.saomod.item;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Blue Rose Sword. Cumulative (damage dealt + damage taken / HP consumed)
 * is tracked in NBT by ModEvents; at the threshold it transforms into
 * the Red Rose Sword for 30 minutes.
 */
public class BlueRoseSwordItem extends SwordItem {
    public static final String TAG_COUNTER = "sao_rose_counter";
    /** Placeholder threshold (total HP). */
    public static final float THRESHOLD = 100.0F;

    public BlueRoseSwordItem(Tier tier, int damage, float speed, Properties properties) {
        super(tier, damage, speed, properties);
    }

    public static float getCounter(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getFloat(TAG_COUNTER) : 0.0F;
    }

    public static void setCounter(ItemStack stack, float value) {
        stack.getOrCreateTag().putFloat(TAG_COUNTER, value);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.saomod.blue_rose_counter",
                        String.format("%.0f", getCounter(stack)), String.format("%.0f", THRESHOLD))
                .withStyle(ChatFormatting.AQUA));
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
