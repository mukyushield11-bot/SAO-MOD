#!/usr/bin/env python3
"""fix203: dungeon-wall (Immortal Object) block resources.

Each variant reuses the vanilla texture of the material it
replaces, so no new PNGs are needed (ZIP不要). Idempotent:
re-running writes byte-identical files.
"""
import json
import pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/saomod"

# registry name -> vanilla texture it mirrors
VARIANTS = {
    "dungeon_wall": "minecraft:block/stone_bricks",
    "dungeon_wall_mossy": "minecraft:block/mossy_stone_bricks",
    "dungeon_wall_cracked": "minecraft:block/cracked_stone_bricks",
    "dungeon_wall_terracotta": "minecraft:block/terracotta",
    "dungeon_wall_mossy_cobblestone": "minecraft:block/mossy_cobblestone",
    "dungeon_wall_prismarine_bricks": "minecraft:block/prismarine_bricks",
    "dungeon_wall_dark_prismarine": "minecraft:block/dark_prismarine",
    "dungeon_wall_smooth_quartz": "minecraft:block/quartz_block_bottom",
    "dungeon_wall_quartz_bricks": "minecraft:block/quartz_bricks",
    "dungeon_wall_deepslate_tiles": "minecraft:block/deepslate_tiles",
}


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n")


for name, texture in VARIANTS.items():
    write_json(ASSETS / "blockstates" / f"{name}.json",
               {"variants": {"": {"model": f"saomod:block/{name}"}}})
    write_json(ASSETS / "models/block" / f"{name}.json",
               {"parent": "minecraft:block/cube_all",
                "textures": {"all": texture}})
    write_json(ASSETS / "models/item" / f"{name}.json",
               {"parent": f"saomod:block/{name}"})

print(f"wrote {len(VARIANTS) * 3} resource files")
