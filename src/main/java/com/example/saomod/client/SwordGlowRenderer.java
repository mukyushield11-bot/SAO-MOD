package com.example.saomod.client;

import com.example.saomod.ModSaopItems;
import com.example.saomod.SaoMod;
import com.example.saomod.ability.DualWield;
import com.example.saomod.ability.SkillTree;
import com.example.saomod.WeaponCategories;
import com.example.saomod.item.AbilitySwordItem;
import com.example.saomod.item.GunItem;
import com.example.saomod.item.HammerItem;
import com.example.saomod.item.ReturningThrowingWeaponItem;
import com.example.saomod.item.SilvaryEternityItem;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/**
 * fix137: SAO sword-skill blade glow. While a sword skill is being
 * charged (right-click hold, the pre-motion) and while it executes,
 * the blade renders as one flat glowing colour -- the sword's own
 * colour -- instead of its normal texture, the way the blade lights
 * up in the anime before the strike lands.
 *
 * <p>How: the held item model is re-rendered through a
 * {@link VertexConsumer} wrapper that forces every vertex colour to
 * the glow colour and the lightmap to full-bright, keeping UVs, so
 * the silhouette (texture alpha) is exactly the weapon's shape but
 * the fill is a single colour. A slightly larger, deeper-coloured
 * pass under a lighter core pass gives the light-blade halo. The
 * enchantment glint is dropped from the copy so no foil streaks
 * break the flat colour.
 *
 * <p>Charge glow needs no packet: item use is vanilla-synced, so
 * every client sees any player holding the charge pose, and the
 * glow ramps up over the 12-tick charge threshold. Execution glow
 * is broadcast by the server (ModNetwork.SkillGlowPacket) with the
 * skill's duration and which hand(s) glow -- both blades for
 * スターバーストストリーム / 雙翼刃. Swapping the weapon away ends
 * the glow (the item id is remembered and checked).
 *
 * <p>Colour: ラディアント・ライト / ユニーク weapons have hand-picked
 * colours; every other weapon's colour is sampled from its held
 * texture (dominant saturated hue), so a new weapon glows in its own
 * colour with no table to update. Silver blades sample blue-grey and
 * glow pale blue, like the anime's default skill light.
 *
 * <p>fix140: glow is for sword skills only. Of the 神器 series only
 * ラディアント・ライト （マザーズロザリオ) glows; the other 13 never
 * do -- 武装完全支配術 / 記憶解放術 casts included. Enforced on the
 * charge pose here, on the execution packet in {@link #intensity},
 * and at the server broadcast point (AbilityManager.skillGlow).
 *
 * <p>fix143: ユニークアイテム and ラディアント・ライト keep their
 * 3D texture while glowing -- the flat colour becomes only a halo
 * silhouette behind a full-bright, colour-tinted render of the
 * original model, so the blade detail stays visible and the
 * glow-to-normal transition is just the tint/halo fading out
 * instead of a flat silhouette snapping back to the texture.
 * Every other weapon keeps the flat single-colour blade.
 *
 * <p>fix146: every weapon that has a sword skill glows (ノダチ and
 * the other 大剣枠 / 刀 / 槍 / 鎌 included -- charge detection is by
 * item class + skill category, not a name list), and while charging
 * faint motes of the blade's colour drift inward toward the weapon
 * so the charge reads clearly without being flashy. 神器 other than
 * ラディアント・ライト stay excluded (fix140).
 *
 * <p>fix394: ready glow. Non-NORMAL motions （走り / 空中・落下 /
 * スニーク） fire their sword skill instantly on left-click
 * (fix191), so there is no charge pose to light the blade -- the
 * blade now pulses while the motion condition is met and a skill
 * route exists, i.e. exactly when a left-click would fire it.
 * The local player mirrors the left-click prediction
 * (ClientSetup.motionSkillSlot: set skill learned + usable, weapon
 * route, 神器 exclusions); other players are approximated from
 * their synced motion + weapon, since their set skill / cooldown
 * are not synced. フラッシング・ペネトレイター's run-up is
 * mirrored client-side: while sprinting with a top-tier rapier
 * the glow builds with the banked sprint distance and reaches
 * full pulse at the required 8 m. Cooldown is not synced, so the
 * ready pulse can show during cooldown; execution / charge glow
 * (full strength) always win over the pulse.
 *
 * <p>fix397: glow is only for weapons that have a sword skill.
 * Of the 神器, only the exceptions with one may glow, and only
 * for that skill: ラディアント・ライト (マザーズ・ロザリオ),
 * シルヴァリー・エタニティ (form skills, staff form excluded --
 * its X is 記憶解放術 and right-hold only shows guidance), and
 * 夜空の剣 (sneak サイクロン only; its right-hold charge is
 * 武装完全支配術 and never glows). The other 11 神器 cannot
 * fire a sword skill at all (set skills included) and never
 * glow -- charge, ready and execution alike.
 *
 * <p>fix403: ラディアント・ライトだけ淡いピンク
 * (0xFFB9D9) に光り、白いオーラが溜まる感じにする。
 * ハローは白寄りで溜まるほど大きく膨らみ、溜め中は
 * 白と淡いピンクの光塵が渦を巻いて刀身へ集まる。
 * 他の武器の発光色・溜め演出は従来通り。
 *
 * <p>fix484: ソードスキル発光は持ってる武器そのままの
 * サイズで光る（プレビューA確定）。ハロー拡大
 * （1人称1.06倍／3人称1.08倍・芯1.02倍）とラディアントの
 * 白オーラ膨張（最大約1.21倍）を廃止し、全部1.00倍。
 * 全武器テクスチャ保持のままフルブライト＋発光色寄せで
 * 光り（fix143のユニーク／ラディアント限定を全武器へ）、
 * 単色は同サイズの下地として縁の光だけ残す。3人称で
 * 下の通常剣と重なる分のちらつきは、拡大ではなく頂点の
 * 法線方向への微小オフセットで避ける。ラディアントの
 * 集まる光塵・斬撃エフェクト・発光色・対象武器は従来通り。
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class SwordGlowRenderer {

    private SwordGlowRenderer() {}

    /** Charge ticks to full glow (AbilityManager.CHARGE_MIN_TICKS). */
    private static final int CHARGE_FULL_TICKS = 12;
    // fix448: 大剣技は1.5秒溜めなので発光も30tickかけて満ちる。
    private static final int GREATSWORD_CHARGE_FULL_TICKS = 30;

    private static int chargeFullTicks(ItemStack stack) {
        return WeaponCategories.isGreatsword(stack)
                || WeaponCategories.isMainHandOnly(stack)
                ? GREATSWORD_CHARGE_FULL_TICKS : CHARGE_FULL_TICKS;
    }

    private record Glow(long endTick, int handMask,
                        String mainItemId, String offItemId) {}

    private static final Map<Integer, Glow> GLOWS = new HashMap<>();

    /** fix215: airborne one-rotation during
     *  スターバーストストリーム, entityId ->
     *  [startTick, endTick, vertical?1:0] (fix298: vertical is the
     *  forward somersault into hit 4, horizontal the turn after
     *  hit 10; both 0.5 s). */
    private static final Map<Integer, long[]> SPINS = new HashMap<>();
    private static final Map<String, Integer> COLOR_CACHE = new HashMap<>();

    /** fix394: client mirror of SaopSkills' フラッシング・
     *  ペネトレイター run-up (sprint metres banked, cap 12,
     *  required 8), entityId -> [banked, lastX, lastZ]. */
    private static final Map<Integer, double[]> RUNUP = new HashMap<>();
    private static final Set<String> RUNUP_RAPIERS = Set.of(
            "chivalric_rapier", "wintry_stroke", "netherite_rapier");
    private static final double RUNUP_REQUIRED = 8.0;
    private static Object lastLevel;

    /** ModNetwork.SkillGlowPacket: a skill just activated server-side. */
    public static void onSkillGlow(int entityId, int durationTicks,
                                   int handMask) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        checkLevel(mc);
        String mainId = null;
        String offId = null;
        if (mc.level.getEntity(entityId) instanceof LivingEntity living) {
            mainId = itemId(living.getMainHandItem());
            offId = itemId(living.getOffhandItem());
        }
        long end = mc.level.getGameTime() + Math.max(1, durationTicks);
        Glow old = GLOWS.get(entityId);
        if (old != null && old.endTick > end
                && (old.handMask & handMask) == handMask) {
            return; // a longer glow already covers this one
        }
        GLOWS.put(entityId, new Glow(end, handMask, mainId, offId));
    }

    /** ModNetwork.StarburstSpinPacket: leap into the one-rotation. */
    public static void onStarburstSpin(int entityId, int durationTicks,
                                       boolean vertical) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        checkLevel(mc);
        long start = mc.level.getGameTime() + 1;
        SPINS.put(entityId, new long[] {start,
                start + Math.max(1, durationTicks), vertical ? 1 : 0});
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        GLOWS.clear();
        SPINS.clear();
        RUNUP.clear();
        lastLevel = null;
    }

    /** fix215: rotate the whole body one full turn during the
     *  airborne spin. The pose is pushed here and popped in
     *  onRenderLivingPostSpin (LOWEST, after the glow pass), so the
     *  model, held blades, glow and layers all turn together. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderLivingPreSpin(
            RenderLivingEvent.Pre<?, ?> event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null
                || !(event.getEntity() instanceof Player player)) {
            return;
        }
        checkLevel(mc);
        long[] spin = SPINS.get(player.getId());
        if (spin == null) {
            return;
        }
        double now = mc.level.getGameTime() + event.getPartialTick();
        double progress = (now - spin[0]) / (double) (spin[1] - spin[0]);
        if (progress < 0.0 || progress >= 1.0) {
            if (progress >= 1.0) {
                SPINS.remove(player.getId());
            }
            return;
        }
        // Ease in/out so the turn starts and lands readable, but
        // still completes exactly one full rotation. fix382: the
        // vertical flip (roll / Starburst hit 4) blends toward
        // constant angular velocity -- a ground roll keeps
        // turning over at a steady rate (kururin) instead of
        // floating at the ends of a smoothstep.
        double smooth = progress * progress * (3.0 - 2.0 * progress);
        boolean vertical = spin.length > 2 && spin[2] != 0;
        double eased = vertical
                ? progress * 0.65 + smooth * 0.35 : smooth;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        // fix382: slight lift mid-flip so the tucked body clears
        // the ground instead of clipping through it.
        double lift = vertical
                ? Math.sin(progress * Math.PI) * 0.12 : 0.0;
        pose.translate(0.0, player.getBbHeight() * 0.5 + lift, 0.0);
        if (spin.length > 2 && spin[2] != 0) {
            // fix298: forward somersault -- rotate around the
            // horizontal axis pointing to the player's right
            // (facing x up), so the head tips toward the target and
            // hit 4 lands as the flip completes. The pose here is
            // world-aligned (the renderer applies body yaw inside),
            // so the axis is built from the body yaw directly.
            double yaw = Math.toRadians(Mth.rotLerp(
                    event.getPartialTick(), player.yBodyRotO,
                    player.yBodyRot));
            Vector3f right = new Vector3f((float) -Math.cos(yaw), 0.0F,
                    (float) -Math.sin(yaw));
            pose.mulPose(Axis.of(right).rotationDegrees(
                    (float) (360.0 * eased)));
        } else {
            pose.mulPose(Axis.YP.rotationDegrees(
                    (float) (-360.0 * eased)));
        }
        pose.translate(0.0, -player.getBbHeight() * 0.5, 0.0);
        SPIN_POSE_PUSHED.merge(player.getId(), 1, Integer::sum);
    }

    private static final Map<Integer, Integer> SPIN_POSE_PUSHED =
            new HashMap<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderLivingPostSpin(
            RenderLivingEvent.Post<?, ?> event) {
        if (event.getEntity() instanceof Player player) {
            Integer pushed = SPIN_POSE_PUSHED.get(player.getId());
            if (pushed != null && pushed > 0) {
                if (pushed == 1) {
                    SPIN_POSE_PUSHED.remove(player.getId());
                } else {
                    SPIN_POSE_PUSHED.put(player.getId(), pushed - 1);
                }
                event.getPoseStack().popPose();
            }
        }
    }

    /**
     * fix146: while right-click charging a sword skill, faint motes
     * of light in the blade's colour gather toward the weapon.
     * Client-side only (each client spawns them for every charging
     * player it can see, so multiplayer needs no packet), one small
     * mote per tick, two once the charge threshold is reached --
     * readable, not flashy.
     */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        // fix394: bank / decay the run-up mirror for every player.
        for (Player player : mc.level.players()) {
            trackRunup(player);
        }
        for (Player player : mc.level.players()) {
            if (!player.isAlive() || !player.isUsingItem()
                    || player.getUsedItemHand()
                            != InteractionHand.MAIN_HAND
                    || !chargeGlows(player.getMainHandItem())) {
                continue;
            }
            int used = player.getTicksUsingItem();
            // fix403: ラディアント・ライトだけ白いオーラが
            // 溜まる感じに -- 白と淡いピンクの光塵が多めに、
            // 渦を巻きながら刀身へ集まる。他の武器は従来通り
            // 刀身色の光塵が静かに寄るだけ。
            boolean radiant = isRadiant(player.getMainHandItem());
            int fullTicks = chargeFullTicks(player.getMainHandItem());
            int count = radiant
                    ? (used >= fullTicks ? 4 : 2)
                    : (used >= fullTicks ? 2 : 1);
            int rgb = colorFor(player.getMainHandItem());
            // A black blade （エリュシデータ) gathers dark-grey motes;
            // pure black dust would be invisible.
            if (rgb == 0) {
                rgb = 0x555566;
            }
            DustParticleOptions mote = new DustParticleOptions(
                    new Vector3f(((rgb >> 16) & 0xFF) / 255.0F,
                            ((rgb >> 8) & 0xFF) / 255.0F,
                            (rgb & 0xFF) / 255.0F),
                    radiant ? 0.95F : 0.65F);
            DustParticleOptions whiteMote = new DustParticleOptions(
                    new Vector3f(1.0F, 0.98F, 0.99F), 0.95F);
            Vec3 look = player.getLookAngle();
            Vec3 center = player.position()
                    .add(0.0, player.getBbHeight() * 0.72, 0.0)
                    .add(look.scale(0.65));
            for (int i = 0; i < count; i++) {
                double angle = radiant
                        ? used * 0.55 + i * (Math.PI * 2.0 / count)
                                + player.getRandom().nextDouble() * 0.6
                        : player.getRandom().nextDouble()
                                * Math.PI * 2.0;
                double radius = radiant
                        ? 1.05 + player.getRandom().nextDouble() * 0.75
                        : 0.85 + player.getRandom().nextDouble() * 0.55;
                double x = center.x + Math.cos(angle) * radius;
                double y = center.y
                        + (player.getRandom().nextDouble() - 0.5) * 1.1;
                double z = center.z + Math.sin(angle) * radius;
                // Drift inward toward the blade, gently (the
                // radiant aura gathers a little faster).
                double pull = radiant ? 0.085 : 0.055;
                double vx = (center.x - x) * pull;
                double vy = (center.y - y) * pull
                        + (radiant ? 0.012 : 0.008);
                double vz = (center.z - z) * pull;
                mc.level.addParticle(
                        radiant && i % 2 == 0 ? whiteMote : mote,
                        x, y, z, vx, vy, vz);
            }
        }
    }

    private static void checkLevel(Minecraft mc) {
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            GLOWS.clear();
            SPINS.clear();
            RUNUP.clear();
            SPIN_POSE_PUSHED.clear();
        }
    }

    private static String itemId(ItemStack stack) {
        if (stack.isEmpty()) {
            return "";
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id == null ? "" : id.toString();
    }

    // ------------------------------------------------------------ state

    /** Weapons whose right-click charge is a sword-skill pre-motion
     *  (so the blade lights while charging). Bows, guns, throwing
     *  weapons, the flag and the shield never glow here; nor do 神器
     *  other than ラディアント・ライト (fix140: their charge is
     *  武装完全支配術 / スーパーアカウント, not a sword skill). */
    private static boolean chargeGlows(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        // fix397: 神器 charge glow only when the charge itself is
        // the sword skill: ラディアント・ライト (マザーズ・
        // ロザリオ) and シルヴァリー form skills (staff excluded).
        // 夜空の剣 right-hold is 武装完全支配術, so no glow; the
        // other 11 神器 have no sword skill and never glow.
        if (WeaponCategories.isShinki(stack)) {
            String shinkiPath = itemId(stack);
            shinkiPath = shinkiPath.substring(
                    shinkiPath.indexOf(':') + 1);
            return shinkiPath.equals("radiant_light")
                    || (shinkiPath.equals("silvary_eternity")
                            && SilvaryEternityItem.formOf(stack)
                                    != SilvaryEternityItem.Form.STAFF);
        }
        String id = itemId(stack);
        String path = id.substring(id.indexOf(':') + 1);
        if (path.equals("variable_sickle")
                || path.equals("flag_of_valor")) {
            return false;
        }
        if (stack.getItem() instanceof GunItem gun) {
            return gun.gunClass() == GunItem.GunClass.LIGHTBLADE;
        }
        if (stack.getItem() instanceof AbilitySwordItem) {
            return true;
        }
        String category = ModSaopItems.CATEGORY.get(path);
        if (category != null) {
            return switch (category) {
                case "SWORD", "RAPIER", "DAGGER", "CURVED", "KATANA",
                        "KNIFE", "GREATSWORD", "LANCE", "AXE", "HAMMER",
                        "SCYTHE" -> true;
                default -> false;
            };
        }
        // Vanilla straight swords (fix116 charge) and material rapiers
        // are AbilitySwordItems / SAOP items above; the vanilla five:
        return Set.of("wooden_sword", "stone_sword", "iron_sword",
                "diamond_sword", "netherite_sword").contains(path);
    }

    /** fix397: execution glow gate. The packet is only broadcast
     *  for sword skills, so the 神器 exceptions （ラディアント /
     *  シルヴァリー形態スキル / 夜空サイクロン) glow in the main
     *  hand; 神器 without a sword skill never do, and a 神器 in
     *  the off hand never does (their skill route is main-hand). */
    private static boolean executionGlows(ItemStack stack,
                                          InteractionHand hand) {
        if (!WeaponCategories.isShinki(stack)) {
            return true;
        }
        return hand == InteractionHand.MAIN_HAND
                && WeaponCategories.isShinkiSwordSkill(stack);
    }

    /** fix397: ready-glow gate for one hand in one motion slot.
     *  神器 exceptions glow only where their sword skill fires:
     *  ラディアント / シルヴァリー (staff excluded) in any
     *  non-NORMAL motion, 夜空の剣 on sneak only. Other 神器
     *  never; a 神器 in the off hand never (main-hand route). */
    private static boolean readyGlows(ItemStack stack,
                                      InteractionHand hand,
                                      SkillTree.MotionSlot slot) {
        if (WeaponCategories.isShinki(stack)) {
            if (hand != InteractionHand.MAIN_HAND) {
                return false;
            }
            String path = itemId(stack);
            path = path.substring(path.indexOf(':') + 1);
            return switch (path) {
                case "radiant_light" -> true;
                case "silvary_eternity" ->
                        SilvaryEternityItem.formOf(stack)
                                != SilvaryEternityItem.Form.STAFF;
                case "night_sky_sword" ->
                        slot == SkillTree.MotionSlot.SNEAK;
                default -> false;
            };
        }
        return chargeGlows(stack);
    }

    /** Glow intensity 0..1 for one hand, or -1 for no glow. */
    private static float intensity(Minecraft mc, LivingEntity entity,
                                   InteractionHand hand) {
        float best = -1.0F;
        // Execution glow (server broadcast).
        Glow glow = GLOWS.get(entity.getId());
        if (glow != null && mc.level != null) {
            double remain = glow.endTick
                    - (mc.level.getGameTime() + mc.getFrameTime());
            int bit = hand == InteractionHand.MAIN_HAND ? 1 : 2;
            String heldId = itemId(entity.getItemInHand(hand));
            String wantId = hand == InteractionHand.MAIN_HAND
                    ? glow.mainItemId : glow.offItemId;
            if (remain > 0 && (glow.handMask & bit) != 0
                    && executionGlows(entity.getItemInHand(hand), hand)
                    && (wantId == null || wantId.equals(heldId))) {
                // Full strength, easing out over the last 5 ticks so
                // the blade settles back to its normal texture
                // instead of snapping (fix143).
                best = (float) Mth.clamp(remain / 5.0, 0.15, 1.0);
            } else if (remain <= 0) {
                GLOWS.remove(entity.getId());
            }
        }
        // Charge glow (pre-motion, vanilla-synced item use).
        if (hand == InteractionHand.MAIN_HAND && entity.isUsingItem()
                && entity.getUsedItemHand() == InteractionHand.MAIN_HAND
                && chargeGlows(entity.getMainHandItem())) {
            int used = entity.getTicksUsingItem();
            float ramp = Mth.clamp(used
                    / (float) chargeFullTicks(entity.getMainHandItem()),
                    0.0F, 1.0F);
            best = Math.max(best, 0.35F + 0.65F * ramp);
        }
        // fix394: ready glow -- the motion condition for a
        // left-click sword skill is met right now.
        best = Math.max(best, readyIntensity(mc, entity, hand));
        return best;
    }

    /** fix394: track the フラッシング・ペネトレイター run-up the
     *  same way the server does (SaopSkills.onRapierRunupTick):
     *  sprint distance banked while holding a top-tier rapier,
     *  fast decay when neither sprinting nor charging. */
    private static void trackRunup(Player player) {
        double[] state = RUNUP.get(player.getId());
        String path = itemId(player.getMainHandItem());
        path = path.substring(path.indexOf(':') + 1);
        if (!player.isAlive() || !RUNUP_RAPIERS.contains(path)) {
            RUNUP.remove(player.getId());
            return;
        }
        double banked = state == null ? 0.0 : state[0];
        if (player.isSprinting() && state != null) {
            double dx = player.getX() - state[1];
            double dz = player.getZ() - state[2];
            banked = Math.min(RUNUP_REQUIRED * 1.5,
                    banked + Math.sqrt(dx * dx + dz * dz));
        } else if (!player.isUsingItem()) {
            banked = Math.max(0.0, banked - 0.4);
        }
        RUNUP.put(player.getId(),
                new double[] {banked, player.getX(), player.getZ()});
    }

    /**
     * fix394: pulsing ready glow while a non-NORMAL motion
     * （走り / 空中・落下 / スニーク） makes a left-click fire a
     * sword skill. Main hand always; the off hand too when dual
     * wielding (both blades are the skill). -1 when not ready.
     */
    private static float readyIntensity(Minecraft mc,
                                        LivingEntity entity,
                                        InteractionHand hand) {
        if (!(entity instanceof Player player) || !player.isAlive()
                || player.isSpectator() || player.isUsingItem()
                || mc.level == null) {
            return -1.0F;
        }
        ItemStack stack = player.getItemInHand(hand);
        SkillTree.MotionSlot slot = SkillTree.motionOf(player);
        if (slot == SkillTree.MotionSlot.NORMAL) {
            return -1.0F;
        }
        // fix397: only weapons with a sword skill glow; 神器 only
        // the exceptions, only where that skill fires.
        if (!readyGlows(stack, hand, slot)) {
            return -1.0F;
        }
        if (hand == InteractionHand.OFF_HAND
                && !DualWield.isDualWielding(player)) {
            return -1.0F;
        }
        if (player == mc.player) {
            if (!localRouteExists(mc, slot)) {
                return -1.0F;
            }
        } else if (!otherPlayerReady(player, slot)) {
            return -1.0F;
        }
        double now = mc.level.getGameTime() + mc.getFrameTime();
        float pulse = 0.68F + 0.17F * Mth.sin(
                (float) (now * Math.PI * 2.0 / 16.0));
        // フラッシング・ペネトレイター: while sprinting, the glow
        // builds with the banked run-up and only reaches the full
        // ready pulse once the 8 m condition is actually met
        // (unless a set skill would fire instead, local player).
        String path = itemId(player.getMainHandItem());
        path = path.substring(path.indexOf(':') + 1);
        if (slot == SkillTree.MotionSlot.SPRINT
                && RUNUP_RAPIERS.contains(path)
                && !setSkillWouldFire(mc, player, slot)) {
            double[] state = RUNUP.get(player.getId());
            double banked = state == null ? 0.0 : state[0];
            float ratio = (float) Mth.clamp(
                    banked / RUNUP_REQUIRED, 0.0, 1.0);
            return pulse * (0.30F + 0.70F * ratio);
        }
        return pulse;
    }

    /**
     * fix394: mirror of ClientSetup.motionSkillSlot (the left-click
     * prediction) minus its screen / item-use checks, which the
     * caller already handled: true when a left-click right now
     * would fire a sword skill for this motion slot. Kept in this
     * file so the ready glow does not need to touch ClientSetup.
     */
    private static boolean localRouteExists(
            Minecraft mc, SkillTree.MotionSlot slot) {
        Player player = mc.player;
        ItemStack stack = player.getMainHandItem();
        if (stack.getItem() instanceof HammerItem
                || stack.getItem()
                        instanceof ReturningThrowingWeaponItem) {
            return false; // 鍛冶撃 charge / throwing keep their inputs
        }
        if (DualWield.isStarburstPair(player)) {
            return true;
        }
        String id = itemId(stack);
        String path = id.substring(id.indexOf(':') + 1);
        boolean saomod = id.startsWith(SaoMod.MOD_ID + ":");
        if (saomod && "radiant_light".equals(path)) {
            return true;
        }
        if (saomod && "silvary_eternity".equals(path)) {
            // fix397: staff form has no sword skill (X = 記憶解放術,
            // left-click only shows guidance), so no ready glow.
            return SilvaryEternityItem.formOf(stack)
                    != SilvaryEternityItem.Form.STAFF;
        }
        if (saomod && "night_sky_sword".equals(path)) {
            return slot == SkillTree.MotionSlot.SNEAK;
        }
        if (WeaponCategories.isShinkiWithoutSwordSkill(stack)) {
            return false; // fix397: no sword skill, set skills too
        }
        if (setSkillWouldFire(mc, player, slot)) {
            return true;
        }
        if (com.example.saomod.ability.SwordSkill.assigned(stack)
                != null) {
            return true;
        }
        if (saomod && ("macuahuitl".equals(path)
                || "lambent_light".equals(path)
                || "sweep_saber".equals(path)
                || ("liberator_sword".equals(path)
                        && player.getOffhandItem().is(
                                ModSaopItems.LIBERATOR_SHIELD.get())))) {
            return true;
        }
        if (stack.getItem() instanceof GunItem gun
                && gun.gunClass() == GunItem.GunClass.LIGHTBLADE) {
            return true;
        }
        if (saomod) {
            String category = ModSaopItems.CATEGORY.get(path);
            if (category != null) {
                return switch (category) {
                    case "SWORD", "RAPIER", "DAGGER", "KNIFE",
                            "CURVED", "KATANA", "GREATSWORD", "AXE",
                            "LANCE", "SCYTHE" -> true;
                    default -> false;
                };
            }
            return false;
        }
        return Set.of("wooden_sword", "stone_sword", "iron_sword",
                "diamond_sword", "netherite_sword").contains(path);
    }

    /** fix394: local player has a usable set skill for this slot,
     *  so the left-click fires that, not the weapon's own skill. */
    private static boolean setSkillWouldFire(
            Minecraft mc, Player player, SkillTree.MotionSlot slot) {
        if (player != mc.player) {
            return false; // unknown for other players
        }
        com.example.saomod.ability.SwordSkill set =
                SkillClientState.setSkill(slot);
        if (set == null || !(player.isCreative()
                || SkillClientState.isLearned(set))) {
            return false;
        }
        if (set.category
                == com.example.saomod.ability.SwordSkill.Category
                        .DUAL_WIELD) {
            return DualWield.isDualWielding(player)
                    && (player.isCreative()
                            || SkillClientState.hasUnique(
                                    SkillTree.UniqueSkill.DUAL_WIELD));
        }
        return SkillTree.canUseWithHeld(player, set);
    }

    /** fix394: other players' set skill / cooldown are not synced,
     *  so approximate from motion + weapon route (mirrors the
     *  weapon-side half of ClientSetup.motionSkillSlot). */
    private static boolean otherPlayerReady(
            Player player, SkillTree.MotionSlot slot) {
        ItemStack stack = player.getMainHandItem();
        String id = itemId(stack);
        String path = id.substring(id.indexOf(':') + 1);
        if (path.equals("night_sky_sword")) {
            return slot == SkillTree.MotionSlot.SNEAK;
        }
        if (path.equals("silvary_eternity")) {
            return SilvaryEternityItem.formOf(stack)
                    != SilvaryEternityItem.Form.STAFF;
        }
        if (WeaponCategories.isShinkiWithoutSwordSkill(stack)) {
            return false; // fix397: 神器 without a sword skill
        }
        String category = ModSaopItems.CATEGORY.get(path);
        if (category != null) {
            return switch (category) {
                case "SWORD", "RAPIER", "DAGGER", "KNIFE", "CURVED",
                        "KATANA", "GREATSWORD", "AXE", "LANCE",
                        "SCYTHE" -> true;
                default -> false; // HAMMER keeps its charge input
            };
        }
        // ラディアント・ライト / 光剣 / バニラ剣 / ユニーク剣 etc.:
        // chargeGlows already encodes which of these have a skill.
        return chargeGlows(stack);
    }

    // ------------------------------------------------------------ colour

    /** Hand-picked colours for ラディアント・ライト (the only glowing
     *  神器, fix140) / ユニーク weapons whose sampled colour would
     *  misread (black blades sample blue-grey fringe). */
    private static final Map<String, Integer> COLOR_OVERRIDES = Map.ofEntries(
            // fix403: ラディアント・ライトだけ淡いピンク発光
            // （旧: 金 0xFFC94D）。インベントリ発光も同色。
            Map.entry("radiant_light", 0xFFB9D9),
            // エリュシデータ glows black (fix140), not purple.
            Map.entry("elucidator", 0x000000),
            Map.entry("dark_repulser", 0x2EE6C8),
            Map.entry("lambent_light", 0x7DFFB0),
            Map.entry("sweep_saber", 0x66FF99),
            Map.entry("mate_chopper", 0xFF2244),
            // fix400: エクスキャリバーは金の聖剣色で光る.
            Map.entry("excalibur", 0xFFC93E),
            // fix407: ギルティソーンは暗赤の棘色で光る.
            Map.entry("guilty_thorn", 0xC72C4A),
            // fix414: An Incarnate of the Radius は淡い水色で光る.
            Map.entry("an_incarnate_of_the_radius", 0xBFEFFF),
            Map.entry("muramasa_f9_pink", 0xFF4DD8),
            Map.entry("nosada_n2", 0x4DD8FF));

    // Package-private: fix248 inventory glow reuses the colour.
    static int colorFor(ItemStack stack) {
        String id = itemId(stack);
        String path = id.substring(id.indexOf(':') + 1);
        Integer override = COLOR_OVERRIDES.get(path);
        if (override != null) {
            return override;
        }
        return COLOR_CACHE.computeIfAbsent(id,
                key -> sampleColor(id, path));
    }

    /** Dominant saturated hue of the held (else icon) texture,
     *  boosted to a glowing version of itself. Falls back to a
     *  material colour, then pale skill-blue. */
    private static int sampleColor(String id, String path) {
        String namespace = id.substring(0, id.indexOf(':'));
        Minecraft mc = Minecraft.getInstance();
        for (String suffix : new String[] {"_held", ""}) {
            ResourceLocation tex = new ResourceLocation(namespace,
                    "textures/item/" + path + suffix + ".png");
            try {
                java.util.Optional<Resource> resource =
                        mc.getResourceManager().getResource(tex);
                if (resource.isEmpty()) {
                    continue;
                }
                try (InputStream in = resource.get().open();
                     NativeImage image = NativeImage.read(in)) {
                    int color = dominantColor(image);
                    if (color != -1) {
                        return color;
                    }
                }
            } catch (Exception ignored) {
                // Missing/unreadable texture: try the next candidate.
            }
        }
        if (path.contains("wooden") || path.contains("bronze")) {
            return 0xFF9A3C;
        }
        if (path.contains("diamond")) {
            return 0x4FF2E0;
        }
        if (path.contains("netherite")) {
            return 0xFF6A4D;
        }
        if (path.contains("gold")) {
            return 0xFFD94D;
        }
        if (path.contains("stone")) {
            return 0xB8C4CC;
        }
        return 0x9FD8FF;
    }

    /** @return boosted dominant colour, or -1 if the texture has no
     *  saturated pixels worth sampling (plain grey steel etc.). */
    private static int dominantColor(NativeImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        int step = Math.max(1, Math.max(w, h) / 160);
        double[] bins = new double[24];
        // First pass: hue histogram weighted by saturation x value.
        for (int y = 0; y < h; y += step) {
            for (int x = 0; x < w; x += step) {
                int px = image.getPixelRGBA(x, y); // ABGR
                if ((px >>> 24) < 200) {
                    continue;
                }
                int r = px & 0xFF;
                int g = (px >> 8) & 0xFF;
                int b = (px >> 16) & 0xFF;
                float[] hsv = rgbToHsv(r, g, b);
                if (hsv[1] < 0.25F || hsv[2] < 0.15F) {
                    continue;
                }
                bins[(int) (hsv[0] * 24) % 24] += hsv[1] * hsv[2];
            }
        }
        int best = -1;
        double bestWeight = 0.0;
        for (int i = 0; i < 24; i++) {
            double smoothed = bins[(i + 23) % 24] + 2 * bins[i]
                    + bins[(i + 1) % 24];
            if (smoothed > bestWeight) {
                bestWeight = smoothed;
                best = i;
            }
        }
        if (best < 0 || bestWeight < 2.0) {
            return -1;
        }
        float center = (best + 0.5F) / 24.0F;
        double sr = 0, sg = 0, sb = 0, sw = 0;
        for (int y = 0; y < h; y += step) {
            for (int x = 0; x < w; x += step) {
                int px = image.getPixelRGBA(x, y);
                if ((px >>> 24) < 200) {
                    continue;
                }
                int r = px & 0xFF;
                int g = (px >> 8) & 0xFF;
                int b = (px >> 16) & 0xFF;
                float[] hsv = rgbToHsv(r, g, b);
                if (hsv[1] < 0.25F || hsv[2] < 0.15F) {
                    continue;
                }
                float d = Math.abs(hsv[0] - center);
                d = Math.min(d, 1.0F - d);
                if (d >= 1.0F / 16.0F) {
                    continue;
                }
                double weight = hsv[1] * hsv[2];
                sr += r * weight;
                sg += g * weight;
                sb += b * weight;
                sw += weight;
            }
        }
        if (sw <= 0) {
            return -1;
        }
        float[] hsv = rgbToHsv((int) (sr / sw), (int) (sg / sw),
                (int) (sb / sw));
        return hsvToRgb(hsv[0], Math.max(hsv[1], 0.65F), 1.0F);
    }

    private static float[] rgbToHsv(int r, int g, int b) {
        float rf = r / 255.0F, gf = g / 255.0F, bf = b / 255.0F;
        float max = Math.max(rf, Math.max(gf, bf));
        float min = Math.min(rf, Math.min(gf, bf));
        float d = max - min;
        float hue = 0.0F;
        if (d > 0.0001F) {
            if (max == rf) {
                hue = ((gf - bf) / d) % 6.0F;
            } else if (max == gf) {
                hue = (bf - rf) / d + 2.0F;
            } else {
                hue = (rf - gf) / d + 4.0F;
            }
            hue /= 6.0F;
            if (hue < 0) {
                hue += 1.0F;
            }
        }
        float sat = max <= 0.0001F ? 0.0F : d / max;
        return new float[] {hue, sat, max};
    }

    private static int hsvToRgb(float h, float s, float v) {
        float c = v * s;
        float x = c * (1.0F - Math.abs((h * 6.0F) % 2.0F - 1.0F));
        float m = v - c;
        float r, g, b;
        int sector = (int) (h * 6.0F) % 6;
        switch (sector) {
            case 0 -> { r = c; g = x; b = 0; }
            case 1 -> { r = x; g = c; b = 0; }
            case 2 -> { r = 0; g = c; b = x; }
            case 3 -> { r = 0; g = x; b = c; }
            case 4 -> { r = x; g = 0; b = c; }
            default -> { r = c; g = 0; b = x; }
        }
        return ((int) ((r + m) * 255) << 16)
                | ((int) ((g + m) * 255) << 8)
                | (int) ((b + m) * 255);
    }

    private static int scaleColor(int rgb, float factor) {
        int r = Math.min(255, (int) (((rgb >> 16) & 0xFF) * factor));
        int g = Math.min(255, (int) (((rgb >> 8) & 0xFF) * factor));
        int b = Math.min(255, (int) ((rgb & 0xFF) * factor));
        return (r << 16) | (g << 8) | b;
    }

    private static int mixWhite(int rgb, float amount) {
        int r = (int) (((rgb >> 16) & 0xFF) * (1 - amount) + 255 * amount);
        int g = (int) (((rgb >> 8) & 0xFF) * (1 - amount) + 255 * amount);
        int b = (int) ((rgb & 0xFF) * (1 - amount) + 255 * amount);
        return (r << 16) | (g << 8) | b;
    }

    private static int lerpColor(int from, int to, float amount) {
        int r = (int) (((from >> 16) & 0xFF) * (1 - amount)
                + ((to >> 16) & 0xFF) * amount);
        int g = (int) (((from >> 8) & 0xFF) * (1 - amount)
                + ((to >> 8) & 0xFF) * amount);
        int b = (int) ((from & 0xFF) * (1 - amount)
                + (to & 0xFF) * amount);
        return (r << 16) | (g << 8) | b;
    }

    /** fix403: ラディアント・ライト判定（淡いピンク発光＋
     *  白いオーラはこの武器だけ）。 */
    private static boolean isRadiant(ItemStack stack) {
        String id = itemId(stack);
        return id.equals(SaoMod.MOD_ID + ":radiant_light");
    }

    // ------------------------------------------------------------ render

    /** fix484: normal offsets (pose-space units) replacing the old
     *  silhouette enlargement. The core sits a hair in front of the
     *  vanilla blade underneath (third person) so the same-size
     *  glow does not z-fight it; the flat underlay sits behind the
     *  core on camera-facing faces but its side faces protrude a
     *  little further, which reads as an edge light without the
     *  sword itself growing. */
    private static final float CORE_OFFSET = 0.0030F;
    private static final float HALO_FACE_OFFSET = 0.0012F;
    private static final float HALO_EDGE_OFFSET = 0.0070F;

    /** Buffer wrapper forcing flat colour + full-bright light. */
    private record FlatBuffers(MultiBufferSource delegate, int rgb,
                               float viewX, float viewY, float viewZ)
            implements MultiBufferSource {
        @Override
        public VertexConsumer getBuffer(RenderType type) {
            return new FlatConsumer(delegate.getBuffer(type), rgb,
                    viewX, viewY, viewZ);
        }
    }

    /** Buffer wrapper keeping the texture, multiplying vertex colour
     *  by a tint and forcing full-bright light (fix143, fix484: now
     *  every glowing weapon). The model detail stays readable; the
     *  tint carries the glow colour. */
    private record TintBuffers(MultiBufferSource delegate, int rgb)
            implements MultiBufferSource {
        @Override
        public VertexConsumer getBuffer(RenderType type) {
            return new TintConsumer(delegate.getBuffer(type), rgb);
        }
    }

    /** fix484: one vertex is buffered until endVertex so it can be
     *  nudged along its face normal (the normal arrives after the
     *  position in the VertexConsumer call order). Attribute order
     *  on emission is the standard one ItemRenderer uses. */
    private abstract static class GlowConsumer
            implements VertexConsumer {
        private final VertexConsumer delegate;
        private final float faceOffset;
        private final float edgeOffset;
        private final float viewX, viewY, viewZ;

        private double x, y, z;
        private boolean hasVertex, hasColor, hasUv, hasOverlay;
        private boolean hasUv2, hasNormal;
        private int cr, cg, cb, ca;
        private float u, v;
        private float nx, ny, nz;

        GlowConsumer(VertexConsumer delegate, float faceOffset,
                     float edgeOffset, float viewX, float viewY,
                     float viewZ) {
            this.delegate = delegate;
            this.faceOffset = faceOffset;
            this.edgeOffset = edgeOffset;
            double len = Math.sqrt(viewX * viewX + viewY * viewY
                    + viewZ * viewZ);
            if (len > 1.0E-6) {
                this.viewX = (float) (viewX / len);
                this.viewY = (float) (viewY / len);
                this.viewZ = (float) (viewZ / len);
            } else {
                this.viewX = 0.0F;
                this.viewY = 0.0F;
                this.viewZ = 1.0F;
            }
        }

        /** Map one vertex colour to the glow colour, packed ARGB. */
        abstract int mapColor(int red, int green, int blue, int alpha);

        @Override
        public VertexConsumer vertex(double vx, double vy, double vz) {
            x = vx;
            y = vy;
            z = vz;
            hasVertex = true;
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue,
                                    int alpha) {
            int packed = mapColor(red, green, blue, alpha);
            ca = (packed >>> 24) & 0xFF;
            cr = (packed >> 16) & 0xFF;
            cg = (packed >> 8) & 0xFF;
            cb = packed & 0xFF;
            hasColor = true;
            return this;
        }

        @Override
        public VertexConsumer uv(float uu, float vv) {
            u = uu;
            v = vv;
            hasUv = true;
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int ou, int ov) {
            hasOverlay = true; // emitted as NO_OVERLAY
            return this;
        }

        @Override
        public VertexConsumer uv2(int lu, int lv) {
            hasUv2 = true; // emitted full-bright
            return this;
        }

        @Override
        public VertexConsumer normal(float nnx, float nny, float nnz) {
            nx = nnx;
            ny = nny;
            nz = nnz;
            hasNormal = true;
            return this;
        }

        @Override
        public void endVertex() {
            if (!hasVertex) {
                return;
            }
            double ox = 0.0, oy = 0.0, oz = 0.0;
            if (hasNormal) {
                double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
                if (len > 1.0E-6) {
                    double ux = nx / len, uy = ny / len, uz = nz / len;
                    // Camera-facing faces (facing > 0) always stay
                    // behind the core: faceOffset < CORE_OFFSET, so
                    // the flat underlay can never cover the textured
                    // core, even at oblique angles. Only side/back
                    // faces (facing <= 0) ramp out to edgeOffset,
                    // protruding past the core as the edge light.
                    // The view direction is fixed per hand, so every
                    // vertex of a face moves by the same amount.
                    double facing = ux * viewX + uy * viewY
                            + uz * viewZ;
                    double t = Math.max(0.0, Math.min(1.0,
                            -facing / 0.3));
                    t = t * t * (3.0 - 2.0 * t);
                    double offset = faceOffset
                            + (edgeOffset - faceOffset) * t;
                    ox = ux * offset;
                    oy = uy * offset;
                    oz = uz * offset;
                }
            }
            delegate.vertex(x + ox, y + oy, z + oz);
            if (hasColor) {
                delegate.color(cr, cg, cb, ca);
            }
            if (hasUv) {
                delegate.uv(u, v);
            }
            if (hasOverlay) {
                delegate.overlayCoords(OverlayTexture.NO_OVERLAY);
            }
            if (hasUv2) {
                delegate.uv2(0xF0, 0xF0); // full-bright
            }
            if (hasNormal) {
                delegate.normal(nx, ny, nz);
            }
            delegate.endVertex();
            hasVertex = hasColor = hasUv = hasOverlay = false;
            hasUv2 = hasNormal = false;
        }

        @Override
        public void defaultColor(int red, int green, int blue,
                                 int alpha) {
            int packed = mapColor(red, green, blue, alpha);
            delegate.defaultColor((packed >> 16) & 0xFF,
                    (packed >> 8) & 0xFF, packed & 0xFF,
                    (packed >>> 24) & 0xFF);
        }

        @Override
        public void unsetDefaultColor() {
            delegate.unsetDefaultColor();
        }
    }

    private static final class FlatConsumer extends GlowConsumer {
        private final int r, g, b;

        FlatConsumer(VertexConsumer delegate, int rgb,
                     float viewX, float viewY, float viewZ) {
            super(delegate, HALO_FACE_OFFSET, HALO_EDGE_OFFSET,
                    viewX, viewY, viewZ);
            this.r = (rgb >> 16) & 0xFF;
            this.g = (rgb >> 8) & 0xFF;
            this.b = rgb & 0xFF;
        }

        @Override
        int mapColor(int red, int green, int blue, int alpha) {
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        }
    }

    private static final class TintConsumer extends GlowConsumer {
        private final int r, g, b;

        TintConsumer(VertexConsumer delegate, int rgb) {
            // Core: same offset on every face, in front of both the
            // vanilla blade and the flat underlay's facing faces.
            super(delegate, CORE_OFFSET, CORE_OFFSET, 0.0F, 0.0F, 1.0F);
            this.r = (rgb >> 16) & 0xFF;
            this.g = (rgb >> 8) & 0xFF;
            this.b = rgb & 0xFF;
        }

        @Override
        int mapColor(int red, int green, int blue, int alpha) {
            return (alpha << 24) | ((red * r / 255) << 16)
                    | ((green * g / 255) << 8) | (blue * b / 255);
        }
    }

    /** fix484: render the held model at exactly its held size
     *  (1.00x, no silhouette enlargement): a flat glow-colour
     *  underlay for the edge light, then the original texture
     *  full-bright and tinted toward the glow colour for every
     *  weapon (fix143 was unique/radiant only). The radiant white
     *  aura no longer swells; its gathering motes stay. */
    private static void renderGlowItem(Minecraft mc, LivingEntity entity,
                                       ItemStack stack,
                                       ItemDisplayContext context,
                                       boolean leftHand, PoseStack pose,
                                       MultiBufferSource buffers,
                                       int packedLight, float intensity) {
        ItemStack copy = stack.copy();
        if (copy.hasTag()) {
            // No enchantment foil over the glow.
            copy.getTag().remove("Enchantments");
            copy.getTag().remove("StoredEnchantments");
        }
        int base = colorFor(stack);
        float brightness = 0.45F + 0.55F * intensity;
        // fix403: ラディアント・ライトは白いオーラ -- 下地は
        // 淡いピンクを白へ寄せる（fix484: 膨張は廃止、同サイズ）。
        boolean radiant = isRadiant(stack);
        int halo = radiant
                ? scaleColor(mixWhite(base, 0.72F), brightness)
                : scaleColor(base, brightness * 0.85F);
        // Direction to the camera in pose space, fixed per hand:
        // the pose translation is the hand's camera-relative
        // position (first person view space / third person entity
        // space alike), so the camera lies along -translation.
        org.joml.Matrix4f matrix = pose.last().pose();
        float viewX = -matrix.m30();
        float viewY = -matrix.m31();
        float viewZ = -matrix.m32();
        mc.getItemRenderer().renderStatic(entity, copy, context, leftHand,
                pose, new FlatBuffers(buffers, halo, viewX, viewY,
                        viewZ),
                entity.level(), packedLight,
                OverlayTexture.NO_OVERLAY, entity.getId());
        // Original texture, full-bright, tinted toward the glow
        // colour. Tint fades with intensity, so the end of the
        // skill is the texture settling back to normal. Black
        // （エリュシデータ) tints toward dark grey over its black
        // underlay: detail stays, the aura reads black.
        // fix403: ラディアントは淡いピンクが読めるよう
        // 色寄せを少し強くする。
        int tint = radiant
                ? lerpColor(0xFFFFFF, mixWhite(base, 0.10F),
                        0.55F * intensity)
                : lerpColor(0xFFFFFF, mixWhite(base, 0.25F),
                        0.50F * intensity);
        mc.getItemRenderer().renderStatic(entity, copy, context, leftHand,
                pose, new TintBuffers(buffers, tint), entity.level(),
                packedLight, OverlayTexture.NO_OVERLAY, entity.getId());
    }

    // ------------------------------------------------------- first person

    /**
     * Replace the vanilla first-person item with the glowing one.
     * Runs last (LOWEST) so pose changes from earlier listeners
     * (gun arms, etc.) are already in the stack; the vanilla
     * arm/use transforms are then replicated exactly for the two
     * branches a glowing weapon can be in: BOW use-anim (the charge
     * pose every sword skill uses) and the normal swing/idle pose.
     * Other use-anims (block, spear throw) are left vanilla.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.player.isScoping()
                || event.getItemStack().isEmpty()) {
            return;
        }
        checkLevel(mc);
        float intensity = intensity(mc, mc.player, event.getHand());
        if (intensity < 0) {
            return;
        }
        boolean mainHand = event.getHand() == InteractionHand.MAIN_HAND;
        HumanoidArm arm = mainHand ? mc.player.getMainArm()
                : mc.player.getMainArm().getOpposite();
        boolean using = mc.player.isUsingItem()
                && mc.player.getUsedItemHand() == event.getHand();
        if (using && event.getItemStack().getUseAnimation()
                != net.minecraft.world.item.UseAnim.BOW) {
            return; // block / spear / eat poses stay vanilla
        }
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        if (using) {
            applyBowChargeTransform(mc, pose, arm, event);
        } else {
            applySwingTransform(pose, arm, event);
        }
        renderGlowItem(mc, mc.player, event.getItemStack(),
                arm == HumanoidArm.RIGHT
                        ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                        : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                arm == HumanoidArm.LEFT, pose,
                event.getMultiBufferSource(), event.getPackedLight(),
                intensity);
        pose.popPose();
        event.setCanceled(true);
    }

    private static void applyItemArmTransform(PoseStack pose,
                                              HumanoidArm arm,
                                              float equipProgress) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(side * 0.56F, -0.52F + equipProgress * -0.6F,
                -0.72F);
    }

    /** Vanilla BOW use-anim first-person transform (the charge pose). */
    private static void applyBowChargeTransform(Minecraft mc, PoseStack pose,
                                                HumanoidArm arm,
                                                RenderHandEvent event) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        applyItemArmTransform(pose, arm, event.getEquipProgress());
        pose.translate(side * -0.2785682F, 0.18344387F, 0.15731531F);
        pose.mulPose(Axis.XP.rotationDegrees(-13.935F));
        pose.mulPose(Axis.YP.rotationDegrees(side * 35.3F));
        pose.mulPose(Axis.ZP.rotationDegrees(side * -9.785F));
        ItemStack stack = event.getItemStack();
        float used = stack.getUseDuration()
                - (mc.player.getUseItemRemainingTicks()
                        - event.getPartialTick() + 1.0F);
        float pull = used / 20.0F;
        pull = (pull * pull + pull * 2.0F) / 3.0F;
        if (pull > 1.0F) {
            pull = 1.0F;
        }
        if (pull > 0.1F) {
            float shake = Mth.sin((used - 0.1F) * 1.3F) * (pull - 0.1F);
            pose.translate(0.0F, shake * 0.004F, 0.0F);
        }
        pose.translate(0.0F, 0.0F, pull * 0.04F);
        pose.scale(1.0F, 1.0F, 1.0F + pull * 0.2F);
        pose.mulPose(Axis.YN.rotationDegrees(side * 45.0F));
    }

    /** Vanilla idle/swing first-person transform. */
    private static void applySwingTransform(PoseStack pose, HumanoidArm arm,
                                            RenderHandEvent event) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float swing = event.getSwingProgress();
        float f = -0.4F * Mth.sin(Mth.sqrt(swing) * (float) Math.PI);
        float g = 0.2F * Mth.sin(Mth.sqrt(swing) * (float) (Math.PI * 2));
        float h = -0.2F * Mth.sin(swing * (float) Math.PI);
        pose.translate(side * f, g, h);
        applyItemArmTransform(pose, arm, event.getEquipProgress());
        // applyItemArmAttackTransform
        float f1 = Mth.sin(swing * swing * (float) Math.PI);
        pose.mulPose(Axis.YP.rotationDegrees(side * (45.0F + f1 * -20.0F)));
        float f2 = Mth.sin(Mth.sqrt(swing) * (float) Math.PI);
        pose.mulPose(Axis.ZP.rotationDegrees(side * f2 * -20.0F));
        pose.mulPose(Axis.XP.rotationDegrees(f2 * -80.0F));
        pose.mulPose(Axis.YP.rotationDegrees(side * -45.0F));
    }

    // ------------------------------------------------------- third person

    /**
     * Re-render the glowing blade over the vanilla one for every
     * player (self in third person and everyone else in
     * multiplayer), replicating the LivingEntityRenderer +
     * ItemInHandLayer transform. The model arm pose is whatever
     * setupAnim left behind this frame, so the glow follows the
     * charge pose, swings and lunges exactly. Same size as the
     * vanilla blade (fix484); a tiny normal offset in the buffer
     * wrappers keeps it from z-fighting the blade underneath.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderLivingPost(
            RenderLivingEvent.Post<?, ?> event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null
                || !(event.getEntity() instanceof Player player)
                || !player.isAlive() || player.isSpectator()
                || player.isSwimming() || player.isFallFlying()
                || player.isSleeping() || player.isPassenger()
                || player.isAutoSpinAttack()
                || !(event.getRenderer().getModel()
                        instanceof ArmedModel armed)) {
            return;
        }
        checkLevel(mc);
        float mainIntensity = intensity(mc, player,
                InteractionHand.MAIN_HAND);
        float offIntensity = intensity(mc, player,
                InteractionHand.OFF_HAND);
        if (mainIntensity < 0 && offIntensity < 0) {
            return;
        }
        float partial = event.getPartialTick();
        // The event pose is already translated to the entity origin
        // (camera-relative) by EntityRenderDispatcher; only the
        // LivingEntityRenderer model transform needs replicating.
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        float yaw = Mth.rotLerp(partial, player.yBodyRotO,
                player.yBodyRot);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        pose.scale(-1.0F, -1.0F, 1.0F);
        pose.scale(0.9375F, 0.9375F, 0.9375F);
        pose.translate(0.0F, -1.501F, 0.0F);
        if (mainIntensity >= 0) {
            renderHandGlow(mc, player, InteractionHand.MAIN_HAND, armed,
                    pose, event, mainIntensity);
        }
        if (offIntensity >= 0) {
            renderHandGlow(mc, player, InteractionHand.OFF_HAND, armed,
                    pose, event, offIntensity);
        }
        pose.popPose();
    }

    private static void renderHandGlow(Minecraft mc, Player player,
                                       InteractionHand hand,
                                       ArmedModel armed, PoseStack pose,
                                       RenderLivingEvent.Post<?, ?> event,
                                       float intensity) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty()) {
            return;
        }
        HumanoidArm arm = hand == InteractionHand.MAIN_HAND
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
        boolean left = arm == HumanoidArm.LEFT;
        pose.pushPose();
        armed.translateToHand(arm, pose);
        pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        pose.translate((left ? -1.0F : 1.0F) / 16.0F, 0.125F, -0.625F);
        renderGlowItem(mc, player, stack,
                left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                        : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                left, pose, event.getMultiBufferSource(),
                event.getPackedLight(), intensity);
        pose.popPose();
    }
}
