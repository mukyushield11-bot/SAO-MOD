package com.example.saomod.client;

import com.example.saomod.ModEntities;
import com.example.saomod.ModItems;
import com.example.saomod.ability.AbilityManager;
import com.example.saomod.SaoMod;
import com.example.saomod.item.GunItem;
import com.example.saomod.network.ModNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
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
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import com.example.saomod.entity.BossEntity;
import org.lwjgl.glfw.GLFW;

/**
 * Client-only: ability keybinding (default X = 記憶解放術, plus the
 * 雙翼刃 / throwing-weapon exceptions), boss renderers, and the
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
    public static void onClientSetup(FMLClientSetupEvent event) {
        // 金木犀の剣: while petals are out the blade renders transparent.
        // The flag is an NBT tag set server-side, so it syncs to everyone.
        event.enqueueWork(() -> ItemProperties.register(
                ModItems.FRAGRANT_OLIVE_SWORD.get(),
                new ResourceLocation(SaoMod.MOD_ID, "petals_out"),
                (stack, level, entity, seed) -> stack.hasTag()
                        && stack.getTag().getBoolean(AbilityManager.PETALS_OUT_TAG)
                        ? 1.0F : 0.0F));
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(ABILITY_KEY);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onClientTick);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        // One renderer (and custom model) per boss kind.
        event.registerEntityRenderer(ModEntities.XRPHAN_WHITE_WYRM.get(),
                ctx -> new BossRenderer(ctx, BossEntity.Kind.XRPHAN));
        event.registerEntityRenderer(ModEntities.ILLFANG_KOBOLD_LORD.get(),
                ctx -> new BossRenderer(ctx, BossEntity.Kind.ILLFANG));
        event.registerEntityRenderer(ModEntities.FATAL_SCYTHE.get(),
                ctx -> new BossRenderer(ctx, BossEntity.Kind.FATAL_SCYTHE));
        event.registerEntityRenderer(ModEntities.INCARNATE_OF_RADIUS.get(),
                ctx -> new BossRenderer(ctx, BossEntity.Kind.INCARNATE));
        event.registerEntityRenderer(ModEntities.SKULL_REAPER.get(),
                ctx -> new BossRenderer(ctx, BossEntity.Kind.SKULL_REAPER));
        event.registerEntityRenderer(ModEntities.GLEAM_EYES.get(),
                ctx -> new BossRenderer(ctx, BossEntity.Kind.GLEAM_EYES));
        event.registerEntityRenderer(ModEntities.NICHOLAS_RENEGADE.get(),
                ctx -> new BossRenderer(ctx, BossEntity.Kind.NICHOLAS));
        event.registerEntityRenderer(ModEntities.KAGACHI_SAMURAI_LORD.get(),
                ctx -> new BossRenderer(ctx, BossEntity.Kind.KAGACHI));
        event.registerEntityRenderer(ModEntities.ABYSSAL_HORROR.get(),
                ctx -> new BossRenderer(ctx, BossEntity.Kind.ABYSSAL_HORROR));
        event.registerEntityRenderer(ModEntities.SWORD_GOLEM.get(),
                ctx -> new BossRenderer(ctx, BossEntity.Kind.SWORD_GOLEM));
        event.registerEntityRenderer(ModEntities.THROWN_WEAPON.get(), ThrownWeaponRenderer::new);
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
