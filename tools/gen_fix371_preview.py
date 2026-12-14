#!/usr/bin/env python3
"""fix371プレビュー: SAコアをかっこよく。配線assert付き・冪等。"""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
OLD = Path("/tmp/sa_core_old/sa_core.png")

im_tex = Image.open(TEX / "sa_core.png").convert("RGBA")
assert im_tex.size == (64, 64)
arr = np.array(im_tex)
alpha = arr[:, :, 3]
# 硬いアルファ、色数たっぷり（旧は6色）
assert set(np.unique(alpha)) <= {0, 255}
colors = len({tuple(px) for px in arr.reshape(-1, 4) if px[3] > 0})
assert colors > 200, colors
# 青系が主体で、金の差し色がある
body = arr[alpha > 0][:, :3].astype(int)
assert (body[:, 2] > body[:, 0] + 40).mean() > 0.45
gold = ((body[:, 0] > 180) & (body[:, 1] > 120)
        & (body[:, 2] < 140)).sum()
assert gold > 25, gold
model = json.loads((ROOT / "src/main/resources/assets/saomod/models/item/"
                    "sa_core.json").read_text())
assert model["textures"]["layer0"] == "saomod:item/sa_core"
glow = (ROOT / "src/main/java/com/example/saomod/client/"
        "InventoryGlow.java").read_text()
assert "ModItems.SA_CORE" in glow and "0x35C8FF" in glow

W, H = 960, 560
im = Image.new("RGB", (W, H), (24, 30, 40))
d = ImageDraw.Draw(im)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
d.text((28, 20), "fix371 SAコア", fill=(238, 248, 255), font=font)
d.text((28, 62), "黒金属リング＋シアン結晶コア＋金の爪＋浮遊シャード、"
                 "インベントリでシアン発光",
       fill=(168, 196, 214), font=small)

d.rounded_rectangle([28, 110, 428, 510], 12, fill=(34, 44, 58),
                    outline=(84, 120, 150))
d.text((48, 126), "新テクスチャ 64x64", fill=(238, 248, 255), font=small)
big = im_tex.resize((320, 320), Image.NEAREST)
im.paste(big, (68, 160), big)
if OLD.exists():
    old = Image.open(OLD).convert("RGBA").resize((72, 72), Image.NEAREST)
    im.paste(old, (332, 412), old)
    d.text((48, 472), "旧（青い同心円6色）→", fill=(150, 176, 194),
           font=small)

d.rounded_rectangle([460, 110, 932, 510], 12, fill=(34, 44, 58),
                    outline=(84, 120, 150))
d.text((480, 126), "インベントリ／手持ちの見え方（発光ハロー付き）",
       fill=(238, 248, 255), font=small)
for i, (size, label) in enumerate([(64, "64px"), (96, "96px"),
                                   (128, "128px")]):
    cx = 560 + i * 150
    cy = 310
    # 脈打つハローの模式（シアンの放射グラデーション）
    for r in range(size // 2 + 26, 0, -4):
        a = int(70 * (1 - r / (size / 2 + 26)) ** 2)
        d.ellipse([cx - r, cy - r, cx + r, cy + r],
                  fill=(53 * a // 70 + 34, 200 * a // 70 + 44,
                        255 * a // 70 + 58))
    d.rectangle([cx - size // 2 - 6, cy - size // 2 - 6,
                 cx + size // 2 + 6, cy + size // 2 + 6],
                outline=(20, 20, 20), width=3)
    icon = im_tex.resize((size, size), Image.NEAREST)
    im.paste(icon, (cx - size // 2, cy - size // 2), icon)
    d.text((cx - 24, cy + 82), label, fill=(190, 212, 226), font=small)
d.text((480, 472), "性能・レシピ変更なし。テクスチャはZIPで",
       fill=(150, 176, 194), font=small)

out = ROOT / "preview_fix371_sa_core.png"
im.save(out, optimize=True)
print("preview ok", out.name, "colors", colors)
