package com.example.saomod.entity;

import com.example.saomod.entity.abyss.AbyssalHorrorFight;
import com.example.saomod.entity.abyss.AbyssalHorrorFight.Fragment;
import com.example.saomod.entity.abyss.AbyssalHorrorFight.Move;
import com.example.saomod.entity.abyss.AbyssalHorrorFight.Snapshot;
import com.example.saomod.entity.abyss.AbyssalHorrorFight.Vec;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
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
 * fix538: Abyssal Horror (AbyssalHorror-01 GeckoLib model,
 * byte-for-byte geo/animation/texture; the old BossModel /
 * BossSpriteData / rig model is deleted). Entity id
 * abyssal_horror, spawn egg and the Underworld lair
 * (UwGuardianSpawner, fix528) are unchanged; it still appears
 * only in the Underworld. HP 2400 is the specification value
 * (PROVISIONAL, ZIP 仮値; was 700).
 *
 * <p>The split gimmick follows the specification via the supplied
 * AbyssalHorrorFight/AbyssPose (unmodified except package): at
 * HP 0 the body splits into 12 abyssal_shard fragments that flee
 * for 4 s; up to 11 can be struck down in the first 41 ticks, the
 * last always escapes, and the body rebirths at the survivor's
 * position at full HP. Defeats are unlimited and no vanilla death
 * or drops fire on a split (specification); a per-cycle reward is
 * undecided, so none is paid (PROVISIONAL). Attacks bite/lash/
 * beam judge through fight.hit() in local space. The rebirth base
 * is clamped near the lair origin (PROVISIONAL range).
 */
public class AbyssalHorrorEntity extends BossEntity
        implements GeoEntity {

    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(AbyssalHorrorEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(AbyssalHorrorEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_BODY =
            SynchedEntityData.defineId(AbyssalHorrorEntity.class,
                    EntityDataSerializers.BOOLEAN);

    private AbyssalHorrorFight fight = new AbyssalHorrorFight();
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private final Map<Integer, AbyssalShardEntity> shards =
            new HashMap<>();
    private Move shownMove = Move.IDLE;
    private int seq;
    private int cooldown = 80;
    private float lockYaw;
    private Vec3 origin; // world position of fight base (0,0,0)

    public AbyssalHorrorEntity(EntityType<? extends Monster> type,
                               Level level) {
        super(type, level, Kind.ABYSSAL_HORROR);
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_MOVE, Move.IDLE.ordinal());
        entityData.define(DATA_SEQ, 0);
        entityData.define(DATA_BODY, true);
    }

    public int getMoveOrdinal() {
        return entityData.get(DATA_MOVE);
    }

    public int getSeq() {
        return entityData.get(DATA_SEQ);
    }

    public boolean isBodyVisible() {
        return entityData.get(DATA_BODY);
    }

    // ---- animation --------------------------------------------------

    private static final RawAnimation[] ANIMS = buildAnims();

    private static RawAnimation[] buildAnims() {
        RawAnimation[] out = new RawAnimation[Move.values().length];
        for (Move m : Move.values()) {
            out[m.ordinal()] = m == Move.IDLE || m == Move.SWIM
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

    // ---- persistence ------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        Snapshot s = fight.save();
        tag.putInt("SaoAbyssMove", s.move().ordinal());
        tag.putInt("SaoAbyssTick", s.tick());
        tag.putDouble("SaoAbyssHp", s.hp());
        tag.putInt("SaoAbyssMask", s.activeMask());
        tag.putInt("SaoAbyssSeed", s.seed());
        tag.putLong("SaoAbyssGen", s.generation());
        tag.putDouble("SaoAbyssBaseX", s.base().x());
        tag.putDouble("SaoAbyssBaseY", s.base().y());
        tag.putDouble("SaoAbyssBaseZ", s.base().z());
        if (origin != null) {
            tag.putDouble("SaoAbyssOriginX", origin.x);
            tag.putDouble("SaoAbyssOriginY", origin.y);
            tag.putDouble("SaoAbyssOriginZ", origin.z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("SaoAbyssMove")) {
            try {
                int ord = tag.getInt("SaoAbyssMove");
                Move move = Move.values()[Math.max(0,
                        Math.min(Move.values().length - 1, ord))];
                fight = AbyssalHorrorFight.restore(new Snapshot(
                        move, tag.getInt("SaoAbyssTick"),
                        tag.getDouble("SaoAbyssHp"),
                        tag.getInt("SaoAbyssMask"),
                        tag.getInt("SaoAbyssSeed"),
                        tag.getLong("SaoAbyssGen"),
                        new Vec(tag.getDouble("SaoAbyssBaseX"),
                                tag.getDouble("SaoAbyssBaseY"),
                                tag.getDouble("SaoAbyssBaseZ")),
                        Map.of()));
            } catch (IllegalArgumentException e) {
                fight = new AbyssalHorrorFight();
            }
        }
        if (tag.contains("SaoAbyssOriginX")) {
            origin = new Vec3(tag.getDouble("SaoAbyssOriginX"),
                    tag.getDouble("SaoAbyssOriginY"),
                    tag.getDouble("SaoAbyssOriginZ"));
        }
    }

    // ---- AI / fight -------------------------------------------------

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.targetSelector.addGoal(1,
                new NearestAttackableTargetGoal<>(this, Player.class,
                        10, true, false,
                        target -> target instanceof Player p
                                && !p.isCreative()
                                && !p.isSpectator()));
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
        if (level().isClientSide) {
            return super.hurt(source, amount);
        }
        if (!isAlive() || amount <= 0 || isInvulnerableTo(source)
                || !fight.vulnerable()) {
            // Recovery (split/escape/rebirth): body hits are void.
            return false;
        }
        float mitigated = getDamageAfterMagicAbsorb(source,
                getDamageAfterArmorAbsorb(source, amount));
        if (mitigated <= 0) {
            return false;
        }
        boolean split = fight.hurt(mitigated);
        if (split) {
            lockYaw = getYRot();
        }
        // Hurt flash / aggro bookkeeping without ever dying:
        // health is re-pinned to the fight HP right after.
        invulnerableTime = 0;
        super.hurt(source,
                Math.min(amount, Math.max(0.0F, getHealth() - 1.0F)));
        invulnerableTime = 0;
        setHealth(Math.max(1.0F, (float) fight.hp()));
        if (split && level() instanceof ServerLevel server) {
            server.playSound(null, blockPosition(),
                    SoundEvents.WARDEN_SONIC_BOOM,
                    SoundSource.HOSTILE, 2.0F, 0.7F);
            server.sendParticles(ParticleTypes.PORTAL,
                    getX(), getY() + 6.0, getZ(),
                    120, 3.0, 3.0, 3.0, 0.1);
        }
        if (source.getEntity() instanceof Player player
                && !player.isCreative() && !player.isSpectator()) {
            setTarget(player);
        }
        return true;
    }

    /** A fragment was struck; the fight decides if it counts. */
    boolean strikeShard(int fragId, DamageSource source) {
        if (!(level() instanceof ServerLevel server)) {
            return false;
        }
        boolean struck = fight.strikeFragment(fragId);
        if (struck) {
            AbyssalShardEntity shard = shards.remove(fragId);
            if (shard != null) {
                server.sendParticles(ParticleTypes.PORTAL,
                        shard.getX(), shard.getY() + 0.5,
                        shard.getZ(), 30, 0.3, 0.3, 0.3, 0.05);
                server.playSound(null, shard.blockPosition(),
                        SoundEvents.ENDER_EYE_DEATH,
                        SoundSource.HOSTILE, 1.2F, 1.2F);
                shard.discard();
            }
        }
        return struck;
    }

    private LivingEntity primaryTarget() {
        LivingEntity t = getTarget();
        if (t == null || !t.isAlive() || t.isRemoved()
                || (t instanceof Player p
                        && (p.isCreative() || p.isSpectator()))) {
            return null;
        }
        return t;
    }

    private float yawTo(Entity e) {
        return (float) Math.toDegrees(Math.atan2(
                -(e.getX() - getX()), e.getZ() - getZ()));
    }

    /** Local (+X boss's left, +Z front) to world offset. */
    private Vec3 rotate(Vec local, float yaw) {
        double r = Math.toRadians(yaw);
        double c = Math.cos(r);
        double s = Math.sin(r);
        return new Vec3(local.x() * c - local.z() * s, local.y(),
                local.x() * s + local.z() * c);
    }

    /** World point to fight-local coordinates. */
    private Vec local(Vec3 world, float yaw) {
        Vec3 d = world.subtract(position());
        double r = Math.toRadians(yaw);
        double c = Math.cos(r);
        double s = Math.sin(r);
        return new Vec(d.x * c + d.z * s, d.y, -d.x * s + d.z * c);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        ServerLevel server = (ServerLevel) level();
        if (origin == null) {
            origin = position().subtract(rotate(fight.base(),
                    getYRot()));
        }
        LivingEntity primary = primaryTarget();
        Move move = fight.move();
        boolean free = move == Move.IDLE || move == Move.SWIM;

        if (free && primary != null && --cooldown <= 0) {
            double dist = Math.sqrt(distanceToSqr(primary));
            Move next = dist < 9.0
                    ? (random.nextBoolean() ? Move.BITE : Move.LASH)
                    : dist < 28.0 ? Move.BEAM : null;
            if (next != null && fight.start(next)) {
                lockYaw = yawTo(primary);
                cooldown = 60 + random.nextInt(50); // 仮
                move = fight.move();
                free = false;
                server.playSound(null, blockPosition(),
                        next == Move.BEAM
                                ? SoundEvents.WARDEN_SONIC_CHARGE
                                : SoundEvents.RAVAGER_ATTACK,
                        SoundSource.HOSTILE, 2.0F, 0.7F);
            }
        }

        if (free) {
            // Hover steering toward the target (host movement).
            if (primary != null) {
                float face = yawTo(primary);
                setYRot(face);
                setYBodyRot(face);
                setYHeadRot(face);
                double dist = Math.sqrt(distanceToSqr(primary));
                Vec3 dest = primary.position().add(0, 2.0, 0);
                Vec3 dir = dest.subtract(position());
                if (dist > 10.0 && dir.length() > 0.01) {
                    setDeltaMovement(dir.normalize().scale(0.22));
                } else {
                    setDeltaMovement(getDeltaMovement()
                            .scale(0.8).multiply(1.0, 0.5, 1.0));
                }
                Move want = getDeltaMovement().horizontalDistance()
                        > 0.05 ? Move.SWIM : Move.IDLE;
                if (want != fight.move()) {
                    fight.start(want);
                }
            } else {
                setDeltaMovement(getDeltaMovement().scale(0.9));
                // Re-anchor if the UW tether teleported us home.
                Vec3 expected = origin.add(rotate(fight.base(),
                        getYRot()));
                if (position().distanceTo(expected) > 8.0) {
                    origin = position().subtract(rotate(
                            fight.base(), getYRot()));
                }
            }
        } else {
            // Attack / recovery: heading locked, body held.
            setYRot(lockYaw);
            setYBodyRot(lockYaw);
            setYHeadRot(lockYaw);
            yRotO = lockYaw;
            setDeltaMovement(0.0, 0.0, 0.0);
        }

        // Attack judgement in local space.
        float yaw = free ? getYRot() : lockYaw;
        if (!fight.attacks().isEmpty()) {
            for (Player p : server.players()) {
                if (!p.isAlive() || p.isCreative()
                        || p.isSpectator()
                        || p.distanceToSqr(this) > 40.0 * 40.0
                        || !hasLineOfSight(p)) {
                    continue;
                }
                Vec centre = local(p.position().add(0,
                        p.getBbHeight() * 0.5, 0), yaw);
                double damage = fight.hit(p.getUUID(), centre,
                        Math.max(0.1, p.getBbWidth() * 0.5));
                if (damage > 0) {
                    p.invulnerableTime = 0;
                    p.hurt(server.damageSources().mobAttack(this),
                            (float) damage);
                    server.sendParticles(ParticleTypes.CRIT,
                            p.getX(), p.getY() + 1.0, p.getZ(),
                            14, 0.4, 0.4, 0.4, 0.1);
                }
            }
            beamParticles(server, yaw);
        }

        Vec baseBefore = fight.base();
        fight.advance(proposed -> {
            // Clamp the rebirth point near the lair origin
            // (PROVISIONAL: 36 horizontal, -2..+14 vertical).
            double horiz = Math.hypot(proposed.x(), proposed.z());
            double k = horiz > 36.0 ? 36.0 / horiz : 1.0;
            return new Vec(proposed.x() * k,
                    Math.max(-2.0, Math.min(14.0, proposed.y())),
                    proposed.z() * k);
        });
        if (!fight.base().equals(baseBefore)) {
            // Escape finished: the body re-forms at the survivor.
            Vec3 dest = origin.add(rotate(fight.base(), lockYaw));
            teleportTo(dest.x, dest.y, dest.z);
            setYRot(lockYaw);
        }

        syncShards(server, yaw);
        setHealth(Math.max(1.0F, (float) fight.hp()));
        Move shown = fight.move();
        if (shown != shownMove) {
            shownMove = shown;
            seq++;
            entityData.set(DATA_SEQ, seq);
        }
        entityData.set(DATA_MOVE, shown.ordinal());
        entityData.set(DATA_BODY, fight.bodyVisible());
    }

    private void beamParticles(ServerLevel server, float yaw) {
        if (fight.move() != Move.BEAM || tickCount % 2 != 0) {
            return;
        }
        for (var attack : fight.attacks()) {
            Vec3 a = position().add(rotate(attack.a(), yaw));
            Vec3 b = position().add(rotate(attack.b(), yaw));
            for (double t = 0.0; t <= 1.0; t += 0.04) {
                Vec3 p = a.lerp(b, t);
                server.sendParticles(ParticleTypes.END_ROD,
                        p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    private void syncShards(ServerLevel server, float yaw) {
        Set<Integer> live = new HashSet<>();
        for (Fragment fragment : fight.fragments()) {
            live.add(fragment.id());
            AbyssalShardEntity shard = shards.get(fragment.id());
            if (shard == null || !shard.isAlive()) {
                shard = com.example.saomod.ModEntities
                        .ABYSSAL_SHARD.get().create(server);
                if (shard == null) {
                    continue;
                }
                shard.setOwner(getId(), fragment.id());
                server.addFreshEntity(shard);
                shards.put(fragment.id(), shard);
            }
            Vec3 pos = position().add(rotate(fragment.centre(),
                    yaw));
            shard.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
            shard.setFragmentState((float) fragment.scale(),
                    fragment.canHit());
        }
        shards.entrySet().removeIf(entry -> {
            if (live.contains(entry.getKey())) {
                return false;
            }
            entry.getValue().discard();
            return true;
        });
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
