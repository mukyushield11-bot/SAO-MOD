#!/usr/bin/env python3
"""fix432プレビュー生成＋配線assert。冪等。
アインクラッド統一テーマ＋全体ダンジョン階層:
- 区画テーマ廃止、1階層=バンドテーマ1つ、十字の区画壁撤去
- 9階層(27/37/50/53/58/65/73/84/93)は迷宮区の区切りなし、
  階層全体が迷宮(38x38セル、島円盤でクリップ+外周壁、
  入口=転移門プラザ、門周り20ブロックだけ圏内)
- 既存階層は次回訪問時に1回再生成(layout432)"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ain = (ROOT / "src/main/java/com/example/saomod/aincrad"
       / "Aincrad.java").read_text()
data = (ROOT / "src/main/java/com/example/saomod/aincrad"
        / "AincradFloorData.java").read_text()

# unified theme, no cross walls
assert "int theme = bandFor(floor);" in ain
assert "return new int[]{theme, theme, theme, theme};" in ain
assert "buildQuadrantWalls" not in ain
assert "wallSegment" not in ain
assert "北東" not in ain and "区画・" not in ain
# whole-dungeon floors: exactly the nine
assert "case 27, 37, 50, 53, 58, 65, 73, 84, 93 -> true;" in ain
assert ain.count("wholeDungeonFloor(floor)") >= 12
# geometry: 38x38 centred maze, rim blocked + rim wall + clip
assert "int n = 38;" in ain
assert "radiusFor(floor) - 14" in ain
assert "radiusFor(floor) - 2.5" in ain
assert "peripheralGateCenter(floor, centreX, centreZ)" in ain
# no field builds / settlements / ambient on whole floors
assert "boolean whole = wholeDungeonFloor(floor);" in ain
assert "if (!whole) {" in ain
assert "floor >= 2 && !wholeDungeonFloor(floor)" in ain
# gate safe pocket inside maze counts; spawns avoid it
assert "gate safe pocket" in ain
assert "never inside the gate safe pocket" in ain
# trap/spawner cap + anywhere trap/dungeon spawn on whole
assert "if (wholeDungeonFloor(floor)) {\n            return 6;" in ain
assert ain.count("!wholeDungeonFloor(floor)\n                && quadrantOf") == 2
# one-time regeneration
assert "hasLayout432" in ain and "markLayout432" in ain
assert "layout432" in data and "CHISELED_DEEPSLATE" in ain
# boss progression untouched markers
assert "checkBossRoomEntry" in ain and "sealBossRoom" in ain

W, H = 1280, 760
sheet = Image.new("RGB", (W, H), (28, 30, 40))
dr = ImageDraw.Draw(sheet)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 34)
mid = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 22)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
dr.text((48, 36), "fix432 統一テーマ＋階層全体が迷宮の階層",
        font=font, fill=(240, 200, 120))

# left map: normal floor, one theme, no cross walls
cx, cy, r = 250, 330, 170
dr.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(86, 140, 78),
           outline=(220, 220, 220), width=3)
dr.ellipse([cx - 42, cy - 42, cx + 42, cy + 42], fill=(210, 190, 150))
dr.rectangle([cx + 62, cy - 150, cx + 150, cy - 62],
             fill=(105, 105, 115), outline=(230, 230, 230), width=2)
dr.text((cx + 78, cy - 112), "迷宮区", font=mid, fill=(255, 255, 255))
dr.text((cx - 30, cy - 12), "町", font=mid, fill=(60, 50, 30))
dr.text((cx - 150, cy + r + 14), "通常階層: 1階層=1テーマ、区画壁なし",
        font=small, fill=(230, 232, 240))
dr.text((cx - 150, cy + r + 44), "町・集落・転移門だけ別扱い（圏内）",
        font=small, fill=(190, 195, 210))

# right map: whole-dungeon floor
cx2 = 700
dr.ellipse([cx2 - r, cy - r, cx2 + r, cy + r], fill=(70, 70, 82),
           outline=(220, 220, 220), width=3)
import random
rng = random.Random(432)
for i in range(-r, r, 24):
    for j in range(-r, r, 24):
        if i * i + j * j > (r - 18) ** 2:
            continue
        if rng.random() < 0.55:
            dr.line([cx2 + i, cy + j, cx2 + i + 24, cy + j],
                    fill=(170, 170, 185), width=5)
        if rng.random() < 0.55:
            dr.line([cx2 + i, cy + j, cx2 + i, cy + j + 24],
                    fill=(170, 170, 185), width=5)
dr.ellipse([cx2 + 62, cy - 150, cx2 + 150, cy - 62],
           fill=(140, 60, 60), outline=(255, 220, 220), width=2)
dr.text((cx2 + 76, cy - 112), "ボス部屋", font=small,
        fill=(255, 255, 255))
dr.ellipse([cx2 - 130, cy + 62, cx2 - 70, cy + 122],
           fill=(120, 200, 230), outline=(255, 255, 255), width=2)
dr.text((cx2 - 122, cy + 82), "転移門", font=small, fill=(20, 40, 60))
dr.text((cx2 - 170, cy + r + 14),
        "全体迷宮: 27・37・50・53・58・65・73・84・93層",
        font=small, fill=(230, 232, 240))
dr.text((cx2 - 170, cy + r + 44),
        "フィールド/集落なし、門周り20だけ圏内",
        font=small, fill=(190, 195, 210))

lines = [
    "既存階層は次回訪問時に1回だけ再生成（進行度は保持）",
    "ボス部屋入室で戦闘開始・封鎖・昇層階段は従来通り",
]
y = 640
for line in lines:
    dr.text((48, y), line, font=small, fill=(230, 232, 240))
    y += 34
out = ROOT / "preview_fix432_unified_whole_dungeon.png"
sheet.save(out)
print(out)
