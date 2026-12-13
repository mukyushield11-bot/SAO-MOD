#!/usr/bin/env python3
"""fix194 preview: wider Aincrad floor + gate floor-select screen."""
from PIL import Image, ImageDraw, ImageFont
import math, pathlib

W, H = 1100, 620
img = Image.new("RGB", (W, H), (135, 190, 225))
d = ImageDraw.Draw(img, "RGBA")
try:
    font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 20)
    small = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 16)
    jp = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 18)
    jpb = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 20)
except Exception:
    font = small = jp = jpb = ImageFont.load_default()

# Left: top-down floor, old radius vs new radius
cx, cy = 270, 320
for r, col in [(240, (90, 170, 90)), (210, (110, 190, 105)), (150, (200, 190, 150))]:
    d.ellipse([cx-r, cy-r*0.82, cx+r, cy+r*0.82], fill=col, outline=(60, 110, 60), width=3)
d.ellipse([cx-144, cy-118, cx+144, cy+118], outline=(255, 80, 80), width=3)
d.text((cx-70, cy-150), "旧 半径48", fill=(200, 30, 30), font=jp)
d.text((cx-70, cy+205), "新 半径80（直径160）", fill=(20, 60, 20), font=jpb)
# town centre + gate crystal + arena north
d.ellipse([cx-45, cy-37, cx+45, cy+37], fill=(225, 220, 205), outline=(150, 140, 120))
d.rectangle([cx-6, cy-14, cx+6, cy+10], fill=(240, 240, 240), outline=(90, 90, 90))
d.polygon([(cx, cy-30), (cx+9, cy-14), (cx, cy-2), (cx-9, cy-14)], fill=(170, 230, 255), outline=(40, 120, 180))
d.text((cx+14, cy-24), "転移結晶", fill=(20, 60, 110), font=jp)
ax, ay = cx, cy-186
d.ellipse([ax-42, ay-34, ax+42, ay+34], fill=(70, 65, 80), outline=(30, 30, 40), width=3)
d.text((ax-34, ay-10), "迷宮区", fill=(255, 255, 255), font=jp)
for ang in range(0, 360, 24):
    x = cx + int(math.cos(math.radians(ang))*195); y = cy + int(math.sin(math.radians(ang))*158)
    d.ellipse([x-10, y-16, x+10, y+8], fill=(45, 130, 60))
d.text((40, 24), "アインクラッド各層を拡大", fill=(20, 40, 70), font=jpb)

# Right: gate select screen mock (SAO UI look)
x0, y0 = 580, 70
d.rounded_rectangle([x0-20, y0-34, W-24, H-40], 14, fill=(30, 45, 65, 225))
d.text((x0+52, y0-24), "転移門  Transfer Gate", fill=(255, 255, 255), font=jpb)
d.text((x0+52, y0+2), "解放済み: 第3層まで（＋1層）", fill=(200, 220, 255), font=jp)
# dark circle icon
icx, icy = x0+22, y0+52
d.ellipse([icx-22, icy-22, icx+22, icy+22], fill=(43, 47, 51), outline=(245, 164, 0), width=3)
d.polygon([(icx, icy-13), (icx+9, icy), (icx, icy+13), (icx-9, icy)], outline=(255, 255, 255), width=2)
rows = [("第1層 はじまりの街", "解放済み", False), ("第2層 ウルバス", "解放済み", False),
        ("第3層 ズムフト", "現在地", True), ("第4層 ロービア", "次層", False),
        ("現実世界へ帰還", "LOG OUT", False)]
for i, (label, tag, sel) in enumerate(rows):
    ry = y0 + 34 + i*46
    d.rounded_rectangle([x0+54, ry, x0+300, ry+38], 6,
                        fill=(245, 164, 0) if sel else (244, 244, 244))
    d.text((x0+66, ry+9), label, fill=(255, 255, 255) if sel else (45, 55, 65), font=jp)
    d.text((x0+300-8-d.textlength(tag, font=small), ry+10), tag,
           fill=(255, 255, 255) if sel else (107, 118, 128), font=small)
px = x0 + 316
d.rectangle([px, y0+34, W-44, y0+72], fill=(245, 164, 0))
d.text((px+12, y0+43), "第3層 ズムフト", fill=(255, 255, 255), font=jp)
d.rectangle([px, y0+72, W-44, y0+190], fill=(244, 244, 244))
d.text((px+12, y0+84), "いまいる階層。", fill=(45, 55, 65), font=jp)
d.text((px+12, y0+108), "クリックで転移する。", fill=(45, 55, 65), font=jp)
d.rounded_rectangle([px+12, y0+140, W-56, y0+178], 6, fill=(245, 164, 0))
d.text((px+52, y0+149), "[ 転移 ]", fill=(255, 255, 255), font=jpb)
d.text((x0+52, H-78), "マウス: ホバー選択 / クリック転移 / ホイール", fill=(220, 235, 255), font=jp)

out = pathlib.Path(__file__).resolve().parent.parent / "preview_fix194_gate_select.png"
img.save(out)
print(out)
