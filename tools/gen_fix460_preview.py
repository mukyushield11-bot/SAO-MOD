#!/usr/bin/env python3
"""fix460: SAO menu UI 85% (plan A). Assert wiring + preview."""
import math, re
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/com/example/saomod/client/SaoMenuScreen.java"
OUT = ROOT / "preview_fix460_menu_smaller.png"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"

src = JAVA.read_text(encoding="utf-8")
def const(name):
    m = re.search(rf"{name}\s*=\s*([0-9.]+)F?;", src)
    assert m, name
    return float(m.group(1))

ICON, ROW_W, ROW_H, PROFILE_W, TEXT = (
    const("ICON_D"), const("ROW_W"), const("ROW_H"),
    const("PROFILE_W"), const("TEXT_SCALE"))
assert (ICON, ROW_W, ROW_H, PROFILE_W, TEXT) == (12, 71, 11, 71, 0.61), \
    (ICON, ROW_W, ROW_H, PROFILE_W, TEXT)
# profile 71x150, skill panel 150x156 (plan A numbers)
assert "Math.min(150, height - 12)" in src
assert "Math.min(150, Math.max(128, width - 12))" in src
assert "Math.min(156, Math.max(128, height - 12))" in src
assert "g.pose().scale(0.53F, 0.53F, 1.0F);" in src  # glyph 0.62*0.85
assert "g.pose().scale(0.58F, 0.58F, 1.0F);" in src  # padlock
assert "fix460" in src

# (label, icon, row_w, row_h, profile_w, profile_h, skill_w, skill_h, text)
VARIANTS = [
    ("現行 (fix459まで)", 14, 84, 13, 84, 176, 176, 184, 0.72),
    ("fix460 A案 85%", 12, 71, 11, 71, 150, 150, 156, 0.61),
]
S = 2.0
W, H = 1500, 980
img = Image.new("RGB", (W, H), (24, 34, 28))
d = ImageDraw.Draw(img, "RGBA")
for y in range(0, H, 32):
    for x in range(0, W, 32):
        v = ((x * 7 + y * 13) % 5) * 6
        d.rectangle([x, y, x + 31, y + 31], fill=(30 + v, 52 + v, 36 + v))
def font(sz, bold=False):
    return ImageFont.truetype(FONTB if bold else FONT, int(sz))
d.text((28, 18), "SAOメニューUI A案85%（fix460）", font=font(34, True),
       fill=(255, 255, 255))
d.text((28, 62), "実寸比（GUI px×2）。プロフィール＋アイコンレール＋カスケード2段を開いた状態。",
       font=font(19), fill=(210, 225, 210))

ORANGE = (232, 163, 61); PAPER = (255, 255, 255); GREY = (189, 189, 189)
DISC = (74, 74, 74); TEXTc = (110, 110, 110)
ROWS = ["Equipment", "Items", "Skills"]
CHILD = ["ステイシアの窓", "カスタマイズ"]
STATS = ["Level: 28", "Health: 20/20", "Strength: 1", "Agility: 1.0"]

for i, (label, icon0, rw0, rh0, pw0, ph0, sw0, sh0, text0) in enumerate(VARIANTS):
    k = icon0 / 14  # relative scale for gaps
    cx = 28 + i * 724
    d.rounded_rectangle([cx, 108, cx + 700, 800], 10,
                        outline=(255, 255, 255, 90), width=2)
    d.text((cx + 14, 120), label, font=font(28, True),
           fill=(255, 210, 120) if i else (255, 255, 255))
    icon, rw, rh, pw, ph = icon0*S, rw0*S, rh0*S, pw0*S, ph0*S
    total = (pw0 + 7*k + icon0 + 6*k + rw0 + 5*k + rw0) * S
    x0 = cx + (700 - total) / 2
    y0 = 210 + (176 * S - ph) / 2
    white_h = ph * 0.62
    d.rectangle([x0+4, y0+5, x0+pw+4, y0+ph+5], fill=(0, 0, 0, 90))
    d.rectangle([x0, y0, x0+pw, y0+white_h], fill=PAPER)
    d.rectangle([x0, y0+white_h, x0+pw, y0+ph], fill=GREY)
    tf = max(6, 13 * text0 * S)
    d.text((x0+pw/2, y0+6*k*S), "Mukyu_K", font=font(tf), fill=TEXTc, anchor="ma")
    pcx, pcy = x0+pw/2, y0+white_h*0.55
    ring_r = min(31, (ph0*0.62-20)/2) * k * S
    for j in range(9):
        a = -math.pi/2 + 2*math.pi*j/9
        sx, sy = pcx+math.cos(a)*ring_r, pcy+math.sin(a)*ring_r
        r = 6*k*S
        d.ellipse([sx-r, sy-r, sx+r, sy+r], fill=(142, 142, 142),
                  outline=PAPER, width=1)
    bw, bh = 16*k*S, 30*k*S
    d.rectangle([pcx-bw/2, pcy-bh*0.28, pcx+bw/2, pcy+bh*0.18], fill=(45, 90, 150))
    d.rectangle([pcx-bw*0.42, pcy+bh*0.18, pcx+bw*0.42, pcy+bh*0.62], fill=(40, 45, 90))
    d.rectangle([pcx-bw*0.34, pcy-bh*0.62, pcx+bw*0.34, pcy-bh*0.28], fill=(220, 185, 150))
    ty = y0 + white_h + 6*k*S
    d.text((x0+7*k*S, ty), "Profile", font=font(tf), fill=(85, 85, 85)); ty += 11*k*S
    for line in STATS:
        if ty > y0 + ph - 9*k*S:
            break
        d.text((x0+7*k*S, ty), line, font=font(tf), fill=(85, 85, 85)); ty += 8*k*S
    rail_x = x0 + pw + 7*k*S
    rail_total = (5*icon0 + 4*3) * k * S
    rail_y = y0 + (ph - rail_total)/2
    for j in range(5):
        iy = rail_y + j*(icon+3*k*S)
        d.ellipse([rail_x, iy, rail_x+icon, iy+icon],
                  fill=ORANGE if j == 0 else PAPER, outline=(0, 0, 0, 60))
        r = icon*0.22
        d.ellipse([rail_x+icon/2-r, iy+icon/2-r, rail_x+icon/2+r, iy+icon/2+r],
                  fill=PAPER if j == 0 else DISC)
    row_x = rail_x + icon + 6*k*S
    rows_y = rail_y + icon/2 - (3*rh + 2*k*S)/2
    for j, label_r in enumerate(ROWS):
        ry = rows_y + j*(rh+1*k*S)
        d.rectangle([row_x+3, ry+3, row_x+rw+3, ry+rh+3], fill=(0, 0, 0, 70))
        d.rectangle([row_x, ry, row_x+rw, ry+rh],
                    fill=ORANGE if j == 1 else PAPER)
        r = rh*0.36
        d.ellipse([row_x+rh*0.55-r, ry+rh/2-r, row_x+rh*0.55+r, ry+rh/2+r], fill=DISC)
        d.text((row_x+rh*1.25, ry+rh/2), label_r, font=font(tf),
               fill=PAPER if j == 1 else TEXTc, anchor="lm")
    child_x = row_x + rw + 5*k*S
    child_y = rows_y + rh + 1*k*S
    for j, label_r in enumerate(CHILD):
        ry = child_y + j*(rh+1*k*S)
        d.rectangle([child_x, ry, child_x+rw, ry+rh], fill=PAPER)
        r = rh*0.36
        d.ellipse([child_x+rh*0.55-r, ry+rh/2-r, child_x+rh*0.55+r, ry+rh/2+r], fill=DISC)
        t = label_r
        while t and d.textlength(t, font=font(tf)) > rw - rh*1.5:
            t = t[:-1]
        d.text((child_x+rh*1.25, ry+rh/2), t, font=font(tf), fill=TEXTc, anchor="lm")
    ny = 824
    for line in [f"アイコン {icon0} / 行 {rw0}×{rh0}",
                 f"プロフィール {pw0}×{ph0}",
                 f"スキルパネル {sw0}×{sh0}",
                 f"文字 {text0:.2f}倍"]:
        d.text((cx+14, ny), line, font=font(19), fill=(235, 240, 235)); ny += 27

img.save(OUT)
print(OUT, img.size)
