package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.BossEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Placeholder boss renderer: scaled humanoid model + programmatic texture. */
public class BossRenderer extends MobRenderer<BossEntity, HumanoidModel<BossEntity>> {

    public BossRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 1.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(BossEntity entity) {
        return new ResourceLocation(SaoMod.MOD_ID,
                "textures/entity/" + BossEntity.bossId(entity.kind()) + ".png");
    }

    @Override
    protected void scale(BossEntity entity, PoseStack poseStack, float partialTickTime) {
        float s = switch (entity.kind()) {
            case XRPHAN, ABYSSAL_HORROR -> 2.4F;
            case FATAL_SCYTHE, SWORD_GOLEM -> 2.6F;
            case INCARNATE -> 3.4F;
            case SKULL_REAPER, GLEAM_EYES, KAGACHI -> 2.0F;
            case ILLFANG -> 1.5F;
            case NICHOLAS -> 1.7F;
        };
        poseStack.scale(s, s, s);
    }
}
