package com.example.saomod.entity;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import com.example.saomod.entity.KodraCombat.Action;

/** Ground enemy, shared by all five variants. Combat runs only on the logical server. */
public class KodraEntity extends Monster implements GeoEntity {
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(KodraEntity.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.kodra.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.kodra.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("animation.kodra.run");
    private static final RawAnimation BITE = RawAnimation.begin().thenPlay("animation.kodra.bite");
    private static final RawAnimation TAIL = RawAnimation.begin().thenPlay("animation.kodra.tail_swipe");
    private static final RawAnimation BREATH = RawAnimation.begin().thenPlay("animation.kodra.breath");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay("animation.kodra.hurt");
    private static final RawAnimation ROAR = RawAnimation.begin().thenPlay("animation.kodra.roar");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.kodra.death");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final KodraVariant variant;
    private int actionTick, cooldown;
    private float lockedYaw;
    private final Set<UUID> struck = new HashSet<>();

    public KodraEntity(EntityType<? extends Monster> type, Level level, KodraVariant variant) {
        super(type, level);
        this.variant = variant;
        this.xpReward = 5;
    }
    public KodraVariant variant() { return variant; }
    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 26.0)
            .add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.ATTACK_DAMAGE, 4.0)
            .add(Attributes.FOLLOW_RANGE, 20.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.12);
    }
    @Override protected void defineSynchedData() {
        super.defineSynchedData(); this.entityData.define(ACTION, Action.NONE.ordinal());
    }
    public Action action() { return Action.byId(this.entityData.get(ACTION)); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new ChaseGoal());
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.70));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, KodraEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, null));
    }
    @Override public boolean isAlliedTo(net.minecraft.world.entity.Entity entity) {
        return entity instanceof KodraEntity || super.isAlliedTo(entity);
    }
    private void startAction(Action next) {
        if (level().isClientSide || !isAlive() || action() != Action.NONE) return;
        actionTick = 0; lockedYaw = getYRot(); struck.clear();
        getNavigation().stop(); setSprinting(false);
        entityData.set(ACTION, next.ordinal());
    }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) return;
        if (cooldown > 0) cooldown--;
        Action a = action();
        if (a == Action.NONE) return;
        getNavigation().stop();
        if (a.isAttack()) {
            setYRot(lockedYaw); setYHeadRot(lockedYaw); yBodyRot = lockedYaw;
        }
        Vec3 velocity = getDeltaMovement();
        setDeltaMovement(velocity.x * 0.15, velocity.y, velocity.z * 0.15);
        actionTick++;
        if (a.isHitTick(actionTick)) strike(a);
        if (actionTick >= a.duration) {
            cooldown = Math.max(cooldown, a.recovery);
            actionTick = 0; struck.clear(); entityData.set(ACTION, Action.NONE.ordinal());
        }
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        boolean applied = super.hurt(source, amount);
        if (applied && !level().isClientSide && isAlive() && action() == Action.NONE) startAction(Action.HURT);
        return applied;
    }
    private void strike(Action a) {
        if (!(level() instanceof ServerLevel server)) return;
        // Short broad-phase followed by a cheap cone/radial check. No client bone sampling.
        double centerY = getY() + 0.55;
        for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(a.reach, a.vertical, a.reach),
                t -> t != this && t.isAlive() && !isAlliedTo(t) && canAttack(t)
                     && !(t instanceof Player p && (p.isCreative() || p.isSpectator())))) {
            if (struck.contains(target.getUUID())) continue;
            if (!KodraCombat.within(a, lockedYaw, target.getX()-getX(),
                    target.getY()+target.getBbHeight()*0.5-centerY, target.getZ()-getZ())) continue;
            if (!getSensing().hasLineOfSight(target)) continue;
            struck.add(target.getUUID());
            float base = (float)getAttributeValue(Attributes.ATTACK_DAMAGE);
            float damage = a == Action.TAIL_SWIPE ? base*0.85F : a == Action.BREATH ? base*0.9F : base;
            if (!target.hurt(damageSources().mobAttack(this), damage)) continue;
            if (a == Action.TAIL_SWIPE) target.knockback(0.40, getX()-target.getX(), getZ()-target.getZ());
            if (a == Action.BREATH) applyElement(target);
        }
        if (a == Action.BREATH) breathParticles(server);
    }
    private void applyElement(LivingEntity t) {
        switch (variant) {
            case NORMAL, EMBER -> t.setSecondsOnFire(2);
            case FROST -> t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0), this);
            case MOSS -> t.addEffect(new MobEffectInstance(MobEffects.POISON, 50, 0), this);
            case STORM -> t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0), this);
        }
    }
    private void breathParticles(ServerLevel s) {
        ParticleOptions type = switch (variant) {
            case NORMAL, EMBER -> ParticleTypes.FLAME;
            case FROST -> ParticleTypes.SNOWFLAKE;
            case MOSS -> ParticleTypes.HAPPY_VILLAGER;
            case STORM -> ParticleTypes.ELECTRIC_SPARK;
        };
        double yaw = Math.toRadians(lockedYaw), fx = -Math.sin(yaw), fz = Math.cos(yaw);
        // 15 particles per pulse, 3 pulses total. Sent only on the server, no idle particles.
        for (int i=1;i<=3;i++) {
            double d=0.55+i*0.95;
            s.sendParticles(type, getX()+fx*d, getY()+0.80, getZ()+fz*d, 5, 0.13*i, 0.10*i, 0.13*i, 0.018);
        }
    }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 0, state -> {
            if (isDeadOrDying()) return state.setAndContinue(DEATH);
            return state.setAndContinue(switch(action()) {
                case BITE -> BITE;
                case TAIL_SWIPE -> TAIL;
                case BREATH -> BREATH;
                case HURT -> HURT;
                case ROAR -> ROAR;
                case NONE -> state.isMoving() ? (isSprinting() ? RUN : WALK) : IDLE;
            });
        }));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    private final class ChaseGoal extends Goal {
        private int pathDelay;
        ChaseGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { LivingEntity t=getTarget(); return t!=null && t.isAlive() && canAttack(t); }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { pathDelay=0; }
        @Override public void stop() { getNavigation().stop(); setSprinting(false); }
        @Override public void tick() {
            LivingEntity t=getTarget(); if(t==null) return;
            if(action()!=Action.NONE) { getNavigation().stop(); return; }
            getLookControl().setLookAt(t,30.0F,30.0F);
            double d2=distanceToSqr(t);
            boolean visible=getSensing().hasLineOfSight(t);
            if (cooldown==0 && visible) {
                Action choice=Action.NONE;
                if (d2 <= 1.55*1.55) choice = random.nextInt(4)==0 ? Action.TAIL_SWIPE : Action.BITE;
                else if (d2 <= 4.2*4.2 && random.nextInt(12)==0) choice=Action.BREATH;
                if (choice != Action.NONE) {
                    double dx=t.getX()-getX(), dz=t.getZ()-getZ();
                    float yaw=(float)(Mth.atan2(dz,dx)*180.0/Math.PI)-90.0F;
                    setYRot(yaw); setYHeadRot(yaw); yBodyRot=yaw;
                    startAction(choice); return;
                }
            }
            if (d2>1.3*1.3 || !visible) {
                setSprinting(true);
                if (--pathDelay<=0) { getNavigation().moveTo(t,1.15); pathDelay=10+random.nextInt(5); }
            } else { getNavigation().stop(); setSprinting(false); pathDelay=0; }
        }
    }
}
