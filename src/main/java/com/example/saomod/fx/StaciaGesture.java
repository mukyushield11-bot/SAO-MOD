package com.example.saomod.fx;

import com.example.saomod.SaoMod;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/**
 * fix445: ステイシアの窓を開くときの「Sを空中に書く」演出
 * (user reference image-8ba3a48d.png: a glowing blue S traced in
 * the air in front of the player, then the window opens).
 *
 * Server side, no protocol change: OpenStaciaPacket no longer opens
 * the menu immediately. It registers a pending gesture here; over
 * {@link #DURATION_TICKS} ticks the S stroke is drawn with cyan
 * dust particles on a fixed vertical plane in front of where the
 * player stood when they asked (so it hangs in the air instead of
 * following them, and other players see it too), the main hand
 * swings along with the stroke, and only when the S is finished
 * does the menu actually open. The already-written part of the
 * stroke is re-sent every tick (dust particles are short-lived),
 * with a brighter head at the writing tip.
 *
 * The gesture aborts without opening if the player dies, logs
 * out, changes dimension, walks away from the S, or opens some
 * other container while writing. Asking again mid-gesture is
 * ignored (the stroke does not restart).
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID)
public final class StaciaGesture {

    /** Writing time: 16 ticks = 0.8 s, then the window opens. */
    static final int DURATION_TICKS = 16;
    /** How far in front of the player the S hangs. */
    private static final double DISTANCE = 0.9;
    /** Centre height above the feet (chest height, as referenced). */
    private static final double CENTRE_HEIGHT = 1.3;
    /** Stroke samples along the whole S. */
    private static final int SAMPLES = 72;

    private static final DustParticleOptions STROKE =
            new DustParticleOptions(
                    new Vector3f(0.20F, 0.75F, 1.0F), 1.5F);
    private static final DustParticleOptions STROKE_CORE =
            new DustParticleOptions(
                    new Vector3f(0.75F, 0.95F, 1.0F), 0.9F);
    private static final DustParticleOptions TIP =
            new DustParticleOptions(
                    new Vector3f(0.45F, 0.90F, 1.0F), 2.0F);

    /**
     * S stroke as three cubic Beziers in glyph space (x right,
     * y up, roughly 0.55 wide x 1.1 tall), written top-right to
     * bottom-left like a hand-drawn S. Each row is
     * {x0,y0, cx1,cy1, cx2,cy2, x1,y1}.
     */
    private static final double[][] SEGMENTS = {
        { 0.24,  0.42,  0.05,  0.56, -0.28,  0.50, -0.24,  0.25},
        {-0.24,  0.25, -0.20,  0.05,  0.24,  0.02,  0.24, -0.18},
        { 0.24, -0.18,  0.24, -0.42, -0.05, -0.56, -0.26, -0.42},
    };

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private StaciaGesture() {}

    private static final class Pending {
        final ServerPlayer player;
        final ResourceKey<Level> dimension;
        final Vec3 centre;
        final Vec3 right;
        final int startTick;
        final Runnable open;

        Pending(ServerPlayer player, Vec3 centre, Vec3 right,
                int startTick, Runnable open) {
            this.player = player;
            this.dimension = player.level().dimension();
            this.centre = centre;
            this.right = right;
            this.startTick = startTick;
            this.open = open;
        }
    }

    /**
     * Start writing the S for {@code player}; {@code open} runs on
     * the server thread once the stroke is complete (and is not
     * run at all if the gesture aborts).
     */
    public static void begin(ServerPlayer player, Runnable open) {
        if (PENDING.containsKey(player.getUUID())) {
            return;
        }
        // Vertical plane facing the player: forward/right from yaw
        // only, so looking up or down does not tilt the letter.
        double yaw = Math.toRadians(player.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
        Vec3 right = new Vec3(-forward.z, 0.0, forward.x);
        Vec3 centre = player.position()
                .add(forward.scale(DISTANCE))
                .add(0.0, CENTRE_HEIGHT, 0.0);
        int now = player.server.getTickCount();
        PENDING.put(player.getUUID(),
                new Pending(player, centre, right, now, open));
        player.swing(InteractionHand.MAIN_HAND, true);
        player.serverLevel().playSound(null, centre.x, centre.y,
                centre.z, SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 0.35F, 1.5F);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) {
            return;
        }
        int now = event.getServer().getTickCount();
        Iterator<Pending> it = PENDING.values().iterator();
        while (it.hasNext()) {
            Pending pending = it.next();
            ServerPlayer player = pending.player;
            // Abort: logged out (a relog is a new object), dead,
            // dimension hop, or walked away from the letter.
            if (event.getServer().getPlayerList()
                            .getPlayer(player.getUUID()) != player
                    || !player.isAlive()
                    || !player.level().dimension()
                            .equals(pending.dimension)
                    || player.position().distanceToSqr(pending.centre)
                            > 16.0) {
                it.remove();
                continue;
            }
            int elapsed = now - pending.startTick;
            if (elapsed >= DURATION_TICKS) {
                it.remove();
                finish(pending);
                continue;
            }
            draw(pending, (elapsed + 1) / (double) DURATION_TICKS);
            // Keep the hand moving along with the stroke.
            if (elapsed == 6 || elapsed == 12) {
                player.swing(InteractionHand.MAIN_HAND, true);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PENDING.clear();
    }

    /** Stroke complete: a small flash, then open the window --
     *  unless another container was opened while writing. */
    private static void finish(Pending pending) {
        ServerPlayer player = pending.player;
        draw(pending, 1.0);
        ServerLevel level = player.serverLevel();
        Vec3 c = pending.centre;
        level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z,
                14, 0.28, 0.5, 0.28, 0.02);
        level.playSound(null, c.x, c.y, c.z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                0.5F, 2.0F);
        if (player.containerMenu == player.inventoryMenu) {
            pending.open.run();
        }
    }

    /** Draw the stroke up to {@code progress} (0..1). */
    private static void draw(Pending pending, double progress) {
        ServerLevel level = pending.player.serverLevel();
        int written = Math.max(1,
                (int) Math.round(progress * SAMPLES));
        for (int i = 0; i <= written; i++) {
            // Re-send the written part sparsely so the whole
            // letter stays visible; the fresh tip is drawn dense.
            boolean tip = i > written - 6;
            if (!tip && i % 2 != 0) {
                continue;
            }
            Vec3 at = point(pending, i / (double) SAMPLES);
            level.sendParticles(tip ? TIP : STROKE,
                    at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            if (i % 3 == 0) {
                level.sendParticles(STROKE_CORE,
                        at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        // Bright writing tip with a faint sparkle.
        Vec3 tip = point(pending, progress);
        level.sendParticles(ParticleTypes.END_ROD,
                tip.x, tip.y, tip.z, 1, 0.02, 0.02, 0.02, 0.0);
    }

    /** Glyph-space point at {@code t} (0..1), placed in the world. */
    private static Vec3 point(Pending pending, double t) {
        double scaled = Math.max(0.0, Math.min(1.0, t))
                * SEGMENTS.length;
        int segment = Math.min(SEGMENTS.length - 1, (int) scaled);
        double u = scaled - segment;
        double[] s = SEGMENTS[segment];
        double v = 1.0 - u;
        double x = v * v * v * s[0] + 3 * v * v * u * s[2]
                + 3 * v * u * u * s[4] + u * u * u * s[6];
        double y = v * v * v * s[1] + 3 * v * v * u * s[3]
                + 3 * v * u * u * s[5] + u * u * u * s[7];
        return pending.centre
                .add(pending.right.scale(x))
                .add(0.0, y, 0.0);
    }
}
