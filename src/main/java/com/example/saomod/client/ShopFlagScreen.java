package com.example.saomod.client;

import com.example.saomod.network.ModNetwork;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * fix492: shop-flag range setting. Sliders set how far the shop
 * range extends west/east/north/south/up/down from the flag
 * (totals capped at 100 x 100 x 32); while this screen is open
 * the range is drawn in the world as a translucent cyan box
 * with corner pillars, and confirming hides it again. The shop
 * is closed while editing; cancelling (Esc / button) restores
 * the previous range. The server re-validates everything,
 * including the indestructible-block scan, on confirm.
 */
public class ShopFlagScreen extends Screen {

    private static final ResourceLocation WHITE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("minecraft",
                    "textures/block/white_concrete.png");

    private static final String[] LABELS =
            {"西へ", "東へ", "北へ", "南へ", "上へ", "下へ"};
    private static final int[] MAXES = {99, 99, 99, 99, 31, 31};

    // Range preview shown only while editing.
    private static BlockPos previewPos;
    private static int[] previewExtents;

    private final BlockPos pos;
    private final int[] extents;
    private final int footfallPercent;
    private final int stock;
    private boolean open;
    private boolean finished;
    private EditBox nameBox;
    private Button openButton;

    public ShopFlagScreen(BlockPos pos, String shopName, int color,
                          int[] extents, boolean open,
                          boolean confirmed, int footfallPercent,
                          int stock) {
        super(Component.literal("店旗の設定"));
        this.pos = pos;
        this.extents = extents.clone();
        this.open = open;
        this.footfallPercent = footfallPercent;
        this.stock = stock;
        this.initialName = shopName;
    }

    private final String initialName;

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int panelW() {
        return Math.min(400, width - 16);
    }

    private int panelH() {
        return Math.min(320, height - 16);
    }

    private int panelX() {
        return (width - panelW()) / 2;
    }

    private int panelY() {
        return (height - panelH()) / 2;
    }

    @Override
    protected void init() {
        super.init();
        int x = panelX();
        int y = panelY();
        nameBox = new EditBox(font, x + 90, y + 34, 220, 18,
                Component.literal("店名"));
        nameBox.setMaxLength(24);
        nameBox.setValue(initialName);
        addRenderableWidget(nameBox);
        for (int i = 0; i < 6; i++) {
            final int index = i;
            int rowY = y + 66 + i * 26;
            addRenderableWidget(new AbstractSliderButton(
                    x + 90, rowY, 220, 18,
                    Component.literal(LABELS[i] + " "
                            + extents[i]),
                    extents[i] / (double) MAXES[i]) {
                @Override
                protected void updateMessage() {
                    setMessage(Component.literal(LABELS[index]
                            + " " + extents[index]));
                }

                @Override
                protected void applyValue() {
                    int value = (int) Math.round(
                            this.value * MAXES[index]);
                    extents[index] = value;
                    clampPair(index);
                    updateMessage();
                    updatePreview();
                }
            });
        }
        openButton = Button.builder(
                Component.literal(open ? "営業中（開店）"
                        : "閉店中"),
                b -> {
                    open = !open;
                    b.setMessage(Component.literal(
                            open ? "営業中（開店）" : "閉店中"));
                }).bounds(x + 24, y + 232, 150, 20).build();
        addRenderableWidget(openButton);
        addRenderableWidget(Button.builder(
                Component.literal("範囲を確定"),
                b -> confirm()).bounds(x + 190, y + 232, 150, 20)
                .build());
        addRenderableWidget(Button.builder(
                Component.literal("キャンセル"),
                b -> onClose()).bounds(x + 190, y + 260, 150, 20)
                .build());
        updatePreview();
    }

    /** Keep pair totals within 100 (horizontal) / 32 (vertical)
     *  by shrinking the opposite side. */
    private void clampPair(int index) {
        int pair = index % 2 == 0 ? index + 1 : index - 1;
        int cap = index < 4 ? 99 : 31;
        if (extents[index] + extents[pair] > cap) {
            extents[pair] = cap - extents[index];
        }
    }

    private void updatePreview() {
        previewPos = pos;
        previewExtents = extents.clone();
    }

    private void confirm() {
        finished = true;
        previewPos = null;
        previewExtents = null;
        ModNetwork.CHANNEL.sendToServer(
                new ModNetwork.ShopActionPacket(0, pos, 0, 0L,
                        extents.clone(), nameBox.getValue(), open));
        onClose();
    }

    @Override
    public void onClose() {
        if (!finished) {
            ModNetwork.CHANNEL.sendToServer(
                    new ModNetwork.ShopActionPacket(1, pos, 0, 0L,
                            extents.clone(), "", open));
        }
        previewPos = null;
        previewExtents = null;
        super.onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(graphics);
        int x = panelX();
        int y = panelY();
        int w = panelW();
        int h = panelH();
        graphics.fill(x, y, x + w, y + h, 0xE61C2E3C);
        graphics.fill(x, y, x + w, y + 24, 0xFF12222E);
        graphics.drawString(font, "店旗の設定（設定中は閉店）",
                x + 12, y + 8, 0xFFD7F3EE);
        graphics.drawString(font, "店名", x + 24, y + 39, 0xFFD7F3EE);
        for (int i = 0; i < 6; i++) {
            graphics.drawString(font, LABELS[i], x + 24,
                    y + 71 + i * 26, 0xFFD7F3EE);
            graphics.drawString(font, String.valueOf(extents[i]),
                    x + 320, y + 71 + i * 26, 0xFFFFFFFF);
        }
        int widthTotal = extents[0] + extents[1] + 1;
        int depthTotal = extents[2] + extents[3] + 1;
        int heightTotal = extents[4] + extents[5] + 1;
        graphics.drawString(font,
                "範囲: 東西" + widthTotal + " × 南北" + depthTotal
                        + " × 高さ" + heightTotal
                        + "（最大100×100×32）",
                x + 24, y + 226 - 12, 0xFF67E8F0);
        graphics.drawString(font,
                "在庫 " + stock + "点 / 客入り倍率 x"
                        + String.format("%.2f",
                                footfallPercent / 100.0)
                        + "（近くの店が多いほど上がる）",
                x + 24, y + h - 24, 0xFF9FB6C4);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    // ---------------------------------------------------- range preview

    /** Translucent range box + corner pillars, only while the
     *  owner is setting the range. Called from ClientSetup. */
    public static void renderRangePreview(
            RenderLevelStageEvent event) {
        if (previewPos == null || previewExtents == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        int[] e = previewExtents;
        double x1 = previewPos.getX() - e[0];
        double x2 = previewPos.getX() + e[1] + 1.0;
        double z1 = previewPos.getZ() - e[2];
        double z2 = previewPos.getZ() + e[3] + 1.0;
        double y1 = previewPos.getY() - e[5];
        double y2 = previewPos.getY() + e[4] + 1.0;
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        RenderType type = RenderType.entityTranslucent(WHITE_TEXTURE);
        MultiBufferSource.BufferSource buffers =
                mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(type);
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        // Walls (both windings so it reads from inside too).
        wall(vc, matrix, normal, camera,
                x1, y1, z1, x2, y2, z1);
        wall(vc, matrix, normal, camera,
                x2, y1, z2, x1, y2, z2);
        wall(vc, matrix, normal, camera,
                x2, y1, z1, x2, y2, z2);
        wall(vc, matrix, normal, camera,
                x1, y1, z2, x1, y2, z1);
        // Floor grid tint.
        quad(vc, matrix, normal, camera, 40,
                x1, y1 + 0.02, z1, x2, y1 + 0.02, z1,
                x2, y1 + 0.02, z2, x1, y1 + 0.02, z2);
        quad(vc, matrix, normal, camera, 40,
                x1, y1 + 0.02, z2, x2, y1 + 0.02, z2,
                x2, y1 + 0.02, z1, x1, y1 + 0.02, z1);
        // Corner pillars, brighter.
        double[][] corners = {{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}};
        for (double[] corner : corners) {
            double cx = corner[0];
            double cz = corner[1];
            double insetX = cx == x1 ? 0.18 : -0.18;
            double insetZ = cz == z1 ? 0.18 : -0.18;
            wall(vc, matrix, normal, camera,
                    cx, y1, cz, cx + insetX, y2, cz, 200);
            wall(vc, matrix, normal, camera,
                    cx, y1, cz, cx, y2, cz + insetZ, 200);
        }
        buffers.endBatch(type);
    }

    private static void wall(VertexConsumer vc, Matrix4f matrix,
                             Matrix3f normal, Vec3 camera,
                             double ax, double ay, double az,
                             double bx, double by, double bz) {
        wall(vc, matrix, normal, camera, ax, ay, az, bx, by, bz, 56);
    }

    private static void wall(VertexConsumer vc, Matrix4f matrix,
                             Matrix3f normal, Vec3 camera,
                             double ax, double ay, double az,
                             double bx, double by, double bz,
                             int alpha) {
        quad(vc, matrix, normal, camera, alpha,
                ax, ay, az, bx, ay, bz, bx, by, bz, ax, by, az);
        quad(vc, matrix, normal, camera, alpha,
                bx, ay, bz, ax, ay, az, ax, by, az, bx, by, bz);
    }

    private static void quad(VertexConsumer vc, Matrix4f matrix,
                             Matrix3f normal, Vec3 camera, int alpha,
                             double ax, double ay, double az,
                             double bx, double by, double bz,
                             double cx, double cy, double cz,
                             double dx, double dy, double dz) {
        vertex(vc, matrix, normal, camera, alpha, ax, ay, az);
        vertex(vc, matrix, normal, camera, alpha, bx, by, bz);
        vertex(vc, matrix, normal, camera, alpha, cx, cy, cz);
        vertex(vc, matrix, normal, camera, alpha, dx, dy, dz);
    }

    private static void vertex(VertexConsumer vc, Matrix4f matrix,
                               Matrix3f normal, Vec3 camera,
                               int alpha,
                               double x, double y, double z) {
        vc.vertex(matrix, (float) (x - camera.x),
                        (float) (y - camera.y),
                        (float) (z - camera.z))
                .color(103, 216, 240, alpha)
                .uv(0.0F, 0.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(0xF000F0)
                .normal(normal, 0.0F, 1.0F, 0.0F)
                .endVertex();
    }
}
