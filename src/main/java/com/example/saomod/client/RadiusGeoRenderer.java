package com.example.saomod.client;

import com.example.saomod.entity.RadiusBossEntity;
import com.example.saomod.entity.RadiusGeoEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * Renderer for the GeckoLib-model Radius (saomod:radius).
 * Model/texture/animation come from the approved four-view build;
 * AutoGlowingGeoLayer lights the gems/eyes/red lines from
 * radius_glowmask.png. Beam/barrier/laser/telegraph effects are
 * additive-style quads through MultiBufferSource (no raw VBO, so
 * shader packs keep working), reusing RadiusBossRenderer helpers.
 */
public class RadiusGeoRenderer extends GeoEntityRenderer<RadiusGeoEntity> {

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
        super(context, new Model());
        this.shadowRadius = 3.4F;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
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
        super.render(entity, entityYaw, partialTick, pose, buffers,
                packedLight);
        drawEffects(entity, partialTick, pose, buffers);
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

    static class Model extends GeoModel<RadiusGeoEntity> {
        @Override
        public ResourceLocation getModelResource(RadiusGeoEntity mob) {
            return new ResourceLocation("saomod",
                    "geo/entity/radius.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(RadiusGeoEntity mob) {
            return new ResourceLocation("saomod",
                    "textures/entity/radius/radius.png");
        }

        @Override
        public ResourceLocation getAnimationResource(RadiusGeoEntity mob) {
            return new ResourceLocation("saomod",
                    "animations/entity/radius.animation.json");
        }
    }
}
