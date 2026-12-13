package com.example.saomod.race;

import com.example.saomod.SaoMod;
import com.example.saomod.network.ModNetwork;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * fix158: /race commands.
 *   /race            open the selection UI
 *   /race list       list races and traits
 *   /race info       show your current race
 *   /race select &lt;id|名前&gt;
 *   /race clear      back to unselected (UI reopens on next login)
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class RaceCommands {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("race")
                .executes(RaceCommands::open)
                .then(Commands.literal("list").executes(RaceCommands::list))
                .then(Commands.literal("info").executes(RaceCommands::info))
                .then(Commands.literal("clear").executes(RaceCommands::clear))
                .then(Commands.literal("select")
                        .then(Commands.argument("race", StringArgumentType.word())
                                .executes(ctx -> select(ctx,
                                        StringArgumentType.getString(ctx, "race"))))));
    }

    private static int fail(CommandContext<CommandSourceStack> ctx, String message) {
        ctx.getSource().sendFailure(Component.literal(message));
        return 0;
    }

    private static int ok(CommandContext<CommandSourceStack> ctx, String message) {
        ctx.getSource().sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    private static int open(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new ModNetwork.OpenRaceSelectPacket());
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        StringBuilder sb = new StringBuilder("妖精種族（妖精の森／村のユイに話しかけて選択＋羽、ジャンプ2回で飛行、G=種族スキル）:");
        for (FairyRace race : FairyRace.values()) {
            sb.append("\n").append(race.title).append(" ").append(race.displayName)
                    .append(" (").append(race.id).append("): ").append(race.trait);
            if (!race.selectable()) {
                sb.append(" ※転生先として保留");
            }
        }
        return ok(ctx, sb.toString());
    }

    private static int info(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        FairyRace race = RaceManager.raceOf(player);
        if (race == null) {
            return ok(ctx, "種族未選択（/race で選択）");
        }
        return ok(ctx, race.title + " " + race.displayName + ": " + race.trait
                + " / " + race.ability
                + " / 羽Lv." + RaceManager.wingLevel(player)
                + (RaceManager.wingsOn(player) ? "（ON）" : "（OFF）"));
    }

    private static int select(CommandContext<CommandSourceStack> ctx, String id)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        FairyRace race = FairyRace.byId(id);
        if (race == null) {
            return fail(ctx, "その種族はない（/race list）");
        }
        if (!RaceManager.canSelect(player)) {
            return fail(ctx, "ユイに話しかけてから種族を選んでね（妖精の森／妖精の村）");
        }
        String error = RaceManager.select(player, race);
        if (error != null) {
            return fail(ctx, error);
        }
        return ok(ctx, race.title + " " + race.displayName + " になった");
    }

    private static int clear(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        RaceManager.select(player, null);
        return ok(ctx, "種族を未選択に戻した（ユイに話しかけて再選択）");
    }
}
