#!/usr/bin/env python3
"""fix426プレビュー生成＋配線assert。冪等。
アインクラッド各階層直径2倍（半径320/160・中心1024間隔）、
迷宮セル8・扉4幅・壁9高、ボス部屋半径22、4区画豪華建築。"""
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
J = ROOT / "src/main/java/com/example/saomod/aincrad"
a = (J / "Aincrad.java").read_text()
d = (J / "AincradFloorData.java").read_text()

for needle in [
    "static final int SPACING = 1024",
    "static final int RADIUS = 160",
    "return floor <= 20 ? 4 : 2",
    "static final int DUNGEON_CELL = 8",
    "static final int ARENA_R = 22",
    "int n = floor <= 20 ? 14 : 11",
    "regenerate426",
    "data.hasLayout426(floor)",
    "data.markLayout426(floor)",
    "Blocks.AMETHYST_BLOCK",
    "buildGrandQuadrants(level, floor, cx, cz, s)",
    "buildGrandArch",
    "buildGrandBuild",
    "mobFits(level, mob)",
    "level.noCollision(mob)",
    "BOSS_ROOM_RADIUS = ARENA_R - 1.0",
    "g.signX() * 32",  # ascension gate outside wider arena
]:
    assert needle in a, needle
for needle in ["layout426", "hasLayout426", "markLayout426",
               "clearRetrofitsForLayout426", '"layout426"']:
    assert needle in d, needle
# old geometry gone
for gone in ["SPACING = 512", "int arenaR = 13", "n * 5",
             "local >= 1 && local <= 3", "local >= 2 && local <= 3"]:
    assert gone not in a, gone
# geometry sanity: islands fit the 1024 grid, arena+maze on island
for floor, radius, arena_off, n, shift in [
        (1, 320, 168, 14, 36), (20, 320, 168, 14, 36),
        (21, 160, 84, 11, 28), (100, 160, 84, 11, 28)]:
    assert radius * 2 < 1024
    assert math.hypot(arena_off, arena_off) + 22 < radius
    maze_half = n * 8 // 2
    assert arena_off - shift - maze_half >= 0, floor
    assert arena_off - shift + maze_half < radius, floor

W, H = 1280, 900
sheet = Image.new("RGB", (W, H), (28, 30, 40))
dr = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    mid = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 21)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/opentype/noto/NotoSansCJK-Regular.ttc", 18)
except OSError:
    try:
        small = ImageFont.truetype(
            "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 18)
    except OSError:
        small = ImageFont.load_default()
    mid = font = small

dr.text((36, 24), "fix426 アインクラッド2倍・迷宮/ボス部屋拡大・4区画豪華化",
        font=font, fill=(255, 220, 130))
dr.text((36, 66), "1〜20層 半径160→320／21〜100層 半径80→160（中心間隔1024）",
        font=small, fill=(200, 208, 225))

# top-down quadrant map (schematic)
cx, cy, R = 330, 470, 300
dr.ellipse([cx - R, cy - R, cx + R, cy + R], fill=(52, 84, 58),
           outline=(220, 220, 200), width=3)
dr.ellipse([cx - R // 2, cy - R // 2, cx + R // 2, cy + R // 2],
           outline=(150, 150, 150), width=2)
dr.text((cx - 52, cy - R // 2 - 26), "旧半径", font=small,
        fill=(180, 180, 180))
dr.line([cx - R, cy, cx + R, cy], fill=(230, 225, 200), width=5)
dr.line([cx, cy - R, cx, cy + R], fill=(230, 225, 200), width=5)
for sx, sz, col, label in [(-1, -1, (90, 140, 220), "区画"),
                           (1, -1, (200, 90, 90), "迷宮+ボス"),
                           (-1, 1, (90, 200, 140), "区画"),
                           (1, 1, (220, 180, 80), "区画")]:
    dr.line([cx, cy, cx + sx * R * 0.7, cy + sz * R * 0.7],
            fill=(240, 235, 210), width=4)
    if label != "迷宮+ボス":
        dr.text((cx + sx * 150 - 30, cy + sz * 95), label, font=mid,
                fill=col)
    # grand builds dots
    for ox, oz in [(180, 95), (95, 180), (150, 150)]:
        x, y = cx + sx * ox, cy + sz * oz
        dr.ellipse([x - 9, y - 9, x + 9, y + 9], fill=col,
                   outline=(255, 255, 255))
# boss room + maze schematic in NE quadrant
dr.text((cx + 100, cy - 262), "迷宮", font=mid, fill=(255, 150, 150))
dr.rectangle([cx + 95, cy - 235, cx + 265, cy - 65],
             outline=(255, 120, 120), width=3)
dr.ellipse([cx + 185, cy - 155, cx + 265, cy - 75],
           fill=(120, 40, 50), outline=(255, 180, 180), width=3)
dr.text((cx + 202, cy - 132), "ボス部屋\n半径22", font=small,
        fill=(255, 220, 220))
dr.text((cx - 70, cy - 12), "転移門/街", font=small,
        fill=(255, 255, 255))

lines = [
    "・既存階層は次回訪問時に新中心で1回再生成",
    "　（進行度は保持、旧島は旧座標に残る）",
    "・迷宮セル 5→8（部屋7×7・扉4幅・壁9高・屋根10）",
    "・トラップ/スポナー部屋 9×9→15×15",
    "・ボス部屋 半径13→22、ホール高10→14（1層15）",
    "　玉座・柱・絨毯・封鎖・昇層階段も拡大追随",
    "・MOBスポーンは実ヒットボックスで衝突判定",
    "　（壁に埋まって窒息しない）",
    "・4区画すべてに大門アーチ＋東屋/噴水/記念塔",
    "　＋テーマ色の街灯・旗並木（空き地判定付き）",
    "・小建築36/24・遺跡88/48・小物120/84に増量",
    "・ZIP不要、プロトコル変更なし",
    "",
    "注意: 生成は1階層ずつ重くなる（半径320は",
    "約40×40チャンク）。初回転移時に固まる場合あり",
]
y = 150
for line in lines:
    dr.text((700, y), line, font=mid if line.startswith("・") else small,
            fill=(235, 238, 245) if line.startswith("・")
            else (200, 208, 225))
    y += 34
out = ROOT / "preview_fix426_aincrad_double.png"
sheet.save(out)
print(out)
