#!/usr/bin/env python3
"""fix159: 妖精バイオーム (saomod:fairy_forest) + 妖精の村 (saomod:fairy_village) 生成。

- バイオームJSON / 構造JSON / テンプレートプール / タグ
- 村の構造物NBT (town_center / street / street_cross / street_end / house_1..3)
- プレビューPNG (真上から見た配置図)
再実行で同じ結果になる (冪等)。
"""
import gzip
import json
import os
import struct

ROOT = os.path.join(os.path.dirname(__file__), "..")
DATA = os.path.join(ROOT, "src/main/resources/data")
STRUCT_DIR = os.path.join(DATA, "saomod/structures/village/fairy")

# ---------------------------------------------------------------- NBT writer
# tag = (type_id, value); compound value = dict, list value = (elem_type, [values])

def B(v): return (1, int(v))
def S(v): return (2, int(v))
def I(v): return (3, int(v))
def L(v): return (4, int(v))
def F(v): return (5, float(v))
def D(v): return (6, float(v))
def STR(v): return (8, str(v))
def LIST(elem_type, values): return (9, (elem_type, list(values)))
def COMP(d): return (10, dict(d))
def IARR(v): return (11, list(v))

def _enc_str(s):
    b = s.encode("utf-8")
    return struct.pack(">H", len(b)) + b

def _enc_payload(tid, v):
    if tid == 1: return struct.pack(">b", v)
    if tid == 2: return struct.pack(">h", v)
    if tid == 3: return struct.pack(">i", v)
    if tid == 4: return struct.pack(">q", v)
    if tid == 5: return struct.pack(">f", v)
    if tid == 6: return struct.pack(">d", v)
    if tid == 8: return _enc_str(v)
    if tid == 9:
        et, vals = v
        out = bytes([et]) + struct.pack(">i", len(vals))
        for x in vals:
            out += _enc_payload(et, x)
        return out
    if tid == 10:
        out = b""
        for name, (t2, v2) in v.items():
            out += bytes([t2]) + _enc_str(name) + _enc_payload(t2, v2)
        return out + b"\x00"
    if tid == 11:
        return struct.pack(">i", len(v)) + b"".join(struct.pack(">i", x) for x in v)
    raise ValueError(tid)

def write_nbt(path, root_compound):
    raw = bytes([10]) + _enc_str("") + _enc_payload(10, root_compound[1])
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as fh:
        with gzip.GzipFile(filename="", mode="wb", compresslevel=9, fileobj=fh, mtime=0) as f:
            f.write(raw)

# ---------------------------------------------------------------- structure builder

class Piece:
    def __init__(self, sx, sy, sz):
        self.size = (sx, sy, sz)
        self.blocks = {}   # (x,y,z) -> (name, props dict, nbt compound or None)
        self.entities = [] # (pos tuple float, nbt compound)
        for x in range(sx):
            for y in range(sy):
                for z in range(sz):
                    self.blocks[(x, y, z)] = ("minecraft:air", {}, None)

    def set(self, x, y, z, name, props=None, nbt=None):
        if 0 <= x < self.size[0] and 0 <= y < self.size[1] and 0 <= z < self.size[2]:
            self.blocks[(x, y, z)] = (name, props or {}, nbt)

    def fill(self, x0, y0, z0, x1, y1, z1, name, props=None):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.set(x, y, z, name, props)

    def jigsaw(self, x, y, z, facing, name, target, pool, final_state="minecraft:structure_void"):
        self.set(x, y, z, "minecraft:jigsaw",
                 {"orientation": facing + "_up"},
                 COMP({
                     "id": STR("minecraft:jigsaw"),
                     "name": STR(name),
                     "target": STR(target),
                     "pool": STR(pool),
                     "final_state": STR(final_state),
                     "joint": STR("aligned"),
                 }))

    def entity(self, x, y, z, nbt):
        self.entities.append(((float(x), float(y), float(z)), nbt))

    def villager(self, x, y, z, profession):
        self.entity(x, y, z, COMP({
            "id": STR("minecraft:villager"),
            "VillagerData": COMP({
                "profession": STR("minecraft:" + profession),
                "level": I(1),
                "type": STR("minecraft:plains"),
            }),
        }))

    def save(self, path):
        palette = []
        index = {}
        blocks = []
        for (x, y, z) in sorted(self.blocks, key=lambda p: (p[1], p[2], p[0])):
            name, props, nbt = self.blocks[(x, y, z)]
            key = (name, tuple(sorted(props.items())))
            if key not in index:
                index[key] = len(palette)
                entry = {"Name": STR(name)}
                if props:
                    entry["Properties"] = COMP({k: STR(v) for k, v in props.items()})
                palette.append(COMP(entry))
            blk = {"pos": LIST(3, [x, y, z]), "state": I(index[key])}
            if nbt is not None:
                blk["nbt"] = nbt
            blocks.append(COMP(blk))
        entities = []
        for (x, y, z), nbt in self.entities:
            entities.append(COMP({
                "pos": LIST(6, [x, y, z]),
                "blockPos": LIST(3, [int(x), int(y), int(z)]),
                "nbt": nbt,
            }))
        root = COMP({
            "DataVersion": I(3465),
            "size": LIST(3, list(self.size)),
            "palette": LIST(10, [p[1] for p in palette]),
            "blocks": LIST(10, [b[1] for b in blocks]),
            "entities": LIST(10, [e[1] for e in entities]),
        })
        write_nbt(path, root)

STREET = "saomod:street"
BUILDING = "saomod:building"
POOL_STREETS = "saomod:village/fairy/streets"
POOL_HOUSES = "saomod:village/fairy/houses"
POOL_TERMINATORS = "saomod:village/fairy/terminators"

def stairs(facing):
    return {"facing": facing, "half": "bottom", "shape": "straight", "waterlogged": "false"}

def slab(kind="bottom"):
    return {"type": kind, "waterlogged": "false"}

# ---------------------------------------------------------------- town center

def town_center():
    p = Piece(11, 8, 11)
    # plaza floor
    for x in range(11):
        for z in range(11):
            edge = x in (0, 10) or z in (0, 10)
            name = "minecraft:mossy_cobblestone" if (x + z) % 4 == 0 else "minecraft:cobblestone"
            if edge:
                name = "minecraft:stone_bricks"
            p.set(x, 0, z, name)
    # pink petals scattered
    for (x, z) in [(2, 3), (8, 2), (3, 8), (7, 8), (2, 6), (8, 6)]:
        p.set(x, 1, z, "minecraft:pink_petals", {"facing": "north", "flower_amount": "2"})
    # well 3x3 center (4..6, 4..6)
    for x in range(4, 7):
        for z in range(4, 7):
            if x == 5 and z == 5:
                p.set(x, 0, z, "minecraft:water", {"level": "0"})
            else:
                p.set(x, 1, z, "minecraft:cobblestone_wall")
    for (x, z) in [(4, 4), (6, 4), (4, 6), (6, 6)]:
        p.set(x, 2, z, "minecraft:cherry_fence")
        p.set(x, 3, z, "minecraft:cherry_fence")
    p.fill(3, 4, 3, 7, 4, 7, "minecraft:cherry_slab", slab("bottom"))
    p.fill(4, 5, 4, 6, 5, 6, "minecraft:cherry_leaves",
           {"persistent": "true", "distance": "1", "waterlogged": "false"})
    p.set(5, 5, 5, "minecraft:cherry_log", {"axis": "y"})
    p.set(5, 6, 5, "minecraft:amethyst_cluster", {"facing": "up", "waterlogged": "false"})
    p.set(5, 3, 5, "minecraft:lantern", {"hanging": "true", "waterlogged": "false"})
    # bell post
    p.set(8, 1, 8, "minecraft:cherry_log", {"axis": "y"})
    p.set(8, 2, 8, "minecraft:cherry_log", {"axis": "y"})
    p.set(8, 3, 8, "minecraft:bell", {"attachment": "floor", "facing": "north", "powered": "false"})
    # corner cherry trees
    for (cx, cz) in [(1, 1), (9, 1), (1, 9), (9, 9)]:
        p.set(cx, 0, cz, "minecraft:grass_block")
        for y in range(1, 4):
            p.set(cx, y, cz, "minecraft:cherry_log", {"axis": "y"})
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                if dx == 0 and dz == 0:
                    continue
                p.set(cx + dx, 4, cz + dz, "minecraft:cherry_leaves",
                      {"persistent": "true", "distance": "1", "waterlogged": "false"})
        p.set(cx, 5, cz, "minecraft:cherry_leaves",
              {"persistent": "true", "distance": "1", "waterlogged": "false"})
        p.set(cx, 3, cz, "minecraft:lantern", {"hanging": "false", "waterlogged": "false"})
    # flower beds near edges
    for (x, z, f) in [(2, 1, "minecraft:pink_tulip"), (8, 1, "minecraft:azure_bluet"),
                      (1, 3, "minecraft:flowering_azalea"), (9, 7, "minecraft:flowering_azalea"),
                      (3, 9, "minecraft:allium"), (7, 9, "minecraft:pink_tulip")]:
        p.set(x, 0, z, "minecraft:grass_block")
        p.set(x, 1, z, f)
    # street connectors
    p.jigsaw(5, 1, 0, "north", STREET, STREET, POOL_STREETS)
    p.jigsaw(5, 1, 10, "south", STREET, STREET, POOL_STREETS)
    p.jigsaw(0, 1, 5, "west", STREET, STREET, POOL_STREETS)
    p.jigsaw(10, 1, 5, "east", STREET, STREET, POOL_STREETS)
    # residents
    p.entity(2.5, 1, 5.5, COMP({"id": STR("minecraft:iron_golem"), "PlayerCreated": B(0)}))
    p.villager(7.5, 1, 3.5, "farmer")
    p.villager(3.5, 1, 7.5, "none")
    p.entity(8.5, 1, 5.5, COMP({"id": STR("minecraft:cat"), "CatType": STR("minecraft:tabby")}))
    return p

# ---------------------------------------------------------------- streets

def _street_base(p, length):
    for x in range(7):
        for z in range(length):
            if x in (2, 3, 4):
                name = "minecraft:dirt_path"
            elif x in (1, 5):
                name = "minecraft:gravel" if (x + z) % 3 else "minecraft:cobblestone"
            else:
                name = "minecraft:grass_block"
            p.set(x, 0, z, name)
    # lantern posts
    for (x, z) in [(1, 2), (5, length - 3)]:
        p.set(x, 1, z, "minecraft:cherry_fence")
        p.set(x, 2, z, "minecraft:cherry_fence")
        p.set(x, 3, z, "minecraft:lantern", {"hanging": "false", "waterlogged": "false"})
    # flowers on grass edges
    flowers = ["minecraft:pink_tulip", "minecraft:azure_bluet", "minecraft:dandelion",
               "minecraft:allium", "minecraft:flowering_azalea"]
    for i, z in enumerate(range(1, length - 1, 2)):
        p.set(0, 1, z, flowers[i % len(flowers)])
        p.set(6, 1, z + 1 if z + 1 < length else z, flowers[(i + 2) % len(flowers)])
    for (x, z) in [(2, 3), (4, length - 4)]:
        p.set(x, 1, z, "minecraft:pink_petals", {"facing": "east", "flower_amount": "1"})

def street():
    p = Piece(7, 5, 11)
    _street_base(p, 11)
    p.jigsaw(3, 1, 0, "north", STREET, STREET, POOL_TERMINATORS)
    p.jigsaw(3, 1, 10, "south", STREET, STREET, POOL_STREETS)
    p.jigsaw(0, 1, 5, "west", BUILDING, BUILDING, POOL_HOUSES)
    p.jigsaw(6, 1, 5, "east", BUILDING, BUILDING, POOL_HOUSES)
    return p

def street_cross():
    p = Piece(7, 5, 11)
    _street_base(p, 11)
    p.jigsaw(3, 1, 0, "north", STREET, STREET, POOL_TERMINATORS)
    p.jigsaw(3, 1, 10, "south", STREET, STREET, POOL_STREETS)
    p.jigsaw(0, 1, 5, "west", STREET, STREET, POOL_STREETS)
    p.jigsaw(6, 1, 5, "east", STREET, STREET, POOL_STREETS)
    return p

def street_end():
    p = Piece(7, 5, 6)
    _street_base(p, 6)
    # roundabout end: lantern + bench + amethyst
    p.set(3, 1, 4, "minecraft:cherry_fence")
    p.set(3, 2, 4, "minecraft:cherry_fence")
    p.set(3, 3, 4, "minecraft:lantern", {"hanging": "false", "waterlogged": "false"})
    p.set(2, 1, 5, "minecraft:cherry_stairs", stairs("north"))
    p.set(4, 1, 5, "minecraft:cherry_stairs", stairs("north"))
    p.set(3, 1, 5, "minecraft:flowering_azalea")
    p.jigsaw(3, 1, 0, "north", STREET, STREET, POOL_TERMINATORS)
    return p

# ---------------------------------------------------------------- houses

def house(variant):
    """7x8x7, door on west wall (x=1, z=3), entry jigsaw at (0,1,3) facing west."""
    p = Piece(7, 8, 7)
    wall = {1: "minecraft:cherry_planks", 2: "minecraft:birch_planks", 3: "minecraft:oak_planks"}[variant]
    roof_stairs = {1: "minecraft:cherry_stairs", 2: "minecraft:cherry_stairs", 3: "minecraft:dark_oak_stairs"}[variant]
    roof_slab = {1: "minecraft:cherry_slab", 2: "minecraft:cherry_slab", 3: "minecraft:dark_oak_slab"}[variant]
    log = {1: "minecraft:cherry_log", 2: "minecraft:birch_log", 3: "minecraft:oak_log"}[variant]
    bed = {1: "minecraft:pink_bed", 2: "minecraft:white_bed", 3: "minecraft:red_bed"}[variant]

    # floor + front step
    p.fill(1, 0, 0, 6, 0, 6, wall)
    p.fill(0, 0, 2, 0, 0, 4, "minecraft:cobblestone")
    p.set(0, 0, 3, "minecraft:cherry_stairs", stairs("east"))
    # walls y=1..3 (base mossy cobble, upper planks), corners logs
    for y in range(1, 4):
        base = "minecraft:mossy_cobblestone" if y == 1 else wall
        for z in range(7):
            p.set(1, y, z, base)
            p.set(6, y, z, base)
        for x in range(1, 7):
            p.set(x, y, 0, base)
            p.set(x, y, 6, base)
        for (x, z) in [(1, 0), (1, 6), (6, 0), (6, 6)]:
            p.set(x, y, z, log, {"axis": "y"})
    # door (west wall, z=3)
    p.set(1, 1, 3, "minecraft:cherry_door",
          {"facing": "east", "half": "lower", "hinge": "left", "open": "false", "powered": "false"})
    p.set(1, 2, 3, "minecraft:cherry_door",
          {"facing": "east", "half": "upper", "hinge": "left", "open": "false", "powered": "false"})
    # windows (glass pane, connections along the wall)
    for z in (1, 5):
        p.set(1, 2, z, "minecraft:glass_pane", {"north": "true", "south": "true"})
    for z in (2, 4):
        p.set(6, 2, z, "minecraft:glass_pane", {"north": "true", "south": "true"})
    p.set(3, 2, 0, "minecraft:glass_pane", {"east": "true", "west": "true"})
    p.set(3, 2, 6, "minecraft:glass_pane", {"east": "true", "west": "true"})
    # ceiling y=4 interior + roof layer 1 (perimeter stairs facing inward)
    p.fill(2, 4, 1, 5, 4, 5, wall)
    for x in range(0, 7):
        p.set(x, 4, 0, roof_stairs, stairs("south"))
        p.set(x, 4, 6, roof_stairs, stairs("north"))
    for z in range(1, 6):
        p.set(0, 4, z, roof_stairs, stairs("east"))
        p.set(6, 4, z, roof_stairs, stairs("west"))
    # roof layer 2
    p.fill(2, 5, 2, 5, 5, 4, roof_slab, slab("bottom"))
    for x in range(1, 6):
        p.set(x, 5, 1, roof_stairs, stairs("south"))
        p.set(x, 5, 5, roof_stairs, stairs("north"))
    for z in range(2, 5):
        p.set(1, 5, z, roof_stairs, stairs("east"))
        p.set(5, 5, z, roof_stairs, stairs("west"))
    # ridge + fairy accents
    p.fill(2, 6, 3, 4, 6, 3, "minecraft:cherry_leaves",
           {"persistent": "true", "distance": "1", "waterlogged": "false"})
    p.set(3, 7, 3, "minecraft:amethyst_cluster", {"facing": "up", "waterlogged": "false"})
    p.set(0, 3, 3, "minecraft:lantern", {"hanging": "true", "waterlogged": "false"})
    # interior: bed (foot x=4, head x=5, z=1, facing east)
    p.set(4, 1, 1, bed, {"facing": "east", "part": "foot", "occupied": "false"},
          COMP({"id": STR("minecraft:bed")}))
    p.set(5, 1, 1, bed, {"facing": "east", "part": "head", "occupied": "false"},
          COMP({"id": STR("minecraft:bed")}))
    # chest with village loot
    loot = {1: "minecraft:chests/village/village_plains_house",
            2: "minecraft:chests/village/village_plains_house",
            3: "minecraft:chests/village/village_armorer"}[variant]
    p.set(5, 1, 5, "minecraft:chest", {"facing": "west", "type": "single", "waterlogged": "false"},
          COMP({"id": STR("minecraft:chest"), "LootTable": STR(loot)}))
    p.set(3, 3, 3, "minecraft:lantern", {"hanging": "true", "waterlogged": "false"})
    p.set(2, 1, 5, "minecraft:crafting_table")
    if variant == 1:  # farmer
        p.set(2, 1, 1, "minecraft:composter", {"level": "0"})
        p.set(5, 1, 3, "minecraft:barrel", {"facing": "up", "open": "false"})
        p.set(4, 1, 5, "minecraft:hay_block", {"axis": "y"})
        p.set(2, 1, 2, "minecraft:potted_flowering_azalea_bush")
        profession = "farmer"
    elif variant == 2:  # librarian
        p.set(2, 1, 1, "minecraft:lectern", {"facing": "east", "has_book": "false", "powered": "false"})
        p.set(5, 1, 2, "minecraft:bookshelf")
        p.set(5, 2, 2, "minecraft:bookshelf")
        p.set(4, 1, 5, "minecraft:bookshelf")
        profession = "librarian"
    else:  # toolsmith
        p.set(2, 1, 1, "minecraft:smithing_table")
        p.set(5, 1, 3, "minecraft:grindstone", {"facing": "west", "face": "wall"})
        p.set(4, 1, 5, "minecraft:furnace", {"facing": "west", "lit": "false"})
        p.set(2, 1, 2, "minecraft:anvil", {"facing": "east"})
        profession = "toolsmith"
    p.villager(3.5, 1, 3.5, profession)
    # entry connector
    p.jigsaw(0, 1, 3, "west", BUILDING, BUILDING, POOL_TERMINATORS)
    return p

# ---------------------------------------------------------------- JSON data

def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)
        f.write("\n")

def pool(elements, fallback):
    return {
        "fallback": fallback,
        "elements": [
            {"element": {
                "element_type": "minecraft:legacy_single_pool_element",
                "location": loc,
                "processors": "minecraft:empty",
                "projection": proj,
            }, "weight": w}
            for loc, proj, w in elements
        ],
    }

MONSTERS = [
    {"type": t, "weight": w, "minCount": mn, "maxCount": mx}
    for t, w, mn, mx in [
        ("minecraft:spider", 100, 4, 4), ("minecraft:zombie", 95, 4, 4),
        ("minecraft:zombie_villager", 5, 1, 1), ("minecraft:skeleton", 100, 4, 4),
        ("minecraft:creeper", 100, 4, 4), ("minecraft:slime", 100, 4, 4),
        ("minecraft:enderman", 10, 1, 4), ("minecraft:witch", 5, 1, 1),
    ]
]

BIOME = {
    "carvers": {"air": ["minecraft:cave", "minecraft:cave_extra_underground", "minecraft:canyon"]},
    "downfall": 0.8,
    "effects": {
        "fog_color": 13585653,        # 0xCFEFF5
        "foliage_color": 9419912,     # 0x8FE388
        "grass_color": 8118410,       # 0x7BD88A
        "mood_sound": {"block_search_extent": 8, "offset": 2.0,
                       "sound": "minecraft:ambient.cave", "tick_delay": 6000},
        "music": {"max_delay": 24000, "min_delay": 12000, "replace_current_music": False,
                  "sound": "minecraft:music.overworld.cherry_grove"},
        "sky_color": 8900331,         # 0x87CEEB
        "water_color": 5222617,       # 0x4FC3D9
        "water_fog_color": 5222617,
    },
    "features": [
        [],
        ["minecraft:lake_lava_underground", "minecraft:lake_lava_surface"],
        ["minecraft:amethyst_geode"],
        ["minecraft:monster_room", "minecraft:monster_room_deep"],
        [],
        [],
        ["minecraft:ore_dirt", "minecraft:ore_gravel", "minecraft:ore_granite_upper",
         "minecraft:ore_granite_lower", "minecraft:ore_diorite_upper", "minecraft:ore_diorite_lower",
         "minecraft:ore_andesite_upper", "minecraft:ore_andesite_lower", "minecraft:ore_tuff",
         "minecraft:ore_coal_upper", "minecraft:ore_coal_lower", "minecraft:ore_iron_upper",
         "minecraft:ore_iron_middle", "minecraft:ore_iron_small", "minecraft:ore_gold",
         "minecraft:ore_gold_lower", "minecraft:ore_redstone", "minecraft:ore_redstone_lower",
         "minecraft:ore_diamond", "minecraft:ore_diamond_large", "minecraft:ore_diamond_buried",
         "minecraft:ore_lapis", "minecraft:ore_lapis_buried", "minecraft:ore_copper",
         "minecraft:underwater_magma", "minecraft:disk_sand", "minecraft:disk_clay",
         "minecraft:disk_gravel", "minecraft:ore_emerald"],
        ["minecraft:ore_infested"],
        ["minecraft:spring_water", "minecraft:spring_lava"],
        ["minecraft:glow_lichen", "minecraft:patch_tall_grass_2", "minecraft:patch_grass_forest",
         "minecraft:flower_flower_forest", "minecraft:flower_cherry",
         "minecraft:trees_flower_forest", "minecraft:trees_cherry",
         "minecraft:patch_berry_common"],
        ["minecraft:freeze_top_layer"],
    ],
    "has_precipitation": True,
    "spawn_costs": {},
    "spawners": {
        "ambient": [{"type": "minecraft:bat", "weight": 10, "minCount": 8, "maxCount": 8}],
        "axolotls": [],
        "creature": [
            {"type": "minecraft:sheep", "weight": 12, "minCount": 4, "maxCount": 4},
            {"type": "minecraft:pig", "weight": 10, "minCount": 4, "maxCount": 4},
            {"type": "minecraft:chicken", "weight": 10, "minCount": 4, "maxCount": 4},
            {"type": "minecraft:cow", "weight": 8, "minCount": 4, "maxCount": 4},
            {"type": "minecraft:rabbit", "weight": 4, "minCount": 2, "maxCount": 3},
            {"type": "minecraft:bee", "weight": 5, "minCount": 1, "maxCount": 3},
        ],
        "misc": [],
        "monster": MONSTERS,
        "underground_water_creature": [
            {"type": "minecraft:glow_squid", "weight": 10, "minCount": 4, "maxCount": 6}],
        "water_ambient": [],
        "water_creature": [],
    },
    "temperature": 0.7,
}

def main():
    pieces = {
        "town_center": town_center(),
        "street": street(),
        "street_cross": street_cross(),
        "street_end": street_end(),
        "houses/house_1": house(1),
        "houses/house_2": house(2),
        "houses/house_3": house(3),
    }
    for name, piece in pieces.items():
        piece.save(os.path.join(STRUCT_DIR, name + ".nbt"))

    write_json(os.path.join(DATA, "saomod/worldgen/biome/fairy_forest.json"), BIOME)
    write_json(os.path.join(DATA, "saomod/worldgen/structure/fairy_village.json"), {
        "type": "minecraft:jigsaw",
        "biomes": "#saomod:has_structure/fairy_village",
        "max_distance_from_center": 80,
        "project_start_to_heightmap": "WORLD_SURFACE_WG",
        "size": 6,
        "spawn_overrides": {},
        "start_height": {"absolute": 0},
        "start_pool": "saomod:village/fairy/town_centers",
        "step": "surface_structures",
        "terrain_adaptation": "beard_thin",
        "use_expansion_hack": True,
    })
    write_json(os.path.join(DATA, "saomod/worldgen/structure_set/fairy_village.json"), {
        "placement": {
            "type": "minecraft:random_spread",
            "salt": 20261214,
            "separation": 8,
            "spacing": 34,
            "exclusion_zone": {"other_set": "minecraft:villages", "chunk_count": 10},
        },
        "structures": [{"structure": "saomod:fairy_village", "weight": 1}],
    })
    pool_dir = os.path.join(DATA, "saomod/worldgen/template_pool/village/fairy")
    write_json(os.path.join(pool_dir, "town_centers.json"),
               pool([("saomod:village/fairy/town_center", "rigid", 1)], POOL_TERMINATORS))
    write_json(os.path.join(pool_dir, "streets.json"),
               pool([("saomod:village/fairy/street", "terrain_matching", 3),
                     ("saomod:village/fairy/street_cross", "terrain_matching", 1)], POOL_TERMINATORS))
    write_json(os.path.join(pool_dir, "houses.json"),
               pool([("saomod:village/fairy/houses/house_1", "rigid", 1),
                     ("saomod:village/fairy/houses/house_2", "rigid", 1),
                     ("saomod:village/fairy/houses/house_3", "rigid", 1)], "minecraft:empty"))
    write_json(os.path.join(pool_dir, "terminators.json"),
               pool([("saomod:village/fairy/street_end", "terrain_matching", 1)], "minecraft:empty"))
    write_json(os.path.join(DATA, "saomod/tags/worldgen/biome/has_structure/fairy_village.json"),
               {"replace": False, "values": ["saomod:fairy_forest"]})
    write_json(os.path.join(DATA, "minecraft/tags/worldgen/biome/is_overworld.json"),
               {"replace": False, "values": ["saomod:fairy_forest"]})
    write_json(os.path.join(DATA, "minecraft/tags/worldgen/biome/is_forest.json"),
               {"replace": False, "values": ["saomod:fairy_forest"]})
    preview(pieces)
    print("fix159 generated:", ", ".join(sorted(pieces)))

# ---------------------------------------------------------------- preview

COLORS = {
    "minecraft:air": (24, 28, 36), "minecraft:cobblestone": (120, 120, 120),
    "minecraft:mossy_cobblestone": (100, 125, 95), "minecraft:stone_bricks": (140, 140, 140),
    "minecraft:dirt_path": (170, 140, 95), "minecraft:gravel": (135, 125, 120),
    "minecraft:grass_block": (95, 175, 80), "minecraft:water": (60, 120, 220),
    "minecraft:cherry_planks": (235, 190, 195), "minecraft:birch_planks": (225, 215, 175),
    "minecraft:oak_planks": (185, 150, 95), "minecraft:cherry_log": (90, 60, 60),
    "minecraft:birch_log": (220, 220, 210), "minecraft:oak_log": (110, 85, 50),
    "minecraft:cherry_leaves": (245, 170, 200), "minecraft:cherry_stairs": (230, 165, 175),
    "minecraft:cherry_slab": (235, 180, 190), "minecraft:dark_oak_stairs": (85, 60, 40),
    "minecraft:dark_oak_slab": (95, 70, 45), "minecraft:lantern": (255, 215, 120),
    "minecraft:jigsaw": (255, 60, 60), "minecraft:glass_pane": (180, 230, 240),
    "minecraft:cherry_door": (200, 140, 150), "minecraft:pink_bed": (245, 150, 180),
    "minecraft:white_bed": (240, 240, 240), "minecraft:red_bed": (200, 60, 60),
    "minecraft:chest": (170, 125, 55), "minecraft:bookshelf": (150, 110, 70),
    "minecraft:amethyst_cluster": (190, 140, 255), "minecraft:bell": (240, 200, 80),
    "minecraft:flowering_azalea": (120, 190, 110), "minecraft:pink_petals": (250, 195, 215),
}

def preview(pieces):
    try:
        from PIL import Image, ImageDraw
    except ImportError:
        return
    names = ["town_center", "street", "houses/house_1"]
    cell = 22
    widths = [pieces[n].size[0] * cell + 16 for n in names]
    height = max(pieces[n].size[2] for n in names) * cell + 48
    img = Image.new("RGB", (sum(widths) + 16, height), (24, 28, 36))
    dr = ImageDraw.Draw(img)
    ox = 16
    for name, w in zip(names, widths):
        piece = pieces[name]
        sx, sy, sz = piece.size
        dr.text((ox, 8), name, fill=(255, 255, 255))
        for x in range(sx):
            for z in range(sz):
                top = "minecraft:air"
                for y in range(sy - 1, -1, -1):
                    n = piece.blocks[(x, y, z)][0]
                    if n != "minecraft:air":
                        top = n
                        break
                color = COLORS.get(top, (200, 200, 200))
                dr.rectangle([ox + x * cell, 32 + z * cell,
                              ox + (x + 1) * cell - 1, 32 + (z + 1) * cell - 1], fill=color)
        ox += w
    img.save(os.path.join(ROOT, "preview_fix159_fairy_village.png"))

if __name__ == "__main__":
    main()
