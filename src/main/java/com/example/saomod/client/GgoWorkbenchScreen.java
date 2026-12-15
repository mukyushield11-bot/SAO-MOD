package com.example.saomod.client;

import com.example.saomod.equipment.EquipmentData;
import com.example.saomod.ggo.GunSkin;
import com.example.saomod.item.GunAttachmentItem;
import com.example.saomod.item.GunItem;
import com.example.saomod.item.GunOptic;
import com.example.saomod.menu.GgoWorkbenchMenu;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * fix171: 総督府 equipment workbench screen. fix175: mixed with the
 * user's CUSTOMIZE GUI reference (image-ac033df1.png) -- the gun
 * large in the centre over a wireframe silhouette, attachment
 * slots placed around the gun part they belong to (SIGHTS above,
 * STOCK left, UNDER BARREL and BULLET below, BARREL right; the
 * diagonal gun icon is rotated horizontal, muzzle right) with
 * leader lines. fix176: black/green palette per user feedback --
 * the light grey/white centre panel is gone, the gun sits
 * directly on the dark background with only a faint cyan grid
 * and corner brackets; slots are dark green with a dim green X
 * while empty. fix178: recoloured to the GGO reference
 * (image-33d4cc47.png) -- smoky black translucent panels, bright
 * sky-blue header/selection bars with white text, pale cyan
 * wireframe and grid, dim slate empty-slot X. The whole gun
 * silhouette and the enlarged slot
 * frames are clickable (forwarded to the real 16px slots).
 * Drawn entirely in code. fix264: the centre gun was so large
 * it covered the slot captions / info text, so it (and its
 * wireframe) shrank from scale 8.0 to 4.5, and the stale
 * "ステイシアでも可" note (fix254 removed that route) is gone.
 * fix267: the centre gun is the real 3D held model
 * ({@code <item>_3d}, the saomod:held override model) rendered
 * directly, slowly swaying so its thickness shows, instead of
 * the flat diagonal icon rotated horizontal. Non-gun equipment
 * keeps the flat icon. fix272: layout follows the user's
 * sketch (image-9d6d58af.png) -- a dedicated framed gun window
 * in the centre holding the 3D gun, attachment slots around
 * that window (optic above, stock upper-left, magazine
 * lower-left, muzzle right, underbarrel below) and the
 * inventory as one wide framed strip along the bottom.
 * Installed attachments are drawn as 3D parts on the gun in
 * the window (scope / suppressor / grip / magazine / stock),
 * so putting one in a slot visibly decorates the gun and
 * taking it out removes the part again. fix296: the gun _3d
 * models are now registered as additional models (ClientSetup)
 * so this really renders 3D instead of the flat-icon fallback,
 * and the enhance / repair buttons are removed (user: 強化/修理
 * いらない) -- attachment swapping only. fix314: the
 * equipment slot moved out of the gun window into a panel
 * to the left of the inventory strip (装備はインベントリの
 * 左に置く); the centre window is now display-only and the
 * 3D gun there can be dragged with the cursor to rotate it
 * a full 360 degrees (yaw wraps freely, pitch is clamped).
 * fix317: the sword-skill set moved here from ステイシアの窓
 * (user: 「ステイシアの窓じゃなくてカスタマイズの枠に
 * ソードスキルセットを作って」) -- a [銃] / [ソードスキル]
 * tab pair in the header; the skill tab overlays the gun
 * area with SkillSetPanel (motion chips + learned-skill
 * tray, drag / reset / move as in fix316). Opened from the
 * SAO menu Customize > ソードスキルセット it lands on the
 * skill tab and works before シノン unlocks GGOカスタマイズ
 * (gun slots locked server-side in that case).
 * fix476: scopes are attachments -- the centre gun shows its
 * iron-sight model while no optic is fitted (baked-scope guns
 * swap to {@code _3d_iron}) and the fitted optic as a 3D part
 * otherwise. Ultima Ratio Hécate II shows its fixed attachment
 * set greyed with padlocks; the menu/server refuse changes.
 */
public class GgoWorkbenchScreen
        extends AbstractContainerScreen<GgoWorkbenchMenu> {

    // fix178: GGO black/blue palette from the reference -- smoky
    // black panels, sky-blue bars, white text, slate secondary.
    private static final int BG_TOP = 0xF2141A20;
    private static final int BG_BOTTOM = 0xF2050709;
    private static final int FRAME = 0xFF35B6F2;
    private static final int FRAME_DIM = 0xFF35505E;
    private static final int PANEL = 0xD81A2128;
    private static final int SLOT_BG = 0xC8141A20;
    private static final int TEXT = 0xFFF2F7FA;
    private static final int TEXT_DIM = 0xFF9FB4C0;
    private static final int BLUE_BAR = 0xE81E9BD8;
    private static final int SLOT_FILL = 0xE0141D24;
    private static final int SLOT_EDGE = 0xFF8AA5B2;
    private static final int INK = 0xFFF2F7FA;
    private static final int INK_DIM = 0xFF9FB4C0;
    private static final int LEADER = 0xFF35B6F2;
    private static final int EMPTY_X = 0xFF546E7A;

    /** fix272: the dedicated gun window in the centre. */
    private static final int WIN_X = 104;
    private static final int WIN_Y = 48;
    private static final int WIN_W = 172;
    private static final int WIN_H = 96;
    private static final int GUN_CX = 190;
    private static final int GUN_CY = 96;
    /** fix264: centre icon scale for non-gun equipment. */
    private static final float GUN_SCALE = 4.5F;
    /** fix272: 3D gun width in GUI pixels (model is 1 unit
     *  long, stock left / muzzle right). Sized so the gun plus
     *  its attachment parts (suppressor past the muzzle, stock
     *  past the butt, scope above, long magazine below) stay
     *  inside the gun window. */
    private static final float GUN_3D_SCALE = 104.0F;
    /** fix314: equipment panel left of the inventory strip,
     *  same height as it; the slot chip is centred in it. */
    private static final int EQUIP_PANEL_X = 14;
    private static final int EQUIP_PANEL_Y = 174;
    private static final int EQUIP_PANEL_W = 72;
    private static final int EQUIP_PANEL_H = 90;
    /** fix314: user-dragged 3D gun rotation (degrees). Yaw is
     *  unbounded so the model turns a full 360 and beyond;
     *  pitch is clamped in mouseDragged. The idle sway stops
     *  once the user has grabbed the model. */
    /** fix317: header tabs -- gun customize / sword-skill set. */
    private static final int TAB_GUN_X = 12, TAB_GUN_W = 44;
    private static final int TAB_SKILL_X = 300, TAB_SKILL_W = 68;
    private static final int TAB_Y = 5, TAB_H = 16;
    private boolean skillTab;
    private final SkillSetPanel skillPanel;
    private float gunYaw;
    private float gunPitch;
    private boolean gunRotated;
    private boolean gunDragging;
    /** fix272: inventory strip frame along the bottom. */
    private static final int INV_FRAME_X = 100;
    private static final int INV_FRAME_Y = 174;
    private static final int INV_FRAME_W = 180;
    private static final int INV_FRAME_H = 90;

    /** English slot captions from the reference, per slot ordinal. */
    private static final String[] SLOT_EN = {
            "SIGHTS", "BARREL", "UNDER BARREL", "BULLET", "STOCK"};
    /** fix355: skin swatch panel, right side under the muzzle
     *  slot: label + 4x2 swatch grid + current skin name. */
    private static final int SKIN_PANEL_X = 294;
    private static final int SKIN_PANEL_Y = 106;
    private static final int SKIN_PANEL_W = 80;
    private static final int SKIN_PANEL_H = 66;
    private static final int SKIN_GRID_X = 300;
    private static final int SKIN_GRID_Y = 124;
    private static final int SKIN_CELL = 16;
    private static final int SKIN_SWATCH = 13;

    /** Leader-line target points on the gun, per slot ordinal. */
    private static final int[][] LEADER_TO = {
            {190, 64}, {244, 92}, {226, 114}, {174, 118}, {136, 94}};

    public GgoWorkbenchScreen(GgoWorkbenchMenu menu, Inventory inventory,
                              Component title) {
        super(menu, inventory, title);
        imageWidth = 380;
        imageHeight = 276;
        skillTab = menu.openSkillTab();
        // fix431: Screen.font is null here (set in init);
        // the panel resolves Minecraft.font lazily.
        skillPanel = new SkillSetPanel();
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick,
                            int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        for (int i = 0; i < imageHeight; i++) {
            g.fill(x, y + i, x + imageWidth, y + i + 1,
                    lerpColor(BG_TOP, BG_BOTTOM,
                            (float) i / (imageHeight - 1)));
        }
        frame(g, x, y, imageWidth, imageHeight, FRAME_DIM, 2);
        frame(g, x + 4, y + 4, imageWidth - 8, imageHeight - 8, FRAME, 1);

        // Header: bright blue bar (white title), compact so the
        // optic slot fits between it and the gun window.
        g.fill(x + 52, y + 5, x + 328, y + 21, BLUE_BAR);
        frame(g, x + 52, y + 5, 276, 16, FRAME_DIM, 1);
        frame(g, x + 60, y + 9, 8, 8, TEXT, 1);

        // fix272: the dedicated gun window -- its own framed
        // panel in the centre with a faint grid, holding only
        // the 3D gun (and its attachment parts).
        g.fill(x + WIN_X, y + WIN_Y, x + WIN_X + WIN_W,
                y + WIN_Y + WIN_H, 0xE80A1016);
        for (int gx = WIN_X + 21; gx < WIN_X + WIN_W; gx += 21) {
            g.fill(x + gx, y + WIN_Y + 2, x + gx + 1,
                    y + WIN_Y + WIN_H - 2, 0x1435B6F2);
        }
        for (int gy = WIN_Y + 19; gy < WIN_Y + WIN_H; gy += 19) {
            g.fill(x + WIN_X + 2, y + gy,
                    x + WIN_X + WIN_W - 2, y + gy + 1, 0x1435B6F2);
        }
        frame(g, x + WIN_X, y + WIN_Y, WIN_W, WIN_H, FRAME_DIM, 1);
        cornerBrackets(g, x + WIN_X, y + WIN_Y, WIN_W, WIN_H);

        ItemStack stack = menu.equipmentStack();
        boolean gun = EquipmentData.isAttachableGun(stack);

        // Leader lines from each slot to its gun part; a filled
        // slot's line is bright (its part is on the gun).
        for (int i = 0; i < GunAttachmentItem.Slot.values().length; i++) {
            int[] pos = GgoWorkbenchMenu.ATTACH_POS[i];
            boolean filled = menu.slots.get(1 + i).hasItem();
            line(g, x + pos[0] + 8, y + pos[1] + 8,
                    x + LEADER_TO[i][0], y + LEADER_TO[i][1],
                    gun && filled ? LEADER : 0xFF35505E);
        }

        // fix314: equipment panel left of the inventory strip,
        // with the enlarged slot chip centred in it (blue frame
        // when filled, slate frame + X while empty). The centre
        // gun window no longer holds the slot.
        g.fill(x + EQUIP_PANEL_X, y + EQUIP_PANEL_Y,
                x + EQUIP_PANEL_X + EQUIP_PANEL_W,
                y + EQUIP_PANEL_Y + EQUIP_PANEL_H, PANEL);
        frame(g, x + EQUIP_PANEL_X, y + EQUIP_PANEL_Y,
                EQUIP_PANEL_W, EQUIP_PANEL_H, FRAME_DIM, 1);
        int sx = x + GgoWorkbenchMenu.EQUIP_X;
        int sy = y + GgoWorkbenchMenu.EQUIP_Y;
        g.fill(sx - 5, sy - 5, sx + 21, sy + 21, SLOT_FILL);
        frame(g, sx - 5, sy - 5, 26, 26,
                stack.isEmpty() ? SLOT_EDGE : FRAME, 1);
        frame(g, sx - 6, sy - 6, 28, 28, FRAME_DIM, 1);
        if (stack.isEmpty()) {
            emptyX(g, sx - 5, sy - 5, 26);
        }

        // Attachment slots: near-black chips, blue frame when
        // filled, pale slate frame + dim slate X while empty.
        // fix476: Hécate II's fixed set is greyed (padlocks are
        // drawn over the icons in renderLabels).
        boolean hecateFixed = EquipmentData.isHecateII(stack);
        for (int i = 0; i < GunAttachmentItem.Slot.values().length; i++) {
            int[] pos = GgoWorkbenchMenu.ATTACH_POS[i];
            int ax = x + pos[0];
            int ay = y + pos[1];
            g.fill(ax - 5, ay - 5, ax + 21, ay + 21,
                    hecateFixed ? 0xE00D1114 : SLOT_FILL);
            frame(g, ax - 5, ay - 5, 26, 26,
                    hecateFixed ? 0xFF5A666E
                            : menu.slots.get(1 + i).hasItem()
                                    ? FRAME : SLOT_EDGE, 1);
            frame(g, ax - 6, ay - 6, 28, 28, FRAME_DIM, 1);
            if (!menu.slots.get(1 + i).hasItem()) {
                emptyX(g, ax - 5, ay - 5, 26);
            }
        }

        // fix272: inventory as one wide framed strip along the
        // bottom (the sketch's bottom rectangle).
        g.fill(x + INV_FRAME_X, y + INV_FRAME_Y,
                x + INV_FRAME_X + INV_FRAME_W,
                y + INV_FRAME_Y + INV_FRAME_H, PANEL);
        frame(g, x + INV_FRAME_X, y + INV_FRAME_Y,
                INV_FRAME_W, INV_FRAME_H, FRAME_DIM, 1);

        // Inventory slot backdrops.
        for (int i = 6; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            g.fill(x + slot.x - 1, y + slot.y - 1,
                    x + slot.x + 17, y + slot.y + 17, SLOT_BG);
            frame(g, x + slot.x - 1, y + slot.y - 1, 18, 18,
                    FRAME_DIM, 1);
        }

        // fix355: skin swatch panel (gun tab only; the skill
        // tab overlays this area with its own panel).
        if (!skillTab) {
            boolean hasGun = EquipmentData.isAttachableGun(stack);
            GunSkin current = GunSkin.of(stack);
            g.fill(x + SKIN_PANEL_X, y + SKIN_PANEL_Y,
                    x + SKIN_PANEL_X + SKIN_PANEL_W,
                    y + SKIN_PANEL_Y + SKIN_PANEL_H, PANEL);
            frame(g, x + SKIN_PANEL_X, y + SKIN_PANEL_Y,
                    SKIN_PANEL_W, SKIN_PANEL_H, FRAME_DIM, 1);
            g.drawString(font, "スキン", x + SKIN_PANEL_X + 6,
                    y + SKIN_PANEL_Y + 4, hasGun ? INK : INK_DIM,
                    false);
            for (GunSkin skin : GunSkin.values()) {
                int cx = x + SKIN_GRID_X
                        + (skin.ordinal() % 4) * SKIN_CELL;
                int cy = y + SKIN_GRID_Y
                        + (skin.ordinal() / 4) * SKIN_CELL;
                // Three diagonal bands of the skin colours.
                for (int i = 0; i < SKIN_SWATCH; i++) {
                    int band = Math.min(2, i * 3 / SKIN_SWATCH);
                    int c = 0xFF000000 | skin.swatch[band];
                    if (!hasGun) {
                        c = 0xFF2A3138;
                    }
                    g.fill(cx + i, cy, cx + i + 1,
                            cy + SKIN_SWATCH, c);
                }
                boolean selected = hasGun && skin == current;
                // fix360: rare skins get a gold frame.
                frame(g, cx - 1, cy - 1, SKIN_SWATCH + 2,
                        SKIN_SWATCH + 2,
                        selected ? FRAME
                                : skin.rare ? 0xFFE3B341 : SLOT_EDGE,
                        selected || skin.rare ? 2 : 1);
            }
            String name = hasGun ? (current.rare ? "★" : "") + current.label
                    : "銃を置くと選択可";
            g.drawString(font, name,
                    x + SKIN_PANEL_X + SKIN_PANEL_W - 6
                            - font.width(name),
                    y + SKIN_PANEL_Y + 4, INK_DIM, false);
        }
    }

    private static void emptyX(GuiGraphics g, int x, int y, int size) {
        line(g, x + 3, y + 3, x + size - 4, y + size - 4, EMPTY_X);
        line(g, x + size - 4, y + 3, x + 3, y + size - 4, EMPTY_X);
    }

    /** Blue corner brackets marking the customize area. */
    private static void cornerBrackets(GuiGraphics g, int x, int y,
                                       int w, int h) {
        int len = 14;
        g.fill(x, y, x + len, y + 2, FRAME);
        g.fill(x, y, x + 2, y + len, FRAME);
        g.fill(x + w - len, y, x + w, y + 2, FRAME);
        g.fill(x + w - 2, y, x + w, y + len, FRAME);
        g.fill(x, y + h - 2, x + len, y + h, FRAME);
        g.fill(x, y + h - len, x + 2, y + h, FRAME);
        g.fill(x + w - len, y + h - 2, x + w, y + h, FRAME);
        g.fill(x + w - 2, y + h - len, x + w, y + h, FRAME);
    }

    /** Stepped 2px line (leader lines / wireframe / red X). */
    private static void line(GuiGraphics g, int x0, int y0,
                             int x1, int y1, int color) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        if (steps == 0) {
            g.fill(x0, y0, x0 + 2, y0 + 2, color);
            return;
        }
        for (int i = 0; i <= steps; i++) {
            int px = x0 + (x1 - x0) * i / steps;
            int py = y0 + (y1 - y0) * i / steps;
            g.fill(px, py, px + 2, py + 2, color);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ItemStack stack = menu.equipmentStack();
        // Header title in the blue bar.
        g.pose().pushPose();
        g.pose().translate(imageWidth / 2.0F, 7, 0);
        g.pose().scale(1.25F, 1.25F, 1.0F);
        String title = "CUSTOMIZE GUI";
        g.drawString(font, title, -font.width(title) / 2, 0, TEXT, false);
        g.pose().popPose();
        // Gun-window label, top-left inside the window.
        g.drawString(font, "GUN / 銃", WIN_X + 5, WIN_Y + 4,
                TEXT_DIM, false);
        // Inventory strip label above its frame.
        g.drawString(font, "インベントリ", INV_FRAME_X + 2,
                INV_FRAME_Y - 10, INK_DIM, false);
        // fix314: equipment panel label + guidance under the chip.
        drawCentered(g, "装備", EQUIP_PANEL_X + EQUIP_PANEL_W / 2,
                EQUIP_PANEL_Y + 6, INK);
        drawCentered(g, stack.isEmpty() ? "ここに置く" : "付け替え中",
                EQUIP_PANEL_X + EQUIP_PANEL_W / 2,
                GgoWorkbenchMenu.EQUIP_Y + 26, INK_DIM);

        // The gun in the centre (over its 16px slot icon):
        // fix267 renders the real 3D held model for guns;
        // other equipment keeps the flat icon.
        if (!stack.isEmpty()) {
            if (!EquipmentData.isAttachableGun(stack)
                    || !renderGun3d(g, stack)) {
                g.pose().pushPose();
                g.pose().translate(GUN_CX, GUN_CY, 100);
                g.pose().scale(GUN_SCALE, GUN_SCALE, 1.0F);
                g.renderItem(stack, -8, -8);
                g.pose().popPose();
            }
        } else {
            drawCentered(g, "左の装備枠に置く", GUN_CX, GUN_CY + 24, INK_DIM);
        }

        // Equipment info on the line under the header, left;
        // the swap note right (the optic slot sits between).
        if (!stack.isEmpty()) {
            String name = stack.getHoverName().getString();
            if (font.width(name) > 66) {
                name = font.plainSubstrByWidth(name, 60) + "…";
            }
            g.drawString(font, name, 14, 26, INK, false);
        }
        String note = (stack.isDamageableItem()
                        ? "耐久 " + (stack.getMaxDamage()
                                - stack.getDamageValue())
                                + "/" + stack.getMaxDamage() + "  "
                        : "")
                + (EquipmentData.isHecateII(stack)
                        ? "固定装備・外せない"
                        : EquipmentData.isAttachableGun(stack)
                                ? "付け替え自由"
                                : "銃を置くと付け替え可能");
        g.drawString(font, note, imageWidth - 14 - font.width(note),
                26, INK_DIM, false);

        // Slot captions: English from the reference + Japanese.
        for (GunAttachmentItem.Slot slot
                : GunAttachmentItem.Slot.values()) {
            int[] pos = GgoWorkbenchMenu.ATTACH_POS[slot.ordinal()];
            int cx = pos[0] + 8;
            String en = SLOT_EN[slot.ordinal()];
            if (slot == GunAttachmentItem.Slot.OPTIC) {
                // Above the window: caption left of the box.
                g.drawString(font, en, pos[0] - 10 - font.width(en),
                        pos[1] + 1, INK, false);
                g.drawString(font, slot.label,
                        pos[0] - 10 - font.width(slot.label),
                        pos[1] + 10, INK_DIM, false);
                continue;
            }
            if (slot == GunAttachmentItem.Slot.UNDERBARREL) {
                // Below the window: one line under the box, above
                // the inventory strip.
                drawCentered(g, "UNDER " + slot.label, cx,
                        pos[1] + 20, INK);
                continue;
            }
            // Stock / muzzle captions above their boxes, magazine
            // below its box.
            int ly = slot == GunAttachmentItem.Slot.MAGAZINE
                    ? pos[1] + 20
                    : slot == GunAttachmentItem.Slot.STOCK
                            ? pos[1] - 26 : pos[1] - 20;
            drawCentered(g, en, cx, ly, INK);
            drawCentered(g, slot.label, cx, ly + 9, INK_DIM);
        }

        // fix476: Hécate II fixed attachments -- grey veil over
        // each slot icon plus a padlock (procedural; the font
        // has no lock glyph). Clicks are refused server-side.
        if (EquipmentData.isHecateII(stack)) {
            for (int i = 0;
                    i < GunAttachmentItem.Slot.values().length; i++) {
                int[] pos = GgoWorkbenchMenu.ATTACH_POS[i];
                g.fill(pos[0] - 5, pos[1] - 5,
                        pos[0] + 21, pos[1] + 21, 0x8A0A0E12);
                drawPadlock(g, pos[0] + 13, pos[1] + 12);
            }
        }

        // Short effect summary along the gun window's bottom.
        String effect = effectLine(stack);
        if (!effect.isEmpty()) {
            if (font.width(effect) > 160) {
                effect = font.plainSubstrByWidth(effect, 154) + "…";
            }
            drawCentered(g, effect, GUN_CX, WIN_Y + WIN_H - 12, INK);
        }
        // fix314: the 3D gun can be dragged around a full turn.
        if (!stack.isEmpty()
                && EquipmentData.isAttachableGun(stack)) {
            g.drawString(font, "ドラッグで回転",
                    WIN_X + WIN_W - 4 - font.width("ドラッグで回転"),
                    WIN_Y + 4, INK_DIM, false);
        }
    }

    /** fix476: small procedural padlock (shackle + body). */
    private static void drawPadlock(GuiGraphics g, int x, int y) {
        int metal = 0xFFC8D2D8;
        int dark = 0xFF39424A;
        // Shackle.
        frame(g, x + 2, y, 6, 6, metal, 2);
        // Body.
        g.fill(x, y + 5, x + 10, y + 13, 0xFFE8B93D);
        frame(g, x, y + 5, 10, 8, dark, 1);
        // Keyhole.
        g.fill(x + 4, y + 7, x + 6, y + 9, dark);
        g.fill(x + 4, y + 9, x + 6, y + 11, dark);
    }

    /** fix476: guns whose _3d model has a baked-in scope
     *  (scope_* elements); they swap to _3d_iron while no optic
     *  is fitted. Hécate II is fixed-optic, never iron. */
    private static boolean bakedScopeGun(ResourceLocation id) {
        return switch (id.getPath()) {
            case "g3a3zf", "hecate_ii", "lee_enfield_no4_mk1t",
                    "m107a1", "m14_ebr", "m24", "m40a3", "msg90",
                    "ptrd1941", "r93_tactical2", "savage_110ba",
                    "vss" -> true;
            default -> false;
        };
    }

    /**
     * fix267: draw the gun's 3D held model ({@code <item>_3d},
     * the model the saomod:held override swaps in while held;
     * the predicate is 0 on screens, so fetch it directly, like
     * ThrownWeaponRenderer does for the twin wing blade).
     * The model runs stock (-X) to muzzle (+X) with the
     * magazine below; a slow yaw sway plus a slight roll shows
     * the top and thickness. Returns false (flat-icon fallback)
     * if the model is missing.
     */
    private boolean renderGun3d(GuiGraphics g, ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) {
            return false;
        }
        // fix355: preview the chosen skin variant model.
        // fix476: a baked-scope gun with no optic fitted shows
        // its iron-sight variant; with an optic it shows the
        // scoped _3d model (the baked scope is the optic).
        boolean ironVariant = bakedScopeGun(id)
                && EquipmentData.optic(stack) == null;
        BakedModel model = mc.getModelManager().getModel(
                new ModelResourceLocation(id.getNamespace(),
                        id.getPath() + "_3d"
                                + (ironVariant ? "_iron" : "")
                                + GunSkin.of(stack).modelSuffix(),
                        "inventory"));
        if (model == mc.getModelManager().getMissingModel()) {
            return false;
        }
        double sway = gunRotated ? 0.0
                : Math.sin(System.currentTimeMillis() / 900.0);
        g.pose().pushPose();
        g.pose().translate(GUN_CX, GUN_CY - 2, 150);
        // GUI item convention: model units to pixels, Y flipped
        // so model up is screen up.
        g.pose().scale(GUN_3D_SCALE, -GUN_3D_SCALE, GUN_3D_SCALE);
        // fix314: cursor drag rotates the model a full 360
        // degrees (yaw unbounded, pitch clamped); attachment
        // parts are drawn in the same pose and follow along.
        g.pose().mulPose(Axis.YP.rotationDegrees(
                (float) (-14.0 + sway * 10.0) + gunYaw));
        g.pose().mulPose(Axis.XP.rotationDegrees(12.0F + gunPitch));
        Lighting.setupFor3DItems();
        RenderSystem.enableDepthTest();
        MultiBufferSource.BufferSource buffers =
                mc.renderBuffers().bufferSource();
        mc.getItemRenderer().render(stack, ItemDisplayContext.GUI,
                false, g.pose(), buffers, 15728880,
                OverlayTexture.NO_OVERLAY, model);
        // fix272: installed attachments as 3D parts on the gun,
        // in the same pose, so they sway with it. Read from the
        // menu slots, so a part appears the moment it is put in
        // and disappears the moment it is taken out.
        renderAttachmentParts(g, buffers);
        buffers.endBatch();
        Lighting.setupForFlatItems();
        g.pose().popPose();
        return true;
    }

    /** White texture tinted per part (same trick as the
     *  prediction line in ClientSetup). */
    private static final ResourceLocation PART_TEXTURE =
            new ResourceLocation("minecraft",
                    "textures/block/white_concrete.png");

    /**
     * fix272: draw each installed attachment as boxes in gun
     * model space (0..16, stock at x=0, muzzle at x=16, up is
     * +y, thickness centred on z=8 -- the space every
     * {@code <item>_3d} model is built in). One recognisable
     * part per attachment kind, so swapping kinds (red dot vs
     * scope, suppressor vs compensator, ...) also reads on
     * the gun. Empty slot = no part.
     * fix476: the optic part is drawn from the fitted GunOptic
     * (all ten kinds, tube length by magnification, digital
     * accent orange), except on baked-scope guns whose scoped
     * _3d model already shows it.
     */
    private void renderAttachmentParts(GuiGraphics g,
                                       MultiBufferSource buffers) {
        VertexConsumer vc = buffers.getBuffer(
                RenderType.entityCutoutNoCull(PART_TEXTURE));
        ItemStack equipment = menu.equipmentStack();
        ResourceLocation equipmentId = equipment.isEmpty() ? null
                : ForgeRegistries.ITEMS.getKey(equipment.getItem());
        boolean bakedScope = equipmentId != null
                && bakedScopeGun(equipmentId);
        for (GunAttachmentItem.Slot slot
                : GunAttachmentItem.Slot.values()) {
            ItemStack part = menu.slots.get(1 + slot.ordinal())
                    .getItem();
            if (part.isEmpty()) {
                continue;
            }
            ResourceLocation id =
                    ForgeRegistries.ITEMS.getKey(part.getItem());
            if (id == null) {
                continue;
            }
            if (slot == GunAttachmentItem.Slot.OPTIC) {
                GunOptic optic = EquipmentData.optic(equipment);
                if (optic != null && !bakedScope
                        && equipment.getItem()
                                instanceof GunItem equipGun) {
                    drawOpticPart(g, vc, equipGun.gunClass(),
                            optic);
                }
                continue;
            }
            switch (id.getPath()) {
                case "suppressor" -> {
                    box(g, vc, 15.8, 8.7, 7.1, 19.2, 10.5, 8.9, 0x3A3F45);
                    box(g, vc, 16.2, 8.55, 6.95, 16.6, 10.65, 9.05, 0x2A2E33);
                    box(g, vc, 18.6, 8.55, 6.95, 19.0, 10.65, 9.05, 0x2A2E33);
                    box(g, vc, 19.2, 9.3, 7.7, 19.35, 9.9, 8.3, 0x101214);
                }
                case "compensator" -> {
                    box(g, vc, 15.8, 8.8, 7.2, 17.4, 10.4, 8.8, 0x8A9299);
                    box(g, vc, 16.2, 10.4, 7.5, 16.5, 10.75, 8.5, 0x5A6167);
                    box(g, vc, 16.8, 10.4, 7.5, 17.1, 10.75, 8.5, 0x5A6167);
                    box(g, vc, 17.4, 9.3, 7.7, 17.55, 9.9, 8.3, 0x101214);
                }
                case "vertical_grip" -> {
                    box(g, vc, 10.8, 7.6, 7.4, 11.8, 8.4, 8.6, 0x2A2E33);
                    box(g, vc, 11.0, 5.2, 7.4, 11.7, 7.8, 8.6, 0x3A3F45);
                    box(g, vc, 10.9, 4.9, 7.3, 11.8, 5.3, 8.7, 0x2A2E33);
                }
                case "bipod" -> {
                    box(g, vc, 12.2, 7.6, 7.4, 13.2, 8.4, 8.6, 0x2A2E33);
                    box(g, vc, 12.5, 6.2, 6.7, 13.0, 7.8, 7.2, 0x3A3F45);
                    box(g, vc, 12.5, 6.2, 8.8, 13.0, 7.8, 9.3, 0x3A3F45);
                    box(g, vc, 12.5, 4.6, 5.9, 13.0, 6.4, 6.4, 0x3A3F45);
                    box(g, vc, 12.5, 4.6, 9.6, 13.0, 6.4, 10.1, 0x3A3F45);
                    box(g, vc, 12.3, 4.3, 5.7, 13.2, 4.7, 6.6, 0x2A2E33);
                    box(g, vc, 12.3, 4.3, 9.4, 13.2, 4.7, 10.3, 0x2A2E33);
                }
                case "extended_magazine" -> {
                    box(g, vc, 7.0, 3.2, 7.3, 8.6, 7.6, 8.7, 0x3A3F45);
                    box(g, vc, 7.3, 1.2, 7.3, 8.9, 3.4, 8.7, 0x3A3F45);
                    box(g, vc, 6.95, 5.6, 7.25, 8.65, 5.85, 8.75, 0x2A2E33);
                    box(g, vc, 6.95, 4.0, 7.25, 8.65, 4.25, 8.75, 0x2A2E33);
                    box(g, vc, 7.25, 2.4, 7.25, 8.95, 2.65, 8.75, 0x2A2E33);
                    box(g, vc, 7.1, 0.9, 7.2, 9.0, 1.3, 8.8, 0x2A2E33);
                }
                case "quickdraw_magazine" -> {
                    box(g, vc, 7.1, 3.8, 7.3, 8.5, 7.6, 8.7, 0x4A5058);
                    box(g, vc, 7.05, 4.6, 7.25, 8.55, 5.4, 8.75, 0xE8A33D);
                    box(g, vc, 7.0, 3.5, 7.2, 8.6, 3.9, 8.8, 0x2A2E33);
                }
                case "tactical_stock" -> {
                    box(g, vc, 1.2, 9.2, 7.5, 2.6, 9.9, 8.5, 0x2A2E33);
                    box(g, vc, -1.8, 7.8, 7.2, 1.2, 10.8, 8.8, 0x3A3F45);
                    box(g, vc, -1.6, 10.8, 7.4, 0.8, 11.5, 8.6, 0x2A2E33);
                    box(g, vc, -2.2, 7.4, 7.1, -1.8, 11.2, 8.9, 0x101214);
                }
                case "lightweight_stock" -> {
                    box(g, vc, -1.8, 10.0, 7.4, 1.4, 10.7, 8.6, 0x9A8F7A);
                    box(g, vc, -1.8, 7.9, 7.4, 1.0, 8.5, 8.6, 0x9A8F7A);
                    box(g, vc, -2.1, 7.7, 7.3, -1.7, 10.9, 8.7, 0x7A705C);
                }
                default -> {
                    // Unknown attachment kind: no part drawn.
                }
            }
        }
    }

    /** fix476: fitted optic as boxes on the centre gun,
     *  centred on the rail (same anchor as the held model,
     *  GunOpticRenderer.railAnchor). 1x optics are an open
     *  frame; tube scopes grow longer with magnification;
     *  digital-threat glass is orange. */
    private static void drawOpticPart(GuiGraphics g,
                                      VertexConsumer vc,
                                      GunItem.GunClass gunClass,
                                      GunOptic optic) {
        int body = 0x2A2E33;
        int dark = 0x1C2024;
        int glass = optic.digitalThreat() ? 0xFF7733 : 0x35B6F2;
        int mag = optic.maxMagnification();
        double[] anchor = GunOpticRenderer.railAnchor(gunClass);
        double cx = anchor[0];
        double base = anchor[1];
        if (mag <= 1) {
            box(g, vc, cx - 0.8, base, 7.4, cx + 0.8, base + 0.5,
                    8.6, body);
            box(g, vc, cx - 0.7, base + 0.5, 7.4, cx - 0.3,
                    base + 2.0, 8.6, body);
            box(g, vc, cx + 0.3, base + 0.5, 7.4, cx + 0.7,
                    base + 2.0, 8.6, body);
            box(g, vc, cx - 0.7, base + 1.7, 7.4, cx + 0.7,
                    base + 2.1, 8.6, body);
            box(g, vc, cx - 0.1, base + 0.6, 7.5, cx + 0.1,
                    base + 1.7, 8.5,
                    optic.digitalThreat() ? 0xFF5533 : 0xE83A30);
            return;
        }
        double len = 2.2 + Math.min(2.4, mag * 0.28);
        double x0 = cx - len / 2.0;
        double x1 = cx + len / 2.0;
        box(g, vc, x0 + 0.4, base, 7.75, x0 + 0.8, base + 0.7,
                8.25, dark);
        box(g, vc, x1 - 0.8, base, 7.75, x1 - 0.4, base + 0.7,
                8.25, dark);
        box(g, vc, x0, base + 0.65, 7.6, x1, base + 1.35, 8.4,
                body);
        box(g, vc, x1, base + 0.45, 7.45, x1 + 0.75, base + 1.55,
                8.55, body);
        box(g, vc, x1 + 0.75, base + 0.65, 7.65, x1 + 0.9,
                base + 1.35, 8.35, glass);
        box(g, vc, x0 - 0.55, base + 0.55, 7.55, x0, base + 1.45,
                8.45, dark);
        box(g, vc, cx - 0.3, base + 1.35, 7.7, cx + 0.3,
                base + 1.95, 8.3, dark);
    }

    /** One shaded box in gun model space (see
     *  {@link #renderAttachmentParts}). Model units map to the
     *  item renderer's local space the same way the baked
     *  model does (gui display scale 0.95, centred on 8). */
    private static void box(GuiGraphics g, VertexConsumer vc,
                            double x0, double y0, double z0,
                            double x1, double y1, double z1, int rgb) {
        double[][] c = {
                {x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0},
                {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
        int[][] faces = {
                {4, 5, 6, 7}, {1, 0, 3, 2}, {5, 1, 2, 6},
                {0, 4, 7, 3}, {7, 6, 2, 3}, {0, 1, 5, 4}};
        float[][] normals = {
                {0, 0, 1}, {0, 0, -1}, {1, 0, 0},
                {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
        float[] shade = {1.0F, 0.55F, 0.8F, 0.65F, 1.12F, 0.45F};
        var pose = g.pose().last();
        for (int f = 0; f < faces.length; f++) {
            int r = Math.min(255, (int) (((rgb >> 16) & 0xFF) * shade[f]));
            int gg = Math.min(255, (int) (((rgb >> 8) & 0xFF) * shade[f]));
            int b = Math.min(255, (int) ((rgb & 0xFF) * shade[f]));
            for (int v : faces[f]) {
                vc.vertex(pose.pose(),
                                (float) ((c[v][0] / 16.0 - 0.5) * 0.95),
                                (float) ((c[v][1] / 16.0 - 0.5) * 0.95),
                                (float) ((c[v][2] / 16.0 - 0.5) * 0.95))
                        .color(r, gg, b, 255)
                        .uv(0.5F, 0.5F)
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(15728880)
                        .normal(pose.normal(), normals[f][0],
                                normals[f][1], normals[f][2])
                        .endVertex();
            }
        }
    }

    private static String effectLine(ItemStack stack) {
        if (stack.isEmpty()) {
            return "";
        }
        if (stack.getItem() instanceof GunItem gun
                && gun.gunClass() != GunItem.GunClass.LIGHTBLADE) {
            return gun.categoryLabel() + " 威力 "
                    + String.format("%.1f", gun.gunDamage(stack))
                    + " 弾倉 " + GunItem.magazineOf(stack)
                    + "/" + gun.magazineSize(stack);
        }
        return "";
    }

    private void drawCentered(GuiGraphics g, String text, int cx, int y,
                              int color) {
        g.drawString(font, text, cx - font.width(text) / 2, y, color, false);
    }

    private static void frame(GuiGraphics g, int x, int y, int w, int h,
                              int color, int t) {
        g.fill(x, y, x + w, y + t, color);
        g.fill(x, y + h - t, x + w, y + h, color);
        g.fill(x, y, x + t, y + h, color);
        g.fill(x + w - t, y, x + w, y + h, color);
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

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double rx = mouseX - leftPos;
        double ry = mouseY - topPos;
        // fix317: header tabs.
        if (button == 0 && ry >= TAB_Y && ry < TAB_Y + TAB_H) {
            if (rx >= TAB_SKILL_X && rx < TAB_SKILL_X + TAB_SKILL_W) {
                skillTab = true;
                return true;
            }
            if (rx >= TAB_GUN_X && rx < TAB_GUN_X + TAB_GUN_W) {
                if (menu.attachmentsLocked()) {
                    if (minecraft != null && minecraft.player != null) {
                        minecraft.player.displayClientMessage(
                                Component.literal(
                                        "GGOカスタマイズは未開放。"
                                                + "総督府のシノンに話しかけよう"),
                                true);
                    }
                } else {
                    skillTab = false;
                }
                return true;
            }
        }
        // fix317: on the skill tab the panel owns the gun area;
        // equipment / inventory below keep working as slots.
        if (skillTab && skillPanel.mouseClicked(rx, ry, button,
                mouseX, mouseY)) {
            return true;
        }
        // fix355: skin swatches. Optimistic local apply for an
        // instant preview; the server re-validates and its
        // broadcast is authoritative.
        if (!skillTab && button == 0
                && EquipmentData.isAttachableGun(
                        menu.equipmentStack())) {
            for (GunSkin skin : GunSkin.values()) {
                int cx = SKIN_GRID_X
                        + (skin.ordinal() % 4) * SKIN_CELL;
                int cy = SKIN_GRID_Y
                        + (skin.ordinal() / 4) * SKIN_CELL;
                if (rx >= cx && rx < cx + SKIN_SWATCH
                        && ry >= cy && ry < cy + SKIN_SWATCH) {
                    GunSkin.apply(menu.equipmentStack(),
                            skin.ordinal());
                    if (minecraft != null
                            && minecraft.gameMode != null) {
                        minecraft.gameMode.handleInventoryButtonClick(
                                menu.containerId, skin.ordinal());
                        minecraft.getSoundManager().play(
                                net.minecraft.client.resources.sounds
                                        .SimpleSoundInstance.forUI(
                                                net.minecraft.sounds
                                                        .SoundEvents
                                                        .UI_BUTTON_CLICK,
                                                1.0F));
                    }
                    return true;
                }
            }
        }
        // Enlarged click areas: each 26px slot frame acts as its
        // slot (equipment chip left of the inventory, fix314).
        // The centre gun window is display-only: dragging there
        // rotates the 3D model (mouseDragged).
        if (button == 0 || button == 1) {
            for (int i = 0; i < GunAttachmentItem.Slot.values().length; i++) {
                int[] pos = GgoWorkbenchMenu.ATTACH_POS[i];
                if (rx >= pos[0] - 6 && rx < pos[0] + 22
                        && ry >= pos[1] - 6 && ry < pos[1] + 22
                        && !(rx >= pos[0] && rx < pos[0] + 16
                                && ry >= pos[1] && ry < pos[1] + 16)) {
                    slotClicked(menu.slots.get(1 + i), 1 + i, button,
                            ClickType.PICKUP);
                    return true;
                }
            }
            if (rx >= GgoWorkbenchMenu.EQUIP_X - 6
                    && rx < GgoWorkbenchMenu.EQUIP_X + 22
                    && ry >= GgoWorkbenchMenu.EQUIP_Y - 6
                    && ry < GgoWorkbenchMenu.EQUIP_Y + 22
                    && !(rx >= GgoWorkbenchMenu.EQUIP_X
                            && rx < GgoWorkbenchMenu.EQUIP_X + 16
                            && ry >= GgoWorkbenchMenu.EQUIP_Y
                            && ry < GgoWorkbenchMenu.EQUIP_Y + 16)) {
                slotClicked(menu.slots.get(0), 0, button,
                        ClickType.PICKUP);
                return true;
            }
            if (button == 0 && rx >= WIN_X && rx < WIN_X + WIN_W
                    && ry >= WIN_Y && ry < WIN_Y + WIN_H
                    && EquipmentData.isAttachableGun(
                            menu.equipmentStack())) {
                // Start of a model-rotation drag; swallow the
                // click so no slot action fires.
                gunDragging = true;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /**
     * fix314: dragging inside the gun window rotates the 3D
     * model with the cursor -- horizontal drag turns it a
     * full 360 degrees (yaw wraps freely, no stop), vertical
     * drag tilts it (clamped so it cannot flip over).
     */
    @Override
    public boolean mouseDragged(double mouseX, double mouseY,
                                int button, double dragX,
                                double dragY) {
        if (skillTab && skillPanel.mouseDragged(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0 && gunDragging
                && EquipmentData.isAttachableGun(
                        menu.equipmentStack())) {
            gunYaw += (float) (dragX * 0.9);
            gunPitch = Math.max(-55.0F, Math.min(55.0F,
                    gunPitch + (float) (dragY * 0.6)));
            gunRotated = true;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button,
                dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY,
                                 int button) {
        if (skillTab && skillPanel.mouseReleased(mouseX - leftPos,
                mouseY - topPos, button)) {
            return true;
        }
        if (button == 0 && gunDragging) {
            gunDragging = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY,
                                 double delta) {
        if (skillTab && skillPanel.mouseScrolled(mouseX - leftPos,
                mouseY - topPos, delta)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    /** fix319: ←/→ keys also cycle the centre skill image
     *  among the left set slots (same as the ◀ ▶ bar). */
    @Override
    public boolean keyPressed(int keyCode, int scanCode,
                              int modifiers) {
        if (skillTab && (keyCode == 262 || keyCode == 263)) {
            skillPanel.cyclePreview(keyCode == 262 ? 1 : -1);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** fix317: [銃] / [ソードスキル] header tabs. The gun tab
     *  is greyed while GGOカスタマイズ is still locked. */
    private void renderTabs(GuiGraphics g) {
        boolean locked = menu.attachmentsLocked();
        g.fill(leftPos + TAB_GUN_X, topPos + TAB_Y,
                leftPos + TAB_GUN_X + TAB_GUN_W,
                topPos + TAB_Y + TAB_H,
                !skillTab ? BLUE_BAR : 0xD81A2128);
        frame(g, leftPos + TAB_GUN_X, topPos + TAB_Y,
                TAB_GUN_W, TAB_H, FRAME_DIM, 1);
        drawCentered(g, "銃", leftPos + TAB_GUN_X + TAB_GUN_W / 2,
                topPos + TAB_Y + 4, locked ? TEXT_DIM : TEXT);
        g.fill(leftPos + TAB_SKILL_X, topPos + TAB_Y,
                leftPos + TAB_SKILL_X + TAB_SKILL_W,
                topPos + TAB_Y + TAB_H,
                skillTab ? BLUE_BAR : 0xD81A2128);
        frame(g, leftPos + TAB_SKILL_X, topPos + TAB_Y,
                TAB_SKILL_W, TAB_H, FRAME_DIM, 1);
        drawCentered(g, "ソードスキル",
                leftPos + TAB_SKILL_X + TAB_SKILL_W / 2,
                topPos + TAB_Y + 4, TEXT);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY,
                       float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        // fix317: skill-set panel over the gun area + header tabs.
        if (skillTab) {
            ItemStack sword = minecraft != null
                    && minecraft.player != null
                    && !minecraft.player.getMainHandItem().isEmpty()
                    ? minecraft.player.getMainHandItem()
                    : menu.equipmentStack();
            skillPanel.render(g, leftPos, topPos, mouseX, mouseY, sword);
        }
        renderTabs(g);
        // fix355: skin swatch hover name.
        if (!skillTab && EquipmentData.isAttachableGun(
                menu.equipmentStack())) {
            for (GunSkin skin : GunSkin.values()) {
                int cx = leftPos + SKIN_GRID_X
                        + (skin.ordinal() % 4) * SKIN_CELL;
                int cy = topPos + SKIN_GRID_Y
                        + (skin.ordinal() / 4) * SKIN_CELL;
                if (mouseX >= cx && mouseX < cx + SKIN_SWATCH
                        && mouseY >= cy
                        && mouseY < cy + SKIN_SWATCH) {
                    g.renderTooltip(font,
                            Component.literal("スキン: " + skin.displayLabel()),
                            mouseX, mouseY);
                    return;
                }
            }
        }
        if (skillTab && mouseY - topPos < SkillSetPanel.Y
                + SkillSetPanel.H) {
            skillPanel.renderTooltip(g, leftPos, topPos, mouseX, mouseY);
        } else {
            renderTooltip(g, mouseX, mouseY);
        }
    }
}
