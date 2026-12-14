#!/usr/bin/env python3
"""fix365プレビュー: 口径ごとの形状保持＋fix362質感。配線assert付き・冪等。"""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
OLD = Path("/tmp/ammo_fix362")
NAMES = ["ammo_9mm", "ammo_45acp", "ammo_57", "ammo_46", "ammo_556",
         "ammo_545", "ammo_762x39", "ammo_762_nato", "ammo_338",
         "ammo_50bmg", "ammo_12gauge", "ammo_40mm", "ammo_rare"]
JA = {"ammo_9mm": "9mm", "ammo_45acp": ".45 ACP", "ammo_57": "5.7mm",
      "ammo_46": "4.6mm", "ammo_556": "5.56mm", "ammo_545": "5.45mm",
      "ammo_762x39": "7.62x39", "ammo_762_nato": "7.62 NATO",
      "ammo_338": ".338", "ammo_50bmg": ".50 BMG",
      "ammo_12gauge": "12 gauge", "ammo_40mm": "40mm grenade",
      "ammo_rare": "rare caliber"}

for n in NAMES:
    im = Image.open(TEX / f"{n}.png").convert("RGBA")
    assert im.size == (64, 64), n
    assert set(np.unique(np.array(im)[:, :, 3])) <= {0, 255}, n
    colors = len(im.getcolors(100000))
    assert colors > 40, (n, colors)          # 旧4〜5色から描き込み増
    model = json.loads((ROOT / f"src/main/resources/assets/saomod/models/item/{n}.json").read_text())
    assert model["textures"]["layer0"] == f"saomod:item/{n}", n

def bbox_diag(n):
    a = np.array(Image.open(TEX / f"{n}.png").convert("RGBA"))[:, :, 3] > 0
    ys, xs = np.where(a)
    # 斜め軸方向=全長、直交方向=太さ
    along = xs * 0.743 - ys * 0.669
    perp = xs * 0.669 + ys * 0.743
    return (along.max()-along.min()), (perp.max()-perp.min())
assert bbox_diag("ammo_50bmg")[0] > bbox_diag("ammo_762_nato")[0] > bbox_diag("ammo_9mm")[0]
assert bbox_diag("ammo_40mm")[1] > bbox_diag("ammo_12gauge")[1] > bbox_diag("ammo_556")[1]
assert bbox_diag("ammo_57")[1] < bbox_diag("ammo_45acp")[1]
assert bbox_diag("ammo_9mm")[0] < bbox_diag("ammo_556")[0]
W, H = 1240, 640
im = Image.new("RGB", (W, H), (26, 30, 40))
d = ImageDraw.Draw(im)
try:
    font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 24)
    small = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 16)
except OSError:
    font = small = ImageFont.load_default()
d.text((24, 16), "fix365  GGO ammo x13 - caliber shape kept, fix362 cute-realistic look",
       fill=(240, 244, 248), font=font)
d.text((24, 50), "9mm short / .45 fat / 5.7 slim / 7.62x39 tapered / 7.62 NATO long / .50 biggest / 12ga thick / 40mm fattest",
       fill=(170, 182, 196), font=small)

cols, cell_w, cell_h = 7, 168, 252
for i, n in enumerate(NAMES):
    x = 24 + (i % cols) * cell_w
    y = 92 + (i // cols) * cell_h
    d.rounded_rectangle([x, y, x + cell_w - 12, y + cell_h - 16], 10,
                        fill=(40, 46, 58), outline=(90, 102, 120))
    d.text((x + 10, y + 8), JA[n], fill=(240, 244, 248), font=small)
    new = Image.open(TEX / f"{n}.png").convert("RGBA").resize((128, 128), Image.NEAREST)
    im.paste(new, (x + 14, y + 34), new)
    if (OLD / f"{n}.png").exists():
        old = Image.open(OLD / f"{n}.png").convert("RGBA").resize((56, 56), Image.NEAREST)
        im.paste(old, (x + cell_w - 76, y + cell_h - 82), old)
        d.text((x + 10, y + cell_h - 62), "fix362 ->", fill=(150, 160, 175), font=small)

out = ROOT / "preview_fix365_ammo.png"
im.save(out, optimize=True)
print(out)
