package com.example.saomod.client;

import com.example.saomod.entity.VehicleEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * fix496: part models for the GGO rental vehicles, drawn in
 * code with vanilla textures (no PNG upload). The buggy is
 * the gold three-wheel cruiser from the user's reference
 * photos: big front wheel, long raked fork, round headlight,
 * orange indicators, mirrors, gold tank and fenders, exposed
 * engine, tandem seat. Wheels rotate and steer, the body
 * leans and bobs; the mech horse gallops with two-segment
 * legs, swaying neck / tail and glowing eyes / core.
 * Local space: +Z forward, +X left, origin on the ground.
 */
public class VehicleRenderer
        extends EntityRenderer<VehicleEntity> {

    private static final ResourceLocation WHITE =
            ResourceLocation.fromNamespaceAndPath("minecraft",
                    "textures/block/white_concrete.png");
    private static final ResourceLocation GOLD =
            ResourceLocation.fromNamespaceAndPath("minecraft",
                    "textures/block/gold_block.png");
    private static final ResourceLocation IRON =
            ResourceLocation.fromNamespaceAndPath("minecraft",
                    "textures/block/iron_block.png");
    private static final ResourceLocation DARK =
            ResourceLocation.fromNamespaceAndPath("minecraft",
                    "textures/block/polished_blackstone.png");

    // Palette.
    private static final int[] GOLD_C = {212, 160, 62};
    private static final int[] GOLD_DARK = {168, 118, 38};
    private static final int[] SILVER = {196, 202, 210};
    private static final int[] STEEL = {110, 116, 124};
    private static final int[] BLACK = {26, 26, 30};
    private static final int[] TYRE = {18, 18, 20};
    private static final int[] SEAT = {34, 30, 34};
    private static final int[] ORANGE = {240, 128, 32};
    private static final int[] OLIVE = {92, 102, 66};
    private static final int[] OLIVE_DARK = {58, 66, 44};
    private static final int[] SAND = {176, 154, 104};
    private static final int[] TEAL_GLOW = {64, 224, 208};
    private static final int[] LAMP = {255, 244, 200};
    private static final int[] RED_GLOW = {255, 70, 60};

    private PoseStack pose;
    private MultiBufferSource buffers;
    private int light;
    private int overlay;

    public VehicleRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.9F;
    }

    @Override
    public void render(VehicleEntity entity, float entityYaw,
                       float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        this.pose = poseStack;
        this.buffers = buffer;
        this.light = packedLight;
        this.overlay = OverlayTexture.NO_OVERLAY;
        double time = entity.tickCount + partialTick;
        float speed = entity.speedPerSecond();
        // Wheel / leg phase from distance travelled.
        float phase = entity.renderPhase(partialTick);
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-entityYaw));
        // Lean around the forward axis; stumble shakes.
        float leanDeg = (float) Math.toDegrees(entity.lean());
        if (entity.flag(VehicleEntity.FLAG_STUMBLE)) {
            leanDeg += (float) Math.sin(time * 2.4) * 4.0F;
        }
        poseStack.mulPose(Axis.ZP.rotationDegrees(leanDeg));
        if (entity.flag(VehicleEntity.FLAG_WHEELIE)) {
            poseStack.translate(0.0, 0.28, -0.55);
            poseStack.mulPose(Axis.XP.rotationDegrees(16.0F));
            poseStack.translate(0.0, -0.28, 0.55);
        }
        switch (entity.kind()) {
            case BUGGY -> renderBuggy(entity, time, speed, phase);
            case BIKE -> renderBike(entity, time, speed, phase);
            case MECH_HORSE ->
                    renderHorse(entity, time, speed, phase);
        }
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack,
                buffer, packedLight);
    }

    // ------------------------------------------------ buggy

    private void renderBuggy(VehicleEntity e, double time,
                             float speed, float phase) {
        float bob = Math.abs(speed) > 0.5F
                ? (float) Math.sin(time * 0.9) * 0.012F : 0.0F;
        pose.translate(0.0, bob, 0.0);
        float steer = e.steerAngle() * 24.0F;

        // Rear wheels + gold fenders.
        for (int s = -1; s <= 1; s += 2) {
            wheel(s * 0.80, 0.40, -1.02, 0.40, 0.24, phase, 0.0F);
            fender(s * 0.80, 0.40, -1.02, 0.50, 0.34, GOLD_C);
            // Exhaust pipe along each side.
            part(0.07, 0.07, 1.15, s * 0.52, 0.34, -0.55,
                    0, 0, 0, IRON, SILVER, false);
            part(0.10, 0.10, 0.22, s * 0.52, 0.34, -1.18,
                    0, 0, 0, IRON, STEEL, false);
            // Floorboard.
            part(0.34, 0.05, 0.62, s * 0.48, 0.30, 0.18,
                    0, 0, 0, DARK, BLACK, false);
            // Rear shock.
            part(0.07, 0.55, 0.07, s * 0.55, 0.62, -0.92,
                    18, 0, s * 10, IRON, STEEL, false);
        }
        // Frame + engine (exposed, finned) + radiator.
        part(0.44, 0.16, 1.90, 0, 0.52, -0.05, 0, 0, 0,
                DARK, BLACK, false);
        part(0.52, 0.52, 0.78, 0, 0.55, 0.28, 0, 0, 0,
                IRON, STEEL, false);
        for (int i = 0; i < 5; i++) {
            part(0.58, 0.05, 0.70, 0, 0.36 + i * 0.10, 0.28,
                    0, 0, 0, DARK, BLACK, false);
        }
        part(0.46, 0.58, 0.12, 0, 0.62, 0.74, -8, 0, 0,
                DARK, new int[]{52, 56, 62}, false);
        for (int i = 0; i < 4; i++) {
            part(0.40, 0.04, 0.03, 0, 0.44 + i * 0.13, 0.81,
                    -8, 0, 0, IRON, SILVER, false);
        }
        // Gold tank (teardrop: three shrinking boxes).
        part(0.46, 0.34, 0.72, 0, 1.00, 0.34, -6, 0, 0,
                GOLD, GOLD_C, false);
        part(0.40, 0.28, 0.40, 0, 1.02, 0.72, -14, 0, 0,
                GOLD, GOLD_C, false);
        part(0.34, 0.24, 0.34, 0, 0.98, 0.02, 4, 0, 0,
                GOLD, GOLD_DARK, false);
        part(0.12, 0.06, 0.12, 0, 1.20, 0.42, 0, 0, 0,
                IRON, SILVER, false); // filler cap
        // Tandem seat + small backrest + rear rack.
        part(0.52, 0.16, 0.66, 0, 0.96, -0.28, 3, 0, 0,
                WHITE, SEAT, false);
        part(0.50, 0.18, 0.58, 0, 1.04, -0.86, 6, 0, 0,
                WHITE, SEAT, false);
        part(0.48, 0.34, 0.10, 0, 1.28, -1.18, 10, 0, 0,
                WHITE, SEAT, false);
        part(0.56, 0.05, 0.30, 0, 0.92, -1.30, 0, 0, 0,
                IRON, STEEL, false);
        // Tail light.
        part(0.20, 0.10, 0.05, 0, 0.88, -1.47, 0, 0, 0,
                WHITE, RED_GLOW, true);

        // Steering assembly: raked fork, front wheel, bars.
        pose.pushPose();
        pose.translate(0.0, 1.08, 0.78);
        pose.mulPose(Axis.YP.rotationDegrees(steer));
        pose.translate(0.0, -1.08, -0.78);
        wheel(0.0, 0.44, 1.28, 0.44, 0.20, phase, 0.0F);
        fender(0.0, 0.44, 1.28, 0.54, 0.30, GOLD_C);
        for (int s = -1; s <= 1; s += 2) {
            // Long raked fork legs.
            part(0.07, 1.30, 0.07, s * 0.16, 0.78, 1.02,
                    -32, 0, 0, IRON, SILVER, false);
            part(0.09, 0.55, 0.09, s * 0.16, 0.48, 1.20,
                    -32, 0, 0, GOLD, GOLD_DARK, false);
            // Handlebar halves + grips + mirrors.
            part(0.42, 0.06, 0.06, s * 0.30, 1.34, 0.62,
                    0, s * -18, 0, IRON, SILVER, false);
            part(0.20, 0.08, 0.08, s * 0.52, 1.34, 0.55,
                    0, s * -18, 0, DARK, BLACK, false);
            part(0.04, 0.30, 0.04, s * 0.48, 1.52, 0.60,
                    -12, 0, s * -14, IRON, STEEL, false);
            part(0.20, 0.13, 0.04, s * 0.56, 1.68, 0.56,
                    -8, s * -16, 0, IRON, SILVER, false);
            // Orange indicators.
            part(0.10, 0.10, 0.10, s * 0.34, 1.10, 0.96,
                    0, 0, 0, WHITE, ORANGE, true);
        }
        part(0.10, 0.34, 0.10, 0, 1.18, 0.72, 24, 0, 0,
                IRON, STEEL, false); // steering head
        // Round headlight, lit.
        disc(0.0, 1.12, 0.98, 0.19, 0.12, IRON, STEEL, false);
        disc(0.0, 1.12, 1.05, 0.155, 0.03, WHITE, LAMP, true);
        pose.popPose();
    }

    // ------------------------------------------------- bike

    private void renderBike(VehicleEntity e, double time,
                            float speed, float phase) {
        float bob = Math.abs(speed) > 0.5F
                ? (float) Math.sin(time * 1.1) * 0.010F : 0.0F;
        pose.translate(0.0, bob, 0.0);
        float steer = e.steerAngle() * 26.0F;

        wheel(0.0, 0.38, -0.98, 0.38, 0.20, phase, 0.0F);
        // Swingarm + exhaust.
        for (int s = -1; s <= 1; s += 2) {
            part(0.07, 0.10, 0.95, s * 0.14, 0.42, -0.55,
                    4, 0, 0, DARK, BLACK, false);
        }
        part(0.13, 0.13, 0.85, 0.26, 0.42, -0.62, -4, 0, 0,
                IRON, SILVER, false);
        part(0.16, 0.16, 0.30, 0.26, 0.46, -1.05, -4, 0, 0,
                DARK, BLACK, false);
        // Engine + frame.
        part(0.44, 0.46, 0.80, 0, 0.52, 0.02, 0, 0, 0,
                DARK, new int[]{44, 48, 54}, false);
        for (int i = 0; i < 4; i++) {
            part(0.50, 0.05, 0.66, 0, 0.36 + i * 0.11, 0.02,
                    0, 0, 0, IRON, STEEL, false);
        }
        part(0.30, 0.14, 1.30, 0, 0.86, -0.12, 3, 0, 0,
                WHITE, OLIVE_DARK, false);
        // Tank + seat + tail, teal glow line.
        part(0.42, 0.32, 0.78, 0, 1.02, 0.30, -8, 0, 0,
                WHITE, OLIVE, false);
        part(0.36, 0.24, 0.36, 0, 1.00, 0.72, -18, 0, 0,
                WHITE, OLIVE, false);
        part(0.38, 0.14, 0.72, 0, 1.00, -0.42, 5, 0, 0,
                WHITE, SEAT, false);
        part(0.34, 0.18, 0.44, 0, 1.06, -0.92, 14, 0, 0,
                WHITE, OLIVE, false);
        for (int s = -1; s <= 1; s += 2) {
            part(0.03, 0.05, 1.55, s * 0.23, 0.88, -0.10,
                    3, 0, 0, WHITE, TEAL_GLOW, true);
            part(0.30, 0.05, 0.44, s * 0.34, 0.34, -0.05,
                    0, 0, 0, DARK, BLACK, false); // pegs
        }
        part(0.18, 0.08, 0.05, 0, 1.02, -1.16, 14, 0, 0,
                WHITE, RED_GLOW, true);

        // Steering: fork, front wheel, fairing, bars.
        pose.pushPose();
        pose.translate(0.0, 1.02, 0.72);
        pose.mulPose(Axis.YP.rotationDegrees(steer));
        pose.translate(0.0, -1.02, -0.72);
        wheel(0.0, 0.38, 1.02, 0.38, 0.17, phase, 0.0F);
        fender(0.0, 0.38, 1.02, 0.46, 0.24, OLIVE);
        for (int s = -1; s <= 1; s += 2) {
            part(0.06, 1.05, 0.06, s * 0.13, 0.72, 0.90,
                    -20, 0, 0, IRON, SILVER, false);
            part(0.36, 0.05, 0.05, s * 0.26, 1.24, 0.58,
                    0, s * -14, 0, DARK, BLACK, false);
            part(0.04, 0.24, 0.04, s * 0.42, 1.38, 0.60,
                    -10, 0, s * -12, DARK, BLACK, false);
            part(0.17, 0.11, 0.03, s * 0.48, 1.50, 0.58,
                    -6, s * -14, 0, IRON, SILVER, false);
        }
        // Front fairing + windscreen + headlight.
        part(0.44, 0.52, 0.16, 0, 0.98, 0.86, -16, 0, 0,
                WHITE, OLIVE, false);
        part(0.38, 0.40, 0.05, 0, 1.34, 0.78, -28, 0, 0,
                WHITE, new int[]{140, 200, 205}, false);
        part(0.30, 0.14, 0.06, 0, 1.02, 0.96, -16, 0, 0,
                WHITE, LAMP, true);
        pose.popPose();
    }

    // ------------------------------------------------ horse

    private void renderHorse(VehicleEntity e, double time,
                             float speed, float phase) {
        float mps = Math.abs(speed);
        float gallop = Math.min(1.0F, mps / 14.0F);
        double bob = Math.sin(phase * 2.0) * 0.07 * gallop
                + Math.sin(time * 0.08) * 0.012;
        pose.translate(0.0, bob, 0.0);
        pose.mulPose(Axis.XP.rotationDegrees(
                (float) (Math.sin(phase * 2.0 + 0.6) * 3.2
                        * gallop)));
        boolean overheat = e.flag(VehicleEntity.FLAG_OVERHEAT);
        int[] glow = overheat ? RED_GLOW : TEAL_GLOW;

        // Legs: two segments, gallop cycle (front pair and
        // rear pair half a cycle apart, slight left/right lag).
        leg(-0.30, 0.72, phase, gallop);
        leg(0.30, 0.72, phase + 0.35F, gallop);
        leg(-0.30, -0.78, phase + (float) Math.PI, gallop);
        leg(0.30, -0.78, phase + (float) Math.PI + 0.35F,
                gallop);

        // Body: armoured barrel with plate seams + glow core.
        part(0.78, 0.82, 1.95, 0, 1.42, -0.05, 0, 0, 0,
                WHITE, OLIVE, false);
        part(0.84, 0.60, 0.70, 0, 1.48, 0.62, 0, 0, 0,
                WHITE, OLIVE_DARK, false); // chest
        part(0.84, 0.66, 0.62, 0, 1.46, -0.78, 0, 0, 0,
                WHITE, OLIVE_DARK, false); // hindquarters
        for (int i = 0; i < 4; i++) {
            part(0.82, 0.86, 0.07, 0, 1.42, 0.42 - i * 0.42,
                    0, 0, 0, DARK, BLACK, false);
        }
        for (int s = -1; s <= 1; s += 2) {
            part(0.04, 0.07, 1.70, s * 0.42, 1.30, -0.05,
                    0, 0, 0, WHITE, glow, true);
            part(0.04, 0.30, 0.50, s * 0.43, 1.62, 0.55,
                    0, 0, s * 6, WHITE, SAND, false);
        }
        disc(0.0, 1.42, 1.00, 0.20, 0.08, IRON, STEEL, false);
        disc(0.0, 1.42, 1.05, 0.13, 0.04, WHITE, glow, true);
        // Saddle + stirrups + rear pack.
        part(0.62, 0.14, 0.78, 0, 1.90, 0.02, 0, 0, 0,
                WHITE, new int[]{96, 64, 40}, false);
        part(0.50, 0.20, 0.16, 0, 2.00, -0.34, 12, 0, 0,
                WHITE, new int[]{96, 64, 40}, false);
        for (int s = -1; s <= 1; s += 2) {
            part(0.05, 0.42, 0.05, s * 0.44, 1.62, 0.05,
                    0, 0, s * 4, DARK, BLACK, false);
            part(0.16, 0.04, 0.30, s * 0.46, 1.40, 0.05,
                    0, 0, 0, IRON, STEEL, false);
            part(0.18, 0.34, 0.52, s * 0.48, 1.72, -0.72,
                    0, 0, 0, WHITE, SAND, false);
        }

        // Neck + head, swaying with the gallop.
        pose.pushPose();
        pose.translate(0.0, 1.72, 0.82);
        pose.mulPose(Axis.XP.rotationDegrees(
                (float) (Math.sin(phase * 2.0 + 1.2) * 5.0
                        * gallop) + 38.0F));
        part(0.46, 0.95, 0.55, 0, 0.34, 0.05, 0, 0, 0,
                WHITE, OLIVE, false);
        for (int i = 0; i < 4; i++) {
            // Mane plates down the back of the neck.
            part(0.10, 0.30, 0.22, 0, 0.62 - i * 0.22,
                    -0.30 - i * 0.02, -18, 0, 0,
                    DARK, BLACK, false);
        }
        part(0.04, 0.70, 0.04, -0.25, 0.34, 0.10, 0, 0, 0,
                WHITE, glow, true);
        part(0.04, 0.70, 0.04, 0.25, 0.34, 0.10, 0, 0, 0,
                WHITE, glow, true);
        // Head: skull, muzzle, ears, glowing eyes, bit rings.
        pose.translate(0.0, 0.88, 0.16);
        pose.mulPose(Axis.XP.rotationDegrees(-42.0F));
        part(0.42, 0.48, 0.62, 0, 0.02, 0.10, 0, 0, 0,
                WHITE, OLIVE, false);
        part(0.30, 0.32, 0.52, 0, -0.08, 0.58, 6, 0, 0,
                WHITE, OLIVE_DARK, false);
        part(0.24, 0.20, 0.16, 0, -0.14, 0.88, 6, 0, 0,
                DARK, BLACK, false); // nose
        for (int s = -1; s <= 1; s += 2) {
            part(0.09, 0.30, 0.09, s * 0.14, 0.40, -0.08,
                    -14, 0, s * 8, WHITE, OLIVE_DARK, false);
            part(0.05, 0.09, 0.09, s * 0.22, 0.12, 0.30,
                    0, 0, 0, WHITE, glow, true); // eye
            part(0.03, 0.16, 0.16, s * 0.20, -0.16, 0.62,
                    0, 0, 0, IRON, SILVER, false);
        }
        part(0.34, 0.08, 0.30, 0, 0.30, 0.28, 0, 0, 0,
                DARK, BLACK, false); // brow plate
        pose.popPose();

        // Tail: segmented cables swinging behind.
        for (int i = 0; i < 4; i++) {
            double sway = Math.sin(time * 0.12 + i * 0.7) * 0.06
                    * (1.0 + gallop);
            part(0.13 - i * 0.02, 0.34, 0.13,
                    sway * i, 1.66 - i * 0.30,
                    -1.14 - i * 0.10, 24 + i * 6, 0, 0,
                    DARK, BLACK, false);
        }
        part(0.08, 0.22, 0.08, Math.sin(time * 0.12 + 2.8) * 0.2,
                0.52, -1.52, 40, 0, 0, WHITE, glow, true);
    }

    private void leg(double x, double z, float phase,
                     float gallop) {
        double swing = Math.sin(phase) * 42.0 * gallop;
        double lift = Math.max(0.0, Math.cos(phase)) * 0.16
                * gallop;
        pose.pushPose();
        pose.translate(x, 1.18, z);
        pose.mulPose(Axis.XP.rotationDegrees((float) swing));
        part(0.24, 0.72, 0.30, 0, -0.32, 0, 0, 0, 0,
                WHITE, OLIVE_DARK, false);
        part(0.27, 0.20, 0.33, 0, -0.10, 0, 0, 0, 0,
                WHITE, OLIVE, false);
        pose.translate(0.0, -0.66 + lift, 0.0);
        double bend = Math.max(0.0,
                Math.sin(phase + 0.9)) * 55.0 * gallop;
        pose.mulPose(Axis.XP.rotationDegrees((float) -bend));
        part(0.16, 0.62, 0.20, 0, -0.28, 0, 0, 0, 0,
                IRON, STEEL, false);
        part(0.20, 0.14, 0.30, 0, -0.58, 0.05, 0, 0, 0,
                DARK, BLACK, false); // hoof
        pose.popPose();
    }

    // ------------------------------------------------ parts

    /** Wheel: tyre ring, hub, spokes; spins with phase. */
    private void wheel(double x, double y, double z, double radius,
                       double width, float phase, float unused) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.XP.rotationDegrees(
                (float) Math.toDegrees(phase / radius)));
        int segments = 14;
        for (int i = 0; i < segments; i++) {
            double a = Math.PI * 2.0 * i / segments;
            double cy = Math.cos(a) * radius;
            double cz = Math.sin(a) * radius;
            part(width, radius * 0.34, radius * 0.34, 0, cy, cz,
                    (float) Math.toDegrees(a), 0, 0,
                    DARK, TYRE, false);
        }
        // Hub + spokes (silver, like the reference wheels).
        part(width + 0.04, radius * 0.42, radius * 0.42, 0, 0, 0,
                0, 0, 0, IRON, SILVER, false);
        for (int i = 0; i < 3; i++) {
            part(width * 0.55, radius * 1.72, radius * 0.20,
                    0, 0, 0, i * 60.0F, 0, 0, IRON, SILVER,
                    false);
        }
        pose.popPose();
    }

    /** Curved fender arc over a wheel. */
    private void fender(double x, double y, double z,
                        double radius, double width, int[] colour) {
        for (int i = 0; i < 7; i++) {
            double a = Math.toRadians(-66 + i * 22);
            double cy = y + Math.cos(a) * radius;
            double cz = z + Math.sin(a) * radius;
            part(width, 0.07, radius * 0.42, x, cy, cz,
                    (float) Math.toDegrees(a), 0, 0,
                    colour == GOLD_C ? GOLD : WHITE, colour,
                    false);
        }
    }

    /** Flat disc facing +Z (headlight / chest core). */
    private void disc(double x, double y, double z, double radius,
                      double depth, ResourceLocation texture,
                      int[] colour, boolean glow) {
        int segments = 12;
        for (int i = 0; i < segments; i++) {
            double a1 = Math.PI * 2.0 * i / segments;
            double a2 = Math.PI * 2.0 * (i + 1) / segments;
            quad(texture, colour, glow,
                    x, y, z + depth / 2,
                    x + Math.cos(a1) * radius,
                    y + Math.sin(a1) * radius, z + depth / 2,
                    x + Math.cos(a2) * radius,
                    y + Math.sin(a2) * radius, z + depth / 2,
                    x, y, z + depth / 2, 0, 0, 1);
            quad(texture, colour, glow,
                    x + Math.cos(a1) * radius,
                    y + Math.sin(a1) * radius, z - depth / 2,
                    x, y, z - depth / 2,
                    x, y, z - depth / 2,
                    x + Math.cos(a2) * radius,
                    y + Math.sin(a2) * radius, z - depth / 2,
                    0, 0, -1);
        }
    }

    /** One box part, centred, with rotation in degrees. */
    private void part(double w, double h, double d,
                      double x, double y, double z,
                      float rotX, float rotY, float rotZ,
                      ResourceLocation texture, int[] colour,
                      boolean glow) {
        pose.pushPose();
        pose.translate(x, y, z);
        if (rotY != 0.0F) {
            pose.mulPose(Axis.YP.rotationDegrees(rotY));
        }
        if (rotX != 0.0F) {
            pose.mulPose(Axis.XP.rotationDegrees(rotX));
        }
        if (rotZ != 0.0F) {
            pose.mulPose(Axis.ZP.rotationDegrees(rotZ));
        }
        double x1 = -w / 2, x2 = w / 2;
        double y1 = -h / 2, y2 = h / 2;
        double z1 = -d / 2, z2 = d / 2;
        quad(texture, colour, glow, x1, y1, z2, x2, y1, z2,
                x2, y2, z2, x1, y2, z2, 0, 0, 1);
        quad(texture, colour, glow, x2, y1, z1, x1, y1, z1,
                x1, y2, z1, x2, y2, z1, 0, 0, -1);
        quad(texture, colour, glow, x2, y1, z2, x2, y1, z1,
                x2, y2, z1, x2, y2, z2, 1, 0, 0);
        quad(texture, colour, glow, x1, y1, z1, x1, y1, z2,
                x1, y2, z2, x1, y2, z1, -1, 0, 0);
        quad(texture, colour, glow, x1, y2, z2, x2, y2, z2,
                x2, y2, z1, x1, y2, z1, 0, 1, 0);
        quad(texture, colour, glow, x1, y1, z1, x2, y1, z1,
                x2, y1, z2, x1, y1, z2, 0, -1, 0);
        pose.popPose();
    }

    private void quad(ResourceLocation texture, int[] colour,
                      boolean glow,
                      double ax, double ay, double az,
                      double bx, double by, double bz,
                      double cx, double cy, double cz,
                      double dx, double dy, double dz,
                      float nx, float ny, float nz) {
        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityCutout(texture));
        PoseStack.Pose last = pose.last();
        // Cheap directional shading so flat colours read as 3D.
        double shade = ny > 0.5 ? 1.0 : ny < -0.5 ? 0.55
                : Math.abs(nx) > 0.5 ? 0.80 : 0.92;
        int r = (int) (colour[0] * shade);
        int g = (int) (colour[1] * shade);
        int b = (int) (colour[2] * shade);
        int packed = glow ? 0xF000F0 : light;
        vertex(vc, last, packed, r, g, b, ax, ay, az, 0, 1,
                nx, ny, nz);
        vertex(vc, last, packed, r, g, b, bx, by, bz, 1, 1,
                nx, ny, nz);
        vertex(vc, last, packed, r, g, b, cx, cy, cz, 1, 0,
                nx, ny, nz);
        vertex(vc, last, packed, r, g, b, dx, dy, dz, 0, 0,
                nx, ny, nz);
    }

    private void vertex(VertexConsumer vc, PoseStack.Pose last,
                        int packed, int r, int g, int b,
                        double x, double y, double z,
                        float u, float v,
                        float nx, float ny, float nz) {
        Matrix4f matrix = last.pose();
        Matrix3f normal = last.normal();
        vc.vertex(matrix, (float) x, (float) y, (float) z)
                .color(r, g, b, 255)
                .uv(u, v)
                .overlayCoords(overlay)
                .uv2(packed)
                .normal(normal, nx, ny, nz)
                .endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(
            VehicleEntity entity) {
        return WHITE;
    }
}
