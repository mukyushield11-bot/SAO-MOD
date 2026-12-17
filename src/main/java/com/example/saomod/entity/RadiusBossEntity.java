package com.example.saomod.entity;

import com.example.saomod.ModEntities;
import com.example.saomod.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * fix520: An Incarnate of the Radius, floor-100 boss. The old
 * baked-mesh / multipart / BossEntity models were deleted and
 * replaced by the Radius-08 GeckoLib model (3,155 cubes,
 * 14 bones, 8 animations) plus its great-tree model
 * (radius_tree, 1,341 cubes, dew drop). The fight follows the
 * Radius-08 specification where it differs from the previous
 * implementation:
 *  - barrier durability 300 x players absorbs every hit
 *    (body / hair / arm parts aggregate, one count per attack
 *    per tick); breaking it deals a fixed 300 to the boss,
 *    excess damage is discarded, then a 16-tick stagger
 *    (barrier_break) before the next barrier deploys
 *  - crossing 95/70/50/20% HP on a barrier break (once each,
 *    several at once fire once) summons the great tree 7
 *    blocks behind on the same floor plane; only the tree can
 *    be attacked (600 x players); the dew falls at 10-12s and
 *    fully heals unless the tree is destroyed first
 *  - every attack is available from full HP: combo at <=10.5,
 *    otherwise branch (1/3 beyond 18, 1/6 inside), else eye
 *    laser 1/3, else gem beams; beam/laser sockets follow the
 *    new model (hair gems + crown, both eyes, laser damage
 *    once per 10 ticks per victim, 60-tick fire)
 * Movement, hover band, telegraphs and effect rendering keep
 * the previous implementation. Numbers are the specification's
 * provisional values (boss HP 3,000).
 */
public class RadiusBossEntity extends Monster implements GeoEntity {

    public static final int STATE_IDLE = 0;
    public static final int STATE_COMBO = 1;
    public static final int STATE_BEAM = 2;
    public static final int STATE_LASER = 3;
    public static final int STATE_BRANCH = 4;
    public static final int STATE_HEAL = 5;
    public static final int STATE_BARRIER_BREAK = 6;

    // Attack timelines in ticks (renderer shares these).
    public static final int COMBO_TICKS = 58;
    public static final int[] COMBO_HITS = {14, 30, 48};
    public static final int BEAM_TELEGRAPH = 16;
    public static final int BEAM_INTERVAL = 3;
    public static final int BEAM_COUNT = 5;
    public static final int BEAM_TICKS =
            BEAM_TELEGRAPH + BEAM_INTERVAL * (BEAM_COUNT - 1) + 12;
    public static final int LASER_TELEGRAPH = 20;
    public static final int LASER_SWEEP = 64;
    public static final int LASER_TICKS = LASER_TELEGRAPH + LASER_SWEEP;
    public static final int BRANCH_TELEGRAPH = 26;
    public static final int BRANCH_COUNT = 9;
    public static final int BRANCH_INTERVAL = 4;
    public static final int BRANCH_TICKS =
            BRANCH_TELEGRAPH + BRANCH_INTERVAL * (BRANCH_COUNT - 1) + 16;
    public static final int HEAL_TICKS = 240; // 12s drop fall
    /** Dew leaves the branch at 10s, falls for 2s (Radius-08). */
    public static final int DEW_RELEASE_TICKS = 200;
    public static final int BARRIER_BREAK_TICKS = 16;
    /** Barrier durability / break damage / tree HP per player. */
    public static final int BARRIER_PER_PLAYER = 300;
    public static final float BARRIER_BREAK_DAMAGE = 300.0F;
    public static final int TREE_PER_PLAYER = 600;

    /** Remaining-HP fractions that trigger the great-tree heal. */
    private static final float[] HEAL_THRESHOLDS = {0.95F, 0.70F, 0.50F, 0.20F};
    /** Gem sockets in model-local space (+Z front, +X viewer
     *  right), from the Radius-08 baked sockets minus the 0.6
     *  hover offset (entity origin sits 0.6 above the floor):
     *  hair left/right high, hair left/right low, crown. */
    public static final Vec3[] ORBS = {
            new Vec3(-5.32, 10.15, -0.51), new Vec3(5.32, 9.97, -0.50),
            new Vec3(-4.93, 8.56, 1.39), new Vec3(4.93, 8.51, 1.37),
            new Vec3(0.0, 14.02, 0.72)};
    /** Both eyes (laser emitters), same convention. */
    public static final Vec3[] EYES = {
            new Vec3(-0.27, 12.40, 2.08), new Vec3(0.27, 12.40, 2.08)};

    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(RadiusBossEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> DATA_STATE_START =
            SynchedEntityData.defineId(RadiusBossEntity.class,
                    EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Vector3f> DATA_AIM =
            SynchedEntityData.defineId(RadiusBossEntity.class,
                    EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> DATA_BEAM_INDEX =
            SynchedEntityData.defineId(RadiusBossEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> DATA_BARRIER_START =
            SynchedEntityData.defineId(RadiusBossEntity.class,
                    EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DATA_THRESHOLDS =
            SynchedEntityData.defineId(RadiusBossEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_BARRIER =
            SynchedEntityData.defineId(RadiusBossEntity.class,
                    EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_BARRIER_MAX =
            SynchedEntityData.defineId(RadiusBossEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> DATA_BARRIER_HIT =
            SynchedEntityData.defineId(RadiusBossEntity.class,
                    EntityDataSerializers.LONG);

    private int stateTicks;
    private int attackCooldown = 60;
    private int thresholdsUsed;
    /** Direct-entity ids already counted against the barrier
     *  this tick (one count per attack across all parts). */
    private final java.util.Set<Integer> barrierHitSources =
            new java.util.HashSet<>();
    /** Per-victim laser damage cooldown (10 ticks, Radius-08). */
    private final java.util.Map<java.util.UUID, Long> laserNextHit =
            new java.util.HashMap<>();
    private final int[] partIds =
            new int[RadiusPartEntity.PART_COUNT];
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private int treeId = -1;
    private Vec3 beamEnd = Vec3.ZERO;
    private Vec3 laserPoint = Vec3.ZERO;
    private Vec3 branchCenter = Vec3.ZERO;
    private final List<BlockPos> tempFires = new ArrayList<>();
    private final List<Long> tempFireExpiry = new ArrayList<>();

    public RadiusBossEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        java.util.Arrays.fill(partIds, -1);
        this.setPersistenceRequired();
        this.setNoGravity(true);
        this.xpReward = 2000;
    }

    public static AttributeSupplier.Builder attributes() {
        // Placeholder numbers (6-player final boss; KitMobs Radius
        // is HP4100/ATK43 for reference).
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 3000.0)
                .add(Attributes.ATTACK_DAMAGE, 40.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.35)
                .add(Attributes.FOLLOW_RANGE, 96.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this, Player.class, 10, true, false,
                target -> target instanceof Player p
                        && !p.isCreative() && !p.isSpectator()));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_STATE, STATE_IDLE);
        entityData.define(DATA_STATE_START, 0L);
        entityData.define(DATA_AIM, new Vector3f());
        entityData.define(DATA_BEAM_INDEX, -1);
        entityData.define(DATA_BARRIER_START, -1L);
        entityData.define(DATA_THRESHOLDS, 0);
        entityData.define(DATA_BARRIER, 0.0F);
        entityData.define(DATA_BARRIER_MAX, 0);
        entityData.define(DATA_BARRIER_HIT, -1L);
    }

    public int getState() {
        return entityData.get(DATA_STATE);
    }

    /** Ticks since the current state started (client animation). */
    public float stateAge(float partialTick) {
        return level().getGameTime() - entityData.get(DATA_STATE_START)
                + partialTick;
    }

    public Vec3 getAim() {
        Vector3f v = entityData.get(DATA_AIM);
        return new Vec3(v.x, v.y, v.z);
    }

    public int getBeamIndex() {
        return entityData.get(DATA_BEAM_INDEX);
    }

    /** Barrier visual age in ticks, or -1 when inactive. */
    public float barrierAge(float partialTick) {
        long start = entityData.get(DATA_BARRIER_START);
        if (start < 0) {
            return -1.0F;
        }
        return level().getGameTime() - start + partialTick;
    }

    public int getThresholdsUsed() {
        return entityData.get(DATA_THRESHOLDS);
    }

    /** Remaining barrier durability (0 while broken / healing). */
    public float getBarrier() {
        return entityData.get(DATA_BARRIER);
    }

    public int getBarrierMax() {
        return entityData.get(DATA_BARRIER_MAX);
    }

    /** Ticks since the barrier last absorbed a hit, or -1. */
    public float barrierHitAge(float partialTick) {
        long hit = entityData.get(DATA_BARRIER_HIT);
        if (hit < 0) {
            return -1.0F;
        }
        return level().getGameTime() - hit + partialTick;
    }

    private static RawAnimation anim(String name, boolean loop) {
        RawAnimation raw = RawAnimation.begin();
        return loop ? raw.thenLoop("animation.radius." + name)
                : raw.thenPlay("animation.radius." + name);
    }

    private static final RawAnimation ANIM_IDLE = anim("idle", true);
    private static final RawAnimation ANIM_WALK = anim("walk", true);
    private static final RawAnimation ANIM_COMBO = anim("combo", false);
    private static final RawAnimation ANIM_BEAM = anim("beam", false);
    private static final RawAnimation ANIM_LASER = anim("laser", false);
    private static final RawAnimation ANIM_BRANCH = anim("branch", false);
    private static final RawAnimation ANIM_HEAL = anim("heal", false);
    private static final RawAnimation ANIM_BARRIER_BREAK =
            anim("barrier_break", false);

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
        // Transition 0: animation timing must match the synced
        // judgement timeline (combo hits at 14/30/48, ...).
        controllers.add(new AnimationController<RadiusBossEntity>(
                this, "motion", 0, state -> {
                    RawAnimation next = switch (getState()) {
                        case STATE_COMBO -> ANIM_COMBO;
                        case STATE_BEAM -> ANIM_BEAM;
                        case STATE_LASER -> ANIM_LASER;
                        case STATE_BRANCH -> ANIM_BRANCH;
                        case STATE_HEAL -> ANIM_HEAL;
                        case STATE_BARRIER_BREAK -> ANIM_BARRIER_BREAK;
                        default -> {
                            Vec3 vel = getDeltaMovement();
                            yield vel.x * vel.x + vel.z * vel.z > 0.0016
                                    ? ANIM_WALK : ANIM_IDLE;
                        }
                    };
                    state.setAndContinue(next);
                    return PlayState.CONTINUE;
                }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    public boolean isSecondHalf() {
        return getHealth() <= getMaxHealth() * 0.5F;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("RadiusThresholds", thresholdsUsed);
        tag.putFloat("RadiusBarrier", getBarrier());
        tag.putInt("RadiusBarrierMax", getBarrierMax());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        thresholdsUsed = tag.getInt("RadiusThresholds");
        entityData.set(DATA_THRESHOLDS, thresholdsUsed);
        entityData.set(DATA_BARRIER, tag.getFloat("RadiusBarrier"));
        entityData.set(DATA_BARRIER_MAX, tag.getInt("RadiusBarrierMax"));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || amount <= 0 || !isAlive()) {
            return super.hurt(source, amount);
        }
        if (source.is(net.minecraft.tags.DamageTypeTags
                .BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        int state = getState();
        if (state == STATE_HEAL || state == STATE_BARRIER_BREAK) {
            // Healing: only the great tree can be attacked.
            // Barrier-break stagger: no damage window (Radius-08).
            if (level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.END_ROD,
                        getX(), getY() + 4.5, getZ(), 6,
                        2.5, 3.0, 2.5, 0.02);
            }
            return false;
        }
        Entity attacker = source.getEntity();
        Entity direct = source.getDirectEntity();
        if (attacker == null || attacker == this
                || attacker instanceof RadiusGreatTreeEntity
                || attacker instanceof RadiusBranchEntity) {
            // Only real attacks feed the barrier; the boss's own
            // skills and environmental damage never break it.
            return false;
        }
        if (getBarrierMax() <= 0) {
            deployBarrier((ServerLevel) level());
        }
        // One count per attack per tick across body/hair/arms.
        if (direct != null && !barrierHitSources.add(direct.getId())) {
            return false;
        }
        float remaining = getBarrier() - amount;
        entityData.set(DATA_BARRIER_HIT, level().getGameTime());
        playSound(SoundEvents.SHIELD_BLOCK, 0.9F, 0.9F);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.CRIT,
                    getX(), getY() + 4.5, getZ(), 10,
                    3.0, 3.5, 3.0, 0.15);
        }
        if (remaining > 0) {
            entityData.set(DATA_BARRIER, remaining);
            return true;
        }
        // Barrier broken: fixed damage, excess discarded.
        entityData.set(DATA_BARRIER, 0.0F);
        float before = getHealth();
        float after = before - BARRIER_BREAK_DAMAGE;
        playSound(SoundEvents.GLASS_BREAK, 1.6F, 0.6F);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.CRIT,
                    getX(), getY() + 4.5, getZ(), 48,
                    3.5, 4.0, 3.5, 0.2);
        }
        if (after <= 0) {
            setHealth(0.0F);
            die(source);
            return true;
        }
        setHealth(after);
        int crossed = 0;
        for (int i = 0; i < HEAL_THRESHOLDS.length; i++) {
            float border = getMaxHealth() * HEAL_THRESHOLDS[i];
            if ((thresholdsUsed & (1 << i)) == 0
                    && before > border && after <= border) {
                crossed |= 1 << i;
            }
        }
        if (crossed != 0 && level() instanceof ServerLevel server) {
            thresholdsUsed |= crossed;
            entityData.set(DATA_THRESHOLDS, thresholdsUsed);
            startHeal(server);
        } else {
            setState(STATE_BARRIER_BREAK);
            entityData.set(DATA_BEAM_INDEX, -1);
        }
        return true;
    }

    /** Deploy a fresh barrier sized by nearby player count. */
    private void deployBarrier(ServerLevel server) {
        int players = Math.max(1, server.getEntitiesOfClass(
                Player.class, getBoundingBox().inflate(64.0),
                pl -> pl.isAlive() && !pl.isSpectator()).size());
        int max = BARRIER_PER_PLAYER * players;
        entityData.set(DATA_BARRIER_MAX, max);
        entityData.set(DATA_BARRIER, (float) max);
        entityData.set(DATA_BARRIER_START, level().getGameTime());
    }

    @Override
    public void knockback(double strength, double x, double z) {
        // Final boss: never pushed (knockback resistance is also 1.0).
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {
        // Players are pushed out in tick() instead; the 6-wide body
        // must not shove through walls via vanilla entity pushing.
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        ServerLevel server = (ServerLevel) level();
        barrierHitSources.clear();
        if (getBarrierMax() <= 0 && getState() != STATE_HEAL) {
            deployBarrier(server);
        }
        maintainParts();
        if (attackCooldown > 0) {
            attackCooldown--;
        }
        expireTempFires(server);
        pushPlayersOut();

        int state = getState();
        switch (state) {
            case STATE_COMBO -> tickCombo(server);
            case STATE_BEAM -> tickBeam(server);
            case STATE_LASER -> tickLaser(server);
            case STATE_BRANCH -> tickBranch(server);
            case STATE_HEAL -> tickHeal(server);
            case STATE_BARRIER_BREAK -> tickBarrierBreak(server);
            default -> tickIdle(server);
        }
        if (state != STATE_IDLE) {
            stateTicks++;
        }
    }

    private void setState(int state) {
        entityData.set(DATA_STATE, state);
        entityData.set(DATA_STATE_START, level().getGameTime());
        stateTicks = 0;
    }

    private void endState(int cooldown) {
        setState(STATE_IDLE);
        attackCooldown = cooldown;
        entityData.set(DATA_BEAM_INDEX, -1);
    }

    // ---- barrier-break stagger (16 ticks, then redeploy) ----
    private void tickBarrierBreak(ServerLevel server) {
        setDeltaMovement(getDeltaMovement().scale(0.87));
        if (stateTicks >= BARRIER_BREAK_TICKS) {
            deployBarrier(server);
            endState(0);
        }
    }

    /** Hair/arm part hitboxes follow the boss (invisible). */
    private void maintainParts() {
        if (tickCount % 10 != 1 || !isAlive()) {
            return;
        }
        for (int part = 0; part < RadiusPartEntity.PART_COUNT; part++) {
            Entity existing = partIds[part] >= 0
                    ? level().getEntity(partIds[part]) : null;
            if (existing instanceof RadiusPartEntity partEntity
                    && partEntity.getOwnerId() == getId()
                    && partEntity.getPart() == part) {
                continue;
            }
            RadiusPartEntity partEntity = new RadiusPartEntity(
                    ModEntities.RADIUS_PART.get(), level());
            partEntity.setup(part, getId());
            partEntity.setPos(getX(), getY(), getZ());
            partEntity.setYRot(getYRot());
            if (level().addFreshEntity(partEntity)) {
                partIds[part] = partEntity.getId();
            }
        }
    }

    // ---- idle: hover movement + attack choice ----
    private void tickIdle(ServerLevel server) {
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            setDeltaMovement(getDeltaMovement().scale(0.8));
            return;
        }
        faceToward(target.position());
        double dist = distanceTo(target);
        // Hover band: keep 10-16 blocks, robe hem ~0.6 above the
        // target's ground level, inertial steering.
        Vec3 to = target.position().subtract(position());
        Vec3 horiz = new Vec3(to.x, 0, to.z);
        double hDist = horiz.length();
        Vec3 desired = Vec3.ZERO;
        if (hDist > 16.0) {
            desired = horiz.normalize().scale(0.42);
        } else if (hDist < 9.0) {
            desired = horiz.normalize().scale(-0.30);
        } else {
            // Slow strafe around the target.
            Vec3 side = new Vec3(-horiz.z, 0, horiz.x).normalize();
            double dir = ((tickCount / 160) % 2 == 0) ? 1.0 : -1.0;
            desired = side.scale(0.16 * dir);
        }
        double hoverY = target.getY() + 0.6
                + Math.sin(tickCount * 0.05) * 0.15;
        desired = new Vec3(desired.x,
                clamp((hoverY - getY()) * 0.08, -0.25, 0.25), desired.z);
        Vec3 vel = getDeltaMovement();
        setDeltaMovement(vel.add(desired.subtract(vel).scale(0.06)));

        if (attackCooldown > 0) {
            return;
        }
        // Radius-08: every attack from full HP. Branch is drawn
        // first (1/3 beyond 18, 1/6 inside), then laser 1/3.
        if (dist <= 10.5) {
            setState(STATE_COMBO);
            playSound(SoundEvents.ENDER_DRAGON_GROWL, 1.0F, 1.3F);
        } else if (random.nextInt(dist > 18.0 ? 3 : 6) == 0) {
            branchCenter = target.position();
            setAim(branchCenter);
            setState(STATE_BRANCH);
        } else if (random.nextInt(3) == 0) {
            laserPoint = groundPoint(server, target.position());
            setAim(laserPoint);
            setState(STATE_LASER);
            playSound(SoundEvents.BEACON_ACTIVATE, 1.0F, 1.6F);
        } else {
            entityData.set(DATA_BEAM_INDEX, -1);
            setAim(target.getEyePosition());
            setState(STATE_BEAM);
            playSound(SoundEvents.BEACON_ACTIVATE, 1.0F, 1.2F);
        }
    }

    // ---- dual-sword combo ----
    private void tickCombo(ServerLevel server) {
        LivingEntity target = getTarget();
        if (target != null && stateTicks < COMBO_HITS[0]) {
            faceToward(target.position());
        }
        setDeltaMovement(getDeltaMovement().scale(0.85));
        for (int i = 0; i < COMBO_HITS.length; i++) {
            if (stateTicks == COMBO_HITS[i]) {
                boolean cross = i == 2;
                fanDamage(server, cross ? 9.5 : 8.5, cross ? 75.0 : 60.0,
                        cross ? 44.0F : 28.0F);
                playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F,
                        cross ? 0.7F : 0.9F);
                Vec3 front = position().add(lookVec().scale(5.0));
                server.sendParticles(ParticleTypes.SWEEP_ATTACK,
                        front.x, getY() + 3.5, front.z, cross ? 3 : 1,
                        1.5, 1.0, 1.5, 0.0);
            }
        }
        if (stateTicks >= COMBO_TICKS) {
            endState(30);
        }
    }

    private void fanDamage(ServerLevel server, double range,
                           double halfAngleDeg, float damage) {
        Vec3 look = lookVec();
        for (Player player : server.getEntitiesOfClass(Player.class,
                getBoundingBox().inflate(range + 4.0),
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
            Vec3 to = player.position().add(0, 1, 0)
                    .subtract(position().add(0, 3.5, 0));
            if (to.length() > range + 3.0) {
                continue;
            }
            Vec3 flat = new Vec3(to.x, 0, to.z);
            if (flat.lengthSqr() < 0.01) {
                continue;
            }
            double dot = flat.normalize().dot(look);
            if (dot < Math.cos(Math.toRadians(halfAngleDeg))) {
                continue;
            }
            if (player.hurt(damageSources().mobAttack(this), damage)) {
                Vec3 push = flat.normalize().scale(1.1).add(0, 0.35, 0);
                player.setDeltaMovement(player.getDeltaMovement().add(push));
                player.hurtMarked = true;
            }
        }
    }

    // ---- orb beams ----
    private void tickBeam(ServerLevel server) {
        LivingEntity target = getTarget();
        setDeltaMovement(getDeltaMovement().scale(0.88));
        if (target != null) {
            faceToward(target.position());
            if (stateTicks < BEAM_TELEGRAPH) {
                // Telegraph lines track the target until firing starts.
                setAim(target.getEyePosition());
            }
        }
        for (int i = 0; i < BEAM_COUNT; i++) {
            if (stateTicks == BEAM_TELEGRAPH + i * BEAM_INTERVAL
                    && target != null) {
                Vec3 from = localToWorld(ORBS[i]);
                Vec3 aim = target.position().add(0, 1.0, 0)
                        .add(target.getDeltaMovement().scale(2.0));
                beamEnd = clipBeam(server, from, aim, 40.0);
                setAim(beamEnd);
                entityData.set(DATA_BEAM_INDEX, i);
                segmentDamage(server, from, beamEnd, 1.3,
                        isSecondHalf() ? 30.0F : 24.0F, false);
                playSound(SoundEvents.BEACON_DEACTIVATE, 1.2F, 1.8F);
                server.sendParticles(ParticleTypes.END_ROD,
                        beamEnd.x, beamEnd.y, beamEnd.z, 18,
                        0.4, 0.4, 0.4, 0.08);
            }
        }
        if (stateTicks >= BEAM_TICKS) {
            endState(50);
        }
    }

    // ---- eye laser (second half) ----
    private void tickLaser(ServerLevel server) {
        LivingEntity target = getTarget();
        setDeltaMovement(getDeltaMovement().scale(0.9));
        if (target != null && stateTicks < LASER_TELEGRAPH) {
            faceToward(target.position());
            laserPoint = groundPoint(server, target.position());
            setAim(laserPoint);
        }
        if (stateTicks >= LASER_TELEGRAPH && target != null) {
            // The point chases the target's ground position with lag,
            // so it can be outrun but punishes standing still.
            Vec3 want = groundPoint(server, target.position());
            laserPoint = laserPoint.add(
                    want.subtract(laserPoint).scale(0.055));
            laserPoint = groundPoint(server, laserPoint);
            setAim(laserPoint);
            faceToward(laserPoint);
            for (Vec3 eyeLocal : EYES) {
                segmentDamage(server, localToWorld(eyeLocal),
                        laserPoint, 1.7, 16.0F, true);
            }
            placeTempFire(server, BlockPos.containing(
                        laserPoint.add(0, -0.25, 0)));
            if (stateTicks % 2 == 0) {
                server.sendParticles(ParticleTypes.FLAME,
                        laserPoint.x, laserPoint.y + 0.3, laserPoint.z,
                        6, 0.5, 0.2, 0.5, 0.03);
            }
            if (stateTicks % 10 == 0) {
                playSound(SoundEvents.BLAZE_SHOOT, 0.8F, 0.6F);
            }
        }
        if (stateTicks >= LASER_TICKS) {
            endState(60);
        }
    }

    /**
     * Temporary fire: only where the floor is flammable, capped,
     * removed after 3s. Soul fire is used because vanilla fire
     * spreads and destroys blocks even at max age; soul fire has
     * no spread/burn-out logic at all, so the演出火 can never
     * damage the arena. Non-flammable floors get flame particles
     * only (handled by the caller).
     */
    private void placeTempFire(ServerLevel server, BlockPos ground) {
        BlockPos above = ground.above();
        BlockState floor = server.getBlockState(ground);
        if (!floor.isFlammable(server, ground,
                net.minecraft.core.Direction.UP)) {
            return;
        }
        if (!server.getBlockState(above).isAir()
                || tempFires.size() >= 40 || tempFires.contains(above)) {
            return;
        }
        server.setBlock(above, Blocks.SOUL_FIRE.defaultBlockState(), 3);
        tempFires.add(above);
        tempFireExpiry.add(level().getGameTime() + 60);
    }

    private void expireTempFires(ServerLevel server) {
        long now = level().getGameTime();
        for (int i = tempFires.size() - 1; i >= 0; i--) {
            if (now >= tempFireExpiry.get(i)) {
                BlockPos pos = tempFires.remove(i);
                tempFireExpiry.remove(i);
                if (server.getBlockState(pos).is(Blocks.SOUL_FIRE)) {
                    server.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
    }

    // ---- weapon stab -> branches (second half) ----
    private void tickBranch(ServerLevel server) {
        setDeltaMovement(getDeltaMovement().scale(0.88));
        if (stateTicks < BRANCH_TELEGRAPH) {
            faceToward(branchCenter);
            if (stateTicks % 4 == 0) {
                for (Vec3 p : branchPositions()) {
                    server.sendParticles(ParticleTypes.CRIMSON_SPORE,
                            p.x, p.y + 0.2, p.z, 3, 0.7, 0.05, 0.7, 0.0);
                }
            }
        }
        List<Vec3> positions = branchPositions();
        for (int i = 0; i < BRANCH_COUNT; i++) {
            if (stateTicks == BRANCH_TELEGRAPH + i * BRANCH_INTERVAL) {
                Vec3 p = positions.get(i);
                RadiusBranchEntity branch = ModEntities.RADIUS_BRANCH.get()
                        .create(server);
                if (branch != null) {
                    branch.moveTo(p.x, p.y, p.z,
                            random.nextFloat() * 360.0F, 0.0F);
                    server.addFreshEntity(branch);
                }
                for (Player player : server.getEntitiesOfClass(
                        Player.class, new AABB(p, p).inflate(1.7, 4.0, 1.7),
                        pl -> pl.isAlive() && !pl.isCreative()
                                && !pl.isSpectator())) {
                    if (player.hurt(damageSources().mobAttack(this),
                            26.0F)) {
                        player.setDeltaMovement(player.getDeltaMovement()
                                .add(0, 0.85, 0));
                        player.hurtMarked = true;
                    }
                }
                playSound(SoundEvents.ROOTED_DIRT_BREAK, 1.2F, 0.6F);
                server.sendParticles(ParticleTypes.CRIMSON_SPORE,
                        p.x, p.y + 1.0, p.z, 16, 0.6, 1.2, 0.6, 0.05);
            }
        }
        if (stateTicks >= BRANCH_TICKS) {
            endState(60);
        }
    }

    /** Centre + ring of 8, deterministic from the synced centre
     *  (the renderer recomputes the telegraph circles from AIM). */
    public static List<Vec3> branchPositions(Vec3 center) {
        List<Vec3> out = new ArrayList<>();
        out.add(center);
        for (int i = 0; i < BRANCH_COUNT - 1; i++) {
            double ang = i * Math.PI * 2.0 / (BRANCH_COUNT - 1);
            double r = 4.2;
            out.add(new Vec3(center.x + Math.cos(ang) * r,
                    center.y, center.z + Math.sin(ang) * r));
        }
        return out;
    }

    private List<Vec3> branchPositions() {
        return branchPositions(branchCenter);
    }

    // ---- great-tree heal ----
    private void startHeal(ServerLevel server) {
        setState(STATE_HEAL);
        setDeltaMovement(Vec3.ZERO);
        // Radius-08: 7 blocks directly behind, on the boss's
        // floor plane (entity origin is 0.6 above it) even if
        // the ground there is stepped; boss and tree stay fixed
        // with the same facing for the whole heal.
        Vec3 behind = position().subtract(lookVec().scale(7.0));
        Vec3 treePos = new Vec3(behind.x, getY() - 0.6, behind.z);
        int players = Math.max(1, server.getEntitiesOfClass(Player.class,
                getBoundingBox().inflate(64.0),
                p -> p.isAlive() && !p.isSpectator()).size());
        RadiusGreatTreeEntity tree = ModEntities.RADIUS_GREAT_TREE.get()
                .create(server);
        if (tree != null) {
            tree.moveTo(treePos.x, treePos.y, treePos.z, getYRot(), 0.0F);
            tree.setOwnerId(getId());
            double hp = (double) TREE_PER_PLAYER * players;
            tree.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
            tree.setHealth((float) hp);
            server.addFreshEntity(tree);
            treeId = tree.getId();
        }
        playSound(SoundEvents.BEACON_ACTIVATE, 1.6F, 0.8F);
        server.sendParticles(ParticleTypes.END_ROD,
                treePos.x, treePos.y + 13.0, treePos.z, 80,
                2.0, 6.0, 2.0, 0.05);
    }

    private void tickHeal(ServerLevel server) {
        // Invulnerable + attack-stopped + immobile (hurt() enforces
        // the invulnerability); the tree is the only target.
        setDeltaMovement(Vec3.ZERO);
        Entity tree = treeId >= 0 ? server.getEntity(treeId) : null;
        if (tree == null || !tree.isAlive()) {
            // Tree destroyed (or lost): heal prevented, the next
            // barrier deploys immediately (Radius-08).
            treeId = -1;
            deployBarrier(server);
            endState(0);
            playSound(SoundEvents.ENDER_DRAGON_GROWL, 1.2F, 0.9F);
            return;
        }
        if (stateTicks == DEW_RELEASE_TICKS) {
            // The dew leaves the branch and falls to the crown.
            playSound(SoundEvents.BEACON_ACTIVATE, 1.2F, 1.8F);
            Vec3 bud = tree.position()
                    .add(lookVec().scale(7.95)).add(0, 20.56, 0);
            server.sendParticles(ParticleTypes.GLOW,
                    bud.x, bud.y, bud.z, 30, 0.4, 0.4, 0.4, 0.02);
        }
        if (stateTicks % 10 == 0) {
            Vec3 top = tree.position().add(0, 20.5, 0);
            server.sendParticles(ParticleTypes.GLOW,
                    top.x, top.y, top.z, 4, 1.5, 0.5, 1.5, 0.01);
        }
        if (stateTicks >= HEAL_TICKS) {
            // The drop reached the boss: full heal.
            setHealth(getMaxHealth());
            tree.discard();
            treeId = -1;
            deployBarrier(server);
            endState(0);
            playSound(SoundEvents.BEACON_POWER_SELECT, 1.6F, 1.0F);
            server.sendParticles(ParticleTypes.END_ROD,
                    getX(), getY() + 5.0, getZ(), 120,
                    3.0, 4.0, 3.0, 0.06);
        }
    }

    // ---- helpers ----
    private void setAim(Vec3 aim) {
        entityData.set(DATA_AIM,
                new Vector3f((float) aim.x, (float) aim.y, (float) aim.z));
    }

    public Vec3 lookVec() {
        double yaw = Math.toRadians(getYRot());
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    /** Model-local (+Z front) to world, using the body yaw. */
    public Vec3 localToWorld(Vec3 local) {
        double yaw = Math.toRadians(getYRot());
        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);
        return position().add(
                local.x * cos - local.z * sin,
                local.y,
                local.x * sin + local.z * cos);
    }

    private void faceToward(Vec3 point) {
        double dx = point.x - getX();
        double dz = point.z - getZ();
        if (dx * dx + dz * dz < 0.01) {
            return;
        }
        float want = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float diff = net.minecraft.util.Mth.wrapDegrees(want - getYRot());
        float turn = clamp(diff, -4.5F, 4.5F);
        setYRot(getYRot() + turn);
        yBodyRot = getYRot();
        yHeadRot = getYRot();
    }

    private Vec3 groundPoint(ServerLevel server, Vec3 point) {
        BlockHitResult hit = server.clip(new ClipContext(
                point.add(0, 24.0, 0), point.add(0, -24.0, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit.getType() == HitResult.Type.BLOCK) {
            return hit.getLocation();
        }
        return point;
    }

    private Vec3 clipBeam(ServerLevel server, Vec3 from, Vec3 aim,
                          double maxRange) {
        Vec3 dir = aim.subtract(from);
        double len = Math.min(dir.length(), maxRange);
        Vec3 end = from.add(dir.normalize().scale(len));
        BlockHitResult hit = server.clip(new ClipContext(from, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit.getType() == HitResult.Type.BLOCK) {
            return hit.getLocation();
        }
        // Extend past the aim point to full range when unobstructed.
        Vec3 far = from.add(dir.normalize().scale(maxRange));
        BlockHitResult farHit = server.clip(new ClipContext(from, far,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return farHit.getType() == HitResult.Type.BLOCK
                ? farHit.getLocation() : far;
    }

    private void segmentDamage(ServerLevel server, Vec3 from, Vec3 to,
                               double radius, float damage, boolean ignite) {
        Vec3 seg = to.subtract(from);
        double len2 = seg.lengthSqr();
        AABB box = new AABB(from, to).inflate(radius + 1.0);
        for (Player player : server.getEntitiesOfClass(Player.class, box,
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
            Vec3 center = player.position().add(0, 0.9, 0);
            double t = len2 < 0.001 ? 0.0
                    : clamp(center.subtract(from).dot(seg) / len2, 0.0, 1.0);
            Vec3 closest = from.add(seg.scale(t));
            if (center.distanceTo(closest) <= radius + 0.4) {
                if (ignite) {
                    // Eye laser: one damage tick per victim per
                    // 10 ticks, shared by both eyes (Radius-08).
                    long now = level().getGameTime();
                    if (laserNextHit.getOrDefault(player.getUUID(), 0L)
                            > now) {
                        continue;
                    }
                    laserNextHit.put(player.getUUID(), now + 10);
                }
                if (player.hurt(damageSources().mobAttack(this), damage)
                        && ignite) {
                    player.setSecondsOnFire(3); // 60 ticks
                }
            }
        }
    }

    private void pushPlayersOut() {
        for (Player player : level().getEntitiesOfClass(Player.class,
                getBoundingBox().inflate(1.0),
                p -> p.isAlive() && !p.isSpectator())) {
            double dx = player.getX() - getX();
            double dz = player.getZ() - getZ();
            double d2 = dx * dx + dz * dz;
            if (d2 < 3.4 * 3.4 && d2 > 0.001
                    && player.getY() < getY() + 8.0) {
                double d = Math.sqrt(d2);
                player.setDeltaMovement(player.getDeltaMovement()
                        .add(dx / d * 0.35, 0.05, dz / d * 0.35));
                player.hurtMarked = true;
            }
        }
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting,
                                       boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        // Reward is undecided (spec); fix490: the test-build
        // 512 credits now pay as Col split between contributors.
        com.example.saomod.currency.ColManager.rewardFromCredits(
                this, source, 512, true);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && level() instanceof ServerLevel server) {
            for (int id : partIds) {
                Entity part = id >= 0 ? server.getEntity(id) : null;
                if (part instanceof RadiusPartEntity) {
                    part.discard();
                }
            }
            Entity tree = treeId >= 0 ? server.getEntity(treeId) : null;
            if (tree != null) {
                tree.discard();
            }
            // Clean up temporary fire immediately.
            for (BlockPos pos : tempFires) {
                if (server.getBlockState(pos).is(Blocks.SOUL_FIRE)) {
                    server.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
            tempFires.clear();
            tempFireExpiry.clear();
        }
        super.remove(reason);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        return false;
    }
}
