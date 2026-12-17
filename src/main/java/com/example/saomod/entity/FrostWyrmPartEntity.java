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
 * fix524: invisible hitbox part of ゼーファン (FrostWyrm-01
 * model). The boss entity's own 5.0x8.0 hitbox covers the legs
 * and lower body; the model is ~12.5 blocks tall at the horns
 * with a ~10-block tail behind the origin, so two parts cover
 * the chest/neck and the mid tail and forward damage to the
 * parent. The visible model is the single GeckoLib model on
 * the parent. Part boxes follow the parent's position/yaw
 * only -- they do not track neck/tail animation, so they are
 * approximations (same approach as SkullReaperPartEntity).
 */
public class FrostWyrmPartEntity extends Entity {

    public static final int PART_COUNT = 2;

    private static final EntityDataAccessor<Integer> DATA_PART =
            SynchedEntityData.defineId(FrostWyrmPartEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_OWNER =
            SynchedEntityData.defineId(FrostWyrmPartEntity.class,
                    EntityDataSerializers.INT);

    public FrostWyrmPartEntity(EntityType<?> type, Level level) {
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

    public FrostWyrmEntity getParentBoss() {
        Entity e = level().getEntity(getOwnerId());
        return e instanceof FrostWyrmEntity boss ? boss : null;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return switch (getPart()) {
            // Chest / neck base, above the main hitbox.
            case 0 -> EntityDimensions.scalable(4.0F, 6.0F);
            // Mid tail, behind the main hitbox.
            default -> EntityDimensions.scalable(4.0F, 4.0F);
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
        // Centres in boss-local space (+Z front, Y from the feet
        // origin): chest/neck rises ~7.5 up and slightly
        // forward, the tail trails ~5.5 behind at ~2 up.
        double[][] offsets = {
                {0.0, 7.5, 0.5}, {0.0, 2.0, -5.5}};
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
        FrostWyrmEntity parent = getParentBoss();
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
        FrostWyrmEntity parent = getParentBoss();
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
        entityData.set(DATA_PART, tag.getInt("FrostWyrmPart"));
        entityData.set(DATA_OWNER, tag.getInt("FrostWyrmOwner"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("FrostWyrmPart", getPart());
        tag.putInt("FrostWyrmOwner", getOwnerId());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
