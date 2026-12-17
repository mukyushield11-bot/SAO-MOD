package com.example.saomod.entity;

import com.example.saomod.entity.cube.CubeFight;
import com.example.saomod.entity.cube.CubeFight.Direction;
import com.example.saomod.entity.cube.CubeFight.Frame;
import com.example.saomod.entity.cube.CubeFight.Hit;
import com.example.saomod.entity.cube.CubeFight.Page;
import com.example.saomod.entity.cube.CubeFight.Phase;
import com.example.saomod.entity.cube.CubeFight.Pose;
import com.example.saomod.entity.cube.CubeFight.Result;
import com.example.saomod.network.ModNetwork;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * fix543: The Irrational Cube, floor-6 boss, from the
 * IrrationalCube-01 GeckoLib model (27 pieces, 28 bones, 189
 * cubes, ~12 blocks a side, centre 8 blocks above the origin;
 * replaces the catalog kit boss 百箱喰らいマルク for this
 * floor, whose catalog entry stays).
 *
 * <p>The fight follows the IrrationalCube-01 specification via
 * the supplied server logic (CubeFight/Tablet, unmodified
 * except package), at the standard 2x speed: the door holds
 * nine original Sudoku puzzles (right-click the cube to open
 * the door screen; each solved puzzle reveals one digit of
 * the code), or an NPC can be asked to decode them at
 * 8,000 ticks per puzzle (72,000 ticks, about one hour, for
 * all nine; the 9-second figure is the HTML preview only).
 * Once the code is complete the cube is invulnerable: hits
 * rotate the struck row/column of nine pieces by 90 degrees
 * (direction from the attacker's look/projectile tangent,
 * provisional) until one face shows the code, which unlocks
 * it. Then damage applies (HP 2400, placeholder). On defeat
 * it breaks into green and white shards that rise and vanish
 * over the 17-tick (2x) defeat clip, then dies for real.
 *
 * <p>Piece transforms come from CubeFight.frame() on the
 * server and are synced to nearby clients every tick outside
 * the door phase; the renderer applies them to the piece
 * bones (the single-turn clips are initial-pose only and are
 * not used, per the README). The root plays idle / awaken /
 * hit / defeat. Local axes: +X viewer right (boss's left),
 * +Y up, +Z toward the entrance (boss's facing); the cube
 * never moves or turns after spawning.
 */
public class IrrationalCubeEntity extends BossEntity
        implements GeoEntity {

    public static final String ID = "irrational_cube";

    public static final int CLIP_IDLE = 0;
    public static final int CLIP_AWAKEN = 1;
    public static final int CLIP_HIT = 2;
    public static final int CLIP_DEFEAT = 3;

    private static final EntityDataAccessor<Integer> DATA_CLIP =
            SynchedEntityData.defineId(IrrationalCubeEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(IrrationalCubeEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(IrrationalCubeEntity.class,
                    EntityDataSerializers.INT);

    private static final DustParticleOptions GREEN_SHARD =
            new DustParticleOptions(new Vector3f(0.25F, 0.95F,
                    0.45F), 1.6F);
    private static final DustParticleOptions WHITE_SHARD =
            new DustParticleOptions(new Vector3f(1.0F, 1.0F,
                    1.0F), 1.6F);

    private final CubeFight fight = new CubeFight();
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private int seq;
    private int prevClip = CLIP_IDLE;
    private boolean originLocked;
    private double originX;
    private double originY;
    private double originZ;
    private float originYaw;
    private boolean npcRequested;
    private int clipTicks;
    private DamageSource deathSource;
    private boolean deathStarted;

    // Client-side piece poses (synced by CubeFramePacket).
    private float[][] prevPoses;
    private float[][] poses;
    private long poseTick = -1;

    public IrrationalCubeEntity(EntityType<? extends Monster> type,
                                Level level) {
        super(type, level, Kind.IRRATIONAL_CUBE);
        this.xpReward = 900;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_CLIP, CLIP_IDLE);
        entityData.define(DATA_SEQ, 0);
        entityData.define(DATA_PHASE, Phase.DOOR.ordinal());
    }

    public int getClip() {
        return entityData.get(DATA_CLIP);
    }

    public int getSeq() {
        return entityData.get(DATA_SEQ);
    }

    public int getPhaseOrdinal() {
        return entityData.get(DATA_PHASE);
    }

    public CubeFight fight() {
        return fight;
    }

    public boolean npcRequested() {
        return npcRequested;
    }

    /** Client: receive synced piece poses (27 x 6 floats). */
    public void clientSetPoses(float[][] newPoses) {
        prevPoses = poses;
        poses = newPoses;
        poseTick = level().getGameTime();
    }

    public float[][] clientPrevPoses() {
        return prevPoses;
    }

    public float[][] clientPoses() {
        return poses;
    }

    public long clientPoseTick() {
        return poseTick;
    }

    // ---- animation --------------------------------------------------

    private static final RawAnimation[] CLIPS = {
            RawAnimation.begin().thenLoop(
                    "animation.irrational_cube.idle"),
            RawAnimation.begin().thenPlay(
                    "animation.irrational_cube.awaken"),
            RawAnimation.begin().thenPlay(
                    "animation.irrational_cube.hit"),
            RawAnimation.begin().thenPlayAndHold(
                    "animation.irrational_cube.defeat"),
    };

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
                        state.setAndContinue(CLIPS[getClip()]);
                        return PlayState.CONTINUE;
                    }));
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    private void syncClip(int clip) {
        if (clip != prevClip) {
            seq++;
        }
        prevClip = clip;
        entityData.set(DATA_CLIP, clip);
        entityData.set(DATA_SEQ, seq);
    }

    // ---- local axes ---------------------------------------------------

    /** World vector to boss-local axes (no translation). */
    private Vec3 toLocalDir(Vec3 world) {
        double yaw = Math.toRadians(originYaw);
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double lx = Math.cos(yaw);
        double lz = Math.sin(yaw);
        return new Vec3(world.x * lx + world.z * lz, world.y,
                world.x * fx + world.z * fz);
    }

    /** World point relative to the visual centre, local axes. */
    private Vec3 toLocalCentre(Vec3 world) {
        return toLocalDir(world.subtract(originX, originY + 8.0,
                originZ));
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
        return false;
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
    }

    @Override
    protected InteractionResult mobInteract(Player player,
                                            InteractionHand hand) {
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (fight.phase() == Phase.DOOR) {
                sendDoor(serverPlayer, true);
            } else {
                serverPlayer.displayClientMessage(Component.literal(
                        "§a扉の暗号は解読済みだ"), true);
            }
        }
        return InteractionResult.CONSUME;
    }

    /** Door state snapshot for the screen (server -> client). */
    public ModNetwork.CubeDoorPacket doorPacket(boolean open) {
        List<Page> pages = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) {
            pages.add(fight.page(i));
        }
        return new ModNetwork.CubeDoorPacket(getId(), open,
                fight.phase().ordinal(), fight.code(),
                npcRequested, fight.npcRemaining(), pages);
    }

    public void sendDoor(ServerPlayer player, boolean open) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(
                () -> player), doorPacket(open));
    }

    /**
     * Door action from the screen. Server-validated: the
     * player must be near this cube; CubeFight validates the
     * puzzle state itself.
     */
    public void handleDoorAction(ServerPlayer player, int action,
                                 int page, int cell, int number) {
        if (player.distanceToSqr(this) > 24.0 * 24.0) {
            return;
        }
        Phase before = fight.phase();
        switch (action) {
            case 0 -> fight.write(page, cell, number);
            case 1 -> {
                if (fight.submit(page)) {
                    player.displayClientMessage(Component.literal(
                            "§a暗号の1桁が確定した: "
                                    + fight.code()), false);
                }
            }
            case 2 -> {
                npcRequested = true;
                fight.requestNpc(true);
            }
            case 3 -> {
                npcRequested = false;
                fight.requestNpc(false);
            }
            default -> { }
        }
        if (before == Phase.DOOR
                && fight.phase() != Phase.DOOR) {
            onDoorSolved();
        }
        sendDoor(player, false);
    }

    private void onDoorSolved() {
        npcRequested = false;
        syncClip(CLIP_AWAKEN);
        clipTicks = 40;
        if (level() instanceof ServerLevel server) {
            server.playSound(null, blockPosition(),
                    SoundEvents.BEACON_ACTIVATE,
                    SoundSource.HOSTILE, 2.5F, 0.8F);
            for (ServerPlayer p : server.players()) {
                if (p.distanceToSqr(this) < 64.0 * 64.0) {
                    p.displayClientMessage(Component.literal(
                            "§a《The Irrational Cube》の扉が開いた"),
                            false);
                }
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) {
            return super.hurt(source, amount);
        }
        if (!isAlive() || amount <= 0 || isInvulnerableTo(source)
                || deathStarted) {
            return false;
        }
        Entity attacker = source.getEntity();
        UUID attackerId = attacker != null ? attacker.getUUID()
                : new UUID(0L, 0L);
        Hit hit = contactHit(source);
        if (hit == null) {
            return false;
        }
        Direction dir = strikeDirection(source, hit);
        float mitigated = getDamageAfterMagicAbsorb(source,
                getDamageAfterArmorAbsorb(source, amount));
        if (mitigated <= 0) {
            return false;
        }
        Phase before = fight.phase();
        Result result = fight.strike(attackerId, hit, dir,
                mitigated);
        switch (result) {
            case DOOR_LOCKED -> {
                if (attacker instanceof ServerPlayer p) {
                    p.displayClientMessage(Component.literal(
                            "§7扉の暗号を解くまで傷つかない"
                                    + "（右クリックで調べる）"),
                            true);
                }
                return false;
            }
            case BUSY, INVALID, FINISHED -> {
                return false;
            }
            case TURNING -> {
                invulnerableTime = 20;
                hurtTime = 10;
                hurtDuration = 10;
                if (level() instanceof ServerLevel server) {
                    server.playSound(null, blockPosition(),
                            SoundEvents.PISTON_EXTEND,
                            SoundSource.HOSTILE, 2.0F, 0.7F);
                }
                setTargetIfPlayer(attacker);
                return true;
            }
            case HIT, LAST_ATTACK -> {
                invulnerableTime = 20;
                hurtTime = 10;
                hurtDuration = 10;
                setTargetIfPlayer(attacker);
                if (result == Result.LAST_ATTACK) {
                    deathStarted = true;
                    deathSource = source;
                    setHealth(1.0F);
                    syncClip(CLIP_DEFEAT);
                } else {
                    setHealth((float) fight.hp());
                    syncClip(CLIP_HIT);
                    clipTicks = 12;
                }
                if (level() instanceof ServerLevel server) {
                    server.playSound(null, blockPosition(),
                            SoundEvents.ANVIL_LAND,
                            SoundSource.HOSTILE, 1.8F, 1.1F);
                }
                return true;
            }
        }
        return false;
    }

    private void setTargetIfPlayer(Entity attacker) {
        if (attacker instanceof Player player
                && !player.isCreative() && !player.isSpectator()) {
            setTarget(player);
            setLastHurtByMob(player);
        }
    }

    /** Struck panel from the contact point (README locate). */
    private Hit contactHit(DamageSource source) {
        Entity direct = source.getDirectEntity();
        Entity attacker = source.getEntity();
        Vec3 contact = null;
        if (direct != null && direct == attacker
                && attacker instanceof LivingEntity living) {
            Vec3 eye = living.getEyePosition();
            Vec3 end = eye.add(living.getViewVector(1.0F)
                    .scale(12.0));
            contact = getBoundingBox().clip(eye, end)
                    .orElse(null);
            if (contact == null) {
                contact = eye.add(living.getViewVector(1.0F)
                        .scale(4.0));
            }
        } else if (direct != null && direct != attacker) {
            contact = direct.position()
                    .add(0.0, direct.getBbHeight() * 0.5, 0.0);
        } else if (source.getSourcePosition() != null) {
            contact = source.getSourcePosition();
        }
        if (contact == null) {
            return null;
        }
        Vec3 rel = toLocalCentre(contact);
        Hit hit = CubeFight.locate(rel.x, rel.y, rel.z);
        if (hit != null) {
            return hit;
        }
        // Clamp onto the surface cube and retry (melee entry
        // points can sit inside the AABB, below the centre).
        double x = clamp(rel.x), y = clamp(rel.y),
                z = clamp(rel.z);
        double max = Math.max(Math.abs(x),
                Math.max(Math.abs(y), Math.abs(z)));
        if (max < 0.001) {
            return new Hit(0, 1, 1);
        }
        double s = 6.0 / max;
        return CubeFight.locate(x * s, y * s, z * s);
    }

    private static double clamp(double v) {
        return Math.max(-6.0, Math.min(6.0, v));
    }

    /**
     * Swipe direction (provisional): the dominant tangent
     * component of the attacker's look (melee) or projectile
     * velocity, in the struck face's local axes.
     */
    private Direction strikeDirection(DamageSource source,
                                      Hit hit) {
        Entity direct = source.getDirectEntity();
        Entity attacker = source.getEntity();
        Vec3 motion;
        if (direct != null && direct == attacker
                && attacker instanceof LivingEntity living) {
            motion = living.getViewVector(1.0F);
        } else if (direct != null) {
            motion = direct.getDeltaMovement();
        } else {
            motion = new Vec3(0.0, 0.0, -1.0);
        }
        Vec3 local = toLocalDir(motion);
        // Face tangent axes U (right) and V (up), CubeFight.
        double[][] u = {{1, 0, 0}, {0, 0, -1}, {-1, 0, 0},
                {0, 0, 1}, {1, 0, 0}, {1, 0, 0}};
        double[][] v = {{0, 1, 0}, {0, 1, 0}, {0, 1, 0},
                {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};
        int f = hit.face();
        double du = local.x * u[f][0] + local.y * u[f][1]
                + local.z * u[f][2];
        double dv = local.x * v[f][0] + local.y * v[f][1]
                + local.z * v[f][2];
        if (Math.abs(du) >= Math.abs(dv)) {
            return du >= 0 ? Direction.RIGHT : Direction.LEFT;
        }
        return dv >= 0 ? Direction.UP : Direction.DOWN;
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
        setPos(originX, originY, originZ);
        setDeltaMovement(Vec3.ZERO);
        setYRot(originYaw);
        setYBodyRot(originYaw);
        setYHeadRot(originYaw);

        Phase before = fight.phase();
        fight.tick();
        Phase phase = fight.phase();
        if (entityData.get(DATA_PHASE) != phase.ordinal()) {
            entityData.set(DATA_PHASE, phase.ordinal());
        }
        if (before == Phase.DOOR && phase != Phase.DOOR) {
            onDoorSolved();
        }
        if (before == Phase.UNLOCK
                && phase == Phase.VULNERABLE) {
            server.playSound(null, blockPosition(),
                    SoundEvents.BEACON_POWER_SELECT,
                    SoundSource.HOSTILE, 2.5F, 1.2F);
            for (ServerPlayer p : server.players()) {
                if (p.distanceToSqr(this) < 64.0 * 64.0) {
                    p.displayClientMessage(Component.literal(
                            "§a無敵が解除された"), false);
                }
            }
        }
        if (clipTicks > 0 && --clipTicks == 0
                && !deathStarted) {
            syncClip(CLIP_IDLE);
        }
        if (phase != Phase.DOOR) {
            syncFrame(server);
        }
        if (phase == Phase.DEFEAT) {
            spawnShards(server);
        }
        if (phase == Phase.REMOVED && deathStarted) {
            deathStarted = false;
            setHealth(0.0F);
            die(deathSource != null ? deathSource
                    : server.damageSources().generic());
        }
    }

    /** Sync piece poses to nearby clients. */
    private void syncFrame(ServerLevel server) {
        Frame frame = fight.frame(0.0);
        float[][] data = new float[27][6];
        for (Pose pose : frame.poses()) {
            data[pose.piece()] = new float[]{
                    (float) pose.x(), (float) pose.y(),
                    (float) pose.z(), (float) pose.rx(),
                    (float) pose.ry(), (float) pose.rz()};
        }
        ModNetwork.CubeFramePacket packet =
                new ModNetwork.CubeFramePacket(getId(), data);
        for (ServerPlayer p : server.players()) {
            if (p.distanceToSqr(this) < 80.0 * 80.0) {
                ModNetwork.CHANNEL.send(
                        PacketDistributor.PLAYER.with(() -> p),
                        packet);
            }
        }
    }

    /**
     * Defeat: green and white shards rise and vanish (the
     * SAO Shatter effect from the README; that MOD is not in
     * this repo, so dust/end-rod particles approximate the
     * triangular shards).
     */
    private void spawnShards(ServerLevel server) {
        for (int i = 0; i < 36; i++) {
            double x = originX + (random.nextDouble() - 0.5) * 11.0;
            double y = originY + 2.0 + random.nextDouble() * 11.0;
            double z = originZ + (random.nextDouble() - 0.5) * 11.0;
            double vx = (random.nextDouble() - 0.5) * 0.08;
            double vy = 0.16 + random.nextDouble() * 0.22;
            double vz = (random.nextDouble() - 0.5) * 0.08;
            server.sendParticles(
                    i % 2 == 0 ? GREEN_SHARD : WHITE_SHARD,
                    x, y, z, 0, vx, vy, vz, 1.0);
            if (i % 6 == 0) {
                server.sendParticles(ParticleTypes.END_ROD,
                        x, y, z, 0, vx, vy, vz, 1.0);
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
