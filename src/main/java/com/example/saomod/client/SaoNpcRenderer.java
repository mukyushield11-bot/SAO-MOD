package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.SaoNpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * fix280: SAO NPC renderer -- vanilla player model (slim arms for
 * the female characters, classic for the male ones) with the
 * supplied 64x64 skins from SAO-NPC-11.zip, used as-is.
 * HumanoidMobRenderer supplies the held-item layer, so each
 * character's fixed weapon shows in hand.
 */
public class SaoNpcRenderer
        extends HumanoidMobRenderer<SaoNpcEntity,
                PlayerModel<SaoNpcEntity>> {

    private final SaoNpcEntity.Kind kind;
    private final ResourceLocation texture;

    public SaoNpcRenderer(EntityRendererProvider.Context context,
                          SaoNpcEntity.Kind kind) {
        super(context, new PlayerModel<>(context.bakeLayer(
                kind.slim() ? ModelLayers.PLAYER_SLIM
                        : ModelLayers.PLAYER), kind.slim()), 0.5F);
        this.kind = kind;
        this.texture = new ResourceLocation(SaoMod.MOD_ID,
                "textures/entity/" + kind.texture() + ".png");
    }

    @Override
    protected void scale(SaoNpcEntity entity, PoseStack pose,
                         float partialTick) {
        float scale = kind.scale();
        if (scale != 1.0F) {
            pose.scale(scale, scale, scale);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(SaoNpcEntity entity) {
        return texture;
    }
}
