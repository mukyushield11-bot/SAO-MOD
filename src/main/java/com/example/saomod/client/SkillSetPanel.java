package com.example.saomod.client;

import com.example.saomod.ability.SkillTree;
import com.example.saomod.ability.SwordSkill;
import com.example.saomod.network.ModNetwork;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * fix317: sword-skill set panel inside the Customize frame
 * (GgoWorkbenchScreen), moved out of ステイシアの窓 at the user's
 * request (「ステイシアの窓じゃなくてカスタマイズの枠に
 * ソードスキルセットを作って」). Four motion-slot chips
 * (通常 / 走り / 空中・落下 / スニーク, fix270) over a tray of
 * learned-skill icons: drag an icon onto a chip to set it
 * (click-select then chip-click also works), click a セット中
 * chip or drag it out to reset it, drag it onto another chip
 * to move it (fix316 behaviour, carried over unchanged).
 * Wheel over the tray scrolls its icon rows. Layout follows
 * the user's sketch (image-0cac2eba.png): the four motion
 * slots as a 2x2 block on the left, the sword in a tall
 * centre box, skill icons on the right, inventory along the
 * bottom. fix319 (sketch image-34500330.png): the centre
 * sword / skill image is NOT driven by the icon tray -- the
 * bar under the centre box has ◀ ▶ arrows that choose among
 * the skills already set in the left motion slots, and the
 * centre shows that slot's skill image (sword + motion
 * lines) and name. fix321: the selector bar shows the
 * slot and the name of the sword skill set in it
 * (「通常 《ソニックリープ》」), not a position count
 * (「通常 1/2」ではなく、通常に入れてるソードスキルの
 * 名前表示). The left slots are icon boxes holding the
 * set skill's icon, with the motion name under each box
 * (左アイコンセット、下に操作名; sketch
 * image-d2e648da.png). Drawn in the
 * Customize black/blue palette; server validation is the
 * existing SkillSetPacket path.
 */
public class SkillSetPanel {

    // Customize (GGO) palette, matching GgoWorkbenchScreen.
    private static final int PANEL = 0xF2141D24;
    private static final int FRAME = 0xFF35B6F2;
    private static final int FRAME_DIM = 0xFF35505E;
    private static final int TEXT = 0xFFF2F7FA;
    private static final int TEXT_DIM = 0xFF9FB4C0;
    private static final int GOLD = 0xFFFFD75E;

    /** Panel area, relative to the screen's leftPos/topPos. It
     *  covers the gun window + attachment slots; the equipment
     *  panel and inventory strip below stay visible. */
    public static final int X = 14, Y = 28, W = 352, H = 136;
    // Sketch layout: 2x2 motion chips left, sword centre,
    // skill icons right.
    // fix321: left slots are icon boxes (set skill icon)
    // with the motion name under each box.
    private static final int CHIP_X = 20, CHIP_Y = 44;
    private static final int CHIP_W = 54, CHIP_H = 40, CHIP_GAP = 4;
    private static final int CHIP_ICON = 26;
    private static final int SWORD_X = 140, SWORD_Y = 44;
    private static final int SWORD_W = 68, SWORD_H = 88;
    private static final int ICON = 20, ICON_COLS = 7, ICON_ROWS = 3;
    private static final int ICON_X = 222, ICON_Y = 58;
    // fix319: selector bar under the centre box (sketch
    // image-34500330.png): ◀ [slot 《skill》] ▶, choosing
    // among the skills set in the left motion slots only.
    // fix321: wider than the centre box so the set skill's
    // name fits (no n/m count).
    private static final int SEL_Y = SWORD_Y + SWORD_H + 2;
    private static final int SEL_H = 12, ARROW_W = 12;
    private static final int SEL_X = SWORD_X - 32;
    private static final int SEL_W = SWORD_W + 64;

    /** fix431: resolved lazily in render -- Screen.font is
     *  still null in the screen constructor (it is assigned
     *  in Screen.init), so capturing it there crashed the
     *  skill-set tab with an NPE in Font.width. */
    private Font font;

    private Font font() {
        if (font == null) {
            font = Minecraft.getInstance().font;
        }
        return font;
    }
    /** Skill being dragged (from the tray or a set chip). */
    private SwordSkill dragSkill;
    private SkillTree.MotionSlot dragFromSlot;
    private double dragX, dragY, dragStartX, dragStartY;
    private boolean dragMoved;
    /** Click-selected skill: next chip click sets it. */
    private SwordSkill selectedSkill;
    private int trayScroll; // in icon rows
    /** fix319: motion slot shown in the centre box, chosen
     *  with the ◀ ▶ arrows under it (-1 = first set slot). */
    private int previewSlot = -1;

    public SkillSetPanel() {
    }

    public boolean dragging() {
        return dragSkill != null;
    }

    private void sendSkillSet(SkillTree.MotionSlot slot, String skillId) {
        ModNetwork.CHANNEL.sendToServer(
                new ModNetwork.SkillSetPacket(slot.ordinal(), skillId));
    }

    /** fix465: Learned skills that can be attached to the
     *  weapon currently held (creative: all learned check
     *  skipped, weapon check kept). Skills that cannot be
     *  attached to this weapon are not shown at all. */
    private List<SwordSkill> pickerSkills() {
        Minecraft mc = Minecraft.getInstance();
        boolean creative = mc.player != null && mc.player.isCreative();
        List<SwordSkill> out = new ArrayList<>();
        if (mc.player == null) {
            return out;
        }
        for (SwordSkill.Category category : SwordSkill.Category.values()) {
            for (SwordSkill skill : SwordSkill.byCategory(category)) {
                if ((creative || SkillClientState.isLearned(skill))
                        && SkillTree.canUseWithHeld(mc.player, skill)) {
                    out.add(skill);
                }
            }
        }
        return out;
    }

    private int trayMaxScroll() {
        int rows = (pickerSkills().size() + ICON_COLS - 1) / ICON_COLS;
        return Math.max(0, rows - ICON_ROWS);
    }

    private static int chipX(SkillTree.MotionSlot slot) {
        return CHIP_X + (slot.ordinal() % 2) * (CHIP_W + CHIP_GAP);
    }

    private static int chipY(SkillTree.MotionSlot slot) {
        return CHIP_Y + (slot.ordinal() / 2) * (CHIP_H + CHIP_GAP);
    }

    private SkillTree.MotionSlot chipAt(double rx, double ry) {
        for (SkillTree.MotionSlot slot : SkillTree.MotionSlot.values()) {
            int cx = chipX(slot);
            int cy = chipY(slot);
            if (rx >= cx && rx < cx + CHIP_W
                    && ry >= cy && ry < cy + CHIP_H) {
                return slot;
            }
        }
        return null;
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

    /** Motion slots that currently have a skill set, in
     *  slot order -- the only choices for the centre image. */
    private List<SkillTree.MotionSlot> setSlots() {
        List<SkillTree.MotionSlot> out = new ArrayList<>();
        for (SkillTree.MotionSlot slot : SkillTree.MotionSlot.values()) {
            if (SkillClientState.setSkill(slot) != null) {
                out.add(slot);
            }
        }
        return out;
    }

    /** Slot whose skill the centre box shows, or null when
     *  nothing is set on the left. Falls back to the first
     *  set slot when the chosen one was reset. */
    private SkillTree.MotionSlot previewSlot() {
        List<SkillTree.MotionSlot> set = setSlots();
        if (set.isEmpty()) {
            return null;
        }
        for (SkillTree.MotionSlot slot : set) {
            if (slot.ordinal() == previewSlot) {
                return slot;
            }
        }
        return set.get(0);
    }

    /** fix319: ◀ ▶ under the centre box cycle the set slots. */
    public void cyclePreview(int dir) {
        List<SkillTree.MotionSlot> set = setSlots();
        if (set.isEmpty()) {
            return;
        }
        SkillTree.MotionSlot current = previewSlot();
        int index = Math.max(0, set.indexOf(current));
        index = Math.floorMod(index + dir, set.size());
        previewSlot = set.get(index).ordinal();
    }

    private boolean arrowAt(double rx, double ry, int dir) {
        int ax = dir < 0 ? SEL_X - ARROW_W - 2
                : SEL_X + SEL_W + 2;
        return rx >= ax && rx < ax + ARROW_W
                && ry >= SEL_Y && ry < SEL_Y + SEL_H;
    }

    /** Returns true when the click was consumed by the panel. */
    public boolean mouseClicked(double rx, double ry, int button,
                                double mouseX, double mouseY) {
        if (button == 0 && arrowAt(rx, ry, -1)) {
            cyclePreview(-1);
            return true;
        }
        if (button == 0 && arrowAt(rx, ry, 1)) {
            cyclePreview(1);
            return true;
        }
        if (button == 0) {
            SwordSkill icon = traySkillAt(rx, ry);
            if (icon != null) {
                dragSkill = icon;
                dragFromSlot = null;
                dragMoved = false;
                dragStartX = mouseX;
                dragStartY = mouseY;
                dragX = mouseX;
                dragY = mouseY;
                selectedSkill = icon;
                return true;
            }
        }
        SkillTree.MotionSlot slot = chipAt(rx, ry);
        if (slot != null) {
            if (button == 0 && selectedSkill != null) {
                sendSkillSet(slot, selectedSkill.id);
                previewSlot = slot.ordinal();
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
        // Swallow clicks inside the panel so the attachment
        // slots underneath never fire.
        return rx >= X && rx < X + W && ry >= Y && ry < Y + H;
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button) {
        if (dragSkill != null && button == 0) {
            dragX = mouseX;
            dragY = mouseY;
            if (Math.abs(mouseX - dragStartX) > 4
                    || Math.abs(mouseY - dragStartY) > 4) {
                dragMoved = true;
            }
            return true;
        }
        return false;
    }

    public boolean mouseReleased(double rx, double ry, int button) {
        if (dragSkill == null || button != 0) {
            return false;
        }
        SkillTree.MotionSlot target = chipAt(rx, ry);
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
                previewSlot = target.ordinal();
            }
            selectedSkill = null;
        } else if (target != null) {
            sendSkillSet(target, dragSkill.id);
            previewSlot = target.ordinal();
            selectedSkill = null;
        }
        dragSkill = null;
        dragFromSlot = null;
        dragMoved = false;
        return true;
    }

    public boolean mouseScrolled(double rx, double ry, double delta) {
        if (rx >= X && rx < X + W && ry >= Y && ry < Y + H) {
            trayScroll -= (int) Math.signum(delta);
            trayScroll = Math.max(0, Math.min(trayScroll, trayMaxScroll()));
            return true;
        }
        return false;
    }

    public void render(GuiGraphics g, int leftPos, int topPos,
                       int mouseX, int mouseY, ItemStack swordStack) {
        int x = leftPos + X;
        int y = topPos + Y;
        g.fill(x, y, x + W, y + H, PANEL);
        frame(g, x, y, W, H, FRAME_DIM, 1);
        cornerBrackets(g, x, y, W, H);
        g.drawString(font(), "SWORD SKILL SET / ソードスキルセット",
                x + 8, y + 5, TEXT, false);
        Minecraft mc = Minecraft.getInstance();
        String hint = mc.player == null ? "アイコンをドラッグ→動作枠"
                : "武器種別 " + SkillTree.weaponSetKey(mc.player)
                        + " 用セット";
        g.drawString(font(), hint, x + W - 8 - font().width(hint),
                y + 5, TEXT_DIM, false);

        // Motion slots, 2x2 on the left: icon box holding
        // the set skill's icon, motion name under the box
        // (fix321, sketch image-d2e648da.png).
        SkillTree.MotionSlot shownSlot = previewSlot();
        for (SkillTree.MotionSlot slot : SkillTree.MotionSlot.values()) {
            int cx = leftPos + chipX(slot);
            int cy = topPos + chipY(slot);
            boolean hover = mouseX >= cx && mouseX < cx + CHIP_W
                    && mouseY >= cy && mouseY < cy + CHIP_H;
            boolean dropTarget = dragSkill != null && hover
                    && slot != dragFromSlot;
            SwordSkill set = SkillClientState.setSkill(slot);
            if (slot == dragFromSlot && dragMoved) {
                set = null; // preview as 空き while dragged out
            }
            boolean shown = slot == shownSlot;
            int ix = cx + (CHIP_W - CHIP_ICON) / 2;
            if (set != null) {
                drawSkillIcon(g, set, ix, cy, hover || dropTarget,
                        shown, CHIP_ICON);
                if (dropTarget || shown) {
                    frame(g, ix, cy, CHIP_ICON, CHIP_ICON,
                            dropTarget ? FRAME : GOLD, 2);
                }
            } else {
                g.fill(ix, cy, ix + CHIP_ICON, cy + CHIP_ICON,
                        dropTarget ? 0xD81E9BD8
                                : hover ? 0xAA1E3A4A : 0x66141D24);
                frame(g, ix, cy, CHIP_ICON, CHIP_ICON,
                        dropTarget || hover ? FRAME : FRAME_DIM,
                        dropTarget ? 2 : 1);
                drawCentered(g, "○", ix + CHIP_ICON / 2,
                        cy + CHIP_ICON / 2 - 4, TEXT_DIM);
            }
            // While dragging a set icon, other boxes say 移動
            // so reset vs move is obvious (fix321).
            if (dragFromSlot != null && dragMoved
                    && slot != dragFromSlot) {
                frame(g, ix, cy, CHIP_ICON, CHIP_ICON, FRAME, 2);
                g.fill(ix, cy + CHIP_ICON - 10, ix + CHIP_ICON,
                        cy + CHIP_ICON, 0xD81E9BD8);
                drawCentered(g, "⇄移動", ix + CHIP_ICON / 2,
                        cy + CHIP_ICON - 9, TEXT);
            }
            if (slot == dragFromSlot && dragMoved && hover) {
                g.fill(ix, cy + CHIP_ICON - 10, ix + CHIP_ICON,
                        cy + CHIP_ICON, 0xD83A4A54);
                drawCentered(g, "取消", ix + CHIP_ICON / 2,
                        cy + CHIP_ICON - 9, TEXT);
            }
            // Motion name under the icon box.
            drawCentered(g, (shown ? "▶ " : "") + slot.label,
                    cx + CHIP_W / 2, cy + CHIP_ICON + 3,
                    shown ? GOLD : set == null ? TEXT_DIM : TEXT);
        }

        // Centre box: the sword large with the skill image of
        // the left slot chosen by the ◀ ▶ selector under the
        // box (fix319; the icon tray no longer drives this).
        int bx = leftPos + SWORD_X;
        int by = topPos + SWORD_Y;
        g.fill(bx, by, bx + SWORD_W, by + SWORD_H, 0xE80A1016);
        frame(g, bx, by, SWORD_W, SWORD_H, FRAME_DIM, 1);
        cornerBrackets(g, bx, by, SWORD_W, SWORD_H);
        SwordSkill preview = shownSlot == null ? null
                : SkillClientState.setSkill(shownSlot);
        drawCentered(g, shownSlot == null ? "剣" : shownSlot.label,
                bx + SWORD_W / 2, by + 3,
                shownSlot == null ? TEXT_DIM : GOLD);
        if (swordStack != null && !swordStack.isEmpty()) {
            g.pose().pushPose();
            g.pose().translate(bx + SWORD_W / 2.0F, by + 34, 100);
            g.pose().scale(2.4F, 2.4F, 1.0F);
            g.renderItem(swordStack, -8, -8);
            g.pose().popPose();
            String name = swordStack.getHoverName().getString();
            if (font().width(name) > SWORD_W - 6) {
                name = font().plainSubstrByWidth(name, SWORD_W - 12) + "…";
            }
            drawCentered(g, name, bx + SWORD_W / 2, by + 54, TEXT);
        } else {
            drawCentered(g, "剣を持つと表示", bx + SWORD_W / 2,
                    by + 30, TEXT_DIM);
        }
        if (preview != null) {
            // Skill image: motion lines in the category colour
            // around where the sword is, not the tray icon.
            drawSkillMotion(g, preview, bx + SWORD_W / 2, by + 34);
            String name = "《" + preview.displayName + "》";
            if (font().width(name) > SWORD_W - 4) {
                name = font().plainSubstrByWidth(name, SWORD_W - 10) + "…";
            }
            drawCentered(g, name, bx + SWORD_W / 2, by + 72, GOLD);
            String sub = preview.category.label
                    + (preview.hits > 1
                            ? " " + preview.hits + "連撃" : "");
            drawCentered(g, sub, bx + SWORD_W / 2, by + 84, TEXT_DIM);
        } else {
            drawCentered(g, "左にセットすると", bx + SWORD_W / 2,
                    by + 72, TEXT_DIM);
            drawCentered(g, "ここに表示", bx + SWORD_W / 2,
                    by + 84, TEXT_DIM);
        }

        // fix319 selector bar under the centre box:
        // ◀ [slot 《skill》] ▶ (sketch image-34500330.png).
        // fix321: the bar names the sword skill set in the
        // shown slot (e.g. 通常 《ソニックリープ》), not
        // a position count like 通常 1/2.
        int selY = topPos + SEL_Y;
        boolean anySet = shownSlot != null && preview != null;
        for (int dir = -1; dir <= 1; dir += 2) {
            int ax = leftPos + (dir < 0 ? SEL_X - ARROW_W - 2
                    : SEL_X + SEL_W + 2);
            boolean hover = mouseX >= ax && mouseX < ax + ARROW_W
                    && mouseY >= selY && mouseY < selY + SEL_H;
            g.fill(ax, selY, ax + ARROW_W, selY + SEL_H,
                    hover && anySet ? 0xD81E9BD8 : 0xC8141D24);
            frame(g, ax, selY, ARROW_W, SEL_H,
                    hover && anySet ? FRAME : FRAME_DIM, 1);
            drawCentered(g, dir < 0 ? "◀" : "▶", ax + ARROW_W / 2,
                    selY + 2, anySet ? TEXT : TEXT_DIM);
        }
        int selX = leftPos + SEL_X;
        g.fill(selX, selY, selX + SEL_W, selY + SEL_H, 0xC8141D24);
        frame(g, selX, selY, SEL_W, SEL_H, FRAME_DIM, 1);
        String selText = !anySet ? "未セット"
                : shownSlot.label + " 《" + preview.displayName + "》";
        if (font().width(selText) > SEL_W - 6) {
            selText = font().plainSubstrByWidth(selText, SEL_W - 12) + "…";
        }
        drawCentered(g, selText, selX + SEL_W / 2, selY + 2,
                anySet ? GOLD : TEXT_DIM);

        // Learned-skill icon tray on the right.
        List<SwordSkill> skills = pickerSkills();
        trayScroll = Math.max(0, Math.min(trayScroll, trayMaxScroll()));
        String count = "開放 " + skills.size() + "件"
                + (trayMaxScroll() > 0
                        ? " ▼" + (trayScroll + 1) + "/"
                                + (trayMaxScroll() + 1) : "");
        g.drawString(font(), count, x + W - 8 - font().width(count),
                topPos + 40, FRAME, false);
        if (skills.isEmpty()) {
            drawCentered(g, "開放済みなし",
                    leftPos + ICON_X + 66, topPos + 84, TEXT_DIM);
            drawCentered(g, "Eメニュー Skills で解放",
                    leftPos + ICON_X + 66, topPos + 96, TEXT_DIM);
        }
        for (int i = 0; i < ICON_COLS * ICON_ROWS; i++) {
            int index = trayScroll * ICON_COLS + i;
            if (index >= skills.size()) {
                break;
            }
            SwordSkill skill = skills.get(index);
            int ix = leftPos + ICON_X + (i % ICON_COLS) * ICON;
            int iy = topPos + ICON_Y + (i / ICON_COLS) * ICON;
            boolean hover = mouseX >= ix && mouseX < ix + ICON - 2
                    && mouseY >= iy && mouseY < iy + ICON - 2;
            drawSkillIcon(g, skill, ix, iy, hover,
                    skill == selectedSkill);
        }
        // fix321: while dragging, the bottom strip spells
        // out what releasing here does (移動 / 取消 / セット),
        // coloured by outcome. fix323: the reset wording is
        // gone -- dropping outside a slot still resets, it
        // just shows no strip.
        SkillTree.MotionSlot dragTarget = dragSkill == null ? null
                : chipAt(mouseX - leftPos, mouseY - topPos);
        if (dragSkill != null && dragMoved) {
            String status = dragStatus(dragTarget);
            if (!status.isEmpty()) {
                int color = dragStatusColor(dragTarget);
                int bw = Math.max(200, font().width(status) + 20);
                int bx2 = x + (W - bw) / 2;
                g.fill(bx2, y + H - 15, bx2 + bw, y + H - 2,
                        0xE8141D24);
                frame(g, bx2, y + H - 15, bw, 13, color, 1);
                drawCentered(g, status, x + W / 2, y + H - 12,
                        color);
            }
        } else {
            drawCentered(g,
                    "アイコンをドラッグ: 他の枠へ＝移動　"
                            + "枠の外で離す＝リセット",
                    x + W / 2, y + H - 11, TEXT_DIM);
        }

        if (dragSkill != null) {
            renderDragGhost(g, dragTarget);
        }
    }

    public void renderTooltip(GuiGraphics g, int leftPos, int topPos,
                              int mouseX, int mouseY) {
        if (dragSkill != null) {
            return;
        }
        double rx = mouseX - leftPos;
        double ry = mouseY - topPos;
        SkillTree.MotionSlot slot = chipAt(rx, ry);
        if (slot != null) {
            SwordSkill set = SkillClientState.setSkill(slot);
            g.renderTooltip(font(), List.of(
                    Component.literal("動作枠: " + slot.label
                            + (slot == SkillTree.MotionSlot.NORMAL
                                    ? "（右長押し）" : "（左クリック）")),
                    Component.literal(set == null
                            ? "空き（武器の割当スキルが出る）"
                            : "セット中: 《" + set.displayName + "》")
                            .withStyle(ChatFormatting.GRAY),
                    Component.literal("アイコンをドラッグしてここへ / "
                            + "セット中クリック・外へドラッグ: リセット / "
                            + "他の枠へドラッグ: 移動")
                            .withStyle(ChatFormatting.DARK_GRAY)),
                    java.util.Optional.empty(), mouseX, mouseY);
            return;
        }
        SwordSkill skill = traySkillAt(rx, ry);
        if (skill != null) {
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
            g.renderTooltip(font(), lines, java.util.Optional.empty(),
                    mouseX, mouseY);
        }
    }

    /** What releasing the dragged icon over target does. */
    private String dragStatus(SkillTree.MotionSlot target) {
        if (dragFromSlot != null) {
            if (target == dragFromSlot) {
                return dragMoved ? "元の枠: 離すと取消"
                        : "クリック: リセット / ドラッグ: 移動";
            }
            if (target != null) {
                return "⇄ 離すと「" + target.label + "」へ移動";
            }
            // fix323: no reset wording; empty = show nothing.
            return "";
        }
        return target != null
                ? "離すと「" + target.label + "」にセット"
                : "左のアイコン枠へドラッグ";
    }

    private int dragStatusColor(SkillTree.MotionSlot target) {
        if (dragFromSlot != null && target == null) {
            return 0xFFFF6B6B; // reset: red
        }
        if (target != null && target != dragFromSlot) {
            return FRAME; // move / set: blue
        }
        return TEXT_DIM; // cancel / guidance
    }

    /** Dragged icon + name + outcome following the cursor. */
    private void renderDragGhost(GuiGraphics g,
                                 SkillTree.MotionSlot target) {
        int ix = (int) dragX - ICON / 2;
        int iy = (int) dragY - ICON / 2;
        drawSkillIcon(g, dragSkill, ix, iy, true, true);
        String name = "《" + dragSkill.displayName + "》";
        String status = dragStatus(target);
        int color = dragStatusColor(target);
        int tw = Math.max(font().width(name), font().width(status));
        int px = ix + ICON / 2 - tw / 2 - 3;
        // fix323: empty status (reset) shows the name only.
        int boxH = status.isEmpty() ? 12 : 23;
        g.fill(px, iy + ICON + 1, px + tw + 6, iy + ICON + 1 + boxH,
                0xD8141D24);
        frame(g, px, iy + ICON + 1, tw + 6, boxH, color, 1);
        drawCentered(g, name, ix + ICON / 2, iy + ICON + 3, GOLD);
        if (!status.isEmpty()) {
            drawCentered(g, status, ix + ICON / 2, iy + ICON + 14,
                    color);
        }
    }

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

    /** fix319: large skill image in the centre box -- motion
     *  lines in the category colour around the sword, by kind
     *  (slash arcs / thrust lines / multi strokes), slowly
     *  sweeping so it reads as the skill's motion. */
    private void drawSkillMotion(GuiGraphics g, SwordSkill skill,
                                 int cx, int cy) {
        int color = categoryColor(skill.category);
        int phase = (int) ((System.currentTimeMillis() / 90) % 8);
        switch (skill.kind) {
            case THRUST, RANGED -> {
                for (int i = -1; i <= 1; i++) {
                    line(g, cx - 26, cy + i * 9, cx + 24, cy + i * 9,
                            color);
                    line(g, cx + 16, cy + i * 9 - 5, cx + 26,
                            cy + i * 9, color);
                    line(g, cx + 16, cy + i * 9 + 5, cx + 26,
                            cy + i * 9, color);
                }
            }
            case MULTI -> {
                for (int i = 0; i < 3; i++) {
                    int off = (i - 1) * 10;
                    line(g, cx - 24 + off, cy + 20, cx + 14 + off,
                            cy - 20, color);
                }
            }
            case AOE, STUN_AOE, TAUNT -> {
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4 + phase * 0.12;
                    int x1 = cx + (int) Math.round(Math.cos(a) * 14);
                    int y1 = cy + (int) Math.round(Math.sin(a) * 14);
                    int x2 = cx + (int) Math.round(Math.cos(a) * 27);
                    int y2 = cy + (int) Math.round(Math.sin(a) * 27);
                    line(g, x1, y1, x2, y2, color);
                }
            }
            case DASH -> {
                for (int i = -1; i <= 1; i++) {
                    line(g, cx - 28, cy + i * 10, cx - 2,
                            cy + i * 10, color);
                }
                line(g, cx + 2, cy - 14, cx + 24, cy, color);
                line(g, cx + 2, cy + 14, cx + 24, cy, color);
            }
            case DEFENSE -> {
                frame(g, cx - 20, cy - 22, 40, 34, color, 2);
                line(g, cx - 20, cy + 12, cx, cy + 24, color);
                line(g, cx + 20, cy + 12, cx, cy + 24, color);
            }
            default -> {
                // SLASH / DISARM: two sweeping arcs.
                for (int i = 0; i <= 14; i++) {
                    double a = -2.2 + i * 0.16 + phase * 0.03;
                    int px = cx + (int) Math.round(Math.cos(a) * 26);
                    int py = cy + (int) Math.round(Math.sin(a) * 26);
                    g.fill(px - 1, py - 1, px + 2, py + 2, color);
                    double b = 0.9 - i * 0.16 + phase * 0.03;
                    int qx = cx + (int) Math.round(Math.cos(b) * 20);
                    int qy = cy + (int) Math.round(Math.sin(b) * 20);
                    g.fill(qx - 1, qy - 1, qx + 2, qy + 2, color);
                }
            }
        }
    }

    /** Skill icon at a larger size (left set slots, fix321),
     *  scaled from the 18px tray icon. */
    private void drawSkillIcon(GuiGraphics g, SwordSkill skill, int ix,
                               int iy, boolean hover, boolean selected,
                               int size) {
        float scale = size / (float) (ICON - 2);
        g.pose().pushPose();
        g.pose().translate(ix, iy, 0);
        g.pose().scale(scale, scale, 1.0F);
        drawSkillIcon(g, skill, 0, 0, hover, selected);
        g.pose().popPose();
    }

    /** 18px skill icon: category-coloured frame + kind
     *  pictogram, gold corner dot when set in some slot. */
    private void drawSkillIcon(GuiGraphics g, SwordSkill skill, int ix,
                               int iy, boolean hover, boolean selected) {
        int size = ICON - 2;
        int color = categoryColor(skill.category);
        g.fill(ix, iy, ix + size, iy + size,
                hover ? 0xD81E9BD8 : 0xC8141D24);
        frame(g, ix, iy, size, size,
                selected ? FRAME : hover ? TEXT : color,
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
        for (SkillTree.MotionSlot slot : SkillTree.MotionSlot.values()) {
            if (SkillClientState.setSkill(slot) == skill) {
                g.fill(ix + size - 4, iy + 1, ix + size - 1, iy + 4, GOLD);
                break;
            }
        }
    }

    private void drawCentered(GuiGraphics g, String text, int cx, int y,
                              int color) {
        g.drawString(font(), text, cx - font().width(text) / 2, y, color, false);
    }

    private static void frame(GuiGraphics g, int x, int y, int w, int h,
                              int color, int t) {
        g.fill(x, y, x + w, y + t, color);
        g.fill(x, y + h - t, x + w, y + h, color);
        g.fill(x, y, x + t, y + h, color);
        g.fill(x + w - t, y, x + w, y + h, color);
    }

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

    /** Thick pixel line (Bresenham, 2px brush). */
    private static void line(GuiGraphics g, int x1, int y1, int x2, int y2,
                             int color) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        if (steps == 0) {
            g.fill(x1, y1, x1 + 2, y1 + 2, color);
            return;
        }
        for (int i = 0; i <= steps; i++) {
            int px = x1 + (x2 - x1) * i / steps;
            int py = y1 + (y2 - y1) * i / steps;
            g.fill(px, py, px + 2, py + 2, color);
        }
    }
}
