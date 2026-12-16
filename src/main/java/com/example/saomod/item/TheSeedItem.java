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
 * fix511: ザ・シード -- the World Seed. Dropped by
 * ヒースクリフ on defeat (the final duel is a later stage;
 * until then any ヒースクリフ kill drops it and it sits in
 * the creative tab -- placeholder access). Craft it with a
 * ナーヴギア into an アミュスフィア.
 */
public class TheSeedItem extends Item {

    public TheSeedItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                  List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.saomod.the_seed")
                .withStyle(ChatFormatting.AQUA));
    }
}
