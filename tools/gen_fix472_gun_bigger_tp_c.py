#!/usr/bin/env python3
"""fix472: per-gun third-person size, plan C (bigger).

fix471 plan B read too small in game (screenshot image-5aa64fcb.png);
user picked C from preview_gun_bigger_tp.png: display length =
min(0.45 + 1.25 * real_m, 2.20 m), so MP5 68->130cm, AK47
87->154cm, M4A1 84->150cm, Hecate II 138->218cm, PTRD-41 capped
at 220cm.  Pistols (7) unchanged in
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
import colorsys
import copy
import json
import math
import pathlib
from pathlib import Path
import re
import zipfile
from collections import Counter

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
CELLS = ["body", "dark", "metal", "accent", "furn", "steel", "glass", "mag"]
ZIP_OUT = Path.home() / "workspace/your_files/sao-mod-fix472-gun-textures.zip"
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

    # pre-state must be fix471 plan B (or already plan C: idempotent)
    b_scale = round(min(0.25 + 0.75 * LENGTH_CM[gun_id] / 100, 1.60)
                    * 16 / extent_x, 4)
    display_m = min(0.45 + 1.25 * LENGTH_CM[gun_id] / 100, 2.20)  # plan C
    new_scale = round(display_m * 16 / extent_x, 4)
    for ctx in ("thirdperson_righthand", "thirdperson_lefthand"):
        assert disp[ctx]["scale"] in ([b_scale] * 3, [new_scale] * 3), \
            (gun_id, ctx, disp[ctx]["scale"], b_scale, new_scale)
    trans = solve_trans(new_scale, grip, target)
    for ctx in ("thirdperson_righthand", "thirdperson_lefthand"):
        assert disp[ctx]["rotation"] == ROT, (gun_id, ctx)
        disp[ctx] = {"rotation": ROT, "translation": trans,
                     "scale": [new_scale] * 3}
    if gun_id == "hecate_ii":
        # icon: wood stock+grip, dark forend -> handguard uses body cell
        for e in model["elements"]:
            if e.get("name") == "handguard":
                for f in e["faces"].values():
                    f["uv"] = [0, 0, 2, 16]
    # only the two third-person entries (+ hecate handguard UV) may differ
    check = copy.deepcopy(model)
    if gun_id == "hecate_ii":
        for e, be in zip(check["elements"], before["elements"]):
            if e.get("name") == "handguard":
                e["faces"] = copy.deepcopy(be["faces"])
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
    rows[gun_id] = (b_scale, new_scale, extent_x)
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
    # displayed length ordering spot checks (plan C preview numbers)
for gun_id, cm in (("mp5", 130), ("ak47", 154), ("m4a1", 150),
                   ("m16a2", 170), ("hecate_ii", 218), ("ptrd1941", 220)):
    old, new, ext = rows[gun_id]
    assert abs(new * ext / 16 * 100 - cm) <= 1, (gun_id, new * ext / 16)
order = ["mp5", "aks74u", "m4a1", "m16a2", "hecate_ii", "ptrd1941"]
lens = [rows[g][1] * rows[g][2] for g in order]
assert lens == sorted(lens) and len(set(lens)) == len(lens)

# --- icon-matched colours (user: Hecate etc. match inventory icon) ---
# fix470 palette lifted body by +62 (grey wash), used a fixed bright
# cyan glass cell and only gave wood furniture to a hardcoded set
# (Hecate II stock/grip wood was missed).  Palette v2 samples the
# icon's actual pixels: body/dark/metal/steel from luminance bands of
# the non-brown pixels, furniture from the brown pixels when the icon
# has enough of them (Hecate 9%), accent only when saturated pixels
# are a real share, glass from blue-grey icon pixels.  No lift.
def _avg(px):
    return tuple(round(sum(p[i] for p in px) / len(px)) for i in range(3))


def _lum(c):
    return sum(c) / 3


def _is_brown(p):
    return p[0] > p[1] + 15 and p[1] > p[2] + 5 and 50 < _lum(p) < 180


def _shade(rgb, f):
    return tuple(max(0, min(255, int(v * f))) for v in rgb)


def palette_v2(name):
    icon = Image.open(TEX / f"{name}.png").convert("RGBA")
    px = [p[:3] for p in icon.getdata() if p[3] > 128]
    assert len(px) > 200, (name, len(px))
    brown = [p for p in px if _is_brown(p)]
    share = len(brown) / len(px)
    base = px if share > 0.6 else [p for p in px if not _is_brown(p)]
    srt = sorted(base, key=_lum)
    n = len(srt)
    body = _avg(srt[int(n * .35):int(n * .70)])
    furn = _avg(brown) if share >= 0.07 else _shade(body, 0.85)
    sat = [p for p in px
           if colorsys.rgb_to_hsv(p[0]/255, p[1]/255, p[2]/255)[1] > 0.45
           and _lum(p) > 40]
    accent = _avg(sat) if len(sat) / len(px) >= 0.03 else furn
    blue = [p for p in px if p[2] >= p[1] >= p[0] and 30 < _lum(p) < 110]
    pal = {"body": body, "dark": _avg(srt[:max(1, int(n * .15))]),
           "metal": _avg(srt[int(n * .75):int(n * .90)]),
           "accent": accent, "furn": furn,
           "steel": _avg(srt[int(n * .90):int(n * .97)]),
           "glass": _avg(blue) if blue else (35, 55, 70),
           "mag": _shade(body, 0.8)}
    if name == "p90_llenn":
        pal["body"], pal["accent"] = (216, 130, 165), (240, 170, 195)
    return pal


def palette_v1(name):
    """fix470 palette, only for the before/after preview."""
    icon = Image.open(TEX / f"{name}.png").convert("RGBA")
    px = [p[:3] for p in icon.getdata() if p[3] > 60]
    q = Counter(tuple(v // 24 * 24 + 12 for v in p) for p in px)
    cols = [c for c, _ in q.most_common(40)]
    sat = lambda c: colorsys.rgb_to_hsv(c[0]/255, c[1]/255, c[2]/255)[1]
    wood = {"ak47", "aks74", "aks74u", "sks_carbine",
            "lee_enfield_no4_mk1t", "ithaca_m37", "type100_smg",
            "galil", "ktr09", "vz61_skorpion", "pkm", "mg3", "m60e3"}
    brown = [c for c in cols if c[0] > c[1] > c[2] and 60 < _lum(c) < 190]
    furn = max(brown, key=lambda c: q[c]) if (brown and name in wood) \
        else _shade(max(cols, key=lambda c: q[c]), 0.8)
    body = max(cols, key=lambda c: q[c] * (1.2 if 25 < _lum(c) < 130 else 0.4))
    if name == "p90_llenn":
        body = (216, 130, 165)
    body = tuple(int(v * 0.72 + 62) for v in body)
    return {"body": body, "dark": _shade(min(cols, key=_lum), 0.9),
            "metal": _shade(body, 1.35),
            "accent": max(cols, key=lambda c: sat(c) * (0.4 + _lum(c) / 255)),
            "furn": _shade(furn, 1.12),
            "steel": _shade(max(cols, key=_lum), 0.95),
            "glass": (74, 148, 176), "mag": _shade(body, 0.68)}


def write_atlas(pal, path):
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 255))
    d = ImageDraw.Draw(img)
    for i, k in enumerate(CELLS):
        rgb = pal[k]
        cx = i * 8
        d.rectangle([cx, 0, cx + 7, 63], fill=rgb + (255,))
        for y in range(0, 64, 8):
            d.rectangle([cx, y, cx + 7, y], fill=_shade(rgb, 1.35) + (255,))
            d.rectangle([cx, y + 7, cx + 7, y + 7],
                        fill=_shade(rgb, 0.62) + (255,))
        d.rectangle([cx, 0, cx, 63], fill=_shade(rgb, 1.22) + (255,))
        d.rectangle([cx + 7, 0, cx + 7, 63], fill=_shade(rgb, 0.7) + (255,))
        for y in (3, 19, 35, 51):
            d.point((cx + 2, y), fill=_shade(rgb, 1.55) + (255,))
            d.point((cx + 5, y + 4), fill=_shade(rgb, 0.55) + (255,))
    img.save(path)


PALETTES = {}
for gun_id in sorted(LENGTH_CM):
    PALETTES[gun_id] = palette_v2(gun_id)
    write_atlas(PALETTES[gun_id], TEX / f"{gun_id}_3d.png")
# colour asserts: icon hues survive, no grey wash / cyan glass
_h = PALETTES["hecate_ii"]
assert _h["furn"][0] > _h["furn"][1] > _h["furn"][2] and _h["furn"][0] > 90, _h
assert _lum(_h["body"]) < 70 and _h["body"][2] > _h["body"][0], _h
assert all(_lum(PALETTES[g]["glass"]) < 95 for g in LENGTH_CM)
assert PALETTES["scar_h"]["body"][0] > PALETTES["scar_h"]["body"][2] + 30
assert PALETTES["ak47"]["furn"][0] > 100
assert _lum(PALETTES["glock21"]["body"]) < 60
ZIP_OUT.parent.mkdir(parents=True, exist_ok=True)
with zipfile.ZipFile(ZIP_OUT, "w", zipfile.ZIP_DEFLATED) as z:
    for gun_id in sorted(LENGTH_CM):
        info = zipfile.ZipInfo(
            f"src/main/resources/assets/saomod/textures/item/{gun_id}_3d.png",
            date_time=(2026, 12, 15, 0, 0, 0))
        info.compress_type = zipfile.ZIP_DEFLATED
        z.writestr(info, (TEX / f"{gun_id}_3d.png").read_bytes())
print("wrote", ZIP_OUT, len(LENGTH_CM), "textures")


# --- preview: before (fix471 plan B) vs after (plan C), third person ---
W, H = 1800, 860
img = Image.new("RGB", (W, H), (24, 26, 34))
dr = ImageDraw.Draw(img)


def font(sz, bold=False):
    return ImageFont.truetype(FONTB if bold else FONT, sz)


def text(x, y, s, sz=24, color=(235, 238, 245), bold=False, anchor="la"):
    dr.text((x, y), s, font=font(sz, bold), fill=color, anchor=anchor)


text(40, 26, "fix472 銃3人称拡大 C案（ピストルと1人称は現行）", 38, bold=True)
text(40, 78, "表示長 = min(0.45 + 1.25×実寸, 2.20m)。握り位置は固定、持ち方は触らない。", 23, (170, 180, 200))
PX = 240 / 1.8
SHOW = [("glock21", "Glock 21"), ("mp5", "MP5"), ("aks74u", "AKS-74U"),
        ("m4a1", "M4A1"), ("m16a2", "M16A2"), ("hecate_ii", "ヘカートII")]
cell_w = (W - 80) // 6
for r, (label, col) in enumerate((("現行 fix471 B案", (235, 238, 245)),
                                  ("C案（大きめ）", (255, 205, 130)))):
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
                f"{LENGTH_CM[gun_id]}→{round(scale*ext/16*100)}cm")
        text(cx, y0 + 316, f"{note} / TP {scale:.2f}", 18,
             (180, 190, 208), anchor="ma")

out = ROOT / "preview_fix472_gun_bigger_tp_c.png"
img.save(out)
print("wrote", out)


# --- colour preview: icon vs before (fix470 palette) vs after (v2) ---
SHOW_C = [("hecate_ii", "ヘカートII"), ("ak47", "AK47"),
          ("m4a1", "M4A1"), ("mp5", "MP5"),
          ("scar_h", "SCAR-H"), ("glock21", "Glock 21")]
W2, H2 = 1800, 900
img2 = Image.new("RGB", (W2, H2), (24, 26, 34))
dr2 = ImageDraw.Draw(img2)
dr2.text((40, 24), "fix472 銃カラーをインベントリアイコンに合わせる",
         font=font(38, True), fill=(235, 238, 245))
dr2.text((40, 76), "上=アイコン / 中=現行(fix470) / 下=新パレット。側面は実モデル要素を色セルで描画。",
         font=font(23), fill=(170, 180, 200))
cell2 = (W2 - 80) // 6
for i, (gun_id, name) in enumerate(SHOW_C):
    cx = 40 + i * cell2
    dr2.text((cx + cell2 // 2, 116), name, font=font(25, True),
             fill=(235, 238, 245), anchor="ma")
    icon = Image.open(TEX / f"{gun_id}.png").convert("RGBA")
    icon = icon.resize((200, 200), Image.NEAREST)
    bg = Image.new("RGBA", (200, 200), (52, 56, 68, 255))
    bg.alpha_composite(icon)
    img2.paste(bg.convert("RGB"), (cx + (cell2 - 200) // 2, 150))
    model = json.loads((MODELS / f"{gun_id}_3d.json").read_text())
    for r, pal in enumerate((palette_v1(gun_id), PALETTES[gun_id])):
        y0 = 380 + r * 250
        dr2.rounded_rectangle([cx + 8, y0, cx + cell2 - 8, y0 + 230], 14,
                              fill=(34, 38, 50), outline=(70, 78, 98), width=2)
        els = model["elements"]
        minx = min(min(e["from"][0], e["to"][0]) for e in els)
        maxx = max(max(e["from"][0], e["to"][0]) for e in els)
        miny = min(min(e["from"][1], e["to"][1]) for e in els)
        maxy = max(max(e["from"][1], e["to"][1]) for e in els)
        sc = min((cell2 - 36) / (maxx - minx), 190 / (maxy - miny))
        ox = cx + cell2 / 2 - (minx + maxx) / 2 * sc
        oy = y0 + 115 + (miny + maxy) / 2 * sc
        for e in els:
            uvx = e["faces"]["south"]["uv"][0]
            col = pal[CELLS[uvx // 2]]
            x0, x1 = sorted((e["from"][0], e["to"][0]))
            y1, y2 = sorted((e["from"][1], e["to"][1]))
            pts = [(x0, y1), (x1, y1), (x1, y2), (x0, y2)]
            rot = e.get("rotation")
            if rot:
                a = math.radians(rot["angle"])
                gx, gy = rot["origin"][0], rot["origin"][1]
                pts = [(gx + (x - gx) * math.cos(a) - (y - gy) * math.sin(a),
                        gy + (x - gx) * math.sin(a) + (y - gy) * math.cos(a))
                       for x, y in pts]
            dr2.polygon([(ox + x * sc, oy - y * sc) for x, y in pts],
                        fill=col, outline=_shade(col, 0.55))
    dr2.text((cx + cell2 // 2, 862),
             f"body{PALETTES[gun_id]['body']} furn{PALETTES[gun_id]['furn']}",
             font=font(17), fill=(180, 190, 208), anchor="ma")
out2 = ROOT / "preview_fix472_gun_icon_colors.png"
img2.save(out2)
print("wrote", out2)
