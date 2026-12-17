package com.example.saomod.entity;

import com.example.saomod.entity.illfang.IllfangFight;
import com.example.saomod.entity.illfang.IllfangFight.Move;
import com.example.saomod.entity.illfang.IllfangFight.Rig;
import com.example.saomod.entity.illfang.IllfangFight.Step;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * fix526: ルイン・コボルト・センチネル, Illfang's guard
 * (Illfang-01 GeckoLib model, 1,128 cubes, long spear + small
 * shield). Three of them guard the floor-1 boss, spawned once
 * per fight by IllfangEntity.placeGuards (killed slots do not
 * respawn); they do not appear in the field. This replaces the
 * old kobold-warrior sentinels beside Illfang (the field
 * kobold warrior itself is unchanged).
 *
 * <p>Fight per the Illfang-01 specification (supplied
 * IllfangFight logic, package name only changed): spear stab,
 * and a shield block that cuts frontal damage to 35% during
 * ticks 8-27 of the block clip. Numbers are the
 * specification's initial values (placeholder): HP 32, stab 4.
 */
public class RuinSentinelEntity extends Monster
        implements GeoEntity, IllfangActor {

    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(RuinSentinelEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(RuinSentinelEntity.class,
                    EntityDataSerializers.INT);

    private IllfangFight fight = IllfangFight.sentinel(0);
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private Move prevMove = Move.IDLE;
    private int seq;
    private Step lastStep;

    public RuinSentinelEntity(EntityType<? extends Monster> type,
                              Level level) {
        super(type, level);
        this.xpReward = 20;
        setPersistenceRequired();
    }

    /** Guard slot 0-2 (staggers recovery / block pattern). */
    public void setSlot(int slot) {
        fight = IllfangFight.sentinel(slot);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, IllfangFight.SENTINEL_HP)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_MOVE, Move.IDLE.ordinal());
        entityData.define(DATA_SEQ, 0);
    }

    @Override
    public int getRigOrdinal() {
        return Rig.SENTINEL.ordinal();
    }

    @Override
    public int getMoveOrdinal() {
        return entityData.get(DATA_MOVE);
    }

    @Override
    public int getSeq() {
        return entityData.get(DATA_SEQ);
    }

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
        IllfangActor.registerControllers(controllers, this);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    protected void registerGoals() {
        // No navigation/melee goals: movement is fight-driven.
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                this, Player.class, 10, true, false,
                target -> target instanceof Player p
                        && !p.isCreative() && !p.isSpectator()));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        // No vanilla melee: the spear clip is the attack.
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Shield block: frontal damage cut to 35% on block
        // frames (specification, via the last Step).
        if (!level().isClientSide && lastStep != null) {
            amount *= (float) lastStep.incomingMultiplier(
                    IllfangActor.directionTo(this,
                            source.getEntity()));
        }
        boolean accepted = super.hurt(source, amount);
        if (accepted && !level().isClientSide && isAlive()
                && source.getEntity() instanceof Player player
                && !player.isCreative() && !player.isSpectator()) {
            setTarget(player);
        }
        return accepted;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        Step step = IllfangActor.drive(this, fight);
        lastStep = step;
        if (step.move() != prevMove) {
            seq++;
            IllfangActor.playMoveSound(this, step.move());
        }
        prevMove = step.move();
        entityData.set(DATA_MOVE, step.move().ordinal());
        entityData.set(DATA_SEQ, seq);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        IllfangActor.saveSnapshot(tag, fight);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        IllfangFight restored = IllfangActor.loadSnapshot(tag);
        if (restored != null) {
            fight = restored;
            prevMove = restored.snapshot().move();
            entityData.set(DATA_MOVE, prevMove.ordinal());
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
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
