package com.example.saomod.network;

import com.example.saomod.SaoMod;
import com.example.saomod.ability.AbilityManager;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * SimpleChannel for client -> server ability input.
 * All ability logic runs server-side; the client only reports the key press.
 */
public class ModNetwork {
    private static final String PROTOCOL_VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(SaoMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals);

    private static int nextId = 0;

    public static void register() {
        CHANNEL.registerMessage(nextId++, AbilityKeyPacket.class,
                AbilityKeyPacket::encode, AbilityKeyPacket::decode, AbilityKeyPacket::handle);
    }

    /** Sent when the player presses the ability key (default X = 記憶解放術
     *  and the 雙翼刃 / throwing exceptions). No payload. Charge-release
     *  abilities need no packet: item use/release is vanilla-synced. */
    public static class AbilityKeyPacket {
        public AbilityKeyPacket() {}

        public static void encode(AbilityKeyPacket packet, FriendlyByteBuf buf) {}

        public static AbilityKeyPacket decode(FriendlyByteBuf buf) {
            return new AbilityKeyPacket();
        }

        public static void handle(AbilityKeyPacket packet, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    AbilityManager.handleAbilityKey(player);
                }
            });
            ctx.setPacketHandled(true);
        }
    }
}
