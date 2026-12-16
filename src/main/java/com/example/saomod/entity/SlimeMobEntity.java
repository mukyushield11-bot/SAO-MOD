package com.example.saomod.entity;

import com.example.saomod.ModItems;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * fix276: slime family enemy mobs (user-supplied
 * SAOMOD-Slimes28-PNG.zip: 28 textures). fix286: the old fix228
 * FieldMobEntity アクアスライム was deleted and replaced by this
 * family's アクアスライム (same entity id "aqua_slime", same
 * HP/attack/speed/xp/egg colours as before), so all 28 kinds
 * live here now.
 *
 * Six families of four tiers (base / variant / armored-or-static /
 * 《主》lord) plus ポイズン / メタル / クリスタル singles. The
 * textures are 128x128 atlases of 8x8 tiles (tiles 0-5 body
 * gradient, 6/11 eye white, 7/8/12-14 accents, 15+ decoration);
 * SlimeMobRenderer builds the stacked-cube slime body from them.
 * No natural-spawn placement: Aincrad pools (Aincrad.BAND_POOLS /
 * lord rare spawn) and spawn eggs only. Numbers are placeholders.
 */
public class SlimeMobEntity extends Monster {

    public enum Family {
        SINGLE, SLUDGE, SALT, GEODE, ICE, MAGMA, CLOUD
    }

    /** Renderer decoration set (tiles 15+ of the atlas). */
    public enum Decor {
        NONE, PLATE, SHARD, PUFF, CROWN
    }

    public enum Kind {
        // Singles. fix286: アクアスライム (15 tiles, no decor;
        // stats carried over from the deleted fix228 field mob).
        AQUA_SLIME("aqua_slime", Family.SINGLE, 0, Decor.NONE,
                24, 4, 0.26, 0, 0.4, 5, 1.0F, 15, 0x119CBA, 0x84FCFC),
        POISON_SLIME("poison_slime", Family.SINGLE, 1, Decor.PUFF,
                28, 5, 0.27, 0, 0.3, 7, 1.0F, 20, 0x80B01B, 0xD0FA2C),
        METAL_SLIME("metal_slime", Family.SINGLE, 2, Decor.PLATE,
                64, 6, 0.20, 10, 0.8, 14, 0.95F, 18, 0x8898AF, 0xDDF5FA),
        CRYSTAL_SLIME("crystal_slime", Family.SINGLE, 1, Decor.SHARD,
                36, 6, 0.26, 4, 0.4, 10, 1.0F, 22, 0x62C8D9, 0xA0FAFA),
        // 湿地・毒沼 family.
        SLUDGE_SLIME("sludge_slime", Family.SLUDGE, 0, Decor.PUFF,
                26, 4, 0.24, 0, 0.4, 5, 1.0F, 23, 0x6F5E3C, 0xB59962),
        MIRE_SLIME("mire_slime", Family.SLUDGE, 1, Decor.PUFF,
                36, 5, 0.25, 0, 0.4, 7, 1.05F, 25, 0x455F2B, 0x709A46),
        STATIC_SLUDGE_SLIME("static_sludge_slime", Family.SLUDGE, 2,
                Decor.PLATE, 50, 6, 0.26, 2, 0.5, 10, 1.1F, 29,
                0x57437E, 0x8E6DCC),
        BOG_LORD_SLIME("bog_lord_slime", Family.SLUDGE, 3, Decor.CROWN,
                170, 10, 0.27, 4, 0.7, 60, 1.55F, 35, 0x8F42AA, 0xE86AFA),
        // 塩湖 family.
        SALT_SLIME("salt_slime", Family.SALT, 0, Decor.SHARD,
                24, 4, 0.25, 0, 0.3, 5, 1.0F, 22, 0xCEC2B2, 0xFAFAFA),
        BRINE_SLIME("brine_slime", Family.SALT, 1, Decor.PUFF,
                34, 5, 0.26, 0, 0.3, 7, 1.05F, 24, 0xCE9172, 0xFAE9B9),
        STATIC_SALT_SLIME("static_salt_slime", Family.SALT, 2,
                Decor.PLATE, 48, 6, 0.27, 2, 0.5, 10, 1.1F, 28,
                0x7393A8, 0xBCEEFA),
        SALT_LORD_SLIME("salt_lord_slime", Family.SALT, 3, Decor.CROWN,
                160, 10, 0.27, 4, 0.7, 60, 1.55F, 34, 0xD4A848, 0xFAFA75),
        // 洞窟・鉱石 family.
        GEODE_SLIME("geode_slime", Family.GEODE, 0, Decor.SHARD,
                30, 5, 0.24, 2, 0.5, 6, 1.0F, 22, 0x49567C, 0x778DC9),
        AMETHYST_SLIME("amethyst_slime", Family.GEODE, 1, Decor.SHARD,
                40, 6, 0.25, 3, 0.5, 8, 1.05F, 24, 0x9358C9, 0xEE8FFA),
        ARMORED_GEODE_SLIME("armored_geode_slime", Family.GEODE, 2,
                Decor.PLATE, 58, 7, 0.24, 8, 0.6, 12, 1.1F, 28,
                0x563C81, 0x8D62D2),
        CAVERN_LORD_SLIME("cavern_lord_slime", Family.GEODE, 3,
                Decor.CROWN, 180, 11, 0.26, 6, 0.7, 65, 1.55F, 34,
                0xCE4894, 0xFA74EF),
        // 雪・氷 family.
        ICE_SLIME("ice_slime", Family.ICE, 0, Decor.SHARD,
                26, 5, 0.26, 0, 0.3, 6, 1.0F, 22, 0x57A9C8, 0x8EFAFA),
        THIN_ICE_SLIME("thin_ice_slime", Family.ICE, 1, Decor.SHARD,
                36, 6, 0.30, 0, 0.3, 8, 1.05F, 24, 0xAAC8D9, 0xFAFAFA),
        STATIC_ICE_SLIME("static_ice_slime", Family.ICE, 2, Decor.PLATE,
                50, 7, 0.28, 2, 0.5, 11, 1.1F, 28, 0x2E60AB, 0x4A9CFA),
        GLACIER_LORD_SLIME("glacier_lord_slime", Family.ICE, 3,
                Decor.CROWN, 175, 11, 0.27, 4, 0.7, 65, 1.55F, 34,
                0x1F788C, 0x33C2E4),
        // 火山 family.
        MAGMA_SLIME("magma_slime", Family.MAGMA, 0, Decor.PUFF,
                30, 6, 0.25, 0, 0.4, 7, 1.0F, 22, 0xD95629, 0xFA8D42),
        LAVA_SLIME("lava_slime", Family.MAGMA, 1, Decor.PUFF,
                42, 7, 0.26, 0, 0.4, 9, 1.05F, 24, 0xD99A20, 0xFAF734),
        ARMORED_MAGMA_SLIME("armored_magma_slime", Family.MAGMA, 2,
                Decor.PLATE, 60, 8, 0.24, 6, 0.6, 13, 1.1F, 28,
                0x9A2D1D, 0xF74930),
        CALDERA_LORD_SLIME("caldera_lord_slime", Family.MAGMA, 3,
                Decor.CROWN, 185, 12, 0.26, 5, 0.7, 70, 1.55F, 34,
                0xD92E1F, 0xFA4A33),
        // 空 family.
        CLOUD_SLIME("cloud_slime", Family.CLOUD, 0, Decor.PUFF,
                24, 4, 0.30, 0, 0.2, 5, 1.0F, 18, 0xC2BDCB, 0xFAFAFA),
        CUMULUS_SLIME("cumulus_slime", Family.CLOUD, 1, Decor.PUFF,
                34, 5, 0.30, 0, 0.2, 7, 1.05F, 20, 0x80A2D5, 0xD0FAFA),
        ARMORED_CLOUD_SLIME("armored_cloud_slime", Family.CLOUD, 2,
                Decor.PLATE, 48, 6, 0.28, 5, 0.4, 10, 1.1F, 24,
                0x536095, 0x879CF0),
        SKY_LORD_SLIME("sky_lord_slime", Family.CLOUD, 3, Decor.CROWN,
                165, 10, 0.29, 4, 0.6, 60, 1.55F, 30, 0xD9CEAC, 0xFAFAFA);

        private final String id;
        private final Family family;
        private final int tier;
        private final Decor decor;
        private final double hp;
        private final double attack;
        private final double speed;
        private final double armor;
        private final double knockbackResistance;
        private final int xp;
        private final float scale;
        private final int tiles;
        private final int eggBg;
        private final int eggSpot;

        Kind(String id, Family family, int tier, Decor decor,
             double hp, double attack, double speed, double armor,
             double knockbackResistance, int xp, float scale, int tiles,
             int eggBg, int eggSpot) {
            this.id = id;
            this.family = family;
            this.tier = tier;
            this.decor = decor;
            this.hp = hp;
            this.attack = attack;
            this.speed = speed;
            this.armor = armor;
            this.knockbackResistance = knockbackResistance;
            this.xp = xp;
            this.scale = scale;
            this.tiles = tiles;
            this.eggBg = eggBg;
            this.eggSpot = eggSpot;
        }

        public String id() {
            return id;
        }

        public Family family() {
            return family;
        }

        public int tier() {
            return tier;
        }

        public Decor decor() {
            return decor;
        }

        public float scale() {
            return scale;
        }

        public int tiles() {
            return tiles;
        }

        public int eggBg() {
            return eggBg;
        }

        public int eggSpot() {
            return eggSpot;
        }

        public boolean isLord() {
            return tier >= 3;
        }

        public boolean isStatic() {
            return id.startsWith("static_");
        }
    }

    /** Ticks the client attack squash plays for (synced). */
    public static final int ATTACK_TICKS = 12;

    private static final EntityDataAccessor<Integer> DATA_ATTACK_TICKS =
            SynchedEntityData.defineId(SlimeMobEntity.class,
                    EntityDataSerializers.INT);

    private final Kind kind;
    private int hopCooldown;

    public SlimeMobEntity(EntityType<? extends Monster> type, Level level,
                          Kind kind) {
        super(type, level);
        this.kind = kind;
        this.xpReward = kind.xp;
    }

    public Kind kind() {
        return kind;
    }

    public int getAttackTicks() {
        return entityData.get(DATA_ATTACK_TICKS);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ATTACK_TICKS, 0);
    }

    public static AttributeSupplier.Builder attributes(Kind kind) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, kind.hp)
                .add(Attributes.ATTACK_DAMAGE, kind.attack)
                .add(Attributes.MOVEMENT_SPEED, kind.speed)
                .add(Attributes.ARMOR, kind.armor)
                .add(Attributes.FOLLOW_RANGE, kind.isLord() ? 48.0 : 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE,
                        kind.knockbackResistance);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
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
        if (!isAlive()) {
            return;
        }
        // Cloud family drifts down slowly instead of falling.
        if (kind.family == Family.CLOUD && !onGround()
                && getDeltaMovement().y < -0.28) {
            Vec3 v = getDeltaMovement();
            setDeltaMovement(v.x, -0.28, v.z);
        }
        // Slimes hop toward their target instead of walking
        // (the motion the old アクアスライム used).
        LivingEntity target = getTarget();
        if (hopCooldown > 0) {
            hopCooldown--;
        } else if (target != null && onGround()
                && distanceToSqr(target) > 2.25 * kind.scale * kind.scale) {
            Vec3 dir = target.position().subtract(position());
            dir = new Vec3(dir.x, 0.0, dir.z);
            if (dir.lengthSqr() > 0.01) {
                double power = kind.isLord() ? 0.46 : 0.38;
                Vec3 hop = dir.normalize().scale(power);
                setDeltaMovement(hop.x, kind.isLord() ? 0.5 : 0.42, hop.z);
                hopCooldown = (kind.isLord() ? 18 : 14)
                        + random.nextInt(10);
            }
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (!hit || level().isClientSide
                || !(target instanceof LivingEntity living)) {
            return hit;
        }
        entityData.set(DATA_ATTACK_TICKS, ATTACK_TICKS);
        int lord = kind.isLord() ? 1 : 0;
        switch (kind) {
            case POISON_SLIME -> living.addEffect(new MobEffectInstance(
                    MobEffects.POISON, 80, 0));
            default -> {
                switch (kind.family) {
                    case SLUDGE, ICE -> living.addEffect(
                            new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                                    60 + lord * 40, lord));
                    case SALT -> living.addEffect(new MobEffectInstance(
                            MobEffects.WEAKNESS, 80 + lord * 40, lord));
                    case MAGMA -> living.setSecondsOnFire(3 + lord * 2);
                    case CLOUD -> living.addEffect(new MobEffectInstance(
                            MobEffects.LEVITATION, 20 + lord * 20, 0));
                    default -> {
                    }
                }
            }
        }
        if (kind.isStatic()) {
            // Static charge: brief heavy slow on top of the family
            // effect.
            living.addEffect(new MobEffectInstance(
                    MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
        }
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Magma family shrugs off fire/lava; ice family shrugs off
        // freezing.
        if (kind.family == Family.MAGMA
                && source.is(DamageTypeTags.IS_FIRE)) {
            return false;
        }
        if (kind.family == Family.ICE && source.is(DamageTypes.FREEZE)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true; // jelly body
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier,
                                   DamageSource source) {
        return false; // jelly body
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting,
                                       boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        spawnAtLocation(new ItemStack(Items.SLIME_BALL,
                1 + random.nextInt(2 + looting)
                        + (kind.isLord() ? 3 : 0)));
        Item familyDrop = switch (kind.family) {
            case SLUDGE -> Items.CLAY_BALL;
            case SALT -> Items.WHITE_DYE;
            case GEODE -> Items.AMETHYST_SHARD;
            case ICE -> Items.SNOWBALL;
            case MAGMA -> Items.MAGMA_CREAM;
            case CLOUD -> Items.FEATHER;
            case SINGLE -> switch (kind) {
                // fix286: aqua keeps its old drops (slime ball +
                // credit chance below), no family material.
                case AQUA_SLIME -> null;
                case POISON_SLIME -> Items.SPIDER_EYE;
                case METAL_SLIME -> Items.IRON_NUGGET;
                default -> Items.AMETHYST_SHARD;
            };
        };
        float chance = kind.isLord() ? 1.0F : 0.45F + kind.tier * 0.15F;
        if (familyDrop != null && random.nextFloat() < chance) {
            spawnAtLocation(new ItemStack(familyDrop,
                    1 + random.nextInt(1 + looting + kind.tier)));
        }
        if (kind == Kind.METAL_SLIME
                && random.nextFloat() < 0.35F) {
            spawnAtLocation(new ItemStack(Items.GOLD_NUGGET,
                    1 + random.nextInt(2 + looting)));
        }
        if (kind.isLord() || kind == Kind.METAL_SLIME
                || random.nextFloat() < 0.3F) {
            com.example.saomod.currency.ColManager
                    .rewardFromCredits(this, source,
                            (kind.isLord() ? 8 : 1)
                                    + random.nextInt(3 + looting),
                            false);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return kind.isLord() ? SoundEvents.SLIME_SQUISH
                : SoundEvents.SLIME_SQUISH_SMALL;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return kind.isLord() ? SoundEvents.SLIME_HURT
                : SoundEvents.SLIME_HURT_SMALL;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return kind.isLord() ? SoundEvents.SLIME_DEATH
                : SoundEvents.SLIME_DEATH_SMALL;
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos,
                                 net.minecraft.world.level.block.state.BlockState state) {
        playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.4F,
                kind.isLord() ? 0.7F : 1.2F);
    }
}
