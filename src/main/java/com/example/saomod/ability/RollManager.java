package com.example.saomod.ability;

import com.example.saomod.SaoMod;
import com.example.saomod.network.ModNetwork;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * fix358: ローリング -- press sneak (Shift) while sprinting to
 * roll forward. The client detects the sneak press edge while
 * sprinting, applies the dash locally for responsiveness and
 * reports the movement direction; the server re-validates speed /
 * ground / cooldown, applies the same dash, grants brief
 * dodge i-frames against attacks, and broadcasts the body
 * somersault visual (reusing the Starburst vertical-spin packet).
 *
 * <p>Numbers are placeholders: {@value #DURATION_TICKS}-tick roll,
 * {@value #IFRAME_TICKS} ticks of attack i-frames,
 * {@value #COOLDOWN_TICKS}-tick cooldown from roll start.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class RollManager {

    public static final int DURATION_TICKS = 14;
    public static final int IFRAME_TICKS = 10;
    public static final int COOLDOWN_TICKS = 24;
    /** Horizontal dash speed (blocks/tick). */
    public static final double DASH_SPEED = 0.85;
    /** Minimum horizontal speed to accept a roll (sprint gate;
     *  sneak may already have cancelled the sprint flag by the
     *  time the packet arrives, so speed is the server check). */
    private static final double MIN_SPEED = 0.24;

    private static final Map<UUID, Long> IFRAME_END =
            new ConcurrentHashMap<>();
    private static final Map<UUID, Long> COOLDOWN_END =
            new ConcurrentHashMap<>();

    private RollManager() {}

    /** ModNetwork.RollPacket: client pressed sneak while sprinting. */
    public static void handleRoll(ServerPlayer player, double dirX,
                                  double dirZ) {
        if (!player.isAlive() || player.isSpectator()
                || player.isSleeping() || player.isPassenger()
                || player.isInWater() || player.isInLava()
                || player.getAbilities().flying
                || player.isFallFlying()) {
            return;
        }
        if (!Double.isFinite(dirX) || !Double.isFinite(dirZ)) {
            return;
        }
        double len = Math.hypot(dirX, dirZ);
        if (len < 0.5 || len > 1.5) {
            return;
        }
        dirX /= len;
        dirZ /= len;
        long now = player.level().getGameTime();
        if (now < COOLDOWN_END.getOrDefault(player.getUUID(), 0L)) {
            return;
        }
        var velocity = player.getDeltaMovement();
        double speed = Math.hypot(velocity.x, velocity.z);
        // On the ground (or just leaving it) at sprint speed.
        if (speed < MIN_SPEED
                || (!player.onGround() && player.fallDistance > 1.0F)) {
            return;
        }
        COOLDOWN_END.put(player.getUUID(), now + COOLDOWN_TICKS);
        IFRAME_END.put(player.getUUID(), now + IFRAME_TICKS);
        player.setDeltaMovement(dirX * DASH_SPEED,
                Math.max(velocity.y, 0.05), dirZ * DASH_SPEED);
        player.hurtMarked = true;
        player.fallDistance = 0.0F;
        player.setSprinting(true);
        player.causeFoodExhaustion(0.08F);
        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CLOUD,
                    player.getX(), player.getY() + 0.15,
                    player.getZ(), 10, 0.35, 0.1, 0.35, 0.02);
            level.playSound(null, player.getX(), player.getY(),
                    player.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.PLAYERS, 0.55F, 0.7F);
        }
        // Body somersault for trackers (fix298 vertical spin).
        // Self is excluded: the client starts its own visual only
        // when Arc Strike (which plays its own roll flip) is absent.
        ModNetwork.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY.with(() -> player),
                new ModNetwork.StarburstSpinPacket(player.getId(),
                        DURATION_TICKS, true));
    }

    /** Dodge i-frames: attacks (melee / projectile / explosion from
     *  an entity) miss during the roll. Fall / fire / drowning /
     *  void still apply. */
    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        long now = player.level().getGameTime();
        Long end = IFRAME_END.get(player.getUUID());
        if (end == null || now >= end) {
            return;
        }
        DamageSource source = event.getSource();
        if (source.getEntity() != null
                || source.getDirectEntity() != null) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        IFRAME_END.remove(event.getEntity().getUUID());
        COOLDOWN_END.remove(event.getEntity().getUUID());
    }
}
