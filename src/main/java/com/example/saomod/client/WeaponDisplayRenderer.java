package com.example.saomod.client;

import com.example.saomod.block.WeaponDisplayBlock;
import com.example.saomod.block.WeaponDisplayBlockEntity;
import com.example.saomod.block.WeaponDisplayRules;
import com.example.saomod.equipment.EquipmentData;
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
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * fix491: draws the displayed stack with its held model (the
 * saomod:held override is forced on for the resolve, so a
 * displayed sword/gun looks exactly as it does in hand, never
 * the flat inventory icon), plus the turntable plate, the
 * showcase glass, and the nameplate (name + plus level, and
 * the コル price / 予約中 when the shop has set them).
 */
public class WeaponDisplayRenderer
        implements BlockEntityRenderer<WeaponDisplayBlockEntity> {

    private static final ResourceLocation GLASS_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/block/glass.png");
    private static final ResourceLocation PLATE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft",
                    "textures/block/polished_blackstone.png");
    private static final ResourceLocation CYAN_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft",
                    "textures/block/cyan_concrete.png");

    public WeaponDisplayRenderer(
            BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(WeaponDisplayBlockEntity display,
                       float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight,
                       int packedOverlay) {
        if (display.isExtension() || display.getLevel() == null) {
            return;
        }
        WeaponDisplayBlock.Kind kind = display.kind();
        Direction facing = display.getBlockState()
                .getValue(WeaponDisplayBlock.FACING);
        double time = display.getLevel().getGameTime() + partialTick;

        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        // Local axes from here: +X = viewer's right (extension
        // side), +Y = up, +Z = out of the fixture front.

        if (kind == WeaponDisplayBlock.Kind.ROTATING_PEDESTAL) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(
                    (float) (time * 2.25 % 360.0)));
            drawBox(pose, buffers, packedLight, packedOverlay,
                    PLATE_TEXTURE, -0.44, 0.78, -0.44,
                    0.44, 0.88, 0.44, 255);
            drawBox(pose, buffers, packedLight, packedOverlay,
                    CYAN_TEXTURE, -0.30, 0.88, -0.05,
                    0.30, 0.905, 0.05, 255);
            pose.popPose();
        }

        for (int slot = 0; slot < display.slotCount(); slot++) {
            ItemStack stack = display.getItem(slot);
            if (!stack.isEmpty()) {
                renderSlot(display, kind, slot, stack, time, pose,
                        buffers, packedLight, packedOverlay);
            }
        }

        drawGlass(kind, pose, buffers, packedLight, packedOverlay);
        pose.popPose();

        renderNameplates(display, kind, facing, pose, buffers,
                packedLight);
    }

    private void renderSlot(WeaponDisplayBlockEntity display,
                            WeaponDisplayBlock.Kind kind, int slot,
                            ItemStack stack, double time,
                            PoseStack pose, MultiBufferSource buffers,
                            int packedLight, int packedOverlay) {
        double[] pos = slotPosition(kind, slot);
        WeaponDisplayRules.Shape shape =
                WeaponDisplayRules.shapeOf(stack);
        pose.pushPose();
        pose.translate(pos[0], pos[1], pos[2]);
        if (kind == WeaponDisplayBlock.Kind.ROTATING_PEDESTAL) {
            pose.mulPose(Axis.YP.rotationDegrees(
                    (float) (time * 2.25 % 360.0)));
        }
        if (kind == WeaponDisplayBlock.Kind.SHOWCASE_CUBE) {
            pose.translate(0.0,
                    Math.sin(time * 0.08) * 0.035, 0.0);
            pose.mulPose(Axis.YP.rotationDegrees(
                    (float) (time * 1.2 % 360.0)));
        }
        if (display.flipped()) {
            pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        }
        pose.mulPose(Axis.ZP.rotationDegrees(
                zRotation(kind, shape)));
        float scale = scaleFor(kind, shape);
        pose.scale(scale, scale, scale);
        ClientSetup.beginDisplayRender();
        try {
            Minecraft.getInstance().getItemRenderer().renderStatic(
                    stack, ItemDisplayContext.FIXED, packedLight,
                    packedOverlay, pose, buffers,
                    display.getLevel(), slot);
        } finally {
            ClientSetup.endDisplayRender();
        }
        pose.popPose();
    }

    /** Slot centre in fixture-local coordinates. */
    private static double[] slotPosition(WeaponDisplayBlock.Kind kind,
                                         int slot) {
        return switch (kind) {
            case PEDESTAL -> new double[] {0.0, 1.28, 0.0};
            case ROTATING_PEDESTAL -> new double[] {0.0, 1.30, 0.0};
            case RACK -> new double[] {0.5, 0.62, 0.0};
            case TWO_TIER_RACK ->
                    new double[] {0.5, slot == 0 ? 0.48 : 0.98, 0.0};
            case VERTICAL_STAND ->
                    new double[] {0.0, slot == 0 ? 0.74 : 1.54, 0.0};
            case TABLETOP_STAND -> new double[] {0.0, 0.42, 0.0};
            case WALL_MOUNT -> new double[] {0.5, 0.56, 0.02};
            case WALL_RAIL -> new double[] {0.5,
                    0.34 + slot * 0.65, 0.02};
            case WALL_HOOK -> new double[] {0.0, 0.54, 0.05};
            case SHOWCASE_COUNTER -> new double[] {0.5, 0.56, 0.0};
            case SHOWCASE_VERTICAL -> new double[] {0.0, 1.04, 0.0};
            case SHOWCASE_CUBE -> new double[] {0.0, 0.54, 0.0};
            case EXTENSION -> new double[] {0.0, 0.5, 0.0};
        };
    }

    /**
     * Roll of the held model. FIXED display mirrors the sprite
     * (tip upper-left for blades), so: horizontal = +45,
     * tip-up = -45, stuck tip-down = +135, diagonal = 0.
     * Guns already lie horizontal, bows stand vertical.
     */
    private static float zRotation(WeaponDisplayBlock.Kind kind,
                                   WeaponDisplayRules.Shape shape) {
        boolean stuck = kind == WeaponDisplayBlock.Kind.PEDESTAL
                || kind == WeaponDisplayBlock.Kind.ROTATING_PEDESTAL;
        boolean upright = kind
                == WeaponDisplayBlock.Kind.SHOWCASE_VERTICAL;
        boolean diagonal = kind == WeaponDisplayBlock.Kind.WALL_HOOK
                || kind == WeaponDisplayBlock.Kind.SHOWCASE_CUBE;
        return switch (shape) {
            case GUN -> upright ? 90.0F : 0.0F;
            case BOW -> (stuck || upright || diagonal) ? 0.0F : 90.0F;
            case SHIELD -> 0.0F;
            case WHIP -> stuck ? 20.0F : diagonal ? 0.0F : 30.0F;
            default -> stuck ? 135.0F
                    : upright ? -45.0F
                    : diagonal ? 0.0F : 45.0F;
        };
    }

    private static float scaleFor(WeaponDisplayBlock.Kind kind,
                                  WeaponDisplayRules.Shape shape) {
        float base = switch (shape) {
            case GUN -> 1.10F;
            case BOW -> 0.80F;
            case SHIELD -> 0.72F;
            default -> 0.95F;
        };
        float fixture = switch (kind) {
            case TABLETOP_STAND -> 0.58F;
            case WALL_HOOK -> 0.80F;
            case SHOWCASE_CUBE -> 0.50F;
            case TWO_TIER_RACK, WALL_RAIL -> 0.88F;
            case PEDESTAL, ROTATING_PEDESTAL -> 0.94F;
            default -> 1.0F;
        };
        return base * fixture;
    }

    private void drawGlass(WeaponDisplayBlock.Kind kind, PoseStack pose,
                           MultiBufferSource buffers, int packedLight,
                           int packedOverlay) {
        double[] box = switch (kind) {
            case SHOWCASE_COUNTER ->
                    new double[] {-0.44, 0.31, -0.40, 1.44, 0.91, 0.40};
            case SHOWCASE_VERTICAL ->
                    new double[] {-0.40, 0.19, -0.40, 0.40, 1.81, 0.40};
            case SHOWCASE_CUBE ->
                    new double[] {-0.42, 0.13, -0.42, 0.42, 0.88, 0.42};
            default -> null;
        };
        if (box != null) {
            drawShell(pose, buffers, packedLight, packedOverlay,
                    GLASS_TEXTURE, box[0], box[1], box[2],
                    box[3], box[4], box[5], 190);
        }
    }

    /** Five faces (no bottom) of a glass case. */
    private static void drawShell(PoseStack pose,
                                  MultiBufferSource buffers,
                                  int packedLight, int packedOverlay,
                                  ResourceLocation texture,
                                  double x1, double y1, double z1,
                                  double x2, double y2, double z2,
                                  int alpha) {
        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityTranslucent(texture));
        PoseStack.Pose last = pose.last();
        // front (+Z), back (-Z), right (+X), left (-X), top (+Y)
        quad(vc, last, packedLight, packedOverlay, alpha,
                x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2,
                0, 0, 1);
        quad(vc, last, packedLight, packedOverlay, alpha,
                x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1,
                0, 0, -1);
        quad(vc, last, packedLight, packedOverlay, alpha,
                x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2,
                1, 0, 0);
        quad(vc, last, packedLight, packedOverlay, alpha,
                x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1,
                -1, 0, 0);
        quad(vc, last, packedLight, packedOverlay, alpha,
                x1, y2, z2, x2, y2, z2, x2, y2, z1, x1, y2, z1,
                0, 1, 0);
    }

    /** Solid cuboid (turntable plate). */
    private static void drawBox(PoseStack pose,
                                MultiBufferSource buffers,
                                int packedLight, int packedOverlay,
                                ResourceLocation texture,
                                double x1, double y1, double z1,
                                double x2, double y2, double z2,
                                int alpha) {
        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityCutout(texture));
        PoseStack.Pose last = pose.last();
        quad(vc, last, packedLight, packedOverlay, alpha,
                x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2,
                0, 0, 1);
        quad(vc, last, packedLight, packedOverlay, alpha,
                x2, y1, z1, x1, y1, z1, x1, y2, z1, x2, y2, z1,
                0, 0, -1);
        quad(vc, last, packedLight, packedOverlay, alpha,
                x2, y1, z2, x2, y1, z1, x2, y2, z1, x2, y2, z2,
                1, 0, 0);
        quad(vc, last, packedLight, packedOverlay, alpha,
                x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1,
                -1, 0, 0);
        quad(vc, last, packedLight, packedOverlay, alpha,
                x1, y2, z2, x2, y2, z2, x2, y2, z1, x1, y2, z1,
                0, 1, 0);
        quad(vc, last, packedLight, packedOverlay, alpha,
                x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2,
                0, -1, 0);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose,
                             int packedLight, int packedOverlay,
                             int alpha,
                             double ax, double ay, double az,
                             double bx, double by, double bz,
                             double cx, double cy, double cz,
                             double dx, double dy, double dz,
                             float nx, float ny, float nz) {
        Matrix4f matrix = pose.pose();
        Matrix3f normal = pose.normal();
        vertex(vc, matrix, normal, packedLight, packedOverlay, alpha,
                ax, ay, az, 0.0F, 1.0F, nx, ny, nz);
        vertex(vc, matrix, normal, packedLight, packedOverlay, alpha,
                bx, by, bz, 1.0F, 1.0F, nx, ny, nz);
        vertex(vc, matrix, normal, packedLight, packedOverlay, alpha,
                cx, cy, cz, 1.0F, 0.0F, nx, ny, nz);
        vertex(vc, matrix, normal, packedLight, packedOverlay, alpha,
                dx, dy, dz, 0.0F, 0.0F, nx, ny, nz);
    }

    private static void vertex(VertexConsumer vc, Matrix4f matrix,
                               Matrix3f normal, int packedLight,
                               int packedOverlay, int alpha,
                               double x, double y, double z,
                               float u, float v,
                               float nx, float ny, float nz) {
        vc.vertex(matrix, (float) x, (float) y, (float) z)
                .color(255, 255, 255, alpha)
                .uv(u, v)
                .overlayCoords(packedOverlay)
                .uv2(packedLight)
                .normal(normal, nx, ny, nz)
                .endVertex();
    }

    private void renderNameplates(WeaponDisplayBlockEntity display,
                                  WeaponDisplayBlock.Kind kind,
                                  Direction facing, PoseStack pose,
                                  MultiBufferSource buffers,
                                  int packedLight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.distanceToSqr(
                display.getBlockPos().getX() + 0.5,
                display.getBlockPos().getY() + 0.5,
                display.getBlockPos().getZ() + 0.5) > 256.0) {
            return;
        }
        Font font = mc.font;
        for (int slot = 0; slot < display.slotCount(); slot++) {
            ItemStack stack = display.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            double[] pos = slotPosition(kind, slot);
            double labelY = switch (kind) {
                case PEDESTAL, ROTATING_PEDESTAL -> 0.62;
                case TABLETOP_STAND -> 0.16;
                case SHOWCASE_CUBE -> 0.18;
                case SHOWCASE_VERTICAL -> 0.34;
                default -> Math.max(0.14, pos[1] - 0.34);
            };
            double labelZ = kind.wall ? 0.18 : 0.54;
            Component name = EquipmentData.withPlusName(stack,
                    stack.getHoverName());
            String sub = display.reserved(slot) ? "予約中"
                    : display.price(slot) > 0L
                            ? String.format("%,d コル",
                                    display.price(slot))
                            : null;
            pose.pushPose();
            pose.translate(0.5, 0.0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
            pose.translate(pos[0], labelY, labelZ);
            float s = 0.011F;
            pose.scale(s, -s, s);
            Matrix4f matrix = pose.last().pose();
            font.drawInBatch(name, -font.width(name) / 2.0F, 0.0F,
                    0xFFFFFFFF, false, matrix, buffers,
                    Font.DisplayMode.NORMAL, 0x66000000, packedLight);
            if (sub != null) {
                Component subText = Component.literal(sub);
                font.drawInBatch(subText,
                        -font.width(subText) / 2.0F, 10.0F,
                        display.reserved(slot)
                                ? 0xFFF9A8D4 : 0xFFF5C55C,
                        false, matrix, buffers,
                        Font.DisplayMode.NORMAL, 0x66000000,
                        packedLight);
            }
            pose.popPose();
        }
    }

    @Override
    public boolean shouldRenderOffScreen(
            WeaponDisplayBlockEntity display) {
        return false;
    }
}
