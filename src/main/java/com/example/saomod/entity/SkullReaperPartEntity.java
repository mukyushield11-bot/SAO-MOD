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
 * fix523: invisible hitbox part of the Skull Reaper. The model
 * origin sits under the front leg pair and the segmented body
 * trails ~24 blocks behind it, so the boss entity's own hitbox
 * only covers the head/front; three parts cover the mid body
 * and tail and forward damage to the parent. The visible model
 * is the single GeckoLib model on the parent.
 */
public class SkullReaperPartEntity extends Entity {

    public static final int PART_COUNT = 3;

    private static final EntityDataAccessor<Integer> DATA_PART =
            SynchedEntityData.defineId(SkullReaperPartEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_OWNER =
            SynchedEntityData.defineId(SkullReaperPartEntity.class,
                    EntityDataSerializers.INT);

    public SkullReaperPartEntity(EntityType<?> type, Level level) {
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

    public SkullReaperEntity getParentBoss() {
        Entity e = level().getEntity(getOwnerId());
        return e instanceof SkullReaperEntity boss ? boss : null;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return switch (getPart()) {
            case 0 -> EntityDimensions.scalable(5.0F, 7.0F);
            case 1 -> EntityDimensions.scalable(5.0F, 6.0F);
            default -> EntityDimensions.scalable(4.0F, 5.0F);
        };
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_PART.equals(key)) {
            refreshDimensions();
        }
    }

    private void updatePartBox() {
        // Centres in boss-local space (+Z front, Y from the boss
        // origin at the front legs): the body trails behind.
        double[][] offsets = {
                {0.0, 4.0, -7.0}, {0.0, 3.5, -14.0},
                {0.0, 3.0, -21.0}};
        double[] o = offsets[Math.min(getPart(), PART_COUNT - 1)];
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
        SkullReaperEntity parent = getParentBoss();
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
        SkullReaperEntity parent = getParentBoss();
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
        entityData.set(DATA_PART, tag.getInt("SkullReaperPart"));
        entityData.set(DATA_OWNER, tag.getInt("SkullReaperOwner"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("SkullReaperPart", getPart());
        tag.putInt("SkullReaperOwner", getOwnerId());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
