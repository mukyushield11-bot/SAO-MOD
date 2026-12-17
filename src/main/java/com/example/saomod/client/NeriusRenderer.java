package com.example.saomod.client;

import com.example.saomod.entity.NeriusEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix539: Nerius the Evil Treant (floor 3), Nerius-02 GeckoLib
 * model. Geo / animation / texture used byte-for-byte; no glow
 * layer (that would need a derived glowmask texture).
 */
public class NeriusRenderer extends GeoEntityRenderer<NeriusEntity> {

    public NeriusRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 3.0F;
    }

    static class Model extends GeoModel<NeriusEntity> {
        @Override
        public ResourceLocation getModelResource(NeriusEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/nerius.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(NeriusEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/nerius.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                NeriusEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/nerius.animation.json");
        }
    }

    @Override
    public boolean shouldRender(NeriusEntity entity, Frustum frustum,
                                double x, double y, double z) {
        return frustum.isVisible(
                entity.getBoundingBox().inflate(10.0, 6.0, 10.0))
                && entity.distanceToSqr(x, y, z) < 200.0 * 200.0;
    }
}
