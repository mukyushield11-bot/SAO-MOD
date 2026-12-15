package com.example.saomod.ability;

import com.example.saomod.SaoMod;
import com.example.saomod.item.GunItem;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix329: which guns may sit in the offhand, plus the dual-pistol
 * special motion tick.
 *
 * <ul>
 *   <li>Only pistols （ハンドガン) may be dual-wielded as guns.
 *       A sniper rifle / assault rifle (or any other non-pistol
 *       gun) in the offhand is bounced back into the inventory the
 *       moment it lands there, and so is a pistol paired with a
 *       non-pistol gun in the main hand -- 二丁拳銃 is pistol +
 *       pistol only. Light blades count as swords, so 光剣 +
 *       offhand pistol (the X special) and a light blade in the
 *       offhand stay allowed.</li>
 *   <li>While 二丁拳銃's alternating special motion runs
 *       (GunItem), this tick advances it: one round at a time,
 *       alternating hands, damage +1, for as many rounds as were
 *       loaded. Holding left-click and mashing clicks both keep
 *       it alive (input lease in GunItem).</li>
 * </ul>
 *
 * Applies in creative too, so the rule is testable there. No
 * protocol change: enforcement and the motion are server-side,
 * the alternating hand swings are vanilla-synced.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class GunHands {

    /** Last restriction message tick per player (anti-spam). */
    private static final Map<UUID, Long> LAST_MESSAGE =
            new ConcurrentHashMap<>();

    private GunHands() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)
                || !player.isAlive() || player.isSpectator()) {
            return;
        }
        if (!GunItem.offhandGunAllowed(player)) {
            relocateOffhandGun(player);
        }
        GunItem.tickDualPistols(player);
        // fix476: ADS upkeep (swap / scoped sprint cancel,
        // toggle-mode pose re-assert).
        GunItem.tickAds(player);
    }

    private static void relocateOffhandGun(ServerPlayer player) {
        ItemStack moving = player.getOffhandItem().copy();
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        GunItem.cancelDualPistols(player.getUUID());
        if (!player.getInventory().add(moving) && !moving.isEmpty()) {
            ItemStack main = player.getMainHandItem();
            if (main.isEmpty()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, moving);
            } else if (!(main.getItem() instanceof GunItem mainGun)
                    || mainGun.gunClass() == GunItem.GunClass.LIGHTBLADE) {
                // Full inventory: swap hands rather than drop the
                // gun. The old main-hand item (sword / light blade)
                // is allowed in the offhand.
                player.setItemInHand(InteractionHand.MAIN_HAND, moving);
                player.setItemInHand(InteractionHand.OFF_HAND, main);
            } else {
                // Main hand already holds a gun: swapping would
                // just move the problem to the other hand.
                player.drop(moving, false);
            }
        }
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        if (player.containerMenu != player.inventoryMenu) {
            player.containerMenu.broadcastChanges();
        }
        message(player, "オフハンドに持てる銃はピストルのみ"
                + "（スナイパー／アサルトライフル等は二本持ち不可）");
    }

    /** Actionbar message, at most once per second per player. */
    private static void message(ServerPlayer player, String text) {
        long now = player.level().getGameTime();
        Long last = LAST_MESSAGE.get(player.getUUID());
        if (last != null && now - last < 20L) {
            return;
        }
        LAST_MESSAGE.put(player.getUUID(), now);
        player.displayClientMessage(Component.literal(text), true);
    }
}
