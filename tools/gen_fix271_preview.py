#!/usr/bin/env python3
"""fix271 preview: own HP bar after image-7c02f268 (dark frame,
left C-notch tab, stepped bar thin on the right, dark plates).
Mirrors HpHud.java geometry; idempotent."""
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
JAVA = (ROOT / "src/main/java/com/example/saomod/client/HpHud.java").read_text()
assert "BAR_W = 168" in JAVA and "FRAME_H = 18" in JAVA
assert "0xE6FFFFFF" in JAVA and "0xE6E8A33D" in JAVA and "rowRight" in JAVA
assert "yyyy-MM-dd" not in JAVA and "rightCut" not in JAVA

S = 4
W, H = 1100, 560
img = Image.new("RGB", (W, H), (0x7E, 0xB8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
title = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "HPバー色をSAOメニューUIに合わせた（fix271）", font=title, fill="white")
d.text((W - 420, 20), "白フレーム・橙タブ・灰文字（メニュー色）", font=small, fill=(0xB8, 0xDC, 0xF2))
d.rectangle([0, H - 120, W, H], fill=(0x5C, 0x9A, 0x3C))
FRAME = (0xFF, 0xFF, 0xFF)
DARK = (0x8E, 0x8E, 0x8E)
LIGHT = (0xFF, 0xFF, 0xFF)
ACCENT = (0xE8, 0xA3, 0x3D)
PLATE = (0xBD, 0xBD, 0xBD)

def font(px):
    return ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", px)

def rect(x, y, w, h, c):
    d.rectangle([x*S, y*S, (x+w)*S-1, (y+h)*S-1], fill=c)

def frame(x, y, w, h):
    tab = 7
    nt, nb = h//3, h-h//3
    rect(x, y, tab, nt, ACCENT); rect(x, y+nb, tab, h-nb, ACCENT)
    rect(x+tab-3, y+nt, 3, nb-nt, ACCENT)
    rect(x, y, tab, 1, ACCENT); rect(x, y+h-1, tab, 1, DARK)
    bx, bw = x+tab+2, w-tab-2
    for row in range(h):
        cut = row*8//max(1, h-1)
        rect(bx, y+row, bw-cut, 1, FRAME)
    rect(bx, y, bw, 1, LIGHT); rect(bx, y+h-1, bw-8, 1, DARK)
    rect(bx, y, 1, h, DARK)

def plate(x, y, w, h):
    for row in range(h):
        inset = 2 if row in (0, h-1) else 0
        rect(x+inset, y+row, w-inset, 1, PLATE)
    rect(x+2, y, w-2, 1, ACCENT); rect(x+2, y+h-1, w-2, 1, DARK)
    rect(x+w-1, y, 1, h, DARK)

def row_right(w, h, row):
    step = w*55//100
    thin = max(2, h*2//5)
    if row < thin:
        return w-row*2
    below = row-thin+1
    return step+max(0, (h-thin-below)*2)

def shape(x, y, w, h, up, c):
    for row in range(h):
        end = min(up, row_right(w, h, row))
        if end > 0:
            rect(x, y+row, end, 1, c)

def bar(x, y, w, h, frac, color):
    shape(x-1, y-1, w+2, h+2, w+2, (0x8E, 0x8E, 0x8E))
    shape(x, y, w, h, w, (0xBD, 0xBD, 0xBD))
    shape(x, y, w, h, round(w*frac), color)

def own(ox, oy, name, hp, mx, lv, frac, color=(0x7E, 0xD3, 0x21)):
    # ox,oy in gui px
    frame(ox, oy, 168, 18)
    d.text(((ox+14)*S, (oy+4)*S), name, font=font(34), fill=(0x88,0x88,0x88))
    bar(ox+58, oy+4, 100, 10, frac, color)
    nums, lvl = f"{hp}/ {mx}", f"LV. {lv}"
    lv_w = int(d.textlength(lvl, font=font(30)))//S+10
    num_w = int(d.textlength(nums, font=font(30)))//S+12
    py = oy+14
    plate(ox+168-lv_w-8, py, lv_w, 12)
    d.text(((ox+168-lv_w-3)*S, (py+1)*S), lvl, font=font(30), fill=(0x4A,0x4A,0x4A))
    plate(ox+168-lv_w-9-num_w, py, num_w, 12)
    d.text(((ox+168-lv_w-9-num_w+6)*S, (py+1)*S), nums, font=font(30), fill=(0x4A,0x4A,0x4A))

own(10, 28, "Mukyu_K", 20, 20, 3, 1.0)
own(10, 78, "Mukyu_K", 7, 20, 3, 0.35, (0xF5, 0xC5, 0x18))
d.text((760, 140), "満タン：右半分は細い", font=small, fill="white")
d.text((760, 340), "減ると黄→赤", font=small, fill="white")
out = ROOT / "preview_fix271_hp_bar_menu_colors.png"
img.save(out)
print(out)
