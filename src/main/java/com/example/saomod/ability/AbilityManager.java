package com.example.saomod.ability;

import com.example.saomod.ModItems;
import com.example.saomod.ModSaopItems;
import com.example.saomod.entity.ThrownWeaponEntity;
import com.example.saomod.network.ModNetwork;
import com.example.saomod.SaoMod;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import org.joml.Vector3f;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * Server-side ability system.
 *
 * Controls (revised 2026-12-12, fix6):
 *  - ソードスキル / 武装完全支配術: hold right-click to charge (bow pose,
 *    movement slows), release after CHARGE_MIN_TICKS to activate; releasing
 *    earlier cancels with no cooldown.
 *  - 記憶解放術: X key, only while 武装完全支配術 is active (never standalone).
 *  - Exception 雙翼刃: right-click hold = throw (trident-like), so its
 *    武装完全支配術 stays on X and X again while active = 記憶解放術.
 *  - Exception throwing weapons: right-click = throw, so シングルシュート
 *    stays on X. Guns unchanged (right-click = fire); light blades charge
 *    フォトン・スラッシュ on right-click hold.
 *  - ソードスキル lunges automatically toward the nearest targetable enemy
 *    (system assist); with no enemy in range it dashes forward instead.
 *  - 二刀流 (fix13): swords in both hands (see DualWield) — normal
 *    left-click entity attacks alternate main/off hand.
 *    スターバーストストリーム is ONLY for エリュシデータ +
 *    ダークリパルサー (either hand, fix16); every other pair keeps
 *    the main-hand weapon's normal 武装完全支配術 / ソードスキル
 *    on right-click charge. An already-active art still finishes /
 *    memory-releases via X.
 *  - Mutually exclusive per item. Unequipping during an art cancels
 *    everything for everyone. Creative mode: no cooldowns.
 *  - 心意： keyless; gauge after 2 min sustained combat, reset after 20 s
 *    with neither dealing nor taking damage.
 *
 * Placeholder values: full control 20 s, memory release 20 s (some instant),
 * cooldown 60 s / 300 s, sword skill 6-8 s, boss = dragon/wither/warden or
 * max health >= 200 (immune to hard CC only). No terrain destruction.
 * Allies (other players, tamed pets, villagers, animals) are never harmed
 * by AoE: "enemies" = hostile Monster mobs only.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class AbilityManager {

    private static final int FULL_CONTROL_TICKS = 20 * 20;
    private static final int MEMORY_RELEASE_TICKS = 20 * 20;
    private static final int COOLDOWN_FULL_TICKS = 60 * 20;
    private static final int COOLDOWN_MEMORY_TICKS = 300 * 20;
    private static final float BOSS_MAX_HEALTH = 200.0F;
    private static final int FROZEN_TICKS_VISUAL = 120;
    /** Right-click charge needed to activate (placeholder 0.6 s). */
    public static final int CHARGE_MIN_TICKS = 12;
    /** ソードスキル auto-lunge target search range (placeholder). */
    private static final double LUNGE_RANGE = 12.0;
    /** Max ticks a lunge waits to arrive before the skill fires anyway. */
    private static final int LUNGE_MAX_TICKS = 15;

    public enum Weapon {
        NIGHT_SKY("夜空の剣", () -> ModItems.NIGHT_SKY_SWORD.get()),
        BLUE_ROSE("青薔薇の剣", () -> ModItems.BLUE_ROSE_SWORD.get()),
        RED_ROSE("赤薔薇の剣", () -> ModItems.RED_ROSE_SWORD.get()),
        FRAGRANT_OLIVE("金木犀の剣", () -> ModItems.FRAGRANT_OLIVE_SWORD.get()),
        TIME_PIERCING("時穿剣", () -> ModItems.TIME_PIERCING_SWORD.get()),
        HEAVEN_PIERCING("天穿剣", () -> ModItems.HEAVEN_PIERCING_SWORD.get()),
        SCORCHING_FLAME("熾焔弓", () -> ModItems.SCORCHING_FLAME_BOW.get()),
        BLACK_LILY("黒百合の剣", () -> ModItems.BLACK_LILY_SWORD.get()),
        TWIN_WING("雙翼刃", () -> ModItems.TWIN_WING_BLADE.get()),
        FROST_WHIP("霜麟鞭", () -> ModItems.FROST_SCALE_WHIP.get()),
        RADIANT_LIGHT("ラディアント・ライト", () -> ModItems.RADIANT_LIGHT.get()),
        ANNIHILATE_RAY("アニヒレート・レイ", () -> ModItems.ANNIHILATE_RAY.get()),
        VERDURAS_ANIMA("ヴァーデュラス・アニマ", () -> ModItems.VERDURAS_ANIMA.get()),
        SILVARY_ETERNITY("シルヴァリー・エタニティ", () -> ModItems.SILVARY_ETERNITY.get());

        final String jp;
        final Supplier<Item> item;

        Weapon(String jp, Supplier<Item> item) {
            this.jp = jp;
            this.item = item;
        }

        static Weapon fromHeld(ServerPlayer player) {
            for (Weapon w : values()) {
                if (player.getMainHandItem().is(w.item.get())) {
                    return w;
                }
            }
            return null;
        }
    }

    private enum Phase { FULL_CONTROL, MEMORY_RELEASE }

    private static class State {
        final Weapon weapon;
        Phase phase;
        int endTick;
        final int startTick;
        final ServerLevel level;
        final Set<UUID> frozenMobs = new HashSet<>();
        Vec3 lockPos;
        /** 時穿剣： enemy position history (tick, pos), sampled every 5 ticks. */
        final Map<UUID, Deque<PosSample>> posHistory = new HashMap<>();
        /** fix12: the player's own position history, so the past-slash
         *  compares enemy-then against player-then, not player-now. */
        final Deque<PosSample> playerHistory = new ArrayDeque<>();

        State(Weapon weapon, Phase phase, int endTick, ServerLevel level, int startTick) {
            this.weapon = weapon;
            this.phase = phase;
            this.endTick = endTick;
            this.level = level;
            this.startTick = startTick;
        }
    }

    private record PosSample(int tick, Vec3 pos) {}

    /** 時穿剣： a cut whose damage lands 5 seconds later. */
    private record DelayedCut(UUID playerId, ServerLevel level, UUID targetId,
                              float amount, int dueTick) {}

    private static final List<DelayedCut> DELAYED_CUTS = new ArrayList<>();
    private static final int TIME_DELAY_TICKS = 5 * 20;
    /** Guard so delayed damage itself is not re-queued as a new cut. */
    private static boolean applyingDelayedCut = false;
    /** NBT flag on the held 金木犀の剣 while its petals are out (blade
     *  transparent). Synced with the equipment, so other players see it. */
    public static final String PETALS_OUT_TAG = "saomod_petals_out";
    /** fix12: game-time expiry for the flag above (dropped/given swords). */
    public static final String PETALS_OUT_EXPIRY_TAG = "saomod_petals_out_expiry";
    /** fix12: on a frozen mob's persistent data, so chunk unload/reload
     *  can restore its original NoAI instead of leaving it AI-less. */
    private static final String FROZEN_TAG = "saomod_frozen";
    private static final String FROZEN_ORIGINAL_NO_AI_TAG = "saomod_frozen_original_no_ai";
    /** fix12: remaining cooldown ticks parked in player persistent data
     *  across logout, so relogging does not bypass cooldowns. */
    private static final String COOLDOWN_REMAINING_TAG = "saomod_cooldown_remaining";
    private static final String SWORD_COOLDOWN_REMAINING_TAG =
            "saomod_sword_cooldown_remaining";
    private static final DustParticleOptions GOLD_PETAL =
            new DustParticleOptions(new Vector3f(1.0F, 0.78F, 0.15F), 1.6F);
    private static final DustParticleOptions GOLD_PETAL_BRIGHT =
            new DustParticleOptions(new Vector3f(1.0F, 0.9F, 0.35F), 1.2F);
    private static final DustParticleOptions GOLD_PETAL_PALE =
            new DustParticleOptions(new Vector3f(1.0F, 0.97F, 0.65F), 0.9F);
    // 夜空の剣: black-leaning purple (fix13 user feedback: 黒よりの紫,
    // minimal bright magenta). Near-black violet core, dark violet edges.
    private static final DustParticleOptions NIGHT_DEEP =
            new DustParticleOptions(new Vector3f(0.10F, 0.02F, 0.22F), 1.6F);
    private static final DustParticleOptions NIGHT_PURPLE =
            new DustParticleOptions(new Vector3f(0.22F, 0.05F, 0.42F), 1.4F);
    private static final DustParticleOptions NIGHT_VIOLET =
            new DustParticleOptions(new Vector3f(0.38F, 0.14F, 0.62F), 1.1F);
    private static final DustParticleOptions NIGHT_MAGENTA =
            new DustParticleOptions(new Vector3f(0.45F, 0.10F, 0.65F), 1.5F);
    private static final DustParticleOptions NIGHT_CORE =
            new DustParticleOptions(new Vector3f(0.55F, 0.30F, 0.85F), 1.0F);

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<UUID, Integer> COOLDOWN_END = new HashMap<>();
    private static final Map<UUID, Integer> SWORD_SKILL_COOLDOWN_END = new HashMap<>();
    private static final Map<UUID, Integer> FROZEN_REFCOUNT = new HashMap<>();
    /** 青薔薇/赤薔薇 freezes only: drives the ice-encased-feet client visual
     *  (fix9). Separate from FROZEN_REFCOUNT so 霜麟鞭 freezes don't show it. */
    private static final Map<UUID, Integer> ROSE_FROZEN_REFCOUNT = new HashMap<>();
    private static final Map<UUID, Boolean> ORIGINAL_NO_AI = new HashMap<>();

    // ------------------------------------------------------------------ input

    /**
     * X key: 記憶解放術 only (while 武装完全支配術 is active), plus the two
     * documented exceptions whose right-click is taken by throwing:
     * 雙翼刃 (X = 武装完全支配術, X again = 記憶解放術) and throwing
     * weapons (X = シングルシュート).
     */
    public static void handleAbilityKey(ServerPlayer player) {
        int now = player.server.getTickCount();
        State state = STATES.get(player.getUUID());
        Weapon weapon = Weapon.fromHeld(player);
        if (weapon == null && state != null && state.weapon == Weapon.TWIN_WING
                && twinBladeInFlight(player)) {
            // 雙翼刃 thrown and still in flight: X still advances its art
            // （武装完全支配術 -> 記憶解放術） even though the hand is empty.
            weapon = Weapon.TWIN_WING;
        }
        if (state != null && state.phase == Phase.FULL_CONTROL
                && weapon == state.weapon) {
            startMemoryRelease(player, state, now);
            return;
        }
        if (weapon == Weapon.TWIN_WING && state == null) {
            tryStartFullControl(player, weapon, now);
            return;
        }
        if (state == null) {
            // Throwing weapons keep シングルシュート on X (right-click throws).
            SaopSkills.tryThrowingSwordSkill(player, now);
        }
    }

    /**
     * Right-click charge released (see ChargeAbilityItem). Activates
     * 武装完全支配術 for concept weapons, ソードスキル for the rest.
     * Releasing before the charge threshold cancels with no cooldown.
     */
    public static void handleChargeRelease(ServerPlayer player, int usedTicks) {
        if (usedTicks < CHARGE_MIN_TICKS) {
            return;
        }
        int now = player.server.getTickCount();
        // スターバーストストリーム ONLY for エリュシデータ +
        // ダークリパルサー (fix16). Every other dual-wield pair falls
        // through to the main-hand weapon's normal art / sword skill
        // below; alternating normal attacks are unaffected.
        if (DualWield.isStarburstPair(player)) {
            if (STATES.containsKey(player.getUUID())) {
                // Art already active: charge does nothing (X = 記憶解放術);
                // do not fall through to スターバースト / throw handling.
                message(player, "武装完全支配術 発動中（Xで記憶解放術）");
                return;
            }
            starburstStream(player, now);
            return;
        }
        Weapon weapon = Weapon.fromHeld(player);
        if (weapon == Weapon.TWIN_WING && DualWield.isDualWielding(player)) {
            // 雙翼刃 dual wield: right-click charge is its normal
            // 武装完全支配術 (not throwing, not スターバースト).
            // Single 雙翼刃 never reaches here (right-click throws).
            if (STATES.containsKey(player.getUUID())) {
                message(player, "武装完全支配術 発動中（Xで記憶解放術）");
                return;
            }
            tryStartFullControl(player, weapon, now);
            return;
        }
        if (weapon != null && weapon != Weapon.TWIN_WING) {
            if (STATES.containsKey(player.getUUID())) {
                message(player, "武装完全支配術 発動中（Xで記憶解放術）");
                return;
            }
            tryStartFullControl(player, weapon, now);
            return;
        }
        if (player.getMainHandItem().is(ModItems.LAMBENT_LIGHT.get())) {
            swordSkill(player, now, 6 * 20, "リニアー", AbilityManager::linearThrust);
        } else if (player.getMainHandItem().is(ModItems.SWEEP_SABER.get())) {
            swordSkill(player, now, 8 * 20, "水平斬り", AbilityManager::horizontalSlash);
        } else {
            // SAOP weapons / light blades register their category skill here.
            SaopSkills.trySwordSkill(player, now);
        }
    }

    private static void tryStartFullControl(ServerPlayer player, Weapon weapon, int now) {
        int cooldownEnd = COOLDOWN_END.getOrDefault(player.getUUID(), 0);
        if (!player.isCreative() && now < cooldownEnd) {
            message(player, "クールダウン中（あと" + remainSec(cooldownEnd, now) + "秒）");
            return;
        }
        startFullControl(player, weapon, now);
    }

    interface SkillAction { void run(ServerPlayer player); }

    /** A sword skill whose lunge is still travelling toward its target. */
    private static class PendingSkill {
        final UUID targetId;
        final Item heldItem;
        final SkillAction action;
        final int expireTick;
        /** fix12: lunge started here; dimension change cancels it. */
        final ServerLevel level;
        /** fix13: スターバーストストリーム lunge also requires both
         *  swords to stay equipped (off-hand swap cancels). */
        final boolean requireDualWield;

        PendingSkill(UUID targetId, Item heldItem, SkillAction action, int expireTick,
                     ServerLevel level) {
            this(targetId, heldItem, action, expireTick, level, false);
        }

        PendingSkill(UUID targetId, Item heldItem, SkillAction action, int expireTick,
                     ServerLevel level, boolean requireDualWield) {
            this.targetId = targetId;
            this.heldItem = heldItem;
            this.action = action;
            this.expireTick = expireTick;
            this.level = level;
            this.requireDualWield = requireDualWield;
        }
    }

    private static final Map<UUID, PendingSkill> PENDING_SKILLS = new HashMap<>();

    static boolean swordSkill(ServerPlayer player, int now, int cooldownTicks,
                              String name, SkillAction action) {
        return swordSkill(player, now, cooldownTicks, name, action, true);
    }

    /**
     * Sword skill with SAO system assist: on activation the player lunges
     * automatically toward the nearest targetable enemy (hostile, line of
     * sight, within LUNGE_RANGE; an enemy near the crosshair is preferred)
     * and the skill effect fires on arrival. With no enemy in range the
     * player dashes forward and the skill fires immediately. Ranged skills
     * （シングルシュート） pass lunge=false and fire in place.
     */
    static boolean swordSkill(ServerPlayer player, int now, int cooldownTicks,
                              String name, SkillAction action, boolean lunge) {
        return swordSkill(player, now, cooldownTicks, name, action, lunge, false);
    }

    static boolean swordSkill(ServerPlayer player, int now, int cooldownTicks,
                              String name, SkillAction action, boolean lunge,
                              boolean requireDualWield) {
        int cooldownEnd = SWORD_SKILL_COOLDOWN_END.getOrDefault(player.getUUID(), 0);
        if (!player.isCreative() && now < cooldownEnd) {
            message(player, "ソードスキル クールダウン中（あと" + remainSec(cooldownEnd, now) + "秒）");
            return false;
        }
        message(player, "ソードスキル「" + name + "」");
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8F, 1.8F);
        if (!player.isCreative()) {
            SWORD_SKILL_COOLDOWN_END.put(player.getUUID(), now + cooldownTicks);
        }
        LivingEntity target = lunge ? lungeTarget(player) : null;
        if (target == null) {
            if (lunge) {
                dash(player, 1.0, 0.2); // no enemy: dash forward, skill in place
            }
            action.run(player);
            return true;
        }
        faceTarget(player, target);
        Vec3 to = target.position().subtract(player.position());
        double dist = Math.sqrt(to.x * to.x + to.z * to.z);
        Vec3 dir = dist > 0.01 ? new Vec3(to.x / dist, 0, to.z / dist) : player.getLookAngle();
        double power = Math.max(0.7, Math.min(2.2, dist * 0.28));
        double up = Math.max(0.15, Math.min(0.55, (target.getY() - player.getY()) * 0.25 + 0.2));
        player.setDeltaMovement(dir.x * power, up, dir.z * power);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        PENDING_SKILLS.put(player.getUUID(), new PendingSkill(target.getUUID(),
                player.getMainHandItem().getItem(), action, now + LUNGE_MAX_TICKS,
                player.serverLevel(), requireDualWield));
        return true;
    }

    /** Nearest targetable enemy; one near the crosshair wins over a nearer one. */
    private static LivingEntity lungeTarget(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : enemies(player, LUNGE_RANGE, true)) {
            if (!player.hasLineOfSight(e)) {
                continue;
            }
            Vec3 to = e.getEyePosition().subtract(player.getEyePosition());
            double dist = to.length();
            if (dist < 0.01) {
                continue;
            }
            double dot = to.normalize().dot(look);
            // Crosshair bonus: aiming at an enemy strongly prefers it.
            double score = dist - Math.max(0.0, dot) * 8.0;
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best;
    }

    private static void faceTarget(ServerPlayer player, LivingEntity target) {
        Vec3 to = target.getEyePosition().subtract(player.getEyePosition());
        double horizontal = Math.sqrt(to.x * to.x + to.z * to.z);
        float yaw = (float) (Math.toDegrees(Math.atan2(-to.x, to.z)));
        float pitch = (float) (-Math.toDegrees(Math.atan2(to.y, horizontal)));
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.setYHeadRot(yaw);
        player.setYBodyRot(yaw);
        // Snap the client's view onto the target too (system assist), so
        // cone/beam skill effects that use the look direction connect.
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, pitch);
    }

    /** Fire pending lunge skills on arrival (or expiry / target loss). */
    private static void tickPendingSkills(net.minecraft.server.MinecraftServer server, int now) {
        if (PENDING_SKILLS.isEmpty()) {
            return;
        }
        for (UUID playerId : new ArrayList<>(PENDING_SKILLS.keySet())) {
            PendingSkill pending = PENDING_SKILLS.get(playerId);
            ServerPlayer player = server.getPlayerList().getPlayer(playerId);
            if (player == null) {
                PENDING_SKILLS.remove(playerId);
                continue;
            }
            if (!player.isAlive() || player.level() != pending.level) {
                PENDING_SKILLS.remove(playerId); // died / changed dimension
                continue;
            }
            player.fallDistance = 0.0F;
            if (!player.getMainHandItem().is(pending.heldItem)
                    || (pending.requireDualWield
                            && !DualWield.isStarburstPair(player))) {
                PENDING_SKILLS.remove(playerId); // unequipped mid-lunge: cancel
                continue;
            }
            Entity e = player.serverLevel().getEntity(pending.targetId);
            boolean arrived = e instanceof LivingEntity target && target.isAlive()
                    && player.distanceToSqr(target) <= 2.8 * 2.8;
            if (arrived || now >= pending.expireTick
                    || !(e instanceof LivingEntity living) || !living.isAlive()) {
                PENDING_SKILLS.remove(playerId);
                if (e instanceof LivingEntity target && target.isAlive()) {
                    faceTarget(player, target);
                }
                pending.action.run(player);
            }
        }
    }

    // ------------------------------------------------------- 二刀流 (fix13)

    /** Next hand to swing per dual-wielding player (true = main hand). */
    private static final Map<UUID, Boolean> DUAL_NEXT_MAIN = new HashMap<>();
    /** Tick of the player's last dual-wield attack (attack-strength). */
    private static final Map<UUID, Integer> DUAL_LAST_ATTACK_TICK = new HashMap<>();
    /** Players currently dual wielding (for the one-time actionbar hint). */
    private static final Set<UUID> DUAL_WIELDING = new HashSet<>();

    /**
     * Normal attack while dual wielding: the client cancels the vanilla
     * (main-hand-only) entity attack and reports the target; here the
     * server validates and swings the next hand in alternation.
     *
     * Damage = that hand's weapon damage (DualWield.weaponDamage) +
     * enchantment bonus for the target type + strength effect, scaled by
     * vanilla-style attack strength (0.2 + 0.8 * charge^2, charge from
     * time since the last dual attack vs this weapon's attack speed, so
     * spam-clicking alternates weak hits like vanilla). Crits, knockback
     * (incl. Knockback enchantment), Fire Aspect, durability and swing
     * animation/sound follow vanilla conventions. No sweep attack.
     * Reach: eye-to-target-centre within 4.0 blocks (6.0 creative) —
     * the client hit result is already within vanilla reach; this is
     * the anti-cheat bound, no line-of-sight check (large bosses).
     */
    public static void handleDualAttack(ServerPlayer player, int targetId) {
        if (!player.isAlive() || player.isSpectator() || player.isUsingItem()
                || !DualWield.isDualWielding(player)) {
            return;
        }
        Entity entity = player.serverLevel().getEntity(targetId);
        LivingEntity target;
        EnderDragonPart part = null;
        if (entity instanceof EnderDragonPart dragonPart) {
            part = dragonPart;
            target = dragonPart.parentMob;
        } else if (entity instanceof LivingEntity living) {
            target = living;
        } else {
            return;
        }
        if (target == player || !target.isAlive()
                || target.level() != player.level()) {
            return;
        }
        // fix40: silvary spear/scythe/katana forms reach further.
        double reach = (player.isCreative() ? 6.0 : 4.0)
                + Math.max(com.example.saomod.item.SilvaryEternityItem
                                .reachBonusOf(player.getMainHandItem()),
                        com.example.saomod.item.SilvaryEternityItem
                                .reachBonusOf(player.getOffhandItem()));
        if (player.getEyePosition().distanceToSqr(target.getBoundingBox().getCenter())
                > reach * reach) {
            return;
        }
        int now = player.server.getTickCount();
        boolean mainHand = DUAL_NEXT_MAIN.getOrDefault(player.getUUID(), true);
        DUAL_NEXT_MAIN.put(player.getUUID(), !mainHand);
        InteractionHand hand = mainHand
                ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        ItemStack stack = player.getItemInHand(hand);

        float periodTicks = 20.0F / DualWield.weaponAttackSpeed(stack);
        int lastTick = DUAL_LAST_ATTACK_TICK.getOrDefault(player.getUUID(), now - 100);
        DUAL_LAST_ATTACK_TICK.put(player.getUUID(), now);
        float charge = Math.min(1.0F, (now - lastTick) / periodTicks);
        float strengthScale = 0.2F + 0.8F * charge * charge;

        float damage = DualWield.weaponDamage(stack)
                + EnchantmentHelper.getDamageBonus(stack, target.getMobType());
        if (player.hasEffect(MobEffects.DAMAGE_BOOST)) {
            damage += 3.0F * (player.getEffect(MobEffects.DAMAGE_BOOST)
                    .getAmplifier() + 1);
        }
        damage *= strengthScale;
        boolean crit = charge > 0.9F && player.fallDistance > 0.0F
                && !player.onGround() && !player.isInWater()
                && !player.isSprinting();
        if (crit) {
            damage *= 1.5F;
        }

        player.swing(hand, true);
        player.resetAttackStrengthTicker();
        var source = player.serverLevel().damageSources().playerAttack(player);
        boolean hurt = part != null
                ? target instanceof EnderDragon dragon
                        && dragon.hurt(part, source, damage)
                : target.hurt(source, damage);
        if (!hurt) {
            sound(player, SoundEvents.PLAYER_ATTACK_NODAMAGE, 1.0F, 1.0F);
            return;
        }
        int knockbackLevel = EnchantmentHelper.getItemEnchantmentLevel(
                Enchantments.KNOCKBACK, stack);
        double knockPower = 0.4 + knockbackLevel * 0.5
                + (player.isSprinting() && charge > 0.9F ? 0.5 : 0.0);
        knockback(target, player.position(), knockPower * strengthScale);
        int fireAspect = EnchantmentHelper.getItemEnchantmentLevel(
                Enchantments.FIRE_ASPECT, stack);
        if (fireAspect > 0) {
            target.setSecondsOnFire(fireAspect * 4);
        }
        if (crit) {
            sound(player, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 1.0F);
            player.serverLevel().sendParticles(ParticleTypes.CRIT,
                    target.getX(), target.getY() + target.getBbHeight() * 0.6,
                    target.getZ(), 8, 0.3, 0.3, 0.3, 0.15);
        } else if (charge > 0.9F) {
            sound(player, SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 1.0F);
        } else {
            sound(player, SoundEvents.PLAYER_ATTACK_WEAK, 1.0F, 1.0F);
        }
        if (!player.isCreative()) {
            stack.hurtAndBreak(1, player,
                    p -> p.broadcastBreakEvent(hand));
        }
    }

    /** One-time 「二刀流」 actionbar hint on entering dual wield. */
    private static void tickDualWieldHint(
            net.minecraft.server.MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean dual = DualWield.isDualWielding(player);
            if (dual && DUAL_WIELDING.add(player.getUUID())) {
                message(player, "二刀流");
            } else if (!dual) {
                DUAL_WIELDING.remove(player.getUUID());
                DUAL_NEXT_MAIN.remove(player.getUUID());
            }
        }
    }

    // ------------------------------------------------- スターバーストストリーム

    /** 二刀流 combo (fix11, generalised to any sword pair in fix13):
     *  16 alternating hits over ~1.6 s. Per-hit damage scales with the
     *  swinging weapon (placeholder: 25% of weapon damage, final hit
     *  70%; エリュシデータ/ダークリパルサー at 9 damage gives roughly
     *  the old fixed 2.0 / 6.0). */
    private static final int STARBURST_HITS = 16;
    private static final int STARBURST_HIT_INTERVAL_TICKS = 2;
    private static final float STARBURST_HIT_DAMAGE_RATIO = 0.25F;
    private static final float STARBURST_FINAL_DAMAGE_RATIO = 0.7F;
    private static final DustParticleOptions STARBURST_TEAL =
            new DustParticleOptions(new Vector3f(0.20F, 0.90F, 0.75F), 1.2F);
    private static final DustParticleOptions STARBURST_DARK =
            new DustParticleOptions(new Vector3f(0.35F, 0.10F, 0.60F), 1.2F);

    private static class StarburstCombo {
        final ServerLevel level;
        final UUID targetId; // null = no enemy in reach, visual flurry only
        /** fix13: the two swords the combo started with; swapping either
         *  hand (even to another sword) cancels the combo. */
        final Item mainItem;
        final Item offItem;
        int hitsDone;
        int nextHitTick;

        StarburstCombo(ServerLevel level, UUID targetId, int nextHitTick,
                       Item mainItem, Item offItem) {
            this.level = level;
            this.targetId = targetId;
            this.nextHitTick = nextHitTick;
            this.mainItem = mainItem;
            this.offItem = offItem;
        }
    }

    private static final Map<UUID, StarburstCombo> STARBURST_COMBOS = new HashMap<>();

    /**
     * スターバーストストリーム: normal sword-skill lunge (system assist),
     * then a 16-hit dual-wield combo on arrival. ONLY エリュシデータ +
     * ダークリパルサー (fix16; callers gate on DualWield.isStarburstPair).
     * Cooldown
     * placeholder 12 s, creative = none (swordSkill handles both).
     */
    static boolean starburstStream(ServerPlayer player, int now) {
        return swordSkill(player, now, 12 * 20, "スターバーストストリーム", p -> {
            LivingEntity nearest = null;
            double best = Double.MAX_VALUE;
            for (LivingEntity e : enemies(p, 4.5, true)) {
                double d = e.distanceToSqr(p);
                if (d < best) {
                    best = d;
                    nearest = e;
                }
            }
            STARBURST_COMBOS.put(p.getUUID(), new StarburstCombo(
                    p.serverLevel(),
                    nearest == null ? null : nearest.getUUID(),
                    p.server.getTickCount(),
                    p.getMainHandItem().getItem(),
                    p.getOffhandItem().getItem()));
            sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 2.0F);
        }, true, true);
    }

    /** Slash colour by weapon identity: ダークリパルサー teal,
     *  エリュシデータ dark violet; other swords by hand. */
    private static DustParticleOptions starburstParticle(
            ItemStack stack, boolean mainHandSwing) {
        if (stack.is(ModSaopItems.DARK_REPULSER.get())) {
            return STARBURST_TEAL;
        }
        if (stack.is(ModSaopItems.ELUCIDATOR.get())) {
            return STARBURST_DARK;
        }
        return mainHandSwing ? STARBURST_DARK : STARBURST_TEAL;
    }

    private static void tickStarburstCombos(
            net.minecraft.server.MinecraftServer server, int now) {
        if (STARBURST_COMBOS.isEmpty()) {
            return;
        }
        for (UUID playerId : new ArrayList<>(STARBURST_COMBOS.keySet())) {
            StarburstCombo combo = STARBURST_COMBOS.get(playerId);
            ServerPlayer player = server.getPlayerList().getPlayer(playerId);
            // Cancel on logout/death/unequip of either blade/dimension change.
            if (player == null || !player.isAlive()
                    || player.level() != combo.level
                    || !DualWield.isDualWielding(player)
                    || player.getMainHandItem().getItem() != combo.mainItem
                    || player.getOffhandItem().getItem() != combo.offItem) {
                STARBURST_COMBOS.remove(playerId);
                continue;
            }
            LivingEntity target = null;
            if (combo.targetId != null) {
                Entity e = combo.level.getEntity(combo.targetId);
                if (!(e instanceof LivingEntity living) || !living.isAlive()) {
                    STARBURST_COMBOS.remove(playerId); // target died mid-combo
                    continue;
                }
                target = living;
            }
            player.fallDistance = 0.0F;
            if (now < combo.nextHitTick) {
                continue;
            }
            combo.nextHitTick = now + STARBURST_HIT_INTERVAL_TICKS;
            combo.hitsDone++;
            boolean finalHit = combo.hitsDone >= STARBURST_HITS;
            boolean mainHandSwing = combo.hitsDone % 2 == 1;
            player.swing(mainHandSwing
                    ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, true);
            Vec3 centre = target != null
                    ? target.position().add(0, target.getBbHeight() * 0.6, 0)
                    : player.position().add(player.getLookAngle().scale(2.0))
                            .add(0, 1.2, 0);
            // Alternating slash arcs, coloured by the swinging weapon,
            // offset to alternating sides.
            ItemStack swingStack = player.getItemInHand(mainHandSwing
                    ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
            Vec3 side = player.getLookAngle().cross(new Vec3(0, 1, 0));
            if (side.lengthSqr() > 0.001) {
                side = side.normalize().scale(mainHandSwing ? 0.5 : -0.5);
            }
            combo.level.sendParticles(
                    starburstParticle(swingStack, mainHandSwing),
                    centre.x + side.x, centre.y, centre.z + side.z,
                    10, 0.35, 0.45, 0.35, 0.08);
            combo.level.sendParticles(ParticleTypes.SWEEP_ATTACK,
                    centre.x, centre.y, centre.z, 1, 0, 0, 0, 0.0);
            combo.level.sendParticles(ParticleTypes.CRIT,
                    centre.x, centre.y, centre.z, 4, 0.3, 0.4, 0.3, 0.15);
            sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F,
                    1.4F + combo.hitsDone * 0.05F);
            if (target != null) {
                faceTarget(player, target);
                // Target locked-ish: held in place, player stays in range.
                target.setDeltaMovement(Vec3.ZERO);
                target.hurtMarked = true;
                if (player.distanceToSqr(target) > 3.2 * 3.2) {
                    Vec3 to = target.position().subtract(player.position());
                    Vec3 dir = new Vec3(to.x, 0, to.z);
                    if (dir.lengthSqr() > 0.001) {
                        dir = dir.normalize().scale(0.9);
                        player.setDeltaMovement(dir.x, 0.1, dir.z);
                        player.hurtMarked = true;
                    }
                } else {
                    player.setDeltaMovement(player.getDeltaMovement().scale(0.4));
                }
                // Rapid hits must bypass the vanilla hurt-invulnerability
                // window, otherwise most of the 16 hits would not land.
                target.invulnerableTime = 0;
                float weaponDamage = DualWield.weaponDamage(swingStack);
                damage(player, target, Math.max(1.0F, weaponDamage
                        * (finalHit ? STARBURST_FINAL_DAMAGE_RATIO
                                : STARBURST_HIT_DAMAGE_RATIO)));
                if (finalHit) {
                    knockback(target, player.position(), 0.9);
                    sound(player, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 1.2F);
                }
            }
            if (finalHit) {
                STARBURST_COMBOS.remove(playerId);
            }
        }
    }

    private static int remainSec(int end, int now) {
        return (end - now + 19) / 20;
    }

    // ------------------------------------------------------------ full control

    private static void startFullControl(ServerPlayer player, Weapon weapon, int now) {
        ServerLevel level = player.serverLevel();
        State state = new State(weapon, Phase.FULL_CONTROL, now + FULL_CONTROL_TICKS, level, now);
        STATES.put(player.getUUID(), state);
        if (weapon == Weapon.FRAGRANT_OLIVE) {
            setPetalsOut(player, true);
        }
        message(player, weapon.jp + " 武装完全支配術 発動");
        sound(player, SoundEvents.BEACON_ACTIVATE, 1.0F, 1.2F);
        switch (weapon) {
            case BLUE_ROSE -> {
                List<LivingEntity> targets = enemies(player, 30.0, false);
                for (LivingEntity t : targets) {
                    freezeMob(t, true);
                    state.frozenMobs.add(t.getUUID());
                }
                message(player, targets.size() + "体を氷結");
            }
            case RED_ROSE -> {
                for (LivingEntity t : enemies(player, 20.0, false)) {
                    freezeMob(t, true);
                    state.frozenMobs.add(t.getUUID());
                }
            }
            case NIGHT_SKY -> nightSkyBeam(player);
            case HEAVEN_PIERCING -> beam(player, 32.0, 1.5, 12.0F, ParticleTypes.END_ROD, false);
            case ANNIHILATE_RAY -> beam(player, 32.0, 2.5, 10.0F, ParticleTypes.END_ROD, false);
            case TWIN_WING -> {
                dash(player, 1.2, 0.35);
                coneDamage(player, 14.0, 0.7, 10.0F, ParticleTypes.CLOUD);
            }
            case FROST_WHIP -> {
                for (LivingEntity t : enemies(player, 20.0, false)) {
                    pullToward(t, player.position(), 0.9);
                    effect(t, MobEffects.MOVEMENT_SLOWDOWN, 100, 2);
                }
            }
            case SCORCHING_FLAME -> {
                effect(player, MobEffects.FIRE_RESISTANCE, FULL_CONTROL_TICKS, 0);
                for (LivingEntity t : enemies(player, 16.0, true)) {
                    t.setSecondsOnFire(4);
                }
            }
            case TIME_PIERCING -> message(player, "斬撃は5秒後に届く");
            case RADIANT_LIGHT, VERDURAS_ANIMA -> healAllies(player, 16.0, 6.0F);
            default -> { /* aura handled in tick */ }
        }
    }

    private static void startMemoryRelease(ServerPlayer player, State state, int now) {
        state.phase = Phase.MEMORY_RELEASE;
        state.endTick = now + MEMORY_RELEASE_TICKS;
        message(player, state.weapon.jp + " 記憶解放術 発動");
        sound(player, SoundEvents.BEACON_POWER_SELECT, 1.0F, 0.8F);
        boolean instant = false;
        switch (state.weapon) {
            case BLUE_ROSE -> {
                state.lockPos = player.position();
                broadcastFrozenVisual(player, true); // self-freeze ice visual
            }
            case RED_ROSE -> {
                for (LivingEntity t : enemies(player, 30.0, false)) {
                    if (state.frozenMobs.add(t.getUUID())) {
                        freezeMob(t, true);
                    }
                }
            }
            case NIGHT_SKY -> {
                // 夜空の領域 opening: purple dragon erupts + rings + flash.
                dragonBurst(player);
                ring(player, player.position(), 8.0, NIGHT_DEEP);
                pillar(player, player.position(), NIGHT_DEEP);
                player.serverLevel().sendParticles(ParticleTypes.FLASH,
                        player.getX(), player.getY() + 2.0, player.getZ(), 1, 0, 0, 0, 0);
                sound(player, SoundEvents.ENDER_DRAGON_GROWL, 0.6F, 0.6F);
                sound(player, SoundEvents.BEACON_POWER_SELECT, 1.0F, 0.5F);
            }
            case FRAGRANT_OLIVE -> state.endTick = now + 10 * 20;
            case TIME_PIERCING -> {
                // 過去を斬る: strike where enemies were 5 seconds ago.
                timePastSlash(player, state, now);
                instant = true;
            }
            case HEAVEN_PIERCING -> {
                // Omnidirectional light; canonically also harms the user.
                for (LivingEntity t : enemies(player, 20.0, true)) {
                    damage(player, t, 24.0F);
                    pillar(player, t.position(), ParticleTypes.END_ROD);
                }
                if (player.getHealth() > 5.0F) {
                    player.setHealth(player.getHealth() - 4.0F);
                }
                instant = true;
            }
            case SCORCHING_FLAME -> {
                Vec3 target = lookTarget(player, 32.0);
                areaDamage(player, target, 8.0, 30.0F, true);
                ring(player, target, 8.0, ParticleTypes.FLAME);
                sound(player, SoundEvents.GENERIC_EXPLODE, 1.0F, 0.7F);
                instant = true;
            }
            case BLACK_LILY -> {
                coneDamage(player, 18.0, 0.8, 34.0F, ParticleTypes.SQUID_INK);
                instant = true;
            }
            case TWIN_WING -> {
                beam(player, 40.0, 3.0, 30.0F, ParticleTypes.CLOUD, false);
                instant = true;
            }
            case FROST_WHIP -> {
                state.endTick = now + 5 * 20;
                dash(player, 1.6, 0.2);
                for (LivingEntity t : enemies(player, 10.0, false)) {
                    freezeMob(t, false); // 霜麟鞭: no rose ice visual
                    state.frozenMobs.add(t.getUUID());
                    damage(player, t, 16.0F);
                }
            }
            case RADIANT_LIGHT -> {
                healAllies(player, 24.0, 40.0F);
                for (LivingEntity t : enemies(player, 20.0, true)) {
                    damage(player, t, 22.0F);
                    effect(t, MobEffects.BLINDNESS, 100, 0);
                }
                ring(player, player.position(), 10.0, ParticleTypes.END_ROD);
                instant = true;
            }
            case ANNIHILATE_RAY -> {
                coneDamage(player, 36.0, 0.55, 36.0F, ParticleTypes.END_ROD);
                sound(player, SoundEvents.BEACON_DEACTIVATE, 1.0F, 1.6F);
                instant = true;
            }
            case VERDURAS_ANIMA -> {
                for (ServerPlayer ally : allies(player, 24.0)) {
                    ally.heal(40.0F);
                    ally.removeAllEffects();
                    effect(ally, MobEffects.DAMAGE_RESISTANCE, 600, 1);
                    effect(ally, MobEffects.ABSORPTION, 600, 2);
                }
                ring(player, player.position(), 10.0, ParticleTypes.HAPPY_VILLAGER);
                instant = true;
            }
            case SILVARY_ETERNITY -> {
                for (LivingEntity t : enemies(player, 20.0, true)) {
                    damage(player, t, 26.0F);
                    effect(t, MobEffects.MOVEMENT_SLOWDOWN, 120, 2);
                    pillar(player, t.position(), ParticleTypes.ELECTRIC_SPARK);
                }
                sound(player, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.7F, 1.2F);
                instant = true;
            }
        }
        if (instant) {
            endState(player.getUUID(), state, player, true);
        }
    }

    // ------------------------------------------------------------------ tick

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        int now = event.getServer().getTickCount();
        for (UUID playerId : new ArrayList<>(STATES.keySet())) {
            State state = STATES.get(playerId);
            if (state == null) {
                continue;
            }
            ServerPlayer player = state.level.getServer().getPlayerList().getPlayer(playerId);
            if (player == null) {
                endState(playerId, state, null, false);
                continue;
            }
            tickState(player, state, now);
        }
        tickPendingSkills(event.getServer(), now);
        tickStarburstCombos(event.getServer(), now);
        tickDualWieldHint(event.getServer());
        tickDelayedCuts(event.getServer(), now);
        Incarnation.tick(event.getServer(), now);
    }

    private static void tickState(ServerPlayer player, State state, int now) {
        // 雙翼刃 exception: while the thrown blade is in flight the hand is
        // empty, but that is not "unequipping" - the art (and its aura)
        // continues until the blade returns; if it returns to the inventory
        // instead of the hand, the next tick cancels as a normal unequip.
        boolean twinBladeThrown = state.weapon == Weapon.TWIN_WING
                && !player.getMainHandItem().is(state.weapon.item.get())
                && player.level() == state.level
                && twinBladeInFlight(player);
        if ((!player.getMainHandItem().is(state.weapon.item.get()) && !twinBladeThrown)
                || player.level() != state.level) {
            boolean memory = state.phase == Phase.MEMORY_RELEASE;
            endState(player.getUUID(), state, player, memory);
            message(player, (memory ? "記憶解放術" : "武装完全支配術") + " 解除（武器を持ち替えた）");
            return;
        }
        tickFrozen(player, state, now);
        if (state.weapon == Weapon.TIME_PIERCING && now % 5 == 0) {
            samplePositions(player, state, now);
        }
        if (state.phase == Phase.FULL_CONTROL) {
            tickFullControlAura(player, state, now);
        } else {
            tickMemoryAura(player, state, now);
        }
        if (now >= state.endTick) {
            boolean memory = state.phase == Phase.MEMORY_RELEASE;
            endState(player.getUUID(), state, player, memory);
            message(player, (memory ? "記憶解放術" : "武装完全支配術") + " 終了");
        }
    }

    /** True while this player's thrown 雙翼刃 projectile is still flying. */
    private static boolean twinBladeInFlight(ServerPlayer player) {
        return !player.serverLevel().getEntitiesOfClass(ThrownWeaponEntity.class,
                player.getBoundingBox().inflate(80.0),
                e -> e.getItemStack().is(ModItems.TWIN_WING_BLADE.get())
                        && e.getOwner() != null
                        && e.getOwner().getUUID().equals(player.getUUID())).isEmpty();
    }

    private static void tickFrozen(ServerPlayer player, State state, int now) {
        List<UUID> gone = new ArrayList<>();
        for (UUID id : state.frozenMobs) {
            Entity e = state.level.getEntity(id);
            if (e == null) {
                // fix12: chunk unloaded (or entity removed). Keep the
                // freeze registered; do not drop the refcount as if it
                // died. If the art ends while unloaded, the persistent
                // tag restores NoAI when the mob next loads.
                continue;
            }
            if (!(e instanceof LivingEntity living) || !living.isAlive()) {
                gone.add(id);
                continue;
            }
            living.setDeltaMovement(Vec3.ZERO);
            living.fallDistance = 0.0F;
            if (state.weapon == Weapon.BLUE_ROSE || state.weapon == Weapon.RED_ROSE
                    || state.weapon == Weapon.FROST_WHIP) {
                living.setTicksFrozen(FROZEN_TICKS_VISUAL);
                if (isRose(state.weapon) && now % 20 == 0) {
                    // Refresh ice visual (late joiners / new trackers);
                    // client entries expire ~2 s after refreshes stop.
                    broadcastFrozenVisual(living, true);
                }
                if (now % 10 == 0) {
                    state.level.sendParticles(ParticleTypes.SNOWFLAKE,
                            living.getX(), living.getY() + 1.0, living.getZ(),
                            3, 0.3, 0.5, 0.3, 0.01);
                }
            }
        }
        for (UUID id : gone) {
            state.frozenMobs.remove(id);
            decrementFrozenRef(id, isRose(state.weapon));
        }
    }

    private static void tickFullControlAura(ServerPlayer player, State state, int now) {
        switch (state.weapon) {
            case NIGHT_SKY -> {
                dragonAura(player, now, false);
                if (now % 20 == 0) {
                    for (LivingEntity t : enemies(player, 16.0, true)) {
                        effect(t, MobEffects.BLINDNESS, 40, 0);
                        effect(t, MobEffects.WEAKNESS, 40, 0);
                        damage(player, t, 2.0F);
                        pillar(player, t.position(), NIGHT_DEEP);
                    }
                    ring(player, player.position(), 6.0, NIGHT_DEEP);
                    sound(player, SoundEvents.BEACON_AMBIENT, 0.5F, 0.7F);
                }
            }
            case RED_ROSE -> {
                if (now % 20 == 0) {
                    float healed = 0.0F;
                    for (UUID id : state.frozenMobs) {
                        Entity e = state.level.getEntity(id);
                        if (e instanceof LivingEntity living && living.isAlive()) {
                            damage(player, living, 1.0F);
                            healed += 0.5F;
                        }
                    }
                    if (healed > 0) {
                        player.heal(healed);
                    }
                }
            }
            case FRAGRANT_OLIVE -> {
                petalSwirl(player, now, 6.0, 14);
                if (now % 10 == 0) {
                    for (LivingEntity t : enemies(player, 9.0, true)) {
                        damage(player, t, 3.0F);
                    }
                }
            }
            case TIME_PIERCING -> {
                if (now % 10 == 0) {
                    ring(player, player.position(), 3.0, ParticleTypes.ENCHANT);
                }
            }
            case HEAVEN_PIERCING, ANNIHILATE_RAY -> {
                if (now % 20 == 0) {
                    beam(player, 32.0, 1.5, 7.0F, ParticleTypes.END_ROD, false);
                }
            }
            case SCORCHING_FLAME -> {
                if (now % 20 == 0) {
                    for (LivingEntity t : enemies(player, 12.0, true)) {
                        t.setSecondsOnFire(3);
                    }
                    ring(player, player.position(), 5.0, ParticleTypes.FLAME);
                }
            }
            case BLACK_LILY -> {
                if (now % 20 == 0) {
                    for (LivingEntity t : enemies(player, 14.0, false)) {
                        effect(t, MobEffects.MOVEMENT_SLOWDOWN, 40, 4);
                        effect(t, MobEffects.POISON, 40, 0);
                    }
                }
            }
            case TWIN_WING -> {
                effect(player, MobEffects.MOVEMENT_SPEED, 30, 1);
                effect(player, MobEffects.JUMP, 30, 1);
                effect(player, MobEffects.SLOW_FALLING, 30, 0);
                if (now % 10 == 0) {
                    for (LivingEntity t : enemies(player, 6.0, true)) {
                        damage(player, t, 2.0F);
                    }
                }
            }
            case FROST_WHIP -> {
                if (now % 20 == 0) {
                    for (LivingEntity t : enemies(player, 14.0, false)) {
                        effect(t, MobEffects.MOVEMENT_SLOWDOWN, 40, 2);
                    }
                }
            }
            case RADIANT_LIGHT -> {
                if (now % 20 == 0) {
                    healAllies(player, 16.0, 1.0F);
                    for (ServerPlayer ally : allies(player, 16.0)) {
                        effect(ally, MobEffects.DAMAGE_RESISTANCE, 40, 0);
                    }
                }
            }
            case VERDURAS_ANIMA -> {
                if (now % 20 == 0) {
                    healAllies(player, 16.0, 1.0F);
                    for (LivingEntity t : enemies(player, 14.0, true)) {
                        effect(t, MobEffects.WEAKNESS, 40, 1);
                    }
                }
            }
            case SILVARY_ETERNITY -> {
                effect(player, MobEffects.DAMAGE_RESISTANCE, 30, 0);
                if (now % 10 == 0) {
                    for (LivingEntity t : enemies(player, 7.0, true)) {
                        damage(player, t, 3.0F);
                    }
                    ring(player, player.position(), 4.0, ParticleTypes.ELECTRIC_SPARK);
                }
            }
            default -> { }
        }
    }

    private static void tickMemoryAura(ServerPlayer player, State state, int now) {
        switch (state.weapon) {
            case BLUE_ROSE -> {
                player.setDeltaMovement(Vec3.ZERO);
                player.fallDistance = 0.0F;
                player.setTicksFrozen(FROZEN_TICKS_VISUAL);
                if (now % 20 == 0) {
                    broadcastFrozenVisual(player, true);
                }
                if (state.lockPos != null
                        && player.position().distanceToSqr(state.lockPos) > 0.0001) {
                    player.teleportTo(state.level, state.lockPos.x, state.lockPos.y, state.lockPos.z,
                            player.getYRot(), player.getXRot());
                }
                if (now % 20 == 0) {
                    for (UUID id : state.frozenMobs) {
                        Entity e = state.level.getEntity(id);
                        if (e instanceof LivingEntity living && living.isAlive()) {
                            living.hurt(state.level.damageSources().magic(), 1.0F);
                        }
                    }
                    if (player.getHealth() > 1.0F) {
                        player.setHealth(Math.max(1.0F, player.getHealth() - 1.0F));
                    }
                }
            }
            case RED_ROSE -> {
                if (now % 20 == 0) {
                    float healed = 0.0F;
                    for (UUID id : state.frozenMobs) {
                        Entity e = state.level.getEntity(id);
                        if (e instanceof LivingEntity living && living.isAlive()) {
                            damage(player, living, 3.0F);
                            healed += 1.5F;
                        }
                    }
                    if (healed > 0) {
                        player.heal(healed);
                    }
                    ring(player, player.position(), 8.0, ParticleTypes.HEART);
                }
            }
            case NIGHT_SKY -> {
                dragonAura(player, now, true);
                if (now % 20 == 0) {
                    float absorbed = 0.0F;
                    for (LivingEntity t : enemies(player, 24.0, true)) {
                        effect(t, MobEffects.BLINDNESS, 40, 0);
                        effect(t, MobEffects.WEAKNESS, 40, 1);
                        damage(player, t, 3.0F);
                        absorbed += 1.0F;
                    }
                    if (absorbed > 0) {
                        player.heal(Math.min(absorbed, 4.0F));
                        effect(player, MobEffects.DAMAGE_BOOST, 40, 1);
                    }
                    ring(player, player.position(), 10.0, NIGHT_DEEP);
                    sound(player, SoundEvents.WARDEN_HEARTBEAT, 0.7F, 0.8F);
                }
            }
            case FRAGRANT_OLIVE -> {
                petalSwirl(player, now, 11.0, 30);
                if (now % 10 == 0) {
                    for (LivingEntity t : enemies(player, 16.0, true)) {
                        damage(player, t, 6.0F);
                        t.setDeltaMovement(t.getDeltaMovement().add(0, 0.25, 0));
                    }
                }
            }
            default -> { }
        }
    }

    private static void endState(UUID playerId, State state, ServerPlayer player, boolean memory) {
        for (UUID id : state.frozenMobs) {
            Entity e = state.level.getEntity(id);
            if (e instanceof LivingEntity living) {
                unfreezeMob(living, isRose(state.weapon));
            } else {
                decrementFrozenRef(id, isRose(state.weapon));
            }
        }
        STATES.remove(playerId);
        if (player != null && state.weapon == Weapon.BLUE_ROSE
                && state.phase == Phase.MEMORY_RELEASE) {
            broadcastFrozenVisual(player, false); // self-freeze ends
        }
        if (player != null && state.weapon == Weapon.FRAGRANT_OLIVE) {
            setPetalsOut(player, false);
        }
        if (player != null) {
            player.setTicksFrozen(0);
            int now = player.server.getTickCount();
            if (!player.isCreative()) {
                COOLDOWN_END.put(playerId,
                        now + (memory ? COOLDOWN_MEMORY_TICKS : COOLDOWN_FULL_TICKS));
            }
        }
    }

    // ------------------------------------------------------------ sword skills

    private static void linearThrust(ServerPlayer player) {
        dash(player, 1.5, 0.15);
        coneDamage(player, 8.0, 0.92, 12.0F, ParticleTypes.CRIT);
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.6F);
    }

    private static void horizontalSlash(ServerPlayer player) {
        for (LivingEntity t : enemies(player, 5.5, true)) {
            damage(player, t, 10.0F);
            knockback(t, player.position(), 0.7);
        }
        ring(player, player.position(), 4.0, ParticleTypes.SWEEP_ATTACK);
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.0F);
    }

    // ---------------------------------------------------------------- helpers

    static boolean isBoss(LivingEntity e) {
        EntityType<?> type = e.getType();
        return type == EntityType.ENDER_DRAGON || type == EntityType.WITHER
                || type == EntityType.WARDEN || e.getMaxHealth() >= BOSS_MAX_HEALTH;
    }

    /** fix12: hostile for damage purposes. EnderDragon is not a Monster,
     *  so it was silently immune to every art/skill; hard-CC callers pass
     *  includeBosses=false, which still excludes it (and other bosses). */
    static boolean isHostile(LivingEntity e) {
        return e instanceof Monster || e instanceof EnderDragon;
    }

    /** Enemies = hostile mobs only. Allies are never included. */
    static List<LivingEntity> enemies(ServerPlayer player, double radius, boolean includeBosses) {
        ServerLevel level = player.serverLevel();
        AABB box = player.getBoundingBox().inflate(radius);
        return level.getEntitiesOfClass(LivingEntity.class, box, e ->
                e != player && e.isAlive() && isHostile(e)
                        && !(e instanceof TamableAnimal tamable && tamable.isOwnedBy(player))
                        && (includeBosses || !isBoss(e))
                        && e.distanceToSqr(player) <= radius * radius);
    }

    static List<ServerPlayer> allies(ServerPlayer player, double radius) {
        List<ServerPlayer> result = new ArrayList<>();
        for (ServerPlayer other : player.serverLevel().players()) {
            if (other.distanceToSqr(player) <= radius * radius) {
                result.add(other);
            }
        }
        return result;
    }

    static void healAllies(ServerPlayer player, double radius, float amount) {
        for (ServerPlayer ally : allies(player, radius)) {
            ally.heal(amount);
        }
    }

    static void damage(ServerPlayer player, LivingEntity target, float amount) {
        var source = player.serverLevel().damageSources().playerAttack(player);
        if (target instanceof EnderDragon dragon) {
            // EnderDragon.hurt(source, amount) always returns false;
            // damage must go through a body part (head = full damage).
            dragon.hurt(dragon.head, source, amount);
        } else {
            target.hurt(source, amount);
        }
    }

    static void effect(LivingEntity e, net.minecraft.world.effect.MobEffect effect,
                       int ticks, int amplifier) {
        e.addEffect(new MobEffectInstance(effect, ticks, amplifier, false, false));
    }

    static void dash(ServerPlayer player, double power, double up) {
        Vec3 look = player.getLookAngle();
        player.setDeltaMovement(look.x * power, Math.max(up, look.y * power * 0.5), look.z * power);
        player.hurtMarked = true;
    }

    static void knockback(LivingEntity target, Vec3 from, double power) {
        Vec3 dir = target.position().subtract(from);
        if (dir.lengthSqr() > 0.001) {
            dir = dir.normalize();
            target.setDeltaMovement(dir.x * power, 0.35, dir.z * power);
            target.hurtMarked = true;
        }
    }

    private static void pullToward(LivingEntity target, Vec3 to, double power) {
        Vec3 dir = to.subtract(target.position());
        if (dir.lengthSqr() > 1.0) {
            dir = dir.normalize();
            target.setDeltaMovement(dir.x * power, 0.3, dir.z * power);
            target.hurtMarked = true;
        }
    }

    /** Piercing beam along look direction. */
    private static void beam(ServerPlayer player, double length, double width,
                             float dmg, ParticleOptions particle, boolean absorb) {
        ServerLevel level = player.serverLevel();
        Vec3 start = player.getEyePosition();
        Vec3 dir = player.getLookAngle();
        for (double d = 1.0; d <= length; d += 1.0) {
            Vec3 p = start.add(dir.scale(d));
            level.sendParticles(particle, p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0.0);
        }
        float healed = 0.0F;
        for (LivingEntity t : enemies(player, length, true)) {
            Vec3 to = t.getEyePosition().subtract(start);
            double along = to.dot(dir);
            if (along < 0 || along > length) {
                continue;
            }
            double distSq = to.lengthSqr() - along * along;
            if (distSq <= width * width) {
                damage(player, t, dmg);
                healed += 2.0F;
            }
        }
        if (absorb && healed > 0) {
            player.heal(Math.min(healed, 6.0F));
        }
        sound(player, SoundEvents.BEACON_AMBIENT, 0.8F, 1.8F);
    }

    static void coneDamage(ServerPlayer player, double length, double cosAngle,
                           float dmg, ParticleOptions particle) {
        Vec3 dir = player.getLookAngle();
        for (LivingEntity t : enemies(player, length, true)) {
            Vec3 to = t.position().subtract(player.position());
            if (to.lengthSqr() > 0.01 && to.normalize().dot(dir) >= cosAngle) {
                damage(player, t, dmg);
                knockback(t, player.position(), 0.6);
            }
        }
        ring(player, player.position().add(dir.scale(3.0)), 2.0, particle);
    }

    private static Vec3 lookTarget(ServerPlayer player, double maxDist) {
        Vec3 start = player.getEyePosition();
        Vec3 dir = player.getLookAngle();
        for (double d = 1.0; d <= maxDist; d += 1.0) {
            Vec3 p = start.add(dir.scale(d));
            if (!player.serverLevel().getBlockState(
                    net.minecraft.core.BlockPos.containing(p)).isAir()) {
                return p;
            }
        }
        return start.add(dir.scale(maxDist));
    }

    private static void areaDamage(ServerPlayer player, Vec3 center, double radius,
                                   float dmg, boolean ignite) {
        AABB box = new AABB(center, center).inflate(radius);
        for (LivingEntity t : player.serverLevel().getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && isHostile(e)
                        && e.position().distanceToSqr(center) <= radius * radius)) {
            damage(player, t, dmg);
            if (ignite) {
                t.setSecondsOnFire(6);
            }
        }
    }

    static void ring(ServerPlayer player, Vec3 center, double radius, ParticleOptions particle) {
        ServerLevel level = player.serverLevel();
        for (int i = 0; i < 24; i++) {
            double angle = Math.PI * 2 * i / 24;
            level.sendParticles(particle,
                    center.x + Math.cos(angle) * radius, center.y + 1.0,
                    center.z + Math.sin(angle) * radius, 1, 0, 0.2, 0, 0.0);
        }
    }

    private static void pillar(ServerPlayer player, Vec3 pos, ParticleOptions particle) {
        player.serverLevel().sendParticles(particle, pos.x, pos.y + 2.0, pos.z,
                30, 0.3, 2.0, 0.3, 0.05);
    }

    static void sound(ServerPlayer player, net.minecraft.sounds.SoundEvent sound,
                      float volume, float pitch) {
        player.serverLevel().playSound(null, player.blockPosition(), sound,
                SoundSource.PLAYERS, volume, pitch);
    }

    // ----------------------------------------------------------------- freeze

    private static boolean isRose(Weapon weapon) {
        return weapon == Weapon.BLUE_ROSE || weapon == Weapon.RED_ROSE;
    }

    /** @param roseFreeze true for 青薔薇/赤薔薇 (ice-encased-feet visual,
     *  fix9); false for 霜麟鞭. */
    private static void freezeMob(LivingEntity e, boolean roseFreeze) {
        UUID id = e.getUUID();
        int count = FROZEN_REFCOUNT.merge(id, 1, Integer::sum);
        if (count == 1 && e instanceof Mob mob) {
            ORIGINAL_NO_AI.put(id, mob.isNoAi());
            // fix12: persist on the entity itself. NoAI is saved to NBT,
            // so without this a chunk unload/reload left the mob AI-less
            // forever once the in-memory refcount was gone.
            mob.getPersistentData().putBoolean(FROZEN_TAG, true);
            mob.getPersistentData().putBoolean(FROZEN_ORIGINAL_NO_AI_TAG, mob.isNoAi());
            mob.setNoAi(true);
        }
        e.setDeltaMovement(Vec3.ZERO);
        e.setTicksFrozen(FROZEN_TICKS_VISUAL);
        if (roseFreeze
                && ROSE_FROZEN_REFCOUNT.merge(id, 1, Integer::sum) == 1) {
            broadcastFrozenVisual(e, true);
        }
    }

    private static void unfreezeMob(LivingEntity e, boolean roseFreeze) {
        UUID id = e.getUUID();
        if (roseFreeze) {
            decrementRoseFrozenRef(id, e);
        }
        int count = FROZEN_REFCOUNT.getOrDefault(id, 1) - 1;
        if (count <= 0) {
            FROZEN_REFCOUNT.remove(id);
            if (e instanceof Mob mob) {
                mob.setNoAi(mob.getPersistentData().contains(FROZEN_ORIGINAL_NO_AI_TAG)
                        ? mob.getPersistentData().getBoolean(FROZEN_ORIGINAL_NO_AI_TAG)
                        : ORIGINAL_NO_AI.getOrDefault(id, false));
                mob.getPersistentData().remove(FROZEN_TAG);
                mob.getPersistentData().remove(FROZEN_ORIGINAL_NO_AI_TAG);
            }
            ORIGINAL_NO_AI.remove(id);
            e.setTicksFrozen(0);
        } else {
            FROZEN_REFCOUNT.put(id, count);
        }
    }

    /** fix12: a mob that was frozen when its chunk unloaded (and whose
     *  freeze has since ended) gets its original NoAI back on load. If a
     *  freeze is still registered for it, it stays frozen. */
    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()
                || !(event.getEntity() instanceof Mob mob)
                || !mob.getPersistentData().getBoolean(FROZEN_TAG)
                || FROZEN_REFCOUNT.containsKey(mob.getUUID())) {
            return;
        }
        mob.setNoAi(mob.getPersistentData().getBoolean(FROZEN_ORIGINAL_NO_AI_TAG));
        mob.getPersistentData().remove(FROZEN_TAG);
        mob.getPersistentData().remove(FROZEN_ORIGINAL_NO_AI_TAG);
        mob.setTicksFrozen(0);
    }

    private static void decrementFrozenRef(UUID id, boolean roseFreeze) {
        if (roseFreeze) {
            decrementRoseFrozenRef(id, null);
        }
        int count = FROZEN_REFCOUNT.getOrDefault(id, 1) - 1;
        if (count <= 0) {
            FROZEN_REFCOUNT.remove(id);
            ORIGINAL_NO_AI.remove(id);
        } else {
            FROZEN_REFCOUNT.put(id, count);
        }
    }

    private static void decrementRoseFrozenRef(UUID id, Entity entityOrNull) {
        Integer current = ROSE_FROZEN_REFCOUNT.get(id);
        if (current == null) {
            return; // was not rose-frozen (e.g. 霜麟鞭 only)
        }
        if (current <= 1) {
            ROSE_FROZEN_REFCOUNT.remove(id);
            if (entityOrNull != null) {
                broadcastFrozenVisual(entityOrNull, false);
            }
            // entity gone (death/despawn): client entry expires by itself
        } else {
            ROSE_FROZEN_REFCOUNT.put(id, current - 1);
        }
    }

    /** Sync the rose-freeze ice visual to everyone tracking the entity
     *  (plus the entity itself when it is a player: self-freeze). */
    private static void broadcastFrozenVisual(Entity e, boolean frozen) {
        ModNetwork.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> e),
                new ModNetwork.FrozenVisualPacket(e.getId(), frozen));
    }

    // ---------------------------------------------------------------- cleanup

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            setPetalsOut(player, false); // stale transparent-blade flag
            // fix12: restore cooldowns parked at logout (remaining ticks;
            // offline time does not tick them down, so no relog bypass).
            int now = player.server.getTickCount();
            var data = player.getPersistentData();
            int cooldown = data.getInt(COOLDOWN_REMAINING_TAG);
            if (cooldown > 0
                    && COOLDOWN_END.getOrDefault(player.getUUID(), 0) <= now) {
                COOLDOWN_END.put(player.getUUID(), now + cooldown);
            }
            int swordCooldown = data.getInt(SWORD_COOLDOWN_REMAINING_TAG);
            if (swordCooldown > 0 && SWORD_SKILL_COOLDOWN_END
                    .getOrDefault(player.getUUID(), 0) <= now) {
                SWORD_SKILL_COOLDOWN_END.put(player.getUUID(), now + swordCooldown);
            }
            data.remove(COOLDOWN_REMAINING_TAG);
            data.remove(SWORD_COOLDOWN_REMAINING_TAG);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID playerId = event.getEntity().getUUID();
        State state = STATES.get(playerId);
        if (event.getEntity() instanceof ServerPlayer player) {
            setPetalsOut(player, false);
            if (state != null) {
                // fix12: same end rules as a normal finish (cooldown
                // included), not a free reset via relog.
                endState(playerId, state, player,
                        state.phase == Phase.MEMORY_RELEASE);
            }
            int now = player.server.getTickCount();
            var data = player.getPersistentData();
            int cooldown = COOLDOWN_END.getOrDefault(playerId, 0) - now;
            if (cooldown > 0) {
                data.putInt(COOLDOWN_REMAINING_TAG, cooldown);
            } else {
                data.remove(COOLDOWN_REMAINING_TAG);
            }
            int swordCooldown = SWORD_SKILL_COOLDOWN_END.getOrDefault(playerId, 0) - now;
            if (swordCooldown > 0) {
                data.putInt(SWORD_COOLDOWN_REMAINING_TAG, swordCooldown);
            } else {
                data.remove(SWORD_COOLDOWN_REMAINING_TAG);
            }
        } else if (state != null) {
            endState(playerId, state, null, false);
        }
        // Cooldown deadlines stay in the maps for a same-session relog
        // (playerdata may already be saved when this event fires, so the
        // parked persistent-data copy alone is not reliable); they are
        // cleared on server stop. The parked copy covers restarts.
        PENDING_SKILLS.remove(playerId);
        STARBURST_COMBOS.remove(playerId);
        DUAL_NEXT_MAIN.remove(playerId);
        DUAL_LAST_ATTACK_TICK.remove(playerId);
        DUAL_WIELDING.remove(playerId);
        Incarnation.clear(playerId);
    }

    /** fix12: tick-based deadlines/state must not leak into the next
     *  world in the same JVM (integrated server restart). Frozen mobs
     *  keep their persistent tag and are restored on next load. */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        STATES.clear();
        COOLDOWN_END.clear();
        SWORD_SKILL_COOLDOWN_END.clear();
        PENDING_SKILLS.clear();
        STARBURST_COMBOS.clear();
        DUAL_NEXT_MAIN.clear();
        DUAL_LAST_ATTACK_TICK.clear();
        DUAL_WIELDING.clear();
        DELAYED_CUTS.clear();
        FROZEN_REFCOUNT.clear();
        ROSE_FROZEN_REFCOUNT.clear();
        ORIGINAL_NO_AI.clear();
        Incarnation.DATA.clear();
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            State state = STATES.get(player.getUUID());
            setPetalsOut(player, false);
            if (state != null) {
                // fix12: death ends the art with the normal cooldown,
                // same as expiry/unequip.
                endState(player.getUUID(), state, player,
                        state.phase == Phase.MEMORY_RELEASE);
            }
            Incarnation.clear(player.getUUID());
            PENDING_SKILLS.remove(player.getUUID());
            STARBURST_COMBOS.remove(player.getUUID());
            DUAL_NEXT_MAIN.remove(player.getUUID());
            DUAL_LAST_ATTACK_TICK.remove(player.getUUID());
            DUAL_WIELDING.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (tryQueueDelayedCut(event)) {
            return; // cut lands in 5 s; 心意 registers when it lands
        }
        Incarnation.onHurt(event);
    }

    /**
     * 時穿剣 武装完全支配術: melee cuts do no damage now; the same damage
     * lands exactly 5 seconds later on the same enemy, wherever it went.
     */
    private static boolean tryQueueDelayedCut(LivingHurtEvent event) {
        if (applyingDelayedCut || event.getAmount() <= 0) {
            return false;
        }
        LivingEntity target = event.getEntity();
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)
                || event.getSource().getDirectEntity() != player
                || !isHostile(target)) {
            return false;
        }
        State state = STATES.get(player.getUUID());
        if (state == null || state.weapon != Weapon.TIME_PIERCING
                || state.phase != Phase.FULL_CONTROL
                || !player.getMainHandItem().is(ModItems.TIME_PIERCING_SWORD.get())) {
            return false;
        }
        int now = player.server.getTickCount();
        DELAYED_CUTS.add(new DelayedCut(player.getUUID(), player.serverLevel(),
                target.getUUID(), event.getAmount(), now + TIME_DELAY_TICKS));
        event.setCanceled(true);
        // Time-mark on the victim: clock particles + tick sound.
        player.serverLevel().sendParticles(ParticleTypes.ENCHANT,
                target.getX(), target.getY() + 1.2, target.getZ(), 12, 0.3, 0.5, 0.3, 0.05);
        player.serverLevel().sendParticles(ParticleTypes.END_ROD,
                target.getX(), target.getY() + 1.2, target.getZ(), 4, 0.2, 0.4, 0.2, 0.0);
        sound(player, SoundEvents.NOTE_BLOCK_HAT.value(), 0.8F, 1.8F);
        message(player, "5秒後に切れる");
        return true;
    }

    private static void tickDelayedCuts(net.minecraft.server.MinecraftServer server, int now) {
        if (DELAYED_CUTS.isEmpty()) {
            return;
        }
        for (DelayedCut cut : new ArrayList<>(DELAYED_CUTS)) {
            Entity e = cut.level().getEntity(cut.targetId());
            if (!(e instanceof LivingEntity target) || !target.isAlive()) {
                DELAYED_CUTS.remove(cut); // died / despawned first: cut fizzles
                continue;
            }
            if (now % 10 == 0) {
                cut.level().sendParticles(ParticleTypes.ENCHANT,
                        target.getX(), target.getY() + 1.2, target.getZ(),
                        3, 0.3, 0.5, 0.3, 0.02);
            }
            if (now < cut.dueTick()) {
                continue;
            }
            DELAYED_CUTS.remove(cut);
            ServerPlayer player = server.getPlayerList().getPlayer(cut.playerId());
            applyingDelayedCut = true;
            try {
                if (player != null && player.level() == cut.level()) {
                    damage(player, target, cut.amount());
                } else {
                    target.hurt(cut.level().damageSources().magic(), cut.amount());
                }
            } finally {
                applyingDelayedCut = false;
            }
            cut.level().sendParticles(ParticleTypes.SWEEP_ATTACK,
                    target.getX(), target.getY() + 1.0, target.getZ(), 2, 0.2, 0.2, 0.2, 0.0);
            cut.level().sendParticles(ParticleTypes.CRIT,
                    target.getX(), target.getY() + 1.0, target.getZ(), 10, 0.3, 0.5, 0.3, 0.1);
            cut.level().playSound(null, target.blockPosition(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 1.4F);
        }
    }

    /** 時穿剣： record nearby enemy positions for the past-slash. */
    private static void samplePositions(ServerPlayer player, State state, int now) {
        state.playerHistory.addLast(new PosSample(now, player.position()));
        while (!state.playerHistory.isEmpty()
                && now - state.playerHistory.peekFirst().tick() > TIME_DELAY_TICKS + 20) {
            state.playerHistory.pollFirst();
        }
        for (LivingEntity t : enemies(player, 40.0, true)) {
            Deque<PosSample> history =
                    state.posHistory.computeIfAbsent(t.getUUID(), id -> new ArrayDeque<>());
            history.addLast(new PosSample(now, t.position()));
            while (!history.isEmpty()
                    && now - history.peekFirst().tick() > TIME_DELAY_TICKS + 20) {
                history.pollFirst();
            }
        }
        state.posHistory.entrySet().removeIf(entry -> entry.getValue().isEmpty()
                || now - entry.getValue().peekLast().tick() > TIME_DELAY_TICKS + 20);
    }

    /**
     * 時穿剣 記憶解放術「過去を斬る」: every enemy that was within 16 m of
     * the player 5 seconds ago is cut now, even if it has since fled
     * (enemies that only just arrived are not hit). If the art was released
     * before 5 s of history exists, the oldest sample is used instead.
     */
    private static void timePastSlash(ServerPlayer player, State state, int now) {
        int pastTick = now - TIME_DELAY_TICKS;
        // fix12: only fall back to the oldest sample when the art itself
        // has not been running for 5 s yet; an enemy that merely arrived
        // recently must not be hit via its oldest (recent) sample.
        boolean shortHistory = now - state.startTick < TIME_DELAY_TICKS;
        Vec3 playerPast = null;
        for (PosSample sample : state.playerHistory) {
            if (sample.tick() <= pastTick) {
                playerPast = sample.pos();
            } else {
                break;
            }
        }
        if (playerPast == null) {
            if (!shortHistory || state.playerHistory.isEmpty()) {
                message(player, "5秒前の敵 0体を斬った");
                return;
            }
            playerPast = state.playerHistory.peekFirst().pos();
        }
        int hits = 0;
        for (Map.Entry<UUID, Deque<PosSample>> entry : state.posHistory.entrySet()) {
            PosSample past = null;
            for (PosSample sample : entry.getValue()) {
                if (sample.tick() <= pastTick) {
                    past = sample;
                } else {
                    break;
                }
            }
            if (past == null && shortHistory) {
                past = entry.getValue().peekFirst();
            }
            // fix12: enemy-then vs player-then (was player-now).
            if (past == null || past.pos().distanceToSqr(playerPast) > 16.0 * 16.0) {
                continue;
            }
            Entity e = state.level.getEntity(entry.getKey());
            if (!(e instanceof LivingEntity target) || !target.isAlive()
                    || target.distanceToSqr(player) > 64.0 * 64.0) {
                continue;
            }
            // Slash visual at the past position, trail to the present body.
            state.level.sendParticles(ParticleTypes.SWEEP_ATTACK,
                    past.pos().x, past.pos().y + 1.0, past.pos().z, 3, 0.3, 0.3, 0.3, 0.0);
            for (int i = 1; i <= 8; i++) {
                Vec3 p = past.pos().lerp(target.position(), i / 8.0);
                state.level.sendParticles(ParticleTypes.ENCHANT,
                        p.x, p.y + 1.0, p.z, 2, 0.1, 0.2, 0.1, 0.0);
            }
            damage(player, target, 24.0F);
            hits++;
        }
        ring(player, player.position(), 16.0, ParticleTypes.ENCHANT);
        ring(player, player.position(), 10.0, ParticleTypes.END_ROD);
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.7F);
        sound(player, SoundEvents.BEACON_DEACTIVATE, 0.8F, 1.9F);
        message(player, "5秒前の敵 " + hits + "体を斬った");
    }

    /** 金木犀の剣： transparent-blade flag on the active (held) stack only
     *  (fix12: was every copy in the inventory, and a dropped/given copy
     *  stayed transparent). An expiry is stamped so even a copy that
     *  leaves the inventory mid-art turns opaque again on its own;
     *  clearing still sweeps the whole inventory. */
    private static void setPetalsOut(ServerPlayer player, boolean out) {
        ItemStack held = player.getMainHandItem();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.is(ModItems.FRAGRANT_OLIVE_SWORD.get())) {
                continue;
            }
            if (out && stack == held) {
                stack.getOrCreateTag().putBoolean(PETALS_OUT_TAG, true);
                // Full control 20 s + memory release 10 s + margin.
                stack.getTag().putLong(PETALS_OUT_EXPIRY_TAG,
                        player.level().getGameTime() + (20 + 10 + 2) * 20L);
            } else if (stack.hasTag()) {
                stack.getTag().remove(PETALS_OUT_TAG);
                stack.getTag().remove(PETALS_OUT_EXPIRY_TAG);
            }
        }
    }

    /** Golden petal storm swirling around the player (visual only). */
    /**
     * 金木犀の剣 (fix9): dense golden glittering petal ribbons swirling
     * around the user, like Alice's petal streams. Several spiral ribbons
     * sweep outward and upward with tangential velocity; gold dust in
     * three shades plus END_ROD / WAX_ON sparkles for the glitter.
     * {@code count} is the density knob: 武装完全支配術 passes 14
     * (3 ribbons, ~55 particles/tick), 記憶解放術 30 (5 ribbons,
     * ~115/tick) - capped for performance.
     */
    private static void petalSwirl(ServerPlayer player, int now, double radius, int count) {
        ServerLevel level = player.serverLevel();
        boolean memory = count >= 30;
        int ribbons = memory ? 5 : 3;
        int points = memory ? 18 : 14;
        for (int ribbon = 0; ribbon < ribbons; ribbon++) {
            double ribbonPhase = ribbon * (Math.PI * 2 / ribbons);
            for (int j = 0; j < points; j++) {
                double t = (double) j / points; // 0 = near user, 1 = ribbon tip
                double angle = now * 0.45 + ribbonPhase - j * 0.22;
                double r = radius * (0.25 + 0.85 * t)
                        + Math.sin(now * 0.2 + ribbonPhase + j * 0.5) * 0.35;
                double y = 0.25 + 3.0 * Math.sin(t * Math.PI * 0.85
                        + Math.sin(now * 0.15 + ribbonPhase) * 0.4);
                double x = player.getX() + Math.cos(angle) * r;
                double z = player.getZ() + Math.sin(angle) * r;
                // Tangential flow velocity so the stream visibly swirls.
                double vx = -Math.sin(angle) * 0.14;
                double vz = Math.cos(angle) * 0.14;
                ParticleOptions petal = switch ((j + ribbon) % 3) {
                    case 0 -> GOLD_PETAL_BRIGHT;
                    case 1 -> GOLD_PETAL;
                    default -> GOLD_PETAL_PALE;
                };
                level.sendParticles(petal, x, player.getY() + y, z,
                        1, vx, 0.03, vz, 1.0);
                // Glitter: bright sparkles sprinkled along the ribbon.
                if ((j * 7 + ribbon * 3 + now) % 4 == 0) {
                    level.sendParticles(
                            (j + ribbon) % 2 == 0
                                    ? ParticleTypes.END_ROD : ParticleTypes.WAX_ON,
                            x, player.getY() + y, z, 1, vx * 0.5, 0.02, vz * 0.5, 1.0);
                }
            }
        }
        // Loose petals drifting in the whole volume for density.
        int loose = memory ? 16 : 8;
        for (int i = 0; i < loose; i++) {
            double angle = now * 0.3 + i * 2.39996; // golden-angle spread
            double r = radius * (0.3 + 0.7 * ((i * 37 % 10) / 10.0));
            double y = 0.3 + ((now * 2 + i * 13) % 34) / 10.0;
            level.sendParticles(i % 2 == 0 ? GOLD_PETAL_BRIGHT : GOLD_PETAL_PALE,
                    player.getX() + Math.cos(angle) * r, player.getY() + y,
                    player.getZ() + Math.sin(angle) * r, 2, 0.25, 0.25, 0.25, 0.01);
        }
    }

    /** Rotating particle swirl (visual only). */
    private static void swirl(ServerPlayer player, int now, double radius,
                              ParticleOptions a, ParticleOptions b, int count) {
        ServerLevel level = player.serverLevel();
        for (int i = 0; i < count; i++) {
            double angle = now * 0.3 + i * (Math.PI * 2 / count);
            double y = 0.4 + ((now + i * 11) % 24) / 10.0;
            level.sendParticles(i % 2 == 0 ? a : b,
                    player.getX() + Math.cos(angle) * radius, player.getY() + y,
                    player.getZ() + Math.sin(angle) * radius, 2, 0.1, 0.1, 0.1, 0.0);
        }
    }

    /**
     * 夜空の剣 dragon aura (fix10 dragon, tightened in fix13 per user
     * feedback もっと一直線・黒よりの紫): a straight, narrow stream of
     * near-black violet streaming directly along the look direction from
     * the blade, tendrils hugging the core line, small dark head at the
     * tip. No wing arcs / diffuse cloud. Memory release = longer stream.
     */
    private static void dragonAura(ServerPlayer player, int now, boolean memory) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 dir = player.getLookAngle();
        Vec3 side = dir.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 0.001) {
            side = new Vec3(1, 0, 0);
        }
        side = side.normalize();
        Vec3 up = side.cross(dir).normalize();
        double scale = memory ? 1.6 : 1.0;
        int segments = memory ? 20 : 14;
        int tendrils = memory ? 4 : 3;
        // Straight stream along the look direction: narrow, near-constant
        // radius, no upward arc (fix13: もっと一直線).
        for (int i = 0; i < segments; i++) {
            double t = (double) i / segments;
            double dist = 0.6 + t * 9.0 * scale;
            double radius = (0.16 + Math.sin(t * Math.PI) * 0.30) * scale;
            Vec3 center = eye.add(dir.scale(dist)).add(up.scale(-0.25));
            // Dark core line + near-black shell hugging it.
            level.sendParticles(NIGHT_CORE, center.x, center.y, center.z,
                    1, radius * 0.2, radius * 0.2, radius * 0.2, 0.0);
            level.sendParticles(NIGHT_PURPLE, center.x, center.y, center.z,
                    2, radius * 0.5, radius * 0.5, radius * 0.5, 0.01);
            level.sendParticles(NIGHT_DEEP, center.x, center.y, center.z,
                    2, radius, radius, radius, 0.01);
            if (i % 3 == 0) {
                level.sendParticles(ParticleTypes.DRAGON_BREATH,
                        center.x, center.y, center.z, 1,
                        radius * 0.5, radius * 0.5, radius * 0.5, 0.0);
            }
            // Tendrils spiralling tight around the core line.
            for (int s = 0; s < tendrils; s++) {
                double angle = now * 0.55 + s * (Math.PI * 2 / tendrils) - i * 0.65;
                Vec3 p = center.add(side.scale(Math.cos(angle) * radius * 1.3))
                        .add(up.scale(Math.sin(angle) * radius * 1.3));
                Vec3 vel = dir.scale(0.25);
                level.sendParticles(s % 2 == 0 ? NIGHT_VIOLET : NIGHT_PURPLE,
                        p.x, p.y, p.z, 0, vel.x, vel.y, vel.z, 1.0);
            }
        }
        // Small dark head at the stream tip: maw + short horns.
        double tipDist = 0.6 + 9.0 * scale;
        Vec3 head = eye.add(dir.scale(tipDist)).add(up.scale(-0.25));
        level.sendParticles(NIGHT_CORE, head.x, head.y, head.z,
                4, 0.25 * scale, 0.2 * scale, 0.25 * scale, 0.02);
        level.sendParticles(NIGHT_DEEP, head.x, head.y, head.z,
                6, 0.4 * scale, 0.3 * scale, 0.4 * scale, 0.02);
        for (int horn = -1; horn <= 1; horn += 2) {
            for (int j = 1; j <= 3; j++) {
                Vec3 p = head.add(side.scale(horn * j * 0.16 * scale))
                        .add(up.scale(j * 0.13 * scale))
                        .add(dir.scale(-j * 0.18 * scale));
                level.sendParticles(NIGHT_DEEP, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0.0);
            }
        }
        // Dark flames at the feet, kept close (domain floor in memory).
        int flames = memory ? 10 : 5;
        double flameRadius = memory ? 4.0 : 1.8;
        for (int i = 0; i < flames; i++) {
            double angle = now * 0.35 + i * 2.39996;
            double r = flameRadius * (0.35 + 0.65 * ((i * 37 % 10) / 10.0));
            double x = player.getX() + Math.cos(angle) * r;
            double z = player.getZ() + Math.sin(angle) * r;
            level.sendParticles(ParticleTypes.DRAGON_BREATH,
                    x, player.getY() + 0.2, z, 0, 0, 0.16, 0, 1.0);
            if (i % 2 == 0) {
                level.sendParticles(NIGHT_DEEP,
                        x, player.getY() + 0.5, z, 0, 0, 0.12, 0, 1.0);
            }
        }
    }

    /** 記憶解放術 opening: the dragon erupts in one burst. */
    private static void dragonBurst(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 dir = player.getLookAngle();
        for (int i = 0; i < 90; i++) {
            double angle = i * 2.39996;
            double spread = 0.04 + (i % 7) * 0.02; // straight line (fix13)
            Vec3 vel = dir.scale(0.7 + (i % 5) * 0.14)
                    .add(Math.cos(angle) * spread, Math.sin(angle) * spread,
                            Math.sin(angle * 1.7) * spread);
            ParticleOptions p = switch (i % 4) {
                case 0 -> NIGHT_CORE;
                case 1 -> NIGHT_DEEP;
                case 2 -> ParticleTypes.DRAGON_BREATH;
                default -> NIGHT_PURPLE;
            };
            level.sendParticles(p, eye.x, eye.y, eye.z, 0, vel.x, vel.y, vel.z, 1.0);
        }
        sound(player, SoundEvents.ENDER_DRAGON_GROWL, 0.9F, 0.75F);
    }

    /** 夜空の剣： straight narrow black-violet stream (fix13; damage as before). */
    private static void nightSkyBeam(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 start = player.getEyePosition();
        Vec3 dir = player.getLookAngle();
        Vec3 side = dir.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 0.001) {
            side = new Vec3(1, 0, 0);
        }
        side = side.normalize();
        Vec3 up = side.cross(dir).normalize();
        for (double d = 0.5; d <= 24.0; d += 0.4) {
            Vec3 p = start.add(dir.scale(d));
            // Straight beam: near-constant narrow radius to the tip.
            double radius = 0.16 + d * 0.018;
            level.sendParticles(NIGHT_CORE, p.x, p.y, p.z,
                    1, radius * 0.25, radius * 0.25, radius * 0.25, 0.0);
            level.sendParticles(NIGHT_PURPLE, p.x, p.y, p.z,
                    2, radius * 0.55, radius * 0.55, radius * 0.55, 0.01);
            level.sendParticles(NIGHT_DEEP, p.x, p.y, p.z,
                    3, radius, radius, radius, 0.01);
            if ((int) (d * 2.5) % 3 == 0) {
                level.sendParticles(ParticleTypes.DRAGON_BREATH, p.x, p.y, p.z,
                        1, radius * 0.5, radius * 0.5, radius * 0.5, 0.0);
            }
            // Three tendrils spiralling tight around the beam.
            for (int s = 0; s < 3; s++) {
                double spiral = d * 1.4 + s * (Math.PI * 2 / 3);
                Vec3 offset = side.scale(Math.cos(spiral) * radius * 1.4)
                        .add(up.scale(Math.sin(spiral) * radius * 1.4));
                level.sendParticles(s % 2 == 0 ? NIGHT_VIOLET : NIGHT_PURPLE,
                        p.x + offset.x, p.y + offset.y, p.z + offset.z,
                        1, 0.02, 0.02, 0.02, 0.0);
            }
        }
        // Small dark head at the beam tip.
        Vec3 head = start.add(dir.scale(24.0));
        level.sendParticles(NIGHT_CORE, head.x, head.y, head.z, 6, 0.35, 0.3, 0.35, 0.02);
        level.sendParticles(NIGHT_DEEP, head.x, head.y, head.z, 10, 0.6, 0.5, 0.6, 0.02);
        level.sendParticles(ParticleTypes.FLASH,
                start.x + dir.x * 2, start.y + dir.y * 2, start.z + dir.z * 2, 1, 0, 0, 0, 0);
        float healed = 0.0F;
        for (LivingEntity t : enemies(player, 24.0, true)) {
            Vec3 to = t.getEyePosition().subtract(start);
            double along = to.dot(dir);
            if (along < 0 || along > 24.0) {
                continue;
            }
            if (to.lengthSqr() - along * along <= 2.0 * 2.0) {
                damage(player, t, 14.0F);
                pillar(player, t.position(), NIGHT_DEEP);
                healed += 2.0F;
            }
        }
        if (healed > 0) {
            player.heal(Math.min(healed, 6.0F));
        }
        sound(player, SoundEvents.ENDER_DRAGON_SHOOT, 0.8F, 0.7F);
        sound(player, SoundEvents.BEACON_AMBIENT, 1.0F, 0.6F);
    }

    static void message(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    // ------------------------------------------------------------------- 心意

    /**
     * 心意 (Incarnation): keyless. Combat timer starts on first damage dealt
     * or taken; after 2 minutes of sustained combat the gauge accumulates
     * with damage dealt/taken. 20 s with neither resets everything.
     * Tiers: 33% strength I, 66% +speed I, 100% strength II + speed I + glow.
     */
    static class Incarnation {
        private static final int COMBAT_REQUIRED_TICKS = 2 * 60 * 20;
        private static final int RESET_GAP_TICKS = 20 * 20;
        private static final float GAUGE_MAX = 100.0F;

        private static class Data {
            int combatStartTick = -1;
            int lastCombatTick = -1;
            float gauge = 0.0F;
            int tier = 0;
        }

        static final Map<UUID, Data> DATA = new HashMap<>();

        static void clear(UUID id) {
            DATA.remove(id);
        }

        static void onHurt(LivingHurtEvent event) {
            float amount = event.getAmount();
            if (amount <= 0) {
                return;
            }
            if (event.getEntity() instanceof ServerPlayer victim) {
                register(victim, amount);
            }
            Entity attacker = event.getSource().getEntity();
            if (attacker instanceof ServerPlayer player && event.getEntity() != player) {
                register(player, amount);
            }
        }

        private static void register(ServerPlayer player, float amount) {
            int now = player.server.getTickCount();
            Data data = DATA.computeIfAbsent(player.getUUID(), id -> new Data());
            if (data.combatStartTick < 0 || now - data.lastCombatTick > RESET_GAP_TICKS) {
                data.combatStartTick = now;
                data.gauge = 0.0F;
                data.tier = 0;
            }
            data.lastCombatTick = now;
            if (now - data.combatStartTick >= COMBAT_REQUIRED_TICKS) {
                data.gauge = Math.min(GAUGE_MAX, data.gauge + amount * 0.5F);
            }
        }

        static void tick(net.minecraft.server.MinecraftServer server, int now) {
            if (DATA.isEmpty() || now % 20 != 0) {
                return;
            }
            for (UUID id : new ArrayList<>(DATA.keySet())) {
                Data data = DATA.get(id);
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player == null) {
                    DATA.remove(id);
                    continue;
                }
                if (data.lastCombatTick >= 0 && now - data.lastCombatTick > RESET_GAP_TICKS) {
                    if (data.gauge > 0) {
                        message(player, "心意ゲージ リセット");
                    }
                    DATA.remove(id);
                    continue;
                }
                int tier = data.gauge >= 100 ? 3 : data.gauge >= 66 ? 2 : data.gauge >= 33 ? 1 : 0;
                if (tier > data.tier) {
                    message(player, "心意 発動（段階" + tier + "）");
                    sound(player, SoundEvents.BEACON_POWER_SELECT, 0.8F, 1.4F);
                }
                data.tier = tier;
                if (tier >= 1) {
                    effect(player, MobEffects.DAMAGE_BOOST, 40, tier >= 3 ? 1 : 0);
                }
                if (tier >= 2) {
                    effect(player, MobEffects.MOVEMENT_SPEED, 40, 0);
                }
                if (tier >= 3) {
                    effect(player, MobEffects.GLOWING, 40, 0);
                    player.serverLevel().sendParticles(ParticleTypes.END_ROD,
                            player.getX(), player.getY() + 1.0, player.getZ(),
                            5, 0.4, 0.8, 0.4, 0.02);
                }
                if (data.gauge > 0 && now % 100 == 0) {
                    message(player, "心意ゲージ " + (int) data.gauge + "%");
                }
            }
        }
    }
}
