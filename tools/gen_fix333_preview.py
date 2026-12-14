#!/usr/bin/env python3
"""fix333 preview: SAO armor 11 pieces from supplied texture pack.
Shows the supplied item icons as-is. Asserts wiring. Idempotent."""
import hashlib
import json
import pathlib
import zipfile
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"
ARMOR = (ROOT / "src/main/java/com/example/saomod/ModArmorItems.java").read_text()
SKIRT = (ROOT / "src/main/java/com/example/saomod/client/CoatSkirtLayer.java").read_text()
SAOMOD = (ROOT / "src/main/java/com/example/saomod/SaoMod.java").read_text()
TABS = (ROOT / "src/main/java/com/example/saomod/ModCreativeTabs.java").read_text()
CLIENT = (ROOT / "src/main/java/com/example/saomod/client/ClientSetup.java").read_text()

PIECES = [
    ("blackwyrm_coat", "ブラックワームコート", "胴・防御9", True),
    ("coat_of_midnight", "コート・オブ・ミッドナイト", "胴・防御7", True),
    ("nocturnal_coat", "ノクターナルコート", "胴・防御8", True),
    ("snow_wolf_fur_coat", "スノーウルフファーコート", "胴・防御7", True),
    ("pale_riders_jacket", "ペイルライダーズジャケット", "胴・防御7", False),
    ("silver_chestguard", "シルバーチェストガード", "胴・防御8", False),
    ("silverthread_armor", "シルバースレッドアーマー", "胴・防御7", False),
    ("florite_belt", "フローライトベルト", "脚・防御4", False),
    ("fairy_boots", "フェアリーブーツ", "足・防御3", False),
    ("huginns_claw", "フギンの爪", "足・防御3", False),
    ("muninns_talon", "ムニンの鉤爪", "足・防御3", False),
]

# wiring
assert "ModArmorItems.ITEMS.register(modEventBus)" in SAOMOD
assert "ModArmorItems.ALL.forEach" in TABS
assert "new CoatSkirtLayer(playerRenderer" in CLIENT
assert "PLAYER_OUTER_ARMOR" in CLIENT
assert "_layer_2.png" in SKIRT and "hasCoatSkirt" in SKIRT
for pid, ja, slot, skirt in PIECES:
    assert f'"{pid}"' in ARMOR, pid
    model = json.loads((RES / f"assets/saomod/models/item/{pid}.json").read_text())
    assert model["textures"]["layer0"] == f"saomod:item/{pid}"
    assert (RES / f"assets/saomod/textures/item/{pid}.png").exists()
    layer = 2 if pid == "florite_belt" else 1
    assert (RES / f"assets/saomod/textures/models/armor/{pid}_layer_{layer}.png").exists()
    if skirt:
        assert (RES / f"assets/saomod/textures/models/armor/{pid}_layer_2.png").exists()
    for lang in ("ja_jp", "en_us"):
        data = json.loads((RES / f"assets/saomod/lang/{lang}.json").read_text())
        assert f"item.saomod.{pid}" in data, (lang, pid)

# supplied textures byte-identical
zpath = pathlib.Path.home() / "workspace/user/files/SAO-Armor11-Textures.zip"
if zpath.exists():
    z = zipfile.ZipFile(zpath)
    assert len(z.namelist()) == 26
    for name in z.namelist():
        local = (RES / name).read_bytes()
        assert hashlib.md5(local).digest() == hashlib.md5(z.read(name)).digest(), name

SS = 2
W, H = 1280, 820
img = Image.new("RGB", (W * SS, H * SS), (0x2B, 0x36, 0x42))
d = ImageDraw.Draw(img, "RGBA")


def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)


def text(xy, s, f, **k):
    d.text((xy[0] * SS, xy[1] * SS), s, font=f, **k)


text((48, 34), "fix333 防具11種（供給テクスチャそのまま）", F(34), fill=(255, 255, 255))
text((48, 84), "胴7（コート4種は脚の裾 layer_2 も描画）／脚ベルト1／足3　・　アイテムタブ入り　・　数値は仮",
     F(20, False), fill=(190, 210, 225))

for i, (pid, ja, slot, skirt) in enumerate(PIECES):
    col, row = i % 4, i // 4
    x, y = 48 + col * 305, 140 + row * 215
    d.rounded_rectangle([x * SS, y * SS, (x + 285) * SS, (y + 195) * SS],
                        radius=14 * SS, fill=(52, 64, 78), outline=(110, 130, 150),
                        width=2 * SS)
    icon = Image.open(RES / f"assets/saomod/textures/item/{pid}.png").convert("RGBA")
    icon = icon.resize((128 * SS, 128 * SS), Image.NEAREST)
    img.paste(icon, ((x + 18) * SS, (y + 34) * SS), icon)
    lines = [ja[i:i + 7] for i in range(0, len(ja), 7)]
    for li, ln in enumerate(lines[:2]):
        text((x + 158, y + 36 + li * 24), ln, F(17), fill=(255, 255, 255))
    text((x + 158, y + 92), slot, F(18, False), fill=(170, 220, 255))
    if skirt:
        text((x + 158, y + 120), "裾あり", F(18, False), fill=(255, 210, 130))
    text((x + 18, y + 168), pid, F(15, False), fill=(150, 165, 180))

out = ROOT / "preview_fix333_armor.png"
img.save(out)
print(out)
