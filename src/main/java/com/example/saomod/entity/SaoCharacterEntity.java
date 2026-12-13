package com.example.saomod.entity;

import com.example.saomod.ModSaopItems;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/**
 * fix163: 中立MOB ヒースクリフ / ユウキ.
 *
 * <p>Both are neutral: they never pick a fight with a player, but
 * retaliate (and stay angry for a while, vanilla NeutralMob anger)
 * when attacked. Equipment is fixed and always worn:
 * ヒースクリフ = リベレイターの剣 + リベレイターの盾,
 * ユウキ = マクアフィテル.
 *
 * <p>Drops are guaranteed and exact: on death ヒースクリフ drops
 * one リベレイターの剣 and one リベレイターの盾, ユウキ drops one
 * マクアフィテル — always 100%, regardless of who/what killed them,
 * and ドロップ増加 (Looting) never adds more (the looting level
 * passed to {@link #dropCustomDeathLoot} is deliberately ignored and
 * the worn equipment itself has a 0% equipment-drop chance, so the
 * fixed drop is the only copy).
 */
public class SaoCharacterEntity extends PathfinderMob implements NeutralMob {

    public enum Kind { HEATHCLIFF, YUUKI }

    private static final EntityDataAccessor<Integer> DATA_REMAINING_ANGER_TIME =
            SynchedEntityData.defineId(SaoCharacterEntity.class,
                    EntityDataSerializers.INT);

    private final Kind kind;
    @Nullable
    private UUID persistentAngerTarget;
    private int shieldBlockTicks;
    private int dashCooldown;

    public SaoCharacterEntity(EntityType<? extends PathfinderMob> type, Level level,
                              Kind kind) {
        super(type, level);
        this.kind = kind;
        equipFixedGear();
        // Weapons/shield never drop as equipment; the guaranteed fixed
        // drop in dropCustomDeathLoot is the only one.
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setDropChance(slot, 0.0F);
        }
        setCanPickUpLoot(false);
    }

    public Kind kind() {
        return kind;
    }

    public static AttributeSupplier.Builder attributes(double health, double attack,
                                                        double speed, double armor) {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.ATTACK_DAMAGE, attack)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ARMOR, armor)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    /** Fixed gear, (re)applied on construction and spawn finalisation
     *  so it is present however the mob was summoned. */
    private void equipFixedGear() {
        if (kind == Kind.HEATHCLIFF) {
            setItemSlot(EquipmentSlot.MAINHAND,
                    new ItemStack(ModSaopItems.LIBERATOR_SWORD.get()));
            setItemSlot(EquipmentSlot.OFFHAND,
                    new ItemStack(ModSaopItems.LIBERATOR_SHIELD.get()));
        } else {
            setItemSlot(EquipmentSlot.MAINHAND,
                    new ItemStack(ModSaopItems.MACUAHUITL.get()));
            setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        // Neutral: only fight back. HurtByTargetGoal makes the attacker
        // the target; the anger timer keeps them hostile for a while
        // even if line of sight is broken.
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this,
                Player.class, 10, true, false, this::isAngryAt));
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level,
                                        DifficultyInstance difficulty,
                                        MobSpawnType spawnType,
                                        @Nullable SpawnGroupData spawnData,
                                        @Nullable CompoundTag dataTag) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, spawnType,
                spawnData, dataTag);
        equipFixedGear();
        if (kind == Kind.HEATHCLIFF) {
            // No natural spawn; once placed he stays.
            setPersistenceRequired();
        }
        return result;
    }

    /** ユウキ natural spawn: ground, daylight-level brightness
     *  (biome restriction to 妖精の森 is data-driven). */
    public static boolean checkYuukiSpawn(EntityType<SaoCharacterEntity> type,
                                          ServerLevelAccessor level,
                                          MobSpawnType spawnType, BlockPos pos,
                                          RandomSource random) {
        return Mob.checkMobSpawnRules(type, level, spawnType, pos, random)
                && level.getRawBrightness(pos, 0) > 8;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        updatePersistentAnger((ServerLevel) level(), true);
        if (shieldBlockTicks > 0 && --shieldBlockTicks == 0 && isUsingItem()) {
            stopUsingItem();
        }
        if (dashCooldown > 0) {
            dashCooldown--;
        }
        // ユウキ: occasional dash-in when her target is a few blocks off.
        if (kind == Kind.YUUKI && dashCooldown == 0 && onGround()) {
            LivingEntity target = getTarget();
            if (target != null && target.isAlive()) {
                double distSq = distanceToSqr(target);
                if (distSq > 16.0 && distSq < 81.0) {
                    Vec3 dir = target.position().subtract(position())
                            .multiply(1.0, 0.0, 1.0).normalize();
                    setDeltaMovement(dir.x * 0.9, 0.42, dir.z * 0.9);
                    dashCooldown = 60;
                }
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // ヒースクリフ: sometimes blocks a frontal hit with the shield.
        if (kind == Kind.HEATHCLIFF && !level().isClientSide
                && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD)
                && source.getEntity() instanceof LivingEntity attacker
                && attacker != this && random.nextFloat() < 0.35F) {
            Vec3 toAttacker = attacker.position().subtract(position())
                    .multiply(1.0, 0.0, 1.0);
            Vec3 facing = getLookAngle().multiply(1.0, 0.0, 1.0);
            if (toAttacker.lengthSqr() > 0.01 && facing.lengthSqr() > 0.01
                    && toAttacker.normalize().dot(facing.normalize()) > 0.0) {
                startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
                shieldBlockTicks = 12;
                playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 1.0F);
                amount *= 0.2F;
            }
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && source.getEntity() instanceof LivingEntity attacker) {
            setPersistentAngerTarget(attacker.getUUID());
            startPersistentAngerTimer();
            setTarget(attacker);
        }
        return hurt;
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting,
                                       boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        // Guaranteed exact drops. Looting (ドロップ増加) intentionally
        // has no effect, and recentlyHit is ignored so the drop happens
        // even when killed by the environment / another mob.
        if (kind == Kind.HEATHCLIFF) {
            spawnAtLocation(new ItemStack(ModSaopItems.LIBERATOR_SWORD.get()));
            spawnAtLocation(new ItemStack(ModSaopItems.LIBERATOR_SHIELD.get()));
        } else {
            spawnAtLocation(new ItemStack(ModSaopItems.MACUAHUITL.get()));
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        // ヒースクリフ never despawns; ユウキ (natural spawn in the
        // fairy forest) despawns like a normal creature so she cannot
        // accumulate / be farmed from a pile of persistent copies.
        return kind == Kind.YUUKI && !hasCustomName();
    }

    // ---- NeutralMob anger plumbing (vanilla pattern) ----

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_REMAINING_ANGER_TIME, 0);
    }

    @Override
    public int getRemainingPersistentAngerTime() {
        return entityData.get(DATA_REMAINING_ANGER_TIME);
    }

    @Override
    public void setRemainingPersistentAngerTime(int time) {
        entityData.set(DATA_REMAINING_ANGER_TIME, time);
    }

    @Nullable
    @Override
    public UUID getPersistentAngerTarget() {
        return persistentAngerTarget;
    }

    @Override
    public void setPersistentAngerTarget(@Nullable UUID target) {
        persistentAngerTarget = target;
    }

    @Override
    public void startPersistentAngerTimer() {
        setRemainingPersistentAngerTime(400 + random.nextInt(400));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        addPersistentAngerSaveData(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        readPersistentAngerSaveData(level(), tag);
        // Gear is fixed; restore it even if an old save lost it.
        equipFixedGear();
    }

    // ---- Sounds (placeholder: villager-ish / player hurt) ----

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }
}
