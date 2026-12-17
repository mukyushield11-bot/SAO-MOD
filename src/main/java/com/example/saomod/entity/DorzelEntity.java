package com.example.saomod.entity;

import com.example.saomod.ModEntities;
import com.example.saomod.ModItems;
import com.example.saomod.SaoMod;
import com.example.saomod.entity.drake.ChaosDrakeFight;
import com.example.saomod.entity.drake.ChaosDrakeFight.Attack;
import com.example.saomod.entity.drake.ChaosDrakeFight.Damage;
import com.example.saomod.entity.drake.ChaosDrakeFight.Element;
import com.example.saomod.entity.drake.ChaosDrakeFight.Fire;
import com.example.saomod.entity.drake.ChaosDrakeFight.Hit;
import com.example.saomod.entity.drake.ChaosDrakeFight.Move;
import com.example.saomod.entity.drake.ChaosDrakeFight.Part;
import com.example.saomod.entity.drake.ChaosDrakeFight.Pillar;
import com.example.saomod.entity.drake.ChaosDrakeFight.Step;
import com.example.saomod.entity.drake.ChaosDrakeFight.Vec;
import com.example.saomod.entity.drake.ChaosDrakeFight.Zone;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * fix535: Dorzel the Chaos Drake, floor-91 boss (user asset
 * ChaosDrake-03: geo / animation / texture byte-for-byte; the
 * supplied server logic ChaosDrakeFight + DrakePose is used
 * unmodified except for its package). 65 bones / 3,151 cubes,
 * ~13.9 tall, wingspan ~31.7, length ~24.8.
 *
 * <p>This class is the world wiring the README ("MOD側への接続"
 * 1-7) leaves to the MOD:
 * <ul>
 *   <li>One ChaosDrakeFight per boss; {@code place(feet, yaw)}
 *       every tick with the ground position (the clips and the
 *       judgement spheres carry the ~7-block flight altitude, so
 *       the entity itself stays on the floor).</li>
 *   <li>Turning / horizontal flight toward the target only while
 *       free (FLIGHT / TAKEOFF / grounded IDLE); from the air-
 *       breath warning to the end of the ground attack (AIR_BREATH,
 *       LAND, attacks, DOWN) position and yaw are locked.</li>
 *   <li>Player hits resolve one contact point (look ray vs the
 *       Step.zones spheres, else the nearest sphere to the hit
 *       part / projectile / attacker) and go to {@code hitAt}
 *       exactly once, from a LivingDamageEvent hook so the final
 *       (post-armour, post-skill) amount is the base damage and
 *       the returned actual damage is what the entity loses.</li>
 *   <li>20 invisible {@link DorzelPartEntity} hitboxes follow the
 *       wing / tail / head / neck / body spheres so the whole
 *       31-block silhouette (also airborne) is targetable.</li>
 *   <li>Fire pillars: {@link DrakePillarEntity} per
 *       Step.pillars (rise at tick 5, erupt for the survivors at
 *       tick 80, removed on break / interrupt); their hits go to
 *       {@code hitPillar}.</li>
 *   <li>Animation: Step.move().clip() + start frame (seq / start /
 *       clip-zero time synced; a clip restarts only on a real
 *       change, never every tick); hidden bones (crown /
 *       wing_left_3 / wing_right_3 / tail_13) synced as a bit
 *       mask every tick.</li>
 * </ul>
 * Damage numbers / HP / multipliers are the README placeholders.
 */
public class DorzelEntity extends BossEntity implements GeoEntity {

    public static final String ID = "dorzel_chaos_drake";

    /** Hidden-bone bit order (renderer reads the same table). */
    public static final String[] HIDDEN_BONES = {
            "crown", "wing_left_3", "wing_right_3", "tail_13"};

    /** Hitbox parts: (bone, occurrence among that bone's spheres). */
    static final String[] PART_BONES = {
            "head", "neck_5", "chest", "hips",
            "wing_left_2", "wing_left_2", "wing_left_3",
            "wing_left_3", "wing_left_3", "wing_left_4",
            "wing_right_2", "wing_right_2", "wing_right_3",
            "wing_right_3", "wing_right_3", "wing_right_4",
            "tail_5", "tail_11", "tail_15", "tail_19"};
    static final int[] PART_OCCURRENCE = {
            1, 0, 0, 0,
            2, 7, 2, 6, 10, 1,
            2, 7, 2, 6, 10, 1,
            0, 0, 0, 0};

    /** Participant / judgement range (room radius is 28). */
    private static final double FIGHT_RANGE = 48.0;

    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(DorzelEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(DorzelEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_START =
            SynchedEntityData.defineId(DorzelEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ZERO =
            SynchedEntityData.defineId(DorzelEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HIDDEN =
            SynchedEntityData.defineId(DorzelEntity.class,
                    EntityDataSerializers.INT);
    /** Clips have lifted the body (lift() > 1.5): the floor box is
     *  empty air then, so it stops being a click / arrow target. */
    private static final EntityDataAccessor<Boolean> DATA_AIRBORNE =
            SynchedEntityData.defineId(DorzelEntity.class,
                    EntityDataSerializers.BOOLEAN);

    private final ChaosDrakeFight fight = new ChaosDrakeFight();
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private Move prevMove;
    private int prevFrame = -1;
    private int seq;
    private boolean wasExposed;
    /** Hitbox part entity ids (server). */
    private final int[] partIds = new int[PART_BONES.length];
    /** Fire pillar entity ids by pillar id 0-2 (server). */
    private final int[] pillarIds = {-1, -1, -1};
    /** Centre of the hitbox part being hit (set around hurt()). */
    private Vec3 pendingPartCentre;

    public DorzelEntity(EntityType<? extends Monster> type,
                        Level level) {
        super(type, level, Kind.DORZEL);
        this.xpReward = 3000;
        java.util.Arrays.fill(partIds, -1);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_MOVE, Move.FLIGHT.ordinal());
        entityData.define(DATA_SEQ, 0);
        entityData.define(DATA_START, 0);
        entityData.define(DATA_ZERO, 0);
        entityData.define(DATA_HIDDEN, 0);
        entityData.define(DATA_AIRBORNE, true);
    }

    @Override
    public boolean isPickable() {
        return super.isPickable() && !entityData.get(DATA_AIRBORNE);
    }

    public int getMoveOrdinal() {
        return entityData.get(DATA_MOVE);
    }

    public int getSeq() {
        return entityData.get(DATA_SEQ);
    }

    public int getHiddenMask() {
        return entityData.get(DATA_HIDDEN);
    }

    private static boolean loops(Move m) {
        return m == Move.FLIGHT || m == Move.IDLE || m == Move.WALK;
    }

    private static Move moveOf(int ordinal) {
        Move[] all = Move.values();
        return all[Math.max(0, Math.min(all.length - 1, ordinal))];
    }

    // ---- animation --------------------------------------------------

    private static final RawAnimation[] ANIMS = buildAnims();

    private static RawAnimation[] buildAnims() {
        RawAnimation[] out = new RawAnimation[Move.values().length];
        for (Move m : Move.values()) {
            out[m.ordinal()] = loops(m)
                    ? RawAnimation.begin().thenLoop(m.clip())
                    : RawAnimation.begin().thenPlay(m.clip());
        }
        return out;
    }

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
        // Two controllers alternate by sequence parity so a clip
        // that restarts (same name) really restarts (Kagachi /
        // Fatal Scythe pattern); each starts at the synced frame.
        for (int i = 0; i < 2; i++) {
            controllers.add(new ClipController(this, "motion" + i, i));
        }
    }

    private PlayState animate(AnimationState<DorzelEntity> state,
                              int parity) {
        int s = getSeq();
        if ((s & 1) != parity) {
            return PlayState.STOP;
        }
        if (state.getController() instanceof ClipController clip) {
            clip.sync(s);
        }
        state.setAndContinue(ANIMS[moveOf(getMoveOrdinal()).ordinal()]);
        return PlayState.CONTINUE;
    }

    /** Client: frame the current clip should be at right now. */
    double clientClipOffset() {
        Move m = moveOf(getMoveOrdinal());
        int elapsed = (int) level().getGameTime()
                - entityData.get(DATA_ZERO);
        if (loops(m)) {
            return Math.floorMod(elapsed, m.ticks);
        }
        int start = entityData.get(DATA_START);
        return Math.max(start, Math.min(elapsed, m.ticks - 1));
    }

    /**
     * Controller that starts each clip at the synced frame
     * (README 5: clip name + start frame). The offset is added
     * only while RUNNING (not during the 2-tick blend), once per
     * clip; a looping clip drops it after its first wrap.
     */
    static final class ClipController
            extends AnimationController<DorzelEntity> {
        private final DorzelEntity drake;
        private int seenSeq = Integer.MIN_VALUE;
        private boolean pending;
        private boolean ran;
        private double offset;

        ClipController(DorzelEntity drake, String name, int parity) {
            super(drake, name, 2, state -> drake.animate(state, parity));
            this.drake = drake;
        }

        void sync(int seq) {
            if (seq != seenSeq) {
                seenSeq = seq;
                pending = true;
                ran = false;
                offset = 0.0;
                forceAnimationReset();
            }
        }

        @Override
        protected double adjustTick(double tick) {
            double t = super.adjustTick(tick);
            if (getAnimationState() != State.RUNNING) {
                return t;
            }
            if (pending) {
                pending = false;
                offset = drake.clientClipOffset();
                return t + offset;
            }
            if (t > 0.0) {
                ran = true;
            } else if (ran) {
                offset = 0.0; // loop wrapped: plain looping from here
            }
            return t + offset;
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // ---- AI / fight -------------------------------------------------

    @Override
    protected void registerGoals() {
        // Movement is fight-driven; no navigation / melee goals.
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                this, Player.class, 10, true, false,
                target -> !isAlliedSummon()
                        && target instanceof Player p
                        && !p.isCreative() && !p.isSpectator()));
    }

    @Override
    protected double specialRange() {
        return 0.0;
    }

    @Override
    protected void specialAttack(LivingEntity target) {
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        return false; // the clips are the attack
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier,
                                   DamageSource source) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean accepted = super.hurt(source, amount);
        if (accepted && !level().isClientSide && isAlive()
                && source.getEntity() instanceof Player player
                && !player.isCreative() && !player.isSpectator()) {
            setTarget(player);
        }
        return accepted;
    }

    /** A hitbox part was struck: remember where, then hurt. */
    boolean hurtFromPart(DorzelPartEntity part, DamageSource source,
                         float amount) {
        pendingPartCentre = part.getBoundingBox().getCenter();
        try {
            return hurt(source, amount);
        } finally {
            pendingPartCentre = null;
        }
    }

    // ---- damage resolution (README 4) -------------------------------

    /**
     * Element of a hit. 水: 青薔薇の剣 (氷/水の神器) held for the
     * hit, trident (thrown or held), freeze damage. 火: any
     * IS_FIRE damage (burning, lava, fire magic inFire,
     * fireballs), burning arrows (熾焔弓 / Flame), 熾焔弓 held,
     * Fire Aspect weapons. Everything else x1.
     */
    static Element elementOf(DamageSource source) {
        if (source.is(DamageTypeTags.IS_FIRE)) {
            return Element.FIRE;
        }
        if (source.is(DamageTypes.FREEZE)) {
            return Element.WATER;
        }
        Entity direct = source.getDirectEntity();
        if (direct instanceof ThrownTrident) {
            return Element.WATER;
        }
        if (direct instanceof AbstractArrow arrow && arrow.isOnFire()) {
            return Element.FIRE;
        }
        if (source.getEntity() instanceof LivingEntity attacker) {
            ItemStack main = attacker.getMainHandItem();
            if (direct == attacker) {
                if (main.is(ModItems.BLUE_ROSE_SWORD.get())
                        || main.is(Items.TRIDENT)) {
                    return Element.WATER;
                }
                if (EnchantmentHelper.getItemEnchantmentLevel(
                        Enchantments.FIRE_ASPECT, main) > 0) {
                    return Element.FIRE;
                }
            }
            if (main.is(ModItems.SCORCHING_FLAME_BOW.get())) {
                return Element.FIRE;
            }
        }
        return Element.OTHER;
    }

    private static Vec vec(Vec3 v) {
        return new Vec(v.x, v.y, v.z);
    }

    private static Vec3 vec3(Vec v) {
        return new Vec3(v.x(), v.y(), v.z());
    }

    /** A point inside the sphere nearest (by surface) to {@code p}. */
    private static Vec nearestZonePoint(List<Zone> zones, Vec3 p) {
        Zone best = null;
        double bestGap = Double.POSITIVE_INFINITY;
        for (Zone z : zones) {
            double gap = vec3(z.center()).distanceTo(p) - z.radius();
            if (gap < bestGap) {
                bestGap = gap;
                best = z;
            }
        }
        return best == null ? null : best.center();
    }

    /** First sphere along the look ray, nudged inside it. */
    private static Vec rayZonePoint(List<Zone> zones, Vec3 eye,
                                    Vec3 dir, double maxDist) {
        Vec best = null;
        double bestT = Double.POSITIVE_INFINITY;
        for (Zone z : zones) {
            Vec3 c = vec3(z.center());
            double r = z.radius() + 0.3;
            Vec3 l = c.subtract(eye);
            double tca = l.dot(dir);
            double d2 = l.lengthSqr() - tca * tca;
            if (d2 > r * r) {
                continue;
            }
            double thc = Math.sqrt(r * r - d2);
            double t0 = tca - thc;
            if (tca + thc < 0.0) {
                continue;
            }
            t0 = Math.max(0.0, t0);
            if (t0 > maxDist || t0 >= bestT) {
                continue;
            }
            Vec3 hit = eye.add(dir.scale(t0));
            Vec3 off = hit.subtract(c);
            double len = off.length();
            double inner = z.radius() * 0.9;
            if (len > inner) {
                hit = c.add(off.scale(inner / len));
            }
            bestT = t0;
            best = vec(hit);
        }
        return best;
    }

    private Vec contactFor(DamageSource source, List<Zone> zones) {
        if (zones.isEmpty()) {
            return null;
        }
        Entity direct = source.getDirectEntity();
        Entity attacker = source.getEntity();
        if (direct != null && direct == attacker
                && attacker instanceof LivingEntity living) {
            Vec onRay = rayZonePoint(zones, living.getEyePosition(),
                    living.getViewVector(1.0F).normalize(), 8.0);
            if (onRay != null) {
                return onRay;
            }
        }
        if (pendingPartCentre != null) {
            return nearestZonePoint(zones, pendingPartCentre);
        }
        if (direct != null && direct != attacker) {
            return nearestZonePoint(zones, direct.position()); // projectile
        }
        if (attacker != null) {
            return nearestZonePoint(zones, attacker.getEyePosition());
        }
        Vec3 at = source.getSourcePosition();
        return at == null ? null : nearestZonePoint(zones, at);
    }

    /** Final damage -> ChaosDrakeFight -> actual HP loss. */
    float resolveDamage(DamageSource source, float amount) {
        if (amount <= 0.0F) {
            return amount;
        }
        Element element = elementOf(source);
        Vec contact = contactFor(source, fight.zones());
        Hit hit = null;
        if (contact != null) {
            hit = fight.hitAt(contact, element, amount);
        }
        if (hit == null || (hit.amount() <= 0.0 && fight.hp() > 0.0)) {
            // No sphere at all (should not happen while alive):
            // count it on the body so damage is never lost.
            hit = fight.hit(Part.BODY, element, amount);
        }
        if (level() instanceof ServerLevel server) {
            hitFeedback(server, element, hit);
        }
        float actual = (float) hit.amount();
        if (fight.hp() <= 0.0) {
            // Fight says dead: make sure the float health agrees.
            actual = Math.max(actual, getHealth() + 1.0F);
        }
        return actual;
    }

    private void hitFeedback(ServerLevel server, Element element, Hit hit) {
        if (hit.amount() > 0.0 && element == Element.WATER
                && tickCount % 2 == 0) {
            server.sendParticles(ParticleTypes.SPLASH, getX(),
                    getY() + 2.0, getZ(), 30, 2.0, 1.5, 2.0, 0.1);
        }
        if (hit.broken()) {
            server.playSound(null, blockPosition(),
                    SoundEvents.ANVIL_BREAK, SoundSource.HOSTILE,
                    2.0F, 0.6F);
            server.playSound(null, blockPosition(),
                    SoundEvents.ENDER_DRAGON_HURT, SoundSource.HOSTILE,
                    3.0F, 0.7F);
        }
    }

    /** README 4: the final amount of every hit on the drake. */
    @Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
    public static final class DamageHook {
        private DamageHook() {
        }

        @SubscribeEvent(priority = EventPriority.LOW)
        public static void onLivingDamage(LivingDamageEvent event) {
            if (event.getEntity() instanceof DorzelEntity drake
                    && !drake.level().isClientSide) {
                event.setAmount(drake.resolveDamage(
                        event.getSource(), event.getAmount()));
            }
        }
    }

    /** Fire pillar struck (README 4: hitPillar with id 0-2). */
    Hit hitPillar(int id, DamageSource source, float amount) {
        if (!isAlive()) {
            return new Hit(0, false, false);
        }
        Hit hit = fight.hitPillar(id, elementOf(source), amount);
        if (hit.amount() > 0.0 && source.getEntity() instanceof Player p
                && !p.isCreative() && !p.isSpectator()) {
            setTarget(p);
        }
        return hit;
    }

    // ---- tick -------------------------------------------------------

    /** Position / yaw are locked from the air-breath warning to the
     *  end of the ground attack (README 2). */
    private static boolean free(Move m) {
        return m == Move.FLIGHT || m == Move.TAKEOFF
                || m == Move.IDLE || m == Move.WALK;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        ServerLevel server = (ServerLevel) level();
        syncHealth();

        List<Player> nearby = new ArrayList<>();
        for (Player p : server.players()) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && p.distanceToSqr(this) < FIGHT_RANGE * FIGHT_RANGE
                    && hasLineOfSight(p)) {
                nearby.add(p);
            }
        }
        steer(fight.move(), nearby);
        fight.place(new Vec(getX(), getY(), getZ()), getYRot());

        List<ChaosDrakeFight.Player> targets = new ArrayList<>();
        for (Player p : nearby) {
            targets.add(new ChaosDrakeFight.Player(p.getUUID(),
                    new Vec(p.getX(), p.getY(), p.getZ())));
        }
        Step step = fight.tick(targets);

        syncAnimation(server, step);
        int mask = 0;
        for (int i = 0; i < HIDDEN_BONES.length; i++) {
            if (step.hidden().contains(HIDDEN_BONES[i])) {
                mask |= 1 << i;
            }
        }
        entityData.set(DATA_HIDDEN, mask);
        entityData.set(DATA_AIRBORNE, fight.lift() > 1.5);

        applyDamage(server, step);
        maintainParts(server, step);
        maintainPillars(server, step);
        effects(server, step);
    }

    /** Keep entity health and fight HP equal (heals, /kill-free
     *  setHealth, reloads). */
    private void syncHealth() {
        double fhp = fight.hp();
        float health = getHealth();
        if (health < fhp - 0.5) {
            fight.hit(Part.BODY, Element.OTHER, fhp - health);
        } else if (health > fhp + 0.01) {
            setHealth((float) fhp);
        }
    }

    /** Turn toward / fly toward the target while not locked. */
    private void steer(Move move, List<Player> nearby) {
        // Knockback never moves the boss.
        Vec3 dm = getDeltaMovement();
        setDeltaMovement(0.0, Math.min(dm.y, 0.0), 0.0);
        if (!free(move)) {
            return;
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()
                || target.distanceToSqr(this) > FIGHT_RANGE * FIGHT_RANGE) {
            target = null;
            double best = Double.MAX_VALUE;
            for (Player p : nearby) {
                double d = p.distanceToSqr(this);
                if (d < best) {
                    best = d;
                    target = p;
                }
            }
        }
        if (target == null) {
            return;
        }
        double dx = target.getX() - getX();
        double dz = target.getZ() - getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        if (flat < 1.0e-3) {
            return;
        }
        float want = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float rate = move == Move.TAKEOFF ? 6.0F
                : move == Move.FLIGHT ? 4.0F : 2.5F;
        float diff = net.minecraft.util.Mth.wrapDegrees(want - getYRot());
        float yaw = getYRot() + net.minecraft.util.Mth.clamp(
                diff, -rate, rate);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        // Horizontal movement is the caller's (README 2): close in
        // while flying (the fight switches to the air breath at a
        // flat 24); a permanently grounded drake slides slowly.
        double speed = 0.0;
        if (move == Move.FLIGHT && flat > 20.0) {
            speed = 0.3;
        } else if (move == Move.IDLE && fight.groundedPermanently()
                && flat > 14.0) {
            speed = 0.08;
        }
        if (speed > 0.0) {
            move(MoverType.SELF, new Vec3(dx / flat * speed, 0.0,
                    dz / flat * speed));
        }
    }

    private void syncAnimation(ServerLevel server, Step step) {
        Move move = step.move();
        int frame = step.frame();
        boolean restart;
        if (move != prevMove) {
            restart = true;
        } else if (frame == prevFrame + 1 || loops(move)) {
            restart = false; // advancing, or a loop re-entering
        } else {
            restart = frame != prevFrame; // jumped within a clip
        }
        if (restart) {
            seq++;
            entityData.set(DATA_START, frame);
            entityData.set(DATA_ZERO,
                    (int) server.getGameTime() - frame);
            entityData.set(DATA_MOVE, move.ordinal());
            entityData.set(DATA_SEQ, seq);
            playMoveSound(server, move);
        }
        prevMove = move;
        prevFrame = frame;
    }

    private void applyDamage(ServerLevel server, Step step) {
        for (Damage d : step.damage()) {
            Player victim = server.getPlayerByUUID(d.player());
            if (victim == null || !victim.isAlive()
                    || victim.isCreative() || victim.isSpectator()) {
                continue;
            }
            victim.invulnerableTime = 0;
            if (!victim.hurt(server.damageSources().mobAttack(this),
                    (float) d.amount())) {
                continue;
            }
            double kb = switch (d.type()) {
                case BITE -> 0.9;
                case WING -> 1.3;
                case TAIL -> 1.6;
                case ERUPTION -> 0.6;
                default -> 0.0;
            };
            if (kb > 0.0) {
                Vec3 dir = victim.position().subtract(position());
                if (dir.lengthSqr() > 0.01) {
                    victim.setDeltaMovement(new Vec3(dir.x, 0, dir.z)
                            .normalize().scale(kb)
                            .add(0, d.type() == Attack.ERUPTION
                                    ? 0.8 : 0.35, 0));
                    victim.hurtMarked = true;
                }
            }
            server.sendParticles(d.type() == Attack.GROUND_FIRE
                            ? ParticleTypes.SMALL_FLAME : ParticleTypes.CRIT,
                    victim.getX(), victim.getY() + 1.0, victim.getZ(),
                    8, 0.3, 0.4, 0.3, 0.05);
        }
    }

    // ---- hitbox parts -----------------------------------------------

    private void maintainParts(ServerLevel server, Step step) {
        Map<String, Vec> centres = new HashMap<>();
        Map<String, Integer> counts = new HashMap<>();
        for (Zone z : step.zones()) {
            int n = counts.merge(z.bone(), 1, Integer::sum) - 1;
            centres.put(z.bone() + "#" + n, z.center());
        }
        for (int i = 0; i < PART_BONES.length; i++) {
            Entity existing = partIds[i] >= 0
                    ? server.getEntity(partIds[i]) : null;
            DorzelPartEntity part = existing instanceof DorzelPartEntity p
                    && p.getOwnerId() == getId() ? p : null;
            if (part == null) {
                if (tickCount % 10 != 1) {
                    continue;
                }
                part = new DorzelPartEntity(
                        ModEntities.DORZEL_PART.get(), server);
                part.setOwnerId(getId());
                part.setPos(getX(), getY(), getZ());
                if (!server.addFreshEntity(part)) {
                    continue;
                }
                partIds[i] = part.getId();
            }
            Vec c = centres.get(PART_BONES[i] + "#" + PART_OCCURRENCE[i]);
            part.setActive(c != null);
            if (c != null) {
                part.setPos(c.x(), c.y() - DorzelPartEntity.SIZE / 2.0,
                        c.z());
            } else {
                part.setPos(getX(), getY(), getZ());
            }
        }
    }

    // ---- fire pillars (README 4/5) ----------------------------------

    private void maintainPillars(ServerLevel server, Step step) {
        boolean erupt = step.move() == Move.PILLARS && step.frame() == 80;
        Set<Integer> live = new HashSet<>();
        for (Pillar p : step.pillars()) {
            live.add(p.id());
        }
        for (int id = 0; id < 3; id++) {
            Entity e = pillarIds[id] >= 0
                    ? server.getEntity(pillarIds[id]) : null;
            DrakePillarEntity pillar = e instanceof DrakePillarEntity dp
                    && !dp.isErupting() ? dp : null;
            if (pillar != null && !live.contains(id)) {
                if (erupt) {
                    pillar.startErupt(); // survived to tick 80
                    eruptEffect(server, pillar);
                } else {
                    pillar.discard(); // broken / interrupted
                }
                pillarIds[id] = -1;
            }
        }
        for (Pillar p : step.pillars()) {
            Entity e = pillarIds[p.id()] >= 0
                    ? server.getEntity(pillarIds[p.id()]) : null;
            if (e instanceof DrakePillarEntity dp && dp.isAlive()) {
                dp.updateHp(p.hp());
                continue;
            }
            DrakePillarEntity pillar = new DrakePillarEntity(
                    ModEntities.DRAKE_PILLAR.get(), server);
            pillar.setup(getId(), p.id());
            pillar.moveTo(p.center().x(), p.center().y(),
                    p.center().z(), 0.0F, 0.0F);
            pillar.updateHp(p.hp());
            if (server.addFreshEntity(pillar)) {
                pillarIds[p.id()] = pillar.getId();
                server.playSound(null, pillar.blockPosition(),
                        SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE,
                        1.6F, 0.6F);
            }
        }
    }

    /** Eruption column (r3, h10) of a surviving pillar. */
    private static void eruptEffect(ServerLevel server,
                                    DrakePillarEntity pillar) {
        for (int y = 0; y < 10; y += 2) {
            server.sendParticles(ParticleTypes.FLAME, pillar.getX(),
                    pillar.getY() + y, pillar.getZ(), 30,
                    1.5, 1.0, 1.5, 0.05);
        }
        server.sendParticles(ParticleTypes.LAVA, pillar.getX(),
                pillar.getY() + 1.0, pillar.getZ(), 20,
                1.5, 0.5, 1.5, 0.0);
        server.playSound(null, pillar.blockPosition(),
                SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE,
                2.5F, 0.6F);
    }

    private void discardSpawned() {
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        for (int id : partIds) {
            Entity e = id >= 0 ? server.getEntity(id) : null;
            if (e instanceof DorzelPartEntity) {
                e.discard();
            }
        }
        for (int id : pillarIds) {
            Entity e = id >= 0 ? server.getEntity(id) : null;
            if (e instanceof DrakePillarEntity) {
                e.discard();
            }
        }
        java.util.Arrays.fill(partIds, -1);
        java.util.Arrays.fill(pillarIds, -1);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide) {
            discardSpawned(); // README 7
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) {
            discardSpawned(); // README 7 (unload / death / kill)
        }
        super.remove(reason);
    }

    // ---- sounds / particles -----------------------------------------

    private void playMoveSound(ServerLevel server, Move move) {
        switch (move) {
            case AIR_BREATH, BREATH -> server.playSound(null,
                    blockPosition(), SoundEvents.ENDER_DRAGON_GROWL,
                    SoundSource.HOSTILE, 3.0F, 0.8F);
            case TAKEOFF -> server.playSound(null, blockPosition(),
                    SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE,
                    3.0F, 0.6F);
            case LAND -> server.playSound(null, blockPosition(),
                    SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE,
                    3.0F, 0.8F);
            case PILLARS -> server.playSound(null, blockPosition(),
                    SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE,
                    2.5F, 0.5F);
            case DOWN -> server.playSound(null, blockPosition(),
                    SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE,
                    3.0F, 0.5F);
            default -> { }
        }
    }

    private void tellNearby(ServerLevel server, String text) {
        for (Player p : server.players()) {
            if (p.distanceToSqr(this) < FIGHT_RANGE * FIGHT_RANGE) {
                p.displayClientMessage(Component.literal(text), true);
            }
        }
    }

    private int lastHiddenMask;

    private void effects(ServerLevel server, Step step) {
        Move move = step.move();
        int frame = step.frame();
        List<Zone> zones = step.zones();
        // Wing beats while airborne.
        if ((move == Move.FLIGHT || move == Move.AIR_BREATH
                || move == Move.TAKEOFF) && frame % 20 == 10) {
            server.playSound(null, blockPosition(),
                    SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE,
                    2.5F, 0.7F);
        }
        // Breath: a flame line head -> newest impact, burst there.
        for (Fire f : step.fire()) {
            if (f.expiresAt() == step.time() + 100 && !zones.isEmpty()) {
                Vec3 head = vec3(zones.get(0).center());
                Vec3 hit = vec3(f.center());
                for (int i = 0; i <= 16; i++) {
                    Vec3 p = head.lerp(hit, i / 16.0);
                    server.sendParticles(ParticleTypes.FLAME, p.x, p.y,
                            p.z, 3, 0.25, 0.25, 0.25, 0.02);
                }
                server.sendParticles(ParticleTypes.LAVA, hit.x, hit.y + 0.2,
                        hit.z, 6, 0.6, 0.1, 0.6, 0.0);
                server.playSound(null, hit.x, hit.y, hit.z,
                        SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE,
                        1.5F, 0.7F);
            }
        }
        // Lingering fire (README: r1.5, 100 ticks; no terrain fire).
        if (step.time() % 5 == 0) {
            for (Fire f : step.fire()) {
                server.sendParticles(ParticleTypes.FLAME, f.center().x(),
                        f.center().y() + 0.2, f.center().z(),
                        6, 0.9, 0.1, 0.9, 0.01);
                server.sendParticles(ParticleTypes.SMOKE, f.center().x(),
                        f.center().y() + 0.5, f.center().z(),
                        2, 0.8, 0.2, 0.8, 0.01);
            }
        }
        // Ground strikes.
        if ((move == Move.BITE && frame == 22)
                || (move == Move.WING && frame == 28)
                || (move == Move.TAIL && frame == 24)) {
            server.playSound(null, blockPosition(),
                    move == Move.BITE ? SoundEvents.EVOKER_FANGS_ATTACK
                            : SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.HOSTILE, 3.0F, 0.5F);
            if (move == Move.WING) {
                for (Zone z : zones) {
                    if ((z.part() == Part.LEFT_WING
                            || z.part() == Part.RIGHT_WING)
                            && z.bone().endsWith("_4")) {
                        server.sendParticles(ParticleTypes.EXPLOSION,
                                z.center().x(), getY() + 0.5,
                                z.center().z(), 3, 2.0, 0.2, 2.0, 0.0);
                    }
                }
            }
        }
        // Down exposure: blue ring around the head + notice.
        boolean exposed = step.exposed();
        if (exposed && !wasExposed) {
            tellNearby(server, "§bダウン！ 頭部が無防備（3秒）");
        }
        wasExposed = exposed;
        if (exposed && step.time() % 3 == 0 && !zones.isEmpty()) {
            Vec3 head = vec3(zones.get(0).center());
            for (int i = 0; i < 24; i++) {
                double a = Math.PI * 2 * i / 24;
                server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        head.x + Math.cos(a) * 2.2, head.y - 0.8,
                        head.z + Math.sin(a) * 2.2, 1, 0, 0, 0, 0);
            }
        }
        // Part-break notice (hidden mask grows).
        int mask = getHiddenMask();
        int gained = mask & ~lastHiddenMask;
        if (gained != 0) {
            String[] names = {"頭部（角）", "左翼", "右翼", "尻尾"};
            for (int i = 0; i < names.length; i++) {
                if ((gained & (1 << i)) != 0) {
                    tellNearby(server, "§6部位破壊: " + names[i]);
                }
            }
        }
        lastHiddenMask = mask;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        return false;
    }
}
