#!/usr/bin/env python3
"""fix267 preview: customize GUI centre gun = real 3D held model.

Projects the actual hecate_ii_3d.json elements with the same
transform the screen uses (yaw sway -14+-10 deg, roll 12 deg,
width 90 GUI px) into a mock of the workbench panel.
"""
import json
import math
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
screen = (ROOT / "src/main/java/com/example/saomod/client/"
          "GgoWorkbenchScreen.java").read_text()
assert "renderGun3d" in screen
assert 'id.getPath() + "_3d"' in screen
assert "GUN_3D_SCALE = 90.0F" in screen
assert "rotationDegrees(45.0F)" not in screen  # flat icon rotation gone

F = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
def font(size, bold=False):
    return ImageFont.truetype(FB if bold else F, size)

# --- load the real 3D model + texture ---
model = json.loads((ROOT / "src/main/resources/assets/saomod/models/"
                    "item/hecate_ii_3d.json").read_text())
tex = Image.open(ROOT / "src/main/resources/assets/saomod/textures/"
                 "item/hecate_ii_3d.png").convert("RGBA")

def face_color(uv):
    x0, y0, x1, y1 = [int(v) for v in uv]
    px = [tex.getpixel((x, y)) for x in range(x0, max(x1, x0 + 1))
          for y in range(y0, max(y1, y0 + 1))]
    px = [p for p in px if p[3] > 40] or [(120, 120, 120, 255)]
    return tuple(sum(p[i] for p in px) // len(px) for i in range(3))

# element box corners per face (model units 0..16, y up, +z viewer)
def corners(e, face):
    (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
    return {
        "south": [(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)],
        "north": [(x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0)],
        "east":  [(x1, y0, z1), (x1, y0, z0), (x1, y1, z0), (x1, y1, z1)],
        "west":  [(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)],
        "up":    [(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)],
        "down":  [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)],
    }[face]

SHADE = {"south": 1.0, "north": 0.55, "east": 0.8, "west": 0.65,
         "up": 1.12, "down": 0.45}

def project(pt, yaw_deg, roll_deg):
    # centre model, roll around X (length axis), then yaw around Y;
    # mirrors Axis.XP then Axis.YP composition in the screen code
    x, y, z = (pt[0] - 8) / 16, (pt[1] - 8) / 16, (pt[2] - 8) / 16
    r = math.radians(roll_deg)
    y, z = y * math.cos(r) - z * math.sin(r), y * math.sin(r) + z * math.cos(r)
    t = math.radians(yaw_deg)
    x, z = x * math.cos(t) + z * math.sin(t), -x * math.sin(t) + z * math.cos(t)
    return x, y, z

def draw_gun(d, cx, cy, scale, yaw):
    polys = []
    for e in model["elements"]:
        for face, f in e["faces"].items():
            pts = [project(p, yaw, 12.0) for p in corners(e, face)]
            depth = sum(p[2] for p in pts) / 4
            scr = [(cx + p[0] * scale, cy - p[1] * scale) for p in pts]
            c = face_color(f["uv"])
            s = SHADE[face]
            col = tuple(min(255, int(v * s)) for v in c)
            polys.append((depth, scr, col))
    for _, scr, col in sorted(polys, key=lambda p: p[0]):
        d.polygon(scr, fill=col, outline=(10, 12, 14))

# --- compose preview ---
W, H = 1280, 720
img = Image.new("RGB", (W, H), (10, 14, 18))
d = ImageDraw.Draw(img)
d.rectangle([0, 0, W, 84], fill=(8, 10, 12))
d.text((28, 16), "カスタマイズGUI 真ん中の銃を3Dモデルに（fix267）",
       font=font(32, True), fill=(255, 255, 255))
d.text((28, 56), "平面アイコン回転 → 持った時と同じ _3d モデルを直接描画"
       "（ゆっくり揺れて厚みが見える）",
       font=font(19), fill=(159, 180, 192))

# workbench panel mock, GUI coords x2
S = 2
ox, oy = 60, 110
d.rectangle([ox, oy, ox + 380 * S, oy + 276 * S],
            fill=(16, 22, 28), outline=(53, 182, 242), width=2)
d.rectangle([ox + 52 * S, oy + 8 * S, ox + 328 * S, oy + 24 * S],
            fill=(30, 155, 216))
d.text((ox + 150 * S, oy + 9 * S), "CUSTOMIZE GUI",
       font=font(20, True), fill=(255, 255, 255))
for gx in range(38, 366, 24):
    d.line([(ox + gx * S, oy + 44 * S), (ox + gx * S, oy + 170 * S)],
           fill=(24, 40, 50))
d.text((ox + 22 * S, oy + 48 * S), "ヘカートⅡ", font=font(18),
       fill=(242, 247, 250))
d.text((ox + 22 * S, oy + 60 * S), "強化 +0 / +10", font=font(16),
       fill=(159, 180, 192))
d.text((ox + 22 * S, oy + 78 * S), "耐久 1024 / 1024", font=font(16),
       fill=(159, 180, 192))
slots = [("SIGHTS", 170, 54), ("BARREL", 330, 84),
         ("UNDER BARREL", 250, 124), ("BULLET", 150, 124),
         ("STOCK", 30, 84)]
for en, sx, sy in slots:
    d.rectangle([ox + (sx - 5) * S, oy + (sy - 5) * S,
                 ox + (sx + 21) * S, oy + (sy + 21) * S],
                fill=(20, 29, 36), outline=(138, 165, 178), width=2)
    d.line([(ox + (sx - 2) * S, oy + (sy - 2) * S),
            (ox + (sx + 18) * S, oy + (sy + 18) * S)],
           fill=(84, 110, 122), width=3)
    d.line([(ox + (sx + 18) * S, oy + (sy - 2) * S),
            (ox + (sx - 2) * S, oy + (sy + 18) * S)],
           fill=(84, 110, 122), width=3)
    tw = d.textlength(en, font=font(15, True))
    ly = sy + 24 if en == "STOCK" else sy - 18
    if en == "SIGHTS":
        d.text((ox + (sx - 8) * S - tw, oy + (sy + 1) * S), en,
               font=font(15, True), fill=(242, 247, 250))
    else:
        d.text((ox + (sx + 8) * S - tw / 2, oy + ly * S), en,
               font=font(15, True), fill=(242, 247, 250))
# the 3D gun at centre (190,94) width 90 GUI px, mid-sway yaw
draw_gun(d, ox + 190 * S, oy + 94 * S, 90 * S, -14)
d.text((ox + 14 * S, oy + 186 * S), "[ 強化 +1 : 10クレジット ]",
       font=font(17), fill=(255, 255, 255))
d.text((ox + 262 * S, oy + 186 * S), "[ 修理 ]",
       font=font(17), fill=(255, 255, 255))

# sway strip on the right
rx = 880
d.text((rx, 110), "揺れ（yaw -24°〜-4°）", font=font(22, True),
       fill=(255, 215, 94))
for i, yaw in enumerate([-24, -14, -4]):
    cy = 220 + i * 170
    d.rectangle([rx, cy - 70, rx + 360, cy + 70],
                fill=(16, 22, 28), outline=(53, 80, 94), width=2)
    draw_gun(d, rx + 180, cy, 300, yaw)
    d.text((rx + 8, cy + 48), f"yaw {yaw}°", font=font(16),
           fill=(159, 180, 192))

out = ROOT / "preview_fix267_customize_gun_3d.png"
img.save(out)
print(out)
