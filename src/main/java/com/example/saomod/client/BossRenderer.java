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
 * No dependency MOD needed. (fix526: Illfang moved to the
 * dedicated Illfang-01 GeckoLib rigs in IllfangRenderer.)
 *
 * fix47: Bloom10 all-boss rigs + fix46 shading/plain-white texture/
 * emissive eyes/idle-attack motion/larger scale. Sprite fallback if a
 * .rig resource is missing.
 *
 * fix49: every boss except Kagachi (the approved reference, kept as-is)
 * uses a rebuilt high-density rig (tools/gen_fix49.py: baked x1.35-1.50
 * scale, proportion warp, subdivided armoured facets, back spikes) plus
 * darker value curve, rim light, pure emissive eyes, a forward lean and
 * a pulsing ground aura ring. Kagachi keeps the fix46/47 look exactly.
 *
 * fix50-52: character faces baked into the rigs (tools/gen_fix50_52.py;
 * extruded eye/brow/fang plates on the head joint), Sword Golem purple
 * fix55: rig texture is vanilla snow sampled at one texel (no
 * missing-texture checker), Fatal eyes back to black round socket +
 * red centre, Fatal values lifted. fix50-52: diamond eyes, Fatal v3 (x1.22, hood, robe,
 * skull plate, red dot-glow eyes with no black pupil, jagged chipped
 * teeth) with the current scythe shape/grip kept. Kagachi and Abyssal
 * Horror rigs untouched.
 */
public class BossRenderer extends EntityRenderer<BossEntity> {

    // anim codes, must match tools/gen_fix20.py
    private static final int FLAP_L = 1, FLAP_R = 2, SWING_L = 3, SWING_R = 4,
            WAVE = 5, LEG_L = 6, LEG_R = 7, TAIL = 8, SLAM_L = 9, SLAM_R = 10,
            HEAD = 11, SWAY = 12, PULSE = 13;

    /**
     * fix55: vertex colours carry the model colours; the texture only
     * needs one near-white texel. Use a vanilla texture (sampled at a
     * fixed UV) so a missing mod PNG can never turn bosses into the
     * magenta/black missing-texture checker again -- rig_white.png was
     * not in the repository, which is exactly what happened.
     */
    private static final ResourceLocation RIG_TEXTURE =
            new ResourceLocation("minecraft", "textures/block/snow.png");

    /** fix49 aura ring colour per boss; Kagachi is the untouched reference. */
    private static int auraColour(BossEntity.Kind kind) {
        return switch (kind) {
            case XRPHAN -> 0x4682C8;
            case ILLFANG -> 0xC83C1E;
            case FATAL_SCYTHE -> 0x823CC8;
            case SKULL_REAPER -> 0xC82828;
            case GLEAM_EYES -> 0x2878E6;
            case ABYSSAL_HORROR -> 0x9632C8;
            case NICHOLAS -> 0xBE2832;
            case SWORD_GOLEM -> 0xE6AA28;
            case KAGACHI -> 0;
            case GOSILSA -> 0xB43C1E; // fix528: unused (GosilsaRenderer)
            case HRIMGAR -> 0x96F0FF; // fix529: unused (HrimgarRenderer)
            case DORZEL -> 0x8A2BE2; // fix535: unused (DorzelRenderer)
            // fix538: unused (TaurusBossRenderer /
            // SbcTrommelZweiRenderer).
            case ASTERIOS, NATO, BARAN, SBC_TROMMEL_ZWEI, NERIUS, WYTHEGE, FUSCUS, IRRATIONAL_CUBE, AGIELA -> 0;
        };
    }

    private final BossEntity.Kind kind;
    private final boolean enhanced;
    private final int aura;
    /** Lazily loaded rig model; null until loaded or if loading failed. */
    private Rig rig;
    private boolean rigLoadFailed;

    public BossRenderer(EntityRendererProvider.Context context, BossEntity.Kind kind) {
        super(context);
        this.kind = kind;
        this.enhanced = kind != BossEntity.Kind.KAGACHI;
        this.aura = auraColour(kind);
        // fix49: shadows follow the rebuilt (larger) bodies; Kagachi same.
        this.shadowRadius = switch (kind) {
            case ABYSSAL_HORROR -> 4.2F;
            case SWORD_GOLEM -> 3.4F;
            case XRPHAN -> 3.2F;
            case SKULL_REAPER -> 3.6F;
            case KAGACHI -> 2.0F;
            case FATAL_SCYTHE -> 3.0F;
            case GLEAM_EYES -> 2.4F;
            case ILLFANG, NICHOLAS -> 1.7F;
            case GOSILSA -> 2.0F; // fix528: unused (GosilsaRenderer)
            case HRIMGAR -> 2.0F; // fix529: unused (HrimgarRenderer)
            case DORZEL -> 5.0F; // fix535: unused (DorzelRenderer)
            case ASTERIOS, NATO, BARAN, SBC_TROMMEL_ZWEI, NERIUS, WYTHEGE, FUSCUS, IRRATIONAL_CUBE, AGIELA -> 2.0F;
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
        if (drawRig(entity, entityYaw, partialTick, pose, buffers, packedLight)) {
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
     * Returns false (so the sprite fallback runs) when the .rig
     * resource is unavailable.
     */
    private boolean drawRig(BossEntity entity, float entityYaw, float partialTick,
                            PoseStack pose, MultiBufferSource buffers, int packedLight) {
        Rig rig = this.rig;
        if (rig == null) {
            if (rigLoadFailed) {
                return false;
            }
            String file = kind.name().toLowerCase(java.util.Locale.ROOT);
            try (java.io.InputStream in = BossRenderer.class.getResourceAsStream(
                    "/assets/saomod/rig/" + file + ".rig")) {
                if (in == null) {
                    rigLoadFailed = true;
                    return false;
                }
                rig = new Rig(in);
                this.rig = rig;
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
        if (enhanced && entity.deathTime == 0) {
            drawAuraRing(entity, time, pose, buffers);
        }
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-entityYaw));
        // fix46: idle breathing sway, walk bob and an attack lunge lean.
        pose.translate(0.0F,
                Math.abs(Mth.sin(walkPos)) * 0.09F * walkSpeed
                        + Mth.sin(time * 0.06F) * 0.03F,
                attack * 0.35F);
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(time * 0.05F) * 1.2F));
        // fix49: constant threatening forward lean on rebuilt bosses.
        pose.mulPose(Axis.XP.rotationDegrees(attack * 7.0F + (enhanced ? 3.0F : 0.0F)));
        if (entity.deathTime > 0) {
            pose.mulPose(Axis.XP.rotationDegrees(
                    -85.0F * Math.min(1.0F, (entity.deathTime + partialTick) / 19.0F)));
        }
        float rs = rig.scale * 1.12F;
        pose.scale(rs, rs, rs);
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
                float r, g, b;
                if (enhanced) {
                    // fix49: crush shadows, stronger contrast/saturation,
                    // hard directional shading + side rim light; emissive
                    // parts (eyes, spike tips) go to a pure saturated glow.
                    r = curve((colour >> 16) & 255);
                    g = curve((colour >> 8) & 255);
                    b = curve(colour & 255);
                    float mean = (r + g + b) / 3.0F;
                    r = clamp255(mean + (r - mean) * 1.5F);
                    g = clamp255(mean + (g - mean) * 1.5F);
                    b = clamp255(mean + (b - mean) * 1.5F);
                    if (emissive) {
                        float mx = Math.max(1.0F, Math.max(r, Math.max(g, b)));
                        r = clamp255(r / mx * 255.0F);
                        g = clamp255(g / mx * 255.0F);
                        b = clamp255(b / mx * 255.0F);
                    } else {
                        float dot = Math.max(0.0F,
                                points[q] * -0.35F + points[q + 1] * 0.82F
                                        + points[q + 2] * 0.45F);
                        float f = 0.34F + 0.85F * dot;
                        float rim = Math.max(0.0F, Math.abs(points[q]) - 0.55F) * 0.55F;
                        r = clamp255(r * f + 90.0F * rim);
                        g = clamp255(g * f + 110.0F * rim);
                        b = clamp255(b * f + 150.0F * rim);
                    }
                } else {
                    // fix46 (Kagachi reference): contrast/saturation boost
                    // + directional shading.
                    r = boost((colour >> 16) & 255);
                    g = boost((colour >> 8) & 255);
                    b = boost(colour & 255);
                    float mean = (r + g + b) / 3.0F;
                    r = clamp255(mean + (r - mean) * 1.25F);
                    g = clamp255(mean + (g - mean) * 1.25F);
                    b = clamp255(mean + (b - mean) * 1.25F);
                    if (emissive) {
                        r = clamp255(r * 1.15F + 30.0F);
                        g *= 0.75F;
                        b *= 0.75F;
                    } else {
                        float dot = Math.max(0.0F,
                                points[q] * -0.35F + points[q + 1] * 0.82F
                                        + points[q + 2] * 0.45F);
                        float f = 0.52F + 0.58F * dot;
                        r *= f;
                        g *= f;
                        b *= f;
                    }
                }
                if (kind == BossEntity.Kind.FATAL_SCYTHE && !emissive) {
                    // fix55: Fatal read as solid black in game; lift the
                    // robe/skull values so the pale skull stays readable.
                    r = clamp255(r * 1.30F + 26.0F);
                    g = clamp255(g * 1.30F + 26.0F);
                    b = clamp255(b * 1.30F + 34.0F);
                }
                if (hurt) {
                    g = g * 110 / 255;
                    b = b * 110 / 255;
                }
                for (int j = 0; j < 4; j++) {
                    int base = q + 3 + j * 3;
                    vc.vertex(matrix, points[base], points[base + 1], points[base + 2])
                            .color((int) clamp255(r), (int) clamp255(g), (int) clamp255(b), 255)
                            .uv(0.5F, 0.5F)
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

    private static float boost(int v) {
        return clamp255((v - 128) * 1.18F + 128.0F);
    }

    /** fix49 dark value curve: shadows crushed, highlights kept. */
    private static float curve(int v) {
        float curved = 255.0F * (float) Math.pow(v / 255.0F, 1.45);
        return clamp255((curved - 110.0F) * 1.30F + 110.0F);
    }

    /** fix49: pulsing translucent aura ring on the ground under the boss. */
    private void drawAuraRing(BossEntity entity, float time, PoseStack pose,
                              MultiBufferSource buffers) {
        float pulse = 1.0F + Mth.sin(time * 0.12F) * 0.05F;
        float outer = shadowRadius * 0.95F * pulse;
        float inner = outer * 0.80F;
        int r = (aura >> 16) & 255, g = (aura >> 8) & 255, b = aura & 255;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(RIG_TEXTURE));
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        int segments = 40;
        for (int i = 0; i < segments; i++) {
            double a0 = i * Math.PI * 2.0 / segments;
            double a1 = (i + 1) * Math.PI * 2.0 / segments;
            float[][] ring = {
                    {(float) (Math.cos(a0) * inner), (float) (Math.sin(a0) * inner)},
                    {(float) (Math.cos(a1) * inner), (float) (Math.sin(a1) * inner)},
                    {(float) (Math.cos(a1) * outer), (float) (Math.sin(a1) * outer)},
                    {(float) (Math.cos(a0) * outer), (float) (Math.sin(a0) * outer)},
            };
            for (float[] p : ring) {
                vc.vertex(matrix, p[0], 0.04F, p[1])
                        .color(r, g, b, 110)
                        .uv(0.5F, 0.5F)
                        .overlayCoords(0, 10)
                        .uv2(15728880)
                        .normal(normal, 0.0F, 1.0F, 0.0F)
                        .endVertex();
            }
        }
    }

    private static float clamp255(float v) {
        return Math.max(0.0F, Math.min(255.0F, v));
    }

    private void drawSprite(BossEntity entity, BossSpriteData.Sprite sprite,
                            float partialTick, PoseStack pose,
                            MultiBufferSource buffers, int packedLight) {
        int variantIndex = 0;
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
                .color((int) clamp255(r), (int) clamp255(g), (int) clamp255(b), 255)
                .uv(u, v)
                .overlayCoords(overlay)
                .uv2(packedLight)
                .normal(normal, 0.0F, 0.0F, 1.0F)
                .endVertex();
    }
}
