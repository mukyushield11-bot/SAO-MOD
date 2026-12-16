package com.example.saomod.alo;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * fix511: Alfheim arrival plaza record. The plaza is built once,
 * on first entry, and never rebuilt over player edits (fix495
 * no-overwrite rule); its centre is the fixed arrival point and
 * the anchor for the ユウキ / シノン(ALO) / リーファ(ALO) homes.
 */
public class AloWorldData extends SavedData {

    private static final String DATA_NAME = "saomod_alo_world";
    private BlockPos plazaCenter;

    public static AloWorldData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                AloWorldData::load, AloWorldData::new, DATA_NAME);
    }

    public boolean isPlazaBuilt() {
        return plazaCenter != null;
    }

    public BlockPos plazaCenter() {
        return plazaCenter;
    }

    public void markPlazaBuilt(BlockPos center) {
        plazaCenter = center.immutable();
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        if (plazaCenter != null) {
            tag.putLong("plaza", plazaCenter.asLong());
        }
        return tag;
    }

    public static AloWorldData load(CompoundTag tag) {
        AloWorldData data = new AloWorldData();
        if (tag.contains("plaza")) {
            data.plazaCenter = BlockPos.of(tag.getLong("plaza"));
        }
        return data;
    }
}
