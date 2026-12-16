package com.example.saomod.magic;

import com.example.saomod.SaoMod;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * /alomagic debug and status commands.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class AloMagicCommands {

    private AloMagicCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("alomagic")
                .then(Commands.literal("info").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    StringBuilder sb = new StringBuilder("§6[ALO魔法] §fMP: ")
                            .append(AloMagicManager.mpOf(p)).append("/")
                            .append(AloMagicManager.maxMp(p)).append(" | 熟練度: ");
                    for (AloElement el : AloElement.values()) {
                        sb.append(el.displayName).append(AloMagicManager.masteryOf(p, el)).append(" ");
                    }
                    p.sendSystemMessage(Component.literal(sb.toString()));
                    return 1;
                }))
                .then(Commands.literal("fullmp")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            AloMagicManager.setMp(p, AloMagicManager.maxMp(p));
                            AloMagicManager.sync(p);
                            p.sendSystemMessage(Component.literal("§6[ALO魔法] §fMPを全回復した"));
                            return 1;
                        }))
                .then(Commands.literal("mastery")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("value", IntegerArgumentType.integer(0, 200))
                                .executes(ctx -> {
                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                    int v = IntegerArgumentType.getInteger(ctx, "value");
                                    for (AloElement el : AloElement.values()) {
                                        AloMagicManager.addMastery(p, el, v);
                                    }
                                    AloMagicManager.setMp(p, AloMagicManager.maxMp(p));
                                    AloMagicManager.sync(p);
                                    p.sendSystemMessage(Component.literal(
                                            "§6[ALO魔法] §f全属性熟練度 +" + v + " / 最大MP " + AloMagicManager.maxMp(p)));
                                    return 1;
                                }))));
    }
}
