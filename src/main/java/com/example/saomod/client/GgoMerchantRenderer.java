package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.GgoMerchantEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * fix166: 総督府 GGO merchant renderer — player model with a dark
 * military shopkeeper skin per kind (weapon / ammo / item).
 */
public class GgoMerchantRenderer
        extends HumanoidMobRenderer<GgoMerchantEntity,
                PlayerModel<GgoMerchantEntity>> {

    private static final ResourceLocation[] TEXTURES = {
            new ResourceLocation(SaoMod.MOD_ID,
                    "textures/entity/ggo_merchant_weapon.png"),
            new ResourceLocation(SaoMod.MOD_ID,
                    "textures/entity/ggo_merchant_ammo.png"),
            new ResourceLocation(SaoMod.MOD_ID,
                    "textures/entity/ggo_merchant_item.png"),
    };

    public GgoMerchantRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(
                context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(GgoMerchantEntity entity) {
        return TEXTURES[entity.kind().ordinal()];
    }
}
