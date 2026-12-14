#!/usr/bin/env python3
"""fix328 preview: bullet circle drawn only in first person;
second/third person hide it while internal spread stays.
Schematic only. Asserts Java wiring. Idempotent."""
import math
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
CLIENT = (ROOT / "src/main/java/com/example/saomod/client/ClientSetup.java").read_text()
GUN = (ROOT / "src/main/java/com/example/saomod/item/GunItem.java").read_text()

# the bullet_circle overlay gates on first person (fix328)
start = CLIENT.index('"bullet_circle"')
block = CLIENT[start:start + 9000]
assert "fix328" in block
assert "getCameraType()" in block
assert "CameraType" in block and "FIRST_PERSON" in block
# gate sits before any drawing of the circle dots
assert block.index("FIRST_PERSON") < block.index("BULLET_CIRCLE_COLOR")
# internal circle untouched: server spread + centre drift still exist
assert "currentSpreadDeg" in GUN
assert "circleOffsetDeg" in GUN
assert "spreadDirection(baseDir, spread, level)" in GUN

SS = 3
W, H = 1280, 760
img = Image.new("RGB", (W * SS, H * SS), (0x2B, 0x36, 0x42))
d = ImageDraw.Draw(img, "RGBA")


def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)


def text(xy, s, f, **k):
    d.text((xy[0] * SS, xy[1] * SS), s, font=f, **k)


def rect(box, **k):
    d.rectangle([box[0] * SS, box[1] * SS, box[2] * SS, box[3] * SS], **k)


def line(xy, **k):
    d.line([(x * SS, y * SS) for x, y in xy], **k)


def circle(cx, cy, r, color=(0x2E, 0xE6, 0xC8), dots=72):
    for i in range(dots):
        a = math.pi * 2 * i / dots
        x = cx + math.cos(a) * r
        y = cy + math.sin(a) * r
        rect([x, y, x + 3, y + 3], fill=color)


rect([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
text((24, 14), "バレットサークルは1人称のみ表示（fix328）", F(28), fill="white")
text((W - 470, 22), "2・3人称は非表示／内部の散布はそのまま", F(18, False),
     fill=(0xB8, 0xDC, 0xF2))

panels = [
    ("1人称視点", "サークル表示（従来通り）", True),
    ("3人称視点（後方）", "サークル非表示", False),
    ("2人称視点（前方）", "サークル非表示", False),
]
pw, ph, gap, x0, y0 = 392, 470, 24, 32, 96
for i, (title, sub, show) in enumerate(panels):
    x = x0 + i * (pw + gap)
    # sky / ground schematic
    rect([x, y0, x + pw, y0 + ph - 120], fill=(0x87, 0xB5, 0xD6))
    rect([x, y0 + ph - 120, x + pw, y0 + ph], fill=(0x5E, 0x8C, 0x4A))
    rect([x, y0, x + pw, y0 + ph], outline=(0x11, 0x11, 0x11), width=3 * SS)
    cx, cy = x + pw // 2, y0 + 190
    if i == 0:
        # gun silhouette bottom right + crosshair + circle
        rect([cx + 40, cy + 150, cx + 170, cy + 185], fill=(0x2A, 0x2A, 0x2A))
        rect([cx + 40, cy + 138, cx + 90, cy + 155], fill=(0x2A, 0x2A, 0x2A))
        line([(cx - 14, cy), (cx + 14, cy)], fill="white", width=3 * SS)
        line([(cx, cy - 14), (cx, cy + 14)], fill="white", width=3 * SS)
        circle(cx, cy, 105)
    else:
        # player figure holding a gun (back / front)
        hx, hy = cx, y0 + 210
        rect([hx - 26, hy - 70, hx + 26, hy - 18], fill=(0xE8, 0xC8, 0xA0))  # head
        rect([hx - 34, hy - 18, hx + 34, hy + 80], fill=(0x3A, 0x5A, 0x8C))   # body
        rect([hx - 32, hy + 80, hx - 4, hy + 170], fill=(0x2E, 0x3A, 0x5E))   # legs
        rect([hx + 4, hy + 80, hx + 32, hy + 170], fill=(0x2E, 0x3A, 0x5E))
        rect([hx + 30, hy + 6, hx + 120, hy + 24], fill=(0x2A, 0x2A, 0x2A))   # gun
        if i == 2:  # front: face dots
            rect([hx - 14, hy - 48, hx - 6, hy - 40], fill=(0x22, 0x22, 0x22))
            rect([hx + 6, hy - 48, hx + 14, hy - 40], fill=(0x22, 0x22, 0x22))
        # dashed ghost = internal circle still there, just not drawn
        for k in range(36):
            if k % 2:
                continue
            a = math.pi * 2 * k / 36
            gx = cx + math.cos(a) * 105
            gy = cy + math.sin(a) * 105
            rect([gx, gy, gx + 3, gy + 3], fill=(0xFF, 0xFF, 0xFF, 90))
        text((cx - 118, cy - 140), "（内部的にはある）", F(17, False),
             fill=(0xFF, 0xFF, 0xFF, 170))
    text((x + 18, y0 + ph + 16), title, F(24),
         fill=(0x7D, 0xE0, 0x8A) if show else (0xFF, 0x9A, 0x9A))
    text((x + 18, y0 + ph + 52), sub, F(19, False), fill=(0xE8, 0xF4, 0xFA))

text((32, H - 44),
     "内部：散布・中心ずれ・脈動・移動での拡大は視点に関係なく従来通り効く（見えないだけで当たる範囲は同じ）",
     F(19, False), fill=(0xB8, 0xDC, 0xF2))

out = ROOT / "preview_fix328_bullet_circle.png"
img = img.resize((W, H), Image.LANCZOS)
img.save(out)
print(out)
