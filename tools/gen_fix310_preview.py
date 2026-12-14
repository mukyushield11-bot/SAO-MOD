#!/usr/bin/env python3
"""fix310 preview: enemy HP gauge mirrored horizontally, arc
bowing toward the player. User: reverse the gauge left-right,
and make the arc part visible from this side. Before (fix308):
remaining HP anchored at the player's left, draining from the
right, arc flat in the camera plane. After: remaining HP
anchored at the right, draining from the left, and the arc's
middle bows toward the camera (ends recede) so the curved part
presents its front face to the player. Asserts the Java wiring.
Idempotent."""
import math
import pathlib

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
BAR = (ROOT / "src/main/java/com/example/saomod/client/EnemyHpBar.java").read_text()
# Mirrored fill: start at the right end, sweep toward the left.
assert "Math.PI / 2.0 - span / 2.0" in BAR, "fill not anchored right"
assert "start + span * Math.min(1.0F, frac)" in BAR, "sweep not mirrored"
assert "Math.PI / 2.0 + span / 2.0" not in BAR, "old left anchor remains"
# Arc bows toward the camera, middle nearest the player.
assert "bowDepth" in BAR and "-bowDepth * Math.sin(Math.PI * u)" in BAR, \
    "arc does not bow toward the player"
assert "double u = 1.0 - frac + frac * t;" in BAR, \
    "taper/bow not pinned to the full arc"
# fix308 billboard basis is kept.
assert "cameraRight.scale(cos * radiusH)" in BAR \
    and "cameraUp.scale(sin * radiusV)" in BAR, "arc not in camera plane"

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
text((24, 14), "敵HPゲージ横方向逆向き（fix310）", F(28), fill="white")
text((W - 470, 22), "右に残って左から減る／弧がこちらへ張り出す",
     F(18, False), fill=(0xB8, 0xDC, 0xF2))


def hp_color(frac):
    if frac < 0.5:
        t = frac / 0.5
        return (0xF0, int(0x30 + (0xC5 - 0x30) * t), 0x30)
    t = (frac - 0.5) / 0.5
    return (int(0xF5 + (0x35 - 0xF5) * t),
            int(0xC5 + (0xD1 - 0xC5) * t), 0x30)


def arc_band(cx, cy, rx, ry, band, frac, color, mirror, dy=0.0):
    """Arc band; mirror=False anchors fill left (fix308),
    mirror=True anchors it right (fix310)."""
    if frac <= 0:
        return
    seg = max(6, round(48 * frac))
    pts = []
    for ring in (1, -1):
        steps = range(seg + 1) if ring == 1 else range(seg, -1, -1)
        for i in steps:
            t = i / seg
            u = (1.0 - frac + frac * t) if mirror else frac * t
            a = math.pi + math.pi * u
            taper = 0.45 + 0.55 * math.sin(math.pi * u) ** 0.7
            rr = rx + ring * band * taper / 2
            pts.append(((cx + math.cos(a) * rr) * SS,
                        (cy + dy + math.sin(a) * (ry + ring * band
                                                  * taper / 2
                                                  * ry / rx)) * SS))
    d.polygon(pts, fill=color)


def shade(color, f):
    return tuple(min(255, int(c * f)) for c in color[:3]) + color[3:]


def gauge(cx, cy, rx, ry, band, frac, ghost, mirror):
    layers = [(1.0, (255, 255, 255, 242), band + 7),
              (1.0, (0x20, 0x26, 0x2B, 224), band)]
    if ghost > frac:
        layers.append((ghost, (0xD8, 0xE8, 0xEC, 230), band * 0.92))
    if frac > 0:
        layers.append((frac, hp_color(frac) + (255,), band * 0.92))
    for f, color, b in layers:
        arc_band(cx, cy, rx, ry, b, f, shade(color, 0.62), mirror, dy=6)
    for f, color, b in layers:
        arc_band(cx, cy, rx, ry, b, f, color, mirror, dy=0)


def cursor(cx, cy, size):
    hw, hh = size, size * 1.7
    d.polygon([(cx * SS, (cy - hh) * SS), ((cx + hw) * SS, cy * SS),
               (cx * SS, (cy + hh) * SS), ((cx - hw) * SS, cy * SS)],
              fill=(0xE0, 0x20, 0x20))
    d.polygon([(cx * SS, (cy - hh) * SS), ((cx + hw) * SS, cy * SS),
               (cx * SS, cy * SS), ((cx - hw) * SS, cy * SS)],
              fill=(0xFF, 0x7A, 0x4A))


def mob(cx, ground, s, label=""):
    bw, bh = 120 * s, 95 * s
    d.rounded_rectangle([(cx - bw / 2) * SS, (ground - bh) * SS,
                         (cx + bw / 2) * SS, ground * SS],
                        radius=18 * s * SS, fill=(0x7A, 0x7E, 0x84),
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


# Before (fix308): fill anchored left. After (fix310): right.
for cx, label, mirror in [
        (240, "前：左に残る（fix308）", False),
        (560, "後：右に残る・左から減る", True)]:
    top = mob(cx, 640, 1.15, label=label)
    gauge(cx, top - 8, 105, 65, 17, 0.62, 0.78, mirror)
    cursor(cx, top - 105, 10)

# Low HP after: only the right tip remains.
top = mob(880, 640, 1.15, label="後：瀕死は右端だけ残る")
gauge(880, top - 8, 105, 65, 17, 0.18, 0.34, True)
cursor(880, top - 105, 10)

# Top-down inset: the arc bows toward the player.
rect([60, 92, 560, 360], fill=(0x1C, 0x22, 0x28, 225),
     outline=(0x8E, 0xC8, 0xE8), width=2 * SS)
text((80, 106), "上から見た弧：真ん中がこちらへ張り出す", F(19),
     fill="white")
# Enemy head (top view) and the bowed arc in front of it.
d.ellipse([275 * SS, 205 * SS, 345 * SS, 275 * SS],
          fill=(0x66, 0x66, 0x66), outline=(0xAA, 0xAA, 0xAA),
          width=int(3 * SS))
text((292, 230), "敵", F(18), fill="white")
pts = []
for i in range(41):
    u = i / 40
    x = 310 + (u - 0.5) * 340
    # Player is below in this top view, so the arc's middle
    # bows downward, toward the player.
    y = 198 + 64 * math.sin(math.pi * u)
    pts.append((x * SS, y * SS))
d.line(pts, fill=(255, 255, 255), width=13 * SS, joint="curve")
# Fill anchored right: colour the right 62% of the bowed arc.
fill_pts = [p for i, p in enumerate(pts) if i / 40 >= 1.0 - 0.62]
d.line(fill_pts, fill=hp_color(0.62), width=9 * SS, joint="curve")
text((262, 312), "プレイヤー（こちら側）", F(17, False),
     fill=(0xC8, 0xDC, 0xEA))
d.polygon([(310 * SS, 292 * SS), (298 * SS, 270 * SS),
           (322 * SS, 270 * SS)], fill=(0xB8, 0xDC, 0xF2))

text((620, 120), "横方向を反転（右に残り左から減る）", F(21),
     fill="white", stroke_width=SS, stroke_fill=(0x33, 0x33, 0x33))
text((620, 156), "弧の真ん中が手前に張り出し、曲面がこちらを向く",
     F(18, False), fill=(0xD8, 0xEA, 0xF4), stroke_width=SS,
     stroke_fill=(0x33, 0x33, 0x33))
text((620, 188), "ゴースト・ボスの同心円バーも同じ向き", F(18, False),
     fill=(0xD8, 0xEA, 0xF4), stroke_width=SS,
     stroke_fill=(0x33, 0x33, 0x33))

img = img.resize((W, H), Image.LANCZOS)
out = ROOT / "preview_fix310_enemy_hp_bar.png"
img.save(out)
print(out)
