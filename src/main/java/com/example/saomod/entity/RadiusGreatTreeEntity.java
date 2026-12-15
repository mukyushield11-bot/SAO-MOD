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

/**
 * fix477: great-tree vision for the Radius heal. Semi-transparent
 * tree behind the boss; players must destroy it within the drop
 * timer or the boss fully heals. No AI, immobile, no drops.
 * HP is set by the boss at spawn (600 per nearby player,
 * placeholder). Not saved: if the world reloads mid-heal the boss
 * treats the missing tree as destroyed and resumes fighting.
 */
public class RadiusGreatTreeEntity extends Monster {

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
                    getX(), getY() + 7.0, getZ(), 5,
                    2.2, 3.0, 2.2, 0.01);
        }
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.END_ROD,
                    getX(), getY() + 6.0, getZ(), 90,
                    2.0, 4.0, 2.0, 0.08);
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
