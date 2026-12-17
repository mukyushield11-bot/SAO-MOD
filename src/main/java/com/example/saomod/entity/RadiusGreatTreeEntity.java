package com.example.saomod.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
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
 * fix520: the Radius-08 great tree (26 blocks tall, 5-wide
 * hitbox) behind the boss during the heal. Players must destroy
 * it within 12 seconds or the dew drop fully heals the boss;
 * the dew growth/fall is in the radius_tree GeckoLib animation.
 * No AI, immobile, no drops. HP is set by the boss at spawn
 * (600 per nearby player). Not saved: if the world reloads
 * mid-heal the boss treats the missing tree as destroyed and
 * resumes fighting.
 */
public class RadiusGreatTreeEntity extends Monster implements GeoEntity {

    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation ANIM_HEAL = RawAnimation.begin()
            .thenPlay("animation.radius_tree.heal");

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<RadiusGreatTreeEntity>(
                this, "motion", 0, state -> {
                    state.setAndContinue(ANIM_HEAL);
                    return PlayState.CONTINUE;
                }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    private static final EntityDataAccessor<Integer> DATA_OWNER =
            SynchedEntityData.defineId(RadiusGreatTreeEntity.class,
                    EntityDataSerializers.INT);

    public RadiusGreatTreeEntity(EntityType<? extends Monster> type,
                                 Level level) {
        super(type, level);
        setNoGravity(true);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 600.0)
                .add(Attributes.ATTACK_DAMAGE, 0.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.FOLLOW_RANGE, 0.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void registerGoals() {
        // Vision only: never moves or attacks.
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_OWNER, -1);
    }

    public void setOwnerId(int id) {
        entityData.set(DATA_OWNER, id);
    }

    public int getOwnerId() {
        return entityData.get(DATA_OWNER);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Only player-side damage counts; the boss's own attacks
        // (and environmental damage) must not break the tree.
        Entity attacker = source.getEntity();
        if (!(attacker instanceof Player)
                && !(attacker instanceof net.minecraft.world.entity.TamableAnimal)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void knockback(double strength, double x, double z) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        if (!level().isClientSide && level() instanceof ServerLevel server
                && tickCount % 6 == 0) {
            server.sendParticles(ParticleTypes.GLOW,
                    getX(), getY() + 13.0, getZ(), 5,
                    2.2, 6.0, 2.2, 0.01);
        }
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.END_ROD,
                    getX(), getY() + 13.0, getZ(), 90,
                    2.0, 7.0, 2.0, 0.08);
            playSound(SoundEvents.GLASS_BREAK, 1.6F, 0.7F);
        }
        super.die(source);
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting,
                                       boolean recentlyHit) {
        // Vision: drops nothing.
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }
}
