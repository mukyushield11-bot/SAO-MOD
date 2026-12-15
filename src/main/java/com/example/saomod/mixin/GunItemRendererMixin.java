package com.example.saomod.mixin;

import com.example.saomod.client.GunThirdPersonScale;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * fix475: third-person gun size by state (base 70% / standing
 * non-ADS 100%, SMG x0.85, SR length x1.30). Client-only: listed
 * under "client" in saomod.mixins.json so a dedicated server never
 * loads ItemRenderer. The scale itself lives in
 * GunThirdPersonScale; this only brackets renderStatic with the
 * pose push/pop. Refmap entry added by hand (SRG m_269491_) --
 * regenerate saomod.refmap.json if this target ever changes.
 *
 * <p>fix476: the fitted optic (GunOpticRenderer) is drawn at
 * RETURN before the scale pose is popped, so the optic inherits
 * the same third-person size state as the gun under it.
 */
@Mixin(ItemRenderer.class)
public class GunItemRendererMixin {

    @Inject(method = "renderStatic(Lnet/minecraft/world/entity/LivingEntity;"
            + "Lnet/minecraft/world/item/ItemStack;"
            + "Lnet/minecraft/world/item/ItemDisplayContext;Z"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;"
            + "Lnet/minecraft/world/level/Level;III)V",
            at = @At("HEAD"))
    private void saomod$gunScaleBegin(LivingEntity entity, ItemStack stack,
                                      ItemDisplayContext context,
                                      boolean leftHand, PoseStack poseStack,
                                      MultiBufferSource buffer, Level level,
                                      int light, int overlay, int seed,
                                      CallbackInfo ci) {
        GunThirdPersonScale.begin(entity, stack, context, poseStack);
    }

    @Inject(method = "renderStatic(Lnet/minecraft/world/entity/LivingEntity;"
            + "Lnet/minecraft/world/item/ItemStack;"
            + "Lnet/minecraft/world/item/ItemDisplayContext;Z"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;"
            + "Lnet/minecraft/world/level/Level;III)V",
            at = @At("RETURN"))
    private void saomod$gunScaleEnd(LivingEntity entity, ItemStack stack,
                                    ItemDisplayContext context,
                                    boolean leftHand, PoseStack poseStack,
                                    MultiBufferSource buffer, Level level,
                                    int light, int overlay, int seed,
                                    CallbackInfo ci) {
        // fix476: fitted optic boxes, drawn while the fix475
        // third-person scale pose is still active.
        com.example.saomod.client.GunOpticRenderer.renderOptic(
                entity, stack, context, poseStack, buffer, level,
                light, overlay, seed);
        GunThirdPersonScale.end();
    }
}
