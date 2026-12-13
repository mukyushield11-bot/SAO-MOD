#!/usr/bin/env python3
"""fix255 preview: smaller SAO menu UI + shotgun multi-pellet.

Reads the actual constants/formula inputs from the Java sources and
asserts them, so the preview cannot drift from the implementation.
Idempotent: same sources -> same PNG bytes.
"""
import pathlib
import re

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
MENU = (ROOT / "src/main/java/com/example/saomod/client"
        / "SaoMenuScreen.java").read_text()
GUN = (ROOT / "src/main/java/com/example/saomod/item"
       / "GunItem.java").read_text()

def const(src, name):
    m = re.search(rf"int {name} = (\d+);", src)
    assert m, name
    return int(m.group(1))

ICON_D = const(MENU, "ICON_D")
ROW_W = const(MENU, "ROW_W")
ROW_H = const(MENU, "ROW_H")
PROFILE_W = const(MENU, "PROFILE_W")
assert (ICON_D, ROW_W, ROW_H, PROFILE_W) == (20, 116, 18, 116)
assert "Math.min(248, height - 16)" in MENU       # profile height
assert "Math.min(236, Math.max(208" in MENU       # skill panel w
assert "case SHOTGUN -> 36;" in GUN                # magazine
assert "pelletsToFire = Math.min(pellets, mag);" in GUN
assert "setMagazine(stack, mag - pelletsToFire);" in GUN
assert "shotgunFalloff(hit.distance()" in GUN
assert "1.0 - 0.75 * frac" in GUN

PELLETS, DMG, RANGE = 6, 2.5, 24.0

def falloff(dist):
    if dist <= 6.0:
        return 1.0
    return 1.0 - 0.75 * min(1.0, (dist - 6.0) / (RANGE - 6.0))

W, H = 1240, 1020
img = Image.new("RGB", (W, H), (0x2E, 0x4A, 0x2E))
d = ImageDraw.Draw(img)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 20)
    small = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 16)
    jp = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
    jps = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 16)
except OSError:
    font = small = jp = jps = ImageFont.load_default()

ORANGE = (0xE8, 0xA3, 0x3D)
PAPER = (255, 255, 255)
GREY = (0xBD, 0xBD, 0xBD)
DISC = (0x4A, 0x4A, 0x4A)
TEXT = (0x88, 0x88, 0x88)

d.rectangle([0, 0, W, 54], fill=(20, 20, 20))
d.text((18, 12), "fix255  UIを小さく / ショットガン複数弾・距離減衰",
       font=jp, fill=PAPER)

def menu_mock(x0, y0, scale, label):
    """SAO menu mock at the given scale (1.0 = old, ~0.77 = new)."""
    pw = int(150 * scale)
    ph = int(320 * scale)
    d.rectangle([x0, y0, x0 + pw, y0 + int(ph * 0.62)], fill=PAPER)
    d.rectangle([x0, y0 + int(ph * 0.62), x0 + pw, y0 + ph],
                fill=GREY)
    cx, cy = x0 + pw // 2, y0 + int(ph * 0.34)
    ring = int(58 * scale)
    for i in range(9):
        import math
        ang = -math.pi / 2 + math.pi * 2 * i / 9
        sx = cx + int(math.cos(ang) * ring)
        sy = cy + int(math.sin(ang) * ring)
        r = max(4, int(10 * scale))
        d.ellipse([sx - r, sy - r, sx + r, sy + r],
                  fill=(0x8E, 0x8E, 0x8E))
    d.ellipse([cx - 14, cy - 30, cx + 14, cy + 34],
              fill=(0x7A, 0xC8, 0xE8))
    d.text((x0 + 10, y0 + int(ph * 0.62) + 8), "Profile",
           font=small, fill=(0x55, 0x55, 0x55))
    d.text((x0 + 10, y0 + int(ph * 0.62) + 34), "Level: 2",
           font=small, fill=(0x55, 0x55, 0x55))
    rx = x0 + pw + int(14 * scale)
    icon = int(26 * scale)
    gap = int(7 * scale)
    for i in range(5):
        iy = y0 + int(40 * scale) + i * (icon + gap)
        fill = ORANGE if i == 0 else PAPER
        d.ellipse([rx, iy, rx + icon, iy + icon], fill=fill)
    rowx = rx + icon + int(12 * scale)
    roww, rowh = int(150 * scale), int(22 * scale)
    for i, name in enumerate(["Equipment", "Items", "Skills"]):
        ry = y0 + int(20 * scale) + i * (rowh + 1)
        d.rectangle([rowx, ry, rowx + roww, ry + rowh],
                    fill=ORANGE if i == 1 else PAPER)
        r = max(4, int(8 * scale))
        d.ellipse([rowx + 13 * scale - r, ry + rowh / 2 - r,
                   rowx + 13 * scale + r, ry + rowh / 2 + r],
                  fill=DISC)
        d.text((rowx + int(27 * scale), ry + 2), name,
               font=small, fill=PAPER if i == 1 else TEXT)
    childx = rowx + roww + int(10 * scale)
    for i, name in enumerate(["ステイシアの窓", "GGOカスタマイズ"]):
        ry = y0 + int(20 * scale) + (i + 1) * (rowh + 1)
        d.rectangle([childx, ry, childx + roww, ry + rowh],
                    fill=PAPER)
        d.text((childx + int(27 * scale), ry + 2), name,
               font=jps, fill=TEXT)
    d.text((x0, y0 + ph + 10), label, font=jp, fill=PAPER)

menu_mock(30, 90, 1.35, "旧: アイコン26 / 行150x22 / プロフィール150x320")
menu_mock(30, 580, 1.35 * 116 / 150,
          "新: アイコン20 / 行116x18 / プロフィール116x248（約25%小）")

# Shotgun panel (right side, below the mocks' labels would clash,
# so draw it over the empty right-bottom area).
gx, gy = 760, 620
d.rectangle([gx - 16, gy - 16, W - 24, H - 24], fill=(24, 24, 24))
d.text((gx, gy), "ショットガン", font=jp, fill=ORANGE)
lines = [
    "1射撃 = 6発消費 -> 6ペレット同時射出",
    "各ペレットが別々に当たり判定（拡散・対象・距離）",
    "弾倉 36発（6射撃分）/ 残りが6未満ならその分だけ射出",
    "12ゲージ弾: クラフト48個・商人48個（消費増の補填）",
    "",
    "距離減衰（1ペレット 2.5ダメージ）:",
]
for i, line in enumerate(lines):
    d.text((gx, gy + 36 + i * 26), line, font=jps, fill=PAPER)
ty = gy + 36 + len(lines) * 26 + 6
for dist in (3, 6, 12, 18, 24):
    f = falloff(dist)
    per = DMG * f
    total = per * PELLETS
    d.text((gx, ty), f"{dist:2d}m: x{f:.2f}  {per:.2f}/発"
           f"  全弾命中 {total:.1f}", font=jps, fill=PAPER)
    bw = int(150 * f)
    d.rectangle([gx + 300, ty + 3, gx + 300 + bw, ty + 17],
                fill=ORANGE)
    ty += 28

out = ROOT / "preview_fix255_ui_shotgun.png"
img.save(out)
print(out)
