package com.example.saomod.entity;

import com.example.saomod.ModEntities;
import com.example.saomod.entity.skullreaper.SkullReaperFight;
import com.example.saomod.entity.skullreaper.SkullReaperFight.Action;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * fix523: ザ・スカル・リーパー, floor-75 boss, replaced by the
 * SkullReaper-01 GeckoLib model (3,153 cubes, 128 bones, 10
 * animations; far below the 102k-cube model that froze the
 * client, so no baked-mesh substitute is needed). The old
 * BossModel/BossSpriteData/rig model is deleted.
 *
 * <p>Stats, drops, Col payout, floor-boss progression (floor 76
 * unlock) stay with the BossEntity base (HP 500 / attack 26 /
 * speed 0.38, floor scaling on top). The fight itself follows
 * the SkullReaper-01 specification: first aggro plays the roar
 * (mouthparts deploy), then the five scythe clips
 * (slash_l/slash_r/cross/slam/combo, picked by the supplied
 * weights) are judged by the supplied baked scythe arcs
 * (SkullReaperFight/ReaperArcs, unmodified except package).
 * Position and yaw are fixed during a clip, per the spec.
 * Scythe damage keeps the previous special's 20 per swing
 * (placeholder; the ZIP leaves damage to the MOD).
 *
 * <p>The model origin is under the front leg pair and the body
 * trails ~24 blocks behind, so three invisible part hitboxes
 * (SkullReaperPartEntity) cover the mid body and tail.
 */
public class SkullReaperEntity extends BossEntity implements GeoEntity {

    /** Scythe damage per swing (previous special: 20, placeholder). */
    private static final float SCYTHE_DAMAGE = 20.0F;
    /** Stop chasing at this distance; scythe tips reach 11-12. */
    private static final double STRIKE_DISTANCE = 9.5;

    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(SkullReaperEntity.class,
                    EntityDataSerializers.INT);

    private final SkullReaperFight fight = new SkullReaperFight();
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private final int[] partIds =
            new int[SkullReaperPartEntity.PART_COUNT];
    private Action action;
    private double lockX;
    private double lockZ;
    private float lockYaw;
    private boolean roared;
    private int hurtAnimCooldown;

    public SkullReaperEntity(EntityType<? extends Monster> type,
                             Level level) {
        super(type, level, Kind.SKULL_REAPER);
        java.util.Arrays.fill(partIds, -1);
        this.xpReward = 1000;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ACTION, -1);
    }

    /** Current clip ordinal (SkullReaperFight.Action), -1 = none. */
    public int getActionOrdinal() {
        return entityData.get(DATA_ACTION);
    }

    // ---- animation --------------------------------------------------

    private static RawAnimation anim(String name, boolean loop) {
        RawAnimation raw = RawAnimation.begin();
        return loop ? raw.thenLoop("animation.skull_reaper." + name)
                : raw.thenPlay("animation.skull_reaper." + name);
    }

    private static final RawAnimation[] ACTION_ANIMS = {
            anim("slash_l", false), anim("slash_r", false),
            anim("cross", false), anim("slam", false),
            anim("combo", false), anim("roar", false),
            anim("walk", true), anim("idle", true),
            anim("hurt", false), anim("death", false)};

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
        // Transition 3 ticks: blends into the clip while the
        // judgement timeline (first arc at tick 13-14) is still
        // ahead, per the specification.
        AnimationController<SkullReaperEntity> controller =
                new AnimationController<>(this, "motion", 3, state -> {
                    int ordinal = getActionOrdinal();
                    RawAnimation next;
                    if (isDeadOrDying()) {
                        next = ACTION_ANIMS[Action.DEATH.ordinal()];
                    } else if (ordinal >= 0) {
                        next = ACTION_ANIMS[ordinal];
                    } else {
                        Vec3 vel = getDeltaMovement();
                        next = vel.x * vel.x + vel.z * vel.z > 0.0004
                                ? ACTION_ANIMS[Action.WALK.ordinal()]
                                : ACTION_ANIMS[Action.IDLE.ordinal()];
                    }
                    state.setAndContinue(next);
                    return PlayState.CONTINUE;
                });
        // Walk clip advances 1.25 blocks per 28 ticks; scale its
        // playback to the actual ground speed (spec). All other
        // clips play at 1x so judgement ticks stay aligned.
        controller.setAnimationSpeedHandler(entity -> {
            if (entity.getActionOrdinal() >= 0
                    || entity.isDeadOrDying()) {
                return 1.0;
            }
            Vec3 vel = entity.getDeltaMovement();
            double speed = Math.sqrt(vel.x * vel.x + vel.z * vel.z);
            return Math.max(0.4, Math.min(3.0, speed * 28.0 / 1.25));
        });
        controllers.add(controller);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // ---- AI / fight -------------------------------------------------

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                this, Player.class, 10, true, false,
                target -> !isAlliedSummon()
                        && target instanceof Player p
                        && !p.isCreative() && !p.isSpectator()));
    }

    /** Scythe reach is 11-12 blocks from the front legs. */
    @Override
    protected double specialRange() {
        return 13.0;
    }

    @Override
    protected void specialAttack(LivingEntity target) {
        if (action != null) {
            return;
        }
        beginAction(SkullReaperFight.pick(
                ThreadLocalRandom.current()), target);
    }

    private void beginAction(Action next, LivingEntity target) {
        Vec3 towards = target != null
                ? target.position().subtract(position())
                : getLookAngle();
        if (towards.x * towards.x + towards.z * towards.z < 1.0e-6) {
            towards = getLookAngle();
        }
        action = next;
        lockX = getX();
        lockZ = getZ();
        lockYaw = (float) Math.toDegrees(
                Math.atan2(-towards.x, towards.z));
        fight.begin(next,
                new SkullReaperFight.Point(getX(), getY(), getZ()),
                new SkullReaperFight.Point(towards.x, 0, towards.z));
        entityData.set(DATA_ACTION, next.ordinal());
        getNavigation().stop();
        if (next == Action.ROAR && level() instanceof ServerLevel server) {
            server.playSound(null, blockPosition(),
                    SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE,
                    2.0F, 0.55F);
        }
    }

    private void endAction() {
        action = null;
        entityData.set(DATA_ACTION, -1);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        maintainParts();
        if (hurtAnimCooldown > 0) {
            hurtAnimCooldown--;
        }
        if (action != null) {
            tickAction();
            return;
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            roared = false;
            return;
        }
        faceToward(target.position());
        if (!roared) {
            roared = true;
            beginAction(Action.ROAR, target);
            return;
        }
        double dist = Math.hypot(target.getX() - getX(),
                target.getZ() - getZ());
        if (dist > STRIKE_DISTANCE) {
            if (tickCount % 10 == 0) {
                getNavigation().moveTo(target, 1.0);
            }
        } else {
            getNavigation().stop();
        }
    }

    /** Position/yaw fixed for the clip; arcs judge the hits. */
    private void tickAction() {
        setPos(lockX, getY(), lockZ);
        setYRot(lockYaw);
        setYBodyRot(lockYaw);
        setYHeadRot(lockYaw);
        yRotO = lockYaw;
        Vec3 vel = getDeltaMovement();
        setDeltaMovement(0, vel.y, 0);
        getNavigation().stop();

        ServerLevel server = (ServerLevel) level();
        List<SkullReaperFight.Player> candidates = new ArrayList<>();
        for (Player p : server.players()) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && p.distanceToSqr(this) < 24.0 * 24.0) {
                candidates.add(new SkullReaperFight.Player(
                        p.getUUID(),
                        new SkullReaperFight.Point(
                                p.getX(), p.getY(), p.getZ()),
                        p.getBbHeight()));
            }
        }
        for (SkullReaperFight.Impact impact : fight.advance(candidates)) {
            Player victim = server.getPlayerByUUID(impact.id());
            if (victim == null || !victim.isAlive()) {
                continue;
            }
            if (victim.hurt(server.damageSources().mobAttack(this),
                    SCYTHE_DAMAGE)) {
                Vec3 dir = victim.position().subtract(position());
                if (dir.lengthSqr() > 0.01) {
                    victim.setDeltaMovement(dir.normalize().scale(0.9)
                            .add(0, 0.35, 0));
                    victim.hurtMarked = true;
                }
                server.sendParticles(ParticleTypes.CRIT,
                        impact.point().x(), impact.point().y(),
                        impact.point().z(), 24, 0.4, 0.4, 0.4, 0.1);
                server.playSound(null, victim.blockPosition(),
                        SoundEvents.PLAYER_ATTACK_SWEEP,
                        SoundSource.HOSTILE, 1.2F, 0.6F);
            }
        }
        if (fight.complete()) {
            endAction();
        }
    }

    private void faceToward(Vec3 pos) {
        double dx = pos.x - getX();
        double dz = pos.z - getZ();
        if (dx * dx + dz * dz < 1.0e-6) {
            return;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        // No vanilla melee: the scythe clips are the attack.
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean accepted = super.hurt(source, amount);
        if (accepted && !level().isClientSide && isAlive()
                && action == null && hurtAnimCooldown <= 0
                && source.getEntity() instanceof Player) {
            hurtAnimCooldown = 120;
            beginAction(Action.HURT, getTarget());
        }
        return accepted;
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide) {
            action = Action.DEATH;
            entityData.set(DATA_ACTION, Action.DEATH.ordinal());
            getNavigation().stop();
        }
        super.die(source);
    }

    /** Death clip is 70 ticks (front-to-back collapse). */
    @Override
    protected void tickDeath() {
        ++deathTime;
        if (deathTime >= Action.DEATH.length
                && !level().isClientSide) {
            remove(RemovalReason.KILLED);
        }
    }

    // ---- part hitboxes ----------------------------------------------

    private void maintainParts() {
        if (tickCount % 10 != 1 || !isAlive()) {
            return;
        }
        for (int part = 0; part < SkullReaperPartEntity.PART_COUNT;
                part++) {
            Entity existing = partIds[part] >= 0
                    ? level().getEntity(partIds[part]) : null;
            if (existing instanceof SkullReaperPartEntity partEntity
                    && partEntity.getOwnerId() == getId()
                    && partEntity.getPart() == part) {
                continue;
            }
            SkullReaperPartEntity partEntity =
                    new SkullReaperPartEntity(
                            ModEntities.SKULL_REAPER_PART.get(), level());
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
                if (part instanceof SkullReaperPartEntity) {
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
