package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.GgoMerchantEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;

/**
 * fix166: 総督府 GGO merchant renderer — player model with a dark
 * military shopkeeper skin per kind (weapon / ammo / item).
 * fix347: plus the smaller お手伝いロボット skin.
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
            // fix347: お手伝いロボット
            new ResourceLocation(SaoMod.MOD_ID,
                    "textures/entity/ggo_helper_robot.png"),
    };

    public GgoMerchantRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(
                context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(GgoMerchantEntity entity) {
        return TEXTURES[entity.kind().ordinal()];
    }

    /** fix347: the helper robot is a little smaller than the
     *  counter merchants. */
    @Override
    public void render(GgoMerchantEntity entity, float yaw,
                       float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int light) {
        if (entity.kind() == GgoMerchantEntity.Kind.ROBOT) {
            pose.pushPose();
            pose.scale(0.82F, 0.82F, 0.82F);
            super.render(entity, yaw, partialTick, pose, buffer, light);
            pose.popPose();
        } else {
            super.render(entity, yaw, partialTick, pose, buffer, light);
        }
    }
}
