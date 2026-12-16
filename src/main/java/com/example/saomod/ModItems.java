package com.example.saomod;

import com.example.saomod.item.AbilityBowItem;
import com.example.saomod.item.AbilitySwordItem;
import com.example.saomod.item.BlueRoseSwordItem;
import com.example.saomod.item.ColBagItem;
import com.example.saomod.item.CrystalItem;
import com.example.saomod.item.EnhanceCrystalItem;
import com.example.saomod.item.FamiliarHeartItem;
import com.example.saomod.item.PneumaFlowerItem;
import com.example.saomod.item.FlameBowItem;
import com.example.saomod.item.OliveSwordItem;
import com.example.saomod.item.GunItem;
import com.example.saomod.item.GunSkinTicketItem;
import com.example.saomod.item.AmuSphereItem;
import com.example.saomod.item.NerveGearItem;
import com.example.saomod.item.TheSeedItem;
import com.example.saomod.item.RedRoseSwordItem;
import com.example.saomod.item.SilvaryEternityItem;
import com.example.saomod.item.ReturningThrowingWeaponItem;
import com.example.saomod.item.ThrowingWeaponItem;
import com.example.saomod.item.WeaponDisplayBlockItem;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.ForgeTier;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SaoMod.MOD_ID);

    // Placeholder tiers. uses=0 means the item is not damageable (infinite durability).
    private static Tier tier(int uses, float speed, float damageBonus, int enchantability) {
        return new ForgeTier(4, uses, speed, damageBonus, enchantability,
                BlockTags.NEEDS_DIAMOND_TOOL, () -> Ingredient.EMPTY);
    }

    // Right-click hold charges 武装完全支配術 (concept) / ソードスキル (base).
    private static RegistryObject<Item> sword(String id, float damageBonus, float attackSpeed) {
        return ITEMS.register(id, () -> new AbilitySwordItem(
                tier(2031, 9.0F, damageBonus, 15), 3, attackSpeed,
                new Item.Properties().fireResistant()));
    }

    private static RegistryObject<Item> simple(String id) {
        return ITEMS.register(id, () -> new Item(new Item.Properties()));
    }

    // ---- Concept weapons (14) ----
    // fix253: swords strengthened (+2 damageBonus each, total attack
    // = 1 base + 3 modifier + bonus); guns weakened in ModGunItems.
    public static final RegistryObject<Item> NIGHT_SKY_SWORD = sword("night_sky_sword", 8.0F, -2.4F);
    public static final RegistryObject<Item> BLUE_ROSE_SWORD = ITEMS.register("blue_rose_sword",
            () -> new BlueRoseSwordItem(tier(2031, 9.0F, 7.0F, 15), 3, -2.2F,
                    new Item.Properties().fireResistant()));
    // fix309: 赤薔薇は能力なし・攻撃力24 (1 base + 3 modifier + 20 bonus)、
    // メインハンドに持つと常時心意 (段階3)。
    public static final RegistryObject<Item> RED_ROSE_SWORD = ITEMS.register("red_rose_sword",
            () -> new RedRoseSwordItem(tier(2031, 9.0F, 20.0F, 15), 3, -2.2F,
                    new Item.Properties().fireResistant()));
    public static final RegistryObject<Item> FRAGRANT_OLIVE_SWORD = ITEMS.register(
            "fragrant_olive_sword",
            () -> new OliveSwordItem(tier(2031, 9.0F, 7.0F, 15), 3, -2.2F,
                    new Item.Properties().fireResistant()));
    public static final RegistryObject<Item> TIME_PIERCING_SWORD = sword("time_piercing_sword", 6.0F, -1.9F);
    public static final RegistryObject<Item> HEAVEN_PIERCING_SWORD = sword("heaven_piercing_sword", 6.0F, -1.9F);
    // 熾焔弓 (fix41): real flame bow; X = 武装完全支配術 (Infinity +
    // arrow rain), no 記憶解放術.
    public static final RegistryObject<Item> SCORCHING_FLAME_BOW = ITEMS.register("scorching_flame_bow",
            () -> new FlameBowItem(new Item.Properties().durability(2031).fireResistant()));
    public static final RegistryObject<Item> BLACK_LILY_SWORD = sword("black_lily_sword", 6.0F, -1.6F);
    // 雙翼刃: concept weapon exception (right-click hold = throw, so
    // X = 武装完全支配術, X again while active = 記憶解放術) that is also a
    // charge-thrown returning blade on right-click. fix253: thrown
    // damage 15 (was 12), pierces 6 entities outbound (and again on return).
    public static final RegistryObject<Item> TWIN_WING_BLADE = ITEMS.register("twin_wing_blade",
            () -> new ReturningThrowingWeaponItem(tier(2031, 9.0F, 5.0F, 15), 3, -1.4F,
                    new Item.Properties().fireResistant(),
                    new ThrowingWeaponItem.ThrowStats(ThrowingWeaponItem.Mode.RETURNING,
                            15.0F, 1.5F, 2.7F, 0.01, 6, 40, 0, false, 45.0F, 1.1F)));
    public static final RegistryObject<Item> FROST_SCALE_WHIP = sword("frost_scale_whip", 5.0F, -1.8F);
    // Radiant Light: infinite durability (tier uses = 0), thin rapier.
    public static final RegistryObject<Item> RADIANT_LIGHT = ITEMS.register("radiant_light",
            () -> new AbilitySwordItem(tier(0, 10.0F, 8.0F, 20), 3, -1.8F,
                    new Item.Properties().fireResistant()));
    // Annihilate Ray: bow-shaped; right-click hold charges 武装完全支配術.
    public static final RegistryObject<Item> ANNIHILATE_RAY = ITEMS.register("annihilate_ray",
            () -> new AbilityBowItem(new Item.Properties().durability(2031).fireResistant()));
    public static final RegistryObject<Item> VERDURAS_ANIMA = sword("verduras_anima", 8.0F, -2.0F);
    // シルヴァリー・エタニティ: 4形態 (剣/刀/レイピア/杖, Xキーで切替, fix41).
    public static final RegistryObject<Item> SILVARY_ETERNITY = ITEMS.register(
            "silvary_eternity",
            () -> new SilvaryEternityItem(tier(2031, 9.0F, 10.0F, 15), 3, -2.4F,
                    new Item.Properties().fireResistant()));

    // ---- Base weapons (acquisition TBD; creative only in phase 1) ----
    public static final RegistryObject<Item> LAMBENT_LIGHT = sword("lambent_light", 6.0F, -1.8F);
    // ヘカートⅡ: anti-materiel rifle. Must be a GunItem (not the old bow
    // placeholder) so ADS / bullet circle / prediction line / magazine /
    // reload / 3D held model all apply like the other GGO guns (fix11).
    // Stats match the other ANTIMATERIEL guns (placeholder), .50 BMG ammo.
    public static final RegistryObject<Item> HECATE_II = ITEMS.register("hecate_ii",
            () -> new GunItem(new Item.Properties().durability(1024),
                    GunItem.GunClass.ANTIMATERIEL, 26.0F, 45, 0.4F, 1, 160.0,
                    "ammo_50bmg"));
    public static final RegistryObject<Item> SWEEP_SABER = sword("sweep_saber", 6.0F, -2.0F);

    // ---- Materials ----
    public static final RegistryObject<Item> GIGAS_CEDAR_LOG = simple("gigas_cedar_log");
    public static final RegistryObject<Item> GIGAS_CEDAR_INGOT = simple("gigas_cedar_ingot");
    public static final RegistryObject<Item> FRAGRANT_OLIVE_LOG = simple("fragrant_olive_log");
    public static final RegistryObject<Item> SYSTEM_CLOCK_NEEDLE = simple("system_clock_needle");
    public static final RegistryObject<Item> LARGE_MIRROR = simple("large_mirror");
    public static final RegistryObject<Item> LARGE_MIRROR_INGOT = simple("large_mirror_ingot");
    public static final RegistryObject<Item> BLACK_LILY = simple("black_lily");
    public static final RegistryObject<Item> BLACK_IRON_INGOT = simple("black_iron_ingot");
    public static final RegistryObject<Item> SA_CORE = simple("sa_core");
    public static final RegistryObject<Item> CRYSTALLITE_INGOT = simple("crystallite_ingot");
    // fix166: GGO currency spent at the 総督府 shops (GgoMerchantEntity).
    public static final RegistryObject<Item> CREDIT = simple("credit");
    // fix490: コル袋 (itemised Col; amount in NBT, 1 bag = 1 slot).
    public static final RegistryObject<Item> COL_BAG =
            ITEMS.register("col_bag",
                    () -> new ColBagItem(new Item.Properties()
                            .stacksTo(1)
                            .rarity(Rarity.UNCOMMON)));
    // fix359: 銃スキン ticket dropped by the 武装集団 camp gunmen;
    // right-click with a gun in the offhand to apply its skin.
    public static final RegistryObject<Item> GUN_SKIN_TICKET =
            ITEMS.register("gun_skin_ticket",
                    () -> new GunSkinTicketItem(
                            new Item.Properties().stacksTo(16)));
    // fix367: SAOの結晶アイテム3種（転移=青／回復=桃／解毒=緑）。
    // 右クリックで1個消費。入手経路は未定（クリエイティブタブ）。
    public static final RegistryObject<Item> TRANSFER_CRYSTAL =
            ITEMS.register("transfer_crystal",
                    () -> new CrystalItem(new Item.Properties()
                            .stacksTo(16).rarity(Rarity.RARE),
                            CrystalItem.Kind.TRANSFER));
    public static final RegistryObject<Item> HEALING_CRYSTAL =
            ITEMS.register("healing_crystal",
                    () -> new CrystalItem(new Item.Properties()
                            .stacksTo(16).rarity(Rarity.UNCOMMON),
                            CrystalItem.Kind.HEALING));
    public static final RegistryObject<Item> ANTIDOTE_CRYSTAL =
            ITEMS.register("antidote_crystal",
                    () -> new CrystalItem(new Item.Properties()
                            .stacksTo(16).rarity(Rarity.UNCOMMON),
                            CrystalItem.Kind.ANTIDOTE));
    // fix487: 強化結晶 (weapon plus enhancement material, one
    // per attempt at アインクラッドの鍛冶台, success or failure).
    public static final RegistryObject<Item> ENHANCE_CRYSTAL =
            ITEMS.register("enhance_crystal",
                    () -> new EnhanceCrystalItem(new Item.Properties()
                            .rarity(Rarity.UNCOMMON)));
    // fix435: プネウマの花 (47層思い出の丘の石碑、1日1個) と
    // ○○の心 (死んだ使い魔。フローラ使用後1分以内に使うと蘇生)。
    public static final RegistryObject<Item> PNEUMA_FLOWER =
            ITEMS.register("pneuma_flower",
                    () -> new PneumaFlowerItem(new Item.Properties()
                            .stacksTo(16).rarity(Rarity.EPIC)
                            .fireResistant()));
    public static final RegistryObject<Item> FAMILIAR_HEART =
            ITEMS.register("familiar_heart",
                    () -> new FamiliarHeartItem(new Item.Properties()
                            .stacksTo(1).rarity(Rarity.EPIC)
                            .fireResistant()));
    // fix332: 白竜のうんこ -- dropped by breaking the 白竜の排泄物
    // ブロック inside the floor-55 ice dragon's nest.
    public static final RegistryObject<Item> WHITE_WYRM_DUNG =
            simple("white_wyrm_dung");

    // ---- Block items ----
    // fix459/fix489: display name アインクラッドの鍛冶台 (id
    // kept for save compatibility). SAO weapon crafting is done
    // at this table. リズベットの鍛冶台 is a separate item below
    // (same function for now, pink-line UI, creative only).
    public static final RegistryObject<Item> LISBETH_ANVIL = ITEMS.register("lisbeth_anvil",
            () -> new BlockItem(ModBlocks.LISBETH_ANVIL.get(), new Item.Properties()) {
                @Override
                public void appendHoverText(ItemStack stack, @Nullable Level level,
                                            List<Component> tooltip, TooltipFlag flag) {
                    tooltip.add(Component.literal("SAO武器のクラフトはこの鍛冶台で")
                            .withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });
    public static final RegistryObject<Item> LISBETH_FORGE_TABLE =
            ITEMS.register("lisbeth_forge_table",
                    () -> new BlockItem(ModBlocks.LISBETH_FORGE_TABLE.get(),
                            new Item.Properties()) {
                        @Override
                        public void appendHoverText(ItemStack stack,
                                @Nullable Level level,
                                List<Component> tooltip,
                                TooltipFlag flag) {
                            tooltip.add(Component.literal(
                                    "リズベット専用の鍛冶台")
                                    .withStyle(net.minecraft.ChatFormatting
                                            .LIGHT_PURPLE));
                        }
                    });
    public static final RegistryObject<Item> LISBETH_FURNACE = ITEMS.register("lisbeth_furnace",
            () -> new BlockItem(ModBlocks.LISBETH_FURNACE.get(), new Item.Properties()));
    public static final RegistryObject<Item> LISBETH_FORGE_FURNACE =
            ITEMS.register("lisbeth_forge_furnace",
                    () -> new BlockItem(
                            ModBlocks.LISBETH_FORGE_FURNACE.get(),
                            new Item.Properties()) {
                        @Override
                        public void appendHoverText(ItemStack stack,
                                @Nullable Level level,
                                List<Component> tooltip,
                                TooltipFlag flag) {
                            tooltip.add(Component.literal(
                                    "リズベット専用の炉")
                                    .withStyle(net.minecraft.ChatFormatting
                                            .LIGHT_PURPLE));
                        }
                    });
    // fix171: 総督府 equipment workbench （装備強化施設）.
    public static final RegistryObject<Item> GGO_WORKBENCH = ITEMS.register("ggo_workbench",
            () -> new BlockItem(ModBlocks.GGO_WORKBENCH.get(), new Item.Properties()));
    // fix490: 総督府・両替機 (fixed installation, no recipe;
    // item exists for creative placement).
    public static final RegistryObject<Item> COL_EXCHANGE_MACHINE =
            ITEMS.register("col_exchange_machine",
                    () -> new BlockItem(
                            ModBlocks.COL_EXCHANGE_MACHINE.get(),
                            new Item.Properties()));
    // fix496: 総督府レンタルターミナル (creative / craft).
    public static final RegistryObject<Item>
            VEHICLE_RENTAL_TERMINAL = ITEMS.register(
                    "vehicle_rental_terminal",
                    () -> new BlockItem(
                            ModBlocks.VEHICLE_RENTAL_TERMINAL.get(),
                            new Item.Properties()) {
                        @Override
                        public void appendHoverText(ItemStack stack,
                                @Nullable Level level,
                                List<Component> tooltip,
                                TooltipFlag flag) {
                            tooltip.add(Component.literal(
                                    "クレジットでバギー／バイク／機械馬を借りる")
                                    .withStyle(net.minecraft
                                            .ChatFormatting.GRAY));
                        }
                    });
    // fix491: weapon displays (pedestal / rack / wall /
    // showcase / tabletop; see WeaponDisplayBlock).
    public static final RegistryObject<Item> WEAPON_PEDESTAL =
            ITEMS.register("weapon_pedestal", () -> new WeaponDisplayBlockItem(
                    ModBlocks.WEAPON_PEDESTAL.get(), new Item.Properties()));
    public static final RegistryObject<Item> ROTATING_WEAPON_PEDESTAL =
            ITEMS.register("rotating_weapon_pedestal", () -> new WeaponDisplayBlockItem(
                    ModBlocks.ROTATING_WEAPON_PEDESTAL.get(), new Item.Properties()));
    public static final RegistryObject<Item> WEAPON_RACK =
            ITEMS.register("weapon_rack", () -> new WeaponDisplayBlockItem(
                    ModBlocks.WEAPON_RACK.get(), new Item.Properties()));
    public static final RegistryObject<Item> TWO_TIER_WEAPON_RACK =
            ITEMS.register("two_tier_weapon_rack", () -> new WeaponDisplayBlockItem(
                    ModBlocks.TWO_TIER_WEAPON_RACK.get(), new Item.Properties()));
    public static final RegistryObject<Item> VERTICAL_WEAPON_STAND =
            ITEMS.register("vertical_weapon_stand", () -> new WeaponDisplayBlockItem(
                    ModBlocks.VERTICAL_WEAPON_STAND.get(), new Item.Properties()));
    public static final RegistryObject<Item> TABLETOP_WEAPON_STAND =
            ITEMS.register("tabletop_weapon_stand", () -> new WeaponDisplayBlockItem(
                    ModBlocks.TABLETOP_WEAPON_STAND.get(), new Item.Properties()));
    public static final RegistryObject<Item> WALL_WEAPON_MOUNT =
            ITEMS.register("wall_weapon_mount", () -> new WeaponDisplayBlockItem(
                    ModBlocks.WALL_WEAPON_MOUNT.get(), new Item.Properties()));
    public static final RegistryObject<Item> WALL_WEAPON_RAIL =
            ITEMS.register("wall_weapon_rail", () -> new WeaponDisplayBlockItem(
                    ModBlocks.WALL_WEAPON_RAIL.get(), new Item.Properties()));
    public static final RegistryObject<Item> WALL_WEAPON_HOOK =
            ITEMS.register("wall_weapon_hook", () -> new WeaponDisplayBlockItem(
                    ModBlocks.WALL_WEAPON_HOOK.get(), new Item.Properties()));
    public static final RegistryObject<Item> GLASS_SHOWCASE_COUNTER =
            ITEMS.register("glass_showcase_counter", () -> new WeaponDisplayBlockItem(
                    ModBlocks.GLASS_SHOWCASE_COUNTER.get(), new Item.Properties()));
    public static final RegistryObject<Item> GLASS_SHOWCASE_VERTICAL =
            ITEMS.register("glass_showcase_vertical", () -> new WeaponDisplayBlockItem(
                    ModBlocks.GLASS_SHOWCASE_VERTICAL.get(), new Item.Properties()));
    public static final RegistryObject<Item> GLASS_SHOWCASE_CUBE =
            ITEMS.register("glass_showcase_cube", () -> new WeaponDisplayBlockItem(
                    ModBlocks.GLASS_SHOWCASE_CUBE.get(), new Item.Properties()));
    // fix492: 吊り型・店旗 (player shop flag; wall / ceiling).
    public static final RegistryObject<Item> SHOP_FLAG =
            ITEMS.register("shop_flag",
                    () -> new BlockItem(ModBlocks.SHOP_FLAG.get(),
                            new Item.Properties()) {
                        @Override
                        public void appendHoverText(ItemStack stack,
                                @Nullable Level level,
                                List<Component> tooltip,
                                TooltipFlag flag) {
                            tooltip.add(Component.literal(
                                    "壁か天井に吊る。範囲内の値付け展示が売れる")
                                    .withStyle(net.minecraft
                                            .ChatFormatting.GRAY));
                            tooltip.add(Component.literal(
                                    "展示はコル袋を持って右クリックで値付け")
                                    .withStyle(net.minecraft
                                            .ChatFormatting.GRAY));
                        }
                    });

    // fix174: アインクラッド転移門 / 迷宮区の門.
    public static final RegistryObject<Item> AINCRAD_GATE = ITEMS.register("aincrad_gate",
            () -> new BlockItem(ModBlocks.AINCRAD_GATE.get(), new Item.Properties()));
    public static final RegistryObject<Item> BOSS_GATE = ITEMS.register("boss_gate",
            () -> new BlockItem(ModBlocks.BOSS_GATE.get(), new Item.Properties()));
    // fix203: ダンジョンの壁 (Immortal Object). No recipe / drop;
    // the base variant is in the creative tab, the rest are
    // pick-block / give only.
    public static final RegistryObject<Item> DUNGEON_WALL = ITEMS.register("dungeon_wall",
            () -> new BlockItem(ModBlocks.DUNGEON_WALL.get(), new Item.Properties()));
    public static final RegistryObject<Item> DUNGEON_WALL_MOSSY = ITEMS.register("dungeon_wall_mossy",
            () -> new BlockItem(ModBlocks.DUNGEON_WALL_MOSSY.get(), new Item.Properties()));
    public static final RegistryObject<Item> DUNGEON_WALL_CRACKED = ITEMS.register("dungeon_wall_cracked",
            () -> new BlockItem(ModBlocks.DUNGEON_WALL_CRACKED.get(), new Item.Properties()));
    public static final RegistryObject<Item> DUNGEON_WALL_TERRACOTTA = ITEMS.register("dungeon_wall_terracotta",
            () -> new BlockItem(ModBlocks.DUNGEON_WALL_TERRACOTTA.get(), new Item.Properties()));
    public static final RegistryObject<Item> DUNGEON_WALL_MOSSY_COBBLESTONE = ITEMS.register("dungeon_wall_mossy_cobblestone",
            () -> new BlockItem(ModBlocks.DUNGEON_WALL_MOSSY_COBBLESTONE.get(), new Item.Properties()));
    public static final RegistryObject<Item> DUNGEON_WALL_PRISMARINE_BRICKS = ITEMS.register("dungeon_wall_prismarine_bricks",
            () -> new BlockItem(ModBlocks.DUNGEON_WALL_PRISMARINE_BRICKS.get(), new Item.Properties()));
    public static final RegistryObject<Item> DUNGEON_WALL_DARK_PRISMARINE = ITEMS.register("dungeon_wall_dark_prismarine",
            () -> new BlockItem(ModBlocks.DUNGEON_WALL_DARK_PRISMARINE.get(), new Item.Properties()));
    public static final RegistryObject<Item> DUNGEON_WALL_SMOOTH_QUARTZ = ITEMS.register("dungeon_wall_smooth_quartz",
            () -> new BlockItem(ModBlocks.DUNGEON_WALL_SMOOTH_QUARTZ.get(), new Item.Properties()));
    public static final RegistryObject<Item> DUNGEON_WALL_QUARTZ_BRICKS = ITEMS.register("dungeon_wall_quartz_bricks",
            () -> new BlockItem(ModBlocks.DUNGEON_WALL_QUARTZ_BRICKS.get(), new Item.Properties()));
    public static final RegistryObject<Item> DUNGEON_WALL_DEEPSLATE_TILES = ITEMS.register("dungeon_wall_deepslate_tiles",
            () -> new BlockItem(ModBlocks.DUNGEON_WALL_DEEPSLATE_TILES.get(), new Item.Properties()));
    // fix332: 白竜の排泄物ブロック (creative / pick-block; in the
    // nest it drops 白竜のうんこ when broken).
    public static final RegistryObject<Item> WHITE_WYRM_DUNG_BLOCK =
            ITEMS.register("white_wyrm_dung_block",
                    () -> new BlockItem(
                            ModBlocks.WHITE_WYRM_DUNG_BLOCK.get(),
                            new Item.Properties()));
    // fix177: ナーヴギア (right-click to dive into Aincrad).
    public static final RegistryObject<Item> NERVE_GEAR = ITEMS.register("nerve_gear",
            () -> new NerveGearItem(new Item.Properties().stacksTo(1).fireResistant()));
    // fix511: progression -- ザ・シード (Heathcliff drop),
    // アミュスフィア (nerve gear + seed, ALO/GGO select),
    // メディキュボイド (placed, all dimensions + UW).
    // None of the devices lose durability on use.
    public static final RegistryObject<Item> THE_SEED = ITEMS.register("the_seed",
            () -> new TheSeedItem(new Item.Properties().stacksTo(1).fireResistant()
                    .rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> AMU_SPHERE = ITEMS.register("amu_sphere",
            () -> new AmuSphereItem(new Item.Properties().stacksTo(1).fireResistant()));
    public static final RegistryObject<Item> MEDICUBOID = ITEMS.register("medicuboid",
            () -> new BlockItem(ModBlocks.MEDICUBOID.get(),
                    new Item.Properties().stacksTo(1).fireResistant()));
    public static final RegistryObject<Item> SYSTEM_CONSOLE = ITEMS.register("system_console",
            () -> new BlockItem(ModBlocks.SYSTEM_CONSOLE.get(),
                    new Item.Properties().stacksTo(1).fireResistant()));
}
