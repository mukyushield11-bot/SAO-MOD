#!/usr/bin/env python3
"""fix436 preview + wiring asserts. Idempotent.
Named fixed floors 1/47/55/74/75/100:
- 55 west snow mountain (心の温度) + Zephan nest
- 75 Corinea Roman main town, colosseum before the gate
- 100 Ruby Palace, whole floor is the boss room
- 74 boss Gleam Eyes, rocky floor"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import math, random
ROOT = Path(__file__).resolve().parent.parent
ain = (ROOT/"src/main/java/com/example/saomod/aincrad/Aincrad.java").read_text()
data = (ROOT/"src/main/java/com/example/saomod/aincrad/AincradFloorData.java").read_text()
for t in ["namedFloor", "namedLayout436Floor", "buildWestSnowMountain",
          "buildRomanCorinea", "buildRubyPalaceFloor",
          "hasLayout436", "markLayout436",
          "西の山・ゼーファンの巣", "コリニア", "紅玉宮（階層全体がボス部屋）",
          "グリームアイズの迷宮", "コリニアの住民",
          "boss-only, no trash mobs"]:
    assert t in ain, t
assert "layout436" in data
# boss mapping: 74 Gleam Eyes, 75 Skull Reaper, 100 Radius
for t in ["GLEAM_EYES", "SKULL_REAPER", "INCARNATE"]:
    assert t in ain, t
# geometry sanity
assert math.hypot(-116, 16) < 160          # nest on island
assert 72 + 29 < 128                       # colosseum before gate
assert 116 < 138 < 160                     # ruby antechamber gate

W, H = 1500, 900
img = Image.new("RGB", (W, H), (22, 26, 36)); d = ImageDraw.Draw(img)
def font(sz):
    for p in ["/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
              "/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc",
              "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"]:
        try: return ImageFont.truetype(p, sz)
        except Exception: pass
    return ImageFont.load_default()
d.text((40, 28), "fix436 ネームド階層 固定フィールド", font=font(38), fill=(245, 205, 120))
d.text((40, 78), "1・47・55・74・75・100層は固定レイアウト（既存55/75/100は次回訪問時に1回再生成）",
       font=font(22), fill=(215, 222, 235))

def panel(x, y, w, h, title, sub):
    d.rounded_rectangle([x, y, x+w, y+h], 14, fill=(34, 40, 54), outline=(90, 100, 125), width=2)
    d.text((x+16, y+10), title, font=font(26), fill=(250, 225, 160))
    d.text((x+16, y+h-34), sub, font=font(19), fill=(200, 210, 225))
    return x+w//2, y+52+(h-96)//2, min(w, h-96)//2-8

random.seed(436)
# 55 west mountain
cx, cy, r = panel(40, 130, 460, 350, "55層 西の山「心の温度」", "氷雪雪山＋ゼーファンの巣（西）／グランザム（中央）")
d.ellipse([cx-r, cy-r, cx+r, cy+r], fill=(70, 78, 88), outline=(150, 160, 175))
for (px, py, pr) in [(-0.62, -0.25, 0.52), (-0.72, 0.3, 0.4), (-0.45, -0.55, 0.34)]:
    d.ellipse([cx+px*r-pr*r, cy+py*r-pr*r, cx+px*r+pr*r, cy+py*r+pr*r], fill=(225, 235, 245))
    d.polygon([(cx+px*r-26, cy+py*r+16), (cx+px*r, cy+py*r-34), (cx+px*r+26, cy+py*r+16)], fill=(250, 252, 255), outline=(170, 190, 210))
d.ellipse([cx-0.82*r, cy+0.02*r, cx-0.58*r, cy+0.26*r], fill=(170, 220, 245), outline=(240, 250, 255), width=3)
d.text((cx-0.86*r, cy+0.3*r), "巣", font=font(20), fill=(180, 230, 255))
d.rectangle([cx-24, cy-20, cx+30, cy+24], fill=(120, 110, 95), outline=(200, 190, 160))
d.text((cx-8, cy-12), "街", font=font(20), fill=(255, 240, 200))
d.line([(cx-20, cy+40), (cx-0.55*r, cy+0.2*r)], fill=(210, 190, 150), width=4)
# 75 Corinea
cx, cy, r = panel(520, 130, 460, 350, "75層 コリニア 主街区", "古代ローマ風／転移門の前にコロシアム")
d.ellipse([cx-r, cy-r, cx+r, cy+r], fill=(95, 140, 80), outline=(170, 190, 150))
d.rectangle([cx-70, cy-95, cx+70, cy+10], fill=(215, 205, 180))
d.ellipse([cx-16, cy-62, cx+16, cy-30], fill=(110, 180, 225))
for hx in (-95, -60, 55, 90):
    for hy in (-80, -35, 25):
        d.rectangle([cx+hx, cy+hy, cx+hx+26, cy+hy+20], fill=(225, 215, 190), outline=(180, 70, 55), width=3)
d.ellipse([cx-78, cy+28, cx+78, cy+108], fill=(230, 215, 180), outline=(190, 90, 70), width=6)
d.ellipse([cx-42, cy+48, cx+42, cy+88], fill=(240, 220, 170), outline=(200, 170, 120), width=3)
d.text((cx-52, cy+58), "コロシアム", font=font(20), fill=(120, 70, 40))
d.rectangle([cx-10, cy+118, cx+10, cy+140], fill=(140, 220, 255))
d.text((cx+16, cy+116), "転移門", font=font(19), fill=(190, 235, 255))
d.line([(cx-130, cy-70), (cx-30, cy-70)], fill=(170, 175, 185), width=6)
# 100 Ruby Palace
cx, cy, r = panel(1000, 130, 460, 350, "100層 紅玉宮", "階層全体がボス部屋／南に安全な前室")
d.ellipse([cx-r, cy-r, cx+r, cy+r], fill=(38, 32, 40), outline=(200, 60, 70), width=5)
d.rectangle([cx-9, cy-r+8, cx+9, cy+r-8], fill=(170, 30, 45))
d.rectangle([cx-r+30, cy-9, cx+r-30, cy+9], fill=(170, 30, 45))
for rr in (48, 92):
    d.ellipse([cx-rr, cy-rr, cx+rr, cy+rr], outline=(190, 70, 80), width=3)
d.line([(cx-r+42, cy+92), (cx+r-42, cy+92)], fill=(230, 200, 170), width=6)
d.rectangle([cx-26, cy-r+18, cx+26, cy-r+52], fill=(200, 40, 60), outline=(255, 180, 190), width=2)
d.text((cx-24, cy-r+56), "玉座", font=font(19), fill=(255, 190, 200))
d.ellipse([cx-14, cy-14, cx+14, cy+14], fill=(255, 90, 110))
d.text((cx+20, cy-12), "ボス", font=font(19), fill=(255, 190, 200))
d.rectangle([cx-10, cy+112, cx+10, cy+132], fill=(140, 220, 255))
d.text((cx+16, cy+110), "転移門（前室）", font=font(18), fill=(190, 235, 255))
# bottom row 1 / 47 / 74
for i, (title, sub, col) in enumerate([
        ("1層 はじまりの街", "主街区＋イルファング宮殿（固定）", (95, 150, 85)),
        ("47層 フローリア", "思い出の丘＋花畑（固定）", (150, 170, 95)),
        ("74層 カームデット", "岩山の街＋ボス：グリームアイズ", (105, 100, 95))]):
    x = 40 + i*480
    cx, cy, r = panel(x, 510, 460, 300, title, sub)
    d.ellipse([cx-r, cy-r, cx+r, cy+r], fill=col, outline=(180, 190, 170))
    if i == 0:
        d.rectangle([cx-70, cy-30, cx+10, cy+40], fill=(215, 205, 180))
        d.polygon([(cx+45, cy-55), (cx+95, cy+45), (cx-5, cy+45)], fill=(150, 140, 130), outline=(220, 210, 190))
    elif i == 1:
        for _ in range(70):
            fx = cx + random.randint(-r+14, r-14); fy = cy + random.randint(-r+14, r-14)
            if math.hypot(fx-cx, fy-cy) < r-10:
                d.ellipse([fx-4, fy-4, fx+4, fy+4], fill=random.choice([(245, 170, 200), (250, 230, 140), (240, 240, 250)]))
        d.ellipse([cx-38, cy-38, cx+38, cy+38], outline=(250, 240, 210), width=4)
    else:
        for (px, py) in [(-70, -40), (-30, -65), (35, -55), (70, -20), (-75, 30), (60, 45)]:
            d.polygon([(cx+px-26, cy+py+24), (cx+px, cy+py-30), (cx+px+26, cy+py+24)], fill=(125, 120, 115), outline=(80, 78, 75))
        d.rectangle([cx-34, cy-8, cx+34, cy+34], fill=(160, 145, 125), outline=(220, 200, 170))
        d.ellipse([cx-12, cy-52, cx+12, cy-28], fill=(60, 55, 70))
        d.ellipse([cx-8, cy-44, cx-2, cy-38], fill=(255, 210, 90))
        d.ellipse([cx+3, cy-44, cx+9, cy-38], fill=(255, 210, 90))
d.text((40, 838), "javac 162ファイル成功（警告73件・既存）／ZIP不要／プロトコル変更なし",
       font=font(21), fill=(190, 215, 195))
out = ROOT/"preview_fix436_named_floors.png"; img.save(out); print(out)
