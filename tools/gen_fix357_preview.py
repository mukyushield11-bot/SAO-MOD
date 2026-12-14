#!/usr/bin/env python3
"""fix357 preview: 5 armor sets x3 pieces from SAO-Armor-15.zip.
Shows supplied item icons as-is. Asserts wiring. Idempotent."""
import hashlib
import json
import pathlib
import zipfile
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"
ARMOR = (ROOT / "src/main/java/com/example/saomod/ModArmorItems.java").read_text()
TABS = (ROOT / "src/main/java/com/example/saomod/ModCreativeTabs.java").read_text()

SETS = [
    ("academy", "アカデミー", (7, 5, 3)),
    ("black_knight", "黒騎士", (9, 6, 4)),
    ("blood_oath_female", "血盟騎士団（女）", (8, 6, 3)),
    ("blood_oath_male", "血盟騎士団（男）", (8, 6, 3)),
    ("blue_knight", "青騎士", (8, 6, 4)),
]
PARTS = [("chestplate", "胴"), ("leggings", "脚"), ("boots", "足")]

assert "ModArmorItems.ALL.forEach" in TABS
assert 'piece.material()' in ARMOR
for sid, ja, defs in SETS:
    for layer in (1, 2):
        p = RES / f"assets/saomod/textures/models/armor/{sid}_layer_{layer}.png"
        assert p.exists() and Image.open(p).size == (128, 64), p
    for (part, _), df in zip(PARTS, defs):
        pid = f"{sid}_{part}"
        assert f'new Piece("{pid}", "{sid}"' in ARMOR, pid
        assert pid.upper() in ARMOR.split("ALL = List.of(")[1], pid
        model = json.loads((RES / f"assets/saomod/models/item/{pid}.json").read_text())
        assert model["textures"]["layer0"] == f"saomod:item/{pid}"
        icon = RES / f"assets/saomod/textures/item/{pid}.png"
        assert icon.exists() and Image.open(icon).size == (64, 64), pid
        for lang in ("ja_jp", "en_us"):
            data = json.loads((RES / f"assets/saomod/lang/{lang}.json").read_text())
            assert f"item.saomod.{pid}" in data, (lang, pid)

# supplied textures byte-identical (25 files)
zpath = pathlib.Path.home() / "workspace/user/files/SAO-Armor-15.zip"
if zpath.exists():
    z = zipfile.ZipFile(zpath)
    assert len(z.namelist()) == 25
    for name in z.namelist():
        local = (RES / name).read_bytes()
        assert hashlib.md5(local).digest() == hashlib.md5(z.read(name)).digest(), name

SS = 2
W, H = 1280, 900
img = Image.new("RGB", (W * SS, H * SS), (0x2B, 0x36, 0x42))
d = ImageDraw.Draw(img, "RGBA")


def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)


def text(xy, s, f, **k):
    d.text((xy[0] * SS, xy[1] * SS), s, font=f, **k)


text((48, 30), "fix357 装備追加：防具5セット×3部位＝15種", F(34), fill=(255, 255, 255))
text((48, 80), "供給テクスチャそのまま（アイコン64・着用128）／兜なし／アイテムタブ入り／数値は仮",
     F(20, False), fill=(190, 210, 225))

for row, (sid, ja, defs) in enumerate(SETS):
    y = 130 + row * 150
    text((48, y + 8), ja, F(24), fill=(255, 255, 255))
    text((48, y + 44), sid, F(15, False), fill=(150, 165, 180))
    text((48, y + 70), f"防御 {defs[0]}/{defs[1]}/{defs[2]}", F(17, False),
         fill=(170, 220, 255))
    for col, (part, slot) in enumerate(PARTS):
        x = 330 + col * 310
        d.rounded_rectangle([x * SS, y * SS, (x + 290) * SS, (y + 132) * SS],
                            radius=12 * SS, fill=(52, 64, 78),
                            outline=(110, 130, 150), width=2 * SS)
        icon = Image.open(RES / f"assets/saomod/textures/item/{sid}_{part}.png").convert("RGBA")
        icon = icon.resize((112 * SS, 112 * SS), Image.NEAREST)
        img.paste(icon, ((x + 14) * SS, (y + 10) * SS), icon)
        text((x + 140, y + 22), f"{slot}・防御{defs[col]}", F(20), fill=(255, 255, 255))
        text((x + 136, y + 58), f"{sid}_{part}", F(11, False), fill=(150, 165, 180))

out = ROOT / "preview_fix357_armor15.png"
img.save(out)
print(out)
