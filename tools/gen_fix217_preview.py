#!/usr/bin/env python3
"""fix217 preview: Aincrad floors 2-10 elaboration (schematic)."""
from PIL import Image, ImageDraw, ImageFont
import math, os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "preview_fix217_floors2_10.png")
FLOORS = [
    (2, "ウルバス", "牛・テーブルマウンテン", (150, 105, 60), (120, 85, 45)),
    (3, "ズムフト", "巨木・蜘蛛の洞窟", (45, 110, 55), (35, 85, 40)),
    (4, "ロービア", "水路・ヨフェル城", (70, 130, 180), (50, 100, 150)),
    (5, "カルルイン", "遺跡・地下墓地", (60, 150, 145), (45, 115, 110)),
    (6, "スタキオン", "パズル・星形の湖", (220, 190, 70), (185, 155, 50)),
    (7, "第7層", "渓谷・滝・竹林", (110, 190, 90), (80, 150, 65)),
    (8, "フリーベン", "風車・花と牧場", (240, 220, 150), (210, 185, 110)),
    (9, "第9層", "鍾乳洞・結晶", (110, 90, 170), (80, 65, 135)),
    (10, "千蛇城", "城下町・蛇の石像", (200, 70, 70), (160, 50, 50)),
]

def font(size):
    for p in ("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
              "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"):
        if os.path.exists(p):
            try:
                return ImageFont.truetype(p, size)
            except Exception:
                pass
    return ImageFont.load_default()

img = Image.new("RGB", (1500, 1080), (18, 26, 34))
d = ImageDraw.Draw(img)
d.text((30, 18), "Aincrad floors 2-10 (fix217)", fill=(255, 255, 255), font=font(34))
d.text((30, 62), "outer settlements x2 / themed boss hall / field terrain / NPC+animals",
       fill=(170, 200, 220), font=font(20))
for i, (floor, name, theme, col, dark) in enumerate(FLOORS):
    x0 = 30 + (i % 3) * 490
    y0 = 105 + (i // 3) * 320
    d.rounded_rectangle([x0, y0, x0 + 460, y0 + 295], 14, fill=(28, 40, 52))
    cx, cy, r = x0 + 150, y0 + 165, 105
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=col, outline=(255, 255, 255), width=2)
    d.line([cx - r, cy, cx + r, cy], fill=dark, width=4)
    d.line([cx, cy - r, cx, cy + r], fill=dark, width=4)
    # centre town + gate
    d.ellipse([cx - 18, cy - 18, cx + 18, cy + 18], fill=(245, 245, 240))
    d.ellipse([cx - 5, cy - 5, cx + 5, cy + 5], fill=(60, 200, 230))
    # dungeon quadrant (rotates), landmark + settlements
    ang = math.radians(45 + floor * 90)
    dx, dy = cx + int(math.cos(ang) * 68), cy + int(math.sin(ang) * 68)
    d.rectangle([dx - 20, dy - 20, dx + 20, dy + 20], outline=(30, 30, 30), width=5)
    d.rectangle([dx - 8, dy - 8, dx + 8, dy + 8], fill=dark)
    lx, ly = cx - int(math.cos(ang) * 62), cy - int(math.sin(ang) * 62)
    d.polygon([(lx, ly - 22), (lx - 16, ly + 14), (lx + 16, ly + 14)], fill=(255, 240, 200))
    for sx, sy in ((lx + 34, ly + 26), (lx - 30, ly + 34)):
        d.rectangle([sx - 9, sy - 6, sx + 9, sy + 8], fill=(255, 255, 255))
        d.polygon([(sx - 11, sy - 6), (sx, sy - 16), (sx + 11, sy - 6)], fill=dark)
    tx = x0 + 285
    d.text((tx, y0 + 28), f"Floor {floor}", fill=(255, 255, 255), font=font(26))
    d.text((tx, y0 + 70), name, fill=(255, 220, 140), font=font(22))
    for j, line in enumerate([theme, "settlements x2", "boss hall themed",
                              "field terrain", "NPC / animals"]):
        d.text((tx, y0 + 112 + j * 30), "- " + line,
               fill=(205, 220, 235), font=font(17))
    # boss hall carpet strip
    d.rectangle([tx, y0 + 262, tx + 150, y0 + 282], fill=dark)
    d.rectangle([tx + 62, y0 + 262, tx + 88, y0 + 282], fill=col)
img.save(OUT)
print(OUT)
