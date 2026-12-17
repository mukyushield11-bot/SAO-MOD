package com.example.saomod.client;

import com.example.saomod.entity.IrrationalCubeEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix543: The Irrational Cube (floor 6), IrrationalCube-01
 * GeckoLib model. Geo / animation / texture used
 * byte-for-byte; no glow layer (that would need a derived
 * glowmask texture). The 27 piece bones are driven by the
 * server-synced CubeFight.frame() poses (position in model
 * units, rotation in degrees, same sign convention as the
 * supplied animation JSON), interpolated between the last
 * two synced frames; the root clip (idle/awaken/hit/defeat)
 * plays through the normal controller.
 */
public class IrrationalCubeRenderer
        extends GeoEntityRenderer<IrrationalCubeEntity> {

    public IrrationalCubeRenderer(
            EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 5.0F;
    }

    static class Model extends GeoModel<IrrationalCubeEntity> {
        @Override
        public ResourceLocation getModelResource(
                IrrationalCubeEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/irrational_cube.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(
                IrrationalCubeEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/irrational_cube.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                IrrationalCubeEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/irrational_cube"
                            + ".animation.json");
        }

        @Override
        public void setCustomAnimations(
                IrrationalCubeEntity animatable, long instanceId,
                AnimationState<IrrationalCubeEntity> state) {
            super.setCustomAnimations(animatable, instanceId,
                    state);
            float[][] poses = animatable.clientPoses();
            float[][] prev = animatable.clientPrevPoses();
            double partial = state.getPartialTick();
            long now = Minecraft.getInstance().level != null
                    ? Minecraft.getInstance().level.getGameTime()
                    : 0L;
            double t = poses == null ? 0.0
                    : Math.max(0.0, Math.min(1.0,
                            now - animatable.clientPoseTick()
                                    + partial));
            for (int i = 0; i < 27; i++) {
                CoreGeoBone bone = getAnimationProcessor()
                        .getBone(String.format("piece_%02d", i));
                if (bone == null) {
                    continue;
                }
                if (poses == null) {
                    bone.setPosX(0.0F);
                    bone.setPosY(0.0F);
                    bone.setPosZ(0.0F);
                    bone.setRotX(0.0F);
                    bone.setRotY(0.0F);
                    bone.setRotZ(0.0F);
                    continue;
                }
                float[] cur = poses[i];
                float[] old = prev != null ? prev[i] : cur;
                bone.setPosX(lerp(old[0], cur[0], t));
                bone.setPosY(lerp(old[1], cur[1], t));
                bone.setPosZ(lerp(old[2], cur[2], t));
                bone.setRotX((float) Math.toRadians(
                        lerpAngle(old[3], cur[3], t)));
                bone.setRotY((float) Math.toRadians(
                        lerpAngle(old[4], cur[4], t)));
                bone.setRotZ((float) Math.toRadians(
                        lerpAngle(old[5], cur[5], t)));
            }
        }

        private static float lerp(float a, float b, double t) {
            return (float) (a + (b - a) * t);
        }

        private static float lerpAngle(float a, float b, double t) {
            double d = (b - a) % 360.0;
            if (d > 180.0) {
                d -= 360.0;
            } else if (d < -180.0) {
                d += 360.0;
            }
            return (float) (a + d * t);
        }
    }

    @Override
    public boolean shouldRender(IrrationalCubeEntity entity,
                                Frustum frustum, double x,
                                double y, double z) {
        AABB box = entity.getBoundingBox().inflate(10.0, 6.0, 10.0);
        return frustum.isVisible(box)
                && entity.distanceToSqr(x, y, z) < 220.0 * 220.0;
    }

    @Override
    protected float getDeathMaxRotation(
            IrrationalCubeEntity entity) {
        return 0.0F;
    }
}
