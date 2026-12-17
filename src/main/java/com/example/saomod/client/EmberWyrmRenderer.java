package com.example.saomod.client;

import com.example.saomod.entity.EmberWyrmEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix544: Agiela the Igneous Wyrm (floor 7), EmberWyrm-02
 * GeckoLib model. Geo / animation / texture used
 * byte-for-byte; no glow layer (that would need a derived
 * glowmask texture).
 */
public class EmberWyrmRenderer
        extends GeoEntityRenderer<EmberWyrmEntity> {

    public EmberWyrmRenderer(
            EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 3.5F;
    }

    static class Model extends GeoModel<EmberWyrmEntity> {
        @Override
        public ResourceLocation getModelResource(
                EmberWyrmEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/ember_wyrm.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(
                EmberWyrmEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/ember_wyrm.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                EmberWyrmEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/ember_wyrm.animation.json");
        }
    }

    @Override
    public boolean shouldRender(EmberWyrmEntity entity,
                                Frustum frustum,
                                double x, double y, double z) {
        return frustum.isVisible(
                entity.getBoundingBox().inflate(10.0, 8.0, 10.0))
                && entity.distanceToSqr(x, y, z) < 200.0 * 200.0;
    }
}
