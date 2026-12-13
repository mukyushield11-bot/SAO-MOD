package com.example.saomod.guild;

import com.example.saomod.SaoMod;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix132: /guild commands -- the minimal UI for the guild system.
 *   /guild create &lt;名前&gt;   create (you become leader)
 *   /guild invite &lt;player&gt; leader invites an online player
 *   /guild accept            accept a pending invite
 *   /guild leave             leave (leader passes leadership on)
 *   /guild kick &lt;player&gt;   leader removes a member
 *   /guild disband           leader disbands
 *   /guild info [名前]       show members
 *   /guild list              list all guilds
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class GuildCommands {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("guild")
                .then(Commands.literal("create")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .executes(ctx -> create(ctx,
                                        StringArgumentType.getString(ctx, "name")))))
                .then(Commands.literal("invite")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(GuildCommands::invite)))
                .then(Commands.literal("accept").executes(GuildCommands::accept))
                .then(Commands.literal("leave").executes(GuildCommands::leave))
                .then(Commands.literal("kick")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(GuildCommands::kick)))
                .then(Commands.literal("disband").executes(GuildCommands::disband))
                .then(Commands.literal("info")
                        .executes(ctx -> info(ctx, null))
                        .then(Commands.argument("name", StringArgumentType.word())
                                .executes(ctx -> info(ctx,
                                        StringArgumentType.getString(ctx, "name")))))
                .then(Commands.literal("list").executes(GuildCommands::list)));
    }

    private static GuildData data(CommandContext<CommandSourceStack> ctx) {
        return GuildData.get(ctx.getSource().getServer());
    }

    private static ServerPlayer player(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        return ctx.getSource().getPlayerOrException();
    }

    private static int fail(CommandContext<CommandSourceStack> ctx, String message) {
        ctx.getSource().sendFailure(Component.literal(message));
        return 0;
    }

    private static int ok(CommandContext<CommandSourceStack> ctx, String message) {
        ctx.getSource().sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    private static String nameOf(CommandContext<CommandSourceStack> ctx, UUID uuid) {
        ServerPlayer online = ctx.getSource().getServer()
                .getPlayerList().getPlayer(uuid);
        if (online != null) {
            return online.getGameProfile().getName();
        }
        return ctx.getSource().getServer().getProfileCache()
                .get(uuid).map(p -> p.getName()).orElse(uuid.toString().substring(0, 8));
    }

    private static int create(CommandContext<CommandSourceStack> ctx, String name)
            throws CommandSyntaxException {
        String error = data(ctx).create(name, player(ctx).getUUID());
        if (error != null) {
            return fail(ctx, error);
        }
        return ok(ctx, "ギルド「" + name + "」を作成しました。"
                + "フラグ・オブ・バラーを設置するとメンバーにバフが届きます");
    }

    private static int invite(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer self = player(ctx);
        GuildData data = data(ctx);
        String guild = data.guildOf(self.getUUID());
        if (guild == null) {
            return fail(ctx, "ギルドに所属していません（/guild create <名前>）");
        }
        if (!data.isLeader(guild, self.getUUID())) {
            return fail(ctx, "招待できるのはリーダーのみです");
        }
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        String error = data.invite(guild, target.getUUID());
        if (error != null) {
            return fail(ctx, error);
        }
        target.sendSystemMessage(Component.literal(
                "ギルド「" + guild + "」に招待されました。/guild accept で加入"));
        return ok(ctx, target.getGameProfile().getName() + " を招待しました");
    }

    private static int accept(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer self = player(ctx);
        String guild = data(ctx).accept(self.getUUID());
        if (guild == null) {
            return fail(ctx, "招待がありません（既に所属している場合も含む）");
        }
        return ok(ctx, "ギルド「" + guild + "」に加入しました");
    }

    private static int leave(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer self = player(ctx);
        GuildData data = data(ctx);
        boolean wasLeader = data.isLeader(data.guildOf(self.getUUID()), self.getUUID());
        String guild = data.leave(self.getUUID());
        if (guild == null) {
            return fail(ctx, "ギルドに所属していません");
        }
        if (wasLeader && data.exists(guild)) {
            return ok(ctx, "ギルド「" + guild + "」を脱退しました（リーダーは "
                    + nameOf(ctx, data.leader(guild)) + " に交代）");
        }
        return ok(ctx, "ギルド「" + guild + "」を脱退しました"
                + (data.exists(guild) ? "" : "（メンバーがいないため解散）"));
    }

    private static int kick(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer self = player(ctx);
        GuildData data = data(ctx);
        String guild = data.guildOf(self.getUUID());
        if (guild == null || !data.isLeader(guild, self.getUUID())) {
            return fail(ctx, "キックできるのはリーダーのみです");
        }
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        String error = data.kick(guild, target.getUUID());
        if (error != null) {
            return fail(ctx, error);
        }
        target.sendSystemMessage(Component.literal(
                "ギルド「" + guild + "」から除名されました"));
        return ok(ctx, target.getGameProfile().getName() + " を除名しました");
    }

    private static int disband(CommandContext<CommandSourceStack> ctx)
            throws CommandSyntaxException {
        ServerPlayer self = player(ctx);
        GuildData data = data(ctx);
        String guild = data.guildOf(self.getUUID());
        if (guild == null || !data.isLeader(guild, self.getUUID())) {
            return fail(ctx, "解散できるのはリーダーのみです");
        }
        data.disband(guild);
        return ok(ctx, "ギルド「" + guild + "」を解散しました");
    }

    private static int info(CommandContext<CommandSourceStack> ctx, String name)
            throws CommandSyntaxException {
        GuildData data = data(ctx);
        String guild = name != null ? name : data.guildOf(player(ctx).getUUID());
        if (guild == null) {
            return fail(ctx, "ギルドに所属していません（/guild info <名前> で他ギルド表示）");
        }
        if (!data.exists(guild)) {
            return fail(ctx, "ギルド「" + guild + "」は存在しません");
        }
        StringBuilder sb = new StringBuilder("ギルド「" + guild + "」メンバー "
                + data.members(guild).size() + "人: ");
        boolean first = true;
        for (UUID member : data.members(guild)) {
            if (!first) {
                sb.append(", ");
            }
            first = false;
            sb.append(nameOf(ctx, member));
            if (data.isLeader(guild, member)) {
                sb.append("（リーダー）");
            }
        }
        return ok(ctx, sb.toString());
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        GuildData data = data(ctx);
        if (data.guildNames().isEmpty()) {
            return ok(ctx, "ギルドはまだありません（/guild create <名前>）");
        }
        StringBuilder sb = new StringBuilder("ギルド一覧: ");
        boolean first = true;
        for (String guild : data.guildNames()) {
            if (!first) {
                sb.append(", ");
            }
            first = false;
            sb.append(guild).append("（").append(data.members(guild).size()).append("人）");
        }
        return ok(ctx, sb.toString());
    }
}
