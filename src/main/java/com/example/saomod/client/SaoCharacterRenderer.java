package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.SaoCharacterEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * fix163: ヒースクリフ / ユウキ renderer — vanilla player model with
 * the supplied 64x64 skins (ヒースクリフ classic arms, ユウキ slim
 * arms). HumanoidMobRenderer supplies the armor + held-item layers,
 * so the リベレイター sword/shield and マクアフィテル show in hand.
 */
public class SaoCharacterRenderer
        extends HumanoidMobRenderer<SaoCharacterEntity, PlayerModel<SaoCharacterEntity>> {

    private static final ResourceLocation HEATHCLIFF_TEXTURE = new ResourceLocation(
            SaoMod.MOD_ID, "textures/entity/heathcliff.png");
    private static final ResourceLocation YUUKI_TEXTURE = new ResourceLocation(
            SaoMod.MOD_ID, "textures/entity/yuuki.png");
    // fix396: 供給スキン Oberon.png そのまま (改変なし)。
    private static final ResourceLocation OBERON_TEXTURE = new ResourceLocation(
            SaoMod.MOD_ID, "textures/entity/oberon.png");

    private final SaoCharacterEntity.Kind kind;

    public SaoCharacterRenderer(EntityRendererProvider.Context context,
                                SaoCharacterEntity.Kind kind) {
        super(context, new PlayerModel<>(context.bakeLayer(
                kind == SaoCharacterEntity.Kind.YUUKI
                        ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER),
                kind == SaoCharacterEntity.Kind.YUUKI),
                kind == SaoCharacterEntity.Kind.OBERON ? 0.7F : 0.5F);
        this.kind = kind;
    }

    @Override
    public ResourceLocation getTextureLocation(SaoCharacterEntity entity) {
        return switch (kind) {
            case YUUKI -> YUUKI_TEXTURE;
            case OBERON -> OBERON_TEXTURE;
            case HEATHCLIFF -> HEATHCLIFF_TEXTURE;
        };
    }

    /** fix396: オベイロンは1.4倍サイズで描く (当たり判定と一致)。 */
    @Override
    public void render(SaoCharacterEntity entity, float entityYaw,
                       float partialTicks,
                       com.mojang.blaze3d.vertex.PoseStack poseStack,
                       net.minecraft.client.renderer.MultiBufferSource buffer,
                       int packedLight) {
        if (kind == SaoCharacterEntity.Kind.OBERON) {
            poseStack.pushPose();
            poseStack.scale(1.4F, 1.4F, 1.4F);
            super.render(entity, entityYaw, partialTicks, poseStack,
                    buffer, packedLight);
            poseStack.popPose();
        } else {
            super.render(entity, entityYaw, partialTicks, poseStack,
                    buffer, packedLight);
        }
    }
}
