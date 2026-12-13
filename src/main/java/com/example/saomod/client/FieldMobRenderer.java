package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.client.rig.Rig;
import com.example.saomod.entity.FieldMobEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * fix228: draws the floor-1 field mobs (FieldMobs.zip rigs) with the
 * same vertex-colour rig pipeline as the bosses (BossRenderer), minus
 * the aura ring / heavy value curve. Rig scale is 1/16 (pixel units),
 * so the models render at their authored size: kobold ~2.0 blocks,
 * dire wolf ~1.45 high / 2.5 long, aqua slime ~0.92 high.
 *
 * If the .rig resource is missing (texture ZIP not uploaded yet) a
 * plain tinted box of the hitbox size is drawn instead, so the mob
 * is still visible and fightable; it is not a missing-texture checker.
 */
public class FieldMobRenderer extends EntityRenderer<FieldMobEntity> {

    /** Vertex colours carry the model colours; sample one white texel
     *  of a vanilla texture (same trick as BossRenderer fix55). */
    private static final ResourceLocation RIG_TEXTURE =
            new ResourceLocation("minecraft", "textures/block/snow.png");

    private final FieldMobEntity.Kind kind;
    private Rig rig;
    private boolean rigLoadFailed;

    public FieldMobRenderer(EntityRendererProvider.Context context,
                            FieldMobEntity.Kind kind) {
        super(context);
        this.kind = kind;
        this.shadowRadius = switch (kind) {
            case KOBOLD_WARRIOR -> 0.55F;
            case DIRE_WOLF, NIGHT_WOLF, FROST_WOLF -> 0.65F;
            case RED_FANG_RUGUL -> 0.85F;
            case RIVER_OTTER -> 0.5F;
            case AQUA_SLIME -> 0.55F;
        };
    }

    @Override
    public ResourceLocation getTextureLocation(FieldMobEntity entity) {
        return new ResourceLocation(SaoMod.MOD_ID,
                "textures/entity/" + kind.id() + ".png");
    }

    @Override
    public void render(FieldMobEntity entity, float entityYaw,
                       float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight) {
        Rig rig = loadRig();
        float time = entity.tickCount + partialTick;
        float walkPos = entity.walkAnimation.position(partialTick);
        float walkSpeed = Math.min(1.0F,
                entity.walkAnimation.speed(partialTick) * 3.0F);
        float attack = attackCurve(entity, partialTick);

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-entityYaw));
        // Walk bob; the slime squashes instead (stretch airborne,
        // squash on landing / idle breathing).
        float squashY = 1.0F;
        float squashXZ = 1.0F;
        if (kind == FieldMobEntity.Kind.AQUA_SLIME) {
            double vy = entity.getDeltaMovement().y;
            if (!entity.onGround()) {
                squashY = 1.0F + Mth.clamp((float) vy, -0.4F, 0.5F) * 0.45F;
            } else {
                squashY = 1.0F + Mth.sin(time * 0.25F) * 0.06F;
            }
            squashXZ = 1.0F / (float) Math.sqrt(Math.max(0.5F, squashY));
        } else {
            pose.translate(0.0F,
                    Math.abs(Mth.sin(walkPos)) * 0.05F * walkSpeed
                            + Mth.sin(time * 0.06F) * 0.015F,
                    attack * 0.18F);
            pose.mulPose(Axis.XP.rotationDegrees(attack * 8.0F));
        }
        if (entity.deathTime > 0) {
            pose.mulPose(Axis.XP.rotationDegrees(
                    -85.0F * Math.min(1.0F,
                            (entity.deathTime + partialTick) / 19.0F)));
        }
        if (rig != null) {
            rig.pose(time, walkPos, walkSpeed, attack);
            pose.scale(rig.scale * squashXZ, rig.scale * squashY,
                    rig.scale * squashXZ);
            drawRig(entity, rig, pose, buffers, packedLight);
        } else {
            pose.scale(squashXZ, squashY, squashXZ);
            drawPlaceholderBox(entity, pose, buffers, packedLight);
        }
        pose.popPose();
        super.render(entity, entityYaw, partialTick, pose, buffers,
                packedLight);
    }

    private Rig loadRig() {
        if (rig == null && !rigLoadFailed) {
            try (java.io.InputStream in = FieldMobRenderer.class
                    .getResourceAsStream(
                            "/assets/saomod/rig/" + kind.id() + ".rig")) {
                if (in == null) {
                    rigLoadFailed = true;
                } else {
                    rig = new Rig(in);
                }
            } catch (Exception e) {
                rigLoadFailed = true;
            }
        }
        return rig;
    }

    private void drawRig(FieldMobEntity entity, Rig rig, PoseStack pose,
                         MultiBufferSource buffers, int packedLight) {
        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityCutoutNoCull(RIG_TEXTURE));
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
        boolean hurt = entity.hurtTime > 0 || entity.deathTime > 0;
        Matrix4f matrix = new Matrix4f();
        Matrix3f normalMatrix = new Matrix3f();
        for (Rig.Joint joint : rig.joints) {
            matrix.set(pose.last().pose()).mul(joint.mat);
            normalMatrix.set(pose.last().normal())
                    .mul(new Matrix3f(joint.mat));
            float[] points = joint.points;
            for (int i = 0; i < joint.ink.length; i++) {
                int colour = joint.ink[i];
                int q = i * 15;
                boolean emissive = (colour >>> 24) == 1;
                int light = emissive ? 15728880 : packedLight;
                float r = (colour >> 16) & 255;
                float g = (colour >> 8) & 255;
                float b = colour & 255;
                if (!emissive) {
                    // Mild directional shading (Kagachi-style boost).
                    float dot = Math.max(0.0F,
                            points[q] * -0.35F + points[q + 1] * 0.82F
                                    + points[q + 2] * 0.45F);
                    float f = 0.55F + 0.55F * dot;
                    r *= f;
                    g *= f;
                    b *= f;
                }
                if (hurt) {
                    g = g * 110 / 255;
                    b = b * 110 / 255;
                }
                for (int j = 0; j < 4; j++) {
                    int base = q + 3 + j * 3;
                    vc.vertex(matrix, points[base], points[base + 1],
                                    points[base + 2])
                            .color((int) clamp255(r), (int) clamp255(g),
                                    (int) clamp255(b), 255)
                            .uv(0.5F, 0.5F)
                            .overlayCoords(overlay)
                            .uv2(light)
                            .normal(normalMatrix, points[q],
                                    points[q + 1], points[q + 2])
                            .endVertex();
                }
            }
        }
    }

    /** Tinted hitbox-sized box until the rig ZIP is uploaded. */
    private void drawPlaceholderBox(FieldMobEntity entity, PoseStack pose,
                                    MultiBufferSource buffers,
                                    int packedLight) {
        float w = entity.getBbWidth() / 2.0F;
        float h = entity.getBbHeight();
        int colour = switch (kind) {
            case KOBOLD_WARRIOR -> 0xC55526;
            case DIRE_WOLF -> 0x514F63;
            case NIGHT_WOLF -> 0x23263D;
            case FROST_WOLF -> 0xCFE8F0;
            case RED_FANG_RUGUL -> 0x6E2A26;
            case RIVER_OTTER -> 0x7A5C48;
            case AQUA_SLIME -> 0x33E5D9;
        };
        boolean hurt = entity.hurtTime > 0 || entity.deathTime > 0;
        int r = (colour >> 16) & 255;
        int g = hurt ? ((colour >> 8) & 255) * 110 / 255
                : (colour >> 8) & 255;
        int b = hurt ? (colour & 255) * 110 / 255 : colour & 255;
        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityCutoutNoCull(RIG_TEXTURE));
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        // 6 faces, each a quad (front = +Z).
        float[][][] faces = {
                {{-w, 0, w}, {w, 0, w}, {w, h, w}, {-w, h, w}},
                {{w, 0, -w}, {-w, 0, -w}, {-w, h, -w}, {w, h, -w}},
                {{w, 0, w}, {w, 0, -w}, {w, h, -w}, {w, h, w}},
                {{-w, 0, -w}, {-w, 0, w}, {-w, h, w}, {-w, h, -w}},
                {{-w, h, w}, {w, h, w}, {w, h, -w}, {-w, h, -w}},
                {{-w, 0, -w}, {w, 0, -w}, {w, 0, w}, {-w, 0, w}},
        };
        float[][] normals = {
                {0, 0, 1}, {0, 0, -1}, {1, 0, 0},
                {-1, 0, 0}, {0, 1, 0}, {0, -1, 0},
        };
        for (int f = 0; f < faces.length; f++) {
            float shade = 0.65F + 0.35F * Math.max(0.0F, normals[f][1]);
            for (float[] p : faces[f]) {
                vc.vertex(matrix, p[0], p[1], p[2])
                        .color((int) (r * shade), (int) (g * shade),
                                (int) (b * shade), 255)
                        .uv(0.5F, 0.5F)
                        .overlayCoords(overlay)
                        .uv2(packedLight)
                        .normal(normal, normals[f][0], normals[f][1],
                                normals[f][2])
                        .endVertex();
            }
        }
    }

    private float attackCurve(FieldMobEntity entity, float partialTick) {
        int ticks = entity.getAttackTicks();
        if (ticks <= 0) {
            return 0.0F;
        }
        float progress = 1.0F
                - (ticks - partialTick) / FieldMobEntity.ATTACK_TICKS;
        return Mth.sin(Mth.clamp(progress, 0.0F, 1.0F) * (float) Math.PI);
    }

    private static float clamp255(float v) {
        return Math.max(0.0F, Math.min(255.0F, v));
    }
}
