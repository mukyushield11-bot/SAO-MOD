package com.example.saomod.client;

import com.example.saomod.ModEntities;
import com.example.saomod.ModGunItems;
import com.example.saomod.ModItems;
import com.example.saomod.ability.AbilityManager;
import com.example.saomod.SaoMod;
import com.example.saomod.entity.BossEntity;
import com.example.saomod.item.GunItem;
import com.example.saomod.network.ModNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.registries.RegistryObject;
import org.lwjgl.glfw.GLFW;

/**
 * Client-only: keybindings (X = 記憶解放術 etc., R = reload), boss
 * renderers, the バレットサークル overlay, ADS zoom / hand centering /
 * recoil, and the {@code saomod:held} item-model predicate that swaps flat
 * inventory icons for the 3D gun model / thick sword art while held.
 * Registered with Dist.CLIENT so a dedicated server never loads this class.
 *
 * <p>Gun controls follow Flan's Mod / ドルフロMOD / ゲリラMOD conventions
 * (fix8): <b>right-click hold = ADS</b> (FOV zoom, snipers strongest; gun
 * model centred; bullet circle shrinks, spread x0.35), <b>left-click
 * (hold) = fire</b> (hip-fire allowed, wider circle), <b>R = reload</b>
 * magazine. Recoil kicks the camera up per shot with partial recovery.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ClientSetup {

    public static final KeyMapping ABILITY_KEY = new KeyMapping(
            "key.saomod.ability",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_X,
            "key.categories.saomod");

    public static final KeyMapping RELOAD_KEY = new KeyMapping(
            "key.saomod.reload",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            "key.categories.saomod");

    /** Bullet circle / prediction line colour: teal between green and cyan. */
    public static final int BULLET_CIRCLE_COLOR = 0xCC2EE6C8;

    private static boolean adsActive;
    private static float adsBlend; // 0 = hip, 1 = fully aimed (smoothed)
    private static float recoilKick; // decaying hand/camera kick 0..~2
    private static float recoilRecover; // pitch degrees left to recover

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            // 金木犀の剣: while petals are out the blade renders transparent.
            // The flag is an NBT tag set server-side, so it syncs to everyone.
            ItemProperties.register(
                    ModItems.FRAGRANT_OLIVE_SWORD.get(),
                    new ResourceLocation(SaoMod.MOD_ID, "petals_out"),
                    (stack, level, entity, seed) -> stack.hasTag()
                            && stack.getTag().getBoolean(AbilityManager.PETALS_OUT_TAG)
                            ? 1.0F : 0.0F);
            // saomod:held = 1 while the stack is in a hand. Guns swap their
            // flat icon for the 3D model; 青薔薇/夜空 swap the clean thin
            // icon for the thick held art. Inventory/ground stay flat/clean.
            ResourceLocation held = new ResourceLocation(SaoMod.MOD_ID, "held");
            for (RegistryObject<Item> gun : ModGunItems.ALL_GUNS) {
                ItemProperties.register(gun.get(), held, ClientSetup::heldPredicate);
            }
            ItemProperties.register(ModItems.HECATE_II.get(), held,
                    ClientSetup::heldPredicate);
            ItemProperties.register(ModItems.BLUE_ROSE_SWORD.get(), held,
                    ClientSetup::heldPredicate);
            ItemProperties.register(ModItems.NIGHT_SKY_SWORD.get(), held,
                    ClientSetup::heldPredicate);
        });
    }

    private static float heldPredicate(ItemStack stack,
                                       net.minecraft.client.multiplayer.ClientLevel level,
                                       LivingEntity entity, int seed) {
        return entity != null
                && (entity.getMainHandItem() == stack
                        || entity.getOffhandItem() == stack)
                ? 1.0F : 0.0F;
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(ABILITY_KEY);
        event.register(RELOAD_KEY);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onComputeFov);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onRenderHand);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onInteractionKey);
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
                    if (mc.player == null) {
                        return;
                    }
                    ItemStack heldStack = mc.player.getMainHandItem();
                    if (!(heldStack.getItem() instanceof GunItem gun)
                            || gun.gunClass() == GunItem.GunClass.LIGHTBLADE) {
                        return;
                    }
                    if (!adsActive && !mc.options.keyAttack.isDown()) {
                        return; // circle shows while ADS or hip-firing
                    }
                    int usedTicks = adsActive ? mc.player.getTicksUsingItem() : 0;
                    float spread = gun.currentSpreadDeg(mc.player, usedTicks, adsActive);
                    int radius = Math.max(4, (int) (spread * 6));
                    int cx = screenWidth / 2;
                    int cy = screenHeight / 2;
                    for (int i = 0; i < 48; i++) {
                        double angle = Math.PI * 2 * i / 48;
                        int x = cx + (int) Math.round(Math.cos(angle) * radius);
                        int y = cy + (int) Math.round(Math.sin(angle) * radius);
                        guiGraphics.fill(x, y, x + 2, y + 2, BULLET_CIRCLE_COLOR);
                    }
                    // Centre dot while ADS.
                    if (adsActive) {
                        guiGraphics.fill(cx - 1, cy - 1, cx + 1, cy + 1,
                                BULLET_CIRCLE_COLOR);
                    }
                });
    }

    private static boolean holdingGun(Minecraft mc) {
        if (mc.player == null) {
            return false;
        }
        Item item = mc.player.getMainHandItem().getItem();
        return (item instanceof GunItem gun
                && gun.gunClass() != GunItem.GunClass.LIGHTBLADE)
                || item == ModItems.HECATE_II.get();
    }

    private static float adsZoomFactor(Minecraft mc) {
        Item item = mc.player.getMainHandItem().getItem();
        if (item == ModItems.HECATE_II.get()) {
            return 0.35F;
        }
        if (item instanceof GunItem gun) {
            return switch (gun.gunClass()) {
                case SNIPER, ANTIMATERIEL -> 0.35F;
                case BATTLE_RIFLE -> 0.55F;
                case HANDGUN -> 0.8F;
                default -> 0.7F;
            };
        }
        return 1.0F;
    }

    private static void onComputeFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (adsBlend > 0.01F && holdingGun(mc)) {
            float zoom = 1.0F - (1.0F - adsZoomFactor(mc)) * adsBlend;
            event.setFOV(event.getFOV() * zoom);
        }
    }

    private static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (adsBlend > 0.01F && event.getHand() == InteractionHand.MAIN_HAND
                && holdingGun(mc)) {
            // Move the gun toward screen centre while aiming.
            // Placeholder offsets, tune after test play.
            event.getPoseStack().translate(
                    -0.52 * adsBlend, 0.14 * adsBlend,
                    -0.08 * adsBlend + recoilKick * 0.06F);
        }
    }

    /** Left-click is fire while holding a gun: suppress vanilla swing/mine. */
    private static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.isAttack() && holdingGunItem(mc)) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    private static boolean holdingGunItem(Minecraft mc) {
        return mc.player != null
                && mc.player.getMainHandItem().getItem() instanceof GunItem gun
                && gun.gunClass() != GunItem.GunClass.LIGHTBLADE;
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
            while (RELOAD_KEY.consumeClick()) {
                // discard
            }
            adsActive = false;
            adsBlend = 0.0F;
            recoilKick = 0.0F;
            recoilRecover = 0.0F;
            return;
        }
        while (ABILITY_KEY.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new ModNetwork.AbilityKeyPacket());
        }
        while (RELOAD_KEY.consumeClick()) {
            if (holdingGunItem(mc)) {
                ModNetwork.CHANNEL.sendToServer(new ModNetwork.ReloadPacket());
            }
        }
        // ADS = right-click hold (item use). Hecate II: bow draw counts.
        adsActive = holdingGun(mc) && mc.player.isUsingItem()
                && mc.player.getUseItem() == mc.player.getMainHandItem();
        adsBlend += ((adsActive ? 1.0F : 0.0F) - adsBlend) * 0.35F;
        if (adsBlend < 0.01F) {
            adsBlend = 0.0F;
        }
        // Fire = left-click hold; server enforces interval/magazine/reload.
        if (holdingGunItem(mc) && mc.options.keyAttack.isDown()) {
            ModNetwork.CHANNEL.sendToServer(new ModNetwork.FirePacket());
            applyRecoil(mc);
        }
        // Recoil recovery: give back most of the pitch kick smoothly.
        if (recoilRecover > 0.01F) {
            float give = recoilRecover * 0.18F;
            mc.player.setXRot(mc.player.getXRot() + give);
            recoilRecover -= give;
        } else {
            recoilRecover = 0.0F;
        }
        recoilKick *= 0.72F;
    }

    private static long lastRecoilTick;

    private static void applyRecoil(Minecraft mc) {
        GunItem gun = (GunItem) mc.player.getMainHandItem().getItem();
        long now = mc.level != null ? mc.level.getGameTime() : 0;
        if (now - lastRecoilTick < gun.intervalTicks()) {
            return; // one kick per actual shot interval
        }
        if (GunItem.magazineOf(mc.player.getMainHandItem()) <= 0
                && !mc.player.isCreative()) {
            return; // dry fire: no kick
        }
        lastRecoilTick = now;
        float kick = gun.recoilDeg() * (adsActive ? 0.75F : 1.0F);
        mc.player.setXRot(mc.player.getXRot() - kick);
        mc.player.setYRot(mc.player.getYRot()
                + (mc.level.random.nextFloat() - 0.5F) * kick * 0.35F);
        recoilRecover += kick * 0.65F;
        recoilKick = Math.min(2.0F, recoilKick + kick * 0.55F);
    }
}
