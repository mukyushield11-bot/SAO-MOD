package com.example.saomod.client;

import com.example.saomod.entity.RadiusBossEntity;
import com.example.saomod.entity.RadiusBranchEntity;
import com.example.saomod.entity.RadiusGreatTreeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * fix477: renderer for An Incarnate of the Radius. The body is the
 * baked voxel mesh in {@link RadiusMeshData} (16.6k vertex-coloured
 * quads in 8 groups), submitted through MultiBufferSource like the
 * other bosses so shader packs keep working. Wings flap and the
 * arm+sword groups swing from the synced attack state; beams, the
 * eye laser, barrier and telegraphs are procedural quads drawn
 * from the same synced state. Judgement is all server-side.
 */
public class RadiusBossRenderer extends EntityRenderer<RadiusBossEntity> {

    private static final ResourceLocation WHITE =
            new ResourceLocation("minecraft", "textures/block/snow.png");
    private static final int FULL_LIGHT = 15728880;

    // Group pivots from RADIUS_SPEC.md (model-local, +Z front).
    private static final float[][] PIVOTS = {
            {0, 0, 0},
            {-2.46F, 6.74F, 0.46F}, {2.51F, 6.74F, 0.46F},
            {-2.46F, 5.69F, 0.46F}, {2.51F, 5.69F, 0.46F},
            {-3.13F, 5.50F, 1.63F}, {3.18F, 5.50F, 1.63F},
            {0, 0, 0}};

    public RadiusBossRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 3.4F;
    }

    @Override
    public ResourceLocation getTextureLocation(RadiusBossEntity entity) {
        return WHITE;
    }

    @Override
    public boolean shouldRender(RadiusBossEntity entity, Frustum frustum,
                                double x, double y, double z) {
        // 14.35-wide body: never cull while any part could be visible.
        AABB box = entity.getBoundingBox().inflate(9.0, 2.0, 9.0);
        return frustum.isVisible(box)
                && entity.distanceToSqr(x, y, z) < 220.0 * 220.0;
    }

    @Override
    public void render(RadiusBossEntity entity, float entityYaw,
                       float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight) {
        float time = entity.tickCount + partialTick;
        int state = entity.getState();
        float age = entity.stateAge(partialTick);
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-entityYaw));
        if (entity.deathTime > 0) {
            pose.mulPose(Axis.XP.rotationDegrees(
                    -80.0F * Math.min(1.0F,
                            (entity.deathTime + partialTick) / 19.0F)));
        }
        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityCutoutNoCull(WHITE));
        // Core + glow (glow is fullbright and pulses while charging).
        drawGroup(vc, pose, 0, packedLight, overlay, 1.0F);
        float glowPulse = 1.0F;
        if (state == RadiusBossEntity.STATE_BEAM
                || state == RadiusBossEntity.STATE_LASER
                || state == RadiusBossEntity.STATE_HEAL) {
            glowPulse = 1.25F + 0.35F * Mth.sin(time * 0.9F);
        }
        drawGroup(vc, pose, 7, FULL_LIGHT, overlay, glowPulse);
        // Wings flap (upper/lower with phase lag; spread while
        // charging a beam or healing).
        float spread = (state == RadiusBossEntity.STATE_BEAM
                || state == RadiusBossEntity.STATE_HEAL) ? 0.20F : 0.0F;
        float flapUp = Mth.sin(time * 0.131F) * 0.14F + spread;
        float flapLow = Mth.sin(time * 0.131F - 0.8F) * 0.10F + spread;
        drawGroupRotated(vc, pose, 1, 0.0F, -flapUp, packedLight, overlay);
        drawGroupRotated(vc, pose, 2, 0.0F, flapUp, packedLight, overlay);
        drawGroupRotated(vc, pose, 3, 0.0F, -flapLow, packedLight, overlay);
        drawGroupRotated(vc, pose, 4, 0.0F, flapLow, packedLight, overlay);
        // Arms + swords.
        float[] white = armPose(entity, state, age, time, -1);
        float[] black = armPose(entity, state, age, time, 1);
        drawGroupRotated(vc, pose, 5, white[0], white[1],
                packedLight, overlay);
        drawGroupRotated(vc, pose, 6, black[0], black[1],
                packedLight, overlay);
        pose.popPose();

        drawEffects(entity, state, age, time, partialTick, pose, buffers);
        super.render(entity, entityYaw, partialTick, pose, buffers,
                packedLight);
    }

    /**
     * Arm rotation {xPitch, zRoll} for one side (-1 white sword on
     * model -X, +1 black sword on +X). Positive pitch swings the
     * arm backward (windup), negative forward (slash); roll is
     * side-signed so positive factor = raised outward.
     */
    private float[] armPose(RadiusBossEntity entity, int state, float age,
                            float time, int side) {
        float ax;
        float azFactor;
        switch (state) {
            case RadiusBossEntity.STATE_COMBO -> {
                // Keyframes {tick, pitch, rollFactor}: white slashes
                // first, black second, both cross on the third hit.
                float[][] keys = side < 0
                        ? new float[][]{{0, 0, 0.06F}, {10, 0.55F, 0.95F},
                                {16, -0.50F, -0.75F}, {26, -0.30F, -0.40F},
                                {38, 0.60F, 1.00F}, {44, 0.60F, 1.00F},
                                {50, -0.65F, -0.90F}, {58, 0, 0.06F}}
                        : new float[][]{{0, 0, 0.06F}, {14, 0.20F, 0.40F},
                                {24, 0.55F, 0.95F}, {32, -0.50F, -0.75F},
                                {38, 0.60F, 1.00F}, {44, 0.60F, 1.00F},
                                {50, -0.65F, -0.90F}, {58, 0, 0.06F}};
                float[] v = keyframes(keys, age);
                ax = v[0];
                azFactor = v[1];
            }
            case RadiusBossEntity.STATE_BEAM -> {
                float raise = Math.min(1.0F,
                        age / RadiusBossEntity.BEAM_TELEGRAPH);
                ax = 0.30F * raise;
                azFactor = 0.06F + 0.55F * raise;
            }
            case RadiusBossEntity.STATE_LASER -> {
                ax = -0.35F;
                azFactor = 0.20F;
            }
            case RadiusBossEntity.STATE_BRANCH -> {
                if (side > 0) {
                    float[][] keys = {{0, 0, 0.06F},
                            {RadiusBossEntity.BRANCH_TELEGRAPH - 4,
                                    0.95F, 0.55F},
                            {RadiusBossEntity.BRANCH_TELEGRAPH + 2,
                                    -0.95F, 0.10F},
                            {RadiusBossEntity.BRANCH_TICKS, 0, 0.06F}};
                    float[] v = keyframes(keys, age);
                    ax = v[0];
                    azFactor = v[1];
                } else {
                    ax = 0.15F;
                    azFactor = 0.30F;
                }
            }
            case RadiusBossEntity.STATE_HEAL -> {
                float raise = Math.min(1.0F, age / 20.0F);
                ax = 0.25F * raise;
                azFactor = 0.06F + 1.20F * raise;
            }
            default -> {
                ax = Mth.sin(time * 0.05F + side) * 0.05F;
                azFactor = 0.06F + Mth.sin(time * 0.04F) * 0.03F;
            }
        }
        return new float[]{ax, side * azFactor};
    }

    private static float[] keyframes(float[][] keys, float age) {
        if (age <= keys[0][0]) {
            return new float[]{keys[0][1], keys[0][2]};
        }
        for (int i = 1; i < keys.length; i++) {
            if (age <= keys[i][0]) {
                float t = (age - keys[i - 1][0])
                        / Math.max(1.0F, keys[i][0] - keys[i - 1][0]);
                t = t * t * (3.0F - 2.0F * t); // smoothstep
                return new float[]{
                        Mth.lerp(t, keys[i - 1][1], keys[i][1]),
                        Mth.lerp(t, keys[i - 1][2], keys[i][2])};
            }
        }
        float[] last = keys[keys.length - 1];
        return new float[]{last[1], last[2]};
    }

    private void drawGroupRotated(VertexConsumer vc, PoseStack pose,
                                  int group, float ax, float az,
                                  int light, int overlay) {
        float[] pivot = PIVOTS[group];
        pose.pushPose();
        pose.translate(pivot[0], pivot[1], pivot[2]);
        pose.mulPose(Axis.XP.rotation(ax));
        pose.mulPose(Axis.ZP.rotation(az));
        pose.translate(-pivot[0], -pivot[1], -pivot[2]);
        drawGroup(vc, pose, group, light, overlay, 1.0F);
        pose.popPose();
    }

    private void drawGroup(VertexConsumer vc, PoseStack pose, int group,
                           int light, int overlay, float colourScale) {
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        int start = RadiusMeshData.GROUP_START[group];
        int end = start + RadiusMeshData.GROUP_COUNT[group];
        float[] verts = RadiusMeshData.VERTS;
        float[] normals = RadiusMeshData.NORMALS;
        int[] colours = RadiusMeshData.COLORS;
        for (int i = start; i < end; i++) {
            int colour = colours[i];
            int r = Math.min(255,
                    (int) (((colour >> 16) & 255) * colourScale));
            int g = Math.min(255,
                    (int) (((colour >> 8) & 255) * colourScale));
            int b = Math.min(255, (int) ((colour & 255) * colourScale));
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

    // ---- procedural effects (entity-local coordinates) ----
    private void drawEffects(RadiusBossEntity entity, int state, float age,
                             float time, float partialTick, PoseStack pose,
                             MultiBufferSource buffers) {
        Vec3 origin = new Vec3(
                Mth.lerp(partialTick, entity.xo, entity.getX()),
                Mth.lerp(partialTick, entity.yo, entity.getY()),
                Mth.lerp(partialTick, entity.zo, entity.getZ()));
        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityTranslucent(WHITE));
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();

        // Barrier sphere.
        float barrierAge = entity.barrierAge(partialTick);
        if (barrierAge >= 0
                && barrierAge <= RadiusBossEntity.BARRIER_VISUAL + 4) {
            float fade = 1.0F - barrierAge
                    / (RadiusBossEntity.BARRIER_VISUAL + 4.0F);
            sphere(vc, matrix, normal, new Vec3(0, 4.5, 0), 5.4F,
                    255, 70, 80, (int) (110 * fade));
        }

        Vec3 aim = entity.getAim().subtract(origin);
        if (state == RadiusBossEntity.STATE_BEAM) {
            if (age < RadiusBossEntity.BEAM_TELEGRAPH) {
                for (Vec3 orb : RadiusBossEntity.ORBS) {
                    Vec3 from = entity.localToWorld(orb).subtract(origin);
                    prism(vc, matrix, normal, from, aim, 0.035F,
                            255, 90, 90, 70);
                }
            } else {
                // Only the latest shot is drawn: AIM holds that
                // shot's fixed endpoint, so older beams would
                // visibly bend toward the newest endpoint.
                int i = entity.getBeamIndex();
                if (i >= 0 && i < RadiusBossEntity.BEAM_COUNT) {
                    float fired = age - (RadiusBossEntity.BEAM_TELEGRAPH
                            + i * RadiusBossEntity.BEAM_INTERVAL);
                    if (fired >= 0 && fired <= 7) {
                        int alpha = (int) (220 * (1.0F - fired / 8.0F));
                        Vec3 from = entity.localToWorld(
                                RadiusBossEntity.ORBS[i]).subtract(origin);
                        prism(vc, matrix, normal, from, aim, 0.30F,
                                255, 40, 55, alpha / 2);
                        prism(vc, matrix, normal, from, aim, 0.13F,
                                255, 235, 235, alpha);
                    }
                }
            }
        } else if (state == RadiusBossEntity.STATE_LASER) {
            Vec3 eye = entity.localToWorld(RadiusBossEntity.EYE)
                    .subtract(origin);
            if (age < RadiusBossEntity.LASER_TELEGRAPH) {
                prism(vc, matrix, normal, eye, aim, 0.04F,
                        255, 90, 90, 90);
                ring(vc, matrix, normal, aim.add(0, 0.06, 0), 1.3F, 1.7F,
                        255, 60, 60, 160);
            } else {
                prism(vc, matrix, normal, eye, aim, 0.34F,
                        255, 40, 55, 110);
                prism(vc, matrix, normal, eye, aim, 0.15F,
                        255, 235, 235, 230);
                ring(vc, matrix, normal, aim.add(0, 0.06, 0), 0.0F, 1.8F,
                        255, 120, 40, 120);
            }
        } else if (state == RadiusBossEntity.STATE_BRANCH) {
            float pulse = 0.6F + 0.4F * Mth.sin(time * 0.8F);
            int alpha = age < RadiusBossEntity.BRANCH_TELEGRAPH
                    ? (int) (190 * pulse) : 90;
            for (Vec3 p : RadiusBossEntity.branchPositions(
                    entity.getAim())) {
                ring(vc, matrix, normal,
                        p.subtract(origin).add(0, 0.06, 0), 1.25F, 1.65F,
                        255, 50, 60, alpha);
            }
        } else if (state == RadiusBossEntity.STATE_HEAL) {
            ring(vc, matrix, normal, new Vec3(0, 0.15, 0), 4.6F, 5.1F,
                    190, 255, 215, 150);
            sphere(vc, matrix, normal, new Vec3(0, 4.5, 0), 5.6F,
                    190, 255, 215, 36);
        }
    }

    // ---- shared procedural geometry ----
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

    /** Great-tree vision renderer (translucent procedural tree). */
    public static class GreatTreeRenderer
            extends EntityRenderer<RadiusGreatTreeEntity> {

        public GreatTreeRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.0F;
        }

        @Override
        public ResourceLocation getTextureLocation(
                RadiusGreatTreeEntity entity) {
            return WHITE;
        }

        @Override
        public boolean shouldRender(RadiusGreatTreeEntity entity,
                                    Frustum frustum,
                                    double x, double y, double z) {
            return frustum.isVisible(
                    entity.getBoundingBox().inflate(6.0, 4.0, 6.0));
        }

        @Override
        public void render(RadiusGreatTreeEntity entity, float entityYaw,
                           float partialTick, PoseStack pose,
                           MultiBufferSource buffers, int packedLight) {
            float time = entity.tickCount + partialTick;
            float grow = Math.min(1.0F, time / 24.0F);
            grow = 1.0F - (1.0F - grow) * (1.0F - grow);
            pose.pushPose();
            pose.scale(1.0F, Math.max(0.02F, grow), 1.0F);
            pose.mulPose(Axis.ZP.rotation(Mth.sin(time * 0.03F) * 0.02F));
            VertexConsumer vc = buffers.getBuffer(
                    RenderType.entityTranslucent(WHITE));
            Matrix4f matrix = pose.last().pose();
            Matrix3f normal = pose.last().normal();
            // Trunk + branches (pale vision wood).
            prism(vc, matrix, normal, new Vec3(0, 0, 0),
                    new Vec3(0, 7.6, 0), 0.55F, 205, 225, 200, 185);
            for (int i = 0; i < 5; i++) {
                double ang = i * Math.PI * 2.0 / 5.0 + 0.5;
                Vec3 end = new Vec3(Math.cos(ang) * 2.6, 9.3,
                        Math.sin(ang) * 2.6);
                prism(vc, matrix, normal, new Vec3(0, 6.4, 0), end,
                        0.20F, 205, 225, 200, 170);
            }
            // Canopy.
            sphere(vc, matrix, normal, new Vec3(0, 9.6, 0), 3.4F,
                    185, 255, 210, 115);
            sphere(vc, matrix, normal, new Vec3(-2.1, 8.3, 0), 2.2F,
                    170, 245, 200, 105);
            sphere(vc, matrix, normal, new Vec3(2.1, 8.3, 0), 2.2F,
                    170, 245, 200, 105);
            sphere(vc, matrix, normal, new Vec3(0, 8.5, -2.1), 2.2F,
                    170, 245, 200, 105);
            sphere(vc, matrix, normal, new Vec3(0, 8.5, 2.1), 2.2F,
                    170, 245, 200, 105);
            sphere(vc, matrix, normal, new Vec3(0, 11.2, 0), 2.3F,
                    200, 255, 225, 120);
            pose.popPose();

            // Falling drop toward the boss (heal timer progress).
            Entity owner = Minecraft.getInstance().level == null ? null
                    : Minecraft.getInstance().level.getEntity(
                            entity.getOwnerId());
            if (owner instanceof RadiusBossEntity boss
                    && boss.getState() == RadiusBossEntity.STATE_HEAL) {
                float progress = Mth.clamp(
                        boss.stateAge(partialTick)
                                / RadiusBossEntity.HEAL_TICKS, 0.0F, 1.0F);
                Vec3 origin = new Vec3(
                        Mth.lerp(partialTick, entity.xo, entity.getX()),
                        Mth.lerp(partialTick, entity.yo, entity.getY()),
                        Mth.lerp(partialTick, entity.zo, entity.getZ()));
                Vec3 from = new Vec3(0, 10.2, 0);
                Vec3 to = boss.position().add(0, 8.6, 0).subtract(origin);
                float ease = progress * progress * (3.0F - 2.0F * progress);
                Vec3 drop = from.add(to.subtract(from).scale(ease));
                VertexConsumer vc2 = buffers.getBuffer(
                        RenderType.entityTranslucent(WHITE));
                Matrix4f m2 = pose.last().pose();
                Matrix3f n2 = pose.last().normal();
                prism(vc2, m2, n2, from, drop, 0.05F,
                        210, 255, 225, 90);
                sphere(vc2, m2, n2, drop, 0.42F, 235, 255, 240, 235);
                sphere(vc2, m2, n2, drop, 0.70F, 190, 255, 215, 80);
            }
            super.render(entity, entityYaw, partialTick, pose, buffers,
                    packedLight);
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
            Matrix4f matrix = pose.last().pose();
            Matrix3f normal = pose.last().normal();
            // Bent tapered trunk in segments, dark bark with a
            // glowing red core stripe.
            Vec3 prev = Vec3.ZERO;
            int segments = 5;
            for (int i = 1; i <= segments; i++) {
                float t = i / (float) segments;
                Vec3 point = new Vec3(t * t * 0.9F, t * 4.4F, 0);
                float half = 0.52F * (1.0F - t * 0.82F);
                prism(vc, matrix, normal, prev, point, half,
                        42, 29, 22, 255);
                prism(vc, matrix, normal,
                        prev.add(half * 0.8F, 0, 0),
                        point.add(half * 0.8F, 0, 0), half * 0.30F,
                        214, 22, 34, 255);
                prev = point;
            }
            // Side twigs.
            prism(vc, matrix, normal, new Vec3(0.25, 2.2, 0),
                    new Vec3(1.5, 3.4, 0.4), 0.13F, 42, 29, 22, 255);
            prism(vc, matrix, normal, new Vec3(0.45, 3.1, 0),
                    new Vec3(-0.7, 4.2, -0.3), 0.10F, 42, 29, 22, 255);
            pose.popPose();
            super.render(entity, entityYaw, partialTick, pose, buffers,
                    packedLight);
        }
    }
}
