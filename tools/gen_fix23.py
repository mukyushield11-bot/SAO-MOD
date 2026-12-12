#!/usr/bin/env python3
"""fix23: 雙翼刃 texture replacement + extruded 3D held model.

Source image (white wing blade, blue gems, ring grip) -> 64px inventory
icon + 1024px held texture. The held model is the image silhouette
extruded into boxes (greedy-merged rectangles from a 44x44 alpha mask),
each box face UV-mapped to the matching region of the 512 texture, so
held / thrown views show the same wing shape with real thickness.
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SRC = Path.home() / "workspace/user/media_library/image/image-867fa2df.png"
TEX_DIR = ROOT / "src/main/resources/assets/saomod/textures/item"
MODEL_DIR = ROOT / "src/main/resources/assets/saomod/models/item"

GRID = 44          # silhouette mask resolution
THICK = 1.1        # model units (16 = 1 block)


def square_crop(im: Image.Image) -> Image.Image:
    a = np.array(im)[:, :, 3]
    ys, xs = np.where(a > 10)
    x0, x1, y0, y1 = xs.min(), xs.max(), ys.min(), ys.max()
    side = max(x1 - x0, y1 - y0)
    pad = int(side * 0.03)
    side += pad * 2
    cx, cy = (x0 + x1) // 2, (y0 + y1) // 2
    box = (cx - side // 2, cy - side // 2, cx - side // 2 + side,
           cy - side // 2 + side)
    return im.crop(box)


def clean(im: Image.Image) -> Image.Image:
    """Drop near-transparent fringe pixels."""
    arr = np.array(im).astype(np.int16)
    arr[arr[:, :, 3] < 24] = 0
    return Image.fromarray(arr.astype(np.uint8), "RGBA")


def greedy_rects(mask: np.ndarray):
    """Merge mask cells into rectangles (rows top->bottom)."""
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


def main():
    src = clean(square_crop(Image.open(SRC).convert("RGBA")))
    held = src.resize((1024, 1024), Image.LANCZOS)
    held.save(TEX_DIR / "twin_wing_blade_held.png")
    icon = src.resize((64, 64), Image.LANCZOS)
    icon.save(TEX_DIR / "twin_wing_blade.png")

    # silhouette mask from the 1024 texture
    alpha = np.array(held)[:, :, 3]
    small = np.array(Image.fromarray(alpha).resize((GRID, GRID),
                                                    Image.BOX))
    mask = small > 90
    rects = greedy_rects(mask)
    print(f"rects: {len(rects)}")

    cell = 16.0 / GRID
    z0 = 8.0 - THICK / 2
    z1 = 8.0 + THICK / 2
    elements = []
    for c0, r0, c1, r1 in rects:
        x0, x1 = c0 * cell, (c1 + 1) * cell
        y1 = 16.0 - r0 * cell          # top
        y0 = 16.0 - (r1 + 1) * cell    # bottom
        u0, u1 = c0 / GRID * 16, (c1 + 1) / GRID * 16
        v0, v1 = r0 / GRID * 16, (r1 + 1) / GRID * 16
        # side faces sample the nearest edge strip of the texture
        faces = {
            "north": {"uv": [u0, v0, u1, v1], "texture": "#all"},
            "south": {"uv": [16 - u1, v0, 16 - u0, v1], "texture": "#all"},
            "west": {"uv": [u0, v0, u0 + 0.4, v1], "texture": "#all"},
            "east": {"uv": [u1 - 0.4, v0, u1, v1], "texture": "#all"},
            "up": {"uv": [u0, v0, u1, v0 + 0.4], "texture": "#all"},
            "down": {"uv": [u0, v1 - 0.4, u1, v1], "texture": "#all"},
        }
        elements.append({
            "from": [round(x0, 3), round(y0, 3), z0],
            "to": [round(x1, 3), round(y1, 3), z1],
            "faces": faces,
        })

    display = {
        "thirdperson_righthand": {"rotation": [0, -90, 55],
                                  "translation": [0, 4.5, 0.5],
                                  "scale": [1.6, 1.6, 1.6]},
        "thirdperson_lefthand": {"rotation": [0, 90, -55],
                                 "translation": [0, 4.5, 0.5],
                                 "scale": [1.6, 1.6, 1.6]},
        "firstperson_righthand": {"rotation": [0, -90, 25],
                                  "translation": [0.8, 2.8, 0.8],
                                  "scale": [1.35, 1.35, 1.35]},
        "firstperson_lefthand": {"rotation": [0, 90, -25],
                                 "translation": [0.8, 2.8, 0.8],
                                 "scale": [1.35, 1.35, 1.35]},
        "ground": {"translation": [0, 2, 0], "scale": [0.7, 0.7, 0.7]},
        "fixed": {"rotation": [0, 180, 0], "scale": [1.0, 1.0, 1.0]},
        "gui": {"rotation": [30, 225, 0], "scale": [0.85, 0.85, 0.85]},
    }
    held_model = {
        "textures": {"all": "saomod:item/twin_wing_blade_held",
                     "particle": "saomod:item/twin_wing_blade_held"},
        "elements": elements,
        "display": display,
    }
    (MODEL_DIR / "twin_wing_blade_held.json").write_text(
        json.dumps(held_model, indent=2) + "\n")

    base = {
        "parent": "minecraft:item/handheld",
        "textures": {"layer0": "saomod:item/twin_wing_blade"},
        "display": display,
        "overrides": [{"predicate": {"saomod:held": 1},
                       "model": "saomod:item/twin_wing_blade_held"}],
    }
    (MODEL_DIR / "twin_wing_blade.json").write_text(
        json.dumps(base, indent=2) + "\n")
    print("done")


if __name__ == "__main__":
    main()
