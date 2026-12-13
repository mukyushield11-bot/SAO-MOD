#!/usr/bin/env python3
"""fix166: 総督府 (saomod:glocken) — GGO capital city village.

- Huge dark pyramid tower (eye + vertical light line, from the supplied
  image) as town center, hall inside with 3 GGO merchants
  (weapon / ammo / item, credit currency).
- Dark neon streets, shop buildings (weapon merchant + gun displays)
  and apartment towers, jigsaw-assembled like the fairy village.
- Spawns on the surface in dry biomes (desert / badlands / savanna).
- Also draws merchant skins (3) + credit item texture + preview.
Idempotent.
"""
import hashlib
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_fix159 import Piece, B, S, I, STR, LIST, COMP, write_json, pool, stairs, slab

ROOT = os.path.join(os.path.dirname(__file__), "..")
DATA = os.path.join(ROOT, "src/main/resources/data")
ASSETS = os.path.join(ROOT, "src/main/resources/assets/saomod")
STRUCT_DIR = os.path.join(DATA, "saomod/structures/village/glocken")

STREET = "saomod:street"
BUILDING = "saomod:building"
POOL_STREETS = "saomod:village/glocken/streets"
POOL_BUILDINGS = "saomod:village/glocken/buildings"
POOL_TERMINATORS = "saomod:village/glocken/terminators"

DEEPSLATE = ["minecraft:deepslate_tiles", "minecraft:deepslate_tiles",
             "minecraft:polished_deepslate", "minecraft:deepslate_bricks",
             "minecraft:blackstone"]
LIT = ["minecraft:sea_lantern", "minecraft:cyan_stained_glass",
       "minecraft:magenta_stained_glass", "minecraft:white_stained_glass"]


def h(*vals):
    return int(hashlib.md5(",".join(map(str, vals)).encode()).hexdigest(), 16)


def merchant(p, x, y, z, kind, yaw=0.0):
    p.entity(x, y, z, COMP({
        "id": STR("saomod:ggo_merchant"),
        "MerchantKind": STR(kind),
        "Rotation": LIST(5, [yaw, 0.0]),
        "PersistenceRequired": B(1),
    }))


def gun_frame(p, x, y, z, facing, item):
    p.entity(x, y, z, COMP({
        "id": STR("minecraft:glow_item_frame"),
        "Facing": B(facing),
        "Item": COMP({"id": STR(item), "Count": B(1)}),
        "ItemRotation": B(0),
        "Fixed": B(1),
    }))


def loot_chest(p, x, y, z, facing="south"):
    p.set(x, y, z, "minecraft:chest",
          {"facing": facing, "type": "single", "waterlogged": "false"},
          COMP({"id": STR("minecraft:chest"),
                "LootTable": STR("saomod:chests/glocken")}))


# ---------------------------------------------------------------- tower

def half_width(y):
    """Pyramid half width at height y (1..58): 12 -> 0."""
    return max(0, round(12 * (1 - (y - 1) / 57)))


def town_center():
    cx = cz = 17
    p = Piece(35, 66, 35)
    # plaza floor
    for x in range(35):
        for z in range(35):
            d = max(abs(x - cx), abs(z - cz))
            if d == 17:
                name = "minecraft:polished_blackstone"
            elif d in (14, 15) and (x == cx or z == cz):
                name = "minecraft:sea_lantern"
            elif (x + z) % 5 == 0:
                name = "minecraft:deepslate_tiles"
            else:
                name = "minecraft:polished_deepslate"
            p.set(x, 0, z, name)
    # pyramid shell
    for y in range(1, 59):
        hw = half_width(y)
        for x in range(cx - hw, cx + hw + 1):
            for z in range(cz - hw, cz + hw + 1):
                if x not in (cx - hw, cx + hw) and z not in (cz - hw, cz + hw):
                    continue
                corner = x in (cx - hw, cx + hw) and z in (cz - hw, cz + hw)
                if corner:
                    name = ("minecraft:sea_lantern" if y % 6 == 0
                            else "minecraft:polished_blackstone")
                elif y > 8 and h(x, y, z) % 23 == 0:
                    name = LIT[h(y, x, z) % len(LIT)]
                else:
                    name = DEEPSLATE[h(x, y, z) % len(DEEPSLATE)]
                p.set(x, y, z, name)
    # spire
    for y in range(59, 65):
        p.set(cx, y, cz, "minecraft:polished_blackstone")
    p.set(cx, 65, cz, "minecraft:sea_lantern")
    # eye + vertical light line on all four faces
    eye_y = 42
    for face in range(4):  # 0 south, 1 north, 2 east, 3 west
        for y in range(8, 58):
            hw = half_width(y)
            if face == 0:
                p.set(cx, y, cz + hw, "minecraft:sea_lantern")
            elif face == 1:
                p.set(cx, y, cz - hw, "minecraft:sea_lantern")
            elif face == 2:
                p.set(cx + hw, y, cz, "minecraft:sea_lantern")
            else:
                p.set(cx - hw, y, cz, "minecraft:sea_lantern")
        for dy in range(-3, 4):
            y = eye_y + dy
            hw = half_width(y)
            for d in range(-3, 4):
                r2 = d * d + dy * dy
                if r2 > 10:
                    continue
                name = ("minecraft:black_concrete"
                        if d * d + (dy - 1) * (dy - 1) <= 2
                        else "minecraft:white_concrete")
                if face == 0:
                    p.set(cx + d, y, cz + hw, name)
                elif face == 1:
                    p.set(cx + d, y, cz - hw, name)
                elif face == 2:
                    p.set(cx + hw, y, cz + d, name)
                else:
                    p.set(cx - hw, y, cz + d, name)
    # hall interior (ground floor)
    for y in range(1, 8):
        for x in range(cx - 10, cx + 11):
            for z in range(cz - 10, cz + 11):
                p.set(x, y, z, "minecraft:air")
    # hall ceiling with light grid
    for x in range(cx - 10, cx + 11):
        for z in range(cz - 10, cz + 11):
            name = ("minecraft:sea_lantern"
                    if x % 4 == 1 and z % 4 == 1
                    else "minecraft:deepslate_tiles")
            p.set(x, 8, z, name)
    # entrances (arch tunnels, 5 wide x 6 high, all four sides)
    for d in range(-2, 3):
        for y in range(1, 7):
            for t in range(0, 6):
                p.set(cx + d, y, cz + 12 - t, "minecraft:air")
                p.set(cx + d, y, cz - 12 + t, "minecraft:air")
                p.set(cx + 12 - t, y, cz + d, "minecraft:air")
                p.set(cx - 12 + t, y, cz + d, "minecraft:air")
    # arch trim (neon) around south entrance
    for d in (-3, 3):
        for y in range(1, 8):
            p.set(cx + d, y, cz + 12, "minecraft:sea_lantern")
    for d in range(-3, 4):
        p.set(cx + d, 7, cz + 12, "minecraft:sea_lantern")
    # merchant stalls along the north wall of the hall
    stalls = [(11, "weapon", "saomod:ak47"), (17, "ammo", "saomod:ammo_556"),
              (23, "item", "saomod:credit")]
    for sx, kind, display in stalls:
        for dx in (-2, -1, 0, 1, 2):
            p.set(sx + dx, 1, 11, "minecraft:polished_blackstone")
            p.set(sx + dx, 2, 11, "minecraft:polished_blackstone_slab",
                  slab("bottom"))
        merchant(p, sx + 0.5, 1, 9.5, kind, yaw=0.0)
        gun_frame(p, sx + 0.5, 4.5, 6.97, 3, display)
        p.set(sx - 2, 1, 9, "minecraft:barrel", {"facing": "up", "open": "false"})
        p.set(sx + 2, 1, 9, "minecraft:barrel", {"facing": "up", "open": "false"})
    loot_chest(p, 8, 1, 8, "east")
    loot_chest(p, 26, 1, 8, "west")
    # fix171: equipment enhancement facility (workbenches, hall sides)
    p.set(8, 1, 17, "saomod:ggo_workbench")
    p.set(26, 1, 17, "saomod:ggo_workbench")
    # hall furnishing: benches, lamps, residents
    for (x, z) in [(10, 20), (24, 20), (10, 24), (24, 24)]:
        p.set(x, 1, z, "minecraft:polished_blackstone_stairs", stairs("north"))
    for (x, z) in [(8, 14), (26, 14), (8, 26), (26, 26)]:
        p.set(x, 1, z, "minecraft:polished_blackstone_wall")
        p.set(x, 2, z, "minecraft:sea_lantern")
        p.set(x, 3, z, "minecraft:end_rod", {"facing": "up"})
    p.villager(14.5, 1, 18.5, "weaponsmith")
    p.villager(20.5, 1, 21.5, "cleric")
    p.villager(17.5, 1, 24.5, "none")
    # plaza: neon pillars, golem guards, bell
    for (x, z, accent) in [(2, 2, "minecraft:cyan_concrete"),
                           (32, 2, "minecraft:magenta_concrete"),
                           (2, 32, "minecraft:magenta_concrete"),
                           (32, 32, "minecraft:cyan_concrete")]:
        for y in range(1, 5):
            p.set(x, y, z, "minecraft:polished_blackstone")
        p.set(x, 5, z, accent)
        p.set(x, 6, z, "minecraft:sea_lantern")
        p.set(x, 7, z, "minecraft:end_rod", {"facing": "up"})
    p.entity(6.5, 1, 30.5, COMP({"id": STR("minecraft:iron_golem"),
                                 "PlayerCreated": B(0)}))
    p.entity(28.5, 1, 30.5, COMP({"id": STR("minecraft:iron_golem"),
                                  "PlayerCreated": B(0)}))
    p.set(30, 1, 17, "minecraft:polished_blackstone")
    p.set(30, 2, 17, "minecraft:bell",
          {"attachment": "floor", "facing": "north", "powered": "false"})
    # street connectors
    p.jigsaw(cx, 1, 0, "north", STREET, STREET, POOL_STREETS)
    p.jigsaw(cx, 1, 34, "south", STREET, STREET, POOL_STREETS)
    p.jigsaw(0, 1, cz, "west", STREET, STREET, POOL_STREETS)
    p.jigsaw(34, 1, cz, "east", STREET, STREET, POOL_STREETS)
    return p


# ---------------------------------------------------------------- streets

def _street_base(p, length):
    for x in range(9):
        for z in range(length):
            if x in (0, 8):
                name = "minecraft:polished_blackstone"
            elif x in (1, 7):
                name = ("minecraft:sea_lantern" if z % 4 == 2
                        else "minecraft:polished_deepslate")
            elif x == 4 and z % 2 == 0:
                name = "minecraft:white_concrete"
            else:
                name = ("minecraft:gray_concrete" if h(x, z) % 4 == 0
                        else "minecraft:black_concrete")
            p.set(x, 0, z, name)
    for (x, z) in [(1, 3), (7, length - 4)]:
        p.set(x, 1, z, "minecraft:polished_blackstone_wall")
        p.set(x, 2, z, "minecraft:polished_blackstone_wall")
        p.set(x, 3, z, "minecraft:sea_lantern")
        p.set(x, 4, z, "minecraft:end_rod", {"facing": "up"})


def street():
    p = Piece(9, 6, 13)
    _street_base(p, 13)
    p.jigsaw(4, 1, 0, "north", STREET, STREET, POOL_TERMINATORS)
    p.jigsaw(4, 1, 12, "south", STREET, STREET, POOL_STREETS)
    p.jigsaw(0, 1, 6, "west", BUILDING, BUILDING, POOL_BUILDINGS)
    p.jigsaw(8, 1, 6, "east", BUILDING, BUILDING, POOL_BUILDINGS)
    return p


def street_cross():
    p = Piece(9, 6, 13)
    _street_base(p, 13)
    p.jigsaw(4, 1, 0, "north", STREET, STREET, POOL_TERMINATORS)
    p.jigsaw(4, 1, 12, "south", STREET, STREET, POOL_STREETS)
    p.jigsaw(0, 1, 6, "west", STREET, STREET, POOL_STREETS)
    p.jigsaw(8, 1, 6, "east", STREET, STREET, POOL_STREETS)
    return p


def street_end():
    p = Piece(9, 6, 7)
    _street_base(p, 7)
    # mini eye monument
    for y in range(1, 4):
        p.set(4, y, 5, "minecraft:polished_blackstone")
    p.set(4, 4, 5, "minecraft:white_concrete")
    p.set(4, 5, 5, "minecraft:black_concrete")
    p.set(2, 1, 5, "minecraft:polished_blackstone_stairs", stairs("north"))
    p.set(6, 1, 5, "minecraft:polished_blackstone_stairs", stairs("north"))
    p.jigsaw(4, 1, 0, "north", STREET, STREET, POOL_TERMINATORS)
    return p


# ---------------------------------------------------------------- buildings

def building(variant):
    """11 x H x 11, door on west wall (x=1, z=5), entry jigsaw (0,1,5)."""
    height = {"shop": 16, "tower_a": 24, "tower_b": 19}[variant]
    floors = (height - 1) // 5
    wall = {"shop": "minecraft:deepslate_bricks",
            "tower_a": "minecraft:blackstone",
            "tower_b": "minecraft:polished_deepslate"}[variant]
    accent = {"shop": "minecraft:magenta_concrete",
              "tower_a": "minecraft:cyan_concrete",
              "tower_b": "minecraft:purple_concrete"}[variant]
    p = Piece(11, height, 11)
    # floor + front step
    p.fill(1, 0, 1, 9, 0, 9, "minecraft:polished_deepslate")
    p.fill(0, 0, 4, 0, 0, 6, "minecraft:polished_blackstone")
    # walls
    for y in range(1, height - 1):
        for z in range(1, 10):
            p.set(1, y, z, wall)
            p.set(9, y, z, wall)
        for x in range(1, 10):
            p.set(x, y, 1, wall)
            p.set(x, y, 9, wall)
        for (x, z) in [(1, 1), (1, 9), (9, 1), (9, 9)]:
            p.set(x, y, z, "minecraft:polished_blackstone")
        # accent band between floors
        if y % 5 == 0:
            for z in range(1, 10):
                p.set(1, y, z, accent)
                p.set(9, y, z, accent)
            for x in range(1, 10):
                p.set(x, y, 1, accent)
                p.set(x, y, 9, accent)
    # windows each floor (lit / glass mix), not on ground-floor door wall
    for f in range(floors):
        wy = 2 + f * 5
        if wy >= height - 1:
            break
        for z in (3, 5, 7):
            if not (f == 0 and z == 5):
                p.set(1, wy, z, LIT[h(variant, f, z, 1) % len(LIT)])
            p.set(9, wy, z, LIT[h(variant, f, z, 9) % len(LIT)])
        for x in (3, 5, 7):
            p.set(x, wy, 1, LIT[h(variant, f, x, 2) % len(LIT)])
            p.set(x, wy, 9, LIT[h(variant, f, x, 3) % len(LIT)])
        # interior floor plate above (except top floor) + ceiling light
        fy = 5 + f * 5
        if fy < height - 1:
            p.fill(2, fy, 2, 8, fy, 8, "minecraft:deepslate_tiles")
            p.set(5, fy, 5, "minecraft:sea_lantern")
    # roof: parapet + neon corners + antenna
    ry = height - 1
    for z in range(1, 10):
        p.set(1, ry, z, "minecraft:polished_blackstone")
        p.set(9, ry, z, "minecraft:polished_blackstone")
    for x in range(1, 10):
        p.set(x, ry, 1, "minecraft:polished_blackstone")
        p.set(x, ry, 9, "minecraft:polished_blackstone")
    p.fill(2, ry - 1, 2, 8, ry - 1, 8, "minecraft:deepslate_tiles")
    for (x, z) in [(1, 1), (1, 9), (9, 1), (9, 9)]:
        p.set(x, ry, z, "minecraft:sea_lantern")
    p.set(5, ry, 5, "minecraft:lightning_rod", {"facing": "up", "powered": "false"})
    # door (west wall, z=5) + neon frame
    p.set(1, 1, 5, "minecraft:dark_oak_door",
          {"facing": "east", "half": "lower", "hinge": "left",
           "open": "false", "powered": "false"})
    p.set(1, 2, 5, "minecraft:dark_oak_door",
          {"facing": "east", "half": "upper", "hinge": "left",
           "open": "false", "powered": "false"})
    for y in (1, 2, 3):
        p.set(1, y, 4, "minecraft:sea_lantern")
        p.set(1, y, 6, "minecraft:sea_lantern")
    p.set(1, 3, 5, accent)
    # interior
    if variant == "shop":
        for z in range(3, 8):
            p.set(6, 1, z, "minecraft:polished_blackstone")
            p.set(6, 2, z, "minecraft:polished_blackstone_slab", slab("bottom"))
        merchant(p, 7.5, 1, 5.5, "weapon", yaw=90.0)
        for i, item in enumerate(["saomod:hk416d", "saomod:m24",
                                  "saomod:mp7a1", "saomod:ksg"]):
            gun_frame(p, 8.97, 3.5, 3.5 + i, 4, item)
        loot_chest(p, 8, 1, 2, "west")
        # fix171: shop equipment workbench (enhance / attachments)
        p.set(3, 1, 2, "saomod:ggo_workbench")
        p.set(3, 1, 8, "minecraft:grindstone", {"facing": "east", "face": "wall"})
        p.set(8, 1, 8, "minecraft:barrel", {"facing": "up", "open": "false"})
        p.set(5, 4, 5, "minecraft:lantern", {"hanging": "true", "waterlogged": "false"})
        # upstairs flat
        p.set(3, 6, 2, "minecraft:black_bed",
              {"facing": "east", "part": "foot", "occupied": "false"},
              COMP({"id": STR("minecraft:bed")}))
        p.set(4, 6, 2, "minecraft:black_bed",
              {"facing": "east", "part": "head", "occupied": "false"},
              COMP({"id": STR("minecraft:bed")}))
        p.villager(5.5, 6, 5.5, "weaponsmith")
    else:
        bed = "minecraft:gray_bed" if variant == "tower_a" else "minecraft:purple_bed"
        for f in range(min(floors, 2)):
            by = 1 + f * 5
            p.set(7, by, 2, bed, {"facing": "west", "part": "foot", "occupied": "false"},
                  COMP({"id": STR("minecraft:bed")}))
            p.set(8, by, 2, bed, {"facing": "west", "part": "head", "occupied": "false"},
                  COMP({"id": STR("minecraft:bed")}))
            p.set(7, by, 8, bed, {"facing": "west", "part": "foot", "occupied": "false"},
                  COMP({"id": STR("minecraft:bed")}))
            p.set(8, by, 8, bed, {"facing": "west", "part": "head", "occupied": "false"},
                  COMP({"id": STR("minecraft:bed")}))
        loot_chest(p, 2, 1, 2, "east")
        p.set(2, 1, 8, "minecraft:crafting_table")
        p.set(8, 1, 5, "minecraft:bookshelf")
        p.set(5, 4, 5, "minecraft:lantern", {"hanging": "true", "waterlogged": "false"})
        prof = "toolsmith" if variant == "tower_a" else "cleric"
        p.villager(4.5, 1, 5.5, prof)
        p.villager(5.5, 6, 4.5, "none")
    p.jigsaw(0, 1, 5, "west", BUILDING, BUILDING, POOL_TERMINATORS)
    return p


# ---------------------------------------------------------------- textures

def draw_skin(path, jacket, accent, pants):
    from PIL import Image
    img = Image.new("RGBA", (64, 64), jacket + (255,))
    px = img.load()
    skin = (222, 184, 150)
    hair = (38, 34, 40)
    dark = (24, 26, 30)

    def rect(x, y, w, hh, color):
        for i in range(x, x + w):
            for j in range(y, y + hh):
                px[i, j] = color + (255,)

    # legs / boots (right leg 4,16 / left leg 20,48)
    for ox, oy in [(4, 16), (20, 48)]:
        rect(ox, oy, 16, 16, pants)
        rect(ox, oy + 12, 16, 4, dark)
    # torso front/back/sides
    rect(16, 20, 24, 12, jacket)
    rect(20, 20, 8, 3, accent)          # chest band
    rect(23, 23, 2, 6, dark)            # zipper
    rect(20, 29, 8, 2, dark)            # belt
    rect(23, 29, 2, 2, accent)          # buckle
    rect(36, 20, 8, 12, jacket)
    rect(38, 22, 4, 4, accent)          # back emblem
    # arms (right 40,16 / left 32,48)
    for ox, oy in [(40, 16), (32, 48)]:
        rect(ox, oy, 16, 16, jacket)
        rect(ox, oy + 9, 16, 2, accent)     # sleeve stripe
        rect(ox, oy + 12, 16, 4, skin)      # hands
    # head
    rect(0, 0, 32, 16, skin)
    rect(8, 0, 8, 8, hair)              # top
    rect(0, 8, 8, 4, hair)              # sides
    rect(16, 8, 8, 4, hair)
    rect(24, 8, 8, 8, hair)             # back
    rect(8, 8, 8, 2, hair)              # fringe
    rect(8, 11, 8, 1, (46, 230, 200))   # GGO visor line
    rect(9, 12, 2, 1, dark)             # eyes under visor
    rect(13, 12, 2, 1, dark)
    rect(11, 14, 2, 1, (160, 110, 90))  # mouth
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def draw_credit(path):
    from PIL import Image, ImageDraw
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    dr = ImageDraw.Draw(img)
    dr.rounded_rectangle([6, 14, 58, 50], radius=8,
                         fill=(26, 30, 36, 255), outline=(46, 230, 200, 255),
                         width=3)
    dr.ellipse([14, 22, 34, 42], outline=(240, 200, 80, 255), width=4)
    dr.line([38, 26, 52, 26], fill=(46, 230, 200, 255), width=3)
    dr.line([38, 33, 52, 33], fill=(150, 160, 170, 255), width=3)
    dr.line([38, 40, 47, 40], fill=(150, 160, 170, 255), width=3)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


# ---------------------------------------------------------------- preview

COLORS = {
    "minecraft:air": (16, 18, 24),
    "minecraft:deepslate_tiles": (52, 54, 62),
    "minecraft:polished_deepslate": (66, 68, 76),
    "minecraft:deepslate_bricks": (58, 58, 66),
    "minecraft:blackstone": (40, 36, 44),
    "minecraft:polished_blackstone": (34, 30, 38),
    "minecraft:sea_lantern": (190, 240, 235),
    "minecraft:white_concrete": (235, 235, 235),
    "minecraft:black_concrete": (18, 18, 20),
    "minecraft:gray_concrete": (90, 90, 95),
    "minecraft:cyan_concrete": (30, 180, 200),
    "minecraft:magenta_concrete": (200, 60, 170),
    "minecraft:purple_concrete": (120, 60, 170),
    "minecraft:cyan_stained_glass": (90, 220, 230),
    "minecraft:magenta_stained_glass": (230, 110, 210),
    "minecraft:white_stained_glass": (220, 230, 235),
    "minecraft:jigsaw": (255, 60, 60),
    "minecraft:dark_oak_door": (70, 50, 35),
    "minecraft:end_rod": (240, 240, 220),
    "minecraft:lightning_rod": (200, 140, 90),
    "minecraft:lantern": (255, 215, 120),
}


def preview(pieces):
    from PIL import Image, ImageDraw
    tower = pieces["town_center"]
    cell = 9
    tw, th = tower.size[0] * cell, tower.size[1] * cell
    img = Image.new("RGB", (tw + 560, max(th, 760) + 70), (16, 18, 24))
    dr = ImageDraw.Draw(img)
    dr.text((16, 10), "fix166 glocken: governor tower (south elevation)",
            fill=(255, 255, 255))
    # south elevation: first non-air from z = max
    for x in range(tower.size[0]):
        for y in range(tower.size[1]):
            name = "minecraft:air"
            for z in range(tower.size[2] - 1, -1, -1):
                n = tower.blocks[(x, y, z)][0]
                if n != "minecraft:air":
                    name = n
                    break
            color = COLORS.get(name, (140, 140, 150))
            py = 34 + (tower.size[1] - 1 - y) * cell
            dr.rectangle([16 + x * cell, py,
                          16 + (x + 1) * cell - 1, py + cell - 1], fill=color)
    # right column: street + shop top-down, shop elevation
    ox = tw + 48
    dr.text((ox, 10), "street / shop (top-down), shop elevation",
            fill=(255, 255, 255))
    oy = 34
    for name in ["street", "buildings/shop"]:
        piece = pieces[name]
        c2 = 16
        for x in range(piece.size[0]):
            for z in range(piece.size[2]):
                top = "minecraft:air"
                for y in range(piece.size[1] - 1, -1, -1):
                    n = piece.blocks[(x, y, z)][0]
                    if n != "minecraft:air":
                        top = n
                        break
                color = COLORS.get(top, (140, 140, 150))
                dr.rectangle([ox + x * c2, oy + z * c2,
                              ox + (x + 1) * c2 - 1, oy + (z + 1) * c2 - 1],
                             fill=color)
        dr.text((ox + piece.size[0] * c2 + 10, oy + 4), name,
                fill=(255, 255, 255))
        oy += piece.size[2] * c2 + 18
    shop = pieces["buildings/shop"]
    c3 = 14
    for z in range(shop.size[2]):
        for y in range(shop.size[1]):
            name = "minecraft:air"
            for x in range(shop.size[0]):
                n = shop.blocks[(x, y, z)][0]
                if n != "minecraft:air":
                    name = n
                    break
            color = COLORS.get(name, (140, 140, 150))
            py = oy + (shop.size[1] - 1 - y) * c3
            dr.rectangle([ox + z * c3, py,
                          ox + (z + 1) * c3 - 1, py + c3 - 1], fill=color)
    img.save(os.path.join(ROOT, "preview_fix166_glocken.png"))


# ---------------------------------------------------------------- main

def main():
    pieces = {
        "town_center": town_center(),
        "street": street(),
        "street_cross": street_cross(),
        "street_end": street_end(),
        "buildings/shop": building("shop"),
        "buildings/tower_a": building("tower_a"),
        "buildings/tower_b": building("tower_b"),
    }
    for name, piece in pieces.items():
        piece.save(os.path.join(STRUCT_DIR, name + ".nbt"))

    write_json(os.path.join(DATA, "saomod/worldgen/structure/glocken.json"), {
        "type": "minecraft:jigsaw",
        "biomes": "#saomod:has_structure/glocken",
        "max_distance_from_center": 116,
        "project_start_to_heightmap": "WORLD_SURFACE_WG",
        "size": 7,
        "spawn_overrides": {},
        "start_height": {"absolute": 0},
        "start_pool": "saomod:village/glocken/town_centers",
        "step": "surface_structures",
        "terrain_adaptation": "beard_thin",
        "use_expansion_hack": True,
    })
    write_json(os.path.join(DATA, "saomod/worldgen/structure_set/glocken.json"), {
        "placement": {
            "type": "minecraft:random_spread",
            "salt": 20261215,
            "separation": 10,
            "spacing": 40,
            "exclusion_zone": {"other_set": "minecraft:villages",
                               "chunk_count": 10},
        },
        "structures": [{"structure": "saomod:glocken", "weight": 1}],
    })
    pool_dir = os.path.join(DATA, "saomod/worldgen/template_pool/village/glocken")
    write_json(os.path.join(pool_dir, "town_centers.json"),
               pool([("saomod:village/glocken/town_center", "rigid", 1)],
                    POOL_TERMINATORS))
    write_json(os.path.join(pool_dir, "streets.json"),
               pool([("saomod:village/glocken/street", "terrain_matching", 3),
                     ("saomod:village/glocken/street_cross", "terrain_matching", 1)],
                    POOL_TERMINATORS))
    write_json(os.path.join(pool_dir, "buildings.json"),
               pool([("saomod:village/glocken/buildings/shop", "rigid", 3),
                     ("saomod:village/glocken/buildings/tower_a", "rigid", 2),
                     ("saomod:village/glocken/buildings/tower_b", "rigid", 2)],
                    "minecraft:empty"))
    write_json(os.path.join(pool_dir, "terminators.json"),
               pool([("saomod:village/glocken/street_end", "terrain_matching", 1)],
                    "minecraft:empty"))
    write_json(os.path.join(
        DATA, "saomod/tags/worldgen/biome/has_structure/glocken.json"), {
        "replace": False,
        "values": ["minecraft:desert", "minecraft:badlands",
                   "minecraft:eroded_badlands", "minecraft:wooded_badlands",
                   "minecraft:savanna", "minecraft:savanna_plateau"],
    })
    write_json(os.path.join(DATA, "saomod/loot_tables/chests/glocken.json"), {
        "type": "minecraft:chest",
        "pools": [{
            "rolls": {"min": 3, "max": 6},
            "entries": [
                {"type": "minecraft:item", "name": "saomod:credit",
                 "weight": 10,
                 "functions": [{"function": "minecraft:set_count",
                                "count": {"min": 4, "max": 16}}]},
                {"type": "minecraft:item", "name": "saomod:ammo_556",
                 "weight": 4,
                 "functions": [{"function": "minecraft:set_count",
                                "count": {"min": 8, "max": 32}}]},
                {"type": "minecraft:item", "name": "saomod:ammo_9mm",
                 "weight": 4,
                 "functions": [{"function": "minecraft:set_count",
                                "count": {"min": 8, "max": 32}}]},
                {"type": "minecraft:item", "name": "minecraft:golden_apple",
                 "weight": 1},
                {"type": "minecraft:item", "name": "minecraft:emerald",
                 "weight": 3,
                 "functions": [{"function": "minecraft:set_count",
                                "count": {"min": 1, "max": 4}}]},
            ],
        }],
    })

    draw_skin(os.path.join(ASSETS, "textures/entity/ggo_merchant_weapon.png"),
              (44, 46, 52), (190, 50, 50), (36, 38, 44))
    draw_skin(os.path.join(ASSETS, "textures/entity/ggo_merchant_ammo.png"),
              (74, 82, 58), (230, 140, 40), (52, 56, 44))
    draw_skin(os.path.join(ASSETS, "textures/entity/ggo_merchant_item.png"),
              (40, 52, 84), (46, 200, 220), (34, 40, 58))
    draw_credit(os.path.join(ASSETS, "textures/item/credit.png"))
    preview(pieces)
    print("fix166 generated:", ", ".join(sorted(pieces)))


if __name__ == "__main__":
    main()
