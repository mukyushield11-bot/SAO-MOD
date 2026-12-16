package com.example.saomod.ggo;

import com.example.saomod.ModEntities;
import com.example.saomod.entity.GgoMerchantEntity;
import com.example.saomod.entity.UntouchableGunmanEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;

/**
 * fix350: builds the "Untouchable!" lane near the 総督府 merchants
 * (reference image: a straight wooden lane with fences, paper
 * lanterns on poles, barrels, a WELCOME arch at the entrance and
 * the gunman's platform + hut at the far end).
 *
 * <p>Like the helper robots (fix347) this is ensured on visit, so
 * the course appears in already-generated 総督府 too. A flat, mostly
 * clear 29x7 strip is searched around the merchant cluster
 * (streets / the desert edge of the city).
 * fix495: the lane is built only on a strip that is pristine
 * natural ground with nothing above it (score
 * must be 0 -- no obstacle is ever overwritten), and only
 * once ever, recorded in {@link UntouchableData}. If the
 * gunman is gone afterwards only the gunman respawns; the
 * lane blocks are never rebuilt over player edits.
 * If no spot qualifies the search retries on a later visit.
 */
public final class UntouchableArena {

    private UntouchableArena() {}

    private static final int LANE = UntouchableGunmanEntity.LANE_LENGTH;
    /** Failed searches retry after this many ticks (per cluster). */
    private static final Map<BlockPos, Long> RETRY_AT = new HashMap<>();

    public static void ensure(ServerLevel level, ServerPlayer player) {
        AABB near = player.getBoundingBox().inflate(32.0);
        var merchants = level.getEntitiesOfClass(
                GgoMerchantEntity.class, near,
                e -> e.isAlive()
                        && e.kind() != GgoMerchantEntity.Kind.ROBOT);
        if (merchants.isEmpty()) {
            return;
        }
        BlockPos center = merchants.get(0).blockPosition();
        var gunmen = level.getEntitiesOfClass(
                UntouchableGunmanEntity.class,
                new AABB(center).inflate(128.0),
                UntouchableGunmanEntity::isAlive);
        if (!gunmen.isEmpty()) {
            return;
        }
        // fix495: already built once -- respawn only the
        // gunman (an entity), never the lane blocks.
        UntouchableData data = UntouchableData.get(level);
        Candidate recorded = data.arenaNear(center);
        if (recorded != null) {
            spawnGunman(level, recorded);
            return;
        }
        long now = level.getGameTime();
        if (now < RETRY_AT.getOrDefault(center, 0L)) {
            return;
        }
        Candidate best = search(level, center);
        if (best == null) {
            RETRY_AT.put(center, now + 12000L);
            return;
        }
        build(level, best);
        data.markBuilt(best.start(), best.dir());
        spawnGunman(level, best);
        player.displayClientMessage(Component.literal(
                "総督府にミニゲーム「Untouchable!」のコースを設置した（"
                        + best.start.getX() + ", " + best.start.getZ()
                        + "）。スタート地点でスニークすると開始、"
                        + "弾を避けて奥のNPCにタッチで賞金"
                        + UntouchableGunmanEntity.INITIAL_POOL
                        + "クレジット！"), false);
    }

    record Candidate(BlockPos start, Direction dir, int score) {}

    /** Spawn (or respawn) the gunman; never touches blocks. */
    private static void spawnGunman(ServerLevel level, Candidate best) {
        UntouchableGunmanEntity gunman =
                ModEntities.UNTOUCHABLE_GUNMAN.get().create(level);
        if (gunman == null) {
            return;
        }
        BlockPos platform = local(best, LANE + 2, 0, 1);
        gunman.moveTo(platform.getX() + 0.5, platform.getY(),
                platform.getZ() + 0.5,
                best.dir.getOpposite().toYRot(), 0.0F);
        gunman.setArena(local(best, 1, 0, 0), best.dir);
        gunman.setCustomName(Component.literal("Untouchable! のガンマン"));
        gunman.setCustomNameVisible(true);
        gunman.setPersistenceRequired();
        level.addFreshEntity(gunman);
    }

    /** Local lane coordinates to world: along the lane, across it,
     *  and up from the lane floor level. */
    private static BlockPos local(Candidate c, int along, int across,
                                  int up) {
        Direction side = c.dir.getClockWise();
        return c.start.relative(c.dir, along).relative(side, across)
                .above(up);
    }

    private static Candidate search(ServerLevel level, BlockPos center) {
        Candidate best = null;
        Direction[] dirs = {Direction.NORTH, Direction.SOUTH,
                Direction.EAST, Direction.WEST};
        for (int radius = 14; radius <= 62; radius += 4) {
            for (int angle = 0; angle < 16; angle++) {
                int ox = (int) Math.round(
                        Math.cos(angle * Math.PI / 8.0) * radius);
                int oz = (int) Math.round(
                        Math.sin(angle * Math.PI / 8.0) * radius);
                for (Direction dir : dirs) {
                    int sx = center.getX() + ox;
                    int sz = center.getZ() + oz;
                    int sy = level.getHeight(
                            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                            sx, sz);
                    Candidate candidate = new Candidate(
                            new BlockPos(sx, sy, sz), dir, 0);
                    int score = score(level, candidate);
                    if (score >= 0 && (best == null
                            || score < best.score())) {
                        best = new Candidate(candidate.start(), dir,
                                score);
                        if (score == 0) {
                            return best;
                        }
                    }
                }
            }
            // A decent spot near the shops beats a perfect one far
            // out in the desert.
            if (best != null && best.score() == 0) {
                return best;
            }
        }
        // fix495: pristine strips only (score 0). A lane is
        // never laid over obstacles, however few.
        return best != null && best.score() == 0 ? best : null;
    }

    /** Obstacle count in the lane volume, or -1 if unusable
     *  (block entities, water, steep ground, unloaded chunks). */
    private static int score(ServerLevel level, Candidate c) {
        int obstacles = 0;
        int minGround = Integer.MAX_VALUE;
        int maxGround = Integer.MIN_VALUE;
        for (int along = -2; along <= LANE + 5; along++) {
            for (int across = -3; across <= 3; across++) {
                BlockPos floor = local(c, along, across, -1);
                if (!level.isLoaded(floor)) {
                    return -1;
                }
                int ground = level.getHeight(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        floor.getX(), floor.getZ());
                minGround = Math.min(minGround, ground);
                maxGround = Math.max(maxGround, ground);
                if (maxGround - minGround > 3) {
                    return -1;
                }
                // fix495: the lane floor replaces the ground
                // block, so the ground must be natural terrain
                // -- never a player
                // floor. Anything else is an obstacle, and
                // score 0 is required, so it is never touched.
                BlockState groundState = level.getBlockState(floor);
                if (!isNaturalOrStreet(groundState)
                        || level.getBlockEntity(floor) != null) {
                    obstacles++;
                }
                for (int up = 0; up <= 3; up++) {
                    BlockPos pos = local(c, along, across, up);
                    BlockState state = level.getBlockState(pos);
                    if (state.getFluidState().getType() != Fluids.EMPTY) {
                        return -1;
                    }
                    if (level.getBlockEntity(pos) != null) {
                        return -1;
                    }
                    if (!state.isAir()
                            && !state.canBeReplaced()) {
                        obstacles++;
                    }
                }
            }
        }
        // The lane floor itself must mostly sit on solid ground.
        for (int along = 0; along <= LANE + 4; along += 4) {
            BlockPos under = local(c, along, 0, -2);
            if (!level.getBlockState(under)
                    .isSolidRender(level, under)) {
                obstacles += 6;
            }
        }
        return obstacles;
    }

    /** fix495: natural terrain only. Street/floor materials
     *  are excluded: a player floor made of them must never
     *  qualify as a pristine strip. */
    private static boolean isNaturalOrStreet(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.SAND)
                || state.is(Blocks.RED_SAND)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.STONE)
                || state.is(Blocks.ANDESITE)
                || state.is(Blocks.DIORITE)
                || state.is(Blocks.GRANITE)
;
    }

    private static void build(ServerLevel level, Candidate c) {
        BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState planksAlt = Blocks.OAK_PLANKS.defaultBlockState();
        BlockState fence = Blocks.SPRUCE_FENCE.defaultBlockState();
        BlockState log = Blocks.SPRUCE_LOG.defaultBlockState();
        BlockState bricks = Blocks.BRICKS.defaultBlockState();

        // Lane floor (checker of two woods, like the reference).
        for (int along = -2; along <= LANE + 4; along++) {
            for (int across = -3; across <= 3; across++) {
                BlockPos pos = local(c, along, across, -1);
                if (level.getBlockEntity(pos) == null) {
                    level.setBlock(pos,
                            (along + across) % 2 == 0 ? planks : planksAlt,
                            3);
                }
                // Clear headroom only where it is replaceable.
                for (int up = 0; up <= 2; up++) {
                    BlockPos air = local(c, along, across, up);
                    BlockState state = level.getBlockState(air);
                    if (!state.isAir() && state.canBeReplaced()) {
                        level.setBlock(air, Blocks.AIR.defaultBlockState(),
                                3);
                    }
                }
            }
        }
        // Side fences.
        for (int along = -1; along <= LANE + 3; along++) {
            for (int side : new int[] {-3, 3}) {
                placeIfAir(level, local(c, along, side, 0), fence);
            }
        }
        // Entrance arch with the WELCOME sign.
        for (int side : new int[] {-3, 3}) {
            for (int up = 0; up <= 3; up++) {
                placeIfAir(level, local(c, -2, side, up), log);
            }
        }
        for (int across = -3; across <= 3; across++) {
            placeIfAir(level, local(c, -2, across, 4), log);
        }
        BlockPos signPos = local(c, -2, 0, 3);
        Direction facing = c.dir.getOpposite();
        if (level.getBlockState(signPos).isAir()) {
            level.setBlock(signPos, Blocks.SPRUCE_SIGN.defaultBlockState()
                    .setValue(StandingSignBlock.ROTATION,
                            (int) ((facing.toYRot() + 180.0F) / 22.5F)
                                    & 15), 3);
            if (level.getBlockEntity(signPos)
                    instanceof SignBlockEntity sign) {
                sign.setText(sign.getFrontText()
                        .setMessage(0, Component.literal("Untouchable!"))
                        .setMessage(1, Component.literal("WELCOME"))
                        .setMessage(2, Component.literal("NEW CHALLENGER!"))
                        .setMessage(3, Component.literal(
                                "賞金" + UntouchableGunmanEntity.INITIAL_POOL
                                        + "クレジット")), true);
                sign.setChanged();
            }
        }
        // Lantern poles and barrels along the lane.
        for (int along = 2; along <= LANE; along += 6) {
            for (int side : new int[] {-4, 4}) {
                BlockPos base = local(c, along, side, -1);
                int ground = level.getHeight(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        base.getX(), base.getZ());
                BlockPos pole = new BlockPos(base.getX(),
                        Math.max(ground, c.start.getY() - 1),
                        base.getZ());
                for (int up = 0; up <= 2; up++) {
                    placeIfAir(level, pole.above(up),
                            fence.setValue(FenceBlock.NORTH, false));
                }
                placeIfAir(level, pole.above(3),
                        Blocks.LANTERN.defaultBlockState()
                                .setValue(LanternBlock.HANGING, true));
            }
        }
        for (int[] barrel : new int[][] {{-1, -4}, {-1, 4},
                {LANE + 3, -4}, {LANE + 3, 4}, {LANE + 4, -3}}) {
            BlockPos pos = local(c, barrel[0], barrel[1], 0);
            placeIfAir(level, pos, Blocks.BARREL.defaultBlockState());
        }
        // Gunman's raised platform and the hut backdrop behind him.
        for (int along = LANE + 1; along <= LANE + 4; along++) {
            for (int across = -3; across <= 3; across++) {
                BlockPos pos = local(c, along, across, 0);
                if (level.getBlockEntity(pos) == null) {
                    level.setBlock(pos, planks, 3);
                }
            }
        }
        for (int across = -3; across <= 3; across++) {
            for (int up = 1; up <= 3; up++) {
                placeIfAir(level, local(c, LANE + 5, across, up),
                        up == 3 ? log : bricks);
            }
        }
        for (int along = LANE + 3; along <= LANE + 6; along++) {
            for (int across = -4; across <= 4; across++) {
                placeIfAir(level, local(c, along, across, 4),
                        Blocks.SPRUCE_SLAB.defaultBlockState());
            }
        }
        // Marker lines across the lane: stepping on each purple
        // line makes the gunman shoot faster; the last, red line
        // triggers his quick-draw barrage with no prediction line.
        for (int along : new int[] {4, 8, 12, 16, 20}) {
            for (int across = -2; across <= 2; across++) {
                placeIfAir(level, local(c, along, across, 0),
                        Blocks.PURPLE_CARPET.defaultBlockState());
            }
        }
        for (int across = -2; across <= 2; across++) {
            placeIfAir(level, local(c, 22, across, 0),
                    Blocks.RED_CARPET.defaultBlockState());
        }
    }

    private static void placeIfAir(ServerLevel level, BlockPos pos,
                                   BlockState state) {
        BlockState current = level.getBlockState(pos);
        if ((current.isAir() || current.canBeReplaced())
                && level.getBlockEntity(pos) == null) {
            level.setBlock(pos, state, 3);
        }
    }
}
