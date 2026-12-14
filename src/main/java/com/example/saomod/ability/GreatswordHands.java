package com.example.saomod.ability;

import com.example.saomod.SaoMod;
import com.example.saomod.WeaponCategories;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingUseTotemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix273: 大剣枠 greatswords are two-handed.
 *
 * <ul>
 *   <li>A greatsword cannot be held in the offhand. The server tick
 *       moves it back into the inventory the moment it lands there
 *       (inventory click, F-swap, pickup into an empty offhand, ...),
 *       so it can never actually be wielded from that hand. If the
 *       inventory is completely full it swaps with a non-greatsword
 *       main hand instead of dropping; only a full inventory plus a
 *       greatsword already in the main hand drops it at the feet.</li>
 *   <li>While a greatsword is in the main hand the offhand is
 *       disabled: the item stays in the slot but does nothing.
 *       Right-click use / block placement / entity interaction from
 *       the offhand is cancelled, an already-raised shield (or food /
 *       bow use) is stopped, an offhand totem does not save the
 *       player, and dual-wield alternating attacks never swing the
 *       offhand weapon ({@link DualWield#isDualWielding}). The plain
 *       right-hold charges the greatsword skill instead of raising
 *       an offhand shield (ChargeAbilityItem).</li>
 * </ul>
 *
 * Applies in creative too, so the rule is testable there. No protocol
 * change: enforcement is server-side, the interact cancels also run
 * on the client for prediction.
 *
 * <p>fix429: main-hand-only weapons (An Incarnate of the Radius --
 * one-handed sword category, but オフハンド不可／二刀流不可) share
 * the bounce-back: the weapon itself cannot sit in the offhand, and
 * while it is in the main hand a sword-like offhand weapon (which
 * would be dual wielding) is bounced back too. Unlike a greatsword
 * it does not disable the whole offhand: a shield etc. stays usable.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class GreatswordHands {

    /** Last "offhand disabled" actionbar tick per player (anti-spam). */
    private static final Map<UUID, Long> LAST_MESSAGE =
            new ConcurrentHashMap<>();

    private GreatswordHands() {}

    /** True while the player's offhand is disabled by a main-hand
     *  greatsword (fix273). */
    public static boolean offhandDisabled(Player player) {
        return player != null
                && WeaponCategories.isGreatsword(player.getMainHandItem());
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || !(event.player instanceof ServerPlayer player)
                || !player.isAlive() || player.isSpectator()) {
            return;
        }
        // 大剣はオフハンドに持てない: bounce it back to the inventory.
        if (WeaponCategories.isGreatsword(player.getOffhandItem())) {
            relocateOffhandItem(player, "大剣はオフハンドに持てない",
                    true);
        } else if (WeaponCategories.isMainHandOnly(
                player.getOffhandItem())) {
            // fix429: Radius は片手剣だがオフハンド不可.
            relocateOffhandItem(player,
                    "An Incarnate of the Radiusはオフハンドに持てない",
                    !DualWield.isSwordLike(player.getMainHandItem()));
        } else if (WeaponCategories.isMainHandOnly(
                        player.getMainHandItem())
                && DualWield.isSwordLike(player.getOffhandItem())) {
            // fix429: Radius 装備中は二刀流不可 (盾などは可).
            relocateOffhandItem(player,
                    "An Incarnate of the Radius装備中は二刀流不可",
                    false);
        }
        // メインハンドの大剣でオフハンド無効: stop any offhand use
        // already in progress (shield raised before the swap, food,
        // bow, ...). New uses are cancelled by the handlers below.
        if (offhandDisabled(player) && player.isUsingItem()
                && player.getUsedItemHand() == InteractionHand.OFF_HAND) {
            player.stopUsingItem();
            message(player, "大剣装備中はオフハンド無効");
        }
    }

    /**
     * Bounce the offhand stack back into the inventory. With a full
     * inventory it moves to an empty main hand; {@code maySwapToMain}
     * also allows swapping with a non-greatsword main hand rather
     * than dropping (the old main-hand item lands in the offhand).
     * fix429 passes false where a swap would recreate the forbidden
     * pair (Radius + sword), so those drop at the feet instead.
     */
    private static void relocateOffhandItem(ServerPlayer player,
                                            String text,
                                            boolean maySwapToMain) {
        ItemStack moving = player.getOffhandItem().copy();
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        if (!player.getInventory().add(moving) && !moving.isEmpty()) {
            ItemStack main = player.getMainHandItem();
            if (main.isEmpty()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, moving);
            } else if (maySwapToMain
                    && !WeaponCategories.isGreatsword(main)
                    && !WeaponCategories.isMainHandOnly(main)) {
                player.setItemInHand(InteractionHand.MAIN_HAND, moving);
                player.setItemInHand(InteractionHand.OFF_HAND, main);
            } else {
                player.drop(moving, false);
            }
        }
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        if (player.containerMenu != player.inventoryMenu) {
            player.containerMenu.broadcastChanges();
        }
        message(player, text);
    }

    // ---- オフハンド無効: no use / placement / interaction ----

    @SubscribeEvent
    public static void onRightClickItem(
            PlayerInteractEvent.RightClickItem event) {
        cancelOffhand(event, event.getHand());
    }

    @SubscribeEvent
    public static void onRightClickBlock(
            PlayerInteractEvent.RightClickBlock event) {
        cancelOffhand(event, event.getHand());
    }

    @SubscribeEvent
    public static void onEntityInteract(
            PlayerInteractEvent.EntityInteract event) {
        cancelOffhand(event, event.getHand());
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(
            PlayerInteractEvent.EntityInteractSpecific event) {
        cancelOffhand(event, event.getHand());
    }

    private static void cancelOffhand(PlayerInteractEvent event,
                                      InteractionHand hand) {
        Player player = event.getEntity();
        if (hand != InteractionHand.OFF_HAND || player.isSpectator()
                || !offhandDisabled(player)) {
            return;
        }
        event.setCanceled(true);
        if (player instanceof ServerPlayer serverPlayer) {
            message(serverPlayer, "大剣装備中はオフハンド無効");
        }
    }

    /** Belt and braces: an offhand use that somehow starts anyway
     *  (shield / food / bow / ...) is cancelled at the start. The
     *  event carries no hand, so the stack identity decides. */
    @SubscribeEvent
    public static void onUseItemStart(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player
                && offhandDisabled(player)
                && event.getItem() == player.getOffhandItem()) {
            event.setCanceled(true);
        }
    }

    /** An offhand totem does not trigger while a greatsword occupies
     *  both hands. A main-hand totem is unaffected. */
    @SubscribeEvent
    public static void onUseTotem(LivingUseTotemEvent event) {
        if (event.getHandHolding() == InteractionHand.OFF_HAND
                && event.getEntity() instanceof Player player
                && offhandDisabled(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_MESSAGE.remove(event.getEntity().getUUID());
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
