#!/usr/bin/env python3
"""fix261 preview: square arc-ribbon HP gauge after the reference
images (image-11eb0e42 / image-e7183d55): flat band, sharp corners,
straight cut ends, black outline, tall red cursor + name. Boss
ribbons stack. Asserts the Java draws polygons, not round dots.
Idempotent."""
import math
import pathlib

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
BAR = (ROOT / "src/main/java/com/example/saomod/client/EnemyHpBar.java").read_text()
assert "squareArc" in BAR and "ribbon(" in BAR and "polygon(" in BAR
assert "g.fill(x - size / 2" not in BAR, "round dot arc still present"
assert "size * 1.7" in BAR, "tall diamond cursor missing"

W, H = 1280, 860
img = Image.new("RGB", (W, H), (0x9E, 0xD8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
name_font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 24)
d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "HPバーは四角い弧リボン（fix261）", font=font, fill="white")
d.text((W - 560, 20), "画像真似：四角い弧ゲージ／赤カーソル＋名前",
       font=small, fill=(0xB8, 0xDC, 0xF2))
d.rectangle([0, H - 90, W, H], fill=(0x7A, 0x7A, 0x7A))


def cursor(cx, cy, size):
    hw, hh = size, round(size * 1.7)
    d.polygon([(cx, cy - hh), (cx + hw, cy), (cx, cy + hh), (cx - hw, cy)],
              fill=(0xE0, 0x20, 0x20), outline=(0x5A, 0x08, 0x08), width=2)
    d.polygon([(cx, cy - hh), (cx + hw, cy), (cx, cy), (cx - hw, cy)],
              fill=(0xFF, 0x7A, 0x4A))
    cw, ch = max(1, size // 3), max(2, hh // 3)
    d.polygon([(cx, cy - ch), (cx + cw, cy), (cx, cy + ch), (cx - cw, cy)],
              fill=(0x8F, 0x0E, 0x0E))


def ribbon(cx, cy, rx, ry, thick, span, frac, color):
    if frac <= 0:
        return
    a_bot, a_top = span, span - 2 * span * min(1.0, frac)
    seg = max(4, round(28 * frac))
    pts = []
    for i in range(seg + 1):
        a = a_top + (a_bot - a_top) * i / seg
        pts.append((cx + math.cos(a) * rx, cy + math.sin(a) * ry))
    for i in range(seg, -1, -1):
        a = a_top + (a_bot - a_top) * i / seg
        pts.append((cx + math.cos(a) * rx,
                    cy + math.sin(a) * ry + thick))
    d.polygon(pts, fill=color)


def square_arc(cx, cy, rx, ry, thick, span, frac, ghost, full=False):
    ribbon(cx, cy - 2, rx + 2, ry + 2, thick + 4, span + 0.05, 1.0, (10, 10, 10))
    ribbon(cx, cy, rx, ry, thick, span, 1.0, (0x20, 0x26, 0x2B))
    if ghost > frac:
        ribbon(cx, cy, rx, ry, thick, span, ghost, (0xD8, 0xE8, 0xEC))
    if frac > 0:
        color = (0x1F, 0xA8, 0x3C) if full or frac > 0.5 else \
            (0xF5, 0xC5, 0x18) if frac > 0.25 else (0xF0, 0x30, 0x30)
        ribbon(cx, cy, rx, ry, thick, span, frac, color)
        ribbon(cx, cy, rx, ry, thick * 0.34, span, frac,
               (255, 255, 255, 56))
    if 0 < frac < 1:
        a = span - 2 * span * frac
        p0 = (cx + math.cos(a - 0.035) * rx, cy + math.sin(a - 0.035) * ry)
        p1 = (cx + math.cos(a + 0.035) * rx, cy + math.sin(a + 0.035) * ry)
        pts = [p0, p1, (p1[0], p1[1] + thick), (p0[0], p0[1] + thick)]
        d.polygon(pts, fill=(0xFF, 0x20, 0x20))


def monster(cx, ground, scale, body, head, horns=False):
    bw, bh = 110 * scale, 170 * scale
    d.rounded_rectangle([cx - bw / 2, ground - bh, cx + bw / 2, ground],
                        radius=18 * scale, fill=body,
                        outline=(0xAA, 0xAA, 0xAA), width=4)
    r = 52 * scale
    hy = ground - bh - r + 10
    d.ellipse([cx - r, hy - r, cx + r, hy + r], fill=head,
              outline=(0xAA, 0xAA, 0xAA), width=4)
    if horns:
        d.polygon([(cx - r * 0.8, hy - r * 0.5), (cx - r - 30, hy - r - 26),
                   (cx - r * 0.2, hy - r * 0.95)], fill=(0x22, 0x22, 0x22))
        d.polygon([(cx + r * 0.8, hy - r * 0.5), (cx + r + 30, hy - r - 26),
                   (cx + r * 0.2, hy - r * 0.95)], fill=(0x22, 0x22, 0x22))
    for ex in (-20 * scale, 20 * scale):
        d.ellipse([cx + ex - 7, hy - 10, cx + ex + 7, hy + 4],
                  fill=(0xE0, 0x20, 0x20))
    return hy - r


def label(cx, top, text, size):
    cursor(cx, top - 62, size)
    d.text((cx - d.textlength(text, font=name_font) / 2, top - 34), text,
           font=name_font, fill="white", stroke_width=2,
           stroke_fill=(0x33, 0x33, 0x33))


# Normal enemy: one square ribbon, partly drained with ghost.
top = monster(310, H - 90, 1.15, (0x6E, 0x72, 0x72), (0x2E, 0x7E, 0x86))
label(310, top, "Monster Name", 13)
square_arc(310 + 64 + 14, H - 90 - 165, 95, 25, 17, 1.2, 0.62, 0.80)
d.text((140, H - 58), "通常の敵：四角い弧リボン1本", font=small, fill="white")

# Boss: stacked square ribbons, top one draining (reference image 2).
top = monster(890, H - 90, 1.5, (0x66, 0x66, 0x66), (0x7E, 0x9E, 0xD8),
              horns=True)
label(890, top, "Monster Name", 15)
n = 4
for i in range(n):
    frac = 0.45 if i == n - 1 else 1.0
    ghost = 0.68 if i == n - 1 else 1.0
    cy = H - 90 - 210 + ((n - 1) / 2 - i) * 52
    square_arc(890 + 84 + 14, cy, 88, 16, 15, 1.2, frac, ghost,
               full=frac >= 1.0)
d.text((700, H - 58), "ボス：四角い弧リボンが積み重なる", font=small,
       fill="white")

out = ROOT / "preview_fix261_square_hp_bar.png"
img.save(out)
print(out)
