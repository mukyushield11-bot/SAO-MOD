package com.example.saomod.client;

import com.example.saomod.ModEntities;
import com.example.saomod.ModGunItems;
import com.example.saomod.ModItems;
import com.example.saomod.ModSaopItems;
import com.example.saomod.ability.AbilityManager;
import com.example.saomod.ability.DualWield;
import com.example.saomod.SaoMod;
import com.example.saomod.entity.BossEntity;
import com.example.saomod.item.GunItem;
import com.example.saomod.network.ModNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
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
 * inventory icons for the 3D gun model / slim 3D sword model while held (fix14).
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

    /** 青薔薇/赤薔薇 freeze visual (fix9): entity id -> expiry game tick.
     *  Server refreshes every 20 ticks while frozen; entries self-expire
     *  ~2 s after refreshes stop (release/death/logout), so ice never
     *  lingers. Ice encases the feet/lower body. */
    private static final Map<Integer, Long> FROZEN_VISUAL = new HashMap<>();
    /** fix12: last seen client level; entity ids / game time are only
     *  meaningful within one level, so per-level state resets on change. */
    private static Object lastClientLevel;

    private static void checkLevelChange(Minecraft mc) {
        if (mc.level != lastClientLevel) {
            lastClientLevel = mc.level;
            FROZEN_VISUAL.clear();
            lastRecoilTick = -1000000L; // first shot in a new world recoils
        }
    }

    private static final ResourceLocation ICE_TEXTURE =
            new ResourceLocation("minecraft", "textures/block/ice.png");

    public static void setFrozenVisual(int entityId, boolean frozen) {
        Minecraft mc = Minecraft.getInstance();
        if (!frozen) {
            FROZEN_VISUAL.remove(entityId);
        } else if (mc.level != null) {
            FROZEN_VISUAL.put(entityId, mc.level.getGameTime() + 45L);
        }
    }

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
                            // fix12: expiry so a dropped/given sword does
                            // not stay transparent forever.
                            && (level == null || !stack.getTag().contains(
                                    AbilityManager.PETALS_OUT_EXPIRY_TAG)
                                    || stack.getTag().getLong(
                                            AbilityManager.PETALS_OUT_EXPIRY_TAG)
                                            > level.getGameTime())
                            ? 1.0F : 0.0F);
            // saomod:held = 1 while the stack is in a hand. Guns swap their
            // flat icon for the 3D model; swords (fix18) swap the 64x64
            // inventory icon for the 512px hires held texture, same design.
            // Inventory/ground/slots stay on the current icon (heldPredicate
            // returns 0 during HUD/screen rendering).
            ResourceLocation held = new ResourceLocation(SaoMod.MOD_ID, "held");
            for (RegistryObject<Item> gun : ModGunItems.ALL_GUNS) {
                ItemProperties.register(gun.get(), held, ClientSetup::heldPredicate);
            }
            ItemProperties.register(ModItems.HECATE_II.get(), held,
                    ClientSetup::heldPredicate);
            // fix18: concept/base swords held in ModItems.
            for (RegistryObject<Item> sword : java.util.List.of(
                    ModItems.NIGHT_SKY_SWORD, ModItems.BLUE_ROSE_SWORD,
                    ModItems.RED_ROSE_SWORD, ModItems.FRAGRANT_OLIVE_SWORD,
                    ModItems.TIME_PIERCING_SWORD,
                    ModItems.HEAVEN_PIERCING_SWORD, ModItems.BLACK_LILY_SWORD,
                    ModItems.RADIANT_LIGHT, ModItems.VERDURAS_ANIMA,
                    ModItems.SILVARY_ETERNITY, ModItems.LAMBENT_LIGHT,
                    ModItems.SWEEP_SABER)) {
                ItemProperties.register(sword.get(), held,
                        ClientSetup::heldPredicate);
            }
            // fix18: SAOP sword-like categories (fix17 large-display set),
            // plus guilty_thorn. Elucidator/dark_repulser are SWORD here.
            java.util.Set<String> heldCats = java.util.Set.of(
                    "SWORD", "RAPIER", "DAGGER", "CURVED", "KATANA", "KNIFE",
                    "GREATSWORD");
            for (RegistryObject<Item> weapon : ModSaopItems.ALL) {
                String id = weapon.getId().getPath();
                if (heldCats.contains(ModSaopItems.CATEGORY.get(id))
                        || id.equals("guilty_thorn")) {
                    ItemProperties.register(weapon.get(), held,
                            ClientSetup::heldPredicate);
                }
            }
            // fix15: bow concept weapons （アニヒレート・レイ/熾焔弓） held =
            // large vertical 3D bow; charging swaps to drawn-string +
            // light-arrow models. Vanilla registers pulling/pull only for
            // minecraft:bow, so register the same predicates here (pull
            // reaches 0.65/0.9 at 13/18 ticks, just after the 12-tick
            // charge threshold). Overrides also require saomod:held=1, so
            // the hotbar slot keeps the flat icon while charging.
            for (RegistryObject<Item> bow : java.util.List.of(
                    ModItems.ANNIHILATE_RAY, ModItems.SCORCHING_FLAME_BOW)) {
                ItemProperties.register(bow.get(), held,
                        ClientSetup::heldPredicate);
                ItemProperties.register(bow.get(),
                        new ResourceLocation("pulling"),
                        (stack, level, entity, seed) -> entity != null
                                && entity.isUsingItem()
                                && entity.getUseItem() == stack ? 1.0F : 0.0F);
                ItemProperties.register(bow.get(),
                        new ResourceLocation("pull"),
                        (stack, level, entity, seed) -> {
                            if (entity == null || entity.getUseItem() != stack) {
                                return 0.0F;
                            }
                            float used = stack.getUseDuration()
                                    - entity.getUseItemRemainingTicks();
                            return Math.min(1.0F, used / 20.0F);
                        });
            }
        });
    }

    /** fix14: true while the HUD (hotbar etc.) is rendering. The held
     *  predicate must be 0 there -- and in any open screen -- so the
     *  selected hotbar slot / inventory always shows the clean flat icon
     *  at normal size, while first/third-person hands (rendered with the
     *  level, before the GUI) show the 3D held model. ItemProperties
     *  predicates cannot see ItemDisplayContext, hence this flag. */
    private static boolean renderingGui;

    private static float heldPredicate(ItemStack stack,
                                       net.minecraft.client.multiplayer.ClientLevel level,
                                       LivingEntity entity, int seed) {
        if (renderingGui || Minecraft.getInstance().screen != null) {
            return 0.0F;
        }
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
        MinecraftForge.EVENT_BUS.addListener(
                (RenderGuiEvent.Pre guiEvent) -> renderingGui = true);
        MinecraftForge.EVENT_BUS.addListener(
                (RenderGuiEvent.Post guiEvent) -> renderingGui = false);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onInteractionKey);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onRenderLevelStage);
        MinecraftForge.EVENT_BUS.addListener(
                (ClientPlayerNetworkEvent.LoggingOut logoutEvent) -> {
                    FROZEN_VISUAL.clear();
                    lastRecoilTick = -1000000L;
                    lastClientLevel = null;
                });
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
                    -0.56 * adsBlend, 0.10 * adsBlend,
                    -0.08 * adsBlend + recoilKick * 0.06F);
        }
    }

    /** Left-click is fire while holding a gun: suppress vanilla swing/mine.
     *  While dual wielding （二刀流， fix13), a left-click on an entity is
     *  routed to the server, which alternates main/off hand; clicks on
     *  blocks (mining) and misses stay vanilla. */
    private static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isAttack()) {
            return;
        }
        if (holdingGunItem(mc)) {
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        }
        if (mc.player != null && DualWield.isDualWielding(mc.player)
                && mc.hitResult instanceof EntityHitResult entityHit) {
            event.setSwingHand(false);
            event.setCanceled(true);
            ModNetwork.CHANNEL.sendToServer(
                    new ModNetwork.DualAttackPacket(entityHit.getEntity().getId()));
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
        checkLevelChange(mc);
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

    private static long lastRecoilTick = -1000000L;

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

    // ------------------------------------------------- rose freeze visual

    /** Draw translucent ice encasing the feet/lower body of every entity
     *  the server marked rose-frozen (incl. self in first person, looking
     *  down). World-space boxes: main block + smaller rotated block on top
     *  + corner spikes, so it reads clearly as "feet frozen in ice". */
    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS
                || FROZEN_VISUAL.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        checkLevelChange(mc);
        if (mc.level == null) {
            FROZEN_VISUAL.clear();
            return;
        }
        long now = mc.level.getGameTime();
        float partial = event.getPartialTick();
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        RenderType type = RenderType.entityTranslucent(ICE_TEXTURE);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(type);
        boolean drew = false;
        Iterator<Map.Entry<Integer, Long>> it = FROZEN_VISUAL.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Long> entry = it.next();
            Entity entity = mc.level.getEntity(entry.getKey());
            if (entry.getValue() < now || entity == null || !entity.isAlive()) {
                it.remove();
                continue;
            }
            Vec3 pos = entity.getPosition(partial);
            double width = entity.getBbWidth() + 0.4;
            double height = Math.max(0.7, Math.min(entity.getBbHeight() * 0.55, 2.4));
            pose.pushPose();
            pose.translate(pos.x - camera.x, pos.y - camera.y, pos.z - camera.z);
            Matrix4f matrix = pose.last().pose();
            Matrix3f normal = pose.last().normal();
            // Main ice block around feet/legs.
            addIceBox(consumer, matrix, normal, width / 2, 0.0, height, 0.0F, 175);
            // Smaller block stacked on top, rotated 45 degrees (jagged).
            addIceBox(consumer, matrix, normal, width * 0.36, height * 0.85,
                    height * 0.55, (float) (Math.PI / 4), 150);
            // Four corner spikes poking up.
            double c = width / 2 - 0.07;
            for (int i = 0; i < 4; i++) {
                double sx = (i % 2 == 0 ? -c : c);
                double sz = (i < 2 ? -c : c);
                pose.pushPose();
                pose.translate(sx, 0.0, sz);
                addIceBox(consumer, pose.last().pose(), pose.last().normal(),
                        0.09, 0.0, height * 1.3, (float) (Math.PI / 4), 190);
                pose.popPose();
            }
            pose.popPose();
            drew = true;
            // Frost sparkle around the ice (throttled by game tick).
            if (now % 6 == 0 && mc.level.random.nextBoolean()) {
                mc.level.addParticle(ParticleTypes.SNOWFLAKE,
                        pos.x + (mc.level.random.nextDouble() - 0.5) * width,
                        pos.y + mc.level.random.nextDouble() * height,
                        pos.z + (mc.level.random.nextDouble() - 0.5) * width,
                        0.0, 0.01, 0.0);
            }
        }
        if (drew) {
            buffers.endBatch(type);
        }
    }

    /** One translucent ice-textured box, centred on (0, baseY, 0) in local
     *  space, half-width {@code half}, optionally rotated around Y. */
    private static void addIceBox(VertexConsumer consumer, Matrix4f matrix,
                                  Matrix3f normal, double half, double baseY,
                                  double height, float rotY, int alpha) {
        double cos = Math.cos(rotY);
        double sin = Math.sin(rotY);
        // 8 corners: bottom ring then top ring.
        double[][] corners = new double[8][3];
        double[][] ring = {{-half, -half}, {half, -half}, {half, half}, {-half, half}};
        for (int i = 0; i < 4; i++) {
            double x = ring[i][0] * cos - ring[i][1] * sin;
            double z = ring[i][0] * sin + ring[i][1] * cos;
            corners[i] = new double[]{x, baseY, z};
            corners[i + 4] = new double[]{x, baseY + height, z};
        }
        int[][] faces = {
            {0, 1, 5, 4}, {1, 2, 6, 5}, {2, 3, 7, 6}, {3, 0, 4, 7}, // sides
            {4, 5, 6, 7}, // top
            {3, 2, 1, 0}  // bottom
        };
        float[][] normals = {
            {0, 0, -1}, {1, 0, 0}, {0, 0, 1}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}
        };
        float[][] uvs = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
        for (int f = 0; f < faces.length; f++) {
            float nx = (float) (normals[f][0] * cos - normals[f][2] * sin);
            float nz = (float) (normals[f][0] * sin + normals[f][2] * cos);
            for (int v = 0; v < 4; v++) {
                double[] c = corners[faces[f][v]];
                consumer.vertex(matrix, (float) c[0], (float) c[1], (float) c[2])
                        .color(185, 225, 255, alpha)
                        .uv(uvs[v][0], uvs[v][1])
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(0xF000F0)
                        .normal(normal, nx, normals[f][1], nz)
                        .endVertex();
            }
        }
    }
}
