package com.example.saomod.entity;

import com.example.saomod.ModGunItems;
import com.example.saomod.ModItems;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * fix350: the gunman of the 総督府 mini-game "Untouchable!".
 *
 * <p>He stands on the platform at the far end of a straight wooden
 * lane (built by {@code UntouchableArena} near the 総督府
 * merchants). A player who sneaks in the start zone pays the entry
 * fee and, after a short countdown, runs down the lane at him. He
 * fires a pistol at the runner: every shot is telegraphed by a red
 * 弾道予測線 for a few ticks first, so it can be dodged by
 * strafing / jumping / sneaking, exactly like the GGO original.
 * One hit (or leaving the lane, or running out of time) ends the
 * attempt and sends the player back to the entrance. Touching the
 * gunman clears the game and pays out the prize pool.
 *
 * <p>The pool starts at {@link #INITIAL_POOL} credits; each entry
 * fee is added to it, and a clear pays the whole pool and resets
 * it to the initial amount. Numbers are placeholders.
 */
public class UntouchableGunmanEntity extends PathfinderMob {

    public static final int INITIAL_POOL = 2000;
    public static final int ENTRY_FEE = 200;
    /** Lane length in blocks, start zone to the gunman's platform. */
    public static final int LANE_LENGTH = 24;

    private static final DustParticleOptions PREDICTION_LINE =
            new DustParticleOptions(new Vector3f(1.0F, 0.15F, 0.15F), 1.1F);

    private enum Phase { IDLE, COUNTDOWN, RUNNING }

    // Arena geometry, set by UntouchableArena when the lane is built.
    @Nullable
    private BlockPos startPos;
    private Direction laneDir = Direction.SOUTH;
    private int pool = INITIAL_POOL;

    // Current attempt (not saved; a reload simply cancels it).
    private Phase phase = Phase.IDLE;
    @Nullable
    private UUID challenger;
    private int phaseTicks;
    private int nextShotTick;
    private int telegraphEndTick = -1;
    @Nullable
    private Vec3 aimPoint;
    private int cooldownTicks;
    /** fix350 detail: purple lines crossed this attempt; each one
     *  makes him shoot faster. The last (red) line triggers the
     *  quick-draw barrage with no prediction line. */
    private int linesCrossed;
    private boolean finalLine;
    private static final double[] SPEED_LINES = {4, 8, 12, 16, 20};
    private static final double FINAL_LINE = 22.0;

    public UntouchableGunmanEntity(EntityType<? extends PathfinderMob> type,
                                   Level level) {
        super(type, level);
        setInvulnerable(true);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        setItemSlot(EquipmentSlot.MAINHAND,
                new ItemStack(ModGunItems.COLT_DOUBLE_EAGLE.get()));
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void registerGoals() {
        // Stationary: he only turns to face the challenger / visitors.
    }

    public void setArena(BlockPos start, Direction dir) {
        this.startPos = start.immutable();
        this.laneDir = dir;
    }

    public boolean hasArena() {
        return startPos != null;
    }

    public int pool() {
        return pool;
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source,
                        float amount) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        player.displayClientMessage(Component.literal(
                "Untouchable! スタート地点でスニークすると開始"
                        + "（参加料" + ENTRY_FEE + "クレジット／賞金"
                        + pool + "クレジット）。弾を避けて俺にタッチしな！"),
                false);
        return InteractionResult.CONSUME;
    }

    // ------------------------------------------------------------ game

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        setDeltaMovement(Vec3.ZERO);
        if (cooldownTicks > 0) {
            cooldownTicks--;
        }
        if (startPos == null) {
            return;
        }
        switch (phase) {
            case IDLE -> tickIdle(server);
            case COUNTDOWN -> tickCountdown(server);
            case RUNNING -> tickRunning(server);
        }
    }

    /** Local lane coordinates: along (0 at start, LANE_LENGTH at the
     *  platform) and across (0 at the centre line). */
    private double[] laneCoords(Vec3 pos) {
        Vec3 rel = pos.subtract(Vec3.atCenterOf(startPos));
        double along = rel.x * laneDir.getStepX()
                + rel.z * laneDir.getStepZ();
        double across = rel.x * laneDir.getClockWise().getStepX()
                + rel.z * laneDir.getClockWise().getStepZ();
        return new double[] {along, across};
    }

    private boolean inStartZone(Player player) {
        double[] c = laneCoords(player.position());
        return c[0] >= -1.5 && c[0] <= 2.5 && Math.abs(c[1]) <= 2.5
                && Math.abs(player.getY() - startPos.getY()) <= 2.5;
    }

    private void tickIdle(ServerLevel server) {
        // Face whoever is closest in front of the lane.
        Player nearest = server.getNearestPlayer(this, 32.0);
        if (nearest != null) {
            getLookControl().setLookAt(nearest, 30.0F, 30.0F);
        }
        if (cooldownTicks > 0) {
            return;
        }
        for (ServerPlayer player : server.players()) {
            if (!player.isAlive() || !inStartZone(player)) {
                continue;
            }
            if (player.isShiftKeyDown()) {
                tryStart(server, player);
                return;
            }
            if (tickCount % 40 == 0) {
                player.displayClientMessage(Component.literal(
                        "Untouchable! スニークでスタート（参加料"
                                + ENTRY_FEE + "／賞金" + pool
                                + "クレジット）"), true);
            }
        }
    }

    private void tryStart(ServerLevel server, ServerPlayer player) {
        if (!player.isCreative()) {
            int credits = 0;
            for (ItemStack stack : player.getInventory().items) {
                if (stack.is(ModItems.CREDIT.get())) {
                    credits += stack.getCount();
                }
            }
            if (credits < ENTRY_FEE) {
                player.displayClientMessage(Component.literal(
                        "クレジットが足りない（参加料" + ENTRY_FEE + "）"),
                        true);
                playSound(SoundEvents.VILLAGER_NO, 0.8F, 1.2F);
                cooldownTicks = 40;
                return;
            }
            int left = ENTRY_FEE;
            for (ItemStack stack : player.getInventory().items) {
                if (left <= 0) {
                    break;
                }
                if (stack.is(ModItems.CREDIT.get())) {
                    int take = Math.min(left, stack.getCount());
                    stack.shrink(take);
                    left -= take;
                }
            }
            pool += ENTRY_FEE;
        }
        challenger = player.getUUID();
        linesCrossed = 0;
        finalLine = false;
        phase = Phase.COUNTDOWN;
        phaseTicks = 0;
        // Line the runner up on the start mark, facing the gunman.
        float yaw = laneDir.toYRot();
        player.teleportTo(server, startPos.getX() + 0.5, startPos.getY(),
                startPos.getZ() + 0.5, yaw, 0.0F);
        announce(server, player.getName().getString()
                + " が Untouchable! に挑戦！賞金" + pool + "クレジット");
    }

    private void tickCountdown(ServerLevel server) {
        ServerPlayer player = challengerPlayer(server);
        if (player == null) {
            endAttempt();
            return;
        }
        getLookControl().setLookAt(player, 30.0F, 30.0F);
        phaseTicks++;
        if (phaseTicks % 20 == 0 && phaseTicks <= 60) {
            int count = 3 - phaseTicks / 20 + 1;
            player.displayClientMessage(Component.literal(
                    count > 0 ? String.valueOf(count) : "GO!"), true);
            playSound(count > 0 ? SoundEvents.NOTE_BLOCK_HAT.value()
                    : SoundEvents.NOTE_BLOCK_BELL.value(), 1.0F, 1.4F);
        }
        if (phaseTicks >= 70) {
            phase = Phase.RUNNING;
            phaseTicks = 0;
            nextShotTick = 25;
            telegraphEndTick = -1;
            player.displayClientMessage(
                    Component.literal("GO! 弾を避けてタッチしろ！"), true);
        }
    }

    private void tickRunning(ServerLevel server) {
        ServerPlayer player = challengerPlayer(server);
        if (player == null || !player.isAlive()) {
            endAttempt();
            return;
        }
        phaseTicks++;
        getLookControl().setLookAt(player, 40.0F, 40.0F);

        // Clear: run up and touch the gunman.
        double dx = player.getX() - getX();
        double dz = player.getZ() - getZ();
        if (dx * dx + dz * dz <= 2.4 * 2.4
                && Math.abs(player.getY() - getY()) <= 2.5) {
            clear(server, player);
            return;
        }
        double[] c = laneCoords(player.position());
        if (c[0] < -3.0 || c[0] > LANE_LENGTH + 5.0
                || Math.abs(c[1]) > 4.5
                || player.getY() < startPos.getY() - 3.0
                || player.getY() > startPos.getY() + 6.0) {
            fail(server, player, "コースアウト！");
            return;
        }
        while (linesCrossed < SPEED_LINES.length
                && c[0] >= SPEED_LINES[linesCrossed]) {
            linesCrossed++;
            player.displayClientMessage(Component.literal(
                    "ライン通過！射撃速度アップ（" + linesCrossed
                            + "/" + SPEED_LINES.length + "）"), true);
            playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 1.0F,
                    1.0F + linesCrossed * 0.15F);
        }
        if (!finalLine && c[0] >= FINAL_LINE) {
            finalLine = true;
            telegraphEndTick = -1;
            nextShotTick = Math.min(nextShotTick, phaseTicks + 4);
            player.displayClientMessage(Component.literal(
                    "最後のライン！早打ち（弾道予測線なし）！"), true);
            playSound(SoundEvents.NOTE_BLOCK_BELL.value(), 1.0F, 0.7F);
        }
        if (phaseTicks > 1200) {
            fail(server, player, "タイムアップ！");
            return;
        }

        double dist = distanceTo(player);
        if (telegraphEndTick >= 0) {
            if (!finalLine) {
                drawPredictionLine(server);
            }
            if (phaseTicks >= telegraphEndTick) {
                telegraphEndTick = -1;
                if (fire(server, player)) {
                    return; // hit -> attempt over
                }
                int interval = dist > 18 ? 26 : dist > 12 ? 22
                        : dist > 7 ? 18 : 14;
                // Each purple line stepped on speeds him up.
                interval = Math.max(8, interval - linesCrossed * 2);
                // Close in he sometimes double-taps.
                if (dist <= 10 && random.nextFloat() < 0.35F) {
                    interval = Math.min(interval, 10);
                }
                // Final line: quick-draw barrage, no prediction.
                if (finalLine) {
                    interval = 7;
                }
                nextShotTick = phaseTicks + interval
                        + random.nextInt(5);
            }
        } else if (phaseTicks >= nextShotTick) {
            beginTelegraph(player, dist);
        }
    }

    private void beginTelegraph(ServerPlayer player, double dist) {
        int telegraph = dist > 18 ? 14 : dist > 10 ? 11 : 8;
        telegraph = Math.max(5, telegraph - linesCrossed);
        if (finalLine) {
            // Quick draw: fires almost immediately, no line shown.
            telegraph = 1;
        }
        // Aim where the runner is now (plus a little lead close in),
        // so a strafe / jump / sneak after the line appears dodges.
        Vec3 velocity = player.getDeltaMovement();
        double lead = finalLine ? 1.5
                : dist > 12 ? 0.0 : telegraph * 0.35;
        aimPoint = player.position().add(0.0, 1.0, 0.0)
                .add(velocity.x * lead, 0.0, velocity.z * lead);
        if (dist > 16) {
            aimPoint = aimPoint.add((random.nextFloat() - 0.5) * 0.6, 0.0,
                    (random.nextFloat() - 0.5) * 0.6);
        }
        telegraphEndTick = phaseTicks + telegraph;
    }

    private Vec3 muzzle() {
        return getEyePosition().add(getLookAngle().scale(0.6))
                .add(0.0, -0.15, 0.0);
    }

    private void drawPredictionLine(ServerLevel server) {
        if (aimPoint == null) {
            return;
        }
        Vec3 from = muzzle();
        Vec3 to = aimPoint.add(aimPoint.subtract(from).normalize()
                .scale(2.0));
        double length = from.distanceTo(to);
        int steps = Math.max(2, (int) (length / 0.5));
        for (int i = 1; i <= steps; i++) {
            Vec3 p = from.lerp(to, (double) i / steps);
            server.sendParticles(PREDICTION_LINE, p.x, p.y, p.z,
                    1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** Fire along the telegraphed line. Returns true on a hit. */
    private boolean fire(ServerLevel server, ServerPlayer player) {
        swing(InteractionHand.MAIN_HAND);
        Vec3 from = muzzle();
        server.playSound(null, getX(), getY(), getZ(),
                SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE,
                0.35F, 1.8F);
        server.sendParticles(ParticleTypes.FLAME, from.x, from.y, from.z,
                4, 0.05, 0.05, 0.05, 0.01);
        if (aimPoint == null) {
            return false;
        }
        Vec3 dir = aimPoint.subtract(from).normalize();
        Vec3 end = from.add(dir.scale(from.distanceTo(aimPoint) + 3.0));
        // Tracer.
        int steps = Math.max(2, (int) (from.distanceTo(end) / 0.7));
        for (int i = 1; i <= steps; i++) {
            Vec3 p = from.lerp(end, (double) i / steps);
            server.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z,
                    1, 0.0, 0.0, 0.0, 0.0);
        }
        Vec3 centre = player.position().add(0.0, 0.9, 0.0);
        double hitDist = distancePointToSegment(centre, from, end);
        if (hitDist <= 0.55) {
            server.sendParticles(ParticleTypes.CRIT, centre.x, centre.y,
                    centre.z, 12, 0.2, 0.2, 0.2, 0.05);
            if (!player.isCreative()) {
                player.hurt(damageSources().mobAttack(this), 1.0F);
            }
            fail(server, player, "被弾！");
            return true;
        }
        return false;
    }

    private static double distancePointToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double t = ab.lengthSqr() == 0 ? 0
                : Math.max(0.0, Math.min(1.0,
                        p.subtract(a).dot(ab) / ab.lengthSqr()));
        return p.distanceTo(a.add(ab.scale(t)));
    }

    private void clear(ServerLevel server, ServerPlayer player) {
        int prize = pool;
        pool = INITIAL_POOL;
        int left = prize;
        while (left > 0) {
            int count = Math.min(64, left);
            ItemStack stack = new ItemStack(ModItems.CREDIT.get(), count);
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
            left -= count;
        }
        server.sendParticles(ParticleTypes.FIREWORK, getX(), getY() + 2.0,
                getZ(), 60, 0.8, 0.8, 0.8, 0.08);
        playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 1.0F);
        announce(server, player.getName().getString()
                + " が Untouchable! クリア！賞金" + prize
                + "クレジット獲得！");
        endAttempt();
    }

    private void fail(ServerLevel server, ServerPlayer player,
                      String reason) {
        playSound(SoundEvents.VILLAGER_NO, 0.9F, 0.9F);
        announce(server, player.getName().getString()
                + " は Untouchable! 失敗（" + reason + "）賞金は"
                + pool + "クレジットに積み上がった");
        // Back to the entrance, just outside the start zone.
        BlockPos back = startPos.relative(laneDir.getOpposite(), 3);
        player.teleportTo(server, back.getX() + 0.5, startPos.getY(),
                back.getZ() + 0.5, laneDir.toYRot(), 0.0F);
        endAttempt();
    }

    private void endAttempt() {
        phase = Phase.IDLE;
        challenger = null;
        linesCrossed = 0;
        finalLine = false;
        aimPoint = null;
        telegraphEndTick = -1;
        cooldownTicks = 60;
    }

    @Nullable
    private ServerPlayer challengerPlayer(ServerLevel server) {
        if (challenger == null) {
            return null;
        }
        Player player = server.getPlayerByUUID(challenger);
        return player instanceof ServerPlayer sp ? sp : null;
    }

    private void announce(ServerLevel server, String text) {
        for (ServerPlayer player : server.players()) {
            if (player.distanceToSqr(this) <= 64.0 * 64.0) {
                player.displayClientMessage(Component.literal(text),
                        false);
            }
        }
    }

    // ------------------------------------------------------------ save

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("UntouchablePool", pool);
        if (startPos != null) {
            tag.putLong("UntouchableStart", startPos.asLong());
            tag.putInt("UntouchableDir", laneDir.get2DDataValue());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("UntouchablePool")) {
            pool = Math.max(INITIAL_POOL,
                    tag.getInt("UntouchablePool"));
        }
        if (tag.contains("UntouchableStart")) {
            startPos = BlockPos.of(tag.getLong("UntouchableStart"));
            laneDir = Direction.from2DDataValue(
                    tag.getInt("UntouchableDir"));
        }
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(
            net.minecraft.world.damagesource.DamageSource source) {
        return SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }
}
