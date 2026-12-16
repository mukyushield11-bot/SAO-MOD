package com.example.saomod.ggo;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * fix508: which GGO structures / road segments have already been
 * placed. Once recorded, a site is never placed again
 * (fix495 no-overwrite rule): player builds and broken
 * facilities are left exactly as they are.
 */
public class GgoWorldData extends SavedData {

    private static final String DATA_NAME = "saomod_ggo_world";
    private final Set<String> placed = new HashSet<>();

    public static GgoWorldData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                GgoWorldData::load, GgoWorldData::new, DATA_NAME);
    }

    public boolean isPlaced(String id) {
        return placed.contains(id);
    }

    public void markPlaced(String id) {
        if (placed.add(id)) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (String id : placed) {
            list.add(StringTag.valueOf(id));
        }
        tag.put("placed", list);
        return tag;
    }

    public static GgoWorldData load(CompoundTag tag) {
        GgoWorldData data = new GgoWorldData();
        ListTag list = tag.getList("placed", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            data.placed.add(list.getString(i));
        }
        return data;
    }
}
