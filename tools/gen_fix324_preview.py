#!/usr/bin/env python3
"""fix324 preview: keep the fix322 2D HP bar design as-is, but
bend the ribbon in depth into a 3D arc (middle bows toward the
player, ends recede). Front view = same flat bar with gentle
cosine shading toward the ends; top-down schematic shows the
arc. Asserts Java wiring. Idempotent."""
import math
import pathlib
from PIL import Image, ImageDraw, ImageFont
ROOT = pathlib.Path(__file__).resolve().parent.parent
BAR = (ROOT / "src/main/java/com/example/saomod/client/EnemyHpBar.java").read_text()
assert "fix324" in BAR
assert "ARC_HALF_ANGLE = 0.42" in BAR
assert "curvedLayers" in BAR and "curvedBand" in BAR and "curvedStrip" in BAR
assert "straightBand" not in BAR and "polyPrism" not in BAR
assert "double depth = -(cos - cosHalf) * radius" in BAR   # depth-only bend
assert "halfW / Math.sin(ARC_HALF_ANGLE)" in BAR           # chord width kept
assert "0.88" in BAR and "Math.cos(midAngle)" in BAR       # end shading falloff
assert "1.0 - 2.0 * Math.min(1.0F, frac)" in BAR           # right-anchored
assert "steppedBottom" in BAR                              # stepped cut-away
HALF_ANGLE = 0.42
SS = 3; W, H = 1280, 820
img = Image.new("RGB", (W * SS, H * SS), (0x2B, 0x36, 0x42))
d = ImageDraw.Draw(img, "RGBA")
def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)
def text(xy, s, f, **k): d.text((xy[0] * SS, xy[1] * SS), s, font=f, **k)
def poly(pts, **k): d.polygon([(x * SS, y * SS) for x, y in pts], **k)

d.rectangle([0, 0, W * SS, 64 * SS], fill=(0x22, 0x22, 0x22))
text((24, 14), "敵HPバー 2Dのまま立体弧（fix324）", F(28), fill="white")
text((W - 560, 22), "正面は今のバー／奥行きだけ弧に曲げる", F(18, False),
     fill=(0xB8, 0xDC, 0xF2))

def bottom(x):
    t = max(0.0, min(1.0, (x + 0.04) / 0.24))
    return -0.5 + 0.58 * t
def shade(color, f):
    return tuple(min(255, int(c * f)) for c in color[:3]) + color[3:]
def band(cx, cy, half_w, height, inset, frac, color, gloss=False):
    """Front view of the depth arc: x maps through sin(angle) so
    the chord endpoints keep the old width; each segment is
    shaded by cos(angle), darker toward the receding ends."""
    if frac <= 0: return
    ix, iy = inset / half_w, inset / height
    left, right, top = -1 + ix, 1 - ix, 0.5 - iy
    start = max(left, 1 - 2 * min(1.0, frac) + ix)
    if start >= right: return
    xs = [start]
    x = math.ceil(start / 0.08) * 0.08
    while x < right - 1e-6:
        if x > start + 1e-6: xs.append(x)
        x += 0.08
    for c in (-0.04, 0.20):
        if start + 1e-6 < c < right - 1e-6: xs.append(c)
    xs.append(right); xs = sorted(set(xs))
    radius = half_w / math.sin(HALF_ANGLE)
    def px(x): return cx + math.sin(x * HALF_ANGLE) * radius
    for a, b in zip(xs, xs[1:]):
        f = 0.88 + 0.12 * math.cos((a + b) / 2 * HALF_ANGLE)
        poly([(px(a), cy - top * height), (px(b), cy - top * height),
              (px(b), cy - (bottom(b) + iy) * height),
              (px(a), cy - (bottom(a) + iy) * height)],
             fill=shade(color, f))
    if gloss:
        hx0, hx1 = max(start + 0.10, -0.84), min(right - 0.08, 0.92)
        if hx1 > hx0:
            poly([(px(hx0), cy - 0.39 * height), (px(hx1), cy - 0.39 * height),
                  (px(hx1), cy - 0.30 * height), (px(hx0), cy - 0.30 * height)],
                 fill=(255, 255, 255, 140))
def gauge(cx, cy, half_w, height, frac, ghost, color):
    band(cx, cy, half_w, height, -5, 1.0, (255, 255, 255))
    band(cx, cy, half_w, height, 0, 1.0, (0x23, 0x27, 0x2C))
    if ghost > frac:
        band(cx, cy, half_w, height, 2.5, ghost, (0xD7, 0xE3, 0xEA))
    band(cx, cy, half_w, height, 2.5, frac, color, gloss=True)

# Boss stack, front view: same 2D design, ends slightly shaded.
text((640, 92), "The Skull Reaper", F(30), fill="white", anchor="ma")
cx, cy = 640, 82
poly([(cx, cy - 13), (cx + 7, cy), (cx, cy + 13), (cx - 7, cy)],
     fill=(0xE0, 0x20, 0x20))
rows = [(0.42, 0.62, (0xF6, 0xC8, 0x2A)), (1.0, 1.0, (0x2E, 0xE3, 0x2A)),
        (1.0, 1.0, (0x2E, 0xE3, 0x2A)), (1.0, 1.0, (0x2E, 0xE3, 0x2A)),
        (1.0, 1.0, (0x2E, 0xE3, 0x2A))]
for row, (frac, ghost, color) in enumerate(rows):
    half_w = 330 + row * 26
    gauge(640 + 330 - half_w, 168 + row * 62, half_w, 42, frac, ghost, color)

text((60, 500), "通常敵（1本）", F(20), fill="white")
gauge(330, 552, 240, 38, 0.68, 0.84, (0x2E, 0xE3, 0x2A))
text((760, 500), "瀕死（右端だけ赤く残る）", F(20), fill="white")
gauge(990, 552, 240, 38, 0.14, 0.30, (0xF2, 0x2E, 0x2A))

# Top-down schematic: the ribbon as a depth arc over the enemy.
text((60, 620), "上から見た図（奥行きの弧）", F(20), fill="white")
ox, oy, half_w = 640, 712, 430
radius = half_w / math.sin(HALF_ANGLE)
pts = []
for i in range(41):
    x = -1 + i / 20
    a = x * HALF_ANGLE
    depth = -(math.cos(a) - math.cos(HALF_ANGLE)) * radius
    pts.append((ox + math.sin(a) * radius, oy + depth * 0.55))
# chord (old flat bar) dashed
for x in range(int(ox - half_w), int(ox + half_w), 26):
    d.line([(x * SS, oy * SS), ((x + 14) * SS, oy * SS)],
           fill=(0x8A, 0x9A, 0xAA), width=2 * SS)
d.line([(x * SS, y * SS) for x, y in pts], fill=(0x2E, 0xE3, 0x2A),
       width=7 * SS)
d.line([(x * SS, y * SS) for x, y in pts], fill=(255, 255, 255),
       width=2 * SS)
# enemy dot + player side label
d.ellipse([(ox - 12) * SS, (oy - 12) * SS, (ox + 12) * SS, (oy + 12) * SS],
          fill=(0xE0, 0x20, 0x20))
text((ox + 24, oy - 4), "敵", F(18), fill="white")
text((ox, oy - 82), "真ん中がプレイヤー側へ張り出す", F(18, False),
     fill=(0xC8, 0xD8, 0xE8), anchor="ma")
text((ox - half_w, oy + 14), "端は奥へ", F(16, False), fill=(0xC8, 0xD8, 0xE8))
text((ox + half_w, oy + 14), "端は奥へ", F(16, False),
     fill=(0xC8, 0xD8, 0xE8), anchor="ra")
text((60, H - 38), "正面の形・質感はfix322のまま。横に回り込むと弧が見える（±24度）。",
     F(18, False), fill=(0xC8, 0xD8, 0xE8))
img = img.resize((W, H), Image.LANCZOS)
out = ROOT / "preview_fix324_enemy_hp_bar.png"
img.save(out)
print(out)
