package com.example.saomod.client;

import com.example.saomod.entity.DorzelEntity;
import com.example.saomod.entity.DorzelPartEntity;
import com.example.saomod.entity.DrakePillarEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix535: Dorzel the Chaos Drake (floor 91), ChaosDrake-03
 * GeckoLib model. Geo / animation / texture used byte-for-byte
 * (2048 px texture, no glow layer). Broken parts hide their bone
 * and children every frame from the synced mask (README 6):
 * crown / wing_left_3 / wing_right_3 / tail_13. The bones are
 * shared by every drake using this model, so the state is
 * written both ways each render and never carries over. Fire
 * pillars use the drake_pillar model; hitbox parts are
 * invisible.
 */
public class DorzelRenderer extends GeoEntityRenderer<DorzelEntity> {

    private static final ResourceLocation WHITE =
            new ResourceLocation("minecraft", "textures/block/snow.png");

    public DorzelRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 5.0F;
    }

    static class Model extends GeoModel<DorzelEntity> {
        @Override
        public ResourceLocation getModelResource(DorzelEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/chaos_drake.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(DorzelEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/chaos_drake.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                DorzelEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/chaos_drake.animation.json");
        }

        @Override
        public void setCustomAnimations(DorzelEntity animatable,
                                        long instanceId,
                                        AnimationState<DorzelEntity> state) {
            super.setCustomAnimations(animatable, instanceId, state);
            int mask = animatable.getHiddenMask();
            for (int i = 0; i < DorzelEntity.HIDDEN_BONES.length; i++) {
                CoreGeoBone bone = getAnimationProcessor()
                        .getBone(DorzelEntity.HIDDEN_BONES[i]);
                if (bone != null) {
                    boolean hide = (mask & (1 << i)) != 0;
                    bone.setHidden(hide);
                    bone.setChildrenHidden(hide);
                }
            }
        }
    }

    @Override
    public boolean shouldRender(DorzelEntity entity, Frustum frustum,
                                double x, double y, double z) {
        // Wingspan 31.7, length 24.8, up to ~21 tall in flight.
        AABB box = entity.getBoundingBox().inflate(17.0, 16.0, 17.0);
        return frustum.isVisible(box)
                && entity.distanceToSqr(x, y, z) < 220.0 * 220.0;
    }

    @Override
    protected float getDeathMaxRotation(DorzelEntity entity) {
        return 0.0F; // no vanilla tip-over for a 31-block dragon
    }

    /** Fire pillar (rise / erupt clips). */
    public static class PillarRenderer
            extends GeoEntityRenderer<DrakePillarEntity> {
        public PillarRenderer(EntityRendererProvider.Context context) {
            super(context, new PillarModel());
            this.shadowRadius = 0.8F;
        }
    }

    static class PillarModel extends GeoModel<DrakePillarEntity> {
        @Override
        public ResourceLocation getModelResource(DrakePillarEntity e) {
            return new ResourceLocation("saomod",
                    "geo/entity/drake_pillar.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(DrakePillarEntity e) {
            return new ResourceLocation("saomod",
                    "textures/entity/drake_pillar.png");
        }

        @Override
        public ResourceLocation getAnimationResource(DrakePillarEntity e) {
            return new ResourceLocation("saomod",
                    "animations/entity/drake_pillar.animation.json");
        }
    }

    /** Invisible hitbox part. */
    public static class PartRenderer
            extends EntityRenderer<DorzelPartEntity> {

        public PartRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.0F;
        }

        @Override
        public ResourceLocation getTextureLocation(DorzelPartEntity entity) {
            return WHITE;
        }

        @Override
        public boolean shouldRender(DorzelPartEntity entity,
                                    Frustum frustum,
                                    double x, double y, double z) {
            return false;
        }

        @Override
        public void render(DorzelPartEntity entity, float entityYaw,
                           float partialTick,
                           com.mojang.blaze3d.vertex.PoseStack pose,
                           net.minecraft.client.renderer
                                   .MultiBufferSource buffers,
                           int packedLight) {
        }
    }
}
