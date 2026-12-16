package com.example.saomod.item;

import com.example.saomod.SaoMod;
import com.example.saomod.ability.SkillTree;
import com.example.saomod.equipment.EquipmentData;
import com.example.saomod.ggo.GunSkin;
import com.example.saomod.network.ModNetwork;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Shared GGO gun system (data-driven stats per gun).
 *
 * Controls (fix476): <b>ADS key (default right-click) = ADS</b>,
 * either toggle (press cycles hip -&gt; min magnification -&gt;
 * max -&gt; hip) or hold (press jumps to max, release cancels),
 * chosen in Settings, toggle by default. Every gun is iron
 * sights by default; magnification comes only from the fitted
 * optic attachment (GunOptic, ten kinds). Reload / weapon swap
 * cancel ADS, and sprinting cancels it only while an optic is
 * fitted (iron sights keep ADS while sprinting). <b>Left-click
 * hold =
 * fire</b> (hip-fire allowed; client sends FirePacket, server enforces
 * interval), <b>R = reload</b> magazine from ammo items (creative: free).
 * fix231/fix249: the red 弾道予測線 is drawn client-side as an actual
 * line for ~1 s after firing (ClientSetup). The fix204 server dust
 * particles read as a row of bubbles and were removed; no smoke /
 * crit puff particles on shots either.
 * Hitscan with spread = バレットサークル: shrinks while aiming still,
 * expands while moving; shots land randomly inside it. Recoil is
 * client-side camera kick (ClientSetup). Light blades do not shoot:
 * right-click hold charges フォトン・スラッシュ (see ChargeAbilityItem).
 *
 * Magazine counts live in stack NBT ("Magazine"); a stack without the tag
 * counts as a full magazine (placeholder). All numbers are placeholders.
 * fix255: shotguns consume one round per pellet (6 rounds -> 6 pellets,
 * magazine 36 = 6 shots), each pellet gets its own hitscan, and pellet
 * damage falls off with distance (full to 6 m, 25% at max range).
 */
public class GunItem extends Item implements ChargeAbilityItem {

    /** fix258: gun categories (display only -- no proficiency for
     *  guns, per the fix201 rule). Declaration order is the display
     *  order used to group guns in the creative tab and at the
     *  Glocken weapon merchant. The class already drove magazine /
     *  reload / recoil / scope / price; now it also has a Japanese
     *  label shown in the tooltip, the Stacia window and the GGO
     *  workbench, instead of the raw enum name. */
    public enum GunClass {
        HANDGUN("ハンドガン", "HG", "片手で扱える近距離用"),
        SMG("SMG（短機関銃）", "SMG", "近距離で高速連射"),
        ASSAULT_RIFLE("アサルトライフル", "AR", "中距離の万能型"),
        BATTLE_RIFLE("バトルライフル", "BR", "威力重視の中〜遠距離用"),
        SHOTGUN("ショットガン", "SG", "近距離で複数ペレット同時射出"),
        SNIPER("スナイパーライフル", "SR", "遠距離狙撃用"),
        ANTIMATERIEL("対物ライフル", "AMR", "超遠距離・最大威力（Ultima Ratio Hécate II含む）"),
        LMG("LMG（軽機関銃）", "LMG", "大容量弾倉で制圧射撃"),
        GRENADE_LAUNCHER("グレネードランチャー", "GL", "爆発する榴弾を発射"),
        LIGHTBLADE("光剣", "LB", "フォトンソード（近接）");

        private final String label;
        private final String shortLabel;
        private final String description;

        GunClass(String label, String shortLabel, String description) {
            this.label = label;
            this.shortLabel = shortLabel;
            this.description = description;
        }

        /** Japanese category name, e.g. スナイパーライフル. */
        public String label() {
            return label;
        }

        /** Short tag, e.g. SR / AR / SG. */
        public String shortLabel() {
            return shortLabel;
        }

        /** One-line role description for the tooltip. */
        public String description() {
            return description;
        }

        /** "カテゴリ: スナイパーライフル（SR）" display line. */
        public String categoryLine() {
            return "カテゴリ: " + label + "（" + shortLabel + "）";
        }
    }

    /** fix306: action type per gun -- drives the reload motion
     *  (and the per-shot cocking cycle) in ClientSetup:
     *  BOLT = lift/pull/push/lock the bolt, LEVER = swing the
     *  lever down and back up, PUMP = slide the forend back and
     *  forth, SEMI_AUTO / FULL_AUTO = magazine swap +
     *  charging-handle/slide rack. Default by class (shotguns
     *  pump, snipers/anti-materiel bolt, SMG/AR/BR/LMG full-auto,
     *  handguns/grenade launcher semi-auto); individual semi-auto
     *  snipers (MSG90 / VSS / M107A1) override it in ModGunItems.
     *  fix494: the auto classes were labelled SEMI_AUTO, which
     *  read as "needs an attachment to rapid-fire" in game; they
     *  are FULL_AUTO and holding left click fires continuously
     *  at the gun's interval, no attachment involved. No
     *  lever-action gun is in the current lineup, but the motion
     *  is implemented for when one is added. */
    public enum ActionType {
        BOLT("ボルトアクション"),
        LEVER("レバーアクション"),
        PUMP("ポンプアクション"),
        SEMI_AUTO("セミオート"),
        FULL_AUTO("フルオート");

        private final String label;

        ActionType(String label) {
            this.label = label;
        }

        /** Japanese action name, e.g. ボルトアクション. */
        public String label() {
            return label;
        }
    }

    /** fix21 scope kind, redefined by fix476 around the fitted
     *  optic instead of the gun class: HIGH = optic of 3x or
     *  more (circular mask + mil-dot/AOG reticle + breath hold),
     *  DOT = 1-2x optic (frame reticle), IRON = no optic fitted
     *  (the default for every gun, light vignette only).
     *  Overlay/sway/breath rendering is client side
     *  (ClientSetup); the spread factor below is the server part. */
    public enum ScopeType {
        HIGH("高倍率スコープ"), DOT("ドットサイト"), IRON("アイアンサイト");

        private final String label;

        ScopeType(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** fix476: no optic is fitted by default, whatever the class. */
    public ScopeType scopeType() {
        return ScopeType.IRON;
    }

    /** fix476: scope kind from the fitted optic (GunOptic). */
    public ScopeType scopeType(ItemStack stack) {
        GunOptic optic = EquipmentData.optic(stack);
        if (optic == null) {
            return ScopeType.IRON;
        }
        return optic.maxMagnification() >= 3
                ? ScopeType.HIGH : ScopeType.DOT;
    }

    /** fix476: fitted optic, or null = iron sights. */
    public GunOptic optic(ItemStack stack) {
        return EquipmentData.optic(stack);
    }

    // ---- fix476: server ADS state ----
    // The client owns the toggle/hold setting and the stage
    // cycling; it reports the resulting stage (0 hip / 1 min /
    // 2 max) in AdsPacket and the server re-validates it here
    // (gun, dual pistols, optic compatibility is already in the
    // NBT read, sprint-with-optic, reload). The vanilla use-item
    // state is kept asserted while ADS so the third-person pose
    // (GunAdsPose / GunThirdPersonScale / Arc Strike) follows,
    // even in toggle mode after the key is released -- vanilla
    // sends a release packet then, so tickAds re-asserts it and
    // releaseUsing deliberately does not clear this state.
    private record AdsState(ItemStack stack, GunOptic optic,
                            int stage, int magnification,
                            long startTick) {}

    private static final Map<UUID, AdsState> ADS =
            new ConcurrentHashMap<>();

    /** Client-reported ADS stage change (AdsPacket). */
    public static void handleAdsStage(ServerPlayer player, int stage) {
        ItemStack stack = player.getMainHandItem();
        if (stage <= 0 || !(stack.getItem() instanceof GunItem gun)
                || gun.gunClass == GunClass.LIGHTBLADE
                || isDualPistols(player)) {
            cancelAds(player);
            return;
        }
        GunOptic optic = EquipmentData.optic(stack);
        if (optic != null && player.isSprinting()) {
            cancelAds(player); // scoped sprint cancels / never enters
            return;
        }
        if (gun.isReloading(player)) {
            // Reload start cancels ADS; it cannot re-enter
            // until the reload finishes.
            cancelAds(player);
            return;
        }
        int clamped = optic != null && optic.variable()
                ? Math.min(2, stage) : 1;
        int magnification = optic == null ? 1
                : optic.magnification(clamped);
        AdsState old = ADS.get(player.getUUID());
        long now = player.serverLevel().getGameTime();
        // Keep the original aim start while only the stage
        // changes, so the bullet circle does not re-converge.
        long start = old != null && old.stack() == stack
                && old.optic() == optic ? old.startTick() : now;
        ADS.put(player.getUUID(), new AdsState(stack, optic,
                clamped, magnification, start));
        if (!player.isUsingItem() || player.getUseItem() != stack) {
            player.startUsingItem(InteractionHand.MAIN_HAND);
        }
    }

    /** Cancel ADS (hip). Safe to call when not aiming. */
    public static void cancelAds(ServerPlayer player) {
        if (ADS.remove(player.getUUID()) != null
                && player.isUsingItem()
                && player.getUseItem().getItem() instanceof GunItem) {
            player.stopUsingItem();
        }
    }

    public static void cancelAds(UUID playerId) {
        ADS.remove(playerId);
    }

    /** Current validated ADS state for this exact stack, or null. */
    private static AdsState adsState(ServerPlayer player,
                                     ItemStack stack) {
        AdsState state = ADS.get(player.getUUID());
        if (state == null || state.stack() != stack
                || isDualPistols(player)) {
            return null;
        }
        GunOptic optic = EquipmentData.optic(stack);
        if (optic != state.optic()) {
            return null; // optic changed/removed while aiming
        }
        if (optic != null && player.isSprinting()) {
            return null;
        }
        return state;
    }

    /** Per-tick ADS upkeep (GunHands): weapon swap / dual
     *  pistols / scoped sprint / death cancel it; otherwise the
     *  vanilla use-item pose is re-asserted after the toggle
     *  mode release packet stops it. */
    public static void tickAds(ServerPlayer player) {
        AdsState state = ADS.get(player.getUUID());
        if (state == null) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!player.isAlive() || player.isSpectator()
                || state.stack() != stack
                || !(stack.getItem() instanceof GunItem gun)
                || gun.gunClass == GunClass.LIGHTBLADE
                || isDualPistols(player)
                || gun.isReloading(player)
                || EquipmentData.optic(stack) != state.optic()
                || (state.optic() != null
                        && player.isSprinting())) {
            cancelAds(player);
            return;
        }
        if (!player.isUsingItem() || player.getUseItem() != stack) {
            player.startUsingItem(InteractionHand.MAIN_HAND);
        }
    }

    /** fix250: one bullet circle for every gun. The base spread is
     *  this single value whatever gun is held (was per-gun data:
     *  sniper 0.4 deg .. shotgun 6.0 deg, so the circle changed size
     *  with the gun), and it is larger than the old maximum. The
     *  registered per-gun spreadDeg is kept in the data table but no
     *  longer used. Movement / crouch / ADS / breath-hold still grow
     *  and shrink the circle the same way for every gun, and the
     *  server shot spreads inside this same circle, so what the
     *  player sees is where the bullet can land. */
    public static final float BULLET_CIRCLE_BASE_SPREAD_DEG = 7.0F;

    /** fix252: the bullet circle constantly pulses -- expanding and
     *  shrinking on a cycle, from its original size up.
     *  fix302: the user liked the feel but asked for slower motion,
     *  so the pulse period doubled to 2 seconds (amplitudes and
     *  sizes unchanged).
     *  The swing is large: standing still up to x1.6, walking up
     *  to x3.0, sprinting up to x3.6, on top of the movement
     *  blow-up and the centre wander. ADS / breath-hold calm it.
     *  Exception: a sniper (incl. anti-materiel) crouched and in
     *  ADS pulses only between the original size and x2.0 -- and
     *  since crouch+ADS already converged the base circle, that
     *  state stays far more accurate than any other (time the
     *  shot at the bottom of the pulse for the original size).
     *  The pulse lives in currentSpreadDeg, shared by the client
     *  drawing and the server shot, so the circle on screen is
     *  still where the bullet can land at that moment. */
    public static final float BULLET_CIRCLE_PULSE_PERIOD_TICKS = 40.0F;
    public static final float BULLET_CIRCLE_PULSE_BASE_EXTRA = 0.6F;
    public static final float BULLET_CIRCLE_PULSE_MOVE_EXTRA = 1.4F;
    public static final float BULLET_CIRCLE_PULSE_MAX_EXTRA = 2.6F;
    /** Sniper crouch+ADS pulse cap: original size .. x2.0. */
    public static final float BULLET_CIRCLE_PULSE_SNIPER_EXTRA = 1.0F;

    /** fix250: ADS spread multiplier, flat for every scope type
     *  (was HIGH x0.18 / DOT x0.28 / IRON x0.35, which made the
     *  circle smaller on scoped guns). Attachment bonuses below
     *  still apply on top. */
    public float adsSpreadFactor() {
        return 0.35F;
    }

    public float adsSpreadFactor(ItemStack stack) {
        float factor = 0.35F;
        if (EquipmentData.optic(stack) != null) {
            factor *= 0.92F;
        }
        if (EquipmentData.hasAttachment(stack, "tactical_stock")) {
            factor *= 0.94F;
        }
        return factor;
    }

    private final GunClass gunClass;
    private final ActionType actionType;
    private final float damage;
    private final int intervalTicks;
    private final float spreadDeg;
    private final int pellets;
    private final double range;
    private final String ammoId;

    private static final Map<UUID, Long> LAST_SHOT = new ConcurrentHashMap<>();

    // ---- fix329: 二丁拳銃 (dual pistols) ----
    /** Alternating-shot interval of the dual-pistol special motion. */
    public static final int DUAL_PISTOL_INTERVAL_TICKS = 3;
    /** Damage bonus per dual-pistol special shot (user spec: +1). */
    public static final float DUAL_PISTOL_DAMAGE_BONUS = 1.0F;
    /** How long one left-click input (hold tick or one mash click)
     *  keeps the special motion alive. Holding refreshes it every
     *  tick; mashing clicks refreshes it per click, so either input
     *  keeps the alternating fire going while the motion runs.
     *  Letting go (no input for this long) ends the motion with
     *  whatever rounds are left still loaded. */
    private static final long DUAL_PISTOL_INPUT_LEASE_TICKS = 7L;

    private static class DualPistolState {
        final ItemStack mainStack;
        final ItemStack offStack;
        final ServerLevel level;
        long lastInputTick;
        long nextShotTick;
        boolean nextMain = true;
        boolean breathHeld;
        int shotsLeft;

        DualPistolState(ItemStack mainStack, ItemStack offStack,
                        ServerLevel level, long now, int shotsLeft) {
            this.mainStack = mainStack;
            this.offStack = offStack;
            this.level = level;
            this.lastInputTick = now;
            this.nextShotTick = now;
            this.shotsLeft = shotsLeft;
        }
    }

    private static final Map<UUID, DualPistolState> DUAL_PISTOLS =
            new ConcurrentHashMap<>();

    /** True for a handgun （ピストル) stack. */
    public static boolean isHandgun(ItemStack stack) {
        return stack.getItem() instanceof GunItem gun
                && gun.gunClass == GunClass.HANDGUN;
    }

    /** True for a light-blade （光剣) stack. */
    public static boolean isLightblade(ItemStack stack) {
        return stack.getItem() instanceof GunItem gun
                && gun.gunClass == GunClass.LIGHTBLADE;
    }

    /** fix329: 二丁拳銃 -- a handgun in each hand. */
    public static boolean isDualPistols(Player player) {
        return player != null && isHandgun(player.getMainHandItem())
                && isHandgun(player.getOffhandItem());
    }

    /** fix474: fixed crouch and prone both steady the gun
     *  (prone is the SWIMMING pose on land, so isCrouching alone
     *  would miss it and prone would sway like standing). */
    static boolean crouchSteady(Player player) {
        return player.isCrouching()
                || com.example.saomod.ability.MovementManager
                        .proneSteady(player);
    }

    /** fix488: shotgun-only posture split for the bullet circle
     *  (A plan: standing and crouching are not very stable, prone
     *  is about good enough to hit). Prone is the forced SWIMMING
     *  pose on land, which a gun slide also uses, so prone only
     *  counts at crawl speed -- a fast slide reads as standing
     *  and keeps the full movement penalty. Airborne crouch also
     *  reads as standing. Other guns keep crouchSteady as-is. */
    private enum ShotgunPosture { STANDING, CROUCHING, PRONE }

    private ShotgunPosture shotgunPosture(Player player) {
        if (!player.onGround()) {
            return ShotgunPosture.STANDING;
        }
        if (com.example.saomod.ability.MovementManager
                        .proneSteady(player)
                && player.getDeltaMovement().horizontalDistance()
                        < 0.16) {
            return ShotgunPosture.PRONE;
        }
        if (player.isCrouching()) {
            return ShotgunPosture.CROUCHING;
        }
        return ShotgunPosture.STANDING;
    }

    /** fix488: true for a shotgun stack's gun (client line gate). */
    public boolean isShotgun() {
        return gunClass == GunClass.SHOTGUN;
    }

    /** fix329: 光剣 (main) + ピストル (offhand), the X special. */
    public static boolean isLightbladePistol(Player player) {
        return player != null && isLightblade(player.getMainHandItem())
                && isHandgun(player.getOffhandItem());
    }

    /** fix329: may this offhand gun stay in the offhand? Only
     *  pistols may be dual-wielded as guns: a sniper / assault
     *  rifle (or any other non-pistol gun) in the offhand is not
     *  allowed, and neither is a pistol paired with a non-pistol
     *  gun in the main hand. Light blades count as swords, so
     *  光剣 + ピストル (and a light blade in the offhand) is fine. */
    public static boolean offhandGunAllowed(Player player) {
        ItemStack off = player.getOffhandItem();
        if (!(off.getItem() instanceof GunItem offGun)) {
            return true; // not a gun at all
        }
        if (offGun.gunClass == GunClass.LIGHTBLADE) {
            return true;
        }
        if (offGun.gunClass != GunClass.HANDGUN) {
            return false;
        }
        ItemStack main = player.getMainHandItem();
        return !(main.getItem() instanceof GunItem mainGun)
                || mainGun.gunClass == GunClass.HANDGUN
                || mainGun.gunClass == GunClass.LIGHTBLADE;
    }

    /** fix329: stop the dual-pistol special motion (reload / swap). */
    public static void cancelDualPistols(UUID playerId) {
        DUAL_PISTOLS.remove(playerId);
    }


    /** fix21 server-side breath-hold cap: the client reports breathHeld,
     *  but the benefit window is enforced here -- at most ~100 ticks
     *  (5 s) of steadied shots, then an ~80 tick recovery before the
     *  next window. Values: {windowStartTick, readyTick}. */
    private static final Map<UUID, long[]> BREATH = new ConcurrentHashMap<>();

    private static boolean breathBenefit(ServerPlayer player, boolean reported) {
        long now = player.serverLevel().getGameTime();
        long[] state = BREATH.get(player.getUUID());
        if (!reported) {
            if (state != null && now - state[0] > 20) {
                BREATH.remove(player.getUUID()); // released: reset window
            }
            return false;
        }
        if (state == null) {
            BREATH.put(player.getUUID(), new long[]{now, 0L});
            return true;
        }
        if (now < state[1]) {
            return false; // still recovering
        }
        if (now - state[0] > 100) {
            state[1] = now + 80;
            state[0] = state[1];
            return false;
        }
        return true;
    }

    /** fix12: a reload belongs to one specific stack in one slot.
     *  Switching/dropping that gun cancels it instead of completing the
     *  reload (with the wrong ammo) on whatever gun is held later. */
    /** fix329: secondStack is the queued other pistol of a
     *  二丁拳銃 reload (reloads right after the first), or null. */
    private record ReloadState(long doneTick, int slot, ItemStack stack,
                               ItemStack secondStack) {}

    private static final Map<UUID, ReloadState> RELOADS = new ConcurrentHashMap<>();

    /** fix12: forget per-player gun state (logout). Game-time stamps from
     *  one world must not block shooting/reloading in the next. */
    public static void clearPlayer(UUID playerId) {
        ADS.remove(playerId);
        LAST_SHOT.remove(playerId);
        RELOADS.remove(playerId);
        BREATH.remove(playerId);
        DUAL_PISTOLS.remove(playerId);
    }

    /** fix12: forget all gun state (server stop). */
    public static void clearAll() {
        ADS.clear();
        LAST_SHOT.clear();
        RELOADS.clear();
        BREATH.clear();
        DUAL_PISTOLS.clear();
    }

    public GunItem(Properties properties, GunClass gunClass, float damage, int intervalTicks,
                   float spreadDeg, int pellets, double range, String ammoId) {
        this(properties, gunClass, defaultAction(gunClass), damage,
                intervalTicks, spreadDeg, pellets, range, ammoId);
    }

    /** fix306: explicit action type (semi-auto snipers etc.). */
    public GunItem(Properties properties, GunClass gunClass,
                   ActionType actionType, float damage, int intervalTicks,
                   float spreadDeg, int pellets, double range, String ammoId) {
        super(properties);
        this.gunClass = gunClass;
        this.actionType = actionType;
        this.damage = damage;
        this.intervalTicks = Math.max(1, intervalTicks);
        this.spreadDeg = spreadDeg;
        this.pellets = pellets;
        this.range = range;
        this.ammoId = ammoId;
    }

    /** fix306: class-default action type. */
    private static ActionType defaultAction(GunClass gunClass) {
        return switch (gunClass) {
            case SHOTGUN -> ActionType.PUMP;
            case SNIPER, ANTIMATERIEL -> ActionType.BOLT;
            // fix494: auto classes are full-auto (hold to fire).
            case SMG, ASSAULT_RIFLE, BATTLE_RIFLE, LMG ->
                    ActionType.FULL_AUTO;
            default -> ActionType.SEMI_AUTO;
        };
    }

    /** fix494: true for full-auto guns (SMG/AR/BR/LMG): holding
     *  left click fires continuously at intervalTicks. */
    public boolean isFullAuto() {
        return actionType == ActionType.FULL_AUTO;
    }

    public GunClass gunClass() {
        return gunClass;
    }

    /** fix306: ボルト/レバー/ポンプ/セミオート. */
    public ActionType actionType() {
        return actionType;
    }

    /** fix258: Japanese gun category name for display. */
    public String categoryLabel() {
        return gunClass.label();
    }

    /** Registered damage (for LIGHTBLADE this is its melee damage, fix13). */
    public float gunDamage() {
        return damage;
    }

    /** Damage with attachments. fix487: guns take no plus
     *  enhancement (light blades are melee: their plus level
     *  applies in ModEvents, not here). */
    public float gunDamage(ItemStack stack) {
        float result = damage;
        if (EquipmentData.hasAttachment(stack, "suppressor")) {
            result *= 0.97F;
        }
        return result;
    }

    public int intervalTicks() {
        return intervalTicks;
    }

    /** Effective range in blocks. */
    public double range() {
        return range;
    }

    /** fix171: range with attachments fitted. */
    public double range(ItemStack stack) {
        double result = range;
        GunOptic optic = EquipmentData.optic(stack);
        if (optic != null && optic.maxMagnification() >= 3) {
            result *= 1.10;
        }
        if (EquipmentData.hasAttachment(stack, "suppressor")) {
            result *= 0.95;
        }
        return result;
    }

    /** Magazine size by class (placeholder). */
    public int magazineSize() {
        return switch (gunClass) {
            case HANDGUN -> 12;
            case SMG -> 32;
            case ASSAULT_RIFLE -> 30;
            case BATTLE_RIFLE -> 20;
            case SNIPER, ANTIMATERIEL -> 5;
            // fix255: 36 rounds = 6 shots x 6 pellets.
            case SHOTGUN -> 36;
            case LMG -> 100;
            case GRENADE_LAUNCHER -> 6;
            case LIGHTBLADE -> 0;
        };
    }

    /** fix171: magazine size with attachments fitted. */
    public int magazineSize(ItemStack stack) {
        int size = magazineSize();
        if (size > 0
                && EquipmentData.hasAttachment(stack, "extended_magazine")) {
            size = (int) Math.ceil(size * 1.5);
        }
        return size;
    }

    /** Reload duration in ticks by class. fix306: rifles 2 s
     *  (40 ticks), pistols 0.5 s (10 ticks) per user spec;
     *  SMG stays 2 s, shotgun/LMG/grenade keep their longer
     *  placeholder times. The client reload motion runs for
     *  exactly this long. */
    public int reloadTicks() {
        return switch (gunClass) {
            case HANDGUN -> 10;
            case SMG, ASSAULT_RIFLE, BATTLE_RIFLE, SNIPER,
                    ANTIMATERIEL -> 40;
            case SHOTGUN -> 50;
            case GRENADE_LAUNCHER -> 60;
            case LMG -> 90;
            case LIGHTBLADE -> 0;
        };
    }

    /** Reload duration with attachments (fix487: no plus
     *  enhancement on guns). */
    public int reloadTicks(ItemStack stack) {
        float factor = 1.0F;
        if (EquipmentData.hasAttachment(stack, "quickdraw_magazine")) {
            factor *= 0.70F;
        }
        if (EquipmentData.hasAttachment(stack, "extended_magazine")) {
            factor *= 1.10F;
        }
        if (EquipmentData.hasAttachment(stack, "lightweight_stock")) {
            factor *= 0.90F;
        }
        return Math.max(5, Math.round(reloadTicks() * factor));
    }

    /** Camera recoil kick in degrees per shot (placeholder, client). */
    public float recoilDeg() {
        return switch (gunClass) {
            case HANDGUN -> 1.2F;
            case SMG -> 0.7F;
            case ASSAULT_RIFLE -> 0.9F;
            case BATTLE_RIFLE -> 1.4F;
            case SNIPER -> 3.0F;
            case ANTIMATERIEL -> 4.5F;
            case SHOTGUN -> 2.5F;
            case LMG -> 0.6F;
            case GRENADE_LAUNCHER -> 2.0F;
            case LIGHTBLADE -> 0.0F;
        };
    }

    /** Recoil with attachments (client kick; fix487: no plus
     *  enhancement on guns). */
    public float recoilDeg(ItemStack stack) {
        float factor = 1.0F;
        if (EquipmentData.hasAttachment(stack, "compensator")) {
            factor *= 0.70F;
        }
        if (EquipmentData.hasAttachment(stack, "vertical_grip")) {
            factor *= 0.82F;
        }
        if (EquipmentData.hasAttachment(stack, "tactical_stock")) {
            factor *= 0.85F;
        }
        if (EquipmentData.hasAttachment(stack, "suppressor")) {
            factor *= 0.90F;
        }
        return recoilDeg() * factor;
    }

    /** Rounds currently in the magazine (no NBT tag = full, placeholder). */
    public static int magazineOf(ItemStack stack) {
        if (stack.getItem() instanceof GunItem gun) {
            return stack.hasTag() && stack.getTag().contains("Magazine")
                    ? stack.getTag().getInt("Magazine")
                    : gun.magazineSize(stack);
        }
        return 0;
    }

    private static void setMagazine(ItemStack stack, int rounds) {
        stack.getOrCreateTag().putInt("Magazine", Math.max(0, rounds));
    }

    /** fix487: light blades show the plus suffix in their
     *  name; guns never do (plus reads 0 for them). */
    @Override
    public Component getName(ItemStack stack) {
        return EquipmentData.withPlusName(stack, super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        // fix258: category first, for every gun incl. light blades.
        tooltip.add(Component.literal(gunClass.categoryLine()
                        + " / GGOシリーズ")
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal(gunClass.description())
                .withStyle(ChatFormatting.GRAY));
        // fix355: chosen skin (cosmetic, set in Customize).
        GunSkin skin = GunSkin.of(stack);
        if (skin != GunSkin.DEFAULT) {
            tooltip.add(Component.literal(
                    "スキン: " + skin.displayLabel())
                    .withStyle(skin.rare ? ChatFormatting.GOLD
                            : ChatFormatting.LIGHT_PURPLE));
        }
        if (gunClass != GunClass.LIGHTBLADE) {
            // fix306: action type + reload time (rifle 2 s /
            // pistol 0.5 s base; attachments modify it).
            tooltip.add(Component.literal(
                    "作動方式: " + actionType.label()
                            + (isFullAuto()
                                    ? "（左長押し連射・約"
                                            + String.format("%.1f",
                                                    20.0F / intervalTicks)
                                            + "発/秒）"
                                    : "")
                            + "（リロード "
                            + String.format("%.1f",
                                    reloadTicks(stack) / 20.0F)
                            + "秒）")
                    .withStyle(ChatFormatting.GRAY));
            GunOptic optic = EquipmentData.optic(stack);
            tooltip.add(Component.literal(
                    "照準器: " + (optic == null
                            ? "アイアンサイト（デフォルト）"
                            : optic.label())
                            + (EquipmentData.isHecateII(stack)
                                    ? "（全アタッチメント固定・外せない）"
                                    : ""))
                    .withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.literal(
                    "弾倉: " + magazineOf(stack) + " / " + magazineSize(stack)
                            + "（ADSキー=構え/倍率切替（設定で切り替え/長押し）"
                            + " / 左クリック=射撃 / R=リロード"
                            + (optic != null
                                    && optic.maxMagnification() >= 2
                                    ? " / Shift=息止め" : "")
                            + "）"));
            if (gunClass == GunClass.SHOTGUN) {
                tooltip.add(Component.literal(
                        "ショットガン: 1射撃で" + pellets + "発消費・"
                                + pellets + "ペレット同時射出"
                                + "（各ペレット判定・距離で威力減衰）"));
            }
            if (gunClass == GunClass.HANDGUN) {
                tooltip.add(Component.literal(
                        "ピストルのみオフハンド可：両手ピストルで二丁拳銃"
                                + "（左長押し／連打で交互連射・威力+1・ADS不可）"
                                + "／光剣+オフハンドでX特殊モーション")
                        .withStyle(ChatFormatting.GOLD));
            }
            // fix487: guns show no plus value (old values are
            // invalid); only light blades carry one, below.
            var attachments = EquipmentData.attachments(stack);
            if (!attachments.isEmpty()) {
                StringBuilder line = new StringBuilder("アタッチメント: ");
                for (int i = 0; i < attachments.size(); i++) {
                    if (i > 0) {
                        line.append(" / ");
                    }
                    line.append(attachments.get(i).getDescription()
                            .getString());
                }
                tooltip.add(Component.literal(line.toString()));
            }
        } else {
            // fix487: light blades are melee weapons and take a
            // plus level like swords.
            Component plus = EquipmentData.plusTooltipLine(stack);
            if (plus != null) {
                tooltip.add(plus);
            }
            // fix331: solo light blade right-click = spin dive;
            // with an offhand pistol X runs the special motion.
            tooltip.add(Component.literal(
                    "単体: 右クリック長押しで頭から回転して突っ込む"
                            + "／オフハンドピストルでX特殊モーション")
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (gunClass == GunClass.LIGHTBLADE) {
            return chargeUse(level, player, hand);
        }
        // fix385: 二丁拳銃はADS不可能 -- both hands are busy, so
        // right-click hold never starts the ADS use state (either
        // hand: the offhand pistol's use() lands here too).
        if (isDualPistols(player)) {
            return InteractionResultHolder.fail(stack);
        }
        // fix476: scoped guns cannot ADS while sprinting (iron
        // sights can). The client normally intercepts the ADS
        // key and reports the stage; this is the vanilla path.
        if (hand == InteractionHand.MAIN_HAND
                && EquipmentData.optic(stack) != null
                && player.isSprinting()) {
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        // fix99: guns ADS with a dedicated two-handed pose (right hand
        // grip + left hand support, client/GunAdsPose) instead of the
        // bow pose. NONE lets PlayerRenderer fall through to the
        // IClientItemExtensions arm pose, and first person uses the
        // plain arm transform that ClientSetup offsets per ADS blend.
        // Light blades keep the bow charge pose.
        return gunClass == GunClass.LIGHTBLADE
                ? UseAnim.BOW : UseAnim.NONE;
    }

    /** fix99: client-only arm pose (see GunAdsPose). This method is
     *  only invoked on the client, so the client class referenced in
     *  its body is never loaded on a dedicated server. */
    @Override
    public void initializeClient(
            Consumer<net.minecraftforge.client.extensions.common
                    .IClientItemExtensions> consumer) {
        consumer.accept(new com.example.saomod.client.GunAdsPose());
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (gunClass == GunClass.LIGHTBLADE) {
            chargeReleaseUsing(stack, level, entity, timeLeft);
        }
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingTicks) {
        if (gunClass == GunClass.LIGHTBLADE) {
            chargeOnUseTick(level, entity, stack, remainingTicks);
            return;
        }
        // fix385: became 二丁拳銃 mid-ADS (offhand swap): drop
        // the ADS use state at once, dual pistols cannot ADS.
        if (entity instanceof Player player && isDualPistols(player)) {
            player.stopUsingItem();
            return;
        }
        // fix476: sprinting with an optic fitted drops ADS at
        // once (server state too, not just the pose).
        if (entity instanceof ServerPlayer serverPlayer
                && EquipmentData.optic(stack) != null
                && serverPlayer.isSprinting()) {
            cancelAds(serverPlayer);
            serverPlayer.stopUsingItem();
            return;
        }
        // Right-click hold = ADS. Firing is left-click
        // (FirePacket -> tryFire). fix231: the 弾道予測線 is a
        // client-side line drawn after firing (ClientSetup), not
        // while aiming and not server particles.
    }

    /** Left-click fire request (server): interval, reload, magazine.
     *  {@code breathHeld} is the client's scope breath-hold report; the
     *  server only honours it while actually ADS with a scope fitted,
     *  and only as a spread reduction (stamina itself is client-side,
     *  placeholder). */
    /** fix41: アニヒレート・レイ transformed by 心意 (ソルス): infinite
     *  ammo, no interval cooldown, damage 50. Tag set by AbilityManager. */
    public static final String SOLUS_TAG = "saomod_solus_hecate";

    public static boolean isSolus(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean(SOLUS_TAG);
    }

    /** fix494: shot-interval gate. A missing entry is ready, and
     *  a timestamp in the future (level clock moved backwards:
     *  world/server change while LAST_SHOT survived) is ready
     *  too -- the old getOrDefault(-1000) subtraction stayed
     *  negative there and blocked fire until the clock caught
     *  up. */
    private static boolean shotCooldownReady(UUID playerId, long now,
                                             int interval) {
        Long last = LAST_SHOT.get(playerId);
        return last == null || now < last || now - last >= interval;
    }

    public void tryFire(ServerPlayer player, boolean breathHeld) {
        if (gunClass == GunClass.LIGHTBLADE
                || !player.isAlive() || player.isSpectator()
                || player.getMainHandItem().getItem() != this) {
            return;
        }
        // fix496: shooting from a moving rental vehicle. The
        // buggy passenger may fire anything; its driver only
        // when stopped. Bike / mech-horse riders keep one hand
        // on the bars / reins: HG and SMG only while moving.
        if (player.getVehicle() instanceof com.example.saomod
                .entity.VehicleEntity vehicle
                && Math.abs(vehicle.speedPerSecond()) > 1.5F
                && vehicle.isDriver(player)
                && (vehicle.kind() == com.example.saomod.entity
                                .VehicleEntity.Kind.BUGGY
                        || (gunClass != GunClass.HANDGUN
                                && gunClass != GunClass.SMG))) {
            return;
        }
        // fix329: 二丁拳銃 -- left-click hold (or mashing clicks)
        // runs the alternating special motion instead of plain
        // main-hand fire.
        if (isDualPistols(player)) {
            tryDualPistolFire(player, breathHeld);
            return;
        }
        ItemStack stack = player.getMainHandItem();
        boolean solus = isSolus(stack);
        long now = player.serverLevel().getGameTime();
        // Solus: no cooldown per spec, but a 2-tick server floor stops
        // packet-spam from firing many 50-damage shots in one tick.
        if (!shotCooldownReady(player.getUUID(), now,
                solus ? 2 : intervalTicks)) {
            return;
        }
        if (!solus && isReloading(player)) {
            return;
        }
        int mag = magazineOf(stack);
        if (mag <= 0 && !player.isCreative() && !solus) {
            LAST_SHOT.put(player.getUUID(), now);
            player.serverLevel().playSound(null, player.blockPosition(),
                    SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.5F, 1.6F);
            player.displayClientMessage(
                    Component.literal("弾倉が空（Rでリロード）"), true);
            return;
        }
        LAST_SHOT.put(player.getUUID(), now);
        // fix255: a shotgun trigger pull consumes one round per
        // pellet and fires that many pellets. A partly loaded
        // magazine fires only as many pellets as rounds left.
        int pelletsToFire = pellets;
        if (!player.isCreative() && !solus) {
            pelletsToFire = Math.min(pellets, mag);
            setMagazine(stack, mag - pelletsToFire);
        }
        AdsState adsState = adsState(player, stack);
        boolean ads = adsState != null;
        int aimTicks = ads ? (int) Math.max(0L,
                now - adsState.startTick()) : 0;
        GunOptic optic = EquipmentData.optic(stack);
        fire(player, stack, InteractionHand.MAIN_HAND, aimTicks, ads,
                pelletsToFire, ads && optic != null
                        && adsState.magnification() >= 2
                        && breathBenefit(player, breathHeld),
                0.0F, null);
        if (!solus) {
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(InteractionHand.MAIN_HAND));
        }
    }

    /** R reload request (server): timed, then ammo items -> magazine.
     *  fix329: 二丁拳銃 reloads both pistols one after the other
     *  (main first, then the offhand), and 光剣 + offhand pistol
     *  reloads the offhand pistol. Each pistol keeps its own ammo
     *  type, so a pistol with no matching ammo is skipped. */
    public void tryReload(ServerPlayer player) {
        if (isReloading(player)) {
            return;
        }
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        java.util.List<ItemStack> queue = new java.util.ArrayList<>();
        if (isDualPistols(player)) {
            queue.add(main);
            queue.add(off);
        } else if (main.getItem() instanceof GunItem mainGun
                && mainGun.gunClass != GunClass.LIGHTBLADE) {
            queue.add(main);
        } else if (isLightbladePistol(player)) {
            queue.add(off);
        } else {
            return;
        }
        queue.removeIf(stack -> {
            GunItem gun = (GunItem) stack.getItem();
            return magazineOf(stack) >= gun.magazineSize(stack);
        });
        if (queue.isEmpty()) {
            player.displayClientMessage(Component.literal("弾倉は満タン"), true);
            return;
        }
        if (!player.isCreative()) {
            queue.removeIf(stack ->
                    ((GunItem) stack.getItem()).countAmmo(player) <= 0);
            if (queue.isEmpty()) {
                player.displayClientMessage(
                        Component.literal("弾薬がない"), true);
                return;
            }
        }
        cancelDualPistols(player.getUUID());
        // fix476: reload start cancels ADS (both modes).
        cancelAds(player);
        ItemStack first = queue.get(0);
        GunItem firstGun = (GunItem) first.getItem();
        RELOADS.put(player.getUUID(), new ReloadState(
                player.serverLevel().getGameTime()
                        + firstGun.reloadTicks(first),
                player.getInventory().selected, first,
                queue.size() > 1 ? queue.get(1) : null));
        player.serverLevel().playSound(null, player.blockPosition(),
                SoundEvents.CROSSBOW_LOADING_MIDDLE, SoundSource.PLAYERS, 0.7F, 1.1F);
        player.displayClientMessage(Component.literal(
                queue.size() > 1 ? "リロード中…（二丁拳銃）" : "リロード中…"), true);
    }

    private boolean isReloading(ServerPlayer player) {
        ReloadState reload = RELOADS.get(player.getUUID());
        if (reload == null) {
            return false;
        }
        if (!reloadStackHeld(player, reload)) {
            RELOADS.remove(player.getUUID()); // switched/dropped: cancel
            return false;
        }
        return player.serverLevel().getGameTime() < reload.doneTick();
    }

    /** fix329: the reloading stack must still be in a hand (main
     *  phase also keeps its hotbar slot; offhand phase is the
     *  offhand pistol of 二丁拳銃 / 光剣+ピストル). */
    private static boolean reloadStackHeld(ServerPlayer player,
                                           ReloadState reload) {
        if (player.getOffhandItem() == reload.stack()) {
            return true;
        }
        return player.getMainHandItem() == reload.stack()
                && player.getInventory().selected == reload.slot()
                && player.getInventory().getItem(reload.slot())
                        == reload.stack();
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity,
                              int slotId, boolean isSelected) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) {
            return;
        }
        ReloadState reload = RELOADS.get(player.getUUID());
        if (reload == null || reload.stack() != stack) {
            return;
        }
        if (!reloadStackHeld(player, reload)) {
            RELOADS.remove(player.getUUID()); // switched away: cancel
            return;
        }
        if (level.getGameTime() >= reload.doneTick()) {
            GunItem gun = (GunItem) stack.getItem();
            int need = gun.magazineSize(stack) - magazineOf(stack);
            int loaded = player.isCreative()
                    ? need : gun.consumeAmmo(player, need);
            setMagazine(stack, magazineOf(stack) + loaded);
            level.playSound(null, player.blockPosition(),
                    SoundEvents.CROSSBOW_LOADING_END, SoundSource.PLAYERS, 0.8F, 1.2F);
            ItemStack second = reload.secondStack();
            if (second != null
                    && (player.getOffhandItem() == second
                            || player.getMainHandItem() == second)
                    && second.getItem() instanceof GunItem secondGun
                    && magazineOf(second) < secondGun.magazineSize(second)
                    && (player.isCreative()
                            || secondGun.countAmmo(player) > 0)) {
                // fix329: 二丁拳銃 -- the other pistol reloads next.
                RELOADS.put(player.getUUID(), new ReloadState(
                        level.getGameTime() + secondGun.reloadTicks(second),
                        player.getInventory().selected, second, null));
                player.displayClientMessage(Component.literal(
                        "装填完了: " + magazineOf(stack) + " / "
                                + gun.magazineSize(stack)
                                + "（もう片方リロード中…）"), true);
            } else {
                RELOADS.remove(player.getUUID());
                player.displayClientMessage(Component.literal(
                        "装填完了: " + magazineOf(stack) + " / "
                                + gun.magazineSize(stack)), true);
            }
        }
    }

    // ---- fix329: 二丁拳銃 special motion ----

    /** Left-click input while dual-wielding pistols: starts the
     *  alternating special motion, or (already running) refreshes
     *  its input lease. Mashing clicks therefore keeps it going
     *  exactly like holding, and extra clicks never reset the
     *  alternation or the timing. The motion fires one round at a
     *  time, alternating hands, for as many rounds as were loaded
     *  in both pistols when it started (damage +1 per shot). */
    private void tryDualPistolFire(ServerPlayer player,
                                   boolean breathHeld) {
        long now = player.serverLevel().getGameTime();
        if (isReloading(player)) {
            return;
        }
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        DualPistolState state = DUAL_PISTOLS.get(player.getUUID());
        if (state != null && state.mainStack == main
                && state.offStack == off
                && state.level == player.serverLevel()) {
            state.lastInputTick = now;
            state.breathHeld = breathHeld;
            return;
        }
        int loaded = magazineOf(main) + magazineOf(off);
        if (loaded <= 0 && !player.isCreative()) {
            if (shotCooldownReady(player.getUUID(), now,
                    DUAL_PISTOL_INTERVAL_TICKS)) {
                LAST_SHOT.put(player.getUUID(), now);
                player.serverLevel().playSound(null, player.blockPosition(),
                        SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS,
                        0.5F, 1.6F);
                player.displayClientMessage(
                        Component.literal("弾倉が空（Rでリロード）"), true);
            }
            return;
        }
        int shots = loaded > 0 ? loaded
                : ((GunItem) main.getItem()).magazineSize(main)
                        + ((GunItem) off.getItem()).magazineSize(off);
        state = new DualPistolState(main, off, player.serverLevel(),
                now, shots);
        state.breathHeld = breathHeld;
        DUAL_PISTOLS.put(player.getUUID(), state);
        player.displayClientMessage(Component.literal(
                "二丁拳銃！（左長押し／連打で交互連射・威力+1）"), true);
        tickDualPistolState(player, state, now);
    }

    /** Server tick for the dual-pistol motion (called from
     *  GunHands' player tick). Ends when the loaded rounds are
     *  spent, the input lease lapses (released and not mashing),
     *  either pistol is swapped away, or a reload starts. */
    public static void tickDualPistols(ServerPlayer player) {
        DualPistolState state = DUAL_PISTOLS.get(player.getUUID());
        if (state == null) {
            return;
        }
        long now = player.serverLevel().getGameTime();
        if (!player.isAlive() || player.isSpectator()
                || player.serverLevel() != state.level
                || player.getMainHandItem() != state.mainStack
                || player.getOffhandItem() != state.offStack
                || !isDualPistols(player)
                || now - state.lastInputTick
                        > DUAL_PISTOL_INPUT_LEASE_TICKS) {
            DUAL_PISTOLS.remove(player.getUUID());
            return;
        }
        tickDualPistolState(player, state, now);
    }

    private static void tickDualPistolState(ServerPlayer player,
                                            DualPistolState state,
                                            long now) {
        if (now < state.nextShotTick || state.shotsLeft <= 0) {
            if (state.shotsLeft <= 0) {
                DUAL_PISTOLS.remove(player.getUUID());
            }
            return;
        }
        // Alternate hands, skipping a pistol that has run dry.
        InteractionHand hand = state.nextMain
                ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isCreative() && magazineOf(stack) <= 0) {
            hand = hand == InteractionHand.MAIN_HAND
                    ? InteractionHand.OFF_HAND
                    : InteractionHand.MAIN_HAND;
            stack = player.getItemInHand(hand);
            if (magazineOf(stack) <= 0) {
                DUAL_PISTOLS.remove(player.getUUID());
                return;
            }
        }
        GunItem gun = (GunItem) stack.getItem();
        // fix385: 二丁拳銃はADS不可能 -- dual-pistol shots never
        // get the ADS spread/aim benefit, even if a stale use
        // state somehow survived.
        boolean ads = false;
        int aimTicks = 0;
        if (!gun.firePistolShot(player, hand,
                DUAL_PISTOL_DAMAGE_BONUS, null, aimTicks, ads,
                state.breathHeld)) {
            DUAL_PISTOLS.remove(player.getUUID());
            return;
        }
        state.shotsLeft--;
        state.nextMain = hand != InteractionHand.MAIN_HAND;
        state.nextShotTick = now + DUAL_PISTOL_INTERVAL_TICKS;
        if (state.shotsLeft <= 0) {
            DUAL_PISTOLS.remove(player.getUUID());
        }
    }

    /** fix329: one handgun shot from the given hand (dual-pistol
     *  alternation and the 光剣+ピストル X combo's 3 shots).
     *  Consumes one loaded round outside creative; damage is the
     *  pistol's damage plus {@code damageBonus}. With a target the
     *  shot is aimed at it (tight spread, the combo rushes the
     *  opponent); without one it follows the bullet circle like a
     *  normal shot. Returns false when the pistol is empty. */
    public boolean firePistolShot(ServerPlayer player,
                                  InteractionHand hand,
                                  float damageBonus,
                                  LivingEntity target) {
        return firePistolShot(player, hand, damageBonus, target,
                0, false, false);
    }

    private boolean firePistolShot(ServerPlayer player,
                                   InteractionHand hand,
                                   float damageBonus,
                                   LivingEntity target,
                                   int aimTicks, boolean ads,
                                   boolean breathHeld) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() != this || gunClass != GunClass.HANDGUN) {
            return false;
        }
        int mag = magazineOf(stack);
        if (mag <= 0 && !player.isCreative()) {
            return false;
        }
        if (!player.isCreative()) {
            setMagazine(stack, mag - 1);
        }
        LAST_SHOT.put(player.getUUID(),
                player.serverLevel().getGameTime());
        GunOptic optic = EquipmentData.optic(stack);
        fire(player, stack, hand, aimTicks, ads, 1,
                ads && optic != null && optic.maxMagnification() >= 2
                        && breathBenefit(player, breathHeld),
                damageBonus, target);
        stack.hurtAndBreak(1, player,
                p -> p.broadcastBreakEvent(hand));
        return true;
    }

    /** Bullet-circle spread: shrinks while aiming still, expands while moving. */
    public float currentSpreadDeg(Player player, int usedTicks) {
        return currentSpreadDeg(player, usedTicks, player.isUsingItem());
    }

    /** As above; ADS shrinks the circle faster and cuts spread by a
     *  flat x0.35 for every gun/scope (fix250). The client bullet
     *  circle uses this same method, so the circle the player sees
     *  inside the scope matches the server spread. */
    public float currentSpreadDeg(Player player, int usedTicks, boolean ads) {
        return currentSpreadDeg(player, usedTicks, ads, false);
    }

    public float currentSpreadDeg(Player player, int usedTicks, boolean ads,
                                  boolean breathHeld) {
        return currentSpreadDeg(player, player.getMainHandItem(),
                usedTicks, ads, breathHeld);
    }

    /** fix171: spread with the fitted attachments + enhancement of
     *  the given stack (client circle and server shot share this). */
    public float currentSpreadDeg(Player player, ItemStack stack,
                                  int usedTicks, boolean ads,
                                  boolean breathHeld) {
        return currentSpreadDeg(player, stack, usedTicks, ads,
                breathHeld, player.tickCount);
    }

    /** fix252: as above, with the pulse clock given explicitly --
     *  the client passes tickCount + partialTick so the circle
     *  pulses smoothly per frame, the server passes tickCount;
     *  both evaluate the same sine, so they agree. */
    public float currentSpreadDeg(Player player, ItemStack stack,
                                  int usedTicks, boolean ads,
                                  boolean breathHeld,
                                  double pulseTimeTicks) {
        // fix22: guns are weakened through handling, not stats -- damage /
        // range / interval are untouched, but moving (especially sprinting
        // or airborne) blows the bullet circle up and stops it shrinking,
        // while standing still / sneaking / ADS / breath-hold converge it.
        double speed = player.getDeltaMovement().horizontalDistance();
        float moveAmp = movementAmp(player, ads, breathHeld);
        // fix488: shotgun posture (null for every other gun).
        ShotgunPosture sgPosture = gunClass == GunClass.SHOTGUN
                ? shotgunPosture(player) : null;
        float aimFloor = ads ? 0.12F : 0.25F;
        // Moving keeps the circle from settling to its minimum.
        // fix186: running keeps it wide open -- the floor rises
        // further and the movement term turns quadratic past walk
        // speed, so sprinting (and especially sprint-jumping) blows
        // the circle up far beyond the old linear scaling.
        aimFloor += Math.min(0.85F, moveAmp * 0.40F);
        float aimFactor = ads
                ? Math.max(aimFloor, 1.0F - usedTicks / 30.0F)
                : Math.max(aimFloor, 1.0F - usedTicks / 60.0F);
        float overWalk = Math.max(0.0F, moveAmp - 1.0F);
        float moveFactor = 1.0F + moveAmp * 1.5F
                + overWalk * overWalk * 1.2F;
        if (crouchSteady(player) && player.onGround()) {
            moveFactor *= 0.55F; // sneaking: steadier than standing
        }
        float factor = ads ? adsSpreadFactor(stack) : 1.0F;
        GunOptic optic = EquipmentData.optic(stack);
        if (ads && breathHeld && optic != null
                && optic.maxMagnification() >= 2) {
            // fix488: shotgun breath-hold is full effect only
            // prone; standing / crouching are only steadied a
            // little (A plan).
            factor *= sgPosture == null
                    || sgPosture == ShotgunPosture.PRONE
                    ? 0.5F : 0.85F;
        }
        // fix171 attachments (fix487: no plus enhancement).
        if (EquipmentData.hasAttachment(stack, "suppressor")) {
            factor *= 0.92F;
        }
        if (EquipmentData.hasAttachment(stack, "compensator")) {
            factor *= 1.05F;
        }
        if (EquipmentData.hasAttachment(stack, "vertical_grip")) {
            factor *= moveAmp > 0.3F ? 0.85F : 0.95F;
        }
        if (EquipmentData.hasAttachment(stack, "lightweight_stock")
                && moveAmp > 0.3F) {
            factor *= 0.94F;
        }
        if (EquipmentData.hasAttachment(stack, "bipod")) {
            // fix488: shotgun bipod is full effect only prone;
            // crouching gets a weakened benefit, standing keeps
            // the handling penalty (A plan).
            factor *= sgPosture != null
                    ? (sgPosture == ShotgunPosture.PRONE
                            && moveAmp < 0.3F ? 0.62F
                            : sgPosture == ShotgunPosture.CROUCHING
                                    && moveAmp < 0.3F ? 0.85F : 1.08F)
                    : crouchSteady(player) && player.onGround()
                            && moveAmp < 0.3F ? 0.62F : 1.08F;
        }
        // fix250: same base circle for every gun (see
        // BULLET_CIRCLE_BASE_SPREAD_DEG); the per-gun spreadDeg in
        // the data table no longer sizes the circle.
        // fix252: pulse -- the circle repeatedly expands from its
        // original size and shrinks back on a fixed cycle
        // (fix302: 2 seconds, was 1). The swing is large and grows with movement
        // (still up to x1.6, walking x3.0, sprinting x3.6);
        // ADS / breath-hold calm it. Fixed period keeps the
        // phase continuous when starting/stopping.
        // Exception: sniper (incl. anti-materiel) crouched + ADS
        // stays within original .. x2.0, so with the converged
        // crouch+ADS base circle it is the accurate state.
        boolean sniperCrouchAds = ads && crouchSteady(player)
                && player.onGround()
                && (gunClass == GunClass.SNIPER
                        || gunClass == GunClass.ANTIMATERIEL);
        float pulseExtra;
        if (sniperCrouchAds) {
            pulseExtra = BULLET_CIRCLE_PULSE_SNIPER_EXTRA;
        } else {
            pulseExtra = Math.min(BULLET_CIRCLE_PULSE_MAX_EXTRA,
                    BULLET_CIRCLE_PULSE_BASE_EXTRA
                            + moveAmp * BULLET_CIRCLE_PULSE_MOVE_EXTRA);
            // fix455: standing still / ADS sway more (user: running
            // is fine as-is, standing and ADS may wander more). A
            // still, non-crouching shooter gets a bigger pulse base
            // (x1.6 -> x2.1 peak) and ADS calms the pulse less
            // (x0.55 -> x0.8, so still ADS peaks x1.88 instead of
            // x1.33). Movement terms are untouched, so sprint /
            // hip-fire running feel is unchanged; crouching and
            // breath-hold stay the steady states, and the sniper
            // crouch+ADS exception above is unchanged.
            if (moveAmp < 0.15F && !breathHeld
                    && !crouchSteady(player)) {
                pulseExtra = Math.max(pulseExtra, 1.1F);
            }
            if (ads) {
                pulseExtra *= 0.8F;
            }
            if (breathHeld) {
                pulseExtra *= 0.35F;
            }
        }
        if (sgPosture != null && moveAmp < 0.15F) {
            // fix488 A plan pulse swing for a still shotgun, so
            // the stationary spread ranges land on the preview
            // table (hip 1.75-3.68 / 2.20-3.52 / 1.40-2.24,
            // ADS 0.60-1.10 / 0.50-0.85 / 0.30-0.45 deg).
            // Breath-hold calms it fully only prone.
            pulseExtra = ads
                    ? switch (sgPosture) {
                        case STANDING -> 0.8333F;
                        case CROUCHING -> 0.70F;
                        case PRONE -> 0.50F;
                    }
                    : switch (sgPosture) {
                        case STANDING -> 1.10F;
                        case CROUCHING, PRONE -> 0.60F;
                    };
            if (breathHeld) {
                pulseExtra *= sgPosture == ShotgunPosture.PRONE
                        ? 0.35F : 0.85F;
            }
        }
        double pulseWave = 0.5 + 0.5 * Math.sin(
                Math.PI * 2.0 * pulseTimeTicks
                        / BULLET_CIRCLE_PULSE_PERIOD_TICKS);
        float pulse = 1.0F + pulseExtra * (float) pulseWave;
        // Cap the total so a sprinting pulse peak cannot throw the
        // shot backwards off the screen (base sprint spread x3.6
        // would pass 100 deg); 40 deg is already screen-filling.
        // fix488 A plan: shotgun posture spread multiplier.
        // The generic formula gives a converged stationary
        // shotgun hip 1.75 / crouch=prone 0.9625 and ADS 0.294 /
        // crouch=prone 0.162 deg at the pulse bottom; these
        // multipliers move crouch / prone (and ADS standing) to
        // the preview table. Movement terms stay on top, so
        // walking / sprinting / air / slide still blow the
        // circle up from the posture base.
        float postureFactor = 1.0F;
        if (sgPosture != null) {
            postureFactor = ads
                    ? switch (sgPosture) {
                        case STANDING -> 2.0408F;  // 0.294 -> 0.60
                        case CROUCHING -> 3.0864F; // 0.162 -> 0.50
                        case PRONE -> 1.8519F;     // 0.162 -> 0.30
                    }
                    : switch (sgPosture) {
                        case STANDING -> 1.0F;     // 1.75 kept
                        case CROUCHING -> 2.2857F; // 0.9625 -> 2.20
                        case PRONE -> 1.4545F;     // 0.9625 -> 1.40
                    };
        }
        return Math.min(40.0F, BULLET_CIRCLE_BASE_SPREAD_DEG
                * aimFactor * moveFactor * factor * pulse
                * postureFactor);
    }

    /** fix22 movement instability 0 (still) .. ~2.5 (sprint-jumping).
     *  Shared by spread and circle-centre drift, client and server. */
    private float movementAmp(Player player, boolean ads,
                              boolean breathHeld) {
        // fix496: riding a rental vehicle -- the bullet circle
        // destabilises with vehicle speed (a passenger's own
        // delta movement does not carry the vehicle's).
        if (player.getVehicle() instanceof com.example.saomod
                .entity.VehicleEntity vehicle) {
            double vehicleSpeed = Math.abs(
                    vehicle.speedPerSecond()) / 20.0;
            float amp = (float) Math.min(2.4,
                    vehicleSpeed / 0.22);
            if (!vehicle.onGround()) {
                amp += 0.6F;
            }
            if (ads) {
                amp *= 0.55F;
            }
            if (breathHeld) {
                amp *= 0.35F;
            }
            return amp;
        }
        double speed = player.getDeltaMovement().horizontalDistance();
        float amp = (float) Math.min(1.6, speed / 0.22); // walk ~= 1
        if (player.isSprinting()) {
            amp *= 1.35F;
        }
        if (!player.onGround()) {
            amp += 0.9F; // jumping / falling: worst handling
        }
        if (gunClass == GunClass.SHOTGUN) {
            // fix488: shotgun crouching barely steadies movement,
            // prone steadies fully, and a slide (SWIMMING pose at
            // speed) gets no steadying at all. Breath-hold is
            // full effect only prone.
            ShotgunPosture posture = shotgunPosture(player);
            amp *= switch (posture) {
                case PRONE -> 0.35F;
                case CROUCHING -> 0.70F;
                case STANDING -> 1.0F;
            };
            if (ads) {
                amp *= 0.55F;
            }
            if (breathHeld) {
                amp *= posture == ShotgunPosture.PRONE ? 0.2F : 0.6F;
            }
            return amp;
        }
        if (crouchSteady(player) && player.onGround()) {
            amp *= 0.35F;
        }
        if (ads) {
            amp *= 0.55F; // aiming braces the gun, but does not cancel it
        }
        if (breathHeld) {
            amp *= 0.2F;
        }
        return amp;
    }

    /** fix22/fix87 bullet-circle centre drift in degrees {yaw, pitch}
     *  from the crosshair while moving. fix87: instead of a small
     *  predictable sway around the reticle, the centre wanders to
     *  random points across the view while running (new random target
     *  every few ticks, smoothly interpolated, plus a small jitter),
     *  so it can end up anywhere on screen. fix186: far wilder --
     *  roughly double the radius (walk ~11 deg, sprint up to the
     *  30 deg cap, sprint-jumping pinned at the cap), a new target
     *  every 3 ticks, ring-biased targets that rarely pass near the
     *  crosshair at speed, and a per-tick random jitter on top, so
     *  while running there is no telling where the shot will go.
     *  The wander is a
     *  deterministic hash of (player UUID, tick segment), so the
     *  client drawing the circle and the server rotating the shot
     *  direction compute the same offset without extra packets
     *  (velocity/tick are approximately synced, so this is a close
     *  prediction, not exact). fix204: standing still it wanders
     *  around the crosshair, crouching it drifts slowly near the
     *  crosshair, and running throws it into the screen corners;
     *  gun stats are untouched. */
    public double[] circleOffsetDeg(Player player, boolean ads,
                                    boolean breathHeld) {
        return circleOffsetDeg(player, player.getMainHandItem(),
                ads, breathHeld);
    }

    /** fix171: grip / stock steady the wandering centre. */
    public double[] circleOffsetDeg(Player player, ItemStack stack,
                                    boolean ads, boolean breathHeld) {
        return circleOffsetDeg(player, stack, ads, breathHeld,
                player.tickCount);
    }

    /** fix302: as above with the clock given explicitly -- the
     *  client passes tickCount + partialTick so the centre glides
     *  per frame instead of stepping 20 times a second (which read
     *  as fast/jittery); the server passes tickCount and evaluates
     *  the same deterministic wander, so they still agree. */
    public double[] circleOffsetDeg(Player player, ItemStack stack,
                                    boolean ads, boolean breathHeld,
                                    double timeTicks) {
        float amp = movementAmp(player, ads, breathHeld);
        double steady = 1.0;
        if (EquipmentData.hasAttachment(stack, "vertical_grip")) {
            amp *= 0.75F;
            steady *= 0.75;
        }
        if (EquipmentData.hasAttachment(stack, "tactical_stock")) {
            amp *= 0.85F;
            steady *= 0.85;
        }
        boolean crouching = crouchSteady(player) && player.onGround();
        Vec3 vel = player.getDeltaMovement();
        double yawRad = Math.toRadians(player.getYRot());
        // Velocity in player-local space (right / forward): small bias
        // so strafing still drags the circle sideways a little.
        double right = -vel.x * Math.cos(yawRad) - vel.z * Math.sin(yawRad);
        double forward = -vel.x * Math.sin(yawRad) + vel.z * Math.cos(yawRad);
        // fix204: the centre never sits on the crosshair. Standing
        // still it wanders around the crosshair (~4.5 deg); crouching
        // it stays near the crosshair and moves slowly (~1.5 deg,
        // new target every 40 ticks since fix302); walking / sprinting throws it
        // all over the screen, into the corners (cap 40 deg, cf. the
        // user's sketch). ADS / breath-hold pull it back in.
        // fix455: standing / ADS wander wider (user: running is
        // fine, standing and ADS may sway more). Standing floor
        // 4.5 -> 7.5 deg, fading back to 4.5 by walk speed so
        // walking hip-fire is unchanged; ADS floor 2.0 -> 4.5
        // deg (ADS walking widens too). Sprint hip-fire keeps
        // the fix206 full-screen rectangle below, untouched.
        // Crouching (1.5) and breath-hold (0.5) stay steady.
        // fix488 A plan: shotgun centre-wander floor by posture
        // (hip stand 7.5 / crouch 5.5 / prone 2.5, ADS 5.5 /
        // 4.0 / 2.0 deg). Breath-hold pulls it to 0.5 only
        // prone; standing / crouching keep most of the wander.
        ShotgunPosture sgPosture = gunClass == GunClass.SHOTGUN
                ? shotgunPosture(player) : null;
        double floorRadius;
        if (sgPosture != null) {
            floorRadius = ads
                    ? switch (sgPosture) {
                        case STANDING -> 5.5;
                        case CROUCHING -> 4.0;
                        case PRONE -> 2.0;
                    }
                    : switch (sgPosture) {
                        case STANDING -> 7.5;
                        case CROUCHING -> 5.5;
                        case PRONE -> 2.5;
                    };
            if (breathHeld) {
                floorRadius = sgPosture == ShotgunPosture.PRONE
                        ? 0.5 : floorRadius * 0.85;
            }
        } else {
            floorRadius = breathHeld ? 0.5
                    : crouching ? 1.5
                    : ads ? 4.5
                    : 4.5 + 3.0 * Math.max(0.0, 1.0 - amp / 0.7);
        }
        double radius = Math.min(40.0, floorRadius + 13.0 * amp * amp);
        // Ring bias only at speed: running targets avoid the middle,
        // so the circle rarely crosses the crosshair. Still /
        // crouching uses a filled disk around the crosshair.
        double minFrac = amp < 0.7F ? 0.0
                : Math.max(0.0, Math.min(0.6, (amp - 0.4) / 1.4));
        long seed = player.getUUID().getMostSignificantBits()
                ^ player.getUUID().getLeastSignificantBits();
        // fix206: sprinting (hip-fire) throws the centre uniformly
        // over the WHOLE screen -- a rectangle yaw +-50 / pitch +-33
        // deg (at the default 70 deg FOV that is ~95% of the way to
        // each edge/corner once the client projects with tan, see
        // ClientSetup), not a centre-biased disk. ADS / breath-hold
        // / crouching keep the fix204 behaviour; grip / stock shrink
        // the rectangle a little. New target every 5 ticks
        // (fix302; was 2).
        boolean fullScreen = player.isSprinting() && !ads && !breathHeld
                && !crouching;
        // Target period by state: crouch slow, still gentle, sprint
        // frantic (fix186: 3 ticks, fix206: 2 ticks full-screen).
        // fix302: every period roughly doubled so the centre drifts
        // to its next target about half as fast (same radius / same
        // screen coverage, just slower motion).
        // fix455: still / ADS targets change sooner (24 -> 16
        // ticks standing, ADS below walk speed 10 ticks) so the
        // wider wander also moves more; sprint (5) and crouch
        // (40) periods unchanged.
        long period = fullScreen ? 5L
                // fix488: shotgun crouching wanders at standing
                // pace; only prone keeps the slow drift.
                : sgPosture == ShotgunPosture.CROUCHING ? 16L
                : crouching ? 40L
                : amp < 0.15F ? 16L
                : ads && amp < 0.7F ? 10L
                : amp < 0.7F ? 14L
                : amp < 1.2F ? 10L : 6L;
        long segment = (long) Math.floor(timeTicks / period);
        double frac = (timeTicks - segment * period) / (double) period;
        double smooth = frac * frac * (3.0 - 2.0 * frac);
        double[] from = fullScreen
                ? wanderRect(seed, segment, 50.0 * steady, 33.0 * steady)
                : wanderPoint(seed, segment, radius, minFrac);
        double[] to = fullScreen
                ? wanderRect(seed, segment + 1, 50.0 * steady, 33.0 * steady)
                : wanderPoint(seed, segment + 1, radius, minFrac);
        // Random jitter (deterministic hash, so client and server
        // still agree). Tiny while crouching / still so the slow
        // wander reads as slow; wild at speed. fix302: amplitude
        // halved and the value now glides between hashes taken
        // every 4 ticks instead of jumping every tick, so the
        // shaking reads as a slow sway rather than a buzz.
        // fix455: still / ADS jitter up from ~0.09 deg to about
        // +-0.45 deg standing / +-0.36 deg ADS, so the circle
        // visibly trembles instead of only drifting. Breath-hold
        // and crouching keep the old near-zero jitter; sprint
        // full-screen jitter unchanged.
        double jitterAmp = (sgPosture == ShotgunPosture.CROUCHING
                        ? (ads ? 0.8 : 1.0) * (breathHeld ? 0.85 : 1.0)
                : sgPosture == ShotgunPosture.PRONE
                        ? (breathHeld ? 0.18 : 0.05)
                : sgPosture == ShotgunPosture.STANDING && breathHeld
                        ? (ads ? 0.8 : 1.0) * 0.85
                : breathHeld ? 0.18
                : crouching ? 0.05
                : fullScreen ? 2.2
                : amp < 0.15F ? (ads ? 0.8 : 1.0)
                : ads && amp < 0.7F ? 0.9
                : Math.max(0.18, amp)) * 0.5;
        long jitterPeriod = 4L;
        long jitterSegment = (long) Math.floor(timeTicks / jitterPeriod);
        double jitterFrac = (timeTicks - jitterSegment * jitterPeriod)
                / (double) jitterPeriod;
        double jitterSmooth = jitterFrac * jitterFrac
                * (3.0 - 2.0 * jitterFrac);
        double[] jitterFrom = jitterPoint(seed, jitterSegment, jitterAmp);
        double[] jitterTo = jitterPoint(seed, jitterSegment + 1, jitterAmp);
        double jitterYaw = jitterFrom[0]
                + (jitterTo[0] - jitterFrom[0]) * jitterSmooth;
        double jitterPitch = jitterFrom[1]
                + (jitterTo[1] - jitterFrom[1]) * jitterSmooth;
        // Velocity bias kept small so strafing does not make the
        // offset predictable; randomness dominates (fix186).
        double yawOff = -right * 3.0
                + from[0] + (to[0] - from[0]) * smooth
                + jitterYaw;
        double pitchOff = forward * 2.0
                + from[1] + (to[1] - from[1]) * smooth
                + jitterPitch;
        if (!player.onGround()) {
            pitchOff += Math.max(-4.0, Math.min(4.0, -vel.y * 8.0));
        }
        // fix204: wide enough to reach the screen corners.
        // fix206: sprinting clamps at the screen edges instead.
        double yawClamp = fullScreen ? 52.0 : 42.0;
        double pitchClamp = fullScreen ? 35.0 : 30.0;
        yawOff = Math.max(-yawClamp, Math.min(yawClamp, yawOff));
        pitchOff = Math.max(-pitchClamp, Math.min(pitchClamp, pitchOff));
        return new double[]{yawOff, pitchOff};
    }

    /** fix302: deterministic jitter value for one 4-tick segment
     *  (splitmix64 hash of the segment, shared by client/server). */
    private static double[] jitterPoint(long seed, long segment,
                                        double jitterAmp) {
        long j1 = splitmix64(seed ^ segment * 0xD1B54A32D192ED03L);
        long j2 = splitmix64(j1);
        return new double[]{
                ((j1 >>> 11) * 0x1.0p-53 * 2.0 - 1.0) * 0.9 * jitterAmp,
                ((j2 >>> 11) * 0x1.0p-53 * 2.0 - 1.0) * 0.8 * jitterAmp};
    }

    /** Deterministic random point in a disk (splitmix64 hash), shared
     *  by client and server for the same tick segment. fix186:
     *  minFrac > 0 turns the disk into a ring (targets stay at
     *  least minFrac * radius from the crosshair). */
    private static double[] wanderPoint(long seed, long segment,
                                        double radius, double minFrac) {
        long h1 = splitmix64(seed + segment * 0x9E3779B97F4A7C15L);
        long h2 = splitmix64(h1);
        double frac = minFrac + (1.0 - minFrac)
                * Math.sqrt((h1 >>> 11) * 0x1.0p-53);
        double r = frac * radius;
        double theta = (h2 >>> 11) * 0x1.0p-53 * Math.PI * 2.0;
        return new double[]{Math.cos(theta) * r, Math.sin(theta) * r * 0.85};
    }

    /** fix206: deterministic uniform point in a rectangle
     *  (halfYaw x halfPitch degrees), so sprinting targets cover
     *  the whole screen including the corners, unlike the
     *  centre-biased disk above. */
    private static double[] wanderRect(long seed, long segment,
                                       double halfYaw, double halfPitch) {
        long h1 = splitmix64(seed + segment * 0x9E3779B97F4A7C15L);
        long h2 = splitmix64(h1);
        double x = ((h1 >>> 11) * 0x1.0p-53 * 2.0 - 1.0) * halfYaw;
        double y = ((h2 >>> 11) * 0x1.0p-53 * 2.0 - 1.0) * halfPitch;
        return new double[]{x, y};
    }

    private static long splitmix64(long x) {
        x += 0x9E3779B97F4A7C15L;
        x = (x ^ (x >>> 30)) * 0xBF58476D1CE4E5B9L;
        x = (x ^ (x >>> 27)) * 0x94D049BB133111EBL;
        return x ^ (x >>> 31);
    }

    /** Centre aim direction (look + bullet-circle drift), shared by
     *  the server shot and the prediction line. */
    public Vec3 aimDirection(Player player, boolean ads,
                             boolean breathHeld) {
        return applyCircleOffset(player, player.getMainHandItem(),
                player.getLookAngle(), ads, breathHeld);
    }

    /** Rotate a look direction by the circle-centre drift (server shot
     *  direction and prediction line; yaw right / pitch down positive,
     *  matching the overlay pixel offset). */
    private Vec3 applyCircleOffset(Player player, ItemStack stack,
                                   Vec3 dir, boolean ads,
                                   boolean breathHeld) {
        double[] offset = circleOffsetDeg(player, stack, ads, breathHeld);
        if (offset[0] == 0.0 && offset[1] == 0.0) {
            return dir;
        }
        Vec3 up = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = dir.cross(up).normalize();
        Vec3 realUp = right.cross(dir).normalize();
        return dir.add(right.scale(Math.tan(Math.toRadians(offset[0]))))
                .add(realUp.scale(-Math.tan(Math.toRadians(offset[1]))))
                .normalize();
    }

    private void fire(ServerPlayer player, ItemStack stack,
                      InteractionHand hand, int usedTicks, boolean ads,
                      int pelletsToFire, boolean breathHeld,
                      float damageBonus, LivingEntity target) {
        ServerLevel level = player.serverLevel();
        float spread = currentSpreadDeg(player, stack, usedTicks, ads,
                breathHeld);
        // fix12: aggregate pellets per target into one hurt() per shot;
        // same-tick repeat hurts were eaten by invulnerableTime, so a
        // shotgun blast only ever dealt one pellet of damage.
        Map<LivingEntity, Float> pelletDamage = new HashMap<>();
        // fix488: shotgun prediction lines A -- the server sends
        // each pellet's actual end point to the shooter, who
        // draws one red line per pellet fired.
        List<Vec3> pelletEnds = gunClass == GunClass.SHOTGUN
                ? new ArrayList<>() : null;
        // fix493: pellets that end on a block face leave a
        // bullet hole (one per pellet, GL = one scorch mark).
        List<com.example.saomod.fx.BulletHoles.ShotHit> holes =
                new ArrayList<>();
        Vec3 baseDir;
        if (target != null && target.isAlive()) {
            // fix329: combo shots are aimed at the opponent the
            // player is rushing, with only a tight spread.
            Vec3 aim = target.position()
                    .add(0, target.getBbHeight() * 0.65, 0);
            baseDir = aim.subtract(player.getEyePosition()).normalize();
            spread = Math.min(spread, 2.0F);
        } else {
            baseDir = applyCircleOffset(player, stack,
                    player.getLookAngle(), ads, breathHeld);
        }
        // fix255: every pellet is its own hitscan (own spread roll,
        // own target, own distance). Damage is still applied as one
        // aggregated hurt() per target (fix12: same-tick repeat
        // hurts are eaten by invulnerableTime), but each pellet's
        // contribution is decided separately, including shotgun
        // distance falloff.
        for (int i = 0; i < pelletsToFire; i++) {
            Vec3 dir = spreadDirection(baseDir, spread, level);
            PelletHit hit = hitscan(player, stack, dir);
            if (pelletEnds != null && hit != null) {
                pelletEnds.add(hit.point());
            }
            if (hit != null && hit.blockHit() != null) {
                holes.add(new com.example.saomod.fx.BulletHoles
                        .ShotHit(hit.blockHit(),
                                bulletHoleRadius(),
                                gunClass
                                        == GunClass
                                                .GRENADE_LAUNCHER));
            }
            if (hit != null && hit.target() != null) {
                float dmg = isSolus(stack) ? 50.0F
                        : gunDamage(stack) + damageBonus;
                if (gunClass == GunClass.SHOTGUN) {
                    dmg *= shotgunFalloff(hit.distance(),
                            range(stack));
                }
                pelletDamage.merge(hit.target(), dmg, Float::sum);
            }
        }
        for (Map.Entry<LivingEntity, Float> entry : pelletDamage.entrySet()) {
            hurtTarget(player, entry.getKey(), entry.getValue());
        }
        com.example.saomod.fx.BulletHoles.addShot(level, holes);
        if (pelletEnds != null && !pelletEnds.isEmpty()) {
            ModNetwork.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> player),
                    new ModNetwork.ShotgunPelletLinesPacket(pelletEnds));
        }
        // fix231: no server particles for the 弾道予測線 -- the
        // shooter client draws it as a real line on firing
        // (ClientSetup.capturePredictionLine, same aim direction).
        // fix488: shotguns are the exception above -- the actual
        // pellet end points go to the shooter only, so the six
        // lines match the pellets that really flew.
        boolean suppressed =
                EquipmentData.hasAttachment(stack, "suppressor");
        level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                SoundSource.PLAYERS, suppressed ? 0.12F : 0.35F,
                suppressed ? 2.2F : 1.8F);
        // fix329: the firing hand swings (alternating hands read
        // as the dual-pistol motion; offhand shots in the
        // 光剣+ピストル combo swing the pistol hand).
        if (gunClass == GunClass.HANDGUN) {
            player.swing(hand, true);
        }
        Vec3 muzzle = player.getEyePosition()
                .add(baseDir.scale(0.9));
        level.sendParticles(ParticleTypes.CRIT, muzzle.x, muzzle.y,
                muzzle.z, 2, 0.05, 0.05, 0.05, 0.02);
        // fix142/fix231: no red tracer / laser-sight beam and no
        // smoke-like / bubble-like puffs when firing.
    }

    private Vec3 spreadDirection(Vec3 dir, float spreadDeg, ServerLevel level) {
        if (spreadDeg <= 0.01F) {
            return dir;
        }
        double rad = Math.toRadians(spreadDeg);
        // fix488 A plan: random point inside the bullet circle,
        // area-uniform (sqrt radius), never outside it. Each
        // pellet rolls independently, so a full shotgun blast
        // bursts six pellets across the displayed circle.
        double r = Math.sqrt(level.random.nextDouble()) * rad;
        double theta = level.random.nextDouble() * Math.PI * 2;
        Vec3 up = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = dir.cross(up).normalize();
        Vec3 realUp = right.cross(dir).normalize();
        return dir.add(right.scale(Math.cos(theta) * Math.tan(r)))
                .add(realUp.scale(Math.sin(theta) * Math.tan(r))).normalize();
    }

    /** One pellet's result: target (null on a miss) + distance
     *  to the hit point + the hit point itself (fix488: the
     *  shotgun prediction line ends exactly there). */
    private record PelletHit(LivingEntity target, double distance,
                             Vec3 point, BlockHitResult blockHit) {
    }

    /** fix493: bullet-hole decal half-size by calibre class
     *  (HG/SMG small, AR/BR/LMG medium, SR/AMR large, shotgun
     *  pellets small, GL one big scorch). Placeholder sizes. */
    private float bulletHoleRadius() {
        return switch (gunClass) {
            case HANDGUN, SMG -> 0.13F;
            case SHOTGUN -> 0.10F;
            case ASSAULT_RIFLE, BATTLE_RIFLE, LMG -> 0.16F;
            case SNIPER -> 0.22F;
            case ANTIMATERIEL -> 0.30F;
            case GRENADE_LAUNCHER -> 0.42F;
            case LIGHTBLADE -> 0.0F;
        };
    }

    /** fix255: shotgun pellet damage falloff: full damage up to
     *  6 m, then linear down to 25% at max range. */
    static float shotgunFalloff(double distance, double maxRange) {
        if (distance <= 6.0) {
            return 1.0F;
        }
        double span = Math.max(1.0, maxRange - 6.0);
        double frac = Math.min(1.0, (distance - 6.0) / span);
        return (float) (1.0 - 0.75 * frac);
    }

    /** @return entity hit + distance (damage applied by caller,
     *  aggregated per target), or null. */
    private PelletHit hitscan(ServerPlayer player, ItemStack stack,
                              Vec3 dir) {
        ServerLevel level = player.serverLevel();
        double effectiveRange = range(stack);
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(dir.scale(effectiveRange));
        HitResult blockHit = level.clip(new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double maxDist = blockHit.getType() == HitResult.Type.MISS
                ? effectiveRange : start.distanceTo(blockHit.getLocation());
        Vec3 hitPoint = start.add(dir.scale(maxDist));

        AABB search = new AABB(start, end).inflate(1.0);
        List<Entity> candidates = level.getEntities(player, search,
                e -> e instanceof LivingEntity && e.isAlive() && e.isPickable());
        LivingEntity best = null;
        double bestDist = maxDist;
        for (Entity e : candidates) {
            AABB box = e.getBoundingBox().inflate(0.3);
            Optional<Vec3> clip = box.clip(start, end);
            if (clip.isPresent()) {
                double d = start.distanceTo(clip.get());
                if (d < bestDist) {
                    bestDist = d;
                    best = (LivingEntity) e;
                    hitPoint = clip.get();
                }
            }
        }
        // fix204: no smoke-like hit puffs.
        if (gunClass == GunClass.GRENADE_LAUNCHER) {
            // Explosion without terrain destruction.
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class,
                    new AABB(hitPoint, hitPoint).inflate(4.0),
                    e -> e.isAlive() && e != player)) {
                hurtTarget(player, t, gunDamage(stack));
            }
            // fix204: no smoke-like explosion puffs.
            level.playSound(null, hitPoint.x, hitPoint.y, hitPoint.z,
                    SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.0F, 0.8F);
            // fix493: scorch mark only when the blast point is
            // the block face itself, not an entity in front.
            return new PelletHit(null, bestDist, hitPoint,
                    best == null
                            && blockHit instanceof BlockHitResult bhr
                            && bhr.getType() == HitResult.Type.BLOCK
                            ? bhr : null);
        }
        // fix493: a pellet that reaches an entity leaves no
        // hole on the wall behind it.
        return new PelletHit(best, bestDist, hitPoint,
                best == null
                        && blockHit instanceof BlockHitResult bhr
                        && bhr.getType() == HitResult.Type.BLOCK
                        ? bhr : null);
    }

    /** fix12: EnderDragon.hurt(source, amount) always returns false; the
     *  damage must go through a body part (head = full damage). */
    private static void hurtTarget(ServerPlayer player, LivingEntity target, float amount) {
        var source = player.serverLevel().damageSources().playerAttack(player);
        // fix487: gun damage never takes a plus multiplier
        // (a light blade in the main hand must not boost the
        // offhand pistol in the 光剣+ピストル combo).
        EquipmentData.suppressPlus(player.getUUID(), true);
        try {
        if (target instanceof EnderDragon dragon) {
            boolean wasAlive = dragon.getHealth() > 0.0F;
            dragon.hurt(dragon.head, source, amount);
            // fix337: 実績《THE END》（銃のとどめで倒した）。
            // fix340: 同条件でヘカートⅡをドロップ。wasAlive で
            // 散弾等の後続ヒットによる多重ドロップを防ぐ。
            if (wasAlive && dragon.getHealth() <= 0.0F) {
                SkillTree.onGunKillEnderDragon(player);
            }
        } else {
            target.hurt(source, amount);
        }
        } finally {
            EquipmentData.suppressPlus(player.getUUID(), false);
        }
    }

    private Item ammoItem() {
        return ForgeRegistries.ITEMS.getValue(new ResourceLocation(SaoMod.MOD_ID, ammoId));
    }

    /** fix306: also used client-side to decide whether the
     *  reload motion should start on R (mirrors tryReload). */
    public boolean hasAmmo(Player player) {
        return countAmmo(player) > 0;
    }

    private int countAmmo(Player player) {
        Item ammo = ammoItem();
        if (ammo == null) {
            return 0;
        }
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(ammo)) {
                total += s.getCount();
            }
        }
        return total;
    }

    /** Take up to {@code max} ammo items from inventory; returns taken. */
    private int consumeAmmo(ServerPlayer player, int max) {
        Item ammo = ammoItem();
        if (ammo == null) {
            return 0;
        }
        int taken = 0;
        for (int i = 0; i < player.getInventory().getContainerSize() && taken < max; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(ammo)) {
                int take = Math.min(max - taken, s.getCount());
                s.shrink(take);
                taken += take;
            }
        }
        return taken;
    }
}
