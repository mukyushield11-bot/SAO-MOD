package com.example.saomod.item;

import com.example.saomod.SaoMod;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Shared GGO gun system (data-driven stats per gun).
 *
 * Right-click hold = aim + fire. Consumes ammo items from inventory
 * (creative: free). Hitscan with spread = バレットサークル: the circle
 * shrinks the longer you aim while still, expands while moving; shots land
 * randomly inside it. While aiming, a 弾道予測線 (particle line along the
 * aim direction, own gun only) is shown. Light blades do not shoot:
 * right-click hold charges フォトン・スラッシュ (see ChargeAbilityItem).
 *
 * Placeholder: no magazine/reload yet; ammo is consumed per shot.
 */
public class GunItem extends Item implements ChargeAbilityItem {

    public enum GunClass {
        HANDGUN, SMG, ASSAULT_RIFLE, BATTLE_RIFLE, SNIPER, ANTIMATERIEL,
        SHOTGUN, LMG, GRENADE_LAUNCHER, LIGHTBLADE
    }

    private final GunClass gunClass;
    private final float damage;
    private final int intervalTicks;
    private final float spreadDeg;
    private final int pellets;
    private final double range;
    private final String ammoId;

    public GunItem(Properties properties, GunClass gunClass, float damage, int intervalTicks,
                   float spreadDeg, int pellets, double range, String ammoId) {
        super(properties);
        this.gunClass = gunClass;
        this.damage = damage;
        this.intervalTicks = Math.max(1, intervalTicks);
        this.spreadDeg = spreadDeg;
        this.pellets = pellets;
        this.range = range;
        this.ammoId = ammoId;
    }

    public GunClass gunClass() {
        return gunClass;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (gunClass == GunClass.LIGHTBLADE) {
            return chargeUse(level, player, hand);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (gunClass == GunClass.LIGHTBLADE) {
            chargeReleaseUsing(stack, level, entity, timeLeft);
        }
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingTicks) {
        if (gunClass == GunClass.LIGHTBLADE) {
            chargeOnUseTick(level, entity, stack, remainingTicks);
            return;
        }
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) {
            return;
        }
        int usedTicks = getUseDuration(stack) - remainingTicks;
        ServerLevel serverLevel = player.serverLevel();

        // 弾道予測線: particle line along aim (own gun).
        if (usedTicks % 4 == 0) {
            Vec3 start = player.getEyePosition();
            Vec3 dir = player.getLookAngle();
            for (double d = 2.0; d <= Math.min(range, 24.0); d += 2.0) {
                Vec3 p = start.add(dir.scale(d));
                serverLevel.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z,
                        1, 0, 0, 0, 0.0);
            }
        }

        if (usedTicks % intervalTicks != 0) {
            return;
        }
        if (!consumeAmmo(player)) {
            player.displayClientMessage(
                    net.minecraft.network.chat.Component.literal("弾薬がない"), true);
            player.stopUsingItem();
            return;
        }
        fire(player, usedTicks);
        stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(player.getUsedItemHand()));
    }

    /** Bullet-circle spread: shrinks while aiming still, expands while moving. */
    public float currentSpreadDeg(Player player, int usedTicks) {
        double speed = player.getDeltaMovement().horizontalDistance();
        float aimFactor = Math.max(0.25F, 1.0F - usedTicks / 60.0F);
        float moveFactor = 1.0F + (float) Math.min(2.0, speed * 6.0);
        return spreadDeg * aimFactor * moveFactor;
    }

    private void fire(ServerPlayer player, int usedTicks) {
        ServerLevel level = player.serverLevel();
        float spread = currentSpreadDeg(player, usedTicks);
        for (int i = 0; i < pellets; i++) {
            Vec3 dir = spreadDirection(player.getLookAngle(), spread, level);
            hitscan(player, dir);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                SoundSource.PLAYERS, 0.35F, 1.8F);
        Vec3 muzzle = player.getEyePosition().add(player.getLookAngle().scale(1.2));
        level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z,
                2, 0.05, 0.05, 0.05, 0.01);
    }

    private Vec3 spreadDirection(Vec3 dir, float spreadDeg, ServerLevel level) {
        if (spreadDeg <= 0.01F) {
            return dir;
        }
        double rad = Math.toRadians(spreadDeg);
        // Random point inside the bullet circle.
        double r = Math.sqrt(level.random.nextDouble()) * rad;
        double theta = level.random.nextDouble() * Math.PI * 2;
        Vec3 up = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = dir.cross(up).normalize();
        Vec3 realUp = right.cross(dir).normalize();
        return dir.add(right.scale(Math.cos(theta) * Math.tan(r)))
                .add(realUp.scale(Math.sin(theta) * Math.tan(r))).normalize();
    }

    private void hitscan(ServerPlayer player, Vec3 dir) {
        ServerLevel level = player.serverLevel();
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(dir.scale(range));
        HitResult blockHit = level.clip(new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double maxDist = blockHit.getType() == HitResult.Type.MISS
                ? range : start.distanceTo(blockHit.getLocation());
        Vec3 hitPoint = start.add(dir.scale(maxDist));

        AABB search = new AABB(start, end).inflate(1.0);
        List<Entity> candidates = level.getEntities(player, search,
                e -> e instanceof LivingEntity && e.isAlive() && e.isPickable());
        LivingEntity best = null;
        double bestDist = maxDist;
        for (Entity e : candidates) {
            AABB box = e.getBoundingBox().inflate(0.3);
            Optional<Vec3> clip = box.clip(start, end);
            if (clip.isPresent()) {
                double d = start.distanceTo(clip.get());
                if (d < bestDist) {
                    bestDist = d;
                    best = (LivingEntity) e;
                    hitPoint = clip.get();
                }
            }
        }
        level.sendParticles(ParticleTypes.CRIT, hitPoint.x, hitPoint.y, hitPoint.z,
                3, 0.1, 0.1, 0.1, 0.02);
        if (gunClass == GunClass.GRENADE_LAUNCHER) {
            // Explosion without terrain destruction.
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class,
                    new AABB(hitPoint, hitPoint).inflate(4.0),
                    e -> e.isAlive() && e != player)) {
                t.hurt(level.damageSources().playerAttack(player), damage);
            }
            level.sendParticles(ParticleTypes.EXPLOSION, hitPoint.x, hitPoint.y, hitPoint.z,
                    3, 0.5, 0.5, 0.5, 0.0);
            level.playSound(null, hitPoint.x, hitPoint.y, hitPoint.z,
                    SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.0F, 0.8F);
        } else if (best != null) {
            best.hurt(level.damageSources().playerAttack(player), damage);
        }
    }

    private boolean consumeAmmo(ServerPlayer player) {
        if (player.isCreative()) {
            return true;
        }
        Item ammo = ForgeRegistries.ITEMS.getValue(new ResourceLocation(SaoMod.MOD_ID, ammoId));
        if (ammo == null) {
            return false;
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(ammo)) {
                s.shrink(1);
                return true;
            }
        }
        return false;
    }
}
