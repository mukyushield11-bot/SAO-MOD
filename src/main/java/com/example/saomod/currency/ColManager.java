package com.example.saomod.currency;

import com.example.saomod.ModBlocks;
import com.example.saomod.ModItems;
import com.example.saomod.SaoMod;
import com.example.saomod.entity.GgoMerchantEntity;
import com.example.saomod.item.ColBagItem;
import com.example.saomod.network.ModNetwork;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * fix490: コル (Col), the SAO-side currency. The balance lives on
 * the player (persistent data, copied on death in ModEvents), so
 * it never takes inventory space. It can be itemised into a
 * コル袋 for handing over / storage, sent directly to a nearby
 * player, and exchanged with GGO credits at the 総督府・両替機
 * (100コル = 1クレジット, both ways, no fee).
 *
 * <p>Every mutation is server-side and re-validated here; the
 * client only sends an action + amount (+ target / machine pos)
 * in ModNetwork.ColActionPacket. Aincrad credit rewards are
 * converted at the drop sites: normal monsters pay the killer
 * directly, bosses split between the players who damaged them,
 * chests hold a コル袋. GGO-side credit income (armed groups,
 * デスガン, Untouchable) is unchanged.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class ColManager {

    public static final String TAG = "saomod_col_balance";
    public static final String HISTORY_TAG = "saomod_col_history";
    public static final long MAX_BALANCE = 999_999_999L;
    public static final long BAG_MAX = 10_000_000L;
    public static final long RATE = 100L; // 100コル = 1クレジット
    public static final double TRANSFER_RANGE = 16.0;
    private static final int HISTORY_MAX = 30;

    /** Boss damage contributors, for the split payout. Keyed by
     *  boss entity UUID; entries are dropped when the boss pays
     *  out or after 10 minutes without damage. */
    private static final Map<UUID, Set<UUID>> CONTRIBUTORS =
            new ConcurrentHashMap<>();
    private static final Map<UUID, Long> CONTRIBUTOR_SEEN =
            new ConcurrentHashMap<>();
    /** Merchant UUID -> known 両替機 position, so the wide
     *  retrofit scan runs once per merchant, not every check. */
    private static final Map<UUID, BlockPos> KNOWN_MACHINES =
            new ConcurrentHashMap<>();

    private ColManager() {}

    // ------------------------------------------------------------ balance

    public static long balance(Player player) {
        return Math.max(0L, Math.min(MAX_BALANCE,
                player.getPersistentData().getLong(TAG)));
    }

    private static void setBalance(ServerPlayer player, long value) {
        player.getPersistentData().putLong(TAG,
                Math.max(0L, Math.min(MAX_BALANCE, value)));
    }

    /** Add Col; returns the amount actually added (cap-clamped).
     *  Positive adds show the bottom-right gain popup. */
    public static long add(ServerPlayer player, long amount,
                           String history) {
        if (amount <= 0) {
            return 0;
        }
        long before = balance(player);
        long added = Math.min(amount, MAX_BALANCE - before);
        if (added <= 0) {
            sync(player, 0);
            return 0;
        }
        setBalance(player, before + added);
        if (history != null) {
            pushHistory(player, "+" + format(added) + " " + history);
        }
        sync(player, added);
        return added;
    }

    /** Spend Col; false (and nothing spent) when short. */
    public static boolean spend(ServerPlayer player, long amount,
                                String history) {
        if (amount <= 0 || balance(player) < amount) {
            return false;
        }
        setBalance(player, balance(player) - amount);
        if (history != null) {
            pushHistory(player, "-" + format(amount) + " " + history);
        }
        sync(player, 0);
        return true;
    }

    public static String format(long value) {
        return String.format("%,d", value);
    }

    // ------------------------------------------------------------ history

    private static void pushHistory(ServerPlayer player, String line) {
        CompoundTag data = player.getPersistentData();
        ListTag list = data.getList(HISTORY_TAG, Tag.TAG_STRING);
        list.add(0, StringTag.valueOf(line));
        while (list.size() > HISTORY_MAX) {
            list.remove(list.size() - 1);
        }
        data.put(HISTORY_TAG, list);
    }

    public static String[] history(Player player) {
        ListTag list = player.getPersistentData()
                .getList(HISTORY_TAG, Tag.TAG_STRING);
        String[] out = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            out[i] = list.getString(i);
        }
        return out;
    }

    // ------------------------------------------------------------ sync

    public static void sync(ServerPlayer player, long gainDelta) {
        ModNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new ModNetwork.ColSyncPacket(balance(player),
                        gainDelta, history(player)));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sync(player, 0);
        }
    }

    @SubscribeEvent
    public static void onRespawn(
            PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sync(player, 0);
        }
    }

    // ------------------------------------------------------------ rewards

    /** Record boss contributors (max HP 300+ counts as boss-class
     *  for the split; normal monsters pay the killer only). */
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || victim instanceof Player
                || victim.getMaxHealth() < 300.0F
                || event.getAmount() <= 0.0F) {
            return;
        }
        ServerPlayer attacker = resolvePlayer(
                event.getSource().getEntity());
        if (attacker == null) {
            attacker = resolvePlayer(
                    event.getSource().getDirectEntity());
        }
        if (attacker == null) {
            return;
        }
        CONTRIBUTORS.computeIfAbsent(victim.getUUID(),
                k -> ConcurrentHashMap.newKeySet())
                .add(attacker.getUUID());
        CONTRIBUTOR_SEEN.put(victim.getUUID(),
                (long) victim.level().getServer().getTickCount());
    }

    private static ServerPlayer resolvePlayer(Entity entity) {
        if (entity instanceof ServerPlayer player) {
            return player;
        }
        if (entity instanceof Projectile projectile
                && projectile.getOwner() instanceof ServerPlayer p) {
            return p;
        }
        if (entity instanceof TamableAnimal tame
                && tame.getOwner() instanceof ServerPlayer p) {
            return p;
        }
        return null;
    }

    private static ServerPlayer killerOf(LivingEntity victim,
                                         net.minecraft.world.damagesource
                                                 .DamageSource source) {
        ServerPlayer killer = resolvePlayer(source.getEntity());
        if (killer == null) {
            killer = resolvePlayer(source.getDirectEntity());
        }
        if (killer == null
                && victim.getKillCredit() instanceof ServerPlayer p) {
            killer = p;
        }
        return killer;
    }

    /**
     * Aincrad reward conversion: a drop that used to be
     * {@code credits} credit items now pays credits x 100 Col.
     * Normal monsters pay the killer; bosses split evenly between
     * recorded contributors still online in the same level
     * (remainder to the killer). With nobody to pay (environment
     * kill), a コル袋 drops instead so the reward is not lost.
     */
    public static void rewardFromCredits(
            LivingEntity victim,
            net.minecraft.world.damagesource.DamageSource source,
            long credits, boolean boss) {
        if (credits <= 0 || victim.level().isClientSide) {
            return;
        }
        long total = credits * RATE;
        ServerPlayer killer = killerOf(victim, source);
        if (!boss) {
            if (killer != null) {
                payOrDrop(killer, total, "討伐報酬");
            } else {
                dropBag(victim, total);
            }
            return;
        }
        Set<UUID> ids = CONTRIBUTORS.remove(victim.getUUID());
        CONTRIBUTOR_SEEN.remove(victim.getUUID());
        List<ServerPlayer> party = new ArrayList<>();
        if (ids != null && victim.level() instanceof ServerLevel level) {
            for (UUID id : ids) {
                Entity e = level.getEntity(id);
                if (e instanceof ServerPlayer p && p.isAlive()
                        && !p.isSpectator()) {
                    party.add(p);
                }
            }
        }
        if (party.isEmpty() && killer != null) {
            party.add(killer);
        }
        if (party.isEmpty()) {
            dropBag(victim, total);
            return;
        }
        long share = total / party.size();
        long remainder = total - share * party.size();
        // Remainder goes to the killer when they are in the
        // party, otherwise to the first contributor, so it is
        // never lost when the finisher was not a contributor.
        ServerPlayer remainderTo = party.contains(killer)
                ? killer : party.get(0);
        for (ServerPlayer p : party) {
            long amount = share + (p == remainderTo ? remainder : 0);
            if (amount > 0) {
                payOrDrop(p, amount, "ボス報酬（山分け）");
            }
        }
    }

    /** Pay into the balance; whatever the balance cap cannot
     *  hold drops as a コル袋 at the player's feet instead of
     *  vanishing. */
    private static void payOrDrop(ServerPlayer player, long amount,
                                  String history) {
        long added = add(player, amount, history);
        long left = amount - added;
        while (left > 0) {
            long chunk = Math.min(left, BAG_MAX);
            player.spawnAtLocation(ColBagItem.create(chunk));
            left -= chunk;
        }
        if (left < amount && added < amount) {
            message(player, "残高上限のため"
                    + format(amount - added)
                    + "コルはコル袋で落とした");
        }
    }

    private static void dropBag(LivingEntity victim, long amount) {
        long left = amount;
        while (left > 0) {
            long chunk = Math.min(left, BAG_MAX);
            victim.spawnAtLocation(ColBagItem.create(chunk));
            left -= chunk;
        }
    }

    /** Chest loot: a コル袋 worth credits x 100. */
    public static ItemStack chestBag(long credits) {
        return ColBagItem.create(
                Math.max(1L, Math.min(BAG_MAX, credits * RATE)));
    }

    // ------------------------------------------------------------ actions

    public enum Action {
        ITEMIZE, TRANSFER,
        EXCHANGE_COL_TO_CREDIT, EXCHANGE_CREDIT_TO_COL
    }

    /** Server entry for ModNetwork.ColActionPacket. */
    public static void handleAction(ServerPlayer player, int actionId,
                                    long amount, UUID targetId,
                                    BlockPos machinePos) {
        Action[] actions = Action.values();
        if (actionId < 0 || actionId >= actions.length) {
            return;
        }
        switch (actions[actionId]) {
            case ITEMIZE -> itemize(player, amount);
            case TRANSFER -> transfer(player, amount, targetId);
            case EXCHANGE_COL_TO_CREDIT ->
                    exchange(player, amount, true, machinePos);
            case EXCHANGE_CREDIT_TO_COL ->
                    exchange(player, amount, false, machinePos);
        }
    }

    private static void itemize(ServerPlayer player, long amount) {
        if (amount <= 0 || amount > BAG_MAX) {
            message(player, "コル袋は1〜" + format(BAG_MAX)
                    + "コルまで");
            return;
        }
        if (balance(player) < amount) {
            message(player, "コルが足りない（残高 "
                    + format(balance(player)) + "コル）");
            return;
        }
        if (player.getInventory().getFreeSlot() < 0) {
            message(player, "インベントリに空きがない");
            return;
        }
        if (!spend(player, amount, "コル袋にアイテム化")) {
            return;
        }
        ItemStack bag = ColBagItem.create(amount);
        if (!player.getInventory().add(bag)) {
            // Should not happen (free slot checked); refund rather
            // than dropping the bag on the ground.
            add(player, amount, "アイテム化失敗（返金）");
            message(player, "インベントリに空きがない");
            return;
        }
        player.level().playSound(null, player.blockPosition(),
                SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.PLAYERS, 0.7F, 1.2F);
        message(player, format(amount) + "コルのコル袋を作った");
    }

    private static void transfer(ServerPlayer player, long amount,
                                 UUID targetId) {
        if (amount <= 0 || targetId == null
                || targetId.equals(player.getUUID())) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level)
                || !(level.getEntity(targetId)
                        instanceof ServerPlayer target)
                || !target.isAlive() || target.isSpectator()
                || player.distanceToSqr(target)
                        > TRANSFER_RANGE * TRANSFER_RANGE) {
            message(player, "送金先が近くにいない（16m以内）");
            return;
        }
        if (balance(player) < amount) {
            message(player, "コルが足りない（残高 "
                    + format(balance(player)) + "コル）");
            return;
        }
        if (balance(target) + amount > MAX_BALANCE) {
            message(player, "相手の残高上限を超える");
            return;
        }
        String targetName = target.getGameProfile().getName();
        String senderName = player.getGameProfile().getName();
        if (!spend(player, amount, targetName + "へ送金")) {
            return;
        }
        add(target, amount, senderName + "から受取");
        message(player, targetName + "へ" + format(amount)
                + "コル送った");
        target.displayClientMessage(Component.literal(
                senderName + "から" + format(amount)
                        + "コル受け取った"), true);
    }

    private static void exchange(ServerPlayer player, long amount,
                                 boolean colToCredit,
                                 BlockPos machinePos) {
        // The machine must actually be there and in reach.
        // Distance is checked before touching the block, so a
        // forged packet cannot make the server load far chunks.
        if (machinePos == null
                || player.distanceToSqr(machinePos.getX() + 0.5,
                        machinePos.getY() + 0.5,
                        machinePos.getZ() + 0.5) > 64.0
                || !player.level().isLoaded(machinePos)
                || !player.level().getBlockState(machinePos)
                        .is(ModBlocks.COL_EXCHANGE_MACHINE.get())) {
            message(player, "両替機のそばで操作して");
            return;
        }
        if (amount <= 0) {
            return;
        }
        if (colToCredit) {
            long credits = Math.min(amount,
                    balance(player) / RATE);
            credits = Math.min(credits, creditCapacity(player));
            if (credits <= 0) {
                message(player, balance(player) < RATE
                        ? "100コル未満は両替できない（端数は残高に残る）"
                        : "インベントリにクレジットの空きがない");
                return;
            }
            if (!spend(player, credits * RATE,
                    "両替機でクレジットへ")) {
                return;
            }
            ItemStack stack = new ItemStack(
                    ModItems.CREDIT.get(), (int) credits);
            player.getInventory().add(stack);
            if (!stack.isEmpty()) {
                // Capacity was checked, but refund any part that
                // still did not fit rather than losing it.
                long refund = stack.getCount() * RATE;
                add(player, refund, "両替失敗（返金）");
                credits -= stack.getCount();
                if (credits <= 0) {
                    message(player, "インベントリに空きがない");
                    return;
                }
            }
            message(player, format(credits * RATE) + "コル → "
                    + format(credits) + "クレジット");
        } else {
            long credits = Math.min(amount, countCredits(player));
            credits = Math.min(credits,
                    (MAX_BALANCE - balance(player)) / RATE);
            if (credits <= 0) {
                message(player, countCredits(player) <= 0
                        ? "クレジットを持っていない"
                        : "コル残高が上限");
                return;
            }
            consumeCredits(player, (int) credits);
            add(player, credits * RATE, "両替機でクレジットから");
            message(player, format(credits) + "クレジット → "
                    + format(credits * RATE) + "コル");
        }
        player.level().playSound(null, machinePos,
                SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.BLOCKS, 0.8F, 1.0F);
        sync(player, 0);
    }

    private static long countCredits(Player player) {
        long total = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.CREDIT.get())) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /** How many more plain (untagged) credit items fit. Tagged
     *  or renamed credit stacks cannot merge with fresh ones,
     *  so they do not count as space. */
    private static long creditCapacity(Player player) {
        int slotMax = Math.min(
                ModItems.CREDIT.get().getMaxStackSize(
                        new ItemStack(ModItems.CREDIT.get())),
                player.getInventory().getMaxStackSize());
        long capacity = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.isEmpty()) {
                capacity += slotMax;
            } else if (stack.is(ModItems.CREDIT.get())
                    && !stack.hasTag()) {
                capacity += Math.max(0, Math.min(slotMax,
                        stack.getMaxStackSize())
                        - stack.getCount());
            }
        }
        return capacity;
    }

    private static void consumeCredits(Player player, int count) {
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
        sync(player, 0);
    }

    // ------------------------------------------------- Glocken retrofit

    /**
     * Keep one 総督府・両替機 beside the Glocken merchants, the
     * same retrofit pattern as シノン (GgoCustomize): checked
     * every 5 seconds per player, placed only into open air on a
     * solid floor near a counter merchant, so already-generated
     * cities get one without regenerating. If it is removed, a
     * replacement appears on a later visit.
     */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 100 != 0
                || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        // Prune stale contributor entries occasionally.
        if (player.tickCount % 12000 == 0) {
            long now = level.getServer().getTickCount();
            CONTRIBUTOR_SEEN.entrySet().removeIf(e -> {
                if (now - e.getValue() > 12000L) {
                    CONTRIBUTORS.remove(e.getKey());
                    return true;
                }
                return false;
            });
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
        BlockPos center = merchant.blockPosition();
        BlockPos known = KNOWN_MACHINES.get(merchant.getUUID());
        if (known != null && level.isLoaded(known)
                && level.getBlockState(known).is(
                        ModBlocks.COL_EXCHANGE_MACHINE.get())) {
            return;
        }
        BlockPos found = findMachineNear(level, center, 48);
        if (found != null) {
            KNOWN_MACHINES.put(merchant.getUUID(), found);
            return;
        }
        BlockPos spot = machineSpot(level, center);
        if (spot != null) {
            level.setBlock(spot, ModBlocks.COL_EXCHANGE_MACHINE.get()
                    .defaultBlockState(), 3);
            KNOWN_MACHINES.put(merchant.getUUID(), spot);
        }
    }

    /** Scan loaded chunks only, so the retrofit check never
     *  forces far chunks to load. */
    private static BlockPos findMachineNear(ServerLevel level,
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
                    if (level.getBlockState(pos).is(
                            ModBlocks.COL_EXCHANGE_MACHINE.get())) {
                        return pos.immutable();
                    }
                }
            }
        }
        return null;
    }

    /** Open floor spot near the merchant, preferring a spot with
     *  a solid neighbour (against a wall / counter) so the
     *  machine does not block the walkway. */
    private static BlockPos machineSpot(ServerLevel level,
                                        BlockPos center) {
        int[][] offsets = {
                {3, 0}, {-3, 0}, {0, 3}, {0, -3},
                {4, 2}, {-4, 2}, {4, -2}, {-4, -2},
                {2, 4}, {-2, 4}, {2, -4}, {-2, -4},
                {5, 0}, {-5, 0}, {0, 5}, {0, -5},
                {6, 3}, {-6, 3}, {6, -3}, {-6, -3},
        };
        BlockPos fallback = null;
        for (int[] o : offsets) {
            BlockPos pos = center.offset(o[0], 0, o[1]);
            // Air only: never overwrite grass, redstone, or any
            // other existing block.
            if (!level.getBlockState(pos).isAir()) {
                continue;
            }
            if (!level.getBlockState(pos.below())
                    .isSolidRender(level, pos.below())) {
                continue;
            }
            if (!level.getBlockState(pos.above()).isAir()) {
                continue;
            }
            boolean againstWall = false;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos side = pos.relative(dir);
                if (level.getBlockState(side)
                        .isSolidRender(level, side)) {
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
}
