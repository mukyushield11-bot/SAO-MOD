#!/usr/bin/env python3
"""fix464: skill panel open -> whole SAO menu slides left.

Asserts the wiring in SaoMenuScreen.java, recomputes the slide
geometry with the same formulas, and draws a comparison mock:
(A) no skill window, (B) skill window open, menu slid left.
Local only at generation time (not pushed yet).
"""
import math, re
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/com/example/saomod/client/SaoMenuScreen.java"
OUT = ROOT / "preview_fix464_menu_slide_left.png"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"

src = JAVA.read_text(encoding="utf-8")

def const(name):
    m = re.search(rf"{name}\s*=\s*([0-9.]+)F?;", src)
    assert m, name
    return float(m.group(1))

# fix460 (85%) constants must be untouched.
ICON, ROW_W, ROW_H, PROFILE_W, TEXT = (
    const("ICON_D"), const("ROW_W"), const("ROW_H"),
    const("PROFILE_W"), const("TEXT_SCALE"))
assert (ICON, ROW_W, ROW_H, PROFILE_W, TEXT) == (12, 71, 11, 71, 0.61)
MARGIN = int(const("SLIDE_MARGIN"))
assert MARGIN == 6
# Wiring: slide lives in layoutX (single source for profile /
# rail / cascades, drawing + hover + click), target uses the
# unshifted base, eased in render before updateHover.
assert "return baseLayoutX() - Math.round(menuSlide);" in src
assert "private float menuSlideTarget()" in src
assert "if (skillPanel == SkillPanel.NONE)" in src
assert "int overlap = menuRight - profX();" in src
assert "return Math.min(overlap + SLIDE_MARGIN, maxSlide);" in src
assert "menuSlide += (slideTarget - menuSlide) * 0.18F;" in src
assert src.index("menuSlide +=") < src.index("updateHover(mouseX, mouseY);",
                                             src.index("menuSlide +="))
# Skill panel position itself is not derived from layoutX.
assert "return Math.max(8, width - profW() - 12)" in src

ICON, ROW_W, ROW_H, PROFILE_W = int(ICON), int(ROW_W), int(ROW_H), int(PROFILE_W)

def geometry(width, panel_open, profile_p=1.0):
    """Mirror of baseLayoutX/menuSlideTarget/profX (drift=0)."""
    total = ICON + 5 + ROW_W + 4 + ROW_W + round(profile_p * (PROFILE_W + 6))
    base = max(8, (width - total) // 2)
    rail = base + round(profile_p * (PROFILE_W + 6))
    menu_right = rail + ICON + 5 + ROW_W + 4 + ROW_W
    prof_w = min(150, max(128, width - 12))
    prof_x = max(8, width - prof_w - 12)
    slide = 0
    if panel_open:
        overlap = menu_right - prof_x
        if overlap > 0:
            left = base - round((1.0 - profile_p) * (PROFILE_W + 6)) \
                if profile_p > 0.02 else rail
            slide = min(overlap + MARGIN, max(0, left - 8))
    return dict(base=base, rail=rail, menu_right=menu_right,
                prof_w=prof_w, prof_x=prof_x, slide=slide,
                left_after=base - slide,
                gap_after=prof_x - (menu_right - slide))

# Hand-checked cases (profile open, p=1).
g427 = geometry(427, True)
assert (g427["base"], g427["menu_right"], g427["prof_x"],
        g427["slide"], g427["left_after"], g427["gap_after"]) == \
    (93, 333, 265, 74, 19, 6), g427
assert geometry(427, False)["slide"] == 0
g640 = geometry(640, True)   # wide screen: no overlap, no move
assert g640["slide"] == 0 and g640["gap_after"] == 38, g640
g480 = geometry(480, True)
assert (g480["slide"], g480["gap_after"]) == (48, 6), g480
g320 = geometry(320, True)   # very narrow: clamped at left x=8
assert (g320["slide"], g320["left_after"]) == (32, 8), g320
assert g320["gap_after"] < 0  # overlap unavoidable, documented

# ---- mock drawing (GUI 427x240, scale 1.7) ----
S = 1.7
GW, GH = 427, 240
PW, PH = int(GW * S), int(GH * S)
W, H = PW * 2 + 84, PH + 330
img = Image.new("RGB", (W, H), (24, 34, 28))
d = ImageDraw.Draw(img, "RGBA")
for y in range(0, H, 32):
    for x in range(0, W, 32):
        v = ((x * 7 + y * 13) % 5) * 6
        d.rectangle([x, y, x + 31, y + 31], fill=(30 + v, 52 + v, 36 + v))

def font(sz, bold=False):
    return ImageFont.truetype(FONTB if bold else FONT, int(sz))

d.text((28, 16), "fix464 スキル窓が出たらメニュー一式を左へ（ローカル実装・未プッシュ）",
       font=font(30, True), fill=(255, 255, 255))
d.text((28, 56), "GUI幅427px想定・実寸比×1.7。移動量＝重なり68＋余白6＝74px。閉じたら滑らかに戻る。",
       font=font(19), fill=(210, 225, 210))

ORANGE = (232, 163, 61); PAPER = (255, 255, 255); GREY = (189, 189, 189)
DISC = (74, 74, 74); TEXTc = (110, 110, 110)

def draw_menu(ox, oy, slide, ghost=False):
    """Profile + rail + cascade + child cascade at GUI coords."""
    g = geometry(GW, slide > 0)
    base = g["base"] - slide
    prof_h = 150
    py = (GH - prof_h) // 2
    def X(v): return ox + v * S
    def Y(v): return oy + v * S
    if ghost:  # original (unslid) outline
        gx0, gx1 = X(g["base"]), X(g["menu_right"])
        for i in range(int(gx0), int(gx1), 10):
            d.line([i, Y(py), min(i + 6, gx1), Y(py)], fill=(255, 120, 120), width=2)
            d.line([i, Y(py + prof_h), min(i + 6, gx1), Y(py + prof_h)],
                   fill=(255, 120, 120), width=2)
        for i in range(int(Y(py)), int(Y(py + prof_h)), 10):
            d.line([gx0, i, gx0, min(i + 6, Y(py + prof_h))],
                   fill=(255, 120, 120), width=2)
            d.line([gx1, i, gx1, min(i + 6, Y(py + prof_h))],
                   fill=(255, 120, 120), width=2)
        d.text((gx1, Y(py) - 24), "移動前", font=font(17), fill=(255, 150, 150),
               anchor="ra")
    # profile panel
    white_h = round(prof_h * 0.62)
    d.rectangle([X(base) + 3, Y(py) + 4, X(base + PROFILE_W) + 3, Y(py + prof_h) + 4],
                fill=(0, 0, 0, 90))
    d.rectangle([X(base), Y(py), X(base + PROFILE_W), Y(py + white_h)], fill=PAPER)
    d.rectangle([X(base), Y(py + white_h), X(base + PROFILE_W), Y(py + prof_h)],
                fill=GREY)
    d.text((X(base + PROFILE_W / 2), Y(py + 3)), "Mukyu_K", font=font(13),
           fill=TEXTc, anchor="ma")
    pcx, pcy = X(base + PROFILE_W / 2), Y(py + 11 + (white_h - 14) / 2)
    for j in range(9):
        a = -math.pi / 2 + 2 * math.pi * j / 9
        sx, sy = pcx + math.cos(a) * 26 * S, pcy + math.sin(a) * 26 * S
        r = 5 * S
        d.ellipse([sx - r, sy - r, sx + r, sy + r], fill=(142, 142, 142),
                  outline=PAPER, width=1)
    d.rectangle([pcx - 8 * S, pcy - 6 * S, pcx + 8 * S, pcy + 8 * S],
                fill=(45, 90, 150))
    d.rectangle([pcx - 6 * S, pcy - 16 * S, pcx + 6 * S, pcy - 6 * S],
                fill=(220, 185, 150))
    ty = Y(py + white_h + 5)
    for line in ["Profile", "Level: 28", "Health: 20/20"]:
        d.text((X(base + 6), ty), line, font=font(13), fill=(85, 85, 85))
        ty += 9 * S
    # rail
    rail_x = base + PROFILE_W + 6
    rail_total = 5 * ICON + 4 * 3
    rail_y = (GH - rail_total) // 2
    for j in range(5):
        iy = rail_y + j * (ICON + 3)
        d.ellipse([X(rail_x), Y(iy), X(rail_x + ICON), Y(iy + ICON)],
                  fill=ORANGE if j == 0 else PAPER, outline=(0, 0, 0, 80))
        r = ICON * 0.22 * S
        cx, cy = X(rail_x + ICON / 2), Y(iy + ICON / 2)
        d.ellipse([cx - r, cy - r, cx + r, cy + r],
                  fill=PAPER if j == 0 else DISC)
    # cascades
    row_x = rail_x + ICON + 5
    rows_y = rail_y + ICON // 2 - (3 * ROW_H + 2) // 2
    for j, label in enumerate(["Equipment", "Customize", "Skills"]):
        ry = rows_y + j * (ROW_H + 1)
        d.rectangle([X(row_x) + 3, Y(ry) + 3, X(row_x + ROW_W) + 3,
                     Y(ry + ROW_H) + 3], fill=(0, 0, 0, 70))
        d.rectangle([X(row_x), Y(ry), X(row_x + ROW_W), Y(ry + ROW_H)],
                    fill=ORANGE if j == 2 else PAPER)
        d.text((X(row_x + 14), Y(ry + ROW_H / 2)), label, font=font(13),
               fill=PAPER if j == 2 else TEXTc, anchor="lm")
    child_x = row_x + ROW_W + 4
    child_y = rows_y + 2 * (ROW_H + 1)
    for j, label in enumerate(["ソードスキル", "通常スキル"]):
        ry = child_y + j * (ROW_H + 1)
        d.rectangle([X(child_x), Y(ry), X(child_x + ROW_W), Y(ry + ROW_H)],
                    fill=ORANGE if j == 0 else PAPER)
        d.text((X(child_x + 14), Y(ry + ROW_H / 2)), label, font=font(13),
               fill=PAPER if j == 0 else TEXTc, anchor="lm")
    return g

def draw_skill_panel(ox, oy):
    g = geometry(GW, True)
    x, w, h = g["prof_x"], g["prof_w"], 156
    y = (GH - h) // 2
    def X(v): return ox + v * S
    def Y(v): return oy + v * S
    d.rectangle([X(x) + 3, Y(y) + 4, X(x + w) + 3, Y(y + h) + 4],
                fill=(0, 0, 0, 90))
    d.rectangle([X(x), Y(y), X(x + w), Y(y + h)], fill=PAPER)
    d.rectangle([X(x), Y(y), X(x + w), Y(y + 16)], fill=ORANGE)
    d.text((X(x + 16), Y(y + 8)), "ソードスキル", font=font(14),
           fill=PAPER, anchor="lm")
    for j, label in enumerate(["片手直剣", "細剣", "刀", "大剣", "二刀流",
                               "曲刀", "槍", "斧", "ハンマー"]):
        ry = y + 16 + j * (ROW_H + 1)
        d.rectangle([X(x + 2), Y(ry), X(x + w - 2), Y(ry + ROW_H)],
                    fill=(245, 245, 245))
        d.text((X(x + 16), Y(ry + ROW_H / 2)), label, font=font(13),
               fill=TEXTc, anchor="lm")
    d.rectangle([X(x), Y(y + h - 14), X(x + w), Y(y + h)], fill=GREY)
    d.text((X(x + 6), Y(y + h - 7)), "右クリックで戻る", font=font(12),
           fill=(85, 85, 85), anchor="lm")

for i, (title, panel) in enumerate([
        ("A: スキル窓なし（従来位置）", False),
        ("B: スキル窓あり → 一式が左へ74px", True)]):
    ox = 28 + i * (PW + 28)
    oy = 120
    d.rounded_rectangle([ox - 8, oy - 34, ox + PW + 8, oy + PH + 10], 10,
                        outline=(255, 255, 255, 90), width=2)
    d.text((ox, oy - 30), title, font=font(22, True),
           fill=(255, 210, 120) if panel else (255, 255, 255))
    if panel:
        draw_menu(ox, oy, g427["slide"], ghost=True)
        draw_skill_panel(ox, oy)
        # slide arrow + 6px gap marker
        ay = oy + PH - 26
        x_from = ox + g427["base"] * S
        x_to = ox + g427["left_after"] * S
        d.line([x_from, ay, x_to, ay], fill=(255, 210, 120), width=4)
        d.polygon([(x_to, ay), (x_to + 16, ay - 8), (x_to + 16, ay + 8)],
                  fill=(255, 210, 120))
        d.text(((x_from + x_to) / 2, ay - 26), "74px 左へ",
               font=font(19, True), fill=(255, 210, 120), anchor="ma")
        gap_x0 = ox + (g427["menu_right"] - g427["slide"]) * S
        gap_x1 = ox + g427["prof_x"] * S
        d.line([gap_x0, ay, gap_x1, ay], fill=(140, 255, 170), width=4)
        d.text(((gap_x0 + gap_x1) / 2, ay - 26), "余白6",
               font=font(17, True), fill=(140, 255, 170), anchor="ma")
    else:
        draw_menu(ox, oy, 0)

ny = 120 + PH + 34
lines = [
    "計算式: slide = min(max(0, メニュー右端 − スキル窓左端) + 6, 左端 − 8)（重なりなし・窓なしは0）",
    "幅427: 右端333 − 窓左端265 ＝ 重なり68 → 74px移動、左端93→19、窓との余白6px",
    "幅480: 重なり42 → 48px移動、余白6px ／ 幅640: 重なりなし（隙間38px）→ 移動なし",
    "幅320: 左端8でクランプ（32pxまで）＝極端に狭い画面では重なりが残る。描画・ホバー・クリックは同じlayoutX経由で一致",
]
for line in lines:
    d.text((28, ny), line, font=font(19), fill=(235, 240, 235))
    ny += 30

img.save(OUT)
print(OUT, img.size, "slide427=", g427["slide"])
