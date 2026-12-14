#!/usr/bin/env python3
"""fix366プレビュー: 大鏡 新テクスチャ（銀の楕円装飾枠＋鏡面）。
配線assert付き・冪等。"""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
OLD = Path("/tmp/mirror_old/large_mirror.png")

im_tex = Image.open(TEX / "large_mirror.png").convert("RGBA")
assert im_tex.size == (64, 64)
arr = np.array(im_tex)
assert set(np.unique(arr[:, :, 3])) <= {0, 255}
assert len(im_tex.getcolors(100000)) > 100
# 真ん中は鏡面（淡シアンで明るい）、枠は銀（無彩色寄り）
center = arr[30:34, 30:34, :3].reshape(-1, 3).mean(axis=0)
assert center[2] > center[0] + 8 and center.mean() > 150, center
frame = arr[32, 15, :3].astype(int)
assert abs(frame[0] - frame[2]) < 40, frame
model = json.loads((ROOT / "src/main/resources/assets/saomod/models/item/"
                    "large_mirror.json").read_text())
assert model["textures"]["layer0"] == "saomod:item/large_mirror"

W, H = 960, 560
im = Image.new("RGB", (W, H), (26, 32, 36))
d = ImageDraw.Draw(im)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
d.text((28, 20), "fix366 大鏡", fill=(240, 248, 250), font=font)
d.text((28, 62), "銀の楕円装飾枠（放射刻み・ビーズ・太陽紋・菱形飾り）、"
                 "真ん中は鏡面（映り込み帯＋きらめき）",
       fill=(170, 192, 200), font=small)

d.rounded_rectangle([28, 110, 428, 510], 12, fill=(36, 46, 52),
                    outline=(96, 124, 138))
d.text((48, 126), "新テクスチャ 64x64", fill=(240, 248, 250), font=small)
big = im_tex.resize((320, 320), Image.NEAREST)
im.paste(big, (68, 160), big)
if OLD.exists():
    old = Image.open(OLD).convert("RGBA").resize((72, 72), Image.NEAREST)
    im.paste(old, (332, 412), old)
    d.text((48, 472), "旧（金枠の手鏡）→", fill=(152, 172, 180), font=small)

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

out = ROOT / "preview_fix366_large_mirror.png"
im.save(out, optimize=True)
print("preview ok", out.name)
