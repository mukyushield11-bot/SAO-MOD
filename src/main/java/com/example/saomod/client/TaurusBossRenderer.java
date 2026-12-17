package com.example.saomod.client;

import com.example.saomod.entity.TaurusBossEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix538: floor-2 Taurus kings (TaurusKings-01 GeckoLib models).
 * Geo / animation / texture used byte-for-byte per unit id; no
 * glow layer (that would need a derived texture). Culling box is
 * inflated well past the hitbox: the models are 7.8-11.1 blocks
 * tall with wide weapons.
 */
public class TaurusBossRenderer
        extends GeoEntityRenderer<TaurusBossEntity> {

    public TaurusBossRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 3.0F;
    }

    static class Model extends GeoModel<TaurusBossEntity> {
        @Override
        public ResourceLocation getModelResource(
                TaurusBossEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/" + entity.unit().id() + ".geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(
                TaurusBossEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/" + entity.unit().id() + ".png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                TaurusBossEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/" + entity.unit().id()
                            + ".animation.json");
        }
    }

    @Override
    public boolean shouldRender(TaurusBossEntity entity,
                                Frustum frustum,
                                double x, double y, double z) {
        return frustum.isVisible(
                entity.getBoundingBox().inflate(8.0, 6.0, 8.0))
                && entity.distanceToSqr(x, y, z) < 200.0 * 200.0;
    }

    @Override
    protected float getDeathMaxRotation(TaurusBossEntity entity) {
        return 0.0F; // defeat clip, no vanilla tip-over
    }
}
