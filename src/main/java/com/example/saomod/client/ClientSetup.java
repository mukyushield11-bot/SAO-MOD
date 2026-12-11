package com.example.saomod.client;

import com.example.saomod.ModEntities;
import com.example.saomod.SaoMod;
import com.example.saomod.item.GunItem;
import com.example.saomod.network.ModNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.world.entity.EntityType;
import com.example.saomod.entity.BossEntity;
import org.lwjgl.glfw.GLFW;

/**
 * Client-only: ability keybinding (default X), boss renderers, and the
 * バレットサークル overlay shown while aiming own gun.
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

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        for (RegistryObject<EntityType<BossEntity>> type : ModEntities.ALL) {
            event.registerEntityRenderer(type.get(), BossRenderer::new);
        }
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), "bullet_circle",
                (gui, guiGraphics, partialTick, screenWidth, screenHeight) -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.player == null || !mc.player.isUsingItem()) {
                        return;
                    }
                    if (!(mc.player.getUseItem().getItem() instanceof GunItem gun)) {
                        return;
                    }
                    int usedTicks = mc.player.getTicksUsingItem();
                    float spread = gun.currentSpreadDeg(mc.player, usedTicks);
                    int radius = Math.max(4, (int) (spread * 6));
                    int cx = screenWidth / 2;
                    int cy = screenHeight / 2;
                    int color = 0xCCFF3333;
                    for (int i = 0; i < 48; i++) {
                        double angle = Math.PI * 2 * i / 48;
                        int x = cx + (int) Math.round(Math.cos(angle) * radius);
                        int y = cy + (int) Math.round(Math.sin(angle) * radius);
                        guiGraphics.fill(x, y, x + 2, y + 2, color);
                    }
                });
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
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
