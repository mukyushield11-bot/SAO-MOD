#!/usr/bin/env python3
"""fix331 preview: solo light blade right-click head-first spin dive.
Schematic only. Asserts Java wiring. Idempotent."""
import math
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
ABILITY = (ROOT / "src/main/java/com/example/saomod/ability/AbilityManager.java").read_text()
GUN = (ROOT / "src/main/java/com/example/saomod/item/GunItem.java").read_text()

# solo only: light blade main, no offhand pistol (pistol -> X combo)
assert "GunItem.isLightblade(player.getMainHandItem())" in ABILITY
assert "!GunItem.isHandgun(player.getOffhandItem())" in ABILITY
assert "startLightbladeSpinDive(player, now)" in ABILITY
assert "startLightbladePistolCombo" in ABILITY  # fix329 X route kept
# head-first full rotation over the rush, steering + contact strike
assert "LIGHTBLADE_SPIN_DIVE_TICKS = 18" in ABILITY
assert "LIGHTBLADE_SPIN_DIVE_COOLDOWN_TICKS = 6 * 20" in ABILITY
assert "LIGHTBLADE_SPIN_DIVE_DAMAGE = 18.0F" in ABILITY
assert "tickLightbladeSpinDives(event.getServer(), now)" in ABILITY
assert "player.distanceToSqr(target) <= 3.2 * 3.2" in ABILITY
assert "フォトン・スラッシュ（回転突入）" in ABILITY
assert "単体: 右クリック長押しで頭から回転して突っ込む" in GUN

SS = 3
W, H = 1280, 760
img = Image.new("RGB", (W * SS, H * SS), (0x2B, 0x36, 0x42))
d = ImageDraw.Draw(img, "RGBA")


def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)


def text(xy, s, f, **k):
    d.text((xy[0] * SS, xy[1] * SS), s, font=f, **k)


def line(pts, **k):
    d.line([(x * SS, y * SS) for x, y in pts], **k)


def ellipse(box, **k):
    d.ellipse([box[0] * SS, box[1] * SS, box[2] * SS, box[3] * SS], **k)


def rect(box, **k):
    d.rectangle([box[0] * SS, box[1] * SS, box[2] * SS, box[3] * SS], **k)


text((48, 36), "fix331 光剣単体：右クリックで頭から回転して突っ込む", F(34),
     fill=(255, 255, 255))
text((48, 88), "フォトン・スラッシュ（回転突入）／18tickで縦1回転しながら突進、接触か回転完了で斬撃18",
     F(21, False), fill=(190, 210, 225))

# ground
rect((40, 620, 1240, 628), fill=(120, 140, 110))
for x in range(60, 1240, 80):
    line([(x, 628), (x - 18, 652)], fill=(90, 110, 85), width=3 * SS)

# trajectory arc
pts = []
for i in range(61):
    t = i / 60
    x = 150 + t * 820
    y = 560 - math.sin(t * math.pi) * 300 - t * 40
    pts.append((x, y))
line(pts, fill=(110, 220, 255, 160), width=4 * SS)
for i in range(0, 61, 6):
    x, y = pts[i]
    ellipse((x - 5, y - 5, x + 5, y + 5), fill=(170, 240, 255))


def figure(cx, cy, angle_deg, blade=(120, 230, 255), alpha=255):
    """Stick figure rotated head-first by angle (0=upright, 180=inverted)."""
    a = math.radians(angle_deg)
    # body axis: head direction rotates forward (clockwise on screen)
    hx, hy = math.sin(a), -math.cos(a)          # toward head
    rx, ry = math.cos(a), math.sin(a)           # toward right hand
    head = (cx + hx * 52, cy + hy * 52)
    hip = (cx - hx * 34, cy - hy * 34)
    ellipse((head[0] - 17, head[1] - 17, head[0] + 17, head[1] + 17),
            outline=(255, 255, 255, alpha), width=5 * SS)
    line([(head[0] - hx * 14, head[1] - hy * 14), hip],
         fill=(255, 255, 255, alpha), width=7 * SS)
    # legs trailing
    for s in (-1, 1):
        foot = (hip[0] - hx * 46 + rx * 20 * s, hip[1] - hy * 46 + ry * 20 * s)
        line([hip, foot], fill=(220, 230, 240, alpha), width=6 * SS)
    # sword arm + photon blade pointing along head direction (dive tip)
    shoulder = (cx + hx * 30, cy + hy * 30)
    hand = (shoulder[0] + hx * 34 + rx * 14, shoulder[1] + hy * 34 + ry * 14)
    line([shoulder, hand], fill=(255, 255, 255, alpha), width=6 * SS)
    tip = (hand[0] + hx * 92, hand[1] + hy * 92)
    line([hand, tip], fill=blade + (alpha,), width=9 * SS)
    line([hand, tip], fill=(255, 255, 255, alpha), width=3 * SS)
    # other arm tucked
    hand2 = (shoulder[0] - rx * 30 - hx * 10, shoulder[1] - ry * 30 - hy * 10)
    line([shoulder, hand2], fill=(220, 230, 240, alpha), width=6 * SS)
    return tip


# poses along the arc: upright -> head-first -> inverted -> landing
poses = [(150, 560, 0), (330, 415, 80), (540, 330, 175),
         (750, 380, 265), (950, 500, 345)]
for i, (x, y, ang) in enumerate(poses):
    figure(x, y, ang, alpha=255 if i in (2, 4) else 170)
    # rotation ring
    ellipse((x - 95, y - 95, x + 95, y + 95),
            outline=(110, 220, 255, 90), width=3 * SS)

# enemy at the end
ex, ey = 1110, 520
ellipse((ex - 24, ey - 120, ex + 24, ey - 72), outline=(255, 120, 120),
        width=6 * SS)
line([(ex, ey - 72), (ex, ey - 6)], fill=(255, 120, 120), width=9 * SS)
line([(ex, ey - 6), (ex - 30, ey + 70)], fill=(255, 120, 120), width=7 * SS)
line([(ex, ey - 6), (ex + 30, ey + 70)], fill=(255, 120, 120), width=7 * SS)
line([(ex, ey - 55), (ex - 42, ey - 15)], fill=(255, 120, 120), width=7 * SS)
line([(ex, ey - 55), (ex + 42, ey - 15)], fill=(255, 120, 120), width=7 * SS)
# impact burst
for k in range(10):
    a = math.radians(k * 36)
    line([(ex - 60 + math.cos(a) * 18, ey - 70 + math.sin(a) * 18),
          (ex - 60 + math.cos(a) * 52, ey - 70 + math.sin(a) * 52)],
         fill=(255, 220, 120), width=5 * SS)
text((ex + 42, ey - 108), "敵", F(26), fill=(255, 160, 160))

labels = [(70, 648, "右長押し離す→跳び上がる"),
          (300, 250, "頭から回転"),
          (492, 180, "逆さまのまま突進\n（光の輪の軌跡）"),
          (700, 240, "回転しながら加速"),
          (852, 648, "接触／回転完了で斬撃")]
for x, y, s in labels:
    text((x, y), s, F(20), fill=(225, 240, 250))

text((48, 712), "オフハンドピストル時は従来の右クリック技＋X特殊モーション（fix329）のまま／CD6秒（仮）・クリエイティブはCDなし",
     F(19, False), fill=(170, 195, 210))

out = ROOT / "preview_fix331_lightblade_spin_dive.png"
img.resize((W, H), Image.LANCZOS).save(out)
print(out)
