package com.example.saomod.ability;

import com.example.saomod.fx.Arts;
import com.example.saomod.fx.Cast;
import com.example.saomod.fx.SlashFx;
import com.example.saomod.ModEntities;
import com.example.saomod.ModItems;
import com.example.saomod.entity.BossEntity;
import com.example.saomod.entity.SaoCharacterEntity;
import com.example.saomod.mobkit.KitMobs;
import com.example.saomod.item.GunItem;
import com.example.saomod.item.HammerItem;
import com.example.saomod.item.MateChopperItem;
import com.example.saomod.item.ReturningThrowingWeaponItem;
import com.example.saomod.item.SilvaryEternityItem;
import com.example.saomod.ModSaopItems;
import com.example.saomod.WeaponCategories;
import com.example.saomod.equipment.EquipmentData;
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
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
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
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * Server-side ability system.
 *
 * Controls (revised 2026-12-12, fix6; fix191 motion split):
 *  - ソードスキル: 通常時は hold right-click to charge (bow pose,
 *    movement slows), release after CHARGE_MIN_TICKS to activate;
 *    走り / 空中・落下 / スニークは左クリックで即発動
 *    (MotionSkillPacket, client cancels the vanilla attack/mining).
 *    武装完全支配術 stays on right-click charge in every motion;
 *    ハンマー鍛冶撃 keeps its 2 s charge in every motion.
 *    Releasing a charge early cancels with no cooldown.
 *  - 記憶解放術: X key, only while 武装完全支配術 is active (never standalone).
 *  - Exception シルヴァリー・エタニティ杖形態 (fix244): X = 記憶解放術
 *    「ソードゴーレム召喚」standalone (友好MOB。形態切替は C キー、
 *    他形態では X も切替のまま). 霜鱗鞭も X 単独で記憶解放術。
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
 * Allies (other players, tamed pets, villagers) are never harmed by AoE:
 * "enemies" = hostile Monster mobs only. Exception (fix260): sword
 * skills may also target animals (lunge assist + skill hits); arts /
 * memory releases keep the hostile-only rule.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class AbilityManager {

    private static final int FULL_CONTROL_TICKS = 20 * 20;
    private static final int MEMORY_RELEASE_TICKS = 20 * 20;
    private static final int COOLDOWN_FULL_TICKS = 60 * 20;
    private static final int COOLDOWN_MEMORY_TICKS = 300 * 20;
    private static final int FROZEN_TICKS_VISUAL = 120;
    /** Right-click charge needed to activate (placeholder 0.6 s). */
    public static final int CHARGE_MIN_TICKS = 12;
    /** fix448: 大剣ソードスキルは溜めが長い (1.5 s) 代わりに
     *  大振り・高火力 (SaopSkills.greatswordSkill). Radius
     *  (アバランシュ) も大剣技なので同じ溜め。 */
    public static final int GREATSWORD_CHARGE_TICKS = 30;

    /** Charge ticks this held weapon needs before release fires. */
    public static int requiredChargeTicks(ItemStack stack) {
        if (WeaponCategories.isGreatsword(stack)
                || WeaponCategories.isMainHandOnly(stack)) {
            return GREATSWORD_CHARGE_TICKS;
        }
        if (stack != null && stack.getItem() instanceof HammerItem) {
            return HammerItem.CHARGE_TICKS;
        }
        return CHARGE_MIN_TICKS;
    }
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
        /** fix41: temporary enchantments applied by the art, restored on
         *  end only if untouched since (previous level kept here). */
        ItemStack enchantedStack;
        int prevSharpness = -1;
        int prevUnbreaking = -1;
        int prevInfinity = -1;
        /** fix43: 雙翼刃 funnel blade entities (memory release only). */
        final FunnelBlade[] funnelBlades = new FunnelBlade[2];

        State(Weapon weapon, Phase phase, int endTick, ServerLevel level, int startTick) {
            this.weapon = weapon;
            this.phase = phase;
            this.endTick = endTick;
            this.level = level;
            this.startTick = startTick;
        }
    }

    private record PosSample(int tick, Vec3 pos) {}

    /** fix43: one floating 雙翼刃 funnel blade. The entity is a visual
     *  copy of the held blade; {@code queue} holds the enemies this blade
     *  still has to dash out and slash in the current 0.5 s cycle. */
    private static class FunnelBlade {
        final int side; // -1 = left of the player, +1 = right
        UUID entityId;
        final Deque<UUID> queue = new ArrayDeque<>();

        FunnelBlade(int side) {
            this.side = side;
        }
    }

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
    /** fix300: NBT flag on the held 霜鱗鞭 while only its whip lash is
     *  extended toward the enemy (handle stays in the hand, held model
     *  swaps to handle-only). Synced with the equipment. */
    public static final String WHIP_OUT_TAG = "saomod_whip_out";
    public static final String WHIP_OUT_EXPIRY_TAG = "saomod_whip_out_expiry";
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
    /** fix90: リベレイター 神聖剣 counter stance end tick per player. */
    private static final Map<UUID, Integer> COUNTER_END = new HashMap<>();
    private static final Map<UUID, Integer> FROZEN_REFCOUNT = new HashMap<>();
    /** 青薔薇 freezes only: drives the ice-encased-feet client visual
     *  (fix9). Separate from FROZEN_REFCOUNT so 霜麟鞭 freezes don't show it. */
    private static final Map<UUID, Integer> ROSE_FROZEN_REFCOUNT = new HashMap<>();
    private static final Map<UUID, Boolean> ORIGINAL_NO_AI = new HashMap<>();

    // ---- fix41 神器能力大変更 ----
    public static final String HEAVEN_BEAM_TAG = "saomod_heaven_beam";
    public static final String ANNIHILATE_CHARGE_TAG = "saomod_solus_charge";
    public static final int ANNIHILATE_CHARGE_TICKS = 200; // 10 s held
    private static final String SOLUS_ORIGINAL_TAG = "saomod_solus_original";
    private static final String TOTEM_TAG = "saomod_teraria_totem";
    private static final Map<UUID, Integer> SUPER_COOLDOWN_END = new HashMap<>();
    private static final Map<UUID, Integer> HEAVEN_BEAM_LAST = new HashMap<>();
    private static final Map<UUID, Integer> TOTEM_EXPIRY = new HashMap<>();

    /** Combo presentation. LAMBENT_STAR_SPLASH is the ランベントライト
     *  dedicated 8-hit sequence (fix120); シルヴァリー rapier form keeps
     *  the plain GENERIC presentation so the two are distinguishable
     *  even though both skills share the name スター・スプラッシュ.
     *  MOTHERS_ROSARIO is the 11-hit sequence shared by
     *  マクアフィテル and ラディアント・ライト (fix122, reworked
     *  in fix298: fast 3 + parry / charged big thrust / sidestep
     *  6 / leaping final thrust). */
    private enum ComboStyle { GENERIC, LAMBENT_STAR_SPLASH, MOTHERS_ROSARIO }

    private static class Combo {
        final UUID targetId; final ServerLevel level; final Item held;
        int hitsLeft; final int totalHits; final float damage;
        int nextTick; final int interval; final ComboStyle style;
        /** fix389: airborne rotation window between hits
         *  (Starburst-style), -1 = not rotating. */
        int spinStartTick = -1;
        int spinEndTick = -1;
        boolean spinVertical;
        Combo(UUID targetId, ServerLevel level, Item held, int hits,
              float damage, int nextTick, int interval) {
            this(targetId, level, held, hits, damage, nextTick, interval,
                    ComboStyle.GENERIC);
        }
        Combo(UUID targetId, ServerLevel level, Item held, int hits,
              float damage, int nextTick, int interval, ComboStyle style) {
            this.targetId = targetId; this.level = level; this.held = held;
            this.hitsLeft = hits; this.totalHits = hits;
            this.damage = damage;
            this.nextTick = nextTick; this.interval = interval;
            this.style = style;
        }
    }
    private static final Map<UUID, Combo> COMBOS = new HashMap<>();

    /** fix329: 光剣 (main) + ピストル (offhand) X special motion:
     *  run at the opponent with ソニックリープ, fire the offhand
     *  pistol 3 times, somersault head-first into them, then
     *  ヴォーパル・ストライク with the light blade. Stage ticks
     *  are relative to startTick (see tickLightbladePistolCombos). */
    private static class LightbladePistolCombo {
        final ServerLevel level;
        final ItemStack mainStack;
        final ItemStack offStack;
        final UUID targetId; // may be null (whiff: dash forward)
        final int startTick;
        int stage;

        LightbladePistolCombo(ServerLevel level, ItemStack mainStack,
                              ItemStack offStack, UUID targetId,
                              int startTick) {
            this.level = level;
            this.mainStack = mainStack;
            this.offStack = offStack;
            this.targetId = targetId;
            this.startTick = startTick;
        }
    }

    private static final Map<UUID, LightbladePistolCombo>
            LIGHTBLADE_PISTOL_COMBOS = new HashMap<>();
    /** fix329: X combo cooldown (placeholder, creative = none). */
    private static final int LIGHTBLADE_PISTOL_COOLDOWN_TICKS = 12 * 20;

    /** fix331: 光剣単体 (no offhand pistol) right-click skill:
     *  leap head-first into a forward somersault and rush the
     *  opponent while rotating, striking as the flip completes
     *  (or on contact). Replaces the plain フォトン・スラッシュ /
     *  バーチカル・スクエア presentation for a solo light blade;
     *  with an offhand pistol the right-click skill stays as
     *  before and X runs the fix329 combo instead. */
    private static class LightbladeSpinDive {
        final ServerLevel level;
        final ItemStack mainStack;
        final UUID targetId; // may be null (whiff: rush forward)
        final Vec3 dir;      // fixed rush direction on a whiff
        final int startTick;

        LightbladeSpinDive(ServerLevel level, ItemStack mainStack,
                           UUID targetId, Vec3 dir, int startTick) {
            this.level = level;
            this.mainStack = mainStack;
            this.targetId = targetId;
            this.dir = dir;
            this.startTick = startTick;
        }
    }

    private static final Map<UUID, LightbladeSpinDive>
            LIGHTBLADE_SPIN_DIVES = new HashMap<>();
    /** fix331: one full head-first rotation over the rush. */
    private static final int LIGHTBLADE_SPIN_DIVE_TICKS = 18;
    private static final int LIGHTBLADE_SPIN_DIVE_COOLDOWN_TICKS = 6 * 20;
    private static final float LIGHTBLADE_SPIN_DIVE_DAMAGE = 18.0F;


    /** fix235: 心意フィニッシャー -- while 心意 (Incarnation) is
     *  active, every sword skill ends with one extra hit: after the
     *  skill's last strike the player winds up big overhead
     *  (WINDUP ticks, blade glowing, light gathering over the head,
     *  feet planted on the ground) and then brings down one heavy
     *  overhead slash. Damage scales with the held weapon and the
     *  心意 tier (placeholder: weapon damage x1.2 / x1.5 / x2.0 for
     *  tiers 1-3, minimum 6). Scheduled from the common sword-skill
     *  endpoints only (swordSkill action, combo end, starburst end,
     *  神聖剣 stance end), so 武装完全支配術 / 記憶解放術 (fix244:
     *  シルヴァリー杖のゴーレム召喚も記憶解放術) never trigger it
     *  and it never re-triggers itself. */
    private static final int FINISHER_WINDUP_TICKS = 14;

    private static class IncarnationFinisher {
        final ServerLevel level;
        final Item held;
        final UUID targetId; // may be null (whiff / stance / summon)
        final int startTick;
        final int strikeTick;
        final float damage;

        IncarnationFinisher(ServerLevel level, Item held, UUID targetId,
                            int startTick, float damage) {
            this.level = level;
            this.held = held;
            this.targetId = targetId;
            this.startTick = startTick;
            this.strikeTick = startTick + FINISHER_WINDUP_TICKS;
            this.damage = damage;
        }
    }

    private static final Map<UUID, IncarnationFinisher> FINISHERS =
            new HashMap<>();

    /** Simulated homing arrow (visual particles + server damage on
     *  arrival; no entity spam for ソルス / アローレイン). */
    private static class HomingArrow {
        final UUID ownerId; final ServerLevel level; final UUID targetId;
        Vec3 pos; final float damage; final boolean fire;
        final boolean solus; int life = 200;
        HomingArrow(UUID ownerId, ServerLevel level, UUID targetId, Vec3 pos,
                    float damage, boolean fire, boolean solus) {
            this.ownerId = ownerId; this.level = level; this.targetId = targetId;
            this.pos = pos; this.damage = damage; this.fire = fire;
            this.solus = solus;
        }
    }
    private static final List<HomingArrow> HOMING_ARROWS = new ArrayList<>();
    /** ソルス: owner -> (target -> damage dealt so far, cap 50). */
    private static final Map<UUID, Map<UUID, Float>> SOLUS_TARGETS = new HashMap<>();
    private static final Map<UUID, ServerLevel> SOLUS_LEVELS = new HashMap<>();
    /** Initial ソルス arrow entity id -> owner, until it impacts. */
    private static final Map<Integer, UUID> SOLUS_SHOTS = new HashMap<>();

    private static class TerrainSelection {
        BlockPos corner1; BlockPos corner2; int expireTick; int lastMoveTick;
    }
    private static final Map<UUID, TerrainSelection> TERRAIN = new HashMap<>();
    private static final int TERRAIN_MAX_DIM = 16;
    private static final int TERRAIN_MAX_VOLUME = 4096;

    // ------------------------------------------------------------------ input

    /**
     * X key: 記憶解放術 only (while 武装完全支配術 is active), plus the two
     * documented exceptions whose right-click is taken by throwing:
     * 雙翼刃 (X = 武装完全支配術, X again = 記憶解放術) and throwing
     * weapons (X = シングルシュート).
     */
    public static void handleAbilityKey(ServerPlayer player) {
        int now = player.server.getTickCount();
        // fix329: 光剣 + オフハンドピストルのときだけ X で特殊
        // モーション (ソニックリープ -> ピストル3発 -> 頭から
        // 回転して突っ込む -> ヴォーパル・ストライク)。
        if (GunItem.isLightbladePistol(player)) {
            startLightbladePistolCombo(player, now);
            return;
        }
        State state = STATES.get(player.getUUID());
        Weapon weapon = Weapon.fromHeld(player);
        if (weapon == null && state != null && state.weapon == Weapon.TWIN_WING
                && twinBladeInFlight(player)) {
            weapon = Weapon.TWIN_WING;
        }
        // fix309: 赤薔薇の剣は能力なし (武装完全支配術／記憶解放術なし)。
        // メインハンドに持つだけで常時心意になる (Incarnation.tick)。
        if (weapon == Weapon.RED_ROSE) {
            message(player, "赤薔薇の剣に能力はない（持つと常時心意）");
            return;
        }
        // fix41 weapon-specific X routing.
        if (weapon == Weapon.SILVARY_ETERNITY) {
            // fix244: 杖形態だけ X = 記憶解放術「ソードゴーレム召喚」。
            // 形態切替は C キー (FormSwitchPacket) が常時使えるので
            // 杖から戻れなくなることはない。他形態の X は切替のまま。
            if (SilvaryEternityItem.formOf(player.getMainHandItem())
                    == SilvaryEternityItem.Form.STAFF) {
                if (player.isUsingItem()) {
                    message(player, "構えを解いてからXで記憶解放術");
                } else {
                    summonSwordGolem(player, now);
                }
            } else {
                SilvaryEternityItem.cycleForm(player); // X = 形状変化
            }
            return;
        }
        if (weapon == Weapon.RADIANT_LIGHT) {
            handleStaciaTerrain(player, now); // X = スーパーアカウント001
            return;
        }
        if (weapon == Weapon.ANNIHILATE_RAY) {
            handleSolusTransform(player); // X = 心意中ヘカートⅡ化
            return;
        }
        if (weapon == Weapon.FROST_WHIP) {
            // X単独 = 記憶解放術（本来の蛇の呼び覚まし）。右長押しは
            // 長リーチ攻撃（武装完全支配術の発動形）。
            if (state == null) {
                Cast.frost(player, now);
            } else {
                message(player, "記憶解放術 発動中");
            }
            return;
        }
        if (weapon == Weapon.SCORCHING_FLAME || weapon == Weapon.FRAGRANT_OLIVE) {
            // X = 武装完全支配術、記憶解放術なし。
            if (state == null) {
                tryStartFullControl(player, weapon, now);
            } else {
                message(player, "武装完全支配術 発動中（記憶解放術なし）");
            }
            return;
        }
        if (weapon == Weapon.TWIN_WING) {
            if (!player.getOffhandItem().is(ModItems.TWIN_WING_BLADE.get())) {
                message(player, "雙翼刃は両手に装備しないと使えない");
                return;
            }
            if (state == null) {
                tryStartFullControl(player, weapon, now);
            } else if (state.phase == Phase.FULL_CONTROL) {
                Cast.memory(player, state, now);
            }
            return;
        }
        if (state != null && state.phase == Phase.FULL_CONTROL
                && weapon == state.weapon) {
            Cast.memory(player, state, now);
            return;
        }
        if (state == null) {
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
        // fix127: ハンマーは強く溜めて叩く -- the slam needs a full
        // 2 s charge (HammerItem.CHARGE_TICKS), releasing earlier
        // cancels with no cooldown.
        if (player.getMainHandItem().getItem() instanceof HammerItem
                && usedTicks < HammerItem.CHARGE_TICKS) {
            message(player, "ハンマーは強く溜めて叩く（2秒長押し）");
            return;
        }
        // fix448: 大剣技は1.5秒溜め。早離しは不発（CDなし）。
        if (requiredChargeTicks(player.getMainHandItem())
                        == GREATSWORD_CHARGE_TICKS
                && usedTicks < GREATSWORD_CHARGE_TICKS) {
            message(player, "大剣は大きく溜めて振る（1.5秒長押し）");
            return;
        }
        int now = player.server.getTickCount();
        // fix191: sword skills only fire from a right-hold charge
        // released in the NORMAL motion. Sprint / air / sneak / fall
        // skills are left-click (handleMotionSkillLeftClick);
        // releasing a charge in those motions does not fire (no
        // cooldown), so the two inputs never double-trigger.
        // 武装完全支配術 and the hammer's 2 s 鍛冶撃 charge are exempt.
        SkillTree.MotionSlot chargeSlot = SkillTree.motionOf(player);
        boolean motionSkillCharge = chargeSlot != SkillTree.MotionSlot.NORMAL
                && !(player.getMainHandItem().getItem() instanceof HammerItem);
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
            if (motionSkillCharge) {
                message(player, chargeSlot.label
                        + "のソードスキルは左クリックで発動");
                return;
            }
            starburstStream(player, now);
            return;
        }
        Weapon weapon = Weapon.fromHeld(player);
        // fix123/fix191: 夜空の剣 サイクロン (旋回斬り) is the sneak
        // sword skill, so it moved to sneak + left-click; sneak +
        // right-charge no longer fires it (plain right-charge stays
        // 武装完全支配術, X stays 記憶解放術).
        if (weapon == Weapon.NIGHT_SKY && player.isShiftKeyDown()
                && !STATES.containsKey(player.getUUID())) {
            message(player, "スニークのソードスキルは左クリックで発動");
            return;
        }
        if (weapon == Weapon.RED_ROSE) {
            // fix309: 能力なし。右長押しでも何も発動しない。
            message(player, "赤薔薇の剣に能力はない（持つと常時心意）");
            return;
        }
        if (weapon == Weapon.FROST_WHIP) {
            frostWhipAttack(player, now); // 右長押し = 長リーチ攻撃
            return;
        }
        if (weapon == Weapon.RADIANT_LIGHT) {
            if (motionSkillCharge) {
                message(player, chargeSlot.label
                        + "のソードスキルは左クリックで発動");
                return;
            }
            mothersRosario(player, now);
            return;
        }
        if (weapon == Weapon.VERDURAS_ANIMA) {
            teraria(player, now);
            return;
        }
        if (weapon == Weapon.ANNIHILATE_RAY) {
            solusShot(player, now);
            return;
        }
        if (weapon == Weapon.SILVARY_ETERNITY) {
            if (motionSkillCharge) {
                message(player, chargeSlot.label
                        + "のソードスキルは左クリックで発動");
                return;
            }
            silvarySkill(player, now);
            return;
        }
        if (weapon == Weapon.FRAGRANT_OLIVE || weapon == Weapon.SCORCHING_FLAME) {
            return; // shield / bow: right-click is not an art charge
        }
        if (weapon == Weapon.TWIN_WING && DualWield.isDualWielding(player)) {
            if (!player.getOffhandItem().is(ModItems.TWIN_WING_BLADE.get())) {
                message(player, "雙翼刃は両手に装備しないと使えない");
                return;
            }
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
        if (motionSkillCharge) {
            message(player, chargeSlot.label
                    + "のソードスキルは左クリックで発動");
            return;
        }
        activateSwordSkill(player, now, SkillTree.MotionSlot.NORMAL);
    }

    /**
     * fix191: left-click sword skill for non-NORMAL motions
     * （走り / 空中・落下 / スニーク）. The client cancels
     * the vanilla attack/mining and sends MotionSkillPacket; the
     * server re-validates the motion (with a few ticks of landing /
     * sprint-stop grace) and fires the same route a NORMAL right-hold
     * charge would: motion-slot set skill first, then the dedicated /
     * weapon-assigned skill. 神器 arts are not sword skills and stay
     * on right-hold / X; the exceptions with an actual sword skill
     * （ラディアント・ライト マザーズロザリオ, シルヴァリー形態スキル,
     * 夜空の剣 スニーク サイクロン) fire here. ハンマー鍛冶撃 keeps
     * its 2 s charge, throwing シングルシュート stays on X, guns keep
     * left-click fire -- none of those reach this route (client
     * prediction mirrors this; server checks again).
     */
    public static void handleMotionSkillLeftClick(ServerPlayer player,
                                                  int slotOrdinal) {
        if (!player.isAlive() || player.isSpectator()
                || player.isUsingItem()) {
            return;
        }
        int now = player.server.getTickCount();
        SkillTree.MotionSlot slot =
                SkillTree.validateLeftClickSlot(player, slotOrdinal, now);
        if (slot == null) {
            return;
        }
        if (player.getMainHandItem().getItem() instanceof HammerItem
                || player.getMainHandItem().getItem()
                        instanceof ReturningThrowingWeaponItem) {
            return; // 鍛冶撃は2秒溜め、投擲武器は右長押し投げ / X のまま
        }
        net.minecraft.resources.ResourceLocation heldId =
                net.minecraft.core.registries.BuiltInRegistries.ITEM
                        .getKey(player.getMainHandItem().getItem());
        if (heldId != null && "THROWING".equals(
                ModSaopItems.CATEGORY.get(heldId.getPath()))) {
            return; // シングルシュートは X のまま
        }
        if (DualWield.isStarburstPair(player)) {
            if (!STATES.containsKey(player.getUUID())) {
                starburstStream(player, now);
            }
            return;
        }
        Weapon weapon = Weapon.fromHeld(player);
        if (weapon == Weapon.NIGHT_SKY) {
            if (slot == SkillTree.MotionSlot.SNEAK
                    && !STATES.containsKey(player.getUUID())) {
                SaopSkills.nightSkyCyclone(player, now);
            }
            return;
        }
        if (weapon == Weapon.RADIANT_LIGHT) {
            mothersRosario(player, now);
            return;
        }
        if (weapon == Weapon.SILVARY_ETERNITY) {
            silvarySkill(player, now);
            return;
        }
        if (weapon != null) {
            return; // 神器の武装完全支配術は右長押し / X のまま
        }
        activateSwordSkill(player, now, slot);
    }

    /** Shared sword-skill route: motion-slot set skill (fix182)
     *  first, then dedicated weapons, then the category assignment.
     *  Returns true when a skill route existed (even on cooldown). */
    private static boolean activateSwordSkill(ServerPlayer player, int now,
                                              SkillTree.MotionSlot slot) {
        // fix182: 動作スロットにセットされたソードスキル（スキルツリー）
        // があればそれを発動。未セット／武器カテゴリ不一致なら従来の
        // 武器割当（専用武器含む）に落ちる。
        if (SkillTree.tryMotionSkill(player, now, slot)) {
            return true;
        }
        // fix331: 光剣単体 (オフハンドにピストルなし) は右クリック
        // (通常) / 動作中左クリックで頭から回転して突っ込む。
        // オフハンドピストル時は従来の右クリック技のまま (X が
        // fix329 の特殊モーション)。
        if (GunItem.isLightblade(player.getMainHandItem())
                && !GunItem.isHandgun(player.getOffhandItem())) {
            return startLightbladeSpinDive(player, now);
        }
        if (player.getMainHandItem().is(ModSaopItems.LIBERATOR_SWORD.get())
                && hasLiberatorPair(player)) {
            // fix90: リベレイター専用ソードスキル 神聖剣 (sword+shield;
            // normally triggered by holding the guard, fix102).
            liberatorHolySword(player, now);
            return true;
        } else if (player.getMainHandItem().is(ModSaopItems.MACUAHUITL.get())) {
            // fix89: マクアフィテル専用ソードスキル マザーズロザリオ.
            macuahuitlRosario(player, now);
            return true;
        } else if (player.getMainHandItem().is(ModItems.LAMBENT_LIGHT.get())) {
            // fix120: ランベントライト専用 スター・スプラッシュ 8連撃
            // (was the generic rapier リニアー).
            lambentStarSplash(player, now);
            return true;
        } else if (player.getMainHandItem().is(ModItems.SWEEP_SABER.get())) {
            swordSkill(player, now, 8 * 20, "水平斬り", AbilityManager::horizontalSlash);
            return true;
        } else {
            // SAOP weapons / light blades register their category skill here.
            return SaopSkills.trySwordSkill(player, now);
        }
    }

    private static void tryStartFullControl(ServerPlayer player, Weapon weapon, int now) {
        if (weapon == Weapon.RED_ROSE) {
            return; // fix309: 赤薔薇は能力なし（常時心意のみ）
        }
        int cooldownEnd = COOLDOWN_END.getOrDefault(player.getUUID(), 0);
        if (!player.isCreative() && now < cooldownEnd) {
            message(player, "クールダウン中（あと" + remainSec(cooldownEnd, now) + "秒）");
            return;
        }
        Cast.full(player, weapon, now);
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

    /** fix137: broadcast the sword-skill blade glow (the blade renders
     *  as one flat colour -- the sword's own -- on every client).
     *  handMask: 1 = main, 2 = off, 3 = both.
     *  fix140/fix397: glow is only for weapons that have a sword
     *  skill. Of the 神器 only the exceptions with one glow, in
     *  the main hand, for that skill （ラディアント・ライト /
     *  シルヴァリー形態スキル / 夜空サイクロン); 神器 without a
     *  sword skill never glow （武装完全支配術 / 記憶解放術 /
     *  スーパーアカウント included), and neither does a 神器 in
     *  the off hand. Masked here at the single broadcast point. */
    public static void skillGlow(ServerPlayer player, int durationTicks,
                                 int handMask) {
        if (WeaponCategories.isShinkiWithoutSwordSkill(
                player.getMainHandItem())) {
            handMask &= ~1;
        }
        if (WeaponCategories.isShinki(player.getOffhandItem())) {
            handMask &= ~2;
        }
        if (handMask == 0) {
            return;
        }
        ModNetwork.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new ModNetwork.SkillGlowPacket(player.getId(),
                        durationTicks, handMask));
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
        // fix182: 抜刀術/無限槍の撃破判定用に発動を記録。
        SkillTree.noteSkillUsedByName(player, name);
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8F, 1.8F);
        if (!player.isCreative()) {
            SWORD_SKILL_COOLDOWN_END.put(player.getUUID(), now + cooldownTicks);
        }
        // fix137: blade glows in the sword's colour while the skill
        // runs (lunge + strike; スターバースト = both blades, 16 hits).
        skillGlow(player, requireDualWield ? 55 : lunge ? 24 : 14,
                requireDualWield ? 3 : 1);
        LivingEntity target = lunge ? lungeTarget(player) : null;
        if (target == null) {
            if (lunge) {
                dash(player, 1.0, 0.2); // no enemy: dash forward, skill in place
            }
            action.run(player);
            // fix389/fix392: single-hit melee skills get the big
            // slash arc only -- no body rotation (rotation is
            // reserved for upper-tier skills, see skillFlourish).
            skillFlourish(player, lunge, requireDualWield);
            // fix235: skill struck -- 心意 finisher follows (unless the
            // action started a combo, whose end schedules it instead).
            afterSwordSkillStrike(player, null);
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
        UUID targetId = target.getUUID();
        PENDING_SKILLS.put(player.getUUID(), new PendingSkill(targetId,
                player.getMainHandItem().getItem(), p -> {
                    action.run(p);
                    // fix389/fix392: slash arc on the arrival strike
                    // (no rotation for single-hit skills).
                    skillFlourish(p, true, requireDualWield);
                    // fix235: finisher after the arrival strike (combo /
                    // starburst actions defer to their own end hooks).
                    afterSwordSkillStrike(p, targetId);
                }, now + LUNGE_MAX_TICKS,
                player.serverLevel(), requireDualWield));
        return true;
    }

    /** fix392: body rotation is reserved for upper-tier sword
     *  skills only (user correction to fix389): スターバースト
     *  ストリーム (16 hits, dedicated), マザーズ・ロザリオ
     *  (11 hits, dedicated), and generic combos of
     *  UPPER_SKILL_MIN_HITS+ hits (スター・スプラッシュ 8,
     *  ハウリング・オクターブ 8, ノヴァ・アセンション 10,
     *  ジ・イクリプス 27, ...). Everything below that keeps the
     *  fix389 footwork / slash arcs but never turns the body.
     *  Dedicated identity motions the user asked for by name
     *  (光剣回転突入 / 光剣+ピストル, dodge roll) are unchanged. */
    private static final int UPPER_SKILL_MIN_HITS = 8;

    /** fix389/fix392: single-hit melee skills get the big crossed
     *  slash arc as the strike lands, but NO somersault -- a
     *  single hit is never an upper-tier skill. Skipped for
     *  ranged/defense skills (lunge=false), for スターバースト
     *  itself (requireDualWield), and when the action just
     *  started a combo or a lightblade dive (those choreograph
     *  themselves). Damage and timing are unchanged. */
    private static void skillFlourish(ServerPlayer player, boolean lunge,
                                      boolean requireDualWield) {
        if (!lunge || requireDualWield || !player.isAlive()
                || COMBOS.containsKey(player.getUUID())
                || STARBURST_COMBOS.containsKey(player.getUUID())
                || LIGHTBLADE_SPIN_DIVES.containsKey(player.getUUID())
                || LIGHTBLADE_PISTOL_COMBOS.containsKey(player.getUUID())) {
            return;
        }
        skillGlow(player, 18, 1);
        // Crossed slash arc sweeping through the strike (fix392:
        // no leap, no StarburstSpinPacket -- rotation is upper
        // tier only).
        comboSlashArc(player, null, 0, true);
    }

    /** fix389/fix453: one big diagonal slash arc in front of the
     *  player (or across the target), alternating direction per
     *  hit like スターバースト's alternating arcs, drawn as a
     *  crescent light trail (SlashFx) instead of square smoke.
     *  finalHit draws the crossed double arc + cross burst. */
    private static void comboSlashArc(ServerPlayer player,
                                      LivingEntity target, int hitIndex,
                                      boolean finalHit) {
        comboSlashArc(player, target, hitIndex, finalHit,
                finalHit ? hitIndex + 1 : hitIndex + 2);
    }

    /** fix462: totalHits で要素が増える連撃演出（SlashFx.combo）。 */
    private static void comboSlashArc(ServerPlayer player,
                                      LivingEntity target, int hitIndex,
                                      boolean finalHit, int totalHits) {
        Vec3 dir = player.getLookAngle();
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        if (flat.lengthSqr() < 0.001) {
            flat = new Vec3(0, 0, 1);
        }
        flat = flat.normalize();
        Vec3 centre = target != null
                ? target.position().add(0, target.getBbHeight() * 0.55, 0)
                : player.position().add(flat.scale(2.1)).add(0, 1.25, 0);
        double scale = target != null
                ? Math.max(0.9, Math.min(1.8, target.getBbWidth() * 1.1))
                : 1.1;
        SlashFx.combo(player.serverLevel(), centre, flat, hitIndex,
                totalHits, scale, finalHit);
    }


    /** fix462: 専用連撃（ロザリオ11連/スター・スプラッシュ8連）に
     *  B〜Eを上乗せ。専用演出自体はそのまま。 */
    private static void dedicatedComboOverlay(ServerPlayer player,
                                              LivingEntity target,
                                              int hitIndex, Combo combo) {
        Vec3 dir = player.getLookAngle();
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        if (flat.lengthSqr() < 0.001) {
            flat = new Vec3(0, 0, 1);
        }
        flat = flat.normalize();
        Vec3 centre = target != null
                ? target.position().add(0, target.getBbHeight() * 0.55, 0)
                : player.position().add(flat.scale(2.1)).add(0, 1.25, 0);
        SlashFx.overlay(player.serverLevel(), centre, flat, hitIndex,
                combo.totalHits, 1.05, combo.hitsLeft <= 0,
                SlashFx.SKILL, SlashFx.SKILL_DEEP, SlashFx.ACCENT);
    }

    /** Nearest targetable enemy (fix260: animals included for sword
     *  skills); one near the crosshair wins over a nearer one. */
    private static LivingEntity lungeTarget(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : skillTargets(player, LUNGE_RANGE, true)) {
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
                // fix146: refresh the blade glow on arrival so the
                // strike itself always glows, even after a long lunge
                // outlasted the activation glow.
                skillGlow(player, 14, pending.requireDualWield ? 3 : 1);
                pending.action.run(player);
            }
        }
    }

    /** fix381: 心意状態か (段階1以上)。ヒースクリフのトドメ判定用。 */
    public static boolean isIncarnationActive(ServerPlayer player) {
        return Incarnation.isActive(player.getUUID());
    }

    /** fix235: creative debug entry (/saomod incarnation). */
    public static void debugMaxIncarnation(ServerPlayer player) {
        Incarnation.debugMax(player);
        message(player, "心意 ゲージ100%（段階3、デバッグ）");
    }

    // ------------------------------------------- 心意フィニッシャー (fix235)

    /** fix235: a sword skill's strike just landed. If it started a
     *  combo / starburst, that sequence's end schedules the finisher;
     *  otherwise schedule it now. */
    private static void afterSwordSkillStrike(ServerPlayer player,
                                              UUID targetId) {
        if (COMBOS.containsKey(player.getUUID())
                || STARBURST_COMBOS.containsKey(player.getUUID())) {
            return;
        }
        scheduleIncarnationFinisher(player, targetId);
    }

    /** fix235: queue the extra overhead hit if 心意 is active. One at
     *  a time per player; a second skill ending during the windup
     *  does not stack another. */
    private static void scheduleIncarnationFinisher(ServerPlayer player,
                                                    UUID targetId) {
        int tier = Incarnation.tier(player.getUUID());
        if (tier < 1 || !player.isAlive()
                || FINISHERS.containsKey(player.getUUID())) {
            return;
        }
        float ratio = tier >= 3 ? 2.0F : tier == 2 ? 1.5F : 1.2F;
        float damage = Math.max(6.0F,
                DualWield.weaponDamage(player.getMainHandItem()) * ratio);
        int now = player.server.getTickCount();
        FINISHERS.put(player.getUUID(), new IncarnationFinisher(
                player.serverLevel(), player.getMainHandItem().getItem(),
                targetId, now, damage));
        // Blade stays lit through the windup and the strike (神器
        // no-glow masking is inside skillGlow).
        skillGlow(player, FINISHER_WINDUP_TICKS + 8,
                DualWield.isDualWielding(player) ? 3 : 1);
        sound(player, SoundEvents.BEACON_POWER_SELECT, 0.7F, 0.9F);
    }

    private static void tickIncarnationFinishers(
            net.minecraft.server.MinecraftServer server, int now) {
        if (FINISHERS.isEmpty()) {
            return;
        }
        for (UUID playerId : new ArrayList<>(FINISHERS.keySet())) {
            IncarnationFinisher finisher = FINISHERS.get(playerId);
            ServerPlayer player = server.getPlayerList().getPlayer(playerId);
            if (player == null || !player.isAlive()
                    || player.level() != finisher.level
                    || !player.getMainHandItem().is(finisher.held)) {
                FINISHERS.remove(playerId); // logout/death/swap cancels
                continue;
            }
            if (now >= finisher.strikeTick) {
                FINISHERS.remove(playerId);
                strikeIncarnationFinisher(player, finisher);
                continue;
            }
            // 大きく振りかぶる: light gathers in an arc that rises from
            // in front of the player to over / behind the head while
            // the feet stay planted (ground only; airborne skills keep
            // their momentum).
            double f = (now - finisher.startTick)
                    / (double) FINISHER_WINDUP_TICKS;
            Vec3 look = player.getLookAngle();
            Vec3 flat = new Vec3(look.x, 0, look.z);
            if (flat.lengthSqr() < 0.001) {
                flat = new Vec3(0, 0, 1);
            }
            flat = flat.normalize();
            Vec3 side = new Vec3(-flat.z, 0, flat.x);
            Vec3 arc = player.position()
                    .add(flat.scale(1.3 - f * 2.1))
                    .add(side.scale(0.45))
                    .add(0, 1.1 + f * 1.7, 0);
            player.serverLevel().sendParticles(ParticleTypes.END_ROD,
                    arc.x, arc.y, arc.z, 3, 0.12, 0.12, 0.12, 0.01);
            player.serverLevel().sendParticles(ParticleTypes.CRIT,
                    arc.x, arc.y, arc.z, 2, 0.2, 0.2, 0.2, 0.02);
            if (player.onGround()) {
                Vec3 v = player.getDeltaMovement();
                player.setDeltaMovement(v.x * 0.55, v.y, v.z * 0.55);
            }
            player.fallDistance = 0.0F;
        }
    }

    /** fix235: the extra hit itself -- one heavy overhead slash into
     *  everything in a wide front arc. fix260: it follows the sword
     *  skill, so animals are hit too; allies are never hit. */
    private static void strikeIncarnationFinisher(ServerPlayer player,
                                                  IncarnationFinisher finisher) {
        LivingEntity target = null;
        if (finisher.targetId != null) {
            Entity e = finisher.level.getEntity(finisher.targetId);
            if (e instanceof LivingEntity living && living.isAlive()
                    && isSkillTarget(player, living)
                    && living.distanceToSqr(player) <= 10.0 * 10.0) {
                target = living;
            }
        }
        if (target != null) {
            faceTarget(player, target);
            if (target.distanceToSqr(player) > 3.5 * 3.5) {
                dash(player, 0.8, 0.12); // step in for the overhead cut
            }
        }
        player.swing(InteractionHand.MAIN_HAND, true);
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 0.001) {
            flat = new Vec3(0, 0, 1);
        }
        flat = flat.normalize();
        Vec3 side = new Vec3(-flat.z, 0, flat.x);
        // Big vertical slash arc, overhead down to the ground in front.
        for (int i = 0; i <= 14; i++) {
            double f = i / 14.0;
            Vec3 pos = player.position()
                    .add(flat.scale(0.8 + f * 2.0))
                    .add(side.scale(0.35 - f * 0.7))
                    .add(0, 3.1 - f * 2.9, 0);
            player.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK,
                    pos.x, pos.y, pos.z, 2, 0.08, 0.08, 0.08, 0.0);
            player.serverLevel().sendParticles(ParticleTypes.END_ROD,
                    pos.x, pos.y, pos.z, 1, 0.05, 0.05, 0.05, 0.01);
        }
        ring(player, player.position().add(flat.scale(2.6)), 2.2,
                ParticleTypes.CRIT);
        for (LivingEntity t : skillTargets(player, 6.0, true)) {
            Vec3 to = t.position().subtract(player.position());
            if (to.lengthSqr() > 0.01
                    && to.normalize().dot(flat) < 0.3) {
                continue; // wide front arc only
            }
            t.invulnerableTime = 0;
            damage(player, t, finisher.damage);
            knockback(t, player.position(), isBoss(t) ? 0.3 : 1.1);
        }
        sound(player, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.9F);
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.7F);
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
        // fix487: dual-wield hits alternate hands, so apply the
        // striking hand's plus multiplier here and suppress the
        // main-hand multiplier in ModEvents for this hurt.
        damage *= EquipmentData.damageMultiplier(stack);
        EquipmentData.suppressPlus(player.getUUID(), true);
        boolean hurt;
        try {
            hurt = part != null
                    ? target instanceof EnderDragon dragon
                            && dragon.hurt(part, source, damage)
                    : target.hurt(source, damage);
        } finally {
            EquipmentData.suppressPlus(player.getUUID(), false);
        }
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
     *  16 alternating hits over ~3.2 s (fix150: slower, motion readable). Per-hit damage scales with the
     *  swinging weapon (placeholder: 25% of weapon damage, final hit
     *  70%; エリュシデータ/ダークリパルサー at 9 damage gives roughly
     *  the old fixed 2.0 / 6.0). */
    private static final int STARBURST_HITS = 16;
    private static final int STARBURST_HIT_INTERVAL_TICKS = 4;
    /** fix215: after the 10th hit the user leaps up, makes one full
     *  airborne rotation, then dives back in for hits 11-16.
     *  fix236: rotation slowed from 12 ticks (0.6 s) to 20 ticks
     *  (1 s) at the user's request.
     *  fix298: rotation sped back up to 10 ticks (0.5 s), and a
     *  second rotation was added at the 4th hit -- a vertical
     *  forward somersault after hit 3, so hit 4 lands diving out
     *  of the flip. The duration + vertical flag are sent to
     *  clients in StarburstSpinPacket, so the body turn, the
     *  orbiting trails and the next-hit timing all match. */
    private static final int STARBURST_SPIN_AFTER_HIT = 10;
    private static final int STARBURST_FLIP_BEFORE_HIT = 4;
    private static final int STARBURST_SPIN_TICKS = 10;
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
        /** fix215: airborne one-rotation window (-1 = not
         *  spinning). fix298: also used for the vertical
         *  somersault into hit 4; spinVertical says which. */
        int spinStartTick = -1;
        int spinEndTick = -1;
        boolean spinVertical;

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
            for (LivingEntity e : skillTargets(p, 4.5, true)) {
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
                    // fix235: skill over -- 心意 finisher still follows.
                    scheduleIncarnationFinisher(player, null);
                    continue;
                }
                target = living;
            }
            player.fallDistance = 0.0F;
            if (combo.spinEndTick > now) {
                tickStarburstSpin(player, target, combo, now);
                continue;
            }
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
            // fix453: crescent light arc in the swinging weapon's
            // colour (teal / dark violet), crossed on the final hit.
            // fix462: 16連なので後半はA〜E全部入り、二色は武器色。
            SlashFx.combo(combo.level,
                    centre.add(side.x, 0, side.z),
                    player.getLookAngle(), combo.hitsDone - 1,
                    STARBURST_HITS, finalHit ? 1.35 : 1.1, finalHit,
                    starburstParticle(swingStack, mainHandSwing),
                    starburstParticle(swingStack, !mainHandSwing),
                    starburstParticle(swingStack, !mainHandSwing));
            sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F,
                    1.4F + combo.hitsDone * 0.05F);
            if (target != null) {
                faceTarget(player, target);
                // Target locked-ish: held in place, player stays in range.
                target.setDeltaMovement(Vec3.ZERO);
                target.hurtMarked = true;
                if (combo.hitsDone == STARBURST_SPIN_AFTER_HIT + 1
                        || combo.hitsDone == STARBURST_FLIP_BEFORE_HIT) {
                    // fix215: dive back in from the airborne rotation
                    // (fix298: hit 4 dives out of the somersault).
                    Vec3 to = target.position().add(0,
                            target.getBbHeight() * 0.5, 0)
                            .subtract(player.position());
                    Vec3 dir = to.lengthSqr() > 0.001
                            ? to.normalize().scale(0.85) : Vec3.ZERO;
                    player.setDeltaMovement(dir.x,
                            Math.min(-0.12, dir.y), dir.z);
                    player.hurtMarked = true;
                } else if (player.distanceToSqr(target) > 3.2 * 3.2) {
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
            if ((target == null || target.isAlive())
                    && combo.hitsDone == STARBURST_FLIP_BEFORE_HIT - 1) {
                // fix298: vertical somersault into the 4th hit.
                startStarburstSpin(player, target, combo, now, true);
            } else if (combo.hitsDone == STARBURST_SPIN_AFTER_HIT
                    && (target == null || target.isAlive())) {
                startStarburstSpin(player, target, combo, now, false);
            }
            if (finalHit) {
                STARBURST_COMBOS.remove(playerId);
                // fix235: 16th hit done -- 心意 finisher follows.
                scheduleIncarnationFinisher(player, combo.targetId);
            }
        }
    }

    /** fix215: leap into the airborne one-rotation between hits
     *  10 and 11. fix298: vertical=true is the forward somersault
     *  between hits 3 and 4 (hit 4 lands out of the flip); both
     *  rotations run 10 ticks (0.5 s). The body rotation itself is
     *  client-rendered (SwordGlowRenderer) from StarburstSpinPacket
     *  so every client sees the full turn; the server drives the
     *  jump arc, the orbiting blade trails and the re-engage
     *  timing. */
    private static void startStarburstSpin(ServerPlayer player,
                                           LivingEntity target,
                                           StarburstCombo combo, int now,
                                           boolean vertical) {
        combo.spinStartTick = now + 1;
        combo.spinEndTick = combo.spinStartTick + STARBURST_SPIN_TICKS;
        combo.spinVertical = vertical;
        combo.nextHitTick = combo.spinEndTick;
        Vec3 back = target != null
                ? player.position().subtract(target.position())
                : player.getLookAngle().scale(-1.0);
        Vec3 horizontal = new Vec3(back.x, 0, back.z);
        if (horizontal.lengthSqr() > 0.001) {
            horizontal = horizontal.normalize().scale(0.28);
        }
        player.setDeltaMovement(horizontal.x, 0.62, horizontal.z);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        // Refresh the blade glow so it covers the rest of the combo
        // after either rotation (fix298: 0.5 s spins).
        skillGlow(player, vertical ? 45 : 40, 3);
        ModNetwork.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new ModNetwork.StarburstSpinPacket(player.getId(),
                        STARBURST_SPIN_TICKS, vertical));
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F,
                vertical ? 1.1F : 0.8F);
    }

    /** fix215: one tick of the airborne rotation -- rise, turn
     *  (client-rendered), then start dropping toward the target so
     *  hit 11 lands as a dive back in. */
    private static void tickStarburstSpin(ServerPlayer player,
                                          LivingEntity target,
                                          StarburstCombo combo, int now) {
        double progress = Math.max(0.0, Math.min(1.0,
                (now - combo.spinStartTick)
                        / (double) STARBURST_SPIN_TICKS));
        if (target != null) {
            // No faceTarget teleport here: it would fight the jump
            // arc every tick. Hit 11 re-faces the target.
            target.setDeltaMovement(Vec3.ZERO);
            target.hurtMarked = true;
        }
        Vec3 horizontal = Vec3.ZERO;
        if (target != null) {
            // Hold a short distance off the target while turning;
            // the dive on hit 11 closes the gap again.
            Vec3 away = player.position().subtract(target.position());
            Vec3 flat = new Vec3(away.x, 0, away.z);
            Vec3 desired = flat.lengthSqr() > 0.001
                    ? target.position().add(flat.normalize().scale(2.4))
                    : player.position();
            Vec3 toDesired = desired.subtract(player.position());
            horizontal = new Vec3(toDesired.x, 0, toDesired.z).scale(0.22);
        }
        // fix298: 0.5 s rotation -- amplitude raised so the shorter
        // leap still clears ~1.2 blocks (the somersault needs the
        // head/feet clearance; the horizontal turn a little less).
        double vertical = (combo.spinVertical ? 0.42 : 0.38)
                * Math.cos(Math.PI * progress);
        player.setDeltaMovement(horizontal.x, vertical, horizontal.z);
        player.hurtMarked = true;
        // Orbiting trails in both blade colours, so the turn also
        // reads in first person. fix298: the somersault's trails
        // orbit in the vertical facing plane, matching the flip.
        double angle = progress * Math.PI * 2.0;
        Vec3 facing = target != null
                ? target.position().subtract(player.position())
                : player.getLookAngle();
        Vec3 flatFacing = new Vec3(facing.x, 0, facing.z);
        if (flatFacing.lengthSqr() > 0.001) {
            flatFacing = flatFacing.normalize();
        }
        for (int i = 0; i < 2; i++) {
            double a = angle + i * Math.PI;
            double px;
            double py;
            double pz;
            if (combo.spinVertical) {
                px = player.getX() + flatFacing.x * Math.cos(a) * 0.85;
                py = player.getY() + 0.95 + Math.sin(a) * 0.85;
                pz = player.getZ() + flatFacing.z * Math.cos(a) * 0.85;
            } else {
                px = player.getX() + Math.cos(a) * 0.85;
                py = player.getY() + 1.05
                        + Math.sin(progress * Math.PI) * 0.35;
                pz = player.getZ() + Math.sin(a) * 0.85;
            }
            combo.level.sendParticles(
                    i == 0 ? STARBURST_DARK : STARBURST_TEAL,
                    px, py, pz, 2, 0.03, 0.03, 0.03, 0.0);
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
                List<LivingEntity> targets = enemies(player, 24.0, false);
                for (LivingEntity t : targets) {
                    freezeMob(t, true);
                    state.frozenMobs.add(t.getUUID());
                }
                message(player, targets.size() + "体を氷結");
            }
            case NIGHT_SKY -> {
                // ギガスシダーの硬さ・鋭さ・重さ: 一時エンチャント +
                // 黒い枝で雁字搦めに拘束。
                applyTempEnchantments(player, state);
                effect(player, MobEffects.DAMAGE_BOOST, FULL_CONTROL_TICKS, 1);
                effect(player, MobEffects.DAMAGE_RESISTANCE, FULL_CONTROL_TICKS, 0);
                bindWithBranches(player, state, 13.0);
            }
            case HEAVEN_PIERCING -> {
                effect(player, MobEffects.DAMAGE_BOOST, FULL_CONTROL_TICKS, 1);
                setHeavenBeamFlag(player, true);
                message(player, "左クリックで即着弾の光線");
            }
            case TWIN_WING -> effect(player, MobEffects.DAMAGE_BOOST,
                    FULL_CONTROL_TICKS, 1);
            case SCORCHING_FLAME -> {
                effect(player, MobEffects.FIRE_RESISTANCE, FULL_CONTROL_TICKS, 0);
                applyTempEnchantments(player, state); // 無限+フレイム
                message(player, "弓を撃つと火の矢のアローレイン");
            }
            case FRAGRANT_OLIVE -> message(player,
                    "花弁展開: ホーミング攻撃（通常攻撃不可）");
            case BLACK_LILY -> {
                effect(player, MobEffects.DAMAGE_BOOST, FULL_CONTROL_TICKS, 1);
                effect(player, MobEffects.REGENERATION, FULL_CONTROL_TICKS, 1);
            }
            case TIME_PIERCING -> message(player, "斬撃が残る――5秒後に未来を斬る");
            default -> { /* aura handled in tick */ }
        }
    }

    private static void startMemoryRelease(ServerPlayer player, State state, int now) {
        if (state.weapon == Weapon.SCORCHING_FLAME
                || state.weapon == Weapon.FRAGRANT_OLIVE) {
            message(player, "記憶解放術なし");
            return;
        }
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
            case NIGHT_SKY -> {
                // 拘束強化: wider branch binding + 夜空の領域.
                bindWithBranches(player, state, 20.0);
                dragonBurst(player);
                ring(player, player.position(), 8.0, NIGHT_DEEP);
                pillar(player, player.position(), NIGHT_DEEP);
                player.serverLevel().sendParticles(ParticleTypes.FLASH,
                        player.getX(), player.getY() + 2.0, player.getZ(), 1, 0, 0, 0, 0);
                sound(player, SoundEvents.ENDER_DRAGON_GROWL, 0.6F, 0.6F);
                sound(player, SoundEvents.BEACON_POWER_SELECT, 1.0F, 0.5F);
            }
            case TIME_PIERCING -> {
                // 過去を斬る: strike where enemies were 5 seconds ago.
                timePastSlash(player, state, now);
                instant = true;
            }
            case HEAVEN_PIERCING -> {
                // 剣を天に掲げ不動、光線を無造作に放つ（自分にも当たる）。
                state.lockPos = player.position();
                state.endTick = now + 10 * 20;
                setHeavenBeamFlag(player, false);
                pillar(player, player.position(), ParticleTypes.END_ROD);
            }
            case BLACK_LILY -> {
                // 再生が消え、防御無視 + 素早さ。
                player.removeEffect(MobEffects.REGENERATION);
                effect(player, MobEffects.MOVEMENT_SPEED, MEMORY_RELEASE_TICKS, 1);
                effect(player, MobEffects.DAMAGE_BOOST, MEMORY_RELEASE_TICKS, 1);
            }
            case TWIN_WING -> {
                // 両刃が空中に浮かび、敵を斬りに行くファンネル。
                spawnFunnelBlades(player, state);
                message(player, "ファンネル展開（HPが3秒に1削れる）");
            }
            case FROST_WHIP -> { /* X単独で開始済み（tryStartFrostMemory） */ }
            default -> { }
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
        Cast.tick(now);
        tickCombos(event.getServer(), now);
        tickLightbladePistolCombos(event.getServer(), now);
        tickLightbladeSpinDives(event.getServer(), now);
        tickIncarnationFinishers(event.getServer(), now);
        tickHomingArrows(event.getServer(), now);
        tickSolus(event.getServer(), now);
        tickAnnihilateCharge(event.getServer(), now);
        tickTerariaTotems(event.getServer(), now);
        tickLiberatorCounter(event.getServer(), now);
        tickMateChopperAura(event.getServer(), now);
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
        boolean twinOffhandMissing = state.weapon == Weapon.TWIN_WING
                && !player.getOffhandItem().is(ModItems.TWIN_WING_BLADE.get());
        if ((!player.getMainHandItem().is(state.weapon.item.get()) && !twinBladeThrown)
                || twinOffhandMissing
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
                e -> !e.isFunnel()
                        && e.getItemStack().is(ModItems.TWIN_WING_BLADE.get())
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
            if (state.weapon == Weapon.NIGHT_SKY && now % 5 == 0) {
                Arts.vines(state.level, living, NIGHT_DEEP);
            }
            if (isRose(state.weapon) && now % 5 == 0) {
                // 青薔薇の枝が時間経過でどんどん赤くなる。
                float frac = Math.min(1.0F, (now - state.startTick)
                        / (float) Math.max(1, state.endTick - state.startTick));
                DustParticleOptions branch = new DustParticleOptions(
                        new Vector3f(0.25F + 0.75F * frac, 0.45F - 0.35F * frac,
                                1.0F - 0.85F * frac), 1.3F);
                Arts.vines(state.level, living, branch);
            }
            if (state.weapon == Weapon.BLUE_ROSE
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
        Arts.pulse(player,state.weapon,now,0);
        switch (state.weapon) {
            case NIGHT_SKY -> {
                dragonAura(player, now, false);
                if (now % 20 == 0) {
                    bindWithBranches(player, state, 13.0);
                    ring(player, player.position(), 6.0, NIGHT_DEEP);
                }
            }
            case FRAGRANT_OLIVE -> {
                petalSwirl(player, now, 6.0, 14);
                // 幾千の花びらがホーミングして広範囲を一斉攻撃。
                if (!player.isUsingItem() && now % 10 == 0) {
                    int launched = 0;
                    for (LivingEntity target : enemies(player, 20.0, true)) {
                        if (launched++ >= 6) break;
                        HOMING_ARROWS.add(new HomingArrow(player.getUUID(),
                                state.level, target.getUUID(),
                                player.position().add(0, 1.6, 0), 3.0F, false, false));
                    }
                }
            }
            case TIME_PIERCING -> {
                if (now % 10 == 0) {
                    ring(player, player.position(), 3.0, ParticleTypes.ENCHANT);
                }
            }
            case SCORCHING_FLAME -> {
                if (now % 10 == 0) {
                    ring(player, player.position(), 3.0, ParticleTypes.FLAME);
                }
            }
            case BLACK_LILY -> {
                if (now % 20 == 0) {
                    effect(player, MobEffects.REGENERATION, 40, 1);
                    effect(player, MobEffects.DAMAGE_BOOST, 40, 1);
                }
            }
            case TWIN_WING -> {
                if (now % 20 == 0) {
                    effect(player, MobEffects.DAMAGE_BOOST, 40, 1);
                }
            }
            case HEAVEN_PIERCING -> {
                if (now % 20 == 0) {
                    effect(player, MobEffects.DAMAGE_BOOST, 40, 1);
                }
            }
            default -> { }
        }
    }

    private static void tickMemoryAura(ServerPlayer player, State state, int now) {
        Arts.pulse(player,state.weapon,now,1);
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
            case NIGHT_SKY -> {
                dragonAura(player, now, true);
                if (now % 20 == 0) {
                    bindWithBranches(player, state, 20.0);
                    float absorbed = 0.0F;
                    for (LivingEntity target : enemies(player, 20.0, true)) {
                        effect(target, MobEffects.BLINDNESS, 40, 0);
                        effect(target, MobEffects.WEAKNESS, 40, 1);
                        damage(player, target, 3.0F);
                        absorbed += 1.0F;
                    }
                    if (absorbed > 0) {
                        player.heal(Math.min(absorbed, 4.0F));
                    }
                    ring(player, player.position(), 10.0, NIGHT_DEEP);
                }
            }
            case HEAVEN_PIERCING -> {
                // 不動 + 無造作な光線（自分にも当たる）。
                player.setDeltaMovement(Vec3.ZERO);
                player.fallDistance = 0.0F;
                if (state.lockPos != null
                        && player.position().distanceToSqr(state.lockPos) > 0.0001) {
                    player.teleportTo(state.level, state.lockPos.x, state.lockPos.y,
                            state.lockPos.z, player.getYRot(), player.getXRot());
                }
                if (now % 5 == 0) {
                    heavenRandomBeam(player);
                }
                if (now % 4 == 0) {
                    pillar(player, player.position(), ParticleTypes.END_ROD);
                }
            }
            case BLACK_LILY -> {
                if (now % 20 == 0) {
                    effect(player, MobEffects.MOVEMENT_SPEED, 40, 1);
                    effect(player, MobEffects.DAMAGE_BOOST, 40, 1);
                }
            }
            case TWIN_WING -> {
                // ファンネル: 浮遊する両刃が敵へ飛んで斬って戻る。
                // fix305: 範囲を少し小さく 13m・最大4体・4ダメージ/0.5秒、HP 3秒に1。
                tickFunnel(player, state, now);
                if (now % 60 == 0 && player.getHealth() > 1.0F) {
                    player.setHealth(Math.max(1.0F, player.getHealth() - 1.0F));
                }
            }
            case FROST_WHIP -> frostSnakeTick(player, state, now);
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
        if (player != null && state.weapon == Weapon.HEAVEN_PIERCING) {
            setHeavenBeamFlag(player, false);
        }
        discardFunnelBlades(state);
        restoreTempEnchantments(state);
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
        skillConeDamage(player, 8.0, 0.92, 12.0F, ParticleTypes.CRIT);
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.6F);
    }

    private static void horizontalSlash(ServerPlayer player) {
        for (LivingEntity t : skillTargets(player, 5.5, true)) {
            damage(player, t, 10.0F);
            knockback(t, player.position(), 0.7);
        }
        ring(player, player.position(), 4.0, ParticleTypes.SWEEP_ATTACK);
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.0F);
    }

    // ---------------------------------------------------------------- helpers

    /** fix430: a boss is an actual boss, not "HP >= 200". The old
     *  HP threshold made 762 of the 1,096 non-boss MobKit monsters
     *  (HP scales with floor) count as bosses, so every hard-CC
     *  art -- 青薔薇の氷結, 夜空の枝拘束, 霜鱗鞭の引き寄せ --
     *  silently skipped most SAO mobs while still working on
     *  vanilla mobs. Hard CC still never lands on real bosses:
     *  vanilla dragon/wither/warden, the canon BossEntity bosses,
     *  MobKit floor bosses and ヒースクリフ/ユウキ/オベイロン. */
    static boolean isBoss(LivingEntity e) {
        EntityType<?> type = e.getType();
        return type == EntityType.ENDER_DRAGON || type == EntityType.WITHER
                || type == EntityType.WARDEN
                || e instanceof BossEntity
                || e instanceof com.example.saomod.entity.RadiusBossEntity
                || e instanceof SaoCharacterEntity
                || (e instanceof KitMobs.Creature kit && kit.isFloorBoss());
    }

    /** fix12: hostile for damage purposes. EnderDragon is not a Monster,
     *  so it was silently immune to every art/skill; hard-CC callers pass
     *  includeBosses=false, which still excludes it (and other bosses). */
    static boolean isHostile(LivingEntity e) {
        if (e instanceof BossEntity boss && boss.isAlliedSummon()) {
            return false; // allied sword golem is never an enemy
        }
        if (TameSwitchManager.isFamiliar(e)) {
            return false; // fix433: a tamed familiar is never an enemy
        }
        // fix430: SAO hostile mobs that are PathfinderMob, not
        // Monster (武装集団, hostile デスガン -- both registered
        // MobCategory.MONSTER) and the boss characters
        // (ヒースクリフ/ユウキ/オベイロン, MobCategory.CREATURE)
        // were invisible to every art/skill. Friendly NPCs stay
        // CREATURE and are never included.
        return e instanceof Monster || e instanceof EnderDragon
                || e instanceof SaoCharacterEntity
                || e.getType().getCategory() == MobCategory.MONSTER;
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

    /** fix260: animals a sword skill may target -- land animals, water
     *  animals (squid / dolphin / turtle is an Animal) and ambient
     *  creatures (bat). Villagers / golems / players are not animals.
     *  Tamed pets are excluded so a skill never turns on a pet. */
    static boolean isAnimal(LivingEntity e) {
        if (e instanceof TamableAnimal tamable && tamable.isTame()) {
            return false;
        }
        return e instanceof Animal || e instanceof WaterAnimal
                || e instanceof AmbientCreature;
    }

    /** fix260: sword-skill target = hostile mob or animal. Arts and
     *  memory releases keep using isHostile / enemies (hostile only). */
    static boolean isSkillTarget(ServerPlayer player, LivingEntity e) {
        return isHostile(e) || isAnimal(e);
    }

    /** fix260: enemies() plus animals, for sword skills only (lunge
     *  assist, skill hits, combos, starburst, 心意 finisher). */
    static List<LivingEntity> skillTargets(ServerPlayer player, double radius,
                                           boolean includeBosses) {
        ServerLevel level = player.serverLevel();
        AABB box = player.getBoundingBox().inflate(radius);
        return level.getEntitiesOfClass(LivingEntity.class, box, e ->
                e != player && e.isAlive() && isSkillTarget(player, e)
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

    /** fix253 balance: swords strengthened, guns weakened. Every
     * sword-skill / 武装完全支配術 / 記憶解放術 hit routed through here
     * deals x1.4. Guns do not use this path (GunItem hurts directly),
     * so gun damage is unaffected by this multiplier. */
    static final float SWORD_DAMAGE_MULTIPLIER = 1.4F;

    static void damage(ServerPlayer player, LivingEntity target, float amount) {
        amount *= SWORD_DAMAGE_MULTIPLIER;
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
        coneDamage(player, length, cosAngle, dmg, particle, false);
    }

    /** fix260: coneDamage for sword skills -- animals are hit too. */
    static void skillConeDamage(ServerPlayer player, double length,
                                double cosAngle, float dmg,
                                ParticleOptions particle) {
        coneDamage(player, length, cosAngle, dmg, particle, true);
    }

    private static void coneDamage(ServerPlayer player, double length,
                                   double cosAngle, float dmg,
                                   ParticleOptions particle,
                                   boolean includeAnimals) {
        Vec3 dir = player.getLookAngle();
        for (LivingEntity t : includeAnimals
                ? skillTargets(player, length, true)
                : enemies(player, length, true)) {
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

    /** fix453: light ring (SlashFx) instead of the old sparse
     *  particle circle; square-smoke particles are swapped for
     *  sword-skill light inside SlashFx.ring. */
    static void ring(ServerPlayer player, Vec3 center, double radius, ParticleOptions particle) {
        SlashFx.ring(player.serverLevel(), center.add(0, 1.0, 0),
                radius, particle);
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
        // fix309: 赤薔薇は能力なしになったので氷結するのは青薔薇だけ。
        return weapon == Weapon.BLUE_ROSE;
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
            // Stale solus original with no transformed gun held: the gun
            // already reverted elsewhere; drop the record (no duplicate).
            boolean hasSolus = false;
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                if (GunItem.isSolus(player.getInventory().getItem(i))) {
                    hasSolus = true;
                }
            }
            if (!hasSolus) {
                data.remove(SOLUS_ORIGINAL_TAG);
            } else {
                restoreSolusHecateIfNeeded(player);
            }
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
        COMBOS.remove(playerId);
        LIGHTBLADE_SPIN_DIVES.remove(playerId);
        FINISHERS.remove(playerId);
        TERRAIN.remove(playerId);
        DUAL_NEXT_MAIN.remove(playerId);
        DUAL_LAST_ATTACK_TICK.remove(playerId);
        DUAL_WIELDING.remove(playerId);
        Incarnation.clear(playerId);
        if (event.getEntity() instanceof ServerPlayer p2) {
            restoreSolusHecateIfNeeded(p2);
        }
    }

    /** fix12: tick-based deadlines/state must not leak into the next
     *  world in the same JVM (integrated server restart). Frozen mobs
     *  keep their persistent tag and are restored on next load. */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        Cast.clear();
        STATES.clear();
        COOLDOWN_END.clear();
        SWORD_SKILL_COOLDOWN_END.clear();
        PENDING_SKILLS.clear();
        STARBURST_COMBOS.clear();
        DUAL_NEXT_MAIN.clear();
        DUAL_LAST_ATTACK_TICK.clear();
        DUAL_WIELDING.clear();
        DELAYED_CUTS.clear();
        COMBOS.clear();
        LIGHTBLADE_SPIN_DIVES.clear();
        FINISHERS.clear();
        HOMING_ARROWS.clear();
        SOLUS_TARGETS.clear();
        SOLUS_LEVELS.clear();
        SOLUS_SHOTS.clear();
        TERRAIN.clear();
        SUPER_COOLDOWN_END.clear();
        COUNTER_END.clear();
        COUNTER_MOTIONS.clear();
        TOTEM_EXPIRY.clear();
        FROZEN_REFCOUNT.clear();
        ROSE_FROZEN_REFCOUNT.clear();
        ORIGINAL_NO_AI.clear();
        Incarnation.DATA.clear();
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        // fix115: killing a person feeds メイトチョッパー much more.
        if (event.getSource().getEntity() instanceof ServerPlayer mateKiller
                && event.getSource().getDirectEntity() == mateKiller) {
            feedMateChopper(mateKiller, event.getEntity(), true);
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            State state = STATES.get(player.getUUID());
            setPetalsOut(player, false);
            if (state != null) {
                // fix12: death ends the art with the normal cooldown,
                // same as expiry/unequip.
                endState(player.getUUID(), state, player,
                        state.phase == Phase.MEMORY_RELEASE);
            }
            Incarnation.clear(player); // fix151: also hides the HUD gauge
            restoreSolusHecateIfNeeded(player);
            COMBOS.remove(player.getUUID());
            FINISHERS.remove(player.getUUID());
            COUNTER_END.remove(player.getUUID());
            COUNTER_MOTIONS.remove(player.getUUID());
            TERRAIN.remove(player.getUUID());
            PENDING_SKILLS.remove(player.getUUID());
            STARBURST_COMBOS.remove(player.getUUID());
            DUAL_NEXT_MAIN.remove(player.getUUID());
            DUAL_LAST_ATTACK_TICK.remove(player.getUUID());
            DUAL_WIELDING.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // アニヒレート・レイ通常攻撃不可 / 金木犀武装中・花盾中は攻撃不可。
        State state = STATES.get(player.getUUID());
        if (player.getMainHandItem().is(ModItems.ANNIHILATE_RAY.get())
                || (state != null && state.weapon == Weapon.FRAGRANT_OLIVE)
                || (player.isUsingItem() && player.getUseItem()
                        .is(ModItems.FRAGRANT_OLIVE_SWORD.get()))) {
            event.setCanceled(true);
        }
    }

    private static boolean applyingArmorIgnore = false;

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        // fix240: 無敵 during the 神聖剣 counter attack motion --
        // every hit (melee, projectile, explosion, environment) is
        // negated; only void / /kill (bypasses invulnerability)
        // still applies so nobody can get permanently stuck.
        if (event.getEntity() instanceof ServerPlayer countering
                && COUNTER_MOTIONS.containsKey(countering.getUUID())
                && !event.getSource()
                        .is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
            return;
        }
        // fix90: 神聖剣 counter stance negates hostile attacks and
        // counterattacks the attacker. Checked first so the counter
        // also covers hits the shield would only reduce.
        if (tryLiberatorCounter(event)) {
            return;
        }
        // fix298: マザーズロザリオ opening thrusts parry the
        // opponent's attack.
        if (tryRosarioParry(event)) {
            return;
        }
        // 金木犀の花盾: damage reduction while shielding.
        if (event.getEntity() instanceof ServerPlayer shielded
                && shielded.isUsingItem()
                && shielded.getUseItem().is(ModItems.FRAGRANT_OLIVE_SWORD.get())
                && event.getAmount() > 0) {
            event.setAmount(event.getAmount() * 0.2F);
            shielded.serverLevel().sendParticles(ParticleTypes.WAX_ON,
                    shielded.getX(), shielded.getY() + 1.2, shielded.getZ(),
                    10, 0.5, 0.6, 0.5, 0.02);
        }
        if (event.getSource().getEntity() instanceof ServerPlayer attacker
                && event.getSource().getDirectEntity() == attacker) {
            State state = STATES.get(attacker.getUUID());
            if (attacker.getMainHandItem().is(ModItems.ANNIHILATE_RAY.get())
                    || (state != null && state.weapon == Weapon.FRAGRANT_OLIVE)) {
                event.setCanceled(true);
                return;
            }
            if (state != null && state.weapon == Weapon.BLACK_LILY
                    && isHostile(event.getEntity())) {
                if (state.phase == Phase.FULL_CONTROL) {
                    effect(event.getEntity(), MobEffects.WITHER, 100, 1);
                } else if (!applyingArmorIgnore && event.getAmount() > 0) {
                    // 防御無視: re-apply as magic (bypasses armor).
                    float amount = event.getAmount();
                    event.setCanceled(true);
                    applyingArmorIgnore = true;
                    try {
                        event.getEntity().invulnerableTime = 0;
                        event.getEntity().hurt(
                                attacker.serverLevel().damageSources().magic(), amount);
                    } finally {
                        applyingArmorIgnore = false;
                    }
                    Incarnation.onHurt(event);
                    return;
                }
            }
        }
        // fix115: メイトチョッパー grows by cutting people. Direct
        // melee/skill hits only (source entity == attacker), and not
        // for hits already cancelled above.
        if (event.getAmount() > 0
                && event.getSource().getEntity() instanceof ServerPlayer mateAttacker
                && event.getSource().getDirectEntity() == mateAttacker) {
            feedMateChopper(mateAttacker, event.getEntity(), false);
        }
        if (tryQueueDelayedCut(event)) {
            return; // cut lands in 5 s; 心意 registers when it lands
        }
        Incarnation.onHurt(event);
    }

    /** 熾焔弓 武装中: each shot rains 9 fire arrows (1 homing). */
    @SubscribeEvent
    public static void onArrowLoose(ArrowLooseEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !event.getBow().is(ModItems.SCORCHING_FLAME_BOW.get())) {
            return;
        }
        State state = STATES.get(player.getUUID());
        if (state == null || state.weapon != Weapon.SCORCHING_FLAME
                || event.getCharge() < 10 || !event.hasAmmo()) {
            return;
        }
        Vec3 center = lookTarget(player, 32.0);
        ServerLevel level = player.serverLevel();
        for (int i = 0; i < 8; i++) {
            double ox = (level.random.nextDouble() - 0.5) * 8.0;
            double oz = (level.random.nextDouble() - 0.5) * 8.0;
            Arrow arrow = new Arrow(level, player);
            arrow.setPos(center.x + ox, center.y + 14.0, center.z + oz);
            arrow.setDeltaMovement(0, -1.2, 0);
            arrow.setSecondsOnFire(100);
            arrow.setBaseDamage(6.0);
            arrow.pickup = Arrow.Pickup.CREATIVE_ONLY;
            level.addFreshEntity(arrow);
        }
        LivingEntity nearest = null;
        double best = 32.0 * 32.0;
        for (LivingEntity e : enemies(player, 32.0, true)) {
            double d = e.distanceToSqr(center.x, center.y, center.z);
            if (d < best) { best = d; nearest = e; }
        }
        Arts.ninth(nearest,level,player,center);
        if (nearest != null) {
            HOMING_ARROWS.add(new HomingArrow(player.getUUID(), level,
                    nearest.getUUID(), center.add(0, 14.0, 0), 8.0F, true, false));
        }
        sound(player, SoundEvents.BLAZE_SHOOT, 0.8F, 1.2F);
    }

    /** ソルス initial arrow impact starts the homing barrage. */
    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (event.getProjectile().level().isClientSide) {
            return;
        }
        UUID ownerId = SOLUS_SHOTS.remove(event.getProjectile().getId());
        if (ownerId == null) {
            return;
        }
        ServerLevel level = (ServerLevel) event.getProjectile().level();
        Vec3 center = event.getRayTraceResult().getLocation();
        Map<UUID, Float> targets = new HashMap<>();
        AABB box = new AABB(center, center).inflate(100.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && isHostile(e)
                        && e.distanceToSqr(center.x, center.y, center.z) <= 100.0 * 100.0)) {
            targets.put(e.getUUID(), 0.0F);
        }
        SOLUS_TARGETS.put(ownerId, targets);
        SOLUS_LEVELS.put(ownerId, level);
        level.sendParticles(ParticleTypes.END_ROD, center.x, center.y + 1, center.z,
                60, 2.0, 2.0, 2.0, 0.05);
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
        if (owner != null) {
            message(owner, "スーパーアカウント002:ソルス 対象" + targets.size() + "体");
        }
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
        Arts.mark(target,"future");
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
     * 時穿剣 記憶解放術「過去を斬る」: every enemy that was within 5 m of
     * the player 5 seconds ago is cut now, even if it has since fled
     * (enemies that only just arrived are not hit). If the art was released
     * before 5 s of history exists, the oldest sample is used instead.
     */
    private static void timePastSlash(ServerPlayer player, State state, int now) {
        Arts.mark(player,"past");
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
            if (past == null || past.pos().distanceToSqr(playerPast) > 5.0 * 5.0) {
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
        ring(player, player.position(), 5.0, ParticleTypes.ENCHANT);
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

    // ------------------------------------------------------------ fix41 神器

    private static void branchParticles(ServerLevel level, LivingEntity target,
                                        ParticleOptions particle) {
        for (int i = 0; i < 6; i++) {
            double angle = i * Math.PI / 3.0;
            double x = target.getX() + Math.cos(angle) * 0.7;
            double z = target.getZ() + Math.sin(angle) * 0.7;
            level.sendParticles(particle, x, target.getY() + 0.3, z,
                    1, -Math.cos(angle) * 0.05, 0.12, -Math.sin(angle) * 0.05, 1.0);
        }
    }

    /** 黒い枝で雁字搦め: hard-bind non-boss enemies in radius. */
    private static void bindWithBranches(ServerPlayer player, State state, double radius) {
        int bound = 0;
        for (LivingEntity t : enemies(player, radius, false)) {
            if (state.frozenMobs.add(t.getUUID())) {
                freezeMob(t, false);
                bound++;
            }
            Arts.vines(state.level, t, NIGHT_DEEP);
        }
        if (bound > 0) {
            message(player, bound + "体を黒い枝で拘束");
        }
    }

    private static void applyTempEnchantments(ServerPlayer player, State state) {
        ItemStack stack = player.getMainHandItem();
        state.enchantedStack = stack;
        if (state.weapon == Weapon.NIGHT_SKY) {
            state.prevSharpness = EnchantmentHelper.getItemEnchantmentLevel(
                    Enchantments.SHARPNESS, stack);
            state.prevUnbreaking = EnchantmentHelper.getItemEnchantmentLevel(
                    Enchantments.UNBREAKING, stack);
            setEnchantLevel(stack, Enchantments.SHARPNESS,
                    Math.max(5, state.prevSharpness));
            setEnchantLevel(stack, Enchantments.UNBREAKING,
                    Math.max(3, state.prevUnbreaking));
        } else if (state.weapon == Weapon.SCORCHING_FLAME) {
            state.prevInfinity = EnchantmentHelper.getItemEnchantmentLevel(
                    Enchantments.INFINITY_ARROWS, stack);
            setEnchantLevel(stack, Enchantments.INFINITY_ARROWS, 1);
            if (EnchantmentHelper.getItemEnchantmentLevel(
                    Enchantments.FLAMING_ARROWS, stack) < 1) {
                stack.enchant(Enchantments.FLAMING_ARROWS, 1);
            }
        }
    }

    private static void setEnchantLevel(ItemStack stack,
                                        net.minecraft.world.item.enchantment.Enchantment ench,
                                        int level) {
        Map<net.minecraft.world.item.enchantment.Enchantment, Integer> map =
                new HashMap<>(EnchantmentHelper.getEnchantments(stack));
        if (level <= 0) {
            map.remove(ench);
        } else {
            map.put(ench, level);
        }
        EnchantmentHelper.setEnchantments(map, stack);
    }

    /** Restore only if the level is still exactly what the art applied
     *  (a grindstone/anvil change during the art is respected). */
    private static void restoreTempEnchantments(State state) {
        ItemStack stack = state.enchantedStack;
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (state.prevSharpness >= 0 && EnchantmentHelper.getItemEnchantmentLevel(
                Enchantments.SHARPNESS, stack) == Math.max(5, state.prevSharpness)) {
            setEnchantLevel(stack, Enchantments.SHARPNESS, state.prevSharpness);
        }
        if (state.prevUnbreaking >= 0 && EnchantmentHelper.getItemEnchantmentLevel(
                Enchantments.UNBREAKING, stack) == Math.max(3, state.prevUnbreaking)) {
            setEnchantLevel(stack, Enchantments.UNBREAKING, state.prevUnbreaking);
        }
        if (state.prevInfinity >= 0 && EnchantmentHelper.getItemEnchantmentLevel(
                Enchantments.INFINITY_ARROWS, stack) == 1) {
            setEnchantLevel(stack, Enchantments.INFINITY_ARROWS, state.prevInfinity);
        }
        state.enchantedStack = null;
    }

    private static void setHeavenBeamFlag(ServerPlayer player, boolean on) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.is(ModItems.HEAVEN_PIERCING_SWORD.get())) {
                continue;
            }
            if (on && stack == player.getMainHandItem()) {
                stack.getOrCreateTag().putBoolean(HEAVEN_BEAM_TAG, true);
            } else if (stack.hasTag()) {
                stack.getTag().remove(HEAVEN_BEAM_TAG);
            }
        }
    }

    /** 天穿剣 武装中 left-click: instant-hit light beam (gun-like). */
    public static void handleHeavenBeam(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state == null || state.weapon != Weapon.HEAVEN_PIERCING
                || state.phase != Phase.FULL_CONTROL
                || !player.getMainHandItem().is(ModItems.HEAVEN_PIERCING_SWORD.get())) {
            return;
        }
        int now = player.server.getTickCount();
        if (now - HEAVEN_BEAM_LAST.getOrDefault(player.getUUID(), -100) < 10) {
            return;
        }
        HEAVEN_BEAM_LAST.put(player.getUUID(), now);
        beam(player, 32.0, 1.2, 8.0F, ParticleTypes.END_ROD, false);
        sound(player, SoundEvents.BEACON_POWER_SELECT, 0.6F, 1.9F);
    }

    private static void heavenRandomBeam(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 start = player.getEyePosition().add(0, 1.5, 0);
        double yaw = level.random.nextDouble() * Math.PI * 2;
        double pitch = (level.random.nextDouble() - 0.3) * 1.2;
        Vec3 dir = new Vec3(Math.cos(yaw) * Math.cos(pitch), Math.sin(pitch),
                Math.sin(yaw) * Math.cos(pitch)).normalize();
        for (double d = 1; d <= 20; d += 1.5) {
            Vec3 p = start.add(dir.scale(d));
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z,
                    2, 0.05, 0.05, 0.05, 0.0);
        }
        for (LivingEntity t : enemies(player, 20.0, true)) {
            Vec3 to = t.getEyePosition().subtract(start);
            double along = to.dot(dir);
            if (along > 0 && along <= 20
                    && to.lengthSqr() - along * along <= 2.25) {
                damage(player, t, 6.0F);
            }
        }
        if (level.random.nextFloat() < 0.2F && player.getHealth() > 1.0F) {
            player.setHealth(Math.max(1.0F, player.getHealth() - 2.0F));
            message(player, "光線が自分にも当たった");
        }
        sound(player, SoundEvents.BEACON_AMBIENT, 0.5F, 1.8F);
    }

    // ---- 雙翼刃ファンネル (fix43) ----
    // 竜巻状の粒子ではなく、雙翼刃そのものが空中に浮かび、敵へ飛んで
    // 斬って戻ってくる。実体は ThrownWeaponEntity の funnel コピーで、
    // マルチでも他プレイヤーから見える。ダメージ仕様は fix41 と同じ:
    // 13m 以内・最大4体・4ダメージ/0.5秒（HP 3秒に1は呼び出し側）。

    private static void spawnFunnelBlades(ServerPlayer player, State state) {
        discardFunnelBlades(state);
        for (int i = 0; i < 2; i++) {
            FunnelBlade blade = new FunnelBlade(i == 0 ? 1 : -1);
            state.funnelBlades[i] = blade;
            spawnFunnelBlade(player, state, blade, i == 0);
        }
        sound(player, SoundEvents.TRIDENT_RETURN, 0.8F, 1.3F);
    }

    private static void spawnFunnelBlade(ServerPlayer player, State state,
                                         FunnelBlade blade, boolean mainHand) {
        ItemStack copy = (mainHand ? player.getMainHandItem()
                : player.getOffhandItem()).copy();
        copy.setCount(1);
        // creativeCopy=true: never given back or dropped on removal.
        ThrownWeaponEntity entity = new ThrownWeaponEntity(
                state.level, player, copy, 0.0F, true, false, mainHand);
        entity.setFunnel(true);
        Vec3 hover = funnelHoverPos(player, blade.side, player.server.getTickCount());
        entity.setPos(hover.x, hover.y, hover.z);
        entity.setYRot(player.getYRot());
        if (state.level.addFreshEntity(entity)) {
            blade.entityId = entity.getUUID();
        } else {
            blade.entityId = null; // retried next tick
        }
    }

    private static void discardFunnelBlades(State state) {
        for (int i = 0; i < state.funnelBlades.length; i++) {
            FunnelBlade blade = state.funnelBlades[i];
            if (blade != null && blade.entityId != null) {
                Entity e = state.level.getEntity(blade.entityId);
                if (e != null) {
                    e.discard();
                }
            }
            state.funnelBlades[i] = null;
        }
    }

    /** Hover point beside the player's shoulder, gently bobbing. */
    private static Vec3 funnelHoverPos(ServerPlayer player, int side, int now) {
        double yaw = Math.toRadians(player.getYRot());
        // Right vector of the player's facing.
        double rx = Math.cos(yaw), rz = Math.sin(yaw);
        double bob = Math.sin(now * 0.12 + side * 1.7) * 0.12;
        return new Vec3(player.getX() + rx * 1.1 * side,
                player.getY() + 1.7 + bob,
                player.getZ() + rz * 1.1 * side);
    }

    private static void tickFunnel(ServerPlayer player, State state, int now) {
        if (state.funnelBlades[0] == null) {
            spawnFunnelBlades(player, state); // e.g. state restored oddly
        }
        // 0.5秒ごとに最大4体を両刃へ振り分ける（単体相手では左右交互）。
        if (now % 10 == 0) {
            List<LivingEntity> targets = enemies(player, 13.0, true);
            targets.sort(java.util.Comparator.comparingDouble(
                    t -> t.distanceToSqr(player)));
            int offset = (now / 10) % 2;
            // Codex fix43: never reserve the same enemy on both blades,
            // and cap total pending slashes at 4 so delayed arrivals
            // cannot burst past the 4-per-0.5s spec.
            int pending = 0;
            for (FunnelBlade b : state.funnelBlades) {
                if (b != null) pending += b.queue.size();
            }
            int assigned = 0;
            for (LivingEntity target : targets) {
                if (assigned >= 4 || pending + assigned >= 4) break;
                boolean reserved = false;
                for (FunnelBlade b : state.funnelBlades) {
                    if (b != null && b.queue.contains(target.getUUID())) {
                        reserved = true;
                        break;
                    }
                }
                if (!reserved) {
                    state.funnelBlades[(assigned + offset) % 2]
                            .queue.add(target.getUUID());
                    assigned++;
                }
            }
        }
        for (FunnelBlade blade : state.funnelBlades) {
            if (blade != null) {
                tickFunnelBlade(player, state, blade, now);
            }
        }
    }

    private static void tickFunnelBlade(ServerPlayer player, State state,
                                        FunnelBlade blade, int now) {
        Entity found = blade.entityId != null
                ? state.level.getEntity(blade.entityId) : null;
        if (!(found instanceof ThrownWeaponEntity entity) || entity.isRemoved()) {
            // Lost (spawn failure / failsafe): re-form beside the player.
            blade.queue.clear();
            spawnFunnelBlade(player, state, blade, blade.side > 0);
            return;
        }
        // Drop dead / escaped targets from the queue.
        while (!blade.queue.isEmpty()) {
            Entity t = state.level.getEntity(blade.queue.peek());
            if (t instanceof LivingEntity living && living.isAlive()
                    && living.distanceToSqr(player) <= 24.0 * 24.0) {
                break;
            }
            blade.queue.poll();
        }
        Vec3 pos = entity.position();
        Vec3 dest;
        double speed;
        LivingEntity target = null;
        if (!blade.queue.isEmpty()) {
            target = (LivingEntity) state.level.getEntity(blade.queue.peek());
            dest = target.position().add(0, target.getBbHeight() * 0.6, 0);
            speed = 2.8; // dash out and slash
        } else {
            dest = funnelHoverPos(player, blade.side, now);
            // Glide back / keep up with a moving player without snapping.
            speed = Math.max(0.55, pos.distanceTo(dest) * 0.4);
        }
        Vec3 to = dest.subtract(pos);
        double dist = to.length();
        if (target != null && dist <= Math.max(1.4, speed)) {
            // Slash on arrival, then head for the next target / hover.
            blade.queue.poll();
            target.invulnerableTime = 0;
            damage(player, target, 4.0F);
            state.level.sendParticles(ParticleTypes.SWEEP_ATTACK,
                    target.getX(), target.getY() + target.getBbHeight() * 0.6,
                    target.getZ(), 2, 0.2, 0.2, 0.2, 0.0);
            sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F, 1.5F);
            entity.setPos(dest.x, dest.y, dest.z);
            return;
        }
        if (dist > 1.0E-4) {
            Vec3 step = to.normalize().scale(Math.min(dist, speed));
            Vec3 next = pos.add(step);
            entity.setPos(next.x, next.y, next.z);
            entity.setDeltaMovement(step);
            // Face the travel direction (renderer stands the blade up).
            entity.setYRot((float) (Math.atan2(-step.x, step.z)
                    * (180.0 / Math.PI)));
            if (target != null && now % 2 == 0) {
                // Thin trail only - no tornado cloud.
                state.level.sendParticles(ParticleTypes.END_ROD,
                        next.x, next.y, next.z, 1, 0.02, 0.02, 0.02, 0.0);
            }
        } else if (target == null) {
            entity.setYRot(player.getYRot()); // idle: face where player faces
        }
    }

    // ---- 霜鱗鞭 ----

    private static void frostWhipAttack(ServerPlayer player, int now) {
        // 右長押し溜め = 長リーチ攻撃（武装完全支配術の発動形、CD 3秒）。
        // fix300: like the ヴァリアブル・シックル blade (fix299), only
        // the whip lash extends toward the enemy -- the handle stays in
        // the hand (held model swaps to handle-only via the whip_out
        // NBT flag) and the lash retracts back into it. The item never
        // leaves the hand; damage is dealt by the extending lash tip
        // entity (piercing, hostile mobs only, 12 m reach).
        ItemStack held = player.getMainHandItem();
        if (held.hasTag() && held.getTag().getBoolean(WHIP_OUT_TAG)
                && held.getTag().getLong(WHIP_OUT_EXPIRY_TAG)
                        > player.serverLevel().getGameTime()) {
            message(player, "鞭が戻るまで待って");
            return;
        }
        if (!player.isCreative() && now < SWORD_SKILL_COOLDOWN_END
                .getOrDefault(player.getUUID(), 0)) {
            message(player, "クールダウン中");
            return;
        }
        SWORD_SKILL_COOLDOWN_END.put(player.getUUID(), now + 3 * 20);
        ItemStack lash = held.copy();
        lash.setCount(1);
        if (lash.hasTag()) {
            lash.getTag().remove(WHIP_OUT_TAG);
            lash.getTag().remove(WHIP_OUT_EXPIRY_TAG);
        }
        held.getOrCreateTag().putBoolean(WHIP_OUT_TAG, true);
        held.getTag().putLong(WHIP_OUT_EXPIRY_TAG,
                player.serverLevel().getGameTime() + 200L);
        ThrownWeaponEntity tip = new ThrownWeaponEntity(
                player.serverLevel(), player, lash, 10.0F, true, false, true);
        tip.setBladeOnly(true);
        Vec3 dir = frostWhipDirection(player);
        tip.setDeltaMovement(dir.scale(2.4));
        tip.setYRot((float) (Math.atan2(dir.x, dir.z) * (180.0 / Math.PI)));
        tip.setXRot((float) (Math.atan2(dir.y, dir.horizontalDistance())
                * (180.0 / Math.PI)));
        player.serverLevel().addFreshEntity(tip);
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.3F);
        message(player, "霜鱗鞭 武装完全支配術: 長リーチ攻撃");
    }

    /** fix300: direction the 霜鱗鞭 lash extends: toward the hostile
     *  enemy nearest the crosshair within its 12 m reach and a narrow
     *  cone (line of sight required), else the look direction. */
    private static Vec3 frostWhipDirection(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity candidate : enemies(player, 12.0, true)) {
            Vec3 center = candidate.position()
                    .add(0.0, candidate.getBbHeight() * 0.55, 0.0);
            Vec3 to = center.subtract(eye);
            double dist = to.length();
            if (dist < 1.0E-4 || dist > 12.0) {
                continue;
            }
            double dot = to.normalize().dot(look);
            if (dot < 0.92 || !player.hasLineOfSight(candidate)) {
                continue;
            }
            double score = (1.0 - dot) * 100.0 + dist * 0.05;
            if (score < bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        if (best == null) {
            return look;
        }
        Vec3 center = best.position()
                .add(0.0, best.getBbHeight() * 0.55, 0.0);
        return center.subtract(eye).normalize();
    }

    private static void tryStartFrostMemory(ServerPlayer player, int now) {
        int cooldownEnd = COOLDOWN_END.getOrDefault(player.getUUID(), 0);
        if (!player.isCreative() && now < cooldownEnd) {
            message(player, "クールダウン中（あと" + remainSec(cooldownEnd, now) + "秒）");
            return;
        }
        State state = new State(Weapon.FROST_WHIP, Phase.MEMORY_RELEASE,
                now + MEMORY_RELEASE_TICKS, player.serverLevel(), now);
        STATES.put(player.getUUID(), state);
        message(player, "霜鱗鞭 記憶解放術: 本来の蛇を呼び覚ます");
        sound(player, SoundEvents.ENDER_DRAGON_GROWL, 0.7F, 1.4F);
        ring(player, player.position(), 6.0, ParticleTypes.SNOWFLAKE);
        pillar(player, player.position(), ParticleTypes.SNOWFLAKE);
    }

    private static void frostSnakeTick(ServerPlayer player, State state, int now) {
        ServerLevel level = state.level;
        // 蛇の姿: spiral of ice scales around the user.
        for (int i = 0; i < 10; i++) {
            double t = i / 10.0;
            double angle = now * 0.25 - t * Math.PI * 3;
            double r = 1.5 + t * 3.5;
            level.sendParticles(i % 3 == 0 ? ParticleTypes.END_ROD
                            : ParticleTypes.SNOWFLAKE,
                    player.getX() + Math.cos(angle) * r,
                    player.getY() + 0.5 + t * 3.0,
                    player.getZ() + Math.sin(angle) * r, 1, 0, 0.02, 0, 0.01);
        }
        if (now % 10 != 0) {
            return;
        }
        // 死詛蟲の自動追尾: 標的を引き寄せる。
        for (LivingEntity t : enemies(player, 20.0, false)) {
            pullToward(t, player.position(), 0.55);
            effect(t, MobEffects.MOVEMENT_SLOWDOWN, 30, 2);
            if (t.distanceToSqr(player) < 16.0) {
                damage(player, t, 2.0F);
            }
        }
        // 効果（ドロップ・経験値）も自身へ引き寄せる。
        AABB box = player.getBoundingBox().inflate(13.0);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) {
            Vec3 dir = player.position().add(0, 1, 0).subtract(item.position());
            if (dir.lengthSqr() > 1.0) {
                item.setDeltaMovement(dir.normalize().scale(0.45));
            }
        }
        for (ExperienceOrb orb : level.getEntitiesOfClass(ExperienceOrb.class, box)) {
            Vec3 dir = player.position().add(0, 1, 0).subtract(orb.position());
            if (dir.lengthSqr() > 1.0) {
                orb.setDeltaMovement(dir.normalize().scale(0.45));
            }
        }
    }

    // ---- 金木犀 shield ----

    public static void onOliveShieldTick(ServerPlayer player) {
        Arts.mark(player,"shield");
        setPetalsOut(player, true);
    }

    public static void onOliveShieldEnd(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state == null || state.weapon != Weapon.FRAGRANT_OLIVE) {
            setPetalsOut(player, false);
        }
    }

    // ---- fix329: 光剣 + ピストル X特殊モーション ----

    /** X while holding a light blade with a pistol in the offhand:
     *  ソニックリープ toward the opponent, 3 offhand pistol shots
     *  on the way in, a head-first somersault rush, then
     *  ヴォーパル・ストライク with the light blade. Needs 3 loaded
     *  rounds in the pistol (survival); creative always works.
     *  Shares the sword-skill cooldown. */
    private static void startLightbladePistolCombo(ServerPlayer player,
                                                   int now) {
        if (LIGHTBLADE_PISTOL_COMBOS.containsKey(player.getUUID())) {
            return; // already running
        }
        if (player.isUsingItem()) {
            message(player, "構えを解いてからXで特殊モーション");
            return;
        }
        int cooldownEnd = SWORD_SKILL_COOLDOWN_END
                .getOrDefault(player.getUUID(), 0);
        if (!player.isCreative() && now < cooldownEnd) {
            message(player, "ソードスキル クールダウン中（あと"
                    + remainSec(cooldownEnd, now) + "秒）");
            return;
        }
        ItemStack off = player.getOffhandItem();
        if (!player.isCreative() && GunItem.magazineOf(off) < 3) {
            message(player, "オフハンドのピストルに3発必要（Rでリロード）");
            return;
        }
        LivingEntity target = lungeTarget(player);
        if (target != null) {
            faceTarget(player, target);
        }
        message(player, "特殊モーション「ソニックリープ → ピストル3連射"
                + " → 回転突入 → ヴォーパル・ストライク」");
        SkillTree.noteSkillUsedByName(player, "ソニックリープ");
        SkillTree.noteSkillUsedByName(player, "ヴォーパル・ストライク");
        if (!player.isCreative()) {
            SWORD_SKILL_COOLDOWN_END.put(player.getUUID(),
                    now + LIGHTBLADE_PISTOL_COOLDOWN_TICKS);
        }
        skillGlow(player, 40, 1);
        player.swing(InteractionHand.MAIN_HAND, true);
        // 相手に走ってソニックリープ: leap toward the opponent
        // (or straight ahead on a whiff).
        Vec3 dir = comboDirection(player, target);
        double dist = target != null
                ? player.distanceTo(target) : 8.0;
        double power = Math.max(0.9, Math.min(1.6, dist * 0.22));
        player.setDeltaMovement(dir.x * power, 0.36, dir.z * power);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.7F);
        LIGHTBLADE_PISTOL_COMBOS.put(player.getUUID(),
                new LightbladePistolCombo(player.serverLevel(),
                        player.getMainHandItem(), off,
                        target != null ? target.getUUID() : null, now));
    }

    /** Horizontal direction toward the combo target (look direction
     *  when there is none / it is gone). */
    private static Vec3 comboDirection(ServerPlayer player,
                                       LivingEntity target) {
        if (target != null && target.isAlive()) {
            Vec3 to = target.position().subtract(player.position());
            Vec3 flat = new Vec3(to.x, 0, to.z);
            if (flat.lengthSqr() > 0.01) {
                return flat.normalize();
            }
        }
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        return flat.lengthSqr() > 0.001
                ? flat.normalize() : new Vec3(0, 0, 1);
    }

    private static void tickLightbladePistolCombos(
            net.minecraft.server.MinecraftServer server, int now) {
        if (LIGHTBLADE_PISTOL_COMBOS.isEmpty()) {
            return;
        }
        for (UUID playerId
                : new ArrayList<>(LIGHTBLADE_PISTOL_COMBOS.keySet())) {
            LightbladePistolCombo combo =
                    LIGHTBLADE_PISTOL_COMBOS.get(playerId);
            ServerPlayer player =
                    server.getPlayerList().getPlayer(playerId);
            if (player == null || !player.isAlive()
                    || player.level() != combo.level
                    || player.getMainHandItem() != combo.mainStack
                    || player.getOffhandItem() != combo.offStack
                    || !GunItem.isLightbladePistol(player)) {
                LIGHTBLADE_PISTOL_COMBOS.remove(playerId);
                continue; // logout / death / swap cancels
            }
            player.fallDistance = 0.0F;
            LivingEntity target = null;
            if (combo.targetId != null) {
                Entity e = combo.level.getEntity(combo.targetId);
                if (e instanceof LivingEntity living
                        && living.isAlive()) {
                    target = living;
                }
            }
            int elapsed = now - combo.startTick;
            // Stage timeline: 3 = ソニックリープ slash,
            // 6/10/14 = offhand pistol shots, 18 = head-first
            // somersault rush, 28 = ヴォーパル・ストライク.
            if (combo.stage == 0 && elapsed >= 3) {
                combo.stage = 1;
                if (target != null) {
                    faceTarget(player, target);
                }
                player.swing(InteractionHand.MAIN_HAND, true);
                skillConeDamage(player, 7.0, 0.75, 12.0F,
                        ParticleTypes.CRIT);
                sound(player, SoundEvents.PLAYER_ATTACK_SWEEP,
                        1.0F, 1.7F);
            }
            if (combo.stage >= 1 && combo.stage <= 3
                    && elapsed >= 6 + (combo.stage - 1) * 4) {
                combo.stage++;
                if (target != null) {
                    faceTarget(player, target);
                }
                if (player.getOffhandItem().getItem()
                        instanceof GunItem pistol) {
                    pistol.firePistolShot(player,
                            InteractionHand.OFF_HAND, 0.0F, target);
                }
            }
            if (combo.stage == 4 && elapsed >= 18) {
                combo.stage = 5;
                if (target != null) {
                    faceTarget(player, target);
                }
                // 頭から回転しながら突っ込む: vertical somersault
                // (same client body-turn as スターバースト's flip)
                // while rushing the opponent.
                ModNetwork.CHANNEL.send(
                        PacketDistributor.TRACKING_ENTITY_AND_SELF
                                .with(() -> player),
                        new ModNetwork.StarburstSpinPacket(
                                player.getId(), 10, true));
                Vec3 dir = comboDirection(player, target);
                player.setDeltaMovement(dir.x * 1.35, 0.45,
                        dir.z * 1.35);
                player.hurtMarked = true;
                skillGlow(player, 16, 1);
                sound(player, SoundEvents.PLAYER_ATTACK_SWEEP,
                        0.9F, 1.2F);
            }
            if (combo.stage == 5 && elapsed >= 28) {
                LIGHTBLADE_PISTOL_COMBOS.remove(playerId);
                if (target != null) {
                    faceTarget(player, target);
                }
                // 突っ込んだら光剣でヴォーパル・ストライク.
                player.swing(InteractionHand.MAIN_HAND, true);
                dash(player, 0.6, 0.1);
                Vec3 look = player.getLookAngle();
                Vec3 start = player.getEyePosition();
                for (double d = 1.0; d <= 9.0; d += 0.5) {
                    Vec3 pos = start.add(look.scale(d));
                    player.serverLevel().sendParticles(
                            ParticleTypes.END_ROD, pos.x, pos.y, pos.z,
                            2, 0.05, 0.05, 0.05, 0.0);
                }
                skillConeDamage(player, 9.0, 0.97, 22.0F,
                        ParticleTypes.CRIT);
                sound(player, SoundEvents.PLAYER_ATTACK_CRIT,
                        1.0F, 0.8F);
                afterSwordSkillStrike(player, combo.targetId);
            }
        }
    }

    // ---- fix331: 光剣単体 右クリック 回転突入 ----

    /** Solo light blade sword skill: leap up, tip head-first into
     *  a forward somersault (one full vertical rotation, the same
     *  client body-turn as スターバースト's flip) and rush the
     *  opponent while rotating, blade out, striking on contact or
     *  as the rotation completes. No target: rush straight ahead
     *  and strike the air. Shares the sword-skill cooldown
     *  (placeholder 6 s, creative = none). */
    private static boolean startLightbladeSpinDive(ServerPlayer player,
                                                   int now) {
        if (LIGHTBLADE_SPIN_DIVES.containsKey(player.getUUID())) {
            return true; // already diving
        }
        int cooldownEnd = SWORD_SKILL_COOLDOWN_END
                .getOrDefault(player.getUUID(), 0);
        if (!player.isCreative() && now < cooldownEnd) {
            message(player, "ソードスキル クールダウン中（あと"
                    + remainSec(cooldownEnd, now) + "秒）");
            return false;
        }
        LivingEntity target = lungeTarget(player);
        if (target != null) {
            faceTarget(player, target);
        }
        message(player, "ソードスキル「フォトン・スラッシュ（回転突入）」");
        SkillTree.noteSkillUsedByName(player, "フォトン・スラッシュ");
        if (!player.isCreative()) {
            SWORD_SKILL_COOLDOWN_END.put(player.getUUID(),
                    now + LIGHTBLADE_SPIN_DIVE_COOLDOWN_TICKS);
        }
        skillGlow(player, LIGHTBLADE_SPIN_DIVE_TICKS + 8, 1);
        player.swing(InteractionHand.MAIN_HAND, true);
        Vec3 dir = comboDirection(player, target);
        // Leap up and tip head-first into the rotation; the tick
        // handler steers the rush from here.
        ModNetwork.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF
                        .with(() -> player),
                new ModNetwork.StarburstSpinPacket(player.getId(),
                        LIGHTBLADE_SPIN_DIVE_TICKS, true));
        player.setDeltaMovement(dir.x * 0.85, 0.62, dir.z * 0.85);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        sound(player, SoundEvents.BEACON_AMBIENT, 0.8F, 2.0F);
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, 1.3F);
        LIGHTBLADE_SPIN_DIVES.put(player.getUUID(),
                new LightbladeSpinDive(player.serverLevel(),
                        player.getMainHandItem(),
                        target != null ? target.getUUID() : null,
                        dir, now));
        return true;
    }

    private static void tickLightbladeSpinDives(
            net.minecraft.server.MinecraftServer server, int now) {
        if (LIGHTBLADE_SPIN_DIVES.isEmpty()) {
            return;
        }
        for (UUID playerId
                : new ArrayList<>(LIGHTBLADE_SPIN_DIVES.keySet())) {
            LightbladeSpinDive dive =
                    LIGHTBLADE_SPIN_DIVES.get(playerId);
            ServerPlayer player =
                    server.getPlayerList().getPlayer(playerId);
            if (player == null || !player.isAlive()
                    || player.level() != dive.level
                    || player.getMainHandItem() != dive.mainStack
                    || !GunItem.isLightblade(player.getMainHandItem())
                    || GunItem.isHandgun(player.getOffhandItem())) {
                LIGHTBLADE_SPIN_DIVES.remove(playerId);
                continue; // logout / death / swap cancels
            }
            player.fallDistance = 0.0F;
            LivingEntity target = null;
            if (dive.targetId != null) {
                Entity e = dive.level.getEntity(dive.targetId);
                if (e instanceof LivingEntity living
                        && living.isAlive()) {
                    target = living;
                }
            }
            int elapsed = now - dive.startTick;
            boolean contact = target != null && elapsed >= 8
                    && player.distanceToSqr(target) <= 3.2 * 3.2;
            if (contact || elapsed >= LIGHTBLADE_SPIN_DIVE_TICKS
                    || (elapsed >= 6 && player.horizontalCollision)) {
                LIGHTBLADE_SPIN_DIVES.remove(playerId);
                if (target != null) {
                    faceTarget(player, target);
                }
                // Strike as the flip completes / on contact.
                player.swing(InteractionHand.MAIN_HAND, true);
                dash(player, 0.35, 0.12);
                skillConeDamage(player, 6.5, 0.55,
                        LIGHTBLADE_SPIN_DIVE_DAMAGE,
                        ParticleTypes.END_ROD);
                sound(player, SoundEvents.PLAYER_ATTACK_CRIT,
                        1.0F, 0.9F);
                sound(player, SoundEvents.BEACON_AMBIENT, 0.7F, 1.6F);
                afterSwordSkillStrike(player, dive.targetId);
                continue;
            }
            // Steer the rush: speed ramps up while rotating, the
            // arc rises first then dives head-first at the target
            // (straight ahead on a whiff).
            Vec3 dir = comboDirection(player, target);
            if (target == null) {
                dir = dive.dir;
            }
            double speed = 0.85 + 0.6 * elapsed
                    / (double) LIGHTBLADE_SPIN_DIVE_TICKS;
            double vy;
            if (elapsed < 6) {
                vy = 0.42 - elapsed * 0.07;
            } else if (target != null) {
                vy = Math.max(-0.55, Math.min(0.3,
                        (target.getY() + 0.9 - player.getY()) * 0.18));
            } else {
                vy = -0.22;
            }
            player.setDeltaMovement(dir.x * speed, vy, dir.z * speed);
            player.hurtMarked = true;
            // Blade trail: a ring in the rotation plane (facing
            // the rush direction) around the body, so the spin
            // reads as a glowing wheel while diving.
            Vec3 center = player.position().add(0.0, 0.9, 0.0);
            for (int i = 0; i < 10; i++) {
                double angle = Math.PI * 2 * i / 10
                        + elapsed * 0.9;
                Vec3 pos = center
                        .add(dir.scale(Math.cos(angle) * 1.15))
                        .add(0.0, Math.sin(angle) * 1.15, 0.0);
                player.serverLevel().sendParticles(
                        ParticleTypes.END_ROD, pos.x, pos.y, pos.z,
                        1, 0.0, 0.0, 0.0, 0.0);
            }
            Vec3 tip = center.add(dir.scale(1.2));
            player.serverLevel().sendParticles(
                    ParticleTypes.CRIT, tip.x, tip.y, tip.z,
                    2, 0.15, 0.15, 0.15, 0.0);
        }
    }

    // ---- combos (マザーズロザリオ / シルヴァリー形態スキル) ----

    private static boolean startCombo(ServerPlayer player, int now, int cooldownTicks,
                                      String name, int hits, float damagePerHit,
                                      int interval) {
        return startCombo(player, now, cooldownTicks, name, hits,
                damagePerHit, interval, ComboStyle.GENERIC);
    }

    private static boolean startCombo(ServerPlayer player, int now, int cooldownTicks,
                                      String name, int hits, float damagePerHit,
                                      int interval, ComboStyle style) {
        if (!player.isCreative() && now < SWORD_SKILL_COOLDOWN_END
                .getOrDefault(player.getUUID(), 0)) {
            message(player, "クールダウン中（あと" + remainSec(
                    SWORD_SKILL_COOLDOWN_END.get(player.getUUID()), now) + "秒）");
            return false;
        }
        LivingEntity target = lungeTarget(player);
        SWORD_SKILL_COOLDOWN_END.put(player.getUUID(), now + cooldownTicks);
        message(player, name);
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.4F);
        // fix137: blade glow for the whole combo sequence.
        // fix325: マザーズロザリオ runs ~74 ticks with its charge /
        // sidestep / leap beats, longer than hits*interval suggests.
        // fix389/fix392: +24 for the rotation beats, which only
        // upper-tier combos (UPPER_SKILL_MIN_HITS+) get.
        skillGlow(player, style == ComboStyle.MOTHERS_ROSARIO ? 90
                : 6 + hits * interval + 8
                        + (hits >= UPPER_SKILL_MIN_HITS ? 24 : 0), 1);
        if (target == null) {
            // fix150: no-target whiff also plays hit-by-hit (was: all
            // FX at once), so the motion reads at the slower tempo.
            dash(player, style == ComboStyle.MOTHERS_ROSARIO ? 0.7 : 1.2,
                    0.2);
            COMBOS.put(player.getUUID(), new Combo(null,
                    player.serverLevel(), player.getMainHandItem().getItem(),
                    hits, damagePerHit, now + 6, interval, style));
            return true;
        }
        faceTarget(player, target);
        if (style == ComboStyle.MOTHERS_ROSARIO) {
            // fix325: approach scaled to the gap, stopping at thrust
            // range (~2.2 m) instead of a fixed dash that flew past
            // a close target before hit 1 even landed.
            Vec3 to = target.position().subtract(player.position());
            Vec3 flatTo = new Vec3(to.x, 0, to.z);
            double dist = flatTo.length();
            if (dist > 2.4) {
                double speed = Math.min(1.05, (dist - 2.2) * 0.42);
                Vec3 v = flatTo.normalize().scale(speed);
                player.setDeltaMovement(v.x, 0.12, v.z);
                player.hurtMarked = true;
                player.fallDistance = 0.0F;
            }
        } else {
            dash(player, 1.4, 0.25);
        }
        COMBOS.put(player.getUUID(), new Combo(target.getUUID(),
                player.serverLevel(), player.getMainHandItem().getItem(),
                hits, damagePerHit, now + 6, interval, style));
        return true;
    }

    private static void tickCombos(net.minecraft.server.MinecraftServer server, int now) {
        for (UUID id : new ArrayList<>(COMBOS.keySet())) {
            Combo combo = COMBOS.get(id);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            Entity e = combo.targetId == null ? null
                    : combo.level.getEntity(combo.targetId);
            LivingEntity target = e instanceof LivingEntity living
                    && living.isAlive() ? living : null;
            if (player == null || !player.isAlive()
                    || !player.getMainHandItem().is(combo.held)) {
                COMBOS.remove(id);
                continue;
            }
            if (combo.targetId != null && target == null) {
                // Target died mid-combo: the skill is over, so the
                // fix235 心意 finisher still follows (it may catch
                // other enemies in its arc).
                COMBOS.remove(id);
                scheduleIncarnationFinisher(player, null);
                continue;
            }
            // fix389: airborne rotation between hits (generic /
            // ランベント combos): arc movement + orbiting trails,
            // next hit lands as the turn completes.
            if (combo.spinEndTick > now) {
                tickComboSpin(player, target, combo, now);
                continue;
            }
            if (now < combo.nextTick) {
                // fix298: マザーズロザリオ waiting beats -- light
                // gathers during the charge before hit 4, and the
                // leap before hit 11 steers down onto the target.
                if (combo.style == ComboStyle.MOTHERS_ROSARIO) {
                    rosarioWaitTick(player, target, combo, now);
                }
                continue;
            }
            int hitIndex = combo.totalHits - combo.hitsLeft;
            combo.hitsLeft--;
            if (combo.style == ComboStyle.MOTHERS_ROSARIO) {
                // fix298: per-phase tempo (fast 3 / charge / big /
                // sidestep 6 / leap / final), not a flat interval.
                combo.nextTick = now + rosarioDelayAfter(hitIndex);
            } else {
                combo.nextTick = now + combo.interval;
                // fix150: brief pause before the final hit of longer
                // combos, so the finisher lands as its own beat.
                if (combo.totalHits >= 4 && combo.hitsLeft == 1) {
                    combo.nextTick += combo.interval / 2;
                }
            }
            // fix150: swing every hit (was particles only) so each
            // strike's motion is visible at the slower tempo.
            player.swing(InteractionHand.MAIN_HAND, true);
            if (target == null) {
                // Whiff sequence in front of the player.
                if (combo.style == ComboStyle.LAMBENT_STAR_SPLASH) {
                    lambentStarSplashFx(player, null, hitIndex);
                    dedicatedComboOverlay(player, null, hitIndex, combo);
                } else if (combo.style == ComboStyle.MOTHERS_ROSARIO) {
                    mothersRosarioFx(player, null, hitIndex);
                    dedicatedComboOverlay(player, null, hitIndex, combo);
                } else {
                    // fix389: whiff hits also get the alternating
                    // slash arcs and sidestep footwork.
                    comboSlashArc(player, null, hitIndex,
                            combo.hitsLeft <= 0, combo.totalHits);
                    comboFootwork(player, null, hitIndex,
                            combo.hitsLeft <= 0);
                }
                if (combo.style == ComboStyle.MOTHERS_ROSARIO) {
                    // fix298: whiff still plays the full motion
                    // (sidestep / leap); the charged hit 4 and the
                    // leaping hit 11 carry cone damage.
                    rosarioMotion(player, null, hitIndex);
                    if (hitIndex == 3 || hitIndex == 10) {
                        skillConeDamage(player, 6.0, 0.8,
                                combo.damage
                                        * rosarioDamageMultiplier(hitIndex),
                                ParticleTypes.CRIT);
                    }
                } else if (hitIndex == 0) {
                    skillConeDamage(player, 6.0, 0.8, combo.damage * 2,
                            ParticleTypes.CRIT);
                }
                sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F,
                        combo.style == ComboStyle.MOTHERS_ROSARIO
                                ? rosarioPitch(hitIndex)
                                : 1.2F + hitIndex * 0.05F);
                // fix389: rotation beat before the next hit.
                maybeComboSpin(player, null, combo, hitIndex, now);
                if (combo.hitsLeft <= 0) {
                    COMBOS.remove(id);
                    // fix235: combo finished -- 心意 finisher follows.
                    scheduleIncarnationFinisher(player, combo.targetId);
                }
                continue;
            }
            Arts.mark(target,"combo");
            faceTarget(player, target);
            if (combo.style == ComboStyle.MOTHERS_ROSARIO) {
                // fix325: per-phase footwork instead of the generic
                // dash-back-in, which rammed the player into the
                // target between every thrust and erased the
                // sidestep. Small step-ins only when actually out
                // of thrust range; the charged hit 4 lunges to
                // just short of the target, not through it.
                Vec3 to = target.position().subtract(player.position());
                Vec3 flatTo = new Vec3(to.x, 0, to.z);
                double dist = flatTo.length();
                if (dist > 0.001) {
                    Vec3 dir = flatTo.normalize();
                    double speed;
                    if (hitIndex == 3) {
                        speed = Math.max(0.32,
                                Math.min(0.85, (dist - 1.5) * 0.55));
                    } else if (hitIndex == 10) {
                        speed = 0.0; // dive handled in rosarioMotion
                    } else if (dist > 3.0) {
                        speed = 0.38;
                    } else if (dist > 2.4) {
                        speed = 0.20;
                    } else {
                        speed = 0.08; // weight behind each thrust
                    }
                    if (speed > 0.0) {
                        player.setDeltaMovement(dir.x * speed,
                                Math.max(player.getDeltaMovement().y, 0.02),
                                dir.z * speed);
                        player.hurtMarked = true;
                    }
                }
            } else {
                // fix389: Starburst-style footwork -- orbit the
                // target with alternating sidesteps, stepping in
                // when out of range, instead of standing still.
                comboFootwork(player, target, hitIndex,
                        combo.hitsLeft <= 0);
            }
            target.invulnerableTime = 0;
            damage(player, target, combo.damage
                    * (combo.style == ComboStyle.MOTHERS_ROSARIO
                            ? rosarioDamageMultiplier(hitIndex) : 1.0F));
            if (combo.style == ComboStyle.MOTHERS_ROSARIO) {
                rosarioMotion(player, target, hitIndex);
            }
            if (combo.style == ComboStyle.LAMBENT_STAR_SPLASH) {
                lambentStarSplashFx(player, target, hitIndex);
                dedicatedComboOverlay(player, target, hitIndex, combo);
            } else if (combo.style == ComboStyle.MOTHERS_ROSARIO) {
                mothersRosarioFx(player, target, hitIndex);
                dedicatedComboOverlay(player, target, hitIndex, combo);
            } else {
                // fix389: alternating diagonal slash arc per hit,
                // crossed double arc + launch on the final hit.
                comboSlashArc(player, target, hitIndex,
                        combo.hitsLeft <= 0, combo.totalHits);
                if (combo.hitsLeft <= 0 && target.isAlive()) {
                    knockback(target, player.position(),
                            isBoss(target) ? 0.2 : 0.55);
                    sound(player, SoundEvents.PLAYER_ATTACK_CRIT,
                            0.9F, 1.25F);
                }
            }
            sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F,
                    combo.style == ComboStyle.LAMBENT_STAR_SPLASH
                            ? 1.5F + hitIndex * 0.07F
                            : combo.style == ComboStyle.MOTHERS_ROSARIO
                                    ? rosarioPitch(hitIndex)
                                    : 1.2F + (combo.hitsLeft % 5) * 0.1F);
            // fix389: rotation beat before the next hit.
            maybeComboSpin(player, target, combo, hitIndex, now);
            if (combo.hitsLeft <= 0) {
                COMBOS.remove(id);
                // fix235: combo finished -- 心意 finisher follows.
                scheduleIncarnationFinisher(player, combo.targetId);
            }
        }
    }

    /** fix389/fix392: which rotation beat follows this hit.
     *  Rotation is upper-tier only: combos under
     *  UPPER_SKILL_MIN_HITS hits (バーチカル・アーク 2,
     *  シャープネイル 3, バーチカル・スクエア 4, ニュートロン
     *  5, ラピッドバイト 5, ...) stay grounded with footwork +
     *  slash arcs. Upper-tier combos mirror スターバースト:
     *  flip into hit 3 and horizontal-turn at the halfway hit.
     *  マザーズロザリオ keeps its own dedicated sequence. */
    private static void maybeComboSpin(ServerPlayer player,
                                       LivingEntity target, Combo combo,
                                       int hitIndex, int now) {
        if (combo.style == ComboStyle.MOTHERS_ROSARIO
                || combo.hitsLeft <= 0
                || combo.totalHits < UPPER_SKILL_MIN_HITS) {
            return;
        }
        boolean vertical;
        if (hitIndex == 1) {
            vertical = true;                // flip into hit 3
        } else if (hitIndex == combo.totalHits / 2 - 1) {
            vertical = false;               // turn at halfway
        } else {
            return;
        }
        combo.spinStartTick = now + 1;
        combo.spinEndTick = combo.spinStartTick + 10;
        combo.spinVertical = vertical;
        combo.nextTick = combo.spinEndTick;
        Vec3 back = target != null
                ? player.position().subtract(target.position())
                : player.getLookAngle().scale(-1.0);
        Vec3 horizontal = new Vec3(back.x, 0, back.z);
        if (horizontal.lengthSqr() > 0.001) {
            horizontal = horizontal.normalize().scale(0.26);
        }
        player.setDeltaMovement(horizontal.x, 0.60, horizontal.z);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        skillGlow(player, 40, 1);
        ModNetwork.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new ModNetwork.StarburstSpinPacket(player.getId(), 10,
                        vertical));
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F,
                vertical ? 1.1F : 0.8F);
    }

    /** fix389: one tick of the combo rotation -- same arc as the
     *  スターバースト spin (rise, turn client-rendered, drop back
     *  in), orbiting blade trails in the turn plane. */
    private static void tickComboSpin(ServerPlayer player,
                                      LivingEntity target, Combo combo,
                                      int now) {
        double progress = Math.max(0.0, Math.min(1.0,
                (now - combo.spinStartTick) / 10.0));
        player.fallDistance = 0.0F;
        if (target != null) {
            target.setDeltaMovement(Vec3.ZERO);
            target.hurtMarked = true;
        }
        Vec3 horizontal = Vec3.ZERO;
        if (target != null) {
            Vec3 away = player.position().subtract(target.position());
            Vec3 flat = new Vec3(away.x, 0, away.z);
            Vec3 desired = flat.lengthSqr() > 0.001
                    ? target.position().add(flat.normalize().scale(2.3))
                    : player.position();
            Vec3 toDesired = desired.subtract(player.position());
            horizontal = new Vec3(toDesired.x, 0, toDesired.z).scale(0.22);
        }
        double vertical = (combo.spinVertical ? 0.42 : 0.38)
                * Math.cos(Math.PI * progress);
        player.setDeltaMovement(horizontal.x, vertical, horizontal.z);
        player.hurtMarked = true;
        double angle = progress * Math.PI * 2.0;
        Vec3 facing = target != null
                ? target.position().subtract(player.position())
                : player.getLookAngle();
        Vec3 flatFacing = new Vec3(facing.x, 0, facing.z);
        if (flatFacing.lengthSqr() > 0.001) {
            flatFacing = flatFacing.normalize();
        }
        Vec3 side = new Vec3(-flatFacing.z, 0, flatFacing.x);
        for (int i = 0; i < 2; i++) {
            double a = angle + i * Math.PI;
            Vec3 pos;
            if (combo.spinVertical) {
                pos = player.position()
                        .add(flatFacing.scale(Math.cos(a) * 1.15))
                        .add(0, 1.0 + Math.sin(a) * 1.15, 0);
            } else {
                pos = player.position()
                        .add(flatFacing.scale(Math.cos(a) * 1.25))
                        .add(side.scale(Math.sin(a) * 1.25))
                        .add(0, 1.15, 0);
            }
            combo.level.sendParticles(ParticleTypes.END_ROD,
                    pos.x, pos.y, pos.z, 2, 0.03, 0.03, 0.03, 0.01);
            combo.level.sendParticles(SlashFx.SKILL,
                    pos.x, pos.y, pos.z, 1, 0.03, 0.03, 0.03, 0.01);
        }
    }

    /** fix389: per-hit footwork -- alternating sidesteps that
     *  orbit the target at strike range (final hit steps straight
     *  in), or alternating side dashes on a whiff. */
    private static void comboFootwork(ServerPlayer player,
                                      LivingEntity target, int hitIndex,
                                      boolean finalHit) {
        Vec3 dir = target != null
                ? target.position().subtract(player.position())
                : player.getLookAngle();
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        if (flat.lengthSqr() < 0.001) {
            flat = new Vec3(0, 0, 1);
        }
        double dist = flat.length();
        flat = flat.normalize();
        Vec3 side = new Vec3(-flat.z, 0, flat.x);
        double sideSign = hitIndex % 2 == 0 ? 1.0 : -1.0;
        Vec3 v;
        if (target == null) {
            v = flat.scale(0.42).add(side.scale(sideSign * 0.30));
        } else if (dist > 6.0) {
            v = flat.scale(1.15);
        } else if (finalHit) {
            v = flat.scale(Math.max(0.30, Math.min(0.75,
                    (dist - 1.6) * 0.5)));
        } else {
            double inward = dist > 3.0 ? 0.42 : dist > 2.3 ? 0.18 : 0.02;
            v = flat.scale(inward).add(side.scale(sideSign * 0.38));
        }
        player.setDeltaMovement(v.x,
                Math.max(player.getDeltaMovement().y, finalHit ? 0.16 : 0.06),
                v.z);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
    }

    /** fix116: multi-hit sword skill (バーチカル・アーク 2連撃 /
     *  シャープネイル 3連撃 / バーチカル・スクエア 4連撃) reusing the
     *  マザーズロザリオ combo ticker. Name is shown as-is. */
    static boolean multiHitCombo(ServerPlayer player, int now,
                                 int cooldownTicks, String name, int hits,
                                 float damagePerHit, int interval) {
        return startCombo(player, now, cooldownTicks, name, hits,
                damagePerHit, interval);
    }

    private static void mothersRosario(ServerPlayer player, int now) {
        if (startCombo(player, now, 30 * 20, "マザーズロザリオ", 11, 4.0F, 5,
                ComboStyle.MOTHERS_ROSARIO)) {
            effect(player, MobEffects.MOVEMENT_SPEED, 30 * 20, 1);
            effect(player, MobEffects.DAMAGE_BOOST, 30 * 20, 1);
            effect(player, MobEffects.REGENERATION, 30 * 20, 1);
        }
    }

    /** fix89: マクアフィテル専用 マザーズロザリオ (11連撃, no buffs;
     *  the buffed version stays ラディアント・ライト only). */
    private static void macuahuitlRosario(ServerPlayer player, int now) {
        startCombo(player, now, 20 * 20, "マザーズロザリオ", 11, 4.0F, 5,
                ComboStyle.MOTHERS_ROSARIO);
    }

    /** fix325: セット／アイテム割当の《マザーズ・ロザリオ》も専用
     *  演出で実行する。以前は SwordSkill.execute の汎用MULTIに
     *  落ちて、ただの等間隔11連撃になっていた（高速3突き・溜め・
     *  横ステップ・跳躍が全部なかった）。バフなし、CDは技定義通り。 */
    static boolean mothersRosarioSet(ServerPlayer player, int now,
                                     int cooldownTicks) {
        return startCombo(player, now, cooldownTicks,
                "ソードスキル「マザーズ・ロザリオ」", 11, 4.0F, 5,
                ComboStyle.MOTHERS_ROSARIO);
    }

    private static final DustParticleOptions ROSARIO_PURPLE =
            new DustParticleOptions(new Vector3f(0.62F, 0.25F, 0.95F), 1.2F);
    private static final DustParticleOptions ROSARIO_CORE =
            new DustParticleOptions(new Vector3f(0.92F, 0.78F, 1.0F), 0.9F);
    // fix403: ラディアント・ライトで撃つ時だけ淡いピンクの
    // 突き線＋白い芯（白いオーラ）。マクアフィテル／セット技は
    // 従来の紫のまま。
    private static final DustParticleOptions RADIANT_PINK =
            new DustParticleOptions(new Vector3f(1.0F, 0.73F, 0.85F), 1.2F);
    private static final DustParticleOptions RADIANT_WHITE =
            new DustParticleOptions(new Vector3f(1.0F, 0.98F, 0.99F), 0.9F);

    private static boolean radiantHeld(ServerPlayer player) {
        return player.getMainHandItem()
                .is(ModItems.RADIANT_LIGHT.get());
    }

    private static DustParticleOptions rosarioLine(ServerPlayer player) {
        return radiantHeld(player) ? RADIANT_PINK : ROSARIO_PURPLE;
    }

    private static DustParticleOptions rosarioCore(ServerPlayer player) {
        return radiantHeld(player) ? RADIANT_WHITE : ROSARIO_CORE;
    }

    /** fix298: マザーズ・ロザリオ reworked to the user's sequence
     *  (still 11 hits, shared by マクアフィテル and
     *  ラディアント・ライト):
     *  hits 1-3  high-speed thrusts; while they run, an incoming
     *            attack from the opponent is parried instead
     *            (tryRosarioParry in onLivingHurt)
     *  hit 4     charged-up big thrust (14-tick charge with light
     *            gathering, then a lunging heavy thrust)
     *  hits 5-10 sidestep, then six thrusts sweeping across
     *  hit 11    leap up and one big diving thrust
     *  Per-hit damage multipliers keep the old total (11 x 4.0):
     *  3x2.5 + 7.0 + 6x3.0 + 11.5 = 44. */
    private static float rosarioDamageMultiplier(int hitIndex) {
        if (hitIndex < 3) {
            return 0.625F;
        }
        if (hitIndex == 3) {
            return 1.75F;
        }
        if (hitIndex < 10) {
            return 0.75F;
        }
        return 2.875F;
    }

    /** fix298/fix325: ticks from this hit to the next, per phase.
     *  fix325 stretched the beats that were too fast to read in
     *  game: opening thrusts 3->4 ticks (still high-speed, but
     *  each swing registers), charge 14->16, sidestep 6->8 so
     *  the step lands and settles before the six thrusts, and
     *  leap 10->16 so the jump actually rises before the dive
     *  (the old wait-tick steering cancelled the leap at once). */
    private static int rosarioDelayAfter(int hitIndex) {
        if (hitIndex < 2) {
            return 4;   // high-speed opening thrusts
        }
        if (hitIndex == 2) {
            return 16;  // charge before the big thrust
        }
        if (hitIndex == 3) {
            return 8;   // sidestep beat
        }
        if (hitIndex < 9) {
            return 4;   // six thrusts after the sidestep
        }
        if (hitIndex == 9) {
            return 16;  // leap up, then dive for the final thrust
        }
        return 5;
    }

    private static float rosarioPitch(int hitIndex) {
        if (hitIndex < 3) {
            return 1.7F + hitIndex * 0.1F;
        }
        if (hitIndex == 3) {
            return 0.9F;
        }
        if (hitIndex < 10) {
            return 1.4F + (hitIndex - 4) * 0.06F;
        }
        return 2.0F;
    }

    /** fix298: body motion per phase -- charge stance after hit 3,
     *  sidestep after hit 4, leap after hit 10, dive on hit 11.
     *  target may be null (whiff: motion follows the look angle). */
    private static void rosarioMotion(ServerPlayer player,
                                      LivingEntity target, int hitIndex) {
        Vec3 dir = target != null
                ? target.position().subtract(player.position())
                : player.getLookAngle();
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        if (flat.lengthSqr() < 0.001) {
            flat = new Vec3(0, 0, 1);
        }
        flat = flat.normalize();
        // side points to the player's right.
        Vec3 side = new Vec3(-flat.z, 0, flat.x);
        switch (hitIndex) {
            case 2 -> {
                // Plant the feet and charge the big thrust.
                player.setDeltaMovement(
                        player.getDeltaMovement().scale(0.2));
                player.hurtMarked = true;
                sound(player, SoundEvents.BEACON_AMBIENT, 0.7F, 1.6F);
            }
            case 3 -> {
                if (target != null && target.isAlive()) {
                    // fix325: gentler knockback -- at 0.5 the target
                    // was launched away and the six thrusts became
                    // a chase instead of a sidestep sequence.
                    knockback(target, player.position(), 0.28);
                }
                // Sidestep to the right, circling the target.
                // fix325: 0.9 flew ~4 m sideways; 0.62 with a
                // slight step back lands at a clear side angle
                // still inside thrust range.
                Vec3 v = side.scale(0.62).add(flat.scale(-0.06));
                player.setDeltaMovement(v.x, 0.12, v.z);
                player.hurtMarked = true;
                player.fallDistance = 0.0F;
            }
            case 9 -> {
                // Leap up for the final thrust.
                Vec3 v = flat.scale(0.18);
                player.setDeltaMovement(v.x, 0.74, v.z);
                player.hurtMarked = true;
                player.fallDistance = 0.0F;
            }
            case 10 -> {
                if (target != null && target.isAlive()) {
                    knockback(target, player.position(), 0.55);
                    sound(player, SoundEvents.PLAYER_ATTACK_CRIT,
                            1.0F, 1.4F);
                }
                // Dive through the target.
                Vec3 v = flat.scale(0.45);
                player.setDeltaMovement(v.x, -0.30, v.z);
                player.hurtMarked = true;
                player.fallDistance = 0.0F;
            }
            default -> {
            }
        }
    }

    /** fix298/fix325: waiting beats between マザーズロザリオ hits.
     *  hitsLeft == 8: charging hit 4 (light gathers to the blade,
     *  feet planted). hitsLeft == 7: sidestep settling.
     *  hitsLeft == 1: airborne before hit 11 -- fix325 splits it
     *  into a rising half (vertical velocity untouched, only
     *  horizontal steering) and a diving half, because the old
     *  code steered down from the first tick and the leap never
     *  visibly happened. */
    private static void rosarioWaitTick(ServerPlayer player,
                                        LivingEntity target, Combo combo,
                                        int now) {
        player.fallDistance = 0.0F;
        if (combo.hitsLeft == 8) {
            // Feet planted for the charge: no drifting or walking
            // through the windup (vertical motion left alone).
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(0.0, v.y, 0.0);
            player.hurtMarked = true;
            Vec3 center = player.position().add(0, 1.35, 0)
                    .add(player.getLookAngle().scale(0.6));
            double angle = now * 0.9;
            for (int i = 0; i < 2; i++) {
                double a = angle + i * Math.PI;
                combo.level.sendParticles(rosarioCore(player),
                        center.x + Math.cos(a) * 0.55,
                        center.y + Math.sin(a * 1.7) * 0.3,
                        center.z + Math.sin(a) * 0.55,
                        1, 0.01, 0.01, 0.01, 0.0);
            }
            if (now % 4 == 0) {
                sound(player, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.35F,
                        1.2F + (16 - (combo.nextTick - now)) * 0.05F);
            }
        } else if (combo.hitsLeft == 7) {
            // Sidestep settling: bleed off the sideways velocity
            // so the six thrusts start from a planted side angle
            // instead of sliding past the target.
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x * 0.82, v.y, v.z * 0.82);
            player.hurtMarked = true;
        } else if (combo.hitsLeft == 1) {
            int remain = combo.nextTick - now;
            if (remain > 7) {
                // Rising half of the leap: keep the upward
                // velocity, only drift horizontally toward the
                // target so the dive starts above it.
                if (target != null) {
                    Vec3 to = target.position()
                            .subtract(player.position());
                    Vec3 flatTo = new Vec3(to.x, 0, to.z);
                    if (flatTo.length() > 1.6) {
                        Vec3 dir = flatTo.normalize().scale(0.22);
                        player.setDeltaMovement(dir.x,
                                player.getDeltaMovement().y, dir.z);
                        player.hurtMarked = true;
                    }
                }
            } else if (target != null) {
                // Diving half: steer down onto the target so the
                // final thrust connects from above.
                Vec3 to = target.position()
                        .add(0, target.getBbHeight() * 0.55, 0)
                        .subtract(player.position().add(0, 1.0, 0));
                if (to.lengthSqr() > 0.001) {
                    Vec3 v = to.normalize().scale(0.62);
                    player.setDeltaMovement(v.x,
                            Math.min(-0.32, v.y), v.z);
                    player.hurtMarked = true;
                }
            }
        }
    }

    /** fix298: during the opening three thrusts of
     *  マザーズロザリオ, an incoming attack is parried (はじく)
     *  instead of landing: damage negated, sparks, the attacker
     *  is knocked back a step. Melee and projectile hits from a
     *  hostile attacker count; void / /kill still apply. The
     *  charge phase (hit 4) is not covered -- charging is the
     *  vulnerable beat. */
    private static boolean tryRosarioParry(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || event.getAmount() <= 0
                || event.getSource()
                        .is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        Combo combo = COMBOS.get(player.getUUID());
        if (combo == null
                || combo.style != ComboStyle.MOTHERS_ROSARIO
                || combo.hitsLeft <= 8) {
            return false; // opening 3 thrusts only (hitsLeft 11..9)
        }
        Entity attacker = event.getSource().getEntity();
        if (!(attacker instanceof LivingEntity living)
                || living == player || !isHostile(living)) {
            return false;
        }
        event.setCanceled(true);
        player.swing(InteractionHand.MAIN_HAND, true);
        Vec3 at = player.position().add(0, 1.3, 0)
                .add(player.getLookAngle().scale(0.7));
        player.serverLevel().sendParticles(ParticleTypes.CRIT,
                at.x, at.y, at.z, 12, 0.25, 0.25, 0.25, 0.12);
        player.serverLevel().sendParticles(rosarioCore(player),
                at.x, at.y, at.z, 8, 0.2, 0.2, 0.2, 0.05);
        knockback(living, player.position(), 0.45);
        sound(player, SoundEvents.SHIELD_BLOCK, 0.9F, 1.5F);
        return true;
    }

    /** fix298: per-hit presentation for マザーズ・ロザリオ,
     *  shared by マクアフィテル and ラディアント・ライト, matching
     *  the reworked sequence: hits 1-3 thin fast thrust lines,
     *  hit 4 a thick charged thrust with a burst, hits 5-10
     *  thrusts sweeping across the target after the sidestep,
     *  hit 11 a diving thrust from above with a cross burst.
     *  target may be null (no-target whiff), in which case the
     *  sequence plays out in front of the player. */
    private static void mothersRosarioFx(ServerPlayer player,
                                         LivingEntity target,
                                         int hitIndex) {
        ServerLevel level = player.serverLevel();
        Vec3 dir = player.getLookAngle();
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        if (flat.lengthSqr() < 0.001) {
            flat = new Vec3(0, 0, 1);
        }
        flat = flat.normalize();
        // side points to the player's right.
        Vec3 side = new Vec3(-flat.z, 0, flat.x);
        Vec3 center = target != null
                ? target.position()
                : player.position().add(flat.scale(2.4));
        double height = target != null
                ? Math.max(0.6, target.getBbHeight() * 0.55) : 1.0;
        // Impact offset on the target plane, per phase.
        double offsetX;
        double offsetY;
        if (hitIndex < 3) {
            // Fast opening thrusts: small triangle.
            offsetX = (hitIndex - 1) * 0.35;
            offsetY = hitIndex == 1 ? -0.3 : 0.35;
        } else if (hitIndex == 3) {
            offsetX = 0.0;
            offsetY = 0.1;
        } else if (hitIndex < 10) {
            // Six thrusts sweeping left to right.
            offsetX = -0.6 + (hitIndex - 4) * 0.24;
            offsetY = 0.45 - Math.abs(hitIndex - 6.5) * 0.18;
        } else {
            offsetX = 0.0;
            offsetY = 0.0;
        }
        Vec3 to = center.add(side.scale(offsetX)).add(0, height + offsetY, 0);
        Vec3 from = player.position().add(0, 1.35, 0)
                .add(side.scale(offsetX * 0.4));
        if (hitIndex == 10) {
            // Diving thrust: the line comes from above.
            from = player.position().add(0, 2.1, 0);
        }
        int steps = hitIndex == 3 || hitIndex == 10 ? 14 : 10;
        for (int i = 0; i <= steps; i++) {
            Vec3 pos = from.lerp(to, i / (double) steps);
            level.sendParticles(rosarioLine(player),
                    pos.x, pos.y, pos.z, 1, 0.02, 0.02, 0.02, 0.0);
            if (i % 2 == 0) {
                level.sendParticles(rosarioCore(player),
                        pos.x, pos.y, pos.z, 1, 0.01, 0.01, 0.01, 0.0);
            }
            if (hitIndex == 3) {
                // Charged thrust reads thick: parallel core lines.
                Vec3 up = pos.add(0, 0.09, 0);
                Vec3 down = pos.add(0, -0.09, 0);
                level.sendParticles(rosarioCore(player),
                        up.x, up.y, up.z, 1, 0.01, 0.01, 0.01, 0.0);
                level.sendParticles(rosarioCore(player),
                        down.x, down.y, down.z, 1, 0.01, 0.01, 0.01, 0.0);
            }
        }
        if (hitIndex < 3) {
            level.sendParticles(ParticleTypes.CRIT,
                    to.x, to.y, to.z, 3, 0.08, 0.08, 0.08, 0.02);
        } else if (hitIndex == 3) {
            level.sendParticles(ParticleTypes.END_ROD,
                    to.x, to.y, to.z, 18, 0.2, 0.2, 0.2, 0.04);
            level.sendParticles(ParticleTypes.CRIT,
                    to.x, to.y, to.z, 12, 0.15, 0.15, 0.15, 0.03);
            sound(player, SoundEvents.PLAYER_ATTACK_CRIT, 0.9F, 1.1F);
        } else if (hitIndex < 10) {
            // Short horizontal streak, following the sweep.
            for (int i = -2; i <= 2; i++) {
                Vec3 pos = to.add(side.scale(i * 0.11));
                level.sendParticles(ParticleTypes.END_ROD,
                        pos.x, pos.y, pos.z, 1, 0.01, 0.01, 0.01, 0.0);
            }
            level.sendParticles(ParticleTypes.CRIT,
                    to.x, to.y, to.z, 4, 0.10, 0.10, 0.10, 0.02);
        } else {
            // Final diving thrust: full cross burst.
            for (int i = -6; i <= 6; i++) {
                Vec3 downRight = to.add(side.scale(i * 0.10))
                        .add(0, -i * 0.13, 0);
                Vec3 downLeft = to.add(side.scale(-i * 0.10))
                        .add(0, -i * 0.13, 0);
                level.sendParticles(rosarioCore(player),
                        downRight.x, downRight.y, downRight.z,
                        1, 0.01, 0.01, 0.01, 0.0);
                level.sendParticles(rosarioCore(player),
                        downLeft.x, downLeft.y, downLeft.z,
                        1, 0.01, 0.01, 0.01, 0.0);
            }
            level.sendParticles(ParticleTypes.END_ROD,
                    to.x, to.y, to.z, 24, 0.25, 0.25, 0.25, 0.05);
            level.sendParticles(ParticleTypes.CRIT,
                    to.x, to.y, to.z, 16, 0.20, 0.20, 0.20, 0.04);
            sound(player, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 1.6F);
        }
    }

    /** fix120: ランベントライト専用ソードスキル スター・スプラッシュ.
     *  8連撃: 中段3連突き -> 下段切り払いを左右に往復 (2撃) ->
     *  斜め斬り上げ -> 上段2連突き. Damage/cooldown placeholder
     *  (8 x 5.0, CD 12 s), distinct from シルヴァリー rapier form's
     *  same-named skill (8 x 4.5, CD 10 s, plain presentation). */
    private static void lambentStarSplash(ServerPlayer player, int now) {
        startCombo(player, now, 12 * 20,
                "ソードスキル「スター・スプラッシュ」", 8, 5.0F, 3,
                ComboStyle.LAMBENT_STAR_SPLASH);
    }

    /** Per-hit presentation for ランベントライト スター・スプラッシュ,
     *  so the sequence reads hit by hit: thrusts are straight mint
     *  lines into the target (中段 hits 1-3, 上段 hits 7-8), hits 4-5
     *  are low horizontal sweeps alternating direction, hit 6 is a
     *  diagonal rising slash. target may be null (no-target whiff),
     *  in which case the sequence plays out in front of the player. */
    private static void lambentStarSplashFx(ServerPlayer player,
                                            LivingEntity target,
                                            int hitIndex) {
        ServerLevel level = player.serverLevel();
        Vec3 dir = player.getLookAngle();
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        if (flat.lengthSqr() < 0.001) {
            flat = new Vec3(0, 0, 1);
        }
        flat = flat.normalize();
        Vec3 side = new Vec3(-flat.z, 0, flat.x);
        Vec3 center = target != null
                ? target.position()
                : player.position().add(flat.scale(2.4));
        double height = target != null
                ? Math.max(0.6, target.getBbHeight() * 0.55) : 1.0;
        switch (hitIndex) {
            case 0, 1, 2, 6, 7 -> {
                // 突き: 中段 (1-3) then 上段 (7-8), slight side offsets
                // so consecutive thrusts do not draw the same line.
                double y = hitIndex < 3 ? height : height + 0.55;
                double offset = (hitIndex % 3 - 1) * 0.22;
                Vec3 from = player.position().add(0, 1.35, 0)
                        .add(side.scale(offset));
                Vec3 to = center.add(side.scale(offset)).add(0, y, 0);
                SlashFx.thrust(level, from, to, 0.05);
            }
            case 3, 4 -> {
                // 下段切り払い往復: low horizontal arc, direction
                // alternates (hit 4 left-to-right, hit 5 right-to-left).
                double y = Math.max(0.3, height - 0.55);
                int sign = hitIndex == 3 ? 1 : -1;
                for (int i = 0; i <= 10; i++) {
                    double f = i / 10.0;
                    Vec3 pos = center.add(flat.scale(0.35))
                            .add(side.scale(sign * (f - 0.5) * 1.7))
                            .add(0, y + Math.sin(f * Math.PI) * 0.12, 0);
                    level.sendParticles(ParticleTypes.SWEEP_ATTACK,
                            pos.x, pos.y, pos.z, 1, 0.03, 0.03, 0.03, 0.0);
                    level.sendParticles(ParticleTypes.END_ROD,
                            pos.x, pos.y, pos.z, 1, 0.02, 0.02, 0.02, 0.0);
                }
            }
            case 5 -> {
                // 斜め斬り上げ: diagonal rising slash across the target.
                for (int i = 0; i <= 10; i++) {
                    double f = i / 10.0;
                    Vec3 pos = center.add(flat.scale(0.35))
                            .add(side.scale((f - 0.5) * 1.5))
                            .add(0, 0.3 + f * (height + 0.7), 0);
                    level.sendParticles(ParticleTypes.CRIT,
                            pos.x, pos.y, pos.z, 2, 0.03, 0.03, 0.03, 0.0);
                    level.sendParticles(ParticleTypes.END_ROD,
                            pos.x, pos.y, pos.z, 1, 0.02, 0.02, 0.02, 0.0);
                }
            }
            default -> { }
        }
    }

    /** fix115: メイトチョッパー専用 ラピッドバイト (中級突進技):
     *  rush in and bite 5 times in quick succession; per-hit damage
     *  equals the blade's current attack (3 fresh -> 10 grown), so
     *  feeding it people makes the skill itself stronger. Black
     *  smoke marks the bites. Cooldown 8 s placeholder. */
    static boolean rapidBite(ServerPlayer player, int now) {
        int attack = MateChopperItem.attackOf(player.getMainHandItem());
        boolean started = startCombo(player, now, 8 * 20,
                "ソードスキル「ラピッドバイト」", 5, attack, 6);
        if (started) {
            ring(player, player.position(), 2.0, NIGHT_DEEP);
            sound(player, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.6F);
        }
        return started;
    }

    // ---- fix115: メイトチョッパー 黒いオーラ + 成長 ----

    /** Black aura while holding メイトチョッパー (either hand), from
     *  the start; denser as the blade grows. Server particles so
     *  other players see it too. */
    private static void tickMateChopperAura(
            net.minecraft.server.MinecraftServer server, int now) {
        if (now % 4 != 0) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ItemStack stack = player.getMainHandItem()
                    .is(ModSaopItems.MATE_CHOPPER.get())
                    ? player.getMainHandItem()
                    : player.getOffhandItem()
                            .is(ModSaopItems.MATE_CHOPPER.get())
                            ? player.getOffhandItem() : null;
            if (stack == null || !player.isAlive()) {
                continue;
            }
            int growth = MateChopperItem.growthOf(stack);
            int count = 3 + growth * 2;
            double spread = 0.35 + growth * 0.05;
            player.serverLevel().sendParticles(ParticleTypes.SMOKE,
                    player.getX(), player.getY() + 1.0, player.getZ(),
                    count, spread, 0.7, spread, 0.01);
            if (growth >= 4) {
                player.serverLevel().sendParticles(
                        ParticleTypes.LARGE_SMOKE,
                        player.getX(), player.getY() + 0.8, player.getZ(),
                        2, spread, 0.5, spread, 0.01);
            }
        }
    }

    /** Feed the blade: cutting a person (hit) or killing one grows
     *  メイトチョッパー toward attack 10. Feedback on attack-up. */
    private static void feedMateChopper(ServerPlayer attacker,
                                        LivingEntity victim, boolean kill) {
        ItemStack stack = attacker.getMainHandItem();
        if (!stack.is(ModSaopItems.MATE_CHOPPER.get())
                || !MateChopperItem.isHuman(victim)
                || victim == attacker) {
            return;
        }
        boolean leveled = MateChopperItem.addPoints(stack,
                kill ? MateChopperItem.KILL_POINTS
                        : MateChopperItem.HIT_POINTS, kill);
        if (leveled) {
            int attack = MateChopperItem.attackOf(stack);
            message(attacker, "メイトチョッパーが成長した（攻撃力 " + attack
                    + (attack >= MateChopperItem.MAX_ATTACK ? "・上限" : "")
                    + "）");
            attacker.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE,
                    attacker.getX(), attacker.getY() + 1.2, attacker.getZ(),
                    30, 0.5, 0.8, 0.5, 0.03);
            sound(attacker, SoundEvents.WITHER_AMBIENT, 0.7F, 0.7F);
            // Refresh the held model (blade size) on all clients.
            attacker.inventoryMenu.broadcastChanges();
        }
    }

    // ---- fix90: リベレイター 神聖剣 ----
    private static final int COUNTER_TICKS = 20 * 20; // 20 s stance
    private static boolean applyingCounter = false;

    /** fix240: counter attack motion length (shield bash, then
     *  sword slash). The player is invincible for the whole
     *  motion (see onLivingHurt). */
    private static final int COUNTER_MOTION_TICKS = 16;
    private static final int COUNTER_SWORD_TICK = 8;

    private static class CounterMotion {
        final ServerLevel level;
        final UUID targetId;
        final int startTick;
        final float damage; // total, split shield 35% / sword 65%
        boolean swordDone;

        CounterMotion(ServerLevel level, UUID targetId, int startTick,
                      float damage) {
            this.level = level;
            this.targetId = targetId;
            this.startTick = startTick;
            this.damage = damage;
        }
    }

    private static final Map<UUID, CounterMotion> COUNTER_MOTIONS =
            new HashMap<>();

    private static boolean hasLiberatorPair(ServerPlayer player) {
        return player.getMainHandItem().is(ModSaopItems.LIBERATOR_SWORD.get())
                && player.getOffhandItem().is(ModSaopItems.LIBERATOR_SHIELD.get());
    }

    /** 神聖剣: sword+shield equipped, guard held past the charge
     *  threshold (fix102; charge-release path kept as a fallback).
     *  20 s counter stance: hostile attacks are negated and the
     *  attacker is countered with sword and shield (fix240:
     *  shield bash, then sword slash, invincible during the
     *  motion; placeholder total max(6, 1.5x the negated hit),
     *  capped at 30) plus knockback. Cooldown 40 s.
     *  Unequipping either piece ends the stance. */
    private static void liberatorHolySword(ServerPlayer player, int now) {
        if (!hasLiberatorPair(player)) {
            message(player, "神聖剣はリベレイターの剣と盾を両方装備しないと使えない");
            return;
        }
        if (!player.isCreative() && now < SWORD_SKILL_COOLDOWN_END
                .getOrDefault(player.getUUID(), 0)) {
            message(player, "クールダウン中（あと" + remainSec(
                    SWORD_SKILL_COOLDOWN_END.get(player.getUUID()), now) + "秒）");
            return;
        }
        if (!player.isCreative()) {
            SWORD_SKILL_COOLDOWN_END.put(player.getUUID(), now + 40 * 20);
        }
        COUNTER_END.put(player.getUUID(), now + COUNTER_TICKS);
        // fix137: the holy sword glows for the whole counter stance.
        skillGlow(player, COUNTER_TICKS, 1);
        message(player, "ソードスキル「神聖剣」カウンター状態 20秒");
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.6F);
        player.serverLevel().sendParticles(ParticleTypes.END_ROD,
                player.getX(), player.getY() + 1.2, player.getZ(),
                40, 0.7, 0.9, 0.7, 0.03);
    }

    private static void tickLiberatorCounter(net.minecraft.server.MinecraftServer server,
            int now) {
        // fix240: counter motions tick even if the stance itself
        // just ended, so the sword slash and invincibility finish.
        tickCounterMotions(server, now);
        // fix102: plain right-hold now raises the shield (vanilla block),
        // so 神聖剣 activates after holding the guard for the charge
        // threshold instead of on charge release. Stance then runs its
        // 20 s even after the shield is lowered.
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (COUNTER_END.containsKey(player.getUUID())
                    || !hasLiberatorPair(player)
                    || !player.isUsingItem()
                    || !player.getUseItem().is(ModSaopItems.LIBERATOR_SHIELD.get())
                    || player.getUseItem().getUseDuration()
                            - player.getUseItemRemainingTicks() < CHARGE_MIN_TICKS
                    || (!player.isCreative() && now < SWORD_SKILL_COOLDOWN_END
                            .getOrDefault(player.getUUID(), 0))) {
                continue;
            }
            liberatorHolySword(player, now);
        }
        if (COUNTER_END.isEmpty()) {
            return;
        }
        for (UUID id : new ArrayList<>(COUNTER_END.keySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) {
                COUNTER_END.remove(id);
                continue;
            }
            if (!hasLiberatorPair(player)) {
                COUNTER_END.remove(id);
                message(player, "神聖剣 解除（剣か盾を持ち替えた）");
                continue;
            }
            if (now >= COUNTER_END.get(id)) {
                COUNTER_END.remove(id);
                message(player, "神聖剣 終了");
                // fix235: stance over -- 心意 finisher follows.
                scheduleIncarnationFinisher(player, null);
                continue;
            }
            if (now % 5 == 0) {
                player.serverLevel().sendParticles(ParticleTypes.END_ROD,
                        player.getX(), player.getY() + 1.2, player.getZ(),
                        3, 0.6, 0.8, 0.6, 0.01);
            }
        }
    }

    /** True when the hit was negated + countered. Only hostile-mob
     *  attacks (melee or projectile) are countered; fall/fire/lava
     *  and other players are unaffected. */
    private static boolean tryLiberatorCounter(LivingHurtEvent event) {
        if (applyingCounter || event.getAmount() <= 0
                || !(event.getEntity() instanceof ServerPlayer player)) {
            return false;
        }
        Integer end = COUNTER_END.get(player.getUUID());
        if (end == null || player.server.getTickCount() >= end
                || !hasLiberatorPair(player)) {
            return false;
        }
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker)
                || !isHostile(attacker) || !attacker.isAlive()
                || attacker.distanceToSqr(player) > 32.0 * 32.0) {
            return false;
        }
        event.setCanceled(true);
        // fix240: one counter motion at a time; hits landing during
        // the motion are already negated by its invincibility.
        if (!COUNTER_MOTIONS.containsKey(player.getUUID())) {
            doLiberatorCounter(player, attacker, event.getAmount(), true);
        }
        return true;
    }

    /** Fully blocked hits never reach LivingHurtEvent, so counter
     *  them from the shield-block event instead (Codex fix90). */
    @SubscribeEvent
    public static void onShieldBlock(ShieldBlockEvent event) {
        if (applyingCounter || event.getBlockedDamage() <= 0
                || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Integer end = COUNTER_END.get(player.getUUID());
        if (end == null || player.server.getTickCount() >= end
                || !hasLiberatorPair(player)
                || COUNTER_MOTIONS.containsKey(player.getUUID())
                || !player.getUseItem().is(ModSaopItems.LIBERATOR_SHIELD.get())) {
            return;
        }
        if (event.getDamageSource().getEntity() instanceof LivingEntity attacker
                && isHostile(attacker) && attacker.isAlive()
                && attacker.distanceToSqr(player) <= 32.0 * 32.0) {
            doLiberatorCounter(player, attacker, event.getBlockedDamage(), false);
        }
    }

    /** fix240: start the sword-and-shield counter motion. The
     *  shield bash lands immediately, the sword slash follows
     *  COUNTER_SWORD_TICK ticks later (tickCounterMotions), and
     *  the player is invincible until the motion ends. Total
     *  damage is unchanged from fix90 (shield 35% / sword 65%). */
    private static void doLiberatorCounter(ServerPlayer player,
            LivingEntity attacker, float negated, boolean wearShield) {
        float counter = Math.min(30.0F, Math.max(6.0F, negated * 1.5F));
        int now = player.server.getTickCount();
        COUNTER_MOTIONS.put(player.getUUID(), new CounterMotion(
                player.serverLevel(), attacker.getUUID(), now, counter));
        player.invulnerableTime = Math.max(player.invulnerableTime,
                COUNTER_MOTION_TICKS + 2);
        // Shield durability pays for the negated hit (vanilla-like);
        // a real block already wears it via vanilla, so skip then.
        if (wearShield) {
            player.getOffhandItem().hurtAndBreak(1, player,
                    p -> p.broadcastBreakEvent(InteractionHand.OFF_HAND));
        }
        // 盾: shield bash first, stepping in if the attacker is close.
        faceTarget(player, attacker);
        double distSqr = attacker.distanceToSqr(player);
        if (distSqr > 2.5 * 2.5 && distSqr <= 7.0 * 7.0) {
            dash(player, 0.55, 0.08);
        }
        player.swing(InteractionHand.OFF_HAND, true);
        ServerLevel level = player.serverLevel();
        level.sendParticles(ParticleTypes.CRIT,
                attacker.getX(), attacker.getY() + 1.0, attacker.getZ(),
                16, 0.4, 0.5, 0.4, 0.05);
        level.sendParticles(ParticleTypes.END_ROD,
                player.getX(), player.getY() + 1.2, player.getZ(),
                12, 0.5, 0.6, 0.5, 0.02);
        sound(player, SoundEvents.SHIELD_BLOCK, 1.0F, 0.8F);
        counterHit(player, attacker, counter * 0.35F, 0.7);
    }

    private static void tickCounterMotions(
            net.minecraft.server.MinecraftServer server, int now) {
        if (COUNTER_MOTIONS.isEmpty()) {
            return;
        }
        for (UUID id : new ArrayList<>(COUNTER_MOTIONS.keySet())) {
            CounterMotion motion = COUNTER_MOTIONS.get(id);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null || !player.isAlive()
                    || player.level() != motion.level) {
                COUNTER_MOTIONS.remove(id); // logout/death cancels
                continue;
            }
            // 無敵 for the whole motion, refreshed so knockback and
            // late hits cannot slip through between hurt events.
            player.invulnerableTime = Math.max(player.invulnerableTime, 4);
            if (!motion.swordDone
                    && now >= motion.startTick + COUNTER_SWORD_TICK) {
                motion.swordDone = true;
                // 剣: the sword slash that finishes the counter.
                player.swing(InteractionHand.MAIN_HAND, true);
                sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.8F);
                Entity e = motion.level.getEntity(motion.targetId);
                if (e instanceof LivingEntity attacker && attacker.isAlive()
                        && attacker.distanceToSqr(player) <= 36.0 * 36.0) {
                    faceTarget(player, attacker);
                    Vec3 look = player.getLookAngle();
                    Vec3 flat = new Vec3(look.x, 0, look.z);
                    if (flat.lengthSqr() < 0.001) {
                        flat = new Vec3(0, 0, 1);
                    }
                    flat = flat.normalize();
                    Vec3 side = new Vec3(-flat.z, 0, flat.x);
                    for (int i = 0; i <= 10; i++) {
                        double f = i / 10.0;
                        Vec3 pos = player.position()
                                .add(flat.scale(0.8 + f * 1.8))
                                .add(side.scale(-0.7 + f * 1.4))
                                .add(0, 1.9 - f * 1.1, 0);
                        motion.level.sendParticles(ParticleTypes.SWEEP_ATTACK,
                                pos.x, pos.y, pos.z, 1, 0.05, 0.05, 0.05, 0.0);
                        motion.level.sendParticles(ParticleTypes.END_ROD,
                                pos.x, pos.y, pos.z, 1, 0.05, 0.05, 0.05, 0.01);
                    }
                    counterHit(player, attacker, motion.damage * 0.65F, 0.9);
                }
            }
            if (now >= motion.startTick + COUNTER_MOTION_TICKS) {
                COUNTER_MOTIONS.remove(id);
            }
        }
    }

    private static void counterHit(ServerPlayer player,
            LivingEntity attacker, float amount, double knockPower) {
        applyingCounter = true;
        try {
            attacker.invulnerableTime = 0;
            damage(player, attacker, amount);
        } finally {
            applyingCounter = false;
        }
        if (attacker.isAlive() && !isBoss(attacker)) {
            knockback(attacker, player.position(), knockPower);
        }
    }

    private static void silvarySkill(ServerPlayer player, int now) {
        SilvaryEternityItem.Form form =
                SilvaryEternityItem.formOf(player.getMainHandItem());
        switch (form) {
            case SWORD -> {
                if (startCombo(player, now, 10 * 20, "バーチカルスクエア",
                        4, 7.0F, 8)) {
                    effect(player, MobEffects.DAMAGE_BOOST, 30 * 20, 1);
                    effect(player, MobEffects.REGENERATION, 30 * 20, 1);
                }
            }
            case KATANA -> {
                if (startCombo(player, now, 12 * 20, "絶空", 1, 34.0F, 5)) {
                    effect(player, MobEffects.DAMAGE_BOOST, 30 * 20, 3);
                    effect(player, MobEffects.MOVEMENT_SPEED, 30 * 20, 1);
                }
            }
            case RAPIER -> startCombo(player, now, 10 * 20,
                    "スター・スプラッシュ", 8, 4.5F, 3);
            case STAFF -> {
                // fix244: 杖のソードゴーレム召喚は右長押しの形態スキル
                // ではなく X の記憶解放術になった。右長押し/動作左
                // クリックでは案内だけ出す (CD消費なし)。
                message(player, "杖形態はXで記憶解放術"
                        + "「ソードゴーレム召喚」");
            }
        }
    }

    /**
     * fix244: シルヴァリー・エタニティ杖形態の記憶解放術 (X)。
     * ソードゴーレムを友好MOBとして召喚する: 所有者・プレイヤーを
     * 攻撃せず敵対MOBだけを攻撃し、近くの敵対MOBからは敵として
     * 認識されて狙われる (BossEntity.tickAlliedSummon)。持続120秒・
     * クールダウン120秒は従来の形態スキル時と同じ仮置き数値。
     * 所有者1人につき同時に1体まで (再召喚で旧個体は消える)。
     */
    private static boolean summonSwordGolem(ServerPlayer player, int now) {
        if (!player.isCreative() && now < SUPER_COOLDOWN_END
                .getOrDefault(player.getUUID(), 0)) {
            message(player, "記憶解放術 クールダウン中（あと" + remainSec(
                    SUPER_COOLDOWN_END.get(player.getUUID()), now) + "秒）");
            return false;
        }
        ServerLevel level = player.serverLevel();
        BossEntity golem = ModEntities.SWORD_GOLEM.get().create(level);
        if (golem == null) {
            return false;
        }
        SUPER_COOLDOWN_END.put(player.getUUID(), now + 120 * 20);
        // One allied golem per owner: replace any previous summon
        // (creative re-casts would otherwise stack an army).
        for (ServerLevel other : player.server.getAllLevels()) {
            for (Entity entity : other.getAllEntities()) {
                if (entity instanceof BossEntity old && old.isAlliedSummon()
                        && player.getUUID().equals(old.allyOwner())) {
                    other.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                            old.getX(), old.getY() + 2.0, old.getZ(),
                            40, 1.0, 2.0, 1.0, 0.05);
                    old.discard();
                }
            }
        }
        Vec3 pos = player.position().add(player.getLookAngle().scale(3.0));
        golem.moveTo(pos.x, player.getY(), pos.z, player.getYRot(), 0);
        golem.getPersistentData().putUUID(BossEntity.ALLY_OWNER_TAG, player.getUUID());
        golem.getPersistentData().putLong(BossEntity.ALLY_EXPIRY_TAG,
                level.getGameTime() + 120 * 20L);
        golem.setCustomName(Component.literal("ソードゴーレム（味方）"));
        golem.setCustomNameVisible(true);
        Arts.mark(player,"golem");
        level.addFreshEntity(golem);
        ring(player, pos, 4.0, ParticleTypes.ELECTRIC_SPARK);
        pillar(player, pos, ParticleTypes.END_ROD);
        sound(player, SoundEvents.BEACON_POWER_SELECT, 1.0F, 0.8F);
        sound(player, SoundEvents.ANVIL_LAND, 0.8F, 0.8F);
        message(player, "シルヴァリー・エタニティ 記憶解放術: "
                + "ソードゴーレム召喚（120秒・友好MOB）");
        return true;
    }

    // ---- スーパーアカウント003:テラリア ----

    private static void teraria(ServerPlayer player, int now) {
        if (!player.isCreative() && now < SUPER_COOLDOWN_END
                .getOrDefault(player.getUUID(), 0)) {
            message(player, "クールダウン中（あと" + remainSec(
                    SUPER_COOLDOWN_END.get(player.getUUID()), now) + "秒）");
            return;
        }
        SUPER_COOLDOWN_END.put(player.getUUID(), now + 60 * 20);
        // fix140: no blade glow (not a sword skill; 神器).
        message(player, "スーパーアカウント003:テラリア 発動");
        Arts.mark(player,"teraria");
        effect(player, MobEffects.REGENERATION, 30 * 20, 2);
        effect(player, MobEffects.DAMAGE_BOOST, 30 * 20, 1);
        if (player.getOffhandItem().isEmpty()) {
            ItemStack totem = new ItemStack(Items.TOTEM_OF_UNDYING);
            totem.getOrCreateTag().putBoolean(TOTEM_TAG, true);
            totem.getTag().putLong(TOTEM_TAG + "_expiry",
                    player.serverLevel().getGameTime() + 30 * 20L);
            player.setItemInHand(InteractionHand.OFF_HAND, totem);
            TOTEM_EXPIRY.put(player.getUUID(), now + 30 * 20);
            message(player, "不死のトーテムをオフハンドに付与（30秒）");
        }
        ring(player, player.position(), 5.0, ParticleTypes.HAPPY_VILLAGER);
        sound(player, SoundEvents.BEACON_ACTIVATE, 1.0F, 1.0F);
    }

    private static void tickTerariaTotems(net.minecraft.server.MinecraftServer server,
                                          int now) {
        if (now % 20 == 0) {
            for (ServerLevel level : server.getAllLevels()) {
                for (Entity entity : level.getAllEntities()) {
                    if (entity instanceof ItemEntity item
                            && item.getItem().is(Items.TOTEM_OF_UNDYING)
                            && item.getItem().hasTag()
                            && item.getItem().getTag().getBoolean(TOTEM_TAG)
                            && level.getGameTime() > item.getItem().getTag()
                                    .getLong(TOTEM_TAG + "_expiry")) {
                        item.discard();
                    }
                }
            }
        }
        for (UUID id : new ArrayList<>(TOTEM_EXPIRY.keySet())) {
            if (now < TOTEM_EXPIRY.get(id)) {
                continue;
            }
            TOTEM_EXPIRY.remove(id);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) {
                continue;
            }
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (stack.is(Items.TOTEM_OF_UNDYING) && stack.hasTag()
                        && stack.getTag().getBoolean(TOTEM_TAG)) {
                    player.getInventory().setItem(i, ItemStack.EMPTY);
                }
            }
            if (player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)
                    && player.getOffhandItem().hasTag()
                    && player.getOffhandItem().getTag().getBoolean(TOTEM_TAG)) {
                player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            }
        }
    }

    // ---- スーパーアカウント001:ステイシア（地形操作） ----

    private static void handleStaciaTerrain(ServerPlayer player, int now) {
        if (player.isSpectator() || !player.getAbilities().mayBuild) {
            message(player, "地形操作は建築可能なモードでのみ使える");
            return;
        }
        TerrainSelection sel = TERRAIN.get(player.getUUID());
        if (sel != null && now > sel.expireTick) {
            TERRAIN.remove(player.getUUID());
            sel = null;
        }
        if (sel != null && sel.corner1 != null && sel.corner2 != null) {
            if (player.isShiftKeyDown()) {
                moveTerrain(player, sel, -1, now);
            } else {
                moveTerrain(player, sel, 1, now);
            }
            sel.expireTick = now + 60 * 20;
            return;
        }
        HitResult hit = player.pick(32.0, 0.0F, false);
        if (!(hit instanceof BlockHitResult blockHit)
                || hit.getType() != HitResult.Type.BLOCK) {
            message(player, "スーパーアカウント001:ステイシア――ブロックを見てXで範囲選択");
            return;
        }
        if (sel == null) {
            sel = new TerrainSelection();
            TERRAIN.put(player.getUUID(), sel);
        }
        if (sel.corner1 == null) {
            sel.corner1 = blockHit.getBlockPos();
            message(player, "ステイシア: 始点 " + sel.corner1.toShortString()
                    + "（もう一度Xで終点）");
        } else {
            sel.corner2 = blockHit.getBlockPos();
            message(player, "ステイシア: 範囲選択完了（X=Y+1 / Shift+X=Y-1）");
        }
        sel.expireTick = now + 60 * 20;
        sound(player, SoundEvents.BEACON_POWER_SELECT, 0.7F, 1.5F);
    }

    private static void moveTerrain(ServerPlayer player, TerrainSelection sel,
                                    int dy, int now) {
        if (!player.isCreative() && now - sel.lastMoveTick < 5 * 20) {
            message(player, "ステイシア クールダウン中");
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos min = new BlockPos(
                Math.min(sel.corner1.getX(), sel.corner2.getX()),
                Math.min(sel.corner1.getY(), sel.corner2.getY()),
                Math.min(sel.corner1.getZ(), sel.corner2.getZ()));
        BlockPos max = new BlockPos(
                Math.max(sel.corner1.getX(), sel.corner2.getX()),
                Math.max(sel.corner1.getY(), sel.corner2.getY()),
                Math.max(sel.corner1.getZ(), sel.corner2.getZ()));
        int dx = max.getX() - min.getX() + 1;
        int dyy = max.getY() - min.getY() + 1;
        int dz = max.getZ() - min.getZ() + 1;
        if (dx > TERRAIN_MAX_DIM || dyy > TERRAIN_MAX_DIM || dz > TERRAIN_MAX_DIM
                || dx * dyy * dz > TERRAIN_MAX_VOLUME) {
            message(player, "範囲が大きすぎる（各辺16・体積4096まで）");
            TERRAIN.remove(player.getUUID());
            return;
        }
        if (player.blockPosition().distSqr(min) > 48.0 * 48.0
                || player.blockPosition().distSqr(max) > 48.0 * 48.0) {
            message(player, "範囲が遠すぎる");
            return;
        }
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (!level.hasChunkAt(pos) || !level.mayInteract(player, pos)) {
                message(player, "操作できない場所が含まれている");
                return;
            }
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            if (level.getBlockEntity(pos) != null
                    || state.is(Blocks.BEDROCK) || state.is(Blocks.BARRIER)
                    || state.getDestroySpeed(level, pos) < 0
                    || !state.getFluidState().isEmpty()) {
                message(player, "移動できないブロックが含まれている（ブロックエンティティ等）");
                return;
            }
            blocks.put(pos.immutable(), state);
        }
        // Respect protection mods listening to block-break events.
        for (BlockPos pos : blocks.keySet()) {
            var breakEvent = new net.minecraftforge.event.level.BlockEvent.BreakEvent(
                    level, pos, level.getBlockState(pos), player);
            if (net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(breakEvent)) {
                message(player, "保護された場所は操作できない");
                return;
            }
        }
        for (BlockPos pos : blocks.keySet()) {
            BlockPos dest = pos.offset(0, dy, 0);
            if (!level.hasChunkAt(dest) || !level.mayInteract(player, dest)
                    || dest.getY() < level.getMinBuildHeight()
                    || dest.getY() >= level.getMaxBuildHeight()) {
                message(player, "移動先が範囲外");
                return;
            }
            BlockState destState = level.getBlockState(dest);
            boolean inside = dest.getX() >= min.getX() && dest.getX() <= max.getX()
                    && dest.getY() >= min.getY() && dest.getY() <= max.getY()
                    && dest.getZ() >= min.getZ() && dest.getZ() <= max.getZ();
            if (!inside && !destState.isAir()
                    && !destState.canBeReplaced()) {
                message(player, "移動先が塞がれている");
                return;
            }
        }
        sel.lastMoveTick = now;
        for (BlockPos pos : blocks.keySet()) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        for (Map.Entry<BlockPos, BlockState> entry : blocks.entrySet()) {
            level.setBlock(entry.getKey().offset(0, dy, 0), entry.getValue(), 2);
        }
        sel.corner1 = sel.corner1.offset(0, dy, 0);
        sel.corner2 = sel.corner2.offset(0, dy, 0);
        ring(player, Vec3.atCenterOf(min.offset(dx / 2, dyy / 2, dz / 2)),
                Math.max(dx, dz) / 2.0, ParticleTypes.END_ROD);
        sound(player, SoundEvents.BEACON_POWER_SELECT, 0.8F, 1.2F);
        message(player, "ステイシア: " + blocks.size() + "ブロックをY"
                + (dy > 0 ? "+1" : "-1"));
    }

    // ---- アニヒレート・レイ / ソルス ----

    private static void tickAnnihilateCharge(net.minecraft.server.MinecraftServer server,
                                             int now) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            restoreSolusHecateIfNeeded(player);
            ItemStack held = player.getMainHandItem();
            if (!held.is(ModItems.ANNIHILATE_RAY.get())) {
                continue;
            }
            int charge = held.hasTag()
                    ? held.getTag().getInt(ANNIHILATE_CHARGE_TAG) : 0;
            if (charge < ANNIHILATE_CHARGE_TICKS) {
                Arts.mark(player,"charge");
                charge++;
                held.getOrCreateTag().putInt(ANNIHILATE_CHARGE_TAG, charge);
                if (charge == ANNIHILATE_CHARGE_TICKS) {
                    message(player, "アニヒレート・レイ チャージ完了（右長押しでソルス）");
                    sound(player, SoundEvents.BEACON_ACTIVATE, 0.8F, 1.6F);
                }
            }
            if (now % 4 == 0) {
                // 力が集まるエフェクト: particles converge on the bow.
                ServerLevel level = player.serverLevel();
                for (int i = 0; i < 4; i++) {
                    double angle = level.random.nextDouble() * Math.PI * 2;
                    double r = 1.6;
                    level.sendParticles(ParticleTypes.END_ROD,
                            player.getX() + Math.cos(angle) * r,
                            player.getY() + 1.2 + level.random.nextDouble(),
                            player.getZ() + Math.sin(angle) * r,
                            0, -Math.cos(angle) * 0.12, -0.03,
                            -Math.sin(angle) * 0.12, 1.0);
                }
            }
        }
        // Dropped transformed hecate: revert once 心意 is over.
        if (now % 20 == 0) {
            for (ServerLevel level : server.getAllLevels()) {
                for (Entity entity : level.getAllEntities()) {
                    if (entity instanceof ItemEntity item
                            && GunItem.isSolus(item.getItem())) {
                        if (item.getItem().hasTag()
                                && item.getItem().getTag().hasUUID("saomod_solus_owner")) {
                            ServerPlayer owner = server.getPlayerList().getPlayer(
                                    item.getItem().getTag().getUUID("saomod_solus_owner"));
                            if (owner != null && Incarnation.isActive(owner.getUUID())) {
                                continue;
                            }
                            if (owner != null) {
                                owner.getPersistentData().remove(SOLUS_ORIGINAL_TAG);
                            }
                        }
                        item.setItem(new ItemStack(ModItems.ANNIHILATE_RAY.get()));
                    }
                }
            }
        }
    }

    private static void solusShot(ServerPlayer player, int now) {
        ItemStack held = player.getMainHandItem();
        int charge = held.hasTag() ? held.getTag().getInt(ANNIHILATE_CHARGE_TAG) : 0;
        if (charge < ANNIHILATE_CHARGE_TICKS && !player.isCreative()) {
            message(player, "チャージ中（" + charge * 100 / ANNIHILATE_CHARGE_TICKS
                    + "%、持っていると溜まる）");
            return;
        }
        held.getOrCreateTag().putInt(ANNIHILATE_CHARGE_TAG, 0);
        ServerLevel level = player.serverLevel();
        Arrow arrow = new Arrow(level, player);
        arrow.setPos(player.getEyePosition());
        arrow.shootFromRotation(player, player.getXRot(), player.getYRot(),
                0.0F, 3.0F, 0.0F);
        arrow.setBaseDamage(1.0);
        arrow.pickup = Arrow.Pickup.CREATIVE_ONLY;
        Arts.mark(player,"solus");
        level.addFreshEntity(arrow);
        SOLUS_SHOTS.put(arrow.getId(), player.getUUID());
        message(player, "スーパーアカウント002:ソルス 発動");
        sound(player, SoundEvents.BEACON_DEACTIVATE, 0.9F, 1.4F);
    }

    private static void tickSolus(net.minecraft.server.MinecraftServer server, int now) {
        if (now % 10 != 0) {
            return;
        }
        for (UUID ownerId : new ArrayList<>(SOLUS_TARGETS.keySet())) {
            Map<UUID, Float> targets = SOLUS_TARGETS.get(ownerId);
            ServerLevel level = SOLUS_LEVELS.get(ownerId);
            if (level == null || targets.isEmpty()) {
                SOLUS_TARGETS.remove(ownerId);
                SOLUS_LEVELS.remove(ownerId);
                continue;
            }
            for (UUID targetId : new ArrayList<>(targets.keySet())) {
                Entity e = level.getEntity(targetId);
                if (!(e instanceof LivingEntity target) || !target.isAlive()
                        || targets.get(targetId) >= 50.0F) {
                    targets.remove(targetId);
                    continue;
                }
                if (HOMING_ARROWS.size() < 300) {
                    HOMING_ARROWS.add(new HomingArrow(ownerId, level, targetId,
                            target.position().add(0, 12.0, 0), 1.0F, false, true));
                }
            }
        }
    }

    private static void tickHomingArrows(net.minecraft.server.MinecraftServer server,
                                         int now) {
        for (HomingArrow arrow : new ArrayList<>(HOMING_ARROWS)) {
            Entity e = Arts.check(arrow.level.getEntity(arrow.targetId),arrow.solus,arrow.ownerId,arrow.targetId,SOLUS_TARGETS);
            if (!(e instanceof LivingEntity target) || !target.isAlive()
                    || --arrow.life <= 0) {
                HOMING_ARROWS.remove(arrow);
                continue;
            }
            Vec3 dest = target.position().add(0, target.getBbHeight() * 0.6, 0);
            Vec3 dir = dest.subtract(arrow.pos);
            double dist = dir.length();
            if (dist < 0.8) {
                HOMING_ARROWS.remove(arrow);
                ServerPlayer owner = server.getPlayerList().getPlayer(arrow.ownerId);
                target.invulnerableTime = 0;
                if (owner != null && owner.level() == arrow.level) {
                    damage(owner, target, arrow.damage);
                } else {
                    target.hurt(arrow.level.damageSources().magic(), arrow.damage);
                }
                if (arrow.fire) {
                    target.setSecondsOnFire(4);
                }
                if (arrow.solus) {
                    Map<UUID, Float> targets = SOLUS_TARGETS.get(arrow.ownerId);
                    if (targets != null && targets.containsKey(arrow.targetId)) {
                        targets.merge(arrow.targetId, arrow.damage, Float::sum);
                    }
                }
                continue;
            }
            arrow.pos = arrow.pos.add(dir.normalize().scale(Math.min(1.1, dist)));
            arrow.level.sendParticles(arrow.fire ? ParticleTypes.FLAME
                            : ParticleTypes.END_ROD,
                    arrow.pos.x, arrow.pos.y, arrow.pos.z, 2, 0.05, 0.05, 0.05, 0.0);
        }
    }

    private static void handleSolusTransform(ServerPlayer player) {
        if (!Incarnation.isActive(player.getUUID())) {
            message(player, "心意発動中のみUltima Ratio Hécate IIに変わる");
            return;
        }
        ItemStack original = player.getMainHandItem().copy();
        player.getPersistentData().put(SOLUS_ORIGINAL_TAG, original.save(new CompoundTag()));
        ItemStack hecate = new ItemStack(ModItems.HECATE_II.get());
        hecate.getOrCreateTag().putBoolean(GunItem.SOLUS_TAG, true);
        hecate.getTag().putUUID("saomod_solus_owner", player.getUUID());
        player.setItemInHand(InteractionHand.MAIN_HAND, hecate);
        message(player, "アニヒレート・レイがUltima Ratio Hécate IIに変わった（心意が切れるまで、無限・威力50）");
        sound(player, SoundEvents.BEACON_POWER_SELECT, 0.9F, 1.3F);
    }

    private static void restoreSolusHecateIfNeeded(ServerPlayer player) {
        if (Incarnation.isActive(player.getUUID())) {
            return;
        }
        boolean found = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (GunItem.isSolus(player.getInventory().getItem(i))) {
                found = true;
                break;
            }
        }
        if (!found && !GunItem.isSolus(player.getOffhandItem())) {
            return;
        }
        ItemStack original = ItemStack.EMPTY;
        if (player.getPersistentData().contains(SOLUS_ORIGINAL_TAG)) {
            original = ItemStack.of(player.getPersistentData()
                    .getCompound(SOLUS_ORIGINAL_TAG));
            player.getPersistentData().remove(SOLUS_ORIGINAL_TAG);
        }
        if (original.isEmpty()) {
            original = new ItemStack(ModItems.ANNIHILATE_RAY.get());
        }
        boolean placed = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (GunItem.isSolus(stack)) {
                boolean mine = !stack.hasTag() || !stack.getTag().hasUUID("saomod_solus_owner")
                        || stack.getTag().getUUID("saomod_solus_owner")
                                .equals(player.getUUID());
                // Transferred transformed gun reverts to a plain bow;
                // only the owner gets their original stack back (no dupe).
                player.getInventory().setItem(i, !mine
                        ? new ItemStack(ModItems.ANNIHILATE_RAY.get())
                        : placed ? ItemStack.EMPTY : original);
                if (mine) placed = true;
            }
        }
        if (GunItem.isSolus(player.getOffhandItem())) {
            ItemStack stack = player.getOffhandItem();
            boolean mine = !stack.hasTag() || !stack.getTag().hasUUID("saomod_solus_owner")
                    || stack.getTag().getUUID("saomod_solus_owner")
                            .equals(player.getUUID());
            player.setItemInHand(InteractionHand.OFF_HAND, !mine
                    ? new ItemStack(ModItems.ANNIHILATE_RAY.get())
                    : placed ? ItemStack.EMPTY : original);
        }
        message(player, "Ultima Ratio Hécate IIがアニヒレート・レイに戻った");
    }


    static class Incarnation {
        private static final int COMBAT_REQUIRED_TICKS = 2 * 60 * 20;
        private static final int RESET_GAP_TICKS = 20 * 20;
        private static final float GAUGE_MAX = 100.0F;

        private static class Data {
            int combatStartTick = -1;
            int lastCombatTick = -1;
            float gauge = 0.0F;
            int tier = 0;
            /** fix309: 赤薔薇の剣をメインハンドに持っている間だけ
             *  ゲージ100%・段階3に固定される。外すと心意は終わる。 */
            boolean redRoseForced = false;
        }

        static final Map<UUID, Data> DATA = new HashMap<>();

        static boolean isActive(UUID id) {
            Data data = DATA.get(id);
            return data != null && data.tier >= 1;
        }

        /** fix235: current 心意 tier (0 = inactive, 1-3 active). */
        static int tier(UUID id) {
            Data data = DATA.get(id);
            return data == null ? 0 : data.tier;
        }

        /** fix235: debug (creative /saomod incarnation): jump straight
         *  to gauge 100 / tier 3 so 心意 behaviour can be test-played
         *  without 2 minutes of combat first. Normal reset rules
         *  still apply afterwards (20 s without combat resets). */
        static void debugMax(ServerPlayer player) {
            int now = player.server.getTickCount();
            Data data = DATA.computeIfAbsent(player.getUUID(),
                    id -> new Data());
            data.combatStartTick = now - COMBAT_REQUIRED_TICKS;
            data.lastCombatTick = now;
            data.gauge = GAUGE_MAX;
            data.tier = 3;
            sync(player, data, now);
        }

        static void clear(UUID id) {
            DATA.remove(id);
        }

        /** fix151: clear and tell the client to hide the gauge HUD
         *  (death; logout is cleared client-side). */
        static void clear(ServerPlayer player) {
            DATA.remove(player.getUUID());
            ModNetwork.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> player),
                    new ModNetwork.IncarnationPacket(-1.0F, 0.0F, 0.0F, 0));
        }

        /** fix151: sync gauge state to the owner's top-left HUD. */
        private static void sync(ServerPlayer player, Data data, int now) {
            float combatRatio = data.combatStartTick < 0 ? 0.0F
                    : Math.min(1.0F, (now - data.combatStartTick)
                            / (float) COMBAT_REQUIRED_TICKS);
            float idleRatio = data.lastCombatTick < 0 ? 0.0F
                    : Math.min(1.0F, (now - data.lastCombatTick)
                            / (float) RESET_GAP_TICKS);
            ModNetwork.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> player),
                    new ModNetwork.IncarnationPacket(data.gauge, combatRatio,
                            idleRatio, data.tier));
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
            if (data.redRoseForced) {
                data.lastCombatTick = now; // fix309: 常時心意、リセットしない
                return;
            }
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
            // fix309: 赤薔薇の剣をメインハンドに持つと常時心意
            // (ゲージ100%・段階3)。装備／解除を即座に反映するため
            // 毎tick確認する。外したら心意はその場で終わる
            // (戦闘で溜めた分も含めリセット。効果は短い持続で
            // 付け直しているので外してすぐ切れる)。
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                boolean holding = player.isAlive() && !player.isSpectator()
                        && player.getMainHandItem()
                                .is(ModItems.RED_ROSE_SWORD.get());
                Data data = DATA.get(player.getUUID());
                if (holding) {
                    if (data == null) {
                        data = new Data();
                        DATA.put(player.getUUID(), data);
                    }
                    boolean newlyForced = !data.redRoseForced;
                    data.redRoseForced = true;
                    data.combatStartTick = now - COMBAT_REQUIRED_TICKS;
                    data.lastCombatTick = now;
                    data.gauge = GAUGE_MAX;
                    data.tier = 3;
                    if (newlyForced) {
                        message(player, "赤薔薇の剣：常時心意（段階3）");
                        sound(player, SoundEvents.BEACON_POWER_SELECT,
                                0.8F, 1.4F);
                        sync(player, data, now);
                    }
                    if (now % 5 == 0) {
                        // Short refresh so unequipping ends the buffs
                        // within a few ticks instead of up to 2 s.
                        effect(player, MobEffects.DAMAGE_BOOST, 12, 1);
                        effect(player, MobEffects.MOVEMENT_SPEED, 12, 0);
                        effect(player, MobEffects.GLOWING, 12, 0);
                    }
                } else if (data != null && data.redRoseForced) {
                    clear(player); // removes data + hides the HUD gauge
                    message(player, "心意 終了（赤薔薇の剣を外した）");
                }
            }
            // fix151: HUD sync every 5 ticks; tier effects stay on the
            // 1 s cadence. The old "心意ゲージ n%" chat spam is gone -
            // the top-left gauge shows it now.
            boolean second = now % 20 == 0;
            if (DATA.isEmpty() || (!second && now % 5 != 0)) {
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
                    clear(player); // removes data + hides the HUD gauge
                    continue;
                }
                int tier = data.gauge >= 100 ? 3 : data.gauge >= 66 ? 2 : data.gauge >= 33 ? 1 : 0;
                if (tier > data.tier) {
                    message(player, "心意 発動（段階" + tier + "）");
                    sound(player, SoundEvents.BEACON_POWER_SELECT, 0.8F, 1.4F);
                }
                data.tier = tier;
                if (second) {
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
                }
                sync(player, data, now);
            }
        }
    }
}
