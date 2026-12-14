#!/usr/bin/env python3
"""fix463: material scythes hold = plan C (shaft upright, blade overhead).

User chose plan C from preview_scythe_float_fix.png (mock: mirrored
texture rotated 10 deg CCW, grip pinned to hand).

Empirical correction: fix456 plan B (z=-30 TP) rendered in-game
(screenshot image-0bd1e7b5.png) hanging down-left, opposite of the
mock, because the mirrored plane (y=90) flips the in-plane rotation
sense on screen. Rotating z by about +120 from fix456 brings the
shaft upright with the blade overhead as in the C mock:
TP z=-30 -> 90, FP z=-15 -> 100 (left hand mirrored signs).
Grip point (texture (7,59)/64) is solved onto the vanilla hoe grip
target per hand, same as fix456. Scale 0.85/0.68, textures, icons
unchanged. Material scythes x6 only (iron_scythe/silvary/variable
sickle untouched). Idempotent; asserts wiring.
"""
import json
import math
import pathlib

from PIL import Image, ImageDraw, ImageFont, ImageOps

ROOT = pathlib.Path(__file__).resolve().parent.parent
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MEDIA = ROOT.parent / "user/media_library/image"


def rot_matrix(rx, ry, rz):
    ax, ay, az = [math.radians(a) for a in (rx, ry, rz)]
    Rx = [[1, 0, 0], [0, math.cos(ax), -math.sin(ax)],
          [0, math.sin(ax), math.cos(ax)]]
    Ry = [[math.cos(ay), 0, math.sin(ay)], [0, 1, 0],
          [-math.sin(ay), 0, math.cos(ay)]]
    Rz = [[math.cos(az), -math.sin(az), 0],
          [math.sin(az), math.cos(az), 0], [0, 0, 1]]

    def mul(A, B):
        return [[sum(A[i][k] * B[k][j] for k in range(3))
                 for j in range(3)] for i in range(3)]

    return mul(Rz, mul(Ry, Rx))


def mv(A, v):
    return [sum(A[i][k] * v[k] for k in range(3)) for i in range(3)]


def hand_pos(rot, trans, scale, grip):
    v = [grip[0] - 8, grip[1] - 8, 0.0]
    r = mv(rot_matrix(*rot), [scale * x for x in v])
    return [trans[i] + r[i] for i in range(3)]


def solve_trans(rot, scale, grip, target):
    v = [grip[0] - 8, grip[1] - 8, 0.0]
    r = mv(rot_matrix(*rot), [scale * x for x in v])
    return [round(target[i] - r[i], 3) for i in range(3)]


SCYTHES = ["wooden", "stone", "vanilla_iron", "golden", "diamond",
           "netherite"]
GRIP = (1.75, 1.25)  # texture (7,59)/64
VANILLA = {
    "thirdperson_righthand": ([0, -90, 55], [0, 4, 0.5], 0.85),
    "thirdperson_lefthand": ([0, 90, -55], [0, 4, 0.5], 0.85),
    "firstperson_righthand": ([0, -90, 25], [1.13, 3.2, 1.13], 0.68),
    "firstperson_lefthand": ([0, 90, -25], [1.13, 3.2, 1.13], 0.68),
}
ROT = {  # plan C, empirical flip correction (see docstring)
    "thirdperson_righthand": [0, 90, 90],
    "thirdperson_lefthand": [0, -90, -90],
    "firstperson_righthand": [0, 90, 100],
    "firstperson_lefthand": [0, -90, -100],
}
display = {}
for ctx, (vrot, vtrans, scale) in VANILLA.items():
    target = hand_pos(vrot, vtrans, scale, (3, 3))
    trans = solve_trans(ROT[ctx], scale, GRIP, target)
    display[ctx] = {"rotation": ROT[ctx], "translation": trans,
                    "scale": [scale] * 3}
    got = hand_pos(ROT[ctx], trans, scale, GRIP)
    assert all(abs(got[i] - target[i]) < 0.01 for i in range(3)), ctx

changed = []
for name in SCYTHES:
    path = MODELS / f"{name}_scythe.json"
    model = json.loads(path.read_text())
    old = model.get("display", {})
    merged = dict(old)
    merged.update(display)
    for ctx in ("gui", "ground", "fixed"):
        assert merged.get(ctx) == old.get(ctx), (name, ctx)
    assert model["textures"]["layer0"] == f"saomod:item/{name}_scythe"
    if merged != old:
        model["display"] = merged
        path.write_text(json.dumps(model, indent=2) + "\n")
        changed.append(name)

for name in SCYTHES:
    m = json.loads((MODELS / f"{name}_scythe.json").read_text())
    assert m["display"]["thirdperson_righthand"]["rotation"] == [0, 90, 90]
    assert m["display"]["thirdperson_lefthand"]["rotation"] == [0, -90, -90]
    assert m["display"]["firstperson_righthand"]["rotation"] == [0, 90, 100]
    assert m["display"]["thirdperson_righthand"]["scale"] == [0.85] * 3
    assert m["display"]["firstperson_righthand"]["scale"] == [0.68] * 3

# --- preview: current screenshot vs plan C mock (grip pinned) ---
CROP = (40, 20, 386, 307)
PANEL_W = 480
SCALE = PANEL_W / (CROP[2] - CROP[0])
PANEL_H = round((CROP[3] - CROP[1]) * SCALE)
HEAD = 64
HAND = ((192 - CROP[0]) * SCALE, (152 - CROP[1]) * SCALE)


def panel(im):
    return im.crop(CROP).resize((PANEL_W, PANEL_H), Image.NEAREST)


src = Image.open(MEDIA / "image-0bd1e7b5.png").convert("RGB")
panels = [("現状：鎌が浮いて下に垂れてる", panel(src))]
base = src.copy()
ImageDraw.Draw(base).rectangle([130, 150, 199, 237], fill=(96, 20, 17))
base = panel(base).convert("RGBA")
tex = ImageOps.mirror(
    Image.open(TEX / "wooden_scythe.png").convert("RGBA"))
size = 175
tex = tex.resize((size, size), Image.NEAREST)
gx, gy = 57 / 64 * size, 59 / 64 * size
angle = 10  # plan C mock
rot = tex.rotate(angle, expand=True, resample=Image.NEAREST)
a = math.radians(angle)
cx = cy = (size - 1) / 2


def xf(x, y):
    dx, dy = x - cx, y - cy
    return (cx + dx * math.cos(a) + dy * math.sin(a),
            cy - dx * math.sin(a) + dy * math.cos(a))


rx, ry = xf(gx, gy)
pts = [xf(x, y) for x, y in [(0, 0), (size - 1, 0),
                             (0, size - 1), (size - 1, size - 1)]]
ox, oy = -min(p[0] for p in pts), -min(p[1] for p in pts)
base.alpha_composite(rot, (round(HAND[0] - rx - ox),
                           round(HAND[1] - ry - oy)))
d = ImageDraw.Draw(base)
d.ellipse([HAND[0] - 8, HAND[1] - 8, HAND[0] + 8, HAND[1] + 8],
          outline=(255, 80, 80), width=3)
panels.append(("C案実装：柄は立て気味、刃は頭上", base.convert("RGB")))

W, H = PANEL_W * 2, HEAD + PANEL_H + 56
out_img = Image.new("RGB", (W, H), (30, 32, 42))
draw = ImageDraw.Draw(out_img)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 27)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 23)
draw.text((24, 14), "fix463 鎌C案（実装済み・実機未確認）",
          fill=(255, 255, 255), font=font)
for i, (label, im) in enumerate(panels):
    x = i * PANEL_W
    out_img.paste(im, (x, HEAD))
    draw.rectangle([x, HEAD, x + PANEL_W - 1, HEAD + PANEL_H - 1],
                   outline=(90, 95, 115), width=2)
    draw.text((x + 14, HEAD + PANEL_H + 12), label,
              fill=(255, 220, 130), font=small)
out = ROOT / "preview_fix463_scythe_c.png"
out_img.save(out)
print("changed", changed)
print("tp R", display["thirdperson_righthand"])
print("fp R", display["firstperson_righthand"])
print("wrote", out)
