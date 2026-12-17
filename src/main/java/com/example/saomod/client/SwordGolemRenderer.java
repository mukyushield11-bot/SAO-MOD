package com.example.saomod.client;

import com.example.saomod.entity.SwordGolemEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix537: ソードゴーレム, GoldenSwordGolem-01 GeckoLib model. Geo /
 * animation / texture used byte-for-byte; no glow layer (the preview's
 * glow / blade trails are preview-only). Culling box is inflated well
 * past the 4.0x10.5 hitbox: the blade arms span ~13.3 and sweep
 * further in the spin.
 */
public class SwordGolemRenderer extends GeoEntityRenderer<SwordGolemEntity> {

    public SwordGolemRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 4.0F;
    }

    static class Model extends GeoModel<SwordGolemEntity> {
        @Override
        public ResourceLocation getModelResource(SwordGolemEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/golden_sword_golem.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(SwordGolemEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/golden_sword_golem.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                SwordGolemEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/golden_sword_golem.animation.json");
        }
    }

    @Override
    public boolean shouldRender(SwordGolemEntity entity, Frustum frustum,
                                double x, double y, double z) {
        return frustum.isVisible(
                entity.getBoundingBox().inflate(8.0, 4.0, 8.0))
                && entity.distanceToSqr(x, y, z) < 200.0 * 200.0;
    }
}
