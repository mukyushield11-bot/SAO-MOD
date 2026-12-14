#!/usr/bin/env python3
"""fix418プレビュー生成＋配線assert。冪等。
月影の斥候（Moon Scout）防具4部位、供給Moon-Scout.zipテクスチャ無改変。"""
import hashlib
import json
import zipfile
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
J = ROOT / "src/main/java/com/example/saomod"
RES = ROOT / "src/main/resources/assets/saomod"
PARTS = ("helmet", "chestplate", "leggings", "boots")
JA = {"helmet": "ヘルム", "chestplate": "チェストプレート",
      "leggings": "レギンス", "boots": "ブーツ"}

armor = (J / "ModArmorItems.java").read_text()
for part, slot in zip(PARTS, ("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS")):
    assert f'new Piece("moon_scout_{part}", "moon_scout", ' \
           f'ArmorItem.Type.{slot}' in armor
    assert f"MOON_SCOUT_{part.upper()}" in armor.split("ALL = List.of(")[1]
    model = json.loads((RES / f"models/item/moon_scout_{part}.json").read_text())
    assert model["textures"]["layer0"] == f"saomod:item/moon_scout_{part}"
    assert f'"item.saomod.moon_scout_{part}": "月影の斥候{JA[part]}"' in \
        (RES / "lang/ja_jp.json").read_text()
    assert f'"item.saomod.moon_scout_{part}": "Moon Scout {part.title()}"' in \
        (RES / "lang/en_us.json").read_text()

# 供給テクスチャ無改変（md5一致）
supplied = zipfile.ZipFile(Path.home() / "workspace/user/files/Moon-Scout.zip")
assert sorted(supplied.namelist()) == sorted(
    [f"assets/saomod/textures/item/moon_scout_{p}.png" for p in PARTS]
    + [f"assets/saomod/textures/models/armor/moon_scout_layer_{i}.png"
       for i in (1, 2)])
for name in supplied.namelist():
    local = ROOT / "src/main/resources" / name
    assert hashlib.md5(local.read_bytes()).hexdigest() == \
        hashlib.md5(supplied.read(name)).hexdigest(), name
for part in PARTS:
    assert Image.open(RES / f"textures/item/moon_scout_{part}.png").size == (64, 64)
for i in (1, 2):
    assert Image.open(
        RES / f"textures/models/armor/moon_scout_layer_{i}.png").size == (128, 64)

W, H = 1280, 640
sheet = Image.new("RGB", (W, H), (28, 30, 40))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    mid = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 22)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((36, 26), "fix418 月影の斥候（Moon Scout）", font=font,
       fill=(255, 220, 130))
d.text((36, 70), "供給Moon-Scout.zip統合・テクスチャ無改変（md5一致）",
       font=small, fill=(200, 208, 225))

for col, part in enumerate(PARTS):
    x = 36 + col * 200
    bg = Image.new("RGB", (176, 176), (60, 64, 80))
    icon = Image.open(RES / f"textures/item/moon_scout_{part}.png") \
        .resize((160, 160), Image.NEAREST)
    bg.paste(icon, (8, 8), icon)
    sheet.paste(bg, (x, 120))
    d.text((x, 308), JA[part], font=small,
           fill=(200, 208, 225))

x = 36 + 4 * 200
for i in (1, 2):
    layer = Image.open(RES / f"textures/models/armor/moon_scout_layer_{i}.png") \
        .resize((384, 192), Image.NEAREST)
    bg = Image.new("RGB", (384, 192), (60, 64, 80))
    bg.paste(layer, (0, 0), layer)
    sheet.paste(bg, (x, 120 + (i - 1) * 220))
    d.text((x, 120 + (i - 1) * 220 + 196), f"着用 layer_{i} 128x64",
           font=small, fill=(200, 208, 225))

lines = [
    "頭・胴・脚・足の4部位セット",
    "防御 頭2／胴7／脚5／足4（仮）",
    "アイコン64・着用128x64",
    "クリエイティブのアイテムタブ入り",
    "レシピ・入手経路は未定",
]
for i, line in enumerate(lines):
    d.text((36, 380 + i * 36), "・" + line, font=mid, fill=(235, 238, 245))

sheet.save(ROOT / "preview_fix418_moon_scout.png")
print("preview saved")
