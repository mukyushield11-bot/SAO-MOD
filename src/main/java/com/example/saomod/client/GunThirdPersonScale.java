package com.example.saomod.client;

import com.example.saomod.item.GunItem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * fix475: third-person gun size by state (user-approved preview
 * preview_gun_b_smg_sr_ads.png, "上は基本で" = the upper rows are
 * the base).
 *
 * <ul>
 *   <li>Base (ADS / moving / crouch / prone / air): 70% of the
 *       fix472 plan-C third-person size.</li>
 *   <li>Standing still and not ADS: 100% (the fix472 size itself,
 *       kept in the model JSON so it can be restored exactly).</li>
 *   <li>SMG: a further x0.85 in both states.</li>
 *   <li>SR / anti-materiel: length x1.30 in both states, thickness
 *       unchanged (the earlier plan C: stock/handguard/barrel read
 *       longer, the gun does not get fatter).</li>
 *   <li>Pistols and light blades: unchanged. First person, GUI,
 *       ground and fixed contexts: unchanged.</li>
 * </ul>
 *
 * <p>Applied as a pose-stack scale in front of the model's own
 * display transform (see GunItemRendererMixin), so every skin
 * variant follows without duplicating models. The scale is taken
 * about the grip point: the grip's hand-local position under
 * fix472 is compensated exactly, so the gun grows/shrinks around
 * the hand and never drifts out of it. In hand-local axes the
 * model length (model +x, display rotation y=90) lies along z,
 * thickness along x/y -- hence scale(thickness, thickness, length).
 *
 * <p>Standing &lt;-&gt; base is smoothed per entity (~90 ms time
 * constant) instead of popping when the player stops or starts
 * ADS. State is read from the rendered entity (pose, ground,
 * movement, use item), all of which are synced, so other players
 * show the same sizes in multiplayer.
 */
public final class GunThirdPersonScale {

    private GunThirdPersonScale() {
    }

    /** Base state (ADS / moving): 70% of fix472. */
    static final float BASE = 0.70F;
    /** Standing non-ADS: 100% of fix472. */
    static final float STANDING = 1.00F;
    /** SMG extra factor, both states. */
    static final float SMG_FACTOR = 0.85F;
    /** SR / anti-materiel length-only factor, both states. */
    static final float SR_LENGTH = 1.30F;

    /** Smoothing time constant for standing &lt;-&gt; base. */
    private static final double TAU_MS = 90.0;

    private static final class Blend {
        float value;      // 0 = base, 1 = standing
        long lastNanos;
    }

    private static final Map<LivingEntity, Blend> BLENDS =
            new WeakHashMap<>();
    /** Push/pop bookkeeping for nested renderStatic calls. */
    private static final Deque<Boolean> PUSHED = new ArrayDeque<>();

    /**
     * Grip hand-local position (model units, x is always 0) under
     * fix472, by category. Derived from the fix470 hand point
     * (translation [0, 3.5, -1], category first-person scale, grip
     * element centre); tools/gen_fix475_preview.py asserts every
     * one of the 60 non-pistol models against this table.
     * Returns {y, z}.
     */
    private static float[] gripTarget(String id, GunItem.GunClass cls) {
        switch (id) {
            // Bullpups / forward grips sit further along the gun.
            case "famas":
            case "sar21":
            case "steyr_aug":
                return new float[] {1.355F, 6.920F};
            case "ksg":
            case "uts15":
                return new float[] {1.225F, 7.050F};
            case "p90":
            case "p90_llenn":
                return new float[] {1.832F, 4.800F};
            case "mgl_140":
                return new float[] {1.485F, 4.890F};
            default:
                break;
        }
        return switch (cls) {
            case SMG -> new float[] {1.615F, 4.075F};
            case ASSAULT_RIFLE -> new float[] {1.355F, 4.775F};
            case BATTLE_RIFLE -> new float[] {1.160F, 5.300F};
            case SHOTGUN -> new float[] {1.225F, 5.125F};
            case SNIPER -> new float[] {1.257F, 5.825F};
            case ANTIMATERIEL -> new float[] {1.085F, 6.350F};
            case LMG -> new float[] {1.030F, 5.650F};
            case GRENADE_LAUNCHER -> new float[] {1.485F, 4.890F};
            default -> new float[] {0.0F, 0.0F};
        };
    }

    private static boolean standingStill(LivingEntity entity,
                                         ItemStack stack) {
        if (entity.getPose() != Pose.STANDING || !entity.onGround()) {
            return false;
        }
        if (entity.isUsingItem() && entity.getUseItem() == stack) {
            return false; // ADS is base size
        }
        Vec3 motion = entity.getDeltaMovement();
        double horizontal = Math.sqrt(motion.x * motion.x
                + motion.z * motion.z);
        return horizontal < 0.02
                && entity.walkAnimation.speed() < 0.08F;
    }

    private static float blendFor(LivingEntity entity, float target) {
        long now = System.nanoTime();
        Blend blend = BLENDS.get(entity);
        if (blend == null) {
            blend = new Blend();
            blend.value = target; // first sight: no pop-in animation
            blend.lastNanos = now;
            BLENDS.put(entity, blend);
            return blend.value;
        }
        double dtMs = Math.min(100.0, (now - blend.lastNanos) / 1.0e6);
        blend.lastNanos = now;
        if (dtMs > 0.0) {
            double k = 1.0 - Math.exp(-dtMs / TAU_MS);
            blend.value += (target - blend.value) * (float) k;
            if (Math.abs(target - blend.value) < 0.001F) {
                blend.value = target;
            }
        }
        return blend.value;
    }

    /** Called at ItemRenderer.renderStatic HEAD. */
    public static void begin(LivingEntity entity, ItemStack stack,
                             ItemDisplayContext context,
                             PoseStack poseStack) {
        boolean pushed = false;
        if (entity != null && stack != null && !stack.isEmpty()
                && (context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                        || context
                                == ItemDisplayContext.THIRD_PERSON_LEFT_HAND)
                && stack.getItem() instanceof GunItem gun
                && gun.gunClass() != GunItem.GunClass.HANDGUN
                && gun.gunClass() != GunItem.GunClass.LIGHTBLADE) {
            float target = standingStill(entity, stack) ? 1.0F : 0.0F;
            float blend = blendFor(entity, target);
            float uniform = BASE + (STANDING - BASE) * blend;
            if (gun.gunClass() == GunItem.GunClass.SMG) {
                uniform *= SMG_FACTOR;
            }
            float thickness = uniform;
            float length = uniform;
            if (gun.gunClass() == GunItem.GunClass.SNIPER
                    || gun.gunClass() == GunItem.GunClass.ANTIMATERIEL) {
                length *= SR_LENGTH;
            }
            if (Math.abs(thickness - 1.0F) > 0.0005F
                    || Math.abs(length - 1.0F) > 0.0005F) {
                String id = BuiltInRegistries.ITEM.getKey(gun).getPath();
                float[] grip = gripTarget(id, gun.gunClass());
                poseStack.pushPose();
                // Scale about the grip point, not the hand origin:
                // translate by (1 - s) * grip per axis, then scale.
                poseStack.translate(0.0F,
                        (1.0F - thickness) * grip[0] / 16.0F,
                        (1.0F - length) * grip[1] / 16.0F);
                poseStack.scale(thickness, thickness, length);
                pushed = true;
            }
        }
        PUSHED.push(pushed);
        if (pushed) {
            // Remember which stack to pop: begin/end pairs nest
            // (glow pass re-renders the same gun), so keep the
            // pose stack with the flag via a parallel check in end.
            STACKS.push(poseStack);
        }
    }

    private static final Deque<PoseStack> STACKS = new ArrayDeque<>();

    /** Called at ItemRenderer.renderStatic RETURN. */
    public static void end() {
        Boolean pushed = PUSHED.poll();
        if (pushed != null && pushed) {
            PoseStack poseStack = STACKS.poll();
            if (poseStack != null) {
                poseStack.popPose();
            }
        }
    }
}
