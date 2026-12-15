package com.example.saomod.item;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * fix482: 《デバッグ》イモータル装備の1部位。ボスの攻撃パターン
 * 観察用で、効果は4部位全部装備した時だけ
 * ({@code equipment.DebugImmortalArmor})。耐久なし（壊れない）、
 * クリエイティブのアイテムタブのみでレシピ・ドロップなし。
 * テクスチャは適当でよいとの指示でマゼンタ×シアンの
 * チェッカー（tools/gen_fix482_debug_armor.py）。
 */
public class DebugImmortalArmorItem extends ArmorItem {

    public DebugImmortalArmorItem(ArmorMaterial material, Type type,
                                  Properties properties) {
        super(material, type, properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable(
                        "item.saomod.debug_immortal.tooltip1")
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable(
                        "item.saomod.debug_immortal.tooltip2")
                .withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
