package com.example.saomod.entity;

import com.example.saomod.entity.fuscus.FuscusFight.Move;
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
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * fix542: a rock hand/foot trap of Fuscus the Vacant Colossus
 * (floor 5, Fuscus-01). Spawned by FuscusEntity at the trap base
 * (floor point on the stepped blue line) with the boss's yaw;
 * the clip is seeked to the synced phase (README: the trap is
 * at phase 10 on the step tick, visible after phase 26). The
 * weak-point layer (weak_8/9 hand, weak_10/11 foot, or unlit)
 * runs on its own controller with zero blend, per the README.
 * Hits delegate to the owner, which resolves them in
 * FuscusFight.strike against the moving weak point.
 */
public class FuscusTrapEntity extends Entity implements GeoEntity {

    private static final EntityDataAccessor<Integer> DATA_OWNER =
            SynchedEntityData.defineId(FuscusTrapEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TRAP_ID =
            SynchedEntityData.defineId(FuscusTrapEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(FuscusTrapEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_START =
            SynchedEntityData.defineId(FuscusTrapEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_WEAK =
            SynchedEntityData.defineId(FuscusTrapEntity.class,
                    EntityDataSerializers.INT);

    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);

    public FuscusTrapEntity(EntityType<?> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    void setup(int ownerId, long trapId, Move move, long startTick) {
        entityData.set(DATA_OWNER, ownerId);
        entityData.set(DATA_TRAP_ID, (int) trapId);
        entityData.set(DATA_MOVE, move.ordinal());
        entityData.set(DATA_START, (int) startTick);
        entityData.set(DATA_WEAK, -1);
    }

    void setWeakSite(int site) {
        if (entityData.get(DATA_WEAK) != site) {
            entityData.set(DATA_WEAK, site);
        }
    }

    public Move move() {
        return Move.values()[entityData.get(DATA_MOVE)];
    }

    public boolean isHand() {
        return move().hand();
    }

    /** Current clip phase (README trap phase). */
    public int phase() {
        return (int) level().getGameTime()
                - entityData.get(DATA_START);
    }

    public boolean isVisiblePhase() {
        int p = phase();
        return p > 26 && p < (isHand() ? 92 : 78);
    }

    private FuscusEntity owner() {
        Entity e = level().getEntity(entityData.get(DATA_OWNER));
        return e instanceof FuscusEntity f ? f : null;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_OWNER, -1);
        entityData.define(DATA_TRAP_ID, 0);
        entityData.define(DATA_MOVE, Move.SNARE.ordinal());
        entityData.define(DATA_START, 0);
        entityData.define(DATA_WEAK, -1);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        FuscusEntity owner = owner();
        if ((owner == null || !owner.isAlive()) && tickCount > 5) {
            discard();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !isVisiblePhase()) {
            return false;
        }
        FuscusEntity owner = owner();
        if (owner == null || source.getEntity() == owner) {
            return false;
        }
        return owner.hurtFromTrap(entityData.get(DATA_TRAP_ID),
                this, source, amount);
    }

    @Override
    public boolean isPickable() {
        return isVisiblePhase() && !isRemoved();
    }

    @Override
    public boolean canBeHitByProjectile() {
        return isVisiblePhase() && !isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return true;
    }

    // ---- GeckoLib ---------------------------------------------------

    private RawAnimation motionClip() {
        Move m = move();
        return RawAnimation.begin().thenPlay(
                "animation." + (m.hand() ? "fuscus_hand"
                        : "fuscus_foot") + "." + m.clip());
    }

    private RawAnimation weakClip() {
        int site = entityData.get(DATA_WEAK);
        String base = isHand() ? "fuscus_hand" : "fuscus_foot";
        return RawAnimation.begin().thenLoop("animation." + base
                + "." + (site >= 0 ? "weak_" + site : "unlit"));
    }

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new ClipController(this));
        controllers.add(new AnimationController<>(this, "weak", 0,
                state -> {
                    state.setAndContinue(weakClip());
                    return PlayState.CONTINUE;
                }));
    }

    /** Starts the trap clip at the synced phase (Dorzel pattern). */
    static final class ClipController
            extends AnimationController<FuscusTrapEntity> {
        private final FuscusTrapEntity trap;
        private boolean pending = true;
        private double offset;

        ClipController(FuscusTrapEntity trap) {
            super(trap, "motion", 0, state -> {
                state.setAndContinue(trap.motionClip());
                return PlayState.CONTINUE;
            });
            this.trap = trap;
        }

        @Override
        protected double adjustTick(double tick) {
            double t = super.adjustTick(tick);
            if (getAnimationState() != State.RUNNING) {
                return t;
            }
            if (pending) {
                pending = false;
                offset = Math.max(0, trap.phase());
            }
            return t + offset;
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // ---- persistence / network --------------------------------------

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
