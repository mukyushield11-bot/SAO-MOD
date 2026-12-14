package com.example.saomod.worldtree;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * fix380: 世界樹ダンジョンの設置記録。妖精の森に一度だけ建て、
 * 以後は再生成しない（プレイヤーの改変を上書きしないため）。
 * ボスの再出現時刻もここに持つ。
 */
public class WorldTreeData extends SavedData {
    private static final String DATA_NAME = "saomod_world_tree";

    private boolean built;
    private BlockPos center = BlockPos.ZERO;
    private long bossRespawnAt;

    public static WorldTreeData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                WorldTreeData::load, WorldTreeData::new, DATA_NAME);
    }

    public boolean isBuilt() {
        return built;
    }

    /** Trunk centre at ground level (baseY = floor level). */
    public BlockPos center() {
        return center;
    }

    public void markBuilt(BlockPos pos) {
        built = true;
        center = pos.immutable();
        setDirty();
    }

    public long bossRespawnAt() {
        return bossRespawnAt;
    }

    public void setBossRespawnAt(long gameTime) {
        if (bossRespawnAt != gameTime) {
            bossRespawnAt = gameTime;
            setDirty();
        }
    }

    private static WorldTreeData load(CompoundTag tag) {
        WorldTreeData data = new WorldTreeData();
        data.built = tag.getBoolean("built");
        data.center = new BlockPos(tag.getInt("x"), tag.getInt("y"),
                tag.getInt("z"));
        data.bossRespawnAt = tag.getLong("boss_respawn_at");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("built", built);
        tag.putInt("x", center.getX());
        tag.putInt("y", center.getY());
        tag.putInt("z", center.getZ());
        tag.putLong("boss_respawn_at", bossRespawnAt);
        return tag;
    }
}
