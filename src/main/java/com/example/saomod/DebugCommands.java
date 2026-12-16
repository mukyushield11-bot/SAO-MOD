package com.example.saomod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.datafixers.util.Pair;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix162: debug teleport commands.
 *   /saomod tp fairy_forest    nearest 妖精の森 (saomod:fairy_forest)
 *   /saomod tp fairy_village   nearest 妖精の村 (saomod:fairy_village)
 * Aliases: forest / village. Creative mode only (user instruction).
 * Search uses the same radii as vanilla /locate; the destination is
 * the surface above the located position in the overworld.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class DebugCommands {

    private static final ResourceKey<Biome> FAIRY_FOREST = ResourceKey.create(
            Registries.BIOME, new ResourceLocation(SaoMod.MOD_ID, "fairy_forest"));
    private static final ResourceKey<Structure> FAIRY_VILLAGE = ResourceKey.create(
            Registries.STRUCTURE, new ResourceLocation(SaoMod.MOD_ID, "fairy_village"));
    private static final ResourceKey<Structure> GLOCKEN = ResourceKey.create(
            Registries.STRUCTURE, new ResourceLocation(SaoMod.MOD_ID, "glocken"));

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("saomod")
                .requires(source -> source.getEntity() instanceof ServerPlayer p
                        && p.isCreative())
                .executes(DebugCommands::help)
                .then(Commands.literal("tp")
                        .executes(DebugCommands::help)
                        .then(Commands.literal("fairy_forest")
                                .executes(ctx -> tpBiome(ctx)))
                        .then(Commands.literal("forest")
                                .executes(ctx -> tpBiome(ctx)))
                        .then(Commands.literal("fairy_village")
                                .executes(ctx -> tpVillage(ctx)))
                        .then(Commands.literal("village")
                                .executes(ctx -> tpVillage(ctx)))
                        .then(Commands.literal("glocken")
                                .executes(ctx -> tpStructure(ctx, GLOCKEN, "総督府")))
                        .then(Commands.literal("soutokufu")
                                .executes(ctx -> tpStructure(ctx, GLOCKEN, "総督府")))
                        // fix380: 世界樹ダンジョン入口（設置済みの時）
                        .then(Commands.literal("world_tree")
                                .executes(ctx -> tpWorldTree(ctx)))
                        .then(Commands.literal("sekaiki")
                                .executes(ctx -> tpWorldTree(ctx)))
                        .then(Commands.literal("aincrad")
                                .executes(ctx -> tpAincrad(ctx, 1))
                                .then(Commands.argument("floor",
                                                IntegerArgumentType.integer(1, 100))
                                        .executes(ctx -> tpAincrad(ctx,
                                                IntegerArgumentType.getInteger(ctx, "floor"))))))
                // fix235: /saomod incarnation -- 心意 gauge to 100%
                // (tier 3) for test play (creative only, as above).
                .then(Commands.literal("incarnation")
                        .executes(DebugCommands::incarnation))
                // fix194: /saomod to aincrad 1-100 (creative only,
                // ignores gate unlocks; same destination as tp).
                .then(Commands.literal("to")
                        .executes(DebugCommands::help)
                        // fix508: /saomod to ggo (GGO dimension,
                        // Soutokufu + city + desert structures)
                        .then(Commands.literal("ggo")
                                .executes(ctx -> tpGgo(ctx)))
                        // fix511: /saomod to alo (Alfheim
                        // dimension, arrival plaza)
                        .then(Commands.literal("alo")
                                .executes(ctx -> tpAlo(ctx)))
                        // fix512: /saomod to underworld (creative
                        // entry bypassing medicuboid deposit rules
                        // is NOT done here; this uses UwManager
                        // with the current position as medicuboid)
                        .then(Commands.literal("underworld")
                                .executes(ctx -> tpUw(ctx)))
                        .then(Commands.literal("uw_finalbattle")
                                .executes(ctx -> uwFinal(ctx)))
                        .then(Commands.literal("aincrad")
                                .executes(ctx -> tpAincrad(ctx, 1))
                                .then(Commands.argument("floor",
                                                IntegerArgumentType.integer(1, 100))
                                        .executes(ctx -> tpAincrad(ctx,
                                                IntegerArgumentType.getInteger(ctx, "floor")))))));
    }

    private static int help(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSuccess(() -> Component.literal(
                "デバッグ: /saomod to aincrad [1-100]（アインクラッド全層） / to alo（アルヴヘイム） / to ggo（GGO） / tp fairy_forest（妖精の森） / glocken（総督府） / "
                        + "/saomod tp fairy_village（妖精の村） / tp world_tree（世界樹） / incarnation（心意100%）"), false);
        return 1;
    }

    private static int incarnation(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        com.example.saomod.ability.AbilityManager.debugMaxIncarnation(
                ctx.getSource().getPlayerOrException());
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> ctx, String message) {
        ctx.getSource().sendFailure(Component.literal(message));
        return 0;
    }

    private static int tpAlo(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        return com.example.saomod.alo.AloDimension.teleport(player)
                ? 1 : 0;
    }

    private static int tpUw(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (com.example.saomod.underworld.UwDimension
                .isUw(player.level())) {
            return com.example.saomod.underworld.UwManager
                    .exit(player, false) ? 1 : 0;
        }
        return com.example.saomod.underworld.UwManager
                .enter(player, player.blockPosition()) ? 1 : 0;
    }

    private static int uwFinal(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        com.example.saomod.underworld.UwManager.finalBattle(
                ctx.getSource().getPlayerOrException());
        return 1;
    }

    private static int tpGgo(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        return com.example.saomod.ggo.GgoDimension.teleport(player)
                ? 1 : 0;
    }

    private static int tpAincrad(CommandContext<CommandSourceStack> ctx, int floor)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        return com.example.saomod.aincrad.Aincrad.teleportToFloor(player, floor) ? 1 : 0;
    }

    private static int tpBiome(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel overworld = player.server.overworld();
        // Same search parameters as vanilla /locate biome.
        Pair<BlockPos, Holder<Biome>> found = overworld.findClosestBiome3d(
                holder -> holder.is(FAIRY_FOREST), player.blockPosition(),
                6400, 32, 64);
        if (found == null) {
            return fail(ctx, "妖精の森が見つからない（半径6400以内にない）");
        }
        return teleport(ctx, player, overworld, found.getFirst(), "妖精の森");
    }

    private static int tpWorldTree(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel overworld = player.server.overworld();
        BlockPos entrance = com.example.saomod.worldtree.WorldTree
                .entrancePos(overworld);
        if (entrance == null) {
            return fail(ctx, "世界樹はまだ設置されていない（妖精の森に入ると設置される）");
        }
        player.teleportTo(overworld, entrance.getX() + 0.5,
                entrance.getY(), entrance.getZ() + 0.5,
                180.0F, 0.0F);
        ctx.getSource().sendSuccess(() -> Component.literal(
                "世界樹へテレポート: " + entrance.getX() + ", "
                        + entrance.getY() + ", " + entrance.getZ()),
                false);
        return 1;
    }

    private static int tpVillage(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        return tpStructure(ctx, FAIRY_VILLAGE, "妖精の村");
    }

    private static int tpStructure(CommandContext<CommandSourceStack> ctx,
                                   ResourceKey<Structure> key, String label)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel overworld = player.server.overworld();
        Registry<Structure> structures =
                overworld.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Holder<Structure> holder = structures.getHolder(key).orElse(null);
        if (holder == null) {
            return fail(ctx, label + "の構造が登録されていない");
        }
        // Same search radius (chunks) as vanilla /locate structure.
        Pair<BlockPos, Holder<Structure>> found = overworld.getChunkSource()
                .getGenerator().findNearestMapStructure(overworld,
                        HolderSet.direct(holder), player.blockPosition(), 100, false);
        if (found == null) {
            return fail(ctx, label + "が見つからない（半径100チャンク以内にない）");
        }
        return teleport(ctx, player, overworld, found.getFirst(), label);
    }

    private static int teleport(CommandContext<CommandSourceStack> ctx,
                                ServerPlayer player, ServerLevel level,
                                BlockPos pos, String label) {
        BlockPos dest = findSurface(level, pos);
        int x = dest.getX();
        int y = dest.getY();
        int z = dest.getZ();
        player.teleportTo(level, x + 0.5, y, z + 0.5,
                player.getYRot(), player.getXRot());
        ctx.getSource().sendSuccess(() -> Component.literal(
                label + "へテレポート: " + x + ", " + y + ", " + z), false);
        return 1;
    }

    /**
     * fix167: the located biome/structure is usually in a chunk that has
     * not been generated yet. Reading the heightmap of such a chunk
     * returns the minimum build height (-64 in the overworld), which
     * teleported the player under the bedrock. Force-generate the chunk
     * first, then validate the landing column, searching nearby columns
     * if the first one has no safe surface. Never returns a position at
     * or below the minimum build height.
     */
    private static BlockPos findSurface(ServerLevel level, BlockPos pos) {
        BlockPos fallback = null;
        for (int r = 0; r <= 16; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    int x = pos.getX() + dx;
                    int z = pos.getZ() + dz;
                    // Generate/load the chunk so its heightmap exists.
                    level.getChunk(x >> 4, z >> 4, ChunkStatus.FULL, true);
                    int y = level.getHeight(
                            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    if (y <= level.getMinBuildHeight() + 1) {
                        continue;
                    }
                    if (isSafeLanding(level, x, y, z)) {
                        return new BlockPos(x, y, z);
                    }
                    // Keep the first above-water/air position as a last
                    // resort (e.g. ocean surface) instead of bedrock.
                    if (fallback == null) {
                        fallback = new BlockPos(x, y, z);
                    }
                    // The heightmap top may be a log or similar; scan
                    // down a little for a proper surface in this column.
                    for (int sy = y - 1; sy > level.getMinBuildHeight() + 1
                            && sy >= y - 32; sy--) {
                        if (isSafeLanding(level, x, sy, z)) {
                            return new BlockPos(x, sy, z);
                        }
                    }
                }
            }
            // A valid column is normally found in the first ring; only
            // widen the search (generating more chunks) when needed.
            if (fallback != null && r >= 2) {
                return fallback;
            }
        }
        if (fallback != null) {
            return fallback;
        }
        // Should not happen for surface biomes/structures. Drop the
        // (creative) player above sea level rather than under bedrock.
        int y = Math.max(level.getSeaLevel() + 20,
                level.getMinBuildHeight() + 2);
        return new BlockPos(pos.getX(), y, pos.getZ());
    }

    private static boolean isSafeLanding(ServerLevel level, int x, int y, int z) {
        if (y <= level.getMinBuildHeight() + 1
                || y + 1 >= level.getMaxBuildHeight()) {
            return false;
        }
        BlockState below = level.getBlockState(new BlockPos(x, y - 1, z));
        if (below.isAir() || !below.getFluidState().isEmpty()
                || below.is(BlockTags.LEAVES) || below.is(BlockTags.LOGS)
                || below.getCollisionShape(level, new BlockPos(x, y - 1, z))
                        .isEmpty()) {
            return false;
        }
        BlockState feet = level.getBlockState(new BlockPos(x, y, z));
        BlockState head = level.getBlockState(new BlockPos(x, y + 1, z));
        return feet.getCollisionShape(level, new BlockPos(x, y, z)).isEmpty()
                && head.getCollisionShape(level, new BlockPos(x, y + 1, z))
                        .isEmpty();
    }
}
