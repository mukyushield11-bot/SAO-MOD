package com.example.saomod.aincrad;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * fix510: which building-team structure sites have already been
 * placed on Aincrad floors. Once recorded, a site is never
 * placed again (fix495 no-overwrite): player builds and broken
 * facilities are left exactly as they are. A site whose .nbt
 * template is missing (bundle not uploaded yet) stays
 * unrecorded and is retried on a later visit, but only onto a
 * plot that is still untouched natural ground.
 */
public class AincradStructureData extends SavedData {

    private static final String DATA_NAME = "saomod_aincrad_structures";
    private final Set<String> placed = new HashSet<>();

    public static AincradStructureData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                AincradStructureData::load,
                AincradStructureData::new, DATA_NAME);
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

    public static AincradStructureData load(CompoundTag tag) {
        AincradStructureData data = new AincradStructureData();
        ListTag list = tag.getList("placed", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            data.placed.add(list.getString(i));
        }
        return data;
    }
}
