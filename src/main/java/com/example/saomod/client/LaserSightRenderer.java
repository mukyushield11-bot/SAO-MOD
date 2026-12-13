package com.example.saomod.client;

import com.example.saomod.SaoMod;
import com.example.saomod.item.GunItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * fix110: laser-sight look for the guns' red line (reference: a
 * rail-mounted laser sight under the barrel). fix112: the beam is
 * not always on -- it appears when a shot is fired and lingers for
 * about one second (fading out over the last quarter second), then
 * goes dark until the next shot. A thin continuous red beam runs
 * from just under the barrel to the aim point, ending in a bright
 * red dot on whatever it hits (block or entity). It is drawn
 * client-side every frame as a thin full-bright prism, so it reads
 * as one unbroken laser instead of a row of particles, and every
 * player who just fired shows one in multiplayer.
 *
 * <p>The beam follows the same aim direction the shot uses (bullet
 * circle centre drift included), so the dot is where the circle
 * centre currently sits. It is deliberately thinner and deeper red
 * than the fix97 firing tracer (bright orange-red, instant, only on
 * the shot itself), so the two never read as the same effect; the
 * laser is the part that stays behind for a second after the shot.
 * The
 * local player's beam is hidden while ADS -- the teal 弾道予測線 and
 * the scope reticle already mark the aim there, and a beam crossing
 * the scope view would just be noise.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class LaserSightRenderer {

    private LaserSightRenderer() {}

    /** Plain near-white texture tinted by vertex colour (same trick
     *  as fx.Bloom / the boss rig renderer). */
    private static final RenderType TYPE = RenderType.entityTranslucent(
            new ResourceLocation("minecraft",
                    "textures/block/white_concrete.png"));

    /** Beam length cap: past this the dot is unreadable anyway. */
    private static final double MAX_BEAM = 80.0;

    /** fix112: how long the beam lingers after a shot (20 ticks = 1 s). */
    private static final double LINGER_TICKS = 20.0;

    /** Shooter entity id -> client game time the beam switches off. */
    private static final Map<Integer, Double> BEAM_UNTIL = new HashMap<>();

    /** fix112: server reports an actual shot (ModNetwork.LaserShotPacket);
     *  light that player's beam for one second. Repeat shots refresh it. */
    public static void onShot(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            BEAM_UNTIL.put(entityId, mc.level.getGameTime() + LINGER_TICKS);
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        BEAM_UNTIL.clear();
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage()
                != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        float partial = event.getPartialTick();
        double now = mc.level.getGameTime() + partial;
        // Drop expired beams so the map cannot grow or light a
        // recycled entity id in a later session.
        for (Iterator<Map.Entry<Integer, Double>> it =
                BEAM_UNTIL.entrySet().iterator(); it.hasNext();) {
            if (it.next().getValue() <= now) {
                it.remove();
            }
        }
        if (BEAM_UNTIL.isEmpty()) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers =
                mc.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(TYPE);
        boolean drew = false;
        List<? extends Player> players = mc.level.players();
        for (Player player : players) {
            if (!player.isAlive() || player.isSpectator()
                    || !(player.getMainHandItem().getItem()
                            instanceof GunItem gun)
                    || gun.gunClass() == GunItem.GunClass.LIGHTBLADE) {
                continue;
            }
            Double until = BEAM_UNTIL.get(player.getId());
            if (until == null) {
                continue; // fix112: dark until this player fires
            }
            // Full strength, fading over the last quarter second.
            double fade = Math.min(1.0, (until - now) / 5.0);
            boolean local = player == mc.player;
            boolean ads = player.isUsingItem()
                    && player.getUseItem() == player.getMainHandItem();
            if (local && ads) {
                continue; // scope view: prediction line marks the aim
            }
            if (drawBeam(mc, consumer, pose, camera, player, gun,
                    local, ads, partial, fade)) {
                drew = true;
            }
        }
        if (drew) {
            buffers.endBatch(TYPE);
        }
    }

    /** @return true if any geometry was emitted. */
    private static boolean drawBeam(Minecraft mc, VertexConsumer consumer,
                                    PoseStack pose, Vec3 camera,
                                    Player player, GunItem gun,
                                    boolean local, boolean ads,
                                    float partial, double fade) {
        Vec3 eye = player.getEyePosition(partial);
        // Same centre direction the shot uses (circle drift included).
        Vec3 dir = gun.aimDirection(player, ads, false);
        double length = Math.min(gun.range(), MAX_BEAM);
        Vec3 end = eye.add(dir.scale(length));

        // First block hit caps the beam.
        HitResult blockHit = mc.level.clip(new ClipContext(eye, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double hitDist = blockHit.getType() == HitResult.Type.MISS
                ? length : eye.distanceTo(blockHit.getLocation());
        boolean hit = blockHit.getType() != HitResult.Type.MISS;

        // A living entity in front of the block caps it sooner
        // (same pickable/inflate rules as the server hitscan).
        AABB search = new AABB(eye, end).inflate(1.0);
        for (Entity e : mc.level.getEntities(player, search,
                e -> e instanceof LivingEntity && e.isAlive()
                        && e.isPickable())) {
            Optional<Vec3> clip = e.getBoundingBox().inflate(0.3)
                    .clip(eye, end);
            if (clip.isPresent()) {
                double d = eye.distanceTo(clip.get());
                if (d < hitDist) {
                    hitDist = d;
                    hit = true;
                }
            }
        }
        if (hitDist < 0.6) {
            return false; // muzzle against a wall: nothing to draw
        }
        Vec3 target = eye.add(dir.scale(hitDist));

        // Beam origin: under the barrel, offset to the main-hand side
        // and below the eye line, so it visibly comes from the gun
        // (laser sight unit) rather than from the crosshair. First
        // person pushes it further right/down/forward to sit on the
        // held model; ADS (other players) centres it.
        Vec3 up = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = dir.cross(up).normalize();
        Vec3 realUp = right.cross(dir).normalize();
        double side = player.getMainArm() == HumanoidArm.LEFT ? -1.0 : 1.0;
        boolean firstPerson = local
                && mc.options.getCameraType().isFirstPerson();
        double rightOff = (ads ? 0.05 : firstPerson ? 0.30 : 0.24) * side;
        double downOff = ads ? 0.14 : firstPerson ? 0.28 : 0.24;
        double fwdOff = firstPerson ? 0.75 : 0.55;
        Vec3 origin = eye.add(right.scale(rightOff))
                .add(realUp.scale(-downOff))
                .add(dir.scale(fwdOff));
        if (origin.distanceTo(target) < 0.3) {
            return false;
        }

        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        Matrix4f matrix = pose.last().pose();
        // Soft outer glow, then a thin bright core: laser, not tracer.
        rod(consumer, matrix, origin, target, 0.016, 255, 30, 30,
                (int) (70 * fade));
        rod(consumer, matrix, origin, target, 0.006, 255, 45, 45,
                (int) (235 * fade));
        if (hit) {
            // Impact dot, pulled a hair toward the shooter so it does
            // not z-fight the surface it sits on. Size grows slightly
            // with distance so it stays readable downrange.
            Vec3 dot = target.add(dir.scale(-0.03));
            double s = Math.max(0.035, Math.min(0.11, hitDist * 0.004));
            octahedron(consumer, matrix, dot, s * 1.9, 255, 40, 40,
                    (int) (80 * fade));
            octahedron(consumer, matrix, dot, s, 255, 70, 70,
                    (int) (255 * fade));
        }
        pose.popPose();
        return true;
    }

    /** Thin 4-sided prism from {@code p} to {@code q} (half-width
     *  {@code w}), full-bright, tinted by the given colour. */
    private static void rod(VertexConsumer consumer, Matrix4f matrix,
                            Vec3 p, Vec3 q, double w,
                            int r, int g, int b, int a) {
        Vec3 axis = q.subtract(p);
        double len = axis.length();
        if (len < 1.0e-5) {
            return;
        }
        axis = axis.scale(1.0 / len);
        Vec3 up = Math.abs(axis.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 u = axis.cross(up).normalize().scale(w);
        Vec3 v = u.cross(axis).normalize().scale(w);
        Vec3[] lp = new Vec3[4];
        Vec3[] lq = new Vec3[4];
        for (int i = 0; i < 4; i++) {
            Vec3 off = u.scale(i < 2 ? 1 : -1)
                    .add(v.scale(i == 0 || i == 3 ? 1 : -1));
            lp[i] = p.add(off);
            lq[i] = q.add(off);
        }
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            vertex(consumer, matrix, lp[i], r, g, b, a);
            vertex(consumer, matrix, lp[j], r, g, b, a);
            vertex(consumer, matrix, lq[j], r, g, b, a);
            vertex(consumer, matrix, lq[i], r, g, b, a);
        }
    }

    /** Small octahedron (the impact dot): reads as a round glow from
     *  any angle, unlike a flat billboard quad. */
    private static void octahedron(VertexConsumer consumer, Matrix4f matrix,
                                   Vec3 c, double s,
                                   int r, int g, int b, int a) {
        Vec3[] pts = {
            c.add(s, 0, 0), c.add(-s, 0, 0),
            c.add(0, s, 0), c.add(0, -s, 0),
            c.add(0, 0, s), c.add(0, 0, -s)
        };
        int[][] faces = {
            {2, 0, 4}, {2, 4, 1}, {2, 1, 5}, {2, 5, 0},
            {3, 4, 0}, {3, 1, 4}, {3, 5, 1}, {3, 0, 5}
        };
        for (int[] f : faces) {
            // Quads with a repeated last vertex act as triangles.
            vertex(consumer, matrix, pts[f[0]], r, g, b, a);
            vertex(consumer, matrix, pts[f[1]], r, g, b, a);
            vertex(consumer, matrix, pts[f[2]], r, g, b, a);
            vertex(consumer, matrix, pts[f[2]], r, g, b, a);
        }
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix,
                               Vec3 p, int r, int g, int b, int a) {
        consumer.vertex(matrix, (float) p.x, (float) p.y, (float) p.z)
                .color(r, g, b, a)
                .uv(0.5F, 0.5F)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(0xF000F0)
                .normal(0.0F, 1.0F, 0.0F)
                .endVertex();
    }
}
