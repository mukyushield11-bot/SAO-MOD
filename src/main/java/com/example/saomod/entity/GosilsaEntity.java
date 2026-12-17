package com.example.saomod.entity;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * fix528: Gosilsa the Bull-Headed Tormentor, floor-71 boss
 * (original, non-canon; replace if a canon boss is specified).
 * Reuses the former floor-2 "Baran" voxel art unchanged,
 * converted to a GeckoLib model (greedy-merged palette cubes,
 * boss-floor2/tools/voxel_to_geckolib.py). Not floor 2, not the
 * Baran name.
 *
 * <p>Fight (server side, 20 Hz, all numbers PROVISIONAL):
 * <ul>
 * <li>Horn Charge: 0.8 s windup (head down, hoof scrape, snort)
 *     then a straight dash up to ~13 blocks; hits once per
 *     player (1.0x attack, strong knockback). Hitting a wall
 *     stuns him 1.5 s (head takes x2.0 while stunned).</li>
 * <li>Cleaver sweep: front 180 degree arc, radius 5.8 (0.85x
 *     attack). Rage: two sweeps (0.7x each).</li>
 * <li>Banner Stomp: both fists slam, a ground ring expands to
 *     radius 7 over 0.6 s (0.65x attack + Slowness II 3 s; jump
 *     to avoid), then Resistance I on himself for 8 s.</li>
 * <li>Rage below 50% HP: roar, cooldowns x0.75, faster walk and
 *     charge, double cleaver.</li>
 * </ul>
 * Attack = ATTACK_DAMAGE attribute (base 30, so Aincrad's floor
 * minimum 8+0.28*floor does not change it at floor 71).
 *
 * <p>Part judgement: hit-position zones on the single body
 * hitbox (not per-bone hitboxes following the animation): the
 * melee look ray / projectile path is clipped against the box,
 * and the impact height + lateral offset (in the boss's yaw
 * frame) picks horns x0.5 (top outer corners), head x1.5
 * (x2.0 stunned), chest x0.7 (front, armoured), else x1.0.
 */
public class GosilsaEntity extends BossEntity implements GeoEntity {

    public static final String ID = "gosilsa_bull_headed_tormentor";

    public enum Move {
        IDLE(60, true), WALK(32, true), CHARGE_WINDUP(16, false),
        CHARGE(24, true), STUN(30, false), CLEAVER(34, false),
        CLEAVER_DOUBLE(46, false), STOMP(40, false), ROAR(32, false),
        HURT(12, false), DEATH(50, false);

        public final int length;
        public final boolean loop;

        Move(int length, boolean loop) {
            this.length = length;
            this.loop = loop;
        }

        boolean neutral() {
            return this == IDLE || this == WALK;
        }

        String clip() {
            return "animation.gosilsa." + name().toLowerCase(Locale.ROOT);
        }
    }

    /** Hit zones and their damage multipliers (provisional). */
    public enum Zone {
        HORN(0.5F), HEAD(1.5F), CHEST(0.7F), BODY(1.0F);

        final float multiplier;

        Zone(float multiplier) {
            this.multiplier = multiplier;
        }
    }

    // ---- provisional numbers ------------------------------------
    static final double BASE_HP = 3000.0;
    static final double BASE_ATTACK = 30.0;
    static final float CHARGE_MULT = 1.0F;
    static final float CLEAVER_MULT = 0.85F;
    static final float CLEAVER_DOUBLE_MULT = 0.7F;
    static final float STOMP_MULT = 0.65F;
    static final float HEAD_STUN_MULT = 2.0F;
    static final int CHARGE_CD = 200;
    static final int CLEAVER_CD = 120;
    static final int STOMP_CD = 320;
    static final double WALK_SPEED = 0.11;
    static final double CHARGE_SPEED = 0.55;
    static final double CLEAVER_RANGE = 5.8;
    static final double STOMP_RADIUS = 7.0;

    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(GosilsaEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(GosilsaEntity.class,
                    EntityDataSerializers.INT);

    private static final RawAnimation[] ANIMS = buildAnims();

    private static RawAnimation[] buildAnims() {
        RawAnimation[] out = new RawAnimation[Move.values().length];
        for (Move m : Move.values()) {
            out[m.ordinal()] = m == Move.DEATH
                    ? RawAnimation.begin().thenPlayAndHold(m.clip())
                    : m.loop ? RawAnimation.begin().thenLoop(m.clip())
                    : RawAnimation.begin().thenPlay(m.clip());
        }
        return out;
    }

    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private final Set<UUID> alreadyHit = new HashSet<>();
    private Move move = Move.IDLE;
    private int age;
    private int seq;
    private int recovery;
    private int chargeCd = 60;
    private int cleaverCd;
    private int stompCd = 120;
    private int pattern;
    private int hurtAnimCd;
    private boolean rage;
    private Vec3 chargeDir = Vec3.ZERO;
    private double chargeTravel;

    public GosilsaEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level, Kind.GOSILSA);
        this.xpReward = 900;
        this.setMaxUpStep(1.0F);
    }

    public static AttributeSupplier.Builder gosilsaAttributes() {
        return BossEntity.attributes(BASE_HP, BASE_ATTACK, 0.28)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_MOVE, Move.IDLE.ordinal());
        entityData.define(DATA_SEQ, 0);
    }

    public int getMoveOrdinal() {
        return entityData.get(DATA_MOVE);
    }

    public int getSeq() {
        return entityData.get(DATA_SEQ);
    }

    // ---- animation ----------------------------------------------

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
        // Two controllers alternate by sequence parity so a
        // repeated clip (cleaver twice) restarts (Illfang pattern).
        for (int i = 0; i < 2; i++) {
            final int parity = i;
            controllers.add(new AnimationController<>(this,
                    "motion" + i, 3, state -> {
                        if ((getSeq() & 1) != parity) {
                            return PlayState.STOP;
                        }
                        int ord = isDeadOrDying() ? Move.DEATH.ordinal()
                                : getMoveOrdinal();
                        state.setAndContinue(ANIMS[Mth.clamp(ord, 0,
                                ANIMS.length - 1)]);
                        return PlayState.CONTINUE;
                    }));
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // ---- AI -----------------------------------------------------

    @Override
    protected void registerGoals() {
        // Movement is fight-driven (no navigation/melee goals).
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                this, Player.class, 10, true, false,
                target -> !isAlliedSummon()
                        && target instanceof Player p
                        && !p.isCreative() && !p.isSpectator()));
    }

    /** BossEntity's periodic special must not fire. */
    @Override
    protected double specialRange() {
        return 0.0;
    }

    @Override
    protected void specialAttack(LivingEntity target) {
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        return false; // the clips are the attack
    }

    private void begin(Move next) {
        move = next;
        age = 0;
        alreadyHit.clear();
        seq++;
        entityData.set(DATA_MOVE, next.ordinal());
        entityData.set(DATA_SEQ, seq);
        playStartSound(next);
    }

    private float cdScale() {
        return rage ? 0.75F : 1.0F;
    }

    private float attack() {
        var a = getAttribute(Attributes.ATTACK_DAMAGE);
        return a == null ? (float) BASE_ATTACK : (float) a.getValue();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        if (recovery > 0) recovery--;
        if (chargeCd > 0) chargeCd--;
        if (cleaverCd > 0) cleaverCd--;
        if (stompCd > 0) stompCd--;
        if (hurtAnimCd > 0) hurtAnimCd--;

        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive()
                || (target instanceof Player p
                        && (p.isCreative() || p.isSpectator())))) {
            setTarget(null);
            target = null;
        }

        // Rage latch: roar at the next neutral moment below 50%.
        if (!rage && getHealth() <= getMaxHealth() * 0.5F
                && (move.neutral() || move == Move.HURT)) {
            rage = true;
            begin(Move.ROAR);
        }

        switch (move) {
            case IDLE, WALK -> chooseNext(target);
            case CHARGE_WINDUP -> tickWindup(target);
            case CHARGE -> tickCharge();
            case CLEAVER, CLEAVER_DOUBLE -> tickCleaver(target);
            case STOMP -> tickStomp();
            case ROAR -> tickRoar();
            default -> { }
        }
        age++;
        if (!move.neutral() && move != Move.CHARGE && move != Move.DEATH
                && age >= move.length) {
            recovery = move == Move.STUN ? 8 : 14;
            begin(Move.IDLE);
        }
    }

    private void chooseNext(LivingEntity target) {
        if (target == null) {
            if (move != Move.IDLE) begin(Move.IDLE);
            return;
        }
        face(target.position());
        double dist = horizontalDistance(target);
        Move next = null;
        if (recovery == 0 && onGround()) {
            int near = 0;
            for (Player p : level().players()) {
                if (validVictim(p) && horizontalDistance(p) <= STOMP_RADIUS
                        && Math.abs(p.getY() - getY()) < 3) {
                    near++;
                }
            }
            if (dist >= 7.0 && dist <= 20.0 && chargeCd == 0) {
                next = Move.CHARGE_WINDUP;
            } else if (stompCd == 0 && dist <= 6.0
                    && (near >= 2 || pattern % 3 == 2)) {
                next = Move.STOMP;
            } else if (dist <= CLEAVER_RANGE - 0.6 && cleaverCd == 0) {
                next = rage ? Move.CLEAVER_DOUBLE : Move.CLEAVER;
            }
        }
        if (next != null) {
            pattern++;
            switch (next) {
                case CHARGE_WINDUP -> chargeCd = (int) (CHARGE_CD * cdScale());
                case STOMP -> stompCd = (int) (STOMP_CD * cdScale());
                default -> cleaverCd = (int) (CLEAVER_CD * cdScale());
            }
            begin(next);
            return;
        }
        if (dist > 3.6) {
            if (move != Move.WALK) begin(Move.WALK);
            Vec3 dir = new Vec3(target.getX() - getX(), 0,
                    target.getZ() - getZ()).normalize();
            move(MoverType.SELF, dir.scale(WALK_SPEED * (rage ? 1.15 : 1.0)));
        } else if (move != Move.IDLE) {
            begin(Move.IDLE);
        }
    }

    private void tickWindup(LivingEntity target) {
        if (age < 10 && target != null) {
            face(target.position());
        }
        ServerLevel server = (ServerLevel) level();
        if (age % 4 == 0) {
            Vec3 f = forward();
            server.sendParticles(ParticleTypes.CLOUD,
                    getX() + f.x * 1.6, getY() + 4.3, getZ() + f.z * 1.6,
                    4, 0.2, 0.1, 0.2, 0.02);
            server.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.1,
                    getZ(), 6, 0.8, 0.05, 0.8, 0.02);
        }
        if (age + 1 >= Move.CHARGE_WINDUP.length) {
            chargeDir = forward();
            chargeTravel = 0;
            begin(Move.CHARGE);
        }
    }

    private void tickCharge() {
        double speed = CHARGE_SPEED * (rage ? 1.1 : 1.0);
        Vec3 before = position();
        move(MoverType.SELF, chargeDir.scale(speed));
        chargeTravel += position().subtract(before).horizontalDistance();
        ServerLevel server = (ServerLevel) level();
        server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(),
                getY() + 0.2, getZ(), 2, 0.6, 0.05, 0.6, 0.005);
        for (Player p : server.players()) {
            if (!validVictim(p) || alreadyHit.contains(p.getUUID())) {
                continue;
            }
            Vec3 d = p.position().subtract(position());
            double front = d.x * chargeDir.x + d.z * chargeDir.z;
            double side = Math.abs(d.x * chargeDir.z - d.z * chargeDir.x);
            if (front >= -0.5 && front <= 2.4 && side <= 1.7
                    && d.y > -1.0 && d.y < 3.5) {
                alreadyHit.add(p.getUUID());
                strike(p, attack() * CHARGE_MULT, 1.8, 0.55);
            }
        }
        if (horizontalCollision && age >= 2) {
            // Wall impact: stunned, weak point exposed.
            server.sendParticles(ParticleTypes.EXPLOSION, getX()
                            + chargeDir.x * 1.5, getY() + 2.5,
                    getZ() + chargeDir.z * 1.5, 3, 0.6, 0.6, 0.6, 0);
            server.playSound(null, blockPosition(), SoundEvents.ANVIL_LAND,
                    SoundSource.HOSTILE, 1.6F, 0.5F);
            server.playSound(null, blockPosition(),
                    SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE,
                    0.8F, 0.6F);
            begin(Move.STUN);
            return;
        }
        if (age + 1 >= Move.CHARGE.length || chargeTravel >= 13.0) {
            recovery = 16;
            begin(Move.IDLE);
        }
    }

    private void tickCleaver(LivingEntity target) {
        if (age < 10 && target != null) {
            face(target.position());
        }
        boolean dbl = move == Move.CLEAVER_DOUBLE;
        if (dbl && age == 24) {
            alreadyHit.clear(); // second sweep may hit again
            if (target != null) face(target.position());
        }
        if (age == 16 || (dbl && age == 30)) {
            ServerLevel server = (ServerLevel) level();
            Vec3 f = forward();
            server.sendParticles(ParticleTypes.SWEEP_ATTACK,
                    getX() + f.x * 3, getY() + 2.2, getZ() + f.z * 3,
                    5, 1.6, 0.3, 1.6, 0);
            server.playSound(null, blockPosition(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE,
                    1.5F, 0.5F);
            for (Player p : server.players()) {
                if (!validVictim(p) || alreadyHit.contains(p.getUUID())) {
                    continue;
                }
                Vec3 d = p.position().subtract(position());
                double range = d.horizontalDistance();
                double front = d.x * f.x + d.z * f.z;
                if (range <= CLEAVER_RANGE && front >= -0.3
                        && d.y > -1.5 && d.y < 3.5) {
                    alreadyHit.add(p.getUUID());
                    strike(p, attack() * (dbl ? CLEAVER_DOUBLE_MULT
                            : CLEAVER_MULT), 1.0, 0.35);
                }
            }
        }
    }

    private void tickStomp() {
        ServerLevel server = (ServerLevel) level();
        if (age == 18) {
            server.playSound(null, blockPosition(),
                    SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE,
                    1.4F, 0.5F);
            server.playSound(null, blockPosition(),
                    SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE,
                    1.2F, 0.8F);
            addEffect(new MobEffectInstance(
                    MobEffects.DAMAGE_RESISTANCE, 160, 0));
            server.sendParticles(ParticleTypes.FLAME, getX(),
                    getY() + 5.0, getZ(), 30, 1.2, 0.6, 1.2, 0.02);
        }
        if (age < 18 || age > 30) {
            return;
        }
        double r = (age - 18) / 12.0 * STOMP_RADIUS;
        int points = 10 + (int) (r * 5);
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            server.sendParticles(ParticleTypes.CLOUD,
                    getX() + Math.cos(a) * r, getY() + 0.2,
                    getZ() + Math.sin(a) * r, 1, 0.05, 0.02, 0.05, 0.0);
        }
        for (Player p : server.players()) {
            if (!validVictim(p) || alreadyHit.contains(p.getUUID())
                    || !p.onGround()) {
                continue; // airborne players jump over the ring
            }
            double d = horizontalDistance(p);
            if (Math.abs(d - r) <= 1.0 && p.getY() - getY() < 1.2
                    && p.getY() - getY() > -1.5) {
                alreadyHit.add(p.getUUID());
                if (strike(p, attack() * STOMP_MULT, 0.6, 0.45)) {
                    p.addEffect(new MobEffectInstance(
                            MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                }
            }
        }
    }

    private void tickRoar() {
        if (age % 4 == 0) {
            ServerLevel server = (ServerLevel) level();
            server.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(),
                    getY() + 4.8, getZ(), 2, 0.6, 0.3, 0.6, 0);
            server.sendParticles(ParticleTypes.FLAME, getX(),
                    getY() + 2.5, getZ(), 10, 1.2, 1.5, 1.2, 0.02);
        }
    }

    private boolean strike(Player victim, float damage, double knock,
                           double up) {
        ServerLevel server = (ServerLevel) level();
        if (!victim.hurt(server.damageSources().mobAttack(this), damage)) {
            return false;
        }
        Vec3 dir = victim.position().subtract(position());
        if (dir.lengthSqr() > 0.01) {
            victim.setDeltaMovement(new Vec3(dir.x, 0, dir.z).normalize()
                    .scale(knock).add(0, up, 0));
            victim.hurtMarked = true;
        }
        server.sendParticles(ParticleTypes.CRIT, victim.getX(),
                victim.getY() + 1.0, victim.getZ(), 16, 0.4, 0.4, 0.4, 0.1);
        return true;
    }

    private static boolean validVictim(Player p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator();
    }

    private double horizontalDistance(Entity e) {
        return Math.hypot(e.getX() - getX(), e.getZ() - getZ());
    }

    private Vec3 forward() {
        float rad = getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(rad), 0, Mth.cos(rad));
    }

    private void face(Vec3 pos) {
        double dx = pos.x - getX();
        double dz = pos.z - getZ();
        if (dx * dx + dz * dz < 1.0e-6) {
            return;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private void playStartSound(Move next) {
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        switch (next) {
            case CHARGE_WINDUP -> server.playSound(null, blockPosition(),
                    SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE,
                    1.4F, 0.6F);
            case CHARGE -> server.playSound(null, blockPosition(),
                    SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE,
                    1.4F, 0.9F);
            case STUN -> server.playSound(null, blockPosition(),
                    SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE,
                    1.6F, 0.5F);
            case ROAR -> server.playSound(null, blockPosition(),
                    SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE,
                    2.2F, 0.45F);
            case CLEAVER, CLEAVER_DOUBLE, STOMP -> server.playSound(null,
                    blockPosition(), SoundEvents.RAVAGER_ATTACK,
                    SoundSource.HOSTILE, 1.3F, 0.6F);
            default -> { }
        }
    }

    // ---- part judgement -----------------------------------------

    /** Impact point on the hitbox, or null (no positional source). */
    private Vec3 hitPoint(DamageSource source) {
        Entity direct = source.getDirectEntity();
        if (direct == null) {
            return null;
        }
        AABB box = getBoundingBox();
        if (direct instanceof Projectile) {
            Vec3 from = direct.position().subtract(
                    direct.getDeltaMovement().scale(2.0));
            Vec3 to = direct.position().add(direct.getDeltaMovement());
            return box.inflate(0.3).clip(from, to)
                    .orElse(clamp(box, direct.position()));
        }
        if (direct instanceof LivingEntity attacker) {
            Vec3 eye = attacker.getEyePosition();
            Vec3 to = eye.add(attacker.getViewVector(1.0F).scale(8.0));
            return box.inflate(0.3).clip(eye, to)
                    .orElse(clamp(box, eye));
        }
        return clamp(box, direct.position());
    }

    private static Vec3 clamp(AABB box, Vec3 p) {
        return new Vec3(Mth.clamp(p.x, box.minX, box.maxX),
                Mth.clamp(p.y, box.minY, box.maxY),
                Mth.clamp(p.z, box.minZ, box.maxZ));
    }

    /** Zone by impact height (blocks above feet, model 5.9 tall:
     *  neck ~4.2, horn roots ~4.8) and offset in the yaw frame. */
    Zone zoneAt(Vec3 hit) {
        double y = hit.y - getY();
        double dx = hit.x - getX();
        double dz = hit.z - getZ();
        float rad = yBodyRot * Mth.DEG_TO_RAD;
        double front = -dx * Mth.sin(rad) + dz * Mth.cos(rad);
        double lateral = dx * Mth.cos(rad) + dz * Mth.sin(rad);
        if (y >= 4.7 && Math.abs(lateral) >= 0.7) {
            return Zone.HORN;
        }
        if (y >= 4.1) {
            return Zone.HEAD;
        }
        if (y >= 2.8 && front >= 0.0) {
            return Zone.CHEST;
        }
        return Zone.BODY;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Zone zone = null;
        float scaled = amount;
        if (!level().isClientSide && amount > 0 && isAlive()) {
            Vec3 hit = hitPoint(source);
            if (hit != null) {
                zone = zoneAt(hit);
                float mult = zone == Zone.HEAD && move == Move.STUN
                        ? HEAD_STUN_MULT : zone.multiplier;
                scaled = amount * mult;
            }
        }
        boolean accepted = super.hurt(source, scaled);
        if (accepted && !level().isClientSide && isAlive()) {
            if (source.getEntity() instanceof Player player
                    && !player.isCreative() && !player.isSpectator()) {
                setTarget(player);
            }
            ServerLevel server = (ServerLevel) level();
            if (zone == Zone.HEAD) {
                server.sendParticles(ParticleTypes.CRIT, getX(),
                        getY() + 4.6, getZ(), 14, 0.5, 0.4, 0.5, 0.2);
            } else if (zone == Zone.HORN || zone == Zone.CHEST) {
                server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(),
                        getY() + (zone == Zone.HORN ? 5.0 : 3.4), getZ(),
                        8, 0.6, 0.3, 0.6, 0.05);
                server.playSound(null, blockPosition(),
                        SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE,
                        0.7F, 0.6F);
            }
            if (move.neutral() && hurtAnimCd == 0
                    && source.getEntity() instanceof Player) {
                hurtAnimCd = 100;
                begin(Move.HURT);
            }
        }
        return accepted;
    }

    // ---- death --------------------------------------------------

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && move != Move.DEATH) {
            begin(Move.DEATH);
        }
        super.die(source);
    }

    @Override
    protected void tickDeath() {
        ++deathTime;
        if (deathTime >= Move.DEATH.length && !level().isClientSide) {
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.RAVAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RAVAGER_DEATH;
    }

    // ---- persistence --------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        CompoundTag out = new CompoundTag();
        out.putBoolean("Rage", rage);
        out.putInt("ChargeCD", chargeCd);
        out.putInt("CleaverCD", cleaverCd);
        out.putInt("StompCD", stompCd);
        out.putInt("Pattern", pattern);
        tag.put("SaoGosilsaFight", out);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        CompoundTag in = tag.getCompound("SaoGosilsaFight");
        rage = in.getBoolean("Rage");
        chargeCd = in.getInt("ChargeCD");
        cleaverCd = in.getInt("CleaverCD");
        stompCd = in.getInt("StompCD");
        pattern = in.getInt("Pattern");
        move = Move.IDLE; // a reloaded fight resumes from neutral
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
