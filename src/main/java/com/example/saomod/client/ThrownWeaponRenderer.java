package com.example.saomod.client;

import com.example.saomod.ModItems;
import com.example.saomod.SaoMod;
import com.example.saomod.entity.ThrownWeaponEntity;
import com.example.saomod.item.ThrowingWeaponItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Item-sprite renderer for thrown weapons. Returning weapons
 * （チャクラム / 雙翼刃 / ブーメラン） spin flat like a disc around the
 * vertical axis; consumable blades tumble end-over-end facing their flight
 * direction. fix299: the ヴァリアブル・シックル renders only its blade
 * head, pointing away from the handle still in the owner's hand and
 * tethered to it by a thin chain, extending toward the enemy and
 * retracting joint-first. Client-only.
 */
public class ThrownWeaponRenderer extends EntityRenderer<ThrownWeaponEntity> {

    private static final ResourceLocation WHITE_TEXTURE =
            new ResourceLocation("minecraft",
                    "textures/block/white_concrete.png");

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

        if (entity.isBladeOnly()) {
            if (entity.isFrostWhipLash()) {
                renderFrostWhip(entity, partialTick, poseStack, buffer);
            } else {
                renderSickleBlade(entity, partialTick, poseStack, buffer,
                        packedLight, stack);
            }
            super.render(entity, entityYaw, partialTick, poseStack, buffer,
                    packedLight);
            return;
        }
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

    /**
     * fix299: ヴァリアブル・シックル blade head only. The blade model
     * is an L-shaped crop of the held texture (spike + joint + curved
     * blade, no shaft), oriented so its local +X (joint -> curved
     * blade) points away from the owner's hand along the extension
     * axis -- so it leads with the curved edge on the way out and
     * retracts joint-first on the way back, never flipping. A thin
     * dark chain tethers the joint back to the handle in the hand.
     */
    private void renderSickleBlade(ThrownWeaponEntity entity,
                                   float partialTick, PoseStack poseStack,
                                   MultiBufferSource buffer, int packedLight,
                                   ItemStack stack) {
        Vec3 bladePos = entity.getPosition(partialTick);
        Vec3 hand = handAnchor(entity, partialTick);
        Vec3 axis = bladePos.subtract(hand);
        if (axis.lengthSqr() < 1.0E-6) {
            axis = entity.getDeltaMovement();
        }
        if (axis.lengthSqr() < 1.0E-6) {
            axis = new Vec3(0.0, 0.0, 1.0);
        }
        axis = axis.normalize();
        float yaw = (float) (Math.atan2(axis.x, axis.z)
                * (180.0 / Math.PI));
        float pitch = (float) (Math.atan2(axis.y, axis.horizontalDistance())
                * (180.0 / Math.PI));

        // Chain from the handle to the blade joint (joint sits
        // up-left of the blade centre in the crop).
        Vec3 joint = bladePos.subtract(axis.scale(0.28))
                .add(0.0, 0.34, 0.0);
        renderChain(entity, partialTick, poseStack, buffer, hand, joint);

        poseStack.pushPose();
        // Local +X -> extension axis, local +Y -> up (see class doc).
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw - 90.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(pitch));
        // Slight roll sway so the flat blade catches the light;
        // it does not spin like the other returning weapons.
        poseStack.mulPose(Axis.XP.rotationDegrees(
                (float) Math.sin((entity.tickCount + partialTick) * 0.35F)
                        * 10.0F));
        float scale = 2.0F;
        poseStack.scale(scale, scale, scale);
        BakedModel model = Minecraft.getInstance().getModelManager()
                .getModel(new net.minecraft.client.resources.model
                        .ModelResourceLocation(SaoMod.MOD_ID,
                                "variable_sickle_blade", "inventory"));
        itemRenderer.render(stack, ItemDisplayContext.FIXED, false,
                poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY,
                model);
        poseStack.popPose();
    }


    /**
     * fix300: 霜鱗鞭 -- only the whip lash extends. The handle stays
     * in the owner's hand (handle-only held model); from the handle a
     * tapering chain of frost-scale diamonds undulates out to the
     * spear-like tip (this entity), then retracts back into the
     * handle. Drawn as camera-facing quads in entity-relative
     * coordinates, like the sickle chain.
     */
    private void renderFrostWhip(ThrownWeaponEntity entity,
                                 float partialTick, PoseStack poseStack,
                                 MultiBufferSource buffer) {
        Vec3 tip = entity.getPosition(partialTick);
        Vec3 hand = handAnchor(entity, partialTick);
        Vec3 axis = tip.subtract(hand);
        double length = axis.length();
        if (length < 0.3) {
            return; // lash still inside the handle
        }
        axis = axis.normalize();
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera()
                .getPosition();
        Vec3 side = axis.cross(camera.subtract(hand.add(tip).scale(0.5)));
        if (side.lengthSqr() < 1.0E-6) {
            side = axis.cross(new Vec3(0.0, 1.0, 0.0));
        }
        side = side.normalize();
        Vec3 up = side.cross(axis).normalize();
        VertexConsumer consumer = buffer.getBuffer(
                RenderType.entityTranslucent(WHITE_TEXTURE));
        Matrix4f matrix = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        double phase = (entity.tickCount + partialTick) * 0.9;
        int segments = Math.max(4, Math.min(48, (int) (length / 0.28)));
        Vec3 prev = null;
        double prevWidth = 0.0;
        for (int i = 0; i <= segments; i++) {
            double t = i / (double) segments;
            // Undulation grows away from the handle and settles at
            // the tip, so the lash cracks like a whip.
            double wave = Math.sin(t * 9.0 - phase) * 0.16
                    * Math.sin(t * Math.PI);
            Vec3 centre = hand.add(axis.scale(length * t))
                    .add(up.scale(wave)).subtract(tip);
            double width = 0.085 * (1.0 - t * 0.75) + 0.012;
            if (prev != null) {
                // Darker underlay, then the pale frost-scale body.
                quad(consumer, matrix, normal,
                        prev.subtract(side.scale(prevWidth * 1.5)),
                        prev.add(side.scale(prevWidth * 1.5)),
                        centre.add(side.scale(width * 1.5)),
                        centre.subtract(side.scale(width * 1.5)),
                        70, 95, 130, 235);
                int shade = (i % 2 == 0) ? 0 : 28;
                quad(consumer, matrix, normal,
                        prev.subtract(side.scale(prevWidth)),
                        prev.add(side.scale(prevWidth)),
                        centre.add(side.scale(width)),
                        centre.subtract(side.scale(width)),
                        205 - shade, 232 - shade, 248 - shade, 255);
                // Scale spike sticking out sideways, alternating.
                Vec3 spikeBase = centre;
                Vec3 spikeTip = centre.add(side.scale(
                        (i % 2 == 0 ? 1.0 : -1.0) * width * 2.6))
                        .add(axis.scale(0.05));
                quad(consumer, matrix, normal,
                        spikeBase.subtract(axis.scale(0.05)),
                        spikeBase.add(axis.scale(0.05)),
                        spikeTip, spikeTip,
                        225, 243, 255, 255);
            }
            prev = centre;
            prevWidth = width;
        }
        // Spear-like tip pointing along the extension axis.
        Vec3 tipBase = prev.subtract(axis.scale(0.05));
        Vec3 tipPoint = prev.add(axis.scale(0.42));
        quad(consumer, matrix, normal,
                tipBase.subtract(side.scale(0.075)),
                tipBase.add(side.scale(0.075)),
                tipPoint, tipPoint,
                240, 250, 255, 255);
        quad(consumer, matrix, normal,
                tipBase.subtract(up.scale(0.075)),
                tipBase.add(up.scale(0.075)),
                tipPoint, tipPoint,
                190, 220, 245, 255);
    }

    /** Approximate world position of the handle grip in the owner's
     *  hand (the chain anchor); falls back to the blade itself. */
    private Vec3 handAnchor(ThrownWeaponEntity entity, float partialTick) {
        Entity owner = entity.getOwner();
        if (!(owner instanceof Player player)) {
            return entity.getPosition(partialTick);
        }
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 look = player.getLookAngle();
        Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() < 1.0E-6) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        boolean mainHand = entity.preferMainHand();
        HumanoidArm arm = mainHand ? player.getMainArm()
                : player.getMainArm() == HumanoidArm.RIGHT
                        ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
        double side = arm == HumanoidArm.RIGHT ? 0.38 : -0.38;
        return eye.add(right.scale(side)).add(0.0, -0.32, 0.0)
                .add(look.scale(0.35));
    }

    /** Thin dark chain: a camera-facing core ribbon plus alternating
     *  link beads, drawn in entity-relative coordinates (the pose
     *  stack is already translated to the blade). */
    private void renderChain(ThrownWeaponEntity entity, float partialTick,
                             PoseStack poseStack, MultiBufferSource buffer,
                             Vec3 hand, Vec3 joint) {
        Vec3 origin = entity.getPosition(partialTick);
        Vec3 a = hand.subtract(origin);
        Vec3 b = joint.subtract(origin);
        Vec3 dir = b.subtract(a);
        double length = dir.length();
        if (length < 0.35) {
            return; // blade still at the handle; no chain to show
        }
        dir = dir.normalize();
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera()
                .getPosition();
        Vec3 toCamera = camera.subtract(origin.add(a).add(b).scale(0.5));
        Vec3 side = dir.cross(toCamera);
        if (side.lengthSqr() < 1.0E-6) {
            side = dir.cross(new Vec3(0.0, 1.0, 0.0));
        }
        side = side.normalize();
        VertexConsumer consumer = buffer.getBuffer(
                RenderType.entityTranslucent(WHITE_TEXTURE));
        Matrix4f matrix = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        // Core ribbon.
        quad(consumer, matrix, normal,
                a.subtract(side.scale(0.016)), a.add(side.scale(0.016)),
                b.add(side.scale(0.016)), b.subtract(side.scale(0.016)),
                38, 38, 46, 235);
        // Link beads every ~0.28 blocks, alternating across the core.
        int links = Math.min(90, (int) (length / 0.28));
        Vec3 up = side.cross(dir).normalize();
        for (int i = 1; i < links; i++) {
            Vec3 centre = a.add(dir.scale(length * i / (double) links));
            Vec3 beadSide = (i % 2 == 0 ? side : up).scale(0.045);
            Vec3 beadDir = dir.scale(0.055);
            quad(consumer, matrix, normal,
                    centre.subtract(beadDir).subtract(beadSide),
                    centre.subtract(beadDir).add(beadSide),
                    centre.add(beadDir).add(beadSide),
                    centre.add(beadDir).subtract(beadSide),
                    72, 72, 84, 255);
        }
    }

    private static void quad(VertexConsumer consumer, Matrix4f matrix,
                             Matrix3f normal, Vec3 p0, Vec3 p1, Vec3 p2,
                             Vec3 p3, int r, int g, int b, int alpha) {
        Vec3[] points = {p0, p1, p2, p3};
        for (int flip = 0; flip < 2; flip++) {
            for (int v = 0; v < 4; v++) {
                Vec3 c = points[flip == 0 ? v : 3 - v];
                consumer.vertex(matrix, (float) c.x, (float) c.y,
                                (float) c.z)
                        .color(r, g, b, alpha)
                        .uv(0.0F, 0.0F)
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(0xF000F0)
                        .normal(normal, 0.0F, 1.0F, 0.0F)
                        .endVertex();
            }
        }
    }

    @Override
    public ResourceLocation getTextureLocation(ThrownWeaponEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
