package com.example.saomod.client;

import com.example.saomod.entity.SkullReaperEntity;
import com.example.saomod.entity.SkullReaperPartEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix523: SkullReaper-01 GeckoLib model rendering (3,153 cubes,
 * 128 bones -- far below the old 102k-cube Radius model that
 * froze the client, so no baked-mesh substitute is needed).
 * The death clip collapses front-to-back itself, so the vanilla
 * death tip-over rotation is disabled. Part hitboxes are
 * invisible.
 */
public class SkullReaperRenderer
        extends GeoEntityRenderer<SkullReaperEntity> {

    private static final ResourceLocation WHITE =
            new ResourceLocation("minecraft", "textures/block/snow.png");

    public SkullReaperRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 3.6F;
    }

    static class Model extends GeoModel<SkullReaperEntity> {
        @Override
        public ResourceLocation getModelResource(
                SkullReaperEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/skull_reaper.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(
                SkullReaperEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/skull_reaper.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                SkullReaperEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/skull_reaper.animation.json");
        }
    }

    @Override
    public boolean shouldRender(SkullReaperEntity entity,
                                Frustum frustum,
                                double x, double y, double z) {
        // Body trails ~24 blocks behind the origin.
        AABB box = entity.getBoundingBox().inflate(28.0, 8.0, 28.0);
        return frustum.isVisible(box)
                && entity.distanceToSqr(x, y, z) < 220.0 * 220.0;
    }

    @Override
    protected float getDeathMaxRotation(SkullReaperEntity entity) {
        return 0.0F;
    }

    /** Invisible body/tail hitbox part. */
    public static class PartRenderer
            extends EntityRenderer<SkullReaperPartEntity> {

        public PartRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.0F;
        }

        @Override
        public ResourceLocation getTextureLocation(
                SkullReaperPartEntity entity) {
            return WHITE;
        }

        @Override
        public boolean shouldRender(SkullReaperPartEntity entity,
                                    Frustum frustum,
                                    double x, double y, double z) {
            return false;
        }

        @Override
        public void render(SkullReaperPartEntity entity,
                           float entityYaw, float partialTick,
                           com.mojang.blaze3d.vertex.PoseStack pose,
                           net.minecraft.client.renderer
                                   .MultiBufferSource buffers,
                           int packedLight) {
        }
    }
}
