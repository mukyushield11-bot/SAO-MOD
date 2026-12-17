package com.example.saomod.client;

import com.example.saomod.entity.FuscusEntity;
import com.example.saomod.entity.FuscusLinesEntity;
import com.example.saomod.entity.FuscusTrapEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix542: Fuscus the Vacant Colossus (floor 5), Fuscus-01
 * GeckoLib models. Geo / animation / texture used
 * byte-for-byte; no glow layer (that would need a derived
 * glowmask texture -- the red weak sigil is in the supplied
 * texture/animation). Trap hand/foot share the body texture;
 * the blue floor lines are a static model.
 */
public class FuscusRenderer extends GeoEntityRenderer<FuscusEntity> {

    public FuscusRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 6.0F;
    }

    static class Model extends GeoModel<FuscusEntity> {
        @Override
        public ResourceLocation getModelResource(FuscusEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/fuscus.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(
                FuscusEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/fuscus.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                FuscusEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/fuscus.animation.json");
        }
    }

    @Override
    public boolean shouldRender(FuscusEntity entity, Frustum frustum,
                                double x, double y, double z) {
        // Body ~20 wide x ~18 tall, lines reach 17 in front.
        AABB box = entity.getBoundingBox().inflate(14.0, 6.0, 14.0);
        return frustum.isVisible(box)
                && entity.distanceToSqr(x, y, z) < 220.0 * 220.0;
    }

    @Override
    protected float getDeathMaxRotation(FuscusEntity entity) {
        return 0.0F; // no vanilla tip-over for an 18-block colossus
    }

    /** Rock hand/foot trap (model switches by move). */
    public static class TrapRenderer
            extends GeoEntityRenderer<FuscusTrapEntity> {
        public TrapRenderer(EntityRendererProvider.Context context) {
            super(context, new TrapModel());
            this.shadowRadius = 2.0F;
        }

        @Override
        public boolean shouldRender(FuscusTrapEntity entity,
                                    Frustum frustum, double x,
                                    double y, double z) {
            if (!entity.isVisiblePhase()) {
                return false;
            }
            AABB box = entity.getBoundingBox()
                    .inflate(6.0, 10.0, 6.0);
            return frustum.isVisible(box)
                    && entity.distanceToSqr(x, y, z)
                            < 220.0 * 220.0;
        }
    }

    static class TrapModel extends GeoModel<FuscusTrapEntity> {
        @Override
        public ResourceLocation getModelResource(
                FuscusTrapEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/" + (entity.isHand()
                            ? "fuscus_hand" : "fuscus_foot")
                            + ".geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(
                FuscusTrapEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/fuscus.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                FuscusTrapEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/" + (entity.isHand()
                            ? "fuscus_hand" : "fuscus_foot")
                            + ".animation.json");
        }
    }

    /** Blue floor lines (static). */
    public static class LinesRenderer
            extends GeoEntityRenderer<FuscusLinesEntity> {
        public LinesRenderer(EntityRendererProvider.Context context) {
            super(context, new LinesModel());
            this.shadowRadius = 0.0F;
        }

        @Override
        public boolean shouldRender(FuscusLinesEntity entity,
                                    Frustum frustum, double x,
                                    double y, double z) {
            AABB box = entity.getBoundingBox()
                    .inflate(16.0, 2.0, 16.0);
            return frustum.isVisible(box)
                    && entity.distanceToSqr(x, y, z)
                            < 220.0 * 220.0;
        }
    }

    static class LinesModel extends GeoModel<FuscusLinesEntity> {
        @Override
        public ResourceLocation getModelResource(
                FuscusLinesEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/fuscus_lines.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(
                FuscusLinesEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/fuscus_lines.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                FuscusLinesEntity entity) {
            // Host-side empty animation (the ZIP ships no
            // animation file for the static lines).
            return new ResourceLocation("saomod",
                    "animations/entity/fuscus_lines.animation.json");
        }
    }
}
