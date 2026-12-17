package com.example.saomod.entity;

import com.example.saomod.entity.nerius.NeriusFight;
import com.example.saomod.entity.nerius.NeriusFight.Impact;
import com.example.saomod.entity.nerius.NeriusFight.Move;
import com.example.saomod.entity.nerius.NeriusFight.Pose;
import com.example.saomod.entity.nerius.NeriusFight.State;
import com.example.saomod.entity.nerius.NeriusFight.Target;
import com.example.saomod.entity.nerius.NeriusFight.Update;
import com.example.saomod.entity.nerius.NeriusFight.Vec;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * fix539: Nerius the Evil Treant, floor-3 boss, from the
 * Nerius-02 GeckoLib model (2,965 cubes, 93 bones, ~14.2
 * blocks tall, ~17.5 wide; replaces the catalog kit boss
 * 千枝の老王オルム for this floor, whose catalog entry stays).
 *
 * <p>The fight follows the Nerius-02 specification via the
 * supplied server logic (NeriusFight/NeriusPose, unmodified
 * except package): opening wide-area poison bloom (radius 12,
 * every 200 ticks, 150 at half HP), then slam / poison-fruit
 * rain / sweep / frontal mist in rotation (slam/sweep
 * alternating faster in the second half), stagger on a hit of
 * 1/8 max HP or more (not during bloom), defeat collapse.
 * Numbers are the specification's placeholders (HP 2000,
 * slam 18, sweep 14, poison 60 ticks refreshed every 10).
 * This class is the world wiring: the fight only starts once
 * a player is targeted (the opening bloom is "on engagement"
 * per the specification), root-walk steering toward the
 * target between moves, facing fixed during moves (the logic
 * fixes the pose), impact damage/poison, animation sync and
 * particles/sounds. The defeat clip (76 ticks) plays before
 * the real death so drops / floor progression still happen.
 */
public class NeriusEntity extends BossEntity implements GeoEntity {

    public static final String ID = "nerius";

    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(NeriusEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(NeriusEntity.class,
                    EntityDataSerializers.INT);

    private final NeriusFight fight = new NeriusFight();
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private Move prevMove = Move.IDLE;
    private int seq;
    private boolean engaged;
    private int dyingTicks = -1;
    private DamageSource deathSource;

    public NeriusEntity(EntityType<? extends Monster> type,
                        Level level) {
        super(type, level, Kind.NERIUS);
        this.xpReward = 600;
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
            out[m.ordinal()] = switch (m) {
                case IDLE, WALK -> RawAnimation.begin()
                        .thenLoop(m.clip());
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
        for (int i = 0; i < 2; i++) {
            final int parity = i;
            controllers.add(new AnimationController<>(this,
                    "motion" + i, 2, state -> {
                        if ((getSeq() & 1) != parity) {
                            return PlayState.STOP;
                        }
                        state.setAndContinue(
                                ANIMS[getMoveOrdinal()]);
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
        if (dyingTicks >= 0) {
            return false; // defeat clip playing, already beaten
        }
        if (!level().isClientSide && isAlive() && amount > 0
                && !isInvulnerableTo(source)
                && invulnerableTime <= 10) {
            float mitigated = getDamageAfterMagicAbsorb(source,
                    getDamageAfterArmorAbsorb(source, amount));
            if (mitigated > 0) {
                // Stagger / defeat state in the shared fight;
                // entity health below stays the displayed HP.
                fight.hurt(Math.max(1, Math.round(mitigated)));
                if (getHealth() - mitigated <= 0) {
                    // Lethal: play the defeat clip first, then
                    // die for real (see tick). Health is pinned
                    // at 1 so vanilla death does not fire early.
                    dyingTicks = 0;
                    deathSource = source;
                    setHealth(1.0F);
                    getNavigation().stop();
                    syncMove(Move.DEFEAT);
                    return true;
                }
            }
        }
        boolean accepted = super.hurt(source, amount);
        if (accepted && !level().isClientSide && isAlive()
                && source.getEntity() instanceof Player player
                && !player.isCreative() && !player.isSpectator()) {
            setTarget(player);
            engaged = true;
        }
        return accepted;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier,
                                   DamageSource source) {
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

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        ServerLevel server = (ServerLevel) level();
        if (dyingTicks >= 0) {
            // Defeat clip (76 ticks), then the real death.
            setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
            if (++dyingTicks >= Move.DEFEAT.duration) {
                dyingTicks = -1;
                setHealth(0.0F);
                die(deathSource != null ? deathSource
                        : server.damageSources().generic());
            }
            return;
        }
        LivingEntity target = getTarget();
        if (!engaged) {
            if (target instanceof Player p && p.isAlive()
                    && !p.isCreative() && !p.isSpectator()
                    && distanceToSqr(p) < 48.0 * 48.0) {
                engaged = true;
            } else {
                return; // idle until engagement (opening bloom)
            }
        }
        // Root-walk toward the target between moves; the logic
        // decides IDLE vs WALK from this flag and fixes the
        // pose (position + facing) during every move.
        boolean wantWalk = target != null && target.isAlive()
                && distanceToSqr(target) > 10.0 * 10.0;
        fight.walking(wantWalk);
        List<Target> targets = new ArrayList<>();
        for (Player p : server.players()) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && p.distanceToSqr(this) < 48.0 * 48.0
                    && hasLineOfSight(p)) {
                targets.add(new Target(p.getUUID(),
                        new Vec(p.getX(), p.getY(), p.getZ())));
            }
        }
        Update update = fight.tick(
                new Pose(new Vec(getX(), getY(), getZ()), getYRot()),
                targets);
        State state = update.state();
        if (state.move() != prevMove) {
            playMoveSound(server, state.move());
        }
        syncMove(state.move());

        boolean free = state.move() == Move.IDLE
                || state.move() == Move.WALK;
        if (free && target != null && target.isAlive()) {
            double dx = target.getX() - getX();
            double dz = target.getZ() - getZ();
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
            if (wantWalk && tickCount % 20 == 0) {
                getNavigation().moveTo(target, 1.0);
            }
        } else if (!free) {
            getNavigation().stop();
            setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
        }
        for (Impact hit : update.impacts()) {
            Player victim = server.getPlayerByUUID(hit.target());
            if (victim == null || !victim.isAlive()
                    || victim.isCreative() || victim.isSpectator()) {
                continue;
            }
            if (hit.damage() > 0) {
                victim.invulnerableTime = 0;
                victim.hurt(server.damageSources().mobAttack(this),
                        hit.damage());
            }
            if (hit.poisonTicks() > 0) {
                victim.addEffect(new MobEffectInstance(
                        MobEffects.POISON, hit.poisonTicks(), 0));
            }
        }
        effects(server, state);
    }

    private void playMoveSound(ServerLevel server, Move move) {
        switch (move) {
            case BLOOM -> server.playSound(null, blockPosition(),
                    SoundEvents.SPORE_BLOSSOM_BREAK,
                    SoundSource.HOSTILE, 2.0F, 0.6F);
            case SLAM, SWEEP -> server.playSound(null,
                    blockPosition(), SoundEvents.RAVAGER_ATTACK,
                    SoundSource.HOSTILE, 1.8F, 0.6F);
            case RAIN -> server.playSound(null, blockPosition(),
                    SoundEvents.SPORE_BLOSSOM_FALL,
                    SoundSource.HOSTILE, 1.6F, 0.8F);
            case MIST -> server.playSound(null, blockPosition(),
                    SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.HOSTILE, 1.6F, 0.7F);
            case STAGGER -> server.playSound(null, blockPosition(),
                    SoundEvents.RAVAGER_HURT, SoundSource.HOSTILE,
                    1.8F, 0.7F);
            case DEFEAT -> server.playSound(null, blockPosition(),
                    SoundEvents.RAVAGER_DEATH, SoundSource.HOSTILE,
                    2.0F, 0.6F);
            default -> { }
        }
    }

    /** Poison / impact particles (MOD-side; judgement stays
     *  in NeriusFight). */
    private void effects(ServerLevel server, State state) {
        switch (state.move()) {
            case BLOOM -> {
                double r = state.radius();
                if (r > 0 && state.frame() % 2 == 0) {
                    for (int i = 0; i < 24; i++) {
                        double a = Math.PI * 2 * i / 24
                                + state.frame() * 0.05;
                        server.sendParticles(
                                ParticleTypes.SPORE_BLOSSOM_AIR,
                                getX() + Math.cos(a) * r, getY() + 0.4,
                                getZ() + Math.sin(a) * r,
                                1, 0.2, 0.3, 0.2, 0.01);
                    }
                    for (Vec flower : List.of(
                            state.point(NeriusFight.Point.FLOWER_1),
                            state.point(NeriusFight.Point.FLOWER_2),
                            state.point(NeriusFight.Point.FLOWER_3),
                            state.point(NeriusFight.Point.FLOWER_4),
                            state.point(NeriusFight.Point.FLOWER_5),
                            state.point(NeriusFight.Point.FLOWER_6))) {
                        server.sendParticles(ParticleTypes.MYCELIUM,
                                flower.x(), flower.y(), flower.z(),
                                3, 0.4, 0.4, 0.4, 0.02);
                    }
                }
            }
            case RAIN -> {
                if (state.frame() >= Move.RAIN.first
                        && state.frame() % 3 == 0) {
                    for (Vec pool : state.pools()) {
                        server.sendParticles(
                                ParticleTypes.FALLING_SPORE_BLOSSOM,
                                pool.x(), getY() + 6.0, pool.z(),
                                4, 1.2, 0.5, 1.2, 0.02);
                        server.sendParticles(ParticleTypes.MYCELIUM,
                                pool.x(), getY() + 0.3, pool.z(),
                                3, 1.4, 0.2, 1.4, 0.01);
                    }
                }
            }
            case MIST -> {
                if (state.frame() >= Move.MIST.first
                        && state.frame() % 2 == 0) {
                    float rad = getYRot() * (float) Math.PI / 180.0F;
                    double fx = -Math.sin(rad);
                    double fz = Math.cos(rad);
                    for (Vec vent : state.vents()) {
                        server.sendParticles(ParticleTypes.MYCELIUM,
                                vent.x() + fx * 3.0, vent.y(),
                                vent.z() + fz * 3.0,
                                6, 1.0, 0.6, 1.0, 0.03);
                    }
                }
            }
            case SLAM -> {
                if (state.frame() == Move.SLAM.first) {
                    server.playSound(null, blockPosition(),
                            SoundEvents.GENERIC_EXPLODE,
                            SoundSource.HOSTILE, 1.6F, 0.6F);
                    Vec hand = state.point(
                            NeriusFight.Point.RIGHT_HAND);
                    server.sendParticles(ParticleTypes.CLOUD,
                            hand.x(), getY() + 0.3, hand.z(),
                            40, 2.5, 0.3, 2.5, 0.08);
                }
            }
            default -> { }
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
