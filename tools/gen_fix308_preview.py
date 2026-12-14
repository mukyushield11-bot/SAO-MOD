#!/usr/bin/env python3
"""fix308 preview: enemy HP gauge faces the player.
User: make the enemy HP gauge face the player. Before: the arc
lay in a near-horizontal ring plane over the head (fix284), so
at eye level it read as a thin sliver and from the side it
foreshortened. After: camera-facing billboard arc (ribbon plane
spanned by camera right/up, thickness along camera forward),
boss bars concentric. Asserts the Java wiring. Idempotent."""
import math
import pathlib

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
BAR = (ROOT / "src/main/java/com/example/saomod/client/EnemyHpBar.java").read_text()
assert "getLookVector" in BAR and "getUpVector" in BAR \
    and "getLeftVector" in BAR, "camera basis not captured"
assert "cameraRight.scale(cos * radiusH)" in BAR \
    and "cameraUp.scale(sin * radiusV)" in BAR, "arc not in camera plane"
assert "ARC_RISE = 0.62" in BAR
assert "TILT" not in BAR and "centerAngle" not in BAR, "old ring plane remains"
assert "concentric" in BAR, "boss bars not concentric"
assert "Math.PI / 2.0 + span / 2.0" in BAR, "arc not centred on screen up"

SS = 3
W, H = 1280, 820
img = Image.new("RGB", (W * SS, H * SS), (0x2E, 0x3A, 0x44))
d = ImageDraw.Draw(img, "RGBA")


def F(size, bold=True):
    name = "NotoSansCJK-Bold.ttc" if bold else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{name}",
                              size * SS)


def rect(box, **kw):
    d.rectangle([c * SS for c in box], **kw)


def text(xy, s, font, **kw):
    d.text((xy[0] * SS, xy[1] * SS), s, font=font, **kw)


for y in range(0, 600, 4):
    t = y / 600
    rect([0, y, W, y + 4],
         fill=(int(0x3A + 0x30 * t), int(0x4E + 0x38 * t),
               int(0x5E + 0x30 * t)))
rect([0, 600, W, H], fill=(0x4E, 0x6E, 0x3E))
rect([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
text((24, 14), "敵HPゲージはプレイヤーに向く（fix308）", F(28), fill="white")
text((W - 430, 22), "どの角度・高さからでも正面を向く弧", F(18, False),
     fill=(0xB8, 0xDC, 0xF2))


def hp_color(frac):
    if frac < 0.5:
        t = frac / 0.5
        return (0xF0, int(0x30 + (0xC5 - 0x30) * t), 0x30)
    t = (frac - 0.5) / 0.5
    return (int(0xF5 + (0x35 - 0xF5) * t),
            int(0xC5 + (0xD1 - 0xC5) * t), 0x30)


def arc_band(cx, cy, rx, ry, band, frac, color, dy=0.0):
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


def gauge(cx, cy, rx, ry, band, frac, ghost):
    layers = [(1.0, (255, 255, 255, 242), band + 7),
              (1.0, (0x20, 0x26, 0x2B, 224), band)]
    if ghost > frac:
        layers.append((ghost, (0xD8, 0xE8, 0xEC, 230), band * 0.92))
    if frac > 0:
        layers.append((frac, hp_color(frac) + (255,), band * 0.92))
    for f, color, b in layers:
        arc_band(cx, cy, rx, ry, b, f, shade(color, 0.62), dy=6)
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


def mob(cx, ground, s, body=(0x7A, 0x7E, 0x84), label=""):
    bw, bh = 120 * s, 95 * s
    d.rounded_rectangle([(cx - bw / 2) * SS, (ground - bh) * SS,
                         (cx + bw / 2) * SS, ground * SS],
                        radius=18 * s * SS, fill=body,
                        outline=(0x44, 0x47, 0x4C), width=int(3 * SS))
    for ex in (-24 * s, 24 * s):
        d.ellipse([(cx + ex - 7 * s) * SS, (ground - bh + 30 * s) * SS,
                   (cx + ex + 7 * s) * SS, (ground - bh + 44 * s) * SS],
                  fill=(0xE0, 0x20, 0x20))
    if label:
        tw = d.textlength(label, font=F(19)) / SS
        text((cx - tw / 2, ground + 14), label, F(19), fill="white",
             stroke_width=SS, stroke_fill=(0x33, 0x33, 0x33))
    return ground - bh


# Before: horizontal ring seen at eye level = thin sliver.
top = mob(210, 640, 1.0, label="前：水平な弧（目線だと薄い）")
gauge(210, top - 16, 88, 10, 13, 0.62, 0.78)
cursor(210, top - 46, 9)
d.line([(120 * SS, (top - 16) * SS), (300 * SS, (top - 16) * SS)],
       fill=(255, 255, 255, 90), width=SS)

# After: same full facing arc from front / side / above.
for cx, label, frac, ghost in [
        (520, "後：正面から", 0.62, 0.78),
        (800, "横から回り込んでも", 0.62, 0.78),
        (1080, "上から見下ろしても", 0.62, 0.78)]:
    top = mob(cx, 640, 1.0, label=label)
    gauge(cx, top - 8, 88, 55, 15, frac, ghost)
    cursor(cx, top - 92, 9)

# Boss inset: concentric facing arcs.
rect([60, 92, 470, 360], fill=(0x1C, 0x22, 0x28, 225),
     outline=(0x8E, 0xC8, 0xE8), width=2 * SS)
text((80, 106), "ボス：同心円の弧で積み重なる", F(19), fill="white")
cursor(265, 152, 12)
d.ellipse([230 * SS, 272 * SS, 300 * SS, 342 * SS],
          fill=(0x66, 0x66, 0x66), outline=(0xAA, 0xAA, 0xAA),
          width=int(3 * SS))
for i in range(4):
    frac = 0.45 if i == 3 else 1.0
    ghost = 0.68 if i == 3 else 1.0
    gauge(265, 268, 62 + i * 21, (62 + i * 21) * 0.62, 13, frac, ghost)
text((80, 322), "内側が下のバー、外側から減る", F(16, False),
     fill=(0xC8, 0xDC, 0xEA))

text((520, 120), "弧の面が常にプレイヤーを向く（ビルボード）", F(21),
     fill="white", stroke_width=SS, stroke_fill=(0x33, 0x33, 0x33))
text((520, 156), "立体の厚み・白い縁・なめらかな減りは従来通り", F(18, False),
     fill=(0xD8, 0xEA, 0xF4), stroke_width=SS,
     stroke_fill=(0x33, 0x33, 0x33))

img = img.resize((W, H), Image.LANCZOS)
out = ROOT / "preview_fix308_enemy_hp_bar.png"
img.save(out)
print(out)
