#!/usr/bin/env python3
"""fix363プレビュー: インゴット4種 色違い＋インベントリ発光。配線assert付き・冪等。"""
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
OLD = Path("/tmp/ingot_old")
NAMES = ["gigas_cedar_ingot", "large_mirror_ingot",
         "black_iron_ingot", "crystallite_ingot"]
JA = {"gigas_cedar_ingot": "Gigas Cedar", "large_mirror_ingot": "Large Mirror",
      "black_iron_ingot": "Black Iron", "crystallite_ingot": "Crystallite"}
GLOW = {"gigas_cedar_ingot": (0x8F, 0xE0, 0x5A),
        "large_mirror_ingot": (0xBF, 0xE8, 0xF5),
        "black_iron_ingot": (0x8E, 0x6A, 0xD8),
        "crystallite_ingot": (0x3E, 0xD2, 0xF5)}

# 配線assert: テクスチャ64x64・硬いアルファ・8階調・全種同じシルエット
masks = []
for n in NAMES:
    im = Image.open(TEX / f"{n}.png").convert("RGBA")
    assert im.size == (64, 64), n
    assert set(np.unique(np.array(im)[:, :, 3])) <= {0, 255}, n
    colors = [c for c in im.getcolors(100000) if c[1][3] > 0]
    assert len(colors) == 8, (n, len(colors))
    masks.append(np.array(im)[:, :, 3] > 0)
    model = json.loads((ROOT / f"src/main/resources/assets/saomod/models/item/{n}.json").read_text())
    assert model["textures"]["layer0"] == f"saomod:item/{n}", n
assert all((m == masks[0]).all() for m in masks), "silhouette differs"

glow_java = (ROOT / "src/main/java/com/example/saomod/client/InventoryGlow.java").read_text()
for token in ["GIGAS_CEDAR_INGOT", "LARGE_MIRROR_INGOT", "BLACK_IRON_INGOT",
              "CRYSTALLITE_INGOT", "ingotColor"]:
    assert token in glow_java, token

W, H = 1180, 560
im = Image.new("RGB", (W, H), (26, 30, 40))
d = ImageDraw.Draw(im)
try:
    font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 24)
    small = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 16)
except OSError:
    font = small = ImageFont.load_default()
d.text((24, 16), "fix363  material ingots x4 - reference shape, colour variants + inventory glow",
       fill=(240, 244, 248), font=font)
d.text((24, 50), "same silhouette/shading as the reference, palette per material; "
                 "pulsing halo in inventory / hotbar (fix248 system)",
       fill=(170, 182, 196), font=small)

for i, n in enumerate(NAMES):
    x = 24 + i * 288
    y = 92
    d.rounded_rectangle([x, y, x + 264, y + 420], 10,
                        fill=(40, 46, 58), outline=(90, 102, 120))
    d.text((x + 14, y + 10), JA[n], fill=(240, 244, 248), font=small)
    tex = Image.open(TEX / f"{n}.png").convert("RGBA")
    big = tex.resize((192, 192), Image.NEAREST)
    im.paste(big, (x + 36, y + 40), big)
    # インベントリスロット風モック: 暗いスロット＋発光ハロー＋16pxアイコン拡大
    sx, sy, slot = x + 72, y + 262, 120
    d.rectangle([sx, sy, sx + slot, sy + slot], fill=(24, 26, 32),
                outline=(110, 118, 132), width=3)
    halo = Image.new("RGBA", (slot, slot), (0, 0, 0, 0))
    hp = halo.load()
    r0 = slot * 0.46
    for yy in range(slot):
        for xx in range(slot):
            dist = math.hypot(xx - slot / 2, yy - slot / 2) / r0
            if dist < 1.0:
                a = int(190 * (1 - dist) ** 2)
                hp[xx, yy] = GLOW[n] + (a,)
    im.paste(Image.alpha_composite(
        Image.new("RGBA", (slot, slot), (24, 26, 32, 255)), halo).convert("RGB"),
        (sx, sy))
    icon = tex.resize((96, 96), Image.NEAREST)
    im.paste(icon, (sx + 12, sy + 12), icon)
    if (OLD / f"{n}.png").exists():
        old = Image.open(OLD / f"{n}.png").convert("RGBA").resize((56, 56), Image.NEAREST)
        im.paste(old, (x + 196, y + 348), old)
        d.text((x + 14, y + 368), "before ->", fill=(150, 160, 175), font=small)

out = ROOT / "preview_fix363_ingots.png"
im.save(out, optimize=True)
print(out)
