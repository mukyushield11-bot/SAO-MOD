#!/usr/bin/env python3
"""fix322 preview: enemy HP bar distortion fix. The semicircle
bend (fix315/318) looked warped, so the gauge is now the
straight stepped ribbon from reference image-06f90256.png
as-is. Asserts Java wiring. Idempotent."""
import pathlib
from PIL import Image, ImageDraw, ImageFont
ROOT = pathlib.Path(__file__).resolve().parent.parent
BAR = (ROOT / "src/main/java/com/example/saomod/client/EnemyHpBar.java").read_text()
assert "fix322" in BAR and "image-06f90256.png" in BAR
assert "straightLayers" in BAR and "straightBand" in BAR
assert "arcBand" not in BAR and "arcPoint" not in BAR       # bend removed
assert "Math.PI + s * Math.PI" not in BAR                  # no arc mapping
assert "straightBottom" in BAR                             # stepped cut-away
assert "1.0 - 2.0 * Math.min(1.0F, frac)" in BAR          # right-anchored
assert "bossBarHeight" in BAR and "normalBarHeight" in BAR
SS = 3; W, H = 1280, 760
img = Image.new("RGB", (W * SS, H * SS), (0x2B, 0x36, 0x42))
d = ImageDraw.Draw(img, "RGBA")
def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)
def text(xy, s, f, **k): d.text((xy[0] * SS, xy[1] * SS), s, font=f, **k)
def poly(pts, **k): d.polygon([(x * SS, y * SS) for x, y in pts], **k)

d.rectangle([0, 0, W * SS, 64 * SS], fill=(0x22, 0x22, 0x22))
text((24, 14), "敵HPバー 歪み修正（fix322）", F(28), fill="white")
text((W - 500, 22), "半円の曲げを廃止／直線リボンがベース", F(18, False),
     fill=(0xB8, 0xDC, 0xF2))

def bottom(x):
    t = max(0.0, min(1.0, (x + 0.04) / 0.24))
    return -0.5 + 0.58 * t
def band(cx, cy, half_w, height, inset, frac, color, gloss=False):
    if frac <= 0: return
    ix, iy = inset / half_w, inset / height
    left, right, top = -1 + ix, 1 - ix, 0.5 - iy
    start = max(left, 1 - 2 * min(1.0, frac) + ix)
    if start >= right: return
    pts = [(start, top), (right, top), (right, bottom(1.0) + iy)]
    if start < 0.20: pts.append((max(start, 0.20), bottom(0.20) + iy))
    if start < -0.04: pts.append((-0.04, bottom(-0.04) + iy))
    pts.append((start, bottom(start - ix) + iy))
    poly([(cx + x * half_w, cy - y * height) for x, y in pts], fill=color)
    if gloss:
        hx0, hx1 = max(start + 0.10, -0.84), min(right - 0.08, 0.92)
        if hx1 > hx0:
            poly([(cx + hx0 * half_w, cy - 0.39 * height),
                  (cx + hx1 * half_w, cy - 0.39 * height),
                  (cx + hx1 * half_w, cy - 0.30 * height),
                  (cx + hx0 * half_w, cy - 0.30 * height)],
                 fill=(255, 255, 255, 140))
def gauge(cx, cy, half_w, height, frac, ghost, color):
    band(cx, cy, half_w, height, -5, 1.0, (255, 255, 255))
    band(cx, cy, half_w, height, 0, 1.0, (0x23, 0x27, 0x2C))
    if ghost > frac:
        band(cx, cy, half_w, height, 2.5, ghost, (0xD7, 0xE3, 0xEA))
    band(cx, cy, half_w, height, 2.5, frac, color, gloss=True)

# Boss stack, straight reference proportions: right tips aligned,
# lower rows longer to the left, top row draining.
text((640, 92), "The Skull Reaper", F(30), fill="white", anchor="ma")
# red cursor diamond
cx, cy = 640, 82
poly([(cx, cy - 13), (cx + 7, cy), (cx, cy + 13), (cx - 7, cy)],
     fill=(0xE0, 0x20, 0x20))
rows = [(0.42, 0.62, (0xF6, 0xC8, 0x2A)), (1.0, 1.0, (0x2E, 0xE3, 0x2A)),
        (1.0, 1.0, (0x2E, 0xE3, 0x2A)), (1.0, 1.0, (0x2E, 0xE3, 0x2A)),
        (1.0, 1.0, (0x2E, 0xE3, 0x2A))]
for row, (frac, ghost, color) in enumerate(rows):
    half_w = 330 + row * 26
    gauge(640 + 330 - half_w, 175 + row * 72, half_w, 46, frac, ghost, color)

text((60, 580), "通常敵（1本）", F(20), fill="white")
gauge(330, 640, 240, 40, 0.68, 0.84, (0x2E, 0xE3, 0x2A))
text((760, 580), "瀕死（右端だけ赤く残る）", F(20), fill="white")
gauge(990, 640, 240, 40, 0.14, 0.30, (0xF2, 0x2E, 0x2A))
text((60, H - 40), "直線のまま：白縁・黒い空き・ゴースト・右下の段差。曲げないので歪まない。",
     F(18, False), fill=(0xC8, 0xD8, 0xE8))
img = img.resize((W, H), Image.LANCZOS)
out = ROOT / "preview_fix322_enemy_hp_bar.png"
img.save(out)
print(out)
