package com.example.saomod.aincrad;

import com.example.saomod.ModBlocks;
import com.example.saomod.ModEntities;
import com.example.saomod.SaoMod;
import com.example.saomod.entity.BossEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

/**
 * fix174: アインクラッド別ディメンション (saomod:aincrad), 1-100層.
 * fix180: 各層差別化. Floor 1 reproduces the supplied reference
 * images (はじまりの街: concentric-circle transfer plaza, arched
 * colonnade, clock tower with bell + copper dome, 黒鉄宮 dome and
 * twin spires behind the plaza, colourful market stalls). Known
 * floors get their canonical theme/landmark (2=牛/テーブルマウンテン,
 * 3=森/巨大樹, 4=水路の都, 5=遺跡, 6=パズル, 47=花, 48=水車,
 * 55=鉄の都, 75=ローマ/コロシアム, 100=紅玉宮, ...). Unknown floors
 * still differ from their neighbours: palette, plaza shape, road
 * pattern, house count/roof, landmark feature, scatter and mob
 * roster are all derived per-floor, not just per 10-floor band.
 *
 * Layout: 100 floating-island discs, 10x10, centres 512 apart,
 * radius 48, surface y=64. Generation is versioned with a lodestone
 * marker under the transfer gate; pre-fix180 floors regenerate once
 * on next visit (island surface is rebuilt, so player builds on the
 * island itself are overwritten).
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class Aincrad {

    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(
            Registries.DIMENSION, new ResourceLocation(SaoMod.MOD_ID, "aincrad"));

    public static final String TAG_UNLOCKED = "saomod_aincrad_unlocked";
    public static final String TAG_FLOOR = "saomod_aincrad_floor";
    static final String TAG_AMBIENT = "saomod_aincrad_ambient";

    static final int SPACING = 512;
    static final int RADIUS = 48;
    static final int SURFACE_Y = 64;

    /** Fixed floor-name list (index 1-100). Edit here only. */
    static final String[] FLOOR_NAMES = new String[101];
    static {
        String[] known = {
            "1:はじまりの街", "2:ウルバス", "3:ズムフト", "4:ロービア",
            "5:カルルイン", "6:スタキオン", "8:フリーベン", "10:千蛇城",
            "11:タフト", "19:ラーベルグ", "20:ひだまりの森", "22:コラルの村",
            "24:パナレーゼ", "27:ロンバール", "28:狼ヶ原", "35:ミーシェ",
            "39:ノルフィレット", "47:フローリア", "48:リンダース",
            "49:ミュージェン", "50:アルゲード", "55:グランザム",
            "56:パニの村", "57:マーテン", "59:ダナク", "61:セルムブルグ",
            "74:カームデット", "75:コリニア", "100:紅玉宮",
        };
        for (int i = 1; i <= 100; i++) {
            FLOOR_NAMES[i] = "第" + i + "層";
        }
        for (String entry : known) {
            int sep = entry.indexOf(':');
            int floor = Integer.parseInt(entry.substring(0, sep));
            FLOOR_NAMES[floor] = "第" + floor + "層 " + entry.substring(sep + 1);
        }
    }

    public static String floorName(int floor) {
        return FLOOR_NAMES[Math.max(1, Math.min(100, floor))];
    }

    public static BlockPos center(int floor) {
        int idx = Math.max(1, Math.min(100, floor)) - 1;
        return new BlockPos((idx % 10) * SPACING, SURFACE_Y, (idx / 10) * SPACING);
    }

    /** Floor whose island contains (or is nearest to) a position. */
    public static int floorAt(BlockPos pos) {
        int col = Math.max(0, Math.min(9,
                Math.round(pos.getX() / (float) SPACING)));
        int row = Math.max(0, Math.min(9,
                Math.round(pos.getZ() / (float) SPACING)));
        return row * 10 + col + 1;
    }

    public static boolean isAincrad(Level level) {
        return level.dimension().equals(DIMENSION);
    }

    public static int unlocked(ServerPlayer player) {
        int value = player.getPersistentData().getInt(TAG_UNLOCKED);
        return value < 1 ? 1 : Math.min(100, value);
    }

    // ---- travel ----------------------------------------------------

    public static boolean teleportToFloor(ServerPlayer player, int floor) {
        floor = Math.max(1, Math.min(100, floor));
        if (!player.isCreative() && floor > unlocked(player)) {
            player.sendSystemMessage(Component.literal(
                    "§c" + floorName(floor) + "は未解放。ボスを倒して次層を解放しよう"));
            return false;
        }
        ServerLevel level = player.server.getLevel(DIMENSION);
        if (level == null) {
            player.sendSystemMessage(Component.literal(
                    "§cアインクラッド・ディメンションが見つからない"));
            return false;
        }
        ensureFloor(level, floor);
        BlockPos c = center(floor);
        player.teleportTo(level, c.getX() + 0.5, SURFACE_Y + 1.0,
                c.getZ() + 4.5, 180.0F, 0.0F);
        player.sendSystemMessage(Component.literal(
                "§b《アインクラッド》 " + floorName(floor)
                        + " §7- " + floorThemeLabel(floor)));
        return true;
    }

    public static void returnToOverworld(ServerPlayer player) {
        ServerLevel overworld = player.server.overworld();
        BlockPos spawn = player.getRespawnPosition();
        if (spawn == null || !Level.OVERWORLD.equals(player.getRespawnDimension())) {
            spawn = overworld.getSharedSpawnPos();
        }
        player.teleportTo(overworld, spawn.getX() + 0.5, spawn.getY() + 1.0,
                spawn.getZ() + 0.5, player.getYRot(), 0.0F);
        player.sendSystemMessage(Component.literal("§b現実世界へ帰還した"));
    }

    /** One-line theme shown on arrival; also documents each floor. */
    static String floorThemeLabel(int floor) {
        return switch (floor) {
            case 1 -> "転移門広場・黒鉄宮・市場のはじまりの街";
            case 2 -> "牛の層・テーブルマウンテンの街ウルバス";
            case 3 -> "森の層・巨大樹の街ズムフトと蜘蛛の洞窟";
            case 4 -> "水路の都ロービアとヨフェル城";
            case 5 -> "遺跡の街カルルインと地下墓地";
            case 6 -> "パズルの街スタキオンと星形の湖";
            case 8 -> "牧歌的なフリーベン";
            case 11 -> "レンガと石の街タフト";
            case 19 -> "ゴーストタウン、ラーベルグ";
            case 20 -> "昆虫のひだまりの森";
            case 22 -> "湖と森のコラルの村";
            case 27 -> "迷宮区ロンバール";
            case 28 -> "岩と狼の狼ヶ原";
            case 35 -> "白壁赤屋根のミーシェと迷いの森";
            case 39 -> "緑豊かな田舎町";
            case 47 -> "花の街フローリアと思い出の丘";
            case 48 -> "水車の街リンダース";
            case 49 -> "石造りのにぎやかなミュージェン";
            case 50 -> "迷路のような下町アルゲード";
            case 55 -> "鉄の都グランザムと西の雪山";
            case 56 -> "丘の要塞とパニの村";
            case 57 -> "観光客で賑わうマーテン";
            case 59 -> "高地の田舎町ダナク";
            case 61 -> "白亜の城塞都市セルムブルグ";
            case 65 -> "ホラーな古城迷宮";
            case 74 -> "岩山に囲まれたカームデット";
            case 75 -> "古代ローマ風コリニアとコロシアム";
            case 100 -> "紅玉宮";
            default -> BAND_NAMES[(floor - 1) / 10] + "・" + FEATURE_NAMES[featureFor(floor)];
        };
    }

    private static final String[] BAND_NAMES = {
        "草原", "砂漠", "岩山", "雪原", "ジャングル",
        "ネザー", "メサ", "キノコ", "深層", "エンド",
    };

    // Landmark feature ids.
    private static final int F_POND = 0, F_HILL = 1, F_RUINS = 2, F_FLOWERS = 3,
            F_CRYSTAL = 4, F_MARKET = 5, F_CHANNEL = 6, F_GIANT_TREE = 7,
            F_MAZE = 8, F_CASTLE = 9, F_GHOST = 10, F_PASTURE = 11,
            F_CROPS = 12, F_SPIRES = 13, F_MUSHROOM = 14, F_LAVA = 15;

    private static final String[] FEATURE_NAMES = {
        "湖", "丘", "遺跡", "花畑", "結晶", "市場", "水路", "巨木",
        "迷路", "城", "廃墟", "牧場", "畑", "尖塔", "キノコ", "溶岩",
    };

    /** Unknown floors rotate features so neighbours never match. */
    private static int featureFor(int floor) {
        return (floor * 7 + 3) % FEATURE_NAMES.length;
    }

    // ---- floor style -----------------------------------------------

    private static class Style {
        Block surface, sub, accent, wall, roof, road, plaza, log, leaves, lamp, edgeWall;
        int feature, houses, plazaR, plazaShape, roadPattern, trees, roofStyle;
    }

    /** Per-band base: surface, sub, accent, log, leaves. */
    private static final Block[][] THEMES = {
        {Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.COBBLESTONE, Blocks.OAK_LOG, Blocks.OAK_LEAVES},
        {Blocks.SAND, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.DEAD_BUSH, Blocks.CACTUS},
        {Blocks.STONE, Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES},
        {Blocks.SNOW_BLOCK, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES},
        {Blocks.GRASS_BLOCK, Blocks.MUD, Blocks.MOSSY_COBBLESTONE, Blocks.JUNGLE_LOG, Blocks.JUNGLE_LEAVES},
        {Blocks.NETHERRACK, Blocks.BASALT, Blocks.BLACKSTONE, Blocks.CRIMSON_STEM, Blocks.NETHER_WART_BLOCK},
        {Blocks.RED_SAND, Blocks.TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.ACACIA_LOG, Blocks.ACACIA_LEAVES},
        {Blocks.MYCELIUM, Blocks.PODZOL, Blocks.MOSSY_STONE_BRICKS, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_LEAVES},
        {Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.DEEPSLATE_BRICKS, Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES},
        {Blocks.END_STONE, Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK, Blocks.CHORUS_PLANT, Blocks.PURPUR_PILLAR},
    };

    private static final Block[] ROOF_VARIANTS = {
        Blocks.DARK_OAK_PLANKS, Blocks.BRICK_SLAB, Blocks.TERRACOTTA,
        Blocks.SPRUCE_PLANKS, Blocks.RED_TERRACOTTA, Blocks.OAK_PLANKS,
        Blocks.BLACKSTONE, Blocks.MUD_BRICKS, Blocks.CHERRY_PLANKS,
        Blocks.PURPUR_BLOCK, Blocks.COPPER_BLOCK, Blocks.DEEPSLATE_TILES,
    };

    private static final Block[] WALL_VARIANTS = {
        Blocks.WHITE_TERRACOTTA, Blocks.SANDSTONE, Blocks.STONE_BRICKS,
        Blocks.OAK_PLANKS, Blocks.BRICKS, Blocks.MUD_BRICKS,
        Blocks.SMOOTH_QUARTZ, Blocks.COBBLESTONE, Blocks.DARK_OAK_PLANKS,
        Blocks.POLISHED_BLACKSTONE_BRICKS,
    };

    private static Style styleFor(int floor) {
        Style s = new Style();
        int band = (floor - 1) / 10;
        Block[] theme = THEMES[band];
        s.surface = theme[0];
        s.sub = theme[1];
        s.accent = theme[2];
        s.log = theme[3];
        s.leaves = theme[4];
        // Per-floor variation inside the band.
        s.wall = WALL_VARIANTS[(floor * 3 + band) % WALL_VARIANTS.length];
        s.roof = ROOF_VARIANTS[(floor * 5 + band * 2) % ROOF_VARIANTS.length];
        s.road = (floor % 3 == 0) ? Blocks.COBBLESTONE
                : (floor % 3 == 1) ? Blocks.STONE_BRICKS : Blocks.GRAVEL;
        s.plaza = (floor % 4 == 0) ? Blocks.SMOOTH_QUARTZ
                : (floor % 4 == 1) ? Blocks.STONE_BRICKS
                : (floor % 4 == 2) ? Blocks.POLISHED_ANDESITE : Blocks.QUARTZ_BLOCK;
        s.lamp = (band >= 5) ? Blocks.SOUL_LANTERN : Blocks.LANTERN;
        s.edgeWall = (band == 5) ? Blocks.NETHER_BRICK_WALL
                : (band == 9) ? Blocks.END_STONE_BRICK_WALL
                : (band == 7) ? Blocks.MOSSY_STONE_BRICK_WALL
                : (band == 8) ? Blocks.DEEPSLATE_BRICK_WALL
                : Blocks.STONE_BRICK_WALL;
        s.feature = featureFor(floor);
        s.houses = 3 + (floor % 4);
        s.plazaR = 7 + (floor % 4);
        s.plazaShape = floor % 3;      // 0 circle, 1 square, 2 diamond
        s.roadPattern = floor % 3;     // 0 cross, 1 ring+cross, 2 diagonals
        s.trees = 14 + (floor * 7) % 22;
        s.roofStyle = floor % 4;       // 0 gable, 1 flat, 2 pyramid, 3 tower

        // Canonical floors: palette + landmark from the source notes.
        switch (floor) {
            case 1 -> {
                s.surface = Blocks.GRASS_BLOCK; s.wall = Blocks.SANDSTONE;
                s.roof = Blocks.TERRACOTTA; s.road = Blocks.STONE_BRICKS;
                s.plaza = Blocks.SMOOTH_STONE; s.plazaR = 15; s.plazaShape = 0;
                s.roadPattern = 1; s.houses = 0; s.trees = 0;
            }
            case 2 -> { // cow / table mountain
                s.surface = Blocks.GRASS_BLOCK; s.accent = Blocks.TERRACOTTA;
                s.wall = Blocks.TERRACOTTA; s.roof = Blocks.HAY_BLOCK;
                s.feature = F_PASTURE; s.houses = 4; s.plazaShape = 0;
            }
            case 3 -> { // forest / giant trees
                s.surface = Blocks.GRASS_BLOCK; s.log = Blocks.DARK_OAK_LOG;
                s.leaves = Blocks.DARK_OAK_LEAVES; s.wall = Blocks.OAK_PLANKS;
                s.roof = Blocks.MOSS_BLOCK; s.feature = F_GIANT_TREE;
                s.trees = 34; s.houses = 3;
            }
            case 4 -> { // water city
                s.surface = Blocks.GRASS_BLOCK; s.wall = Blocks.WHITE_TERRACOTTA;
                s.roof = Blocks.BLUE_TERRACOTTA; s.road = Blocks.SMOOTH_STONE;
                s.plaza = Blocks.SMOOTH_QUARTZ; s.feature = F_CHANNEL;
                s.houses = 6; s.trees = 10;
            }
            case 5 -> { // ruins, blue stone
                s.surface = Blocks.STONE; s.sub = Blocks.COBBLESTONE;
                s.accent = Blocks.PRISMARINE_BRICKS; s.wall = Blocks.PRISMARINE_BRICKS;
                s.roof = Blocks.DARK_PRISMARINE; s.feature = F_RUINS;
                s.trees = 6; s.houses = 4;
            }
            case 6 -> { // puzzle cubes
                s.surface = Blocks.GRASS_BLOCK; s.wall = Blocks.SMOOTH_QUARTZ;
                s.roof = Blocks.WHITE_CONCRETE; s.accent = Blocks.QUARTZ_BLOCK;
                s.feature = F_CHANNEL; s.houses = 5; s.plazaShape = 1;
            }
            case 8 -> {
                s.wall = Blocks.OAK_PLANKS; s.roof = Blocks.BIRCH_PLANKS;
                s.log = Blocks.BIRCH_LOG; s.leaves = Blocks.BIRCH_LEAVES;
                s.feature = F_FLOWERS; s.houses = 4;
            }
            case 11 -> { // brick and stone
                s.wall = Blocks.BRICKS; s.roof = Blocks.DARK_OAK_PLANKS;
                s.road = Blocks.COBBLESTONE; s.feature = F_MARKET; s.houses = 6;
            }
            case 19 -> { // ghost town
                s.surface = Blocks.COARSE_DIRT; s.wall = Blocks.COBBLESTONE;
                s.roof = Blocks.DARK_OAK_PLANKS; s.log = Blocks.DARK_OAK_LOG;
                s.leaves = Blocks.DEAD_BUSH; s.lamp = Blocks.SOUL_LANTERN;
                s.feature = F_GHOST; s.trees = 18; s.houses = 5;
            }
            case 20 -> { // sunny insect forest
                s.surface = Blocks.GRASS_BLOCK; s.log = Blocks.OAK_LOG;
                s.leaves = Blocks.OAK_LEAVES; s.feature = F_FLOWERS;
                s.trees = 40; s.houses = 2;
            }
            case 22 -> { // lake + forest log houses
                s.surface = Blocks.GRASS_BLOCK; s.wall = Blocks.SPRUCE_LOG;
                s.roof = Blocks.SPRUCE_PLANKS; s.log = Blocks.SPRUCE_LOG;
                s.leaves = Blocks.SPRUCE_LEAVES; s.feature = F_POND;
                s.trees = 32; s.houses = 4;
            }
            case 27 -> {
                s.wall = Blocks.STONE_BRICKS; s.feature = F_MAZE; s.houses = 3;
            }
            case 28 -> { // rocky wolf plain
                s.surface = Blocks.STONE; s.sub = Blocks.COBBLESTONE;
                s.wall = Blocks.COBBLESTONE; s.roof = Blocks.SPRUCE_PLANKS;
                s.leaves = Blocks.DEAD_BUSH; s.feature = F_HILL;
                s.trees = 8; s.houses = 2;
            }
            case 35 -> { // white walls, red roofs, pastoral
                s.surface = Blocks.GRASS_BLOCK; s.wall = Blocks.WHITE_TERRACOTTA;
                s.roof = Blocks.RED_TERRACOTTA; s.feature = F_PASTURE;
                s.houses = 6; s.trees = 16;
            }
            case 39 -> {
                s.surface = Blocks.GRASS_BLOCK; s.wall = Blocks.OAK_PLANKS;
                s.roof = Blocks.HAY_BLOCK; s.feature = F_CROPS; s.houses = 4;
            }
            case 47 -> { // flower floor
                s.surface = Blocks.GRASS_BLOCK; s.wall = Blocks.WHITE_TERRACOTTA;
                s.roof = Blocks.PINK_TERRACOTTA; s.log = Blocks.CHERRY_LOG;
                s.leaves = Blocks.CHERRY_LEAVES; s.feature = F_FLOWERS;
                s.houses = 5; s.trees = 18;
            }
            case 48 -> { // waterwheels
                s.surface = Blocks.GRASS_BLOCK; s.wall = Blocks.OAK_PLANKS;
                s.roof = Blocks.SPRUCE_PLANKS; s.feature = F_CHANNEL;
                s.houses = 5; s.trees = 14;
            }
            case 49 -> {
                s.wall = Blocks.STONE_BRICKS; s.roof = Blocks.DEEPSLATE_TILES;
                s.feature = F_MARKET; s.houses = 7; s.plazaShape = 1;
            }
            case 50 -> { // maze-like downtown
                s.surface = Blocks.STONE; s.wall = Blocks.MUD_BRICKS;
                s.roof = Blocks.DARK_OAK_PLANKS; s.road = Blocks.COBBLESTONE;
                s.feature = F_MAZE; s.houses = 8; s.trees = 4; s.plazaR = 7;
            }
            case 55 -> { // iron capital
                s.surface = Blocks.STONE; s.sub = Blocks.DEEPSLATE;
                s.accent = Blocks.IRON_BLOCK; s.wall = Blocks.STONE_BRICKS;
                s.roof = Blocks.IRON_BLOCK; s.road = Blocks.POLISHED_ANDESITE;
                s.feature = F_SPIRES; s.houses = 5; s.trees = 2;
            }
            case 56 -> {
                s.surface = Blocks.GRASS_BLOCK; s.wall = Blocks.STONE_BRICKS;
                s.feature = F_CASTLE; s.houses = 4;
            }
            case 57 -> {
                s.wall = Blocks.SANDSTONE; s.roof = Blocks.ORANGE_TERRACOTTA;
                s.feature = F_MARKET; s.houses = 7;
            }
            case 59 -> { // highland pastoral
                s.surface = Blocks.GRASS_BLOCK; s.wall = Blocks.OAK_PLANKS;
                s.roof = Blocks.HAY_BLOCK; s.feature = F_PASTURE;
                s.houses = 4; s.trees = 12;
            }
            case 61 -> { // white granite fortress city
                s.surface = Blocks.GRASS_BLOCK; s.wall = Blocks.SMOOTH_QUARTZ;
                s.roof = Blocks.POLISHED_DIORITE; s.road = Blocks.SMOOTH_STONE;
                s.plaza = Blocks.SMOOTH_QUARTZ; s.feature = F_CASTLE;
                s.houses = 6; s.plazaShape = 0;
            }
            case 65 -> { // horror old castle
                s.surface = Blocks.PODZOL; s.wall = Blocks.DEEPSLATE_BRICKS;
                s.roof = Blocks.BLACKSTONE; s.log = Blocks.DARK_OAK_LOG;
                s.leaves = Blocks.DEAD_BUSH; s.lamp = Blocks.SOUL_LANTERN;
                s.feature = F_CASTLE; s.trees = 20; s.houses = 2;
            }
            case 74 -> { // rocky mountains
                s.surface = Blocks.STONE; s.sub = Blocks.COBBLESTONE;
                s.wall = Blocks.STONE_BRICKS; s.roof = Blocks.DEEPSLATE_TILES;
                s.feature = F_HILL; s.houses = 4; s.trees = 8;
            }
            case 75 -> { // Roman / colosseum
                s.surface = Blocks.GRASS_BLOCK; s.wall = Blocks.SMOOTH_QUARTZ;
                s.roof = Blocks.RED_TERRACOTTA; s.road = Blocks.SMOOTH_STONE;
                s.plaza = Blocks.SMOOTH_QUARTZ; s.accent = Blocks.QUARTZ_PILLAR;
                s.feature = F_MARKET; s.houses = 5; s.plazaR = 11;
            }
            case 100 -> { // Ruby Palace
                s.surface = Blocks.POLISHED_BLACKSTONE; s.sub = Blocks.BLACKSTONE;
                s.accent = Blocks.REDSTONE_BLOCK; s.wall = Blocks.POLISHED_BLACKSTONE_BRICKS;
                s.roof = Blocks.RED_NETHER_BRICKS; s.road = Blocks.POLISHED_BLACKSTONE;
                s.plaza = Blocks.POLISHED_BLACKSTONE; s.log = Blocks.CRIMSON_STEM;
                s.leaves = Blocks.NETHER_WART_BLOCK; s.lamp = Blocks.SOUL_LANTERN;
                s.edgeWall = Blocks.BLACKSTONE_WALL;
                s.feature = F_CRYSTAL; s.houses = 0; s.trees = 0; s.plazaR = 12;
            }
            default -> { }
        }
        return s;
    }

    private static void set(ServerLevel level, int x, int y, int z, Block block) {
        level.setBlock(new BlockPos(x, y, z), block.defaultBlockState(), 2);
    }

    private static void box(ServerLevel level, int x0, int y0, int z0,
                            int x1, int y1, int z1, Block block) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                    set(level, x, y, z, block);
                }
            }
        }
    }

    public static void ensureFloor(ServerLevel level, int floor) {
        BlockPos c = center(floor);
        int cx = c.getX();
        int cz = c.getZ();
        // fix180 generation marker: lodestone two blocks under the gate.
        if (level.getBlockState(new BlockPos(cx, SURFACE_Y - 2, cz))
                .is(Blocks.LODESTONE)) {
            return;
        }
        boolean regenerate = level.getBlockState(c.below())
                .is(Blocks.CHISELED_QUARTZ_BLOCK);
        if (regenerate) {
            clearOldFloor(level, floor, cx, cz);
        }
        Style s = styleFor(floor);
        Random random = new Random(0xA11C4ADL + floor * 7919L);

        buildIsland(level, floor, cx, cz, s, random);
        buildRoadsAndPlaza(level, floor, cx, cz, s);
        if (floor != 1 && floor != 100) {
            buildTownHouses(level, floor, cx, cz, s, random);
        }
        scatter(level, floor, cx, cz, s, random);
        buildFeature(level, floor, cx, cz, s, random);
        buildBossArena(level, floor, cx, cz, s);
        buildLandmark(level, floor, cx, cz, s, random);

        // Transfer gate last so landmarks never overwrite it.
        set(level, cx, SURFACE_Y - 2, cz, Blocks.LODESTONE);
        set(level, cx, SURFACE_Y - 1, cz, Blocks.CHISELED_QUARTZ_BLOCK);
        set(level, cx, SURFACE_Y, cz, Blocks.QUARTZ_PILLAR);
        set(level, cx, SURFACE_Y + 1, cz, ModBlocks.AINCRAD_GATE.get());
        spawnAmbient(level, floor, cx, cz, s);
        SaoMod.LOGGER.info("Aincrad floor {} generated (fix180) at {},{}",
                floor, cx, cz);
    }

    /** One-time rebuild of a pre-fix180 floor: clear above-surface. */
    private static void clearOldFloor(ServerLevel level, int floor, int cx, int cz) {
        for (Mob mob : level.getEntitiesOfClass(Mob.class,
                new AABB(cx - RADIUS, SURFACE_Y - 4, cz - RADIUS,
                        cx + RADIUS, SURFACE_Y + 48, cz + RADIUS),
                e -> e.getPersistentData().getInt(TAG_FLOOR) == floor
                        && !(e instanceof BossEntity))) {
            mob.discard();
        }
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                if (dx * dx + dz * dz > RADIUS * RADIUS) {
                    continue;
                }
                for (int y = SURFACE_Y + 1; y <= SURFACE_Y + 42; y++) {
                    BlockPos pos = new BlockPos(cx + dx, y, cz + dz);
                    if (!level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    private static void buildIsland(ServerLevel level, int floor,
                                    int cx, int cz, Style s, Random random) {
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r > RADIUS) {
                    continue;
                }
                int x = cx + dx;
                int z = cz + dz;
                // Deterministic surface mottling so floors are not flat colour.
                int hash = (dx * 7349 + dz * 911 + floor * 131) & 0xFF;
                Block surface = hash < 14 ? s.sub
                        : hash < 22 ? s.accent : s.surface;
                if (r > RADIUS - 2.5) {
                    surface = s.accent;
                }
                set(level, x, SURFACE_Y, z, surface);
                set(level, x, SURFACE_Y - 1, z, s.sub);
                int depth = 2 + (int) ((RADIUS - r) / 3.0);
                set(level, x, SURFACE_Y - depth, z, Blocks.STONE);
                set(level, x, SURFACE_Y - depth + 1, z, Blocks.STONE);
                if (r > RADIUS - 1.5) {
                    set(level, x, SURFACE_Y + 1, z, s.edgeWall);
                }
            }
        }
    }

    private static void buildRoadsAndPlaza(ServerLevel level, int floor,
                                           int cx, int cz, Style s) {
        if (s.roadPattern == 2) {
            // Diagonal avenues to the four quadrants.
            for (int d = 4; d <= RADIUS - 4; d++) {
                for (int[] dir : new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
                    set(level, cx + dir[0] * d, SURFACE_Y, cz + dir[1] * d, s.road);
                    set(level, cx + dir[0] * d, SURFACE_Y, cz + dir[1] * (d - 1), s.road);
                }
            }
        } else {
            for (int d = -RADIUS + 2; d <= RADIUS - 2; d++) {
                for (int w = -1; w <= 1; w++) {
                    set(level, cx + w, SURFACE_Y, cz + d, s.road);
                    set(level, cx + d, SURFACE_Y, cz + w, s.road);
                }
            }
        }
        if (s.roadPattern == 1) {
            int ringR = s.plazaR + 7;
            for (int dx = -ringR; dx <= ringR; dx++) {
                for (int dz = -ringR; dz <= ringR; dz++) {
                    double r = Math.hypot(dx, dz);
                    if (r >= ringR - 1 && r <= ringR) {
                        set(level, cx + dx, SURFACE_Y, cz + dz, s.road);
                    }
                }
            }
        }
        // Plaza paving: shape + ring/checker pattern varies per floor.
        for (int dx = -s.plazaR; dx <= s.plazaR; dx++) {
            for (int dz = -s.plazaR; dz <= s.plazaR; dz++) {
                boolean inside = switch (s.plazaShape) {
                    case 1 -> true;
                    case 2 -> Math.abs(dx) + Math.abs(dz) <= s.plazaR;
                    default -> dx * dx + dz * dz <= s.plazaR * s.plazaR;
                };
                if (!inside) {
                    continue;
                }
                int ring = (int) Math.round(Math.hypot(dx, dz));
                Block paving = (floor == 1)
                        ? (ring % 4 == 0 ? Blocks.STONE_BRICKS
                                : ring % 4 == 2 ? Blocks.POLISHED_ANDESITE
                                : Blocks.SMOOTH_STONE)
                        : ((ring + floor) % 5 == 0 ? s.accent : s.plaza);
                set(level, cx + dx, SURFACE_Y, cz + dz, paving);
            }
        }
        // Plaza lamps.
        int lampR = Math.max(5, s.plazaR - 2);
        for (int[] lamp : new int[][]{{lampR, lampR}, {lampR, -lampR},
                {-lampR, lampR}, {-lampR, -lampR}}) {
            if (floor == 1) {
                continue; // colonnade lamps instead
            }
            set(level, cx + lamp[0], SURFACE_Y + 1, cz + lamp[1], Blocks.OAK_FENCE);
            set(level, cx + lamp[0], SURFACE_Y + 2, cz + lamp[1], s.lamp);
        }
    }

    private static void buildTownHouses(ServerLevel level, int floor,
                                        int cx, int cz, Style s, Random random) {
        List<int[]> spots = new ArrayList<>();
        double offset = (floor % 8) * Math.PI / 8.0;
        for (int i = 0; i < 8; i++) {
            double angle = offset + i * Math.PI / 4.0;
            int dist = 24 + ((floor + i * 3) % 9);
            int x = cx + (int) Math.round(Math.cos(angle) * dist);
            int z = cz + (int) Math.round(Math.sin(angle) * dist);
            // Keep the boss arena (north centre) clear.
            if (Math.hypot(x - cx, z - (cz - 34)) < 19) {
                continue;
            }
            spots.add(new int[]{x, z});
        }
        int count = Math.min(s.houses, spots.size());
        for (int i = 0; i < count; i++) {
            int[] spot = spots.get((i * 3 + floor) % spots.size());
            buildHouse(level, spot[0], spot[1], s, (s.roofStyle + i) % 4,
                    3 + ((floor + i) % 2), 2 + ((floor + i * 2) % 2));
        }
    }

    private static void buildHouse(ServerLevel level, int hx, int hz, Style s,
                                   int roofStyle, int halfW, int halfD) {
        for (int dx = -halfW; dx <= halfW; dx++) {
            for (int dz = -halfD; dz <= halfD; dz++) {
                set(level, hx + dx, SURFACE_Y, hz + dz, Blocks.OAK_PLANKS);
                boolean wall = Math.abs(dx) == halfW || Math.abs(dz) == halfD;
                if (wall) {
                    for (int y = 1; y <= 3; y++) {
                        boolean corner = Math.abs(dx) == halfW && Math.abs(dz) == halfD;
                        set(level, hx + dx, SURFACE_Y + y, hz + dz,
                                corner ? s.log : s.wall);
                    }
                }
            }
        }
        // Roof variants.
        switch (roofStyle) {
            case 1 -> { // flat with parapet
                box(level, hx - halfW, SURFACE_Y + 4, hz - halfD,
                        hx + halfW, SURFACE_Y + 4, hz + halfD, s.roof);
                for (int dx = -halfW; dx <= halfW; dx++) {
                    set(level, hx + dx, SURFACE_Y + 5, hz - halfD, s.accent);
                    set(level, hx + dx, SURFACE_Y + 5, hz + halfD, s.accent);
                }
            }
            case 2 -> { // pyramid
                for (int layer = 0; layer <= halfD + 1; layer++) {
                    int w = halfW + 1 - layer;
                    int d = halfD + 1 - layer;
                    if (w < 0 || d < 0) {
                        break;
                    }
                    box(level, hx - w, SURFACE_Y + 4 + layer, hz - d,
                            hx + w, SURFACE_Y + 4 + layer, hz + d, s.roof);
                }
            }
            case 3 -> { // tower house
                box(level, hx - halfW, SURFACE_Y + 4, hz - halfD,
                        hx + halfW, SURFACE_Y + 4, hz + halfD, s.roof);
                box(level, hx - 1, SURFACE_Y + 5, hz - 1,
                        hx + 1, SURFACE_Y + 7, hz + 1, s.wall);
                box(level, hx - 2, SURFACE_Y + 8, hz - 2,
                        hx + 2, SURFACE_Y + 8, hz + 2, s.roof);
                set(level, hx, SURFACE_Y + 9, hz, s.roof);
                set(level, hx, SURFACE_Y + 10, hz, Blocks.END_ROD);
            }
            default -> { // gable
                for (int layer = 0; layer <= halfD + 1; layer++) {
                    int d = halfD + 1 - layer;
                    if (d < 0) {
                        break;
                    }
                    box(level, hx - halfW - 1, SURFACE_Y + 4 + layer, hz - d,
                            hx + halfW + 1, SURFACE_Y + 4 + layer, hz + d, s.roof);
                }
            }
        }
        // Door (south), windows, interior.
        set(level, hx, SURFACE_Y + 1, hz + halfD, Blocks.AIR);
        set(level, hx, SURFACE_Y + 2, hz + halfD, Blocks.AIR);
        set(level, hx - halfW, SURFACE_Y + 2, hz, Blocks.GLASS_PANE);
        set(level, hx + halfW, SURFACE_Y + 2, hz, Blocks.GLASS_PANE);
        set(level, hx - halfW + 1, SURFACE_Y + 1, hz - halfD + 1, Blocks.RED_BED);
        set(level, hx + halfW - 1, SURFACE_Y + 1, hz - halfD + 1, Blocks.CRAFTING_TABLE);
        set(level, hx, SURFACE_Y + 3, hz, s.lamp);
    }

    private static final Block[] FLOWERS = {
        Blocks.POPPY, Blocks.DANDELION, Blocks.BLUE_ORCHID, Blocks.ALLIUM,
        Blocks.AZURE_BLUET, Blocks.RED_TULIP, Blocks.ORANGE_TULIP,
        Blocks.WHITE_TULIP, Blocks.PINK_TULIP, Blocks.OXEYE_DAISY,
        Blocks.CORNFLOWER, Blocks.LILY_OF_THE_VALLEY,
    };

    private static void scatter(ServerLevel level, int floor,
                                int cx, int cz, Style s, Random random) {
        boolean desert = s.surface == Blocks.SAND || s.surface == Blocks.RED_SAND;
        boolean dead = s.leaves == Blocks.DEAD_BUSH;
        for (int i = 0; i < s.trees; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = s.plazaR + 6 + random.nextDouble() * (RADIUS - s.plazaR - 12);
            int x = cx + (int) Math.round(Math.cos(angle) * dist);
            int z = cz + (int) Math.round(Math.sin(angle) * dist);
            int[] fc = featureCenter(floor, cx, cz);
            if (Math.abs(x - cx) <= 3 || Math.abs(z - cz) <= 3
                    || Math.hypot(x - cx, z - (cz - 34)) < 18
                    || (s.feature != F_CHANNEL
                            && Math.hypot(x - fc[0], z - fc[1]) < 12)
                    || !level.getBlockState(new BlockPos(x, SURFACE_Y + 1, z)).isAir()) {
                continue;
            }
            if (desert) {
                set(level, x, SURFACE_Y, z, Blocks.SAND);
                if (random.nextBoolean()) {
                    int h = 1 + random.nextInt(3);
                    for (int y = 1; y <= h; y++) {
                        set(level, x, SURFACE_Y + y, z, Blocks.CACTUS);
                    }
                } else {
                    set(level, x, SURFACE_Y + 1, z, Blocks.DEAD_BUSH);
                }
                continue;
            }
            if (dead) {
                int h = 2 + random.nextInt(3);
                for (int y = 1; y <= h; y++) {
                    set(level, x, SURFACE_Y + y, z, s.log);
                }
                set(level, x + 1, SURFACE_Y + h, z, s.log);
                set(level, x - 1, SURFACE_Y + h - 1, z, s.log);
                continue;
            }
            if (s.log == Blocks.CHORUS_PLANT || s.log == Blocks.CRIMSON_STEM) {
                int h = 2 + random.nextInt(4);
                for (int y = 1; y <= h; y++) {
                    set(level, x, SURFACE_Y + y, z, s.log);
                }
                set(level, x, SURFACE_Y + h + 1, z, s.leaves);
                continue;
            }
            int height = 3 + random.nextInt(3);
            for (int y = 1; y <= height; y++) {
                set(level, x, SURFACE_Y + y, z, s.log);
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    set(level, x + dx, SURFACE_Y + height + 1, z + dz, s.leaves);
                }
            }
            set(level, x, SURFACE_Y + height + 2, z, s.leaves);
            if (floor == 20 && i % 5 == 0) {
                set(level, x + 1, SURFACE_Y + height, z, Blocks.BEEHIVE);
            }
        }
        // Ground flowers on grassy floors, denser on flower floors.
        if (s.surface == Blocks.GRASS_BLOCK) {
            int flowers = (s.feature == F_FLOWERS) ? 260 : 40;
            for (int i = 0; i < flowers; i++) {
                double angle = random.nextDouble() * Math.PI * 2;
                double dist = s.plazaR + 2 + random.nextDouble() * (RADIUS - s.plazaR - 6);
                int x = cx + (int) Math.round(Math.cos(angle) * dist);
                int z = cz + (int) Math.round(Math.sin(angle) * dist);
                if (Math.abs(x - cx) <= 2 || Math.abs(z - cz) <= 2
                        || Math.hypot(x - cx, z - (cz - 34)) < 16) {
                    continue;
                }
                if (level.getBlockState(new BlockPos(x, SURFACE_Y, z))
                        .is(Blocks.GRASS_BLOCK)
                        && level.getBlockState(new BlockPos(x, SURFACE_Y + 1, z)).isAir()) {
                    set(level, x, SURFACE_Y + 1, z,
                            FLOWERS[(floor + i) % FLOWERS.length]);
                }
            }
        }
    }

    // ---- landmark features ------------------------------------------

    /** Feature quadrant rotates per floor (SE / SW / NE / NW). */
    private static int[] featureCenter(int floor, int cx, int cz) {
        int q = floor % 4;
        int fx = cx + ((q == 0 || q == 2) ? 27 : -27);
        int fz = cz + ((q < 2) ? 27 : -27);
        return new int[]{fx, fz};
    }

    private static void buildFeature(ServerLevel level, int floor,
                                     int cx, int cz, Style s, Random random) {
        if (floor == 1 || floor == 100) {
            return; // dedicated landmark builds
        }
        int[] fc = featureCenter(floor, cx, cz);
        int fx = fc[0];
        int fz = fc[1];
        switch (s.feature) {
            case F_POND -> buildPond(level, fx, fz, floor == 22 ? 10 : 7, s);
            case F_HILL -> buildHill(level, fx, fz, s, floor == 28 || floor == 74);
            case F_RUINS -> buildRuins(level, fx, fz, s, random);
            case F_FLOWERS -> buildFlowerArch(level, fx, fz, s);
            case F_CRYSTAL -> buildCrystals(level, fx, fz, s, random);
            case F_MARKET -> buildMarket(level, fx, fz, s, floor);
            case F_CHANNEL -> buildChannels(level, floor, cx, cz, s);
            case F_GIANT_TREE -> buildGiantTree(level, fx, fz, s);
            case F_MAZE -> buildMaze(level, fx, fz, s, floor);
            case F_CASTLE -> buildCastle(level, fx, fz, s, floor == 65);
            case F_GHOST -> buildGhost(level, fx, fz, s, random);
            case F_PASTURE -> buildPasture(level, fx, fz, s);
            case F_CROPS -> buildCrops(level, fx, fz, s);
            case F_SPIRES -> buildSpires(level, fx, fz, s, random);
            case F_MUSHROOM -> buildMushrooms(level, fx, fz, s, random);
            case F_LAVA -> buildLavaPool(level, fx, fz, s);
            default -> { }
        }
    }

    private static void buildPond(ServerLevel level, int fx, int fz, int r, Style s) {
        for (int dx = -r - 1; dx <= r + 1; dx++) {
            for (int dz = -r - 1; dz <= r + 1; dz++) {
                double d = Math.hypot(dx, dz);
                if (d <= r) {
                    set(level, fx + dx, SURFACE_Y, fz + dz, Blocks.WATER);
                    set(level, fx + dx, SURFACE_Y - 1, fz + dz, Blocks.SAND);
                } else if (d <= r + 1.2) {
                    set(level, fx + dx, SURFACE_Y, fz + dz, Blocks.SAND);
                }
            }
        }
        for (int[] pad : new int[][]{{-2, 1}, {3, -2}, {1, 3}, {-3, -3}}) {
            set(level, fx + pad[0], SURFACE_Y + 1, fz + pad[1], Blocks.LILY_PAD);
        }
        // Small dock.
        for (int d = 0; d <= r; d++) {
            set(level, fx + d, SURFACE_Y + 1, fz, Blocks.OAK_PLANKS);
        }
    }

    private static void buildHill(ServerLevel level, int fx, int fz, Style s, boolean rocky) {
        int r = 9;
        for (int layer = 1; layer <= 6; layer++) {
            int lr = r - layer;
            for (int dx = -lr; dx <= lr; dx++) {
                for (int dz = -lr; dz <= lr; dz++) {
                    if (Math.hypot(dx, dz) <= lr) {
                        set(level, fx + dx, SURFACE_Y + layer, fz + dz,
                                layer >= 5 && rocky ? Blocks.SNOW_BLOCK
                                        : layer == 6 ? s.surface : s.sub);
                    }
                }
            }
        }
        set(level, fx, SURFACE_Y + 7, fz, s.log);
        set(level, fx, SURFACE_Y + 8, fz, s.leaves);
    }

    private static void buildRuins(ServerLevel level, int fx, int fz, Style s, Random random) {
        for (int[] p : new int[][]{{-6, -6}, {6, -6}, {-6, 6}, {6, 6}, {0, -7}, {0, 7}}) {
            int h = 2 + random.nextInt(6);
            for (int y = 1; y <= h; y++) {
                set(level, fx + p[0], SURFACE_Y + y, fz + p[1],
                        y % 3 == 0 ? Blocks.MOSSY_STONE_BRICKS : s.accent);
            }
        }
        box(level, fx - 6, SURFACE_Y + 7, fz - 6, fx + 6, SURFACE_Y + 7, fz - 6, s.accent);
        set(level, fx, SURFACE_Y + 1, fz, Blocks.CHEST);
        set(level, fx + 2, SURFACE_Y + 1, fz + 2, Blocks.COBWEB);
        // Catacomb mouth: dark pit with iron bars.
        box(level, fx - 1, SURFACE_Y, fz + 4, fx + 1, SURFACE_Y, fz + 6, Blocks.BLACK_CONCRETE);
        for (int dx = -1; dx <= 1; dx++) {
            set(level, fx + dx, SURFACE_Y + 1, fz + 3, Blocks.IRON_BARS);
        }
    }

    private static void buildFlowerArch(ServerLevel level, int fx, int fz, Style s) {
        for (int side = -4; side <= 4; side += 8) {
            for (int y = 1; y <= 5; y++) {
                set(level, fx + side, SURFACE_Y + y, fz, s.log);
            }
        }
        box(level, fx - 4, SURFACE_Y + 6, fz, fx + 4, SURFACE_Y + 6, fz, s.leaves);
        set(level, fx, SURFACE_Y + 1, fz, Blocks.MOSS_BLOCK);
        set(level, fx, SURFACE_Y + 2, fz, FLOWERS[0]);
    }

    private static void buildCrystals(ServerLevel level, int fx, int fz, Style s, Random random) {
        for (int i = 0; i < 9; i++) {
            int x = fx - 6 + random.nextInt(13);
            int z = fz - 6 + random.nextInt(13);
            int h = 1 + random.nextInt(4);
            for (int y = 1; y <= h; y++) {
                set(level, x, SURFACE_Y + y, z, Blocks.AMETHYST_BLOCK);
            }
            set(level, x, SURFACE_Y + h + 1, z, Blocks.AMETHYST_CLUSTER);
        }
    }

    private static final Block[] AWNINGS = {
        Blocks.RED_WOOL, Blocks.BLUE_WOOL, Blocks.YELLOW_WOOL,
        Blocks.GREEN_WOOL, Blocks.ORANGE_WOOL, Blocks.PINK_WOOL,
        Blocks.CYAN_WOOL, Blocks.PURPLE_WOOL,
    };

    private static void buildStall(ServerLevel level, int sx, int sz, int seed) {
        for (int[] post : new int[][]{{-2, -1}, {2, -1}, {-2, 1}, {2, 1}}) {
            for (int y = 1; y <= 3; y++) {
                set(level, sx + post[0], SURFACE_Y + y, sz + post[1], Blocks.OAK_FENCE);
            }
        }
        // Striped awning.
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                set(level, sx + dx, SURFACE_Y + 4, sz + dz,
                        (dx & 1) == 0 ? AWNINGS[Math.floorMod(seed, AWNINGS.length)]
                                : Blocks.WHITE_WOOL);
            }
        }
        box(level, sx - 2, SURFACE_Y + 1, sz + 1, sx + 2, SURFACE_Y + 1, sz + 1,
                Blocks.OAK_PLANKS);
        set(level, sx - 1, SURFACE_Y + 2, sz + 1, Blocks.CAKE);
        set(level, sx + 1, SURFACE_Y + 2, sz + 1, Blocks.PUMPKIN);
        set(level, sx + 3, SURFACE_Y + 1, sz, Blocks.BARREL);
        set(level, sx - 3, SURFACE_Y + 1, sz, Blocks.HAY_BLOCK);
        set(level, sx, SURFACE_Y + 3, sz + 1, Blocks.LANTERN);
    }

    private static void buildMarket(ServerLevel level, int fx, int fz, Style s, int floor) {
        buildStall(level, fx - 5, fz - 4, floor);
        buildStall(level, fx + 5, fz - 4, floor + 2);
        buildStall(level, fx - 5, fz + 4, floor + 4);
        buildStall(level, fx + 5, fz + 4, floor + 6);
    }

    private static void buildChannels(ServerLevel level, int floor, int cx, int cz, Style s) {
        // Water channels along both axes, bridges at the plaza ring.
        for (int d = -RADIUS + 4; d <= RADIUS - 4; d++) {
            if (Math.abs(d) <= s.plazaR + 1) {
                continue;
            }
            set(level, cx + d, SURFACE_Y, cz - 6, Blocks.WATER);
            set(level, cx + d, SURFACE_Y - 1, cz - 6, Blocks.SAND);
            set(level, cx + 6, SURFACE_Y, cz + d, Blocks.WATER);
            set(level, cx + 6, SURFACE_Y - 1, cz + d, Blocks.SAND);
        }
        for (int w = -1; w <= 1; w++) {
            set(level, cx + s.plazaR + 4, SURFACE_Y + 1, cz - 6 + w, Blocks.OAK_PLANKS);
            set(level, cx - s.plazaR - 4, SURFACE_Y + 1, cz - 6 + w, Blocks.OAK_PLANKS);
            set(level, cx + 6 + w, SURFACE_Y + 1, cz + s.plazaR + 4, Blocks.OAK_PLANKS);
        }
        if (floor == 48) {
            buildWaterwheel(level, cx - 24, cz - 6, s);
        }
        if (floor == 6) {
            // Star-shaped lake, south-east.
            int lx = cx + 27;
            int lz = cz + 27;
            for (int dx = -8; dx <= 8; dx++) {
                for (int dz = -8; dz <= 8; dz++) {
                    double d = Math.hypot(dx, dz);
                    double star = 4.5 + 3.0 * Math.abs(Math.cos(Math.atan2(dz, dx) * 2.5));
                    if (d <= star) {
                        set(level, lx + dx, SURFACE_Y, lz + dz, Blocks.WATER);
                        set(level, lx + dx, SURFACE_Y - 1, lz + dz, Blocks.SAND);
                    }
                }
            }
        }
    }

    private static void buildWaterwheel(ServerLevel level, int wx, int wz, Style s) {
        // Vertical wheel beside the channel.
        int r = 4;
        for (int dy = -r; dy <= r; dy++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.hypot(dy, dz);
                if (d >= r - 0.6 && d <= r + 0.4) {
                    set(level, wx, SURFACE_Y + 5 + dy, wz + dz, Blocks.OAK_PLANKS);
                }
            }
        }
        for (int d = -r; d <= r; d++) {
            set(level, wx, SURFACE_Y + 5 + d, wz, Blocks.OAK_LOG);
            set(level, wx, SURFACE_Y + 5, wz + d, Blocks.OAK_LOG);
        }
        set(level, wx - 1, SURFACE_Y + 5, wz, Blocks.OAK_LOG);
        set(level, wx + 1, SURFACE_Y + 5, wz, Blocks.OAK_LOG);
        box(level, wx - 2, SURFACE_Y + 1, wz - 5, wx - 2, SURFACE_Y + 5, wz - 5, Blocks.OAK_LOG);
        box(level, wx - 2, SURFACE_Y + 1, wz + 5, wx - 2, SURFACE_Y + 5, wz + 5, Blocks.OAK_LOG);
    }

    private static void buildGiantTree(ServerLevel level, int fx, int fz, Style s) {
        int h = 15;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                    continue;
                }
                for (int y = 1; y <= h; y++) {
                    set(level, fx + dx, SURFACE_Y + y, fz + dz, s.log);
                }
            }
        }
        // Hollow entrance + window.
        set(level, fx, SURFACE_Y + 1, fz + 2, Blocks.AIR);
        set(level, fx, SURFACE_Y + 2, fz + 2, Blocks.AIR);
        set(level, fx, SURFACE_Y + 5, fz + 2, Blocks.GLASS_PANE);
        set(level, fx, SURFACE_Y + 3, fz, s.lamp);
        for (int layer = 0; layer < 4; layer++) {
            int r = 6 - layer;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.hypot(dx, dz) <= r) {
                        set(level, fx + dx, SURFACE_Y + h + 1 + layer, fz + dz, s.leaves);
                    }
                }
            }
        }
    }

    private static void buildMaze(ServerLevel level, int fx, int fz, Style s, int floor) {
        int half = 8;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                boolean wall = (dx == -half || dx == half || dz == -half || dz == half)
                        && !(dz == half && dx == 0);
                if (!wall && ((dx + half) % 4 == 0) && ((dz * 7 + floor) % 5 != 0)) {
                    wall = true;
                }
                if (!wall && ((dz + half) % 4 == 0) && ((dx * 5 + floor) % 5 != 0)) {
                    wall = true;
                }
                if (wall) {
                    for (int y = 1; y <= 3; y++) {
                        set(level, fx + dx, SURFACE_Y + y, fz + dz,
                                floor == 50 ? s.wall : Blocks.MOSSY_STONE_BRICKS);
                    }
                }
            }
        }
        set(level, fx, SURFACE_Y + 1, fz, Blocks.CHEST);
        set(level, fx, SURFACE_Y + 4, fz, s.lamp);
    }

    private static void buildCastle(ServerLevel level, int fx, int fz, Style s, boolean dark) {
        int half = 5;
        int h = 13;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                if (Math.abs(dx) == half || Math.abs(dz) == half) {
                    for (int y = 1; y <= h; y++) {
                        set(level, fx + dx, SURFACE_Y + y, fz + dz, s.wall);
                    }
                }
            }
        }
        box(level, fx - half, SURFACE_Y + h + 1, fz - half,
                fx + half, SURFACE_Y + h + 1, fz + half, s.roof);
        for (int[] corner : new int[][]{{-half, -half}, {half, -half}, {-half, half}, {half, half}}) {
            for (int y = 1; y <= h + 4; y++) {
                set(level, fx + corner[0], SURFACE_Y + y, fz + corner[1], s.accent);
            }
            set(level, fx + corner[0], SURFACE_Y + h + 5, fz + corner[1], s.roof);
            set(level, fx + corner[0], SURFACE_Y + h + 6, fz + corner[1], Blocks.END_ROD);
        }
        set(level, fx, SURFACE_Y + 1, fz + half, Blocks.AIR);
        set(level, fx, SURFACE_Y + 2, fz + half, Blocks.AIR);
        set(level, fx, SURFACE_Y + 3, fz + half, Blocks.AIR);
        for (int y = 6; y <= 9; y += 3) {
            set(level, fx - 2, SURFACE_Y + y, fz + half, Blocks.GLASS_PANE);
            set(level, fx + 2, SURFACE_Y + y, fz + half, Blocks.GLASS_PANE);
        }
        set(level, fx, SURFACE_Y + 4, fz, s.lamp);
        if (dark) {
            set(level, fx + half + 2, SURFACE_Y + 1, fz, Blocks.COBWEB);
            set(level, fx - half - 2, SURFACE_Y + 1, fz + 2, Blocks.COBWEB);
        }
    }

    private static void buildGhost(ServerLevel level, int fx, int fz, Style s, Random random) {
        // Graveyard hill + broken walls.
        for (int i = 0; i < 10; i++) {
            int x = fx - 7 + random.nextInt(15);
            int z = fz - 7 + random.nextInt(15);
            set(level, x, SURFACE_Y + 1, z, Blocks.STONE_BRICK_WALL);
            set(level, x, SURFACE_Y + 2, z, Blocks.STONE_BRICKS);
        }
        for (int dx = -6; dx <= 6; dx++) {
            if (dx % 3 != 0) {
                set(level, fx + dx, SURFACE_Y + 1, fz - 8, Blocks.COBBLESTONE_WALL);
                set(level, fx + dx, SURFACE_Y + 2, fz - 8, Blocks.COBBLESTONE_WALL);
            }
        }
        set(level, fx, SURFACE_Y + 1, fz, Blocks.SOUL_LANTERN);
    }

    private static void buildPasture(ServerLevel level, int fx, int fz, Style s) {
        int half = 8;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                if (Math.abs(dx) == half || Math.abs(dz) == half) {
                    if (!(dz == half && dx == 0)) {
                        set(level, fx + dx, SURFACE_Y + 1, fz + dz, Blocks.OAK_FENCE);
                    }
                }
            }
        }
        set(level, fx - 4, SURFACE_Y + 1, fz - 3, Blocks.HAY_BLOCK);
        set(level, fx - 4, SURFACE_Y + 2, fz - 3, Blocks.HAY_BLOCK);
        set(level, fx + 4, SURFACE_Y + 1, fz + 3, Blocks.CAULDRON);
        set(level, fx + 3, SURFACE_Y + 1, fz - 4, Blocks.HAY_BLOCK);
    }

    private static void buildCrops(ServerLevel level, int fx, int fz, Style s) {
        Block[] crops = {Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS};
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                if (dz % 4 == 0) {
                    set(level, fx + dx, SURFACE_Y, fz + dz, Blocks.WATER);
                    set(level, fx + dx, SURFACE_Y - 1, fz + dz, Blocks.SAND);
                } else {
                    set(level, fx + dx, SURFACE_Y, fz + dz, Blocks.FARMLAND);
                    set(level, fx + dx, SURFACE_Y + 1, fz + dz,
                            crops[Math.floorMod(dx / 5 + 4, crops.length)]);
                }
            }
        }
    }

    private static void buildSpires(ServerLevel level, int fx, int fz, Style s, Random random) {
        for (int i = 0; i < 10; i++) {
            int x = fx - 8 + random.nextInt(17);
            int z = fz - 8 + random.nextInt(17);
            int h = 6 + random.nextInt(13);
            for (int y = 1; y <= h; y++) {
                set(level, x, SURFACE_Y + y, z,
                        y % 4 == 0 ? Blocks.IRON_BLOCK : s.wall);
            }
            set(level, x, SURFACE_Y + h + 1, z, Blocks.IRON_BARS);
            set(level, x, SURFACE_Y + h + 2, z, Blocks.END_ROD);
        }
    }

    private static void buildMushrooms(ServerLevel level, int fx, int fz, Style s, Random random) {
        for (int i = 0; i < 6; i++) {
            int x = fx - 7 + random.nextInt(15);
            int z = fz - 7 + random.nextInt(15);
            int h = 3 + random.nextInt(4);
            for (int y = 1; y <= h; y++) {
                set(level, x, SURFACE_Y + y, z, Blocks.MUSHROOM_STEM);
            }
            Block cap = i % 2 == 0 ? Blocks.RED_MUSHROOM_BLOCK : Blocks.BROWN_MUSHROOM_BLOCK;
            box(level, x - 2, SURFACE_Y + h + 1, z - 2, x + 2, SURFACE_Y + h + 1, z + 2, cap);
            set(level, x, SURFACE_Y + h + 2, z, cap);
        }
    }

    private static void buildLavaPool(ServerLevel level, int fx, int fz, Style s) {
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                double d = Math.hypot(dx, dz);
                if (d <= 5) {
                    set(level, fx + dx, SURFACE_Y, fz + dz, Blocks.LAVA);
                    set(level, fx + dx, SURFACE_Y - 1, fz + dz, Blocks.MAGMA_BLOCK);
                } else if (d <= 7) {
                    set(level, fx + dx, SURFACE_Y, fz + dz, Blocks.BASALT);
                }
            }
        }
    }

    // ---- canonical landmarks ----------------------------------------

    private static void buildLandmark(ServerLevel level, int floor,
                                      int cx, int cz, Style s, Random random) {
        switch (floor) {
            case 1 -> buildFloor1(level, cx, cz, s);
            case 2 -> buildMesaRing(level, cx, cz, s);
            case 3 -> {
                // Three giant trees around Zumfut + spider cave mouth.
                buildGiantTree(level, cx - 24, cz + 20, s);
                buildGiantTree(level, cx + 24, cz + 22, s);
                buildGiantTree(level, cx - 28, cz - 18, s);
                int x = cx + 30;
                int z = cz - 16;
                box(level, x - 3, SURFACE_Y + 1, z - 2, x + 3, SURFACE_Y + 5, z + 2,
                        Blocks.MOSSY_COBBLESTONE);
                box(level, x - 1, SURFACE_Y + 1, z + 2, x + 1, SURFACE_Y + 3, z + 2,
                        Blocks.AIR);
                set(level, x - 2, SURFACE_Y + 2, z + 2, Blocks.COBWEB);
                set(level, x + 2, SURFACE_Y + 3, z + 2, Blocks.COBWEB);
            }
            case 4 -> buildCastle(level, cx - 30, cz - 18,
                    darkStyle(s), true); // ヨフェル城
            case 5 -> buildMarket(level, cx - 26, cz + 24, s, floor); // tents
            case 6 -> buildPuzzleCubes(level, cx, cz, s, random);
            case 35 -> {
                buildMaze(level, cx - 28, cz - 20, s, floor); // 迷いの森
                // Giant fir of the Christmas event.
                int x = cx + 30;
                int z = cz - 18;
                for (int y = 1; y <= 16; y++) {
                    set(level, x, SURFACE_Y + y, z, Blocks.SPRUCE_LOG);
                }
                for (int layer = 0; layer < 6; layer++) {
                    int r = 5 - layer / 2;
                    for (int dx = -r; dx <= r; dx++) {
                        for (int dz = -r; dz <= r; dz++) {
                            if (Math.hypot(dx, dz) <= r) {
                                set(level, x + dx, SURFACE_Y + 8 + layer * 2, z + dz,
                                        Blocks.SPRUCE_LEAVES);
                            }
                        }
                    }
                }
                set(level, x, SURFACE_Y + 21, z, Blocks.END_ROD);
            }
            case 47 -> buildFlowerArch(level, cx, cz + 24, s); // 思い出の丘
            case 55 -> buildHill(level, cx - 30, cz + 18, s, true); // 西の雪山
            case 57 -> { // fountain
                buildPond(level, cx + 18, cz + 18, 4, s);
                set(level, cx + 18, SURFACE_Y + 1, cz + 18, Blocks.QUARTZ_PILLAR);
                set(level, cx + 18, SURFACE_Y + 2, cz + 18, Blocks.SEA_LANTERN);
            }
            case 75 -> buildColonnade(level, cx, cz, 14, s, true);
            case 100 -> buildRubyPalace(level, cx, cz, s);
            default -> { }
        }
    }

    private static Style darkStyle(Style base) {
        Style s = new Style();
        s.surface = base.surface; s.sub = base.sub; s.accent = Blocks.BLACKSTONE;
        s.wall = Blocks.POLISHED_BLACKSTONE_BRICKS; s.roof = Blocks.BLACKSTONE;
        s.road = base.road; s.plaza = base.plaza; s.log = base.log;
        s.leaves = base.leaves; s.lamp = Blocks.SOUL_LANTERN;
        s.edgeWall = base.edgeWall;
        return s;
    }

    /** Floor 2: town carved inside a table-mountain ring. */
    private static void buildMesaRing(ServerLevel level, int cx, int cz, Style s) {
        int ringR = 20;
        for (int dx = -ringR - 2; dx <= ringR + 2; dx++) {
            for (int dz = -ringR - 2; dz <= ringR + 2; dz++) {
                double r = Math.hypot(dx, dz);
                if (r < ringR - 1 || r > ringR + 1.5) {
                    continue;
                }
                boolean gap = (Math.abs(dx) <= 2 || Math.abs(dz) <= 2);
                if (gap) {
                    continue;
                }
                int h = 6 - (int) Math.abs(r - ringR);
                for (int y = 1; y <= h; y++) {
                    set(level, cx + dx, SURFACE_Y + y, cz + dz,
                            y == h ? Blocks.GRASS_BLOCK
                                    : y % 2 == 0 ? Blocks.TERRACOTTA
                                    : Blocks.ORANGE_TERRACOTTA);
                }
            }
        }
    }

    /** Floor 6: cube-built puzzle town. */
    private static void buildPuzzleCubes(ServerLevel level, int cx, int cz,
                                         Style s, Random random) {
        Block[] cubes = {Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE,
            Blocks.CYAN_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.PINK_CONCRETE};
        for (int i = 0; i < 12; i++) {
            int x = cx - 34 + random.nextInt(20);
            int z = cz - 30 + random.nextInt(55);
            if (Math.hypot(x - cx, z - cz) < 16
                    || Math.hypot(x - cx, z - (cz - 34)) < 18) {
                continue;
            }
            int size = 2 + random.nextInt(3);
            int y = SURFACE_Y + 1 + random.nextInt(4);
            box(level, x, y, z, x + size, y + size, z + size,
                    cubes[(i + 6) % cubes.length]);
        }
    }

    /** Arched colonnade ring (floor 1 plaza / floor 75 colosseum). */
    private static void buildColonnade(ServerLevel level, int cx, int cz,
                                       int ringR, Style s, boolean roman) {
        Block pillar = roman ? Blocks.QUARTZ_PILLAR : Blocks.SANDSTONE;
        Block beam = roman ? Blocks.SMOOTH_QUARTZ : Blocks.CUT_SANDSTONE;
        int pillars = 24;
        for (int i = 0; i < pillars; i++) {
            double angle = i * Math.PI * 2 / pillars;
            int x = cx + (int) Math.round(Math.cos(angle) * ringR);
            int z = cz + (int) Math.round(Math.sin(angle) * ringR);
            // Gaps at the four avenues.
            if (Math.abs(x - cx) <= 2 || Math.abs(z - cz) <= 2) {
                continue;
            }
            for (int y = 1; y <= 7; y++) {
                set(level, x, SURFACE_Y + y, z, pillar);
            }
            set(level, x, SURFACE_Y + 8, z, beam);
            if (i % 2 == 0) {
                set(level, x, SURFACE_Y + 9, z, beam);
                set(level, x, SURFACE_Y + 10, z, Blocks.END_ROD);
            }
        }
        // Arch beam ring joining the pillar tops.
        for (int dx = -ringR - 1; dx <= ringR + 1; dx++) {
            for (int dz = -ringR - 1; dz <= ringR + 1; dz++) {
                double r = Math.hypot(dx, dz);
                if (r >= ringR - 0.6 && r <= ringR + 0.6
                        && Math.abs(dx) > 2 && Math.abs(dz) > 2) {
                    set(level, cx + dx, SURFACE_Y + 8, cz + dz, beam);
                }
            }
        }
    }

    /**
     * Floor 1 はじまりの街 from the reference images: concentric
     * transfer plaza, monument + clock tower (bell, copper dome),
     * arched colonnade, 黒鉄宮 dome with twin spires to the north,
     * market street with striped awnings, terracotta-roof houses.
     */
    private static void buildFloor1(ServerLevel level, int cx, int cz, Style s) {
        // Monument platform + four obelisks around the gate.
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) == 5) {
                    set(level, cx + dx, SURFACE_Y, cz + dz, Blocks.POLISHED_ANDESITE);
                }
            }
        }
        for (int[] ob : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
            int x = cx + ob[0];
            int z = cz + ob[1];
            set(level, x, SURFACE_Y + 1, z, Blocks.SMOOTH_QUARTZ);
            set(level, x, SURFACE_Y + 2, z, Blocks.QUARTZ_PILLAR);
            set(level, x, SURFACE_Y + 3, z, Blocks.QUARTZ_PILLAR);
            set(level, x, SURFACE_Y + 4, z, Blocks.SMOOTH_QUARTZ);
            set(level, x, SURFACE_Y + 5, z, Blocks.END_ROD);
        }
        // 生命の碑 plaque behind the gate.
        box(level, cx - 3, SURFACE_Y + 1, cz - 3, cx + 3, SURFACE_Y + 3, cz - 3,
                Blocks.POLISHED_BLACKSTONE);
        box(level, cx - 3, SURFACE_Y + 4, cz - 3, cx + 3, SURFACE_Y + 4, cz - 3,
                Blocks.SMOOTH_QUARTZ);

        buildClockTower(level, cx, cz - 8);
        buildColonnade(level, cx, cz, 16, s, false);
        buildBlackIronPalace(level, cx, cz);

        // Market street east + south-east, striped awnings.
        buildStall(level, cx + 22, cz - 8, 0);
        buildStall(level, cx + 22, cz + 2, 1);
        buildStall(level, cx + 22, cz + 12, 2);
        buildStall(level, cx + 30, cz - 3, 3);
        buildStall(level, cx + 30, cz + 7, 4);
        buildStall(level, cx + 14, cz + 24, 5);
        buildStall(level, cx + 24, cz + 24, 6);

        // Terracotta-roof town houses south / west / north-west.
        buildHouse(level, cx - 24, cz + 16, s, 0, 4, 3);
        buildHouse(level, cx - 24, cz + 28, s, 2, 3, 3);
        buildHouse(level, cx - 12, cz + 28, s, 0, 4, 2);
        buildHouse(level, cx + 2, cz + 30, s, 3, 3, 3);
        buildHouse(level, cx - 32, cz + 2, s, 0, 3, 3);
        buildHouse(level, cx - 30, cz - 14, s, 2, 4, 3);
        buildHouse(level, cx + 32, cz - 16, s, 0, 3, 3);
        buildHouse(level, cx + 34, cz + 18, s, 2, 3, 2);

        // Cypress trees + ornate street lamps along the avenues.
        for (int[] tree : new int[][]{{-19, -10}, {19, -10}, {-19, 10}, {-10, 20}, {10, -19}}) {
            int x = cx + tree[0];
            int z = cz + tree[1];
            for (int y = 1; y <= 2; y++) {
                set(level, x, SURFACE_Y + y, z, Blocks.DARK_OAK_LOG);
            }
            for (int y = 3; y <= 8; y++) {
                set(level, x, SURFACE_Y + y, z, Blocks.DARK_OAK_LEAVES);
                if (y <= 6) {
                    set(level, x + 1, SURFACE_Y + y, z, Blocks.DARK_OAK_LEAVES);
                    set(level, x - 1, SURFACE_Y + y, z, Blocks.DARK_OAK_LEAVES);
                    set(level, x, SURFACE_Y + y, z + 1, Blocks.DARK_OAK_LEAVES);
                    set(level, x, SURFACE_Y + y, z - 1, Blocks.DARK_OAK_LEAVES);
                }
            }
        }
        for (int d = -36; d <= 36; d += 12) {
            if (Math.abs(d) < 18) {
                continue;
            }
            lampPost(level, cx + 3, cz + d);
            lampPost(level, cx - 3, cz + d);
            lampPost(level, cx + d, cz + 3);
            lampPost(level, cx + d, cz - 3);
        }
    }

    private static void lampPost(ServerLevel level, int x, int z) {
        for (int y = 1; y <= 3; y++) {
            set(level, x, SURFACE_Y + y, z, Blocks.IRON_BARS);
        }
        set(level, x, SURFACE_Y + 4, z, Blocks.LANTERN);
        set(level, x + 1, SURFACE_Y + 4, z, Blocks.RED_BANNER);
    }

    /** Clock tower: shaft, white clock face, bell, copper dome. */
    private static void buildClockTower(ServerLevel level, int tx, int tz) {
        box(level, tx - 2, SURFACE_Y + 1, tz - 2, tx + 2, SURFACE_Y + 2, tz + 2,
                Blocks.SMOOTH_QUARTZ);
        box(level, tx - 1, SURFACE_Y + 3, tz - 1, tx + 1, SURFACE_Y + 13, tz + 1,
                Blocks.QUARTZ_PILLAR);
        // Clock housing + face (south side, seen from the plaza).
        box(level, tx - 2, SURFACE_Y + 14, tz - 2, tx + 2, SURFACE_Y + 17, tz + 2,
                Blocks.SMOOTH_QUARTZ);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 15; dy <= 16; dy++) {
                set(level, tx + dx, SURFACE_Y + dy, tz + 2, Blocks.WHITE_CONCRETE);
            }
        }
        set(level, tx, SURFACE_Y + 16, tz + 2, Blocks.BLACK_CONCRETE);
        set(level, tx, SURFACE_Y + 15, tz + 2, Blocks.BLACK_CONCRETE);
        set(level, tx + 1, SURFACE_Y + 16, tz + 2, Blocks.BLACK_CONCRETE);
        // Open bell stage + copper onion dome.
        for (int[] post : new int[][]{{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) {
            box(level, tx + post[0], SURFACE_Y + 18, tz + post[1],
                    tx + post[0], SURFACE_Y + 20, tz + post[1], Blocks.IRON_BARS);
        }
        set(level, tx, SURFACE_Y + 20, tz, Blocks.BELL);
        box(level, tx - 2, SURFACE_Y + 21, tz - 2, tx + 2, SURFACE_Y + 21, tz + 2,
                Blocks.COPPER_BLOCK);
        box(level, tx - 1, SURFACE_Y + 22, tz - 1, tx + 1, SURFACE_Y + 22, tz + 1,
                Blocks.COPPER_BLOCK);
        set(level, tx, SURFACE_Y + 23, tz, Blocks.COPPER_BLOCK);
        set(level, tx, SURFACE_Y + 24, tz, Blocks.END_ROD);
    }

    /** 黒鉄宮: dark dome + twin spires behind the north colonnade. */
    private static void buildBlackIronPalace(ServerLevel level, int cx, int cz) {
        int fz = cz - 20;
        // Facade with a central arch opening onto the labyrinth road.
        for (int dx = -17; dx <= 17; dx++) {
            for (int y = 1; y <= 9; y++) {
                if (Math.abs(dx) <= 2 && y <= 6) {
                    continue; // arch opening (boss gate stands here)
                }
                if (Math.abs(dx) <= 3 && y == 7) {
                    continue;
                }
                Block block = (y == 9 || Math.abs(dx) == 17)
                        ? Blocks.SMOOTH_QUARTZ
                        : (dx % 4 == 0 ? Blocks.QUARTZ_PILLAR : Blocks.SANDSTONE);
                set(level, cx + dx, SURFACE_Y + y, fz, block);
            }
        }
        // Dome (hemisphere shell) centred behind the facade.
        int domeR = 9;
        int domeZ = cz - 27;
        for (int dx = -domeR; dx <= domeR; dx++) {
            for (int dz = -domeR; dz <= domeR; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > domeR) {
                    continue;
                }
                int y = 9 + (int) Math.round(Math.sqrt(domeR * domeR - d * d) * 0.85);
                set(level, cx + dx, SURFACE_Y + y, domeZ + dz,
                        Blocks.DEEPSLATE_TILES);
            }
        }
        set(level, cx, SURFACE_Y + 18, domeZ, Blocks.END_ROD);
        // Twin minaret spires.
        for (int side = -21; side <= 21; side += 42) {
            int x = cx + side;
            int z = cz - 22;
            box(level, x - 1, SURFACE_Y + 1, z - 1, x + 1, SURFACE_Y + 16, z + 1,
                    Blocks.SMOOTH_QUARTZ);
            box(level, x - 2, SURFACE_Y + 17, z - 2, x + 2, SURFACE_Y + 17, z + 2,
                    Blocks.CUT_SANDSTONE);
            box(level, x - 1, SURFACE_Y + 18, z - 1, x + 1, SURFACE_Y + 21, z + 1,
                    Blocks.DEEPSLATE_TILES);
            set(level, x, SURFACE_Y + 22, z, Blocks.DEEPSLATE_TILES);
            set(level, x, SURFACE_Y + 23, z, Blocks.END_ROD);
        }
    }

    /** Floor 100: red/black palace with a ruby crystal. */
    private static void buildRubyPalace(ServerLevel level, int cx, int cz, Style s) {
        int pz = cz - 18;
        for (int dx = -16; dx <= 16; dx++) {
            for (int y = 1; y <= 11; y++) {
                if (Math.abs(dx) <= 2 && y <= 7) {
                    continue;
                }
                set(level, cx + dx, SURFACE_Y + y, pz,
                        y == 11 ? Blocks.REDSTONE_BLOCK
                                : dx % 4 == 0 ? Blocks.RED_NETHER_BRICKS
                                : Blocks.POLISHED_BLACKSTONE_BRICKS);
            }
        }
        // Grand stairs + throne + ruby crystal over the gate road.
        for (int step = 0; step < 4; step++) {
            box(level, cx - 5 + step, SURFACE_Y + 1, cz + 14 + step,
                    cx + 5 - step, SURFACE_Y + 1, cz + 14 + step,
                    Blocks.POLISHED_BLACKSTONE);
        }
        box(level, cx - 2, SURFACE_Y + 1, cz + 20, cx + 2, SURFACE_Y + 5, cz + 21,
                Blocks.RED_NETHER_BRICKS);
        set(level, cx, SURFACE_Y + 2, cz + 19, Blocks.REDSTONE_BLOCK);
        for (int y = 12; y <= 16; y++) {
            set(level, cx, SURFACE_Y + y, pz, Blocks.REDSTONE_BLOCK);
        }
        set(level, cx, SURFACE_Y + 17, pz, Blocks.AMETHYST_CLUSTER);
        for (int side = -20; side <= 20; side += 40) {
            buildSpireTower(level, cx + side, cz - 14, s);
            buildSpireTower(level, cx + side, cz + 16, s);
        }
    }

    private static void buildSpireTower(ServerLevel level, int x, int z, Style s) {
        box(level, x - 2, SURFACE_Y + 1, z - 2, x + 2, SURFACE_Y + 14, z + 2, s.wall);
        box(level, x - 3, SURFACE_Y + 15, z - 3, x + 3, SURFACE_Y + 15, z + 3, s.roof);
        box(level, x - 1, SURFACE_Y + 16, z - 1, x + 1, SURFACE_Y + 19, z + 1, s.roof);
        set(level, x, SURFACE_Y + 20, z, Blocks.END_ROD);
    }

    private static void buildBossArena(ServerLevel level, int floor,
                                       int cx, int cz, Style s) {
        int az = cz - 34;
        int arenaR = 13;
        for (int dx = -arenaR - 1; dx <= arenaR + 1; dx++) {
            for (int dz = -arenaR - 1; dz <= arenaR + 1; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r > arenaR + 1) {
                    continue;
                }
                int ring = (int) Math.round(r);
                set(level, cx + dx, SURFACE_Y, az + dz,
                        r > arenaR - 1 ? s.accent
                                : ring % 4 == 0 ? s.accent
                                : Blocks.POLISHED_BLACKSTONE_BRICKS);
                if (r > arenaR - 0.5 && r <= arenaR + 1) {
                    if (!(dz > 0 && Math.abs(dx) <= 1)) {
                        for (int y = 1; y <= 7; y++) {
                            set(level, cx + dx, SURFACE_Y + y, az + dz,
                                    y == 7 ? s.accent : s.wall);
                        }
                    }
                }
            }
        }
        for (int[] pillar : new int[][]{{9, 9}, {9, -9}, {-9, 9}, {-9, -9}}) {
            for (int y = 1; y <= 5; y++) {
                set(level, cx + pillar[0], SURFACE_Y + y, az + pillar[1], s.accent);
            }
            set(level, cx + pillar[0], SURFACE_Y + 6, az + pillar[1], s.lamp);
        }
        set(level, cx, SURFACE_Y + 1, az + arenaR + 3, ModBlocks.BOSS_GATE.get());
    }

    // ---- bosses ----------------------------------------------------

    /** Named boss per canonical floor; other floors cycle the roster. */
    static RegistryObject<EntityType<BossEntity>> bossTypeFor(int floor) {
        return switch (floor) {
            case 1 -> ModEntities.ILLFANG_KOBOLD_LORD;
            case 10 -> ModEntities.KAGACHI_SAMURAI_LORD;
            case 35 -> ModEntities.NICHOLAS_RENEGADE;
            case 55 -> ModEntities.XRPHAN_WHITE_WYRM;
            case 74 -> ModEntities.GLEAM_EYES;
            case 75 -> ModEntities.SKULL_REAPER;
            case 85 -> ModEntities.SWORD_GOLEM;
            case 90 -> ModEntities.FATAL_SCYTHE;
            case 95 -> ModEntities.ABYSSAL_HORROR;
            case 100 -> ModEntities.INCARNATE_OF_RADIUS;
            default -> {
                List<RegistryObject<EntityType<BossEntity>>> cycle = List.of(
                        ModEntities.ILLFANG_KOBOLD_LORD, ModEntities.KAGACHI_SAMURAI_LORD,
                        ModEntities.GLEAM_EYES, ModEntities.SKULL_REAPER,
                        ModEntities.NICHOLAS_RENEGADE, ModEntities.XRPHAN_WHITE_WYRM,
                        ModEntities.SWORD_GOLEM, ModEntities.FATAL_SCYTHE);
                yield cycle.get((floor - 1) % cycle.size());
            }
        };
    }

    public static boolean summonFloorBoss(ServerPlayer player, int floor) {
        ServerLevel level = (ServerLevel) player.level();
        BlockPos c = center(floor);
        BlockPos arena = new BlockPos(c.getX(), SURFACE_Y + 1, c.getZ() - 34);
        boolean alive = !level.getEntitiesOfClass(BossEntity.class,
                new AABB(arena).inflate(40),
                e -> e.isAlive()
                        && e.getPersistentData().getInt(TAG_FLOOR) == floor).isEmpty();
        if (alive) {
            player.sendSystemMessage(Component.literal("§cボスは既に出現している"));
            return false;
        }
        BossEntity boss = bossTypeFor(floor).get().create(level);
        if (boss == null) {
            return false;
        }
        boss.moveTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5, 0.0F, 0.0F);
        var health = boss.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(Math.max(health.getBaseValue(), 180.0 + floor * 14.0));
        }
        var attack = boss.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) {
            attack.setBaseValue(Math.max(attack.getBaseValue(), 8.0 + floor * 0.28));
        }
        boss.setHealth(boss.getMaxHealth());
        boss.getPersistentData().putInt(TAG_FLOOR, floor);
        boss.setPersistenceRequired();
        level.addFreshEntity(boss);
        for (ServerPlayer nearby : level.getEntitiesOfClass(ServerPlayer.class,
                new AABB(arena).inflate(96))) {
            nearby.sendSystemMessage(Component.literal(
                    "§4《" + floorName(floor) + " ボス》が出現した"));
        }
        return true;
    }

    @SubscribeEvent
    public static void onBossDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof BossEntity boss)
                || !(boss.level() instanceof ServerLevel level)
                || !isAincrad(level)) {
            return;
        }
        int floor = boss.getPersistentData().getInt(TAG_FLOOR);
        if (floor < 1) {
            return;
        }
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class,
                new AABB(boss.blockPosition()).inflate(128))) {
            if (floor >= 100) {
                player.sendSystemMessage(Component.literal(
                        "§6《アインクラッド完全攻略》 紅玉宮のボスを討伐した！"));
            } else if (unlocked(player) <= floor) {
                player.getPersistentData().putInt(TAG_UNLOCKED, floor + 1);
                player.sendSystemMessage(Component.literal(
                        "§6" + floorName(floor) + " 攻略！ "
                                + floorName(floor + 1) + "が解放された（転移門から移動）"));
            }
        }
    }

    // ---- ambient town life -------------------------------------------

    private static void spawnAmbient(ServerLevel level, int floor,
                                     int cx, int cz, Style s) {
        // Villagers in the town (more on floor 1's market street).
        int villagers = floor == 1 ? 6 : floor == 100 ? 0 : 3;
        for (int i = 0; i < villagers; i++) {
            double angle = i * Math.PI * 2 / Math.max(1, villagers) + floor;
            int x = cx + (int) Math.round(Math.cos(angle) * (s.plazaR + 3));
            int z = cz + (int) Math.round(Math.sin(angle) * (s.plazaR + 3));
            spawnAmbientMob(level, floor, EntityType.VILLAGER, x, z,
                    floor == 1 ? "はじまりの街の住民" : "第" + floor + "層の住民");
        }
        EntityType<?> animal = switch (floor) {
            case 2, 35, 59 -> EntityType.COW;
            case 8, 39 -> EntityType.SHEEP;
            case 20, 47 -> EntityType.BEE;
            case 22 -> EntityType.CAT;
            case 28 -> EntityType.WOLF;
            default -> null;
        };
        if (animal != null) {
            int[] fc = featureCenter(floor, cx, cz);
            int ax = fc[0];
            int az = fc[1];
            if (floor == 22) {
                az += 13; // south shore, not in the lake
            } else if (floor == 28) {
                ax += 11;
                az += 11; // foot of the hill
            }
            for (int i = 0; i < 4; i++) {
                spawnAmbientMob(level, floor, animal,
                        ax - 3 + i * 2, az + (i % 2) * 3 - 1, null);
            }
        }
    }

    private static void spawnAmbientMob(ServerLevel level, int floor,
                                        EntityType<?> type, int x, int z, String name) {
        BlockPos pos = new BlockPos(x, SURFACE_Y + 1, z);
        if (!level.getBlockState(pos).isAir()
                || !level.getBlockState(pos.above()).isAir()) {
            return;
        }
        Mob mob = (Mob) type.create(level);
        if (mob == null) {
            return;
        }
        mob.moveTo(x + 0.5, SURFACE_Y + 1.0, z + 0.5, 0.0F, 0.0F);
        if (name != null) {
            mob.setCustomName(Component.literal(name));
        }
        mob.getPersistentData().putInt(TAG_FLOOR, floor);
        mob.getPersistentData().putBoolean(TAG_AMBIENT, true);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
    }

    // ---- floor enemies (Aincrad-only) ------------------------------

    /** Larger per-band pools; each floor picks a rotated trio. */
    private static final EntityType<?>[][] BAND_POOLS = {
        {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER,
         EntityType.CREEPER, EntityType.ZOMBIE_VILLAGER, EntityType.WITCH},
        {EntityType.HUSK, EntityType.SKELETON, EntityType.SPIDER,
         EntityType.CREEPER, EntityType.PILLAGER, EntityType.ZOMBIE},
        {EntityType.ZOMBIE, EntityType.PILLAGER, EntityType.CAVE_SPIDER,
         EntityType.SKELETON, EntityType.VINDICATOR, EntityType.CREEPER},
        {EntityType.STRAY, EntityType.ZOMBIE, EntityType.SKELETON,
         EntityType.CREEPER, EntityType.SPIDER, EntityType.PILLAGER},
        {EntityType.ZOMBIE, EntityType.WITCH, EntityType.SPIDER,
         EntityType.CAVE_SPIDER, EntityType.SKELETON, EntityType.DROWNED},
        {EntityType.BLAZE, EntityType.WITHER_SKELETON, EntityType.MAGMA_CUBE,
         EntityType.GHAST, EntityType.PIGLIN_BRUTE, EntityType.HOGLIN},
        {EntityType.HUSK, EntityType.PILLAGER, EntityType.VINDICATOR,
         EntityType.RAVAGER, EntityType.SKELETON, EntityType.WITCH},
        {EntityType.ZOMBIE, EntityType.WITCH, EntityType.ENDERMAN,
         EntityType.SPIDER, EntityType.SKELETON, EntityType.CREEPER},
        {EntityType.WITHER_SKELETON, EntityType.VINDICATOR, EntityType.ENDERMAN,
         EntityType.EVOKER, EntityType.PILLAGER, EntityType.WITCH},
        {EntityType.ENDERMAN, EntityType.SHULKER, EntityType.WITHER_SKELETON,
         EntityType.EVOKER, EntityType.VEX, EntityType.BLAZE},
    };

    private static EntityType<?>[] mobTypesFor(int floor) {
        EntityType<?>[] known = switch (floor) {
            case 1 -> new EntityType<?>[]{EntityType.ZOMBIE, EntityType.SPIDER, EntityType.SKELETON};
            case 2 -> new EntityType<?>[]{EntityType.VINDICATOR, EntityType.PILLAGER, EntityType.ZOMBIE}; // トーラス族
            case 3 -> new EntityType<?>[]{EntityType.SPIDER, EntityType.CAVE_SPIDER, EntityType.WITCH};
            case 4 -> new EntityType<?>[]{EntityType.DROWNED, EntityType.SKELETON, EntityType.ZOMBIE};
            case 5 -> new EntityType<?>[]{EntityType.HUSK, EntityType.SKELETON, EntityType.ZOMBIE};
            case 6 -> new EntityType<?>[]{EntityType.SILVERFISH, EntityType.SPIDER, EntityType.WITCH};
            case 19 -> new EntityType<?>[]{EntityType.ZOMBIE_VILLAGER, EntityType.SKELETON, EntityType.WITCH};
            case 20 -> new EntityType<?>[]{EntityType.SPIDER, EntityType.CAVE_SPIDER, EntityType.SILVERFISH};
            case 28 -> new EntityType<?>[]{EntityType.SKELETON, EntityType.ZOMBIE, EntityType.PILLAGER};
            case 35 -> new EntityType<?>[]{EntityType.ZOMBIE, EntityType.SPIDER, EntityType.WITCH};
            case 55 -> new EntityType<?>[]{EntityType.VINDICATOR, EntityType.PILLAGER, EntityType.RAVAGER};
            case 65 -> new EntityType<?>[]{EntityType.WITHER_SKELETON, EntityType.WITCH, EntityType.VEX};
            case 75 -> new EntityType<?>[]{EntityType.VINDICATOR, EntityType.EVOKER, EntityType.PILLAGER};
            case 100 -> new EntityType<?>[]{EntityType.WITHER_SKELETON, EntityType.EVOKER, EntityType.VEX};
            default -> null;
        };
        if (known != null) {
            return known;
        }
        EntityType<?>[] pool = BAND_POOLS[(floor - 1) / 10];
        return new EntityType<?>[]{
            pool[floor % pool.length],
            pool[(floor + 2) % pool.length],
            pool[(floor + 4) % pool.length],
        };
    }

    private static int tickCounter;

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ++tickCounter % 60 != 0) {
            return;
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (!isAincrad(player.level())) {
                continue;
            }
            spawnFloorMobs(player);
        }
    }

    private static void spawnFloorMobs(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        int floor = floorAt(player.blockPosition());
        BlockPos c = center(floor);
        long nearby = level.getEntitiesOfClass(Mob.class,
                new AABB(player.blockPosition()).inflate(48),
                e -> e.isAlive()
                        && e.getPersistentData().getInt(TAG_FLOOR) == floor
                        && !e.getPersistentData().getBoolean(TAG_AMBIENT)
                        && !(e instanceof BossEntity)).size();
        if (nearby >= 10) {
            return;
        }
        Random random = new Random(level.getGameTime() + player.getId());
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = 24 + random.nextDouble() * 16;
            int x = player.getBlockX() + (int) Math.round(Math.cos(angle) * dist);
            int z = player.getBlockZ() + (int) Math.round(Math.sin(angle) * dist);
            double fromCenter = Math.hypot(x - c.getX(), z - c.getZ());
            double fromArena = Math.hypot(x - c.getX(), z - (c.getZ() - 34));
            if (fromCenter < 18 || fromCenter > RADIUS - 3 || fromArena < 18) {
                continue;
            }
            BlockPos pos = new BlockPos(x, SURFACE_Y + 1, z);
            if (!level.getBlockState(pos).isAir()
                    || !level.getBlockState(pos.above()).isAir()) {
                continue;
            }
            EntityType<?>[] types = mobTypesFor(floor);
            Mob mob = (Mob) types[random.nextInt(types.length)].create(level);
            if (mob == null) {
                return;
            }
            mob.moveTo(x + 0.5, SURFACE_Y + 1.0, z + 0.5,
                    random.nextFloat() * 360.0F, 0.0F);
            var health = mob.getAttribute(Attributes.MAX_HEALTH);
            if (health != null) {
                health.setBaseValue(health.getBaseValue() * (1.0 + floor * 0.09));
            }
            var attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
            if (attack != null) {
                attack.setBaseValue(attack.getBaseValue() * (1.0 + floor * 0.05));
            }
            mob.setHealth(mob.getMaxHealth());
            mob.setCustomName(Component.literal("第" + floor + "層の魔物"));
            mob.getPersistentData().putInt(TAG_FLOOR, floor);
            mob.setPersistenceRequired();
            level.addFreshEntity(mob);
            return;
        }
    }
}
