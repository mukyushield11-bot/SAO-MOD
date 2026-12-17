package com.example.saomod.entity;

import com.example.saomod.entity.fatal.FatalScytheFight;
import com.example.saomod.entity.fatal.FatalScytheFight.Cue;
import com.example.saomod.entity.fatal.FatalScytheFight.Hit;
import com.example.saomod.entity.fatal.FatalScytheFight.Input;
import com.example.saomod.entity.fatal.FatalScytheFight.Move;
import com.example.saomod.entity.fatal.FatalScytheFight.Pos;
import com.example.saomod.entity.fatal.FatalScytheFight.Step;
import com.example.saomod.entity.fatal.FatalScytheFight.Target;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
 * fix534: The Fatal Scythe (underground / floor-90 boss),
 * replaced by the FatalScythe-01 GeckoLib model (2,794
 * cubes, 80 bones, ~11.1 blocks hood to hem; the old
 * BossModel/BossSpriteData model is deleted). Entity id,
 * Col payout and floor progression stay with the BossEntity
 * base; HP follows the specification's provisional 1,800
 * (was 600).
 *
 * <p>The fight follows the FatalScythe-01 specification via
 * the supplied server logic (FatalScytheFight/ScythePaths,
 * unmodified except package): scythe sweep / reap x2 / spin
 * / chop judged on the baked blade trajectory, and the
 * death countdown -- from ~9 s into combat, a 3-2-1 count
 * over a radius-14 zone anchored at cast start; escape the
 * zone or deal 10% of max HP during the 3 s window to
 * interrupt into stagger, otherwise everyone still inside
 * at 0 is executed. Damage numbers are the specification's
 * placeholders (19 / 13x2 / 23 / 28). This class is the
 * world wiring: visible targets, actual health loss fed
 * back as damageTaken, requestedDelta movement (hovering:
 * no gravity, clips carry the float), countdown cues
 * (action-bar number + ring particles at the origin),
 * execution damage, animation sync and particles/sounds.
 * No hurt/death clips were supplied, so death is the
 * vanilla fall-over.
 */
public class FatalScytheEntity extends BossEntity implements GeoEntity {

    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(FatalScytheEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(FatalScytheEntity.class,
                    EntityDataSerializers.INT);

    private final FatalScytheFight fight;
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private Move prevMove = Move.IDLE;
    private int seq;
    private float prevHealth = -1.0F;

    public FatalScytheEntity(EntityType<? extends Monster> type,
                             Level level) {
        super(type, level, Kind.FATAL_SCYTHE);
        this.fight = new FatalScytheFight(random.nextLong(),
                FatalScytheFight.DEFAULT_HP);
        this.xpReward = 2000;
        // Hovering boss: the clips carry the float and the
        // fight logic owns horizontal movement.
        setNoGravity(true);
    }

    /** BossEntity's old hover-chase must not fight the logic. */
    @Override
    public boolean isFlying() {
        return false;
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
            out[m.ordinal()] = m.neutral()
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
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        ServerLevel server = (ServerLevel) level();
        float health = getHealth();
        double damageTaken = prevHealth < 0 ? 0.0
                : Math.max(0.0, prevHealth - health);
        List<Target> targets = new ArrayList<>();
        for (Player p : server.players()) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && p.distanceToSqr(this) < 48.0 * 48.0
                    && hasLineOfSight(p)) {
                targets.add(new Target(p.getUUID(),
                        new Pos(p.getX(), p.getY(), p.getZ())));
            }
        }
        Step step = fight.tick(new Input(
                new Pos(getX(), getY(), getZ()),
                damageTaken, targets));
        prevHealth = getHealth();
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
        if (delta.range() > 1.0e-9) {
            move(MoverType.SELF,
                    new Vec3(delta.x(), delta.y(), delta.z()));
        }
        // Damp knockback drift; he hovers where the logic puts
        // him instead of sailing away.
        setDeltaMovement(getDeltaMovement().scale(0.4));

        cue(server, step);
        for (Hit hit : step.hits()) {
            Player victim = server.getPlayerByUUID(hit.id());
            if (victim == null || !victim.isAlive()
                    || victim.isCreative() || victim.isSpectator()) {
                continue;
            }
            if (hit.execute()) {
                // Death countdown execution (specification).
                victim.invulnerableTime = 0;
                victim.hurt(server.damageSources().magic(),
                        victim.getMaxHealth() * 10.0F + 1000.0F);
                server.sendParticles(ParticleTypes.SOUL,
                        victim.getX(), victim.getY() + 1.0,
                        victim.getZ(), 60, 0.5, 0.8, 0.5, 0.05);
                continue;
            }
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
                        victim.getZ(), 16, 0.4, 0.4, 0.4, 0.1);
            }
        }
        effects(server, step);
    }

    /** Countdown number + warning ring at the cast origin. */
    private void cue(ServerLevel server, Step step) {
        if (step.cue() != Cue.NONE) {
            String text = switch (step.cue()) {
                case THREE -> "3";
                case TWO -> "2";
                case ONE -> "1";
                case EXECUTION -> "0";
                case INTERRUPTED -> "中断";
                default -> "";
            };
            for (Player p : server.players()) {
                if (p.isAlive() && !p.isCreative()
                        && p.distanceToSqr(this) < 48.0 * 48.0) {
                    p.displayClientMessage(
                            Component.literal(text), true);
                }
            }
            server.playSound(null, blockPosition(),
                    step.cue() == Cue.EXECUTION
                            ? SoundEvents.GENERIC_EXPLODE
                            : SoundEvents.NOTE_BLOCK_BELL.value(),
                    SoundSource.HOSTILE, 2.0F,
                    step.cue() == Cue.INTERRUPTED ? 1.4F : 0.7F);
        }
        if (step.charging() && step.tick() % 2 == 0) {
            Pos o = step.origin();
            for (int i = 0; i < 72; i++) {
                double a = Math.PI * 2 * i / 72;
                server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        o.x() + Math.cos(a) * FatalScytheFight.RADIUS,
                        o.y() + 0.3,
                        o.z() + Math.sin(a) * FatalScytheFight.RADIUS,
                        1, 0.05, 0.25, 0.05, 0.01);
            }
        }
    }

    private void playMoveSound(ServerLevel server, Move move) {
        switch (move) {
            case SWEEP, REAP, SPIN, CHOP -> server.playSound(
                    null, blockPosition(),
                    SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.HOSTILE, 1.8F, 0.4F);
            case DOOM -> server.playSound(null, blockPosition(),
                    SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE,
                    1.6F, 0.7F);
            case STAGGER -> server.playSound(null, blockPosition(),
                    SoundEvents.RAVAGER_HURT, SoundSource.HOSTILE,
                    1.6F, 0.6F);
            default -> { }
        }
    }

    private void effects(ServerLevel server, Step step) {
        if (step.move().strike(step.tick()) != 0
                && step.move() != Move.DOOM) {
            float rad = getYRot() * (float) Math.PI / 180.0F;
            Vec3 at = position().add(-Math.sin(rad) * 5.0, 3.0,
                    Math.cos(rad) * 5.0);
            server.sendParticles(ParticleTypes.SOUL,
                    at.x, at.y, at.z, 16, 1.6, 1.0, 1.6, 0.03);
        }
        if (step.move() == Move.DOOM && step.tick() == 72) {
            Pos o = step.origin();
            server.sendParticles(ParticleTypes.EXPLOSION,
                    o.x(), o.y() + 2.0, o.z(), 8,
                    6.0, 1.0, 6.0, 0.0);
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
