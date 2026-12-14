#!/usr/bin/env python3
"""fix314 preview: customize equipment slot left of inventory +
3D gun drag-rotates a full 360 degrees. Asserts the wiring and
projects the real hecate_ii_3d.json elements at a dragged yaw.
Idempotent."""
import json, math, pathlib, re
from PIL import Image, ImageDraw, ImageFont
ROOT = pathlib.Path(__file__).resolve().parent.parent
screen = (ROOT/"src/main/java/com/example/saomod/client/GgoWorkbenchScreen.java").read_text()
menu = (ROOT/"src/main/java/com/example/saomod/menu/GgoWorkbenchMenu.java").read_text()
def const(src, name):
    return int(re.search(rf"{name} = (\d+);", src).group(1))
EQUIP_X, EQUIP_Y = const(menu, "EQUIP_X"), const(menu, "EQUIP_Y")
INV_X, INV_Y = const(menu, "INV_X"), const(menu, "INV_Y")
PANEL_X = const(screen, "EQUIP_PANEL_X"); PANEL_Y = const(screen, "EQUIP_PANEL_Y")
PANEL_W = const(screen, "EQUIP_PANEL_W"); PANEL_H = const(screen, "EQUIP_PANEL_H")
INV_FRAME_X = const(screen, "INV_FRAME_X"); INV_FRAME_Y = const(screen, "INV_FRAME_Y")
# equipment panel sits left of the inventory strip, same height
assert PANEL_X + PANEL_W < INV_FRAME_X, (PANEL_X, PANEL_W, INV_FRAME_X)
assert PANEL_Y == INV_FRAME_Y and PANEL_H == 90
assert PANEL_X < EQUIP_X < PANEL_X + PANEL_W
assert PANEL_Y < EQUIP_Y < PANEL_Y + PANEL_H
assert EQUIP_X + 16 < INV_X
# 360 drag rotation: yaw accumulates unclamped, pitch clamped,
# drag starts in the window and ends on release
assert "gunYaw += (float) (dragX * 0.9);" in screen
assert "Math.max(-55.0F, Math.min(55.0F" in screen
assert "gunDragging = true;" in screen and "gunDragging = false;" in screen
assert "mouseDragged" in screen and "ドラッグで回転" in screen
assert "左の装備枠に置く" in screen
# centre window no longer acts as the equipment slot
assert "whole gun window acts as the" not in screen

F = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
def font(n, b=False): return ImageFont.truetype(FB if b else F, n)
S = 2; W, H = 380*S, 306*S
img = Image.new("RGB", (W, H), (10, 14, 18)); d = ImageDraw.Draw(img)
def R(x, y, w, h, c, outline=None):
    d.rectangle([x*S, y*S, (x+w)*S-1, (y+h)*S-1], fill=c, outline=outline, width=S)
R(0, 0, 380, 276, (16, 22, 28), (53, 182, 242))
R(52, 5, 276, 16, (30, 155, 216))
d.text((190*S, 13*S), "CUSTOMIZE GUI", font=font(15, True),
       fill=(242, 247, 250), anchor="mm")
d.text((14*S, 26*S), "ヘカートⅡ", font=font(13), fill=(242, 247, 250))
d.text((366*S, 26*S), "耐久 1024/1024  付け替え自由", font=font(13),
       fill=(159, 180, 192), anchor="ra")
# gun window + grid (display only now)
R(104, 48, 172, 96, (10, 16, 22), (53, 80, 94))
for gx in range(125, 276, 21): d.line([gx*S, 50*S, gx*S, 142*S], fill=(20, 45, 60), width=S)
for gy in range(67, 144, 19): d.line([106*S, gy*S, 274*S, gy*S], fill=(20, 45, 60), width=S)
d.text((109*S, 52*S), "GUN / 銃", font=font(13), fill=(159, 180, 192))
d.text((272*S, 52*S), "ドラッグで回転", font=font(12),
       fill=(159, 180, 192), anchor="ra")
# project hecate 3d elements at a dragged yaw (back side showing)
model = json.loads((ROOT/"src/main/resources/assets/saomod/models/item/hecate_ii_3d.json").read_text())
tex = Image.open(ROOT/"src/main/resources/assets/saomod/textures/item/hecate_ii_3d.png").convert("RGBA")
def face_color(uv):
    x0, y0, x1, y1 = [int(v) for v in uv]
    px = [tex.getpixel((x, y)) for x in range(x0, max(x1, x0+1))
          for y in range(y0, max(y1, y0+1))]
    px = [p for p in px if p[3] > 40] or [(120, 120, 120, 255)]
    return tuple(sum(p[i] for p in px)//len(px) for i in range(3))
def corners(e, face):
    (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
    return {"south": [(x0,y0,z1),(x1,y0,z1),(x1,y1,z1),(x0,y1,z1)],
            "north": [(x1,y0,z0),(x0,y0,z0),(x0,y1,z0),(x1,y1,z0)],
            "east":  [(x1,y0,z1),(x1,y0,z0),(x1,y1,z0),(x1,y1,z1)],
            "west":  [(x0,y0,z0),(x0,y0,z1),(x0,y1,z1),(x0,y1,z0)],
            "up":    [(x0,y1,z1),(x1,y1,z1),(x1,y1,z0),(x0,y1,z0)]}[face]
YAW = -14 + 150  # dragged around: muzzle now points left
def project(pt):
    x, y, z = (pt[0]-8)/16, (pt[1]-8)/16, (pt[2]-8)/16
    r = math.radians(12); y, z = y*math.cos(r)-z*math.sin(r), y*math.sin(r)+z*math.cos(r)
    r = math.radians(YAW); x, z = x*math.cos(r)+z*math.sin(r), -x*math.sin(r)+z*math.cos(r)
    return ((190+x*104*0.95)*S, (94-y*104*0.95)*S, z)
faces = []
for e in model["elements"]:
    for face in ("south", "north", "east", "west", "up"):
        if face not in e["faces"]: continue
        pts = [project(p) for p in corners(e, face)]
        c = face_color(e["faces"][face]["uv"])
        faces.append((sum(p[2] for p in pts), [(p[0], p[1]) for p in pts], c))
for _, pts, c in sorted(faces): d.polygon(pts, fill=c, outline=(20, 24, 28))
d.text((190*S, 132*S), "対物ライフル 威力 39.0 弾倉 5/5", font=font(13),
       fill=(242, 247, 250), anchor="ma")
# rotation arrow around the window
d.arc([150*S, 58*S, 230*S, 82*S], start=200, end=340,
      fill=(53, 182, 242), width=2*S)
d.polygon([(228*S, 66*S), (238*S, 62*S), (232*S, 74*S)], fill=(53, 182, 242))
# attachment slots with X
slots = [(182,26,"SIGHTS 照準器"),(316,88,"BARREL 銃口"),(238,146,"UNDER 下部"),
         (48,108,"BULLET マガジン"),(48,62,"STOCK ストック")]
for x, y, label in slots:
    R(x-5, y-5, 26, 26, (20, 29, 36), (138, 165, 178))
    d.line([(x-2)*S,(y-2)*S,(x+18)*S,(y+18)*S], fill=(84,110,122), width=2*S)
    d.line([(x+18)*S,(y-2)*S,(x-2)*S,(y+18)*S], fill=(84,110,122), width=2*S)
    if label.startswith("SIGHTS"):
        d.text(((x-10)*S,(y+8)*S), label, font=font(12), fill=(242,247,250), anchor="rm")
    elif label.startswith("UNDER"):
        d.text(((x+8)*S,(y+20)*S), label, font=font(12), fill=(242,247,250), anchor="ma")
    else:
        d.text(((x+8)*S,(y-16)*S), label, font=font(12), fill=(242,247,250), anchor="ma")
# fix314: equipment panel left of the inventory
R(PANEL_X, PANEL_Y, PANEL_W, PANEL_H, (26, 33, 40), (53, 182, 242))
d.text(((PANEL_X+PANEL_W//2)*S, (PANEL_Y+6)*S), "装備", font=font(13, True),
       fill=(242, 247, 250), anchor="ma")
R(EQUIP_X-5, EQUIP_Y-5, 26, 26, (20, 29, 36), (53, 182, 242))
# mini gun icon inside the chip
cx, cy = EQUIP_X+8, EQUIP_Y+8
d.line([(cx-7)*S,(cy+3)*S,(cx+7)*S,(cy-3)*S], fill=(200,210,218), width=3*S)
d.line([(cx-1)*S,(cy+1)*S,(cx+1)*S,(cy+6)*S], fill=(200,210,218), width=2*S)
d.text(((PANEL_X+PANEL_W//2)*S, (EQUIP_Y+26)*S), "付け替え中", font=font(12),
       fill=(159, 180, 192), anchor="ma")
# inventory strip
R(INV_FRAME_X, INV_FRAME_Y, 180, 90, (26, 33, 40), (53, 80, 94))
d.text(((INV_FRAME_X+2)*S, (INV_FRAME_Y-10)*S), "インベントリ", font=font(13),
       fill=(159, 180, 192))
for row in range(3):
    for col in range(9): R(INV_X+col*18, INV_Y+row*18, 16, 16, (20,26,32), (53,80,94))
for col in range(9): R(INV_X+col*18, INV_Y+58, 16, 16, (20,26,32), (53,80,94))
d.text((190*S, 282*S),
       "fix314: 装備枠はインベントリの左／3Dモデルはドラッグで360度回転",
       font=font(15, True), fill=(242, 247, 250), anchor="ma")
out = ROOT/"preview_fix314_customize_equip_left.png"; img.save(out); print(out)
