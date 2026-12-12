#!/usr/bin/env python3
"""fix18: v3 hires (512) held-only textures for the 51 sword models.

User: inventory stays as-is, only the held texture changes.
- Generates <name>_held.png (v3 method, tools/gen_hires3.py) for the
  fix17 target list (50 sword items + fragrant_olive transparent).
- Creates <name>_held.json: copy of the base model (fix17 large
  display included) with layer0 swapped to the hires texture.
- Base models keep the current 64x64 icon; a saomod:held override
  swaps to the held model only while in a hand (ClientSetup forces
  the predicate to 0 during HUD/screen rendering, so slots and
  inventory never switch).
- fragrant_olive_sword: petals_out and held combine; the combined
  override is last (vanilla takes the last matching override).
  Its transparent variant keeps the translucent blade alpha instead
  of the v3 opaque-core forcing.
"""
import copy
import json
import os
import re
import sys

import numpy as np
from PIL import Image
from scipy import ndimage

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_hires3 as v3

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODELS = os.path.join(ROOT, "src/main/resources/assets/saomod/models/item")
TEX = os.path.join(ROOT, "src/main/resources/assets/saomod/textures/item")

CONCEPT = [
    "night_sky_sword", "blue_rose_sword", "red_rose_sword",
    "fragrant_olive_sword", "fragrant_olive_sword_transparent",
    "time_piercing_sword", "heaven_piercing_sword", "black_lily_sword",
    "radiant_light", "verduras_anima", "silvary_eternity",
]
BASE = ["elucidator", "dark_repulser", "guilty_thorn", "lambent_light",
        "sweep_saber"]
INCLUDE_CATS = {"SWORD", "RAPIER", "DAGGER", "CURVED", "KATANA", "KNIFE",
                "GREATSWORD"}
saop = []
for m in re.finditer(r'weapon\("([a-z0-9_]+)",\s*"([A-Z]+)"',
                     open(os.path.join(
                         ROOT, "src/main/java/com/example/saomod/"
                               "ModSaopItems.java")).read()):
    if m.group(2) in INCLUDE_CATS:
        saop.append(m.group(1))
TARGETS = list(dict.fromkeys(CONCEPT + BASE + saop))
assert len(TARGETS) == 51, len(TARGETS)


def palette_for(rgb, alpha):
    """v3 palette, but cap K at the number of distinct colours
    (few-colour textures otherwise break k-means++ seeding)."""
    pts = rgb[alpha > 0.5]
    uniq = len(np.unique(pts.reshape(-1, 3), axis=0))
    return v3.kmeans_palette(rgb, alpha, k=max(2, min(v3.K, uniq)))


def hires_v3(img):
    a = np.asarray(img).astype(np.float64)
    alpha64 = a[..., 3] / 255.0
    palette = palette_for(a[..., :3], alpha64)
    col = v3.sharp_colour(a[..., :3], alpha64, palette)
    alpha = v3.sharp_alpha(alpha64)
    out = np.concatenate([col, alpha[..., None] * 255], axis=2)
    out[alpha < 1 / 255] = 0
    return Image.fromarray(np.clip(out, 0, 255).astype(np.uint8), "RGBA")


def hires_transparent(img):
    """v3 colour, but keep the translucent blade alpha (no opaque core)."""
    a = np.asarray(img).astype(np.float64)
    alpha64 = a[..., 3] / 255.0
    # palette from all visible pixels so blade colours survive
    palette = palette_for(a[..., :3], (alpha64 > 0.1).astype(float))
    col = v3.sharp_colour(a[..., :3], alpha64, palette)
    mask = alpha64 > 0.1
    sdf = (ndimage.distance_transform_edt(mask)
           - ndimage.distance_transform_edt(~mask) + 0.5)
    sdf_up = ndimage.zoom(sdf, v3.SCALE, order=3) * v3.SCALE
    sdf_up = ndimage.gaussian_filter(sdf_up, sigma=1.1)
    edge = np.clip(0.5 + sdf_up / v3.RAMP, 0, 1)
    soft_up = np.clip(ndimage.zoom(alpha64, v3.SCALE, order=3), 0, 1)
    alpha = np.clip(soft_up * edge / np.maximum(edge, 0.35), 0, 1)
    alpha = np.minimum(alpha, np.maximum(soft_up, edge * soft_up.max()))
    alpha[sdf_up < -v3.RAMP] = 0
    out = np.concatenate([col, alpha[..., None] * 255], axis=2)
    out[alpha < 1 / 255] = 0
    return Image.fromarray(np.clip(out, 0, 255).astype(np.uint8), "RGBA")


def write_json(path, obj):
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


for name in TARGETS:
    src = Image.open(os.path.join(TEX, name + ".png")).convert("RGBA")
    assert src.size == (64, 64), (name, src.size)
    if name == "fragrant_olive_sword_transparent":
        held_tex = hires_transparent(src)
    else:
        held_tex = hires_v3(src)
    tex_path = os.path.join(TEX, name + "_held.png")
    held_tex.save(tex_path, optimize=True)

    with open(os.path.join(MODELS, name + ".json")) as f:
        base = json.load(f)

    held_model = copy.deepcopy(base)
    held_model.pop("overrides", None)
    held_model["textures"] = {"layer0": f"saomod:item/{name}_held"}
    write_json(os.path.join(MODELS, name + "_held.json"), held_model)

    if name == "fragrant_olive_sword_transparent":
        continue  # reached via the combined override on the main model
    if name == "fragrant_olive_sword":
        base["overrides"] = [
            {"predicate": {"saomod:petals_out": 1},
             "model": "saomod:item/fragrant_olive_sword_transparent"},
            {"predicate": {"saomod:held": 1},
             "model": "saomod:item/fragrant_olive_sword_held"},
            {"predicate": {"saomod:petals_out": 1, "saomod:held": 1},
             "model": "saomod:item/fragrant_olive_sword_transparent_held"},
        ]
    else:
        base["overrides"] = [
            {"predicate": {"saomod:held": 1},
             "model": f"saomod:item/{name}_held"},
        ]
    write_json(os.path.join(MODELS, name + ".json"), base)
    print(name, os.path.getsize(tex_path), "bytes")

print(f"targets={len(TARGETS)}")
