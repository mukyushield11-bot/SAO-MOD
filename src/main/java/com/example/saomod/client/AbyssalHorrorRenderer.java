package com.example.saomod.client;

import com.example.saomod.entity.AbyssalHorrorEntity;
import com.example.saomod.entity.AbyssalShardEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix538: Abyssal Horror (AbyssalHorror-01 GeckoLib model).
 * Geo / animation / texture used byte-for-byte; no glow layer
 * (that would need a derived texture). The body is not rendered
 * while split (escape phase, fight.bodyVisible()).
 */
public class AbyssalHorrorRenderer
        extends GeoEntityRenderer<AbyssalHorrorEntity> {

    public AbyssalHorrorRenderer(
            EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 4.0F;
    }

    static class Model extends GeoModel<AbyssalHorrorEntity> {
        @Override
        public ResourceLocation getModelResource(
                AbyssalHorrorEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/abyssal_horror.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(
                AbyssalHorrorEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/abyssal_horror.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                AbyssalHorrorEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/abyssal_horror.animation.json");
        }
    }

    @Override
    public boolean shouldRender(AbyssalHorrorEntity entity,
                                Frustum frustum,
                                double x, double y, double z) {
        return entity.isBodyVisible()
                && frustum.isVisible(entity.getBoundingBox()
                        .inflate(12.0, 8.0, 12.0))
                && entity.distanceToSqr(x, y, z) < 200.0 * 200.0;
    }


    @Override
    protected float getDeathMaxRotation(AbyssalHorrorEntity entity) {
        return 0.0F; // defeat clip, no vanilla tip-over
    }

    /** fix538: the twelve escape fragments (abyssal_shard). */
    public static class ShardRenderer
            extends GeoEntityRenderer<AbyssalShardEntity> {

        public ShardRenderer(EntityRendererProvider.Context context) {
            super(context, new ShardModel());
            this.shadowRadius = 0.3F;
        }

        static class ShardModel extends GeoModel<AbyssalShardEntity> {
            @Override
            public ResourceLocation getModelResource(
                    AbyssalShardEntity entity) {
                return new ResourceLocation("saomod",
                        "geo/entity/abyssal_shard.geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(
                    AbyssalShardEntity entity) {
                return new ResourceLocation("saomod",
                        "textures/entity/abyssal_shard.png");
            }

            @Override
            public ResourceLocation getAnimationResource(
                    AbyssalShardEntity entity) {
                return new ResourceLocation("saomod",
                        "animations/entity/abyssal_shard.animation.json");
            }
        }

        @Override
        public void render(AbyssalShardEntity entity, float yaw,
                           float partialTick, PoseStack poseStack,
                           MultiBufferSource buffer, int light) {
            float scale = Math.max(0.01F,
                    entity.getFragmentScale());
            poseStack.pushPose();
            poseStack.scale(scale, scale, scale);
            super.render(entity, yaw, partialTick, poseStack,
                    buffer, light);
            poseStack.popPose();
        }
    }
}
