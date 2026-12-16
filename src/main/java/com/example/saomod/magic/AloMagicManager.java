package com.example.saomod.magic;

import com.example.saomod.SaoMod;
import com.example.saomod.race.FairyRace;
import com.example.saomod.race.RaceManager;
import com.example.saomod.world.WorldKind;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * Server-side ALO rune-picking magic system (fix504 integration).
 * Empty-hand right-click opens floating golden runes; left-click fixes
 * them in vermilion (up to 10 characters); right-click with at least
 * one fixed rune starts the chant; sprinting cancels. Longer chant =
 * stronger spell, with diminishing returns and hard caps (provisional
 * numbers). World gate: everywhere except GGO, Aincrad 1-75, and the
 * Underworld before its final stage (WorldKind.magicAllowed).
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class AloMagicManager {

    public static final String TAG = "saomod_alo_magic";
    public static final int MAX_RUNES = 10;
    public static final int TICKS_PER_RUNE = 10; // 0.5s per rune -> up to 5.0s at 10 runes
    private static final int BASE_MAX_MP = 100;
    private static final int MASTERY_CAP = 200;

    private static final class ActiveChant {
        final int[] runes;
        final int totalTicks;
        final int mpCost;
        final AloElement primary;
        final boolean favored;
        final AloSpell spell;
        int elapsed;

        ActiveChant(int[] runes, int totalTicks, int mpCost,
                    AloElement primary, boolean favored, AloSpell spell) {
            this.runes = runes;
            this.totalTicks = totalTicks;
            this.mpCost = mpCost;
            this.primary = primary;
            this.favored = favored;
            this.spell = spell;
        }
    }

    private static final Map<UUID, ActiveChant> ACTIVE_CHANTS = new HashMap<>();
    private static final Map<UUID, Boolean> RING_OPEN = new HashMap<>();
    /** Server tick of the last ring open/pick, for the idle timeout. */
    private static final Map<UUID, Integer> RING_LAST_TOUCH = new HashMap<>();
    /** Last synced world-gate state, so MP-bar visibility follows moves. */
    private static final Map<UUID, String> SYNC_STATE = new HashMap<>();
    private static final Map<String, Integer> COOLDOWN_READY = new HashMap<>();
    /** Fractional flight-MP accumulator + exhausted-flight latch. */
    private static final Map<UUID, Double> FLIGHT_MP_ACC = new HashMap<>();
    private static final java.util.Set<UUID> FLIGHT_EXHAUSTED =
            new java.util.HashSet<>();
    /** Ring closes after this long without a pick (10 s server side;
     *  the client closes at 8 s, this is the backstop). */
    static final int RING_IDLE_TIMEOUT_TICKS = 200;

    private AloMagicManager() {}

    // ---- PersistentData helpers ------------------------------------

    private static CompoundTag dataOf(Player player) {
        CompoundTag root = player.getPersistentData();
        if (!root.contains(TAG, Tag.TAG_COMPOUND)) {
            root.put(TAG, new CompoundTag());
        }
        return root.getCompound(TAG);
    }

    public static int maxMp(Player player) {
        int totalMastery = 0;
        for (AloElement el : AloElement.values()) {
            totalMastery += masteryOf(player, el);
        }
        return Math.min(250, BASE_MAX_MP + totalMastery / 6);
    }

    public static int mpOf(Player player) {
        CompoundTag d = dataOf(player);
        int max = maxMp(player);
        if (!d.contains("mp")) {
            d.putInt("mp", max);
        }
        return Math.max(0, Math.min(max, d.getInt("mp")));
    }

    public static void setMp(Player player, int value) {
        dataOf(player).putInt("mp", Math.max(0, Math.min(maxMp(player), value)));
    }

    /** Spend MP (butterfly-shield drain, flight). Syncs the client. */
    public static void drainMp(ServerPlayer player, int amount) {
        if (amount <= 0 || player.isCreative()) return;
        setMp(player, mpOf(player) - amount);
        sync(player);
    }

    public static int masteryOf(Player player, AloElement el) {
        return dataOf(player).getCompound("mastery").getInt(el.id);
    }

    public static void addMastery(ServerPlayer player, AloElement el, int amount) {
        CompoundTag d = dataOf(player);
        CompoundTag m = d.getCompound("mastery");
        int after = Math.min(MASTERY_CAP, m.getInt(el.id) + amount);
        m.putInt(el.id, after);
        d.put("mastery", m);
    }

    public static void sync(ServerPlayer player) {
        int[] mastery = new int[AloElement.values().length];
        for (AloElement el : AloElement.values()) {
            mastery[el.ordinal()] = masteryOf(player, el);
        }
        AloMagicNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new AloMagicNetwork.SyncPacket(mpOf(player), maxMp(player), mastery,
                        WorldKind.magicAllowed(player)));
    }

    // ---- Cost / chant duration / element resolution ----------------

    public static int estimateMpCost(int runeCount, boolean favored) {
        int raw = 8 + runeCount * 6; // 1 rune = 14 MP, 10 runes = 68 MP
        return favored ? Math.max(1, (int) Math.round(raw * 0.8)) : raw;
    }

    public static int estimateChantTicks(int runeCount, boolean favored) {
        int raw = Math.max(1, runeCount) * TICKS_PER_RUNE;
        return favored ? Math.max(6, (int) Math.round(raw * 0.85)) : raw;
    }

    public static AloElement resolvePrimaryElement(int[] runeOrdinals, FairyRace race) {
        Map<AloElement, Integer> counts = new EnumMap<>(AloElement.class);
        for (int ord : runeOrdinals) {
            AloRune r = AloRune.byOrdinal(ord);
            if (r.element != null) {
                counts.merge(r.element, 1, Integer::sum);
            }
        }
        AloElement best = null;
        int bestCount = 0;
        for (Map.Entry<AloElement, Integer> e : counts.entrySet()) {
            if (e.getValue() > bestCount) {
                bestCount = e.getValue();
                best = e.getKey();
            }
        }
        return best != null ? best : AloElement.primaryOf(race);
    }

    public static String tierLabel(int count) {
        if (count >= 9) return "最上位";
        if (count >= 6) return "上級";
        if (count >= 3) return "中級";
        return "初級";
    }

    // ---- fix504 balance: diminishing returns + caps (provisional) --
    // Compared with weapon/sword-skill damage (single hits roughly
    // 6-24, 神器 arts above that): a 1-rune spell lands near a normal
    // hit, 10 runes is a strong finisher around 22-28 damage, and
    // stacking 極/拡 can no longer reach 100+ damage or radius 34.

    /** Power multiplier for rune count + 極 count, before the
     *  favoured-element and mastery factors. */
    static float powerScale(int count, int powerCount) {
        int n = Math.max(1, Math.min(MAX_RUNES, count));
        double byCount = 0.82 + 1.55 * (1.0 - Math.exp(-(n - 1) / 4.5));
        double byPower = 1.0 + 0.28 * (1.0 - Math.exp(-Math.max(0, powerCount) / 3.0));
        return (float) Math.min(2.75, byCount * byPower);
    }

    /** AoE radius: capped at 8 even with 9x 拡. */
    static double radiusFor(int count, int spreadCount) {
        int n = Math.max(1, Math.min(MAX_RUNES, count));
        double r = 3.2 + 0.38 * n
                + 1.8 * (1.0 - Math.exp(-Math.max(0, spreadCount) / 3.0));
        return Math.min(8.0, r);
    }

    /** Beam range: capped at 20. */
    static double beamFor(int count, int spreadCount) {
        int n = Math.max(1, Math.min(MAX_RUNES, count));
        double r = 9.0 + 0.9 * n
                + 1.2 * (1.0 - Math.exp(-Math.max(0, spreadCount) / 3.0));
        return Math.min(20.0, r);
    }

    public static boolean isRingOpen(Player player) {
        return player != null
                && Boolean.TRUE.equals(RING_OPEN.get(player.getUUID()));
    }

    public static boolean isChanting(Player player) {
        return player != null && ACTIVE_CHANTS.containsKey(player.getUUID());
    }

    public static String buildChantPhrase(int[] runeOrdinals) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < runeOrdinals.length; i++) {
            if (i > 0) sb.append("・");
            sb.append(AloRune.byOrdinal(runeOrdinals[i]).syllable);
        }
        return sb.toString();
    }

    // ---- Ring preview & chant lifecycle ----------------------------

    private static void broadcast(ServerPlayer player, boolean ringOpen, boolean casting,
                                  int total, int elapsed, int[] runes) {
        AloMagicNetwork.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new AloMagicNetwork.ChantBroadcastPacket(
                        player.getUUID(), ringOpen, casting, total, elapsed, runes));
    }

    public static void updateRingPreview(ServerPlayer player, boolean ringOpen, int[] fixedRunes) {
        if (ACTIVE_CHANTS.containsKey(player.getUUID())) {
            return;
        }
        if (ringOpen && !player.getMainHandItem().isEmpty()) {
            ringOpen = false;
        }
        if (ringOpen && !WorldKind.magicAllowed(player)) {
            String why = WorldKind.magicRefusal(player);
            if (why != null) {
                player.displayClientMessage(Component.literal("§e" + why), true);
            }
            ringOpen = false;
        }
        if (ringOpen && !player.isCreative() && RaceManager.raceOf(player) == null) {
            player.displayClientMessage(Component.literal(
                    "§e妖精の種族を選ぶとALO魔法が使えるようになる（ユイに話しかけよう）"), true);
            ringOpen = false;
        }
        RING_OPEN.put(player.getUUID(), ringOpen);
        if (ringOpen) {
            RING_LAST_TOUCH.put(player.getUUID(), player.server.getTickCount());
        } else {
            RING_LAST_TOUCH.remove(player.getUUID());
        }
        int[] safe = clampRunes(fixedRunes);
        broadcast(player, ringOpen, false, 0, 0, ringOpen ? safe : new int[0]);
    }

    public static void startChanting(ServerPlayer player, int[] rawRunes) {
        if (player.isSprinting() || !player.isAlive() || player.isSpectator() || !player.getMainHandItem().isEmpty()) {
            cancelAll(player, false);
            return;
        }
        if (!WorldKind.magicAllowed(player)) {
            String why = WorldKind.magicRefusal(player);
            if (why != null) {
                player.displayClientMessage(Component.literal("§e" + why), true);
            }
            cancelAll(player, false);
            return;
        }
        FairyRace race = RaceManager.raceOf(player);
        if (race == null && !player.isCreative()) {
            player.displayClientMessage(Component.literal(
                    "§e妖精の種族を選ぶとALO魔法が使えるようになる（ユイに話しかけよう）"), true);
            cancelAll(player, false);
            return;
        }
        int[] runes = clampRunes(rawRunes);
        if (runes.length == 0) {
            cancelAll(player, false);
            return;
        }
        AloElement primary = resolvePrimaryElement(runes, race);
        boolean favored = primary.isFavoredBy(race);
        AloSpell spell = AloSpell.resolve(runes, race);
        if (spell.cooldownTicks > 0 && !player.isCreative()) {
            int ready = COOLDOWN_READY.getOrDefault(
                    player.getUUID() + ":" + spell.name(), 0);
            int remain = ready - player.server.getTickCount();
            if (remain > 0) {
                player.displayClientMessage(Component.literal(
                        "§e" + spell.displayName + " はあと"
                                + (remain / 20 + 1) + "秒使えない"), true);
                cancelAll(player, false);
                return;
            }
        }
        int cost = Math.max(1, (int) Math.round(
                estimateMpCost(runes.length, favored) * spell.mpMultiplier));
        if (!player.isCreative() && mpOf(player) < cost) {
            player.displayClientMessage(Component.literal(
                    "§cMP不足（必要 " + cost + " / 現在 " + mpOf(player) + "）"), true);
            cancelAll(player, false);
            return;
        }
        int totalTicks = Math.max(6, (int) Math.round(
                estimateChantTicks(runes.length, favored)
                        * spell.chantMultiplier));
        ActiveChant chant = new ActiveChant(runes, totalTicks, cost, primary,
                favored, spell);
        ACTIVE_CHANTS.put(player.getUUID(), chant);
        RING_OPEN.put(player.getUUID(), false);
        RING_LAST_TOUCH.remove(player.getUUID());

        player.displayClientMessage(Component.literal(
                "§c✦ 詠唱開始 [" + spell.displayName + "・" + runes.length
                        + "文字・" + tierLabel(runes.length) + "] §f"
                        + (spell.chant.isEmpty()
                                ? buildChantPhrase(runes)
                                : spell.chant + "（" + spell.kana + "）")), true);
        player.level().playSound(null, player.blockPosition(),
                SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, 0.8F, 1.2F);
        broadcast(player, false, true, totalTicks, 0, runes);
    }

    public static void cancelAll(ServerPlayer player, boolean notify) {
        boolean had = ACTIVE_CHANTS.remove(player.getUUID()) != null
                || Boolean.TRUE.equals(RING_OPEN.remove(player.getUUID()));
        RING_LAST_TOUCH.remove(player.getUUID());
        broadcast(player, false, false, 0, 0, new int[0]);
        if (had && notify) {
            player.displayClientMessage(Component.literal("§7詠唱をキャンセルした"), true);
        }
    }

    private static int[] clampRunes(int[] in) {
        if (in == null || in.length == 0) {
            return new int[0];
        }
        int len = Math.min(in.length, MAX_RUNES);
        int[] tmp = new int[len];
        int kept = 0;
        for (int i = 0; i < len; i++) {
            // fix504: invalid ordinals are dropped, not silently
            // turned into 癒 (heal).
            if (AloRune.isValidOrdinal(in[i])) {
                tmp[kept++] = in[i];
            }
        }
        int[] out = new int[kept];
        System.arraycopy(tmp, 0, out, 0, kept);
        return out;
    }

    // ---- Lifecycle & ticks -----------------------------------------

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sync(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            setMp(player, maxMp(player));
            sync(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        ACTIVE_CHANTS.remove(id);
        RING_OPEN.remove(id);
        RING_LAST_TOUCH.remove(id);
        SYNC_STATE.remove(id);
        FLIGHT_MP_ACC.remove(id);
        FLIGHT_EXHAUSTED.remove(id);
    }

    @SubscribeEvent
    public static void onDimensionChange(
            PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cancelAll(player, false);
            sync(player);
        }
    }

    // ---- fix504: no bare-hand attacks / block breaking while the
    // ring is open or a chant is running. The client cancels the
    // input as well; these server events are the multiplayer-proof
    // backstop. Left-click rune picking is client-side only and
    // never reaches these events as a real attack. ----

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && (isRingOpen(player) || isChanting(player))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLeftClickBlock(
            PlayerInteractEvent.LeftClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player
                && event.getAction()
                        == PlayerInteractEvent.LeftClickBlock.Action.START
                && (isRingOpen(player) || isChanting(player))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player
                && (isRingOpen(player) || isChanting(player))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        UUID id = player.getUUID();

        // Keep the client's MP-bar visibility in step with the
        // world gate (floor/world moves, UW unlock flag).
        String state = WorldKind.of(player) + ":"
                + WorldKind.magicAllowed(player);
        if (!state.equals(SYNC_STATE.put(id, state))) {
            sync(player);
        }

        // Ring backstops: sprint, equip, death, world gate, and the
        // idle timeout (reset by every pick) so the ring can never
        // block doors/chests indefinitely.
        if (Boolean.TRUE.equals(RING_OPEN.get(id))) {
            Integer touched = RING_LAST_TOUCH.get(id);
            boolean idle = touched == null
                    || player.server.getTickCount() - touched
                            >= RING_IDLE_TIMEOUT_TICKS;
            if (idle || player.isSprinting() || !player.isAlive()
                    || player.isSpectator()
                    || !player.getMainHandItem().isEmpty()
                    || !WorldKind.magicAllowed(player)) {
                cancelAll(player, false);
            }
        }

        // Flight MP drains even while chanting.
        tickFlightMp(player);

        // Advance active chant
        ActiveChant chant = ACTIVE_CHANTS.get(id);
        if (chant != null) {
            if (!player.isAlive() || player.isSpectator()
                    || player.isSprinting()
                    || !player.getMainHandItem().isEmpty()
                    || !WorldKind.magicAllowed(player)) {
                cancelAll(player, true);
                return;
            }
            chant.elapsed++;
            if (chant.elapsed % 5 == 0 && player.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.END_ROD,
                        player.getX(), player.getY() + 1.1, player.getZ(),
                        2, 0.7, 0.5, 0.7, 0.01);
            }
            if (chant.elapsed >= chant.totalTicks) {
                ACTIVE_CHANTS.remove(id);
                broadcast(player, false, false, 0, 0, new int[0]);
                finishCast(player, chant);
            }
            return;
        }

        // Regenerate MP once per second when not chanting/flying.
        boolean flying = com.example.saomod.race.RaceManager.wingsOn(player)
                && player.getAbilities().flying;
        if (!flying && player.tickCount % 20 == 0) {
            int cur = mpOf(player);
            int max = maxMp(player);
            if (cur < max) {
                int regen = player.hurtTime > 0 ? 2 : 5;
                setMp(player, cur + regen);
                sync(player);
            }
        }
    }

    /**
     * fix504: fairy-wing flight drains the same MP pool.
     * Provisional rates (MP/sec): hover/horizontal about
     * 2.2 - 0.08*(wingLevel-1), ascending +1.6, descending 0.8,
     * fast horizontal flight a little more. At 0 MP flight ends
     * with Slow Falling (no fall-death) and cannot restart until
     * MP recovers to 10. Flight itself is not banned in
     * magic-forbidden worlds (existing spec kept); MP still drains
     * there and the MP bar shows while wings are on.
     */
    private static void tickFlightMp(ServerPlayer player) {
        UUID id = player.getUUID();
        if (player.isCreative() || player.isSpectator()
                || !com.example.saomod.race.RaceManager.wingsOn(player)) {
            FLIGHT_MP_ACC.remove(id);
            FLIGHT_EXHAUSTED.remove(id);
            return;
        }
        if (mpOf(player) >= 10) {
            FLIGHT_EXHAUSTED.remove(id);
        }
        if (!player.getAbilities().flying) {
            FLIGHT_MP_ACC.remove(id);
            // Keep the exhausted glide safe all the way down.
            if (FLIGHT_EXHAUSTED.contains(id) && !player.onGround()) {
                player.addEffect(new MobEffectInstance(
                        MobEffects.SLOW_FALLING, 40, 0, true, false, true));
                player.fallDistance = 0.0F;
            }
            return;
        }
        if (FLIGHT_EXHAUSTED.contains(id) || mpOf(player) <= 0) {
            FLIGHT_EXHAUSTED.add(id);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            player.addEffect(new MobEffectInstance(
                    MobEffects.SLOW_FALLING, 200, 0, true, false, true));
            player.displayClientMessage(Component.literal(
                    "§eMP切れで羽が止まった（緩やかに降りる）"), true);
            return;
        }
        int level = com.example.saomod.race.RaceManager.wingLevel(player);
        double vy = player.getDeltaMovement().y;
        double horizontal = Math.sqrt(player.getDeltaMovement().x
                * player.getDeltaMovement().x
                + player.getDeltaMovement().z
                        * player.getDeltaMovement().z);
        double perSecond;
        if (vy > 0.08) {
            perSecond = 3.8 - 0.08 * (level - 1);
        } else if (vy < -0.08) {
            perSecond = 0.8;
        } else {
            perSecond = 2.2 - 0.08 * (level - 1)
                    + Math.min(1.2, horizontal * 1.5);
        }
        double acc = FLIGHT_MP_ACC.getOrDefault(id, 0.0) + perSecond / 20.0;
        if (acc >= 1.0) {
            int spend = (int) acc;
            acc -= spend;
            drainMp(player, spend);
        }
        FLIGHT_MP_ACC.put(id, acc);
    }

    // ---- Spell execution (scales with 1..10 runes) -----------------

    private static void finishCast(ServerPlayer player, ActiveChant chant) {
        if (!player.isCreative()) {
            if (mpOf(player) < chant.mpCost) {
                player.displayClientMessage(Component.literal("§cMP不足のため詠唱失敗"), true);
                return;
            }
            setMp(player, mpOf(player) - chant.mpCost);
        }

        int count = chant.runes.length;
        int spreadCount = 0;
        int powerCount = 0;
        for (int ord : chant.runes) {
            AloRune r = AloRune.byOrdinal(ord);
            if (r.widensArea) spreadCount++;
            if (r.boostsPower) powerCount++;
        }

        // fix504: diminishing returns + caps (provisional numbers).
        // 10 runes stays a strong finisher, but 極/拡 stacking no
        // longer multiplies without limit.
        float power = powerScale(count, powerCount);
        if (chant.favored) {
            power *= 1.1F;
        }
        power *= 1.0F + Math.min(0.25F, masteryOf(player, chant.primary) / 800.0F);
        double radius = radiusFor(count, spreadCount);
        double beamRange = beamFor(count, spreadCount);

        if (chant.spell.cooldownTicks > 0) {
            COOLDOWN_READY.put(player.getUUID() + ":" + chant.spell.name(),
                    player.server.getTickCount() + chant.spell.cooldownTicks);
        }
        if (chant.spell == AloSpell.ELEMENTAL) {
            executeElementalSpell(player, chant.primary, count, power, radius, beamRange);
        } else {
            AloCanonSpells.execute(player, chant.spell, count, power, radius);
        }
        addMastery(player, chant.primary, Math.max(1, count / 2) + (chant.favored ? 1 : 0));
        player.displayClientMessage(Component.literal(
                "§6✦ 発動 §e[" + chant.spell.displayName + "・"
                        + tierLabel(count) + "・" + chant.primary.displayName + " "
                        + count + "文字]"), true);
        sync(player);
    }

    private static boolean isAlly(Player caster, LivingEntity entity) {
        if (entity == caster) return true;
        // fix504 (user-confirmed): ALO magic never hits players
        // (PvP-safe). NPC duel opponents are not Players, so duel
        // behaviour is unchanged.
        if (entity instanceof Player || entity instanceof AbstractVillager || entity instanceof Animal) {
            return true;
        }
        return entity instanceof TamableAnimal t && t.isTame();
    }

    private static List<LivingEntity> enemiesInRadius(ServerPlayer caster, Vec3 center, double radius) {
        AABB box = new AABB(center, center).inflate(radius);
        return caster.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && !isAlly(caster, e) && e.distanceToSqr(center) <= radius * radius);
    }

    private static List<LivingEntity> alliesInRadius(ServerPlayer caster, double radius) {
        AABB box = caster.getBoundingBox().inflate(radius);
        return caster.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && isAlly(caster, e));
    }

    private static List<LivingEntity> enemiesInBeam(ServerPlayer caster, double range, double width) {
        Vec3 start = caster.getEyePosition();
        Vec3 look = caster.getLookAngle().normalize();
        Vec3 end = start.add(look.scale(range));
        AABB box = new AABB(start, end).inflate(width);
        List<LivingEntity> hits = new ArrayList<>();
        for (LivingEntity e : caster.level().getEntitiesOfClass(LivingEntity.class, box,
                ent -> ent.isAlive() && !isAlly(caster, ent))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(start);
            double proj = to.dot(look);
            if (proj < 0 || proj > range) continue;
            Vec3 closest = start.add(look.scale(proj));
            if (closest.distanceTo(e.getBoundingBox().getCenter()) <= width + e.getBbWidth() * 0.5) {
                hits.add(e);
            }
        }
        return hits;
    }

    private static void beamParticles(ServerLevel level, ServerPlayer caster, double range,
                                      ParticleOptions particle) {
        Vec3 start = caster.getEyePosition().add(caster.getLookAngle().scale(0.8));
        Vec3 look = caster.getLookAngle().normalize();
        for (double d = 0.0; d <= range; d += 0.6) {
            Vec3 p = start.add(look.scale(d));
            level.sendParticles(particle, p.x, p.y, p.z, 2, 0.14, 0.14, 0.14, 0.01);
        }
    }

    private static void executeElementalSpell(ServerPlayer player, AloElement element,
                                              int count, float power, double radius, double beamRange) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        switch (element) {
            case WATER -> {
                // Healing + regeneration scaling up to full party cleanse at high rune counts
                for (LivingEntity ally : alliesInRadius(player, radius)) {
                    ally.heal(Math.min(24.0F, 6.5F * power));
                    if (count >= 4) {
                        ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60 + count * 20, count >= 8 ? 2 : 1));
                    }
                    if (count >= 7) {
                        ally.removeEffect(MobEffects.POISON);
                        ally.removeEffect(MobEffects.WITHER);
                        ally.removeEffect(MobEffects.WEAKNESS);
                    }
                    level.sendParticles(ParticleTypes.GLOW, ally.getX(), ally.getY() + 1.0,
                            ally.getZ(), 10 + count * 2, 0.5, 0.6, 0.5, 0.03);
                }
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                        SoundSource.PLAYERS, 1.0F, 1.25F);
            }
            case WIND -> {
                beamParticles(level, player, beamRange, ParticleTypes.SWEEP_ATTACK);
                for (LivingEntity e : enemiesInBeam(player, beamRange, 1.2 + count * 0.15)) {
                    e.hurt(player.damageSources().indirectMagic(player, player), 6.5F * power);
                    Vec3 kb = player.getLookAngle().scale(0.5 + count * 0.12);
                    e.push(kb.x, 0.25 + count * 0.04, kb.z);
                }
                if (count >= 5) {
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80 + count * 15, count >= 9 ? 2 : 1));
                }
                level.playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP,
                        SoundSource.PLAYERS, 1.0F, 1.4F);
            }
            case FIRE -> {
                if (count >= 6) {
                    for (LivingEntity e : enemiesInRadius(player, player.position(), radius)) {
                        e.hurt(player.damageSources().inFire(), 7.5F * power);
                        e.setSecondsOnFire(Math.min(8, 3 + count / 2));
                    }
                    level.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 1.0,
                            player.getZ(), count, radius * 0.35, 0.8, radius * 0.35, 0.05);
                    level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 0.8,
                            player.getZ(), 30 + count * 8, radius * 0.4, 0.8, radius * 0.4, 0.12);
                    level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                            SoundSource.PLAYERS, 0.9F, 1.1F);
                } else {
                    beamParticles(level, player, beamRange, ParticleTypes.FLAME);
                    for (LivingEntity e : enemiesInBeam(player, beamRange, 1.4)) {
                        e.hurt(player.damageSources().inFire(), 7.0F * power);
                        e.setSecondsOnFire(Math.min(7, 2 + count / 2));
                    }
                    level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT,
                            SoundSource.PLAYERS, 1.0F, 1.1F);
                }
            }
            case EARTH -> {
                Vec3 impact = player.position().add(player.getLookAngle().scale(Math.min(10.0, 4.0 + count * 0.6)));
                for (LivingEntity e : enemiesInRadius(player, impact, radius * 0.7)) {
                    e.hurt(player.damageSources().indirectMagic(player, player), 7.0F * power);
                    e.push(0.0, 0.45 + count * 0.05, 0.0);
                }
                if (count >= 4) {
                    for (LivingEntity ally : alliesInRadius(player, radius)) {
                        ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100 + count * 20, count >= 8 ? 1 : 0));
                    }
                }
                level.sendParticles(ParticleTypes.CRIT, impact.x, impact.y + 0.5, impact.z,
                        20 + count * 5, 1.6, 0.7, 1.6, 0.15);
                level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND,
                        SoundSource.PLAYERS, 0.7F, 0.75F);
            }
            case DARK -> {
                float drain = 0.0F;
                for (LivingEntity e : enemiesInRadius(player, player.position(), radius)) {
                    e.hurt(player.damageSources().indirectMagic(player, player), 6.5F * power);
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60 + count * 12, 0));
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80 + count * 15, count >= 7 ? 1 : 0));
                    drain += 1.5F;
                }
                if (drain > 0.0F && count >= 5) {
                    player.heal(Math.min(14.0F, drain));
                }
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + 1.0,
                        player.getZ(), 20 + count * 6, radius * 0.35, 0.8, radius * 0.35, 0.08);
                level.playSound(null, player.blockPosition(), SoundEvents.WITHER_SHOOT,
                        SoundSource.PLAYERS, 0.8F, 0.7F);
            }
            case LIGHT -> {
                beamParticles(level, player, beamRange, ParticleTypes.END_ROD);
                for (LivingEntity e : enemiesInBeam(player, beamRange, 1.3 + count * 0.12)) {
                    float undeadBonus = e.isInvertedHealAndHarm() ? 5.0F * power : 0.0F;
                    e.hurt(player.damageSources().indirectMagic(player, player), 7.0F * power + undeadBonus);
                }
                level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT,
                        SoundSource.PLAYERS, 0.9F, 1.5F);
            }
            case ILLUSION -> {
                player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 80 + count * 25, 0));
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80 + count * 20, count >= 6 ? 2 : 1));
                for (LivingEntity e : enemiesInRadius(player, player.position(), Math.min(9.0, radius + 2.0))) {
                    if (e instanceof Mob mob && mob.getTarget() == player) {
                        mob.setTarget(null);
                    }
                }
                if (count >= 6) {
                    Vec3 look = player.getLookAngle().normalize();
                    Vec3 target = player.position();
                    for (double d = 1.0; d <= 6.0 + count * 0.6; d += 0.5) {
                        Vec3 cand = player.position().add(look.scale(d));
                        if (!level.noCollision(player, player.getBoundingBox().move(cand.subtract(player.position())))) {
                            break;
                        }
                        target = cand;
                    }
                    player.teleportTo(target.x, target.y, target.z);
                }
                level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1.0,
                        player.getZ(), 25 + count * 5, 0.6, 0.8, 0.6, 0.25);
                level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
                        SoundSource.PLAYERS, 0.9F, 1.4F);
            }
            case MUSIC -> {
                for (LivingEntity ally : alliesInRadius(player, Math.min(9.0, radius + 1.5))) {
                    ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 120 + count * 20, count >= 7 ? 1 : 0));
                    ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120 + count * 20, count >= 8 ? 1 : 0));
                    level.sendParticles(ParticleTypes.NOTE, ally.getX(), ally.getY() + 1.6,
                            ally.getZ(), 6 + count, 0.5, 0.4, 0.5, 0.5);
                }
                if (count >= 5) {
                    for (LivingEntity e : enemiesInRadius(player, player.position(), radius)) {
                        e.hurt(player.damageSources().indirectMagic(player, player), 5.5F * power);
                    }
                }
                level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(),
                        SoundSource.PLAYERS, 1.0F, 1.15F);
            }
        }
    }
}
