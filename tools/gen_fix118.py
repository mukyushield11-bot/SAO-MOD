#!/usr/bin/env python3
"""fix118: katana + 天下五剣 (Dojigiri Yasutsuna, Onimaru Kunitsuna,
Mikazuki Munechika, Odenta Mitsuyo, Juzumaru Tsunetsugu).

16x16 pixel-art held texture (curved blade, grip on hand) + 64x64 icon
(nearest upscale) + held/base models + recipes + bettercombat
weapon_attributes (katana). Idempotent.
Recipes: katana = iron x2 diagonal + stick; named swords = shapeless
katana + signature material (gold/diamond/netherite/emerald/amethyst).
"""
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_fix106 as g106

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"
RECIPE = ROOT / "src/main/resources/data/saomod/recipes"
ATTR = ROOT / "src/main/resources/data/saomod/weapon_attributes"

# name -> (blade light, blade mid, blade dark, tsuba, handle, accent, recipe)
KATANAS = {
    # katana: red handle (user-specified); named swords are not SAO
    # weapons, design left to us.
    "katana": ((235, 238, 245), (190, 198, 210), (110, 118, 135),
               (60, 60, 70), (185, 35, 40), (120, 20, 25), None),
    "dojigiri_yasutsuna": ((250, 248, 235), (215, 205, 180), (140, 125, 95),
                           (212, 175, 55), (110, 35, 30), (255, 220, 120),
                           "minecraft:gold_ingot"),
    "onimaru_kunitsuna": ((240, 235, 250), (195, 185, 220), (115, 100, 150),
                          (70, 40, 110), (30, 25, 45), (200, 60, 70),
                          "minecraft:netherite_ingot"),
    "mikazuki_munechika": ((245, 250, 255), (200, 220, 240), (120, 150, 190),
                           (230, 190, 80), (25, 45, 110), (255, 235, 160),
                           "minecraft:diamond"),
    "odenta_mitsuyo": ((225, 230, 238), (170, 178, 195), (95, 102, 120),
                       (40, 40, 48), (20, 20, 25), (212, 175, 55),
                       "minecraft:emerald"),
    "juzumaru_tsunetsugu": ((240, 250, 245), (195, 225, 210), (115, 160, 140),
                            (190, 160, 90), (35, 90, 75), (240, 240, 230),
                            "minecraft:amethyst_shard"),
    # 村正: cursed blade -- blood-red edge accent, black/red handle
    "muramasa": ((245, 240, 240), (205, 190, 195), (150, 60, 65),
                 (45, 35, 40), (25, 20, 25), (200, 35, 45),
                 "minecraft:redstone_block"),
    # 正宗: serene blade -- pale blue-white, white/gold handle
    "masamune": ((250, 252, 255), (215, 230, 245), (150, 175, 205),
                 (212, 175, 55), (235, 230, 215), (120, 170, 220),
                 "minecraft:lapis_block"),
}
GRIP = (2.0, 13.5)


def art(light, mid, dark, tsuba, handle, accent):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = im.load()
    # curved blade: spine (light) sweeping to tip top-right, mid below,
    # dark cutting edge underneath -- slight upward curve vs straight sword
    spine = [(6, 9), (7, 8), (8, 7), (9, 6), (10, 5), (11, 4),
             (12, 3), (13, 2), (14, 1), (15, 0)]
    for x, y in spine:
        px[x, y] = light + (255,)
    for x, y in spine[:-2]:
        px[x + 1, y] = mid + (255,)
    for x, y in spine[:-4]:
        px[x + 1, y + 1] = dark + (255,)
    px[15, 1] = mid + (255,)
    # tsuba (round guard) with accent stud
    for x, y in ((4, 10), (5, 10), (4, 11), (5, 11), (3, 11)):
        px[x, y] = tsuba + (255,)
    px[4, 10] = accent + (255,)
    # wrapped handle + pommel (grip centre ~ GRIP)
    px[3, 12] = handle + (255,)
    px[2, 13] = accent + (255,)
    px[2, 12] = handle + (255,)
    px[1, 14] = handle + (255,)
    px[1, 15] = tsuba + (255,)
    px[0, 15] = handle + (255,)
    return im


def main():
    results = []
    for name, (light, mid, dark, tsuba, handle, accent, material) \
            in KATANAS.items():
        tex = art(light, mid, dark, tsuba, handle, accent)
        tex.save(TEX / f"{name}_held.png", optimize=True)
        tex.resize((64, 64), Image.NEAREST).save(
            TEX / f"{name}.png", optimize=True)
        g106.GRIP16[name] = GRIP
        g106.SCALE_OVERRIDE[name] = (1.32, 1.06)  # nodachi size
        model = g106.held_model(name, tex, "great")
        (MODEL / f"{name}_held.json").write_text(
            json.dumps(model, indent=2) + "\n")
        base = json.loads((MODEL / "nodachi.json").read_text())
        base["textures"]["layer0"] = f"saomod:item/{name}"
        base["overrides"][0]["model"] = f"saomod:item/{name}_held"
        (MODEL / f"{name}.json").write_text(json.dumps(base, indent=2) + "\n")
        if material is None:
            recipe = {
                "type": "minecraft:crafting_shaped",
                "pattern": ["  M", " M ", "S  "],
                "key": {"M": {"item": "minecraft:iron_ingot"},
                        "S": {"item": "minecraft:stick"}},
                "result": {"item": f"saomod:{name}", "count": 1},
            }
        else:
            recipe = {
                "type": "minecraft:crafting_shapeless",
                "ingredients": [{"item": "saomod:katana"},
                                {"item": material}],
                "result": {"item": f"saomod:{name}", "count": 1},
            }
        (RECIPE / f"{name}.json").write_text(json.dumps(recipe, indent=2) + "\n")
        (ATTR / f"{name}.json").write_text(json.dumps(
            {"parent": "bettercombat:katana",
             "attributes": {"category": "katana"}}, indent=2) + "\n")
        results.append((name, tex))
        print(name, "elements", len(model["elements"]))
    cell = 210
    im = Image.new("RGB", (len(results) * cell, cell + 64), (34, 38, 46))
    d = ImageDraw.Draw(im)
    d.text((10, 10), "fix118 katana + tenka goken 16x16 held (red = grip)",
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
        mx, my = x + 4 + GRIP[0] * 12, 44 + GRIP[1] * 12
        d.ellipse([mx - 8, my - 8, mx + 8, my + 8],
                  outline=(255, 40, 40), width=3)
        d.text((x, 40 + cell + 8), name, fill=(255, 255, 160))
    im.save(ROOT / "preview_fix118_katana.png")
    print("preview saved")


if __name__ == "__main__":
    main()
