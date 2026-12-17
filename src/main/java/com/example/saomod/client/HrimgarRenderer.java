package com.example.saomod.client;

import com.example.saomod.entity.HrimgarEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix529: Hrimgar the Frostfang Warlord (floor 14). User asset
 * geo / animation / texture used byte-for-byte. No glow layer:
 * that would need a derived glowmask texture (asset modification);
 * emissive parts are in the texture as supplied.
 */
public class HrimgarRenderer extends GeoEntityRenderer<HrimgarEntity> {

    private static final String ID = HrimgarEntity.ID;

    public HrimgarRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 2.0F;
    }

    static class Model extends GeoModel<HrimgarEntity> {
        @Override
        public ResourceLocation getModelResource(HrimgarEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/" + ID + ".geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(HrimgarEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/" + ID + ".png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                HrimgarEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/" + ID + ".animation.json");
        }
    }

    /** The death clip collapses the body; no vanilla tip-over. */
    @Override
    protected float getDeathMaxRotation(HrimgarEntity entity) {
        return 0.0F;
    }

    @Override
    public boolean shouldRender(HrimgarEntity entity, Frustum frustum,
                                double x, double y, double z) {
        return frustum.isVisible(
                entity.getBoundingBox().inflate(5.0, 3.0, 5.0))
                && entity.distanceToSqr(x, y, z) < 200.0 * 200.0;
    }
}
