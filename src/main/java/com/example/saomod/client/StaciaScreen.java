package com.example.saomod.client;

import com.example.saomod.ModItems;
import com.example.saomod.ModSaopItems;
import com.example.saomod.WeaponCategories;
import com.example.saomod.equipment.EquipmentData;
import com.example.saomod.item.AbilityBowItem;
import com.example.saomod.item.AbilitySwordItem;
import com.example.saomod.item.BlueRoseSwordItem;
import com.example.saomod.item.GunItem;
import com.example.saomod.item.RedRoseSwordItem;
import com.example.saomod.item.SilvaryEternityItem;
import com.example.saomod.ability.SkillTree;
import com.example.saomod.ability.SwordSkill;
import com.example.saomod.menu.StaciaMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * fix22 ステイシアの窓 screen; fix155 restyled after the user's
 * reference image (image-27ed5cd3.png): a purple STACIA SYSTEM
 * WINDOW with a magenta frame, a left UNIT card holding the
 * inspection slot, blue stat boxes in the middle, and CLASS /
 * DURABILITY / detail panels on the right. Drawn entirely in code
 * (no texture). The player inventory sits along the bottom.
 * Details are the vanilla tooltip lines plus MOD-specific info
 * (gun stats / ammo, SAOP category, arts, rose counters),
 * mouse-wheel scrollable in the lower right panel.
 */
public class StaciaScreen extends AbstractContainerScreen<StaciaMenu> {

    // Purple system-window palette (reference image).
    private static final int BG_TOP = 0xF22A1145;
    private static final int BG_BOTTOM = 0xF2140826;
    private static final int FRAME = 0xFFE14FD8;
    private static final int FRAME_DIM = 0xFF8E2FA8;
    private static final int PANEL = 0xD84A1668;
    private static final int PANEL_DARK = 0xD82E0D47;
    private static final int BOX_BLUE = 0xD83B2E8F;
    private static final int BOX_EDGE = 0xFF6E5CFF;
    private static final int SLOT_BG = 0xC83A1454;
    private static final int TEXT = 0xFFF6E9FF;
    private static final int TEXT_DIM = 0xFFC9A6E8;
    private static final int CYAN = 0xFF35D6F2;

    private int scrollLines;
    // fix182: SKILL page (skill tree / motion-slot sets / uniques).
    private boolean skillPage;
    // fix189: SAO menu スキル entry opens straight onto the SKILL page.
    private static boolean openSkillPageNext;

    public static void requestSkillPage() {
        openSkillPageNext = true;
    }
    private SkillTree.MotionSlot selectedSlot = SkillTree.MotionSlot.NORMAL;
    private SwordSkill.Category selectedCategory =
            SwordSkill.Category.ONE_HAND_SWORD;
    private int skillScroll;
    // fix205/fix207: スキルPT UI moved to the SAO menu
    // (Profile > Skills); this window only keeps the sword-skill
    // tree / motion-slot sets.
    // fix198: no SKILL / GGO icons in this window any more (they
    // live in the SAO menu). These coords are only the ITEM back
    // button shown on the SKILL page, which the menu opens onto.
    private static final int SKILL_BTN_X = 14, SKILL_BTN_Y = 8;
    private static final int SKILL_BTN_W = 34, SKILL_BTN_H = 22;
    private static final int SLOT_PANEL_X = 14, SLOT_PANEL_Y = 38;
    private static final int SLOT_PANEL_W = 150;
    private static final int SLOT_ROW_Y = 54, SLOT_ROW_H = 16;
    private static final int CLEAR_BTN_Y = 136;
    private static final int UNIQUE_PANEL_Y = 156;
    private static final int UNIQUE_ROW_Y = 172, UNIQUE_ROW_H = 14;
    private static final int LIST_X = 172, LIST_W = 194;
    private static final int TAB_Y = 38, TAB_W = 38, TAB_H = 14;
    private static final int LIST_PANEL_Y = 72;
    private static final int SKILL_ROW_Y = 76, SKILL_ROW_H = 15;
    private static final int SKILL_ROWS_VISIBLE = 10;

    public StaciaScreen(StaciaMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        skillPage = openSkillPageNext;
        openSkillPageNext = false;
        imageWidth = 380;
        imageHeight = 276;
    }

    // ---- layout (relative to leftPos/topPos) ----
    private static final int CARD_X = 14, CARD_Y = 42, CARD_W = 92, CARD_H = 124;
    private static final int BOX_X = 114, BOX_W = 56;
    private static final int RIGHT_X = 178, RIGHT_W = 188;
    private static final int DETAIL_Y = 122, DETAIL_H = 24;
    // fix165: wing panel bottom-left, beside the inventory.
    private static final int WING_X = 14, WING_Y = 172, WING_W = 92, WING_H = 88;
    private static final int WING_BTN_X = WING_X + 10, WING_BTN_Y = WING_Y + 62;
    private static final int WING_BTN_W = 72, WING_BTN_H = 16;
    // fix263/fix266: sword-skill set UI. The strip freed by
    // fix254 holds four motion-slot chips (fix270: 空中と落下は
    // 一つの枠。short label + set/empty
    // only -- no truncated skill names); learned (開放) skills are
    // icons in the empty bottom-right panel, dragged onto a chip.
    private static final int SET_X = 114, SET_Y = 148;
    private static final int SET_W = 252, SET_H = 26;
    private static final int CHIP_W = 60, CHIP_GAP = 2;
    // fix266: learned-skill icon tray, bottom-right empty area
    // (right of the inventory, level with the WINGS panel).
    private static final int TRAY_X = 276, TRAY_Y = 176;
    private static final int TRAY_W = 90, TRAY_H = 88;
    private static final int ICON = 20, ICON_COLS = 4, ICON_ROWS = 3;
    private static final int ICON_X = TRAY_X + 5, ICON_Y = TRAY_Y + 18;
    /** Skill being dragged from the tray (null = not dragging). */
    private SwordSkill dragSkill;
    private double dragX, dragY;
    // fix316: dragging a set motion chip itself -- click on
    // セット中 resets it, dragging it out resets it, and
    // dropping it on another chip moves the skill there.
    private SkillTree.MotionSlot dragFromSlot;
    private double dragStartX, dragStartY;
    private boolean dragMoved;
    /** Click-selected skill: next chip click sets it (drag alt). */
    private SwordSkill selectedSkill;
    private int trayScroll; // in icon rows


    @Override
    protected void renderBg(GuiGraphics g, float partialTick,
                            int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        ItemStack stack = menu.staciaStack();
        // Background: vertical purple gradient + faint grid.
        gradient(g, x, y, imageWidth, imageHeight, BG_TOP, BG_BOTTOM);
        for (int gx = x + 16; gx < x + imageWidth; gx += 16) {
            g.fill(gx, y + 4, gx + 1, y + imageHeight - 4, 0x14E14FD8);
        }
        for (int gy = y + 16; gy < y + imageHeight; gy += 16) {
            g.fill(x + 4, gy, x + imageWidth - 4, gy + 1, 0x14E14FD8);
        }
        // Double magenta frame with stepped corner brackets.
        frame(g, x, y, imageWidth, imageHeight, FRAME_DIM, 2);
        frame(g, x + 4, y + 4, imageWidth - 8, imageHeight - 8, FRAME, 1);
        corner(g, x + 8, y + 8, 1, 1);
        corner(g, x + imageWidth - 9, y + 8, -1, 1);
        corner(g, x + 8, y + imageHeight - 9, 1, -1);
        corner(g, x + imageWidth - 9, y + imageHeight - 9, -1, -1);

        // Header plaque: STACIA SYSTEM WINDOW / UNIT TYPE.
        // fix198: widened over the removed SKILL / GGO icon spots.
        g.fill(x + 14, y + 8, x + 338, y + 34, PANEL);
        frame(g, x + 14, y + 8, 324, 26, FRAME, 1);
        g.fill(x + 14, y + 8, x + 338, y + 10, 0x66FF8AF2);
        // Close X button (top right).
        g.fill(x + imageWidth - 34, y + 8, x + imageWidth - 12, y + 30,
                0xD86E5C7E);
        frame(g, x + imageWidth - 34, y + 8, 22, 22, FRAME_DIM, 1);
        drawX(g, x + imageWidth - 28, y + 14, 10, TEXT);

        // Left UNIT card (magenta gradient) + inspection slot.
        gradient(g, x + CARD_X, y + CARD_Y, CARD_W, CARD_H,
                0xE8A81E9E, 0xE83A0D54);
        frame(g, x + CARD_X, y + CARD_Y, CARD_W, CARD_H, FRAME, 1);
        g.fill(x + CARD_X, y + CARD_Y, x + CARD_X + CARD_W,
                y + CARD_Y + 3, 0x88FFB7F7);
        int sx = x + StaciaMenu.SLOT_X;
        int sy = y + StaciaMenu.SLOT_Y;
        g.fill(sx - 9, sy - 9, sx + 25, sy + 25, 0xD8B9A8C9);
        frame(g, sx - 9, sy - 9, 34, 34, 0xFFF0E6FF, 1);
        g.fill(sx - 5, sy - 5, sx + 21, sy + 21, SLOT_BG);
        waveform(g, x + CARD_X + 12, y + CARD_Y + 92, CARD_W - 24, stack);

        // Middle blue stat boxes.
        statBox(g, x + BOX_X, y + 42);
        statBox(g, x + BOX_X, y + 82);
        statBox(g, x + BOX_X, y + 122);

        // Right panels: CLASS / DURABILITY / details.
        panel(g, x + RIGHT_X, y + 42, RIGHT_W, 34);
        panel(g, x + RIGHT_X, y + 82, RIGHT_W, 34);
        panel(g, x + RIGHT_X, y + DETAIL_Y, RIGHT_W, DETAIL_H);
        durabilityBar(g, x + RIGHT_X + 8, y + 102, RIGHT_W - 16, stack);

        // fix165: WINGS panel (race wing art + ON/OFF button).
        panel(g, x + WING_X, y + WING_Y, WING_W, WING_H);
        FairyWingLayer.WingState wing = wingState();
        if (wing != null) {
            String base = FairyWingLayer.textureBase(wing.race());
            int alpha = wing.on() ? 0xFF : 0x55;
            g.setColor(1.0F, 1.0F, 1.0F, alpha / 255.0F);
            g.blit(FairyWingLayer.wingTexture(base, true),
                    x + WING_X + 6, y + WING_Y + 16, 40, 40,
                    0.0F, 28.0F, 64, 64, 64, 128);
            g.blit(FairyWingLayer.wingTexture(base, false),
                    x + WING_X + 46, y + WING_Y + 16, 40, 40,
                    0.0F, 28.0F, 64, 64, 64, 128);
            g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            // Level pips (10 = cap).
            for (int i = 0; i < 10; i++) {
                int px = x + WING_X + 11 + i * 7;
                g.fill(px, y + WING_Y + 56, px + 5, y + WING_Y + 59,
                        i < wing.level() ? CYAN : 0x664A1668);
            }
        }
        g.fill(x + WING_BTN_X, y + WING_BTN_Y,
                x + WING_BTN_X + WING_BTN_W, y + WING_BTN_Y + WING_BTN_H,
                wing != null && wing.on() ? 0xD81E7A5C : 0xD86E5C7E);
        frame(g, x + WING_BTN_X, y + WING_BTN_Y,
                WING_BTN_W, WING_BTN_H, FRAME, 1);

        // fix254: gun-customize (attachment) slots removed from
        // this window; customization is in the SAO menu Items /
        // inventory G tab / 総督府 workbench only.
        // fix263: the freed strip holds the sword-skill set chips
        // (drawn with labels in render()).
        panel(g, x + SET_X, y + SET_Y, SET_W, SET_H);
        // fix266: learned-skill icon tray (bottom-right empty area).
        panel(g, x + TRAY_X, y + TRAY_Y, TRAY_W, TRAY_H);
        // Inventory slot backdrops along the bottom.
        for (int i = 1; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            g.fill(x + slot.x - 1, y + slot.y - 1,
                    x + slot.x + 17, y + slot.y + 17, SLOT_BG);
            frame(g, x + slot.x - 1, y + slot.y - 1, 18, 18,
                    FRAME_DIM, 1);
        }
        // [ CLOSE ] button bottom centre.
        g.fill(x + 150, y + imageHeight - 14, x + 230,
                y + imageHeight - 2, 0xD86E5C7E);
        frame(g, x + 150, y + imageHeight - 14, 80, 12, FRAME_DIM, 1);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ItemStack stack = menu.staciaStack();
        // Header.
        g.drawString(font, "STACIA SYSTEM WINDOW", 24, 11, TEXT, false);
        g.drawString(font, "UNIT TYPE: OBJECT / " + unitType(stack),
                24, 22, TEXT_DIM, false);
        // Left card: UNIT ID + item name under the slot.
        drawCentered(g, "UNIT ID:", CARD_X + CARD_W / 2, CARD_Y + 8, TEXT);
        drawCentered(g, "[" + unitId(stack) + "]",
                CARD_X + CARD_W / 2, CARD_Y + 19, TEXT);
        if (!stack.isEmpty()) {
            String name = stack.getHoverName().getString();
            if (font.width(name) > CARD_W - 8) {
                name = font.plainSubstrByWidth(name, CARD_W - 14) + "…";
            }
            drawCentered(g, name, CARD_X + CARD_W / 2, CARD_Y + 78, TEXT);
        }
        // Middle boxes: category / ATK over SPD / enchant count.
        drawCentered(g, categoryLabel(stack), BOX_X + BOX_W / 2, 55, TEXT);
        double atk = stack.getItem() instanceof GunItem gun
                && gun.gunClass() != GunItem.GunClass.LIGHTBLADE
                ? gun.gunDamage(stack)
                : attribute(stack,
                        net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        double spd = attribute(stack,
                net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
        drawCentered(g, stack.isEmpty() ? "-" : trim(atk),
                BOX_X + BOX_W / 2, 88, TEXT);
        g.fill(BOX_X + 10, 99, BOX_X + BOX_W - 10, 100, TEXT_DIM);
        drawCentered(g, stack.isEmpty() ? "-" : trim(4.0 + spd),
                BOX_X + BOX_W / 2, 103, TEXT);
        drawCentered(g, "ATK/SPD", BOX_X + BOX_W / 2, 126, TEXT_DIM);
        drawCentered(g, stack.isEmpty() ? "NONE"
                        : "ENCH " + stack.getEnchantmentTags().size(),
                BOX_X + BOX_W / 2, 139, TEXT);
        // Right panels.
        g.drawString(font, "CLASS", RIGHT_X + 8, 47, TEXT, false);
        g.drawString(font, "[ CLASS: " + classValue(stack) + " ]",
                RIGHT_X + 8, 59, TEXT, false);
        g.drawString(font, "[ OBJECT LEVEL: " + objectLevel(stack) + " ]",
                RIGHT_X + 104, 47, TEXT_DIM, false);
        g.drawString(font, "[ AUTHORITY: " + classValue(stack) + " ]",
                RIGHT_X + 118, 59, TEXT_DIM, false);
        g.drawString(font, "DURABILITY", RIGHT_X + 8, 87, TEXT, false);
        String dur = stack.isDamageableItem()
                ? (stack.getMaxDamage() - stack.getDamageValue())
                        + " / " + stack.getMaxDamage()
                : stack.isEmpty() ? "- / -" : "∞";
        g.drawString(font, dur, RIGHT_X + RIGHT_W - 8 - font.width(dur),
                87, TEXT, false);
        // Detail lines, mouse-wheel scrollable.
        List<net.minecraft.util.FormattedCharSequence> wrapped =
                new ArrayList<>();
        for (Component line : detailLines(stack)) {
            wrapped.addAll(font.split(line, RIGHT_W - 16));
        }
        int visible = 2;
        int maxScroll = Math.max(0, wrapped.size() - visible);
        scrollLines = Math.max(0, Math.min(scrollLines, maxScroll));
        int ly = DETAIL_Y + 4;
        for (int i = scrollLines; i < wrapped.size()
                && i < scrollLines + visible; i++) {
            g.drawString(font, wrapped.get(i), RIGHT_X + 8, ly, TEXT, false);
            ly += 10;
        }
        if (maxScroll > 0) {
            String hint = "▼ " + (scrollLines + 1) + "/"
                    + (maxScroll + 1);
            g.drawString(font, hint,
                    RIGHT_X + RIGHT_W - 8 - font.width(hint),
                    DETAIL_Y + DETAIL_H - 11, TEXT_DIM, false);
        }
        drawCentered(g, "[ CLOSE ]", imageWidth / 2,
                imageHeight - 12, TEXT);
        // fix165: wing panel labels.
        FairyWingLayer.WingState wing = wingState();
        g.drawString(font, "WINGS", WING_X + 8, WING_Y + 5, TEXT, false);
        if (wing != null) {
            String lv = "Lv." + wing.level();
            g.drawString(font, lv, WING_X + WING_W - 8 - font.width(lv),
                    WING_Y + 5, CYAN, false);
            drawCentered(g, wing.race().title + " " + wing.race().displayName,
                    WING_X + WING_W / 2, WING_Y + 44, TEXT_DIM);
            drawCentered(g, wing.on() ? "[ 羽 ON ]" : "[ 羽 OFF ]",
                    WING_BTN_X + WING_BTN_W / 2, WING_BTN_Y + 4, TEXT);
        } else {
            drawCentered(g, "羽なし", WING_X + WING_W / 2,
                    WING_Y + 30, TEXT_DIM);
            drawCentered(g, "ユイに話しかけよう", WING_X + WING_W / 2,
                    WING_Y + 44, TEXT_DIM);
            drawCentered(g, "[ - ]", WING_BTN_X + WING_BTN_W / 2,
                    WING_BTN_Y + 4, TEXT_DIM);
        }
    }

    /** fix165: local player's synced wing state (race / ON / level). */
    private FairyWingLayer.WingState wingState() {
        return minecraft != null && minecraft.player != null
                ? FairyWingLayer.stateOf(minecraft.player.getUUID()) : null;
    }

    private void drawCentered(GuiGraphics g, String text, int cx, int y,
                              int color) {
        g.drawString(font, text, cx - font.width(text) / 2, y, color, false);
    }

    private static String trim(double v) {
        return v == Math.floor(v) ? Integer.toString((int) v)
                : String.format("%.1f", v);
    }

    private static double attribute(ItemStack stack,
            net.minecraft.world.entity.ai.attributes.Attribute attribute) {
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

    /** OBJECT / WEAPON / GUN / ITEM header tag. */
    private static String unitType(ItemStack stack) {
        if (stack.isEmpty()) {
            return "NONE";
        }
        if (stack.getItem() instanceof GunItem gun
                && gun.gunClass() != GunItem.GunClass.LIGHTBLADE) {
            return "GUN";
        }
        return attribute(stack,
                net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) > 0
                || WeaponCategories.isUniqueItem(stack)
                || WeaponCategories.isShinkiNoGlow(stack)
                ? "WEAPON" : "ITEM";
    }

    /** Short category for the top middle box. */
    private static String categoryLabel(ItemStack stack) {
        if (stack.isEmpty()) {
            return "NONE";
        }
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

    /** CLASS / PRIORITY / AUTHORITY number by series tier. */
    private static int classValue(ItemStack stack) {
        return switch (categoryLabel(stack)) {
            case "SHINKI" -> 38;
            case "UNIQUE" -> 36;
            case "SAO", "GGO" -> 24;
            case "ITEM" -> 10;
            default -> 0;
        };
    }

    /** Object level: series tier plus enchantment bonus. */
    private static int objectLevel(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        return classValue(stack) + stack.getEnchantmentTags().size() * 2
                + EquipmentData.enhanceLevel(stack);
    }

    /** Deterministic pseudo unit id from the registry name. */
    private static String unitId(ItemStack stack) {
        if (stack.isEmpty()) {
            return "--------";
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        int hash = id == null ? 0 : id.toString().hashCode();
        String digits = Integer.toString(Math.abs(hash % 100000000));
        return "FBR" + "0".repeat(Math.max(0, 8 - digits.length())) + digits;
    }

    private void statBox(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + BOX_W, y + 34, BOX_BLUE);
        frame(g, x, y, BOX_W, 34, BOX_EDGE, 1);
        g.fill(x, y, x + 14, y + 3, BOX_EDGE); // folder tab
    }

    private void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, PANEL_DARK);
        frame(g, x, y, w, h, FRAME, 1);
        g.fill(x, y, x + 14, y + 3, FRAME); // folder tab
        // Film-strip ticks on the right edge, like the reference.
        for (int ty = y + 5; ty < y + h - 4; ty += 6) {
            g.fill(x + w - 6, ty, x + w - 3, ty + 3, FRAME_DIM);
        }
    }

    /** Segmented magenta-to-cyan durability bar. */
    private void durabilityBar(GuiGraphics g, int x, int y, int w,
                               ItemStack stack) {
        float frac = stack.isDamageableItem()
                ? 1.0F - (float) stack.getDamageValue()
                        / stack.getMaxDamage()
                : stack.isEmpty() ? 0.0F : 1.0F;
        int segments = 16;
        int segW = w / segments;
        for (int i = 0; i < segments; i++) {
            int sx = x + i * segW;
            boolean filled = (i + 0.5F) / segments <= frac;
            int color = filled
                    ? lerpColor(FRAME, CYAN, (float) i / (segments - 1))
                    : 0x664A1668;
            g.fill(sx + 1, y, sx + segW - 1, y + 6, color);
            g.fill(sx + segW / 2, y - 2, sx + segW / 2 + 1, y + 8,
                    filled ? color : 0x664A1668);
        }
    }

    /** Pixel waveform under the slot, seeded by the item id. */
    private void waveform(GuiGraphics g, int x, int y, int w,
                          ItemStack stack) {
        ResourceLocation id = stack.isEmpty() ? null
                : ForgeRegistries.ITEMS.getKey(stack.getItem());
        int seed = id == null ? 7 : id.toString().hashCode();
        int mid = y + 10;
        for (int i = 0; i < w / 3; i++) {
            seed = seed * 1103515245 + 12345;
            int amp = stack.isEmpty() ? 0 : ((seed >>> 16) % 9) - 4;
            int px = x + i * 3;
            g.fill(px, mid + amp, px + 2, mid + amp + 2, 0xFFE8D8FF);
            if (i % 4 == 0) {
                g.fill(px, mid, px + 2, mid + 2, 0x99E8D8FF);
            }
        }
    }

    private static void gradient(GuiGraphics g, int x, int y, int w, int h,
                                 int top, int bottom) {
        for (int i = 0; i < h; i++) {
            g.fill(x, y + i, x + w, y + i + 1,
                    lerpColor(top, bottom, h <= 1 ? 0 : (float) i / (h - 1)));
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

    private static void corner(GuiGraphics g, int x, int y, int dx, int dy) {
        g.fill(Math.min(x, x + dx * 10), y,
                Math.max(x, x + dx * 10) + 1, y + 1, FRAME);
        g.fill(x, Math.min(y, y + dy * 10), x + 1,
                Math.max(y, y + dy * 10) + 1, FRAME);
    }

    private static void drawX(GuiGraphics g, int x, int y, int size,
                              int color) {
        for (int i = 0; i < size; i++) {
            g.fill(x + i, y + i, x + i + 2, y + i + 2, color);
            g.fill(x + size - i, y + i, x + size - i + 2, y + i + 2, color);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double rx = mouseX - leftPos;
        double ry = mouseY - topPos;
        if (skillPage) {
            if (button == 0) {
                skillPageClicked(rx, ry);
            }
            return true;
        }
        // fix266: learned-skill icons (left press starts a drag;
        // a plain click selects, then a chip click sets it).
        if (button == 0) {
            SwordSkill icon = traySkillAt(rx, ry);
            if (icon != null) {
                dragSkill = icon;
                dragFromSlot = null;
                dragMoved = false;
                dragX = mouseX;
                dragY = mouseY;
                selectedSkill = icon;
                return true;
            }
        }
        // fix266/fix316: motion-slot chips (drop target; click
        // sets the selected skill, right-click clears). With no
        // tray skill selected, pressing a セット中 chip starts
        // dragging its skill: a plain click resets the slot,
        // dragging it out and releasing resets it, and dropping
        // it on another chip moves the skill to that motion.
        for (SkillTree.MotionSlot slot : SkillTree.MotionSlot.values()) {
            int cx = SET_X + 2 + slot.ordinal() * (CHIP_W + CHIP_GAP);
            if (rx >= cx && rx < cx + CHIP_W
                    && ry >= SET_Y + 2 && ry < SET_Y + SET_H - 2) {
                if (button == 0 && selectedSkill != null) {
                    sendSkillSet(slot, selectedSkill.id);
                    selectedSkill = null;
                } else if (button == 0) {
                    SwordSkill set = SkillClientState.setSkill(slot);
                    if (set != null) {
                        dragSkill = set;
                        dragFromSlot = slot;
                        dragMoved = false;
                        dragStartX = mouseX;
                        dragStartY = mouseY;
                        dragX = mouseX;
                        dragY = mouseY;
                    }
                } else if (button == 1) {
                    sendSkillSet(slot, "");
                }
                return true;
            }
        }
        boolean closeX = rx >= imageWidth - 34 && rx < imageWidth - 12
                && ry >= 8 && ry < 30;
        boolean closeBtn = rx >= 150 && rx < 230
                && ry >= imageHeight - 14 && ry < imageHeight - 2;
        if (button == 0 && (closeX || closeBtn)) {
            onClose();
            return true;
        }
        // fix165: wing ON/OFF toggle (server validates + re-syncs).
        boolean wingBtn = rx >= WING_BTN_X && rx < WING_BTN_X + WING_BTN_W
                && ry >= WING_BTN_Y && ry < WING_BTN_Y + WING_BTN_H;
        if (button == 0 && wingBtn && wingState() != null) {
            com.example.saomod.network.ModNetwork.CHANNEL.sendToServer(
                    new com.example.saomod.network.ModNetwork.WingTogglePacket());
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button,
                                double dragXAmount, double dragYAmount) {
        if (dragSkill != null && button == 0) {
            dragX = mouseX;
            dragY = mouseY;
            if (Math.abs(mouseX - dragStartX) > 4
                    || Math.abs(mouseY - dragStartY) > 4) {
                dragMoved = true;
            }
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button,
                dragXAmount, dragYAmount);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragSkill != null && button == 0) {
            double rx = mouseX - leftPos;
            double ry = mouseY - topPos;
            SkillTree.MotionSlot target = null;
            for (SkillTree.MotionSlot slot
                    : SkillTree.MotionSlot.values()) {
                int cx = SET_X + 2
                        + slot.ordinal() * (CHIP_W + CHIP_GAP);
                if (rx >= cx && rx < cx + CHIP_W
                        && ry >= SET_Y + 2 && ry < SET_Y + SET_H - 2) {
                    target = slot;
                    break;
                }
            }
            if (dragFromSlot != null) {
                // fix316: click on セット中, or drag it out and
                // release, resets the slot; dropping on another
                // chip moves the skill there; dragging back onto
                // its own chip cancels.
                if (!dragMoved && target == dragFromSlot) {
                    sendSkillSet(dragFromSlot, "");
                } else if (dragMoved && target == null) {
                    sendSkillSet(dragFromSlot, "");
                } else if (dragMoved && target != null
                        && target != dragFromSlot) {
                    sendSkillSet(target, dragSkill.id);
                    sendSkillSet(dragFromSlot, "");
                }
                selectedSkill = null;
            } else if (target != null) {
                sendSkillSet(target, dragSkill.id);
                selectedSkill = null;
            }
            dragSkill = null;
            dragFromSlot = null;
            dragMoved = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (skillPage) {
            skillScroll -= (int) Math.signum(delta);
            int max = Math.max(0, SwordSkill.byCategory(selectedCategory)
                    .size() - SKILL_ROWS_VISIBLE);
            skillScroll = Math.max(0, Math.min(skillScroll, max));
            return true;
        }
        // fix266: wheel over the icon tray scrolls its rows.
        double rx = mouseX - leftPos;
        double ry = mouseY - topPos;
        if (rx >= TRAY_X && rx < TRAY_X + TRAY_W
                && ry >= TRAY_Y && ry < TRAY_Y + TRAY_H) {
            trayScroll -= (int) Math.signum(delta);
            trayScroll = Math.max(0,
                    Math.min(trayScroll, trayMaxScroll()));
            return true;
        }
        scrollLines -= (int) Math.signum(delta);
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        if (skillPage) {
            renderSkillPage(g, mouseX, mouseY);
        } else {
            // fix266: motion chips + learned-skill icon tray +
            // drag ghost (above the slots).
            renderSkillSetChips(g, mouseX, mouseY);
            renderSkillTray(g, mouseX, mouseY);
            if (dragSkill != null) {
                renderDragGhost(g);
            } else {
                renderTooltip(g, mouseX, mouseY);
                renderChipTooltip(g, mouseX, mouseY);
                renderTrayTooltip(g, mouseX, mouseY);
            }
        }
        // fix198: only the ITEM back button (SKILL page) keeps a
        // tooltip; the SKILL / GGO icons are gone from this window.
        double rx = mouseX - leftPos;
        double ry = mouseY - topPos;
        if (skillPage && rx >= SKILL_BTN_X
                && rx < SKILL_BTN_X + SKILL_BTN_W
                && ry >= SKILL_BTN_Y && ry < SKILL_BTN_Y + SKILL_BTN_H) {
            g.renderTooltip(font, Component.literal("アイテム詳細に戻る"),
                    mouseX, mouseY);
        }
    }

    // ---- fix263/fix266: motion chips + icon tray (item page) ----

    private void sendSkillSet(SkillTree.MotionSlot slot, String skillId) {
        com.example.saomod.network.ModNetwork.CHANNEL.sendToServer(
                new com.example.saomod.network.ModNetwork.SkillSetPacket(
                        slot.ordinal(), skillId));
    }

    /** Learned skills in category order (creative: all). */
    private List<SwordSkill> pickerSkills() {
        List<SwordSkill> out = new ArrayList<>();
        for (SwordSkill.Category category : SwordSkill.Category.values()) {
            for (SwordSkill skill : SwordSkill.byCategory(category)) {
                if (learnedClient(skill)) {
                    out.add(skill);
                }
            }
        }
        return out;
    }

    /** Short chip label (full label overflows a 48px chip). */
    private static String chipLabel(SkillTree.MotionSlot slot) {
        return switch (slot) {
            case NORMAL -> "通常";
            case SPRINT -> "走り";
            case AIR -> "空中・落下";
            case SNEAK -> "スニーク";
        };
    }

    private void renderSkillSetChips(GuiGraphics g, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        for (SkillTree.MotionSlot slot : SkillTree.MotionSlot.values()) {
            int cx = x + SET_X + 2 + slot.ordinal() * (CHIP_W + CHIP_GAP);
            int cy = y + SET_Y + 2;
            boolean hover = mouseX >= cx && mouseX < cx + CHIP_W
                    && mouseY >= cy && mouseY < cy + SET_H - 4;
            boolean dropTarget = dragSkill != null && hover
                    && slot != dragFromSlot;
            SwordSkill set = SkillClientState.setSkill(slot);
            // fix316: while its skill is dragged out, the source
            // chip previews as 空き (release resets / moves it).
            if (slot == dragFromSlot && dragMoved) {
                set = null;
            }
            g.fill(cx, cy, cx + CHIP_W, cy + SET_H - 4,
                    dropTarget ? 0xD83B2E8F
                            : hover ? 0xAA4A1668 : 0x664A1668);
            frame(g, cx, cy, CHIP_W, SET_H - 4,
                    dropTarget || hover ? CYAN : FRAME_DIM,
                    dropTarget ? 2 : 1);
            // fix266: short motion label + set/empty only; the full
            // skill name is in the tooltip (no truncated names).
            drawCentered(g, chipLabel(slot), cx + CHIP_W / 2, cy + 1,
                    TEXT);
            drawCentered(g, set == null ? "○ 空き" : "● セット中",
                    cx + CHIP_W / 2, cy + 11,
                    set == null ? 0xFF8A739E : 0xFFFFD75E);
        }
    }

    private void renderChipTooltip(GuiGraphics g, int mouseX, int mouseY) {
        double rx = mouseX - leftPos;
        double ry = mouseY - topPos;
        for (SkillTree.MotionSlot slot : SkillTree.MotionSlot.values()) {
            int cx = SET_X + 2 + slot.ordinal() * (CHIP_W + CHIP_GAP);
            if (rx >= cx && rx < cx + CHIP_W
                    && ry >= SET_Y + 2 && ry < SET_Y + SET_H - 2) {
                SwordSkill set = SkillClientState.setSkill(slot);
                g.renderTooltip(font, List.of(
                        Component.literal("動作枠: " + slot.label
                                + (slot == SkillTree.MotionSlot.NORMAL
                                        ? "（右長押し）" : "（左クリック）")),
                        Component.literal(set == null
                                ? "空き（武器の割当スキルが出る）"
                                : "セット中: 《" + set.displayName + "》")
                                .withStyle(ChatFormatting.GRAY),
                        Component.literal("右下のアイコンをドラッグして"
                                + "ここへ / セット中クリック・外へ"
                                + "ドラッグ: リセット / 他の枠へ"
                                + "ドラッグ: 移動")
                                .withStyle(ChatFormatting.DARK_GRAY)),
                        java.util.Optional.empty(), mouseX, mouseY);
                return;
            }
        }
    }

    // ---- fix266: learned-skill icon tray (bottom-right) ----

    private int trayMaxScroll() {
        int rows = (pickerSkills().size() + ICON_COLS - 1) / ICON_COLS;
        return Math.max(0, rows - ICON_ROWS);
    }

    /** Icon under the cursor (relative coords), or null. */
    private SwordSkill traySkillAt(double rx, double ry) {
        List<SwordSkill> skills = pickerSkills();
        for (int i = 0; i < ICON_COLS * ICON_ROWS; i++) {
            int index = trayScroll * ICON_COLS + i;
            if (index >= skills.size()) {
                break;
            }
            int ix = ICON_X + (i % ICON_COLS) * ICON;
            int iy = ICON_Y + (i / ICON_COLS) * ICON;
            if (rx >= ix && rx < ix + ICON - 2
                    && ry >= iy && ry < iy + ICON - 2) {
                return skills.get(index);
            }
        }
        return null;
    }

    private void renderSkillTray(GuiGraphics g, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        List<SwordSkill> skills = pickerSkills();
        trayScroll = Math.max(0, Math.min(trayScroll, trayMaxScroll()));
        g.drawString(font, "開放スキル", x + TRAY_X + 6, y + TRAY_Y + 5,
                TEXT, false);
        String count = skills.size() + "件";
        g.drawString(font, count,
                x + TRAY_X + TRAY_W - 6 - font.width(count),
                y + TRAY_Y + 5, CYAN, false);
        if (skills.isEmpty()) {
            drawCentered(g, "開放済みなし", x + TRAY_X + TRAY_W / 2,
                    y + TRAY_Y + 30, TEXT_DIM);
            drawCentered(g, "EメニューSkillsで解放",
                    x + TRAY_X + TRAY_W / 2, y + TRAY_Y + 44, TEXT_DIM);
            return;
        }
        for (int i = 0; i < ICON_COLS * ICON_ROWS; i++) {
            int index = trayScroll * ICON_COLS + i;
            if (index >= skills.size()) {
                break;
            }
            SwordSkill skill = skills.get(index);
            int ix = x + ICON_X + (i % ICON_COLS) * ICON;
            int iy = y + ICON_Y + (i / ICON_COLS) * ICON;
            boolean hover = mouseX >= ix && mouseX < ix + ICON - 2
                    && mouseY >= iy && mouseY < iy + ICON - 2;
            drawSkillIcon(g, skill, ix, iy, hover,
                    skill == selectedSkill);
        }
        // Footer: drag hint + scroll position.
        String hint = trayMaxScroll() > 0
                ? "ドラッグ→動作枠 ▼" + (trayScroll + 1) + "/"
                        + (trayMaxScroll() + 1)
                : "ドラッグ→動作枠";
        drawCentered(g, hint, x + TRAY_X + TRAY_W / 2,
                y + TRAY_Y + TRAY_H - 11, TEXT_DIM);
    }

    private void renderTrayTooltip(GuiGraphics g, int mouseX, int mouseY) {
        SwordSkill skill = traySkillAt(mouseX - leftPos, mouseY - topPos);
        if (skill == null) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal("《" + skill.displayName + "》 ["
                + skill.category.label + "]"
                + (skill.hits > 1 ? " " + skill.hits + "連撃" : "")));
        if (!skill.description.isEmpty()) {
            lines.add(Component.literal(skill.description)
                    .withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.literal("ドラッグして動作枠へ"
                + "（クリック選択→枠クリックでも可）")
                .withStyle(ChatFormatting.DARK_GRAY));
        g.renderTooltip(font, lines, java.util.Optional.empty(),
                mouseX, mouseY);
    }

    /** Dragged icon + name following the cursor. */
    private void renderDragGhost(GuiGraphics g) {
        int ix = (int) dragX - ICON / 2;
        int iy = (int) dragY - ICON / 2;
        drawSkillIcon(g, dragSkill, ix, iy, true, true);
        String name = "《" + dragSkill.displayName + "》";
        int tw = font.width(name);
        g.fill(ix + ICON / 2 - tw / 2 - 3, iy + ICON + 1,
                ix + ICON / 2 + tw / 2 + 3, iy + ICON + 12, 0xD82E0D47);
        g.drawString(font, name, ix + ICON / 2 - tw / 2, iy + ICON + 2,
                0xFFFFD75E, false);
    }

    /** Category colour for the icon frame / pictogram. */
    private static int categoryColor(SwordSkill.Category category) {
        return switch (category) {
            case ONE_HAND_SWORD -> 0xFF7FD4FF;
            case RAPIER -> 0xFFFFD75E;
            case GREATSWORD -> 0xFFFF9A3D;
            case DAGGER -> 0xFFB8FF7F;
            case CURVED -> 0xFF7FFFC8;
            case KATANA -> 0xFFFF7FA8;
            case MARTIAL -> 0xFFFFC87F;
            case DUAL_WIELD -> 0xFFC87FFF;
            case OSS -> 0xFFFFFFFF;
            case OTHER -> 0xFF9AD1FF;
        };
    }

    /**
     * fix266: 18px skill icon -- category-coloured frame, kind
     * pictogram (slash / thrust / multi / dash / burst / shield /
     * megaphone / bow / disarm / stun stars), gold corner dot when
     * set in some motion slot.
     */
    private void drawSkillIcon(GuiGraphics g, SwordSkill skill, int ix,
                               int iy, boolean hover, boolean selected) {
        int size = ICON - 2;
        int color = categoryColor(skill.category);
        g.fill(ix, iy, ix + size, iy + size,
                hover ? 0xD83B2E8F : SLOT_BG);
        frame(g, ix, iy, size, size,
                selected ? CYAN : hover ? TEXT : color,
                selected ? 2 : 1);
        int cx = ix + size / 2;
        int cy = iy + size / 2;
        switch (skill.kind) {
            case SLASH -> line(g, cx - 5, cy + 5, cx + 5, cy - 5, color);
            case THRUST -> {
                line(g, cx - 6, cy, cx + 4, cy, color);
                line(g, cx + 1, cy - 3, cx + 5, cy, color);
                line(g, cx + 1, cy + 3, cx + 5, cy, color);
            }
            case MULTI -> {
                line(g, cx - 6, cy + 4, cx + 2, cy - 4, color);
                line(g, cx - 3, cy + 6, cx + 5, cy - 2, color);
                line(g, cx - 6, cy - 1, cx - 1, cy - 6, color);
            }
            case DASH -> {
                line(g, cx - 6, cy - 4, cx - 1, cy - 4, color);
                line(g, cx - 6, cy, cx + 1, cy, color);
                line(g, cx - 6, cy + 4, cx - 1, cy + 4, color);
                line(g, cx + 1, cy - 4, cx + 6, cy, color);
                line(g, cx + 1, cy + 4, cx + 6, cy, color);
            }
            case AOE -> {
                line(g, cx, cy - 6, cx, cy + 6, color);
                line(g, cx - 6, cy, cx + 6, cy, color);
                line(g, cx - 4, cy - 4, cx + 4, cy + 4, color);
                line(g, cx - 4, cy + 4, cx + 4, cy - 4, color);
            }
            case DEFENSE -> {
                frame(g, cx - 5, cy - 6, 11, 10, color, 2);
                line(g, cx - 5, cy + 4, cx, cy + 7, color);
                line(g, cx + 5, cy + 4, cx, cy + 7, color);
            }
            case TAUNT -> {
                line(g, cx - 5, cy - 2, cx + 3, cy - 6, color);
                line(g, cx - 5, cy + 2, cx + 3, cy + 6, color);
                line(g, cx + 3, cy - 6, cx + 3, cy + 6, color);
                line(g, cx - 5, cy - 2, cx - 5, cy + 2, color);
            }
            case RANGED -> {
                line(g, cx - 3, cy - 6, cx - 6, cy, color);
                line(g, cx - 6, cy, cx - 3, cy + 6, color);
                line(g, cx - 3, cy - 6, cx - 3, cy + 6, color);
                line(g, cx - 4, cy, cx + 6, cy, color);
            }
            case DISARM -> {
                line(g, cx - 5, cy + 5, cx + 5, cy - 5, color);
                line(g, cx - 5, cy - 5, cx + 5, cy + 5, 0xFFFF5555);
            }
            case STUN_AOE -> {
                for (int i = 0; i < 6; i++) {
                    double a = i * Math.PI / 3;
                    int px = cx + (int) Math.round(Math.cos(a) * 5);
                    int py = cy + (int) Math.round(Math.sin(a) * 5);
                    g.fill(px - 1, py - 1, px + 1, py + 1, color);
                }
                g.fill(cx - 1, cy - 1, cx + 1, cy + 1, color);
            }
        }
        // Gold dot: already set in some motion slot.
        for (SkillTree.MotionSlot slot : SkillTree.MotionSlot.values()) {
            if (SkillClientState.setSkill(slot) == skill) {
                g.fill(ix + size - 4, iy + 1, ix + size - 1, iy + 4,
                        0xFFFFD75E);
                break;
            }
        }
    }

    /** Thick pixel line (Bresenham, 2px brush). */
    private static void line(GuiGraphics g, int x1, int y1, int x2, int y2,
                             int color) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        for (int i = 0; i <= steps; i++) {
            int px = steps == 0 ? x1 : x1 + (x2 - x1) * i / steps;
            int py = steps == 0 ? y1 : y1 + (y2 - y1) * i / steps;
            g.fill(px, py, px + 2, py + 2, color);
        }
    }

    // ---- fix182: SKILL page ----

    private boolean learnedClient(SwordSkill skill) {
        return minecraft != null && minecraft.player != null
                && (minecraft.player.isCreative()
                        || SkillClientState.isLearned(skill));
    }

    /** fix215: 到達済みでクリックすれば自分で開放できるか。 */
    private boolean canUnlockClient(SwordSkill skill) {
        if (SkillClientState.isLearned(skill)) {
            return false;
        }
        if (skill == SwordSkill.MOTHERS_ROSARIO) {
            return false; // fix237: ユウキ撃破でのみ開放
        }
        if (skill.category == SwordSkill.Category.DUAL_WIELD
                && !SkillClientState.hasUnique(
                        SkillTree.UniqueSkill.DUAL_WIELD)) {
            return false;
        }
        SwordSkill prereq = SkillTree.prerequisite(skill);
        if (prereq != null && !SkillClientState.isLearned(prereq)) {
            return false;
        }
        return effectiveProficiencyClient(skill)
                >= SkillTree.requiredProficiency(skill);
    }

    private int effectiveProficiencyClient(SwordSkill skill) {
        if (skill.category == SwordSkill.Category.OSS) {
            return Math.max(SkillClientState.proficiency(
                            SkillTree.ProficiencyCategory
                                    .ONE_HAND_SWORD),
                    SkillClientState.proficiency(
                            SkillTree.ProficiencyCategory.RAPIER));
        }
        return SkillClientState.proficiency(
                SkillTree.proficiencyCategoryOf(skill));
    }

    private String trunc(String text, int width) {
        return font.width(text) <= width ? text
                : font.plainSubstrByWidth(text, width - 6) + "…";
    }

    private void renderSkillPage(GuiGraphics g, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        gradient(g, x, y, imageWidth, imageHeight, BG_TOP, BG_BOTTOM);
        for (int gx = x + 16; gx < x + imageWidth; gx += 16) {
            g.fill(gx, y + 4, gx + 1, y + imageHeight - 4, 0x14E14FD8);
        }
        frame(g, x, y, imageWidth, imageHeight, FRAME_DIM, 2);
        frame(g, x + 4, y + 4, imageWidth - 8, imageHeight - 8, FRAME, 1);
        // Header + back button.
        g.fill(x + SKILL_BTN_X, y + SKILL_BTN_Y,
                x + SKILL_BTN_X + SKILL_BTN_W,
                y + SKILL_BTN_Y + SKILL_BTN_H, 0xD86E5C7E);
        frame(g, x + SKILL_BTN_X, y + SKILL_BTN_Y,
                SKILL_BTN_W, SKILL_BTN_H, FRAME, 1);
        drawCentered(g, "ITEM", x + SKILL_BTN_X + SKILL_BTN_W / 2,
                y + 15, TEXT);
        g.fill(x + 52, y + 8, x + 338, y + 34, PANEL);
        frame(g, x + 52, y + 8, 286, 26, FRAME, 1);
        g.drawString(font, "SKILL TREE", x + 62, y + 11, TEXT, false);
        g.drawString(font,
                "動作にセット（通常=右長押し／他=左クリック）",
                x + 62, y + 22, TEXT_DIM, false);

        // Motion slots.
        panel(g, x + SLOT_PANEL_X, y + SLOT_PANEL_Y, SLOT_PANEL_W, 112);
        g.drawString(font, "MOTION SET", x + SLOT_PANEL_X + 8,
                y + SLOT_PANEL_Y + 4, TEXT, false);
        for (SkillTree.MotionSlot slot : SkillTree.MotionSlot.values()) {
            int ry = y + SLOT_ROW_Y + slot.ordinal() * SLOT_ROW_H;
            boolean selected = slot == selectedSlot;
            g.fill(x + SLOT_PANEL_X + 4, ry,
                    x + SLOT_PANEL_X + SLOT_PANEL_W - 4, ry + 15,
                    selected ? 0xD83B2E8F : 0x664A1668);
            if (selected) {
                frame(g, x + SLOT_PANEL_X + 4, ry, SLOT_PANEL_W - 8, 15,
                        CYAN, 1);
            }
            SwordSkill set = SkillClientState.setSkill(slot);
            g.drawString(font, slot.label, x + SLOT_PANEL_X + 8, ry + 4,
                    TEXT, false);
            String setName = set == null ? "（武器割当）"
                    : "《" + set.displayName + "》";
            setName = trunc(setName, 82);
            g.drawString(font, setName,
                    x + SLOT_PANEL_X + SLOT_PANEL_W - 8
                            - font.width(setName),
                    ry + 4, set == null ? TEXT_DIM : 0xFFFFD75E, false);
        }
        g.fill(x + SLOT_PANEL_X + 10, y + CLEAR_BTN_Y,
                x + SLOT_PANEL_X + SLOT_PANEL_W - 10, y + CLEAR_BTN_Y + 12,
                0xD86E5C7E);
        frame(g, x + SLOT_PANEL_X + 10, y + CLEAR_BTN_Y,
                SLOT_PANEL_W - 20, 12, FRAME_DIM, 1);
        drawCentered(g, "[ セット解除 ]", x + SLOT_PANEL_X + SLOT_PANEL_W / 2,
                y + CLEAR_BTN_Y + 2, TEXT);

        // Unique skills + progress.
        panel(g, x + SLOT_PANEL_X, y + UNIQUE_PANEL_Y, SLOT_PANEL_W, 108);
        g.drawString(font, "UNIQUE SKILL", x + SLOT_PANEL_X + 8,
                y + UNIQUE_PANEL_Y + 4, TEXT, false);
        int[] rainbow = {0xFFFF5555, 0xFFFFAA00, 0xFFFFFF55, 0xFF55FF55,
                0xFF55FFFF, 0xFF5555FF, 0xFFFF55FF};
        int rainbowOffset = (int) (System.currentTimeMillis() / 150);
        for (SkillTree.UniqueSkill unique
                : SkillTree.UniqueSkill.values()) {
            int ry = y + UNIQUE_ROW_Y + unique.ordinal() * UNIQUE_ROW_H;
            boolean unlocked = SkillClientState.hasUnique(unique);
            String name = "《" + unique.displayName + "》";
            if (unlocked) {
                int cx = x + SLOT_PANEL_X + 8;
                for (int i = 0; i < name.length(); i++) {
                    String ch = name.substring(i, i + 1);
                    g.drawString(font, ch, cx, ry,
                            rainbow[(i + rainbowOffset) % rainbow.length],
                            false);
                    cx += font.width(ch);
                }
            } else {
                g.drawString(font, name, x + SLOT_PANEL_X + 8, ry,
                        TEXT_DIM, false);
            }
            String progress = unlocked ? "解放済"
                    : SkillClientState.uniqueProgress(unique)
                            + " / " + unique.target;
            g.drawString(font, progress,
                    x + SLOT_PANEL_X + SLOT_PANEL_W - 8
                            - font.width(progress),
                    ry, unlocked ? 0xFF55FF55 : TEXT, false);
        }

        // Category tabs (2 rows of 5).
        SwordSkill.Category[] categories = SwordSkill.Category.values();
        for (int i = 0; i < categories.length; i++) {
            int tx = x + LIST_X + (i % 5) * (TAB_W + 1);
            int ty = y + TAB_Y + (i / 5) * (TAB_H + 2);
            boolean selected = categories[i] == selectedCategory;
            g.fill(tx, ty, tx + TAB_W, ty + TAB_H,
                    selected ? 0xD83B2E8F : 0x664A1668);
            frame(g, tx, ty, TAB_W, TAB_H, selected ? CYAN : FRAME_DIM, 1);
            drawCentered(g, categories[i].label, tx + TAB_W / 2, ty + 3,
                    selected ? TEXT : TEXT_DIM);
        }

        // Skill list for the selected category (tree order).
        panel(g, x + LIST_X, y + LIST_PANEL_Y, LIST_W, 164);
        List<SwordSkill> skills = SwordSkill.byCategory(selectedCategory);
        int maxScroll = Math.max(0, skills.size() - SKILL_ROWS_VISIBLE);
        skillScroll = Math.max(0, Math.min(skillScroll, maxScroll));
        for (int row = 0; row < SKILL_ROWS_VISIBLE; row++) {
            int index = skillScroll + row;
            if (index >= skills.size()) {
                break;
            }
            SwordSkill skill = skills.get(index);
            int ry = y + SKILL_ROW_Y + row * SKILL_ROW_H;
            boolean learned = learnedClient(skill);
            SwordSkill setHere = SkillClientState.setSkill(selectedSlot);
            boolean isSet = setHere == skill;
            if (isSet) {
                g.fill(x + LIST_X + 4, ry, x + LIST_X + LIST_W - 4,
                        ry + 14, 0x5535D6F2);
            }
            String label = (index + 1) + ". " + skill.displayName
                    + (skill.hits > 1 ? " " + skill.hits + "連撃" : "");
            g.drawString(font, trunc(label, 118), x + LIST_X + 8, ry + 3,
                    learned ? TEXT : 0xFF8A739E, false);
            String status;
            int statusColor;
            if (isSet) {
                status = "セット中";
                statusColor = CYAN;
            } else if (learned) {
                status = "習得済";
                statusColor = 0xFF55FF55;
            } else if (canUnlockClient(skill)) {
                // fix215: 自動開放しない。クリックで自分で開放。
                status = "解放可（クリック）";
                statusColor = 0xFFFFFF55;
            } else if (skill.category == SwordSkill.Category.DUAL_WIELD
                    && !SkillClientState.hasUnique(
                            SkillTree.UniqueSkill.DUAL_WIELD)) {
                status = "《二刀流》必要";
                statusColor = 0xFFFFAA00;
            } else {
                status = "熟練 " + effectiveProficiencyClient(skill)
                        + "/" + SkillTree.requiredProficiency(skill);
                statusColor = TEXT_DIM;
            }
            g.drawString(font, status,
                    x + LIST_X + LIST_W - 8 - font.width(status),
                    ry + 3, statusColor, false);
        }
        if (maxScroll > 0) {
            String hint = "▼ ホイール " + (skillScroll + 1)
                    + "/" + (maxScroll + 1);
            g.drawString(font, hint,
                    x + LIST_X + LIST_W - 8 - font.width(hint),
                    y + LIST_PANEL_Y + 152, TEXT_DIM, false);
        }
        g.drawString(font,
                "ソードスキルは到達後「解放可」をクリックで自分で開放（Eメニューでも可）",
                x + LIST_X + 2, y + 240, TEXT, false);
        g.drawString(font, "左の動作を選んで、習得済みの技をクリックでセット",
                x + LIST_X + 2, y + 252, TEXT_DIM, false);

        // Hover tooltips (skill / unique rows).
        List<Component> tooltip = skillPageTooltip(mouseX - x, mouseY - y);
        if (tooltip != null) {
            g.renderTooltip(font, tooltip, java.util.Optional.empty(),
                    mouseX, mouseY);
        }
    }

    private List<Component> skillPageTooltip(double rx, double ry) {
        List<SwordSkill> skills = SwordSkill.byCategory(selectedCategory);
        for (int row = 0; row < SKILL_ROWS_VISIBLE; row++) {
            int index = skillScroll + row;
            if (index >= skills.size()) {
                break;
            }
            int rowY = SKILL_ROW_Y + row * SKILL_ROW_H;
            if (rx >= LIST_X + 4 && rx < LIST_X + LIST_W - 4
                    && ry >= rowY && ry < rowY + 14) {
                SwordSkill skill = skills.get(index);
                List<Component> lines = new ArrayList<>();
                lines.add(Component.literal("《" + skill.displayName + "》"
                        + " [" + skill.category.label + "]"));
                lines.add(Component.literal(skill.description)
                        .withStyle(ChatFormatting.GRAY));
                SwordSkill prereq = SkillTree.prerequisite(skill);
                if (prereq != null) {
                    lines.add(Component.literal("前提: 《"
                            + prereq.displayName + "》")
                            .withStyle(ChatFormatting.DARK_GRAY));
                }
                lines.add(Component.literal("必要熟練度: "
                        + SkillTree.requiredProficiency(skill)
                        + " / 現在 " + effectiveProficiencyClient(skill)
                        + "（" + SkillTree.proficiencyCategoryOf(skill)
                                .label + "、最大"
                        + SkillTree.MAX_PROFICIENCY + "）")
                        .withStyle(ChatFormatting.DARK_GRAY));
                if (!skill.note.isEmpty()) {
                    lines.add(Component.literal(skill.note)
                            .withStyle(ChatFormatting.DARK_GRAY));
                }
                return lines;
            }
        }
        for (SkillTree.UniqueSkill unique
                : SkillTree.UniqueSkill.values()) {
            int rowY = UNIQUE_ROW_Y + unique.ordinal() * UNIQUE_ROW_H;
            if (rx >= SLOT_PANEL_X + 4
                    && rx < SLOT_PANEL_X + SLOT_PANEL_W - 4
                    && ry >= rowY - 2 && ry < rowY + 12) {
                return List.of(
                        Component.literal("ユニークスキル《"
                                + unique.displayName + "》"),
                        Component.literal("解放条件: " + unique.condition)
                                .withStyle(ChatFormatting.GRAY),
                        Component.literal(SkillClientState.hasUnique(unique)
                                ? "解放済み"
                                : "進捗: " + SkillClientState
                                        .uniqueProgress(unique)
                                        + " / " + unique.target)
                                .withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        return null;
    }

    private void skillPageClicked(double rx, double ry) {
        // Back to the item page.
        if (rx >= SKILL_BTN_X && rx < SKILL_BTN_X + SKILL_BTN_W
                && ry >= SKILL_BTN_Y && ry < SKILL_BTN_Y + SKILL_BTN_H) {
            skillPage = false;
            return;
        }
        // Motion slot selection.
        for (SkillTree.MotionSlot slot : SkillTree.MotionSlot.values()) {
            int rowY = SLOT_ROW_Y + slot.ordinal() * SLOT_ROW_H;
            if (rx >= SLOT_PANEL_X + 4
                    && rx < SLOT_PANEL_X + SLOT_PANEL_W - 4
                    && ry >= rowY && ry < rowY + 15) {
                selectedSlot = slot;
                return;
            }
        }
        // Clear the selected slot.
        if (rx >= SLOT_PANEL_X + 10
                && rx < SLOT_PANEL_X + SLOT_PANEL_W - 10
                && ry >= CLEAR_BTN_Y && ry < CLEAR_BTN_Y + 12) {
            com.example.saomod.network.ModNetwork.CHANNEL.sendToServer(
                    new com.example.saomod.network.ModNetwork.SkillSetPacket(
                            selectedSlot.ordinal(), ""));
            return;
        }
        // Category tabs.
        SwordSkill.Category[] categories = SwordSkill.Category.values();
        for (int i = 0; i < categories.length; i++) {
            int tx = LIST_X + (i % 5) * (TAB_W + 1);
            int ty = TAB_Y + (i / 5) * (TAB_H + 2);
            if (rx >= tx && rx < tx + TAB_W && ry >= ty && ry < ty + TAB_H) {
                selectedCategory = categories[i];
                skillScroll = 0;
                return;
            }
        }
        // Skill rows: set into the selected motion slot.
        List<SwordSkill> skills = SwordSkill.byCategory(selectedCategory);
        for (int row = 0; row < SKILL_ROWS_VISIBLE; row++) {
            int index = skillScroll + row;
            if (index >= skills.size()) {
                break;
            }
            int rowY = SKILL_ROW_Y + row * SKILL_ROW_H;
            if (rx >= LIST_X + 4 && rx < LIST_X + LIST_W - 4
                    && ry >= rowY && ry < rowY + 14) {
                SwordSkill skill = skills.get(index);
                if (!learnedClient(skill)) {
                    if (canUnlockClient(skill)) {
                        // fix215: 手動開放（ログは流れない）。
                        com.example.saomod.network.ModNetwork.CHANNEL
                                .sendToServer(
                                        new com.example.saomod.network
                                                .ModNetwork
                                                .SkillUnlockPacket(
                                                        skill.id));
                    } else if (minecraft != null
                            && minecraft.player != null) {
                        minecraft.player.displayClientMessage(
                                Component.literal(
                                        "まだ解放できない（熟練度と前提技が必要）"),
                                true);
                    }
                    return;
                }
                com.example.saomod.network.ModNetwork.CHANNEL.sendToServer(
                        new com.example.saomod.network.ModNetwork
                                .SkillSetPacket(selectedSlot.ordinal(),
                                        skill.id));
                return;
            }
        }
    }


    /** Detail lines for the placed item (empty slot -> hint). */
    private List<Component> detailLines(ItemStack stack) {
        List<Component> lines = new ArrayList<>();
        if (stack.isEmpty()) {
            lines.add(Component.literal("スロットにアイテムを1個置くと")
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("詳細が表示されます。")
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("置いたまま閉じても消えません。")
                    .withStyle(ChatFormatting.DARK_GRAY));
            return lines;
        }
        // Vanilla tooltip: name, enchantments, attributes, durability,
        // plus each item's own hover text (magazine, rose counter...).
        lines.addAll(stack.getTooltipLines(
                minecraft != null ? minecraft.player : null,
                TooltipFlag.NORMAL));
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id != null) {
            lines.add(Component.literal(id.toString())
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        if (stack.isDamageableItem()) {
            lines.add(Component.literal("耐久: "
                    + (stack.getMaxDamage() - stack.getDamageValue())
                    + " / " + stack.getMaxDamage()));
        }
        // Attribute summary (main hand) if the tooltip did not cover it.
        var modifiers = stack.getAttributeModifiers(EquipmentSlot.MAINHAND);
        modifiers.forEach((attribute, modifier) -> {
            if (modifier.getOperation()
                    == AttributeModifier.Operation.ADDITION
                    && modifier.getAmount() != 0) {
                lines.add(Component.literal(
                        Component.translatable(attribute.getDescriptionId())
                                .getString() + ": "
                                + String.format("%+.1f", modifier.getAmount()))
                        .withStyle(ChatFormatting.BLUE));
            }
        });
        // ---- MOD-specific info ----
        if (stack.getItem() instanceof GunItem gun
                && gun.gunClass() != GunItem.GunClass.LIGHTBLADE) {
            lines.add(Component.literal("GGOシリーズ / "
                    + gun.gunClass().categoryLine()
                    + " / スコープ: " + gun.scopeType(stack).label()));
            lines.add(Component.literal("威力: "
                    + String.format("%.1f", gun.gunDamage(stack))
                    + " / 連射間隔: " + gun.intervalTicks() + "tick"
                    + " / 弾倉: " + GunItem.magazineOf(stack)
                    + "/" + gun.magazineSize(stack)
                    + " / リロード: " + gun.reloadTicks(stack) + "tick"));
            lines.add(Component.literal(
                    "右長押し=ADS / 左=射撃 / R=リロード"
                            + (gun.scopeType(stack) == GunItem.ScopeType.HIGH
                                    ? " / ホイール・Z=倍率 / Shift=息止め" : "")));
            lines.add(Component.literal(
                    "移動中はバレットサークルがずれ・拡がります。"
                            + "静止・しゃがみ・ADS・息止めで収束。"));
        } else if (WeaponCategories.isUniqueItem(stack)) {
            // fix95: ユニークアイテム category + dedicated skill.
            lines.add(WeaponCategories.uniqueItemLine());
            String desc = id == null ? "" : switch (id.getPath()) {
                case "elucidator", "dark_repulser" ->
                        "右長押し=ソードスキル「ヴォーパル・ストライク」。エリュシデータ+ダークリパルサーの二刀流では右長押し=「スターバーストストリーム」16連撃";
                case "lambent_light" -> "右長押し=専用ソードスキル「スター・スプラッシュ」8連撃（中段3突き→下段往復→斜め斬り上げ→上段2突き）";
                case "sweep_saber" -> "右長押し=ソードスキル「水平斬り」";
                case "liberator_sword" ->
                        "剣単体では右長押し=ソードスキル「ヴォーパル・ストライク」。リベレイターの盾と両方装備ではガード保持でソードスキル「神聖剣」20秒カウンター状態（敵の攻撃を無効化して反撃）、反撃は盾で弾いて剣で斬るモーションで、その間は無敵。盾は構えると大きく表示される";
                case "macuahuitl" -> "右長押し=専用ソードスキル「マザーズロザリオ」11連撃";
                case "variable_sickle" -> "ソードスキルなし。右長押しで溜めて離すと、柄は手元に残ったまま刀身だけが敵に向かって伸び、貫通して柄に戻る（鎌）";
                default -> "右長押し=ソードスキル";
            };
            lines.add(Component.literal(desc));
        } else if (stack.getItem() instanceof AbilitySwordItem
                || stack.getItem() instanceof AbilityBowItem
                || stack.is(ModItems.SCORCHING_FLAME_BOW.get())
                || stack.is(ModItems.TWIN_WING_BLADE.get())) {
            String desc = id == null ? "" : switch (id.getPath()) {
                case "night_sky_sword" -> "右長押し=武装完全支配術（鋭さ/耐久エンチャント+黒枝拘束）、発動中X=記憶解放術（拘束強化）。スニーク+右長押し=ソードスキル「サイクロン」（旋回斬り）";
                case "blue_rose_sword" -> "右長押し=武装完全支配術（薔薇の枝で氷結拘束、青→赤に変化）、発動中X=記憶解放術";
                case "red_rose_sword" -> "能力なし。攻撃力24。メインハンドに持つと常時心意（段階3）、外すと終了";
                case "time_piercing_sword" -> "右長押し=武装完全支配術「斬撃が残る/未来を斬る」、発動中X=記憶解放術「過去を斬る」（周囲5m）";
                case "heaven_piercing_sword" -> "右長押し=武装完全支配術（左クリック即着弾光線）、発動中X=記憶解放術（不動で無造作光線、自傷あり）";
                case "scorching_flame_bow" -> "常時フレイムの弓。X=武装完全支配術（無限+フレイム、射撃で火矢9本アローレイン+1本ホーミング）。記憶解放術なし";
                case "fragrant_olive_sword" -> "X=武装完全支配術（ホーミング花弁、通常攻撃不可）。右クリック=花の盾。記憶解放術なし";
                case "black_lily_sword" -> "右長押し=武装完全支配術（攻撃↑・敵ウィザー・自分再生）、発動中X=記憶解放術（再生なし・防御無視・素早さ↑）";
                case "twin_wing_blade" -> "両手必須。X=武装完全支配術（攻撃↑）、発動中X=記憶解放術（ファンネル、HP3秒に1）";
                case "frost_scale_whip" -> "右長押し=柄は手元に残り鞭の部分だけが敵に向かって伸びる長リーチ攻撃（12m）。X=記憶解放術「本来の蛇の呼び覚まし」（自動追尾で標的・ドロップを引き寄せる）";
                case "radiant_light" -> "右長押し=マザーズロザリオ+バフ30秒。X=スーパーアカウント001:ステイシア（範囲選択してY上下）";
                case "annihilate_ray" -> "通常攻撃不可。持つとチャージ、完了後右長押し=スーパーアカウント002:ソルス。心意中X=ヘカートⅡ化（無限・威力50）";
                case "verduras_anima" -> "右長押し=スーパーアカウント003:テラリア（再生・攻撃↑・空きオフハンドにトーテム）";
                case "silvary_eternity" -> "X=形状変化（剣/刀/レイピア/杖）。右長押し=形態別ソードスキル";
                default -> "概念装備: 右長押し=武装完全支配術、発動中にX=記憶解放術";
            };
            lines.add(Component.literal("神器: " + desc));
            if (!stack.is(ModItems.RED_ROSE_SWORD.get())) {
                lines.add(Component.literal(
                        "クールタイム: 武装完全支配術60秒 / 記憶解放術5分"
                                + "（クリエイティブは無し）"));
            }
        }
        if (id != null && ModSaopItems.CATEGORY.containsKey(id.getPath())
                && !WeaponCategories.isUniqueItem(stack)) {
            lines.add(Component.literal("SAOP武器 / カテゴリ: "
                    + ModSaopItems.CATEGORY.get(id.getPath())));
            // fix116: 片手直剣は階層スキル名を表示
            String skill = switch (id.getPath()) {
                case "small_sword", "short_sword", "bronze_sword" ->
                        "右長押し=ソードスキル「ソニックリープ」（上段突進・上方向可）";
                case "steel_blade", "anneal_blade" ->
                        "右長押し=ソードスキル「バーチカル・アーク」2連撃";
                case "elven_stout_sword", "sword_of_eventide",
                        "sword_of_volupta" ->
                        "右長押し=ソードスキル「シャープネイル」3連撃";
                case "queens_knightsword" ->
                        "右長押し=ソードスキル「バーチカル・スクエア」4連撃";
                case "stout_brand" ->
                        "大剣枠。右長押し=ソードスキル「カスケード」（単発上段斬り）";
                case "zanbatou" ->
                        "大剣枠。右長押し=ソードスキル「トーレント」（柄打撃で弾き飛ばす）";
                case "greatsword" ->
                        "大剣枠。右長押し=ソードスキル「カタラクト」上段斬り2連撃";
                case "object_eraser" ->
                        "大剣枠。右長押し=ソードスキル「アバランシュ」（上段ダッシュ斬り下ろし）";
                case "plain_rapier", "iron_rapier",
                        "wooden_rapier", "stone_rapier" ->
                        "右長押し=ソードスキル「リニアー」";
                case "steel_rapier", "guards_rapier",
                        "vanilla_iron_rapier" ->
                        "右長押し=ソードスキル「パラレル・スティング」2連突き";
                case "wind_fleuret", "taran_village_rapier",
                        "diamond_rapier" ->
                        "右長押し=ソードスキル「ニュートロン」5連撃";
                case "chivalric_rapier", "wintry_stroke",
                        "netherite_rapier" ->
                        "右長押し=ソードスキル「フラッシング・ペネトレイター」（助走8m必要）";
                case "nodachi" ->
                        "大剣枠。右長押し=ソードスキル「バックラッシュ」（回転水平斬り、背後の敵に大ダメージ）";
                case "katana", "muramasa", "masamune" ->
                        "刀。右長押し=ソードスキル「絶空」（単発重斬撃）";
                case "dojigiri_yasutsuna" ->
                        "刀。右長押し=ソードスキル「辻風」（高速突進斬り、アンデッド特効）";
                case "onimaru_kunitsuna" ->
                        "刀。右長押し=ソードスキル「緋扇」（扇状の炎斬り）";
                case "mikazuki_munechika" ->
                        "刀。右長押し=ソードスキル「幻月」3連撃";
                case "odenta_mitsuyo" ->
                        "刀。右長押し=ソードスキル「旋車」（回転斬り）";
                case "juzumaru_tsunetsugu" ->
                        "刀。右長押し=ソードスキル「浮舟」（打ち上げ斬り＋小回復）";
                case "scimitar", "cutlass" ->
                        "曲刀。右長押し=ソードスキル「リーパー」（振りかぶって斬る基本技）";
                case "talwar", "saber_of_santaram_knights" ->
                        "曲刀。右長押し=ソードスキル「フェル・クレセント」（高速突進斬り）";
                case "pale_edge" ->
                        "曲刀。右長押し=ソードスキル「トレブル・サイズ」（回転しながら3連続範囲攻撃）";
                case "harsh_hatchet" ->
                        "斧。右長押し=ソードスキル「蒼風斬」（右上から斬り下ろす単発斜め斬り）。スニーク+右長押し=左下からの抜き打ち斬り上げ";
                case "smith_hammer", "bronze_hammer", "iron_hammer",
                        "solingen_hammer" ->
                        "鍛冶道具（攻撃力低め）。リズベットの金床UIのハンマースロットに入れて加工（加工ごとに耐久-1）。右2秒長押し=ソードスキル「鍛冶撃」（強く溜めて叩く重撃）";
                case "smart_lance", "guard_lance" ->
                        "槍。右長押し=ソードスキル「フェイタル・スラスト」（踏み込み突き＋先端の衝撃波）";
                case "cross_spear", "jumonji_yari" ->
                        "槍。右長押し=ソードスキル「ヘリカル・トワイス」（前進回転攻撃2連撃）";
                case "guilty_thorn" ->
                        "槍。右長押し=ソードスキル「リヴォーブ・アーツ」（回転前進3連撃→叩き付け）";
                case "flag_of_valor" ->
                        "設置型オブジェクト（ソードスキルなし）。設置すると300m以内に耐性バフ。ギルド設定するとメンバーに耐性・攻撃力上昇・素早さバフ。/guild create <名前> でギルド作成、スニーク+右クリック（手ぶら）で旗にギルド設定";
                case "mate_chopper" ->
                        "専用ソードスキル「ラピッドバイト」5連撃。人を斬るほど成長（攻撃力3→10）";
                default -> "liberator_shield".equals(id.getPath())
                        ? "ガード中はソードスキル「スレットフル・ロアー」で周囲の敵のヘイトを集める。リベレイターの剣と両方装備でガード保持するとソードスキル「神聖剣」も使える（構えると盾が大きく表示される）。剣だけの時は「ヴォーパル・ストライク」"
                        : "右長押し=ソードスキル（近くの敵へ自動で飛びかかる）";
            };
            lines.add(Component.literal(skill));
        }
        if (id != null && "muramasa_f9_pink".equals(id.getPath())) {
            lines.add(Component.literal(
                    "右長押し=ソードスキル「バーチカル・スクエア」4連撃"));
        }
        if (id != null && "nosada_n2".equals(id.getPath())) {
            lines.add(Component.literal(
                    "右長押し=ソードスキル「フォトン・スラッシュ」"));
        }
        if (stack.getItem() instanceof SilvaryEternityItem) {
            SilvaryEternityItem.Form form = SilvaryEternityItem.formOf(stack);
            lines.add(Component.literal("形態: " + form.label
                    + "（Cキーで剣→刀→レイピア→杖を切替）"));
            lines.add(Component.literal("形態補正: 攻撃"
                    + String.format("%+.1f", form.damageDelta)
                    + " / 速度" + String.format("%.1f", 4.0F + form.speedModifier)
                    + " / リーチ+" + String.format("%.1f", form.reachBonus)
                    + switch (form) {
                        case SWORD -> " / バーチカルスクエア";
                        case KATANA -> " / 絶空";
                        case RAPIER -> " / スター・スプラッシュ8連撃";
                        case STAFF -> " / X=記憶解放術ソードゴーレム召喚（友好MOB）";
                    }));
        }
        if (stack.is(ModItems.BLUE_ROSE_SWORD.get())) {
            lines.add(Component.literal("赤薔薇化まで: "
                    + (int) BlueRoseSwordItem.getCounter(stack)
                    + " / " + (int) BlueRoseSwordItem.THRESHOLD));
        }
        if (stack.is(ModItems.RED_ROSE_SWORD.get())
                && stack.hasTag()
                && stack.getTag().contains(RedRoseSwordItem.TAG_REVERT_TIME)
                && minecraft != null && minecraft.level != null) {
            long remain = stack.getTag().getLong(RedRoseSwordItem.TAG_REVERT_TIME)
                    - minecraft.level.getGameTime();
            lines.add(Component.literal("青薔薇に戻るまで: あと"
                    + Math.max(0, remain / 20) + "秒"));
        }
        int enhanceLevel = EquipmentData.enhanceLevel(stack);
        if (enhanceLevel > 0) {
            lines.add(Component.literal("強化 +" + enhanceLevel
                    + " / +" + EquipmentData.MAX_ENHANCE
                    + "（総督府の強化施設で強化）"));
        }
        if (EquipmentData.isAttachableGun(stack)) {
            var installed = EquipmentData.attachments(stack);
            lines.add(Component.literal(installed.isEmpty()
                    ? "アタッチメント: なし（Eメニュー Customize／Gタブ／総督府で付け替え）"
                    : "アタッチメント: " + installed.stream()
                            .map(a -> a.getDescription().getString())
                            .collect(java.util.stream.Collectors
                                    .joining(" / "))));
        }
        lines.add(Component.literal(
                "心意: 2分以上の戦闘継続で自動発動、"
                        + "20秒以上戦闘が途切れると解除")
                .withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }
}
