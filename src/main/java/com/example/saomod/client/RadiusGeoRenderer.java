package com.example.saomod.client;

import com.example.saomod.entity.RadiusBossEntity;
import com.example.saomod.entity.RadiusGeoEntity;
import com.example.saomod.entity.RadiusPartEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Multipart Radius rendering. The parent entity draws only
 * effects (rainbow beams, barrier, eye laser, combo ribbons,
 * telegraphs); each part entity draws its baked mesh group
 * from RadiusGeckoMeshData. The 102k-cube GeckoLib model froze
 * the client, so the approved model is baked to quads instead.
 */
public class RadiusGeoRenderer extends EntityRenderer<RadiusGeoEntity> {

    private static final ResourceLocation WHITE =
            new ResourceLocation("minecraft", "textures/block/snow.png");

    // Rainbow gem beams: outer shell / bright core per orb.
    private static final int[][] BEAM_OUTER = {
            {255, 34, 51},    // ruby red
            {255, 153, 17},   // amber gold
            {17, 238, 102},   // emerald green
            {17, 136, 255},   // sapphire blue
            {187, 51, 255}};  // amethyst violet
    private static final int[][] BEAM_CORE = {
            {255, 240, 240}, {255, 251, 230}, {238, 255, 244},
            {238, 247, 255}, {250, 240, 255}};

    public RadiusGeoRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 3.4F;
    }

    @Override
    public ResourceLocation getTextureLocation(RadiusGeoEntity entity) {
        return WHITE;
    }

    @Override
    public boolean shouldRender(RadiusGeoEntity entity, Frustum frustum,
                                double x, double y, double z) {
        AABB box = entity.getBoundingBox().inflate(24.0, 4.0, 24.0);
        return frustum.isVisible(box)
                && entity.distanceToSqr(x, y, z) < 220.0 * 220.0;
    }

    @Override
    public void render(RadiusGeoEntity entity, float entityYaw,
                       float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight) {
        drawEffects(entity, partialTick, pose, buffers);
        super.render(entity, entityYaw, partialTick, pose, buffers,
                packedLight);
    }

    private void drawEffects(RadiusGeoEntity entity, float partialTick,
                             PoseStack pose, MultiBufferSource buffers) {
        int state = entity.getState();
        float age = entity.stateAge(partialTick);
        float time = entity.tickCount + partialTick;
        Vec3 origin = new Vec3(
                Mth.lerp(partialTick, entity.xo, entity.getX()),
                Mth.lerp(partialTick, entity.yo, entity.getY()),
                Mth.lerp(partialTick, entity.zo, entity.getZ()));
        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityTranslucent(WHITE));
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();

        float barrierAge = entity.barrierAge(partialTick);
        if (barrierAge >= 0
                && barrierAge <= RadiusBossEntity.BARRIER_VISUAL + 4) {
            float fade = 1.0F - barrierAge
                    / (RadiusBossEntity.BARRIER_VISUAL + 4.0F);
            RadiusBossRenderer.sphere(vc, matrix, normal,
                    new Vec3(0, 4.5, 0), 5.4F,
                    255, 70, 80, (int) (110 * fade));
        }

        Vec3 aim = entity.getAim().subtract(origin);
        if (state == RadiusBossEntity.STATE_BEAM) {
            if (age < RadiusBossEntity.BEAM_TELEGRAPH) {
                for (int i = 0; i < RadiusBossEntity.ORBS.length; i++) {
                    Vec3 from = entity.localToWorld(
                            RadiusBossEntity.ORBS[i]).subtract(origin);
                    int[] c = BEAM_OUTER[i];
                    RadiusBossRenderer.prism(vc, matrix, normal, from, aim,
                            0.035F, c[0], c[1], c[2], 80);
                }
            } else {
                int i = entity.getBeamIndex();
                if (i >= 0 && i < RadiusBossEntity.BEAM_COUNT) {
                    float fired = age - (RadiusBossEntity.BEAM_TELEGRAPH
                            + i * RadiusBossEntity.BEAM_INTERVAL);
                    if (fired >= 0 && fired <= 7) {
                        int alpha = (int) (220 * (1.0F - fired / 8.0F));
                        float half = entity.isSecondHalf() ? 0.42F : 0.30F;
                        Vec3 from = entity.localToWorld(
                                RadiusBossEntity.ORBS[i]).subtract(origin);
                        int[] outer = BEAM_OUTER[i];
                        int[] core = BEAM_CORE[i];
                        RadiusBossRenderer.prism(vc, matrix, normal, from,
                                aim, half, outer[0], outer[1], outer[2],
                                alpha / 2);
                        RadiusBossRenderer.prism(vc, matrix, normal, from,
                                aim, half * 0.45F, core[0], core[1], core[2],
                                alpha);
                    }
                }
            }
        } else if (state == RadiusBossEntity.STATE_LASER) {
            Vec3 eye = entity.localToWorld(RadiusBossEntity.EYE)
                    .subtract(origin);
            if (age < RadiusBossEntity.LASER_TELEGRAPH) {
                RadiusBossRenderer.prism(vc, matrix, normal, eye, aim,
                        0.04F, 255, 90, 90, 90);
                RadiusBossRenderer.ring(vc, matrix, normal,
                        aim.add(0, 0.06, 0), 1.3F, 1.7F, 255, 60, 60, 160);
            } else {
                RadiusBossRenderer.prism(vc, matrix, normal, eye, aim,
                        0.34F, 255, 40, 55, 110);
                RadiusBossRenderer.prism(vc, matrix, normal, eye, aim,
                        0.15F, 255, 235, 235, 230);
                RadiusBossRenderer.ring(vc, matrix, normal,
                        aim.add(0, 0.06, 0), 0.0F, 1.8F, 255, 120, 40, 120);
            }
        } else if (state == RadiusBossEntity.STATE_BRANCH) {
            float pulse = 0.6F + 0.4F * Mth.sin(time * 0.8F);
            int alpha = age < RadiusBossEntity.BRANCH_TELEGRAPH
                    ? (int) (190 * pulse) : 90;
            for (Vec3 p : RadiusBossEntity.branchPositions(
                    entity.getAim())) {
                RadiusBossRenderer.ring(vc, matrix, normal,
                        p.subtract(origin).add(0, 0.06, 0),
                        1.25F, 1.65F, 255, 50, 60, alpha);
            }
        } else if (state == RadiusBossEntity.STATE_HEAL) {
            RadiusBossRenderer.ring(vc, matrix, normal,
                    new Vec3(0, 0.15, 0), 4.6F, 5.1F, 190, 255, 215, 150);
            RadiusBossRenderer.sphere(vc, matrix, normal,
                    new Vec3(0, 4.5, 0), 5.6F, 190, 255, 215, 36);
        } else if (state == RadiusBossEntity.STATE_COMBO) {
            drawComboRibbons(entity, age, origin, vc, matrix, normal);
        }
    }

    /** Twin-sword slash ribbons: silver, black-violet, then X cross. */
    private void drawComboRibbons(RadiusGeoEntity entity, float age,
                                  Vec3 origin, VertexConsumer vc,
                                  Matrix4f matrix, Matrix3f normal) {
        int stage = age < 20 ? 0 : age < 38 ? 1 : 2;
        float stageAge = age - (stage == 0 ? 0 : stage == 1 ? 20 : 38);
        float fade = Mth.clamp(1.0F - stageAge / 18.0F, 0.0F, 1.0F);
        if (fade <= 0.0F) {
            return;
        }
        int alpha = (int) (170 * fade);
        Vec3 front = entity.localToWorld(new Vec3(0, 5.2, 4.6))
                .subtract(origin);
        Vec3 topL = entity.localToWorld(new Vec3(-4.6, 8.6, 3.4))
                .subtract(origin);
        Vec3 botR = entity.localToWorld(new Vec3(4.6, 1.8, 3.4))
                .subtract(origin);
        Vec3 topR = entity.localToWorld(new Vec3(4.6, 8.6, 3.4))
                .subtract(origin);
        Vec3 botL = entity.localToWorld(new Vec3(-4.6, 1.8, 3.4))
                .subtract(origin);
        Vec3 frontUp = front.add(0, 0.9, 0);
        Vec3 frontDown = front.add(0, -0.9, 0);
        if (stage == 0 || stage == 2) {
            RadiusBossRenderer.quad(vc, matrix, normal,
                    topL, frontUp, botR, frontDown, 232, 236, 242, alpha);
        }
        if (stage == 1 || stage == 2) {
            RadiusBossRenderer.quad(vc, matrix, normal,
                    topR, frontUp, botL, frontDown, 145, 42, 185, alpha);
        }
    }

    /** One body part: baked mesh group with flap/swing motion. */
    public static class PartRenderer
            extends EntityRenderer<RadiusPartEntity> {

        private static final int FULL_LIGHT = 15728880;
        // Part pivots in model space (x right, y up, z back).
        private static final float[][] PIVOTS = {
                {0.0F, 0.0F, 0.0F},
                {2.60F, 5.94F, 1.24F}, {-2.60F, 5.94F, 1.24F},
                {2.60F, 4.82F, 1.24F}, {-2.60F, 4.82F, 1.24F},
                {2.10F, 6.06F, -0.87F}, {-2.10F, 6.06F, -0.87F}};

        public PartRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.0F;
        }

        @Override
        public ResourceLocation getTextureLocation(
                RadiusPartEntity entity) {
            return WHITE;
        }

        @Override
        public boolean shouldRender(RadiusPartEntity entity,
                                    Frustum frustum,
                                    double x, double y, double z) {
            return entity.distanceToSqr(x, y, z) < 220.0 * 220.0;
        }

        @Override
        public void render(RadiusPartEntity entity, float entityYaw,
                           float partialTick, PoseStack pose,
                           MultiBufferSource buffers, int packedLight) {
            RadiusGeoEntity parent = entity.getParentBoss();
            int part = entity.getPart();
            float time = entity.tickCount + partialTick;
            int state = parent != null ? parent.getState()
                    : RadiusBossEntity.STATE_IDLE;
            float age = parent != null ? parent.stateAge(partialTick) : 0;
            int overlay = parent != null
                    ? LivingEntityRenderer.getOverlayCoords(parent, 0.0F)
                    : net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;

            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - entityYaw));
            float bob = Mth.sin(time * 0.131F) * 0.15F + 0.6F;
            if (state == RadiusBossEntity.STATE_HEAL) {
                bob = 0.6F;
            }
            pose.translate(0.0F, bob, 0.0F);

            float ax = 0.0F;
            float az = 0.0F;
            if (part >= 1 && part <= 4) {
                float phase = part <= 2 ? 0.0F : -0.8F;
                float spread = (state == RadiusBossEntity.STATE_BEAM
                        || state == RadiusBossEntity.STATE_HEAL)
                        ? 0.20F : 0.0F;
                float flap = Mth.sin(time * 0.131F + phase)
                        * (part <= 2 ? 0.14F : 0.10F) + spread;
                az = (part % 2 == 1 ? -flap : flap);
            } else if (part >= 5) {
                float[] pose2 = armPose(state, age, part == 5 ? -1 : 1);
                ax = pose2[0];
                az = pose2[1];
            }
            float[] pivot = PIVOTS[part];
            pose.translate(pivot[0], pivot[1], pivot[2]);
            pose.mulPose(Axis.XP.rotation(ax));
            pose.mulPose(Axis.ZP.rotation(az));
            pose.translate(-pivot[0], -pivot[1], -pivot[2]);

            RenderType type = RenderType.entityCutoutNoCull(WHITE);
            VertexConsumer vc = buffers.getBuffer(type);
            drawGroup(vc, pose, part * 2, packedLight, overlay, 1.0F);
            if (buffers instanceof net.minecraft.client.renderer.MultiBufferSource.BufferSource bs) {
                bs.endBatch(type);
                vc = buffers.getBuffer(type);
            }
            float glowPulse = 1.0F;
            if (state == RadiusBossEntity.STATE_BEAM
                    || state == RadiusBossEntity.STATE_LASER
                    || state == RadiusBossEntity.STATE_HEAL) {
                glowPulse = 1.25F + 0.35F * Mth.sin(time * 0.9F);
            }
            drawGroup(vc, pose, part * 2 + 1, FULL_LIGHT, overlay,
                    glowPulse);
            pose.popPose();
            super.render(entity, entityYaw, partialTick, pose, buffers,
                    packedLight);
        }

        private float[] armPose(int state, float age, int side) {
            if (state != RadiusBossEntity.STATE_COMBO) {
                return new float[]{0.0F, 0.0F};
            }
            float[][] white = {{0, 0.5F, 0.2F}, {10, -0.9F, -0.7F},
                    {20, 0.4F, 0.5F}, {30, 0.5F, 0.2F},
                    {38, 0.6F, 0.6F}, {48, -1.0F, -0.8F},
                    {58, 0.0F, 0.0F}};
            float[][] black = {{0, 0.5F, -0.2F}, {10, 0.4F, -0.5F},
                    {20, 0.5F, -0.2F}, {30, -0.9F, 0.7F},
                    {38, 0.6F, -0.6F}, {48, -1.0F, 0.8F},
                    {58, 0.0F, 0.0F}};
            float[][] keys = side < 0 ? white : black;
            for (int i = 1; i < keys.length; i++) {
                if (age <= keys[i][0]) {
                    float t = (age - keys[i - 1][0])
                            / Math.max(1.0F, keys[i][0] - keys[i - 1][0]);
                    t = t * t * (3.0F - 2.0F * t);
                    return new float[]{
                            Mth.lerp(t, keys[i - 1][1], keys[i][1]),
                            Mth.lerp(t, keys[i - 1][2], keys[i][2])};
                }
            }
            return new float[]{0.0F, 0.0F};
        }

        private void drawGroup(VertexConsumer vc, PoseStack pose,
                               int group, int light, int overlay,
                               float colourScale) {
            Matrix4f matrix = pose.last().pose();
            Matrix3f normal = pose.last().normal();
            int start = RadiusGeckoMeshData.GROUP_START[group];
            int end = start + RadiusGeckoMeshData.GROUP_COUNT[group];
            float[] verts = RadiusGeckoMeshData.VERTS;
            float[] normals = RadiusGeckoMeshData.NORMALS;
            int[] colours = RadiusGeckoMeshData.COLORS;
            for (int i = start; i < end; i++) {
                int colour = colours[i];
                int r = Math.min(255,
                        (int) (((colour >> 16) & 255) * colourScale));
                int g = Math.min(255,
                        (int) (((colour >> 8) & 255) * colourScale));
                int b = Math.min(255,
                        (int) ((colour & 255) * colourScale));
                float nx = normals[i * 3];
                float ny = normals[i * 3 + 1];
                float nz = normals[i * 3 + 2];
                for (int k = 0; k < 4; k++) {
                    int base = i * 12 + k * 3;
                    vc.vertex(matrix, verts[base], verts[base + 1],
                                    verts[base + 2])
                            .color(r, g, b, 255)
                            .uv(0.5F, 0.5F)
                            .overlayCoords(overlay)
                            .uv2(light)
                            .normal(normal, nx, ny, nz)
                            .endVertex();
                }
            }
        }
    }
}
