package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.UntouchableGunmanEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * fix350: Untouchable! gunman renderer -- player model with a
 * cowboy skin (hat, white shirt, vest, jeans, boots), pistol in
 * hand, like the reference image.
 */
public class UntouchableGunmanRenderer
        extends HumanoidMobRenderer<UntouchableGunmanEntity,
                PlayerModel<UntouchableGunmanEntity>> {

    private static final ResourceLocation TEXTURE = new ResourceLocation(
            SaoMod.MOD_ID, "textures/entity/untouchable_gunman.png");

    public UntouchableGunmanRenderer(
            EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(
                context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(
            UntouchableGunmanEntity entity) {
        return TEXTURE;
    }
}
