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
 * named blades below form the ユニークアイテム category (fix407:
 * ギルティソーンも追加、エリュシデータは従来通り): they keep
 * their existing series/skill behaviour, this only labels and groups
 * them. リベレイターの盾 is the pair item of リベレイター and is
 * grouped next to it in the creative tab, but is not itself a sword.
 */
public final class WeaponCategories {

    /** ユニークアイテム: エリュシデータ / ダークリパルサー /
     *  ランベントライト / スウィープセイバー / リベレイター /
     *  マクアフィテル / ヴァリアブル・シックル (fix134) /
     *  エクスキャリバー (fix400) / ギルティソーン (fix407). */
    public static final Set<String> UNIQUE_ITEM_IDS = Set.of(
            "elucidator",
            "dark_repulser",
            "lambent_light",
            "sweep_saber",
            "liberator_sword",
            "macuahuitl",
            "variable_sickle",
            // fix400: エクスキャリバー (オベイロンのユニーク剣)
            "excalibur",
            // fix407: ギルティソーンもユニークアイテム
            // (エリュシデータは従来通りユニーク).
            "guilty_thorn",
            // fix414: 「An Incarnate of the Radius」もユニーク
            // (fix426: 大剣ではなく片手剣扱い).
            "an_incarnate_of_the_radius",
            // fix486: 新規ユニーク5種 (槍4種 + デスガンのレイピア)
            "gae_bolg", "spear_the_gungnir", "gae_jarg", "gae_bow",
            "death_gun_rapier");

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

    /** fix397: 神器のうちソードスキルを持つ例外3種 --
     *  ラディアント・ライト（マザーズ・ロザリオ）/
     *  シルヴァリー・エタニティ（形態スキル、杖形態を除く）/
     *  夜空の剣（スニークのサイクロンのみ）。発光するのは
     *  ソードスキルがある武器だけなので、この3種はその
     *  ソードスキルの溜め・発生条件・発動中だけ光り、他の
     *  神器11種は武装完全支配術 / 記憶解放術を含め一切光らない。 */
    public static final Set<String> SHINKI_SWORD_SKILL_IDS = Set.of(
            "radiant_light",
            "silvary_eternity",
            "night_sky_sword");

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
     *  斬馬刀 / グレートソード (+ creative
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
            // fix410: 素材大剣6種も両手剣枠
            "wooden_greatsword", "stone_greatsword", "iron_greatsword",
            "golden_greatsword", "diamond_greatsword",
            "netherite_greatsword",
            // fix426: An Incarnate of the Radius は片手剣扱いに
            // 変更し、両手剣枠から外した.
            "object_eraser_tool");

    /** メインハンド専用 (fix429): カテゴリは片手剣 (SWORD) の
     *  ままだが、オフハンドに持てず二刀流もできない例外。
     *  An Incarnate of the Radius だけ。両手剣枠ではないので
     *  メインハンド装備中にオフハンド全体は無効にならない
     *  (盾などは使える)。ただしオフハンドの剣系武器は
     *  二刀流になるため保持できない
     *  (see ability.GreatswordHands / ability.DualWield). */
    public static final Set<String> MAIN_HAND_ONLY_IDS = Set.of(
            "an_incarnate_of_the_radius");

    private WeaponCategories() {
    }

    /** True for a main-hand-only weapon (fix429): one-handed sword
     *  category, but never in the offhand and never dual-wielded. */
    public static boolean isMainHandOnly(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && isMainHandOnly(stack.getItem());
    }

    public static boolean isMainHandOnly(Item item) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
        return id != null && SaoMod.MOD_ID.equals(id.getNamespace())
                && MAIN_HAND_ONLY_IDS.contains(id.getPath());
    }

    /** Tooltip line for the main-hand-only restriction (fix429). */
    public static Component mainHandOnlyLine() {
        return Component.literal(
                        "片手剣：オフハンド不可／二刀流不可")
                .withStyle(ChatFormatting.GOLD);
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

    /** fix397: True for the 神器 exceptions that have a sword
     *  skill （ラディアント・ライト / シルヴァリー・エタニティ /
     *  夜空の剣サイクロン). Only these may glow, and only for
     *  that skill -- never for 武装完全支配術 / 記憶解放術. */
    public static boolean isShinkiSwordSkill(ItemStack stack) {
        return !stack.isEmpty() && isShinkiSwordSkill(stack.getItem());
    }

    public static boolean isShinkiSwordSkill(Item item) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
        return id != null && SaoMod.MOD_ID.equals(id.getNamespace())
                && SHINKI_SWORD_SKILL_IDS.contains(id.getPath());
    }

    /** fix397: True for 神器 with no sword skill at all (the other
     *  11): they cannot fire a sword skill (set skills included)
     *  and never glow. */
    public static boolean isShinkiWithoutSwordSkill(ItemStack stack) {
        return isShinki(stack) && !isShinkiSwordSkill(stack);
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
