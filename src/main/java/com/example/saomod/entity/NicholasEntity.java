package com.example.saomod.entity;

import com.example.saomod.entity.nicholas.WinterNicholasFight;
import com.example.saomod.entity.nicholas.WinterNicholasFight.Frame;
import com.example.saomod.entity.nicholas.WinterNicholasFight.Hit;
import com.example.saomod.entity.nicholas.WinterNicholasFight.Incoming;
import com.example.saomod.entity.nicholas.WinterNicholasFight.Move;
import com.example.saomod.entity.nicholas.WinterNicholasFight.Target;
import com.example.saomod.entity.nicholas.WinterNicholasFight.Vec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
 * fix537: 背教者ニコラス (floor-35 boss + giant-fir event +
 * snowfall natural spawn), replaced by the WinterNicholas-01
 * GeckoLib model (3,169 cubes, 31 bones, ~8.1 wide x 12.3 high;
 * the old BossModel/BossSpriteData/rig model is deleted). Entity
 * id nicholas_renegade, stats (HP 350 / attack 20 / speed 0.3),
 * Revival Crystal drop, Col payout, floor progression and spawn
 * routes stay with the BossEntity base / existing callers.
 *
 * <p>The fight follows the WinterNicholas-01 specification via the
 * supplied server logic (WinterNicholasFight/NicholasPose,
 * unmodified except package): right / left fist (17-23, 16),
 * combo (11 x2), slam shockwave (25-34, 20), stomp shockwave
 * (22-31, 14 + 35-tick slow), blizzard roar (pulses 45/57/69,
 * radius 8, 6 + 50-tick slow each). 180 post-armour damage during
 * roar ticks 15-44 interrupts it into a 48-tick stagger taking
 * x1.5 damage. All numbers are the specification's PROVISIONAL
 * values (ZIP 仮値). This class is the world wiring: MOD-side
 * pathing while free (walk clip), heading locked and movement
 * stopped during a move, local-space targets, hit damage + slow,
 * receive() on incoming damage, animation sync, particles/sounds.
 * No hurt/death clips were supplied, so death is the vanilla
 * fall-over. The ATTACK_DAMAGE attribute no longer scales hits
 * (the clips carry the specification's numbers, as fix533/534).
 */
public class NicholasEntity extends BossEntity implements GeoEntity {

    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(NicholasEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(NicholasEntity.class,
                    EntityDataSerializers.INT);

    /** Hit-candidate gather radius (blizzard 8 + arm reach). */
    private static final double HIT_RANGE = 20.0;

    private final WinterNicholasFight fight = new WinterNicholasFight();
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private Move shownMove = Move.IDLE;
    private int seq;
    private float lockYaw;
    private int lastMovedTick = -100;

    public NicholasEntity(EntityType<? extends Monster> type,
                          Level level) {
        super(type, level, Kind.NICHOLAS);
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
        // Two controllers alternate by sequence parity so a
        // repeated clip restarts (Kagachi pattern).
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
        // Specification: report post-armour damage to receive();
        // roar-window hits build toward the interrupt, stagger
        // multiplies by 1.5. Skipped inside the vanilla i-frame
        // window (those hits are mostly refused) so pressure is
        // not double-counted -- simplification.
        if (!level().isClientSide && isAlive() && amount > 0
                && !isInvulnerableTo(source)
                && !isAllyImmuneTo(source)
                && invulnerableTime <= 10) {
            float mitigated = getDamageAfterMagicAbsorb(source,
                    getDamageAfterArmorAbsorb(source, amount));
            if (mitigated > 0) {
                Incoming in = fight.receive(mitigated);
                applied = (float) (amount * (in.damage() / mitigated));
                if (in.interrupted()
                        && level() instanceof ServerLevel server) {
                    server.playSound(null, blockPosition(),
                            SoundEvents.RAVAGER_STUNNED,
                            SoundSource.HOSTILE, 2.0F, 0.6F);
                    server.sendParticles(ParticleTypes.SNOWFLAKE,
                            getX(), getY() + 8.0, getZ(),
                            80, 2.0, 2.0, 2.0, 0.1);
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
        if (t instanceof Player && isAlliedSummon()) {
            return null;
        }
        return t;
    }

    private float yawTo(Entity e) {
        return (float) Math.toDegrees(Math.atan2(
                -(e.getX() - getX()), e.getZ() - getZ()));
    }

    /** Feet-relative position in Nicholas's local frame (+Z ahead). */
    private Vec local(Entity e, float yaw) {
        return Vec.local(new Vec(e.getX() - getX(), e.getY() - getY(),
                e.getZ() - getZ()), yaw);
    }

    /** Who the clips may hit this tick: visible non-creative
     *  players, plus a non-player current target (e.g. an allied
     *  Silvary golem). Allied summons hit hostile mobs only. */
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
        if (level().isClientSide || !isAlive()) {
            return;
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
                // A move just started: face the target, then hold
                // the heading until free() (specification).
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
            // MOD-side pathing (specification). Out of sight: keep
            // closing in so he does not freeze behind a pillar.
            if (tickCount % 10 == 0 || getNavigation().isDone()) {
                if (!getNavigation().moveTo(primary, 1.0)) {
                    getMoveControl().setWantedPosition(primary.getX(),
                            primary.getY(), primary.getZ(), 1.0);
                }
            }
        }
        // Idle without a target: navigation is left alone.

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
            // Combo / repeated pulses must each land.
            victim.invulnerableTime = 0;
            if (victim.hurt(server.damageSources().mobAttack(this),
                    (float) hit.damage())) {
                if (hit.slowTicks() > 0) {
                    victim.addEffect(new MobEffectInstance(
                            MobEffects.MOVEMENT_SLOWDOWN,
                            hit.slowTicks(), 1));
                }
                server.sendParticles(hit.source()
                                == WinterNicholasFight.Part.WIND
                                || hit.source()
                                == WinterNicholasFight.Part.ICE
                                ? ParticleTypes.SNOWFLAKE
                                : ParticleTypes.CRIT,
                        victim.getX(), victim.getY() + 1.0,
                        victim.getZ(), 14, 0.4, 0.4, 0.4, 0.1);
            }
        }
        effects(server, frame, yaw);
    }

    private void playMoveSound(ServerLevel server, Move move) {
        switch (move) {
            case RIGHT, LEFT, COMBO -> server.playSound(null,
                    blockPosition(), SoundEvents.RAVAGER_ATTACK,
                    SoundSource.HOSTILE, 1.6F, 0.6F);
            case SLAM, STOMP -> server.playSound(null,
                    blockPosition(), SoundEvents.RAVAGER_STEP,
                    SoundSource.HOSTILE, 1.6F, 0.5F);
            case BLIZZARD -> server.playSound(null, blockPosition(),
                    SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE,
                    2.0F, 0.7F);
            default -> { }
        }
    }

    /** Local (+Z ahead) to world offset; inverse of Vec.local. */
    private Vec3 world(double lx, double lz, float yaw) {
        double r = Math.toRadians(yaw);
        double c = Math.cos(r);
        double s = Math.sin(r);
        return new Vec3(getX() + lx * c - lz * s, getY(),
                getZ() + lx * s + lz * c);
    }

    private void ring(ServerLevel server, Vec3 centre, double radius,
                      ParticleOptions particle, int points) {
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            server.sendParticles(particle,
                    centre.x + Math.cos(a) * radius, centre.y + 0.2,
                    centre.z + Math.sin(a) * radius,
                    1, 0.1, 0.1, 0.1, 0.01);
        }
    }

    /** Shockwave rings / blizzard / roar cue (MOD-side visuals;
     *  judgement stays in WinterNicholasFight). */
    private void effects(ServerLevel server, Frame frame, float yaw) {
        Move m = frame.move();
        int age = frame.age();
        if (frame.waveRadius() >= 0) {
            Vec3 centre = m == Move.SLAM
                    ? world(0.0, 65 / 16.0, yaw)
                    : world(-1.5, -0.375, yaw);
            if ((m == Move.SLAM && age == 25)
                    || (m == Move.STOMP && age == 22)) {
                server.playSound(null, blockPosition(),
                        SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE,
                        1.4F, 0.6F);
            }
            ring(server, centre, Math.max(0.3, frame.waveRadius()),
                    ParticleTypes.SNOWFLAKE, 32);
        }
        if (m == Move.BLIZZARD) {
            if (frame.interruptible() && age % 3 == 0) {
                // Roar window: interrupt cue around the head.
                server.sendParticles(ParticleTypes.ENCHANTED_HIT,
                        getX(), getY() + 10.0, getZ(),
                        10, 1.2, 0.8, 1.2, 0.05);
            }
            if (age == 45 || age == 57 || age == 69) {
                server.playSound(null, blockPosition(),
                        SoundEvents.POWDER_SNOW_BREAK,
                        SoundSource.HOSTILE, 2.0F, 0.5F);
                ring(server, position(), WinterNicholasFight.STORM_RANGE,
                        ParticleTypes.SNOWFLAKE, 64);
                server.sendParticles(ParticleTypes.SNOWFLAKE,
                        getX(), getY() + 3.0, getZ(),
                        120, 5.0, 2.5, 5.0, 0.15);
            }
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
