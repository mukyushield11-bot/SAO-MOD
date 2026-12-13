#!/usr/bin/env python3
"""fix106: SAO-series swords (non-shinki / non-unique, 37 incl. light
blades) held texture -> true 16x16 pixel art based on the fix96 designs.

User direction (2026-12-13): 16x16 like the vanilla pickaxe / grid sword
reference, but based on the fix96 sheet (each sword's own colour / shape /
category differences). Preview approved. Inventory icon must NOT change;
only the held texture changes.

Method (same conversion as the approved preview, gen_fix106_preview.py):
crop the fix96 held texture to its silhouette, fit into the category
length (sword/curved 15, rapier/great/light 16, dagger 13) preserving
aspect, alpha-weighted area downscale, hard alpha, dark silhouette edge,
9-colour palette snap.

Held model rebuilt for the 16x16 art: front/back full-texture planes
(fix42 UV: south [0,0,16,16], north [16,0,0,16]) plus an extruded core
from the 16x16 mask (greedy rects, side faces only), geometry 0..16.

Grip: the fix96 handle centre (model (4.0, 2.875) on the 256 canvas,
pixel (64, 210)) is mapped through the same crop/fit transform into
16x16 coordinates per sword (GRIP16 below), and display translations
are compensated with the fix96 formula so that point lands on exactly
the same hand position as before, both hands / both perspectives.
Display scale per category is the fix96 scale times the median
old/new silhouette-length ratio, so apparent sword length stays close
to fix96 while lengths become uniform per category (as in the preview).

Idempotent: if a held texture is already 16x16 it is kept as-is and
only the model is regenerated from the embedded grip data.
Inventory icons and base (icon) models are never touched.
"""
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"

CATS = {
    "sword": ("small_sword short_sword bronze_sword steel_blade "
              "anneal_blade elven_stout_sword sword_of_eventide "
              "sword_of_volupta queens_knightsword stout_brand "
              "zanbatou").split(),
    "rapier": ("plain_rapier iron_rapier steel_rapier guards_rapier "
               "wind_fleuret taran_village_rapier chivalric_rapier "
               "wintry_stroke").split(),
    "dagger": ("table_knife nam_dagger dirk_of_agony ebon_dagger "
               "mate_chopper sword_breaker kitchen_knife "
               "incisive_kitchen_knife").split(),
    "curved": "scimitar saber_of_santaram_knights cutlass talwar pale_edge".split(),
    "great": "nodachi greatsword object_eraser".split(),
    "light": "muramasa_f9_pink nosada_n2".split(),
}
FIT = {"sword": 15, "rapier": 16, "dagger": 13, "curved": 15,
       "great": 16, "light": 16}
ALPHA_T = 85
COLORS = 9
# fix96 scale x median old/new silhouette-length ratio (see docstring)
SCALE = {  # (thirdperson, firstperson)
    "sword": (1.467, 1.173), "rapier": (1.280, 1.031),
    "dagger": (1.327, 1.062), "curved": (1.500, 1.200),
    "great": (1.500, 1.200), "light": (1.425, 1.012),
}
# fix107/108: small_sword ~58% of sword scale (user: screenshot size OK);
# nodachi slimmer than other great swords (looked oversized/black in TP)
SCALE_OVERRIDE = {"small_sword": (0.85, 0.68), "nodachi": (1.32, 1.06)}
# handle centre in 16x16 px (x, y from top), mapped from fix96 grip
GRIP16 = {
    "small_sword": (3.95, 12.59), "short_sword": (3.64, 12.96),
    "bronze_sword": (3.44, 13.19), "steel_blade": (3.22, 13.44),
    "anneal_blade": (3.17, 13.50), "elven_stout_sword": (3.22, 13.44),
    "sword_of_eventide": (3.07, 13.61), "sword_of_volupta": (3.17, 13.50),
    "queens_knightsword": (3.07, 13.61), "stout_brand": (3.27, 13.38),
    "zanbatou": (2.84, 13.88),
    "plain_rapier": (2.18, 13.45), "iron_rapier": (2.18, 13.45),
    "steel_rapier": (2.00, 13.67), "guards_rapier": (2.13, 13.51),
    "wind_fleuret": (2.09, 13.57), "taran_village_rapier": (2.23, 13.02),
    "chivalric_rapier": (2.04, 13.62), "wintry_stroke": (1.92, 13.76),
    "table_knife": (3.55, 12.98), "nam_dagger": (3.23, 13.36),
    "dirk_of_agony": (3.04, 13.59), "ebon_dagger": (3.10, 13.51),
    "mate_chopper": (2.93, 13.72), "sword_breaker": (2.88, 13.78),
    "kitchen_knife": (3.23, 13.36), "incisive_kitchen_knife": (2.99, 13.65),
    "scimitar": (2.84, 13.88), "saber_of_santaram_knights": (2.74, 13.99),
    "cutlass": (3.07, 13.61), "talwar": (2.88, 13.84),
    "pale_edge": (2.81, 13.92),
    "nodachi": (2.76, 13.97), "greatsword": (2.00, 13.69),
    "object_eraser": (1.96, 13.74),
    "muramasa_f9_pink": (2.75, 13.25), "nosada_n2": (2.75, 13.25),
}

# shinki reference (same as gen_fix96): grip (6,5.2) lands on the hand
REF_GRIP = (6.0, 5.2)
REF = {
    "tp": ([0, -90, 55], [-0.953, 4.667, 1.331], 2.215),
    "fp": ([0, -90, 25], [0.753, 4.009, 1.768], 1.119),
}


def rot_matrix(rx, ry, rz):
    ax, ay, az = [math.radians(a) for a in (rx, ry, rz)]
    Rx = np.array([[1, 0, 0], [0, math.cos(ax), -math.sin(ax)],
                   [0, math.sin(ax), math.cos(ax)]])
    Ry = np.array([[math.cos(ay), 0, math.sin(ay)], [0, 1, 0],
                   [-math.sin(ay), 0, math.cos(ay)]])
    Rz = np.array([[math.cos(az), -math.sin(az), 0],
                   [math.sin(az), math.cos(az), 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def hand_point(ctx):
    rot, t, s = REF[ctx]
    v = np.array([REF_GRIP[0] - 8, REF_GRIP[1] - 8, 0.0])
    return np.array(t, float) + rot_matrix(*rot) @ (s * v)


HAND = {ctx: hand_point(ctx) for ctx in REF}


def display_for(grip_model, tp_s, fp_s):
    out = {}
    for ctx, s, names in (
            ("tp", tp_s, ("thirdperson_righthand", "thirdperson_lefthand")),
            ("fp", fp_s, ("firstperson_righthand", "firstperson_lefthand"))):
        rot = REF[ctx][0]
        v = np.array([grip_model[0] - 8, grip_model[1] - 8, 0.0])
        t = HAND[ctx] - rot_matrix(*rot) @ (s * v)
        t = [round(float(x), 3) for x in t]
        out[names[0]] = {"rotation": rot, "translation": t, "scale": [s] * 3}
        out[names[1]] = {"rotation": [rot[0], -rot[1], -rot[2]],
                         "translation": t, "scale": [s] * 3}
    return out


def to_16(src, cat):
    """Approved-preview conversion: fix96 held texture -> 16x16 art."""
    a = np.array(src.convert("RGBA")).astype(np.float64)
    alpha = a[:, :, 3]
    ys, xs = np.where(alpha >= 128)
    x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    crop = a[y0:y1, x0:x1]
    h, w = crop.shape[:2]
    scale = FIT[cat] / max(w, h)
    nw, nh = max(1, round(w * scale)), max(1, round(h * scale))

    prem = crop.copy()
    prem[:, :, :3] *= (crop[:, :, 3:4] / 255.0)
    planes = []
    for c in range(4):
        plane = Image.fromarray(prem[:, :, c].astype(np.float32), mode="F")
        planes.append(np.array(plane.resize((nw, nh), Image.BOX),
                               dtype=np.float64))
    small = np.dstack(planes)
    salpha = small[:, :, 3]
    rgb = np.zeros((nh, nw, 3))
    nz = salpha > 1
    rgb[nz] = small[nz, :3] * 255.0 / salpha[nz][:, None]
    mask = salpha >= ALPHA_T

    lab, n = ndimage.label(mask, structure=np.ones((3, 3)))
    if n > 1:
        sizes = ndimage.sum(mask, lab, range(1, n + 1))
        keep = lab == (1 + int(np.argmax(sizes)))
        near = ndimage.binary_dilation(keep, structure=np.ones((3, 3)))
        mask = keep | (mask & near)

    grey = rgb.mean(axis=2, keepdims=True)
    rgb = np.clip(grey + (rgb - grey) * 1.18, 0, 255)
    rgb = np.clip((rgb - 128) * 1.08 + 128, 0, 255)

    if cat not in ("rapier", "light"):
        cross = np.array([[0, 1, 0], [1, 1, 1], [0, 1, 0]])
        eroded = ndimage.binary_erosion(mask, structure=cross)
        edge = mask & ~eroded
        rgb[edge] = rgb[edge] * 0.55 + np.array([30, 34, 44]) * 0.45

    px = rgb[mask].astype(np.uint8)
    if len(px) > COLORS:
        strip = Image.fromarray(px.reshape(1, -1, 3))
        q = strip.quantize(colors=COLORS, method=Image.MEDIANCUT)
        pal = np.array(q.getpalette()[:COLORS * 3]).reshape(-1, 3)
        idx = np.array(q).reshape(-1)
        rgb[mask] = pal[idx]

    out = np.zeros((16, 16, 4), dtype=np.uint8)
    ox = 0 if nw >= 16 else 1
    oy = 16 - nh
    sub = np.dstack([rgb, np.where(mask, 255, 0)]).astype(np.uint8)
    out[oy:oy + nh, ox:ox + nw] = sub
    return Image.fromarray(out, "RGBA")


def greedy_rects(mask):
    used = np.zeros_like(mask)
    rects = []
    h, w = mask.shape
    for r in range(h):
        for c in range(w):
            if not mask[r, c] or used[r, c]:
                continue
            c2 = c
            while c2 + 1 < w and mask[r, c2 + 1] and not used[r, c2 + 1]:
                c2 += 1
            r2 = r
            while (r2 + 1 < h and mask[r2 + 1, c:c2 + 1].all()
                   and not used[r2 + 1, c:c2 + 1].any()):
                r2 += 1
            used[r:r2 + 1, c:c2 + 1] = True
            rects.append((c, r, c2, r2))
    return rects


def held_model(name, tex, cat):
    mask = np.array(tex)[:, :, 3] > 0
    elements = [
        {"from": [0, 0, 8.14], "to": [16, 16, 8.18],
         "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#all"}}},
        {"from": [0, 0, 7.82], "to": [16, 16, 7.86],
         "faces": {"north": {"uv": [16, 0, 0, 16], "texture": "#all"}}},
    ]
    for c0, r0, c1, r1 in greedy_rects(mask):
        x0, x1 = float(c0), float(c1 + 1)
        y1, y0 = float(16 - r0), float(16 - (r1 + 1))
        u0, u1, v0, v1 = float(c0), float(c1 + 1), float(r0), float(r1 + 1)
        faces = {
            "west": {"uv": [u0, v0, min(u0 + 0.3, 16), v1], "texture": "#all"},
            "east": {"uv": [max(u1 - 0.3, 0), v0, u1, v1], "texture": "#all"},
            "up": {"uv": [u0, v0, u1, min(v0 + 0.3, 16)], "texture": "#all"},
            "down": {"uv": [u0, max(v1 - 0.3, 0), u1, v1], "texture": "#all"},
        }
        elements.append({"from": [x0, y0, 7.9], "to": [x1, y1, 8.1],
                         "faces": faces})
    for e in elements:
        assert all(0 <= e["from"][i] < e["to"][i] <= 16 for i in range(3)), name
    gx, gy = GRIP16[name]
    grip_model = (gx, 16 - gy)  # 1 px = 1 model unit
    tp_s, fp_s = SCALE_OVERRIDE.get(name, SCALE[cat])
    disp = display_for(grip_model, tp_s, fp_s)
    disp["ground"] = {"translation": [0, 2, 0], "scale": [0.7] * 3}
    disp["fixed"] = {"rotation": [0, 180, 0], "scale": [1.0] * 3}
    disp["gui"] = {"rotation": [30, 225, 0], "scale": [0.85] * 3}
    return {"textures": {"all": f"saomod:item/{name}_held",
                         "particle": f"saomod:item/{name}_held"},
            "elements": elements, "display": disp}


def preview(results):
    cols = 7
    rows = math.ceil(len(results) / cols)
    cell = 210
    im = Image.new("RGB", (cols * cell, rows * (cell + 24) + 40),
                   (34, 38, 46))
    d = ImageDraw.Draw(im)
    d.text((10, 10), "fix106 held 16x16 (inventory icons unchanged) "
           "red = grip on hand, top-right = actual 16x16",
           fill=(255, 230, 150))
    for i, (name, cat, tex) in enumerate(results):
        x = (i % cols) * cell + 5
        y = 40 + (i // cols) * (cell + 24) + 5
        for cy in range(0, cell - 10, 20):
            for cx in range(0, cell - 10, 20):
                if (cx // 20 + cy // 20) % 2:
                    d.rectangle([x + cx, y + cy, x + cx + 19, y + cy + 19],
                                fill=(52, 56, 66))
        t = tex.resize((192, 192), Image.NEAREST)
        im.paste(t, (x + 4, y + 4), t)
        d.rectangle([x + cell - 42, y + 4, x + cell - 18, y + 28],
                    fill=(200, 204, 212))
        im.paste(tex, (x + cell - 38, y + 8), tex)
        gx, gy = GRIP16[name]
        mx, my = x + 4 + gx * 12, y + 4 + gy * 12
        d.ellipse([mx - 8, my - 8, mx + 8, my + 8],
                  outline=(255, 40, 40), width=3)
        d.text((x, y + cell - 6), f"{name} ({cat})", fill=(255, 255, 160))
    im.save(ROOT / "preview_fix106_held_16x16.png")
    print("preview saved")


def main():
    results = []
    for cat, names in CATS.items():
        for name in names:
            path = TEX / f"{name}_held.png"
            src = Image.open(path).convert("RGBA")
            if src.size == (16, 16):
                tex = src  # already converted; keep art (idempotent)
            else:
                tex = to_16(src, cat)
                tex.save(path, optimize=True)
            assert tex.size == (16, 16)
            a = np.array(tex)[:, :, 3]
            assert set(np.unique(a)) <= {0, 255}, name
            model = held_model(name, tex, cat)
            (MODEL / f"{name}_held.json").write_text(
                json.dumps(model, indent=2) + "\n")
            results.append((name, cat, tex))
            print(f"{name} ({cat}) elements={len(model['elements'])}")
    preview(results)
    print(f"total {len(results)} swords")


if __name__ == "__main__":
    main()
