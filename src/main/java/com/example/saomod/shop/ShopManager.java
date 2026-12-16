package com.example.saomod.shop;

import com.example.saomod.ImmortalObject;
import com.example.saomod.ModBlocks;
import com.example.saomod.SaoMod;
import com.example.saomod.WeaponCategories;
import com.example.saomod.aincrad.Aincrad;
import com.example.saomod.block.ShopFlagBlockEntity;
import com.example.saomod.block.WeaponDisplayBlock;
import com.example.saomod.block.WeaponDisplayBlockEntity;
import com.example.saomod.currency.ColManager;
import com.example.saomod.equipment.EquipmentData;
import com.example.saomod.network.ModNetwork;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * fix492: player shops (店旗). A hanging shop flag owns a
 * rectangular range (max 100x100, height 32); priced displays
 * (fix491) inside it that belong to the flag owner are stock.
 * Other players buy by right-clicking a display (confirm
 * screen, server re-validates price/stock/balance atomically);
 * NPC customers visit in the daytime and buy with a probability
 * driven by price vs market estimate, so overpriced stock
 * barely sells and bargains go fast. Nearby open shops raise
 * each other's footfall (shopping-street simulation, capped
 * x2.5); empty flags do not count and one owner's extra flags
 * count with diminishing returns. Anti-abuse: only the owner's
 * own displays sell, price 0 / reserved slots never sell, NPC
 * sales are capped per owner per day (more flags raise the cap
 * slowly) with a customer budget cap, sealed/unreachable stock
 * does not sell to NPCs, offline sales only happen while the
 * chunk is loaded and the Col waits in the flag until the
 * owner returns. All numbers are placeholders.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class ShopManager {

    public static final long MAX_PRICE = 100_000_000L;
    private static final double CLUSTER_RADIUS = 48.0;
    private static final long NPC_BUDGET_MIN = 5_000L;
    private static final long NPC_BUDGET_MAX = 60_000L;

    /** Loaded flags per dimension, keyed by position. */
    private static final Map<ResourceKey<Level>,
            Map<BlockPos, ShopFlagBlockEntity>> FLAGS =
            new ConcurrentHashMap<>();

    private record Listing(WeaponDisplayBlockEntity display, int slot,
                           ItemStack stack, long price) {}

    private static final class Customer {
        UUID entityId;
        ResourceKey<Level> dimension;
        BlockPos flagPos;
        Listing target;
        long deadline;
        long budget;
        boolean evaluated;
    }

    private static final Map<UUID, Customer> CUSTOMERS =
            new ConcurrentHashMap<>();

    private ShopManager() {}

    // ------------------------------------------------------------ registry

    public static void register(ShopFlagBlockEntity flag) {
        if (flag.getLevel() == null
                || flag.getLevel().isClientSide) {
            return;
        }
        FLAGS.computeIfAbsent(flag.getLevel().dimension(),
                k -> new ConcurrentHashMap<>())
                .put(flag.getBlockPos(), flag);
    }

    public static void unregister(ShopFlagBlockEntity flag) {
        if (flag.getLevel() == null) {
            return;
        }
        Map<BlockPos, ShopFlagBlockEntity> map =
                FLAGS.get(flag.getLevel().dimension());
        if (map != null) {
            map.remove(flag.getBlockPos(), flag);
        }
    }

    private static List<ShopFlagBlockEntity> flagsIn(ServerLevel level) {
        Map<BlockPos, ShopFlagBlockEntity> map =
                FLAGS.get(level.dimension());
        if (map == null) {
            return List.of();
        }
        List<ShopFlagBlockEntity> out = new ArrayList<>();
        map.entrySet().removeIf(e -> e.getValue().isRemoved()
                || !(level.getBlockState(e.getKey()).getBlock()
                        instanceof com.example.saomod.block
                                .ShopFlagBlock));
        out.addAll(map.values());
        return out;
    }

    // ------------------------------------------------------------ listings

    /** Priced, unreserved stock of this flag (owner's displays
     *  inside the range). Scans loaded chunks' block entities,
     *  never the whole 100x100x32 volume. */
    private static List<Listing> listings(ServerLevel level,
                                          ShopFlagBlockEntity flag) {
        List<Listing> out = new ArrayList<>();
        if (flag.owner() == null) {
            return out;
        }
        BlockPos min = flag.minPos();
        BlockPos max = flag.maxPos();
        int minCx = min.getX() >> 4;
        int maxCx = max.getX() >> 4;
        int minCz = min.getZ() >> 4;
        int maxCz = max.getZ() >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    continue;
                }
                LevelChunk chunk = level.getChunk(cx, cz);
                for (var be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof WeaponDisplayBlockEntity d)
                            || d.isExtension()
                            || !flag.contains(d.getBlockPos())
                            || d.owner() == null
                            || !d.owner().equals(flag.owner())) {
                        continue;
                    }
                    for (int slot = 0; slot < d.slotCount(); slot++) {
                        ItemStack stack = d.getItem(slot);
                        long price = d.price(slot);
                        if (!stack.isEmpty() && price > 0
                                && !d.reserved(slot)) {
                            out.add(new Listing(d, slot, stack.copy(), price));
                        }
                    }
                }
            }
        }
        return out;
    }

    /** The shop a display belongs to: nearest confirmed flag of
     *  the display owner whose range contains it. */
    @Nullable
    public static ShopFlagBlockEntity shopFor(
            ServerLevel level, WeaponDisplayBlockEntity display) {
        if (display.owner() == null) {
            return null;
        }
        ShopFlagBlockEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (ShopFlagBlockEntity flag : flagsIn(level)) {
            if (!flag.confirmed() || flag.owner() == null
                    || !flag.owner().equals(display.owner())
                    || !flag.contains(display.getBlockPos())) {
                continue;
            }
            double dist = flag.getBlockPos()
                    .distSqr(display.getBlockPos());
            if (dist < bestDist) {
                bestDist = dist;
                best = flag;
            }
        }
        return best;
    }

    // ------------------------------------------------------------ market

    /**
     * Market estimate in Col (placeholder numbers): attack power,
     * rarity, 神器/ユニーク premium, plus level, enchantments,
     * remaining durability, stack count, and a deterministic
     * daily +-10% drift per item kind.
     */
    public static long marketValue(ServerLevel level, ItemStack stack) {
        if (stack.isEmpty()) {
            return 0L;
        }
        double attack = 0.0;
        var mods = stack.getAttributeModifiers(EquipmentSlot.MAINHAND)
                .get(Attributes.ATTACK_DAMAGE);
        if (mods != null) {
            for (var mod : mods) {
                attack += mod.getAmount();
            }
        }
        double base = switch (stack.getRarity()) {
            case COMMON -> 600.0;
            case UNCOMMON -> 1_800.0;
            case RARE -> 6_000.0;
            case EPIC -> 20_000.0;
        };
        double value = base + attack * attack * 90.0
                + Math.max(0.0, attack) * 220.0;
        if (WeaponCategories.isUniqueItem(stack)) {
            value = Math.max(value, 180_000.0);
        }
        if (WeaponCategories.isShinki(stack)) {
            value = Math.max(value, 900_000.0);
        }
        int plus = EquipmentData.enhanceLevel(stack);
        value *= 1.0 + plus * 0.03;
        int enchLevels = 0;
        for (int lvl : EnchantmentHelper.getEnchantments(stack)
                .values()) {
            enchLevels += lvl;
        }
        value *= 1.0 + enchLevels * 0.08;
        if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
            double remain = 1.0 - (double) stack.getDamageValue()
                    / stack.getMaxDamage();
            value *= 0.35 + 0.65 * remain;
        }
        value *= Math.max(1, stack.getCount());
        // Daily drift, deterministic per item kind + day.
        ResourceLocation id = ForgeRegistries.ITEMS
                .getKey(stack.getItem());
        long day = level.getDayTime() / 24000L;
        long hash = (id == null ? 0 : id.toString().hashCode())
                * 31L + day * 2654435761L;
        double drift = 0.90 + ((hash >>> 8) % 1000) / 1000.0 * 0.20;
        return Math.max(1L, Math.round(value * drift));
    }

    /** Purchase probability for one appraisal, by price/market
     *  ratio. Anchor points from the approved preview:
     *  x0.5=89% x0.8=66% x1.0=44% x1.3=17% x1.6=5% x2.0=1%. */
    public static double buyProbability(double ratio) {
        double[][] pts = {
                {0.30, 0.95}, {0.50, 0.89}, {0.80, 0.66},
                {1.00, 0.44}, {1.30, 0.17}, {1.60, 0.05},
                {2.00, 0.01}, {3.00, 0.002}};
        if (ratio <= pts[0][0]) {
            return pts[0][1];
        }
        for (int i = 1; i < pts.length; i++) {
            if (ratio <= pts[i][0]) {
                double t = (Math.log(ratio) - Math.log(pts[i - 1][0]))
                        / (Math.log(pts[i][0])
                                - Math.log(pts[i - 1][0]));
                return pts[i - 1][1]
                        + t * (pts[i][1] - pts[i - 1][1]);
            }
        }
        return 0.001;
    }

    // ------------------------------------------------------------ footfall

    /**
     * Shopping-street multiplier: open, stocked shops within 48
     * blocks count with weight by stock/variety; empty flags
     * count 0; the same owner's extra flags diminish. Result
     * 1.00 (alone) .. 2.50 (busy street).
     */
    public static double footfall(ServerLevel level,
                                  ShopFlagBlockEntity self) {
        double effective = 0.0;
        Map<UUID, Integer> perOwner = new HashMap<>();
        List<ShopFlagBlockEntity> near = new ArrayList<>();
        for (ShopFlagBlockEntity flag : flagsIn(level)) {
            if (!flag.open()) {
                continue;
            }
            if (flag.getBlockPos().distSqr(self.getBlockPos())
                    > CLUSTER_RADIUS * CLUSTER_RADIUS
                    && flag != self) {
                continue;
            }
            near.add(flag);
        }
        // Self first so its own weight is never diminished.
        near.sort((a, b) -> Boolean.compare(b == self, a == self));
        for (ShopFlagBlockEntity flag : near) {
            List<Listing> stock = listings(level, flag);
            if (stock.isEmpty()) {
                continue;
            }
            Set<ResourceLocation> kinds = new HashSet<>();
            for (Listing l : stock) {
                kinds.add(ForgeRegistries.ITEMS
                        .getKey(l.stack().getItem()));
            }
            double weight = Math.min(1.0,
                    0.45 + 0.11 * stock.size()
                            + 0.06 * kinds.size());
            int nth = perOwner.merge(flag.owner(), 1, Integer::sum);
            if (flag != self && nth > 1) {
                weight *= Math.pow(0.55, nth - 1);
            }
            effective += weight;
        }
        if (effective <= 1.0) {
            return 1.0;
        }
        return Math.min(2.50,
                1.0 + 0.42 * Math.log1p(effective - 1.0) * 2.0);
    }

    /** Location base: town safe zone > near other players'
     *  builds (any stocked neighbour handled by footfall) >
     *  wilderness. Aincrad dungeon floors are poor ground. */
    private static double locationBase(ServerLevel level,
                                       ShopFlagBlockEntity flag) {
        if (Aincrad.isAincrad(level)) {
            // Reuse the safe-zone test through a throwaway check
            // on the flag position via a nearby player is not
            // possible; approximate with dimension + day: towns
            // are where players cluster, handled by footfall.
            return 0.85;
        }
        return 1.0;
    }

    // ------------------------------------------------------------ edit / confirm

    public static void beginEdit(ServerPlayer player,
                                 ShopFlagBlockEntity flag) {
        if (flag.editingBy() != null
                && !flag.editingBy().equals(player.getUUID())) {
            player.displayClientMessage(Component.literal(
                    "他の人が設定中"), true);
            return;
        }
        flag.beginEdit(player.getUUID());
        ServerLevel level = player.serverLevel();
        int stock = listings(level, flag).size();
        double foot = flag.openFlag() && flag.confirmed()
                ? footfall(level, flag) : 1.0;
        ModNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new ModNetwork.OpenShopFlagPacket(
                        flag.getBlockPos(), flag.shopName(),
                        flag.color(), flag.extents(),
                        flag.openFlag(), flag.confirmed(),
                        (int) Math.round(foot * 100.0), stock));
    }

    /** Client -> server shop actions (see ModNetwork). */
    public static void handleAction(ServerPlayer player, int action,
                                    BlockPos pos, int slot,
                                    long amount, int[] extents,
                                    String name, boolean open) {
        ServerLevel level = player.serverLevel();
        if (pos == null
                || player.distanceToSqr(pos.getX() + 0.5,
                        pos.getY() + 0.5, pos.getZ() + 0.5) > 256.0
                || !level.isLoaded(pos)) {
            return;
        }
        switch (action) {
            case 0 -> confirm(player, level, pos, extents, name, open);
            case 1 -> cancel(player, level, pos);
            case 2 -> setPrice(player, level, pos, slot, amount);
            case 3 -> buy(player, level, pos, slot, amount, name);
            default -> { }
        }
    }

    private static void confirm(ServerPlayer player, ServerLevel level,
                                BlockPos pos, int[] extents,
                                String name, boolean open) {
        if (!(level.getBlockEntity(pos)
                instanceof ShopFlagBlockEntity flag)
                || flag.owner() == null
                || !flag.owner().equals(player.getUUID())
                || extents == null || extents.length != 6) {
            return;
        }
        // Validate totals before applying anything.
        int w = extents[0], e = extents[1], n = extents[2],
                s = extents[3], u = extents[4], d = extents[5];
        if (w < 0 || e < 0 || n < 0 || s < 0
                || w > 99 || e > 99 || n > 99 || s > 99
                || u < 0 || d < 0 || u > 31 || d > 31
                || w + e + 1 > ShopFlagBlockEntity.MAX_WIDTH
                || n + s + 1 > ShopFlagBlockEntity.MAX_WIDTH
                || u + d + 1 > ShopFlagBlockEntity.MAX_HEIGHT) {
            message(player, "範囲は東西・南北とも合計100まで、"
                    + "高さは合計32まで");
            return;
        }
        BlockPos min = pos.offset(-w, -d, -n);
        BlockPos max = pos.offset(e, u, s);
        // Unloaded chunks cannot be checked: refuse rather than
        // force-loading a 100x100 area.
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
            for (int cz = min.getZ() >> 4;
                    cz <= max.getZ() >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    message(player, "範囲内に未読込チャンクがある。"
                            + "近づいて読み込ませてから確定して");
                    return;
                }
            }
        }
        int immortal = 0;
        BlockPos firstImmortal = null;
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            var state = level.getBlockState(p);
            if (ImmortalObject.isImmortal(level, p, state)) {
                immortal++;
                if (firstImmortal == null) {
                    firstImmortal = p.immutable();
                }
            }
        }
        if (immortal > 0) {
            message(player, "範囲内に破壊不能ブロックが" + immortal
                    + "個あるため確定できない（例: "
                    + firstImmortal.getX() + ", "
                    + firstImmortal.getY() + ", "
                    + firstImmortal.getZ() + "）");
            return;
        }
        flag.setExtents(extents);
        if (name != null && !name.isBlank()) {
            flag.setShopName(name.trim());
        }
        flag.setConfirmed(true);
        flag.setOpen(open);
        flag.endEdit(true);
        level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(),
                SoundSource.BLOCKS, 0.7F, 1.1F);
        message(player, "「" + flag.shopName() + "」"
                + (open ? "開店した" : "範囲を確定した（閉店中）")
                + "。展示にコル袋を持って右クリックで値付けできる");
    }

    private static void cancel(ServerPlayer player, ServerLevel level,
                               BlockPos pos) {
        if (level.getBlockEntity(pos)
                instanceof ShopFlagBlockEntity flag
                && flag.editingBy() != null
                && flag.editingBy().equals(player.getUUID())) {
            flag.endEdit(false);
        }
    }

    // ------------------------------------------------------------ pricing / buying

    /** Owner right-clicked a display holding a コル袋. */
    public static void openPriceScreen(ServerPlayer player,
                                       WeaponDisplayBlockEntity display,
                                       int slot) {
        ItemStack stack = display.getItem(slot);
        if (stack.isEmpty()) {
            player.displayClientMessage(Component.literal(
                    "空の展示には値付けできない"), true);
            return;
        }
        ServerLevel level = player.serverLevel();
        ShopFlagBlockEntity shop = shopFor(level, display);
        ModNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new ModNetwork.OpenShopPricePacket(
                        display.getBlockPos(), slot, 0,
                        stack.getHoverName().getString(),
                        display.price(slot),
                        marketValue(level, stack),
                        ColManager.balance(player),
                        shop == null ? "" : shop.shopName()));
    }

    /** Non-owner right-clicked a priced display. */
    public static boolean openBuyScreen(ServerPlayer player,
                                        WeaponDisplayBlockEntity display,
                                        int slot) {
        ServerLevel level = player.serverLevel();
        ShopFlagBlockEntity shop = shopFor(level, display);
        if (shop == null || display.price(slot) <= 0
                || display.getItem(slot).isEmpty()
                || display.reserved(slot)) {
            return false;
        }
        if (!shop.open()) {
            player.displayClientMessage(Component.literal(
                    "「" + shop.shopName() + "」は閉店中"), true);
            return true;
        }
        ItemStack stack = display.getItem(slot);
        ModNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new ModNetwork.OpenShopPricePacket(
                        display.getBlockPos(), slot, 1,
                        stack.getHoverName().getString(),
                        display.price(slot),
                        marketValue(level, stack),
                        ColManager.balance(player),
                        shop.shopName()));
        return true;
    }

    private static void setPrice(ServerPlayer player, ServerLevel level,
                                 BlockPos pos, int slot, long price) {
        if (!(level.getBlockEntity(pos)
                instanceof WeaponDisplayBlockEntity display)
                || display.isExtension()
                || display.owner() == null
                || !display.owner().equals(player.getUUID())
                || slot < 0 || slot >= display.slotCount()
                || display.getItem(slot).isEmpty()
                || display.reserved(slot)) {
            return;
        }
        long clamped = Math.max(0L, Math.min(MAX_PRICE, price));
        display.setPrice(slot, clamped);
        message(player, clamped <= 0
                ? "値付けを外した（販売対象外）"
                : display.getItem(slot).getHoverName().getString()
                        + " を " + ColManager.format(clamped)
                        + "コルで販売中（相場目安 "
                        + ColManager.format(marketValue(level,
                                display.getItem(slot))) + "コル）");
    }

    private static void buy(ServerPlayer player, ServerLevel level,
                            BlockPos pos, int slot,
                            long expectedPrice, String expectedName) {
        if (!(level.getBlockEntity(pos)
                instanceof WeaponDisplayBlockEntity display)
                || display.isExtension()
                || slot < 0 || slot >= display.slotCount()) {
            return;
        }
        ShopFlagBlockEntity shop = shopFor(level, display);
        ItemStack stack = display.getItem(slot);
        long price = display.price(slot);
        // Atomic re-validation: stock, price and shop state must
        // still match what the confirm screen showed.
        if (shop == null || !shop.open() || stack.isEmpty()
                || price <= 0 || price != expectedPrice
                || (expectedName != null && !expectedName.isEmpty()
                        && !expectedName.equals(
                                stack.getHoverName().getString()))
                || display.reserved(slot)
                || display.owner() == null
                || display.owner().equals(player.getUUID())) {
            message(player, "その品はもう買えない");
            return;
        }
        if (ColManager.balance(player) < price) {
            message(player, "コルが足りない（残高 "
                    + ColManager.format(ColManager.balance(player))
                    + "コル）");
            return;
        }
        if (!ColManager.spend(player, price,
                "「" + shop.shopName() + "」で購入")) {
            return;
        }
        ItemStack bought = stack.copy();
        display.setItem(slot, ItemStack.EMPTY);
        payOwner(level, shop, price,
                stack.getHoverName().getString());
        if (!player.getInventory().add(bought)) {
            player.drop(bought, false);
        }
        level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.BLOCKS, 0.8F, 1.2F);
        message(player, bought.getHoverName().getString() + " を "
                + ColManager.format(price) + "コルで買った");
    }

    private static void payOwner(ServerLevel level,
                                 ShopFlagBlockEntity shop, long amount,
                                 String itemName) {
        ServerPlayer owner = shop.owner() == null ? null
                : level.getServer().getPlayerList()
                        .getPlayer(shop.owner());
        if (owner != null) {
            long added = ColManager.add(owner, amount,
                    "店の売上（" + itemName + "）");
            if (added < amount) {
                shop.addPendingCol(amount - added);
            }
            owner.displayClientMessage(Component.literal(
                    "「" + shop.shopName() + "」で " + itemName
                            + " が " + ColManager.format(amount)
                            + "コルで売れた"), false);
        } else {
            shop.addPendingCol(amount);
        }
    }

    private static void payPending(ServerLevel level,
                                   ShopFlagBlockEntity flag) {
        if (flag.pendingCol() <= 0 || flag.owner() == null) {
            return;
        }
        ServerPlayer owner = level.getServer().getPlayerList()
                .getPlayer(flag.owner());
        if (owner == null) {
            return;
        }
        long amount = flag.pendingCol();
        long added = ColManager.add(owner, amount, "店の売上（留守中）");
        if (added >= amount) {
            flag.clearPendingCol();
            owner.displayClientMessage(Component.literal(
                    "留守中の売上 " + ColManager.format(amount)
                            + "コルを受け取った"), false);
        } else if (added > 0) {
            flag.clearPendingCol();
            flag.addPendingCol(amount - added);
        }
    }

    // ------------------------------------------------------------ NPC customers

    /** Per-flag server tick (throttled inside). */
    public static void tickFlag(ServerLevel level,
                                ShopFlagBlockEntity flag) {
        long now = level.getGameTime();
        // Stagger by position so a street of flags does not all
        // scan on the same tick.
        if ((now + flag.getBlockPos().hashCode()) % 40 != 0) {
            return;
        }
        register(flag);
        // Abandoned edit session (disconnect / crash): restore.
        if (flag.editingBy() != null
                && level.getServer().getPlayerList()
                        .getPlayer(flag.editingBy()) == null) {
            flag.endEdit(false);
        }
        payPending(level, flag);
        if (!flag.open() || !level.isDay()) {
            return;
        }
        long day = level.getDayTime() / 24000L;
        flag.resetNpcDay(day);
        if (now < flag.nextCustomerTick()
                || hasCustomer(level, flag.getBlockPos())) {
            return;
        }
        List<Listing> stock = listings(level, flag);
        if (stock.isEmpty()
                || npcSoldByOwnerToday(level, flag, day)
                        >= npcDailyCap(level, flag)) {
            flag.setNextCustomerTick(now + 2400L);
            return;
        }
        double foot = footfall(level, flag);
        double interval = 9000.0 / Math.max(0.2,
                foot * locationBase(level, flag));
        interval *= 0.7 + level.random.nextDouble() * 0.6;
        flag.setNextCustomerTick(now
                + Math.max(1200L, Math.min(24000L,
                        Math.round(interval))));
        spawnCustomer(level, flag, stock);
    }

    private static boolean hasCustomer(ServerLevel level,
                                       BlockPos flagPos) {
        for (Customer c : CUSTOMERS.values()) {
            if (c.flagPos.equals(flagPos)
                    && level.dimension().equals(c.dimension)) {
                return true;
            }
        }
        return false;
    }

    private static int ownerFlagCount(ServerLevel level,
                                      ShopFlagBlockEntity flag) {
        int count = 0;
        for (ShopFlagBlockEntity f : flagsIn(level)) {
            if (f.owner() != null && f.owner().equals(flag.owner())
                    && f.confirmed()) {
                count++;
            }
        }
        return Math.max(1, count);
    }

    /** 1 flag = 2/day, 4 = 4, 9 = 6, cap 8 (preview). */
    private static int npcDailyCap(ServerLevel level,
                                   ShopFlagBlockEntity flag) {
        return Math.min(8, (int) Math.round(
                2.0 * Math.sqrt(ownerFlagCount(level, flag))));
    }

    private static int npcSoldByOwnerToday(ServerLevel level,
                                           ShopFlagBlockEntity flag,
                                           long day) {
        // Server-wide persistent total, so unloading a flag or
        // selling in another dimension cannot reset the cap.
        return flag.owner() == null ? 0
                : ShopSalesData.get(level.getServer())
                        .soldOn(flag.owner(), day);
    }

    /** Per-owner NPC sales per day, persisted server-wide. */
    public static final class ShopSalesData
            extends net.minecraft.world.level.saveddata.SavedData {
        private final Map<UUID, long[]> byOwner = new HashMap<>();

        public static ShopSalesData get(
                net.minecraft.server.MinecraftServer server) {
            return server.overworld().getDataStorage()
                    .computeIfAbsent(ShopSalesData::load,
                            ShopSalesData::new, "saomod_shop_sales");
        }

        public int soldOn(UUID owner, long day) {
            long[] entry = byOwner.get(owner);
            return entry == null || entry[0] != day
                    ? 0 : (int) entry[1];
        }

        public void record(UUID owner, long day) {
            long[] entry = byOwner.get(owner);
            if (entry == null || entry[0] != day) {
                entry = new long[] {day, 0L};
                byOwner.put(owner, entry);
            }
            entry[1]++;
            setDirty();
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            net.minecraft.nbt.ListTag list =
                    new net.minecraft.nbt.ListTag();
            byOwner.forEach((owner, entry) -> {
                CompoundTag e = new CompoundTag();
                e.putUUID("owner", owner);
                e.putLong("day", entry[0]);
                e.putLong("sold", entry[1]);
                list.add(e);
            });
            tag.put("sales", list);
            return tag;
        }

        public static ShopSalesData load(CompoundTag tag) {
            ShopSalesData data = new ShopSalesData();
            net.minecraft.nbt.ListTag list = tag.getList("sales",
                    net.minecraft.nbt.Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag e = list.getCompound(i);
                if (e.hasUUID("owner")) {
                    data.byOwner.put(e.getUUID("owner"),
                            new long[] {e.getLong("day"),
                                    e.getLong("sold")});
                }
            }
            return data;
        }
    }

    private static void spawnCustomer(ServerLevel level,
                                      ShopFlagBlockEntity flag,
                                      List<Listing> stock) {
        // Pick the listing the customer came for, weighted toward
        // bargains (they still appraise on arrival).
        Listing target = null;
        double bestScore = -1.0;
        for (Listing l : stock) {
            double ratio = (double) l.price()
                    / Math.max(1L, marketValue(level, l.stack()));
            double score = buyProbability(ratio)
                    * (0.5 + level.random.nextDouble());
            if (score > bestScore) {
                bestScore = score;
                target = l;
            }
        }
        if (target == null) {
            return;
        }
        BlockPos spot = customerSpot(level, flag, target);
        if (spot == null) {
            return;
        }
        Villager villager = EntityType.VILLAGER.create(level);
        if (villager == null) {
            return;
        }
        villager.moveTo(spot.getX() + 0.5, spot.getY(),
                spot.getZ() + 0.5, level.random.nextFloat() * 360.0F,
                0.0F);
        villager.setVillagerData(villager.getVillagerData()
                .setProfession(VillagerProfession.NONE));
        villager.setCustomName(Component.literal("お客さん"));
        villager.setCustomNameVisible(true);
        villager.setInvulnerable(true);
        villager.setCanPickUpLoot(false);
        // Marker so a customer orphaned by a restart / chunk
        // unload is cleaned up on load instead of becoming a
        // permanent villager (see onEntityJoin).
        villager.getPersistentData()
                .putBoolean("saomod_shop_customer", true);
        Customer customer = new Customer();
        customer.entityId = villager.getUUID();
        customer.dimension = level.dimension();
        customer.flagPos = flag.getBlockPos();
        customer.target = target;
        customer.deadline = level.getServer().getTickCount() + 600L;
        double t = level.random.nextDouble();
        customer.budget = Math.round(NPC_BUDGET_MIN
                * Math.pow((double) NPC_BUDGET_MAX / NPC_BUDGET_MIN,
                        t * t));
        CUSTOMERS.put(customer.entityId, customer);
        if (!level.addFreshEntity(villager)) {
            CUSTOMERS.remove(customer.entityId);
            return;
        }
        BlockPos dest = target.display().getBlockPos();
        villager.getNavigation().moveTo(dest.getX() + 0.5,
                dest.getY(), dest.getZ() + 0.5, 0.55);
    }

    @Nullable
    private static BlockPos customerSpot(ServerLevel level,
                                         ShopFlagBlockEntity flag,
                                         Listing target) {
        BlockPos centre = target.display().getBlockPos();
        for (int attempt = 0; attempt < 24; attempt++) {
            int dx = level.random.nextInt(17) - 8;
            int dz = level.random.nextInt(17) - 8;
            if (Math.abs(dx) < 3 && Math.abs(dz) < 3) {
                continue;
            }
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos pos = centre.offset(dx, dy, dz);
                if (flag.contains(pos)
                        && level.getBlockState(pos).isAir()
                        && level.getBlockState(pos.above()).isAir()
                        && level.getBlockState(pos.below())
                                .isSolidRender(level, pos.below())) {
                    return pos;
                }
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || CUSTOMERS.isEmpty()) {
            return;
        }
        var server = net.minecraftforge.server.ServerLifecycleHooks
                .getCurrentServer();
        if (server == null || server.getTickCount() % 10 != 0) {
            return;
        }
        for (Customer customer
                : new ArrayList<>(CUSTOMERS.values())) {
            tickCustomer(server, customer);
        }
    }

    private static void tickCustomer(
            net.minecraft.server.MinecraftServer server,
            Customer customer) {
        Villager villager = null;
        ServerLevel level = null;
        for (ServerLevel candidate : server.getAllLevels()) {
            var entity = candidate.getEntity(customer.entityId);
            if (entity instanceof Villager v) {
                villager = v;
                level = candidate;
                break;
            }
        }
        long now = server.getTickCount();
        if (villager == null || level == null) {
            // Chunk unloaded: keep the entry for a while; the
            // marker cleanup discards the villager if it ever
            // loads again without a live customer entry.
            if (now > customer.deadline + 2400L) {
                CUSTOMERS.remove(customer.entityId);
            }
            return;
        }
        if (!villager.isAlive()) {
            CUSTOMERS.remove(customer.entityId);
            return;
        }
        BlockPos dest = customer.target.display().getBlockPos();
        double distSq = villager.distanceToSqr(dest.getX() + 0.5,
                dest.getY() + 0.5, dest.getZ() + 0.5);
        if (!customer.evaluated) {
            if (distSq > 9.0 && now < customer.deadline) {
                if (villager.getNavigation().isDone()) {
                    villager.getNavigation().moveTo(
                            dest.getX() + 0.5, dest.getY(),
                            dest.getZ() + 0.5, 0.55);
                }
                villager.getLookControl().setLookAt(
                        dest.getX() + 0.5, dest.getY() + 0.8,
                        dest.getZ() + 0.5);
                return;
            }
            customer.evaluated = true;
            customer.deadline = now + 200L;
            // Sealed / unreachable stock never sells to NPCs:
            // the customer must actually get close with a clear
            // line of sight to the display.
            if (distSq <= 9.0 && hasLineOfSight(level, villager,
                    dest)) {
                evaluatePurchase(level, villager, customer);
            }
            // Walk away from the shop, then despawn.
            villager.getNavigation().moveTo(
                    villager.getX()
                            + (level.random.nextInt(25) - 12),
                    villager.getY(),
                    villager.getZ()
                            + (level.random.nextInt(25) - 12),
                    0.6);
            return;
        }
        if (now >= customer.deadline) {
            villager.discard();
            CUSTOMERS.remove(customer.entityId);
        }
    }

    private static void evaluatePurchase(ServerLevel level,
                                         Villager villager,
                                         Customer customer) {
        if (!(level.getBlockEntity(customer.flagPos)
                instanceof ShopFlagBlockEntity flag)
                || !flag.open()) {
            return;
        }
        WeaponDisplayBlockEntity display = customer.target.display();
        int slot = customer.target.slot();
        // Re-validate the exact listing (anti-abuse).
        if (display.isRemoved() || display.reserved(slot)
                || display.price(slot) != customer.target.price()
                || !ItemStack.isSameItemSameTags(
                        display.getItem(slot),
                        customer.target.stack())
                || display.getItem(slot).getCount()
                        != customer.target.stack().getCount()
                || shopFor(level, display) != flag) {
            return;
        }
        long price = customer.target.price();
        if (price > customer.budget) {
            return;
        }
        long day = level.getDayTime() / 24000L;
        if (npcSoldByOwnerToday(level, flag, day)
                >= npcDailyCap(level, flag)) {
            return;
        }
        List<Listing> stock = listings(level, flag);
        Set<ResourceLocation> kinds = new HashSet<>();
        for (Listing l : stock) {
            kinds.add(ForgeRegistries.ITEMS
                    .getKey(l.stack().getItem()));
        }
        double variety = 1.0 + Math.min(0.20,
                0.03 * Math.max(0, kinds.size() - 1));
        // Competition: the same item cheaper in a nearby shop
        // steals the sale.
        double competition = 1.0;
        ResourceLocation itemId = ForgeRegistries.ITEMS
                .getKey(customer.target.stack().getItem());
        for (ShopFlagBlockEntity other : flagsIn(level)) {
            if (other == flag || !other.open()
                    || other.getBlockPos()
                            .distSqr(flag.getBlockPos())
                            > CLUSTER_RADIUS * CLUSTER_RADIUS) {
                continue;
            }
            for (Listing l : listings(level, other)) {
                if (itemId != null && itemId.equals(
                        ForgeRegistries.ITEMS
                                .getKey(l.stack().getItem()))
                        && l.price() < price) {
                    competition = Math.min(competition,
                            0.35 + 0.65 * (double) l.price() / price);
                }
            }
        }
        double ratio = (double) price / Math.max(1L,
                marketValue(level, customer.target.stack()));
        double probability = Math.min(0.97,
                buyProbability(ratio) * variety * competition);
        if (level.random.nextDouble() >= probability) {
            return;
        }
        ItemStack sold = display.getItem(slot).copy();
        display.setItem(slot, ItemStack.EMPTY);
        flag.recordNpcSale(day);
        if (flag.owner() != null) {
            ShopSalesData.get(level.getServer())
                    .record(flag.owner(), day);
        }
        payOwner(level, flag, price,
                sold.getHoverName().getString());
        villager.setItemSlot(EquipmentSlot.MAINHAND, sold);
        level.playSound(null, display.getBlockPos(),
                SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.BLOCKS, 0.7F, 1.3F);
    }

    private static boolean hasLineOfSight(ServerLevel level,
                                          Villager villager,
                                          BlockPos dest) {
        net.minecraft.world.phys.Vec3 from =
                villager.getEyePosition();
        net.minecraft.world.phys.Vec3 to =
                new net.minecraft.world.phys.Vec3(
                        dest.getX() + 0.5, dest.getY() + 0.7,
                        dest.getZ() + 0.5);
        var hit = level.clip(new net.minecraft.world.level
                .ClipContext(from, to,
                        net.minecraft.world.level.ClipContext.Block
                                .COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid
                                .NONE, villager));
        return hit.getType()
                == net.minecraft.world.phys.HitResult.Type.MISS
                || hit.getBlockPos().equals(dest)
                || hit.getLocation().distanceToSqr(to) < 1.0;
    }

    /** Orphaned customers (restart / chunk unload) are removed
     *  when they load again without a live customer entry. */
    @SubscribeEvent
    public static void onEntityJoin(
            net.minecraftforge.event.entity.EntityJoinLevelEvent
                    event) {
        if (event.getLevel().isClientSide
                || !(event.getEntity() instanceof Villager villager)
                || !villager.getPersistentData()
                        .getBoolean("saomod_shop_customer")
                || CUSTOMERS.containsKey(villager.getUUID())) {
            return;
        }
        event.setCanceled(true);
        villager.discard();
    }

    // ------------------------------------------------------------ protection

    /**
     * Anti-grief: inside a confirmed shop range, only the owner
     * (or creative) may break the flag or its displays. The
     * blocks are not invincible -- explosions and support loss
     * still remove them and drop the stock.
     */
    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || event.getPlayer().getAbilities().instabuild) {
            return;
        }
        BlockPos pos = event.getPos();
        var state = event.getState();
        UUID breaker = event.getPlayer().getUUID();
        if (state.is(ModBlocks.SHOP_FLAG.get())) {
            if (level.getBlockEntity(pos)
                    instanceof ShopFlagBlockEntity flag
                    && flag.owner() != null
                    && !flag.owner().equals(breaker)) {
                event.setCanceled(true);
                event.getPlayer().displayClientMessage(
                        Component.literal("他の人の店旗は壊せない"),
                        true);
            }
            return;
        }
        if (state.getBlock() instanceof WeaponDisplayBlock
                && level.getBlockEntity(pos)
                        instanceof WeaponDisplayBlockEntity display) {
            WeaponDisplayBlockEntity anchor = display;
            if (display.isExtension() && display.anchorPos() != null
                    && level.getBlockEntity(display.anchorPos())
                            instanceof WeaponDisplayBlockEntity a) {
                anchor = a;
            }
            if (anchor.owner() != null
                    && !anchor.owner().equals(breaker)
                    && shopFor(level, anchor) != null) {
                event.setCanceled(true);
                event.getPlayer().displayClientMessage(
                        Component.literal(
                                "店の展示は店主しか壊せない"), true);
            }
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        for (ServerLevel level
                : player.server.getAllLevels()) {
            for (ShopFlagBlockEntity flag : flagsIn(level)) {
                if (flag.owner() != null
                        && flag.owner().equals(player.getUUID())) {
                    payPending(level, flag);
                }
            }
        }
    }

    private static void message(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), false);
    }
}
