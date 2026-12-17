package com.example.saomod.client;

import com.example.saomod.entity.FatalScytheEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix534: The Fatal Scythe (underground / floor 90), FatalScythe-01 GeckoLib model.
 * Geo / animation / texture used byte-for-byte; no glow
 * layer (that would need a derived glowmask texture).
 */
public class FatalScytheRenderer extends GeoEntityRenderer<FatalScytheEntity> {

    public FatalScytheRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 3.0F;
    }

    static class Model extends GeoModel<FatalScytheEntity> {
        @Override
        public ResourceLocation getModelResource(FatalScytheEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/fatal_scythe.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(FatalScytheEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/fatal_scythe.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                FatalScytheEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/fatal_scythe.animation.json");
        }
    }

    @Override
    public boolean shouldRender(FatalScytheEntity entity, Frustum frustum,
                                double x, double y, double z) {
        return frustum.isVisible(
                entity.getBoundingBox().inflate(8.0, 4.0, 8.0))
                && entity.distanceToSqr(x, y, z) < 200.0 * 200.0;
    }
}
