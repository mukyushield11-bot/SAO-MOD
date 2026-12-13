package com.example.saomod.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.LootModifier;

/**
 * fix227: エンチャント本を全ルートから除去するグローバル
 * ルートモディファイア。レアチェスト・釣りの宝・モブドロップ・
 * MOD内のチェストなど、ルートテーブル経由の入手は全部対象
 * （conditions 空 = 常時）。エンチャントは制作スキル《付与》
 * だけから付ける。司書の取引は CraftingAndEnchantRules 側で消す。
 */
public class NoEnchantedBooksModifier extends LootModifier {

    public static final Codec<NoEnchantedBooksModifier> CODEC =
            RecordCodecBuilder.create(instance -> codecStart(instance)
                    .apply(instance, NoEnchantedBooksModifier::new));

    public NoEnchantedBooksModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(
            ObjectArrayList<ItemStack> generatedLoot,
            LootContext context) {
        generatedLoot.removeIf(stack -> stack.is(Items.ENCHANTED_BOOK));
        return generatedLoot;
    }

    @Override
    public Codec<? extends net.minecraftforge.common.loot
            .IGlobalLootModifier> codec() {
        return CODEC;
    }
}
