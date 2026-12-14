#!/usr/bin/env python3
"""fix466: fix464 menu slide-left push + edge-cursor look (案1).

Asserts wiring in SaoMenuScreen.java, recomputes edge strength,
draws a mock: menu slid left of skill window, edge zones shaded
with turn arrows.
"""
import re
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/com/example/saomod/client/SaoMenuScreen.java"
OUT = ROOT / "preview_fix466_menu_slide_edge_look.png"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
src = JAVA.read_text(encoding="utf-8")

def const(name):
    m = re.search(rf"{name}\s*=\s*([0-9.]+)F?;", src)
    assert m, name
    return float(m.group(1))

assert const("SLIDE_MARGIN") == 6
assert "return baseLayoutX() - Math.round(menuSlide);" in src
assert "menuSlide += (slideTarget - menuSlide) * 0.18F;" in src
ZONE, YAW, PITCH = int(const("EDGE_ZONE")), const("EDGE_YAW_SPEED"), const("EDGE_PITCH_SPEED")
assert (ZONE, YAW, PITCH) == (26, 110.0, 70.0)
assert "edgeLook(mouseX, mouseY);" in src
assert src.index("edgeLook(mouseX, mouseY);") < src.index("updateHover(mouseX, mouseY);")
assert "Math.max(-90.0F, Math.min(90.0F," in src
assert "Math.min(0.05F," in src  # lag cap

def strength(pos, size):
    if pos < ZONE:
        t = 1 - pos / ZONE
        return -t * t
    if pos > size - 1 - ZONE:
        t = 1 - (size - 1 - pos) / ZONE
        return t * t
    return 0.0

assert strength(0, 427) == -1.0 and strength(426, 427) == 1.0
assert strength(213, 427) == 0.0 and strength(26, 427) == 0.0
assert abs(strength(13, 427) + 0.25) < 1e-9  # half into zone = quarter speed

W, H = 1100, 640
img = Image.new("RGB", (W, H), (24, 34, 28))
d = ImageDraw.Draw(img, "RGBA")
for y in range(0, H, 32):
    for x in range(0, W, 32):
        v = ((x * 7 + y * 13) % 5) * 6
        d.rectangle([x, y, x + 31, y + 31], fill=(30 + v, 52 + v, 36 + v))
def font(sz, bold=False):
    return ImageFont.truetype(FONTB if bold else FONT, sz)
d.text((28, 18), "fix466 メニュー左移動＋カーソル端で視点回転（案1）",
       font=font(30, True), fill=(255, 255, 255))
d.text((28, 58), "スキル窓が出るとメニュー一式が左へ。カーソルを画面端26px以内に置くと視点が回る（端ほど速い）。",
       font=font(19), fill=(210, 225, 210))
# screen mock
sx, sy, sw, sh = 60, 110, 980, 420
d.rectangle([sx, sy, sx + sw, sy + sh], fill=(52, 78, 58), outline=(255, 255, 255), width=2)
ez = 60  # exaggerated edge zone for visibility
for box in ([sx, sy, sx + ez, sy + sh], [sx + sw - ez, sy, sx + sw, sy + sh],
            [sx, sy, sx + sw, sy + ez], [sx, sy + sh - ez, sx + sw, sy + sh]):
    d.rectangle(box, fill=(30, 127, 224, 70))
for (cx, cy, dx, dy) in [(sx + 30, sy + sh // 2, -1, 0), (sx + sw - 30, sy + sh // 2, 1, 0),
                          (sx + sw // 2, sy + 30, 0, -1), (sx + sw // 2, sy + sh - 30, 0, 1)]:
    d.line([cx - dx * 18, cy - dy * 18, cx + dx * 18, cy + dy * 18],
           fill=(140, 220, 255), width=5)
    d.polygon([(cx + dx * 26, cy + dy * 26),
               (cx + dx * 10 - dy * 9, cy + dy * 10 - dx * 9),
               (cx + dx * 10 + dy * 9, cy + dy * 10 + dx * 9)], fill=(140, 220, 255))
# menu assembly (slid left) + skill window right
mx, my = sx + 150, sy + 90
d.rectangle([mx, my, mx + 110, my + 240], fill=(255, 255, 255))
d.rectangle([mx, my + 150, mx + 110, my + 240], fill=(189, 189, 189))
for j in range(5):
    iy = my + 20 + j * 48
    d.ellipse([mx + 125, iy, mx + 155, iy + 30],
              fill=(232, 163, 61) if j == 0 else (255, 255, 255))
for j, label in enumerate(["Equipment", "Customize", "Skills"]):
    ry = my + 90 + j * 34
    d.rectangle([mx + 165, ry, mx + 320, ry + 28],
                fill=(232, 163, 61) if j == 2 else (255, 255, 255))
    d.text((mx + 180, ry + 14), label, font=font(17),
           fill=(255, 255, 255) if j == 2 else (110, 110, 110), anchor="lm")
d.line([mx + 330, my + 260, mx + 190, my + 260], fill=(255, 210, 120), width=4)
d.polygon([(mx + 180, my + 260), (mx + 200, my + 252), (mx + 200, my + 268)],
          fill=(255, 210, 120))
d.text((mx + 260, my + 282), "左へ移動", font=font(18, True),
       fill=(255, 210, 120), anchor="ma")
px = sx + sw - 300
d.rectangle([px, my, px + 220, my + 240], fill=(255, 255, 255))
d.rectangle([px, my, px + 220, my + 36], fill=(232, 163, 61))
d.text((px + 16, my + 18), "ソードスキル", font=font(19), fill=(255, 255, 255), anchor="lm")
for j in range(6):
    ry = my + 46 + j * 32
    d.rectangle([px + 8, ry, px + 212, ry + 26], fill=(245, 245, 245))
d.text((28, H - 44), "最大 左右110度/秒・上下70度/秒、中央付近では回らない。WASD移動は従来通り。",
       font=font(19), fill=(235, 240, 235))
img.save(OUT)
print(OUT, img.size)
