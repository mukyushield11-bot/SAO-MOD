#!/usr/bin/env python3
"""fix385プレビュー生成＋配線assert。冪等。
二丁拳銃はADS不可能。"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
GUN = (ROOT / "src/main/java/com/example/saomod/item/GunItem.java").read_text()
CLIENT = (ROOT / "src/main/java/com/example/saomod/client/ClientSetup.java").read_text()
POSE = (ROOT / "src/main/java/com/example/saomod/client/GunAdsPose.java").read_text()

# 配線assert: use()でADS開始を止める（両手とも）
assert "fix385: 二丁拳銃はADS不可能" in GUN
assert "if (isDualPistols(player)) {\n            return InteractionResultHolder.fail(stack);" in GUN
# ADS中に二丁化したら即解除
assert "player.stopUsingItem();" in GUN
# 二丁射撃にADS恩恵なし
assert "boolean ads = false;\n        int aimTicks = 0;" in GUN
# クライアント: ズーム/スコープ/中心ドット/構えなし
assert "!GunItem.isDualPistols(mc.player)" in CLIENT
# 三人称ADSポーズなし（リロードポーズは維持）
assert "GunItem.isDualPistols(player)" in POSE
assert "isReloadingLocal()" in POSE
# ツールチップ明記
assert "ADS不可" in GUN
# 単体ピストル・光剣+ピストルのADS経路は不変
assert "player.startUsingItem(hand);" in GUN
assert "isLightbladePistol" in GUN

W, H = 980, 620
sheet = Image.new("RGB", (W, H), (30, 32, 40))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    mid = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 24)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 21)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((30, 24), "fix385  二丁拳銃はADS不可能", font=font, fill=(255, 255, 255))


def pistol(x, y, flip=False):
    s = -1 if flip else 1
    # slide + frame + grip schematic
    d.rectangle(sorted([x, x + s * 110])[:1] + [y] + sorted([x, x + s * 110])[1:] + [y + 22],
                fill=(70, 74, 84), outline=(200, 205, 215))
    d.rectangle([min(x + s * 86, x + s * 110), y + 22,
                 max(x + s * 86, x + s * 110), y + 34], fill=(50, 52, 60))
    gx = x + s * 18
    d.polygon([(gx, y + 22), (gx + s * 30, y + 22),
               (gx + s * 18, y + 78), (gx - s * 8, y + 78)],
              fill=(96, 70, 48), outline=(200, 205, 215))


# 左: 単体ピストル ADS可
d.rounded_rectangle([30, 90, 470, 430], 12, fill=(38, 52, 44))
d.text((55, 110), "ピストル単体", font=mid, fill=(170, 235, 190))
d.ellipse([170, 170, 330, 330], outline=(120, 220, 160), width=3)
d.line([250, 185, 250, 315], fill=(120, 220, 160), width=2)
d.line([185, 250, 315, 250], fill=(120, 220, 160), width=2)
pistol(195, 240)
for i, line in enumerate(["右長押し = ADS（従来通り）",
                          "ズーム・中心ドット・構えあり"]):
    d.text((55, 355 + i * 32), line, font=small, fill=(225, 240, 230))

# 右: 二丁拳銃 ADS不可
d.rounded_rectangle([510, 90, 950, 430], 12, fill=(58, 40, 40))
d.text((535, 110), "二丁拳銃", font=mid, fill=(255, 190, 170))
pistol(560, 250)
pistol(900, 250, flip=True)
d.line([640, 165, 820, 315], fill=(240, 80, 80), width=8)
d.line([820, 165, 640, 315], fill=(240, 80, 80), width=8)
for i, line in enumerate(["右長押ししてもADSにならない",
                          "腰だめのまま交互連射（威力+1）"]):
    d.text((535, 355 + i * 32), line, font=small, fill=(245, 230, 225))

d.rounded_rectangle([30, 455, 950, 580], 12, fill=(44, 46, 58))
lines = [
    "ADS中にオフハンドへピストルを入れても即解除",
    "二丁射撃にADSの拡散恩恵なし／光剣+ピストルは従来通り",
    "ツールチップに「ADS不可」明記",
]
y = 475
for line in lines:
    d.text((55, y), line, font=small, fill=(230, 232, 240))
    y += 32

out = ROOT / "preview_fix385_dual_pistol_no_ads.png"
sheet.save(out)
print(out)
