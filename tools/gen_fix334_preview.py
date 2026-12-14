#!/usr/bin/env python3
"""fix334 preview: Aincrad small field buildings + labyrinth
dressing on every floor. Schematic only. Asserts Java wiring.
Idempotent."""
import hashlib
import math
import pathlib
import random
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
AIN = (ROOT / "src/main/java/com/example/saomod/aincrad/Aincrad.java").read_text()
DATA = (ROOT / "src/main/java/com/example/saomod/aincrad/AincradFloorData.java").read_text()

# wiring: new-gen build + one-time retrofit + saved record
assert AIN.count("ensureFloorDecor(level, floor, data)") == 2
assert "buildFloorDecor(level, floor, cx, cz, s)" in AIN
assert "data.markDecor334(floor)" in AIN
assert "hasDecor334" in DATA and "markDecor334" in DATA
assert '"decor334"' in DATA
# field buildings: 8 generic types + canonical spots
for name in ("小屋 hut", "井戸 well", "祠 shrine", "見張り櫓 watch post",
             "休憩所 rest stop", "倉庫 storehouse", "墓地 graveyard",
             "畑小屋 farm shed", "女王蜘蛛の洞窟", "十字の丘",
             "狼ヶ原 totems", "迷いの森 signposts", "アリ谷 ant hill",
             "巨大花", "鍛冶小屋 smithy", "血盟騎士団詰所",
             "光る森 glow trees", "コロシアム ring"):
    assert name in AIN, name
assert "floor == 100 ? 6 : floor <= 20 ? 16 : 11" in AIN
assert "quadrantOf(dx, dz) == dungeonQuadrant(floor)" in AIN
assert "naturalGround(level, s, x, z)" in AIN
assert "plotClear(level, floor, cx, cz, s, x, z, 4" in AIN
assert "themeForQuadrant(floor, quadrantOf(dx, dz))" in AIN
# canonical floor mapping
for floor, typ in ((3, 100), (7, 101), (19, 102), (28, 103),
                   (35, 104), (46, 105), (47, 106), (48, 107),
                   (55, 108), (74, 109), (75, 110)):
    assert f"case {floor} -> {typ}" in AIN, floor
# dungeon dressing: corners only, rooms/entry/exit/boss excluded
assert "buildDungeonDecor" in AIN and "inDungeonRoom(layout, i, j)" in AIN
assert "layout.entryI()" in AIN and "layout.exitI()" in AIN
assert "CHISELED_BOOKSHELF" in AIN and "decorCarpet(theme)" in AIN
assert "isAir()" in AIN.split("buildDungeonDecor")[1]

SS = 2
W, H = 1500, 900
img = Image.new("RGB", (W * SS, H * SS), (0x14, 0x1C, 0x26))
d = ImageDraw.Draw(img, "RGBA")


def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)


def text(xy, s, f, **k):
    d.text((xy[0] * SS, xy[1] * SS), s, font=f, **k)


def rect(box, **k):
    d.rectangle([box[0] * SS, box[1] * SS, box[2] * SS, box[3] * SS], **k)


def ell(box, **k):
    d.ellipse([box[0] * SS, box[1] * SS, box[2] * SS, box[3] * SS], **k)


def line(pts, **k):
    d.line([(p[0] * SS, p[1] * SS) for p in pts], **k)


WHITE = (240, 244, 248)
MUTED = (160, 175, 190)
GOLD = (232, 163, 61)

text((40, 28), "fix334 アインクラッド各層 装飾強化", F(34), fill=WHITE)
text((40, 72), "フィールド小建物（全100層）＋迷宮装飾 ／ 生成済み層にも一度だけ後付け",
     F(19, False), fill=MUTED)

# ---- left: field island schematic ----
cx, cy, R = 330, 430, 300
themes = [(70, 140, 70), (140, 110, 70), (90, 160, 110), (70, 120, 180)]
# PIL pieslice angles: 0 = east, clockwise. NE -90..0, NW 180..270,
# SE 0..90, SW 90..180.
for q, (a0, a1) in enumerate(((-90, 0), (180, 270), (0, 90), (90, 180))):
    d.pieslice([(cx - R) * SS, (cy - R) * SS, (cx + R) * SS, (cy + R) * SS],
               start=a0, end=a1, fill=themes[q] + (110,))
ell((cx - R, cy - R, cx + R, cy + R), outline=(200, 210, 220), width=3 * SS)
line([(cx - R, cy), (cx + R, cy)], fill=(220, 220, 220, 160), width=2 * SS)
line([(cx, cy - R), (cx, cy + R)], fill=(220, 220, 220, 160), width=2 * SS)
# dungeon quadrant hatch (NE, kept inside the disc)
for k in range(6):
    x0 = cx + 30 + k * 42
    y1 = cy - 30 - k * 42
    if math.hypot(x0 - cx, cy - R + 55 - cy) < R - 12:
        line([(x0, cy - R + 55 + k * 10), (cx + R - 55 - k * 10, y1)],
             fill=(40, 40, 50, 110), width=3 * SS)
text((cx + 120, cy - 210), "迷宮区画", F(20), fill=WHITE)
text((cx + 105, cy - 182), "（小建物なし）", F(15, False), fill=MUTED)
# safe gate circle
gx, gy = cx - 170, cy + 150
ell((gx - 55, gy - 55, gx + 55, gy + 55), outline=GOLD, width=3 * SS)
text((gx - 42, gy - 12), "転移門", F(17), fill=GOLD)
text((gx - 42, gy + 12), "圏内", F(15, False), fill=GOLD)

rng = random.Random(334)
types = ["小屋", "井戸", "祠", "櫓", "休憩所", "倉庫", "墓地", "畑小屋"]
placed = []
tries = 0
while len(placed) < 14 and tries < 500:
    tries += 1
    ang = rng.uniform(0, math.tau)
    dist = rng.uniform(70, R - 45)
    px, py = cx + math.cos(ang) * dist, cy + math.sin(ang) * dist
    if px > cx and py < cy:  # dungeon quadrant
        continue
    if math.hypot(px - gx, py - gy) < 85:
        continue
    if any(math.hypot(px - a, py - b) < 78 for a, b in placed):
        continue
    placed.append((px, py))
for i, (px, py) in enumerate(placed):
    # little house glyph
    rect((px - 13, py - 2, px + 13, py + 14), fill=(245, 240, 230))
    d.polygon([(px - 16) * SS, (py - 2) * SS, px * SS, (py - 18) * SS,
               (px + 16) * SS, (py - 2) * SS], fill=(190, 90, 60))
    rect((px - 4, py + 3, px + 4, py + 14), fill=(90, 60, 40))
    text((px - 24, py + 18), types[i % 8], F(15), fill=WHITE)
text((60, 770), "1〜20層 16棟 ／ 21〜99層 11棟 ／ 100層 6棟", F(20), fill=GOLD)
text((60, 802), "旗・絨毯・天幕の色＝区画テーマ ／ 圏内・道路・迷宮は避ける",
     F(16, False), fill=MUTED)

# ---- right top: generic types + canonical spots ----
rx = 720
text((rx, 130), "小建物 8種", F(24), fill=WHITE)
text((rx, 168), "小屋・井戸・祠・見張り櫓・休憩所（焚き火）・倉庫（宝箱）・墓地・畑小屋",
     F(17, False), fill=MUTED)
text((rx, 205), "原作スポット（調べた分）", F(24), fill=WHITE)
spots = ["3層 女王蜘蛛の洞窟入口", "7層 モンスター闘技場", "19層 十字の丘",
         "28層 狼ヶ原トーテム", "35層 迷いの森の道標", "46層 アリ谷のアリ塚",
         "47層 巨大花", "48層 鍛冶小屋", "55層 血盟騎士団詰所",
         "74層 光る森", "75層 コロシアム"]
for i, sname in enumerate(spots):
    col, row = divmod(i, 6)
    text((rx + col * 330, 242 + row * 34), "・" + sname, F(18, False),
         fill=(210, 220, 230))

# ---- right bottom: dungeon cell schematic ----
text((rx, 470), "迷宮装飾（通路セルの隅＋床）", F(24), fill=WHITE)
cell = 62
ox, oy = rx, 520
props = ["旗", "骸骨", "蝋燭", "魂灯", "本棚", "樽", "蜘蛛巣", "魂焚火"]
rng2 = random.Random(7)
for i in range(4):
    for j in range(3):
        x0, y0 = ox + i * (cell + 14), oy + j * (cell + 14)
        rect((x0, y0, x0 + cell, y0 + cell), fill=(52, 56, 66),
             outline=(120, 130, 145), width=2 * SS)
        if (i + j) % 3 == 0:
            rect((x0 + 18, y0 + 18, x0 + cell - 18, y0 + cell - 18),
                 fill=(150, 60, 60, 200))
        p = props[rng2.randrange(len(props))]
        rect((x0 + cell - 24, y0 + 4, x0 + cell - 4, y0 + 24),
             fill=(232, 163, 61, 220))
        text((x0 + 6, y0 + cell - 26), p, F(15), fill=WHITE)
text((rx, 520 + 3 * (cell + 14) + 12),
     "隅だけなので通路は塞がない ／ トラップ・スポーナー部屋／入口／出口／ボス部屋は従来通り",
     F(16, False), fill=MUTED)
text((rx, 520 + 3 * (cell + 14) + 42),
     "後付けは空き地・空気の場所だけ（プレイヤー建築は上書きしない）",
     F(16, False), fill=MUTED)

img = img.resize((W, H), Image.LANCZOS)
out = ROOT / "preview_fix334_aincrad_decor.png"
img.save(out)
print(out, hashlib.md5(out.read_bytes()).hexdigest())
