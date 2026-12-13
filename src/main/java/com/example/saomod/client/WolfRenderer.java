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
 * fix277: wolf family test (ダイアウルフ / ナイトウルフ /
 * フロストウルフ / 《赤牙》ルグル) drawn from the user-supplied
 * 1024x1024 texture sheets exactly as supplied: the PNG files are
 * byte-identical copies, never recoloured, resized or repainted
 * (no added eyes). The model is polygon cutout planes whose UVs
 * sample the head / mane / body / leg / tail islands of the sheet,
 * so only the supplied pixels show.
 *
 * Until the texture ZIP is uploaded (sheet missing, or the old
 * 128px dire-wolf palette texture still in place) a plain tinted
 * box is drawn instead, like FieldMobRenderer's fallback.
 */
public class WolfRenderer extends EntityRenderer<FieldMobEntity> {

    private static final ResourceLocation FALLBACK_TEXTURE =
            new ResourceLocation("minecraft", "textures/block/snow.png");

    private final FieldMobEntity.Kind kind;
    private Boolean sheetPresent;

    public WolfRenderer(EntityRendererProvider.Context context,
                        FieldMobEntity.Kind kind) {
        super(context);
        this.kind = kind;
        this.shadowRadius = kind == FieldMobEntity.Kind.RED_FANG_RUGUL
                ? 0.85F : 0.65F;
    }

    @Override
    public ResourceLocation getTextureLocation(FieldMobEntity entity) {
        return new ResourceLocation(SaoMod.MOD_ID,
                "textures/entity/" + kind.id() + ".png");
    }

    private float modelScale() {
        return switch (kind) {
            case NIGHT_WOLF -> 1.05F;
            case FROST_WOLF -> 1.10F;
            case RED_FANG_RUGUL -> 1.35F;
            default -> 1.0F;
        };
    }

    /** True once the supplied 1024 sheet is in the jar (ZIP uploaded). */
    private boolean sheetPresent() {
        if (sheetPresent == null) {
            sheetPresent = false;
            try {
                var resource = Minecraft.getInstance()
                        .getResourceManager()
                        .getResource(getTextureLocation(null));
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
        float s = modelScale();
        pose.scale(s, s, s);
        pose.translate(0.0F,
                Math.abs(Mth.sin(walkPos * 1.8F)) * 0.04F * walkSpeed
                        + Mth.sin(time * 0.06F) * 0.012F,
                attack * 0.16F);
        if (entity.deathTime > 0) {
            pose.mulPose(Axis.XP.rotationDegrees(
                    -85.0F * Math.min(1.0F,
                            (entity.deathTime + partialTick) / 19.0F)));
        }
        if (sheetPresent()) {
            VertexConsumer vc = buffers.getBuffer(RenderType
                    .entityCutoutNoCull(getTextureLocation(entity)));
            drawWolf(entity, vc, pose, packedLight, overlay,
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

    /** Head island: ears/top column, face, jaw. */
    private static final float[][] HEAD_UV = {
            {135, 5}, {325, 5}, {345, 105}, {505, 125}, {495, 255},
            {365, 295}, {335, 385}, {175, 385}, {135, 300}, {5, 265},
            {5, 130}, {120, 105}};
    /** Mane island (top right of the sheet), spiky lower edge. */
    private static final float[][] MANE_UV = {
            {525, 120}, {600, 45}, {660, 110}, {730, 35}, {790, 105},
            {860, 40}, {920, 110}, {1015, 90}, {1000, 190}, {930, 165},
            {900, 255}, {820, 190}, {760, 265}, {690, 195}, {620, 260},
            {565, 185}, {520, 230}};
    /** Mane spikes (triangles inside the mane island). */
    private static final float[][][] MANE_SPIKES = {
            {{520, 210}, {575, 70}, {630, 200}},
            {{600, 190}, {665, 45}, {725, 185}},
            {{685, 185}, {750, 40}, {810, 180}},
            {{770, 180}, {835, 45}, {895, 180}},
            {{855, 185}, {920, 60}, {975, 190}},
            {{520, 230}, {565, 150}, {620, 255}},
            {{900, 200}, {965, 110}, {1010, 210}},
    };
    /** Torso island: chest at the left of the crop, rear at right. */
    private static final float[][] BODY_UV = {
            {265, 320}, {430, 270}, {640, 285}, {660, 400}, {620, 520},
            {430, 545}, {310, 500}, {255, 400}};
    /** Front-leg island (lower left of the sheet), paw at the bottom. */
    private static final float[][] LEG_UV = {
            {80, 530}, {190, 530}, {205, 650}, {235, 765}, {225, 815},
            {85, 815}, {65, 700}, {68, 590}};
    /** Tail plume island (bottom right of the sheet). */
    private static final float[][] TAIL_UV = {
            {850, 800}, {955, 780}, {1010, 860}, {975, 1005},
            {875, 990}, {840, 900}};

    private void drawWolf(FieldMobEntity entity, VertexConsumer vc,
                          PoseStack pose, int light, int overlay,
                          float time, float walkPos, float walkSpeed,
                          float attack) {
        // Body sides (cutout silhouette of the torso island).
        for (float side : new float[]{0.33F, -0.33F}) {
            polySide(vc, pose, light, overlay, BODY_UV, 460, 410,
                    0.0043F, 0.0029F, side, 0.98F);
        }
        // Back, chest and rear fill quads (fur areas of the sheet).
        quad(vc, pose, light, overlay,
                -0.33F, 1.36F, 0.85F, 0.33F, 1.36F, 0.85F,
                0.33F, 1.36F, -0.85F, -0.33F, 1.36F, -0.85F,
                450, 275, 640, 370, 0, 1, 0);
        quad(vc, pose, light, overlay,
                -0.33F, 1.36F, 0.90F, 0.33F, 1.36F, 0.90F,
                0.33F, 0.60F, 0.90F, -0.33F, 0.60F, 0.90F,
                270, 300, 430, 545, 0, 0, 1);
        quad(vc, pose, light, overlay,
                0.33F, 1.36F, -0.90F, -0.33F, 1.36F, -0.90F,
                -0.33F, 0.60F, -0.90F, 0.33F, 0.60F, -0.90F,
                540, 300, 655, 540, 0, 0, -1);

        // Legs swing in diagonal pairs.
        float swing = Mth.sin(walkPos * 1.8F) * 0.55F * walkSpeed;
        leg(vc, pose, light, overlay, 0.26F, 0.55F, swing);
        leg(vc, pose, light, overlay, -0.26F, 0.55F, -swing);
        leg(vc, pose, light, overlay, 0.26F, -0.62F, -swing);
        leg(vc, pose, light, overlay, -0.26F, -0.62F, swing);

        // Tail plume, wagging.
        pose.pushPose();
        pose.translate(0.0F, 1.12F, -0.92F);
        pose.mulPose(Axis.YP.rotationDegrees(
                Mth.sin(time * 0.18F) * 14.0F));
        pose.mulPose(Axis.XP.rotationDegrees(38.0F));
        polyFront(vc, pose, light, overlay, TAIL_UV, 920, 890,
                0.0018F, 0.0018F, 0.0F, -0.18F, 0.0F);
        pose.popPose();

        // Mane behind the head: one triangle per spike so the
        // sheet background between spikes is not sampled.
        pose.pushPose();
        pose.translate(0.0F, 1.30F, 0.80F);
        for (float[][] spike : MANE_SPIKES) {
            polyFront(vc, pose, light, overlay, spike, 770, 150,
                    0.0022F, 0.0022F, 0.0F, 0.0F, 0.0F);
        }
        pose.popPose();

        // Head: front face island + cheek sides + top.
        pose.pushPose();
        pose.translate(0.0F, 1.28F - attack * 0.10F,
                1.02F + attack * 0.14F);
        pose.mulPose(Axis.XP.rotationDegrees(attack * 14.0F
                + Mth.sin(time * 0.05F) * 2.0F));
        polyFront(vc, pose, light, overlay, HEAD_UV, 230, 195,
                0.0019F, 0.0019F, 0.0F, 0.0F, 0.0F);
        for (float side : new float[]{0.40F, -0.40F}) {
            quad(vc, pose, light, overlay,
                    side, 0.34F, 0.02F, side, 0.34F, -0.26F,
                    side, -0.30F, -0.26F, side, -0.30F, 0.02F,
                    350, 120, 500, 300, Math.signum(side), 0, 0);
        }
        quad(vc, pose, light, overlay,
                -0.40F, 0.34F, 0.02F, 0.40F, 0.34F, 0.02F,
                0.40F, 0.34F, -0.26F, -0.40F, 0.34F, -0.26F,
                135, 5, 325, 110, 0, 1, 0);
        pose.popPose();
    }

    private void leg(VertexConsumer vc, PoseStack pose, int light,
                     int overlay, float x, float z, float swing) {
        pose.pushPose();
        pose.translate(x, 0.78F, z);
        pose.mulPose(Axis.XP.rotationDegrees(
                (float) Math.toDegrees(swing)));
        // Side silhouette of the leg island.
        polySide(vc, pose, light, overlay, LEG_UV, 150, 520,
                0.0016F, 0.0025F, 0.0F, 0.0F);
        // Front strip so the leg has thickness from the front.
        quad(vc, pose, light, overlay,
                -0.11F, 0.0F, 0.10F, 0.11F, 0.0F, 0.10F,
                0.11F, -0.75F, 0.10F, -0.11F, -0.75F, 0.10F,
                95, 540, 205, 815, 0, 0, 1);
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

    /** Polygon in the ZY plane at x=side; sheet left = wolf front. */
    private void polySide(VertexConsumer vc, PoseStack pose, int light,
                          int overlay, float[][] uv, float cu, float cv,
                          float scaleZ, float scaleY,
                          float side, float oy) {
        float[][] pts = new float[uv.length][5];
        for (int i = 0; i < uv.length; i++) {
            pts[i] = new float[]{side,
                    oy + (cv - uv[i][1]) * scaleY,
                    (cu - uv[i][0]) * scaleZ,
                    uv[i][0] / 1024.0F, uv[i][1] / 1024.0F};
        }
        fan(vc, pose, light, overlay, pts, cu / 1024.0F, cv / 1024.0F,
                side, oy, 0.0F, Math.signum(side == 0 ? 1 : side), 0, 0);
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
        float w = entity.getBbWidth() / 2.0F / modelScale();
        float h = entity.getBbHeight() / modelScale();
        int colour = switch (kind) {
            case NIGHT_WOLF -> 0x23263D;
            case FROST_WOLF -> 0xCFE8F0;
            case RED_FANG_RUGUL -> 0x6E2A26;
            default -> 0x5A5A60;
        };
        boolean hurt = entity.hurtTime > 0 || entity.deathTime > 0;
        int r = (colour >> 16) & 255;
        int g = hurt ? ((colour >> 8) & 255) * 110 / 255
                : (colour >> 8) & 255;
        int b = hurt ? (colour & 255) * 110 / 255 : colour & 255;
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
