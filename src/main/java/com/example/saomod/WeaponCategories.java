package com.example.saomod;

import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Weapon categories shown in tooltips / ステイシアの窓 and used to
 * organize the creative tab (fix95).
 *
 * <p>Series so far: 神器シリーズ (14 concept weapons), SAOシリーズ
 * (other swords), GGOシリーズ (guns). Within the swords, the six
 * named blades below form the ユニークアイテム category: they keep
 * their existing series/skill behaviour, this only labels and groups
 * them. リベレイターの盾 is the pair item of リベレイター and is
 * grouped next to it in the creative tab, but is not itself a sword.
 */
public final class WeaponCategories {

    /** ユニークアイテム: エリュシデータ / ダークリパルサー /
     *  ランベントライト / スウィープセイバー / リベレイター /
     *  マクアフィテル / ヴァリアブル・シックル (fix134). */
    public static final Set<String> UNIQUE_ITEM_IDS = Set.of(
            "elucidator",
            "dark_repulser",
            "lambent_light",
            "sweep_saber",
            "liberator_sword",
            "macuahuitl",
            "variable_sickle");

    private WeaponCategories() {
    }

    public static boolean isUniqueItem(ItemStack stack) {
        return !stack.isEmpty() && isUniqueItem(stack.getItem());
    }

    public static boolean isUniqueItem(Item item) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
        return id != null && SaoMod.MOD_ID.equals(id.getNamespace())
                && UNIQUE_ITEM_IDS.contains(id.getPath());
    }

    /** Gold category line for tooltips / ステイシアの窓. */
    public static Component uniqueItemLine() {
        return Component.translatable("category.saomod.unique_item")
                .withStyle(ChatFormatting.GOLD);
    }
}
