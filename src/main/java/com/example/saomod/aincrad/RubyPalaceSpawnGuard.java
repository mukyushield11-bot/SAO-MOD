package com.example.saomod.aincrad;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.SaoCharacterEntity;
import com.example.saomod.entity.SaoNpcEntity;
import com.example.saomod.entity.YuiEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix517: 紅玉宮 (floor 100) is Radius-only -- no other mob spawns
 * there (橋本指示 2026-12-17).
 *
 * <p>Floor 100 already had field monsters off
 * ({@code configFor(100).fieldMonsters() == false}), no ambient
 * animals, no trap rooms and an empty biome spawner table, but
 * {@code Aincrad.spawnFloorMobs} still called
 * {@code spawnDungeonMob} before the field-monster check, so
 * themed dungeon mobs kept appearing inside the palace. Rather
 * than edit Aincrad.java (Radius / palace-entrance work is in
 * flight in parallel), this guard sits on the spawn path:
 *
 * <ul>
 *   <li>{@link LivingSpawnEvent.CheckSpawn}: natural / spawner /
 *       structure / patrol / reinforcement spawns of any mob
 *       other than Radius are denied on floor 100. Spawn eggs
 *       and /summon do not go through CheckSpawn, so creative
 *       testing still works.</li>
 *   <li>{@link EntityJoinLevelEvent}: the mod's own floor-mob
 *       spawns (dungeon / field / trap) tag the mob with
 *       {@code TAG_FLOOR} before {@code addFreshEntity}, so a
 *       non-Radius mob tagged for floor 100 is refused entry.
 *       Ambient-tagged mobs (residents/animals) and tamed pets
 *       are exempt.</li>
 *   <li>A once-a-second sweep discards hostile mobs that are
 *       already inside (spawned before this fix, or brought in
 *       by another system), so an existing palace cleans itself
 *       up. Radius and its parts, NPCs, ambient mobs and tamed
 *       pets are never touched.</li>
 * </ul>
 *
 * Radius is recognised by entity-type path containing "radius"
 * (radius / radius_part / radius_great_tree / radius_branch /
 * incarnate_of_radius / an_incarnate_of_the_radius), so the
 * in-flight Radius model replacement keeps working whichever
 * of those types it summons.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public class RubyPalaceSpawnGuard {

    private static int tickCounter;

    /** True inside floor 100's island (palace + entrance). */
    private static boolean onFloor100(Level level, Entity entity) {
        if (!Aincrad.isAincrad(level)) {
            return false;
        }
        BlockPos pos = entity.blockPosition();
        if (Aincrad.floorAt(pos) != 100) {
            return false;
        }
        BlockPos c = Aincrad.center(100);
        double dx = entity.getX() - (c.getX() + 0.5);
        double dz = entity.getZ() - (c.getZ() + 0.5);
        // Island radius is 160; the entrance plaza reaches
        // z +196. 320 stays well clear of neighbouring floors
        // (centres are 1024 apart).
        return dx * dx + dz * dz <= 320.0 * 320.0;
    }

    private static boolean isRadius(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())
                .getPath().contains("radius");
    }

    private static boolean isExempt(Mob mob) {
        return isRadius(mob)
                || mob instanceof SaoNpcEntity
                || mob instanceof SaoCharacterEntity
                || mob instanceof YuiEntity
                || (mob instanceof TamableAnimal tamable
                        && tamable.isTame())
                || mob.getPersistentData()
                        .getBoolean(Aincrad.TAG_AMBIENT);
    }

    /** Natural / spawner / structure spawns: Radius only. */
    @SubscribeEvent
    public static void onCheckSpawn(
            LivingSpawnEvent.CheckSpawn event) {
        if (event.getLevel() instanceof ServerLevel level
                && event.getEntity() instanceof Mob mob
                && !isRadius(mob)
                && onFloor100(level, mob)) {
            event.setResult(Event.Result.DENY);
        }
    }

    /** The mod's own floor-mob spawns (TAG_FLOOR set pre-add). */
    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()
                || !(event.getEntity() instanceof Mob mob)
                || isExempt(mob)) {
            return;
        }
        if (mob.getPersistentData().getInt(Aincrad.TAG_FLOOR) == 100
                && onFloor100(event.getLevel(), mob)) {
            event.setCanceled(true);
        }
    }

    /** Sweep hostiles already inside the palace. */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || ++tickCounter % 20 != 0) {
            return;
        }
        for (ServerPlayer player
                : event.getServer().getPlayerList().getPlayers()) {
            if (!Aincrad.isAincrad(player.level())
                    || Aincrad.floorAt(player.blockPosition()) != 100) {
                continue;
            }
            ServerLevel level = (ServerLevel) player.level();
            for (Mob mob : level.getEntitiesOfClass(Mob.class,
                    new AABB(player.blockPosition()).inflate(192),
                    e -> e.isAlive() && !isExempt(e)
                            && (e instanceof Enemy
                                    || e.getPersistentData().getInt(
                                            Aincrad.TAG_FLOOR) == 100))) {
                if (onFloor100(level, mob)) {
                    mob.discard();
                }
            }
        }
    }
}
