package com.example.saomod.entity;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** fix536: leopard family field MOBs (8 variants, shared entity).
 *  Hostile ground predator: idle/walk/attack(claw swipe)/hurt/
 *  death from the business-Codex asset pack, unmodified. Attack
 *  clip is 0.95s; the pack spec puts the hit window at
 *  0.30-0.40s, so the server strike fires at tick 7. Combat
 *  runs only on the logical server. Stats are provisional. */
public class LeopardEntity extends Monster implements GeoEntity {
    private static final int NONE = 0, ATTACK = 1, HURT = 2;
    private static final int ATTACK_TICKS = 19, ATTACK_HIT_TICK = 7;
    private static final int HURT_TICKS = 9, ATTACK_COOLDOWN = 16;
    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(LeopardEntity.class, EntityDataSerializers.INT);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final LeopardVariant variant;
    private final RawAnimation idle, walk, attack, hurt, death;
    private int actionTick, cooldown;
    private float lockedYaw;
    private final Set<UUID> struck = new HashSet<>();

    public LeopardEntity(EntityType<? extends Monster> type, Level level,
            LeopardVariant variant) {
        super(type, level);
        this.variant = variant;
        this.xpReward = 6;
        String p = "animation." + variant.id + ".";
        idle = RawAnimation.begin().thenLoop(p + "idle");
        walk = RawAnimation.begin().thenLoop(p + "walk");
        attack = RawAnimation.begin().thenPlay(p + "attack");
        hurt = RawAnimation.begin().thenPlay(p + "hurt");
        death = RawAnimation.begin().thenPlayAndHold(p + "death");
    }
    public LeopardVariant variant() { return variant; }
    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 30.0)
            .add(Attributes.MOVEMENT_SPEED, 0.30).add(Attributes.ATTACK_DAMAGE, 6.0)
            .add(Attributes.FOLLOW_RANGE, 24.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.10);
    }
    @Override protected void defineSynchedData() {
        super.defineSynchedData(); this.entityData.define(ACTION, NONE);
    }
    public int action() { return this.entityData.get(ACTION); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new ChaseGoal());
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.70));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, LeopardEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this, Player.class, 10, true, false, null));
    }
    @Override public boolean isAlliedTo(net.minecraft.world.entity.Entity entity) {
        return entity instanceof LeopardEntity || super.isAlliedTo(entity);
    }
    private void startAction(int next) {
        if (level().isClientSide || !isAlive() || action() != NONE) return;
        actionTick = 0; lockedYaw = getYRot(); struck.clear();
        getNavigation().stop(); setSprinting(false);
        entityData.set(ACTION, next);
    }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) return;
        if (cooldown > 0) cooldown--;
        int a = action();
        if (a == NONE) return;
        getNavigation().stop();
        if (a == ATTACK) {
            setYRot(lockedYaw); setYHeadRot(lockedYaw); yBodyRot = lockedYaw;
        }
        Vec3 velocity = getDeltaMovement();
        setDeltaMovement(velocity.x * 0.15, velocity.y, velocity.z * 0.15);
        actionTick++;
        if (a == ATTACK && actionTick == ATTACK_HIT_TICK) strike();
        int duration = a == ATTACK ? ATTACK_TICKS : HURT_TICKS;
        if (actionTick >= duration) {
            if (a == ATTACK) cooldown = Math.max(cooldown, ATTACK_COOLDOWN);
            actionTick = 0; struck.clear(); entityData.set(ACTION, NONE);
        }
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        boolean applied = super.hurt(source, amount);
        if (applied && !level().isClientSide && isAlive() && action() == NONE) {
            startAction(HURT);
        }
        return applied;
    }
    private void strike() {
        if (!(level() instanceof ServerLevel server)) return;
        double centerY = getY() + 0.55;
        double yaw = Math.toRadians(lockedYaw);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(1.9, 0.9, 1.9),
                t -> t != this && t.isAlive() && !isAlliedTo(t) && canAttack(t)
                     && !(t instanceof Player p && (p.isCreative() || p.isSpectator())))) {
            if (struck.contains(target.getUUID())) continue;
            double dx = target.getX() - getX(), dz = target.getZ() - getZ();
            double dy = target.getY() + target.getBbHeight() * 0.5 - centerY;
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > 2.1 || Math.abs(dy) > 1.4) continue;
            // Frontal cone (~120 degrees) around the locked facing.
            if (dist > 0.01 && (dx * fx + dz * fz) / dist < 0.5) continue;
            if (!getSensing().hasLineOfSight(target)) continue;
            struck.add(target.getUUID());
            float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
            if (target.hurt(damageSources().mobAttack(this), damage)) {
                target.knockback(0.35, getX() - target.getX(), getZ() - target.getZ());
            }
        }
    }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 0, state -> {
            if (isDeadOrDying()) return state.setAndContinue(death);
            return state.setAndContinue(switch (action()) {
                case ATTACK -> attack;
                case HURT -> hurt;
                default -> state.isMoving() ? walk : idle;
            });
        }));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    private final class ChaseGoal extends Goal {
        private int pathDelay;
        ChaseGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity t = getTarget();
            return t != null && t.isAlive() && canAttack(t);
        }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { pathDelay = 0; }
        @Override public void stop() { getNavigation().stop(); setSprinting(false); }
        @Override public void tick() {
            LivingEntity t = getTarget(); if (t == null) return;
            if (action() != NONE) { getNavigation().stop(); return; }
            getLookControl().setLookAt(t, 30.0F, 30.0F);
            double d2 = distanceToSqr(t);
            boolean visible = getSensing().hasLineOfSight(t);
            if (cooldown == 0 && visible && d2 <= 1.9 * 1.9) {
                double dx = t.getX() - getX(), dz = t.getZ() - getZ();
                float yaw = (float) (Mth.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
                setYRot(yaw); setYHeadRot(yaw); yBodyRot = yaw;
                startAction(ATTACK); return;
            }
            if (d2 > 1.5 * 1.5 || !visible) {
                setSprinting(true);
                if (--pathDelay <= 0) {
                    getNavigation().moveTo(t, 1.25);
                    pathDelay = 10 + random.nextInt(5);
                }
            } else { getNavigation().stop(); setSprinting(false); pathDelay = 0; }
        }
    }
}
