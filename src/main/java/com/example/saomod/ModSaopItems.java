package com.example.saomod;

import com.example.saomod.item.AbilitySwordItem;
import com.example.saomod.item.FlagOfValorItem;
import com.example.saomod.item.HammerItem;
import com.example.saomod.item.ConsumableThrowingWeaponItem;
import com.example.saomod.item.LiberatorShieldItem;
import com.example.saomod.item.MateChopperItem;
import com.example.saomod.item.ObjectEraserToolItem;
import com.example.saomod.item.ReturningThrowingWeaponItem;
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
    public static final RegistryObject<Item> IRON_SCYTHE = weapon("iron_scythe", "SCYTHE", 10.0F, -2.6F);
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
