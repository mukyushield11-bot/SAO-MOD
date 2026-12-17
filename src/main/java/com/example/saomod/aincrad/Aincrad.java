package com.example.saomod.aincrad;

import com.example.saomod.ModBlocks;
import com.example.saomod.ModItems;
import com.example.saomod.ModEntities;
import com.example.saomod.SaoMod;
import com.example.saomod.entity.BossEntity;
import com.example.saomod.entity.InsectMobEntity;
import com.example.saomod.entity.SlimeMobEntity;
import com.example.saomod.mobkit.KitMobs;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

/**
 * fix174: アインクラッド別ディメンション (saomod:aincrad), 1-100層.
 * fix190: 階層設定データ化し、1-6層は街配置・地形・フィールド・
 * 迷宮導線自体を変える (共通テンプレへの上乗せではない).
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
 * radius 80, surface y=64. Generation is versioned with a marker
 * under the transfer gate; older floors regenerate once on next
 * visit (island surface is rebuilt, so player builds on the island
 * itself are overwritten).
 *
 * fix197: floors 1-10 are four times the area (radius 160
 * instead of 80; quadrant offsets scale with it). Town + transfer
 * gate stay at the island centre; the
 * four quadrants beyond the town are assigned per floor at random
 * (deterministic seed): one dungeon quadrant (boss arena /
 * labyrinth), two easy-enemy field quadrants and one landmark
 * quadrant (feature + outer districts), divided by cross walls
 * with gate openings. Field mobs only spawn in the field
 * quadrants and scale more gently (easy enemies).
 *
 * fix200: the dungeon quadrant is a stronghold-like labyrinth on
 * every floor (rectangular maze of stone-brick corridors with a
 * roof, dead ends and iron-bar windows, winding from the corner
 * entrance on the diagonal avenue to the boss room at the far
 * end; themed mobs spawn inside the maze). The transfer gate is
 * embedded flush in the centre of a wide polished-blackstone
 * monument wall under a pale quartz cap, facing the arrival
 * point south of the plaza.
 *
 * fix202: floor 1's boss is Illfang the Kobold Lord and his
 * boss room is rebuilt as the palace hall from the reference
 * image: pale tiled floor, long green carpet with white swirl
 * pattern running from the maze entrance to a raised throne
 * dais at the far end (Illfang spawns on the dais, facing the
 * entrance), quartz colonnade with arched stained-glass
 * windows, red kobold banners, chandeliers and a roofed hall.
 *
 * fix203: dungeon walls are dedicated Immortal Object blocks
 * (ModBlocks.DUNGEON_WALL variants, bedrock-grade, vanilla
 * textures); the remaining dungeon structure (accent rows, iron
 * bars, hall glass / roof / floor, throne) is protected by
 * ImmortalObject + isDungeonStructure below. Trying to break
 * any of them (or vanilla bedrock / end portal etc.) shows the
 * purple "Immortal Object" popup. Generation marker is now the
 * dungeon-wall block under the gate, so fix202 floors rebuild
 * once with the new wall blocks.
 *
 * fix223: a floor's map is generated on the first teleport
 * only. Generated floors are recorded in AincradFloorData
 * (dimension SavedData); teleporting back never rebuilds /
 * reloads the map again, even across MOD updates that change
 * the generation marker (older markers are recognised and
 * adopted, not rebuilt). The gate chunks of the most recently
 * visited floors stay force-loaded, so returning to them does
 * not reload chunks from disk either.
 *
 * fix221: every floor (boss room outside the town) has a sealed
 * ascension stair behind the boss room leading up to the next
 * floor's transfer-gate shrine. Defeating the floor boss opens
 * the sealed path; right-clicking the gate at the top activates
 * it, unlocking (and travelling to) the next floor. Town gates
 * only travel to already-activated floors.
 *
 * fix220: everything outside the towns/villages is dungeon.
 * The two field quadrants AND the landmark quadrant (outside its
 * settlements) are hostile dungeon field: themed mobs spawn
 * anywhere beyond the safe zones and ruined dungeon structures
 * (broken walls / arches / tower stubs / altars) are scattered
 * there. Safe zones are the centre town around the transfer
 * gate (gateSafeRadius, wider than the town radius) and each
 * outer settlement; a periodic guard discards hostile mobs that
 * wander into the gate safe zone and clears targets on players
 * inside it, so the transfer gate is always safe. Floor 22
 * keeps its canonical no-monster field.
 *
 * fix225: the labyrinth contains treasure chests (filled loot),
 * trap rooms and spawner rooms, dressed with pillars / banners /
 * lanterns / cobwebs. Trap and spawner rooms are larger 2x2-cell
 * halls; entering a trap room ambushes the player with a pack of
 * themed mobs (re-arms after 5 minutes), and spawners are plain
 * vanilla spawners the player can break. Counts are capped by
 * dungeon scale (dungeonScale): small (town / large landmark
 * floors) 1 each, medium (two natural field quadrants) 2 each,
 * large (the whole floor is a dungeon: labyrinth / ruins /
 * ghost themes, floors 27 / 65 / 100) 3 each.
 *
 * fix228: floor-1 enemy roster is the supplied FieldMobs rigs:
 * ダイアウルフ (forest / plains, pouncing pack hunter) and
 * アクアスライム (plains, biased toward water in the field; hops
 * at its target) in the field, labyrinth, trap and spawner rooms.
 * コボルト・ウォーリア is NOT in the field roster: it only
 * appears beside Illfang in the boss room (BossEntity). Safe
 * zones (town / transfer gate / settlements) are unchanged.
 *
 * fix238: towns/villages are a safe zone (圏内). No damage
 * lands on anyone inside it (monsters, residents, players --
 * attacks, projectiles, explosions and environmental damage
 * alike; only void / /kill bypass), and nobody inside it can
 * deal damage to anyone outside it either. The labyrinth
 * rectangle is excluded from the zone, so on floors 11+ the
 * maze corner nearest the town stays a dungeon even though
 * it falls inside the gate safe radius.
 *
 * fix251: terrain themes per 10-floor band, assigned in order:
 * 1-10 草原・森林, 11-20 岩山・牧草地, 21-30 巨大樹林,
 * 31-40 水路・湖, 41-50 古代遺跡, 51-60 迷宮,
 * 61-70 竹林・和風集落, 71-80 湿地・毒沼, 81-90 荒野・峡谷,
 * 91-100 火山・竜の巣. The band drives the island palette,
 * town wall/roof defaults, landmark feature pool, field terrain
 * (buildFieldTerrain now covers floors 11+ too), two themed
 * field-quadrant landmarks (buildBandThemeLandmarks: rocky peak
 * / giant tree / lake+waterfall / temple / outdoor maze / torii
 * + bamboo grove / poison swamp + stilt hut / mesa + fossil /
 * volcano + dragon nest), the mob pool and ambient animals.
 * Canonical floors keep their own overrides on top (47 flower,
 * 55 iron capital, 61 fortress, 65 old castle, 75 colosseum,
 * 100 Ruby Palace, ...), towns/safe zones (圏内), the labyrinth
 * quadrant and boss progression are untouched, and per fix223
 * already-generated floors are never rebuilt -- the themes only
 * appear on floors visited for the first time.
 *
 * fix257 (floors 1-10 first): every quadrant has its own
 * transfer gate at a deterministic random spot in the quadrant
 * (sketch: cross-divided disc, red dot = gate). Within 20
 * blocks of a quadrant gate is safe zone (圏内, no damage /
 * no hostile spawns, guarded like the centre gate); outside
 * the centre town, settlements and gate circles the whole
 * floor is dungeon field / labyrinth as before. Quadrant
 * terrain themes are randomised per floor (deterministic
 * seed): about 40% of floors are one theme across all four
 * quadrants, the rest give each quadrant a different theme
 * from the ten fix251 themes. The theme drives the quadrant
 * surface palette, field terrain and field-mob pool; the
 * centre town, boss labyrinth and canonical builds stay.
 * Floors 11+ keep the fix251 band themes for now. Enemy mob
 * textures are user-made; none are created here.
 *
 * fix287: the quadrant gates + random quadrant themes expand
 * to floors 11-20 (the next 10-floor batch). Those floors also
 * grow to radius 160 / scale 2 like floors 1-10, so the gate
 * spots, 14x14 labyrinth, outer settlements (landmark quadrant,
 * safe radius 18), themed boss hall and field-quadrant
 * landmarks (now following each quadrant's own theme, spots
 * scaled out) all fit the same geometry. Centre town, canonical
 * builds (11 Taft / 19 Raberg / 20 sunny forest), boss
 * progression and the 20-block gate safe circles are unchanged;
 * floors 21+ keep radius 80 + band themes. Per fix223 already
 * generated 11-20 floors are not rebuilt -- the expansion only
 * appears on first visit / in a new world.
 *
 * fix195: every floor gets the floor-1 transfer-gate plaza
 * (concentric paving, obelisks, monument plaque, clock tower,
 * colonnade ring) and the widened island is filled with outer
 * districts (houses / stalls / towers / village clusters on three
 * rings, themed per floor layout). Floor 1's boss arena becomes a
 * walled kobold labyrinth dungeon far north of the town, so the
 * boss is fought inside a dungeon away from the main town.
 *
 * fix307: only floor 1 (はじまりの街, the main town) keeps the
 * centre plaza / town / arrival gate. Floors 2-100 have no
 * centre plaza, monument, clock tower, colonnade or centre
 * town houses; instead there is exactly one peripheral transfer
 * gate (in a field quadrant, 20-block 圏内) and teleporting to
 * the floor arrives at that gate. Outer settlements, outer
 * districts, landmarks, the labyrinth and the ascension gate
 * are unchanged. Already-generated floors are retrofitted once
 * (centre plaza cleared, extra quadrant gates removed, the one
 * peripheral gate built) and recorded in AincradFloorData so
 * the retrofit never repeats.
 *
 * fix427: every floor doubles in diameter (floors 1-20 radius
 * 160 -&gt; 320, floors 21-100 radius 80 -&gt; 160; centres move to a
 * 1024 grid so islands never overlap). Already-generated floors
 * regenerate once at the new centre on next visit (progression
 * is kept; the old island is left behind at the old coordinates).
 * The labyrinth cell pitch grows 5 -&gt; 8 (7x7 rooms/corridors,
 * 4-wide doors, 9-high walls), trap/spawner halls become 15x15,
 * and the boss room radius grows 13 -&gt; 22 with a taller, wider
 * hall, so large mobs no longer spawn buried in walls. Spawn
 * checks now test the mob's actual hitbox. All four quadrants
 * gain grand arches, pavilions, fountains and lamp/banner
 * avenues in their theme colours, on top of denser small
 * buildings, ruins and props.
 *
 * fix432: one theme per floor (the band theme) across the
 * whole island -- quadrant themes and the cross walls dividing
 * the quadrants are gone; only the town / settlements / gate
 * safe circles stay separate. Nine floors (27 / 37 / 50 / 53 /
 * 58 / 65 / 73 / 84 / 93) have no labyrinth district at all:
 * the maze covers the whole floor (38x38 cells clipped to the
 * island disc, rim wall, entry at the transfer-gate plaza,
 * which stays a 20-block safe pocket), with no field, landmark,
 * settlements or outer districts. Already-generated floors
 * regenerate once on next visit (layout432 bit, progression
 * kept), like fix427.
 *
 * fix436: named floors keep a fixed field instead of the
 * band/random layout: 1 はじまりの街, 47 フローリア +
 * 思い出の丘 (fix435), 55 グランザム + 西の山 (the western
 * snow mountain of 心の温度, with ゼーファン's nest on its
 * slope), 74 カームデット's rocky field with グリームアイズ
 * as boss, 75 コリニア (Roman main town, colosseum in front
 * of the fixed south transfer gate), and 100 紅玉宮 where
 * the whole floor is the boss room (no field / maze /
 * settlements / trash mobs; a safe gate antechamber at the
 * south rim, entering the palace hall starts the fight and
 * seals the corridor). Already-generated 55 / 75 / 100
 * regenerate once on next visit (layout436 bit, progression
 * kept, player builds on those floors overwritten); 1 / 47 /
 * 74 already had their fixed builds and are not rebuilt.
 *
 * fix434: twelve wide-field floors (24 / 41 / 60 / 79 / 98
 * jungle, 32 / 52 / 71 / 88 snow mountain, 46 savanna, 64
 * desert oasis, 82 volcanic field) are the counterpart of
 * the whole-dungeon floors: no labyrinth district at all --
 * the whole island is open relief terrain (mountains /
 * jungle canopy / dunes / lava pools, a river through the
 * jungle) fought over in the field, with the boss in an
 * open-air arena (low broken ring, no roof / hall / maze;
 * entering the ring still starts the fight and the
 * ascension stair stays). Gate / settlements stay flat safe
 * clearings, a trail runs gate -> arena, field mobs spawn
 * on the actual terrain height in every quadrant (denser),
 * and already-generated wide floors regenerate once on next
 * visit (layout434 bit, progression kept).
 *
 * fix439: floor 28 joins the wide-field floors as a bleak
 * rocky plain (stone / cobblestone / gravel, rock spires,
 * dead bushes, no labyrinth) where wolf monsters dominate
 * the field pool (dire / night / red-fang wolves, floor-
 * scaled). Already-generated floor 28 regenerates once on
 * next visit (layout439 bit, progression kept).
 *
 * fix435: floor 47 思い出の丘 (Hill of Memories) at the
 * landmark-quadrant feature centre: a circular flower garden
 * (brick cross/ring paths, four fountains, cherry trees, a
 * quartz colonnade ring with four entrances) with the monument
 * stele in the middle. Touching / right-clicking the stele
 * gives one プネウマの花 per in-game day per player
 * (familiar revival item). The garden is 圏内. Built once,
 * including a one-time retrofit onto an already-generated
 * floor 47 (recorded in AincradFloorData).
 *
 * fix441: floor 22 is fixed as コラルの村 (the main town,
 * around the fixed south transfer gate: log houses, market
 * stalls, a well, farms and residents, all 圏内) plus the
 * log house on the south shore of the south-west lake
 * (near the outer rim, forest and water all around, its
 * own 圏内), joined by a lakeside path. The floor is
 * forest and water -- a big SW lake, the SE pond, dense
 * spruce/oak/birch woods outside the NW labyrinth -- and
 * no field monsters spawn (configFor fieldMonsters=false,
 * as before; only the labyrinth / boss room stay hostile).
 * Generic settlements / outer districts / band landmarks /
 * decor / grand architecture are skipped on 22 so nothing
 * overwrites the fixed field. An already-generated floor
 * 22 regenerates once on next visit (layout441 bit,
 * progression kept, player builds on 22 overwritten).
 *
 * fix440: floor 35 is a named fixed floor -- ミーシェ, the
 * white-wall / red-roof pastoral main town in the south
 * (fixed south transfer gate, farm plots, pastures, a well
 * and market stalls; the town rectangle is 圏内), and the
 * 迷いの森 (Forest of Wandering) across the north-east: a
 * 4x3 grid of 36-block forest areas walled by dense spruce
 * hedges with arch openings. Staying in one area for a
 * minute shuffles that area's connections (openings close /
 * open at random, at least two stay open, never onto a
 * player standing in the opening), with a message / sound /
 * leaf particles. The giant twisted dead fir stands in the
 * east-centre area and 背教者ニコラス is fixed-spawned under
 * it as a field guardian (no floor tag, so it neither opens
 * the ascension path nor blocks the boss-room ニコラス;
 * respawns 20 minutes after being killed). The labyrinth /
 * boss room stay in the north-west. An already-generated
 * floor 35 regenerates once on next visit (layout440 bit,
 * progression kept, player builds overwritten).
 *
 * fix438: floor 50 アルゲード is a main town again (it was
 * a whole-dungeon floor in fix432): the transfer gate is
 * fixed at the south of the island and a dense, cluttered
 * Chinese-downtown maze of narrow alleys spreads around it
 * (whitewashed houses/shops with red pillars and grey tiled
 * roofs, market stalls, lanterns, shop banners, town wall
 * with paifang gates), with エギルの店 by the gate plaza
 * (エギル fixed behind its counter) and キリトの家. The
 * town is 圏内; field / labyrinth / boss stay outside it.
 * Already-generated floor 50 regenerates once on next visit
 * (layout438 bit, progression kept, player builds on floor
 * 50 overwritten).
 *
 * fix332: floor 55's field has the ice dragon's nest
 * (氷のドラゴンの巣) on the west side: a snow / packed-ice bowl
 * with an ice-spike rim, 白竜の排泄物ブロック inside (breaking
 * one drops 白竜のうんこ), and ゼーファン・ザ・ホワイトウィルム
 * guaranteed to be there (respawns 5 minutes after being
 * killed; dung blocks refill on the same timer). The nest wyrm
 * is a field guardian only -- it carries no floor tag, so
 * killing it does not open the ascension path and does not
 * block the boss-room ゼーファン summon. Already-generated
 * floor 55 is retrofitted once (recorded in AincradFloorData).
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class Aincrad {

    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(
            Registries.DIMENSION, new ResourceLocation(SaoMod.MOD_ID, "aincrad"));

    public static final String TAG_UNLOCKED = "saomod_aincrad_unlocked";
    public static final String TAG_FLOOR = "saomod_aincrad_floor";
    /** Highest floor whose boss this player has defeated (fix221);
     *  the next floor unlocks only when its gate is activated. */
    public static final String TAG_CLEARED = "saomod_aincrad_cleared";
    /** fix283: floors this player has actually visited (bitmask,
     *  floors 1-64 / 65-100). Unvisited floors show as ？？？ with
     *  a grey lock in the transfer-gate list. */
    static final String TAG_VISITED_LO = "saomod_aincrad_visited_lo";
    static final String TAG_VISITED_HI = "saomod_aincrad_visited_hi";
    static final String TAG_AMBIENT = "saomod_aincrad_ambient";
    /** fix332: marks the floor-55 nest ゼーファン (field guardian,
     *  deliberately no TAG_FLOOR -- see ensureWhiteWyrmNest). */
    static final String TAG_WHITE_WYRM_NEST = "saomod_white_wyrm_nest";
    /** fix440: marks the giant-fir 背教者ニコラス (field
     *  guardian, deliberately no TAG_FLOOR -- see
     *  ensureNicholasFir). */
    static final String TAG_NICHOLAS_FIR = "saomod_nicholas_fir";

    /** fix427: centres 1024 apart, radius doubled (see header). */
    static final int SPACING = 1024;
    static final int RADIUS = 160;
    /** fix427: labyrinth cell pitch (was 5; 7x7 interior). */
    static final int DUNGEON_CELL = 8;
    /** fix427: boss-room radius (was 13). */
    static final int ARENA_R = 28; // fix510: building boss hall inner radius

    /** fix427: floors 1-20 radius 320, floors 21-100 radius 160
     *  (both double the pre-fix427 diameter). */
    static int radiusFor(int floor) {
        return R6Grid.floor(floor).r;
    }

    private static int scaleFor(int floor) {
        return floor <= 20 ? 4 : 2;
    }
    /** Boss arena centre offset into the dungeon quadrant (fix197). */
    static final int ARENA_OFFSET = 42;
    /** Landmark feature centre offset into its quadrant (fix197). */
    static final int FEATURE_OFFSET = 46;

    // Quadrants: 0=NE(+,-) 1=NW(-,-) 2=SE(+,+) 3=SW(-,+).
    private static final int[][] QUADRANT_SIGNS = {
        {1, -1}, {-1, -1}, {1, 1}, {-1, 1}};

    /**
     * fix197: per-floor random quadrant assignment (deterministic
     * seed, so regeneration and mob spawning agree). Returns the
     * shuffled quadrant order: [dungeon, landmark, field, field].
     */
    private static int[] quadrantRoles(int floor) {
        int[] order = {0, 1, 2, 3};
        Random random = new Random(0x51A0C4ADL + floor * 104729L);
        for (int i = order.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int tmp = order[i];
            order[i] = order[j];
            order[j] = tmp;
        }
        return order;
    }

    private static int dungeonQuadrant(int floor) {
        return quadrantRoles(floor)[0];
    }

    /** fix436: named floors with a fixed field (see header). */
    static boolean namedFloor(int floor) {
        return switch (floor) {
            case 1, 35, 47, 55, 74, 75, 100 -> true; // fix440: 35 ミーシェ
            default -> false;
        };
    }

    /** fix436: named floors whose fixed field is new in this
     *  layout and which regenerate once if already generated. */
    static boolean namedLayout436Floor(int floor) {
        return floor == 55 || floor == 75 || floor == 100;
    }

    private static int landmarkQuadrant(int floor) {
        return quadrantRoles(floor)[1];
    }

    /**
     * fix432: floors with no labyrinth district -- the whole
     * floor is one dungeon (maze from rim to rim, entry at the
     * transfer gate). A few floors only, spread over the bands
     * from 21 up (27 迷宮区ロンバール / 65 古城迷宮 fit
     * canonically; 50 アルゲード left this list in fix438 --
     * it is a main town); canonical boss floors, the
     * main town, floor 22 (no monsters) and floor 100 are out.
     */
    static boolean wholeDungeonFloor(int floor) {
        return switch (floor) {
            case 27, 37, 53, 58, 65, 73, 84, 93 -> true;
            default -> false;
        };
    }

    /**
     * fix434: wide-field floors -- no labyrinth district, the
     * whole island is open terrain (snow mountain / jungle /
     * savanna / desert / volcanic field) and the boss is
     * fought in an open-air arena. Spread over the bands from
     * 21 up; canonical boss floors, whole-dungeon floors,
     * floor 22 (no monsters) and floor 100 are out.
     */
    public static boolean wideFieldFloor(int floor) {
        return switch (floor) {
            case 24, 28, 32, 41, 46, 52, 60, 64, 71, 79, 82, 88, 98
                    -> true;
            default -> false;
        };
    }

    // Wide-field biomes (fix434).
    private static final int W_JUNGLE = 0, W_SNOW = 1,
            W_SAVANNA = 2, W_DESERT = 3, W_VOLCANO = 4, W_WOLF = 5;

    private static int wideFieldBiome(int floor) {
        return switch (floor) {
            case 32, 52, 71, 88 -> W_SNOW;
            case 46 -> W_SAVANNA;
            case 64 -> W_DESERT;
            case 82 -> W_VOLCANO;
            case 28 -> W_WOLF; // fix439 wolf plain
            default -> W_JUNGLE;
        };
    }

    private static String wideFieldLabel(int floor) {
        return switch (wideFieldBiome(floor)) {
            case W_SNOW -> "広い雪山";
            case W_SAVANNA -> "広いサバンナ草原";
            case W_DESERT -> "広い砂漠とオアシス";
            case W_VOLCANO -> "広い火山原";
            case W_WOLF -> "狼ヶ原（岩ばかりの殺風景な原野）";
            default -> "広いジャングル";
        };
    }

    /** Quadrant index of an offset, or -1 on the cross axes. */
    private static int quadrantOf(int dx, int dz) {
        if (dx == 0 || dz == 0) {
            return -1;
        }
        return dz < 0 ? (dx > 0 ? 0 : 1) : (dx > 0 ? 2 : 3);
    }

    private static boolean isFieldQuadrant(int floor, int dx, int dz) {
        int q = quadrantOf(dx, dz);
        int[] roles = quadrantRoles(floor);
        return q == roles[2] || q == roles[3];
    }

    // ---- fix257 quadrant gates + random quadrant themes -------
    // Floors 1-10 first (user: まず10層まで優先), expanded to
    // floors 11-20 in fix287 and to every floor in fix330
    // (アインクラッド100層まで実装). Quadrant themes now cover
    // floors 1-100; the transfer gate itself stays one peripheral
    // gate on floors 2+ (fix307), 20 blocks around it is 圏内.
    // Island radius/scale are unchanged (160 on floors 1-20, 80
    // above) so already-generated floors keep their geometry.

    /** fix257: safe radius around each quadrant transfer gate. */
    static final int QUADRANT_GATE_SAFE_RADIUS = 20;

    private static boolean quadrantGateFloor(int floor) {
        return floor >= 1 && floor <= 100;
    }

    /**
     * fix257: terrain theme per quadrant (index = quadrant
     * 0=NE 1=NW 2=SE 3=SW, value = BAND_NAMES index).
     * fix432: unified -- every quadrant wears the floor's band
     * theme, so a floor reads as one world (town aside).
     */
    private static int[] quadrantThemes(int floor) {
        // fix432: one theme per floor (its band theme) across
        // the whole island; quadrants no longer differ.
        // fix436: named floors wear their fixed world, not
        // the band theme (74 is rocky, not the 71-80 swamp).
        int theme = switch (floor) {
            case 1, 35, 47, 75 -> 0; // grass / ミーシェ / flower / Roman
            case 55 -> 5;          // iron capital stone
            case 74 -> 1;          // rocky mountains
            case 100 -> 9;         // Ruby Palace black/red
            default -> bandFor(floor);
        };
        return new int[]{theme, theme, theme, theme};
    }

    private static int themeForQuadrant(int floor, int quadrant) {
        if (quadrant < 0 || quadrant > 3) {
            return bandFor(floor);
        }
        return quadrantThemes(floor)[quadrant];
    }

    /** Arrival label suffix (fix432: unified theme). */
    private static String quadrantThemeLabel(int floor) {
        return wholeDungeonFloor(floor)
                ? "階層全体が迷宮"
                : wideFieldFloor(floor)
                        ? wideFieldLabel(floor)
                        : BAND_NAMES[bandFor(floor)];
    }

    /**
     * fix257: deterministic random gate spot inside a quadrant
     * (the red dot in the sketch). Kept away from the centre
     * town, boss arena / labyrinth rectangle, landmark feature
     * and outer settlements, so the gate plaza never overwrites
     * them and its 20-block safe circle stays reachable.
     * Returns the offset from the island centre.
     */
    private static int[] quadrantGateOffset(int floor, int quadrant) {
        int[] sign = QUADRANT_SIGNS[quadrant];
        int[] arena = arenaCenter(floor, 0, 0);
        int[] feature = featureCenter(floor, 0, 0);
        List<int[]> settlements = settlementCenters(floor, 0, 0);
        // fix287: keep the gate plaza off the field-quadrant
        // theme landmarks on floors 11-20 (scaled spots, same
        // formula as buildBandThemeLandmarks).
        if (floor > 10) {
            int[] roles = quadrantRoles(floor);
            for (int variant = 0; variant < 2; variant++) {
                int[] lsign = QUADRANT_SIGNS[roles[2 + variant]];
                boolean swap = (floor + variant) % 2 == 0;
                settlements.add(new int[]{
                    lsign[0] * (swap ? 54 : 30) * scaleFor(floor),
                    lsign[1] * (swap ? 30 : 54) * scaleFor(floor)});
            }
        }
        DungeonGeom maze = dungeonGeom(floor, 0, 0);
        Random random = new Random(0x6A7EF257L + floor * 32452843L
                + quadrant * 49979687L);
        // fix427: gate spot range scales with the doubled island.
        int scale = scaleFor(floor);
        int base = 19 * scale;
        int span = 44 * scale;
        double minR = 31 * scale;
        double maxR = 69 * scale;
        int clear = 15 * scale;
        for (int attempt = 0; attempt < 200; attempt++) {
            int dx = sign[0] * (base + random.nextInt(span));
            int dz = sign[1] * (base + random.nextInt(span));
            double r = Math.hypot(dx, dz);
            if (r < minR || r > maxR) {
                continue;
            }
            if (Math.hypot(dx - arena[0], dz - arena[1]) < clear
                    || Math.hypot(dx - feature[0], dz - feature[1]) < clear) {
                continue;
            }
            boolean nearSettlement = false;
            for (int[] spot : settlements) {
                if (Math.hypot(dx - spot[0], dz - spot[1]) < clear) {
                    nearSettlement = true;
                    break;
                }
            }
            if (nearSettlement) {
                continue;
            }
            // fix436: floor 55's gate stays off the west snow
            // mountain / dragon nest (hostile field ground).
            if (floor == 55 && Math.hypot(dx + 112, dz + 4) < 64) {
                continue;
            }
            // Outside the labyrinth rectangle (with margin), so
            // the safe circle does not swallow the maze entrance.
            // fix432: whole-dungeon floors have no outside -- the
            // gate plaza is the maze entrance, so no avoidance.
            if (!wholeDungeonFloor(floor) && !wideFieldFloor(floor)
                    && dx >= maze.x0() - 10 && dx <= maze.x0() + maze.n() * DUNGEON_CELL + 10
                    && dz >= maze.z0() - 10
                    && dz <= maze.z0() + maze.n() * DUNGEON_CELL + 10) {
                continue;
            }
            return new int[]{dx, dz};
        }
        // Deterministic fallback (not expected to be reached).
        return new int[]{sign[0] * 59 * scale,
                sign[1] * 20 * scale};
    }

    /** fix307: only floor 1 is the main town (はじまりの街). */
    static boolean mainTownFloor(int floor) {
        return floor == 1;
    }

    /** fix307: the one peripheral-gate quadrant on floors 2+
     *  (a field quadrant, away from the labyrinth / landmark). */
    private static int peripheralGateQuadrant(int floor) {
        return quadrantRoles(floor)[2];
    }

    /** fix307: centre of the one peripheral gate (floors 2+). */
    private static int[] peripheralGateCenter(int floor, int cx, int cz) {
        if (floor == 50) {
            // fix438: アルゲード's gate is the town centre.
            return algadeCenter(cx, cz);
        }
        if (floor == 22) {
            // fix440: ミーシェ's gate at the south end of the
            // main street, town to its north.
            return new int[]{cx, cz + 124};
        }
        if (floor == 22) {
            // fix441: the gate stands in コラルの村 (main town).
            return new int[]{cx, cz + 76};
        }
        // fix436: fixed south gates -- 75 コリニア's gate faces
        // the colosseum / Roman town to its north, 100 紅玉宮's
        // gate sits in the safe antechamber at the south rim.
        if (floor == 75) {
            return new int[]{cx, cz + 128};
        }
        if (floor == 100) {
            return new int[]{cx, cz + 138};
        }
        int[] off = quadrantGateOffset(floor,
                peripheralGateQuadrant(floor));
        return new int[]{cx + off[0], cz + off[1]};
    }

    /**
     * fix307: arrival transfer-gate block position. Floor 1
     * arrives at the centre main-town gate; floors 2-100 arrive
     * at their one peripheral gate.
     */
    public static BlockPos arrivalGatePos(int floor) {
        floor = Math.max(1, Math.min(100, floor));
        return R6Map.pos(floor,R6Grid.floor(floor).gate);
    }

    /**
     * Transfer-gate centres with a 20-block 圏内: floor 1 keeps
     * its four quadrant gates (fix257); floors 2-100 have
     * exactly one peripheral gate (fix307).
     */
    private static List<int[]> quadrantGateCenters(int floor,
                                                   int cx, int cz) {
        List<int[]> out = new ArrayList<>();
        if (!mainTownFloor(floor)) {
            out.add(peripheralGateCenter(floor, cx, cz));
            return out;
        }
        if (!quadrantGateFloor(floor)) {
            return out;
        }
        for (int q = 0; q < 4; q++) {
            int[] off = quadrantGateOffset(floor, q);
            out.add(new int[]{cx + off[0], cz + off[1]});
        }
        return out;
    }

    /**
     * fix220: safe radius around the transfer gate (island
     * centre). Wider than the town radius so the plaza, arrival
     * point and the whole centre town are guaranteed safe.
     */
    static int gateSafeRadius(int floor) {
        return Math.max(configFor(floor).townRadius() + 6, 28);
    }

    /** fix220: safe radius around each outer settlement. */
    static final int SETTLEMENT_SAFE_RADIUS = 18;

    /** Outer settlement centres (fix217 floors 2-10, fix287
     *  extends them to floors 11-20, fix330 to every floor;
     *  radius-80 floors use closer spots that fit the island). */
    private static List<int[]> settlementCenters(int floor, int cx, int cz) {
        List<int[]> out = new ArrayList<>();
        // fix432: whole-dungeon floors have no settlements --
        // the gate safe pocket is the only town ground.
        if (floor >= 2 && floor != 35 && !wholeDungeonFloor(floor)) {
            int[] sign = QUADRANT_SIGNS[landmarkQuadrant(floor)];
            int f = scaleFor(floor) / 2;
            int[][] spots = {{70 * f, 34 * f}, {34 * f, 70 * f}};
            for (int[] spot : spots) {
                out.add(new int[]{cx + sign[0] * spot[0],
                        cz + sign[1] * spot[1]});
            }
        }
        return out;
    }

    /**
     * fix220: towns/villages are the only safe ground. True for
     * the centre town around the transfer gate and for each
     * outer settlement; everywhere else is dungeon.
     */
    private static boolean isSafeZone(int floor, int cx, int cz,
                                      double x, double z) {
        return R6Grid.floor(floor).protectedArea(x-cx,z-cz);
    }

    /**
     * fix238: is this entity inside a town/village safe zone
     * (圏内)? Same ground as the fix220 safe zones (centre town
     * around the transfer gate + outer settlements), except the
     * labyrinth rectangle never counts: on floors 11+ the maze
     * corner nearest the town lies inside the gate safe radius,
     * but it is dungeon, not town.
     */
    public static boolean inSafeZone(Entity entity) {
        if (!isAincrad(entity.level())) {
            return false;
        }
        int floor = floorAt(entity.blockPosition());
        BlockPos c = center(floor);
        if (!isSafeZone(floor, c.getX(), c.getZ(),
                entity.getX(), entity.getZ())) {
            return false;
        }
        return entity.getY() >= SURFACE_Y - 8;
    }

    /** Last 圏内 warning per player (game time), anti-spam. */
    private static final java.util.Map<java.util.UUID, Long>
            SAFE_ZONE_WARNED = new java.util.HashMap<>();

    private static void warnSafeZone(ServerPlayer player,
                                     boolean attackerInside) {
        long now = player.level().getGameTime();
        Long last = SAFE_ZONE_WARNED.get(player.getUUID());
        if (last != null && now - last < 40) {
            return;
        }
        SAFE_ZONE_WARNED.put(player.getUUID(), now);
        player.displayClientMessage(Component.literal(attackerInside
                ? "§e圏内ではダメージを与えられない"
                : "§e圏内の相手にはダメージが当たらない"), true);
    }

    /**
     * fix238: 圏内 damage nullification. Damage never lands on
     * anyone inside a town/village safe zone (monsters,
     * residents and players alike, from attacks, projectiles,
     * explosions or the environment), and nobody inside the
     * zone can deal damage to anyone outside it. Only damage
     * that bypasses invulnerability (void, /kill) still applies,
     * so nobody can get permanently stuck; the creative Object
     * Eraser tool keeps working as an admin tool. Self HP costs
     * of arts (setHealth) are not damage and still apply.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingAttack(LivingAttackEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !isAincrad(victim.level())
                || event.getSource()
                        .is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        Entity attacker = event.getSource().getEntity();
        boolean attackerInside = attacker != null
                && attacker != victim && inSafeZone(attacker);
        if (attackerInside || inSafeZone(victim)) {
            event.setCanceled(true);
            if (attacker instanceof ServerPlayer player) {
                warnSafeZone(player, attackerInside);
            }
        }
    }

    /** Boss arena centre for a floor (dungeon quadrant, fix197). */
    private static int[] arenaCenter(int floor, int cx, int cz) {
        int[] boss=R6Grid.floor(floor).boss;
        return new int[]{cx+boss[0],cz+boss[2]};
    }
    /** Package-visible arena centre for AincradStructures. */
    static int[] arenaCenterFor(int floor, int cx, int cz) {
        return arenaCenter(floor, cx, cz);
    }

    static final int SURFACE_Y = 64;

    /** Fixed floor-name list (index 1-100). Edit here only. */
    static final String[] FLOOR_NAMES = new String[101];
    static {
        for (int i=1;i<=100;i++) FLOOR_NAMES[i]="第"+i+"層 "+R6Grid.floor(i).name;
    }

    public static String floorName(int floor) {
        return FLOOR_NAMES[Math.max(1, Math.min(100, floor))];
    }

    public static BlockPos center(int floor) {
        R6Grid.Floor m=R6Grid.floor(Math.max(1,Math.min(100,floor)));
        return new BlockPos(m.x(),SURFACE_Y,m.z());
    }

    /** Floor whose island contains (or is nearest to) a position. */
    public static int floorAt(BlockPos pos) {
        int mapped=R6Grid.locate(pos.getX(),pos.getZ());
        if (mapped>0) return mapped; // Outside R6, keep the old grid for return travel.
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

    /** Highest floor boss defeated by this player (fix221). */
    public static int cleared(ServerPlayer player) {
        return Math.max(0, Math.min(100,
                player.getPersistentData().getInt(TAG_CLEARED)));
    }

    /** fix283: has this player been to the floor? Activated
     *  floors (1..unlocked) count as visited, so existing players
     *  keep the names they already know. */
    public static boolean hasVisited(ServerPlayer player, int floor) {
        floor = Math.max(1, Math.min(100, floor));
        if (floor <= unlocked(player)) {
            return true;
        }
        long bits = player.getPersistentData().getLong(
                floor <= 64 ? TAG_VISITED_LO : TAG_VISITED_HI);
        return (bits & (1L << ((floor - 1) % 64))) != 0;
    }

    private static void markVisited(ServerPlayer player, int floor) {
        String tag = floor <= 64 ? TAG_VISITED_LO : TAG_VISITED_HI;
        long bits = player.getPersistentData().getLong(tag);
        player.getPersistentData().putLong(tag,
                bits | (1L << ((floor - 1) % 64)));
    }

    /** fix283: floor name as this player may see it. Unvisited
     *  floors are masked server-side (the real name is not sent
     *  to the client); creative sees every name for testing. */
    public static String displayFloorName(ServerPlayer player, int floor) {
        floor = Math.max(1, Math.min(100, floor));
        if (player.isCreative() || hasVisited(player, floor)) {
            return floorName(floor);
        }
        return "第" + floor + "層 ？？？";
    }

    // ---- travel ----------------------------------------------------

    public static boolean teleportToFloor(ServerPlayer player, int floor) {
        floor = Math.max(1, Math.min(100, floor));
        if (!player.isCreative() && floor > unlocked(player)) {
            player.sendSystemMessage(Component.literal(
                    "§c" + displayFloorName(player, floor)
                            + "は未解放。ボスを倒して次層を解放しよう"));
            return false;
        }
        return doTeleportToFloor(player, floor);
    }

    /**
     * fix221: transfer-gate travel. Destinations are only the
     * floors whose gate has been activated (1..unlocked); the
     * next floor opens by defeating this floor's boss, climbing
     * the ascension stair behind the boss room and activating
     * the gate at the top (activateAscensionGate).
     */
    public static boolean teleportViaGate(ServerPlayer player, int floor) {
        floor = Math.max(1, Math.min(100, floor));
        if (!player.isCreative() && floor > unlocked(player)) {
            player.sendSystemMessage(Component.literal(
                    "§c" + displayFloorName(player, floor)
                            + "の転移門は未アクティベート（解放済みは第"
                            + unlocked(player) + "層まで。ボスを倒して上層の転移門を起動しよう）"));
            return false;
        }
        return doTeleportToFloor(player, floor);
    }

    // ---- ascension stair / next-floor gate (fix221) ----------------

    /** Gate block position of the ascension shrine above a floor's
     *  boss room (null on floor 100: no floor above). */
    public static BlockPos ascensionGatePos(int floor) {
        if (floor < 1 || floor >= 100) {
            return null;
        }
        return R6Map.pos(floor,R6Grid.floor(floor).next);
    }

    public static boolean isAscensionGate(BlockPos pos) {
        BlockPos gate = ascensionGatePos(floorAt(pos));
        return gate != null && gate.equals(pos);
    }

    /**
     * fix221: right-clicking the gate at the top of the ascension
     * stair activates the next floor's transfer gate for this
     * player and travels there. Requires having defeated this
     * floor's boss (or already having the next floor unlocked,
     * e.g. from before fix221); creative bypasses for testing.
     */
    public static boolean activateAscensionGate(ServerPlayer player,
                                                BlockPos pos) {
        int floor = floorAt(pos);
        if (floor >= 100) {
            return false;
        }
        if (!player.isCreative() && cleared(player) < floor
                && unlocked(player) <= floor) {
            player.sendSystemMessage(Component.literal(
                    "§c転移門は封印されている。第" + floor
                            + "層のボスを倒すと道が開く"));
            return false;
        }
        boolean newly = unlocked(player) <= floor;
        if (newly) {
            player.getPersistentData().putInt(TAG_UNLOCKED, floor + 1);
        }
        player.sendSystemMessage(Component.literal(
                "§6転移門をアクティベートした！ "
                        + floorName(floor + 1) + "へ進めるようになった"));
        return doTeleportToFloor(player, floor + 1);
    }

    /** Open the sealed ascension path after a boss defeat. */
    private static void openAscensionPath(ServerLevel level, int floor) {
        if (floor >= 100) {
            return;
        }
        BlockPos exit=ascensionGatePos(floor);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                exit.getX()+.5,exit.getY()+1.5,exit.getZ()+.5,80,.6,1.6,1.6,.05);
        level.playSound(null,exit,net.minecraft.sounds.SoundEvents.END_PORTAL_SPAWN,
                net.minecraft.sounds.SoundSource.BLOCKS,.7F,1.2F);
    }

    private static boolean doTeleportToFloor(ServerPlayer player, int floor) {
        ServerLevel level = player.server.getLevel(DIMENSION);
        if (level == null) {
            player.sendSystemMessage(Component.literal(
                    "§cアインクラッド・ディメンションが見つからない"));
            return false;
        }
        if(level.getMinBuildHeight()>-104 || level.getMaxBuildHeight()<260) {
            player.sendSystemMessage(Component.literal("§cR6用の高さ設定が反映されていません。転移を中止しました。"));
            return false;
        }
        ensureFloor(level, floor);
        R6Grid.Floor map=R6Grid.floor(floor);
        BlockPos spawn=R6Map.pos(floor,map.entry);
        BlockPos gate=arrivalGatePos(floor);
        if(!level.getBlockState(gate).is(ModBlocks.AINCRAD_GATE.get()) ||
                !level.getBlockState(spawn).getCollisionShape(level,spawn).isEmpty() ||
                !level.getBlockState(spawn.above()).getCollisionShape(level,spawn.above()).isEmpty() ||
                level.getBlockState(spawn.below()).getCollisionShape(level,spawn.below()).isEmpty()){
            player.sendSystemMessage(Component.literal("§cR6の到着地点を確認できないため、転移を中止しました。"));
            return false;
        }
        markVisited(player, floor);
        float yaw=floor==100?0.0F:floor==70?90.0F:180.0F;
        player.teleportTo(level,spawn.getX()+.5,spawn.getY(),spawn.getZ()+.5,yaw,0);
        player.sendSystemMessage(Component.literal("§b《アインクラッド》 "+floorName(floor)+" §7- "+map.theme));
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

    /** fix367: 転移結晶 -- back to the transfer gate of the
     *  floor the player is currently on (no unlock check: the
     *  player is already on that floor). */
    public static boolean returnToGate(ServerPlayer player) {
        if (!isAincrad(player.level())) {
            return false;
        }
        return doTeleportToFloor(player, floorAt(player.blockPosition()));
    }

    /** One-line theme shown on arrival; also documents each floor. */
    static String floorThemeLabel(int floor) {
        String base = switch (floor) {
            case 1 -> "転移門広場・黒鉄宮・市場のはじまりの街";
            case 2 -> "牛の層・テーブルマウンテンの街ウルバス";
            case 3 -> "森の層・巨大樹の街ズムフトと蜘蛛の洞窟";
            case 4 -> "水路の都ロービアとヨフェル城";
            case 5 -> "遺跡の街カルルインと地下墓地";
            case 6 -> "パズルの街スタキオンと星形の湖";
            case 7 -> "渓谷と滝の層・竹林の集落";
            case 8 -> "牧歌的なフリーベン・花と牧場の村";
            case 9 -> "鍾乳洞と結晶の層・岩窟の集落";
            case 10 -> "千蛇城・城下町と蛇の石像";
            case 11 -> "レンガと石の街タフト";
            case 19 -> "ゴーストタウン、ラーベルグ";
            case 20 -> "昆虫のひだまりの森";
            case 22 -> "主街区コラルの村と南西の湖畔ログハウス"
                    + "（森林と水・フィールドモンスターなし）";
            case 27 -> "迷宮区ロンバール";
            case 28 -> "岩と狼の狼ヶ原";
            case 35 -> "白壁赤屋根のミーシェと迷いの森";
            case 39 -> "緑豊かな田舎町";
            case 47 -> "花の街フローリアと思い出の丘";
            case 48 -> "水車の街リンダース";
            case 49 -> "石造りのにぎやかなミュージェン";
            case 50 -> "迷路のような下町アルゲード";
            case 55 -> "鉄の都グランザムと西の山・ゼーファンの巣";
            case 56 -> "丘の要塞とパニの村";
            case 57 -> "観光客で賑わうマーテン";
            case 59 -> "高地の田舎町ダナク";
            case 61 -> "白亜の城塞都市セルムブルグ";
            case 65 -> "ホラーな古城迷宮";
            case 74 -> "岩山に囲まれたカームデット・グリームアイズの迷宮";
            case 75 -> "主街区コリニア（古代ローマ風の街並み・転移門前のコロシアム）";
            case 100 -> "紅玉宮（階層全体がボス部屋）";
            default -> BAND_NAMES[(floor - 1) / 10] + "・" + FEATURE_NAMES[featureFor(floor)];
        };
        // fix432: one theme per floor; whole-dungeon floors say
        // so, canonical floors name their band theme (the
        // default label already contains it).
        if (wholeDungeonFloor(floor)) {
            // fix436: named floors are their fixed field alone.
        if (namedFloor(floor)) {
            return base;
        }
        return base + "（" + quadrantThemeLabel(floor) + "）";
        }
        if (wideFieldFloor(floor)) {
            return base + "（" + wideFieldLabel(floor)
                    + "・迷宮区なし）";
        }
        if (floor == 22) {
            return base; // fix441: fixed field alone
        }
        boolean canonical = !base.startsWith(BAND_NAMES[(floor - 1) / 10]);
        return floor > 10 && canonical
                ? base + "（" + BAND_NAMES[(floor - 1) / 10] + "）" : base;
    }

    /** fix251: terrain theme per 10-floor band, in order. */
    private static final String[] BAND_NAMES = {
        "草原・森林", "岩山・牧草地", "巨大樹林", "水路・湖", "古代遺跡",
        "迷宮", "竹林・和風集落", "湿地・毒沼", "荒野・峡谷", "火山・竜の巣",
    };

    /** fix251: band index 0-9 for a floor. */
    private static int bandFor(int floor) {
        return (Math.max(1, Math.min(100, floor)) - 1) / 10;
    }

    // Landmark feature ids.
    private static final int F_POND = 0, F_HILL = 1, F_RUINS = 2, F_FLOWERS = 3,
            F_CRYSTAL = 4, F_MARKET = 5, F_CHANNEL = 6, F_GIANT_TREE = 7,
            F_MAZE = 8, F_CASTLE = 9, F_GHOST = 10, F_PASTURE = 11,
            F_CROPS = 12, F_SPIRES = 13, F_MUSHROOM = 14, F_LAVA = 15;

    private static final String[] FEATURE_NAMES = {
        "湖", "丘", "遺跡", "花畑", "結晶", "市場", "水路", "巨木",
        "迷路", "城", "廃墟", "牧場", "畑", "尖塔", "キノコ", "溶岩",
    };

    /**
     * fix251: landmark features rotate inside the band theme's
     * pool, so neighbours differ but stay on-theme (giant trees
     * in the 巨大樹林 band, ponds/channels in 水路・湖, mazes in
     * the 迷宮 band, lava in 火山・竜の巣, ...). Canonical floors
     * override s.feature in styleFor as before.
     */
    private static final int[][] BAND_FEATURES = {
        {F_FLOWERS, F_POND, F_HILL, F_PASTURE},          // 草原・森林
        {F_HILL, F_PASTURE, F_CROPS, F_FLOWERS},         // 岩山・牧草地
        {F_GIANT_TREE, F_POND, F_FLOWERS, F_GIANT_TREE}, // 巨大樹林
        {F_POND, F_CHANNEL, F_FLOWERS, F_MARKET},        // 水路・湖
        {F_RUINS, F_CRYSTAL, F_CASTLE, F_GHOST},         // 古代遺跡
        {F_MAZE, F_RUINS, F_GHOST, F_MAZE},              // 迷宮
        {F_POND, F_FLOWERS, F_GIANT_TREE, F_MARKET},     // 竹林・和風集落
        {F_POND, F_MUSHROOM, F_RUINS, F_GHOST},          // 湿地・毒沼
        {F_HILL, F_SPIRES, F_RUINS, F_PASTURE},          // 荒野・峡谷
        {F_LAVA, F_CRYSTAL, F_SPIRES, F_CASTLE},         // 火山・竜の巣
    };

    private static int featureFor(int floor) {
        int[] pool = BAND_FEATURES[bandFor(floor)];
        return pool[Math.floorMod(floor * 7 + 3, pool.length)];
    }

    // ---- floor style -----------------------------------------------

    private static class Style {
        Block surface, sub, accent, wall, roof, road, plaza, log, leaves, lamp, edgeWall;
        int feature, houses, plazaR, plazaShape, roadPattern, trees, roofStyle;
        int houseHeight = 3;
    }

    // Town layouts: the street plan itself differs, not just palette.
    private static final int L_GENERIC = 0, L_CAPITAL = 1, L_CRATER = 2,
            L_TREE = 3, L_CANAL = 4, L_RUINS = 5, L_PUZZLE = 6;

    /**
     * Per-floor generation config (fix190). One place decides town
     * scale/layout, safe (no field-mob) radius, dungeon style and
     * whether the field spawns monsters at all; Style carries the
     * palette/vegetation and mobTypesFor the roster.
     */
    private record FloorConfig(int layout, int townRadius, int dungeonStyle,
                               boolean fieldMonsters) { }

    private static FloorConfig configFor(int floor) {
        return switch (floor) {
            case 1 -> new FloorConfig(L_CAPITAL, 22, 1, true);
            case 2 -> new FloorConfig(L_CRATER, 23, 2, true);
            case 3 -> new FloorConfig(L_TREE, 21, 3, true);
            case 4 -> new FloorConfig(L_CANAL, 21, 4, true);
            case 5 -> new FloorConfig(L_RUINS, 19, 5, true);
            case 6 -> new FloorConfig(L_PUZZLE, 21, 6, true);
            case 7 -> new FloorConfig(L_GENERIC, 20, 3, true);
            case 8 -> new FloorConfig(L_GENERIC, 22, 0, true);
            case 9 -> new FloorConfig(L_GENERIC, 19, 5, true);
            case 10 -> new FloorConfig(L_GENERIC, 23, 1, true);
            case 22 -> new FloorConfig(L_GENERIC, 24, 0, false); // no field mobs
            case 35 -> new FloorConfig(L_GENERIC, 40, 3, true); // fix440 ミーシェ
            // fix436: named floors.
            case 55 -> new FloorConfig(L_GENERIC, 22, 1, true);
            case 74 -> new FloorConfig(L_GENERIC, 20, 1, true);
            case 75 -> new FloorConfig(L_GENERIC, 40, 0, true);
            case 100 -> new FloorConfig(L_GENERIC, 24, 0, false);
            default -> new FloorConfig(L_GENERIC,
                    15 + (floor % 4), floor % 7, true);
        };
    }

    /**
     * fix251 per-band base: surface, sub, accent, log, leaves.
     * Bands in BAND_NAMES order (草原・森林 ... 火山・竜の巣).
     */
    private static final Block[][] THEMES = {
        // 草原・森林
        {Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.COBBLESTONE, Blocks.OAK_LOG, Blocks.OAK_LEAVES},
        // 岩山・牧草地
        {Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.STONE, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES},
        // 巨大樹林
        {Blocks.GRASS_BLOCK, Blocks.PODZOL, Blocks.MOSSY_COBBLESTONE, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_LEAVES},
        // 水路・湖
        {Blocks.GRASS_BLOCK, Blocks.SAND, Blocks.SMOOTH_STONE, Blocks.BIRCH_LOG, Blocks.BIRCH_LEAVES},
        // 古代遺跡
        {Blocks.STONE, Blocks.COBBLESTONE, Blocks.MOSSY_STONE_BRICKS, Blocks.OAK_LOG, Blocks.OAK_LEAVES},
        // 迷宮
        {Blocks.STONE_BRICKS, Blocks.COBBLESTONE, Blocks.MOSSY_STONE_BRICKS, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_LEAVES},
        // 竹林・和風集落 (log=BAMBOO_BLOCK: scatter makes groves)
        {Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.STONE_BRICKS, Blocks.BAMBOO_BLOCK, Blocks.OAK_LEAVES},
        // 湿地・毒沼
        {Blocks.GRASS_BLOCK, Blocks.MUD, Blocks.MOSSY_COBBLESTONE, Blocks.MANGROVE_LOG, Blocks.MANGROVE_LEAVES},
        // 荒野・峡谷 (leaves=DEAD_BUSH: scatter makes dead trees)
        {Blocks.TERRACOTTA, Blocks.RED_SAND, Blocks.RED_TERRACOTTA, Blocks.ACACIA_LOG, Blocks.DEAD_BUSH},
        // 火山・竜の巣
        {Blocks.BLACKSTONE, Blocks.BASALT, Blocks.MAGMA_BLOCK, Blocks.CRIMSON_STEM, Blocks.NETHER_WART_BLOCK},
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
        // fix251: lamp / rim wall follow the band theme.
        s.lamp = (band == 5 || band == 7 || band == 9)
                ? Blocks.SOUL_LANTERN : Blocks.LANTERN;
        s.edgeWall = (band == 9) ? Blocks.BLACKSTONE_WALL
                : (band == 8) ? Blocks.RED_NETHER_BRICK_WALL
                : (band == 4 || band == 7) ? Blocks.MOSSY_STONE_BRICK_WALL
                : (band == 5) ? Blocks.DEEPSLATE_BRICK_WALL
                : Blocks.STONE_BRICK_WALL;
        // fix251: band town defaults (canonical floors override
        // below): bamboo-plank Japanese houses, stone-brick
        // labyrinth town, blackstone volcano town, etc.
        switch (band) {
            case 1 -> { s.wall = Blocks.COBBLESTONE; s.roof = Blocks.HAY_BLOCK; }
            case 2 -> { s.wall = Blocks.DARK_OAK_PLANKS; s.roof = Blocks.MOSS_BLOCK; }
            case 3 -> { s.wall = Blocks.SANDSTONE; s.roof = Blocks.BLUE_TERRACOTTA; }
            case 4 -> { s.wall = Blocks.MOSSY_STONE_BRICKS; s.roof = Blocks.DEEPSLATE_TILES; }
            case 5 -> { s.wall = Blocks.STONE_BRICKS; s.roof = Blocks.DEEPSLATE_TILES;
                        s.road = Blocks.COBBLESTONE; }
            case 6 -> { s.wall = Blocks.BAMBOO_PLANKS; s.roof = Blocks.DARK_OAK_PLANKS;
                        s.road = Blocks.GRAVEL; s.plaza = Blocks.STONE_BRICKS; }
            case 7 -> { s.wall = Blocks.MANGROVE_PLANKS; s.roof = Blocks.MUD_BRICKS; }
            case 8 -> { s.wall = Blocks.TERRACOTTA; s.roof = Blocks.RED_TERRACOTTA;
                        s.road = Blocks.GRAVEL; }
            case 9 -> { s.wall = Blocks.POLISHED_BLACKSTONE_BRICKS;
                        s.roof = Blocks.RED_NETHER_BRICKS;
                        s.road = Blocks.POLISHED_BLACKSTONE;
                        s.plaza = Blocks.POLISHED_BLACKSTONE; }
            default -> { }
        }
        s.feature = featureFor(floor);
        s.houses = 3 + (floor % 4);
        s.plazaR = 7 + (floor % 4);
        s.plazaShape = floor % 3;      // 0 circle, 1 square, 2 diamond
        s.roadPattern = floor % 3;     // 0 cross, 1 ring+cross, 2 diagonals
        // fix251: vegetation density per band (dense giant-tree
        // forest / bamboo groves, sparse labyrinth / wasteland).
        s.trees = new int[]{26, 14, 36, 16, 8, 4, 30, 22, 8, 8}[band]
                + (floor * 7) % 10;
        s.roofStyle = floor % 4;       // 0 gable, 1 flat, 2 pyramid, 3 tower
        s.houseHeight = 3 + (floor % 3);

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
                s.feature = F_PASTURE; s.houses = 5; s.plazaShape = 0;
                s.plazaR = 8; s.roadPattern = 1; s.houseHeight = 3;
            }
            case 3 -> { // forest / giant trees
                s.surface = Blocks.GRASS_BLOCK; s.log = Blocks.DARK_OAK_LOG;
                s.leaves = Blocks.DARK_OAK_LEAVES; s.wall = Blocks.OAK_PLANKS;
                s.roof = Blocks.MOSS_BLOCK; s.feature = F_GIANT_TREE;
                s.trees = 38; s.houses = 0; s.plazaR = 6; s.plazaShape = 0;
                s.road = Blocks.DIRT_PATH; s.plaza = Blocks.MOSS_BLOCK;
            }
            case 4 -> { // water city
                s.surface = Blocks.GRASS_BLOCK; s.wall = Blocks.WHITE_TERRACOTTA;
                s.roof = Blocks.BLUE_TERRACOTTA; s.road = Blocks.SMOOTH_STONE;
                s.plaza = Blocks.SMOOTH_QUARTZ; s.feature = F_CHANNEL;
                s.houses = 8; s.trees = 8; s.plazaR = 8; s.plazaShape = 1;
                s.houseHeight = 5;
            }
            case 5 -> { // ruins, blue stone
                s.surface = Blocks.STONE; s.sub = Blocks.COBBLESTONE;
                s.accent = Blocks.PRISMARINE_BRICKS; s.wall = Blocks.PRISMARINE_BRICKS;
                s.roof = Blocks.DARK_PRISMARINE; s.feature = F_RUINS;
                s.trees = 5; s.houses = 5; s.plazaR = 9; s.plazaShape = 1;
                s.road = Blocks.COBBLESTONE; s.houseHeight = 4;
            }
            case 6 -> { // puzzle cubes
                s.surface = Blocks.GRASS_BLOCK; s.wall = Blocks.SMOOTH_QUARTZ;
                s.roof = Blocks.WHITE_CONCRETE; s.accent = Blocks.QUARTZ_BLOCK;
                s.feature = F_CHANNEL; s.houses = 0; s.plazaShape = 1;
                s.plazaR = 8; s.road = Blocks.QUARTZ_BLOCK; s.trees = 6;
            }
            case 8 -> { // フリーベン pastoral (fix217)
                s.surface = Blocks.GRASS_BLOCK; s.wall = Blocks.OAK_PLANKS;
                s.roof = Blocks.BIRCH_PLANKS; s.log = Blocks.BIRCH_LOG;
                s.leaves = Blocks.BIRCH_LEAVES; s.road = Blocks.DIRT_PATH;
                s.plaza = Blocks.OAK_PLANKS; s.feature = F_FLOWERS;
                s.houses = 6; s.trees = 24; s.plazaR = 9; s.plazaShape = 0;
                s.houseHeight = 3;
            }
            case 7 -> { // gorge, waterfalls, bamboo (fix217)
                s.surface = Blocks.GRASS_BLOCK; s.sub = Blocks.MOSS_BLOCK;
                s.accent = Blocks.MOSSY_COBBLESTONE; s.wall = Blocks.BAMBOO_PLANKS;
                s.roof = Blocks.DARK_OAK_PLANKS; s.log = Blocks.BAMBOO_BLOCK;
                s.leaves = Blocks.OAK_LEAVES; s.road = Blocks.GRAVEL;
                s.plaza = Blocks.MOSSY_STONE_BRICKS; s.feature = F_POND;
                s.houses = 5; s.trees = 30; s.plazaR = 8; s.plazaShape = 0;
                s.houseHeight = 4;
            }
            case 9 -> { // dripstone cavern / crystal (fix217)
                s.surface = Blocks.DEEPSLATE; s.sub = Blocks.TUFF;
                s.accent = Blocks.DRIPSTONE_BLOCK; s.wall = Blocks.DEEPSLATE_BRICKS;
                s.roof = Blocks.DEEPSLATE_TILES; s.log = Blocks.DRIPSTONE_BLOCK;
                s.leaves = Blocks.AMETHYST_BLOCK; s.road = Blocks.COBBLED_DEEPSLATE;
                s.plaza = Blocks.POLISHED_DEEPSLATE; s.lamp = Blocks.SOUL_LANTERN;
                s.feature = F_CRYSTAL; s.houses = 4; s.trees = 16;
                s.plazaR = 8; s.plazaShape = 2; s.houseHeight = 4;
            }
            case 10 -> { // 千蛇城 castle town (fix217)
                s.surface = Blocks.GRASS_BLOCK; s.sub = Blocks.DIRT;
                s.accent = Blocks.STONE_BRICKS; s.wall = Blocks.WHITE_TERRACOTTA;
                s.roof = Blocks.DARK_OAK_PLANKS; s.log = Blocks.CHERRY_LOG;
                s.leaves = Blocks.CHERRY_LEAVES; s.road = Blocks.STONE_BRICKS;
                s.plaza = Blocks.SMOOTH_STONE; s.feature = F_CASTLE;
                s.houses = 7; s.trees = 20; s.plazaR = 10; s.plazaShape = 1;
                s.houseHeight = 4;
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
            case 22 -> { // fix441 コラルの村 + SW log house
                s.surface = Blocks.GRASS_BLOCK; s.sub = Blocks.DIRT;
                s.accent = Blocks.MOSSY_COBBLESTONE;
                s.wall = Blocks.SPRUCE_LOG;
                s.roof = Blocks.SPRUCE_PLANKS; s.log = Blocks.SPRUCE_LOG;
                s.leaves = Blocks.SPRUCE_LEAVES; s.feature = F_POND;
                s.road = Blocks.DIRT_PATH; s.plaza = Blocks.OAK_PLANKS;
                s.trees = 64; s.houses = 0; s.plazaR = 9;
                s.plazaShape = 0; s.roadPattern = 0; s.houseHeight = 4;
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
            case 35 -> { // fix440 ミーシェ white walls, red roofs, pastoral
                s.surface = Blocks.GRASS_BLOCK; s.sub = Blocks.DIRT;
                s.accent = Blocks.COBBLESTONE;
                s.wall = Blocks.WHITE_CONCRETE;
                s.roof = Blocks.RED_TERRACOTTA;
                s.log = Blocks.SPRUCE_LOG; s.leaves = Blocks.SPRUCE_LEAVES;
                s.road = Blocks.DIRT_PATH; s.plaza = Blocks.COBBLESTONE;
                s.feature = F_PASTURE; s.houses = 0; s.trees = 0;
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
            case 74 -> { // rocky mountains (fix436 fixed field)
                s.surface = Blocks.STONE; s.sub = Blocks.COBBLESTONE;
                s.accent = Blocks.ANDESITE;
                s.wall = Blocks.STONE_BRICKS; s.roof = Blocks.DEEPSLATE_TILES;
                s.log = Blocks.SPRUCE_LOG; s.leaves = Blocks.SPRUCE_LEAVES;
                s.road = Blocks.COBBLESTONE; s.plaza = Blocks.STONE_BRICKS;
                s.feature = F_HILL; s.houses = 4; s.trees = 14;
            }
            case 75 -> { // Roman Corinea (fix436 fixed field)
                s.surface = Blocks.GRASS_BLOCK; s.sub = Blocks.DIRT;
                s.wall = Blocks.SANDSTONE; s.roof = Blocks.RED_TERRACOTTA;
                s.road = Blocks.SMOOTH_STONE; s.plaza = Blocks.SMOOTH_QUARTZ;
                s.accent = Blocks.QUARTZ_PILLAR;
                s.log = Blocks.DARK_OAK_LOG; s.leaves = Blocks.OAK_LEAVES;
                s.feature = F_MARKET; s.houses = 0; s.plazaR = 11;
                s.trees = 0; s.roadPattern = 0;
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
        // fix434: wide-field floors wear their biome palette
        // everywhere (island, settlements, arena), not the band.
        if (wideFieldFloor(floor)) {
            switch (wideFieldBiome(floor)) {
                case W_SNOW -> {
                    s.surface = Blocks.SNOW_BLOCK;
                    s.sub = Blocks.PACKED_ICE;
                    s.accent = Blocks.STONE;
                    s.log = Blocks.SPRUCE_LOG;
                    s.leaves = Blocks.SPRUCE_LEAVES;
                    s.wall = Blocks.COBBLESTONE;
                    s.roof = Blocks.SPRUCE_PLANKS;
                    s.road = Blocks.GRAVEL;
                    s.plaza = Blocks.STONE_BRICKS;
                    s.lamp = Blocks.LANTERN;
                    s.edgeWall = Blocks.COBBLESTONE_WALL;
                }
                case W_SAVANNA -> {
                    s.surface = Blocks.GRASS_BLOCK;
                    s.sub = Blocks.COARSE_DIRT;
                    s.accent = Blocks.ACACIA_LOG;
                    s.log = Blocks.ACACIA_LOG;
                    s.leaves = Blocks.ACACIA_LEAVES;
                    s.wall = Blocks.ACACIA_PLANKS;
                    s.roof = Blocks.HAY_BLOCK;
                    s.road = Blocks.DIRT_PATH;
                    s.plaza = Blocks.COBBLESTONE;
                }
                case W_DESERT -> {
                    s.surface = Blocks.SAND;
                    s.sub = Blocks.SANDSTONE;
                    s.accent = Blocks.SMOOTH_SANDSTONE;
                    s.log = Blocks.ACACIA_LOG;
                    s.leaves = Blocks.DEAD_BUSH;
                    s.wall = Blocks.SANDSTONE;
                    s.roof = Blocks.ORANGE_TERRACOTTA;
                    s.road = Blocks.SMOOTH_SANDSTONE;
                    s.plaza = Blocks.SMOOTH_SANDSTONE;
                }
                case W_VOLCANO -> {
                    s.surface = Blocks.BLACKSTONE;
                    s.sub = Blocks.BASALT;
                    s.accent = Blocks.MAGMA_BLOCK;
                    s.log = Blocks.CRIMSON_STEM;
                    s.leaves = Blocks.NETHER_WART_BLOCK;
                    s.wall = Blocks.POLISHED_BLACKSTONE_BRICKS;
                    s.roof = Blocks.RED_NETHER_BRICKS;
                    s.road = Blocks.POLISHED_BLACKSTONE;
                    s.plaza = Blocks.POLISHED_BLACKSTONE;
                    s.lamp = Blocks.SOUL_LANTERN;
                    s.edgeWall = Blocks.BLACKSTONE_WALL;
                }
                case W_WOLF -> { // fix439 bleak rock plain
                    s.surface = Blocks.STONE;
                    s.sub = Blocks.COBBLESTONE;
                    s.accent = Blocks.ANDESITE;
                    s.log = Blocks.COBBLESTONE;
                    s.leaves = Blocks.DEAD_BUSH;
                    s.wall = Blocks.COBBLESTONE;
                    s.roof = Blocks.STONE_BRICKS;
                    s.road = Blocks.GRAVEL;
                    s.plaza = Blocks.COBBLESTONE;
                    s.lamp = Blocks.LANTERN;
                    s.edgeWall = Blocks.COBBLESTONE_WALL;
                }
                default -> { // jungle
                    s.surface = Blocks.GRASS_BLOCK;
                    s.sub = Blocks.DIRT;
                    s.accent = Blocks.MOSSY_COBBLESTONE;
                    s.log = Blocks.JUNGLE_LOG;
                    s.leaves = Blocks.JUNGLE_LEAVES;
                    s.wall = Blocks.JUNGLE_PLANKS;
                    s.roof = Blocks.DARK_OAK_PLANKS;
                    s.road = Blocks.DIRT_PATH;
                    s.plaza = Blocks.MOSSY_STONE_BRICKS;
                }
            }
            s.feature = F_HILL;
            s.trees = 0; // wide-field builder plants its own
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
        if(floor>=1 && floor<=100){
            // R6 is generated by the surface pass only. Never run the old island builder here.
            BlockPos gate=arrivalGatePos(floor);
            level.getChunkAt(gate);
            level.getChunkAt(R6Map.pos(floor,R6Grid.floor(floor).entry));
            return;
        }
        throw new IllegalArgumentException("floor "+floor);
    }
    @Deprecated
    private static void legacyIslandBuilder(ServerLevel level,int floor){
        BlockPos c = center(floor);
        int cx = c.getX();
        int cz = c.getZ();
        // fix223: first teleport generates the map; after that a
        // floor is never rebuilt/reloaded again. The record is
        // checked before touching any block, so a return trip
        // does not even load the centre chunk for a marker test.
        // fix495: that rule is now absolute (fresh-world policy,
        // user 2026-12-16: after first generation, never
        // overwrite player builds). The old one-time
        // regeneration for layout changes (fix427/432/434/436/
        // 438/439/440/441) and every retrofit pass onto an
        // already-generated floor (peripheral gate, nest,
        // Lindarth, canonical overlay, decor, valley scenery,
        // small props) are gone: a generated floor is frozen
        // exactly as it stands, whatever a newer MOD version
        // would build. New generation content only ever lands
        // on floors that have not been generated yet.
        AincradFloorData data = AincradFloorData.get(level);
        if (data.isGenerated(floor)) {
            // fix510: retry structure sites whose templates
            // were missing at generation; recorded sites and
            // built-on plots are never touched (fix495).
            AincradStructures.placeFloorStructures(level, floor, cx, cz);
            keepGateChunksLoaded(level, data, floor);
            return;
        }
        // Floors generated before the record existed have no
        // record yet, but they do have a generation marker
        // under the centre. Adopt them as "already generated"
        // (and seal every one-time pass) instead of rebuilding
        // or retrofitting over whatever stands there.
        if (hasGenerationMarker(level, cx, cz)) {
            data.sealGenerated(floor);
            keepGateChunksLoaded(level, data, floor);
            SaoMod.LOGGER.info(
                    "Aincrad floor {} already generated; "
                            + "frozen as-is (fix495)", floor);
            return;
        }
        // fix495: an ungenerated floor in a fresh world is
        // void. Blocks without a marker mean either a build
        // that was interrupted mid-generation (island surface
        // across the disc: finish it, nobody has entered yet)
        // or something a player placed there first (freeze it
        // as-is rather than generate over it).
        if (floorOccupied(level, floor, cx, cz)
                && !looksLikePartialIsland(level, floor, cx, cz)) {
            data.sealGenerated(floor);
            keepGateChunksLoaded(level, data, floor);
            SaoMod.LOGGER.warn(
                    "Aincrad floor {} has blocks but no generation "
                            + "marker; leaving it untouched and "
                            + "marking it generated (fix495)", floor);
            return;
        }
        Style s = styleFor(floor);
        Random random = new Random(0xA11C4ADL + floor * 7919L);

        // fix495: only an interrupted first build is cleared
        // and finished; a fresh void floor needs no clearing,
        // and player-placed blocks were frozen above.
        if (looksLikePartialIsland(level, floor, cx, cz)) {
            clearOldFloor(level, floor, cx, cz);
        }
        // fix432: whole-dungeon floors are maze rim to rim --
        // no roads, field, landmark, settlements or districts.
        boolean whole = wholeDungeonFloor(floor);
        // fix434: wide-field floors are open terrain rim to
        // rim -- no roads, districts, landmarks or maze.
        boolean wide = wideFieldFloor(floor);
        // fix436: 100 is one boss room; 75's Roman builder
        // lays its own streets. Neither gets generic dressing.
        // fix510: floor 70 with its template present also
        // skips generic dressing (the template is the floor).
        boolean ruby = floor == 100
                || (floor == 70 && AincradStructures
                        .hasSpecialTemplate(level, 70));
        boolean roman = floor == 75;
        // fix440: 35 ミーシェ + 迷いの森 are dedicated builders
        // (buildMisheFloor35 last); no generic dressing.
        boolean mishe = floor == 35;
        buildIsland(level, floor, cx, cz, s, random);
        if (!whole && !wide && !ruby && !roman && !mishe) {
            buildRoadsAndPlaza(level, floor, cx, cz, s);
            buildQuadrantRoads(level, floor, cx, cz, s);
        }
        if (wide) {
            buildWideField(level, floor, cx, cz, s, random);
        }
        // fix307: the centre transfer-gate plaza / main town is
        // floor 1 only. Floors 2-100 keep their roads, landmarks,
        // settlements and outer districts, but no centre plaza,
        // monument, clock tower, colonnade or centre town houses.
        if (mainTownFloor(floor)) {
            buildTransferGatePlaza(level, cx, cz, s);
        }
        int outer = 0;
        if (!whole && !wide && !ruby && !mishe) {
            if (!roman) {
                scatter(level, floor, cx, cz, s, random);
                // fix436: 55's landmark is the west mountain
                // (built last); no generic spires in the west.
                if (floor != 55) {
                    buildFeature(level, floor, cx, cz, s, random);
                }
            }
            buildLandmark(level, floor, cx, cz, s, random);
        }
        if (floor != 22 && !whole && floor >= 2 && !ruby && !roman && !mishe) {
            // fix434: settlements sit in the flat clearings the
            // wide-field builder left for them.
            buildFloorSettlements(level, floor, cx, cz, s);
        }
        if (floor != 22 && !whole && !wide && !ruby && !roman && !mishe) {
            // fix195: fill the widened island with outer
            // districts, then field terrain (which only touches
            // open ground) and the boss arena / dungeon last.
            outer = buildOuterDistricts(level, floor, cx, cz, s, random);
            buildFieldTerrain(level, floor, cx, cz, s, random);
        }
        // fix251: two themed landmarks in the field quadrants
        // (floors 11+; 1-10 keep their dedicated builds; fix287
        // makes 11-20 follow each quadrant's theme). Runs
        // before the dungeon-field ruins, whose plotClear check
        // then keeps ruins off these structures, and before the
        // quadrant walls / boss arena, which stay untouched.
        if (floor != 22 && !whole && !wide && !ruby && !roman && !mishe) {
            buildBandThemeLandmarks(level, floor, cx, cz, s);
            // fix220: dungeon ruins outside towns/villages.
            buildDungeonFieldRuins(level, floor, cx, cz, s);
        }
        // fix432: no cross walls dividing the quadrants.
        buildBossArena(level, floor, cx, cz, s);
        // fix307: floor 1 keeps its quadrant gates; floors 2-100
        // get exactly one peripheral gate. Built last among the
        // quadrant structures so its plaza clears scatter /
        // ruins inside the safe circle.
        buildQuadrantGates(level, floor, cx, cz, s);
        // fix332: floor 55's ice dragon nest in the west field
        // (built last so field terrain / ruins never overwrite
        // it; the wyrm itself spawns once a player is near).
        ensureWhiteWyrmNest(level, floor, data);
        // fix334: small field buildings + labyrinth dressing.
        // Last, so plotClear sees every earlier structure and
        // only open ground is used.
        if (floor != 22 && !wide && !ruby && !roman && !mishe) {
            buildFloorDecor(level, floor, cx, cz, s);
            // fix335: small item props (planters / lanterns /
            // hanging decor), after the small buildings.
            buildSmallProps(level, floor, cx, cz, s);
        }
        // fix427: grand quadrant architecture (arches /
        // pavilions / fountains / lamp avenues), last so its
        // plot checks see every earlier structure.
        int grand = (ruby || roman || floor == 22 || mishe) ? 0
                : buildGrandQuadrants(level, floor, cx, cz, s);
        // fix436: named fixed fields last, so generic dressing
        // never overwrites them (55 mountain keeps the nest
        // bowl and gate plaza; 75 Roman town; 100 palace hall
        // was built as the boss arena above).
        if (floor == 55) {
            buildWestSnowMountain(level, cx, cz, s);
        } else if (roman) {
            buildRomanCorinea(level, cx, cz, s);
            // Gate plaza again on top of the town paving.
            buildQuadrantGates(level, floor, cx, cz, s);
        }
        // fix441: コラルの村 + SW log house last, so generic
        // dressing never overwrites them; gate again on top.
        if (floor == 22) {
            buildCoralVillage(level, cx, cz, s);
            buildQuadrantGates(level, floor, cx, cz, s);
        }
        if (mishe) {
            buildMisheFloor35(level, cx, cz, s);
            // Gate plaza again on top of the town paving.
            buildQuadrantGates(level, floor, cx, cz, s);
        }
        // fix438: アルゲード town last, so generic dressing
        // never overwrites it; gate plaza again on top.
        if (floor == 50) {
            buildAlgade(level, cx, cz);
            buildQuadrantGates(level, floor, cx, cz, s);
        }
        // fix435: 思い出の丘 last, so nothing overwrites it.
        ensureMemoryHill(level, floor, data);
        // fix437/fix442: リンダース + canonical overlay last.
        ensureLindarth(level, floor, data);
        ensureCanonical442(level, floor, data);

        if (mainTownFloor(floor)) {
            // Transfer gate last so landmarks never overwrite it.
            // Rebuild the monument wall here too, so the gate
            // always ends up embedded flush in it (fix200).
            buildGateMonument(level, cx, cz);
            set(level, cx, SURFACE_Y, cz, Blocks.QUARTZ_PILLAR);
            set(level, cx, SURFACE_Y + 1, cz,
                    ModBlocks.AINCRAD_GATE.get());
            placeGateCrystal(level, floor, cx, cz);
        }
        // Generation marker stays underground at the island
        // centre on every floor (invisible; no centre gate).
        set(level, cx, SURFACE_Y - 3, cz, ModBlocks.DUNGEON_WALL_TERRACOTTA.get());
        // fix427: amethyst (not lodestone) marks the doubled
        // layout, so an old island under a new centre is never
        // mistaken for this floor already being generated.
        set(level, cx, SURFACE_Y - 2, cz, Blocks.AMETHYST_BLOCK);
        // fix432: chiseled deepslate marks the unified layout.
        set(level, cx, SURFACE_Y - 1, cz, Blocks.CHISELED_DEEPSLATE);
        // fix434: obsidian under the combo marks wide-field.
        set(level, cx, SURFACE_Y - 4, cz, Blocks.OBSIDIAN);
        if (!whole && !ruby) {
            spawnAmbient(level, floor, cx, cz, s);
        }
        // fix444: valley scenery last, on clear plots only.
        ensureValley444(level, floor, data);
        // fix510: building-team structures on the fresh floor.
        AincradStructures.placeFloorStructures(level, floor, cx, cz);
        // fix223: record it so no later teleport rebuilds it.
        // fix495: also stamp the generation version; from here
        // the floor is frozen (see ensureFloor head).
        data.markGenerated(floor);
        data.markGenerationVersion(floor,
                AincradFloorData.GENERATION_VERSION);
        data.markLayout427(floor);
        data.markLayout432(floor);
        data.markLayout434(floor);
        data.markLayout436(floor);
        data.markLayout439(floor);
        data.markLayout440(floor);
        data.markLayout438(floor);
        data.markPeripheralLayout(floor);
        data.markDecor334(floor);
        data.markDecor335(floor);
        keepGateChunksLoaded(level, data, floor);
        SaoMod.LOGGER.info(
                "Aincrad floor {} generated (fix432 unified{}, {} outer buildings, {} grand quadrant builds) at {},{}",
                floor, whole ? " whole-dungeon"
                        : wide ? " wide-field" : "",
                outer, grand, cx, cz);
    }

    /** Discard floating gate crystals near (x, z). */
    private static void discardGateCrystals(ServerLevel level,
                                            int x, int z, int radius) {
        for (ItemEntity old : level.getEntitiesOfClass(ItemEntity.class,
                new AABB(x - radius, SURFACE_Y - 2, z - radius,
                        x + radius, SURFACE_Y + 10, z + radius),
                e -> e.getPersistentData()
                        .getBoolean("saomod_gate_crystal"))) {
            old.discard();
        }
    }

    /** Ground block to restore when clearing a plaza (fix307). */
    private static Block restoredSurface(int floor, Style s,
                                         int dx, int dz) {
        int quadrant = quadrantOf(dx, dz);
        if (quadrantGateFloor(floor) && quadrant >= 0) {
            return THEMES[themeForQuadrant(floor, quadrant)][0];
        }
        return s.surface;
    }

    /** Any historical generation marker under the transfer gate. */
    private static boolean hasGenerationMarker(ServerLevel level,
                                               int cx, int cz) {
        // fix432: only the unified-layout marker combo counts;
        // older combos regenerate once (see ensureFloor).
        return level.getBlockState(new BlockPos(cx, SURFACE_Y - 3, cz))
                        .is(ModBlocks.DUNGEON_WALL_TERRACOTTA.get())
                && level.getBlockState(new BlockPos(cx, SURFACE_Y - 2, cz))
                        .is(Blocks.AMETHYST_BLOCK)
                && level.getBlockState(new BlockPos(cx, SURFACE_Y - 1, cz))
                        .is(Blocks.CHISELED_DEEPSLATE);
    }

    /**
     * fix495: any block on an ungenerated floor? Scans the
     * whole disc by heightmap; a fresh floor is void, so
     * anything here is a partial build or a player placement.
     */
    private static boolean floorOccupied(ServerLevel level,
                                         int floor, int cx, int cz) {
        int radius = radiusFor(floor);
        int step = radius > 200 ? 2 : 1;
        for (int dx = -radius; dx <= radius; dx += step) {
            for (int dz = -radius; dz <= radius; dz += step) {
                if (dx * dx + dz * dz > radius * radius) {
                    continue;
                }
                // Anything at/above the island surface level
                // (heightmap top is one above the highest
                // motion-blocking block).
                if (level.getHeight(
                        net.minecraft.world.level.levelgen.Heightmap
                                .Types.MOTION_BLOCKING,
                        cx + dx, cz + dz) > SURFACE_Y - 3) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * fix495: island surface across the disc means a first
     * build was interrupted before the marker/record landed;
     * finishing it overwrites only our own partial work.
     */
    private static boolean looksLikePartialIsland(ServerLevel level,
                                                  int floor,
                                                  int cx, int cz) {
        int radius = radiusFor(floor);
        int sampled = 0;
        int surface = 0;
        for (int dx = -radius + 8; dx <= radius - 8; dx += 16) {
            for (int dz = -radius + 8; dz <= radius - 8; dz += 16) {
                if (dx * dx + dz * dz
                        > (radius - 8) * (radius - 8)) {
                    continue;
                }
                sampled++;
                if (!level.getBlockState(new BlockPos(
                        cx + dx, SURFACE_Y, cz + dz)).isAir()) {
                    surface++;
                }
            }
        }
        // Our interrupted build lays the island surface over
        // the whole disc first; a player build does not.
        return sampled > 0 && surface >= sampled * 9 / 10;
    }

    /**
     * fix223: keep the transfer-gate chunks (5x5 around the
     * island centre) of the most recently visited floors
     * force-loaded, so teleporting back does not reload the map
     * from disk. Older floors beyond the kept set are released
     * again, so at most a few floors tick while nobody is there.
     */
    private static void keepGateChunksLoaded(ServerLevel level,
                                             AincradFloorData data,
                                             int floor) {
        for (int evicted : data.touchRecent(floor)) {
            setGateChunksForced(level, evicted, false);
        }
        setGateChunksForced(level, floor, true);
    }

    private static void setGateChunksForced(ServerLevel level, int floor,
                                            boolean forced) {
        // fix307: force-load around the arrival gate (centre on
        // floor 1, the peripheral gate on floors 2-100).
        BlockPos c = arrivalGatePos(floor);
        int chunkX = c.getX() >> 4;
        int chunkZ = c.getZ() >> 4;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setChunkForced(chunkX + dx, chunkZ + dz, forced);
            }
        }
    }

    /**
     * fix194: a floating transfer crystal item placed inside the
     * transfer gate. Right-clicking the gate (the crystal sits in it)
     * opens the SAO-style floor-select screen.
     */
    static void placeGateCrystal(ServerLevel level, int floor,
                                 int cx, int cz) {
        for (ItemEntity old : level.getEntitiesOfClass(ItemEntity.class,
                new AABB(cx - 4, SURFACE_Y - 2, cz - 4,
                        cx + 4, SURFACE_Y + 8, cz + 4),
                e -> e.getPersistentData().getBoolean("saomod_gate_crystal"))) {
            old.discard();
        }
        // Floating just in front of / above the gate block that is
        // embedded in the monument wall (fix200), inside the arch.
        ItemEntity crystal = new ItemEntity(level, cx + 0.5,
                SURFACE_Y + 2.6, cz + 1.2, new ItemStack(Items.END_CRYSTAL));
        crystal.setCustomName(Component.literal("§b転移結晶 §7（転移門を右クリック）"));
        crystal.setCustomNameVisible(true);
        crystal.setNoGravity(true);
        crystal.setInvulnerable(true);
        crystal.setNeverPickUp();
        crystal.setUnlimitedLifetime();
        crystal.setGlowingTag(true);
        crystal.getPersistentData().putBoolean("saomod_gate_crystal", true);
        crystal.getPersistentData().putInt(TAG_FLOOR, floor);
        level.addFreshEntity(crystal);
    }

    /** One-time rebuild of a pre-fix180 floor: clear above-surface. */
    private static void clearOldFloor(ServerLevel level, int floor, int cx, int cz) {
        for (ItemEntity crystal : level.getEntitiesOfClass(ItemEntity.class,
                new AABB(cx - 4, SURFACE_Y - 2, cz - 4,
                        cx + 4, SURFACE_Y + 8, cz + 4),
                e -> e.getPersistentData().getBoolean("saomod_gate_crystal"))) {
            crystal.discard();
        }
        for (Mob mob : level.getEntitiesOfClass(Mob.class,
                new AABB(cx - radiusFor(floor), SURFACE_Y - 4, cz - radiusFor(floor),
                        cx + radiusFor(floor), SURFACE_Y + 48, cz + radiusFor(floor)),
                e -> e.getPersistentData().getInt(TAG_FLOOR) == floor
                        && !(e instanceof BossEntity))) {
            mob.discard();
        }
        for (int dx = -radiusFor(floor); dx <= radiusFor(floor); dx++) {
            for (int dz = -radiusFor(floor); dz <= radiusFor(floor); dz++) {
                if (dx * dx + dz * dz > radiusFor(floor) * radiusFor(floor)) {
                    continue;
                }
                int yFrom = (floor == 1 || floor == 5)
                        ? SURFACE_Y - 14 : SURFACE_Y + 1;
                for (int y = yFrom; y <= SURFACE_Y + 42; y++) {
                    if (y == SURFACE_Y) {
                        continue; // island surface is rebuilt anyway
                    }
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
        for (int dx = -radiusFor(floor); dx <= radiusFor(floor); dx++) {
            for (int dz = -radiusFor(floor); dz <= radiusFor(floor); dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r > radiusFor(floor)) {
                    continue;
                }
                int x = cx + dx;
                int z = cz + dz;
                // Deterministic surface mottling so floors are not flat colour.
                int hash = (dx * 7349 + dz * 911 + floor * 131) & 0xFF;
                Block surface = hash < 14 ? s.sub
                        : hash < 22 ? s.accent : s.surface;
                Block sub = s.sub;
                // fix257: outside the centre town each quadrant
                // wears its own terrain theme palette.
                int quadrant = quadrantOf(dx, dz);
                // fix307: no centre town to keep unthemed on
                // floors 2+, so quadrant themes reach the centre.
                if (quadrantGateFloor(floor)
                        && r > (mainTownFloor(floor) ? 28 : 0)
                        && quadrant >= 0) {
                    // fix434: wide-field palette, not the band.
                    Block[] theme = wideFieldFloor(floor)
                            ? new Block[]{s.surface, s.sub,
                                    s.accent, s.log, s.leaves}
                            : THEMES[themeForQuadrant(floor, quadrant)];
                    surface = hash < 14 ? theme[1]
                            : hash < 22 ? theme[2] : theme[0];
                    sub = theme[1];
                    if (r > radiusFor(floor) - 2.5) {
                        surface = theme[2];
                    }
                } else if (r > radiusFor(floor) - 2.5) {
                    surface = s.accent;
                }
                set(level, x, SURFACE_Y, z, surface);
                set(level, x, SURFACE_Y - 1, z, sub);
                int depth = 2 + (int) ((radiusFor(floor) - r) / 3.0);
                set(level, x, SURFACE_Y - depth, z, Blocks.STONE);
                set(level, x, SURFACE_Y - depth + 1, z, Blocks.STONE);
                if (r > radiusFor(floor) - 1.5) {
                    set(level, x, SURFACE_Y + 1, z, s.edgeWall);
                }
            }
        }
    }

    private static void buildRoadsAndPlaza(ServerLevel level, int floor,
                                           int cx, int cz, Style s) {
        int layout = configFor(floor).layout();
        if (layout == L_CRATER) {
            // Ring street inside the table-mountain wall + diagonal spokes.
            for (int dx = -22; dx <= 22; dx++) {
                for (int dz = -22; dz <= 22; dz++) {
                    double r = Math.hypot(dx, dz);
                    if (r >= 13 && r <= 15) {
                        set(level, cx + dx, SURFACE_Y, cz + dz, s.road);
                    }
                }
            }
            for (int d = 4; d <= 20; d++) {
                for (int[] dir : new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
                    set(level, cx + dir[0] * d, SURFACE_Y, cz + dir[1] * d, s.road);
                }
            }
            // North approach to the labyrinth.
            for (int d = 8; d <= radiusFor(floor) - 4; d++) {
                set(level, cx, SURFACE_Y, cz - d, s.road);
                set(level, cx + 1, SURFACE_Y, cz - d, s.road);
            }
        } else if (layout == L_TREE) {
            // Winding dirt paths through the forest, no straight avenues.
            for (int d = -radiusFor(floor) + 4; d <= radiusFor(floor) - 4; d++) {
                int bend = (int) Math.round(Math.sin(d / 7.0) * 4);
                set(level, cx + bend, SURFACE_Y, cz + d, Blocks.DIRT_PATH);
                set(level, cx + d, SURFACE_Y, cz + bend + 10, Blocks.DIRT_PATH);
            }
        } else if (layout == L_CANAL) {
            // Canal grid: water streets, stone quays, bridges.
            for (int line : new int[]{-20, 20}) {
                for (int d = -radiusFor(floor) + 4; d <= radiusFor(floor) - 4; d++) {
                    for (int w = 0; w <= 1; w++) {
                        set(level, cx + line + w, SURFACE_Y, cz + d, Blocks.WATER);
                        set(level, cx + line + w, SURFACE_Y - 1, cz + d, Blocks.SAND);
                        set(level, cx + d, SURFACE_Y, cz + line + w, Blocks.WATER);
                        set(level, cx + d, SURFACE_Y - 1, cz + line + w, Blocks.SAND);
                    }
                    set(level, cx + line - 1, SURFACE_Y, cz + d, Blocks.SMOOTH_STONE);
                    set(level, cx + line + 2, SURFACE_Y, cz + d, Blocks.SMOOTH_STONE);
                }
            }
            for (int line : new int[]{-20, 20}) {
                for (int w = -1; w <= 2; w++) {
                    set(level, cx + line + w, SURFACE_Y + 1, cz, Blocks.OAK_PLANKS);
                    set(level, cx, SURFACE_Y + 1, cz + line + w, Blocks.OAK_PLANKS);
                    set(level, cx + line + w, SURFACE_Y + 1, cz - 30, Blocks.OAK_PLANKS);
                }
            }
            for (int d = -radiusFor(floor) + 4; d <= radiusFor(floor) - 4; d++) {
                set(level, cx, SURFACE_Y, cz + d, s.road);
                set(level, cx + d, SURFACE_Y, cz, s.road);
            }
        } else if (layout == L_RUINS) {
            // Broken ancient avenues: gaps where the ruins swallowed them.
            for (int d = -radiusFor(floor) + 3; d <= radiusFor(floor) - 3; d++) {
                if (((d * 37 + floor) & 7) == 0) {
                    continue;
                }
                for (int w = -1; w <= 1; w++) {
                    set(level, cx + w, SURFACE_Y, cz + d, s.road);
                    set(level, cx + d, SURFACE_Y, cz + w, s.road);
                }
            }
        } else if (layout == L_PUZZLE) {
            // Cube-city street grid every 12 blocks.
            for (int line = -radiusFor(floor) + 8; line <= radiusFor(floor) - 8; line += 12) {
                for (int d = -radiusFor(floor) + 4; d <= radiusFor(floor) - 4; d++) {
                    if (Math.hypot(line, d) > radiusFor(floor) - 3
                            || Math.hypot(d, line) > radiusFor(floor) - 3) {
                        continue;
                    }
                    set(level, cx + line, SURFACE_Y, cz + d, s.road);
                    set(level, cx + d, SURFACE_Y, cz + line, s.road);
                }
            }
        } else if (s.roadPattern == 2) {
            // Diagonal avenues to the four quadrants.
            for (int d = 4; d <= radiusFor(floor) - 4; d++) {
                for (int[] dir : new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
                    set(level, cx + dir[0] * d, SURFACE_Y, cz + dir[1] * d, s.road);
                    set(level, cx + dir[0] * d, SURFACE_Y, cz + dir[1] * (d - 1), s.road);
                }
            }
        } else {
            for (int d = -radiusFor(floor) + 2; d <= radiusFor(floor) - 2; d++) {
                for (int w = -1; w <= 1; w++) {
                    set(level, cx + w, SURFACE_Y, cz + d, s.road);
                    set(level, cx + d, SURFACE_Y, cz + w, s.road);
                }
            }
        }
        // fix307: plaza ring + paving are main-town (floor 1)
        // only; floors 2+ keep their roads / canals / grids as
        // routes, with no centre plaza.
        if (!mainTownFloor(floor)) {
            return;
        }
        if (layout == L_GENERIC || layout == L_CAPITAL) {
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
        // Plaza lamps are part of the transfer-gate plaza now
        // (obelisks + colonnade, fix195), on every floor.
    }

    /** Centre town houses (pre-fix307). No longer built: only
     *  floor 1 is the main town, and it has buildFloor1 houses. */
    @SuppressWarnings("unused")
    private static void buildTownHouses(ServerLevel level, int floor,
                                        int cx, int cz, Style s, Random random) {
        int layout = configFor(floor).layout();
        if (layout == L_CRATER) {
            // Houses inside the crater ring, villages outside it.
            for (int i = 0; i < 5; i++) {
                double angle = Math.PI / 5 + i * Math.PI * 2 / 5;
                if (Math.sin(angle) < -0.6) {
                    continue; // keep labyrinth approach clear
                }
                buildHouse(level, cx + (int) Math.round(Math.cos(angle) * 16),
                        cz + (int) Math.round(Math.sin(angle) * 16),
                        s, i % 2, 3, 3, 3);
            }
            buildVillageCluster(level, cx + 28, cz + 24, s, floor); // マロメ
            buildVillageCluster(level, cx - 28, cz + 22, s, floor + 3); // タラン
            return;
        }
        if (layout == L_TREE) {
            // Hollow-tree dwellings instead of houses.
            for (int[] spot : new int[][]{{-14, 14}, {14, 12}, {-16, -8},
                    {16, -6}, {0, 24}, {-8, 32}}) {
                buildHollowTree(level, cx + spot[0], cz + spot[1], s);
            }
            return;
        }
        if (layout == L_CANAL) {
            // Tall narrow houses lining the canals.
            for (int[] spot : new int[][]{{-15, -12}, {-15, 8}, {15, -14},
                    {15, 10}, {-12, -26}, {12, 26}, {-26, 14}, {26, -12}}) {
                buildHouse(level, cx + spot[0], cz + spot[1], s, 1, 2, 3, 5);
            }
            return;
        }
        if (layout == L_RUINS) {
            // Spiral village (マナナレナ) + tent quarter among ruins.
            for (int i = 0; i < 6; i++) {
                double angle = i * Math.PI / 3;
                int dist = 13 + i * 2;
                buildHouse(level, cx + (int) Math.round(Math.cos(angle) * dist),
                        cz + 12 + (int) Math.round(Math.sin(angle) * dist * 0.6),
                        s, 1, 3, 2, 4);
            }
            buildStall(level, cx + 26, cz + 24, floor);
            buildStall(level, cx + 26, cz + 32, floor + 2);
            return;
        }
        if (layout == L_PUZZLE) {
            // Hollow cube houses on the street grid.
            int[][] spots = {{-18, -18}, {-6, -18}, {18, -18}, {-18, 6},
                    {18, 6}, {-18, 30}, {6, 30}, {30, 18}};
            for (int i = 0; i < spots.length; i++) {
                buildCubeHouse(level, cx + spots[i][0], cz + spots[i][1], i);
            }
            return;
        }
        List<int[]> spots = new ArrayList<>();
        double offset = (floor % 8) * Math.PI / 8.0;
        for (int i = 0; i < 8; i++) {
            double angle = offset + i * Math.PI / 4.0;
            int dist = 24 + ((floor + i * 3) % 9);
            int x = cx + (int) Math.round(Math.cos(angle) * dist);
            int z = cz + (int) Math.round(Math.sin(angle) * dist);
            if (floor == 35) { // fix440: along ミーシェ main street
                x = cx - 10 + i * 4;
                z = cz + 88 + (i % 2) * 16;
            }
            // Keep the boss arena (dungeon quadrant) clear.
            int[] arena = arenaCenter(floor, cx, cz);
            if (Math.hypot(x - arena[0], z - arena[1]) < 19) {
                continue;
            }
            spots.add(new int[]{x, z});
        }
        int count = Math.min(s.houses, spots.size());
        for (int i = 0; i < count; i++) {
            int[] spot = spots.get((i * 3 + floor) % spots.size());
            buildHouse(level, spot[0], spot[1], s, (s.roofStyle + i) % 4,
                    3 + ((floor + i) % 2), 2 + ((floor + i * 2) % 2),
                    s.houseHeight);
        }
    }

    private static void buildHouse(ServerLevel level, int hx, int hz, Style s,
                                   int roofStyle, int halfW, int halfD) {
        buildHouse(level, hx, hz, s, roofStyle, halfW, halfD, 3);
    }

    private static void buildHouse(ServerLevel level, int hx, int hz, Style s,
                                   int roofStyle, int halfW, int halfD,
                                   int height) {
        for (int dx = -halfW; dx <= halfW; dx++) {
            for (int dz = -halfD; dz <= halfD; dz++) {
                set(level, hx + dx, SURFACE_Y, hz + dz, Blocks.OAK_PLANKS);
                boolean wall = Math.abs(dx) == halfW || Math.abs(dz) == halfD;
                if (wall) {
                    for (int y = 1; y <= height; y++) {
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
                box(level, hx - halfW, SURFACE_Y + height + 1, hz - halfD,
                        hx + halfW, SURFACE_Y + height + 1, hz + halfD, s.roof);
                for (int dx = -halfW; dx <= halfW; dx++) {
                    set(level, hx + dx, SURFACE_Y + height + 2, hz - halfD, s.accent);
                    set(level, hx + dx, SURFACE_Y + height + 2, hz + halfD, s.accent);
                }
            }
            case 2 -> { // pyramid
                for (int layer = 0; layer <= halfD + 1; layer++) {
                    int w = halfW + 1 - layer;
                    int d = halfD + 1 - layer;
                    if (w < 0 || d < 0) {
                        break;
                    }
                    box(level, hx - w, SURFACE_Y + height + 1 + layer, hz - d,
                            hx + w, SURFACE_Y + height + 1 + layer, hz + d, s.roof);
                }
            }
            case 3 -> { // tower house
                box(level, hx - halfW, SURFACE_Y + height + 1, hz - halfD,
                        hx + halfW, SURFACE_Y + height + 1, hz + halfD, s.roof);
                box(level, hx - 1, SURFACE_Y + height + 2, hz - 1,
                        hx + 1, SURFACE_Y + height + 4, hz + 1, s.wall);
                box(level, hx - 2, SURFACE_Y + height + 5, hz - 2,
                        hx + 2, SURFACE_Y + height + 5, hz + 2, s.roof);
                set(level, hx, SURFACE_Y + height + 6, hz, s.roof);
                set(level, hx, SURFACE_Y + height + 7, hz, Blocks.END_ROD);
            }
            default -> { // gable
                for (int layer = 0; layer <= halfD + 1; layer++) {
                    int d = halfD + 1 - layer;
                    if (d < 0) {
                        break;
                    }
                    box(level, hx - halfW - 1, SURFACE_Y + height + 1 + layer, hz - d,
                            hx + halfW + 1, SURFACE_Y + height + 1 + layer, hz + d, s.roof);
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
        set(level, hx, SURFACE_Y + height, hz, s.lamp);
    }

    private static void buildVillageCluster(ServerLevel level, int vx, int vz,
                                            Style s, int seed) {
        buildHouse(level, vx, vz, s, seed % 2, 3, 2, 3);
        buildHouse(level, vx + 7, vz + 3, s, (seed + 1) % 2, 2, 2, 3);
        buildHouse(level, vx - 6, vz + 5, s, seed % 4, 2, 3, 3);
        buildStall(level, vx + 1, vz + 9, seed);
    }

    private static void buildHollowTree(ServerLevel level, int tx, int tz, Style s) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                    continue;
                }
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                    for (int y = 1; y <= 7; y++) {
                        set(level, tx + dx, SURFACE_Y + y, tz + dz, s.log);
                    }
                }
            }
        }
        set(level, tx, SURFACE_Y + 1, tz + 2, Blocks.AIR);
        set(level, tx, SURFACE_Y + 2, tz + 2, Blocks.AIR);
        set(level, tx, SURFACE_Y + 4, tz + 2, Blocks.GLASS_PANE);
        set(level, tx - 1, SURFACE_Y + 1, tz - 1, Blocks.RED_BED);
        set(level, tx, SURFACE_Y + 5, tz, s.lamp);
        for (int layer = 0; layer < 3; layer++) {
            int r = 5 - layer;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.hypot(dx, dz) <= r) {
                        set(level, tx + dx, SURFACE_Y + 8 + layer, tz + dz, s.leaves);
                    }
                }
            }
        }
    }

    private static final Block[] CUBE_COLORS = {
        Blocks.WHITE_CONCRETE, Blocks.CYAN_CONCRETE, Blocks.YELLOW_CONCRETE,
        Blocks.PINK_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.LIME_CONCRETE,
    };

    private static void buildCubeHouse(ServerLevel level, int hx, int hz, int seed) {
        Block color = CUBE_COLORS[Math.floorMod(seed, CUBE_COLORS.length)];
        int half = 3;
        int h = 5 + (seed % 3);
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                set(level, hx + dx, SURFACE_Y, hz + dz, Blocks.SMOOTH_QUARTZ);
                if (Math.abs(dx) == half || Math.abs(dz) == half) {
                    for (int y = 1; y <= h; y++) {
                        set(level, hx + dx, SURFACE_Y + y, hz + dz, color);
                    }
                }
            }
        }
        box(level, hx - half, SURFACE_Y + h + 1, hz - half,
                hx + half, SURFACE_Y + h + 1, hz + half, color);
        set(level, hx, SURFACE_Y + 1, hz + half, Blocks.AIR);
        set(level, hx, SURFACE_Y + 2, hz + half, Blocks.AIR);
        set(level, hx - half, SURFACE_Y + 3, hz, Blocks.GLASS_PANE);
        set(level, hx + half, SURFACE_Y + 3, hz, Blocks.GLASS_PANE);
        set(level, hx, SURFACE_Y + h, hz, Blocks.SEA_LANTERN);
    }

    /**
     * Field terrain outside the town: floors 1-10 keep their
     * per-floor relief; fix251 extends it to floors 11+ with
     * per-band terrain (bandFieldCell) so every 10-floor theme
     * reads on the ground, not just in the palette. Only open
     * ground outside the safe zones and the labyrinth quadrant
     * is touched, and roads (axes + diagonal avenues) are
     * skipped on floors 11+, so towns, buildings and routes
     * are never reworked.
     */
    private static void buildFieldTerrain(ServerLevel level, int floor,
                                          int cx, int cz, Style s, Random random) {
        // fix307: no centre town to keep clear on floors 2+.
        int inner = !mainTownFloor(floor) ? 0
                : floor <= 20 ? 36 : gateSafeRadius(floor) + 4;
        for (int dx = -radiusFor(floor) + 2; dx <= radiusFor(floor) - 2; dx++) {
            for (int dz = -radiusFor(floor) + 2; dz <= radiusFor(floor) - 2; dz++) {
                double r = Math.hypot(dx, dz);
                if (r < inner || r > radiusFor(floor) - 2) {
                    continue;
                }
                if (floor > 20 && (Math.abs(dx) <= 2 || Math.abs(dz) <= 2
                        || Math.abs(Math.abs(dx) - Math.abs(dz)) <= 2)) {
                    continue; // keep avenues walkable
                }
                if (quadrantOf(dx, dz) == dungeonQuadrant(floor)
                        || isSafeZone(floor, cx, cz, cx + dx, cz + dz)) {
                    // fix220: dungeon-field terrain everywhere
                    // outside towns/villages (maze quadrant and
                    // safe zones excluded).
                    continue;
                }
                int hash = (dx * 31 + dz * 17 + floor * 101) & 0xFF;
                int x = cx + dx;
                int z = cz + dz;
                if (!level.getBlockState(new BlockPos(x, SURFACE_Y + 1, z)).isAir()) {
                    continue;
                }
                // Only open ground: never rework building floors,
                // roads or plaza paving (fix195 outer districts).
                var ground = level.getBlockState(new BlockPos(x, SURFACE_Y, z));
                // fix257: quadrant-theme ground counts as open too.
                Block[] qTheme = quadrantGateFloor(floor)
                        && quadrantOf(dx, dz) >= 0
                        ? THEMES[themeForQuadrant(floor, quadrantOf(dx, dz))]
                        : null;
                if (!ground.is(s.surface) && !ground.is(s.sub)
                        && !ground.is(s.accent)
                        && (qTheme == null || (!ground.is(qTheme[0])
                                && !ground.is(qTheme[1])
                                && !ground.is(qTheme[2])))) {
                    continue;
                }
                switch (floor) {
                    case 1 -> { // west field / south forest edge
                        if (dx < -20 && hash < 40) {
                            set(level, x, SURFACE_Y + 1, z, Blocks.TALL_GRASS);
                        }
                    }
                    case 2 -> { // highland terraces rising to the rim
                        int h = r > 72 ? 3 : r > 62 ? 2 : 1;
                        if (hash < 150) {
                            for (int y = 1; y <= h; y++) {
                                set(level, x, SURFACE_Y + y, z,
                                        y == h ? Blocks.GRASS_BLOCK : Blocks.TERRACOTTA);
                            }
                        }
                    }
                    case 3 -> { // mossy roots and undergrowth
                        if (hash < 60) {
                            set(level, x, SURFACE_Y + 1, z, Blocks.MOSS_CARPET);
                        } else if (hash < 75) {
                            set(level, x, SURFACE_Y + 1, z, Blocks.DARK_OAK_LOG);
                        }
                    }
                    case 4 -> { // marshy pools between canals
                        if (hash < 45) {
                            set(level, x, SURFACE_Y, z, Blocks.WATER);
                            set(level, x, SURFACE_Y - 1, z, Blocks.SAND);
                        } else if (hash < 70) {
                            set(level, x, SURFACE_Y + 1, z, Blocks.LILY_PAD);
                        }
                    }
                    case 5 -> { // rubble and broken columns everywhere
                        if (hash < 35) {
                            int h = 1 + (hash % 4);
                            for (int y = 1; y <= h; y++) {
                                set(level, x, SURFACE_Y + y, z,
                                        y % 2 == 0 ? Blocks.MOSSY_STONE_BRICKS
                                                : Blocks.PRISMARINE_BRICKS);
                            }
                        }
                    }
                    case 7 -> { // gorge moss + bamboo shoots
                        if (hash < 40) {
                            set(level, x, SURFACE_Y + 1, z, Blocks.MOSS_CARPET);
                        } else if (hash < 52) {
                            set(level, x, SURFACE_Y + 1, z, Blocks.BAMBOO);
                            set(level, x, SURFACE_Y + 2, z, Blocks.BAMBOO);
                        }
                    }
                    case 8 -> { // flower meadow + hay
                        if (hash < 55) {
                            set(level, x, SURFACE_Y + 1, z,
                                    FLOWERS[hash % FLOWERS.length]);
                        } else if (hash < 60) {
                            set(level, x, SURFACE_Y + 1, z, Blocks.HAY_BLOCK);
                        }
                    }
                    case 9 -> { // dripstone spikes + amethyst
                        if (hash < 30) {
                            int h = 1 + (hash % 3);
                            for (int y = 1; y <= h; y++) {
                                set(level, x, SURFACE_Y + y, z,
                                        Blocks.DRIPSTONE_BLOCK);
                            }
                        } else if (hash < 36) {
                            set(level, x, SURFACE_Y + 1, z,
                                    Blocks.AMETHYST_CLUSTER);
                        }
                    }
                    case 10 -> { // cherry petals + stone lanterns
                        if (hash < 45) {
                            set(level, x, SURFACE_Y + 1, z,
                                    Blocks.PINK_PETALS);
                        } else if (hash < 49) {
                            set(level, x, SURFACE_Y + 1, z,
                                    Blocks.STONE_BRICKS);
                            set(level, x, SURFACE_Y + 2, z, Blocks.LANTERN);
                        }
                    }
                    case 6 -> { // stray puzzle cubes in the field
                        if (hash < 22) {
                            set(level, x, SURFACE_Y + 1, z,
                                    CUBE_COLORS[hash % CUBE_COLORS.length]);
                            if (hash < 8) {
                                set(level, x, SURFACE_Y + 2, z,
                                        CUBE_COLORS[(hash + 2) % CUBE_COLORS.length]);
                            }
                        }
                    }
                    // fix251: floors 21+ get band-theme terrain.
                    // fix287: floors 11-20 use the quadrant theme
                    // below instead (no double terrain).
                    default -> {
                        if (!quadrantGateFloor(floor)) {
                            bandFieldCell(level, floor, x, z, dx, dz,
                                    hash, bandFor(floor));
                        }
                    }
                }
                // fix257/fix287: quadrant theme terrain on top of
                // the floor's own relief (floors 1-20), where the
                // cell above is still open.
                if (qTheme != null && level.getBlockState(
                        new BlockPos(x, SURFACE_Y + 1, z)).isAir()) {
                    bandFieldCell(level, floor, x, z, dx, dz, hash,
                            themeForQuadrant(floor, quadrantOf(dx, dz)));
                }
            }
        }
    }

    /** Coarse cell hash so pools / patches form blobs, not noise. */
    private static int cellHash(int dx, int dz, int floor, int cell) {
        int a = Math.floorDiv(dx, cell);
        int b = Math.floorDiv(dz, cell);
        return Math.floorMod(a * 7349 + b * 911 + floor * 131, 256);
    }

    /**
     * fix251: one open-ground cell of band terrain (floors 11+).
     * The caller already excluded safe zones, the labyrinth
     * quadrant, roads and non-open ground.
     */
    private static void bandFieldCell(ServerLevel level, int floor,
                                      int x, int z, int dx, int dz, int hash,
                                      int theme) {
        int blob = cellHash(dx, dz, floor, 5);
        switch (theme) {
            case 1 -> { // 岩山・牧草地: boulders + meadow grass
                if (hash < 16) {
                    int h = 1 + (hash % 2);
                    for (int y = 1; y <= h; y++) {
                        set(level, x, SURFACE_Y + y, z,
                                y == h ? Blocks.COBBLESTONE : Blocks.STONE);
                    }
                } else if (hash < 70) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.TALL_GRASS);
                } else if (hash < 74) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.HAY_BLOCK);
                }
            }
            case 2 -> { // 巨大樹林: moss, ferns, fallen roots
                if (hash < 70) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.MOSS_CARPET);
                } else if (hash < 100) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.FERN);
                } else if (hash < 108) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.DARK_OAK_LOG);
                } else if (hash < 112) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.BROWN_MUSHROOM);
                }
            }
            case 3 -> { // 水路・湖: ponds with sand rims
                if (blob < 52) {
                    set(level, x, SURFACE_Y, z, Blocks.WATER);
                    set(level, x, SURFACE_Y - 1, z, Blocks.SAND);
                    if (hash < 6) {
                        set(level, x, SURFACE_Y, z, Blocks.SEA_LANTERN);
                    }
                } else if (blob < 66) {
                    set(level, x, SURFACE_Y, z, Blocks.SAND);
                } else if (hash < 30) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.TALL_GRASS);
                }
            }
            case 4 -> { // 古代遺跡: rubble columns + cobwebs
                if (hash < 26) {
                    int h = 1 + (hash % 4);
                    for (int y = 1; y <= h; y++) {
                        set(level, x, SURFACE_Y + y, z,
                                y % 2 == 0 ? Blocks.CHISELED_STONE_BRICKS
                                        : Blocks.MOSSY_STONE_BRICKS);
                    }
                } else if (hash < 32) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.COBWEB);
                } else if (hash < 44) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.MOSS_CARPET);
                }
            }
            case 5 -> { // 迷宮: outdoor wall grid with gaps
                boolean wallLine = Math.floorMod(dx, 7) == 0
                        || Math.floorMod(dz, 7) == 0;
                if (wallLine && hash < 150) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.STONE_BRICK_WALL);
                    set(level, x, SURFACE_Y + 2, z, Blocks.STONE_BRICK_WALL);
                    if (hash < 24) {
                        set(level, x, SURFACE_Y + 3, z, Blocks.SOUL_LANTERN);
                    }
                } else if (hash < 20) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.COBWEB);
                }
            }
            case 6 -> { // 竹林・和風集落: bamboo shoots + lanterns
                if (hash < 52) {
                    int h = 2 + (hash % 3);
                    for (int y = 1; y <= h; y++) {
                        set(level, x, SURFACE_Y + y, z, Blocks.BAMBOO);
                    }
                } else if (hash < 80) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.MOSS_CARPET);
                } else if (hash < 84) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.STONE_BRICKS);
                    set(level, x, SURFACE_Y + 2, z, Blocks.LANTERN);
                } else if (hash < 104) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.PINK_PETALS);
                }
            }
            case 7 -> { // 湿地・毒沼: poison pools, mud, mushrooms
                if (blob < 58) {
                    // Toxic-looking pool: slime patches in water.
                    set(level, x, SURFACE_Y, z,
                            hash < 70 ? Blocks.SLIME_BLOCK : Blocks.WATER);
                    set(level, x, SURFACE_Y - 1, z, Blocks.MUD);
                } else if (blob < 76) {
                    set(level, x, SURFACE_Y, z, Blocks.MUD);
                    if (hash < 26) {
                        set(level, x, SURFACE_Y + 1, z,
                                Blocks.BROWN_MUSHROOM);
                    }
                } else if (hash < 22) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.MANGROVE_ROOTS);
                } else if (hash < 30) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.COBWEB);
                }
            }
            case 8 -> { // 荒野・峡谷: terracotta strata, dead brush
                if (blob < 44 && hash < 90) {
                    int h = 1 + (hash % 3);
                    Block[] strata = {Blocks.RED_TERRACOTTA,
                            Blocks.ORANGE_TERRACOTTA, Blocks.TERRACOTTA,
                            Blocks.WHITE_TERRACOTTA};
                    for (int y = 1; y <= h; y++) {
                        set(level, x, SURFACE_Y + y, z,
                                strata[(y + floor) % strata.length]);
                    }
                } else if (hash < 26) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.DEAD_BUSH);
                } else if (hash < 30) {
                    set(level, x, SURFACE_Y, z, Blocks.SAND);
                    set(level, x, SURFACE_Y + 1, z, Blocks.CACTUS);
                    set(level, x, SURFACE_Y + 2, z, Blocks.CACTUS);
                } else if (hash < 33) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.BONE_BLOCK);
                }
            }
            case 9 -> { // 火山・竜の巣: lava pools, basalt spikes
                if (blob < 40) {
                    set(level, x, SURFACE_Y, z, Blocks.LAVA);
                    set(level, x, SURFACE_Y - 1, z, Blocks.MAGMA_BLOCK);
                } else if (hash < 30) {
                    int h = 1 + (hash % 3);
                    for (int y = 1; y <= h; y++) {
                        set(level, x, SURFACE_Y + y, z, Blocks.BASALT);
                    }
                } else if (hash < 44) {
                    set(level, x, SURFACE_Y, z, Blocks.MAGMA_BLOCK);
                } else if (hash < 48) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.SOUL_CAMPFIRE);
                }
            }
            default -> { // 草原・森林
                if (hash < 50) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.TALL_GRASS);
                }
            }
        }
    }

    // ---- fix434 wide-field floors ---------------------------------
    // Snow mountain / jungle / savanna / desert / volcanic
    // field: the whole island is open relief terrain with no
    // labyrinth district. The gate, settlements and boss arena
    // (incl. the ascension stair) sit in flat clearings; a
    // trail runs from the gate to the arena so the boss is
    // findable across the field.

    /** Flat clearings on a wide-field floor: {dx, dz, radius}
     *  for the gate, the settlements and the boss arena. */
    private static List<int[]> wideClearings(int floor, int cx, int cz) {
        List<int[]> out = new ArrayList<>();
        int[] gate = peripheralGateCenter(floor, cx, cz);
        out.add(new int[]{gate[0] - cx, gate[1] - cz, 26});
        for (int[] spot : settlementCenters(floor, cx, cz)) {
            out.add(new int[]{spot[0] - cx, spot[1] - cz, 24});
        }
        int[] arena = arenaCenter(floor, cx, cz);
        // 38 covers the arena disc + ascension stair / shrine.
        out.add(new int[]{arena[0] - cx, arena[1] - cz, 38});
        return out;
    }

    /** Jungle river centreline z at dx (fix434). */
    private static double wideRiverZ(int floor, int dx) {
        return Math.sin(dx * 0.025 + floor * 1.7) * 36.0;
    }

    /**
     * Relief height (blocks above SURFACE_Y) at an offset on a
     * wide-field floor: smooth sine-noise mountains / dunes,
     * flattened in the clearings and at the rim, carved by
     * the jungle river. Deterministic, so generation, trees
     * and the trail all agree.
     */
    private static int wideHeight(int floor, int dx, int dz,
                                  List<int[]> clearings) {
        int biome = wideFieldBiome(floor);
        if (biome == W_JUNGLE
                && Math.abs(dz - wideRiverZ(floor, dx)) < 4.5) {
            return 0; // riverbed
        }
        double phase = floor * 0.913;
        double n = 0.55 * Math.sin(dx * 0.045 + phase)
                + 0.35 * Math.sin(dz * 0.06 - phase * 1.3)
                + 0.30 * Math.sin((dx + dz) * 0.028 + phase * 2.1)
                + 0.20 * Math.sin((dx - dz) * 0.09 - phase);
        double t = Math.max(0.0, Math.min(1.0, (n + 1.4) / 2.8));
        double h = switch (biome) {
            case W_SNOW -> Math.pow(t, 1.7) * 17.0;
            case W_DESERT -> Math.pow(
                    0.5 + 0.5 * Math.sin(dx * 0.07
                            + Math.sin(dz * 0.03 + phase) * 2.2
                            + phase), 1.4) * 8.0 + t * 2.0;
            case W_VOLCANO -> Math.pow(t, 1.5) * 12.0;
            case W_SAVANNA -> t * 5.0;
            case W_WOLF -> Math.pow(t, 1.3) * 5.0;
            default -> t * 7.0; // jungle rolling hills
        };
        double factor = 1.0;
        for (int[] clear : clearings) {
            double d = Math.hypot(dx - clear[0], dz - clear[1]);
            if (d < clear[2]) {
                return 0;
            }
            factor = Math.min(factor, (d - clear[2]) / 14.0);
        }
        double r = Math.hypot(dx, dz);
        int radius = radiusFor(floor);
        if (r > radius - 20) {
            factor = Math.min(factor,
                    Math.max(0.0, (radius - r) / 20.0));
        }
        return (int) Math.round(h * Math.max(0.0,
                Math.min(1.0, factor)));
    }

    /** Top block of a wide-field column (fix434). */
    private static Block wideTopBlock(int floor, int dx, int dz,
                                      int h, int hash) {
        return switch (wideFieldBiome(floor)) {
            case W_SNOW -> h >= 12 && hash < 120
                    ? Blocks.STONE : Blocks.SNOW_BLOCK;
            case W_SAVANNA -> hash < 60
                    ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK;
            case W_DESERT -> hash < 40
                    ? Blocks.SMOOTH_SANDSTONE : Blocks.SAND;
            case W_WOLF -> hash < 90 ? Blocks.COBBLESTONE
                    : hash < 140 ? Blocks.GRAVEL
                    : hash < 180 ? Blocks.ANDESITE
                    : hash < 210 ? Blocks.COARSE_DIRT
                    : Blocks.STONE;
            case W_VOLCANO -> hash < 50 ? Blocks.MAGMA_BLOCK
                    : hash < 110 ? Blocks.BASALT
                    : Blocks.BLACKSTONE;
            default -> hash < 50 ? Blocks.PODZOL
                    : hash < 90 ? Blocks.MOSS_BLOCK
                    : Blocks.GRASS_BLOCK;
        };
    }

    /** Fill block under a wide-field column top (fix434). */
    private static Block wideFillBlock(int floor, int h, int y) {
        return switch (wideFieldBiome(floor)) {
            case W_SNOW -> y > h - 2 ? Blocks.PACKED_ICE
                    : Blocks.STONE;
            case W_DESERT -> Blocks.SANDSTONE;
            case W_WOLF -> y % 2 == 0
                    ? Blocks.COBBLESTONE : Blocks.STONE;
            case W_VOLCANO -> y % 2 == 0
                    ? Blocks.BASALT : Blocks.BLACKSTONE;
            default -> y > h - 2 ? Blocks.DIRT : Blocks.STONE;
        };
    }

    /**
     * Build the open terrain of a wide-field floor: relief
     * columns, jungle river / desert oasis / volcano lava
     * pools, ground cover, the gate->arena trail and trees.
     * Runs right after buildIsland; settlements, the open
     * boss arena and the gate are built afterwards into the
     * flat clearings left here.
     */
    private static void buildWideField(ServerLevel level, int floor,
                                       int cx, int cz, Style s,
                                       Random random) {
        int biome = wideFieldBiome(floor);
        int radius = radiusFor(floor);
        List<int[]> clearings = wideClearings(floor, cx, cz);
        int[] gate = peripheralGateCenter(floor, cx, cz);
        int[] arena = arenaCenter(floor, cx, cz);
        int[] oasis = featureCenter(floor, cx, cz);
        for (int dx = -radius + 2; dx <= radius - 2; dx++) {
            for (int dz = -radius + 2; dz <= radius - 2; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > radius - 2) {
                    continue;
                }
                int x = cx + dx;
                int z = cz + dz;
                int h = wideHeight(floor, dx, dz, clearings);
                int hash = (dx * 31 + dz * 17 + floor * 101) & 0xFF;
                boolean clearing = false;
                for (int[] clear : clearings) {
                    if (Math.hypot(dx - clear[0], dz - clear[1])
                            < clear[2]) {
                        clearing = true;
                        break;
                    }
                }
                // Water / lava features sit in the low ground.
                boolean river = biome == W_JUNGLE && !clearing
                        && Math.abs(dz - wideRiverZ(floor, dx)) < 3.5;
                boolean pond = biome == W_DESERT && !clearing
                        && Math.hypot(x - oasis[0], z - oasis[1]) < 11;
                boolean lava = biome == W_VOLCANO && !clearing
                        && h <= 1 && cellHash(dx, dz, floor, 6) < 34;
                if (river || pond) {
                    set(level, x, SURFACE_Y, z, Blocks.WATER);
                    set(level, x, SURFACE_Y - 1, z,
                            biome == W_DESERT ? Blocks.SAND
                                    : Blocks.GRAVEL);
                    continue;
                }
                if (lava) {
                    set(level, x, SURFACE_Y, z, Blocks.LAVA);
                    set(level, x, SURFACE_Y - 1, z,
                            Blocks.MAGMA_BLOCK);
                    continue;
                }
                for (int y = 1; y < h; y++) {
                    set(level, x, SURFACE_Y + y, z,
                            wideFillBlock(floor, h, y));
                }
                if (h > 0) {
                    set(level, x, SURFACE_Y + h, z,
                            wideTopBlock(floor, dx, dz, h, hash));
                } else if (!clearing) {
                    set(level, x, SURFACE_Y, z,
                            wideTopBlock(floor, dx, dz, 0, hash));
                }
                // Ground cover (never in the clearings).
                if (clearing) {
                    continue;
                }
                Block cover = switch (biome) {
                    case W_SNOW -> hash < 26 ? Blocks.SNOW
                            : hash < 34 ? Blocks.DEAD_BUSH : null;
                    case W_SAVANNA -> hash < 70
                            ? Blocks.TALL_GRASS
                            : hash < 78 ? Blocks.DEAD_BUSH : null;
                    case W_DESERT -> hash < 18
                            ? Blocks.DEAD_BUSH : null;
                    case W_WOLF -> hash < 22 ? Blocks.DEAD_BUSH
                            : hash < 28 ? Blocks.COBBLESTONE_WALL
                            : null;
                    case W_VOLCANO -> hash < 10
                            ? Blocks.SOUL_CAMPFIRE : null;
                    default -> hash < 60 ? Blocks.FERN
                            : hash < 110 ? Blocks.TALL_GRASS
                            : hash < 122 ? Blocks.BROWN_MUSHROOM
                            : null;
                };
                if (cover != null) {
                    set(level, x, SURFACE_Y + h + 1, z, cover);
                }
            }
        }
        // Trail from the transfer gate to the boss arena, laid
        // over the relief so the way across the field reads.
        Block trail = switch (biome) {
            case W_SNOW, W_VOLCANO, W_WOLF -> Blocks.GRAVEL;
            case W_DESERT -> Blocks.SMOOTH_SANDSTONE;
            default -> Blocks.DIRT_PATH;
        };
        double length = Math.hypot(arena[0] - gate[0],
                arena[1] - gate[1]);
        for (double t = 0.0; t <= 1.0; t += 0.5 / length) {
            int x = (int) Math.round(
                    gate[0] + (arena[0] - gate[0]) * t);
            int z = (int) Math.round(
                    gate[1] + (arena[1] - gate[1]) * t);
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    int h = wideHeight(floor, x + ox - cx,
                            z + oz - cz, clearings);
                    set(level, x + ox, SURFACE_Y + h, z + oz, trail);
                    Block above = level.getBlockState(new BlockPos(
                            x + ox, SURFACE_Y + h + 1, z + oz))
                            .getBlock();
                    if (above == Blocks.FERN
                            || above == Blocks.TALL_GRASS
                            || above == Blocks.SNOW
                            || above == Blocks.DEAD_BUSH) {
                        set(level, x + ox, SURFACE_Y + h + 1,
                                z + oz, Blocks.AIR);
                    }
                }
            }
        }
        // Trees / cacti / basalt spikes on a jittered grid.
        double density = switch (biome) {
            case W_JUNGLE -> 0.78;
            case W_SNOW -> 0.55;
            case W_SAVANNA -> 0.30;
            case W_DESERT -> 0.14;
            case W_WOLF -> 0.50;
            default -> 0.22;
        };
        for (int gx = -radius + 10; gx <= radius - 10; gx += 11) {
            for (int gz = -radius + 10; gz <= radius - 10; gz += 11) {
                int hash = cellHash(gx, gz, floor, 11);
                if (hash > density * 256) {
                    continue;
                }
                int dx = gx + (hash % 7) - 3;
                int dz = gz + ((hash / 7) % 7) - 3;
                if (Math.hypot(dx, dz) > radius - 8) {
                    continue;
                }
                boolean blocked = false;
                for (int[] clear : clearings) {
                    if (Math.hypot(dx - clear[0], dz - clear[1])
                            < clear[2] + 5) {
                        blocked = true;
                        break;
                    }
                }
                // Keep the trail walkable.
                if (!blocked && segmentDistance(
                        cx + dx, cz + dz,
                        gate[0], gate[1], arena[0], arena[1]) < 5) {
                    blocked = true;
                }
                if (blocked) {
                    continue;
                }
                int h = wideHeight(floor, dx, dz, clearings);
                int x = cx + dx;
                int z = cz + dz;
                Block ground = level.getBlockState(new BlockPos(
                        x, SURFACE_Y + h, z)).getBlock();
                if (ground == Blocks.WATER || ground == Blocks.LAVA
                        || ground == trail) {
                    continue;
                }
                buildWideTree(level, floor, x, SURFACE_Y + h, z,
                        hash, random);
            }
        }
    }

    /** Distance from a point to a segment (fix434 trail). */
    private static double segmentDistance(double px, double pz,
                                          double ax, double az,
                                          double bx, double bz) {
        double vx = bx - ax;
        double vz = bz - az;
        double len2 = vx * vx + vz * vz;
        double t = len2 == 0 ? 0
                : Math.max(0.0, Math.min(1.0,
                        ((px - ax) * vx + (pz - az) * vz) / len2));
        return Math.hypot(px - (ax + vx * t), pz - (az + vz * t));
    }

    /** One wide-field tree / cactus / spike (fix434). */
    private static void buildWideTree(ServerLevel level, int floor,
                                      int x, int groundY, int z,
                                      int hash, Random random) {
        int biome = wideFieldBiome(floor);
        if (biome == W_WOLF) { // fix439: rock spire / boulder
            int h = 2 + (hash % 4);
            for (int y = 1; y <= h; y++) {
                set(level, x, groundY + y, z,
                        y % 2 == 0 ? Blocks.STONE
                                : Blocks.COBBLESTONE);
                if (y == 1 && hash % 3 == 0) {
                    set(level, x + 1, groundY + y, z,
                            Blocks.COBBLESTONE);
                    set(level, x, groundY + y, z + 1,
                            Blocks.ANDESITE);
                }
            }
            if (hash % 4 == 0) {
                set(level, x, groundY + h + 1, z,
                        Blocks.DEAD_BUSH);
            }
            return;
        }
        if (biome == W_DESERT) {
            int h = 2 + (hash % 2);
            set(level, x, groundY, z, Blocks.SAND);
            for (int y = 1; y <= h; y++) {
                set(level, x, groundY + y, z, Blocks.CACTUS);
            }
            return;
        }
        if (biome == W_VOLCANO) {
            int h = 3 + (hash % 4);
            for (int y = 1; y <= h; y++) {
                set(level, x, groundY + y, z, Blocks.BASALT);
            }
            set(level, x, groundY + h + 1, z, Blocks.MAGMA_BLOCK);
            return;
        }
        Block log = biome == W_SNOW ? Blocks.SPRUCE_LOG
                : biome == W_SAVANNA ? Blocks.ACACIA_LOG
                : Blocks.JUNGLE_LOG;
        Block leaves = biome == W_SNOW ? Blocks.SPRUCE_LEAVES
                : biome == W_SAVANNA ? Blocks.ACACIA_LEAVES
                : Blocks.JUNGLE_LEAVES;
        int trunk = biome == W_JUNGLE ? 10 + (hash % 7)
                : biome == W_SNOW ? 7 + (hash % 5)
                : 5 + (hash % 3);
        for (int y = 1; y <= trunk; y++) {
            set(level, x, groundY + y, z, log);
            if (biome == W_JUNGLE && y <= trunk - 2) {
                // Thick jungle trunk with a root flare.
                set(level, x + 1, groundY + y, z, log);
                set(level, x, groundY + y, z + 1, log);
                set(level, x + 1, groundY + y, z + 1, log);
            }
        }
        if (biome == W_SNOW) {
            // Spruce cone.
            for (int layer = 0; layer < 4; layer++) {
                int y = groundY + trunk - 3 + layer;
                int rad = 2 - layer / 2;
                for (int ox = -rad; ox <= rad; ox++) {
                    for (int oz = -rad; oz <= rad; oz++) {
                        if (ox == 0 && oz == 0) {
                            continue;
                        }
                        if (Math.abs(ox) == rad
                                && Math.abs(oz) == rad
                                && (hash + layer) % 2 == 0) {
                            continue;
                        }
                        setState(level, x + ox, y, z + oz,
                                propLeaves(leaves));
                    }
                }
            }
            setState(level, x, groundY + trunk + 1, z,
                    propLeaves(leaves));
            return;
        }
        // Jungle / savanna canopy: two flat layers.
        int canopy = biome == W_JUNGLE ? 3 : 2;
        for (int layer = 0; layer < 2; layer++) {
            int y = groundY + trunk + layer;
            int rad = canopy - layer;
            for (int ox = -rad; ox <= rad; ox++) {
                for (int oz = -rad; oz <= rad; oz++) {
                    if (Math.abs(ox) == rad && Math.abs(oz) == rad
                            && (hash + ox + oz) % 2 == 0) {
                        continue;
                    }
                    setState(level, x + ox, y, z + oz,
                            propLeaves(leaves));
                }
            }
        }
        setState(level, x, groundY + trunk + 2, z,
                propLeaves(leaves));
    }

    /**
     * Standing Y on wide-field terrain at (x, z), or -1 when
     * there is no safe ground (water / lava / canopy / void).
     * Plants with no collision count as open air (fix434).
     */
    private static int groundY(ServerLevel level, int x, int z) {
        for (int y = SURFACE_Y + 26; y >= SURFACE_Y; y--) {
            BlockPos groundPos = new BlockPos(x, y - 1, z);
            BlockState ground = level.getBlockState(groundPos);
            if (ground.isAir() || ground.is(Blocks.WATER)
                    || ground.is(Blocks.LAVA)
                    || ground.is(Blocks.CACTUS)
                    || ground.is(Blocks.MAGMA_BLOCK)
                    || ground.is(Blocks.SOUL_CAMPFIRE)
                    || level.getBlockState(new BlockPos(x, y, z))
                            .is(Blocks.WATER)
                    || level.getBlockState(new BlockPos(x, y, z))
                            .is(Blocks.LAVA)
                    || ground.getBlock() instanceof LeavesBlock
                    || ground.getCollisionShape(level, groundPos)
                            .isEmpty()) {
                continue;
            }
            BlockPos pos = new BlockPos(x, y, z);
            BlockPos above = pos.above();
            if (level.getBlockState(pos)
                            .getCollisionShape(level, pos).isEmpty()
                    && level.getBlockState(above)
                            .getCollisionShape(level, above)
                            .isEmpty()) {
                return y;
            }
        }
        return -1;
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
        for (int i = 0; i < s.trees * 2 * scaleFor(floor) * scaleFor(floor); i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = s.plazaR + 6 + random.nextDouble() * (radiusFor(floor) - s.plazaR - 12);
            int x = cx + (int) Math.round(Math.cos(angle) * dist);
            int z = cz + (int) Math.round(Math.sin(angle) * dist);
            int[] fc = featureCenter(floor, cx, cz);
            int[] arena = arenaCenter(floor, cx, cz);
            if (dist < 19 || Math.abs(x - cx) <= 3 || Math.abs(z - cz) <= 3
                    || quadrantOf(x - cx, z - cz) == dungeonQuadrant(floor)
                    || Math.hypot(x - arena[0], z - arena[1]) < 18
                    || (s.feature != F_CHANNEL
                            && Math.hypot(x - fc[0], z - fc[1]) < 12)
                    || !level.getBlockState(new BlockPos(x, SURFACE_Y + 1, z)).isAir()
                    || level.getBlockState(new BlockPos(x, SURFACE_Y, z))
                            .is(Blocks.WATER)) {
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
            if (s.log == Blocks.BAMBOO_BLOCK) {
                // fix251 竹林: a small grove of tall stalks.
                for (int[] off : new int[][]{{0, 0}, {1, 0}, {0, 1},
                        {-1, 1}, {1, -1}}) {
                    int h = 5 + random.nextInt(5);
                    for (int y = 1; y <= h; y++) {
                        set(level, x + off[0], SURFACE_Y + y, z + off[1],
                                Blocks.BAMBOO);
                    }
                }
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
            // fix251: giant-tree band trees grow taller with a
            // wider canopy; swamp mangroves are mid-height.
            int band = bandFor(floor);
            int height = band == 2 ? 7 + random.nextInt(4)
                    : band == 7 ? 5 + random.nextInt(3)
                    : 3 + random.nextInt(3);
            if (band == 2) { // thick 2x2 trunk
                for (int y = 1; y <= height; y++) {
                    set(level, x + 1, SURFACE_Y + y, z, s.log);
                    set(level, x, SURFACE_Y + y, z + 1, s.log);
                    set(level, x + 1, SURFACE_Y + y, z + 1, s.log);
                }
            }
            for (int y = 1; y <= height; y++) {
                set(level, x, SURFACE_Y + y, z, s.log);
            }
            int canopy = band == 2 ? 2 : 1;
            for (int dx = -canopy; dx <= canopy; dx++) {
                for (int dz = -canopy; dz <= canopy; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    if (Math.abs(dx) == canopy && Math.abs(dz) == canopy
                            && random.nextBoolean()) {
                        continue;
                    }
                    set(level, x + dx, SURFACE_Y + height + 1, z + dz, s.leaves);
                }
            }
            set(level, x, SURFACE_Y + height + 2, z, s.leaves);
            if (band == 7) { // mangrove roots at the base
                set(level, x + 1, SURFACE_Y + 1, z, Blocks.MANGROVE_ROOTS);
                set(level, x - 1, SURFACE_Y + 1, z, Blocks.MANGROVE_ROOTS);
                set(level, x, SURFACE_Y + 1, z + 1, Blocks.MANGROVE_ROOTS);
            }
            if (floor == 20 && i % 5 == 0) {
                set(level, x + 1, SURFACE_Y + height, z, Blocks.BEEHIVE);
            }
        }
        // Ground flowers on grassy floors, denser on flower floors.
        if (s.surface == Blocks.GRASS_BLOCK) {
            int flowers = ((s.feature == F_FLOWERS) ? 520 : 90)
                    * scaleFor(floor) * scaleFor(floor);
            for (int i = 0; i < flowers; i++) {
                double angle = random.nextDouble() * Math.PI * 2;
                double dist = s.plazaR + 2 + random.nextDouble() * (radiusFor(floor) - s.plazaR - 6);
                int x = cx + (int) Math.round(Math.cos(angle) * dist);
                int z = cz + (int) Math.round(Math.sin(angle) * dist);
                int[] arena = arenaCenter(floor, cx, cz);
                if (Math.abs(x - cx) <= 2 || Math.abs(z - cz) <= 2
                        || quadrantOf(x - cx, z - cz) == dungeonQuadrant(floor)
                        || Math.hypot(x - arena[0], z - arena[1]) < 16) {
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

    // ---- fix251 band-theme landmarks -------------------------------

    /**
     * Two themed landmarks, one in each field quadrant (floors
     * 11+; floors 1-10 keep their dedicated builds). Spots sit
     * off the diagonal avenues, outside the safe zones, away
     * from the landmark feature and the labyrinth, so towns,
     * outer districts and boss progression are untouched.
     * fix287: on floors 11-20 the spots scale out with the
     * radius-160 island and each landmark follows its own
     * quadrant theme instead of the band theme.
     */
    private static void buildBandThemeLandmarks(ServerLevel level, int floor,
                                                int cx, int cz, Style s) {
        if (floor <= 10) {
            return;
        }
        int[] roles = quadrantRoles(floor);
        for (int variant = 0; variant < 2; variant++) {
            int[] sign = QUADRANT_SIGNS[roles[2 + variant]];
            boolean swap = (floor + variant) % 2 == 0;
            int ox = (swap ? 54 : 30) * scaleFor(floor);
            int oz = (swap ? 30 : 54) * scaleFor(floor);
            int x = cx + sign[0] * ox;
            int z = cz + sign[1] * oz;
            // Flatten + clear the plot (field quadrant open ground;
            // scatter trees / field terrain only).
            for (int dx = -11; dx <= 11; dx++) {
                for (int dz = -11; dz <= 11; dz++) {
                    if (Math.hypot(dx, dz) > 11) {
                        continue;
                    }
                    set(level, x + dx, SURFACE_Y, z + dz, s.surface);
                    set(level, x + dx, SURFACE_Y - 1, z + dz, s.sub);
                    for (int y = 1; y <= 20; y++) {
                        set(level, x + dx, SURFACE_Y + y, z + dz, Blocks.AIR);
                    }
                }
            }
            int theme = quadrantGateFloor(floor)
                    ? themeForQuadrant(floor, roles[2 + variant])
                    : bandFor(floor);
            switch (theme) {
                case 0 -> { // 草原・森林 (fix287 quadrant theme)
                    if (variant == 0) {
                        buildPasture(level, x, z, s);
                    } else {
                        buildMushroomRing(level, x, z, s);
                    }
                }
                case 1 -> { // 岩山・牧草地
                    if (variant == 0) {
                        buildRockyPeak(level, x, z, s);
                    } else {
                        buildPasture(level, x, z, s);
                    }
                }
                case 2 -> { // 巨大樹林
                    if (variant == 0) {
                        buildGiantTree(level, x, z, s);
                    } else {
                        buildMushroomRing(level, x, z, s);
                    }
                }
                case 3 -> { // 水路・湖
                    if (variant == 0) {
                        buildPond(level, x, z, 9, s);
                    } else {
                        buildWaterfall(level, x, z, sign[0], s);
                    }
                }
                case 4 -> { // 古代遺跡
                    if (variant == 0) {
                        buildAncientTemple(level, x, z, s);
                    } else {
                        buildBrokenStatue(level, x, z, s);
                    }
                }
                case 5 -> { // 迷宮
                    if (variant == 0) {
                        buildMaze(level, x, z, s, floor);
                    } else {
                        buildWatchtower(level, x, z, s);
                    }
                }
                case 6 -> { // 竹林・和風集落
                    if (variant == 0) {
                        buildTorii(level, x, z, sign[0], s);
                    } else {
                        buildJapaneseHouse(level, x, z, s);
                    }
                }
                case 7 -> { // 湿地・毒沼
                    if (variant == 0) {
                        buildPoisonSwamp(level, x, z, s);
                    } else {
                        buildStiltHut(level, x, z, s);
                    }
                }
                case 8 -> { // 荒野・峡谷
                    if (variant == 0) {
                        buildMesa(level, x, z, s);
                    } else {
                        buildFossil(level, x, z, s);
                    }
                }
                case 9 -> { // 火山・竜の巣
                    if (variant == 0) {
                        buildVolcano(level, x, z, sign[0], s);
                    } else {
                        buildDragonNest(level, x, z, s);
                    }
                }
                default -> { }
            }
        }
    }

    /** Layered cone (peak / mesa / volcano body). */
    private static void buildCone(ServerLevel level, int x, int z,
                                  int r, int h, Block[] layers) {
        for (int layer = 1; layer <= h; layer++) {
            int lr = Math.max(1, r - (r * layer) / (h + 1));
            for (int dx = -lr; dx <= lr; dx++) {
                for (int dz = -lr; dz <= lr; dz++) {
                    if (Math.hypot(dx, dz) <= lr) {
                        set(level, x + dx, SURFACE_Y + layer, z + dz,
                                layers[layer % layers.length]);
                    }
                }
            }
        }
    }

    private static void buildRockyPeak(ServerLevel level, int x, int z, Style s) {
        buildCone(level, x, z, 10, 8, new Block[]{Blocks.STONE,
                Blocks.ANDESITE, Blocks.COBBLESTONE, Blocks.STONE});
        // Grassy cap + a lone spruce.
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.hypot(dx, dz) <= 2) {
                    set(level, x + dx, SURFACE_Y + 9, z + dz, Blocks.GRASS_BLOCK);
                }
            }
        }
        for (int y = 10; y <= 12; y++) {
            set(level, x, SURFACE_Y + y, z, Blocks.SPRUCE_LOG);
        }
        set(level, x, SURFACE_Y + 13, z, Blocks.SPRUCE_LEAVES);
        set(level, x + 1, SURFACE_Y + 12, z, Blocks.SPRUCE_LEAVES);
        set(level, x - 1, SURFACE_Y + 12, z, Blocks.SPRUCE_LEAVES);
    }

    private static void buildMushroomRing(ServerLevel level, int x, int z, Style s) {
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                double d = Math.hypot(dx, dz);
                if (d <= 8) {
                    set(level, x + dx, SURFACE_Y + 1, z + dz, Blocks.MOSS_CARPET);
                }
                if (d >= 6.5 && d <= 7.5 && (dx + dz) % 2 == 0) {
                    set(level, x + dx, SURFACE_Y + 1, z + dz,
                            (dx % 3 == 0) ? Blocks.RED_MUSHROOM
                                    : Blocks.BROWN_MUSHROOM);
                }
            }
        }
        // One big mushroom in the middle.
        for (int y = 1; y <= 4; y++) {
            set(level, x, SURFACE_Y + y, z, Blocks.MUSHROOM_STEM);
        }
        box(level, x - 2, SURFACE_Y + 5, z - 2, x + 2, SURFACE_Y + 5, z + 2,
                Blocks.RED_MUSHROOM_BLOCK);
        set(level, x, SURFACE_Y + 6, z, Blocks.RED_MUSHROOM_BLOCK);
        set(level, x + 3, SURFACE_Y + 1, z + 3, Blocks.SOUL_LANTERN);
    }

    private static void buildWaterfall(ServerLevel level, int x, int z,
                                       int signX, Style s) {
        // Cliff on the outward side, falls into a pond.
        int cliffX = x + signX * 7;
        for (int dz = -6; dz <= 6; dz++) {
            for (int y = 1; y <= 9; y++) {
                int depth = y > 7 ? 1 : 3;
                for (int d = 0; d < depth; d++) {
                    set(level, cliffX + signX * d, SURFACE_Y + y, z + dz,
                            (y + dz) % 3 == 0 ? Blocks.MOSSY_COBBLESTONE
                                    : Blocks.STONE);
                }
            }
        }
        buildPond(level, x - signX * 2, z, 7, s);
        for (int y = 1; y <= 9; y++) {
            set(level, cliffX - signX, SURFACE_Y + y, z, Blocks.WATER);
            set(level, cliffX - signX, SURFACE_Y + y, z + 1, Blocks.WATER);
        }
        set(level, cliffX, SURFACE_Y + 10, z, Blocks.WATER);
    }

    private static void buildAncientTemple(ServerLevel level, int x, int z, Style s) {
        box(level, x - 7, SURFACE_Y + 1, z - 7, x + 7, SURFACE_Y + 1, z + 7,
                Blocks.MOSSY_STONE_BRICKS);
        box(level, x - 5, SURFACE_Y + 2, z - 5, x + 5, SURFACE_Y + 2, z + 5,
                Blocks.STONE_BRICKS);
        for (int[] p : new int[][]{{-5, -5}, {0, -5}, {5, -5},
                {-5, 5}, {5, 5}, {-5, 0}, {5, 0}}) {
            int h = (p[0] == 5 && p[1] == 5) ? 3 : 6; // one broken pillar
            for (int y = 3; y <= 2 + h; y++) {
                set(level, x + p[0], SURFACE_Y + y, z + p[1],
                        y % 3 == 0 ? Blocks.CHISELED_STONE_BRICKS
                                : Blocks.MOSSY_STONE_BRICKS);
            }
        }
        box(level, x - 6, SURFACE_Y + 9, z - 6, x + 6, SURFACE_Y + 9, z - 6,
                Blocks.MOSSY_STONE_BRICKS);
        box(level, x - 6, SURFACE_Y + 9, z - 6, x - 6, SURFACE_Y + 9, z + 6,
                Blocks.MOSSY_STONE_BRICKS);
        set(level, x, SURFACE_Y + 3, z, Blocks.CHEST);
        set(level, x + 2, SURFACE_Y + 3, z + 2, Blocks.COBWEB);
        set(level, x - 2, SURFACE_Y + 3, z - 2, Blocks.SOUL_LANTERN);
    }

    private static void buildBrokenStatue(ServerLevel level, int x, int z, Style s) {
        box(level, x - 3, SURFACE_Y + 1, z - 3, x + 3, SURFACE_Y + 2, z + 3,
                Blocks.STONE_BRICKS);
        for (int side : new int[]{-1, 1}) { // legs
            box(level, x + side, SURFACE_Y + 3, z - 1,
                    x + side, SURFACE_Y + 5, z + 1, Blocks.MOSSY_STONE_BRICKS);
        }
        box(level, x - 2, SURFACE_Y + 6, z - 1, x + 2, SURFACE_Y + 9, z + 1,
                Blocks.STONE_BRICKS); // torso
        box(level, x - 4, SURFACE_Y + 7, z, x - 3, SURFACE_Y + 9, z,
                Blocks.MOSSY_STONE_BRICKS); // surviving arm
        set(level, x + 4, SURFACE_Y + 1, z + 3, Blocks.MOSSY_STONE_BRICKS);
        set(level, x + 5, SURFACE_Y + 1, z + 4, Blocks.COBBLESTONE);
        box(level, x - 1, SURFACE_Y + 10, z - 1, x + 1, SURFACE_Y + 12, z + 1,
                Blocks.CHISELED_STONE_BRICKS); // head
        set(level, x, SURFACE_Y + 11, z + 2, Blocks.SOUL_LANTERN);
    }

    private static void buildWatchtower(ServerLevel level, int x, int z, Style s) {
        int half = 3;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                if (Math.abs(dx) == half || Math.abs(dz) == half) {
                    for (int y = 1; y <= 10; y++) {
                        set(level, x + dx, SURFACE_Y + y, z + dz,
                                (dx + dz + y) % 4 == 0
                                        ? Blocks.MOSSY_STONE_BRICKS
                                        : Blocks.STONE_BRICKS);
                    }
                }
            }
        }
        box(level, x - half - 1, SURFACE_Y + 11, z - half - 1,
                x + half + 1, SURFACE_Y + 11, z + half + 1, Blocks.DARK_OAK_PLANKS);
        for (int[] corner : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
            set(level, x + corner[0], SURFACE_Y + 12, z + corner[1],
                    Blocks.SOUL_LANTERN);
        }
        set(level, x, SURFACE_Y + 1, z + half, Blocks.AIR);
        set(level, x, SURFACE_Y + 2, z + half, Blocks.AIR);
        set(level, x, SURFACE_Y + 1, z, Blocks.CHEST);
        set(level, x + 2, SURFACE_Y + 1, z - 2, Blocks.COBWEB);
    }

    private static void buildTorii(ServerLevel level, int x, int z,
                                   int signX, Style s) {
        // Vermilion torii facing the town, bamboo grove behind it.
        for (int side : new int[]{-3, 3}) {
            for (int y = 1; y <= 7; y++) {
                set(level, x, SURFACE_Y + y, z + side, Blocks.RED_CONCRETE);
            }
        }
        box(level, x, SURFACE_Y + 8, z - 6, x, SURFACE_Y + 8, z + 6,
                Blocks.RED_CONCRETE);
        box(level, x, SURFACE_Y + 9, z - 6, x, SURFACE_Y + 9, z + 6,
                Blocks.DARK_OAK_PLANKS);
        box(level, x, SURFACE_Y + 6, z - 4, x, SURFACE_Y + 6, z + 4,
                Blocks.RED_CONCRETE);
        set(level, x, SURFACE_Y + 7, z, Blocks.DARK_OAK_PLANKS);
        for (int d = -8; d <= 8; d++) { // gravel approach
            set(level, x + d, SURFACE_Y, z, Blocks.GRAVEL);
            set(level, x + d, SURFACE_Y, z + 1, Blocks.GRAVEL);
        }
        for (int[] p : new int[][]{{-2, -5}, {-2, 5}}) { // stone lanterns
            set(level, x + p[0], SURFACE_Y + 1, z + p[1], Blocks.STONE_BRICKS);
            set(level, x + p[0], SURFACE_Y + 2, z + p[1], Blocks.LANTERN);
        }
        Random random = new Random(0xB04B00L + x * 31L + z);
        for (int i = 0; i < 26; i++) { // bamboo grove on the far side
            int bx = x + signX * (3 + random.nextInt(7));
            int bz = z - 8 + random.nextInt(17);
            if (Math.abs(bz - z) <= 1) {
                continue;
            }
            int h = 6 + random.nextInt(5);
            for (int y = 1; y <= h; y++) {
                set(level, bx, SURFACE_Y + y, bz, Blocks.BAMBOO);
            }
        }
    }

    private static void buildJapaneseHouse(ServerLevel level, int x, int z, Style s) {
        int half = 4;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                if (Math.abs(dx) == half || Math.abs(dz) == half) {
                    for (int y = 1; y <= 3; y++) {
                        boolean post = Math.abs(dx) == half && Math.abs(dz) == half;
                        set(level, x + dx, SURFACE_Y + y, z + dz,
                                post ? Blocks.DARK_OAK_LOG
                                        : y == 2 ? Blocks.WHITE_CONCRETE
                                        : Blocks.BAMBOO_PLANKS);
                    }
                }
            }
        }
        // Wide hip roof, two shrinking layers + ridge.
        box(level, x - half - 2, SURFACE_Y + 4, z - half - 2,
                x + half + 2, SURFACE_Y + 4, z + half + 2, Blocks.DARK_OAK_PLANKS);
        box(level, x - half, SURFACE_Y + 5, z - half,
                x + half, SURFACE_Y + 5, z + half, Blocks.DARK_OAK_PLANKS);
        box(level, x - 3, SURFACE_Y + 6, z, x + 3, SURFACE_Y + 6, z,
                Blocks.DARK_OAK_LOG);
        set(level, x, SURFACE_Y + 1, z + half, Blocks.AIR);
        set(level, x, SURFACE_Y + 2, z + half, Blocks.AIR);
        set(level, x, SURFACE_Y + 3, z, Blocks.LANTERN);
        for (int[] p : new int[][]{{-6, 5}, {6, 5}}) {
            set(level, x + p[0], SURFACE_Y + 1, z + p[1], Blocks.STONE_BRICKS);
            set(level, x + p[0], SURFACE_Y + 2, z + p[1], Blocks.LANTERN);
        }
    }

    private static void buildPoisonSwamp(ServerLevel level, int x, int z, Style s) {
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                double d = Math.hypot(dx, dz);
                if (d <= 7) {
                    set(level, x + dx, SURFACE_Y, z + dz,
                            (dx * 3 + dz) % 3 == 0 ? Blocks.SLIME_BLOCK
                                    : Blocks.WATER);
                    set(level, x + dx, SURFACE_Y - 1, z + dz, Blocks.MUD);
                } else if (d <= 9) {
                    set(level, x + dx, SURFACE_Y, z + dz, Blocks.MUD);
                }
            }
        }
        // Mangrove rising from the swamp.
        for (int y = 1; y <= 6; y++) {
            set(level, x, SURFACE_Y + y, z, Blocks.MANGROVE_LOG);
        }
        for (int[] root : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            set(level, x + root[0], SURFACE_Y + 1, z + root[1],
                    Blocks.MANGROVE_ROOTS);
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.hypot(dx, dz) <= 2.4) {
                    set(level, x + dx, SURFACE_Y + 7, z + dz,
                            Blocks.MANGROVE_LEAVES);
                }
            }
        }
        set(level, x, SURFACE_Y + 8, z, Blocks.MANGROVE_LEAVES);
        set(level, x + 5, SURFACE_Y + 1, z + 5, Blocks.BROWN_MUSHROOM);
        set(level, x - 6, SURFACE_Y + 1, z - 4, Blocks.RED_MUSHROOM);
    }

    private static void buildStiltHut(ServerLevel level, int x, int z, Style s) {
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                if (Math.hypot(dx, dz) <= 8) {
                    set(level, x + dx, SURFACE_Y, z + dz,
                            (dx + dz) % 4 == 0 ? Blocks.SLIME_BLOCK
                                    : Blocks.WATER);
                    set(level, x + dx, SURFACE_Y - 1, z + dz, Blocks.MUD);
                }
            }
        }
        for (int[] post : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
            for (int y = 1; y <= 3; y++) {
                set(level, x + post[0], SURFACE_Y + y, z + post[1],
                        Blocks.MANGROVE_LOG);
            }
        }
        box(level, x - 4, SURFACE_Y + 4, z - 4, x + 4, SURFACE_Y + 4, z + 4,
                Blocks.MANGROVE_PLANKS);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (Math.abs(dx) == 3 || Math.abs(dz) == 3) {
                    for (int y = 5; y <= 7; y++) {
                        set(level, x + dx, SURFACE_Y + y, z + dz,
                                y == 6 && dz == 3 ? Blocks.GLASS_PANE
                                        : Blocks.MANGROVE_PLANKS);
                    }
                }
            }
        }
        box(level, x - 4, SURFACE_Y + 8, z - 4, x + 4, SURFACE_Y + 8, z + 4,
                Blocks.MUD_BRICKS);
        box(level, x - 2, SURFACE_Y + 9, z - 2, x + 2, SURFACE_Y + 9, z + 2,
                Blocks.MUD_BRICKS);
        set(level, x, SURFACE_Y + 5, z + 3, Blocks.AIR);
        set(level, x, SURFACE_Y + 6, z + 3, Blocks.AIR);
        for (int step = 0; step < 4; step++) { // block steps up
            set(level, x, SURFACE_Y + 1 + step, z + 7 - step,
                    Blocks.MANGROVE_PLANKS);
        }
        set(level, x + 2, SURFACE_Y + 5, z - 2, Blocks.CAULDRON);
        set(level, x - 2, SURFACE_Y + 5, z - 2, Blocks.SOUL_LANTERN);
    }

    private static void buildMesa(ServerLevel level, int x, int z, Style s) {
        buildCone(level, x, z, 11, 7, new Block[]{Blocks.RED_TERRACOTTA,
                Blocks.ORANGE_TERRACOTTA, Blocks.TERRACOTTA,
                Blocks.WHITE_TERRACOTTA, Blocks.YELLOW_TERRACOTTA});
        for (int dx = -3; dx <= 3; dx++) { // flat top
            for (int dz = -3; dz <= 3; dz++) {
                if (Math.hypot(dx, dz) <= 3) {
                    set(level, x + dx, SURFACE_Y + 8, z + dz,
                            Blocks.RED_TERRACOTTA);
                }
            }
        }
        set(level, x + 6, SURFACE_Y + 1, z + 6, Blocks.DEAD_BUSH);
        set(level, x - 7, SURFACE_Y + 1, z - 5, Blocks.BONE_BLOCK);
    }

    private static void buildFossil(ServerLevel level, int x, int z, Style s) {
        // Giant ribcage: spine arc + ribs, skull at one end.
        for (int d = -7; d <= 7; d++) {
            int y = 5 - Math.abs(d) / 3;
            set(level, x + d, SURFACE_Y + y, z, Blocks.BONE_BLOCK);
            if (d % 2 == 0 && Math.abs(d) <= 6) {
                for (int side : new int[]{-1, 1}) {
                    for (int rib = 1; rib <= 4; rib++) {
                        set(level, x + d, SURFACE_Y + y - rib / 2,
                                z + side * rib, Blocks.BONE_BLOCK);
                    }
                }
            }
        }
        box(level, x + 8, SURFACE_Y + 1, z - 1, x + 10, SURFACE_Y + 3, z + 1,
                Blocks.BONE_BLOCK); // skull
        set(level, x + 10, SURFACE_Y + 2, z, Blocks.COBWEB);
        set(level, x - 8, SURFACE_Y + 1, z + 3, Blocks.BONE_BLOCK);
        set(level, x - 6, SURFACE_Y + 1, z - 4, Blocks.DEAD_BUSH);
    }

    private static void buildVolcano(ServerLevel level, int x, int z,
                                     int signX, Style s) {
        buildCone(level, x, z, 11, 9, new Block[]{Blocks.BASALT,
                Blocks.BLACKSTONE, Blocks.BASALT, Blocks.MAGMA_BLOCK});
        // Crater lake of lava.
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (Math.hypot(dx, dz) <= 3) {
                    set(level, x + dx, SURFACE_Y + 10, z + dz, Blocks.LAVA);
                    set(level, x + dx, SURFACE_Y + 9, z + dz,
                            Blocks.MAGMA_BLOCK);
                }
            }
        }
        // Lava flow down the town-facing slope into a pool
        // (y tracks the cone surface so it stays visible).
        for (int d = 3; d <= 10; d++) {
            int y = Math.max(1, (11 - d) * 9 / 11 + 2);
            set(level, x - signX * d, SURFACE_Y + y, z, Blocks.LAVA);
            set(level, x - signX * d, SURFACE_Y + y - 1, z,
                    Blocks.MAGMA_BLOCK);
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.hypot(dx, dz) <= 2) {
                    set(level, x - signX * 12 + dx, SURFACE_Y, z + dz,
                            Blocks.LAVA);
                    set(level, x - signX * 12 + dx, SURFACE_Y - 1, z + dz,
                            Blocks.MAGMA_BLOCK);
                }
            }
        }
    }

    private static void buildDragonNest(ServerLevel level, int x, int z, Style s) {
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                double d = Math.hypot(dx, dz);
                if (d <= 8) {
                    set(level, x + dx, SURFACE_Y, z + dz, Blocks.BLACKSTONE);
                }
                if (d >= 6.5 && d <= 7.5) { // obsidian nest ring
                    set(level, x + dx, SURFACE_Y + 1, z + dz, Blocks.OBSIDIAN);
                    if ((dx + dz) % 3 == 0) {
                        set(level, x + dx, SURFACE_Y + 2, z + dz,
                                Blocks.OBSIDIAN);
                    }
                }
            }
        }
        set(level, x, SURFACE_Y + 1, z, Blocks.BEDROCK);
        set(level, x, SURFACE_Y + 2, z, Blocks.DRAGON_EGG);
        for (int[] p : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
            set(level, x + p[0], SURFACE_Y + 1, z + p[1], Blocks.BONE_BLOCK);
            set(level, x + p[0], SURFACE_Y + 2, z + p[1], Blocks.END_ROD);
        }
        // Broken shell / bones scattered in the nest.
        set(level, x + 2, SURFACE_Y + 1, z + 1, Blocks.BONE_BLOCK);
        set(level, x - 3, SURFACE_Y + 1, z + 2, Blocks.BONE_BLOCK);
        set(level, x + 1, SURFACE_Y + 1, z - 3, Blocks.MAGMA_BLOCK);
    }

    // ---- landmark features ------------------------------------------

    /** Feature sits in the floor's landmark quadrant (fix197). */
    private static int[] featureCenter(int floor, int cx, int cz) {
        int[] sign = QUADRANT_SIGNS[landmarkQuadrant(floor)];
        int offset = FEATURE_OFFSET * scaleFor(floor);
        return new int[]{cx + sign[0] * offset, cz + sign[1] * offset};
    }

    private static void buildFeature(ServerLevel level, int floor,
                                     int cx, int cz, Style s, Random random) {
        if (floor == 1 || floor == 100 || floor == 47) {
            return; // dedicated builds (47: 思い出の丘, fix435)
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
            case F_CHANNEL -> {
                if (floor == 4) {
                    buildShipyard(level, fx, fz, s);
                } else {
                    buildChannels(level, floor, cx, cz, s);
                }
            }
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


    // ---- fix441: 22層 コラルの村 + 南西ログハウス ----------------

    /** fix441: コラルの村 centre (the fixed transfer gate). */
    private static int[] coralVillageCenter(int cx, int cz) {
        return new int[]{cx, cz + 76};
    }

    /** fix441: SW log-house centre (south shore of the lake). */
    private static int[] coralLogHouseCenter(int cx, int cz) {
        return new int[]{cx - 92, cz + 92};
    }

    /**
     * fix441: floor 22 fixed field. コラルの村 is the main
     * town around the south transfer gate (log houses, market
     * stalls for food / daily goods, a well, small farms,
     * residents); the log house stands alone on the south
     * shore of the big south-west lake near the outer rim,
     * forest and water all around it. A dirt path joins the
     * village to the house along the lake's north shore.
     * Both are 圏内 (isSafeZone); no field monsters spawn on
     * this floor at all (configFor), only the NW labyrinth
     * and its boss room stay hostile.
     */
    private static void buildCoralVillage(ServerLevel level,
                                          int cx, int cz, Style s) {
        int[] v = coralVillageCenter(cx, cz);
        int[] h = coralLogHouseCenter(cx, cz);
        buildCoralLake(level, cx, cz);
        buildCoralForest(level, cx, cz);
        // Village plot: clear, grass, dirt-path cross + plaza.
        for (int dx = -42; dx <= 42; dx++) {
            for (int dz = -42; dz <= 42; dz++) {
                if (Math.hypot(dx, dz) > 42) {
                    continue;
                }
                int x = v[0] + dx;
                int z = v[1] + dz;
                for (int y = 1; y <= 22; y++) {
                    set(level, x, SURFACE_Y + y, z, Blocks.AIR);
                }
                Block ground = Blocks.GRASS_BLOCK;
                if (Math.hypot(dx, dz) <= 10) {
                    ground = (dx + dz) % 2 == 0
                            ? Blocks.OAK_PLANKS : Blocks.SPRUCE_PLANKS;
                } else if (Math.abs(dx) <= 2 || Math.abs(dz) <= 2) {
                    ground = Blocks.DIRT_PATH;
                }
                set(level, x, SURFACE_Y, z, ground);
            }
        }
        // Log houses around the plaza (spruce-log walls).
        int[][] houses = {{-24, -18}, {24, -18}, {-28, 6}, {28, 6},
                {-18, 24}, {18, 24}, {0, -30}};
        for (int i = 0; i < houses.length; i++) {
            buildHouse(level, v[0] + houses[i][0], v[1] + houses[i][1],
                    s, 0, 4, 3, 4);
        }
        // Market stalls (food / daily goods) + well + lamps.
        buildStall(level, v[0] - 13, v[1] - 8, 22);
        buildStall(level, v[0] + 13, v[1] - 8, 24);
        buildStall(level, v[0] - 13, v[1] + 12, 26);
        buildStall(level, v[0] + 13, v[1] + 12, 28);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) == 2) {
                    set(level, v[0] + dx, SURFACE_Y + 1, v[1] - 16 + dz,
                            Blocks.COBBLESTONE);
                } else {
                    set(level, v[0] + dx, SURFACE_Y, v[1] - 16 + dz,
                            Blocks.WATER);
                }
            }
        }
        for (int[] post : new int[][]{{-2, -18}, {2, -18},
                {-2, -14}, {2, -14}}) {
            for (int y = 1; y <= 4; y++) {
                set(level, v[0] + post[0], SURFACE_Y + y,
                        v[1] + post[1], Blocks.SPRUCE_LOG);
            }
        }
        box(level, v[0] - 3, SURFACE_Y + 5, v[1] - 19,
                v[0] + 3, SURFACE_Y + 5, v[1] - 13,
                Blocks.SPRUCE_PLANKS);
        for (int[] lamp : new int[][]{{-8, -8}, {8, -8}, {-8, 8},
                {8, 8}, {-20, 0}, {20, 0}, {0, 18}}) {
            lampPost(level, v[0] + lamp[0], v[1] + lamp[1]);
        }
        // Small farms east / west of the village.
        for (int side : new int[]{-1, 1}) {
            int fx = v[0] + side * 36;
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    set(level, fx + dx, SURFACE_Y, v[1] + dz,
                            dx == 0 ? Blocks.WATER : Blocks.FARMLAND);
                    if (dx != 0 && dz % 2 == 0) {
                        set(level, fx + dx, SURFACE_Y + 1, v[1] + dz,
                                (dx + dz) % 3 == 0 ? Blocks.CARROTS
                                        : Blocks.WHEAT);
                    }
                }
            }
        }
        buildCoralLogHouse(level, h[0], h[1], s);
        buildCoralPath(level, cx, cz);
        // Residents + village cats (ambient, persistent).
        int[][] folks = {{-10, 4}, {10, 4}, {-16, -12}, {16, -12},
                {-6, 16}, {6, 16}};
        for (int[] f : folks) {
            spawnAmbientMob(level, 22, EntityType.VILLAGER,
                    v[0] + f[0], v[1] + f[1], "コラルの村の住民");
        }
        spawnAmbientMob(level, 22, EntityType.CAT,
                v[0] + 4, v[1] + 6, null);
        spawnAmbientMob(level, 22, EntityType.CAT,
                h[0] + 6, h[1] + 8, null);
    }

    /** fix441: the big south-west lake (ellipse, rim-clipped). */
    private static void buildCoralLake(ServerLevel level,
                                       int cx, int cz) {
        int lx = cx - 88;
        int lz = cz + 122;
        for (int dx = -56; dx <= 56; dx++) {
            for (int dz = -34; dz <= 34; dz++) {
                int x = lx + dx;
                int z = lz + dz;
                if (Math.hypot(x - cx, z - cz) > radiusFor(22) - 3) {
                    continue;
                }
                double e = (dx / 52.0) * (dx / 52.0)
                        + (dz / 30.0) * (dz / 30.0);
                if (e > 1.18) {
                    continue;
                }
                for (int y = 1; y <= 22; y++) {
                    set(level, x, SURFACE_Y + y, z, Blocks.AIR);
                }
                if (e <= 1.0) {
                    set(level, x, SURFACE_Y, z, Blocks.WATER);
                    set(level, x, SURFACE_Y - 1, z, Blocks.SAND);
                } else {
                    set(level, x, SURFACE_Y, z, Blocks.SAND);
                }
            }
        }
        for (int[] pad : new int[][]{{-20, -8}, {8, 4}, {-4, 12},
                {24, -4}, {-34, 6}, {14, 14}}) {
            set(level, lx + pad[0], SURFACE_Y + 1, lz + pad[1],
                    Blocks.LILY_PAD);
        }
        // Reeds on the north shore.
        for (int dx = -40; dx <= 40; dx += 4) {
            int dz = (int) Math.round(
                    -30 * Math.sqrt(Math.max(0,
                            1 - (dx / 52.0) * (dx / 52.0))));
            set(level, lx + dx, SURFACE_Y + 1, lz + dz - 1,
                    Blocks.SUGAR_CANE);
            set(level, lx + dx, SURFACE_Y + 2, lz + dz - 1,
                    Blocks.SUGAR_CANE);
        }
    }

    /** fix441: dense forest outside the NW labyrinth / plots. */
    private static void buildCoralForest(ServerLevel level,
                                         int cx, int cz) {
        int[] v = coralVillageCenter(cx, cz);
        int[] h = coralLogHouseCenter(cx, cz);
        Random random = new Random(0xC04A122L);
        for (int i = 0; i < 900; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = 24 + random.nextDouble()
                    * (radiusFor(22) - 30);
            int x = cx + (int) Math.round(Math.cos(angle) * dist);
            int z = cz + (int) Math.round(Math.sin(angle) * dist);
            int dx = x - cx;
            int dz = z - cz;
            double lake = ((x - (cx - 88)) / 56.0)
                    * ((x - (cx - 88)) / 56.0)
                    + ((z - (cz + 122)) / 34.0)
                    * ((z - (cz + 122)) / 34.0);
            if ((dx < 0 && dz < 0) // NW labyrinth quadrant
                    || Math.hypot(x - v[0], z - v[1]) < 46
                    || Math.hypot(x - h[0], z - h[1]) < 24
                    || lake <= 1.25
                    || Math.abs(dx) <= 3 || Math.abs(dz) <= 3
                    || !level.getBlockState(
                            new BlockPos(x, SURFACE_Y, z))
                            .is(Blocks.GRASS_BLOCK)
                    || !level.getBlockState(
                            new BlockPos(x, SURFACE_Y + 1, z)).isAir()) {
                continue;
            }
            Block log = i % 5 == 0 ? Blocks.BIRCH_LOG
                    : i % 3 == 0 ? Blocks.OAK_LOG : Blocks.SPRUCE_LOG;
            Block leaves = log == Blocks.BIRCH_LOG
                    ? Blocks.BIRCH_LEAVES
                    : log == Blocks.OAK_LOG ? Blocks.OAK_LEAVES
                    : Blocks.SPRUCE_LEAVES;
            int height = 5 + random.nextInt(4);
            for (int y = 1; y <= height; y++) {
                set(level, x, SURFACE_Y + y, z, log);
            }
            for (int layer = 0; layer < 3; layer++) {
                int r = 2 - layer;
                int y = SURFACE_Y + height - 1 + layer;
                for (int ox = -r; ox <= r; ox++) {
                    for (int oz = -r; oz <= r; oz++) {
                        if (ox == 0 && oz == 0 && layer < 2) {
                            continue;
                        }
                        if (Math.abs(ox) == r && Math.abs(oz) == r
                                && random.nextBoolean()) {
                            continue;
                        }
                        if (level.getBlockState(
                                new BlockPos(x + ox, y, z + oz))
                                .isAir()) {
                            set(level, x + ox, y, z + oz, leaves);
                        }
                    }
                }
            }
            set(level, x, SURFACE_Y + height + 2, z, leaves);
        }
    }

    /** fix441: the lakeside log house (porch faces the lake). */
    private static void buildCoralLogHouse(ServerLevel level,
                                           int hx, int hz, Style s) {
        int hw = 7;
        int hd = 5;
        int height = 4;
        for (int dx = -hw - 4; dx <= hw + 4; dx++) {
            for (int dz = -hd - 4; dz <= hd + 7; dz++) {
                for (int y = 1; y <= 24; y++) {
                    set(level, hx + dx, SURFACE_Y + y, hz + dz,
                            Blocks.AIR);
                }
                if (Math.abs(dx) > hw || Math.abs(dz) > hd) {
                    if (!level.getBlockState(new BlockPos(
                            hx + dx, SURFACE_Y, hz + dz))
                            .is(Blocks.WATER)) {
                        set(level, hx + dx, SURFACE_Y, hz + dz,
                                Blocks.GRASS_BLOCK);
                    }
                }
            }
        }
        // Floor, log walls, corner posts, windows, south door.
        for (int dx = -hw; dx <= hw; dx++) {
            for (int dz = -hd; dz <= hd; dz++) {
                set(level, hx + dx, SURFACE_Y, hz + dz,
                        Blocks.SPRUCE_PLANKS);
                boolean wall = Math.abs(dx) == hw
                        || Math.abs(dz) == hd;
                if (!wall) {
                    continue;
                }
                boolean corner = Math.abs(dx) == hw
                        && Math.abs(dz) == hd;
                for (int y = 1; y <= height; y++) {
                    Block block = corner || y == 1 || y == height
                            ? Blocks.SPRUCE_LOG : Blocks.SPRUCE_PLANKS;
                    if (y == 2 || y == 3) {
                        if ((Math.abs(dz) == hd
                                && (dx == -4 || dx == 4))
                                || (Math.abs(dx) == hw && dz == 0)) {
                            block = Blocks.GLASS_PANE;
                        }
                    }
                    set(level, hx + dx, SURFACE_Y + y, hz + dz, block);
                }
            }
        }
        for (int y = 1; y <= 2; y++) {
            set(level, hx, SURFACE_Y + y, hz + hd, Blocks.AIR);
        }
        set(level, hx, SURFACE_Y + 3, hz + hd, Blocks.LANTERN);
        // Gabled roof (ridge along x) + stone chimney.
        for (int layer = 0; layer <= hd + 1; layer++) {
            int d = hd + 1 - layer;
            box(level, hx - hw - 1, SURFACE_Y + height + 1 + layer,
                    hz - d, hx + hw + 1,
                    SURFACE_Y + height + 1 + layer, hz + d,
                    Blocks.DARK_OAK_PLANKS);
        }
        for (int y = 1; y <= height + hd + 3; y++) {
            set(level, hx + hw - 1, SURFACE_Y + y, hz - hd + 1,
                    Blocks.COBBLESTONE);
        }
        set(level, hx + hw - 1, SURFACE_Y + height + hd + 4,
                hz - hd + 1, Blocks.CAMPFIRE);
        // South porch deck over the shore, posts + rail.
        for (int dx = -hw; dx <= hw; dx++) {
            for (int dz = hd + 1; dz <= hd + 4; dz++) {
                set(level, hx + dx, SURFACE_Y, hz + dz,
                        Blocks.SPRUCE_PLANKS);
            }
        }
        for (int px : new int[]{-hw, -3, 3, hw}) {
            for (int y = 1; y <= 3; y++) {
                set(level, hx + px, SURFACE_Y + y, hz + hd + 4,
                        Blocks.SPRUCE_LOG);
            }
        }
        box(level, hx - hw, SURFACE_Y + 4, hz + hd + 4,
                hx + hw, SURFACE_Y + 4, hz + hd + 4,
                Blocks.DARK_OAK_PLANKS);
        for (int dx = -hw; dx <= hw; dx++) {
            if (Math.abs(dx) > 1) {
                set(level, hx + dx, SURFACE_Y + 1, hz + hd + 4,
                        Blocks.SPRUCE_FENCE);
            }
        }
        // Interior: beds, table, shelves, fireplace, storage.
        set(level, hx - hw + 1, SURFACE_Y + 1, hz - hd + 1,
                Blocks.RED_BED);
        set(level, hx - hw + 2, SURFACE_Y + 1, hz - hd + 1,
                Blocks.WHITE_BED);
        set(level, hx, SURFACE_Y + 1, hz, Blocks.CRAFTING_TABLE);
        set(level, hx + 2, SURFACE_Y + 1, hz, Blocks.BOOKSHELF);
        set(level, hx + 3, SURFACE_Y + 1, hz, Blocks.BOOKSHELF);
        set(level, hx - 3, SURFACE_Y + 1, hz + 2, Blocks.BARREL);
        set(level, hx + hw - 1, SURFACE_Y + 1, hz - hd + 2,
                Blocks.CAMPFIRE);
        set(level, hx, SURFACE_Y + 1, hz + 2, Blocks.GREEN_CARPET);
        set(level, hx - 4, SURFACE_Y + height, hz, Blocks.LANTERN);
        set(level, hx + 4, SURFACE_Y + height, hz, Blocks.LANTERN);
        // Garden + fence west of the house.
        for (int dx = -hw - 4; dx <= -hw - 2; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                set(level, hx + dx, SURFACE_Y, hz + dz,
                        dz == 0 ? Blocks.WATER : Blocks.FARMLAND);
                if (dz != 0 && dz % 2 == 0) {
                    set(level, hx + dx, SURFACE_Y + 1, hz + dz,
                            Blocks.WHEAT);
                }
            }
        }
    }

    /** fix441: dirt path village -> log house (north shore). */
    private static void buildCoralPath(ServerLevel level,
                                       int cx, int cz) {
        int[] v = coralVillageCenter(cx, cz);
        int[] h = coralLogHouseCenter(cx, cz);
        int steps = 90;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            // Quadratic curve bowing north of the lake.
            double mx = (v[0] + h[0]) / 2.0;
            double mz = Math.min(v[1], h[1]) - 26;
            double x = (1 - t) * (1 - t) * v[0]
                    + 2 * (1 - t) * t * mx + t * t * h[0];
            double z = (1 - t) * (1 - t) * v[1]
                    + 2 * (1 - t) * t * mz + t * t * (h[1] + 9);
            int px = (int) Math.round(x);
            int pz = (int) Math.round(z);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (!level.getBlockState(new BlockPos(
                            px + dx, SURFACE_Y, pz + dz))
                            .is(Blocks.WATER)) {
                        set(level, px + dx, SURFACE_Y, pz + dz,
                                Blocks.DIRT_PATH);
                    }
                    if (level.getBlockState(new BlockPos(
                            px + dx, SURFACE_Y + 1, pz + dz))
                            .is(Blocks.SUGAR_CANE)) {
                        set(level, px + dx, SURFACE_Y + 1, pz + dz,
                                Blocks.AIR);
                        set(level, px + dx, SURFACE_Y + 2, pz + dz,
                                Blocks.AIR);
                    }
                }
            }
            if (i % 15 == 7) {
                lampPost(level, px + 2, pz);
            }
        }
    }

    // ---- fix438: 50層 アルゲード主街区 ------------------------

    /** fix438: Algade town centre = the fixed south gate. */
    static final int ALGADE_R = 48;

    private static int[] algadeCenter(int cx, int cz) {
        return new int[]{cx, cz + 92};
    }

    /** fix437 restore: リンダース town centre (30 blocks
     *  from the gate toward the island centre). The fix437
     *  town builder itself is missing from remote HEAD
     *  (only its NPC placement / floor data landed), which
     *  broke compilation; this restores the position
     *  helpers so リズベット keeps her shop spot. */
    private static int[] lindarthCenter(int cx, int cz) {
        int[] gate = peripheralGateCenter(48, cx, cz);
        double dx = cx - gate[0];
        double dz = cz - gate[1];
        double len = Math.max(1.0, Math.hypot(dx, dz));
        return new int[]{gate[0] + (int) Math.round(dx / len * 30),
                gate[1] + (int) Math.round(dz / len * 30)};
    }

    /** Inside リズベット武具店, behind the counter (fix437):
     *  NPC リズベット's fixed home. */
    public static BlockPos lisbethShopPos() {
        BlockPos c = center(48);
        int[] town = lindarthCenter(c.getX(), c.getZ());
        return new BlockPos(town[0], SURFACE_Y + 1, town[1] - 13);
    }

    /** fix438: エギル's fixed spot behind his shop counter. */
    public static BlockPos egilShopPos() {
        BlockPos c = center(50);
        int[] town = algadeCenter(c.getX(), c.getZ());
        return new BlockPos(town[0] - 6, SURFACE_Y + 1,
                town[1] + 15);
    }

    /** Standing sign with up to four lines (fix438). */
    private static void algadeSign(ServerLevel level, int x, int y,
                                   int z, int rotation,
                                   String... lines) {
        BlockPos pos = new BlockPos(x, y, z);
        level.setBlock(pos, Blocks.SPRUCE_SIGN.defaultBlockState()
                .setValue(StandingSignBlock.ROTATION, rotation), 3);
        if (level.getBlockEntity(pos)
                instanceof SignBlockEntity sign) {
            var text = sign.getFrontText();
            for (int i = 0; i < Math.min(4, lines.length); i++) {
                text = text.setMessage(i,
                        Component.literal(lines[i]));
            }
            sign.setText(text, true);
            sign.setChanged();
        }
    }

    /** Hanging lantern under a roof/eave block (fix438). */
    private static void algadeLantern(ServerLevel level, int x,
                                      int y, int z) {
        level.setBlock(new BlockPos(x, y, z),
                Blocks.LANTERN.defaultBlockState()
                        .setValue(LanternBlock.HANGING, true), 2);
    }

    /**
     * fix438: floor 50 アルゲード, the main town -- a dense,
     * cluttered Chinese-downtown maze of narrow alleys around
     * the fixed south transfer gate: whitewashed houses and
     * shops with red pillars and grey tiled roofs (upturned
     * eaves), market stalls, hanging lanterns and shop banners,
     * a town wall with paifang gates, エギルの店 south-west of
     * the gate plaza (エギル stands behind its counter) and
     * キリトの家. The whole town is 圏内. Built last on a
     * fresh/regenerated floor 50, then the gate plaza is
     * rebuilt on top of the town paving.
     */
    private static void buildAlgade(ServerLevel level, int cx,
                                    int cz) {
        int[] town = algadeCenter(cx, cz);
        int gx = town[0];
        int gz = town[1];
        Random random = new Random(0xA16ADE50L);
        // Clear + pave the town plot. Main avenue runs north
        // from the gate plaza; alleys are the gaps between the
        // building plots below.
        for (int dx = -ALGADE_R; dx <= ALGADE_R; dx++) {
            for (int dz = -ALGADE_R; dz <= ALGADE_R; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > ALGADE_R) {
                    continue;
                }
                int x = gx + dx;
                int z = gz + dz;
                for (int y = 1; y <= 18; y++) {
                    set(level, x, SURFACE_Y + y, z, Blocks.AIR);
                }
                Block ground;
                if (Math.abs(dx) <= 2) {
                    ground = Math.abs(dx) == 2
                            ? Blocks.RED_TERRACOTTA
                            : Blocks.POLISHED_ANDESITE;
                } else if (r > ALGADE_R - 2.5) {
                    ground = Blocks.STONE_BRICKS;
                } else {
                    int hash = Math.floorMod(dx * 31 + dz * 17, 5);
                    ground = hash == 0 ? Blocks.COBBLESTONE
                            : hash == 1 ? Blocks.STONE_BRICKS
                            : Blocks.POLISHED_ANDESITE;
                }
                set(level, x, SURFACE_Y, z, ground);
            }
        }
        // Town wall ring with paifang gates at the cardinals.
        for (int dx = -ALGADE_R; dx <= ALGADE_R; dx++) {
            for (int dz = -ALGADE_R; dz <= ALGADE_R; dz++) {
                double r = Math.hypot(dx, dz);
                if (r < ALGADE_R - 1.5 || r > ALGADE_R) {
                    continue;
                }
                boolean gateGap = (Math.abs(dx) <= 3
                        && Math.abs(dz) > ALGADE_R - 4)
                        || (Math.abs(dz) <= 3
                        && Math.abs(dx) > ALGADE_R - 4);
                if (gateGap) {
                    continue;
                }
                for (int y = 1; y <= 5; y++) {
                    set(level, gx + dx, SURFACE_Y + y, gz + dz,
                            y == 5 ? Blocks.DEEPSLATE_TILES
                                    : Blocks.STONE_BRICKS);
                }
            }
        }
        for (int[] dir : new int[][]{{0, -1}, {0, 1}, {1, 0},
                {-1, 0}}) {
            int px = gx + dir[0] * (ALGADE_R - 1);
            int pz = gz + dir[1] * (ALGADE_R - 1);
            for (int side = -5; side <= 5; side += 10) {
                int x = px + dir[1] * side;
                int z = pz + dir[0] * side;
                for (int y = 1; y <= 9; y++) {
                    set(level, x, SURFACE_Y + y, z,
                            Blocks.RED_CONCRETE);
                }
                set(level, x, SURFACE_Y + 10, z,
                        Blocks.DEEPSLATE_TILES);
            }
            for (int side = -6; side <= 6; side++) {
                int x = px + dir[1] * side;
                int z = pz + dir[0] * side;
                set(level, x, SURFACE_Y + 8, z,
                        Blocks.SPRUCE_PLANKS);
                set(level, x, SURFACE_Y + 9, z,
                        Blocks.DEEPSLATE_TILES);
                if (side == -3 || side == 3) {
                    algadeLantern(level, x, SURFACE_Y + 7, z);
                }
            }
            for (int side = -3; side <= 3; side++) {
                int x = px + dir[1] * side;
                int z = pz + dir[0] * side;
                set(level, x, SURFACE_Y + 11, z,
                        Blocks.DEEPSLATE_TILES);
            }
        }
        algadeSign(level, gx + 4, SURFACE_Y + 1,
                gz - ALGADE_R + 3, 0,
                "第50層", "アルゲード", "主街区", "迷ったら声をかけな");
        // Building plots on a 12-block grid; jitter and varied
        // heights/roofs make the streets feel maze-like.
        String[] shopNames = {"武器屋", "防具屋", "道具屋", "宿屋",
                "食堂", "酒場", "情報屋", "雑貨屋", "薬屋",
                "両替商", "怪しい店", "鍛冶屋"};
        int shopIndex = 0;
        for (int cellX = -42; cellX <= 42; cellX += 12) {
            for (int cellZ = -42; cellZ <= 42; cellZ += 12) {
                double r = Math.hypot(cellX, cellZ);
                if (r > 42 || r < 17) {
                    continue; // wall ring / gate plaza + エギル
                }
                if (cellX == 18 && cellZ == 18) {
                    continue; // キリトの家, built below
                }
                int hx = gx + cellX + random.nextInt(3) - 1;
                int hz = gz + cellZ + random.nextInt(3) - 1;
                int kind = random.nextInt(8);
                if (kind == 6) {
                    buildAlgadeStalls(level, hx, hz, random);
                } else if (kind == 7) {
                    buildAlgadeYard(level, hx, hz, random);
                } else {
                    String name = kind <= 2
                            ? shopNames[shopIndex++
                                    % shopNames.length]
                            : null;
                    buildAlgadeHouse(level, hx, hz, random, name,
                            cellZ > 0);
                }
            }
        }
        // Lantern arches over the main avenue.
        for (int dz : new int[]{-36, -24, 24, 36}) {
            for (int side = -4; side <= 4; side += 8) {
                for (int y = 1; y <= 7; y++) {
                    set(level, gx + side, SURFACE_Y + y, gz + dz,
                            Blocks.RED_CONCRETE);
                }
            }
            for (int dx = -5; dx <= 5; dx++) {
                set(level, gx + dx, SURFACE_Y + 8, gz + dz,
                        Blocks.SPRUCE_PLANKS);
                set(level, gx + dx, SURFACE_Y + 9, gz + dz,
                        Blocks.DEEPSLATE_TILES);
                if (dx == -3 || dx == 0 || dx == 3) {
                    algadeLantern(level, gx + dx, SURFACE_Y + 7,
                            gz + dz);
                }
                if (dx == -5 || dx == 5) {
                    set(level, gx + dx, SURFACE_Y + 10, gz + dz,
                            Blocks.DEEPSLATE_TILES);
                }
            }
        }
        // Street clutter: crates, barrels, lantern poles in
        // the alleys (deterministic, off the main avenue).
        for (int i = 0; i < 90; i++) {
            int dx = random.nextInt(89) - 44;
            int dz = random.nextInt(89) - 44;
            double r = Math.hypot(dx, dz);
            if (r < 10 || r > 45 || Math.abs(dx) <= 4) {
                continue;
            }
            int x = gx + dx;
            int z = gz + dz;
            if (!level.getBlockState(new BlockPos(x,
                    SURFACE_Y + 1, z)).isAir()) {
                continue;
            }
            switch (random.nextInt(4)) {
                case 0 -> set(level, x, SURFACE_Y + 1, z,
                        Blocks.BARREL);
                case 1 -> {
                    set(level, x, SURFACE_Y + 1, z,
                            Blocks.SPRUCE_PLANKS);
                    set(level, x, SURFACE_Y + 2, z,
                            Blocks.BARREL);
                }
                case 2 -> {
                    for (int y = 1; y <= 3; y++) {
                        set(level, x, SURFACE_Y + y, z,
                                Blocks.SPRUCE_FENCE);
                    }
                    set(level, x, SURFACE_Y + 4, z,
                            Blocks.LANTERN);
                }
                default -> set(level, x, SURFACE_Y + 1, z,
                        Blocks.CHEST);
            }
        }
        buildEgilShop(level, gx, gz);
        buildKiritoHome(level, gx + 18, gz + 18);
        SaoMod.LOGGER.info(
                "Aincrad floor 50 アルゲード built at {},{}",
                gx, gz);
    }

    /** One whitewashed downtown house/shop (fix438). */
    private static void buildAlgadeHouse(ServerLevel level,
                                         int hx, int hz,
                                         Random random,
                                         String shopName,
                                         boolean doorNorth) {
        int halfW = 3 + random.nextInt(2);
        int halfD = 3 + random.nextInt(2);
        int height = 4 + random.nextInt(3);
        Block[] walls = {Blocks.WHITE_TERRACOTTA,
                Blocks.ORANGE_TERRACOTTA,
                Blocks.LIGHT_GRAY_TERRACOTTA,
                Blocks.WHITE_CONCRETE};
        Block wall = walls[random.nextInt(walls.length)];
        Block[] roofs = {Blocks.DEEPSLATE_TILES,
                Blocks.DARK_PRISMARINE, Blocks.BROWN_TERRACOTTA,
                Blocks.GRAY_TERRACOTTA};
        Block roof = roofs[random.nextInt(roofs.length)];
        for (int dx = -halfW; dx <= halfW; dx++) {
            for (int dz = -halfD; dz <= halfD; dz++) {
                set(level, hx + dx, SURFACE_Y, hz + dz,
                        Blocks.SPRUCE_PLANKS);
                boolean edge = Math.abs(dx) == halfW
                        || Math.abs(dz) == halfD;
                if (!edge) {
                    continue;
                }
                boolean corner = Math.abs(dx) == halfW
                        && Math.abs(dz) == halfD;
                for (int y = 1; y <= height; y++) {
                    Block block = corner ? Blocks.RED_CONCRETE
                            : wall;
                    if (y == 2 && !corner
                            && (Math.abs(dx) == halfW
                                    ? dz == 0 : dx == 0)) {
                        block = Blocks.GLASS_PANE;
                    }
                    if (y == height) {
                        block = Blocks.SPRUCE_PLANKS;
                    }
                    set(level, hx + dx, SURFACE_Y + y, hz + dz,
                            block);
                }
            }
        }
        // Door toward the gate side + shop sign / banner.
        int doorZ = doorNorth ? hz - halfD : hz + halfD;
        set(level, hx, SURFACE_Y + 1, doorZ, Blocks.AIR);
        set(level, hx, SURFACE_Y + 2, doorZ, Blocks.AIR);
        algadeLantern(level, hx - halfW, SURFACE_Y + height,
                doorZ + (doorNorth ? -1 : 1));
        if (shopName != null) {
            algadeSign(level, hx + 2, SURFACE_Y + 1,
                    doorZ + (doorNorth ? -2 : 2),
                    doorNorth ? 8 : 0, shopName, "アルゲード");
            for (int y = 0; y < 3; y++) {
                set(level, hx + halfW + 1,
                        SURFACE_Y + height - y, doorZ,
                        y % 2 == 0 ? Blocks.RED_WOOL
                                : Blocks.YELLOW_WOOL);
            }
        }
        // Interior bits + ceiling lamp.
        set(level, hx - halfW + 1, SURFACE_Y + 1, hz - halfD + 1,
                random.nextBoolean() ? Blocks.RED_BED
                        : Blocks.BARREL);
        set(level, hx + halfW - 1, SURFACE_Y + 1, hz + halfD - 1,
                Blocks.CRAFTING_TABLE);
        set(level, hx, SURFACE_Y + height, hz, Blocks.LANTERN);
        // Grey tiled roof: overhang, gable layers, ridge,
        // upturned eave corners.
        for (int layer = 0; layer <= halfD; layer++) {
            int d = halfD + 1 - layer;
            box(level, hx - halfW - 1,
                    SURFACE_Y + height + 1 + layer, hz - d,
                    hx + halfW + 1,
                    SURFACE_Y + height + 1 + layer, hz + d, roof);
            if (layer == 0) {
                for (int sx = -1; sx <= 1; sx += 2) {
                    for (int sz = -1; sz <= 1; sz += 2) {
                        set(level, hx + sx * (halfW + 1),
                                SURFACE_Y + height + 2,
                                hz + sz * (halfD + 1), roof);
                    }
                }
            }
        }
        box(level, hx - halfW - 1, SURFACE_Y + height + halfD + 2,
                hz, hx + halfW + 1,
                SURFACE_Y + height + halfD + 2, hz,
                Blocks.DEEPSLATE_TILES);
    }

    /** Market-stall plot (fix438). */
    private static void buildAlgadeStalls(ServerLevel level,
                                          int hx, int hz,
                                          Random random) {
        Block[] canopies = {Blocks.RED_WOOL, Blocks.YELLOW_WOOL,
                Blocks.CYAN_WOOL, Blocks.PURPLE_WOOL,
                Blocks.ORANGE_WOOL};
        for (int sx = -1; sx <= 1; sx += 2) {
            int px = hx + sx * 3;
            Block canopy = canopies[random.nextInt(
                    canopies.length)];
            for (int dx = -2; dx <= 2; dx += 4) {
                for (int dz = -3; dz <= 3; dz += 6) {
                    for (int y = 1; y <= 3; y++) {
                        set(level, px + dx, SURFACE_Y + y,
                                hz + dz, Blocks.SPRUCE_FENCE);
                    }
                }
            }
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    set(level, px + dx, SURFACE_Y + 4, hz + dz,
                            (dx + dz) % 2 == 0 ? canopy
                                    : Blocks.WHITE_WOOL);
                }
            }
            box(level, px - 2, SURFACE_Y + 1, hz - 1,
                    px + 2, SURFACE_Y + 1, hz + 1,
                    Blocks.SPRUCE_PLANKS);
            set(level, px - 2, SURFACE_Y + 2, hz, Blocks.BARREL);
            set(level, px + 2, SURFACE_Y + 2, hz, Blocks.CHEST);
            algadeLantern(level, px, SURFACE_Y + 3, hz - 4);
            algadeLantern(level, px, SURFACE_Y + 3, hz + 4);
        }
    }

    /** Cluttered vacant yard plot (fix438). */
    private static void buildAlgadeYard(ServerLevel level,
                                        int hx, int hz,
                                        Random random) {
        for (int i = 0; i < 14; i++) {
            int x = hx + random.nextInt(9) - 4;
            int z = hz + random.nextInt(9) - 4;
            switch (random.nextInt(5)) {
                case 0 -> set(level, x, SURFACE_Y + 1, z,
                        Blocks.BARREL);
                case 1 -> {
                    set(level, x, SURFACE_Y + 1, z,
                            Blocks.SPRUCE_PLANKS);
                    set(level, x, SURFACE_Y + 2, z,
                            Blocks.SPRUCE_PLANKS);
                }
                case 2 -> set(level, x, SURFACE_Y + 1, z,
                        Blocks.HAY_BLOCK);
                case 3 -> set(level, x, SURFACE_Y + 1, z,
                        Blocks.CHEST);
                default -> set(level, x, SURFACE_Y + 1, z,
                        Blocks.FLOWERING_AZALEA);
            }
        }
        for (int y = 1; y <= 3; y++) {
            set(level, hx, SURFACE_Y + y, hz,
                    Blocks.SPRUCE_FENCE);
        }
        set(level, hx, SURFACE_Y + 4, hz, Blocks.LANTERN);
    }

    /**
     * fix438: エギルの店, south-west of the gate plaza. Open
     * front facing the plaza, counter inside; エギル's fixed
     * home (SaoNpcPlacement) is behind the counter.
     */
    private static void buildEgilShop(ServerLevel level, int gx,
                                      int gz) {
        int x0 = gx - 13;
        int x1 = gx - 1;
        int z0 = gz + 8;
        int z1 = gz + 22;
        int height = 6;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                set(level, x, SURFACE_Y, z, Blocks.SPRUCE_PLANKS);
                boolean edge = x == x0 || x == x1
                        || z == z0 || z == z1;
                if (!edge) {
                    continue;
                }
                boolean corner = (x == x0 || x == x1)
                        && (z == z0 || z == z1);
                for (int y = 1; y <= height; y++) {
                    Block block = corner ? Blocks.RED_CONCRETE
                            : Blocks.WHITE_TERRACOTTA;
                    if (z == z0 && x > x0 + 1 && x < x1 - 1
                            && y <= 3) {
                        block = Blocks.AIR; // open shop front
                    }
                    if (y == 4 && !corner) {
                        block = Blocks.GLASS_PANE;
                    }
                    if (y == height) {
                        block = Blocks.SPRUCE_PLANKS;
                    }
                    set(level, x, SURFACE_Y + y, z, block);
                }
            }
        }
        // Counter across the shop, shelves and stock behind it.
        box(level, x0 + 1, SURFACE_Y + 1, gz + 12,
                x1 - 1, SURFACE_Y + 1, gz + 12,
                Blocks.SPRUCE_PLANKS);
        for (int x = x0 + 1; x <= x1 - 1; x += 2) {
            set(level, x, SURFACE_Y + 2, gz + 12, Blocks.BARREL);
        }
        for (int x = x0 + 1; x <= x1 - 1; x++) {
            set(level, x, SURFACE_Y + 1, z1 - 1,
                    x % 3 == 0 ? Blocks.CHEST : Blocks.BARREL);
            set(level, x, SURFACE_Y + 2, z1 - 1,
                    x % 3 == 1 ? Blocks.BOOKSHELF
                            : Blocks.SPRUCE_PLANKS);
        }
        set(level, x0 + 1, SURFACE_Y + 1, gz + 15, Blocks.ANVIL);
        set(level, x0 + 1, SURFACE_Y + 1, gz + 17,
                Blocks.GRINDSTONE);
        set(level, x1 - 1, SURFACE_Y + 1, gz + 15,
                Blocks.SMITHING_TABLE);
        set(level, x1 - 1, SURFACE_Y + 1, gz + 17,
                Blocks.CRAFTING_TABLE);
        for (int x = x0 + 2; x <= x1 - 2; x += 4) {
            algadeLantern(level, x, SURFACE_Y + height - 1,
                    gz + 10);
            algadeLantern(level, x, SURFACE_Y + height - 1,
                    gz + 18);
        }
        // Big tiled roof with upturned corners.
        int halfD = (z1 - z0) / 2;
        int midZ = (z0 + z1) / 2;
        for (int layer = 0; layer <= halfD; layer++) {
            int d = halfD + 1 - layer;
            box(level, x0 - 1, SURFACE_Y + height + 1 + layer,
                    midZ - d, x1 + 1,
                    SURFACE_Y + height + 1 + layer, midZ + d,
                    Blocks.DEEPSLATE_TILES);
        }
        for (int sx : new int[]{x0 - 1, x1 + 1}) {
            for (int sz : new int[]{z0 - 1, z1 + 1}) {
                set(level, sx, SURFACE_Y + height + 2, sz,
                        Blocks.DEEPSLATE_TILES);
            }
        }
        algadeSign(level, gx - 2, SURFACE_Y + 1, gz + 6, 8,
                "エギルの店", "武器・防具", "買取・販売");
        for (int y = 0; y < 4; y++) {
            set(level, x0 - 1, SURFACE_Y + height - y, z0,
                    y % 2 == 0 ? Blocks.RED_WOOL
                            : Blocks.YELLOW_WOOL);
        }
    }

    /** fix438: キリトの家 in the south-east streets. */
    private static void buildKiritoHome(ServerLevel level,
                                        int hx, int hz) {
        int halfW = 4;
        int halfD = 4;
        int height = 5;
        for (int dx = -halfW; dx <= halfW; dx++) {
            for (int dz = -halfD; dz <= halfD; dz++) {
                set(level, hx + dx, SURFACE_Y, hz + dz,
                        Blocks.DARK_OAK_PLANKS);
                boolean edge = Math.abs(dx) == halfW
                        || Math.abs(dz) == halfD;
                if (!edge) {
                    continue;
                }
                boolean corner = Math.abs(dx) == halfW
                        && Math.abs(dz) == halfD;
                for (int y = 1; y <= height; y++) {
                    Block block = corner
                            ? Blocks.BLACK_CONCRETE
                            : Blocks.WHITE_TERRACOTTA;
                    if (y == 2 && !corner
                            && (Math.abs(dx) == halfW
                                    ? dz == 0 : dx == 0)) {
                        block = Blocks.GLASS_PANE;
                    }
                    if (y == height) {
                        block = Blocks.DARK_OAK_PLANKS;
                    }
                    set(level, hx + dx, SURFACE_Y + y, hz + dz,
                            block);
                }
            }
        }
        set(level, hx - halfW, SURFACE_Y + 1, hz, Blocks.AIR);
        set(level, hx - halfW, SURFACE_Y + 2, hz, Blocks.AIR);
        set(level, hx + halfW - 1, SURFACE_Y + 1, hz - halfD + 1,
                Blocks.BLACK_BED);
        set(level, hx + halfW - 1, SURFACE_Y + 1, hz + halfD - 1,
                Blocks.CHEST);
        set(level, hx, SURFACE_Y + 1, hz,
                Blocks.CRAFTING_TABLE);
        set(level, hx, SURFACE_Y + height, hz, Blocks.LANTERN);
        for (int layer = 0; layer <= halfD; layer++) {
            int d = halfD + 1 - layer;
            box(level, hx - halfW - 1,
                    SURFACE_Y + height + 1 + layer, hz - d,
                    hx + halfW + 1,
                    SURFACE_Y + height + 1 + layer, hz + d,
                    Blocks.DEEPSLATE_TILES);
        }
        algadeSign(level, hx - halfW - 2, SURFACE_Y + 1, hz + 2,
                12, "キリトの家");
        algadeLantern(level, hx - halfW - 1, SURFACE_Y + height,
                hz);
    }

    // ---- fix435: 47層 思い出の丘 -----------------------------------

    /** Stele centre of the floor-47 memory hill. */
    private static int[] memoryHillCenter(int cx, int cz) {
        return featureCenter(47, cx, cz);
    }

    /** Build 思い出の丘 once (fresh floor or retrofit). */
    private static void ensureMemoryHill(ServerLevel level, int floor,
                                         AincradFloorData data) {
        if (floor != 47 || data.hasMemoryHill()
                || data.isGenerated(floor)) { // fix495
            return;
        }
        BlockPos c = center(47);
        int[] hill = memoryHillCenter(c.getX(), c.getZ());
        buildMemoryHill(level, hill[0], hill[1]);
        data.markMemoryHill();
        SaoMod.LOGGER.info(
                "Aincrad floor 47 思い出の丘 built at {},{}",
                hill[0], hill[1]);
    }

    /**
     * Circular flower garden from the reference images: brick
     * cross + ring paths, pink/colourful flower beds, four
     * fountains, cherry trees, a quartz colonnade ring with
     * four entrances, and the monument stele in the centre.
     */
    private static void buildMemoryHill(ServerLevel level,
                                        int hx, int hz) {
        int radius = 26;
        Block[] bedFlowers = {Blocks.PINK_TULIP, Blocks.ALLIUM,
                Blocks.POPPY, Blocks.CORNFLOWER,
                Blocks.OXEYE_DAISY, Blocks.RED_TULIP,
                Blocks.WHITE_TULIP, Blocks.AZURE_BLUET,
                Blocks.LILY_OF_THE_VALLEY, Blocks.DANDELION};
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > radius) {
                    continue;
                }
                int x = hx + dx;
                int z = hz + dz;
                for (int y = 1; y <= 14; y++) {
                    set(level, x, SURFACE_Y + y, z, Blocks.AIR);
                }
                boolean crossPath = Math.abs(dx) <= 2
                        || Math.abs(dz) <= 2;
                boolean ringPath = r >= 15.5 && r <= 18.5;
                boolean dais = r <= 6.5;
                Block ground;
                if (dais) {
                    ground = r <= 3.5 ? Blocks.SMOOTH_QUARTZ
                            : Blocks.QUARTZ_BRICKS;
                } else if (crossPath || ringPath) {
                    ground = (dx + dz) % 7 == 0
                            ? Blocks.MOSSY_STONE_BRICKS
                            : Blocks.BRICKS;
                } else if (r > 24.5) {
                    ground = Blocks.SMOOTH_QUARTZ;
                } else {
                    ground = Blocks.GRASS_BLOCK;
                }
                set(level, x, SURFACE_Y, z, ground);
                if (!dais && !crossPath && !ringPath
                        && r > 7.5 && r < 24.5) {
                    int hash = Math.floorMod(
                            dx * 31 + dz * 17 + dx * dz, 10);
                    if (hash < 7) {
                        Block flower = hash < 3
                                ? Blocks.PINK_TULIP
                                : bedFlowers[Math.floorMod(
                                        dx * 7 + dz * 13,
                                        bedFlowers.length)];
                        set(level, x, SURFACE_Y + 1, z, flower);
                    } else if (hash == 7) {
                        set(level, x, SURFACE_Y + 1, z,
                                Blocks.GRASS);
                    }
                }
            }
        }
        // Colonnade ring (quartz pillars + beam), entrances at
        // the four cardinal paths.
        for (int i = 0; i < 64; i++) {
            double angle = i * Math.PI / 32.0;
            int dx = (int) Math.round(Math.cos(angle) * 25);
            int dz = (int) Math.round(Math.sin(angle) * 25);
            boolean entrance = Math.abs(dx) <= 3 || Math.abs(dz) <= 3;
            if (!entrance) {
                set(level, hx + dx, SURFACE_Y + 6, hz + dz,
                        Blocks.QUARTZ_BRICKS);
                set(level, hx + dx, SURFACE_Y + 7, hz + dz,
                        Blocks.PINK_TERRACOTTA);
            }
            if (i % 4 == 0 && !entrance) {
                for (int y = 1; y <= 5; y++) {
                    set(level, hx + dx, SURFACE_Y + y, hz + dz,
                            Blocks.QUARTZ_PILLAR);
                }
                set(level, hx + dx, SURFACE_Y + 8, hz + dz,
                        Blocks.END_ROD);
            }
        }
        // Entrance arches over the four paths.
        for (int[] dir : new int[][]{{1, 0}, {-1, 0}, {0, 1},
                {0, -1}}) {
            for (int side = -3; side <= 3; side += 6) {
                int px = hx + dir[0] * 25 + dir[1] * side;
                int pz = hz + dir[1] * 25 + dir[0] * side;
                for (int y = 1; y <= 7; y++) {
                    set(level, px, SURFACE_Y + y, pz,
                            Blocks.QUARTZ_PILLAR);
                }
            }
            for (int side = -3; side <= 3; side++) {
                int px = hx + dir[0] * 25 + dir[1] * side;
                int pz = hz + dir[1] * 25 + dir[0] * side;
                set(level, px, SURFACE_Y + 8, pz,
                        Blocks.QUARTZ_BRICKS);
                set(level, px, SURFACE_Y + 9, pz,
                        Blocks.PINK_TERRACOTTA);
            }
            set(level, hx + dir[0] * 25, SURFACE_Y + 10,
                    hz + dir[1] * 25, Blocks.END_ROD);
        }
        // Four fountains between the paths.
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int fx = hx + sx * 11;
                int fz = hz + sz * 11;
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        double r = Math.hypot(dx, dz);
                        if (r > 3.4) {
                            continue;
                        }
                        if (r > 2.4) {
                            set(level, fx + dx, SURFACE_Y + 1,
                                    fz + dz, Blocks.SMOOTH_QUARTZ);
                        } else {
                            set(level, fx + dx, SURFACE_Y,
                                    fz + dz, Blocks.SMOOTH_QUARTZ);
                            set(level, fx + dx, SURFACE_Y + 1,
                                    fz + dz, Blocks.WATER);
                        }
                    }
                }
                set(level, fx, SURFACE_Y + 1, fz,
                        Blocks.QUARTZ_PILLAR);
                set(level, fx, SURFACE_Y + 2, fz,
                        Blocks.QUARTZ_PILLAR);
                set(level, fx, SURFACE_Y + 3, fz,
                        Blocks.SEA_LANTERN);
                set(level, fx, SURFACE_Y + 4, fz, Blocks.WATER);
                set(level, fx, SURFACE_Y + 5, fz, Blocks.END_ROD);
            }
        }
        // Cherry trees around the ring path.
        for (int i = 0; i < 8; i++) {
            double angle = (i + 0.5) * Math.PI / 4.0;
            int tx = hx + (int) Math.round(Math.cos(angle) * 21);
            int tz = hz + (int) Math.round(Math.sin(angle) * 21);
            for (int y = 1; y <= 4; y++) {
                set(level, tx, SURFACE_Y + y, tz,
                        Blocks.CHERRY_LOG);
            }
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    for (int y = 4; y <= 6; y++) {
                        if (Math.abs(dx) == 2 && Math.abs(dz) == 2
                                && y != 5) {
                            continue;
                        }
                        if (dx == 0 && dz == 0 && y == 4) {
                            continue;
                        }
                        set(level, tx + dx, SURFACE_Y + y, tz + dz,
                                Blocks.CHERRY_LEAVES);
                    }
                }
            }
            set(level, tx, SURFACE_Y + 7, tz, Blocks.CHERRY_LEAVES);
        }
        // Monument stele in the centre (touch for プネウマの花).
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) == 2) {
                    set(level, hx + dx, SURFACE_Y + 1, hz + dz,
                            Blocks.QUARTZ_BRICKS);
                }
            }
        }
        for (int side = -2; side <= 2; side += 4) {
            for (int y = 1; y <= 6; y++) {
                set(level, hx + side, SURFACE_Y + y, hz,
                        Blocks.QUARTZ_PILLAR);
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            set(level, hx + dx, SURFACE_Y + 7, hz,
                    Blocks.QUARTZ_BRICKS);
            set(level, hx + dx, SURFACE_Y + 8, hz,
                    Blocks.PINK_TERRACOTTA);
        }
        for (int y = 1; y <= 4; y++) {
            set(level, hx, SURFACE_Y + y, hz,
                    y == 4 ? Blocks.CHISELED_QUARTZ_BLOCK
                            : Blocks.SMOOTH_QUARTZ);
        }
        set(level, hx, SURFACE_Y + 5, hz, Blocks.AMETHYST_CLUSTER);
        set(level, hx, SURFACE_Y + 6, hz, Blocks.END_ROD);
        for (int[] corner : new int[][]{{-4, -4}, {4, -4},
                {-4, 4}, {4, 4}}) {
            set(level, hx + corner[0], SURFACE_Y + 1,
                    hz + corner[1], Blocks.OAK_FENCE);
            set(level, hx + corner[0], SURFACE_Y + 2,
                    hz + corner[1], Blocks.LANTERN);
        }
    }

    private static final String TAG_PNEUMA_DAY =
            "saomod_pneuma_flower_day";

    /** Give one プネウマの花 per in-game day per player. */
    private static boolean claimPneumaFlower(ServerPlayer player,
                                           boolean announce) {
        long day = player.server.overworld().getDayTime() / 24000L;
        if (player.getPersistentData().contains(TAG_PNEUMA_DAY)
                && player.getPersistentData().getLong(TAG_PNEUMA_DAY)
                        == day) {
            if (announce) {
                player.displayClientMessage(Component.literal(
                        "§dプネウマの花は1日1個まで（明日また咲く）"),
                        true);
            }
            return false;
        }
        player.getPersistentData().putLong(TAG_PNEUMA_DAY, day);
        ItemStack flora = new ItemStack(ModItems.PNEUMA_FLOWER.get());
        if (!player.getInventory().add(flora)) {
            player.drop(flora, false);
        }
        player.displayClientMessage(Component.literal(
                "§d思い出の丘の石碑からプネウマの花を手に入れた"),
                true);
        return true;
    }

    /** Touching the stele (proximity, once a second). */
    private static void checkMemoryHillTouch(ServerPlayer player) {
        if (floorAt(player.blockPosition()) != 47) {
            return;
        }
        BlockPos c = center(47);
        int[] hill = memoryHillCenter(c.getX(), c.getZ());
        if (Math.hypot(player.getX() - (hill[0] + 0.5),
                player.getZ() - (hill[1] + 0.5)) <= 3.2
                && Math.abs(player.getY() - (SURFACE_Y + 1)) <= 3) {
            claimPneumaFlower(player, false);
        }
    }

    /** Right-clicking the stele also claims the flower. */
    @SubscribeEvent
    public static void onMemoryHillInteract(
            PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !isAincrad(player.level())
                || floorAt(event.getPos()) != 47) {
            return;
        }
        BlockPos c = center(47);
        int[] hill = memoryHillCenter(c.getX(), c.getZ());
        BlockPos pos = event.getPos();
        if (Math.abs(pos.getX() - hill[0]) <= 2
                && Math.abs(pos.getZ() - hill[1]) <= 2
                && pos.getY() >= SURFACE_Y + 1
                && pos.getY() <= SURFACE_Y + 8) {
            claimPneumaFlower(player, true);
            event.setCanceled(true);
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

    /** Floor 4 shipyard: dock, hull on blocks, mast, crates. */
    private static void buildShipyard(ServerLevel level, int fx, int fz, Style s) {
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                set(level, fx + dx, SURFACE_Y, fz + dz, Blocks.OAK_PLANKS);
            }
        }
        // Hull
        for (int dx = -5; dx <= 5; dx++) {
            int taper = Math.abs(dx) == 5 ? 0 : 1;
            for (int dz = -1 - taper; dz <= 1 + taper; dz++) {
                set(level, fx + dx, SURFACE_Y + 1, fz + dz, Blocks.SPRUCE_PLANKS);
                if (Math.abs(dz) == 1 + taper) {
                    set(level, fx + dx, SURFACE_Y + 2, fz + dz, Blocks.SPRUCE_LOG);
                }
            }
        }
        for (int y = 2; y <= 8; y++) {
            set(level, fx, SURFACE_Y + y, fz, Blocks.OAK_LOG);
        }
        box(level, fx - 2, SURFACE_Y + 7, fz, fx + 2, SURFACE_Y + 7, fz,
                Blocks.WHITE_WOOL);
        set(level, fx - 6, SURFACE_Y + 1, fz + 5, Blocks.BARREL);
        set(level, fx + 6, SURFACE_Y + 1, fz + 5, Blocks.CRAFTING_TABLE);
        set(level, fx + 6, SURFACE_Y + 1, fz - 5, Blocks.BARREL);
    }

    private static void buildChannels(ServerLevel level, int floor, int cx, int cz, Style s) {
        // Water channels along both axes, bridges at the plaza ring.
        for (int d = -radiusFor(floor) + 4; d <= radiusFor(floor) - 4; d++) {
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
        String[] roleNames = {null, null, null, "エルフの斥候", "船大工",
                "墓守", "パズルの案内人", "竹細工師", "牧場主", "鉱夫",
                "城下町の商人"};
        if (floor >= 3 && floor <= 10) {
            // fix307: guide NPC waits by the peripheral gate.
            int[] gate = peripheralGateCenter(floor, cx, cz);
            spawnAmbientMob(level, floor, EntityType.VILLAGER,
                    gate[0] + 4, gate[1] + 4, roleNames[floor]);
        }
        if (floor == 6) {
            // Star-shaped lake in the landmark quadrant (fix197).
            int[] sign = QUADRANT_SIGNS[landmarkQuadrant(floor)];
            int lx = cx + sign[0] * 27 * scaleFor(floor);
            int lz = cz + sign[1] * 27 * scaleFor(floor);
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

    // ---- fix440: 35F ミーシェ + 迷いの森 --------------------------

    /** 迷いの森 grid: 4x3 areas of 36 blocks across the
     *  north-east (the labyrinth / boss room keep the
     *  north-west). Offsets from the island centre. */
    private static final int FOREST_X0 = -6;
    private static final int FOREST_Z0 = -138;
    private static final int FOREST_CELL = 36;
    private static final int FOREST_COLS = 4;
    private static final int FOREST_ROWS = 3;
    /** Giant twisted fir centre offset (east-centre area). */
    private static final int FIR_DX = 84;
    private static final int FIR_DZ = -84;
    /** fix440: ニコラス respawn after a kill (20 minutes). */
    private static final long NICHOLAS_FIR_TIMER_TICKS = 24000L;

    /** Forest area {col, row} containing an offset, or null. */
    private static int[] wanderingForestCell(int dx, int dz) {
        if (dx < FOREST_X0 || dz < FOREST_Z0
                || dx >= FOREST_X0 + FOREST_COLS * FOREST_CELL
                || dz >= FOREST_Z0 + FOREST_ROWS * FOREST_CELL) {
            return null;
        }
        return new int[]{(dx - FOREST_X0) / FOREST_CELL,
                (dz - FOREST_Z0) / FOREST_CELL};
    }

    /**
     * fix440: floor 35 fixed field. South: ミーシェ, the
     * white-wall / red-roof pastoral main town (main street
     * from the fixed south gate, cross street, houses, town
     * hall, windmill, market stalls, well, crop plots and
     * pastures). North-east: 迷いの森, a 4x3 grid of forest
     * areas walled by dense spruce hedges with arch openings
     * (see checkWanderingForest for the connection shuffle),
     * with the giant twisted dead fir in the east-centre area
     * and a clearing under it for 背教者ニコラス. Dirt paths
     * link the town to the forest entrances and to the
     * labyrinth entrance in the north-west.
     */
    private static void buildMisheFloor35(ServerLevel level,
                                          int cx, int cz, Style s) {
        // Clear + re-ground the town and forest rectangles
        // (generic dressing was skipped for this floor, but
        // the island scatter / edge wall may stand here).
        for (int dx = -92; dx <= 142; dx++) {
            for (int dz = -142; dz <= 140; dz++) {
                boolean town = Math.abs(dx) <= 88
                        && dz >= 40 && dz <= 136;
                boolean forest = wanderingForestCell(dx, dz) != null;
                if (!town && !forest) {
                    continue;
                }
                if (Math.hypot(dx, dz) > radiusFor(35) - 2) {
                    continue;
                }
                for (int y = 1; y <= 18; y++) {
                    set(level, cx + dx, SURFACE_Y + y, cz + dz,
                            Blocks.AIR);
                }
                int hash = Math.floorMod(dx * 31 + dz * 17, 11);
                Block ground = forest
                        ? (hash == 0 ? Blocks.MOSS_BLOCK
                                : hash == 1 ? Blocks.COARSE_DIRT
                                : Blocks.PODZOL)
                        : Blocks.GRASS_BLOCK;
                set(level, cx + dx, SURFACE_Y, cz + dz, ground);
            }
        }
        // ---- ミーシェ town ----
        // Main street (gate -> north) + cross street + plaza.
        for (int dz = 36; dz <= 136; dz++) {
            for (int dx = -3; dx <= 3; dx++) {
                set(level, cx + dx, SURFACE_Y, cz + dz,
                        Math.abs(dx) == 3 ? Blocks.COBBLESTONE
                                : Blocks.DIRT_PATH);
            }
        }
        for (int dx = -84; dx <= 84; dx++) {
            for (int dz = 80; dz <= 84; dz++) {
                set(level, cx + dx, SURFACE_Y, cz + dz,
                        dz == 80 || dz == 84 ? Blocks.COBBLESTONE
                                : Blocks.DIRT_PATH);
            }
        }
        for (int dx = -16; dx <= 16; dx++) {
            for (int dz = 110; dz <= 136; dz++) {
                if (Math.abs(dx) <= 3) {
                    continue; // main street stays dirt
                }
                set(level, cx + dx, SURFACE_Y, cz + dz,
                        (dx + dz) % 6 == 0 ? Blocks.STONE_BRICKS
                                : Blocks.COBBLESTONE);
            }
        }
        // White-wall / red-roof houses along the streets.
        int[][] houses = {
                {-14, 54}, {14, 54}, {-28, 66}, {28, 66},
                {-14, 72}, {14, 72}, {-48, 88}, {48, 88},
                {-14, 94}, {14, 94}, {-28, 104}, {28, 104},
                {-64, 66}, {64, 66}, {-64, 116}, {64, 116},
                {-36, 122}, {36, 122}};
        for (int i = 0; i < houses.length; i++) {
            buildHouse(level, cx + houses[i][0], cz + houses[i][1],
                    s, i % 3 == 2 ? 2 : 0, 3 + i % 2, 3, 3 + i % 2);
        }
        // Town hall north of the cross street, red banner.
        buildHouse(level, cx + 22, cz + 50, s, 0, 5, 4, 5);
        set(level, cx + 22, SURFACE_Y + 11, cz + 50,
                Blocks.RED_BANNER);
        set(level, cx + 22, SURFACE_Y + 12, cz + 50,
                Blocks.END_ROD);
        // Windmill west of town.
        buildHouse(level, cx - 70, cz + 90, s, 3, 3, 3, 7);
        for (int d = -6; d <= 6; d++) {
            if (d != 0) {
                set(level, cx - 70 + d, SURFACE_Y + 11, cz + 94,
                        Blocks.WHITE_WOOL);
                set(level, cx - 70, SURFACE_Y + 11 + d, cz + 94,
                        Blocks.WHITE_WOOL);
            }
        }
        // Market stalls + well by the plaza.
        buildStall(level, cx - 12, cz + 116, 1);
        buildStall(level, cx + 12, cz + 116, 4);
        buildStall(level, cx - 12, cz + 128, 6);
        buildStall(level, cx + 12, cz + 128, 2);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                    set(level, cx + 10 + dx, SURFACE_Y + 1,
                            cz + 98 + dz, Blocks.COBBLESTONE);
                } else {
                    set(level, cx + 10 + dx, SURFACE_Y,
                            cz + 98 + dz, Blocks.WATER);
                }
            }
        }
        box(level, cx + 8, SURFACE_Y + 4, cz + 96,
                cx + 12, SURFACE_Y + 4, cz + 100, s.roof);
        // Crop plots + pastures (pastoral 農村).
        buildCrops(level, cx - 52, cz + 58, s);
        buildCrops(level, cx + 52, cz + 58, s);
        buildPasture(level, cx - 52, cz + 108, s);
        buildPasture(level, cx + 52, cz + 108, s);
        // Street lamps + a few oaks.
        for (int dz = 48; dz <= 132; dz += 14) {
            lampPost(level, cx - 5, cz + dz);
            lampPost(level, cx + 5, cz + dz);
        }
        for (int[] tree : new int[][]{{-40, 76}, {40, 76},
                {-76, 100}, {76, 100}, {-20, 132}, {20, 132}}) {
            int x = cx + tree[0];
            int z = cz + tree[1];
            for (int y = 1; y <= 4; y++) {
                set(level, x, SURFACE_Y + y, z, Blocks.OAK_LOG);
            }
            for (int layer = 0; layer < 3; layer++) {
                int r = 2 - layer / 2;
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.abs(dx) == r && Math.abs(dz) == r) {
                            continue;
                        }
                        set(level, x + dx,
                                SURFACE_Y + 4 + layer, z + dz,
                                Blocks.OAK_LEAVES);
                    }
                }
            }
        }
        // Paths: town -> forest south entrances (x=48 / 84)
        // and town -> labyrinth entrance (north-west corner).
        for (int dz = -30; dz <= 44; dz++) {
            for (int dx = 46; dx <= 50; dx++) {
                set(level, cx + dx, SURFACE_Y, cz + dz,
                        dx == 48 ? Blocks.DIRT_PATH
                                : Blocks.GRASS_BLOCK);
            }
        }
        for (int dx = 0; dx <= 50; dx++) {
            set(level, cx + dx, SURFACE_Y, cz + 44,
                    Blocks.DIRT_PATH);
        }
        for (int dz = -6; dz <= 44; dz++) {
            set(level, cx - 12, SURFACE_Y, cz + dz,
                    Blocks.DIRT_PATH);
            set(level, cx - 11, SURFACE_Y, cz + dz,
                    Blocks.DIRT_PATH);
        }
        // ---- 迷いの森 ----
        // Dense spruce trees inside each area (deterministic
        // jittered grid), keeping the fir clearing open.
        for (int col = 0; col < FOREST_COLS; col++) {
            for (int row = 0; row < FOREST_ROWS; row++) {
                int x0 = FOREST_X0 + col * FOREST_CELL;
                int z0 = FOREST_Z0 + row * FOREST_CELL;
                for (int gx = 6; gx < FOREST_CELL - 3; gx += 9) {
                    for (int gz = 6; gz < FOREST_CELL - 3;
                            gz += 9) {
                        int hash = Math.floorMod(
                                (col * 7 + row * 13 + gx * 3 + gz)
                                        * 2654435761L, 5);
                        int tx = x0 + gx + hash - 2;
                        int tz = z0 + gz + (hash * 2) % 5 - 2;
                        if (Math.hypot(tx - FIR_DX, tz - FIR_DZ)
                                <= 13) {
                            continue; // fir clearing
                        }
                        if (Math.hypot(cx + tx, cz + tz)
                                > radiusFor(35) - 6) {
                            continue;
                        }
                        int h = 6 + hash;
                        for (int y = 1; y <= h; y++) {
                            set(level, cx + tx, SURFACE_Y + y,
                                    cz + tz, Blocks.SPRUCE_LOG);
                        }
                        for (int layer = 0; layer < 4; layer++) {
                            int r = 3 - layer / 2;
                            for (int dx = -r; dx <= r; dx++) {
                                for (int dz = -r; dz <= r; dz++) {
                                    if (Math.abs(dx) == r
                                            && Math.abs(dz) == r) {
                                        continue;
                                    }
                                    set(level, cx + tx + dx,
                                            SURFACE_Y + h - 2 + layer,
                                            cz + tz + dz,
                                            Blocks.SPRUCE_LEAVES);
                                }
                            }
                        }
                        set(level, cx + tx, SURFACE_Y + h + 2,
                                cz + tz, Blocks.SPRUCE_LEAVES);
                    }
                }
                // Area signpost at each area centre (unless the
                // fir clearing): fence + lantern, so players can
                // tell areas apart while lost.
                int ccx = x0 + FOREST_CELL / 2;
                int ccz = z0 + FOREST_CELL / 2;
                if (Math.hypot(ccx - FIR_DX, ccz - FIR_DZ) > 13) {
                    set(level, cx + ccx, SURFACE_Y + 1, cz + ccz,
                            Blocks.SPRUCE_FENCE);
                    set(level, cx + ccx, SURFACE_Y + 2, cz + ccz,
                            Blocks.LANTERN);
                }
            }
        }
        // Hedge walls on every grid line (7 high, log posts).
        for (int col = 0; col <= FOREST_COLS; col++) {
            int x = FOREST_X0 + col * FOREST_CELL;
            for (int dz = FOREST_Z0;
                    dz <= FOREST_Z0 + FOREST_ROWS * FOREST_CELL;
                    dz++) {
                if (Math.hypot(x, dz) > radiusFor(35) - 2) {
                    continue;
                }
                for (int y = 1; y <= 7; y++) {
                    set(level, cx + x, SURFACE_Y + y, cz + dz,
                            Math.floorMod(dz, 6) == 0 && y <= 5
                                    ? Blocks.SPRUCE_LOG
                                    : Blocks.SPRUCE_LEAVES);
                }
            }
        }
        for (int row = 0; row <= FOREST_ROWS; row++) {
            int z = FOREST_Z0 + row * FOREST_CELL;
            for (int dx = FOREST_X0;
                    dx <= FOREST_X0 + FOREST_COLS * FOREST_CELL;
                    dx++) {
                if (Math.hypot(dx, z) > radiusFor(35) - 2) {
                    continue;
                }
                for (int y = 1; y <= 7; y++) {
                    set(level, cx + dx, SURFACE_Y + y, cz + z,
                            Math.floorMod(dx, 6) == 0 && y <= 5
                                    ? Blocks.SPRUCE_LOG
                                    : Blocks.SPRUCE_LEAVES);
                }
            }
        }
        // Initial connections: every internal edge open, the
        // south entrances (cols 1-2) and west entrance (row 1)
        // open; north / east rim stays closed. After a minute
        // in an area they shuffle (checkWanderingForest).
        for (int col = 0; col < FOREST_COLS; col++) {
            for (int row = 0; row < FOREST_ROWS; row++) {
                if (col + 1 < FOREST_COLS) {
                    setForestOpening(level, cx, cz, col, row, 3,
                            true);
                }
                if (row + 1 < FOREST_ROWS) {
                    setForestOpening(level, cx, cz, col, row, 1,
                            true);
                }
            }
        }
        setForestOpening(level, cx, cz, 1, FOREST_ROWS - 1, 1,
                true);
        setForestOpening(level, cx, cz, 2, FOREST_ROWS - 1, 1,
                true);
        setForestOpening(level, cx, cz, 0, 1, 2, true);
        // Entrance signposts (south).
        for (int col : new int[]{1, 2}) {
            int x = FOREST_X0 + col * FOREST_CELL + FOREST_CELL / 2;
            int z = FOREST_Z0 + FOREST_ROWS * FOREST_CELL;
            set(level, cx + x - 4, SURFACE_Y + 1, cz + z + 2,
                    Blocks.SPRUCE_FENCE);
            set(level, cx + x - 4, SURFACE_Y + 2, cz + z + 2,
                    Blocks.LANTERN);
            set(level, cx + x + 4, SURFACE_Y + 1, cz + z + 2,
                    Blocks.SPRUCE_FENCE);
            set(level, cx + x + 4, SURFACE_Y + 2, cz + z + 2,
                    Blocks.LANTERN);
        }
        // ---- Giant twisted dead fir + clearing ----
        int fx = cx + FIR_DX;
        int fz = cz + FIR_DZ;
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > 12) {
                    continue;
                }
                for (int y = 1; y <= 30; y++) {
                    set(level, fx + dx, SURFACE_Y + y, fz + dz,
                            Blocks.AIR);
                }
                set(level, fx + dx, SURFACE_Y, fz + dz,
                        r > 10.5 ? Blocks.MOSS_BLOCK
                                : (dx + dz) % 7 == 0
                                        ? Blocks.COARSE_DIRT
                                        : Blocks.PODZOL);
                if (r >= 10.5 && r <= 11.5
                        && Math.floorMod(dx * 3 + dz, 4) == 0) {
                    set(level, fx + dx, SURFACE_Y + 1, fz + dz,
                            Blocks.COBBLESTONE);
                }
            }
        }
        // Twisted trunk: the centre spirals as it rises, thick
        // at the base, bare dead branches, sparse withered
        // leaves, hanging lights (the Christmas-event tree).
        for (int y = 1; y <= 26; y++) {
            int ox = (int) Math.round(Math.sin(y * 0.35) * 2);
            int oz = (int) Math.round(Math.cos(y * 0.30) * 1.5);
            int thick = y <= 6 ? 1 : 0;
            for (int dx = -thick; dx <= thick; dx++) {
                for (int dz = -thick; dz <= thick; dz++) {
                    if (Math.abs(dx) == 1 && Math.abs(dz) == 1
                            && y > 3) {
                        continue;
                    }
                    set(level, fx + ox + dx, SURFACE_Y + y,
                            fz + oz + dz, Blocks.SPRUCE_LOG);
                }
            }
            if (y == 12 || y == 17 || y == 21) {
                int dir = y == 12 ? 1 : -1;
                for (int d = 1; d <= 6; d++) {
                    set(level, fx + ox + dir * d,
                            SURFACE_Y + y + d / 3, fz + oz,
                            Blocks.SPRUCE_LOG);
                    set(level, fx + ox,
                            SURFACE_Y + y + d / 3,
                            fz + oz - dir * d, Blocks.SPRUCE_LOG);
                }
                set(level, fx + ox + dir * 6, SURFACE_Y + y + 1,
                        fz + oz, Blocks.SEA_LANTERN);
                set(level, fx + ox, SURFACE_Y + y + 1,
                        fz + oz - dir * 6, Blocks.REDSTONE_TORCH);
            }
            if (y >= 16 && y % 2 == 0) {
                int r = y < 20 ? 4 : 3;
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.hypot(dx, dz) <= r
                                && Math.floorMod(dx * 7 + dz * 11 + y,
                                        3) != 0) {
                            set(level, fx + ox + dx,
                                    SURFACE_Y + y, fz + oz + dz,
                                    Blocks.SPRUCE_LEAVES);
                        }
                    }
                }
            }
        }
        set(level, fx, SURFACE_Y + 27, fz, Blocks.END_ROD);
        // Roots + old camp dressing in the clearing.
        for (int[] root : new int[][]{{3, 1}, {-3, 2}, {1, -3},
                {-2, -3}, {4, -1}}) {
            set(level, fx + root[0], SURFACE_Y + 1, fz + root[1],
                    Blocks.SPRUCE_LOG);
        }
        set(level, fx - 7, SURFACE_Y + 1, fz + 8,
                Blocks.CAMPFIRE);
        set(level, fx + 7, SURFACE_Y + 1, fz + 7,
                Blocks.BARREL);
        set(level, fx + 8, SURFACE_Y + 1, fz + 6,
                Blocks.CHEST);
    }

    /**
     * fix440: open / close one 迷いの森 area connection.
     * dir: 0=north, 1=south, 2=west, 3=east edge of the area.
     * An opening is a 5-wide, 5-high arch in the hedge; closing
     * fills it back with spruce leaves.
     */
    private static void setForestOpening(ServerLevel level,
                                         int cx, int cz,
                                         int col, int row,
                                         int dir, boolean open) {
        int cellCx = FOREST_X0 + col * FOREST_CELL + FOREST_CELL / 2;
        int cellCz = FOREST_Z0 + row * FOREST_CELL + FOREST_CELL / 2;
        int edgeX = dir == 2 ? FOREST_X0 + col * FOREST_CELL
                : dir == 3 ? FOREST_X0 + (col + 1) * FOREST_CELL
                : cellCx;
        int edgeZ = dir == 0 ? FOREST_Z0 + row * FOREST_CELL
                : dir == 1 ? FOREST_Z0 + (row + 1) * FOREST_CELL
                : cellCz;
        for (int w = -2; w <= 2; w++) {
            int x = cx + edgeX + (dir <= 1 ? w : 0);
            int z = cz + edgeZ + (dir <= 1 ? 0 : w);
            for (int y = 1; y <= 5; y++) {
                // fix495: the hedge mechanism only ever swaps
                // its own spruce leaves with air; a player
                // block in the opening is left alone.
                BlockPos pos = new BlockPos(x, SURFACE_Y + y, z);
                BlockState cur = level.getBlockState(pos);
                if (open ? cur.is(Blocks.SPRUCE_LEAVES)
                        : cur.isAir()) {
                    set(level, x, SURFACE_Y + y, z,
                            open ? Blocks.AIR
                                    : Blocks.SPRUCE_LEAVES);
                }
            }
            // Arch lintel stays either way (air/leaves only).
            for (int y = 6; y <= 7; y++) {
                BlockPos pos = new BlockPos(x, SURFACE_Y + y, z);
                if (level.getBlockState(pos).isAir()) {
                    set(level, x, SURFACE_Y + y, z,
                            Blocks.SPRUCE_LEAVES);
                }
            }
        }
        if (open && level.getBlockState(new BlockPos(
                cx + edgeX, SURFACE_Y, cz + edgeZ))
                .is(Blocks.GRASS_BLOCK)) {
            // fix495: path only over the generated grass.
            set(level, cx + edgeX, SURFACE_Y, cz + edgeZ,
                    Blocks.DIRT_PATH);
        }
    }

    /** fix440: per-player 迷いの森 stay timer {col,row,since}. */
    private static final java.util.Map<java.util.UUID, long[]>
            FOREST_STAY = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * fix440: 迷いの森 connection shuffle. Staying in one
     * forest area for a minute randomises that area's
     * connections (東西南北の連結がランダムにされる): each
     * eligible edge opens / closes at random, at least two
     * stay open so the area never seals shut, the north / east
     * rim never opens, and an opening with a player standing
     * in it is never closed onto them. Runs once a second
     * from onServerTick; the timer resets after each shuffle,
     * so staying put keeps shuffling every minute.
     */
    private static void checkWanderingForest(ServerPlayer player) {
        if (floorAt(player.blockPosition()) != 35
                || player.getY() < SURFACE_Y - 4
                || player.getY() > SURFACE_Y + 20) {
            FOREST_STAY.remove(player.getUUID());
            return;
        }
        BlockPos c = center(35);
        int[] cell = wanderingForestCell(
                player.getBlockX() - c.getX(),
                player.getBlockZ() - c.getZ());
        if (cell == null) {
            FOREST_STAY.remove(player.getUUID());
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        long now = level.getGameTime();
        long[] stay = FOREST_STAY.get(player.getUUID());
        if (stay == null || stay[0] != cell[0]
                || stay[1] != cell[1]) {
            FOREST_STAY.put(player.getUUID(),
                    new long[]{cell[0], cell[1], now});
            return;
        }
        if (now - stay[2] < 1200L) { // one minute in this area
            return;
        }
        stay[2] = now;
        int col = cell[0];
        int row = cell[1];
        java.util.List<Integer> dirs = new ArrayList<>();
        if (row > 0) {
            dirs.add(0);
        }
        dirs.add(1); // south (internal or town-side entrance)
        dirs.add(2); // west (internal or field entrance)
        if (col + 1 < FOREST_COLS) {
            dirs.add(3);
        }
        Random random = new Random(now * 31L
                + player.getUUID().hashCode());
        java.util.Collections.shuffle(dirs, random);
        int openCount = 2 + (dirs.size() > 2
                ? random.nextInt(dirs.size() - 1) : 0);
        for (int i = 0; i < dirs.size(); i++) {
            int dir = dirs.get(i);
            boolean open = i < openCount;
            if (!open) {
                // Never close an opening onto a player in it.
                int cellCx = FOREST_X0 + col * FOREST_CELL
                        + FOREST_CELL / 2;
                int cellCz = FOREST_Z0 + row * FOREST_CELL
                        + FOREST_CELL / 2;
                int edgeX = dir == 2
                        ? FOREST_X0 + col * FOREST_CELL
                        : dir == 3
                                ? FOREST_X0 + (col + 1) * FOREST_CELL
                                : cellCx;
                int edgeZ = dir == 0
                        ? FOREST_Z0 + row * FOREST_CELL
                        : dir == 1
                                ? FOREST_Z0 + (row + 1) * FOREST_CELL
                                : cellCz;
                boolean occupied = false;
                for (ServerPlayer other : level.players()) {
                    if (Math.hypot(other.getX() - (c.getX() + edgeX),
                            other.getZ() - (c.getZ() + edgeZ))
                            <= 3.5) {
                        occupied = true;
                        break;
                    }
                }
                if (occupied) {
                    continue;
                }
            }
            setForestOpening(level, c.getX(), c.getZ(),
                    col, row, dir, open);
        }
        player.sendSystemMessage(Component.literal(
                "§a迷いの森の連結が変わった…"));
        level.playSound(null, player.getX(), player.getY(),
                player.getZ(),
                net.minecraft.sounds.SoundEvents.CHERRY_LEAVES_PLACE,
                net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 0.7F);
        level.sendParticles(
                net.minecraft.core.particles.ParticleTypes
                        .FALLING_SPORE_BLOSSOM,
                player.getX(), player.getY() + 2.0, player.getZ(),
                60, 6.0, 2.0, 6.0, 0.02);
    }

    /**
     * fix440: 背教者ニコラス fixed-spawned under the giant fir
     * in 迷いの森. Like the floor-55 nest ゼーファン it is a
     * field guardian: no TAG_FLOOR, so killing it neither
     * opens the ascension path nor blocks the boss-room
     * ニコラス (that stays the floor-35 boss). It spawns the
     * first time a player comes near and respawns 20 minutes
     * after being killed; checks only run with a player
     * within 80 blocks, so an unloaded fir chunk can never
     * look "empty" and duplicate it.
     */
    private static void ensureNicholasFir(ServerLevel level,
                                          int floor,
                                          AincradFloorData data) {
        if (floor != 35) {
            return;
        }
        BlockPos c = center(35);
        int fx = c.getX() + FIR_DX;
        int fz = c.getZ() + FIR_DZ;
        boolean playerNear = false;
        for (ServerPlayer player : level.players()) {
            if (Math.hypot(player.getX() - fx,
                    player.getZ() - fz) <= 80.0) {
                playerNear = true;
                break;
            }
        }
        if (!playerNear) {
            return;
        }
        long now = level.getGameTime();
        boolean alive = !level.getEntitiesOfClass(BossEntity.class,
                new AABB(c.getX() - 180, SURFACE_Y - 32,
                        c.getZ() - 180, c.getX() + 180,
                        SURFACE_Y + 64, c.getZ() + 180),
                e -> e.isAlive() && e.getPersistentData()
                        .getBoolean(TAG_NICHOLAS_FIR)).isEmpty();
        if (alive) {
            return;
        }
        // Respawn state: 0 = never spawned (spawn at once),
        // -2 = was alive (just died: start the timer),
        // >0 = respawn game time.
        long respawn = data.nicholasFirRespawnAt();
        if (respawn == -2L) {
            data.setNicholasFirRespawnAt(
                    now + NICHOLAS_FIR_TIMER_TICKS);
            return;
        }
        if (respawn > 0L && now < respawn) {
            return;
        }
        BossEntity nicholas = ModEntities.NICHOLAS_RENEGADE.get()
                .create(level);
        if (nicholas == null) {
            return;
        }
        // South of the trunk, facing the clearing entrance.
        nicholas.moveTo(fx + 0.5, SURFACE_Y + 1.0, fz + 9.5,
                180.0F, 0.0F);
        // Same scaling as the boss-room floor boss.
        var health = nicholas.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(Math.max(health.getBaseValue(),
                    180.0 + floor * 14.0));
        }
        var attack = nicholas.getAttribute(
                Attributes.ATTACK_DAMAGE);
        if (attack != null) {
            attack.setBaseValue(Math.max(attack.getBaseValue(),
                    8.0 + floor * 0.28));
        }
        nicholas.setHealth(nicholas.getMaxHealth());
        nicholas.getPersistentData().putBoolean(
                TAG_NICHOLAS_FIR, true);
        nicholas.setPersistenceRequired();
        if (!mobFits(level, nicholas)) {
            return;
        }
        level.addFreshEntity(nicholas);
        data.setNicholasFirRespawnAt(-2L); // was-alive sentinel
        SaoMod.LOGGER.info(
                "Aincrad floor 35 giant-fir nicholas spawned at {},{}"
                        + " (fix440)", fx, fz);
    }

    // ---- fix442: canonical floor themes / towns (source list) --

    static boolean canonical442Floor(int floor) {
        return switch (floor) {
            case 1, 2, 3, 4, 5, 6, 8, 11, 19, 20, 22, 27, 28,
                    35, 39, 47, 48, 49, 50, 55, 56, 57, 59, 61,
                    65, 74, 75, 100 -> true;
            default -> false;
        };
    }

    private static void ensureCanonical442(ServerLevel level,
                                           int floor,
                                           AincradFloorData data) {
        if (!canonical442Floor(floor) || data.hasLayout442(floor)
                || data.isGenerated(floor)) { // fix495
            return;
        }
        BlockPos c = center(floor);
        buildCanonical442(level, floor, c.getX(), c.getZ(),
                styleFor(floor));
        data.markLayout442(floor);
        SaoMod.LOGGER.info(
                "Aincrad floor {} canonical theme/town overlay "
                        + "(fix442) built", floor);
    }

    private static int[] canonSpot(int floor, int cx, int cz,
                                   int kind) {
        int scale = scaleFor(floor);
        List<int[]> settlements = settlementCenters(floor, cx, cz);
        return switch (kind) {
            case 1 -> settlements.size() > 0 ? settlements.get(0)
                    : new int[]{cx - 24 * scale, cz + 18 * scale};
            case 2 -> settlements.size() > 1 ? settlements.get(1)
                    : new int[]{cx + 24 * scale, cz + 18 * scale};
            case 3 -> featureCenter(floor, cx, cz);
            case 4 -> new int[]{cx - 30 * scale, cz - 24 * scale};
            case 5 -> new int[]{cx + 30 * scale, cz - 24 * scale};
            default -> {
                BlockPos gate = arrivalGatePos(floor);
                yield new int[]{gate.getX() + 12, gate.getZ() + 10};
            }
        };
    }

    private static void canonSign(ServerLevel level, int x, int z,
                                  String line1, String line2) {
        BlockPos pos = new BlockPos(x, SURFACE_Y + 1, z);
        level.setBlock(pos, Blocks.OAK_SIGN.defaultBlockState()
                .setValue(StandingSignBlock.ROTATION, 0), 2);
        if (level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            sign.setText(sign.getFrontText()
                    .setMessage(0, Component.literal(line1))
                    .setMessage(1, Component.literal(line2)), true);
            sign.setChanged();
        }
    }

    private static void canonPlot(ServerLevel level, int x, int z,
                                  int r, Block ground) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (Math.hypot(dx, dz) > r) {
                    continue;
                }
                for (int y = 1; y <= 14; y++) {
                    set(level, x + dx, SURFACE_Y + y, z + dz,
                            Blocks.AIR);
                }
                set(level, x + dx, SURFACE_Y, z + dz, ground);
            }
        }
    }

    private static void canonArch(ServerLevel level, int x, int z,
                                  Block mat, Block accent,
                                  String line1, String line2) {
        canonPlot(level, x, z, 6, Blocks.STONE_BRICKS);
        for (int side : new int[]{-3, 3}) {
            box(level, x + side, SURFACE_Y + 1, z,
                    x + side, SURFACE_Y + 5, z, mat);
            set(level, x + side, SURFACE_Y + 6, z, Blocks.LANTERN);
        }
        box(level, x - 3, SURFACE_Y + 5, z, x + 3, SURFACE_Y + 5, z,
                accent);
        set(level, x, SURFACE_Y + 6, z, accent);
        canonSign(level, x, z + 2, line1, line2);
    }

    private static void canonVillage(ServerLevel level, int x, int z,
                                     Style s, String line1,
                                     String line2) {
        canonPlot(level, x, z, 12, s.surface);
        for (int d = -12; d <= 12; d++) {
            set(level, x + d, SURFACE_Y, z, s.road);
            set(level, x, SURFACE_Y, z + d, s.road);
        }
        buildHouse(level, x - 6, z - 5, s, 0, 3, 2, 3);
        buildHouse(level, x + 6, z - 5, s, 1, 3, 2, 3);
        buildHouse(level, x + 6, z + 6, s, 2, 2, 2, 3);
        buildStall(level, x - 5, z + 6, x + z);
        canonSign(level, x, z + 2, line1, line2);
    }

    private static void canonProps(ServerLevel level, int x, int z,
                                   Block prop, int count, int seed) {
        Random random = new Random(0xCA442L + seed * 7919L);
        for (int i = 0; i < count; i++) {
            int dx = random.nextInt(25) - 12;
            int dz = random.nextInt(25) - 12;
            if (Math.hypot(dx, dz) < 3) {
                continue;
            }
            set(level, x + dx, SURFACE_Y + 1, z + dz, prop);
        }
    }

    private static void buildCanonical442(ServerLevel level, int floor,
                                          int cx, int cz, Style s) {
        int[] gate = canonSpot(floor, cx, cz, 0);
        int[] a = canonSpot(floor, cx, cz, 1);
        int[] b = canonSpot(floor, cx, cz, 2);
        int[] f = canonSpot(floor, cx, cz, 3);
        int[] d = canonSpot(floor, cx, cz, 4);
        int[] e = canonSpot(floor, cx, cz, 5);
        switch (floor) {
            case 1 -> { // はじまりの街 + 黒鉄宮/西フィールド/ホルンカ/トールバーナ
                canonArch(level, gate[0], gate[1], Blocks.SANDSTONE,
                        Blocks.TERRACOTTA, "はじまりの街", "主街区");
                canonVillage(level, a[0], a[1], s, "ホルンカ",
                        "アニールブレードのクエスト");
                canonVillage(level, b[0], b[1], s, "トールバーナ",
                        "南ヨーロッパ風の街");
                canonArch(level, f[0], f[1], Blocks.DEEPSLATE_BRICKS,
                        Blocks.IRON_BLOCK, "黒鉄宮",
                        "監獄・蘇生者の間・生命の碑");
                canonProps(level, d[0], d[1], Blocks.OAK_SAPLING, 24, 1);
                canonSign(level, d[0], d[1], "西フィールド",
                        "フレンジーボアの草原");
                canonSign(level, e[0], e[1], "森のフィールド",
                        "迷宮区への道");
            }
            case 2 -> { // 牛 / ウルバス + マロメ + タラン + 体術の高台
                canonArch(level, gate[0], gate[1], Blocks.TERRACOTTA,
                        Blocks.HAY_BLOCK, "ウルバス", "第2層 主街区");
                canonVillage(level, a[0], a[1], s, "マロメ", "南東の村");
                canonVillage(level, b[0], b[1], s, "タラン",
                        "タラン饅頭の村");
                canonProps(level, f[0], f[1], Blocks.HAY_BLOCK, 18, 2);
                canonSign(level, f[0], f[1], "牧草地",
                        "トレンブリング・オックス");
                canonArch(level, d[0], d[1], Blocks.COBBLESTONE,
                        Blocks.OAK_LOG, "高台", "体術クエスト");
            }
            case 3 -> { // 森 / ズムフト + 迷い霧の森 + 黒エルフ野営地 + 女王蜘蛛の洞窟
                canonArch(level, gate[0], gate[1], Blocks.DARK_OAK_LOG,
                        Blocks.MOSS_BLOCK, "ズムフト", "第3層 主街区");
                canonProps(level, a[0], a[1], Blocks.DARK_OAK_SAPLING,
                        36, 3);
                canonSign(level, a[0], a[1], "迷い霧の森",
                        "エルフ戦争クエスト起点");
                canonVillage(level, b[0], b[1], s, "黒エルフの野営地",
                        "天幕・食事・入浴");
                canonArch(level, f[0], f[1], Blocks.COBBLESTONE,
                        Blocks.COBWEB, "女王蜘蛛の洞窟",
                        "ネフィラ・レジーナ");
                canonProps(level, f[0], f[1], Blocks.COBWEB, 20, 33);
            }
            case 4 -> { // 水路の都ロービア + ヨフェル城
                canonArch(level, gate[0], gate[1], Blocks.WHITE_TERRACOTTA,
                        Blocks.BLUE_TERRACOTTA, "ロービア",
                        "第4層 主街区・水の都");
                canonProps(level, a[0], a[1], Blocks.LIGHT_BLUE_STAINED_GLASS, 16, 4);
                canonSign(level, a[0], a[1], "水路", "舟で移動");
                canonArch(level, f[0], f[1], Blocks.DEEPSLATE_BRICKS,
                        Blocks.PURPLE_TERRACOTTA, "ヨフェル城",
                        "黒エルフの城塞");
            }
            case 5 -> { // 遺跡カルルイン + シヤーヤ + マナナレナ + 地下墓地
                canonArch(level, gate[0], gate[1], Blocks.PRISMARINE_BRICKS,
                        Blocks.DARK_PRISMARINE, "カルルイン",
                        "第5層 主街区・遺跡の街");
                canonVillage(level, a[0], a[1], s, "シヤーヤの村",
                        "黒エルフの小村");
                canonVillage(level, b[0], b[1], s, "マナナレナの村",
                        "螺旋状の村");
                canonArch(level, f[0], f[1], Blocks.MOSSY_STONE_BRICKS,
                        Blocks.SOUL_LANTERN, "地下墓地",
                        "アストラル・ゴーレム");
            }
            case 6 -> { // パズル スタキオン + スリバス + ガレ城 + タルファ湖 + ムルツキ
                canonArch(level, gate[0], gate[1], Blocks.SMOOTH_QUARTZ,
                        Blocks.WHITE_CONCRETE, "スタキオン",
                        "第6層 主街区・パズルの街");
                canonVillage(level, a[0], a[1], s, "スリバスの街",
                        "橋の街");
                canonVillage(level, b[0], b[1], s, "ムルツキの村",
                        "ケバブ屋とカレー屋");
                canonArch(level, d[0], d[1], Blocks.DEEPSLATE_BRICKS,
                        Blocks.PURPLE_TERRACOTTA, "ガレ城",
                        "黒エルフの城");
                canonProps(level, f[0], f[1], Blocks.LIGHT_BLUE_STAINED_GLASS, 28, 6);
                canonSign(level, f[0], f[1], "タルファ湖", "星形の湖");
            }
            case 8 -> {
                canonArch(level, gate[0], gate[1], Blocks.OAK_PLANKS,
                        Blocks.BIRCH_PLANKS, "フリーベン",
                        "第8層 主街区");
                canonProps(level, f[0], f[1], Blocks.POPPY, 30, 8);
            }
            case 11 -> {
                canonArch(level, gate[0], gate[1], Blocks.BRICKS,
                        Blocks.STONE_BRICKS, "タフト", "第11層 主街区");
                canonSign(level, a[0], a[1], "月夜の黒猫団",
                        "ホームの街");
            }
            case 19 -> { // ゴーストタウン + グリセルダの墓
                canonArch(level, gate[0], gate[1], Blocks.COBBLESTONE,
                        Blocks.DARK_OAK_PLANKS, "ラーベルグ",
                        "第19層 主街区");
                canonProps(level, f[0], f[1], Blocks.DEAD_BUSH, 24, 19);
                canonPlot(level, d[0], d[1], 4, Blocks.GRASS_BLOCK);
                box(level, d[0], SURFACE_Y + 1, d[1],
                        d[0], SURFACE_Y + 2, d[1], Blocks.STONE_BRICKS);
                canonSign(level, d[0], d[1] + 2, "グリセルダの墓",
                        "黄金林檎");
                canonProps(level, d[0], d[1], Blocks.WHITE_TULIP, 10, 191);
            }
            case 20 -> {
                canonArch(level, gate[0], gate[1], Blocks.OAK_LOG,
                        Blocks.OAK_LEAVES, "ひだまりの森", "第20層");
                canonProps(level, f[0], f[1], Blocks.OAK_SAPLING, 36, 20);
                canonSign(level, a[0], a[1], "昆虫の森",
                        "レベル上げの森");
            }
            case 22 -> canonSign(level, gate[0], gate[1],
                    "コラルの村", "第22層 主街区");
            case 27 -> canonArch(level, gate[0], gate[1],
                    Blocks.STONE_BRICKS, Blocks.DEEPSLATE_BRICKS,
                    "ロンバール", "第27層 迷宮区");
            case 28 -> canonSign(level, gate[0], gate[1],
                    "狼ヶ原", "第28層");
            case 35 -> canonSign(level, gate[0], gate[1],
                    "ミーシェ", "第35層 主街区");
            case 39 -> {
                canonArch(level, gate[0], gate[1], Blocks.OAK_PLANKS,
                        Blocks.HAY_BLOCK, "ノルフィレット",
                        "第39層・田舎町");
                canonProps(level, f[0], f[1], Blocks.WHEAT, 30, 39);
                canonSign(level, a[0], a[1], "血盟騎士団",
                        "旧本部の町");
            }
            case 47 -> {
                canonArch(level, gate[0], gate[1],
                        Blocks.WHITE_TERRACOTTA, Blocks.PINK_TERRACOTTA,
                        "フローリア", "第47層 主街区");
                canonProps(level, a[0], a[1], Blocks.PINK_TULIP, 36, 47);
            }
            case 48 -> canonSign(level, gate[0], gate[1],
                    "リンダース", "第48層 主街区");
            case 49 -> {
                canonArch(level, gate[0], gate[1], Blocks.STONE_BRICKS,
                        Blocks.DEEPSLATE_TILES, "ミュージェン",
                        "第49層 主街区");
                canonSign(level, a[0], a[1], "情報屋アルゴ",
                        "フラグボス情報");
            }
            case 50 -> canonSign(level, gate[0], gate[1],
                    "アルゲード", "第50層 主街区");
            case 55 -> {
                canonArch(level, gate[0], gate[1], Blocks.STONE_BRICKS,
                        Blocks.IRON_BLOCK, "グランザム",
                        "第55層 主街区・鉄の都");
                canonSign(level, a[0], a[1], "迷宮区前",
                        "赤茶の大地");
                canonProps(level, a[0], a[1], Blocks.RED_SAND, 20, 55);
            }
            case 56 -> {
                canonArch(level, gate[0], gate[1], Blocks.STONE_BRICKS,
                        Blocks.COBBLESTONE, "パニの村", "第56層");
                canonArch(level, f[0], f[1], Blocks.STONE_BRICKS,
                        Blocks.IRON_BLOCK, "聖竜連合本部",
                        "丘の上の要塞");
            }
            case 57 -> {
                canonArch(level, gate[0], gate[1], Blocks.SANDSTONE,
                        Blocks.ORANGE_TERRACOTTA, "マーテン",
                        "第57層 主街区");
                canonSign(level, a[0], a[1], "観光の街",
                        "プレイヤーで賑わう");
            }
            case 59 -> {
                canonArch(level, gate[0], gate[1], Blocks.OAK_PLANKS,
                        Blocks.HAY_BLOCK, "ダナク", "第59層 主街区");
                canonProps(level, f[0], f[1], Blocks.GRASS, 30, 59);
            }
            case 61 -> {
                canonArch(level, gate[0], gate[1], Blocks.SMOOTH_QUARTZ,
                        Blocks.POLISHED_DIORITE, "セルムブルグ",
                        "第61層 主街区・城塞都市");
                canonSign(level, a[0], a[1], "アスナの私邸",
                        "白亜の花崗岩の家々");
            }
            case 65 -> {
                canonArch(level, gate[0], gate[1],
                        Blocks.DEEPSLATE_BRICKS, Blocks.BLACKSTONE,
                        "古城迷宮", "第65層・ホラー");
                canonProps(level, gate[0], gate[1], Blocks.COBWEB,
                        16, 65);
            }
            case 74 -> canonSign(level, gate[0], gate[1],
                    "カームデット", "第74層 主街区");
            case 75 -> canonSign(level, gate[0], gate[1],
                    "コリニア", "第75層 主街区");
            case 100 -> canonSign(level, gate[0], gate[1],
                    "紅玉宮", "第100層");
            default -> { }
        }
    }


    // ---- fix437: 48層 リンダース主街区 ---------------------------

    private static void ensureLindarth(ServerLevel level, int floor,
                                       AincradFloorData data) {
        if (floor != 48 || data.hasLindarth()
                || data.isGenerated(floor)) { // fix495
            return;
        }
        BlockPos c = center(48);
        int[] town = lindarthCenter(c.getX(), c.getZ());
        buildLindarth(level, town[0], town[1], styleFor(48));
        data.markLindarth();
        SaoMod.LOGGER.info(
                "Aincrad floor 48 リンダース built at {},{}",
                town[0], town[1]);
    }

    private static void townSign(ServerLevel level, int x, int z,
                                 String line1, String line2) {
        BlockPos pos = new BlockPos(x, SURFACE_Y + 1, z);
        level.setBlock(pos, Blocks.OAK_SIGN.defaultBlockState()
                .setValue(StandingSignBlock.ROTATION, 0), 2);
        if (level.getBlockEntity(pos)
                instanceof SignBlockEntity sign) {
            sign.setText(sign.getFrontText()
                    .setMessage(0, Component.literal(line1))
                    .setMessage(1, Component.literal(line2)), true);
            sign.setChanged();
        }
    }

    private static void townTree(ServerLevel level, int x, int z) {
        for (int y = 1; y <= 4; y++) {
            set(level, x, SURFACE_Y + y, z, Blocks.OAK_LOG);
        }
        for (int dy = 3; dy <= 5; dy++) {
            int r = dy == 5 ? 1 : 2;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx == 0 && dz == 0 && dy < 5) {
                        continue;
                    }
                    if (Math.abs(dx) == r && Math.abs(dz) == r
                            && (x + z + dy) % 2 == 0) {
                        continue;
                    }
                    set(level, x + dx, SURFACE_Y + dy, z + dz,
                            Blocks.OAK_LEAVES);
                }
            }
        }
    }

    /**
     * リンダース, the floor-48 main town: a peaceful waterwheel
     * town -- plaza with a fountain, a channel with four
     * waterwheels and bridges along the south side, houses and
     * stalls around the plaza, and リズベット武具店 on the north
     * side of the plaza (NPC リズベット inside, with her anvil
     * and furnace). The whole town disc is 圏内 (isSafeZone).
     */
    private static void buildLindarth(ServerLevel level, int tx,
                                      int tz, Style s) {
        int radius = 27;
        // Clear the town disc back to open grass first (one-time
        // retrofit overwrites whatever stood here).
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (Math.hypot(dx, dz) > radius) {
                    continue;
                }
                for (int y = 1; y <= 16; y++) {
                    set(level, tx + dx, SURFACE_Y + y, tz + dz,
                            Blocks.AIR);
                }
                set(level, tx + dx, SURFACE_Y, tz + dz,
                        Blocks.GRASS_BLOCK);
            }
        }
        // Plaza + main streets (east-west and north-south).
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > radius) {
                    continue;
                }
                boolean plaza = r <= 9;
                boolean street = (Math.abs(dz) <= 2 && Math.abs(dx) <= 24)
                        || (Math.abs(dx) <= 2 && dz >= -8 && dz <= 24);
                if (plaza || street) {
                    set(level, tx + dx, SURFACE_Y, tz + dz,
                            (dx + dz) % 2 == 0 ? Blocks.COBBLESTONE
                                    : Blocks.STONE_BRICKS);
                }
            }
        }
        // Fountain in the middle of the plaza.
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                double r = Math.hypot(dx, dz);
                if (r <= 3.2) {
                    set(level, tx + dx, SURFACE_Y + 1, tz + dz,
                            r > 2.2 ? Blocks.STONE_BRICKS
                                    : Blocks.WATER);
                }
            }
        }
        set(level, tx, SURFACE_Y + 1, tz, Blocks.QUARTZ_PILLAR);
        set(level, tx, SURFACE_Y + 2, tz, Blocks.QUARTZ_PILLAR);
        set(level, tx, SURFACE_Y + 3, tz, Blocks.WATER);
        // Channel along the south side, bridges and fences.
        for (int dx = -24; dx <= 24; dx++) {
            for (int dz = 13; dz <= 16; dz++) {
                set(level, tx + dx, SURFACE_Y, tz + dz, Blocks.WATER);
                set(level, tx + dx, SURFACE_Y - 1, tz + dz,
                        Blocks.SAND);
            }
            set(level, tx + dx, SURFACE_Y, tz + 12,
                    Blocks.GRAVEL);
            set(level, tx + dx, SURFACE_Y, tz + 17,
                    Blocks.GRAVEL);
            boolean bridge = Math.abs(dx) <= 2
                    || Math.abs(Math.abs(dx) - 17) <= 1;
            if (!bridge && dx % 2 == 0) {
                set(level, tx + dx, SURFACE_Y + 1, tz + 12,
                        Blocks.OAK_FENCE);
                set(level, tx + dx, SURFACE_Y + 1, tz + 17,
                        Blocks.OAK_FENCE);
            }
            if (bridge) {
                for (int dz = 12; dz <= 17; dz++) {
                    set(level, tx + dx, SURFACE_Y + 1, tz + dz,
                            Blocks.OAK_PLANKS);
                }
            }
        }
        // 水車はそこらかしこに: four wheels along the channel
        // (plus the older channel wheel elsewhere on the floor).
        for (int wx : new int[]{-20, -7, 9, 21}) {
            buildWaterwheel(level, tx + wx, tz + 14, s);
        }
        // リズベット武具店 on the north side of the plaza.
        buildLisbethShop(level, tx, tz - 13);
        townSign(level, tx + 4, tz - 6, "リズベット", "武具店");
        townSign(level, tx + 4, tz + 9, "リンダース", "第48層 主街区");
        // Houses around the plaza and across the channel.
        buildHouse(level, tx - 17, tz - 11, s, 0, 4, 3, 4);
        buildHouse(level, tx + 17, tz - 11, s, 2, 4, 3, 4);
        buildHouse(level, tx - 19, tz + 3, s, 0, 3, 3, 3);
        buildHouse(level, tx + 19, tz + 3, s, 1, 3, 3, 3);
        buildHouse(level, tx - 12, tz + 22, s, 0, 3, 2, 3);
        buildHouse(level, tx + 12, tz + 22, s, 2, 3, 2, 3);
        buildStall(level, tx - 9, tz + 7, 48);
        buildStall(level, tx + 9, tz + 7, 49);
        // Lamps, trees, flowers: のどかな風景.
        lampPost(level, tx - 8, tz - 8);
        lampPost(level, tx + 8, tz - 8);
        lampPost(level, tx - 8, tz + 8);
        lampPost(level, tx + 8, tz + 8);
        lampPost(level, tx - 14, tz + 11);
        lampPost(level, tx + 14, tz + 11);
        townTree(level, tx - 24, tz - 16);
        townTree(level, tx + 24, tz - 16);
        townTree(level, tx - 9, tz - 21);
        townTree(level, tx + 9, tz - 21);
        townTree(level, tx - 24, tz + 21);
        townTree(level, tx + 24, tz + 21);
        Block[] flowers = {Blocks.POPPY, Blocks.DANDELION,
                Blocks.CORNFLOWER, Blocks.OXEYE_DAISY,
                Blocks.ALLIUM, Blocks.AZURE_BLUET};
        Random random = new Random(0x481DA27L);
        for (int i = 0; i < 90; i++) {
            int dx = random.nextInt(51) - 25;
            int dz = random.nextInt(51) - 25;
            if (Math.hypot(dx, dz) > 26 || Math.abs(dx) <= 3
                    || Math.abs(dz) <= 3 || (dz >= 11 && dz <= 18)
                    || Math.hypot(dx, dz) <= 10) {
                continue;
            }
            BlockPos pos = new BlockPos(tx + dx, SURFACE_Y + 1,
                    tz + dz);
            if (level.getBlockState(pos).isAir()
                    && level.getBlockState(pos.below())
                            .is(Blocks.GRASS_BLOCK)) {
                set(level, pos.getX(), pos.getY(), pos.getZ(),
                        flowers[random.nextInt(flowers.length)]);
            }
        }
    }

    /**
     * リズベット武具店: two-storey smithy facing the plaza
     * (south), with リズベットの金床 and リズベットの炉 inside
     * against the north wall, a counter, and NPC リズベット's
     * fixed spot behind it (lisbethShopPos).
     */
    private static void buildLisbethShop(ServerLevel level, int sx,
                                         int sz) {
        int halfW = 7;
        int halfD = 5;
        int height = 5;
        for (int dx = -halfW; dx <= halfW; dx++) {
            for (int dz = -halfD; dz <= halfD; dz++) {
                set(level, sx + dx, SURFACE_Y, sz + dz,
                        Blocks.SPRUCE_PLANKS);
                boolean wall = Math.abs(dx) == halfW
                        || Math.abs(dz) == halfD;
                if (!wall) {
                    continue;
                }
                boolean corner = Math.abs(dx) == halfW
                        && Math.abs(dz) == halfD;
                for (int y = 1; y <= height; y++) {
                    Block block = corner ? Blocks.SPRUCE_LOG
                            : y <= 2 ? Blocks.STONE_BRICKS
                                    : Blocks.OAK_PLANKS;
                    // Windows: front and sides, upper floor.
                    boolean window = y >= 3 && y <= 4
                            && ((dz == halfD && Math.abs(dx) >= 3
                                            && Math.abs(dx) <= 5)
                                    || (Math.abs(dx) == halfW
                                            && Math.abs(dz) <= 2));
                    set(level, sx + dx, SURFACE_Y + y, sz + dz,
                            window ? Blocks.GLASS_PANE : block);
                }
            }
        }
        // Gable roof (ridge along x) with overhang.
        for (int layer = 0; layer <= halfD + 1; layer++) {
            int d = halfD + 1 - layer;
            if (d < 0) {
                break;
            }
            box(level, sx - halfW - 1, SURFACE_Y + height + 1 + layer,
                    sz - d, sx + halfW + 1,
                    SURFACE_Y + height + 1 + layer, sz + d,
                    Blocks.SPRUCE_PLANKS);
        }
        // Doorway (south, facing the plaza) + step + banners.
        for (int y = 1; y <= 3; y++) {
            set(level, sx, SURFACE_Y + y, sz + halfD, Blocks.AIR);
            set(level, sx + 1, SURFACE_Y + y, sz + halfD,
                    Blocks.AIR);
        }
        set(level, sx, SURFACE_Y, sz + halfD + 1,
                Blocks.STONE_BRICKS);
        set(level, sx + 1, SURFACE_Y, sz + halfD + 1,
                Blocks.STONE_BRICKS);
        set(level, sx - 2, SURFACE_Y + 4, sz + halfD + 1,
                Blocks.RED_BANNER);
        set(level, sx + 3, SURFACE_Y + 4, sz + halfD + 1,
                Blocks.RED_BANNER);
        // Interior: red carpet from the door to the counter.
        for (int dz = 3; dz <= halfD - 1; dz++) {
            set(level, sx, SURFACE_Y + 1, sz + dz,
                    Blocks.RED_CARPET);
            set(level, sx + 1, SURFACE_Y + 1, sz + dz,
                    Blocks.RED_CARPET);
        }
        // Counter across the shop (NPC stands behind it).
        for (int dx = -4; dx <= 4; dx++) {
            set(level, sx + dx, SURFACE_Y + 1, sz + 2,
                    Blocks.SPRUCE_PLANKS);
            set(level, sx + dx, SURFACE_Y + 2, sz + 2,
                    Blocks.OAK_SLAB);
        }
        // リズベットの金床 + リズベットの炉 against the north
        // wall, furnace facing into the shop.
        // fix489: her own リズベット variants in the shop.
        set(level, sx - 4, SURFACE_Y + 1, sz - halfD + 1,
                ModBlocks.LISBETH_FORGE_TABLE.get());
        level.setBlock(new BlockPos(sx + 4, SURFACE_Y + 1,
                sz - halfD + 1),
                ModBlocks.LISBETH_FORGE_FURNACE.get().defaultBlockState()
                        .setValue(
                                net.minecraft.world.level.block
                                        .HorizontalDirectionalBlock.FACING,
                                Direction.SOUTH),
                2);
        // Smithy props: grindstone, smithing table, barrels,
        // chest, crafting table, lanterns.
        set(level, sx - 6, SURFACE_Y + 1, sz - 2,
                Blocks.GRINDSTONE);
        set(level, sx + 6, SURFACE_Y + 1, sz - 2,
                Blocks.SMITHING_TABLE);
        set(level, sx - 6, SURFACE_Y + 1, sz + 3, Blocks.BARREL);
        set(level, sx - 6, SURFACE_Y + 2, sz + 3, Blocks.BARREL);
        set(level, sx + 6, SURFACE_Y + 1, sz + 3, Blocks.CHEST);
        set(level, sx + 6, SURFACE_Y + 1, sz, Blocks.CRAFTING_TABLE);
        set(level, sx - 3, SURFACE_Y + height, sz, Blocks.LANTERN);
        set(level, sx + 3, SURFACE_Y + height, sz, Blocks.LANTERN);
        set(level, sx, SURFACE_Y + height, sz - 3, Blocks.LANTERN);
    }


    // ---- canonical landmarks ----------------------------------------

    private static void buildLandmark(ServerLevel level, int floor,
                                      int cx, int cz, Style s, Random random) {
        switch (floor) {
            case 1 -> buildFloor1(level, cx, cz, s);
            case 2 -> {
                buildMesaRing(level, cx, cz, s);
                // Martial-arts dojo on the high ground + cake stall.
                buildHouse(level, cx - 30, cz - 8, s, 1, 4, 3, 4);
                set(level, cx - 30, SURFACE_Y + 6, cz - 8, Blocks.RED_BANNER);
                buildStall(level, cx + 10, cz + 10, 2);
            }
            case 3 -> {
                // Three giant trees around Zumfut + spider cave mouth.
                buildGiantTree(level, cx - 24, cz + 20, s);
                buildGiantTree(level, cx + 24, cz + 22, s);
                // Dark-elf camp: dark tents south-west of the town.
                buildStall(level, cx - 30, cz + 30, 7);
                buildStall(level, cx - 20, cz + 34, 5);
                set(level, cx - 25, SURFACE_Y + 1, cz + 32, Blocks.CAMPFIRE);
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
            case 5 -> buildCatacomb(level, cx - 27, cz + 27, s);
            case 6 -> {
                buildPuzzleCubes(level, cx, cz, s, random);
                buildCastle(level, cx - 32, cz - 22, darkStyle(s), true); // ガレ城
                buildStall(level, cx + 36, cz, 6); // ラクダの村
                buildStall(level, cx + 30, cz + 12, 4);
            }
            case 7 -> { // waterfall cliff + bamboo grove (fix217)
                int[] fc = featureCenter(floor, cx, cz);
                for (int dx = -10; dx <= 10; dx++) {
                    int h = 10 - Math.abs(dx) / 2;
                    for (int y = 1; y <= h; y++) {
                        set(level, fc[0] + dx, SURFACE_Y + y, fc[1] - 12,
                                y % 3 == 0 ? Blocks.MOSSY_COBBLESTONE
                                        : Blocks.STONE);
                    }
                    if (Math.abs(dx) <= 2) {
                        for (int y = 1; y <= h; y++) {
                            set(level, fc[0] + dx, SURFACE_Y + y,
                                    fc[1] - 11, Blocks.WATER);
                        }
                    }
                }
                for (int i = 0; i < 14; i++) {
                    int bx = fc[0] - 16 + (i * 5) % 32;
                    int bz = fc[1] + 8 + (i * 7) % 14;
                    for (int y = 1; y <= 5 + i % 4; y++) {
                        set(level, bx, SURFACE_Y + y, bz, Blocks.BAMBOO);
                    }
                }
            }
            case 8 -> { // windmill + pasture fences (fix217)
                int[] fc = featureCenter(floor, cx, cz);
                buildHouse(level, fc[0], fc[1], s, 3, 3, 3, 7);
                for (int d = -6; d <= 6; d++) {
                    if (d != 0) {
                        set(level, fc[0] + d, SURFACE_Y + 11, fc[1] + 4,
                                Blocks.WHITE_WOOL);
                        set(level, fc[0], SURFACE_Y + 11 + d, fc[1] + 4,
                                Blocks.WHITE_WOOL);
                    }
                }
                buildPasture(level, fc[0] + 18, fc[1] + 14, s);
                buildCrops(level, fc[0] - 18, fc[1] + 14, s);
            }
            case 9 -> { // crystal cavern mouth (fix217)
                int[] fc = featureCenter(floor, cx, cz);
                for (int dx = -9; dx <= 9; dx++) {
                    for (int dz = -7; dz <= 7; dz++) {
                        double r = Math.hypot(dx / 1.3, dz);
                        if (r > 7) {
                            continue;
                        }
                        int h = 4 + (int) (7 - r);
                        for (int y = 1; y <= h; y++) {
                            set(level, fc[0] + dx, SURFACE_Y + y, fc[1] + dz,
                                    (dx + dz + y) % 9 == 0
                                            ? Blocks.AMETHYST_BLOCK
                                            : Blocks.DEEPSLATE);
                        }
                    }
                }
                box(level, fc[0] - 2, SURFACE_Y + 1, fc[1] + 4,
                        fc[0] + 2, SURFACE_Y + 4, fc[1] + 7, Blocks.AIR);
                set(level, fc[0] - 3, SURFACE_Y + 2, fc[1] + 6,
                        Blocks.AMETHYST_CLUSTER);
                set(level, fc[0] + 3, SURFACE_Y + 2, fc[1] + 6,
                        Blocks.SOUL_LANTERN);
            }
            case 10 -> { // 千蛇城: castle + snake statues (fix217)
                int[] fc = featureCenter(floor, cx, cz);
                buildCastle(level, fc[0], fc[1], s, false);
                for (int side = -1; side <= 1; side += 2) {
                    int sx = fc[0] + side * 14;
                    int sz = fc[1] + 16;
                    for (int y = 1; y <= 3; y++) {
                        set(level, sx, SURFACE_Y + y, sz, Blocks.MOSSY_COBBLESTONE);
                    }
                    for (int i = 0; i < 5; i++) {
                        set(level, sx + side * i, SURFACE_Y + 4 + i / 2,
                                sz - i, Blocks.GREEN_CONCRETE);
                    }
                    set(level, sx + side * 5, SURFACE_Y + 7, sz - 5,
                            Blocks.GREEN_CONCRETE);
                    set(level, sx + side * 5, SURFACE_Y + 7, sz - 6,
                            Blocks.REDSTONE_TORCH);
                }
            }
            case 35 -> { } // fix440: ミーシェ + 迷いの森: buildMisheFloor35
            case 47 -> { } // 思い出の丘: ensureMemoryHill (fix435)
            case 55 -> { } // 西の山: buildWestSnowMountain last (fix436)
            case 57 -> { // fountain
                buildPond(level, cx + 18, cz + 18, 4, s);
                set(level, cx + 18, SURFACE_Y + 1, cz + 18, Blocks.QUARTZ_PILLAR);
                set(level, cx + 18, SURFACE_Y + 2, cz + 18, Blocks.SEA_LANTERN);
            }
            // fix307: no centre colonnade off the main town.
            // fix436: 75 Roman town / 100 whole-floor palace
            // are dedicated builders (see ensureFloor).
            case 75, 100 -> { }
            default -> { }
        }
    }


    /**
     * fix217 (floors 2-10 batch, fix287 extends to 11-20): two
     * outer settlements in the
     * landmark quadrant so the 4x island has destinations beyond
     * the centre town. Built before the outer districts, whose
     * plotClear check then avoids them. Flavour props per floor.
     */
    private static void buildFloorSettlements(ServerLevel level, int floor,
                                              int cx, int cz, Style s) {
        int[] sign = QUADRANT_SIGNS[landmarkQuadrant(floor)];
        // fix330: same centres the safe-zone check uses (closer
        // spots on radius-80 floors 21-100).
        List<int[]> spots = settlementCenters(floor, cx, cz);
        Block banner = switch (floor) {
            case 2 -> Blocks.BROWN_BANNER;
            case 3 -> Blocks.GREEN_BANNER;
            case 4 -> Blocks.BLUE_BANNER;
            case 5 -> Blocks.CYAN_BANNER;
            case 6 -> Blocks.YELLOW_BANNER;
            case 7 -> Blocks.LIME_BANNER;
            case 8 -> Blocks.WHITE_BANNER;
            case 9 -> Blocks.PURPLE_BANNER;
            // fix330: floors 21+ banner follows the band theme.
            default -> new Block[]{Blocks.GREEN_BANNER,
                    Blocks.BROWN_BANNER, Blocks.LIME_BANNER,
                    Blocks.BLUE_BANNER, Blocks.CYAN_BANNER,
                    Blocks.GRAY_BANNER, Blocks.YELLOW_BANNER,
                    Blocks.PURPLE_BANNER, Blocks.ORANGE_BANNER,
                    Blocks.RED_BANNER}[bandFor(floor)];
        };
        for (int i = 0; i < spots.size(); i++) {
            int x = spots.get(i)[0];
            int z = spots.get(i)[1];
            if (floor == 3) {
                buildHollowTree(level, x, z, s);
                buildHollowTree(level, x + sign[0] * 10, z + 6, s);
                buildStall(level, x - sign[0] * 8, z + 8, floor + i);
            } else if (floor == 6) {
                buildCubeHouse(level, x, z, floor + i);
                buildCubeHouse(level, x + sign[0] * 11, z + 5, floor + i + 2);
                buildStall(level, x, z + 11, floor + i);
            } else if (floor == 4) {
                buildHouse(level, x, z, s, 1, 2, 3, 5);
                buildHouse(level, x + sign[0] * 9, z + 4, s, 1, 2, 3, 5);
                buildStall(level, x, z + 11, floor + i);
            } else {
                buildVillageCluster(level, x, z, s, floor + i * 3);
            }
            // Settlement marker: lamp post + floor-colour banner.
            lampPost(level, x + sign[0] * 6, z - 6);
            set(level, x + sign[0] * 6, SURFACE_Y + 5, z - 6, banner);
            set(level, x, SURFACE_Y + 1, z + 13, Blocks.CAMPFIRE);
            // Theme props.
            switch (floor) {
                case 2 -> box(level, x - 4, SURFACE_Y + 1, z + 15,
                        x + 4, SURFACE_Y + 1, z + 15, Blocks.OAK_FENCE);
                case 5 -> set(level, x + 5, SURFACE_Y + 1, z + 13,
                        Blocks.CHEST);
                case 7 -> {
                    for (int y = 1; y <= 6; y++) {
                        set(level, x - 6, SURFACE_Y + y, z + 12, Blocks.BAMBOO);
                    }
                }
                case 8 -> set(level, x + 5, SURFACE_Y + 1, z + 13,
                        Blocks.HAY_BLOCK);
                case 9 -> set(level, x + 5, SURFACE_Y + 1, z + 13,
                        Blocks.AMETHYST_CLUSTER);
                case 10 -> set(level, x + 5, SURFACE_Y + 1, z + 13,
                        Blocks.CHERRY_SAPLING);
                default -> { }
            }
        }
    }

    /**
     * fix217: themed boss hall for floors 2-10, fix287 extends
     * it to floors 11-20 (palette cycles; floor 1 keeps
     * Illfang's palace). Carpet from the maze entrance to a
     * throne dais, pillars + banners, roof; palette per floor
     * (2 cow brown, 3 forest green, 4 water blue, 5 ruins cyan,
     * 6 puzzle yellow, 7 bamboo lime, 8 pastoral white,
     * 9 crystal purple, 10 千蛇城 red/black).
     */
    private static void buildBossHall(ServerLevel level, int floor,
                                      DungeonGeom g, int ax, int az,
                                      int arenaR, Style s) {
        Block[] carpets = {Blocks.BROWN_CONCRETE, Blocks.GREEN_CONCRETE,
            Blocks.BLUE_CONCRETE, Blocks.CYAN_CONCRETE,
            Blocks.YELLOW_CONCRETE, Blocks.LIME_CONCRETE,
            Blocks.WHITE_CONCRETE, Blocks.PURPLE_CONCRETE,
            Blocks.RED_CONCRETE};
        Block[] banners = {Blocks.BROWN_BANNER, Blocks.GREEN_BANNER,
            Blocks.BLUE_BANNER, Blocks.CYAN_BANNER, Blocks.YELLOW_BANNER,
            Blocks.LIME_BANNER, Blocks.WHITE_BANNER, Blocks.PURPLE_BANNER,
            Blocks.RED_BANNER};
        Block carpet = carpets[(floor - 2) % carpets.length];
        Block banner = banners[(floor - 2) % banners.length];
        double inv = 1.0 / Math.sqrt(2.0);
        for (int dx = -arenaR - 1; dx <= arenaR + 1; dx++) {
            for (int dz = -arenaR - 1; dz <= arenaR + 1; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > arenaR + 1) {
                    continue;
                }
                double along = (dx * g.signX() + dz * g.signZ()) * inv;
                double side = (dx * g.signZ() - dz * g.signX()) * inv;
                int x = ax + dx;
                int z = az + dz;
                Block floorBlock = r > arenaR - 1 ? s.accent
                        : ((dx + dz) & 1) == 0 ? s.plaza : s.road;
                if (Math.abs(side) <= 3.8 && along > -arenaR + 0.5) {
                    floorBlock = Math.abs(side) > 3.1
                            ? Blocks.WHITE_CONCRETE : carpet;
                }
                set(level, x, SURFACE_Y, z, floorBlock);
                for (int y = 1; y <= 14; y++) {
                    set(level, x, SURFACE_Y + y, z, Blocks.AIR);
                }
                if (r <= arenaR + 0.5) {
                    set(level, x, SURFACE_Y + 15, z,
                            r < 3.5 ? carpet
                                    : Math.abs(r - 10.5) < 0.8
                                            || Math.abs(r - 17.5) < 0.8
                                            ? Blocks.GLOWSTONE : s.roof);
                }
                if (r > arenaR - 0.5) {
                    boolean entrance = along < -(arenaR - 2.5)
                            && Math.abs(side) <= 3.0;
                    if (!entrance) {
                        for (int y = 1; y <= 14; y++) {
                            set(level, x, SURFACE_Y + y, z,
                                    y == 14 || y == 1 ? s.accent
                                            : ModBlocks.dungeonWallFor(s.wall));
                        }
                    }
                }
                if (Math.abs(side) <= 8.5 && along > 11.2) {
                    set(level, x, SURFACE_Y + 1, z,
                            Math.abs(side) > 7.0 || along < 12.2
                                    ? s.accent : s.plaza);
                    if (along > 14.0 && Math.abs(side) <= 7.0) {
                        set(level, x, SURFACE_Y + 2, z,
                                Math.abs(side) <= 3.8 ? carpet : s.plaza);
                    }
                }
            }
        }
        for (double along = -14; along <= 14; along += 4) {
            for (int sgn = -1; sgn <= 1; sgn += 2) {
                double side = sgn * 14.5;
                int x = ax + (int) Math.round(
                        (along * g.signX() + side * g.signZ()) * inv);
                int z = az + (int) Math.round(
                        (along * g.signZ() - side * g.signX()) * inv);
                for (int y = 1; y <= 12; y++) {
                    set(level, x, SURFACE_Y + y, z, s.accent);
                }
                set(level, x, SURFACE_Y + 13, z, s.lamp);
                if (along < 14) {
                    double mid = along + 2;
                    int bx = ax + (int) Math.round(
                            (mid * g.signX() + side * g.signZ()) * inv);
                    int bz = az + (int) Math.round(
                            (mid * g.signZ() - side * g.signX()) * inv);
                    set(level, bx, SURFACE_Y + 10, bz, banner);
                    set(level, bx, SURFACE_Y + 9, bz, banner);
                }
            }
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

    /** Floor 5 underground catacomb under the ruins feature. */
    private static void buildCatacomb(ServerLevel level, int fx, int fz, Style s) {
        int y = SURFACE_Y - 8;
        // Stair shaft down from the catacomb mouth.
        for (int i = 0; i < 8; i++) {
            set(level, fx, SURFACE_Y - i, fz + 8 - i, Blocks.AIR);
            set(level, fx, SURFACE_Y - i - 1, fz + 8 - i, Blocks.PRISMARINE_BRICKS);
            set(level, fx, SURFACE_Y - i + 1, fz + 8 - i, Blocks.AIR);
        }
        // Burial hall: pillars, sarcophagi (beds), loot, cobwebs.
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                set(level, fx + dx, y - 1, fz + dz, Blocks.PRISMARINE_BRICKS);
                set(level, fx + dx, y + 4, fz + dz, Blocks.DARK_PRISMARINE);
                if (Math.abs(dx) == 8 || Math.abs(dz) == 6) {
                    for (int yy = 0; yy <= 3; yy++) {
                        set(level, fx + dx, y + yy, fz + dz, Blocks.PRISMARINE_BRICKS);
                    }
                }
            }
        }
        for (int[] pillar : new int[][]{{-5, -3}, {5, -3}, {-5, 3}, {5, 3}}) {
            for (int yy = 0; yy <= 3; yy++) {
                set(level, fx + pillar[0], y + yy, fz + pillar[1], Blocks.PRISMARINE_BRICKS);
            }
        }
        set(level, fx - 6, y, fz, Blocks.BLACK_BED);
        set(level, fx + 6, y, fz, Blocks.BLACK_BED);
        set(level, fx, y, fz - 4, Blocks.CHEST);
        set(level, fx - 3, y + 3, fz + 5, Blocks.COBWEB);
        set(level, fx + 3, y, fz + 4, Blocks.SOUL_LANTERN);
        // Opening where the stairs arrive.
        set(level, fx, y + 4, fz + 1, Blocks.AIR);
        set(level, fx, y + 3, fz + 1, Blocks.AIR);
    }

    /** Floor 1 黒鉄宮 underground: prison cells + resurrection room. */
    private static void buildBlackIronUnderground(ServerLevel level, int cx, int cz) {
        int y = SURFACE_Y - 9;
        int uz = cz - 18;
        for (int dx = -14; dx <= 14; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                set(level, cx + dx, y - 1, uz + dz, Blocks.POLISHED_BLACKSTONE);
                set(level, cx + dx, y + 5, uz + dz, Blocks.DEEPSLATE_TILES);
                if (Math.abs(dx) == 14 || Math.abs(dz) == 7) {
                    for (int yy = 0; yy <= 4; yy++) {
                        set(level, cx + dx, y + yy, uz + dz,
                                Blocks.POLISHED_BLACKSTONE_BRICKS);
                    }
                }
            }
        }
        // Prison cells along the west wall.
        for (int cell = 0; cell < 3; cell++) {
            int cellZ = uz - 5 + cell * 5;
            for (int dz = -2; dz <= 2; dz++) {
                for (int yy = 0; yy <= 2; yy++) {
                    set(level, cx - 10, y + yy, cellZ + dz, Blocks.IRON_BARS);
                }
            }
            set(level, cx - 12, y, cellZ, Blocks.BLACK_BED);
        }
        // Resurrection room east: monument plaque + beds.
        box(level, cx + 11, y, uz - 3, cx + 11, y + 3, uz + 3,
                Blocks.POLISHED_BLACKSTONE);
        set(level, cx + 8, y, uz - 3, Blocks.WHITE_BED);
        set(level, cx + 8, y, uz + 3, Blocks.WHITE_BED);
        set(level, cx, y + 4, uz, Blocks.SEA_LANTERN);
        // Ladder shaft from the palace facade down.
        for (int yy = y; yy <= SURFACE_Y; yy++) {
            set(level, cx + 14, yy, cz - 18, Blocks.SCAFFOLDING);
            set(level, cx + 13, yy, cz - 18, Blocks.AIR);
        }
        set(level, cx + 14, SURFACE_Y + 1, cz - 18, Blocks.IRON_TRAPDOOR);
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
            int x = cx - 40 + random.nextInt(9);
            int z = cz - 8 + random.nextInt(38);
            int[] arena = arenaCenter(6, cx, cz);
            if (Math.hypot(x - cx, z - cz) < 16
                    || Math.hypot(x - arena[0], z - arena[1]) < 18) {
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
     * fix257/fix287: quadrant transfer gates. Small monument
     * plaza at the quadrant's random gate spot: concentric
     * paving, black wall with the gate block embedded flush,
     * quartz pillars, cap band, end rods and a floating
     * transfer crystal naming the quadrant theme. Right-click
     * opens the floor-select screen (activated floors only);
     * sneak returns to the overworld. The 20-block circle
     * around it is safe zone (isSafeZone).
     *
     * fix307: floor 1 keeps one gate per quadrant; floors
     * 2-100 build exactly one peripheral gate (the arrival
     * gate), in a field quadrant.
     */
    private static void buildQuadrantGates(ServerLevel level, int floor,
                                           int cx, int cz, Style s) {
        // fix519: with the palace + entrance templates present,
        // the entrance part provides the gate frame/plaza and
        // AincradStructures sets the gate block in it; the
        // procedural mini gate would block the forecourt axis.
        if (floor == 100
                && AincradStructures.hasSpecialTemplate(level, 100)
                && AincradStructures.hasEntranceTemplate(level)) {
            return;
        }
        int[] quadrants = mainTownFloor(floor)
                ? new int[]{0, 1, 2, 3}
                : new int[]{peripheralGateQuadrant(floor)};
        for (int q : quadrants) {
            if (mainTownFloor(floor)) {
                int[] off = quadrantGateOffset(floor, q);
                buildGateAt(level, floor, q, cx + off[0], cz + off[1]);
            } else {
                // fix436/fix441: build at the arrival gate
                // centre, so fixed gates (22 コラルの村 /
                // 75 コリニア / 100 紅玉宮) are the
                // gate that actually gets built.
                int[] gate = peripheralGateCenter(floor, cx, cz);
                buildGateAt(level, floor, q, gate[0], gate[1]);
            }
        }
    }

    /** One small transfer-gate plaza at (gx, gz). */
    private static void buildGateAt(ServerLevel level, int floor,
                                    int quadrant, int gx, int gz) {
        discardGateCrystals(level, gx, gz, 4);
        {
            // Clear the plaza plot (scatter / ruins / wall stubs).
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    if (Math.hypot(dx, dz) > 6.5) {
                        continue;
                    }
                    for (int y = 1; y <= 9; y++) {
                        set(level, gx + dx, SURFACE_Y + y, gz + dz,
                                Blocks.AIR);
                    }
                    int ring = (int) Math.round(Math.hypot(dx, dz));
                    set(level, gx + dx, SURFACE_Y, gz + dz,
                            ring % 3 == 0 ? Blocks.STONE_BRICKS
                                    : ring % 3 == 1
                                            ? Blocks.POLISHED_ANDESITE
                                            : Blocks.SMOOTH_STONE);
                }
            }
            // Black wall with the gate embedded flush (centre).
            for (int dx = -2; dx <= 2; dx++) {
                for (int y = 1; y <= 3; y++) {
                    if (dx == 0 && y == 1) {
                        continue; // the gate block goes here
                    }
                    set(level, gx + dx, SURFACE_Y + y, gz,
                            Blocks.POLISHED_BLACKSTONE);
                }
            }
            set(level, gx, SURFACE_Y + 1, gz, ModBlocks.AINCRAD_GATE.get());
            // Cap band + quartz pillars + glow rods.
            for (int dx = -3; dx <= 3; dx++) {
                set(level, gx + dx, SURFACE_Y + 4, gz, Blocks.SMOOTH_QUARTZ);
            }
            for (int side = -3; side <= 3; side += 6) {
                for (int y = 1; y <= 5; y++) {
                    set(level, gx + side, SURFACE_Y + y, gz,
                            Blocks.QUARTZ_PILLAR);
                }
                set(level, gx + side, SURFACE_Y + 6, gz,
                        Blocks.SMOOTH_QUARTZ);
                set(level, gx + side, SURFACE_Y + 7, gz, Blocks.END_ROD);
            }
            set(level, gx, SURFACE_Y + 5, gz, Blocks.END_ROD);
            // Floating transfer crystal naming the quadrant.
            ItemEntity crystal = new ItemEntity(level, gx + 0.5,
                    SURFACE_Y + 2.6, gz + 1.2,
                    new ItemStack(Items.END_CRYSTAL));
            crystal.setCustomName(Component.literal(
                    "§b転移門 §7（"
                            + BAND_NAMES[bandFor(floor)]
                            + (wholeDungeonFloor(floor)
                                    ? "・階層全体が迷宮"
                                    : wideFieldFloor(floor)
                                            ? "・" + wideFieldLabel(floor)
                                            : "")
                            + "／右クリック）"));
            crystal.setCustomNameVisible(true);
            crystal.setNoGravity(true);
            crystal.setInvulnerable(true);
            crystal.setNeverPickUp();
            crystal.setUnlimitedLifetime();
            crystal.setGlowingTag(true);
            crystal.getPersistentData().putBoolean(
                    "saomod_gate_crystal", true);
            crystal.getPersistentData().putInt(TAG_FLOOR, floor);
            level.addFreshEntity(crystal);
        }
    }

    /**
     * fix200: transfer-gate monument matching the reference shot:
     * a wide polished-blackstone wall (7 wide, 3 tall) with the
     * gate block embedded flush in its centre, a pale quartz /
     * sandstone cap band above it, quartz pillars and side return
     * walls, and a stepped roof. The south face looks straight at
     * the arrival point, so the embedded gate is the first thing
     * seen on every floor. The gate block itself is placed by
     * ensureFloor after this (centre of the wall, y+1).
     */
    private static void buildGateMonument(ServerLevel level,
                                          int cx, int cz) {
        // Stepped platform the monument stands on.
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (Math.max(Math.abs(dx) - 2, Math.abs(dz)) == 3) {
                    set(level, cx + dx, SURFACE_Y, cz + dz,
                            Blocks.POLISHED_ANDESITE);
                }
            }
        }
        // Wide black wall, gate embedded flush in the centre.
        for (int dx = -3; dx <= 3; dx++) {
            for (int y = 1; y <= 3; y++) {
                if (dx == 0 && y == 1) {
                    continue; // the gate block goes here
                }
                set(level, cx + dx, SURFACE_Y + y, cz,
                        Blocks.POLISHED_BLACKSTONE);
            }
        }
        // Pale cap band above the black wall.
        for (int dx = -4; dx <= 4; dx++) {
            set(level, cx + dx, SURFACE_Y + 4, cz, Blocks.SMOOTH_QUARTZ);
            if (Math.abs(dx) <= 3) {
                set(level, cx + dx, SURFACE_Y + 5, cz,
                        Blocks.CUT_SANDSTONE);
            }
        }
        // Quartz pillars flanking the wall + side return walls.
        for (int side = -4; side <= 4; side += 8) {
            for (int y = 1; y <= 7; y++) {
                set(level, cx + side, SURFACE_Y + y, cz,
                        Blocks.QUARTZ_PILLAR);
            }
            set(level, cx + side, SURFACE_Y + 8, cz,
                    Blocks.SMOOTH_QUARTZ);
            for (int dz = -2; dz <= 2; dz++) {
                if (dz == 0) {
                    continue;
                }
                for (int y = 1; y <= 5; y++) {
                    set(level, cx + side, SURFACE_Y + y, cz + dz,
                            dz == 2 && y == 3 ? Blocks.GLASS_PANE
                                    : Blocks.SANDSTONE);
                }
                set(level, cx + side, SURFACE_Y + 6, cz + dz,
                        Blocks.CUT_SANDSTONE);
                set(level, cx + side, SURFACE_Y + 7, cz + dz,
                        Blocks.SMOOTH_QUARTZ);
            }
        }
        // Back wall + 生命の碑 plaque behind the monument.
        box(level, cx - 3, SURFACE_Y + 1, cz - 2, cx + 3, SURFACE_Y + 3,
                cz - 2, Blocks.POLISHED_BLACKSTONE);
        box(level, cx - 3, SURFACE_Y + 4, cz - 2, cx + 3, SURFACE_Y + 4,
                cz - 2, Blocks.SMOOTH_QUARTZ);
        // Arch lintel over the south opening.
        for (int dx = -4; dx <= 4; dx++) {
            set(level, cx + dx, SURFACE_Y + 6, cz + 2,
                    Blocks.CUT_SANDSTONE);
            set(level, cx + dx, SURFACE_Y + 7, cz + 2,
                    Blocks.SMOOTH_QUARTZ);
        }
        // Stepped roof + finial.
        box(level, cx - 4, SURFACE_Y + 8, cz - 2,
                cx + 4, SURFACE_Y + 8, cz + 2, Blocks.CUT_SANDSTONE);
        box(level, cx - 2, SURFACE_Y + 9, cz - 1,
                cx + 2, SURFACE_Y + 9, cz + 1, Blocks.DEEPSLATE_TILES);
        box(level, cx - 1, SURFACE_Y + 10, cz,
                cx + 1, SURFACE_Y + 10, cz, Blocks.DEEPSLATE_TILES);
        set(level, cx, SURFACE_Y + 11, cz, Blocks.END_ROD);
        // Glow rods flanking the embedded gate.
        set(level, cx - 2, SURFACE_Y + 4, cz + 1, Blocks.END_ROD);
        set(level, cx + 2, SURFACE_Y + 4, cz + 1, Blocks.END_ROD);
    }

    /**
     * fix195/fix200: the floor-1 transfer gate, built on every
     * floor. Concentric-circle plaza (r15), monument platform,
     * four obelisks, clock tower to the north and the arched
     * colonnade ring, with the gate embedded flush in the black
     * monument wall (buildGateMonument).
     */
    private static void buildTransferGatePlaza(ServerLevel level,
                                               int cx, int cz, Style s) {
        // Concentric paving, same rings as floor 1.
        for (int dx = -15; dx <= 15; dx++) {
            for (int dz = -15; dz <= 15; dz++) {
                if (dx * dx + dz * dz > 15 * 15) {
                    continue;
                }
                int ring = (int) Math.round(Math.hypot(dx, dz));
                set(level, cx + dx, SURFACE_Y, cz + dz,
                        ring % 4 == 0 ? Blocks.STONE_BRICKS
                                : ring % 4 == 2 ? Blocks.POLISHED_ANDESITE
                                : Blocks.SMOOTH_STONE);
            }
        }
        // Monument platform border.
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) == 5) {
                    set(level, cx + dx, SURFACE_Y, cz + dz,
                            Blocks.POLISHED_ANDESITE);
                }
            }
        }
        buildGateMonument(level, cx, cz);
        // Four obelisks around the monument.
        for (int[] ob : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
            int x = cx + ob[0];
            int z = cz + ob[1];
            set(level, x, SURFACE_Y + 1, z, Blocks.SMOOTH_QUARTZ);
            set(level, x, SURFACE_Y + 2, z, Blocks.QUARTZ_PILLAR);
            set(level, x, SURFACE_Y + 3, z, Blocks.QUARTZ_PILLAR);
            set(level, x, SURFACE_Y + 4, z, Blocks.SMOOTH_QUARTZ);
            set(level, x, SURFACE_Y + 5, z, Blocks.END_ROD);
        }
        buildClockTower(level, cx, cz - 8);
        buildColonnade(level, cx, cz, 16, s, false);
    }

    /**
     * fix195/fix197: outer districts in the landmark quadrant.
     * Candidate plots on three rings plus a quadrant grid; each plot is
     * checked against the arena/dungeon sector, the landmark
     * feature, roads/water and anything already standing there, so
     * buildings never overwrite the town, feature or dungeon.
     * Building type rotates and follows the floor layout (hollow
     * trees on the forest floor, cube houses on the puzzle floor,
     * tall canal houses, ...). Returns how many were placed.
     */
    private static int buildOuterDistricts(ServerLevel level, int floor,
                                           int cx, int cz, Style s,
                                           Random random) {
        int layout = configFor(floor).layout();
        int[] feature = featureCenter(floor, cx, cz);
        int placed = 0;
        // fix197: buildings only in the landmark quadrant (the
        // dungeon / field quadrants stay open). Ring candidates
        // that fall in that quadrant plus a denser quadrant grid.
        int[] sign = QUADRANT_SIGNS[landmarkQuadrant(floor)];
        List<int[]> candidates = new ArrayList<>();
        int scale = scaleFor(floor);
        int[][] rings = {{42 * scale, 8}, {54 * scale, 10}, {68 * scale, 12}};
        for (int[] ring : rings) {
            for (int i = 0; i < ring[1]; i++) {
                double angle = (floor % 12) * Math.PI / 12.0
                        + i * Math.PI * 2 / ring[1]
                        + (ring[0] == 54 ? Math.PI / ring[1] : 0);
                int dx = (int) Math.round(Math.cos(angle) * ring[0]);
                int dz = (int) Math.round(Math.sin(angle) * ring[0]);
                if (quadrantOf(dx, dz) == landmarkQuadrant(floor)) {
                    candidates.add(new int[]{cx + dx, cz + dz, ring[0]});
                }
            }
        }
        for (int[] grid : new int[][]{{24, 24}, {24, 52}, {52, 24},
                {62, 40}, {40, 62}, {28, 66}, {66, 28}, {58, 58}}) {
            candidates.add(new int[]{cx + sign[0] * grid[0] * scale,
                    cz + sign[1] * grid[1] * scale, 54 * scale});
        }
        {
            // Extra plots so the landmark quadrant stays built up
            // at the doubled size (fix427: coords scale out).
            int f = scale / 2;
            for (int[] grid : new int[][]{{36, 36}, {36, 84}, {84, 36},
                    {72, 72}, {48, 108}, {108, 48}, {96, 96}, {60, 132},
                    {132, 60}, {24, 96}, {96, 24}, {120, 84}, {84, 120},
                    {36, 132}, {132, 36}, {72, 120}, {120, 72},
                    {96, 132}, {132, 96}}) {
                candidates.add(new int[]{cx + sign[0] * grid[0] * f,
                        cz + sign[1] * grid[1] * f, 54 * f});
            }
        }
        int index = 0;
        for (int[] candidate : candidates) {
            {
                int x = candidate[0];
                int z = candidate[1];
                int type = Math.floorMod(index * 3 + floor, 7);
                index++;
                int footprint = type == 4 ? 9 : type == 3 ? 4 : 5;
                if (candidate[2] >= 68 * scale && type == 4) {
                    type = 0; // village cluster does not fit the rim
                    footprint = 5;
                }
                if (!plotClear(level, floor, cx, cz, s, x, z, footprint,
                        feature)) {
                    continue;
                }
                int seed = floor * 31 + index;
                switch (type) {
                    case 2 -> buildStall(level, x, z, seed);
                    case 3 -> buildSpireTower(level, x, z, s);
                    case 4 -> buildVillageCluster(level, x, z, s, seed);
                    case 6 -> buildCastle(level, x, z, s, floor == 65);
                    default -> {
                        if (layout == L_TREE) {
                            buildHollowTree(level, x, z, s);
                        } else if (layout == L_PUZZLE) {
                            buildCubeHouse(level, x, z, seed);
                        } else if (layout == L_CANAL) {
                            buildHouse(level, x, z, s, 1, 2, 3, 5);
                        } else {
                            buildHouse(level, x, z, s,
                                    Math.floorMod(seed, 4),
                                    3 + (seed % 2), 2 + (seed % 3),
                                    s.houseHeight + (type == 5 ? 2 : 0));
                        }
                    }
                }
                placed++;
            }
        }
        // Street lamps along the avenues out to the districts.
        for (int d : new int[]{-68 * scale, -54 * scale, -42 * scale,
                42 * scale, 54 * scale, 68 * scale}) {
            for (int[] lamp : new int[][]{{cx + 3, cz + d}, {cx - 3, cz + d},
                    {cx + d, cz + 3}, {cx + d, cz - 3}}) {
                if (quadrantOf(lamp[0] - cx, lamp[1] - cz)
                        != landmarkQuadrant(floor)) {
                    continue;
                }
                if (level.getBlockState(new BlockPos(lamp[0],
                        SURFACE_Y + 1, lamp[1])).isAir()
                        && !level.getBlockState(new BlockPos(lamp[0],
                                SURFACE_Y, lamp[1])).is(Blocks.WATER)) {
                    lampPost(level, lamp[0], lamp[1]);
                }
            }
        }
        return placed;
    }

    /** True if an outer-district plot is free to build on. */
    private static boolean plotClear(ServerLevel level, int floor,
                                     int cx, int cz, Style s, int x, int z,
                                     int footprint, int[] feature) {
        int dx = x - cx;
        int dz = z - cz;
        if (Math.hypot(dx, dz) + footprint > radiusFor(floor) - 3) {
            return false;
        }
        // Keep the boss arena / dungeon sector and the landmark
        // feature clear, and stay off the avenue axes.
        int[] arena = arenaCenter(floor, cx, cz);
        if (Math.hypot(x - arena[0], z - arena[1]) < footprint + 28
                || (floor != 1 && floor != 100
                        && Math.hypot(x - feature[0], z - feature[1])
                                < footprint + (floor == 47 ? 28 : 15))
                || Math.abs(dx) <= footprint + 3
                || Math.abs(dz) <= footprint + 3) {
            return false;
        }
        for (int ox = -footprint; ox <= footprint; ox++) {
            for (int oz = -footprint; oz <= footprint; oz++) {
                BlockPos ground = new BlockPos(x + ox, SURFACE_Y, z + oz);
                var groundState = level.getBlockState(ground);
                if (groundState.is(Blocks.WATER) || groundState.is(s.road)) {
                    return false;
                }
                for (int y = 1; y <= 6; y++) {
                    var state = level.getBlockState(
                            new BlockPos(x + ox, SURFACE_Y + y, z + oz));
                    // Flowers / grass / carpets have no collision
                    // and may be built over; anything solid may not.
                    if (!state.isAir() && !state.getCollisionShape(level,
                            new BlockPos(x + ox, SURFACE_Y + y, z + oz))
                            .isEmpty()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * fix220: ruined dungeon structures scattered over every
     * quadrant outside the towns/villages (the maze quadrant
     * already is the dungeon; safe zones and roads are skipped,
     * and a plot is only used when it is open ground, so houses,
     * settlements, the landmark feature and trees are never
     * overwritten). Broken walls, arches, tower stubs and altars
     * in mossy/cracked stone brick with cobwebs and soul
     * lanterns, so the whole non-town island reads as dungeon.
     */
    private static void buildDungeonFieldRuins(ServerLevel level,
                                               int floor, int cx,
                                               int cz, Style s) {
        Random random = new Random(0xD06E04L + floor * 31337L);
        int radius = radiusFor(floor);
        int attempts = floor <= 20 ? 700 : 380;
        int placed = 0;
        int target = floor <= 20 ? 88 : 48;
        int[] feature = featureCenter(floor, cx, cz);
        for (int i = 0; i < attempts && placed < target; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            // fix307: ruins may use the centre on floors 2+
            // (no main town there); safe zones still excluded.
            int inner = mainTownFloor(floor) ? gateSafeRadius(floor) : 0;
            double dist = inner + 8
                    + random.nextDouble() * (radius - inner - 16);
            int x = cx + (int) Math.round(Math.cos(angle) * dist);
            int z = cz + (int) Math.round(Math.sin(angle) * dist);
            int dx = x - cx;
            int dz = z - cz;
            if (quadrantOf(dx, dz) == dungeonQuadrant(floor)
                    || isSafeZone(floor, cx, cz, x, z)
                    || Math.abs(dx) <= 5 || Math.abs(dz) <= 5
                    || Math.abs(Math.abs(dx) - Math.abs(dz)) <= 5
                    || Math.hypot(x - feature[0], z - feature[1])
                            < (floor == 47 ? 30 : 20)) {
                continue; // maze / safe zone / roads / feature
            }
            if (!plotClear(level, floor, cx, cz, s, x, z, 4, feature)) {
                continue;
            }
            Block brick = random.nextBoolean()
                    ? Blocks.MOSSY_STONE_BRICKS : Blocks.CRACKED_STONE_BRICKS;
            switch (random.nextInt(4)) {
                case 0 -> { // broken wall segment with a gap
                    boolean alongX = random.nextBoolean();
                    for (int d = -4; d <= 4; d++) {
                        if (d == 0) {
                            continue;
                        }
                        int h = 2 + random.nextInt(3)
                                - (Math.abs(d) > 2 ? 1 : 0);
                        for (int y = 1; y <= Math.max(1, h); y++) {
                            set(level, alongX ? x + d : x, SURFACE_Y + y,
                                    alongX ? z : z + d,
                                    y == h && random.nextInt(3) == 0
                                            ? Blocks.MOSSY_COBBLESTONE
                                            : brick);
                        }
                    }
                    set(level, x + 2, SURFACE_Y + 1, z + 2,
                            Blocks.COBWEB);
                }
                case 1 -> { // ruined arch: two pillars + lintel
                    boolean alongX = random.nextBoolean();
                    for (int side : new int[]{-3, 3}) {
                        for (int y = 1; y <= 5; y++) {
                            set(level, alongX ? x + side : x,
                                    SURFACE_Y + y,
                                    alongX ? z : z + side, brick);
                        }
                    }
                    for (int d = -3; d <= 3; d++) {
                        if (d != 0 || random.nextBoolean()) {
                            set(level, alongX ? x + d : x, SURFACE_Y + 6,
                                    alongX ? z : z + d, brick);
                        }
                    }
                    set(level, x, SURFACE_Y + 5, z, Blocks.SOUL_LANTERN);
                }
                case 2 -> { // tower stub, hollow, broken rim
                    for (int ox = -3; ox <= 3; ox++) {
                        for (int oz = -3; oz <= 3; oz++) {
                            double r = Math.hypot(ox, oz);
                            if (r < 2.4 || r > 3.4) {
                                continue;
                            }
                            int h = 3 + random.nextInt(4);
                            for (int y = 1; y <= h; y++) {
                                set(level, x + ox, SURFACE_Y + y, z + oz,
                                        brick);
                            }
                        }
                    }
                    set(level, x, SURFACE_Y + 1, z, Blocks.CHEST);
                    fillDungeonChest(level, floor,
                            new BlockPos(x, SURFACE_Y + 1, z), random);
                    set(level, x + 1, SURFACE_Y + 1, z, Blocks.COBWEB);
                    set(level, x, SURFACE_Y + 4, z, Blocks.SOUL_LANTERN);
                }
                default -> { // altar platform
                    box(level, x - 3, SURFACE_Y + 1, z - 3,
                            x + 3, SURFACE_Y + 1, z + 3, brick);
                    box(level, x - 2, SURFACE_Y + 2, z - 2,
                            x + 2, SURFACE_Y + 2, z + 2,
                            Blocks.POLISHED_BLACKSTONE);
                    for (int[] corner : new int[][]{{-3, -3}, {3, -3},
                            {-3, 3}, {3, 3}}) {
                        for (int y = 2; y <= 4; y++) {
                            set(level, x + corner[0], SURFACE_Y + y,
                                    z + corner[1], brick);
                        }
                        set(level, x + corner[0], SURFACE_Y + 5,
                                z + corner[1], Blocks.SOUL_LANTERN);
                    }
                    set(level, x, SURFACE_Y + 3, z,
                            Blocks.CRYING_OBSIDIAN);
                }
            }
            placed++;
        }
    }

    // ---- fix334: small field buildings + labyrinth dressing ----

    /** Theme-colour banner (BAND_NAMES order, fix251/257). */
    private static Block decorBanner(int theme) {
        return new Block[]{Blocks.GREEN_BANNER, Blocks.BROWN_BANNER,
                Blocks.LIME_BANNER, Blocks.BLUE_BANNER,
                Blocks.CYAN_BANNER, Blocks.GRAY_BANNER,
                Blocks.RED_BANNER, Blocks.PURPLE_BANNER,
                Blocks.ORANGE_BANNER, Blocks.BLACK_BANNER}[theme];
    }

    /** Theme-colour carpet, matching {@link #decorBanner}. */
    private static Block decorCarpet(int theme) {
        return new Block[]{Blocks.GREEN_CARPET, Blocks.BROWN_CARPET,
                Blocks.LIME_CARPET, Blocks.BLUE_CARPET,
                Blocks.CYAN_CARPET, Blocks.GRAY_CARPET,
                Blocks.RED_CARPET, Blocks.PURPLE_CARPET,
                Blocks.ORANGE_CARPET, Blocks.RED_CARPET}[theme];
    }

    /** Theme-colour wool for awnings / roofs. */
    private static Block decorWool(int theme) {
        return new Block[]{Blocks.GREEN_WOOL, Blocks.BROWN_WOOL,
                Blocks.LIME_WOOL, Blocks.BLUE_WOOL,
                Blocks.CYAN_WOOL, Blocks.GRAY_WOOL,
                Blocks.RED_WOOL, Blocks.PURPLE_WOOL,
                Blocks.ORANGE_WOOL, Blocks.BLACK_WOOL}[theme];
    }

    /**
     * fix334: one-time decoration pass for an already-generated
     * floor (recorded in AincradFloorData, never repeats). The
     * field buildings only land on open natural ground
     * (plotClear + natural-ground check) and the labyrinth
     * dressing only fills air in corridor-cell corners, so
     * player builds are not overwritten.
     */
    private static void ensureFloorDecor(ServerLevel level, int floor,
                                         AincradFloorData data) {
        if (data.hasDecor334(floor)
                || data.isGenerated(floor)) { // fix495
            return;
        }
        BlockPos c = center(floor);
        int[] counts = buildFloorDecor(level, floor, c.getX(),
                c.getZ(), styleFor(floor));
        data.markDecor334(floor);
        data.markDecor335(floor);
        SaoMod.LOGGER.info(
                "Aincrad floor {} decoration retrofit (fix334): "
                        + "{} small buildings, {} labyrinth props",
                floor, counts[0], counts[1]);
    }

    /** fix334: field small buildings + labyrinth dressing. */
    private static int[] buildFloorDecor(ServerLevel level, int floor,
                                         int cx, int cz, Style s) {
        // fix434: wide-field floors stay open (no buildings
        // buried in the relief, no labyrinth dressing).
        if (wideFieldFloor(floor) || floor == 75 || floor == 100) {
            // fix436: Roman town / Ruby Palace stay fixed.
            return new int[]{0, 0};
        }
        // fix432: whole-dungeon floors get labyrinth dressing only.
        int field = wholeDungeonFloor(floor) ? 0
                : buildFieldDecor(level, floor, cx, cz, s);
        int dungeon = buildDungeonDecor(level, floor, cx, cz, s);
        return new int[]{field, dungeon};
    }

    /**
     * fix334: canonical small spot for a floor, researched from
     * the source locations (sub-dungeons / named field spots),
     * or -1. Built once per such floor, before the generic
     * small buildings.
     */
    private static int canonicalDecorType(int floor) {
        return switch (floor) {
            case 3 -> 100;   // 女王蜘蛛の洞窟 mouth
            case 7 -> 101;   // モンスター闘技場 ring
            case 19 -> 102;  // 十字の丘
            case 28 -> 103;  // 狼ヶ原 totems
            case 35 -> 104;  // 迷いの森 signposts
            case 46 -> 105;  // アリ谷 ant hill
            case 47 -> 106;  // 巨大花の森 giant flower
            case 48 -> 107;  // 鍛冶小屋 (リズベットの層)
            case 55 -> 108;  // 血盟騎士団詰所
            case 74 -> 109;  // 光る森 glow trees
            case 75 -> 110;  // コロシアム ring
            default -> -1;
        };
    }

    /** Natural island ground a small building may sit on. */
    private static boolean naturalGround(ServerLevel level, Style s,
                                         int x, int z) {
        var ground = level.getBlockState(
                new BlockPos(x, SURFACE_Y, z));
        if (ground.isAir() || ground.is(Blocks.WATER)
                || ground.is(Blocks.LAVA)) {
            return false;
        }
        Block[] natural = {s.surface, s.sub, s.accent, s.plaza,
                Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.COARSE_DIRT,
                Blocks.PODZOL, Blocks.MYCELIUM, Blocks.SAND,
                Blocks.RED_SAND, Blocks.GRAVEL, Blocks.STONE,
                Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE,
                Blocks.TERRACOTTA, Blocks.RED_TERRACOTTA,
                Blocks.BLACKSTONE, Blocks.BASALT, Blocks.SNOW_BLOCK,
                Blocks.PACKED_ICE, Blocks.MUD, Blocks.MOSS_BLOCK,
                Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS,
                Blocks.DEEPSLATE, Blocks.TUFF, Blocks.SANDSTONE,
                Blocks.SMOOTH_STONE, Blocks.POLISHED_ANDESITE,
                Blocks.ANDESITE, Blocks.DIORITE, Blocks.GRANITE,
                Blocks.CLAY, Blocks.DIRT_PATH, Blocks.SOUL_SAND,
                Blocks.NETHERRACK, Blocks.CRIMSON_NYLIUM};
        for (Block block : natural) {
            if (ground.is(block)) {
                return true;
            }
        }
        return false;
    }

    /**
     * fix334: scatter small buildings over the field / landmark
     * quadrants (never the labyrinth quadrant, safe zones,
     * roads, the landmark feature or the floor-55 nest). Types
     * rotate so every floor gets a mix; colours follow the
     * quadrant theme. Returns how many were placed.
     */
    private static int buildFieldDecor(ServerLevel level, int floor,
                                       int cx, int cz, Style s) {
        Random random = new Random(0xDEC0334L + floor * 2654435761L);
        int radius = radiusFor(floor);
        int target = floor == 100 ? 12 : floor <= 20 ? 36 : 24;
        int separation = floor <= 20 ? 24 : 20;
        int[] feature = featureCenter(floor, cx, cz);
        int[] nest = whiteWyrmNestCenter(cx, cz);
        List<int[]> placedAt = new ArrayList<>();
        int special = canonicalDecorType(floor);
        int placed = 0;
        for (int attempt = 0; attempt < 6000 && placed < target;
                attempt++) {
            int inner = mainTownFloor(floor)
                    ? gateSafeRadius(floor) + 6 : 14;
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = inner + random.nextDouble()
                    * (radius - inner - 12);
            int x = cx + (int) Math.round(Math.cos(angle) * dist);
            int z = cz + (int) Math.round(Math.sin(angle) * dist);
            int dx = x - cx;
            int dz = z - cz;
            if (quadrantOf(dx, dz) == dungeonQuadrant(floor)
                    || quadrantOf(dx, dz) < 0
                    || isSafeZone(floor, cx, cz, x, z)
                    || Math.abs(dx) <= 7 || Math.abs(dz) <= 7
                    || Math.abs(Math.abs(dx) - Math.abs(dz)) <= 6
                    || Math.hypot(x - feature[0], z - feature[1]) < 22
                    || (floor == WHITE_WYRM_NEST_FLOOR
                            && Math.hypot(x - nest[0], z - nest[1]) < 24)) {
                continue;
            }
            boolean tooClose = false;
            for (int[] other : placedAt) {
                if (Math.hypot(x - other[0], z - other[1])
                        < separation) {
                    tooClose = true;
                    break;
                }
            }
            if (tooClose
                    || !naturalGround(level, s, x, z)
                    || !plotClear(level, floor, cx, cz, s, x, z, 4,
                            feature)) {
                continue;
            }
            int type = special >= 0 && placed == 0 ? special
                    : Math.floorMod(placed * 3 + floor, 8);
            int theme = themeForQuadrant(floor, quadrantOf(dx, dz));
            buildSmallBuilding(level, floor, x, z, s, theme, type,
                    random);
            placedAt.add(new int[]{x, z});
            placed++;
        }
        return placed;
    }

    /** Vertical post of {@code block}, y+1..y+h. */
    private static void decorPost(ServerLevel level, int x, int z,
                                  int h, Block block) {
        for (int y = 1; y <= h; y++) {
            set(level, x, SURFACE_Y + y, z, block);
        }
    }

    /** Stepped pyramid roof centred on (x, z), base at y. */
    private static void decorRoof(ServerLevel level, int x, int z,
                                  int half, int y, Block block) {
        for (int layer = 0; layer <= half; layer++) {
            int r = half - layer;
            box(level, x - r, SURFACE_Y + y + layer, z - r,
                    x + r, SURFACE_Y + y + layer, z + r, block);
        }
    }

    /**
     * fix334: one small field building. Generic types 0-7
     * (hut / well / shrine / watch post / rest stop /
     * storehouse / graveyard / farm shed) and canonical spots
     * 100-110 (see canonicalDecorType). Footprint stays inside
     * the 9x9 plot plotClear verified.
     */
    private static void buildSmallBuilding(ServerLevel level, int floor,
                                           int x, int z, Style s,
                                           int theme, int type,
                                           Random random) {
        Block banner = decorBanner(theme);
        Block carpet = decorCarpet(theme);
        switch (type) {
            case 0 -> { // 小屋 hut
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        set(level, x + dx, SURFACE_Y, z + dz,
                                Blocks.OAK_PLANKS);
                        if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                            for (int y = 1; y <= 3; y++) {
                                set(level, x + dx, SURFACE_Y + y,
                                        z + dz,
                                        Math.abs(dx) == 2
                                                && Math.abs(dz) == 2
                                                ? s.log : s.wall);
                            }
                        }
                    }
                }
                decorRoof(level, x, z, 3, 4, s.roof);
                set(level, x, SURFACE_Y + 1, z + 2, Blocks.AIR);
                set(level, x, SURFACE_Y + 2, z + 2, Blocks.AIR);
                set(level, x - 2, SURFACE_Y + 2, z, Blocks.GLASS_PANE);
                set(level, x + 2, SURFACE_Y + 2, z, Blocks.GLASS_PANE);
                set(level, x - 1, SURFACE_Y + 1, z - 1, Blocks.RED_BED);
                set(level, x + 1, SURFACE_Y + 1, z - 1, Blocks.BARREL);
                set(level, x, SURFACE_Y + 3, z, s.lamp);
                set(level, x + 3, SURFACE_Y + 1, z + 3, banner);
            }
            case 1 -> { // 井戸 well
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) == 2) {
                            set(level, x + dx, SURFACE_Y + 1, z + dz,
                                    Blocks.STONE_BRICKS);
                        } else {
                            set(level, x + dx, SURFACE_Y, z + dz,
                                    Blocks.WATER);
                        }
                    }
                }
                decorPost(level, x - 2, z - 2, 4, s.log);
                decorPost(level, x + 2, z - 2, 4, s.log);
                decorPost(level, x - 2, z + 2, 4, s.log);
                decorPost(level, x + 2, z + 2, 4, s.log);
                decorRoof(level, x, z, 3, 5, s.roof);
                set(level, x, SURFACE_Y + 4, z, Blocks.CHAIN);
                set(level, x, SURFACE_Y + 3, z, s.lamp);
                set(level, x + 3, SURFACE_Y + 1, z, Blocks.BARREL);
            }
            case 2 -> { // 祠 shrine
                box(level, x - 3, SURFACE_Y + 1, z - 3,
                        x + 3, SURFACE_Y + 1, z + 3, s.plaza);
                box(level, x - 2, SURFACE_Y + 2, z - 2,
                        x + 2, SURFACE_Y + 2, z + 2, s.accent);
                for (int[] corner : new int[][]{{-2, -2}, {2, -2},
                        {-2, 2}, {2, 2}}) {
                    for (int y = 3; y <= 5; y++) {
                        set(level, x + corner[0], SURFACE_Y + y,
                                z + corner[1], s.log);
                    }
                }
                decorRoof(level, x, z, 3, 6, decorWool(theme));
                set(level, x, SURFACE_Y + 3, z, Blocks.CRYING_OBSIDIAN);
                set(level, x, SURFACE_Y + 4, z, Blocks.END_ROD);
                set(level, x - 3, SURFACE_Y + 2, z + 3, banner);
                set(level, x + 3, SURFACE_Y + 2, z + 3, banner);
                set(level, x, SURFACE_Y + 2, z + 3, carpet);
            }
            case 3 -> { // 見張り櫓 watch post
                for (int[] corner : new int[][]{{-2, -2}, {2, -2},
                        {-2, 2}, {2, 2}}) {
                    decorPost(level, x + corner[0], z + corner[1], 6,
                            s.log);
                }
                box(level, x - 3, SURFACE_Y + 7, z - 3,
                        x + 3, SURFACE_Y + 7, z + 3, Blocks.OAK_PLANKS);
                for (int d = -3; d <= 3; d++) {
                    set(level, x + d, SURFACE_Y + 8, z - 3,
                            Blocks.OAK_FENCE);
                    set(level, x + d, SURFACE_Y + 8, z + 3,
                            Blocks.OAK_FENCE);
                    set(level, x - 3, SURFACE_Y + 8, z + d,
                            Blocks.OAK_FENCE);
                    set(level, x + 3, SURFACE_Y + 8, z + d,
                            Blocks.OAK_FENCE);
                }
                decorRoof(level, x, z, 3, 10, s.roof);
                decorPost(level, x, z, 9, s.log);
                set(level, x, SURFACE_Y + 8, z + 3, banner);
                set(level, x + 2, SURFACE_Y + 8, z + 2, s.lamp);
                for (int y = 1; y <= 6; y++) {
                    set(level, x + 2, SURFACE_Y + y, z + 3,
                            Blocks.LADDER);
                }
            }
            case 4 -> { // 休憩所 rest stop
                box(level, x - 3, SURFACE_Y, z - 3,
                        x + 3, SURFACE_Y, z + 3, s.plaza);
                for (int[] corner : new int[][]{{-3, -3}, {3, -3},
                        {-3, 3}, {3, 3}}) {
                    decorPost(level, x + corner[0], z + corner[1], 3,
                            s.log);
                }
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        set(level, x + dx, SURFACE_Y + 4, z + dz,
                                (dx + dz) % 2 == 0
                                        ? decorWool(theme)
                                        : Blocks.WHITE_WOOL);
                    }
                }
                set(level, x, SURFACE_Y + 1, z, Blocks.CAMPFIRE);
                set(level, x - 2, SURFACE_Y + 1, z, Blocks.OAK_LOG);
                set(level, x + 2, SURFACE_Y + 1, z, Blocks.OAK_LOG);
                set(level, x, SURFACE_Y + 1, z - 2, Blocks.BARREL);
                set(level, x - 3, SURFACE_Y + 1, z + 3, banner);
                set(level, x + 3, SURFACE_Y + 1, z + 3, s.lamp);
            }
            case 5 -> { // 倉庫 storehouse
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        set(level, x + dx, SURFACE_Y, z + dz,
                                Blocks.COBBLESTONE);
                        if (Math.abs(dx) == 3 || Math.abs(dz) == 2) {
                            for (int y = 1; y <= 3; y++) {
                                set(level, x + dx, SURFACE_Y + y,
                                        z + dz, s.wall);
                            }
                        }
                    }
                }
                box(level, x - 3, SURFACE_Y + 4, z - 2,
                        x + 3, SURFACE_Y + 4, z + 2, s.roof);
                set(level, x, SURFACE_Y + 1, z + 2, Blocks.AIR);
                set(level, x, SURFACE_Y + 2, z + 2, Blocks.AIR);
                set(level, x - 2, SURFACE_Y + 1, z - 1, Blocks.BARREL);
                set(level, x - 2, SURFACE_Y + 2, z - 1, Blocks.BARREL);
                set(level, x + 2, SURFACE_Y + 1, z - 1, Blocks.BARREL);
                set(level, x + 2, SURFACE_Y + 1, z + 1, Blocks.CHEST);
                fillDungeonChest(level, floor,
                        new BlockPos(x + 2, SURFACE_Y + 1, z + 1),
                        random);
                set(level, x, SURFACE_Y + 3, z, s.lamp);
                set(level, x + 3, SURFACE_Y + 3, z + 2, banner);
            }
            case 6 -> { // 墓地 graveyard
                for (int d = -4; d <= 4; d++) {
                    if (d != 0) {
                        set(level, x + d, SURFACE_Y + 1, z - 4,
                                Blocks.COBBLESTONE_WALL);
                        set(level, x + d, SURFACE_Y + 1, z + 4,
                                Blocks.COBBLESTONE_WALL);
                        set(level, x - 4, SURFACE_Y + 1, z + d,
                                Blocks.COBBLESTONE_WALL);
                        set(level, x + 4, SURFACE_Y + 1, z + d,
                                Blocks.COBBLESTONE_WALL);
                    }
                }
                for (int[] grave : new int[][]{{-2, -2}, {0, -2},
                        {2, -2}, {-2, 1}, {2, 1}, {0, 2}}) {
                    set(level, x + grave[0], SURFACE_Y + 1,
                            z + grave[1], Blocks.STONE_BRICK_SLAB);
                    set(level, x + grave[0], SURFACE_Y + 2,
                            z + grave[1] - 1,
                            Blocks.COBBLESTONE_WALL);
                }
                decorPost(level, x, z - 1, 3, Blocks.STONE_BRICKS);
                set(level, x, SURFACE_Y + 4, z - 1,
                        Blocks.SOUL_LANTERN);
                set(level, x - 3, SURFACE_Y + 1, z + 3,
                        Blocks.DEAD_BUSH);
                set(level, x + 3, SURFACE_Y + 1, z + 3,
                        Blocks.SKELETON_SKULL);
            }
            case 7 -> { // 畑小屋 farm shed + crop plot
                box(level, x - 4, SURFACE_Y, z - 1,
                        x + 1, SURFACE_Y, z + 3, Blocks.FARMLAND);
                for (int dx = -4; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 3; dz++) {
                        if ((dx + dz) % 2 == 0) {
                            set(level, x + dx, SURFACE_Y + 1, z + dz,
                                    Blocks.WHEAT);
                        }
                    }
                }
                set(level, x - 2, SURFACE_Y + 1, z + 1, Blocks.WATER);
                for (int d = -4; d <= 1; d++) {
                    set(level, x + d, SURFACE_Y + 1, z - 2,
                            Blocks.OAK_FENCE);
                    set(level, x + d, SURFACE_Y + 1, z + 4,
                            Blocks.OAK_FENCE);
                }
                for (int dx = 2; dx <= 4; dx++) {
                    for (int dz = -2; dz <= 1; dz++) {
                        if (dx == 4 || dz == -2 || dz == 1) {
                            for (int y = 1; y <= 3; y++) {
                                set(level, x + dx, SURFACE_Y + y,
                                        z + dz, s.wall);
                            }
                        }
                    }
                }
                box(level, x + 2, SURFACE_Y + 4, z - 2,
                        x + 4, SURFACE_Y + 4, z + 1, s.roof);
                set(level, x + 3, SURFACE_Y + 1, z, Blocks.COMPOSTER);
                set(level, x + 3, SURFACE_Y + 1, z + 3, Blocks.HAY_BLOCK);
                set(level, x + 4, SURFACE_Y + 3, z + 1, banner);
            }
            case 100 -> { // 3F 女王蜘蛛の洞窟 mouth
                for (int dx = -4; dx <= 4; dx++) {
                    for (int dz = -4; dz <= 0; dz++) {
                        int h = 5 - Math.max(Math.abs(dx),
                                Math.abs(dz + 2));
                        for (int y = 1; y <= Math.max(1, h); y++) {
                            set(level, x + dx, SURFACE_Y + y, z + dz,
                                    (dx + dz + y) % 4 == 0
                                            ? Blocks.MOSSY_COBBLESTONE
                                            : Blocks.COBBLESTONE);
                        }
                    }
                }
                box(level, x - 1, SURFACE_Y + 1, z - 2,
                        x + 1, SURFACE_Y + 3, z + 1, Blocks.AIR);
                set(level, x - 2, SURFACE_Y + 3, z + 1, Blocks.COBWEB);
                set(level, x + 2, SURFACE_Y + 3, z + 1, Blocks.COBWEB);
                set(level, x, SURFACE_Y + 4, z + 1, Blocks.COBWEB);
                set(level, x - 3, SURFACE_Y + 1, z + 3,
                        Blocks.SKELETON_SKULL);
                set(level, x + 3, SURFACE_Y + 1, z + 3,
                        Blocks.SOUL_LANTERN);
            }
            case 101, 110 -> { // 7F 闘技場 / 75F コロシアム ring
                for (int dx = -4; dx <= 4; dx++) {
                    for (int dz = -4; dz <= 4; dz++) {
                        double r = Math.hypot(dx, dz);
                        if (r <= 4.2) {
                            set(level, x + dx, SURFACE_Y, z + dz,
                                    type == 110 ? Blocks.SMOOTH_QUARTZ
                                            : Blocks.SAND);
                        }
                        if (r > 3.4 && r <= 4.2
                                && !(dz == 4 && Math.abs(dx) <= 1)) {
                            set(level, x + dx, SURFACE_Y + 1, z + dz,
                                    s.wall);
                            set(level, x + dx, SURFACE_Y + 2, z + dz,
                                    s.accent);
                        }
                    }
                }
                for (int[] corner : new int[][]{{-4, -4}, {4, -4},
                        {-4, 4}, {4, 4}}) {
                    decorPost(level, x + corner[0], z + corner[1], 4,
                            s.log);
                    set(level, x + corner[0], SURFACE_Y + 5,
                            z + corner[1],
                            type == 110 ? Blocks.RED_BANNER : banner);
                }
                set(level, x, SURFACE_Y + 1, z, carpet);
            }
            case 102 -> { // 19F 十字の丘
                box(level, x - 3, SURFACE_Y + 1, z - 3,
                        x + 3, SURFACE_Y + 1, z + 3, Blocks.GRASS_BLOCK);
                box(level, x - 2, SURFACE_Y + 2, z - 2,
                        x + 2, SURFACE_Y + 2, z + 2, Blocks.GRASS_BLOCK);
                decorPost(level, x, z, 5, Blocks.STONE_BRICKS);
                set(level, x - 1, SURFACE_Y + 6, z, Blocks.STONE_BRICKS);
                set(level, x + 1, SURFACE_Y + 6, z, Blocks.STONE_BRICKS);
                set(level, x, SURFACE_Y + 6, z, Blocks.STONE_BRICKS);
                set(level, x, SURFACE_Y + 7, z, Blocks.STONE_BRICKS);
                set(level, x + 2, SURFACE_Y + 3, z + 2,
                        Blocks.STONE_BRICK_SLAB);
                set(level, x - 2, SURFACE_Y + 3, z + 2,
                        Blocks.WHITE_TULIP);
                set(level, x, SURFACE_Y + 3, z + 3, carpet);
            }
            case 103 -> { // 28F 狼ヶ原 totems
                for (int[] spot : new int[][]{{-3, 0}, {0, -2},
                        {3, 0}}) {
                    decorPost(level, x + spot[0], z + spot[1], 4,
                            s.log);
                    set(level, x + spot[0], SURFACE_Y + 5,
                            z + spot[1], Blocks.BONE_BLOCK);
                    set(level, x + spot[0] - 1, SURFACE_Y + 4,
                            z + spot[1], Blocks.BONE_BLOCK);
                    set(level, x + spot[0] + 1, SURFACE_Y + 4,
                            z + spot[1], Blocks.BONE_BLOCK);
                    set(level, x + spot[0], SURFACE_Y + 3,
                            z + spot[1] + 1, Blocks.SOUL_TORCH);
                }
                set(level, x, SURFACE_Y + 1, z + 3, Blocks.CAMPFIRE);
                set(level, x - 2, SURFACE_Y + 1, z + 3,
                        Blocks.SKELETON_SKULL);
            }
            case 104 -> { // 35F 迷いの森 signposts
                for (int[] spot : new int[][]{{0, 0}, {-3, -3},
                        {3, -2}, {-2, 3}, {3, 3}}) {
                    decorPost(level, x + spot[0], z + spot[1], 3,
                            s.log);
                    set(level, x + spot[0] + 1, SURFACE_Y + 3,
                            z + spot[1], Blocks.OAK_PLANKS);
                    set(level, x + spot[0] - 1, SURFACE_Y + 2,
                            z + spot[1], Blocks.OAK_PLANKS);
                }
                set(level, x, SURFACE_Y + 4, z, s.lamp);
                set(level, x - 4, SURFACE_Y + 1, z, Blocks.COBWEB);
                set(level, x + 4, SURFACE_Y + 1, z, Blocks.COBWEB);
            }
            case 105 -> { // 46F アリ谷 ant hill
                for (int layer = 0; layer < 4; layer++) {
                    int r = 4 - layer;
                    for (int dx = -r; dx <= r; dx++) {
                        for (int dz = -r; dz <= r; dz++) {
                            if (Math.hypot(dx, dz) <= r + 0.4) {
                                set(level, x + dx,
                                        SURFACE_Y + 1 + layer, z + dz,
                                        layer == 3
                                                ? Blocks.COARSE_DIRT
                                                : Blocks.DIRT);
                            }
                        }
                    }
                }
                box(level, x, SURFACE_Y + 2, z,
                        x, SURFACE_Y + 5, z, Blocks.AIR);
                set(level, x, SURFACE_Y + 1, z, Blocks.AIR);
                set(level, x + 4, SURFACE_Y + 1, z + 3,
                        Blocks.DEAD_BUSH);
                set(level, x - 4, SURFACE_Y + 1, z + 3,
                        Blocks.SKELETON_SKULL);
            }
            case 106 -> { // 47F 巨大花
                decorPost(level, x, z, 5, Blocks.OAK_LOG);
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        double r = Math.hypot(dx, dz);
                        if (r > 0.6 && r <= 2.3) {
                            set(level, x + dx, SURFACE_Y + 6, z + dz,
                                    Blocks.PINK_WOOL);
                        }
                    }
                }
                set(level, x, SURFACE_Y + 6, z, Blocks.YELLOW_WOOL);
                set(level, x, SURFACE_Y + 7, z, Blocks.END_ROD);
                for (int[] spot : new int[][]{{-3, 2}, {3, 2},
                        {-3, -2}, {3, -2}, {0, 4}}) {
                    set(level, x + spot[0], SURFACE_Y + 1,
                            z + spot[1], Blocks.PINK_TULIP);
                }
                set(level, x - 2, SURFACE_Y + 1, z + 4,
                        Blocks.OAK_LOG);
                set(level, x + 2, SURFACE_Y + 1, z + 4,
                        Blocks.OAK_LOG);
            }
            case 107 -> { // 48F 鍛冶小屋 smithy
                buildSmallBuilding(level, floor, x, z, s, theme, 0,
                        random);
                set(level, x + 4, SURFACE_Y + 1, z + 1, Blocks.ANVIL);
                set(level, x + 4, SURFACE_Y + 1, z - 1,
                        Blocks.FURNACE);
                set(level, x + 4, SURFACE_Y + 2, z - 1,
                        Blocks.COBBLESTONE_WALL);
                set(level, x + 4, SURFACE_Y + 3, z - 1,
                        Blocks.COBBLESTONE_WALL);
                set(level, x - 4, SURFACE_Y + 1, z + 2,
                        Blocks.WATER_CAULDRON);
                set(level, x - 4, SURFACE_Y + 1, z - 2, Blocks.BARREL);
            }
            case 108 -> { // 55F 血盟騎士団詰所
                box(level, x - 3, SURFACE_Y, z - 3,
                        x + 3, SURFACE_Y, z + 3, Blocks.SMOOTH_QUARTZ);
                for (int[] corner : new int[][]{{-3, -3}, {3, -3},
                        {-3, 3}, {3, 3}}) {
                    decorPost(level, x + corner[0], z + corner[1], 4,
                            Blocks.QUARTZ_PILLAR);
                    set(level, x + corner[0], SURFACE_Y + 5,
                            z + corner[1], Blocks.RED_BANNER);
                }
                decorRoof(level, x, z, 3, 6, Blocks.RED_TERRACOTTA);
                set(level, x, SURFACE_Y + 1, z, Blocks.RED_CARPET);
                set(level, x - 2, SURFACE_Y + 1, z - 2,
                        Blocks.IRON_BLOCK);
                set(level, x + 2, SURFACE_Y + 1, z - 2, Blocks.ANVIL);
                set(level, x, SURFACE_Y + 5, z, Blocks.LANTERN);
            }
            case 109 -> { // 74F 光る森 glow trees
                for (int[] spot : new int[][]{{-3, -2}, {3, -3},
                        {0, 2}, {-2, 3}, {3, 3}}) {
                    decorPost(level, x + spot[0], z + spot[1], 4,
                            Blocks.DARK_OAK_LOG);
                    set(level, x + spot[0], SURFACE_Y + 5,
                            z + spot[1], Blocks.SHROOMLIGHT);
                    set(level, x + spot[0] + 1, SURFACE_Y + 4,
                            z + spot[1], Blocks.SHROOMLIGHT);
                    set(level, x + spot[0] - 1, SURFACE_Y + 4,
                            z + spot[1], Blocks.GLOWSTONE);
                }
                set(level, x, SURFACE_Y + 1, z - 4,
                        Blocks.GLOW_LICHEN);
                set(level, x - 4, SURFACE_Y + 1, z,
                        Blocks.SPORE_BLOSSOM);
            }
            default -> buildSmallBuilding(level, floor, x, z, s,
                    theme, 0, random);
        }
    }

    /**
     * fix334: richer labyrinth dressing. Corridor cells (not
     * blocked, not trap / spawner rooms, not entry / exit, clear
     * of the boss room) get deterministic corner props -- banner,
     * skull, candles, soul lantern, cobweb, chiseled bookshelf,
     * barrel -- and some get a theme-colour carpet inlay. Only
     * air is filled, only in cell corners / on the floor, so
     * corridors stay passable and existing builds (retrofit)
     * are kept. Returns how many props were placed.
     */
    private static int buildDungeonDecor(ServerLevel level, int floor,
                                         int cx, int cz, Style s) {
        DungeonGeom g = dungeonGeom(floor, cx, cz);
        MazeLayout layout = mazeLayout(floor, g);
        int n = g.n();
        int theme = themeForQuadrant(floor, dungeonQuadrant(floor));
        int placed = 0;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (layout.blocked()[i][j]
                        || inDungeonRoom(layout, i, j)
                        || (i == layout.entryI()
                                && j == layout.entryJ())
                        || (i == layout.exitI()
                                && j == layout.exitJ())) {
                    continue;
                }
                int cellX = g.x0() + i * DUNGEON_CELL;
                int cellZ = g.z0() + j * DUNGEON_CELL;
                if (Math.hypot(cellX + 4 - g.ax(),
                        cellZ + 4 - g.az()) < ARENA_R + 4) {
                    continue; // boss-room disc stays as built
                }
                int hash = Math.floorMod(
                        i * 31 + j * 17 + floor * 13, 12);
                // Corner prop (rotating corner, never the
                // dead-end prop corner at +1,+1).
                int[][] corners = {{7, 1}, {1, 7}, {7, 7}};
                int[] corner = corners[hash % 3];
                int px = cellX + corner[0];
                int pz = cellZ + corner[1];
                Block prop = switch (hash) {
                    case 0, 1 -> decorBanner(theme);
                    case 2 -> Blocks.SKELETON_SKULL;
                    case 3 -> Blocks.CANDLE;
                    case 4 -> Blocks.SOUL_LANTERN;
                    case 5 -> Blocks.CHISELED_BOOKSHELF;
                    case 6 -> Blocks.BARREL;
                    case 7 -> Blocks.COBWEB;
                    case 8 -> Blocks.SOUL_CAMPFIRE;
                    default -> null;
                };
                if (prop != null) {
                    int py = prop == Blocks.COBWEB ? 9 : 1;
                    BlockPos pos = new BlockPos(px,
                            SURFACE_Y + py, pz);
                    if (level.getBlockState(pos).isAir()
                            && level.getBlockState(new BlockPos(px,
                                    SURFACE_Y, pz)).isSolidRender(
                                            level, new BlockPos(px,
                                                    SURFACE_Y, pz))) {
                        set(level, px, SURFACE_Y + py, pz, prop);
                        placed++;
                        if (prop == Blocks.CHISELED_BOOKSHELF
                                && level.getBlockState(new BlockPos(px,
                                        SURFACE_Y + 2, pz)).isAir()) {
                            set(level, px, SURFACE_Y + 2, pz,
                                    Blocks.BOOKSHELF);
                        }
                    }
                }
                // Carpet inlay in some cells (no collision).
                if (hash % 4 == 0) {
                    for (int[] spot : new int[][]{{3, 3}, {4, 3},
                            {3, 4}, {4, 4}}) {
                        BlockPos pos = new BlockPos(
                                cellX + spot[0], SURFACE_Y + 1,
                                cellZ + spot[1]);
                        if (level.getBlockState(pos).isAir()) {
                            set(level, pos.getX(), pos.getY(),
                                    pos.getZ(), decorCarpet(theme));
                            placed++;
                        }
                    }
                }
                // Hanging soul lantern in the far corner.
                if (hash % 5 == 0) {
                    BlockPos pos = new BlockPos(cellX + 7,
                            SURFACE_Y + 9, cellZ + 7);
                    if (level.getBlockState(pos).isAir()) {
                        set(level, pos.getX(), pos.getY(), pos.getZ(),
                                Blocks.SOUL_LANTERN);
                        placed++;
                    }
                }
            }
        }
        return placed;
    }

    // ---- fix335: small item props (細かいアイテム装飾) ----

    /**
     * fix335: one-time small-prop pass for an already-generated
     * floor (recorded in AincradFloorData, never repeats).
     * Reference: mikura-blog accessories (plant small props /
     * light-source small props / hanging small props) and the
     * user's Pinterest board of outdoor small-item decor
     * (403, unread -- title only). Props only fill air above
     * natural ground / in labyrinth corners, so player builds
     * are not overwritten.
     */
    private static void ensureSmallProps(ServerLevel level, int floor,
                                         AincradFloorData data) {
        if (data.hasDecor335(floor)
                || data.isGenerated(floor)) { // fix495
            return;
        }
        BlockPos c = center(floor);
        int[] counts = buildSmallProps(level, floor, c.getX(),
                c.getZ(), styleFor(floor));
        data.markDecor335(floor);
        SaoMod.LOGGER.info(
                "Aincrad floor {} small-prop retrofit (fix335): "
                        + "{} field props, {} labyrinth props",
                floor, counts[0], counts[1]);
    }

    /** fix335: field + labyrinth small item props. */
    private static int[] buildSmallProps(ServerLevel level, int floor,
                                         int cx, int cz, Style s) {
        if (wideFieldFloor(floor) || floor == 75 || floor == 100) {
            return new int[]{0, 0}; // stay fixed (fix434/fix436)
        }
        int field = wholeDungeonFloor(floor) ? 0
                : buildFieldProps(level, floor, cx, cz, s);
        int dungeon = buildDungeonProps(level, floor, cx, cz, s);
        return new int[]{field, dungeon};
    }

    private static void setState(ServerLevel level, int x, int y,
                                 int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, 2);
    }

    private static boolean airAt(ServerLevel level, int x, int y,
                                 int z) {
        return level.getBlockState(new BlockPos(x, y, z)).isAir();
    }

    /** Persistent leaves (never decay away). */
    private static BlockState propLeaves(Block leaves) {
        return leaves.defaultBlockState()
                .setValue(LeavesBlock.PERSISTENT, true);
    }

    /** Theme flower in a pot. */
    private static Block propPotted(int theme) {
        return new Block[]{Blocks.POTTED_POPPY,
                Blocks.POTTED_DANDELION, Blocks.POTTED_LILY_OF_THE_VALLEY,
                Blocks.POTTED_BLUE_ORCHID, Blocks.POTTED_AZURE_BLUET,
                Blocks.POTTED_DEAD_BUSH, Blocks.POTTED_RED_TULIP,
                Blocks.POTTED_ALLIUM, Blocks.POTTED_ORANGE_TULIP,
                Blocks.POTTED_CRIMSON_FUNGUS}[theme];
    }

    /** Theme leaves for planters. */
    private static Block propLeafBlock(int theme) {
        return new Block[]{Blocks.OAK_LEAVES, Blocks.SPRUCE_LEAVES,
                Blocks.JUNGLE_LEAVES, Blocks.BIRCH_LEAVES,
                Blocks.MOSS_BLOCK, Blocks.SPRUCE_LEAVES,
                Blocks.CHERRY_LEAVES, Blocks.AZALEA_LEAVES,
                Blocks.ACACIA_LEAVES, Blocks.NETHER_WART_BLOCK}[theme];
    }

    /**
     * Open trapdoors standing around a 1-block planter, the
     * reference site's planter / coral-bed frame.
     */
    private static void propTrapdoorRing(ServerLevel level, int x,
                                         int z, Block trapdoor) {
        Direction[] dirs = {Direction.NORTH, Direction.SOUTH,
                Direction.WEST, Direction.EAST};
        int[][] offs = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        for (int i = 0; i < 4; i++) {
            setState(level, x + offs[i][0], SURFACE_Y + 1,
                    z + offs[i][1],
                    trapdoor.defaultBlockState()
                            .setValue(TrapDoorBlock.FACING, dirs[i])
                            .setValue(TrapDoorBlock.OPEN, true)
                            .setValue(TrapDoorBlock.HALF, Half.BOTTOM));
        }
    }

    /**
     * fix335: scatter 1-3 block small props over the field
     * quadrants (never the labyrinth quadrant, safe zones,
     * roads, the landmark feature or the floor-55 nest).
     * Types rotate: 植木 planter / 珊瑚花壇 coral bed /
     * 灯篭 hopper lantern / 焚き火光源 campfire seats /
     * 吊り下げ hanging plant light / 店の提灯 shop lantern /
     * 樽と鉢 barrel + pot / 読書 reading nook / 水盤 water
     * cauldron / ベンチ bench / 市場 market crate /
     * スイートベリー sweet-berry planter. Colours follow the
     * quadrant theme. Returns how many were placed.
     */
    private static int buildFieldProps(ServerLevel level, int floor,
                                       int cx, int cz, Style s) {
        Random random = new Random(0xDEC0335L + floor * 2246822519L);
        int radius = radiusFor(floor);
        int target = floor == 100 ? 36 : floor <= 20 ? 120 : 84;
        int[] feature = featureCenter(floor, cx, cz);
        int[] nest = whiteWyrmNestCenter(cx, cz);
        List<int[]> placedAt = new ArrayList<>();
        int placed = 0;
        for (int attempt = 0; attempt < 2400 && placed < target;
                attempt++) {
            int inner = mainTownFloor(floor)
                    ? gateSafeRadius(floor) + 4 : 10;
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = inner + random.nextDouble()
                    * (radius - inner - 8);
            int x = cx + (int) Math.round(Math.cos(angle) * dist);
            int z = cz + (int) Math.round(Math.sin(angle) * dist);
            int dx = x - cx;
            int dz = z - cz;
            if (quadrantOf(dx, dz) == dungeonQuadrant(floor)
                    || quadrantOf(dx, dz) < 0
                    || isSafeZone(floor, cx, cz, x, z)
                    || Math.abs(dx) <= 5 || Math.abs(dz) <= 5
                    || Math.abs(Math.abs(dx) - Math.abs(dz)) <= 4
                    || Math.hypot(x - feature[0], z - feature[1]) < 20
                    || (floor == WHITE_WYRM_NEST_FLOOR
                            && Math.hypot(x - nest[0], z - nest[1]) < 22)) {
                continue;
            }
            boolean tooClose = false;
            for (int[] other : placedAt) {
                if (Math.hypot(x - other[0], z - other[1]) < 6) {
                    tooClose = true;
                    break;
                }
            }
            if (tooClose || !naturalGround(level, s, x, z)) {
                continue;
            }
            // 3x3 footprint, 4 high, must be open air so the
            // prop never clips a tree / building / player build.
            boolean clear = true;
            for (int ox = -1; ox <= 1 && clear; ox++) {
                for (int oz = -1; oz <= 1 && clear; oz++) {
                    for (int oy = 1; oy <= 4; oy++) {
                        if (!airAt(level, x + ox, SURFACE_Y + oy,
                                z + oz)) {
                            clear = false;
                            break;
                        }
                    }
                }
            }
            if (!clear) {
                continue;
            }
            int type = Math.floorMod(placed * 5 + floor, 12);
            int theme = themeForQuadrant(floor, quadrantOf(dx, dz));
            buildFieldProp(level, x, z, theme, type, random);
            placedAt.add(new int[]{x, z});
            placed++;
        }
        return placed;
    }

    /** fix335: one field small prop (types in buildFieldProps). */
    private static void buildFieldProp(ServerLevel level, int x, int z,
                                       int theme, int type,
                                       Random random) {
        int y = SURFACE_Y;
        switch (type) {
            case 0 -> { // 植木 planter: composter + leaves, trapdoor frame
                set(level, x, y + 1, z, Blocks.COMPOSTER);
                setState(level, x, y + 2, z,
                        propLeaves(propLeafBlock(theme)));
                propTrapdoorRing(level, x, z, Blocks.OAK_TRAPDOOR);
            }
            case 1 -> { // 珊瑚花壇 coral bed: roots + azalea, trapdoor frame
                set(level, x, y + 1, z, Blocks.MANGROVE_ROOTS);
                set(level, x, y + 2, z, theme % 2 == 0
                        ? Blocks.FLOWERING_AZALEA : Blocks.AZALEA);
                propTrapdoorRing(level, x, z, Blocks.SPRUCE_TRAPDOOR);
            }
            case 2 -> { // 灯篭 hopper lantern: hopper base + end rod + lantern
                set(level, x, y + 1, z, Blocks.HOPPER);
                set(level, x, y + 2, z, Blocks.END_ROD);
                set(level, x, y + 3, z, Blocks.LANTERN);
            }
            case 3 -> { // 焚き火光源 campfire + log seats
                set(level, x, y + 1, z, Blocks.CAMPFIRE);
                set(level, x - 1, y + 1, z, Blocks.OAK_LOG);
                set(level, x + 1, y + 1, z, Blocks.OAK_LOG);
                set(level, x, y + 1, z + 1, Blocks.SPRUCE_LOG);
            }
            case 4 -> { // 吊り下げ hanging plant light
                for (int oy = 1; oy <= 3; oy++) {
                    set(level, x - 1, y + oy, z, Blocks.OAK_FENCE);
                }
                setState(level, x, y + 4, z,
                        Blocks.OAK_SLAB.defaultBlockState()
                                .setValue(SlabBlock.TYPE, SlabType.TOP));
                setState(level, x - 1, y + 4, z,
                        propLeaves(propLeafBlock(theme)));
                set(level, x, y + 3, z, Blocks.CHAIN);
                setState(level, x, y + 2, z,
                        Blocks.LANTERN.defaultBlockState()
                                .setValue(LanternBlock.HANGING, true));
            }
            case 5 -> { // 店の提灯 shop lantern: post + banner + lantern
                for (int oy = 1; oy <= 2; oy++) {
                    set(level, x, y + oy, z, Blocks.OAK_FENCE);
                }
                set(level, x, y + 3, z, Blocks.LANTERN);
                set(level, x + 1, y + 1, z, decorBanner(theme));
            }
            case 6 -> { // 樽と鉢 barrel + potted flower + candle
                set(level, x, y + 1, z, Blocks.BARREL);
                set(level, x, y + 2, z, propPotted(theme));
                setState(level, x + 1, y + 1, z,
                        Blocks.CANDLE.defaultBlockState()
                                .setValue(CandleBlock.LIT, true)
                                .setValue(CandleBlock.CANDLES, 3));
            }
            case 7 -> { // 読書 reading nook: bookshelf + candle + lectern
                set(level, x, y + 1, z, Blocks.CHISELED_BOOKSHELF);
                setState(level, x, y + 2, z,
                        Blocks.CANDLE.defaultBlockState()
                                .setValue(CandleBlock.LIT, true));
                set(level, x + 1, y + 1, z, Blocks.LECTERN);
            }
            case 8 -> { // 水盤 water cauldron + amethyst
                setState(level, x, y + 1, z,
                        Blocks.WATER_CAULDRON.defaultBlockState()
                                .setValue(LayeredCauldronBlock.LEVEL, 3));
                set(level, x + 1, y + 1, z, Blocks.AMETHYST_CLUSTER);
                set(level, x - 1, y + 1, z, Blocks.SMALL_AMETHYST_BUD);
            }
            case 9 -> { // ベンチ bench: two stairs + lantern
                for (int ox = 0; ox <= 1; ox++) {
                    setState(level, x + ox, y + 1, z,
                            Blocks.SPRUCE_STAIRS.defaultBlockState()
                                    .setValue(StairBlock.FACING,
                                            Direction.SOUTH));
                }
                set(level, x - 1, y + 1, z, Blocks.LANTERN);
            }
            case 10 -> { // 市場 market crate: barrel + produce + carpet
                set(level, x, y + 1, z, Blocks.BARREL);
                set(level, x, y + 2, z, switch (theme % 3) {
                    case 0 -> Blocks.PUMPKIN;
                    case 1 -> Blocks.MELON;
                    default -> Blocks.HAY_BLOCK;
                });
                set(level, x, y + 1, z + 1, decorCarpet(theme));
            }
            default -> { // スイートベリー sweet-berry planter
                set(level, x, y + 1, z, Blocks.COMPOSTER);
                setState(level, x, y + 2, z,
                        Blocks.SWEET_BERRY_BUSH.defaultBlockState()
                                .setValue(SweetBerryBushBlock.AGE, 3));
                propTrapdoorRing(level, x, z, Blocks.BIRCH_TRAPDOOR);
            }
        }
    }

    /**
     * fix335: labyrinth small props in the corner fix334 left
     * alone (+1,+1; only if still air, so dead-end props and
     * player builds stay), plus a hanging chain lantern in
     * some cells. Corridor cells only -- not trap / spawner
     * rooms, entry / exit or the boss room -- and corners
     * only, so passages stay passable.
     */
    private static int buildDungeonProps(ServerLevel level, int floor,
                                         int cx, int cz, Style s) {
        DungeonGeom g = dungeonGeom(floor, cx, cz);
        MazeLayout layout = mazeLayout(floor, g);
        int n = g.n();
        int theme = themeForQuadrant(floor, dungeonQuadrant(floor));
        int placed = 0;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (layout.blocked()[i][j]
                        || inDungeonRoom(layout, i, j)
                        || (i == layout.entryI()
                                && j == layout.entryJ())
                        || (i == layout.exitI()
                                && j == layout.exitJ())) {
                    continue;
                }
                int cellX = g.x0() + i * DUNGEON_CELL;
                int cellZ = g.z0() + j * DUNGEON_CELL;
                if (Math.hypot(cellX + 4 - g.ax(),
                        cellZ + 4 - g.az()) < ARENA_R + 4) {
                    continue; // boss-room disc stays as built
                }
                int hash = Math.floorMod(
                        i * 41 + j * 23 + floor * 7, 10);
                int px = cellX + 1;
                int pz = cellZ + 1;
                BlockPos floorPos = new BlockPos(px, SURFACE_Y, pz);
                if (airAt(level, px, SURFACE_Y + 1, pz)
                        && airAt(level, px, SURFACE_Y + 2, pz)
                        && level.getBlockState(floorPos)
                                .isSolidRender(level, floorPos)) {
                    switch (hash) {
                        case 0 -> { // 樽とろうそく barrel + candles
                            set(level, px, SURFACE_Y + 1, pz,
                                    Blocks.BARREL);
                            setState(level, px, SURFACE_Y + 2, pz,
                                    Blocks.CANDLE.defaultBlockState()
                                            .setValue(CandleBlock.LIT,
                                                    true)
                                            .setValue(CandleBlock.CANDLES,
                                                    4));
                            placed++;
                        }
                        case 1 -> { // 鉢植え potted plant on hopper
                            set(level, px, SURFACE_Y + 1, pz,
                                    Blocks.HOPPER);
                            set(level, px, SURFACE_Y + 2, pz,
                                    propPotted(theme));
                            placed++;
                        }
                        case 2 -> { // 灯篭 soul lantern on wall post
                            set(level, px, SURFACE_Y + 1, pz,
                                    Blocks.COBBLESTONE_WALL);
                            set(level, px, SURFACE_Y + 2, pz,
                                    Blocks.SOUL_LANTERN);
                            placed++;
                        }
                        case 3 -> { // 本棚とろうそく bookshelf + candle
                            set(level, px, SURFACE_Y + 1, pz,
                                    Blocks.CHISELED_BOOKSHELF);
                            setState(level, px, SURFACE_Y + 2, pz,
                                    Blocks.CANDLE.defaultBlockState()
                                            .setValue(CandleBlock.LIT,
                                                    true));
                            placed++;
                        }
                        case 4 -> { // 水晶 amethyst on stone
                            set(level, px, SURFACE_Y + 1, pz,
                                    Blocks.STONE);
                            set(level, px, SURFACE_Y + 2, pz,
                                    Blocks.AMETHYST_CLUSTER);
                            placed++;
                        }
                        case 5 -> { // 植木 composter + leaves
                            set(level, px, SURFACE_Y + 1, pz,
                                    Blocks.COMPOSTER);
                            setState(level, px, SURFACE_Y + 2, pz,
                                    propLeaves(propLeafBlock(theme)));
                            placed++;
                        }
                        default -> {
                            // 6-9: leave the corner empty
                        }
                    }
                }
                // 吊り下げ hanging chain lantern, far corner.
                if (hash % 4 == 1
                        && airAt(level, cellX + 1, SURFACE_Y + 9,
                                cellZ + 7)
                        && airAt(level, cellX + 1, SURFACE_Y + 8,
                                cellZ + 7)) {
                    set(level, cellX + 1, SURFACE_Y + 9, cellZ + 7,
                            Blocks.CHAIN);
                    setState(level, cellX + 1, SURFACE_Y + 8,
                            cellZ + 7,
                            Blocks.SOUL_LANTERN.defaultBlockState()
                                    .setValue(LanternBlock.HANGING,
                                            true));
                    placed++;
                }
            }
        }
        return placed;
    }

    /**
     * fix427: grand quadrant architecture. Every quadrant gets
     * theme-colour lamp/banner posts along its diagonal avenue,
     * two grand arches over the avenue (the dungeon quadrant
     * gets one grand entrance arch outside the labyrinth mouth
     * instead), and up to three large builds -- pavilion,
     * fountain plaza, monument obelisk -- on plots that pass
     * the same clear-ground checks as the outer districts, so
     * towns, settlements, gates, the landmark, the labyrinth
     * and player builds are never overwritten. Returns how
     * many large builds were placed.
     */
    private static int buildGrandQuadrants(ServerLevel level, int floor,
                                           int cx, int cz, Style s) {
        if (wholeDungeonFloor(floor) || wideFieldFloor(floor)) {
            return 0; // fix432/fix434: no quadrant architecture
        }
        int f = scaleFor(floor) / 2;
        int[] feature = featureCenter(floor, cx, cz);
        DungeonGeom maze = dungeonGeom(floor, cx, cz);
        int placed = 0;
        for (int q = 0; q < 4; q++) {
            int[] sign = QUADRANT_SIGNS[q];
            int theme = themeForQuadrant(floor, q);
            Block banner = decorBanner(theme);
            // Lamp/banner avenue posts flanking the diagonal.
            for (int d = 24 * f; d <= 72 * f; d += 16 * f) {
                for (int side = -1; side <= 1; side += 2) {
                    int x = cx + sign[0] * d + side * sign[1] * 4;
                    int z = cz + sign[1] * d - side * sign[0] * 4;
                    if (quadrantOf(x - cx, z - cz) != q
                            || isSafeZone(floor, cx, cz, x, z)
                            || !airAt(level, x, SURFACE_Y + 1, z)
                            || !naturalGround(level, s, x, z)) {
                        continue;
                    }
                    for (int y = 1; y <= 4; y++) {
                        set(level, x, SURFACE_Y + y, z,
                                y == 4 ? Blocks.GOLD_BLOCK
                                        : Blocks.QUARTZ_PILLAR);
                    }
                    set(level, x, SURFACE_Y + 5, z, s.lamp);
                    set(level, x, SURFACE_Y + 3, z + 1, banner);
                }
            }
            // Grand arches over the avenue.
            if (q == dungeonQuadrant(floor)) {
                int cornerX = sign[0] > 0 ? maze.x0()
                        : maze.x0() + maze.n() * DUNGEON_CELL;
                int cornerZ = sign[1] > 0 ? maze.z0()
                        : maze.z0() + maze.n() * DUNGEON_CELL;
                placed += buildGrandArch(level, floor, cx, cz, s,
                        cornerX - sign[0] * 9, cornerZ - sign[1] * 9,
                        sign, banner) ? 1 : 0;
            } else {
                for (int d : new int[]{36 * f, 64 * f}) {
                    placed += buildGrandArch(level, floor, cx, cz, s,
                            cx + sign[0] * d, cz + sign[1] * d,
                            sign, banner) ? 1 : 0;
                }
            }
            // Large builds on clear plots in this quadrant.
            int[][] spots = {{58, 30}, {30, 58}, {76, 44},
                    {44, 76}, {92, 60}, {60, 92}, {104, 36},
                    {36, 104}};
            int builtHere = 0;
            for (int i = 0; i < spots.length && builtHere < 3; i++) {
                int[] spot = spots[(i + q * 2) % spots.length];
                int x = cx + sign[0] * spot[0] * f;
                int z = cz + sign[1] * spot[1] * f;
                if (isSafeZone(floor, cx, cz, x, z)
                        || (x >= maze.x0() - 8
                                && x <= maze.x0()
                                        + maze.n() * DUNGEON_CELL + 8
                                && z >= maze.z0() - 8
                                && z <= maze.z0()
                                        + maze.n() * DUNGEON_CELL + 8)
                        || !naturalGround(level, s, x, z)
                        || !plotClear(level, floor, cx, cz, s, x, z,
                                7, feature)) {
                    continue;
                }
                boolean clearAbove = true;
                for (int ox = -7; ox <= 7 && clearAbove; ox++) {
                    for (int oz = -7; oz <= 7 && clearAbove; oz++) {
                        for (int y = 7; y <= 13; y++) {
                            if (!airAt(level, x + ox,
                                    SURFACE_Y + y, z + oz)) {
                                clearAbove = false;
                                break;
                            }
                        }
                    }
                }
                if (!clearAbove) {
                    continue;
                }
                buildGrandBuild(level, x, z, s, theme,
                        Math.floorMod(builtHere + q, 3));
                builtHere++;
                placed++;
            }
        }
        return placed;
    }

    /** One grand arch across a diagonal avenue (fix427). */
    private static boolean buildGrandArch(ServerLevel level, int floor,
                                          int cx, int cz, Style s,
                                          int ax, int az, int[] sign,
                                          Block banner) {
        // Pillars stand perpendicular to the avenue diagonal.
        int[][] pillars = new int[2][2];
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? -7 : 7;
            pillars[i][0] = ax + side * sign[1];
            pillars[i][1] = az - side * sign[0];
            int x = pillars[i][0];
            int z = pillars[i][1];
            if (isSafeZone(floor, cx, cz, x, z)
                    || !naturalGround(level, s, x, z)) {
                return false;
            }
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    for (int y = 1; y <= 12; y++) {
                        if (!airAt(level, x + ox, SURFACE_Y + y,
                                z + oz)) {
                            return false;
                        }
                    }
                }
            }
        }
        for (int[] pillar : pillars) {
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    for (int y = 1; y <= 10; y++) {
                        set(level, pillar[0] + ox, SURFACE_Y + y,
                                pillar[1] + oz,
                                y == 1 || y == 10
                                        ? Blocks.GOLD_BLOCK
                                        : ox == 0 && oz == 0
                                                ? s.accent
                                                : Blocks.QUARTZ_PILLAR);
                    }
                }
            }
            set(level, pillar[0], SURFACE_Y + 13, pillar[1],
                    Blocks.END_ROD);
        }
        // Lintel + theme banner + lanterns over the avenue.
        for (int t = -7; t <= 7; t++) {
            int x = ax + t * sign[1];
            int z = az - t * sign[0];
            set(level, x, SURFACE_Y + 11, z,
                    t % 3 == 0 ? Blocks.GOLD_BLOCK : s.accent);
            set(level, x, SURFACE_Y + 12, z, Blocks.SMOOTH_QUARTZ);
        }
        set(level, ax, SURFACE_Y + 10, az, banner);
        set(level, ax, SURFACE_Y + 9, az, banner);
        set(level, ax + 3 * sign[1], SURFACE_Y + 10,
                az - 3 * sign[0], s.lamp);
        set(level, ax - 3 * sign[1], SURFACE_Y + 10,
                az + 3 * sign[0], s.lamp);
        return true;
    }

    /** Pavilion / fountain / monument, 13x13 (fix427). */
    private static void buildGrandBuild(ServerLevel level, int x, int z,
                                        Style s, int theme, int type) {
        Block banner = decorBanner(theme);
        Block carpet = decorCarpet(theme);
        Block wool = decorWool(theme);
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > 6.5) {
                    continue;
                }
                set(level, x + dx, SURFACE_Y, z + dz,
                        r > 5.5 ? s.accent
                                : (dx + dz) % 2 == 0 ? s.plaza : s.road);
            }
        }
        if (type == 0) { // 東屋 pavilion
            for (int[] corner : new int[][]{{-5, -5}, {5, -5},
                    {-5, 5}, {5, 5}}) {
                for (int y = 1; y <= 7; y++) {
                    set(level, x + corner[0], SURFACE_Y + y,
                            z + corner[1],
                            y == 7 ? Blocks.GOLD_BLOCK
                                    : Blocks.QUARTZ_PILLAR);
                }
                set(level, x + corner[0], SURFACE_Y + 5,
                        z + corner[1] + (corner[1] > 0 ? 1 : -1),
                        banner);
            }
            decorRoof(level, x, z, 6, 8, wool);
            set(level, x, SURFACE_Y + 15, z, Blocks.END_ROD);
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) {
                        set(level, x + dx, SURFACE_Y + 1, z + dz,
                                carpet);
                    }
                }
            }
            set(level, x, SURFACE_Y + 1, z, Blocks.CRYING_OBSIDIAN);
            set(level, x, SURFACE_Y + 2, z, Blocks.END_ROD);
            set(level, x - 3, SURFACE_Y + 1, z - 3, s.lamp);
            set(level, x + 3, SURFACE_Y + 1, z + 3, s.lamp);
        } else if (type == 1) { // 噴水 fountain plaza
            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    double r = Math.hypot(dx, dz);
                    if (r <= 3.5) {
                        set(level, x + dx, SURFACE_Y, z + dz,
                                Blocks.WATER);
                    } else if (r <= 4.5) {
                        set(level, x + dx, SURFACE_Y + 1, z + dz,
                                s.accent);
                    }
                }
            }
            for (int y = 1; y <= 3; y++) {
                set(level, x, SURFACE_Y + y, z, Blocks.QUARTZ_PILLAR);
            }
            set(level, x, SURFACE_Y + 4, z, Blocks.SEA_LANTERN);
            set(level, x, SURFACE_Y + 5, z, Blocks.END_ROD);
            for (int[] corner : new int[][]{{-6, -6}, {6, -6},
                    {-6, 6}, {6, 6}}) {
                for (int y = 1; y <= 4; y++) {
                    set(level, x + corner[0], SURFACE_Y + y,
                            z + corner[1], Blocks.QUARTZ_PILLAR);
                }
                set(level, x + corner[0], SURFACE_Y + 5,
                        z + corner[1], s.lamp);
                set(level, x + corner[0], SURFACE_Y + 3,
                        z + corner[1] + (corner[1] > 0 ? 1 : -1),
                        banner);
            }
        } else { // 記念塔 monument obelisk
            box(level, x - 5, SURFACE_Y + 1, z - 5,
                    x + 5, SURFACE_Y + 1, z + 5, s.accent);
            box(level, x - 4, SURFACE_Y + 2, z - 4,
                    x + 4, SURFACE_Y + 2, z + 4, s.plaza);
            box(level, x - 3, SURFACE_Y + 3, z - 3,
                    x + 3, SURFACE_Y + 3, z + 3, s.accent);
            for (int y = 4; y <= 12; y++) {
                set(level, x, SURFACE_Y + y, z,
                        y % 3 == 0 ? Blocks.GOLD_BLOCK
                                : Blocks.QUARTZ_PILLAR);
                if (y <= 6) {
                    set(level, x + 1, SURFACE_Y + y, z, s.accent);
                    set(level, x - 1, SURFACE_Y + y, z, s.accent);
                    set(level, x, SURFACE_Y + y, z + 1, s.accent);
                    set(level, x, SURFACE_Y + y, z - 1, s.accent);
                }
            }
            set(level, x, SURFACE_Y + 13, z, Blocks.END_ROD);
            for (int[] corner : new int[][]{{-5, -5}, {5, -5},
                    {-5, 5}, {5, 5}}) {
                set(level, x + corner[0], SURFACE_Y + 2,
                        z + corner[1], s.lamp);
                set(level, x + corner[0], SURFACE_Y + 3,
                        z + corner[1], banner);
            }
            for (int d = 4; d <= 6; d++) {
                set(level, x, SURFACE_Y + 1, z + d, carpet);
            }
        }
    }


    // ---- fix444: valley scenery (video world) ------------------
    // Terraced green hills, cherry / pink trees, conifers, snow
    // peaks, red-roof half-timber houses, floating islets, snow
    // cabins and red-wasteland ruin pillars, scattered over each
    // floor's field as a one-time pass (fresh build or retrofit
    // on next visit). Plots must be clear natural ground with
    // open sky above, so towns, settlements, the labyrinth, the
    // boss arena, landmarks and player builds are never
    // overwritten. Whole-dungeon floors and floor 100 (boss room
    // only) have no field and are skipped.

    private static void ensureValley444(ServerLevel level, int floor,
                                        AincradFloorData data) {
        if (data.hasDecor444(floor)
                || data.isGenerated(floor)) { // fix495
            return;
        }
        BlockPos c = center(floor);
        int placed = buildValley444(level, floor, c.getX(), c.getZ(),
                styleFor(floor));
        data.markDecor444(floor);
        SaoMod.LOGGER.info(
                "Aincrad floor {} valley scenery (fix444): {} builds",
                floor, placed);
    }

    /** Motif ids: 0 terrace, 1 half-timber, 2 floating islet,
     *  3 snow cabin, 4 red ruin. Order follows the floor's
     *  world so snow floors read snowy, red floors ruined, and
     *  green floors terraced with cherry trees. */
    private static int[] valleyMotifs444(int floor) {
        if (wideFieldFloor(floor)) {
            return switch (wideFieldBiome(floor)) {
                case W_SNOW -> new int[]{3, 2, 0, 3};
                case W_DESERT, W_VOLCANO, W_WOLF ->
                        new int[]{4, 2, 1, 4};
                case W_SAVANNA -> new int[]{0, 1, 2, 4};
                default -> new int[]{0, 1, 2, 0}; // jungle
            };
        }
        int theme = themeForQuadrant(floor, 0);
        // BAND themes: 0 grass 1 rocky 2 jungle 3 water 4 ice
        // 5 stone 6 red/desert 7 dark 8 autumn 9 black/red.
        return switch (theme) {
            case 4 -> new int[]{3, 2, 0, 3};
            case 6, 9 -> new int[]{4, 2, 1, 4};
            case 1, 5, 7 -> new int[]{1, 4, 2, 3};
            default -> new int[]{0, 1, 2, 0};
        };
    }

    private static int buildValley444(ServerLevel level, int floor,
                                      int cx, int cz, Style s) {
        if (wholeDungeonFloor(floor) || floor == 100) {
            return 0;
        }
        boolean wide = wideFieldFloor(floor);
        Random random = new Random(0x444A11L + floor * 2654435761L);
        int radius = radiusFor(floor);
        int[] motifs = valleyMotifs444(floor);
        int target = floor <= 20 ? 4 : 3;
        int[] feature = featureCenter(floor, cx, cz);
        int[] arena = arenaCenter(floor, cx, cz);
        int[] nest = whiteWyrmNestCenter(cx, cz);
        List<int[]> placedAt = new ArrayList<>();
        int placed = 0;
        for (int attempt = 0; attempt < 9000 && placed < target;
                attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = 26 + random.nextDouble()
                    * Math.max(10, radius - 44);
            int x = cx + (int) Math.round(Math.cos(angle) * dist);
            int z = cz + (int) Math.round(Math.sin(angle) * dist);
            int dx = x - cx;
            int dz = z - cz;
            if (Math.hypot(dx, dz) + 10 > radius - 3
                    || isSafeZone(floor, cx, cz, x, z)
                    || Math.abs(dx) <= 12 || Math.abs(dz) <= 12
                    || Math.abs(Math.abs(dx) - Math.abs(dz)) <= 10
                    || Math.hypot(x - arena[0], z - arena[1]) < 38
                    || Math.hypot(x - feature[0], z - feature[1])
                            < (floor == 47 ? 40 : 26)
                    || (floor == 55
                            && Math.hypot(x - nest[0], z - nest[1]) < 34)
                    || (!wide
                            && quadrantOf(dx, dz)
                                    == dungeonQuadrant(floor))) {
                continue;
            }
            boolean separated = true;
            for (int[] p : placedAt) {
                if (Math.hypot(x - p[0], z - p[1]) < 34) {
                    separated = false;
                    break;
                }
            }
            if (!separated) {
                continue;
            }
            int baseY = wide ? groundY(level, x, z) - 1 : SURFACE_Y;
            if (baseY < SURFACE_Y - 1
                    || !valleyPlotClear444(level, floor, cx, cz, s,
                            x, z, baseY, wide)) {
                continue;
            }
            int motif = motifs[(placed + floor) % motifs.length];
            switch (motif) {
                case 0 -> buildTerrace444(level, x, baseY, z, random);
                case 1 -> buildHalfTimber444(level, x, baseY, z, random);
                case 2 -> buildFloatingIslet444(level, x, baseY, z, random);
                case 3 -> buildSnowCabin444(level, x, baseY, z, random);
                default -> buildRedRuin444(level, x, baseY, z, random);
            }
            placedAt.add(new int[]{x, z});
            placed++;
        }
        return placed;
    }

    /** Clear natural plot, open sky to +19 (floating islet). */
    private static boolean valleyPlotClear444(ServerLevel level,
                                              int floor, int cx, int cz,
                                              Style s, int x, int z,
                                              int baseY, boolean wide) {
        for (int ox = -9; ox <= 9; ox++) {
            for (int oz = -9; oz <= 9; oz++) {
                if (Math.hypot(ox, oz) > 9.5) {
                    continue;
                }
                int px = x + ox;
                int pz = z + oz;
                if (isSafeZone(floor, cx, cz, px, pz)) {
                    return false;
                }
                if (wide) {
                    int gy = groundY(level, px, pz);
                    if (gy < 0 || Math.abs(gy - 1 - baseY) > 3) {
                        return false;
                    }
                } else if (!naturalGround(level, s, px, pz)) {
                    return false;
                }
                for (int y = baseY + 1; y <= baseY + 19; y++) {
                    BlockPos pos = new BlockPos(px, y, pz);
                    var state = level.getBlockState(pos);
                    if (!state.isAir() && !state
                            .getCollisionShape(level, pos).isEmpty()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Cherry / pink tree or conifer, trunk from baseY+1. */
    private static void valleyTree444(ServerLevel level, int x,
                                      int baseY, int z, boolean cherry,
                                      Random random) {
        Block log = cherry ? Blocks.CHERRY_LOG : Blocks.SPRUCE_LOG;
        Block leaves = cherry ? Blocks.CHERRY_LEAVES
                : Blocks.SPRUCE_LEAVES;
        int trunk = cherry ? 4 + random.nextInt(2)
                : 6 + random.nextInt(3);
        for (int y = 1; y <= trunk; y++) {
            set(level, x, baseY + y, z, log);
        }
        if (cherry) {
            for (int layer = 0; layer < 3; layer++) {
                int rad = layer == 1 ? 2 : 1;
                for (int ox = -rad; ox <= rad; ox++) {
                    for (int oz = -rad; oz <= rad; oz++) {
                        if (ox == 0 && oz == 0 && layer < 2) {
                            continue;
                        }
                        if (Math.abs(ox) == rad && Math.abs(oz) == rad
                                && random.nextBoolean()) {
                            continue;
                        }
                        setState(level, x + ox, baseY + trunk + layer,
                                z + oz, propLeaves(leaves));
                    }
                }
            }
            for (int i = 0; i < 6; i++) {
                int px = x - 2 + random.nextInt(5);
                int pz = z - 2 + random.nextInt(5);
                if (airAt(level, px, baseY + 1, pz)) {
                    set(level, px, baseY + 1, pz, Blocks.PINK_PETALS);
                }
            }
        } else {
            for (int layer = 0; layer < 4; layer++) {
                int rad = Math.max(0, 2 - layer / 2);
                int y = baseY + trunk - 2 + layer;
                for (int ox = -rad; ox <= rad; ox++) {
                    for (int oz = -rad; oz <= rad; oz++) {
                        if (ox == 0 && oz == 0) {
                            continue;
                        }
                        setState(level, x + ox, y, z + oz,
                                propLeaves(leaves));
                    }
                }
            }
            setState(level, x, baseY + trunk + 2, z,
                    propLeaves(leaves));
        }
    }

    /** 段々畑の緑丘陵: stepped crop terraces + cherry trees. */
    private static void buildTerrace444(ServerLevel level, int x,
                                        int baseY, int z, Random random) {
        Block[] crops = {Blocks.WHEAT, Blocks.CARROTS,
                Blocks.POTATOES, Blocks.BEETROOTS};
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > 8.5) {
                    continue;
                }
                int step = r > 6.5 ? 1 : r > 4.5 ? 2 : r > 2.5 ? 3 : 4;
                for (int y = 1; y <= step; y++) {
                    set(level, x + dx, baseY + y, z + dz,
                            y == step ? Blocks.GRASS_BLOCK
                                    : Blocks.DIRT);
                }
                // Crop rows on the flat of each terrace ring.
                if (step <= 3 && (dx + dz) % 2 == 0
                        && Math.abs(dx) > 1) {
                    set(level, x + dx, baseY + step, z + dz,
                            Blocks.FARMLAND);
                    set(level, x + dx, baseY + step + 1, z + dz,
                            crops[Math.floorMod(step + dx, crops.length)]);
                }
                if (dz == 0 && dx > 2) { // irrigation channel
                    set(level, x + dx, baseY + step, z + dz,
                            Blocks.WATER);
                }
            }
        }
        valleyTree444(level, x, baseY + 4, z, true, random);
        valleyTree444(level, x - 6, baseY + 1, z + 5, true, random);
        valleyTree444(level, x + 6, baseY + 1, z - 5, false, random);
        set(level, x + 3, baseY + 2, z + 6, Blocks.LANTERN);
        set(level, x - 3, baseY + 2, z - 6, Blocks.LANTERN);
    }

    /** 赤屋根ハーフティンバー家: white walls, dark beams. */
    private static void buildHalfTimber444(ServerLevel level, int x,
                                           int baseY, int z,
                                           Random random) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                set(level, x + dx, baseY, z + dz,
                        Blocks.COBBLESTONE);
            }
        }
        for (int y = 1; y <= 4; y++) {
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz : new int[]{-3, 3}) {
                    boolean beam = dx == -4 || dx == 4 || dx == 0
                            || y == 1 || y == 4;
                    boolean window = y == 2 && Math.abs(dx) == 2;
                    boolean door = dz == 3 && dx == 0 && y <= 2;
                    if (!door) {
                        set(level, x + dx, baseY + y, z + dz,
                                window ? Blocks.GLASS
                                        : beam ? Blocks.DARK_OAK_LOG
                                                : Blocks.WHITE_CONCRETE);
                    }
                }
            }
            for (int dz = -2; dz <= 2; dz++) {
                for (int dx : new int[]{-4, 4}) {
                    boolean beam = dz == 0 || y == 1 || y == 4;
                    set(level, x + dx, baseY + y, z + dz,
                            y == 2 && Math.abs(dz) == 1
                                    ? Blocks.GLASS
                                    : beam ? Blocks.DARK_OAK_LOG
                                            : Blocks.WHITE_CONCRETE);
                }
            }
        }
        // Steep red roof, ridge along X, overhanging eaves.
        for (int layer = 0; layer <= 3; layer++) {
            int inset = layer;
            for (int dx = -5; dx <= 5; dx++) {
                for (int side : new int[]{-1, 1}) {
                    int dz = side * (4 - inset);
                    set(level, x + dx, baseY + 5 + layer, z + dz,
                            layer % 2 == 0 ? Blocks.RED_TERRACOTTA
                                    : Blocks.TERRACOTTA);
                }
                if (layer == 3) {
                    set(level, x + dx, baseY + 8, z,
                            Blocks.DARK_OAK_PLANKS);
                }
            }
            // Gable ends fill in as the roof rises.
            if (layer > 0) {
                for (int dx : new int[]{-4, 4}) {
                    for (int dz = -(3 - layer); dz <= 3 - layer; dz++) {
                        set(level, x + dx, baseY + 4 + layer, z + dz,
                                dz == 0 ? Blocks.DARK_OAK_LOG
                                        : Blocks.WHITE_CONCRETE);
                    }
                }
            }
        }
        for (int y = 5; y <= 8; y++) { // chimney
            set(level, x + 3, baseY + y, z - 1, Blocks.BRICKS);
        }
        set(level, x + 3, baseY + 9, z - 1, Blocks.CAMPFIRE);
        set(level, x, baseY + 1, z + 4, Blocks.COBBLESTONE);
        set(level, x - 2, baseY + 1, z + 4, Blocks.FLOWER_POT);
        set(level, x + 2, baseY + 1, z + 4, Blocks.FLOWER_POT);
        valleyTree444(level, x - 7, baseY, z + 3, true, random);
        valleyTree444(level, x + 7, baseY, z - 3, false, random);
    }

    /** 浮島: inverted-cone islet with a small shrine. */
    private static void buildFloatingIslet444(ServerLevel level, int x,
                                              int baseY, int z,
                                              Random random) {
        int topY = baseY + 12;
        for (int layer = 0; layer <= 5; layer++) {
            int rad = 5 - layer;
            int y = topY - layer;
            for (int dx = -rad; dx <= rad; dx++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    if (Math.hypot(dx, dz) > rad + 0.4) {
                        continue;
                    }
                    set(level, x + dx, y, z + dz,
                            layer == 0 ? Blocks.GRASS_BLOCK
                                    : layer <= 2 ? Blocks.DIRT
                                            : Blocks.STONE);
                }
            }
        }
        set(level, x, topY - 6, z, Blocks.STONE);
        set(level, x, topY - 7, z, Blocks.END_ROD);
        // Chain + lantern hanging below the tip.
        for (int y = topY - 10; y <= topY - 8; y++) {
            set(level, x, y, z, Blocks.CHAIN);
        }
        set(level, x, topY - 11, z, Blocks.LANTERN);
        valleyTree444(level, x - 2, topY, z - 2, true, random);
        valleyTree444(level, x + 3, topY, z + 2, false, random);
        // Small shrine: quartz pillars + red lintel.
        for (int[] p : new int[][]{{2, -2}, {4, -2}}) {
            for (int y = 1; y <= 3; y++) {
                set(level, x + p[0], topY + y, z + p[1],
                        Blocks.RED_TERRACOTTA);
            }
        }
        for (int dx = 1; dx <= 5; dx++) {
            set(level, x + dx, topY + 4, z - 2,
                    Blocks.DARK_OAK_PLANKS);
        }
        set(level, x + 3, topY + 1, z - 2, Blocks.LANTERN);
        for (int i = 0; i < 5; i++) {
            int px = x - 4 + random.nextInt(9);
            int pz = z - 4 + random.nextInt(9);
            if (Math.hypot(px - x, pz - z) <= 4.5
                    && airAt(level, px, topY + 1, pz)) {
                set(level, px, topY + 1, pz,
                        FLOWERS[random.nextInt(FLOWERS.length)]);
            }
        }
    }

    /** 雪原小屋 + 針葉樹 + 小さな雪峰. */
    private static void buildSnowCabin444(ServerLevel level, int x,
                                          int baseY, int z,
                                          Random random) {
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                if (Math.hypot(dx, dz) <= 8.5) {
                    set(level, x + dx, baseY, z + dz,
                            Blocks.SNOW_BLOCK);
                }
            }
        }
        // Snow peak behind the cabin.
        for (int layer = 0; layer <= 4; layer++) {
            int rad = 4 - layer;
            for (int dx = -rad; dx <= rad; dx++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    if (Math.hypot(dx, dz) <= rad + 0.4) {
                        set(level, x - 5 + dx, baseY + 1 + layer,
                                z - 5 + dz,
                                layer >= 3 ? Blocks.SNOW_BLOCK
                                        : Blocks.STONE);
                    }
                }
            }
        }
        for (int y = 1; y <= 3; y++) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz : new int[]{-2, 2}) {
                    boolean door = dz == 2 && dx == 0 && y <= 2;
                    if (!door) {
                        set(level, x + dx, baseY + y, z + dz,
                                y == 2 && Math.abs(dx) == 2
                                        ? Blocks.GLASS
                                        : Blocks.SPRUCE_LOG);
                    }
                }
            }
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx : new int[]{-3, 3}) {
                    set(level, x + dx, baseY + y, z + dz,
                            Blocks.SPRUCE_PLANKS);
                }
            }
        }
        for (int layer = 0; layer <= 2; layer++) {
            for (int dx = -4; dx <= 4; dx++) {
                for (int side : new int[]{-1, 1}) {
                    set(level, x + dx, baseY + 4 + layer,
                            z + side * (3 - layer),
                            Blocks.SPRUCE_PLANKS);
                    set(level, x + dx, baseY + 5 + layer,
                            z + side * (3 - layer), Blocks.SNOW);
                }
                if (layer == 2) {
                    set(level, x + dx, baseY + 6, z,
                            Blocks.SPRUCE_LOG);
                    set(level, x + dx, baseY + 7, z, Blocks.SNOW);
                }
            }
        }
        for (int y = 4; y <= 7; y++) {
            set(level, x + 2, baseY + y, z - 1, Blocks.COBBLESTONE);
        }
        set(level, x + 2, baseY + 8, z - 1, Blocks.CAMPFIRE);
        set(level, x, baseY + 1, z + 3, Blocks.LANTERN);
        valleyTree444(level, x + 6, baseY, z + 4, false, random);
        valleyTree444(level, x - 6, baseY, z + 5, false, random);
        valleyTree444(level, x + 6, baseY, z - 5, false, random);
    }

    /** 赤い荒野と遺跡柱: broken pillars on red ground. */
    private static void buildRedRuin444(ServerLevel level, int x,
                                        int baseY, int z, Random random) {
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > 8.5) {
                    continue;
                }
                set(level, x + dx, baseY, z + dz,
                        r > 6.5 ? Blocks.RED_SAND
                                : (dx + dz) % 2 == 0
                                        ? Blocks.RED_TERRACOTTA
                                        : Blocks.TERRACOTTA);
            }
        }
        int[][] pillars = {{-5, -5, 7}, {5, -5, 5}, {-5, 5, 4},
                {5, 5, 8}, {0, -6, 3}, {-6, 0, 6}};
        for (int[] p : pillars) {
            for (int y = 1; y <= p[2]; y++) {
                set(level, x + p[0], baseY + y, z + p[1],
                        y % 3 == 0 ? Blocks.CHISELED_SANDSTONE
                                : Blocks.SMOOTH_SANDSTONE);
            }
            set(level, x + p[0], baseY + p[2] + 1, z + p[1],
                    Blocks.RED_SANDSTONE);
            // Fallen drum beside each pillar.
            set(level, x + p[0] + 1, baseY + 1, z + p[1],
                    Blocks.SMOOTH_SANDSTONE);
        }
        // Surviving lintel between the two tall back pillars.
        for (int dx = -5; dx <= 5; dx++) {
            if (dx != 0) {
                set(level, x + dx, baseY + 9, z - 5,
                        Blocks.SMOOTH_SANDSTONE);
            }
        }
        box(level, x - 2, baseY + 1, z - 2, x + 2, baseY + 1, z + 2,
                Blocks.RED_SANDSTONE);
        set(level, x, baseY + 2, z, Blocks.CRYING_OBSIDIAN);
        set(level, x, baseY + 3, z, Blocks.SOUL_LANTERN);
        for (int[] p : new int[][]{{-7, 2}, {7, -2}, {2, 7}, {-2, -7}}) {
            set(level, x + p[0], baseY + 1, z + p[1],
                    Blocks.DEAD_BUSH);
        }
        valleyTree444(level, x + 7, baseY, z + 6, false, random);
    }

    /**
     * fix197: diagonal avenues from the centre town to each
     * quadrant centre (dungeon / landmark / fields), so every
     * quadrant is reachable from the transfer-gate plaza.
     */
    private static void buildQuadrantRoads(ServerLevel level, int floor,
                                           int cx, int cz, Style s) {
        for (int[] sign : QUADRANT_SIGNS) {
            for (int d = 17; d <= 40 * scaleFor(floor); d++) {
                for (int w = 0; w <= 1; w++) {
                    int x = cx + sign[0] * d + (w == 0 ? 0 : sign[0]);
                    int z = cz + sign[1] * d;
                    var ground = level.getBlockState(
                            new BlockPos(x, SURFACE_Y, z));
                    // Only pave open ground, never building floors.
                    if (ground.is(s.surface) || ground.is(s.sub)
                            || ground.is(s.accent) || ground.is(s.road)) {
                        set(level, x, SURFACE_Y, z, s.road);
                    }
                }
            }
            // Lamp pair marking each quadrant entrance.
            int lx = cx + sign[0] * 20;
            int lz = cz + sign[1] * 20;
            if (level.getBlockState(new BlockPos(lx, SURFACE_Y + 1, lz))
                    .isAir()) {
                lampPost(level, lx, lz);
            }
        }
    }

    // fix432: cross walls dividing the quadrants are gone --
    // outside the town a floor is one continuous world.

    /**
     * Floor 1 はじまりの街 from the reference images: concentric
     * transfer plaza, monument + clock tower (bell, copper dome),
     * arched colonnade, 黒鉄宮 dome with twin spires to the north,
     * market street with striped awnings, terracotta-roof houses.
     */
    private static void buildFloor1(ServerLevel level, int cx, int cz, Style s) {
        // Transfer-gate plaza core is shared with every floor
        // (buildTransferGatePlaza, fix195); floor 1 adds 黒鉄宮.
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

        buildBlackIronUnderground(level, cx, cz);
        // トールバーナ (south-west houses) and ホルンカ (north-east).
        buildStall(level, cx - 34, cz + 20, 1);
        buildHouse(level, cx + 30, cz - 30, s, 0, 3, 2, 3);
        buildStall(level, cx + 36, cz - 20, 3);
        // Church south-east of the plaza (curse cure / blessing).
        buildHouse(level, cx + 24, cz + 18, s, 3, 3, 4, 5);
        set(level, cx + 24, SURFACE_Y + 12, cz + 18, Blocks.END_ROD);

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
                    continue; // arch opening onto the labyrinth road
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

    /**
     * fix436: 55F 西の山 -- the western snow mountain of
     * 心の温度. A broad massif fills the west field (peak
     * north-west, ゼーファン's nest bowl on its south slope,
     * kept untouched), snow / packed ice over stone, spruce
     * on the lower slopes, ice spikes near the nest, and a
     * switchback path climbing from the town side to the
     * nest entrance. The gate plaza and the outer settlements
     * at the mountain foot are preserved.
     */
    private static void buildWestSnowMountain(ServerLevel level,
                                              int cx, int cz, Style s) {
        int[] nest = whiteWyrmNestCenter(cx, cz);
        int[] gate = peripheralGateCenter(55, cx, cz);
        // Two overlapping peaks: main peak NW, shoulder SW of it.
        int[][] peaks = {{-118, -34, 30, 58}, {-128, 34, 20, 44},
                {-92, -62, 17, 40}};
        for (int dx = -158; dx <= -58; dx++) {
            for (int dz = -118; dz <= 118; dz++) {
                double islandR = Math.hypot(dx, dz);
                if (islandR > radiusFor(55) - 2) {
                    continue;
                }
                // Keep the nest bowl and gate plaza as built.
                if (Math.hypot(cx + dx - nest[0], cz + dz - nest[1]) <= 17
                        || Math.hypot(cx + dx - gate[0],
                                cz + dz - gate[1]) <= 10) {
                    continue;
                }
                double h = 0;
                for (int[] peak : peaks) {
                    double d = Math.hypot(dx - peak[0], dz - peak[1]);
                    if (d < peak[3]) {
                        double t = 1.0 - d / peak[3];
                        h = Math.max(h, peak[2] * t * t * (3 - 2 * t));
                    }
                }
                // Deterministic crag noise, stronger up high.
                int hash = Math.floorMod(dx * 7349 + dz * 911, 7);
                int height = (int) Math.round(h) + (h > 6 ? hash - 3 : 0);
                if (height <= 0) {
                    // Snowy apron at the mountain foot.
                    if (dx <= -72) {
                        set(level, cx + dx, SURFACE_Y, cz + dz,
                                hash == 0 ? Blocks.PACKED_ICE
                                        : Blocks.SNOW_BLOCK);
                        for (int y = 1; y <= 12; y++) {
                            set(level, cx + dx, SURFACE_Y + y,
                                    cz + dz, Blocks.AIR);
                        }
                    }
                    continue;
                }
                for (int y = 1; y <= height; y++) {
                    Block block;
                    if (y == height) {
                        block = height >= 8 ? Blocks.SNOW_BLOCK
                                : hash == 0 ? Blocks.PACKED_ICE
                                : Blocks.SNOW_BLOCK;
                    } else if (y >= height - 2 && height >= 10) {
                        block = Blocks.PACKED_ICE;
                    } else {
                        block = hash == 0 ? Blocks.ANDESITE
                                : hash == 1 ? Blocks.COBBLESTONE
                                : Blocks.STONE;
                    }
                    set(level, cx + dx, SURFACE_Y + y, cz + dz, block);
                }
                set(level, cx + dx, SURFACE_Y, cz + dz,
                        Blocks.PACKED_ICE);
                for (int y = height + 1; y <= height + 10; y++) {
                    set(level, cx + dx, SURFACE_Y + y, cz + dz,
                            Blocks.AIR);
                }
                // Spruce on the lower slopes.
                if (height >= 2 && height <= 7
                        && Math.floorMod(dx * 31 + dz * 17, 23) == 0) {
                    int x = cx + dx;
                    int z = cz + dz;
                    for (int y = 1; y <= 4; y++) {
                        set(level, x, SURFACE_Y + height + y, z,
                                Blocks.SPRUCE_LOG);
                    }
                    for (int layer = 0; layer < 3; layer++) {
                        int r = 2 - layer;
                        for (int tx = -r; tx <= r; tx++) {
                            for (int tz = -r; tz <= r; tz++) {
                                if (Math.abs(tx) == r && Math.abs(tz) == r) {
                                    continue;
                                }
                                set(level, x + tx,
                                        SURFACE_Y + height + 3 + layer,
                                        z + tz, Blocks.SPRUCE_LEAVES);
                            }
                        }
                    }
                    set(level, x, SURFACE_Y + height + 6, z,
                            Blocks.SNOW_BLOCK);
                }
            }
        }
        // Switchback path: town side (east) up to the nest's
        // east entrance, gravel steps cut into the slope.
        for (int i = 0; i <= 44; i++) {
            int dx = -66 - i;
            int dz = 44 - i * 28 / 44
                    + (int) Math.round(Math.sin(i / 5.0) * 5);
            if (Math.hypot(cx + dx - nest[0], cz + dz - nest[1]) <= 15) {
                continue;
            }
            // Carve a 3-wide bench at the local slope height.
            double h = 0;
            for (int[] peak : peaks) {
                double d = Math.hypot(dx - peak[0], dz - peak[1]);
                if (d < peak[3]) {
                    double t = 1.0 - d / peak[3];
                    h = Math.max(h, peak[2] * t * t * (3 - 2 * t));
                }
            }
            int bench = Math.max(1, (int) Math.round(h));
            for (int w = -1; w <= 1; w++) {
                set(level, cx + dx, SURFACE_Y + bench, cz + dz + w,
                        w == 0 ? Blocks.GRAVEL : Blocks.COBBLESTONE);
                for (int y = bench + 1; y <= bench + 4; y++) {
                    set(level, cx + dx, SURFACE_Y + y, cz + dz + w,
                            Blocks.AIR);
                }
            }
            if (i % 11 == 0) {
                set(level, cx + dx, SURFACE_Y + bench + 1, cz + dz + 2,
                        Blocks.SPRUCE_FENCE);
                set(level, cx + dx, SURFACE_Y + bench + 2, cz + dz + 2,
                        Blocks.LANTERN);
            }
        }
        // Summit marker: ice crystal + end rod on the main peak.
        set(level, cx - 118, SURFACE_Y + 31, cz - 34, Blocks.BLUE_ICE);
        set(level, cx - 118, SURFACE_Y + 32, cz - 34, Blocks.END_ROD);
    }

    /**
     * fix436: 75F コリニア -- Roman main town. The fixed south
     * transfer gate (cz+128) faces the colosseum (centre
     * cz+72, in front of the gate), a paved forum with temple
     * and basilica at the island centre, Roman houses with
     * red tile roofs along grid streets west / east / north,
     * an aqueduct running in from the west rim, cypress rows
     * and market stalls. The labyrinth rectangle (NE) is left
     * untouched; the town ground is 圏内 (isSafeZone).
     */
    private static void buildRomanCorinea(ServerLevel level,
                                          int cx, int cz, Style s) {
        DungeonGeom maze = dungeonGeom(75, cx, cz);
        // Town ground: paving streets, grass elsewhere. Never
        // touch the labyrinth rectangle.
        for (int dx = -82; dx <= 82; dx++) {
            for (int dz = -76; dz <= 140; dz++) {
                if (Math.hypot(dx, dz) > radiusFor(75) - 2) {
                    continue;
                }
                int x = cx + dx;
                int z = cz + dz;
                if (x >= maze.x0() - 2
                        && x <= maze.x0() + maze.n() * DUNGEON_CELL + 2
                        && z >= maze.z0() - 2
                        && z <= maze.z0() + maze.n() * DUNGEON_CELL + 2) {
                    continue;
                }
                boolean street = Math.abs(dx) <= 3
                        || Math.abs(dz) <= 3
                        || Math.abs(Math.abs(dx) - 36) <= 2
                        || Math.abs(Math.abs(dz) - 36) <= 2
                        || (dz >= 36 && Math.abs(dx) <= 5);
                boolean forum = Math.abs(dx) <= 20 && Math.abs(dz) <= 16;
                set(level, x, SURFACE_Y, z,
                        forum ? ((dx + dz) & 1) == 0
                                        ? Blocks.SMOOTH_QUARTZ
                                        : Blocks.POLISHED_ANDESITE
                                : street ? Blocks.SMOOTH_STONE
                                : Blocks.GRASS_BLOCK);
                for (int y = 1; y <= 16; y++) {
                    set(level, x, SURFACE_Y + y, z, Blocks.AIR);
                }
            }
        }
        // Colosseum in front of the gate: elliptical arena,
        // tiered stands, arched outer wall, sand floor.
        int colX = cx;
        int colZ = cz + 72;
        for (int dx = -38; dx <= 38; dx++) {
            for (int dz = -30; dz <= 30; dz++) {
                double e = Math.hypot(dx / 1.25, dz);
                if (e > 29) {
                    continue;
                }
                int x = colX + dx;
                int z = colZ + dz;
                if (e <= 15) {
                    set(level, x, SURFACE_Y, z,
                            (dx + dz) % 9 == 0 ? Blocks.RED_SAND
                                    : Blocks.SAND);
                } else if (e <= 25) {
                    int tier = (int) ((e - 15) / 2.0);
                    set(level, x, SURFACE_Y, z, Blocks.SANDSTONE);
                    for (int y = 1; y <= tier; y++) {
                        set(level, x, SURFACE_Y + y, z,
                                y == tier ? Blocks.SMOOTH_SANDSTONE
                                        : Blocks.SANDSTONE);
                    }
                } else {
                    // Outer wall with arch openings (dark insets)
                    // and a red banner band.
                    int sector = Math.floorMod(
                            (int) Math.round(Math.atan2(dz, dx)
                                    * 12 / Math.PI), 24);
                    boolean arch = sector % 2 == 0;
                    for (int y = 1; y <= 13; y++) {
                        Block block = y == 13
                                ? Blocks.RED_TERRACOTTA
                                : y == 10 && arch
                                        ? Blocks.RED_BANNER
                                        : arch && y >= 2 && y <= 7
                                                ? Blocks.POLISHED_BLACKSTONE
                                                : (dx + dz) % 5 == 0
                                                        ? Blocks.QUARTZ_PILLAR
                                                        : Blocks.SANDSTONE;
                        set(level, x, SURFACE_Y + y, z, block);
                    }
                }
                for (int y = 14; y <= 18; y++) {
                    set(level, x, SURFACE_Y + y, z, Blocks.AIR);
                }
            }
        }
        // Colosseum entrances north (forum side) and south
        // (gate side): carve the wall + stands.
        for (int dir = -1; dir <= 1; dir += 2) {
            for (int dz = 14; dz <= 29; dz++) {
                for (int dx = -3; dx <= 3; dx++) {
                    for (int y = 1; y <= 9; y++) {
                        set(level, colX + dx, SURFACE_Y + y,
                                colZ + dir * dz, Blocks.AIR);
                    }
                    set(level, colX + dx, SURFACE_Y,
                            colZ + dir * dz, Blocks.SMOOTH_STONE);
                }
            }
            for (int dx = -4; dx <= 4; dx += 8) {
                for (int y = 1; y <= 10; y++) {
                    set(level, colX + dx, SURFACE_Y + y,
                            colZ + dir * 29, Blocks.QUARTZ_PILLAR);
                }
            }
        }
        // Temple on the forum's north side: podium, columns,
        // pediment roof.
        int tx = cx - 34;
        int tz = cz - 34;
        box(level, tx - 10, SURFACE_Y + 1, tz - 7,
                tx + 10, SURFACE_Y + 2, tz + 7, Blocks.SMOOTH_QUARTZ);
        for (int dx = -9; dx <= 9; dx += 3) {
            for (int dz = -6; dz <= 6; dz += 12) {
                for (int y = 3; y <= 10; y++) {
                    set(level, tx + dx, SURFACE_Y + y, tz + dz,
                            Blocks.QUARTZ_PILLAR);
                }
            }
        }
        box(level, tx - 5, SURFACE_Y + 3, tz - 4,
                tx + 5, SURFACE_Y + 9, tz + 4, Blocks.SANDSTONE);
        for (int layer = 0; layer <= 4; layer++) {
            box(level, tx - 11 + layer, SURFACE_Y + 11 + layer,
                    tz - 8 + layer, tx + 11 - layer,
                    SURFACE_Y + 11 + layer, tz + 8 - layer,
                    Blocks.RED_TERRACOTTA);
        }
        set(level, tx, SURFACE_Y + 16, tz, Blocks.END_ROD);
        // Basilica east of the forum: long hall, arched sides.
        int bx = cx + 44;
        int bz = cz + 18;
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -16; dz <= 16; dz++) {
                boolean wall = Math.abs(dx) == 8 || Math.abs(dz) == 16;
                set(level, bx + dx, SURFACE_Y, bz + dz,
                        Blocks.POLISHED_ANDESITE);
                if (wall) {
                    for (int y = 1; y <= 9; y++) {
                        boolean arch = y >= 3 && y <= 7
                                && (Math.abs(dx) == 8
                                        ? dz % 4 == 0 : dx % 4 == 0);
                        set(level, bx + dx, SURFACE_Y + y, bz + dz,
                                arch ? Blocks.GLASS_PANE
                                        : Blocks.SANDSTONE);
                    }
                }
            }
        }
        for (int layer = 0; layer <= 4; layer++) {
            box(level, bx - 9 + layer, SURFACE_Y + 10 + layer,
                    bz - 17, bx + 9 - layer, SURFACE_Y + 10 + layer,
                    bz + 17, Blocks.RED_TERRACOTTA);
        }
        // Roman houses along the streets (west / east / north /
        // south-west), red tile roofs, sandstone walls.
        int[][] houses = {
                {-52, -52}, {-52, -20}, {-52, 14}, {-52, 48},
                {-20, -52}, {14, -52}, {52, 48}, {52, 82},
                {-52, 82}, {-20, 104}, {20, 104}, {64, -20},
                {-68, -20}, {-68, 30}, {68, 30}};
        for (int i = 0; i < houses.length; i++) {
            int hx = cx + houses[i][0];
            int hz = cz + houses[i][1];
            if (hx >= maze.x0() - 8
                    && hx <= maze.x0() + maze.n() * DUNGEON_CELL + 8
                    && hz >= maze.z0() - 8
                    && hz <= maze.z0() + maze.n() * DUNGEON_CELL + 8) {
                continue;
            }
            buildHouse(level, hx, hz, s, i % 2, 4, 3, 4);
        }
        // Market stalls around the forum.
        buildStall(level, cx - 16, cz + 22, 75);
        buildStall(level, cx + 16, cz + 22, 77);
        buildStall(level, cx - 16, cz - 22, 79);
        buildStall(level, cx + 24, cz - 14, 81);
        // Aqueduct from the west rim to the forum fountain.
        for (int dx = -150; dx <= -24; dx++) {
            int x = cx + dx;
            int z = cz - 58;
            if (Math.hypot(dx, -58) > radiusFor(75) - 3) {
                continue;
            }
            if (dx % 8 == 0) {
                for (int y = 1; y <= 10; y++) {
                    set(level, x, SURFACE_Y + y, z,
                            Blocks.STONE_BRICKS);
                }
            }
            set(level, x, SURFACE_Y + 11, z, Blocks.STONE_BRICKS);
            set(level, x, SURFACE_Y + 12, z,
                    dx == -24 ? Blocks.STONE_BRICKS : Blocks.WATER);
            set(level, x, SURFACE_Y + 12, z - 1, Blocks.STONE_BRICKS);
            set(level, x, SURFACE_Y + 12, z + 1, Blocks.STONE_BRICKS);
        }
        // Forum fountain + cypress rows + lamps.
        buildPond(level, cx, cz, 5, s);
        set(level, cx, SURFACE_Y + 1, cz, Blocks.QUARTZ_PILLAR);
        set(level, cx, SURFACE_Y + 2, cz, Blocks.SEA_LANTERN);
        for (int d = -64; d <= 64; d += 16) {
            if (Math.abs(d) < 24) {
                continue;
            }
            for (int[] tree : new int[][]{{d, 8}, {d, -8},
                    {8, d}, {-8, d}}) {
                int x = cx + tree[0];
                int z = cz + tree[1];
                if (Math.hypot(tree[0] / 1.25, tree[1] - 72) <= 32) {
                    continue; // not inside the colosseum
                }
                if (x >= maze.x0() - 2
                        && x <= maze.x0() + maze.n() * DUNGEON_CELL + 2
                        && z >= maze.z0() - 2
                        && z <= maze.z0() + maze.n() * DUNGEON_CELL + 2) {
                    continue;
                }
                for (int y = 1; y <= 3; y++) {
                    set(level, x, SURFACE_Y + y, z,
                            Blocks.DARK_OAK_LOG);
                }
                for (int y = 4; y <= 10; y++) {
                    set(level, x, SURFACE_Y + y, z,
                            Blocks.DARK_OAK_LEAVES);
                    if (y <= 7) {
                        set(level, x + 1, SURFACE_Y + y, z,
                                Blocks.DARK_OAK_LEAVES);
                        set(level, x - 1, SURFACE_Y + y, z,
                                Blocks.DARK_OAK_LEAVES);
                        set(level, x, SURFACE_Y + y, z + 1,
                                Blocks.DARK_OAK_LEAVES);
                        set(level, x, SURFACE_Y + y, z - 1,
                                Blocks.DARK_OAK_LEAVES);
                    }
                }
            }
        }
        for (int d = -96; d <= 120; d += 24) {
            if (Math.abs(d - 72) < 36 || d > 108) {
                continue; // colosseum / gate plaza stay clear
            }
            lampPost(level, cx + 6, cz + d);
            lampPost(level, cx - 6, cz + d);
        }
    }

    /**
     * fix436: 100F 紅玉宮 -- the whole floor is the boss
     * room. One vast palace hall rim to rim: polished
     * blackstone floor with a red carpet cross, perimeter
     * wall with ruby-capped pillars, colonnade rows, arch
     * beams overhead, throne dais at the north end, and a
     * transverse wall at cz+116 separating the safe gate
     * antechamber (south rim) from the hall; its central
     * opening is sealed while the boss fight runs
     * (sealBossRoom). No maze, field, settlements or trash
     * mobs (ensureFloor / spawn guards).
     */
    private static void buildRubyPalaceFloor(ServerLevel level,
                                             int cx, int cz, Style s) {
        int radius = radiusFor(100);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > radius) {
                    continue;
                }
                int x = cx + dx;
                int z = cz + dz;
                boolean carpet = Math.abs(dx) <= 4
                        || Math.abs(dz) <= 4;
                boolean ring = Math.abs(r - 48) < 1.5
                        || Math.abs(r - 96) < 1.5
                        || Math.abs(r - 132) < 1.5;
                set(level, x, SURFACE_Y, z,
                        carpet ? Blocks.RED_CONCRETE
                                : ring ? Blocks.RED_NETHER_BRICKS
                                : ((dx + dz) & 1) == 0
                                        ? Blocks.POLISHED_BLACKSTONE
                                        : Blocks.POLISHED_BLACKSTONE_BRICKS);
                set(level, x, SURFACE_Y - 1, z, Blocks.BLACKSTONE);
                // Perimeter wall (immortal dungeon wall).
                if (r > radius - 4) {
                    for (int y = 1; y <= 18; y++) {
                        set(level, x, SURFACE_Y + y, z,
                                y == 18 ? Blocks.REDSTONE_BLOCK
                                        : y == 9
                                                ? Blocks.RED_NETHER_BRICKS
                                                : ModBlocks.dungeonWallFor(
                                                        Blocks.POLISHED_BLACKSTONE_BRICKS));
                    }
                }
            }
        }
        // Transverse wall + central opening (sealed in fight).
        for (int dx = -radius; dx <= radius; dx++) {
            if (Math.hypot(dx, 116) > radius - 3) {
                continue;
            }
            for (int y = 1; y <= 14; y++) {
                if (Math.abs(dx) <= 4 && y <= 10) {
                    continue; // the opening
                }
                set(level, cx + dx, SURFACE_Y + y, cz + 116,
                        y == 14 ? Blocks.REDSTONE_BLOCK
                                : Math.abs(dx) % 16 == 0
                                        ? Blocks.QUARTZ_PILLAR
                                        : ModBlocks.dungeonWallFor(
                                                Blocks.POLISHED_BLACKSTONE_BRICKS));
            }
        }
        for (int side = -5; side <= 5; side += 10) {
            for (int y = 1; y <= 16; y++) {
                set(level, cx + side, SURFACE_Y + y, cz + 116,
                        Blocks.QUARTZ_PILLAR);
            }
            set(level, cx + side, SURFACE_Y + 17, cz + 116,
                    Blocks.END_ROD);
        }
        // Boss-gate marker beside the opening.
        set(level, cx + 7, SURFACE_Y + 1, cz + 114,
                ModBlocks.BOSS_GATE.get());
        // Colonnade rows + arch beams overhead.
        for (int px : new int[]{-96, -48, 48, 96}) {
            for (int pz = -112; pz <= 96; pz += 32) {
                if (Math.hypot(px, pz) > radius - 12) {
                    continue;
                }
                for (int y = 1; y <= 20; y++) {
                    set(level, cx + px, SURFACE_Y + y, cz + pz,
                            y % 6 == 0 ? Blocks.RED_NETHER_BRICKS
                                    : Blocks.POLISHED_BLACKSTONE_BRICKS);
                }
                set(level, cx + px, SURFACE_Y + 21, cz + pz,
                        Blocks.SOUL_LANTERN);
                set(level, cx + px, SURFACE_Y + 12, cz + pz + 1,
                        Blocks.RED_BANNER);
            }
        }
        for (int pz = -112; pz <= 96; pz += 32) {
            int half = (int) Math.sqrt(Math.max(0,
                    (radius - 8) * (radius - 8) - pz * pz));
            for (int dx = -half; dx <= half; dx++) {
                int lift = (int) Math.round(
                        6.0 * (1.0 - (double) dx * dx
                                / Math.max(1, half * half)));
                set(level, cx + dx, SURFACE_Y + 22 + lift, cz + pz,
                        Math.abs(dx) <= 4 ? Blocks.RED_STAINED_GLASS
                                : Blocks.POLISHED_BLACKSTONE_BRICKS);
            }
        }
        // Throne dais at the north end + ruby crystal.
        for (int step = 0; step < 5; step++) {
            box(level, cx - 18 + step * 2, SURFACE_Y + 1 + step,
                    cz - 96 - step * 4, cx + 18 - step * 2,
                    SURFACE_Y + 1 + step, cz - 112,
                    step == 4 ? Blocks.RED_NETHER_BRICKS
                            : Blocks.POLISHED_BLACKSTONE);
        }
        box(level, cx - 3, SURFACE_Y + 6, cz - 110,
                cx + 3, SURFACE_Y + 14, cz - 112,
                Blocks.RED_NETHER_BRICKS);
        set(level, cx, SURFACE_Y + 7, cz - 109,
                Blocks.REDSTONE_BLOCK);
        for (int y = 15; y <= 20; y++) {
            set(level, cx, SURFACE_Y + y, cz - 111,
                    Blocks.REDSTONE_BLOCK);
        }
        set(level, cx, SURFACE_Y + 21, cz - 111,
                Blocks.AMETHYST_CLUSTER);
        for (int side = -24; side <= 24; side += 48) {
            buildSpireTower(level, cx + side, cz - 104, s);
            buildSpireTower(level, cx + side, cz + 104, s);
        }
        // Soul-lantern braziers along the carpet.
        for (int pz = -80; pz <= 96; pz += 32) {
            for (int side = -8; side <= 8; side += 16) {
                set(level, cx + side, SURFACE_Y + 1, cz + pz,
                        Blocks.POLISHED_BLACKSTONE_BRICKS);
                set(level, cx + side, SURFACE_Y + 2, cz + pz,
                        Blocks.SOUL_LANTERN);
            }
        }
    }

    private static void buildSpireTower(ServerLevel level, int x, int z, Style s) {
        box(level, x - 2, SURFACE_Y + 1, z - 2, x + 2, SURFACE_Y + 14, z + 2, s.wall);
        box(level, x - 3, SURFACE_Y + 15, z - 3, x + 3, SURFACE_Y + 15, z + 3, s.roof);
        box(level, x - 1, SURFACE_Y + 16, z - 1, x + 1, SURFACE_Y + 19, z + 1, s.roof);
        set(level, x, SURFACE_Y + 20, z, Blocks.END_ROD);
    }

    /** Dungeon maze geometry, shared by generation and mob spawns. */
    private record DungeonGeom(int ax, int az, int x0, int z0, int n,
                               int signX, int signZ) {
    }

    /**
     * fix200: the dungeon is a rectangular stronghold-style maze
     * in front of the boss room. Its centre is shifted toward the
     * centre town from the arena, so the whole rectangle stays on
     * the island; the diagonal avenue from the plaza runs into
     * the maze's town-facing corner entrance, and the corridors
     * wind through to the boss-room opening at the far end.
     * fix427: floors 1-20 get a 14x14-cell maze, other floors
     * 11x11 cells; each cell is a 7x7 room/corridor on an 8-block
     * pitch with 4-wide doors and 9-high walls, so large mobs
     * fit through and never spawn buried in a wall.
     */
    private static DungeonGeom dungeonGeom(int floor, int cx, int cz) {
        int[] arena = arenaCenter(floor, cx, cz);
        int ax = arena[0];
        int az = arena[1];
        int signX = ax > cx ? 1 : -1;
        int signZ = az > cz ? 1 : -1;
        if (wholeDungeonFloor(floor)) {
            // fix432: the maze is the whole floor -- 38x38 cells
            // centred on the island, clipped to the disc when
            // rasterised (rim cells are blocked in the layout).
            int n = 38;
            return new DungeonGeom(ax, az,
                    cx - n * DUNGEON_CELL / 2,
                    cz - n * DUNGEON_CELL / 2,
                    n, signX, signZ);
        }
        int n = floor <= 20 ? 14 : 11;
        int shift = floor <= 20 ? 36 : 28;
        int rcx = ax - signX * shift;
        int rcz = az - signZ * shift;
        return new DungeonGeom(ax, az,
                rcx - n * DUNGEON_CELL / 2, rcz - n * DUNGEON_CELL / 2,
                n, signX, signZ);
    }

    private static void buildBossArena(ServerLevel level, int floor,
                                       int cx, int cz, Style s) {
        // fix436: 紅玉宮 -- the whole floor is the boss room,
        // no maze / ascension stair / separate arena.
        if (floor == 100) {
            // fix510: the building-team palace template replaces
            // the procedural palace when the NBT bundle is in;
            // AincradStructures places it. Procedural fallback
            // stays for worlds without the bundle.
            if (!AincradStructures.hasSpecialTemplate(level, 100)) {
                buildRubyPalaceFloor(level, cx, cz, s);
            }
            return;
        }
        if (floor == 70
                && AincradStructures.hasSpecialTemplate(level, 70)) {
            // fix510: dragon-spiral template is the whole
            // floor; no procedural maze / arena on top of it.
            return;
        }
        DungeonGeom g = dungeonGeom(floor, cx, cz);
        int ax = g.ax();
        int az = g.az();
        int arenaR = ARENA_R;
        int dungeon = configFor(floor).dungeonStyle();
        Block arenaWall = switch (dungeon) {
            case 1 -> Blocks.STONE_BRICKS;
            case 2 -> Blocks.TERRACOTTA;
            case 3 -> Blocks.MOSSY_COBBLESTONE;
            case 4 -> Blocks.PRISMARINE_BRICKS;
            case 5 -> Blocks.DARK_PRISMARINE;
            case 6 -> Blocks.SMOOTH_QUARTZ;
            default -> s.wall;
        };
        boolean squareArena = dungeon == 5 || dungeon == 6;
        for (int dx = -arenaR - 1; dx <= arenaR + 1; dx++) {
            for (int dz = -arenaR - 1; dz <= arenaR + 1; dz++) {
                double r = squareArena
                        ? Math.max(Math.abs(dx), Math.abs(dz))
                        : Math.sqrt(dx * dx + dz * dz);
                if (r > arenaR + 1) {
                    continue;
                }
                int ring = (int) Math.round(r);
                // fix434: wide-field arena floor is the biome
                // ground itself (snow / grass / sand / basalt).
                set(level, ax + dx, SURFACE_Y, az + dz,
                        r > arenaR - 1 ? s.accent
                                : ring % 4 == 0 ? s.accent
                                : wideFieldFloor(floor) ? s.surface
                                : Blocks.POLISHED_BLACKSTONE_BRICKS);
                if (r > arenaR - 0.5 && r <= arenaR + 1) {
                    // Boss-room opening on the town-facing diagonal,
                    // where the maze exit arrives (fix200).
                    double towardTown = -(dx * g.signX() + dz * g.signZ())
                            / Math.sqrt(2.0);
                    double side = (dx * g.signZ() - dz * g.signX())
                            / Math.sqrt(2.0);
                    // fix434: open-air ring -- 3-high broken
                    // wall with eight gaps, no roof over it.
                    boolean wideGap = wideFieldFloor(floor)
                            && (Math.abs(dx) <= 3
                                    || Math.abs(dz) <= 3
                                    || Math.abs(Math.abs(dx)
                                            - Math.abs(dz)) <= 3);
                    if (!wideGap && !(towardTown > arenaR - 2.5
                            && Math.abs(side) <= 3.0)) {
                        int wallTop = wideFieldFloor(floor) ? 3 : 15;
                        for (int y = 1; y <= wallTop; y++) {
                            // fix203: ring wall = Immortal Object
                            // dungeon-wall block (accent cap stays
                            // accent, protected as structure).
                            set(level, ax + dx, SURFACE_Y + y, az + dz,
                                    y == 11 || (wideFieldFloor(floor)
                                            && y == 3) ? s.accent
                                            : ModBlocks.dungeonWallFor(arenaWall));
                        }
                    }
                }
            }
        }
        for (int[] pillar : new int[][]{{15, 15}, {15, -15},
                {-15, 15}, {-15, -15}}) {
            for (int y = 1; y <= 9; y++) {
                set(level, ax + pillar[0], SURFACE_Y + y,
                        az + pillar[1], s.accent);
            }
            set(level, ax + pillar[0], SURFACE_Y + 10,
                    az + pillar[1], s.lamp);
        }
        if (floor == 1) {
            buildIllfangHall(level, g, ax, az, arenaR);
        } else if (floor >= 2 && !wideFieldFloor(floor)) {
            // fix330: themed boss hall on every floor 2-100.
            // fix434: wide-field bosses get no hall / roof.
            buildBossHall(level, floor, g, ax, az, arenaR, s);
        }
        if (wideFieldFloor(floor)) {
            // Lamp posts around the open arena centre.
            for (int[] post : new int[][]{{8, 8}, {8, -8},
                    {-8, 8}, {-8, -8}}) {
                for (int y = 1; y <= 3; y++) {
                    set(level, ax + post[0], SURFACE_Y + y,
                            az + post[1], s.accent);
                }
                set(level, ax + post[0], SURFACE_Y + 4,
                        az + post[1], s.lamp);
            }
        } else {
            buildDungeonMaze(level, floor, g, s, arenaWall);
        }
        // fix221: sealed ascension stair + next-floor gate shrine
        // behind the boss room (all floors except 100).
        if (floor < 100) {
            buildAscensionStair(level, floor, g, s);
        }
        // Boss gate just outside the boss-room opening, at the end
        // of the maze. fix398: it is only a marker now -- the boss
        // fight starts when a player enters the boss room
        // (checkBossRoomEntry), not by clicking this block.
        int gx = ax - g.signX() * 17;
        int gz = az - g.signZ() * 17;
        for (int y = 2; y <= 6; y++) {
            set(level, gx, SURFACE_Y + y, gz, Blocks.AIR);
        }
        set(level, gx, SURFACE_Y + 1, gz, ModBlocks.BOSS_GATE.get());
    }

    /**
     * fix221: ascension stair behind the boss room. A straight
     * 3-wide stair climbs from inside the boss room (sealed by an
     * Immortal Object dungeon-wall door) up through the ring wall
     * to a shrine platform above/outside the arena holding the
     * next floor's transfer gate + crystal. The seal is removed
     * by openAscensionPath when the floor boss dies; the gate
     * itself only activates for players who defeated the boss
     * (activateAscensionGate), so flying over the seal does not
     * skip progression.
     */
    private static void buildAscensionStair(ServerLevel level, int floor,
                                            DungeonGeom g, Style s) {
        int ax = g.ax();
        int az = g.az();
        int sx = g.signX();
        // Approach corridor inside the boss room.
        for (int off = 14; off <= 16; off++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int y = 1; y <= 6; y++) {
                    set(level, ax + sx * off, SURFACE_Y + y, az + dz,
                            Blocks.AIR);
                }
            }
        }
        // Steps: offsets 17..28, rising one block each.
        for (int i = 0; i < 12; i++) {
            int x = ax + sx * (17 + i);
            int top = SURFACE_Y + 1 + i;
            for (int dz = -2; dz <= 2; dz++) {
                set(level, x, top, az + dz,
                        dz == 0 ? Blocks.SMOOTH_QUARTZ : s.accent);
                for (int y = top + 1; y <= top + 4; y++) {
                    set(level, x, y, az + dz, Blocks.AIR);
                }
            }
            // Side rails.
            for (int dz = -3; dz <= 3; dz += 6) {
                set(level, x, top + 1, az + dz, s.accent);
            }
            // Support column every fourth step.
            if (i % 4 == 3) {
                for (int y = SURFACE_Y + 1; y < top; y++) {
                    set(level, x, y, az, Blocks.QUARTZ_PILLAR);
                }
            }
        }
        // Sealed door at the foot of the stair (boss defeat opens).
        int sealX = ax + sx * 17;
        for (int dz = -2; dz <= 2; dz++) {
            for (int y = 1; y <= 6; y++) {
                set(level, sealX, SURFACE_Y + y, az + dz,
                        ModBlocks.DUNGEON_WALL_QUARTZ_BRICKS.get());
            }
        }
        set(level, sealX, SURFACE_Y + 7, az, Blocks.GLOWSTONE);
        // Shrine platform: offsets 29..33, top at SURFACE_Y+12.
        for (int off = 29; off <= 33; off++) {
            int x = ax + sx * off;
            for (int dz = -3; dz <= 3; dz++) {
                set(level, x, SURFACE_Y + 12, az + dz,
                        Math.abs(dz) == 3 || off == 33
                                ? s.accent : Blocks.SMOOTH_QUARTZ);
                for (int y = 13; y <= 17; y++) {
                    set(level, x, SURFACE_Y + y, az + dz, Blocks.AIR);
                }
                set(level, x, SURFACE_Y + 18, az + dz,
                        Blocks.SMOOTH_QUARTZ);
            }
        }
        // Platform support pillars + corner pillars + back wall.
        for (int off : new int[]{29, 33}) {
            for (int dz = -3; dz <= 3; dz += 6) {
                for (int y = 1; y <= 11; y++) {
                    set(level, ax + sx * off, SURFACE_Y + y, az + dz,
                            Blocks.QUARTZ_PILLAR);
                }
                for (int y = 13; y <= 17; y++) {
                    set(level, ax + sx * off, SURFACE_Y + y, az + dz,
                            Blocks.QUARTZ_PILLAR);
                }
            }
        }
        for (int dz = -2; dz <= 2; dz++) {
            for (int y = 13; y <= 17; y++) {
                set(level, ax + sx * 33, SURFACE_Y + y, az + dz,
                        y == 17 || Math.abs(dz) == 2
                                ? s.accent
                                : ModBlocks.DUNGEON_WALL_QUARTZ_BRICKS.get());
            }
        }
        // The next floor's transfer gate, embedded in the shrine.
        BlockPos gate = ascensionGatePos(floor);
        set(level, gate.getX(), gate.getY(), gate.getZ(),
                ModBlocks.AINCRAD_GATE.get());
        set(level, gate.getX(), gate.getY() + 1, gate.getZ(),
                Blocks.GLOWSTONE);
        // Floating crystal in front of the gate.
        for (ItemEntity old : level.getEntitiesOfClass(ItemEntity.class,
                new AABB(gate).inflate(4),
                e -> e.getPersistentData()
                        .getBoolean("saomod_ascension_crystal"))) {
            old.discard();
        }
        ItemEntity crystal = new ItemEntity(level,
                gate.getX() - sx + 0.5, gate.getY() + 1.6,
                gate.getZ() + 0.5, new ItemStack(Items.END_CRYSTAL));
        crystal.setCustomName(Component.literal(
                "§b第" + (floor + 1) + "層への転移門 §7（右クリックでアクティベート）"));
        crystal.setCustomNameVisible(true);
        crystal.setNoGravity(true);
        crystal.setInvulnerable(true);
        crystal.setNeverPickUp();
        crystal.setUnlimitedLifetime();
        crystal.setGlowingTag(true);
        crystal.getPersistentData()
                .putBoolean("saomod_ascension_crystal", true);
        crystal.getPersistentData().putInt(TAG_FLOOR, floor);
        level.addFreshEntity(crystal);
    }

    /**
     * fix202: floor-1 boss room as Illfang's palace hall (the
     * supplied reference): pale tiled floor, a long green carpet
     * with a white swirl pattern running from the maze entrance
     * (town-facing diagonal) to a raised throne dais at the far
     * end, quartz colonnade, arched stained-glass windows in the
     * ring wall, red kobold banners, hanging chandeliers and a
     * roof. Local axes: "along" runs entrance(-) to throne(+),
     * "side" is across the carpet.
     */
    private static void buildIllfangHall(ServerLevel level, DungeonGeom g,
                                         int ax, int az, int arenaR) {
        double inv = 1.0 / Math.sqrt(2.0);
        for (int dx = -arenaR - 1; dx <= arenaR + 1; dx++) {
            for (int dz = -arenaR - 1; dz <= arenaR + 1; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > arenaR + 1) {
                    continue;
                }
                double along = (dx * g.signX() + dz * g.signZ()) * inv;
                double side = (dx * g.signZ() - dz * g.signX()) * inv;
                int x = ax + dx;
                int z = az + dz;
                // Pale palace tiles with a quartz border ring.
                Block floorBlock = r > arenaR - 1 ? Blocks.QUARTZ_BLOCK
                        : ((dx + dz) & 1) == 0 ? Blocks.POLISHED_DIORITE
                        : Blocks.SMOOTH_QUARTZ;
                // Green carpet with white swirls + edge lines.
                if (Math.abs(side) <= 3.8 && along > -arenaR + 0.5) {
                    double swirl = Math.abs(side
                            - 1.9 * Math.sin(along * 0.55));
                    boolean white = Math.abs(side) > 3.1 || swirl < 0.55
                            || Math.abs(Math.floorMod(
                                    (int) Math.round(along * 2), 12)) == 0
                                    && Math.abs(side) < 0.6;
                    floorBlock = white ? Blocks.WHITE_CONCRETE
                            : Blocks.GREEN_CONCRETE;
                }
                set(level, x, SURFACE_Y, z, floorBlock);
                // Clear the hall volume, then roof it (palace hall,
                // not an open ring): quartz ceiling with glowstone
                // inlay rings and a green centre medallion.
                for (int y = 1; y <= 15; y++) {
                    set(level, x, SURFACE_Y + y, z, Blocks.AIR);
                }
                if (r <= arenaR + 0.5) {
                    Block roof = r < 3.5 ? Blocks.GREEN_CONCRETE
                            : Math.abs(r - 9.5) < 0.8
                                    || Math.abs(r - 16.5) < 0.8
                                    ? Blocks.GLOWSTONE
                                    : Blocks.SMOOTH_QUARTZ;
                    set(level, x, SURFACE_Y + 16, z, roof);
                }
                // Ring wall, taller than other floors, pale quartz
                // with arched stained-glass windows; the entrance
                // opening on the town-facing diagonal stays open.
                if (r > arenaR - 0.5) {
                    boolean entrance = along < -(arenaR - 2.5)
                            && Math.abs(side) <= 3.0;
                    if (!entrance) {
                        double ang = Math.atan2(dz, dx);
                        boolean window = Math.abs(Math.sin(ang * 6)) < 0.28;
                        for (int y = 1; y <= 11; y++) {
                            // fix203: hall wall = quartz dungeon-wall
                            // variants; the stained-glass windows
                            // stay glass (protected as structure).
                            Block wall = y == 15 || y == 1
                                    ? ModBlocks.DUNGEON_WALL_SMOOTH_QUARTZ.get()
                                    : window && y >= 5 && y <= 11
                                            ? (y == 11
                                                    ? Blocks.LIGHT_BLUE_STAINED_GLASS
                                                    : Blocks.CYAN_STAINED_GLASS)
                                            : ModBlocks.DUNGEON_WALL_QUARTZ_BRICKS.get();
                            set(level, x, SURFACE_Y + y, z, wall);
                        }
                    }
                }
                // Throne dais at the far end: two quartz steps up
                // to the platform Illfang spawns on.
                if (Math.abs(side) <= 8.5 && along > 11.2) {
                    set(level, x, SURFACE_Y + 1, z,
                            Math.abs(side) > 7.0 || along < 12.2
                                    ? Blocks.QUARTZ_STAIRS
                                    : Blocks.SMOOTH_QUARTZ);
                    if (along > 14.0 && Math.abs(side) <= 7.0) {
                        set(level, x, SURFACE_Y + 2, z,
                                Math.abs(side) <= 3.8
                                        ? Blocks.GREEN_CONCRETE
                                        : Blocks.POLISHED_DIORITE);
                    }
                }
            }
        }
        // Colonnade: quartz pillars with gold capitals flanking
        // the carpet, red kobold banners between them.
        for (double along = -14; along <= 14; along += 4) {
            for (int sgn = -1; sgn <= 1; sgn += 2) {
                double side = sgn * 14.5;
                int x = ax + (int) Math.round(
                        (along * g.signX() + side * g.signZ()) * inv);
                int z = az + (int) Math.round(
                        (along * g.signZ() - side * g.signX()) * inv);
                for (int y = 1; y <= 13; y++) {
                    set(level, x, SURFACE_Y + y, z, Blocks.QUARTZ_PILLAR);
                }
                set(level, x, SURFACE_Y + 14, z, Blocks.GOLD_BLOCK);
                set(level, x, SURFACE_Y + 15, z, Blocks.QUARTZ_BLOCK);
                if (along < 14) {
                    double midAlong = along + 2;
                    int bx = ax + (int) Math.round((midAlong * g.signX()
                            + side * g.signZ()) * inv);
                    int bz = az + (int) Math.round((midAlong * g.signZ()
                            - side * g.signX()) * inv);
                    set(level, bx, SURFACE_Y + 11, bz, Blocks.RED_BANNER);
                    set(level, bx, SURFACE_Y + 10, bz, Blocks.RED_BANNER);
                }
            }
        }
        // Throne back behind the dais: purple panel (Illfang's
        // colours) with gold trim and a red banner crest.
        for (double side = -3; side <= 3; side += 1) {
            int x = ax + (int) Math.round(
                    (19.6 * g.signX() + side * g.signZ()) * inv);
            int z = az + (int) Math.round(
                    (19.6 * g.signZ() - side * g.signX()) * inv);
            for (int y = 3; y <= 11; y++) {
                set(level, x, SURFACE_Y + y, z,
                        y == 11 || Math.abs(side) == 3
                                ? Blocks.GOLD_BLOCK
                                : Blocks.PURPLE_TERRACOTTA);
            }
            if (side == 0) {
                set(level, x, SURFACE_Y + 12, z, Blocks.RED_BANNER);
            }
        }
        // Chandeliers over the carpet.
        for (double along = -12; along <= 12; along += 6) {
            int x = ax + (int) Math.round(along * g.signX() * inv);
            int z = az + (int) Math.round(along * g.signZ() * inv);
            set(level, x, SURFACE_Y + 15, z, Blocks.CHAIN);
            set(level, x, SURFACE_Y + 14, z, Blocks.LANTERN);
            set(level, x + 1, SURFACE_Y + 14, z, Blocks.LANTERN);
            set(level, x - 1, SURFACE_Y + 14, z, Blocks.LANTERN);
            set(level, x, SURFACE_Y + 14, z + 1, Blocks.LANTERN);
            set(level, x, SURFACE_Y + 14, z - 1, Blocks.LANTERN);
        }
    }

    /** Carved maze layout (fix203: shared by generation and by
     *  the Immortal Object structure check, so both agree on
     *  exactly which blocks are dungeon walls). */
    /** fix225: a 2x2-cell special room; kind 0=trap, 1=spawner. */
    private record DungeonRoom(int i, int j, int kind) {
    }

    private record MazeLayout(boolean[][] blocked, boolean[][] eastPass,
                              boolean[][] southPass, int entryI, int entryJ,
                              int exitI, int exitJ,
                              List<DungeonRoom> rooms) {
    }

    /**
     * fix225: dungeon scale caps trap / spawner rooms (each kind).
     * Small (1): floors with a town or other large buildings
     * (canonical named floors, dedicated town layouts). Medium
     * (2): generic floors where two of the four quadrants are
     * natural field (forest etc.). Large (3): the whole floor is
     * a dungeon (labyrinth / ruins / ghost themes, 27 / 65 / 100).
     */
    static int dungeonScale(int floor) {
        // fix432: whole-dungeon floors get the most trap /
        // spawner rooms (the maze is the whole floor).
        if (wholeDungeonFloor(floor)) {
            return 6;
        }
        // fix251: generic floors of the 迷宮 band (51-60) are
        // large-scale; named town floors (55 iron capital etc.)
        // stay small even in labyrinth / ruins bands.
        if (floor == 27 || floor == 65 || floor == 100) {
            return 3;
        }
        int feature = featureFor(floor);
        boolean knownTown = !FLOOR_NAMES[floor].equals("第" + floor + "層");
        if (knownTown || configFor(floor).layout() != L_GENERIC) {
            return 1;
        }
        if (bandFor(floor) == 5) {
            return 3;
        }
        if (feature == F_MAZE || feature == F_RUINS
                || feature == F_GHOST) {
            return 3;
        }
        return 2;
    }

    private static final java.util.Map<Integer, MazeLayout> MAZE_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static MazeLayout mazeLayout(int floor, DungeonGeom g) {
        return MAZE_CACHE.computeIfAbsent(floor, f -> computeMazeLayout(f, g));
    }

    private static MazeLayout computeMazeLayout(int floor, DungeonGeom g) {
        int n = g.n();
        int x0 = g.x0();
        int z0 = g.z0();
        Random random = new Random(0xD06E04L + floor * 31337L);

        // Cells whose centre falls inside the boss room are solid.
        // fix432: on whole-dungeon floors, cells whose centre is
        // off the island disc are solid too, so the spanning
        // tree never routes through the void past the rim.
        boolean whole = wholeDungeonFloor(floor);
        int centreX = x0 + n * DUNGEON_CELL / 2;
        int centreZ = z0 + n * DUNGEON_CELL / 2;
        boolean[][] blocked = new boolean[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                double ccx = x0 + i * DUNGEON_CELL + 4.0 - g.ax();
                double ccz = z0 + j * DUNGEON_CELL + 4.0 - g.az();
                blocked[i][j] = Math.hypot(ccx, ccz) < ARENA_R + 2.5
                        || (whole && Math.hypot(
                                x0 + i * DUNGEON_CELL + 4.0 - centreX,
                                z0 + j * DUNGEON_CELL + 4.0 - centreZ)
                                > radiusFor(floor) - 14);
            }
        }
        int entryI = g.signX() > 0 ? 0 : n - 1;
        int entryJ = g.signZ() > 0 ? 0 : n - 1;
        if (whole) {
            // fix432: entrance is the transfer-gate plaza cell;
            // the spanning tree grows from there to the boss.
            int[] gate = peripheralGateCenter(floor, centreX, centreZ);
            entryI = Math.max(0, Math.min(n - 1,
                    (gate[0] - x0) / DUNGEON_CELL));
            entryJ = Math.max(0, Math.min(n - 1,
                    (gate[1] - z0) / DUNGEON_CELL));
        }
        // Exit cell: contains the point just outside the boss-room
        // opening on the town-facing diagonal.
        int exitX = g.ax() - g.signX() * 20;
        int exitZ = g.az() - g.signZ() * 20;
        int exitI = Math.max(0, Math.min(n - 1, (exitX - x0) / DUNGEON_CELL));
        int exitJ = Math.max(0, Math.min(n - 1, (exitZ - z0) / DUNGEON_CELL));
        blocked[entryI][entryJ] = false;
        blocked[exitI][exitJ] = false;

        // Carve a spanning tree from the entrance (iterative DFS).
        boolean[][] eastPass = new boolean[n][n];
        boolean[][] southPass = new boolean[n][n];
        boolean[][] visited = new boolean[n][n];
        List<int[]> stack = new ArrayList<>();
        stack.add(new int[]{entryI, entryJ});
        visited[entryI][entryJ] = true;
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!stack.isEmpty()) {
            int[] cell = stack.get(stack.size() - 1);
            List<int[]> next = new ArrayList<>();
            for (int[] d : dirs) {
                int ni = cell[0] + d[0];
                int nj = cell[1] + d[1];
                if (ni >= 0 && ni < n && nj >= 0 && nj < n
                        && !blocked[ni][nj] && !visited[ni][nj]) {
                    next.add(new int[]{ni, nj});
                }
            }
            if (next.isEmpty()) {
                stack.remove(stack.size() - 1);
                continue;
            }
            int[] chosen = next.get(random.nextInt(next.size()));
            if (chosen[0] == cell[0] + 1) {
                eastPass[cell[0]][cell[1]] = true;
            } else if (chosen[0] == cell[0] - 1) {
                eastPass[chosen[0]][chosen[1]] = true;
            } else if (chosen[1] == cell[1] + 1) {
                southPass[cell[0]][cell[1]] = true;
            } else {
                southPass[chosen[0]][chosen[1]] = true;
            }
            visited[chosen[0]][chosen[1]] = true;
            stack.add(chosen);
        }
        // A few extra loops so the maze has alternate routes.
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (blocked[i][j]) {
                    continue;
                }
                if (i + 1 < n && !blocked[i + 1][j]
                        && random.nextFloat() < 0.12F) {
                    eastPass[i][j] = true;
                }
                if (j + 1 < n && !blocked[i][j + 1]
                        && random.nextFloat() < 0.12F) {
                    southPass[i][j] = true;
                }
            }
        }

        // fix225: pick trap / spawner rooms (2x2 cells each),
        // capped by dungeon scale. Rooms avoid blocked (boss
        // room) cells, the entry / exit cells and each other;
        // merging cells only removes internal walls, so the
        // spanning-tree connectivity is preserved.
        int cap = dungeonScale(floor);
        List<int[]> candidates = new ArrayList<>();
        for (int i = 0; i + 1 < n; i++) {
            for (int j = 0; j + 1 < n; j++) {
                boolean ok = true;
                for (int di = 0; di <= 1 && ok; di++) {
                    for (int dj = 0; dj <= 1; dj++) {
                        int ci = i + di;
                        int cj = j + dj;
                        double ccx = x0 + ci * DUNGEON_CELL + 4.0 - g.ax();
                        double ccz = z0 + cj * DUNGEON_CELL + 4.0 - g.az();
                        if (blocked[ci][cj]
                                || Math.hypot(ccx, ccz) < ARENA_R + 6
                                || (ci == entryI && cj == entryJ)
                                || (ci == exitI && cj == exitJ)) {
                            ok = false;
                            break;
                        }
                    }
                }
                if (ok) {
                    candidates.add(new int[]{i, j});
                }
            }
        }
        // Greedy packing can fall one room short on 9x9 mazes,
        // so retry shuffles (same seeded Random) until both
        // kinds reach the cap, keeping the best attempt.
        List<DungeonRoom> rooms = new ArrayList<>();
        for (int attempt = 0; attempt < 50
                && rooms.size() < cap * 2; attempt++) {
            java.util.Collections.shuffle(candidates, random);
            List<DungeonRoom> trial = new ArrayList<>();
            for (int kind = 0; kind <= 1; kind++) {
                int placedRooms = 0;
                for (int[] cand : candidates) {
                    if (placedRooms >= cap) {
                        break;
                    }
                    boolean overlap = false;
                    for (DungeonRoom room : trial) {
                        if (Math.abs(room.i() - cand[0]) < 2
                                && Math.abs(room.j() - cand[1]) < 2) {
                            overlap = true;
                            break;
                        }
                    }
                    if (!overlap) {
                        trial.add(new DungeonRoom(cand[0], cand[1], kind));
                        placedRooms++;
                    }
                }
            }
            if (trial.size() > rooms.size()) {
                rooms = trial;
            }
        }

        return new MazeLayout(blocked, eastPass, southPass,
                entryI, entryJ, exitI, exitJ, rooms);
    }

    /**
     * fix203: is this position part of a floor's dungeon structure
     * (maze walls / floor / roof, corner towers, entrance porch,
     * boss-room disc)? The wall blocks themselves are already
     * Immortal Objects by block properties; this covers the rest
     * of the structure that keeps its vanilla look (accent cap
     * rows, iron-bar windows, hall glass / roof / floor / pillars
     * / throne, arena floor and pillars, parapet). Decorations
     * and props are exempted by the caller (ImmortalObject), and
     * player-placed blocks in corridors / the boss room interior
     * are not structure, so they stay breakable.
     */
    public static boolean isDungeonStructure(BlockPos pos) {
        int floor = floorAt(pos);
        BlockPos c = center(floor);
        if (Math.hypot(pos.getX() - c.getX(), pos.getZ() - c.getZ())
                > radiusFor(floor) + 2) {
            return false;
        }
        int dy = pos.getY() - SURFACE_Y;
        if (floor == 100) {
            // fix436: the whole 紅玉宮 hall is dungeon structure.
            return dy >= 0 && dy <= 28;
        }
        if (dy < 0 || dy > 18) {
            return false;
        }
        DungeonGeom g = dungeonGeom(floor, c.getX(), c.getZ());
        // fix221: ascension stair + gate shrine behind boss room.
        if (floor < 100) {
            int off = (pos.getX() - g.ax()) * g.signX();
            if (off >= 17 && off <= 33
                    && Math.abs(pos.getZ() - g.az()) <= 3 && dy >= 1) {
                return true;
            }
        }
        int x = pos.getX();
        int z = pos.getZ();
        double fromArena = Math.hypot(x - g.ax(), z - g.az());
        // Boss-room disc (floor 1 hall is roofed at dy=12).
        if (fromArena <= ARENA_R + 1.5) {
            return dy <= (floor == 1 ? 16 : 15);
        }
        int n = g.n();
        int x0 = g.x0();
        int z0 = g.z0();
        int x1 = x0 + n * DUNGEON_CELL;
        int z1 = z0 + n * DUNGEON_CELL;
        // Entrance porch pillars (outside the maze rectangle).
        int cornerX = g.signX() > 0 ? x0 : x1;
        int cornerZ = g.signZ() > 0 ? z0 : z1;
        for (int side = -1; side <= 1; side += 2) {
            int px = cornerX - g.signX() * 2 + side * g.signZ() * 3;
            int pz = cornerZ - g.signZ() * 2 - side * g.signX() * 3;
            if (x == px && z == pz && dy >= 1 && dy <= 3) {
                return true;
            }
        }
        if (x < x0 || x > x1 || z < z0 || z > z1) {
            return false;
        }
        // Corner towers (hollow interior is not structure).
        for (int[] corner : new int[][]{{x0, z0}, {x1, z0},
                {x0, z1}, {x1, z1}}) {
            if (corner[0] == cornerX && corner[1] == cornerZ) {
                continue; // fix295: no tower on the entrance corner
            }
            if (Math.hypot(corner[0] - g.ax(), corner[1] - g.az()) < 30) {
                continue;
            }
            int tx = corner[0] + (corner[0] == x0 ? 2 : -2);
            int tz = corner[1] + (corner[1] == z0 ? 2 : -2);
            if (Math.abs(x - tx) <= 3 && Math.abs(z - tz) <= 3) {
                boolean hollow = Math.abs(x - tx) <= 1
                        && Math.abs(z - tz) <= 1 && dy >= 1 && dy <= 10;
                return !hollow && dy >= 1;
            }
        }
        if (dy == 0) {
            return true; // maze floor
        }
        if (dy == 10) {
            return fromArena > ARENA_R + 2.5; // maze roof
        }
        if (dy == 11) {
            return x == x0 || x == x1 || z == z0 || z == z1; // parapet
        }
        if (dy > 9) {
            return false;
        }
        MazeLayout layout = mazeLayout(floor, g);
        boolean wall = isMazeWall(g, layout, x, z);
        // Gate corridor carve (mirrors buildDungeonMaze).
        double towardTown = -((x - g.ax()) * g.signX()
                + (z - g.az()) * g.signZ()) / Math.sqrt(2.0);
        double side = ((x - g.ax()) * g.signZ()
                - (z - g.az()) * g.signX()) / Math.sqrt(2.0);
        if (towardTown > 12 && towardTown < 34 && Math.abs(side) <= 2.6) {
            wall = false;
        }
        return wall;
    }

    /**
     * fix200: stronghold-style labyrinth (the way to the End, not
     * an open ring arena). A grid maze of stone-brick corridors
     * under a roof: outer walls with iron-bar windows, corner
     * towers, hanging lanterns, dead ends dressed with bookshelves
     * / barrels / cobwebs, and a few extra loops so it is not a
     * single forced path. The layout is seeded per floor, so every
     * floor's maze differs. Cells overlapping the boss room are
     * blocked; the spanning-tree carve guarantees the entrance
     * corner connects through to the boss-room exit cell.
     */
    private static void buildDungeonMaze(ServerLevel level, int floor,
                                         DungeonGeom g, Style s,
                                         Block arenaWall) {
        int n = g.n();
        int x0 = g.x0();
        int z0 = g.z0();
        int x1 = x0 + n * DUNGEON_CELL;
        int z1 = z0 + n * DUNGEON_CELL;
        MazeLayout layout = mazeLayout(floor, g);
        boolean[][] blocked = layout.blocked();
        boolean[][] eastPass = layout.eastPass();
        boolean[][] southPass = layout.southPass();
        int entryI = layout.entryI();
        int entryJ = layout.entryJ();
        int exitI = layout.exitI();
        int exitJ = layout.exitJ();

        // Rasterise: floor, walls, roof. The boss room disc itself
        // (already built) is left untouched.
        // fix432: whole-dungeon mazes are clipped to the island
        // disc and sealed by a rim wall, so corridors that reach
        // the edge never open into the void.
        boolean whole = wholeDungeonFloor(floor);
        int centreX = x0 + n * DUNGEON_CELL / 2;
        int centreZ = z0 + n * DUNGEON_CELL / 2;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double fromArena = Math.hypot(x - g.ax(), z - g.az());
                if (fromArena < ARENA_R + 1.2) {
                    continue;
                }
                if (whole) {
                    double fromCentre = Math.hypot(x - centreX,
                            z - centreZ);
                    if (fromCentre > radiusFor(floor) - 1) {
                        continue;
                    }
                    if (fromCentre > radiusFor(floor) - 2.5) {
                        set(level, x, SURFACE_Y, z,
                                ModBlocks.DUNGEON_WALL.get());
                        for (int y = 1; y <= 9; y++) {
                            set(level, x, SURFACE_Y + y, z,
                                    y == 9 ? s.accent
                                            : ModBlocks.dungeonWallFor(
                                                    arenaWall));
                        }
                        set(level, x, SURFACE_Y + 10, z,
                                ModBlocks.DUNGEON_WALL_DEEPSLATE_TILES
                                        .get());
                        continue;
                    }
                }
                int hash = Math.floorMod(x * 31 + z * 17 + floor * 7, 23);
                // fix203: maze floor = dungeon-wall variants.
                set(level, x, SURFACE_Y, z,
                        hash == 0 ? ModBlocks.DUNGEON_WALL_MOSSY.get()
                                : hash == 1 ? ModBlocks.DUNGEON_WALL_CRACKED.get()
                                : ModBlocks.DUNGEON_WALL.get());
                boolean wall = isMazeWall(g, layout, x, z);
                // Gate corridor: carve a short hall along the
                // town-facing diagonal from the maze exit cell
                // through to the boss-room opening, so the last
                // stretch is never walled off by a blocked cell.
                double towardTown = -((x - g.ax()) * g.signX()
                        + (z - g.az()) * g.signZ()) / Math.sqrt(2.0);
                double side = ((x - g.ax()) * g.signZ()
                        - (z - g.az()) * g.signX()) / Math.sqrt(2.0);
                if (towardTown > 12 && towardTown < 34
                        && Math.abs(side) <= 2.6) {
                    wall = false;
                }
                if (wall) {
                    for (int y = 1; y <= 9; y++) {
                        // fix203: maze walls = dungeon-wall
                        // variants (accent cap row and iron-bar
                        // windows keep their look, protected as
                        // structure by ImmortalObject).
                        Block block = y == 9 ? s.accent
                                : hash == 2 ? ModBlocks.DUNGEON_WALL_MOSSY.get()
                                : hash == 3 ? ModBlocks.DUNGEON_WALL_CRACKED.get()
                                : ModBlocks.dungeonWallFor(arenaWall);
                        // Iron-bar windows in the outer wall.
                        if (y == 6 && (x == x0 || x == x1 || z == z0
                                || z == z1) && Math.floorMod(x + z, 5) == 2) {
                            block = Blocks.IRON_BARS;
                        }
                        set(level, x, SURFACE_Y + y, z, block);
                    }
                } else {
                    for (int y = 1; y <= 9; y++) {
                        set(level, x, SURFACE_Y + y, z, Blocks.AIR);
                    }
                }
                // Roof over the maze (boss room stays open) and a
                // parapet around the outer edge.
                if (fromArena > ARENA_R + 2.5) {
                    set(level, x, SURFACE_Y + 10, z,
                            ModBlocks.DUNGEON_WALL_DEEPSLATE_TILES.get());
                    if (x == x0 || x == x1 || z == z0 || z == z1) {
                        set(level, x, SURFACE_Y + 11, z,
                                Math.floorMod(x + z, 2) == 0
                                        ? Blocks.STONE_BRICK_WALL
                                        : Blocks.AIR);
                    }
                }
            }
        }

        // Corner towers where they clear the boss room.
        // fix432: none on whole-dungeon floors (corners are off
        // the island disc; the rim wall is the perimeter).
        // fix295: never on the entrance corner -- the tower box
        // sealed both entrance openings in the outer walls.
        int entryCornerX = g.signX() > 0 ? x0 : x1;
        int entryCornerZ = g.signZ() > 0 ? z0 : z1;
        for (int[] corner : new int[][]{{x0, z0}, {x1, z0},
                {x0, z1}, {x1, z1}}) {
            if (whole) {
                break;
            }
            if (corner[0] == entryCornerX
                    && corner[1] == entryCornerZ) {
                continue;
            }
            if (Math.hypot(corner[0] - g.ax(), corner[1] - g.az()) < 30) {
                continue;
            }
            int tx = corner[0] + (corner[0] == x0 ? 2 : -2);
            int tz = corner[1] + (corner[1] == z0 ? 2 : -2);
            box(level, tx - 3, SURFACE_Y + 1, tz - 3,
                    tx + 3, SURFACE_Y + 14, tz + 3,
                    ModBlocks.dungeonWallFor(arenaWall));
            box(level, tx - 2, SURFACE_Y + 1, tz - 2,
                    tx + 2, SURFACE_Y + 13, tz + 2, Blocks.AIR);
            box(level, tx - 4, SURFACE_Y + 15, tz - 4,
                    tx + 4, SURFACE_Y + 15, tz + 4,
                    ModBlocks.DUNGEON_WALL_DEEPSLATE_TILES.get());
            box(level, tx - 2, SURFACE_Y + 16, tz - 2,
                    tx + 2, SURFACE_Y + 17, tz + 2,
                    ModBlocks.DUNGEON_WALL_DEEPSLATE_TILES.get());
            set(level, tx, SURFACE_Y + 18, tz, Blocks.SOUL_LANTERN);
        }

        // Dressing: hanging lanterns, dead-end props. Trap /
        // spawner room cells are dressed separately (fix225).
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (blocked[i][j] || inDungeonRoom(layout, i, j)) {
                    continue;
                }
                int ccx = x0 + i * DUNGEON_CELL + 4;
                int ccz = z0 + j * DUNGEON_CELL + 4;
                if (Math.hypot(ccx - g.ax(), ccz - g.az()) > ARENA_R + 3
                        && (i + j) % 2 == 0) {
                    set(level, ccx, SURFACE_Y + 9, ccz, Blocks.LANTERN);
                }
                int degree = 0;
                if (i + 1 < n && eastPass[i][j]) {
                    degree++;
                }
                if (i > 0 && eastPass[i - 1][j]) {
                    degree++;
                }
                if (j + 1 < n && southPass[i][j]) {
                    degree++;
                }
                if (j > 0 && southPass[i][j - 1]) {
                    degree++;
                }
                boolean deadEnd = degree <= 1
                        && !(i == entryI && j == entryJ)
                        && !(i == exitI && j == exitJ);
                if (deadEnd) {
                    int px = x0 + i * DUNGEON_CELL + 1;
                    int pz = z0 + j * DUNGEON_CELL + 1;
                    Block prop = switch (Math.floorMod(i * 7 + j * 13, 4)) {
                        case 0 -> Blocks.BOOKSHELF;
                        case 1 -> Blocks.BARREL;
                        case 2 -> Blocks.COBWEB;
                        default -> Blocks.CHEST;
                    };
                    set(level, px, SURFACE_Y + 1, pz, prop);
                    if (prop == Blocks.CHEST) {
                        fillDungeonChest(level, floor,
                                new BlockPos(px, SURFACE_Y + 1, pz),
                                new Random(0xC4E57L + floor * 131L
                                        + i * 17L + j));
                    }
                    if (prop == Blocks.BOOKSHELF) {
                        set(level, px, SURFACE_Y + 2, pz, Blocks.BOOKSHELF);
                    }
                }
            }
        }

        // fix225: trap / spawner rooms with chests + decoration.
        buildDungeonRooms(level, floor, g, s, arenaWall, layout);

        // Entrance porch on the diagonal avenue: clear the approach
        // outside the corner, soul-lantern posts and (floor 1)
        // kobold banners marking the dungeon mouth.
        // fix432: whole-dungeon entrance is the gate plaza.
        if (whole) {
            return;
        }
        int cornerX = g.signX() > 0 ? x0 : x1;
        int cornerZ = g.signZ() > 0 ? z0 : z1;
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                int x = cornerX + dx - g.signX() * 4;
                int z = cornerZ + dz - g.signZ() * 4;
                if (x >= x0 && x <= x1 && z >= z0 && z <= z1) {
                    continue;
                }
                for (int y = 1; y <= 8; y++) {
                    set(level, x, SURFACE_Y + y, z, Blocks.AIR);
                }
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            int px = cornerX - g.signX() * 3 + side * g.signZ() * 5;
            int pz = cornerZ - g.signZ() * 3 - side * g.signX() * 5;
            for (int y = 1; y <= 6; y++) {
                set(level, px, SURFACE_Y + y, pz,
                        ModBlocks.DUNGEON_WALL.get());
            }
            set(level, px, SURFACE_Y + 7, pz, Blocks.SOUL_LANTERN);
            if (floor == 1) {
                set(level, px, SURFACE_Y + 5, pz - g.signZ(),
                        Blocks.RED_BANNER);
            }
        }
    }

    private static boolean inDungeonRoom(MazeLayout layout, int i, int j) {
        for (DungeonRoom room : layout.rooms()) {
            if (i >= room.i() && i <= room.i() + 1
                    && j >= room.j() && j <= room.j() + 1) {
                return true;
            }
        }
        return false;
    }

    /** Interior bounds {xMin, zMin, xMax, zMax} of a 2x2 room. */
    private static int[] roomBounds(DungeonGeom g, DungeonRoom room) {
        return new int[]{g.x0() + room.i() * DUNGEON_CELL + 1,
                g.z0() + room.j() * DUNGEON_CELL + 1,
                g.x0() + (room.i() + 2) * DUNGEON_CELL - 1,
                g.z0() + (room.j() + 2) * DUNGEON_CELL - 1};
    }

    /**
     * fix225: fill a dungeon chest with floor-scaled loot
     * (credits, materials, food, arrows; better deeper).
     */
    private static void fillDungeonChest(ServerLevel level, int floor,
                                         BlockPos pos, Random random) {
        if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity chest)) {
            return;
        }
        chest.setCustomName(Component.literal("ダンジョンの宝箱"));
        List<ItemStack> loot = new ArrayList<>();
        // fix490: dungeon-chest Col as a コル袋 (was credits).
        loot.add(com.example.saomod.currency.ColManager.chestBag(
                4 + floor / 4 + random.nextInt(6)));
        loot.add(new ItemStack(Items.IRON_INGOT, 2 + random.nextInt(4)));
        if (random.nextFloat() < 0.7F) {
            loot.add(new ItemStack(Items.GOLD_INGOT, 1 + random.nextInt(3)));
        }
        if (random.nextFloat() < 0.25F + floor * 0.003F) {
            loot.add(new ItemStack(Items.DIAMOND, 1 + random.nextInt(2)));
        }
        if (random.nextFloat() < 0.4F) {
            loot.add(new ItemStack(Items.EMERALD, 1 + random.nextInt(2)));
        }
        loot.add(new ItemStack(Items.BREAD, 2 + random.nextInt(3)));
        loot.add(new ItemStack(Items.ARROW, 8 + random.nextInt(16)));
        if (random.nextFloat() < 0.35F) {
            loot.add(new ItemStack(Items.GOLDEN_APPLE));
        }
        if (floor >= 50 && random.nextFloat() < 0.2F) {
            loot.add(new ItemStack(ModItems.SA_CORE.get()));
        }
        // fix487: 強化結晶 (plus enhancement material, rate
        // provisional): 1-3 per dungeon chest.
        loot.add(new ItemStack(ModItems.ENHANCE_CRYSTAL.get(),
                1 + random.nextInt(3)));
        java.util.Collections.shuffle(loot, random);
        for (ItemStack stack : loot) {
            int slot = random.nextInt(27);
            while (!chest.getItem(slot).isEmpty()) {
                slot = (slot + 1) % 27;
            }
            chest.setItem(slot, stack);
        }
        chest.setChanged();
    }

    /**
     * fix225: dress the trap / spawner rooms. Both are larger
     * 2x2-cell halls with corner pillars, banners, hanging
     * lanterns, cobwebs, barrels / bookshelves and a loot chest.
     * Trap rooms have a red carpet + redstone-lamp trigger inlay
     * in the centre (see checkTrapRooms); spawner rooms have a
     * breakable vanilla spawner of the floor's themed mob in the
     * centre on a mossy plinth.
     */
    private static void buildDungeonRooms(ServerLevel level, int floor,
                                          DungeonGeom g, Style s,
                                          Block arenaWall,
                                          MazeLayout layout) {
        Random random = new Random(0x72009L + floor * 977L);
        for (DungeonRoom room : layout.rooms()) {
            int[] b = roomBounds(g, room);
            int cx = (b[0] + b[2]) / 2;
            int cz = (b[1] + b[3]) / 2;
            boolean trap = room.kind() == 0;
            // Floor inlay: trap = red carpet cross, spawner =
            // mossy ring around the plinth.
            for (int x = b[0]; x <= b[2]; x++) {
                for (int z = b[1]; z <= b[3]; z++) {
                    if (trap && (Math.abs(x - cx) <= 1
                            || Math.abs(z - cz) <= 1)) {
                        set(level, x, SURFACE_Y, z,
                                Blocks.RED_CONCRETE);
                    } else if (!trap && Math.max(Math.abs(x - cx),
                            Math.abs(z - cz)) == 2) {
                        set(level, x, SURFACE_Y, z,
                                Blocks.MOSSY_COBBLESTONE);
                    }
                }
            }
            // Corner pillars (dungeon-wall = Immortal Object).
            for (int[] corner : new int[][]{{b[0], b[1]}, {b[0], b[3]},
                    {b[2], b[1]}, {b[2], b[3]}}) {
                for (int y = 1; y <= 8; y++) {
                    set(level, corner[0], SURFACE_Y + y, corner[1],
                            ModBlocks.dungeonWallFor(arenaWall));
                }
                set(level, corner[0], SURFACE_Y + 9, corner[1],
                        trap ? Blocks.RED_BANNER : Blocks.SOUL_LANTERN);
            }
            // Hanging lanterns + cobwebs + wall props.
            set(level, cx, SURFACE_Y + 9, cz, Blocks.CHAIN);
            set(level, cx, SURFACE_Y + 8, cz, Blocks.LANTERN);
            for (int[] spot : new int[][]{{b[0] + 1, b[1]},
                    {b[2] - 1, b[3]}, {b[0], b[3] - 1},
                    {b[2], b[1] + 1}}) {
                set(level, spot[0], SURFACE_Y + 8, spot[1],
                        Blocks.COBWEB);
            }
            set(level, b[0] + 2, SURFACE_Y + 1, b[1], Blocks.BARREL);
            set(level, b[2] - 2, SURFACE_Y + 1, b[3], Blocks.BOOKSHELF);
            set(level, b[2] - 2, SURFACE_Y + 2, b[3], Blocks.BOOKSHELF);
            // Loot chest against the far wall.
            int chestX = cx + g.signX() * 5;
            int chestZ = cz + g.signZ() * 5;
            set(level, chestX, SURFACE_Y + 1, chestZ, Blocks.CHEST);
            fillDungeonChest(level, floor,
                    new BlockPos(chestX, SURFACE_Y + 1, chestZ), random);
            if (trap) {
                // Trigger inlay: lit lamp = armed (checkTrapRooms
                // swaps it to a redstone block when it fires).
                set(level, cx, SURFACE_Y, cz, Blocks.REDSTONE_LAMP);
                for (int[] spot : new int[][]{{cx - 4, cz - 4},
                        {cx + 4, cz - 4}, {cx - 4, cz + 4},
                        {cx + 4, cz + 4}}) {
                    set(level, spot[0], SURFACE_Y + 1, spot[1],
                            Blocks.SKELETON_SKULL);
                }
            } else {
                // Breakable vanilla spawner on a plinth, themed
                // mob, tuned via its NBT (no setters in 1.20.1).
                set(level, cx, SURFACE_Y, cz, Blocks.MOSSY_COBBLESTONE);
                BlockPos pos = new BlockPos(cx, SURFACE_Y + 1, cz);
                set(level, cx, SURFACE_Y + 1, cz, Blocks.SPAWNER);
                if (level.getBlockEntity(pos)
                        instanceof SpawnerBlockEntity spawner) {
                    EntityType<?>[] types = mobTypesForQuadrant(floor,
                            g.signX(), g.signZ());
                    var base = spawner.getSpawner();
                    base.setEntityId(types[random.nextInt(types.length)],
                            level, level.getRandom(), pos);
                    var tag = base.save(new net.minecraft.nbt.CompoundTag());
                    tag.putShort("SpawnCount", (short) 3);
                    tag.putShort("SpawnRange", (short) 6);
                    tag.putShort("MaxNearbyEntities", (short) 6);
                    tag.putShort("RequiredPlayerRange", (short) 16);
                    tag.putShort("MinSpawnDelay", (short) 200);
                    tag.putShort("MaxSpawnDelay", (short) 400);
                    base.load(level, pos, tag);
                    spawner.setChanged();
                }
                for (int[] spot : new int[][]{{cx - 4, cz},
                        {cx + 4, cz}, {cx, cz - 4}, {cx, cz + 4}}) {
                    set(level, spot[0], SURFACE_Y + 1, spot[1],
                            Blocks.SOUL_TORCH);
                }
            }
        }
    }

    /** Is this block part of a maze wall (grid line without a door)? */
    private static boolean isMazeWall(DungeonGeom g, MazeLayout layout,
                                      int x, int z) {
        // fix225: walls inside a 2x2 trap / spawner room are
        // removed so the room is one larger hall.
        int lx = x - g.x0();
        int lz = z - g.z0();
        for (DungeonRoom room : layout.rooms()) {
            if (lx > room.i() * DUNGEON_CELL
                    && lx < (room.i() + 2) * DUNGEON_CELL
                    && lz > room.j() * DUNGEON_CELL
                    && lz < (room.j() + 2) * DUNGEON_CELL) {
                return false;
            }
        }
        return isMazeWall(g, layout.blocked(), layout.eastPass(),
                layout.southPass(), layout.entryI(), layout.entryJ(),
                x, z);
    }

    private static boolean isMazeWall(DungeonGeom g, boolean[][] blocked,
                                      boolean[][] eastPass,
                                      boolean[][] southPass,
                                      int entryI, int entryJ,
                                      int x, int z) {
        int n = g.n();
        int lx = x - g.x0();
        int lz = z - g.z0();
        boolean onXLine = lx % DUNGEON_CELL == 0;
        boolean onZLine = lz % DUNGEON_CELL == 0;
        if (!onXLine && !onZLine) {
            // Interior of a cell: solid only if the cell is blocked
            // (boss-room overlap) and outside the arena disc.
            int i = Math.min(n - 1, lx / DUNGEON_CELL);
            int j = Math.min(n - 1, lz / DUNGEON_CELL);
            return blocked[i][j];
        }
        if (onXLine && onZLine) {
            return true; // grid intersection pillar
        }
        if (onXLine) {
            int i = lx / DUNGEON_CELL; // wall between cell i-1 and cell i
            int j = Math.min(n - 1, lz / DUNGEON_CELL);
            int local = lz % DUNGEON_CELL;
            if (i == 0 || i == n) {
                // Outer wall: entrance opening beside the entry cell.
                int entrySide = g.signX() > 0 ? 0 : n;
                return !(i == entrySide && j == entryJ
                        && local >= 2 && local <= 5);
            }
            if (blocked[i - 1][j] || blocked[i][j]) {
                return true;
            }
            return !(eastPass[i - 1][j] && local >= 2 && local <= 5);
        }
        int j = lz / DUNGEON_CELL; // wall between cell j-1 and cell j
        int i = Math.min(n - 1, lx / DUNGEON_CELL);
        int local = lx % DUNGEON_CELL;
        if (j == 0 || j == n) {
            int entrySide = g.signZ() > 0 ? 0 : n;
            return !(j == entrySide && i == entryI
                    && local >= 2 && local <= 5);
        }
        if (blocked[i][j - 1] || blocked[i][j]) {
            return true;
        }
        return !(southPass[i][j - 1] && local >= 2 && local <= 5);
    }

    // ---- bosses ----------------------------------------------------

    /**
     * Hand-built boss for the ten canonical floors; every other
     * floor uses its catalog kit boss (fix330, Boss100 pack --
     * one named boss per floor, no more roster cycling).
     * Returns null when the kit boss should be summoned.
     */
    static RegistryObject<? extends EntityType<? extends BossEntity>> bossTypeFor(int floor) {
        return switch (floor) {
            case 1 -> ModEntities.ILLFANG_KOBOLD_LORD;
            // fix538: floor 2 = Taurus kings (TaurusKings-01).
            // bossTypeFor returns Asterios so the room locks;
            // summonFloorBoss actually summons Nato + Baran first
            // (Formation.VANGUARD) and Asterios enters when both
            // fall. Replaces the catalog kit boss バラン for this
            // floor (its catalog entry stays, fix535 style).
            case 2 -> ModEntities.ASTERIOS;
            // fix539: floor 3 = Nerius the Evil Treant
            // (Nerius-02). Replaces the catalog kit boss
            // 千枝の老王オルム for this floor (its catalog entry
            // stays, fix535 style). Also locks the room.
            case 3 -> ModEntities.NERIUS;
            // fix540: floor 4 = Wythege the Hippocampus
            // (Wythege-01). Replaces the catalog kit boss
            // 水門の番人ネロ for this floor (its catalog entry
            // stays, fix535 style). Also locks the room.
            case 4 -> ModEntities.WYTHEGE;
            // fix542: floor 5 = Fuscus the Vacant Colossus
            // (Fuscus-01). Replaces the catalog kit boss of the
            // same name for this floor (its catalog entry
            // stays, fix535 style). Also locks the room.
            case 5 -> ModEntities.FUSCUS;
            // fix543: floor 6 = The Irrational Cube
            // (IrrationalCube-01). Replaces the catalog kit
            // boss 百箱喰らいマルク for this floor (its
            // catalog entry stays, fix535 style). Also locks
            // the room.
            case 6 -> ModEntities.IRRATIONAL_CUBE;
            // fix544: floor 7 = Agiela the Igneous Wyrm
            // (EmberWyrm-02, entity ember_wyrm). Replaces the
            // catalog kit boss 朧月の剣鬼シグレ for this floor
            // (its catalog entry stays, fix535 style). Also
            // locks the room.
            case 7 -> ModEntities.EMBER_WYRM;
            case 10 -> ModEntities.KAGACHI_SAMURAI_LORD;
            case 35 -> ModEntities.NICHOLAS_RENEGADE;
            case 55 -> ModEntities.XRPHAN_WHITE_WYRM;
            case 74 -> ModEntities.GLEAM_EYES;
            // fix528: floor 71 = Gosilsa the Bull-Headed Tormentor
            // (original boss, provisional numbers).
            case 14 -> ModEntities.HRIMGAR_FROSTFANG_WARLORD;
            case 71 -> ModEntities.GOSILSA_BULL_HEADED_TORMENTOR;
            case 75 -> ModEntities.SKULL_REAPER;
            // fix528: 85/95 no longer use Sword Golem / Abyssal
            // Horror (Underworld only, user directive); they fall
            // through to their catalog kit bosses (天秤卿ユスティア /
            // 刻の番人クロノス), which also means no room lock there.
            case 90 -> ModEntities.FATAL_SCYTHE;
            // fix535: floor 91 = Dorzel the Chaos Drake (user asset
            // ChaosDrake-03). Replaces the catalog kit boss 裂界獣
            // ヴォイド for this floor (summonFloorBoss prefers this
            // table, so the kit boss is no longer summoned here; its
            // catalog entry stays). Also locks the room (fix398).
            case 91 -> ModEntities.DORZEL_CHAOS_DRAKE;
            // fix519: floor 100 is the dedicated Radius boss
            // (summonFloorBoss special-cases it), not a BossEntity.
            default -> null;
        };
    }

    private static boolean isFloorBossMob(Mob mob, int floor) {
        return mob.isAlive()
                && mob.getPersistentData().getInt(TAG_FLOOR) == floor
                && (mob instanceof BossEntity
                        || mob instanceof
                                com.example.saomod.entity.RadiusBossEntity
                        || (mob instanceof KitMobs.Creature kit
                                && kit.isFloorBoss()));
    }

    /** fix427: boss-room interior radius (arenaR is 22; the ring
     *  wall sits at r > 21.5, so 21.0 is clearly inside). */
    private static final double BOSS_ROOM_RADIUS = ARENA_R - 1.0;
    /** fix398: after a floor boss dies, entering the room does
     *  not re-summon it for this long, so the party can loot and
     *  climb the ascension stair; re-entering later refights. */
    private static final long BOSS_RESPAWN_COOLDOWN_TICKS = 6000L;
    /** fix398: game time each floor's boss last died (in-memory;
     *  a server restart simply allows a refight on entry). */
    private static final java.util.Map<Integer, Long> BOSS_DEFEATED_AT =
            new java.util.concurrent.ConcurrentHashMap<>();
    /** fix398: floors with a boss fight in progress, swept once
     *  a second so a party that transferred to another floor
     *  (or died / logged out) resets the boss for next entry. */
    private static final java.util.Set<Integer> ACTIVE_BOSS_FIGHTS =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** fix398: some bosses lock the room -- the ten canonical
     *  hand-built bosses (bossTypeFor). Entering seals the
     *  entrance until the party wins or loses. */
    private static boolean isLockedBossFloor(int floor) {
        return bossTypeFor(floor) != null || floor == 100;
    }

    private static boolean insideBossRoom(ServerPlayer player,
                                          int floor, boolean wide) {
        return R6Map.nearRoom(player,floor,wide);
    }

    private static Mob aliveFloorBoss(ServerLevel level, int floor) {
        BlockPos c = center(floor);
        int[] arena = arenaCenter(floor, c.getX(), c.getZ());
        BlockPos arenaPos=R6Map.pos(floor,R6Grid.floor(floor).boss);
        java.util.List<Mob> found = level.getEntitiesOfClass(Mob.class,
                new AABB(arenaPos).inflate(floor == 100 ? 180 : 40),
                e -> isFloorBossMob(e, floor));
        return found.isEmpty() ? null : found.get(0);
    }

    private static boolean anyPlayerInBossRoom(ServerLevel level,
                                               int floor) {
        for (ServerPlayer player : level.players()) {
            if (player.isAlive() && !player.isSpectator()
                    && floorAt(player.blockPosition()) == floor
                    && insideBossRoom(player, floor, true)) {
                return true;
            }
        }
        return false;
    }

    private static boolean anyPlayerOnFloor(ServerLevel level, int floor) {
        for (ServerPlayer player : level.players()) {
            if (player.isAlive() && !player.isSpectator()
                    && floorAt(player.blockPosition()) == floor) {
                return true;
            }
        }
        return false;
    }

    /**
     * fix398: seal / unseal the boss-room entrance opening (the
     * town-facing diagonal gap in the ring wall) with Immortal
     * Object dungeon-wall blocks, floor to roof.
     */
    private static void sealBossRoom(ServerLevel level, int floor,
                                     boolean seal) {
        if(floor>=1 && floor<=100){
            R6Map.seal(level,floor,seal);
            return;
        }
        BlockPos c = center(floor);
        if (floor == 100) {
            // fix436/fix519: seal 紅玉宮's carved south-wall
            // opening (cz+124, |dx| <= 4; the palace sits on
            // its catalog coords since fix519).
            Block sealBlock = ModBlocks.dungeonWallFor(
                    Blocks.POLISHED_BLACKSTONE_BRICKS);
            for (int dx = -4; dx <= 4; dx++) {
                for (int y = 1; y <= 10; y++) {
                    BlockPos pos = new BlockPos(c.getX() + dx,
                            SURFACE_Y + y, c.getZ() + 124);
                    // fix495: seal into air only; a player
                    // block in the doorway is never replaced.
                    if (seal) {
                        if (level.getBlockState(pos).isAir()) {
                            set(level, pos.getX(), pos.getY(),
                                    pos.getZ(), sealBlock);
                        }
                    } else if (level.getBlockState(pos)
                            .is(sealBlock)) {
                        set(level, pos.getX(), pos.getY(),
                                pos.getZ(), Blocks.AIR);
                    }
                }
            }
            return;
        }
        DungeonGeom g = dungeonGeom(floor, c.getX(), c.getZ());
        int dungeon = configFor(floor).dungeonStyle();
        Block arenaWall = switch (dungeon) {
            case 1 -> Blocks.STONE_BRICKS;
            case 2 -> Blocks.TERRACOTTA;
            case 3 -> Blocks.MOSSY_COBBLESTONE;
            case 4 -> Blocks.PRISMARINE_BRICKS;
            case 5 -> Blocks.DARK_PRISMARINE;
            case 6 -> Blocks.SMOOTH_QUARTZ;
            default -> styleFor(floor).wall;
        };
        Block sealBlock = ModBlocks.dungeonWallFor(arenaWall);
        double inv = 1.0 / Math.sqrt(2.0);
        for (int dx = -ARENA_R - 1; dx <= ARENA_R + 1; dx++) {
            for (int dz = -ARENA_R - 1; dz <= ARENA_R + 1; dz++) {
                double r = Math.hypot(dx, dz);
                double along = (dx * g.signX() + dz * g.signZ()) * inv;
                double side = (dx * g.signZ() - dz * g.signX()) * inv;
                if (r <= ARENA_R - 0.5 || r > ARENA_R + 1
                        || along >= -(ARENA_R - 2.5)
                        || Math.abs(side) > 3.0) {
                    continue;
                }
                for (int y = 1; y <= 15; y++) {
                    BlockPos pos = new BlockPos(g.ax() + dx,
                            SURFACE_Y + y, g.az() + dz);
                    // fix495: seal into air only (see above).
                    if (seal) {
                        if (level.getBlockState(pos).isAir()) {
                            set(level, pos.getX(), pos.getY(),
                                    pos.getZ(), sealBlock);
                        }
                    } else if (level.getBlockState(pos).is(sealBlock)) {
                        set(level, pos.getX(), pos.getY(), pos.getZ(),
                                Blocks.AIR);
                    }
                }
            }
        }
    }

    /**
     * fix398: abandon / reset a floor's boss fight: despawn the
     * boss and unseal the room, so entering again summons a
     * fresh boss at full HP.
     */
    private static void resetFloorBoss(ServerLevel level, int floor) {
        // fix538: discard every floor-boss mob in the arena, not
        // just the first (floor 2 fields Nato + Baran, then
        // Asterios; other floors have a single boss as before).
        BlockPos c = center(floor);
        int[] arena = arenaCenter(floor, c.getX(), c.getZ());
        BlockPos arenaPos=R6Map.pos(floor,R6Grid.floor(floor).boss);
        for (Mob boss : level.getEntitiesOfClass(Mob.class,
                new AABB(arenaPos).inflate(floor == 100 ? 180 : 40),
                e -> isFloorBossMob(e, floor))) {
            boss.discard();
        }
        ACTIVE_BOSS_FIGHTS.remove(floor);
        if (isLockedBossFloor(floor)) {
            sealBossRoom(level, floor, false);
        }
    }

    /**
     * fix398: once-a-second sweep of in-progress boss fights.
     * Nobody in the room and (locked boss, or nobody left on
     * the floor at all -- transferred away / died / logged
     * out) means the fight is abandoned: reset, so the boss
     * spawns again at full HP on the next entry.
     */
    private static void sweepBossFights(ServerLevel level) {
        if (ACTIVE_BOSS_FIGHTS.isEmpty()) {
            return;
        }
        for (int floor : new java.util.ArrayList<>(ACTIVE_BOSS_FIGHTS)) {
            if (aliveFloorBoss(level, floor) == null) {
                ACTIVE_BOSS_FIGHTS.remove(floor);
                if (isLockedBossFloor(floor)) {
                    sealBossRoom(level, floor, false);
                }
            } else if (!anyPlayerInBossRoom(level, floor)
                    && (isLockedBossFloor(floor)
                            || !anyPlayerOnFloor(level, floor))) {
                resetFloorBoss(level, floor);
            }
        }
    }

    /**
     * fix398: entering the boss room starts the boss fight.
     * Called once a second per player in Aincrad (onServerTick).
     * The old trigger -- right-clicking the boss-gate block at
     * the end of the maze -- is gone; the block is a marker.
     * Canonical bosses seal the entrance until win or lose.
     * If the party leaves the floor (transfer gate / crystal /
     * death / logout) the boss resets and spawns again on the
     * next entry; a locked room with nobody inside (party
     * wiped) likewise resets and unseals.
     */
    private static void checkBossRoomEntry(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        int floor = floorAt(player.blockPosition());
        // fix519: floor 100 (紅玉宮) summons Radius on entering
        // the hall like every other locked boss floor; it was
        // previously skipped, so the boss never appeared.
        Mob boss = aliveFloorBoss(level, floor);
        if (boss != null) {
            // Fight abandoned: locked room empty = party lost /
            // escaped; nobody left on the floor = transferred
            // away. Either way the boss spawns again next entry.
            if (!anyPlayerInBossRoom(level, floor)
                    && (isLockedBossFloor(floor)
                            || !anyPlayerOnFloor(level, floor))) {
                resetFloorBoss(level, floor);
            }
            return;
        }
        if (!insideBossRoom(player, floor, false)) {
            return;
        }
        // fix449: Long.MIN_VALUE sentinel overflowed the
        // subtraction (gameTime - MIN_VALUE wraps negative),
        // so the cooldown test was always true and the boss
        // never spawned on first entry. Only apply the
        // cooldown when a defeat was actually recorded.
        Long defeatedAt = BOSS_DEFEATED_AT.get(floor);
        if (defeatedAt != null
                && level.getGameTime() - defeatedAt
                        < BOSS_RESPAWN_COOLDOWN_TICKS) {
            return;
        }
        if (summonFloorBoss(player, floor)
                && isLockedBossFloor(floor)) {
            sealBossRoom(level, floor, true);
            for (ServerPlayer nearby : level.players()) {
                if (floorAt(nearby.blockPosition()) == floor
                        && insideBossRoom(nearby, floor, true)) {
                    nearby.sendSystemMessage(Component.literal(
                            "§4ボス部屋が封鎖された！"
                                    + "勝つか負けるかまで出られない"));
                }
            }
        }
    }

    public static boolean summonFloorBoss(ServerPlayer player, int floor) {
        ServerLevel level = (ServerLevel) player.level();
        BlockPos c = center(floor);
        int[] arenaPos = arenaCenter(floor, c.getX(), c.getZ());
        BlockPos arena=R6Map.pos(floor,R6Grid.floor(floor).boss);
        boolean alive = !level.getEntitiesOfClass(Mob.class,
                new AABB(arena).inflate(floor == 100 ? 180 : 40),
                e -> isFloorBossMob(e, floor)).isEmpty();
        if (alive) {
            player.sendSystemMessage(Component.literal("§cボスは既に出現している"));
            return false;
        }
        if (floor == 2) {
            // fix538: Taurus kings, Formation.VANGUARD -- Nato
            // and Baran first, flanking the arena centre;
            // Asterios spawns at the centre when both fall
            // (TaurusBossEntity.onDefeated). HP keeps the ZIP
            // values (1800/540/870, PROVISIONAL): the generic
            // floor scaling below (208 HP at floor 2) is lower.
            java.util.UUID group = java.util.UUID.randomUUID();
            var nato = ModEntities.NATO.get().create(level);
            var baran = ModEntities.BARAN.get().create(level);
            if (nato == null || baran == null) {
                return false;
            }
            for (var king : new com.example.saomod.entity
                    .TaurusBossEntity[]{nato, baran}) {
                double dx = king == nato ? -7.0 : 7.0;
                king.moveTo(arena.getX() + dx + 0.5, arena.getY(),
                        arena.getZ() + 0.5, 0.0F, 0.0F);
                if (!mobFits(level, king)) {
                    king.moveTo(arena.getX() + dx * 0.5 + 0.5,
                            arena.getY(), arena.getZ() + 0.5,
                            0.0F, 0.0F);
                }
                king.getPersistentData().putUUID(
                        com.example.saomod.entity.TaurusBossEntity
                                .TAG_GROUP, group);
                king.getPersistentData().putBoolean(
                        com.example.saomod.entity.TaurusBossEntity
                                .TAG_VANGUARD, true);
                king.getPersistentData().putDouble(
                        com.example.saomod.entity.TaurusBossEntity
                                .TAG_ARENA_X, arena.getX() + 0.5);
                king.getPersistentData().putDouble(
                        com.example.saomod.entity.TaurusBossEntity
                                .TAG_ARENA_Y, arena.getY());
                king.getPersistentData().putDouble(
                        com.example.saomod.entity.TaurusBossEntity
                                .TAG_ARENA_Z, arena.getZ() + 0.5);
                king.getPersistentData().putInt(TAG_FLOOR, floor);
                king.setPersistenceRequired();
                level.addFreshEntity(king);
                king.setTarget(player);
            }
            ACTIVE_BOSS_FIGHTS.add(floor);
            for (ServerPlayer nearby : level.getEntitiesOfClass(
                    ServerPlayer.class,
                    new AABB(arena).inflate(96))) {
                nearby.sendSystemMessage(Component.literal(
                        "§4《Nato the Colonel Taurus》"
                                + "《Baran the General Taurus》が出現した"));
            }
            return true;
        }
        // fix330: canonical floors keep their hand-built boss,
        // the other 90 floors summon their catalog kit boss.
        Mob boss;
        RegistryObject<? extends EntityType<? extends BossEntity>> fixed = bossTypeFor(floor);
        if (floor == 100) {
            boss = ModEntities.RADIUS.get().create(level);
        } else if (fixed != null) {
            boss = fixed.get().create(level);
        } else {
            KitMobs.Spec spec = KitMobs.bossForFloor(floor);
            boss = spec == null ? null : spec.type().get().create(level);
        }
        if (boss == null) {
            return false;
        }
        boss.moveTo(arena.getX()+.5,arena.getY(),arena.getZ()+.5,0.0F,0.0F);
        // fix427: if the boss hitbox clips a pillar/dais prop,
        // nudge it to the nearest clear spot in the room.
        if (!mobFits(level, boss)) {
            double bx = boss.getX();
            double by = boss.getY();
            double bz = boss.getZ();
            outer:
            for (int ring = 3; ring <= 9; ring += 3) {
                for (int dx = -ring; dx <= ring; dx += 3) {
                    for (int dz = -ring; dz <= ring; dz += 3) {
                        boss.moveTo(bx + dx, by, bz + dz,
                                boss.getYRot(), 0.0F);
                        if (mobFits(level, boss)) {
                            break outer;
                        }
                    }
                }
            }
        }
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
        // fix398: the fight starts on entry, so the boss
        // immediately goes for the player who walked in.
        boss.setTarget(player);
        ACTIVE_BOSS_FIGHTS.add(floor);
        for (ServerPlayer nearby : level.getEntitiesOfClass(ServerPlayer.class,
                new AABB(arena).inflate(96))) {
            nearby.sendSystemMessage(Component.literal(
                    "§4《" + boss.getType().getDescription().getString()
                            + "》が出現した"));
        }
        return true;
    }

    // ---- fix332: floor 55 ice dragon nest -------------------------

    /** Floor with the ice dragon's nest (氷のドラゴンの巣). */
    private static final int WHITE_WYRM_NEST_FLOOR = 55;
    /** Respawn / dung-refill delay after the nest is disturbed. */
    private static final long WHITE_WYRM_TIMER_TICKS = 6000L;
    /** 白竜の排泄物ブロック spots inside the nest (dx, dz, dy). */
    private static final int[][] WHITE_WYRM_DUNG_SPOTS = {
        {-6,-6,11}};

    /**
     * Nest centre offset from the island centre: on the south
     * slope of the 西の山 snow mountain (fix436), clear of the
     * peripheral gate and settlements, so the nest is hostile
     * field ground and its rim (radius 13) stays on the island.
     */
    private static int[] whiteWyrmNestCenter(int cx, int cz) {
        return new int[]{cx-209,cz-189};
    }

    /**
     * fix332: build the ice dragon's nest -- a snow / packed-ice
     * bowl (radius 13) with a jagged ice rim, a low entrance gap
     * on the east (island-centre) side, ice spikes outside, and
     * 白竜の排泄物ブロック inside. Runs once: on first generation
     * of floor 55, or as a one-time retrofit on an
     * already-generated floor (recorded in AincradFloorData, so
     * it never overwrites later player builds; the retrofit does
     * clear whatever field terrain / ruins stood in the bowl).
     */
    private static void buildWhiteWyrmNest(ServerLevel level,
                                           int cx, int cz) {
        int[] nest = whiteWyrmNestCenter(cx, cz);
        int nx = nest[0];
        int nz = nest[1];
        for (int dx = -13; dx <= 13; dx++) {
            for (int dz = -13; dz <= 13; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > 13.5) {
                    continue;
                }
                for (int y = 1; y <= 18; y++) {
                    set(level, nx + dx, SURFACE_Y + y, nz + dz,
                            Blocks.AIR);
                }
                // Bowl floor: snow with packed-ice patches.
                Block ground = (dx + dz * 2) % 7 == 0
                        ? Blocks.PACKED_ICE : Blocks.SNOW_BLOCK;
                set(level, nx + dx, SURFACE_Y, nz + dz, ground);
                set(level, nx + dx, SURFACE_Y - 1, nz + dz,
                        Blocks.PACKED_ICE);
                // Jagged rim ring, low at the east entrance gap.
                if (r > 9.5 && r <= 12.5) {
                    int sector = (int) Math.floor(
                            (Math.atan2(dz, dx) + Math.PI)
                                    / (Math.PI / 8.0));
                    int h = 3 + (sector * 7) % 3;
                    if (dx >= 8 && Math.abs(dz) <= 2) {
                        h = 1; // entrance step
                    }
                    for (int y = 1; y <= h; y++) {
                        Block rim = y == 1 ? Blocks.PACKED_ICE
                                : y == h && h >= 4 ? Blocks.BLUE_ICE
                                : Blocks.SNOW_BLOCK;
                        set(level, nx + dx, SURFACE_Y + y, nz + dz, rim);
                    }
                }
            }
        }
        // Ice spikes outside the rim.
        int[][] spikes = {{-15, -6, 7}, {-14, 7, 6}, {-6, -15, 5},
                {4, -15, 6}, {13, -10, 5}, {-16, 1, 5}, {10, 13, 4}};
        for (int[] spike : spikes) {
            for (int y = 1; y <= spike[2]; y++) {
                set(level, nx + spike[0], SURFACE_Y + y,
                        nz + spike[1],
                        y >= spike[2] - 1 ? Blocks.BLUE_ICE
                                : Blocks.PACKED_ICE);
            }
            set(level, nx + spike[0] + 1, SURFACE_Y + 1,
                    nz + spike[1], Blocks.PACKED_ICE);
            set(level, nx + spike[0], SURFACE_Y + 1,
                    nz + spike[1] + 1, Blocks.SNOW_BLOCK);
        }
        // Old bones and ice crystals dressing the bowl.
        set(level, nx - 7, SURFACE_Y + 1, nz - 5, Blocks.BONE_BLOCK);
        set(level, nx + 6, SURFACE_Y + 1, nz + 6, Blocks.BONE_BLOCK);
        set(level, nx - 8, SURFACE_Y + 1, nz + 4, Blocks.BLUE_ICE);
        set(level, nx - 8, SURFACE_Y + 2, nz + 4, Blocks.END_ROD);
        set(level, nx + 7, SURFACE_Y + 1, nz - 6, Blocks.BLUE_ICE);
        set(level, nx + 7, SURFACE_Y + 2, nz - 6, Blocks.END_ROD);
        // 白竜の排泄物ブロック inside the nest.
        for (int[] spot : WHITE_WYRM_DUNG_SPOTS) {
            set(level, nx + spot[0], SURFACE_Y + spot[2],
                    nz + spot[1],
                    ModBlocks.WHITE_WYRM_DUNG_BLOCK.get());
        }
    }

    /**
     * fix332: keep floor 55's nest stocked and guarded.
     * ゼーファン・ザ・ホワイトウィルム is guaranteed to be at the
     * nest: it spawns there the first time a player comes near,
     * and respawns 5 minutes after being killed. Broken
     * 白竜の排泄物ブロック refill on the same 5-minute timer
     * (only into air, so player-placed blocks are kept). The
     * nest wyrm carries no TAG_FLOOR: it is a field guardian,
     * so killing it neither opens the ascension path nor blocks
     * the boss-room ゼーファン summon (that stays the floor
     * boss). Spawn / refill checks only run with a player within
     * 80 blocks, so an unloaded nest chunk can never look
     * "empty" and duplicate the wyrm.
     */
    private static void ensureWhiteWyrmNest(ServerLevel level,
                                            int floor,
                                            AincradFloorData data) {
        if (floor != WHITE_WYRM_NEST_FLOOR) {
            return;
        }
        BlockPos c = center(floor);
        int[] nest = whiteWyrmNestCenter(c.getX(), c.getZ());
        if (!data.hasWhiteWyrmNest()) {
            // The R6 nest is already in the voxel layer.
            data.markWhiteWyrmNest();
            data.setWhiteWyrmRespawnAt(-1L);
        }
        boolean playerNear = false;
        for (ServerPlayer player : level.players()) {
            if (Math.hypot(player.getX() - nest[0],
                    player.getZ() - nest[1]) <= 80.0) {
                playerNear = true;
                break;
            }
        }
        if (!playerNear) {
            return;
        }
        long now = level.getGameTime();
        // Dung refill (5 minutes after any spot is broken).
        boolean dungMissing = false;
        for (int[] spot : WHITE_WYRM_DUNG_SPOTS) {
            if (level.getBlockState(new BlockPos(nest[0] + spot[0],
                    SURFACE_Y + spot[2], nest[1] + spot[1])).isAir()) {
                dungMissing = true;
                break;
            }
        }
        if (dungMissing) {
            long refill = data.whiteWyrmDungRefillAt();
            if (refill == 0L) {
                data.setWhiteWyrmDungRefillAt(
                        now + WHITE_WYRM_TIMER_TICKS);
            } else if (now >= refill) {
                for (int[] spot : WHITE_WYRM_DUNG_SPOTS) {
                    BlockPos pos = new BlockPos(nest[0] + spot[0],
                            SURFACE_Y + spot[2], nest[1] + spot[1]);
                    if (level.getBlockState(pos).isAir()) {
                        set(level, pos.getX(), pos.getY(), pos.getZ(),
                                ModBlocks.WHITE_WYRM_DUNG_BLOCK.get());
                    }
                }
                data.setWhiteWyrmDungRefillAt(0L);
            }
        } else if (data.whiteWyrmDungRefillAt() != 0L) {
            data.setWhiteWyrmDungRefillAt(0L);
        }
        // Guaranteed ゼーファン at the nest.
        boolean alive = !level.getEntitiesOfClass(BossEntity.class,
                new AABB(nest[0] - 96, SURFACE_Y - 32, nest[1] - 96,
                        nest[0] + 96, SURFACE_Y + 64, nest[1] + 96),
                e -> e.isAlive() && e.getPersistentData()
                        .getBoolean(TAG_WHITE_WYRM_NEST)).isEmpty();
        if (alive) {
            if (data.whiteWyrmRespawnAt() != 0L) {
                data.setWhiteWyrmRespawnAt(0L);
            }
            return;
        }
        long respawn = data.whiteWyrmRespawnAt();
        if (respawn == 0L) {
            // Was alive before, now gone: killed. Respawn in 5 min.
            data.setWhiteWyrmRespawnAt(now + WHITE_WYRM_TIMER_TICKS);
            return;
        }
        if (respawn > 0L && now < respawn) {
            return;
        }
        BossEntity wyrm = ModEntities.XRPHAN_WHITE_WYRM.get()
                .create(level);
        if (wyrm == null) {
            return;
        }
        // Hover over the bowl, facing the east entrance.
        wyrm.moveTo(nest[0] + 0.5, R6Grid.Y0 + 23.0, nest[1] + 0.5,
                -90.0F, 0.0F);
        // Same scaling as the boss-room floor boss.
        var health = wyrm.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(Math.max(health.getBaseValue(),
                    180.0 + floor * 14.0));
        }
        var attack = wyrm.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) {
            attack.setBaseValue(Math.max(attack.getBaseValue(),
                    8.0 + floor * 0.28));
        }
        wyrm.setHealth(wyrm.getMaxHealth());
        wyrm.getPersistentData().putBoolean(TAG_WHITE_WYRM_NEST, true);
        wyrm.setPersistenceRequired();
        level.addFreshEntity(wyrm);
        data.setWhiteWyrmRespawnAt(0L);
        SaoMod.LOGGER.info(
                "Aincrad floor 55 nest zerphan spawned at {},{}"
                        + " (fix332)", nest[0], nest[1]);
    }

    @SubscribeEvent
    public static void onBossDeath(LivingDeathEvent event) {
        // fix330: kit floor bosses drive the same progression
        // as the hand-built BossEntity roster.
        if (!(event.getEntity() instanceof Mob boss)
                || !(boss instanceof BossEntity
                        || boss instanceof
                                com.example.saomod.entity.RadiusBossEntity
                        || (boss instanceof KitMobs.Creature kit
                                && kit.isFloorBoss()))
                || !(boss.level() instanceof ServerLevel level)
                || !isAincrad(level)) {
            return;
        }
        int floor = boss.getPersistentData().getInt(TAG_FLOOR);
        if (floor < 1) {
            return;
        }
        // fix538: floor 2 clears only when all three Taurus
        // kings are defeated. Nato/Baran falling (Asterios not
        // yet entered, or still standing) neither opens the
        // ascension path nor unseals the room.
        if (boss instanceof com.example.saomod.entity
                .TaurusBossEntity taurus
                && !taurus.encounterCleared()) {
            return;
        }
        // fix221: defeating the boss opens the sealed ascension
        // path behind the boss room; the next floor itself only
        // unlocks when a player climbs up and activates its gate.
        openAscensionPath(level, floor);
        // fix398: win = unseal the room, and entering again does
        // not instantly re-summon the boss just killed (loot /
        // ascension stair); refight after the cooldown.
        ACTIVE_BOSS_FIGHTS.remove(floor);
        if (isLockedBossFloor(floor)) {
            sealBossRoom(level, floor, false);
        }
        BOSS_DEFEATED_AT.put(floor, level.getGameTime());
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class,
                new AABB(boss.blockPosition()).inflate(128))) {
            if (floor >= 100) {
                player.sendSystemMessage(Component.literal(
                        "§6《アインクラッド完全攻略》 紅玉宮のボスを討伐した！"));
            } else {
                if (cleared(player) < floor) {
                    player.getPersistentData().putInt(TAG_CLEARED, floor);
                }
                player.sendSystemMessage(Component.literal(
                        "§6" + floorName(floor) + " 攻略！ ボス部屋の奥の転移門で"
                        + displayFloorName(player, floor + 1) + "を解放しよう"));
            }
        }
    }

    // ---- ambient town life -------------------------------------------

    private static void spawnAmbient(ServerLevel level, int floor,
                                     int cx, int cz, Style s) {
        // fix307: centre-town villagers are floor 1 only;
        // fix436: 75 コリニア is a main town too.
        int villagers = floor == 1 ? 6
                : floor == 75 || floor == 50 ? 8
                : floor == 35 ? 6 : 0; // fix440 ミーシェの住民
        // fix438: アルゲード's residents gather round its gate.
        int[] townCentre = floor == 50
                ? algadeCenter(cx, cz) : new int[]{cx, cz};
        for (int i = 0; i < villagers; i++) {
            double angle = i * Math.PI * 2 / Math.max(1, villagers) + floor;
            int x = townCentre[0] + (int) Math.round(
                    Math.cos(angle) * (s.plazaR + 3));
            int z = townCentre[1] + (int) Math.round(
                    Math.sin(angle) * (s.plazaR + 3));
            spawnAmbientMob(level, floor, EntityType.VILLAGER, x, z,
                    floor == 1 ? "はじまりの街の住民"
                            : floor == 35 ? "ミーシェの住民"
                            : floor == 75 ? "コリニアの住民"
                            : floor == 50 ? "アルゲードの住民"
                            : "第" + floor + "層の住民");
        }
        if (floor == 2) {
            spawnAmbientMob(level, floor, EntityType.VILLAGER,
                    cx - 30, cz - 2, "体術の師範");
        }
        if (floor == 6) {
            spawnAmbientMob(level, floor, EntityType.CAMEL,
                    cx + 33, cz + 6, null);
            spawnAmbientMob(level, floor, EntityType.CAMEL,
                    cx + 30, cz - 4, null);
        }
        EntityType<?> animal = switch (floor) {
            case 1 -> EntityType.PIG;
            case 2, 35, 59 -> EntityType.COW;
            case 7 -> EntityType.PANDA;
            case 8, 39 -> EntityType.SHEEP;
            case 9 -> EntityType.BAT;
            case 10 -> EntityType.HORSE;
            case 20, 47 -> EntityType.BEE;
            case 22 -> EntityType.CAT;
            case 28, 74 -> EntityType.WOLF;
            case 55 -> EntityType.FOX;
            case 75 -> EntityType.HORSE;
            // fix251: generic floors get a band-theme animal.
            default -> switch (bandFor(floor)) {
                case 1 -> EntityType.COW;    // 岩山・牧草地
                case 2 -> EntityType.OCELOT; // 巨大樹林
                case 3 -> EntityType.TURTLE; // 水路・湖
                case 6 -> EntityType.PANDA;  // 竹林・和風集落
                case 7 -> EntityType.FROG;   // 湿地・毒沼
                case 8 -> EntityType.CAMEL;  // 荒野・峡谷
                case 4, 5, 9 -> EntityType.BAT; // 遺跡 / 迷宮 / 火山
                default -> EntityType.SHEEP; // 草原・森林
            };
        };
        if (wideFieldFloor(floor)) {
            animal = switch (wideFieldBiome(floor)) {
                case W_SNOW -> EntityType.FOX;
                case W_SAVANNA -> EntityType.HORSE;
                case W_DESERT -> EntityType.CAMEL;
                case W_VOLCANO -> EntityType.BAT;
                case W_WOLF -> EntityType.WOLF;
                default -> EntityType.OCELOT;
            };
        }
        if (animal != null) {
            int[] fc = featureCenter(floor, cx, cz);
            int ax = fc[0];
            int az = fc[1];
            if (floor == 1) {
                int[] sign = QUADRANT_SIGNS[quadrantRoles(1)[2]];
                ax = cx + sign[0] * 34 * scaleFor(1);
                az = cz + sign[1] * 34 * scaleFor(1); // field quadrant
            } else if (floor == 35) {
                ax = cx - 54; // fix440: ミーシェ west pasture
                az = cz + 106;
            } else if (floor == 7 || floor == 9 || floor == 10
                    || floor == 22 || floor > 10) {
                az += 13; // south shore, not in the lake / feature
            } else if (floor == 28) {
                ax += 11;
                az += 11; // foot of the hill
            } else if (floor == 75) {
                ax = cx + 44; // east of the colosseum
                az = cz + 72;
            }
            for (int i = 0; i < 4; i++) {
                spawnAmbientMob(level, floor, animal,
                        ax - 3 + i * 2, az + (i % 2) * 3 - 1, null);
            }
        }
    }

    private static void spawnAmbientMob(ServerLevel level, int floor,
                                        EntityType<?> type, int x, int z, String name) {
        // fix434: stand on the wide-field terrain, not in it.
        int gy = wideFieldFloor(floor) ? groundY(level, x, z)
                : SURFACE_Y + 1;
        if (gy < 0) {
            return;
        }
        BlockPos pos = new BlockPos(x, gy, z);
        if (!level.getBlockState(pos).isAir()
                || !level.getBlockState(pos.above()).isAir()) {
            return;
        }
        Mob mob = (Mob) type.create(level);
        if (mob == null) {
            return;
        }
        mob.moveTo(x + 0.5, gy, z + 0.5, 0.0F, 0.0F);
        if (name != null) {
            mob.setCustomName(Component.literal(name));
        }
        mob.getPersistentData().putInt(TAG_FLOOR, floor);
        mob.getPersistentData().putBoolean(TAG_AMBIENT, true);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
    }

    // ---- floor enemies (Aincrad-only) ------------------------------

    private static EntityType<?> slime(SlimeMobEntity.Kind kind) {
        return ModEntities.slime(kind).get();
    }

    /**
     * fix330: catalog placement -- every monster on its own
     * floor. The 1,300-monster catalog assigns exactly 12 field
     * monsters (3 families x 4 variants) plus 1 floor boss to
     * each floor; the pool is those 12, weighted by variant
     * (base common, regional, armoured, named rare). Kit packs
     * supply 1,096 of them through KitMobs, the insect families
     * through InsectMobEntity (fix290, same catalog floors).
     * The old vanilla band pools and the skin/fur demihuman and
     * mammal pools are superseded by the kit versions; those
     * entities stay registered for spawn eggs / existing worlds.
     * Runtime only (registry objects resolve here, never in
     * <clinit>; see fix282).
     */
    private static void addWeighted(List<EntityType<?>> out,
                                    EntityType<?> type, int variant) {
        int weight = variant == 0 ? 4
                : variant == 1 ? 2 : 1;
        for (int i = 0; i < weight; i++) {
            out.add(type);
        }
    }

    /** Categories that fit each quadrant theme (BAND_NAMES). */
    private static boolean themeAffinity(int theme, String category) {
        return switch (theme) {
            case 0 -> category.equals("獣・哺乳類")
                    || category.equals("鳥・飛行生物")
                    || category.equals("植物・菌類")
                    || category.equals("昆虫・節足動物");
            case 1 -> category.equals("ゴーレム・機械")
                    || category.equals("獣・哺乳類")
                    || category.equals("ドラゴン");
            case 2 -> category.equals("植物・菌類")
                    || category.equals("昆虫・節足動物")
                    || category.equals("獣・哺乳類")
                    || category.equals("精霊");
            case 3 -> category.equals("水棲生物")
                    || category.equals("スライム")
                    || category.equals("爬虫類・両生類");
            case 4 -> category.equals("アンデッド")
                    || category.equals("ゴーレム・機械")
                    || category.equals("擬態・異形")
                    || category.equals("亜人・戦士");
            case 5 -> category.equals("擬態・異形")
                    || category.equals("アンデッド")
                    || category.equals("ゴーレム・機械")
                    || category.equals("亜人・戦士");
            case 6 -> category.equals("亜人・戦士")
                    || category.equals("獣・哺乳類")
                    || category.equals("昆虫・節足動物");
            case 7 -> category.equals("水棲生物")
                    || category.equals("爬虫類・両生類")
                    || category.equals("植物・菌類")
                    || category.equals("精霊")
                    || category.equals("スライム");
            case 8 -> category.equals("アンデッド")
                    || category.equals("亜人・戦士")
                    || category.equals("爬虫類・両生類")
                    || category.equals("ドラゴン");
            case 9 -> category.equals("ドラゴン")
                    || category.equals("悪魔・魔獣")
                    || category.equals("スライム");
            default -> false;
        };
    }

    /**
     * Catalog pool for a floor. {@code field} excludes mimics
     * (dungeon-only ambushers); {@code theme} >= 0 triples the
     * weight of categories that fit that quadrant theme, so the
     * same floor reads differently per quadrant while every
     * monster still belongs to the floor.
     */
    private static EntityType<?>[] catalogPool(int floor,
                                               boolean field,
                                               int theme) {
        if (floor <= 1) {
            // Floor 1 keeps its hand-placed roster: ダイアウルフ +
            // アクアスライム in the field (fix228), the wolf
            // variants rare, コボルト boss-room only.
            return new EntityType<?>[]{
                    ModEntities.DIRE_WOLF.get(),
                    ModEntities.DIRE_WOLF.get(),
                    ModEntities.DIRE_WOLF.get(),
                    ModEntities.DIRE_WOLF.get(),
                    slime(SlimeMobEntity.Kind.AQUA_SLIME),
                    slime(SlimeMobEntity.Kind.AQUA_SLIME),
                    ModEntities.NIGHT_WOLF.get(),
                    ModEntities.FROST_WOLF.get(),
                    ModEntities.RED_FANG_RUGUL.get()};
        }
        List<EntityType<?>> out = new ArrayList<>();
        if (floor == 28) {
            // fix439: wolf monsters dominate the pool
            // (catalog roster still appears, outnumbered).
            for (int i = 0; i < 8; i++) {
                out.add(ModEntities.DIRE_WOLF.get());
            }
            for (int i = 0; i < 5; i++) {
                out.add(ModEntities.NIGHT_WOLF.get());
            }
            for (int i = 0; i < 3; i++) {
                out.add(ModEntities.RED_FANG_RUGUL.get());
            }
            out.add(ModEntities.FROST_WOLF.get());
        }
        for (KitMobs.Spec spec : KitMobs.forFloor(floor)) {
            if (field && "擬態・異形".equals(spec.category())) {
                continue;
            }
            int copies = theme >= 0
                    && themeAffinity(theme, spec.category()) ? 3 : 1;
            for (int i = 0; i < copies; i++) {
                addWeighted(out, spec.type().get(), spec.variant());
            }
        }
        for (InsectMobEntity.Kind kind : InsectMobEntity.Kind.values()) {
            if (kind.floor() == floor) {
                int copies = theme >= 0 && themeAffinity(theme,
                        "昆虫・節足動物") ? 3 : 1;
                for (int i = 0; i < copies; i++) {
                    addWeighted(out, ModEntities.insect(kind).get(),
                            kind.tier());
                }
            }
        }
        if (out.isEmpty()) {
            // Should not happen (every floor has 12 catalog
            // monsters); keep a harmless fallback.
            out.add(ModEntities.DIRE_WOLF.get());
        }
        return out.toArray(new EntityType<?>[0]);
    }

    /** Dungeon / trap / spawner pool (mimics included). */
    private static EntityType<?>[] mobTypesFor(int floor) {
        return catalogPool(floor, false, -1);
    }

    /**
     * fix257/fix287/fix330: pool follows the quadrant theme on
     * every floor (category affinity weighting; the monsters
     * themselves are the floor's catalog roster).
     */
    private static EntityType<?>[] mobTypesForQuadrant(int floor,
                                                       int dx, int dz) {
        int quadrant = quadrantOf(dx, dz);
        int theme = quadrant >= 0
                ? themeForQuadrant(floor, quadrant) : -1;
        return catalogPool(floor, false, theme);
    }

    /** Field pool: no mimics, quadrant-theme weighted. */
    private static EntityType<?>[] mobTypesForField(int floor,
                                                    int dx, int dz) {
        int quadrant = quadrantOf(dx, dz);
        int theme = quadrant >= 0
                ? themeForQuadrant(floor, quadrant) : -1;
        return catalogPool(floor, true, theme);
    }

    /**
     * fix330: floor scaling for spawned mobs. Catalog monsters
     * (kit / insect / field / slime) already carry floor-scaled
     * stats in their definitions, so only non-SAO mobs (vanilla
     * leftovers) get the old multiplier -- applying it on top
     * made high-floor trash mobs boss-strength. Also drops the
     * generic custom name: SAO monsters show their real name.
     */
    private static void scaleFloorMob(Mob mob, int floor) {
        boolean sao = SaoMod.MOD_ID.equals(BuiltInRegistries.ENTITY_TYPE
                .getKey(mob.getType()).getNamespace());
        if (!sao) {
            var health = mob.getAttribute(Attributes.MAX_HEALTH);
            if (health != null) {
                health.setBaseValue(health.getBaseValue()
                        * (1.0 + floor * 0.06));
            }
            var attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
            if (attack != null) {
                attack.setBaseValue(attack.getBaseValue()
                        * (1.0 + floor * 0.03));
            }
        }
        // fix439: field wolves carry floor-1 stats; scale
        // them up on higher floors (wolf plain especially).
        if (floor > 1 && mob instanceof
                com.example.saomod.entity.FieldMobEntity field
                && field.isWolf()) {
            var health = mob.getAttribute(Attributes.MAX_HEALTH);
            if (health != null) {
                health.setBaseValue(health.getBaseValue()
                        * (1.0 + floor * 0.35));
            }
            var attack = mob.getAttribute(
                    Attributes.ATTACK_DAMAGE);
            if (attack != null) {
                attack.setBaseValue(attack.getBaseValue()
                        * (1.0 + floor * 0.12));
            }
        }
        mob.setHealth(mob.getMaxHealth());
    }

    private static int tickCounter;

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ++tickCounter % 20 != 0) {
            return;
        }
        // fix398: reset abandoned boss fights (party transferred
        // to another floor / died / logged out).
        ServerLevel aincrad = event.getServer().getLevel(DIMENSION);
        if (aincrad != null) {
            sweepBossFights(aincrad);
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (!isAincrad(player.level())) {
                continue;
            }
            int tickFloor = floorAt(player.blockPosition());
            ServerLevel tickLevel = (ServerLevel) player.level();
            if (R6Grid.locate(player.getBlockX(),player.getBlockZ())<1) continue;
            if(tickFloor==55)ensureWhiteWyrmNest(tickLevel,tickFloor,AincradFloorData.get(tickLevel));
            guardGateSafeZone(player);
            checkBossRoomEntry(player);
            if (tickFloor!=100 && tickCounter % 60 == 0) {
                spawnFloorMobs(player);
            }
        }
    }

    /** Trap-room re-arm times (game time), key floor:i:j. */
    private static final java.util.Map<String, Long> TRAP_REARM =
            new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * fix427: true if the mob's actual hitbox fits at its
     * current position (no block collision). Large kit mobs
     * used to spawn half-buried in maze walls / props and
     * suffocate; every Aincrad spawn now checks this.
     */
    private static boolean mobFits(ServerLevel level, Mob mob) {
        return level.noCollision(mob);
    }

    /**
     * fix225: entering an armed trap room (redstone-lamp inlay
     * in its centre) ambushes the player with a pack of themed
     * mobs around the room. The lamp swaps to a redstone block
     * while sprung and re-arms after 5 minutes once nobody is
     * inside, so the trap is repeatable but not farmable by
     * stepping in and out.
     */
    private static void checkTrapRooms(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        int floor = floorAt(player.blockPosition());
        BlockPos c = center(floor);
        int dx = player.getBlockX() - c.getX();
        int dz = player.getBlockZ() - c.getZ();
        if (wideFieldFloor(floor) || floor == 100) {
            return; // no trap rooms (fix434 field / fix436 紅玉宮)
        }
        if (!wholeDungeonFloor(floor)
                && quadrantOf(dx, dz) != dungeonQuadrant(floor)) {
            return;
        }
        DungeonGeom g = dungeonGeom(floor, c.getX(), c.getZ());
        MazeLayout layout = mazeLayout(floor, g);
        long now = level.getGameTime();
        for (DungeonRoom room : layout.rooms()) {
            if (room.kind() != 0) {
                continue;
            }
            int[] b = roomBounds(g, room);
            int cx = (b[0] + b[2]) / 2;
            int cz = (b[1] + b[3]) / 2;
            BlockPos marker = new BlockPos(cx, SURFACE_Y, cz);
            boolean inside = player.getBlockX() >= b[0]
                    && player.getBlockX() <= b[2]
                    && player.getBlockZ() >= b[1]
                    && player.getBlockZ() <= b[3]
                    && Math.abs(player.getBlockY() - (SURFACE_Y + 1)) <= 3;
            String key = floor + ":" + room.i() + ":" + room.j();
            if (!inside) {
                Long rearm = TRAP_REARM.get(key);
                if (rearm != null && now >= rearm
                        && level.getBlockState(marker)
                                .is(Blocks.REDSTONE_BLOCK)) {
                    set(level, cx, SURFACE_Y, cz, Blocks.REDSTONE_LAMP);
                    TRAP_REARM.remove(key);
                }
                continue;
            }
            if (!level.getBlockState(marker).is(Blocks.REDSTONE_LAMP)) {
                continue; // already sprung
            }
            set(level, cx, SURFACE_Y, cz, Blocks.REDSTONE_BLOCK);
            TRAP_REARM.put(key, now + 6000L); // re-arm in 5 minutes
            player.sendSystemMessage(Component.literal(
                    "§cトラップだ！ 敵が湧き出てきた！"));
            level.playSound(null, cx, SURFACE_Y + 2, cz,
                    net.minecraft.sounds.SoundEvents.IRON_DOOR_CLOSE,
                    net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 0.6F);
            level.sendParticles(
                    net.minecraft.core.particles.ParticleTypes.SMOKE,
                    cx + 0.5, SURFACE_Y + 2.0, cz + 0.5,
                    60, 3.5, 1.0, 3.5, 0.02);
            int count = 8 + dungeonScale(floor) * 2 + floor / 20;
            EntityType<?>[] types = mobTypesForQuadrant(floor,
                    g.signX(), g.signZ());
            Random random = new Random(now + player.getId());
            for (int k = 0; k < count; k++) {
                int x = b[0] + 2 + random.nextInt(b[2] - b[0] - 3);
                int z = b[1] + 2 + random.nextInt(b[3] - b[1] - 3);
                BlockPos pos = new BlockPos(x, SURFACE_Y + 1, z);
                if (!level.getBlockState(pos).isAir()
                        || !level.getBlockState(pos.above()).isAir()) {
                    continue;
                }
                Mob mob = (Mob) types[random.nextInt(types.length)]
                        .create(level);
                if (mob == null) {
                    continue;
                }
                mob.moveTo(x + 0.5, SURFACE_Y + 1.0, z + 0.5,
                        random.nextFloat() * 360.0F, 0.0F);
                scaleFloorMob(mob, floor);
                if (!mobFits(level, mob)) {
                    continue; // fix427: never spawn buried
                }
                mob.getPersistentData().putInt(TAG_FLOOR, floor);
                mob.setTarget(player);
                level.addFreshEntity(mob);
            }
        }
    }

    /**
     * fix220: guarantee safety around the transfer gate. Hostile
     * mobs that wander (or are lured) into the gate safe zone are
     * discarded, and mobs just outside it drop targets who are
     * inside, so arriving / using the gate is never interrupted.
     * Bosses and ambient NPCs/animals are untouched.
     */
    private static void guardGateSafeZone(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        int floor = floorAt(player.blockPosition());
        BlockPos c = center(floor);
        // fix307: guard the centre gate on floor 1 plus its
        // quadrant gates; floors 2+ guard only the one
        // peripheral gate (20-block safe circle).
        BlockPos gateCenter=arrivalGatePos(floor);
        List<int[]> gates=List.of(new int[]{gateCenter.getX(),gateCenter.getZ()});
        int safe=Math.max(16,R6Grid.floor(floor).safe.length==0?16:Math.max(
                R6Grid.floor(floor).safe[2],R6Grid.floor(floor).safe[3]));
        for (int[] gate : gates) {
            for (Mob mob : level.getEntitiesOfClass(Mob.class,
                    new AABB(gate[0] - safe - 16, SURFACE_Y - 8,
                            gate[1] - safe - 16, gate[0] + safe + 16,
                            SURFACE_Y + 32, gate[1] + safe + 16),
                    e -> e.isAlive() && !(e instanceof BossEntity)
                            && !(e instanceof KitMobs.Creature kit
                                    && kit.isFloorBoss())
                            && !e.getPersistentData().getBoolean(TAG_AMBIENT)
                            && (e.getPersistentData().getInt(TAG_FLOOR) == floor
                                    // fix295: only vanilla/other-mod
                                    // monsters are swept; SAO mobs
                                    // without a floor tag came from
                                    // a spawn egg (player-placed)
                                    // and must not vanish in town.
                                    || (e instanceof
                                            net.minecraft.world.entity.monster.Monster
                                            && !SaoMod.MOD_ID.equals(
                                                    BuiltInRegistries.ENTITY_TYPE
                                                            .getKey(e.getType())
                                                            .getNamespace()))))) {
                // fix238: inSafeZone excludes the labyrinth
                // rectangle, so maze mobs are not discarded just
                // for being inside a gate safe radius.
                if (inSafeZone(mob)) {
                    mob.discard();
                } else if (mob.getTarget() instanceof ServerPlayer target
                        && inSafeZone(target)) {
                    mob.setTarget(null);
                }
            }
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
                        && !(e instanceof BossEntity)
                        && !(e instanceof KitMobs.Creature kit
                                && kit.isFloorBoss())).size();
        // fix434: wide-field floors fight denser in the open.
        if (nearby >= (wideFieldFloor(floor) ? 18 : 12)) {
            return;
        }
        Random random = new Random(level.getGameTime() + player.getId());
        // fix200: themed mobs also haunt the dungeon maze itself
        // (stronghold-style), a little stronger than field mobs.
        // Not while the player is in the boss room.
        if(floor==100) return;
        if (!configFor(floor).fieldMonsters()) {
            return; // e.g. floor 22: no field monsters
        }
        int attempts = wideFieldFloor(floor) ? 14 : 8;
        for (int attempt = 0; attempt < attempts; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = 24 + random.nextDouble() * 16;
            int x = player.getBlockX() + (int) Math.round(Math.cos(angle) * dist);
            int z = player.getBlockZ() + (int) Math.round(Math.sin(angle) * dist);
            double fromCenter = Math.hypot(x - c.getX(), z - c.getZ());
            int[] arena = arenaCenter(floor, c.getX(), c.getZ());
            double fromArena = Math.hypot(x - arena[0], z - arena[1]);
            // fix220: everything outside towns/villages is
            // dungeon, so mobs spawn in every quadrant beyond the
            // safe zones (centre town / transfer gate and outer
            // settlements) and outside the boss room. The maze
            // quadrant is handled by spawnDungeonMob above.
            if (isSafeZone(floor, c.getX(), c.getZ(), x, z)
                    || fromCenter > radiusFor(floor)-3 || fromArena < R6Grid.floor(floor).radius+5) {
                continue;
            }
            // Villages beyond the fixed settlements (outer
            // districts) stay safe too: no spawns near villagers.
            if (!level.getEntitiesOfClass(
                    net.minecraft.world.entity.npc.Villager.class,
                    new AABB(x - 16, SURFACE_Y - 4, z - 16,
                            x + 16, SURFACE_Y + 28, z + 16)).isEmpty()) {
                continue;
            }
            // fix434: spawn on the terrain surface (mountain /
            // jungle floor), never buried inside the relief.
            if(!level.hasChunkAt(new BlockPos(x,SURFACE_Y,z)))continue;
            int gy=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            if(gy<=R6Grid.Y0) continue;
            if (gy < 0) {
                continue;
            }
            BlockPos pos = new BlockPos(x, gy, z);
            if (!level.getBlockState(pos).isAir()
                    || !level.getBlockState(pos.above()).isAir()) {
                continue;
            }
            EntityType<?>[] types = mobTypesForField(floor,
                    x - c.getX(), z - c.getZ());
            EntityType<?> type = types[random.nextInt(types.length)];
            // fix228: アクアスライム favour wet ground in the field
            // (plains ponds / lake shore); away from water they
            // usually become a ダイアウルフ instead.
            if (type == slime(SlimeMobEntity.Kind.AQUA_SLIME)
                    && random.nextFloat() < 0.7F
                    && !hasWaterNearby(level, x, z)) {
                type = ModEntities.DIRE_WOLF.get();
            }
            // fix330: aquatic catalog monsters only spawn at the
            // water's edge in the field (they still haunt the
            // maze / trap / spawner pools).
            KitMobs.Spec kitSpec = KitMobs.spec(
                    BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath());
            if (kitSpec != null
                    && "水棲生物".equals(kitSpec.category())
                    && !hasWaterNearby(level, x, z)) {
                continue;
            }
            Mob mob = (Mob) type.create(level);
            if (mob == null) {
                return;
            }
            mob.moveTo(x + 0.5, gy, z + 0.5,
                    random.nextFloat() * 360.0F, 0.0F);
            scaleFloorMob(mob, floor);
            if (!mobFits(level, mob)) {
                continue; // fix427: never spawn buried
            }
            mob.getPersistentData().putInt(TAG_FLOOR, floor);
            mob.setPersistenceRequired();
            level.addFreshEntity(mob);
            return;
        }
    }

    /** fix228: any water within a few blocks of a field spawn. */
    private static boolean hasWaterNearby(ServerLevel level, int x, int z) {
        for (int dx = -6; dx <= 6; dx += 2) {
            for (int dz = -6; dz <= 6; dz += 2) {
                for (int dy = -2; dy <= 8; dy++) {
                    if (level.getBlockState(new BlockPos(
                            x + dx, SURFACE_Y + dy, z + dz))
                            .is(Blocks.WATER)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * fix200: spawn one themed mob inside the dungeon maze near
     * the player. Only when the player is in the dungeon quadrant
     * but outside the boss room; the mob appears in a maze cell
     * 10-28 blocks away, never inside a wall.
     */
    private static boolean spawnDungeonMob(ServerLevel level,
                                           ServerPlayer player, int floor,
                                           BlockPos c, Random random) {
        int dx = player.getBlockX() - c.getX();
        int dz = player.getBlockZ() - c.getZ();
        if (wideFieldFloor(floor)) {
            return false; // fix434: no maze to haunt
        }
        if (!wholeDungeonFloor(floor)
                && quadrantOf(dx, dz) != dungeonQuadrant(floor)) {
            return false;
        }
        DungeonGeom g = dungeonGeom(floor, c.getX(), c.getZ());
        if (Math.hypot(player.getBlockX() - g.ax(),
                player.getBlockZ() - g.az()) < ARENA_R + 4) {
            return false; // boss room: no adds during the fight
        }
        for (int attempt = 0; attempt < 8; attempt++) {
            int i = random.nextInt(g.n());
            int j = random.nextInt(g.n());
            int x = g.x0() + i * DUNGEON_CELL + 4;
            int z = g.z0() + j * DUNGEON_CELL + 4;
            double fromPlayer = Math.hypot(x - player.getBlockX(),
                    z - player.getBlockZ());
            if (fromPlayer < 10 || fromPlayer > 28
                    || Math.hypot(x - g.ax(), z - g.az()) < ARENA_R + 4
                    // fix432: never inside the gate safe pocket
                    || (wholeDungeonFloor(floor)
                            && isSafeZone(floor, c.getX(), c.getZ(),
                                    x, z))) {
                continue;
            }
            BlockPos pos = new BlockPos(x, SURFACE_Y + 1, z);
            if (!level.getBlockState(pos).isAir()
                    || !level.getBlockState(pos.above()).isAir()
                    || level.getBlockState(pos.below()).isAir()) {
                continue;
            }
            EntityType<?>[] types = mobTypesForQuadrant(floor,
                    g.signX(), g.signZ());
            Mob mob = (Mob) types[random.nextInt(types.length)].create(level);
            if (mob == null) {
                return false;
            }
            mob.moveTo(x + 0.5, SURFACE_Y + 1.0, z + 0.5,
                    random.nextFloat() * 360.0F, 0.0F);
            scaleFloorMob(mob, floor);
            if (!mobFits(level, mob)) {
                continue; // fix427: never spawn buried
            }
            mob.getPersistentData().putInt(TAG_FLOOR, floor);
            mob.setPersistenceRequired();
            level.addFreshEntity(mob);
            return true;
        }
        return false;
    }
}
