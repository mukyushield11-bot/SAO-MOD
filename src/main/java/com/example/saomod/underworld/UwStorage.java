package com.example.saomod.underworld;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** fix512: per-player Underworld storage (medicuboid deposit,
 *  UW-local inventory, console export box, last medicuboid). */
public class UwStorage extends SavedData {
    private final Map<UUID, CompoundTag> players = new HashMap<>();
    private boolean cathedralBuilt;

    public static UwStorage get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                UwStorage::load, UwStorage::new, "saomod_underworld");
    }

    public CompoundTag of(UUID id) {
        return players.computeIfAbsent(id, k -> new CompoundTag());
    }

    public boolean cathedralBuilt() { return cathedralBuilt; }
    public void markCathedralBuilt() { cathedralBuilt = true; setDirty(); }
    public void touch() { setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("cathedral", cathedralBuilt);
        CompoundTag all = new CompoundTag();
        players.forEach((id, t) -> all.put(id.toString(), t));
        tag.put("players", all);
        return tag;
    }

    public static UwStorage load(CompoundTag tag) {
        UwStorage s = new UwStorage();
        s.cathedralBuilt = tag.getBoolean("cathedral");
        CompoundTag all = tag.getCompound("players");
        for (String key : all.getAllKeys()) {
            try { s.players.put(UUID.fromString(key), all.getCompound(key)); }
            catch (IllegalArgumentException ignored) {}
        }
        return s;
    }

    public static ListTag list(CompoundTag t, String key) {
        return t.getList(key, 10);
    }
}
