#!/usr/bin/env python3
"""fix437プレビュー生成＋配線assert。冪等。
48層リンダース主街区:
- 到着転移門から島中心へ30ブロックの所に主街区(半径27、圏内)
- 水路沿いに水車4基+橋、広場に噴水、家6棟・屋台2・街灯・木・花
- 広場北側にリズベット武具店(2階建て、看板・赤旗)
- 店内にリズベットの金床+リズベットの炉(北壁際、炉は南向き)
- NPCリズベットは店内カウンター裏が固定スポーン(restrictTo 6)
- 既存48層にも1回だけレトロフィット(lindarthフラグ)"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import math

ROOT = Path(__file__).resolve().parent.parent
ain = (ROOT / "src/main/java/com/example/saomod/aincrad"
       / "Aincrad.java").read_text()
data = (ROOT / "src/main/java/com/example/saomod/aincrad"
        / "AincradFloorData.java").read_text()
npc = (ROOT / "src/main/java/com/example/saomod/npc"
       / "SaoNpcPlacement.java").read_text()

# town placement + one-time retrofit
for token in ["lindarthCenter", "ensureLindarth", "buildLindarth",
              "buildLisbethShop", "lisbethShopPos",
              "リンダース", "リズベット武具店",
              "ModBlocks.LISBETH_ANVIL.get()",
              "ModBlocks.LISBETH_FURNACE.get()",
              "Direction.SOUTH",
              "48:リンダース", "水車の街リンダース"]:
    assert token in ain, token
assert ain.count("ensureLindarth(level, floor, data);") >= 3
assert "hasLindarth" in data and "markLindarth" in data
assert '"lindarth"' in data
# four waterwheels along the channel
assert "for (int wx : new int[]{-20, -7, 9, 21})" in ain
assert "buildWaterwheel(level, tx + wx, tz + 14, s);" in ain
# safe zone circle
assert "lindarthCenter(cx, cz)" in ain
# NPC fixed inside the shop
assert "Aincrad.lisbethShopPos()" in npc
assert "npc.restrictTo(home, 6);" in npc
assert npc.count("restrictTo(home, 6)") == 2
# shop interior props
for token in ["Blocks.GRINDSTONE", "Blocks.SMITHING_TABLE",
              "Blocks.BARREL", "Blocks.RED_CARPET",
              "Blocks.RED_BANNER"]:
    assert token in ain, token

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
dr.text((48, 32), "fix437 48層・リンダース主街区＋リズベット武具店",
        font=font, fill=(240, 200, 120))

# left: top-down town diagram (north up)
dr.rounded_rectangle((48, 100, 640, 700), 18, fill=(38, 42, 56))
dr.text((76, 118), "リンダース（48層・圏内）", font=mid,
        fill=(170, 220, 250))
cx, cy, sc = 344, 415, 8.2  # town centre, px per block


def X(dx):
    return cx + dx * sc


def Y(dz):
    return cy + dz * sc


dr.ellipse((X(-27), Y(-27), X(27), Y(27)), fill=(96, 160, 92))
# streets + plaza
dr.rectangle((X(-24), Y(-2), X(24), Y(2)), fill=(150, 148, 145))
dr.rectangle((X(-2), Y(-8), X(2), Y(24)), fill=(150, 148, 145))
dr.ellipse((X(-9), Y(-9), X(9), Y(9)), fill=(165, 162, 158))
# fountain
dr.ellipse((X(-3.4), Y(-3.4), X(3.4), Y(3.4)),
           fill=(110, 180, 235), outline=(240, 240, 240), width=4)
# channel + bridges + waterwheels
dr.rectangle((X(-24), Y(13), X(24), Y(16)), fill=(70, 140, 220))
for bx in (0, -17, 17):
    dr.rectangle((X(bx - 1.6), Y(12), X(bx + 1.6), Y(17)),
                 fill=(170, 130, 85))
for wx in (-20, -7, 9, 21):
    x, y = X(wx), Y(14.5)
    dr.ellipse((x - 26, y - 26, x + 26, y + 26),
               outline=(140, 95, 55), width=9)
    dr.line((x - 24, y, x + 24, y), fill=(140, 95, 55), width=6)
    dr.line((x, y - 24, x, y + 24), fill=(140, 95, 55), width=6)
dr.text((X(-13), Y(18.6)), "水路＋水車4基", font=small,
        fill=(170, 220, 250))
# houses
for hx, hz, hw, hd in [(-17, -11, 4, 3), (17, -11, 4, 3),
                       (-19, 3, 3, 3), (19, 3, 3, 3),
                       (-12, 22, 3, 2), (12, 22, 3, 2)]:
    dr.rectangle((X(hx - hw), Y(hz - hd), X(hx + hw), Y(hz + hd)),
                 fill=(196, 164, 120), outline=(110, 80, 50), width=3)
    dr.line((X(hx - hw), Y(hz), X(hx + hw), Y(hz)),
            fill=(90, 110, 80), width=7)
# stalls
for sx in (-9, 9):
    dr.rectangle((X(sx - 2), Y(5), X(sx + 2), Y(9)),
                 fill=(220, 120, 110), outline=(140, 70, 60), width=3)
# shop (north of plaza)
dr.rectangle((X(-7), Y(-18), X(7), Y(-8)),
             fill=(232, 200, 150), outline=(170, 60, 60), width=5)
dr.line((X(-7), Y(-13), X(7), Y(-13)), fill=(90, 110, 80), width=9)
dr.text((X(-6.4), Y(-17.4)), "リズベット武具店", font=small,
        fill=(90, 40, 40))
dr.ellipse((X(-1.2), Y(-14.2), X(1.2), Y(-11.8)),
           fill=(250, 150, 170), outline=(160, 60, 90), width=3)
dr.text((X(2), Y(-11.6)), "リズベット", font=small,
        fill=(120, 40, 70))
# trees + flowers
for tx_, tz_ in [(-24, -16), (24, -16), (-9, -21), (9, -21),
                 (-24, 21), (24, 21)]:
    dr.ellipse((X(tx_) - 17, Y(tz_) - 17, X(tx_) + 17, Y(tz_) + 17),
               fill=(70, 140, 70))
for i in range(70):
    a = i * 2.39996
    r = 11 + (i * 29) % 15
    x, y = X(math.cos(a) * r), Y(math.sin(a) * r)
    if 11 < math.sin(a) * r < 18:
        continue
    col = [(246, 150, 196), (240, 90, 90), (250, 220, 110),
           (150, 170, 250)][i % 4]
    dr.ellipse((x - 4, y - 4, x + 4, y + 4), fill=col)
dr.text((76, 652), "到着転移門から島中心へ30ブロック・半径27が圏内",
        font=small, fill=(225, 228, 238))

# right: shop interior + rules
dr.rounded_rectangle((680, 100, 1232, 700), 18, fill=(38, 42, 56))
dr.text((712, 118), "リズベット武具店・店内", font=mid,
        fill=(250, 190, 170))
# interior plan
ix, iy, iw, ih = 760, 175, 400, 250
dr.rectangle((ix, iy, ix + iw, iy + ih), fill=(210, 180, 140),
             outline=(120, 90, 60), width=6)
dr.rectangle((ix + iw // 2 - 26, iy + ih - 8, ix + iw // 2 + 26,
              iy + ih + 14), fill=(150, 148, 145))
dr.text((ix + iw // 2 - 24, iy + ih + 18), "入口（広場側）",
        font=small, fill=(225, 228, 238))
# counter
dr.rectangle((ix + 60, iy + 150, ix + iw - 60, iy + 172),
             fill=(130, 95, 60))
dr.text((ix + iw // 2 - 36, iy + 178), "カウンター", font=small,
        fill=(90, 60, 35))
# anvil + furnace on north wall
dr.rectangle((ix + 36, iy + 22, ix + 110, iy + 78),
             fill=(90, 200, 220), outline=(40, 110, 130), width=4)
dr.text((ix + 30, iy + 84), "リズベットの金床", font=small,
        fill=(60, 90, 110))
dr.rectangle((ix + iw - 110, iy + 22, ix + iw - 36, iy + 78),
             fill=(250, 150, 80), outline=(160, 80, 40), width=4)
dr.text((ix + iw - 128, iy + 84), "リズベットの炉", font=small,
        fill=(140, 80, 40))
# Lisbeth behind counter
lx, ly = ix + iw // 2, iy + 112
dr.ellipse((lx - 24, ly - 24, lx + 24, ly + 24),
           fill=(250, 170, 190), outline=(170, 70, 100), width=4)
dr.text((lx - 52, ly - 52), "NPCリズベット（固定）", font=small,
        fill=(150, 60, 90))
lines = [
    "街のそこらかしこに水車（水路沿いに4基）",
    "のどかな主街区: 広場・噴水・家6棟・屋台・花",
    "店内にリズベットの金床とリズベットの炉を配置",
    "NPCリズベットは店内カウンター裏に固定スポーン",
    "　（店の外へは出ない・旧門前から自動で移動）",
    "既存の48層にも次回訪問時に1回だけ建設",
    "　（街の範囲半径27は上書きされる）",
]
y = 500
for line in lines:
    dr.text((712, y), "・" + line if not line.startswith("　")
            else line, font=small, fill=(225, 228, 238))
    y += 30

out = ROOT / "preview_fix437_lindarth.png"
sheet.save(out)
print(out)
