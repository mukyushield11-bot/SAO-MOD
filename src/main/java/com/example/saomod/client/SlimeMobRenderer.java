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
 * fix276: draws the slime family from the user-supplied 128x128
 * tile atlases (8x8 tiles: 0-5 body gradient, 6/11 eye white,
 * 7/8/12-14 accents, 15+ decoration). The body is the same
 * stacked-cube plan as the fix228 アクアスライム geo (wide base
 * tapering up, eyes + core on the front, droplet on top), built
 * in code so no .rig files are needed; each cube face samples one
 * atlas tile. Decorations (plates / shards / puffs / lord crown)
 * use tiles 15+. Squash-and-stretch hop animation like the aqua
 * slime. Until the texture ZIP is uploaded a tinted box is drawn
 * instead of a missing-texture checker.
 */
public class SlimeMobRenderer extends EntityRenderer<SlimeMobEntity> {

    private static final ResourceLocation FALLBACK_TEXTURE =
            new ResourceLocation("minecraft", "textures/block/snow.png");

    /** One axis-aligned cube in pixel units (16 = 1 block),
     *  front = +Z, tile = atlas tile index. */
    private record Cube(float x, float y, float z,
                        float sx, float sy, float sz, int tile,
                        float rotZ) {
        Cube(float x, float y, float z, float sx, float sy, float sz,
             int tile) {
            this(x, y, z, sx, sy, sz, tile, 0.0F);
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
        // Body stack (aqua geo plan), tiles 0-4 gradient.
        cubes.add(new Cube(-8, 0, -8, 16, 2, 16, 0));
        cubes.add(new Cube(-7.5F, 1.5F, -7.5F, 15, 4, 15, 1));
        cubes.add(new Cube(-6.5F, 4, -6.5F, 13, 4, 13, 2));
        cubes.add(new Cube(-5.5F, 7, -5.5F, 11, 3, 11, 3));
        cubes.add(new Cube(-4, 9.25F, -4, 8, 1.5F, 8, 4));
        // Eyes: white (tile 6) + dark pupil (tile 9), front +Z.
        cubes.add(new Cube(-4.2F, 5.7F, 6.2F, 3.7F, 1.9F, 0.6F, 6));
        cubes.add(new Cube(-2.9F, 6.0F, 6.8F, 1.1F, 1.3F, 0.35F, 9));
        cubes.add(new Cube(0.5F, 5.7F, 6.2F, 3.7F, 1.9F, 0.6F, 6));
        cubes.add(new Cube(1.8F, 6.0F, 6.8F, 1.1F, 1.3F, 0.35F, 9));
        // Cheeks (accent tiles 7/8).
        cubes.add(new Cube(-6.9F, 2.8F, 6.6F, 0.9F, 1.7F, 2.3F, 7));
        cubes.add(new Cube(6.0F, 2.8F, 6.6F, 0.9F, 1.7F, 2.3F, 8));
        // Core on the front (accent tiles 14/10).
        cubes.add(new Cube(-1.5F, 1.9F, 7.1F, 3, 3, 0.65F, 14));
        cubes.add(new Cube(-1.2F, 2.2F, 7.6F, 2.4F, 2.4F, 0.55F, 10));
        // Droplet on top.
        cubes.add(new Cube(-1.8F, 10.05F, -1.5F, 3.6F, 1.9F, 3, 5));
        cubes.add(new Cube(-1.45F, 11.3F, -1.3F, 2.9F, 1.6F, 2.6F, 3));
        cubes.add(new Cube(-1.1F, 12.7F, -1.1F, 2.2F, 1.36F, 2.2F, 5));
        // Decoration from tile 15 up.
        int tile = 15;
        switch (kind.decor()) {
            case PLATE -> {
                cubes.add(new Cube(-8.35F, 2.5F, -4.5F, 0.7F, 5, 9, tile++));
                cubes.add(new Cube(7.65F, 2.5F, -4.5F, 0.7F, 5, 9, tile++));
                cubes.add(new Cube(-4.5F, 2.5F, -8.35F, 9, 5, 0.7F, tile++));
                cubes.add(new Cube(-4.5F, 10.4F, -4.5F, 9, 0.8F, 9, tile++));
                cubes.add(new Cube(-8.35F, 7.6F, -3F, 0.7F, 2.4F, 6, tile++));
                cubes.add(new Cube(7.65F, 7.6F, -3F, 0.7F, 2.4F, 6, tile++));
            }
            case SHARD -> {
                cubes.add(new Cube(-5.6F, 9.6F, -1.2F, 1.6F, 4.2F, 1.6F,
                        tile++, -18.0F));
                cubes.add(new Cube(4.0F, 9.6F, -1.2F, 1.6F, 4.2F, 1.6F,
                        tile++, 18.0F));
                cubes.add(new Cube(-0.9F, 10.2F, -4.6F, 1.8F, 4.8F, 1.8F,
                        tile++, 0.0F));
                cubes.add(new Cube(-7.6F, 6.8F, -5.6F, 1.3F, 3.2F, 1.3F,
                        tile++, -24.0F));
                cubes.add(new Cube(6.3F, 6.8F, -5.6F, 1.3F, 3.2F, 1.3F,
                        tile++, 24.0F));
            }
            case PUFF -> {
                cubes.add(new Cube(-9.2F, 0.4F, 4.6F, 3.4F, 2.8F, 3.4F,
                        tile++));
                cubes.add(new Cube(5.8F, 0.4F, 4.6F, 3.4F, 2.8F, 3.4F,
                        tile++));
                cubes.add(new Cube(-9.2F, 0.4F, -8.0F, 3.4F, 2.8F, 3.4F,
                        tile++));
                cubes.add(new Cube(5.8F, 0.4F, -8.0F, 3.4F, 2.8F, 3.4F,
                        tile++));
                cubes.add(new Cube(-4.6F, 9.8F, 2.6F, 2.6F, 2.2F, 2.6F,
                        tile++));
                cubes.add(new Cube(2.0F, 9.8F, 2.6F, 2.6F, 2.2F, 2.6F,
                        tile++));
            }
            case CROWN -> {
                // Band + four spikes around the droplet, side plates.
                cubes.add(new Cube(-5.2F, 10.5F, -5.2F, 10.4F, 1.1F, 10.4F,
                        tile++));
                cubes.add(new Cube(-5.2F, 11.6F, 3.6F, 1.8F, 3.4F, 1.8F,
                        tile++));
                cubes.add(new Cube(3.4F, 11.6F, 3.6F, 1.8F, 3.4F, 1.8F,
                        tile++));
                cubes.add(new Cube(-5.2F, 11.6F, -5.4F, 1.8F, 3.4F, 1.8F,
                        tile++));
                cubes.add(new Cube(3.4F, 11.6F, -5.4F, 1.8F, 3.4F, 1.8F,
                        tile++));
                cubes.add(new Cube(-0.9F, 11.6F, 3.6F, 1.8F, 4.2F, 1.8F,
                        tile++));
                cubes.add(new Cube(-8.35F, 2.5F, -4.5F, 0.7F, 5, 9, tile++));
                cubes.add(new Cube(7.65F, 2.5F, -4.5F, 0.7F, 5, 9, tile++));
                cubes.add(new Cube(-4.5F, 2.5F, -8.35F, 9, 5, 0.7F, tile++));
            }
            case NONE -> {
            }
        }
        return cubes;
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
            if (cube.rotZ() != 0.0F) {
                float cx = cube.x() + cube.sx() / 2.0F;
                float cy = cube.y();
                pose.translate(cx, cy, 0.0F);
                pose.mulPose(Axis.ZP.rotationDegrees(cube.rotZ()));
                pose.translate(-cx, -cy, 0.0F);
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
