#!/usr/bin/env python3
"""fix409 preview: 8 armor sets x 4 parts = 32 pieces. Asserts wiring."""
import json
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"
ARMOR = (ROOT / "src/main/java/com/example/saomod/ModArmorItems.java").read_text()
TABS = (ROOT / "src/main/java/com/example/saomod/ModCreativeTabs.java").read_text()

SETS = [
    ("fuurinkazan", "風林火山", (3, 7, 5, 3)),
    ("holy_dragon", "聖竜連合", (3, 8, 6, 4)),
    ("laughing_coffin", "笑う棺桶", (3, 8, 5, 4)),
    ("sylph", "シルフ", (2, 7, 5, 4)),
    ("salamander", "サラマンダー", (3, 8, 6, 3)),
    ("undine", "ウンディーネ", (3, 7, 6, 3)),
    ("spriggan", "スプリガン", (3, 7, 5, 4)),
    ("cait_sith", "ケットシー", (2, 7, 5, 4)),
]
PARTS = [("helmet", "頭"), ("chestplate", "胴"), ("leggings", "脚"), ("boots", "足")]

assert "ModArmorItems.ALL.forEach" in TABS
assert "All 58 pieces" in ARMOR
count = 0
for sid, ja, defs in SETS:
    for layer in (1, 2):
        p = RES / f"assets/saomod/textures/models/armor/{sid}_layer_{layer}.png"
        assert p.exists() and Image.open(p).size == (128, 64), p
        # helmet region painted on layer_1, leggings region on layer_2
        im = Image.open(p).convert("RGBA")
        region = im.crop((16, 16, 32, 32)) if layer == 1 else im.crop((16, 40, 24, 64))
        assert sum(1 for px in region.getdata() if px[3] > 10) > 100, p
    for (part, _), df in zip(PARTS, defs):
        pid = f"{sid}_{part}"
        count += 1
        assert f'new Piece("{pid}", "{sid}"' in ARMOR, pid
        assert pid.upper() in ARMOR.split("ALL = List.of(")[1], pid
        model = json.loads((RES / f"assets/saomod/models/item/{pid}.json").read_text())
        assert model["textures"]["layer0"] == f"saomod:item/{pid}"
        icon = RES / f"assets/saomod/textures/item/{pid}.png"
        assert icon.exists() and Image.open(icon).size == (64, 64), pid
        for lang in ("ja_jp", "en_us"):
            data = json.loads((RES / f"assets/saomod/lang/{lang}.json").read_text())
            assert f"item.saomod.{pid}" in data, (lang, pid)
assert count == 32, count

SS = 2
W, H = 1280, 1040
img = Image.new("RGB", (W * SS, H * SS), (0x2B, 0x36, 0x42))
d = ImageDraw.Draw(img, "RGBA")


def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)


def text(xy, s, f, **k):
    d.text((xy[0] * SS, xy[1] * SS), s, font=f, **k)


text((48, 26), "fix409 装備追加：防具8セット×4部位＝32点", F(34), fill=(255, 255, 255))
text((48, 72), "頭・胴・脚・足／アイコン64・着用128／アイテムタブ入り／数値は仮／合計58種",
     F(20, False), fill=(190, 210, 225))

for row, (sid, ja, defs) in enumerate(SETS):
    y = 116 + row * 114
    text((48, y + 6), ja, F(23), fill=(255, 255, 255))
    text((48, y + 38), sid, F(13, False), fill=(150, 165, 180))
    text((48, y + 60), f"防御 {defs[0]}/{defs[1]}/{defs[2]}/{defs[3]}", F(15, False),
         fill=(170, 220, 255))
    for col, (part, slot) in enumerate(PARTS):
        x = 300 + col * 238
        d.rounded_rectangle([x * SS, y * SS, (x + 222) * SS, (y + 100) * SS],
                            radius=10 * SS, fill=(52, 64, 78),
                            outline=(110, 130, 150), width=2 * SS)
        icon = Image.open(RES / f"assets/saomod/textures/item/{sid}_{part}.png").convert("RGBA")
        icon = icon.resize((84 * SS, 84 * SS), Image.NEAREST)
        img.paste(icon, ((x + 8) * SS, (y + 8) * SS), icon)
        text((x + 104, y + 18), f"{slot}・防御{defs[col]}", F(18), fill=(255, 255, 255))
        text((x + 102, y + 50), part, F(13, False), fill=(150, 165, 180))

out = ROOT / "preview_fix409_armor32.png"
img.save(out)
print(out)
