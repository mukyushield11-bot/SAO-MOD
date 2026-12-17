package com.example.saomod.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import com.example.saomod.entity.KodraEntity;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class KodraRenderer extends GeoEntityRenderer<KodraEntity> {
    public KodraRenderer(EntityRendererProvider.Context context) {
        super(context,new KodraModel());
        shadowRadius=0.48F;
    }
    // Death roll is authored in the animation, not applied a second time by the renderer.
    @Override protected float getDeathMaxRotation(KodraEntity entity) { return 0.0F; }
}
