#!/usr/bin/env python3
"""fix489: Aincrad/Lisbeth forge table + furnace split, vanilla UI.

Verifies the wiring (ids, lang, menus, pink variant, no workshop
background) and renders preview_fix489_forge_furnace_vanilla_ui.png
from the implemented layout constants. Idempotent.
"""
import json
import pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = ROOT / "src/main/java/com/example/saomod"
RES = ROOT / "src/main/resources"


def read(p):
    return pathlib.Path(p).read_text()


ui = read(SRC / "client/LisbethUi.java")
assert "lisbeth_blacksmith" not in ui, "workshop background still used"
assert 'literal("リズベットの鍛冶屋")' not in ui, "banner still drawn"
assert "0xFFC6C6C6" in ui and "PINK = 0xFFF25CA2" in ui
assert "WIDTH = 340" in ui and "HEIGHT = 224" in ui

blocks = read(SRC / "ModBlocks.java")
for reg in ('"lisbeth_anvil"', '"lisbeth_forge_table"',
            '"lisbeth_furnace"', '"lisbeth_forge_furnace"'):
    assert reg in blocks, reg
items = read(SRC / "ModItems.java")
assert "LISBETH_FORGE_TABLE" in items and "LISBETH_FORGE_FURNACE" in items
be = read(SRC / "ModBlockEntities.java")
assert "LISBETH_FORGE_TABLE.get()" in be
tabs = read(SRC / "ModCreativeTabs.java")
assert tabs.count("LISBETH_FORGE") == 2

for menu in ("menu/LisbethAnvilMenu.java", "menu/LisbethFurnaceMenu.java"):
    s = read(SRC / menu)
    assert "isLisbethVariant()" in s, menu
    assert "LISBETH_FORGE" in s, menu  # stillValid accepts both
for screen in ("client/LisbethAnvilScreen.java",
               "client/LisbethFurnaceScreen.java"):
    s = read(SRC / screen)
    assert "menu.isLisbethVariant()" in s, screen
    assert "drawBanner" not in s and "ACCENT" not in s, screen

ja = json.loads(read(RES / "assets/saomod/lang/ja_jp.json"))
en = json.loads(read(RES / "assets/saomod/lang/en_us.json"))
assert ja["item.saomod.lisbeth_anvil"] == "アインクラッドの鍛冶台"
assert ja["item.saomod.lisbeth_forge_table"] == "リズベットの鍛冶台"
assert ja["item.saomod.lisbeth_furnace"] == "アインクラッドの炉"
assert ja["item.saomod.lisbeth_forge_furnace"] == "リズベットの炉"
assert en["item.saomod.lisbeth_anvil"] == "Aincrad Forge Table"
assert en["item.saomod.lisbeth_forge_furnace"] == "Lisbeth's Furnace"
assert "アインクラッドの鍛冶台" in ja["tooltip.saomod.enhance_crystal"]

for name in ("lisbeth_forge_table", "lisbeth_forge_furnace"):
    for rel in (f"assets/saomod/blockstates/{name}.json",
                f"assets/saomod/models/item/{name}.json",
                f"data/saomod/loot_tables/blocks/{name}.json"):
        json.loads(read(RES / rel))
json.loads(read(RES / "data/saomod/loot_tables/blocks/lisbeth_anvil.json"))
anvil_tag = json.loads(read(RES / "data/minecraft/tags/blocks/anvil.json"))
assert "saomod:lisbeth_forge_table" in anvil_tag["values"]
pick = json.loads(read(
    RES / "data/minecraft/tags/blocks/mineable/pickaxe.json"))
assert "saomod:lisbeth_forge_table" in pick["values"]
assert "saomod:lisbeth_forge_furnace" in pick["values"]

# --- preview: implemented layout, 2x scale, 4 panels ---
from PIL import Image, ImageDraw, ImageFont

FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
try:
    f_title = ImageFont.truetype(FONT, 22)
    f_small = ImageFont.truetype(FONT, 17)
    f_head = ImageFont.truetype(FONT, 30)
except OSError:
    f_title = f_small = f_head = ImageFont.load_default()

S = 2  # scale
PW, PH = 340 * S, 224 * S
img = Image.new("RGB", (PW * 2 + 60, PH * 2 + 150), (24, 24, 28))
d = ImageDraw.Draw(img)
d.text((30, 18), "fix489 鍛冶台／炉 バニラUI＋リズベット側ピンクライン",
       font=f_head, fill=(240, 240, 240))
d.text((30, 58), "背景写真削除・バニラ灰 #C6C6C6・配置340×224維持。"
       "既存ID＝アインクラッド、リズベットは別アイテム（機能は当面同じ）",
       font=f_small, fill=(170, 170, 170))

PANEL, SLOT, DARK, LIGHT, PINK = (198,) * 3, (139,) * 3, (55,) * 3, \
    (255,) * 3, (242, 92, 162)
TEXT, DIM, WARN = (64,) * 3, (96,) * 3, (154, 90, 0)


def slot(x, y, pink_frame=False):
    d.rectangle([x, y, x + 18 * S, y + 18 * S], fill=SLOT)
    d.line([x, y, x + 18 * S, y], fill=DARK, width=S)
    d.line([x, y, x, y + 18 * S], fill=DARK, width=S)
    d.line([x, y + 18 * S, x + 18 * S, y + 18 * S], fill=LIGHT, width=S)
    d.line([x + 18 * S, y, x + 18 * S, y + 18 * S], fill=LIGHT, width=S)
    if pink_frame:
        d.rectangle([x - S, y - S, x + 19 * S, y + 19 * S],
                    outline=PINK, width=S)


def button(x, y, w, h, label, pink):
    bg = (185, 120, 155) if pink else (111, 111, 111)
    d.rectangle([x, y, x + w, y + h], fill=bg, outline=(0, 0, 0))
    d.line([x, y, x + w, y], fill=LIGHT, width=S)
    tw = d.textlength(label, font=f_small)
    d.text((x + (w - tw) / 2, y + h / 2 - 10), label, font=f_small,
           fill=(255, 255, 255))


def inventory(x, y):
    d.rectangle([x + 160 * S, y + 122 * S, x + 332 * S, y + 218 * S],
                fill=(189,) * 3, outline=DARK)
    d.text((x + 168 * S, y + 124 * S), "インベントリ",
           font=f_small, fill=DIM)
    for r in range(3):
        for c in range(9):
            slot(x + (168 + c * 18) * S, y + (138 + r * 18) * S)
    for c in range(9):
        slot(x + (168 + c * 18) * S, y + 196 * S)


def panel(x, y, title, pink, kind):
    d.rectangle([x, y, x + PW, y + PH], fill=PANEL)
    d.line([x, y, x + PW, y], fill=LIGHT, width=S)
    d.line([x, y, x, y + PH], fill=LIGHT, width=S)
    d.line([x, y + PH, x + PW, y + PH], fill=(85,) * 3, width=S)
    d.line([x + PW, y, x + PW, y + PH], fill=(85,) * 3, width=S)
    if pink:
        d.rectangle([x + S, y + S, x + PW - S, y + 4 * S], fill=PINK)
    ty = y + (10 if pink else 8) * S
    d.text((x + 12 * S, ty), title, font=f_title, fill=TEXT)
    if pink:
        tw = d.textlength(title, font=f_title)
        d.rectangle([x + 12 * S, ty + 13 * S,
                     x + 12 * S + tw + 24 * S, ty + 15 * S], fill=PINK)
    d.rectangle([x + 12 * S, y + 82 * S,
                 x + (156 if kind == "forge" else 160) * S, y + 178 * S],
                fill=(189,) * 3, outline=DARK)
    if kind == "forge":
        slot(x + 20 * S, y + 96 * S)
        slot(x + 62 * S, y + 96 * S)
        slot(x + 116 * S, y + 96 * S, pink)
        d.text((x + 42 * S, y + 100 * S), "+", font=f_title, fill=TEXT)
        d.text((x + 84 * S, y + 100 * S), "=", font=f_title, fill=TEXT)
        d.text((x + 20 * S, y + 122 * S), "SAO武器クラフトはこの鍛冶台で",
               font=f_small, fill=DIM)
        d.text((x + 20 * S, y + 134 * S), "+37 → 成功率20%（鍛冶+10%込み）",
               font=f_small, fill=WARN)
        button(x + 20 * S, y + 144 * S, 62 * S, 16 * S, "強化×1", pink)
        button(x + 88 * S, y + 144 * S, 62 * S, 16 * S, "強化×10", pink)
        d.text((x + 20 * S, y + 166 * S), "失敗でも結晶は消える",
               font=f_small, fill=WARN)
    else:
        slot(x + 20 * S, y + 96 * S, pink)
        slot(x + 20 * S, y + 128 * S)
        fx, fy = x + 24 * S, y + 114 * S
        d.polygon([(fx + 4 * S, fy), (fx + 8 * S, fy + 8 * S),
                   (fx, fy + 8 * S)], fill=(255, 138, 30))
        button(x + 46 * S, y + 92 * S, 42 * S, 18 * S, "溶かす", pink)
        button(x + 46 * S, y + 116 * S, 42 * S, 18 * S, "全部", pink)
        for i in range(6):
            slot(x + (94 + (i % 3) * 18) * S, y + (96 + (i // 3) * 18) * S)
        d.text((x + 20 * S, y + 147 * S), "燃料", font=f_small, fill=WARN)
        d.text((x + 94 * S, y + 85 * S), "素材", font=f_small, fill=TEXT)
        d.text((x + 20 * S, y + 156 * S), "→ 鉄インゴット×3",
               font=f_small, fill=TEXT)
        d.text((x + 20 * S, y + 167 * S), "耐久が減ってると還元も減る",
               font=f_small, fill=DIM)
    inventory(x, y)


panel(30, 100, "アインクラッドの鍛冶台", False, "forge")
panel(30 + PW + 20, 100, "リズベットの鍛冶台", True, "forge")
panel(30, 100 + PH + 20, "アインクラッドの炉", False, "furnace")
panel(30 + PW + 20, 100 + PH + 20, "リズベットの炉", True, "furnace")
out = ROOT / "preview_fix489_forge_furnace_vanilla_ui.png"
img.save(out)
print("OK", out)
