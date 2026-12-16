package com.example.saomod.ggo;

import com.example.saomod.ModBlocks;
import com.example.saomod.ModEntities;
import com.example.saomod.ModItems;
import com.example.saomod.SaoMod;
import com.example.saomod.entity.GgoMerchantEntity;
import com.example.saomod.entity.VehicleEntity;
import com.example.saomod.network.ModNetwork;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * fix496: GGO vehicle rental. The terminal stands in the
 * Glocken (総督府) beside the merchants -- placed exactly once
 * per merchant into open air and recorded, so a removed
 * terminal is never rebuilt over player work (fix495 policy).
 * Renting costs fee + deposit in クレジット (item currency);
 * returning the vehicle near a terminal refunds the deposit
 * scaled by remaining health. Abandoned / destroyed rentals
 * forfeit the deposit. No time limit.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class VehicleRental {

    private VehicleRental() {
    }

    public static RegistryObject<EntityType<VehicleEntity>> typeOf(
            VehicleEntity.Kind kind) {
        return switch (kind) {
            case BUGGY -> ModEntities.GGO_BUGGY;
            case BIKE -> ModEntities.GGO_BIKE;
            case MECH_HORSE -> ModEntities.GGO_MECH_HORSE;
        };
    }

    public static void openScreen(ServerPlayer player, BlockPos pos) {
        ModNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new ModNetwork.OpenVehicleRentalPacket(pos,
                        countCredits(player)));
    }

    /** action 0 = rent kind, 1 = return nearest own rental. */
    public static void handleAction(ServerPlayer player, int action,
                                    BlockPos pos, int kindOrdinal) {
        ServerLevel level = player.serverLevel();
        if (!level.isLoaded(pos)
                || !level.getBlockState(pos).is(
                        ModBlocks.VEHICLE_RENTAL_TERMINAL.get())
                || player.distanceToSqr(pos.getX() + 0.5,
                        pos.getY() + 0.5, pos.getZ() + 0.5) > 64.0) {
            return;
        }
        if (action == 1) {
            returnVehicle(player, pos);
            return;
        }
        VehicleEntity.Kind[] kinds = VehicleEntity.Kind.values();
        if (kindOrdinal < 0 || kindOrdinal >= kinds.length) {
            return;
        }
        rent(player, pos, kinds[kindOrdinal]);
    }

    private static void rent(ServerPlayer player, BlockPos pos,
                             VehicleEntity.Kind kind) {
        ServerLevel level = player.serverLevel();
        int cost = kind.rentFee() + kind.deposit();
        if (!player.isCreative() && countCredits(player) < cost) {
            message(player, "クレジットが足りない（料金"
                    + kind.rentFee() + "＋保証金" + kind.deposit()
                    + "＝" + cost + "）");
            return;
        }
        BlockPos pad = spawnPad(level, pos);
        if (pad == null) {
            message(player, "出庫スペースがない（周りを空けて）");
            return;
        }
        // One active rental per player, enforced by the
        // persistent registry (unloaded / other-dimension
        // vehicles count too). A rental still near this
        // terminal must be returned first; one left far away
        // is abandoned: deposit forfeited, record replaced,
        // and the old vehicle can no longer be refunded.
        TerminalData data = TerminalData.get(level);
        String playerKey = player.getUUID().toString();
        String existingRecord = data.rentals.get(playerKey);
        VehicleEntity existing = ownRentalNear(player, null, 512.0);
        if (existing != null && existing.distanceToSqr(
                pos.getX() + 0.5, pos.getY() + 0.5,
                pos.getZ() + 0.5) < 4096.0) {
            message(player, "すでに" + existing.kind().label()
                    + "をレンタル中（返却してから借り直して）");
            return;
        }
        VehicleEntity vehicle = typeOf(kind).get().create(level);
        if (vehicle == null) {
            return;
        }
        vehicle.moveTo(pad.getX() + 0.5, pad.getY(),
                pad.getZ() + 0.5, player.getYRot(), 0.0F);
        // Creative rentals pay nothing, so no deposit is
        // recorded (returning one must not mint credits).
        vehicle.setRental(player.getUUID(),
                player.isCreative() ? 0 : kind.deposit());
        if (!level.addFreshEntity(vehicle)) {
            message(player, "出庫に失敗した");
            return;
        }
        if (existing != null) {
            existing.ejectPassengers();
            existing.discard();
        }
        if (existingRecord != null) {
            message(player, "前のレンタルは乗り捨て扱い"
                    + "（保証金は没収）");
        }
        data.rentals.put(playerKey, vehicle.getUUID().toString());
        data.setDirty();
        if (!player.isCreative()) {
            consumeCredits(player, cost);
        }
        level.playSound(null, pad, SoundEvents.IRON_DOOR_OPEN,
                SoundSource.BLOCKS, 0.8F, 1.2F);
        message(player, kind.label() + "をレンタルした（料金"
                + kind.rentFee() + "＋保証金" + kind.deposit()
                + "クレジット、返却で保証金が戻る）");
        openScreen(player, pos);
    }

    /** Clear the registry entry when a rental is destroyed. */
    public static void clearRentalRecord(ServerLevel level,
                                         UUID owner,
                                         UUID vehicleId) {
        TerminalData data = TerminalData.get(level);
        if (vehicleId.toString().equals(
                data.rentals.get(owner.toString()))) {
            data.rentals.remove(owner.toString());
            data.setDirty();
        }
    }

    private static void returnVehicle(ServerPlayer player,
                                      BlockPos pos) {
        VehicleEntity vehicle = ownRentalNear(player, pos, 16.0);
        if (vehicle == null) {
            message(player, "近くに返却できるレンタル車両がない"
                    + "（端末のそばまで乗ってきて）");
            return;
        }
        // Only the vehicle in the registry refunds its
        // deposit; an abandoned-then-replaced rental is
        // recovered with no refund.
        TerminalData data = TerminalData.get(player.serverLevel());
        String playerKey = player.getUUID().toString();
        boolean registered = vehicle.getUUID().toString()
                .equals(data.rentals.get(playerKey));
        int refund = registered ? vehicle.refundForReturn() : 0;
        String label = vehicle.kind().label();
        vehicle.ejectPassengers();
        vehicle.discard();
        if (registered) {
            data.rentals.remove(playerKey);
            data.setDirty();
        }
        if (refund > 0) {
            ItemStack stack = new ItemStack(ModItems.CREDIT.get(),
                    refund);
            if (!player.getInventory().add(stack)
                    && !stack.isEmpty()) {
                player.drop(stack, false);
            }
        }
        player.serverLevel().playSound(null, pos,
                SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.BLOCKS, 0.8F, 1.1F);
        message(player, registered
                ? label + "を返却した（保証金" + refund
                        + "クレジット返金）"
                : label + "を回収した（乗り捨て扱いのため"
                        + "保証金は戻らない）");
        openScreen(player, pos);
    }

    /** Own rental vehicle, optionally within range of a pos. */
    private static VehicleEntity ownRentalNear(ServerPlayer player,
                                               BlockPos near,
                                               double range) {
        AABB box = near != null
                ? new AABB(near).inflate(range)
                : player.getBoundingBox().inflate(range);
        for (VehicleEntity vehicle : player.serverLevel()
                .getEntitiesOfClass(VehicleEntity.class, box,
                        v -> v.isRental()
                                && player.getUUID()
                                        .equals(v.ownerId()))) {
            return vehicle;
        }
        return null;
    }

    /** Clear 3x3-ish pad near the terminal (air + solid floor). */
    private static BlockPos spawnPad(ServerLevel level,
                                     BlockPos terminal) {
        int[][] offsets = {
                {3, 0}, {-3, 0}, {0, 3}, {0, -3},
                {4, 2}, {-4, 2}, {4, -2}, {-4, -2},
                {2, 4}, {-2, 4}, {2, -4}, {-2, -4},
                {5, 0}, {-5, 0}, {0, 5}, {0, -5},
        };
        for (int[] o : offsets) {
            for (int dy = 1; dy >= -2; dy--) {
                BlockPos pad = terminal.offset(o[0], dy, o[1]);
                if (isPad(level, pad)) {
                    return pad;
                }
            }
        }
        return null;
    }

    private static boolean isPad(ServerLevel level, BlockPos pad) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos p = pad.offset(dx, 0, dz);
                if (!level.getBlockState(p).isAir()
                        || !level.getBlockState(p.above()).isAir()
                        || !level.getBlockState(p.below())
                                .isSolidRender(level, p.below())) {
                    return false;
                }
            }
        }
        return level.getEntitiesOfClass(VehicleEntity.class,
                new AABB(pad).inflate(1.5)).isEmpty();
    }

    private static int countCredits(ServerPlayer player) {
        int total = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.CREDIT.get())) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static void consumeCredits(ServerPlayer player, int count) {
        int left = count;
        for (ItemStack stack : player.getInventory().items) {
            if (left <= 0) {
                break;
            }
            if (stack.is(ModItems.CREDIT.get())) {
                int take = Math.min(left, stack.getCount());
                stack.shrink(take);
                left -= take;
            }
        }
    }

    private static void message(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    // ------------------------------------------ Glocken terminal

    /**
     * Place one rental terminal beside the Glocken merchants,
     * once per merchant, into open air only. Recorded in
     * SavedData; if removed it is never replaced (fix495).
     */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 100 != 0
                || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        AABB near = player.getBoundingBox().inflate(32.0);
        var merchants = level.getEntitiesOfClass(
                GgoMerchantEntity.class, near,
                e -> e.isAlive()
                        && e.kind() != GgoMerchantEntity.Kind.ROBOT);
        if (merchants.isEmpty()) {
            return;
        }
        GgoMerchantEntity merchant = merchants.get(0);
        TerminalData data = TerminalData.get(level);
        String key = level.dimension().location() + "|"
                + merchant.getUUID();
        if (data.placed.contains(key)) {
            return;
        }
        BlockPos center = merchant.blockPosition();
        if (findTerminalNear(level, center, 48) != null) {
            data.placed.add(key);
            data.setDirty();
            return;
        }
        BlockPos spot = terminalSpot(level, center);
        if (spot != null) {
            level.setBlock(spot, ModBlocks.VEHICLE_RENTAL_TERMINAL
                    .get().defaultBlockState(), 3);
            data.placed.add(key);
            data.setDirty();
        }
    }

    private static BlockPos findTerminalNear(ServerLevel level,
                                             BlockPos center,
                                             int radius) {
        int minCx = (center.getX() - radius) >> 4;
        int maxCx = (center.getX() + radius) >> 4;
        int minCz = (center.getZ() - radius) >> 4;
        int maxCz = (center.getZ() + radius) >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    continue;
                }
                int x0 = Math.max(center.getX() - radius, cx << 4);
                int x1 = Math.min(center.getX() + radius,
                        (cx << 4) + 15);
                int z0 = Math.max(center.getZ() - radius, cz << 4);
                int z1 = Math.min(center.getZ() + radius,
                        (cz << 4) + 15);
                for (BlockPos pos : BlockPos.betweenClosed(
                        x0, center.getY() - 8, z0,
                        x1, center.getY() + 8, z1)) {
                    if (level.getBlockState(pos).is(ModBlocks
                            .VEHICLE_RENTAL_TERMINAL.get())) {
                        return pos.immutable();
                    }
                }
            }
        }
        return null;
    }

    private static BlockPos terminalSpot(ServerLevel level,
                                         BlockPos center) {
        int[][] offsets = {
                {6, 0}, {-6, 0}, {0, 6}, {0, -6},
                {7, 3}, {-7, 3}, {7, -3}, {-7, -3},
                {3, 7}, {-3, 7}, {3, -7}, {-3, -7},
                {8, 0}, {-8, 0}, {0, 8}, {0, -8},
        };
        BlockPos fallback = null;
        for (int[] o : offsets) {
            BlockPos pos = center.offset(o[0], 0, o[1]);
            if (!level.getBlockState(pos).isAir()
                    || !level.getBlockState(pos.above()).isAir()
                    || !level.getBlockState(pos.below())
                            .isSolidRender(level, pos.below())) {
                continue;
            }
            boolean againstWall = false;
            for (net.minecraft.core.Direction dir
                    : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                BlockPos side = pos.relative(dir);
                BlockState state = level.getBlockState(side);
                if (state.isSolidRender(level, side)) {
                    againstWall = true;
                    break;
                }
            }
            if (againstWall) {
                return pos;
            }
            if (fallback == null) {
                fallback = pos;
            }
        }
        return fallback;
    }

    /** Merchants that already received their terminal. */
    public static class TerminalData extends SavedData {
        private final Set<String> placed = new HashSet<>();
        /** player UUID -> rented vehicle UUID. */
        private final java.util.Map<String, String> rentals =
                new java.util.HashMap<>();

        public static TerminalData get(ServerLevel level) {
            // Overworld storage: terminal placements and the
            // rental registry are shared across dimensions.
            return level.getServer().overworld()
                    .getDataStorage().computeIfAbsent(
                            TerminalData::load, TerminalData::new,
                            "saomod_vehicle_terminals");
        }

        public static TerminalData load(CompoundTag tag) {
            TerminalData data = new TerminalData();
            ListTag list = tag.getList("Placed", Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                data.placed.add(list.getString(i));
            }
            CompoundTag rentals = tag.getCompound("Rentals");
            for (String key : rentals.getAllKeys()) {
                data.rentals.put(key, rentals.getString(key));
            }
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            ListTag list = new ListTag();
            for (String key : placed) {
                list.add(StringTag.valueOf(key));
            }
            tag.put("Placed", list);
            CompoundTag rentals = new CompoundTag();
            this.rentals.forEach(rentals::putString);
            tag.put("Rentals", rentals);
            return tag;
        }
    }
}
