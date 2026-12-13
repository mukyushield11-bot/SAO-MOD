package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.DemihumanWarriorEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * fix289: 亜人・戦士系 renderer -- vanilla player model with the
 * supplied 64x64 skins, used as-is (no texture alteration).
 * HumanoidMobRenderer supplies the held-item layer.
 */
public class DemihumanWarriorRenderer
        extends HumanoidMobRenderer<DemihumanWarriorEntity,
                PlayerModel<DemihumanWarriorEntity>> {

    private final DemihumanWarriorEntity.Kind kind;
    private final ResourceLocation texture;

    public DemihumanWarriorRenderer(EntityRendererProvider.Context context,
                                    DemihumanWarriorEntity.Kind kind) {
        super(context, new PlayerModel<>(context.bakeLayer(
                ModelLayers.PLAYER), false), 0.5F);
        this.kind = kind;
        this.texture = new ResourceLocation(SaoMod.MOD_ID,
                "textures/entity/" + kind.id() + ".png");
    }

    @Override
    protected void scale(DemihumanWarriorEntity entity, PoseStack pose,
                         float partialTick) {
        float scale = kind.scale();
        if (scale != 1.0F) {
            pose.scale(scale, scale, scale);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(
            DemihumanWarriorEntity entity) {
        return texture;
    }
}
