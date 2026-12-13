package com.example.saomod.client;

import com.example.saomod.ability.CombatManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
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

    /** fix98: third-person pose. The old version set arm/body
     *  rotations on the model in RenderLivingEvent.Pre, but vanilla
     *  LivingEntityRenderer calls model.setupAnim AFTER the Pre event,
     *  so every rotation was overwritten and third person showed the
     *  plain vanilla swing -- "bettercombatが実装できてないように見える".
     *  What setupAnim does NOT overwrite: the body yaw the renderer
     *  reads from the entity, and the swing progress it derives from
     *  swingTime. So twist yBodyRot into the swing (direction and
     *  amount by motion) and stretch swingTime over the combo
     *  duration; originals are restored in onRenderLivingPost. */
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
            case SLASH_RIGHT -> -38.0F * side * swing;
            case SLASH_LEFT -> 38.0F * side * swing;
            case THRUST -> -14.0F * side * swing;
            case OVERHEAD -> -20.0F * side * swing;
            case UPPERCUT -> 24.0F * side * swing;
            case SPIN -> -160.0F * side * p;
        };
        BODY_YAW_BACKUP.put(player.getId(),
                new float[] {player.yBodyRot, player.yBodyRotO});
        player.yBodyRot += twist;
        player.yBodyRotO += twist;
        // Stretch the vanilla arm swing over the combo duration so the
        // arm follows the combo step instead of finishing in 6 ticks.
        player.swinging = true;
        player.swingingArm = anim.mainHand
                ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        player.swingTime = Math.round(p * 6.0F);
    }

    /** Restore the body yaw twisted in onRenderLiving (same frame). */
    public static void onRenderLivingPost(
            RenderLivingEvent.Post<?, ?> event) {
        float[] backup = BODY_YAW_BACKUP.remove(event.getEntity().getId());
        if (backup != null
                && event.getEntity() instanceof AbstractClientPlayer player) {
            player.yBodyRot = backup[0];
            player.yBodyRotO = backup[1];
        }
    }
}
