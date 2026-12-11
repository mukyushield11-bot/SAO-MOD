package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.network.ModNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * Client-only: ability keybinding (default X, rebindable in Controls).
 * Registered with Dist.CLIENT so a dedicated server never loads this class.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ClientSetup {

    public static final KeyMapping ABILITY_KEY = new KeyMapping(
            "key.saomod.ability",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_X,
            "key.categories.saomod");

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(ABILITY_KEY);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onClientTick);
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            // Drain clicks so a press while a screen is open does not fire later.
            while (ABILITY_KEY.consumeClick()) {
                // discard
            }
            return;
        }
        while (ABILITY_KEY.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new ModNetwork.AbilityKeyPacket());
        }
    }
}
