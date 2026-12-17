package com.example.saomod.entity;

import com.example.saomod.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Shared SAO boss framework. All 10 bosses use this class with per-kind
 * stats/specials; each kind has a custom vanilla-code model + procedural
 * animation (client/model/BossModel). HP is shown SAO-style by the
 * client EnemyHpBar arc gauges (fix259), not the vanilla boss bar.
 * Natural spawns come from forge biome modifiers (data/.../biome_modifier)
 * gated by {@link #checkNaturalSpawn}; ソードゴーレム is
 * summon-only (no biome modifier). Bosses never despawn
 * (persistence required + removeWhenFarAway=false), including natural
 * spawns; duplicates are prevented by the nearby-boss check below.
 */
public class BossEntity extends Monster {

    // fix520: INCARNATE (old Radius) removed -- the floor-100
    // boss is the dedicated RadiusBossEntity (Radius-08 model).
    public enum Kind {
        XRPHAN, ILLFANG, FATAL_SCYTHE, SKULL_REAPER,
        GLEAM_EYES, NICHOLAS, KAGACHI, ABYSSAL_HORROR, SWORD_GOLEM
    }

    /** Ticks the client attack pose plays for (specials and melee). */
    public static final int ATTACK_TICKS = 15;

    private static final EntityDataAccessor<Integer> DATA_ATTACK_TICKS =
            SynchedEntityData.defineId(BossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_REVIVED =
            SynchedEntityData.defineId(BossEntity.class, EntityDataSerializers.BOOLEAN);

    private final Kind kind;
    /** fix41/fix244: シルヴァリー杖形態の記憶解放術で召喚された
     *  友好MOBソードゴーレムの所有者。Persistent data so it survives
     *  reload; allied golems follow their owner, attack hostile mobs
     *  only (never players/allies), are recognised as an enemy by
     *  nearby hostile mobs, drop nothing and show no HP gauge. */
    public static final String ALLY_OWNER_TAG = "saomod_ally_owner";
    public static final String ALLY_EXPIRY_TAG = "saomod_ally_expiry";

    public boolean isAlliedSummon() {
        return getPersistentData().hasUUID(ALLY_OWNER_TAG);
    }

    public java.util.UUID allyOwner() {
        return isAlliedSummon() ? getPersistentData().getUUID(ALLY_OWNER_TAG) : null;
    }
    private int specialCooldown = 100;
    private int summonStage = 0;
    /** fix228: Illfang's opening kobold sentinels summoned. */
    private boolean sentinelsSummoned = false;
    private boolean revived = false;

    public BossEntity(EntityType<? extends Monster> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        this.setPersistenceRequired();
        if (isFlying()) {
            this.setNoGravity(true);
        }
    }

    public Kind kind() {
        return kind;
    }

    /** Remaining attack-pose ticks, synced for client animation. */
    public int getAttackTicks() {
        return entityData.get(DATA_ATTACK_TICKS);
    }

    /** Sword Golem has used its one revive (synced for client pose). */
    public boolean isRevived() {
        return entityData.get(DATA_REVIVED);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_ATTACK_TICKS, 0);
        entityData.define(DATA_REVIVED, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("SaoRevived", revived);
        tag.putInt("SaoSummonStage", summonStage);
        tag.putBoolean("SaoSentinels", sentinelsSummoned);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        revived = tag.getBoolean("SaoRevived");
        entityData.set(DATA_REVIVED, revived);
        summonStage = tag.getInt("SaoSummonStage");
        sentinelsSummoned = tag.getBoolean("SaoSentinels");
    }

    /**
     * Natural-spawn gate used by the spawn-placement registration.
     * Non-natural spawns (eggs, summon crystals, commands) always pass.
     */
    public static boolean checkNaturalSpawn(Kind kind, EntityType<? extends BossEntity> type,
            ServerLevelAccessor level, MobSpawnType spawnType,
            BlockPos pos, RandomSource random) {
        if (spawnType != MobSpawnType.NATURAL
                && spawnType != MobSpawnType.CHUNK_GENERATION) {
            return true;
        }
        // fix174: implemented enemy mobs only appear in Aincrad.
        if (!com.example.saomod.aincrad.Aincrad.isAincrad(level.getLevel())) {
            return false;
        }
        // Never two of the same boss near each other (they never despawn).
        boolean duplicateNearby = !level.getLevel().getEntitiesOfClass(
                BossEntity.class, new AABB(pos).inflate(128.0),
                e -> e.kind() == kind && e.isAlive()).isEmpty();
        if (duplicateNearby) {
            return false;
        }
        return switch (kind) {
            // Snowy peaks, high up, under open sky.
            case XRPHAN -> pos.getY() >= 80 && level.canSeeSky(pos);
            // Surface bosses: open sky so they do not appear in caves.
            case ILLFANG, KAGACHI -> level.canSeeSky(pos);
            case GLEAM_EYES -> pos.getY() >= 70 && level.canSeeSky(pos);
            // 背教者ニコラス: only while it is actually snowing here.
            case NICHOLAS -> level.canSeeSky(pos)
                    && level.getLevel().isRaining()
                    && level.getBiome(pos).value().getPrecipitationAt(pos)
                            == Biome.Precipitation.SNOW;
            // Cave bosses: underground only.
            case FATAL_SCYTHE -> pos.getY() < 20 && !level.canSeeSky(pos);
            case SKULL_REAPER -> pos.getY() < 40 && !level.canSeeSky(pos);
            // Ocean horror: in the water, below the surface.
            case ABYSSAL_HORROR -> pos.getY() < 63
                    && level.getFluidState(pos).is(FluidTags.WATER);
            // Summon-only bosses have no biome modifier; refuse natural
            // spawns defensively in case one is added by a datapack.
            case SWORD_GOLEM -> false;
        };
    }

    public boolean isFlying() {
        // fix524: XRPHAN is FrostWyrmEntity (dedicated
        // FrostWyrm-01 flight/grounded fight); the old
        // hover-chase here must not fight its Step.move().
        return kind == Kind.FATAL_SCYTHE
                || kind == Kind.ABYSSAL_HORROR;
    }

    public static String bossId(Kind kind) {
        return switch (kind) {
            case XRPHAN -> "xrphan_white_wyrm";
            case ILLFANG -> "illfang_kobold_lord";
            case FATAL_SCYTHE -> "fatal_scythe";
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
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                this, Player.class, 10, true, false,
                target -> !isAlliedSummon()));
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (isAlliedSummon()) {
            // 友好MOB: 敵対MOBだけが攻撃対象。プレイヤー・住人・
            // 動物・他の味方召喚は決して攻撃しない。
            return target instanceof Enemy
                    && !(target instanceof BossEntity b && b.isAlliedSummon())
                    && super.canAttack(target);
        }
        return super.canAttack(target);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isAlliedSummon() && source.getEntity() != null
                && (source.getEntity().getUUID().equals(allyOwner())
                        || (source.getEntity() instanceof BossEntity b
                                && b.isAlliedSummon()
                                && allyOwner() != null
                                && allyOwner().equals(b.allyOwner())))) {
            return false; // 友好MOB: 所有者と同所有者の味方召喚からは無傷
        }
        // Sword Golem revives once at half health (canon regeneration).
        // fix12: server-only, and only for damage that would actually be
        // accepted and lethal after armor/magic/absorption - an
        // invulnerable, resisted or i-frame-blocked hit must not consume
        // the revive, and the client must not mutate revived/HP.
        if (kind == Kind.SWORD_GOLEM && !revived
                && !level().isClientSide && amount > 0 && isAlive()
                && !isInvulnerableTo(source)
                && isLethalAfterMitigation(source, amount)) {
            revived = true;
            entityData.set(DATA_REVIVED, true);
            this.setHealth(this.getMaxHealth() * 0.5F);
            if (level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                        getX(), getY() + 2, getZ(), 60, 1, 2, 1, 0.1);
            }
            return false;
        }
        return super.hurt(source, amount);
    }

    /** Would super.hurt() accept this hit and would it kill? Mirrors the
     *  vanilla checks (i-frame window, armor, magic absorb, absorption)
     *  without applying anything. */
    private boolean isLethalAfterMitigation(DamageSource source, float amount) {
        float effective = getDamageAfterMagicAbsorb(source,
                getDamageAfterArmorAbsorb(source, amount));
        if (effective <= 0) {
            return false;
        }
        if (invulnerableTime > 10 && effective <= lastHurt) {
            return false; // inside i-frames and not stronger: rejected
        }
        return effective >= getHealth() + getAbsorptionAmount();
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
        if (isAlliedSummon()) {
            long expiry = getPersistentData().getLong(ALLY_EXPIRY_TAG);
            if (expiry > 0 && level().getGameTime() > expiry) {
                if (level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                            getX(), getY() + 2.0, getZ(),
                            40, 1.0, 2.0, 1.0, 0.05);
                }
                discard();
                return;
            }
            tickAlliedSummon();
        }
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
        double range = specialRange();
        if (this.distanceToSqr(target) > range * range) {
            return;
        }
        specialAttack(target);
    }

    /**
     * fix244: 友好MOBとしての毎tick処理。
     * - 敵対MOB (Enemy) だけを標的にする。所有者を狙っている敵を
     *   最優先、次にプレイヤーを狙っている敵、次に一番近い敵。
     * - 標的が居なければ所有者に追従する (離れすぎたら傍へ転移)。
     * - 近くの敵対MOBからは敵として認識される: 標的が無い／
     *   プレイヤーを狙っている敵対MOBは、このゴーレムを狙うように
     *   なる (盾構えでヘイトを集めているタンクからは奪わない)。
     * 数値 (索敵32m / 認識24m / 追従10m) は仮置き。
     */
    private void tickAlliedSummon() {
        ServerLevel level = (ServerLevel) level();
        Player owner = allyOwner() == null ? null
                : level.getPlayerByUUID(allyOwner());
        boolean ownerHere = owner != null && owner.isAlive();

        LivingEntity current = getTarget();
        if (current != null && (!current.isAlive()
                || !(current instanceof Enemy)
                || (current instanceof BossEntity b && b.isAlliedSummon())
                || distanceToSqr(current) > 48.0 * 48.0
                || (ownerHere && owner.distanceToSqr(this) > 48.0 * 48.0))) {
            current = null;
            setTarget(null);
        }
        if (current == null && tickCount % 10 == 0) {
            LivingEntity best = null;
            int bestPriority = Integer.MAX_VALUE;
            double bestDist = Double.MAX_VALUE;
            for (LivingEntity e : level.getEntitiesOfClass(
                    LivingEntity.class, getBoundingBox().inflate(32.0),
                    e -> e.isAlive() && e instanceof Enemy && e != this
                            && !(e instanceof BossEntity b
                                    && b.isAlliedSummon()))) {
                double d = distanceToSqr(e);
                if (d > 32.0 * 32.0) {
                    continue;
                }
                LivingEntity foeTarget = e instanceof Mob mob
                        ? mob.getTarget() : null;
                int priority = ownerHere && foeTarget == owner ? 0
                        : foeTarget instanceof Player ? 1 : 2;
                if (priority < bestPriority
                        || (priority == bestPriority && d < bestDist)) {
                    bestPriority = priority;
                    bestDist = d;
                    best = e;
                }
            }
            if (best != null) {
                setTarget(best);
                current = best;
                // 敵として認識させる: 相手にもこちらを狙わせる。
                if (best instanceof Mob mob && mob.getTarget() != this
                        && !isShieldGuarding(mob.getTarget())) {
                    mob.setTarget(this);
                }
            }
        }

        // 敵対MOBからの認識: 近くの敵はプレイヤーより先に
        // このゴーレムを敵として狙う。圏内 (町) では引き寄せない。
        if (tickCount % 10 == Math.floorMod(getId(), 10)
                && !com.example.saomod.aincrad.Aincrad.inSafeZone(this)) {
            for (Mob mob : level.getEntitiesOfClass(Mob.class,
                    getBoundingBox().inflate(24.0),
                    m -> m.isAlive() && m instanceof Enemy && m != this
                            && !(m instanceof BossEntity b
                                    && b.isAlliedSummon()))) {
                if (distanceToSqr(mob) > 24.0 * 24.0
                        || mob.getTarget() == this) {
                    continue;
                }
                LivingEntity foeTarget = mob.getTarget();
                if ((foeTarget == null || !foeTarget.isAlive()
                        || foeTarget instanceof Player)
                        && !isShieldGuarding(foeTarget)
                        && mob.canAttack(this)) {
                    mob.setTarget(this);
                }
            }
        }

        // 追従: 戦闘中でなければ所有者の傍へ。
        if (ownerHere && current == null) {
            double distSqr = owner.distanceToSqr(this);
            if (distSqr > 40.0 * 40.0) {
                teleportTo(owner.getX() + 2.0, owner.getY(),
                        owner.getZ() + 2.0);
                getNavigation().stop();
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                        getX(), getY() + 2.0, getZ(),
                        30, 1.0, 2.0, 1.0, 0.05);
            } else if (distSqr > 10.0 * 10.0 && tickCount % 20 == 0) {
                getNavigation().moveTo(owner, 1.05);
            }
        }
    }

    /** 盾を構えてヘイトを集めているプレイヤーか (スレットフル・
     *  ロアーのタンクからは敵の標的を奪わない)。 */
    private static boolean isShieldGuarding(LivingEntity target) {
        return target instanceof Player player && player.isUsingItem()
                && player.isBlocking()
                && player.getUseItem().getItem() instanceof ShieldItem;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && !level().isClientSide) {
            entityData.set(DATA_ATTACK_TICKS, ATTACK_TICKS);
        }
        return hit;
    }

    /** Trigger distance for the periodic special (fix523 hook). */
    protected double specialRange() {
        return 24.0;
    }

    protected void specialAttack(LivingEntity target) {
        entityData.set(DATA_ATTACK_TICKS, ATTACK_TICKS);
        ServerLevel level = (ServerLevel) level();
        switch (kind) {
            // fix524: Xrphan is FrostWyrmEntity (dedicated
            // FrostWyrm-01 model + breath/claw/tail judgement);
            // it overrides specialAttack, so this never runs.
            case XRPHAN -> { }
            case ILLFANG -> { // kobold sentinels beside the boss
                // fix228: コボルト・ウォーリア appear beside Illfang
                // in the boss room (2 on first aggro, 2 more at each
                // HP threshold, at most 6 alive) and never in the
                // field. Replaces the old zombie summons.
                if (!sentinelsSummoned) {
                    sentinelsSummoned = true;
                    summonKoboldSentinels(level, target, 2);
                }
                int stage = (int) (4 - this.getHealth() / this.getMaxHealth() * 4);
                if (stage > summonStage) {
                    summonStage = stage;
                    summonKoboldSentinels(level, target, 2);
                }
                areaEffect(this, 5.0, 12.0F, null, 0, 0);
            }
            case FATAL_SCYTHE -> { // shadow step behind target + heavy scythe
                Vec3 behind = target.position().subtract(target.getLookAngle().scale(2.0));
                this.teleportTo(behind.x, behind.y, behind.z);
                areaEffect(target, 4.0, 22.0F, MobEffects.WEAKNESS, 60, 1);
                particles(ParticleTypes.SQUID_INK, this.position(), 40);
            }
            // fix523: Skull Reaper is SkullReaperEntity (dedicated
            // GeckoLib model + scythe-arc judgement); it overrides
            // specialAttack, so this case never runs.
            case SKULL_REAPER -> { }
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

    /** fix228: spawn kobold sentinels flanking Illfang (left/right
     *  of his facing), already targeting his target. */
    private void summonKoboldSentinels(ServerLevel level,
                                       LivingEntity target, int count) {
        long alive = level.getEntitiesOfClass(FieldMobEntity.class,
                getBoundingBox().inflate(32.0),
                e -> e.isAlive()
                        && e.kind() == FieldMobEntity.Kind.KOBOLD_WARRIOR)
                .size();
        double yaw = Math.toRadians(getYRot());
        // Right-hand vector of the facing direction.
        double rightX = -Math.cos(yaw);
        double rightZ = -Math.sin(yaw);
        double[][] offsets = {{2.6, 0.0}, {-2.6, 0.0},
                {2.6, 2.6}, {-2.6, 2.6}};
        for (int i = 0; i < count && alive + i < 6; i++) {
            FieldMobEntity kobold = com.example.saomod.ModEntities
                    .KOBOLD_WARRIOR.get().create(level);
            if (kobold == null) {
                continue;
            }
            double side = offsets[i][0];
            double forward = offsets[i][1];
            double x = getX() + rightX * side
                    - Math.sin(yaw) * forward;
            double z = getZ() + rightZ * side
                    + Math.cos(yaw) * forward;
            kobold.moveTo(x, getY(), z, getYRot(), 0.0F);
            kobold.setPersistenceRequired();
            kobold.getPersistentData().putInt(
                    com.example.saomod.aincrad.Aincrad.TAG_FLOOR, 1);
            if (target != null && target.isAlive()) {
                kobold.setTarget(target);
            }
            level.addFreshEntity(kobold);
            level.sendParticles(ParticleTypes.SMOKE, x, getY() + 1.0, z,
                    20, 0.4, 0.8, 0.4, 0.02);
        }
        if (count > 0 && alive < 6) {
            level.playSound(null, blockPosition(),
                    SoundEvents.ZOMBIE_AMBIENT, SoundSource.HOSTILE,
                    1.0F, 0.7F);
        }
    }

    private void areaEffect(LivingEntity center, double radius, float damage,
                            net.minecraft.world.effect.MobEffect effect, int ticks, int amp) {
        ServerLevel level = (ServerLevel) level();
        if (isAlliedSummon()) {
            // Allied golem spin: hostile mobs only, players untouched.
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
                    new AABB(center.position(), center.position()).inflate(radius),
                    e -> e.isAlive() && e instanceof Enemy && e != this
                            && !(e instanceof BossEntity b && b.isAlliedSummon()))) {
                e.hurt(level.damageSources().mobAttack(this), damage);
                if (effect != null) {
                    e.addEffect(new MobEffectInstance(effect, ticks, amp));
                }
            }
            return;
        }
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
        if (isAlliedSummon()) {
            return; // summoned ally: no シルヴァリー duplicate drop
        }
        // fix405: SAコアはボスドロップから削除（入手方法は別途）。
        // 固有ドロップのあるボスだけそれを落とし、他はクレジットのみ。
        ItemStack drop = switch (kind) {
            case XRPHAN -> new ItemStack(ModItems.CRYSTALLITE_INGOT.get(), 2);
            case SWORD_GOLEM -> new ItemStack(ModItems.SILVARY_ETERNITY.get());
            case NICHOLAS -> new ItemStack(
                    com.example.saomod.ModBossItems.REVIVAL_CRYSTAL.get());
            // fix406/fix412: 1層ボス イルファング・ザ・コボルドロードは
            // コート・オブ・ミッドナイトのみ確定ドロップ
            // （1個、ドロップ増加の影響なし）。
            case ILLFANG -> new ItemStack(
                    com.example.saomod.ModArmorItems.COAT_OF_MIDNIGHT.get());
            // fix412: カタナは10層ボス カガチ・ザ・サムライロードの
            // 確定ドロップ（1個、ドロップ増加の影響なし）。
            case KAGACHI -> new ItemStack(
                    com.example.saomod.ModSaopItems.KATANA.get());
            default -> ItemStack.EMPTY;
        };
        if (!drop.isEmpty()) {
            this.spawnAtLocation(drop);
        }
        // fix490: boss Col payout, split between contributors
        // (was 100+ credits dropped as items).
        com.example.saomod.currency.ColManager.rewardFromCredits(
                this, source,
                100 + random.nextInt(100 + looting * 20), true);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }
}
