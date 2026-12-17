package com.example.saomod.client;

import com.example.saomod.ModBlockEntities;
import com.example.saomod.ModEntities;
import com.example.saomod.ModGunItems;
import com.example.saomod.ModItems;
import com.example.saomod.ModSaopItems;
import com.example.saomod.WeaponCategories;
import com.example.saomod.ability.AbilityManager;
import com.example.saomod.ability.DualWield;
import com.example.saomod.ability.SkillTree;
import com.example.saomod.ability.SwordSkill;
import com.example.saomod.SaoMod;
import com.example.saomod.entity.BossEntity;
import com.example.saomod.equipment.EquipmentData;
import com.example.saomod.ggo.GunSkin;
import com.example.saomod.item.GunItem;
import com.example.saomod.item.GunOptic;
import com.example.saomod.item.HammerItem;
import com.example.saomod.item.MateChopperItem;
import com.example.saomod.item.ReturningThrowingWeaponItem;
import com.example.saomod.item.SilvaryEternityItem;
import com.example.saomod.item.ThrowingWeaponItem;
import com.example.saomod.network.ModNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ScreenEvent;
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
 * <p>Gun controls (fix476): <b>ADS key (default right-click) =
 * ADS</b> in toggle mode (press cycles hip -&gt; min
 * magnification -&gt; max -&gt; hip) or hold mode (press jumps
 * to max, release cancels), chosen in Settings, toggle by
 * default. Every gun is iron sights by default; magnification
 * comes only from the fitted optic (GunOptic, ten kinds).
 * Reload / weapon swap cancel ADS; sprinting cancels it only
 * with an optic fitted. <b>Left-click (hold) = fire</b>
 * (hip-fire allowed, wider circle), <b>R = reload</b> magazine.
 * Recoil kicks the camera up per shot with partial recovery.
 * 3x+ optics get the circular mask + reticle + breath hold
 * (Shift) + sway + scope jump, and the bullet circle is clipped
 * inside the scope view; digital-threat optics highlight
 * visible enemies while ADS (never through walls).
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

    /** fix21: old scope zoom key. fix476: magnification is on
     *  the ADS key now, so this is kept registered (existing
     *  keybinds do not break) but does nothing. */
    public static final KeyMapping SCOPE_ZOOM_KEY = new KeyMapping(
            "key.saomod.scope_zoom",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_Z,
            "key.categories.saomod");

    /** fix22: open ステイシアの窓 (item detail window). */
    public static final KeyMapping STACIA_KEY = new KeyMapping(
            "key.saomod.stacia",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            "key.categories.saomod");

    /** fix40/41: cycle シルヴァリー・エタニティ form (剣/刀/レイピア/杖;
     *  X is primary since fix41, C kept as an alternate). */
    public static final KeyMapping FORM_KEY = new KeyMapping(
            "key.saomod.form_switch",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_C,
            "key.categories.saomod");

    /** fix158: fairy race active ability. */
    public static final KeyMapping RACE_KEY = new KeyMapping(
            "key.saomod.race_ability",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_G,
            "key.categories.saomod");

    /** fix210: normal-skill buff (B = activate, Shift+B = cycle). */
    public static final KeyMapping BUFF_KEY = new KeyMapping(
            "key.saomod.skill_buff",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            "key.categories.saomod");

    /** fix433: switch call with an ally / familiar (H). */
    public static final KeyMapping SWITCH_KEY = new KeyMapping(
            "key.saomod.switch",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_H,
            "key.categories.saomod");

    /** Gun stance cycle (stand -> crouch -> prone -> stand),
     *  gun held only. Default Ctrl; rebindable. Note vanilla
     *  sprint also defaults to Ctrl -- rebind one of them or
     *  sprint with double-tap W. */
    public static final KeyMapping GUN_STANCE_KEY = new KeyMapping(
            "key.saomod.gun_stance",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_LEFT_CONTROL,
            "key.categories.saomod");

    /** Gun sliding trigger while sprinting, gun held only
     *  (dual pistols keep their big jump on sneak instead).
     *  Default Shift; rebindable. Holding it at slide end
     *  chains into a dash, as before. */
    public static final KeyMapping GUN_SLIDE_KEY = new KeyMapping(
            "key.saomod.gun_slide",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_LEFT_SHIFT,
            "key.categories.saomod");

    /** Bullet circle colour: teal between green and cyan.
     *  fix249: the 弾道予測線 alone is red (see renderPredictionLines). */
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
            PREDICTION_LINES.clear();
            incarnationVisible = false;
            lastRecoilTick = -1000000L; // first shot in a new world recoils
            cockStartTick = -1000000L;
            cockSnapPlayed = true;
            cancelReloadAnim();
            // fix476: ADS does not carry across levels.
            adsStage = 0;
            adsStack = null;
            adsActive = false;
            adsBlend = 0.0F;
            adsFovShown = 1.0F;
        }
    }

    // ---- fix151: 心意 (Incarnation) gauge HUD, top-left ----
    // Server syncs every 5 ticks while combat state exists
    // (ModNetwork.IncarnationPacket); gauge < 0 hides it. The display
    // value eases toward the target so 4 updates/s still look smooth.
    private static boolean incarnationVisible;
    private static float incarnationGauge;       // target 0..100
    private static float incarnationGaugeShown;  // smoothed display value
    private static float incarnationCombat;      // 0..1 toward the 2 min
    private static float incarnationIdle;        // 0..1 toward the reset
    private static int incarnationTier;
    private static long incarnationUpdatedMs;

    public static void setIncarnation(float gauge, float combatRatio,
                                      float idleRatio, int tier) {
        if (gauge < 0.0F) {
            incarnationVisible = false;
            incarnationGauge = 0.0F;
            incarnationGaugeShown = 0.0F;
            incarnationTier = 0;
            return;
        }
        if (!incarnationVisible) {
            incarnationGaugeShown = gauge;
        }
        incarnationVisible = true;
        incarnationGauge = gauge;
        incarnationCombat = combatRatio;
        incarnationIdle = idleRatio;
        incarnationTier = tier;
        incarnationUpdatedMs = System.currentTimeMillis();
    }

    /** fix156: target indicator sits below the gauge while it shows. */
    public static boolean isIncarnationHudVisible() {
        return incarnationVisible
                && System.currentTimeMillis() - incarnationUpdatedMs
                        <= 2500L;
    }

    /** fix156: hide the target indicator inside the gun scope. */
    public static boolean isAdsActive() {
        return adsActive;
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

    // ---- fix476: ADS toggle/hold + scope-as-attachment ----
    // Stage: 0 hip, 1 min magnification, 2 max (variable optics
    // only). The client owns the mode setting and stage cycling
    // and reports every change to the server (AdsPacket), which
    // re-validates it. The vanilla use-item state is re-asserted
    // each tick while ADS so the pose (GunAdsPose /
    // GunThirdPersonScale / Arc Strike) follows in toggle mode
    // after the key is released.
    private static int adsStage;
    private static ItemStack adsStack;
    private static int adsStartTick;
    private static boolean adsHoldMode; // false = toggle (default)
    private static boolean adsConfigLoaded;
    private static boolean adsKeyWasDown;
    private static float adsFovShown = 1.0F;

    private static java.io.File adsConfigFile() {
        return new java.io.File(Minecraft.getInstance().gameDirectory,
                "config/saomod-client.properties");
    }

    private static void loadAdsConfig() {
        if (adsConfigLoaded) {
            return;
        }
        adsConfigLoaded = true;
        try {
            java.io.File file = adsConfigFile();
            if (file.isFile()) {
                java.util.Properties props = new java.util.Properties();
                try (java.io.FileInputStream in =
                        new java.io.FileInputStream(file)) {
                    props.load(in);
                }
                adsHoldMode = "hold".equals(
                        props.getProperty("ads_mode", "toggle"));
            }
        } catch (java.io.IOException ignored) {
            // Default toggle; a broken config never blocks play.
        }
    }

    /** Settings row label (SaoMenuScreen). */
    public static String adsModeLabel() {
        loadAdsConfig();
        return adsHoldMode ? "長押し" : "切り替え";
    }

    /** Settings row action: flip toggle/hold and persist it. */
    public static String toggleAdsMode() {
        loadAdsConfig();
        adsHoldMode = !adsHoldMode;
        try {
            java.io.File file = adsConfigFile();
            file.getParentFile().mkdirs();
            java.util.Properties props = new java.util.Properties();
            props.setProperty("ads_mode",
                    adsHoldMode ? "hold" : "toggle");
            try (java.io.FileOutputStream out =
                    new java.io.FileOutputStream(file)) {
                props.store(out, "SAO MOD client settings");
            }
        } catch (java.io.IOException ignored) {
            // Setting still applies for this session.
        }
        return adsModeLabel();
    }

    /** Current magnification (1 = iron sights / 1x optic). */
    private static int currentMagnification(Minecraft mc) {
        GunItem gun = heldGun(mc);
        if (gun == null || adsStage <= 0) {
            return 1;
        }
        GunOptic optic = EquipmentData.optic(
                mc.player.getMainHandItem());
        return optic == null ? 1 : optic.magnification(adsStage);
    }

    private static void setAdsStage(Minecraft mc, int stage) {
        GunItem gun = heldGun(mc);
        ItemStack stack = mc.player == null ? ItemStack.EMPTY
                : mc.player.getMainHandItem();
        GunOptic optic = EquipmentData.optic(stack);
        if (stage > 0 && (gun == null
                || GunItem.isDualPistols(mc.player)
                || (optic != null && mc.player.isSprinting()))) {
            stage = 0; // scoped sprint never enters ADS
        }
        if (stage > 0 && (optic == null || !optic.variable())) {
            stage = 1;
        }
        stage = Math.max(0, Math.min(2, stage));
        if (stage == adsStage && (stage == 0 || adsStack == stack)) {
            return;
        }
        if (stage > 0 && adsStage == 0) {
            adsStartTick = mc.player.tickCount;
        }
        adsStage = stage;
        adsStack = stage > 0 ? stack : null;
        adsActive = stage > 0;
        if (stage > 0) {
            if (!mc.player.isUsingItem()
                    || mc.player.getUseItem() != stack) {
                mc.player.startUsingItem(InteractionHand.MAIN_HAND);
            }
        } else if (mc.player != null && mc.player.isUsingItem()
                && mc.player.getUseItem().getItem()
                        instanceof GunItem) {
            mc.player.stopUsingItem();
        }
        if (mc.getConnection() != null) {
            ModNetwork.CHANNEL.sendToServer(
                    new ModNetwork.AdsPacket(stage));
        }
    }

    private static void cancelAds(Minecraft mc) {
        if (adsStage > 0) {
            setAdsStage(mc, 0);
        } else {
            adsActive = false;
            adsStack = null;
        }
    }
    private static float recoilKick; // decaying hand/camera kick 0..~2
    private static float recoilRecover; // pitch degrees left to recover

    // ---- fix384: 二丁拳銃 recoil (dual pistols) ----
    // Shots alternate hands every 3 ticks (fix329), but the only
    // first-person motion was the fix256 cocking cycle on the main
    // gun: pull back toward the shooter, dip and cant, restarting
    // every shot, while the offhand pistol sat dead still. That
    // read as punching, not shooting. Dual pistols now skip the
    // cocking cycle and each pistol gets its own recoil kick on
    // its own shot: muzzle flips up, the whole gun jumps up and
    // back a little, then settles -- alternating left/right like
    // the shots themselves. Client-only visual, no protocol change.
    private static float dualMainKick; // main pistol recoil 0..~1.4
    private static float dualOffKick; // offhand pistol recoil 0..~1.4
    private static boolean dualNextMain = true; // next shot's hand
    private static long lastDualShotTick = -1000000L;

    // ---- fix256: コッキングモーション (cocking motion per shot) ----
    // Every actual shot (same gate as recoil: one per shot interval,
    // no dry fire) cycles the action once: the gun pulls back toward
    // the shooter, cants and dips, the support hand slides back to
    // the receiver and returns, with a mechanical click-clack. Bolt
    // guns (sniper / anti-materiel) and the shotgun pump get a long,
    // large cycle; full-auto classes get a short, small one so a
    // held trigger reads as the action cycling instead of jitter.
    // Client-only visual: no protocol change, other players do not
    // see your cocking motion (third person shows it for yourself).
    private static long cockStartTick = -1000000L;
    private static float cockDurationTicks = 6.0F;
    private static float cockAmplitude = 1.0F;
    private static float cockPitch = 1.2F;
    private static boolean cockSnapPlayed = true;

    /** Cocking pull 0..amplitude at the current render moment:
     *  pull back (0-35%), hold (35-55%), snap forward (55-100%). */
    private static float cockPull(Minecraft mc, float partialTick) {
        if (mc.level == null) {
            return 0.0F;
        }
        float p = (mc.level.getGameTime() - cockStartTick + partialTick)
                / cockDurationTicks;
        if (p < 0.0F || p >= 1.0F) {
            return 0.0F;
        }
        float pull;
        if (p < 0.35F) {
            pull = smoothStep(p / 0.35F);
        } else if (p < 0.55F) {
            pull = 1.0F;
        } else {
            pull = 1.0F - smoothStep((p - 0.55F) / 0.45F);
        }
        return pull * cockAmplitude;
    }

    private static float smoothStep(float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        return t * t * (3.0F - 2.0F * t);
    }

    /** Third-person (F5) cocking amount for the local player; the
     *  arm-pose transformer has no partial tick, so tick resolution. */
    public static float cockPullThirdPerson() {
        return cockPull(Minecraft.getInstance(), 0.0F);
    }

    // ---- fix306: リロードモーション by action type ----
    // R starts a reload motion matched to the gun's action
    // (GunItem.ActionType), running for exactly the reload
    // duration (rifles 2 s / pistols 0.5 s base, fix306):
    //   BOLT      cant the gun, support hand lifts/pulls the bolt,
    //             dips to the magazine, pushes/locks the bolt
    //   LEVER     cant the other way, grip hand swings the lever
    //             down in an arc (muzzle dips), load, snap shut
    //   PUMP      support hand slides the forend back/forward in
    //             three strokes, dipping to the loading port
    //   SEMI_AUTO cant, support hand drops (magazine out) and
    //             rises (magazine in), then racks the charging
    //             handle / slide at the end
    // Client-only visual like cocking: no protocol change, other
    // players do not see it (third person shows it for yourself).
    // Started only when the server reload will actually begin
    // (magazine not full, ammo or creative), cancelled by
    // switching weapons or opening a screen.
    private static long reloadStartTick = -1000000L;
    private static float reloadDurationTicks = 40.0F;
    private static GunItem.ActionType reloadAction;
    private static net.minecraft.world.item.ItemStack reloadStack;
    private static int reloadSoundStage;

    /** Pose channels for one reload frame. Translations are in
     *  blocks (x toward the gun side, +z toward the shooter),
     *  rotations in degrees; support/grip offsets add onto the
     *  fix99 arm placement in drawGunArms. */
    private record ReloadPose(float gunX, float gunY, float gunZ,
                              float roll, float pitch, float yaw,
                              float supX, float supY, float supZ,
                              float supRot,
                              float gripX, float gripY, float gripZ,
                              float gripRot) {
        static final ReloadPose ZERO = new ReloadPose(
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /** Smooth 0->1 ramp between a and b (progress p). */
    private static float seg(float p, float a, float b) {
        return smoothStep((p - a) / (b - a));
    }

    /** 0 -> 1 -> 0 pulse: rises a..b, falls c..d. */
    private static float pulse(float p, float a, float b,
                               float c, float d) {
        return seg(p, a, b) * (1.0F - seg(p, c, d));
    }

    /** Reload progress 0..1, or -1 when not reloading. */
    private static float reloadProgress(Minecraft mc, float partialTick) {
        if (reloadAction == null || mc.level == null) {
            return -1.0F;
        }
        float p = (mc.level.getGameTime() - reloadStartTick
                + partialTick) / reloadDurationTicks;
        return p < 0.0F || p >= 1.0F ? -1.0F : p;
    }

    /** True while the local reload motion is running (F5 pose). */
    public static boolean isReloadingLocal() {
        return reloadProgress(Minecraft.getInstance(), 0.0F) >= 0.0F;
    }

    /** 0..1 "off the scope" amount while reloading, so the scope
     *  mask/FOV relax and the gun stays visible like cocking. */
    private static float reloadScopeAmount() {
        float p = reloadProgress(Minecraft.getInstance(), 0.0F);
        return p < 0.0F ? 0.0F : pulse(p, 0.0F, 0.08F, 0.92F, 1.0F);
    }

    /** Third-person channels: support-arm pull, grip-arm drop and
     *  gun cant, normalised roughly 0..1 (GunAdsPose). */
    public static float[] reloadThirdPerson() {
        Minecraft mc = Minecraft.getInstance();
        float p = reloadProgress(mc, 0.0F);
        if (p < 0.0F) {
            return new float[]{0.0F, 0.0F, 0.0F};
        }
        ReloadPose pose = reloadPose(reloadAction, p,
                mc.player != null && mc.player.getMainHandItem()
                        .getItem() instanceof GunItem gun
                        && gun.gunClass()
                                == GunItem.GunClass.HANDGUN);
        return new float[]{
                Math.max(0.0F, pose.supZ()) / 0.30F,
                Math.max(0.0F, -pose.gripY()) / 0.28F,
                pose.roll() / 28.0F};
    }

    /** The four action motions. {@code handgun} scales the
     *  semi-auto motion up so the 0.5 s pistol reload still
     *  reads (magazine out/in + slide rack, compressed). */
    private static ReloadPose reloadPose(GunItem.ActionType action,
                                         float p, boolean handgun) {
        float env = pulse(p, 0.0F, 0.10F, 0.90F, 1.0F);
        return switch (action) {
            case BOLT -> {
                // Bolt open (pull back), magazine dip, bolt shut.
                float pull = pulse(p, 0.10F, 0.30F, 0.70F, 0.88F);
                float dip = pulse(p, 0.38F, 0.50F, 0.60F, 0.72F);
                yield new ReloadPose(
                        0.05F * env, -0.07F * env, 0.10F * pull,
                        28.0F * env, -7.0F * env, -8.0F * env,
                        0.12F * pull, 0.10F * pull - 0.24F * dip,
                        0.30F * pull, 30.0F * pull,
                        0.0F, -0.03F * env, 0.04F * env, 0.0F);
            }
            case LEVER -> {
                // Lever swung down (grip hand arcs down/back,
                // muzzle dips), load, snap shut with overshoot.
                float open = pulse(p, 0.08F, 0.28F, 0.68F, 0.86F);
                float dip = pulse(p, 0.36F, 0.48F, 0.58F, 0.70F);
                float snap = pulse(p, 0.86F, 0.92F, 0.96F, 1.0F);
                yield new ReloadPose(
                        0.04F * env, -0.05F * env, 0.06F * open,
                        -22.0F * env, 16.0F * open - 8.0F * snap,
                        6.0F * env,
                        -0.04F * env, -0.20F * dip, 0.08F * env,
                        12.0F * dip,
                        0.06F * open, -0.28F * open, 0.18F * open,
                        -52.0F * open);
            }
            case PUMP -> {
                // Three forend strokes with loading-port dips
                // between them.
                float stroke = Math.max(
                        pulse(p, 0.14F, 0.26F, 0.34F, 0.44F),
                        Math.max(pulse(p, 0.42F, 0.54F, 0.62F, 0.72F),
                                pulse(p, 0.70F, 0.82F, 0.88F, 0.97F)));
                float dip = Math.max(
                        pulse(p, 0.30F, 0.40F, 0.46F, 0.54F),
                        pulse(p, 0.58F, 0.68F, 0.74F, 0.82F));
                yield new ReloadPose(
                        0.03F * env, -0.05F * env, 0.05F * stroke,
                        12.0F * env, -5.0F * env, -5.0F * env,
                        0.05F * stroke, -0.18F * dip, 0.28F * stroke,
                        20.0F * stroke,
                        0.0F, -0.02F * env, 0.03F * env, 0.0F);
            }
            case SEMI_AUTO, FULL_AUTO -> {
                // Magazine out (hand drops), magazine in (hand
                // rises), charging-handle / slide rack to finish.
                float mag = pulse(p, 0.10F, 0.28F, 0.44F, 0.62F);
                float rack = pulse(p, 0.70F, 0.82F, 0.88F, 0.98F);
                float amp = handgun ? 1.25F : 1.0F;
                yield new ReloadPose(
                        0.04F * env, -0.06F * env,
                        0.14F * rack * amp,
                        -20.0F * env * amp, 8.0F * env, 7.0F * env,
                        0.10F * rack, -0.34F * mag * amp
                                + 0.08F * rack,
                        0.10F * mag + 0.30F * rack * amp,
                        26.0F * rack,
                        0.0F, -0.03F * env, 0.04F * env, 0.0F);
            }
        };
    }

    /** fix306: start the reload motion if the server reload will
     *  actually begin (same gates as GunItem.tryReload). */
    private static void startReloadAnim(Minecraft mc, GunItem gun) {
        if (mc.player == null || mc.level == null
                || gun.gunClass() == GunItem.GunClass.LIGHTBLADE
                || isReloadingLocal()) {
            return;
        }
        net.minecraft.world.item.ItemStack stack =
                mc.player.getMainHandItem();
        if (GunItem.magazineOf(stack) >= gun.magazineSize(stack)
                || (!mc.player.isCreative() && !gun.hasAmmo(mc.player))) {
            return; // full / no ammo: server refuses, no motion
        }
        reloadStartTick = mc.level.getGameTime();
        reloadDurationTicks = Math.max(1.0F, gun.reloadTicks(stack));
        reloadAction = gun.actionType();
        reloadStack = stack;
        reloadSoundStage = 0;
    }

    private static void cancelReloadAnim() {
        reloadAction = null;
        reloadStack = null;
        reloadStartTick = -1000000L;
    }

    /** Phase thresholds (progress, pitch) for the mechanical
     *  clicks of each action; played from the client tick. */
    private static float[][] reloadSoundCues(GunItem.ActionType action) {
        return switch (action) {
            case BOLT -> new float[][]{
                    {0.12F, 1.0F}, {0.32F, 0.85F},
                    {0.72F, 1.05F}, {0.90F, 1.25F}};
            case LEVER -> new float[][]{
                    {0.10F, 0.95F}, {0.30F, 0.8F},
                    {0.70F, 1.0F}, {0.88F, 1.3F}};
            case PUMP -> new float[][]{
                    {0.16F, 0.9F}, {0.36F, 1.15F}, {0.44F, 0.9F},
                    {0.64F, 1.15F}, {0.72F, 0.9F}, {0.90F, 1.2F}};
            case SEMI_AUTO, FULL_AUTO -> new float[][]{
                    {0.14F, 1.1F}, {0.56F, 1.35F},
                    {0.74F, 1.0F}, {0.92F, 1.3F}};
        };
    }

    /** Client-tick upkeep: cancel on weapon switch, play the
     *  phase clicks, clear when the motion ends. */
    private static void tickReloadAnim(Minecraft mc) {
        if (reloadAction == null || mc.player == null) {
            return;
        }
        if (mc.player.getMainHandItem() != reloadStack) {
            cancelReloadAnim(); // switched/dropped: server cancels too
            return;
        }
        float p = reloadProgress(mc, 0.0F);
        if (p < 0.0F) {
            cancelReloadAnim();
            return;
        }
        float[][] cues = reloadSoundCues(reloadAction);
        while (reloadSoundStage < cues.length
                && p >= cues[reloadSoundStage][0]) {
            mc.player.playSound(SoundEvents.CROSSBOW_LOADING_MIDDLE,
                    0.55F, cues[reloadSoundStage][1]);
            reloadSoundStage++;
        }
    }

    // ---- fix21 scope state (all client-side; only breathHeld is
    // reported to the server, inside FirePacket, for spread).
    // fix476: magnification stage lives in adsStage above. ----
    private static boolean breathHeldNow;
    private static float breathStamina = 100.0F; // placeholder: ~5 s hold
    private static boolean breathExhausted;
    private static double swayPhase;
    private static float swayPitchApplied; // sway offset currently on camera
    private static float swayYawApplied;
    private static float scopeKickX; // scope jump on shot (overlay px)
    private static float scopeKickY;

    // ---- fix231: 弾道予測線 drawn as a real line on firing ----
    // The fix204 server dust particles read as a row of bubbles
    // (泡みたい) and never looked like a line, so the shooter client
    // now captures the shot direction at fire time and renders a
    // thin red ribbon for ~1 s, fading out (fix249; was teal).
    // Client-only: no
    // protocol change, other players do not see your line.
    private record PredictionLine(Vec3 start, Vec3 end, long bornTick) {}

    private static final List<PredictionLine> PREDICTION_LINES =
            new ArrayList<>();
    private static final long PREDICTION_LINE_LIFE_TICKS = 20L;
    private static final ResourceLocation WHITE_TEXTURE =
            new ResourceLocation("minecraft", "textures/block/white_concrete.png");

    /** Capture one shot's prediction line. Gated exactly like the
     *  recoil kick (one per shot interval, no dry fire), and called
     *  before applyRecoil so the direction is the pre-kick aim the
     *  server shot uses (look + bullet-circle drift). */
    private static void capturePredictionLine(Minecraft mc) {
        GunItem gun = heldGun(mc);
        if (gun == null || mc.level == null || mc.player == null) {
            return;
        }
        // fix488: shotguns draw the server-sent pellet lines
        // (onShotgunPelletLines), not this centre line.
        if (gun.isShotgun()) {
            return;
        }
        long now = mc.level.getGameTime();
        boolean solus = GunItem.isSolus(mc.player.getMainHandItem());
        // fix384: dual pistols fire every 3 ticks alternating
        // hands, so the line cadence and the loaded check follow
        // both pistols, not the single-pistol interval.
        boolean dualPistols = GunItem.isDualPistols(mc.player);
        int interval = solus ? 2 : dualPistols
                ? GunItem.DUAL_PISTOL_INTERVAL_TICKS
                : gun.intervalTicks();
        if (now - lastRecoilTick < interval) {
            return;
        }
        int loaded = GunItem.magazineOf(mc.player.getMainHandItem())
                + (dualPistols
                        ? GunItem.magazineOf(mc.player.getOffhandItem())
                        : 0);
        if (!solus && loaded <= 0 && !mc.player.isCreative()) {
            return; // dry fire: no line
        }
        Vec3 eye = mc.player.getEyePosition();
        Vec3 dir = gun.aimDirection(mc.player, adsActive, breathHeldNow);
        double length = Math.min(
                gun.range(mc.player.getMainHandItem()), 64.0);
        HitResult hit = mc.level.clip(new ClipContext(eye,
                eye.add(dir.scale(length)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, mc.player));
        if (hit.getType() != HitResult.Type.MISS) {
            length = Math.max(2.0, eye.distanceTo(hit.getLocation()));
        }
        Vec3 end = eye.add(dir.scale(length));
        PREDICTION_LINES.add(new PredictionLine(
                predictionLineStart(mc), end, now));
        trimPredictionLines();
    }

    /** fix488: line start near the muzzle (right / below / ahead
     *  of the eye) instead of at the eye, so the line is visible
     *  converging toward the bullet circle in first person
     *  instead of collapsing to a dot on the crosshair. */
    private static Vec3 predictionLineStart(Minecraft mc) {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 look = mc.player.getLookAngle();
        Vec3 right = look.cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() < 1.0E-6) {
            right = new Vec3(1, 0, 0);
        } else {
            right = right.normalize();
        }
        return eye.add(right.scale(0.22))
                .add(0, -0.18, 0).add(look.scale(0.6));
    }

    /** fix488: cap raised 6 -> 36 so a shotgun blast's six lines
     *  survive several shots instead of erasing each other. */
    private static void trimPredictionLines() {
        while (PREDICTION_LINES.size() > 36) {
            PREDICTION_LINES.remove(0);
        }
    }

    /** fix488: server-sent shotgun pellet end points (shooter
     *  only). One red line per pellet actually fired -- six for
     *  a full blast, fewer from a partly loaded magazine --
     *  ending exactly where each pellet stopped. */
    public static void onShotgunPelletLines(List<Vec3> ends) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || ends.isEmpty()) {
            return;
        }
        long now = mc.level.getGameTime();
        Vec3 start = predictionLineStart(mc);
        for (Vec3 end : ends) {
            PREDICTION_LINES.add(new PredictionLine(start, end, now));
        }
        trimPredictionLines();
    }

    /** Render the captured prediction lines as thin red ribbons
     *  (camera-facing quads, both windings) fading over ~1 s. */
    private static void renderPredictionLines(RenderLevelStageEvent event,
                                              Minecraft mc) {
        if (PREDICTION_LINES.isEmpty() || mc.level == null) {
            return;
        }
        long now = mc.level.getGameTime();
        float partial = event.getPartialTick();
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        RenderType type = RenderType.entityTranslucent(WHITE_TEXTURE);
        MultiBufferSource.BufferSource buffers =
                mc.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(type);
        boolean drew = false;
        Iterator<PredictionLine> it = PREDICTION_LINES.iterator();
        while (it.hasNext()) {
            PredictionLine line = it.next();
            double age = (now - line.bornTick()) + partial;
            if (age > PREDICTION_LINE_LIFE_TICKS) {
                it.remove();
                continue;
            }
            float fade = (float) Math.max(0.0,
                    1.0 - age / PREDICTION_LINE_LIFE_TICKS);
            int alpha = Math.round(215.0F * fade);
            if (alpha <= 4) {
                continue;
            }
            Vec3 a = line.start().subtract(camera);
            Vec3 b = line.end().subtract(camera);
            Vec3 dir = b.subtract(a);
            if (dir.lengthSqr() < 1.0E-6) {
                continue;
            }
            dir = dir.normalize();
            // Ribbon side: perpendicular to the line and facing the
            // camera, so the line keeps a constant screen presence.
            Vec3 side = dir.cross(a.normalize());
            if (side.lengthSqr() < 1.0E-6) {
                side = dir.cross(new Vec3(0, 1, 0));
            }
            side = side.normalize();
            Vec3 aSide = side.scale(0.014);
            Vec3 bSide = side.scale(0.030);
            Matrix4f matrix = pose.last().pose();
            Matrix3f normal = pose.last().normal();
            // fix249: red prediction line (bullet circle stays teal).
            Vec3[] quad = {
                a.subtract(aSide), a.add(aSide),
                b.add(bSide), b.subtract(bSide)};
            for (int flip = 0; flip < 2; flip++) {
                for (int v = 0; v < 4; v++) {
                    Vec3 c = quad[flip == 0 ? v : 3 - v];
                    consumer.vertex(matrix, (float) c.x, (float) c.y,
                                    (float) c.z)
                            .color(255, 48, 48, alpha)
                            .uv(0.0F, 0.0F)
                            .overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(0xF000F0)
                            .normal(normal, 0.0F, 1.0F, 0.0F)
                            .endVertex();
                }
            }
            drew = true;
        }
        if (drew) {
            buffers.endBatch(type);
        }
    }

    /** fix355: tint the flat gun icon toward its skin colour
     *  (tintindex 0 = generated layer0). The held 3D model
     *  faces carry no tintindex, so the skin atlas shows
     *  untinted there. */
    @SubscribeEvent
    public static void onRegisterItemColors(
            RegisterColorHandlersEvent.Item event) {
        net.minecraft.client.color.item.ItemColor color =
                (stack, tintIndex) -> tintIndex == 0
                        ? GunSkin.of(stack).iconTint : 0xFFFFFF;
        for (RegistryObject<Item> gun : ModGunItems.ALL_GUNS) {
            event.register(color, gun.get());
        }
        event.register(color, ModItems.HECATE_II.get());
    }

    @SubscribeEvent
    public static void onRegisterAdditionalModels(
            ModelEvent.RegisterAdditional event) {
        // fix23: thrown 雙翼刃 renders this model directly.
        event.register(new ModelResourceLocation(SaoMod.MOD_ID,
                "twin_wing_blade_held", "inventory"));
        // fix296: the customize screen renders each gun's 3D held
        // model (<item>_3d) directly. Override models are baked
        // but are NOT in the ModelManager map under their own
        // ModelResourceLocation unless registered here, so
        // getModel() returned the missing model and the screen
        // fell back to the flat diagonal icon (user screenshot
        // image-c5fd77da). Register every gun's _3d model (the
        // two lightblades have none) plus ヘカートⅡ.
        for (RegistryObject<Item> gun : ModGunItems.ALL_GUNS) {
            String path = gun.getId().getPath();
            if (path.equals("muramasa_f9_pink")
                    || path.equals("nosada_n2")) {
                continue;
            }
            event.register(new ModelResourceLocation(SaoMod.MOD_ID,
                    path + "_3d", "inventory"));
            // fix355: skin variants, fetched directly by the
            // customize screen preview.
            for (GunSkin skin : GunSkin.values()) {
                if (skin != GunSkin.DEFAULT) {
                    event.register(new ModelResourceLocation(
                            SaoMod.MOD_ID,
                            path + "_3d" + skin.modelSuffix(),
                            "inventory"));
                }
            }
        }
        // fix476: iron-sight variants of the eleven guns whose
        // _3d model has a baked-in scope (scope_* elements).
        // With no optic fitted the held model swaps to these
        // (saomod:iron_sight predicate); the customize screen
        // fetches them directly too. Hécate II is excluded: its
        // optic is fixed, so it always shows the scope.
        for (String id : new String[] {
                "g3a3zf", "lee_enfield_no4_mk1t", "m107a1",
                "m14_ebr", "m24", "m40a3", "msg90", "ptrd1941",
                "r93_tactical2", "savage_110ba", "vss"}) {
            event.register(new ModelResourceLocation(SaoMod.MOD_ID,
                    id + "_3d_iron", "inventory"));
            for (GunSkin skin : GunSkin.values()) {
                if (skin != GunSkin.DEFAULT) {
                    event.register(new ModelResourceLocation(
                            SaoMod.MOD_ID,
                            id + "_3d_iron" + skin.modelSuffix(),
                            "inventory"));
                }
            }
        }
        event.register(new ModelResourceLocation(SaoMod.MOD_ID,
                "hecate_ii_3d", "inventory"));
        for (GunSkin skin : GunSkin.values()) {
            if (skin != GunSkin.DEFAULT) {
                event.register(new ModelResourceLocation(
                        SaoMod.MOD_ID,
                        "hecate_ii_3d" + skin.modelSuffix(),
                        "inventory"));
            }
        }
        // fix299: the extending ヴァリアブル・シックル blade head is
        // rendered directly by ThrownWeaponRenderer.
        event.register(new ModelResourceLocation(SaoMod.MOD_ID,
                "variable_sickle_blade", "inventory"));
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            // fix22: ステイシアの窓 screen (code-drawn SAO menu style).
            net.minecraft.client.gui.screens.MenuScreens.register(
                    com.example.saomod.ModMenus.STACIA.get(),
                    StaciaScreen::new);
            // fix131: リズベットの金床専用UI screen.
            net.minecraft.client.gui.screens.MenuScreens.register(
                    com.example.saomod.ModMenus.LISBETH_ANVIL.get(),
                    LisbethAnvilScreen::new);
            // fix133: リズベットの炉専用UI screen.
            net.minecraft.client.gui.screens.MenuScreens.register(
                    com.example.saomod.ModMenus.LISBETH_FURNACE.get(),
                    LisbethFurnaceScreen::new);
            // fix171: 総督府装備強化施設 screen.
            net.minecraft.client.gui.screens.MenuScreens.register(
                    com.example.saomod.ModMenus.GGO_WORKBENCH.get(),
                    GgoWorkbenchScreen::new);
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
            // fix355: gun skin (NBT ordinal) -- base-model
            // overrides combine held+skin to swap the held 3D
            // model for its skin variant; the flat icon stays
            // and is tinted by the colour handler below.
            ResourceLocation skin =
                    new ResourceLocation(SaoMod.MOD_ID, "skin");
            for (RegistryObject<Item> gun : ModGunItems.ALL_GUNS) {
                ItemProperties.register(gun.get(), skin,
                        (stack, level, entity, seed) ->
                                GunSkin.of(stack).ordinal());
            }
            ItemProperties.register(ModItems.HECATE_II.get(), skin,
                    (stack, level, entity, seed) ->
                            GunSkin.of(stack).ordinal());
            // fix476: saomod:iron_sight = 1 while no optic is
            // fitted (the default). The eleven baked-scope guns
            // use it to swap to their _3d_iron held model.
            ResourceLocation ironSight = new ResourceLocation(
                    SaoMod.MOD_ID, "iron_sight");
            for (RegistryObject<Item> gun : ModGunItems.ALL_GUNS) {
                ItemProperties.register(gun.get(), ironSight,
                        (stack, level, entity, seed) ->
                                EquipmentData.optic(stack) == null
                                        ? 1.0F : 0.0F);
            }
            ItemProperties.register(ModItems.HECATE_II.get(),
                    ironSight,
                    (stack, level, entity, seed) ->
                            EquipmentData.optic(stack) == null
                                    ? 1.0F : 0.0F);
            // fix18: concept/base swords held in ModItems.
            for (RegistryObject<Item> sword : java.util.List.of(
                    ModItems.NIGHT_SKY_SWORD, ModItems.BLUE_ROSE_SWORD,
                    ModItems.RED_ROSE_SWORD, ModItems.FRAGRANT_OLIVE_SWORD,
                    ModItems.TIME_PIERCING_SWORD,
                    ModItems.HEAVEN_PIERCING_SWORD, ModItems.BLACK_LILY_SWORD,
                    ModItems.RADIANT_LIGHT, ModItems.VERDURAS_ANIMA,
                    ModItems.SILVARY_ETERNITY, ModItems.LAMBENT_LIGHT,
                    ModItems.SWEEP_SABER, ModItems.TWIN_WING_BLADE,
                    // fix31: frost scale whip held = 2048 full-view art
                    ModItems.FROST_SCALE_WHIP)) {
                ItemProperties.register(sword.get(), held,
                        ClientSetup::heldPredicate);
            }
            // fix90: liberator shield held = 1024 full-view art.
            // fix102: minecraft:blocking predicate like the vanilla
            // shield (vanilla registers it only for minecraft:shield),
            // so holding right-click swaps to the raised blocking model.
            ItemProperties.register(ModSaopItems.LIBERATOR_SHIELD.get(), held,
                    ClientSetup::heldPredicate);
            // fix413: 別世界の勇者の盾も held=1024 全景アート。
            ItemProperties.register(
                    ModSaopItems.OTHERWORLD_HERO_SHIELD.get(), held,
                    ClientSetup::heldPredicate);
            // fix395: the conventional (vanilla) shield uses the same
            // Liberator design (assets/minecraft shield model override);
            // register saomod:held for it too. minecraft:blocking is
            // already registered by vanilla for Items.SHIELD.
            ItemProperties.register(Items.SHIELD, held,
                    ClientSetup::heldPredicate);
            // fix134: variable sickle held = 1024 full-view art
            // (SCYTHE category is not in heldCats, register explicitly).
            ItemProperties.register(ModSaopItems.VARIABLE_SICKLE.get(), held,
                    ClientSetup::heldPredicate);
            // fix486: ユニーク槍4種 (カテゴリLANCEは heldCats 外)
            // の held モデル切替。デスガンのレイピアは RAPIER で
            // 下の heldCats 走査に入る。
            for (RegistryObject<Item> spear : java.util.List.of(
                    ModSaopItems.GAE_BOLG,
                    ModSaopItems.SPEAR_THE_GUNGNIR,
                    ModSaopItems.GAE_JARG, ModSaopItems.GAE_BOW)) {
                ItemProperties.register(spear.get(), held,
                        ClientSetup::heldPredicate);
            }
            // fix299: while the blade is extended toward the enemy
            // (blade_out NBT flag, set server-side), the held model
            // swaps to the handle/shaft only.
            ItemProperties.register(ModSaopItems.VARIABLE_SICKLE.get(),
                    new ResourceLocation(SaoMod.MOD_ID, "blade_out"),
                    (stack, level, entity, seed) ->
                            ThrowingWeaponItem.bladeOut(stack, level)
                                    ? 1.0F : 0.0F);
            // fix300: while only the 霜鱗鞭 lash is extended toward the
            // enemy (whip_out NBT flag, set server-side), the held
            // model swaps to the handle only.
            ItemProperties.register(ModItems.FROST_SCALE_WHIP.get(),
                    new ResourceLocation(SaoMod.MOD_ID, "whip_out"),
                    (stack, level, entity, seed) -> stack.hasTag()
                            && stack.getTag().getBoolean(
                                    com.example.saomod.ability.AbilityManager.WHIP_OUT_TAG)
                            && (level == null || !stack.getTag().contains(
                                    com.example.saomod.ability.AbilityManager.WHIP_OUT_EXPIRY_TAG)
                                    || stack.getTag().getLong(
                                            com.example.saomod.ability.AbilityManager.WHIP_OUT_EXPIRY_TAG)
                                            > level.getGameTime())
                            ? 1.0F : 0.0F);
            // fix410: 素材丸盾6種も minecraft:blocking で構えモデルへ。
            // fix450: 丸盾も held で正面(敵側)/裏面(自分側)分離モデルへ
            // (アイコンは現行のまま、heldPredicateがGUIでは0を返す)。
            for (RegistryObject<Item> weapon : ModSaopItems.ALL) {
                if (weapon.getId().getPath().endsWith("_round_shield")) {
                    ItemProperties.register(weapon.get(), held,
                            ClientSetup::heldPredicate);
                    ItemProperties.register(weapon.get(),
                            new ResourceLocation("blocking"),
                            (stack, level, entity, seed) -> entity != null
                                    && entity.isUsingItem()
                                    && entity.getUseItem() == stack
                                    ? 1.0F : 0.0F);
                }
            }
            ItemProperties.register(ModSaopItems.LIBERATOR_SHIELD.get(),
                    new ResourceLocation("blocking"),
                    (stack, level, entity, seed) -> entity != null
                            && entity.isUsingItem()
                            && entity.getUseItem() == stack ? 1.0F : 0.0F);
            // fix413: 別世界の勇者の盾も blocking で構えモデルへ。
            ItemProperties.register(
                    ModSaopItems.OTHERWORLD_HERO_SHIELD.get(),
                    new ResourceLocation("blocking"),
                    (stack, level, entity, seed) -> entity != null
                            && entity.isUsingItem()
                            && entity.getUseItem() == stack ? 1.0F : 0.0F);
            // fix40/41: silvary eternity form (0=剣 1=刀 2=レイピア 3=杖, NBT).
            // Base-model overrides combine held+form; icon unchanged.
            ItemProperties.register(ModItems.SILVARY_ETERNITY.get(),
                    new ResourceLocation(SaoMod.MOD_ID, "form"),
                    (stack, level, entity, seed) ->
                            SilvaryEternityItem.formOf(stack).ordinal());
            // fix115: メイトチョッパー growth stage (0-7, NBT) --
            // held blade model grows with attack power.
            ItemProperties.register(ModSaopItems.MATE_CHOPPER.get(),
                    new ResourceLocation(SaoMod.MOD_ID, "growth"),
                    (stack, level, entity, seed) ->
                            MateChopperItem.growthOf(stack));
            // fix130: katana x8 display switch. Base icon = sheathed
            // (handle + tsuba + straight saya). saomod:selected=1 while
            // the stack is the local player's main/off hand (i.e. the
            // hotbar-selected slot) swaps the slot icon to the crossed
            // katana x saya art; the held override is listed after it in
            // the model, so in-world hands still show the held blade
            // (HUD forces held=0, hence the hotbar shows the cross).
            // Inventory/ground/frame stacks are not the hand stack, so
            // they stay sheathed. Identity compare against the local
            // player because GUI slots render with a null entity.
            ResourceLocation selected =
                    new ResourceLocation(SaoMod.MOD_ID, "selected");
            for (RegistryObject<Item> katana : java.util.List.of(
                    ModSaopItems.KATANA, ModSaopItems.DOJIGIRI_YASUTSUNA,
                    ModSaopItems.ONIMARU_KUNITSUNA,
                    ModSaopItems.MIKAZUKI_MUNECHIKA,
                    ModSaopItems.ODENTA_MITSUYO,
                    ModSaopItems.JUZUMARU_TSUNETSUGU,
                    ModSaopItems.MURAMASA, ModSaopItems.MASAMUNE)) {
                ItemProperties.register(katana.get(), selected,
                        ClientSetup::selectedPredicate);
            }
            // fix18: SAOP sword-like categories (fix17 large-display set).
            // Elucidator/dark_repulser/guilty_thorn are SWORD here
            // (guilty_thorn became a sword in fix378).
            java.util.Set<String> heldCats = java.util.Set.of(
                    "SWORD", "RAPIER", "DAGGER", "CURVED", "KATANA", "KNIFE",
                    "GREATSWORD");
            for (RegistryObject<Item> weapon : ModSaopItems.ALL) {
                String id = weapon.getId().getPath();
                if (heldCats.contains(ModSaopItems.CATEGORY.get(id))) {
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
     *  predicate must be 0 there so the selected hotbar slot shows the
     *  clean flat icon at normal size, while first/third-person hands
     *  (rendered with the level, before the GUI) show the 3D held
     *  model. ItemProperties predicates cannot see ItemDisplayContext,
     *  hence this flag.
     *
     *  <p>fix99: an open screen no longer forces 0. Inventory slots
     *  render with a null entity, so they keep the flat icon through
     *  the entity check below, while the inventory player doll
     *  renders the actually-held stack with the player as entity --
     *  forcing 0 there showed the flat handheld sprite floating
     *  across the doll's chest, nowhere near its hand. The doll now
     *  shows the same 3D held model as third person. */
    private static boolean renderingGui;

    /** fix491: >0 while WeaponDisplayRenderer resolves a
     *  displayed stack, so saomod:held reads 1 and the fixture
     *  shows the held model instead of the inventory icon. */
    private static int displayRenderDepth;

    public static void beginDisplayRender() {
        displayRenderDepth++;
    }

    public static void endDisplayRender() {
        displayRenderDepth = Math.max(0, displayRenderDepth - 1);
    }

    private static float heldPredicate(ItemStack stack,
                                       net.minecraft.client.multiplayer.ClientLevel level,
                                       LivingEntity entity, int seed) {
        if (displayRenderDepth > 0) {
            return 1.0F;
        }
        if (renderingGui) {
            return 0.0F;
        }
        return entity != null
                && (entity.getMainHandItem() == stack
                        || entity.getOffhandItem() == stack)
                ? 1.0F : 0.0F;
    }

    /** fix130: 1 while this exact stack is in the local player's main
     *  or off hand (hotbar-selected / offhand slot), regardless of GUI
     *  rendering. Used only by the katana x8 slot-icon switch. */
    private static float selectedPredicate(ItemStack stack,
                                           net.minecraft.client.multiplayer.ClientLevel level,
                                           LivingEntity entity, int seed) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null
                && (mc.player.getMainHandItem() == stack
                        || mc.player.getOffhandItem() == stack)
                ? 1.0F : 0.0F;
    }

    /** fix158: coloured fairy wings on every player model.
     *  fix333: coat skirt (layer_2 legs) for the long coats.
     *  fix343: sheath layer removed (fix341 reverted, 「やっぱ鞘なし」). */
    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            var renderer = event.getSkin(skin);
            if (renderer instanceof PlayerRenderer playerRenderer) {
                playerRenderer.addLayer(new FairyWingLayer(playerRenderer));
                playerRenderer.addLayer(new CoatSkirtLayer(playerRenderer,
                        event.getEntityModels().bakeLayer(
                                net.minecraft.client.model.geom.ModelLayers
                                        .PLAYER_OUTER_ARMOR)));
            }
        }
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(ABILITY_KEY);
        event.register(RELOAD_KEY);
        event.register(SCOPE_ZOOM_KEY);
        event.register(STACIA_KEY);
        event.register(FORM_KEY);
        event.register(RACE_KEY);
        event.register(BUFF_KEY);
        event.register(SWITCH_KEY);
        event.register(GUN_STANCE_KEY);
        event.register(GUN_SLIDE_KEY);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onComputeFov);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onRenderHand);
        // fix138: built-in combo combat removed (motion work moved to
        // Codex); left-click is the vanilla normal attack again.
        MinecraftForge.EVENT_BUS.addListener(
                (RenderGuiEvent.Pre guiEvent) -> renderingGui = true);
        MinecraftForge.EVENT_BUS.addListener(
                (RenderGuiEvent.Post guiEvent) -> { renderingGui = false; com.example.saomod.fx.Bloom.hud(guiEvent); });
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onInteractionKey);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onMouseScroll);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onRenderLevelStage);
        // fix168: SAO death screen replaces the vanilla one.
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onScreenOpening);
        MinecraftForge.EVENT_BUS.addListener(
                (ClientPlayerNetworkEvent.LoggingOut logoutEvent) -> {
                    FROZEN_VISUAL.clear();
                    FairyWingLayer.clear();
                    incarnationVisible = false;
                    lastRecoilTick = -1000000L;
                    lastClientLevel = null;
                    adsStage = 0;
                    adsStack = null;
                    adsActive = false;
                    adsBlend = 0.0F;
                    adsFovShown = 1.0F;
                    breathHeldNow = false;
                    breathStamina = 100.0F;
                    breathExhausted = false;
                    swayPitchApplied = 0.0F;
                    swayYawApplied = 0.0F;
                    scopeKickX = 0.0F;
                    scopeKickY = 0.0F;
                });
    }

    /** fix168: swap the vanilla death screen for the SAO system
     *  window version. The vanilla instance's cause/hardcore fields
     *  are private, so they are recovered from the client state
     *  (combat tracker death message + level hardcore flag), which
     *  is what the server packet was built from. */
    private static void onScreenOpening(ScreenEvent.Opening event) {
        if (!(event.getNewScreen()
                instanceof net.minecraft.client.gui.screens.DeathScreen)
                || event.getNewScreen() instanceof SaoDeathScreen) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        net.minecraft.network.chat.Component cause =
                net.minecraft.network.chat.Component.literal("—");
        if (mc.player != null) {
            try {
                net.minecraft.network.chat.Component deathMessage =
                        mc.player.getCombatTracker().getDeathMessage();
                if (deathMessage != null) {
                    cause = deathMessage;
                }
            } catch (RuntimeException ignored) {
                // keep the placeholder cause
            }
        }
        boolean hardcore = mc.level != null
                && mc.level.getLevelData().isHardcore();
        event.setNewScreen(new SaoDeathScreen(cause, hardcore));
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        // fix342: item + material placed on Lisbeth's anvil are
        // drawn on top of it (hammer forging motion).
        event.registerBlockEntityRenderer(ModBlockEntities.LISBETH_ANVIL.get(),
                LisbethAnvilRenderer::new);
        // fix491: weapon displays (held model + nameplate).
        event.registerBlockEntityRenderer(
                ModBlockEntities.WEAPON_DISPLAY.get(),
                WeaponDisplayRenderer::new);
        // fix492: hanging shop-flag cloth + name plate.
        event.registerBlockEntityRenderer(
                ModBlockEntities.SHOP_FLAG.get(),
                ShopFlagRenderer::new);
        // One renderer (and custom model) per boss kind.
        // fix524: FrostWyrm-01 GeckoLib model + invisible parts.
        event.registerEntityRenderer(ModEntities.XRPHAN_WHITE_WYRM.get(),
                FrostWyrmRenderer::new);
        event.registerEntityRenderer(
                ModEntities.XRPHAN_PART.get(),
                FrostWyrmRenderer.PartRenderer::new);
        // fix526: Illfang-01 GeckoLib models + sentinel guard.
        event.registerEntityRenderer(ModEntities.ILLFANG_KOBOLD_LORD.get(),
                IllfangRenderer::new);
        event.registerEntityRenderer(
                ModEntities.RUIN_KOBOLD_SENTINEL.get(),
                IllfangRenderer.SentinelRenderer::new);
        // fix528: Gosilsa floor-71 GeckoLib model.
        event.registerEntityRenderer(
                ModEntities.GOSILSA_BULL_HEADED_TORMENTOR.get(),
                GosilsaRenderer::new);
        // fix529: Hrimgar floor-14 GeckoLib model (user asset).
        event.registerEntityRenderer(
                ModEntities.HRIMGAR_FROSTFANG_WARLORD.get(),
                HrimgarRenderer::new);
        // fix531: Kodra x5 GeckoLib model (shared animation).
        event.registerEntityRenderer(ModEntities.KODRA.get(), KodraRenderer::new);
        event.registerEntityRenderer(ModEntities.KODRA_EMBER.get(), KodraRenderer::new);
        event.registerEntityRenderer(ModEntities.KODRA_FROST.get(), KodraRenderer::new);
        event.registerEntityRenderer(ModEntities.KODRA_MOSS.get(), KodraRenderer::new);
        event.registerEntityRenderer(ModEntities.KODRA_STORM.get(), KodraRenderer::new);
        // fix536: leopards x8 GeckoLib model (per-variant assets).
        event.registerEntityRenderer(ModEntities.LEOPARD_MOONFLECK.get(), LeopardRenderer::new);
        event.registerEntityRenderer(ModEntities.LEOPARD_LEAFSHADE.get(), LeopardRenderer::new);
        event.registerEntityRenderer(ModEntities.LEOPARD_FROSTCLAW.get(), LeopardRenderer::new);
        event.registerEntityRenderer(ModEntities.LEOPARD_SCORCH_EAR.get(), LeopardRenderer::new);
        event.registerEntityRenderer(ModEntities.LEOPARD_THUNDERMARK.get(), LeopardRenderer::new);
        event.registerEntityRenderer(ModEntities.LEOPARD_ROCKCLAW.get(), LeopardRenderer::new);
        event.registerEntityRenderer(ModEntities.LEOPARD_TIDEFIN.get(), LeopardRenderer::new);
        event.registerEntityRenderer(ModEntities.LEOPARD_SHADOWTAIL.get(), LeopardRenderer::new);
        // fix534: FatalScythe-01 GeckoLib model.
        event.registerEntityRenderer(ModEntities.FATAL_SCYTHE.get(),
                FatalScytheRenderer::new);
        // fix535: ChaosDrake-03 GeckoLib model (floor 91) + fire
        // pillar model + invisible hitbox parts.
        event.registerEntityRenderer(ModEntities.DORZEL_CHAOS_DRAKE.get(),
                DorzelRenderer::new);
        event.registerEntityRenderer(ModEntities.DRAKE_PILLAR.get(),
                DorzelRenderer.PillarRenderer::new);
        event.registerEntityRenderer(ModEntities.DORZEL_PART.get(),
                DorzelRenderer.PartRenderer::new);
        // fix523: SkullReaper-01 GeckoLib model + invisible parts.
        event.registerEntityRenderer(ModEntities.SKULL_REAPER.get(),
                SkullReaperRenderer::new);
        event.registerEntityRenderer(
                ModEntities.SKULL_REAPER_PART.get(),
                SkullReaperRenderer.PartRenderer::new);
        // fix533: GleamEyes-01 GeckoLib model.
        event.registerEntityRenderer(ModEntities.GLEAM_EYES.get(),
                GleamEyesRenderer::new);
        // fix537: WinterNicholas-01 GeckoLib model.
        event.registerEntityRenderer(ModEntities.NICHOLAS_RENEGADE.get(),
                NicholasRenderer::new);
        // fix533: Kagachi-01 GeckoLib model.
        event.registerEntityRenderer(ModEntities.KAGACHI_SAMURAI_LORD.get(),
                KagachiRenderer::new);
        // fix538: AbyssalHorror-01 GeckoLib model + shards.
        event.registerEntityRenderer(ModEntities.ABYSSAL_HORROR.get(),
                AbyssalHorrorRenderer::new);
        event.registerEntityRenderer(ModEntities.ABYSSAL_SHARD.get(),
                AbyssalHorrorRenderer.ShardRenderer::new);
        // fix537: GoldenSwordGolem-01 GeckoLib model.
        event.registerEntityRenderer(ModEntities.SWORD_GOLEM.get(),
                SwordGolemRenderer::new);
        // fix538: TaurusKings-01 GeckoLib models (floor 2).
        event.registerEntityRenderer(ModEntities.ASTERIOS.get(),
                TaurusBossRenderer::new);
        event.registerEntityRenderer(ModEntities.NATO.get(),
                TaurusBossRenderer::new);
        event.registerEntityRenderer(ModEntities.BARAN.get(),
                TaurusBossRenderer::new);
        // fix538: SBCTrommelZwei-04 (fix541, was -01) GeckoLib model (GGO desert).
        event.registerEntityRenderer(
                ModEntities.SBC_TROMMEL_ZWEI.get(),
                SbcTrommelZweiRenderer::new);
        // fix539: Nerius-02 GeckoLib model (floor 3).
        event.registerEntityRenderer(ModEntities.NERIUS.get(),
                NeriusRenderer::new);
        // fix540: Wythege-01 GeckoLib model (floor 4).
        event.registerEntityRenderer(ModEntities.WYTHEGE.get(),
                WythegeRenderer::new);
        // fix542: Fuscus-01 GeckoLib models (floor 5 body,
        // rock hand/foot traps, blue floor lines).
        event.registerEntityRenderer(ModEntities.FUSCUS.get(),
                FuscusRenderer::new);
        event.registerEntityRenderer(ModEntities.FUSCUS_TRAP.get(),
                FuscusRenderer.TrapRenderer::new);
        event.registerEntityRenderer(ModEntities.FUSCUS_LINES.get(),
                FuscusRenderer.LinesRenderer::new);
        // fix543: IrrationalCube-01 GeckoLib model (floor 6).
        event.registerEntityRenderer(
                ModEntities.IRRATIONAL_CUBE.get(),
                IrrationalCubeRenderer::new);
        // fix544: EmberWyrm-02 GeckoLib model (floor 7).
        event.registerEntityRenderer(
                ModEntities.EMBER_WYRM.get(),
                EmberWyrmRenderer::new);
        // fix517: Radius-08 GeckoLib model (floor-100 boss),
        // its great tree, erupted branches, invisible parts.
        event.registerEntityRenderer(
                ModEntities.AN_INCARNATE_OF_THE_RADIUS.get(),
                RadiusGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.RADIUS_GREAT_TREE.get(),
                RadiusGeoRenderer.GreatTreeRenderer::new);
        event.registerEntityRenderer(ModEntities.RADIUS_BRANCH.get(),
                RadiusGeoRenderer.BranchRenderer::new);
        event.registerEntityRenderer(ModEntities.RADIUS.get(),
                RadiusGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.RADIUS_PART.get(),
                RadiusGeoRenderer.PartRenderer::new);
        // fix288: Kobold_Pack geo models (GeoMobRenderer, no
        // GeckoLib dependency); warrior look replaced by the pack.
        // fix290: renderer generalised over the entity type.
        for (com.example.saomod.entity.FieldMobEntity.Kind kind
                : new com.example.saomod.entity.FieldMobEntity.Kind[]{
                        com.example.saomod.entity.FieldMobEntity.Kind.KOBOLD_WARRIOR,
                        com.example.saomod.entity.FieldMobEntity.Kind.KOBOLD_ARCHER,
                        com.example.saomod.entity.FieldMobEntity.Kind.KOBOLD_GUARD,
                        com.example.saomod.entity.FieldMobEntity.Kind.KOBOLD_CHIEF}) {
            int colour = switch (kind) {
                case KOBOLD_ARCHER -> 0x6B7D55;
                case KOBOLD_GUARD -> 0x8A8F9C;
                case KOBOLD_CHIEF -> 0xA85A30;
                default -> 0x9A7A55;
            };
            event.registerEntityRenderer(
                    (kind == com.example.saomod.entity.FieldMobEntity.Kind.KOBOLD_WARRIOR
                            ? ModEntities.KOBOLD_WARRIOR
                            : kind == com.example.saomod.entity.FieldMobEntity.Kind.KOBOLD_ARCHER
                                    ? ModEntities.KOBOLD_ARCHER
                                    : kind == com.example.saomod.entity.FieldMobEntity.Kind.KOBOLD_GUARD
                                            ? ModEntities.KOBOLD_GUARD
                                            : ModEntities.KOBOLD_CHIEF).get(),
                    ctx -> new GeoMobRenderer<>(ctx, kind.packId(),
                            colour,
                            com.example.saomod.entity.FieldMobEntity::getAttackTicks,
                            com.example.saomod.entity.FieldMobEntity.ATTACK_TICKS));
        }
        // fix290: 昆虫・節足動物 104種 (MobKit geo models +
        // supplied textures / glowmasks, byte-identical).
        for (com.example.saomod.entity.InsectMobEntity.Kind kind
                : com.example.saomod.entity.InsectMobEntity.Kind
                        .values()) {
            event.registerEntityRenderer(
                    com.example.saomod.ModEntities.insect(kind).get(),
                    ctx -> new GeoMobRenderer<>(ctx, kind.packId(),
                            kind.eggBg(),
                            com.example.saomod.entity.InsectMobEntity::getAttackTicks,
                            com.example.saomod.entity.InsectMobEntity.ATTACK_TICKS));
        }
        // fix277: wolves draw the supplied sheets as-is (WolfRenderer).
        event.registerEntityRenderer(ModEntities.DIRE_WOLF.get(),
                ctx -> new WolfRenderer(ctx,
                        com.example.saomod.entity.FieldMobEntity.Kind.DIRE_WOLF));
        event.registerEntityRenderer(ModEntities.NIGHT_WOLF.get(),
                ctx -> new WolfRenderer(ctx,
                        com.example.saomod.entity.FieldMobEntity.Kind.NIGHT_WOLF));
        event.registerEntityRenderer(ModEntities.FROST_WOLF.get(),
                ctx -> new WolfRenderer(ctx,
                        com.example.saomod.entity.FieldMobEntity.Kind.FROST_WOLF));
        event.registerEntityRenderer(ModEntities.RED_FANG_RUGUL.get(),
                ctx -> new WolfRenderer(ctx,
                        com.example.saomod.entity.FieldMobEntity.Kind.RED_FANG_RUGUL));
        // fix279: boar / rabbit families + kobold warrior draw the
        // supplied sheets as-is on vanilla-layout models.
        event.registerEntityRenderer(ModEntities.FRENZY_BOAR.get(),
                ctx -> new WolfRenderer(ctx,
                        com.example.saomod.entity.FieldMobEntity.Kind.FRENZY_BOAR));
        event.registerEntityRenderer(ModEntities.FLAME_BOAR.get(),
                ctx -> new WolfRenderer(ctx,
                        com.example.saomod.entity.FieldMobEntity.Kind.FLAME_BOAR));
        event.registerEntityRenderer(ModEntities.ARMORED_BOAR.get(),
                ctx -> new WolfRenderer(ctx,
                        com.example.saomod.entity.FieldMobEntity.Kind.ARMORED_BOAR));
        event.registerEntityRenderer(ModEntities.GRADO_FOREST_TYRANT.get(),
                ctx -> new WolfRenderer(ctx,
                        com.example.saomod.entity.FieldMobEntity.Kind.GRADO_FOREST_TYRANT));
        event.registerEntityRenderer(ModEntities.HORN_RABBIT.get(),
                ctx -> new WolfRenderer(ctx,
                        com.example.saomod.entity.FieldMobEntity.Kind.HORN_RABBIT));
        event.registerEntityRenderer(ModEntities.SNOW_RABBIT.get(),
                ctx -> new WolfRenderer(ctx,
                        com.example.saomod.entity.FieldMobEntity.Kind.SNOW_RABBIT));
        event.registerEntityRenderer(ModEntities.BLADE_RABBIT.get(),
                ctx -> new WolfRenderer(ctx,
                        com.example.saomod.entity.FieldMobEntity.Kind.BLADE_RABBIT));
        event.registerEntityRenderer(ModEntities.GOLDEN_RABBIT.get(),
                ctx -> new WolfRenderer(ctx,
                        com.example.saomod.entity.FieldMobEntity.Kind.GOLDEN_RABBIT));
        // fix291: 獣・哺乳類 240種 (quadruped model + supplied
        // fur textures, byte-identical).
        for (com.example.saomod.entity.MammalMobEntity.Kind kind
                : com.example.saomod.entity.MammalMobEntity.Kind
                        .values()) {
            event.registerEntityRenderer(
                    com.example.saomod.ModEntities.mammal(kind).get(),
                    ctx -> new MammalMobRenderer(ctx, kind));
        }
        // fix276: slime family (tile-atlas cube renderer; incl.
        // アクアスライム since fix286).
        for (com.example.saomod.entity.SlimeMobEntity.Kind kind
                : com.example.saomod.entity.SlimeMobEntity.Kind.values()) {
            event.registerEntityRenderer(
                    com.example.saomod.ModEntities.slime(kind).get(),
                    ctx -> new SlimeMobRenderer(ctx, kind));
        }
        // fix289: 亜人・戦士系 (player model + supplied skins).
        for (com.example.saomod.entity.DemihumanWarriorEntity.Kind kind
                : com.example.saomod.entity.DemihumanWarriorEntity.Kind
                        .values()) {
            event.registerEntityRenderer(
                    com.example.saomod.ModEntities.demihuman(kind).get(),
                    ctx -> new DemihumanWarriorRenderer(ctx, kind));
        }
        event.registerEntityRenderer(ModEntities.THROWN_WEAPON.get(), ThrownWeaponRenderer::new);
        // fix163: neutral characters (player model + supplied skins).
        event.registerEntityRenderer(ModEntities.HEATHCLIFF.get(),
                ctx -> new SaoCharacterRenderer(ctx,
                        com.example.saomod.entity.SaoCharacterEntity.Kind.HEATHCLIFF));
        event.registerEntityRenderer(ModEntities.YUUKI.get(),
                ctx -> new SaoCharacterRenderer(ctx,
                        com.example.saomod.entity.SaoCharacterEntity.Kind.YUUKI));
        // fix396: 妖精王オベイロン (世界樹最上階ボス)。
        event.registerEntityRenderer(ModEntities.OBERON.get(),
                ctx -> new SaoCharacterRenderer(ctx,
                        com.example.saomod.entity.SaoCharacterEntity.Kind.OBERON));
        // fix165: 特殊NPC ユイ.
        event.registerEntityRenderer(ModEntities.YUI.get(), YuiRenderer::new);
        // fix166: 総督府 GGO merchant.
        event.registerEntityRenderer(ModEntities.GGO_MERCHANT.get(),
                GgoMerchantRenderer::new);
        // fix350: Untouchable! gunman.
        event.registerEntityRenderer(ModEntities.UNTOUCHABLE_GUNMAN.get(),
                UntouchableGunmanRenderer::new);
        // fix359: 武装集団 camp gunmen.
        event.registerEntityRenderer(
                ModEntities.ARMED_GROUP_MEMBER.get(),
                ArmedGroupRenderer::new);
        // fix269: 特殊NPC シノン (総督府).
        event.registerEntityRenderer(ModEntities.SINON.get(),
                SinonRenderer::new);
        // fix496: GGO rental vehicles (part models in code).
        event.registerEntityRenderer(ModEntities.GGO_BUGGY.get(),
                VehicleRenderer::new);
        event.registerEntityRenderer(ModEntities.GGO_BIKE.get(),
                VehicleRenderer::new);
        event.registerEntityRenderer(
                ModEntities.GGO_MECH_HORSE.get(),
                VehicleRenderer::new);
        // fix280: SAO NPC 11人 (player model + supplied skins).
        for (com.example.saomod.entity.SaoNpcEntity.Kind kind
                : com.example.saomod.entity.SaoNpcEntity.Kind.values()) {
            event.registerEntityRenderer(
                    com.example.saomod.ModEntities.npc(kind).get(),
                    ctx -> new SaoNpcRenderer(ctx, kind));
        }
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        // fix21 scope overlay registered first so the teal bullet circle
        // (registered next, same layer) draws inside/on top of the scope.
        // fix496: vehicle HUD (speed / health / horse timing).
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(),
                "vehicle_hud",
                (gui, guiGraphics, partialTick, screenWidth,
                        screenHeight) -> VehicleClient.drawHud(
                                guiGraphics, screenWidth,
                                screenHeight));
        event.registerAbove(VanillaGuiOverlay.CROSSHAIR.id(), "gun_scope",
                (gui, guiGraphics, partialTick, screenWidth, screenHeight) ->
                        drawScopeOverlay(guiGraphics, screenWidth, screenHeight));
        event.registerAbove(new ResourceLocation(SaoMod.MOD_ID, "gun_scope"),
                "bullet_circle",
                (gui, guiGraphics, partialTick, screenWidth, screenHeight) -> {
                    Minecraft mc = Minecraft.getInstance();
                    // fix328: the circle is first-person only. In
                    // second-person (front) / third-person (back)
                    // views it is not drawn, but the internal bullet
                    // circle still exists: GunItem.currentSpreadDeg /
                    // circleOffsetDeg keep driving the server-side
                    // shot spread and centre drift exactly as before.
                    if (mc.player == null
                            || mc.options.getCameraType()
                                    != net.minecraft.client.CameraType
                                            .FIRST_PERSON) {
                        return;
                    }
                    ItemStack heldStack = mc.player.getMainHandItem();
                    if (!(heldStack.getItem() instanceof GunItem gun)
                            || gun.gunClass() == GunItem.GunClass.LIGHTBLADE) {
                        return;
                    }
                    int usedTicks = adsActive ? Math.max(0,
                            mc.player.tickCount - adsStartTick) : 0;
                    // fix252: pulse clock with partialTick so the
                    // expanding/shrinking circle animates smoothly
                    // per frame (server uses the same sine on ticks).
                    float spread = gun.currentSpreadDeg(mc.player, heldStack,
                            usedTicks, adsActive, breathHeldNow,
                            mc.player.tickCount + partialTick);
                    // Project degrees to pixels through the current
                    // (possibly scope-zoomed) FOV so the circle matches
                    // the real angular spread at any zoom/screen size.
                    double fovDeg = mc.options.fov().get()
                            * (1.0 - (1.0 - adsZoomFactor(mc)) * adsBlend);
                    double focalPx = (screenHeight / 2.0)
                            / Math.tan(Math.toRadians(fovDeg / 2.0));
                    double pxPerDeg = focalPx / 57.2958;
                    int radius = Math.max(3, (int) (spread * pxPerDeg));
                    // fix22: while moving the circle centre drifts off
                    // the crosshair (same offset the server applies to
                    // the shot direction, GunItem.circleOffsetDeg).
                    // fix206: project the centre with tan (true
                    // perspective, matching the server's tan rotation
                    // in GunItem.applyCircleOffset) instead of the
                    // linear pxPerDeg approximation, which kept even
                    // a 42 deg offset ~25% short of the screen edge;
                    // sprinting now really reaches the corners.
                    // fix302: partialTick clock so the centre glides
                    // per frame (server evaluates the same wander
                    // on whole ticks).
                    double[] offset = gun.circleOffsetDeg(mc.player, heldStack,
                            adsActive, breathHeldNow,
                            mc.player.tickCount + partialTick);
                    int cx = screenWidth / 2 + Math.round(scopeKickX)
                            + (int) Math.round(focalPx
                                    * Math.tan(Math.toRadians(offset[0])));
                    int cy = screenHeight / 2 + Math.round(scopeKickY)
                            + (int) Math.round(focalPx
                                    * Math.tan(Math.toRadians(offset[1])));
                    // fix250: the circle is the same (larger) size
                    // for every gun now, so scale the dot count with
                    // the radius -- a fixed 48 dots left wide gaps
                    // on the bigger circle.
                    int dots = Math.max(48, Math.min(192, radius * 2));
                    // fix476: at 3x or more the bullet circle is
                    // clipped inside the scope view (display only;
                    // the actual spread is unchanged). Dots that
                    // would fall just outside the rim leave a
                    // small edge mark on the rim, so it still
                    // reads that the circle is wider than the
                    // scope (approved recommendation B).
                    boolean clip = adsActive
                            && currentMagnification(mc) >= 3;
                    int scopeCx = screenWidth / 2
                            + Math.round(scopeKickX);
                    int scopeCy = screenHeight / 2
                            + Math.round(scopeKickY);
                    int scopeR = (int) (Math.min(screenWidth,
                            screenHeight) * 0.46F);
                    for (int i = 0; i < dots; i++) {
                        double angle = Math.PI * 2 * i / dots;
                        int x = cx + (int) Math.round(Math.cos(angle) * radius);
                        int y = cy + (int) Math.round(Math.sin(angle) * radius);
                        if (clip) {
                            double dx = x - scopeCx;
                            double dy = y - scopeCy;
                            double dist = Math.sqrt(dx * dx + dy * dy);
                            if (dist > scopeR - 2) {
                                if (dist <= scopeR + 10 && dist > 0) {
                                    int ex = scopeCx + (int) Math.round(
                                            dx / dist * (scopeR - 4));
                                    int ey = scopeCy + (int) Math.round(
                                            dy / dist * (scopeR - 4));
                                    guiGraphics.fill(ex - 1, ey - 1,
                                            ex + 2, ey + 2,
                                            BULLET_CIRCLE_COLOR);
                                }
                                continue;
                            }
                        }
                        guiGraphics.fill(x, y, x + 2, y + 2, BULLET_CIRCLE_COLOR);
                    }
                    // Centre dot while ADS (iron sights only; scope/dot
                    // reticles already draw their own centre mark).
                    if (adsActive && gun.scopeType(heldStack) == GunItem.ScopeType.IRON) {
                        guiGraphics.fill(cx - 1, cy - 1, cx + 1, cy + 1,
                                BULLET_CIRCLE_COLOR);
                    }
                });
        // fix151: 心意 gauge, top-left corner.
        event.registerAbove(new ResourceLocation(SaoMod.MOD_ID,
                        "bullet_circle"), "incarnation_gauge",
                (gui, guiGraphics, partialTick, screenWidth, screenHeight) ->
                        drawIncarnationGauge(guiGraphics));
        // fix210: skill-buff status, bottom-right above the hotbar.
        event.registerAbove(new ResourceLocation(SaoMod.MOD_ID,
                        "incarnation_gauge"), "skill_buff",
                (gui, guiGraphics, partialTick, screenWidth, screenHeight) ->
                        drawSkillBuffHud(guiGraphics, screenWidth,
                                screenHeight));
    }

    /** fix210: スキルバフ表示（右下）。対象スキルと、発動中なら
     *  残り時間、再使用待ちなら残り、どちらでもなければ発動可。
     *  解放済みスキルが無い間は出さない。 */
    private static void drawSkillBuffHud(GuiGraphics g, int screenWidth,
                                         int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui
                || mc.player.isSpectator() || !mc.player.isAlive()) {
            return;
        }
        SkillTree.NormalSkill active = SkillClientState.buffActive();
        SkillTree.NormalSkill selected = SkillClientState.buffSelected();
        boolean anyUnlocked = mc.player.isCreative();
        if (!anyUnlocked) {
            for (SkillTree.NormalSkill skill
                    : SkillTree.NormalSkill.values()) {
                if (SkillClientState.rank(skill) > 0) {
                    anyUnlocked = true;
                    break;
                }
            }
        }
        if (!anyUnlocked) {
            return;
        }
        String text;
        int accent;
        if (active != null) {
            int seconds = (SkillClientState.buffRemainingTicks() + 19)
                    / 20;
            text = "[B] 《" + active.displayName(
                    SkillClientState.buffLevel()) + "》"
                    + active.buffLabel(SkillClientState.buffLevel())
                    + " 残り" + seconds
                    + "秒";
            accent = 0xFFFF9E2E;
        } else if (SkillClientState.buffCooldownTicks() > 0) {
            int seconds = (SkillClientState.buffCooldownTicks() + 19)
                    / 20;
            text = "[B] 《" + selected.displayName(mc.player.isCreative()
                    ? SkillTree.NormalSkill.MAX_RANK
                    : SkillClientState.rank(selected)) + "》"
                    + selected.buffLabel(mc.player.isCreative()
                            ? SkillTree.NormalSkill.MAX_RANK
                            : SkillClientState.rank(selected))
                    + " 再使用まで" + seconds + "秒";
            accent = 0xFF8A8A8A;
        } else {
            text = "[B] 《" + selected.displayName(mc.player.isCreative()
                    ? SkillTree.NormalSkill.MAX_RANK
                    : SkillClientState.rank(selected)) + "》"
                    + selected.buffLabel(mc.player.isCreative()
                            ? SkillTree.NormalSkill.MAX_RANK
                            : SkillClientState.rank(selected))
                    + " 発動可";
            accent = 0xFF2EE6C8;
        }
        int w = mc.font.width(text) + 14;
        int h = 16;
        int x = screenWidth - w - 8;
        int y = screenHeight - 52;
        g.fill(x, y, x + w, y + h, 0xB0101E26);
        g.fill(x, y, x + 3, y + h, accent);
        g.drawString(mc.font, text, x + 8, y + 4, 0xFFE8FBFF, true);
    }

    /** fix151: 心意 gauge HUD (top-left). SAO system-window style panel:
     *  label + tier + %, bar with ticks at the 33/66 tier thresholds.
     *  Before the 2 minutes of sustained combat the bar shows that
     *  progress dimly with the seconds left; afterwards it fills with
     *  the gauge, brightening per tier (gold pulse at tier 3). Fades
     *  out as the 20 s no-combat reset approaches. */
    private static void drawIncarnationGauge(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (!incarnationVisible || mc.player == null || mc.options.hideGui
                || mc.player.isSpectator() || !mc.player.isAlive()) {
            return;
        }
        // Safety: server stops syncing after a reset (it also sends an
        // explicit hide), so never leave a stale gauge on screen.
        if (System.currentTimeMillis() - incarnationUpdatedMs > 2500L) {
            incarnationVisible = false;
            return;
        }
        incarnationGaugeShown += (incarnationGauge - incarnationGaugeShown)
                * 0.25F;
        if (Math.abs(incarnationGauge - incarnationGaugeShown) < 0.05F) {
            incarnationGaugeShown = incarnationGauge;
        }
        float fade = incarnationIdle <= 0.3F ? 1.0F
                : Math.max(0.25F, 1.0F - (incarnationIdle - 0.3F) / 0.7F
                        * 0.75F);
        boolean charging = incarnationCombat < 1.0F;
        int x = 8;
        // fix187: below the top-left HP gauge (+ guild bars).
        int y = 8 + HpHud.height();
        int w = 132;
        int h = 30;
        int border = fadeColor(0xCC2EE6C8, fade);
        int panel = fadeColor(0xB0101E26, fade);
        g.fill(x, y, x + w, y + h, panel);
        g.fill(x, y, x + w, y + 1, border);
        g.fill(x, y + h - 1, x + w, y + h, border);
        g.fill(x, y, x + 1, y + h, border);
        g.fill(x + w - 1, y, x + w, y + h, border);
        // Label left, state right.
        int labelColor = fadeColor(charging ? 0xFF9FB6C0 : 0xFFE8FBFF, fade);
        g.drawString(mc.font, "心意", x + 6, y + 4, labelColor, true);
        String state;
        if (charging) {
            int secondsLeft = (int) Math.ceil(
                    (1.0F - incarnationCombat) * 120.0F);
            state = "蓄積まで " + secondsLeft + "秒";
        } else if (incarnationTier >= 1) {
            state = "段階" + incarnationTier + "  "
                    + (int) incarnationGaugeShown + "%";
        } else {
            state = (int) incarnationGaugeShown + "%";
        }
        int stateColor = fadeColor(incarnationTier >= 3 ? 0xFFFFC94D
                : charging ? 0xFF9FB6C0 : 0xFFBFF3E6, fade);
        g.drawString(mc.font, state,
                x + w - 6 - mc.font.width(state), y + 4, stateColor, true);
        // Bar track + fill + tier ticks.
        int barX = x + 6;
        int barY = y + 16;
        int barW = w - 12;
        int barH = 7;
        g.fill(barX - 1, barY - 1, barX + barW + 1, barY + barH + 1,
                fadeColor(0xAA2EE6C8, fade));
        g.fill(barX, barY, barX + barW, barY + barH,
                fadeColor(0xFF0A141A, fade));
        if (charging) {
            int fillW = Math.round(barW * incarnationCombat);
            if (fillW > 0) {
                g.fillGradient(barX, barY, barX + fillW, barY + barH,
                        fadeColor(0xFF3E6E7E, fade),
                        fadeColor(0xFF5A94A8, fade));
            }
        } else {
            int fillW = Math.round(barW
                    * Math.min(1.0F, incarnationGaugeShown / 100.0F));
            if (fillW > 0) {
                int from;
                int to;
                switch (incarnationTier) {
                    case 3 -> {
                        float pulse = 0.85F + 0.15F * (float) Math.sin(
                                System.currentTimeMillis() / 180.0);
                        from = fadeColor(0xFFFF9E2E, fade * pulse);
                        to = fadeColor(0xFFFFE08A, fade * pulse);
                    }
                    case 2 -> {
                        from = fadeColor(0xFF1FD68F, fade);
                        to = fadeColor(0xFF9DFFC4, fade);
                    }
                    case 1 -> {
                        from = fadeColor(0xFF14B8D4, fade);
                        to = fadeColor(0xFF2EE6C8, fade);
                    }
                    default -> {
                        from = fadeColor(0xFF1E7E96, fade);
                        to = fadeColor(0xFF35C8E6, fade);
                    }
                }
                g.fillGradient(barX, barY, barX + fillW, barY + barH,
                        from, to);
                // Bright leading edge.
                g.fill(barX + fillW - 1, barY, barX + fillW, barY + barH,
                        fadeColor(0xFFFFFFFF, fade));
            }
        }
        for (int threshold : new int[] {33, 66}) {
            int tickX = barX + Math.round(barW * threshold / 100.0F);
            g.fill(tickX, barY - 1, tickX + 1, barY + barH + 1,
                    fadeColor(0xDDE8FBFF, fade));
        }
    }

    private static int fadeColor(int argb, float factor) {
        int alpha = Math.round(((argb >>> 24) & 0xFF)
                * Math.max(0.0F, Math.min(1.0F, factor)));
        return (alpha << 24) | (argb & 0x00FFFFFF);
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

    private static GunItem heldGun(Minecraft mc) {
        if (mc.player != null
                && mc.player.getMainHandItem().getItem() instanceof GunItem gun
                && gun.gunClass() != GunItem.GunClass.LIGHTBLADE) {
            return gun;
        }
        return null;
    }

    /** fix171: scope of the held gun with its fitted optic. */
    private static GunItem.ScopeType heldScope(Minecraft mc, GunItem gun) {
        return gun.scopeType(mc.player.getMainHandItem());
    }

    /** FOV multiplier while ADS (lower = more zoom). fix476:
     *  from the fitted optic's current magnification (preview
     *  factors in GunOptic.fovFactor); iron sights get a slight
     *  ADS zoom only. Smoothed in the client tick so a stage
     *  change eases instead of popping, and the bullet-circle
     *  projection uses this same value. */
    private static float adsZoomFactor(Minecraft mc) {
        return adsFovShown;
    }

    private static float adsZoomTarget(Minecraft mc) {
        GunItem gun = heldGun(mc);
        if (gun == null || adsStage <= 0) {
            return 1.0F;
        }
        GunOptic optic = EquipmentData.optic(
                mc.player.getMainHandItem());
        if (optic == null) {
            return gun.gunClass() == GunItem.GunClass.HANDGUN
                    ? 0.85F : 0.80F;
        }
        return GunOptic.fovFactor(currentMagnification(mc));
    }

    /** fix21/fix476 scope overlay, drawn entirely in code (no
     *  texture): iron sights = light vignette; 1x optics = thin
     *  frame / holo circle / digital brackets, clear view; 2x =
     *  circular field; 3x+ = black mask outside a circular field
     *  with the optic's reticle (chevron / AOG / mil-dot /
     *  digital) and the breath bar. Fades in with adsBlend;
     *  centre follows the scope jump after a shot, same offset
     *  as the bullet circle. */
    private static void drawScopeOverlay(GuiGraphics g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        GunItem gun = heldGun(mc);
        if (gun == null || adsBlend < 0.05F || mc.options.getCameraType()
                != net.minecraft.client.CameraType.FIRST_PERSON) {
            return;
        }
        int cx = w / 2 + Math.round(scopeKickX);
        int cy = h / 2 + Math.round(scopeKickY);
        float a = Math.min(1.0F, adsBlend);
        // fix304: come off the scope while cocking -- the black mask
        // was hiding the cycling gun entirely (fix256 dipped it
        // below the reticle, but the mask is drawn over the hand).
        // Fading the mask with the pull shows the bolt/pump cycle,
        // then the scope view returns as the action snaps shut.
        // fix306: same while reloading, so the action motion
        // (bolt / lever / pump / magazine swap) is visible.
        float cock = Math.max(Math.min(1.0F, cockPullThirdPerson()),
                reloadScopeAmount());
        if (cock > 0.01F) {
            a *= 1.0F - 0.88F * cock;
        }
        GunOptic optic = EquipmentData.optic(
                mc.player.getMainHandItem());
        int magnification = currentMagnification(mc);
        if (optic == null) {
            // Iron sights: light vignette, darkened edges only.
            int edge = Math.max(8, Math.min(w, h) / 10);
            for (int i = 0; i < edge; i++) {
                int alpha = (int) (90 * a * (1.0F - (float) i / edge));
                int col = (alpha << 24);
                g.fill(0, i, w, i + 1, col);
                g.fill(0, h - i - 1, w, h - i, col);
                g.fill(i, 0, i + 1, h, col);
                g.fill(w - i - 1, 0, w - i, h, col);
            }
            return;
        }
        if (magnification <= 1) {
            drawLowPowerFrame(g, w, h, cx, cy, a, optic);
            return;
        }
        int r = (int) (Math.min(w, h)
                * (magnification >= 3 ? 0.46F : 0.40F));
        int mask = ((int) (255 * a) << 24);
        for (int y = 0; y < h; y++) {
            int dy = y - cy;
            if (Math.abs(dy) >= r) {
                g.fill(0, y, w, y + 1, mask);
            } else {
                int half = (int) Math.sqrt((double) r * r - dy * dy);
                g.fill(0, y, cx - half, y + 1, mask);
                g.fill(cx + half, y, w, y + 1, mask);
            }
        }
        // Scope rim.
        for (int i = 0; i < 96; i++) {
            double ang = Math.PI * 2 * i / 96;
            int x = cx + (int) Math.round(Math.cos(ang) * r);
            int y = cy + (int) Math.round(Math.sin(ang) * r);
            g.fill(x - 1, y - 1, x + 2, y + 2, 0xFF101010);
        }
        drawReticle(g, cx, cy, r, a, optic);
        // Magnification label, lower right inside the field.
        String label = magnification + "x";
        g.drawString(mc.font, label,
                cx + r / 2 - mc.font.width(label), cy + r / 2,
                ((int) (200 * a) << 24) | 0xBFF3E6, true);
        if (magnification >= 2) {
            drawBreathBar(g, cx, cy + r / 2);
        }
    }

    /** 1x optic frame: HCOG thin frame (clear view), holo
     *  circle + dot, digital corner brackets + dot. */
    private static void drawLowPowerFrame(GuiGraphics g, int w, int h,
                                          int cx, int cy, float a,
                                          GunOptic optic) {
        int frame = ((int) (220 * a) << 24) | 0x14181C;
        int accent = optic.digitalThreat()
                ? ((int) (255 * a) << 24) | 0xFF5533
                : 0xFFFF2222;
        int fw = Math.min(w, h) / 3;
        int fh = Math.min(w, h) / 4;
        switch (optic.reticle()) {
            case HOLO -> {
                int r = Math.min(w, h) / 7;
                for (int i = 0; i < 72; i++) {
                    double ang = Math.PI * 2 * i / 72;
                    int x = cx + (int) Math.round(Math.cos(ang) * r);
                    int y = cy + (int) Math.round(Math.sin(ang) * r);
                    g.fill(x - 1, y - 1, x + 2, y + 2, accent);
                }
                g.fill(cx - 1, cy - 1, cx + 2, cy + 2, accent);
            }
            case DIGITAL -> {
                int len = 26;
                int t = 3;
                // Four corner brackets.
                g.fill(cx - fw, cy - fh, cx - fw + len, cy - fh + t, frame);
                g.fill(cx - fw, cy - fh, cx - fw + t, cy - fh + len, frame);
                g.fill(cx + fw - len, cy - fh, cx + fw, cy - fh + t, frame);
                g.fill(cx + fw - t, cy - fh, cx + fw, cy - fh + len, frame);
                g.fill(cx - fw, cy + fh - t, cx - fw + len, cy + fh, frame);
                g.fill(cx - fw, cy + fh - len, cx - fw + t, cy + fh, frame);
                g.fill(cx + fw - len, cy + fh - t, cx + fw, cy + fh, frame);
                g.fill(cx + fw - t, cy + fh - len, cx + fw, cy + fh, frame);
                g.fill(cx - 1, cy - 1, cx + 2, cy + 2, accent);
            }
            default -> {
                // HCOG classic: thin frame, chevron centre.
                g.fill(cx - fw, cy - fh, cx + fw, cy - fh + 2, frame);
                g.fill(cx - fw, cy + fh - 2, cx + fw, cy + fh, frame);
                g.fill(cx - fw, cy - fh, cx - fw + 2, cy + fh, frame);
                g.fill(cx + fw - 2, cy - fh, cx + fw, cy + fh, frame);
                drawChevron(g, cx, cy, 12, accent);
            }
        }
    }

    /** Chevron reticle (HCOG / AOG centre). */
    private static void drawChevron(GuiGraphics g, int cx, int cy,
                                    int size, int color) {
        for (int i = 0; i < size; i++) {
            g.fill(cx - i - 1, cy + i, cx - i + 1, cy + i + 2, color);
            g.fill(cx + i - 1, cy + i, cx + i + 1, cy + i + 2, color);
        }
        g.fill(cx - 1, cy + size, cx + 2, cy + size + 10, color);
    }

    /** Circular-field reticle by optic kind (2x and up). */
    private static void drawReticle(GuiGraphics g, int cx, int cy,
                                    int r, float a, GunOptic optic) {
        int ret = ((int) (235 * a) << 24);
        int gap = Math.max(6, r / 14);
        switch (optic.reticle()) {
            case CHEVRON, AOG -> {
                // Fine cross with centre gap + chevron.
                g.fill(cx - r, cy, cx - gap * 2, cy + 1, ret);
                g.fill(cx + gap * 2, cy, cx + r, cy + 1, ret);
                g.fill(cx, cy - r, cx + 1, cy - gap, ret);
                g.fill(cx, cy + gap * 3, cx + 1, cy + r, ret);
                drawChevron(g, cx, cy - gap / 2, Math.max(8, r / 12),
                        0xFFFF2222);
                if (optic.reticle() == GunOptic.Reticle.AOG) {
                    // BDC ticks below the chevron.
                    for (int i = 1; i <= 3; i++) {
                        int y = cy + gap * 3 + i * r / 7;
                        int half = Math.max(4, r / 16 - i * 2);
                        g.fill(cx - half, y, cx + half, y + 1, ret);
                    }
                }
            }
            case HOLO -> {
                int rr = r / 3;
                for (int i = 0; i < 72; i++) {
                    double ang = Math.PI * 2 * i / 72;
                    int x = cx + (int) Math.round(Math.cos(ang) * rr);
                    int y = cy + (int) Math.round(Math.sin(ang) * rr);
                    g.fill(x - 1, y - 1, x + 2, y + 2, 0xFFFF2222);
                }
                g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFF2222);
            }
            case MIL_DOT, DIGITAL -> {
                // Mil-dot cross with centre gap + dots.
                g.fill(cx - r, cy, cx - gap, cy + 1, ret);
                g.fill(cx + gap, cy, cx + r, cy + 1, ret);
                g.fill(cx, cy - r, cx + 1, cy - gap, ret);
                g.fill(cx, cy + gap, cx + 1, cy + r, ret);
                for (int i = 1; i <= 4; i++) {
                    int d = gap + i * r / 6;
                    if (d >= r) break;
                    g.fill(cx + d - 1, cy - 1, cx + d + 2, cy + 2, ret);
                    g.fill(cx - d - 1, cy - 1, cx - d + 2, cy + 2, ret);
                    g.fill(cx - 1, cy + d - 1, cx + 2, cy + d + 2, ret);
                    g.fill(cx - 1, cy - d - 1, cx + 2, cy - d + 2, ret);
                }
                // Teal centre dot matches bullet circle /
                // prediction line; digital threat uses orange.
                g.fill(cx - 1, cy - 1, cx + 2, cy + 2,
                        optic.digitalThreat() ? 0xFFFF7733
                                : BULLET_CIRCLE_COLOR);
            }
        }
    }

    /** Breath-hold stamina bar under the reticle (scoped guns only). */
    private static void drawBreathBar(GuiGraphics g, int cx, int y) {
        if (breathStamina >= 99.5F && !breathHeldNow) {
            return;
        }
        int bw = 60;
        g.fill(cx - bw / 2, y, cx + bw / 2, y + 3, 0xAA000000);
        int filled = (int) (bw * Math.max(0.0F, breathStamina) / 100.0F);
        g.fill(cx - bw / 2, y, cx - bw / 2 + filled, y + 3,
                breathExhausted ? 0xCCFF5544 : 0xCC2EE6C8);
    }

    /** fix476: the wheel no longer switches magnification
     *  (the ADS key does); scrolling keeps its vanilla hotbar
     *  role, and the resulting weapon swap cancels ADS. */
    private static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
    }

    private static void onComputeFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (adsBlend > 0.01F && holdingGun(mc)
                && mc.options.getCameraType()
                        == net.minecraft.client.CameraType.FIRST_PERSON) {
            // fix304: relax the zoom while cocking, matching the
            // scope-mask fade (coming off the scope to cycle).
            float cock = Math.max(
                    Math.min(1.0F, cockPullThirdPerson()),
                    reloadScopeAmount());
            float blend = adsBlend * (1.0F - 0.65F * cock);
            float zoom = 1.0F - (1.0F - adsZoomFactor(mc)) * blend;
            event.setFOV(event.getFOV() * zoom);
        }
    }

    /** fix99: rifle classes ADS through a scope; the rest keep
     *  the gun visible on the right side with both hands on it.
     *  fix476: only with an optic fitted -- iron-sight rifles
     *  stay visible like the other guns. */
    private static boolean isRifle(GunItem gun) {
        return switch (gun.gunClass()) {
            case ASSAULT_RIFLE, BATTLE_RIFLE, SNIPER, ANTIMATERIEL -> true;
            default -> false;
        };
    }

    private static boolean scopeHidesGun(Minecraft mc, GunItem gun) {
        return isRifle(gun) && mc.player != null
                && EquipmentData.optic(mc.player.getMainHandItem())
                        != null;
    }


    /** fix470: FP hip pose per gun category {x, y, z} (hip only;
     *  ADS blends back to the fix99 pose).  Long guns sit right /
     *  down / closer so the rear clips off-screen and the length
     *  reads (SR plan A, AR like the reference image); the pistol
     *  stays whole-visible at the lower right (plan B, reference
     *  image-4bf47fd4); SMG in between. */
    private static double[] gunHipPose(GunItem gun) {
        return switch (gun.gunClass()) {
            case HANDGUN -> new double[]{0.16, -0.14, 0.06};
            case SMG -> new double[]{0.22, -0.16, 0.04};
            case ASSAULT_RIFLE -> new double[]{0.28, -0.18, 0.10};
            case BATTLE_RIFLE -> new double[]{0.30, -0.19, 0.13};
            case SHOTGUN -> new double[]{0.30, -0.19, 0.13};
            case SNIPER -> new double[]{0.34, -0.20, 0.18};
            case ANTIMATERIEL -> new double[]{0.38, -0.22, 0.22};
            case LMG -> new double[]{0.32, -0.20, 0.15};
            case GRENADE_LAUNCHER -> new double[]{0.24, -0.17, 0.06};
            case LIGHTBLADE -> new double[]{0.14, -0.12, -0.08};
        };
    }

    private static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null
                || mc.options.getCameraType()
                        != net.minecraft.client.CameraType.FIRST_PERSON) {
            return;
        }
        // fix346: offhand pistol (dual pistols) mirrors the main
        // gun's low corner pose (see below) so both sit in the
        // lower corners and the centre of the screen stays open.
        if (event.getHand() == InteractionHand.OFF_HAND) {
            if (mc.player.getOffhandItem().getItem()
                    instanceof GunItem offGun
                    && offGun.gunClass()
                            != GunItem.GunClass.LIGHTBLADE) {
                float offSide = mc.player.getMainArm()
                        == HumanoidArm.RIGHT ? -1.0F : 1.0F;
                // fix384: the offhand pistol recoils on its own
                // shot -- jumps up/back and the muzzle flips up,
                // instead of sitting dead still while the main
                // gun did all the moving.
                // fix470: pistol plan B, mirrored.
                event.getPoseStack().translate(
                        offSide * (0.16 + 0.02 * dualOffKick),
                        -0.14 + 0.055 * dualOffKick,
                        0.06 + 0.05 * dualOffKick);
                if (dualOffKick > 0.01F) {
                    event.getPoseStack().mulPose(Axis.XP
                            .rotationDegrees(16.0F * dualOffKick));
                    event.getPoseStack().mulPose(Axis.ZP
                            .rotationDegrees(offSide * -5.0F
                                    * dualOffKick));
                }
            }
            return;
        }
        GunItem gun = heldGun(mc);
        if (gun == null) {
            return;
        }
        // fix256: cocking pull for this frame (0 when not cycling).
        float cock = cockPull(mc, event.getPartialTick());
        // fix306: reload pose for this frame (ZERO when idle).
        float reloadP = reloadProgress(mc, event.getPartialTick());
        ReloadPose reload = reloadP >= 0.0F
                ? reloadPose(reloadAction, reloadP,
                        gun.gunClass() == GunItem.GunClass.HANDGUN)
                : ReloadPose.ZERO;
        // fix21/99: looking through a rifle scope hides the gun model
        // and arms once ADS is mostly raised; the scope overlay is
        // the view. During the raise the two-handed pose is visible.
        // fix256: while cocking, the gun dips back into view below
        // the reticle (coming off the scope to work the bolt), then
        // hides again once the action has cycled.
        if (scopeHidesGun(mc, gun) && adsBlend > 0.6F && cock <= 0.01F
                && reloadP < 0.0F) {
            event.setCanceled(true);
            return;
        }
        // fix99: two-handed hold like the reference screenshot -- gun
        // stays on the right side (no longer centred), right hand on
        // the grip, left arm reaching across to support the
        // handguard. Arms are drawn manually because vanilla renders
        // no arm at all while holding an item in first person. They
        // slide up with adsBlend so hip -> ADS reads as raising the
        // gun into the shoulder.
        drawGunArms(event, mc, gun, cock, reload);
        float side = mc.player.getMainArm() == HumanoidArm.RIGHT
                ? 1.0F : -1.0F;
        // fix346: hip pose like the reference screenshot -- the
        // gun sits low in the right corner (pushed right and
        // down, a little farther from the camera so it reads
        // smaller) and the centre of the screen stays open and
        // easy to see. Raising to ADS blends back to the fix99
        // pose: handguns come closer to centre (two-hand grip),
        // long guns stay right, only lifting toward the eye
        // line; rifle scopes still hide the gun (above).
        double hip = 1.0 - adsBlend;
        boolean handgun =
                gun.gunClass() == GunItem.GunClass.HANDGUN;
        // fix470: per-category hip pose (see gunHipPose).
        double[] hipPose = gunHipPose(gun);
        double hipX = hipPose[0];
        double hipY = hipPose[1];
        double hipZ = hipPose[2];
        double inward = handgun ? 0.34 : 0.18;
        // fix384: dual pistols -- the main pistol jumps up on its
        // own shot (dualMainKick), on top of the shared recoil
        // push-back, and flips muzzle-up below.
        boolean dualPistols = GunItem.isDualPistols(mc.player);
        event.getPoseStack().translate(
                side * hipX * hip - side * inward * adsBlend
                        + (dualPistols
                                ? side * 0.02 * dualMainKick : 0.0),
                hipY * hip + 0.08 * adsBlend
                        + (dualPistols ? 0.055 * dualMainKick : 0.0),
                hipZ * hip - 0.06 * adsBlend
                        + recoilKick * 0.06F);
        if (dualPistols && dualMainKick > 0.01F) {
            event.getPoseStack().mulPose(
                    Axis.XP.rotationDegrees(16.0F * dualMainKick));
            event.getPoseStack().mulPose(Axis.ZP.rotationDegrees(
                    side * 5.0F * dualMainKick));
        }
        if (cock > 0.01F) {
            // fix256: work the action -- gun pulled back toward the
            // shooter (+z), dipped and canted toward the grip side,
            // muzzle yawed slightly in; all of it returns as the
            // pull curve snaps forward. Rifle-scope ADS dips extra
            // so the cycling gun stays below the reticle.
            // fix304: the fix256 cycle read as "no motion" in game
            // (auto classes moved ~6cm for 5 ticks, and rifle ADS hid
            // the gun behind the scope mask), so the pull is now
            // roughly twice as large and longer (see startCocking),
            // and the scope overlay/FOV come off while cycling
            // (drawScopeOverlay / onComputeFov).
            double dip = -0.09 * cock
                    - (scopeHidesGun(mc, gun) && adsBlend > 0.6F
                            ? 0.10 * cock : 0.0);
            event.getPoseStack().translate(
                    side * 0.06 * cock, dip, 0.24 * cock);
            event.getPoseStack().mulPose(
                    Axis.ZP.rotationDegrees(side * 18.0F * cock));
            event.getPoseStack().mulPose(
                    Axis.YP.rotationDegrees(side * -11.0F * cock));
            event.getPoseStack().mulPose(
                    Axis.XP.rotationDegrees(-9.0F * cock));
        }
        if (reloadP >= 0.0F) {
            // fix306: reload motion -- cant/pitch/yaw and pull
            // from the action pose; rifle-scope ADS dips extra so
            // the gun works below the reticle (mask/FOV relax in
            // drawScopeOverlay / onComputeFov).
            double dip = reload.gunY()
                    - (scopeHidesGun(mc, gun) && adsBlend > 0.6F ? 0.12 : 0.0);
            event.getPoseStack().translate(
                    side * reload.gunX(), dip, reload.gunZ());
            event.getPoseStack().mulPose(
                    Axis.ZP.rotationDegrees(side * reload.roll()));
            event.getPoseStack().mulPose(
                    Axis.YP.rotationDegrees(side * reload.yaw()));
            event.getPoseStack().mulPose(
                    Axis.XP.rotationDegrees(reload.pitch()));
        }
    }

    /** fix99: first-person arms for the gun hold. Grip arm low on the
     *  gun side, support arm diagonal across the lower screen with
     *  its hand up at the handguard (skipped while the offhand holds
     *  something, so it never fights the offhand item render). */
    private static void drawGunArms(RenderHandEvent event, Minecraft mc,
                                    GunItem gun, float cock,
                                    ReloadPose reload) {
        AbstractClientPlayer player = mc.player;
        if (player == null || player.isInvisible()
                || !(mc.getEntityRenderDispatcher().getRenderer(player)
                        instanceof PlayerRenderer renderer)) {
            return;
        }
        float side = player.getMainArm() == HumanoidArm.RIGHT
                ? 1.0F : -1.0F;
        // fix470: arms follow the per-category hip pose.
        double[] hipPose = gunHipPose(gun);
        float armDX = (float) (hipPose[0] - 0.14) * 0.5F;
        float armDY = (float) (hipPose[1] + 0.12) * 0.5F;
        float raise = adsBlend;
        // fix346: arms follow the gun into the low corner hip
        // pose and come back up with ADS (raise).
        float hip = 1.0F - raise;
        PoseStack pose = event.getPoseStack();
        // Support (left for right-handed) arm first, so the gun model
        // drawn afterwards overlaps the supporting hand.
        if (player.getOffhandItem().isEmpty()) {
            pose.pushPose();
            // Hip: hand low near the magazine; ADS: hand up at the
            // handguard, forearm diagonal like the reference.
            // fix256: the support hand works the action -- it slides
            // back toward the receiver (+z) and in toward the grip
            // while cocking, then returns with the snap forward.
            // fix306: the support hand does the reload work --
            // bolt pull / pump stroke / magazine drop / rack --
            // via the reload pose offsets.
            pose.translate(
                    side * (-0.34 + 0.30 * raise + 0.10 * hip
                            + armDX * hip
                            + 0.09 * cock + reload.supX()),
                    -0.98 + 0.30 * raise - 0.09 * hip + armDY * hip
                            - 0.07 * cock + reload.supY(),
                    -0.72 - 0.22 * raise - 0.05 * hip
                            + 0.28 * cock + reload.supZ());
            pose.mulPose(Axis.YP.rotationDegrees(
                    side * (-18.0F - 14.0F * raise)));
            pose.mulPose(Axis.ZP.rotationDegrees(
                    side * (-24.0F - 22.0F * raise - 24.0F * cock
                            - reload.supRot())));
            pose.mulPose(Axis.XP.rotationDegrees(
                    -16.0F * raise - 18.0F * cock
                            - reload.supRot() * 0.6F));
            if (side > 0) {
                renderer.renderLeftHand(pose, event.getMultiBufferSource(),
                        event.getPackedLight(), player);
            } else {
                renderer.renderRightHand(pose, event.getMultiBufferSource(),
                        event.getPackedLight(), player);
            }
            pose.popPose();
        }
        // Grip arm at the lower corner on the gun side.
        pose.pushPose();
        // fix306: grip hand mostly holds on, except lever-action
        // where it swings the lever down in an arc.
        pose.translate(
                side * (0.60 + 0.13 * hip + armDX * hip
                        + reload.gripX()),
                -0.92 + 0.18 * raise - 0.11 * hip + armDY * hip
                        - 0.02 * cock + reload.gripY()
                        // fix384: grip arm rides up with the dual
                        // pistol's recoil flip.
                        + 0.05 * dualMainKick,
                -0.58 - 0.10 * raise - 0.06 * hip
                        + recoilKick * 0.04F
                        + 0.05 * cock + reload.gripZ());
        pose.mulPose(Axis.YP.rotationDegrees(side * 38.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(
                side * (10.0F + reload.gripRot())));
        pose.mulPose(Axis.XP.rotationDegrees(reload.gripRot() * 0.7F));
        if (side > 0) {
            renderer.renderRightHand(pose, event.getMultiBufferSource(),
                    event.getPackedLight(), player);
        } else {
            renderer.renderLeftHand(pose, event.getMultiBufferSource(),
                    event.getPackedLight(), player);
        }
        pose.popPose();
    }

    /** Left-click is fire while holding a gun: suppress vanilla swing/mine.
     *  While dual wielding （二刀流， fix13), a left-click on an entity is
     *  routed to the server, which alternates main/off hand; clicks on
     *  blocks (mining) and misses stay vanilla. */
    private static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        // fix476: ADS key (default right-click) while holding a
        // gun. Toggle: press cycles hip -> min -> max -> hip
        // (fixed optic / iron: hip -> ADS -> hip), release keeps
        // ADS. Hold: press jumps straight to max, release
        // cancels (client tick). Only the physical press counts:
        // vanilla repeats startUseItem while the key is held, and
        // those repeats must not cycle the stage again.
        if (event.isUseItem()) {
            if (event.getHand() == InteractionHand.MAIN_HAND
                    && holdingGunItem(mc) && mc.screen == null
                    && !GunItem.isDualPistols(mc.player)) {
                event.setSwingHand(false);
                event.setCanceled(true);
                if (!adsKeyWasDown) {
                    loadAdsConfig();
                    GunOptic optic = EquipmentData.optic(
                            mc.player.getMainHandItem());
                    if (adsHoldMode) {
                        setAdsStage(mc, optic != null
                                && optic.variable() ? 2 : 1);
                    } else if (adsStage == 0) {
                        setAdsStage(mc, 1);
                    } else if (adsStage == 1 && optic != null
                            && optic.variable()) {
                        setAdsStage(mc, 2);
                    } else {
                        setAdsStage(mc, 0);
                    }
                }
            }
            return;
        }
        if (!event.isAttack()) {
            return;
        }
        if (holdingGunItem(mc)) {
            event.setSwingHand(false);
            event.setCanceled(true);
            // fix494: send the press itself for every gun, not
            // only 二丁拳銃 (fix329 mash input). The held ticks
            // below keep full-auto going; the server interval
            // gate dedups this press packet against the same
            // tick's held packet, so it can never double-fire.
            ModNetwork.CHANNEL.sendToServer(
                    new ModNetwork.FirePacket(breathHeldNow));
            return;
        }
        // fix41: アニヒレート・レイ cannot normal-attack; 天穿剣 while its
        // 武装完全支配術 flag is on the stack fires an instant beam via
        // FirePacket instead of a melee swing.
        if (mc.player != null && mc.player.getMainHandItem()
                .is(com.example.saomod.ModItems.ANNIHILATE_RAY.get())) {
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        }
        if (mc.player != null && mc.player.getMainHandItem()
                .is(com.example.saomod.ModItems.HEAVEN_PIERCING_SWORD.get())
                && mc.player.getMainHandItem().hasTag()
                && mc.player.getMainHandItem().getTag()
                        .getBoolean("saomod_heaven_beam")) {
            event.setSwingHand(false);
            event.setCanceled(true);
            ModNetwork.CHANNEL.sendToServer(new ModNetwork.FirePacket(false));
            return;
        }
        // fix191: non-NORMAL motions （走り / 空中・落下 / スニーク）
        // fire that motion's sword skill on left-click instead of the
        // vanilla attack/mining (and instead of the dual-wield normal
        // attack). The swing itself is left on so weapon parry
        // (fix172) still opens its window. NORMAL stays vanilla here;
        // its sword skill is the right-hold charge.
        int motionSlot = motionSkillSlot(mc);
        if (motionSlot >= 0) {
            event.setCanceled(true);
            long now = mc.level != null ? mc.level.getGameTime() : 0L;
            if (now - lastMotionSkillTick >= 10L) {
                lastMotionSkillTick = now;
                ModNetwork.CHANNEL.sendToServer(
                        new ModNetwork.MotionSkillPacket(motionSlot));
            }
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

    /** fix494: is the attack button physically held? The tick
     *  fire loop used to trust keyAttack.isDown() alone, but
     *  vanilla clears key-mapping state when a screen opens /
     *  mouse capture or focus is lost, and it does not come back
     *  until a fresh press -- so a button held through any of
     *  those read as released and full-auto stopped after one
     *  shot. Poll the hardware state as well (same approach as
     *  InvMoveClient); scancode bindings cannot be polled by
     *  token, so they keep the mapping state. Callers only run
     *  this with no screen open, so GUI clicks never fire. */
    private static boolean attackHeld(Minecraft mc) {
        KeyMapping attack = mc.options.keyAttack;
        if (attack.isDown()) {
            return true;
        }
        InputConstants.Key key = attack.getKey();
        long window = mc.getWindow().getWindow();
        return switch (key.getType()) {
            case KEYSYM -> InputConstants.isKeyDown(
                    window, key.getValue());
            case MOUSE -> GLFW.glfwGetMouseButton(
                    window, key.getValue()) == GLFW.GLFW_PRESS;
            case SCANCODE -> false;
        };
    }

    /** fix191: last MotionSkillPacket send tick (hold-to-mine repeat
     *  clicks are cancelled every time but only re-sent at 2 Hz). */
    private static long lastMotionSkillTick = -1000000L;

    /**
     * fix191 client prediction for the left-click motion skill:
     * returns the motion-slot ordinal when a sword-skill route exists
     * for the current non-NORMAL motion, else -1 (vanilla attack).
     * Mirrors AbilityManager.handleMotionSkillLeftClick; the server
     * re-validates motion, set skill and cooldown, so a mispredict
     * only eats the click (cooldown message) -- it cannot fire a
     * skill the server would not allow.
     */
    private static int motionSkillSlot(Minecraft mc) {
        if (mc.player == null || !mc.player.isAlive()
                || mc.player.isSpectator() || mc.player.isUsingItem()
                || mc.screen != null) {
            return -1;
        }
        SkillTree.MotionSlot slot = SkillTree.motionOf(mc.player);
        if (slot == SkillTree.MotionSlot.NORMAL) {
            return -1;
        }
        ItemStack stack = mc.player.getMainHandItem();
        if (stack.getItem() instanceof HammerItem
                || stack.getItem() instanceof ReturningThrowingWeaponItem) {
            return -1; // 鍛冶撃 charge / throwing keep their inputs
        }
        if (DualWield.isStarburstPair(mc.player)) {
            return slot.ordinal();
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String path = id != null ? id.getPath() : "";
        boolean saomod = id != null && SaoMod.MOD_ID.equals(id.getNamespace());
        if (saomod && ("radiant_light".equals(path)
                || "silvary_eternity".equals(path))) {
            return slot.ordinal();
        }
        if (WeaponCategories.isShinkiNoGlow(stack)) {
            // fix399: 夜空の剣 included -- 神器 have no sneak /
            // motion sword skill; arts stay on right-hold / X.
            return -1;
        }
        // Motion-slot set skill (fix182), when learned + usable.
        SwordSkill set = SkillClientState.setSkill(slot);
        if (set != null
                && (mc.player.isCreative()
                        || SkillClientState.isLearned(set))
                && canUseSetSkillClient(mc, set)) {
            return slot.ordinal();
        }
        if (SwordSkill.assigned(stack) != null) {
            return slot.ordinal();
        }
        if (saomod && ("macuahuitl".equals(path)
                || "lambent_light".equals(path)
                || "sweep_saber".equals(path)
                || ("liberator_sword".equals(path)
                        && mc.player.getOffhandItem()
                                .is(ModSaopItems.LIBERATOR_SHIELD.get())))) {
            return slot.ordinal();
        }
        if (stack.getItem() instanceof GunItem gun
                && gun.gunClass() == GunItem.GunClass.LIGHTBLADE) {
            return slot.ordinal();
        }
        if (saomod) {
            String category = ModSaopItems.CATEGORY.get(path);
            if (category != null) {
                return switch (category) {
                    case "SWORD", "RAPIER", "DAGGER", "KNIFE", "CURVED",
                            "KATANA", "GREATSWORD", "AXE", "LANCE",
                            "SCYTHE" -> slot.ordinal();
                    default -> -1; // HAMMER/THROWING/FLAG/SHIELD etc.
                };
            }
            return -1;
        }
        // Vanilla straight swords with a tier skill (fix116; gold has
        // none and stays a normal attack).
        if (id != null && "minecraft".equals(id.getNamespace())) {
            return switch (path) {
                case "wooden_sword", "stone_sword", "iron_sword",
                        "diamond_sword", "netherite_sword" -> slot.ordinal();
                default -> -1;
            };
        }
        return -1;
    }

    private static boolean canUseSetSkillClient(Minecraft mc,
                                                SwordSkill set) {
        if (set.category == SwordSkill.Category.DUAL_WIELD) {
            return DualWield.isDualWielding(mc.player)
                    && (mc.player.isCreative()
                            || SkillClientState.hasUnique(
                                    SkillTree.UniqueSkill.DUAL_WIELD));
        }
        return SkillTree.canUseWithHeld(mc.player, set);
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
            while (RACE_KEY.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new ModNetwork.RaceAbilityPacket());
        }
        // fix210: B = skill buff, Shift+B = cycle selected skill.
        while (BUFF_KEY.consumeClick()) {
            boolean shift = net.minecraft.client.gui.screens.Screen
                    .hasShiftDown();
            ModNetwork.CHANNEL.sendToServer(
                    new ModNetwork.SkillBuffPacket(shift ? 1 : 0));
        }
        // fix165: wing flight is creative-style (mayfly); no packet.
        while (RELOAD_KEY.consumeClick()) {
                // discard
            }
            while (SCOPE_ZOOM_KEY.consumeClick()) {
                // discard
            }
            while (STACIA_KEY.consumeClick()) {
                // discard
            }
            while (FORM_KEY.consumeClick()) {
                // discard
            }
            while (RACE_KEY.consumeClick()) {
                // discard
            }
            while (BUFF_KEY.consumeClick()) {
                // discard
            }
            while (SWITCH_KEY.consumeClick()) {
                // discard
            }
            cancelAds(mc);
            adsBlend = 0.0F;
            adsFovShown = 1.0F;
            recoilKick = 0.0F;
            recoilRecover = 0.0F;
            cockStartTick = -1000000L;
            cockSnapPlayed = true;
            cancelReloadAnim();
            breathHeldNow = false;
            // Unwind any sway offset still on the camera before dropping
            // the record, so opening a screen mid-ADS leaves no residue.
            if (mc.player != null) {
                mc.player.setXRot(mc.player.getXRot() - swayPitchApplied);
                mc.player.setYRot(mc.player.getYRot() - swayYawApplied);
            }
            swayPitchApplied = 0.0F;
            swayYawApplied = 0.0F;
            scopeKickX = 0.0F;
            scopeKickY = 0.0F;
            return;
        }
        while (ABILITY_KEY.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new ModNetwork.AbilityKeyPacket());
        }
        while (SWITCH_KEY.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new ModNetwork.SwitchPacket());
        }
        while (STACIA_KEY.consumeClick()) {
            // fix507: in the Underworld the V key opens the floating
            // air Stacia window instead of the menu window.
            if (com.example.saomod.world.WorldKind.of(mc.player)
                    == com.example.saomod.world.WorldKind.UNDERWORLD) {
                UwStaciaAirWindow.toggleFromLook(mc);
            } else {
                ModNetwork.CHANNEL.sendToServer(
                        new ModNetwork.OpenStaciaPacket());
            }
        }
        while (FORM_KEY.consumeClick()) {
            if (mc.player.getMainHandItem().getItem()
                    instanceof SilvaryEternityItem) {
                ModNetwork.CHANNEL.sendToServer(
                        new ModNetwork.FormSwitchPacket());
            }
        }
        while (RACE_KEY.consumeClick()) {
            ModNetwork.CHANNEL.sendToServer(new ModNetwork.RaceAbilityPacket());
        }
        // fix165: wing flight is creative-style (mayfly); no packet.
        while (RELOAD_KEY.consumeClick()) {
            // fix329: 光剣 + offhand pistol also reloads with R.
            if (holdingGunItem(mc)
                    || GunItem.isLightbladePistol(mc.player)) {
                // fix476: reload start cancels ADS (both modes).
                // Mirror the server gates so a refused reload
                // (full magazine / no ammo) keeps ADS.
                GunItem reloadGun = heldGun(mc);
                if (reloadGun != null
                        && GunItem.magazineOf(
                                mc.player.getMainHandItem())
                                < reloadGun.magazineSize(
                                        mc.player.getMainHandItem())
                        && (mc.player.isCreative()
                                || reloadGun.hasAmmo(mc.player))) {
                    cancelAds(mc);
                }
                ModNetwork.CHANNEL.sendToServer(new ModNetwork.ReloadPacket());
                // fix306: action-matched reload motion, same
                // duration as the server reload.
                GunItem gun = heldGun(mc);
                if (gun != null) {
                    startReloadAnim(mc, gun);
                }
            }
        }
        tickReloadAnim(mc);
        // fix476: ADS upkeep. Weapon swap / dual pistols /
        // scoped sprint / death cancel it; hold mode cancels on
        // key release; the vanilla use-item pose is re-asserted
        // so toggle ADS keeps the pose after release.
        loadAdsConfig();
        boolean useDown = mc.options.keyUse.isDown();
        if (adsStage > 0) {
            ItemStack stack = mc.player.getMainHandItem();
            GunOptic optic = EquipmentData.optic(stack);
            if (!mc.player.isAlive() || mc.player.isSpectator()
                    || adsStack != stack || !holdingGunItem(mc)
                    || GunItem.isDualPistols(mc.player)
                    || (optic != null && mc.player.isSprinting())
                    || (adsHoldMode && !useDown)) {
                cancelAds(mc);
            } else if (!mc.player.isUsingItem()
                    || mc.player.getUseItem() != stack) {
                mc.player.startUsingItem(InteractionHand.MAIN_HAND);
            }
        }
        adsKeyWasDown = useDown;
        adsActive = adsStage > 0 && holdingGunItem(mc)
                && !GunItem.isDualPistols(mc.player);
        adsBlend += ((adsActive ? 1.0F : 0.0F) - adsBlend) * 0.35F;
        if (adsBlend < 0.01F) {
            adsBlend = 0.0F;
        }
        float fovTarget = adsActive ? adsZoomTarget(mc) : 1.0F;
        adsFovShown += (fovTarget - adsFovShown) * 0.45F;
        if (Math.abs(fovTarget - adsFovShown) < 0.002F) {
            adsFovShown = fovTarget;
        }
        while (SCOPE_ZOOM_KEY.consumeClick()) {
            // fix476: magnification is on the ADS key now.
        }
        updateScopeState(mc);
        // Fire = left-click hold (fix494: physical button state,
        // see attackHeld); server enforces interval/magazine/reload.
        if (holdingGunItem(mc) && attackHeld(mc)) {
            ModNetwork.CHANNEL.sendToServer(
                    new ModNetwork.FirePacket(breathHeldNow));
            // fix231: capture before recoil moves the camera, so
            // the line matches the shot the server just fired.
            capturePredictionLine(mc);
            applyRecoil(mc);
        }
        scopeKickX *= 0.70F;
        scopeKickY *= 0.70F;
        // Recoil recovery: give back most of the pitch kick smoothly.
        if (recoilRecover > 0.01F) {
            float give = recoilRecover * 0.18F;
            mc.player.setXRot(mc.player.getXRot() + give);
            recoilRecover -= give;
        } else {
            recoilRecover = 0.0F;
        }
        recoilKick *= 0.72F;
        // fix384: dual-pistol kicks settle fast so the next
        // alternating shot (3 ticks later, other hand) reads as
        // its own flip instead of a constant shake.
        dualMainKick *= 0.62F;
        dualOffKick *= 0.62F;
        // fix256: snap-forward clack when the cocking pull starts
        // returning (55% of the cycle).
        if (!cockSnapPlayed && mc.level != null
                && mc.level.getGameTime() - cockStartTick
                        >= cockDurationTicks * 0.55F) {
            cockSnapPlayed = true;
            mc.player.playSound(SoundEvents.CROSSBOW_LOADING_END,
                    0.65F, cockPitch + 0.2F);
        }
    }

    private static long lastRecoilTick = -1000000L;

    private static void applyRecoil(Minecraft mc) {
        GunItem gun = (GunItem) mc.player.getMainHandItem().getItem();
        long now = mc.level != null ? mc.level.getGameTime() : 0;
        // fix329: 二丁拳銃 shots alternate every 3 ticks, so the
        // recoil / cocking cadence follows that, not the single
        // pistol interval.
        boolean dualPistols = GunItem.isDualPistols(mc.player);
        int interval = dualPistols
                ? GunItem.DUAL_PISTOL_INTERVAL_TICKS
                : gun.intervalTicks();
        if (now - lastRecoilTick < interval) {
            return; // one kick per actual shot interval
        }
        int loaded = GunItem.magazineOf(mc.player.getMainHandItem())
                + (dualPistols
                        ? GunItem.magazineOf(mc.player.getOffhandItem())
                        : 0);
        if (loaded <= 0 && !mc.player.isCreative()) {
            return; // dry fire: no kick
        }
        lastRecoilTick = now;
        float kick = gun.recoilDeg(mc.player.getMainHandItem())
                * (adsActive ? 0.75F : 1.0F);
        if (dualPistols) {
            // fix384: no cocking cycle while dual-wielding -- the
            // pull-back/dip/cant restarting every 3 ticks was the
            // "punching" look. Instead the firing pistol recoils:
            // muzzle flips up and the gun jumps up/back (rendered
            // in onRenderHand), alternating hands exactly like
            // the server motion (main first, skipping a dry
            // pistol outside creative; a pause longer than the
            // server input lease restarts from the main hand).
            if (now - lastDualShotTick > 7L) {
                dualNextMain = true;
            }
            boolean mainShot = dualNextMain;
            if (!mc.player.isCreative()) {
                int mainMag = GunItem.magazineOf(
                        mc.player.getMainHandItem());
                int offMag = GunItem.magazineOf(
                        mc.player.getOffhandItem());
                if (mainShot && mainMag <= 0 && offMag > 0) {
                    mainShot = false;
                } else if (!mainShot && offMag <= 0 && mainMag > 0) {
                    mainShot = true;
                }
            }
            float flip = Math.min(1.4F, 0.55F + kick * 0.55F);
            if (mainShot) {
                dualMainKick = Math.min(1.4F, dualMainKick + flip);
            } else {
                dualOffKick = Math.min(1.4F, dualOffKick + flip);
            }
            dualNextMain = !mainShot;
            lastDualShotTick = now;
        } else {
            // fix256: one cocking cycle per actual shot (this
            // gate is the shot interval + dry-fire check, so
            // holding the trigger cycles once per shot, never on
            // an empty click).
            startCocking(mc, gun, now);
        }
        mc.player.setXRot(mc.player.getXRot() - kick);
        mc.player.setYRot(mc.player.getYRot()
                + (mc.level.random.nextFloat() - 0.5F) * kick * 0.35F);
        recoilRecover += kick * 0.65F;
        recoilKick = Math.min(2.0F, recoilKick + kick * 0.55F);
        // fix21: scope jump -- overlay/reticle/bullet circle kick up and
        // settle back (scopeKick decays in the client tick).
        if (adsActive && EquipmentData.optic(
                mc.player.getMainHandItem()) != null) {
            scopeKickY -= kick * 4.0F;
            scopeKickX += (mc.level.random.nextFloat() - 0.5F) * kick * 2.0F;
        }
    }

    /** fix256: start one cocking cycle. fix306: keyed by the
     *  gun's action type instead of its class, so semi-auto
     *  snipers (MSG90 / VSS / M107A1) cycle like semi-autos, not
     *  bolt guns. Bolt/lever/pump cycle long and large (manual
     *  action worked by hand); semi-auto classes keep the
     *  fix304 durations/amplitudes. */
    private static void startCocking(Minecraft mc, GunItem gun, long now) {
        cockStartTick = now;
        cockSnapPlayed = false;
        switch (gun.actionType()) {
            case BOLT -> {
                cockDurationTicks = 18.0F;
                cockAmplitude = 1.4F;
                cockPitch = 0.9F;
            }
            case LEVER -> {
                cockDurationTicks = 12.0F;
                cockAmplitude = 1.15F;
                cockPitch = 1.0F;
            }
            case PUMP -> {
                cockDurationTicks = 14.0F;
                cockAmplitude = 1.3F;
                cockPitch = 1.0F;
            }
            case FULL_AUTO -> {
                // fix494: the cycle must finish inside the shot
                // interval (SMG/LMG 3t, AR 4t, BR 5t); the old
                // 7-10t semi-auto cycle never completed while
                // holding and read as manual cocking per shot.
                if (gun.gunClass() == GunItem.GunClass.BATTLE_RIFLE) {
                    cockDurationTicks = 5.0F;
                    cockAmplitude = 0.7F;
                    cockPitch = 1.1F;
                } else { // SMG / assault rifle / LMG
                    cockDurationTicks = 3.0F;
                    cockAmplitude = 0.5F;
                    cockPitch = 1.3F;
                }
            }
            case SEMI_AUTO -> {
                switch (gun.gunClass()) {
                    case GRENADE_LAUNCHER -> {
                        cockDurationTicks = 14.0F;
                        cockAmplitude = 1.2F;
                        cockPitch = 0.8F;
                    }
                    case HANDGUN -> {
                        cockDurationTicks = 9.0F;
                        cockAmplitude = 1.1F;
                        cockPitch = 1.5F;
                    }
                    case SNIPER, ANTIMATERIEL -> {
                        cockDurationTicks = 10.0F;
                        cockAmplitude = 1.0F;
                        cockPitch = 1.1F;
                    }
                    default -> {
                        cockDurationTicks = 7.0F;
                        cockAmplitude = 0.75F;
                        cockPitch = 1.3F;
                    }
                }
            }
        }
        // Pull-back click now; the snap-forward clack is played from
        // the client tick when the pull curve starts returning.
        mc.player.playSound(SoundEvents.CROSSBOW_LOADING_MIDDLE,
                0.6F, cockPitch);
    }

    /** fix21 breath hold + scope sway (client-side feel; the only server
     *  effect is the breath flag in FirePacket). Shift while ADS with a
     *  scope fitted freezes sway until stamina runs out (~5 s, then a
     *  short exhausted lockout). Sway is applied to the camera as a
     *  delta each tick so the reticle honestly tracks the aim point;
     *  moving makes it larger/faster. Leaving ADS removes the offset. */
    private static void updateScopeState(Minecraft mc) {
        GunItem gun = heldGun(mc);
        // fix476: breath hold + sway from 2x up (1x optics and
        // iron sights are steady close-range sights).
        boolean scoped = adsActive && gun != null
                && currentMagnification(mc) >= 2
                && mc.options.getCameraType()
                        == net.minecraft.client.CameraType.FIRST_PERSON;
        boolean wantBreath = scoped && mc.options.keyShift.isDown()
                && !breathExhausted;
        breathHeldNow = wantBreath && breathStamina > 0.0F;
        if (breathHeldNow) {
            breathStamina -= 1.0F;
            if (breathStamina <= 0.0F) {
                breathStamina = 0.0F;
                breathExhausted = true;
                breathHeldNow = false;
            }
        } else {
            breathStamina = Math.min(100.0F, breathStamina + 1.2F);
            if (breathExhausted && breathStamina > 35.0F) {
                breathExhausted = false;
            }
        }
        float targetPitch = 0.0F;
        float targetYaw = 0.0F;
        if (scoped && !breathHeldNow) {
            double speed = mc.player.getDeltaMovement().horizontalDistance();
            double move = Math.min(2.5, speed * 8.0);
            swayPhase += 0.045 + move * 0.05;
            float amp = Math.min(0.45F,
                    0.08F + 0.04F * currentMagnification(mc))
                    * (1.0F + (float) move);
            targetPitch = (float) Math.sin(swayPhase) * amp;
            targetYaw = (float) Math.cos(swayPhase * 0.83) * amp;
        }
        // Ease toward the target (also unwinds sway on breath/ADS end).
        float newPitch = swayPitchApplied
                + (targetPitch - swayPitchApplied) * 0.5F;
        float newYaw = swayYawApplied
                + (targetYaw - swayYawApplied) * 0.5F;
        float desiredPitch = Math.max(-90.0F, Math.min(90.0F,
                mc.player.getXRot() + (newPitch - swayPitchApplied)));
        // Record only the pitch actually applied (clamp-safe unwind).
        swayPitchApplied += desiredPitch - mc.player.getXRot();
        mc.player.setXRot(desiredPitch);
        mc.player.setYRot(mc.player.getYRot() + (newYaw - swayYawApplied));
        swayYawApplied = newYaw;
        if (!adsActive && Math.abs(swayPitchApplied) < 0.001F
                && Math.abs(swayYawApplied) < 0.001F) {
            swayPitchApplied = 0.0F;
            swayYawApplied = 0.0F;
        }
    }


    /** fix476: digital-threat enemy highlight. ADS only, visible
     *  enemies only: a block clip from the eye to the entity
     *  centre must reach it, so nothing shows through walls.
     *  Range is a placeholder (80 blocks). Drawn as a translucent
     *  box + bright edges around the entity. */
    private static void renderDigitalThreat(RenderLevelStageEvent event,
                                            Minecraft mc) {
        if (!adsActive || mc.player == null || mc.level == null
                || mc.options.getCameraType()
                        != net.minecraft.client.CameraType.FIRST_PERSON) {
            return;
        }
        GunOptic optic = EquipmentData.optic(
                mc.player.getMainHandItem());
        if (optic == null || !optic.digitalThreat()) {
            return;
        }
        Vec3 eye = mc.player.getEyePosition();
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        RenderType type = RenderType.entityTranslucent(WHITE_TEXTURE);
        MultiBufferSource.BufferSource buffers =
                mc.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(type);
        boolean drew = false;
        var search = mc.player.getBoundingBox().inflate(80.0);
        for (LivingEntity entity : mc.level.getEntitiesOfClass(
                LivingEntity.class, search,
                e -> e.isAlive() && e != mc.player
                        && e instanceof net.minecraft.world.entity
                                .monster.Enemy)) {
            Vec3 centre = entity.position()
                    .add(0, entity.getBbHeight() * 0.5, 0);
            double dist = eye.distanceTo(centre);
            if (dist > 80.0) {
                continue;
            }
            HitResult hit = mc.level.clip(new ClipContext(eye, centre,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                    mc.player));
            if (hit.getType() != HitResult.Type.MISS
                    && eye.distanceTo(hit.getLocation()) < dist - 0.5) {
                continue; // wall in the way: no highlight
            }
            var box = entity.getBoundingBox().inflate(0.08);
            pose.pushPose();
            pose.translate(-camera.x, -camera.y, -camera.z);
            Matrix4f matrix = pose.last().pose();
            Matrix3f normal = pose.last().normal();
            // Translucent fill.
            addBox(consumer, matrix, normal,
                    box.minX, box.minY, box.minZ,
                    box.maxX, box.maxY, box.maxZ,
                    255, 90, 40, 46);
            // Bright edges (12 thin boxes).
            double t = 0.035;
            double[][] edges = {
                {box.minX, box.minY, box.minZ, box.maxX, box.minY + t, box.minZ + t},
                {box.minX, box.minY, box.maxZ - t, box.maxX, box.minY + t, box.maxZ},
                {box.minX, box.maxY - t, box.minZ, box.maxX, box.maxY, box.minZ + t},
                {box.minX, box.maxY - t, box.maxZ - t, box.maxX, box.maxY, box.maxZ},
                {box.minX, box.minY, box.minZ, box.minX + t, box.maxY, box.minZ + t},
                {box.maxX - t, box.minY, box.minZ, box.maxX, box.maxY, box.minZ + t},
                {box.minX, box.minY, box.maxZ - t, box.minX + t, box.maxY, box.maxZ},
                {box.maxX - t, box.minY, box.maxZ - t, box.maxX, box.maxY, box.maxZ},
                {box.minX, box.minY, box.minZ, box.minX + t, box.minY + t, box.maxZ},
                {box.maxX - t, box.minY, box.minZ, box.maxX, box.minY + t, box.maxZ},
                {box.minX, box.maxY - t, box.minZ, box.minX + t, box.maxY, box.maxZ},
                {box.maxX - t, box.maxY - t, box.minZ, box.maxX, box.maxY, box.maxZ},
            };
            for (double[] e : edges) {
                addBox(consumer, matrix, normal,
                        e[0], e[1], e[2], e[3], e[4], e[5],
                        255, 120, 50, 220);
            }
            pose.popPose();
            drew = true;
        }
        if (drew) {
            buffers.endBatch(type);
        }
    }

    /** One translucent box between two corners (world space,
     *  camera already subtracted by the pose). */
    private static void addBox(VertexConsumer consumer, Matrix4f matrix,
                               Matrix3f normal,
                               double x0, double y0, double z0,
                               double x1, double y1, double z1,
                               int r, int g, int b, int alpha) {
        double[][] corners = {
            {x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0},
            {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
        int[][] faces = {
            {0, 1, 5, 4}, {1, 2, 6, 5}, {2, 3, 7, 6}, {3, 0, 4, 7},
            {4, 5, 6, 7}, {3, 2, 1, 0}};
        float[][] normals = {
            {0, 0, -1}, {1, 0, 0}, {0, 0, 1},
            {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
        float[][] uvs = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};
        for (int f = 0; f < faces.length; f++) {
            for (int v = 0; v < 4; v++) {
                double[] c = corners[faces[f][v]];
                consumer.vertex(matrix, (float) c[0], (float) c[1],
                                (float) c[2])
                        .color(r, g, b, alpha)
                        .uv(uvs[v][0], uvs[v][1])
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(0xF000F0)
                        .normal(normal, normals[f][0], normals[f][1],
                                normals[f][2])
                        .endVertex();
            }
        }
    }

    // ------------------------------------------------- rose freeze visual

    /** Draw translucent ice encasing the feet/lower body of every entity
     *  the server marked rose-frozen (incl. self in first person, looking
     *  down). World-space boxes: main block + smaller rotated block on top
     *  + corner spikes, so it reads clearly as "feet frozen in ice". */
    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        com.example.saomod.fx.Bloom.render(event);
        if (event.getStage()
                != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        checkLevelChange(mc);
        if (mc.level == null) {
            FROZEN_VISUAL.clear();
            PREDICTION_LINES.clear();
            return;
        }
        // fix492: shop range box while the owner edits it.
        ShopFlagScreen.renderRangePreview(event);
        // fix231: 弾道予測線 (independent of the freeze visual).
        renderPredictionLines(event, mc);
        // fix476: digital-threat enemy highlight (ADS only).
        renderDigitalThreat(event, mc);
        if (FROZEN_VISUAL.isEmpty()) {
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
