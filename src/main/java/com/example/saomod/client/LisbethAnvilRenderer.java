package com.example.saomod.client;

import com.example.saomod.ModBlockEntities;
import com.example.saomod.SaoMod;
import com.example.saomod.block.LisbethAnvilBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * fix342: draws the item + material placed on Lisbeth's anvil
 * on top of it, lying flat side by side along the anvil's long
 * axis, slowly turning. While the hammer forging motion plays
 * (forge stage 1-3, synced from the server) the two slide
 * together toward the centre with each strike, then the result
 * pops out.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public class LisbethAnvilRenderer
        implements BlockEntityRenderer<LisbethAnvilBlockEntity> {

    public LisbethAnvilRenderer(BlockEntityRendererProvider.Context context) {
    }

    @SubscribeEvent
    public static void onRegisterRenderers(
            EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.LISBETH_ANVIL.get(),
                LisbethAnvilRenderer::new);
    }

    @Override
    public void render(LisbethAnvilBlockEntity anvil, float partialTick,
                       PoseStack pose, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        if (anvil.isEmpty() || anvil.getLevel() == null) {
            return;
        }
        Direction facing = anvil.getBlockState()
                .getValue(AnvilBlock.FACING);
        double time = anvil.getLevel().getGameTime() + partialTick;
        int stage = anvil.forgeStage();
        // Idle: two items apart. Each strike pulls them together.
        double apart = 0.23 * (1.0 - stage * 0.28);
        double bob = Math.sin(time * 0.12) * 0.015
                + (stage > 0 ? Math.abs(Math.sin(time * 0.9)) * 0.03 : 0.0);
        renderItem(anvil.getItem(LisbethAnvilBlockEntity.SLOT_LEFT),
                pose, buffers, packedLight, packedOverlay,
                facing, -apart, bob, time, 0.0F);
        renderItem(anvil.getItem(LisbethAnvilBlockEntity.SLOT_RIGHT),
                pose, buffers, packedLight, packedOverlay,
                facing, apart, bob, time, 180.0F);
    }

    private void renderItem(ItemStack stack, PoseStack pose,
                            MultiBufferSource buffers, int packedLight,
                            int packedOverlay, Direction facing,
                            double alongAxis, double bob, double time,
                            float phase) {
        if (stack.isEmpty()) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5 + facing.getStepX() * alongAxis,
                1.03 + bob,
                0.5 + facing.getStepZ() * alongAxis);
        // Lie flat on the anvil top, turning slowly.
        pose.mulPose(Axis.YP.rotationDegrees(
                (float) (time * 1.5) + phase));
        pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
        pose.scale(0.5F, 0.5F, 0.5F);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack,
                ItemDisplayContext.FIXED, packedLight, packedOverlay,
                pose, buffers, null, 0);
        pose.popPose();
    }
}
