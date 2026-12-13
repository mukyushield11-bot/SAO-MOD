package com.example.saomod.item;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * fix132: フラグ・オブ・バラー item. Placeable banner, no sword
 * skill. See block/FlagOfValorBlock for the buff rules.
 */
public class FlagOfValorItem extends BlockItem {
    public FlagOfValorItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.literal("設置型オブジェクト（ソードスキルなし）")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("設置すると300m以内にバフ。ギルド設定でメンバー専用バフ")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("/guild create <名前> でギルド作成")
                .withStyle(ChatFormatting.GRAY));
    }
}
