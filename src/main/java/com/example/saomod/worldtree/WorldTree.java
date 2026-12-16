package com.example.saomod.worldtree;

import com.example.saomod.ModEntities;
import com.example.saomod.ModItems;
import com.example.saomod.SaoMod;
import com.example.saomod.mobkit.KitMobs;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix380: 世界樹ダンジョン in the 妖精の森 (fairy_forest).
 *
 * <p>Reference images: a colossal pale trunk twisted like a
 * spiral ribbon, roots gripping the ground, branches and a
 * green crown far above the clouds. The trunk is a dungeon:
 * enter through the root arch on the south side and climb the
 * spiral ramp inside the hollow trunk (about 13 turns, 120
 * blocks up), past three landing platforms with chests and
 * plant-monster spawners, to the boss chamber at the top where
 * 妖精王オベイロン waits (fix396; formerly the catalog tree
 * boss 《千枝の老王オルム》). Defeating him respawns him after
 * 20 minutes.
 *
 * <p>Built once, on visit: the first time a player is in the
 * fairy forest, a flat spot 56-104 blocks away inside the biome
 * is searched (never inside the fairy village; fix495: the
 * whole footprint must be pristine natural ground with only
 * air/leaves/logs above it, so a player build is never a
 * candidate) and the tree is raised there, with a chat
 * notice giving the coordinates. The record lives in
 * {@link WorldTreeData}, so it is never rebuilt over player
 * edits. Geometry was path-checked offline (entrance to boss
 * floor walkable, tools/gen_fix380_preview.py). Numbers are
 * placeholders.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class WorldTree {

    private WorldTree() {}

    private static final ResourceKey<Biome> FAIRY_FOREST =
            ResourceKey.create(Registries.BIOME,
                    new ResourceLocation(SaoMod.MOD_ID, "fairy_forest"));
    private static final String BOSS_TAG = "saomod_world_tree_boss";
    private static final long BOSS_RESPAWN_TICKS = 24000L;
    private static long retryAt;

    // ---- geometry (mirrored in tools/gen_fix380_preview.py) ----
    /** Trunk radius profile {height, radius} from the floor. */
    private static final double[][] PROFILE = {
            {0, 15.0}, {8, 12.0}, {20, 10.0}, {60, 8.6},
            {110, 8.0}, {118, 9.0}, {124, 13.5}, {136, 13.5},
            {142, 10.0}, {150, 6.0}, {158, 3.2}};
    private static final int TRUNK_TOP = 158;
    private static final int BOSS_FLOOR_Y = 120;
    private static final int[] LANDINGS = {30, 60, 90};
    private static final double STEP_DA = 0.34;
    private static final double STEP_A0 = Math.PI / 2.0;
    private static final double TWIST = 0.11;
    private static final double LOBE = 0.16;

    private static double radius(double y) {
        if (y <= PROFILE[0][0]) {
            return PROFILE[0][1];
        }
        for (int i = 1; i < PROFILE.length; i++) {
            if (y <= PROFILE[i][0]) {
                double t = (y - PROFILE[i - 1][0])
                        / (PROFILE[i][0] - PROFILE[i - 1][0]);
                return PROFILE[i - 1][1]
                        + (PROFILE[i][1] - PROFILE[i - 1][1]) * t;
            }
        }
        return PROFILE[PROFILE.length - 1][1];
    }

    private static double innerR(double y) {
        double r = radius(y);
        return Math.min(r - 2.4, 0.82 * r - 1.0);
    }

    private static double outerR(double y, double th) {
        return radius(y) * (1.0 + LOBE * Math.cos(3.0 * th - TWIST * y));
    }

    private static int stepY(int i) {
        return 1 + i / 2;
    }

    private static double stepA(int i) {
        return STEP_A0 + i * STEP_DA;
    }

    private static int topStep() {
        int i = 0;
        while (stepY(i) < BOSS_FLOOR_Y) {
            i++;
        }
        return i;
    }

    // ------------------------------------------------------------ tick

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)
                || !(player.level() instanceof ServerLevel level)
                || level.dimension() != Level.OVERWORLD
                || player.isSpectator()) {
            return;
        }
        if (player.tickCount % 100 == 50) {
            ensureBuilt(level, player);
        }
        if (player.tickCount % 20 == 10) {
            checkBoss(level, player);
        }
    }

    @SubscribeEvent
    public static void onBossDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)
                || !event.getEntity().getPersistentData()
                        .getBoolean(BOSS_TAG)) {
            return;
        }
        WorldTreeData data = WorldTreeData.get(level);
        data.setBossRespawnAt(level.getGameTime() + BOSS_RESPAWN_TICKS);
        for (ServerPlayer nearby : level.getEntitiesOfClass(
                ServerPlayer.class,
                event.getEntity().getBoundingBox().inflate(96.0))) {
            nearby.sendSystemMessage(Component.literal(
                    "§a妖精王オベイロンを倒した！　世界樹の頂に静けさが戻った"));
        }
    }

    /** Entrance position for the debug teleport, or null. */
    public static BlockPos entrancePos(ServerLevel level) {
        WorldTreeData data = WorldTreeData.get(level);
        if (!data.isBuilt()) {
            return null;
        }
        BlockPos c = data.center();
        return new BlockPos(c.getX(), c.getY() + 1, c.getZ() + 24);
    }

    // ------------------------------------------------------------ build

    private static void ensureBuilt(ServerLevel level,
                                    ServerPlayer player) {
        WorldTreeData data = WorldTreeData.get(level);
        if (data.isBuilt()
                || level.getGameTime() < retryAt
                || !level.getBiome(player.blockPosition())
                        .is(FAIRY_FOREST)) {
            return;
        }
        BlockPos spot = search(level, player.blockPosition());
        if (spot == null) {
            retryAt = level.getGameTime() + 12000L;
            return;
        }
        build(level, spot);
        data.markBuilt(spot);
        player.sendSystemMessage(Component.literal(
                "§a妖精の森に世界樹がそびえている（" + spot.getX()
                        + ", " + spot.getZ()
                        + "）。南の根のアーチから中に入り、螺旋の坂を"
                        + "登った頂上にボス部屋がある"));
    }

    private static BlockPos search(ServerLevel level, BlockPos from) {
        for (int dist : new int[]{56, 72, 88, 104}) {
            for (int k = 0; k < 16; k++) {
                double a = k * Math.PI / 8.0;
                int cx = from.getX()
                        + (int) Math.round(Math.cos(a) * dist);
                int cz = from.getZ()
                        + (int) Math.round(Math.sin(a) * dist);
                BlockPos center = candidate(level, cx, cz);
                if (center != null) {
                    return center;
                }
            }
        }
        return null;
    }

    private static BlockPos candidate(ServerLevel level, int cx,
                                      int cz) {
        // Whole footprint + canopy must be loaded.
        for (int dx : new int[]{-32, 0, 32}) {
            for (int dz : new int[]{-32, 0, 32}) {
                if (!level.isLoaded(new BlockPos(cx + dx, 64, cz + dz))) {
                    return null;
                }
            }
        }
        int baseY = level.getHeight(
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz) - 1;
        if (baseY + 175 >= level.getMaxBuildHeight()
                || baseY <= level.getSeaLevel()) {
            return null;
        }
        if (!level.getBiome(new BlockPos(cx, baseY + 1, cz))
                .is(FAIRY_FOREST)) {
            return null;
        }
        // Flat, dry, natural ground; no village, no block entities.
        for (int dx = -20; dx <= 20; dx += 4) {
            for (int dz = -20; dz <= 20; dz += 4) {
                if (dx * dx + dz * dz > 20 * 20) {
                    continue;
                }
                int gy = level.getHeight(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        cx + dx, cz + dz) - 1;
                if (Math.abs(gy - baseY) > 4) {
                    return null;
                }
                BlockPos ground = new BlockPos(cx + dx, gy, cz + dz);
                if (!level.getFluidState(ground.above()).isEmpty()
                        || !level.getBlockState(ground)
                                .isSolidRender(level, ground)) {
                    return null;
                }
            }
        }
        // fix495: the whole footprint (plus the entrance path
        // to the south) must be pristine natural ground --
        // every surface block natural, nothing above it but
        // air / leaves / logs, no block entities, no fluid.
        // A player build, however flat and chest-free, fails
        // this and the tree simply is not placed there; when
        // in doubt, do not build.
        for (int dx = -22; dx <= 22; dx++) {
            for (int dz = -22; dz <= 32; dz++) {
                boolean path = dz > 22 && Math.abs(dx) <= 2;
                if (!path && dx * dx + dz * dz > 22 * 22) {
                    continue;
                }
                int gy = level.getHeight(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        cx + dx, cz + dz) - 1;
                if (Math.abs(gy - baseY) > 4) {
                    return null;
                }
                BlockPos ground = new BlockPos(cx + dx, gy, cz + dz);
                if (!isNaturalGround(
                        level.getBlockState(ground))) {
                    return null;
                }
                for (int dy = -2; dy <= 12; dy++) {
                    BlockPos pos = new BlockPos(
                            cx + dx, baseY + dy, cz + dz);
                    if (level.getBlockEntity(pos) != null
                            || !level.getFluidState(pos).isEmpty()) {
                        return null;
                    }
                    if (dy >= 1) {
                        BlockState above = level.getBlockState(pos);
                        if (!above.isAir()
                                && !above.is(BlockTags.LEAVES)
                                && !above.is(BlockTags.LOGS)
                                && !above.canBeReplaced()) {
                            return null;
                        }
                    }
                }
                // fix495: nothing but leaves/logs above the
                // checked band either (the trunk cylinder
                // clears/overwrites up to the canopy).
                int top = level.getHeight(
                        Heightmap.Types.MOTION_BLOCKING,
                        cx + dx, cz + dz);
                for (int y = Math.max(top - 1, baseY + 13);
                        y >= baseY + 13; y--) {
                    BlockState above = level.getBlockState(
                            new BlockPos(cx + dx, y, cz + dz));
                    if (!above.isAir()
                            && !above.is(BlockTags.LEAVES)
                            && !above.is(BlockTags.LOGS)
                            && !above.canBeReplaced()) {
                        return null;
                    }
                }
            }
        }
        Structure village = level.registryAccess()
                .registryOrThrow(Registries.STRUCTURE)
                .get(new ResourceLocation(SaoMod.MOD_ID,
                        "fairy_village"));
        if (village != null) {
            for (int[] o : new int[][]{{0, 0}, {-24, 0}, {24, 0},
                    {0, -24}, {0, 24}}) {
                if (level.structureManager().getStructureAt(
                        new BlockPos(cx + o[0], baseY, cz + o[1]),
                        village).isValid()) {
                    return null;
                }
            }
        }
        return new BlockPos(cx, baseY, cz);
    }

    /** fix495: untouched fairy-forest surface blocks only. */
    private static boolean isNaturalGround(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.DIRT)
                || state.is(Blocks.PODZOL)
                || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.MOSS_BLOCK)
                || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.ROOTED_DIRT)
                || state.is(Blocks.STONE)
                || state.is(Blocks.ANDESITE)
                || state.is(Blocks.DIORITE)
                || state.is(Blocks.GRANITE)
                || state.is(Blocks.SAND)
                || state.is(Blocks.GRAVEL);
    }

    private static void build(ServerLevel level, BlockPos c) {
        Random random = new Random(0x57EEDL + c.getX() * 31L + c.getZ());
        clearGround(level, c);
        buildTrunk(level, c);
        buildRoots(level, c);
        buildInterior(level, c, random);
        buildCanopy(level, c, random);
        buildEntrance(level, c);
    }

    /** Flatten the footprint and clear trees above it. */
    private static void clearGround(ServerLevel level, BlockPos c) {
        for (int dx = -20; dx <= 20; dx++) {
            for (int dz = -20; dz <= 20; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > 20) {
                    continue;
                }
                // Fill / level the ground disc.
                for (int dy = -4; dy <= 0; dy++) {
                    BlockPos pos = c.offset(dx, dy, dz);
                    if (level.getBlockState(pos).isAir()
                            || !level.getFluidState(pos).isEmpty()) {
                        set(level, pos, dy == 0
                                ? Blocks.GRASS_BLOCK : Blocks.DIRT);
                    }
                }
                if (r <= 19) {
                    for (int dy = 1; dy <= 10; dy++) {
                        BlockPos pos = c.offset(dx, dy, dz);
                        if (level.getBlockEntity(pos) == null) {
                            set(level, pos, Blocks.AIR);
                        }
                    }
                }
                // Clear tree crowns / trunks in the build cylinder.
                if (r <= 19) {
                    for (int dy = 11; dy <= 170; dy++) {
                        BlockPos pos = c.offset(dx, dy, dz);
                        BlockState state = level.getBlockState(pos);
                        if (state.is(BlockTags.LEAVES)
                                || state.is(BlockTags.LOGS)) {
                            set(level, pos, Blocks.AIR);
                        }
                    }
                }
            }
        }
        // Entrance path to the south.
        for (int dz = 12; dz <= 30; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                BlockPos pos = c.offset(dx, 0, dz);
                set(level, pos, (dx + dz) % 2 == 0
                        ? Blocks.MOSS_BLOCK
                        : Blocks.MOSSY_COBBLESTONE);
                for (int dy = 1; dy <= 4; dy++) {
                    BlockPos air = c.offset(dx, dy, dz);
                    if (level.getBlockEntity(air) == null
                            && level.getBlockState(air)
                                    .canBeReplaced()) {
                        set(level, air, Blocks.AIR);
                    }
                }
            }
        }
    }

    /**
     * The twisted trunk shell: three pale ribbons spiral around
     * it (phase = cos(3θ - twist·y) picks the bark tone), the
     * inside is a smooth hollow shaft.
     */
    private static void buildTrunk(ServerLevel level, BlockPos c) {
        for (int y = 0; y <= TRUNK_TOP; y++) {
            double ir = innerR(y);
            int ext = (int) (radius(y) * 1.2) + 2;
            for (int dx = -ext; dx <= ext; dx++) {
                for (int dz = -ext; dz <= ext; dz++) {
                    double r = Math.hypot(dx, dz);
                    double th = Math.atan2(dz, dx);
                    BlockPos pos = c.offset(dx, y, dz);
                    if (r < ir) {
                        if (y > 0) {
                            set(level, pos, Blocks.AIR);
                        }
                        continue;
                    }
                    if (r > outerR(y, th)) {
                        continue;
                    }
                    // Entrance arch (south, tapering with height).
                    double dth = Math.abs(wrapPi(th - Math.PI / 2.0));
                    double archW = y < 5 ? 0.30
                            : 0.30 - (y - 4) * 0.07;
                    if (y < 8 && dth < archW) {
                        set(level, pos, Blocks.AIR);
                        continue;
                    }
                    set(level, pos, bark(y, th, r, ir, dx, dz));
                }
            }
        }
        // Interior ground floor.
        double ir0 = innerR(0);
        for (int dx = -16; dx <= 16; dx++) {
            for (int dz = -16; dz <= 16; dz++) {
                if (Math.hypot(dx, dz) < ir0 + 0.5) {
                    set(level, c.offset(dx, 0, dz),
                            (dx + dz) % 2 == 0
                                    ? Blocks.MOSS_BLOCK
                                    : Blocks.MOSSY_COBBLESTONE);
                }
            }
        }
    }

    private static BlockState bark(int y, double th, double r,
                                   double ir, int dx, int dz) {
        double phase = Math.cos(3.0 * th - TWIST * y);
        double noise = hash(dx, y, dz);
        // Inner surface: warm planks with darker spiral pillars.
        if (r < ir + 1.0) {
            if (phase < -0.75) {
                return pillar(Blocks.STRIPPED_OAK_LOG);
            }
            return (noise < 0.12 ? Blocks.OAK_PLANKS
                    : Blocks.BIRCH_PLANKS).defaultBlockState();
        }
        // Moss creeping up the outside near the ground.
        if (y < 14 && noise < 0.30 - y * 0.018) {
            return Blocks.MOSS_BLOCK.defaultBlockState();
        }
        if (phase > 0.55) {
            return pillar(Blocks.STRIPPED_BIRCH_LOG);
        }
        if (phase > 0.10) {
            return Blocks.BONE_BLOCK.defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        }
        if (phase > -0.55) {
            return (noise < 0.25 ? Blocks.SMOOTH_QUARTZ
                    : Blocks.CALCITE).defaultBlockState();
        }
        if (phase > -0.88) {
            return Blocks.CALCITE.defaultBlockState();
        }
        return pillar(Blocks.STRIPPED_OAK_LOG);
    }

    private static BlockState pillar(Block block) {
        return block.defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
    }

    /** Six great roots gripping the ground (none blocking south). */
    private static void buildRoots(ServerLevel level, BlockPos c) {
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3.0;
            for (int s = 0; s <= 26; s++) {
                double t = s / 26.0;
                double dist = 9.0 + t * 17.0;
                double cy = 6.0 * (1.0 - t) * (1.0 - t) - 1.0;
                double tube = 3.2 * (1.0 - t) + 0.7;
                int cx = (int) Math.round(Math.cos(a) * dist);
                int cz = (int) Math.round(Math.sin(a) * dist);
                int ext = (int) tube + 1;
                for (int dx = -ext; dx <= ext; dx++) {
                    for (int dz = -ext; dz <= ext; dz++) {
                        for (int dy = -ext; dy <= ext; dy++) {
                            double d = Math.sqrt(dx * dx + dz * dz
                                    + dy * dy * 1.6);
                            if (d > tube) {
                                continue;
                            }
                            int y = (int) Math.round(cy) + dy;
                            if (y < -2) {
                                continue;
                            }
                            BlockPos pos = c.offset(cx + dx, y,
                                    cz + dz);
                            if (level.getBlockEntity(pos) != null) {
                                continue;
                            }
                            double noise = hash(cx + dx, y, cz + dz);
                            set(level, pos, noise < 0.18
                                    ? Blocks.MOSS_BLOCK
                                            .defaultBlockState()
                                    : pillar(Blocks.STRIPPED_BIRCH_LOG));
                        }
                    }
                }
            }
        }
    }

    /**
     * Interior dungeon: spiral ramp hugging the wall, landing
     * platforms (chest + plant spawners), wall lights / windows,
     * hanging roots in the central shaft, boss floor at the top.
     */
    private static void buildInterior(ServerLevel level, BlockPos c,
                                      Random random) {
        int top = topStep();
        // Spiral ramp steps.
        for (int i = 0; i <= top; i++) {
            int y = stepY(i);
            double a = stepA(i);
            double ir = innerR(y);
            int ext = (int) ir + 2;
            for (int dx = -ext; dx <= ext; dx++) {
                for (int dz = -ext; dz <= ext; dz++) {
                    double r = Math.hypot(dx, dz);
                    double th = Math.atan2(dz, dx);
                    if (r >= ir - 3.7 && r <= ir + 0.4
                            && Math.abs(wrapPi(th - a)) <= 0.19) {
                        set(level, c.offset(dx, y, dz),
                                i % 8 < 4 ? Blocks.BIRCH_PLANKS
                                        : Blocks.OAK_PLANKS);
                    }
                }
            }
        }
        // Landing platforms toward the centre, behind the arrival
        // angle so the ramp below keeps its headroom.
        String[][] landingMobs = {
                {"トレント", "マンイーター"},
                {"絞め蔦", "歩き茸"},
                {"天空花", "呪木"}};
        for (int li = 0; li < LANDINGS.length; li++) {
            int y = LANDINGS[li];
            int iL = 0;
            while (stepY(iL) < y) {
                iL++;
            }
            double aL = stepA(iL);
            double ir = innerR(y);
            int ext = (int) ir + 2;
            for (int dx = -ext; dx <= ext; dx++) {
                for (int dz = -ext; dz <= ext; dz++) {
                    double r = Math.hypot(dx, dz);
                    double th = Math.atan2(dz, dx);
                    double rel = wrap2Pi(th - aL);
                    if (r <= ir - 2.6
                            && (rel >= 2.0 * Math.PI - 2.4
                                    || rel <= 0.2)) {
                        set(level, c.offset(dx, y, dz),
                                (dx + dz) % 2 == 0
                                        ? Blocks.BIRCH_PLANKS
                                        : Blocks.MOSS_BLOCK);
                    }
                }
            }
            // Support column + hanging decor under the platform.
            for (int dy = 1; dy <= 6; dy++) {
                set(level, c.offset(0, y - dy, 0),
                        pillar(Blocks.STRIPPED_OAK_LOG));
            }
            set(level, c.offset(1, y - 1, 0), Blocks.SPORE_BLOSSOM);
            set(level, c.offset(-1, y - 1, 1), Blocks.HANGING_ROOTS);
            // Chest and two spawners on the platform.
            BlockPos chest = polar(c, aL - 1.1, ir - 3.4, y + 1);
            placeChest(level, chest, li, random);
            placeSpawner(level, polar(c, aL - 0.45, 1.9, y + 1),
                    landingMobs[li][0]);
            placeSpawner(level, polar(c, aL - 1.75, 1.9, y + 1),
                    landingMobs[li][1]);
            lantern(level, c.offset(0, y + 4, 0));
        }
        // Boss floor disc, with a sector hole over the ramp arrival.
        double aTop = stepA(top);
        double irB = innerR(BOSS_FLOOR_Y);
        int extB = (int) irB + 2;
        for (int dx = -extB; dx <= extB; dx++) {
            for (int dz = -extB; dz <= extB; dz++) {
                double r = Math.hypot(dx, dz);
                double th = Math.atan2(dz, dx);
                double rel = wrap2Pi(th - aTop);
                boolean hole = (rel >= 2.0 * Math.PI - 2.0
                        || rel <= 0.35) && r >= irB - 3.7;
                if (r <= irB + 0.3 && !hole) {
                    Block block = r < 2.5
                            ? Blocks.MOSS_BLOCK
                            : (Math.abs(r - 6.0) < 0.6
                                    ? Blocks.GOLD_BLOCK
                                    : ((dx + dz) % 2 == 0
                                            ? Blocks.BIRCH_PLANKS
                                            : Blocks.OAK_PLANKS));
                    set(level, c.offset(dx, BOSS_FLOOR_Y, dz), block);
                }
            }
        }
        // Boss-room reward chest opposite the entrance hole.
        placeChest(level, polar(c, aTop + Math.PI, irB - 1.6,
                BOSS_FLOOR_Y + 1), 3, random);
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3.0 + 0.4;
            lantern(level, polar(c, a, irB - 1.2, BOSS_FLOOR_Y + 6));
        }
        // Wall lights and windows opposite the ramp, hanging
        // lanterns down the central shaft.
        for (int y = 9; y < BOSS_FLOOR_Y; y += 6) {
            double a = rampAngleAt(y) + Math.PI;
            double ir = innerR(y);
            BlockPos light = polar(c, a, ir + 0.4, y + 2);
            set(level, light, Blocks.SHROOMLIGHT);
            if (y % 18 == 9) {
                for (int dy = 0; dy <= 2; dy++) {
                    for (double da = -0.16; da <= 0.16; da += 0.08) {
                        BlockPos win = polar(c, a + da, ir + 0.9,
                                y + dy);
                        if (level.getBlockState(win).isAir()) {
                            continue;
                        }
                        set(level, win,
                                Blocks.LIGHT_BLUE_STAINED_GLASS);
                    }
                }
            }
            if (y % 12 == 9) {
                lantern(level, c.offset(0, y + 3, 0));
                set(level, c.offset(0, y + 4, 0), Blocks.CHAIN);
                set(level, c.offset(0, y + 5, 0), Blocks.CHAIN);
            }
        }
        // Glow lichen / vines on the inner wall.
        for (int y = 2; y < BOSS_FLOOR_Y; y++) {
            double ir = innerR(y);
            for (int k = 0; k < 3; k++) {
                double a = hash(y, k, 7) * Math.PI * 2.0;
                if (Math.abs(wrapPi(a - rampAngleAt(y))) < 0.5) {
                    continue;
                }
                BlockPos pos = polar(c, a, ir - 0.4, y);
                if (level.getBlockState(pos).isAir()) {
                    set(level, pos, hash(y, k, 13) < 0.5
                            ? Blocks.GLOW_LICHEN
                            : Blocks.HANGING_ROOTS);
                }
            }
        }
    }

    private static double rampAngleAt(int y) {
        int i = Math.max(0, (y - 1) * 2);
        return stepA(i);
    }

    private static BlockPos polar(BlockPos c, double angle,
                                  double r, int y) {
        return c.offset((int) Math.round(Math.cos(angle) * r), y,
                (int) Math.round(Math.sin(angle) * r));
    }

    private static void lantern(ServerLevel level, BlockPos pos) {
        set(level, pos, Blocks.LANTERN.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LanternBlock.HANGING,
                        true));
    }

    private static void placeChest(ServerLevel level, BlockPos pos,
                                   int tier, Random random) {
        set(level, pos, Blocks.CHEST);
        if (!(level.getBlockEntity(pos)
                instanceof ChestBlockEntity chest)) {
            return;
        }
        chest.setCustomName(Component.literal("世界樹の宝箱"));
        java.util.List<ItemStack> loot = new java.util.ArrayList<>();
        // fix490: chest Col as a コル袋 (was credit items).
        loot.add(com.example.saomod.currency.ColManager.chestBag(
                40 + tier * 60 + random.nextInt(40)));
        loot.add(new ItemStack(ModItems.HEALING_CRYSTAL.get(),
                1 + tier));
        loot.add(new ItemStack(Items.GOLDEN_APPLE, 1 + tier / 2));
        loot.add(new ItemStack(Items.EMERALD, 2 + tier * 2));
        if (tier >= 1) {
            loot.add(new ItemStack(ModItems.ANTIDOTE_CRYSTAL.get(), 2));
            loot.add(new ItemStack(Items.DIAMOND, tier));
        }
        if (tier >= 2) {
            loot.add(new ItemStack(ModItems.CRYSTALLITE_INGOT.get(),
                    tier - 1));
        }
        if (tier >= 3) {
            loot.add(new ItemStack(ModItems.SA_CORE.get()));
            loot.add(new ItemStack(ModItems.TRANSFER_CRYSTAL.get(), 2));
            loot.add(new ItemStack(Items.NETHERITE_SCRAP));
        }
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

    private static void placeSpawner(ServerLevel level, BlockPos pos,
                                     String mobName) {
        KitMobs.Spec spec = null;
        for (KitMobs.Spec s : KitMobs.ALL) {
            if (s.name().equals(mobName) && s.variant() == 0) {
                spec = s;
                break;
            }
        }
        if (spec == null) {
            return;
        }
        set(level, pos, Blocks.SPAWNER);
        if (level.getBlockEntity(pos)
                instanceof SpawnerBlockEntity spawner) {
            var base = spawner.getSpawner();
            base.setEntityId(spec.type().get(), level,
                    level.getRandom(), pos);
            var tag = base.save(new net.minecraft.nbt.CompoundTag());
            tag.putShort("SpawnCount", (short) 2);
            tag.putShort("SpawnRange", (short) 4);
            tag.putShort("MaxNearbyEntities", (short) 5);
            tag.putShort("RequiredPlayerRange", (short) 18);
            tag.putShort("MinSpawnDelay", (short) 240);
            tag.putShort("MaxSpawnDelay", (short) 480);
            base.load(level, pos, tag);
            spawner.setChanged();
        }
    }

    /** Branches and the great crown above the boss chamber. */
    private static void buildCanopy(ServerLevel level, BlockPos c,
                                    Random random) {
        for (int k = 0; k < 7; k++) {
            double a = k * Math.PI * 2.0 / 7.0 + 0.3;
            int startY = 136 + (k % 3) * 5;
            double length = 22.0 + (k % 3) * 4.0;
            BlockPos end = null;
            for (int s = 0; s <= 24; s++) {
                double t = s / 24.0;
                double dist = 3.0 + t * length;
                double y = startY + t * t * 14.0 + t * 4.0;
                double tube = 2.2 * (1.0 - t) + 0.6;
                int cx = (int) Math.round(Math.cos(a) * dist);
                int cz = (int) Math.round(Math.sin(a) * dist);
                int cy = (int) Math.round(y);
                int ext = (int) tube + 1;
                for (int dx = -ext; dx <= ext; dx++) {
                    for (int dz = -ext; dz <= ext; dz++) {
                        for (int dy = -ext; dy <= ext; dy++) {
                            if (Math.sqrt(dx * dx + dz * dz
                                    + dy * dy) <= tube) {
                                set(level, c.offset(cx + dx, cy + dy,
                                        cz + dz),
                                        pillar(Blocks.STRIPPED_BIRCH_LOG));
                            }
                        }
                    }
                }
                end = c.offset(cx, cy, cz);
            }
            if (end != null) {
                leafBlob(level, end, 7, 4, 7);
            }
        }
        leafBlob(level, c.offset(0, 160, 0), 12, 6, 12);
        leafBlob(level, c.offset(0, 168, 0), 8, 5, 8);
    }

    private static void leafBlob(ServerLevel level, BlockPos center,
                                 int rx, int ry, int rz) {
        for (int dx = -rx; dx <= rx; dx++) {
            for (int dy = -ry; dy <= ry; dy++) {
                for (int dz = -rz; dz <= rz; dz++) {
                    double d = (dx * dx) / (double) (rx * rx)
                            + (dy * dy) / (double) (ry * ry)
                            + (dz * dz) / (double) (rz * rz);
                    if (d > 1.0) {
                        continue;
                    }
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (!level.getBlockState(pos).isAir()) {
                        continue;
                    }
                    double noise = hash(pos.getX(), pos.getY(),
                            pos.getZ());
                    Block leaf = noise < 0.55
                            ? Blocks.AZALEA_LEAVES
                            : noise < 0.80
                                    ? Blocks.FLOWERING_AZALEA_LEAVES
                                    : Blocks.CHERRY_LEAVES;
                    set(level, pos, leaf.defaultBlockState()
                            .setValue(LeavesBlock.PERSISTENT, true)
                            .setValue(LeavesBlock.DISTANCE, 7));
                }
            }
        }
    }

    /** Root arch, sign and lanterns at the south entrance. */
    private static void buildEntrance(ServerLevel level, BlockPos c) {
        for (int side : new int[]{-4, 4}) {
            for (int y = 1; y <= 8; y++) {
                set(level, c.offset(side, y, 13),
                        pillar(Blocks.STRIPPED_BIRCH_LOG));
            }
            lantern(level, c.offset(side, 7, 14));
            set(level, c.offset(side, 0, 14), Blocks.MOSS_BLOCK);
            set(level, c.offset(side, 1, 14),
                    Blocks.FLOWERING_AZALEA);
        }
        for (int dx = -4; dx <= 4; dx++) {
            set(level, c.offset(dx, 9, 13),
                    pillar(Blocks.STRIPPED_OAK_LOG));
        }
        BlockPos signPos = c.offset(0, 8, 13);
        set(level, signPos, Blocks.OAK_SIGN.defaultBlockState()
                .setValue(StandingSignBlock.ROTATION, 0));
        if (level.getBlockEntity(signPos)
                instanceof SignBlockEntity sign) {
            sign.setText(sign.getFrontText()
                    .setMessage(0, Component.literal("世界樹"))
                    .setMessage(1, Component.literal("ダンジョン"))
                    .setMessage(2, Component.literal("頂上にボス部屋"))
                    .setMessage(3, Component.literal("螺旋の坂を登れ")),
                    true);
            sign.setChanged();
        }
        for (int[] spot : new int[][]{{-6, 16}, {6, 16}, {-7, 22},
                {7, 22}, {-3, 27}, {3, 27}}) {
            BlockPos pos = c.offset(spot[0], 1, spot[1]);
            if (level.getBlockState(pos).isAir()) {
                set(level, pos, hash(spot[0], 1, spot[1]) < 0.5
                        ? Blocks.FLOWERING_AZALEA
                        : Blocks.AZALEA);
            }
        }
    }

    // ------------------------------------------------------------ boss

    private static void checkBoss(ServerLevel level,
                                  ServerPlayer player) {
        WorldTreeData data = WorldTreeData.get(level);
        if (!data.isBuilt()
                || level.getGameTime() < data.bossRespawnAt()) {
            return;
        }
        BlockPos c = data.center();
        BlockPos p = player.blockPosition();
        double dx = p.getX() - c.getX();
        double dz = p.getZ() - c.getZ();
        if (dx * dx + dz * dz > 14 * 14
                || p.getY() < c.getY() + BOSS_FLOOR_Y - 2
                || p.getY() > c.getY() + BOSS_FLOOR_Y + 24) {
            return;
        }
        BlockPos arena = c.offset(0, BOSS_FLOOR_Y + 1, 0);
        // fix396: 最上階ボスは妖精王オベイロン。旧守護者オルムが
        // 残っている既存ワールドでは、入室時に退場させて差し替える。
        boolean alive = false;
        for (Mob e : level.getEntitiesOfClass(Mob.class,
                new AABB(arena).inflate(48.0),
                e -> e.isAlive() && e.getPersistentData()
                        .getBoolean(BOSS_TAG))) {
            if (e instanceof com.example.saomod.entity.SaoCharacterEntity ch
                    && ch.kind() == com.example.saomod.entity
                            .SaoCharacterEntity.Kind.OBERON) {
                alive = true;
            } else {
                e.discard();
            }
        }
        if (alive) {
            return;
        }
        Mob boss = ModEntities.OBERON.get().create(level);
        if (boss == null) {
            return;
        }
        boss.moveTo(c.getX() + 0.5, c.getY() + BOSS_FLOOR_Y + 1,
                c.getZ() + 0.5, 180.0F, 0.0F);
        boss.setHealth(boss.getMaxHealth());
        boss.setCustomName(Component.literal("妖精王オベイロン"));
        boss.setCustomNameVisible(true);
        boss.getPersistentData().putBoolean(BOSS_TAG, true);
        boss.setPersistenceRequired();
        boss.restrictTo(arena, 16);
        level.addFreshEntity(boss);
        for (ServerPlayer nearby : level.getEntitiesOfClass(
                ServerPlayer.class, new AABB(arena).inflate(64.0))) {
            nearby.sendSystemMessage(Component.literal(
                    "§4《妖精王オベイロン》が出現した"));
        }
    }

    // ------------------------------------------------------------ util

    private static double wrapPi(double a) {
        double r = a % (2.0 * Math.PI);
        if (r > Math.PI) {
            r -= 2.0 * Math.PI;
        } else if (r < -Math.PI) {
            r += 2.0 * Math.PI;
        }
        return r;
    }

    private static double wrap2Pi(double a) {
        double r = a % (2.0 * Math.PI);
        return r < 0 ? r + 2.0 * Math.PI : r;
    }

    /** Deterministic 0..1 noise for bark / leaf variation. */
    private static double hash(int x, int y, int z) {
        int h = x * 7349 ^ y * 911 ^ z * 3571;
        h ^= h >> 13;
        h *= 0x5bd1e995;
        h ^= h >> 15;
        return (h & 1023) / 1024.0;
    }

    private static void set(ServerLevel level, BlockPos pos,
                            Block block) {
        level.setBlock(pos, block.defaultBlockState(), 2);
    }

    private static void set(ServerLevel level, BlockPos pos,
                            BlockState state) {
        level.setBlock(pos, state, 2);
    }
}
