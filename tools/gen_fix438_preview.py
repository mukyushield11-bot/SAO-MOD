#!/usr/bin/env python3
"""fix438プレビュー生成＋配線assert。冪等。
50層アルゲード主街区:
- 50層は全体ダンジョンから外れ、転移門は島南側に固定
- 門を中心に半径48の主街区(圏内): 白壁+赤柱+灰瓦屋根の家/店、
  狭い路地、屋台、荷物、吊りランタン、店の旗・看板、街壁+牌楼門
- エギルの店(門広場南西、カウンター裏にエギル固定)、キリトの家
- 住民8人、既存50層は次回訪問時に1回再生成(layout438)"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import math
import random

ROOT = Path(__file__).resolve().parent.parent
ain = (ROOT / "src/main/java/com/example/saomod/aincrad"
       / "Aincrad.java").read_text()
data = (ROOT / "src/main/java/com/example/saomod/aincrad"
        / "AincradFloorData.java").read_text()
npc = (ROOT / "src/main/java/com/example/saomod/npc"
       / "SaoNpcPlacement.java").read_text()

# floor 50 leaves the whole-dungeon list, gate fixed south
assert "case 27, 37, 53, 58, 65, 73, 84, 93 -> true;" in ain
assert "case 27, 37, 50, 53" not in ain
for token in ["algadeCenter", "ALGADE_R = 48",
              "return algadeCenter(cx, cz);",
              "buildAlgade(level, cx, cz);",
              "buildEgilShop", "buildKiritoHome",
              "buildAlgadeHouse", "buildAlgadeStalls",
              "buildAlgadeYard", "egilShopPos",
              "アルゲード main town is 圏内",
              "アルゲードの住民", "エギルの店", "キリトの家",
              "怪しい店", "hasLayout438", "markLayout438"]:
    assert token in ain or token in data, token
assert "layout438" in data
# regeneration + marker exclusion
assert "(floor == 50\n                                && !data.hasLayout438(floor))" in ain
assert "floor != 50" in ain
# Egil fixed in his shop, like Lisbeth in hers
for token in ["Aincrad.egilShopPos()",
              "SaoNpcEntity.Kind.AGIL"]:
    assert token in npc, token
assert npc.count("restrictTo(home, 6)") >= 2
# town geometry sanity: gate at cz+92, town radius 48 fits the
# radius-160 island; Egil shop plot inside the town, Kirito
# home plot inside, plots clear of the gate plaza
assert math.hypot(48, 92 + 48) < 160
assert math.hypot(-7, 15) < 48 and math.hypot(18, 18) < 48

# ---- preview sheet ----
W, H = 1280, 760
sheet = Image.new("RGB", (W, H), (28, 30, 40))
dr = ImageDraw.Draw(sheet)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 32)
mid = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 22)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
dr.text((48, 32), "fix438 50層・アルゲード主街区",
        font=font, fill=(240, 200, 120))

# left: top-down town diagram
dr.rounded_rectangle((48, 100, 640, 700), 18, fill=(38, 42, 56))
dr.text((76, 118), "アルゲード（半径48・圏内、門が中心）",
        font=mid, fill=(250, 210, 160))
cx, cy, scale = 344, 415, 5.2
def P(dx, dz):
    return (cx + dx * scale, cy + dz * scale)
# ground + wall ring
dr.ellipse((cx - 48 * scale, cy - 48 * scale,
            cx + 48 * scale, cy + 48 * scale),
           fill=(112, 104, 96), outline=(190, 180, 165), width=6)
# main avenue
x0, y0 = P(-3, -48); x1, y1 = P(3, 48)
dr.rectangle((x0, y0, x1, y1), fill=(168, 160, 150))
dr.line((cx - 2.5 * scale, y0, cx - 2.5 * scale, y1),
        fill=(178, 70, 60), width=3)
dr.line((cx + 2.5 * scale, y0, cx + 2.5 * scale, y1),
        fill=(178, 70, 60), width=3)
rng = random.Random(50)
roof_cols = [(74, 78, 88), (52, 92, 92), (120, 84, 62),
             (96, 96, 104)]
for cell_x in range(-42, 43, 12):
    for cell_z in range(-42, 43, 12):
        r = math.hypot(cell_x, cell_z)
        if r > 42 or r < 17 or (cell_x, cell_z) == (18, 18):
            continue
        hx = cell_x + rng.randint(-1, 1)
        hz = cell_z + rng.randint(-1, 1)
        kind = rng.randrange(8)
        x0, y0 = P(hx - 4.5, hz - 4.5)
        x1, y1 = P(hx + 4.5, hz + 4.5)
        if kind == 6:
            col = (196, 90, 80)
        elif kind == 7:
            col = (140, 124, 92)
        else:
            col = roof_cols[rng.randrange(len(roof_cols))]
        dr.rectangle((x0, y0, x1, y1), fill=col,
                     outline=(235, 228, 214), width=2)
        if kind <= 2:  # shop banner
            dr.rectangle((x1 - 5, y0, x1, y0 + 14),
                         fill=(214, 60, 52))
# Egil shop + Kirito home + gate plaza
x0, y0 = P(-13, 8); x1, y1 = P(-1, 22)
dr.rectangle((x0, y0, x1, y1), fill=(64, 70, 84),
             outline=(240, 200, 110), width=3)
dr.text((x0 - 6, y1 + 4), "エギルの店", font=small,
        fill=(240, 200, 110))
x0, y0 = P(13, 13); x1, y1 = P(23, 23)
dr.rectangle((x0, y0, x1, y1), fill=(40, 40, 48),
             outline=(220, 220, 230), width=3)
dr.text((x0 - 10, y1 + 4), "キリトの家", font=small,
        fill=(220, 220, 230))
dr.ellipse((cx - 34, cy - 34, cx + 34, cy + 34),
           fill=(150, 146, 140), outline=(240, 240, 240), width=3)
dr.rectangle((cx - 14, cy - 8, cx + 14, cy + 2),
             fill=(30, 30, 38))
dr.text((cx - 30, cy + 40), "転移門", font=small,
        fill=(240, 240, 240))
# paifang gates
for dx, dz in [(0, -47), (0, 47), (47, 0), (-47, 0)]:
    x, y = P(dx, dz)
    dr.rectangle((x - 16, y - 6, x + 16, y + 6),
                 fill=(178, 60, 52))
dr.text((76, 652), "牌楼門4・街壁・ランタンアーチ・屋台・路地",
        font=small, fill=(225, 228, 238))

# right: rules
dr.rounded_rectangle((672, 100, 1232, 700), 18,
                     fill=(38, 42, 56))
dr.text((700, 118), "中身", font=mid, fill=(250, 210, 160))
lines = [
    "50層は全体ダンジョンから主街区へ",
    "転移門は島南側に固定、街の中心",
    "白壁＋赤柱＋灰瓦屋根（反った軒先）",
    "狭い路地・屋台・荷物・吊りランタン",
    "店の旗と看板：武器屋/防具屋/道具屋/",
    "　宿屋/食堂/酒場/情報屋/雑貨屋/薬屋/",
    "　両替商/怪しい店/鍛冶屋",
    "エギルの店：開放的な店先＋カウンター、",
    "　エギルはカウンター裏に固定",
    "キリトの家、住民8人、街全体が圏内",
    "フィールド/迷宮区/ボスは街の外",
    "既存50層は次回訪問時に1回再生成",
    "　（layout438、進行度は保持）",
]
y = 168
for line in lines:
    dr.text((700, y), "・" + line if not line.startswith("　")
            else line, font=small, fill=(225, 228, 238))
    y += 38

out = ROOT / "preview_fix438_algade.png"
sheet.save(out)
print(out)
