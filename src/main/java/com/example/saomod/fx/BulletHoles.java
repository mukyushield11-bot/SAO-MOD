package com.example.saomod.fx;

import com.example.saomod.SaoMod;
import com.example.saomod.network.ModNetwork;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.PistonEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * fix493: bullet holes （弾痕）.
 *
 * <p>When a player's shot ends on a block face (not on an
 * entity), a purely visual decal is stuck on that face. The
 * block itself is never damaged, dropped or changed. Server
 * managed per dimension: at most {@link #CAP} holes, oldest
 * evicted first (FIFO) when a new one would exceed the cap,
 * and every hole fades out over the last minute of its
 * {@link #LIFE_TICKS} (5 minute) life -- whichever limit comes
 * first removes it. Breaking / replacing / piston-moving /
 * exploding the block removes its holes too (immediate event
 * hooks plus a once-a-second validation sweep for every other
 * route, e.g. setblock or a support-loss cascade).
 *
 * <p>Shotguns leave one hole per pellet that reaches a block
 * (max 6), the grenade launcher leaves one large scorch mark,
 * light blades / melee / NPC shots leave none. Only full
 * faces take a hole (no floating decals on slabs, fences or
 * stairs). Style follows the block material (stone chip +
 * cracks, wood splinters, metal dent + silver scrape, glass
 * cracks only, soft crater, GL scorch) and size follows the
 * calibre class; the texture atlas is generated in code on
 * the client (client/BulletHoleRenderer), so no PNG upload.
 *
 * <p>Holes persist in the dimension SavedData (expiry is an
 * absolute game tick, so a restart neither extends nor wipes
 * them) and are synced to everyone in the dimension; joining
 * or changing dimension sends the full current set with ages,
 * so the fade timing matches for late joiners.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class BulletHoles {

    private BulletHoles() {
    }

    /** Max holes kept per dimension; older ones are evicted. */
    public static final int CAP = 512;
    /** Total life: 5 minutes. */
    public static final long LIFE_TICKS = 5L * 60L * 20L;
    /** Final fade-out stretch: 1 minute. */
    public static final long FADE_TICKS = 60L * 20L;

    // Decal styles (client atlas rows, same order there).
    public static final int STYLE_STONE = 0;
    public static final int STYLE_WOOD = 1;
    public static final int STYLE_METAL = 2;
    public static final int STYLE_GLASS = 3;
    public static final int STYLE_SOFT = 4;
    public static final int STYLE_SCORCH = 5;

    private static final String DATA_NAME = "saomod_bullet_holes";

    /** Dimensions whose data has been loaded this session; the
     *  tick sweep only touches those, so empty dimensions never
     *  hit the disk looking for a file that does not exist. */
    private static final Set<ResourceKey<Level>> KNOWN =
            new HashSet<>();

    /** Positions a piston / explosion is about to change;
     *  validated at tick end, after the change has actually
     *  been applied -- the pre-events alone do not prove the
     *  block moved or was destroyed (Codex review). */
    private static final java.util.Map<ResourceKey<Level>,
            Set<BlockPos>> PENDING = new java.util.HashMap<>();

    /** One decal. lx/ly/lz are the hit point inside the block
     *  (0..1 per axis, clamped so the quad stays on the face);
     *  blockId remembers what it was stuck to so replacement is
     *  detected even when the new block fills the same cell. */
    public record Hole(long id, BlockPos pos, Direction face,
                       float lx, float ly, float lz, float radius,
                       int style, int seed, long expiryTick,
                       String blockId) {
    }

    /** A hole plus its age, as sent to clients. */
    public record Entry(Hole hole, int ageTicks) {
    }

    /** One block-ending pellet of a shot, from GunItem. */
    public record ShotHit(BlockHitResult hit, float radius,
                          boolean scorch) {
    }

    // ------------------------------------------------------------ adding

    /**
     * Stick one hole per block-ending pellet of a single shot
     * and broadcast them as one packet. Evictions caused by
     * the cap are broadcast as removals in the same call.
     */
    public static void addShot(ServerLevel level,
                               List<ShotHit> shotHits) {
        if (shotHits.isEmpty()) {
            return;
        }
        Data data = data(level);
        long now = level.getGameTime();
        List<Entry> added = new ArrayList<>();
        for (ShotHit shot : shotHits) {
            BlockHitResult hit = shot.hit();
            BlockPos pos = hit.getBlockPos();
            Direction face = hit.getDirection();
            BlockState state = level.getBlockState(pos);
            if (state.isAir()
                    || !Block.isFaceFull(
                            state.getCollisionShape(level, pos),
                            face)) {
                continue; // full faces only: no floating decals
            }
            float radius = shot.radius()
                    * (0.88F + level.random.nextFloat() * 0.24F);
            Vec3 loc = hit.getLocation();
            // Clamp only the two in-plane coordinates; the
            // perpendicular one sits exactly on the face
            // (clamping it too would bury the decal inside
            // the block -- Codex review).
            float lx = face.getAxis() == Direction.Axis.X
                    ? (face == Direction.EAST ? 1.0F : 0.0F)
                    : clampLocal(loc.x - pos.getX(), radius);
            float ly = face.getAxis() == Direction.Axis.Y
                    ? (face == Direction.UP ? 1.0F : 0.0F)
                    : clampLocal(loc.y - pos.getY(), radius);
            float lz = face.getAxis() == Direction.Axis.Z
                    ? (face == Direction.SOUTH ? 1.0F : 0.0F)
                    : clampLocal(loc.z - pos.getZ(), radius);
            var blockKey = ForgeRegistries.BLOCKS.getKey(
                    state.getBlock());
            Hole hole = new Hole(data.nextId++, pos.immutable(),
                    face, lx, ly, lz, radius,
                    styleOf(state, shot.scorch()),
                    level.random.nextInt(), now + LIFE_TICKS,
                    blockKey == null ? "" : blockKey.toString());
            data.holes.addLast(hole);
            added.add(new Entry(hole, 0));
        }
        if (added.isEmpty()) {
            return;
        }
        List<Long> evicted = new ArrayList<>();
        while (data.holes.size() > CAP) {
            evicted.add(data.holes.pollFirst().id());
        }
        data.setDirty();
        send(level, ModNetwork.BulletHolePacket.MODE_ADD, added,
                evicted);
    }

    /** Keep the quad on its face: the centre may approach the
     *  edge, but not so far that most of the decal would hang
     *  over the neighbouring cell. */
    private static float clampLocal(double local, float radius) {
        float inset = Math.min(radius, 0.5F) * 0.75F;
        return (float) Math.max(inset,
                Math.min(1.0 - inset, local));
    }

    private static int styleOf(BlockState state, boolean scorch) {
        if (scorch) {
            return STYLE_SCORCH;
        }
        SoundType sound = state.getSoundType();
        if (sound == SoundType.GLASS) {
            return STYLE_GLASS;
        }
        if (sound == SoundType.METAL
                || sound == SoundType.ANVIL
                || sound == SoundType.LANTERN) {
            return STYLE_METAL;
        }
        if (sound == SoundType.WOOD
                || sound == SoundType.BAMBOO
                || sound == SoundType.STEM
                || sound == SoundType.NETHER_WART) {
            return STYLE_WOOD;
        }
        if (sound == SoundType.GRAVEL
                || sound == SoundType.GRASS
                || sound == SoundType.SAND
                || sound == SoundType.SNOW
                || sound == SoundType.POWDER_SNOW
                || sound == SoundType.WOOL
                || sound == SoundType.SOUL_SAND
                || sound == SoundType.SOUL_SOIL
                || sound == SoundType.WET_GRASS
                || sound == SoundType.ROOTS
                || sound == SoundType.FUNGUS
                || sound == SoundType.NYLIUM) {
            return STYLE_SOFT;
        }
        return STYLE_STONE;
    }

    // ------------------------------------------------------------ sync

    /** Full current set for one player (login / dimension
     *  change), after pruning anything already expired or
     *  detached so late joiners never see ghosts. */
    public static void syncTo(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Data data = data(level);
        List<Long> pruned = prune(level, data, true);
        if (!pruned.isEmpty()) {
            send(level, ModNetwork.BulletHolePacket.MODE_REMOVE,
                    List.of(), pruned);
        }
        long now = level.getGameTime();
        List<Entry> entries = new ArrayList<>(data.holes.size());
        for (Hole hole : data.holes) {
            int age = (int) Math.max(0L,
                    LIFE_TICKS - (hole.expiryTick() - now));
            entries.add(new Entry(hole, age));
        }
        ModNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new ModNetwork.BulletHolePacket(
                        ModNetwork.BulletHolePacket.MODE_SYNC,
                        entries, List.of()));
    }

    private static void send(ServerLevel level, int mode,
                             List<Entry> entries,
                             List<Long> removeIds) {
        if (entries.isEmpty() && removeIds.isEmpty()) {
            return;
        }
        ModNetwork.CHANNEL.send(
                PacketDistributor.DIMENSION.with(
                        level::dimension),
                new ModNetwork.BulletHolePacket(mode, entries,
                        removeIds));
    }

    // ------------------------------------------------------------ pruning

    /**
     * Drop expired holes (head of the queue first -- expiry is
     * monotonic, so this never scans the whole set) and, when
     * {@code validate} is set, holes whose block is gone,
     * replaced or no longer presents a full face. Unloaded
     * chunks are skipped, never force-loaded.
     *
     * @return ids removed, for the removal broadcast
     */
    private static List<Long> prune(ServerLevel level, Data data,
                                    boolean validate) {
        long now = level.getGameTime();
        List<Long> removed = new ArrayList<>();
        while (!data.holes.isEmpty()
                && data.holes.peekFirst().expiryTick() <= now) {
            removed.add(data.holes.pollFirst().id());
        }
        if (validate && !data.holes.isEmpty()) {
            Iterator<Hole> it = data.holes.iterator();
            while (it.hasNext()) {
                Hole hole = it.next();
                if (!level.isLoaded(hole.pos())) {
                    continue;
                }
                BlockState state = level.getBlockState(hole.pos());
                var key = ForgeRegistries.BLOCKS.getKey(
                        state.getBlock());
                if (state.isAir()
                        || !hole.blockId().equals(
                                key == null ? "" : key.toString())
                        || !Block.isFaceFull(
                                state.getCollisionShape(
                                        level, hole.pos()),
                                hole.face())) {
                    it.remove();
                    removed.add(hole.id());
                }
            }
        }
        if (!removed.isEmpty()) {
            data.setDirty();
        }
        return removed;
    }

    /** Remove holes at {@code positions} whose block is now
     *  gone, replaced or no longer full-faced. */
    private static void validateAt(ServerLevel level,
                                   Set<BlockPos> positions) {
        if (!KNOWN.contains(level.dimension())) {
            return;
        }
        Data data = data(level);
        List<Long> removed = new ArrayList<>();
        data.holes.removeIf(hole -> {
            if (!positions.contains(hole.pos())
                    || !level.isLoaded(hole.pos())) {
                return false;
            }
            BlockState state = level.getBlockState(hole.pos());
            var key = ForgeRegistries.BLOCKS.getKey(
                    state.getBlock());
            boolean detached = state.isAir()
                    || !hole.blockId().equals(
                            key == null ? "" : key.toString())
                    || !Block.isFaceFull(
                            state.getCollisionShape(
                                    level, hole.pos()),
                            hole.face());
            if (detached) {
                removed.add(hole.id());
            }
            return detached;
        });
        if (!removed.isEmpty()) {
            data.setDirty();
            send(level, ModNetwork.BulletHolePacket.MODE_REMOVE,
                    List.of(), removed);
        }
    }

    /** Remove every hole stuck to any of {@code positions}. */
    private static void removeAt(ServerLevel level,
                                 Iterable<BlockPos> positions) {
        if (!KNOWN.contains(level.dimension())) {
            return;
        }
        Data data = data(level);
        if (data.holes.isEmpty()) {
            return;
        }
        Set<BlockPos> targets = new HashSet<>();
        positions.forEach(targets::add);
        List<Long> removed = new ArrayList<>();
        data.holes.removeIf(hole -> {
            if (targets.contains(hole.pos())) {
                removed.add(hole.id());
                return true;
            }
            return false;
        });
        if (!removed.isEmpty()) {
            data.setDirty();
            send(level, ModNetwork.BulletHolePacket.MODE_REMOVE,
                    List.of(), removed);
        }
    }

    // ------------------------------------------------------------ events

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || KNOWN.isEmpty()) {
            return;
        }
        var server = net.minecraftforge.server.ServerLifecycleHooks
                .getCurrentServer();
        if (server == null) {
            return;
        }
        boolean validate = server.getTickCount() % 20 == 0;
        if (!PENDING.isEmpty()) {
            for (var entry : new ArrayList<>(
                    PENDING.entrySet())) {
                ServerLevel level = server.getLevel(
                        entry.getKey());
                if (level != null) {
                    validateAt(level, entry.getValue());
                }
            }
            PENDING.clear();
        }
        for (ResourceKey<Level> dimension
                : new ArrayList<>(KNOWN)) {
            ServerLevel level = server.getLevel(dimension);
            if (level == null) {
                continue;
            }
            Data data = data(level);
            List<Long> removed = prune(level, data, validate);
            if (!removed.isEmpty()) {
                send(level,
                        ModNetwork.BulletHolePacket.MODE_REMOVE,
                        List.of(), removed);
            }
        }
    }

    @SubscribeEvent
    public static void onLogin(
            PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncTo(player);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(
            PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncTo(player);
        }
    }

    /** Lowest priority + cancelled check: a break another
     *  handler vetoed (shop protection, Immortal Objects)
     *  must not strip the holes off a block that stays. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled()
                || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        removeAt(level, List.of(event.getPos()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onExplosion(
            ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level
                && KNOWN.contains(level.dimension())) {
            PENDING.computeIfAbsent(level.dimension(),
                    k -> new HashSet<>())
                    .addAll(event.getAffectedBlocks());
        }
    }

    /** A pushed / pulled block leaves its holes behind -- they
     *  are removed rather than travelling with it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPiston(PistonEvent.Pre event) {
        if (event.isCanceled()
                || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Direction dir = event.getDirection();
        List<BlockPos> moved = new ArrayList<>();
        if (event.getPistonMoveType()
                == PistonEvent.PistonMoveType.EXTEND) {
            for (int i = 1; i <= 12; i++) {
                BlockPos pos = event.getPos().relative(dir, i);
                if (level.getBlockState(pos).isAir()) {
                    break;
                }
                moved.add(pos);
            }
        } else {
            moved.add(event.getPos().relative(dir, 1));
            moved.add(event.getPos().relative(dir, 2));
        }
        // Sticky-piston side blocks outside this line are
        // caught by the once-a-second validation sweep.
        if (KNOWN.contains(level.dimension())) {
            PENDING.computeIfAbsent(level.dimension(),
                    k -> new HashSet<>()).addAll(moved);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        KNOWN.clear();
        PENDING.clear();
    }

    // ------------------------------------------------------------ storage

    private static Data data(ServerLevel level) {
        KNOWN.add(level.dimension());
        return level.getDataStorage().computeIfAbsent(
                Data::load, Data::new, DATA_NAME);
    }

    static final class Data extends SavedData {
        final ArrayDeque<Hole> holes = new ArrayDeque<>();
        long nextId = 1L;

        static Data load(CompoundTag tag) {
            Data data = new Data();
            data.nextId = Math.max(1L, tag.getLong("nextId"));
            ListTag list = tag.getList("holes", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag h = list.getCompound(i);
                int face = h.getByte("face");
                if (face < 0 || face >= Direction.values().length) {
                    continue;
                }
                data.holes.addLast(new Hole(
                        h.getLong("id"),
                        BlockPos.of(h.getLong("pos")),
                        Direction.values()[face],
                        h.getFloat("lx"), h.getFloat("ly"),
                        h.getFloat("lz"), h.getFloat("radius"),
                        h.getByte("style"), h.getInt("seed"),
                        h.getLong("expiry"), h.getString("block")));
            }
            while (data.holes.size() > CAP) {
                data.holes.pollFirst();
            }
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putLong("nextId", nextId);
            ListTag list = new ListTag();
            for (Hole hole : holes) {
                CompoundTag h = new CompoundTag();
                h.putLong("id", hole.id());
                h.putLong("pos", hole.pos().asLong());
                h.putByte("face", (byte) hole.face().ordinal());
                h.putFloat("lx", hole.lx());
                h.putFloat("ly", hole.ly());
                h.putFloat("lz", hole.lz());
                h.putFloat("radius", hole.radius());
                h.putByte("style", (byte) hole.style());
                h.putInt("seed", hole.seed());
                h.putLong("expiry", hole.expiryTick());
                h.putString("block", hole.blockId());
                list.add(h);
            }
            tag.put("holes", list);
            return tag;
        }
    }
}
