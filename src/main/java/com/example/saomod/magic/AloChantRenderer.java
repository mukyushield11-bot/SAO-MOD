package com.example.saomod.magic;

import com.example.saomod.SaoMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Renders the ALO chanting visuals in 3D world space (visible to self and other players):
 * - Lower waist/feet bands: multi-layered rotating golden runic script.
 * - Floating pickable runes: 10 golden runes orbiting at eye/chest height (hovered rune enlarges).
 * - Vermilion-fixed runes (朱色, up to 10): locked vertically/spirally beside the avatar,
 *   matching the Leafa chanting reference.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class AloChantRenderer {

    private static final int GOLD_BRIGHT = 0xFFFFEA8A;
    private static final int GOLD_DEEP = 0xFFFFC83C;
    private static final int VERMILION_CORE = 0xFFFF5A48;
    private static final int VERMILION_GLOW = 0xFFFFA89A;

    private static final String[] GOLDEN_BANDS = {
            "ᛊᚢ᛫ᚠᛁᛚ᛫ᚺᛖᛁ᛫ᚨᚢᛊ᛫ᛊᛚᛟᛏ᛫ᛊᛈᚨᚱ",
            "ᚨᚾᛊᚢᛉ᛫ᚲᛖᚾᚨᛉ᛫ᛚᚨᚷᚢᛉ᛫ᛒᛖᚱᚲᚨ",
            "ᚺᚨᚷᚨᛚ᛫ᛊᛟᚹᛁᛚ᛫ᛈᛖᚱᚦᛟ᛫ᚹᚢᚾᛃᛟ"
    };

    private AloChantRenderer() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }

        Vec3 cam = event.getCamera().getPosition();
        PoseStack ps = event.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        Font font = mc.font;
        float partial = event.getPartialTick();

        // 1. Local player
        if (AloMagicClient.isLocalRingOpen() || AloMagicClient.isLocalCasting()) {
            List<Integer> fixed = AloMagicClient.localFixed();
            int[] arr = new int[fixed.size()];
            for (int i = 0; i < fixed.size(); i++) {
                arr[i] = fixed.get(i);
            }
            renderCaster(ps, buf, font, cam, mc.player, partial,
                    AloMagicClient.isLocalRingOpen(), AloMagicClient.isLocalCasting(),
                    arr, true, AloMagicClient.hoveredRune(), AloMagicClient.ringYawAnchor());
        }

        // 2. Remote players in the same level
        for (Map.Entry<UUID, AloMagicClient.RemoteChant> entry : AloMagicClient.remoteStates().entrySet()) {
            if (entry.getKey().equals(mc.player.getUUID())) {
                continue;
            }
            Player other = mc.level.getPlayerByUUID(entry.getKey());
            if (other == null || other.distanceToSqr(mc.player) > 64.0 * 64.0) {
                continue;
            }
            AloMagicClient.RemoteChant rc = entry.getValue();
            renderCaster(ps, buf, font, cam, other, partial,
                    rc.ringOpen, rc.casting, rc.fixedRunes, false, -1, other.getYRot());
        }

        buf.endBatch();
    }

    private static void renderCaster(PoseStack ps, MultiBufferSource buf, Font font,
                                     Vec3 cam, Player p, float partial,
                                     boolean ringOpen, boolean casting, int[] fixedRunes,
                                     boolean isLocal, int hoveredRune, float yawAnchor) {
        double px = p.xo + (p.getX() - p.xo) * partial;
        double py = p.yo + (p.getY() - p.yo) * partial;
        double pz = p.zo + (p.getZ() - p.zo) * partial;
        float time = p.tickCount + partial;
        float speedMul = casting ? 2.4F : 1.0F;

        // A. Lower multi-layer rotating golden runic bands around waist/feet
        double[] bandHeights = {0.28, 0.56, 0.84};
        double[] bandRadii = {1.05, 1.18, 0.96};
        float[] bandDirs = {1.4F, -1.8F, 1.1F};
        for (int layer = 0; layer < 3; layer++) {
            String band = GOLDEN_BANDS[layer];
            int segments = 8;
            for (int s = 0; s < segments; s++) {
                double ang = Math.toRadians(s * (360.0 / segments) + time * bandDirs[layer] * speedMul);
                double gx = px + Math.cos(ang) * bandRadii[layer];
                double gz = pz + Math.sin(ang) * bandRadii[layer];
                double gy = py + bandHeights[layer] + Math.sin(time * 0.12 + s + layer) * 0.03;
                String chunk = band.substring((s * 3) % band.length(),
                        Math.min(band.length(), (s * 3) % band.length() + 4));
                drawWorldText(ps, buf, font, cam, gx, gy, gz, chunk,
                        layer == 1 ? GOLD_BRIGHT : GOLD_DEEP, 0.022F);
            }
        }

        // B. Pickable floating golden runes (10 chars) while ring is open
        if (ringOpen) {
            AloRune[] all = AloRune.values();
            for (int i = 0; i < all.length; i++) {
                Vec3 pos = AloMagicClient.runeWorldPos(p, i, yawAnchor);
                boolean hov = isLocal && i == hoveredRune;
                String label = hov
                        ? "【" + all[i].glyph + " " + all[i].kanji + "】"
                        : all[i].glyph + " " + all[i].kanji;
                int color = hov ? 0xFFFFFFFF : GOLD_BRIGHT;
                float scale = hov ? 0.034F : 0.024F;
                drawWorldText(ps, buf, font, cam, pos.x, pos.y, pos.z, label, color, scale);
            }
        }

        // C. Vermilion-fixed runes (朱色, up to 10) locked beside the avatar's upper body
        if (fixedRunes != null && fixedRunes.length > 0) {
            double baseYawRad = Math.toRadians(p.getYRot());
            double rightX = Math.cos(baseYawRad);
            double rightZ = Math.sin(baseYawRad);
            double fwdX = -Math.sin(baseYawRad);
            double fwdZ = Math.cos(baseYawRad);

            for (int i = 0; i < fixedRunes.length; i++) {
                AloRune r = AloRune.byOrdinal(fixedRunes[i]);
                // Alternate left/right columns rising beside the body, matching reference art
                int side = (i % 2 == 0) ? 1 : -1;
                int row = i / 2; // 0..4
                double lateral = side * (0.72 + (row % 2) * 0.12);
                double forward = 0.25 + (casting ? Math.sin(time * 0.25 + i) * 0.08 : 0.0);
                double height = 0.95 + row * 0.24;

                double vx = px + rightX * lateral + fwdX * forward;
                double vz = pz + rightZ * lateral + fwdZ * forward;
                double vy = py + height;

                float pulse = casting ? (0.030F + 0.004F * (float) Math.sin(time * 0.4 + i)) : 0.028F;
                // Outer soft vermilion glow + bright core
                drawWorldText(ps, buf, font, cam, vx, vy + 0.015, vz,
                        r.glyph + " " + r.kanji, VERMILION_GLOW, pulse * 1.08F);
                drawWorldText(ps, buf, font, cam, vx, vy, vz,
                        r.glyph + " " + r.kanji, VERMILION_CORE, pulse);
            }
        }
    }

    private static void drawWorldText(PoseStack ps, MultiBufferSource buf, Font font,
                                      Vec3 cam, double x, double y, double z,
                                      String text, int argb, float scale) {
        Minecraft mc = Minecraft.getInstance();
        ps.pushPose();
        ps.translate(x - cam.x, y - cam.y, z - cam.z);
        ps.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().getYRot()));
        ps.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().getXRot()));
        ps.scale(-scale, -scale, scale);
        float halfW = -font.width(text) / 2.0F;
        font.drawInBatch(text, halfW, 0.0F, argb, false,
                ps.last().pose(), buf, Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
        ps.popPose();
    }
}
