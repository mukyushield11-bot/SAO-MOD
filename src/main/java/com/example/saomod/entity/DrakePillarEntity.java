package com.example.saomod.entity;

import com.example.saomod.entity.drake.ChaosDrakeFight.Hit;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * fix535: one of Dorzel's three fire pillars (ChaosDrake-03
 * drake_pillar model, 5.5 blocks). Spawned by DorzelEntity at
 * pillar-cast tick 5 (rise clip), attackable until tick 79;
 * every accepted hit goes to ChaosDrakeFight.hitPillar(id)
 * (element multiplier applies, the boss HP is untouched). A
 * broken pillar vanishes at once; survivors at tick 80 play the
 * erupt clip and are removed after it. Not saved (the fight
 * state is not saved either).
 */
public class DrakePillarEntity extends Entity implements GeoEntity {

    public static final float HEIGHT = 5.5F;
    /** Erupt clip is 0.5 s; keep a couple of ticks for the blend. */
    private static final int ERUPT_TICKS = 12;

    private static final EntityDataAccessor<Integer> DATA_OWNER =
            SynchedEntityData.defineId(DrakePillarEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SLOT =
            SynchedEntityData.defineId(DrakePillarEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_ERUPT =
            SynchedEntityData.defineId(DrakePillarEntity.class,
                    EntityDataSerializers.BOOLEAN);

    private static final RawAnimation RISE =
            RawAnimation.begin().thenPlay("animation.drake_pillar.rise");
    private static final RawAnimation ERUPT =
            RawAnimation.begin().thenPlay("animation.drake_pillar.erupt");

    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private int eruptAge;
    private int shownHp = -1;
    /** Vanilla-like 10-tick invulnerability window. */
    private int lastHurtTick = -100;
    private float lastHurtAmount;

    public DrakePillarEntity(EntityType<?> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    void setup(int ownerId, int slot) {
        entityData.set(DATA_OWNER, ownerId);
        entityData.set(DATA_SLOT, slot);
    }

    public int getSlot() {
        return entityData.get(DATA_SLOT);
    }

    public boolean isErupting() {
        return entityData.get(DATA_ERUPT);
    }

    void startErupt() {
        entityData.set(DATA_ERUPT, true);
        eruptAge = 0;
        setCustomNameVisible(false);
    }

    void updateHp(double hp) {
        int shown = (int) Math.ceil(hp);
        if (shown == shownHp) {
            return; // only re-sync the name tag when it changes
        }
        shownHp = shown;
        setCustomName(Component.translatable("entity.saomod.drake_pillar")
                .withStyle(net.minecraft.ChatFormatting.RED)
                .append(Component.literal(" " + shown
                        + " / 90").withStyle(
                                net.minecraft.ChatFormatting.WHITE)));
        setCustomNameVisible(true);
    }

    private DorzelEntity owner() {
        Entity e = level().getEntity(entityData.get(DATA_OWNER));
        return e instanceof DorzelEntity d ? d : null;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_OWNER, -1);
        entityData.define(DATA_SLOT, 0);
        entityData.define(DATA_ERUPT, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        if (isErupting()) {
            if (++eruptAge >= ERUPT_TICKS) {
                discard();
            }
            return;
        }
        DorzelEntity owner = owner();
        if ((owner == null || !owner.isAlive()) && tickCount > 5) {
            discard();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isErupting() || isRemoved()
                || amount <= 0.0F) {
            return false;
        }
        DorzelEntity owner = owner();
        if (owner == null || source.getEntity() == owner) {
            return false;
        }
        // Same rule as LivingEntity i-frames: within 10 ticks only
        // a stronger hit counts, and only the difference.
        int since = tickCount - lastHurtTick;
        float dealt = amount;
        if (since < 10) {
            if (amount <= lastHurtAmount) {
                return false;
            }
            dealt = amount - lastHurtAmount;
            lastHurtAmount = amount;
        } else {
            lastHurtTick = tickCount;
            lastHurtAmount = amount;
        }
        Hit hit = owner.hitPillar(getSlot(), source, dealt);
        if (hit.amount() <= 0.0) {
            return false;
        }
        ServerLevel server = (ServerLevel) level();
        server.sendParticles(ParticleTypes.LAVA, getX(), getY() + 2.5,
                getZ(), 4, 0.4, 1.0, 0.4, 0.0);
        if (hit.broken()) {
            server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(),
                    getY() + 2.5, getZ(), 30, 0.6, 1.8, 0.6, 0.02);
            server.playSound(null, blockPosition(),
                    SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE,
                    2.0F, 0.6F);
            discard();
        } else {
            server.playSound(null, blockPosition(),
                    SoundEvents.STONE_HIT, SoundSource.HOSTILE,
                    1.4F, 0.6F);
        }
        return true;
    }

    @Override
    public boolean isPickable() {
        return !isErupting() && !isRemoved();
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

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "pillar", 0,
                state -> {
                    state.setAndContinue(isErupting() ? ERUPT : RISE);
                    return PlayState.CONTINUE;
                }));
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
