package com.example.saomod;

import com.example.saomod.item.AbilitySwordItem;
import com.example.saomod.item.FlagOfValorItem;
import com.example.saomod.item.HammerItem;
import com.example.saomod.item.ConsumableThrowingWeaponItem;
import com.example.saomod.item.LiberatorShieldItem;
import com.example.saomod.item.OtherworldHeroShieldItem;
import com.example.saomod.item.MateChopperItem;
import com.example.saomod.item.ObjectEraserToolItem;
import com.example.saomod.item.RadiusIncarnateItem;
import com.example.saomod.item.ReturningThrowingWeaponItem;
import com.example.saomod.item.RoundShieldItem;
import com.example.saomod.item.ThrowingWeaponItem;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.ForgeTier;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** SAOP weapons (58 minus existing lambent_light). Generated data table. */
public class ModSaopItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SaoMod.MOD_ID);
    public static final List<RegistryObject<Item>> ALL = new ArrayList<>();
    /** item id -> sword-skill category */
    public static final Map<String, String> CATEGORY = new HashMap<>();

    public static final RegistryObject<Item> SMALL_SWORD = weapon("small_sword", "SWORD", 5.0F, -2.4F);
    public static final RegistryObject<Item> SHORT_SWORD = weapon("short_sword", "SWORD", 5.0F, -2.4F);
    public static final RegistryObject<Item> BRONZE_SWORD = weapon("bronze_sword", "SWORD", 5.0F, -2.4F);
    public static final RegistryObject<Item> STEEL_BLADE = weapon("steel_blade", "SWORD", 6.0F, -2.4F);
    public static final RegistryObject<Item> ANNEAL_BLADE = weapon("anneal_blade", "SWORD", 6.0F, -2.4F);
    public static final RegistryObject<Item> ELVEN_STOUT_SWORD = weapon("elven_stout_sword", "SWORD", 7.0F, -2.4F);
    public static final RegistryObject<Item> SWORD_OF_EVENTIDE = weapon("sword_of_eventide", "SWORD", 7.0F, -2.4F);
    public static final RegistryObject<Item> SWORD_OF_VOLUPTA = weapon("sword_of_volupta", "SWORD", 7.0F, -2.4F);
    public static final RegistryObject<Item> QUEENS_KNIGHTSWORD = weapon("queens_knightsword", "SWORD", 8.0F, -2.4F);
    public static final RegistryObject<Item> ELUCIDATOR = weapon("elucidator", "SWORD", 8.0F, -2.4F);
    public static final RegistryObject<Item> DARK_REPULSER = weapon("dark_repulser", "SWORD", 8.0F, -2.4F);
    // fix89: マクアフィテル (SAO series). Dedicated sword skill
    // マザーズロザリオ on right-click charge (AbilityManager).
    public static final RegistryObject<Item> MACUAHUITL = weapon("macuahuitl", "SWORD", 8.0F, -2.4F);
    // fix90: リベレイター sword + shield. Both equipped (sword main,
    // shield offhand) unlocks ソードスキル 神聖剣: 20 s counter stance
    // (AbilityManager). fix102: shield blocks like a vanilla shield
    // (plain right-hold raises it; sneak + right-hold charges skills).
    public static final RegistryObject<Item> LIBERATOR_SWORD = weapon("liberator_sword", "SWORD", 9.0F, -2.4F);
    public static final RegistryObject<Item> LIBERATOR_SHIELD = shield("liberator_shield");
    // fix413: 別世界の勇者の盾 (銀の盾+緑の宝玉、参考画像から生成)。
    // 耐久1561 (仮)、入手経路未定。カテゴリSHIELD (盾熟練度)。
    public static final RegistryObject<Item> OTHERWORLD_HERO_SHIELD =
            heroShield("otherworld_hero_shield");
    // fix116: スタウトブランド/斬馬刀は片手直剣ではなく大剣枠
    // (fix123 大剣スキル + 大剣コンボ)。
    public static final RegistryObject<Item> STOUT_BRAND = weapon("stout_brand", "GREATSWORD", 9.0F, -2.8F);
    public static final RegistryObject<Item> ZANBATOU = weapon("zanbatou", "GREATSWORD", 9.0F, -2.8F);
    public static final RegistryObject<Item> PLAIN_RAPIER = weapon("plain_rapier", "RAPIER", 4.0F, -1.8F);
    public static final RegistryObject<Item> IRON_RAPIER = weapon("iron_rapier", "RAPIER", 4.0F, -1.8F);
    public static final RegistryObject<Item> STEEL_RAPIER = weapon("steel_rapier", "RAPIER", 5.0F, -1.8F);
    public static final RegistryObject<Item> GUARDS_RAPIER = weapon("guards_rapier", "RAPIER", 5.0F, -1.8F);
    public static final RegistryObject<Item> WIND_FLEURET = weapon("wind_fleuret", "RAPIER", 6.0F, -1.8F);
    public static final RegistryObject<Item> TARAN_VILLAGE_RAPIER = weapon("taran_village_rapier", "RAPIER", 6.0F, -1.8F);
    public static final RegistryObject<Item> CHIVALRIC_RAPIER = weapon("chivalric_rapier", "RAPIER", 7.0F, -1.8F);
    public static final RegistryObject<Item> WINTRY_STROKE = weapon("wintry_stroke", "RAPIER", 7.0F, -1.8F);
    // fix117: 素材レイピア (木/石/鉄/ダイヤ/ネザライト). Vanilla tier
    // durability/repair, rapier speed. 鉄のレイピア is vanilla_iron_rapier,
    // distinct from iron_rapier (アイアン・レイピア). Skill tiers in
    // SaopSkills.rapierTier.
    public static final RegistryObject<Item> WOODEN_RAPIER = materialRapier("wooden_rapier", Tiers.WOOD);
    public static final RegistryObject<Item> STONE_RAPIER = materialRapier("stone_rapier", Tiers.STONE);
    public static final RegistryObject<Item> VANILLA_IRON_RAPIER = materialRapier("vanilla_iron_rapier", Tiers.IRON);
    public static final RegistryObject<Item> DIAMOND_RAPIER = materialRapier("diamond_rapier", Tiers.DIAMOND);
    public static final RegistryObject<Item> NETHERITE_RAPIER = materialRapier("netherite_rapier", Tiers.NETHERITE);
    public static final RegistryObject<Item> TABLE_KNIFE = weapon("table_knife", "DAGGER", 5.0F, -1.2F);
    public static final RegistryObject<Item> NAM_DAGGER = weapon("nam_dagger", "DAGGER", 5.0F, -1.2F);
    public static final RegistryObject<Item> DIRK_OF_AGONY = weapon("dirk_of_agony", "DAGGER", 5.0F, -1.2F);
    public static final RegistryObject<Item> EBON_DAGGER = weapon("ebon_dagger", "DAGGER", 5.0F, -1.2F);
    // fix115: メイトチョッパー -- attack 3 -> 10 by cutting people,
    // black aura, dedicated skill ラピッドバイト (MateChopperItem).
    public static final RegistryObject<Item> MATE_CHOPPER = mateChopper();
    public static final RegistryObject<Item> SWORD_BREAKER = weapon("sword_breaker", "DAGGER", 5.0F, -1.2F);
    public static final RegistryObject<Item> SCIMITAR = weapon("scimitar", "CURVED", 7.0F, -2.0F);
    public static final RegistryObject<Item> SABER_OF_SANTARAM_KNIGHTS = weapon("saber_of_santaram_knights", "CURVED", 7.0F, -2.0F);
    public static final RegistryObject<Item> CUTLASS = weapon("cutlass", "CURVED", 7.0F, -2.0F);
    public static final RegistryObject<Item> TALWAR = weapon("talwar", "CURVED", 7.0F, -2.0F);
    public static final RegistryObject<Item> PALE_EDGE = weapon("pale_edge", "CURVED", 7.0F, -2.0F);
    public static final RegistryObject<Item> NODACHI = weapon("nodachi", "KATANA", 8.0F, -2.2F);
    // fix118: 刀 + 天下五剣 + 村正/正宗. Category KATANA; skills fix119
    // (カタナ/村正/正宗=絶空, 童子切=辻風, 鬼丸=緋扇, 三日月=幻月,
    //  大典太=旋車, 数珠丸=浮舟; ノダチは大剣枠バックラッシュ fix123).
    // Recipes: katana = iron x2 + stick; named = katana + material.
    public static final RegistryObject<Item> KATANA = weapon("katana", "KATANA", 7.0F, -2.2F);
    public static final RegistryObject<Item> DOJIGIRI_YASUTSUNA = weapon("dojigiri_yasutsuna", "KATANA", 8.0F, -2.2F);
    public static final RegistryObject<Item> ONIMARU_KUNITSUNA = weapon("onimaru_kunitsuna", "KATANA", 8.0F, -2.2F);
    public static final RegistryObject<Item> MIKAZUKI_MUNECHIKA = weapon("mikazuki_munechika", "KATANA", 8.0F, -2.2F);
    public static final RegistryObject<Item> ODENTA_MITSUYO = weapon("odenta_mitsuyo", "KATANA", 8.0F, -2.2F);
    public static final RegistryObject<Item> JUZUMARU_TSUNETSUGU = weapon("juzumaru_tsunetsugu", "KATANA", 8.0F, -2.2F);
    public static final RegistryObject<Item> MURAMASA = weapon("muramasa", "KATANA", 8.0F, -2.2F);
    public static final RegistryObject<Item> MASAMUNE = weapon("masamune", "KATANA", 8.0F, -2.2F);
    public static final RegistryObject<Item> HARSH_HATCHET = weapon("harsh_hatchet", "AXE", 9.0F, -2.8F);
    public static final RegistryObject<Item> SMART_LANCE = weapon("smart_lance", "LANCE", 7.0F, -2.6F);
    public static final RegistryObject<Item> GUARD_LANCE = weapon("guard_lance", "LANCE", 7.0F, -2.6F);
    // fix127: ハンマーは武器ではなく鍛冶道具。攻撃力は低め (2-3)、
    // リズベットの金床の加工に必要 (ModEvents, 消費なし)。スキルは
    // 2秒溜める重撃「鍛冶撃」(SaopSkills.hammerSkill)。
    public static final RegistryObject<Item> SMITH_HAMMER = hammer("smith_hammer", 2);
    public static final RegistryObject<Item> BRONZE_HAMMER = hammer("bronze_hammer", 2);
    public static final RegistryObject<Item> IRON_HAMMER = hammer("iron_hammer", 3);
    public static final RegistryObject<Item> SOLINGEN_HAMMER = hammer("solingen_hammer", 3);
    // fix373: 雷槌ミョルニル。鍛冶道具でありながら武器級の攻撃力14、
    // 殴ると確率で落雷、鍛冶撃は雷を纏う (HammerItem / SaopSkills)。
    public static final RegistryObject<Item> MJOLNIR = hammer("mjolnir", 14, true);
    // Throwing weapons: right-click throws (see ThrowingWeaponItem).
    // Consumables stack to 64 and are recoverable; チャクラム/ブーメラン are
    // durable charge-thrown returning weapons. Right-click throws, so
    // シングルシュート stays on the X key for all throwing weapons.
    // Placeholder thrown damage by tier: pebble 2 < cheapest 4 < pick 5
    // < dagger 6 < spine 7 (poison) < jet-black 9 (blindness);
    // boomerang 7 (pierce 1), chakram 10 (pierce 4).
    public static final RegistryObject<Item> PEBBLE = consumable("pebble",
            stats(2.0F, 1.5F, 5, false, 15.0F, 0.5F), 1.0F);
    public static final RegistryObject<Item> THROWING_PICK = consumable("throwing_pick",
            stats(5.0F, 1.7F, 10, true, 30.0F, 0.65F), 4.0F);
    public static final RegistryObject<Item> THROWING_DAGGER = consumable("throwing_dagger",
            stats(6.0F, 1.8F, 10, true, 35.0F, 0.65F), 5.0F);
    public static final RegistryObject<Item> CHEAPEST_THROWING_KNIFE = consumable(
            "cheapest_throwing_knife", stats(4.0F, 1.7F, 10, true, 35.0F, 0.6F), 3.0F);
    public static final RegistryObject<Item> SPINE_OF_SHUMARUGOA = consumable(
            "spine_of_shumarugoa", stats(7.0F, 1.8F, 10, true, 35.0F, 0.65F), 6.0F);
    public static final RegistryObject<Item> JET_BLACK_THROWING_DAGGER = consumable(
            "jet_black_throwing_dagger", stats(9.0F, 1.9F, 12, true, 40.0F, 0.7F), 8.0F);
    public static final RegistryObject<Item> BOOMERANG = returning("boomerang",
            new ThrowingWeaponItem.ThrowStats(ThrowingWeaponItem.Mode.RETURNING,
                    9.0F, 1.3F, 2.0F, 0.005, 1, 24, 0, false, 40.0F, 0.8F));
    public static final RegistryObject<Item> CHAKRAM = returning("chakram",
            new ThrowingWeaponItem.ThrowStats(ThrowingWeaponItem.Mode.RETURNING,
                    12.0F, 1.4F, 2.5F, 0.01, 4, 36, 0, false, 50.0F, 0.9F));
    // fix421: 特殊ブーメラン3種 (供給SAO-Special-3.zip、テクスチャ
    // 無改変)。素材ブーメランより上位の戻ってくる投擲武器 (数値仮)。
    // 入手経路未定・レシピなし。
    public static final RegistryObject<Item> SILVER_ECLIPSE_BOOMERANG =
            returning("silver_eclipse_boomerang",
                    new ThrowingWeaponItem.ThrowStats(
                            ThrowingWeaponItem.Mode.RETURNING,
                            10.0F, 1.4F, 2.2F, 0.005, 3, 30, 0, false,
                            45.0F, 0.85F));
    public static final RegistryObject<Item> CRIMSON_FANG_BOOMERANG =
            returning("crimson_fang_boomerang",
                    new ThrowingWeaponItem.ThrowStats(
                            ThrowingWeaponItem.Mode.RETURNING,
                            12.0F, 1.3F, 2.0F, 0.005, 1, 28, 0, false,
                            40.0F, 0.85F));
    public static final RegistryObject<Item> AZURE_TALON_BOOMERANG =
            returning("azure_talon_boomerang",
                    new ThrowingWeaponItem.ThrowStats(
                            ThrowingWeaponItem.Mode.RETURNING,
                            10.0F, 1.5F, 2.4F, 0.005, 2, 30, 0, false,
                            45.0F, 0.85F));
    public static final RegistryObject<Item> KITCHEN_KNIFE = weapon("kitchen_knife", "KNIFE", 6.0F, -1.4F);
    public static final RegistryObject<Item> INCISIVE_KITCHEN_KNIFE = weapon("incisive_kitchen_knife", "KNIFE", 6.0F, -1.4F);
    public static final RegistryObject<Item> GREATSWORD = weapon("greatsword", "GREATSWORD", 10.0F, -2.8F);
    // fix132: フラグ・オブ・バラーは武器ではなく設置型オブジェクト。
    // ソードスキルなし。設置で300mバフ、ギルド設定でメンバー専用。
    public static final RegistryObject<Item> FLAG_OF_VALOR = flagOfValor();
    public static final RegistryObject<Item> CROSS_SPEAR = weapon("cross_spear", "LANCE", 8.0F, -2.6F);
    public static final RegistryObject<Item> JUMONJI_YARI = weapon("jumonji_yari", "LANCE", 8.0F, -2.6F);
    // fix378: ギルティソーンは槍ではなく一応剣。カテゴリSWORD
    // (片手剣熟練度・二刀流可)、16x16テクスチャ、説明欄に
    // 製作者：グリセルダ (AbilitySwordItem / StaciaScreen)。
    // 専用ソードスキル「リヴォーブ・アーツ」は維持 (SaopSkills)。
    public static final RegistryObject<Item> GUILTY_THORN = weapon("guilty_thorn", "SWORD", 8.0F, -2.4F);
    // fix400: エクスキャリバー (ユニークアイテム)。妖精王オベイロンが
    // 世界樹最上階で構え、倒すとドロップする (SaoCharacterEntity)。
    // レシピなし。ソードスキルはヴォーパル・ストライク (SaopSkills)。
    public static final RegistryObject<Item> EXCALIBUR = weapon("excalibur", "SWORD", 10.0F, -2.4F);
    // fix414: 「An Incarnate of the Radius」(ユニークアイテム)。
    // fix426: 大剣ではなく片手剣扱い (カテゴリSWORD・片手剣
    // 熟練度)。fix429: ただしオフハンド・二刀流不可。
    // 攻撃力12 (仮)、
    // 入手経路未定・レシピなし。
    // ソードスキルはアバランシュ (SaopSkills)。
    // fix416: 効果はオブジェクト・イレイサー・ツールと同じ消去だが
    // サバイバルでも使え、アインクラッドのボスモンスターにのみ有効
    // (RadiusIncarnateItem。ヒースクリフ/ユウキ/オベイロン/
    // デスガン等のキャラクター・NPCは除外)。
    public static final RegistryObject<Item> AN_INCARNATE_OF_THE_RADIUS =
            radiusIncarnate();
    // fix486: 新規ユニークアイテム5種 (ユーザー供給グラフィック)。
    // 槍4種はカテゴリLANCE (槍熟練度・槍ソードスキル
    // ヘリカル・トワイス、SaopSkills)、デスガンのレイピア
    // (エストック) はカテゴリRAPIER (最上位階層
    // フラッシング・ペネトレイター)。攻撃力はユニーク帯の仮数値
    // (表示攻撃力 = 1 + bonus)。槍4種の入手経路は未定
    // (クリエイティブのみ)、デスガンのレイピアはデスガンNPCが
    // オフハンドに構え、敵対デスガンを倒すとドロップする
    // (SaoNpcEntity)。
    public static final RegistryObject<Item> GAE_BOLG =
            weapon("gae_bolg", "LANCE", 9.0F, -2.6F);
    public static final RegistryObject<Item> SPEAR_THE_GUNGNIR =
            weapon("spear_the_gungnir", "LANCE", 9.0F, -2.6F);
    public static final RegistryObject<Item> GAE_JARG =
            weapon("gae_jarg", "LANCE", 9.0F, -2.6F);
    public static final RegistryObject<Item> GAE_BOW =
            weapon("gae_bow", "LANCE", 9.0F, -2.6F);
    public static final RegistryObject<Item> DEATH_GUN_RAPIER =
            weapon("death_gun_rapier", "RAPIER", 8.0F, -1.8F);
    public static final RegistryObject<Item> IRON_SCYTHE = weapon("iron_scythe", "SCYTHE", 10.0F, -2.6F);
    // fix410: 素材武器41種。槍/大鎌/丸盾/ダガー/大剣/刀は
    // 木・石・鉄・金・ダイヤ・ネザライトの6段、ブーメランは
    // 石〜ネザライトの5段。素材ティアの耐久・修理・攻撃ボーナス
    // (金は弱く速い素材のまま)。大剣は両手剣枠 (WeaponCategories)。
    // 鉄の大鎌だけ vanilla_iron_scythe (iron_scythe は
    // アイアン・サイズが使用中、vanilla_iron_rapier と同じ扱い)。
    public static final RegistryObject<Item> WOODEN_SPEAR = materialWeapon("wooden_spear", "LANCE", Tiers.WOOD, 4, -2.6F);
    public static final RegistryObject<Item> STONE_SPEAR = materialWeapon("stone_spear", "LANCE", Tiers.STONE, 4, -2.6F);
    public static final RegistryObject<Item> IRON_SPEAR = materialWeapon("iron_spear", "LANCE", Tiers.IRON, 4, -2.6F);
    public static final RegistryObject<Item> GOLDEN_SPEAR = materialWeapon("golden_spear", "LANCE", Tiers.GOLD, 4, -2.6F);
    public static final RegistryObject<Item> DIAMOND_SPEAR = materialWeapon("diamond_spear", "LANCE", Tiers.DIAMOND, 4, -2.6F);
    public static final RegistryObject<Item> NETHERITE_SPEAR = materialWeapon("netherite_spear", "LANCE", Tiers.NETHERITE, 4, -2.6F);
    public static final RegistryObject<Item> WOODEN_SCYTHE = materialWeapon("wooden_scythe", "SCYTHE", Tiers.WOOD, 6, -2.8F);
    public static final RegistryObject<Item> STONE_SCYTHE = materialWeapon("stone_scythe", "SCYTHE", Tiers.STONE, 6, -2.8F);
    public static final RegistryObject<Item> VANILLA_IRON_SCYTHE = materialWeapon("vanilla_iron_scythe", "SCYTHE", Tiers.IRON, 6, -2.8F);
    public static final RegistryObject<Item> GOLDEN_SCYTHE = materialWeapon("golden_scythe", "SCYTHE", Tiers.GOLD, 6, -2.8F);
    public static final RegistryObject<Item> DIAMOND_SCYTHE = materialWeapon("diamond_scythe", "SCYTHE", Tiers.DIAMOND, 6, -2.8F);
    public static final RegistryObject<Item> NETHERITE_SCYTHE = materialWeapon("netherite_scythe", "SCYTHE", Tiers.NETHERITE, 6, -2.8F);
    public static final RegistryObject<Item> WOODEN_ROUND_SHIELD = roundShield("wooden_round_shield", Tiers.WOOD);
    public static final RegistryObject<Item> STONE_ROUND_SHIELD = roundShield("stone_round_shield", Tiers.STONE);
    public static final RegistryObject<Item> IRON_ROUND_SHIELD = roundShield("iron_round_shield", Tiers.IRON);
    public static final RegistryObject<Item> GOLDEN_ROUND_SHIELD = roundShield("golden_round_shield", Tiers.GOLD);
    public static final RegistryObject<Item> DIAMOND_ROUND_SHIELD = roundShield("diamond_round_shield", Tiers.DIAMOND);
    public static final RegistryObject<Item> NETHERITE_ROUND_SHIELD = roundShield("netherite_round_shield", Tiers.NETHERITE);
    public static final RegistryObject<Item> WOODEN_DAGGER = materialWeapon("wooden_dagger", "DAGGER", Tiers.WOOD, 2, -1.2F);
    public static final RegistryObject<Item> STONE_DAGGER = materialWeapon("stone_dagger", "DAGGER", Tiers.STONE, 2, -1.2F);
    public static final RegistryObject<Item> IRON_DAGGER = materialWeapon("iron_dagger", "DAGGER", Tiers.IRON, 2, -1.2F);
    public static final RegistryObject<Item> GOLDEN_DAGGER = materialWeapon("golden_dagger", "DAGGER", Tiers.GOLD, 2, -1.2F);
    public static final RegistryObject<Item> DIAMOND_DAGGER = materialWeapon("diamond_dagger", "DAGGER", Tiers.DIAMOND, 2, -1.2F);
    public static final RegistryObject<Item> NETHERITE_DAGGER = materialWeapon("netherite_dagger", "DAGGER", Tiers.NETHERITE, 2, -1.2F);
    public static final RegistryObject<Item> WOODEN_GREATSWORD = materialWeapon("wooden_greatsword", "GREATSWORD", Tiers.WOOD, 6, -2.8F);
    public static final RegistryObject<Item> STONE_GREATSWORD = materialWeapon("stone_greatsword", "GREATSWORD", Tiers.STONE, 6, -2.8F);
    public static final RegistryObject<Item> IRON_GREATSWORD = materialWeapon("iron_greatsword", "GREATSWORD", Tiers.IRON, 6, -2.8F);
    public static final RegistryObject<Item> GOLDEN_GREATSWORD = materialWeapon("golden_greatsword", "GREATSWORD", Tiers.GOLD, 6, -2.8F);
    public static final RegistryObject<Item> DIAMOND_GREATSWORD = materialWeapon("diamond_greatsword", "GREATSWORD", Tiers.DIAMOND, 6, -2.8F);
    public static final RegistryObject<Item> NETHERITE_GREATSWORD = materialWeapon("netherite_greatsword", "GREATSWORD", Tiers.NETHERITE, 6, -2.8F);
    public static final RegistryObject<Item> STONE_BOOMERANG = materialBoomerang("stone_boomerang", Tiers.STONE);
    public static final RegistryObject<Item> IRON_BOOMERANG = materialBoomerang("iron_boomerang", Tiers.IRON);
    public static final RegistryObject<Item> GOLDEN_BOOMERANG = materialBoomerang("golden_boomerang", Tiers.GOLD);
    public static final RegistryObject<Item> DIAMOND_BOOMERANG = materialBoomerang("diamond_boomerang", Tiers.DIAMOND);
    public static final RegistryObject<Item> NETHERITE_BOOMERANG = materialBoomerang("netherite_boomerang", Tiers.NETHERITE);
    public static final RegistryObject<Item> WOODEN_KATANA = materialWeapon("wooden_katana", "KATANA", Tiers.WOOD, 4, -2.2F);
    public static final RegistryObject<Item> STONE_KATANA = materialWeapon("stone_katana", "KATANA", Tiers.STONE, 4, -2.2F);
    public static final RegistryObject<Item> IRON_KATANA = materialWeapon("iron_katana", "KATANA", Tiers.IRON, 4, -2.2F);
    public static final RegistryObject<Item> GOLDEN_KATANA = materialWeapon("golden_katana", "KATANA", Tiers.GOLD, 4, -2.2F);
    public static final RegistryObject<Item> DIAMOND_KATANA = materialWeapon("diamond_katana", "KATANA", Tiers.DIAMOND, 4, -2.2F);
    public static final RegistryObject<Item> NETHERITE_KATANA = materialWeapon("netherite_katana", "KATANA", Tiers.NETHERITE, 4, -2.2F);
    // fix134: ヴァリアブル・シックル (unique item). No sword skill.
    // fix299: right-click hold charges; on release only the blade
    // head extends toward the enemy on a chain while the handle
    // stays in the hand, pierces, then retracts into the handle
    // (ThrowingWeaponItem blade-only mode). Category SCYTHE keeps
    // the scythe combo and excludes dual wield / X single-shoot.
    public static final RegistryObject<Item> VARIABLE_SICKLE = variableSickle();
    // fix185: オブジェクト・イレイザー・ツール. Creative-only admin
    // sword: no recipe/loot/trade, creative tab only. Blade always
    // wreathed in flame; a creative player's hit erases the target
    // (ObjectEraserToolItem). Category GREATSWORD for the held model
    // and アバランシュ charge skill. (fix352: restored after fix345
    // removed it by mistake; the greatsword object_eraser is gone.)
    public static final RegistryObject<Item> OBJECT_ERASER_TOOL =
            objectEraserTool();

    private static RegistryObject<Item> radiusIncarnate() {
        CATEGORY.put("an_incarnate_of_the_radius", "SWORD");
        RegistryObject<Item> obj = ITEMS.register(
                "an_incarnate_of_the_radius",
                () -> new RadiusIncarnateItem(tier(),
                        new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> objectEraserTool() {
        CATEGORY.put("object_eraser_tool", "GREATSWORD");
        RegistryObject<Item> obj = ITEMS.register("object_eraser_tool",
                () -> new ObjectEraserToolItem(tier(),
                        new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> variableSickle() {
        CATEGORY.put("variable_sickle", "SCYTHE");
        RegistryObject<Item> obj = ITEMS.register("variable_sickle",
                () -> new ReturningThrowingWeaponItem(tier(), 8, -2.6F,
                        new Item.Properties(),
                        new ThrowingWeaponItem.ThrowStats(
                                ThrowingWeaponItem.Mode.RETURNING,
                                16.0F, 1.2F, 1.6F, 0.002, 3, 40, 10,
                                false, 0.0F, 1.2F)));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> flagOfValor() {
        CATEGORY.put("flag_of_valor", "FLAG");
        RegistryObject<Item> obj = ITEMS.register("flag_of_valor",
                () -> new FlagOfValorItem(ModBlocks.FLAG_OF_VALOR.get(),
                        new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> mateChopper() {
        CATEGORY.put("mate_chopper", "DAGGER");
        RegistryObject<Item> obj = ITEMS.register("mate_chopper",
                () -> new MateChopperItem(tier(), new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> hammer(String id, int attack) {
        return hammer(id, attack, false);
    }

    private static RegistryObject<Item> hammer(String id, int attack,
            boolean thunder) {
        CATEGORY.put(id, "HAMMER");
        RegistryObject<Item> obj = ITEMS.register(id,
                () -> new HammerItem(tier(), attack, -3.0F,
                        new Item.Properties(), thunder));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> heroShield(String id) {
        CATEGORY.put(id, "SHIELD");
        RegistryObject<Item> obj = ITEMS.register(id,
                () -> new OtherworldHeroShieldItem(
                        new Item.Properties().durability(1561)));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> shield(String id) {
        CATEGORY.put(id, "SHIELD");
        RegistryObject<Item> obj = ITEMS.register(id, () -> new LiberatorShieldItem(
                new Item.Properties().durability(1024)));
        ALL.add(obj);
        return obj;
    }

    private static Tier tier() {
        return new ForgeTier(3, 1024, 8.0F, 0.0F, 12,
                BlockTags.NEEDS_IRON_TOOL, () -> Ingredient.EMPTY);
    }

    private static RegistryObject<Item> weapon(String id, String category,
            float damageBonus, float attackSpeed) {
        CATEGORY.put(id, category);
        // Right-click hold charges the category ソードスキル.
        // fix253: damageBonus was previously ignored (every SAOP weapon
        // hit for 4); it is now the damage modifier, so displayed attack
        // = 1 base + damageBonus (tier bonus 0). Swords strengthened.
        RegistryObject<Item> obj = ITEMS.register(id, () -> new AbilitySwordItem(
                tier(), Math.round(damageBonus), attackSpeed,
                new Item.Properties()));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> materialRapier(String id, Tier tier) {
        CATEGORY.put(id, "RAPIER");
        // fix253: damage 2 + tier bonus (wood 1 / stone 2 / iron 3 / diamond 4 /
        // netherite 5), rapier speed; netherite is fire-resistant.
        Item.Properties props = new Item.Properties();
        if (tier == Tiers.NETHERITE) {
            props.fireResistant();
        }
        RegistryObject<Item> obj = ITEMS.register(id, () -> new AbilitySwordItem(
                tier, 2, -1.8F, props));
        ALL.add(obj);
        return obj;
    }

    /** fix410: 素材武器 (槍/大鎌/ダガー/大剣/刀). Damage =
     *  1 base + damage + tier bonus (wood/gold 0, stone 1, iron 2,
     *  diamond 3, netherite 4); netherite is fire-resistant. */
    private static RegistryObject<Item> materialWeapon(String id,
            String category, Tier tier, int damage, float attackSpeed) {
        CATEGORY.put(id, category);
        Item.Properties props = new Item.Properties();
        if (tier == Tiers.NETHERITE) {
            props.fireResistant();
        }
        RegistryObject<Item> obj = ITEMS.register(id, () -> new AbilitySwordItem(
                tier, damage, attackSpeed, props));
        ALL.add(obj);
        return obj;
    }

    /** fix410: 素材丸盾. Durability by material (仮), repair with the
     *  tier's repair ingredient; netherite is fire-resistant. */
    private static RegistryObject<Item> roundShield(String id, Tiers tier) {
        CATEGORY.put(id, "SHIELD");
        int durability = switch (tier) {
            case WOOD, GOLD -> 96;
            case STONE -> 160;
            case IRON -> 336;
            case DIAMOND -> 512;
            case NETHERITE -> 768;
        };
        Item.Properties props = new Item.Properties().durability(durability);
        if (tier == Tiers.NETHERITE) {
            props.fireResistant();
        }
        RegistryObject<Item> obj = ITEMS.register(id, () -> new RoundShieldItem(
                props, tier.getRepairIngredient()));
        ALL.add(obj);
        return obj;
    }

    /** fix410: 素材ブーメラン (石〜ネザライト). Returning throw like
     *  the plain ブーメラン, thrown damage by tier (仮: stone 5 /
     *  iron 6 / gold 5 / diamond 7 / netherite 8, pierce 1). */
    private static RegistryObject<Item> materialBoomerang(String id, Tiers tier) {
        CATEGORY.put(id, "THROWING");
        float thrown = switch (tier) {
            case STONE, GOLD -> 5.0F;
            case IRON -> 6.0F;
            case DIAMOND -> 7.0F;
            case NETHERITE -> 8.0F;
            case WOOD -> 4.0F;
        };
        Item.Properties props = new Item.Properties();
        if (tier == Tiers.NETHERITE) {
            props.fireResistant();
        }
        RegistryObject<Item> obj = ITEMS.register(id,
                () -> new ReturningThrowingWeaponItem(tier, 2, -1.4F, props,
                        new ThrowingWeaponItem.ThrowStats(
                                ThrowingWeaponItem.Mode.RETURNING,
                                thrown, 1.3F, 2.0F, 0.005, 1, 24, 0,
                                false, 40.0F, 0.8F)));
        ALL.add(obj);
        return obj;
    }

    private static ThrowingWeaponItem.ThrowStats stats(float damage, float speed,
            int cooldownTicks, boolean stickInBlock, float spin, float renderScale) {
        return new ThrowingWeaponItem.ThrowStats(ThrowingWeaponItem.Mode.CONSUMABLE,
                damage, speed, speed, 0.03, 0, 0, cooldownTicks, stickInBlock, spin, renderScale);
    }

    private static RegistryObject<Item> consumable(String id,
            ThrowingWeaponItem.ThrowStats stats, float meleeDamageBonus) {
        CATEGORY.put(id, "THROWING");
        RegistryObject<Item> obj = ITEMS.register(id, () -> new ConsumableThrowingWeaponItem(
                new Item.Properties(), stats, meleeDamageBonus, -1.4F));
        ALL.add(obj);
        return obj;
    }

    private static RegistryObject<Item> returning(String id,
            ThrowingWeaponItem.ThrowStats stats) {
        CATEGORY.put(id, "THROWING");
        RegistryObject<Item> obj = ITEMS.register(id, () -> new ReturningThrowingWeaponItem(
                tier(), 3, -1.4F, new Item.Properties(), stats));
        ALL.add(obj);
        return obj;
    }
}
