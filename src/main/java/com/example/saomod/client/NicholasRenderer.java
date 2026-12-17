package com.example.saomod.client;

import com.example.saomod.entity.NicholasEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix537: 背教者ニコラス (floor 35 / giant-fir event), WinterNicholas-01
 * GeckoLib model. Geo / animation / texture used byte-for-byte; no
 * glow layer (that would need a derived texture). Culling box is
 * inflated well past the 2.8x10.5 hitbox: the model is ~8.1 wide
 * and the swinging arms / blizzard pose reach further.
 */
public class NicholasRenderer extends GeoEntityRenderer<NicholasEntity> {

    public NicholasRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 3.0F;
    }

    static class Model extends GeoModel<NicholasEntity> {
        @Override
        public ResourceLocation getModelResource(NicholasEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/winter_nicholas.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(NicholasEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/winter_nicholas.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                NicholasEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/winter_nicholas.animation.json");
        }
    }

    @Override
    public boolean shouldRender(NicholasEntity entity, Frustum frustum,
                                double x, double y, double z) {
        return frustum.isVisible(
                entity.getBoundingBox().inflate(6.0, 4.0, 6.0))
                && entity.distanceToSqr(x, y, z) < 200.0 * 200.0;
    }
}
