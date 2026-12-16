package com.example.saomod.magic;

import com.example.saomod.SaoMod;
import com.example.saomod.race.FairyRace;
import com.example.saomod.client.FairyWingLayer;
import com.example.saomod.world.WorldKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client-side controller for empty-hand ALO rune-picking magic:
 * - Empty main hand right-click: summon 10 floating golden runes around avatar.
 * - Look at a floating golden rune + left-click: fix it in vermilion (up to 10 chars).
 * - With >= 1 rune fixed, right-click: start chant & cast.
 * - Sprint (dash): cancel picking or chanting.
 * - No pick for 8 seconds: auto-cancel (reset by every pick), so
 *   the ring never blocks doors/chests indefinitely. Right-click
 *   with nothing fixed closes it; right-clicking a door/container
 *   closes it and lets the vanilla interaction through.
 * - While the ring is open or chanting, left-click never attacks
 *   or breaks blocks (picking only); the server enforces this too.
 * - World gate (WorldKind): no ring in GGO, Aincrad 1-75, or the
 *   Underworld before its final stage; MP bar follows the gate.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT)
public final class AloMagicClient {

    public static final double RING_RADIUS = 1.55;
    public static final double RING_HEIGHT = 1.25;
    public static final int IDLE_TIMEOUT_TICKS = 160; // 8 seconds without a pick
    private static final double PICK_COS_THRESHOLD = Math.cos(Math.toRadians(15.0));

    public static final class RemoteChant {
        public boolean ringOpen;
        public boolean casting;
        public int totalTicks;
        public int elapsedTicks;
        public int[] fixedRunes = new int[0];
        public long lastUpdateTick;
    }

    private static int mp = 100;
    private static int maxMp = 100;
    /** Server-synced world gate (covers the UW unlock flag). */
    private static boolean serverMagicAllowed = true;
    private static String lastDimension = "";
    private static final int[] mastery = new int[AloElement.values().length];

    private static boolean localRingOpen = false;
    private static boolean localCasting = false;
    private static int localChantTotal = 0;
    private static int localChantElapsed = 0;
    private static int ringIdleTicks = 0;
    private static final List<Integer> localFixed = new ArrayList<>();
    private static int hoveredRune = -1;
    private static float ringYawAnchor = 0.0F;

    private static final Map<UUID, RemoteChant> REMOTE = new HashMap<>();

    private AloMagicClient() {}

    /** Hook called reflectively by Arc Strike Skin.java for the chanting hand pose. */
    public static boolean isChanting(Player player) {
        if (player == null) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && player.getUUID().equals(mc.player.getUUID())) {
            return localRingOpen || localCasting;
        }
        RemoteChant rc = REMOTE.get(player.getUUID());
        return rc != null && (rc.ringOpen || rc.casting);
    }

    static boolean isLocalRingOpen() {
        return localRingOpen;
    }

    static boolean isLocalCasting() {
        return localCasting;
    }

    static int hoveredRune() {
        return hoveredRune;
    }

    static float ringYawAnchor() {
        return ringYawAnchor;
    }

    static List<Integer> localFixed() {
        return localFixed;
    }

    static Map<UUID, RemoteChant> remoteStates() {
        return REMOTE;
    }

    static void applySync(AloMagicNetwork.SyncPacket p) {
        mp = p.mp();
        maxMp = Math.max(1, p.maxMp());
        serverMagicAllowed = p.magicAllowed();
        System.arraycopy(p.mastery(), 0, mastery, 0, Math.min(p.mastery().length, mastery.length));
    }

    static void applyBroadcast(AloMagicNetwork.ChantBroadcastPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && p.playerId().equals(mc.player.getUUID())) {
            localCasting = p.casting();
            localChantTotal = p.chantTicksTotal();
            localChantElapsed = p.chantTicksElapsed();
            if (!p.ringOpen() && !p.casting()) {
                localRingOpen = false;
                ringIdleTicks = 0;
                localFixed.clear();
            }
        }
        if (!p.ringOpen() && !p.casting()) {
            REMOTE.remove(p.playerId());
            return;
        }
        RemoteChant rc = REMOTE.computeIfAbsent(p.playerId(), k -> new RemoteChant());
        rc.ringOpen = p.ringOpen();
        rc.casting = p.casting();
        rc.totalTicks = p.chantTicksTotal();
        rc.elapsedTicks = p.chantTicksElapsed();
        rc.fixedRunes = p.fixedRunes();
        rc.lastUpdateTick = mc.level != null ? mc.level.getGameTime() : 0L;
    }

    /** World position of the i-th floating golden rune around the player. */
    public static Vec3 runeWorldPos(Player player, int index, float yawAnchorDeg) {
        AloRune[] all = AloRune.values();
        double frac = (index - (all.length - 1) * 0.5) / ((all.length - 1) * 0.5);
        double angleDeg = yawAnchorDeg + frac * 115.0;
        double rad = Math.toRadians(angleDeg);
        double x = player.getX() - Math.sin(rad) * RING_RADIUS;
        double z = player.getZ() + Math.cos(rad) * RING_RADIUS;
        double bob = Math.sin((player.tickCount + index * 3) * 0.14) * 0.06;
        double y = player.getY() + RING_HEIGHT + (index % 2 == 0 ? 0.16 : -0.14) + bob;
        return new Vec3(x, y, z);
    }

    private static int[] toArray(List<Integer> list) {
        int[] arr = new int[list.size()];
        for (int i = 0; i < list.size(); i++) {
            arr[i] = list.get(i);
        }
        return arr;
    }

    /** Local world gate: dimension/floor from the client level,
     *  plus the server-synced flag for the UW final-stage unlock. */
    static boolean magicAllowedHere(Player player) {
        // UW unlock lives in server persistent data (unsynced on
        // the client), so there the server-synced flag decides.
        if (WorldKind.of(player) == WorldKind.UNDERWORLD) {
            return serverMagicAllowed;
        }
        return WorldKind.magicAllowed(player) && serverMagicAllowed;
    }

    private static FairyRace localRace(Player player) {
        // fix504: synced race state, not server PersistentData
        // (RaceManager.raceOf reads unsynced data on the client).
        return FairyWingLayer.raceOf(player.getUUID());
    }

    /** Door/container/etc. the player is aiming at, if any. */
    private static boolean aimingAtInteractable(Minecraft mc) {
        if (!(mc.hitResult instanceof BlockHitResult hit) || mc.level == null) {
            return false;
        }
        BlockState state = mc.level.getBlockState(hit.getBlockPos());
        return state.getMenuProvider(mc.level, hit.getBlockPos()) != null
                || state.getBlock() instanceof DoorBlock
                || state.getBlock() instanceof TrapDoorBlock
                || state.getBlock() instanceof FenceGateBlock
                || state.getBlock() instanceof ButtonBlock
                || state.getBlock() instanceof LeverBlock
                || state.getBlock() instanceof BedBlock;
    }

    private static void sendRingPreview() {
        AloMagicNetwork.CHANNEL.sendToServer(
                new AloMagicNetwork.RingUpdatePacket(localRingOpen, toArray(localFixed)));
    }

    private static void cancelLocal(Player player, boolean playSound) {
        localRingOpen = false;
        localCasting = false;
        ringIdleTicks = 0;
        localFixed.clear();
        hoveredRune = -1;
        AloMagicNetwork.CHANNEL.sendToServer(new AloMagicNetwork.CancelCastPacket());
        if (playSound && player != null) {
            player.playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 0.6F, 0.8F);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) {
            localRingOpen = false;
            localCasting = false;
            ringIdleTicks = 0;
            localFixed.clear();
            REMOTE.clear();
            return;
        }

        String dimension = player.level().dimension().location().toString();
        if (!dimension.equals(lastDimension)) {
            lastDimension = dimension;
            if (localRingOpen || localCasting) {
                cancelLocal(player, false);
                return;
            }
        }

        // Dash cancels; also cancel on equip / death / screen open /
        // leaving a magic-allowed world or floor.
        if ((localRingOpen || localCasting)
                && (player.isSprinting() || !player.isAlive() || player.isSpectator()
                || !player.getMainHandItem().isEmpty() || mc.screen != null
                || !magicAllowedHere(player))) {
            cancelLocal(player, player.isSprinting());
            return;
        }

        // Idle timeout: reset by every pick, so a ring with fixed
        // runes also closes instead of blocking doors/chests.
        if (localRingOpen) {
            ringIdleTicks++;
            if (ringIdleTicks >= IDLE_TIMEOUT_TICKS) {
                cancelLocal(player, true);
                return;
            }
        } else {
            ringIdleTicks = 0;
        }

        if (localCasting && localChantElapsed < localChantTotal) {
            localChantElapsed++;
        }
        for (RemoteChant rc : REMOTE.values()) {
            if (rc.casting && rc.elapsedTicks < rc.totalTicks) {
                rc.elapsedTicks++;
            }
        }
        if (localRingOpen) {
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle().normalize();
            int best = -1;
            double bestDot = PICK_COS_THRESHOLD;
            AloRune[] all = AloRune.values();
            for (int i = 0; i < all.length; i++) {
                Vec3 pos = runeWorldPos(player, i, ringYawAnchor);
                double dot = pos.subtract(eye).normalize().dot(look);
                if (dot > bestDot) {
                    bestDot = dot;
                    best = i;
                }
            }
            hoveredRune = best;
        } else {
            hoveredRune = -1;
        }
    }

    @SubscribeEvent
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.screen != null || !player.isAlive() || player.isSpectator()) {
            return;
        }

        // Right-click handling (main hand pass only)
        if (event.isUseItem() && event.getHand() == InteractionHand.MAIN_HAND) {
            if (localCasting) {
                // While chanting, right-click does not cancel (dash cancels)
                event.setSwingHand(false);
                event.setCanceled(true);
                return;
            }
            if (localRingOpen) {
                if (localFixed.isEmpty() || aimingAtInteractable(mc)) {
                    // Close the ring and let the vanilla interaction
                    // through (door/chest opens on the same click).
                    // With nothing fixed, right-click is just "close".
                    cancelLocal(player, false);
                    return;
                }
                event.setSwingHand(false);
                event.setCanceled(true);
                if (!localFixed.isEmpty()) {
                    // Right-click with >= 1 vermilion rune fixed -> start chant & cast
                    int[] committed = toArray(localFixed);
                    localRingOpen = false;
                    localCasting = true;
                    ringIdleTicks = 0;
                    FairyRace race = localRace(player);
                    AloElement el = AloMagicManager.resolvePrimaryElement(committed, race);
                    localChantTotal = AloMagicManager.estimateChantTicks(committed.length, el.isFavoredBy(race));
                    localChantElapsed = 0;
                    AloMagicNetwork.CHANNEL.sendToServer(new AloMagicNetwork.StartCastPacket(committed));
                    player.playSound(SoundEvents.ENCHANTMENT_TABLE_USE, 0.9F, 1.25F);
                }
                return;
            }
            // Empty main hand right-click (not clicking a block/entity) = open golden rune ring
            if (player.getMainHandItem().isEmpty()
                    && !player.isSprinting()
                    && magicAllowedHere(player)
                    && (mc.hitResult == null || mc.hitResult.getType() == HitResult.Type.MISS)) {
                event.setSwingHand(false);
                event.setCanceled(true);
                localRingOpen = true;
                ringIdleTicks = 0;
                localFixed.clear();
                ringYawAnchor = player.getYRot();
                sendRingPreview();
                player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.35F);
                return;
            }
        }

        // Plain swing: ask the server to cut homing projectiles /
        // Searcher familiars (Spell Blast hook). LeftClickEmpty is
        // client-only, so this needs a packet in multiplayer.
        if (event.isAttack() && !localRingOpen && !localCasting) {
            AloMagicNetwork.CHANNEL.sendToServer(
                    new AloMagicNetwork.SwingPacket());
        }

        // Left-click while chanting: never attack / break blocks.
        if (event.isAttack() && localCasting) {
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        }

        // Left-click while the ring is open: fix hovered rune only.
        if (event.isAttack() && localRingOpen) {
            event.setSwingHand(false);
            event.setCanceled(true);
            if (hoveredRune >= 0 && localFixed.size() < AloMagicManager.MAX_RUNES) {
                localFixed.add(hoveredRune);
                ringIdleTicks = 0;
                sendRingPreview();
                float pitch = 1.0F + localFixed.size() * 0.08F;
                player.playSound(SoundEvents.AMETHYST_CLUSTER_HIT, 0.85F, pitch);
            }
        }
    }

    @SubscribeEvent
    public static void onRenderOverlay(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.options.hideGui) {
            return;
        }
        FairyRace race = localRace(player);
        // MP bar where magic is usable, or while fairy wings are
        // on (flight drains the same pool) -- not every world.
        FairyWingLayer.WingState wing = FairyWingLayer.stateOf(player.getUUID());
        boolean wingsOn = wing != null && wing.on();
        if (!magicAllowedHere(player) && !wingsOn
                && !localRingOpen && !localCasting) {
            return;
        }
        if (race == null && !player.isCreative() && !localRingOpen && !localCasting) {
            return;
        }

        GuiGraphics g = event.getGuiGraphics();
        Font font = mc.font;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();

        // Compact MP bar (bottom-left above hotbar margin)
        int barX = 12;
        int barY = sh - 24;
        int barW = 92;
        int barH = 7;
        g.fill(barX - 2, barY - 11, barX + barW + 2, barY + barH + 2, 0xA0101620);
        g.drawString(font, "MP " + mp + "/" + maxMp, barX, barY - 9, 0xFFE8C868, true);
        g.fill(barX, barY, barX + barW, barY + barH, 0xFF1D2736);
        int fillW = (int) (barW * Math.max(0.0F, Math.min(1.0F, mp / (float) Math.max(1, maxMp))));
        g.fill(barX, barY, barX + fillW, barY + barH, 0xFF4CC8FF);

        // Picking HUD (bottom centre above hotbar)
        if (localRingOpen) {
            int cx = sw / 2;
            int y = sh - 66;
            int count = localFixed.size();
            StringBuilder vermilion = new StringBuilder();
            for (int ord : localFixed) {
                AloRune r = AloRune.byOrdinal(ord);
                vermilion.append(r.glyph).append("(").append(r.kanji).append(") ");
            }
            String line1 = count == 0
                    ? "金色の文字に照準を合わせて左クリックで朱色固定（最大10文字）"
                    : "固定文字 [" + count + "/10] : " + vermilion;
            int w1 = font.width(line1);
            g.fill(cx - w1 / 2 - 6, y - 4, cx + w1 / 2 + 6, y + 26, 0xB8140C0C);
            g.drawString(font, line1, cx - w1 / 2, y, count == 0 ? 0xFFFFD85A : 0xFFFF6858, true);

            String line2;
            if (count > 0) {
                int[] arr = toArray(localFixed);
                AloElement el = AloMagicManager.resolvePrimaryElement(arr, race);
                boolean fav = el.isFavoredBy(race);
                AloSpell spell0 = AloSpell.resolve(arr, race);
                int cost = Math.max(1, (int) Math.round(
                        AloMagicManager.estimateMpCost(count, fav)
                                * spell0.mpMultiplier));
                float sec = AloMagicManager.estimateChantTicks(count, fav)
                        * spell0.chantMultiplier / 20.0F;
                float rem = Math.max(0.0F, (IDLE_TIMEOUT_TICKS - ringIdleTicks) / 20.0F);
                AloSpell spell = AloSpell.resolve(arr, race);
                line2 = String.format("%s %s[%s] 詠唱%.1f秒 / MP%d | 左クリック:追加 / 右クリック:発動 / ダッシュ:キャンセル（無操作%.0f秒で解除）",
                        spell.displayName,
                        AloMagicManager.tierLabel(count), el.displayName, sec, cost, rem);
            } else {
                float rem = Math.max(0.0F, (IDLE_TIMEOUT_TICKS - ringIdleTicks) / 20.0F);
                String hov = hoveredRune >= 0
                        ? "狙い中: " + AloRune.byOrdinal(hoveredRune).glyph + " (" + AloRune.byOrdinal(hoveredRune).kanji + ") | "
                        : "";
                line2 = String.format("%s残り %.1f秒で自動解除 / ダッシュ:キャンセル", hov, rem);
            }
            int w2 = font.width(line2);
            g.drawString(font, line2, cx - w2 / 2, y + 12, 0xFFE8E0D0, true);
        } else if (localCasting && localChantTotal > 0) {
            int cx = sw / 2;
            int y = sh - 58;
            int pw = 156;
            float prog = Math.min(1.0F, localChantElapsed / (float) localChantTotal);
            g.fill(cx - pw / 2 - 2, y - 12, cx + pw / 2 + 2, y + 10, 0xC01A0C0C);
            String title = "詠唱中... (" + localFixed.size() + "文字 / ダッシュでキャンセル)";
            g.drawString(font, title, cx - font.width(title) / 2, y - 10, 0xFFFF7868, true);
            g.fill(cx - pw / 2, y + 1, cx + pw / 2, y + 7, 0xFF2A1818);
            g.fill(cx - pw / 2, y + 1, cx - pw / 2 + (int) (pw * prog), y + 7, 0xFFFF5A48);
        }
    }
}
