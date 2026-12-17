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
        GLEAM_EYES, NICHOLAS, KAGACHI, ABYSSAL_HORROR, SWORD_GOLEM,
        // fix528: floor-71 GosilsaEntity (dedicated GeckoLib boss).
        GOSILSA,
        // fix529: floor-14 HrimgarEntity (user asset, GeckoLib).
        HRIMGAR,
        // fix535: floor-91 DorzelEntity (ChaosDrake-03, GeckoLib).
        DORZEL,
        // fix538: floor-2 Taurus kings (TaurusKings-01, GeckoLib,
        // one shared TaurusFight in Formation.VANGUARD).
        ASTERIOS, NATO, BARAN,
        // fix538: SBC Trommel Zwei (SBCTrommelZwei-04 (fix541, was -01), GeckoLib),
        // GGO desert raid boss, natural spawn handled by
        // GgoDimension (not a biome modifier).
        SBC_TROMMEL_ZWEI,
        // fix539: floor-3 NeriusEntity (Nerius-02, GeckoLib).
        NERIUS,
        // fix540: floor-4 WythegeEntity (Wythege-01, GeckoLib).
        WYTHEGE,
        // fix542: floor-5 FuscusEntity (Fuscus-01, GeckoLib).
        FUSCUS,
        // fix543: floor-6 IrrationalCubeEntity
        // (IrrationalCube-01, GeckoLib).
        IRRATIONAL_CUBE,
        // fix544: floor-7 EmberWyrmEntity (EmberWyrm-02,
        // GeckoLib; entity id ember_wyrm).
        AGIELA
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
            // fix537: via WinterNicholas-01's canSpawn (precipitating,
            // snow at this spot, open sky) -- same rule as before.
            case NICHOLAS -> com.example.saomod.entity.nicholas
                    .WinterNicholasFight.canSpawn(
                            level.getLevel().isRaining(),
                            level.getBiome(pos).value()
                                    .getPrecipitationAt(pos)
                                    == Biome.Precipitation.SNOW,
                            level.canSeeSky(pos));
            // Cave bosses: underground only.
            case FATAL_SCYTHE -> pos.getY() < 20 && !level.canSeeSky(pos);
            case SKULL_REAPER -> pos.getY() < 40 && !level.canSeeSky(pos);
            // fix528: Sword Golem / Abyssal Horror appear only in the
            // Underworld, placed directly by UwGuardianSpawner (not a
            // natural spawn, so this gate is not involved). Natural /
            // chunk-generation spawns are refused everywhere (the
            // Abyssal Horror ocean biome modifier was deleted).
            // Floor-71 Gosilsa is a floor boss: summoned only.
            // fix535: floor-91 Dorzel is a floor boss: summoned only.
            case ABYSSAL_HORROR, SWORD_GOLEM, GOSILSA, HRIMGAR, DORZEL
                    -> false;
            // fix538: floor-2 Taurus kings are summoned only;
            // SBC Trommel Zwei's GGO desert natural spawn is
            // driven by GgoDimension, never by biome modifiers.
            case ASTERIOS, NATO, BARAN, SBC_TROMMEL_ZWEI -> false;
            // fix539: floor-3 Nerius is a floor boss: summoned only.
            // fix540: floor-4 Wythege likewise.
            // fix542: floor-5 Fuscus likewise.
            case NERIUS, WYTHEGE, FUSCUS, IRRATIONAL_CUBE, AGIELA -> false;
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
            case GOSILSA -> GosilsaEntity.ID;
            case HRIMGAR -> HrimgarEntity.ID;
            case DORZEL -> DorzelEntity.ID;
            case ASTERIOS -> "asterios";
            case NATO -> "nato";
            case BARAN -> "baran";
            case SBC_TROMMEL_ZWEI -> "sbc_trommel_zwei";
            case NERIUS -> NeriusEntity.ID;
            case WYTHEGE -> WythegeEntity.ID;
            case FUSCUS -> FuscusEntity.ID;
            case IRRATIONAL_CUBE -> IrrationalCubeEntity.ID;
            case AGIELA -> EmberWyrmEntity.ID;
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

    /** 友好MOB: 所有者と同所有者の味方召喚からは無傷 (fix537:
     *  shared so dedicated entities can skip their fight-logic
     *  damage hooks for hits that are refused here anyway). */
    protected boolean isAllyImmuneTo(DamageSource source) {
        return isAlliedSummon() && source.getEntity() != null
                && (source.getEntity().getUUID().equals(allyOwner())
                        || (source.getEntity() instanceof BossEntity b
                                && b.isAlliedSummon()
                                && allyOwner() != null
                                && allyOwner().equals(b.allyOwner())));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isAllyImmuneTo(source)) {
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
        // fix538: Abyssal Horror regeneration deleted -- the
        // AbyssalHorror-01 split/escape/rebirth cycle replaces it.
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
            // fix526: Illfang is IllfangEntity (dedicated
            // GeckoLib axe/nodachi rigs + ruin sentinel guards);
            // it overrides specialAttack, so this never runs.
            case ILLFANG -> { }
            // fix534: Fatal Scythe is FatalScytheEntity
            // (dedicated GeckoLib model + countdown fight);
            // it overrides specialAttack, so this never runs.
            case FATAL_SCYTHE -> { }
            // fix523: Skull Reaper is SkullReaperEntity (dedicated
            // GeckoLib model + scythe-arc judgement); it overrides
            // specialAttack, so this case never runs.
            case SKULL_REAPER -> { }
            // fix533: Gleam Eyes is GleamEyesEntity (dedicated
            // GeckoLib model + GleamEyesFight judgement); it
            // overrides specialAttack, so this never runs.
            case GLEAM_EYES -> { }
            // fix537: Nicholas is NicholasEntity (WinterNicholas-01
            // GeckoLib model + WinterNicholasFight judgement); it
            // overrides specialAttack, so this never runs.
            case NICHOLAS -> { }
            // fix533: Kagachi is KagachiEntity (dedicated
            // GeckoLib model + KagachiFight blade judgement);
            // it overrides specialAttack, so this never runs.
            case KAGACHI -> { }
            // fix538: Abyssal Horror is AbyssalHorrorEntity
            // (AbyssalHorror-01 bite/lash/beam + split gimmick);
            // it overrides specialAttack, so this never runs.
            // The old void-sphere special is deleted.
            case ABYSSAL_HORROR -> { }
            // fix528/529: Gosilsa/Hrimgar override specialAttack.
            case GOSILSA, HRIMGAR -> { }
            // fix535: Dorzel is DorzelEntity (ChaosDrakeFight);
            // it overrides specialAttack, so this never runs.
            case DORZEL -> { }
            // fix537: Sword Golem is SwordGolemEntity (GoldenSword
            // Golem-01 GeckoLib model + GoldenSwordGolemFight);
            // it overrides specialAttack, so this never runs.
            case SWORD_GOLEM -> { }
            // fix538: Taurus kings are TaurusBossEntity and SBC
            // Trommel Zwei is SbcTrommelZweiEntity (dedicated
            // GeckoLib models + supplied fight judgement); both
            // override specialAttack, so these never run.
            case ASTERIOS, NATO, BARAN, SBC_TROMMEL_ZWEI -> { }
            // fix539: Nerius is NeriusEntity (NeriusFight); it
            // overrides specialAttack, so this never runs.
            // fix540: Wythege likewise (WythegeFight).
            // fix542: Fuscus likewise (FuscusFight).
            case NERIUS, WYTHEGE, FUSCUS, IRRATIONAL_CUBE, AGIELA -> { }
        }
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
            // fix535: 91層 Dorzel -- provisional drop (ネザライトの
            // 欠片 x2), pending a dedicated item.
            case DORZEL -> new ItemStack(
                    net.minecraft.world.item.Items.NETHERITE_SCRAP, 2);
            default -> ItemStack.EMPTY;
        };
        if (!drop.isEmpty()) {
            this.spawnAtLocation(drop);
        }
        // fix490: boss Col payout, split between contributors
        // (was 100+ credits dropped as items).
        // fix535: Dorzel (floor 91) pays on the catalog floor-
        // boss scale (100 + floor*5 + rnd(50 + floor)) --
        // provisional.
        long credits = kind == Kind.DORZEL
                ? 100 + 91 * 5 + random.nextInt(50 + 91 + looting * 20)
                : 100 + random.nextInt(100 + looting * 20);
        com.example.saomod.currency.ColManager.rewardFromCredits(
                this, source, credits, true);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }
}
