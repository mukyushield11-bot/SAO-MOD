package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.ability.CombatManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix88 client side of the built-in combo combat: renders the swing
 * motions the server broadcasts (ComboAnimPacket) in first person
 * (item transform) and third person (arm / body pose), so combo
 * attacks read as slash / backslash / thrust / overhead instead of
 * the vanilla single swing -- the Better Combat feel, without the mod.
 *
 * <p>State is per entity id and self-expires after the swing duration;
 * a level change clears it (entity ids are only meaningful per level).
 *
 * <p>fix105: third person now poses the whole skin (attacking arm,
 * off arm, torso, head, both legs) the way Better Combat does. The
 * correct hook for that is {@code PlayerModel.setupAnim} itself:
 * rotations set in {@code RenderLivingEvent.Pre} are overwritten when
 * the renderer calls setupAnim afterwards (the fix98 problem), and
 * Forge has no post-setupAnim event. Instead of a mixin, the player
 * renderers' model is swapped (AddLayers) for a PlayerModel subclass
 * whose setupAnim runs vanilla first and then applies the combo pose
 * on top -- armor / held-item / cape layers read the parent model
 * dynamically, so they follow the pose. If another mod already
 * replaced the model with its own subclass it is left alone.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class CombatAnimations {

    private CombatAnimations() {}

    private record Anim(long startTick, int durationTicks,
                        boolean mainHand, CombatManager.Motion motion) {}

    private static final Map<Integer, Anim> ANIMS = new HashMap<>();
    private static Object lastLevel;

    /** Called from ComboAnimPacket on the client main thread. */
    public static void start(int entityId, boolean mainHand,
                             int motionOrdinal, int durationTicks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        CombatManager.Motion[] motions = CombatManager.Motion.values();
        CombatManager.Motion motion = motions[
                Math.floorMod(motionOrdinal, motions.length)];
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            ANIMS.clear();
        }
        // fix98: the local player predicts the swing immediately on
        // click (predictLocal); the server echo of the same swing must
        // not restart it, or the motion stutters / looks vanilla.
        Anim existing = ANIMS.get(entityId);
        long nowTick = mc.level.getGameTime();
        if (existing == null || existing.motion != motion
                || existing.mainHand != mainHand
                || nowTick - existing.startTick > existing.durationTicks) {
            ANIMS.put(entityId, new Anim(nowTick,
                    Math.max(3, durationTicks), mainHand, motion));
        }
        // Drive the vanilla swing too: third-person arm motion then
        // shows even if a renderer path re-runs setupAnim after our
        // pose is applied; our pose replaces it when it runs last.
        if (mc.level.getEntity(entityId)
                instanceof net.minecraft.world.entity.LivingEntity living) {
            living.swing(mainHand ? InteractionHand.MAIN_HAND
                    : InteractionHand.OFF_HAND);
        }
    }

    private static Anim current(int entityId, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            ANIMS.clear();
            return null;
        }
        Anim anim = ANIMS.get(entityId);
        if (anim == null || mc.level == null) {
            return null;
        }
        float age = mc.level.getGameTime() - anim.startTick + partialTick;
        if (age < 0 || age > anim.durationTicks) {
            ANIMS.remove(entityId);
            return null;
        }
        return anim;
    }

    /** Swing progress 0..1 with a fast strike and slower recovery. */
    private static float progress(Anim anim, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        float age = mc.level.getGameTime() - anim.startTick + partialTick;
        float t = Mth.clamp(age / anim.durationTicks, 0.0F, 1.0F);
        // Ease-out cubic: most of the travel happens early (the cut),
        // the rest is recovery back toward the guard pose.
        return 1.0F - (float) Math.pow(1.0F - t, 3.0);
    }

    // ------------------------------------------------- local prediction

    private static int predictStep;
    private static long predictLastTick = -100000L;
    private static long predictNextAllowedTick;
    private static boolean predictNextMainHand = true;
    private static CombatManager.Category predictCategory;

    /**
     * fix98: start the local swing the moment the click happens,
     * mirroring the server's step / cooldown logic, instead of waiting
     * for the ComboAnimPacket round-trip (which made the first-person
     * motion start late and read as the vanilla swing). The server
     * packet still arrives and confirms; start() ignores the echo of
     * the same motion. No-op while the predicted swing is recovering,
     * so holding left-click predicts at the same rate the server
     * accepts swings.
     */
    public static void predictLocal() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null
                || !CombatManager.comboActive(mc.player)) {
            return;
        }
        long now = mc.level.getGameTime();
        if (now < predictNextAllowedTick) {
            return;
        }
        boolean dual = com.example.saomod.ability.DualWield
                .isDualWielding(mc.player);
        boolean mainHand = !(dual && !predictNextMainHand);
        net.minecraft.world.item.ItemStack stack = mainHand
                ? mc.player.getMainHandItem()
                : mc.player.getOffhandItem();
        CombatManager.Category category = CombatManager.categoryOf(stack);
        if (category == null) {
            mainHand = true;
            stack = mc.player.getMainHandItem();
            category = CombatManager.categoryOf(stack);
            if (category == null) {
                return;
            }
        }
        float periodTicks = 20.0F / com.example.saomod.ability.DualWield
                .weaponAttackSpeed(stack);
        int comboWindow = Math.max(24, (int) (periodTicks * 3.0F));
        if (predictCategory != category
                || now - predictLastTick > comboWindow) {
            predictStep = 0;
        }
        CombatManager.Motion motion =
                category.combo[predictStep % category.combo.length];
        int duration = Math.max(4, Math.round(periodTicks
                * CombatManager.motionSpeedFactor(motion)));
        predictStep++;
        predictCategory = category;
        predictLastTick = now;
        predictNextAllowedTick = now + duration;
        if (dual) {
            predictNextMainHand = !predictNextMainHand;
        }
        start(mc.player.getId(), mainHand, motion.ordinal(), duration);
    }

    // ------------------------------------------------------- first person

    /** Transform the held item through the swing arc. The vanilla swing
     *  is suppressed client-side (click interception), so this pose is
     *  the whole first-person motion. */
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        Anim anim = current(mc.player.getId(), event.getPartialTick());
        if (anim == null) {
            return;
        }
        boolean mainHand = event.getHand() == InteractionHand.MAIN_HAND;
        if (anim.mainHand != mainHand) {
            return;
        }
        float p = progress(anim, event.getPartialTick());
        // sin envelope: 0 at guard, 1 mid-swing, back to 0 at the end.
        float swing = (float) Math.sin(p * Math.PI);
        float side = mainHand ? 1.0F : -1.0F;
        PoseStack pose = event.getPoseStack();
        switch (anim.motion) {
            case SLASH_RIGHT -> {
                pose.translate(-0.55 * side * swing, 0.08 * swing,
                        -0.15 * swing);
                pose.mulPose(Axis.ZP.rotationDegrees(75.0F * side * swing));
                pose.mulPose(Axis.YP.rotationDegrees(-55.0F * side * swing));
            }
            case SLASH_LEFT -> {
                pose.translate(0.45 * side * swing, -0.05 * swing,
                        -0.15 * swing);
                pose.mulPose(Axis.ZP.rotationDegrees(-75.0F * side * swing));
                pose.mulPose(Axis.YP.rotationDegrees(55.0F * side * swing));
            }
            case THRUST -> {
                pose.translate(-0.18 * side * swing, 0.12 * swing,
                        -0.55 * swing);
                pose.mulPose(Axis.XP.rotationDegrees(-35.0F * swing));
                pose.mulPose(Axis.YP.rotationDegrees(-20.0F * side * swing));
            }
            case OVERHEAD -> {
                pose.translate(-0.1 * side * swing, 0.35 * swing
                        - 0.55 * p, -0.25 * swing);
                pose.mulPose(Axis.XP.rotationDegrees(-110.0F * swing));
            }
            case UPPERCUT -> {
                pose.translate(-0.2 * side * swing, -0.3 * swing
                        + 0.45 * p, -0.2 * swing);
                pose.mulPose(Axis.XP.rotationDegrees(80.0F * swing));
                pose.mulPose(Axis.ZP.rotationDegrees(35.0F * side * swing));
            }
            case SPIN -> {
                pose.translate(-0.3 * side * swing, 0.05 * swing,
                        -0.2 * swing);
                pose.mulPose(Axis.YP.rotationDegrees(-160.0F * side * p));
                pose.mulPose(Axis.ZP.rotationDegrees(60.0F * side * swing));
            }
        }
    }

    // ------------------------------------------------------- third person

    /** fix105: swap the vanilla player models for combo-posing ones.
     *  The renderer model field is found by type (the only
     *  EntityModel-typed field on LivingEntityRenderer), so no SRG
     *  name is hardcoded and it works in dev and production. */
    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : new String[] {"default", "slim"}) {
            PlayerRenderer renderer = event.getSkin(skin);
            if (renderer == null
                    || renderer.getModel().getClass() != PlayerModel.class) {
                continue;
            }
            boolean slim = skin.equals("slim");
            ComboPlayerModel model = new ComboPlayerModel(
                    event.getEntityModels().bakeLayer(
                            slim ? ModelLayers.PLAYER_SLIM
                                    : ModelLayers.PLAYER),
                    slim);
            try {
                for (Field field : LivingEntityRenderer.class
                        .getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers())
                            && net.minecraft.client.model.EntityModel.class
                                    .isAssignableFrom(field.getType())) {
                        field.setAccessible(true);
                        field.set(renderer, model);
                        break;
                    }
                }
            } catch (IllegalAccessException e) {
                // Keep the vanilla model; fix98 body twist still shows.
            }
        }
    }

    /** PlayerModel whose setupAnim adds the combo pose after vanilla. */
    static final class ComboPlayerModel
            extends PlayerModel<AbstractClientPlayer> {
        ComboPlayerModel(ModelPart root, boolean slim) {
            super(root, slim);
        }

        @Override
        public void setupAnim(AbstractClientPlayer entity,
                              float limbSwing, float limbSwingAmount,
                              float ageInTicks, float netHeadYaw,
                              float headPitch) {
            super.setupAnim(entity, limbSwing, limbSwingAmount,
                    ageInTicks, netHeadYaw, headPitch);
            float partial = Mth.clamp(ageInTicks - entity.tickCount,
                    0.0F, 1.0F);
            applyThirdPersonPose(this, entity, partial);
        }
    }

    /**
     * fix105: whole-skin combo pose, Better Combat style. Every step
     * moves the attacking arm through a big arc, counter-swings the
     * off arm, twists and leans the torso, turns the head with the
     * cut, and plants the legs in a lunge stance (front leg bent
     * toward the swing, back leg trailing). {@code p} is the eased
     * strike progress, {@code swing} the sin envelope for lean/dip.
     */
    private static void applyThirdPersonPose(
            PlayerModel<AbstractClientPlayer> model,
            AbstractClientPlayer player, float partialTick) {
        Anim anim = current(player.getId(), partialTick);
        if (anim == null || player.isFallFlying() || player.isSwimming()
                || player.isPassenger() || player.isSleeping()
                || (player.getPose() != Pose.STANDING
                        && player.getPose() != Pose.CROUCHING)) {
            return;
        }
        float p = progress(anim, partialTick);
        float swing = (float) Math.sin(p * Math.PI);
        HumanoidArm attackArm = anim.mainHand ? player.getMainArm()
                : player.getMainArm().getOpposite();
        boolean right = attackArm == HumanoidArm.RIGHT;
        float side = right ? 1.0F : -1.0F;
        ModelPart arm = right ? model.rightArm : model.leftArm;
        ModelPart offArm = right ? model.leftArm : model.rightArm;
        ModelPart frontLeg = right ? model.rightLeg : model.leftLeg;
        ModelPart backLeg = right ? model.leftLeg : model.rightLeg;

        // Lunge stance shared by every step: dip the whole upper body,
        // front leg forward, back leg trailing, feet spread.
        float dip = 1.6F * swing;
        model.body.y += dip;
        model.head.y += dip;
        model.rightArm.y += dip;
        model.leftArm.y += dip;
        frontLeg.xRot = -0.85F * swing;
        backLeg.xRot = 0.65F * swing;
        frontLeg.zRot = 0.18F * side * swing;
        backLeg.zRot = 0.18F * side * swing;
        // Off arm counterbalances behind the back.
        offArm.xRot = 0.85F * swing;
        offArm.yRot = -0.45F * side * swing;
        offArm.zRot = -0.55F * side * swing;

        switch (anim.motion) {
            case SLASH_RIGHT -> {
                // Forehand: wind up high on the attack side, sweep
                // across the body to the opposite hip.
                arm.xRot = Mth.lerp(p, -2.35F, -0.55F);
                arm.yRot = Mth.lerp(p, 1.15F, -1.25F) * side;
                arm.zRot = Mth.lerp(p, 0.85F, -0.35F) * side;
                model.body.yRot += Mth.lerp(p, 0.65F, -0.85F) * side;
                model.body.xRot += 0.38F * swing;
                model.head.yRot += Mth.lerp(p, 0.35F, -0.45F) * side;
                model.head.xRot += 0.22F * swing;
            }
            case SLASH_LEFT -> {
                // Backhand: start crossed low, sweep out and up.
                arm.xRot = Mth.lerp(p, -0.45F, -2.15F);
                arm.yRot = Mth.lerp(p, -1.25F, 1.15F) * side;
                arm.zRot = Mth.lerp(p, -0.45F, 0.95F) * side;
                model.body.yRot += Mth.lerp(p, -0.85F, 0.65F) * side;
                model.body.xRot += 0.30F * swing;
                model.head.yRot += Mth.lerp(p, -0.45F, 0.35F) * side;
                model.head.xRot += 0.15F * swing;
            }
            case THRUST -> {
                // Straight stab: arm locked forward, torso side-on,
                // deep lunge, off arm thrown back.
                arm.xRot = Mth.lerp(p, -0.55F, -1.62F);
                arm.yRot = -0.12F * side * swing;
                arm.zRot = 0.08F * side * swing;
                model.body.yRot += -0.62F * side * swing;
                model.body.xRot += 0.42F * swing;
                model.head.yRot += 0.42F * side * swing;
                model.head.xRot += 0.18F * swing;
                frontLeg.xRot = -1.05F * swing;
                backLeg.xRot = 0.85F * swing;
                offArm.xRot = 1.15F * swing;
            }
            case OVERHEAD -> {
                // Both arms raise overhead, then chop down with the
                // whole torso folding forward.
                arm.xRot = Mth.lerp(p, -3.05F, -0.35F);
                arm.yRot = 0.18F * side * swing;
                arm.zRot = 0.25F * side * swing;
                offArm.xRot = Mth.lerp(p, -2.75F, -0.55F);
                offArm.yRot = -0.18F * side * swing;
                offArm.zRot = -0.25F * side * swing;
                model.body.xRot += Mth.lerp(p, -0.22F, 0.72F) * swing;
                model.body.yRot += -0.25F * side * swing;
                model.head.xRot += Mth.lerp(p, -0.30F, 0.45F) * swing;
            }
            case UPPERCUT -> {
                // Rising slash: arm sweeps from low behind to high,
                // torso arches back, head lifts.
                arm.xRot = Mth.lerp(p, 0.75F, -2.85F);
                arm.yRot = Mth.lerp(p, -0.55F, 0.45F) * side;
                arm.zRot = Mth.lerp(p, -0.25F, 0.65F) * side;
                model.body.yRot += Mth.lerp(p, -0.55F, 0.55F) * side;
                model.body.xRot += Mth.lerp(p, 0.35F, -0.38F) * swing;
                model.head.xRot += Mth.lerp(p, 0.25F, -0.35F) * swing;
                model.head.yRot += Mth.lerp(p, -0.30F, 0.30F) * side;
            }
            case SPIN -> {
                // Full spin finisher: both arms out horizontal, legs
                // split; the entity yaw twist in onRenderLiving
                // carries the rotation, the pose holds the T-shape.
                arm.xRot = -1.45F * swing;
                arm.zRot = 1.35F * side * swing;
                arm.yRot = 0.0F;
                offArm.xRot = -1.45F * swing;
                offArm.zRot = -1.35F * side * swing;
                offArm.yRot = 0.0F;
                model.body.xRot += 0.28F * swing;
                model.head.xRot += 0.20F * swing;
                frontLeg.xRot = -0.55F * swing;
                backLeg.xRot = 0.55F * swing;
                frontLeg.zRot = 0.38F * side * swing;
                backLeg.zRot = 0.38F * side * swing;
            }
        }
        // Skin overlay parts follow their base parts (vanilla copied
        // them in setupAnim before our pose was applied).
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    /** fix98/105: entity-level twist on top of the model pose. The
     *  body yaw the renderer reads is not overwritten by setupAnim,
     *  so twisting it (and the head yaw with it, so the head turns
     *  with the body instead of staying world-locked) rotates the
     *  whole skin; SPIN gets a near-full turn. Originals are
     *  restored in onRenderLivingPost. */
    private static final Map<Integer, float[]> BODY_YAW_BACKUP =
            new HashMap<>();

    public static void onRenderLiving(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) {
            return;
        }
        Anim anim = current(player.getId(), event.getPartialTick());
        if (anim == null) {
            return;
        }
        float p = progress(anim, event.getPartialTick());
        float swing = (float) Math.sin(p * Math.PI);
        float side = anim.mainHand ? 1.0F : -1.0F;
        float twist = switch (anim.motion) {
            case SLASH_RIGHT -> -30.0F * side * swing;
            case SLASH_LEFT -> 30.0F * side * swing;
            case THRUST -> -16.0F * side * swing;
            case OVERHEAD -> -14.0F * side * swing;
            case UPPERCUT -> 20.0F * side * swing;
            case SPIN -> -330.0F * side * p;
        };
        BODY_YAW_BACKUP.put(player.getId(), new float[] {
                player.yBodyRot, player.yBodyRotO,
                player.yHeadRot, player.yHeadRotO});
        player.yBodyRot += twist;
        player.yBodyRotO += twist;
        // Head follows most of the twist (SPIN: all of it).
        float headTwist = anim.motion == CombatManager.Motion.SPIN
                ? twist : twist * 0.65F;
        player.yHeadRot += headTwist;
        player.yHeadRotO += headTwist;
        // Stretch the vanilla arm swing over the combo duration so
        // anything reading swing progress follows the combo step.
        player.swinging = true;
        player.swingingArm = anim.mainHand
                ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        player.swingTime = Math.round(p * 6.0F);
    }

    /** Restore the yaw twisted in onRenderLiving (same frame). */
    public static void onRenderLivingPost(
            RenderLivingEvent.Post<?, ?> event) {
        float[] backup = BODY_YAW_BACKUP.remove(event.getEntity().getId());
        if (backup != null
                && event.getEntity() instanceof AbstractClientPlayer player) {
            player.yBodyRot = backup[0];
            player.yBodyRotO = backup[1];
            player.yHeadRot = backup[2];
            player.yHeadRotO = backup[3];
        }
    }
}
