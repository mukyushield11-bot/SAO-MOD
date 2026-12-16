package com.example.saomod.entity;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * fix496: GGO rental vehicles -- two-seat trike buggy (gold
 * cruiser, from the user's reference photos), one-seat bike and
 * the mechanical horse. Server-authoritative: the driver's
 * client only reports WASD / Space (VehicleInputPacket), all
 * physics runs here, so multiplayer passengers see one truth.
 *
 * Speeds (blocks/sec, placeholders): buggy 16, bike 22, mech
 * horse 18 base, 24 after 3 timed jumps, 28 after 6 (vanilla
 * horse averages ~9.5, fastest ~14.2). The horse is a skill
 * check: while galloping a stride marker cycles every 32
 * ticks (1.6s); pressing Space in the centre window leaps and
 * keeps / builds speed, missing (or never pressing) drops
 * speed to ~65% with a stumble. Heat rises while galloping
 * and on misses, falls on perfects and when slowing; full
 * heat forces a slow-down (no random dismount).
 */
public class VehicleEntity extends Entity {

    public enum Kind {
        BUGGY("二人乗りバギー", 16.0, 6, 20, 2, 120.0F),
        BIKE("バイク", 22.0, 10, 30, 1, 90.0F),
        MECH_HORSE("機械型の馬", 28.0, 15, 50, 1, 110.0F);

        private final String label;
        private final double topSpeed;
        private final int rentFee;
        private final int deposit;
        private final int seats;
        private final float maxHealth;

        Kind(String label, double topSpeed, int rentFee,
             int deposit, int seats, float maxHealth) {
            this.label = label;
            this.topSpeed = topSpeed;
            this.rentFee = rentFee;
            this.deposit = deposit;
            this.seats = seats;
            this.maxHealth = maxHealth;
        }

        public String label() {
            return label;
        }

        /** Top speed in blocks per second (horse: full combo). */
        public double topSpeed() {
            return topSpeed;
        }

        public int rentFee() {
            return rentFee;
        }

        public int deposit() {
            return deposit;
        }

        public int seats() {
            return seats;
        }

        public float maxHealth() {
            return maxHealth;
        }
    }

    /** Stride-check cycle for the mech horse (1.6 seconds). */
    public static final int STRIDE_TICKS = 32;
    /** Centre of the stride cycle = the perfect moment. */
    public static final int STRIDE_CENTRE = STRIDE_TICKS / 2;

    private static final EntityDataAccessor<Float> DATA_SPEED =
            SynchedEntityData.defineId(VehicleEntity.class,
                    EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HEALTH =
            SynchedEntityData.defineId(VehicleEntity.class,
                    EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_LEAN =
            SynchedEntityData.defineId(VehicleEntity.class,
                    EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_STEER =
            SynchedEntityData.defineId(VehicleEntity.class,
                    EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HEAT =
            SynchedEntityData.defineId(VehicleEntity.class,
                    EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_COMBO =
            SynchedEntityData.defineId(VehicleEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STRIDE =
            SynchedEntityData.defineId(VehicleEntity.class,
                    EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FLAGS =
            SynchedEntityData.defineId(VehicleEntity.class,
                    EntityDataSerializers.INT);

    public static final int FLAG_DRIFT = 1;
    public static final int FLAG_WHEELIE = 2;
    public static final int FLAG_STUMBLE = 4;
    public static final int FLAG_OVERHEAT = 8;

    private final Kind kind;

    @Nullable
    private UUID ownerId;
    private int depositPaid;
    private boolean rental;

    // Driver input (server copy, refreshed by packet; stale
    // input is dropped so a disconnect cannot run away).
    private boolean inForward;
    private boolean inBack;
    private boolean inLeft;
    private boolean inRight;
    private boolean inJump;
    private long inputTick = -1000L;
    @Nullable
    private UUID inputDriverId;

    /** Signed forward speed, blocks per tick. */
    private double speed;
    private double lean;
    private double steer;
    private float heat;
    private int combo;
    private int stride;
    private boolean strideArmed;
    private int stumbleTicks;
    private int overheatTicks;
    private int soundCooldown;
    private double lastFallDistance;
    /** Client render phase (wheel / leg cycle), advanced by
     *  distance travelled on both sides. */
    private float renderPhase;
    private double lastRenderX;
    private double lastRenderZ;
    private boolean renderPosInit;

    public float renderPhase(float partialTick) {
        return renderPhase;
    }

    public VehicleEntity(EntityType<?> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        this.blocksBuilding = true;
        setMaxUpStep(kind == Kind.MECH_HORSE ? 1.25F : 1.0F);
        entityData.set(DATA_HEALTH, kind.maxHealth());
        setNoGravity(false);
    }

    public Kind kind() {
        return kind;
    }

    @Nullable
    public UUID ownerId() {
        return ownerId;
    }

    public boolean isRental() {
        return rental;
    }

    public int depositPaid() {
        return depositPaid;
    }

    public void setRental(@Nullable UUID owner, int deposit) {
        this.ownerId = owner;
        this.depositPaid = deposit;
        this.rental = owner != null;
    }

    /** Signed forward speed in blocks per second (synced). */
    public float speedPerSecond() {
        return entityData.get(DATA_SPEED);
    }

    public float health() {
        return entityData.get(DATA_HEALTH);
    }

    public float lean() {
        return entityData.get(DATA_LEAN);
    }

    public float steerAngle() {
        return entityData.get(DATA_STEER);
    }

    public float heat() {
        return entityData.get(DATA_HEAT);
    }

    public int combo() {
        return entityData.get(DATA_COMBO);
    }

    /** Stride phase 0..STRIDE_TICKS, or -1 when not galloping. */
    public int stridePhase() {
        return entityData.get(DATA_STRIDE);
    }

    public boolean flag(int flag) {
        return (entityData.get(DATA_FLAGS) & flag) != 0;
    }

    @Nullable
    public Player driver() {
        Entity first = getFirstPassenger();
        return first instanceof Player player ? player : null;
    }

    public boolean isDriver(Player player) {
        return driver() == player;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_SPEED, 0.0F);
        // Entity's constructor calls this before kind is
        // assigned; the real value is set right after super().
        entityData.define(DATA_HEALTH, 100.0F);
        entityData.define(DATA_LEAN, 0.0F);
        entityData.define(DATA_STEER, 0.0F);
        entityData.define(DATA_HEAT, 0.0F);
        entityData.define(DATA_COMBO, 0);
        entityData.define(DATA_STRIDE, -1);
        entityData.define(DATA_FLAGS, 0);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < kind.seats();
    }

    @Nullable
    @Override
    public net.minecraft.world.entity.LivingEntity
            getControllingPassenger() {
        Entity first = getFirstPassenger();
        return first instanceof net.minecraft.world.entity
                .LivingEntity living ? living : null;
    }

    @Override
    public InteractionResult interact(Player player,
                                      InteractionHand hand) {
        if (player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide) {
            if (player.isPassenger()) {
                return InteractionResult.PASS;
            }
            boolean seatFree = getPassengers().size() < kind.seats();
            if (!seatFree) {
                player.displayClientMessage(Component.literal(
                        kind.label() + "は満席"), true);
                return InteractionResult.CONSUME;
            }
            // The renter drives. Anyone may take the buggy's
            // rear seat; a stranger cannot drive off with a
            // rental (an unowned / creative vehicle is free).
            boolean driverSeat = getPassengers().isEmpty();
            if (driverSeat && rental && ownerId != null
                    && !ownerId.equals(player.getUUID())
                    && !player.isCreative()) {
                player.displayClientMessage(Component.literal(
                        "レンタル中の" + kind.label()
                                + "（運転は借りた人だけ）"), true);
                return InteractionResult.CONSUME;
            }
            player.startRiding(this);
            if (driverSeat) {
                player.displayClientMessage(Component.literal(
                        kind.label()
                                + "：W加速 Sブレーキ A/D操舵 Space"
                                + (kind == Kind.BUGGY ? "ドリフト"
                                        : kind == Kind.BIKE
                                                ? "ウィリー"
                                                : "跳躍（タイミング）")
                                + " Shift長押し降車"), true);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** Driver input from the client packet (server only). */
    public void setInput(Player player, boolean forward,
                         boolean back, boolean left, boolean right,
                         boolean jump, boolean jumpPressed) {
        if (level().isClientSide || !isDriver(player)) {
            return;
        }
        // A rear passenger promoted by the renter dismounting
        // does not become an authorised driver.
        if (rental && ownerId != null
                && !ownerId.equals(player.getUUID())
                && !player.isCreative()) {
            return;
        }
        inputDriverId = player.getUUID();
        inForward = forward;
        inBack = back;
        inLeft = left;
        inRight = right;
        inJump = jump;
        inputTick = level().getGameTime();
        if (jumpPressed) {
            onJumpPressed();
        }
    }

    private void onJumpPressed() {
        if (!onGround()) {
            return;
        }
        switch (kind) {
            case MECH_HORSE -> horseJumpCheck();
            case BIKE -> {
                // Wheelie is held, not tapped; nothing on press.
            }
            case BUGGY -> {
                // Drift is held, not tapped.
            }
        }
    }

    /**
     * Mech-horse skill check. Pressing Space near the centre
     * of the stride cycle leaps (perfect clears ~3 blocks,
     * good ~2); pressing far off, or letting the window pass,
     * is a miss: speed x0.65, combo lost, brief stumble.
     */
    private void horseJumpCheck() {
        double mps = Math.abs(speed) * 20.0;
        if (!strideArmed) {
            if (mps < 6.0) {
                // Plain hop at low speed, no check.
                Vec3 motion = getDeltaMovement();
                setDeltaMovement(motion.x, 0.42, motion.z);
                playSound(SoundEvents.HORSE_JUMP, 0.7F, 1.1F);
            }
            return;
        }
        int off = Math.abs(stride - STRIDE_CENTRE);
        Vec3 motion = getDeltaMovement();
        if (off <= 3) {
            combo = Math.min(12, combo + 1);
            heat = Math.max(0.0F, heat - 0.12F);
            setDeltaMovement(motion.x, 0.62, motion.z);
            strideArmed = false;
            feedback("PERFECT x" + combo, 0x5EEAD4);
            playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8F,
                    1.2F + Math.min(combo, 6) * 0.06F);
            sparkle(ParticleTypes.ELECTRIC_SPARK, 10);
        } else if (off <= 7) {
            setDeltaMovement(motion.x, 0.52, motion.z);
            strideArmed = false;
            feedback("GOOD", 0xA7F3D0);
            playSound(SoundEvents.HORSE_JUMP, 0.8F, 1.0F);
        } else {
            horseMiss();
        }
    }

    private void horseMiss() {
        speed *= 0.65;
        combo = 0;
        stumbleTicks = 16;
        heat = Math.min(1.0F, heat + 0.18F);
        strideArmed = false;
        feedback("MISS…速度ダウン", 0xFCA5A5);
        playSound(SoundEvents.IRON_GOLEM_HURT, 0.7F, 0.8F);
        sparkle(ParticleTypes.SMOKE, 8);
    }

    private void feedback(String text, int colour) {
        Player driver = driver();
        if (driver != null && !level().isClientSide) {
            driver.displayClientMessage(Component.literal(text)
                    .withStyle(style -> style.withColor(colour)),
                    true);
        }
    }

    private void sparkle(net.minecraft.core.particles.ParticleOptions type,
                         int count) {
        if (level() instanceof ServerLevel server) {
            server.sendParticles(type, getX(), getY() + 0.6,
                    getZ(), count, 0.5, 0.3, 0.5, 0.02);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!renderPosInit) {
            lastRenderX = getX();
            lastRenderZ = getZ();
            renderPosInit = true;
        }
        double travelled = Math.hypot(getX() - lastRenderX,
                getZ() - lastRenderZ);
        lastRenderX = getX();
        lastRenderZ = getZ();
        // Sign by facing so reversing rolls wheels backwards.
        float facingRad = getYRot() * Mth.DEG_TO_RAD;
        double forwardDot = (getDeltaMovement().x
                * -Math.sin(facingRad)
                + getDeltaMovement().z * Math.cos(facingRad));
        renderPhase += (float) (travelled
                * (forwardDot < -0.01 ? -1.0 : 1.0) * 2.2);
        if (level().isClientSide) {
            return;
        }
        long now = level().getGameTime();
        Player currentDriver = driver();
        boolean fresh = now - inputTick <= 5
                && currentDriver != null
                && currentDriver.getUUID().equals(inputDriverId);
        boolean forward = fresh && inForward;
        boolean back = fresh && inBack;
        boolean left = fresh && inLeft;
        boolean right = fresh && inRight;
        boolean jump = fresh && inJump;

        double top = topSpeedNow() / 20.0; // blocks per tick
        boolean inWater = isInWater();
        if (inWater) {
            top *= 0.35;
        }
        if (overheatTicks > 0) {
            overheatTicks--;
            top = Math.min(top, 8.0 / 20.0);
            if (tickCount % 4 == 0) {
                sparkle(ParticleTypes.SMOKE, 3);
            }
        }
        if (stumbleTicks > 0) {
            stumbleTicks--;
        }

        // Acceleration / braking / drag.
        double accel = switch (kind) {
            case BUGGY -> 0.016;
            case BIKE -> 0.026;
            case MECH_HORSE -> 0.022;
        };
        boolean wheelie = kind == Kind.BIKE && jump && onGround()
                && speed > 0.25;
        if (forward) {
            double boost = wheelie ? 1.45 : 1.0;
            if (speed < top) {
                speed = Math.min(top,
                        speed + accel * boost
                                * (1.0 - Math.max(0.0, speed)
                                        / (top * 1.15)));
            }
        } else if (back) {
            if (speed > 0.02) {
                speed = Math.max(0.0, speed - 0.045); // brake
            } else {
                speed = Math.max(-top * 0.35, speed - accel * 0.7);
            }
        } else {
            speed *= onGround() ? 0.985 : 0.995;
            if (Math.abs(speed) < 0.004) {
                speed = 0.0;
            }
        }
        if (speed > top) {
            // Over the (possibly lowered) cap: bleed off, which
            // is what makes a horse miss / overheat felt.
            speed = Math.max(top, speed - 0.02);
        }

        // Steering: sharper at low speed, stable at high speed;
        // the buggy drifts (Space) with a much tighter turn.
        boolean drift = kind == Kind.BUGGY && jump && onGround()
                && Math.abs(speed) > 0.2;
        double steerInput = (left ? 1.0 : 0.0) - (right ? 1.0 : 0.0);
        steer += (steerInput - steer) * 0.25;
        if (Math.abs(speed) > 0.01 && steerInput != 0.0) {
            double speedFactor = Math.min(1.0,
                    Math.abs(speed) / 0.35);
            double turn = switch (kind) {
                case BUGGY -> drift ? 4.6 : 2.6;
                case BIKE -> wheelie ? 1.1 : 2.9;
                case MECH_HORSE -> 2.2;
            };
            turn *= speedFactor
                    / (1.0 + Math.abs(speed) * (drift ? 0.4 : 1.1));
            if (stumbleTicks > 0) {
                turn *= 0.4;
            }
            setYRot(getYRot() - (float) (steerInput * turn
                    * Math.signum(speed)));
        }
        if (drift) {
            speed *= 0.992;
            if (tickCount % 2 == 0) {
                sparkle(ParticleTypes.CLOUD, 2);
            }
        }

        // Lean into the turn (bike / horse most, buggy least).
        double leanTarget = -steer * Math.min(1.0,
                Math.abs(speed) / 0.8) * switch (kind) {
            case BUGGY -> 0.10;
            case BIKE -> 0.55;
            case MECH_HORSE -> 0.30;
        };
        lean += (leanTarget - lean) * 0.18;

        // Mech horse stride check + heat.
        if (kind == Kind.MECH_HORSE) {
            double mps = Math.abs(speed) * 20.0;
            boolean galloping = forward && mps >= 6.0
                    && overheatTicks <= 0;
            if (galloping) {
                if (!strideArmed && stride == 0) {
                    strideArmed = true;
                }
                stride++;
                if (strideArmed
                        && stride > STRIDE_CENTRE + 7) {
                    horseMiss();
                    stride = 0;
                } else if (stride >= STRIDE_TICKS) {
                    stride = 0;
                    strideArmed = true;
                }
                heat = Math.min(1.0F, heat + 0.0016F
                        + (combo >= 6 ? 0.0012F : 0.0F));
                if (heat >= 1.0F && overheatTicks <= 0) {
                    overheatTicks = 100;
                    combo = 0;
                    heat = 0.55F;
                    feedback("オーバーヒート！強制減速", 0xFCA5A5);
                    playSound(SoundEvents.FIRE_EXTINGUISH, 0.9F,
                            0.9F);
                }
            } else {
                stride = 0;
                strideArmed = false;
                if (mps < 10.0) {
                    heat = Math.max(0.0F, heat - 0.004F);
                }
                if (!forward && mps < 6.0) {
                    combo = 0;
                }
            }
        }

        // Motion: forward along yaw, gravity, water drag.
        float yawRad = getYRot() * Mth.DEG_TO_RAD;
        double vx = -Math.sin(yawRad) * speed;
        double vz = Math.cos(yawRad) * speed;
        Vec3 motion = getDeltaMovement();
        double vy = motion.y;
        if (onGround() && vy < 0.0) {
            vy = 0.0;
        }
        vy -= inWater ? 0.012 : 0.055;
        if (inWater) {
            vy = Math.max(vy, -0.08);
            if (tickCount % 6 == 0 && Math.abs(speed) > 0.15) {
                sparkle(ParticleTypes.SPLASH, 4);
            }
        }
        vy = Math.max(vy, -1.6);
        double beforeX = getX();
        double beforeZ = getZ();
        setDeltaMovement(vx, vy, vz);
        move(MoverType.SELF, getDeltaMovement());
        if (verticalCollision && vy > 0.0) {
            Vec3 after = getDeltaMovement();
            setDeltaMovement(after.x, 0.0, after.z);
        }
        double moved = Math.hypot(getX() - beforeX,
                getZ() - beforeZ);
        if (horizontalCollision && Math.abs(speed) > 0.35
                && moved < Math.abs(speed) * 0.35) {
            // Slammed into a wall: damage by impact speed.
            float impact = (float) (Math.abs(speed) * 20.0);
            if (impact > 9.0F) {
                damageVehicle((impact - 8.0F) * 0.9F, null);
                playSound(SoundEvents.ANVIL_LAND, 0.6F, 1.3F);
                sparkle(ParticleTypes.CRIT, 8);
            }
            speed *= 0.25;
        }

        // Landing damage (vehicle soaks most of it).
        if (onGround() && lastFallDistance > 4.5) {
            damageVehicle((float) (lastFallDistance - 4.0) * 2.2F,
                    null);
            playSound(SoundEvents.ANVIL_LAND, 0.5F, 1.1F);
        }
        lastFallDistance = onGround() ? 0.0 : fallDistance;

        if (isInLava()) {
            damageVehicle(2.0F, null);
            if (tickCount % 10 == 0) {
                sparkle(ParticleTypes.LAVA, 4);
            }
        }

        // Engine / hoof sounds, throttled.
        if (soundCooldown > 0) {
            soundCooldown--;
        }
        double mps = Math.abs(speed) * 20.0;
        if (mps > 2.0 && soundCooldown <= 0) {
            soundCooldown = kind == Kind.MECH_HORSE
                    ? Math.max(4, (int) (70.0 / mps)) : 9;
            if (kind == Kind.MECH_HORSE) {
                playSound(SoundEvents.HORSE_GALLOP, 0.55F,
                        0.9F + (float) Math.min(0.4, mps / 70.0));
            } else {
                playSound(SoundEvents.MINECART_RIDING, 0.32F,
                        0.75F + (float) Math.min(0.7, mps / 30.0));
            }
        }

        // Sync display state.
        entityData.set(DATA_SPEED, (float) (speed * 20.0));
        entityData.set(DATA_LEAN, (float) lean);
        entityData.set(DATA_STEER, (float) steer);
        entityData.set(DATA_HEAT, heat);
        entityData.set(DATA_COMBO, combo);
        entityData.set(DATA_STRIDE,
                kind == Kind.MECH_HORSE && strideArmed
                        ? stride : -1);
        int flags = 0;
        if (drift) {
            flags |= FLAG_DRIFT;
        }
        if (wheelie) {
            flags |= FLAG_WHEELIE;
        }
        if (stumbleTicks > 0) {
            flags |= FLAG_STUMBLE;
        }
        if (overheatTicks > 0) {
            flags |= FLAG_OVERHEAT;
        }
        entityData.set(DATA_FLAGS, flags);
    }

    private double topSpeedNow() {
        if (kind != Kind.MECH_HORSE) {
            return kind.topSpeed();
        }
        if (combo >= 6) {
            return 28.0;
        }
        if (combo >= 3) {
            return 24.0;
        }
        return 18.0;
    }

    @Override
    protected void positionRider(Entity passenger,
                                 MoveFunction moveFunction) {
        if (!hasPassenger(passenger)) {
            return;
        }
        int seat = getPassengers().indexOf(passenger);
        double forward;
        double up;
        double side = 0.0;
        switch (kind) {
            case BUGGY -> {
                forward = seat == 0 ? 0.15 : -0.75;
                up = 1.02;
            }
            case BIKE -> {
                forward = -0.10;
                up = 1.05;
            }
            default -> {
                forward = 0.05;
                up = 1.62;
            }
        }
        float yawRad = getYRot() * Mth.DEG_TO_RAD;
        double x = getX() - Math.sin(yawRad) * forward
                + Math.cos(yawRad) * side;
        double z = getZ() + Math.cos(yawRad) * forward
                + Math.sin(yawRad) * side;
        moveFunction.accept(passenger, x, getY() + up, z);
        passenger.setYBodyRot(getYRot());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) {
            return false;
        }
        Entity attacker = source.getEntity();
        if (attacker != null && hasPassenger(attacker)) {
            return false; // rider cannot smash own vehicle
        }
        if (source.is(net.minecraft.tags.DamageTypeTags
                .IS_FALL)) {
            return false; // handled as landing damage
        }
        damageVehicle(amount, source);
        return true;
    }

    private void damageVehicle(float amount,
                               @Nullable DamageSource source) {
        if (amount <= 0.0F || isRemoved()) {
            return;
        }
        float health = health() - amount;
        entityData.set(DATA_HEALTH, Math.max(0.0F, health));
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.CRIT, getX(),
                    getY() + 0.7, getZ(), 6, 0.5, 0.4, 0.5, 0.05);
        }
        if (health <= 0.0F) {
            destroyVehicle();
        }
    }

    private void destroyVehicle() {
        ejectPassengers();
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.EXPLOSION, getX(),
                    getY() + 0.6, getZ(), 2, 0.4, 0.3, 0.4, 0.0);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(),
                    getY() + 0.6, getZ(), 18, 0.6, 0.4, 0.6, 0.03);
        }
        playSound(SoundEvents.GENERIC_EXPLODE, 0.7F, 1.4F);
        if (rental && ownerId != null
                && level() instanceof ServerLevel server) {
            com.example.saomod.ggo.VehicleRental
                    .clearRentalRecord(server, ownerId, getUUID());
        }
        if (rental && ownerId != null) {
            Player owner = level().getPlayerByUUID(ownerId);
            if (owner != null) {
                owner.displayClientMessage(Component.literal(
                        kind.label()
                                + "が大破した（保証金は没収）"),
                        false);
            }
        }
        discard();
    }

    /** Return to the rental terminal: refund scaled by health. */
    public int refundForReturn() {
        float fraction = Math.max(0.0F,
                health() / kind.maxHealth());
        return Math.round(depositPaid * fraction);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) {
            ownerId = tag.getUUID("Owner");
        }
        depositPaid = tag.getInt("Deposit");
        rental = tag.getBoolean("Rental");
        entityData.set(DATA_HEALTH,
                tag.contains("Health") ? tag.getFloat("Health")
                        : kind.maxHealth());
        heat = tag.getFloat("Heat");
        combo = tag.getInt("Combo");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (ownerId != null) {
            tag.putUUID("Owner", ownerId);
        }
        tag.putInt("Deposit", depositPaid);
        tag.putBoolean("Rental", rental);
        tag.putFloat("Health", health());
        tag.putFloat("Heat", heat);
        tag.putInt("Combo", combo);
    }
}
