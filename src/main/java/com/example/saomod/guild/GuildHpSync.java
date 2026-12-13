package com.example.saomod.guild;

import com.example.saomod.SaoMod;
import com.example.saomod.network.ModNetwork;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * fix187: syncs online guild members' HP to each member for the
 * top-left HP gauge (HpHud), so members outside entity-tracking
 * range still show. Checked every 10 ticks; a packet is only sent
 * when the roster / HP actually changed.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class GuildHpSync {

    private static final Map<UUID, String> LAST_SENT = new HashMap<>();
    private static int tick;

    private GuildHpSync() {
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ++tick % 10 != 0) {
            return;
        }
        MinecraftServer server = event.getServer();
        GuildData data = GuildData.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            String guild = data.guildOf(player.getUUID());
            List<String> names = new ArrayList<>();
            List<Float> health = new ArrayList<>();
            List<Float> maxHealth = new ArrayList<>();
            List<Integer> levels = new ArrayList<>();
            if (guild != null) {
                for (UUID memberId : data.members(guild)) {
                    if (memberId.equals(player.getUUID())) {
                        continue;
                    }
                    ServerPlayer member = server.getPlayerList()
                            .getPlayer(memberId);
                    if (member == null) {
                        continue; // offline members are not listed
                    }
                    names.add(member.getGameProfile().getName());
                    health.add(member.getHealth());
                    maxHealth.add(member.getMaxHealth());
                    levels.add(member.experienceLevel);
                }
            }
            String signature = names + "|" + health + "|" + maxHealth
                    + "|" + levels;
            if (signature.equals(LAST_SENT.get(player.getUUID()))) {
                continue;
            }
            LAST_SENT.put(player.getUUID(), signature);
            float[] hp = new float[health.size()];
            float[] max = new float[maxHealth.size()];
            int[] lv = new int[levels.size()];
            for (int i = 0; i < hp.length; i++) {
                hp[i] = health.get(i);
                max[i] = maxHealth.get(i);
                lv[i] = levels.get(i);
            }
            ModNetwork.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> player),
                    new ModNetwork.GuildHpPacket(
                            names.toArray(new String[0]), hp, max, lv));
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_SENT.remove(event.getEntity().getUUID());
    }
}
