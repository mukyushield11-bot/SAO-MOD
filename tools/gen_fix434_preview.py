#!/usr/bin/env python3
"""fix434プレビュー生成＋配線assert。冪等。
アインクラッド広いフィールド階層:
- 12階層(ジャングル24/41/60/79/98、雪山32/52/71/88、
  サバンナ46、砂漠64、火山原82)は迷宮区なし、島全体が
  起伏地形(雪山/ジャングル+川/砂丘+オアシス/溶岩池)
- ボスは屋外アリーナ(低い崩れた環状壁・屋根/ホール/迷宮なし、
  入室で戦闘開始・昇層階段は従来通り)
- 転移門/集落/アリーナは平坦な圏内、門→アリーナに獣道
- フィールドMOBは地形の高さに湧く(埋没なし)・上限18
- 既存の広い階層は次回訪問時に1回再生成(layout434)"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import math
import random

ROOT = Path(__file__).resolve().parent.parent
ain = (ROOT / "src/main/java/com/example/saomod/aincrad"
       / "Aincrad.java").read_text()
data = (ROOT / "src/main/java/com/example/saomod/aincrad"
        / "AincradFloorData.java").read_text()
gate = (ROOT / "src/main/java/com/example/saomod/block"
        / "AincradGateBlock.java").read_text()

WIDE = [24, 32, 41, 46, 52, 60, 64, 71, 79, 82, 88, 98]
WHOLE = [27, 37, 50, 53, 58, 65, 73, 84, 93]
CANON = [1, 10, 35, 55, 74, 75, 85, 90, 95, 100]
assert not set(WIDE) & set(WHOLE)
assert not set(WIDE) & set(CANON)
assert 22 not in WIDE and all(f > 20 for f in WIDE)
assert ("case 24, 32, 41, 46, 52, 60, 64, 71, 79, 82, 88, 98"
        in ain)
# biomes: jungle x5, snow x4, savanna/desert/volcano x1
assert "case 32, 52, 71, 88 -> W_SNOW;" in ain
for label in ["広いジャングル", "広い雪山", "広いサバンナ草原",
              "広い砂漠とオアシス", "広い火山原"]:
    assert label in ain
# terrain builder + clearings + trail + trees
for token in ["buildWideField", "wideHeight", "wideClearings",
              "wideRiverZ", "buildWideTree", "segmentDistance",
              "Blocks.JUNGLE_LOG", "Blocks.SPRUCE_LOG",
              "Blocks.CACTUS", "Blocks.LAVA", "Blocks.WATER"]:
    assert token in ain, token
# no maze / hall / roads / districts / decor on wide floors
assert "if (!whole && !wide) {" in ain
assert ain.count("!whole && !wide") >= 3
assert "floor >= 2 && !wideFieldFloor(floor)" in ain
assert "buildDungeonMaze(level, floor, g, s, arenaWall);" in ain
assert "open-air ring" in ain and "int wallTop" in ain
# spawns on terrain, denser, no dungeon/trap spawns
assert "groundY(level, x, z)" in ain
assert "wideFieldFloor(floor) ? 18 : 12" in ain
assert "no trap rooms in the open field" in ain
assert "no maze to haunt" in ain
# one-time regeneration + gate message
assert "hasLayout434" in ain and "markLayout434" in ain
assert "layout434" in data
assert "屋外のボス場" in gate
# boss progression untouched markers
assert "checkBossRoomEntry" in ain and "buildAscensionStair" in ain

# height sanity: replicate wideHeight (no clearings) --
# snow peaks higher than jungle, both bounded, rim flat.
def height(floor, dx, dz, biome):
    if biome == 0 and abs(dz - math.sin(dx * 0.025
                                        + floor * 1.7) * 36) < 4.5:
        return 0
    phase = floor * 0.913
    n = (0.55 * math.sin(dx * 0.045 + phase)
         + 0.35 * math.sin(dz * 0.06 - phase * 1.3)
         + 0.30 * math.sin((dx + dz) * 0.028 + phase * 2.1)
         + 0.20 * math.sin((dx - dz) * 0.09 - phase))
    t = max(0.0, min(1.0, (n + 1.4) / 2.8))
    h = {1: t ** 1.7 * 17, 4: t ** 1.5 * 12,
         2: t * 5}.get(biome, t * 7)
    r = math.hypot(dx, dz)
    if r > 140:
        h *= max(0.0, (160 - r) / 20)
    return round(h)

snow = [height(32, x, z, 1) for x in range(-150, 151, 5)
        for z in range(-150, 151, 5) if x * x + z * z < 150 ** 2]
jungle = [height(24, x, z, 0) for x in range(-150, 151, 5)
          for z in range(-150, 151, 5) if x * x + z * z < 150 ** 2]
assert max(snow) >= 10 and max(snow) <= 17, max(snow)
assert max(jungle) >= 4 and max(jungle) <= 7, max(jungle)
assert sum(1 for h in jungle if h == 0) > 50  # river + flats

W, H = 1280, 800
sheet = Image.new("RGB", (W, H), (28, 30, 40))
dr = ImageDraw.Draw(sheet)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 34)
mid = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 22)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
dr.text((48, 32), "fix434 広いフィールドで戦う階層（迷宮区なし）",
        font=font, fill=(240, 200, 120))


def island(cx, cy, r, base, peak, seed, trees, river=False):
    rng = random.Random(seed)
    for x in range(cx - r, cx + r, 6):
        for y in range(cy - r, cy + r, 6):
            dx, dz = (x - cx) / r * 150, (y - cy) / r * 150
            if dx * dx + dz * dz > 150 ** 2:
                continue
            h = height(seed, dx, dz, 1 if peak else 0) / 17
            col = tuple(int(base[i] + (peak[i] - base[i]) * h)
                        for i in range(3)) if peak else base
            if river and abs(dz - math.sin(dx * 0.025
                                           + seed * 1.7) * 36) < 7:
                col = (70, 140, 210)
            dr.rectangle([x, y, x + 6, y + 6], fill=col)
    dr.ellipse([cx - r, cy - r, cx + r, cy + r],
               outline=(220, 220, 220), width=3)
    for _ in range(trees):
        a, d = rng.random() * 6.28, rng.random() * (r - 18)
        x, y = cx + math.cos(a) * d, cy + math.sin(a) * d
        dr.polygon([(x, y - 13), (x - 7, y + 5), (x + 7, y + 5)],
                   fill=(34, 92, 44) if river else (52, 96, 70))
    # gate (safe) + open arena + trail
    gx, gy, ax, ay = cx - r + 62, cy + r - 72, cx + r - 78, cy - r + 78
    dr.line([gx, gy, ax, ay], fill=(196, 170, 120), width=4)
    dr.ellipse([gx - 17, gy - 17, gx + 17, gy + 17],
               fill=(120, 200, 230), outline=(255, 255, 255), width=2)
    dr.text((gx - 24, gy - 10), "転移門", font=small,
            fill=(20, 40, 60))
    dr.ellipse([ax - 30, ay - 30, ax + 30, ay + 30],
               outline=(255, 220, 160), width=5)
    dr.text((ax - 32, ay - 10), "屋外ボス場", font=small,
            fill=(255, 240, 200))


island(250, 330, 175, (120, 150, 170), (245, 248, 255), 32, 46)
dr.text((90, 522), "雪山: 32・52・71・88層（高さ最大17）",
        font=small, fill=(230, 232, 240))
island(680, 330, 175, (52, 128, 58), (110, 190, 90), 24, 70,
       river=True)
dr.text((500, 522), "ジャングル: 24・41・60・79・98層（川あり）",
        font=small, fill=(230, 232, 240))
lines = [
    "他にサバンナ46層・砂漠とオアシス64層・火山原82層＝計12階層",
    "迷宮区なし: 島全体が起伏地形、転移門→屋外ボス場へ獣道",
    "転移門・集落は平坦な圏内、ボス場入室で戦闘開始・昇層階段は従来通り",
    "フィールドMOBは地形の高さに湧く（上限18）、既存の12階層は次回訪問で1回再生成",
]
y = 580
for line in lines:
    dr.text((48, y), line, font=small, fill=(230, 232, 240))
    y += 36
out = ROOT / "preview_fix434_wide_field.png"
sheet.save(out)
print(out)
