package com.example.saomod.client;

import com.example.saomod.equipment.EquipmentData;
import com.example.saomod.item.GunItem;
import com.example.saomod.item.GunOptic;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * fix476: draws the fitted optic as boxes on the held gun model
 * (first / third person), so attaching a sight visibly changes
 * the gun and removing it returns to iron sights. The eleven
 * guns with a baked-in scope swap to their {@code _3d_iron}
 * model while no optic is fitted (ClientSetup iron_sight
 * predicate); with an optic fitted their baked scope shows and
 * this overlay is skipped for them to avoid a double scope --
 * except Hécate II, whose fixed digital scope is the baked one.
 *
 * <p>Called from GunItemRendererMixin at renderStatic RETURN:
 * the pose stack there is hand-local (before the model's display
 * transform), so the baked model's display transform for the
 * context is applied here and the boxes are drawn in model
 * space (0..16, stock at x=0, muzzle at x=16, up +y, thickness
 * centred on z=8 -- the space every {@code _3d} model uses).
 * Tube length grows with magnification, like the preview.
 */
public final class GunOpticRenderer {

    private GunOpticRenderer() {
    }

    private static final ResourceLocation PART_TEXTURE =
            new ResourceLocation("minecraft",
                    "textures/block/white_concrete.png");

    /** Guns whose _3d model already has scope_* elements. */
    private static boolean bakedScope(String id) {
        return switch (id) {
            case "g3a3zf", "hecate_ii", "lee_enfield_no4_mk1t",
                    "m107a1", "m14_ebr", "m24", "m40a3", "msg90",
                    "ptrd1941", "r93_tactical2", "savage_110ba",
                    "vss" -> true;
            default -> false;
        };
    }

    public static void renderOptic(LivingEntity entity, ItemStack stack,
                                   ItemDisplayContext context,
                                   PoseStack poseStack,
                                   MultiBufferSource buffer,
                                   Level level, int light, int overlay,
                                   int seed) {
        if (entity == null || stack == null || stack.isEmpty()
                || !(stack.getItem() instanceof GunItem gun)
                || gun.gunClass() == GunItem.GunClass.LIGHTBLADE
                || (context != ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                        && context
                                != ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                        && context
                                != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                        && context
                                != ItemDisplayContext.THIRD_PERSON_LEFT_HAND)) {
            return;
        }
        GunOptic optic = EquipmentData.optic(stack);
        if (optic == null) {
            return; // iron sights are part of the gun model
        }
        ResourceLocation id = net.minecraft.core.registries
                .BuiltInRegistries.ITEM.getKey(gun);
        if (id != null && bakedScope(id.getPath())) {
            return; // baked scope already shows
        }
        Minecraft mc = Minecraft.getInstance();
        var model = mc.getItemRenderer().getModel(stack, level,
                entity, seed);
        if (model == mc.getModelManager().getMissingModel()) {
            return;
        }
        poseStack.pushPose();
        model.getTransforms().getTransform(context)
                .apply(context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                        || context
                                == ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                        poseStack);
        VertexConsumer vc = buffer.getBuffer(
                RenderType.entityCutoutNoCull(PART_TEXTURE));
        drawOptic(poseStack, vc, gun.gunClass(), optic, light,
                overlay);
        poseStack.popPose();
    }

    /**
     * Rail anchor {centre x, base y} per gun class, read from
     * the fix470 category templates (rail_top / slide element
     * bounds; tools/gen_fix476_scope_ads.py asserts every gun
     * model against this table). The customize screen uses the
     * same anchor for its optic part.
     */
    public static double[] railAnchor(GunItem.GunClass gunClass) {
        return switch (gunClass) {
            case HANDGUN -> new double[] {7.9, 11.4};
            case SMG -> new double[] {7.2, 11.22};
            case ASSAULT_RIFLE, BATTLE_RIFLE ->
                    new double[] {7.8, 11.52};
            case SHOTGUN -> new double[] {6.9, 11.2};
            case SNIPER, ANTIMATERIEL -> new double[] {6.2, 11.15};
            case LMG -> new double[] {7.5, 11.75};
            case GRENADE_LAUNCHER -> new double[] {7.1, 11.32};
            default -> new double[] {7.8, 11.4};
        };
    }

    /** Optic boxes in model space, centred on the rail. */
    private static void drawOptic(PoseStack pose, VertexConsumer vc,
                                  GunItem.GunClass gunClass,
                                  GunOptic optic, int light,
                                  int overlay) {
        int body = 0x2A2E33;
        int dark = 0x1C2024;
        int glass = optic.digitalThreat() ? 0xFF7733 : 0x35B6F2;
        int mag = optic.maxMagnification();
        double[] anchor = railAnchor(gunClass);
        double cx = anchor[0];
        double base = anchor[1];
        if (mag <= 1) {
            // 1x: open frame sight (HCOG / holo / digital).
            box(pose, vc, cx - 0.8, base, 7.4, cx + 0.8,
                    base + 0.5, 8.6, body, light, overlay);
            box(pose, vc, cx - 0.7, base + 0.5, 7.4, cx - 0.3,
                    base + 2.0, 8.6, body, light, overlay);
            box(pose, vc, cx + 0.3, base + 0.5, 7.4, cx + 0.7,
                    base + 2.0, 8.6, body, light, overlay);
            box(pose, vc, cx - 0.7, base + 1.7, 7.4, cx + 0.7,
                    base + 2.1, 8.6, body, light, overlay);
            box(pose, vc, cx - 0.1, base + 0.6, 7.5, cx + 0.1,
                    base + 1.7, 8.5,
                    optic.digitalThreat() ? 0xFF5533 : 0xE83A30,
                    light, overlay);
            return;
        }
        // Tube scope: length grows with magnification.
        double len = 2.2 + Math.min(2.4, mag * 0.28);
        double x0 = cx - len / 2.0;
        double x1 = cx + len / 2.0;
        double tubeY0 = base + 0.65;
        double tubeY1 = base + 1.35;
        // Mounts.
        box(pose, vc, x0 + 0.4, base, 7.75, x0 + 0.8,
                base + 0.7, 8.25, dark, light, overlay);
        box(pose, vc, x1 - 0.8, base, 7.75, x1 - 0.4,
                base + 0.7, 8.25, dark, light, overlay);
        // Tube + objective bell + ocular + lens + turret.
        box(pose, vc, x0, tubeY0, 7.6, x1, tubeY1, 8.4, body,
                light, overlay);
        box(pose, vc, x1, tubeY0 - 0.2, 7.45, x1 + 0.75,
                tubeY1 + 0.2, 8.55, body, light, overlay);
        box(pose, vc, x1 + 0.75, tubeY0, 7.65, x1 + 0.9, tubeY1,
                8.35, glass, light, overlay);
        box(pose, vc, x0 - 0.55, tubeY0 - 0.1, 7.55, x0,
                tubeY1 + 0.1, 8.45, dark, light, overlay);
        box(pose, vc, cx - 0.3, tubeY1, 7.7, cx + 0.3,
                tubeY1 + 0.6, 8.3, dark, light, overlay);
    }

    /** One shaded box in model space (0..16), mapped the same
     *  way the baked model is (centred on 8, /16). */
    private static void box(PoseStack pose, VertexConsumer vc,
                            double x0, double y0, double z0,
                            double x1, double y1, double z1, int rgb,
                            int light, int overlay) {
        double[][] c = {
                {x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0},
                {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
        int[][] faces = {
                {4, 5, 6, 7}, {1, 0, 3, 2}, {5, 1, 2, 6},
                {0, 4, 7, 3}, {7, 6, 2, 3}, {0, 1, 5, 4}};
        float[][] normals = {
                {0, 0, 1}, {0, 0, -1}, {1, 0, 0},
                {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
        float[] shade = {1.0F, 0.55F, 0.8F, 0.65F, 1.12F, 0.45F};
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        for (int f = 0; f < faces.length; f++) {
            int r = Math.min(255,
                    (int) (((rgb >> 16) & 0xFF) * shade[f]));
            int g = Math.min(255,
                    (int) (((rgb >> 8) & 0xFF) * shade[f]));
            int b = Math.min(255, (int) ((rgb & 0xFF) * shade[f]));
            for (int v : faces[f]) {
                vc.vertex(matrix,
                                (float) (c[v][0] / 16.0 - 0.5),
                                (float) (c[v][1] / 16.0 - 0.5),
                                (float) (c[v][2] / 16.0 - 0.5))
                        .color(r, g, b, 255)
                        .uv(0.5F, 0.5F)
                        .overlayCoords(overlay)
                        .uv2(light)
                        .normal(normal, normals[f][0],
                                normals[f][1], normals[f][2])
                        .endVertex();
            }
        }
    }
}
