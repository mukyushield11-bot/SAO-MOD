package com.example.saomod.alo;

import com.example.saomod.SaoMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * fix511: Alfheim dimension (saomod:alo) -- the ALO world.
 *
 * Terrain is vanilla overworld noise with the single
 * saomod:fairy_forest biome, so the existing fairy-forest
 * features, the 妖精の村 structure and its spawns carry over
 * into this dimension unchanged. The nine fairy races, wing
 * flight (MP drain) and ALO magic already exist (fix158/165/
 * 504); WorldKind already maps saomod:alo to ALO, so the magic
 * gate and the dimension HP bar connect here with no rewrite.
 *
 * Skeleton scope (this stage): the dimension itself, a fixed
 * arrival plaza built once near the origin (never overwritten,
 * fix495), and fixed homes for ユウキ / シノン(ALO) /
 * リーファ(ALO) around it (SaoNpcPlacement). The nine race
 * capitals and a 世界樹 inside Alfheim are NOT built yet; the
 * existing 世界樹 dungeon stays in the overworld 妖精の森 for
 * now. Those are later stages, not silently simplified away.
 */
public final class AloDimension {

    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(
            Registries.DIMENSION, new ResourceLocation(SaoMod.MOD_ID, "alo"));

    /** Arrival plaza radius (blocks). */
    static final int PLAZA_R = 9;

    private AloDimension() {
    }

    public static boolean isAlo(Level level) {
        return level != null && DIMENSION.equals(level.dimension());
    }

    /** Arrival: the plaza centre (built on first entry). */
    public static boolean teleport(ServerPlayer player) {
        ServerLevel level = player.server.getLevel(DIMENSION);
        if (level == null) {
            player.sendSystemMessage(Component.literal(
                    "§cアルヴヘイム・ディメンションが見つからない"));
            return false;
        }
        BlockPos center = ensurePlaza(level);
        player.teleportTo(level, center.getX() + 0.5,
                center.getY() + 1.0, center.getZ() + 0.5,
                180.0F, 0.0F);
        player.sendSystemMessage(Component.literal(
                "§a《リンク・スタート》 アルヴヘイムへようこそ"));
        // First dive with no race yet: choose one of the nine
        // fairy races here (アルフ is not selectable, FairyRace).
        if (com.example.saomod.race.RaceManager.raceOf(player) == null) {
            com.example.saomod.network.ModNetwork.CHANNEL.send(
                    net.minecraftforge.network.PacketDistributor
                            .PLAYER.with(() -> player),
                    new com.example.saomod.network.ModNetwork
                            .OpenRaceSelectPacket());
        }
        return true;
    }

    /** Plaza centre, building the plaza on first entry only. */
    public static BlockPos ensurePlaza(ServerLevel level) {
        AloWorldData data = AloWorldData.get(level);
        if (data.isPlazaBuilt()) {
            return data.plazaCenter();
        }
        BlockPos center = findArrival(level);
        buildPlaza(level, center);
        data.markPlazaBuilt(center);
        SaoMod.LOGGER.info("ALO arrival plaza built at {},{},{}",
                center.getX(), center.getY(), center.getZ());
        return center;
    }

    /** Plaza centre if built, else null (no building). */
    public static BlockPos plazaCenter(ServerLevel level) {
        return AloWorldData.get(level).plazaCenter();
    }

    /**
     * A dry, reasonably flat spot near the origin. Chunks are
     * force-generated around each candidate so the heightmap is
     * real; water columns are skipped.
     */
    private static BlockPos findArrival(ServerLevel level) {
        for (int r = 0; r <= 256; r += 16) {
            for (int dx = -r; dx <= r; dx += 16) {
                for (int dz = -r; dz <= r; dz += 16) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    level.getChunk(dx >> 4, dz >> 4);
                    int y = level.getHeight(
                            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                            dx, dz);
                    if (y <= level.getMinBuildHeight() + 2
                            || y + 8 >= level.getMaxBuildHeight()) {
                        continue;
                    }
                    BlockPos ground = new BlockPos(dx, y - 1, dz);
                    if (!level.getFluidState(ground).isEmpty()
                            || !level.getFluidState(
                                    ground.above()).isEmpty()) {
                        continue;
                    }
                    return ground;
                }
            }
        }
        // Should not happen in a forest dimension; still land
        // the player somewhere survivable rather than failing.
        int y = Math.max(level.getSeaLevel() + 8,
                level.getMinBuildHeight() + 2);
        return new BlockPos(0, y, 0);
    }

    /**
     * One-time arrival plaza: a mossy-stone disc with a gold
     * ring and four lantern pillars, levelled into the terrain.
     * Only natural terrain is touched, and only this once --
     * after that the record in AloWorldData stops any rebuild.
     */
    private static void buildPlaza(ServerLevel level, BlockPos center) {
        int cy = center.getY();
        for (int dx = -PLAZA_R - 1; dx <= PLAZA_R + 1; dx++) {
            for (int dz = -PLAZA_R - 1; dz <= PLAZA_R + 1; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist > PLAZA_R + 0.5) {
                    continue;
                }
                int x = center.getX() + dx;
                int z = center.getZ() + dz;
                // Clear headroom above the plaza floor.
                for (int y = cy + 1; y <= cy + 4; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!level.getBlockState(pos).isAir()
                            && level.getBlockEntity(pos) == null) {
                        level.setBlock(pos,
                                Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                boolean ring = dist > PLAZA_R - 1.5;
                boolean cross = dx == 0 || dz == 0;
                level.setBlock(new BlockPos(x, cy, z),
                        (ring ? Blocks.MOSSY_STONE_BRICKS
                                : cross ? Blocks.POLISHED_ANDESITE
                                        : Blocks.STONE_BRICKS)
                                .defaultBlockState(), 2);
                // Fill under the disc edge so it never floats.
                for (int y = cy - 1; y >= cy - 4; y--) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (level.getBlockState(pos).isAir()
                            || !level.getFluidState(pos).isEmpty()) {
                        level.setBlock(pos,
                                Blocks.DIRT.defaultBlockState(), 2);
                    } else {
                        break;
                    }
                }
            }
        }
        // Centre marker + four lantern pillars.
        level.setBlock(center, Blocks.GOLD_BLOCK.defaultBlockState(), 2);
        int[][] pillars = {{PLAZA_R - 1, PLAZA_R - 1},
                {PLAZA_R - 1, -PLAZA_R + 1},
                {-PLAZA_R + 1, PLAZA_R - 1},
                {-PLAZA_R + 1, -PLAZA_R + 1}};
        for (int[] p : pillars) {
            BlockPos base = center.offset(p[0], 0, p[1]);
            for (int y = 1; y <= 3; y++) {
                level.setBlock(base.above(y),
                        Blocks.MOSSY_STONE_BRICKS
                                .defaultBlockState(), 2);
            }
            level.setBlock(base.above(4),
                    Blocks.LANTERN.defaultBlockState(), 2);
        }
    }
}
