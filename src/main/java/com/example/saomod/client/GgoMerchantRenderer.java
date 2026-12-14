package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.GgoMerchantEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * fix166: 総督府 GGO merchant renderer — player model with a dark
 * military shopkeeper skin per kind (weapon / ammo / item).
 * fix347: plus the お手伝いロボット.
 * fix361: the robot is no longer a humanoid skin — it is drawn as
 * the reference machine: a white cylindrical body with a front
 * vent, side units and a flared base, dark collar rings, and a
 * translucent blue dome head with a glowing white smile face
 * (vertex-coloured geometry over white concrete, no texture ZIP).
 * The dome turns with the head; the body faces the move direction.
 */
public class GgoMerchantRenderer
        extends HumanoidMobRenderer<GgoMerchantEntity,
                PlayerModel<GgoMerchantEntity>> {

    private static final ResourceLocation[] TEXTURES = {
            new ResourceLocation(SaoMod.MOD_ID,
                    "textures/entity/ggo_merchant_weapon.png"),
            new ResourceLocation(SaoMod.MOD_ID,
                    "textures/entity/ggo_merchant_ammo.png"),
            new ResourceLocation(SaoMod.MOD_ID,
                    "textures/entity/ggo_merchant_item.png"),
            // fix347: お手伝いロボット (fix361: drawn as geometry;
            // this entry only keeps the ordinal lookup total)
            new ResourceLocation(SaoMod.MOD_ID,
                    "textures/entity/ggo_helper_robot.png"),
    };

    private static final ResourceLocation WHITE =
            new ResourceLocation("minecraft",
                    "textures/block/white_concrete.png");

    private static final int FULLBRIGHT = 15728880;

    public GgoMerchantRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(
                context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(GgoMerchantEntity entity) {
        return TEXTURES[entity.kind().ordinal()];
    }

    @Override
    public void render(GgoMerchantEntity entity, float yaw,
                       float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int light) {
        if (entity.kind() != GgoMerchantEntity.Kind.ROBOT) {
            super.render(entity, yaw, partialTick, pose, buffer, light);
            return;
        }
        renderRobot(entity, yaw, partialTick, pose, buffer, light);
        if (shouldShowName(entity)) {
            renderNameTag(entity, entity.getDisplayName(), pose,
                    buffer, light);
        }
    }

    /** fix361: white cylinder body + blue dome smile head. Local
     *  +Z is the front after the -yaw rotation. */
    private void renderRobot(GgoMerchantEntity entity, float yaw,
                             float partialTick, PoseStack pose,
                             MultiBufferSource buffer, int light) {
        boolean hurt = entity.hurtTime > 0 || entity.deathTime > 0;
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
        float time = entity.tickCount + partialTick;
        double speed = entity.getDeltaMovement().horizontalDistance();
        float bob = speed > 0.01
                ? Math.abs(Mth.sin(time * 0.55F)) * 0.03F
                : Mth.sin(time * 0.08F) * 0.008F;

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.translate(0.0F, bob, 0.0F);
        if (entity.deathTime > 0) {
            pose.mulPose(Axis.XP.rotationDegrees(
                    -85.0F * Math.min(1.0F,
                            (entity.deathTime + partialTick) / 19.0F)));
        } else if (speed > 0.01) {
            pose.mulPose(Axis.XP.rotationDegrees(4.0F));
        }

        VertexConsumer vc = buffer.getBuffer(
                RenderType.entityCutoutNoCull(WHITE));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();

        // Flared base skirt + dark bottom ring.
        cylinder(vc, m, n, overlay, light, hurt,
                0.44F, 0.40F, 0.00F, 0.07F, 0x2E3238, 24);
        cylinder(vc, m, n, overlay, light, hurt,
                0.40F, 0.35F, 0.07F, 0.18F, 0xD8DCE2, 24);
        // White cylindrical body, slight taper.
        cylinder(vc, m, n, overlay, light, hurt,
                0.35F, 0.33F, 0.18F, 0.92F, 0xF2F4F7, 24);
        // Vertical panel seams on the body.
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4.0 + i * Math.PI / 2.0;
            float sx = (float) Math.sin(a) * 0.345F;
            float sz = (float) Math.cos(a) * 0.345F;
            box(vc, m, n, overlay, light, hurt,
                    sx - 0.008F, 0.22F, sz - 0.008F,
                    sx + 0.008F, 0.88F, sz + 0.008F, 0xB9C0C9);
        }
        // Side units with button dots (reference: stacked panels).
        for (int side = -1; side <= 1; side += 2) {
            float x0 = side > 0 ? 0.33F : -0.42F;
            float x1 = side > 0 ? 0.42F : -0.33F;
            box(vc, m, n, overlay, light, hurt,
                    x0, 0.20F, -0.11F, x1, 0.58F, 0.11F, 0xC9CED6);
            for (int i = 0; i < 3; i++) {
                float by = 0.30F + i * 0.11F;
                float bx = side > 0 ? 0.425F : -0.425F;
                disc(vc, m, n, overlay, FULLBRIGHT, hurt,
                        bx, by, 0.0F, 0.028F, 0.028F,
                        side > 0 ? 1 : -1, 0, 0x3A4048, 255);
                disc(vc, m, n, overlay, FULLBRIGHT, hurt,
                        bx, by, 0.0F, 0.013F, 0.013F,
                        side > 0 ? 1 : -1, 0,
                        i == 1 ? 0x35E0C8 : 0xE8F4FF, 255);
            }
        }
        // Front oval vent with horizontal slats.
        disc(vc, m, n, overlay, light, hurt,
                0.0F, 0.66F, 0.338F, 0.085F, 0.155F,
                0, 1, 0x59616C, 255);
        disc(vc, m, n, overlay, light, hurt,
                0.0F, 0.66F, 0.344F, 0.068F, 0.138F,
                0, 1, 0xDDE2E9, 255);
        for (int i = 0; i < 6; i++) {
            float sy = 0.56F + i * 0.04F;
            box(vc, m, n, overlay, light, hurt,
                    -0.045F, sy, 0.346F, 0.045F, sy + 0.012F, 0.350F,
                    0x7A838F);
        }
        // Front lower handle / dispenser slot.
        box(vc, m, n, overlay, light, hurt,
                -0.055F, 0.16F, 0.32F, 0.055F, 0.44F, 0.40F, 0x33383F);
        box(vc, m, n, overlay, light, hurt,
                -0.035F, 0.38F, 0.395F, 0.035F, 0.44F, 0.405F, 0x59616C);
        // Dark collar rings under the dome.
        cylinder(vc, m, n, overlay, light, hurt,
                0.40F, 0.40F, 0.92F, 0.97F, 0x3A4048, 24);
        cylinder(vc, m, n, overlay, light, hurt,
                0.42F, 0.42F, 0.97F, 1.01F, 0x59616C, 24);
        cylinder(vc, m, n, overlay, light, hurt,
                0.40F, 0.38F, 1.01F, 1.06F, 0x2E3238, 24);

        // Blue dome head, turning with the head yaw.
        float headYaw = Mth.rotLerp(partialTick,
                entity.yHeadRotO, entity.yHeadRot);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-(headYaw - yaw)));
        Matrix4f dm = pose.last().pose();
        Matrix3f dn = pose.last().normal();
        VertexConsumer dome = buffer.getBuffer(
                RenderType.entityTranslucent(WHITE));
        dome(dome, dm, dn, overlay, hurt);
        // Glowing smile face on the dome front.
        float faceY = 1.24F;
        for (int side = -1; side <= 1; side += 2) {
            disc(dome, dm, dn, overlay, FULLBRIGHT, hurt,
                    side * 0.115F, faceY + 0.07F, 0.315F,
                    0.032F, 0.032F, 0, 1, 0xFFFFFF, 255);
        }
        for (int i = 0; i <= 10; i++) {
            double a = Math.PI * (0.15 + 0.70 * i / 10.0);
            float mx = (float) Math.cos(a) * 0.115F;
            float my = faceY + 0.035F - (float) Math.sin(a) * 0.085F;
            float mz = (float) Math.sqrt(Math.max(0.0F,
                    0.36F * 0.36F - mx * mx
                            - (my - 1.06F) * (my - 1.06F))) + 0.006F;
            disc(dome, dm, dn, overlay, FULLBRIGHT, hurt,
                    mx, my, mz, 0.020F, 0.020F, 0, 1, 0xEAF6FF, 255);
        }
        // Cyan glow patch low on the dome (reference highlight).
        disc(dome, dm, dn, overlay, FULLBRIGHT, hurt,
                -0.10F, 1.13F, 0.335F, 0.085F, 0.038F,
                0, 1, 0x35C8FF, 150);
        pose.popPose();
        pose.popPose();
    }

    /** Hemisphere dome: deep blue at the rim to brighter blue at
     *  the crown, centre y=1.06, radius 0.36. */
    private void dome(VertexConsumer vc, Matrix4f m, Matrix3f n,
                      int overlay, boolean hurt) {
        int rings = 8;
        int segments = 24;
        for (int ring = 0; ring < rings; ring++) {
            double p0 = ring * (Math.PI / 2.0) / rings;
            double p1 = (ring + 1) * (Math.PI / 2.0) / rings;
            float r0 = (float) Math.cos(p0) * 0.36F;
            float r1 = (float) Math.cos(p1) * 0.36F;
            float y0 = 1.06F + (float) Math.sin(p0) * 0.36F;
            float y1 = 1.06F + (float) Math.sin(p1) * 0.36F;
            int colour = lerpColour(0x0B3FA8, 0x1E7BFF,
                    ring / (float) (rings - 1));
            for (int i = 0; i < segments; i++) {
                double a0 = i * Math.PI * 2.0 / segments;
                double a1 = (i + 1) * Math.PI * 2.0 / segments;
                quad(vc, m, n, overlay, FULLBRIGHT, hurt, colour, 228,
                        (float) Math.sin(a0) * r0, y0,
                        (float) Math.cos(a0) * r0,
                        (float) Math.sin(a1) * r0, y0,
                        (float) Math.cos(a1) * r0,
                        (float) Math.sin(a1) * r1, y1,
                        (float) Math.cos(a1) * r1,
                        (float) Math.sin(a0) * r1, y1,
                        (float) Math.cos(a0) * r1,
                        (float) Math.sin((a0 + a1) / 2.0),
                        (float) Math.sin((p0 + p1) / 2.0),
                        (float) Math.cos((a0 + a1) / 2.0));
            }
        }
    }

    private void cylinder(VertexConsumer vc, Matrix4f m, Matrix3f n,
                          int overlay, int light, boolean hurt,
                          float rBottom, float rTop,
                          float y0, float y1, int colour, int segments) {
        for (int i = 0; i < segments; i++) {
            double a0 = i * Math.PI * 2.0 / segments;
            double a1 = (i + 1) * Math.PI * 2.0 / segments;
            // Shade by facing so the cylinder reads round.
            float shade = 0.78F + 0.22F
                    * (float) Math.cos((a0 + a1) / 2.0);
            int shaded = scaleColour(colour, shade);
            quad(vc, m, n, overlay, light, hurt, shaded, 255,
                    (float) Math.sin(a0) * rBottom, y0,
                    (float) Math.cos(a0) * rBottom,
                    (float) Math.sin(a1) * rBottom, y0,
                    (float) Math.cos(a1) * rBottom,
                    (float) Math.sin(a1) * rTop, y1,
                    (float) Math.cos(a1) * rTop,
                    (float) Math.sin(a0) * rTop, y1,
                    (float) Math.cos(a0) * rTop,
                    (float) Math.sin((a0 + a1) / 2.0), 0.0F,
                    (float) Math.cos((a0 + a1) / 2.0));
            // Top cap fan.
            quad(vc, m, n, overlay, light, hurt,
                    scaleColour(colour, 1.05F), 255,
                    0.0F, y1, 0.0F,
                    (float) Math.sin(a0) * rTop, y1,
                    (float) Math.cos(a0) * rTop,
                    (float) Math.sin(a1) * rTop, y1,
                    (float) Math.cos(a1) * rTop,
                    0.0F, y1, 0.0F,
                    0.0F, 1.0F, 0.0F);
        }
    }

    private void box(VertexConsumer vc, Matrix4f m, Matrix3f n,
                     int overlay, int light, boolean hurt,
                     float x0, float y0, float z0,
                     float x1, float y1, float z1, int colour) {
        // front / back
        quad(vc, m, n, overlay, light, hurt, colour, 255,
                x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1,
                0, 0, 1);
        quad(vc, m, n, overlay, light, hurt,
                scaleColour(colour, 0.8F), 255,
                x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0,
                0, 0, -1);
        // sides
        quad(vc, m, n, overlay, light, hurt,
                scaleColour(colour, 0.9F), 255,
                x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1,
                1, 0, 0);
        quad(vc, m, n, overlay, light, hurt,
                scaleColour(colour, 0.9F), 255,
                x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0,
                -1, 0, 0);
        // top / bottom
        quad(vc, m, n, overlay, light, hurt,
                scaleColour(colour, 1.08F), 255,
                x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0,
                0, 1, 0);
        quad(vc, m, n, overlay, light, hurt,
                scaleColour(colour, 0.65F), 255,
                x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1,
                0, -1, 0);
    }

    /** Flat ellipse disc facing +Z (axisZ=1) or ±X (axisX=±1). */
    private void disc(VertexConsumer vc, Matrix4f m, Matrix3f n,
                      int overlay, int light, boolean hurt,
                      float cx, float cy, float cz,
                      float rx, float ry, int axisX, int axisZ,
                      int colour, int alpha) {
        int segments = 16;
        for (int i = 0; i < segments; i++) {
            double a0 = i * Math.PI * 2.0 / segments;
            double a1 = (i + 1) * Math.PI * 2.0 / segments;
            float[] p0 = discPoint(cx, cy, cz, rx, ry, axisX, a0);
            float[] p1 = discPoint(cx, cy, cz, rx, ry, axisX, a1);
            quad(vc, m, n, overlay, light, hurt, colour, alpha,
                    cx, cy, cz,
                    p0[0], p0[1], p0[2],
                    p1[0], p1[1], p1[2],
                    cx, cy, cz,
                    axisX, 0, axisZ);
        }
    }

    private float[] discPoint(float cx, float cy, float cz,
                              float rx, float ry, int axisX, double a) {
        if (axisX != 0) {
            return new float[]{cx,
                    cy + (float) Math.sin(a) * ry,
                    cz + (float) Math.cos(a) * rx * axisX};
        }
        return new float[]{cx + (float) Math.cos(a) * rx,
                cy + (float) Math.sin(a) * ry, cz};
    }

    private void quad(VertexConsumer vc, Matrix4f m, Matrix3f n,
                      int overlay, int light, boolean hurt,
                      int colour, int alpha,
                      float x0, float y0, float z0,
                      float x1, float y1, float z1,
                      float x2, float y2, float z2,
                      float x3, float y3, float z3,
                      float nx, float ny, float nz) {
        int r = (colour >> 16) & 255;
        int g = (colour >> 8) & 255;
        int b = colour & 255;
        if (hurt) {
            g = g * 110 / 255;
            b = b * 110 / 255;
        }
        float[][] pts = {{x0, y0, z0}, {x1, y1, z1},
                {x2, y2, z2}, {x3, y3, z3}};
        for (float[] p : pts) {
            vc.vertex(m, p[0], p[1], p[2])
                    .color(r, g, b, alpha)
                    .uv(0.5F, 0.5F)
                    .overlayCoords(overlay)
                    .uv2(light)
                    .normal(n, nx, ny, nz)
                    .endVertex();
        }
    }

    private static int scaleColour(int colour, float f) {
        int r = Math.min(255, (int) (((colour >> 16) & 255) * f));
        int g = Math.min(255, (int) (((colour >> 8) & 255) * f));
        int b = Math.min(255, (int) ((colour & 255) * f));
        return (r << 16) | (g << 8) | b;
    }

    private static int lerpColour(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255)
                + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = (int) (((a >> 8) & 255)
                + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
