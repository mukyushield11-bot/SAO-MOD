package com.example.saomod.client;

import com.example.saomod.entity.KagachiEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix533: Kagachi the Samurai Lord (floor 10), Kagachi-01 GeckoLib model.
 * Geo / animation / texture used byte-for-byte; no glow
 * layer (that would need a derived glowmask texture).
 */
public class KagachiRenderer extends GeoEntityRenderer<KagachiEntity> {

    public KagachiRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 2.2F;
    }

    static class Model extends GeoModel<KagachiEntity> {
        @Override
        public ResourceLocation getModelResource(KagachiEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/kagachi.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(KagachiEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/kagachi.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                KagachiEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/kagachi.animation.json");
        }
    }

    @Override
    public boolean shouldRender(KagachiEntity entity, Frustum frustum,
                                double x, double y, double z) {
        return frustum.isVisible(
                entity.getBoundingBox().inflate(8.0, 4.0, 8.0))
                && entity.distanceToSqr(x, y, z) < 200.0 * 200.0;
    }
}
