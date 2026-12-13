#!/usr/bin/env python3
"""fix195 preview: all-floor transfer gate + outer districts + floor1 dungeon."""
from PIL import Image, ImageDraw, ImageFont
import math, pathlib

W, H = 1180, 680
img = Image.new("RGB", (W, H), (135, 190, 225))
d = ImageDraw.Draw(img, "RGBA")
try:
    jp = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 17)
    jpb = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 21)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 14)
except Exception:
    jp = jpb = small = ImageFont.load_default()

# ---- left: top-down island (radius 80) ----
cx, cy, scale = 330, 355, 3.55
R = 80 * scale
d.ellipse([cx-R, cy-R, cx+R, cy+R], fill=(105, 185, 100), outline=(60, 110, 60), width=3)
# avenues
for a in (0, 90, 180, 270):
    x = cx + math.cos(math.radians(a)) * R
    y = cy + math.sin(math.radians(a)) * R
    d.line([cx, cy, x, y], fill=(215, 205, 180), width=9)
# outer district rings + buildings (candidate plots, floor 47 layout)
floor = 47
feature = (cx + 46*scale, cy + 46*scale)
arena = (cx, cy - 62*scale)
placed = 0
for ring, count in [(42, 8), (54, 10), (68, 12)]:
    rr = ring * scale
    d.ellipse([cx-rr, cy-rr, cx+rr, cy+rr], outline=(255, 255, 255, 110), width=2)
    for i in range(count):
        ang = (floor % 12) * math.pi/12 + i * math.pi*2/count + (math.pi/count if ring == 54 else 0)
        x, y = cx + math.cos(ang)*rr, cy + math.sin(ang)*rr
        if math.hypot(x-arena[0], y-arena[1]) < 24*scale: continue
        if math.hypot(x-feature[0], y-feature[1]) < 20*scale: continue
        if abs(x-cx) < 8*scale or abs(y-cy) < 8*scale: continue
        kind = (placed + floor) % 4
        if kind == 0:   # house
            d.rectangle([x-13, y-10, x+13, y+10], fill=(240, 230, 210), outline=(120, 90, 60), width=2)
            d.polygon([(x-15, y-10), (x, y-20), (x+15, y-10)], fill=(190, 90, 70))
        elif kind == 1: # stall
            d.rectangle([x-11, y-7, x+11, y+7], fill=(250, 200, 90), outline=(150, 110, 40), width=2)
        elif kind == 2: # tower
            d.rectangle([x-7, y-16, x+7, y+12], fill=(225, 225, 235), outline=(100, 100, 120), width=2)
            d.polygon([(x-10, y-16), (x, y-27), (x+10, y-16)], fill=(90, 90, 130))
        else:           # village cluster
            for ox, oy in [(-12, 0), (10, 6), (0, -11)]:
                d.rectangle([x+ox-9, y+oy-7, x+ox+9, y+oy+7], fill=(240, 230, 210), outline=(120, 90, 60), width=2)
                d.polygon([(x+ox-11, y+oy-7), (x+ox, y+oy-15), (x+ox+11, y+oy-7)], fill=(160, 110, 80))
        placed += 1
d.text((cx-58, cy+R-24), "外周リング42/54/68に建造物", fill=(20, 60, 20), font=jp)
# landmark feature quadrant
d.ellipse([feature[0]-30, feature[1]-30, feature[0]+30, feature[1]+30],
          fill=(250, 190, 215), outline=(190, 110, 150), width=2)
d.text((feature[0]-26, feature[1]-9), "ランドマーク", fill=(120, 50, 90), font=small)
# floor1 dungeon north
ax, ay = arena
d.ellipse([ax-17*scale, ay-17*scale, ax+17*scale, ay+17*scale],
          fill=(80, 78, 92), outline=(35, 35, 45), width=4)
d.ellipse([ax-13*scale, ay-13*scale, ax+13*scale, ay+13*scale],
          fill=(105, 100, 120), outline=(50, 50, 65), width=2)
for ox, oy in [(-12, -12), (12, -12), (-12, 12), (12, 12)]:
    x, y = ax+ox*scale, ay+oy*scale
    d.rectangle([x-10, y-10, x+10, y+10], fill=(70, 68, 85), outline=(30, 30, 40), width=2)
d.rectangle([ax-11, ay+17*scale, ax+11, ay+27*scale], fill=(95, 92, 110), outline=(40, 40, 55), width=2)
d.text((ax+68, ay-12), "1層: コボルト迷宮区\n（町から離れたダンジョン）", fill=(35, 35, 60), font=jp)
# transfer-gate plaza centre: concentric + colonnade + clock
for r, col in [(15, (225, 222, 210)), (11, (205, 200, 185)), (7, (230, 228, 218))]:
    d.ellipse([cx-r*scale, cy-r*scale, cx+r*scale, cy+r*scale], fill=col, outline=(150, 140, 120), width=2)
for i in range(24):
    a = i * math.pi*2/24
    x, y = cx + math.cos(a)*16*scale, cy + math.sin(a)*16*scale
    if abs(x-cx) < 3*scale or abs(y-cy) < 3*scale: continue
    d.ellipse([x-4, y-4, x+4, y+4], fill=(245, 240, 225), outline=(150, 140, 120))
d.rectangle([cx-11, cy-11, cx+11, cy+11], fill=(250, 248, 240), outline=(110, 100, 85), width=2)
d.polygon([(cx, cy-17), (cx+8, cy-4), (cx, cy+4), (cx-8, cy-4)], fill=(170, 230, 255), outline=(40, 120, 180))
d.rectangle([cx-8, cy-8*scale-9, cx+8, cy-8*scale+9], fill=(245, 242, 235), outline=(140, 130, 110), width=2)
d.text((cx+62, cy-30), "全層: 1層の転移門広場\n同心円・列柱・時計塔", fill=(20, 50, 90), font=jp)
d.text((36, 22), "アインクラッド建造物追加（fix195）", fill=(20, 40, 70), font=jpb)

# ---- right: gate monument front elevation ----
x0, y0 = 760, 120
d.rounded_rectangle([x0-30, y0-58, W-26, H-44], 14, fill=(245, 243, 238, 235), outline=(170, 160, 140), width=2)
d.text((x0-12, y0-46), "転移門ブロックは中央建造物に埋め込み", fill=(45, 55, 65), font=jpb)
mx, base = x0 + 165, y0 + 330
# clock tower behind
d.rectangle([mx+105, base-300, mx+140, base], fill=(242, 240, 235), outline=(150, 140, 120), width=2)
d.ellipse([mx+108, base-292, mx+137, base-263], fill=(255, 255, 255), outline=(90, 90, 90), width=2)
d.line([mx+122, base-278, mx+122, base-289], fill=(40, 40, 40), width=3)
d.line([mx+122, base-278, mx+131, base-278], fill=(40, 40, 40), width=3)
d.polygon([(mx+100, base-300), (mx+122, base-332), (mx+145, base-300)], fill=(185, 120, 80))
d.text((mx+88, base-352), "時計塔", fill=(90, 80, 60), font=jp)
# monument shrine
d.rectangle([mx-95, base-14, mx+95, base], fill=(175, 170, 160), outline=(120, 115, 105), width=2)
for px in (mx-88, mx+58):  # corner pillars
    d.rectangle([px, base-190, px+30, base-14], fill=(248, 246, 240), outline=(160, 150, 130), width=2)
    for yy in range(base-160, base-30, 32):
        d.line([px, yy, px+30, yy], fill=(205, 198, 180), width=2)
# back wall + embedded gate block
d.rectangle([mx-58, base-190, mx+58, base-14], fill=(55, 52, 65), outline=(35, 33, 45), width=2)
d.rectangle([mx-26, base-84, mx+26, base-14], fill=(120, 210, 240), outline=(50, 140, 190), width=3)
d.polygon([(mx, base-76), (mx+14, base-52), (mx, base-30), (mx-14, base-52)],
          fill=(200, 245, 255), outline=(60, 160, 210), width=2)
d.text((mx-56, base-112), "転移門＋結晶", fill=(210, 240, 255), font=jp)
# arch lintel + roof
d.rectangle([mx-95, base-222, mx+95, base-190], fill=(238, 228, 200), outline=(160, 148, 120), width=2)
d.polygon([(mx-80, base-222), (mx, base-272), (mx+80, base-222)], fill=(80, 82, 95), outline=(50, 52, 65), width=2)
d.line([mx, base-272, mx, base-292], fill=(240, 240, 240), width=4)
# obelisks
for ox in (mx-150, mx+128):
    d.rectangle([ox, base-120, ox+22, base], fill=(248, 246, 240), outline=(160, 150, 130), width=2)
    d.polygon([(ox-3, base-120), (ox+11, base-146), (ox+25, base-120)], fill=(238, 228, 200))
d.text((x0-12, base+22), "南アーチから右クリックで階層選択", fill=(70, 80, 90), font=jp)
d.text((x0-12, base+50), "家・屋台・尖塔・村・城を外周に大量配置", fill=(70, 80, 90), font=jp)
d.text((x0-12, base+78), "既存層は次回訪問時に1回だけ再生成", fill=(160, 70, 50), font=jp)

out = pathlib.Path(__file__).resolve().parent.parent / "preview_fix195_aincrad_buildings.png"
img.save(out)
print(out, "placed~", placed)
