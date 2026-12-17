package com.example.saomod.entity;

import com.example.saomod.entity.taurus.TaurusFight;
import com.example.saomod.entity.taurus.TaurusFight.Formation;
import com.example.saomod.entity.taurus.TaurusFight.Impact;
import com.example.saomod.entity.taurus.TaurusFight.State;
import com.example.saomod.entity.taurus.TaurusFight.Target;
import com.example.saomod.entity.taurus.TaurusFight.Transform;
import com.example.saomod.entity.taurus.TaurusFight.Unit;
import com.example.saomod.entity.taurus.TaurusFight.Vec;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
 * fix538: floor-2 Taurus kings (TaurusKings-01 GeckoLib models,
 * byte-for-byte geo/animation/texture): Asterios the Taurus King
 * (~11.1 blocks, HP 1800), Nato the Colonel Taurus (~7.8, HP 540)
 * and Baran the General Taurus (~9.5, HP 870). All numbers are the
 * specification's PROVISIONAL values (ZIP 仮値).
 *
 * <p>One shared {@link TaurusFight} per encounter group, in
 * Formation.VANGUARD for the floor-2 summon: Nato and Baran fight
 * first and Asterios spawns (at the arena centre recorded on the
 * vanguard) only when both are defeated. A lone spawn-egg king
 * uses Formation.TOGETHER so it is active on its own (test
 * placement). The fight is driven exactly once per server tick by
 * whichever member ticks first that tick (encounter.lastTick), so
 * the three entities never triple-tick it. Transforms are frozen
 * at each skill's start (specification); Nato's charge advance and
 * return live in the model root, so the entity itself stays put
 * and its hitbox does not follow the lunge (simplification).
 * Stagger: a single mitigated hit of at least maxHp/8. Defeat:
 * the 56-tick defeat clip plays invulnerable at 1 HP, then the
 * real death (drops / floor progression) happens.
 *
 * <p>Entity health is the displayed HP; the fight HP is fed the
 * same mitigated damage (rounded) for stagger/defeat state. On a
 * server restart the encounter is rebuilt from the surviving
 * members' health plus the dead-mask recorded in their persistent
 * data (simplification: in-flight skill state is lost).
 */
public class TaurusBossEntity extends BossEntity implements GeoEntity {

    /** Persistent-data keys shared with the Aincrad summon. */
    public static final String TAG_GROUP = "saomod_taurus_group";
    public static final String TAG_VANGUARD = "saomod_taurus_vanguard";
    public static final String TAG_ARENA_X = "saomod_taurus_arena_x";
    public static final String TAG_ARENA_Y = "saomod_taurus_arena_y";
    public static final String TAG_ARENA_Z = "saomod_taurus_arena_z";
    private static final String TAG_DEAD_MASK = "saomod_taurus_dead_mask";

    // Clip ordinals synced to the client: 0 idle, 1 walk,
    // 2 stagger, 3 defeat, 4+ = unit.skills index.
    private static final int CLIP_IDLE = 0;
    private static final int CLIP_WALK = 1;
    private static final int CLIP_STAGGER = 2;
    private static final int CLIP_DEFEAT = 3;
    private static final int CLIP_SKILL0 = 4;

    private static final EntityDataAccessor<Integer> DATA_CLIP =
            SynchedEntityData.defineId(TaurusBossEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(TaurusBossEntity.class,
                    EntityDataSerializers.INT);

    /** One encounter: the shared fight plus per-unit wiring. */
    private static final class Encounter {
        final TaurusFight fight;
        final Map<Unit, TaurusBossEntity> members =
                new EnumMap<>(Unit.class);
        final Map<Unit, Transform> transforms =
                new EnumMap<>(Unit.class);
        final Map<Unit, Float> lockYaw = new EnumMap<>(Unit.class);
        long lastTick = Long.MIN_VALUE;

        Encounter(Formation formation) {
            this.fight = new TaurusFight(formation);
        }
    }

    private static final Map<UUID, Encounter> ENCOUNTERS =
            new ConcurrentHashMap<>();

    private final Unit unit;
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private final RawAnimation[] anims;
    private int shownClip = -1;
    private int seq;
    private int cooldown = 60;
    private int lastMovedTick = -100;
    private int dyingTicks = -1;
    private DamageSource deathSource;

    public TaurusBossEntity(EntityType<? extends Monster> type,
                            Level level, Unit unit, Kind kind) {
        super(type, level, kind);
        this.unit = unit;
        this.setMaxUpStep(1.0F);
        this.anims = buildAnims(unit);
    }

    public Unit unit() {
        return unit;
    }

    private static RawAnimation[] buildAnims(Unit unit) {
        String prefix = "animation." + unit.id() + ".";
        RawAnimation[] out =
                new RawAnimation[CLIP_SKILL0 + unit.skills.size()];
        out[CLIP_IDLE] = RawAnimation.begin()
                .thenLoop(prefix + "idle");
        out[CLIP_WALK] = RawAnimation.begin()
                .thenLoop(prefix + "walk");
        out[CLIP_STAGGER] = RawAnimation.begin()
                .thenPlay(prefix + "stagger");
        out[CLIP_DEFEAT] = RawAnimation.begin()
                .thenPlay(prefix + "defeat");
        for (int i = 0; i < unit.skills.size(); i++) {
            out[CLIP_SKILL0 + i] = RawAnimation.begin()
                    .thenPlay(prefix + unit.skills.get(i));
        }
        return out;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_CLIP, CLIP_IDLE);
        entityData.define(DATA_SEQ, 0);
    }

    public int getClipOrdinal() {
        return entityData.get(DATA_CLIP);
    }

    public int getSeq() {
        return entityData.get(DATA_SEQ);
    }

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
        // Two controllers alternate by sequence parity so a
        // repeated clip restarts (Kagachi/Nicholas pattern).
        for (int i = 0; i < 2; i++) {
            final int parity = i;
            controllers.add(new AnimationController<>(this,
                    "motion" + i, 2, state -> {
                        if ((getSeq() & 1) != parity) {
                            return PlayState.STOP;
                        }
                        int ord = getClipOrdinal();
                        if (ord < 0 || ord >= anims.length) {
                            ord = CLIP_IDLE;
                        }
                        state.setAndContinue(anims[ord]);
                        return PlayState.CONTINUE;
                    }));
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // ---- encounter wiring ------------------------------------------

    private UUID groupId() {
        return getPersistentData().hasUUID(TAG_GROUP)
                ? getPersistentData().getUUID(TAG_GROUP)
                : getUUID();
    }

    private boolean vanguard() {
        return getPersistentData().getBoolean(TAG_VANGUARD);
    }

    /** Find or rebuild this group's encounter (server only). */
    private Encounter encounter(ServerLevel server) {
        UUID group = groupId();
        Encounter enc = ENCOUNTERS.get(group);
        if (enc != null) {
            enc.members.put(unit, this);
            return enc;
        }
        enc = new Encounter(vanguard()
                ? Formation.VANGUARD : Formation.TOGETHER);
        // Rebuild after a restart: apply the recorded dead mask
        // and each present member's current health to the fight.
        int mask = getPersistentData().getInt(TAG_DEAD_MASK);
        for (Unit u : Unit.values()) {
            if ((mask & (1 << u.ordinal())) != 0
                    && enc.fight.state(u).hp() > 0) {
                enc.fight.hurt(u, enc.fight.state(u).hp());
            }
        }
        for (TaurusBossEntity other : server.getEntitiesOfClass(
                TaurusBossEntity.class,
                getBoundingBox().inflate(96.0),
                e -> e.isAlive() && e.groupId().equals(group))) {
            enc.members.put(other.unit, other);
            int fightHp = enc.fight.state(other.unit).hp();
            int entityHp = (int) Math.ceil(other.getHealth());
            if (fightHp > entityHp && entityHp > 0) {
                // Feed the difference in small chunks so the
                // rebuild itself never triggers a stagger clip.
                int diff = fightHp - entityHp;
                int chunk = Math.max(1, other.unit.maxHp / 16);
                while (diff > 0) {
                    int step = Math.min(chunk, diff);
                    enc.fight.hurt(other.unit, step);
                    diff -= step;
                }
            }
        }
        enc.members.put(unit, this);
        ENCOUNTERS.put(group, enc);
        return enc;
    }

    private boolean free(Encounter enc) {
        String clip = enc.fight.state(unit).clip();
        return clip.equals("idle") || clip.equals("walk");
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
        if (dyingTicks >= 0) {
            return false; // defeat clip playing, already beaten
        }
        if (!level().isClientSide && isAlive() && amount > 0
                && !isInvulnerableTo(source)
                && invulnerableTime <= 10) {
            float mitigated = getDamageAfterMagicAbsorb(source,
                    getDamageAfterArmorAbsorb(source, amount));
            if (mitigated > 0) {
                Encounter enc = encounter((ServerLevel) level());
                // Stagger / defeat state in the shared fight;
                // entity health below stays the displayed HP.
                enc.fight.hurt(unit, Math.max(1,
                        Math.round(mitigated)));
                if (enc.fight.state(unit).clip().equals("stagger")) {
                    enc.lockYaw.put(unit, getYRot());
                }
                if (getHealth() - mitigated <= 0) {
                    // Lethal: play the defeat clip first, then
                    // die for real (see tick). Health is pinned
                    // at 1 so vanilla death does not fire early.
                    dyingTicks = 0;
                    deathSource = source;
                    setHealth(1.0F);
                    getNavigation().stop();
                    syncClip(CLIP_DEFEAT);
                    return true;
                }
            }
        }
        boolean accepted = super.hurt(source, amount);
        if (accepted && !level().isClientSide && isAlive()
                && source.getEntity() instanceof Player player
                && !player.isCreative() && !player.isSpectator()) {
            setTarget(player);
        }
        return accepted;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            onDefeated(server);
        }
    }

    /** Record the death; spawn Asterios when the vanguard falls. */
    private void onDefeated(ServerLevel server) {
        Encounter enc = ENCOUNTERS.get(groupId());
        int mask = getPersistentData().getInt(TAG_DEAD_MASK)
                | (1 << unit.ordinal());
        if (enc != null) {
            for (TaurusBossEntity member : enc.members.values()) {
                if (member != this && member.isAlive()) {
                    member.getPersistentData()
                            .putInt(TAG_DEAD_MASK, mask);
                }
            }
            enc.members.remove(unit);
            if (enc.fight.cleared()) {
                ENCOUNTERS.remove(groupId());
                return;
            }
        }
        if (!vanguard() || unit == Unit.ASTERIOS) {
            return;
        }
        boolean natoDead = (mask & (1 << Unit.NATO.ordinal())) != 0;
        boolean baranDead = (mask & (1 << Unit.BARAN.ordinal())) != 0;
        if (!natoDead || !baranDead) {
            return;
        }
        // Both vanguard kings down: Asterios enters at the arena
        // centre recorded by the summon (fallback: this spot).
        TaurusBossEntity king = com.example.saomod.ModEntities
                .ASTERIOS.get().create(server);
        if (king == null) {
            return;
        }
        double ax = getPersistentData().contains(TAG_ARENA_X)
                ? getPersistentData().getDouble(TAG_ARENA_X) : getX();
        double ay = getPersistentData().contains(TAG_ARENA_Y)
                ? getPersistentData().getDouble(TAG_ARENA_Y) : getY();
        double az = getPersistentData().contains(TAG_ARENA_Z)
                ? getPersistentData().getDouble(TAG_ARENA_Z) : getZ();
        king.moveTo(ax, ay, az, getYRot(), 0.0F);
        king.getPersistentData().putUUID(TAG_GROUP, groupId());
        king.getPersistentData().putBoolean(TAG_VANGUARD, true);
        king.getPersistentData().putInt(TAG_DEAD_MASK, mask);
        king.getPersistentData().putDouble(TAG_ARENA_X, ax);
        king.getPersistentData().putDouble(TAG_ARENA_Y, ay);
        king.getPersistentData().putDouble(TAG_ARENA_Z, az);
        int floor = getPersistentData().getInt(com.example.saomod.aincrad.Aincrad.TAG_FLOOR);
        if (floor > 0) {
            king.getPersistentData().putInt(com.example.saomod.aincrad.Aincrad.TAG_FLOOR, floor);
        }
        king.setPersistenceRequired();
        if (getTarget() != null) {
            king.setTarget(getTarget());
        }
        server.addFreshEntity(king);
        if (enc != null) {
            enc.members.put(Unit.ASTERIOS, king);
        }
        server.playSound(null, king.blockPosition(),
                SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE,
                2.5F, 0.6F);
        server.sendParticles(ParticleTypes.EXPLOSION,
                ax, ay + 4.0, az, 12, 2.0, 2.0, 2.0, 0.05);
        for (ServerPlayerView view : nearbyPlayers(server, 96.0)) {
            view.player.sendSystemMessage(Component.literal(
                    "§4《Asterios the Taurus King》が出現した"));
        }
    }

    private record ServerPlayerView(
            net.minecraft.server.level.ServerPlayer player) {
    }

    private List<ServerPlayerView> nearbyPlayers(ServerLevel server,
                                                 double range) {
        List<ServerPlayerView> out = new ArrayList<>();
        for (net.minecraft.server.level.ServerPlayer p
                : server.players()) {
            if (p.distanceToSqr(this) <= range * range) {
                out.add(new ServerPlayerView(p));
            }
        }
        return out;
    }

    /** True once the whole encounter is beaten (floor clear). */
    public boolean encounterCleared() {
        if (unit == Unit.ASTERIOS) {
            // The king only spawns after the vanguard falls
            // (VANGUARD); a lone egg king has no floor tag, so
            // Aincrad never asks this for it.
            return true;
        }
        Encounter enc = ENCOUNTERS.get(groupId());
        return enc != null && enc.fight.cleared();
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

    private void syncClip(int clip) {
        if (clip != shownClip) {
            shownClip = clip;
            seq++;
            entityData.set(DATA_SEQ, seq);
        }
        entityData.set(DATA_CLIP, clip);
    }

    private int clipOrdinal(String clip) {
        return switch (clip) {
            case "idle" -> CLIP_IDLE;
            case "walk" -> CLIP_WALK;
            case "stagger" -> CLIP_STAGGER;
            case "defeat" -> CLIP_DEFEAT;
            default -> {
                int idx = unit.skills.indexOf(clip);
                yield idx >= 0 ? CLIP_SKILL0 + idx : CLIP_IDLE;
            }
        };
    }

    /** Provisional skill choice by distance (host AI). */
    private String chooseSkill(double dist) {
        return switch (unit) {
            case ASTERIOS -> dist < 7.0
                    ? (random.nextBoolean() ? "smash" : "sweep")
                    : "bolt";
            case NATO -> dist > 9.0 ? "charge"
                    : dist < 5.0 ? "bash" : "thrust";
            case BARAN -> dist < 6.5
                    ? (random.nextBoolean() ? "cleave" : "whirl")
                    : "roar";
        };
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        ServerLevel server = (ServerLevel) level();
        if (dyingTicks >= 0) {
            // Defeat clip (56 ticks), then the real death.
            setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
            if (++dyingTicks >= 56) {
                dyingTicks = -1;
                setHealth(0.0F);
                die(deathSource != null ? deathSource
                        : server.damageSources().generic());
            }
            return;
        }
        Encounter enc = encounter(server);
        State state = enc.fight.state(unit);
        if (!state.active()) {
            // Not yet spawned in the fight (should not happen for
            // a placed entity): stay idle and harmless.
            syncClip(CLIP_IDLE);
            return;
        }
        if (Math.hypot(getX() - xo, getZ() - zo) > 0.02) {
            lastMovedTick = tickCount;
        }
        LivingEntity primary = primaryTarget();
        boolean visible = primary != null && hasLineOfSight(primary);
        boolean busy = !free(enc);
        if (!busy && primary != null && visible && --cooldown <= 0) {
            double dist = Math.sqrt(distanceToSqr(primary));
            if (dist <= 18.0) {
                String skill = chooseSkill(dist);
                float face = yawTo(primary);
                if (enc.fight.start(unit, skill)) {
                    enc.transforms.put(unit, new Transform(
                            new Vec(getX(), getY(), getZ()), face));
                    enc.lockYaw.put(unit, face);
                    busy = true;
                    cooldown = 50 + random.nextInt(50); // 仮
                    playSkillSound(server, skill);
                }
            }
        }
        if (busy) {
            float lock = enc.lockYaw.getOrDefault(unit, getYRot());
            getNavigation().stop();
            setYRot(lock);
            setYBodyRot(lock);
            setYHeadRot(lock);
            yRotO = lock;
            Vec3 v = getDeltaMovement();
            setDeltaMovement(0.0, v.y, 0.0);
        } else if (primary != null) {
            double dist = Math.sqrt(distanceToSqr(primary));
            if (dist > 4.5 || !visible) {
                if (tickCount % 10 == 0
                        || getNavigation().isDone()) {
                    if (!getNavigation().moveTo(primary, 1.0)) {
                        getMoveControl().setWantedPosition(
                                primary.getX(), primary.getY(),
                                primary.getZ(), 1.0);
                    }
                }
            } else {
                getNavigation().stop();
                float face = yawTo(primary);
                setYRot(face);
                setYBodyRot(face);
                setYHeadRot(face);
            }
        }

        // Drive the shared fight once per server tick.
        long now = server.getGameTime();
        if (enc.lastTick != now) {
            enc.lastTick = now;
            driveFight(server, enc);
        }

        String clip = enc.fight.state(unit).clip();
        int ord = clipOrdinal(clip);
        if (ord == CLIP_IDLE && tickCount - lastMovedTick < 6) {
            ord = CLIP_WALK;
        }
        syncClip(ord);
    }

    private void driveFight(ServerLevel server, Encounter enc) {
        Map<Unit, Transform> positions = new EnumMap<>(Unit.class);
        for (Unit u : Unit.values()) {
            State s = enc.fight.state(u);
            if (!s.active()) {
                continue;
            }
            String clip = s.clip();
            if (clip.equals("idle") || clip.equals("walk")
                    || clip.equals("stagger")
                    || clip.equals("defeat")) {
                continue;
            }
            Transform tr = enc.transforms.get(u);
            TaurusBossEntity member = enc.members.get(u);
            if (tr == null && member != null) {
                tr = new Transform(new Vec(member.getX(),
                        member.getY(), member.getZ()),
                        member.getYRot());
                enc.transforms.put(u, tr);
            }
            if (tr != null) {
                positions.put(u, tr);
            }
        }
        List<Target> targets = new ArrayList<>();
        Map<UUID, Player> byId = new HashMap<>();
        for (Player p : server.players()) {
            if (!p.isAlive() || p.isCreative() || p.isSpectator()) {
                continue;
            }
            boolean near = false;
            for (TaurusBossEntity member : enc.members.values()) {
                if (member.isAlive()
                        && p.distanceToSqr(member) < 40.0 * 40.0) {
                    near = true;
                    break;
                }
            }
            if (!near) {
                continue;
            }
            byId.put(p.getUUID(), p);
            targets.add(new Target(p.getUUID(),
                    new Vec(p.getX(), p.getY(), p.getZ()),
                    Math.max(0.1, (double) p.getBbWidth()),
                    Math.max(0.1, (double) p.getBbHeight())));
        }
        List<Impact> impacts = enc.fight.tick(positions, targets);
        for (Impact impact : impacts) {
            Player victim = byId.get(impact.target());
            TaurusBossEntity source = enc.members.get(impact.source());
            if (victim == null || !victim.isAlive()
                    || source == null) {
                continue;
            }
            // Host-side occlusion (specification note).
            if (!source.hasLineOfSight(victim)) {
                continue;
            }
            victim.invulnerableTime = 0;
            if (victim.hurt(server.damageSources()
                    .mobAttack(source), impact.damage())) {
                if (impact.staggerTicks() > 0) {
                    victim.addEffect(new MobEffectInstance(
                            MobEffects.MOVEMENT_SLOWDOWN,
                            impact.staggerTicks(), 1));
                }
                server.sendParticles(ParticleTypes.CRIT,
                        victim.getX(), victim.getY() + 1.0,
                        victim.getZ(), 14, 0.4, 0.4, 0.4, 0.1);
            }
        }
        // Prune dead members / finished encounters.
        enc.members.values().removeIf(m -> !m.isAlive()
                && m.dyingTicks < 0);
        if (enc.members.isEmpty()) {
            ENCOUNTERS.remove(groupId(), enc);
        }
    }

    private void playSkillSound(ServerLevel server, String skill) {
        switch (skill) {
            case "smash", "cleave" -> server.playSound(null,
                    blockPosition(), SoundEvents.RAVAGER_STEP,
                    SoundSource.HOSTILE, 2.0F, 0.5F);
            case "bolt", "roar" -> server.playSound(null,
                    blockPosition(), SoundEvents.RAVAGER_ROAR,
                    SoundSource.HOSTILE, 2.0F, 0.7F);
            default -> server.playSound(null, blockPosition(),
                    SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE,
                    1.6F, 0.6F);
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

    /** Discard helper for the Aincrad reset (all group members). */
    public static List<TaurusBossEntity> groupMembers(
            ServerLevel level, AABB box) {
        return level.getEntitiesOfClass(TaurusBossEntity.class, box);
    }
}
