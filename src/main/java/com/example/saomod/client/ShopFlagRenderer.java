package com.example.saomod.client;

import com.example.saomod.block.ShopFlagBlock;
import com.example.saomod.block.ShopFlagBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * fix492: hanging shop flag cloth -- dyed colour (16 colours),
 * slight sway, swallowtail bottom, gold coin emblem and the
 * shop-name plate, common to every colour. The block model
 * only carries the bracket/rod; the cloth has no collision.
 */
public class ShopFlagRenderer
        implements BlockEntityRenderer<ShopFlagBlockEntity> {

    private static final ResourceLocation WHITE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft",
                    "textures/block/white_concrete.png");
    private static final ResourceLocation GOLD_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft",
                    "textures/block/gold_block.png");
    private static final ResourceLocation DARK_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft",
                    "textures/block/polished_blackstone.png");
    private static final ResourceLocation WOOD_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft",
                    "textures/block/dark_oak_planks.png");

    public ShopFlagRenderer(
            BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(ShopFlagBlockEntity flag, float partialTick,
                       PoseStack pose, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        if (flag.getLevel() == null) {
            return;
        }
        Direction facing = flag.getBlockState()
                .getValue(ShopFlagBlock.FACING);
        boolean ceiling = flag.getBlockState()
                .getValue(ShopFlagBlock.CEILING);
        double time = flag.getLevel().getGameTime() + partialTick;
        float sway = (float) Math.sin(time * 0.06
                + flag.getBlockPos().hashCode() % 7) * 3.0F;
        int rgb = DyeColor.byId(flag.color()).getFireworkColor();
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        double clothZ = ceiling ? 0.0 : -0.16;

        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        // Local: +X right, +Y up, +Z out of the flag front.

        // Bracket arms (wall) / ceiling mount + rod.
        if (ceiling) {
            box(pose, buffers, packedLight, packedOverlay,
                    DARK_TEXTURE, 60, 60, 66,
                    -0.05, 0.88, -0.05, 0.05, 1.0, 0.05);
        } else {
            box(pose, buffers, packedLight, packedOverlay,
                    DARK_TEXTURE, 60, 60, 66,
                    -0.44, 0.88, -0.5, -0.38, 0.94, clothZ);
            box(pose, buffers, packedLight, packedOverlay,
                    DARK_TEXTURE, 60, 60, 66,
                    0.38, 0.88, -0.5, 0.44, 0.94, clothZ);
        }
        box(pose, buffers, packedLight, packedOverlay,
                DARK_TEXTURE, 40, 40, 46,
                -0.46, 0.86, clothZ - 0.025, 0.46, 0.90,
                clothZ + 0.025);
        // Rod finials.
        box(pose, buffers, packedLight, packedOverlay,
                GOLD_TEXTURE, 245, 197, 92,
                -0.50, 0.84, clothZ - 0.04, -0.44, 0.92,
                clothZ + 0.04);
        box(pose, buffers, packedLight, packedOverlay,
                GOLD_TEXTURE, 245, 197, 92,
                0.44, 0.84, clothZ - 0.04, 0.50, 0.92,
                clothZ + 0.04);

        // Cloth, swaying around the rod.
        pose.pushPose();
        pose.translate(0.0, 0.86, clothZ);
        pose.mulPose(Axis.XP.rotationDegrees(sway));
        pose.translate(0.0, -0.86, -clothZ);
        // Main cloth with swallowtail notch: two side panels
        // full height, centre panel shorter.
        clothPanel(pose, buffers, packedLight, packedOverlay,
                r, g, b, -0.38, 0.10, clothZ, -0.10, 0.86);
        clothPanel(pose, buffers, packedLight, packedOverlay,
                r, g, b, 0.10, 0.10, clothZ, 0.38, 0.86);
        clothPanel(pose, buffers, packedLight, packedOverlay,
                r, g, b, -0.10, 0.30, clothZ, 0.10, 0.86);
        // Lighter top band.
        clothPanel(pose, buffers, packedLight, packedOverlay,
                Math.min(255, r + 36), Math.min(255, g + 36),
                Math.min(255, b + 36),
                -0.38, 0.76, clothZ + 0.002, 0.38, 0.86);
        // Coin emblem (gold disc, front and back).
        coin(pose, buffers, packedLight, packedOverlay,
                clothZ + 0.012, true);
        coin(pose, buffers, packedLight, packedOverlay,
                clothZ - 0.012, false);
        pose.popPose();

        // Shop-name plate under the cloth.
        box(pose, buffers, packedLight, packedOverlay,
                WOOD_TEXTURE, 120, 84, 52,
                -0.42, -0.02, clothZ - 0.02, 0.42, 0.10,
                clothZ + 0.02);
        renderPlateText(flag, pose, buffers, packedLight, clothZ);
        pose.popPose();
    }

    private void renderPlateText(ShopFlagBlockEntity flag,
                                 PoseStack pose,
                                 MultiBufferSource buffers,
                                 int packedLight, double clothZ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.distanceToSqr(
                flag.getBlockPos().getX() + 0.5,
                flag.getBlockPos().getY() + 0.5,
                flag.getBlockPos().getZ() + 0.5) > 1024.0) {
            return;
        }
        Font font = mc.font;
        String name = flag.shopName();
        String sub = !flag.confirmed() ? "未設定"
                : flag.open() ? "営業中" : "閉店中";
        for (int side = 0; side < 2; side++) {
            pose.pushPose();
            pose.translate(0.0, 0.085,
                    clothZ + (side == 0 ? 0.025 : -0.025));
            if (side == 1) {
                pose.mulPose(Axis.YP.rotationDegrees(180.0F));
            }
            float scale = Math.min(0.011F,
                    0.78F / Math.max(1, font.width(name)));
            pose.scale(scale, -scale, scale);
            Matrix4f matrix = pose.last().pose();
            font.drawInBatch(Component.literal(name),
                    -font.width(name) / 2.0F, 0.0F, 0xFFFFFFFF,
                    false, matrix, buffers,
                    Font.DisplayMode.NORMAL, 0x66000000, packedLight);
            float subScale = 0.008F / scale;
            pose.scale(subScale, subScale, subScale);
            font.drawInBatch(Component.literal(sub),
                    -font.width(sub) / 2.0F, 13.0F,
                    flag.open() ? 0xFF6EE7A8 : 0xFFFCA5A5,
                    false, pose.last().pose(), buffers,
                    Font.DisplayMode.NORMAL, 0x66000000, packedLight);
            pose.popPose();
        }
    }

    private static void coin(PoseStack pose,
                             MultiBufferSource buffers,
                             int packedLight, int packedOverlay,
                             double z, boolean front) {
        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityCutout(GOLD_TEXTURE));
        PoseStack.Pose last = pose.last();
        double cx = 0.0;
        double cy = 0.55;
        double radius = 0.16;
        int segments = 12;
        for (int i = 0; i < segments; i++) {
            double a1 = Math.PI * 2.0 * i / segments;
            double a2 = Math.PI * 2.0 * (i + 1) / segments;
            double x1 = cx + Math.cos(a1) * radius;
            double y1 = cy + Math.sin(a1) * radius;
            double x2 = cx + Math.cos(a2) * radius;
            double y2 = cy + Math.sin(a2) * radius;
            if (front) {
                quad(vc, last, packedLight, packedOverlay,
                        245, 197, 92,
                        cx, cy, z, x1, y1, z, x2, y2, z,
                        cx, cy, z, 0, 0, 1);
            } else {
                quad(vc, last, packedLight, packedOverlay,
                        245, 197, 92,
                        cx, cy, z, x2, y2, z, x1, y1, z,
                        cx, cy, z, 0, 0, -1);
            }
        }
    }

    private static void clothPanel(PoseStack pose,
                                   MultiBufferSource buffers,
                                   int packedLight, int packedOverlay,
                                   int r, int g, int b,
                                   double x1, double y1, double z,
                                   double x2, double y2) {
        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityCutout(WHITE_TEXTURE));
        PoseStack.Pose last = pose.last();
        quad(vc, last, packedLight, packedOverlay, r, g, b,
                x1, y1, z, x2, y1, z, x2, y2, z, x1, y2, z,
                0, 0, 1);
        quad(vc, last, packedLight, packedOverlay,
                (int) (r * 0.82), (int) (g * 0.82), (int) (b * 0.82),
                x2, y1, z, x1, y1, z, x1, y2, z, x2, y2, z,
                0, 0, -1);
    }

    private static void box(PoseStack pose,
                            MultiBufferSource buffers,
                            int packedLight, int packedOverlay,
                            ResourceLocation texture,
                            int r, int g, int b,
                            double x1, double y1, double z1,
                            double x2, double y2, double z2) {
        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityCutout(texture));
        PoseStack.Pose last = pose.last();
        quad(vc, last, packedLight, packedOverlay, r, g, b,
                x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2,
                0, 0, 1);
        quad(vc, last, packedLight, packedOverlay, r, g, b,
                x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1,
                0, 0, -1);
        quad(vc, last, packedLight, packedOverlay, r, g, b,
                x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2,
                1, 0, 0);
        quad(vc, last, packedLight, packedOverlay, r, g, b,
                x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1,
                -1, 0, 0);
        quad(vc, last, packedLight, packedOverlay, r, g, b,
                x1, y2, z2, x2, y2, z2, x2, y2, z1, x1, y2, z1,
                0, 1, 0);
        quad(vc, last, packedLight, packedOverlay, r, g, b,
                x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2,
                0, -1, 0);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose,
                             int packedLight, int packedOverlay,
                             int r, int g, int b,
                             double ax, double ay, double az,
                             double bx, double by, double bz,
                             double cx, double cy, double cz,
                             double dx, double dy, double dz,
                             float nx, float ny, float nz) {
        Matrix4f matrix = pose.pose();
        Matrix3f normal = pose.normal();
        vertex(vc, matrix, normal, packedLight, packedOverlay,
                r, g, b, ax, ay, az, 0.0F, 1.0F, nx, ny, nz);
        vertex(vc, matrix, normal, packedLight, packedOverlay,
                r, g, b, bx, by, bz, 1.0F, 1.0F, nx, ny, nz);
        vertex(vc, matrix, normal, packedLight, packedOverlay,
                r, g, b, cx, cy, cz, 1.0F, 0.0F, nx, ny, nz);
        vertex(vc, matrix, normal, packedLight, packedOverlay,
                r, g, b, dx, dy, dz, 0.0F, 0.0F, nx, ny, nz);
    }

    private static void vertex(VertexConsumer vc, Matrix4f matrix,
                               Matrix3f normal, int packedLight,
                               int packedOverlay, int r, int g, int b,
                               double x, double y, double z,
                               float u, float v,
                               float nx, float ny, float nz) {
        vc.vertex(matrix, (float) x, (float) y, (float) z)
                .color(r, g, b, 255)
                .uv(u, v)
                .overlayCoords(packedOverlay)
                .uv2(packedLight)
                .normal(normal, nx, ny, nz)
                .endVertex();
    }

    @Override
    public boolean shouldRenderOffScreen(ShopFlagBlockEntity flag) {
        return false;
    }
}
