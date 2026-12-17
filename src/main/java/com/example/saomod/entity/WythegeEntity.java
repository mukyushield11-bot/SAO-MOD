package com.example.saomod.entity;

import com.example.saomod.entity.wythege.SaoWeaponBridge;
import com.example.saomod.entity.wythege.WythegeFight;
import com.example.saomod.entity.wythege.WythegeFight.Impact;
import com.example.saomod.entity.wythege.WythegeFight.Move;
import com.example.saomod.entity.wythege.WythegeFight.Point;
import com.example.saomod.entity.wythege.WythegeFight.Pose;
import com.example.saomod.entity.wythege.WythegeFight.State;
import com.example.saomod.entity.wythege.WythegeFight.Target;
import com.example.saomod.entity.wythege.WythegeFight.Update;
import com.example.saomod.entity.wythege.WythegeFight.Vec;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * fix540: Wythege the Hippocampus, floor-4 boss, from the
 * Wythege-01 GeckoLib model (2,154 cubes, 54 bones, ~11.1
 * blocks tall, ~20 long incl. tail; replaces the catalog kit
 * boss 水門の番人ネロ for this floor, whose catalog entry stays).
 *
 * <p>The fight follows the Wythege-01 specification via the
 * supplied server logic (WythegeFight/WythegePose/
 * SaoWeaponBridge, unmodified except package): HP 3000 in
 * 6 bars of 500 (breaking a bar staggers it), rapier/lance
 * hits x1.5 (weapon affinity, classified from the attacker's
 * main-hand stack; guns/magic/other x1), rotation of inflow
 * (water jet 9) / wave (13) / tail (16) / surge (geysers 12)
 * / charge (18), defeat clip. All numbers are the
 * specification's placeholders. Entity health is kept equal
 * to fight.hp() so the existing HP gauge shows the total;
 * the 6-bar client gauge from the README is not wired yet
 * (visual change, needs a preview first).
 *
 * <p>Charge root motion: during CHARGE the entity stays at
 * the start point (render basis per README) and is moved to
 * the root end point when the move ends or is interrupted by
 * stagger/defeat. The hitbox therefore stays at the charge
 * start while the model lunges (provisional, Taurus style).
 */
public class WythegeEntity extends BossEntity implements GeoEntity {

    public static final String ID = "wythege";

    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(WythegeEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(WythegeEntity.class,
                    EntityDataSerializers.INT);

    private final WythegeFight fight = new WythegeFight();
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private Move prevMove = Move.IDLE;
    private State lastState;
    private int seq;
    private boolean engaged;
    private int dyingTicks = -1;
    private DamageSource deathSource;

    public WythegeEntity(EntityType<? extends Monster> type,
                         Level level) {
        super(type, level, Kind.WYTHEGE);
        this.xpReward = 700;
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
        // Weapon affinity: classify the actual attacking stack
        // (attacker's main hand; guns/magic/fall = OTHER x1).
        ItemStack stack = source.getEntity() instanceof LivingEntity attacker
                && source.getDirectEntity() == attacker
                ? attacker.getMainHandItem() : ItemStack.EMPTY;
        int barsBefore = fight.remaining();
        double applied = SaoWeaponBridge.hit(fight, stack, mitigated);
        if (applied <= 0) {
            return false;
        }
        // Charge interrupted by stagger/defeat: inherit the
        // root position reached so far (README 5).
        if ((fight.remaining() < barsBefore || fight.hp() <= 0)
                && lastState != null
                && lastState.move() == Move.CHARGE) {
            Vec root = lastState.point(Point.ROOT);
            moveTo(root.x(), root.y(), root.z(),
                    getYRot(), getXRot());
        }
        invulnerableTime = 20;
        hurtTime = 10;
        hurtDuration = 10;
        if (source.getEntity() instanceof LivingEntity attacker) {
            setLastHurtByMob(attacker);
            if (attacker instanceof Player player
                    && !player.isCreative()
                    && !player.isSpectator()) {
                setTarget(player);
                engaged = true;
            }
        }
        level().playSound(null, blockPosition(),
                SoundEvents.HORSE_HURT, SoundSource.HOSTILE,
                1.8F, 0.7F);
        if (fight.hp() <= 0) {
            // Lethal: play the defeat clip first, then die for
            // real (see tick). Health pinned at 1 so vanilla
            // death does not fire early.
            dyingTicks = 0;
            deathSource = source;
            setHealth(1.0F);
            getNavigation().stop();
            syncMove(Move.DEFEAT);
        } else {
            setHealth((float) fight.hp());
        }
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

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        ServerLevel server = (ServerLevel) level();
        if (dyingTicks >= 0) {
            // Defeat clip (74 ticks), then the real death.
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
                return; // idle until engagement
            }
        }
        // Walk toward the target between moves; the logic
        // decides IDLE vs WALK from this flag and fixes the
        // pose (position + facing) during every move.
        boolean wantWalk = target != null && target.isAlive()
                && distanceToSqr(target) > 12.0 * 12.0;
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
        State before = lastState;
        Update update = fight.tick(
                new Pose(new Vec(getX(), getY(), getZ()), getYRot()),
                targets);
        State state = update.state();
        // Charge finished naturally: move the entity to the
        // root end point (README 5).
        if (before != null && before.move() == Move.CHARGE
                && state.move() != Move.CHARGE) {
            State end = new State(before.hp(), before.clock(),
                    Move.CHARGE, Move.CHARGE.duration,
                    before.pose());
            Vec root = end.point(Point.ROOT);
            moveTo(root.x(), root.y(), root.z(),
                    getYRot(), getXRot());
        }
        lastState = state;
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
            victim.invulnerableTime = 0;
            victim.hurt(server.damageSources().mobAttack(this),
                    hit.damage());
        }
        effects(server, state);
    }

    private void playMoveSound(ServerLevel server, Move move) {
        switch (move) {
            case INFLOW -> server.playSound(null, blockPosition(),
                    SoundEvents.BUCKET_FILL, SoundSource.HOSTILE,
                    2.0F, 0.6F);
            case WAVE, SURGE -> server.playSound(null,
                    blockPosition(), SoundEvents.GENERIC_SPLASH,
                    SoundSource.HOSTILE, 2.0F, 0.7F);
            case CHARGE -> server.playSound(null, blockPosition(),
                    SoundEvents.HORSE_GALLOP, SoundSource.HOSTILE,
                    2.0F, 0.8F);
            case TAIL -> server.playSound(null, blockPosition(),
                    SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.HOSTILE, 2.0F, 0.6F);
            case STAGGER -> server.playSound(null, blockPosition(),
                    SoundEvents.HORSE_HURT, SoundSource.HOSTILE,
                    2.0F, 0.6F);
            case DEFEAT -> server.playSound(null, blockPosition(),
                    SoundEvents.HORSE_DEATH, SoundSource.HOSTILE,
                    2.0F, 0.6F);
            default -> { }
        }
    }

    /** Water particles (MOD-side; judgement stays in
     *  WythegeFight). */
    private void effects(ServerLevel server, State state) {
        switch (state.move()) {
            case INFLOW -> {
                if (state.frame() >= Move.INFLOW.first
                        && state.frame() <= Move.INFLOW.last) {
                    for (int j = 1; j <= 8; j++) {
                        Vec q = state.beam(j / 8.0);
                        server.sendParticles(
                                ParticleTypes.SPLASH,
                                q.x(), q.y(), q.z(),
                                3, 0.25, 0.25, 0.25, 0.02);
                    }
                }
            }
            case WAVE -> {
                double r = state.waveRadius();
                if (r > 0) {
                    Vec c = state.waveCenter();
                    for (int i = 0; i < 32; i++) {
                        double a = Math.PI * 2 * i / 32;
                        server.sendParticles(
                                ParticleTypes.SPLASH,
                                c.x() + Math.cos(a) * r, c.y() + 0.4,
                                c.z() + Math.sin(a) * r,
                                1, 0.15, 0.35, 0.15, 0.02);
                    }
                }
            }
            case SURGE -> {
                if (state.frame() >= Move.SURGE.first
                        && state.frame() <= Move.SURGE.last) {
                    Vec q = state.jet((state.frame() - 32) / 8);
                    server.sendParticles(ParticleTypes.SPLASH,
                            q.x(), q.y() + 4.0, q.z(),
                            24, 0.8, 3.5, 0.8, 0.05);
                }
            }
            case CHARGE -> {
                if (state.frame() % 2 == 0) {
                    Vec chest = state.point(Point.CHEST);
                    server.sendParticles(ParticleTypes.CLOUD,
                            chest.x(), getY() + 0.4, chest.z(),
                            6, 1.2, 0.3, 1.2, 0.04);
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
