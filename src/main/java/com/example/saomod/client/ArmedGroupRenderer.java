package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.ArmedGroupEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * fix359: 武装集団 renderer -- player model, one skin per role
 * (rifleman camo / shotgunner dark / leader red band).
 */
public class ArmedGroupRenderer
        extends HumanoidMobRenderer<ArmedGroupEntity,
                PlayerModel<ArmedGroupEntity>> {

    private static final ResourceLocation[] TEXTURES = {
            new ResourceLocation(SaoMod.MOD_ID,
                    "textures/entity/armed_rifleman.png"),
            new ResourceLocation(SaoMod.MOD_ID,
                    "textures/entity/armed_shotgunner.png"),
            new ResourceLocation(SaoMod.MOD_ID,
                    "textures/entity/armed_leader.png")};

    public ArmedGroupRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(
                context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(
            ArmedGroupEntity entity) {
        return TEXTURES[entity.role().ordinal()];
    }
}
