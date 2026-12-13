package com.example.saomod.client;

import com.example.saomod.ability.SkillTree;
import com.example.saomod.network.ModNetwork;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.lwjgl.glfw.GLFW;

/**
 * fix196: SAO main menu following the SAO UI mod (user-supplied
 * jar and screenshots) look and mouse interaction, without
 * reusing its code or image assets. A vertical rail of white
 * circular icons with grey glyphs (Profile / Social / Message /
 * Navigation / Settings); the hovered or open icon turns orange
 * with a white glyph and ring. Clicking an icon opens a cascade
 * of white rows to its right (grey text, small dark circular row
 * icon, orange row with white text on hover, small white pointer
 * triangle toward the rail icon); rows with children open a
 * second cascade further right. Opening Profile also slides in
 * the profile panel on the left: player name, the player model
 * ringed by ten grey slot circles on white, and a grey lower
 * section listing Level / Experience / Health / Strength /
 * Agility / Resistance. No screen dimming. The menu drifts a few
 * pixels against the cursor (the jar's "UI movement") and the OS
 * cursor is replaced by the blue ring cursor. Mouse first:
 * hover, click icon, click row; right-click / empty click steps
 * back; E/Esc closes. The game keeps running and the player can
 * keep moving (InvMove).
 *
 * fix205: proficiency / skill-point UI lives here (Profile >
 * Skills > 熟練度/スキルPT) in the same white/orange SAO style,
 * not in the ステイシアの窓. The panel lists every proficiency
 * category (bar + value/2000) and the normal skills with their
 * ranks and + allocation buttons (server-validated packet).
 */
public class SaoMenuScreen extends Screen {

    /** Cascade row; children non-empty = opens a second cascade. */
    private record Row(String label, int glyph, Runnable action,
                       String right, List<Row> children) {
        Row(String label, int glyph, Runnable action) {
            this(label, glyph, action, null, List.of());
        }

        Row(String label, int glyph, String right) {
            this(label, glyph, null, right, List.of());
        }

        Row(String label, int glyph, List<Row> children) {
            this(label, glyph, null, null, children);
        }
    }

    private enum Entry {
        PROFILE(0), SOCIAL(2), MESSAGE(10), NAVIGATION(3),
        SETTINGS(4);

        final int glyph;

        Entry(int glyph) {
            this.glyph = glyph;
        }
    }

    private static final String[][] GLYPHS = {
        {
            ".....#####.....",
            "....#######....",
            "....#######....",
            "....#######....",
            ".....#####.....",
            "...............",
            "...#########...",
            "..###########..",
            ".#############.",
            ".#############.",
            "###############",
            "###############",
            "...............",
            "...............",
            "...............",
        },
        {
            ".....#####.....",
            "....##...##....",
            "....##...##....",
            "...#########...",
            "..###########..",
            "..###########..",
            "..###.###.###..",
            "..###########..",
            "..###########..",
            "..###########..",
            "..###########..",
            "...#########...",
            "...............",
            "...............",
            "...............",
        },
        {
            "...###...###...",
            "..#####.#####..",
            "..#####.#####..",
            "...###...###...",
            "...............",
            ".#####...#####.",
            "#######.#######",
            "###############",
            "###############",
            "###############",
            "...............",
            "...............",
            "...............",
            "...............",
            "...............",
        },
        {
            ".....#####.....",
            "...#########...",
            "..###########..",
            "..####...####..",
            "..###.....###..",
            "..####...####..",
            "...#########...",
            "....#######....",
            ".....#####.....",
            "......###......",
            "......###......",
            ".......#.......",
            "..###########..",
            ".#############.",
            "...............",
        },
        {
            "......###......",
            "..#...###...#..",
            "...#.#####.#...",
            "....#######....",
            ".#.#########.#.",
            "..###########..",
            ".#####...#####.",
            ".####.....####.",
            ".#####...#####.",
            "..###########..",
            ".#.#########.#.",
            "....#######....",
            "...#.#####.#...",
            "..#...###...#..",
            "......###......",
        },
        {
            "..###########..",
            "..#.........#..",
            "..#.#######.#..",
            "..#.#.....#.#..",
            "..#.#..#..#.#..",
            "..#.#.....#.#..",
            "..#.#######.#..",
            "..#.........#..",
            "..###########..",
            "...............",
            "...............",
            "...............",
            "...............",
            "...............",
            "...............",
        },
        {
            ".......#.......",
            ".......#.......",
            "......###......",
            "......###......",
            ".#############.",
            "..###########..",
            "...#########...",
            "....#######....",
            "....#######....",
            "...###...###...",
            "..###.....###..",
            "..##.......##..",
            "...............",
            "...............",
            "...............",
        },
        {
            ".......#.......",
            ".......#.......",
            ".....#####.....",
            "...##.....##...",
            "..#.........#..",
            "..#....#....#..",
            ".##...###...##.",
            "..#....#....#..",
            "..#.........#..",
            "...##.....##...",
            ".....#####.....",
            ".......#.......",
            ".......#.......",
            "...............",
            "...............",
        },
        {
            "...#...........",
            "...##########..",
            "...##########..",
            "...###....###..",
            "...###....###..",
            "...##########..",
            "...##########..",
            "...###....###..",
            "...#......#....",
            "...#...........",
            "...#...........",
            "...#...........",
            "...#...........",
            "...............",
            "...............",
        },
        {
            "...#########...",
            "...#.......#...",
            "...#.......##..",
            "...#......###..",
            "...#.....####..",
            "...#....#####..",
            "...#...######..",
            "...#....#####..",
            "...#.....####..",
            "...#......###..",
            "...#.......##..",
            "...#.......#...",
            "...#########...",
            "...............",
            "...............",
        },
            {
            "..#########....",
            ".###########...",
            ".##.......##...",
            ".###########...",
            ".###########...",
            "..#########....",
            "...###.........",
            "....#########..",
            "...###########.",
            "...##.......##.",
            "...###########.",
            "....#########..",
            "...............",
            "...............",
            "...............",
        },
        {
            ".......#.......",
            ".......#.......",
            ".......#.......",
            ".......#.......",
            ".......#.......",
            ".#############.",
            ".#############.",
            ".#############.",
            ".......#.......",
            ".......#.......",
            ".......#.......",
            ".......#.......",
            ".......#.......",
            "...............",
            "...............",
        },
    };

    private static final int ICON_D = 26;
    private static final int ICON_GAP = 7;
    private static final int ROW_W = 150;
    private static final int ROW_H = 22;
    private static final int ROW_GAP = 1;
    private static final int PROFILE_W = 150;

    // Jar theme / screenshots: white rows, #888 text, orange hover.
    private static final int ORANGE = 0xE8A33D;
    private static final int PAPER = 0xFFFFFF;
    private static final int TEXT = 0x888888;
    private static final int DISABLED = 0x9A9A9A;
    private static final int DISC = 0x4A4A4A;
    private static final int SLOT = 0x8E8E8E;
    private static final int PANEL_GREY = 0xBDBDBD;
    private static final int CURSOR_BLUE = 0x1E7FE0;

    private int hovered = -1;
    private int open = -1;
    private int openRow = -1;
    private int hoveredRow = -1;
    private int hoveredChild = -1;
    private boolean onProfilePanel;
    // fix205: proficiency / skill-point panel (SAO menu, not Stacia).
    private boolean proficiencyOpen;
    private boolean onProficiencyPanel;
    private int hoveredNormal = -1;
    private final long openedAt = System.currentTimeMillis();
    private long cascadeAt;
    private long childAt;
    private float driftX;
    private float driftY;
    private float profileP;

    public SaoMenuScreen() {
        super(Component.literal("SAOメニュー"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        if (minecraft != null) {
            GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(),
                    GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
        }
    }

    @Override
    public void removed() {
        if (minecraft != null) {
            GLFW.glfwSetInputMode(minecraft.getWindow().getWindow(),
                    GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
        }
        super.removed();
    }

    /** Left edge of the whole layout, profile panel included. */
    private int layoutX() {
        int total = ICON_D + 12 + ROW_W + 10 + ROW_W
                + Math.round(profileP * (PROFILE_W + 14));
        return Math.max(8, (width - total) / 2);
    }

    private int railX() {
        return layoutX() + Math.round(profileP * (PROFILE_W + 14))
                + Math.round(driftX);
    }

    private int railY() {
        int total = Entry.values().length * (ICON_D + ICON_GAP)
                - ICON_GAP;
        return Math.max(12, (height - total) / 2)
                + Math.round(driftY);
    }

    private int iconY(int index) {
        return railY() + index * (ICON_D + ICON_GAP);
    }

    private int rowX() {
        return railX() + ICON_D + 12;
    }

    private int childX() {
        return rowX() + ROW_W + 10;
    }

    /** Cascade top: pointer row centred on the rail icon. */
    private int cascadeY(int index, int count) {
        int centre = iconY(index) + ICON_D / 2;
        int top = centre - (count * (ROW_H + ROW_GAP) - ROW_GAP) / 2;
        int maxTop = height - count * (ROW_H + ROW_GAP) - 6;
        return Math.max(6, Math.min(top, Math.max(6, maxTop)));
    }

    private float progress(int index) {
        long elapsed = System.currentTimeMillis() - openedAt
                - index * 55L;
        if (elapsed <= 0) {
            return 0.0F;
        }
        float t = Math.min(1.0F, elapsed / 190.0F);
        return 1.0F - (1.0F - t) * (1.0F - t);
    }

    private float cascadeProgress(long since, int row) {
        long elapsed = System.currentTimeMillis() - since
                - row * 45L;
        if (elapsed <= 0) {
            return 0.0F;
        }
        float t = Math.min(1.0F, elapsed / 160.0F);
        return 1.0F - (1.0F - t) * (1.0F - t);
    }

    private static int argb(int rgb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255)));
        return (a << 24) | rgb;
    }

    private List<Row> rows(Entry entry) {
        List<Row> rows = new ArrayList<>();
        switch (entry) {
            case PROFILE -> {
                rows.add(new Row("Equipment", 1,
                        InvMoveClient::openVanillaInventory));
                rows.add(new Row("Items", 1, List.of(
                        new Row("ステイシアの窓", 5,
                                () -> ModNetwork.CHANNEL
                                        .sendToServer(
                                                new ModNetwork
                                                        .OpenStaciaPacket())),
                        new Row("GGOカスタマイズ", 7,
                                () -> ModNetwork.CHANNEL
                                        .sendToServer(
                                                new ModNetwork
                                                        .OpenGgoPacket())))));
                rows.add(new Row("Skills", 6, List.of(
                        new Row("ソードスキル", 6, () -> {
                            StaciaScreen.requestSkillPage();
                            ModNetwork.CHANNEL.sendToServer(
                                    new ModNetwork.OpenStaciaPacket());
                        }),
                        new Row("熟練度/スキルPT", 6,
                                () -> proficiencyOpen = true))));
            }
            case SOCIAL -> {
                List<Row> party = new ArrayList<>();
                var members = HpHud.members();
                if (members.isEmpty()) {
                    party.add(new Row("メンバーなし", 2,
                            (String) null));
                } else {
                    for (HpHud.Member member : members) {
                        int pct = member.maxHealth() > 0
                                ? Math.round(100.0F * member.health()
                                        / member.maxHealth())
                                : 0;
                        party.add(new Row(member.name(), 2,
                                pct + "%"));
                    }
                }
                party.add(new Row("Invite", 11, "/guild invite"));
                rows.add(new Row("Party", 2, party));
                rows.add(new Row("Guild", 8, List.of(
                        new Row("/guild で操作", 8, (String) null))));
            }
            case MESSAGE -> {
                rows.add(new Row("Message Box", 10,
                        (String) null));
                rows.add(new Row("メッセージなし", 10,
                        (String) null));
            }
            case NAVIGATION -> {
                if (minecraft != null && minecraft.player != null) {
                    var p = minecraft.player;
                    rows.add(new Row("現在地", 3,
                            p.level().dimension().location()
                                    .getPath()));
                    rows.add(new Row("座標", 3,
                            p.getBlockX() + ", " + p.getBlockY()
                                    + ", " + p.getBlockZ()));
                }
                rows.add(new Row("階層選択は転移門で", 3,
                        (String) null));
            }
            case SETTINGS -> {
                rows.add(new Row("Options", 4,
                        () -> minecraft.setScreen(
                                new PauseScreen(true))));
                rows.add(new Row("Logout", 9,
                        () -> minecraft.setScreen(
                                new PauseScreen(true))));
            }
        }
        return rows;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY,
                       float partialTick) {
        float targetX = width > 0
                ? (0.5F - (float) mouseX / width) * 8.0F : 0.0F;
        float targetY = height > 0
                ? (0.5F - (float) mouseY / height) * 6.0F : 0.0F;
        driftX += (targetX - driftX) * 0.12F;
        driftY += (targetY - driftY) * 0.12F;
        float profileTarget = open == Entry.PROFILE.ordinal()
                ? 1.0F : 0.0F;
        profileP += (profileTarget - profileP) * 0.18F;
        if (Math.abs(profileTarget - profileP) < 0.01F) {
            profileP = profileTarget;
        }

        updateHover(mouseX, mouseY);
        if (profileP > 0.02F) {
            drawProfilePanel(g, mouseX, mouseY);
        }
        Entry[] entries = Entry.values();
        for (int i = 0; i < entries.length; i++) {
            drawIcon(g, i);
        }
        if (open >= 0) {
            drawCascade(g, rows(entries[open]), rowX(),
                    cascadeY(open, rows(entries[open]).size()),
                    cascadeAt, hoveredRow, openRow, true);
            if (openRow >= 0) {
                List<Row> children =
                        rows(entries[open]).get(openRow).children();
                if (!children.isEmpty()) {
                    int top = cascadeY(open,
                            rows(entries[open]).size())
                            + openRow * (ROW_H + ROW_GAP);
                    drawCascade(g, children, childX(), top,
                            childAt, hoveredChild, -1, true);
                }
            }
        }
        if (proficiencyOpen) {
            drawProficiencyPanel(g, mouseX, mouseY);
        }
        drawCursor(g, mouseX, mouseY);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void updateHover(int mouseX, int mouseY) {
        hovered = -1;
        hoveredRow = -1;
        hoveredChild = -1;
        hoveredNormal = -1;
        onProficiencyPanel = proficiencyOpen
                && mouseX >= profX() && mouseX < profX() + profW()
                && mouseY >= profY() && mouseY < profY() + profH();
        if (onProficiencyPanel) {
            for (SkillTree.NormalSkill skill
                    : SkillTree.NormalSkill.values()) {
                int ry = normalRowY(skill.ordinal());
                if (mouseY >= ry && mouseY < ry + normalRowH()
                        && mouseX >= normalX()
                        && mouseX < profX() + profW() - 8) {
                    hoveredNormal = skill.ordinal();
                }
            }
        }
        onProfilePanel = profileP > 0.5F
                && mouseX >= profileX()
                && mouseX < profileX() + PROFILE_W
                && mouseY >= profileY()
                && mouseY < profileY() + profileH();
        Entry[] entries = Entry.values();
        for (int i = 0; i < entries.length; i++) {
            int dx = mouseX - (railX() + ICON_D / 2);
            int dy = mouseY - (iconY(i) + ICON_D / 2);
            if (dx * dx + dy * dy
                    <= (ICON_D / 2 + 1) * (ICON_D / 2 + 1)) {
                hovered = i;
            }
        }
        if (open >= 0) {
            List<Row> rows = rows(entries[open]);
            int top = cascadeY(open, rows.size());
            for (int r = 0; r < rows.size(); r++) {
                int y = top + r * (ROW_H + ROW_GAP);
                if (mouseX >= rowX() && mouseX < rowX() + ROW_W
                        && mouseY >= y && mouseY < y + ROW_H) {
                    hoveredRow = r;
                }
            }
            if (openRow >= 0 && openRow < rows.size()) {
                List<Row> children = rows.get(openRow).children();
                int childTop = top + openRow * (ROW_H + ROW_GAP);
                for (int r = 0; r < children.size(); r++) {
                    int y = childTop + r * (ROW_H + ROW_GAP);
                    if (mouseX >= childX()
                            && mouseX < childX() + ROW_W
                            && mouseY >= y && mouseY < y + ROW_H) {
                        hoveredChild = r;
                    }
                }
            }
        }
    }

    private void circle(GuiGraphics g, int cx, int cy, int radius,
                        int colour) {
        for (int dy = -radius; dy <= radius; dy++) {
            int half = (int) Math.sqrt(radius * radius - dy * dy);
            g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1,
                    colour);
        }
    }

    private void ring(GuiGraphics g, int cx, int cy, int radius,
                      int colour) {
        int steps = Math.max(24, radius * 6);
        for (int i = 0; i < steps; i++) {
            double ang = Math.PI * 2 * i / steps;
            int px = cx + (int) Math.round(Math.cos(ang) * radius);
            int py = cy + (int) Math.round(Math.sin(ang) * radius);
            g.fill(px, py, px + 1, py + 1, colour);
        }
    }

    private void glyph(GuiGraphics g, int glyph, int cx, int cy,
                       int rgb, float alpha) {
        String[] lines = GLYPHS[glyph];
        int gx = cx - 7;
        int gy = cy - 7;
        for (int r = 0; r < lines.length; r++) {
            for (int c = 0; c < lines[r].length(); c++) {
                if (lines[r].charAt(c) == '#') {
                    g.fill(gx + c, gy + r, gx + c + 1, gy + r + 1,
                            argb(rgb, alpha));
                }
            }
        }
    }

    private void drawIcon(GuiGraphics g, int index) {
        float p = progress(index);
        if (p <= 0.0F) {
            return;
        }
        int drop = Math.round((1.0F - p) * -18);
        int cx = railX() + ICON_D / 2;
        int cy = iconY(index) + ICON_D / 2 + drop;
        boolean active = index == hovered || index == open;
        circle(g, cx + 1, cy + 2, ICON_D / 2,
                argb(0x000000, p * 0.25F));
        circle(g, cx, cy, ICON_D / 2,
                argb(active ? ORANGE : PAPER, p * 0.94F));
        ring(g, cx, cy, ICON_D / 2,
                argb(active ? 0xFFFFFF : DISC, p * 0.55F));
        glyph(g, Entry.values()[index].glyph, cx, cy,
                active ? 0xFFFFFF : DISC, p);
    }

    /** White cascade rows; hovered/open row orange, white text. */
    private void drawCascade(GuiGraphics g, List<Row> rows, int x0,
                             int top, long since, int hover,
                             int openRowIndex, boolean pointer) {
        for (int r = 0; r < rows.size(); r++) {
            float p = cascadeProgress(since, r);
            if (p <= 0.0F) {
                continue;
            }
            Row row = rows.get(r);
            int x = x0 + Math.round((1.0F - p) * -12);
            int y = top + r * (ROW_H + ROW_GAP);
            boolean active = r == hover || r == openRowIndex;
            if (pointer && r == rows.size() / 2) {
                for (int t = 0; t < 6; t++) {
                    g.fill(x - 6 + t, y + ROW_H / 2 - t,
                            x - 5 + t, y + ROW_H / 2 + t + 1,
                            argb(active ? ORANGE : PAPER,
                                    p * 0.95F));
                }
            }
            g.fill(x + 1, y + 2, x + ROW_W + 1, y + ROW_H + 2,
                    argb(0x000000, p * 0.22F));
            g.fill(x, y, x + ROW_W, y + ROW_H,
                    argb(active ? ORANGE : PAPER, p * 0.95F));
            int ink = active ? 0xFFFFFF
                    : row.action() == null
                            && row.children().isEmpty()
                            ? DISABLED : TEXT;
            circle(g, x + 13, y + ROW_H / 2, 8,
                    argb(active ? DISC : DISC, p * 0.90F));
            glyph(g, row.glyph(), x + 13, y + ROW_H / 2,
                    0xFFFFFF, p);
            g.drawString(font, row.label(), x + 27, y + 7,
                    argb(ink, p), false);
            if (row.right() != null) {
                int tw = font.width(row.right());
                g.drawString(font, row.right(),
                        x + ROW_W - 8 - tw, y + 7,
                        argb(ink, p), false);
            }
        }
    }

    private int profileH() {
        return Math.min(320, height - 16);
    }

    private int profileX() {
        return layoutX() - Math.round((1.0F - profileP)
                * (PROFILE_W + 14)) + Math.round(driftX);
    }

    private int profileY() {
        return (height - profileH()) / 2 + Math.round(driftY);
    }

    /** Left profile panel: model + slot ring on white, grey stats. */
    private void drawProfilePanel(GuiGraphics g, int mouseX,
                                  int mouseY) {
        if (minecraft == null || minecraft.player == null) {
            return;
        }
        var player = minecraft.player;
        float p = profileP;
        int x = profileX();
        int y = profileY();
        int h = profileH();
        int whiteH = Math.round(h * 0.62F);
        g.fill(x + 2, y + 3, x + PROFILE_W + 2, y + h + 3,
                argb(0x000000, p * 0.30F));
        g.fill(x, y, x + PROFILE_W, y + whiteH,
                argb(PAPER, p * 0.97F));
        g.fill(x, y + whiteH, x + PROFILE_W, y + h,
                argb(PANEL_GREY, p * 0.97F));
        // Small white notch where the grey section begins.
        for (int t = 0; t < 7; t++) {
            g.fill(x + 8 + t, y + whiteH + t,
                    x + 22 - t, y + whiteH + t + 1,
                    argb(PAPER, p * 0.97F));
        }
        String name = player.getGameProfile().getName();
        g.drawString(font, name,
                x + (PROFILE_W - font.width(name)) / 2, y + 8,
                argb(TEXT, p), false);
        int cx = x + PROFILE_W / 2;
        int cy = y + 24 + (whiteH - 30) / 2;
        int ringR = Math.min(58, (whiteH - 36) / 2);
        for (int i = 0; i < 10; i++) {
            double ang = -Math.PI / 2 + Math.PI * 2 * i / 10;
            int sx = cx + (int) Math.round(Math.cos(ang) * ringR);
            int sy = cy + (int) Math.round(Math.sin(ang) * ringR);
            circle(g, sx, sy, 10, argb(SLOT, p * 0.95F));
            ring(g, sx, sy, 10, argb(0xFFFFFF, p * 0.8F));
        }
        InventoryScreen.renderEntityInInventoryFollowsMouse(g,
                cx, cy + 52, 42, (float) cx - mouseX,
                (float) (cy - 40) - mouseY, player);
        int ty = y + whiteH + 12;
        g.drawString(font, "Profile", x + 14, ty,
                argb(0x555555, p), false);
        ty += 20;
        String[] lines = {
            "Level: " + player.experienceLevel,
            "Experience: "
                    + Math.round(player.experienceProgress * 100)
                    + "%",
            "Health: " + player.getHealth() + "/"
                    + player.getMaxHealth(),
            "Strength: " + trim(player.getAttributeValue(
                    Attributes.ATTACK_DAMAGE)),
            "Agility: " + trim(player.getAttributeValue(
                    Attributes.MOVEMENT_SPEED) * 10.0),
            "Resistance: " + trim(player.getAttributeValue(
                    Attributes.ARMOR)),
        };
        for (String line : lines) {
            if (ty > y + h - 12) {
                break;
            }
            g.drawString(font, line, x + 14, ty,
                    argb(0x555555, p), false);
            ty += 14;
        }
    }

    private static String trim(double value) {
        return value == Math.rint(value)
                ? String.valueOf((long) value)
                : String.format("%.1f", value);
    }


    // ---- fix205: proficiency / skill-point panel (SAO style) ----

    private int profW() {
        return Math.min(452, Math.max(280, width - 16));
    }

    private int profH() {
        return Math.min(304, Math.max(220, height - 16));
    }

    private int profX() {
        return Math.max(8, width - profW() - 12)
                + Math.round(driftX);
    }

    private int profY() {
        return Math.max(8, (height - profH()) / 2)
                + Math.round(driftY);
    }

    private int profContentY() {
        return profY() + 52;
    }

    private int profContentH() {
        return profH() - 52 - 20;
    }

    private int profRowH() {
        return Math.max(11, profContentH()
                / SkillTree.ProficiencyCategory.values().length);
    }

    private int normalX() {
        return profX() + profW() / 2 + 6;
    }

    private int normalRowH() {
        return Math.max(13, profContentH()
                / SkillTree.NormalSkill.values().length);
    }

    private int normalRowY(int index) {
        return profContentY() + index * normalRowH();
    }

    private int plusX() {
        return profX() + profW() - 26;
    }

    private String trunc(String text, int w) {
        return font.width(text) <= w ? text
                : font.plainSubstrByWidth(text, Math.max(0, w - 6))
                        + "…";
    }

    /** White/orange cascade-style panel: proficiency bars on the
     *  left, normal-skill ranks + allocation on the right. */
    private void drawProficiencyPanel(GuiGraphics g, int mouseX,
                                      int mouseY) {
        int x = profX();
        int y = profY();
        int w = profW();
        int h = profH();
        g.fill(x + 2, y + 3, x + w + 2, y + h + 3,
                argb(0x000000, 0.30F));
        g.fill(x, y, x + w, y + h, argb(PAPER, 0.97F));
        // Orange header row, like a hovered cascade row.
        g.fill(x, y, x + w, y + 24, argb(ORANGE, 0.97F));
        circle(g, x + 13, y + 12, 8, argb(DISC, 0.90F));
        glyph(g, 6, x + 13, y + 12, 0xFFFFFF, 1.0F);
        g.drawString(font, "熟練度 / スキルPT", x + 27, y + 8,
                argb(0xFFFFFF, 1.0F), false);
        String points = "未使用pt: " + SkillClientState.skillPoints();
        g.drawString(font, points,
                x + w - 10 - font.width(points), y + 8,
                argb(0xFFFFFF, 1.0F), false);
        // Column titles.
        int leftW = w / 2 - 14;
        g.drawString(font, "熟練度（最大"
                        + SkillTree.MAX_PROFICIENCY + "）",
                x + 10, y + 32, argb(0x555555, 1.0F), false);
        g.drawString(font, "スキル（pt割り振り）",
                normalX(), y + 32, argb(0x555555, 1.0F), false);
        g.fill(x + w / 2, y + 30, x + w / 2 + 1, y + h - 20,
                argb(PANEL_GREY, 0.9F));
        // Left: proficiency categories with bars.
        for (SkillTree.ProficiencyCategory category
                : SkillTree.ProficiencyCategory.values()) {
            int ry = profContentY()
                    + category.ordinal() * profRowH();
            if (category.ordinal() % 2 == 1) {
                g.fill(x + 6, ry, x + 6 + leftW, ry + profRowH(),
                        argb(0xEEEEEE, 0.95F));
            }
            int value = SkillClientState.proficiency(category);
            int ty = ry + Math.max(0, (profRowH() - 9) / 2);
            g.drawString(font, category.label, x + 10, ty,
                    argb(TEXT, 1.0F), false);
            int barX = x + 58;
            int barW = Math.max(30, leftW - 92);
            int barY = ry + Math.max(1, (profRowH() - 6) / 2);
            g.fill(barX, barY, barX + barW, barY + 6,
                    argb(0xDDDDDD, 1.0F));
            g.fill(barX, barY,
                    barX + barW * value / SkillTree.MAX_PROFICIENCY,
                    barY + 6, argb(value >= SkillTree.MAX_PROFICIENCY
                            ? 0xE8A33D : 0x7AC74F, 1.0F));
            String text = String.valueOf(value);
            g.drawString(font, text,
                    x + 6 + leftW - 4 - font.width(text), ty,
                    argb(0x555555, 1.0F), false);
        }
        // Right: normal skills, ranks and + buttons.
        boolean creative = minecraft != null
                && minecraft.player != null
                && minecraft.player.isCreative();
        for (SkillTree.NormalSkill skill
                : SkillTree.NormalSkill.values()) {
            int ry = normalRowY(skill.ordinal());
            boolean hover = skill.ordinal() == hoveredNormal;
            if (hover) {
                g.fill(normalX() - 4, ry, x + w - 6,
                        ry + normalRowH(), argb(ORANGE, 0.95F));
            } else if (skill.ordinal() % 2 == 1) {
                g.fill(normalX() - 4, ry, x + w - 6,
                        ry + normalRowH(), argb(0xEEEEEE, 0.95F));
            }
            int ink = hover ? 0xFFFFFF : TEXT;
            int ty = ry + Math.max(0, (normalRowH() - 9) / 2);
            g.drawString(font, skill.group, normalX(), ty,
                    argb(ink, hover ? 1.0F : 0.75F), false);
            g.drawString(font, trunc(skill.displayName, 64),
                    normalX() + 36, ty, argb(ink, 1.0F), false);
            int rank = SkillClientState.rank(skill);
            int pipX = plusX() - 52;
            for (int i = 0; i < SkillTree.NormalSkill.MAX_RANK; i++) {
                circle(g, pipX + i * 9, ry + normalRowH() / 2, 3,
                        argb(i < rank ? (hover ? 0xFFFFFF : ORANGE)
                                : 0xCCCCCC, 1.0F));
            }
            boolean canAllocate =
                    rank < SkillTree.NormalSkill.MAX_RANK
                            && (SkillClientState.skillPoints() > 0
                                    || creative);
            int cy = ry + normalRowH() / 2;
            circle(g, plusX() + 8, cy, 8,
                    argb(canAllocate ? ORANGE : 0xCCCCCC, 1.0F));
            ring(g, plusX() + 8, cy, 8, argb(0xFFFFFF, 0.8F));
            glyph(g, 11, plusX() + 8, cy, 0xFFFFFF, 1.0F);
        }
        // Footer: hovered skill description, else the rules.
        String footer = hoveredNormal >= 0
                ? "《" + SkillTree.NormalSkill.values()[hoveredNormal]
                        .displayName + "》 "
                        + SkillTree.NormalSkill.values()[hoveredNormal]
                                .description
                : "神器・銃に熟練度はない／レベルアップで1pt";
        g.drawString(font, trunc(footer, w - 20), x + 10, y + h - 15,
                argb(TEXT, 1.0F), false);
    }

    /** Blue ring cursor replacing the OS cursor. */
    private void drawCursor(GuiGraphics g, int mouseX, int mouseY) {
        ring(g, mouseX, mouseY, 6, argb(CURSOR_BLUE, 0.95F));
        ring(g, mouseX, mouseY, 5, argb(CURSOR_BLUE, 0.95F));
        circle(g, mouseX, mouseY, 1, argb(CURSOR_BLUE, 0.95F));
    }

    private void clickSound(float pitch) {
        if (minecraft != null) {
            minecraft.getSoundManager().play(
                    SimpleSoundInstance.forUI(
                            SoundEvents.UI_BUTTON_CLICK, pitch));
        }
    }

    private boolean activateRow(Row row) {
        if (!row.children().isEmpty()) {
            return false;
        }
        if (row.action() != null) {
            clickSound(1.4F);
            row.action().run();
        }
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY,
                                int button) {
        updateHover((int) mouseX, (int) mouseY);
        if (button == 1) {
            if (proficiencyOpen) {
                proficiencyOpen = false;
            } else if (openRow >= 0) {
                openRow = -1;
            } else if (open >= 0) {
                open = -1;
            } else {
                onClose();
            }
            return true;
        }
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (proficiencyOpen) {
            if (onProficiencyPanel) {
                // + allocation buttons (server validates points).
                for (SkillTree.NormalSkill skill
                        : SkillTree.NormalSkill.values()) {
                    int ry = normalRowY(skill.ordinal());
                    int dx = (int) mouseX - (plusX() + 8);
                    int dy = (int) mouseY
                            - (ry + normalRowH() / 2);
                    if (dx * dx + dy * dy <= 81) {
                        clickSound(1.4F);
                        ModNetwork.CHANNEL.sendToServer(
                                new ModNetwork.SkillPointPacket(
                                        skill.ordinal()));
                        return true;
                    }
                }
                return true;
            }
            proficiencyOpen = false;
            return true;
        }
        if (onProfilePanel) {
            return true;
        }
        if (open >= 0 && hoveredChild >= 0 && openRow >= 0) {
            Row child = rows(Entry.values()[open]).get(openRow)
                    .children().get(hoveredChild);
            activateRow(child);
            return true;
        }
        if (open >= 0 && hoveredRow >= 0) {
            Row row = rows(Entry.values()[open]).get(hoveredRow);
            if (!row.children().isEmpty()) {
                proficiencyOpen = false;
                openRow = openRow == hoveredRow ? -1 : hoveredRow;
                childAt = System.currentTimeMillis();
                clickSound(1.2F);
            } else {
                activateRow(row);
            }
            return true;
        }
        if (hovered >= 0) {
            proficiencyOpen = false;
            if (open == hovered) {
                open = -1;
                openRow = -1;
            } else {
                open = hovered;
                openRow = -1;
                cascadeAt = System.currentTimeMillis();
                clickSound(1.2F);
            }
            return true;
        }
        if (openRow >= 0) {
            openRow = -1;
            return true;
        }
        if (open >= 0) {
            open = -1;
            return true;
        }
        onClose();
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode,
                              int modifiers) {
        if (minecraft != null
                && minecraft.options.keyInventory.matches(keyCode,
                        scanCode)) {
            onClose();
            return true;
        }
        Entry[] entries = Entry.values();
        if (keyCode == GLFW.GLFW_KEY_UP
                || keyCode == GLFW.GLFW_KEY_DOWN) {
            int dir = keyCode == GLFW.GLFW_KEY_UP ? -1 : 1;
            int base = open >= 0 ? open
                    : hovered >= 0 ? hovered : 0;
            open = (base + dir + entries.length) % entries.length;
            openRow = -1;
            cascadeAt = System.currentTimeMillis();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER
                || keyCode == GLFW.GLFW_KEY_KP_ENTER
                || keyCode == GLFW.GLFW_KEY_RIGHT) {
            if (open < 0) {
                open = hovered >= 0 ? hovered : 0;
                cascadeAt = System.currentTimeMillis();
            } else {
                for (Row row : rows(entries[open])) {
                    if (row.action() != null) {
                        row.action().run();
                        break;
                    }
                }
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_LEFT && open >= 0) {
            if (openRow >= 0) {
                openRow = -1;
            } else {
                open = -1;
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
