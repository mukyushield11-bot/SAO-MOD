#!/usr/bin/env python3
"""fix410: vanilla-material weapons x41.

Spear / great scythe / round shield / dagger / greatsword / katana in
wood, stone, iron, gold, diamond, netherite (6 each = 36) plus
boomerang in stone..netherite (5). Original programmatic 64x64 icons,
item models and crafting recipes. Idempotent (same md5 on re-run).
Iron scythe id is vanilla_iron_scythe (iron_scythe = アイアン・サイズ
already exists, same precedent as vanilla_iron_rapier).
"""
import json
import math
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/saomod"
DATA = ROOT / "src/main/resources/data/saomod"

# prefix, ja, en, main, light, dark, recipe ingredient
MATERIALS = [
    ("wooden", "木", "Wooden", (176, 138, 82), (214, 182, 120), (110, 80, 44),
     {"tag": "minecraft:planks"}),
    ("stone", "石", "Stone", (128, 128, 128), (168, 168, 168), (82, 82, 82),
     {"tag": "minecraft:stone_tool_materials"}),
    ("iron", "鉄", "Iron", (216, 216, 216), (248, 248, 248), (140, 140, 146),
     {"item": "minecraft:iron_ingot"}),
    ("golden", "金", "Golden", (250, 208, 64), (255, 238, 140), (196, 142, 20),
     {"item": "minecraft:gold_ingot"}),
    ("diamond", "ダイヤ", "Diamond", (92, 226, 214), (178, 252, 244), (38, 156, 150),
     {"item": "minecraft:diamond"}),
    ("netherite", "ネザライト", "Netherite", (92, 78, 84), (142, 124, 130), (48, 40, 46),
     {"item": "minecraft:netherite_ingot"}),
]
# kind, ja suffix, en suffix, materials index range
KINDS = [
    ("spear", "槍", "Spear", range(6)),
    ("scythe", "大鎌", "Great Scythe", range(6)),
    ("round_shield", "丸盾", "Round Shield", range(6)),
    ("dagger", "ダガー", "Dagger", range(6)),
    ("greatsword", "大剣", "Greatsword", range(6)),
    ("boomerang", "ブーメラン", "Boomerang", range(1, 6)),
    ("katana", "刀", "Katana", range(6)),
]
HANDLE = (104, 74, 42, 255)
HANDLE_DARK = (66, 44, 24, 255)
OUTLINE = (28, 24, 22, 255)


def item_id(prefix, kind):
    if prefix == "iron" and kind == "scythe":
        return "vanilla_iron_scythe"
    return f"{prefix}_{kind}"


def rgba(c):
    return c + (255,)


def line(d, pts, color, width):
    d.line(pts, fill=color, width=width, joint="curve")


def blade_poly(d, main, light, dark, pts):
    d.polygon(pts, fill=rgba(main), outline=OUTLINE)
    cx = sum(p[0] for p in pts) / len(pts)
    cy = sum(p[1] for p in pts) / len(pts)
    inner = [(cx + (x - cx) * 0.55, cy + (y - cy) * 0.55) for x, y in pts]
    d.polygon(inner, fill=rgba(light))


def draw(kind, main, light, dark):
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    M, L, D = rgba(main), rgba(light), rgba(dark)
    if kind == "spear":
        line(d, [(8, 56), (42, 22)], OUTLINE, 8)
        line(d, [(8, 56), (42, 22)], HANDLE, 5)
        line(d, [(14, 50), (38, 26)], HANDLE_DARK, 2)
        blade_poly(d, main, light, dark,
                   [(38, 28), (59, 3), (57, 22), (47, 32)])
        line(d, [(45, 25), (56, 9)], L, 2)
        d.ellipse([38, 24, 46, 32], fill=D, outline=OUTLINE)
    elif kind == "scythe":
        line(d, [(10, 58), (36, 12)], OUTLINE, 8)
        line(d, [(10, 58), (36, 12)], HANDLE, 5)
        line(d, [(16, 50), (34, 18)], HANDLE_DARK, 2)
        pts = []
        for i in range(21):
            t = i / 20
            x = (1 - t) ** 2 * 34 + 2 * (1 - t) * t * 60 + t * t * 58
            y = (1 - t) ** 2 * 12 + 2 * (1 - t) * t * 4 + t * t * 36
            pts.append((x, y))
        line(d, pts, OUTLINE, 11)
        line(d, pts, M, 8)
        line(d, [(x, y - 2) for x, y in pts[:16]], L, 3)
        d.polygon([(54, 30), (60, 42), (52, 38)], fill=M, outline=OUTLINE)
        d.ellipse([31, 9, 41, 19], fill=D, outline=OUTLINE)
    elif kind == "round_shield":
        d.ellipse([4, 4, 60, 60], fill=M, outline=OUTLINE, width=3)
        d.ellipse([10, 10, 54, 54], fill=D)
        d.ellipse([14, 14, 50, 50], fill=M)
        for a in range(0, 360, 45):
            x = 32 + 21 * math.cos(math.radians(a))
            y = 32 + 21 * math.sin(math.radians(a))
            line(d, [(32, 32), (x, y)], D, 2)
            d.ellipse([x - 3, y - 3, x + 3, y + 3], fill=L, outline=OUTLINE)
        d.ellipse([23, 23, 41, 41], fill=L, outline=OUTLINE, width=2)
        d.ellipse([27, 27, 37, 37], fill=D, outline=OUTLINE)
        d.ellipse([29, 29, 35, 35], fill=L)
    elif kind == "dagger":
        line(d, [(12, 52), (27, 37)], OUTLINE, 9)
        line(d, [(12, 52), (27, 37)], HANDLE_DARK, 6)
        line(d, [(20, 44), (30, 34)], D, 7)  # guard
        blade_poly(d, main, light, dark,
                   [(28, 38), (52, 12), (58, 6), (40, 30), (34, 34)])
        line(d, [(36, 32), (52, 14)], L, 2)
        d.ellipse([8, 50, 16, 58], fill=D, outline=OUTLINE)
    elif kind == "greatsword":
        line(d, [(8, 56), (22, 42)], OUTLINE, 9)
        line(d, [(8, 56), (22, 42)], HANDLE_DARK, 6)
        line(d, [(14, 36), (30, 50)], D, 7)  # crossguard
        blade_poly(d, main, light, dark,
                   [(24, 44), (48, 8), (58, 4), (58, 16), (38, 46)])
        line(d, [(32, 40), (52, 12)], D, 3)
        line(d, [(36, 38), (54, 14)], L, 2)
        d.ellipse([5, 53, 14, 62], fill=D, outline=OUTLINE)
    elif kind == "boomerang":
        pts = [(12, 12), (32, 38), (52, 12)]
        line(d, pts, OUTLINE, 16)
        line(d, pts, M, 12)
        line(d, [(15, 13), (32, 34), (49, 13)], L, 4)
        for x, y in [(14, 14), (50, 14)]:
            d.ellipse([x - 4, y - 4, x + 4, y + 4], fill=D, outline=OUTLINE)
        d.ellipse([27, 30, 37, 40], fill=D, outline=OUTLINE)
        d.ellipse([30, 33, 34, 37], fill=L)
    elif kind == "katana":
        pts = []
        for i in range(21):
            t = i / 20
            x = (1 - t) ** 2 * 27 + 2 * (1 - t) * t * 44 + t * t * 59
            y = (1 - t) ** 2 * 37 + 2 * (1 - t) * t * 22 + t * t * 5
            pts.append((x, y))
        line(d, pts, OUTLINE, 9)
        line(d, pts, M, 6)
        line(d, [(x, y - 2) for x, y in pts], L, 2)
        d.ellipse([19, 32, 31, 44], fill=D, outline=OUTLINE)  # tsuba
        line(d, [(10, 54), (23, 41)], OUTLINE, 9)
        line(d, [(10, 54), (23, 41)], HANDLE_DARK, 6)
        for t in (0.25, 0.5, 0.75):
            x, y = 10 + 13 * t, 54 - 13 * t
            line(d, [(x - 3, y - 3), (x + 3, y + 3)], L, 2)
    return img


DISPLAY_BIG = {
    "thirdperson_righthand": {"rotation": [0, -90, 55],
        "translation": [-3.859, 6.702, 7.151], "scale": [2.0, 2.0, 2.0]},
    "thirdperson_lefthand": {"rotation": [0, 90, -55],
        "translation": [-3.859, 6.702, 7.151], "scale": [2.0, 2.0, 2.0]},
    "firstperson_righthand": {"rotation": [0, -90, 25],
        "translation": [-1.219, 8.239, 7.73], "scale": [1.6, 1.6, 1.6]},
    "firstperson_lefthand": {"rotation": [0, 90, -25],
        "translation": [-1.219, 8.239, 7.73], "scale": [1.6, 1.6, 1.6]},
}
DISPLAY_SHIELD = {
    "thirdperson_righthand": {"rotation": [0, -90, 0],
        "translation": [0, 2.4, 1.2], "scale": [2.15, 2.15, 2.15]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0],
        "translation": [0, 2.4, 1.2], "scale": [2.15, 2.15, 2.15]},
    "firstperson_righthand": {"rotation": [0, -90, 0],
        "translation": [0, -3.2, 0], "scale": [0.95, 0.95, 0.95]},
    "firstperson_lefthand": {"rotation": [0, 90, 0],
        "translation": [0, -3.2, 0], "scale": [0.95, 0.95, 0.95]},
    "ground": {"translation": [0, 2, 0], "scale": [0.9, 0.9, 0.9]},
    "fixed": {"rotation": [0, 180, 0], "scale": [1.4, 1.4, 1.4]},
    "gui": {"scale": [1.0, 1.0, 1.0]},
}
DISPLAY_SHIELD_BLOCKING = dict(DISPLAY_SHIELD)
DISPLAY_SHIELD_BLOCKING["firstperson_righthand"] = {
    "rotation": [0, -90, 0], "translation": [0.5, -0.5, 0],
    "scale": [1.15, 1.15, 1.15]}
DISPLAY_SHIELD_BLOCKING["firstperson_lefthand"] = {
    "rotation": [0, 90, 0], "translation": [-0.5, -0.5, 0],
    "scale": [1.15, 1.15, 1.15]}

# kind -> (pattern, extra keys beyond M/S)
RECIPES = {
    "spear": (["M", "S", "S"], {}),
    "scythe": ([" MM", "  S", " S "], {}),
    "round_shield": (["MMM", "MSM", "MMM"], {}),
    "dagger": ([" M", "S "], {}),
    "greatsword": ([" MM", " MM", "S  "], {}),
    "boomerang": (["MM ", " MM", "  M"], {}),
    "katana": (["  M", " M ", "SL "],
               {"L": {"item": "minecraft:leather"}}),
}


def write_json(path, obj):
    path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n")


def main():
    tex_dir = ASSETS / "textures/item"
    model_dir = ASSETS / "models/item"
    recipe_dir = DATA / "recipes"
    entries = []
    for kind, ja_suf, en_suf, rng in KINDS:
        for i in rng:
            prefix, ja, en, main_c, light, dark, ingredient = MATERIALS[i]
            iid = item_id(prefix, kind)
            draw(kind, main_c, light, dark).save(tex_dir / f"{iid}.png")
            if kind == "round_shield":
                model = {"parent": "minecraft:item/generated",
                         "textures": {"layer0": f"saomod:item/{iid}"},
                         "display": DISPLAY_SHIELD,
                         "overrides": [{"predicate": {"minecraft:blocking": 1},
                                        "model": f"saomod:item/{iid}_blocking"}]}
                write_json(model_dir / f"{iid}.json", model)
                write_json(model_dir / f"{iid}_blocking.json",
                           {"parent": "minecraft:item/generated",
                            "textures": {"layer0": f"saomod:item/{iid}"},
                            "display": DISPLAY_SHIELD_BLOCKING})
            else:
                model = {"parent": "minecraft:item/handheld",
                         "textures": {"layer0": f"saomod:item/{iid}"}}
                if kind in ("katana", "greatsword", "dagger"):
                    model["display"] = DISPLAY_BIG
                write_json(model_dir / f"{iid}.json", model)
            pattern, extra = RECIPES[kind]
            key = {"M": ingredient, "S": {"item": "minecraft:stick"}}
            key.update(extra)
            if kind == "boomerang":
                key = {"M": ingredient}
            write_json(recipe_dir / f"{iid}.json", {
                "type": "minecraft:crafting_shaped",
                "pattern": pattern, "key": key,
                "result": {"item": f"saomod:{iid}", "count": 1}})
            entries.append((iid, f"{ja}の{ja_suf}", f"{en} {en_suf}"))
    assert len(entries) == 41, len(entries)

    # lang: insert after iron_scythe line if missing (idempotent)
    for lang, idx in (("ja_jp", 1), ("en_us", 2)):
        path = ASSETS / f"lang/{lang}.json"
        text = path.read_text()
        add = [e for e in entries if f'"item.saomod.{e[0]}"' not in text]
        if add:
            anchor = next(l for l in text.splitlines()
                          if '"item.saomod.iron_scythe"' in l)
            block = "\n".join(
                f'  "item.saomod.{e[0]}": "{e[idx]}",' for e in add)
            text = text.replace(anchor, anchor + "\n" + block, 1)
            path.write_text(text)
        json.loads(path.read_text())  # valid JSON

    # preview: 7 rows x 6 cols
    cell, label_h = 96, 18
    prev = Image.new("RGBA", (6 * cell, 7 * (cell + label_h)), (32, 32, 38, 255))
    d = ImageDraw.Draw(prev)
    font = ImageFont.load_default()
    for r, (kind, ja_suf, en_suf, rng) in enumerate(KINDS):
        for c in range(6):
            x, y = c * cell, r * (cell + label_h)
            d.rectangle([x + 2, y + 2, x + cell - 3, y + cell - 3],
                        fill=(52, 52, 62, 255), outline=(90, 90, 104, 255))
            if c in rng:
                iid = item_id(MATERIALS[c][0], kind)
                icon = Image.open(tex_dir / f"{iid}.png").resize(
                    (cell - 16, cell - 16), Image.NEAREST)
                prev.alpha_composite(icon, (x + 8, y + 8))
                d.text((x + 6, y + cell + 3), iid, fill=(230, 230, 230),
                       font=font)
    prev.save(ROOT / "preview_fix410_material_weapons.png")
    print("fix410: 41 weapons generated")


if __name__ == "__main__":
    main()
