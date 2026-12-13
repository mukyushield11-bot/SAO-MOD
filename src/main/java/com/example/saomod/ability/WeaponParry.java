package com.example.saomod.ability;

import com.example.saomod.ModSaopItems;
import com.example.saomod.SaoMod;
import com.example.saomod.item.GunItem;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.ThrownExperienceBottle;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix172: 武器パリィ -- swing a melee weapon just as an enemy
 * projectile reaches you and the projectile is deflected.
 *
 * <p>Timing model (placeholder numbers): the swing opens a
 * {@value #WINDOW_TICKS}-tick window; a new window cannot open until
 * {@value #COOLDOWN_TICKS} ticks after the previous one started, so
 * holding / spamming attack does not keep the guard up permanently --
 * the swing has to be timed. Detection is server-side from the swing
 * state the vanilla swing packet sets, so no new packet / protocol
 * change and multiplayer works as-is.
 *
 * <p>What can be parried: enemy projectiles in front of the player
 * that are actually travelling toward them (arrows / tridents,
 * fireballs and other hurting projectiles, shulker bullets, thrown
 * items, the mod's thrown weapons). Own projectiles and fishing
 * hooks / experience bottles are excluded. Arrows and hurting
 * projectiles are sent back along the player's look direction with
 * the player as the new owner, so a well-aimed parry can hit the
 * shooter; everything else is knocked sideways so ownership effects
 * (ender-pearl teleport, returning weapons) stay with the thrower.
 * Shulker bullets home, so they are destroyed instead (vanilla also
 * lets you swat them). Each successful parry costs 1 weapon
 * durability (creative exempt, as usual).
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class WeaponParry {

    /** Parry window length after the swing starts (ticks). */
    static final int WINDOW_TICKS = 7;
    /** Minimum ticks between window starts (anti-spam). */
    static final int COOLDOWN_TICKS = 12;
    /** How far in front of the player the blade reaches (blocks). */
    static final double REACH = 3.4;
    /** Front-arc test: look . direction-to-projectile must exceed this. */
    static final double FRONT_DOT = 0.15;

    private record Window(long untilTick, InteractionHand hand) {}

    private static final Map<UUID, Window> WINDOWS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_START = new ConcurrentHashMap<>();

    private WeaponParry() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        long now = player.level().getGameTime();
        // A fresh swing (swingTime just reset by the swing packet or by
        // server-side skill swings) opens the window, subject to the
        // anti-spam cooldown and to holding a melee weapon in the
        // swinging hand.
        if (player.swinging && player.swingTime <= 1) {
            long last = LAST_START.getOrDefault(player.getUUID(), Long.MIN_VALUE / 2);
            if (now - last >= COOLDOWN_TICKS
                    && isParryWeapon(player.getItemInHand(player.swingingArm))) {
                LAST_START.put(player.getUUID(), now);
                WINDOWS.put(player.getUUID(),
                        new Window(now + WINDOW_TICKS, player.swingingArm));
            }
        }
        Window window = WINDOWS.get(player.getUUID());
        if (window == null) {
            return;
        }
        if (now > window.untilTick() || !player.isAlive()) {
            WINDOWS.remove(player.getUUID());
            return;
        }
        // Weapon swapped away mid-window: no blade, no parry.
        if (!isParryWeapon(player.getItemInHand(window.hand()))) {
            WINDOWS.remove(player.getUUID());
            return;
        }
        tryParry(player, window.hand());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        WINDOWS.remove(event.getEntity().getUUID());
        LAST_START.remove(event.getEntity().getUUID());
    }

    /** Melee weapons only: swords (incl. 神器 / ユニーク / light blades
     *  via DualWield), axes, spears, scythes, hammers, the whip and
     *  vanilla swords / axes / tridents. Guns, bows, shields, flags
     *  and throwing weapons cannot parry. */
    static boolean isParryWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (DualWield.isSwordLike(stack)) {
            return true;
        }
        if (stack.getItem() instanceof GunItem) {
            return false; // light blades already returned true above
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id != null) {
            String category = ModSaopItems.CATEGORY.get(id.getPath());
            if (category != null) {
                return switch (category) {
                    case "AXE", "HAMMER", "LANCE", "SCYTHE" -> true;
                    default -> false;
                };
            }
        }
        // 霜鱗鞭 and other SwordItem-based melee weapons.
        return stack.getItem() instanceof SwordItem
                || stack.getItem() instanceof AxeItem
                || stack.getItem() instanceof TridentItem;
    }

    private static void tryParry(ServerPlayer player, InteractionHand hand) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 center = player.position().add(0.0, player.getBbHeight() * 0.55, 0.0);
        AABB box = player.getBoundingBox().inflate(REACH + 1.0);
        for (Projectile projectile : level.getEntitiesOfClass(
                Projectile.class, box, p -> isParryable(player, p))) {
            Vec3 pos = projectile.position();
            Vec3 velocity = projectile.getDeltaMovement();
            // Swept test: fast arrows cross several blocks per tick, so
            // check the closest approach of this tick's travel segment
            // to the player, not just the current position.
            Vec3 next = pos.add(velocity);
            double closest = closestApproach(pos, next, center);
            if (closest > REACH) {
                continue;
            }
            // Must be in front of the player (blade arc), using the
            // nearer end of the segment for the direction test.
            Vec3 near = pos.distanceToSqr(eye) <= next.distanceToSqr(eye) ? pos : next;
            Vec3 toProjectile = near.subtract(eye);
            if (toProjectile.lengthSqr() < 1.0E-4
                    || look.dot(toProjectile.normalize()) < FRONT_DOT) {
                continue;
            }
            // Must actually be coming at the player, not passing by
            // or already flying away.
            Vec3 toPlayer = center.subtract(pos);
            if (velocity.dot(toPlayer) <= 0.0) {
                continue;
            }
            deflect(player, hand, projectile, velocity);
            // One swing, one parry.
            WINDOWS.remove(player.getUUID());
            return;
        }
    }

    private static boolean isParryable(ServerPlayer player, Projectile projectile) {
        if (!projectile.isAlive()
                || projectile instanceof FishingHook
                || projectile instanceof ThrownExperienceBottle) {
            return false;
        }
        Entity owner = projectile.getOwner();
        if (owner == player) {
            return false;
        }
        // Allies' projectiles are not parried (guild mates included via
        // the same-team check); ownerless and enemy shots are.
        if (owner instanceof Player other && player.isAlliedTo(other)) {
            return false;
        }
        // Stuck arrows have ~no velocity and are filtered here too.
        return projectile.getDeltaMovement().lengthSqr() > 0.0025;
    }

    private static void deflect(ServerPlayer player, InteractionHand hand,
            Projectile projectile, Vec3 velocity) {
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle();
        double speed = Math.max(velocity.length(), 0.6);

        if (projectile instanceof ShulkerBullet) {
            // Homing: swatting destroys it, same as a vanilla hit.
            projectile.discard();
        } else if (projectile instanceof AbstractHurtingProjectile hurting) {
            // Fireballs etc.: send it back where the player aims.
            Vec3 dir = look.normalize();
            hurting.setOwner(player);
            hurting.xPower = dir.x * 0.1;
            hurting.yPower = dir.y * 0.1;
            hurting.zPower = dir.z * 0.1;
            hurting.setDeltaMovement(dir.scale(speed));
            hurting.hurtMarked = true;
        } else if (projectile instanceof AbstractArrow arrow
                && !(arrow.getOwner() instanceof Player)) {
            // Mob arrows / tridents: reflected along the look direction
            // (slightly upward so they do not drop at the player's feet),
            // ownership flips so the return shot can hurt the shooter.
            Vec3 dir = look.add(0.0, 0.08, 0.0).normalize();
            arrow.setOwner(player);
            arrow.setDeltaMovement(dir.scale(speed));
            arrow.hurtMarked = true;
        } else {
            // Player-shot arrows, thrown items (ender pearl!), the mod's
            // returning weapons: knock sideways + up, ownership stays
            // with the thrower so their effects do not transfer.
            Vec3 side = look.cross(new Vec3(0.0, 1.0, 0.0));
            if (side.lengthSqr() < 1.0E-4) {
                side = new Vec3(1.0, 0.0, 0.0);
            }
            side = side.normalize();
            // Knock it toward whichever side it is already offset to.
            double sign = projectile.position().subtract(player.position())
                    .dot(side) >= 0.0 ? 1.0 : -1.0;
            Vec3 dir = side.scale(sign).add(0.0, 0.45, 0.0).normalize();
            projectile.setDeltaMovement(dir.scale(speed));
            projectile.hurtMarked = true;
            // Returning weapons (ThrownWeaponEntity) steer back to
            // their owner anyway; the sideways knock is the deflection.
        }

        // Feedback: metallic clang + spark burst at the blade, and the
        // weapon takes the hit (1 durability).
        Vec3 at = projectile.position();
        level.playSound(null, at.x, at.y, at.z,
                SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35F, 1.9F);
        level.playSound(null, at.x, at.y, at.z,
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8F, 1.4F);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z,
                14, 0.25, 0.25, 0.25, 0.25);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z,
                8, 0.2, 0.2, 0.2, 0.12);
        player.displayClientMessage(Component.literal("パリィ！"), true);
        // fix182: ユニークスキル《二刀流》解放条件（10回）。
        SkillTree.onParry(player);
        if (!player.getAbilities().instabuild) {
            ItemStack weapon = player.getItemInHand(hand);
            weapon.hurtAndBreak(1, player,
                    p -> p.broadcastBreakEvent(hand));
        }
    }

    /** Distance from {@code point} to the segment {@code a}-{@code b}. */
    private static double closestApproach(Vec3 a, Vec3 b, Vec3 point) {
        Vec3 ab = b.subtract(a);
        double lengthSqr = ab.lengthSqr();
        if (lengthSqr < 1.0E-8) {
            return a.distanceTo(point);
        }
        double t = Math.max(0.0, Math.min(1.0,
                point.subtract(a).dot(ab) / lengthSqr));
        return a.add(ab.scale(t)).distanceTo(point);
    }
}
