package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import java.util.function.ToIntFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * fix288: draws MobKit / Bedrock-style geo models
 * (assets/saomod/geo/&lt;packId&gt;.geo.json +
 * animations/&lt;packId&gt;.animation.json + the supplied 256px
 * texture, byte-identical) without a GeckoLib dependency, the
 * same way the boss rigs and slime atlases are drawn in-house.
 * Idle / walk / attack animations are sampled from the supplied
 * animation JSON and blended; the head also follows the look
 * direction. Authored coordinates are mirrored on X (Bedrock to
 * Java convention, so weapons land in the correct hand) and
 * rotation signs are converted accordingly.
 *
 * Until the texture ZIP is uploaded a tinted box is drawn
 * instead of a missing-texture checker. fix290: generalised
 * over the entity type (kobolds + insect family) and draws
 * the supplied _glowmask texture full-bright on top when
 * present (named insects glow; empty masks draw nothing).
 */
public class GeoMobRenderer<T extends LivingEntity>
        extends EntityRenderer<T> {

    private static final ResourceLocation FALLBACK_TEXTURE =
            new ResourceLocation("minecraft", "textures/block/snow.png");

    private record Face(String name, float u, float v, float w, float h) {
    }

    private record Cube(float[] origin, float[] size, float[] pivot,
                        float[] rotation, List<Face> faces) {
    }

    private static final class Bone {
        final String name;
        final String parent;
        final float[] pivot;
        final List<Cube> cubes = new ArrayList<>();
        final List<Bone> children = new ArrayList<>();

        Bone(String name, String parent, float[] pivot) {
            this.name = name;
            this.parent = parent;
            this.pivot = pivot;
        }
    }

    /** One animation: bone -> channel -> keyframes (time -> vec3). */
    private record Anim(float length, boolean loop,
                        Map<String, Map<String, TreeMap<Float, float[]>>> bones) {
    }

    private final String packId;
    private final int placeholderColour;
    private final ToIntFunction<T> attackTicks;
    private final int attackTicksTotal;
    private final ResourceLocation texture;
    private final ResourceLocation glowTexture;
    private List<Bone> roots;
    private Map<String, Anim> animations;
    private float textureWidth = 256.0F;
    private float textureHeight = 256.0F;
    private boolean loadFailed;
    private Boolean texturePresent;
    private Boolean glowPresent;

    public GeoMobRenderer(EntityRendererProvider.Context context,
                          String packId, int placeholderColour,
                          ToIntFunction<T> attackTicks,
                          int attackTicksTotal) {
        super(context);
        this.packId = packId;
        this.placeholderColour = placeholderColour;
        this.attackTicks = attackTicks;
        this.attackTicksTotal = attackTicksTotal;
        this.texture = new ResourceLocation(SaoMod.MOD_ID,
                "textures/entity/" + packId + ".png");
        this.glowTexture = new ResourceLocation(SaoMod.MOD_ID,
                "textures/entity/" + packId + "_glowmask.png");
        this.shadowRadius = 0.5F;
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return texture;
    }

    private boolean hasTexture() {
        if (texturePresent == null) {
            texturePresent = Minecraft.getInstance().getResourceManager()
                    .getResource(texture).isPresent();
        }
        return texturePresent;
    }

    private boolean hasGlowTexture() {
        if (glowPresent == null) {
            glowPresent = Minecraft.getInstance().getResourceManager()
                    .getResource(glowTexture).isPresent();
        }
        return glowPresent;
    }

    @Override
    public void render(T entity, float entityYaw,
                       float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight) {
        load();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - entityYaw));
        if (entity.deathTime > 0) {
            pose.mulPose(Axis.XP.rotationDegrees(
                    -85.0F * Math.min(1.0F,
                            (entity.deathTime + partialTick) / 19.0F)));
        }
        if (roots != null && hasTexture()) {
            float age = entity.tickCount + partialTick;
            float walkSpeed = Math.min(1.0F,
                    entity.walkAnimation.speed(partialTick) * 3.0F);
            Map<String, float[][]> poseMap = blendedPose(entity, age,
                    walkSpeed, partialTick);
            float s = 1.0F / 16.0F;
            pose.scale(s, s, s);
            int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
            VertexConsumer vc = buffers.getBuffer(
                    RenderType.entityCutoutNoCull(texture));
            for (Bone root : roots) {
                drawBone(entity, root, poseMap, pose, vc, overlay,
                        packedLight, partialTick);
            }
            if (hasGlowTexture()) {
                VertexConsumer glow = buffers.getBuffer(
                        RenderType.entityCutoutNoCull(glowTexture));
                for (Bone root : roots) {
                    drawBone(entity, root, poseMap, pose, glow,
                            overlay, 0xF000F0, partialTick);
                }
            }
        } else {
            drawPlaceholderBox(entity, pose, buffers, packedLight);
        }
        pose.popPose();
        super.render(entity, entityYaw, partialTick, pose, buffers,
                packedLight);
    }

    /** Idle/walk blend with the attack animation on top.
     *  Returns bone -> {rotation, position, scale} in authored
     *  degrees / pixel units. */
    private Map<String, float[][]> blendedPose(T entity,
            float age, float walkSpeed, float partialTick) {
        Map<String, float[][]> idle = sample("idle", age / 20.0F);
        Map<String, float[][]> walk = sample("walk",
                entity.walkAnimation.position(partialTick) * 0.35F);
        Map<String, float[][]> result = new HashMap<>();
        float walkAmt = Mth.clamp(walkSpeed, 0.0F, 1.0F);
        java.util.Set<String> names = new java.util.HashSet<>();
        names.addAll(idle.keySet());
        names.addAll(walk.keySet());
        for (String name : names) {
            result.put(name, lerpPose(idle.get(name), walk.get(name),
                    walkAmt));
        }
        int attackTicks = this.attackTicks.applyAsInt(entity);
        if (attackTicks > 0) {
            float progress = 1.0F - (attackTicks - partialTick)
                    / attackTicksTotal;
            progress = Mth.clamp(progress, 0.0F, 1.0F);
            Anim attack = animations.get("attack");
            float time = attack == null ? progress * 0.5F
                    : progress * attack.length();
            Map<String, float[][]> attackPose = sample("attack", time);
            float weight = Mth.sin(progress * (float) Math.PI);
            for (Map.Entry<String, float[][]> e : attackPose.entrySet()) {
                result.put(e.getKey(), lerpPose(result.get(e.getKey()),
                        e.getValue(), weight));
            }
        }
        return result;
    }

    private static float[][] lerpPose(float[][] a, float[][] b, float t) {
        float[][] out = new float[3][3];
        for (int channel = 0; channel < 3; channel++) {
            for (int i = 0; i < 3; i++) {
                float av = a == null ? (channel == 2 ? 1.0F : 0.0F)
                        : a[channel][i];
                float bv = b == null ? (channel == 2 ? 1.0F : 0.0F)
                        : b[channel][i];
                out[channel][i] = av + (bv - av) * t;
            }
        }
        return out;
    }

    private Map<String, float[][]> sample(String animName, float time) {
        Map<String, float[][]> out = new HashMap<>();
        Anim anim = animations == null ? null : animations.get(animName);
        if (anim == null) {
            return out;
        }
        float t = anim.loop() && anim.length() > 0
                ? time % anim.length()
                : Mth.clamp(time, 0.0F, anim.length());
        for (Map.Entry<String, Map<String, TreeMap<Float, float[]>>> bone
                : anim.bones().entrySet()) {
            float[][] channels = {
                    {0, 0, 0}, {0, 0, 0}, {1, 1, 1}};
            String[] names = {"rotation", "position", "scale"};
            for (int c = 0; c < 3; c++) {
                TreeMap<Float, float[]> frames = bone.getValue()
                        .get(names[c]);
                if (frames == null || frames.isEmpty()) {
                    continue;
                }
                Map.Entry<Float, float[]> before = frames.floorEntry(t);
                Map.Entry<Float, float[]> after = frames.ceilingEntry(t);
                if (before == null) {
                    channels[c] = after.getValue().clone();
                } else if (after == null
                        || after.getKey().equals(before.getKey())) {
                    channels[c] = before.getValue().clone();
                } else {
                    float f = (t - before.getKey())
                            / (after.getKey() - before.getKey());
                    for (int i = 0; i < 3; i++) {
                        channels[c][i] = before.getValue()[i]
                                + (after.getValue()[i]
                                        - before.getValue()[i]) * f;
                    }
                }
            }
            out.put(bone.getKey(), channels);
        }
        return out;
    }

    private void drawBone(T entity, Bone bone,
            Map<String, float[][]> poseMap, PoseStack pose,
            VertexConsumer vc, int overlay, int packedLight,
            float partialTick) {
        float[][] channels = poseMap.get(bone.name);
        float[] rotation = channels == null ? new float[3] : channels[0];
        float[] position = channels == null ? new float[3] : channels[1];
        float[] scale = channels == null
                ? new float[]{1, 1, 1} : channels[2];
        pose.pushPose();
        // Authored -> rendered: mirror X, negate rotation signs.
        pose.translate(-bone.pivot[0] - position[0],
                bone.pivot[1] + position[1],
                bone.pivot[2] + position[2]);
        float rotX = -rotation[0];
        float rotY = -rotation[1];
        float rotZ = -rotation[2];
        if (bone.name.equals("head")) {
            float netHeadYaw = Mth.wrapDegrees(
                    entity.getYHeadRot() - entity.yBodyRot);
            rotY += netHeadYaw;
            rotX -= entity.getXRot();
        }
        pose.mulPose(Axis.XP.rotationDegrees(rotX));
        pose.mulPose(Axis.YP.rotationDegrees(rotY));
        pose.mulPose(Axis.ZP.rotationDegrees(rotZ));
        pose.scale(scale[0], scale[1], scale[2]);
        pose.translate(bone.pivot[0], -bone.pivot[1], -bone.pivot[2]);
        for (Cube cube : bone.cubes) {
            drawCube(cube, pose, vc, overlay, packedLight);
        }
        for (Bone child : bone.children) {
            drawBone(entity, child, poseMap, pose, vc, overlay,
                    packedLight, partialTick);
        }
        pose.popPose();
    }

    private void drawCube(Cube cube, PoseStack pose, VertexConsumer vc,
                          int overlay, int packedLight) {
        pose.pushPose();
        pose.translate(-cube.pivot()[0], cube.pivot()[1],
                cube.pivot()[2]);
        pose.mulPose(Axis.XP.rotationDegrees(-cube.rotation()[0]));
        pose.mulPose(Axis.YP.rotationDegrees(-cube.rotation()[1]));
        pose.mulPose(Axis.ZP.rotationDegrees(-cube.rotation()[2]));
        pose.translate(cube.pivot()[0], -cube.pivot()[1],
                -cube.pivot()[2]);
        float x0 = cube.origin()[0];
        float y0 = cube.origin()[1];
        float z0 = cube.origin()[2];
        float x1 = x0 + cube.size()[0];
        float y1 = y0 + cube.size()[1];
        float z1 = z0 + cube.size()[2];
        Matrix4f matrix = pose.last().pose();
        Matrix3f normalMatrix = pose.last().normal();
        for (Face face : cube.faces()) {
            // Authored corners (u,v) -> (u+w,v) -> (u+w,v+h) ->
            // (u,v+h); X is mirrored when emitting.
            float[][] corners = switch (face.name()) {
                case "north" -> new float[][]{
                        {x1, y1, z0}, {x0, y1, z0},
                        {x0, y0, z0}, {x1, y0, z0}};
                case "south" -> new float[][]{
                        {x0, y1, z1}, {x1, y1, z1},
                        {x1, y0, z1}, {x0, y0, z1}};
                case "east" -> new float[][]{
                        {x1, y1, z1}, {x1, y1, z0},
                        {x1, y0, z0}, {x1, y0, z1}};
                case "west" -> new float[][]{
                        {x0, y1, z0}, {x0, y1, z1},
                        {x0, y0, z1}, {x0, y0, z0}};
                case "up" -> new float[][]{
                        {x0, y1, z0}, {x1, y1, z0},
                        {x1, y1, z1}, {x0, y1, z1}};
                default -> new float[][]{ // down
                        {x0, y0, z1}, {x1, y0, z1},
                        {x1, y0, z0}, {x0, y0, z0}};
            };
            float[] normal = switch (face.name()) {
                case "north" -> new float[]{0, 0, -1};
                case "south" -> new float[]{0, 0, 1};
                case "east" -> new float[]{-1, 0, 0};
                case "west" -> new float[]{1, 0, 0};
                case "up" -> new float[]{0, 1, 0};
                default -> new float[]{0, -1, 0};
            };
            float shade = switch (face.name()) {
                case "up" -> 1.0F;
                case "down" -> 0.55F;
                case "north", "south" -> 0.92F;
                default -> 0.82F;
            };
            int grey = (int) (255 * shade);
            float[][] uvs = {
                    {face.u(), face.v()},
                    {face.u() + face.w(), face.v()},
                    {face.u() + face.w(), face.v() + face.h()},
                    {face.u(), face.v() + face.h()}};
            for (int j = 0; j < 4; j++) {
                vc.vertex(matrix, -corners[j][0], corners[j][1],
                                corners[j][2])
                        .color(grey, grey, grey, 255)
                        .uv(uvs[j][0] / textureWidth,
                                uvs[j][1] / textureHeight)
                        .overlayCoords(overlay)
                        .uv2(packedLight)
                        .normal(normalMatrix, normal[0], normal[1],
                                normal[2])
                        .endVertex();
            }
        }
        pose.popPose();
    }

    private void drawPlaceholderBox(T entity, PoseStack pose,
                                    MultiBufferSource buffers,
                                    int packedLight) {
        float w = entity.getBbWidth() / 2.0F;
        float h = entity.getBbHeight();
        int colour = placeholderColour;
        int r = (colour >> 16) & 255;
        int g = (colour >> 8) & 255;
        int b = colour & 255;
        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityCutoutNoCull(FALLBACK_TEXTURE));
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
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

    private void load() {
        if (roots != null || loadFailed) {
            return;
        }
        try {
            roots = loadGeo();
            animations = loadAnimations();
        } catch (Exception e) {
            loadFailed = true;
            roots = null;
            animations = Map.of();
        }
    }

    private List<Bone> loadGeo() throws Exception {
        String path = "/assets/saomod/geo/" + packId + ".geo.json";
        try (InputStream in = GeoMobRenderer.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("missing " + path);
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(
                    in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject geometry = root.getAsJsonArray("minecraft:geometry")
                    .get(0).getAsJsonObject();
            JsonObject description = geometry.getAsJsonObject("description");
            if (description != null) {
                if (description.has("texture_width")) {
                    textureWidth = description.get("texture_width")
                            .getAsFloat();
                }
                if (description.has("texture_height")) {
                    textureHeight = description.get("texture_height")
                            .getAsFloat();
                }
            }
            Map<String, Bone> byName = new HashMap<>();
            List<Bone> all = new ArrayList<>();
            for (JsonElement element : geometry.getAsJsonArray("bones")) {
                JsonObject boneJson = element.getAsJsonObject();
                Bone bone = new Bone(
                        boneJson.get("name").getAsString(),
                        boneJson.has("parent")
                                ? boneJson.get("parent").getAsString()
                                : null,
                        vec3(boneJson.getAsJsonArray("pivot")));
                if (boneJson.has("cubes")) {
                    for (JsonElement cubeElement
                            : boneJson.getAsJsonArray("cubes")) {
                        JsonObject cubeJson = cubeElement.getAsJsonObject();
                        List<Face> faces = new ArrayList<>();
                        JsonObject uv = cubeJson.getAsJsonObject("uv");
                        for (Map.Entry<String, JsonElement> face
                                : uv.entrySet()) {
                            JsonObject faceJson = face.getValue()
                                    .getAsJsonObject();
                            float[] uvPos = vec2(faceJson
                                    .getAsJsonArray("uv"));
                            float[] uvSize = vec2(faceJson
                                    .getAsJsonArray("uv_size"));
                            faces.add(new Face(face.getKey(), uvPos[0],
                                    uvPos[1], uvSize[0], uvSize[1]));
                        }
                        bone.cubes.add(new Cube(
                                vec3(cubeJson.getAsJsonArray("origin")),
                                vec3(cubeJson.getAsJsonArray("size")),
                                cubeJson.has("pivot")
                                        ? vec3(cubeJson
                                                .getAsJsonArray("pivot"))
                                        : new float[3],
                                cubeJson.has("rotation")
                                        ? vec3(cubeJson
                                                .getAsJsonArray("rotation"))
                                        : new float[3],
                                faces));
                    }
                }
                byName.put(bone.name, bone);
                all.add(bone);
            }
            List<Bone> rootBones = new ArrayList<>();
            for (Bone bone : all) {
                Bone parent = bone.parent == null
                        ? null : byName.get(bone.parent);
                if (parent == null) {
                    rootBones.add(bone);
                } else {
                    parent.children.add(bone);
                }
            }
            return rootBones;
        }
    }

    private Map<String, Anim> loadAnimations() throws Exception {
        String path = "/assets/saomod/animations/" + packId
                + ".animation.json";
        Map<String, Anim> result = new HashMap<>();
        try (InputStream in = GeoMobRenderer.class.getResourceAsStream(path)) {
            if (in == null) {
                return result;
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(
                    in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject animationsJson = root.getAsJsonObject("animations");
            for (Map.Entry<String, JsonElement> entry
                    : animationsJson.entrySet()) {
                String key = entry.getKey();
                String shortName = key.substring(key.lastIndexOf('.') + 1);
                JsonObject animJson = entry.getValue().getAsJsonObject();
                float length = animJson.has("animation_length")
                        ? animJson.get("animation_length").getAsFloat()
                        : 1.0F;
                boolean loop = animJson.has("loop")
                        && animJson.get("loop").getAsBoolean();
                Map<String, Map<String, TreeMap<Float, float[]>>> bones =
                        new HashMap<>();
                if (animJson.has("bones")) {
                    for (Map.Entry<String, JsonElement> boneEntry
                            : animJson.getAsJsonObject("bones").entrySet()) {
                        Map<String, TreeMap<Float, float[]>> channels =
                                new HashMap<>();
                        for (Map.Entry<String, JsonElement> channel
                                : boneEntry.getValue().getAsJsonObject()
                                        .entrySet()) {
                            TreeMap<Float, float[]> frames = new TreeMap<>();
                            JsonElement value = channel.getValue();
                            if (value.isJsonArray()) {
                                frames.put(0.0F, vec3(value.getAsJsonArray()));
                            } else if (value.isJsonObject()) {
                                for (Map.Entry<String, JsonElement> frame
                                        : value.getAsJsonObject()
                                                .entrySet()) {
                                    JsonElement frameValue = frame.getValue();
                                    float[] vec;
                                    if (frameValue.isJsonArray()) {
                                        vec = vec3(frameValue
                                                .getAsJsonArray());
                                    } else {
                                        JsonObject frameJson = frameValue
                                                .getAsJsonObject();
                                        JsonArray array = frameJson.has("vector")
                                                ? frameJson
                                                        .getAsJsonArray("vector")
                                                : frameJson
                                                        .getAsJsonArray("post");
                                        vec = array == null
                                                ? new float[3] : vec3(array);
                                    }
                                    frames.put(Float.parseFloat(
                                            frame.getKey()), vec);
                                }
                            }
                            channels.put(channel.getKey(), frames);
                        }
                        bones.put(boneEntry.getKey(), channels);
                    }
                }
                result.put(shortName, new Anim(length, loop, bones));
            }
        }
        return result;
    }

    private static float[] vec3(JsonArray array) {
        float[] out = new float[3];
        if (array != null) {
            for (int i = 0; i < Math.min(3, array.size()); i++) {
                out[i] = array.get(i).getAsFloat();
            }
        }
        return out;
    }

    private static float[] vec2(JsonArray array) {
        float[] out = new float[2];
        if (array != null) {
            for (int i = 0; i < Math.min(2, array.size()); i++) {
                out[i] = array.get(i).getAsFloat();
            }
        }
        return out;
    }
}
