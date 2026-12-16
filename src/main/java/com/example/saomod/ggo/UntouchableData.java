package com.example.saomod.ggo;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * fix495: where an "Untouchable!" lane has already been built.
 * The lane blocks are built exactly once ever; afterwards only
 * the gunman entity respawns, and the lane is never rebuilt
 * over player edits (fresh-world policy).
 */
public class UntouchableData extends SavedData {
    private static final String DATA_NAME = "saomod_untouchable";

    private record Arena(BlockPos start, Direction dir) {}

    private final List<Arena> arenas = new ArrayList<>();

    public static UntouchableData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                UntouchableData::load, UntouchableData::new,
                DATA_NAME);
    }

    /** The recorded lane near a merchant cluster, or null. */
    public UntouchableArena.Candidate arenaNear(BlockPos center) {
        for (Arena arena : arenas) {
            if (arena.start().distSqr(center) <= 128.0 * 128.0) {
                return new UntouchableArena.Candidate(
                        arena.start(), arena.dir(), 0);
            }
        }
        return null;
    }

    public void markBuilt(BlockPos start, Direction dir) {
        arenas.add(new Arena(start.immutable(), dir));
        setDirty();
    }

    private static UntouchableData load(CompoundTag tag) {
        UntouchableData data = new UntouchableData();
        ListTag list = tag.getList("arenas", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            Direction dir = Direction.byName(entry.getString("dir"));
            if (dir == null || !dir.getAxis().isHorizontal()) {
                continue;
            }
            data.arenas.add(new Arena(new BlockPos(
                    entry.getInt("x"), entry.getInt("y"),
                    entry.getInt("z")), dir));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Arena arena : arenas) {
            CompoundTag entry = new CompoundTag();
            entry.putInt("x", arena.start().getX());
            entry.putInt("y", arena.start().getY());
            entry.putInt("z", arena.start().getZ());
            entry.putString("dir", arena.dir().getName());
            list.add(entry);
        }
        tag.put("arenas", list);
        return tag;
    }
}
