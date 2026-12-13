package com.example.saomod.guild;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * fix132: minimal guild system. One guild per player; the leader is
 * the first member. Persisted in the overworld data storage so it
 * survives restarts and works across dimensions. Managed through
 * /guild commands (GuildCommands); フラグ・オブ・バラー reads it to
 * decide who receives its buff.
 */
public class GuildData extends SavedData {
    private static final String DATA_NAME = "saomod_guilds";

    /** guild name -> ordered member UUIDs (index 0 = leader). */
    private final Map<String, List<UUID>> guilds = new LinkedHashMap<>();
    /** invited player -> guild name (one pending invite at a time). */
    private final Map<UUID, String> invites = new LinkedHashMap<>();

    public static GuildData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(GuildData::load, GuildData::new, DATA_NAME);
    }

    // ------------------------------------------------------------ queries

    public boolean exists(String name) {
        return name != null && guilds.containsKey(name);
    }

    public Set<String> guildNames() {
        return new LinkedHashSet<>(guilds.keySet());
    }

    public List<UUID> members(String name) {
        List<UUID> list = guilds.get(name);
        return list == null ? List.of() : List.copyOf(list);
    }

    public UUID leader(String name) {
        List<UUID> list = guilds.get(name);
        return list == null || list.isEmpty() ? null : list.get(0);
    }

    public boolean isLeader(String name, UUID player) {
        return player != null && player.equals(leader(name));
    }

    public boolean isMember(String name, UUID player) {
        List<UUID> list = guilds.get(name);
        return list != null && list.contains(player);
    }

    /** Name of the guild the player belongs to, or null. */
    public String guildOf(UUID player) {
        for (Map.Entry<String, List<UUID>> e : guilds.entrySet()) {
            if (e.getValue().contains(player)) {
                return e.getKey();
            }
        }
        return null;
    }

    public String pendingInvite(UUID player) {
        return invites.get(player);
    }

    // ------------------------------------------------------------ mutations
    // Each returns null on success or a Japanese error message.

    public String create(String name, UUID leader) {
        if (name == null || name.isEmpty() || name.length() > 16) {
            return "ギルド名は1〜16文字で指定してください";
        }
        for (String existing : guilds.keySet()) {
            if (existing.equalsIgnoreCase(name)) {
                return "そのギルド名は既に使われています";
            }
        }
        if (guildOf(leader) != null) {
            return "既にギルドに所属しています（/guild leave で脱退）";
        }
        List<UUID> members = new ArrayList<>();
        members.add(leader);
        guilds.put(name, members);
        invites.remove(leader);
        setDirty();
        return null;
    }

    public String invite(String guild, UUID target) {
        if (!exists(guild)) {
            return "ギルドが存在しません";
        }
        if (guildOf(target) != null) {
            return "そのプレイヤーは既にギルドに所属しています";
        }
        invites.put(target, guild);
        setDirty();
        return null;
    }

    /** Accepts the pending invite; returns the guild name or null. */
    public String accept(UUID player) {
        String guild = invites.remove(player);
        if (guild == null || !exists(guild) || guildOf(player) != null) {
            setDirty();
            return null;
        }
        guilds.get(guild).add(player);
        setDirty();
        return guild;
    }

    /**
     * Leaves the current guild. If the leader leaves, leadership
     * passes to the next member; a solo guild is disbanded.
     * Returns the guild left, or null if not in a guild.
     */
    public String leave(UUID player) {
        String guild = guildOf(player);
        if (guild == null) {
            return null;
        }
        List<UUID> members = guilds.get(guild);
        members.remove(player);
        if (members.isEmpty()) {
            guilds.remove(guild);
            invites.values().removeIf(guild::equals);
        }
        setDirty();
        return guild;
    }

    public String disband(String guild) {
        if (guilds.remove(guild) == null) {
            return "ギルドが存在しません";
        }
        invites.values().removeIf(guild::equals);
        setDirty();
        return null;
    }

    public String kick(String guild, UUID target) {
        List<UUID> members = guilds.get(guild);
        if (members == null || !members.contains(target)) {
            return "そのプレイヤーはメンバーではありません";
        }
        if (isLeader(guild, target)) {
            return "リーダーはキックできません";
        }
        members.remove(target);
        setDirty();
        return null;
    }

    // ------------------------------------------------------------ NBT

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag guildTag = new CompoundTag();
        for (Map.Entry<String, List<UUID>> e : guilds.entrySet()) {
            ListTag list = new ListTag();
            for (UUID member : e.getValue()) {
                list.add(StringTag.valueOf(member.toString()));
            }
            guildTag.put(e.getKey(), list);
        }
        tag.put("guilds", guildTag);
        CompoundTag inviteTag = new CompoundTag();
        invites.forEach((uuid, guild) -> inviteTag.putString(uuid.toString(), guild));
        tag.put("invites", inviteTag);
        return tag;
    }

    public static GuildData load(CompoundTag tag) {
        GuildData data = new GuildData();
        CompoundTag guildTag = tag.getCompound("guilds");
        for (String name : guildTag.getAllKeys()) {
            List<UUID> members = new ArrayList<>();
            for (Tag entry : guildTag.getList(name, Tag.TAG_STRING)) {
                try {
                    members.add(UUID.fromString(entry.getAsString()));
                } catch (IllegalArgumentException ignored) {
                    // skip corrupt entries
                }
            }
            if (!members.isEmpty()) {
                data.guilds.put(name, members);
            }
        }
        CompoundTag inviteTag = tag.getCompound("invites");
        for (String uuid : inviteTag.getAllKeys()) {
            try {
                data.invites.put(UUID.fromString(uuid), inviteTag.getString(uuid));
            } catch (IllegalArgumentException ignored) {
                // skip corrupt entries
            }
        }
        return data;
    }
}
