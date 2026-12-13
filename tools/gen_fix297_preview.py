#!/usr/bin/env python3
"""fix297 preview: SAO menu UI even smaller (~30% more).

Reads constants from SaoMenuScreen.java and asserts them.
Idempotent: same sources -> same PNG bytes.
"""
import math
import pathlib
import re

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
MENU = (ROOT / "src/main/java/com/example/saomod/client"
        / "SaoMenuScreen.java").read_text()


def const(name):
    m = re.search(rf"int {name} = (\d+);", MENU)
    assert m, name
    return int(m.group(1))


ICON_D, ICON_GAP = const("ICON_D"), const("ICON_GAP")
ROW_W, ROW_H = const("ROW_W"), const("ROW_H")
PROFILE_W = const("PROFILE_W")
assert (ICON_D, ICON_GAP, ROW_W, ROW_H, PROFILE_W) == (14, 3, 84, 13, 84)
assert "Math.min(176, height - 12)" in MENU       # profile height
assert "Math.min(176, Math.max(150" in MENU       # skill panel w
assert "Math.min(184, Math.max(150" in MENU       # skill panel h
assert "TEXT_SCALE = 0.72F" in MENU
assert "g.pose().scale(0.62F" in MENU             # glyph scale
assert MENU.count("g.drawString") == 1            # only in smallText

W, H = 1180, 640
img = Image.new("RGB", (W, H), (0x5A, 0x7A, 0x3A))
d = ImageDraw.Draw(img)
try:
    jp = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
    jps = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 15)
    tiny = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 9)
except OSError:
    jp = jps = tiny = ImageFont.load_default()

ORANGE, PAPER, GREY = (0xE8, 0xA3, 0x3D), (255, 255, 255), (0xBD, 0xBD, 0xBD)
DISC, TEXT = (0x4A, 0x4A, 0x4A), (0x88, 0x88, 0x88)

d.rectangle([0, 0, W, 52], fill=(20, 20, 20))
d.text((18, 13), "fix297  SAOメニューUIをさらに小さく（約3割）",
       font=jp, fill=PAPER)
d.text((18, 64), "左: fix255（116x248 / 行116x18 / アイコン20）   "
       "右: fix297（84x176 / 行84x13 / アイコン14、文字0.72倍）",
       font=jps, fill=PAPER)


def mock(x0, y0, pw, ph, icon, row_w, row_h, font, label):
    d.text((x0, y0 - 24), label, font=jps, fill=PAPER)
    white_h = int(ph * 0.62)
    d.rectangle([x0, y0, x0 + pw, y0 + white_h], fill=PAPER)
    d.rectangle([x0, y0 + white_h, x0 + pw, y0 + ph], fill=GREY)
    cx, cy = x0 + pw // 2, y0 + int(ph * 0.34)
    ring = int(pw * 0.37)
    for i in range(9):
        ang = -math.pi / 2 + math.pi * 2 * i / 9
        sx, sy = cx + int(math.cos(ang) * ring), cy + int(math.sin(ang) * ring)
        r = max(4, int(pw * 0.07))
        d.ellipse([sx - r, sy - r, sx + r, sy + r], fill=(0x8E, 0x8E, 0x8E))
    d.rectangle([cx - 8, cy - 26, cx + 8, cy + 26], fill=(0x9A, 0xC8, 0xD8))
    d.text((x0 + 8, y0 + white_h + 8), "Profile", font=font, fill=(0x55,) * 3)
    for i, line in enumerate(["Level: 11", "Health: 20/20", "Strength: 1"]):
        d.text((x0 + 8, y0 + white_h + 24 + i * (row_h - 1)),
               line, font=font, fill=(0x55,) * 3)
    rx = x0 + pw + 12
    for i in range(5):
        iy = y0 + 30 + i * (icon + 4)
        fill = ORANGE if i == 0 else PAPER
        d.ellipse([rx, iy, rx + icon, iy + icon], fill=fill)
    bx = rx + icon + 8
    for i, name in enumerate(["Equipment", "Customize", "Skills"]):
        ry = y0 + 30 + i * (row_h + 1)
        fill = ORANGE if i == 2 else PAPER
        d.rectangle([bx, ry, bx + row_w, ry + row_h], fill=fill)
        r = max(3, row_h // 2 - 1)
        d.ellipse([bx + 8 - r, ry + row_h // 2 - r,
                   bx + 8 + r, ry + row_h // 2 + r], fill=DISC)
        d.text((bx + 16, ry + 1), name, font=font,
               fill=PAPER if i == 2 else TEXT)
    cx2 = bx + row_w + 6
    for i, name in enumerate(["ソードスキル", "通常スキル  SP 11"]):
        ry = y0 + 30 + (i + 2) * (row_h + 1)
        fill = ORANGE if i == 0 else PAPER
        d.rectangle([cx2, ry, cx2 + row_w, ry + row_h], fill=fill)
        d.text((cx2 + 8, ry + 1), name, font=font,
               fill=PAPER if i == 0 else TEXT)


mock(40, 150, 116, 248, 20, 116, 18, jps, "fix255")
mock(620, 150, PROFILE_W, 176, ICON_D, ROW_W, ROW_H, tiny, "fix297")
d.text((40, H - 44), "ホバー/クリック/スクロール/右クリック戻る/E閉じ/"
       "移動しながらの操作は従来通り。プロトコル変更なし、ZIP不要。",
       font=jps, fill=PAPER)

out = ROOT / "preview_fix297_ui_smaller.png"
img.save(out)
print(out)
