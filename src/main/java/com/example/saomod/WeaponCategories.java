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

    /** 神器シリーズ 14 (fix140): blade glow is for sword skills
     *  only, and of the 神器 only ラディアント・ライト has one
     *  （マザーズロザリオ). Every other 神器 -- 武装完全支配術 /
     *  記憶解放術 / スーパーアカウント / 形態スキル / 夜空サイクロン
     *  included -- never glows. */
    public static final Set<String> SHINKI_NO_GLOW_IDS = Set.of(
            "night_sky_sword",
            "blue_rose_sword",
            "red_rose_sword",
            "fragrant_olive_sword",
            "time_piercing_sword",
            "heaven_piercing_sword",
            "scorching_flame_bow",
            "black_lily_sword",
            "twin_wing_blade",
            "frost_scale_whip",
            "annihilate_ray",
            "verduras_anima",
            "silvary_eternity");

    /** 神器シリーズ14全部（ラディアント・ライト含む、fix201:
     *  神器に熟練度はない）。 */
    public static final Set<String> SHINKI_IDS = Set.of(
            "night_sky_sword", "blue_rose_sword", "red_rose_sword",
            "fragrant_olive_sword", "time_piercing_sword",
            "heaven_piercing_sword", "scorching_flame_bow",
            "black_lily_sword", "twin_wing_blade", "frost_scale_whip",
            "radiant_light", "annihilate_ray", "verduras_anima",
            "silvary_eternity");

    /** 大剣枠 (fix273): two-handed greatswords. スタウトブランド /
     *  斬馬刀 / グレートソード / オブジェクト・イレイサー (+ creative
     *  オブジェクト・イレイザー・ツール) are category GREATSWORD;
     *  ノダチ is category KATANA but fights in the 大剣枠
     *  (バックラッシュ, fix123), so it counts here too. These cannot
     *  be held in the offhand, and while one is in the main hand the
     *  offhand is disabled (see ability.GreatswordHands). */
    public static final Set<String> GREATSWORD_IDS = Set.of(
            "stout_brand",
            "zanbatou",
            "nodachi",
            "greatsword",
            "object_eraser",
            "object_eraser_tool");

    private WeaponCategories() {
    }

    /** True for a 大剣枠 two-handed greatsword (fix273). */
    public static boolean isGreatsword(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && isGreatsword(stack.getItem());
    }

    public static boolean isGreatsword(Item item) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
        return id != null && SaoMod.MOD_ID.equals(id.getNamespace())
                && GREATSWORD_IDS.contains(id.getPath());
    }

    /** Tooltip line explaining the two-handed restriction (fix273). */
    public static Component greatswordLine() {
        return Component.literal(
                        "両手剣：オフハンド不可／装備中はオフハンド無効")
                .withStyle(ChatFormatting.GOLD);
    }

    /** True for any 神器シリーズ weapon (fix201). */
    public static boolean isShinki(ItemStack stack) {
        return !stack.isEmpty() && isShinki(stack.getItem());
    }

    public static boolean isShinki(Item item) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
        return id != null && SaoMod.MOD_ID.equals(id.getNamespace())
                && SHINKI_IDS.contains(id.getPath());
    }

    /** True for 神器 other than ラディアント・ライト (fix140). */
    public static boolean isShinkiNoGlow(ItemStack stack) {
        return !stack.isEmpty() && isShinkiNoGlow(stack.getItem());
    }

    public static boolean isShinkiNoGlow(Item item) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
        return id != null && SaoMod.MOD_ID.equals(id.getNamespace())
                && SHINKI_NO_GLOW_IDS.contains(id.getPath());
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
