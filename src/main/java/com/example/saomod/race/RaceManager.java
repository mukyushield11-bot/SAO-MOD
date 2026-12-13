package com.example.saomod.race;

import com.example.saomod.SaoMod;
import com.example.saomod.network.ModNetwork;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerXpEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * fix158: fairy race state + abilities, all server-side.
 * The race is stored in the player's persistent data (copied on
 * clone in ModEvents, so death keeps it) and synced to every client
 * for the coloured wings (client/FairyWingLayer).
 *
 * <p>Common: limited flight -- hold jump while airborne to climb on
 * the wings; the gauge (per race) drains while flying and refills
 * on the ground. G key = race active ability (cooldown per player).
 * Passives are refreshed once a second with hidden particles.
 * Numbers are placeholders.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class RaceManager {

    public static final String TAG = "saomod_race";

    private static final Map<UUID, Integer> FLIGHT_LEFT = new HashMap<>();
    private static final Map<UUID, Long> FLIGHT_ACTIVE_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> ABILITY_READY_AT = new HashMap<>();

    public static FairyRace raceOf(Player player) {
        String id = player.getPersistentData().getString(TAG);
        return id.isEmpty() ? null : FairyRace.byId(id);
    }

    /** Select (or clear with null). Returns an error message or null. */
    public static String select(ServerPlayer player, FairyRace race) {
        if (race != null && !race.selectable()) {
            return race.displayName + "は転生先として保留中（まだ選択できない）";
        }
        if (race == null) {
            player.getPersistentData().remove(TAG);
        } else {
            player.getPersistentData().putString(TAG, race.id);
        }
        FLIGHT_LEFT.remove(player.getUUID());
        sync(player);
        return null;
    }

    /** Broadcast one player's race to everyone (wings). */
    public static void sync(ServerPlayer player) {
        FairyRace race = raceOf(player);
        ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(),
                new ModNetwork.RaceSyncPacket(player.getUUID(),
                        race == null ? -1 : race.ordinal()));
    }

    // ---- lifecycle -------------------------------------------------

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // Everyone's wings for the newcomer, and the newcomer's for all.
        for (ServerPlayer other : player.server.getPlayerList().getPlayers()) {
            FairyRace race = raceOf(other);
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                    new ModNetwork.RaceSyncPacket(other.getUUID(),
                            race == null ? -1 : race.ordinal()));
        }
        sync(player);
        if (raceOf(player) == null) {
            // First login (or after /race clear): offer the selection UI.
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                    new ModNetwork.OpenRaceSelectPacket());
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID uuid = event.getEntity().getUUID();
        FLIGHT_LEFT.remove(uuid);
        FLIGHT_ACTIVE_UNTIL.remove(uuid);
        ABILITY_READY_AT.remove(uuid);
    }

    // ---- flight ------------------------------------------------------

    /** Client reports jump held while airborne (every tick). */
    public static void handleFlight(ServerPlayer player) {
        FairyRace race = raceOf(player);
        if (race == null || player.isCreative() || player.isSpectator()
                || player.onGround() || player.isInWater()
                || player.isFallFlying() || player.isPassenger()) {
            return;
        }
        FLIGHT_ACTIVE_UNTIL.put(player.getUUID(),
                player.level().getGameTime() + 3);
    }

    private static int flightCapacity(ServerPlayer player, FairyRace race) {
        int capacity = race.flightTicks;
        // インプ: night flight lasts much longer.
        if (race == FairyRace.IMP && player.level().isNight()) {
            capacity *= 2;
        }
        return capacity;
    }

    private static void tickFlight(ServerPlayer player, FairyRace race) {
        UUID uuid = player.getUUID();
        int capacity = flightCapacity(player, race);
        int left = FLIGHT_LEFT.getOrDefault(uuid, capacity);
        long now = player.level().getGameTime();
        boolean flying = FLIGHT_ACTIVE_UNTIL.getOrDefault(uuid, 0L) >= now
                && !player.onGround() && !player.isInWater()
                && !player.isFallFlying() && !player.isPassenger()
                && !player.isCreative() && !player.isSpectator();
        if (flying && left > 0) {
            left--;
            double lift = race == FairyRace.SYLPH ? 0.42 : 0.34;
            Vec3 motion = player.getDeltaMovement();
            double vy = Math.min(motion.y + 0.14, lift);
            // シルフ: faster horizontal flight too.
            double boost = race == FairyRace.SYLPH ? 1.04 : 1.0;
            player.setDeltaMovement(motion.x * boost, vy, motion.z * boost);
            player.fallDistance = 0.0F;
            player.hurtMarked = true;
            if (player.tickCount % 4 == 0 && player.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.END_ROD,
                        player.getX(), player.getY() + 1.2, player.getZ(),
                        2, 0.5, 0.3, 0.5, 0.01);
            }
            if (left == 0) {
                player.displayClientMessage(
                        Component.literal("飛行ゲージが切れた"), true);
            }
        } else if (player.onGround()) {
            left = Math.min(capacity, left + 4);
        }
        FLIGHT_LEFT.put(uuid, Math.min(left, capacity));
    }

    // ---- passives ----------------------------------------------------

    private static void effect(LivingEntity target, MobEffect effect,
                               int ticks, int amplifier) {
        target.addEffect(new MobEffectInstance(effect, ticks, amplifier,
                true, false, false));
    }

    private static void tickPassives(ServerPlayer player, FairyRace race) {
        int t = 60;
        switch (race) {
            case SYLPH -> {
                effect(player, MobEffects.SLOW_FALLING, t, 0);
                // 聴力: hostile mobs nearby briefly glow for the sylph.
                for (LivingEntity mob : player.level().getEntitiesOfClass(
                        LivingEntity.class, player.getBoundingBox().inflate(24),
                        e -> e instanceof Enemy)) {
                    effect(mob, MobEffects.GLOWING, 30, 0);
                }
            }
            case SALAMANDER -> {
                effect(player, MobEffects.FIRE_RESISTANCE, t, 0);
                effect(player, MobEffects.DAMAGE_BOOST, t, 0);
            }
            case SPRIGGAN, PUCA -> effect(player, MobEffects.LUCK, t, 0);
            case CAIT_SITH -> {
                effect(player, MobEffects.MOVEMENT_SPEED, t, 0);
                effect(player, MobEffects.JUMP, t, 0);
                // テイム済みの相棒は少しずつ回復する。
                for (TamableAnimal pet : player.level().getEntitiesOfClass(
                        TamableAnimal.class, player.getBoundingBox().inflate(32),
                        e -> e.isOwnedBy(player))) {
                    if (pet.getHealth() < pet.getMaxHealth()) {
                        pet.heal(0.5F);
                    }
                }
            }
            case UNDINE -> {
                effect(player, MobEffects.WATER_BREATHING, t, 0);
                if (player.isInWaterOrRain()) {
                    effect(player, MobEffects.DOLPHINS_GRACE, t, 0);
                    effect(player, MobEffects.REGENERATION, t, 0);
                }
            }
            case GNOME -> {
                effect(player, MobEffects.DAMAGE_RESISTANCE, t, 0);
                effect(player, MobEffects.DIG_SPEED, t, 0);
            }
            case LEPRECHAUN -> effect(player, MobEffects.DIG_SPEED, t, 0);
            case IMP -> {
                // 暗視は暗い場所でのみ（明るい場所のちらつき回避）。
                if (player.level().getMaxLocalRawBrightness(player.blockPosition()) < 8
                        || player.level().isNight()) {
                    effect(player, MobEffects.NIGHT_VISION, 220, 0);
                }
            }
            case ALF -> {
                effect(player, MobEffects.SLOW_FALLING, t, 0);
                effect(player, MobEffects.REGENERATION, t, 0);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        FairyRace race = raceOf(player);
        if (race == null) {
            return;
        }
        tickFlight(player, race);
        if (player.tickCount % 20 == 0) {
            tickPassives(player, race);
        }
    }

    /** ノーム: knockback resistance; サラマンダー: fire damage bonus. */
    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer victim
                && raceOf(victim) == FairyRace.GNOME) {
            event.setAmount(event.getAmount() * 0.9F);
        }
        if (event.getSource().getEntity() instanceof ServerPlayer attacker
                && raceOf(attacker) == FairyRace.SALAMANDER
                && event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) {
            event.setAmount(event.getAmount() * 1.5F);
        }
    }

    /** レプラコーン: production know-how = XP bonus. */
    @SubscribeEvent
    public static void onXpPickup(PlayerXpEvent.PickupXp event) {
        if (event.getEntity() instanceof ServerPlayer player
                && raceOf(player) == FairyRace.LEPRECHAUN) {
            event.getOrb().value = (int) Math.ceil(event.getOrb().value * 1.5);
        }
    }

    // ---- active ability (G key) --------------------------------------

    private static boolean isAlly(ServerPlayer player, LivingEntity target) {
        if (target == player || target instanceof Player
                || target instanceof Animal) {
            return true;
        }
        return target instanceof TamableAnimal pet && pet.isOwnedBy(player);
    }

    private static java.util.List<LivingEntity> around(ServerPlayer player,
                                                       double radius,
                                                       boolean allies) {
        return player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(radius),
                e -> e.isAlive() && isAlly(player, e) == allies
                        && e.distanceTo(player) <= radius);
    }

    private static void dash(ServerPlayer player, double power, double up) {
        Vec3 look = player.getLookAngle();
        player.setDeltaMovement(look.x * power, Math.max(up, look.y * power),
                look.z * power);
        player.fallDistance = 0.0F;
        player.hurtMarked = true;
    }

    private static void particles(ServerPlayer player,
                                  net.minecraft.core.particles.ParticleOptions type,
                                  int count, double spread) {
        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(type, player.getX(), player.getY() + 1.0,
                    player.getZ(), count, spread, 0.6, spread, 0.05);
        }
    }

    public static void handleAbility(ServerPlayer player) {
        FairyRace race = raceOf(player);
        if (race == null || !player.isAlive()) {
            return;
        }
        long now = player.level().getGameTime();
        long ready = ABILITY_READY_AT.getOrDefault(player.getUUID(), 0L);
        if (now < ready && !player.isCreative()) {
            player.displayClientMessage(Component.literal(
                    "種族スキル CD あと " + ((ready - now + 19) / 20) + "秒"), true);
            return;
        }
        int cooldown = 20 * 20;
        switch (race) {
            case SYLPH -> {
                dash(player, 1.6, 0.35);
                for (LivingEntity enemy : around(player, 6, false)) {
                    Vec3 away = enemy.position().subtract(player.position())
                            .normalize().scale(1.2);
                    enemy.setDeltaMovement(away.x, 0.5, away.z);
                    enemy.hurtMarked = true;
                }
                particles(player, ParticleTypes.CLOUD, 30, 1.2);
            }
            case SALAMANDER -> {
                for (LivingEntity enemy : around(player, 7, false)) {
                    enemy.hurt(player.damageSources().playerAttack(player), 8.0F);
                    enemy.setSecondsOnFire(5);
                }
                particles(player, ParticleTypes.FLAME, 60, 2.0);
                player.level().playSound(null, player.blockPosition(),
                        SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0F, 0.8F);
            }
            case SPRIGGAN -> {
                effect(player, MobEffects.INVISIBILITY, 20 * 8, 0);
                effect(player, MobEffects.MOVEMENT_SPEED, 20 * 8, 1);
                particles(player, ParticleTypes.SMOKE, 40, 0.8);
            }
            case CAIT_SITH -> {
                int tamed = 0;
                for (TamableAnimal animal : player.level().getEntitiesOfClass(
                        TamableAnimal.class, player.getBoundingBox().inflate(10),
                        e -> !e.isTame() && e.isAlive())) {
                    animal.tame(player);
                    tamed++;
                    if (tamed >= 3) {
                        break;
                    }
                }
                // 視力: mark everything around.
                for (LivingEntity mob : around(player, 32, false)) {
                    effect(mob, MobEffects.GLOWING, 20 * 10, 0);
                }
                effect(player, MobEffects.NIGHT_VISION, 20 * 10, 0);
                player.displayClientMessage(Component.literal(
                        tamed > 0 ? tamed + "匹をテイムした" : "テイムできる動物がいない"),
                        true);
                particles(player, ParticleTypes.HEART, 16, 1.0);
            }
            case UNDINE -> {
                player.heal(8.0F);
                for (LivingEntity ally : around(player, 16, true)) {
                    ally.heal(8.0F);
                    effect(ally, MobEffects.REGENERATION, 20 * 6, 1);
                }
                effect(player, MobEffects.REGENERATION, 20 * 6, 1);
                particles(player, ParticleTypes.SPLASH, 50, 2.0);
            }
            case GNOME -> {
                for (LivingEntity enemy : around(player, 8, false)) {
                    enemy.hurt(player.damageSources().playerAttack(player), 10.0F);
                    Vec3 away = enemy.position().subtract(player.position())
                            .normalize().scale(1.6);
                    enemy.setDeltaMovement(away.x, 0.8, away.z);
                    enemy.hurtMarked = true;
                }
                effect(player, MobEffects.DAMAGE_RESISTANCE, 20 * 10, 1);
                particles(player, ParticleTypes.EXPLOSION, 8, 2.0);
                player.level().playSound(null, player.blockPosition(),
                        SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.7F, 1.2F);
            }
            case LEPRECHAUN -> {
                ItemStack held = player.getMainHandItem();
                if (held.isDamageableItem() && held.getDamageValue() > 0) {
                    int repair = Math.max(1, held.getMaxDamage() / 4);
                    held.setDamageValue(Math.max(0, held.getDamageValue() - repair));
                    player.displayClientMessage(Component.literal(
                            "手持ちアイテムを修理した"), true);
                    cooldown = 20 * 60;
                } else {
                    player.displayClientMessage(Component.literal(
                            "修理できる手持ちアイテムがない"), true);
                    return;
                }
                particles(player, ParticleTypes.ENCHANT, 30, 0.8);
            }
            case IMP -> {
                dash(player, 1.8, 0.25);
                for (LivingEntity enemy : around(player, 8, false)) {
                    effect(enemy, MobEffects.BLINDNESS, 20 * 4, 0);
                    effect(enemy, MobEffects.WEAKNESS, 20 * 4, 0);
                }
                particles(player, ParticleTypes.SMOKE, 40, 1.0);
            }
            case PUCA -> {
                for (LivingEntity ally : around(player, 24, true)) {
                    effect(ally, MobEffects.REGENERATION, 20 * 10, 0);
                    effect(ally, MobEffects.MOVEMENT_SPEED, 20 * 10, 0);
                    effect(ally, MobEffects.DAMAGE_BOOST, 20 * 10, 0);
                }
                effect(player, MobEffects.REGENERATION, 20 * 10, 0);
                effect(player, MobEffects.MOVEMENT_SPEED, 20 * 10, 0);
                particles(player, ParticleTypes.NOTE, 40, 2.0);
                player.level().playSound(null, player.blockPosition(),
                        SoundEvents.NOTE_BLOCK_HARP.get(), SoundSource.PLAYERS,
                        1.0F, 1.2F);
            }
            case ALF -> {
                return;
            }
        }
        ABILITY_READY_AT.put(player.getUUID(), now + cooldown);
    }
}
