package com.example.saomod.entity;

import com.example.saomod.entity.gleameyes.GleamEyesFight;
import com.example.saomod.entity.gleameyes.GleamEyesFight.Hit;
import com.example.saomod.entity.gleameyes.GleamEyesFight.Move;
import com.example.saomod.entity.gleameyes.GleamEyesFight.Pos;
import com.example.saomod.entity.gleameyes.GleamEyesFight.Step;
import com.example.saomod.entity.gleameyes.GleamEyesFight.Target;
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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
 * fix533: The Gleam Eyes, floor-74 boss, replaced by the
 * GleamEyes-01 GeckoLib model (2,298 cubes, 53 bones, ~7.8
 * blocks to the horn tips, 19-segment tail; the old
 * BossModel/BossSpriteData model is deleted). Entity id,
 * stats (HP 450 / attack 22 / speed 0.32), Col payout and
 * floor progression stay with the BossEntity base. The long
 * tail is visual only -- one body hitbox, no part hitboxes
 * were specified.
 *
 * <p>The fight follows the GleamEyes-01 specification via the
 * supplied server logic (GleamEyesFight, unmodified except
 * package): one-hand sweep, feint into a left punch, cleave,
 * delayed cleave (same wind-up, 0.6 s later), left straight,
 * pale breath sweeping sideways, and a miasma wave ring;
 * sweep/cleave may follow into the punch. Facing is fixed
 * during a move and leaving the ground cancels it. Damage
 * numbers are the specification's placeholders (sweep 12,
 * feint 9, cleave 15, delayed 17, punch 8, breath 11,
 * miasma 6). This class is the world wiring: visible targets,
 * walk movement, hit damage/knockback, the miasma effect
 * (Poison for the supplied 60 ticks; the specification
 * leaves the effect to the MOD), animation sync and
 * breath/miasma particles. No hurt/death clips were
 * supplied, so death is the vanilla fall-over.
 */
public class GleamEyesEntity extends BossEntity implements GeoEntity {

    /** Walk step per tick = MOVEMENT_SPEED x this (Hrimgar). */
    private static final double WALK_FACTOR = 0.44;

    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(GleamEyesEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(GleamEyesEntity.class,
                    EntityDataSerializers.INT);

    private final GleamEyesFight fight;
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private Move prevMove = Move.IDLE;
    private int seq;

    public GleamEyesEntity(EntityType<? extends Monster> type,
                           Level level) {
        super(type, level, Kind.GLEAM_EYES);
        this.fight = new GleamEyesFight(random.nextLong());
        this.xpReward = 1000;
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
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        ServerLevel server = (ServerLevel) level();
        List<Target> targets = new ArrayList<>();
        for (Player p : server.players()) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && p.distanceToSqr(this) < 48.0 * 48.0
                    && hasLineOfSight(p)) {
                targets.add(new Target(p.getUUID(),
                        new Pos(p.getX(), p.getY(), p.getZ())));
            }
        }
        Step step = fight.tick(
                new Pos(getX(), getY(), getZ()),
                onGround(), targets);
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
        Pos walk = step.walkDirection();
        if (walk.range() > 1.0e-9) {
            double speed = getAttributeValue(
                    Attributes.MOVEMENT_SPEED) * WALK_FACTOR;
            move(MoverType.SELF, new Vec3(walk.x(), 0, walk.z())
                    .normalize().scale(speed));
        }
        for (Hit hit : step.hits()) {
            Player victim = server.getPlayerByUUID(hit.id());
            if (victim == null || !victim.isAlive()
                    || victim.isCreative() || victim.isSpectator()) {
                continue;
            }
            if (victim.hurt(server.damageSources().mobAttack(this),
                    hit.damage())) {
                if (hit.miasmaTicks() > 0) {
                    victim.addEffect(new MobEffectInstance(
                            MobEffects.POISON, hit.miasmaTicks(), 0));
                }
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
            case SWEEP, CLEAVE, DELAYED -> server.playSound(
                    null, blockPosition(),
                    SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.HOSTILE, 1.8F, 0.45F);
            case FEINT, PUNCH -> server.playSound(
                    null, blockPosition(),
                    SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE,
                    1.4F, 0.7F);
            case BREATH -> server.playSound(null, blockPosition(),
                    SoundEvents.ENDER_DRAGON_GROWL,
                    SoundSource.HOSTILE, 2.2F, 0.9F);
            case MIASMA -> server.playSound(null, blockPosition(),
                    SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE,
                    1.8F, 0.6F);
            default -> { }
        }
    }

    /** Breath beam / miasma ring / blade particles (MOD-side;
     *  judgement stays in GleamEyesFight). */
    private void effects(ServerLevel server, Step step) {
        float rad = getYRot() * (float) Math.PI / 180.0F;
        Vec3 fwd = new Vec3(-Math.sin(rad), 0, Math.cos(rad));
        Vec3 side = new Vec3(fwd.z, 0, -fwd.x);
        switch (step.move()) {
            case BREATH -> {
                if (step.tick() >= 24 && step.tick() <= 52) {
                    double a = GleamEyesFight.breathAngle(
                            step.tick());
                    // Spec: end = 13.125*cos(a) ahead,
                    // -13.125*sin(a) to screen right.
                    Vec3 mouth = position().add(fwd.scale(2.0))
                            .add(0, 4.6, 0);
                    Vec3 end = position()
                            .add(fwd.scale(13.125 * Math.cos(a)))
                            .add(side.scale(-13.125 * Math.sin(a)))
                            .add(0, 1.0, 0);
                    for (int i = 0; i < 14; i++) {
                        double t = random.nextDouble();
                        Vec3 at = mouth.lerp(end, t);
                        server.sendParticles(
                                ParticleTypes.SOUL_FIRE_FLAME,
                                at.x, at.y, at.z, 1,
                                0.25, 0.25, 0.25, 0.01);
                    }
                }
            }
            case MIASMA -> {
                if (step.tick() >= 24 && step.tick() <= 60) {
                    double r = GleamEyesFight.mistRadius(
                            step.tick());
                    for (int i = 0; i < 36; i++) {
                        double a = Math.PI * 2 * i / 36;
                        server.sendParticles(
                                ParticleTypes.SOUL,
                                getX() + Math.cos(a) * r,
                                getY() + 0.4,
                                getZ() + Math.sin(a) * r,
                                1, 0.1, 0.3, 0.1, 0.01);
                    }
                }
            }
            default -> {
                if (step.pulse()) {
                    Vec3 at = position().add(fwd.scale(4.0))
                            .add(0, 3.0, 0);
                    server.sendParticles(ParticleTypes.CRIT,
                            at.x, at.y, at.z, 10,
                            1.2, 0.8, 1.2, 0.05);
                }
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
