package com.example.saomod.block;

import com.example.saomod.ModBlockEntities;
import com.example.saomod.guild.GuildData;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * fix132: placed フラグ・オブ・バラー. No sword skill; it is a
 * placeable banner that buffs players within 300 m.
 * Unset flag: everyone in range gets Resistance I.
 * Guild flag: only that guild's members, Resistance I + Strength I
 * + Speed I. (Numbers are placeholders.)
 */
public class FlagOfValorBlockEntity extends BlockEntity {
    public static final double BUFF_RADIUS = 300.0;
    private static final int TICK_INTERVAL = 20;
    private static final int EFFECT_DURATION = 70;

    @Nullable
    private String guild;
    @Nullable
    private UUID owner;

    public FlagOfValorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLAG_OF_VALOR.get(), pos, state);
    }

    @Nullable
    public String guild() {
        return guild;
    }

    public void setGuild(@Nullable String guild) {
        this.guild = guild;
        setChanged();
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
        setChanged();
    }

    public static void tick(Level level, BlockPos pos, BlockState state,
                            FlagOfValorBlockEntity flag) {
        if (!(level instanceof ServerLevel serverLevel)
                || level.getGameTime() % TICK_INTERVAL != 0) {
            return;
        }
        GuildData guilds = GuildData.get(serverLevel.getServer());
        String guildName = flag.guild;
        // A flag whose guild was disbanded behaves as unset.
        boolean guildFlag = guildName != null && guilds.exists(guildName);
        Vec3 center = Vec3.atCenterOf(pos);
        double radiusSqr = BUFF_RADIUS * BUFF_RADIUS;
        for (ServerPlayer player : serverLevel.players()) {
            if (player.distanceToSqr(center) > radiusSqr) {
                continue;
            }
            if (guildFlag && !guilds.isMember(guildName, player.getUUID())) {
                continue;
            }
            apply(player, MobEffects.DAMAGE_RESISTANCE);
            if (guildFlag) {
                apply(player, MobEffects.DAMAGE_BOOST);
                apply(player, MobEffects.MOVEMENT_SPEED);
            }
        }
    }

    private static void apply(ServerPlayer player, MobEffect effect) {
        player.addEffect(new MobEffectInstance(effect, EFFECT_DURATION, 0,
                true, false, true));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (guild != null) {
            tag.putString("guild", guild);
        }
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        guild = tag.contains("guild") ? tag.getString("guild") : null;
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
    }
}
