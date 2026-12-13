package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.race.FairyRace;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * fix158 fairy wings; fix165 uses the supplied ALO wing textures
 * (assets/saomod/textures/wings/<race>_left.png / _right.png,
 * 64x128 halves) instead of coloured quads. Wings are granted by
 * ユイ and toggled in ステイシアの窓; state (race / ON / level) is
 * synced from the server (ModNetwork.RaceSyncPacket) so every player
 * sees everyone else's wings. Wing size grows a little with level.
 */
public class FairyWingLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    /** Synced wing state for one player. */
    public record WingState(FairyRace race, boolean on, int level) {
    }

    private static final Map<UUID, WingState> STATES = new HashMap<>();

    public FairyWingLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    public static void setState(UUID uuid, int ordinal, boolean on, int level) {
        if (ordinal < 0 || ordinal >= FairyRace.values().length) {
            STATES.remove(uuid);
        } else {
            STATES.put(uuid, new WingState(
                    FairyRace.values()[ordinal], on, Math.max(1, level)));
        }
    }

    public static WingState stateOf(UUID uuid) {
        return STATES.get(uuid);
    }

    public static FairyRace raceOf(UUID uuid) {
        WingState state = STATES.get(uuid);
        return state == null ? null : state.race();
    }

    public static void clear() {
        STATES.clear();
    }

    /** Texture base name for a race (プーカ files are named pooka). */
    public static String textureBase(FairyRace race) {
        return race == FairyRace.PUCA ? "pooka" : race.id;
    }

    public static ResourceLocation wingTexture(String base, boolean left) {
        return new ResourceLocation(SaoMod.MOD_ID,
                "textures/wings/" + base + (left ? "_left.png" : "_right.png"));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int packedLight,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw,
                       float headPitch) {
        WingState state = STATES.get(player.getUUID());
        if (state == null || !state.on() || player.isInvisible()) {
            return;
        }
        boolean airborne = !player.onGround() && !player.isInWater();
        float scale = 1.0F + 0.03F * (Math.min(10, state.level()) - 1);
        drawWings(pose, buffers, packedLight, getParentModel().body,
                textureBase(state.race()), ageInTicks, airborne, scale);
    }

    /**
     * Draw a textured wing pair on a torso part. Shared with ユイ's
     * renderer (base "yui"). Each half texture is 64x128 with the
     * wing in the middle band; the quad crops that band via UV.
     */
    public static void drawWings(PoseStack pose, MultiBufferSource buffers,
                                 int packedLight, ModelPart body, String base,
                                 float ageInTicks, boolean airborne,
                                 float scale) {
        float flapSpeed = airborne ? 0.9F : 0.25F;
        float flap = Mth.sin(ageInTicks * flapSpeed)
                * (airborne ? 34.0F : 12.0F);
        pose.pushPose();
        // Attach to the torso so wings follow sneaking / swimming poses.
        body.translateAndRotate(pose);
        // Model space: 1 unit = 16 px, origin at neck, +z is the back.
        pose.translate(0.0F, 0.10F, 0.14F);
        pose.scale(scale, scale, scale);
        for (int side = -1; side <= 1; side += 2) {
            boolean left = side < 0;
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(
                    wingTexture(base, left)));
            pose.pushPose();
            // Sweep back (+z) and flap around the spine pivot.
            pose.mulPose(Axis.YP.rotationDegrees(-side * (14.0F + flap)));
            wingQuad(pose, vc, packedLight, side);
            pose.popPose();
        }
        pose.popPose();
    }

    /** One wing half: x from spine (0) out to side*0.98, y -0.58..0.58
     *  (model y grows downward), double-sided. UV crops the texture
     *  band where the wing art sits (v 0.22..0.82 of 128 px). */
    private static void wingQuad(PoseStack pose, VertexConsumer vc,
                                 int packedLight, int side) {
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        float xOut = side * 0.98F;
        float yTop = -0.58F;
        float yBottom = 0.58F;
        float v0 = 0.22F;
        float v1 = 0.82F;
        // Spine edge u is 1 on the left half texture (art touches the
        // centre) and 0 on the right half.
        float uSpine = side < 0 ? 1.0F : 0.0F;
        float uTip = 1.0F - uSpine;
        float[][] pts = {
                {0.0F, yTop, uSpine, v0},
                {xOut, yTop, uTip, v0},
                {xOut, yBottom, uTip, v1},
                {0.0F, yBottom, uSpine, v1}};
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < 4; i++) {
                float[] p = pts[pass == 0 ? i : 3 - i];
                vc.vertex(matrix, p[0], p[1], 0.0F)
                        .color(255, 255, 255, 240)
                        .uv(p[2], p[3])
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(packedLight)
                        .normal(normal, 0.0F, 0.0F, pass == 0 ? 1.0F : -1.0F)
                        .endVertex();
            }
        }
    }
}
