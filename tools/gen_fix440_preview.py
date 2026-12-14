#!/usr/bin/env python3
"""fix440プレビュー生成＋配線assert。冪等。
35層ミーシェ主街区＋迷いの森＋巨大モミのニコラス固定スポーン:
- 南にミーシェ(白壁赤屋根・農村・主街区・圏内・南固定転移門)
- 北東に迷いの森(36ブロック碁盤目4x3エリア・生垣・開口アーチ)
- 1エリアに1分いると東西南北の連結がランダムに変わる
  (最低2方向は開く、開口に立つプレイヤーへは閉じない)
- 東中央エリアの巨大な捻れた枯れモミに背教者ニコラス固定
  スポーン(フィールド守護・階層タグなし・討伐後20分で再出現)"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import math
import random

ROOT = Path(__file__).resolve().parent.parent
ain = (ROOT / "src/main/java/com/example/saomod/aincrad"
       / "Aincrad.java").read_text()
data = (ROOT / "src/main/java/com/example/saomod/aincrad"
        / "AincradFloorData.java").read_text()

# named floor + fixed south gate + safe town + no settlements
for token in ["return new int[]{cx, cz + 124}",
              "floor != 35 && !wholeDungeonFloor(floor)",
              "35 ミーシェ main town (south rectangle) is",
              "case 35 -> new FloorConfig(L_GENERIC, 40, 3, true)",
              "boolean mishe = floor == 35",
              "buildMisheFloor35(level, cx, cz, s)",
              "case 35 -> { } // fix440",
              "ミーシェの住民", "ミーシェ west pasture"]:
    assert token in ain, token
# town build: white walls / red roofs / pastoral
for token in ["s.wall = Blocks.WHITE_CONCRETE",
              "s.roof = Blocks.RED_TERRACOTTA",
              "buildCrops(level, cx - 52, cz + 58, s)",
              "buildPasture(level, cx + 52, cz + 108, s)",
              "Blocks.WHITE_WOOL"]:
    assert token in ain, token
# wandering forest grid + hedges + openings
for token in ["FOREST_X0 = -6", "FOREST_Z0 = -138",
              "FOREST_CELL = 36", "FOREST_COLS = 4",
              "FOREST_ROWS = 3", "wanderingForestCell",
              "setForestOpening", "checkWanderingForest(player)",
              "now - stay[2] < 1200L",
              "迷いの森の連結が変わった",
              "Never close an opening onto a player in it",
              "at least two"]:
    assert token in ain, token
# giant fir + nicholas fixed spawn, no floor tag, 20min respawn
for token in ["FIR_DX = 84", "FIR_DZ = -84",
              "TAG_NICHOLAS_FIR", "ensureNicholasFir(tickLevel",
              "ModEntities.NICHOLAS_RENEGADE.get()",
              "NICHOLAS_FIR_TIMER_TICKS = 24000L",
              "nicholas.setPersistenceRequired()"]:
    assert token in ain, token
assert "putInt(TAG_FLOOR" not in ain.split(
    "private static void ensureNicholasFir")[1].split(
    "(fix440)")[0]
# layout440 regeneration + respawn persistence
for token in ["layout440", "hasLayout440", "markLayout440",
              "nicholas_fir_respawn_at", "nicholasFirRespawnAt"]:
    assert token in data, token
assert "hasLayout440(floor)" in ain
# geometry sanity: forest NE, maze NW, town S, fir in a cell
assert -6 + 4 * 36 == 138 and -138 + 3 * 36 == -30
assert (-6 <= 84 < 138) and (-138 <= -84 < -30)
assert (84 - -6) // 36 == 2 and (-84 - -138) // 36 == 1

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
dr.text((48, 32), "fix440 35層・ミーシェ＋迷いの森＋巨大モミのニコラス",
        font=font, fill=(240, 200, 120))

# left: top-down floor diagram (north up)
dr.rounded_rectangle((48, 100, 640, 712), 18, fill=(38, 42, 56))
dr.text((76, 118), "35層 全体図（北が上）", font=mid,
        fill=(190, 230, 190))
cx, cy, R = 344, 428, 252
scale = R / 160.0
def px(dx, dz):
    return (cx + dx * scale, cy + dz * scale)
dr.ellipse((cx - R, cy - R, cx + R, cy + R), fill=(74, 110, 62),
           outline=(150, 170, 140), width=3)
# labyrinth NW
x0, y0 = px(-100, -100); x1, y1 = px(-12, -12)
dr.rectangle((x0, y0, x1, y1), fill=(70, 66, 84),
             outline=(170, 160, 200), width=2)
ax, ay = px(-84, -84)
dr.ellipse((ax - 30, ay - 30, ax + 30, ay + 30),
           outline=(220, 90, 90), width=3)
dr.text((x0 + 8, y1 - 26), "迷宮区・ボス部屋", font=small,
        fill=(220, 214, 240))
# wandering forest grid NE
fx0, fy0 = px(-6, -138); fx1, fy1 = px(138, -30)
dr.rectangle((fx0, fy0, fx1, fy1), fill=(34, 78, 44))
rng = random.Random(35)
for col in range(4):
    for row in range(3):
        gx0, gy0 = px(-6 + col * 36, -138 + row * 36)
        gx1, gy1 = px(-6 + (col + 1) * 36, -138 + (row + 1) * 36)
        for _ in range(26):
            tx = rng.uniform(gx0 + 5, gx1 - 5)
            ty = rng.uniform(gy0 + 5, gy1 - 5)
            dr.ellipse((tx - 4, ty - 4, tx + 4, ty + 4),
                       fill=(52, 120, 66))
        dr.rectangle((gx0, gy0, gx1, gy1),
                     outline=(140, 220, 150), width=2)
# openings (initial): internal + south cols1-2 + west row1
def opening(dx, dz, horiz):
    ox, oy = px(dx, dz)
    if horiz:
        dr.line((ox - 9, oy, ox + 9, oy), fill=(250, 230, 160),
                width=5)
    else:
        dr.line((ox, oy - 9, ox, oy + 9), fill=(250, 230, 160),
                width=5)
for col in range(4):
    for row in range(3):
        if col < 3:
            opening(-6 + (col + 1) * 36, -138 + row * 36 + 18,
                    False)
        if row < 2:
            opening(-6 + col * 36 + 18, -138 + (row + 1) * 36,
                    True)
opening(48, -30, True); opening(84, -30, True)
opening(-6, -84, False)
# giant fir
tx, ty = px(84, -84)
dr.ellipse((tx - 20, ty - 20, tx + 20, ty + 20),
           fill=(96, 84, 60), outline=(250, 210, 120), width=2)
dr.polygon([(tx, ty - 26), (tx - 13, ty + 8), (tx + 13, ty + 8)],
           fill=(30, 70, 44), outline=(250, 230, 160))
dr.text((tx - 52, ty + 24), "巨大モミ＋ニコラス", font=small,
        fill=(250, 226, 170))
dr.text((fx0 + 6, fy0 + 4), "迷いの森（碁盤目4×3）", font=small,
        fill=(210, 245, 215))
# town south
tx0, ty0 = px(-88, 40); tx1, ty1 = px(88, 136)
dr.rectangle((tx0, ty0, tx1, ty1), fill=(112, 128, 84),
             outline=(250, 240, 200), width=2)
for hx, hz in [(-14, 54), (14, 54), (-28, 66), (28, 66),
               (-14, 72), (14, 72), (-48, 88), (48, 88),
               (-14, 94), (14, 94), (-28, 104), (28, 104),
               (-64, 66), (64, 66), (-64, 116), (64, 116),
               (-36, 122), (36, 122), (22, 50)]:
    hx0, hy0 = px(hx - 5, hz - 4); hx1, hy1 = px(hx + 5, hz + 4)
    dr.rectangle((hx0, hy0, hx1, hy1), fill=(245, 242, 235),
                 outline=(190, 60, 50), width=2)
    dr.line((hx0, hy0, hx1, hy0), fill=(190, 60, 50), width=4)
for fx_, fz_ in [(-52, 58), (52, 58)]:
    gx0, gy0 = px(fx_ - 9, fz_ - 9); gx1, gy1 = px(fx_ + 9, fz_ + 9)
    dr.rectangle((gx0, gy0, gx1, gy1), fill=(196, 170, 84))
for fx_, fz_ in [(-52, 108), (52, 108)]:
    gx0, gy0 = px(fx_ - 9, fz_ - 9); gx1, gy1 = px(fx_ + 9, fz_ + 9)
    dr.rectangle((gx0, gy0, gx1, gy1), fill=(140, 180, 96),
                 outline=(120, 90, 60), width=2)
sx0, sy0 = px(-3, 36); sx1, sy1 = px(3, 136)
dr.rectangle((sx0, sy0, sx1, sy1), fill=(170, 140, 100))
gx, gy = px(0, 124)
dr.ellipse((gx - 8, gy - 8, gx + 8, gy + 8), fill=(120, 220, 255),
           outline=(255, 255, 255), width=2)
dr.text((tx0 + 8, ty1 - 26), "ミーシェ主街区（圏内）・転移門",
        font=small, fill=(255, 248, 220))
# paths town->forest / labyrinth
for pts in [[(48, 44), (48, -30)], [(0, 44), (48, 44)],
            [(-12, 44), (-12, -6)]]:
    dr.line([px(*p) for p in pts], fill=(210, 180, 130), width=3)

# right: notes
dr.rounded_rectangle((672, 100, 1232, 712), 18, fill=(38, 42, 56))
lines = [
    ("ミーシェ（南・主街区）", (250, 220, 180)),
    ("・白壁＋赤屋根の家18棟＋町役場＋風車", None),
    ("・畑2・牧場2・井戸・市場屋台・街灯", None),
    ("・南端に転移門、街全体が圏内", None),
    ("・住民6人＋牧場の牛", None),
    ("", None),
    ("迷いの森（北東）", (190, 240, 200)),
    ("・36ブロック碁盤目エリア 4×3＝12区画", None),
    ("・区画はトウヒの生垣（7高）＋アーチ開口", None),
    ("・1区画に1分いると連結がランダムに", None),
    ("　変わる（最低2方向は開く）", None),
    ("・開口に立つ人へは閉じない", None),
    ("・南2か所＋西1か所が入口", None),
    ("", None),
    ("巨大なモミの木（東中央区画）", (250, 226, 170)),
    ("・捻れた枯れモミ（26高）＋空き地", None),
    ("・背教者ニコラス固定スポーン", None),
    ("　討伐後20分で再出現", None),
    ("・階層タグなし＝攻略判定に影響なし", None),
    ("　（ボス部屋のニコラスは従来通り）", None),
    ("", None),
    ("既存35層は次回訪問で1回再生成", (200, 210, 240)),
    ("ZIP不要・プロトコル変更なし", (200, 210, 240)),
]
y = 124
for text, color in lines:
    if text:
        dr.text((700, y), text,
                font=mid if color else small,
                fill=color or (228, 232, 240))
    y += 30 if color else 26

out = ROOT / "preview_fix440_mishe_forest.png"
sheet.save(out)
print(out)
