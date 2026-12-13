#!/usr/bin/env python3
"""fix225 preview: dungeon chests / trap rooms / spawner rooms."""
from PIL import Image, ImageDraw, ImageFont
import os
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "preview_fix225_dungeon_rooms.png")

def font(s):
    for p in ("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
              "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"):
        if os.path.exists(p):
            try:
                return ImageFont.truetype(p, s)
            except Exception:
                pass
    return ImageFont.load_default()

img = Image.new("RGB", (1280, 820), (14, 20, 30))
d = ImageDraw.Draw(img)
d.text((30, 18), "ダンジョン部屋：チェスト／トラップ／スポナー (fix225)",
       fill=(255, 255, 255), font=font(32))

# maze plan (left)
d.rectangle([50, 90, 610, 650], fill=(32, 38, 48), outline=(150, 160, 175), width=3)
# corridors
for x in range(50, 611, 70):
    d.line([x, 90, x, 650], fill=(70, 80, 95), width=6)
for y in range(90, 651, 70):
    d.line([50, y, 610, y], fill=(70, 80, 95), width=6)
# trap room 2x2
d.rectangle([190, 230, 330, 370], fill=(70, 30, 34), outline=(255, 120, 110), width=4)
d.rectangle([245, 230, 275, 370], fill=(150, 40, 45))
d.rectangle([190, 285, 330, 315], fill=(150, 40, 45))
d.ellipse([248, 288, 272, 312], fill=(255, 210, 90), outline=(255, 255, 255), width=2)
d.text((205, 240), "トラップ部屋", fill=(255, 200, 190), font=font(24))
d.text((200, 330), "入ると敵が大量湧き", fill=(255, 220, 210), font=font(19))
for (x, y) in [(215, 270), (300, 265), (225, 340), (305, 345), (260, 255)]:
    d.ellipse([x, y, x + 22, y + 22], fill=(90, 160, 90), outline=(20, 40, 20), width=2)
# spawner room 2x2
d.rectangle([400, 440, 540, 580], fill=(30, 48, 44), outline=(120, 230, 200), width=4)
d.rectangle([452, 492, 488, 528], fill=(40, 60, 70), outline=(140, 240, 255), width=3)
d.ellipse([460, 500, 480, 520], fill=(255, 150, 60))
d.text((412, 450), "スポナー部屋", fill=(190, 255, 230), font=font(24))
d.text((408, 545), "スポナーは破壊可能", fill=(210, 245, 235), font=font(19))
# chest
d.rectangle([105, 520, 155, 560], fill=(150, 100, 45), outline=(80, 55, 20), width=3)
d.rectangle([105, 535, 155, 542], fill=(60, 40, 15))
d.text((80, 570), "宝箱（中身入り）", fill=(255, 230, 170), font=font(20))
d.text((60, 105), "迷宮内（2×2セルの大部屋）", fill=(220, 230, 240), font=font(22))
d.text((50, 675), "装飾：柱・旗・ランタン・クモの巣・樽・本棚・骸骨",
       fill=(200, 215, 230), font=font(21))
d.text((50, 715), "既存層は再生成されない（fix223）→ 未訪問の層から反映",
       fill=(255, 190, 170), font=font(21))

# side panel: scale caps
d.rounded_rectangle([650, 90, 1245, 760], 16, fill=(28, 40, 52))
lines = [
    ("規模ごとの上限（各部屋）", 26, (255, 230, 170)),
    ("小規模：各1個", 23, (235, 240, 245)),
    ("　町・大きめの建造物がある層", 20, (190, 205, 220)),
    ("　（1〜6・8・10層など27層）", 20, (190, 205, 220)),
    ("中規模：各2個", 23, (235, 240, 245)),
    ("　4区画のうち2エリアが森など", 20, (190, 205, 220)),
    ("　自然フィールドの層（57層）", 20, (190, 205, 220)),
    ("大規模：各3個", 23, (235, 240, 245)),
    ("　階層全体がダンジョン", 20, (190, 205, 220)),
    ("　（27・65・100層、遺跡/迷路/", 20, (190, 205, 220)),
    ("　廃墟テーマの層、計16層）", 20, (190, 205, 220)),
    ("", 14, (255, 255, 255)),
    ("仕様", 26, (255, 230, 170)),
    ("・トラップ：入室で10体以上湧き、", 20, (235, 240, 245)),
    ("　5分後に再装填", 20, (235, 240, 245)),
    ("・スポナー：階層テーマの敵、", 20, (235, 240, 245)),
    ("　普通に掘って壊せる", 20, (235, 240, 245)),
    ("・宝箱：クレジット・素材・食料・", 20, (235, 240, 245)),
    ("　矢など、深い層ほど豪華", 20, (235, 240, 245)),
]
y = 120
for t, s, c in lines:
    d.text((680, y), t, fill=c, font=font(s))
    y += 36
img.save(OUT)
print(OUT)
