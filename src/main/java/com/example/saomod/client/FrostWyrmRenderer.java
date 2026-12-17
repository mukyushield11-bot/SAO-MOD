package com.example.saomod.client;

import com.example.saomod.entity.FrostWyrmEntity;
import com.example.saomod.entity.FrostWyrmPartEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix524: FrostWyrm-01 GeckoLib model rendering for
 * ゼーファン (2,368 cubes, 53 bones -- far below the old
 * 102k-cube Radius model that froze the client, so no
 * baked-mesh substitute is needed). Wingspan ~23 blocks,
 * height ~12.5, tail ~10 behind the origin, so the frustum
 * box is inflated well past the entity hitbox. The ZIP has
 * no death clip, so the vanilla death tip-over rotation is
 * disabled and the body stays planted while it fades.
 * Part hitboxes are invisible.
 */
public class FrostWyrmRenderer
        extends GeoEntityRenderer<FrostWyrmEntity> {

    private static final ResourceLocation WHITE =
            new ResourceLocation("minecraft", "textures/block/snow.png");

    public FrostWyrmRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 3.4F;
    }

    static class Model extends GeoModel<FrostWyrmEntity> {
        @Override
        public ResourceLocation getModelResource(
                FrostWyrmEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/frost_wyrm.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(
                FrostWyrmEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/frost_wyrm.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                FrostWyrmEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/frost_wyrm.animation.json");
        }
    }

    @Override
    public boolean shouldRender(FrostWyrmEntity entity,
                                Frustum frustum,
                                double x, double y, double z) {
        // Wings span ~23 blocks, tail trails ~10 behind.
        AABB box = entity.getBoundingBox().inflate(16.0, 8.0, 16.0);
        return frustum.isVisible(box)
                && entity.distanceToSqr(x, y, z) < 220.0 * 220.0;
    }

    @Override
    protected float getDeathMaxRotation(FrostWyrmEntity entity) {
        return 0.0F;
    }

    /** Invisible chest/neck and tail hitbox part. */
    public static class PartRenderer
            extends EntityRenderer<FrostWyrmPartEntity> {

        public PartRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.0F;
        }

        @Override
        public ResourceLocation getTextureLocation(
                FrostWyrmPartEntity entity) {
            return WHITE;
        }

        @Override
        public boolean shouldRender(FrostWyrmPartEntity entity,
                                    Frustum frustum,
                                    double x, double y, double z) {
            return false;
        }

        @Override
        public void render(FrostWyrmPartEntity entity,
                           float entityYaw, float partialTick,
                           com.mojang.blaze3d.vertex.PoseStack pose,
                           net.minecraft.client.renderer
                                   .MultiBufferSource buffers,
                           int packedLight) {
        }
    }
}
