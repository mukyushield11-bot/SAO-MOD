package com.example.saomod.client;

import com.example.saomod.ModItems;
import com.example.saomod.ModSaopItems;
import com.example.saomod.SaoMod;
import com.example.saomod.WeaponCategories;
import com.example.saomod.entity.BossEntity;
import com.example.saomod.item.GunItem;
import com.example.saomod.world.WorldKind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * fix156: ステイシア target indicator, top-left (below the 心意 gauge
 * while that is up). Whatever the crosshair is on -- block, mob or
 * dropped item -- shows as a small purple system window with its icon,
 * CLASS, durability and object level. For blocks the object level is
 * the tool tier needed to break / harvest it (e.g. obsidian =
 * Lv.3, diamond pickaxe or better), read from the vanilla
 * needs_*_tool + mineable_with_* tags, with a can / cannot marker for
 * the tool currently in hand. Entities show HP as durability and a
 * threat level from max HP (bosses highest); dropped items reuse the
 * ステイシアの窓 class tiers （神器 38 / ユニーク 36 / SAO・GGO 24 /
 * item 10). Pure client display: no packets, no protocol change.
 *
 * fix157: layout restyled after the user's ステイシアの窓 reference
 * (image-6912efc7.png): a magenta main card on the left (UNIT ID,
 * big icon, name, pixel waveform), three blue stat boxes stacked
 * vertically in the middle (category / value fraction / label), and
 * three wide panels on the right (CLASS + OBJECT LEVEL / DURABILITY
 * segmented bar / detail lines) -- the same composition as
 * StaciaScreen (fix155), compacted for the HUD.
 *
 * fix170: the whole window is drawn at 0.76x (262x92 -> about
 * 199x70) with translucent panels (about 60% alpha) so it stops
 * covering the view; text and the icon stay opaque and text gets a
 * shadow so it remains readable over bright scenery.
 *
 * fix504: the ステイシア indicator is Underworld-only. Other
 * worlds get their own UI (SAO main / GGO compact, preview-first);
 * the Stacia window's functions are not deleted, they move to
 * each world's UI.
 */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class TargetInfoHud {

    // Purple system-window palette, matching StaciaScreen (fix155).
    private static final int BG_TOP = 0x992A1145;
    private static final int BG_BOTTOM = 0x99140826;
    private static final int FRAME = 0xCCE14FD8;
    private static final int FRAME_DIM = 0xAA8E2FA8;
    private static final int PANEL_DARK = 0x992E0D47;
    private static final int BOX_BLUE = 0x993B2E8F;
    private static final int BOX_EDGE = 0xCC6E5CFF;
    private static final int SLOT_BG = 0x993A1454;
    private static final int TEXT = 0xFFF6E9FF;
    private static final int TEXT_DIM = 0xFFC9A6E8;
    private static final int CYAN = 0xFF35D6F2;
    private static final int GREEN = 0xFF5CF28A;
    private static final int RED = 0xFFFF6B6B;

    // fix157 layout: main card + vertical 3 boxes + right 3 panels.
    private static final int W = 262;
    private static final int H = 92;
    // fix170: on-screen scale (262x92 -> about 199x70).
    private static final float SCALE = 0.76F;
    private static final int CARD_X = 4, CARD_W = 60;
    private static final int BOX_X = 68, BOX_W = 44;
    private static final int RIGHT_X = 116, RIGHT_W = 142;
    private static final int ROW_Y = 4, ROW_H = 26, ROW_GAP = 3;

    private TargetInfoHud() {
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        // fix160: do NOT registerAbove("saomod:incarnation_gauge") here.
        // That overlay is registered by ClientSetup's handler for the
        // same event, and the order in which Forge invokes the two
        // @EventBusSubscriber handlers is not guaranteed (it differs
        // between the dev workspace and the packaged jar). When this
        // handler ran first, registerAbove threw because
        // incarnation_gauge was not registered yet, crashing the game
        // in the common_setup phase. registerAboveAll has no such
        // ordering dependency; the panel is top-left and shifts below
        // the gauge while it is shown, so draw order does not matter.
        event.registerAboveAll("target_info",
                (gui, guiGraphics, partialTick, screenWidth, screenHeight) ->
                        draw(guiGraphics));
    }

    /**
     * One target readout, already resolved to display strings.
     * midTop/midBottom are the middle fraction box (ATK over SPD for
     * items, HP over max HP for mobs, hardness over object Lv for
     * blocks); box3Label/box3Value the bottom blue box.
     */
    private record Info(ItemStack icon, AbstractClientPlayer face,
                        String name, String unitId, String category,
                        String midTop, String midBottom,
                        String box3Label, String box3Value,
                        int classValue, String objectLevel,
                        String durabilityValue, float durabilityFrac,
                        String detail1, String detail2, int detailColor) {
    }

    private static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui
                || mc.screen != null || !mc.player.isAlive()
                || ClientSetup.isAdsActive()
                || !WorldKind.staciaVisible(mc.player)) {
            return;
        }
        Info info = resolve(mc);
        if (info == null) {
            return;
        }
        int x = 8;
        // fix187: under the HP gauge, and under the 心意 gauge
        // (132x30) while that is showing.
        int y = 8 + HpHud.height()
                + (ClientSetup.isIncarnationHudVisible() ? 34 : 0);

        // fix170: shrink the whole window; internal layout unchanged.
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(SCALE, SCALE, 1.0F);

        // Background gradient + faint grid + double magenta frame.
        gradient(g, 0, 0, W, H, BG_TOP, BG_BOTTOM);
        for (int gx = 16; gx < W; gx += 16) {
            g.fill(gx, 3, gx + 1, H - 3, 0x0AE14FD8);
        }
        for (int gy = 16; gy < H; gy += 16) {
            g.fill(3, gy, W - 3, gy + 1, 0x0AE14FD8);
        }
        frame(g, 0, 0, W, H, FRAME_DIM, 1);
        frame(g, 2, 2, W - 4, H - 4, FRAME, 1);

        drawMainCard(g, mc, info, CARD_X, ROW_Y);
        drawMiddleBoxes(g, mc, info, BOX_X, ROW_Y);
        drawRightPanels(g, mc, info, RIGHT_X, ROW_Y);
        g.pose().popPose();
    }

    /** Left magenta card: UNIT ID, big icon, name, waveform. */
    private static void drawMainCard(GuiGraphics g, Minecraft mc,
                                     Info info, int cx, int cy) {
        int cardH = H - ROW_Y * 2;
        gradient(g, cx, cy, CARD_W, cardH, 0x99A81E9E, 0x993A0D54);
        frame(g, cx, cy, CARD_W, cardH, FRAME, 1);
        g.fill(cx, cy, cx + CARD_W, cy + 3, 0x55FFB7F7);
        int center = cx + CARD_W / 2;
        drawCenteredFit(g, mc, "UNIT ID:", center, cy + 4,
                CARD_W - 6, TEXT);
        drawCenteredFit(g, mc, "[" + info.unitId() + "]", center,
                cy + 13, CARD_W - 6, TEXT);

        // Big icon slot, item at 2x / player face.
        int slot = 38;
        int sx = center - slot / 2;
        int sy = cy + 23;
        g.fill(sx - 2, sy - 2, sx + slot + 2, sy + slot + 2,
                0x99B9A8C9);
        frame(g, sx - 2, sy - 2, slot + 4, slot + 4, 0xCCF0E6FF, 1);
        g.fill(sx, sy, sx + slot, sy + slot, SLOT_BG);
        if (info.face() != null) {
            ResourceLocation skin = info.face().getSkinTextureLocation();
            g.blit(skin, sx + 3, sy + 3, 32, 32, 8.0F, 8.0F, 8, 8,
                    64, 64);
            g.blit(skin, sx + 3, sy + 3, 32, 32, 40.0F, 8.0F, 8, 8,
                    64, 64);
        } else if (!info.icon().isEmpty()) {
            g.pose().pushPose();
            g.pose().translate(sx + 3, sy + 3, 0);
            g.pose().scale(2.0F, 2.0F, 1.0F);
            g.renderItem(info.icon(), 0, 0);
            g.pose().popPose();
        } else {
            g.drawString(mc.font, "?", center - 3, sy + 15, TEXT_DIM,
                    false);
        }
        drawCenteredFit(g, mc, info.name(), center, sy + slot + 3,
                CARD_W - 6, TEXT);
        waveform(g, cx + 8, cy + cardH - 9, CARD_W - 16,
                info.unitId().hashCode());
    }

    /** Middle column: category / fraction / label, three blue boxes. */
    private static void drawMiddleBoxes(GuiGraphics g, Minecraft mc,
                                        Info info, int bx, int by) {
        int center = bx + BOX_W / 2;
        // Box 1: category (UNIQUE / OBJECT / BOSS ...).
        statBox(g, bx, by);
        drawCenteredFit(g, mc, info.category(), center,
                by + ROW_H / 2 - 4, BOX_W - 6, TEXT);
        // Box 2: value fraction (ATK/SPD, HP/max, hardness/Lv).
        int y2 = by + ROW_H + ROW_GAP;
        statBox(g, bx, y2);
        drawCenteredFit(g, mc, info.midTop(), center, y2 + 3,
                BOX_W - 6, TEXT);
        g.fill(bx + 8, y2 + 13, bx + BOX_W - 8, y2 + 14, TEXT_DIM);
        drawCenteredFit(g, mc, info.midBottom(), center, y2 + 15,
                BOX_W - 6, TEXT);
        // Box 3: label + value (ATK/SPD ENCH n, TOOL tier, THREAT Lv).
        int y3 = y2 + ROW_H + ROW_GAP;
        statBox(g, bx, y3);
        drawCenteredFit(g, mc, info.box3Label(), center, y3 + 3,
                BOX_W - 6, TEXT_DIM);
        drawCenteredFit(g, mc, info.box3Value(), center, y3 + 14,
                BOX_W - 6, TEXT);
    }

    /** Right column: CLASS / DURABILITY / detail panels. */
    private static void drawRightPanels(GuiGraphics g, Minecraft mc,
                                        Info info, int rx, int ry) {
        // Panel 1: CLASS + OBJECT LEVEL / AUTHORITY.
        panel(g, rx, ry);
        g.drawString(mc.font, "CLASS", rx + 6, ry + 3, TEXT, true);
        drawRightFit(g, mc,
                "[ OBJECT LEVEL: " + info.objectLevel() + " ]",
                rx + RIGHT_W - 8, ry + 3, RIGHT_W - 44, TEXT_DIM);
        g.drawString(mc.font, "[ CLASS: " + info.classValue() + " ]",
                rx + 6, ry + 14, TEXT, true);
        drawRightFit(g, mc, "[ AUTHORITY: " + info.classValue() + " ]",
                rx + RIGHT_W - 8, ry + 14, RIGHT_W - 74, TEXT_DIM);

        // Panel 2: DURABILITY value + segmented magenta-to-cyan bar.
        int y2 = ry + ROW_H + ROW_GAP;
        panel(g, rx, y2);
        g.drawString(mc.font, "DURABILITY", rx + 6, y2 + 3, TEXT, true);
        drawRightFit(g, mc, info.durabilityValue(), rx + RIGHT_W - 8,
                y2 + 3, RIGHT_W - 70, TEXT);
        durabilityBar(g, rx + 6, y2 + 16, RIGHT_W - 16,
                info.durabilityFrac());

        // Panel 3: detail lines (name / object level + can-harvest).
        int y3 = y2 + ROW_H + ROW_GAP;
        panel(g, rx, y3);
        drawFit(g, mc, info.detail1(), rx + 6, y3 + 3, RIGHT_W - 16,
                TEXT);
        drawFit(g, mc, info.detail2(), rx + 6, y3 + 14, RIGHT_W - 16,
                info.detailColor());
    }

    private static void statBox(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + BOX_W, y + ROW_H, BOX_BLUE);
        frame(g, x, y, BOX_W, ROW_H, BOX_EDGE, 1);
        g.fill(x, y, x + 12, y + 3, BOX_EDGE); // folder tab
    }

    private static void panel(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + RIGHT_W, y + ROW_H, PANEL_DARK);
        frame(g, x, y, RIGHT_W, ROW_H, FRAME, 1);
        g.fill(x, y, x + 12, y + 3, FRAME); // folder tab
        // Film-strip ticks on the right edge, like the reference.
        for (int ty = y + 4; ty < y + ROW_H - 3; ty += 6) {
            g.fill(x + RIGHT_W - 6, ty, x + RIGHT_W - 3, ty + 3,
                    FRAME_DIM);
        }
    }

    /** Segmented magenta-to-cyan durability bar (StaciaScreen style). */
    private static void durabilityBar(GuiGraphics g, int x, int y, int w,
                                      float fracIn) {
        float frac = Math.max(0.0F, Math.min(1.0F, fracIn));
        int segments = 16;
        int segW = w / segments;
        for (int i = 0; i < segments; i++) {
            int sx = x + i * segW;
            boolean filled = (i + 0.5F) / segments <= frac;
            int color = filled
                    ? lerpColor(FRAME, CYAN, (float) i / (segments - 1))
                    : 0x444A1668;
            g.fill(sx + 1, y, sx + segW - 1, y + 5, color);
            g.fill(sx + segW / 2, y - 2, sx + segW / 2 + 1, y + 7,
                    color);
        }
    }

    /** Pixel waveform on the main card, seeded by the unit id. */
    private static void waveform(GuiGraphics g, int x, int y, int w,
                                 int seedIn) {
        int seed = seedIn;
        int mid = y + 4;
        for (int i = 0; i < w / 3; i++) {
            seed = seed * 1103515245 + 12345;
            int amp = ((seed >>> 16) % 5) - 2;
            int px = x + i * 3;
            g.fill(px, mid + amp, px + 2, mid + amp + 2, 0xCCE8D8FF);
            if (i % 4 == 0) {
                g.fill(px, mid, px + 2, mid + 2, 0x66E8D8FF);
            }
        }
    }

    // ---- text helpers (shrink-to-fit so long names never overflow) --

    private static void drawCenteredFit(GuiGraphics g, Minecraft mc,
                                        String text, int cx, int y,
                                        int maxW, int color) {
        int width = mc.font.width(text);
        if (width <= maxW) {
            g.drawString(mc.font, text, cx - width / 2, y, color, true);
            return;
        }
        float scale = (float) maxW / width;
        g.pose().pushPose();
        g.pose().translate(cx, y + (9.0F - 9.0F * scale) / 2.0F, 0);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(mc.font, text, -width / 2, 0, color, true);
        g.pose().popPose();
    }

    private static void drawRightFit(GuiGraphics g, Minecraft mc,
                                     String text, int rightX, int y,
                                     int maxW, int color) {
        int width = mc.font.width(text);
        if (width <= maxW) {
            g.drawString(mc.font, text, rightX - width, y, color, true);
            return;
        }
        float scale = (float) maxW / width;
        g.pose().pushPose();
        g.pose().translate(rightX, y + (9.0F - 9.0F * scale) / 2.0F, 0);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(mc.font, text, -width, 0, color, true);
        g.pose().popPose();
    }

    private static void drawFit(GuiGraphics g, Minecraft mc, String text,
                                int x, int y, int maxW, int color) {
        if (mc.font.width(text) > maxW) {
            text = mc.font.plainSubstrByWidth(text, maxW - 8) + "…";
        }
        g.drawString(mc.font, text, x, y, color, true);
    }

    private static void gradient(GuiGraphics g, int x, int y, int w, int h,
                                 int top, int bottom) {
        for (int i = 0; i < h; i++) {
            g.fill(x, y + i, x + w, y + i + 1,
                    lerpColor(top, bottom,
                            h <= 1 ? 0 : (float) i / (h - 1)));
        }
    }

    private static int lerpColor(int a, int b, float t) {
        int alpha = (int) (((a >>> 24) & 0xFF)
                + (((b >>> 24) & 0xFF) - ((a >>> 24) & 0xFF)) * t);
        int r = (int) (((a >> 16) & 0xFF)
                + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int gg = (int) (((a >> 8) & 0xFF)
                + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bb = (int) ((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (alpha << 24) | (r << 16) | (gg << 8) | bb;
    }

    private static void frame(GuiGraphics g, int x, int y, int w, int h,
                              int color, int t) {
        g.fill(x, y, x + w, y + t, color);
        g.fill(x, y + h - t, x + w, y + h, color);
        g.fill(x, y, x + t, y + h, color);
        g.fill(x + w - t, y, x + w, y + h, color);
    }

    private static Info resolve(Minecraft mc) {
        HitResult hit = mc.hitResult;
        if (hit == null || hit.getType() == HitResult.Type.MISS) {
            return null;
        }
        if (hit instanceof BlockHitResult blockHit) {
            return blockInfo(mc, blockHit.getBlockPos());
        }
        if (hit instanceof EntityHitResult entityHit) {
            Entity entity = entityHit.getEntity();
            if (entity == mc.player || !entity.isAlive()) {
                return null;
            }
            return entityInfo(entity);
        }
        return null;
    }

    /** Deterministic pseudo unit id from a registry name (fix155). */
    private static String unitId(ResourceLocation id) {
        int hash = id == null ? 0 : id.toString().hashCode();
        String digits = Integer.toString(Math.abs(hash % 100000000));
        return "FBR" + "0".repeat(Math.max(0, 8 - digits.length()))
                + digits;
    }

    // ---- blocks -----------------------------------------------------

    private static Info blockInfo(Minecraft mc, BlockPos pos) {
        BlockState state = mc.level.getBlockState(pos);
        if (state.isAir()) {
            return null;
        }
        ItemStack icon = new ItemStack(state.getBlock().asItem());
        if (icon.is(Items.AIR)) {
            icon = state.is(Blocks.WATER) ? new ItemStack(Items.WATER_BUCKET)
                    : state.is(Blocks.LAVA)
                            ? new ItemStack(Items.LAVA_BUCKET)
                            : ItemStack.EMPTY;
        }
        float hardness = state.getDestroySpeed(mc.level, pos);
        // fix203: dungeon structure counts as 破壊不可 too.
        boolean unbreakable = hardness < 0.0F
                || com.example.saomod.ImmortalObject.isImmortal(
                        mc.level, pos, state);

        // Object level = required tool tier (vanilla tags). Obsidian
        // carries needs_diamond_tool + mineable_with_pickaxe -> Lv.3.
        int level;
        String tierName;
        if (unbreakable) {
            level = -1;
            tierName = "破壊不可";
        } else if (state.is(BlockTags.NEEDS_DIAMOND_TOOL)) {
            level = 3;
            tierName = "ダイヤ以上";
        } else if (state.is(BlockTags.NEEDS_IRON_TOOL)) {
            level = 2;
            tierName = "鉄以上";
        } else if (state.is(BlockTags.NEEDS_STONE_TOOL)) {
            level = 1;
            tierName = "石以上";
        } else if (state.requiresCorrectToolForDrops()) {
            level = 0;
            tierName = "木以上";
        } else {
            level = 0;
            tierName = "素手可";
        }
        String tool = state.is(BlockTags.MINEABLE_WITH_PICKAXE) ? "ツルハシ"
                : state.is(BlockTags.MINEABLE_WITH_AXE) ? "斧"
                : state.is(BlockTags.MINEABLE_WITH_SHOVEL) ? "シャベル"
                : state.is(BlockTags.MINEABLE_WITH_HOE) ? "クワ"
                : "";
        int classValue = switch (level) {
            case 3 -> 38;
            case 2 -> 26;
            case 1 -> 18;
            case -1 -> 40;
            default -> 10;
        };
        boolean canHarvest = !unbreakable
                && (!state.requiresCorrectToolForDrops()
                        || mc.player.getMainHandItem()
                                .isCorrectToolForDrops(state)
                        || mc.player.isCreative());
        String name = state.getBlock().getName().getString();
        String objectLine = unbreakable
                ? "破壊不可"
                : "Lv." + level + " " + tierName
                        + (tool.isEmpty() ? "" : tool)
                        + (state.requiresCorrectToolForDrops()
                                ? (canHarvest ? " ●可" : " ●不可") : "");
        // Log-ish scale so dirt (0.5) and obsidian (50) both read.
        float frac = unbreakable ? 1.0F
                : (float) Math.min(1.0,
                        Math.log1p(Math.max(0.0F, hardness))
                                / Math.log1p(50.0));
        return new Info(icon, null, name,
                unitId(ForgeRegistries.BLOCKS.getKey(state.getBlock())),
                "OBJECT",
                unbreakable ? "∞" : trim(hardness),
                level < 0 ? "Lv.-" : "Lv." + level,
                "TOOL", tierName,
                classValue,
                level < 0 ? "-" : Integer.toString(level),
                unbreakable ? "∞" : trim(hardness), frac,
                name, objectLine,
                unbreakable ? RED : canHarvest ? GREEN : TEXT);
    }

    // ---- entities ---------------------------------------------------

    private static Info entityInfo(Entity entity) {
        if (entity instanceof ItemEntity itemEntity) {
            ItemStack stack = itemEntity.getItem();
            int classValue = itemClassValue(stack);
            int objectLevel = classValue
                    + stack.getEnchantmentTags().size() * 2;
            String name = stack.getHoverName().getString()
                    + (stack.getCount() > 1
                            ? " ×" + stack.getCount() : "");
            double atk = stack.getItem() instanceof GunItem gun
                    ? gun.gunDamage()
                    : attribute(stack, Attributes.ATTACK_DAMAGE);
            double spd = 4.0 + attribute(stack, Attributes.ATTACK_SPEED);
            float frac = stack.isDamageableItem()
                    ? 1.0F - (float) stack.getDamageValue()
                            / stack.getMaxDamage()
                    : 1.0F;
            return new Info(stack, null, name,
                    unitId(ForgeRegistries.ITEMS.getKey(stack.getItem())),
                    itemCategory(stack),
                    atk > 0 ? trim((float) atk) : "-",
                    atk > 0 ? trim((float) spd) : "-",
                    "ATK/SPD",
                    "ENCH " + stack.getEnchantmentTags().size(),
                    classValue, Integer.toString(objectLevel),
                    stack.isDamageableItem()
                            ? (stack.getMaxDamage()
                                    - stack.getDamageValue())
                                    + " / " + stack.getMaxDamage()
                            : "∞",
                    frac,
                    name,
                    categoryDetail(stack) + " / Lv." + objectLevel,
                    TEXT);
        }

        ItemStack icon = entityIcon(entity);
        AbstractClientPlayer face = entity instanceof AbstractClientPlayer p
                ? p : null;
        boolean boss = entity instanceof BossEntity;
        MobCategory category = entity.getType().getCategory();
        String classLabel = boss ? "BOSS"
                : entity instanceof Player ? "PLAYER"
                : switch (category) {
                    case MONSTER -> "MONSTER";
                    case CREATURE, WATER_CREATURE, UNDERGROUND_WATER_CREATURE,
                            AXOLOTLS, WATER_AMBIENT, AMBIENT -> "CREATURE";
                    default -> "OBJECT";
                };
        int classValue = boss ? 38
                : entity instanceof Player ? 24
                : category == MobCategory.MONSTER ? 24 : 10;
        String name = entity.getDisplayName().getString();

        String midTop;
        String midBottom;
        String durabilityValue;
        float frac;
        int objectLevel;
        if (entity instanceof LivingEntity living) {
            float hp = Math.max(0.0F, living.getHealth());
            float max = Math.max(1.0F, living.getMaxHealth());
            midTop = trim(hp);
            midBottom = trim(max);
            durabilityValue = trim(hp) + " / " + trim(max);
            frac = hp / max;
            objectLevel = boss ? 6
                    : max > 300 ? 6
                    : max > 100 ? 5
                    : max > 40 ? 4
                    : max > 20 ? 3
                    : max > 10 ? 2 : 1;
        } else {
            midTop = "-";
            midBottom = "-";
            durabilityValue = "- / -";
            frac = 1.0F;
            objectLevel = 1;
        }
        return new Info(icon, face, name,
                unitId(ForgeRegistries.ENTITY_TYPES.getKey(entity.getType())),
                classLabel, midTop, midBottom,
                "THREAT", "Lv." + objectLevel,
                classValue, Integer.toString(objectLevel),
                durabilityValue, frac,
                name,
                (boss ? "ボス" : classLabel) + " / Lv." + objectLevel,
                TEXT);
    }

    /** Spawn-egg icon for mobs (boss eggs included), same-name item
     *  for vehicles etc., empty when neither exists. */
    private static ItemStack entityIcon(Entity entity) {
        SpawnEggItem egg = SpawnEggItem.byId(entity.getType());
        if (egg != null) {
            return new ItemStack(egg);
        }
        ResourceLocation typeId =
                ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (typeId != null) {
            Item eggItem = ForgeRegistries.ITEMS.getValue(
                    new ResourceLocation(typeId.getNamespace(),
                            typeId.getPath() + "_spawn_egg"));
            if (eggItem != null && eggItem != Items.AIR) {
                return new ItemStack(eggItem);
            }
            Item sameName = ForgeRegistries.ITEMS.getValue(typeId);
            if (sameName != null && sameName != Items.AIR) {
                return new ItemStack(sameName);
            }
        }
        return ItemStack.EMPTY;
    }

    // ---- dropped-item class tiers (same as StaciaScreen fix155) -----

    private static String itemCategory(ItemStack stack) {
        if (WeaponCategories.isUniqueItem(stack)) {
            return "UNIQUE";
        }
        if (WeaponCategories.isShinkiNoGlow(stack)
                || stack.is(ModItems.RADIANT_LIGHT.get())) {
            return "SHINKI";
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id != null && ModSaopItems.CATEGORY.containsKey(id.getPath())) {
            return "SAO";
        }
        if (stack.getItem() instanceof GunItem) {
            return "GGO";
        }
        return "ITEM";
    }

    private static String categoryDetail(ItemStack stack) {
        return switch (itemCategory(stack)) {
            case "UNIQUE" -> "ユニークアイテム";
            case "SHINKI" -> "神器シリーズ";
            case "SAO" -> "SAOシリーズ";
            case "GGO" -> "GGOシリーズ";
            default -> "アイテム";
        };
    }

    private static int itemClassValue(ItemStack stack) {
        return switch (itemCategory(stack)) {
            case "SHINKI" -> 38;
            case "UNIQUE" -> 36;
            case "SAO", "GGO" -> 24;
            default -> 10;
        };
    }

    /** Main-hand attribute modifier sum (StaciaScreen fix155). */
    private static double attribute(ItemStack stack, Attribute attribute) {
        double total = 0;
        for (AttributeModifier m : stack
                .getAttributeModifiers(EquipmentSlot.MAINHAND)
                .get(attribute)) {
            if (m.getOperation() == AttributeModifier.Operation.ADDITION) {
                total += m.getAmount();
            }
        }
        return total;
    }

    private static String trim(float v) {
        return v == Math.floor(v) ? Integer.toString((int) v)
                : String.format("%.1f", v);
    }
}
