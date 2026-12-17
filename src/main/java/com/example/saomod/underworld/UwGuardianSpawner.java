package com.example.saomod.underworld;

import com.example.saomod.ModEntities;
import com.example.saomod.SaoMod;
import com.example.saomod.entity.BossEntity;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

/**
 * fix528: Sword Golem / Abyssal Horror appear only in the
 * Underworld (user directive; both are the user's own bosses and
 * were removed from Aincrad floors 85/95).
 *
 * <p>Each guardian has one fixed lair on the UW flat map, far
 * from the cathedral (origin, r=14) and the arrival point
 * (0, z=22): Sword Golem at (+360, -300), Abyssal Horror at
 * (-380, +340) -- ~470 blocks out, inside the 2000-block border.
 * Lair coordinates are PROVISIONAL.
 *
 * <p>Rules: checked every 10 s, only while a player is within 64
 * blocks of the lair and the lair chunk + its entities are
 * loaded. At most one per kind (cap 1): the live guardian's UUID
 * is persisted, so an unloaded guardian is not duplicated; if it
 * is missing for 3 checks with the lair entities loaded (e.g.
 * removed by peaceful difficulty) the record is cleared. After a
 * kill it returns after one in-game day (24000 ticks,
 * provisional). Spawned persistent, on the heightmap surface; no
 * blocks are placed or changed (generated structures untouched).
 * A guardian without a target that strays > 40 blocks is returned
 * to its lair. Allied Silvary golems and spawn-egg / crystal
 * bosses are not tagged and are never touched by this class.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class UwGuardianSpawner {
    public static final String TAG = "saomod_uw_guardian";
    private static final int CHECK_INTERVAL = 200;
    private static final long RESPAWN_TICKS = 24000L;
    private static final double PLAYER_RANGE = 64.0;
    private static final double TETHER = 40.0;

    // fix537: wildcard type so the dedicated SwordGolemEntity fits.
    private record Lair(String key,
                        RegistryObject<? extends EntityType<? extends BossEntity>> type,
                        BossEntity.Kind kind, int x, int z, int yOffset) {}

    private static final List<Lair> LAIRS = List.of(
            new Lair("sword_golem", ModEntities.SWORD_GOLEM,
                    BossEntity.Kind.SWORD_GOLEM, 360, -300, 1),
            // Abyssal Horror hovers (no gravity): place it above ground.
            new Lair("abyssal_horror", ModEntities.ABYSSAL_HORROR,
                    BossEntity.Kind.ABYSSAL_HORROR, -380, 340, 4));

    private UwGuardianSpawner() {}

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        ServerLevel uw = UwDimension.level(event.getServer());
        if (uw == null || uw.getGameTime() % CHECK_INTERVAL != 0
                || uw.getDifficulty() == Difficulty.PEACEFUL
                || uw.players().isEmpty()) {
            return;
        }
        State state = State.get(uw);
        for (Lair lair : LAIRS) {
            tickLair(uw, state, lair);
        }
    }

    private static void tickLair(ServerLevel uw, State state, Lair lair) {
        boolean playerNear = false;
        for (ServerPlayer p : uw.players()) {
            if (Math.hypot(p.getX() - lair.x, p.getZ() - lair.z)
                    <= PLAYER_RANGE) {
                playerNear = true;
                break;
            }
        }
        BlockPos column = new BlockPos(lair.x, UwDimension.SURFACE_Y, lair.z);
        if (!playerNear || !uw.hasChunkAt(column)
                || !uw.areEntitiesLoaded(ChunkPos.asLong(column))) {
            return;
        }
        CompoundTag t = state.of(lair.key);
        List<BossEntity> alive = uw.getEntitiesOfClass(BossEntity.class,
                new AABB(column).inflate(96.0, 256.0, 96.0),
                e -> e.isAlive() && e.kind() == lair.kind
                        && e.getPersistentData().getBoolean(TAG));
        if (!alive.isEmpty()) {
            t.putInt("missing", 0);
            state.setDirty();
            for (BossEntity g : alive) {
                if (g.getTarget() == null && Math.hypot(g.getX() - lair.x,
                        g.getZ() - lair.z) > TETHER) {
                    g.getNavigation().stop();
                    g.teleportTo(lair.x + 0.5, surfaceY(uw, lair),
                            lair.z + 0.5);
                }
            }
            return;
        }
        if (t.hasUUID("alive")) {
            // Recorded but not found: maybe still loading or out of
            // the scan box; clear only after repeated misses.
            int missing = t.getInt("missing") + 1;
            t.putInt("missing", missing);
            state.setDirty();
            if (missing < 3) {
                return;
            }
            t.remove("alive");
            t.putInt("missing", 0);
        }
        if (uw.getGameTime() < t.getLong("lastDeath") + RESPAWN_TICKS
                && t.contains("lastDeath")) {
            return;
        }
        BossEntity boss = lair.type.get().create(uw);
        if (boss == null) {
            return;
        }
        boss.moveTo(lair.x + 0.5, surfaceY(uw, lair), lair.z + 0.5,
                uw.random.nextFloat() * 360.0F, 0.0F);
        boss.setPersistenceRequired();
        boss.getPersistentData().putBoolean(TAG, true);
        if (uw.addFreshEntity(boss)) {
            t.putUUID("alive", boss.getUUID());
            t.putInt("missing", 0);
            state.setDirty();
            uw.sendParticles(ParticleTypes.ELECTRIC_SPARK, boss.getX(),
                    boss.getY() + 2.0, boss.getZ(), 60, 1.5, 2.0, 1.5, 0.05);
            SaoMod.LOGGER.info("UW guardian {} placed at {},{}",
                    lair.key, lair.x, lair.z);
        }
    }

    private static double surfaceY(ServerLevel uw, Lair lair) {
        return uw.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                lair.x, lair.z) + lair.yOffset;
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof BossEntity boss)
                || !(boss.level() instanceof ServerLevel level)
                || !UwDimension.isUw(level)
                || !boss.getPersistentData().getBoolean(TAG)) {
            return;
        }
        State state = State.get(level);
        for (Lair lair : LAIRS) {
            if (lair.kind == boss.kind()) {
                CompoundTag t = state.of(lair.key);
                UUID recorded = t.hasUUID("alive") ? t.getUUID("alive") : null;
                if (recorded == null || recorded.equals(boss.getUUID())) {
                    t.remove("alive");
                }
                t.putLong("lastDeath", level.getGameTime());
                t.putInt("missing", 0);
                state.setDirty();
            }
        }
    }

    /** Per-lair persistent state (overworld data storage). */
    public static final class State extends SavedData {
        private CompoundTag lairs = new CompoundTag();

        static State get(ServerLevel any) {
            return any.getServer().overworld().getDataStorage()
                    .computeIfAbsent(State::load, State::new,
                            "saomod_uw_guardians");
        }

        CompoundTag of(String key) {
            if (!lairs.contains(key)) {
                lairs.put(key, new CompoundTag());
            }
            return lairs.getCompound(key);
        }

        static State load(CompoundTag tag) {
            State s = new State();
            s.lairs = tag.getCompound("lairs");
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.put("lairs", lairs);
            return tag;
        }
    }
}
