package com.example.saomod.ability;

import com.example.saomod.ModItems;
import com.example.saomod.SaoMod;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Server-side ability state machine.
 *
 * Test scope (2026-12-12): only 青薔薇の剣 (blue_rose_sword).
 * X once  -> 武装完全支配術: freeze hostile mobs within 30 blocks.
 * X again -> 記憶解放術: user is frozen too; frozen mobs + user drain HP
 *            （天命吸収状態） until the art ends.
 * Other weapons can be added by extending {@link #handleAbilityKey}.
 *
 * Placeholder values (tune after test play):
 * full control 20s, memory release 20s, cooldown 60s / 300s,
 * drain 1 HP per second, boss = dragon/wither/warden or max health >= 200.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class AbilityManager {

    private static final double FREEZE_RADIUS = 30.0;
    private static final int FULL_CONTROL_TICKS = 20 * 20;
    private static final int MEMORY_RELEASE_TICKS = 20 * 20;
    private static final int COOLDOWN_FULL_TICKS = 60 * 20;
    private static final int COOLDOWN_MEMORY_TICKS = 300 * 20;
    private static final float DRAIN_PER_SECOND = 1.0F;
    private static final float BOSS_MAX_HEALTH = 200.0F;
    /** Below getTicksRequiredToFreeze() (140) so vanilla freeze damage does not add up. */
    private static final int FROZEN_TICKS_VISUAL = 120;

    private enum Phase { FULL_CONTROL, MEMORY_RELEASE }

    private static class State {
        Phase phase;
        int endTick;
        ServerLevel level;
        final Set<UUID> frozenMobs = new HashSet<>();
        Vec3 lockPos; // user position lock during memory release

        State(Phase phase, int endTick, ServerLevel level) {
            this.phase = phase;
            this.endTick = endTick;
            this.level = level;
        }
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<UUID, Integer> COOLDOWN_END = new HashMap<>();
    /** Refcount so two players freezing the same mob do not restore AI early. */
    private static final Map<UUID, Integer> FROZEN_REFCOUNT = new HashMap<>();
    private static final Map<UUID, Boolean> ORIGINAL_NO_AI = new HashMap<>();

    // ------------------------------------------------------------------ input

    public static void handleAbilityKey(ServerPlayer player) {
        // Test scope: only the Blue Rose Sword. Red Rose / other items do nothing.
        if (!player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD.get())) {
            return;
        }
        int now = player.server.getTickCount();
        State state = STATES.get(player.getUUID());
        if (state == null) {
            int cooldownEnd = COOLDOWN_END.getOrDefault(player.getUUID(), 0);
            if (now < cooldownEnd) {
                int remainSec = (cooldownEnd - now + 19) / 20;
                message(player, "クールダウン中（あと" + remainSec + "秒）");
                return;
            }
            startFullControl(player, now);
        } else if (state.phase == Phase.FULL_CONTROL) {
            startMemoryRelease(player, state, now);
        }
        // Pressing X during memory release does nothing.
    }

    private static void startFullControl(ServerPlayer player, int now) {
        ServerLevel level = player.serverLevel();
        State state = new State(Phase.FULL_CONTROL, now + FULL_CONTROL_TICKS, level);
        AABB box = player.getBoundingBox().inflate(FREEZE_RADIUS);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> isFreezableEnemy(player, e)
                        && e.distanceToSqr(player) <= FREEZE_RADIUS * FREEZE_RADIUS);
        for (LivingEntity target : targets) {
            freezeMob(target);
            state.frozenMobs.add(target.getUUID());
        }
        STATES.put(player.getUUID(), state);
        message(player, "武装完全支配術 発動（" + targets.size() + "体を氷結）");
    }

    private static void startMemoryRelease(ServerPlayer player, State state, int now) {
        state.phase = Phase.MEMORY_RELEASE;
        state.endTick = now + MEMORY_RELEASE_TICKS;
        state.lockPos = player.position();
        message(player, "記憶解放術 発動");
    }

    private static boolean isFreezableEnemy(ServerPlayer player, LivingEntity e) {
        if (e == player || e instanceof ServerPlayer || !e.isAlive()) {
            return false;
        }
        // Enemies = hostile mobs only. This excludes villagers, animals,
        // tamed pets and other players (allies are never frozen).
        if (!(e instanceof Monster)) {
            return false;
        }
        if (e instanceof TamableAnimal tamable && tamable.isOwnedBy(player)) {
            return false;
        }
        // Bosses are immune (placeholder check until real bosses exist).
        EntityType<?> type = e.getType();
        if (type == EntityType.ENDER_DRAGON || type == EntityType.WITHER
                || type == EntityType.WARDEN || e.getMaxHealth() >= BOSS_MAX_HEALTH) {
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ freeze

    private static void freezeMob(LivingEntity e) {
        UUID id = e.getUUID();
        int count = FROZEN_REFCOUNT.merge(id, 1, Integer::sum);
        if (count == 1 && e instanceof Mob mob) {
            ORIGINAL_NO_AI.put(id, mob.isNoAi());
            mob.setNoAi(true);
        }
        e.setDeltaMovement(Vec3.ZERO);
        e.setTicksFrozen(FROZEN_TICKS_VISUAL);
    }

    private static void unfreezeMob(LivingEntity e) {
        UUID id = e.getUUID();
        int count = FROZEN_REFCOUNT.getOrDefault(id, 1) - 1;
        if (count <= 0) {
            FROZEN_REFCOUNT.remove(id);
            if (e instanceof Mob mob) {
                mob.setNoAi(ORIGINAL_NO_AI.getOrDefault(id, false));
            }
            ORIGINAL_NO_AI.remove(id);
            e.setTicksFrozen(0);
        } else {
            FROZEN_REFCOUNT.put(id, count);
        }
    }

    // ------------------------------------------------------------------ tick

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || STATES.isEmpty()) {
            return;
        }
        for (UUID playerId : new ArrayList<>(STATES.keySet())) {
            State state = STATES.get(playerId);
            if (state == null) {
                continue;
            }
            ServerPlayer player = state.level.getServer().getPlayerList().getPlayer(playerId);
            if (player == null) {
                endState(playerId, state, null, false);
                continue;
            }
            tickState(player, state);
        }
    }

    private static void tickState(ServerPlayer player, State state) {
        int now = player.server.getTickCount();

        // Unequipping the Blue Rose Sword cancels everything: the user's
        // freeze, all frozen enemies and 天命吸収 (spec update 2026-12-12).
        // Same during full control (test rule).
        if (!player.getMainHandItem().is(ModItems.BLUE_ROSE_SWORD.get())
                || player.level() != state.level) {
            boolean memory = state.phase == Phase.MEMORY_RELEASE;
            endState(player.getUUID(), state, player, memory);
            message(player, (memory ? "記憶解放術" : "武装完全支配術") + " 解除（武器を持ち替えた）");
            return;
        }

        // Keep frozen mobs completely immobile; drop dead/removed ones.
        List<UUID> gone = new ArrayList<>();
        for (UUID id : state.frozenMobs) {
            Entity e = state.level.getEntity(id);
            if (!(e instanceof LivingEntity living) || !living.isAlive()) {
                gone.add(id);
                continue;
            }
            living.setDeltaMovement(Vec3.ZERO);
            living.fallDistance = 0.0F;
            living.setTicksFrozen(FROZEN_TICKS_VISUAL);
            if (now % 10 == 0) {
                state.level.sendParticles(ParticleTypes.SNOWFLAKE,
                        living.getX(), living.getY() + 1.0, living.getZ(),
                        3, 0.3, 0.5, 0.3, 0.01);
            }
        }
        for (UUID id : gone) {
            state.frozenMobs.remove(id);
            // Refcount cleanup for an entity that no longer exists.
            int count = FROZEN_REFCOUNT.getOrDefault(id, 1) - 1;
            if (count <= 0) {
                FROZEN_REFCOUNT.remove(id);
                ORIGINAL_NO_AI.remove(id);
            } else {
                FROZEN_REFCOUNT.put(id, count);
            }
        }

        if (state.phase == Phase.MEMORY_RELEASE) {
            // User is frozen too: lock position, but looking around and
            // operating the weapon (attacking / pressing X) still works.
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0.0F;
            player.setTicksFrozen(FROZEN_TICKS_VISUAL);
            if (player.position().distanceToSqr(state.lockPos) > 0.0001) {
                player.teleportTo(state.level, state.lockPos.x, state.lockPos.y, state.lockPos.z,
                        player.getYRot(), player.getXRot());
            }
            // 天命吸収状態: drain HP once per second.
            if (now % 20 == 0) {
                for (UUID id : state.frozenMobs) {
                    Entity e = state.level.getEntity(id);
                    if (e instanceof LivingEntity living && living.isAlive()) {
                        living.hurt(state.level.damageSources().magic(), DRAIN_PER_SECOND);
                    }
                }
                // Placeholder: drain never kills the user (stops at 1 HP).
                // Direct setHealth so it does not feed the Blue->Red counter.
                if (player.getHealth() > 1.0F) {
                    player.setHealth(Math.max(1.0F, player.getHealth() - DRAIN_PER_SECOND));
                }
            }
        }

        if (now >= state.endTick) {
            boolean memory = state.phase == Phase.MEMORY_RELEASE;
            endState(player.getUUID(), state, player, memory);
            message(player, (memory ? "記憶解放術" : "武装完全支配術") + " 終了");
        }
    }

    private static void endState(UUID playerId, State state, ServerPlayer player, boolean memory) {
        for (UUID id : state.frozenMobs) {
            Entity e = state.level.getEntity(id);
            if (e instanceof LivingEntity living) {
                unfreezeMob(living);
            } else {
                int count = FROZEN_REFCOUNT.getOrDefault(id, 1) - 1;
                if (count <= 0) {
                    FROZEN_REFCOUNT.remove(id);
                    ORIGINAL_NO_AI.remove(id);
                } else {
                    FROZEN_REFCOUNT.put(id, count);
                }
            }
        }
        STATES.remove(playerId);
        if (player != null) {
            player.setTicksFrozen(0);
            int now = player.server.getTickCount();
            COOLDOWN_END.put(playerId,
                    now + (memory ? COOLDOWN_MEMORY_TICKS : COOLDOWN_FULL_TICKS));
        }
    }

    // ------------------------------------------------------------------ cleanup

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        State state = STATES.get(event.getEntity().getUUID());
        if (state != null) {
            endState(event.getEntity().getUUID(), state, null, false);
        }
        COOLDOWN_END.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            State state = STATES.get(player.getUUID());
            if (state != null) {
                endState(player.getUUID(), state, null, false);
            }
        }
    }

    private static void message(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }
}
