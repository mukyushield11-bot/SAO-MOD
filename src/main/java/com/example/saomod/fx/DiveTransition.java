package com.example.saomod.fx;

import com.example.saomod.SaoMod;
import com.example.saomod.network.ModNetwork;
import com.example.saomod.underworld.UwDimension;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * fix521: dimension-change screen transition (user order
 * 2026-12-17, reference GIF: colourful wedges radiating from
 * the centre on white, SAO dive style). Applies to every
 * dimension switch EXCEPT the Underworld -- going to UW and
 * coming back from UW get no transition.
 *
 * <p>Hooked on EntityTravelToDimensionEvent, which fires just
 * before the travel, so one place covers the debug command,
 * ナーヴギア, アミュスフィア, メディキュボイド, transfer
 * gates and vanilla portals alike. Same-dimension teleports
 * (Aincrad floor to floor) do not fire it and get no effect.
 * The packet is queued ahead of the respawn packet, so the
 * client white-out starts before the loading screen.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class DiveTransition {

    private DiveTransition() {
    }

    @SubscribeEvent
    public static void onTravel(EntityTravelToDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ResourceKey<Level> from = player.level().dimension();
        ResourceKey<Level> to = event.getDimension();
        if (from.equals(to)
                || UwDimension.DIMENSION.equals(from)
                || UwDimension.DIMENSION.equals(to)) {
            return;
        }
        ModNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new ModNetwork.DiveTransitionPacket());
    }
}
