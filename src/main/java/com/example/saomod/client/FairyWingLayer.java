package com.example.saomod.client;

import com.example.saomod.race.FairyRace;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.client.player.AbstractClientPlayer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * fix158: fairy wings -- the only appearance change per race.
 * Two translucent wing pairs on the back, coloured by race
 * (synced from the server, see ModNetwork.RaceSyncPacket), gently
 * flapping, faster while airborne. Drawn as flat quads with vertex
 * colours over a vanilla white texel, so no texture file is needed.
 */
public class FairyWingLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    private static final ResourceLocation WHITE =
            new ResourceLocation("minecraft", "textures/block/snow.png");
    private static final Map<UUID, FairyRace> RACES = new HashMap<>();

    public FairyWingLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    public static void setRace(UUID uuid, int ordinal) {
        if (ordinal < 0 || ordinal >= FairyRace.values().length) {
            RACES.remove(uuid);
        } else {
            RACES.put(uuid, FairyRace.values()[ordinal]);
        }
    }

    public static FairyRace raceOf(UUID uuid) {
        return RACES.get(uuid);
    }

    public static void clear() {
        RACES.clear();
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int packedLight,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw,
                       float headPitch) {
        FairyRace race = RACES.get(player.getUUID());
        if (race == null || player.isInvisible()) {
            return;
        }
        boolean airborne = !player.onGround() && !player.isInWater();
        float flapSpeed = airborne ? 0.9F : 0.25F;
        float flap = Mth.sin(ageInTicks * flapSpeed) * (airborne ? 38.0F : 14.0F);
        int colour = race.colour;
        int r = (colour >> 16) & 0xFF;
        int g = (colour >> 8) & 0xFF;
        int b = colour & 0xFF;

        pose.pushPose();
        // Attach to the torso so wings follow sneaking / swimming poses.
        getParentModel().body.translateAndRotate(pose);
        // Model space: 1 unit = 16 px, origin at neck, +z is the back.
        pose.translate(0.0F, 0.18F, 0.14F);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(side * (18.0F + flap)));
            // Upper wing: long, swept up-out.
            wing(pose, vc, packedLight, side, 0.05F, 0.0F,
                    1.15F, -0.55F, 1.35F, -0.05F, 0.35F, 0.28F, r, g, b, 150);
            // Lower wing: shorter, swept down-out.
            wing(pose, vc, packedLight, side, 0.05F, 0.22F,
                    0.85F, 0.30F, 0.95F, 0.72F, 0.30F, 0.55F, r, g, b, 110);
            pose.popPose();
        }
        pose.popPose();
    }

    /** One flat wing quad (double-sided via two windings). */
    private static void wing(PoseStack pose, VertexConsumer vc, int packedLight,
                             int side, float x0, float y0, float x1, float y1,
                             float x2, float y2, float x3, float y3,
                             int r, int g, int b, int alpha) {
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        float[][] pts = {
                {side * x0, y0}, {side * x1, y1},
                {side * x2, y2}, {side * x3, y3}};
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < 4; i++) {
                float[] p = pts[pass == 0 ? i : 3 - i];
                vc.vertex(matrix, p[0], p[1], 0.0F)
                        .color(r, g, b, alpha)
                        .uv(0.03F, 0.03F)
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(packedLight)
                        .normal(normal, 0.0F, 0.0F, pass == 0 ? 1.0F : -1.0F)
                        .endVertex();
            }
        }
    }
}
