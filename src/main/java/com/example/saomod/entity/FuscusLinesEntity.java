package com.example.saomod.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * fix542: the four blue floor lines of Fuscus the Vacant
 * Colossus (floor 5, Fuscus-01 fuscus_lines model, static).
 * Placed at the boss origin with the boss's yaw; stepping on a
 * line triggers the matching rock hand/foot trap in
 * FuscusFight. Not pickable, not hittable.
 */
public class FuscusLinesEntity extends Entity implements GeoEntity {

    private static final EntityDataAccessor<Integer> DATA_OWNER =
            SynchedEntityData.defineId(FuscusLinesEntity.class,
                    EntityDataSerializers.INT);

    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);

    public FuscusLinesEntity(EntityType<?> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    void setup(int ownerId) {
        entityData.set(DATA_OWNER, ownerId);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_OWNER, -1);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        Entity e = level().getEntity(entityData.get(DATA_OWNER));
        if ((!(e instanceof FuscusEntity f) || !f.isAlive())
                && tickCount > 5) {
            discard();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
        // Static model: no controllers.
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
