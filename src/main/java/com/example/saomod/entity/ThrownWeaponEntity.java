package com.example.saomod.entity;

import com.example.saomod.ModEntities;
import com.example.saomod.item.ThrowingWeaponItem;
import com.example.saomod.item.ThrowingWeaponItem.ThrowStats;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;

/**
 * Thrown SAO weapon projectile (one entity type for all throwing weapons;
 * behaviour comes from the synced item stack's {@link ThrowStats}).
 *
 * Returning weapons （チャクラム / 雙翼刃 / ブーメラン） pierce up to
 * {@code pierce} entities outbound, turn back on block hit / flight-time /
 * range limit, home to the owner through blocks (Loyalty-style), can hit
 * the same entities again on the way back (up to {@code pierce} more), and
 * are given back to the preferred hand, else inventory, else dropped.
 * If the owner is dead, logged out, or in another dimension when it would
 * return, the weapon drops where it is instead. A weapon whose durability
 * ran out on the throw breaks on return/drop instead of coming back.
 * Creative copies are always discarded, never given or dropped.
 *
 * Consumable weapons stop at the first entity (damage, then drop as an
 * item for recovery) and stick into blocks until a player walks over them;
 * after 5 minutes stuck they turn into a normal item drop.
 *
 * All numbers are placeholders. Server-authoritative: clients only mirror
 * movement/homing for rendering; damage, pickup and giving are server-side.
 */
public class ThrownWeaponEntity extends Projectile implements IEntityAdditionalSpawnData {

    private static final EntityDataAccessor<ItemStack> DATA_ITEM =
            SynchedEntityData.defineId(ThrownWeaponEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Boolean> DATA_RETURNING =
            SynchedEntityData.defineId(ThrownWeaponEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_STUCK =
            SynchedEntityData.defineId(ThrownWeaponEntity.class, EntityDataSerializers.BOOLEAN);
    /** fix43: 雙翼刃 memory-release funnel blade. A visual copy of the
     *  held blade that hovers beside the owner and dashes out to slash
     *  enemies (movement/damage driven server-side by AbilityManager).
     *  Never picked up, given, dropped or saved. */
    private static final EntityDataAccessor<Boolean> DATA_FUNNEL =
            SynchedEntityData.defineId(ThrownWeaponEntity.class, EntityDataSerializers.BOOLEAN);
    /** fix299: ヴァリアブル・シックル blade head only. The handle
     *  stays in the owner's hand (blade_out NBT flag swaps the held
     *  model to handle-only); this entity is just the extending /
     *  retracting blade, tethered to the handle by a chain. It is
     *  never given back, dropped or saved -- on retract it simply
     *  rejoins the handle and the flag is cleared. */
    private static final EntityDataAccessor<Boolean> DATA_BLADE_ONLY =
            SynchedEntityData.defineId(ThrownWeaponEntity.class, EntityDataSerializers.BOOLEAN);

    private static final double MAX_RETURN_RANGE_SQR = 48.0 * 48.0;
    private static final int MAX_RETURN_TICKS = 200;
    private static final int MAX_STUCK_TICKS = 5 * 60 * 20;

    // Server-side state (not synced except where noted).
    private float damage = 6.0F;
    private boolean creativeCopy;
    private boolean willBreak;
    private boolean preferMainHand = true;
    private int flightTicks;
    private int returnTicks;
    private int stuckTicks;
    private int pickupDelay;
    private double returnSpeed = 0.8;
    private int outboundHits;
    private int returnHits;
    private int returnGraceTicks;
    private BlockPos stuckBlockPos;
    private final Set<UUID> hitEntities = new HashSet<>();
    /** fix12: client owner entity id from spawn data, kept until the
     *  owner entity actually exists on the client. */
    private int pendingOwnerId = -1;

    public ThrownWeaponEntity(EntityType<? extends ThrownWeaponEntity> type, Level level) {
        super(type, level);
    }

    public ThrownWeaponEntity(Level level, Player owner, ItemStack stack, float damage,
                              boolean creativeCopy, boolean willBreak, boolean preferMainHand) {
        super(ModEntities.THROWN_WEAPON.get(), level);
        setOwner(owner);
        setItemStack(stack);
        this.damage = damage;
        this.creativeCopy = creativeCopy;
        this.willBreak = willBreak;
        this.preferMainHand = preferMainHand;
        setPos(owner.getX(), owner.getEyeY() - 0.1, owner.getZ());
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_ITEM, ItemStack.EMPTY);
        entityData.define(DATA_RETURNING, false);
        entityData.define(DATA_STUCK, false);
        entityData.define(DATA_FUNNEL, false);
        entityData.define(DATA_BLADE_ONLY, false);
    }

    public ItemStack getItemStack() {
        return entityData.get(DATA_ITEM);
    }

    public void setItemStack(ItemStack stack) {
        entityData.set(DATA_ITEM, stack);
    }

    public boolean isReturning() {
        return entityData.get(DATA_RETURNING);
    }

    public boolean isStuck() {
        return entityData.get(DATA_STUCK);
    }

    public boolean isFunnel() {
        return entityData.get(DATA_FUNNEL);
    }

    public void setFunnel(boolean funnel) {
        entityData.set(DATA_FUNNEL, funnel);
        if (funnel) {
            noPhysics = true;
            setDeltaMovement(Vec3.ZERO);
        }
    }

    public boolean isBladeOnly() {
        return entityData.get(DATA_BLADE_ONLY);
    }

    public void setBladeOnly(boolean bladeOnly) {
        entityData.set(DATA_BLADE_ONLY, bladeOnly);
    }

    /** fix300: this blade-only entity is the 霜鱗鞭 lash (only the whip
     *  part extends; the handle stays in the hand like fix299). */
    public boolean isFrostWhipLash() {
        ResourceLocation id = BuiltInRegistries.ITEM
                .getKey(getItemStack().getItem());
        return isBladeOnly() && id != null
                && "frost_scale_whip".equals(id.getPath());
    }

    /** Which hand the handle is in (renderer tether anchor). */
    public boolean preferMainHand() {
        return preferMainHand;
    }

    /** Funnel blades and the extended sickle blade are transient:
     *  never persist them (the handle in the hand is the item). */
    @Override
    public boolean shouldBeSaved() {
        return !isFunnel() && !isBladeOnly() && super.shouldBeSaved();
    }

    /** fix299: however the blade ends (retract, owner death/logout,
     *  chunk unload), clear the handle's blade_out flag server-side
     *  so the held model becomes the full scythe again. */
    @Override
    public void remove(RemovalReason reason) {
        if (isBladeOnly() && !level().isClientSide
                && getOwner() instanceof Player player) {
            clearBladeOutFlag(player);
        }
        super.remove(reason);
    }

    private void clearBladeOutFlag(Player player) {
        // fix300: also clears the 霜鱗鞭 whip_out flag (same idea: the
        // handle stayed in the hand, only the lash was out).
        java.util.function.Consumer<ItemStack> clear = stack -> {
            if (!stack.hasTag()) {
                return;
            }
            if (ThrowingWeaponItem.isVariableSickle(stack)) {
                stack.getTag().remove(ThrowingWeaponItem.BLADE_OUT_TAG);
                stack.getTag().remove(ThrowingWeaponItem.BLADE_OUT_EXPIRY_TAG);
            }
            ResourceLocation id = BuiltInRegistries.ITEM
                    .getKey(stack.getItem());
            if (id != null && "frost_scale_whip".equals(id.getPath())) {
                stack.getTag().remove("saomod_whip_out");
                stack.getTag().remove("saomod_whip_out_expiry");
            }
        };
        for (InteractionHand hand : InteractionHand.values()) {
            clear.accept(player.getItemInHand(hand));
        }
        // The handle may have been swapped into the inventory while
        // the blade/lash was out; clear it there too.
        for (ItemStack stack : player.getInventory().items) {
            clear.accept(stack);
        }
    }

    private ThrowStats stats() {
        if (getItemStack().getItem() instanceof ThrowingWeaponItem weapon) {
            return weapon.throwStats();
        }
        if (isFrostWhipLash()) {
            // fix300: returning lash -- pierces along its line, no
            // gravity, turns back at the 12 m reach (range cap in
            // tickOutboundServer) or on block hit.
            return new ThrowStats(ThrowingWeaponItem.Mode.RETURNING,
                    10.0F, 2.4F, 2.4F, 0.0, 16, 8, 0, false, 0.0F, 1.0F);
        }
        // Fallback if the stack is somehow not a throwing weapon.
        return new ThrowStats(ThrowingWeaponItem.Mode.CONSUMABLE, 6.0F, 1.6F, 1.6F,
                0.03, 0, 0, 10, true, 30.0F, 0.7F);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false; // flying/stuck weapons cannot be destroyed by damage
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        // fix300: the 霜鱗鞭 lash is an art -- hostile mobs only,
        // never allies / animals / other players.
        if (isFrostWhipLash()
                && !(entity instanceof net.minecraft.world.entity.monster.Monster)
                && !(entity instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon)) {
            return false;
        }
        return !isFunnel() && super.canHitEntity(entity)
                && entity instanceof LivingEntity
                && entity != getOwner()
                && !hitEntities.contains(entity.getUUID());
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (pendingOwnerId >= 0 && getOwner() == null) {
            Entity owner = level().getEntity(pendingOwnerId);
            if (owner != null) {
                setOwner(owner);
                pendingOwnerId = -1;
            }
        }
        if (isFunnel()) {
            // Movement is driven by AbilityManager (server); clients only
            // interpolate the tracked position. Failsafe lifetime so a
            // leaked funnel blade can never hover forever.
            if (!level().isClientSide && tickCount > 25 * 20) {
                discard();
            }
            return;
        }
        if (isStuck()) {
            if (!level().isClientSide) {
                tickStuck();
            }
            return;
        }
        if (isReturning()) {
            tickReturn();
            return;
        }
        if (isBladeOnly() && !level().isClientSide) {
            // fix299: the blade is part of the held handle; if the
            // owner dies / leaves / changes dimension it retracts
            // into nothing instead of dropping as an item.
            Entity owner = getOwner();
            if (!(owner instanceof Player player) || !player.isAlive()
                    || player.level() != level() || player.isSpectator()) {
                discard();
                return;
            }
        }
        Vec3 motion = getDeltaMovement();
        if (!level().isClientSide) {
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS) {
                onHit(hit);
                if (isRemoved() || isStuck() || isReturning()) {
                    return;
                }
            }
        }
        move(MoverType.SELF, motion);
        updateRotation(motion);
        double drag = isInWater() ? 0.6 : 0.99;
        setDeltaMovement(motion.x * drag,
                motion.y * drag - stats().gravity(),
                motion.z * drag);
        if (!level().isClientSide) {
            tickOutboundServer();
        }
    }

    private void tickOutboundServer() {
        flightTicks++;
        ThrowStats stats = stats();
        if (stats.returning() && flightTicks % 2 == 0 && level() instanceof ServerLevel server) {
            server.sendParticles(isFrostWhipLash()
                            ? ParticleTypes.SNOWFLAKE : ParticleTypes.CRIT,
                    getX(), getY(), getZ(), 1, 0.05, 0.05, 0.05, 0.0);
        }
        if (stats.returning()) {
            Entity owner = getOwner();
            // fix300: the whip lash reaches 12 m, then retracts.
            double maxRangeSqr = isFrostWhipLash()
                    ? 12.0 * 12.0 : MAX_RETURN_RANGE_SQR;
            boolean tooFar = owner != null && owner.level() == level()
                    && distanceToSqr(owner) > maxRangeSqr;
            if (flightTicks > stats.maxFlightTicks() || tooFar
                    || getDeltaMovement().lengthSqr() < 0.01) {
                startReturn();
            }
        } else if (flightTicks > 600 || getY() < level().getMinBuildHeight() - 16) {
            dropOrDiscard(); // failsafe: never leak a flying consumable
        }
    }

    private void tickReturn() {
        Entity owner = getOwner();
        if (!level().isClientSide) {
            returnTicks++;
            if (!(owner instanceof Player player) || !player.isAlive()
                    || player.level() != level() || player.isSpectator()) {
                dropOrDiscard();
                return;
            }
            if (returnTicks > MAX_RETURN_TICKS) {
                giveToOwner(player); // failsafe: hand it back directly
                return;
            }
        }
        if (owner == null) {
            return; // client without a resolved owner: wait for sync
        }
        Vec3 target = owner.getEyePosition().subtract(0.0, 0.2, 0.0);
        Vec3 to = target.subtract(position());
        double dist = to.length();
        returnSpeed = Math.min(2.2, returnSpeed + 0.15);
        if (!level().isClientSide && owner instanceof Player player
                && dist <= Math.max(1.2, returnSpeed)) {
            giveToOwner(player);
            return;
        }
        if (dist > 1.0E-4) {
            Vec3 step = to.normalize().scale(Math.min(dist, returnSpeed));
            if (!level().isClientSide && owner instanceof Player player) {
                if (returnGraceTicks > 0) {
                    returnGraceTicks--; // no instant re-hit on turn-around
                } else {
                    // fix12: swept segment check (was only the small
                    // pre-move AABB, so up to 2.2 blocks/tick could
                    // skip straight past an enemy).
                    damageOnReturnPath(player, position(), position().add(step));
                    if (isRemoved()) {
                        return;
                    }
                }
            }
            setDeltaMovement(step);
            setPos(position().add(step));
            updateRotation(step);
        }
    }

    private void damageOnReturnPath(Player owner, Vec3 from, Vec3 to) {
        if (returnHits >= stats().pierce()) {
            return;
        }
        AABB swept = new AABB(from, to).inflate(0.4);
        List<LivingEntity> candidates = new ArrayList<>(
                level().getEntitiesOfClass(LivingEntity.class, swept,
                        e -> e.isAlive() && e != owner
                                && (!isFrostWhipLash()
                                        || e instanceof net.minecraft.world.entity.monster.Monster
                                        || e instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon)
                                && !hitEntities.contains(e.getUUID())
                                && (e.getBoundingBox().inflate(0.4).contains(from)
                                        || e.getBoundingBox().inflate(0.4)
                                                .clip(from, to).isPresent())));
        candidates.sort(Comparator.comparingDouble(
                e -> e.distanceToSqr(from.x, from.y, from.z)));
        for (LivingEntity target : candidates) {
            hitEntities.add(target.getUUID());
            returnHits++;
            applyDamage(target);
            if (returnHits >= stats().pierce()) {
                break;
            }
        }
    }

    private void tickStuck() {
        if (pickupDelay > 0) {
            pickupDelay--;
        }
        stuckTicks++;
        if (stuckBlockPos != null) {
            var state = level().getBlockState(stuckBlockPos);
            if (state.isAir() || state.getCollisionShape(level(), stuckBlockPos).isEmpty()) {
                // Supporting block was removed: fall again.
                entityData.set(DATA_STUCK, false);
                stuckBlockPos = null;
                stuckTicks = 0;
                flightTicks = 0;
                setDeltaMovement(Vec3.ZERO);
                return;
            }
        }
        if (stuckTicks > MAX_STUCK_TICKS) {
            dropOrDiscard();
            return;
        }
        if (pickupDelay > 0) {
            return;
        }
        for (Player player : level().getEntitiesOfClass(Player.class,
                getBoundingBox().inflate(1.0),
                p -> p.isAlive() && !p.isSpectator())) {
            if (creativeCopy) {
                playSound(SoundEvents.ITEM_PICKUP, 0.5F, 1.4F);
                discard();
                return;
            }
            ItemStack copy = getItemStack().copy();
            player.getInventory().add(copy);
            if (!copy.isEmpty()) {
                // Partially stored: shrink the entity stack to the
                // remainder so items cannot duplicate (Codex fix43).
                ItemStack rest = getItemStack().copy();
                rest.setCount(copy.getCount());
                setItemStack(rest);
            }
            if (copy.isEmpty()) {
                playSound(SoundEvents.ITEM_PICKUP, 0.5F, 1.4F);
                discard();
                return;
            }
            // Inventory full: stay stuck for the next player / later.
        }
    }

    // ------------------------------------------------------------------- hit

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (level().isClientSide || !(result.getEntity() instanceof LivingEntity target)) {
            return;
        }
        hitEntities.add(target.getUUID());
        applyDamage(target);
        ThrowStats stats = stats();
        if (stats.returning()) {
            outboundHits++;
            if (outboundHits >= stats.pierce()) {
                startReturn();
            }
        } else {
            // Consumable stops at the first entity and drops for recovery.
            dropOrDiscard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        if (level().isClientSide) {
            return;
        }
        ThrowStats stats = stats();
        if (stats.returning()) {
            playSound(SoundEvents.TRIDENT_HIT_GROUND, 1.0F, 1.1F);
            startReturn();
            return;
        }
        if (!stats.stickInBlock()) {
            playSound(SoundEvents.STONE_HIT, 0.8F, 1.2F);
            dropOrDiscard();
            return;
        }
        Vec3 motion = getDeltaMovement();
        Vec3 pos = result.getLocation();
        if (motion.lengthSqr() > 1.0E-6) {
            pos = pos.subtract(motion.normalize().scale(0.05));
        }
        setPos(pos);
        setDeltaMovement(Vec3.ZERO);
        stuckBlockPos = result.getBlockPos();
        stuckTicks = 0;
        pickupDelay = 10;
        entityData.set(DATA_STUCK, true);
        playSound(SoundEvents.TRIDENT_HIT_GROUND, 0.8F, 1.5F);
    }

    private void applyDamage(LivingEntity target) {
        Entity owner = getOwner();
        ItemStack stack = getItemStack();
        float total = damage + EnchantmentHelper.getDamageBonus(stack, MobType.UNDEFINED);
        DamageSource source = stats().returning()
                ? level().damageSources().trident(this, owner != null ? owner : this)
                : level().damageSources().thrown(this, owner != null ? owner : this);
        if (target.hurt(source, total)) {
            Vec3 motion = getDeltaMovement();
            if (motion.horizontalDistanceSqr() > 1.0E-6) {
                target.knockback(0.4, -motion.x, -motion.z);
            }
            int fireAspect = EnchantmentHelper.getItemEnchantmentLevel(
                    Enchantments.FIRE_ASPECT, stack);
            if (fireAspect > 0) {
                target.setSecondsOnFire(5 * fireAspect);
            }
            // Placeholder per-item specials.
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (isFrostWhipLash()) {
                // fix300: frost scales chill the target briefly.
                target.addEffect(new MobEffectInstance(
                        MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
            } else if (id != null && id.getPath().equals("spine_of_shumarugoa")) {
                target.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
            } else if (id != null && id.getPath().equals("jet_black_throwing_dagger")) {
                target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
            }
            playSound(SoundEvents.TRIDENT_HIT, 1.0F, 1.0F);
            if (level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.CRIT,
                        target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(),
                        6, 0.2, 0.2, 0.2, 0.05);
            }
        }
    }

    // ---------------------------------------------------------------- return

    private void startReturn() {
        if (isReturning() || isRemoved()) {
            return;
        }
        entityData.set(DATA_RETURNING, true);
        noPhysics = true;
        returnTicks = 0;
        returnGraceTicks = 3;
        returnSpeed = 0.8;
        hitEntities.clear(); // may hit the same entities again on the way back
        setDeltaMovement(Vec3.ZERO);
    }

    private void giveToOwner(Player player) {
        if (isBladeOnly()) {
            // fix299: blade rejoins the handle still in the hand;
            // nothing is given (the item never left it).
            level().playSound(null, player.blockPosition(),
                    SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.7F, 1.6F);
            discard(); // clears the blade_out flag
            return;
        }
        if (creativeCopy) {
            discard(); // creative: hand item was never taken, give nothing
            return;
        }
        if (willBreak) {
            level().playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK,
                    SoundSource.PLAYERS, 1.0F, 1.0F);
            discard();
            return;
        }
        ItemStack copy = getItemStack().copy();
        copy.setCount(1);
        InteractionHand preferred = preferMainHand
                ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if (player.getItemInHand(preferred).isEmpty()) {
            player.setItemInHand(preferred, copy);
        } else {
            player.getInventory().add(copy);
            if (!copy.isEmpty()) {
                player.drop(copy, false); // inventory full: drop at feet
            }
        }
        level().playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RETURN,
                SoundSource.PLAYERS, 1.0F, 1.0F);
        discard();
    }

    /** Drop the carried item where the projectile is (or discard a creative/broken copy). */
    private void dropOrDiscard() {
        if (isBladeOnly()) {
            discard(); // fix299: blade only; never drop a copy
            return;
        }
        if (!creativeCopy && !willBreak && !getItemStack().isEmpty()) {
            ItemStack copy = getItemStack().copy();
            copy.setCount(1);
            spawnAtLocation(copy);
        } else if (willBreak && !creativeCopy) {
            playSound(SoundEvents.ITEM_BREAK, 1.0F, 1.0F);
        }
        discard();
    }

    private void updateRotation(Vec3 motion) {
        double horizontal = motion.horizontalDistance();
        if (horizontal > 1.0E-6 || Math.abs(motion.y) > 1.0E-6) {
            yRotO = getYRot();
            xRotO = getXRot();
            setYRot((float) (Mth.atan2(motion.x, motion.z) * (180.0 / Math.PI)));
            setXRot((float) (Mth.atan2(motion.y, horizontal) * (180.0 / Math.PI)));
        }
    }

    // ------------------------------------------------------------ spawn sync

    /** Sync the owner entity id so clients can mirror the homing return. */
    @Override
    public void writeSpawnData(FriendlyByteBuf buffer) {
        Entity owner = getOwner();
        buffer.writeInt(owner != null ? owner.getId() : -1);
        buffer.writeBoolean(preferMainHand);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf buffer) {
        int ownerId = buffer.readInt();
        preferMainHand = buffer.readBoolean();
        if (ownerId >= 0) {
            Entity owner = level().getEntity(ownerId);
            if (owner != null) {
                setOwner(owner);
            } else {
                // fix12: owner not tracked on the client yet; keep the id
                // and resolve it in tick() instead of discarding it
                // (return homing never mirrored otherwise).
                pendingOwnerId = ownerId;
            }
        }
    }

    // ------------------------------------------------------------------- NBT

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); // owner UUID
        if (!getItemStack().isEmpty()) {
            tag.put("Item", getItemStack().save(new CompoundTag()));
        }
        tag.putFloat("Damage", damage);
        tag.putBoolean("CreativeCopy", creativeCopy);
        tag.putBoolean("WillBreak", willBreak);
        tag.putBoolean("PreferMainHand", preferMainHand);
        tag.putBoolean("Returning", isReturning());
        tag.putBoolean("Stuck", isStuck());
        tag.putBoolean("Funnel", isFunnel());
        tag.putBoolean("BladeOnly", isBladeOnly());
        tag.putInt("FlightTicks", flightTicks);
        tag.putInt("PickupDelay", pickupDelay);
        // fix12: full flight state, so a chunk reload does not reset
        // timers/pierce counts or allow re-hitting the same entity.
        tag.putInt("ReturnTicks", returnTicks);
        tag.putInt("StuckTicks", stuckTicks);
        tag.putInt("OutboundHits", outboundHits);
        tag.putInt("ReturnHits", returnHits);
        tag.putInt("ReturnGraceTicks", returnGraceTicks);
        tag.putDouble("ReturnSpeed", returnSpeed);
        long[] hitIds = new long[hitEntities.size() * 2];
        int i = 0;
        for (UUID id : hitEntities) {
            hitIds[i++] = id.getMostSignificantBits();
            hitIds[i++] = id.getLeastSignificantBits();
        }
        tag.putLongArray("HitEntities", hitIds);
        if (stuckBlockPos != null) {
            tag.putLong("StuckBlockPos", stuckBlockPos.asLong());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Item")) {
            setItemStack(ItemStack.of(tag.getCompound("Item")));
        }
        damage = tag.getFloat("Damage");
        creativeCopy = tag.getBoolean("CreativeCopy");
        willBreak = tag.getBoolean("WillBreak");
        preferMainHand = !tag.contains("PreferMainHand") || tag.getBoolean("PreferMainHand");
        entityData.set(DATA_RETURNING, tag.getBoolean("Returning"));
        entityData.set(DATA_STUCK, tag.getBoolean("Stuck"));
        setFunnel(tag.getBoolean("Funnel"));
        setBladeOnly(tag.getBoolean("BladeOnly"));
        if (isReturning()) {
            noPhysics = true;
        }
        flightTicks = tag.getInt("FlightTicks");
        pickupDelay = tag.getInt("PickupDelay");
        returnTicks = tag.getInt("ReturnTicks");
        stuckTicks = tag.getInt("StuckTicks");
        outboundHits = tag.getInt("OutboundHits");
        returnHits = tag.getInt("ReturnHits");
        returnGraceTicks = tag.getInt("ReturnGraceTicks");
        if (tag.contains("ReturnSpeed")) {
            returnSpeed = tag.getDouble("ReturnSpeed");
        }
        hitEntities.clear();
        long[] hitIds = tag.getLongArray("HitEntities");
        for (int i = 0; i + 1 < hitIds.length; i += 2) {
            hitEntities.add(new UUID(hitIds[i], hitIds[i + 1]));
        }
        stuckBlockPos = tag.contains("StuckBlockPos")
                ? BlockPos.of(tag.getLong("StuckBlockPos")) : null;
    }
}
