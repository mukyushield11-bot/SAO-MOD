package com.example.saomod.client;

import com.example.saomod.entity.GleamEyesEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix533: The Gleam Eyes (floor 74), GleamEyes-01 GeckoLib model.
 * Geo / animation / texture used byte-for-byte; no glow
 * layer (that would need a derived glowmask texture).
 */
public class GleamEyesRenderer extends GeoEntityRenderer<GleamEyesEntity> {

    public GleamEyesRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 2.6F;
    }

    static class Model extends GeoModel<GleamEyesEntity> {
        @Override
        public ResourceLocation getModelResource(GleamEyesEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/gleam_eyes.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(GleamEyesEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/gleam_eyes.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                GleamEyesEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/gleam_eyes.animation.json");
        }
    }

    @Override
    public boolean shouldRender(GleamEyesEntity entity, Frustum frustum,
                                double x, double y, double z) {
        return frustum.isVisible(
                entity.getBoundingBox().inflate(8.0, 4.0, 8.0))
                && entity.distanceToSqr(x, y, z) < 200.0 * 200.0;
    }
}
