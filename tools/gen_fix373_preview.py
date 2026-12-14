#!/usr/bin/env python3
"""fix373プレビュー: 雷槌ミョルニル。配線assert付き・冪等。"""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"

im_tex = Image.open(TEX / "mjolnir.png").convert("RGBA")
assert im_tex.size == (64, 64)
arr = np.array(im_tex)
alpha = arr[:, :, 3]
assert set(np.unique(alpha)) <= {0, 255}
colors = len({tuple(px) for px in arr.reshape(-1, 4) if px[3] > 0})
assert colors > 60, colors
body = arr[alpha > 0][:, :3].astype(int)
# 金が主体、青グリップの差し色
gold = ((body[:, 0] > 170) & (body[:, 1] > 110)
        & (body[:, 2] < 150)).sum()
assert gold > 300, gold
blue = ((body[:, 2] > body[:, 0] + 40)).sum()
assert blue > 40, blue

model = json.loads((ROOT / "src/main/resources/assets/saomod/models/item/"
                    "mjolnir.json").read_text())
assert model["textures"]["layer0"] == "saomod:item/mjolnir"
recipe = json.loads((ROOT / "src/main/resources/data/saomod/recipes/"
                     "mjolnir.json").read_text())
assert recipe["result"]["item"] == "saomod:mjolnir"
ja = json.loads((ROOT / "src/main/resources/assets/saomod/lang/"
                 "ja_jp.json").read_text())
assert ja["item.saomod.mjolnir"] == "雷槌ミョルニル"
items = (ROOT / "src/main/java/com/example/saomod/"
         "ModSaopItems.java").read_text()
assert 'hammer("mjolnir", 14, true)' in items
hammer = (ROOT / "src/main/java/com/example/saomod/item/"
          "HammerItem.java").read_text()
assert "strikeLightning" in hammer and "0.30F" in hammer
skills = (ROOT / "src/main/java/com/example/saomod/ability/"
          "SaopSkills.java").read_text()
assert "雷槌撃" in skills and "32.0F" in skills
glow = (ROOT / "src/main/java/com/example/saomod/client/"
        "InventoryGlow.java").read_text()
assert "ModSaopItems.MJOLNIR" in glow and "0xFFC93E" in glow

W, H = 960, 560
im = Image.new("RGB", (W, H), (28, 24, 20))
d = ImageDraw.Draw(im)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
d.text((28, 20), "fix373 雷槌ミョルニル", fill=(255, 240, 200), font=font)
d.text((28, 62), "金の大槌頭＋雷紋章＋青グリップ。攻撃力14、殴ると30%で落雷、"
                 "鍛冶撃は雷槌撃に",
       fill=(216, 192, 150), font=small)

d.rounded_rectangle([28, 110, 428, 510], 12, fill=(44, 38, 30),
                    outline=(150, 116, 60))
d.text((48, 126), "テクスチャ 64x64", fill=(255, 240, 200), font=small)
big = im_tex.resize((320, 320), Image.NEAREST)
im.paste(big, (68, 160), big)
d.text((48, 472), "金ブロック2＋SAコア＋棒で作成（仮）",
       fill=(190, 168, 130), font=small)

d.rounded_rectangle([460, 110, 932, 510], 12, fill=(44, 38, 30),
                    outline=(150, 116, 60))
d.text((480, 126), "インベントリ／手持ち（金の発光ハロー）",
       fill=(255, 240, 200), font=small)
for i, (size, label) in enumerate([(64, "64px"), (96, "96px"),
                                   (128, "128px")]):
    cx = 560 + i * 150
    cy = 300
    for r in range(size // 2 + 26, 0, -4):
        a = int(70 * (1 - r / (size / 2 + 26)) ** 2)
        d.ellipse([cx - r, cy - r, cx + r, cy + r],
                  fill=(255 * a // 70 + 44, 201 * a // 70 + 38,
                        62 * a // 70 + 30))
    d.rectangle([cx - size // 2 - 6, cy - size // 2 - 6,
                 cx + size // 2 + 6, cy + size // 2 + 6],
                outline=(20, 20, 20), width=3)
    icon = im_tex.resize((size, size), Image.NEAREST)
    im.paste(icon, (cx - size // 2, cy - size // 2), icon)
    d.text((cx - 24, cy + 82), label, fill=(216, 192, 150), font=small)
d.text((480, 420), "・鍛冶道具としても使える（金床で3回叩く）",
       fill=(216, 192, 150), font=small)
d.text((480, 448), "・右2秒長押し「雷槌撃」威力32＋全員に落雷",
       fill=(216, 192, 150), font=small)
d.text((480, 476), "テクスチャ1枚はZIPで", fill=(190, 168, 130),
       font=small)

out = ROOT / "preview_fix373_mjolnir.png"
im.save(out)
print("wrote", out)
