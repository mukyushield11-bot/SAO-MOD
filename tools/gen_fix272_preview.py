#!/usr/bin/env python3
"""fix272 preview: customize layout per the user's sketch
(image-9d6d58af.png) -- dedicated gun window in the centre with
the 3D gun, attachment slots around it, inventory strip along
the bottom -- and installed attachments drawn as 3D parts on
the gun. Projects the real hecate_ii_3d.json elements plus the
part boxes parsed out of GgoWorkbenchScreen.java. Idempotent.
"""
import json
import math
import pathlib
import re
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
screen = (ROOT / "src/main/java/com/example/saomod/client/"
          "GgoWorkbenchScreen.java").read_text()
menu = (ROOT / "src/main/java/com/example/saomod/menu/"
        "GgoWorkbenchMenu.java").read_text()
assert "WIN_X = 104" in screen and "GUN_3D_SCALE = 104.0F" in screen
assert "renderAttachmentParts" in screen
assert "{182, 26}, {316, 88}, {238, 146}, {48, 108}, {48, 62}" in menu
KINDS = ["red_dot_sight", "variable_scope", "suppressor",
         "compensator", "vertical_grip", "bipod",
         "extended_magazine", "quickdraw_magazine",
         "tactical_stock", "lightweight_stock"]
for k in KINDS:
    assert f'case "{k}"' in screen, k

# --- parse part boxes per kind from the Java switch ---
parts = {}
for m in re.finditer(r'case "(\w+)" -> \{(.*?)\n                \}',
                     screen, re.S):
    boxes = []
    for b in re.finditer(
            r"box\(g, vc, ([\d.\-]+), ([\d.\-]+), ([\d.\-]+), "
            r"([\d.\-]+), ([\d.\-]+), ([\d.\-]+), 0x([0-9A-Fa-f]+)\)",
            m.group(2)):
        v = [float(b.group(i)) for i in range(1, 7)]
        rgb = int(b.group(7), 16)
        boxes.append((v, ((rgb >> 16) & 255, (rgb >> 8) & 255,
                          rgb & 255)))
    assert boxes, m.group(1)
    parts[m.group(1)] = boxes
assert set(parts) == set(KINDS), parts.keys()

F = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
def font(size, bold=False):
    return ImageFont.truetype(FB if bold else F, size)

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

def project(pt, yaw_deg=-14.0, roll_deg=12.0):
    x, y, z = (pt[0] - 8) / 16, (pt[1] - 8) / 16, (pt[2] - 8) / 16
    r = math.radians(roll_deg)
    y, z = y * math.cos(r) - z * math.sin(r), y * math.sin(r) + z * math.cos(r)
    t = math.radians(yaw_deg)
    x, z = x * math.cos(t) + z * math.sin(t), -x * math.sin(t) + z * math.cos(t)
    return x, y, z

def draw_gun(d, cx, cy, scale, kinds=()):
    polys = []
    for e in model["elements"]:
        for face, f in e["faces"].items():
            pts = [project(p) for p in corners(e, face)]
            depth = sum(p[2] for p in pts) / 4
            scr = [(cx + p[0] * scale, cy - p[1] * scale) for p in pts]
            c = face_color(f["uv"])
            s = SHADE[face]
            polys.append((depth, scr,
                          tuple(min(255, int(v * s)) for v in c)))
    for kind in kinds:
        for (x0, y0, z0, x1, y1, z1), c in parts[kind]:
            e = {"from": [x0, y0, z0], "to": [x1, y1, z1]}
            for face in SHADE:
                pts = [project(p) for p in corners(e, face)]
                depth = sum(p[2] for p in pts) / 4
                scr = [(cx + p[0] * scale, cy - p[1] * scale)
                       for p in pts]
                s = SHADE[face]
                polys.append((depth, scr,
                              tuple(min(255, int(v * s)) for v in c)))
    for _, scr, col in sorted(polys, key=lambda p: p[0]):
        d.polygon(scr, fill=col, outline=(10, 12, 14))

# --- compose ---
W, H = 1280, 760
img = Image.new("RGB", (W, H), (10, 14, 18))
d = ImageDraw.Draw(img)
d.rectangle([0, 0, W, 84], fill=(8, 10, 12))
d.text((28, 14), "カスタマイズ配置をスケッチ通り＋装着で銃が装飾される（fix272）",
       font=font(29, True), fill=(255, 255, 255))
d.text((28, 54), "真ん中に銃専用ウィンドウ（3D）／周りにアタッチメント枠／下にインベントリ",
       font=font(19), fill=(159, 180, 192))

S = 2
ox, oy = 36, 104
def R(x, y, w, h, **kw):
    d.rectangle([ox + x * S, oy + y * S, ox + (x + w) * S,
                 oy + (y + h) * S], **kw)
def T(x, y, text, size=15, fill=(242, 247, 250), bold=False,
      anchor=None):
    d.text((ox + x * S, oy + y * S), text, font=font(size, bold),
           fill=fill, anchor=anchor)

R(0, 0, 380, 276, fill=(16, 22, 28), outline=(53, 182, 242), width=2)
R(52, 5, 276, 16, fill=(30, 155, 216))
T(190, 6, "CUSTOMIZE GUI", 17, (255, 255, 255), True, "ma")
T(14, 26, "ヘカートⅡ  強化 +0/+10", 14)
note = "耐久 1024/1024  付け替え自由"
T(366, 26, note, 14, (159, 180, 192), anchor="ra")
# gun window
R(104, 48, 172, 96, fill=(10, 16, 22), outline=(53, 182, 242), width=2)
for gx in range(125, 276, 21):
    d.line([(ox + gx * S, oy + 50 * S), (ox + gx * S, oy + 142 * S)],
           fill=(24, 40, 50))
T(109, 52, "GUN / 銃", 13, (159, 180, 192))
FULL = ["variable_scope", "suppressor", "bipod",
        "extended_magazine", "tactical_stock"]
draw_gun(d, ox + 190 * S, oy + 94 * S, 104 * S, FULL)
T(190, 132, "対物ライフル（AMR） 威力 26.0 弾倉 5/5", 14,
  anchor="ma")
# slots around the window
slots = [("SIGHTS", "照準器", 182, 26), ("BARREL", "銃口", 316, 88),
         ("UNDER 下部", None, 238, 146), ("BULLET", "マガジン", 48, 108),
         ("STOCK", "ストック", 48, 62)]
for en, jp, sx, sy in slots:
    R(sx - 5, sy - 5, 26, 26, fill=(20, 29, 36),
      outline=(53, 182, 242), width=2)
    if en == "SIGHTS":
        T(sx - 10, sy + 1, en, 14, bold=True, anchor="ra")
        T(sx - 10, sy + 11, jp, 13, (159, 180, 192), anchor="ra")
    elif jp is None:
        T(sx + 8, sy + 20, en, 14, anchor="ma")
    elif en == "BULLET":
        T(sx + 8, sy + 20, en, 14, bold=True, anchor="ma")
        T(sx + 8, sy + 29, jp, 13, (159, 180, 192), anchor="ma")
    else:
        ly = sy - 26 if en == "STOCK" else sy - 20
        T(sx + 8, ly, en, 14, bold=True, anchor="ma")
        T(sx + 8, ly + 9, jp, 13, (159, 180, 192), anchor="ma")
# buttons + inventory strip
R(14, 148, 96, 18, fill=(30, 127, 184), outline=(53, 182, 242))
T(62, 151, "[ 強化 +1 : 10cr ]", 14, anchor="ma")
R(270, 148, 96, 18, fill=(26, 33, 40), outline=(53, 80, 94))
T(318, 151, "[ 修理 ]", 14, anchor="ma")
T(102, 164, "インベントリ", 13, (159, 180, 192))
R(100, 174, 180, 90, fill=(26, 33, 40), outline=(53, 80, 94), width=2)
for row in range(3):
    for col in range(9):
        R(109 + col * 18, 178 + row * 18, 16, 16,
          fill=(20, 26, 32), outline=(53, 80, 94))
for col in range(9):
    R(109 + col * 18, 236, 16, 16, fill=(20, 26, 32),
      outline=(53, 80, 94))

# right column: before / after + kind variants
rx = 830
d.text((rx, 104), "装着すると銃に部品が付く／外すと消える",
       font=font(21, True), fill=(255, 215, 94))
for i, (label, kinds) in enumerate([
        ("未装着", []),
        ("スコープ／サプレッサー／バイポッド／拡張マガジン／ストック",
         FULL),
        ("ドット／コンペンセーター／グリップ／クイックマガジン／軽量ストック",
         ["red_dot_sight", "compensator", "vertical_grip",
          "quickdraw_magazine", "lightweight_stock"])]):
    cy = 210 + i * 185
    d.rectangle([rx, cy - 72, rx + 414, cy + 72],
                fill=(10, 16, 22), outline=(53, 182, 242), width=2)
    draw_gun(d, rx + 207, cy - 6, 255, kinds)
    d.text((rx + 8, cy + 50), label, font=font(15),
           fill=(159, 180, 192))

out = ROOT / "preview_fix272_customize_layout.png"
img.save(out)
print(out)
