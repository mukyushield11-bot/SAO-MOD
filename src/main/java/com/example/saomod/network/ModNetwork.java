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
    // fix142: LaserShotPacket removed (no red tracer / laser beam
    // when firing; only the ADS prediction line remains). Packet ids
    // after it shifted, so the protocol is bumped again.
    // fix138: combo packets removed with the built-in combo combat;
    // packet ids after them shifted, so the protocol is bumped and
    // every player needs the same jar.
    // fix137: SkillGlowPacket added (sword-skill blade glow).
    // fix151: IncarnationPacket added (心意 gauge HUD, top-left).
    // fix158: fairy race packets (select / ability / flight / sync / open UI).
    // fix165: ユイ NPC + wings -- FlightPacket removed (creative-style
    // flight), RaceSyncPacket carries wing ON/level, WingTogglePacket
    // added (ステイシアの窓 ON/OFF).
    // fix182: skill tree -- SkillSetPacket (ステイシアの窓 SKILL page)
    // + SkillSyncPacket (learned / sets / unique progress).
    // fix187: GuildHpPacket (guild members' HP for the top-left gauge).
    // fix188: OpenGgoPacket (inventory G tab / ステイシアの窓 GGO icon).
    // fix191: MotionSkillPacket (left-click sword skill in non-NORMAL
    // motions: sprint / air / sneak / fall). fix270: fall merged
    // into the air slot (空中・落下), so SkillSyncPacket's sets
    // array shrinks 5 -> 4; protocol bumped again.
    // fix194: OpenGateSelectPacket + GateTeleportPacket (transfer
    // gate floor-select screen).
    // fix201: proficiency categories (max 2000) + skill points --
    // SkillSyncPacket carries points/ranks, SkillPointPacket added.
    // fix210: skill buffs -- SkillBuffPacket (B key) added and
    // SkillSyncPacket carries buff selection/active/remaining/cooldown.
    // fix215: sword skills unlock manually (click in the SAO menu /
    // Stacia window) instead of automatically at proficiency --
    // SkillUnlockPacket added, no sword-skill acquisition log
    // (achievement log is unique skills only).
    // fix222: normal skills back to 10 per category (40 total) --
    // SkillSyncPacket rank array length changed.
    // fix227: crafting tree (14 slots, repair removed) and fix229:
    // gathering tree (23 slots) -- rank array length changed again.
    // fix230: combat is 10 types x 5 stages = 50 slots and
    // SkillPointPacket carries the target stage.
    // fix234: gathering trimmed to mining/lumber/fishing/master
    // (16 slots) and crafting to craft stages/smelting/enchanting/
    // smithing (8 slots) -- rank array length changed again.
    // fix246: StarburstSpinPacket was defined and sent (fix215) but
    // never registered, so SimpleChannel.send threw
    // IllegalArgumentException "Invalid message ...StarburstSpinPacket"
    // in the server tick loop at the 10th starburst hit (exit -1).
    // Registered at the end so existing packet ids do not shift;
    // protocol bumped so mismatched jars are refused up front.
    // fix269: GgoUnlockSyncPacket added (GGOカスタマイズ unlock
    // flag for the menu lock display); appended last.
    // fix283: OpenGateSelectPacket carries a creative flag (all
    // 100 floors listed, unvisited masked ？？？ + grey lock);
    // decode changed, so the protocol is bumped again.
    // fix298: StarburstSpinPacket carries a vertical flag (the
    // somersault into hit 4 vs the horizontal turn after hit 10);
    // decode changed, so the protocol is bumped again.
    // fix317: OpenGgoPacket carries a skillOnly flag (sword-skill
    // set moved into the Customize frame); decode changed.
    // fix348: OpenRobotShopPacket + RobotBuyPacket appended last
    // (お手伝いロボット card-wall weapon shop); protocol bumped.
    // fix358: RollPacket appended last (sprint + sneak roll);
    // protocol bumped.
    // fix433: SwitchPacket appended last (H key switch call);
    // protocol bumped.
    // fix474: MovementPacket + MovementVisualPacket appended
    // last (gun sliding / fixed crouch / prone / dual-pistol
    // big jump + blink); protocol bumped, same jar for all.
    // fix476: AdsPacket appended last (scope-as-attachment:
    // ADS toggle/hold stage report); protocol bumped.
    // fix477: Radius dedicated boss entities added (new entity
    // types + synced state); protocol bumped, same jar for all.
    // fix488: ShotgunPelletLinesPacket appended last (server ->
    // shooter, actual pellet end points for the six prediction
    // lines); protocol bumped, same jar for all.
    // fix490: ColSyncPacket + ColActionPacket +
    // OpenColExchangePacket appended last (コル balance sync,
    // wallet/exchange actions, exchange screen); protocol
    // bumped, same jar for all.
    // fix492: OpenShopFlagPacket + OpenShopPricePacket +
    // ShopActionPacket appended last (player shop flag range
    // setting / pricing / buying); protocol bumped.
    // fix493: BulletHolePacket appended last (bullet-hole
    // decals: add / remove / full sync, server -> dimension);
    // protocol bumped, same jar for all.
    // fix496: VehicleInputPacket + OpenVehicleRentalPacket +
    // VehicleRentalPacket appended last (GGO rental vehicles:
    // driver input, terminal screen, rent / return); protocol
    // bumped, same jar for all.
    // fix511: OpenDiveSelectPacket + DiveSelectPacket appended
    // last (アミュスフィア / メディキュボイド dive select);
    // protocol bumped, same jar for all.
    // fix521: DiveTransitionPacket appended last (dimension
    // change screen transition, UW excluded); protocol bumped.
    // fix528/529: new entity types gosilsa_bull_headed_tormentor
    // + hrimgar_frostfang_warlord (+ spawn eggs); one bump from
    // 51-illfang1, same jar for all.
    // fix531: Kodra entity types; 53-kodra1.
    // fix533: Kagachi/Gleam Eyes dedicated entities with synced
    // move state; protocol bumped, same jar for all.
    // fix534: Fatal Scythe dedicated entity; bumped again.
    // fix535: Dorzel the Chaos Drake (floor 91) + fire pillar /
    // hitbox part entity types; 56-dorzel1.
    // fix536: leopard entity types x8; 57-leopard1.
    // fix537: Nicholas / Sword Golem dedicated GeckoLib entities
    // with synced move state; 58-nicholas-golem1.
    // fix538: Taurus kings (asterios/nato/baran) + Abyssal Horror
    // dedicated entity + abyssal_shard + SBC Trommel Zwei, all
    // with synced move state; 59-taurus-abyss-trommel1.
    // fix539: Nerius dedicated entity with synced move state;
    // 60-nerius1.
    // fix540: Wythege dedicated entity with synced move state;
    // 61-wythege1.
    // fix541: SBC Trommel Zwei v04 model/pose swap;
    // 62-trommel04.
    // fix542: Fuscus dedicated entity + trap/lines child
    // entities with synced move/weak state; 63-fuscus1.
    // fix543: Irrational Cube dedicated entity + Sudoku door
    // packets + piece-pose sync; 64-cube1.
    // fix544: floor-7 Agiela (EmberWyrm-02) dedicated entity
    // with synced move state; 65-ember1.
    private static final String PROTOCOL_VERSION =
            "65-ember1";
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
        com.example.saomod.fx.Arts.register(nextId++);
        CHANNEL.registerMessage(nextId++, SkillGlowPacket.class,
                SkillGlowPacket::encode, SkillGlowPacket::decode,
                SkillGlowPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, IncarnationPacket.class,
                IncarnationPacket::encode, IncarnationPacket::decode,
                IncarnationPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, SelectRacePacket.class,
                SelectRacePacket::encode, SelectRacePacket::decode,
                SelectRacePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, RaceAbilityPacket.class,
                RaceAbilityPacket::encode, RaceAbilityPacket::decode,
                RaceAbilityPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, WingTogglePacket.class,
                WingTogglePacket::encode, WingTogglePacket::decode,
                WingTogglePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, RaceSyncPacket.class,
                RaceSyncPacket::encode, RaceSyncPacket::decode,
                RaceSyncPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, OpenRaceSelectPacket.class,
                OpenRaceSelectPacket::encode, OpenRaceSelectPacket::decode,
                OpenRaceSelectPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, SkillSetPacket.class,
                SkillSetPacket::encode, SkillSetPacket::decode,
                SkillSetPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, SkillSyncPacket.class,
                SkillSyncPacket::encode, SkillSyncPacket::decode,
                SkillSyncPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, GuildHpPacket.class,
                GuildHpPacket::encode, GuildHpPacket::decode,
                GuildHpPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, OpenGgoPacket.class,
                OpenGgoPacket::encode, OpenGgoPacket::decode,
                OpenGgoPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, MotionSkillPacket.class,
                MotionSkillPacket::encode, MotionSkillPacket::decode,
                MotionSkillPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, OpenGateSelectPacket.class,
                OpenGateSelectPacket::encode, OpenGateSelectPacket::decode,
                OpenGateSelectPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, SkillPointPacket.class,
                SkillPointPacket::encode, SkillPointPacket::decode,
                SkillPointPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, GateTeleportPacket.class,
                GateTeleportPacket::encode, GateTeleportPacket::decode,
                GateTeleportPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, SkillBuffPacket.class,
                SkillBuffPacket::encode, SkillBuffPacket::decode,
                SkillBuffPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, SkillUnlockPacket.class,
                SkillUnlockPacket::encode, SkillUnlockPacket::decode,
                SkillUnlockPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        // fix246: was missing since fix215 -- sending an unregistered
        // message crashed the server tick loop. Server -> clients
        // only (body-rotation visual); appended last so no existing
        // packet id shifts.
        CHANNEL.registerMessage(nextId++, StarburstSpinPacket.class,
                StarburstSpinPacket::encode, StarburstSpinPacket::decode,
                StarburstSpinPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        // fix269: GGOカスタマイズ unlock flag (server -> client).
        CHANNEL.registerMessage(nextId++, GgoUnlockSyncPacket.class,
                GgoUnlockSyncPacket::encode,
                GgoUnlockSyncPacket::decode,
                GgoUnlockSyncPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        // fix348: お手伝いロボット card-wall shop (open + buy).
        CHANNEL.registerMessage(nextId++, OpenRobotShopPacket.class,
                OpenRobotShopPacket::encode,
                OpenRobotShopPacket::decode,
                OpenRobotShopPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, RobotBuyPacket.class,
                RobotBuyPacket::encode,
                RobotBuyPacket::decode,
                RobotBuyPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        // fix358: sprint + sneak roll (client -> server).
        CHANNEL.registerMessage(nextId++, RollPacket.class,
                RollPacket::encode,
                RollPacket::decode,
                RollPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        // fix433: switch call (client -> server).
        CHANNEL.registerMessage(nextId++, SwitchPacket.class,
                SwitchPacket::encode,
                SwitchPacket::decode,
                SwitchPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        // fix474: gun movement (slide / stance / jump / blink).
        CHANNEL.registerMessage(nextId++, MovementPacket.class,
                MovementPacket::encode,
                MovementPacket::decode,
                MovementPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, MovementVisualPacket.class,
                MovementVisualPacket::encode,
                MovementVisualPacket::decode,
                MovementVisualPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        // fix476: ADS stage (scope-as-attachment toggle/hold).
        CHANNEL.registerMessage(nextId++, AdsPacket.class,
                AdsPacket::encode,
                AdsPacket::decode,
                AdsPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        // fix488: shotgun pellet prediction lines (server ->
        // shooter only).
        CHANNEL.registerMessage(nextId++,
                ShotgunPelletLinesPacket.class,
                ShotgunPelletLinesPacket::encode,
                ShotgunPelletLinesPacket::decode,
                ShotgunPelletLinesPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        // fix490: コル balance/history sync + gain popup delta.
        CHANNEL.registerMessage(nextId++, ColSyncPacket.class,
                ColSyncPacket::encode, ColSyncPacket::decode,
                ColSyncPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        // fix490: wallet / exchange actions (server re-validates
        // balance, target range and machine position).
        CHANNEL.registerMessage(nextId++, ColActionPacket.class,
                ColActionPacket::encode, ColActionPacket::decode,
                ColActionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        // fix490: open the 総督府・両替機 screen.
        CHANNEL.registerMessage(nextId++,
                OpenColExchangePacket.class,
                OpenColExchangePacket::encode,
                OpenColExchangePacket::decode,
                OpenColExchangePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        // fix492: open the shop-flag range screen (server ->
        // owner) and the price / buy screen.
        CHANNEL.registerMessage(nextId++,
                OpenShopFlagPacket.class,
                OpenShopFlagPacket::encode,
                OpenShopFlagPacket::decode,
                OpenShopFlagPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++,
                OpenShopPricePacket.class,
                OpenShopPricePacket::encode,
                OpenShopPricePacket::decode,
                OpenShopPricePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        // fix492: shop actions (confirm / cancel / set price /
        // buy), all re-validated server-side in ShopManager.
        CHANNEL.registerMessage(nextId++,
                ShopActionPacket.class,
                ShopActionPacket::encode,
                ShopActionPacket::decode,
                ShopActionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        // fix493: bullet-hole decals (server -> dimension /
        // joining player).
        CHANNEL.registerMessage(nextId++,
                BulletHolePacket.class,
                BulletHolePacket::encode,
                BulletHolePacket::decode,
                BulletHolePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        // fix496: GGO rental vehicles (driver input, terminal
        // screen open, rent / return action).
        CHANNEL.registerMessage(nextId++,
                VehicleInputPacket.class,
                VehicleInputPacket::encode,
                VehicleInputPacket::decode,
                VehicleInputPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++,
                OpenVehicleRentalPacket.class,
                OpenVehicleRentalPacket::encode,
                OpenVehicleRentalPacket::decode,
                OpenVehicleRentalPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++,
                VehicleRentalPacket.class,
                VehicleRentalPacket::encode,
                VehicleRentalPacket::decode,
                VehicleRentalPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        // fix511: dive select (アミュスフィア / メディキュボイド).
        CHANNEL.registerMessage(nextId++,
                OpenDiveSelectPacket.class,
                OpenDiveSelectPacket::encode,
                OpenDiveSelectPacket::decode,
                OpenDiveSelectPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++,
                DiveSelectPacket.class,
                DiveSelectPacket::encode,
                DiveSelectPacket::decode,
                DiveSelectPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        // fix512: Taboo Index violation white-face window.
        CHANNEL.registerMessage(nextId++,
                OpenTabooPacket.class,
                OpenTabooPacket::encode,
                OpenTabooPacket::decode,
                OpenTabooPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        // fix521: dimension-change transition (server -> the
        // travelling player, sent just before the travel).
        CHANNEL.registerMessage(nextId++,
                DiveTransitionPacket.class,
                DiveTransitionPacket::encode,
                DiveTransitionPacket::decode,
                DiveTransitionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        // fix543: Irrational Cube Sudoku door (server -> client
        // open/sync, client -> server actions) + piece poses.
        CHANNEL.registerMessage(nextId++,
                CubeDoorPacket.class,
                CubeDoorPacket::encode,
                CubeDoorPacket::decode,
                CubeDoorPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++,
                CubeDoorActionPacket.class,
                CubeDoorActionPacket::encode,
                CubeDoorActionPacket::decode,
                CubeDoorActionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++,
                CubeFramePacket.class,
                CubeFramePacket::encode,
                CubeFramePacket::decode,
                CubeFramePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    /** fix521: server -> client, start the dive transition
     *  overlay (client/DiveTransitionFx). No payload. Sent by
     *  fx.DiveTransition on EntityTravelToDimensionEvent for
     *  every dimension switch except to/from the Underworld. */
    public static class DiveTransitionPacket {
        public DiveTransitionPacket() {}

        public static void encode(DiveTransitionPacket packet,
                                  FriendlyByteBuf buf) {}

        public static DiveTransitionPacket decode(
                FriendlyByteBuf buf) {
            return new DiveTransitionPacket();
        }

        public static void handle(DiveTransitionPacket packet,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            // Client-only class via ClientPacketHandlers, same
            // pattern as OpenRaceSelectPacket (fix164).
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT,
                    () -> com.example.saomod.client
                            .ClientPacketHandlers
                            ::startDiveTransition));
            ctx.setPacketHandled(true);
        }
    }

    /** fix512: server -> client, open the Taboo white-face window. */
    public static class OpenTabooPacket {
        private final int count;
        public OpenTabooPacket(int count) { this.count = count; }
        public static void encode(OpenTabooPacket p, FriendlyByteBuf buf) {
            buf.writeVarInt(p.count);
        }
        public static OpenTabooPacket decode(FriendlyByteBuf buf) {
            return new OpenTabooPacket(buf.readVarInt());
        }
        public static void handle(OpenTabooPacket p,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT, () -> () -> net.minecraft.client
                            .Minecraft.getInstance()
                            .setScreen(new com.example.saomod.client
                                    .TabooScreen(p.count))));
            ctx.setPacketHandled(true);
        }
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

    /** fix191: left-click in a non-NORMAL motion （走り / 空中 /
     *  スニーク / 落下中） fires that motion's sword skill instead of
     *  the vanilla attack. Carries the client motion-slot ordinal;
     *  the server re-validates the motion before firing. */
    public static class MotionSkillPacket {
        private final int slotOrdinal;

        public MotionSkillPacket(int slotOrdinal) {
            this.slotOrdinal = slotOrdinal;
        }

        public static void encode(MotionSkillPacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.slotOrdinal);
        }

        public static MotionSkillPacket decode(FriendlyByteBuf buf) {
            return new MotionSkillPacket(buf.readVarInt());
        }

        public static void handle(MotionSkillPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    AbilityManager.handleMotionSkillLeftClick(
                            player, packet.slotOrdinal);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix476: ADS stage report. The client owns the
     *  toggle/hold setting (default toggle: press cycles
     *  hip -> min magnification -> max -> hip; hold: press jumps
     *  to max, release cancels) and sends the resulting stage
     *  (0 hip / 1 min / 2 max) on every change. The server
     *  re-validates gun / dual pistols / scoped sprint in
     *  GunItem.handleAdsStage, so a spoofed stage gains nothing. */
    public static class AdsPacket {
        private final int stage;

        public AdsPacket(int stage) {
            this.stage = stage;
        }

        public static void encode(AdsPacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.stage);
        }

        public static AdsPacket decode(FriendlyByteBuf buf) {
            return new AdsPacket(buf.readVarInt());
        }

        public static void handle(AdsPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    GunItem.handleAdsStage(player, packet.stage);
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
                if (player == null) {
                    return;
                }
                // fix329: 光剣 + offhand pistol reloads the pistol;
                // 二丁拳銃 reloads both (GunItem.tryReload).
                if (player.getMainHandItem().getItem() instanceof GunItem gun
                        && gun.gunClass() != GunItem.GunClass.LIGHTBLADE) {
                    gun.tryReload(player);
                } else if (GunItem.isLightbladePistol(player)
                        && player.getOffhandItem().getItem()
                                instanceof GunItem pistol) {
                    pistol.tryReload(player);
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
     *  stored item from the player's persistent data). No payload.
     *  fix445: the window no longer opens instantly -- the player
     *  first traces a glowing blue S in the air in front of them
     *  (fx.StaciaGesture, 0.8 s, visible to other players) and the
     *  menu opens when the stroke finishes. No protocol change. */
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
                    // fix504: the S-tracing gesture is UW-only.
                    // Elsewhere the window opens immediately (its
                    // functions move to each world's UI later).
                    if (com.example.saomod.world.WorldKind
                            .staciaVisible(player)) {
                        com.example.saomod.fx.StaciaGesture.begin(player,
                                () -> openStacia(player));
                    } else {
                        openStacia(player);
                    }
                }
            });
            ctx.setPacketHandled(true);
        }

        /** fix445: actually open the window (called by
         *  fx.StaciaGesture once the S stroke is finished). */
        private static void openStacia(ServerPlayer player) {
            if (!player.isAlive()
                    || player.containerMenu
                            instanceof com.example.saomod.menu.StaciaMenu) {
                return;
            }
            // fix182: fresh skill-tree state for the SKILL page.
            com.example.saomod.ability.SkillTree.sync(player);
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

    /** fix137: server -> clients, a sword skill / art just activated;
     *  light the blade in its own colour for the skill's duration
     *  (client/SwordGlowRenderer). handMask: 1 = main, 2 = off,
     *  3 = both (スターバーストストリーム / 雙翼刃). The charge
     *  pre-motion glow needs no packet (item use is synced). */
    public static class SkillGlowPacket {
        private final int entityId;
        private final int durationTicks;
        private final int handMask;

        public SkillGlowPacket(int entityId, int durationTicks,
                               int handMask) {
            this.entityId = entityId;
            this.durationTicks = durationTicks;
            this.handMask = handMask;
        }

        public static void encode(SkillGlowPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.entityId);
            buf.writeVarInt(packet.durationTicks);
            buf.writeVarInt(packet.handMask);
        }

        public static SkillGlowPacket decode(FriendlyByteBuf buf) {
            return new SkillGlowPacket(buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt());
        }

        public static void handle(SkillGlowPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.example.saomod.client.SwordGlowRenderer
                            .onSkillGlow(packet.entityId,
                                    packet.durationTicks,
                                    packet.handMask)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix215: server -> tracking clients + self, the user leaps
     *  into one full airborne rotation during
     *  スターバーストストリーム. fix298: vertical=false is the
     *  horizontal turn after hit 10 (before hit 11), vertical=true
     *  is the forward somersault into hit 4; both run 10 ticks
     *  (0.5 s). The client renders the body turn
     *  (SwordGlowRenderer). */
    public static class StarburstSpinPacket {
        private final int entityId;
        private final int durationTicks;
        private final boolean vertical;

        public StarburstSpinPacket(int entityId, int durationTicks,
                                   boolean vertical) {
            this.entityId = entityId;
            this.durationTicks = durationTicks;
            this.vertical = vertical;
        }

        public static void encode(StarburstSpinPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.entityId);
            buf.writeVarInt(packet.durationTicks);
            buf.writeBoolean(packet.vertical);
        }

        public static StarburstSpinPacket decode(FriendlyByteBuf buf) {
            return new StarburstSpinPacket(buf.readVarInt(),
                    buf.readVarInt(), buf.readBoolean());
        }

        public static void handle(StarburstSpinPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.example.saomod.client.SwordGlowRenderer
                            .onStarburstSpin(packet.entityId,
                                    packet.durationTicks,
                                    packet.vertical)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix151: server -> owner only, 心意 (Incarnation) gauge state for
     *  the top-left HUD (client/ClientSetup). gauge 0..100, or -1 to
     *  hide the gauge (reset / death). combatRatio 0..1 is the
     *  sustained-combat progress toward the 2 minutes before the gauge
     *  starts accumulating (1 once it does). idleRatio 0..1 is how far
     *  into the 20 s no-combat reset window the player is; the HUD
     *  fades as the reset approaches. Sent every 5 ticks while combat
     *  state exists. */
    public static class IncarnationPacket {
        private final float gauge;
        private final float combatRatio;
        private final float idleRatio;
        private final int tier;

        public IncarnationPacket(float gauge, float combatRatio,
                                 float idleRatio, int tier) {
            this.gauge = gauge;
            this.combatRatio = combatRatio;
            this.idleRatio = idleRatio;
            this.tier = tier;
        }

        public static void encode(IncarnationPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeFloat(packet.gauge);
            buf.writeFloat(packet.combatRatio);
            buf.writeFloat(packet.idleRatio);
            buf.writeVarInt(packet.tier);
        }

        public static IncarnationPacket decode(FriendlyByteBuf buf) {
            return new IncarnationPacket(buf.readFloat(), buf.readFloat(),
                    buf.readFloat(), buf.readVarInt());
        }

        public static void handle(IncarnationPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.example.saomod.client.ClientSetup
                            .setIncarnation(packet.gauge, packet.combatRatio,
                                    packet.idleRatio, packet.tier)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix158: client -> server, race chosen in the selection UI
     *  (ordinal into FairyRace; server validates selectable). */
    public static class SelectRacePacket {
        private final int ordinal;

        public SelectRacePacket(int ordinal) {
            this.ordinal = ordinal;
        }

        public static void encode(SelectRacePacket packet, FriendlyByteBuf buf) {
            buf.writeVarInt(packet.ordinal);
        }

        public static SelectRacePacket decode(FriendlyByteBuf buf) {
            return new SelectRacePacket(buf.readVarInt());
        }

        public static void handle(SelectRacePacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player == null) {
                    return;
                }
                com.example.saomod.race.FairyRace[] races =
                        com.example.saomod.race.FairyRace.values();
                if (packet.ordinal < 0 || packet.ordinal >= races.length) {
                    return;
                }
                com.example.saomod.race.FairyRace race = races[packet.ordinal];
                // fix165: selection is granted by talking to ユイ.
                if (!com.example.saomod.race.RaceManager.canSelect(player)) {
                    player.sendSystemMessage(net.minecraft.network.chat
                            .Component.literal(
                                    "ユイに話しかけてから種族を選んでね（妖精の森／妖精の村）"));
                    return;
                }
                String error = com.example.saomod.race.RaceManager
                        .select(player, race);
                if (error != null) {
                    player.sendSystemMessage(
                            net.minecraft.network.chat.Component.literal(error));
                } else {
                    player.sendSystemMessage(net.minecraft.network.chat.Component
                            .literal(race.title + " " + race.displayName
                                    + " になった。羽をもらった！（ジャンプ2回で飛行、ステイシアの窓で羽ON/OFF・レベル確認、G=種族スキル）"));
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix158: G key, race active ability. No payload. */
    public static class RaceAbilityPacket {
        public RaceAbilityPacket() {}

        public static void encode(RaceAbilityPacket packet, FriendlyByteBuf buf) {}

        public static RaceAbilityPacket decode(FriendlyByteBuf buf) {
            return new RaceAbilityPacket();
        }

        public static void handle(RaceAbilityPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    com.example.saomod.race.RaceManager.handleAbility(player);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix165: ステイシアの窓 wing ON/OFF button. No payload;
     *  server validates the player actually has wings. */
    public static class WingTogglePacket {
        public WingTogglePacket() {}

        public static void encode(WingTogglePacket packet, FriendlyByteBuf buf) {}

        public static WingTogglePacket decode(FriendlyByteBuf buf) {
            return new WingTogglePacket();
        }

        public static void handle(WingTogglePacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    com.example.saomod.race.RaceManager.toggleWings(player);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix158: server -> clients, one player's race for the wings
     *  (ordinal, -1 = none). fix165: also wing ON/OFF + level. */
    public static class RaceSyncPacket {
        private final java.util.UUID uuid;
        private final int ordinal;
        private final boolean wingsOn;
        private final int level;

        public RaceSyncPacket(java.util.UUID uuid, int ordinal,
                              boolean wingsOn, int level) {
            this.uuid = uuid;
            this.ordinal = ordinal;
            this.wingsOn = wingsOn;
            this.level = level;
        }

        public static void encode(RaceSyncPacket packet, FriendlyByteBuf buf) {
            buf.writeUUID(packet.uuid);
            buf.writeVarInt(packet.ordinal);
            buf.writeBoolean(packet.wingsOn);
            buf.writeVarInt(packet.level);
        }

        public static RaceSyncPacket decode(FriendlyByteBuf buf) {
            return new RaceSyncPacket(buf.readUUID(), buf.readVarInt(),
                    buf.readBoolean(), buf.readVarInt());
        }

        public static void handle(RaceSyncPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.example.saomod.client.FairyWingLayer
                            .setState(packet.uuid, packet.ordinal,
                                    packet.wingsOn, packet.level)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix158: server -> client, open the race selection UI
     *  (first login / /race). No payload. */
    public static class OpenRaceSelectPacket {
        public OpenRaceSelectPacket() {}

        public static void encode(OpenRaceSelectPacket packet, FriendlyByteBuf buf) {}

        public static OpenRaceSelectPacket decode(FriendlyByteBuf buf) {
            return new OpenRaceSelectPacket();
        }

        public static void handle(OpenRaceSelectPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            // fix164: do not reference RaceSelectScreen/Minecraft here.
            // The lambda bootstrap loads that class even on a dedicated
            // server and crashes startup (invalid dist). Delegate to a
            // client-only handler class loaded only on the client.
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> com.example.saomod.client.ClientPacketHandlers
                            ::openRaceSelect));
            ctx.setPacketHandled(true);
        }
    }

    /** fix182: client -> server, set (or clear with empty id) the
     *  sword skill of one motion slot from the ステイシアの窓 SKILL
     *  page. Server validates learned / unique gating. */
    public static class SkillSetPacket {
        private final int slotOrdinal;
        private final String skillId;

        public SkillSetPacket(int slotOrdinal, String skillId) {
            this.slotOrdinal = slotOrdinal;
            this.skillId = skillId;
        }

        public static void encode(SkillSetPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.slotOrdinal);
            buf.writeUtf(packet.skillId, 64);
        }

        public static SkillSetPacket decode(FriendlyByteBuf buf) {
            return new SkillSetPacket(buf.readVarInt(), buf.readUtf(64));
        }

        public static void handle(SkillSetPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    com.example.saomod.ability.SkillTree.handleSetPacket(
                            player, packet.slotOrdinal, packet.skillId);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix201: client -> server, allocate 1 skill point to a normal
     *  skill rank from the ステイシアの窓. Server validates points. */
    public static class SkillPointPacket {
        private final int skillOrdinal;
        /** fix230: 戦闘50行（10種×5段階）で指定した段階。
         *  0 = 従来通り次のランクを開く。 */
        private final int targetStage;

        public SkillPointPacket(int skillOrdinal) {
            this(skillOrdinal, 0);
        }

        public SkillPointPacket(int skillOrdinal, int targetStage) {
            this.skillOrdinal = skillOrdinal;
            this.targetStage = targetStage;
        }

        public static void encode(SkillPointPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.skillOrdinal);
            buf.writeVarInt(packet.targetStage);
        }

        public static SkillPointPacket decode(FriendlyByteBuf buf) {
            return new SkillPointPacket(buf.readVarInt(),
                    buf.readVarInt());
        }

        public static void handle(SkillPointPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    com.example.saomod.ability.SkillTree
                            .handleAllocatePacket(player,
                                    packet.skillOrdinal,
                                    packet.targetStage);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix210: client -> server, B key skill buff (action 0 =
     *  activate the selected normal skill's buff, 1 = Shift+B cycle
     *  the selected skill). Server validates rank/cooldown. */
    public static class SkillBuffPacket {
        private final int action;

        public SkillBuffPacket(int action) {
            this.action = action;
        }

        public static void encode(SkillBuffPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.action);
        }

        public static SkillBuffPacket decode(FriendlyByteBuf buf) {
            return new SkillBuffPacket(buf.readVarInt());
        }

        public static void handle(SkillBuffPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    com.example.saomod.ability.SkillTree
                            .handleBuffPacket(player, packet.action);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix215: client -> server, manually unlock one sword skill
     *  (clicked in the SAO menu / Stacia window). Proficiency
     *  reaching the requirement no longer unlocks automatically
     *  and no acquisition log is broadcast (unique skills only).
     *  Server validates prerequisite / unique / proficiency. */
    public static class SkillUnlockPacket {
        private final String skillId;

        public SkillUnlockPacket(String skillId) {
            this.skillId = skillId;
        }

        public static void encode(SkillUnlockPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeUtf(packet.skillId, 64);
        }

        public static SkillUnlockPacket decode(FriendlyByteBuf buf) {
            return new SkillUnlockPacket(buf.readUtf(64));
        }

        public static void handle(SkillUnlockPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    com.example.saomod.ability.SkillTree
                            .handleUnlockSwordSkillPacket(player,
                                    packet.skillId);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix182: server -> owner, skill-tree state for the SKILL page:
     *  learned skill ids (csv), motion-slot sets, unique progress /
     *  unlocked flags, category proficiency. */
    public static class SkillSyncPacket {
        private final String learnedCsv;
        private final String[] sets;
        private final int[] progress;
        private final boolean[] uniques;
        private final int[] proficiency;
        private final int skillPoints;
        private final int[] ranks;
        private final int buffSelected;
        private final int buffActive;
        private final int buffLevel;
        private final int buffRemaining;
        private final int buffCooldown;

        public SkillSyncPacket(String learnedCsv, String[] sets,
                               int[] progress, boolean[] uniques,
                               int[] proficiency, int skillPoints,
                               int[] ranks, int buffSelected,
                               int buffActive, int buffLevel,
                               int buffRemaining, int buffCooldown) {
            this.learnedCsv = learnedCsv;
            this.sets = sets;
            this.progress = progress;
            this.uniques = uniques;
            this.proficiency = proficiency;
            this.skillPoints = skillPoints;
            this.ranks = ranks;
            this.buffSelected = buffSelected;
            this.buffActive = buffActive;
            this.buffLevel = buffLevel;
            this.buffRemaining = buffRemaining;
            this.buffCooldown = buffCooldown;
        }

        public static void encode(SkillSyncPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeUtf(packet.learnedCsv, 4096);
            buf.writeVarInt(packet.sets.length);
            for (String set : packet.sets) {
                buf.writeUtf(set == null ? "" : set, 64);
            }
            buf.writeVarInt(packet.progress.length);
            for (int value : packet.progress) {
                buf.writeVarInt(value);
            }
            buf.writeVarInt(packet.uniques.length);
            for (boolean value : packet.uniques) {
                buf.writeBoolean(value);
            }
            buf.writeVarInt(packet.proficiency.length);
            for (int value : packet.proficiency) {
                buf.writeVarInt(value);
            }
            buf.writeVarInt(packet.skillPoints);
            buf.writeVarInt(packet.ranks.length);
            for (int value : packet.ranks) {
                buf.writeVarInt(value);
            }
            buf.writeVarInt(packet.buffSelected);
            buf.writeVarInt(packet.buffActive);
            buf.writeVarInt(packet.buffLevel);
            buf.writeVarInt(packet.buffRemaining);
            buf.writeVarInt(packet.buffCooldown);
        }

        public static SkillSyncPacket decode(FriendlyByteBuf buf) {
            String learnedCsv = buf.readUtf(4096);
            String[] sets = new String[buf.readVarInt()];
            for (int i = 0; i < sets.length; i++) {
                sets[i] = buf.readUtf(64);
            }
            int[] progress = new int[buf.readVarInt()];
            for (int i = 0; i < progress.length; i++) {
                progress[i] = buf.readVarInt();
            }
            boolean[] uniques = new boolean[buf.readVarInt()];
            for (int i = 0; i < uniques.length; i++) {
                uniques[i] = buf.readBoolean();
            }
            int[] proficiency = new int[buf.readVarInt()];
            for (int i = 0; i < proficiency.length; i++) {
                proficiency[i] = buf.readVarInt();
            }
            int skillPoints = buf.readVarInt();
            int[] ranks = new int[buf.readVarInt()];
            for (int i = 0; i < ranks.length; i++) {
                ranks[i] = buf.readVarInt();
            }
            return new SkillSyncPacket(learnedCsv, sets, progress, uniques,
                    proficiency, skillPoints, ranks, buf.readVarInt(),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt());
        }

        public static void handle(SkillSyncPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.example.saomod.client
                            .ClientPacketHandlers.applySkillSync(
                                    packet.learnedCsv, packet.sets,
                                    packet.progress, packet.uniques,
                                    packet.proficiency,
                                    packet.skillPoints, packet.ranks,
                                    packet.buffSelected, packet.buffActive,
                                    packet.buffLevel, packet.buffRemaining,
                                    packet.buffCooldown)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix187: server -> member, online guild members' HP for the
     *  small bars under the player's own top-left HP gauge. */
    public static class GuildHpPacket {
        private final String[] names;
        private final float[] health;
        private final float[] maxHealth;
        private final int[] levels;

        public GuildHpPacket(String[] names, float[] health,
                             float[] maxHealth, int[] levels) {
            this.names = names;
            this.health = health;
            this.maxHealth = maxHealth;
            this.levels = levels;
        }

        public static void encode(GuildHpPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.names.length);
            for (int i = 0; i < packet.names.length; i++) {
                buf.writeUtf(packet.names[i], 32);
                buf.writeFloat(packet.health[i]);
                buf.writeFloat(packet.maxHealth[i]);
                buf.writeVarInt(packet.levels[i]);
            }
        }

        public static GuildHpPacket decode(FriendlyByteBuf buf) {
            int count = Math.min(buf.readVarInt(), 64);
            String[] names = new String[count];
            float[] health = new float[count];
            float[] maxHealth = new float[count];
            int[] levels = new int[count];
            for (int i = 0; i < count; i++) {
                names[i] = buf.readUtf(32);
                health[i] = buf.readFloat();
                maxHealth[i] = buf.readFloat();
                levels[i] = buf.readVarInt();
            }
            return new GuildHpPacket(names, health, maxHealth, levels);
        }

        public static void handle(GuildHpPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.example.saomod.client
                            .ClientPacketHandlers.applyGuildHp(
                                    packet.names, packet.health,
                                    packet.maxHealth, packet.levels)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix188: open the GGO CUSTOMIZE GUI (総督府・装備強化施設)
     *  from the inventory G tab or the GGO icon inside ステイシアの窓.
     *  Portable: no workbench block needed; enhance / repair still
     *  cost credits (creative free), attachments swap freely.
     *  No payload. */
    public static class OpenGgoPacket {
        /** fix317: open the Customize frame on its sword-skill
         *  set tab. That tab works even before シノン unlocks
         *  GGOカスタマイズ (the gun slots stay locked server-side
         *  in GgoWorkbenchMenu), so moving the set UI out of
         *  ステイシアの窓 does not gate it behind her. */
        private final boolean skillOnly;

        public OpenGgoPacket(boolean skillOnly) {
            this.skillOnly = skillOnly;
        }

        public static void encode(OpenGgoPacket packet, FriendlyByteBuf buf) {
            buf.writeBoolean(packet.skillOnly);
        }

        public static OpenGgoPacket decode(FriendlyByteBuf buf) {
            return new OpenGgoPacket(buf.readBoolean());
        }

        public static void handle(OpenGgoPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                // fix269: locked until シノン at the 総督府
                // unlocks GGOカスタマイズ for this player.
                boolean unlocked = player != null
                        && com.example.saomod.ggo.GgoCustomize
                                .isUnlocked(player);
                if (player != null && player.isAlive()
                        && !unlocked && !packet.skillOnly) {
                    player.displayClientMessage(
                            net.minecraft.network.chat.Component.literal(
                                    com.example.saomod.ggo.GgoCustomize
                                            .LOCKED_MESSAGE), true);
                } else if (player != null && player.isAlive()
                        && !(player.containerMenu
                                instanceof com.example.saomod.menu
                                        .GgoWorkbenchMenu)) {
                    // Close any other menu first (e.g. ステイシアの窓)
                    // so its removed() runs and saves stored state.
                    player.closeContainer();
                    net.minecraft.core.BlockPos pos = player.blockPosition();
                    net.minecraftforge.network.NetworkHooks.openScreen(player,
                            new net.minecraft.world.SimpleMenuProvider(
                                    (windowId, inventory, p) ->
                                            new com.example.saomod.menu
                                                    .GgoWorkbenchMenu(
                                                            windowId, inventory,
                                                            net.minecraft.world
                                                                    .inventory
                                                                    .ContainerLevelAccess
                                                                    .create(player
                                                                            .level(),
                                                                            pos),
                                                            true, !unlocked,
                                                            packet.skillOnly),
                                    net.minecraft.network.chat.Component
                                            .translatable(
                                                    "container.saomod.ggo_workbench")),
                            buf -> {
                                buf.writeBlockPos(pos);
                                buf.writeBoolean(true);
                                buf.writeBoolean(!unlocked);
                                buf.writeBoolean(packet.skillOnly);
                            });
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix269: server -> client, GGOカスタマイズ unlock flag
     *  (menu / G tab lock display). Sent on login, respawn and
     *  when シノン unlocks it. */
    public static class GgoUnlockSyncPacket {
        private final boolean unlocked;

        public GgoUnlockSyncPacket(boolean unlocked) {
            this.unlocked = unlocked;
        }

        public static void encode(GgoUnlockSyncPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeBoolean(packet.unlocked);
        }

        public static GgoUnlockSyncPacket decode(FriendlyByteBuf buf) {
            return new GgoUnlockSyncPacket(buf.readBoolean());
        }

        public static void handle(GgoUnlockSyncPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT,
                    () -> () -> com.example.saomod.client
                            .GgoClientState.apply(packet.unlocked)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix194/fix283: server -> client, open the transfer-gate
     *  floor-select screen. names[f-1] is floor f's display name
     *  for all 100 floors; unvisited floors arrive masked as
     *  ？？？. creative players may pick any floor. */
    public static class OpenGateSelectPacket {
        private final int unlocked;
        private final int current;
        private final String[] names;
        private final boolean creative;

        public OpenGateSelectPacket(int unlocked, int current,
                                    String[] names, boolean creative) {
            this.unlocked = unlocked;
            this.current = current;
            this.names = names;
            this.creative = creative;
        }

        public static void encode(OpenGateSelectPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.unlocked);
            buf.writeVarInt(packet.current);
            buf.writeVarInt(packet.names.length);
            for (String name : packet.names) {
                buf.writeUtf(name, 64);
            }
            buf.writeBoolean(packet.creative);
        }

        public static OpenGateSelectPacket decode(FriendlyByteBuf buf) {
            int unlocked = buf.readVarInt();
            int current = buf.readVarInt();
            int count = Math.max(0, Math.min(100, buf.readVarInt()));
            String[] names = new String[count];
            for (int i = 0; i < count; i++) {
                names[i] = buf.readUtf(64);
            }
            boolean creative = buf.readBoolean();
            return new OpenGateSelectPacket(unlocked, current, names,
                    creative);
        }

        public static void handle(OpenGateSelectPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            // Client-only screen via DistExecutor (see fix164 note).
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.example.saomod.client
                            .ClientPacketHandlers.openGateSelect(
                                    packet.unlocked, packet.current,
                                    packet.names, packet.creative)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix194: client -> server, chosen transfer-gate destination.
     *  floor 0 = return to the overworld. Server re-validates the
     *  unlock rule and that the player is actually at a gate. */
    public static class GateTeleportPacket {
        private final int floor;

        public GateTeleportPacket(int floor) {
            this.floor = floor;
        }

        public static void encode(GateTeleportPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.floor);
        }

        public static GateTeleportPacket decode(FriendlyByteBuf buf) {
            return new GateTeleportPacket(buf.readVarInt());
        }

        public static void handle(GateTeleportPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player == null || !player.isAlive()) {
                    return;
                }
                if (!player.isCreative() && !nearTransferGate(player)) {
                    return;
                }
                if (packet.floor <= 0) {
                    if (com.example.saomod.aincrad.Aincrad
                            .isAincrad(player.level())) {
                        com.example.saomod.aincrad.Aincrad
                                .returnToOverworld(player);
                    }
                } else {
                    com.example.saomod.aincrad.Aincrad
                            .teleportViaGate(player, packet.floor);
                }
            });
            ctx.setPacketHandled(true);
        }

        private static boolean nearTransferGate(ServerPlayer player) {
            net.minecraft.core.BlockPos base = player.blockPosition();
            for (int dx = -6; dx <= 6; dx++) {
                for (int dy = -3; dy <= 4; dy++) {
                    for (int dz = -6; dz <= 6; dz++) {
                        if (player.level().getBlockState(
                                        base.offset(dx, dy, dz))
                                .is(com.example.saomod.ModBlocks
                                        .AINCRAD_GATE.get())) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }
    }

    /** fix348: server -> client, open the お手伝いロボット
     *  card-wall weapon shop for the robot with this entity id. */
    public static class OpenRobotShopPacket {
        private final int entityId;

        public OpenRobotShopPacket(int entityId) {
            this.entityId = entityId;
        }

        public static void encode(OpenRobotShopPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.entityId);
        }

        public static OpenRobotShopPacket decode(FriendlyByteBuf buf) {
            return new OpenRobotShopPacket(buf.readVarInt());
        }

        public static void handle(OpenRobotShopPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.example.saomod.client
                            .ClientPacketHandlers
                            .openRobotShop(packet.entityId)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix348: client -> server, buy catalog index from the robot
     *  (index -1 = shop screen closed, release the robot). The
     *  server re-validates robot kind / trading player / distance /
     *  credits in GgoMerchantEntity.buyWeapon. */
    public static class RobotBuyPacket {
        private final int entityId;
        private final int index;

        public RobotBuyPacket(int entityId, int index) {
            this.entityId = entityId;
            this.index = index;
        }

        public static void encode(RobotBuyPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.entityId);
            buf.writeVarInt(packet.index);
        }

        public static RobotBuyPacket decode(FriendlyByteBuf buf) {
            return new RobotBuyPacket(buf.readVarInt(),
                    buf.readVarInt());
        }

        public static void handle(RobotBuyPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null
                        && player.level().getEntity(packet.entityId)
                                instanceof com.example.saomod.entity
                                        .GgoMerchantEntity robot) {
                    robot.buyWeapon(player, packet.index);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix358: client -> server, sneak pressed while sprinting
     *  (ローリング). Carries the horizontal movement direction;
     *  the server re-validates speed / ground / cooldown in
     *  RollManager before dashing. */
    public static class RollPacket {
        private final double dirX;
        private final double dirZ;

        public RollPacket(double dirX, double dirZ) {
            this.dirX = dirX;
            this.dirZ = dirZ;
        }

        public static void encode(RollPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeDouble(packet.dirX);
            buf.writeDouble(packet.dirZ);
        }

        public static RollPacket decode(FriendlyByteBuf buf) {
            return new RollPacket(buf.readDouble(), buf.readDouble());
        }

        public static void handle(RollPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    com.example.saomod.ability.RollManager
                            .handleRoll(player, packet.dirX,
                                    packet.dirZ);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix433: client -> server, H key switch call. No payload;
     *  the server picks the enemy / partner and re-validates
     *  range and cooldown in TameSwitchManager. */
    public static class SwitchPacket {
        public SwitchPacket() {}

        public static void encode(SwitchPacket packet,
                                  FriendlyByteBuf buf) {}

        public static SwitchPacket decode(FriendlyByteBuf buf) {
            return new SwitchPacket();
        }

        public static void handle(SwitchPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    com.example.saomod.ability.TameSwitchManager
                            .handleSwitch(player);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix474: client -> server gun movement action. action is a
     *  MovementManager.Action ordinal; dir is the travel / blink
     *  direction (unit, ignored for stance actions); flag is the
     *  slide-exit dash choice (Shift still held). The server
     *  re-validates weapon, speed, ground, cooldown and the
     *  blink grace window in MovementManager. */
    public static class MovementPacket {
        private final int action;
        private final double dirX;
        private final double dirZ;
        private final boolean flag;

        public MovementPacket(int action, double dirX, double dirZ,
                              boolean flag) {
            this.action = action;
            this.dirX = dirX;
            this.dirZ = dirZ;
            this.flag = flag;
        }

        public static void encode(MovementPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.action);
            buf.writeDouble(packet.dirX);
            buf.writeDouble(packet.dirZ);
            buf.writeBoolean(packet.flag);
        }

        public static MovementPacket decode(FriendlyByteBuf buf) {
            return new MovementPacket(buf.readVarInt(),
                    buf.readDouble(), buf.readDouble(),
                    buf.readBoolean());
        }

        public static void handle(MovementPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                var actions = com.example.saomod.ability
                        .MovementManager.Action.values();
                if (player != null && packet.action >= 0
                        && packet.action < actions.length) {
                    com.example.saomod.ability.MovementManager.handle(
                            player, actions[packet.action],
                            packet.dirX, packet.dirZ, packet.flag);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix474: server -> tracking clients + self, movement visual
     *  state (MovementManager.Visual ordinal) so other players'
     *  slide / prone / crouch body tilt and blink read correctly.
     *  Pose itself also syncs through vanilla entity data. */
    public static class MovementVisualPacket {
        private final int entityId;
        private final int visual;
        private final int durationTicks;

        public MovementVisualPacket(int entityId, int visual,
                                    int durationTicks) {
            this.entityId = entityId;
            this.visual = visual;
            this.durationTicks = durationTicks;
        }

        public static void encode(MovementVisualPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.entityId);
            buf.writeVarInt(packet.visual);
            buf.writeVarInt(packet.durationTicks);
        }

        public static MovementVisualPacket decode(FriendlyByteBuf buf) {
            return new MovementVisualPacket(buf.readVarInt(),
                    buf.readVarInt(), buf.readVarInt());
        }

        public static void handle(MovementVisualPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT,
                    () -> () -> com.example.saomod.client.RollClient
                            .onMovementVisual(packet.entityId,
                                    packet.visual,
                                    packet.durationTicks)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix488: server -> shooter only, the actual end point of
     *  every shotgun pellet just fired (one per round loaded,
     *  max 6), so the client draws prediction lines that match
     *  the pellets that really flew, stopping at the wall /
     *  enemy each pellet reached. Other players never see them. */
    public static class ShotgunPelletLinesPacket {
        private final java.util.List<net.minecraft.world.phys.Vec3> ends;

        public ShotgunPelletLinesPacket(
                java.util.List<net.minecraft.world.phys.Vec3> ends) {
            this.ends = ends;
        }

        public static void encode(ShotgunPelletLinesPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.ends.size());
            for (net.minecraft.world.phys.Vec3 end : packet.ends) {
                buf.writeDouble(end.x);
                buf.writeDouble(end.y);
                buf.writeDouble(end.z);
            }
        }

        public static ShotgunPelletLinesPacket decode(
                FriendlyByteBuf buf) {
            int count = Math.max(0, Math.min(6, buf.readVarInt()));
            java.util.List<net.minecraft.world.phys.Vec3> ends =
                    new java.util.ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                ends.add(new net.minecraft.world.phys.Vec3(
                        buf.readDouble(), buf.readDouble(),
                        buf.readDouble()));
            }
            return new ShotgunPelletLinesPacket(ends);
        }

        public static void handle(ShotgunPelletLinesPacket packet,
                                  Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT,
                    () -> () -> com.example.saomod.client.ClientSetup
                            .onShotgunPelletLines(packet.ends)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix490: server -> player, Col balance + history; a
     *  positive gainDelta shows the bottom-right "+N コル"
     *  popup (aggregated client-side over 2 seconds). */
    public static class ColSyncPacket {
        private final long balance;
        private final long gainDelta;
        private final String[] history;

        public ColSyncPacket(long balance, long gainDelta,
                             String[] history) {
            this.balance = balance;
            this.gainDelta = gainDelta;
            this.history = history;
        }

        public static void encode(ColSyncPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeLong(packet.balance);
            buf.writeLong(packet.gainDelta);
            buf.writeVarInt(packet.history.length);
            for (String line : packet.history) {
                buf.writeUtf(line, 128);
            }
        }

        public static ColSyncPacket decode(FriendlyByteBuf buf) {
            long balance = buf.readLong();
            long gain = buf.readLong();
            int count = Math.max(0, Math.min(30, buf.readVarInt()));
            String[] history = new String[count];
            for (int i = 0; i < count; i++) {
                history[i] = buf.readUtf(128);
            }
            return new ColSyncPacket(balance, gain, history);
        }

        public static void handle(ColSyncPacket packet,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT,
                    () -> () -> com.example.saomod.client
                            .ColClientState.apply(packet.balance,
                                    packet.gainDelta,
                                    packet.history)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix490: client -> server, Col wallet / exchange action.
     *  action is a ColManager.Action ordinal; amount is Col for
     *  itemise/transfer and credits for exchange; targetId is
     *  the transfer recipient; machinePos is the exchange
     *  machine (null for wallet actions). */
    public static class ColActionPacket {
        private final int action;
        private final long amount;
        private final java.util.UUID targetId;
        private final net.minecraft.core.BlockPos machinePos;

        public ColActionPacket(int action, long amount,
                java.util.UUID targetId,
                net.minecraft.core.BlockPos machinePos) {
            this.action = action;
            this.amount = amount;
            this.targetId = targetId;
            this.machinePos = machinePos;
        }

        public static void encode(ColActionPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.action);
            buf.writeLong(packet.amount);
            buf.writeBoolean(packet.targetId != null);
            if (packet.targetId != null) {
                buf.writeUUID(packet.targetId);
            }
            buf.writeBoolean(packet.machinePos != null);
            if (packet.machinePos != null) {
                buf.writeBlockPos(packet.machinePos);
            }
        }

        public static ColActionPacket decode(FriendlyByteBuf buf) {
            int action = buf.readVarInt();
            long amount = buf.readLong();
            java.util.UUID target = buf.readBoolean()
                    ? buf.readUUID() : null;
            net.minecraft.core.BlockPos pos = buf.readBoolean()
                    ? buf.readBlockPos() : null;
            return new ColActionPacket(action, amount, target, pos);
        }

        public static void handle(ColActionPacket packet,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    com.example.saomod.currency.ColManager
                            .handleAction(player, packet.action,
                                    packet.amount, packet.targetId,
                                    packet.machinePos);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix490: server -> player, open the exchange screen for
     *  the machine at this position. */
    public static class OpenColExchangePacket {
        private final net.minecraft.core.BlockPos pos;

        public OpenColExchangePacket(
                net.minecraft.core.BlockPos pos) {
            this.pos = pos;
        }

        public static void encode(OpenColExchangePacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeBlockPos(packet.pos);
        }

        public static OpenColExchangePacket decode(
                FriendlyByteBuf buf) {
            return new OpenColExchangePacket(buf.readBlockPos());
        }

        public static void handle(OpenColExchangePacket packet,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT,
                    () -> () -> com.example.saomod.client
                            .ClientPacketHandlers
                            .openColExchange(packet.pos)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix492: server -> owner, open the shop-flag range screen. */
    public static class OpenShopFlagPacket {
        private final net.minecraft.core.BlockPos pos;
        private final String shopName;
        private final int color;
        private final int[] extents;
        private final boolean open;
        private final boolean confirmed;
        private final int footfallPercent;
        private final int stock;

        public OpenShopFlagPacket(net.minecraft.core.BlockPos pos,
                String shopName, int color, int[] extents,
                boolean open, boolean confirmed,
                int footfallPercent, int stock) {
            this.pos = pos;
            this.shopName = shopName;
            this.color = color;
            this.extents = extents;
            this.open = open;
            this.confirmed = confirmed;
            this.footfallPercent = footfallPercent;
            this.stock = stock;
        }

        public static void encode(OpenShopFlagPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeBlockPos(packet.pos);
            buf.writeUtf(packet.shopName, 64);
            buf.writeVarInt(packet.color);
            for (int e : packet.extents) {
                buf.writeVarInt(e);
            }
            buf.writeBoolean(packet.open);
            buf.writeBoolean(packet.confirmed);
            buf.writeVarInt(packet.footfallPercent);
            buf.writeVarInt(packet.stock);
        }

        public static OpenShopFlagPacket decode(FriendlyByteBuf buf) {
            net.minecraft.core.BlockPos pos = buf.readBlockPos();
            String name = buf.readUtf(64);
            int color = buf.readVarInt();
            int[] extents = new int[6];
            for (int i = 0; i < 6; i++) {
                extents[i] = buf.readVarInt();
            }
            return new OpenShopFlagPacket(pos, name, color, extents,
                    buf.readBoolean(), buf.readBoolean(),
                    buf.readVarInt(), buf.readVarInt());
        }

        public static void handle(OpenShopFlagPacket packet,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT,
                    () -> () -> com.example.saomod.client
                            .ClientPacketHandlers.openShopFlag(
                                    packet.pos, packet.shopName,
                                    packet.color, packet.extents,
                                    packet.open, packet.confirmed,
                                    packet.footfallPercent,
                                    packet.stock)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix492: server -> player, price-setting (mode 0) or
     *  purchase-confirmation (mode 1) screen for one display
     *  slot, with the market estimate. */
    public static class OpenShopPricePacket {
        private final net.minecraft.core.BlockPos pos;
        private final int slot;
        private final int mode;
        private final String itemName;
        private final long price;
        private final long market;
        private final long balance;
        private final String shopName;

        public OpenShopPricePacket(net.minecraft.core.BlockPos pos,
                int slot, int mode, String itemName, long price,
                long market, long balance, String shopName) {
            this.pos = pos;
            this.slot = slot;
            this.mode = mode;
            this.itemName = itemName;
            this.price = price;
            this.market = market;
            this.balance = balance;
            this.shopName = shopName;
        }

        public static void encode(OpenShopPricePacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeBlockPos(packet.pos);
            buf.writeVarInt(packet.slot);
            buf.writeVarInt(packet.mode);
            buf.writeUtf(packet.itemName, 128);
            buf.writeLong(packet.price);
            buf.writeLong(packet.market);
            buf.writeLong(packet.balance);
            buf.writeUtf(packet.shopName, 64);
        }

        public static OpenShopPricePacket decode(FriendlyByteBuf buf) {
            return new OpenShopPricePacket(buf.readBlockPos(),
                    buf.readVarInt(), buf.readVarInt(),
                    buf.readUtf(128), buf.readLong(), buf.readLong(),
                    buf.readLong(), buf.readUtf(64));
        }

        public static void handle(OpenShopPricePacket packet,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT,
                    () -> () -> com.example.saomod.client
                            .ClientPacketHandlers.openShopPrice(
                                    packet.pos, packet.slot,
                                    packet.mode, packet.itemName,
                                    packet.price, packet.market,
                                    packet.balance,
                                    packet.shopName)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix492: client -> server shop action. action: 0 confirm
     *  range, 1 cancel edit, 2 set price, 3 buy (amount is the
     *  price / expected price). */
    public static class ShopActionPacket {
        private final int action;
        private final net.minecraft.core.BlockPos pos;
        private final int slot;
        private final long amount;
        private final int[] extents;
        private final String name;
        private final boolean open;

        public ShopActionPacket(int action,
                net.minecraft.core.BlockPos pos, int slot,
                long amount, int[] extents, String name,
                boolean open) {
            this.action = action;
            this.pos = pos;
            this.slot = slot;
            this.amount = amount;
            this.extents = extents;
            this.name = name;
            this.open = open;
        }

        public static void encode(ShopActionPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.action);
            buf.writeBlockPos(packet.pos);
            buf.writeVarInt(packet.slot);
            buf.writeLong(packet.amount);
            for (int i = 0; i < 6; i++) {
                buf.writeVarInt(packet.extents != null
                        && i < packet.extents.length
                        ? packet.extents[i] : 0);
            }
            buf.writeUtf(packet.name == null ? "" : packet.name, 64);
            buf.writeBoolean(packet.open);
        }

        public static ShopActionPacket decode(FriendlyByteBuf buf) {
            int action = buf.readVarInt();
            net.minecraft.core.BlockPos pos = buf.readBlockPos();
            int slot = buf.readVarInt();
            long amount = buf.readLong();
            int[] extents = new int[6];
            for (int i = 0; i < 6; i++) {
                extents[i] = buf.readVarInt();
            }
            return new ShopActionPacket(action, pos, slot, amount,
                    extents, buf.readUtf(64), buf.readBoolean());
        }

        public static void handle(ShopActionPacket packet,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    com.example.saomod.shop.ShopManager.handleAction(
                            player, packet.action, packet.pos,
                            packet.slot, packet.amount,
                            packet.extents, packet.name,
                            packet.open);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix493: bullet-hole decals (server -> clients).
     *  MODE_ADD carries the holes one shot just stuck (age 0)
     *  plus any cap evictions; MODE_REMOVE carries only ids
     *  (expiry / block gone); MODE_SYNC replaces the client's
     *  whole set on login / dimension change, ages included so
     *  the five-minute fade stays in step for late joiners. */
    public static class BulletHolePacket {
        public static final int MODE_ADD = 0;
        public static final int MODE_REMOVE = 1;
        public static final int MODE_SYNC = 2;

        private final int mode;
        private final java.util.List<
                com.example.saomod.fx.BulletHoles.Entry> entries;
        private final java.util.List<Long> removeIds;

        public BulletHolePacket(int mode,
                java.util.List<
                        com.example.saomod.fx.BulletHoles.Entry>
                        entries,
                java.util.List<Long> removeIds) {
            this.mode = mode;
            this.entries = entries;
            this.removeIds = removeIds;
        }

        public static void encode(BulletHolePacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.mode);
            buf.writeVarInt(packet.entries.size());
            for (var entry : packet.entries) {
                var hole = entry.hole();
                buf.writeVarLong(hole.id());
                buf.writeBlockPos(hole.pos());
                buf.writeByte(hole.face().ordinal());
                buf.writeFloat(hole.lx());
                buf.writeFloat(hole.ly());
                buf.writeFloat(hole.lz());
                buf.writeFloat(hole.radius());
                buf.writeByte(hole.style());
                buf.writeInt(hole.seed());
                buf.writeVarInt(entry.ageTicks());
            }
            buf.writeVarInt(packet.removeIds.size());
            for (long id : packet.removeIds) {
                buf.writeVarLong(id);
            }
        }

        public static BulletHolePacket decode(FriendlyByteBuf buf) {
            int mode = buf.readVarInt();
            int count = Math.max(0, Math.min(
                    com.example.saomod.fx.BulletHoles.CAP,
                    buf.readVarInt()));
            java.util.List<com.example.saomod.fx.BulletHoles.Entry>
                    entries = new java.util.ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                long id = buf.readVarLong();
                net.minecraft.core.BlockPos pos =
                        buf.readBlockPos();
                int face = buf.readByte();
                float lx = buf.readFloat();
                float ly = buf.readFloat();
                float lz = buf.readFloat();
                float radius = buf.readFloat();
                int style = buf.readByte();
                int seed = buf.readInt();
                int age = buf.readVarInt();
                if (face < 0 || face >= net.minecraft.core
                        .Direction.values().length) {
                    continue;
                }
                entries.add(new com.example.saomod.fx.BulletHoles
                        .Entry(new com.example.saomod.fx
                                .BulletHoles.Hole(id, pos,
                                net.minecraft.core.Direction
                                        .values()[face],
                                lx, ly, lz, radius, style, seed,
                                0L, ""), age));
            }
            int removals = Math.max(0, Math.min(
                    com.example.saomod.fx.BulletHoles.CAP,
                    buf.readVarInt()));
            java.util.List<Long> removeIds =
                    new java.util.ArrayList<>(removals);
            for (int i = 0; i < removals; i++) {
                removeIds.add(buf.readVarLong());
            }
            return new BulletHolePacket(mode, entries, removeIds);
        }

        public static void handle(BulletHolePacket packet,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT,
                    () -> () -> com.example.saomod.client
                            .BulletHoleRenderer.apply(packet.mode,
                                    packet.entries,
                                    packet.removeIds)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix496: driver input for a GGO rental vehicle, sent
     *  every client tick while driving. The server runs the
     *  physics (VehicleEntity.setInput re-validates the
     *  driver seat); jumpPressed is the Space press edge for
     *  the mech-horse timing check. */
    public static class VehicleInputPacket {
        private final boolean forward;
        private final boolean back;
        private final boolean left;
        private final boolean right;
        private final boolean jump;
        private final boolean jumpPressed;

        public VehicleInputPacket(boolean forward, boolean back,
                                  boolean left, boolean right,
                                  boolean jump,
                                  boolean jumpPressed) {
            this.forward = forward;
            this.back = back;
            this.left = left;
            this.right = right;
            this.jump = jump;
            this.jumpPressed = jumpPressed;
        }

        public static void encode(VehicleInputPacket packet,
                                  FriendlyByteBuf buf) {
            int bits = (packet.forward ? 1 : 0)
                    | (packet.back ? 2 : 0)
                    | (packet.left ? 4 : 0)
                    | (packet.right ? 8 : 0)
                    | (packet.jump ? 16 : 0)
                    | (packet.jumpPressed ? 32 : 0);
            buf.writeByte(bits);
        }

        public static VehicleInputPacket decode(FriendlyByteBuf buf) {
            int bits = buf.readByte();
            return new VehicleInputPacket(
                    (bits & 1) != 0, (bits & 2) != 0,
                    (bits & 4) != 0, (bits & 8) != 0,
                    (bits & 16) != 0, (bits & 32) != 0);
        }

        public static void handle(VehicleInputPacket packet,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null && player.getVehicle()
                        instanceof com.example.saomod.entity
                                .VehicleEntity vehicle) {
                    vehicle.setInput(player, packet.forward,
                            packet.back, packet.left, packet.right,
                            packet.jump, packet.jumpPressed);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix496: server -> player, open the rental terminal. */
    public static class OpenVehicleRentalPacket {
        private final net.minecraft.core.BlockPos pos;
        private final int credits;

        public OpenVehicleRentalPacket(
                net.minecraft.core.BlockPos pos, int credits) {
            this.pos = pos;
            this.credits = credits;
        }

        public static void encode(OpenVehicleRentalPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeBlockPos(packet.pos);
            buf.writeVarInt(packet.credits);
        }

        public static OpenVehicleRentalPacket decode(
                FriendlyByteBuf buf) {
            return new OpenVehicleRentalPacket(buf.readBlockPos(),
                    buf.readVarInt());
        }

        public static void handle(OpenVehicleRentalPacket packet,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT,
                    () -> () -> com.example.saomod.client
                            .ClientPacketHandlers
                            .openVehicleRental(packet.pos,
                                    packet.credits)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix496: client -> server rent (action 0, kind ordinal)
     *  or return (action 1) at a rental terminal. */
    public static class VehicleRentalPacket {
        private final int action;
        private final net.minecraft.core.BlockPos pos;
        private final int kindOrdinal;

        public VehicleRentalPacket(int action,
                net.minecraft.core.BlockPos pos, int kindOrdinal) {
            this.action = action;
            this.pos = pos;
            this.kindOrdinal = kindOrdinal;
        }

        public static void encode(VehicleRentalPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.action);
            buf.writeBlockPos(packet.pos);
            buf.writeVarInt(packet.kindOrdinal);
        }

        public static VehicleRentalPacket decode(
                FriendlyByteBuf buf) {
            return new VehicleRentalPacket(buf.readVarInt(),
                    buf.readBlockPos(), buf.readVarInt());
        }

        public static void handle(VehicleRentalPacket packet,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    com.example.saomod.ggo.VehicleRental
                            .handleAction(player, packet.action,
                                    packet.pos,
                                    packet.kindOrdinal);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix511: server -> client, open the dive select screen.
     *  mode 0 = アミュスフィア (held), 1 = メディキュボイド
     *  (placed block at pos). */
    public static class OpenDiveSelectPacket {
        private final int mode;
        private final net.minecraft.core.BlockPos pos;

        public OpenDiveSelectPacket(int mode,
                net.minecraft.core.BlockPos pos) {
            this.mode = mode;
            this.pos = pos;
        }

        public static void encode(OpenDiveSelectPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.mode);
            buf.writeBlockPos(packet.pos);
        }

        public static OpenDiveSelectPacket decode(
                FriendlyByteBuf buf) {
            return new OpenDiveSelectPacket(buf.readVarInt(),
                    buf.readBlockPos());
        }

        public static void handle(OpenDiveSelectPacket packet,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT,
                    () -> () -> com.example.saomod.client
                            .ClientPacketHandlers
                            .openDiveSelect(packet.mode, packet.pos)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix511: client -> server dive choice; the server
     *  re-validates the device in DiveManager. */
    public static class DiveSelectPacket {
        private final int mode;
        private final net.minecraft.core.BlockPos pos;
        private final int choice;

        public DiveSelectPacket(int mode,
                net.minecraft.core.BlockPos pos, int choice) {
            this.mode = mode;
            this.pos = pos;
            this.choice = choice;
        }

        public static void encode(DiveSelectPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.mode);
            buf.writeBlockPos(packet.pos);
            buf.writeVarInt(packet.choice);
        }

        public static DiveSelectPacket decode(FriendlyByteBuf buf) {
            return new DiveSelectPacket(buf.readVarInt(),
                    buf.readBlockPos(), buf.readVarInt());
        }

        public static void handle(DiveSelectPacket packet,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    com.example.saomod.progression.DiveManager
                            .handleChoice(player, packet.mode,
                                    packet.pos, packet.choice);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix543: server -> client, Irrational Cube door state
     *  (open=true opens the Sudoku screen, false updates it). */
    public static class CubeDoorPacket {
        private final int entityId;
        private final boolean open;
        private final int phase;
        private final String code;
        private final boolean npc;
        private final int npcRemaining;
        private final java.util.List<
                com.example.saomod.entity.cube.CubeFight.Page>
                pages;

        public CubeDoorPacket(int entityId, boolean open, int phase,
                              String code, boolean npc,
                              int npcRemaining,
                              java.util.List<com.example.saomod
                                      .entity.cube.CubeFight.Page>
                                      pages) {
            this.entityId = entityId;
            this.open = open;
            this.phase = phase;
            this.code = code;
            this.npc = npc;
            this.npcRemaining = npcRemaining;
            this.pages = pages;
        }

        public static void encode(CubeDoorPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.entityId);
            buf.writeBoolean(packet.open);
            buf.writeVarInt(packet.phase);
            buf.writeUtf(packet.code);
            buf.writeBoolean(packet.npc);
            buf.writeVarInt(packet.npcRemaining);
            for (var page : packet.pages) {
                buf.writeUtf(page.givens());
                buf.writeUtf(page.entries());
                buf.writeVarInt(page.keyCell());
                buf.writeBoolean(page.complete());
            }
        }

        public static CubeDoorPacket decode(FriendlyByteBuf buf) {
            int entityId = buf.readVarInt();
            boolean open = buf.readBoolean();
            int phase = buf.readVarInt();
            String code = buf.readUtf();
            boolean npc = buf.readBoolean();
            int npcRemaining = buf.readVarInt();
            java.util.List<com.example.saomod.entity.cube
                    .CubeFight.Page> pages =
                    new java.util.ArrayList<>(9);
            for (int i = 0; i < 9; i++) {
                pages.add(new com.example.saomod.entity.cube
                        .CubeFight.Page(buf.readUtf(),
                        buf.readUtf(), buf.readVarInt(),
                        buf.readBoolean()));
            }
            return new CubeDoorPacket(entityId, open, phase, code,
                    npc, npcRemaining, pages);
        }

        public static void handle(CubeDoorPacket packet,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT,
                    () -> () -> com.example.saomod.client
                            .ClientPacketHandlers.cubeDoor(
                                    packet.entityId, packet.open,
                                    packet.phase, packet.code,
                                    packet.npc,
                                    packet.npcRemaining,
                                    packet.pages)));
            ctx.setPacketHandled(true);
        }
    }

    /** fix543: client -> server, Irrational Cube door action
     *  (0 write, 1 submit, 2 NPC on, 3 NPC off, 4 refresh).
     *  The server re-validates range and puzzle state. */
    public static class CubeDoorActionPacket {
        private final int entityId;
        private final int action;
        private final int page;
        private final int cell;
        private final int number;

        public CubeDoorActionPacket(int entityId, int action,
                                    int page, int cell,
                                    int number) {
            this.entityId = entityId;
            this.action = action;
            this.page = page;
            this.cell = cell;
            this.number = number;
        }

        public static void encode(CubeDoorActionPacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.entityId);
            buf.writeVarInt(packet.action);
            buf.writeVarInt(packet.page);
            buf.writeVarInt(packet.cell);
            buf.writeVarInt(packet.number);
        }

        public static CubeDoorActionPacket decode(
                FriendlyByteBuf buf) {
            return new CubeDoorActionPacket(buf.readVarInt(),
                    buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readVarInt());
        }

        public static void handle(CubeDoorActionPacket packet,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null
                        && player.level().getEntity(packet.entityId)
                                instanceof com.example.saomod.entity
                                        .IrrationalCubeEntity cube) {
                    cube.handleDoorAction(player, packet.action,
                            packet.page, packet.cell,
                            packet.number);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    /** fix543: server -> client, Irrational Cube piece poses
     *  (27 pieces x position/rotation, CubeFight.frame). */
    public static class CubeFramePacket {
        private final int entityId;
        private final float[][] poses;

        public CubeFramePacket(int entityId, float[][] poses) {
            this.entityId = entityId;
            this.poses = poses;
        }

        public static void encode(CubeFramePacket packet,
                                  FriendlyByteBuf buf) {
            buf.writeVarInt(packet.entityId);
            for (int i = 0; i < 27; i++) {
                for (int j = 0; j < 6; j++) {
                    buf.writeFloat(packet.poses[i][j]);
                }
            }
        }

        public static CubeFramePacket decode(FriendlyByteBuf buf) {
            int entityId = buf.readVarInt();
            float[][] poses = new float[27][6];
            for (int i = 0; i < 27; i++) {
                for (int j = 0; j < 6; j++) {
                    poses[i][j] = buf.readFloat();
                }
            }
            return new CubeFramePacket(entityId, poses);
        }

        public static void handle(CubeFramePacket packet,
                Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT,
                    () -> () -> com.example.saomod.client
                            .ClientPacketHandlers.cubeFrame(
                                    packet.entityId,
                                    packet.poses)));
            ctx.setPacketHandled(true);
        }
    }
}
