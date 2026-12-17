package com.example.saomod.client;

import com.example.saomod.entity.cube.CubeFight.Page;
import com.example.saomod.network.ModNetwork;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * fix543: The Irrational Cube door screen. Nine original
 * Sudoku puzzles (IrrationalCube-01); solving one reveals
 * one digit of the code (the ◆ key cell). The board is
 * server-authoritative (CubeFight in the boss entity): this
 * screen sends write/submit/NPC actions and renders the
 * synced pages. NPC decoding takes about one hour for all
 * nine puzzles (72,000 ticks); progress refreshes once a
 * second while the screen is open.
 */
public class CubeDoorScreen extends Screen {

    private static final int CELL = 20;
    private static final int BOARD = CELL * 9;

    private final int entityId;
    private int phase;
    private String code;
    private boolean npc;
    private int npcRemaining;
    private List<Page> pages;
    private int page;
    private int selected = -1;
    private int tickCount;

    public CubeDoorScreen(int entityId, int phase, String code,
                          boolean npc, int npcRemaining,
                          List<Page> pages) {
        super(Component.literal("ジ・イレーショナル・キューブの扉"));
        this.entityId = entityId;
        update(phase, code, npc, npcRemaining, pages);
    }

    public int entityId() {
        return entityId;
    }

    public void update(int phase, String code, boolean npc,
                       int npcRemaining, List<Page> pages) {
        this.phase = phase;
        this.code = code;
        this.npc = npc;
        this.npcRemaining = npcRemaining;
        this.pages = pages;
        if (phase != 0) {
            onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int boardX() {
        return width / 2 - BOARD / 2 - 50;
    }

    private int boardY() {
        return height / 2 - BOARD / 2;
    }

    private void action(int action, int cell, int number) {
        ModNetwork.CHANNEL.sendToServer(
                new ModNetwork.CubeDoorActionPacket(entityId,
                        action, page, cell, number));
    }

    @Override
    public void tick() {
        super.tick();
        if (++tickCount % 20 == 0) {
            action(4, 0, 0); // refresh (NPC progress / others)
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY,
                       float partial) {
        renderBackground(g);
        int bx = boardX();
        int by = boardY();
        g.drawCenteredString(font, title, width / 2, by - 44,
                0xFFFFFF);
        g.drawCenteredString(font, "暗号: " + code, width / 2,
                by - 30, 0x7CFC9A);
        // Page tabs.
        for (int i = 0; i < 9; i++) {
            int x = bx + i * CELL;
            int y = by - 18;
            boolean done = pages.get(i).complete();
            g.fill(x, y, x + CELL - 2, y + 14,
                    i == page ? 0xFFF5A400
                            : done ? 0xFF2E7D4F : 0xFF3A4048);
            g.drawCenteredString(font,
                    done ? "✓" : String.valueOf(i + 1),
                    x + CELL / 2 - 1, y + 3, 0xFFFFFF);
        }
        Page current = pages.get(page);
        // Board.
        g.fill(bx - 2, by - 2, bx + BOARD + 2, by + BOARD + 2,
                0xFF20242A);
        for (int cell = 0; cell < 81; cell++) {
            int cx = bx + (cell % 9) * CELL;
            int cy = by + (cell / 9) * CELL;
            boolean given = current.givens().charAt(cell) != '0';
            boolean key = cell == current.keyCell();
            int bg = cell == selected ? 0xFF5A6B8A
                    : key ? 0xFF4A5A3A : 0xFFF4F4F4;
            g.fill(cx + 1, cy + 1, cx + CELL - 1, cy + CELL - 1,
                    bg);
            char ch = current.entries().charAt(cell);
            if (ch != '0') {
                g.drawCenteredString(font, String.valueOf(ch),
                        cx + CELL / 2, cy + 6,
                        given ? 0x2D3741 : 0x2456C8);
            } else if (key) {
                g.drawCenteredString(font, "◆", cx + CELL / 2,
                        cy + 6, 0x2E7D4F);
            }
        }
        // 3x3 separators.
        for (int i = 0; i <= 3; i++) {
            g.fill(bx + i * CELL * 3 - 1, by,
                    bx + i * CELL * 3 + 1, by + BOARD, 0xFF20242A);
            g.fill(bx, by + i * CELL * 3 - 1, bx + BOARD,
                    by + i * CELL * 3 + 1, 0xFF20242A);
        }
        // Side panel: number pad + actions.
        int px = bx + BOARD + 16;
        for (int n = 1; n <= 9; n++) {
            int x = px + ((n - 1) % 3) * 26;
            int y = by + ((n - 1) / 3) * 26;
            g.fill(x, y, x + 24, y + 24, 0xFF3A4048);
            g.drawCenteredString(font, String.valueOf(n),
                    x + 12, y + 8, 0xFFFFFF);
        }
        button(g, px, by + 84, 76, 20, "消す", 0xFF3A4048);
        button(g, px, by + 110, 76, 20,
                current.complete() ? "解読済み" : "解答を確認",
                current.complete() ? 0xFF2E7D4F : 0xFFF5A400);
        button(g, px, by + 140, 76, 20,
                npc ? "NPC解読中…" : "NPCに依頼",
                npc ? 0xFF2E7D4F : 0xFF3A4048);
        if (npc) {
            int seconds = npcRemaining / 20;
            g.drawString(font, "残り約 " + (seconds / 60) + "分"
                    + (seconds % 60) + "秒", px, by + 166,
                    0xCCCCCC);
        }
        g.drawString(font, "◆の数字が暗号の1桁", px, by + 186,
                0xAAAAAA);
        super.render(g, mouseX, mouseY, partial);
    }

    private void button(GuiGraphics g, int x, int y, int w, int h,
                        String label, int color) {
        g.fill(x, y, x + w, y + h, color);
        g.drawCenteredString(font, label, x + w / 2, y + 6,
                0xFFFFFF);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY,
                                int button) {
        int bx = boardX();
        int by = boardY();
        // Tabs.
        if (mouseY >= by - 18 && mouseY < by - 4
                && mouseX >= bx && mouseX < bx + BOARD) {
            page = (int) ((mouseX - bx) / CELL);
            selected = -1;
            return true;
        }
        // Board cells.
        if (mouseX >= bx && mouseX < bx + BOARD
                && mouseY >= by && mouseY < by + BOARD) {
            int col = (int) ((mouseX - bx) / CELL);
            int row = (int) ((mouseY - by) / CELL);
            selected = row * 9 + col;
            return true;
        }
        int px = bx + BOARD + 16;
        // Number pad.
        for (int n = 1; n <= 9; n++) {
            int x = px + ((n - 1) % 3) * 26;
            int y = by + ((n - 1) / 3) * 26;
            if (in(mouseX, mouseY, x, y, 24, 24)) {
                writeSelected(n);
                return true;
            }
        }
        if (in(mouseX, mouseY, px, by + 84, 76, 20)) {
            writeSelected(0);
            return true;
        }
        if (in(mouseX, mouseY, px, by + 110, 76, 20)) {
            action(1, 0, 0);
            return true;
        }
        if (in(mouseX, mouseY, px, by + 140, 76, 20)) {
            action(npc ? 3 : 2, 0, 0);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static boolean in(double mx, double my, int x, int y,
                              int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void writeSelected(int number) {
        if (selected >= 0 && !pages.get(page).complete()
                && pages.get(page).givens()
                        .charAt(selected) == '0') {
            action(0, selected, number);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode,
                              int modifiers) {
        if (keyCode >= GLFW.GLFW_KEY_1
                && keyCode <= GLFW.GLFW_KEY_9) {
            writeSelected(keyCode - GLFW.GLFW_KEY_1 + 1);
            return true;
        }
        if (keyCode >= GLFW.GLFW_KEY_KP_1
                && keyCode <= GLFW.GLFW_KEY_KP_9) {
            writeSelected(keyCode - GLFW.GLFW_KEY_KP_1 + 1);
            return true;
        }
        switch (keyCode) {
            case GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_KEY_DELETE,
                    GLFW.GLFW_KEY_0 -> {
                writeSelected(0);
                return true;
            }
            case GLFW.GLFW_KEY_LEFT -> {
                move(-1, 0);
                return true;
            }
            case GLFW.GLFW_KEY_RIGHT -> {
                move(1, 0);
                return true;
            }
            case GLFW.GLFW_KEY_UP -> {
                move(0, -1);
                return true;
            }
            case GLFW.GLFW_KEY_DOWN -> {
                move(0, 1);
                return true;
            }
            default -> {
                return super.keyPressed(keyCode, scanCode,
                        modifiers);
            }
        }
    }

    private void move(int dx, int dy) {
        if (selected < 0) {
            selected = 0;
            return;
        }
        int col = Math.max(0, Math.min(8, selected % 9 + dx));
        int row = Math.max(0, Math.min(8, selected / 9 + dy));
        selected = row * 9 + col;
    }
}
