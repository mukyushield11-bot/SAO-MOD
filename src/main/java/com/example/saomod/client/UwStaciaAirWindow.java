package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.world.WorldKind;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.joml.Matrix4f;

/**
 * fix507: Underworld floating 3D Stacia Window hologram
 * (user texture pack uw-stacia-air-window-pack, panel unmodified).
 *
 * <p>Underworld only. Aim at an object / person and press the
 * Stacia key (default V, rebindable; ClientSetup.STACIA_KEY):
 * an S mark is drawn in the air (0.8 s, cyan dust like fix445),
 * then the translucent window floats ~2.0 blocks in front of the
 * player showing the targeted entity / block, or the player
 * themselves when nothing is targeted. Pressing V again, opening
 * any screen (Esc / E), walking > 4.5 blocks away, dying or
 * changing dimension closes it. Client only, no protocol change;
 * other dimensions keep the existing Stacia window.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class UwStaciaAirWindow {

    private static final ResourceLocation PANEL_TEXTURE = new ResourceLocation(
            SaoMod.MOD_ID, "textures/gui/uw_stacia_window_panel.png");

    /** Physical size of the floating 3D window in world blocks (1024:612 aspect). */
    private static final float WORLD_W = 1.56F;
    private static final float WORLD_H = WORLD_W * (612.0F / 1024.0F);
    private static final double OPEN_DISTANCE = 2.0D;
    private static final double AUTO_CLOSE_DIST_SQ = 4.5D * 4.5D;

    private static boolean open = false;
    private static float openProgress = 0.0F;
    private static Vec3 anchorPos = Vec3.ZERO;
    private static float anchorYaw = 0.0F;
    private static float anchorPitch = 0.0F;
    private static int targetEntityId = -1;
    private static BlockPos targetBlockPos = null;
    private static ResourceKey<Level> anchorDimension = null;
    /** S-mark writing time before the window unfolds: 16 ticks. */
    private static final int GESTURE_TICKS = 16;
    private static int gestureTicks = 0;
    private static final DustParticleOptions S_STROKE =
            new DustParticleOptions(
                    new Vector3f(0.20F, 0.75F, 1.0F), 1.5F);
    private static final DustParticleOptions S_TIP =
            new DustParticleOptions(
                    new Vector3f(0.45F, 0.90F, 1.0F), 2.0F);
    /** S stroke beziers, same glyph as fix445 StaciaGesture. */
    private static final double[][] S_SEGMENTS = {
        { 0.24,  0.42,  0.05,  0.56, -0.28,  0.50, -0.24,  0.25},
        {-0.24,  0.25, -0.20,  0.05,  0.24,  0.02,  0.24, -0.18},
        { 0.24, -0.18,  0.24, -0.42, -0.05, -0.56, -0.26, -0.42},
    };

    private UwStaciaAirWindow() {}

    public static boolean isOpen() {
        return open;
    }

    public static void close() {
        open = false;
        gestureTicks = 0;
    }

    /** Toggle the 3D floating Stacia Window in front of the player.
     *  Underworld only; called from the V key (ClientSetup). */
    public static boolean toggleFromLook(Minecraft mc) {
        if (mc.player == null || mc.level == null
                || WorldKind.of(mc.player) != WorldKind.UNDERWORLD) {
            open = false;
            gestureTicks = 0;
            return false;
        }
        if (open || gestureTicks > 0) {
            open = false;
            gestureTicks = 0;
            return false;
        }
        Vec3 eye = mc.player.getEyePosition(1.0F);
        Vec3 look = mc.player.getLookAngle();
        anchorPos = eye.add(look.scale(OPEN_DISTANCE)).add(0.0D, -0.08D, 0.0D);
        anchorYaw = mc.player.getYRot();
        anchorPitch = Mth.clamp(mc.player.getXRot(), -35.0F, 35.0F);
        anchorDimension = mc.level.dimension();

        int targetId = mc.player.getId();
        targetBlockPos = null;
        HitResult hit = mc.hitResult;
        if (hit instanceof EntityHitResult ehr
                && ehr.getEntity() instanceof LivingEntity living) {
            targetId = living.getId();
        } else if (hit instanceof BlockHitResult bhr
                && hit.getType() == HitResult.Type.BLOCK
                && !mc.level.getBlockState(bhr.getBlockPos()).isAir()) {
            targetBlockPos = bhr.getBlockPos().immutable();
        }
        targetEntityId = targetId;
        // S mark first (0.8 s), then the window unfolds.
        gestureTicks = GESTURE_TICKS;
        return true;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (open || gestureTicks > 0) {
            if (mc.player == null || mc.level == null
                    || !mc.player.isAlive() || mc.player.isSpectator()
                    || mc.screen != null
                    || anchorDimension == null
                    || !mc.level.dimension().equals(anchorDimension)
                    || WorldKind.of(mc.player) != WorldKind.UNDERWORLD
                    || mc.player.getEyePosition(1.0F).distanceToSqr(anchorPos) > AUTO_CLOSE_DIST_SQ) {
                open = false;
                gestureTicks = 0;
            }
        }
        if (gestureTicks > 0 && mc.level != null) {
            drawSStroke(mc, GESTURE_TICKS - gestureTicks);
            gestureTicks--;
            if (gestureTicks == 0) {
                open = true;
            }
        }
        float target = open ? 1.0F : 0.0F;
        openProgress += (target - openProgress) * 0.24F;
        if (!open && openProgress < 0.015F) {
            openProgress = 0.0F;
        } else if (open && openProgress > 0.99F) {
            openProgress = 1.0F;
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (openProgress <= 0.01F) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) {
            return;
        }

        Subject subject = resolveSubject(mc);
        if (subject == null) {
            return;
        }

        Vec3 camPos = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffer = mc.renderBuffers().bufferSource();

        pose.pushPose();
        pose.translate(
                anchorPos.x - camPos.x,
                anchorPos.y - camPos.y,
                anchorPos.z - camPos.z);

        // Face the direction the player was looking when the window opened
        pose.mulPose(Axis.YP.rotationDegrees(-anchorYaw));
        pose.mulPose(Axis.XP.rotationDegrees(anchorPitch));

        // Smooth hologram unfold scale
        float sx = 0.85F + 0.15F * openProgress;
        float sy = Math.max(0.05F, openProgress);
        pose.scale(sx, sy, 1.0F);

        int alpha = Mth.clamp((int) (245.0F * openProgress), 0, 245);
        drawTexturedQuad(pose, buffer, WORLD_W * 0.5F, WORLD_H * 0.5F, alpha);

        // Render live stats on the front face of the hologram
        if (openProgress > 0.35F) {
            drawWindowText(pose, buffer, mc.font, subject, openProgress);
        }

        pose.popPose();
        buffer.endBatch();
    }

    /** Display data for the window (entity, block, or self). */
    private record Subject(String unitType, String unitId, String name,
                           int objAuth, String durabilityNow,
                           String durabilityMax, int sysAuth) {
    }

    private static Subject resolveSubject(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            return null;
        }
        if (targetBlockPos != null) {
            BlockState state = mc.level.getBlockState(targetBlockPos);
            if (!state.isAir()) {
                float hardness = state.getDestroySpeed(
                        mc.level, targetBlockPos);
                boolean unbreakable = hardness < 0.0F;
                int level = unbreakable ? -1
                        : state.is(BlockTags.NEEDS_DIAMOND_TOOL) ? 3
                        : state.is(BlockTags.NEEDS_IRON_TOOL) ? 2
                        : state.is(BlockTags.NEEDS_STONE_TOOL) ? 1 : 0;
                int classValue = switch (level) {
                    case 3 -> 38;
                    case 2 -> 26;
                    case 1 -> 18;
                    case -1 -> 40;
                    default -> 10;
                };
                return new Subject("UNIT TYPE: OBJECT",
                        formatUnitId(state.getBlock()
                                .getDescriptionId()),
                        state.getBlock().getName().getString(),
                        classValue,
                        unbreakable ? "INF" : trim(hardness),
                        level < 0 ? "Lv.-" : "Lv." + level,
                        Math.max(1, classValue / 8));
            }
        }
        Entity e = mc.level.getEntity(targetEntityId);
        LivingEntity living = e instanceof LivingEntity l && l.isAlive()
                ? l : mc.player;
        int objAuth = living instanceof Player p
                ? Math.max(1, p.experienceLevel) : 15;
        return new Subject(
                living instanceof Player
                        ? "UNIT TYPE: HUMAN / PLAYER"
                        : "UNIT TYPE: " + living.getType()
                                .getDescription().getString()
                                .toUpperCase(Locale.ROOT),
                formatUnitId(living.getUUID()),
                living.getName().getString(),
                objAuth,
                String.valueOf((int) Math.ceil(living.getHealth())),
                String.valueOf((int) Math.ceil(
                        Math.max(1.0F, living.getMaxHealth()))),
                Math.max(1, objAuth / 8));
    }

    private static String trim(float v) {
        return v == Math.floor(v)
                ? String.valueOf((int) v)
                : String.format(Locale.ROOT, "%.1f", v);
    }

    /** Cyan S stroke in front of the anchor, written over 16 ticks. */
    private static void drawSStroke(Minecraft mc, int elapsed) {
        double progress = (elapsed + 1) / (double) GESTURE_TICKS;
        int samples = 72;
        int written = (int) Math.ceil(samples * progress);
        double yawRad = Math.toRadians(anchorYaw);
        Vec3 right = new Vec3(-Math.cos(yawRad), 0.0D,
                -Math.sin(yawRad));
        for (int i = 0; i < written; i++) {
            Vec3 pt = sPoint(i / (double) (samples - 1));
            Vec3 pos = anchorPos.add(right.scale(pt.x))
                    .add(0.0D, pt.y, 0.0D);
            mc.level.addParticle(
                    i == written - 1 ? S_TIP : S_STROKE,
                    pos.x, pos.y, pos.z, 0.0D, 0.0D, 0.0D);
        }
    }

    private static Vec3 sPoint(double t) {
        double scaled = Mth.clamp(t, 0.0D, 1.0D) * 3.0D;
        int seg = Math.min(2, (int) scaled);
        double u = scaled - seg;
        double[] b = S_SEGMENTS[seg];
        double v = 1.0D - u;
        double x = v * v * v * b[0] + 3 * v * v * u * b[2]
                + 3 * v * u * u * b[4] + u * u * u * b[6];
        double y = v * v * v * b[1] + 3 * v * v * u * b[3]
                + 3 * v * u * u * b[5] + u * u * u * b[7];
        return new Vec3(x, y, 0.0D);
    }

    private static void drawTexturedQuad(PoseStack pose, MultiBufferSource buffer,
                                         float hw, float hh, int alpha) {
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(PANEL_TEXTURE));
        Matrix4f mat = pose.last().pose();
        Matrix3f norm = pose.last().normal();

        // Front face (facing the player who opened it, -Z in local space after -anchorYaw)
        vc.vertex(mat, -hw,  hh, 0.0F).color(255, 255, 255, alpha).uv(0.0F, 0.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(norm, 0.0F, 0.0F, -1.0F).endVertex();
        vc.vertex(mat, -hw, -hh, 0.0F).color(255, 255, 255, alpha).uv(0.0F, 1.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(norm, 0.0F, 0.0F, -1.0F).endVertex();
        vc.vertex(mat,  hw, -hh, 0.0F).color(255, 255, 255, alpha).uv(1.0F, 1.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(norm, 0.0F, 0.0F, -1.0F).endVertex();
        vc.vertex(mat,  hw,  hh, 0.0F).color(255, 255, 255, alpha).uv(1.0F, 0.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(norm, 0.0F, 0.0F, -1.0F).endVertex();

        // Back face (visible if the player walks around behind the floating hologram)
        vc.vertex(mat,  hw,  hh, 0.0F).color(230, 210, 245, alpha).uv(1.0F, 0.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(norm, 0.0F, 0.0F, 1.0F).endVertex();
        vc.vertex(mat,  hw, -hh, 0.0F).color(230, 210, 245, alpha).uv(1.0F, 1.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(norm, 0.0F, 0.0F, 1.0F).endVertex();
        vc.vertex(mat, -hw, -hh, 0.0F).color(230, 210, 245, alpha).uv(0.0F, 1.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(norm, 0.0F, 0.0F, 1.0F).endVertex();
        vc.vertex(mat, -hw,  hh, 0.0F).color(230, 210, 245, alpha).uv(0.0F, 0.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(norm, 0.0F, 0.0F, 1.0F).endVertex();
    }

    private static void drawWindowText(PoseStack pose, MultiBufferSource buffer,
                                       Font font, Subject subject, float progress) {
        pose.pushPose();
        // Slight offset toward the viewer to prevent z-fighting with the glass quad
        pose.translate(-WORLD_W * 0.5F, WORLD_H * 0.5F, -0.005F);
        // Map 1024x612 texture pixel coords directly into world space (Y downwards)
        float pxToWorld = WORLD_W / 1024.0F;
        pose.scale(pxToWorld, -pxToWorld, pxToWorld);

        int a = Mth.clamp((int) (255.0F * progress), 16, 255);
        int colWhite = (a << 24) | 0xFFF2FF;
        int colSoft  = (a << 24) | 0xF5D4F0;
        int colDark  = (a << 24) | 0x782E62;

        drawScaled(pose, buffer, font, subject.unitType(),
                595.0F, 31.0F, 1.55F, colWhite);

        drawCenteredScaled(pose, buffer, font, "UNIT ID:", 200.0F, 118.0F, 1.55F, colSoft);
        drawCenteredScaled(pose, buffer, font, subject.unitId(), 200.0F, 142.0F, 2.05F, colWhite);

        String displayName = subject.name().toUpperCase(Locale.ROOT);
        if (displayName.length() > 14) {
            displayName = displayName.substring(0, 14);
        }
        drawCenteredScaled(pose, buffer, font, displayName, 200.0F, 507.0F, 2.15F, colWhite);

        int objAuth = subject.objAuth();
        int sysAuth = subject.sysAuth();

        // Row 1: OBJECT CONTROL AUTHORITY
        drawCenteredScaled(pose, buffer, font, String.format("%02d", objAuth), 438.0F, 142.0F, 4.6F, colWhite);
        drawScaled(pose, buffer, font, "OBJECT CONTROL", 538.0F, 134.0F, 2.4F, colWhite);
        drawScaled(pose, buffer, font, "AUTHORITY", 538.0F, 172.0F, 1.75F, colSoft);

        // Row 2: DURABILITY (LIFE / HP)
        drawCenteredScaled(pose, buffer, font, subject.durabilityNow(), 438.0F, 274.0F, 2.75F, colWhite);
        drawCenteredScaled(pose, buffer, font, subject.durabilityMax(), 438.0F, 332.0F, 2.75F, colWhite);
        drawScaled(pose, buffer, font, "DURABILITY", 538.0F, 288.0F, 2.4F, colWhite);
        drawScaled(pose, buffer, font, "LIFE / HP", 538.0F, 326.0F, 1.75F, colSoft);

        // Row 3: SYSTEM CONTROL AUTHORITY
        drawCenteredScaled(pose, buffer, font, String.format("%02d", sysAuth), 438.0F, 448.0F, 4.6F, colDark);
        drawScaled(pose, buffer, font, "SYSTEM CONTROL", 538.0F, 442.0F, 2.4F, colWhite);
        drawScaled(pose, buffer, font, "AUTHORITY", 538.0F, 480.0F, 1.75F, colSoft);

        pose.popPose();
    }

    private static void drawScaled(PoseStack pose, MultiBufferSource buffer, Font font,
                                   String text, float x, float y, float scale, int color) {
        pose.pushPose();
        pose.translate(x, y, 0.0F);
        pose.scale(scale, scale, 1.0F);
        font.drawInBatch(text, 0.0F, 0.0F, color, false, pose.last().pose(),
                buffer, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static void drawCenteredScaled(PoseStack pose, MultiBufferSource buffer, Font font,
                                           String text, float cx, float y, float scale, int color) {
        float w = font.width(text) * scale;
        drawScaled(pose, buffer, font, text, cx - w * 0.5F, y, scale, color);
    }

    private static String formatUnitId(UUID uuid) {
        String hex = uuid.toString().replace("-", "").toUpperCase(Locale.ROOT);
        return "[" + hex.substring(0, 5) + "-" + hex.substring(5, 9) + "]";
    }

    private static String formatUnitId(String descriptionId) {
        int hash = Math.abs(descriptionId.hashCode());
        String digits = String.format(Locale.ROOT, "%08d",
                hash % 100000000);
        return "[FBR" + digits.substring(0, 5)
                + "-" + digits.substring(5) + "]";
    }
}
