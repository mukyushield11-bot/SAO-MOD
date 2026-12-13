package com.example.saomod.entity;

import com.example.saomod.ModItems;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * fix228: floor-1 field mobs from the user-supplied FieldMobs.zip
 * (rig models under assets/saomod/rig/, drawn by FieldMobRenderer).
 *
 * ダイアウルフ (forest / plains) and アクアスライム (plains, near
 * water) are the floor-1 field + labyrinth roster (see
 * Aincrad.mobTypesFor). コボルト・ウォーリア never spawns in the
 * field: it only appears beside Illfang in the boss room as his
 * sentinel (BossEntity ILLFANG special). No biome modifier / spawn
 * placement is registered for any of them, so they never appear
 * outside Aincrad code paths and spawn eggs.
 */
public class FieldMobEntity extends Monster {

    public enum Kind {
        KOBOLD_WARRIOR("kobold_warrior"),
        DIRE_WOLF("dire_wolf"),
        AQUA_SLIME("aqua_slime"),
        // fix277: wolf family test (supplied sheets, spawn eggs;
        // no natural spawn yet except ダイアウルフ on floor 1).
        NIGHT_WOLF("night_wolf"),
        FROST_WOLF("frost_wolf"),
        RED_FANG_RUGUL("red_fang_rugul"),
        // fix279: boar / rabbit families from supplied sheets
        // (renamed by look; spawn eggs, no natural spawn yet).
        FRENZY_BOAR("frenzy_boar"),
        FLAME_BOAR("flame_boar"),
        ARMORED_BOAR("armored_boar"),
        GRADO_FOREST_TYRANT("grado_forest_tyrant"),
        HORN_RABBIT("horn_rabbit"),
        SNOW_RABBIT("snow_rabbit"),
        BLADE_RABBIT("blade_rabbit"),
        GOLDEN_RABBIT("golden_rabbit");

        private final String id;

        Kind(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }
    }

    /** Ticks the client attack pose plays for (synced). */
    public static final int ATTACK_TICKS = 12;

    private static final EntityDataAccessor<Integer> DATA_ATTACK_TICKS =
            SynchedEntityData.defineId(FieldMobEntity.class,
                    EntityDataSerializers.INT);

    private final Kind kind;
    private int hopCooldown;

    public FieldMobEntity(EntityType<? extends Monster> type, Level level,
                          Kind kind) {
        super(type, level);
        this.kind = kind;
        this.xpReward = switch (kind) {
            case KOBOLD_WARRIOR -> 12;
            case DIRE_WOLF -> 8;
            case AQUA_SLIME -> 5;
            case NIGHT_WOLF -> 14;
            case FROST_WOLF -> 16;
            case RED_FANG_RUGUL -> 60;
            case FRENZY_BOAR -> 10;
            case FLAME_BOAR -> 16;
            case ARMORED_BOAR -> 18;
            case GRADO_FOREST_TYRANT -> 70;
            case HORN_RABBIT -> 8;
            case SNOW_RABBIT -> 12;
            case BLADE_RABBIT -> 16;
            case GOLDEN_RABBIT -> 40;
        };
    }

    public Kind kind() {
        return kind;
    }

    /** fix277: the four wolf kinds share pack / pounce behaviour. */
    public boolean isWolf() {
        return kind == Kind.DIRE_WOLF || kind == Kind.NIGHT_WOLF
                || kind == Kind.FROST_WOLF
                || kind == Kind.RED_FANG_RUGUL;
    }

    public boolean isBoar() {
        return kind == Kind.FRENZY_BOAR || kind == Kind.FLAME_BOAR
                || kind == Kind.ARMORED_BOAR
                || kind == Kind.GRADO_FOREST_TYRANT;
    }

    public boolean isRabbit() {
        return kind == Kind.HORN_RABBIT || kind == Kind.SNOW_RABBIT
                || kind == Kind.BLADE_RABBIT
                || kind == Kind.GOLDEN_RABBIT;
    }

    public int getAttackTicks() {
        return entityData.get(DATA_ATTACK_TICKS);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ATTACK_TICKS, 0);
    }

    public static AttributeSupplier.Builder attributes(double hp,
            double attack, double speed, double armor,
            double knockbackResistance) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, hp)
                .add(Attributes.ATTACK_DAMAGE, attack)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ARMOR, armor)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, knockbackResistance);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        if (isWolf() || isRabbit()) {
            // Pouncing wolf: leap at the target from a few blocks out.
            this.goalSelector.addGoal(1, new LeapAtTargetGoal(this, 0.4F));
        }
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this,
                (isWolf() || isBoar()) ? 1.15 : 1.0, true));
        this.goalSelector.addGoal(5,
                new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this,
                Player.class, 12.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this, Player.class, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        if (getAttackTicks() > 0) {
            entityData.set(DATA_ATTACK_TICKS, getAttackTicks() - 1);
        }
        // アクアスライム hops toward its target instead of walking.
        if (kind == Kind.AQUA_SLIME && isAlive()) {
            LivingEntity target = getTarget();
            if (hopCooldown > 0) {
                hopCooldown--;
            } else if (target != null && onGround()
                    && distanceToSqr(target) > 2.25) {
                Vec3 dir = target.position().subtract(position());
                dir = new Vec3(dir.x, 0.0, dir.z);
                if (dir.lengthSqr() > 0.01) {
                    Vec3 hop = dir.normalize().scale(0.38);
                    setDeltaMovement(hop.x, 0.42, hop.z);
                    hopCooldown = 14 + random.nextInt(10);
                }
            }
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && !level().isClientSide) {
            entityData.set(DATA_ATTACK_TICKS, ATTACK_TICKS);
            // fix277 placeholders: frost bite slows, Rugul's bite
            // weakens. Numbers are provisional.
            if (target instanceof LivingEntity living) {
                if (kind == Kind.FROST_WOLF) {
                    living.addEffect(new net.minecraft.world.effect
                            .MobEffectInstance(net.minecraft.world.effect
                            .MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                } else if (kind == Kind.FLAME_BOAR
                        || kind == Kind.GRADO_FOREST_TYRANT) {
                    if (kind == Kind.FLAME_BOAR) {
                        living.setSecondsOnFire(3);
                    } else {
                        living.addEffect(new net.minecraft.world.effect
                                .MobEffectInstance(net.minecraft.world.effect
                                .MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
                    }
                } else if (kind == Kind.RED_FANG_RUGUL) {
                    living.addEffect(new net.minecraft.world.effect
                            .MobEffectInstance(net.minecraft.world.effect
                            .MobEffects.WEAKNESS, 100, 0));
                }
            }
        }
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        // ダイアウルフ hunt as a pack: nearby wolves turn on the
        // attacker (kobolds/slimes do not alert their own kind).
        if (hurt && isWolf() && !level().isClientSide
                && source.getEntity() instanceof LivingEntity attacker
                && attacker.isAlive()) {
            for (FieldMobEntity wolf : level().getEntitiesOfClass(
                    FieldMobEntity.class, getBoundingBox().inflate(16.0),
                    e -> e != this && e.isAlive()
                            && e.kind() == kind
                            && e.getTarget() == null)) {
                wolf.setTarget(attacker);
            }
        }
        return hurt;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return kind == Kind.AQUA_SLIME
                || super.canBreatheUnderwater();
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier,
                                   DamageSource source) {
        if (kind == Kind.AQUA_SLIME) {
            return false; // jelly body
        }
        return super.causeFallDamage(fallDistance, multiplier, source);
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting,
                                       boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        switch (kind) {
            case KOBOLD_WARRIOR -> {
                spawnAtLocation(new ItemStack(ModItems.CREDIT.get(),
                        2 + random.nextInt(3 + looting)));
                if (random.nextFloat() < 0.5F) {
                    spawnAtLocation(new ItemStack(Items.IRON_NUGGET,
                            1 + random.nextInt(2 + looting)));
                }
            }
            case DIRE_WOLF, NIGHT_WOLF, FROST_WOLF, RED_FANG_RUGUL -> {
                spawnAtLocation(new ItemStack(Items.LEATHER,
                        1 + random.nextInt(2 + looting)));
                if (random.nextFloat() < 0.6F) {
                    spawnAtLocation(new ItemStack(Items.BONE,
                            1 + random.nextInt(1 + looting)));
                }
                if (kind == Kind.RED_FANG_RUGUL) {
                    spawnAtLocation(new ItemStack(ModItems.CREDIT.get(),
                            8 + random.nextInt(9 + looting * 2)));
                }
            }
            case FRENZY_BOAR, FLAME_BOAR, ARMORED_BOAR,
                    GRADO_FOREST_TYRANT -> {
                spawnAtLocation(new ItemStack(Items.PORKCHOP,
                        1 + random.nextInt(2 + looting)));
                if (kind == Kind.GRADO_FOREST_TYRANT) {
                    spawnAtLocation(new ItemStack(ModItems.CREDIT.get(),
                            10 + random.nextInt(11 + looting * 2)));
                }
            }
            case HORN_RABBIT, SNOW_RABBIT, BLADE_RABBIT,
                    GOLDEN_RABBIT -> {
                spawnAtLocation(new ItemStack(Items.RABBIT,
                        1 + random.nextInt(1 + looting)));
                if (random.nextFloat() < 0.4F) {
                    spawnAtLocation(new ItemStack(Items.RABBIT_HIDE,
                            1 + random.nextInt(1 + looting)));
                }
                if (kind == Kind.GOLDEN_RABBIT) {
                    spawnAtLocation(new ItemStack(Items.GOLD_NUGGET,
                            2 + random.nextInt(3 + looting)));
                }
            }
            case AQUA_SLIME -> {
                spawnAtLocation(new ItemStack(Items.SLIME_BALL,
                        1 + random.nextInt(2 + looting)));
                if (random.nextFloat() < 0.4F) {
                    spawnAtLocation(new ItemStack(ModItems.CREDIT.get(),
                            1 + random.nextInt(2)));
                }
            }
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return switch (kind) {
            case KOBOLD_WARRIOR -> SoundEvents.ZOMBIE_AMBIENT;
            case DIRE_WOLF, NIGHT_WOLF, FROST_WOLF, RED_FANG_RUGUL ->
                    SoundEvents.WOLF_GROWL;
            case FRENZY_BOAR, FLAME_BOAR, ARMORED_BOAR, GRADO_FOREST_TYRANT -> SoundEvents.HOGLIN_AMBIENT;
            case HORN_RABBIT, SNOW_RABBIT, BLADE_RABBIT, GOLDEN_RABBIT -> SoundEvents.RABBIT_AMBIENT;
            case AQUA_SLIME -> SoundEvents.SLIME_SQUISH_SMALL;
        };
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return switch (kind) {
            case KOBOLD_WARRIOR -> SoundEvents.ZOMBIE_HURT;
            case DIRE_WOLF, NIGHT_WOLF, FROST_WOLF, RED_FANG_RUGUL ->
                    SoundEvents.WOLF_HURT;
            case FRENZY_BOAR, FLAME_BOAR, ARMORED_BOAR, GRADO_FOREST_TYRANT -> SoundEvents.HOGLIN_HURT;
            case HORN_RABBIT, SNOW_RABBIT, BLADE_RABBIT, GOLDEN_RABBIT -> SoundEvents.RABBIT_HURT;
            case AQUA_SLIME -> SoundEvents.SLIME_HURT_SMALL;
        };
    }

    @Override
    protected SoundEvent getDeathSound() {
        return switch (kind) {
            case KOBOLD_WARRIOR -> SoundEvents.ZOMBIE_DEATH;
            case DIRE_WOLF, NIGHT_WOLF, FROST_WOLF, RED_FANG_RUGUL ->
                    SoundEvents.WOLF_DEATH;
            case FRENZY_BOAR, FLAME_BOAR, ARMORED_BOAR, GRADO_FOREST_TYRANT -> SoundEvents.HOGLIN_DEATH;
            case HORN_RABBIT, SNOW_RABBIT, BLADE_RABBIT, GOLDEN_RABBIT -> SoundEvents.RABBIT_DEATH;
            case AQUA_SLIME -> SoundEvents.SLIME_DEATH_SMALL;
        };
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos,
                                 net.minecraft.world.level.block.state.BlockState state) {
        if (kind == Kind.AQUA_SLIME) {
            playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.4F, 1.2F);
        } else {
            super.playStepSound(pos, state);
        }
    }
}
