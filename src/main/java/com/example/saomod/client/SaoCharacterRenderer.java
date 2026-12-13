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

    private final SaoCharacterEntity.Kind kind;

    public SaoCharacterRenderer(EntityRendererProvider.Context context,
                                SaoCharacterEntity.Kind kind) {
        super(context, new PlayerModel<>(context.bakeLayer(
                kind == SaoCharacterEntity.Kind.YUUKI
                        ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER),
                kind == SaoCharacterEntity.Kind.YUUKI), 0.5F);
        this.kind = kind;
    }

    @Override
    public ResourceLocation getTextureLocation(SaoCharacterEntity entity) {
        return kind == SaoCharacterEntity.Kind.YUUKI
                ? YUUKI_TEXTURE : HEATHCLIFF_TEXTURE;
    }
}
