#!/usr/bin/env python3
"""fix360 preview: rare gun skins + wiring asserts."""
import glob
import json
import os

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.join(os.path.dirname(__file__), "..")
RES = os.path.join(ROOT, "src/main/resources/assets/saomod")
JAVA = os.path.join(ROOT, "src/main/java/com/example/saomod")

RARE = [("abyss", "深淵紫", "紫×銀の装飾＋シアンの宝石"),
        ("crystal", "蒼晶", "青い結晶ファセット"),
        ("argent", "白銀金", "銀地に金の唐草"),
        ("champion", "覇王", "白×金＋赤い炎"),
        ("rogue", "黒紅", "黒地に光る赤ライン")]

# --- wiring asserts ---
gun_skin = open(os.path.join(JAVA, "ggo/GunSkin.java")).read()
for sid, label, _ in RARE:
    assert f'"{sid}"' in gun_skin and label in gun_skin
assert gun_skin.count(", true)") == 5
assert "displayLabel" in gun_skin
# Ordinals: rare skins appended after cyber (index 6).
assert gun_skin.index('"cyber"') < gun_skin.index('"abyss"')
screen = open(os.path.join(
    JAVA, "client/GgoWorkbenchScreen.java")).read()
assert "skin.rare ? 0xFFE3B341" in screen
assert "SKIN_CELL = 16" in screen  # 12 skins, 4x3 grid
models = glob.glob(os.path.join(RES, "models/item/*_3d_*.json"))
assert len(models) == 67 * 11, len(models)
for sid, _, _ in RARE:
    assert os.path.exists(os.path.join(
        RES, f"textures/item/skin/{sid}.png"))
    assert len(glob.glob(os.path.join(
        RES, f"models/item/*_3d_{sid}.json"))) == 67
base = json.load(open(os.path.join(RES, "models/item/ak47.json")))
assert len(base["overrides"]) == 12
assert base["overrides"][-1]["predicate"] == {
    "saomod:held": 1, "saomod:skin": 11}
assert base["overrides"][-1]["model"].endswith("_3d_rogue")


def jfont(size):
    for p in glob.glob("/usr/share/fonts/**/NotoSansCJK*.ttc",
                       recursive=True):
        try:
            return ImageFont.truetype(p, size)
        except Exception:
            pass
    return ImageFont.load_default()


# Rifle silhouette (side view) as polygons in a 560x120 box.
SIL = [
    [(10, 55), (120, 50), (150, 38), (330, 34), (470, 40),
     (545, 44), (545, 56), (470, 58), (400, 62), (360, 60),
     (330, 78), (300, 78), (285, 62), (240, 62), (225, 95),
     (195, 95), (185, 64), (140, 66), (120, 92), (88, 92),
     (78, 66), (10, 72)],
    [(150, 38), (190, 22), (300, 22), (330, 34)],  # carry handle
    [(300, 78), (330, 78), (322, 112), (292, 112)],  # magazine
]

W, H = 980, 800
img = Image.new("RGB", (W, H), (24, 27, 34))
d = ImageDraw.Draw(img)
d.text((30, 18), "fix360 銃レアスキン追加（★レア5種）",
       font=jfont(30), fill=(255, 214, 110))
d.text((30, 58), "カスタマイズ画面で選択、金枠表示。全67種の銃に対応",
       font=jfont(19), fill=(200, 205, 215))

y = 100
for sid, label, desc in RARE:
    atlas = Image.open(os.path.join(
        RES, f"textures/item/skin/{sid}.png")).convert("RGB")
    # Tile the atlas quadrants across the silhouette.
    tile = Image.new("RGB", (560, 120))
    for ty in range(0, 120, 64):
        for tx in range(0, 560, 64):
            tile.paste(atlas, (tx, ty))
    sil = [[(x, 60 + (yy - 60) * 1.45) for x, yy in poly]
           for poly in SIL]
    mask = Image.new("L", (560, 120), 0)
    md = ImageDraw.Draw(mask)
    for poly in sil:
        md.polygon(poly, fill=255)
    img.paste(tile, (30, y), mask)
    d = ImageDraw.Draw(img)
    for poly in sil:
        d.line([(x + 30, yy + y) for x, yy in poly]
               + [(poly[0][0] + 30, poly[0][1] + y)],
               fill=(255, 227, 65), width=2)
    d.text((620, y + 18), f"★{label}", font=jfont(28),
           fill=(255, 214, 110))
    d.text((620, y + 56), desc, font=jfont(18),
           fill=(200, 205, 215))
    # Atlas thumbnail.
    img.paste(atlas.resize((64, 64), Image.NEAREST), (880, y + 24))
    d = ImageDraw.Draw(img)
    d.rectangle([879, y + 23, 945, y + 89],
                outline=(255, 227, 65), width=2)
    y += 128

d.text((30, y + 6),
       "既存スキンの番号は不変。見た目のみ、性能不変。"
       "テクスチャ5枚はZIPアップロード",
       font=jfont(18), fill=(160, 168, 180))
out = os.path.join(ROOT, "preview_fix360_rare_gun_skins.png")
img.save(out)
print(out)
