package com.example.saomod.magic;

import com.example.saomod.SaoMod;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Dedicated SimpleChannel for the ALO rune-picking magic system.
 * Does not modify ModNetwork's existing packet IDs or protocol version.
 */
public final class AloMagicNetwork {

    private static final String PROTOCOL = "3-alorune2";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(SaoMod.MOD_ID, "alo_magic"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals);

    private static int nextId = 0;

    private AloMagicNetwork() {}

    public static void register() {
        CHANNEL.registerMessage(nextId++, SyncPacket.class,
                SyncPacket::encode, SyncPacket::decode, SyncPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, RingUpdatePacket.class,
                RingUpdatePacket::encode, RingUpdatePacket::decode,
                RingUpdatePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, ChantBroadcastPacket.class,
                ChantBroadcastPacket::encode, ChantBroadcastPacket::decode,
                ChantBroadcastPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, StartCastPacket.class,
                StartCastPacket::encode, StartCastPacket::decode,
                StartCastPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, CancelCastPacket.class,
                CancelCastPacket::encode, CancelCastPacket::decode,
                CancelCastPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, SwingPacket.class,
                SwingPacket::encode, SwingPacket::decode,
                SwingPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    /** fix504: packet lengths are clamped at both ends; a negative
     *  length from a malformed packet must not throw in decode. */
    static int clampLen(int len, int max) {
        return Math.max(0, Math.min(len, max));
    }

    /** Server -> Client: MP, maxMp, 8 masteries, world-gate state. */
    public record SyncPacket(int mp, int maxMp, int[] mastery, boolean magicAllowed) {
        static void encode(SyncPacket p, FriendlyByteBuf buf) {
            buf.writeVarInt(p.mp);
            buf.writeVarInt(p.maxMp);
            buf.writeBoolean(p.magicAllowed);
            buf.writeVarInt(p.mastery.length);
            for (int m : p.mastery) {
                buf.writeVarInt(m);
            }
        }

        static SyncPacket decode(FriendlyByteBuf buf) {
            int mp = buf.readVarInt();
            int maxMp = buf.readVarInt();
            boolean allowed = buf.readBoolean();
            int len = clampLen(buf.readVarInt(), AloElement.values().length);
            int[] mastery = new int[AloElement.values().length];
            for (int i = 0; i < len; i++) {
                mastery[i] = buf.readVarInt();
            }
            return new SyncPacket(mp, maxMp, mastery, allowed);
        }

        static void handle(SyncPacket p, Supplier<NetworkEvent.Context> sup) {
            NetworkEvent.Context ctx = sup.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT, () -> () -> AloMagicClient.applySync(p)));
            ctx.setPacketHandled(true);
        }
    }

    /** Client -> Server: player opened/closed the floating golden ring or picked vermilion runes. */
    public record RingUpdatePacket(boolean ringOpen, int[] fixedRunes) {
        static void encode(RingUpdatePacket p, FriendlyByteBuf buf) {
            buf.writeBoolean(p.ringOpen);
            int len = Math.min(p.fixedRunes.length, AloMagicManager.MAX_RUNES);
            buf.writeVarInt(len);
            for (int i = 0; i < len; i++) {
                buf.writeByte(p.fixedRunes[i]);
            }
        }

        static RingUpdatePacket decode(FriendlyByteBuf buf) {
            boolean open = buf.readBoolean();
            int len = clampLen(buf.readVarInt(), AloMagicManager.MAX_RUNES);
            int[] runes = new int[len];
            for (int i = 0; i < len; i++) {
                runes[i] = buf.readByte();
            }
            return new RingUpdatePacket(open, runes);
        }

        static void handle(RingUpdatePacket p, Supplier<NetworkEvent.Context> sup) {
            NetworkEvent.Context ctx = sup.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    AloMagicManager.updateRingPreview(player, p.ringOpen, p.fixedRunes);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /**
     * Server -> All tracking clients: syncs the caster's floating golden ring,
     * vermilion fixed runes (0..10), and active chant countdown ticks.
     */
    public record ChantBroadcastPacket(UUID playerId, boolean ringOpen, boolean casting,
                                       int chantTicksTotal, int chantTicksElapsed,
                                       int[] fixedRunes) {
        static void encode(ChantBroadcastPacket p, FriendlyByteBuf buf) {
            buf.writeUUID(p.playerId);
            buf.writeBoolean(p.ringOpen);
            buf.writeBoolean(p.casting);
            buf.writeVarInt(p.chantTicksTotal);
            buf.writeVarInt(p.chantTicksElapsed);
            int len = Math.min(p.fixedRunes.length, AloMagicManager.MAX_RUNES);
            buf.writeVarInt(len);
            for (int i = 0; i < len; i++) {
                buf.writeByte(p.fixedRunes[i]);
            }
        }

        static ChantBroadcastPacket decode(FriendlyByteBuf buf) {
            UUID id = buf.readUUID();
            boolean open = buf.readBoolean();
            boolean casting = buf.readBoolean();
            int total = buf.readVarInt();
            int elapsed = buf.readVarInt();
            int len = clampLen(buf.readVarInt(), AloMagicManager.MAX_RUNES);
            int[] runes = new int[len];
            for (int i = 0; i < len; i++) {
                runes[i] = buf.readByte();
            }
            return new ChantBroadcastPacket(id, open, casting, total, elapsed, runes);
        }

        static void handle(ChantBroadcastPacket p, Supplier<NetworkEvent.Context> sup) {
            NetworkEvent.Context ctx = sup.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT, () -> () -> AloMagicClient.applyBroadcast(p)));
            ctx.setPacketHandled(true);
        }
    }

    /** Client -> Server: commit the 1..10 vermilion runes and start chanting to cast. */
    public record StartCastPacket(int[] fixedRunes) {
        static void encode(StartCastPacket p, FriendlyByteBuf buf) {
            int len = Math.min(p.fixedRunes.length, AloMagicManager.MAX_RUNES);
            buf.writeVarInt(len);
            for (int i = 0; i < len; i++) {
                buf.writeByte(p.fixedRunes[i]);
            }
        }

        static StartCastPacket decode(FriendlyByteBuf buf) {
            int len = clampLen(buf.readVarInt(), AloMagicManager.MAX_RUNES);
            int[] runes = new int[len];
            for (int i = 0; i < len; i++) {
                runes[i] = buf.readByte();
            }
            return new StartCastPacket(runes);
        }

        static void handle(StartCastPacket p, Supplier<NetworkEvent.Context> sup) {
            NetworkEvent.Context ctx = sup.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    AloMagicManager.startChanting(player, p.fixedRunes);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** Client -> Server: right-click cancel while picking or chanting. */
    public record CancelCastPacket() {
        static void encode(CancelCastPacket p, FriendlyByteBuf buf) {}

        static CancelCastPacket decode(FriendlyByteBuf buf) {
            return new CancelCastPacket();
        }

        static void handle(CancelCastPacket p, Supplier<NetworkEvent.Context> sup) {
            NetworkEvent.Context ctx = sup.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    AloMagicManager.cancelAll(player, true);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** Client -> Server: plain swing, for Spell Blast interception
     *  of homing projectiles / Searcher familiars. No payload; the
     *  server computes the swing centre from the player. */
    public record SwingPacket() {
        static void encode(SwingPacket p, FriendlyByteBuf buf) {}

        static SwingPacket decode(FriendlyByteBuf buf) {
            return new SwingPacket();
        }

        static void handle(SwingPacket p, Supplier<NetworkEvent.Context> sup) {
            NetworkEvent.Context ctx = sup.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    net.minecraft.world.phys.Vec3 centre =
                            player.getEyePosition().add(
                                    player.getLookAngle().scale(2.2));
                    AloCanonSpells.trySpellBlast(player, centre, 2.6);
                }
            });
            ctx.setPacketHandled(true);
        }
    }
}
