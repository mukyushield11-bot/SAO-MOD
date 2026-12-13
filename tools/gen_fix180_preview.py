#!/usr/bin/env python3
"""fix180 preview: floor 1 layout/elevation + differentiated floors."""
import math
from PIL import Image, ImageDraw, ImageFont

FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
W, H = 1800, 1260
img = Image.new("RGB", (W, H), (18, 24, 34))
d = ImageDraw.Draw(img, "RGBA")


def font(size):
    return ImageFont.truetype(FONT, size)


d.text((40, 24), "fix180 アインクラッド各層差別化", font=font(40), fill=(235, 242, 250))
d.text((40, 78), "1層 はじまりの街（参考画像再現）＋他層テーマ差別化 ※配置図",
       font=font(24), fill=(160, 190, 215))

# ---- floor 1 top-down ----
cx, cy, R = 360, 470, 330
d.ellipse([cx - R, cy - R, cx + R, cy + R], fill=(86, 150, 74), outline=(210, 220, 225), width=5)
# roads cross + ring
d.rectangle([cx - 12, cy - R + 8, cx + 12, cy + R - 8], fill=(150, 150, 150))
d.rectangle([cx - R + 8, cy - 12, cx + R - 8, cy + 12], fill=(150, 150, 150))
d.ellipse([cx - 165, cy - 165, cx + 165, cy + 165], outline=(150, 150, 150), width=14)
# boss arena north
d.ellipse([cx - 78, cy - R + 2, cx + 78, cy - R + 128], fill=(58, 58, 66), outline=(190, 190, 200), width=4)
d.text((cx, cy - R + 52), "迷宮区\nボス部屋", font=font(22), fill=(235, 235, 240), anchor="mm", align="center")
# Black Iron Palace facade + dome
d.rectangle([cx - 120, cy - 150, cx + 120, cy - 132], fill=(216, 196, 160))
d.ellipse([cx - 58, cy - 204, cx + 58, cy - 122], fill=(52, 60, 72), outline=(200, 205, 215), width=3)
for sx in (-148, 148):
    d.rectangle([cx + sx - 9, cy - 176, cx + sx + 9, cy - 128], fill=(225, 228, 232))
    d.polygon([(cx + sx - 13, cy - 176), (cx + sx + 13, cy - 176), (cx + sx, cy - 214)],
              fill=(52, 60, 72))
# concentric plaza
for r, col in [(112, (196, 198, 200)), (96, (150, 152, 156)), (80, (214, 216, 218)),
               (64, (160, 162, 166)), (48, (226, 228, 230)), (32, (176, 178, 182))]:
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=col)
# colonnade pillars
for i in range(24):
    a = i * math.pi * 2 / 24
    x, y = cx + math.cos(a) * 118, cy + math.sin(a) * 118
    if abs(x - cx) < 18 or abs(y - cy) < 18:
        continue
    d.ellipse([x - 7, y - 7, x + 7, y + 7], fill=(232, 214, 180), outline=(120, 100, 70), width=2)
d.ellipse([cx - 118, cy - 118, cx + 118, cy + 118], outline=(216, 196, 160), width=5)
# clock tower + gate + obelisks
d.rectangle([cx - 16, cy - 72, cx + 16, cy - 40], fill=(240, 240, 242), outline=(90, 90, 100), width=3)
d.ellipse([cx - 11, cy - 68, cx + 11, cy - 46], fill=(255, 255, 255), outline=(40, 40, 50), width=2)
d.rectangle([cx - 34, cy - 24, cx + 34, cy - 14], fill=(44, 48, 58))
d.rectangle([cx - 8, cy - 8, cx + 8, cy + 8], fill=(90, 200, 235), outline=(255, 255, 255), width=2)
for ox, oy in [(-30, -30), (30, -30), (-30, 30), (30, 30)]:
    d.polygon([(cx + ox - 6, cy + oy + 8), (cx + ox + 6, cy + oy + 8), (cx + ox, cy + oy - 12)],
              fill=(238, 238, 240))
# market stalls east
awn = [(220, 60, 60), (60, 110, 220), (240, 200, 60), (70, 180, 90),
       (240, 130, 50), (235, 130, 180), (60, 200, 210)]
for i, (mx, my) in enumerate([(168, -58), (168, 14), (168, 86), (228, -22),
                              (228, 50), (104, 176), (176, 176)]):
    x, y = cx + mx, cy + my
    for stripe in range(5):
        d.rectangle([x - 26 + stripe * 11, y - 16, x - 16 + stripe * 11, y + 16],
                    fill=awn[i] if stripe % 2 == 0 else (245, 245, 245))
    d.rectangle([x - 26, y - 16, x + 26, y + 16], outline=(90, 60, 35), width=3)
# houses south/west
for hx, hy in [(-176, 118), (-176, 206), (-88, 206), (14, 220), (-236, 14),
               (-220, -102), (236, -118), (250, 132)]:
    x, y = cx + hx, cy + hy
    d.rectangle([x - 30, y - 22, x + 30, y + 22], fill=(216, 196, 160), outline=(110, 85, 60), width=3)
    d.polygon([(x - 36, y - 22), (x + 36, y - 22), (x, y - 52)], fill=(178, 92, 62))
# labels
labels = [("黒鉄宮ドーム＋尖塔", cx + 96, cy - 196, 742, 168),
          ("列柱アーチ", cx - 112, cy - 40, 742, 252),
          ("時計塔（鐘・銅ドーム）", cx + 18, cy - 58, 742, 336),
          ("転移門＋生命の碑", cx + 10, cy + 4, 742, 420),
          ("市場（縞の天幕）", cx + 228, cy + 50, 742, 504),
          ("同心円の転移門広場", cx - 60, cy + 74, 742, 588)]
for text, x, y, lx, ly in labels:
    d.line([x, y, lx - 14, ly + 14], fill=(140, 190, 225), width=2)
    d.ellipse([x - 4, y - 4, x + 4, y + 4], fill=(140, 220, 255))
    d.text((lx, ly), text, font=font(26), fill=(230, 238, 246))
d.text((cx, cy + R + 22), "第1層 はじまりの街（上面図）", font=font(28),
       fill=(235, 242, 250), anchor="mm")

# ---- floor 1 elevation (right top) ----
ex, ey, ew = 1120, 150, 640
d.text((ex, ey - 42), "1層 立面イメージ", font=font(28), fill=(235, 242, 250))
base = ey + 330
d.rectangle([ex, base, ex + ew, base + 8], fill=(170, 175, 180))
# dome + spires
d.pieslice([ex + 190, base - 300, ex + 450, base - 40], 180, 360, fill=(52, 60, 72))
d.line([ex + 320, base - 300, ex + 320, base - 336], fill=(220, 230, 240), width=4)
for sx in (70, 570):
    d.rectangle([ex + sx - 14, base - 250, ex + sx + 14, base], fill=(225, 228, 232))
    d.polygon([(ex + sx - 20, base - 250), (ex + sx + 20, base - 250), (ex + sx, base - 316)],
              fill=(52, 60, 72))
# colonnade arches
for i in range(6):
    x = ex + 36 + i * 96
    d.rectangle([x, base - 150, x + 18, base], fill=(216, 196, 160))
    d.arc([x + 9, base - 196, x + 101, base - 104], 180, 360, fill=(216, 196, 160), width=12)
d.rectangle([ex + 20, base - 204, ex + ew - 20, base - 192], fill=(216, 196, 160))
# clock tower centre front
tx = ex + 320
d.rectangle([tx - 24, base - 210, tx + 24, base], fill=(240, 240, 242))
d.ellipse([tx - 20, base - 252, tx + 20, base - 212], fill=(255, 255, 255), outline=(40, 40, 50), width=3)
d.line([tx, base - 232, tx, base - 248], fill=(30, 30, 40), width=4)
d.line([tx, base - 232, tx + 12, base - 224], fill=(30, 30, 40), width=4)
d.rectangle([tx - 10, base - 282, tx + 10, base - 258], fill=(150, 110, 50))
d.pieslice([tx - 38, base - 330, tx + 38, base - 254], 180, 360, fill=(196, 110, 70))
d.line([tx, base - 330, tx, base - 352], fill=(220, 230, 240), width=4)

# ---- differentiated floors grid ----
floors = [
    (2, "ウルバス", "牛・テーブル\nマウンテン", (120, 190, 90), (190, 130, 80)),
    (3, "ズムフト", "森・巨大樹\n蜘蛛の洞窟", (50, 120, 60), (30, 80, 40)),
    (4, "ロービア", "水路の都\nヨフェル城", (90, 170, 90), (60, 140, 220)),
    (5, "カルルイン", "青い遺跡\n地下墓地", (120, 140, 150), (60, 170, 170)),
    (6, "スタキオン", "パズル立方体\n星形の湖", (120, 200, 110), (240, 220, 90)),
    (35, "ミーシェ", "白壁赤屋根\n迷いの森", (130, 200, 100), (210, 70, 60)),
    (47, "フローリア", "花の街\n思い出の丘", (140, 210, 120), (240, 140, 190)),
    (48, "リンダース", "水車の街", (110, 190, 100), (140, 100, 60)),
    (55, "グランザム", "鉄の都・尖塔\n西の雪山", (110, 115, 125), (220, 225, 230)),
    (61, "セルムブルグ", "白亜の城塞都市", (130, 200, 120), (245, 245, 248)),
    (75, "コリニア", "ローマ・\nコロシアム", (120, 195, 105), (240, 238, 230)),
    (100, "紅玉宮", "赤黒の宮殿\nルビー結晶", (45, 45, 55), (220, 40, 50)),
]
gx, gy, cell_w, cell_h = 40, 890, 143, 168
d.text((gx, gy - 44), "他層もテーマ・配色・ランドマーク・魔物が層ごとに違う（未知層も配置/広場形/道/屋根/地形が回転）",
       font=font(25), fill=(230, 238, 246))
for i, (num, name, desc, ground, accent) in enumerate(floors):
    x = gx + i * cell_w
    y = gy
    d.ellipse([x + 8, y, x + cell_w - 8, y + 104], fill=ground, outline=(200, 210, 220), width=2)
    ccx, ccy = x + cell_w // 2, y + 52
    d.ellipse([ccx - 24, ccy - 24, ccx + 24, ccy + 24], fill=(225, 228, 230))
    d.rectangle([ccx - 5, ccy - 5, ccx + 5, ccy + 5], fill=(90, 200, 235))
    # feature blob in a rotating quadrant
    qx = ccx + (34 if i % 2 == 0 else -34)
    qy = ccy + (28 if i % 4 < 2 else -28)
    d.ellipse([qx - 17, qy - 17, qx + 17, qy + 17], fill=accent, outline=(255, 255, 255), width=2)
    d.text((ccx, y + 112), f"{num}層 {name}", font=font(17), fill=(235, 242, 250), anchor="mm")
    d.text((ccx, y + 146), desc, font=font(16), fill=(165, 195, 218), anchor="mm", align="center")

img.save("preview_fix180_aincrad.png")
print("saved preview_fix180_aincrad.png")
