package com.example.saomod.client;

import com.example.saomod.entity.RadiusBossEntity;
import com.example.saomod.entity.RadiusBranchEntity;
import com.example.saomod.entity.RadiusGreatTreeEntity;
import com.example.saomod.entity.RadiusPartEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix520: Radius-08 GeckoLib model rendering (3,155 cubes --
 * far below the old 102k-cube model that froze the client, so
 * no baked-mesh substitute is needed) plus the procedural
 * effects driven by the synced fight state: barrier sphere,
 * rainbow gem beams, twin eye lasers, combo ribbons, branch
 * telegraphs and the heal ring. The great tree is its own
 * GeckoLib model (radius_tree); erupted branches keep the
 * procedural mesh; hair/arm part hitboxes are invisible.
 */
public class RadiusGeoRenderer extends GeoEntityRenderer<RadiusBossEntity> {

    private static final ResourceLocation WHITE =
            new ResourceLocation("minecraft", "textures/block/snow.png");
    private static final int FULL_LIGHT = 15728880;

    // Rainbow gem beams: outer shell / bright core per socket.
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
        super(context, new Model());
        this.shadowRadius = 3.4F;
    }

    static class Model extends GeoModel<RadiusBossEntity> {
        @Override
        public ResourceLocation getModelResource(RadiusBossEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/radius.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(RadiusBossEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/radius.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                RadiusBossEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/radius.animation.json");
        }
    }

    @Override
    public boolean shouldRender(RadiusBossEntity entity, Frustum frustum,
                                double x, double y, double z) {
        AABB box = entity.getBoundingBox().inflate(24.0, 8.0, 24.0);
        return frustum.isVisible(box)
                && entity.distanceToSqr(x, y, z) < 220.0 * 220.0;
    }

    @Override
    public void render(RadiusBossEntity entity, float entityYaw,
                       float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight) {
        super.render(entity, entityYaw, partialTick, pose, buffers,
                packedLight);
        // Interior occluder: dark core so the hollow shell
        // interior is never visible (camera clip / gaps / below).
        pose.pushPose();
        pose.scale(1.0F, 2.0F, 1.0F);
        VertexConsumer core = buffers.getBuffer(
                RenderType.entityCutout(WHITE));
        sphere(core, pose.last().pose(), pose.last().normal(),
                new Vec3(0, 2.1, 0), 2.4F, 26, 18, 30, 255);
        pose.popPose();
        drawEffects(entity, partialTick, pose, buffers);
    }

    private void drawEffects(RadiusBossEntity entity, float partialTick,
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

        // Barrier sphere: always up outside break/heal, brighter
        // on absorb, fading as its durability drops.
        if (entity.getBarrier() > 0 && entity.getBarrierMax() > 0) {
            float frac = entity.getBarrier() / entity.getBarrierMax();
            float hitAge = entity.barrierHitAge(partialTick);
            float flash = hitAge >= 0 && hitAge <= 8
                    ? 1.0F - hitAge / 8.0F : 0.0F;
            int alpha = (int) (26 + 44 * frac + 90 * flash);
            sphere(vc, matrix, normal, new Vec3(0, 4.9, 0), 5.4F,
                    255, 70, 80, alpha);
        }

        Vec3 aim = entity.getAim().subtract(origin);
        if (state == RadiusBossEntity.STATE_BEAM) {
            if (age < RadiusBossEntity.BEAM_TELEGRAPH) {
                for (int i = 0; i < RadiusBossEntity.ORBS.length; i++) {
                    Vec3 from = entity.localToWorld(
                            RadiusBossEntity.ORBS[i]).subtract(origin);
                    int[] c = BEAM_OUTER[i];
                    prism(vc, matrix, normal, from, aim,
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
                        prism(vc, matrix, normal, from,
                                aim, half, outer[0], outer[1], outer[2],
                                alpha / 2);
                        prism(vc, matrix, normal, from,
                                aim, half * 0.45F, core[0], core[1],
                                core[2], alpha);
                    }
                }
            }
        } else if (state == RadiusBossEntity.STATE_LASER) {
            if (age < RadiusBossEntity.LASER_TELEGRAPH) {
                for (Vec3 eyeLocal : RadiusBossEntity.EYES) {
                    Vec3 eye = entity.localToWorld(eyeLocal)
                            .subtract(origin);
                    prism(vc, matrix, normal, eye, aim,
                            0.04F, 255, 90, 90, 90);
                }
                ring(vc, matrix, normal,
                        aim.add(0, 0.06, 0), 1.3F, 1.7F, 255, 60, 60, 160);
            } else {
                for (Vec3 eyeLocal : RadiusBossEntity.EYES) {
                    Vec3 eye = entity.localToWorld(eyeLocal)
                            .subtract(origin);
                    prism(vc, matrix, normal, eye, aim,
                            0.34F, 255, 40, 55, 110);
                    prism(vc, matrix, normal, eye, aim,
                            0.15F, 255, 235, 235, 230);
                }
                ring(vc, matrix, normal,
                        aim.add(0, 0.06, 0), 0.0F, 1.8F, 255, 120, 40, 120);
            }
        } else if (state == RadiusBossEntity.STATE_BRANCH) {
            float pulse = 0.6F + 0.4F * Mth.sin(time * 0.8F);
            int alpha = age < RadiusBossEntity.BRANCH_TELEGRAPH
                    ? (int) (190 * pulse) : 90;
            for (Vec3 p : RadiusBossEntity.branchPositions(
                    entity.getAim())) {
                ring(vc, matrix, normal,
                        p.subtract(origin).add(0, 0.06, 0),
                        1.25F, 1.65F, 255, 50, 60, alpha);
            }
        } else if (state == RadiusBossEntity.STATE_HEAL) {
            ring(vc, matrix, normal,
                    new Vec3(0, 0.15, 0), 4.6F, 5.1F, 190, 255, 215, 150);
            sphere(vc, matrix, normal,
                    new Vec3(0, 4.9, 0), 5.6F, 190, 255, 215, 36);
        } else if (state == RadiusBossEntity.STATE_COMBO) {
            drawComboRibbons(entity, age, origin, vc, matrix, normal);
        }
    }

    /** Twin-sword slash ribbons: silver, black-violet, then X. */
    private void drawComboRibbons(RadiusBossEntity entity, float age,
                                  Vec3 origin, VertexConsumer vc,
                                  Matrix4f matrix, Matrix3f normal) {
        int stage = age < 20 ? 0 : age < 38 ? 1 : 2;
        float stageAge = age - (stage == 0 ? 0 : stage == 1 ? 20 : 38);
        float fade = Mth.clamp(1.0F - stageAge / 18.0F, 0.0F, 1.0F);
        if (fade <= 0.0F) {
            return;
        }
        int alpha = (int) (170 * fade);
        Vec3 front = entity.localToWorld(new Vec3(0, 7.0, 5.2))
                .subtract(origin);
        Vec3 topL = entity.localToWorld(new Vec3(-5.4, 11.4, 3.8))
                .subtract(origin);
        Vec3 botR = entity.localToWorld(new Vec3(5.4, 2.4, 3.8))
                .subtract(origin);
        Vec3 topR = entity.localToWorld(new Vec3(5.4, 11.4, 3.8))
                .subtract(origin);
        Vec3 botL = entity.localToWorld(new Vec3(-5.4, 2.4, 3.8))
                .subtract(origin);
        Vec3 frontUp = front.add(0, 0.9, 0);
        Vec3 frontDown = front.add(0, -0.9, 0);
        if (stage == 0 || stage == 2) {
            quad(vc, matrix, normal,
                    topL, frontUp, botR, frontDown, 232, 236, 242, alpha);
        }
        if (stage == 1 || stage == 2) {
            quad(vc, matrix, normal,
                    topR, frontUp, botL, frontDown, 145, 42, 185, alpha);
        }
    }

    static void vertex(VertexConsumer vc, Matrix4f matrix, Matrix3f normal,
                       Vec3 p, int r, int g, int b, int alpha) {
        vc.vertex(matrix, (float) p.x, (float) p.y, (float) p.z)
                .color(r, g, b, alpha)
                .uv(0.5F, 0.5F)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(FULL_LIGHT)
                .normal(normal, 0.0F, 1.0F, 0.0F)
                .endVertex();
    }

    static void quad(VertexConsumer vc, Matrix4f matrix, Matrix3f normal,
                     Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                     int r, int g, int bl, int alpha) {
        vertex(vc, matrix, normal, a, r, g, bl, alpha);
        vertex(vc, matrix, normal, b, r, g, bl, alpha);
        vertex(vc, matrix, normal, c, r, g, bl, alpha);
        vertex(vc, matrix, normal, d, r, g, bl, alpha);
    }

    /** Square prism between two points (beams / laser / branches). */
    static void prism(VertexConsumer vc, Matrix4f matrix, Matrix3f normal,
                      Vec3 from, Vec3 to, float half,
                      int r, int g, int b, int alpha) {
        Vec3 dir = to.subtract(from);
        if (dir.lengthSqr() < 0.0001) {
            return;
        }
        dir = dir.normalize();
        Vec3 ref = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0)
                : new Vec3(0, 1, 0);
        Vec3 side1 = dir.cross(ref).normalize().scale(half);
        Vec3 side2 = dir.cross(side1).normalize().scale(half);
        Vec3[] offs = {side1.add(side2), side1.subtract(side2),
                side1.scale(-1).subtract(side2),
                side1.scale(-1).add(side2)};
        for (int i = 0; i < 4; i++) {
            Vec3 o1 = offs[i];
            Vec3 o2 = offs[(i + 1) % 4];
            quad(vc, matrix, normal, from.add(o1), from.add(o2),
                    to.add(o2), to.add(o1), r, g, b, alpha);
        }
    }

    static void ring(VertexConsumer vc, Matrix4f matrix, Matrix3f normal,
                     Vec3 center, float inner, float outer,
                     int r, int g, int b, int alpha) {
        int segments = 36;
        for (int i = 0; i < segments; i++) {
            double a0 = i * Math.PI * 2.0 / segments;
            double a1 = (i + 1) * Math.PI * 2.0 / segments;
            quad(vc, matrix, normal,
                    center.add(Math.cos(a0) * inner, 0,
                            Math.sin(a0) * inner),
                    center.add(Math.cos(a1) * inner, 0,
                            Math.sin(a1) * inner),
                    center.add(Math.cos(a1) * outer, 0,
                            Math.sin(a1) * outer),
                    center.add(Math.cos(a0) * outer, 0,
                            Math.sin(a0) * outer),
                    r, g, b, alpha);
        }
    }

    static void sphere(VertexConsumer vc, Matrix4f matrix, Matrix3f normal,
                       Vec3 center, float radius,
                       int r, int g, int b, int alpha) {
        int lat = 10;
        int lon = 16;
        for (int i = 0; i < lat; i++) {
            double p0 = -Math.PI / 2 + Math.PI * i / lat;
            double p1 = -Math.PI / 2 + Math.PI * (i + 1) / lat;
            for (int j = 0; j < lon; j++) {
                double t0 = Math.PI * 2.0 * j / lon;
                double t1 = Math.PI * 2.0 * (j + 1) / lon;
                quad(vc, matrix, normal,
                        spherePoint(center, radius, p0, t0),
                        spherePoint(center, radius, p0, t1),
                        spherePoint(center, radius, p1, t1),
                        spherePoint(center, radius, p1, t0),
                        r, g, b, alpha);
            }
        }
    }

    private static Vec3 spherePoint(Vec3 center, float radius,
                                    double phi, double theta) {
        return center.add(
                Math.cos(phi) * Math.cos(theta) * radius,
                Math.sin(phi) * radius,
                Math.cos(phi) * Math.sin(theta) * radius);
    }


    static void drawTreeMesh(VertexConsumer vc, PoseStack pose,
                             int group, int light) {
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        int start = GreatTreeMeshData.GROUP_START[group];
        int end = start + GreatTreeMeshData.GROUP_COUNT[group];
        for (int i = start; i < end; i++) {
            int colour = GreatTreeMeshData.COLORS[i];
            int a = (colour >>> 24) & 255;
            int r = (colour >> 16) & 255;
            int g = (colour >> 8) & 255;
            int b = colour & 255;
            float nx = GreatTreeMeshData.NORMALS[i * 3];
            float ny = GreatTreeMeshData.NORMALS[i * 3 + 1];
            float nz = GreatTreeMeshData.NORMALS[i * 3 + 2];
            for (int k = 0; k < 4; k++) {
                int base = i * 12 + k * 3;
                vc.vertex(matrix, GreatTreeMeshData.VERTS[base],
                                GreatTreeMeshData.VERTS[base + 1],
                                GreatTreeMeshData.VERTS[base + 2])
                        .color(r, g, b, a)
                        .uv(0.5F, 0.5F)
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(light)
                        .normal(normal, nx, ny, nz)
                        .endVertex();
            }
        }
    }


    /** Great tree: Radius-08 radius_tree GeckoLib model. */
    public static class GreatTreeRenderer
            extends GeoEntityRenderer<RadiusGreatTreeEntity> {

        public GreatTreeRenderer(EntityRendererProvider.Context context) {
            super(context, new TreeModel());
            this.shadowRadius = 0.0F;
        }

        static class TreeModel extends GeoModel<RadiusGreatTreeEntity> {
            @Override
            public ResourceLocation getModelResource(
                    RadiusGreatTreeEntity entity) {
                return new ResourceLocation("saomod",
                        "geo/entity/radius_tree.geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(
                    RadiusGreatTreeEntity entity) {
                return new ResourceLocation("saomod",
                        "textures/entity/radius_tree.png");
            }

            @Override
            public ResourceLocation getAnimationResource(
                    RadiusGreatTreeEntity entity) {
                return new ResourceLocation("saomod",
                        "animations/entity/radius_tree.animation.json");
            }
        }

        @Override
        public boolean shouldRender(RadiusGreatTreeEntity entity,
                                    Frustum frustum,
                                    double x, double y, double z) {
            return frustum.isVisible(
                    entity.getBoundingBox().inflate(16.0, 4.0, 16.0))
                    && entity.distanceToSqr(x, y, z) < 220.0 * 220.0;
        }
    }

    /** Hair/arm part hitboxes are invisible. */
    public static class PartRenderer
            extends EntityRenderer<RadiusPartEntity> {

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
            return false;
        }

        @Override
        public void render(RadiusPartEntity entity, float entityYaw,
                           float partialTick, PoseStack pose,
                           MultiBufferSource buffers, int packedLight) {
        }
    }

    /** Erupted branch renderer (visual only, no hitbox). */
    public static class BranchRenderer
            extends EntityRenderer<RadiusBranchEntity> {

        public BranchRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.0F;
        }

        @Override
        public ResourceLocation getTextureLocation(
                RadiusBranchEntity entity) {
            return WHITE;
        }

        @Override
        public void render(RadiusBranchEntity entity, float entityYaw,
                           float partialTick, PoseStack pose,
                           MultiBufferSource buffers, int packedLight) {
            float age = entity.tickCount + partialTick;
            float grow = Math.min(1.0F, age / 7.0F);
            // Ease-out-back eruption, then sink away at end of life.
            float back = 1.0F + 2.2F * (float) Math.pow(grow - 1.0F, 3)
                    + 1.2F * (float) Math.pow(grow - 1.0F, 2);
            float sink = age > RadiusBranchEntity.LIFE_TICKS - 18
                    ? Math.max(0.0F, (RadiusBranchEntity.LIFE_TICKS - age)
                            / 18.0F)
                    : 1.0F;
            float scaleY = Math.max(0.02F, back) * sink;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-entityYaw));
            pose.scale(1.0F, scaleY, 1.0F);
            VertexConsumer vc = buffers.getBuffer(
                    RenderType.entityCutoutNoCull(WHITE));
            drawTreeMesh(vc, pose, 2, packedLight);
            drawTreeMesh(vc, pose, 3, FULL_LIGHT);
            pose.popPose();
            super.render(entity, entityYaw, partialTick, pose, buffers,
                    packedLight);
        }
    }
}
