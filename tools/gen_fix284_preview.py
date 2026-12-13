#!/usr/bin/env python3
"""fix284 preview: enemy HP bar smaller, no name, smooth, 3D.
User screenshot image-18599686 (huge chevron gauges + overlapping
names); references image-ede0f985 / image-63aa7f2f (smooth tapered
ribbon floating in the world, white outline, extruded). The
referenced mod is a visual reference only -- no code or images
copied. Asserts the Java: no name drawing, world-space extruded
arc ribbon (arcRibbon3D / entityTranslucent), white outline
underlay, eased DISPLAY HP, continuous hpColor gradient, small
cursor. Idempotent."""
import math
import pathlib

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
BAR = (ROOT / "src/main/java/com/example/saomod/client/EnemyHpBar.java").read_text()
assert "getDisplayName" not in BAR and "drawString" not in BAR, "name still drawn"
assert "renderWorldGauges" in BAR and "arcRibbon3D" in BAR, "not 3D world ribbon"
assert "entityTranslucent" in BAR and "AFTER_TRANSLUCENT_BLOCKS" in BAR
assert "0xFFFFFF, alpha * 0.95F" in BAR, "white outline underlay missing"
assert "int cursorSize = s.boss ? 4 : 3;" in BAR, "cursor not shrunk"
assert "DISPLAY" in BAR and "taper" in BAR, "eased HP / taper missing"
assert "ARC_SPAN = 2.6" in BAR

SS = 3  # supersample, downscaled at the end for smooth edges
W, H = 1280, 820
img = Image.new("RGB", (W * SS, H * SS), (0xF2, 0xA6, 0x5C))
d = ImageDraw.Draw(img, "RGBA")


def F(size, bold=True):
    name = "NotoSansCJK-Bold.ttc" if bold else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{name}",
                              size * SS)


def rect(box, **kw):
    d.rectangle([c * SS for c in box], **kw)


def text(xy, s, font, **kw):
    d.text((xy[0] * SS, xy[1] * SS), s, font=font, **kw)


# Sky / ground like the user screenshot (dusk field).
for y in range(0, 560, 4):
    t = y / 560
    rect([0, y, W, y + 4],
         fill=(int(0xE8 + 0x10 * t), int(0x9A + 0x30 * t),
               int(0x6A + 0x40 * t)))
rect([0, 560, W, H], fill=(0x5E, 0x8F, 0x3E))
rect([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
text((24, 14), "敵HPバー 小さく・名前なし・なめらか・立体（fix284）",
     F(28), fill="white")
text((W - 400, 22), "頭上に浮く立体弧リボン／白い縁", F(18, False),
     fill=(0xB8, 0xDC, 0xF2))


def hp_color(frac):
    if frac < 0.5:
        t = frac / 0.5
        return (0xF0, int(0x30 + (0xC5 - 0x30) * t), 0x30)
    t = (frac - 0.5) / 0.5
    return (int(0xF5 + (0x35 - 0xF5) * t),
            int(0xC5 + (0xD1 - 0xC5) * t), 0x30)


def arc_band(cx, cy, rx, ry, band, frac, color, dy=0.0):
    """Far-side annulus segment (top half of an ellipse ring),
    fill running left to right, tapered ends."""
    if frac <= 0:
        return
    seg = max(6, round(48 * frac))
    pts = []
    for i in range(seg + 1):
        u = frac * i / seg
        a = math.pi + math.pi * u
        taper = 0.45 + 0.55 * math.sin(math.pi * u) ** 0.7
        pts.append(((cx + math.cos(a) * (rx + band * taper / 2)) * SS,
                    (cy + dy + math.sin(a) * (ry + band * taper / 2
                                              * ry / rx)) * SS))
    for i in range(seg, -1, -1):
        u = frac * i / seg
        a = math.pi + math.pi * u
        taper = 0.45 + 0.55 * math.sin(math.pi * u) ** 0.7
        pts.append(((cx + math.cos(a) * (rx - band * taper / 2)) * SS,
                    (cy + dy + math.sin(a) * (ry - band * taper / 2
                                              * ry / rx)) * SS))
    d.polygon(pts, fill=color)


def shade(color, f):
    return tuple(min(255, int(c * f)) for c in color[:3]) + color[3:]


def gauge_3d(cx, cy, rx, ry, band, frac, ghost):
    """Extruded look: darker copy shifted down (side faces), white
    outline underlay, dark track, ghost, fill on top."""
    layers = [(1.0, (255, 255, 255, 242), band + 7),
              (1.0, (0x20, 0x26, 0x2B, 224), band)]
    if ghost > frac:
        layers.append((ghost, (0xD8, 0xE8, 0xEC, 230), band * 0.92))
    if frac > 0:
        layers.append((frac, hp_color(frac) + (255,), band * 0.92))
    for f, color, b in layers:
        arc_band(cx, cy, rx, ry, b, f, shade(color, 0.62), dy=7)
    for f, color, b in layers:
        arc_band(cx, cy, rx, ry, b, f, color, dy=0)


def cursor(cx, cy, size):
    hw, hh = size, size * 1.7
    d.polygon([(cx * SS, (cy - hh) * SS), ((cx + hw) * SS, cy * SS),
               (cx * SS, (cy + hh) * SS), ((cx - hw) * SS, cy * SS)],
              fill=(0xE0, 0x20, 0x20))
    d.polygon([(cx * SS, (cy - hh) * SS), ((cx + hw) * SS, cy * SS),
               (cx * SS, cy * SS), ((cx - hw) * SS, cy * SS)],
              fill=(0xFF, 0x7A, 0x4A))
    cw, ch = max(0.8, size / 3), max(1.6, hh / 3)
    d.polygon([(cx * SS, (cy - ch) * SS), ((cx + cw) * SS, cy * SS),
               (cx * SS, (cy + ch) * SS), ((cx - cw) * SS, cy * SS)],
              fill=(0x8F, 0x0E, 0x0E))


def wolf(cx, ground, s, body=(0x8A, 0x8F, 0x94)):
    bw, bh = 150 * s, 78 * s
    d.rounded_rectangle([(cx - bw / 2) * SS, (ground - bh) * SS,
                         (cx + bw / 2) * SS, (ground - 26 * s) * SS],
                        radius=16 * s * SS, fill=body,
                        outline=(0x55, 0x58, 0x5C), width=int(3 * SS))
    for lx in (-bw / 2 + 18 * s, -bw / 2 + 44 * s,
               bw / 2 - 44 * s, bw / 2 - 18 * s):
        rect([cx + lx - 7 * s, ground - 34 * s, cx + lx + 7 * s, ground],
             fill=body, outline=(0x55, 0x58, 0x5C))
    hx, hy, r = cx + bw / 2 + 26 * s, ground - bh - 6 * s, 34 * s
    d.ellipse([(hx - r) * SS, (hy - r) * SS, (hx + r) * SS, (hy + r) * SS],
              fill=body, outline=(0x55, 0x58, 0x5C), width=int(3 * SS))
    for ex in (-16 * s, 14 * s):
        d.polygon([((hx + ex - 9 * s) * SS, (hy - r + 8 * s) * SS),
                   ((hx + ex) * SS, (hy - r - 24 * s) * SS),
                   ((hx + ex + 9 * s) * SS, (hy - r + 8 * s) * SS)],
                  fill=body, outline=(0x55, 0x58, 0x5C))
    for ex in (-13 * s, 13 * s):
        d.ellipse([(hx + ex - 4 * s) * SS, (hy - 6 * s) * SS,
                   (hx + ex + 4 * s) * SS, (hy + 2 * s) * SS],
                  fill=(0xE0, 0x20, 0x20))
    return hy - r - 24 * s  # top of ears


# Pack of wolves: 3D arc floating over the head, small cursor
# above it, NO names anywhere.
pack = [(225, 720, 1.0, 0.85, 0.85), (500, 745, 1.15, 0.55, 0.72),
        (775, 720, 1.0, 0.30, 0.45), (1040, 745, 1.15, 0.12, 0.20)]
for cx, ground, s, frac, ghost in pack:
    top = wolf(cx, ground, s)
    gauge_3d(cx + 18 * s, top - 12, 72 * s, 38 * s, 15 * s, frac, ghost)
    cursor(cx + 18 * s, top - 82, 9)  # gui size 3 at ~3x gui scale
text((60, H - 52), "通常の敵：頭上に立体弧リボン＋小さい赤カーソル（名前なし）",
     F(19), fill="white", stroke_width=SS, stroke_fill=(0x33, 0x33, 0x33))

# Boss inset: stacked 3D arc ribbons.
rect([880, 92, 1240, 340], fill=(0x1C, 0x22, 0x28, 225),
     outline=(0x8E, 0xC8, 0xE8), width=2 * SS)
text((900, 106), "ボス：立体弧が積み重なる", F(19), fill="white")
cursor(1010, 128, 12)  # gui size 4
d.ellipse([(975) * SS, (262) * SS, (1045) * SS, (332) * SS],
          fill=(0x66, 0x66, 0x66), outline=(0xAA, 0xAA, 0xAA),
          width=int(3 * SS))
for i in range(4):
    frac = 0.45 if i == 3 else 1.0
    ghost = 0.68 if i == 3 else 1.0
    gauge_3d(1010, 256 - i * 24, 82, 34, 14, frac, ghost)
text((900, 312), "下は満タン、一番上から減る", F(16, False),
     fill=(0xC8, 0xDC, 0xEA))

img = img.resize((W, H), Image.LANCZOS)
out = ROOT / "preview_fix284_enemy_hp_bar.png"
img.save(out)
print(out)
