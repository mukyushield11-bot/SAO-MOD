#!/usr/bin/env python3
"""fix441 preview + wiring asserts. Idempotent.
Floor 22: Coral village main town (fixed south gate) + SW
lakeside log house, forest/water, no field monsters."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import math, random

ROOT = Path(__file__).resolve().parent.parent
ain = (ROOT / "src/main/java/com/example/saomod/aincrad"
       / "Aincrad.java").read_text()
data = (ROOT / "src/main/java/com/example/saomod/aincrad"
        / "AincradFloorData.java").read_text()

for token in ["buildCoralVillage", "buildCoralLake",
              "buildCoralForest", "buildCoralLogHouse",
              "buildCoralPath", "coralVillageCenter",
              "coralLogHouseCenter", "コラルの村の住民",
              "cz + 76", "cx - 92", "cz + 92",
              "主街区コラルの村と南西の湖畔ログハウス",
              "floor == 22 && !data.hasLayout441(floor)",
              "data.markLayout441(floor)"]:
    assert token in ain, token
assert "layout441" in data and "hasLayout441" in data
assert '"layout441"' in data
# no field monsters on 22; village + house are safe
assert "case 22 -> new FloorConfig(L_GENERIC, 24, 0, false)" in ain
assert "Math.hypot(x - cx, z - (cz + 76)) <= 40" in ain
assert "Math.hypot(x - (cx - 92), z - (cz + 92)) <= 24" in ain
# geometry sanity: village/house/lake inside radius-160 island,
# house SW of centre on the lake's north shore
assert math.hypot(0, 76) < 160 and math.hypot(-92, 92) < 160
assert -92 < 0 and 92 > 0  # south-west
lake_e = ((-92 + 88) / 52) ** 2 + ((92 - 122) / 30) ** 2
assert lake_e > 1.0  # house itself is on land
porch_e = ((-92 + 88) / 52) ** 2 + ((101 - 122) / 30) ** 2
assert porch_e < 1.18  # porch reaches the shore

W, H = 1200, 760
img = Image.new("RGB", (W, H), (18, 22, 34))
d = ImageDraw.Draw(img)
bold = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
reg = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
font = ImageFont.truetype(bold, 34)
mid = ImageFont.truetype(bold, 23)
small = ImageFont.truetype(reg, 20)
d.text((48, 30), "fix441 22層 コラルの村＋南西ログハウス",
       font=font, fill=(240, 200, 120))
d.text((48, 78), "主街区は南の転移門まわり・ログハウスは南西の湖の南岸"
       "・森林と水・フィールドモンスターなし",
       font=small, fill=(200, 208, 224))

# island map: centre (430,430), scale 1.85 px/block, radius 160
cx, cy, sc = 430, 435, 1.85
def P(dx, dz):
    return (cx + dx * sc, cy + dz * sc)
d.ellipse((cx - 160 * sc, cy - 160 * sc, cx + 160 * sc,
           cy + 160 * sc), fill=(62, 118, 66), outline=(150, 190, 150),
          width=3)
# NW labyrinth quadrant
d.rectangle((P(-150, -150)[0], P(-150, -150)[1], cx, cy),
            fill=(86, 84, 96))
for i in range(-140, 0, 16):
    d.line((P(i, -145)[0], P(i, -145)[1], P(i, -5)[0], P(i, -5)[1]),
           fill=(60, 58, 70), width=3)
    d.line((P(-145, i)[0], P(-145, i)[1], P(-5, i)[0], P(-5, i)[1]),
           fill=(60, 58, 70), width=3)
# forest dots (outside NW / village / lake)
rng = random.Random(441)
for _ in range(420):
    a = rng.random() * math.pi * 2
    r = 25 + rng.random() * 128
    dx, dz = math.cos(a) * r, math.sin(a) * r
    if dx < 0 and dz < 0:
        continue
    if math.hypot(dx, dz - 76) < 46 or math.hypot(dx + 92, dz - 92) < 24:
        continue
    if ((dx + 88) / 56) ** 2 + ((dz - 122) / 34) ** 2 <= 1.25:
        continue
    x, y = P(dx, dz)
    d.ellipse((x - 5, y - 5, x + 5, y + 5), fill=(34, 92, 44))
# SW lake + SE pond
lx, ly = P(-88, 122)
d.ellipse((lx - 52 * sc, ly - 30 * sc, lx + 52 * sc, ly + 30 * sc),
          fill=(64, 140, 205), outline=(210, 190, 140), width=4)
px, py = P(92, 92)
d.ellipse((px - 20, py - 20, px + 20, py + 20),
          fill=(64, 140, 205), outline=(210, 190, 140), width=3)
# path village -> house (quadratic, bowed north)
pts = []
for i in range(91):
    t = i / 90
    mx, mz = -46, 50
    x = (1 - t) ** 2 * 0 + 2 * (1 - t) * t * mx + t * t * -92
    z = (1 - t) ** 2 * 76 + 2 * (1 - t) * t * mz + t * t * 101
    pts.append(P(x, z))
d.line(pts, fill=(196, 164, 110), width=5)
# village
vx, vy = P(0, 76)
d.ellipse((vx - 42 * sc, vy - 42 * sc, vx + 42 * sc, vy + 42 * sc),
          outline=(250, 220, 130), width=3)
for hx, hz in [(-24, 58), (24, 58), (-28, 82), (28, 82),
               (-18, 100), (18, 100), (0, 46)]:
    x, y = P(hx, hz)
    d.rectangle((x - 11, y - 9, x + 11, y + 9), fill=(122, 84, 50),
                outline=(70, 48, 28), width=2)
    d.polygon([(x - 13, y - 9), (x, y - 19), (x + 13, y - 9)],
              fill=(84, 58, 36))
d.ellipse((vx - 12, vy - 12, vx + 12, vy + 12), fill=(240, 240, 245),
          outline=(40, 40, 60), width=3)
d.text((vx - 52, vy + 52), "コラルの村（主街区・圏内）", font=mid,
       fill=(255, 236, 170))
d.text((vx - 40, vy - 34), "転移門", font=small, fill=(30, 30, 40))
# log house
hx, hy = P(-92, 92)
d.ellipse((hx - 24 * sc, hy - 24 * sc, hx + 24 * sc, hy + 24 * sc),
          outline=(250, 220, 130), width=3)
d.rectangle((hx - 20, hy - 14, hx + 20, hy + 14), fill=(110, 74, 42),
            outline=(60, 40, 22), width=3)
d.polygon([(hx - 24, hy - 14), (hx, hy - 30), (hx + 24, hy - 14)],
          fill=(70, 48, 30))
d.rectangle((hx - 20, hy + 14, hx + 20, hy + 24), fill=(150, 112, 70))
d.text((hx - 66, hy - 62), "ログハウス（南西・圏内）", font=mid,
       fill=(255, 236, 170))
d.text((P(-112, -118)[0], P(-112, -118)[1]), "北西：迷宮区・ボス部屋",
       font=small, fill=(225, 228, 238))
d.text((lx - 30, ly + 18), "南西の湖", font=small, fill=(235, 245, 255))

notes = [
    "・コラルの村：南の固定転移門中心に丸太家7軒",
    "　市場屋台4・井戸・畑・住民6人＋猫（圏内40）",
    "・ログハウス：南西エリア南岸、外周近く。湖に面した",
    "　ポーチ・暖炉・ベッド2・畑（圏内24）",
    "・森林と水：南西の大湖＋南東の池＋森",
    "　トウヒ/オーク/シラカバ（北西迷宮を除く）",
    "・フィールドモンスターは出ない（従来通り）。",
    "　敵対するのは北西の迷宮区とボス部屋だけ",
    "・村→ログハウス：湖の北岸沿いの小道＋街灯",
    "・既存22層は次回訪問時に1回再生成",
    "　進行度は保持、22層のプレイヤー建築は上書き",
]
y = 170
for line in notes:
    d.text((785, y), line, font=small, fill=(225, 228, 238))
    y += 34
out = ROOT / "preview_fix441_coral_village.png"
img.save(out)
print(out)
