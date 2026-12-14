#!/usr/bin/env python3
"""fix369プレビュー: 大鏡インゴットを透明のようなインゴットに。
配線assert付き・冪等。"""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
OLD = Path("/tmp/mirror_ingot_old/large_mirror_ingot.png")

im_tex = Image.open(TEX / "large_mirror_ingot.png").convert("RGBA")
assert im_tex.size == (64, 64)
arr = np.array(im_tex)
alpha = arr[:, :, 3]
# 本体は半透明（0<alpha<255が大半）、輪郭は不透明
semi = int(((alpha > 0) & (alpha < 255)).sum())
opaque = int((alpha == 255).sum())
assert semi > 1000 and 0 < opaque < semi, (semi, opaque)
# 淡シアン寄り（青が赤より強い）
body = arr[alpha > 0][:, :3].astype(float).mean(axis=0)
assert body[2] > body[0] and body.mean() > 150, body
model = json.loads((ROOT / "src/main/resources/assets/saomod/models/item/"
                    "large_mirror_ingot.json").read_text())
assert model["textures"]["layer0"] == "saomod:item/large_mirror_ingot"

W, H = 960, 560
im = Image.new("RGB", (W, H), (26, 32, 36))
d = ImageDraw.Draw(im)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
d.text((28, 20), "fix369 大鏡インゴット", fill=(240, 248, 250), font=font)
d.text((28, 62), "透明のようなインゴット（半透明の淡シアン＋銀の縁取り＋"
                 "映り込み帯＋きらめき）",
       fill=(170, 192, 200), font=small)

d.rounded_rectangle([28, 110, 428, 510], 12, fill=(36, 46, 52),
                    outline=(96, 124, 138))
d.text((48, 126), "新テクスチャ 64x64（市松＝透け具合）",
       fill=(240, 248, 250), font=small)
# 市松模様の上に大きく表示して半透明が分かるように
for yy in range(160, 480, 20):
    for xx in range(68, 388, 20):
        if ((xx + yy) // 20) % 2 == 0:
            d.rectangle([xx, yy, xx + 19, yy + 19], fill=(70, 84, 92))
big = im_tex.resize((320, 320), Image.NEAREST)
im.paste(big, (68, 160), big)
if OLD.exists():
    old = Image.open(OLD).convert("RGBA").resize((72, 72), Image.NEAREST)
    im.paste(old, (332, 412), old)
    d.text((48, 472), "旧（白銀シアン不透明）→", fill=(152, 172, 180),
           font=small)

d.rounded_rectangle([460, 110, 932, 510], 12, fill=(36, 46, 52),
                    outline=(96, 124, 138))
d.text((480, 126), "インベントリ／手持ちの見え方（実寸相当）",
       fill=(240, 248, 250), font=small)
for i, (size, label) in enumerate([(64, "64px"), (96, "96px"), (128, "128px")]):
    cx = 560 + i * 150
    cy = 310
    d.rectangle([cx - size // 2 - 6, cy - size // 2 - 6,
                 cx + size // 2 + 6, cy + size // 2 + 6],
                fill=(58, 58, 58), outline=(20, 20, 20), width=3)
    icon = im_tex.resize((size, size), Image.NEAREST)
    im.paste(icon, (cx - size // 2, cy - size // 2), icon)
    d.text((cx - 24, cy + 82), label, fill=(190, 210, 218), font=small)
d.text((480, 472), "性能・レシピ変更なし。テクスチャ1枚はZIPアップロード",
       fill=(152, 172, 180), font=small)

out = ROOT / "preview_fix369_large_mirror_ingot.png"
im.save(out, optimize=True)
print("preview ok", out.name)
