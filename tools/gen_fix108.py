#!/usr/bin/env python3
"""fix108: small_sword smaller; nodachi & thin blades looked broken (black
segmented chunk) in third person.

Audit of all 37 SAO held swords (fix106 16x16): thin blades (nodachi,
rapiers, curved) are 3px wide with 2px of dark edge, and the 0.5-thick
extruded core's dark side faces dominated at TP angles -> black staircase.
Curved/great display scale (1.756/1.656) also made them oversized.

Fix: lift dark pixels on thin-blade held textures (hue preserved, floor
~85 avg), then regenerate all held models via gen_fix106 (now: core
0.5->0.2 thick, curved/great scale 1.50, nodachi 1.32, small_sword
0.85/0.68). Inventory icons untouched. Idempotent: lift only applies
below the floor.
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
import gen_fix106 as g  # noqa: E402

THIN = ("nodachi plain_rapier iron_rapier steel_rapier guards_rapier "
        "wind_fleuret taran_village_rapier chivalric_rapier wintry_stroke "
        "scimitar saber_of_santaram_knights cutlass talwar pale_edge").split()
FLOOR = 85.0


def lift(name):
    path = g.TEX / f"{name}_held.png"
    a = np.array(Image.open(path).convert("RGBA")).astype(np.float64)
    opaque = a[:, :, 3] > 0
    avg = a[:, :, :3].mean(axis=2)
    dark = opaque & (avg < FLOOR)
    if dark.any():
        # scale up preserving hue; near-black gets a slate tint
        factor = np.where(avg > 8, FLOOR / np.maximum(avg, 1), 1.0)
        rgb = a[:, :, :3] * factor[:, :, None]
        rgb = np.where((avg <= 8)[:, :, None],
                       np.array([78.0, 86.0, 100.0]), rgb)
        a[:, :, :3] = np.where(dark[:, :, None], np.clip(rgb, 0, 255),
                               a[:, :, :3])
        Image.fromarray(a.astype(np.uint8), "RGBA").save(path, optimize=True)
    print(f"{name}: lifted {int(dark.sum())} dark px")
    return int(dark.sum())


def preview():
    names = ["small_sword", "nodachi", "plain_rapier", "iron_rapier",
             "wind_fleuret", "talwar", "pale_edge", "scimitar",
             "greatsword", "object_eraser", "cutlass", "saber_of_santaram_knights"]
    import json
    cols, cell = 6, 190
    rows = (len(names) + cols - 1) // cols
    im = Image.new("RGB", (cols * cell, rows * (cell + 34) + 34), (34, 38, 46))
    d = ImageDraw.Draw(im)
    d.text((10, 10), "fix108: small_sword 0.85, nodachi 1.32 + brightened thin "
           "blades, core 0.2, curved/great 1.50", fill=(255, 230, 150))
    for i, n in enumerate(names):
        x, y = (i % cols) * cell, 34 + (i // cols) * (cell + 34)
        tex = Image.open(g.TEX / f"{n}_held.png").convert("RGBA")
        bg = Image.new("RGBA", (16, 16), (70, 76, 90, 255))
        bg.alpha_composite(tex)
        im.paste(bg.resize((cell - 10, cell - 10), Image.NEAREST), (x + 5, y))
        m = json.loads((g.MODEL / f"{n}_held.json").read_text())
        s = m["display"]["thirdperson_righthand"]["scale"][0]
        d.text((x + 5, y + cell - 4), f"{n} TP scale {s}", fill=(255, 255, 160))
    im.save(ROOT / "preview_fix108_small_nodachi.png")
    print("preview saved")


if __name__ == "__main__":
    for n in THIN:
        lift(n)
    g.main()  # regenerate all 37 held models with new scale/core
    preview()
