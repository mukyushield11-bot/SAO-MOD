#!/usr/bin/env python3
"""fix456: material scythes hold = plan B, daggers smaller than plan A.

User (2026-12-15): scythe preview plan B (shaft diagonal up-out,
blade high and hanging down), dagger plan A (scale 0.85) but even
smaller.

Scythe (material x6 only; iron_scythe has a different texture
orientation, silvary/variable sickle untouched): the texture is
shown mirrored (y rotation flipped vs vanilla handheld) so the
blade curves down at the far end, in-plane rotation z=-30 third
person (plan B mock: mirrored texture rotated 30 deg CCW) and
z=-15 first person. Translations are solved so the grip point
(texture (7,59)/64 -> model (1.75,1.25)) lands exactly where the
vanilla hoe grip (model (3,3)) lands, per hand. Scale unchanged
(0.85 / 0.68), textures untouched, inventory icon unchanged
(no gui/ground/fixed keys touched).

Dagger: third-person scale 0.65 / first-person 0.52 (plan A was
0.85/0.68), grip kept on the same hand point as before via the
fix106 hand-point formula. Applied to material daggers x6, SAO
dagger/knife base models x8 and their held models x7, and
mate_chopper held growth stages (same shrink ratio, growth
preserved: 0.65 -> 1.06). Throwing daggers untouched.

Idempotent: display values are absolute, re-running is a no-op.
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
    """Grip position in hand space (model units)."""
    v = [grip[0] - 8, grip[1] - 8, 0.0]
    r = mv(rot_matrix(*rot), [scale * x for x in v])
    return [trans[i] + r[i] for i in range(3)]


def solve_trans(rot, scale, grip, target):
    v = [grip[0] - 8, grip[1] - 8, 0.0]
    r = mv(rot_matrix(*rot), [scale * x for x in v])
    return [round(target[i] - r[i], 3) for i in range(3)]


def entry(rot, trans, scale):
    return {"rotation": list(rot), "translation": list(trans),
            "scale": [scale] * 3}


# --- scythe plan B -------------------------------------------------
SCYTHES = ["wooden", "stone", "vanilla_iron", "golden", "diamond",
           "netherite"]
SCYTHE_GRIP = (1.75, 1.25)          # texture (7,59)/64
VANILLA = {  # item/handheld, grip model (3,3)
    "thirdperson_righthand": ([0, -90, 55], [0, 4, 0.5], 0.85),
    "thirdperson_lefthand": ([0, 90, -55], [0, 4, 0.5], 0.85),
    "firstperson_righthand": ([0, -90, 25], [1.13, 3.2, 1.13], 0.68),
    "firstperson_lefthand": ([0, 90, -25], [1.13, 3.2, 1.13], 0.68),
}
SCYTHE_ROT = {  # mirrored (y flipped), plan B in-plane angle
    "thirdperson_righthand": [0, 90, -30],
    "thirdperson_lefthand": [0, -90, 30],
    "firstperson_righthand": [0, 90, -15],
    "firstperson_lefthand": [0, -90, 15],
}
scythe_display = {}
for ctx, (vrot, vtrans, scale) in VANILLA.items():
    target = hand_pos(vrot, vtrans, scale, (3, 3))
    rot = SCYTHE_ROT[ctx]
    trans = solve_trans(rot, scale, SCYTHE_GRIP, target)
    scythe_display[ctx] = entry(rot, trans, scale)
    # grip lands on the vanilla hoe grip point
    got = hand_pos(rot, trans, scale, SCYTHE_GRIP)
    assert all(abs(got[i] - target[i]) < 0.01 for i in range(3)), ctx

# --- dagger smaller than plan A ------------------------------------
# fix106 hand point: shinki grip (6,5.2) with REF transforms.
REF = {"tp": ([0, -90, 55], [-0.953, 4.667, 1.331], 2.215),
       "fp": ([0, -90, 25], [0.753, 4.009, 1.768], 1.119)}
HAND = {ctx: hand_pos(rot, trans, s, (6, 5.2))
        for ctx, (rot, trans, s) in REF.items()}
DAGGER_TP, DAGGER_FP = 0.65, 0.52   # plan A was 0.85 / 0.68


def dagger_display(grip, tp_s=DAGGER_TP, fp_s=DAGGER_FP):
    out = {}
    for ctx, s, names in (
            ("tp", tp_s, ("thirdperson_righthand",
                          "thirdperson_lefthand")),
            ("fp", fp_s, ("firstperson_righthand",
                          "firstperson_lefthand"))):
        rot = REF[ctx][0]
        trans = solve_trans(rot, s, grip, HAND[ctx])
        out[names[0]] = entry(rot, trans, s)
        out[names[1]] = entry([rot[0], -rot[1], -rot[2]], trans, s)
        got = hand_pos(rot, trans, s, grip)
        assert all(abs(got[i] - HAND[ctx][i]) < 0.01 for i in range(3))
    return out


# grip points solved from the pre-fix456 translations (hand point
# invariant), so shrinking does not move the grip in the hand.
MATERIAL_DAGGERS = ["wooden", "stone", "iron", "golden", "diamond",
                    "netherite"]
SAO_DAGGERS = ["table_knife", "nam_dagger", "dirk_of_agony",
               "ebon_dagger", "mate_chopper", "sword_breaker",
               "kitchen_knife", "incisive_kitchen_knife"]
MATE_OLD_TP = [1.327, 1.446, 1.566, 1.685, 1.805, 1.924, 2.044, 2.163]
MATE_OLD_FP = [1.062, 1.158, 1.253, 1.349, 1.444, 1.540, 1.635, 1.731]

jobs = {}  # model name -> display dict (hand contexts only)
for name in SCYTHES:
    jobs[f"{name}_scythe"] = scythe_display
for name in MATERIAL_DAGGERS:
    jobs[f"{name}_dagger"] = dagger_display((2.875, 3.125))
for name in SAO_DAGGERS:
    jobs[name] = dagger_display((2.625, 2.875))
    if name != "mate_chopper":
        jobs[f"{name}_held"] = dagger_display((3.488, 3.487))
for i, (otp, ofp) in enumerate(zip(MATE_OLD_TP, MATE_OLD_FP)):
    suffix = "" if i == 0 else f"_g{i}"
    jobs[f"mate_chopper_held{suffix}"] = dagger_display(
        (1.985, 4.813),
        round(otp * DAGGER_TP / MATE_OLD_TP[0], 3),
        round(ofp * DAGGER_FP / MATE_OLD_FP[0], 3))

changed = []
for name, display in sorted(jobs.items()):
    path = MODELS / f"{name}.json"
    model = json.loads(path.read_text())
    old = model.get("display", {})
    merged = dict(old)
    merged.update(display)
    # gui/ground/fixed (icon) must not change
    for ctx in ("gui", "ground", "fixed"):
        assert merged.get(ctx) == old.get(ctx), (name, ctx)
    if merged != old:
        model["display"] = merged
        path.write_text(json.dumps(model, indent=2) + "\n")
        changed.append(name)

# --- wiring asserts -------------------------------------------------
for name in SCYTHES:
    m = json.loads((MODELS / f"{name}_scythe.json").read_text())
    assert m["display"]["thirdperson_righthand"]["rotation"] == [0, 90, -30]
    assert m["display"]["thirdperson_righthand"]["scale"] == [0.85] * 3
    assert m["textures"]["layer0"] == f"saomod:item/{name}_scythe"
for name in MATERIAL_DAGGERS:
    m = json.loads((MODELS / f"{name}_dagger.json").read_text())
    assert m["display"]["thirdperson_righthand"]["scale"] == [0.65] * 3
    assert m["display"]["firstperson_righthand"]["scale"] == [0.52] * 3
mate = [json.loads((MODELS / f"mate_chopper_held{s}.json").read_text())
        ["display"]["thirdperson_righthand"]["scale"][0]
        for s in [""] + [f"_g{i}" for i in range(1, 8)]]
assert mate == sorted(mate) and mate[0] == 0.65 and mate[-1] < 1.1, mate

# --- preview ---------------------------------------------------------
PANEL_W, PANEL_H, HEAD = 480, 560, 64
SCALE = 2.8
CROP = (20, 8, 20 + 171, 8 + 200)
HAND_PX = ((102 - CROP[0]) * SCALE, (110 - CROP[1]) * SCALE)


def panel(path):
    im = Image.open(path).convert("RGB").crop(CROP)
    return im.resize((PANEL_W, PANEL_H), Image.NEAREST)


def hoe_base():
    im = Image.open(MEDIA / "image-85fd3572.png").convert("RGB")
    clone = im.crop((24, 94, 62, 128))
    im.paste(clone, (62, 94))
    return im.crop(CROP).resize((PANEL_W, PANEL_H), Image.NEAREST)


def overlay(base, tex_name, mirror, angle, size, grip64):
    tex = Image.open(TEX / tex_name).convert("RGBA")
    if mirror:
        tex = ImageOps.mirror(tex)
        grip64 = (64 - grip64[0], grip64[1])
    tex = tex.resize((size, size), Image.NEAREST)
    gx, gy = grip64[0] / 64 * size, grip64[1] / 64 * size
    rot = tex.rotate(angle, expand=True, resample=Image.NEAREST)
    a = math.radians(angle)
    cx, cy = (size - 1) / 2, (size - 1) / 2
    dx, dy = gx - cx, gy - cy
    rx = cx + dx * math.cos(a) + dy * math.sin(a)
    ry = cy - dx * math.sin(a) + dy * math.cos(a)
    pts = []
    for x, y in [(0, 0), (size - 1, 0), (0, size - 1),
                 (size - 1, size - 1)]:
        dx, dy = x - cx, y - cy
        pts.append((cx + dx * math.cos(a) + dy * math.sin(a),
                    cy - dx * math.sin(a) + dy * math.cos(a)))
    ox, oy = -min(p[0] for p in pts), -min(p[1] for p in pts)
    base.alpha_composite(rot, (round(HAND_PX[0] - rx - ox),
                               round(HAND_PX[1] - ry - oy)))
    d = ImageDraw.Draw(base)
    d.ellipse([HAND_PX[0] - 7, HAND_PX[1] - 7,
               HAND_PX[0] + 7, HAND_PX[1] + 7],
              outline=(255, 80, 80), width=3)
    return base


panels = [("現状：鎌が手から離れて浮いてる",
           panel(MEDIA / "image-dd840e51.png"))]
b = hoe_base().convert("RGBA")
# plan B implemented: mirrored, in-plane -30 (PIL CCW +30)
panels.append(("鎌B案：柄は斜め上、刃は高く下向き",
               overlay(b, "diamond_scythe.png", True, 30, 192,
                       (7, 59)).convert("RGB")))
panels.append(("現状：ダガー巨大 (scale 2.0)",
               panel(MEDIA / "image-dbc1d198.png")))
b = hoe_base().convert("RGBA")
# dagger scale 0.65 vs plan A 0.85: 192 * 0.65/0.85 ~ 147px mock,
# texture diagonal rotated to sword-like in-plane -55 (PIL CCW +55
# is wrong way; sword display z=55 = screen clockwise = PIL -55)
panels.append(("ダガー：A(0.85)より小さい 0.65",
               overlay(b, "wooden_dagger.png", False, -55, 147,
                       (11.5, 51.5)).convert("RGB")))

W, H = PANEL_W * 4, HEAD + PANEL_H + 56
out_img = Image.new("RGB", (W, H), (30, 32, 42))
draw = ImageDraw.Draw(out_img)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 27)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 23)
draw.text((24, 14), "fix456 鎌B案＋ダガー小さめ（実装済み）",
          fill=(255, 255, 255), font=font)
for i, (label, im) in enumerate(panels):
    x = i * PANEL_W
    out_img.paste(im, (x, HEAD))
    draw.rectangle([x, HEAD, x + PANEL_W - 1, HEAD + PANEL_H - 1],
                   outline=(90, 95, 115), width=2)
    draw.text((x + 14, HEAD + PANEL_H + 12), label,
              fill=(255, 220, 130), font=small)
out = ROOT / "preview_fix456_scythe_dagger_hold.png"
out_img.save(out)
print("changed", len(changed), changed)
print("scythe tp R", scythe_display["thirdperson_righthand"])
print("dagger tp scale", DAGGER_TP, "mate growth", mate)
print("wrote", out)
