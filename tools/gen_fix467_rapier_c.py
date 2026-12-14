#!/usr/bin/env python3
"""fix467: rapier third-person size = plan C (scale 0.70).

User picked C from preview_rapier_size.png (screenshot
image-5c4506cf.png: blade spans about a body height).
Third-person only, both hands: 13 SAO rapiers 1.28 -> 0.70
(55% of current); lambent_light shrinks by the same ratio
1.993 -> 1.09, as stated in the preview.  Translation is
re-solved so each model's grip point stays on the exact hand
point it occupies now (grip pinned, as in the preview mock);
rotation unchanged.  First-person D1 (fix458), gui/ground/
fixed, elements, UVs and textures are untouched.  Radiant
Light / Silvary Eternity (concept weapons) are not touched.
Idempotent: display values are absolute; the grip target is
derived from the pre-fix467 values on first run and asserted
against the known hand point afterwards.
"""
import copy
import json
import math
import pathlib

from PIL import Image, ImageDraw, ImageFont, ImageOps

ROOT = pathlib.Path(__file__).resolve().parent.parent
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"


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


def hand_pos(rot, trans, scale, point):
    v = [scale * (point[0] - 8), scale * (point[1] - 8), 0.0]
    R = rot_matrix(*rot)
    r = [sum(R[i][k] * v[k] for k in range(3)) for i in range(3)]
    return [trans[i] + r[i] for i in range(3)]


def solve_trans(rot, scale, grip, target):
    v = [scale * (grip[0] - 8), scale * (grip[1] - 8), 0.0]
    R = rot_matrix(*rot)
    r = [sum(R[i][k] * v[k] for k in range(3)) for i in range(3)]
    return [round(target[i] - r[i], 3) for i in range(3)]


RAPIERS13 = ["plain_rapier", "iron_rapier", "steel_rapier",
             "guards_rapier", "wind_fleuret", "taran_village_rapier",
             "chivalric_rapier", "wintry_stroke", "wooden_rapier",
             "stone_rapier", "vanilla_iron_rapier", "diamond_rapier",
             "netherite_rapier"]
# grip in model coords, as measured in fix458; old/new TP scale;
# grip hand point under the old transform (asserted, so re-runs
# after the edit still pin the same point)
JOBS = {name: {"grip": (2.6, 2.8), "old": 1.28, "new": 0.70,
               "target": [3.985, 1.209, -3.181]}
        for name in RAPIERS13}
JOBS["lambent_light"] = {"grip": (5.3, 5.06), "old": 1.993,
                         "new": 1.09,
                         "target": [4.356, 0.949, -4.494]}
ROT_R = [0, -90, 55]
ROT_L = [0, 90, -55]

changed = []
for name, job in sorted(JOBS.items()):
    path = MODELS / f"{name}_held.json"
    model = json.loads(path.read_text())
    before = copy.deepcopy(model)
    tp_r = model["display"]["thirdperson_righthand"]
    assert tp_r["rotation"] == ROT_R, (name, tp_r)
    assert model["display"]["thirdperson_lefthand"]["rotation"] == ROT_L
    cur = tp_r["scale"][0]
    assert cur in (job["old"], job["new"]), (name, cur)
    if cur == job["old"]:
        # grip hand point must match the recorded target
        gp = hand_pos(ROT_R, tp_r["translation"], cur, job["grip"])
        assert all(abs(gp[i] - job["target"][i]) < 0.01
                   for i in range(3)), (name, gp)
    trans = solve_trans(ROT_R, job["new"], job["grip"], job["target"])
    for ctx, rot in (("thirdperson_righthand", ROT_R),
                     ("thirdperson_lefthand", ROT_L)):
        model["display"][ctx] = {"rotation": rot, "translation": trans,
                                 "scale": [job["new"]] * 3}
    # only the two third-person entries may differ
    check = copy.deepcopy(model)
    check["display"] = before["display"]
    assert check == before, name
    for ctx in ("firstperson_righthand", "firstperson_lefthand",
                "gui", "ground", "fixed"):
        assert model["display"].get(ctx) == before["display"].get(ctx), \
            (name, ctx)
    gp = hand_pos(ROT_R, trans, job["new"], job["grip"])
    assert all(abs(gp[i] - job["target"][i]) < 0.01 for i in range(3)), name
    if model != before:
        path.write_text(json.dumps(model, indent=2) + "\n")
        changed.append(name)
print("changed:", changed)

# wiring asserts on the landed files
for name, job in sorted(JOBS.items()):
    m = json.loads((MODELS / f"{name}_held.json").read_text())
    for ctx in ("thirdperson_righthand", "thirdperson_lefthand"):
        assert m["display"][ctx]["scale"] == [job["new"]] * 3, (name, ctx)
    assert m["textures"]["all"] == f"saomod:item/{name}_held"

# --- preview: before/after mock, same style as the size preview ---
PW, PH, HEAD = 500, 520, 78
HAND = (PW // 2 + 24, HEAD + 250)


def font(size):
    return ImageFont.truetype(FONT, size)


def character(d):
    cx = PW // 2 + 70
    d.rectangle([cx - 42, HEAD + 330, cx - 4, HEAD + 470], fill=(70, 74, 96))
    d.rectangle([cx + 4, HEAD + 330, cx + 42, HEAD + 470], fill=(60, 64, 84))
    d.rectangle([cx - 48, HEAD + 190, cx + 48, HEAD + 335], fill=(44, 46, 54))
    d.rectangle([cx - 48, HEAD + 190, cx + 48, HEAD + 215],
                fill=(210, 210, 215))
    d.rectangle([cx - 78, HEAD + 195, cx - 50, HEAD + 330], fill=(52, 54, 62))
    d.rectangle([cx + 50, HEAD + 195, cx + 78, HEAD + 330], fill=(52, 54, 62))
    d.rectangle([cx - 78, HEAD + 300, cx - 50, HEAD + 335],
                fill=(232, 190, 160))
    d.rectangle([cx + 50, HEAD + 300, cx + 78, HEAD + 335],
                fill=(232, 190, 160))
    d.rectangle([cx - 46, HEAD + 96, cx + 46, HEAD + 188],
                fill=(232, 190, 160))
    d.rectangle([cx - 46, HEAD + 96, cx + 46, HEAD + 122], fill=(90, 70, 60))
    d.rectangle([cx - 28, HEAD + 140, cx - 12, HEAD + 154], fill=(40, 40, 48))
    d.rectangle([cx + 12, HEAD + 140, cx + 28, HEAD + 154], fill=(40, 40, 48))


def rapier(scale):
    size = round(scale * 230)
    tex = Image.open(TEX / "plain_rapier_held.png").convert("RGBA")
    tex = ImageOps.mirror(tex).resize((size, size), Image.NEAREST)
    grip = (size * 52 / 64, size * 52 / 64)
    rot = tex.rotate(32, expand=True, resample=Image.NEAREST)
    a = math.radians(32)
    dx, dy = grip[0] - size / 2, grip[1] - size / 2
    gx = rot.width / 2 + dx * math.cos(a) + dy * math.sin(a)
    gy = rot.height / 2 - dx * math.sin(a) + dy * math.cos(a)
    return rot, gx, gy


def panel(label, sub, scale):
    im = Image.new("RGB", (PW, PH + HEAD), (32, 40, 42))
    d = ImageDraw.Draw(im)
    d.rectangle([0, HEAD + 470, PW, PH + HEAD], fill=(88, 84, 78))
    character(d)
    r, gx, gy = rapier(scale)
    im.paste(r, (round(HAND[0] - gx), round(HAND[1] - gy)), r)
    d = ImageDraw.Draw(im)
    d.ellipse([HAND[0] - 7, HAND[1] - 7, HAND[0] + 7, HAND[1] + 7],
              outline=(255, 80, 80), width=3)
    d.rectangle([0, 0, PW, HEAD], fill=(24, 24, 28))
    d.text((16, 8), label, font=font(27), fill=(255, 255, 255))
    d.text((16, 44), sub, font=font(18), fill=(190, 200, 215))
    return im


panels = [
    panel("現行（変更前）", "scale 1.28（ランベント 1.99）", 1.28),
    panel("fix467 C案", "scale 0.70・現行の55%（ランベント 1.09）", 0.70),
]
out = Image.new("RGB", (PW * 2, PH + HEAD), (0, 0, 0))
for i, p in enumerate(panels):
    out.paste(p, (PW * i, 0))
path = ROOT / "preview_fix467_rapier_c.png"
out.save(path)
print(path)
