package com.example.saomod;

import com.mojang.brigadier.CommandDispatcher;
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
import net.minecraft.world.level.biome.Biome;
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
                                .executes(ctx -> tpVillage(ctx)))));
    }

    private static int help(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSuccess(() -> Component.literal(
                "デバッグ: /saomod tp fairy_forest（妖精の森） / "
                        + "/saomod tp fairy_village（妖精の村）"), false);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> ctx, String message) {
        ctx.getSource().sendFailure(Component.literal(message));
        return 0;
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

    private static int tpVillage(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel overworld = player.server.overworld();
        Registry<Structure> structures =
                overworld.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Holder<Structure> holder = structures.getHolder(FAIRY_VILLAGE).orElse(null);
        if (holder == null) {
            return fail(ctx, "妖精の村の構造が登録されていない");
        }
        // Same search radius (chunks) as vanilla /locate structure.
        Pair<BlockPos, Holder<Structure>> found = overworld.getChunkSource()
                .getGenerator().findNearestMapStructure(overworld,
                        HolderSet.direct(holder), player.blockPosition(), 100, false);
        if (found == null) {
            return fail(ctx, "妖精の村が見つからない（半径100チャンク以内にない）");
        }
        return teleport(ctx, player, overworld, found.getFirst(), "妖精の村");
    }

    private static int teleport(CommandContext<CommandSourceStack> ctx,
                                ServerPlayer player, ServerLevel level,
                                BlockPos pos, String label) {
        int x = pos.getX();
        int z = pos.getZ();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        player.teleportTo(level, x + 0.5, y, z + 0.5,
                player.getYRot(), player.getXRot());
        ctx.getSource().sendSuccess(() -> Component.literal(
                label + "へテレポート: " + x + ", " + y + ", " + z), false);
        return 1;
    }
}
