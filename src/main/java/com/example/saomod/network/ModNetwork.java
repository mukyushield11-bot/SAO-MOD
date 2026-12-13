package com.example.saomod.network;

import com.example.saomod.SaoMod;
import com.example.saomod.ability.AbilityManager;
import com.example.saomod.item.GunItem;
import com.example.saomod.item.SilvaryEternityItem;
import java.util.Optional;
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
 * SimpleChannel for client -> server ability input.
 * All ability logic runs server-side; the client only reports the key press.
 */
public class ModNetwork {
    // fix22: OpenStaciaPacket added; fix40: FormSwitchPacket added.
    // Bump so mismatched client/server versions are refused instead of
    // failing to decode.
    // fix41: 神器能力大変更 (same jar required on client and server).
    // fix88: ComboAttackPacket + ComboAnimPacket added (built-in
    // Better Combat-style combo combat).
    // fix112: LaserShotPacket added (laser beam only after firing).
    private static final String PROTOCOL_VERSION = "9-laser1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(SaoMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals);

    private static int nextId = 0;

    public static void register() {
        // fix12: restrict directions so a client cannot spoof the
        // server->client freeze visual (or vice versa).
        CHANNEL.registerMessage(nextId++, AbilityKeyPacket.class,
                AbilityKeyPacket::encode, AbilityKeyPacket::decode, AbilityKeyPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, FirePacket.class,
                FirePacket::encode, FirePacket::decode, FirePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, ReloadPacket.class,
                ReloadPacket::encode, ReloadPacket::decode, ReloadPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, DualAttackPacket.class,
                DualAttackPacket::encode, DualAttackPacket::decode,
                DualAttackPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, OpenStaciaPacket.class,
                OpenStaciaPacket::encode, OpenStaciaPacket::decode,
                OpenStaciaPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, FormSwitchPacket.class,
                FormSwitchPacket::encode, FormSwitchPacket::decode,
                FormSwitchPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, FrozenVisualPacket.class,
                FrozenVisualPacket::encode, FrozenVisualPacket::decode,
                FrozenVisualPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, ComboAttackPacket.class,
                ComboAttackPacket::encode, ComboAttackPacket::decode,
                ComboAttackPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, ComboAnimPacket.class,
                ComboAnimPacket::encode, ComboAnimPacket::decode,
                ComboAnimPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        com.example.saomod.fx.Arts.register(nextId++);
        CHANNEL.registerMessage(nextId++, LaserShotPacket.class,
                LaserShotPacket::encode, LaserShotPacket::decode,
                LaserShotPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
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

    /** Left-click hold while holding a gun (Flan's-style fire). Sent every
     *  client tick; server enforces interval/magazine/reload.
     *  fix21: carries the scope breath-hold state so the server can apply
     *  the steadier spread; GunItem validates it against ADS + scope. */
    public static class FirePacket {
        private final boolean breathHeld;

        public FirePacket(boolean breathHeld) {
            this.breathHeld = breathHeld;
        }

        public static void encode(FirePacket packet, FriendlyByteBuf buf) {
            buf.writeBoolean(packet.breathHeld);
        }

        public static FirePacket decode(FriendlyByteBuf buf) {
            return new FirePacket(buf.readBoolean());
        }

        public static void handle(FirePacket packet, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player == null) {
                    return;
                }
                if (player.getMainHandItem().getItem() instanceof GunItem gun) {
                    gun.tryFire(player, packet.breathHeld);
                } else {
                    // fix41: 天穿剣 武装中 left-click = instant light beam.
                    AbilityManager.handleHeavenBeam(player);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** R key: reload magazine of the held gun. */
    public static class ReloadPacket {
        public ReloadPacket() {}

        public static void encode(ReloadPacket packet, FriendlyByteBuf buf) {}

        public static ReloadPacket decode(FriendlyByteBuf buf) {
            return new ReloadPacket();
        }

        public static void handle(ReloadPacket packet, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null
                        && player.getMainHandItem().getItem() instanceof GunItem gun) {
                    gun.tryReload(player);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** Left-click entity attack while dual wielding （二刀流， fix13).
     *  Vanilla only attacks with the main hand, so the client cancels the
     *  vanilla attack and reports the target; the server validates both
     *  swords / reach / target and alternates main/off hand. Block
     *  breaking never sends this (client only intercepts entity hits). */
    public static class DualAttackPacket {
        private final int targetId;

        public DualAttackPacket(int targetId) {
            this.targetId = targetId;
        }

        public static void encode(DualAttackPacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.targetId);
        }

        public static DualAttackPacket decode(FriendlyByteBuf buf) {
            return new DualAttackPacket(buf.readVarInt());
        }

        public static void handle(DualAttackPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    AbilityManager.handleDualAttack(player, packet.targetId);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix22: open ステイシアの窓 (server creates the menu, loading the
     *  stored item from the player's persistent data). No payload. */
    public static class OpenStaciaPacket {
        public OpenStaciaPacket() {}

        public static void encode(OpenStaciaPacket packet, FriendlyByteBuf buf) {}

        public static OpenStaciaPacket decode(FriendlyByteBuf buf) {
            return new OpenStaciaPacket();
        }

        public static void handle(OpenStaciaPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null && player.isAlive()
                        && !(player.containerMenu
                                instanceof com.example.saomod.menu.StaciaMenu)) {
                    // Close any other menu first so its removed() runs
                    // before the stacia menu loads stored state.
                    player.closeContainer();
                    net.minecraftforge.network.NetworkHooks.openScreen(player,
                            new net.minecraft.world.SimpleMenuProvider(
                                    (windowId, inventory, p) ->
                                            new com.example.saomod.menu.StaciaMenu(
                                                    windowId, inventory, player),
                                    net.minecraft.network.chat.Component
                                            .translatable("screen.saomod.stacia")));
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** Server -> client: 青薔薇/赤薔薇 freeze visual on/off for one entity
     *  (ice encasing the feet/lower body). Re-sent periodically while the
     *  freeze lasts; the client entry expires on its own if refreshes stop
     *  (release / death / logout), so no stale ice can linger. */
    /** fix40: form key (default C) cycles シルヴァリー・エタニティ
     *  剣->刀->槍->鎌. No payload; server validates the held item. */
    public static class FormSwitchPacket {
        public FormSwitchPacket() {}

        public static void encode(FormSwitchPacket packet, FriendlyByteBuf buf) {}

        public static FormSwitchPacket decode(FriendlyByteBuf buf) {
            return new FormSwitchPacket();
        }

        public static void handle(FormSwitchPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    SilvaryEternityItem.cycleForm(player);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    public static class FrozenVisualPacket {
        private final int entityId;
        private final boolean frozen;

        public FrozenVisualPacket(int entityId, boolean frozen) {
            this.entityId = entityId;
            this.frozen = frozen;
        }

        public static void encode(FrozenVisualPacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.entityId);
            buf.writeBoolean(packet.frozen);
        }

        public static FrozenVisualPacket decode(FriendlyByteBuf buf) {
            return new FrozenVisualPacket(buf.readVarInt(), buf.readBoolean());
        }

        public static void handle(FrozenVisualPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.example.saomod.client.ClientSetup
                            .setFrozenVisual(packet.entityId, packet.frozen)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix112: server -> clients, one gun shot was actually fired;
     *  light the shooter's laser-sight beam for about a second
     *  (client/LaserSightRenderer). Sent only on a real shot, never
     *  for an empty-magazine click or a reload. */
    public static class LaserShotPacket {
        private final int entityId;

        public LaserShotPacket(int entityId) {
            this.entityId = entityId;
        }

        public static void encode(LaserShotPacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.entityId);
        }

        public static LaserShotPacket decode(FriendlyByteBuf buf) {
            return new LaserShotPacket(buf.readVarInt());
        }

        public static void handle(LaserShotPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.example.saomod.client.LaserSightRenderer
                            .onShot(packet.entityId)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix88: left-click / hold combo swing request (built-in Better
     *  Combat-style combat). No payload: the server derives weapon,
     *  hand, combo step and hit from its own state. */
    public static class ComboAttackPacket {
        public ComboAttackPacket() {}

        public static void encode(ComboAttackPacket packet, FriendlyByteBuf buf) {}

        public static ComboAttackPacket decode(FriendlyByteBuf buf) {
            return new ComboAttackPacket();
        }

        public static void handle(ComboAttackPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    com.example.saomod.ability.CombatManager
                            .handleComboAttack(player);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix88: server -> clients, one combo swing motion to render
     *  (first-person item arc + third-person arm/body pose). */
    public static class ComboAnimPacket {
        private final int entityId;
        private final boolean mainHand;
        private final int motionOrdinal;
        private final int durationTicks;

        public ComboAnimPacket(int entityId, boolean mainHand,
                               int motionOrdinal, int durationTicks) {
            this.entityId = entityId;
            this.mainHand = mainHand;
            this.motionOrdinal = motionOrdinal;
            this.durationTicks = durationTicks;
        }

        public static void encode(ComboAnimPacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.entityId);
            buf.writeBoolean(packet.mainHand);
            buf.writeVarInt(packet.motionOrdinal);
            buf.writeVarInt(packet.durationTicks);
        }

        public static ComboAnimPacket decode(FriendlyByteBuf buf) {
            return new ComboAnimPacket(buf.readVarInt(), buf.readBoolean(),
                    buf.readVarInt(), buf.readVarInt());
        }

        public static void handle(ComboAnimPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.example.saomod.client.CombatAnimations
                            .start(packet.entityId, packet.mainHand,
                                    packet.motionOrdinal,
                                    packet.durationTicks)));
            ctx.setPacketHandled(true);
        }
    }
}
