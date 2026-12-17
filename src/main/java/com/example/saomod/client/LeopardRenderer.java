package com.example.saomod.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import com.example.saomod.entity.LeopardEntity;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class LeopardRenderer extends GeoEntityRenderer<LeopardEntity> {
    public LeopardRenderer(EntityRendererProvider.Context context) {
        super(context, new LeopardModel());
        shadowRadius = 0.55F;
    }
    // Death roll is authored in the animation, not applied a second time.
    @Override protected float getDeathMaxRotation(LeopardEntity entity) { return 0.0F; }
}
