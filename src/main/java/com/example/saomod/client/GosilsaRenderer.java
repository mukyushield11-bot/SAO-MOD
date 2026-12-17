package com.example.saomod.client;

import com.example.saomod.entity.GosilsaEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * fix528: Gosilsa the Bull-Headed Tormentor (floor 71). GeckoLib
 * model converted from the former floor-2 voxel art (palette
 * atlas texture); eyes / chest gem / cleaver runes glow via the
 * _glowmask texture (AutoGlowingGeoLayer, as KitRenderer).
 */
public class GosilsaRenderer extends GeoEntityRenderer<GosilsaEntity> {

    private static final String ID = GosilsaEntity.ID;

    public GosilsaRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 2.0F;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    static class Model extends GeoModel<GosilsaEntity> {
        @Override
        public ResourceLocation getModelResource(GosilsaEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/" + ID + ".geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(GosilsaEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/" + ID + ".png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                GosilsaEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/" + ID + ".animation.json");
        }
    }

    /** The death clip collapses the body; no vanilla tip-over. */
    @Override
    protected float getDeathMaxRotation(GosilsaEntity entity) {
        return 0.0F;
    }

    @Override
    public boolean shouldRender(GosilsaEntity entity, Frustum frustum,
                                double x, double y, double z) {
        return frustum.isVisible(
                entity.getBoundingBox().inflate(4.0, 2.0, 4.0))
                && entity.distanceToSqr(x, y, z) < 200.0 * 200.0;
    }
}
