package com.example.saomod.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * fix538: one of the Abyssal Horror's twelve escape fragments
 * (AbyssalHorror-01 abyssal_shard model, byte-for-byte). Spawned,
 * positioned and scaled every tick by the controller
 * (AbyssalHorrorEntity) from AbyssalHorrorFight.fragments();
 * a hit is forwarded to the controller, which asks the fight
 * whether this fragment may be struck (escape window, never the
 * last one). No AI, no gravity, not saved.
 */
public class AbyssalShardEntity extends Mob implements GeoEntity {

    private static final EntityDataAccessor<Integer> DATA_OWNER =
            SynchedEntityData.defineId(AbyssalShardEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FRAG_ID =
            SynchedEntityData.defineId(AbyssalShardEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SCALE =
            SynchedEntityData.defineId(AbyssalShardEntity.class,
                    EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_CAN_HIT =
            SynchedEntityData.defineId(AbyssalShardEntity.class,
                    EntityDataSerializers.BOOLEAN);

    private static final RawAnimation FLEE = RawAnimation.begin()
            .thenLoop("animation.abyssal_shard.flee");

    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);

    public AbyssalShardEntity(EntityType<? extends Mob> type,
                              Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_OWNER, -1);
        entityData.define(DATA_FRAG_ID, -1);
        entityData.define(DATA_SCALE, 1.0F);
        entityData.define(DATA_CAN_HIT, false);
    }

    void setOwner(int ownerId, int fragId) {
        entityData.set(DATA_OWNER, ownerId);
        entityData.set(DATA_FRAG_ID, fragId);
    }

    void setFragmentState(float scale, boolean canHit) {
        entityData.set(DATA_SCALE, scale);
        entityData.set(DATA_CAN_HIT, canHit);
    }

    public float getFragmentScale() {
        return entityData.get(DATA_SCALE);
    }

    public boolean canBeStruck() {
        return entityData.get(DATA_CAN_HIT);
    }

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "motion",
                0, state -> {
                    state.setAndContinue(FLEE);
                    return PlayState.CONTINUE;
                }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    protected void registerGoals() {
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || amount <= 0) {
            return false;
        }
        Entity owner = level().getEntity(entityData.get(DATA_OWNER));
        if (owner instanceof AbyssalHorrorEntity horror) {
            return horror.strikeShard(
                    entityData.get(DATA_FRAG_ID), source);
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        Entity owner = level().getEntity(entityData.get(DATA_OWNER));
        if ((owner == null || !owner.isAlive()) && tickCount > 5) {
            discard();
            return;
        }
        setDeltaMovement(0.0, 0.0, 0.0);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
