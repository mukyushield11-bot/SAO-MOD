#!/usr/bin/env python3
"""fix220 preview: everything outside towns/villages is dungeon."""
from PIL import Image, ImageDraw, ImageFont
import math, os, random

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "preview_fix220_dungeon_field.png")


def font(size):
    for p in ("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
              "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"):
        if os.path.exists(p):
            try:
                return ImageFont.truetype(p, size)
            except Exception:
                pass
    return ImageFont.load_default()


img = Image.new("RGB", (1280, 820), (16, 22, 30))
d = ImageDraw.Draw(img)
d.text((30, 18), "町村以外は全部ダンジョン (fix220)", fill=(255, 255, 255), font=font(34))

cx, cy, r = 400, 440, 330
# dungeon field island
d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(52, 58, 52),
          outline=(230, 230, 230), width=3)
# quadrant walls
d.line([cx - r, cy, cx + r, cy], fill=(30, 30, 34), width=6)
d.line([cx, cy - r, cx, cy + r], fill=(30, 30, 34), width=6)
# maze quadrant (NW)
for i in range(6):
    x0, y0 = cx - 300 + i * 46, cy - 300
    d.rectangle([x0, y0, x0 + 34, y0 + 250], outline=(20, 20, 24), width=7)
d.text((cx - 290, cy - 70), "迷宮区（ボス）", fill=(255, 210, 150), font=font(22))
# ruins scattered in dungeon field
rng = random.Random(220)
for _ in range(46):
    ang = rng.uniform(0, math.tau)
    dist = rng.uniform(95, 305)
    x, y = cx + math.cos(ang) * dist, cy + math.sin(ang) * dist
    if x < cx and y < cy:  # keep maze quadrant clear
        continue
    d.rectangle([x - 9, y - 6, x + 9, y + 6], fill=(105, 110, 100),
                outline=(35, 38, 35), width=2)
    d.line([x - 9, y - 6, x + 9, y + 6], fill=(70, 80, 70), width=2)
d.text((cx + 120, cy - 260), "ダンジョン遺跡＋魔物", fill=(255, 170, 150), font=font(22))
d.text((cx + 90, cy + 250), "全区画が敵出現域", fill=(255, 170, 150), font=font(22))
# settlements safe (SE)
for sx, sy in ((cx + 205, cy + 120), (cx + 120, cy + 215)):
    d.ellipse([sx - 42, sy - 42, sx + 42, sy + 42], fill=(70, 130, 80),
              outline=(160, 255, 180), width=3)
    d.rectangle([sx - 12, sy - 4, sx + 12, sy + 10], fill=(250, 250, 245))
    d.polygon([(sx - 15, sy - 4), (sx, sy - 18), (sx + 15, sy - 4)],
              fill=(180, 90, 60))
d.text((cx + 150, cy + 165), "村（安全）", fill=(190, 255, 200), font=font(20))
# centre town + gate safe zone
d.ellipse([cx - 82, cy - 82, cx + 82, cy + 82], fill=(80, 145, 90),
          outline=(170, 255, 190), width=4)
d.ellipse([cx - 34, cy - 34, cx + 34, cy + 34], fill=(240, 240, 232))
d.rectangle([cx - 10, cy - 16, cx + 10, cy + 14], fill=(40, 60, 90))
d.ellipse([cx - 6, cy - 26, cx + 6, cy - 14], fill=(80, 220, 240))
d.text((cx - 78, cy + 92), "転移門・主街区（安全圏）", fill=(190, 255, 200), font=font(22))

# side panel
x0 = 790
d.rounded_rectangle([x0, 110, 1245, 740], 16, fill=(28, 40, 52))
lines = [
    ("安全なのは町村だけ", 26, (255, 230, 160)),
    ("・中心の主街区＋転移門", 21, (235, 240, 245)),
    ("　安全半径28以上（町半径+6）", 20, (190, 210, 225)),
    ("・外周集落（2〜10層）半径18", 21, (235, 240, 245)),
    ("・村人NPCの近く16も出現なし", 21, (235, 240, 245)),
    ("", 16, (255, 255, 255)),
    ("それ以外は全部ダンジョン", 26, (255, 190, 160)),
    ("・フィールド2区画＋ランドマーク", 21, (235, 240, 245)),
    ("　区画（集落外）も敵が出る", 20, (190, 210, 225)),
    ("・崩れた壁／アーチ／塔跡／祭壇", 21, (235, 240, 245)),
    ("　の遺跡を全域に散布", 20, (190, 210, 225)),
    ("・魔物は迷宮並みの強さ", 21, (235, 240, 245)),
    ("", 16, (255, 255, 255)),
    ("転移門の安全確保", 26, (170, 255, 200)),
    ("・安全圏に入った敵は消去", 21, (235, 240, 245)),
    ("・圏内の人を狙う敵は標的解除", 21, (235, 240, 245)),
    ("・22層は従来通り敵なし", 21, (235, 240, 245)),
]
y = 140
for text, size, col in lines:
    d.text((x0 + 28, y), text, fill=col, font=font(size))
    y += size + 13

img.save(OUT)
print(OUT)
