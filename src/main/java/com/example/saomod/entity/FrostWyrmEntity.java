package com.example.saomod.entity;

import com.example.saomod.ModEntities;
import com.example.saomod.entity.frostwyrm.FrostWyrmFight;
import com.example.saomod.entity.frostwyrm.FrostWyrmFight.Action;
import com.example.saomod.entity.frostwyrm.FrostWyrmFight.Body;
import com.example.saomod.entity.frostwyrm.FrostWyrmFight.Hit;
import com.example.saomod.entity.frostwyrm.FrostWyrmFight.Order;
import com.example.saomod.entity.frostwyrm.FrostWyrmFight.Step;
import com.example.saomod.entity.frostwyrm.FrostWyrmFight.Target;
import com.example.saomod.entity.frostwyrm.FrostWyrmFight.Vec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * fix524: ゼーファン・ザ・ホワイトウィルム, floor-55 boss
 * (and the floor-55 nest guardian -- same entity type, as
 * before), replaced by the FrostWyrm-01 GeckoLib model
 * (2,368 cubes, 53 bones, 8 animations; far below the
 * 102k-cube model that froze the client, so no baked-mesh
 * substitute is needed). The old BossModel/BossSpriteData/rig
 * model is deleted.
 *
 * <p>Stats, drops, Col payout and floor-boss progression stay
 * with the BossEntity base (HP 400 / attack 18 / speed 0.32,
 * floor scaling on top, クリスタライト・インゴット x2 drop).
 * The fight itself follows the FrostWyrm-01 specification via
 * the supplied server logic (FrostWyrmFight/GroundStrikes,
 * unmodified except package): it flies to a landing pad,
 * plants both feet, then attacks grounded -- ice breath
 * (front scan), two-hit claw, tail sweep judged by the baked
 * tail trajectory. First aggro plays the roar. This class is
 * the world wiring the specification asks the caller for:
 * both-feet support, pad safety and route clearance checks,
 * landing-pad search near the target, applying Step.move()
 * with collision exactly once, facing, animation sync
 * (action + tick + sequence, landing hold frozen), particles
 * and sounds, and damage on Hit.
 *
 * <p>Damage numbers are placeholders (the ZIP leaves them to
 * the MOD): breath 14 + slow/freeze, claw 18 per swing,
 * tail 20. Previous special was a 10-damage freezing breath
 * and 18 melee.
 *
 * <p>The model is ~12.5 blocks tall with a ~10-block tail, so
 * chest/neck and tail are covered by FrostWyrmPartEntity
 * hitboxes; the main hitbox is 5.0x8.0. In the floor-55 boss
 * hall (14-block ceiling) the cruise altitude (+4) keeps the
 * hitbox clear, but horns/wings may visually clip the roof
 * while flying -- in-game check needed.
 */
public class FrostWyrmEntity extends BossEntity implements GeoEntity {

    /** Placeholder damage per hit (ZIP leaves numbers to MOD). */
    private static final float BREATH_DAMAGE = 14.0F;
    private static final float CLAW_DAMAGE = 18.0F;
    private static final float TAIL_DAMAGE = 20.0F;
    /** Landing pads are searched around this range from the
     *  target so the breath (6.2-14.8) connects after landing. */
    private static final double PAD_RANGE = 9.5;

    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(FrostWyrmEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TICK =
            SynchedEntityData.defineId(FrostWyrmEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(FrostWyrmEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HOLD =
            SynchedEntityData.defineId(FrostWyrmEntity.class,
                    EntityDataSerializers.BOOLEAN);

    private final FrostWyrmFight fight = new FrostWyrmFight();
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private final int[] partIds =
            new int[FrostWyrmPartEntity.PART_COUNT];
    private Action prevAction = Action.IDLE;
    private int prevTick;
    private int seq;
    private boolean roared;
    private Vec3 home;
    private Vec suggestedPad;
    private Vec3 padTargetPos;
    private long padSearchedAt = -100L;
    private Vec3 lastPos;
    private int stuckTicks;
    private boolean forceUnclear;

    public FrostWyrmEntity(EntityType<? extends Monster> type,
                           Level level) {
        super(type, level, Kind.XRPHAN);
        java.util.Arrays.fill(partIds, -1);
        // Flight and grounded poses are both driven by the
        // fight logic's Step.move(); vanilla gravity would
        // fight it. BossEntity.isFlying() no longer covers
        // XRPHAN, so its old hover-chase stays off.
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ACTION, Action.IDLE.ordinal());
        entityData.define(DATA_TICK, 0);
        entityData.define(DATA_SEQ, 0);
        entityData.define(DATA_HOLD, false);
    }

    public int getActionOrdinal() {
        return entityData.get(DATA_ACTION);
    }

    public int getSeq() {
        return entityData.get(DATA_SEQ);
    }

    public boolean isHold() {
        return entityData.get(DATA_HOLD);
    }

    // ---- animation --------------------------------------------------

    private static RawAnimation anim(String name, boolean loop) {
        RawAnimation raw = RawAnimation.begin();
        return loop ? raw.thenLoop("animation.frost_wyrm." + name)
                : raw.thenPlay("animation.frost_wyrm." + name);
    }

    /** Indexed by FrostWyrmFight.Action ordinal. */
    private static final RawAnimation[] ACTION_ANIMS = {
            anim("idle", true), anim("takeoff", false),
            anim("fly", true), anim("land", false),
            anim("breath", false), anim("claw", false),
            anim("tail", false), anim("roar", false)};

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
        // Two controllers alternate by sequence parity so a
        // repeated clip (e.g. claw twice in a row) restarts
        // instead of being treated as already playing. The
        // landing hold (tick 28 until touchdown) freezes the
        // clip via the speed handler, per the specification.
        for (int i = 0; i < 2; i++) {
            final int parity = i;
            AnimationController<FrostWyrmEntity> controller =
                    new AnimationController<>(this, "motion" + i, 2,
                            state -> {
                                if ((getSeq() & 1) != parity) {
                                    return PlayState.STOP;
                                }
                                state.setAndContinue(ACTION_ANIMS[
                                        getActionOrdinal()]);
                                return PlayState.CONTINUE;
                            });
            controller.setAnimationSpeedHandler(
                    entity -> entity.isHold() ? 0.0 : 1.0);
            controllers.add(controller);
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // ---- AI / fight -------------------------------------------------

    @Override
    protected void registerGoals() {
        // No navigation/melee goals: movement is fight-driven.
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                this, Player.class, 10, true, false,
                target -> !isAlliedSummon()
                        && target instanceof Player p
                        && !p.isCreative() && !p.isSpectator()));
    }

    /** The old periodic breath special is replaced by the
     *  FrostWyrm-01 fight; BossEntity.tick must not fire it. */
    @Override
    protected double specialRange() {
        return 0.0;
    }

    @Override
    protected void specialAttack(LivingEntity target) {
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        // No vanilla melee: the grounded clips are the attack.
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

    @Override
    public boolean causeFallDamage(float distance, float multiplier,
                                   DamageSource source) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        maintainParts();
        if (home == null) {
            home = position();
        }
        Player target = validTarget();
        if (target == null) {
            roared = false;
        }
        Vec pad = refreshPad(target);
        Body body = bodyState(pad, target);
        Order order = decideOrder(body, target, pad);
        List<Target> candidates = candidates();
        Step step = fight.tick(body, order, candidates);
        applyStep(step, target);
    }

    private Player validTarget() {
        LivingEntity current = getTarget();
        if (current instanceof Player player && player.isAlive()
                && !player.isCreative() && !player.isSpectator()
                && distanceToSqr(player) < 96.0 * 96.0) {
            return player;
        }
        if (current != null) {
            setTarget(null);
        }
        return null;
    }

    private List<Target> candidates() {
        ServerLevel server = (ServerLevel) level();
        List<Target> list = new ArrayList<>();
        for (Player p : server.players()) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && p.distanceToSqr(this) < 24.0 * 24.0
                    && hasLineOfSight(p)) {
                list.add(new Target(p.getUUID(),
                        new Vec(p.getX(), p.getY(), p.getZ()),
                        p.getBbHeight()));
            }
        }
        return list;
    }

    /**
     * Landing-pad suggestion for this tick, or null when no
     * flight is needed (grounded in attack range) or no safe
     * pad was found. Cached briefly; re-searched when the
     * target moves or the pad stops being safe.
     */
    private Vec refreshPad(Player target) {
        Action phase = fight.current();
        boolean airborne = !phase.grounded();
        boolean needPad;
        if (target == null) {
            needPad = airborne;
        } else if (airborne) {
            needPad = fight.destination().isEmpty();
        } else if (phase == Action.IDLE) {
            needPad = !inAttackRange(target);
        } else {
            needPad = false;
        }
        if (!needPad) {
            return fight.destination().orElse(null);
        }
        long now = level().getGameTime();
        Vec3 anchor = target != null ? target.position() : home;
        boolean stale = suggestedPad == null
                || now - padSearchedAt > 20
                || padTargetPos == null
                || padTargetPos.distanceToSqr(anchor) > 25.0
                || !padSafeAt(suggestedPad, anchor);
        if (stale) {
            padSearchedAt = now;
            padTargetPos = anchor;
            suggestedPad = target != null
                    ? findPad(target.position())
                    : findPadNear(home);
            if (suggestedPad == null && airborne) {
                // Last resort: the ground below, so it never
                // hovers forever waiting for a pad.
                suggestedPad = groundBelow(position());
            }
        }
        return suggestedPad;
    }

    /** Mirrors FrostWyrmFight.choose's grounded attack ranges. */
    private boolean inAttackRange(Player target) {
        double dx = target.getX() - getX();
        double dz = target.getZ() - getZ();
        double h = Math.hypot(dx, dz);
        return Math.abs(target.getY() - getY()) < 2.3
                && h >= 0.3 && h <= 14.8;
    }

    private Order decideOrder(Body body, Player target, Vec pad) {
        Action phase = fight.current();
        if (target == null) {
            if (!phase.grounded() && pad != null) {
                return Order.flyTo(pad);
            }
            return Order.WAIT;
        }
        if (phase == Action.IDLE && body.planted() && !roared) {
            return new Order(Action.ROAR,
                    new Vec(target.getX() - getX(), 0,
                            target.getZ() - getZ()));
        }
        return fight.choose(body,
                new Target(target.getUUID(),
                        new Vec(target.getX(), target.getY(),
                                target.getZ()),
                        target.getBbHeight()),
                pad);
    }

    private void applyStep(Step step, Player target) {
        ServerLevel server = (ServerLevel) level();
        boolean entered = step.action() != prevAction;
        int tickBefore = prevTick;
        if (entered) {
            seq++;
            if (step.action() == Action.ROAR) {
                roared = true;
                server.playSound(null, blockPosition(),
                        SoundEvents.ENDER_DRAGON_GROWL,
                        SoundSource.HOSTILE, 2.4F, 0.8F);
            } else if (step.action() == Action.TAKEOFF) {
                server.playSound(null, blockPosition(),
                        SoundEvents.ENDER_DRAGON_FLAP,
                        SoundSource.HOSTILE, 2.0F, 0.9F);
            }
        }
        boolean hold = step.action() == Action.LAND
                && step.tick() == 28
                && prevAction == Action.LAND && prevTick == 28;
        entityData.set(DATA_ACTION, step.action().ordinal());
        entityData.set(DATA_TICK, step.tick());
        entityData.set(DATA_SEQ, seq);
        entityData.set(DATA_HOLD, hold);
        prevAction = step.action();
        prevTick = step.tick();

        // Facing: snap for grounded clips so the model matches
        // the judgement direction, turn smoothly in flight.
        Vec facing = step.facing();
        float desiredYaw = (float) Math.toDegrees(
                Math.atan2(-facing.x(), facing.z()));
        float yaw = step.action().grounded()
                ? desiredYaw
                : turnToward(getYRot(), desiredYaw, 8.0F);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);

        // Apply the movement request exactly once, with
        // collision. Delta is then zeroed so vanilla travel
        // does not apply it a second time next tick; external
        // knockback between ticks still travels normally and
        // can displace a grounded attack (the fight logic
        // cancels it past 0.30 blocks, per the specification).
        Vec move = step.move();
        if (move.norm() > 1.0e-9) {
            move(MoverType.SELF,
                    new Vec3(move.x(), move.y(), move.z()));
        }
        setDeltaMovement(Vec3.ZERO);
        getNavigation().stop();

        // Stuck against a pillar/wall the sampled route check
        // missed: drop the pad (clear=false next tick makes
        // the fight logic abandon it) and search again.
        if (!step.action().grounded() && step.move().norm() > 0.05
                && lastPos != null
                && position().distanceToSqr(lastPos) < 0.0004) {
            if (++stuckTicks > 30) {
                stuckTicks = 0;
                forceUnclear = true;
                suggestedPad = null;
                padSearchedAt = -100L;
            }
        } else {
            stuckTicks = 0;
        }
        lastPos = position();

        for (Hit hit : step.hits()) {
            Player victim = server.getPlayerByUUID(hit.target());
            if (victim != null && victim.isAlive()) {
                applyHit(server, victim, hit.action());
            }
        }
        effects(server, step, tickBefore);
    }

    private void applyHit(ServerLevel server, Player victim,
                          Action action) {
        float damage = switch (action) {
            case BREATH -> BREATH_DAMAGE;
            case CLAW -> CLAW_DAMAGE;
            default -> TAIL_DAMAGE;
        };
        if (!victim.hurt(server.damageSources().mobAttack(this),
                damage)) {
            return;
        }
        if (action == Action.BREATH) {
            victim.addEffect(new MobEffectInstance(
                    MobEffects.MOVEMENT_SLOWDOWN, 100, 2));
            victim.setTicksFrozen(Math.min(
                    victim.getTicksRequiredToFreeze(),
                    victim.getTicksFrozen() + 120));
        }
        Vec3 dir = victim.position().subtract(position());
        dir = new Vec3(dir.x, 0, dir.z);
        if (dir.lengthSqr() > 0.01) {
            double power = action == Action.TAIL ? 1.1 : 0.7;
            victim.setDeltaMovement(dir.normalize().scale(power)
                    .add(0, 0.35, 0));
            victim.hurtMarked = true;
        }
        server.sendParticles(
                net.minecraft.core.particles.ParticleTypes.SNOWFLAKE,
                victim.getX(), victim.getY() + 1.0, victim.getZ(),
                24, 0.4, 0.5, 0.4, 0.08);
        server.playSound(null, victim.blockPosition(),
                SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.HOSTILE, 1.2F, 0.6F);
    }

    /** Particles/sounds for the current clip (MOD-side, per
     *  the specification; judgement stays server-side). */
    private void effects(ServerLevel server, Step step,
                         int tickBefore) {
        Vec facing = step.facing();
        Vec3 fwd = new Vec3(facing.x(), 0, facing.z());
        switch (step.action()) {
            case BREATH -> {
                if (step.tick() >= 20 && step.tick() <= 56
                        && step.tick() % 2 == 0) {
                    // Head is up and slightly forward of origin.
                    Vec3 mouth = position().add(fwd.scale(4.5))
                            .add(0, 5.8, 0);
                    for (int i = 0; i < 10; i++) {
                        Vec3 vel = fwd.scale(0.55)
                                .add((random.nextDouble() - 0.5) * 0.22,
                                        -0.06
                                                + (random.nextDouble()
                                                        - 0.5) * 0.1,
                                        (random.nextDouble() - 0.5)
                                                * 0.22);
                        server.sendParticles(
                                net.minecraft.core.particles
                                        .ParticleTypes.SNOWFLAKE,
                                mouth.x, mouth.y, mouth.z,
                                0, vel.x, vel.y, vel.z, 1.0);
                    }
                    server.sendParticles(
                            net.minecraft.core.particles
                                    .ParticleTypes.CLOUD,
                            mouth.x, mouth.y, mouth.z,
                            3, 0.5, 0.4, 0.5, 0.03);
                }
            }
            case CLAW -> {
                if (step.tick() == 17 || step.tick() == 35) {
                    Vec3 front = position().add(fwd.scale(4.0))
                            .add(0, 2.0, 0);
                    server.sendParticles(
                            net.minecraft.core.particles
                                    .ParticleTypes.SNOWFLAKE,
                            front.x, front.y, front.z,
                            36, 1.6, 1.2, 1.6, 0.12);
                    server.playSound(null, blockPosition(),
                            SoundEvents.PLAYER_ATTACK_SWEEP,
                            SoundSource.HOSTILE, 1.6F, 0.5F);
                }
            }
            case TAIL -> {
                if (step.tick() == 27) {
                    Vec3 behind = position().subtract(fwd.scale(6.0))
                            .add(0, 2.0, 0);
                    server.sendParticles(
                            net.minecraft.core.particles
                                    .ParticleTypes.SNOWFLAKE,
                            behind.x, behind.y, behind.z,
                            36, 2.0, 1.0, 2.0, 0.12);
                    server.playSound(null, blockPosition(),
                            SoundEvents.PLAYER_ATTACK_SWEEP,
                            SoundSource.HOSTILE, 1.6F, 0.45F);
                }
            }
            case TAKEOFF, FLY -> {
                if (step.tick() % 6 == 0) {
                    server.sendParticles(
                            net.minecraft.core.particles
                                    .ParticleTypes.SNOWFLAKE,
                            getX(), getY() + 0.5, getZ(),
                            8, 3.0, 0.3, 3.0, 0.05);
                }
            }
            case LAND -> {
                if (step.tick() == 28 && tickBefore < 28) {
                    server.sendParticles(
                            net.minecraft.core.particles
                                    .ParticleTypes.CLOUD,
                            getX(), getY() + 0.4, getZ(),
                            30, 3.0, 0.3, 3.0, 0.06);
                    server.playSound(null, blockPosition(),
                            SoundEvents.ENDER_DRAGON_FLAP,
                            SoundSource.HOSTILE, 1.8F, 0.7F);
                }
            }
            default -> {
            }
        }
    }

    private static float turnToward(float from, float to, float max) {
        float diff = net.minecraft.util.Mth.wrapDegrees(to - from);
        return from + Math.max(-max, Math.min(max, diff));
    }

    // ---- world checks the specification asks the caller for -------

    private Body bodyState(Vec pad, Player target) {
        Vec pos = new Vec(getX(), getY(), getZ());
        double[] support = supportAt(pos, getYRot());
        boolean supported = support != null;
        boolean onGroundFlag = onGround()
                || (supported && support[0] <= 0.4);
        Vec effective = fight.destination().orElse(pad);
        Vec3 anchor = target != null ? target.position() : home;
        boolean padSafe = effective == null
                || padSafeAt(effective, anchor);
        boolean clear = !forceUnclear && (effective == null
                ? headroomAt(pos)
                : clearRoute(pos, effective));
        forceUnclear = false;
        return new Body(pos, onGroundFlag, supported, padSafe, clear);
    }

    /**
     * Both-feet support at a feet position facing yawDeg.
     * Feet sit ~2.6 to each side and ~0.7 forward of the
     * origin. Returns {largest drop to a foot's support top}
     * or null when either foot has no solid top within
     * [y-1.2, y+0.05].
     */
    private double[] supportAt(Vec feet, float yawDeg) {
        double rad = Math.toRadians(yawDeg);
        double fwdX = -Math.sin(rad);
        double fwdZ = Math.cos(rad);
        double sideX = Math.cos(rad);
        double sideZ = Math.sin(rad);
        double worst = 0.0;
        for (double side : new double[]{-2.6, 2.6}) {
            double x = feet.x() + sideX * side + fwdX * 0.7;
            double z = feet.z() + sideZ * side + fwdZ * 0.7;
            Double top = supportTop(x, z, feet.y());
            if (top == null) {
                return null;
            }
            worst = Math.max(worst, feet.y() - top);
        }
        return new double[]{worst};
    }

    /** Highest sturdy top at (x,z) within [y-1.2, y+0.05]. */
    private Double supportTop(double x, double z, double y) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        for (int by = (int) Math.floor(y + 0.05);
                by >= (int) Math.floor(y - 1.2); by--) {
            BlockPos pos = new BlockPos(bx, by, bz);
            BlockState state = level().getBlockState(pos);
            if (!state.isFaceSturdy(level(), pos, Direction.UP)) {
                continue;
            }
            double top = by + state.getCollisionShape(level(), pos)
                    .max(Direction.Axis.Y);
            if (top <= y + 0.05 && top >= y - 1.2) {
                return top;
            }
        }
        return null;
    }

    /** Pad is usable: both feet supported (facing the anchor),
     *  body space free, not standing in fluid. */
    private boolean padSafeAt(Vec pad, Vec3 anchor) {
        float yaw = (float) Math.toDegrees(Math.atan2(
                -(anchor.x - pad.x()), anchor.z - pad.z()));
        if (supportAt(pad, yaw) == null) {
            return false;
        }
        BlockPos feet = BlockPos.containing(
                pad.x(), pad.y() + 0.1, pad.z());
        if (!level().getFluidState(feet).isEmpty()) {
            return false;
        }
        return headroomAt(pad);
    }

    /** Body space (slightly shrunk hitbox) free at feet pos. */
    private boolean headroomAt(Vec feet) {
        AABB box = new AABB(feet.x() - 2.3, feet.y() + 0.05,
                feet.z() - 2.3, feet.x() + 2.3, feet.y() + 7.6,
                feet.z() + 2.3);
        return level().noCollision(this, box);
    }

    /** Route clearance sampled at cruise height with a shrunk
     *  box, so pillars/walls on the way refuse the flight
     *  instead of the model grinding through them. */
    private boolean clearRoute(Vec from, Vec pad) {
        double cruiseY = Math.max(from.y(), pad.y()) + 4.0;
        for (double t : new double[]{0.0, 0.25, 0.5, 0.75, 1.0}) {
            double x = from.x() + (pad.x() - from.x()) * t;
            double z = from.z() + (pad.z() - from.z()) * t;
            double y = cruiseY;
            AABB box = new AABB(x - 1.8, y, z - 1.8,
                    x + 1.8, y + 6.0, z + 1.8);
            if (!level().noCollision(this, box)) {
                return false;
            }
        }
        return true;
    }

    /** Ground top at (x,z) searching down from refY+2. */
    private Double groundTop(double x, double z, double refY) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        for (int by = (int) Math.floor(refY) + 2;
                by >= (int) Math.floor(refY) - 12; by--) {
            BlockPos pos = new BlockPos(bx, by, bz);
            BlockState state = level().getBlockState(pos);
            if (!state.isFaceSturdy(level(), pos, Direction.UP)) {
                continue;
            }
            return by + state.getCollisionShape(level(), pos)
                    .max(Direction.Axis.Y);
        }
        return null;
    }

    private Vec groundBelow(Vec3 pos) {
        Double top = groundTop(pos.x, pos.z, pos.y);
        return top == null ? null : new Vec(pos.x, top, pos.z);
    }

    /** Safe landing pad near the target, preferring breath
     *  range and a short flight. Null when none is safe. */
    private Vec findPad(Vec3 targetPos) {
        Vec best = null;
        double bestScore = Double.MAX_VALUE;
        double baseAngle = Math.atan2(getZ() - targetPos.z,
                getX() - targetPos.x);
        for (double radius : new double[]{
                PAD_RANGE, 11.5, 7.5, 13.5}) {
            for (int i = 0; i < 12; i++) {
                double angle = baseAngle
                        + i * (Math.PI * 2.0 / 12.0);
                double x = targetPos.x + Math.cos(angle) * radius;
                double z = targetPos.z + Math.sin(angle) * radius;
                Double top = groundTop(x, z, targetPos.y);
                if (top == null) {
                    continue;
                }
                Vec pad = new Vec(x, top, z);
                if (fight.current().grounded()
                        && pad.sub(new Vec(getX(), getY(), getZ()))
                                .norm() < 1.0) {
                    continue;
                }
                if (!padSafeAt(pad, targetPos)
                        || !clearRoute(
                                new Vec(getX(), getY(), getZ()), pad)) {
                    continue;
                }
                double score = pad.sub(
                        new Vec(getX(), getY(), getZ())).norm()
                        + Math.abs(radius - PAD_RANGE) * 2.0;
                if (score < bestScore) {
                    bestScore = score;
                    best = pad;
                }
            }
            if (best != null) {
                break;
            }
        }
        return best;
    }

    /** Safe pad at/near home for returning after losing target. */
    private Vec findPadNear(Vec3 anchor) {
        Vec direct = groundBelow(anchor);
        if (direct != null && padSafeAt(direct, anchor)
                && clearRoute(new Vec(getX(), getY(), getZ()),
                        direct)) {
            return direct;
        }
        return findPad(anchor);
    }

    // ---- part hitboxes ----------------------------------------------

    private void maintainParts() {
        if (tickCount % 10 != 1 || !isAlive()) {
            return;
        }
        for (int part = 0; part < FrostWyrmPartEntity.PART_COUNT;
                part++) {
            Entity existing = partIds[part] >= 0
                    ? level().getEntity(partIds[part]) : null;
            if (existing instanceof FrostWyrmPartEntity partEntity
                    && partEntity.getOwnerId() == getId()
                    && partEntity.getPart() == part) {
                continue;
            }
            FrostWyrmPartEntity partEntity =
                    new FrostWyrmPartEntity(
                            ModEntities.XRPHAN_PART.get(), level());
            partEntity.setup(part, getId());
            partEntity.setPos(getX(), getY(), getZ());
            partEntity.setYRot(getYRot());
            if (level().addFreshEntity(partEntity)) {
                partIds[part] = partEntity.getId();
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide
                && level() instanceof ServerLevel server) {
            for (int id : partIds) {
                Entity part = id >= 0 ? server.getEntity(id) : null;
                if (part instanceof FrostWyrmPartEntity) {
                    part.discard();
                }
            }
        }
        super.remove(reason);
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
