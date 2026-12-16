package com.example.saomod.currency;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * fix495: which Glocken merchants already received their
 * 総督府・両替機. The machine is placed exactly once per
 * merchant; if it is removed afterwards it is never replaced
 * (fresh-world policy: placed/generated facilities are not
 * revived over player edits). Keyed by merchant UUID, which
 * is stable for the persistent merchant entities.
 */
public class ColExchangeData extends SavedData {
    private static final String DATA_NAME = "saomod_col_exchange";

    private final Set<UUID> placed = new HashSet<>();

    public static ColExchangeData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                ColExchangeData::load, ColExchangeData::new,
                DATA_NAME);
    }

    public boolean hasPlaced(UUID merchant) {
        return placed.contains(merchant);
    }

    public void markPlaced(UUID merchant) {
        if (placed.add(merchant)) {
            setDirty();
        }
    }

    private static ColExchangeData load(CompoundTag tag) {
        ColExchangeData data = new ColExchangeData();
        ListTag list = tag.getList("placed", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            try {
                data.placed.add(UUID.fromString(list.getString(i)));
            } catch (IllegalArgumentException ignored) {
                // Skip a corrupt entry rather than fail loading.
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (UUID merchant : placed) {
            list.add(StringTag.valueOf(merchant.toString()));
        }
        tag.put("placed", list);
        return tag;
    }
}
