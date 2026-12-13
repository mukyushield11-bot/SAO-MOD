#!/usr/bin/env python3
"""fix258 preview: gun categories.

Reads the category labels from GunItem.java and the per-category gun
counts from ModGunItems.java (+ hecate_ii in ModItems.java), asserts
the display wiring, and draws the category table + tooltip mock.
Idempotent: same sources -> same PNG bytes.
"""
import collections
import pathlib
import re

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
GUN = (ROOT / "src/main/java/com/example/saomod/item/GunItem.java").read_text()
GUNS = (ROOT / "src/main/java/com/example/saomod/ModGunItems.java").read_text()
ITEMS = (ROOT / "src/main/java/com/example/saomod/ModItems.java").read_text()
STACIA = (ROOT / "src/main/java/com/example/saomod/client/StaciaScreen.java").read_text()
WORKBENCH = (ROOT / "src/main/java/com/example/saomod/client/GgoWorkbenchScreen.java").read_text()
TABS = (ROOT / "src/main/java/com/example/saomod/ModCreativeTabs.java").read_text()
MERCHANT = (ROOT / "src/main/java/com/example/saomod/entity/GgoMerchantEntity.java").read_text()

# Wiring: tooltip, Stacia window, workbench, creative tab, merchant.
assert "gunClass.categoryLine()" in GUN, "tooltip category line missing"
assert "categoryLine()" in STACIA, "Stacia category line missing"
assert "gun.categoryLabel()" in WORKBENCH, "workbench category missing"
assert "gunsByCategory()" in TABS, "creative tab grouping missing"
assert "gunsByCategory()" in MERCHANT, "merchant grouping missing"
# Guns have no proficiency (fix201 rule kept).
assert "ProficiencyCategory" not in GUN

# Categories in declaration (= display) order.
CATS = re.findall(
    r'^\s{8}(\w+)\("([^"]+)", "([^"]+)", "([^"]+)"\)[,;]',
    GUN, re.M)
assert len(CATS) == 10, CATS
counts = collections.Counter(re.findall(r"GunClass\.(\w+)", GUNS))
counts["ANTIMATERIEL"] += len(re.findall(r"GunClass\.ANTIMATERIEL", ITEMS))
rows = [(label, short, desc, counts[name]) for name, label, short, desc in CATS]
total = sum(r[3] for r in rows)
for label, short, desc, n in rows:
    print(label, short, n, desc)
print("total", total)
assert total == 69, total
assert all(n > 0 for _, _, _, n in rows), "empty category"

W, H = 1280, 860
img = Image.new("RGB", (W, H), (0x8E, 0xC8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
tiny = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 16)
TEAL = (0x2E, 0xE6, 0xC8)
ORANGE = (0xE8, 0x9A, 0x2E)
d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "銃にもカテゴリ（fix258）", font=font, fill="white")
d.text((W - 560, 20), "表示のみ・銃に熟練度なし／全69種", font=small,
       fill=(0xB8, 0xDC, 0xF2))

# Category table (left).
x0, y0, x1 = 50, 100, 800
row_h = 62
for i, (label, short, desc, n) in enumerate(rows):
    y = y0 + i * row_h
    d.rectangle([x0, y, x1, y + row_h - 8], fill=(255, 255, 255))
    d.ellipse([x0 + 14, y + 8, x0 + 52, y + 46], fill=(0x3A, 0x3A, 0x3A))
    tw = d.textlength(short, font=tiny)
    d.text((x0 + 33 - tw / 2, y + 17), short, font=tiny, fill="white")
    d.text((x0 + 68, y + 6), label, font=small, fill=(40, 40, 40))
    d.text((x0 + 68, y + 32), desc, font=tiny, fill=(110, 110, 110))
    d.rectangle([x1 - 92, y + 10, x1 - 14, y + 42], fill=ORANGE)
    t = f"{n}種"
    tw = d.textlength(t, font=small)
    d.text((x1 - 53 - tw / 2, y + 14), t, font=small, fill="white")

# Tooltip mock (right).
tx, ty, tw2, th = 840, 100, 390, 300
d.rectangle([tx, ty, tx + tw2, ty + th], fill=(0x14, 0x0A, 0x22, 242))
d.rectangle([tx, ty, tx + tw2, ty + th], outline=(0x50, 0x00, 0xFF), width=3)
lines = [
    ("ヘカートⅡ", (255, 255, 255), small),
    ("カテゴリ: 対物ライフル（AMR）", (0x55, 0xFF, 0xFF), tiny),
    ("／ GGOシリーズ", (0x55, 0xFF, 0xFF), tiny),
    ("超遠距離・最大威力（ヘカートⅡ含む）", (0xAA, 0xAA, 0xAA), tiny),
    ("弾倉: 5 / 5（右クリック長押し=ADS /", (255, 255, 255), tiny),
    ("左クリック=射撃 / R=リロード /", (255, 255, 255), tiny),
    ("ホイール・Z=倍率切替 / Shift=息止め）", (255, 255, 255), tiny),
]
ly = ty + 18
for text, color, f in lines:
    d.text((tx + 18, ly), text, font=f, fill=color)
    ly += 34 if f is small else 28
d.text((tx, ty + th + 16), "ツールチップ先頭にカテゴリ表示", font=tiny,
       fill=(40, 40, 40))

notes = [
    "ステイシアの窓: GGOシリーズ / カテゴリ: ○○ / スコープ: 高倍率スコープ",
    "GGO作業台: カテゴリ名＋威力・弾倉を表示",
    "クリエイティブタブ／総督府の武器商人: カテゴリ順にまとめて並ぶ",
]
ny = ty + th + 56
for note in notes:
    d.rectangle([tx, ny, tx + tw2, ny + 58], fill=(255, 255, 255))
    # wrap by hand at 22 chars
    d.text((tx + 12, ny + 6), note[:22], font=tiny, fill=(40, 40, 40))
    if len(note) > 22:
        d.text((tx + 12, ny + 30), note[22:], font=tiny, fill=(40, 40, 40))
    ny += 70

img.save(ROOT / "preview_fix258_gun_categories.png")
print("saved preview_fix258_gun_categories.png")
