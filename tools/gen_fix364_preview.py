#!/usr/bin/env python3
"""fix364プレビュー: ギガスシダーの原木 新テクスチャ＋インベントリ発光。
配線assert付き・冪等。"""
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
OLD = Path("/tmp/gigas_old/gigas_cedar_log.png")

im_tex = Image.open(TEX / "gigas_cedar_log.png").convert("RGBA")
assert im_tex.size == (64, 64)
assert set(np.unique(np.array(im_tex)[:, :, 3])) <= {0, 255}
assert len(im_tex.getcolors(100000)) > 30
model = json.loads((ROOT / "src/main/resources/assets/saomod/models/item/"
                    "gigas_cedar_log.json").read_text())
assert model["textures"]["layer0"] == "saomod:item/gigas_cedar_log"
glow = (ROOT / "src/main/java/com/example/saomod/client/"
        "InventoryGlow.java").read_text()
assert "GIGAS_CEDAR_LOG" in glow and "0x54E8A8" in glow
assert "materialColor(stack) != 0" in glow
assert "int rgb = materialColor(stack);" in glow

W, H = 960, 560
im = Image.new("RGB", (W, H), (24, 30, 34))
d = ImageDraw.Draw(im)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
d.text((28, 20), "fix364 ギガスシダーの原木", fill=(240, 248, 240), font=font)
d.text((28, 62), "深い青緑の樹皮＋苔＋光る樹液の筋、切り口は年輪。"
                 "インベントリでは樹液色に脈打って発光",
       fill=(168, 190, 178), font=small)

# 左: 新テクスチャ拡大
d.rounded_rectangle([28, 110, 348, 500], 12, fill=(34, 44, 42),
                    outline=(84, 116, 100))
d.text((48, 126), "新テクスチャ 64x64", fill=(240, 248, 240), font=small)
big = im_tex.resize((256, 256), Image.NEAREST)
im.paste(big, (60, 170), big)
if OLD.exists():
    old = Image.open(OLD).convert("RGBA").resize((72, 72), Image.NEAREST)
    im.paste(old, (252, 400), old)
    d.text((48, 452), "旧（茶色4色）→", fill=(150, 168, 156), font=small)

# 右: インベントリスロット風モック（発光ハロー3段階）
d.rounded_rectangle([380, 110, 932, 500], 12, fill=(34, 44, 42),
                    outline=(84, 116, 100))
d.text((400, 126), "インベントリ発光（脈動）", fill=(240, 248, 240),
       font=small)
for i, pulse in enumerate([0.15, 0.55, 1.0]):
    cx, cy = 490 + i * 170, 300
    radius = 62 + 16 * pulse
    halo = Image.new("RGBA", (200, 200), (0, 0, 0, 0))
    hp = halo.load()
    for yy in range(200):
        for xx in range(200):
            dist = math.hypot(xx - 100, yy - 100) / radius
            if dist < 1.0:
                a = int((70 + 110 * pulse) * (1 - dist) ** 2)
                hp[xx, yy] = (0x54, 0xE8, 0xA8, a)
    d.rectangle([cx - 52, cy - 52, cx + 52, cy + 52],
                fill=(58, 58, 58), outline=(20, 20, 20), width=3)
    d.rectangle([cx - 48, cy - 48, cx + 48, cy + 48],
                outline=(140, 140, 140), width=2)
    icon = im_tex.resize((88, 88), Image.NEAREST)
    im.paste(icon, (cx - 44, cy - 44), icon)
    im.paste(halo, (cx - 100, cy - 100), halo)  # 実機も画面描画後に重ねる
    d.text((cx - 30, cy + 70), ["弱", "中", "強"][i],
           fill=(190, 214, 198), font=small)
d.text((400, 452), "コンテナ画面・カーソル保持・ホットバー共通（fix248/363方式）",
       fill=(150, 168, 156), font=small)

out = ROOT / "preview_fix364_gigas_cedar_log.png"
im.save(out, optimize=True)
print("preview ok", out.name)
