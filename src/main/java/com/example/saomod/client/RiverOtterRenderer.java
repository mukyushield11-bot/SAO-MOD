package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.FieldMobEntity;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * fix278: リバーカワウソ test mob drawn from the user-supplied
 * 1024x1024 texture sheet exactly as supplied. The supplied JPEG
 * was transcoded to PNG with pixel-identical RGB values (Minecraft
 * cannot load JPEG entity textures); no repainting, recolouring,
 * resizing or added eyes. The model is cutout planes whose UVs
 * sample the head / body / leg islands of the sheet, so only the
 * supplied pixels show and the white sheet background is never
 * sampled.
 *
 * Until the texture ZIP is uploaded (sheet missing from the jar) a
 * plain tinted box is drawn instead, like WolfRenderer's fallback.
 */
public class RiverOtterRenderer extends EntityRenderer<FieldMobEntity> {

    private static final ResourceLocation FALLBACK_TEXTURE =
            new ResourceLocation("minecraft", "textures/block/snow.png");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(SaoMod.MOD_ID,
                    "textures/entity/river_otter.png");

    private Boolean sheetPresent;

    public RiverOtterRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.5F;
    }

    @Override
    public ResourceLocation getTextureLocation(FieldMobEntity entity) {
        return TEXTURE;
    }

    /** True once the supplied 1024 sheet is in the jar (ZIP uploaded). */
    private boolean sheetPresent() {
        if (sheetPresent == null) {
            sheetPresent = false;
            try {
                var resource = Minecraft.getInstance()
                        .getResourceManager().getResource(TEXTURE);
                if (resource.isPresent()) {
                    try (var in = resource.get().open();
                         NativeImage image = NativeImage.read(in)) {
                        sheetPresent = image.getWidth() >= 512;
                    }
                }
            } catch (Exception ignored) {
                sheetPresent = false;
            }
        }
        return sheetPresent;
    }

    @Override
    public void render(FieldMobEntity entity, float entityYaw,
                       float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight) {
        float time = entity.tickCount + partialTick;
        float walkPos = entity.walkAnimation.position(partialTick);
        float walkSpeed = Math.min(1.0F,
                entity.walkAnimation.speed(partialTick) * 3.0F);
        float attack = attackCurve(entity, partialTick);
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-entityYaw));
        pose.translate(0.0F,
                Math.abs(Mth.sin(walkPos * 1.8F)) * 0.035F * walkSpeed
                        + Mth.sin(time * 0.06F) * 0.01F,
                attack * 0.14F);
        if (entity.deathTime > 0) {
            pose.mulPose(Axis.XP.rotationDegrees(
                    -85.0F * Math.min(1.0F,
                            (entity.deathTime + partialTick) / 19.0F)));
        }
        if (sheetPresent()) {
            VertexConsumer vc = buffers.getBuffer(RenderType
                    .entityCutoutNoCull(TEXTURE));
            drawOtter(vc, pose, packedLight, overlay,
                    time, walkPos, walkSpeed, attack);
        } else {
            drawPlaceholderBox(entity, pose, buffers, packedLight,
                    overlay);
        }
        pose.popPose();
        super.render(entity, entityYaw, partialTick, pose, buffers,
                packedLight);
    }

    // ---- sheet islands (pixel coords in the supplied 1024 sheet) ----

    /** Head island: top fur column, ears, face, muzzle, chin. */
    private static final float[][] HEAD_UV = {
            {128, 5}, {256, 5}, {258, 132}, {326, 132}, {332, 205},
            {302, 256}, {236, 260}, {228, 272}, {158, 272}, {150, 260},
            {82, 256}, {54, 205}, {58, 132}, {126, 132}};

    private void drawOtter(VertexConsumer vc, PoseStack pose, int light,
                           int overlay, float time, float walkPos,
                           float walkSpeed, float attack) {
        // Body sides: left panel of the sheet on +X, right panel on -X.
        quad(vc, pose, light, overlay,
                0.30F, 0.92F, 0.55F, 0.30F, 0.92F, -0.65F,
                0.30F, 0.38F, -0.65F, 0.30F, 0.38F, 0.55F,
                5, 390, 250, 635, 1, 0, 0);
        quad(vc, pose, light, overlay,
                -0.30F, 0.92F, -0.65F, -0.30F, 0.92F, 0.55F,
                -0.30F, 0.38F, 0.55F, -0.30F, 0.38F, -0.65F,
                775, 390, 1019, 635, -1, 0, 0);
        // Chest (centre armour panel), rear and back (fur panels).
        quad(vc, pose, light, overlay,
                -0.30F, 0.92F, 0.55F, 0.30F, 0.92F, 0.55F,
                0.30F, 0.38F, 0.55F, -0.30F, 0.38F, 0.55F,
                340, 340, 685, 635, 0, 0, 1);
        quad(vc, pose, light, overlay,
                0.30F, 0.92F, -0.65F, -0.30F, 0.92F, -0.65F,
                -0.30F, 0.38F, -0.65F, 0.30F, 0.38F, -0.65F,
                340, 775, 560, 1015, 0, 0, -1);
        quad(vc, pose, light, overlay,
                -0.30F, 0.92F, 0.55F, 0.30F, 0.92F, 0.55F,
                0.30F, 0.92F, -0.65F, -0.30F, 0.92F, -0.65F,
                135, 10, 250, 120, 0, 1, 0);

        // Legs swing in diagonal pairs.
        float swing = Mth.sin(walkPos * 1.8F) * 0.5F * walkSpeed;
        leg(vc, pose, light, overlay, 0.20F, 0.36F, swing);
        leg(vc, pose, light, overlay, -0.20F, 0.36F, -swing);
        leg(vc, pose, light, overlay, 0.20F, -0.44F, -swing);
        leg(vc, pose, light, overlay, -0.20F, -0.44F, swing);

        // Tail: fur panel angled back and down, wagging sideways.
        pose.pushPose();
        pose.translate(0.0F, 0.58F, -0.62F);
        pose.mulPose(Axis.YP.rotationDegrees(
                Mth.sin(time * 0.16F) * 12.0F));
        quad(vc, pose, light, overlay,
                -0.14F, 0.0F, 0.0F, 0.14F, 0.0F, 0.0F,
                0.09F, -0.40F, -0.52F, -0.09F, -0.40F, -0.52F,
                360, 780, 540, 890, 0, 1, 0);
        quad(vc, pose, light, overlay,
                0.14F, -0.04F, 0.0F, -0.14F, -0.04F, 0.0F,
                -0.09F, -0.44F, -0.52F, 0.09F, -0.44F, -0.52F,
                360, 780, 540, 890, 0, -1, 0);
        pose.popPose();

        // Head: front face island + fur sides.
        pose.pushPose();
        pose.translate(0.0F, 0.82F - attack * 0.08F,
                0.62F + attack * 0.12F);
        pose.mulPose(Axis.XP.rotationDegrees(attack * 12.0F
                + Mth.sin(time * 0.05F) * 2.0F));
        polyFront(vc, pose, light, overlay, HEAD_UV, 192, 150,
                0.0023F, 0.0021F, 0.0F, 0.0F, 0.06F);
        for (float side : new float[]{0.31F, -0.31F}) {
            quad(vc, pose, light, overlay,
                    side, 0.24F, 0.06F, side, 0.24F, -0.20F,
                    side, -0.24F, -0.20F, side, -0.24F, 0.06F,
                    360, 140, 500, 250, Math.signum(side), 0, 0);
        }
        pose.popPose();
    }

    private void leg(VertexConsumer vc, PoseStack pose, int light,
                     int overlay, float x, float z, float swing) {
        pose.pushPose();
        pose.translate(x, 0.44F, z);
        pose.mulPose(Axis.XP.rotationDegrees(
                (float) Math.toDegrees(swing)));
        // Side + front strips from below the belt of the side panel.
        quad(vc, pose, light, overlay,
                0.09F, 0.0F, 0.11F, 0.09F, 0.0F, -0.11F,
                0.09F, -0.42F, -0.11F, 0.09F, -0.42F, 0.11F,
                70, 560, 180, 638, 1, 0, 0);
        quad(vc, pose, light, overlay,
                -0.09F, 0.0F, -0.11F, -0.09F, 0.0F, 0.11F,
                -0.09F, -0.42F, 0.11F, -0.09F, -0.42F, -0.11F,
                70, 560, 180, 638, -1, 0, 0);
        quad(vc, pose, light, overlay,
                -0.09F, 0.0F, 0.11F, 0.09F, 0.0F, 0.11F,
                0.09F, -0.42F, 0.11F, -0.09F, -0.42F, 0.11F,
                85, 560, 165, 638, 0, 0, 1);
        pose.popPose();
    }

    /** Polygon in the XY plane (facing +Z), UVs from sheet pixels. */
    private void polyFront(VertexConsumer vc, PoseStack pose, int light,
                           int overlay, float[][] uv, float cu, float cv,
                           float scaleX, float scaleY,
                           float ox, float oy, float oz) {
        float[][] pts = new float[uv.length][5];
        for (int i = 0; i < uv.length; i++) {
            pts[i] = new float[]{ox + (uv[i][0] - cu) * scaleX,
                    oy + (cv - uv[i][1]) * scaleY, oz,
                    uv[i][0] / 1024.0F, uv[i][1] / 1024.0F};
        }
        fan(vc, pose, light, overlay, pts, cu / 1024.0F, cv / 1024.0F,
                ox, oy, oz, 0, 0, 1);
    }

    private void fan(VertexConsumer vc, PoseStack pose, int light,
                     int overlay, float[][] pts, float cu, float cv,
                     float cx, float cy, float cz,
                     float nx, float ny, float nz) {
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        for (int i = 0; i < pts.length; i++) {
            float[] a = pts[i];
            float[] b = pts[(i + 1) % pts.length];
            vertex(vc, matrix, normal, light, overlay,
                    cx, cy, cz, cu, cv, nx, ny, nz);
            vertex(vc, matrix, normal, light, overlay,
                    a[0], a[1], a[2], a[3], a[4], nx, ny, nz);
            vertex(vc, matrix, normal, light, overlay,
                    b[0], b[1], b[2], b[3], b[4], nx, ny, nz);
            // Degenerate 4th vertex: RenderType expects quads.
            vertex(vc, matrix, normal, light, overlay,
                    b[0], b[1], b[2], b[3], b[4], nx, ny, nz);
        }
    }

    private void quad(VertexConsumer vc, PoseStack pose, int light,
                      int overlay,
                      float x1, float y1, float z1,
                      float x2, float y2, float z2,
                      float x3, float y3, float z3,
                      float x4, float y4, float z4,
                      float u1, float v1, float u2, float v2,
                      float nx, float ny, float nz) {
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        vertex(vc, matrix, normal, light, overlay, x1, y1, z1,
                u1 / 1024.0F, v1 / 1024.0F, nx, ny, nz);
        vertex(vc, matrix, normal, light, overlay, x2, y2, z2,
                u2 / 1024.0F, v1 / 1024.0F, nx, ny, nz);
        vertex(vc, matrix, normal, light, overlay, x3, y3, z3,
                u2 / 1024.0F, v2 / 1024.0F, nx, ny, nz);
        vertex(vc, matrix, normal, light, overlay, x4, y4, z4,
                u1 / 1024.0F, v2 / 1024.0F, nx, ny, nz);
    }

    private void vertex(VertexConsumer vc, Matrix4f matrix,
                        Matrix3f normal, int light, int overlay,
                        float x, float y, float z, float u, float v,
                        float nx, float ny, float nz) {
        vc.vertex(matrix, x, y, z)
                .color(255, 255, 255, 255)
                .uv(u, v)
                .overlayCoords(overlay)
                .uv2(light)
                .normal(normal, nx, ny, nz)
                .endVertex();
    }

    /** Tinted box until the supplied sheet ZIP is uploaded. */
    private void drawPlaceholderBox(FieldMobEntity entity, PoseStack pose,
                                    MultiBufferSource buffers, int light,
                                    int overlay) {
        float w = entity.getBbWidth() / 2.0F;
        float h = entity.getBbHeight();
        boolean hurt = entity.hurtTime > 0 || entity.deathTime > 0;
        int r = 0x7A;
        int g = hurt ? 0x5C * 110 / 255 : 0x5C;
        int b = hurt ? 0x48 * 110 / 255 : 0x48;
        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityCutoutNoCull(FALLBACK_TEXTURE));
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        float[][][] faces = {
                {{-w, 0, w}, {w, 0, w}, {w, h, w}, {-w, h, w}},
                {{w, 0, -w}, {-w, 0, -w}, {-w, h, -w}, {w, h, -w}},
                {{w, 0, w}, {w, 0, -w}, {w, h, -w}, {w, h, w}},
                {{-w, 0, -w}, {-w, 0, w}, {-w, h, w}, {-w, h, -w}},
                {{-w, h, w}, {w, h, w}, {w, h, -w}, {-w, h, -w}},
                {{-w, 0, -w}, {w, 0, -w}, {w, 0, w}, {-w, 0, w}},
        };
        float[][] normals = {
                {0, 0, 1}, {0, 0, -1}, {1, 0, 0},
                {-1, 0, 0}, {0, 1, 0}, {0, -1, 0},
        };
        for (int f = 0; f < faces.length; f++) {
            for (float[] p : faces[f]) {
                vc.vertex(matrix, p[0], p[1], p[2])
                        .color(r, g, b, 255)
                        .uv(0.5F, 0.5F)
                        .overlayCoords(overlay)
                        .uv2(light)
                        .normal(normal, normals[f][0], normals[f][1],
                                normals[f][2])
                        .endVertex();
            }
        }
    }

    private float attackCurve(FieldMobEntity entity, float partialTick) {
        int ticks = entity.getAttackTicks();
        if (ticks <= 0) {
            return 0.0F;
        }
        float progress = 1.0F
                - (ticks - partialTick) / FieldMobEntity.ATTACK_TICKS;
        return Mth.sin(Mth.clamp(progress, 0.0F, 1.0F) * (float) Math.PI);
    }
}
