package com.example.saomod.ability;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.BossEntity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ShieldItem;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix173: 盾スキル「スレットフル・ロアー」.
 *
 * While a shield (vanilla or リベレイターの盾, either hand) is raised
 * in a guard, nearby enemies are taunted onto the guarding player:
 * every {@link #PULSE_TICKS} ticks, hostile mobs within
 * {@link #RADIUS} m (bosses included) and already-angry neutral mobs
 * that are targeting another player have their target forced to the
 * guarding player. The taunt lock is refreshed by each pulse and
 * lasts {@link #LOCK_TICKS} after the last one, so hate stays on the
 * tank for a few seconds after lowering the shield instead of
 * snapping straight back to an ally. Idle neutral/friendly mobs are
 * never aggroed, tamed pets are left alone, and the allied summoned
 * sword golem is never taunted. The Ender Dragon has no Mob target
 * to steal, so it is unaffected.
 *
 * No cooldown and no damage: it is a stance skill for as long as the
 * shield stays up. It coexists with 神聖剣 (リベレイター sword +
 * shield guard-hold): the counter stance still activates on the same
 * guard, and the taunt keeps feeding attackers into it. Numbers are
 * placeholders.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class ShieldTaunt {

    /** Taunt radius in metres (placeholder). */
    private static final double RADIUS = 24.0;
    /** Re-taunt interval while guarding (0.5 s). */
    private static final int PULSE_TICKS = 10;
    /** Hate lock kept after the last pulse (3 s). */
    private static final int LOCK_TICKS = 60;
    /** Cap on per-mob angry particles per pulse. */
    private static final int MAX_MOB_PARTICLES = 24;

    private record TauntLock(UUID playerId, int endTick) {}

    /** Players currently guarding with a shield (for start feedback). */
    private static final Set<UUID> GUARDING = new HashSet<>();
    /** Taunted mob id -> who holds its hate and until when. */
    private static final Map<UUID, TauntLock> TAUNTED = new HashMap<>();

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = event.getServer();
        int now = server.getTickCount();
        Set<UUID> guardingNow = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!isShieldGuarding(player)) {
                continue;
            }
            guardingNow.add(player.getUUID());
            if (GUARDING.add(player.getUUID())) {
                AbilityManager.message(player,
                        "ソードスキル「スレットフル・ロアー」"
                                + "敵のヘイトを集めている");
                AbilityManager.sound(player, SoundEvents.RAVAGER_ROAR,
                        0.6F, 1.3F);
                player.serverLevel().sendParticles(
                        ParticleTypes.ANGRY_VILLAGER,
                        player.getX(), player.getY() + 1.4, player.getZ(),
                        10, 0.5, 0.4, 0.5, 0.02);
            }
            if (now % PULSE_TICKS == 0) {
                tauntPulse(player, now);
            }
        }
        GUARDING.retainAll(guardingNow);
        if (now % 5 == 0) {
            enforceLocks(server, now);
        }
    }

    /** Shield raised in a guard (either hand, vanilla or mod shield).
     *  isBlocking covers the raised-shield state; the item check keeps
     *  other BLOCK-animation items out. */
    private static boolean isShieldGuarding(ServerPlayer player) {
        return player.isAlive() && player.isUsingItem()
                && player.isBlocking()
                && player.getUseItem().getItem() instanceof ShieldItem;
    }

    private static void tauntPulse(ServerPlayer player, int now) {
        ServerLevel level = player.serverLevel();
        int particles = 0;
        for (Mob mob : level.getEntitiesOfClass(Mob.class,
                player.getBoundingBox().inflate(RADIUS),
                mob -> isTauntable(player, mob))) {
            if (mob.distanceToSqr(player) > RADIUS * RADIUS) {
                continue;
            }
            // fix182: 味方狙いだった敵のヘイトを奪ったら記録
            // （《神聖剣》: 味方への攻撃を盾で防ぐ判定用）。
            if (mob.getTarget() instanceof Player ally
                    && ally != player) {
                SkillTree.noteTauntSteal(player, mob, ally);
            }
            mob.setTarget(player);
            TAUNTED.put(mob.getUUID(),
                    new TauntLock(player.getUUID(), now + LOCK_TICKS));
            if (particles < MAX_MOB_PARTICLES) {
                particles++;
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER,
                        mob.getX(), mob.getY() + mob.getBbHeight() + 0.3,
                        mob.getZ(), 1, 0.2, 0.1, 0.2, 0.0);
            }
        }
        level.sendParticles(ParticleTypes.ANGRY_VILLAGER,
                player.getX(), player.getY() + 1.4, player.getZ(),
                3, 0.4, 0.3, 0.4, 0.01);
    }

    /** Enemies whose hate can be stolen: hostile mobs (bosses
     *  included) plus neutral mobs already targeting another player.
     *  Idle neutrals, tamed pets and the allied summon are excluded. */
    private static boolean isTauntable(ServerPlayer player, Mob mob) {
        if (!mob.isAlive() || mob.isPassenger()) {
            return false;
        }
        if (mob instanceof BossEntity boss && boss.isAlliedSummon()) {
            return false;
        }
        if (mob instanceof TamableAnimal tamable && tamable.isTame()) {
            return false;
        }
        if (AbilityManager.isHostile(mob)) {
            return true;
        }
        return mob.getTarget() instanceof Player target
                && target != player;
    }

    /** Keep locked mobs on the tank between pulses and for
     *  {@link #LOCK_TICKS} after the shield comes down. */
    private static void enforceLocks(MinecraftServer server, int now) {
        Iterator<Map.Entry<UUID, TauntLock>> it =
                TAUNTED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, TauntLock> entry = it.next();
            TauntLock lock = entry.getValue();
            ServerPlayer player =
                    server.getPlayerList().getPlayer(lock.playerId());
            if (now >= lock.endTick() || player == null
                    || !player.isAlive()) {
                it.remove();
                continue;
            }
            Mob mob = findMob(server, entry.getKey());
            if (mob == null) {
                continue; // unloaded: keep the lock until it expires
            }
            if (!mob.isAlive() || mob.level() != player.level()) {
                it.remove();
                continue;
            }
            if (mob.getTarget() != player) {
                mob.setTarget(player);
            }
        }
    }

    private static Mob findMob(MinecraftServer server, UUID id) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(id);
            if (entity instanceof Mob mob) {
                return mob;
            }
        }
        return null;
    }
}
