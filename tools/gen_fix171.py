#!/usr/bin/env python3
"""fix171: 総督府 equipment workbench + gun attachments.

Generates attachment item textures/models (11), workbench block
texture/model/blockstate/loot/recipe, and a preview. Idempotent.
Structure placement lives in gen_fix166.py (town hall + shops).
"""
import json
import os

ROOT = os.path.join(os.path.dirname(__file__), "..")
ASSETS = os.path.join(ROOT, "src/main/resources/assets/saomod")
DATA = os.path.join(ROOT, "src/main/resources/data/saomod")

ATTACHMENTS = [
    "red_dot_sight", "variable_scope", "suppressor", "compensator",
    "vertical_grip", "laser_sight", "bipod", "extended_magazine",
    "quickdraw_magazine", "tactical_stock", "lightweight_stock",
]

DARK = (28, 32, 40, 255)
STEEL = (150, 160, 172, 255)
TEAL = (46, 230, 200, 255)
RED = (235, 60, 60, 255)
GOLD = (240, 200, 80, 255)


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")


def draw_attachment(name, path):
    from PIL import Image, ImageDraw
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    dr = ImageDraw.Draw(img)
    if name == "red_dot_sight":
        dr.rectangle([18, 42, 46, 50], fill=DARK, outline=STEEL, width=2)
        dr.rectangle([22, 16, 42, 42], outline=STEEL, width=4)
        dr.ellipse([29, 26, 35, 32], fill=RED)
    elif name == "variable_scope":
        dr.rectangle([8, 26, 56, 38], fill=DARK, outline=STEEL, width=2)
        dr.rectangle([8, 22, 18, 42], fill=DARK, outline=TEAL, width=2)
        dr.rectangle([46, 22, 56, 42], fill=DARK, outline=TEAL, width=2)
        dr.rectangle([28, 16, 36, 26], fill=DARK, outline=STEEL, width=2)
        dr.line([52, 27, 52, 37], fill=TEAL, width=3)
    elif name == "suppressor":
        dr.rounded_rectangle([6, 24, 58, 40], radius=8, fill=DARK,
                             outline=STEEL, width=2)
        for x in (16, 26, 36, 46):
            dr.line([x, 26, x, 38], fill=STEEL, width=2)
        dr.ellipse([52, 28, 58, 36], fill=(8, 8, 10, 255))
    elif name == "compensator":
        dr.rectangle([10, 24, 54, 40], fill=DARK, outline=STEEL, width=2)
        for x in (20, 30, 40):
            dr.rectangle([x, 18, x + 5, 30], fill=GOLD)
        dr.ellipse([48, 28, 54, 36], fill=(8, 8, 10, 255))
    elif name == "vertical_grip":
        dr.rectangle([14, 14, 50, 22], fill=DARK, outline=STEEL, width=2)
        dr.polygon([(26, 22), (38, 22), (36, 52), (28, 52)],
                   fill=DARK, outline=STEEL)
        for y in (30, 38, 46):
            dr.line([27, y, 37, y], fill=TEAL, width=2)
    elif name == "laser_sight":
        dr.rectangle([16, 22, 42, 42], fill=DARK, outline=STEEL, width=2)
        dr.ellipse([34, 28, 42, 36], fill=RED)
        dr.line([42, 32, 60, 32], fill=RED, width=3)
        dr.rectangle([22, 42, 36, 50], fill=DARK, outline=STEEL, width=2)
    elif name == "bipod":
        dr.rectangle([24, 12, 40, 24], fill=DARK, outline=STEEL, width=2)
        dr.line([28, 24, 14, 54], fill=STEEL, width=5)
        dr.line([36, 24, 50, 54], fill=STEEL, width=5)
        dr.line([8, 56, 20, 56], fill=DARK, width=4)
        dr.line([44, 56, 56, 56], fill=DARK, width=4)
    elif name == "extended_magazine":
        dr.polygon([(24, 8), (40, 8), (44, 52), (28, 56)],
                   fill=DARK, outline=STEEL)
        for y in (18, 28, 38, 48):
            dr.line([26, y, 42, y - 2], fill=TEAL, width=2)
    elif name == "quickdraw_magazine":
        dr.polygon([(24, 12), (40, 12), (42, 44), (28, 48)],
                   fill=DARK, outline=STEEL)
        dr.polygon([(46, 14), (56, 24), (48, 24), (54, 38),
                    (40, 30), (46, 30)], fill=GOLD)
    elif name == "tactical_stock":
        dr.polygon([(8, 20), (34, 24), (34, 34), (18, 38),
                    (18, 50), (8, 50)], fill=DARK, outline=STEEL)
        dr.rectangle([34, 24, 56, 32], fill=DARK, outline=STEEL, width=2)
        dr.line([12, 26, 12, 46], fill=TEAL, width=3)
    elif name == "lightweight_stock":
        dr.polygon([(10, 22), (34, 26), (34, 32), (20, 36),
                    (20, 48), (10, 48)], outline=STEEL, width=3)
        dr.rectangle([34, 25, 56, 31], outline=STEEL, width=3)
        dr.line([24, 28, 30, 34], fill=TEAL, width=2)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    return img


def draw_workbench(path):
    from PIL import Image, ImageDraw
    img = Image.new("RGBA", (64, 64), (24, 28, 36, 255))
    dr = ImageDraw.Draw(img)
    dr.rectangle([0, 0, 63, 63], outline=TEAL, width=3)
    dr.rectangle([6, 6, 57, 26], fill=(14, 18, 24, 255),
                 outline=STEEL, width=2)
    # gun silhouette on the screen
    dr.rectangle([14, 15, 44, 19], fill=STEEL)
    dr.rectangle([40, 12, 48, 16], fill=STEEL)
    dr.polygon([(24, 19), (30, 19), (32, 25), (26, 25)], fill=STEEL)
    dr.ellipse([49, 14, 53, 18], fill=RED)
    for i, x in enumerate((10, 22, 34, 46)):
        dr.rectangle([x, 34, x + 8, 42], outline=TEAL, width=2)
    dr.rectangle([10, 48, 54, 54], fill=(30, 92, 80, 255),
                 outline=TEAL, width=2)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    return img


def preview(icons, bench):
    from PIL import Image, ImageDraw
    img = Image.new("RGB", (980, 560), (16, 18, 24))
    dr = ImageDraw.Draw(img)
    dr.text((20, 14), "fix171 GGO workbench + attachments",
            fill=(255, 255, 255))
    dr.text((20, 34), "Glocken hall/shop: enhance +0..+10 (credits), "
            "repair, swap 5 attachment slots", fill=(159, 184, 178))
    dr.text((20, 50), "Stacia window: same attachment slots under "
            "detail panels", fill=(159, 184, 178))
    # workbench block + mock panel
    img.paste(bench.resize((160, 160), Image.NEAREST), (20, 84), bench.resize((160, 160), Image.NEAREST))
    dr.rectangle([210, 84, 950, 300], fill=(26, 30, 38),
                 outline=TEAL, width=2)
    dr.text((230, 98), "EQUIPMENT", fill=(255, 255, 255))
    dr.rectangle([230, 122, 306, 198], fill=(18, 22, 29),
                 outline=TEAL, width=2)
    dr.text((238, 210), "AK47 +5", fill=GOLD)
    dr.text((230, 232), "stats shown", fill=(159, 184, 178))
    slots = ["OPTIC", "MUZZLE", "UNDER", "MAG", "STOCK"]
    chosen = ["variable_scope", "suppressor", "vertical_grip",
              "extended_magazine", "tactical_stock"]
    for i, (label, name) in enumerate(zip(slots, chosen)):
        x = 350 + i * 118
        dr.text((x, 98), label, fill=(159, 184, 178))
        dr.rectangle([x, 122, x + 76, 198], fill=(18, 22, 29),
                     outline=(30, 122, 108), width=2)
        icon = icons[name].resize((64, 64), Image.NEAREST)
        img.paste(icon, (x + 6, 128), icon)
    dr.rectangle([350, 232, 590, 268], fill=(30, 92, 80), outline=TEAL)
    dr.text((380, 244), "ENHANCE +6 : 60 credits", fill=(255, 255, 255))
    dr.rectangle([620, 232, 860, 268], fill=(42, 46, 54),
                 outline=(30, 122, 108))
    dr.text((680, 244), "REPAIR", fill=(255, 255, 255))
    # all attachment icons
    dr.text((20, 330), "attachments (sold by Glocken item merchant):",
            fill=(255, 255, 255))
    for i, name in enumerate(ATTACHMENTS):
        x = 20 + (i % 6) * 158
        y = 360 + (i // 6) * 96
        icon = icons[name].resize((64, 64), Image.NEAREST)
        img.paste(icon, (x, y), icon)
        dr.text((x + 68, y + 24), name.replace("_", "\n"),
                fill=(200, 220, 215))
    img.save(os.path.join(ROOT, "preview_fix171_workbench.png"))


def main():
    icons = {}
    for name in ATTACHMENTS:
        icons[name] = draw_attachment(
            name, os.path.join(ASSETS, f"textures/item/{name}.png"))
        write_json(os.path.join(ASSETS, f"models/item/{name}.json"), {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"saomod:item/{name}"},
        })
    bench = draw_workbench(
        os.path.join(ASSETS, "textures/block/ggo_workbench.png"))
    write_json(os.path.join(ASSETS, "models/block/ggo_workbench.json"), {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": "saomod:block/ggo_workbench"},
    })
    write_json(os.path.join(ASSETS, "models/item/ggo_workbench.json"), {
        "parent": "saomod:block/ggo_workbench",
    })
    write_json(os.path.join(ASSETS, "blockstates/ggo_workbench.json"), {
        "variants": {"": {"model": "saomod:block/ggo_workbench"}},
    })
    write_json(os.path.join(DATA, "loot_tables/blocks/ggo_workbench.json"), {
        "type": "minecraft:block",
        "pools": [{
            "rolls": 1,
            "entries": [{"type": "minecraft:item",
                         "name": "saomod:ggo_workbench"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}],
        }],
    })
    write_json(os.path.join(DATA, "recipes/ggo_workbench.json"), {
        "type": "minecraft:crafting_shaped",
        "pattern": ["IDI", "RSR", "III"],
        "key": {
            "I": {"item": "minecraft:iron_ingot"},
            "D": {"item": "minecraft:diamond"},
            "R": {"item": "minecraft:redstone"},
            "S": {"item": "minecraft:smithing_table"},
        },
        "result": {"item": "saomod:ggo_workbench", "count": 1},
    })
    preview(icons, bench)
    print("fix171 generated:", len(ATTACHMENTS), "attachments + workbench")


if __name__ == "__main__":
    main()
