package com.example.saomod.entity;

import com.example.saomod.entity.golem.GoldenSwordGolemFight;
import com.example.saomod.entity.golem.GoldenSwordGolemFight.Frame;
import com.example.saomod.entity.golem.GoldenSwordGolemFight.Hit;
import com.example.saomod.entity.golem.GoldenSwordGolemFight.Incoming;
import com.example.saomod.entity.golem.GoldenSwordGolemFight.Move;
import com.example.saomod.entity.golem.GoldenSwordGolemFight.Target;
import com.example.saomod.entity.golem.GoldenSwordGolemFight.Vec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * fix537: ソードゴーレム (Underworld lair guardian, Silvary
 * memory-release ally, summon crystal / egg), replaced by the
 * GoldenSwordGolem-01 GeckoLib model (3,112 cubes, 35 bones,
 * ~13.3 wide x 12.4 high; the old BossModel/BossSpriteData/rig
 * model is deleted). Entity id sword_golem, stats (HP 550 /
 * attack 24 / speed 0.28), one revive at half HP, Silvary drop,
 * Col payout, UW lair and the allied-summon rules stay with the
 * BossEntity base / existing callers.
 *
 * <p>The fight follows the GoldenSwordGolem-01 specification via
 * the supplied server logic (GoldenSwordGolemFight/GolemPose,
 * unmodified except package): right / left blade (15-23, 14),
 * crosscut (10 x2), spin (18-48, 16 once per target), drop
 * shockwave (32-41, radius 7, 20) and twin-blade guard (11-39:
 * front 120 degrees takes 20%; 180 pre-armour damage breaks it
 * into a 44-tick stagger taking x1.5). All numbers are the
 * specification's PROVISIONAL values (ZIP 仮値). The drop's
 * vertical motion is in the root bone, so the entity is not moved
 * for it. This class is the world wiring (same as NicholasEntity):
 * MOD-side pathing while free, heading locked during a move,
 * local-space targets, receive() with the attacker position,
 * animation sync, particles/sounds.
 *
 * <p>Allied summon (Silvary, BossEntity.ALLY_OWNER_TAG): targets
 * come from BossEntity.tickAlliedSummon (hostile mobs only); the
 * clips may only hit hostile non-allied mobs, never players, and
 * owner follow-navigation is left untouched while idle.
 */
public class SwordGolemEntity extends BossEntity implements GeoEntity {

    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(SwordGolemEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(SwordGolemEntity.class,
                    EntityDataSerializers.INT);

    /** Hit-candidate gather radius (wave 7 + blade reach). */
    private static final double HIT_RANGE = 20.0;

    private final GoldenSwordGolemFight fight =
            new GoldenSwordGolemFight();
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private Move shownMove = Move.IDLE;
    private int seq;
    private float lockYaw;
    private int lastMovedTick = -100;

    public SwordGolemEntity(EntityType<? extends Monster> type,
                            Level level) {
        super(type, level, Kind.SWORD_GOLEM);
        this.setMaxUpStep(1.0F);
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

    // ---- animation --------------------------------------------------

    private static final RawAnimation[] ANIMS = buildAnims();

    private static RawAnimation[] buildAnims() {
        RawAnimation[] out = new RawAnimation[Move.values().length];
        for (Move m : Move.values()) {
            out[m.ordinal()] = m == Move.IDLE || m == Move.WALK
                    ? RawAnimation.begin().thenLoop(m.clip())
                    : RawAnimation.begin().thenPlay(m.clip());
        }
        return out;
    }

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
        for (int i = 0; i < 2; i++) {
            final int parity = i;
            controllers.add(new AnimationController<>(this,
                    "motion" + i, 2, state -> {
                        if ((getSeq() & 1) != parity) {
                            return PlayState.STOP;
                        }
                        int ord = getMoveOrdinal();
                        if (ord < 0 || ord >= ANIMS.length) {
                            ord = 0;
                        }
                        state.setAndContinue(ANIMS[ord]);
                        return PlayState.CONTINUE;
                    }));
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // ---- AI / fight -------------------------------------------------

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // Allied golems never pick players (BossEntity picks their
        // hostile-mob targets in tickAlliedSummon).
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

    @Override
    public boolean hurt(DamageSource source, float amount) {
        float applied = amount;
        // Specification: receive(raw damage, attacker position);
        // guard cuts front hits to 20% and counts raw damage toward
        // the break, stagger takes x1.5. Skipped inside the vanilla
        // i-frame window (those hits are mostly refused) so guard
        // pressure is not double-counted -- simplification. Runs
        // before BossEntity's one-time revive check, which then
        // sees the adjusted amount.
        if (!level().isClientSide && isAlive() && amount > 0
                && !isInvulnerableTo(source)
                && !isAllyImmuneTo(source)
                && invulnerableTime <= 10) {
            Vec3 src = source.getSourcePosition();
            Vec rel = src == null ? new Vec(0.0, 0.0, -1.0)
                    : Vec.local(new Vec(src.x - getX(), src.y - getY(),
                            src.z - getZ()), getYRot());
            boolean guarding = fight.guarding();
            Incoming in = fight.receive(amount, rel);
            applied = (float) in.damage();
            if (level() instanceof ServerLevel server) {
                if (in.broken()) {
                    server.playSound(null, blockPosition(),
                            SoundEvents.ANVIL_DESTROY,
                            SoundSource.HOSTILE, 1.6F, 0.6F);
                    server.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                            getX(), getY() + 5.0, getZ(),
                            80, 2.0, 2.0, 2.0, 0.15);
                } else if (guarding && in.damage() < amount) {
                    server.playSound(null, blockPosition(),
                            SoundEvents.ANVIL_LAND,
                            SoundSource.HOSTILE, 0.6F, 1.6F);
                }
            }
        }
        boolean accepted = super.hurt(source, applied);
        if (accepted && !level().isClientSide && isAlive()
                && !isAlliedSummon()
                && source.getEntity() instanceof Player player
                && !player.isCreative() && !player.isSpectator()) {
            setTarget(player);
        }
        return accepted;
    }

    private LivingEntity primaryTarget() {
        LivingEntity t = getTarget();
        if (t == null || !t.isAlive() || t.isRemoved()
                || (t instanceof Player p
                        && (p.isCreative() || p.isSpectator()))) {
            return null;
        }
        if (isAlliedSummon() && (t instanceof Player
                || !(t instanceof Enemy)
                || (t instanceof BossEntity b && b.isAlliedSummon()))) {
            return null; // ally: hostile mobs only
        }
        return t;
    }

    private float yawTo(Entity e) {
        return (float) Math.toDegrees(Math.atan2(
                -(e.getX() - getX()), e.getZ() - getZ()));
    }

    /** Feet-relative position in the golem's local frame (+Z ahead). */
    private Vec local(Entity e, float yaw) {
        return Vec.local(new Vec(e.getX() - getX(), e.getY() - getY(),
                e.getZ() - getZ()), yaw);
    }

    /** Who the clips may hit this tick. Hostile: visible
     *  non-creative players, plus a non-player current target (an
     *  allied golem fighting it). Allied: hostile non-allied mobs
     *  only -- never players. */
    private List<LivingEntity> victims(ServerLevel server,
                                       LivingEntity primary) {
        List<LivingEntity> out = new ArrayList<>();
        if (isAlliedSummon()) {
            for (LivingEntity e : server.getEntitiesOfClass(
                    LivingEntity.class,
                    getBoundingBox().inflate(HIT_RANGE),
                    e -> e.isAlive() && e != this && e instanceof Enemy
                            && !(e instanceof Player)
                            && !(e instanceof BossEntity b
                                    && b.isAlliedSummon()))) {
                out.add(e);
            }
            return out;
        }
        for (Player p : server.players()) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && p.distanceToSqr(this) < HIT_RANGE * HIT_RANGE
                    && hasLineOfSight(p)) {
                out.add(p);
            }
        }
        if (primary != null && !(primary instanceof Player)
                && primary.distanceToSqr(this) < HIT_RANGE * HIT_RANGE) {
            out.add(primary);
        }
        return out;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive() || isRemoved()) {
            return; // (allied expiry discards inside super.tick)
        }
        ServerLevel server = (ServerLevel) level();
        if (Math.hypot(getX() - xo, getZ() - zo) > 0.02) {
            lastMovedTick = tickCount;
        }
        LivingEntity primary = primaryTarget();
        boolean visible = primary != null && hasLineOfSight(primary);
        if (fight.free()) {
            float face = primary != null ? yawTo(primary) : getYRot();
            fight.choose(visible ? local(primary, face) : null);
            if (!fight.free()) {
                // Face the target, then hold until free().
                lockYaw = face;
            }
        }
        boolean attacking = !fight.free();
        if (attacking) {
            getNavigation().stop();
            setYRot(lockYaw);
            setYBodyRot(lockYaw);
            setYHeadRot(lockYaw);
            yRotO = lockYaw;
            Vec3 v = getDeltaMovement();
            setDeltaMovement(0.0, v.y, 0.0);
        } else if (primary != null
                && (fight.current() == Move.WALK || !visible)) {
            if (tickCount % 10 == 0 || getNavigation().isDone()) {
                if (!getNavigation().moveTo(primary, 1.0)) {
                    getMoveControl().setWantedPosition(primary.getX(),
                            primary.getY(), primary.getZ(), 1.0);
                }
            }
        }
        // Idle without a target: navigation is left alone (allied
        // owner-follow from BossEntity.tickAlliedSummon).

        float yaw = attacking ? lockYaw : getYRot();
        List<LivingEntity> pool = victims(server, primary);
        Map<UUID, LivingEntity> byId = new HashMap<>();
        List<Target> targets = new ArrayList<>();
        for (LivingEntity e : pool) {
            byId.put(e.getUUID(), e);
            targets.add(new Target(e.getUUID(), local(e, yaw),
                    Math.max(0.1, e.getBbWidth() * 0.5),
                    Math.max(0.1, e.getBbHeight())));
        }
        Frame frame = fight.tick(targets);

        Move shown = frame.move();
        if (shown == Move.IDLE && tickCount - lastMovedTick < 6) {
            shown = Move.WALK; // pathing / following while idle
        }
        if (shown != shownMove) {
            seq++;
            playMoveSound(server, shown);
        }
        shownMove = shown;
        entityData.set(DATA_MOVE, shown.ordinal());
        entityData.set(DATA_SEQ, seq);

        for (Hit hit : frame.hits()) {
            LivingEntity victim = byId.get(hit.victim());
            if (victim == null || !victim.isAlive()) {
                continue;
            }
            // Crosscut's two blades land close together; clear
            // i-frames so both count (README note).
            victim.invulnerableTime = 0;
            if (victim.hurt(server.damageSources().mobAttack(this),
                    (float) hit.damage())) {
                server.sendParticles(ParticleTypes.CRIT,
                        victim.getX(), victim.getY() + 1.0,
                        victim.getZ(), 14, 0.4, 0.4, 0.4, 0.1);
            }
        }
        effects(server, frame);
    }

    private void playMoveSound(ServerLevel server, Move move) {
        switch (move) {
            case RIGHT, LEFT, CROSSCUT, SPIN -> server.playSound(null,
                    blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.HOSTILE, 1.8F, 0.5F);
            case DROP -> server.playSound(null, blockPosition(),
                    SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE,
                    1.6F, 0.6F);
            case GUARD -> server.playSound(null, blockPosition(),
                    SoundEvents.ARMOR_EQUIP_IRON, SoundSource.HOSTILE,
                    1.6F, 0.6F);
            case STAGGER -> server.playSound(null, blockPosition(),
                    SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.HOSTILE,
                    1.6F, 0.5F);
            default -> { }
        }
    }

    /** Drop shockwave ring, guard glint (MOD-side visuals;
     *  judgement stays in GoldenSwordGolemFight). */
    private void effects(ServerLevel server, Frame frame) {
        Move m = frame.move();
        int age = frame.age();
        if (frame.waveRadius() >= 0) {
            if (age == 32) {
                server.playSound(null, blockPosition(),
                        SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE,
                        1.4F, 0.7F);
            }
            double radius = Math.max(0.3, frame.waveRadius());
            for (int i = 0; i < 40; i++) {
                double a = Math.PI * 2 * i / 40;
                server.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                        getX() + Math.cos(a) * radius, getY() + 0.2,
                        getZ() + Math.sin(a) * radius,
                        1, 0.1, 0.1, 0.1, 0.01);
            }
        }
        if (frame.guarding() && age % 4 == 0) {
            float rad = getYRot() * (float) Math.PI / 180.0F;
            server.sendParticles(ParticleTypes.END_ROD,
                    getX() - Math.sin(rad) * 2.5, getY() + 6.0,
                    getZ() + Math.cos(rad) * 2.5,
                    6, 1.5, 1.5, 0.3, 0.01);
        }
        if (m == Move.SPIN && age >= 18 && age <= 48 && age % 3 == 0) {
            server.sendParticles(ParticleTypes.SWEEP_ATTACK,
                    getX(), getY() + 5.0, getZ(),
                    4, 4.0, 1.0, 4.0, 0.0);
        }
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
