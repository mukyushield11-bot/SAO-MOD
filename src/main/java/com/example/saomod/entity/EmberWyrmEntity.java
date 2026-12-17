package com.example.saomod.entity;

import com.example.saomod.entity.ember.EmberFight;
import com.example.saomod.entity.ember.EmberFight.Blast;
import com.example.saomod.entity.ember.EmberFight.Damage;
import com.example.saomod.entity.ember.EmberFight.Event;
import com.example.saomod.entity.ember.EmberFight.Eyes;
import com.example.saomod.entity.ember.EmberFight.Fireball;
import com.example.saomod.entity.ember.EmberFight.Flame;
import com.example.saomod.entity.ember.EmberFight.Frame;
import com.example.saomod.entity.ember.EmberFight.Move;
import com.example.saomod.entity.ember.EmberFight.Player;
import com.example.saomod.entity.ember.EmberFight.Shatter;
import com.example.saomod.entity.ember.EmberFight.Stun;
import com.example.saomod.entity.ember.EmberFight.Vec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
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
 * fix544: Agiela the Igneous Wyrm, floor-7 boss, from the
 * EmberWyrm-02 GeckoLib model (3,186 cubes, 47 bones, 12.5
 * blocks long, head top 5.0, wingspan ~16.64; replaces the
 * catalog kit boss 朧月の剣鬼シグレ for this floor, whose
 * catalog entry stays). Entity id ember_wyrm per the ZIP.
 *
 * <p>The fight follows the EmberWyrm-02 specification via the
 * supplied server logic (EmberFight/CastPoints/EmberSettings,
 * unmodified except package) at the default 2x motion speed:
 * HP 2400 in 3 bars of 800; rotation roar / gaze / breath /
 * breath. Gaze stuns participants of SAO level (vanilla
 * experience level, as shown by the HP HUD) 20 or below for
 * 1 s when visible, in front within 40 degrees and 14 blocks.
 * Breath judges 7 flame cones of 8 damage. First dropping to
 * one bar (800 HP) triggers cataclysm instead of death: HP
 * floors at 1, the wyrm is invulnerable through takeoff,
 * fireball and the 80-damage blast to every participant
 * (no distance/cover/level exclusion), then lands and can be
 * finished. Defeat plays the clip, shatters into green/white
 * particles (host approximation; no SAO Shatter in repo),
 * then dies for real. All numbers are the specification's
 * placeholders. Entity health is kept equal to fight.hp() so
 * the existing HP gauge shows the total; no 3-bar client
 * gauge is wired (visual change, needs a preview first).
 *
 * <p>Host connections (provisional): participants are living
 * non-creative players within 48 blocks; chest position is
 * feet + 1.2, converted to boss-local axes (+Z forward);
 * visible is line of sight. Facing turns toward the target
 * only while idle and is fixed during attacks (README).
 * Stun is connected as strong slowness for its duration
 * (attack rejection while stunned is in EmberFight). The
 * single 6.0x5.5 hitbox is provisional body-only; the ZIP
 * suggests split part hitboxes later. Fight state resets on
 * reload (same as the other ZIP bosses).
 */
public class EmberWyrmEntity extends BossEntity implements GeoEntity {

    public static final String ID = "ember_wyrm";

    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(EmberWyrmEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(EmberWyrmEntity.class,
                    EntityDataSerializers.INT);

    private static final DustParticleOptions GREEN_SHARD =
            new DustParticleOptions(new Vector3f(0.25F, 0.95F,
                    0.45F), 1.6F);
    private static final DustParticleOptions WHITE_SHARD =
            new DustParticleOptions(new Vector3f(1.0F, 1.0F,
                    1.0F), 1.6F);

    private final EmberFight fight = new EmberFight();
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private Move prevMove = Move.IDLE;
    private int seq;
    private boolean engaged;
    private DamageSource deathSource;

    public EmberWyrmEntity(EntityType<? extends Monster> type,
                           net.minecraft.world.level.Level level) {
        super(type, level, Kind.AGIELA);
        this.xpReward = 1000;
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
            out[m.ordinal()] = switch (m) {
                case IDLE -> RawAnimation.begin().thenLoop(m.clip());
                case DEFEAT -> RawAnimation.begin()
                        .thenPlayAndHold(m.clip());
                default -> RawAnimation.begin().thenPlay(m.clip());
            };
        }
        return out;
    }

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
        // Two controllers alternate by sequence parity so a
        // repeated clip restarts (Illfang/Gosilsa pattern).
        // Playback speed matches EmberFight speed (2x default).
        for (int i = 0; i < 2; i++) {
            final int parity = i;
            AnimationController<EmberWyrmEntity> controller =
                    new AnimationController<>(this,
                            "motion" + i, 2, state -> {
                                if ((getSeq() & 1) != parity) {
                                    return PlayState.STOP;
                                }
                                state.setAndContinue(
                                        ANIMS[getMoveOrdinal()]);
                                return PlayState.CONTINUE;
                            });
            controller.setAnimationSpeedHandler(
                    entity -> (double) entity.fight.speed());
            controllers.add(controller);
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // ---- AI / fight -------------------------------------------------

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                this, net.minecraft.world.entity.player.Player.class,
                10, true, false,
                target -> !isAlliedSummon()
                        && target instanceof
                                net.minecraft.world.entity.player.Player p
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
        if (fight.move() == Move.DEFEAT) {
            return false; // defeat clip playing, already beaten
        }
        if (level().isClientSide || !isAlive() || amount <= 0
                || isInvulnerableTo(source)
                || invulnerableTime > 10) {
            return super.hurt(source, amount);
        }
        float mitigated = getDamageAfterMagicAbsorb(source,
                getDamageAfterArmorAbsorb(source, amount));
        if (mitigated <= 0) {
            return false;
        }
        java.util.UUID attackerId = source.getEntity() != null
                ? source.getEntity().getUUID()
                : getUUID();
        double applied = fight.hit(attackerId, mitigated);
        if (applied <= 0) {
            return false; // cataclysm flight / stunned attacker
        }
        invulnerableTime = 20;
        hurtTime = 10;
        hurtDuration = 10;
        if (source.getEntity() instanceof LivingEntity attacker) {
            setLastHurtByMob(attacker);
            if (attacker instanceof
                    net.minecraft.world.entity.player.Player player
                    && !player.isCreative()
                    && !player.isSpectator()) {
                setTarget(player);
                engaged = true;
            }
        }
        level().playSound(null, blockPosition(),
                SoundEvents.ENDER_DRAGON_HURT, SoundSource.HOSTILE,
                2.0F, 0.8F);
        if (fight.hp() <= 0) {
            // Lethal: defeat clip first, then real death in
            // tick when the fight finishes. Health pinned at
            // 1 so vanilla death does not fire early.
            deathSource = source;
            setHealth(1.0F);
            getNavigation().stop();
        } else {
            setHealth((float) fight.hp());
        }
        syncMove(fight.move());
        return true;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier,
                                   DamageSource source) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    private void syncMove(Move move) {
        if (move != prevMove) {
            seq++;
        }
        prevMove = move;
        entityData.set(DATA_MOVE, move.ordinal());
        entityData.set(DATA_SEQ, seq);
    }

    /** World point to boss-local axes (root origin, +Z front). */
    private Vec toLocal(Vec3 world) {
        double yaw = Math.toRadians(getYRot());
        double dx = world.x - getX();
        double dy = world.y - getY();
        double dz = world.z - getZ();
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double lx = Math.cos(yaw);
        double lz = Math.sin(yaw);
        return new Vec(dx * lx + dz * lz, dy, dx * fx + dz * fz);
    }

    /** Boss-local point to world coordinates. */
    private Vec3 toWorld(Vec local) {
        double yaw = Math.toRadians(getYRot());
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double lx = Math.cos(yaw);
        double lz = Math.sin(yaw);
        return new Vec3(
                getX() + local.x() * lx + local.z() * fx,
                getY() + local.y(),
                getZ() + local.x() * lz + local.z() * fz);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        ServerLevel server = (ServerLevel) level();
        getNavigation().stop();
        setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
        if (!engaged) {
            LivingEntity target = getTarget();
            if (target instanceof
                    net.minecraft.world.entity.player.Player p
                    && p.isAlive() && !p.isCreative()
                    && !p.isSpectator()
                    && distanceToSqr(p) < 48.0 * 48.0) {
                engaged = true;
            } else {
                return; // idle until engagement
            }
        }
        // Face the target only while idle; facing is fixed
        // during attacks so cast points stay put (README).
        if (fight.move() == Move.IDLE) {
            LivingEntity target = getTarget();
            if (target != null && target.isAlive()) {
                double dx = target.getX() - getX();
                double dz = target.getZ() - getZ();
                float yaw = (float) Math.toDegrees(
                        Math.atan2(-dx, dz));
                setYRot(yaw);
                setYBodyRot(yaw);
                setYHeadRot(yaw);
            }
        }
        List<Player> participants = new ArrayList<>();
        for (net.minecraft.world.entity.player.Player p
                : server.players()) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && p.distanceToSqr(this) < 48.0 * 48.0) {
                Vec chest = toLocal(new Vec3(p.getX(),
                        p.getY() + 1.2, p.getZ()));
                participants.add(new Player(p.getUUID(),
                        p.experienceLevel, chest,
                        hasLineOfSight(p)));
            }
        }
        Frame frame = fight.tick(participants);
        if (frame.move() != prevMove) {
            playMoveSound(server, frame.move());
        }
        syncMove(frame.move());
        for (Event event : frame.events()) {
            handleEvent(server, event);
        }
        if (frame.finished()) {
            setHealth(0.0F);
            die(deathSource != null ? deathSource
                    : server.damageSources().generic());
        }
    }

    private void playMoveSound(ServerLevel server, Move move) {
        switch (move) {
            case ROAR, GAZE -> server.playSound(null,
                    blockPosition(),
                    SoundEvents.ENDER_DRAGON_GROWL,
                    SoundSource.HOSTILE, 2.5F, 0.7F);
            case BREATH -> server.playSound(null,
                    blockPosition(), SoundEvents.BLAZE_SHOOT,
                    SoundSource.HOSTILE, 2.5F, 0.6F);
            case CATACLYSM -> server.playSound(null,
                    blockPosition(),
                    SoundEvents.ENDER_DRAGON_FLAP,
                    SoundSource.HOSTILE, 2.5F, 0.7F);
            case DEFEAT -> server.playSound(null,
                    blockPosition(),
                    SoundEvents.ENDER_DRAGON_DEATH,
                    SoundSource.HOSTILE, 2.5F, 0.8F);
            default -> { }
        }
    }

    /** Event particles/damage (judgement stays in EmberFight). */
    private void handleEvent(ServerLevel server, Event event) {
        if (event instanceof Eyes eyes) {
            for (Vec eye : List.of(eyes.first(), eyes.second())) {
                Vec3 w = toWorld(eye);
                server.sendParticles(ParticleTypes.FLAME,
                        w.x, w.y, w.z, 12, 0.15, 0.15, 0.15, 0.01);
            }
        } else if (event instanceof Stun stun) {
            net.minecraft.world.entity.player.Player victim =
                    server.getPlayerByUUID(stun.target());
            if (victim != null && victim.isAlive()) {
                victim.addEffect(new MobEffectInstance(
                        MobEffects.MOVEMENT_SLOWDOWN,
                        stun.serverTicks(), 6), this);
                server.sendParticles(ParticleTypes.CRIT,
                        victim.getX(), victim.getY() + 1.6,
                        victim.getZ(), 16, 0.3, 0.3, 0.3, 0.05);
            }
        } else if (event instanceof Flame flame) {
            Vec3 mouth = toWorld(flame.mouth());
            Vec3 end = toWorld(flame.end());
            for (int i = 1; i <= 16; i++) {
                double t = i / 16.0;
                server.sendParticles(ParticleTypes.FLAME,
                        mouth.x + (end.x - mouth.x) * t,
                        mouth.y + (end.y - mouth.y) * t,
                        mouth.z + (end.z - mouth.z) * t,
                        4, 0.2 + t, 0.2 + t * 0.5, 0.2 + t, 0.02);
            }
        } else if (event instanceof Fireball ball) {
            Vec3 w = toWorld(ball.position());
            server.sendParticles(ParticleTypes.FLAME,
                    w.x, w.y, w.z, 24, 0.5, 0.5, 0.5, 0.03);
            server.sendParticles(ParticleTypes.LAVA,
                    w.x, w.y, w.z, 6, 0.4, 0.4, 0.4, 0.02);
            if (ball.launch()) {
                server.playSound(null, blockPosition(),
                        SoundEvents.BLAZE_SHOOT,
                        SoundSource.HOSTILE, 2.5F, 0.5F);
            }
        } else if (event instanceof Blast blast) {
            Vec3 w = toWorld(blast.impact());
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                    w.x, w.y, w.z, 1, 0.0, 0.0, 0.0, 0.0);
            server.sendParticles(ParticleTypes.FLAME,
                    w.x, w.y + 0.5, w.z, 120, 3.0, 1.5, 3.0, 0.08);
            server.playSound(null, blockPosition(),
                    SoundEvents.GENERIC_EXPLODE,
                    SoundSource.HOSTILE, 3.0F, 0.6F);
        } else if (event instanceof Damage damage) {
            net.minecraft.world.entity.player.Player victim =
                    server.getPlayerByUUID(damage.target());
            if (victim != null && victim.isAlive()
                    && !victim.isCreative()
                    && !victim.isSpectator()) {
                victim.invulnerableTime = 0;
                victim.hurt(server.damageSources()
                        .mobAttack(this), (float) damage.amount());
            }
        } else if (event instanceof Shatter) {
            // Green/white shards rising (host approximation;
            // SAO Shatter is not in this repo).
            for (int i = 0; i < 90; i++) {
                server.sendParticles(
                        i % 2 == 0 ? GREEN_SHARD : WHITE_SHARD,
                        getX() + (random.nextDouble() - 0.5) * 8.0,
                        getY() + random.nextDouble() * 4.0,
                        getZ() + (random.nextDouble() - 0.5) * 8.0,
                        1, 0.0, 0.35, 0.0, 0.06);
            }
        }
    }

    @Override
    public boolean canBeLeashed(
            net.minecraft.world.entity.player.Player player) {
        return false;
    }

    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        return false;
    }
}
