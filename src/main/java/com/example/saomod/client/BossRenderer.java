package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.client.rig.Rig;
import com.example.saomod.entity.BossEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * fix20: bosses are drawn as the user's images themselves, cut into parts
 * (see tools/gen_fix20.py + BossSpriteData). Cylindrical billboard: the
 * sprite plane always faces the camera horizontally, so from the front it
 * looks exactly like the supplied image; parts rotate around their pivots
 * for wing flaps, arm swings, tentacle waves, walk bounce and attacks.
 * No dependency MOD needed. Illfang switches to the katana form below
 * half health (both forms were in the supplied image).
 *
 * fix44: KAGACHI and SKULL_REAPER instead use the Bloom9 joint-rig 3D
 * models (assets/saomod/rig/*.rig, runtime in client/rig/Rig). The other
 * eight bosses keep the sprite billboard above. If a .rig resource is
 * missing (jar built before the rig ZIP upload) the sprite is used as a
 * fallback instead of crashing.
 */
public class BossRenderer extends EntityRenderer<BossEntity> {

    // anim codes, must match tools/gen_fix20.py
    private static final int FLAP_L = 1, FLAP_R = 2, SWING_L = 3, SWING_R = 4,
            WAVE = 5, LEG_L = 6, LEG_R = 7, TAIL = 8, SLAM_L = 9, SLAM_R = 10,
            HEAD = 11, SWAY = 12, PULSE = 13;

    /** fix44: bosses drawn with the Bloom9 rig models instead of sprites. */
    private static boolean usesRig(BossEntity.Kind kind) {
        return kind == BossEntity.Kind.KAGACHI || kind == BossEntity.Kind.SKULL_REAPER;
    }

    /**
     * Vertex colours carry the model colours; texture is plain white.
     * fix46: was minecraft white_concrete, whose mottled noise was stretched
     * over every quad (full 0..1 UVs) and muddied all colours in game.
     */
    private static final ResourceLocation RIG_TEXTURE =
            new ResourceLocation(SaoMod.MOD_ID, "textures/entity/rig_white.png");

    private final BossEntity.Kind kind;
    /** Lazily loaded rig model; null until loaded or if loading failed. */
    private Rig rig;
    private boolean rigLoadFailed;

    public BossRenderer(EntityRendererProvider.Context context, BossEntity.Kind kind) {
        super(context);
        this.kind = kind;
        this.shadowRadius = switch (kind) {
            case ABYSSAL_HORROR -> 3.0F;
            case INCARNATE, SWORD_GOLEM -> 2.4F;
            case XRPHAN -> 2.2F;
            case SKULL_REAPER -> 2.6F;
            case KAGACHI -> 2.0F;
            case FATAL_SCYTHE, GLEAM_EYES -> 1.6F;
            case ILLFANG, NICHOLAS -> 1.1F;
        };
    }

    @Override
    public ResourceLocation getTextureLocation(BossEntity entity) {
        return new ResourceLocation(SaoMod.MOD_ID,
                "textures/entity/boss_sprite/" + BossEntity.bossId(entity.kind()) + ".png");
    }

    @Override
    public void render(BossEntity entity, float entityYaw, float partialTick,
                       PoseStack pose, MultiBufferSource buffers, int packedLight) {
        if (usesRig(kind) && drawRig(entity, entityYaw, partialTick, pose, buffers, packedLight)) {
            super.render(entity, entityYaw, partialTick, pose, buffers, packedLight);
            return;
        }
        BossSpriteData.Sprite sprite = BossSpriteData.SPRITES.get(kind);
        if (sprite != null) {
            drawSprite(entity, sprite, partialTick, pose, buffers, packedLight);
        }
        super.render(entity, entityYaw, partialTick, pose, buffers, packedLight);
    }

    /**
     * fix44: Bloom9 rig rendering for KAGACHI / SKULL_REAPER. Returns false
     * (so the sprite fallback runs) when the .rig resource is unavailable.
     */
    private boolean drawRig(BossEntity entity, float entityYaw, float partialTick,
                            PoseStack pose, MultiBufferSource buffers, int packedLight) {
        if (rig == null) {
            if (rigLoadFailed) {
                return false;
            }
            String file = kind == BossEntity.Kind.KAGACHI ? "kagachi" : "skull_reaper";
            try (java.io.InputStream in = BossRenderer.class.getResourceAsStream(
                    "/assets/saomod/rig/" + file + ".rig")) {
                if (in == null) {
                    rigLoadFailed = true;
                    return false;
                }
                rig = new Rig(in);
            } catch (Exception e) {
                rigLoadFailed = true;
                return false;
            }
        }
        float time = entity.tickCount + partialTick;
        float walkPos = entity.walkAnimation.position(partialTick);
        float walkSpeed = Math.min(1.0F, entity.walkAnimation.speed(partialTick) * 3.0F);
        float attack = attackCurve(entity, partialTick);
        rig.pose(time, walkPos, walkSpeed, attack);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-entityYaw));
        // fix46: idle breathing sway, walk bob and an attack lunge lean so
        // the rig bosses do not stand like statues between joint motions.
        pose.translate(0.0F,
                Math.abs(Mth.sin(walkPos)) * 0.09F * walkSpeed
                        + Mth.sin(time * 0.06F) * 0.03F,
                attack * 0.35F);
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(time * 0.05F) * 1.2F));
        pose.mulPose(Axis.XP.rotationDegrees(attack * 7.0F));
        if (entity.deathTime > 0) {
            pose.mulPose(Axis.XP.rotationDegrees(
                    -85.0F * Math.min(1.0F, (entity.deathTime + partialTick) / 19.0F)));
        }
        // fix46: slightly larger so they read as bosses next to the player.
        float s = rig.scale * 1.12F;
        pose.scale(s, s, s);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(RIG_TEXTURE));
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
        boolean hurt = entity.hurtTime > 0 || entity.deathTime > 0;
        Matrix4f matrix = new Matrix4f();
        Matrix3f normalMatrix = new Matrix3f();
        for (Rig.Joint joint : rig.joints) {
            matrix.set(pose.last().pose()).mul(joint.mat);
            normalMatrix.set(pose.last().normal()).mul(new Matrix3f(joint.mat));
            float[] points = joint.points;
            for (int i = 0; i < joint.ink.length; i++) {
                int colour = joint.ink[i];
                int q = i * 15;
                boolean emissive = (colour >>> 24) == 1;
                int light = emissive ? 15728880 : packedLight;
                // fix46: contrast/saturation boost so armour reds, gold and
                // bone read at distance instead of washing out.
                float r = boost((colour >> 16) & 255);
                float g = boost((colour >> 8) & 255);
                float b = boost(colour & 255);
                float mean = (r + g + b) / 3.0F;
                r = clamp255(mean + (r - mean) * 1.25F);
                g = clamp255(mean + (g - mean) * 1.25F);
                b = clamp255(mean + (b - mean) * 1.25F);
                if (emissive) {
                    // Glowing eyes: push red, pull green/blue down.
                    r = clamp255(r * 1.15F + 30.0F);
                    g *= 0.75F;
                    b *= 0.75F;
                } else {
                    // fix46: directional shading from the quad normal gives
                    // the flat vertex colours depth (top lit, sides dark).
                    float dot = Math.max(0.0F,
                            points[q] * -0.35F + points[q + 1] * 0.82F
                                    + points[q + 2] * 0.45F);
                    float f = 0.52F + 0.58F * dot;
                    r *= f;
                    g *= f;
                    b *= f;
                }
                if (hurt) {
                    g = g * 110 / 255;
                    b = b * 110 / 255;
                }
                int ri = (int) clamp255(r), gi = (int) clamp255(g), bi = (int) clamp255(b);
                for (int j = 0; j < 4; j++) {
                    int base = q + 3 + j * 3;
                    vc.vertex(matrix, points[base], points[base + 1], points[base + 2])
                            .color(ri, gi, bi, 255)
                            .uv(j == 0 || j == 3 ? 0 : 1, j < 2 ? 0 : 1)
                            .overlayCoords(overlay)
                            .uv2(light)
                            .normal(normalMatrix, points[q], points[q + 1], points[q + 2])
                            .endVertex();
                }
            }
        }
        pose.popPose();
        return true;
    }

    /** fix46: mild contrast curve for rig vertex colours. */
    private static float boost(int v) {
        return clamp255((v - 128) * 1.18F + 128.0F);
    }

    private static float clamp255(float v) {
        return Math.max(0.0F, Math.min(255.0F, v));
    }

    private void drawSprite(BossEntity entity, BossSpriteData.Sprite sprite,
                            float partialTick, PoseStack pose,
                            MultiBufferSource buffers, int packedLight) {
        int variantIndex = 0;
        if (kind == BossEntity.Kind.ILLFANG && sprite.variants().length > 1
                && entity.getHealth() < entity.getMaxHealth() * 0.5F) {
            variantIndex = 1; // katana form
        }
        BossSpriteData.Variant variant = sprite.variants()[variantIndex];
        float height = sprite.height();
        float width = height * variant.aspect();
        float time = entity.tickCount + partialTick;
        float walkPos = entity.walkAnimation.position(partialTick);
        float walkSpeed = Mth.clamp(entity.walkAnimation.speed(partialTick) * 3.0F, 0.0F, 1.0F);
        float attack = attackCurve(entity, partialTick);

        pose.pushPose();
        // Cylindrical billboard: face the camera around the Y axis.
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double dx = cam.x - entity.getX();
        double dz = cam.z - entity.getZ();
        float billboardYaw = (float) Math.toDegrees(Math.atan2(dx, dz));
        pose.mulPose(Axis.YP.rotationDegrees(billboardYaw));

        // Whole-body motion.
        float bob = sprite.fly()
                ? 0.30F + Mth.sin(time * 0.08F) * 0.22F
                : Math.abs(Mth.sin(walkPos)) * 0.14F * walkSpeed;
        pose.translate(0.0F, bob, 0.0F);
        float tilt = Mth.sin(walkPos) * 2.2F * walkSpeed
                + (sprite.fly() ? Mth.sin(time * 0.05F) * 1.5F : 0.0F);
        pose.mulPose(Axis.ZP.rotationDegrees(tilt));
        float breathe = 1.0F + Mth.sin(time * 0.07F) * 0.012F + attack * 0.05F;
        pose.scale(breathe, breathe, 1.0F);
        // Death: topple backwards and sink.
        if (entity.deathTime > 0) {
            float d = Math.min(1.0F, (entity.deathTime + partialTick) / 18.0F);
            pose.mulPose(Axis.XP.rotationDegrees(-88.0F * d * d));
            pose.translate(0.0F, -0.4F * d, 0.0F);
        }

        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityTranslucent(getTextureLocation(entity)));
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
        boolean hurt = entity.hurtTime > 0 || entity.deathTime > 0;
        int r = 255, g = hurt ? 110 : 255, b = hurt ? 110 : 255;

        for (BossSpriteData.Part part : variant.parts()) {
            float angle = partAngle(part, time, walkPos, walkSpeed, attack);
            float scale = part.anim() == PULSE
                    ? 1.0F + Mth.sin(time * 0.16F) * 0.035F : 1.0F;
            float pivotX = (part.px() - 0.5F) * width;
            float pivotY = part.py() * height;
            pose.pushPose();
            pose.translate(pivotX, pivotY, part.z() * 0.02F);
            if (angle != 0.0F) {
                pose.mulPose(Axis.ZP.rotationDegrees(angle));
            }
            if (scale != 1.0F) {
                pose.scale(scale, scale, 1.0F);
            }
            pose.translate(-pivotX, -pivotY, 0.0F);
            quad(vc, pose, part, width, height, r, g, b, overlay, packedLight);
            pose.popPose();
        }
        pose.popPose();
    }

    /** 0..1..0 curve over the synced attack-pose window. */
    private float attackCurve(BossEntity entity, float partialTick) {
        int ticks = entity.getAttackTicks();
        if (ticks <= 0) {
            return 0.0F;
        }
        float progress = 1.0F - (ticks - partialTick) / BossEntity.ATTACK_TICKS;
        return Mth.sin(Mth.clamp(progress, 0.0F, 1.0F) * (float) Math.PI);
    }

    private float partAngle(BossSpriteData.Part part, float time, float walkPos,
                            float walkSpeed, float attack) {
        float amp = part.amp();
        float phase = part.phase();
        return switch (part.anim()) {
            case FLAP_L -> -amp * Mth.sin(time * 0.32F) - attack * 18.0F;
            case FLAP_R -> amp * Mth.sin(time * 0.32F) + attack * 18.0F;
            case SWING_L -> Mth.sin(walkPos) * amp * walkSpeed
                    + Mth.sin(time * 0.06F + phase) * amp * 0.25F - attack * amp * 4.5F;
            case SWING_R -> -Mth.sin(walkPos) * amp * walkSpeed
                    + Mth.sin(time * 0.06F + phase) * amp * 0.25F + attack * amp * 4.5F;
            case WAVE -> amp * Mth.sin(time * 0.14F + phase) + attack * amp * 1.5F;
            case LEG_L -> Mth.sin(walkPos) * amp * walkSpeed;
            case LEG_R -> -Mth.sin(walkPos) * amp * walkSpeed;
            case TAIL -> amp * Mth.sin(time * 0.11F + phase);
            // Nicholas: both mitten arms raise outward, then slam back down.
            case SLAM_L -> Mth.sin(time * 0.06F) * amp * 0.4F - attack * 55.0F;
            case SLAM_R -> -Mth.sin(time * 0.06F) * amp * 0.4F + attack * 55.0F;
            case HEAD -> amp * Mth.sin(time * 0.07F + phase) - attack * amp * 1.5F;
            case SWAY -> amp * Mth.sin(time * 0.09F + phase)
                    + Mth.sin(walkPos) * amp * 0.6F * walkSpeed;
            default -> 0.0F;
        };
    }

    private void quad(VertexConsumer vc, PoseStack pose, BossSpriteData.Part part,
                      float width, float height, int r, int g, int b,
                      int overlay, int packedLight) {
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        float x0 = (part.x0() - 0.5F) * width;
        float x1 = (part.x1() - 0.5F) * width;
        float y0 = part.y0() * height;
        float y1 = part.y1() * height;
        vertex(vc, matrix, normal, x0, y0, part.u0(), part.v1(), r, g, b, overlay, packedLight);
        vertex(vc, matrix, normal, x1, y0, part.u1(), part.v1(), r, g, b, overlay, packedLight);
        vertex(vc, matrix, normal, x1, y1, part.u1(), part.v0(), r, g, b, overlay, packedLight);
        vertex(vc, matrix, normal, x0, y1, part.u0(), part.v0(), r, g, b, overlay, packedLight);
    }

    private void vertex(VertexConsumer vc, Matrix4f matrix, Matrix3f normal,
                        float x, float y, float u, float v, int r, int g, int b,
                        int overlay, int packedLight) {
        vc.vertex(matrix, x, y, 0.0F)
                .color(r, g, b, 255)
                .uv(u, v)
                .overlayCoords(overlay)
                .uv2(packedLight)
                .normal(normal, 0.0F, 0.0F, 1.0F)
                .endVertex();
    }
}
