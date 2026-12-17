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
 * fix520: one invisible hitbox part of the Radius boss (hair
 * gems x4 + arms x2, per the Radius-08 specification; the body
 * hitbox is the boss entity itself, 6.0x9.9). Parts only follow
 * the parent and forward damage into its barrier, which counts
 * one hit per attack per tick across all parts. The visible
 * model is the single GeckoLib model on the parent.
 */
public class RadiusPartEntity extends Entity {

    public static final int PART_HAIR_LEFT_HIGH = 0;
    public static final int PART_HAIR_RIGHT_HIGH = 1;
    public static final int PART_HAIR_LEFT_LOW = 2;
    public static final int PART_HAIR_RIGHT_LOW = 3;
    public static final int PART_ARM_LEFT = 4;
    public static final int PART_ARM_RIGHT = 5;
    public static final int PART_COUNT = 6;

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

    public RadiusBossEntity getParentBoss() {
        Entity e = level().getEntity(getOwnerId());
        return e instanceof RadiusBossEntity boss ? boss : null;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return switch (getPart()) {
            case PART_ARM_LEFT, PART_ARM_RIGHT ->
                    EntityDimensions.scalable(2.4F, 3.6F);
            default -> EntityDimensions.scalable(2.4F, 2.4F);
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

    private void updatePartBox() {
        // Centres in boss-local space (+X viewer right, +Z
        // front, Y from the boss origin 0.6 above the floor):
        // hair gems follow the beam sockets, arms the hands.
        double[][] offsets = {
                {-5.32, 10.15, -0.51}, {5.32, 9.97, -0.50},
                {-4.93, 8.56, 1.39}, {4.93, 8.51, 1.37},
                {3.66, 6.18, 2.96}, {-3.66, 6.18, 2.96}};
        double[] o = offsets[getPart()];
        double rad = Math.toRadians(getYRot());
        double sin = Math.sin(rad);
        double cos = Math.cos(rad);
        double cx = getX() + o[0] * cos - o[2] * sin;
        double cz = getZ() + o[0] * sin + o[2] * cos;
        EntityDimensions d = getDimensions(getPose());
        double hw = d.width / 2.0;
        setBoundingBox(new net.minecraft.world.phys.AABB(
                cx - hw, getY() + o[1] - d.height / 2.0, cz - hw,
                cx + hw, getY() + o[1] + d.height / 2.0, cz + hw));
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_PART, 0);
        entityData.define(DATA_OWNER, -1);
    }

    @Override
    public void tick() {
        super.tick();
        RadiusBossEntity parent = getParentBoss();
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
        updatePartBox();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        RadiusBossEntity parent = getParentBoss();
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
