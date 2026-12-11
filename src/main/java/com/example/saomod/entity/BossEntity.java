package com.example.saomod.entity;

import com.example.saomod.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Shared SAO boss framework. All 10 bosses use this class with per-kind
 * stats/specials; models are scaled humanoid placeholders with programmatic
 * textures (custom models deferred). Boss bar, multiplayer-safe.
 */
public class BossEntity extends Monster {

    public enum Kind {
        XRPHAN, ILLFANG, FATAL_SCYTHE, INCARNATE, SKULL_REAPER,
        GLEAM_EYES, NICHOLAS, KAGACHI, ABYSSAL_HORROR, SWORD_GOLEM
    }

    private final Kind kind;
    private final ServerBossEvent bossEvent;
    private int specialCooldown = 100;
    private int summonStage = 0;
    private boolean revived = false;

    public BossEntity(EntityType<? extends Monster> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        this.bossEvent = new ServerBossEvent(
                Component.translatable("entity.saomod." + bossId(kind)),
                BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        this.setPersistenceRequired();
        if (isFlying()) {
            this.setNoGravity(true);
        }
    }

    public Kind kind() {
        return kind;
    }

    public boolean isFlying() {
        return kind == Kind.XRPHAN || kind == Kind.FATAL_SCYTHE
                || kind == Kind.INCARNATE || kind == Kind.ABYSSAL_HORROR;
    }

    public static String bossId(Kind kind) {
        return switch (kind) {
            case XRPHAN -> "xrphan_white_wyrm";
            case ILLFANG -> "illfang_kobold_lord";
            case FATAL_SCYTHE -> "fatal_scythe";
            case INCARNATE -> "incarnate_of_radius";
            case SKULL_REAPER -> "skull_reaper";
            case GLEAM_EYES -> "gleam_eyes";
            case NICHOLAS -> "nicholas_renegade";
            case KAGACHI -> "kagachi_samurai_lord";
            case ABYSSAL_HORROR -> "abyssal_horror";
            case SWORD_GOLEM -> "sword_golem";
        };
    }

    public static AttributeSupplier.Builder attributes(double hp, double attack, double speed) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, hp)
                .add(Attributes.ATTACK_DAMAGE, attack)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Sword Golem revives once at half health (canon regeneration).
        if (kind == Kind.SWORD_GOLEM && !revived
                && this.getHealth() - amount <= 0) {
            revived = true;
            this.setHealth(this.getMaxHealth() * 0.5F);
            if (level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                        getX(), getY() + 2, getZ(), 60, 1, 2, 1, 0.1);
            }
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        bossEvent.setProgress(Math.max(0.0F, this.getHealth() / this.getMaxHealth()));
        LivingEntity target = this.getTarget();
        if (isFlying() && target != null) {
            Vec3 dest = target.position().add(0, 3.0, 0);
            Vec3 dir = dest.subtract(this.position());
            if (dir.length() > 2.0) {
                this.setDeltaMovement(dir.normalize().scale(0.35));
            }
        }
        if (kind == Kind.ABYSSAL_HORROR && this.tickCount % 20 == 0
                && this.getHealth() < this.getMaxHealth()) {
            this.heal(2.0F); // regeneration
        }
        if (target == null || --specialCooldown > 0) {
            return;
        }
        specialCooldown = 100;
        if (this.distanceToSqr(target) > 24 * 24) {
            return;
        }
        specialAttack(target);
    }

    private void specialAttack(LivingEntity target) {
        ServerLevel level = (ServerLevel) level();
        switch (kind) {
            case XRPHAN -> { // freezing breath
                areaEffect(target, 6.0, 10.0F, MobEffects.MOVEMENT_SLOWDOWN, 100, 2);
                particles(ParticleTypes.SNOWFLAKE, target.position(), 40);
            }
            case ILLFANG -> { // summon sentinels at HP thresholds
                int stage = (int) (4 - this.getHealth() / this.getMaxHealth() * 4);
                if (stage > summonStage) {
                    summonStage = stage;
                    for (int i = 0; i < 3; i++) {
                        var zombie = EntityType.ZOMBIE.create(level);
                        if (zombie != null) {
                            zombie.moveTo(getX() + i - 1, getY(), getZ() + 2, 0, 0);
                            level.addFreshEntity(zombie);
                        }
                    }
                }
                areaEffect(this, 5.0, 12.0F, null, 0, 0);
            }
            case FATAL_SCYTHE -> { // shadow step behind target + heavy scythe
                Vec3 behind = target.position().subtract(target.getLookAngle().scale(2.0));
                this.teleportTo(behind.x, behind.y, behind.z);
                areaEffect(target, 4.0, 22.0F, MobEffects.WEAKNESS, 60, 1);
                particles(ParticleTypes.SQUID_INK, this.position(), 40);
            }
            case INCARNATE -> { // light beams + self heal
                areaEffect(target, 7.0, 18.0F, MobEffects.BLINDNESS, 60, 0);
                particles(ParticleTypes.END_ROD, target.position(), 60);
                this.heal(10.0F);
            }
            case SKULL_REAPER -> { // scythe combo around itself
                areaEffect(this, 7.0, 20.0F, null, 0, 0);
                particles(ParticleTypes.CRIT, this.position(), 40);
            }
            case GLEAM_EYES -> { // purple breath
                areaEffect(target, 5.0, 16.0F, MobEffects.POISON, 80, 1);
                particles(ParticleTypes.DRAGON_BREATH, target.position(), 40);
                if (this.getHealth() < this.getMaxHealth() * 0.5F) {
                    this.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1));
                }
            }
            case NICHOLAS -> { // axe shockwave
                areaEffect(this, 6.0, 16.0F, MobEffects.MOVEMENT_SLOWDOWN, 40, 1);
                particles(ParticleTypes.SNOWFLAKE, this.position(), 40);
            }
            case KAGACHI -> { // dash slash + poison below 25%
                Vec3 dir = target.position().subtract(this.position()).normalize();
                this.setDeltaMovement(dir.x * 1.2, 0.3, dir.z * 1.2);
                float dmg = this.getHealth() < this.getMaxHealth() * 0.25F ? 20.0F : 14.0F;
                areaEffect(target, 4.0, dmg,
                        this.getHealth() < this.getMaxHealth() * 0.25F ? MobEffects.POISON : null,
                        80, 0);
            }
            case ABYSSAL_HORROR -> { // void sphere explosion, no terrain damage
                areaEffect(target, 7.0, 20.0F, MobEffects.BLINDNESS, 80, 0);
                particles(ParticleTypes.EXPLOSION, target.position(), 5);
                level.playSound(null, target.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                        SoundSource.HOSTILE, 1.0F, 0.6F);
            }
            case SWORD_GOLEM -> { // spinning slash all around
                areaEffect(this, 8.0, 18.0F, null, 0, 0);
                particles(ParticleTypes.ELECTRIC_SPARK, this.position(), 50);
                level.playSound(null, this.blockPosition(), SoundEvents.ANVIL_LAND,
                        SoundSource.HOSTILE, 0.8F, 1.4F);
            }
        }
    }

    private void areaEffect(LivingEntity center, double radius, float damage,
                            net.minecraft.world.effect.MobEffect effect, int ticks, int amp) {
        ServerLevel level = (ServerLevel) level();
        for (Player p : level.players()) {
            if (p.distanceToSqr(center) <= radius * radius && !p.isCreative()) {
                p.hurt(level.damageSources().mobAttack(this), damage);
                if (effect != null) {
                    p.addEffect(new MobEffectInstance(effect, ticks, amp));
                }
                Vec3 dir = p.position().subtract(this.position());
                if (dir.lengthSqr() > 0.01) {
                    p.setDeltaMovement(dir.normalize().scale(0.8).add(0, 0.4, 0));
                    p.hurtMarked = true;
                }
            }
        }
    }

    private void particles(net.minecraft.core.particles.ParticleOptions particle,
                           Vec3 pos, int count) {
        ((ServerLevel) level()).sendParticles(particle, pos.x, pos.y + 1, pos.z,
                count, 1.0, 1.0, 1.0, 0.05);
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        ItemStack drop = switch (kind) {
            case XRPHAN -> new ItemStack(ModItems.CRYSTALLITE_INGOT.get(), 2);
            case SWORD_GOLEM -> new ItemStack(ModItems.SILVARY_ETERNITY.get());
            case NICHOLAS -> new ItemStack(
                    com.example.saomod.ModBossItems.REVIVAL_CRYSTAL.get());
            case ILLFANG, KAGACHI -> new ItemStack(ModItems.SA_CORE.get());
            default -> new ItemStack(ModItems.SA_CORE.get());
        };
        this.spawnAtLocation(drop);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }
}
