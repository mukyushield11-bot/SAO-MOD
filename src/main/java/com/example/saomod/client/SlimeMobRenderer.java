package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.entity.SlimeMobEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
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
 * fix276/fix294: draws the slime family from the user-supplied
 * 128x128 tile atlases (8px palette tiles: 1-5 body gradient
 * dark-to-light, 10 core gem, 11 white highlight, 15+
 * decoration), used exactly as supplied, no eyes or cheeks
 * added. fix294 rebuilds the silhouette to match the user's
 * reference sheet (image-223903ab): a wide stepped pyramid of
 * five tiers (dark base lip to bright top), a diamond core gem
 * on the front-right, one small white highlight square upper
 * left, and per-family top decoration -- crystal shard crowns
 * (crystal/geode/ice), a single tilted shard (aqua/poison/
 * metal), salt bits, sludge lumps, magma rock horns with
 * glowing cracks, flat cloud puffs, and a floating segmented
 * gold/white halo ring for the 《主》lords instead of a crown.
 * Squash-and-stretch hop animation. Until the texture ZIP is
 * uploaded a tinted box is drawn instead of a checker.
 */
public class SlimeMobRenderer extends EntityRenderer<SlimeMobEntity> {

    private static final ResourceLocation FALLBACK_TEXTURE =
            new ResourceLocation("minecraft", "textures/block/snow.png");

    /** One axis-aligned cube in pixel units (16 = 1 block),
     *  front = +Z, tile = atlas tile index. */
    private record Cube(float x, float y, float z,
                        float sx, float sy, float sz, int tile,
                        float rotZ, float rotY, boolean centerPivot) {
        Cube(float x, float y, float z, float sx, float sy, float sz,
             int tile) {
            this(x, y, z, sx, sy, sz, tile, 0.0F, 0.0F, false);
        }

        Cube(float x, float y, float z, float sx, float sy, float sz,
             int tile, float rotZ) {
            this(x, y, z, sx, sy, sz, tile, rotZ, 0.0F, false);
        }
    }

    private final SlimeMobEntity.Kind kind;
    private final ResourceLocation texture;
    private final List<Cube> cubes;
    private Boolean texturePresent;

    public SlimeMobRenderer(EntityRendererProvider.Context context,
                            SlimeMobEntity.Kind kind) {
        super(context);
        this.kind = kind;
        this.texture = new ResourceLocation(SaoMod.MOD_ID,
                "textures/entity/" + kind.id() + ".png");
        this.cubes = buildCubes(kind);
        this.shadowRadius = 0.55F * kind.scale();
    }

    private static List<Cube> buildCubes(SlimeMobEntity.Kind kind) {
        List<Cube> cubes = new ArrayList<>();
        String id = kind.id();
        boolean flat = kind.family() == SlimeMobEntity.Family.SLUDGE
                || kind.family() == SlimeMobEntity.Family.CLOUD;
        // Stepped pyramid body (reference sheet): five tiers,
        // dark base lip (tile 1) brightening to the top (tile 5).
        // Sludge/cloud kinds are wider and flatter.
        float[][] tiers = flat
                ? new float[][]{{18.0F, 1.5F}, {16.5F, 1.9F},
                        {14.5F, 1.9F}, {12.0F, 1.7F}, {9.5F, 1.4F}}
                : new float[][]{{17.0F, 1.6F}, {15.5F, 2.2F},
                        {13.5F, 2.2F}, {11.0F, 2.0F}, {8.5F, 1.6F}};
        float y = 0.0F;
        for (int i = 0; i < tiers.length; i++) {
            float w = tiers[i][0];
            float h = tiers[i][1];
            float d = w * 0.92F;
            cubes.add(new Cube(-w / 2.0F, y, -d / 2.0F, w, h, d, 1 + i));
            y += h;
        }
        float topY = y;
        float front2 = tiers[1][0] * 0.46F;
        float front4 = tiers[3][0] * 0.46F;
        // Diamond core gem, front-right (tile 10 + white centre),
        // and one small white highlight square upper-left (tile 11).
        cubes.add(new Cube(0.65F, 1.85F, front2 - 0.15F, 3.2F, 3.2F,
                0.55F, 10, 45.0F, 0.0F, true));
        cubes.add(new Cube(1.55F, 2.75F, front2 + 0.35F, 1.4F, 1.4F,
                0.4F, 11, 45.0F, 0.0F, true));
        cubes.add(new Cube(-3.7F, topY - 2.7F, front4 - 0.1F, 1.3F,
                1.3F, 0.4F, 11));
        int tile = 15;
        switch (kind.family()) {
            case SINGLE -> {
                if (id.equals("crystal_slime")) {
                    shardCrown(cubes, topY, tile);
                } else {
                    // Single tilted shard / leaf on top.
                    cubes.add(new Cube(-2.4F, topY - 0.3F, -1.4F, 1.7F,
                            3.4F, 1.7F, tile, -28.0F));
                    cubes.add(new Cube(-0.6F, topY - 0.3F, -1.2F, 1.3F,
                            2.4F, 1.3F, tile + 1, 18.0F));
                    if (id.equals("metal_slime")) {
                        cubes.add(new Cube(-8.2F, 0.9F, -4.0F, 0.6F,
                                3.4F, 8.0F, 16));
                        cubes.add(new Cube(7.6F, 0.9F, -4.0F, 0.6F,
                                3.4F, 8.0F, 16));
                    }
                }
            }
            case GEODE, ICE -> {
                if (id.equals("armored_geode_slime")) {
                    platePatches(cubes, 22, 7.4F, front4 + 0.15F);
                } else {
                    shardCrown(cubes, topY, tile);
                }
            }
            case SALT -> {
                // Small crystal bits along the top rim.
                float[][] bits = {{-3.6F, -2.6F}, {-1.4F, -3.4F},
                        {1.2F, -3.2F}, {3.4F, -2.2F}, {-2.6F, 2.4F},
                        {2.8F, 2.6F}};
                for (int i = 0; i < bits.length; i++) {
                    cubes.add(new Cube(bits[i][0], topY - 0.25F,
                            bits[i][1], 1.15F, 1.5F, 1.15F,
                            tile + (i % 4), (i % 2 == 0 ? -14.0F : 14.0F)));
                }
            }
            case SLUDGE -> {
                // Low lumps, no crown.
                cubes.add(new Cube(-3.4F, topY - 0.4F, -2.2F, 3.2F,
                        1.5F, 3.0F, tile));
                cubes.add(new Cube(1.6F, topY - 0.4F, -3.0F, 2.4F,
                        1.9F, 2.4F, tile + 1));
                cubes.add(new Cube(-7.9F, 1.4F, 3.4F, 2.6F, 2.0F,
                        2.6F, tile + 2));
                cubes.add(new Cube(5.6F, 1.2F, 4.2F, 2.8F, 1.8F,
                        2.8F, tile + 3));
            }
            case MAGMA -> {
                // Two dark rock horns + glowing front cracks.
                cubes.add(new Cube(-4.6F, topY - 0.5F, -1.6F, 2.0F,
                        2.6F, 2.2F, 15, -16.0F));
                cubes.add(new Cube(2.8F, topY - 0.5F, -1.6F, 2.0F,
                        2.6F, 2.2F, 15, 16.0F));
                cubes.add(new Cube(-4.9F, 3.4F, front2 - 0.05F, 0.55F,
                        3.6F, 0.35F, 12, 24.0F, 0.0F, true));
                cubes.add(new Cube(4.6F, 3.2F, front2 - 0.05F, 0.55F,
                        3.8F, 0.35F, 12, -24.0F, 0.0F, true));
                cubes.add(new Cube(-2.2F, 1.5F, front2 + 0.55F, 0.5F,
                        2.4F, 0.35F, 12, -30.0F, 0.0F, true));
            }
            case CLOUD -> {
                // Flat offset puff slabs on top.
                cubes.add(new Cube(-4.8F, topY - 0.35F, -3.2F, 6.4F,
                        1.3F, 5.6F, tile));
                cubes.add(new Cube(-1.2F, topY + 0.75F, -2.4F, 4.6F,
                        1.2F, 4.2F, tile + 1));
                if (id.equals("armored_cloud_slime")) {
                    platePatches(cubes, 15, 5.6F, front4 + 0.1F);
                }
            }
        }
        if (id.startsWith("static_")) {
            // Bright static patches on the sides / top edge.
            int patch = id.equals("static_sludge_slime") ? 20 : 22;
            cubes.add(new Cube(-8.15F, 3.6F, -3.4F, 0.55F, 2.6F, 4.6F,
                    patch));
            cubes.add(new Cube(7.6F, 4.6F, 0.6F, 0.55F, 2.2F, 4.0F,
                    patch));
            cubes.add(new Cube(-5.4F, topY - 1.9F, front4 - 0.05F,
                    2.8F, 1.1F, 0.4F, patch));
            cubes.add(new Cube(3.2F, topY - 0.35F, -4.4F, 2.6F, 0.7F,
                    2.2F, patch));
        }
        if (kind.isLord()) {
            // Floating segmented halo ring (gold + white), well
            // above the body -- not a crown on the head.
            int gold = kind.tiles() - 11;
            float haloY = topY + 5.2F;
            float radius = 5.6F;
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6.0;
                float cx = (float) (Math.cos(a) * radius);
                float cz = (float) (Math.sin(a) * radius);
                cubes.add(new Cube(cx - 1.25F, haloY, cz - 0.55F,
                        2.5F, 0.55F, 1.1F, i % 2 == 0 ? gold : 11,
                        0.0F, (float) (-Math.toDegrees(a) - 90.0), true));
            }
        }
        return cubes;
    }

    /** Fan of crystal shards on top (crystal/geode/ice kinds). */
    private static void shardCrown(List<Cube> cubes, float topY,
                                   int tile) {
        float[] angles = {-38.0F, -25.0F, -12.0F, 0.0F, 12.0F,
                25.0F, 38.0F};
        float[] heights = {2.6F, 3.6F, 4.4F, 4.9F, 4.4F, 3.6F, 2.6F};
        for (int i = 0; i < angles.length; i++) {
            float bx = (i - 3) * 1.55F;
            cubes.add(new Cube(bx - 0.75F, topY - 0.45F, -1.5F, 1.5F,
                    heights[i], 1.5F, tile + (i % 5), angles[i]));
        }
        cubes.add(new Cube(-2.6F, topY - 0.45F, 1.8F, 1.3F, 2.8F,
                1.3F, tile + 1, -16.0F));
        cubes.add(new Cube(1.5F, topY - 0.45F, 1.8F, 1.3F, 2.8F,
                1.3F, tile + 3, 16.0F));
    }

    /** Dark armor plate patches (armored geode/cloud). */
    private static void platePatches(List<Cube> cubes, int tile,
                                     float plateY, float plateFront) {
        cubes.add(new Cube(-8.15F, 3.2F, -3.0F, 0.6F, 3.0F, 6.0F,
                tile));
        cubes.add(new Cube(7.55F, 3.2F, -3.0F, 0.6F, 3.0F, 6.0F,
                tile));
        cubes.add(new Cube(-4.6F, plateY, plateFront - 0.5F, 3.4F,
                1.6F, 0.5F, tile));
        cubes.add(new Cube(2.2F, plateY, plateFront - 0.5F, 3.4F,
                1.6F, 0.5F, tile));
    }

    @Override
    public ResourceLocation getTextureLocation(SlimeMobEntity entity) {
        return texture;
    }

    private boolean hasTexture() {
        if (texturePresent == null) {
            texturePresent = Minecraft.getInstance().getResourceManager()
                    .getResource(texture).isPresent();
        }
        return texturePresent;
    }

    @Override
    public void render(SlimeMobEntity entity, float entityYaw,
                       float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight) {
        float time = entity.tickCount + partialTick;
        float attack = attackCurve(entity, partialTick);
        // Squash: stretch airborne, squash on landing / idle
        // breathing, extra squash on attack (aqua slime motion).
        float squashY;
        double vy = entity.getDeltaMovement().y;
        if (!entity.onGround()) {
            squashY = 1.0F + Mth.clamp((float) vy, -0.4F, 0.5F) * 0.45F;
        } else {
            squashY = 1.0F + Mth.sin(time * 0.25F) * 0.06F;
        }
        squashY *= 1.0F - attack * 0.18F;
        float squashXZ = 1.0F / (float) Math.sqrt(Math.max(0.5F, squashY));

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-entityYaw));
        if (entity.deathTime > 0) {
            pose.mulPose(Axis.XP.rotationDegrees(
                    -85.0F * Math.min(1.0F,
                            (entity.deathTime + partialTick) / 19.0F)));
        }
        float s = kind.scale() / 16.0F;
        pose.scale(s * squashXZ, s * squashY, s * squashXZ);
        if (hasTexture()) {
            drawCubes(entity, pose, buffers, packedLight);
        } else {
            drawPlaceholderBox(entity, pose, buffers, packedLight);
        }
        pose.popPose();
        super.render(entity, entityYaw, partialTick, pose, buffers,
                packedLight);
    }

    private void drawCubes(SlimeMobEntity entity, PoseStack pose,
                           MultiBufferSource buffers, int packedLight) {
        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityCutoutNoCull(texture));
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
        for (Cube cube : cubes) {
            pose.pushPose();
            if (cube.rotZ() != 0.0F || cube.rotY() != 0.0F) {
                float cx = cube.x() + cube.sx() / 2.0F;
                float cy = cube.centerPivot()
                        ? cube.y() + cube.sy() / 2.0F : cube.y();
                float cz = cube.z() + cube.sz() / 2.0F;
                pose.translate(cx, cy, cz);
                if (cube.rotY() != 0.0F) {
                    pose.mulPose(Axis.YP.rotationDegrees(cube.rotY()));
                }
                if (cube.rotZ() != 0.0F) {
                    pose.mulPose(Axis.ZP.rotationDegrees(cube.rotZ()));
                }
                pose.translate(-cx, -cy, -cz);
            }
            drawCube(vc, pose, cube, overlay, packedLight);
            pose.popPose();
        }
    }

    /** Six faces, each sampling the cube's 8x8 atlas tile. */
    private void drawCube(VertexConsumer vc, PoseStack pose, Cube c,
                          int overlay, int packedLight) {
        int tile = c.tile() % kind.tiles();
        float u0 = (tile % 16) * 8.0F / 128.0F;
        float v0 = (tile / 16) * 8.0F / 128.0F;
        float u1 = u0 + 8.0F / 128.0F;
        float v1 = v0 + 8.0F / 128.0F;
        float x0 = c.x();
        float y0 = c.y();
        float z0 = c.z();
        float x1 = x0 + c.sx();
        float y1 = y0 + c.sy();
        float z1 = z0 + c.sz();
        // front +Z, back -Z, right +X, left -X, top +Y, bottom -Y
        float[][][] faces = {
                {{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}},
                {{x1, y0, z0}, {x0, y0, z0}, {x0, y1, z0}, {x1, y1, z0}},
                {{x1, y0, z1}, {x1, y0, z0}, {x1, y1, z0}, {x1, y1, z1}},
                {{x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}},
                {{x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}, {x0, y1, z0}},
                {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}},
        };
        float[][] normals = {
                {0, 0, 1}, {0, 0, -1}, {1, 0, 0},
                {-1, 0, 0}, {0, 1, 0}, {0, -1, 0},
        };
        float[] shade = {0.92F, 0.72F, 0.82F, 0.82F, 1.0F, 0.55F};
        float[][] uvs = {{u0, v1}, {u1, v1}, {u1, v0}, {u0, v0}};
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        for (int f = 0; f < faces.length; f++) {
            int grey = (int) (255 * shade[f]);
            for (int j = 0; j < 4; j++) {
                float[] p = faces[f][j];
                vc.vertex(matrix, p[0], p[1], p[2])
                        .color(grey, grey, grey, 255)
                        .uv(uvs[j][0], uvs[j][1])
                        .overlayCoords(overlay)
                        .uv2(packedLight)
                        .normal(normal, normals[f][0], normals[f][1],
                                normals[f][2])
                        .endVertex();
            }
        }
    }

    /** Tinted box until the texture ZIP is uploaded. */
    private void drawPlaceholderBox(SlimeMobEntity entity, PoseStack pose,
                                    MultiBufferSource buffers,
                                    int packedLight) {
        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityCutoutNoCull(FALLBACK_TEXTURE));
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
        int colour = kind.eggBg();
        boolean hurt = entity.hurtTime > 0 || entity.deathTime > 0;
        int r = (colour >> 16) & 255;
        int g = hurt ? ((colour >> 8) & 255) * 110 / 255
                : (colour >> 8) & 255;
        int b = hurt ? (colour & 255) * 110 / 255 : colour & 255;
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        float w = 8.0F;
        float h = 14.0F;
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

    private float attackCurve(SlimeMobEntity entity, float partialTick) {
        int ticks = entity.getAttackTicks();
        if (ticks <= 0) {
            return 0.0F;
        }
        float progress = 1.0F
                - (ticks - partialTick) / SlimeMobEntity.ATTACK_TICKS;
        return Mth.sin(Mth.clamp(progress, 0.0F, 1.0F) * (float) Math.PI);
    }
}
