#!/usr/bin/env python3
"""fix471: per-gun third-person size, plan B.

User picked B from preview_gun_per_gun_size.png: each gun gets its own
third-person display scale from its approximate real overall length
(stock extended), display length = min(0.25 + 0.75 * real_m, 1.60 m),
so MP5 68->76cm, M4A1 84->88cm, M16A2 100->100cm, Hecate II
138->128cm, PTRD-41 capped at 160cm.  Pistols (7) unchanged in
third person too, per user.  Only thirdperson_righthand/lefthand
scale + translation of the 60 non-pistol *_3d.json models change;
translation is re-solved so each model's grip point stays on the
exact hand point it occupies under fix470 (grip pinned, hold/pose
untouched - Arc Strike owns the hold).  First-person display,
gui/ground/fixed, rotation, elements, UVs and textures are
untouched; skin variants inherit display from the *_3d parent.
Idempotent: scale is absolute from length/extent, grip target is
derived from the fix470 values (FP scale = old TP scale,
translation [0, 3.5, -1]) and asserted after the edit.
"""
import copy
import json
import math
import pathlib
import re

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc"

# Approximate real overall length in cm, stock extended (same table as
# tools/gen_preview_gun_per_gun_size.py; fictional guns estimated).
LENGTH_CM = {
    "hk416c": 71, "hk416d": 90, "negev": 102, "strizh": 22,
    "m60e3": 108, "minimi": 104, "fn_mag": 126, "m240b": 124,
    "g36k": 86, "scar_l": 92, "hk21": 110, "msg90": 116,
    "xm8": 84, "mp7a1": 64, "hk53": 76, "k1": 84,
    "aks74u": 73, "ak47": 87, "vz61_skorpion": 52, "l86a2": 90,
    "colt_double_eagle": 22, "sks_carbine": 102, "uts15": 73,
    "savage_110ba": 120, "steyr_aug": 79, "sar21": 80, "gr9": 105,
    "fn_fal": 110, "m24": 109, "mg3": 122, "glock21": 20,
    "ksg": 66, "xm177e2": 76, "aks74": 93, "g3a3zf": 102,
    "type100_smg": 90, "lee_enfield_no4_mk1t": 113, "sig_sg550": 100,
    "m16a2": 100, "ar57": 84, "famas": 76, "five_seven": 21,
    "galil": 99, "ithaca_m37": 98, "ktr09": 94, "m107a1": 122,
    "m14_ebr": 94, "m40a3": 112, "m4a1": 84, "m870_breacher": 51,
    "mp5": 68, "mp_pistol": 20, "pkm": 119, "pp19_bison": 66,
    "ptrd1941": 202, "r93_tactical2": 115, "stm556": 84, "vss": 89,
    "p90": 50, "p90_llenn": 50, "mgl_140": 79, "type89_rifle": 92,
    "hk45": 20, "xdm": 20, "ac_556f": 84, "scar_h": 100,
    "hecate_ii": 138,
}
HANDGUNS = {"strizh", "colt_double_eagle", "glock21", "five_seven",
            "mp_pistol", "hk45", "xdm"}  # user: pistols unchanged
OLD_TRANS = [0, 3.5, -1.0]  # fix470 third-person translation, all guns
ROT = [0, 90, 0]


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


def hand_pos(trans, scale, grip):
    v = [scale * (grip[0] - 8), scale * (grip[1] - 8), 0.0]
    R = rot_matrix(*ROT)
    r = [sum(R[i][k] * v[k] for k in range(3)) for i in range(3)]
    return [trans[i] + r[i] for i in range(3)]


def solve_trans(scale, grip, target):
    v = [scale * (grip[0] - 8), scale * (grip[1] - 8), 0.0]
    R = rot_matrix(*ROT)
    r = [sum(R[i][k] * v[k] for k in range(3)) for i in range(3)]
    return [round(target[i] - r[i], 3) + 0.0 for i in range(3)]


# coverage against the registry, same as the preview
java = (ROOT / "src/main/java/com/example/saomod/ModGunItems.java").read_text()
registered = {i for i, cls in re.findall(
    r'gun\("([^"]+)",\s*(?:GunItem\.ActionType\.\w+,\s*)?GunItem\.GunClass\.(\w+)',
    java) if cls != "LIGHTBLADE"} | {"hecate_ii"}
assert registered == set(LENGTH_CM), (
    sorted(registered - set(LENGTH_CM)), sorted(set(LENGTH_CM) - registered))
assert len(LENGTH_CM) == 67 and len(HANDGUNS) == 7

changed, rows = [], {}
for gun_id in sorted(LENGTH_CM):
    path = MODELS / f"{gun_id}_3d.json"
    model = json.loads(path.read_text())
    before = copy.deepcopy(model)
    disp = model["display"]
    fp = disp["firstperson_righthand"]
    assert fp["rotation"] == ROT and disp["firstperson_lefthand"]["rotation"] == ROT
    old_scale = fp["scale"][0]  # fix470: TP scale == FP category scale
    els = model["elements"]
    extent_x = (max(max(e["from"][0], e["to"][0]) for e in els)
                - min(min(e["from"][0], e["to"][0]) for e in els))
    grip_el = [e for e in els if e.get("name") == "grip"]
    assert len(grip_el) == 1, gun_id
    grip = [(grip_el[0]["from"][i] + grip_el[0]["to"][i]) / 2 for i in range(2)]
    target = hand_pos(OLD_TRANS, old_scale, grip)

    if gun_id in HANDGUNS:
        # pistols: third person exactly as fix470, file untouched
        for ctx in ("thirdperson_righthand", "thirdperson_lefthand"):
            assert disp[ctx] == {"rotation": ROT, "translation": OLD_TRANS,
                                 "scale": [old_scale] * 3}, (gun_id, ctx)
        rows[gun_id] = (old_scale, old_scale, extent_x)
        continue

    display_m = min(0.25 + 0.75 * LENGTH_CM[gun_id] / 100, 1.60)  # plan B
    new_scale = round(display_m * 16 / extent_x, 4)
    trans = solve_trans(new_scale, grip, target)
    for ctx in ("thirdperson_righthand", "thirdperson_lefthand"):
        assert disp[ctx]["rotation"] == ROT, (gun_id, ctx)
        disp[ctx] = {"rotation": ROT, "translation": trans,
                     "scale": [new_scale] * 3}
    # only the two third-person entries may differ
    check = copy.deepcopy(model)
    check["display"]["thirdperson_righthand"] = \
        before["display"]["thirdperson_righthand"]
    check["display"]["thirdperson_lefthand"] = \
        before["display"]["thirdperson_lefthand"]
    assert check == before, gun_id
    gp = hand_pos(trans, new_scale, grip)
    assert all(abs(gp[i] - target[i]) < 0.01 for i in range(3)), (gun_id, gp)
    # skin variants inherit display from this parent
    skin = json.loads((MODELS / f"{gun_id}_3d_camo.json").read_text())
    assert skin["parent"] == f"saomod:item/{gun_id}_3d" and "display" not in skin
    rows[gun_id] = (old_scale, new_scale, extent_x)
    if model != before:
        path.write_text(json.dumps(model, indent=2) + "\n")
        changed.append(gun_id)

print(f"changed {len(changed)}: {changed}")

# wiring asserts on the landed files
for gun_id in sorted(LENGTH_CM):
    m = json.loads((MODELS / f"{gun_id}_3d.json").read_text())
    fp_s = m["display"]["firstperson_righthand"]["scale"][0]
    for ctx in ("thirdperson_righthand", "thirdperson_lefthand"):
        assert m["display"][ctx]["scale"] == [rows[gun_id][1]] * 3, (gun_id, ctx)
    if gun_id in HANDGUNS:
        assert rows[gun_id][1] == fp_s
    # displayed length ordering spot checks (plan B preview numbers)
for gun_id, cm in (("mp5", 76), ("m4a1", 88), ("m16a2", 100),
                   ("hecate_ii", 128), ("ptrd1941", 160)):
    old, new, ext = rows[gun_id]
    assert abs(new * ext / 16 * 100 - cm) <= 1, (gun_id, new * ext / 16)
order = ["mp5", "aks74u", "m4a1", "m16a2", "hecate_ii", "ptrd1941"]
lens = [rows[g][1] * rows[g][2] for g in order]
assert lens == sorted(lens) and len(set(lens)) == len(lens)

# --- preview: before (category scale) vs after (plan B), third person ---
W, H = 1800, 860
img = Image.new("RGB", (W, H), (24, 26, 34))
dr = ImageDraw.Draw(img)


def font(sz, bold=False):
    return ImageFont.truetype(FONTB if bold else FONT, sz)


def text(x, y, s, sz=24, color=(235, 238, 245), bold=False, anchor="la"):
    dr.text((x, y), s, font=font(sz, bold), fill=color, anchor=anchor)


text(40, 26, "fix471 銃ごとにサイズ変更 B案（3人称だけ・ピストルと1人称は現行）", 38, bold=True)
text(40, 78, "表示長 = min(0.25 + 0.75×実寸, 1.60m)。握り位置は固定、持ち方は触らない。", 23, (170, 180, 200))
PX = 240 / 1.8
SHOW = [("glock21", "Glock 21"), ("mp5", "MP5"), ("aks74u", "AKS-74U"),
        ("m4a1", "M4A1"), ("m16a2", "M16A2"), ("hecate_ii", "ヘカートII")]
cell_w = (W - 80) // 6
for r, (label, col) in enumerate((("現行（カテゴリ共通）", (235, 238, 245)),
                                  ("B案（銃ごと）", (140, 230, 170)))):
    y0 = 124 + r * 342
    dr.rounded_rectangle([40, y0, W - 40, y0 + 336], 18,
                         fill=(34, 38, 50), outline=(70, 78, 98), width=2)
    text(64, y0 + 14, label, 30, col, bold=True)
    ground = y0 + 292
    for i, (gun_id, name) in enumerate(SHOW):
        cx = 40 + i * cell_w + cell_w // 2
        if i:
            dr.line([40 + i * cell_w, y0 + 58, 40 + i * cell_w, y0 + 318],
                    fill=(52, 58, 74), width=2)
        # player silhouette 240px = 1.8m
        px, h = cx - 62, 240
        head = h * 0.16
        dr.rectangle([px - head/2, ground-h, px + head/2, ground-h+head],
                     fill=(232, 190, 160))
        dr.rectangle([px - head/2, ground-h, px + head/2, ground-h+head*0.32],
                     fill=(70, 52, 40))
        dr.rectangle([px - h*0.085, ground-h+head, px + h*0.085, ground-h*0.42],
                     fill=(86, 104, 146))
        dr.rectangle([px - h*0.085, ground-h*0.42, px - h*0.01, ground],
                     fill=(58, 62, 82))
        dr.rectangle([px + h*0.015, ground-h*0.42, px + h*0.09, ground],
                     fill=(58, 62, 82))
        old, new, ext = rows[gun_id]
        scale = old if r == 0 else new
        length_px = scale * ext / 16 * PX
        grip = (cx - 28, ground - 162)
        a = math.radians(4)
        def pt(dx, dy):
            return (grip[0] + dx*math.cos(a) - dy*math.sin(a),
                    grip[1] + dx*math.sin(a) + dy*math.cos(a))
        L = length_px
        t = max(9.0, L * 0.11)
        if gun_id in HANDGUNS:
            dr.polygon([pt(-0.42*L, -t), pt(0.58*L, -t), pt(0.58*L, 0),
                        pt(-0.42*L, 0)], fill=(40, 42, 50))
            dr.polygon([pt(-0.40*L, 0), pt(-0.05*L, 0),
                        pt(-0.16*L, 1.7*t), pt(-0.48*L, 1.7*t)], fill=(22, 23, 28))
        else:
            dr.polygon([pt(-0.34*L, -0.55*t), pt(-0.12*L, -0.5*t),
                        pt(-0.12*L, 0.35*t), pt(-0.32*L, 0.75*t)], fill=(22, 23, 28))
            dr.polygon([pt(-0.13*L, -t), pt(0.30*L, -t),
                        pt(0.30*L, 0.25*t), pt(-0.13*L, 0.25*t)], fill=(40, 42, 50))
            dr.polygon([pt(0.30*L, -0.85*t), pt(0.52*L, -0.8*t),
                        pt(0.52*L, 0.1*t), pt(0.30*L, 0.1*t)], fill=(22, 23, 28))
            dr.line([pt(0.52*L, -0.4*t), pt(0.66*L, -0.4*t)],
                    fill=(100, 108, 122), width=max(3, int(t * 0.32)))
            dr.polygon([pt(0.08*L, 0.25*t), pt(0.17*L, 0.25*t),
                        pt(0.20*L, 2.1*t), pt(0.11*L, 2.1*t)], fill=(22, 23, 28))
            dr.polygon([pt(-0.05*L, 0.2*t), pt(0.03*L, 0.2*t),
                        pt(0.0, 1.8*t), pt(-0.07*L, 1.8*t)], fill=(22, 23, 28))
        dr.ellipse([grip[0]-13, grip[1]+6, grip[0]+9, grip[1]+28],
                   fill=(232, 190, 160))
        text(cx, y0 + 293, name, 23, bold=True, anchor="ma")
        note = ("ピストル変更なし" if gun_id in HANDGUNS else
                f"実寸{LENGTH_CM[gun_id]}→表示{round(scale*ext/16*100)}cm")
        text(cx, y0 + 317, f"{note} / TP scale {scale:.2f}", 19,
             (180, 190, 208), anchor="ma")

out = ROOT / "preview_fix471_gun_per_gun_size_b.png"
img.save(out)
print("wrote", out)
