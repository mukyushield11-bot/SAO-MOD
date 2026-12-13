package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.YuiEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * fix165: ユイ renderer — slim player model with the supplied skin
 * (textures/entity/yui.png), her own pale wings
 * (textures/wings/yui_left.png / yui_right.png, always out and
 * gently flapping), rendered a little smaller than a player.
 */
public class YuiRenderer
        extends HumanoidMobRenderer<YuiEntity, PlayerModel<YuiEntity>> {

    private static final ResourceLocation TEXTURE = new ResourceLocation(
            SaoMod.MOD_ID, "textures/entity/yui.png");

    public YuiRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(
                context.bakeLayer(ModelLayers.PLAYER_SLIM), true), 0.4F);
        addLayer(new RenderLayer<YuiEntity, PlayerModel<YuiEntity>>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers,
                               int packedLight, YuiEntity entity,
                               float limbSwing, float limbSwingAmount,
                               float partialTick, float ageInTicks,
                               float netHeadYaw, float headPitch) {
                FairyWingLayer.drawWings(pose, buffers, packedLight,
                        getParentModel().body, "yui", ageInTicks,
                        !entity.onGround(), 0.9F);
            }
        });
    }

    @Override
    protected void scale(YuiEntity entity, PoseStack pose,
                         float partialTick) {
        pose.scale(0.85F, 0.85F, 0.85F);
    }

    @Override
    public ResourceLocation getTextureLocation(YuiEntity entity) {
        return TEXTURE;
    }
}
