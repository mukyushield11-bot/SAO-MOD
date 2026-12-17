package com.example.saomod.entity;

import com.example.saomod.entity.kagachi.KagachiFight;
import com.example.saomod.entity.kagachi.KagachiFight.Hit;
import com.example.saomod.entity.kagachi.KagachiFight.Input;
import com.example.saomod.entity.kagachi.KagachiFight.Move;
import com.example.saomod.entity.kagachi.KagachiFight.Pos;
import com.example.saomod.entity.kagachi.KagachiFight.Step;
import com.example.saomod.entity.kagachi.KagachiFight.Target;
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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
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
 * fix533: Kagachi the Samurai Lord, floor-10 boss, replaced by
 * the Kagachi-01 GeckoLib model (2,314 cubes, 34 bones, ~9.5
 * blocks to the horn tips; the old BossModel/BossSpriteData
 * model is deleted). Entity id, stats (HP 420 / attack 22 /
 * speed 0.34), katana drop, Col payout and floor progression
 * stay with the BossEntity base.
 *
 * <p>The fight follows the Kagachi-01 specification via the
 * supplied server logic (KagachiFight/BladePaths, unmodified
 * except package): twin-blade sweep / cross / spin / flurry /
 * rush / leap, chosen by distance and how surrounded he is,
 * facing fixed during a move, blade-trajectory judgement per
 * hand, one hit per strike per target. Damage numbers are the
 * specification's placeholders (sweep 9x2, cross 16, spin 8x2,
 * flurry 6x4, rush 14, leap 19). This class is the world
 * wiring: visible targets, applying Step.requestedDelta()
 * with collision (leap Y driven by the logic, gravity held
 * off mid-leap), blocked detection for the next input, hit
 * damage/knockback (i-frames cleared so multi-strike moves
 * land every strike, per the specification), animation sync
 * and particles/sounds. No hurt/death clips were supplied, so
 * death is the vanilla fall-over.
 */
public class KagachiEntity extends BossEntity implements GeoEntity {

    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(KagachiEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(KagachiEntity.class,
                    EntityDataSerializers.INT);

    private final KagachiFight fight;
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private Move prevMove = Move.IDLE;
    private int seq;
    private boolean blockedNext;
    private Vec3 lastPos;
    private double lastRequested;

    public KagachiEntity(EntityType<? extends Monster> type,
                         Level level) {
        super(type, level, Kind.KAGACHI);
        this.fight = new KagachiFight(random.nextLong());
        this.xpReward = 500;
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
            out[m.ordinal()] = m.attack()
                    ? RawAnimation.begin().thenPlay(m.clip())
                    : RawAnimation.begin().thenLoop(m.clip());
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
        boolean accepted = super.hurt(source, amount);
        if (accepted && !level().isClientSide && isAlive()
                && source.getEntity() instanceof Player player
                && !player.isCreative() && !player.isSpectator()) {
            setTarget(player);
        }
        return accepted;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier,
                                   DamageSource source) {
        return false; // leap landings are his own move
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        ServerLevel server = (ServerLevel) level();
        // Blocked = last tick's requested horizontal move was
        // mostly refused by collision.
        boolean blocked = blockedNext;
        blockedNext = false;
        if (lastPos != null && lastRequested > 0.05) {
            double moved = Math.hypot(getX() - lastPos.x,
                    getZ() - lastPos.z);
            blocked = moved < lastRequested * 0.3;
        }
        List<Target> targets = new ArrayList<>();
        for (Player p : server.players()) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && p.distanceToSqr(this) < 48.0 * 48.0
                    && hasLineOfSight(p)) {
                targets.add(new Target(p.getUUID(),
                        new Pos(p.getX(), p.getY(), p.getZ())));
            }
        }
        lastPos = position();
        Step step = fight.tick(new Input(
                new Pos(getX(), getY(), getZ()),
                onGround(), blocked, targets));
        if (step.move() != prevMove) {
            seq++;
            playMoveSound(server, step.move());
        }
        prevMove = step.move();
        entityData.set(DATA_MOVE, step.move().ordinal());
        entityData.set(DATA_SEQ, seq);

        Pos facing = step.facing();
        if (facing.range() > 1.0e-6) {
            float yaw = (float) Math.toDegrees(
                    Math.atan2(-facing.x(), facing.z()));
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }
        Pos delta = step.requestedDelta();
        lastRequested = Math.hypot(delta.x(), delta.z());
        if (lastRequested > 1.0e-9 || Math.abs(delta.y()) > 1.0e-9) {
            move(MoverType.SELF,
                    new Vec3(delta.x(), delta.y(), delta.z()));
        }
        if (step.move() == Move.LEAP && step.tick() > 8
                && step.tick() < 28) {
            // The logic drives leap height; hold gravity off so
            // the arc and the tick-28 landing stay as specified.
            setDeltaMovement(getDeltaMovement().x, 0.0,
                    getDeltaMovement().z);
        }
        for (Hit hit : step.hits()) {
            Player victim = server.getPlayerByUUID(hit.id());
            if (victim == null || !victim.isAlive()
                    || victim.isCreative() || victim.isSpectator()) {
                continue;
            }
            // Multi-strike moves must land every strike.
            victim.invulnerableTime = 0;
            if (victim.hurt(server.damageSources().mobAttack(this),
                    hit.damage())) {
                Vec3 dir = victim.position().subtract(position());
                if (dir.lengthSqr() > 0.01) {
                    victim.setDeltaMovement(
                            new Vec3(dir.x, 0, dir.z).normalize()
                                    .scale(hit.knockback() * 0.45)
                                    .add(0, 0.35, 0));
                    victim.hurtMarked = true;
                }
                server.sendParticles(ParticleTypes.CRIT,
                        victim.getX(), victim.getY() + 1.0,
                        victim.getZ(), 14, 0.4, 0.4, 0.4, 0.1);
            }
        }
        effects(server, step);
    }

    private void playMoveSound(ServerLevel server, Move move) {
        switch (move) {
            case SWEEP, CROSS, SPIN, FLURRY -> server.playSound(
                    null, blockPosition(),
                    SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.HOSTILE, 1.6F, 0.55F);
            case RUSH -> server.playSound(null, blockPosition(),
                    SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE,
                    1.4F, 0.8F);
            case LEAP -> server.playSound(null, blockPosition(),
                    SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE,
                    1.6F, 0.9F);
            default -> { }
        }
    }

    /** Blade-trail / landing particles (MOD-side; judgement
     *  stays in KagachiFight). Right blade purple, left orange,
     *  as in the supplied preview. */
    private void effects(ServerLevel server, Step step) {
        if (step.pulse() && step.move() != Move.LEAP) {
            float rad = getYRot() * (float) Math.PI / 180.0F;
            Vec3 fwd = new Vec3(-Math.sin(rad), 0, Math.cos(rad));
            Vec3 side = new Vec3(fwd.z, 0, -fwd.x);
            for (int hand = 0; hand < 2; hand++) {
                Vec3 at = position().add(fwd.scale(3.2))
                        .add(side.scale(hand == 0 ? 1.6 : -1.6))
                        .add(0, 3.2, 0);
                server.sendParticles(hand == 0
                                ? ParticleTypes.PORTAL
                                : ParticleTypes.FLAME,
                        at.x, at.y, at.z, 8, 0.7, 0.7, 0.7, 0.02);
            }
        }
        if (step.move() == Move.LEAP && step.tick() == 28) {
            float rad = getYRot() * (float) Math.PI / 180.0F;
            Vec3 centre = position().add(
                    -Math.sin(rad) * 5.5, 0.2, Math.cos(rad) * 5.5);
            server.playSound(null, blockPosition(),
                    SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE,
                    1.6F, 0.6F);
            for (int i = 0; i < 48; i++) {
                double a = Math.PI * 2 * i / 48;
                server.sendParticles(ParticleTypes.CLOUD,
                        centre.x + Math.cos(a) * 6.2, centre.y,
                        centre.z + Math.sin(a) * 6.2,
                        2, 0.2, 0.15, 0.2, 0.03);
            }
            server.sendParticles(ParticleTypes.CRIT, centre.x,
                    centre.y + 0.5, centre.z, 40, 2.5, 0.4, 2.5, 0.1);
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
