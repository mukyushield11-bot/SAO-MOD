package com.example.saomod.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.Blocks;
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
 * fix529: Hrimgar the Frostfang Warlord, floor-14 boss (user asset:
 * geo / animation / texture used byte-for-byte, see
 * hrimgar_frostfang_warlord_spec.md).
 *
 * <p>Fight (server side, 20 Hz; damage / cooldowns PROVISIONAL,
 * hit timings from the spec). Damage is expressed against the
 * ATTACK_DAMAGE attribute (base 14 = Glacial Cleave), so 14 / 10 / 8
 * at base and scaled if the attribute is ever modified.
 * <ul>
 * <li>attack_1 Glacial Cleave: hit at 0.95 s, straight front strip
 *     width 2 x length 7, 14 dmg, CD 6 s.</li>
 * <li>attack_2 Frost Rend Sweep: hit window 1.05-1.40 s, radius
 *     7.5 around him (once per player), 10 dmg, CD 10 s.</li>
 * <li>attack_3 Howl (unlocked at HP &lt;= 50%): roar at 1.15 s
 *     (radius 10, Slowness II 4 s), axe slam at 2.60 s, ice pillars
 *     at 2.65 s under up to 3 players (positions marked by a
 *     telegraph ring from 1.50 s, so they can step out), 8 dmg,
 *     CD 25 s. Pillars are PARTICLES ONLY - no block is ever
 *     placed or changed.</li>
 * <li>roar on first aggro; hurt / death clips; idle / walk.</li>
 * </ul>
 *
 * <p>Part judgement (simplified, Gosilsa pattern): hit-position
 * zone on the single body hitbox - head (upper part of the box)
 * x1.5, everything else x1.0. Not per-bone hitboxes.
 *
 * <p>Drops: BossEntity default (no item, boss Col payout only).
 */
public class HrimgarEntity extends BossEntity implements GeoEntity {

    public static final String ID = "hrimgar_frostfang_warlord";

    /** Animation keys exactly as in the user's animation.json.
     *  fix529-scratch/validate.py checks every key against the
     *  file and every length against the clip's animation_length. */
    static final String CLIP_PREFIX = "";

    public enum Move {
        IDLE("idle", 40, true), WALK("walk", 40, true),
        CLEAVE("attack_1", 44, false), SWEEP("attack_2", 52, false),
        HOWL("attack_3", 76, false), ROAR("roar", 44, false),
        HURT("hurt", 12, false), DEATH("death", 60, false);

        public final String key;
        /** Clip length in ticks (state duration on the server). */
        public final int length;
        public final boolean loop;

        Move(String key, int length, boolean loop) {
            this.key = key;
            this.length = length;
            this.loop = loop;
        }

        boolean neutral() {
            return this == IDLE || this == WALK;
        }

        String clip() {
            return CLIP_PREFIX + key;
        }
    }

    public enum Zone {
        HEAD(1.5F), BODY(1.0F);

        final float multiplier;

        Zone(float multiplier) {
            this.multiplier = multiplier;
        }
    }

    // ---- spec timings (ticks) -----------------------------------
    static final int CLEAVE_HIT = 19;          // 0.95 s
    static final int SWEEP_FROM = 21;          // 1.05 s
    static final int SWEEP_TO = 28;            // 1.40 s
    static final int HOWL_ROAR = 23;           // 1.15 s
    static final int HOWL_MARK = 30;           // 1.50 s telegraph
    static final int HOWL_SLAM = 52;           // 2.60 s
    static final int HOWL_PILLARS = 53;        // 2.65 s

    // ---- provisional numbers ------------------------------------
    static final double BASE_HP = 800.0;
    static final double BASE_ATTACK = 14.0;
    static final float CLEAVE_MULT = 1.0F;             // 14
    static final float SWEEP_MULT = 10.0F / 14.0F;     // 10
    static final float PILLAR_MULT = 8.0F / 14.0F;     // 8
    static final int CLEAVE_CD = 120;
    static final int SWEEP_CD = 200;
    static final int HOWL_CD = 500;
    static final double CLEAVE_LENGTH = 7.0;
    static final double CLEAVE_HALF_WIDTH = 1.0;
    static final double SWEEP_RADIUS = 7.5;
    static final double ROAR_RADIUS = 10.0;
    static final double PILLAR_RADIUS = 1.3;
    static final int MAX_PILLARS = 3;
    /** Walk step per tick = MOVEMENT_SPEED x this (0.25 -> 0.11). */
    static final double WALK_FACTOR = 0.44;
    /** Head zone: top part of the 5.8-high box (provisional). */
    static final double HEAD_FROM_Y = 4.5;

    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(HrimgarEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(HrimgarEntity.class,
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
    private final List<Vec3> pillars = new ArrayList<>();
    private Move move = Move.IDLE;
    private int age;
    private int seq;
    private int recovery;
    private int cleaveCd = 40;
    private int sweepCd = 80;
    private int howlCd;
    private int pattern;
    private int hurtAnimCd;
    private boolean aggroRoared;

    public HrimgarEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level, Kind.HRIMGAR);
        this.xpReward = 300;
        this.setMaxUpStep(1.0F);
    }

    public static AttributeSupplier.Builder hrimgarAttributes() {
        return BossEntity.attributes(BASE_HP, BASE_ATTACK, 0.25)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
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

    // ---- animation (Gosilsa / Illfang two-controller pattern) ---

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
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
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                this, Player.class, 10, true, false,
                target -> !isAlliedSummon()
                        && target instanceof Player p
                        && !p.isCreative() && !p.isSpectator()));
    }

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

    private boolean howlUnlocked() {
        return getHealth() <= getMaxHealth() * 0.5F;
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
        if (cleaveCd > 0) cleaveCd--;
        if (sweepCd > 0) sweepCd--;
        if (howlCd > 0) howlCd--;
        if (hurtAnimCd > 0) hurtAnimCd--;

        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive()
                || (target instanceof Player p
                        && (p.isCreative() || p.isSpectator())))) {
            setTarget(null);
            target = null;
        }

        // Roar once when he first notices a player.
        if (!aggroRoared && target != null
                && (move.neutral() || move == Move.HURT)) {
            aggroRoared = true;
            face(target.position());
            begin(Move.ROAR);
        }

        switch (move) {
            case IDLE, WALK -> chooseNext(target);
            case CLEAVE -> tickCleave(target);
            case SWEEP -> tickSweep();
            case HOWL -> tickHowl(target);
            case ROAR -> tickRoarFx();
            default -> { }
        }
        age++;
        if (!move.neutral() && move != Move.DEATH && age >= move.length) {
            recovery = 12;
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
                if (validVictim(p) && horizontalDistance(p) <= SWEEP_RADIUS
                        && Math.abs(p.getY() - getY()) < 3) {
                    near++;
                }
            }
            if (howlUnlocked() && howlCd == 0 && dist <= ROAR_RADIUS) {
                next = Move.HOWL;
            } else if (sweepCd == 0 && dist <= SWEEP_RADIUS - 1.0
                    && (near >= 2 || pattern % 3 == 2)) {
                next = Move.SWEEP;
            } else if (cleaveCd == 0 && dist <= CLEAVE_LENGTH - 0.8) {
                next = Move.CLEAVE;
            } else if (sweepCd == 0 && dist <= SWEEP_RADIUS - 1.5) {
                next = Move.SWEEP;
            }
        }
        if (next != null) {
            pattern++;
            switch (next) {
                case HOWL -> howlCd = HOWL_CD;
                case SWEEP -> sweepCd = SWEEP_CD;
                default -> cleaveCd = CLEAVE_CD;
            }
            begin(next);
            return;
        }
        if (dist > 3.5) {
            if (move != Move.WALK) begin(Move.WALK);
            Vec3 dir = new Vec3(target.getX() - getX(), 0,
                    target.getZ() - getZ()).normalize();
            double speed = getAttributeValue(Attributes.MOVEMENT_SPEED);
            move(MoverType.SELF, dir.scale(speed * WALK_FACTOR));
        } else if (move != Move.IDLE) {
            begin(Move.IDLE);
        }
    }

    /** attack_1 Glacial Cleave: front strip width 2, length 7. */
    private void tickCleave(LivingEntity target) {
        if (age < CLEAVE_HIT - 6 && target != null) {
            face(target.position());
        }
        ServerLevel server = (ServerLevel) level();
        Vec3 f = forward();
        if (age == CLEAVE_HIT - 8) {
            // short frost telegraph along the strip
            for (double d = 1.0; d <= CLEAVE_LENGTH; d += 1.0) {
                server.sendParticles(ParticleTypes.SNOWFLAKE,
                        getX() + f.x * d, getY() + 0.15, getZ() + f.z * d,
                        2, 0.3, 0.02, 0.3, 0.0);
            }
        }
        if (age != CLEAVE_HIT) {
            return;
        }
        server.playSound(null, blockPosition(), SoundEvents.GLASS_BREAK,
                SoundSource.HOSTILE, 1.6F, 0.5F);
        server.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE,
                SoundSource.HOSTILE, 0.7F, 1.4F);
        BlockParticleOption ice = new BlockParticleOption(
                ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
        for (double d = 0.5; d <= CLEAVE_LENGTH; d += 0.5) {
            server.sendParticles(ice, getX() + f.x * d, getY() + 0.2,
                    getZ() + f.z * d, 3, 0.4, 0.1, 0.4, 0.05);
        }
        for (Player p : server.players()) {
            if (!validVictim(p) || alreadyHit.contains(p.getUUID())) {
                continue;
            }
            Vec3 d = p.position().subtract(position());
            double front = d.x * f.x + d.z * f.z;
            double side = Math.abs(d.x * f.z - d.z * f.x);
            if (front >= 0.0 && front <= CLEAVE_LENGTH
                    && side <= CLEAVE_HALF_WIDTH + p.getBbWidth() / 2
                    && d.y > -1.5 && d.y < 3.5) {
                alreadyHit.add(p.getUUID());
                strike(p, attack() * CLEAVE_MULT, 0.9, 0.35);
            }
        }
    }

    /** attack_2 Frost Rend Sweep: radius 7.5, window 1.05-1.40 s. */
    private void tickSweep() {
        if (age < SWEEP_FROM || age > SWEEP_TO) {
            return;
        }
        ServerLevel server = (ServerLevel) level();
        if (age == SWEEP_FROM) {
            server.playSound(null, blockPosition(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE,
                    1.6F, 0.5F);
        }
        // sweep arc particles advance around him over the window
        double t = (age - SWEEP_FROM + 1) / (double) (SWEEP_TO - SWEEP_FROM + 1);
        float base = getYRot() * Mth.DEG_TO_RAD;
        for (int i = 0; i < 8; i++) {
            double a = base + Math.PI * 2 * (t - i / 64.0);
            server.sendParticles(ParticleTypes.SNOWFLAKE,
                    getX() - Math.sin(a) * SWEEP_RADIUS * 0.8,
                    getY() + 1.4,
                    getZ() + Math.cos(a) * SWEEP_RADIUS * 0.8,
                    2, 0.3, 0.2, 0.3, 0.01);
        }
        for (Player p : server.players()) {
            if (!validVictim(p) || alreadyHit.contains(p.getUUID())) {
                continue;
            }
            double dy = p.getY() - getY();
            if (horizontalDistance(p) <= SWEEP_RADIUS
                    && dy > -1.5 && dy < 3.5) {
                alreadyHit.add(p.getUUID());
                strike(p, attack() * SWEEP_MULT, 1.1, 0.3);
            }
        }
    }

    /** attack_3 Howl: roar 1.15 s, slam 2.60 s, ice pillars 2.65 s. */
    private void tickHowl(LivingEntity target) {
        ServerLevel server = (ServerLevel) level();
        if (age < HOWL_ROAR && target != null) {
            face(target.position());
        }
        if (age == HOWL_ROAR) {
            server.playSound(null, blockPosition(), SoundEvents.RAVAGER_ROAR,
                    SoundSource.HOSTILE, 2.4F, 0.55F);
            server.playSound(null, blockPosition(), SoundEvents.WOLF_HOWL,
                    SoundSource.HOSTILE, 2.0F, 0.5F);
            for (int i = 0; i < 40; i++) {
                double a = Math.PI * 2 * i / 40;
                server.sendParticles(ParticleTypes.SNOWFLAKE,
                        getX() + Math.cos(a) * ROAR_RADIUS, getY() + 0.5,
                        getZ() + Math.sin(a) * ROAR_RADIUS,
                        1, 0.1, 0.1, 0.1, 0.0);
            }
            for (Player p : server.players()) {
                if (validVictim(p) && distanceTo(p) <= ROAR_RADIUS) {
                    p.addEffect(new MobEffectInstance(
                            MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                }
            }
        }
        if (age == HOWL_MARK) {
            pillars.clear();
            List<Player> victims = new ArrayList<>();
            for (Player p : server.players()) {
                if (validVictim(p) && distanceTo(p) <= 24.0) {
                    victims.add(p);
                }
            }
            victims.sort((a, b) -> Double.compare(distanceToSqr(a),
                    distanceToSqr(b)));
            for (int i = 0; i < Math.min(MAX_PILLARS, victims.size()); i++) {
                pillars.add(victims.get(i).position());
            }
        }
        if (age >= HOWL_MARK && age < HOWL_PILLARS && age % 3 == 0) {
            for (Vec3 c : pillars) {
                for (int i = 0; i < 12; i++) {
                    double a = Math.PI * 2 * i / 12;
                    server.sendParticles(ParticleTypes.SNOWFLAKE,
                            c.x + Math.cos(a) * PILLAR_RADIUS, c.y + 0.1,
                            c.z + Math.sin(a) * PILLAR_RADIUS,
                            1, 0.02, 0.02, 0.02, 0.0);
                }
            }
        }
        if (age == HOWL_SLAM) {
            server.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE,
                    SoundSource.HOSTILE, 1.4F, 0.6F);
            Vec3 f = forward();
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,
                            Blocks.PACKED_ICE.defaultBlockState()),
                    getX() + f.x * 2.5, getY() + 0.2, getZ() + f.z * 2.5,
                    40, 1.0, 0.1, 1.0, 0.1);
        }
        if (age == HOWL_PILLARS) {
            BlockParticleOption ice = new BlockParticleOption(
                    ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
            for (Vec3 c : pillars) {
                server.playSound(null, BlockPos.containing(c),
                        SoundEvents.GLASS_BREAK, SoundSource.HOSTILE,
                        1.4F, 0.6F);
                for (double y = 0; y <= 3.0; y += 0.5) {
                    server.sendParticles(ice, c.x, c.y + y, c.z,
                            6, 0.35, 0.15, 0.35, 0.02);
                }
                server.sendParticles(ParticleTypes.SNOWFLAKE, c.x, c.y + 1.5,
                        c.z, 20, 0.5, 1.2, 0.5, 0.02);
                AABB box = new AABB(c.x - PILLAR_RADIUS, c.y - 0.5,
                        c.z - PILLAR_RADIUS, c.x + PILLAR_RADIUS, c.y + 3.0,
                        c.z + PILLAR_RADIUS);
                for (Player p : server.players()) {
                    if (validVictim(p) && !alreadyHit.contains(p.getUUID())
                            && box.intersects(p.getBoundingBox())) {
                        alreadyHit.add(p.getUUID());
                        strike(p, attack() * PILLAR_MULT, 0.2, 0.6);
                    }
                }
            }
            pillars.clear();
        }
    }

    private void tickRoarFx() {
        if (age % 4 == 0) {
            ((ServerLevel) level()).sendParticles(ParticleTypes.SNOWFLAKE,
                    getX(), getY() + 4.8, getZ(), 12, 1.0, 0.6, 1.0, 0.03);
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
        server.sendParticles(ParticleTypes.SNOWFLAKE, victim.getX(),
                victim.getY() + 1.0, victim.getZ(), 12, 0.4, 0.4, 0.4, 0.05);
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
            case ROAR -> {
                server.playSound(null, blockPosition(),
                        SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE,
                        2.2F, 0.5F);
                server.playSound(null, blockPosition(),
                        SoundEvents.WOLF_HOWL, SoundSource.HOSTILE,
                        1.6F, 0.6F);
            }
            case CLEAVE, SWEEP -> server.playSound(null, blockPosition(),
                    SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE,
                    1.3F, 0.7F);
            default -> { }
        }
    }

    // ---- part judgement (simplified) ----------------------------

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
            return box.inflate(0.3).clip(eye, to).orElse(clamp(box, eye));
        }
        return clamp(box, direct.position());
    }

    private static Vec3 clamp(AABB box, Vec3 p) {
        return new Vec3(Mth.clamp(p.x, box.minX, box.maxX),
                Mth.clamp(p.y, box.minY, box.maxY),
                Mth.clamp(p.z, box.minZ, box.maxZ));
    }

    Zone zoneAt(Vec3 hit) {
        return hit.y - getY() >= HEAD_FROM_Y ? Zone.HEAD : Zone.BODY;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Zone zone = null;
        float scaled = amount;
        if (!level().isClientSide && amount > 0 && isAlive()) {
            Vec3 hit = hitPoint(source);
            if (hit != null) {
                zone = zoneAt(hit);
                scaled = amount * zone.multiplier;
            }
        }
        boolean accepted = super.hurt(source, scaled);
        if (accepted && !level().isClientSide && isAlive()) {
            if (source.getEntity() instanceof Player player
                    && !player.isCreative() && !player.isSpectator()) {
                setTarget(player);
            }
            if (zone == Zone.HEAD) {
                ((ServerLevel) level()).sendParticles(ParticleTypes.CRIT,
                        getX(), getY() + 5.0, getZ(), 14, 0.5, 0.4, 0.5, 0.2);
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
        return SoundEvents.POLAR_BEAR_AMBIENT;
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
        out.putBoolean("AggroRoared", aggroRoared);
        out.putInt("CleaveCD", cleaveCd);
        out.putInt("SweepCD", sweepCd);
        out.putInt("HowlCD", howlCd);
        out.putInt("Pattern", pattern);
        tag.put("SaoHrimgarFight", out);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        CompoundTag in = tag.getCompound("SaoHrimgarFight");
        aggroRoared = in.getBoolean("AggroRoared");
        cleaveCd = in.getInt("CleaveCD");
        sweepCd = in.getInt("SweepCD");
        howlCd = in.getInt("HowlCD");
        pattern = in.getInt("Pattern");
        move = Move.IDLE;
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
