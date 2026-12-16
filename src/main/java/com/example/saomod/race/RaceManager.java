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
 * <p>fix165: race + wings are granted by talking to the special NPC
 * ユイ (entity/YuiEntity, in the 妖精の森 / 妖精の村). With the wings
 * ON the player can fly creative-style (double-tap jump); wings are
 * toggled and their level checked in ステイシアの窓. Wing level grows
 * with time spent flying (cap 10) and raises flight speed slightly.
 * G key = race active ability (cooldown per player). Passives are
 * refreshed once a second with hidden particles. Numbers are
 * placeholders.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class RaceManager {

    public static final String TAG = "saomod_race";
    /** fix165: wings granted by ユイ / wings switched on / wing level
     *  progress (ticks flown) / mayfly granted by us (so toggling off
     *  never strips flight from another source). */
    public static final String TAG_WINGS = "saomod_wings";
    public static final String TAG_WINGS_ON = "saomod_wings_on";
    public static final String TAG_WING_XP = "saomod_wing_xp";
    public static final String TAG_WING_FLIGHT = "saomod_wing_flight";
    public static final int WING_LEVEL_CAP = 10;
    /** Ticks of flight per wing level (5 minutes). */
    private static final int XP_PER_LEVEL = 20 * 60 * 5;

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
            player.getPersistentData().remove(TAG_WINGS);
            player.getPersistentData().remove(TAG_WINGS_ON);
        } else {
            player.getPersistentData().putString(TAG, race.id);
            // fix165: choosing a race (via ユイ) grants the wings, ON.
            player.getPersistentData().putBoolean(TAG_WINGS, true);
            player.getPersistentData().putBoolean(TAG_WINGS_ON, true);
        }
        applyFlight(player);
        sync(player);
        return null;
    }

    /** Broadcast one player's race + wing state to everyone. */
    public static void sync(ServerPlayer player) {
        FairyRace race = raceOf(player);
        ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(),
                new ModNetwork.RaceSyncPacket(player.getUUID(),
                        race == null ? -1 : race.ordinal(),
                        wingsOn(player), wingLevel(player)));
    }

    public static boolean hasWings(Player player) {
        return raceOf(player) != null
                && player.getPersistentData().getBoolean(TAG_WINGS);
    }

    public static boolean wingsOn(Player player) {
        return hasWings(player)
                && player.getPersistentData().getBoolean(TAG_WINGS_ON);
    }

    public static int wingLevel(Player player) {
        int xp = player.getPersistentData().getInt(TAG_WING_XP);
        return Math.min(WING_LEVEL_CAP, 1 + xp / XP_PER_LEVEL);
    }

    /** fix165: race selection happens by talking to ユイ (creative
     *  players may select anywhere, for debugging).
     *  fix511: also selectable anywhere in Alfheim itself --
     *  the first ALO dive opens the race select screen. */
    public static boolean canSelect(ServerPlayer player) {
        if (player.isCreative()
                || com.example.saomod.alo.AloDimension
                        .isAlo(player.level())) {
            return true;
        }
        return !player.level().getEntitiesOfClass(
                com.example.saomod.entity.YuiEntity.class,
                player.getBoundingBox().inflate(10.0),
                e -> e.isAlive() && e.distanceTo(player) <= 10.0).isEmpty();
    }

    /** fix165: ステイシアの窓 wing ON/OFF toggle. */
    public static void toggleWings(ServerPlayer player) {
        if (!hasWings(player)) {
            player.displayClientMessage(Component.literal(
                    "羽を持っていない（妖精の森／妖精の村のユイに話しかけよう）"), true);
            return;
        }
        boolean on = !wingsOn(player);
        player.getPersistentData().putBoolean(TAG_WINGS_ON, on);
        applyFlight(player);
        sync(player);
        player.displayClientMessage(Component.literal(
                on ? "羽 ON（ジャンプ2回で飛行）" : "羽 OFF"), true);
    }

    /**
     * fix165: creative-style flight while the wings are ON.
     * Only flight we granted (TAG_WING_FLIGHT) is ever taken away, and
     * creative / spectator flight is never touched.
     */
    public static void applyFlight(ServerPlayer player) {
        var abilities = player.getAbilities();
        boolean changed = false;
        if (wingsOn(player)) {
            if (!abilities.mayfly) {
                abilities.mayfly = true;
                changed = true;
            }
            player.getPersistentData().putBoolean(TAG_WING_FLIGHT, true);
            float speed = (raceOf(player) == FairyRace.SYLPH ? 0.065F : 0.05F)
                    * (1.0F + 0.03F * (wingLevel(player) - 1));
            if (abilities.getFlyingSpeed() != speed) {
                abilities.setFlyingSpeed(speed);
                changed = true;
            }
        } else if (player.getPersistentData().getBoolean(TAG_WING_FLIGHT)
                && !player.isCreative() && !player.isSpectator()) {
            if (abilities.mayfly || abilities.flying) {
                abilities.mayfly = false;
                abilities.flying = false;
                changed = true;
            }
            if (abilities.getFlyingSpeed() != 0.05F) {
                abilities.setFlyingSpeed(0.05F);
                changed = true;
            }
            player.getPersistentData().remove(TAG_WING_FLIGHT);
        }
        if (changed) {
            player.onUpdateAbilities();
        }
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
                            race == null ? -1 : race.ordinal(),
                            wingsOn(other), wingLevel(other)));
        }
        applyFlight(player);
        sync(player);
        if (raceOf(player) == null) {
            // fix165: no auto UI any more -- find ユイ in the fairy
            // forest / fairy village and talk to her.
            player.displayClientMessage(Component.literal(
                    "妖精の森／妖精の村にいるユイに話しかけると、妖精の種族と羽がもらえる"),
                    false);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ABILITY_READY_AT.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            applyFlight(player);
            sync(player);
        }
    }

    // ---- wing level --------------------------------------------------

    /** Wing level grows while actually flying; level-up is announced
     *  and re-synced (Stacia window + wing size / flight speed). */
    private static void tickWingLevel(ServerPlayer player) {
        if (!wingsOn(player) || !player.getAbilities().flying
                || player.onGround()) {
            return;
        }
        int before = wingLevel(player);
        if (before >= WING_LEVEL_CAP) {
            return;
        }
        int xp = player.getPersistentData().getInt(TAG_WING_XP) + 1;
        player.getPersistentData().putInt(TAG_WING_XP, xp);
        if (wingLevel(player) > before) {
            player.displayClientMessage(Component.literal(
                    "羽のレベルが " + wingLevel(player) + " になった"), false);
            player.level().playSound(null, player.blockPosition(),
                    SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS,
                    0.7F, 1.4F);
            applyFlight(player);
            sync(player);
        }
        if (player.tickCount % 4 == 0
                && player.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.END_ROD,
                    player.getX(), player.getY() + 1.2, player.getZ(),
                    2, 0.5, 0.3, 0.5, 0.01);
        }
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
        tickWingLevel(player);
        if (player.tickCount % 20 == 0) {
            // Keep creative-style flight in step with the wing state
            // (gamemode changes, respawn, other mods touching mayfly).
            applyFlight(player);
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
