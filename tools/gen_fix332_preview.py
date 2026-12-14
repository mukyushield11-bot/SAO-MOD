#!/usr/bin/env python3
"""fix332 preview: floor-55 ice dragon nest, guaranteed Zephan,
white wyrm dung block -> dung item. Schematic only.
Asserts Java/JSON wiring. Idempotent."""
import json
import math
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
AIN = (ROOT / "src/main/java/com/example/saomod/aincrad/Aincrad.java").read_text()
DATA = (ROOT / "src/main/java/com/example/saomod/aincrad/AincradFloorData.java").read_text()
BLOCKS = (ROOT / "src/main/java/com/example/saomod/ModBlocks.java").read_text()
ITEMS = (ROOT / "src/main/java/com/example/saomod/ModItems.java").read_text()
TABS = (ROOT / "src/main/java/com/example/saomod/ModCreativeTabs.java").read_text()
JA = json.loads((ROOT / "src/main/resources/assets/saomod/lang/ja_jp.json").read_text())
EN = json.loads((ROOT / "src/main/resources/assets/saomod/lang/en_us.json").read_text())
LOOT = json.loads((ROOT / "src/main/resources/data/saomod/loot_tables/blocks/white_wyrm_dung_block.json").read_text())

# block / item registration + lang + loot (dung, not the block)
assert 'BLOCKS.register("white_wyrm_dung_block"' in BLOCKS
assert 'simple("white_wyrm_dung")' in ITEMS
assert 'ITEMS.register("white_wyrm_dung_block"' in ITEMS
assert "WHITE_WYRM_DUNG" in TABS
assert JA["block.saomod.white_wyrm_dung_block"] == "白竜の排泄物ブロック"
assert JA["item.saomod.white_wyrm_dung"] == "白竜のうんこ"
assert EN["item.saomod.white_wyrm_dung"] == "White Wyrm Dung"
assert LOOT["pools"][0]["entries"][0]["name"] == "saomod:white_wyrm_dung"
for rel in ("assets/saomod/blockstates/white_wyrm_dung_block.json",
            "assets/saomod/models/block/white_wyrm_dung_block.json",
            "assets/saomod/models/item/white_wyrm_dung_block.json",
            "assets/saomod/models/item/white_wyrm_dung.json"):
    json.loads((ROOT / "src/main/resources" / rel).read_text())

# nest build / guaranteed spawn wiring
assert "buildWhiteWyrmNest" in AIN and "ensureWhiteWyrmNest" in AIN
assert "WHITE_WYRM_DUNG_SPOTS" in AIN
assert AIN.count("ensureWhiteWyrmNest(level, floor, data)") == 3
assert "ensureWhiteWyrmNest(tickLevel, tickFloor," in AIN
assert "TAG_WHITE_WYRM_NEST" in AIN
assert "ModEntities.XRPHAN_WHITE_WYRM.get()" in AIN
# nest wyrm must not carry the floor tag (no ascension bypass)
nest_src = AIN.split("ensureWhiteWyrmNest(ServerLevel level,")[1].split("onBossDeath")[0]
assert "putInt(TAG_FLOOR" not in nest_src
assert "putBoolean(TAG_WHITE_WYRM_NEST, true)" in nest_src
assert "whiteWyrmNestBuilt" in DATA and "white_wyrm_nest" in DATA
assert "氷のドラゴンの巣" in AIN

# placement: nest (-58,+8) clear of gate (-50,-31) 20-safe,
# settlements (-38,+20)/(-20,+38) 18-safe, rim stays on island
nest = (-58, 8)
assert math.hypot(nest[0] + 50, nest[1] + 31) > 20 + 13
assert math.hypot(nest[0] + 38, nest[1] - 20) > 18
assert math.hypot(nest[0] + 20, nest[1] - 38) > 18
assert math.hypot(*nest) + 13 < 80

SS = 2
W, H = 1500, 900
img = Image.new("RGB", (W * SS, H * SS), (0x14, 0x1C, 0x26))
d = ImageDraw.Draw(img, "RGBA")


def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)


def text(xy, s, f, **k):
    d.text((xy[0] * SS, xy[1] * SS), s, font=f, **k)


def rect(box, **k):
    d.rectangle([box[0] * SS, box[1] * SS, box[2] * SS, box[3] * SS], **k)


def ell(box, **k):
    d.ellipse([box[0] * SS, box[1] * SS, box[2] * SS, box[3] * SS], **k)


def line(pts, **k):
    d.line([(x * SS, y * SS) for x, y in pts], **k)


rect([0, 0, W, 86], fill=(0x0E, 0x14, 0x1C))
text((26, 12), "55層フィールド：氷のドラゴンの巣（fix332）", F(31), fill="white")
text((26, 52), "ゼーファン・ザ・ホワイトウィルム確定湧き／白竜の排泄物ブロックを壊すと白竜のうんこ",
     F(18, False), fill=(0xB8, 0xDC, 0xF2))

# --- left: floor-55 west side map (schematic) ---
mx, my, sc = 330, 470, 3.4  # island centre px, px per block


def mp(dx, dz):
    return (mx + dx * sc, my + dz * sc)


ell([mx - 80 * sc, my - 80 * sc, mx + 80 * sc, my + 80 * sc],
    fill=(0x3A, 0x44, 0x4E), outline=(0x8A, 0x9A, 0xAA), width=2 * SS)
text((mx - 60, my - 80 * sc - 34), "55層グランザム（模式図・北が上）", F(19),
     fill=(0xD8, 0xE8, 0xF4))
# labyrinth SE
x0, z0 = mp(6, 6)
x1, z1 = mp(51, 51)
rect([x0, z0, x1, z1], fill=(0x55, 0x4A, 0x5E), outline=(0xAA, 0x9A, 0xC8), width=2 * SS)
text((x0 + 8, z0 + 8), "迷宮区\n（ボス部屋）", F(16), fill="white")
# gate + safe circle
gx, gy = mp(-50, -31)
ell([gx - 20 * sc, gy - 20 * sc, gx + 20 * sc, gy + 20 * sc],
    outline=(0x7A, 0xD8, 0x8A), width=2 * SS)
rect([gx - 6, gy - 6, gx + 6, gy + 6], fill=(0x7A, 0xD8, 0x8A))
text((gx - 30, gy - 52), "転移門（圏内20）", F(16), fill=(0xA8, 0xE8, 0xB8))
# settlements
for sx, sz in ((-38, 20), (-20, 38)):
    px, py = mp(sx, sz)
    ell([px - 18 * sc, py - 18 * sc, px + 18 * sc, py + 18 * sc],
        outline=(0xE8, 0xC8, 0x7A), width=2 * SS)
    rect([px - 5, py - 5, px + 5, py + 5], fill=(0xE8, 0xC8, 0x7A))
text((*mp(-38, 20),), "", F(1))
px, py = mp(-20, 38)
text((px - 24, py + 66), "集落（圏内18）", F(16), fill=(0xF0, 0xDC, 0xA8))
# west snow hill
hx, hy = mp(-30, 18)
ell([hx - 30, hy - 30, hx + 30, hy + 30], fill=(0xC8, 0xD8, 0xE8))
text((hx - 34, hy - 58), "西の雪山", F(16), fill=(0xD8, 0xE8, 0xF4))
# nest
nx, ny = mp(*nest)
ell([nx - 13 * sc, ny - 13 * sc, nx + 13 * sc, ny + 13 * sc],
    fill=(0xE8, 0xF2, 0xFA), outline=(0x6A, 0xB8, 0xE8), width=3 * SS)
ell([nx - 9 * sc, ny - 9 * sc, nx + 9 * sc, ny + 9 * sc],
    outline=(0x9A, 0xC8, 0xE8), width=2 * SS)
text((nx - 66, ny + 58), "氷のドラゴンの巣", F(20), fill=(0xB8, 0xE0, 0xFA))
# wyrm glyph over nest
line([(nx - 26, ny - 14), (nx, ny - 26), (nx + 26, ny - 14)],
     fill="white", width=5 * SS)
ell([nx - 7, ny - 20, nx + 7, ny - 6], fill="white")
text((nx - 52, ny - 62), "ゼーファン確定湧き", F(17), fill="white")

# --- right: nest close-up ---
rx, ry, rs = 1010, 430, 15
text((rx - 190, 118), "巣の中（拡大・模式図）", F(21), fill=(0xD8, 0xE8, 0xF4))
for dx in range(-13, 14):
    for dz in range(-13, 14):
        r = math.hypot(dx, dz)
        if r > 13.5:
            continue
        x, y = rx + dx * rs, ry + dz * rs
        if 9.5 < r <= 12.5:
            sector = math.floor((math.atan2(dz, dx) + math.pi) / (math.pi / 8))
            h = 3 + (sector * 7) % 3
            if dx >= 8 and abs(dz) <= 2:
                h = 1
            col = [(0xD8, 0xE8, 0xF4), (0xB8, 0xD4, 0xEC),
                   (0x8A, 0xBE, 0xE4), (0x5E, 0xA4, 0xD8)][min(h, 3)]
            if h == 1:
                col = (0xE8, 0xD8, 0xA8)
        else:
            col = (0xC8, 0xDE, 0xF0) if (dx + dz * 2) % 7 == 0 else (0xF2, 0xF6, 0xFA)
        rect([x - rs / 2, y - rs / 2, x + rs / 2, y + rs / 2], fill=col)
# spikes
for sx, sz, sh in ((-15, -6, 7), (-14, 7, 6), (-6, -15, 5), (4, -15, 6),
                   (13, -10, 5), (-16, 1, 5), (10, 13, 4)):
    x, y = rx + sx * rs, ry + sz * rs
    d.polygon([((x - 8) * SS, (y + 8) * SS), ((x + 8) * SS, (y + 8) * SS),
               (x * SS, (y - sh * 4) * SS)], fill=(0x7A, 0xB8, 0xE0))
text((rx + 150, ry - 262), "氷柱", F(16), fill=(0xA8, 0xD4, 0xF2))
# entrance label
ex, ey = rx + 11 * rs, ry
text((ex + 30, ey - 12), "入口（東）", F(16), fill=(0xF0, 0xDC, 0xA8))
# dung blocks
spots = [(-4, -3), (-2, 4), (3, -4), (5, 2), (0, -6), (-6, 1), (2, 6)]
for sx, sz in spots:
    x, y = rx + sx * rs, ry + sz * rs
    rect([x - 11, y - 11, x + 11, y + 11], fill=(0xE8, 0xE2, 0xD2),
         outline=(0x9A, 0x8A, 0x6A), width=2 * SS)
    ell([x - 5, y - 5, x + 5, y + 5], fill=(0xC8, 0xBA, 0x96))
text((rx - 196, ry + 216), "白竜の排泄物ブロック ×8（1か所は2段）", F(18),
     fill=(0xE8, 0xDC, 0xBE))
text((rx - 196, ry + 246), "壊す → 白竜のうんこ入手（5分後に補充）", F(18),
     fill=(0xE8, 0xDC, 0xBE))
# wyrm over bowl
line([(rx - 90, ry - 120), (rx, ry - 152), (rx + 90, ry - 120)],
     fill="white", width=7 * SS)
ell([rx - 16, ry - 140, rx + 16, ry - 108], fill="white")
text((rx - 130, ry - 262), "ゼーファン（巣の上に滞空）", F(18), fill="white")

# --- bottom notes ---
notes = [
    "・倒されても5分後に巣へ再湧き（確定湧き）／強さはボス部屋と同じスケール HP950・攻撃23.4（仮）",
    "・巣のゼーファンはフィールドの守護者：倒しても上層への道は開かない（階層ボスはボス部屋のまま）",
    "・生成済み55層にも一度だけ後付け／見た目はバニラ質感流用でZIP不要／プロトコル変更なし",
]
for i, note in enumerate(notes):
    text((26, H - 96 + i * 30), note, F(17, False), fill=(0xC8, 0xD4, 0xE0))

out = ROOT / "preview_fix332_white_wyrm_nest.png"
img = img.resize((W, H), Image.LANCZOS)
img.save(out)
print(out)
