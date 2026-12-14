package com.example.saomod.ggo;

import com.example.saomod.ModEntities;
import com.example.saomod.SaoMod;
import com.example.saomod.entity.GgoMerchantEntity;
import com.example.saomod.entity.SinonEntity;
import com.example.saomod.network.ModNetwork;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * fix269: GGOカスタマイズ (gun attachments / enhance / repair) is
 * locked at first. Talking to シノン at the 総督府 (SBC Glocken)
 * unlocks it for that player, permanently (persistent data, copied
 * on death in ModEvents). Creative mode bypasses the lock for
 * testing, like the other unlock gates.
 *
 * <p>シノン herself is ensured by {@link #onPlayerTick}: when a
 * player comes near a 総督府 merchant and no シノン is around, one
 * spawns beside the merchant and stays there. That puts her in
 * already-generated Glocken cities too, without regenerating the
 * structure.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class GgoCustomize {

    public static final String TAG = "saomod_ggo_customize_unlocked";

    public static final String LOCKED_MESSAGE =
            "GGOカスタマイズは未開放。総督府のシノンに話しかけよう";

    private GgoCustomize() {}

    /** True once シノン has unlocked it (creative always counts). */
    public static boolean isUnlocked(Player player) {
        return player.isCreative() || hasUnlocked(player);
    }

    public static boolean hasUnlocked(Player player) {
        return player.getPersistentData().getBoolean(TAG);
    }

    /** Unlock for this player; returns true if it was newly opened. */
    public static boolean unlock(ServerPlayer player) {
        if (hasUnlocked(player)) {
            sync(player);
            return false;
        }
        player.getPersistentData().putBoolean(TAG, true);
        player.sendSystemMessage(Component.literal(
                "[SYSTEM] GGOカスタマイズが開放された！"
                        + "（Eメニュー Customize / インベントリGタブ / 総督府の作業台）"));
        sync(player);
        return true;
    }

    public static void sync(ServerPlayer player) {
        ModNetwork.CHANNEL.send(
                PacketDistributor.PLAYER.with(() -> player),
                new ModNetwork.GgoUnlockSyncPacket(hasUnlocked(player)));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sync(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(
            PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sync(player);
        }
    }

    /**
     * Keep one シノン standing by the 総督府 merchants. Checked
     * every 5 seconds per player; only spawns when a merchant is
     * within 32 blocks and no シノン is within 96, so she appears
     * once per city and never multiplies.
     */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 100 != 0
                || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        AABB near = player.getBoundingBox().inflate(32.0);
        var merchants = level.getEntitiesOfClass(
                GgoMerchantEntity.class, near,
                // fix347: anchor on a counter merchant, not a
                // wandering helper robot.
                e -> e.isAlive()
                        && e.kind() != GgoMerchantEntity.Kind.ROBOT);
        if (merchants.isEmpty()) {
            return;
        }
        GgoMerchantEntity merchant = merchants.get(0);
        boolean sinonNear = !level.getEntitiesOfClass(
                SinonEntity.class,
                merchant.getBoundingBox().inflate(96.0),
                e -> e.isAlive()).isEmpty();
        if (sinonNear) {
            return;
        }
        SinonEntity sinon = ModEntities.SINON.get().create(level);
        if (sinon == null) {
            return;
        }
        // Beside the merchant, on the same floor.
        sinon.moveTo(merchant.getX() + 2.0, merchant.getY(),
                merchant.getZ() + 1.0, merchant.getYRot(), 0.0F);
        sinon.setCustomName(Component.literal("シノン"));
        sinon.setCustomNameVisible(true);
        level.addFreshEntity(sinon);
    }
}
