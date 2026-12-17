package com.example.saomod.client;

import com.example.saomod.entity.SbcTrommelZweiEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * fix538: SBC Trommel Zwei (SBCTrommelZwei-04 (fix541, was -01) GeckoLib model).
 * Geo / animation / texture used byte-for-byte; no glow layer
 * (that would need a derived texture). Shot-down funnels and
 * broken lenses are hidden by bone (funnel_1..4 / lens_1..6,
 * specification) from the synced masks.
 */
public class SbcTrommelZweiRenderer
        extends GeoEntityRenderer<SbcTrommelZweiEntity> {

    public SbcTrommelZweiRenderer(
            EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 5.0F;
    }

    static class Model extends GeoModel<SbcTrommelZweiEntity> {
        @Override
        public ResourceLocation getModelResource(
                SbcTrommelZweiEntity entity) {
            return new ResourceLocation("saomod",
                    "geo/entity/sbc_trommel_zwei.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(
                SbcTrommelZweiEntity entity) {
            return new ResourceLocation("saomod",
                    "textures/entity/sbc_trommel_zwei.png");
        }

        @Override
        public ResourceLocation getAnimationResource(
                SbcTrommelZweiEntity entity) {
            return new ResourceLocation("saomod",
                    "animations/entity/sbc_trommel_zwei.animation.json");
        }

        @Override
        public void setCustomAnimations(
                SbcTrommelZweiEntity animatable, long instanceId,
                AnimationState<SbcTrommelZweiEntity> state) {
            super.setCustomAnimations(animatable, instanceId, state);
            for (int i = 0; i < 4; i++) {
                CoreGeoBone bone = getAnimationProcessor()
                        .getBone("funnel_" + (i + 1));
                if (bone != null) {
                    boolean hide = (animatable.getFunnelMask()
                            & (1 << i)) == 0;
                    bone.setHidden(hide);
                    bone.setChildrenHidden(hide);
                }
            }
            for (int i = 0; i < 6; i++) {
                CoreGeoBone bone = getAnimationProcessor()
                        .getBone("lens_" + (i + 1));
                if (bone != null) {
                    boolean hide = (animatable.getLensMask()
                            & (1 << i)) == 0;
                    bone.setHidden(hide);
                    bone.setChildrenHidden(hide);
                }
            }
        }
    }

    @Override
    public boolean shouldRender(SbcTrommelZweiEntity entity,
                                Frustum frustum,
                                double x, double y, double z) {
        return frustum.isVisible(entity.getBoundingBox()
                        .inflate(16.0, 10.0, 16.0))
                && entity.distanceToSqr(x, y, z) < 220.0 * 220.0;
    }

    @Override
    protected float getDeathMaxRotation(
            SbcTrommelZweiEntity entity) {
        return 0.0F; // defeat clip, no vanilla tip-over
    }
}
