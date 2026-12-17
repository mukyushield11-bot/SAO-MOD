package com.example.saomod.entity;

import com.example.saomod.entity.trommel.TrommelFight;
import com.example.saomod.entity.trommel.TrommelFight.Contact;
import com.example.saomod.entity.trommel.TrommelFight.Element;
import com.example.saomod.entity.trommel.TrommelFight.Hit;
import com.example.saomod.entity.trommel.TrommelFight.Laser;
import com.example.saomod.entity.trommel.TrommelFight.Move;
import com.example.saomod.entity.trommel.TrommelFight.Part;
import com.example.saomod.entity.trommel.TrommelFight.Source;
import com.example.saomod.entity.trommel.TrommelFight.State;
import com.example.saomod.entity.trommel.TrommelFight.Vec;
import java.util.List;
import java.util.Map;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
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
import net.minecraft.world.item.ItemStack;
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
 * fix538: SBC Trommel Zwei (SBCTrommelZwei-04 (fix541, was -01) GeckoLib model,
 * byte-for-byte geo/animation/texture), GGO desert raid boss.
 * HP 3200, funnel durability 60 x4 (gun only), lens durability
 * 120 x6 (all broken = 100-tick down, x2 damage for 86 ticks),
 * fire weakness x1.25, second phase at 50%: all specification
 * values, PROVISIONAL (ZIP 仮値).
 *
 * <p>Part judgement follows the specification via the supplied
 * TrommelFight/TrommelPose (unmodified except package). Gun hits
 * reconstruct the shot segment from the shooter's eye and look
 * direction and call fight.fire(), so funnel/lens/hull resolve
 * by first intersection (the entity hitbox is wide enough for
 * the AABB hitscan to reach this code; a segment that misses
 * every judgement sphere falls back to hull damage,
 * simplification). Melee/other damage goes to the hull. Fire
 * element is recognised from fire damage sources only
 * (simplification). Destroyed funnels/lenses are hidden by the
 * renderer via synced masks; the falling-debris display is
 * simplified to particles. Defeat plays the 64-tick defeat clip
 * before the real death (drops: Col only, PROVISIONAL).
 */
public class SbcTrommelZweiEntity extends BossEntity
        implements GeoEntity {

    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(SbcTrommelZweiEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(SbcTrommelZweiEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FUNNELS =
            SynchedEntityData.defineId(SbcTrommelZweiEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LENSES =
            SynchedEntityData.defineId(SbcTrommelZweiEntity.class,
                    EntityDataSerializers.INT);

    private TrommelFight fight = new TrommelFight();
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private Move shownMove = Move.IDLE;
    private int seq;
    private int cooldown = 80;
    private int round;
    private float lockYaw;
    private int dyingTicks = -1;
    private DamageSource deathSource;

    public SbcTrommelZweiEntity(EntityType<? extends Monster> type,
                                Level level) {
        super(type, level, Kind.SBC_TROMMEL_ZWEI);
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_MOVE, Move.IDLE.ordinal());
        entityData.define(DATA_SEQ, 0);
        entityData.define(DATA_FUNNELS, 0b1111);
        entityData.define(DATA_LENSES, 0b111111);
    }

    public int getMoveOrdinal() {
        return entityData.get(DATA_MOVE);
    }

    public int getSeq() {
        return entityData.get(DATA_SEQ);
    }

    /** Bit i set = funnel i still rendered. */
    public int getFunnelMask() {
        return entityData.get(DATA_FUNNELS);
    }

    /** Bit i set = lens i still rendered. */
    public int getLensMask() {
        return entityData.get(DATA_LENSES);
    }

    // ---- animation --------------------------------------------------

    private static final RawAnimation[] ANIMS = buildAnims();

    private static RawAnimation[] buildAnims() {
        RawAnimation[] out = new RawAnimation[Move.values().length];
        for (Move m : Move.values()) {
            out[m.ordinal()] = m == Move.IDLE || m == Move.ORBIT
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
        State s = fight.save();
        tag.putInt("SaoTrommelMove", s.move().ordinal());
        tag.putInt("SaoTrommelTick", s.tick());
        tag.putDouble("SaoTrommelHp", s.hp());
        for (int i = 0; i < 6; i++) {
            tag.putDouble("SaoTrommelLens" + i, s.lenses().get(i));
        }
        for (int i = 0; i < 4; i++) {
            tag.putDouble("SaoTrommelDrone" + i, s.drones().get(i));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!tag.contains("SaoTrommelMove")) {
            return;
        }
        try {
            int ord = tag.getInt("SaoTrommelMove");
            Move move = Move.values()[Math.max(0,
                    Math.min(Move.values().length - 1, ord))];
            java.util.List<Double> lenses = new java.util.ArrayList<>();
            java.util.List<Double> drones = new java.util.ArrayList<>();
            for (int i = 0; i < 6; i++) {
                lenses.add(tag.getDouble("SaoTrommelLens" + i));
            }
            for (int i = 0; i < 4; i++) {
                drones.add(tag.getDouble("SaoTrommelDrone" + i));
            }
            fight = TrommelFight.restore(new State(move,
                    tag.getInt("SaoTrommelTick"),
                    tag.getDouble("SaoTrommelHp"),
                    lenses, drones, List.of(), Map.of()));
        } catch (IllegalArgumentException e) {
            fight = new TrommelFight();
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

    private boolean isGunHit(DamageSource source) {
        if (!(source.getEntity() instanceof Player player)) {
            return false;
        }
        for (ItemStack stack : new ItemStack[]{
                player.getMainHandItem(), player.getOffhandItem()}) {
            if (stack.getItem()
                    instanceof com.example.saomod.item.GunItem) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) {
            return super.hurt(source, amount);
        }
        if (!isAlive() || amount <= 0 || isInvulnerableTo(source)
                || dyingTicks >= 0 || fight.finished()) {
            return false;
        }
        float mitigated = getDamageAfterMagicAbsorb(source,
                getDamageAfterArmorAbsorb(source, amount));
        if (mitigated <= 0) {
            return false;
        }
        Element element = source.is(DamageTypeTags.IS_FIRE)
                ? Element.FIRE : Element.NORMAL;
        Contact contact;
        if (isGunHit(source)
                && source.getEntity() instanceof Player shooter) {
            // Reconstruct the shot segment and let the fight
            // resolve the first part struck (specification).
            Vec3 eye = shooter.getEyePosition();
            Vec3 end = eye.add(shooter.getLookAngle().scale(160.0));
            float yaw = getYRot();
            contact = fight.fire(local(eye, yaw), local(end, yaw),
                    0.025, mitigated, element).orElse(null);
            if (contact == null) {
                // AABB hit but no judgement sphere: hull damage
                // (simplification, see class doc).
                contact = fight.hurt(Part.HULL, -1, mitigated,
                        Source.GUN, element);
            }
        } else {
            contact = fight.hurt(Part.HULL, -1, mitigated,
                    source.getEntity() instanceof Player
                            ? Source.MELEE : Source.OTHER, element);
        }
        if (contact.damage() <= 0 && !contact.broken()) {
            return false;
        }
        ServerLevel server = (ServerLevel) level();
        if (contact.broken()) {
            server.playSound(null, blockPosition(),
                    SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE,
                    1.6F, 1.2F);
            server.sendParticles(ParticleTypes.EXPLOSION,
                    getX(), getY() + 7.0, getZ(),
                    8, 3.0, 2.0, 3.0, 0.05);
        }
        // Hurt flash / aggro without dying early; health is
        // re-pinned to the fight gauge right after.
        invulnerableTime = 0;
        super.hurt(source,
                Math.min(amount, Math.max(0.0F, getHealth() - 1.0F)));
        invulnerableTime = 0;
        setHealth(Math.max(1.0F, (float) fight.hp()));
        if (fight.finished()) {
            dyingTicks = 0;
            deathSource = source;
        }
        if (source.getEntity() instanceof Player player
                && !player.isCreative() && !player.isSpectator()) {
            setTarget(player);
        }
        syncMasks();
        return true;
    }

    private void syncMasks() {
        int funnels = 0;
        for (int i = 0; i < 4; i++) {
            if (fight.renderFunnel(i)) {
                funnels |= 1 << i;
            }
        }
        int lenses = 0;
        for (int i = 0; i < 6; i++) {
            if (fight.renderLens(i)) {
                lenses |= 1 << i;
            }
        }
        entityData.set(DATA_FUNNELS, funnels);
        entityData.set(DATA_LENSES, lenses);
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
        if (dyingTicks >= 0) {
            setDeltaMovement(0.0, -0.02, 0.0);
            if (++dyingTicks >= Move.DEFEAT.length) {
                dyingTicks = -1;
                setHealth(0.0F);
                die(deathSource != null ? deathSource
                        : server.damageSources().generic());
            }
            syncShown();
            return;
        }
        LivingEntity primary = primaryTarget();
        Move move = fight.move();
        boolean free = move == Move.IDLE || move == Move.ORBIT;

        if (free && primary != null && --cooldown <= 0) {
            float face = yawTo(primary);
            int nearby = 0;
            for (Player p : server.players()) {
                if (p.isAlive() && !p.isCreative()
                        && p.distanceToSqr(this) < 48.0 * 48.0) {
                    nearby++;
                }
            }
            Move next = fight.choose(
                    local(primary.position(), face), nearby, round++);
            if (fight.start(next)) {
                lockYaw = face;
                cooldown = 30 + random.nextInt(40); // 仮
                move = fight.move();
                free = false;
            }
        }

        if (free) {
            if (primary != null) {
                float face = yawTo(primary);
                setYRot(face);
                setYBodyRot(face);
                setYHeadRot(face);
                // Hover steering: keep a firing distance
                // (PROVISIONAL 16-24 blocks, +3 height).
                double dist = Math.sqrt(distanceToSqr(primary));
                Vec3 dest = primary.position().add(0, 3.0, 0);
                Vec3 dir = dest.subtract(position());
                if (dist > 24.0 && dir.length() > 0.01) {
                    setDeltaMovement(dir.normalize().scale(0.18));
                } else if (dist < 14.0 && dir.length() > 0.01) {
                    setDeltaMovement(dir.normalize().scale(-0.12));
                } else {
                    setDeltaMovement(getDeltaMovement().scale(0.85));
                }
                Move want = getDeltaMovement().horizontalDistance()
                        > 0.05 ? Move.ORBIT : Move.IDLE;
                if (want != fight.move()) {
                    fight.start(want);
                }
            } else {
                setDeltaMovement(getDeltaMovement().scale(0.9));
            }
        } else {
            setYRot(lockYaw);
            setYBodyRot(lockYaw);
            setYHeadRot(lockYaw);
            yRotO = lockYaw;
            setDeltaMovement(0.0, 0.0, 0.0);
        }

        float yaw = free ? getYRot() : lockYaw;
        // Attack judgement (lasers / outer ring / fall punch).
        for (Player p : server.players()) {
            if (!p.isAlive() || p.isCreative() || p.isSpectator()
                    || p.distanceToSqr(this) > 48.0 * 48.0) {
                continue;
            }
            Vec centre = local(p.position().add(0,
                    p.getBbHeight() * 0.5, 0), yaw);
            Vec feet = local(p.position(), yaw);
            boolean guarding = p.isUsingItem() && p.isBlocking();
            for (Hit hit : fight.hit(p.getUUID(), centre, feet,
                    Math.max(0.1, p.getBbWidth() * 0.5), guarding)) {
                if (hit.damage() > 0) {
                    p.invulnerableTime = 0;
                    p.hurt(server.damageSources().mobAttack(this),
                            (float) hit.damage());
                }
                if (hit.staggerTicks() > 0) {
                    p.addEffect(new MobEffectInstance(
                            MobEffects.MOVEMENT_SLOWDOWN,
                            hit.staggerTicks(), 1));
                }
                if (hit.blindTicks() > 0) {
                    p.addEffect(new MobEffectInstance(
                            MobEffects.BLINDNESS, hit.blindTicks(),
                            0));
                }
            }
        }
        laserParticles(server, yaw);
        fight.advance();
        setHealth(Math.max(1.0F, (float) fight.hp()));
        syncMasks();
        syncShown();
    }

    private void syncShown() {
        Move shown = fight.move();
        if (shown != shownMove) {
            shownMove = shown;
            seq++;
            entityData.set(DATA_SEQ, seq);
        }
        entityData.set(DATA_MOVE, shown.ordinal());
    }

    private void laserParticles(ServerLevel server, float yaw) {
        if (tickCount % 2 != 0) {
            return;
        }
        for (Laser laser : fight.lasers()) {
            if (!laser.warning() && !laser.live()) {
                continue;
            }
            Vec3 a = position().add(rotate(laser.from(), yaw));
            Vec3 b = position().add(rotate(laser.to(), yaw));
            var particle = laser.live()
                    ? ParticleTypes.END_ROD : ParticleTypes.CRIT;
            for (double t = 0.0; t <= 1.0; t += 0.05) {
                Vec3 p = a.lerp(b, t);
                server.sendParticles(particle, p.x, p.y, p.z,
                        1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        if (fight.outerWarning() || fight.outerLive()) {
            // Outer suppression ring cue (PROVISIONAL visual).
            var particle = fight.outerLive()
                    ? ParticleTypes.FLAME : ParticleTypes.CRIT;
            for (int i = 0; i < 48; i++) {
                double a = Math.PI * 2 * i / 48;
                server.sendParticles(particle,
                        getX() + Math.cos(a) * 11.0, getY() + 0.3,
                        getZ() + Math.sin(a) * 11.0,
                        1, 0.0, 0.0, 0.0, 0.0);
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
