package com.example.saomod.client;

import com.example.saomod.entity.WythegeEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix540: Wythege the Hippocampus (floor 4), Wythege-01
 * GeckoLib model. Geo / animation / texture used
 * byte-for-byte; no glow layer (that would need a derived
 * glowmask texture).
 */
public class WythegeRenderer extends GeoEntityRenderer<WythegeEntity> {

    public WythegeRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 3.0F;
    }

    static class Model extends GeoModel<WythegeEntity> {
        @Override
        public ResourceLocation getModelResource(WythegeEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/wythege.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(WythegeEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/wythege.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                WythegeEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/wythege.animation.json");
        }
    }

    @Override
    public boolean shouldRender(WythegeEntity entity, Frustum frustum,
                                double x, double y, double z) {
        return frustum.isVisible(
                entity.getBoundingBox().inflate(12.0, 6.0, 12.0))
                && entity.distanceToSqr(x, y, z) < 200.0 * 200.0;
    }
}
