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

/**
 * fix535: invisible hitbox of Dorzel the Chaos Drake (Skull
 * Reaper part pattern). The drake is 31.7 wide / 24.8 long and
 * flies ~7 blocks up via its clips while the entity stays on
 * the floor, so 20 of these 3-block boxes are moved by the boss
 * every tick onto ChaosDrakeFight's judgement spheres (head,
 * neck, chest, hips, 6 per wing, 4 on the tail). A hit is
 * forwarded to the boss, which resolves the contact sphere
 * (hitAt) itself; boxes whose bone was cut off go inactive.
 */
public class DorzelPartEntity extends Entity {

    public static final float SIZE = 3.0F;

    private static final EntityDataAccessor<Integer> DATA_OWNER =
            SynchedEntityData.defineId(DorzelPartEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_ACTIVE =
            SynchedEntityData.defineId(DorzelPartEntity.class,
                    EntityDataSerializers.BOOLEAN);

    public DorzelPartEntity(EntityType<?> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    void setOwnerId(int id) {
        entityData.set(DATA_OWNER, id);
    }

    public int getOwnerId() {
        return entityData.get(DATA_OWNER);
    }

    void setActive(boolean active) {
        if (entityData.get(DATA_ACTIVE) != active) {
            entityData.set(DATA_ACTIVE, active);
        }
    }

    public boolean isActive() {
        return entityData.get(DATA_ACTIVE);
    }

    private DorzelEntity owner() {
        Entity e = level().getEntity(getOwnerId());
        return e instanceof DorzelEntity d ? d : null;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_OWNER, -1);
        entityData.define(DATA_ACTIVE, true);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        DorzelEntity owner = owner();
        if ((owner == null || !owner.isAlive()) && tickCount > 5) {
            discard();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !isActive()) {
            return false;
        }
        DorzelEntity owner = owner();
        if (owner == null || source.getEntity() == owner) {
            return false;
        }
        return owner.hurtFromPart(this, source, amount);
    }

    @Override
    public boolean isPickable() {
        return isActive();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /** Same entity for attack purposes (no friendly sweep etc.). */
    @Override
    public boolean is(Entity entity) {
        return this == entity || owner() == entity;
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
