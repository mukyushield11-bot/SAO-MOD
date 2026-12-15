package com.example.saomod.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

/**
 * One body part of the multipart Radius boss (body / 4 wings /
 * 2 arms). The parent RadiusGeoEntity owns AI, HP and skills;
 * parts only follow it, carry a hitbox, forward damage to the
 * parent, and render their baked mesh group.
 */
public class RadiusPartEntity extends Entity {

    public static final int PART_BODY = 0;
    public static final int PART_WING_UPPER_RIGHT = 1;
    public static final int PART_WING_UPPER_LEFT = 2;
    public static final int PART_WING_LOWER_RIGHT = 3;
    public static final int PART_WING_LOWER_LEFT = 4;
    public static final int PART_ARM_RIGHT = 5;
    public static final int PART_ARM_LEFT = 6;
    public static final int PART_COUNT = 7;

    private static final EntityDataAccessor<Integer> DATA_PART =
            SynchedEntityData.defineId(RadiusPartEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_OWNER =
            SynchedEntityData.defineId(RadiusPartEntity.class,
                    EntityDataSerializers.INT);

    public RadiusPartEntity(EntityType<?> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    public void setup(int part, int ownerId) {
        entityData.set(DATA_PART, part);
        entityData.set(DATA_OWNER, ownerId);
        refreshDimensions();
    }

    public int getPart() {
        return entityData.get(DATA_PART);
    }

    public int getOwnerId() {
        return entityData.get(DATA_OWNER);
    }

    public RadiusGeoEntity getParentBoss() {
        Entity e = level().getEntity(getOwnerId());
        return e instanceof RadiusGeoEntity boss ? boss : null;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return switch (getPart()) {
            case PART_BODY -> EntityDimensions.scalable(6.0F, 9.9F);
            case PART_ARM_RIGHT, PART_ARM_LEFT ->
                    EntityDimensions.scalable(3.0F, 6.0F);
            default -> EntityDimensions.scalable(4.5F, 3.0F);
        };
    }

    @Override
    public void onSyncedDataUpdated(
            EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_PART.equals(key)) {
            refreshDimensions();
        }
    }

    @Override
    public net.minecraft.world.phys.AABB getBoundingBox() {
        double[][] offsets = {
                {0.0, 0.0, 0.0},
                {3.8, 3.4, 1.6}, {-3.8, 3.4, 1.6},
                {3.8, 1.6, 1.6}, {-3.8, 1.6, 1.6},
                {2.6, 1.2, -1.2}, {-2.6, 1.2, -1.2}};
        double[] o = offsets[getPart()];
        double rad = Math.toRadians(getYRot());
        double sin = Math.sin(rad);
        double cos = Math.cos(rad);
        double cx = getX() + o[0] * cos - o[2] * sin;
        double cz = getZ() + o[0] * sin + o[2] * cos;
        EntityDimensions d = getDimensions(getPose());
        double hw = d.width / 2.0;
        return new net.minecraft.world.phys.AABB(
                cx - hw, getY() + o[1], cz - hw,
                cx + hw, getY() + o[1] + d.height, cz + hw);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_PART, 0);
        entityData.define(DATA_OWNER, -1);
    }

    @Override
    public void tick() {
        super.tick();
        RadiusGeoEntity parent = getParentBoss();
        if (parent == null || !parent.isAlive()) {
            if (!level().isClientSide && tickCount > 5) {
                discard();
            }
            return;
        }
        setPos(parent.getX(), parent.getY(), parent.getZ());
        setYRot(parent.getYRot());
        setXRot(parent.getXRot());
        yRotO = parent.yRotO;
        xRotO = parent.xRotO;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        RadiusGeoEntity parent = getParentBoss();
        if (parent != null && source.getEntity() != parent) {
            return parent.hurt(source, amount);
        }
        return false;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(DATA_PART, tag.getInt("RadiusPart"));
        entityData.set(DATA_OWNER, tag.getInt("RadiusOwner"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("RadiusPart", getPart());
        tag.putInt("RadiusOwner", getOwnerId());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
