package com.example.saomod.client;

import com.example.saomod.ability.CombatManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLivingEvent;

/**
 * fix88 client side of the built-in combo combat: renders the swing
 * motions the server broadcasts (ComboAnimPacket) in first person
 * (item transform) and third person (arm / body pose), so combo
 * attacks read as slash / backslash / thrust / overhead instead of
 * the vanilla single swing -- the Better Combat feel, without the mod.
 *
 * <p>State is per entity id and self-expires after the swing duration;
 * a level change clears it (entity ids are only meaningful per level).
 */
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
        ANIMS.put(entityId, new Anim(mc.level.getGameTime(),
                Math.max(3, durationTicks), mainHand, motion));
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

    /** Pose the swinging arm (and twist the body) for any player the
     *  server told us is mid-combo, including the local player in
     *  third person. Runs after vanilla setupAnim, before rendering,
     *  so these rotations replace the vanilla swing pose. */
    public static void onRenderLiving(RenderLivingEvent.Pre<?, ?> event) {
        // The event bus does not filter by the generic type: every
        // living entity fires this, so check at runtime.
        if (!(event.getEntity() instanceof AbstractClientPlayer player)
                || !(event.getRenderer().getModel()
                        instanceof PlayerModel<?> rawModel)) {
            return;
        }
        @SuppressWarnings("unchecked")
        PlayerModel<AbstractClientPlayer> model =
                (PlayerModel<AbstractClientPlayer>) rawModel;
        Anim anim = current(player.getId(), event.getPartialTick());
        if (anim == null) {
            return;
        }
        float p = progress(anim, event.getPartialTick());
        float swing = (float) Math.sin(p * Math.PI);
        ModelPart arm = anim.mainHand ? model.rightArm : model.leftArm;
        float side = anim.mainHand ? 1.0F : -1.0F;
        // Body twist into the swing, like Better Combat.
        model.body.yRot += side * 0.45F * swing
                * (anim.motion == CombatManager.Motion.SLASH_LEFT
                        ? -1.0F : 1.0F);
        switch (anim.motion) {
            case SLASH_RIGHT -> {
                arm.xRot = -1.5F * swing;
                arm.yRot = -1.1F * side * swing;
                arm.zRot = 0.9F * side * swing;
            }
            case SLASH_LEFT -> {
                arm.xRot = -1.5F * swing;
                arm.yRot = 1.1F * side * swing;
                arm.zRot = -0.9F * side * swing;
            }
            case THRUST -> {
                arm.xRot = -1.65F * swing;
                arm.yRot = -0.25F * side * swing;
                arm.zRot = 0.15F * side * swing;
            }
            case OVERHEAD -> {
                // Raise high, then chop down through the swing.
                arm.xRot = (float) (-2.6F * Math.sin(p * Math.PI * 0.7F)
                        + 1.4F * p);
                arm.zRot = 0.25F * side * swing;
            }
            case UPPERCUT -> {
                arm.xRot = 0.6F * swing - 2.0F * p;
                arm.zRot = 0.7F * side * swing;
            }
            case SPIN -> {
                arm.xRot = -1.57F;
                arm.zRot = side * (1.2F - 2.4F * p);
                model.body.yRot += side * 2.2F * p;
            }
        }
    }
}
