package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.WeaponCategories;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix273 client side: while a 大剣枠 greatsword is in the main hand
 * the offhand is disabled (see ability.GreatswordHands), so the
 * offhand item is not drawn in first person either -- a shield that
 * cannot raise should not fill the screen. The item stays in the
 * offhand slot and is still visible in third person / inventory.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class GreatswordOffhandClient {

    private GreatswordOffhandClient() {}

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getHand() == InteractionHand.OFF_HAND
                && mc.player != null
                && WeaponCategories.isGreatsword(
                        mc.player.getMainHandItem())) {
            event.setCanceled(true);
        }
    }
}
