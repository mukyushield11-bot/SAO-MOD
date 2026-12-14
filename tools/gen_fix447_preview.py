#!/usr/bin/env python3
"""fix447 preview: 素材鎌6種の剣先を逆向きに.

Screenshot (image-e7a83e2b.png): wooden scythe held with the blade
tip pointing UP. The material scythes had no display transform, so
they used vanilla item/handheld. fix447 adds display transforms
that rotate the item 180 degrees in its own plane (tip up -> tip
down) while keeping the grip point at the same hand-space position
(translation compensated). Textures are untouched (user-supplied).

Math: Minecraft ItemTransform applies T/16, then quaternion
rotationXYZ (JOML: Rz*Ry*Rx), then scale, then -0.5 centre offset.
An in-plane 180 flip is R_new = R_old * Rz(180). With x=0 euler
that equals euler (0, -y, z+180). Grip invariance then needs
T_new = T_old + 32 * scale * (R_old * grip_offset).
"""
import json
import math
import pathlib

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
SCYTHES = ["wooden", "stone", "vanilla_iron", "golden", "diamond",
           "netherite"]

# Vanilla item/handheld display (the "before" state).
VANILLA = {
    "thirdperson_righthand": ((0, -90, 55), (0, 4, 0.5), 0.85),
    "thirdperson_lefthand": ((0, 90, -55), (0, 4, 0.5), 0.85),
    "firstperson_righthand": ((0, -90, 25), (1.13, 3.2, 1.13), 0.68),
    "firstperson_lefthand": ((0, 90, -25), (1.13, 3.2, 1.13), 0.68),
}
# Grip point in model coords (0..16), handle end of the texture.
GRIP = (3.0, 3.0, 8.0)


def ry(a):
    a = math.radians(a)
    return [[math.cos(a), 0, math.sin(a)], [0, 1, 0],
            [-math.sin(a), 0, math.cos(a)]]


def rz(a):
    a = math.radians(a)
    return [[math.cos(a), -math.sin(a), 0],
            [math.sin(a), math.cos(a), 0], [0, 0, 1]]


def mul(A, B):
    return [[sum(A[i][k] * B[k][j] for k in range(3))
             for j in range(3)] for i in range(3)]


def mv(A, v):
    return [sum(A[i][k] * v[k] for k in range(3)) for i in range(3)]


def hand_pos(rot, trans, scale, point):
    """ItemTransform: T/16 + R * scale * (point/16 - 0.5)."""
    R = mul(rz(rot[2]), ry(rot[1]))
    o = [(point[i] / 16 - 0.5) * scale for i in range(3)]
    ro = mv(R, o)
    return [trans[i] / 16 + ro[i] for i in range(3)]


for name in SCYTHES:
    model = json.loads((MODELS / f"{name}_scythe.json").read_text())
    assert model["parent"] == "minecraft:item/handheld"
    assert model["textures"]["layer0"] == f"saomod:item/{name}_scythe"
    for ctx, (rot, trans, scale) in VANILLA.items():
        d = model["display"][ctx]
        # In-plane 180 flip: euler (0, -y, z+180 normalised).
        z2 = rot[2] + 180
        if z2 > 180:
            z2 -= 360
        assert d["rotation"] == [0, -rot[1], z2], (name, ctx, d)
        assert d["scale"] == [scale] * 3, (name, ctx, d)
        # Grip stays at the same hand-space position.
        before = hand_pos(rot, trans, scale, GRIP)
        after = hand_pos(d["rotation"], d["translation"], scale, GRIP)
        for i in range(3):
            assert abs(before[i] - after[i]) < 0.01, (name, ctx, i)
        # Blade tip (texture right-middle, model ~(15, 8)) moves to
        # the opposite side of the grip: tip direction reversed.
        tip = (15.0, 8.0, 8.0)
        tb = hand_pos(rot, trans, scale, tip)
        ta = hand_pos(d["rotation"], d["translation"], scale, tip)
        for i in range(3):
            assert abs((ta[i] - after[i]) + (tb[i] - before[i])) < 0.01

# --- preview image: before (tip up, as screenshot) / after (tip down)
W, H = 1100, 560
img = Image.new("RGB", (W, H), (32, 34, 44))
draw = ImageDraw.Draw(img)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 30)
    small = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 20)
except OSError:
    font = small = ImageFont.load_default()

draw.text((40, 24), "fix447 material scythes: blade tip reversed",
          fill=(255, 255, 255), font=font)

tex = Image.open(TEX / "wooden_scythe.png").convert("RGBA")
tex = tex.resize((320, 320), Image.NEAREST)
# Before: screenshot orientation = texture rotated 180 in plane
# (handle down-right, tip up). After: flip back (tip down).
before = tex.rotate(180)
for x, pic, label in [(90, before, "before: tip UP (screenshot)"),
                      (560, tex, "after: tip DOWN")]:
    img.paste(pic, (x, 90), pic)
    draw.text((x, 430), label, fill=(255, 220, 130), font=small)
    # grip marker: handle end
    gx, gy = (x + 320 - 15, 90 + 15) if pic is before else (x + 15, 90 + 305)
    draw.ellipse([gx - 9, gy - 9, gx + 9, gy + 9],
                 outline=(255, 90, 90), width=3)
draw.text((40, 490),
          "6 material scythes, display-only flip, grip position kept, "
          "textures untouched",
          fill=(190, 200, 215), font=small)
# small row of all six after-state icons
for i, name in enumerate(SCYTHES):
    t = Image.open(TEX / f"{name}_scythe.png").convert("RGBA")
    t = t.resize((64, 64), Image.NEAREST)
    img.paste(t, (920 + (i % 2) * 76, 90 + (i // 2) * 76), t)

out = ROOT / "preview_fix447_scythe_tip.png"
img.save(out)
print("wrote", out)
