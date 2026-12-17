package com.example.saomod.client;

import com.example.saomod.entity.IllfangEntity;
import com.example.saomod.entity.RuinSentinelEntity;
import com.example.saomod.entity.illfang.IllfangFight.Rig;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix526: Illfang-01 GeckoLib rendering. The boss switches
 * model / texture / animation together when the synced rig
 * flips from axe to nodachi at HP 25% (discard -> draw); the
 * sentinel uses the ruin_sentinel rig.
 */
public class IllfangRenderer extends GeoEntityRenderer<IllfangEntity> {

    public IllfangRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 1.7F;
    }

    static class Model extends GeoModel<IllfangEntity> {
        private static String rigId(IllfangEntity entity) {
            return Rig.values()[entity.getRigOrdinal()].id;
        }

        @Override
        public ResourceLocation getModelResource(IllfangEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/" + rigId(entity) + ".geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(
                IllfangEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/" + rigId(entity) + ".png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                IllfangEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/" + rigId(entity)
                            + ".animation.json");
        }
    }

    @Override
    public boolean shouldRender(IllfangEntity entity, Frustum frustum,
                                double x, double y, double z) {
        return frustum.isVisible(
                entity.getBoundingBox().inflate(8.0, 4.0, 8.0))
                && entity.distanceToSqr(x, y, z) < 220.0 * 220.0;
    }

    /** ルイン・コボルト・センチネル renderer. */
    public static class SentinelRenderer
            extends GeoEntityRenderer<RuinSentinelEntity> {

        public SentinelRenderer(
                EntityRendererProvider.Context context) {
            super(context, new SentinelModel());
            this.shadowRadius = 0.9F;
        }

        static class SentinelModel extends GeoModel<RuinSentinelEntity> {
            @Override
            public ResourceLocation getModelResource(
                    RuinSentinelEntity entity) {
                return new ResourceLocation("saomod",
                        "geo/entity/ruin_sentinel.geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(
                    RuinSentinelEntity entity) {
                return new ResourceLocation("saomod",
                        "textures/entity/ruin_sentinel.png");
            }

            @Override
            public ResourceLocation getAnimationResource(
                    RuinSentinelEntity entity) {
                return new ResourceLocation("saomod",
                        "animations/entity/ruin_sentinel.animation.json");
            }
        }
    }
}
