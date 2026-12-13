package com.example.saomod.aincrad;

import com.example.saomod.ModBlocks;
import com.example.saomod.ModEntities;
import com.example.saomod.SaoMod;
import com.example.saomod.entity.BossEntity;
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
 *
 * Layout: the 100 floors are floating-island discs in one dimension
 * (Minecraft's height limit cannot stack 100 full floors), arranged
 * 10x10 with centres 512 blocks apart, radius 48, surface y=64.
 * Each floor is generated once on first visit: central town plaza
 * with a transfer gate, houses, themed terrain (10 bands of 10
 * floors), and a labyrinth boss arena at the north edge with a boss
 * gate. Defeating the floor boss unlocks the next floor for every
 * player nearby (progress is per-player persistent data, survives
 * death via ModEvents clone copy).
 *
 * Enemies: themed vanilla mobs are spawned by the server tick only
 * inside this dimension, scaled by floor; the SAO bosses' natural
 * spawn gate also refuses everything outside this dimension
 * (BossEntity.checkNaturalSpawn), so implemented enemy mobs only
 * appear in Aincrad. Spawn eggs / summon crystals / commands are
 * the deliberate debug bypass, as before.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class Aincrad {

    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(
            Registries.DIMENSION, new ResourceLocation(SaoMod.MOD_ID, "aincrad"));

    public static final String TAG_UNLOCKED = "saomod_aincrad_unlocked";
    public static final String TAG_FLOOR = "saomod_aincrad_floor";

    static final int SPACING = 512;
    static final int RADIUS = 48;
    static final int SURFACE_Y = 64;

    /**
     * Fixed floor-name list (index 1-100). Known canonical town /
     * floor names; floors without a confirmed name stay "第N層"
     * rather than inventing one. Edit here only.
     */
    static final String[] FLOOR_NAMES = new String[101];
    static {
        String[] known = {
            "1:始まりの街", "2:ウルバス", "3:ズムフト", "4:ロービア",
            "5:カルルイン", "6:スタチオン", "8:フリーベン", "10:千蛇城",
            "11:タフト", "22:コラル", "24:パナレーゼ", "27:ロンバール",
            "35:ミーシェ", "39:ノルフィレット", "47:フローリア",
            "48:リンダース", "50:アルゲード", "55:グランザム",
            "56:パニ", "57:マーテン", "59:ダナク", "61:セルムブルグ",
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
                "§b《アインクラッド》 " + floorName(floor)));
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

    // ---- floor generation ------------------------------------------

    /** Theme per 10-floor band: surface, sub-surface, accent, log, leaves. */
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

    private static void set(ServerLevel level, int x, int y, int z, Block block) {
        level.setBlock(new BlockPos(x, y, z), block.defaultBlockState(), 2);
    }

    public static void ensureFloor(ServerLevel level, int floor) {
        BlockPos c = center(floor);
        // Marker: chiseled quartz under the transfer gate.
        if (level.getBlockState(c.below()).is(Blocks.CHISELED_QUARTZ_BLOCK)) {
            return;
        }
        Block[] theme = THEMES[(floor - 1) / 10];
        Random random = new Random(0xA11C4ADL + floor * 7919L);
        int cx = c.getX();
        int cz = c.getZ();

        // Island disc + hollow tapering underside.
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r > RADIUS) {
                    continue;
                }
                int x = cx + dx;
                int z = cz + dz;
                set(level, x, SURFACE_Y, z, theme[0]);
                set(level, x, SURFACE_Y - 1, z, theme[1]);
                int depth = 2 + (int) ((RADIUS - r) / 3.0);
                set(level, x, SURFACE_Y - depth, z, Blocks.STONE);
                set(level, x, SURFACE_Y - depth + 1, z, Blocks.STONE);
                if (r > RADIUS - 1.5) {
                    set(level, x, SURFACE_Y + 1, z, Blocks.STONE_BRICK_WALL);
                }
            }
        }

        // Cross roads + central plaza.
        for (int d = -RADIUS + 2; d <= RADIUS - 2; d++) {
            for (int w = -1; w <= 1; w++) {
                set(level, cx + w, SURFACE_Y, cz + d, Blocks.STONE_BRICKS);
                set(level, cx + d, SURFACE_Y, cz + w, Blocks.STONE_BRICKS);
            }
        }
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                if (dx * dx + dz * dz <= 81) {
                    set(level, cx + dx, SURFACE_Y, cz + dz, Blocks.QUARTZ_BLOCK);
                }
            }
        }
        // Transfer gate on its marker pedestal.
        set(level, cx, SURFACE_Y - 1, cz, Blocks.CHISELED_QUARTZ_BLOCK);
        set(level, cx, SURFACE_Y, cz, Blocks.QUARTZ_PILLAR);
        set(level, cx, SURFACE_Y + 1, cz, ModBlocks.AINCRAD_GATE.get());
        // Plaza lamps.
        for (int[] lamp : new int[][]{{7, 7}, {7, -7}, {-7, 7}, {-7, -7}}) {
            set(level, cx + lamp[0], SURFACE_Y + 1, cz + lamp[1], Blocks.OAK_FENCE);
            set(level, cx + lamp[0], SURFACE_Y + 2, cz + lamp[1], Blocks.SEA_LANTERN);
        }

        // Four town houses.
        for (int[] house : new int[][]{{18, 14}, {-18, 14}, {18, -14}, {-18, -14}}) {
            buildHouse(level, cx + house[0], cz + house[1], theme);
        }

        // Scattered themed trees / pillars away from town and roads.
        for (int i = 0; i < 26; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = 16 + random.nextDouble() * (RADIUS - 22);
            int x = cx + (int) Math.round(Math.cos(angle) * dist);
            int z = cz + (int) Math.round(Math.sin(angle) * dist);
            if (Math.abs(x - cx) <= 3 || Math.abs(z - cz) <= 3
                    || (z < cz - 18 && Math.abs(x - cx) <= 18)) {
                continue;
            }
            int height = 3 + random.nextInt(3);
            for (int y = 1; y <= height; y++) {
                set(level, x, SURFACE_Y + y, z, theme[3]);
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    set(level, x + dx, SURFACE_Y + height + 1, z + dz, theme[4]);
                }
            }
            set(level, x, SURFACE_Y + height + 2, z, theme[4]);
        }

        buildBossArena(level, floor, cx, cz, theme);
        SaoMod.LOGGER.info("Aincrad floor {} generated at {},{}", floor, cx, cz);
    }

    private static void buildHouse(ServerLevel level, int hx, int hz, Block[] theme) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                set(level, hx + dx, SURFACE_Y, hz + dz, Blocks.OAK_PLANKS);
                boolean wall = Math.abs(dx) == 3 || Math.abs(dz) == 2;
                if (wall) {
                    for (int y = 1; y <= 3; y++) {
                        set(level, hx + dx, SURFACE_Y + y, hz + dz, theme[2]);
                    }
                }
                set(level, hx + dx, SURFACE_Y + 4, hz + dz, Blocks.DARK_OAK_PLANKS);
            }
        }
        // Door opening (south), window, bed, light.
        set(level, hx, SURFACE_Y + 1, hz + 2, Blocks.AIR);
        set(level, hx, SURFACE_Y + 2, hz + 2, Blocks.AIR);
        set(level, hx - 3, SURFACE_Y + 2, hz, Blocks.GLASS_PANE);
        set(level, hx + 3, SURFACE_Y + 2, hz, Blocks.GLASS_PANE);
        set(level, hx - 2, SURFACE_Y + 1, hz - 1, Blocks.RED_BED);
        set(level, hx + 2, SURFACE_Y + 1, hz - 1, Blocks.CRAFTING_TABLE);
        set(level, hx, SURFACE_Y + 3, hz, Blocks.LANTERN);
    }

    private static void buildBossArena(ServerLevel level, int floor,
                                       int cx, int cz, Block[] theme) {
        int az = cz - 34;
        int arenaR = 13;
        for (int dx = -arenaR - 1; dx <= arenaR + 1; dx++) {
            for (int dz = -arenaR - 1; dz <= arenaR + 1; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r > arenaR + 1) {
                    continue;
                }
                set(level, cx + dx, SURFACE_Y, az + dz,
                        r > arenaR - 1 ? theme[2] : Blocks.POLISHED_BLACKSTONE_BRICKS);
                if (r > arenaR - 0.5 && r <= arenaR + 1) {
                    // South entrance gap.
                    if (!(dz > 0 && Math.abs(dx) <= 1)) {
                        for (int y = 1; y <= 7; y++) {
                            set(level, cx + dx, SURFACE_Y + y, az + dz,
                                    Blocks.STONE_BRICKS);
                        }
                    }
                }
            }
        }
        // Corner pillars with soul lanterns + boss gate at the entrance.
        for (int[] pillar : new int[][]{{9, 9}, {9, -9}, {-9, 9}, {-9, -9}}) {
            for (int y = 1; y <= 5; y++) {
                set(level, cx + pillar[0], SURFACE_Y + y, az + pillar[1],
                        Blocks.POLISHED_BLACKSTONE_BRICKS);
            }
            set(level, cx + pillar[0], SURFACE_Y + 6, az + pillar[1],
                    Blocks.SOUL_LANTERN);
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
        // Floor scaling on top of each boss's base stats.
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

    // ---- floor enemies (Aincrad-only) ------------------------------

    private static final EntityType<?>[][] BAND_MOBS = {
        {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER},
        {EntityType.HUSK, EntityType.SKELETON, EntityType.SPIDER},
        {EntityType.ZOMBIE, EntityType.PILLAGER, EntityType.CAVE_SPIDER},
        {EntityType.STRAY, EntityType.ZOMBIE, EntityType.SKELETON},
        {EntityType.ZOMBIE, EntityType.WITCH, EntityType.SPIDER},
        {EntityType.BLAZE, EntityType.WITHER_SKELETON, EntityType.MAGMA_CUBE},
        {EntityType.HUSK, EntityType.PILLAGER, EntityType.VINDICATOR},
        {EntityType.ZOMBIE, EntityType.WITCH, EntityType.ENDERMAN},
        {EntityType.WITHER_SKELETON, EntityType.VINDICATOR, EntityType.ENDERMAN},
        {EntityType.ENDERMAN, EntityType.SHULKER, EntityType.WITHER_SKELETON},
    };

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
            EntityType<?>[] types = BAND_MOBS[(floor - 1) / 10];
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
