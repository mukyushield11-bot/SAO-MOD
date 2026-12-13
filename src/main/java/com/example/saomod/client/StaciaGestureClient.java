package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix153: SAO-style menu gesture. Right-clicking empty air with an
 * empty main hand opens ステイシアの窓, in addition to the V key
 * (ClientSetup.STACIA_KEY, unchanged).
 *
 * <p>Client-only detection: vanilla sends no packet for an empty-hand
 * right-click on air, so the gesture is recognised here and reuses
 * the existing {@link ModNetwork.OpenStaciaPacket}; the server still
 * creates the menu. No protocol change.
 *
 * <p>Guards, so vanilla behaviour is never hijacked:
 * <ul>
 *   <li>only the use key (right-click), only its main-hand pass --
 *       Forge fires this event once per hand inside startUseItem,
 *       and cancelling returns from the whole interaction;</li>
 *   <li>main hand empty (the requested condition) AND offhand empty,
 *       otherwise the offhand item (shield, food, ...) keeps its
 *       vanilla right-click use;</li>
 *   <li>crosshair must be a MISS (empty air): looking at a block or
 *       entity keeps the normal interaction;</li>
 *   <li>no screen open, player alive and not spectating.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class StaciaGestureClient {

    private StaciaGestureClient() {}

    @SubscribeEvent
    public static void onInteractionKey(
            InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem()
                || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null
                || !mc.player.isAlive() || mc.player.isSpectator()
                || !mc.player.getMainHandItem().isEmpty()
                || !mc.player.getOffhandItem().isEmpty()
                || mc.hitResult == null
                || mc.hitResult.getType() != HitResult.Type.MISS) {
            return;
        }
        event.setSwingHand(false);
        event.setCanceled(true);
        ModNetwork.CHANNEL.sendToServer(new ModNetwork.OpenStaciaPacket());
    }
}
