package com.example.saomod.client;

import com.example.saomod.ModItems;
import com.example.saomod.SaoMod;
import com.example.saomod.entity.ThrownWeaponEntity;
import com.example.saomod.item.ThrowingWeaponItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Item-sprite renderer for thrown weapons. Returning weapons
 * （チャクラム / 雙翼刃 / ブーメラン） spin flat like a disc around the
 * vertical axis; consumable blades tumble end-over-end facing their flight
 * direction. Client-only.
 */
public class ThrownWeaponRenderer extends EntityRenderer<ThrownWeaponEntity> {

    private final net.minecraft.client.renderer.entity.ItemRenderer itemRenderer;

    public ThrownWeaponRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(ThrownWeaponEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        ItemStack stack = entity.getItemStack();
        if (stack.isEmpty()) {
            return;
        }
        ThrowingWeaponItem.ThrowStats stats =
                stack.getItem() instanceof ThrowingWeaponItem weapon ? weapon.throwStats() : null;
        float spin = (entity.tickCount + partialTick)
                * (stats != null ? stats.spinDegrees() : 30.0F);
        float scale = stats != null ? stats.renderScale() : 0.7F;

        poseStack.pushPose();
        if (entity.isFunnel()) {
            // fix43: funnel blade hovers upright like a held blade and
            // faces its travel direction (server sets yRot) - no flat
            // disc spin / tornado look. Slight roll sway while floating.
            poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));
            poseStack.mulPose(Axis.ZP.rotationDegrees(
                    (float) Math.sin((entity.tickCount + partialTick) * 0.15F) * 8.0F));
            scale = Math.max(scale, 1.0F);
        } else if (entity.isStuck()) {
            // Stuck blade: fixed tilt, no spin.
            poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));
            poseStack.mulPose(Axis.ZP.rotationDegrees(45.0F));
        } else if (stats != null && stats.returning()) {
            // Flat disc spinning around the vertical axis.
            poseStack.mulPose(Axis.YP.rotationDegrees(spin));
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
        } else {
            // Tumbling blade facing the flight direction.
            poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));
            poseStack.mulPose(Axis.ZP.rotationDegrees(spin));
        }
        poseStack.scale(scale, scale, scale);
        if (stack.is(ModItems.TWIN_WING_BLADE.get())) {
            // fix23: thrown 雙翼刃 uses the same extruded 3D held model
            // (the held predicate is 0 for an entity stack, so fetch the
            // override model directly). Spin handling above is unchanged.
            BakedModel model = Minecraft.getInstance().getModelManager()
                    .getModel(new net.minecraft.client.resources.model
                            .ModelResourceLocation(SaoMod.MOD_ID,
                                    "twin_wing_blade_held", "inventory"));
            itemRenderer.render(stack, ItemDisplayContext.FIXED, false,
                    poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY,
                    model);
        } else {
            itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED, packedLight,
                    OverlayTexture.NO_OVERLAY, poseStack, buffer, entity.level(), entity.getId());
        }
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(ThrownWeaponEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
