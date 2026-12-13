package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.SinonEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * fix269: シノン renderer -- slim player model with a teal-hair
 * skin (textures/entity/sinon.png, procedural placeholder until a
 * supplied skin replaces it).
 */
public class SinonRenderer
        extends HumanoidMobRenderer<SinonEntity,
                PlayerModel<SinonEntity>> {

    private static final ResourceLocation TEXTURE = new ResourceLocation(
            SaoMod.MOD_ID, "textures/entity/sinon.png");

    public SinonRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(
                context.bakeLayer(ModelLayers.PLAYER_SLIM), true), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(SinonEntity entity) {
        return TEXTURE;
    }
}
