package com.example.saomod.entity;

import com.example.saomod.ModEntities;
import com.example.saomod.entity.fuscus.FuscusFight;
import com.example.saomod.entity.fuscus.FuscusFight.Effect;
import com.example.saomod.entity.fuscus.FuscusFight.Event;
import com.example.saomod.entity.fuscus.FuscusFight.Frame;
import com.example.saomod.entity.fuscus.FuscusFight.Hit;
import com.example.saomod.entity.fuscus.FuscusFight.Move;
import com.example.saomod.entity.fuscus.FuscusFight.Player;
import com.example.saomod.entity.fuscus.FuscusFight.Trap;
import com.example.saomod.entity.fuscus.FuscusFight.Vec;
import com.example.saomod.entity.fuscus.FuscusFight.Weak;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * fix542: Fuscus the Vacant Colossus, floor-5 boss, from the
 * Fuscus-01 GeckoLib model (body 1,516 cubes / 47 bones, ~18
 * blocks tall; replaces the catalog kit boss of the same name
 * for this floor, whose catalog entry stays).
 *
 * <p>The fight follows the Fuscus-01 specification via the
 * supplied server logic (FuscusFight/FuscusPose, unmodified
 * except package): four blue floor lines in front of the
 * stationary colossus; stepping on one (grounded crossing or
 * landing) springs a giant rock hand/foot at that spot --
 * snare (floor grab), stomp (ceiling crush), seize (ceiling
 * capture), launch (floor kick-up). One weak point glows red
 * and moves among 12 sites (8 on the body, 2 on the appearing
 * hand, 2 on the appearing foot); the forehead sigil is
 * decoration only (normal multiplier). HP 2200, normal sites
 * x0.35, weak point x2.5, hand crush 36, foot 40 -- all the
 * specification's placeholders. Entity health is kept equal
 * to fight.hp() so the existing HP gauge shows the total.
 *
 * <p>Local axes (README): +X is the viewer's right (the boss's
 * left), +Y up, +Z toward the entrance (the boss's facing).
 * The boss never moves or turns after spawning; the lines and
 * traps are child entities placed from the same origin/yaw.
 * The awaken/shift clips are presentation-only in the ZIP and
 * are not wired (the fight logic drives idle/recoil/defeat
 * and mirrors each trap move on the body).
 */
public class FuscusEntity extends BossEntity implements GeoEntity {

    public static final String ID = "fuscus";

    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(FuscusEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(FuscusEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_WEAK =
            SynchedEntityData.defineId(FuscusEntity.class,
                    EntityDataSerializers.INT);

    private final FuscusFight fight = new FuscusFight();
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private final Map<Long, FuscusTrapEntity> traps = new HashMap<>();
    private FuscusLinesEntity lines;
    private Move prevMove = Move.IDLE;
    private int seq;
    private boolean engaged;
    private boolean originLocked;
    private double originX;
    private double originY;
    private double originZ;
    private float originYaw;
    private int dyingTicks = -1;
    private boolean deathFlushed;
    private DamageSource deathSource;

    public FuscusEntity(EntityType<? extends Monster> type,
                        Level level) {
        super(type, level, Kind.FUSCUS);
        this.xpReward = 800;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_MOVE, Move.IDLE.ordinal());
        entityData.define(DATA_SEQ, 0);
        entityData.define(DATA_WEAK, 0);
    }

    public int getMoveOrdinal() {
        return entityData.get(DATA_MOVE);
    }

    public int getSeq() {
        return entityData.get(DATA_SEQ);
    }

    public int getWeakSite() {
        return entityData.get(DATA_WEAK);
    }

    // ---- animation --------------------------------------------------

    private static final RawAnimation[] ANIMS = buildAnims();

    private static RawAnimation[] buildAnims() {
        RawAnimation[] out = new RawAnimation[Move.values().length];
        for (Move m : Move.values()) {
            String clip = "animation.fuscus." + m.clip();
            out[m.ordinal()] = switch (m) {
                case IDLE -> RawAnimation.begin().thenLoop(clip);
                case DEFEAT -> RawAnimation.begin()
                        .thenPlayAndHold(clip);
                default -> RawAnimation.begin().thenPlay(clip);
            };
        }
        return out;
    }

    private RawAnimation weakClip() {
        int site = getWeakSite();
        return RawAnimation.begin().thenLoop("animation.fuscus."
                + (site >= 0 ? "weak_" + site : "unlit"));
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
        // Weak-point sigil layer, zero blend (README).
        controllers.add(new AnimationController<>(this, "weak", 0,
                state -> {
                    state.setAndContinue(weakClip());
                    return PlayState.CONTINUE;
                }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // ---- local <-> world --------------------------------------------

    /** Local (viewer-right, up, toward entrance) to world. */
    private Vec3 toWorld(Vec local) {
        double yaw = Math.toRadians(originYaw);
        // Boss facing (local +Z) and boss left (local +X).
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double lx = Math.cos(yaw);
        double lz = Math.sin(yaw);
        return new Vec3(
                originX + lx * local.x() + fx * local.z(),
                originY + local.y(),
                originZ + lz * local.x() + fz * local.z());
    }

    /** World point to local coordinates. */
    private Vec toLocal(Vec3 world) {
        double yaw = Math.toRadians(originYaw);
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double lx = Math.cos(yaw);
        double lz = Math.sin(yaw);
        double dx = world.x - originX;
        double dz = world.z - originZ;
        return new Vec(dx * lx + dz * lz, world.y - originY,
                dx * fx + dz * fz);
    }

    // ---- AI / fight -------------------------------------------------

    @Override
    protected void registerGoals() {
        // Stationary colossus: no navigation / melee goals.
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                this, net.minecraft.world.entity.player.Player.class,
                10, true, false,
                target -> !isAlliedSummon()
                        && target instanceof net.minecraft.world
                                .entity.player.Player p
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
        return false; // the traps are the attack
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

    @Override
    public void knockback(double strength, double x, double z) {
        // A rooted colossus: never displaced (lines stay aligned).
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || dyingTicks >= 0) {
            return dyingTicks >= 0 ? false
                    : super.hurt(source, amount);
        }
        return resolveHit(0L, this, source, amount);
    }

    /** A trap hand/foot was struck: resolve against the fight. */
    boolean hurtFromTrap(long trapId, FuscusTrapEntity trap,
                         DamageSource source, float amount) {
        if (dyingTicks >= 0) {
            return false;
        }
        return resolveHit(trapId, trap, source, amount);
    }

    private boolean resolveHit(long instance, Entity struck,
                               DamageSource source, float amount) {
        if (!isAlive() || amount <= 0 || isInvulnerableTo(source)
                || invulnerableTime > 10) {
            return false;
        }
        float mitigated = getDamageAfterMagicAbsorb(source,
                getDamageAfterArmorAbsorb(source, amount));
        if (mitigated <= 0) {
            return false;
        }
        Vec contact = contactLocal(instance, struck, source);
        Hit hit = fight.strike(instance, contact, mitigated);
        if (hit.damage() <= 0) {
            return false;
        }
        invulnerableTime = 20;
        hurtTime = 10;
        hurtDuration = 10;
        if (source.getEntity() instanceof LivingEntity attacker) {
            setLastHurtByMob(attacker);
            if (attacker instanceof net.minecraft.world.entity
                    .player.Player player
                    && !player.isCreative()
                    && !player.isSpectator()) {
                setTarget(player);
                engaged = true;
            }
        }
        if (level() instanceof ServerLevel server) {
            Vec3 at = toWorld(contact);
            server.sendParticles(hit.weak()
                            ? ParticleTypes.CRIT
                            : ParticleTypes.CLOUD,
                    at.x, at.y, at.z, hit.weak() ? 24 : 8,
                    0.4, 0.4, 0.4, 0.05);
            server.playSound(null, at.x, at.y, at.z,
                    hit.weak() ? SoundEvents.ANVIL_LAND
                            : SoundEvents.STONE_HIT,
                    SoundSource.HOSTILE, 1.6F,
                    hit.weak() ? 1.2F : 0.8F);
        }
        if (fight.hp() <= 0) {
            // Lethal: play the defeat clip first, then die for
            // real (see tick). Health pinned at 1 so vanilla
            // death does not fire early.
            dyingTicks = 0;
            deathSource = source;
            setHealth(1.0F);
            syncMove(Move.DEFEAT);
            entityData.set(DATA_WEAK, -1);
        } else {
            setHealth((float) fight.hp());
            if (hit.weak()) {
                syncMove(Move.RECOIL);
            }
        }
        return true;
    }

    /**
     * Where the hit landed, in boss-local coordinates. Melee:
     * the look ray against the weak sphere first (so aiming at
     * the red sigil counts), else the struck AABB entry point.
     * Projectiles: the segment travelled this tick against the
     * weak sphere, else the projectile position. Anything else
     * falls back to the source position (normal multiplier).
     */
    private Vec contactLocal(long instance, Entity struck,
                             DamageSource source) {
        Optional<Weak> weak = fight.weak();
        Entity direct = source.getDirectEntity();
        Entity attacker = source.getEntity();
        if (weak.isPresent() && weak.get().entity() == instance) {
            Vec3 centre = toWorld(weak.get().point());
            double radius = weak.get().radius() + 0.35;
            if (direct != null && direct == attacker
                    && attacker instanceof LivingEntity living) {
                Vec3 eye = living.getEyePosition();
                Vec3 dir = living.getViewVector(1.0F).normalize();
                if (rayHitsSphere(eye, dir, centre, radius, 10.0)) {
                    return weak.get().point();
                }
            } else if (direct != null && direct != attacker) {
                Vec3 now = direct.position()
                        .add(0.0, direct.getBbHeight() * 0.5, 0.0);
                Vec3 prev = now.subtract(direct.getDeltaMovement());
                if (segmentNearSphere(prev, now, centre, radius)) {
                    return weak.get().point();
                }
                return toLocal(now);
            }
        }
        if (direct != null && direct == attacker
                && attacker instanceof LivingEntity living) {
            Vec3 eye = living.getEyePosition();
            Vec3 end = eye.add(living.getViewVector(1.0F)
                    .scale(10.0));
            Optional<Vec3> clip = struck.getBoundingBox()
                    .clip(eye, end);
            if (clip.isPresent()) {
                return toLocal(clip.get());
            }
            return toLocal(eye);
        }
        if (direct != null && direct != attacker) {
            return toLocal(direct.position());
        }
        Vec3 at = source.getSourcePosition();
        return toLocal(at != null ? at : position());
    }

    private static boolean rayHitsSphere(Vec3 eye, Vec3 dir,
                                         Vec3 centre, double radius,
                                         double maxDist) {
        Vec3 l = centre.subtract(eye);
        double tca = l.dot(dir);
        if (tca < -radius || tca > maxDist + radius) {
            return false;
        }
        double d2 = l.lengthSqr() - tca * tca;
        return d2 <= radius * radius;
    }

    private static boolean segmentNearSphere(Vec3 a, Vec3 b,
                                             Vec3 centre,
                                             double radius) {
        Vec3 ab = b.subtract(a);
        double len2 = ab.lengthSqr();
        double t = len2 <= 0.0 ? 0.0 : Math.max(0.0, Math.min(1.0,
                centre.subtract(a).dot(ab) / len2));
        return a.add(ab.scale(t)).distanceToSqr(centre)
                <= radius * radius;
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
        if (!originLocked) {
            originLocked = true;
            originX = getX();
            originY = getY();
            originZ = getZ();
            originYaw = getYRot();
        }
        // Rooted: hold the origin and facing every tick.
        setPos(originX, originY, originZ);
        setDeltaMovement(Vec3.ZERO);
        setYRot(originYaw);
        setYBodyRot(originYaw);
        setYHeadRot(originYaw);
        ensureLines(server);

        if (dyingTicks >= 0) {
            if (!deathFlushed) {
                // One more fight tick after the lethal strike:
                // releases anyone still held (README 7).
                deathFlushed = true;
                Frame frame = fight.tick(players(server));
                applyEvents(server, frame.events());
                discardTraps();
                if (lines != null) {
                    lines.discard();
                    lines = null;
                }
            }
            if (++dyingTicks >= Move.DEFEAT.length) {
                dyingTicks = -1;
                setHealth(0.0F);
                die(deathSource != null ? deathSource
                        : server.damageSources().generic());
            }
            return;
        }
        if (!engaged) {
            LivingEntity target = getTarget();
            if (target instanceof net.minecraft.world.entity
                    .player.Player p && p.isAlive()
                    && !p.isCreative() && !p.isSpectator()
                    && distanceToSqr(p) < 64.0 * 64.0) {
                engaged = true;
            } else {
                return; // idle until engagement; lines shown
            }
        }
        Frame frame = fight.tick(players(server));
        syncMove(frame.move());
        syncWeak(frame);
        syncTraps(server, frame);
        applyEvents(server, frame.events());
    }

    private List<Player> players(ServerLevel server) {
        List<Player> out = new ArrayList<>();
        for (ServerPlayer p : server.players()) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && p.distanceToSqr(this) < 64.0 * 64.0) {
                out.add(new Player(p.getUUID(),
                        toLocal(p.position()), p.onGround()));
            }
        }
        return out;
    }

    private void ensureLines(ServerLevel server) {
        if (lines != null && !lines.isRemoved()) {
            return;
        }
        lines = ModEntities.FUSCUS_LINES.get().create(server);
        if (lines == null) {
            return;
        }
        lines.setup(getId());
        lines.moveTo(originX, originY, originZ, originYaw, 0.0F);
        server.addFreshEntity(lines);
    }

    private void syncWeak(Frame frame) {
        int bodySite = frame.weak()
                .filter(w -> w.entity() == 0L)
                .map(Weak::site).orElse(-1);
        if (entityData.get(DATA_WEAK) != bodySite) {
            entityData.set(DATA_WEAK, bodySite);
        }
        for (Map.Entry<Long, FuscusTrapEntity> e : traps.entrySet()) {
            int site = frame.weak()
                    .filter(w -> w.entity() == e.getKey())
                    .map(Weak::site).orElse(-1);
            e.getValue().setWeakSite(site);
        }
    }

    private void syncTraps(ServerLevel server, Frame frame) {
        Set<Long> seen = new HashSet<>();
        for (Trap trap : frame.traps()) {
            seen.add(trap.id());
            FuscusTrapEntity entity = traps.get(trap.id());
            if (entity == null || entity.isRemoved()) {
                entity = ModEntities.FUSCUS_TRAP.get().create(server);
                if (entity == null) {
                    continue;
                }
                Vec3 base = toWorld(trap.base());
                entity.setup(getId(), trap.id(), trap.move(),
                        server.getGameTime() - trap.phase());
                entity.moveTo(base.x, base.y, base.z,
                        originYaw, 0.0F);
                server.addFreshEntity(entity);
                traps.put(trap.id(), entity);
                server.playSound(null, base.x, base.y, base.z,
                        SoundEvents.STONE_BREAK, SoundSource.HOSTILE,
                        2.0F, 0.6F);
            }
            if (trap.phase() == 27) {
                Vec3 base = toWorld(trap.base());
                server.sendParticles(ParticleTypes.CLOUD,
                        base.x, base.y + 0.5, base.z, 30,
                        1.6, 0.6, 1.6, 0.04);
            }
        }
        traps.entrySet().removeIf(e -> {
            if (seen.contains(e.getKey())) {
                return false;
            }
            e.getValue().discard();
            return true;
        });
    }

    private void applyEvents(ServerLevel server, List<Event> events) {
        for (Event event : events) {
            ServerPlayer victim = (ServerPlayer)
                    server.getPlayerByUUID(event.player());
            if (victim == null || !victim.isAlive()
                    || victim.isCreative() || victim.isSpectator()) {
                continue;
            }
            switch (event.type()) {
                case GRAB, HOLD -> {
                    if (event.target() == null) {
                        break;
                    }
                    Vec3 goal = toWorld(event.target());
                    // Respect terrain: never force the victim
                    // inside blocks (README 7).
                    AABB box = new AABB(goal.x - 0.3, goal.y,
                            goal.z - 0.3, goal.x + 0.3,
                            goal.y + 1.8, goal.z + 0.3);
                    if (server.noCollision(victim, box)) {
                        victim.teleportTo(server, goal.x, goal.y,
                                goal.z, victim.getYRot(),
                                victim.getXRot());
                        victim.setDeltaMovement(Vec3.ZERO);
                        victim.fallDistance = 0.0F;
                    }
                }
                case CRUSH, STAMP, KICK -> {
                    victim.invulnerableTime = 0;
                    victim.hurt(server.damageSources()
                                    .mobAttack(this),
                            (float) event.damage());
                    if (event.verticalImpulse() != 0.0) {
                        Vec3 dm = victim.getDeltaMovement();
                        victim.setDeltaMovement(dm.x,
                                event.verticalImpulse(), dm.z);
                        victim.hurtMarked = true;
                        victim.fallDistance = 0.0F;
                    }
                    Vec3 at = event.target() != null
                            ? toWorld(event.target())
                            : victim.position();
                    server.playSound(null, at.x, at.y, at.z,
                            event.type() == Effect.CRUSH
                                    ? SoundEvents.ANVIL_LAND
                                    : SoundEvents.GENERIC_EXPLODE,
                            SoundSource.HOSTILE, 2.0F, 0.7F);
                    server.sendParticles(ParticleTypes.CLOUD,
                            at.x, at.y + 0.5, at.z, 24,
                            1.4, 0.6, 1.4, 0.05);
                }
                case RELEASE -> victim.fallDistance = 0.0F;
            }
        }
    }

    private void discardTraps() {
        for (FuscusTrapEntity trap : traps.values()) {
            trap.discard();
        }
        traps.clear();
    }

    private void discardSpawned() {
        discardTraps();
        if (lines != null) {
            lines.discard();
            lines = null;
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide) {
            discardSpawned();
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) {
            discardSpawned();
        }
        super.remove(reason);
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
