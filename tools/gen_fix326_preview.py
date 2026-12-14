#!/usr/bin/env python3
"""fix326 preview: HP bar for normal mobs and other mods' enemies.
Schematic: vanilla zombie (red cursor), cow/villager (green cursor),
foreign boss (name + stacked bars), SAO enemy unchanged.
Asserts Java wiring. Idempotent."""
import math
import pathlib
from PIL import Image, ImageDraw, ImageFont
ROOT = pathlib.Path(__file__).resolve().parent.parent
BAR = (ROOT / "src/main/java/com/example/saomod/client/EnemyHpBar.java").read_text()
assert "fix326" in BAR
assert "PASSIVE_RANGE = 24.0" in BAR
assert "FOREIGN_BOSS_HP = 200.0F" in BAR
assert "living instanceof Player" in BAR
assert "living instanceof ArmorStand" in BAR
assert "b.isAlliedSummon()" in BAR
assert "boolean hostile = living instanceof Enemy" in BAR
assert "namespaceOf(living)" in BAR
assert "BOSS_EVENT_PROGRESS" in BAR and "setCanceled(true)" in BAR
assert "0xFF2EC84A" in BAR  # green cursor for non-hostiles
assert "if (!hostile)" not in BAR  # old eligibility gate gone
assert "ARC_HALF_ANGLE = 0.42" in BAR  # fix324 design kept

SS = 3; W, H = 1280, 820
img = Image.new("RGB", (W * SS, H * SS), (0x2B, 0x36, 0x42))
d = ImageDraw.Draw(img, "RGBA")
def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)
def text(xy, s, f, **k): d.text((xy[0] * SS, xy[1] * SS), s, font=f, **k)
def poly(pts, **k): d.polygon([(x * SS, y * SS) for x, y in pts], **k)
def rect(xy, **k): d.rectangle([c * SS for c in xy], **k)

d.rectangle([0, 0, W * SS, 64 * SS], fill=(0x22, 0x22, 0x22))
text((24, 14), "HPバーを通常MOB・他MOD敵にも（fix326）", F(28), fill="white")
text((W - 520, 22), "敵=赤カーソル／通常MOB=緑カーソル", F(18, False),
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
    xs = [start]
    x = math.ceil(start / 0.08) * 0.08
    while x < right - 1e-6:
        if x > start + 1e-6: xs.append(x)
        x += 0.08
    for c in (-0.04, 0.20):
        if start + 1e-6 < c < right - 1e-6: xs.append(c)
    xs.append(right); xs = sorted(set(xs))
    for a, b in zip(xs, xs[1:]):
        poly([(cx + a * half_w, cy - top * height),
              (cx + b * half_w, cy - top * height),
              (cx + b * half_w, cy - (bottom(b) + iy) * height),
              (cx + a * half_w, cy - (bottom(a) + iy) * height)],
             fill=color)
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
def cursor(cx, cy, hostile, size=9):
    main = (0xE0, 0x20, 0x20) if hostile else (0x2E, 0xC8, 0x4A)
    facet = (0xFF, 0x7A, 0x4A) if hostile else (0x7A, 0xE8, 0x8A)
    poly([(cx, cy - size * 1.7), (cx + size, cy), (cx, cy + size * 1.7),
          (cx - size, cy)], fill=main)
    poly([(cx, cy - size * 1.7), (cx + size, cy), (cx, cy),
          (cx - size, cy)], fill=facet)
def mob(cx, cy, body, head, label, sub):
    rect([cx - 34, cy, cx + 34, cy + 92], fill=body)
    rect([cx - 26, cy - 52, cx + 26, cy], fill=head)
    text((cx, cy + 108), label, F(22), fill="white", anchor="ma")
    text((cx, cy + 140), sub, F(16, False), fill=(0xB8, 0xDC, 0xF2),
         anchor="ma")

GREEN = (0x2E, 0xE3, 0x2A); YELLOW = (0xF6, 0xC8, 0x2A)
# Vanilla hostile
cursor(210, 150, True); gauge(210, 205, 105, 26, 0.62, 0.78, YELLOW)
mob(210, 300, (0x2E, 0x6B, 0x6B), (0x5A, 0x8F, 0x4A),
    "ゾンビ（通常MOB）", "赤カーソル・40m")
# Passive animal
cursor(520, 150, False); gauge(520, 205, 105, 26, 1.0, 1.0, GREEN)
mob(520, 300, (0x8A, 0x6B, 0x4A), (0xA8, 0x8A, 0x68),
    "ウシ・村人など", "緑カーソル・24m")
# SAO enemy unchanged
cursor(830, 150, True); gauge(830, 205, 105, 26, 0.85, 0.85, GREEN)
mob(830, 300, (0x4A, 0x3A, 0x6B), (0x6B, 0x5A, 0x8F),
    "SAO敵（従来通り）", "赤カーソル・40m")
# Foreign boss: name + stacked bars, vanilla boss bar cancelled
text((640, 560), "ウィザー／他MODボス（HP200以上）", F(24),
     fill="white", anchor="ma")
cursor(640, 612, True, 11)
for i, frac in enumerate([0.45, 1.0, 1.0]):
    gauge(640 + i * 14, 660 + i * 34, 300 - i * 0, 26,
          frac, min(1.0, frac + 0.18) if i == 0 else frac,
          YELLOW if i == 0 else GREEN)
text((640, 772), "名前＋複数バー表示／バニラのボスバーは出ない",
     F(17, False), fill=(0xB8, 0xDC, 0xF2), anchor="ma")

img = img.resize((W, H), Image.LANCZOS)
out = ROOT / "preview_fix326_enemy_hp_bar.png"
img.save(out)
print(out)
