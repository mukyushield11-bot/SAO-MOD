package com.example.saomod.entity;

import com.example.saomod.ModGunItems;
import com.example.saomod.ModItems;
import com.example.saomod.ggo.GunSkin;
import com.example.saomod.item.GunSkinTicketItem;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/**
 * fix359: 武装集団 -- hostile gunmen who set up a camp on the
 * overworld field (built and spawned by
 * {@code ggo.ArmedGroupCamp}: A-frame tents, campfire, lanterns,
 * barrels, like the reference camp images).
 *
 * <p>Three roles share one entity type: rifleman (assault rifle,
 * keeps mid range), shotgunner (closes in, spread shot) and the
 * leader (tougher, pistol, better drops). They shoot hitscan
 * bursts with a tracer and a gunshot sound -- accuracy falls with
 * distance and against a sprinting target, so strafing / rolling
 * works. Hurting one alerts the whole camp. Without a target they
 * stroll around the camp and walk back if they stray too far.
 *
 * <p>Drops: credits always; a 銃スキン ticket (random non-default
 * {@link GunSkin}, applied to a held gun by right-click) at a
 * medium rate -- 30% for members, 60% for the leader. Numbers are
 * placeholders.
 */
public class ArmedGroupEntity extends PathfinderMob {

    public enum Role {
        RIFLEMAN("武装集団員", 45.0, 5.0, 34.0, 0.30),
        SHOTGUNNER("武装集団員", 55.0, 6.0, 22.0, 0.30),
        LEADER("武装集団リーダー", 110.0, 7.0, 36.0, 0.60);

        final String displayName;
        final double health;
        final double attack;
        /** Shooting range in blocks. */
        final double range;
        /** 銃スキン ticket drop chance. */
        final double skinChance;

        Role(String displayName, double health, double attack,
             double range, double skinChance) {
            this.displayName = displayName;
            this.health = health;
            this.attack = attack;
            this.range = range;
            this.skinChance = skinChance;
        }
    }

    private static final EntityDataAccessor<Integer> DATA_ROLE =
            SynchedEntityData.defineId(ArmedGroupEntity.class,
                    EntityDataSerializers.INT);

    private boolean roleSet;
    @Nullable
    private BlockPos homePos;
    private int shootCooldown;
    private int meleeCooldown;

    public ArmedGroupEntity(EntityType<? extends PathfinderMob> type,
                            Level level) {
        super(type, level);
        setCanPickUpLoot(false);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setDropChance(slot, 0.0F);
        }
        shootCooldown = 30 + random.nextInt(30);
    }

    public Role role() {
        int i = entityData.get(DATA_ROLE);
        return i >= 0 && i < Role.values().length
                ? Role.values()[i] : Role.RIFLEMAN;
    }

    /** Set by the camp builder before adding to the world (or by
     *  finalizeSpawn for spawn eggs). Applies role stats + gear. */
    public void setRole(Role role) {
        entityData.set(DATA_ROLE, role.ordinal());
        roleSet = true;
        var health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(role.health);
        }
        var attack = getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) {
            attack.setBaseValue(role.attack);
        }
        setHealth((float) role.health);
        xpReward = role == Role.LEADER ? 25 : 12;
        equipGear(role);
    }

    private void equipGear(Role role) {
        ItemStack gun = switch (role) {
            case RIFLEMAN -> new ItemStack(random.nextBoolean()
                    ? ModGunItems.AK47.get() : ModGunItems.M4A1.get());
            case SHOTGUNNER ->
                    new ItemStack(ModGunItems.M870_BREACHER.get());
            case LEADER ->
                    new ItemStack(ModGunItems.COLT_DOUBLE_EAGLE.get());
        };
        setItemSlot(EquipmentSlot.MAINHAND, gun);
        setItemSlot(EquipmentSlot.HEAD, new ItemStack(
                role == Role.LEADER ? Items.IRON_HELMET
                        : Items.LEATHER_HELMET));
        setItemSlot(EquipmentSlot.CHEST, new ItemStack(
                role == Role.RIFLEMAN ? Items.LEATHER_CHESTPLATE
                        : Items.CHAINMAIL_CHESTPLATE));
        setItemSlot(EquipmentSlot.LEGS,
                new ItemStack(Items.LEATHER_LEGGINGS));
        setItemSlot(EquipmentSlot.FEET,
                new ItemStack(Items.LEATHER_BOOTS));
    }

    public void setHomePos(BlockPos pos) {
        homePos = pos.immutable();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, Role.RIFLEMAN.health)
                .add(Attributes.ATTACK_DAMAGE, Role.RIFLEMAN.attack)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ROLE, Role.RIFLEMAN.ordinal());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5,
                new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this,
                Player.class, 12.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        // Hurting one alerts the rest of the camp.
        targetSelector.addGoal(1,
                new HurtByTargetGoal(this).setAlertOthers(
                        ArmedGroupEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this, Player.class, true));
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level,
                                        DifficultyInstance difficulty,
                                        MobSpawnType spawnType,
                                        @Nullable SpawnGroupData spawnData,
                                        @Nullable CompoundTag dataTag) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty,
                spawnType, spawnData, dataTag);
        if (!roleSet) {
            // Spawn egg / summon: mostly riflemen, sometimes the
            // other roles so every look is testable from one egg.
            float roll = random.nextFloat();
            setRole(roll < 0.55F ? Role.RIFLEMAN
                    : roll < 0.85F ? Role.SHOTGUNNER : Role.LEADER);
        }
        if (homePos == null) {
            homePos = blockPosition();
        }
        return result;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        if (shootCooldown > 0) {
            shootCooldown--;
        }
        if (meleeCooldown > 0) {
            meleeCooldown--;
        }
        LivingEntity target = getTarget();
        if (target != null && target.isAlive()) {
            tickCombat(server, target);
        } else if (homePos != null && tickCount % 40 == 0
                && blockPosition().distSqr(homePos) > 24 * 24) {
            // Strayed from the camp: walk back.
            getNavigation().moveTo(homePos.getX() + 0.5,
                    homePos.getY(), homePos.getZ() + 0.5, 1.0);
        }
    }

    private void tickCombat(ServerLevel server, LivingEntity target) {
        double dist = distanceTo(target);
        getLookControl().setLookAt(target, 30.0F, 30.0F);
        // Keep a firing distance: close in when far, back off when
        // the player gets in their face (shotgunners stay closer).
        double preferred = role() == Role.SHOTGUNNER ? 9.0 : 15.0;
        if (tickCount % 10 == 0) {
            if (dist > preferred + 4.0) {
                getNavigation().moveTo(target, 1.15);
            } else if (dist < preferred - 5.0) {
                Vec3 away = position().subtract(target.position())
                        .normalize().scale(8.0).add(position());
                getNavigation().moveTo(away.x, away.y, away.z, 1.1);
            } else {
                getNavigation().stop();
            }
        }
        if (dist < 2.4 && meleeCooldown <= 0) {
            meleeCooldown = 20;
            swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            doHurtTarget(target);
            return;
        }
        if (shootCooldown > 0 || dist > role().range
                || !hasLineOfSight(target)) {
            return;
        }
        shoot(server, target, dist);
        shootCooldown = switch (role()) {
            case RIFLEMAN -> 34 + random.nextInt(22);
            case SHOTGUNNER -> 48 + random.nextInt(24);
            case LEADER -> 26 + random.nextInt(16);
        };
    }

    /** One hitscan shot (shotgunner: 3 pellets). Accuracy falls
     *  with distance and against sprinting targets. */
    private void shoot(ServerLevel server, LivingEntity target,
                       double dist) {
        swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        server.playSound(null, blockPosition(),
                SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE,
                0.7F, 1.7F + random.nextFloat() * 0.3F);
        int pellets = role() == Role.SHOTGUNNER ? 3 : 1;
        float damage = switch (role()) {
            case RIFLEMAN -> 4.0F;
            case SHOTGUNNER -> 2.5F;
            case LEADER -> 5.0F;
        };
        Vec3 from = getEyePosition().add(0.0, -0.15, 0.0);
        for (int i = 0; i < pellets; i++) {
            double hitChance = 0.82 - dist * 0.012
                    - (target.isSprinting() ? 0.18 : 0.0)
                    - (role() == Role.SHOTGUNNER ? 0.10 : 0.0);
            boolean hit = random.nextDouble()
                    < Math.max(0.12, hitChance);
            Vec3 aim = target.position()
                    .add(0.0, target.getBbHeight() * 0.65, 0.0);
            if (!hit) {
                aim = aim.add((random.nextDouble() - 0.5) * 2.4,
                        (random.nextDouble() - 0.5) * 1.2,
                        (random.nextDouble() - 0.5) * 2.4);
            }
            tracer(server, from, aim);
            if (hit) {
                target.hurt(damageSources().mobAttack(this), damage);
            }
        }
    }

    private void tracer(ServerLevel server, Vec3 from, Vec3 to) {
        Vec3 delta = to.subtract(from);
        double length = delta.length();
        int steps = Math.max(2, (int) (length * 1.5));
        for (int i = 1; i <= steps; i++) {
            Vec3 p = from.add(delta.scale((double) i / steps));
            server.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z,
                    1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source,
                                       int looting,
                                       boolean recentlyHit) {
        boolean leader = role() == Role.LEADER;
        int credits = leader ? 120 + random.nextInt(101)
                : 25 + random.nextInt(36);
        credits += looting * (leader ? 20 : 8);
        spawnAtLocation(new ItemStack(ModItems.CREDIT.get(), credits));
        // 銃スキン at a medium rate (member 30% / leader 60%,
        // +5% per looting level).
        if (random.nextDouble()
                < role().skinChance + looting * 0.05) {
            GunSkin[] skins = GunSkin.values();
            GunSkin skin = skins[1 + random.nextInt(skins.length - 1)];
            spawnAtLocation(GunSkinTicketItem.create(skin));
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ArmedRole", role().ordinal());
        if (homePos != null) {
            tag.putLong("ArmedHome", homePos.asLong());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("ArmedRole")) {
            int i = tag.getInt("ArmedRole");
            if (i >= 0 && i < Role.values().length) {
                float savedHealth = getHealth();
                setRole(Role.values()[i]);
                // setRole heals to full; keep the saved damage.
                if (savedHealth > 0.0F) {
                    setHealth(Math.min(savedHealth,
                            (float) Role.values()[i].health));
                }
            }
        }
        if (tag.contains("ArmedHome")) {
            homePos = BlockPos.of(tag.getLong("ArmedHome"));
        }
    }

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
