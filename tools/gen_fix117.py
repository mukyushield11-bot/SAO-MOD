#!/usr/bin/env python3
"""fix117: material rapiers (wood/stone/iron/diamond/netherite).

16x16 pixel-art held texture (fix106 rapier style, grip on hand) +
64x64 icon (nearest upscale of the same art) + held/base models +
recipes + bettercombat weapon_attributes. Idempotent.
Note: vanilla_iron_rapier is 鉄のレイピア, distinct from the SAO
iron_rapier (アイアン・レイピア, リニアー tier).
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_fix106 as g106

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"
RECIPE = ROOT / "src/main/resources/data/saomod/recipes"
ATTR = ROOT / "src/main/resources/data/saomod/weapon_attributes"

# name -> (blade light, blade mid, blade dark, guard, recipe material)
RAPIERS = {
    "wooden_rapier": ((196, 154, 96), (160, 116, 64), (110, 78, 40),
                      (90, 62, 34), {"tag": "minecraft:planks"}),
    "stone_rapier": ((168, 168, 168), (128, 128, 128), (84, 84, 84),
                     (100, 84, 60), {"tag": "minecraft:stone_tool_materials"}),
    "vanilla_iron_rapier": ((232, 232, 232), (190, 190, 190), (128, 128, 128),
                            (212, 175, 55), {"item": "minecraft:iron_ingot"}),
    "diamond_rapier": ((150, 240, 230), (92, 219, 213), (46, 160, 160),
                       (212, 175, 55), {"item": "minecraft:diamond"}),
    "netherite_rapier": ((120, 100, 100), (84, 68, 68), (52, 42, 42),
                         (212, 175, 55), {"item": "minecraft:netherite_ingot"}),
}
HANDLE = (70, 48, 28)
HANDLE_DARK = (44, 30, 18)


def art(light, mid, dark, guard):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = im.load()
    # thin diagonal blade, tip top-right; dark edge below the light spine
    for i in range(10):
        x, y = 5 + i, 10 - i
        px[x, y] = light + (255,)
        if i < 8:
            px[x + 1, y] = dark + (255,)
        if i < 6:
            px[x, y + 1] = mid + (255,)
    px[15, 0] = light + (255,)
    # cup guard
    for x, y in ((3, 10), (4, 10), (3, 11), (4, 11), (5, 11), (4, 12)):
        px[x, y] = guard + (255,)
    px[3, 12] = dark + (255,)
    # handle + pommel (grip centre ~ (2.1, 13.5), as plain_rapier)
    px[2, 12] = HANDLE + (255,)
    px[2, 13] = HANDLE_DARK + (255,)
    px[1, 14] = HANDLE + (255,)
    px[1, 15] = guard + (255,)
    px[0, 15] = HANDLE_DARK + (255,)
    return im


def main():
    results = []
    for name, (light, mid, dark, guard, material) in RAPIERS.items():
        tex = art(light, mid, dark, guard)
        tex.save(TEX / f"{name}_held.png", optimize=True)
        tex.resize((64, 64), Image.NEAREST).save(
            TEX / f"{name}.png", optimize=True)
        g106.GRIP16[name] = (2.1, 13.5)
        model = g106.held_model(name, tex, "rapier")
        (MODEL / f"{name}_held.json").write_text(
            json.dumps(model, indent=2) + "\n")
        base = json.loads((MODEL / "plain_rapier.json").read_text())
        base["textures"]["layer0"] = f"saomod:item/{name}"
        base["overrides"][0]["model"] = f"saomod:item/{name}_held"
        (MODEL / f"{name}.json").write_text(json.dumps(base, indent=2) + "\n")
        recipe = {
            "type": "minecraft:crafting_shaped",
            "pattern": ["  M", " M ", "S  "],
            "key": {"M": material, "S": {"item": "minecraft:stick"}},
            "result": {"item": f"saomod:{name}", "count": 1},
        }
        (RECIPE / f"{name}.json").write_text(json.dumps(recipe, indent=2) + "\n")
        (ATTR / f"{name}.json").write_text(json.dumps(
            {"parent": "bettercombat:rapier",
             "attributes": {"category": "rapier"}}, indent=2) + "\n")
        results.append((name, tex))
        print(name, "elements", len(model["elements"]))
    # preview
    cell = 210
    im = Image.new("RGB", (len(results) * cell, cell + 64), (34, 38, 46))
    d = ImageDraw.Draw(im)
    d.text((10, 10), "fix117 material rapiers 16x16 held (red = grip)",
           fill=(255, 230, 150))
    for i, (name, tex) in enumerate(results):
        x = i * cell + 5
        for cy in range(0, cell - 10, 20):
            for cx in range(0, cell - 10, 20):
                if (cx // 20 + cy // 20) % 2:
                    d.rectangle([x + cx, 40 + cy, x + cx + 19, 40 + cy + 19],
                                fill=(52, 56, 66))
        t = tex.resize((192, 192), Image.NEAREST)
        im.paste(t, (x + 4, 44), t)
        gx, gy = g106.GRIP16[name]
        mx, my = x + 4 + gx * 12, 44 + gy * 12
        d.ellipse([mx - 8, my - 8, mx + 8, my + 8],
                  outline=(255, 40, 40), width=3)
        d.text((x, 40 + cell + 8), name, fill=(255, 255, 160))
    im.save(ROOT / "preview_fix117_rapiers.png")
    print("preview saved")


if __name__ == "__main__":
    main()
