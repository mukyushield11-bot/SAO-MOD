#!/usr/bin/env python3
"""fix320 preview: enemy HP bar wobble fix -- sine bob removed,
billboard basis stabilized (yaw-only right, pitch tilt damped
to 35% and capped), time-based HP easing. Asserts Java wiring.
Idempotent."""
import math, pathlib
from PIL import Image, ImageDraw, ImageFont
ROOT = pathlib.Path(__file__).resolve().parent.parent
BAR = (ROOT / "src/main/java/com/example/saomod/client/EnemyHpBar.java").read_text()
assert "fix320" in BAR
assert "double bob" not in BAR and "+ bob" not in BAR          # bob gone
assert "cameraRight = new Vec3(-fwdH.z, 0.0, fwdH.x)" in BAR  # yaw-only right
assert "clamp(-pitch * 0.35, -0.30, 0.30)" in BAR             # damped tilt
assert "getUpVector" not in BAR and "getLeftVector" not in BAR
assert "1.0 - Math.exp(-dt * 0.75)" in BAR                    # time-based easing
assert "1.0 - Math.exp(-dt * 0.155)" in BAR
assert "Math.PI + s * Math.PI" in BAR                         # semicircle kept
SS = 3; W, H = 1280, 760
img = Image.new("RGB", (W * SS, H * SS), (0x1C, 0x22, 0x2A))
d = ImageDraw.Draw(img, "RGBA")
def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)
def text(xy, s, f, **k): d.text((xy[0] * SS, xy[1] * SS), s, font=f, **k)
def poly(pts, **k): d.polygon([(x * SS, y * SS) for x, y in pts], **k)
def line(pts, **k): d.line([(x * SS, y * SS) for x, y in pts], **k)
for y in range(0, H, 4):
    t = y / H
    d.rectangle([0, y * SS, W * SS, (y + 4) * SS],
                fill=(int(0x24 + 0x10 * t), int(0x2E + 0x14 * t), int(0x3A + 0x18 * t)))
d.rectangle([0, 0, W * SS, 64 * SS], fill=(0x22, 0x22, 0x22))
text((24, 14), "敵HPバー ぐらつき修正（fix320）", F(28), fill="white")
text((W - 520, 22), "bob廃止／傾き安定化／時間ベースの減り", F(18, False),
     fill=(0xB8, 0xDC, 0xF2))

def arc_pt(cx, cy, rx, ry, s, inset, tilt):
    a = math.pi + s * math.pi
    x = math.cos(a) * max(1, rx - inset)
    y = -math.sin(a) * max(1, ry - inset)
    return (cx + x * math.cos(tilt) - y * math.sin(tilt),
            cy + x * math.sin(tilt) + y * math.cos(tilt))
def inner_at(s, inner, drop):
    t = max(0.0, min(1.0, (s - 0.52) / 0.06)); return inner - drop * t
def arc_band(cx, cy, rx, ry, outer, inner, drop, frac, color, tilt, gloss=0):
    if frac <= 0: return
    start = 1.0 - min(1.0, frac); seg = 64
    for i in range(seg):
        s0 = max(start, i / seg); s1 = (i + 1) / seg
        if s1 <= start: continue
        poly([arc_pt(cx, cy, rx, ry, s0, outer, tilt),
              arc_pt(cx, cy, rx, ry, s1, outer, tilt),
              arc_pt(cx, cy, rx, ry, s1, inner_at(s1, inner, drop), tilt),
              arc_pt(cx, cy, rx, ry, s0, inner_at(s0, inner, drop), tilt)],
             fill=color)
        if gloss:
            poly([arc_pt(cx, cy, rx, ry, s0, gloss * 0.18, tilt),
                  arc_pt(cx, cy, rx, ry, s1, gloss * 0.18, tilt),
                  arc_pt(cx, cy, rx, ry, s1, gloss * 0.30, tilt),
                  arc_pt(cx, cy, rx, ry, s0, gloss * 0.30, tilt)],
                 fill=(255, 255, 255, 140))
def gauge(cx, cy, tilt, frac=0.72, ghost=0.85, alpha=255):
    rx, ry, band = 150, 92, 26; drop = band * 0.55
    arc_band(cx, cy, rx, ry, -4, band + 4, drop, 1.0, (255, 255, 255, alpha), tilt)
    arc_band(cx, cy, rx, ry, 0, band, drop, 1.0, (0x23, 0x27, 0x2C, alpha), tilt)
    arc_band(cx, cy, rx, ry, 2, band - 2, drop, ghost, (0xD7, 0xE3, 0xEA, alpha), tilt)
    arc_band(cx, cy, rx, ry, 2, band - 2, drop, frac, (0x2E, 0xE3, 0x2A, alpha), tilt, gloss=band)

# Left panel: before -- bob + full camera pitch roll.
text((60, 92), "いままで（ぐらつく）", F(24), fill=(0xFF, 0xB0, 0xB0))
for i, (dy, tilt) in enumerate([(-26, -0.30), (0, 0.0), (26, 0.30)]):
    gauge(320, 300 + dy, tilt, alpha=90 if i != 1 else 255)
line([(120, 470), (520, 470)], fill=(255, 255, 255, 90), width=2 * SS)
pts = [(120 + i * 4, 540 + 34 * math.sin(i / 100 * math.pi * 4)) for i in range(101)]
line(pts, fill=(0xFF, 0x80, 0x80), width=3 * SS)
text((120, 600), "上下に浮き沈み（bob）＋マウス上下で傾く", F(19, False), fill="white")

# Right panel: after -- fixed height, level.
text((700, 92), "fix320（固定）", F(24), fill=(0xB0, 0xFF, 0xB0))
gauge(960, 300, 0.0)
line([(760, 470), (1160, 470)], fill=(255, 255, 255, 90), width=2 * SS)
line([(760, 540), (1160, 540)], fill=(0x80, 0xFF, 0x80), width=3 * SS)
text((760, 600), "頭上に固定・常に水平・減りは時間ベース", F(19, False), fill="white")
text((60, H - 44), "形・質感・右に残って左から減る向きは従来通り。横に回り込むとこちらを向く。",
     F(18, False), fill=(0xC8, 0xD8, 0xE8))
img = img.resize((W, H), Image.LANCZOS)
out = ROOT / "preview_fix320_enemy_hp_bar.png"
img.save(out)
print(out)
