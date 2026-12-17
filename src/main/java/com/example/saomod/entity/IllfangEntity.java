package com.example.saomod.entity;

import com.example.saomod.ModEntities;
import com.example.saomod.entity.illfang.IllfangFight;
import com.example.saomod.entity.illfang.IllfangFight.Move;
import com.example.saomod.entity.illfang.IllfangFight.Pos;
import com.example.saomod.entity.illfang.IllfangFight.Rig;
import com.example.saomod.entity.illfang.IllfangFight.Step;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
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
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * fix526: イルファング・ザ・コボルト・ロード, floor-1 boss,
 * replaced by the Illfang-01 GeckoLib models (axe form 1,061
 * cubes / nodachi form 1,018 cubes; far below the 102k-cube
 * model that froze the client, so no baked-mesh substitute is
 * needed). The old BossModel/BossSpriteData/rig model is
 * deleted.
 *
 * <p>The fight follows the Illfang-01 specification via the
 * supplied server logic (IllfangFight, package name only
 * changed): axe chop / shield bash, at HP 25% he discards axe
 * and buckler and draws the nodachi (same entity, rig +
 * texture + animation switch), then cleave and the sensha
 * spin when surrounded (2+ players 90+ degrees apart within
 * 6 blocks, 180-tick cooldown, one hit per player per spin).
 * Three ruin kobold sentinels guard him (RuinSentinelEntity,
 * spawned once per fight via placeGuards; killed slots do not
 * respawn). Numbers are the specification's initial values
 * (placeholder): HP 800, chop 10 / bash 5 / cleave 13 /
 * sensha 16.
 *
 * <p>Drops (コート・オブ・ミッドナイト guaranteed), Col payout
 * and floor-boss progression stay with the BossEntity base.
 * Note the katana is Kagachi's drop since fix412, not
 * Illfang's.
 */
public class IllfangEntity extends BossEntity
        implements GeoEntity, IllfangActor {

    private static final EntityDataAccessor<Integer> DATA_RIG =
            SynchedEntityData.defineId(IllfangEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MOVE =
            SynchedEntityData.defineId(IllfangEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SEQ =
            SynchedEntityData.defineId(IllfangEntity.class,
                    EntityDataSerializers.INT);

    private IllfangFight fight = IllfangFight.boss();
    private final AnimatableInstanceCache geoCache =
            GeckoLibUtil.createInstanceCache(this);
    private Rig prevRig = Rig.AXE;
    private Move prevMove = Move.IDLE;
    private int seq;
    private boolean guardsPlaced;

    public IllfangEntity(EntityType<? extends Monster> type,
                         Level level) {
        super(type, level, Kind.ILLFANG);
        this.xpReward = 500;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_RIG, Rig.AXE.ordinal());
        entityData.define(DATA_MOVE, Move.IDLE.ordinal());
        entityData.define(DATA_SEQ, 0);
    }

    @Override
    public int getRigOrdinal() {
        return entityData.get(DATA_RIG);
    }

    @Override
    public int getMoveOrdinal() {
        return entityData.get(DATA_MOVE);
    }

    @Override
    public int getSeq() {
        return entityData.get(DATA_SEQ);
    }

    @Override
    public void registerControllers(
            AnimatableManager.ControllerRegistrar controllers) {
        IllfangActor.registerControllers(controllers, this);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // ---- AI / fight -------------------------------------------------

    @Override
    protected void registerGoals() {
        // No navigation/melee goals: movement is fight-driven.
        // Target tracking only feeds the boss HUD / aggro.
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                this, Player.class, 10, true, false,
                target -> !isAlliedSummon()
                        && target instanceof Player p
                        && !p.isCreative() && !p.isSpectator()));
    }

    /** The old sentinel-summon special is replaced by the
     *  Illfang-01 fight; BossEntity.tick must not fire it. */
    @Override
    protected double specialRange() {
        return 0.0;
    }

    @Override
    protected void specialAttack(LivingEntity target) {
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        // No vanilla melee: the clips are the attack.
        return false;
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
        LivingEntity target = getTarget();
        if (!guardsPlaced && target instanceof Player player
                && player.isAlive() && !player.isCreative()
                && !player.isSpectator()) {
            guardsPlaced = placeGuards(player);
        }
        Step step = IllfangActor.drive(this, fight);
        if (step.rig() != prevRig || step.move() != prevMove) {
            seq++;
            IllfangActor.playMoveSound(this, step.move());
        }
        prevRig = step.rig();
        prevMove = step.move();
        entityData.set(DATA_RIG, step.rig().ordinal());
        entityData.set(DATA_MOVE, step.move().ordinal());
        entityData.set(DATA_SEQ, seq);
    }

    /**
     * Spawn the three ruin kobold sentinels (once per fight;
     * placeGuards only retries slots that never spawned, and
     * the mask persists in the fight snapshot). Proposed spots
     * that are blocked search outward for a clear floor.
     */
    private boolean placeGuards(Player target) {
        ServerLevel server = (ServerLevel) level();
        return fight.placeGuards(
                new Pos(getX(), getY(), getZ()),
                (slot, proposed, maxHp) -> {
                    RuinSentinelEntity sentinel = ModEntities
                            .RUIN_KOBOLD_SENTINEL.get().create(server);
                    if (sentinel == null) {
                        return false;
                    }
                    sentinel.setSlot(slot);
                    if (!findSpot(server, sentinel, proposed)) {
                        return false;
                    }
                    sentinel.setPersistenceRequired();
                    sentinel.getPersistentData().putInt(
                            com.example.saomod.aincrad.Aincrad.TAG_FLOOR,
                            getPersistentData().getInt(
                                    com.example.saomod.aincrad.Aincrad
                                            .TAG_FLOOR));
                    sentinel.setTarget(target);
                    boolean added = server.addFreshEntity(sentinel);
                    if (added) {
                        server.sendParticles(
                                net.minecraft.core.particles
                                        .ParticleTypes.SMOKE,
                                sentinel.getX(), sentinel.getY() + 1.0,
                                sentinel.getZ(), 20, 0.4, 0.8, 0.4,
                                0.02);
                    }
                    return added;
                });
    }

    /** Proposed feet, else ring-search for solid floor + clear
     *  space for the 3.1-block sentinel. */
    private boolean findSpot(ServerLevel server,
                             RuinSentinelEntity sentinel, Pos proposed) {
        for (int ring = 0; ring <= 4; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    double x = proposed.x() + dx;
                    double z = proposed.z() + dz;
                    for (int dy = 2; dy >= -2; dy--) {
                        double y = Math.floor(proposed.y()) + dy;
                        BlockPos below = BlockPos.containing(x, y - 1, z);
                        if (!server.getBlockState(below)
                                .isSolidRender(server, below)) {
                            continue;
                        }
                        sentinel.moveTo(x, y, z, getYRot(), 0.0F);
                        if (server.noCollision(sentinel)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    // ---- persistence ------------------------------------------------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        IllfangActor.saveSnapshot(tag, fight);
        tag.putBoolean("SaoGuardsPlaced", guardsPlaced);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        IllfangFight restored = IllfangActor.loadSnapshot(tag);
        if (restored != null) {
            fight = restored;
            prevRig = restored.snapshot().rig();
            prevMove = restored.snapshot().move();
            entityData.set(DATA_RIG, prevRig.ordinal());
            entityData.set(DATA_MOVE, prevMove.ordinal());
        }
        guardsPlaced = tag.getBoolean("SaoGuardsPlaced");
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
