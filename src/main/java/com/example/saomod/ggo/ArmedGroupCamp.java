package com.example.saomod.ggo;

import com.example.saomod.ModEntities;
import com.example.saomod.ModGunItems;
import com.example.saomod.ModItems;
import com.example.saomod.SaoMod;
import com.example.saomod.entity.ArmedGroupEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix359: 武装集団のキャンプ on the overworld field.
 *
 * <p>Every 5 seconds (first player in the overworld only) there
 * is a small chance that a camp appears 48-80 blocks from a
 * player, as long as no other camp's members are within 160
 * blocks. The spot must be flat natural ground with clear air
 * above the whole 11x9 plot, so camps land on plains / forest
 * clearings and never overwrite buildings. The camp follows the
 * reference images: a white A-frame tent and a wooden A-frame
 * tent at the back, a lit campfire with a cauldron and log seats
 * in front, lantern posts, barrels, a loot chest, a table and a
 * red flag. 4-5 hostile gunmen (leader + riflemen + shotgunner,
 * {@link ArmedGroupEntity}) guard it; nearby players get a chat
 * notice with the coordinates so the camp can be found.
 *
 * <p>Members despawn when far away like normal monsters; the
 * camp blocks stay behind as a ruin. Numbers are placeholders.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class ArmedGroupCamp {

    /** Chance per 5-second check (avg. one camp per ~4 minutes
     *  of overworld field time when none is nearby). */
    private static final double CHANCE = 0.02;
    private static final int MIN_DIST = 48;
    private static final int MAX_DIST = 80;
    private static final int CLEAR_RADIUS = 160;

    private ArmedGroupCamp() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 100 != 0
                || !(player.level() instanceof ServerLevel level)
                || level.dimension() != Level.OVERWORLD
                || level.players().isEmpty()
                || level.players().get(0) != player
                || player.isSpectator()) {
            return;
        }
        if (level.random.nextDouble() >= CHANCE) {
            return;
        }
        AABB around = player.getBoundingBox().inflate(CLEAR_RADIUS);
        if (!level.getEntitiesOfClass(ArmedGroupEntity.class,
                around).isEmpty()) {
            return;
        }
        // Camp near a random overworld player.
        List<ServerPlayer> players = level.players();
        ServerPlayer anchor = players.get(
                level.random.nextInt(players.size()));
        tryBuild(level, anchor);
    }

    private static void tryBuild(ServerLevel level,
                                 ServerPlayer anchor) {
        for (int attempt = 0; attempt < 24; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0;
            double dist = MIN_DIST + level.random.nextDouble()
                    * (MAX_DIST - MIN_DIST);
            int cx = anchor.blockPosition().getX()
                    + (int) Math.round(Math.cos(angle) * dist);
            int cz = anchor.blockPosition().getZ()
                    + (int) Math.round(Math.sin(angle) * dist);
            int cy = level.getHeight(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz)
                    - 1;
            BlockPos center = new BlockPos(cx, cy, cz);
            Direction facing = Direction.Plane.HORIZONTAL
                    .getRandomDirection(level.random);
            if (!plotClear(level, center, facing)) {
                continue;
            }
            build(level, center, facing);
            spawnMembers(level, center, facing);
            for (ServerPlayer p : level.players()) {
                if (p.blockPosition().distSqr(center) < 128 * 128) {
                    p.sendSystemMessage(Component.literal(
                            "近くに武装集団のキャンプが現れた（"
                                    + cx + ", " + cz + "）"));
                }
            }
            return;
        }
    }

    /** Flat natural ground, clear air above: no buildings, no
     *  water, no steep slopes. */
    private static boolean plotClear(ServerLevel level, BlockPos center,
                                     Direction facing) {
        for (int lx = -6; lx <= 6; lx++) {
            for (int lz = -5; lz <= 5; lz++) {
                BlockPos ground = transform(center, facing, lx, 0, lz);
                // Allow one block of height wobble across the plot.
                int gy = level.getHeight(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        ground.getX(), ground.getZ()) - 1;
                if (Math.abs(gy - center.getY()) > 1) {
                    return false;
                }
                BlockState groundState = level.getBlockState(
                        new BlockPos(ground.getX(), gy, ground.getZ()));
                if (!isNaturalGround(groundState)) {
                    return false;
                }
                for (int dy = 1; dy <= 4; dy++) {
                    BlockState above = level.getBlockState(
                            new BlockPos(ground.getX(), gy + dy,
                                    ground.getZ()));
                    if (!above.isAir() && !above.canBeReplaced()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean isNaturalGround(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.PODZOL) || state.is(Blocks.SAND)
                || state.is(Blocks.RED_SAND)
                || state.is(Blocks.SNOW_BLOCK)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.STONE)
                || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.MUD);
    }

    // ------------------------------------------------------------ build

    /** Local camp coords: lx -5..5 (right), lz -4..4 (front +),
     *  ly above the ground block. Rotated by the camp facing. */
    private static BlockPos transform(BlockPos center, Direction facing,
                                      int lx, int ly, int lz) {
        int dx;
        int dz;
        switch (facing) {
            case SOUTH -> { dx = -lx; dz = lz; }
            case NORTH -> { dx = lx; dz = -lz; }
            case EAST -> { dx = lz; dz = lx; }
            case WEST -> { dx = -lz; dz = -lx; }
            default -> { dx = lx; dz = lz; }
        }
        return center.offset(dx, ly, dz);
    }

    private static Direction rotate(Direction facing, Direction local) {
        // Local +Z is the camp front (= facing), local +X is the
        // camp right when seen from the front.
        return switch (local) {
            case SOUTH -> facing;
            case NORTH -> facing.getOpposite();
            case EAST -> facing.getCounterClockWise();
            case WEST -> facing.getClockWise();
            default -> local;
        };
    }

    private static void set(ServerLevel level, BlockPos center,
                            Direction facing, int lx, int ly, int lz,
                            BlockState state) {
        level.setBlock(transform(center, facing, lx, ly, lz), state,
                Block.UPDATE_ALL);
    }

    private static BlockState stairs(Block block, Direction facing,
                                     Direction localFacing) {
        return block.defaultBlockState()
                .setValue(StairBlock.FACING,
                        rotate(facing, localFacing))
                .setValue(StairBlock.HALF, Half.BOTTOM);
    }

    private static void build(ServerLevel level, BlockPos center,
                              Direction facing) {
        // Ground patches: coarse dirt under the camp, gravel path
        // out the front.
        for (int lx = -5; lx <= 5; lx++) {
            for (int lz = -4; lz <= 3; lz++) {
                if ((lx + lz) % 3 != 0) {
                    set(level, center, facing, lx, 0, lz,
                            Blocks.COARSE_DIRT.defaultBlockState());
                }
            }
        }
        for (int lz = 3; lz <= 5; lz++) {
            set(level, center, facing, 0, 0, lz,
                    Blocks.GRAVEL.defaultBlockState());
        }

        // Two A-frame tents at the back: white quartz (left, like
        // reference 1) and oak (right, like reference 2).
        tent(level, center, facing, -3, Blocks.QUARTZ_STAIRS,
                Blocks.WHITE_WOOL);
        tent(level, center, facing, 3, Blocks.OAK_STAIRS,
                Blocks.OAK_PLANKS);
        // Bed inside the white tent, chest + barrel in the oak one.
        set(level, center, facing, -3, 1, -3,
                Blocks.RED_WOOL.defaultBlockState());
        set(level, center, facing, -3, 1, -4,
                Blocks.WHITE_WOOL.defaultBlockState());
        set(level, center, facing, 3, 1, -3,
                Blocks.BARREL.defaultBlockState());

        // Red flag pole between the tents.
        for (int ly = 1; ly <= 4; ly++) {
            set(level, center, facing, 0, ly, -4,
                    Blocks.OAK_FENCE.defaultBlockState());
        }
        set(level, center, facing, 0, 4, -3,
                Blocks.RED_BANNER.defaultBlockState());

        // Campfire in front centre, cobble ring, log seats,
        // cauldron beside it.
        set(level, center, facing, 0, 1, 1,
                Blocks.CAMPFIRE.defaultBlockState()
                        .setValue(CampfireBlock.LIT, true));
        set(level, center, facing, -1, 1, 1,
                Blocks.COBBLESTONE.defaultBlockState());
        set(level, center, facing, 1, 1, 1,
                Blocks.COBBLESTONE.defaultBlockState());
        set(level, center, facing, 0, 1, 0,
                Blocks.COBBLESTONE.defaultBlockState());
        set(level, center, facing, 0, 1, 2,
                Blocks.COBBLESTONE.defaultBlockState());
        BlockState logSeat = Blocks.OAK_LOG.defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS,
                        rotate(facing, Direction.EAST).getAxis());
        set(level, center, facing, -2, 1, 1, logSeat);
        set(level, center, facing, 2, 1, 1, logSeat);
        set(level, center, facing, 1, 1, 3,
                Blocks.WATER_CAULDRON.defaultBlockState()
                        .setValue(LayeredCauldronBlock.LEVEL, 3));

        // Table + bench (left front), crafting table, barrels and
        // the loot chest (right front), hay bale target.
        set(level, center, facing, -3, 1, 2,
                Blocks.OAK_FENCE.defaultBlockState());
        set(level, center, facing, -2, 1, 2,
                Blocks.OAK_FENCE.defaultBlockState());
        set(level, center, facing, -3, 2, 2,
                Blocks.OAK_SLAB.defaultBlockState());
        set(level, center, facing, -2, 2, 2,
                Blocks.OAK_SLAB.defaultBlockState());
        set(level, center, facing, -3, 1, 3,
                stairs(Blocks.OAK_STAIRS, facing, Direction.NORTH));
        set(level, center, facing, -4, 1, 0,
                Blocks.CRAFTING_TABLE.defaultBlockState());
        set(level, center, facing, 4, 1, 0,
                Blocks.BARREL.defaultBlockState());
        set(level, center, facing, 5, 1, 1,
                Blocks.BARREL.defaultBlockState());
        set(level, center, facing, -5, 1, 3,
                Blocks.HAY_BLOCK.defaultBlockState());
        lootChest(level, center, facing, 3, 1, 0);

        // Lantern posts at the front corners.
        for (int lx : new int[] {-5, 5}) {
            set(level, center, facing, lx, 1, 4,
                    Blocks.OAK_FENCE.defaultBlockState());
            set(level, center, facing, lx, 2, 4,
                    Blocks.OAK_FENCE.defaultBlockState());
            set(level, center, facing, lx, 3, 4,
                    Blocks.LANTERN.defaultBlockState());
        }
    }

    /** A-frame tent centred on lx (5 wide, ridge along z,
     *  lz -4..-2, open at the front). */
    private static void tent(ServerLevel level, BlockPos center,
                             Direction facing, int cx,
                             Block stairBlock, Block backBlock) {
        for (int lz = -4; lz <= -2; lz++) {
            set(level, center, facing, cx - 2, 1, lz,
                    stairs(stairBlock, facing, Direction.EAST));
            set(level, center, facing, cx - 1, 2, lz,
                    stairs(stairBlock, facing, Direction.EAST));
            set(level, center, facing, cx, 3, lz,
                    backBlock.defaultBlockState());
            set(level, center, facing, cx + 1, 2, lz,
                    stairs(stairBlock, facing, Direction.WEST));
            set(level, center, facing, cx + 2, 1, lz,
                    stairs(stairBlock, facing, Direction.WEST));
        }
        // Back wall.
        set(level, center, facing, cx - 1, 1, -4,
                backBlock.defaultBlockState());
        set(level, center, facing, cx, 1, -4,
                backBlock.defaultBlockState());
        set(level, center, facing, cx + 1, 1, -4,
                backBlock.defaultBlockState());
        set(level, center, facing, cx, 2, -4,
                backBlock.defaultBlockState());
    }

    private static void lootChest(ServerLevel level, BlockPos center,
                                  Direction facing,
                                  int lx, int ly, int lz) {
        BlockPos pos = transform(center, facing, lx, ly, lz);
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(),
                Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
            chest.setItem(4, new ItemStack(ModItems.CREDIT.get(),
                    50 + level.random.nextInt(101)));
            chest.setItem(13, new ItemStack(
                    ModGunItems.AMMO_556.get(), 16));
            chest.setItem(22, new ItemStack(Items.BREAD, 3));
        }
    }

    private static void spawnMembers(ServerLevel level, BlockPos center,
                                     Direction facing) {
        // Leader by the flag, riflemen by the tents / fire,
        // shotgunner at the front. Sometimes a fifth member.
        spawn(level, center, facing, 0, 0,
                ArmedGroupEntity.Role.LEADER);
        spawn(level, center, facing, -3, 0,
                ArmedGroupEntity.Role.RIFLEMAN);
        spawn(level, center, facing, 3, 2,
                ArmedGroupEntity.Role.RIFLEMAN);
        spawn(level, center, facing, 1, 4,
                ArmedGroupEntity.Role.SHOTGUNNER);
        if (level.random.nextBoolean()) {
            spawn(level, center, facing, -1, 3,
                    ArmedGroupEntity.Role.RIFLEMAN);
        }
    }

    private static void spawn(ServerLevel level, BlockPos center,
                              Direction facing, int lx, int lz,
                              ArmedGroupEntity.Role role) {
        BlockPos pos = transform(center, facing, lx, 1, lz);
        ArmedGroupEntity member = ModEntities.ARMED_GROUP_MEMBER.get()
                .create(level);
        if (member == null) {
            return;
        }
        member.setRole(role);
        member.setHomePos(center.above());
        member.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                facing.toYRot(), 0.0F);
        member.finalizeSpawn(level,
                level.getCurrentDifficultyAt(pos),
                MobSpawnType.EVENT, null, null);
        level.addFreshEntity(member);
    }
}
