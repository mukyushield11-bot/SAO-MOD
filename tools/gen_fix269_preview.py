#!/usr/bin/env python3
"""fix269 preview: Items -> Customize, GGOカスタマイズ locked
until talking to シノン at the 総督府. Idempotent."""
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
MENU = (ROOT / "src/main/java/com/example/saomod/client/SaoMenuScreen.java").read_text()
assert '"Customize"' in MENU and '"Items"' not in MENU
assert "Row.locked" in MENU and "未開放" in MENU
GGO = (ROOT / "src/main/java/com/example/saomod/ggo/GgoCustomize.java").read_text()
assert "シノン" in GGO and "LOCKED_MESSAGE" in GGO

W, H = 1100, 560
img = Image.new("RGB", (W, H), (0x7E, 0xB8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
title = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 22)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 18)
d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "Customize / GGOカスタマイズ未開放 (fix269)", font=title, fill=(255, 255, 255))
d.text((24, 76), "Eメニュー Profile > Customize（旧Items）", font=small, fill=(30, 30, 30))

def row(x, y, w, label, right=None, active=False, locked=False):
    d.rectangle([x+2, y+3, x+w+2, y+41], fill=(0, 0, 0, 60))
    d.rectangle([x, y, x+w, y+38], fill=(245, 166, 35) if active else (250, 250, 250))
    ink = (150, 150, 150) if locked else ((255, 255, 255) if active else (90, 90, 90))
    d.ellipse([x+8, y+7, x+32, y+31], fill=(70, 70, 70))
    d.text((x+42, y+6), label, font=font, fill=ink)
    if right:
        tw = d.textlength(right, font=font)
        rx = x + w - 12 - tw - (30 if locked else 0)
        d.text((rx, y+6), right, font=font, fill=ink)
    if locked:  # padlock
        cx, cy = x + w - 20, y + 19
        d.arc([cx-8, cy-13, cx+8, cy+3], 180, 360, fill=(138, 138, 138), width=4)
        d.rectangle([cx-11, cy-2, cx+11, cy+13], fill=(242, 183, 5))
        d.ellipse([cx-3, cy+2, cx+3, cy+8], fill=(90, 67, 0))

# left cascade
row(60, 140, 300, "Equipment")
row(60, 186, 300, "Customize", active=True)
row(60, 232, 300, "Skills")
# children: locked
row(390, 186, 340, "ステイシアの窓")
row(390, 232, 340, "GGOカスタマイズ", right="未開放", locked=True)
d.text((390, 290), "最初は未開放（灰色＋鍵）", font=small, fill=(30, 30, 30))
d.text((390, 318), "クリック→「総督府のシノンに話しかけよう」", font=small, fill=(30, 30, 30))
# unlocked state
d.text((60, 360), "総督府でシノン（ヘカートⅡ持ち）に話しかけると開放", font=font, fill=(20, 60, 20))
row(390, 404, 340, "GGOカスタマイズ", active=True)
d.text((60, 404), "開放後:", font=font, fill=(30, 30, 30))
d.text((60, 462), "Gタブ・総督府の作業台も同じく未開放では開けない／クリエイティブは免除", font=small, fill=(30, 30, 30))
d.text((60, 492), "シノンは総督府の商人のそばに常駐（既存ワールドでも出現）", font=small, fill=(30, 30, 30))
img.save(ROOT / "preview_fix269_customize_sinon.png")
print("saved")
