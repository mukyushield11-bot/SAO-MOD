package com.example.saomod.underworld;

import com.example.saomod.ModBlocks;
import com.example.saomod.SaoMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** fix512: Underworld dimension (saomod:underworld). Finite
 *  flat map (world border, placeholder size) with the Central
 *  Cathedral built once at the origin and the system console
 *  on its top floor. Never rebuilt after first build (fix495). */
public final class UwDimension {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(
            Registries.DIMENSION,
            new ResourceLocation(SaoMod.MOD_ID, "underworld"));
    public static final int SURFACE_Y = 63;
    public static final int CATHEDRAL_R = 14;
    public static final int CATHEDRAL_H = 55;

    private UwDimension() {}

    public static boolean isUw(Level level) {
        return level != null && DIMENSION.equals(level.dimension());
    }

    public static ServerLevel level(net.minecraft.server.MinecraftServer s) {
        return s.getLevel(DIMENSION);
    }

    public static BlockPos arrival() {
        return new BlockPos(0, SURFACE_Y + 1, CATHEDRAL_R + 8);
    }

    public static void ensureCathedral(ServerLevel level) {
        UwStorage storage = UwStorage.get(level.getServer());
        level.getWorldBorder().setCenter(0.5, 0.5);
        level.getWorldBorder().setSize(2000.0);
        if (storage.cathedralBuilt()) return;
        build(level);
        storage.markCathedralBuilt();
        SaoMod.LOGGER.info("Central Cathedral built at origin");
    }

    private static void build(ServerLevel level) {
        int base = SURFACE_Y + 1;
        for (int y = 0; y <= CATHEDRAL_H; y++) {
            for (int dx = -CATHEDRAL_R; dx <= CATHEDRAL_R; dx++) {
                for (int dz = -CATHEDRAL_R; dz <= CATHEDRAL_R; dz++) {
                    double d = Math.hypot(dx, dz);
                    if (d > CATHEDRAL_R + 0.5) continue;
                    BlockPos pos = new BlockPos(dx, base + y, dz);
                    boolean wall = d > CATHEDRAL_R - 1.5;
                    boolean floor = y % 11 == 0 && d <= CATHEDRAL_R - 1.5;
                    boolean roof = y == CATHEDRAL_H;
                    // South door opening on the ground floor.
                    boolean door = dz == CATHEDRAL_R && Math.abs(dx) <= 1 && y <= 3;
                    if (door) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    } else if (wall || roof) {
                        level.setBlock(pos, (y % 11 == 0
                                ? Blocks.QUARTZ_BLOCK : Blocks.WHITE_CONCRETE)
                                .defaultBlockState(), 2);
                    } else if (floor) {
                        level.setBlock(pos, Blocks.POLISHED_DIORITE
                                .defaultBlockState(), 2);
                    } else if (!level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
        // Ladder shaft up the north inner wall.
        for (int y = 1; y < CATHEDRAL_H; y++) {
            BlockPos pos = new BlockPos(0, base + y, -CATHEDRAL_R + 2);
            level.setBlock(pos, Blocks.LADDER.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.LadderBlock.FACING,
                            net.minecraft.core.Direction.SOUTH), 2);
            // Openings in each floor beside the ladder.
            if (y % 11 == 0) {
                level.setBlock(new BlockPos(0, base + y, -CATHEDRAL_R + 3),
                        Blocks.AIR.defaultBlockState(), 2);
            }
        }
        // System console on the top floor (y = base+44 floor).
        int topFloor = base + 44;
        level.setBlock(new BlockPos(0, topFloor + 1, 0),
                ModBlocks.SYSTEM_CONSOLE.get().defaultBlockState(), 2);
        level.setBlock(new BlockPos(0, topFloor + 2, 0),
                Blocks.SEA_LANTERN.defaultBlockState(), 2);
        // Arrival path south of the door.
        for (int dz = CATHEDRAL_R; dz <= CATHEDRAL_R + 10; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                level.setBlock(new BlockPos(dx, SURFACE_Y, dz),
                        Blocks.POLISHED_DIORITE.defaultBlockState(), 2);
            }
        }
    }
}
