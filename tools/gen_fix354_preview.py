#!/usr/bin/env python3
"""fix354プレビュー: アイアン・サイズ新旧＋参考画像。配線assert付き・冪等。"""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item/iron_scythe.png"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item/iron_scythe.json"
REF = Path.home() / "workspace/user/media_library/image/image-d68b932c.png"
OLD = Path("/tmp/iron_scythe_old.png")

tex = Image.open(TEX).convert("RGBA")
assert tex.size == (64, 64)
assert set(np.unique(np.array(tex)[:, :, 3])) <= {0, 255}
model = json.loads(MODEL.read_text())
assert model["textures"]["layer0"] == "saomod:item/iron_scythe"
assert model["parent"] == "minecraft:item/handheld"

W, H = 960, 420
im = Image.new("RGB", (W, H), (26, 30, 40))
d = ImageDraw.Draw(im)
try:
    font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 22)
    small = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 17)
except OSError:
    font = small = ImageFont.load_default()

d.text((24, 16), "fix354  Iron Scythe - long iron shaft + hanging blade", fill=(240, 244, 248), font=font)
d.text((24, 48), "reference: long dark-iron shaft, ring grooves, big curved dark blade, serrated inner edge",
       fill=(170, 182, 196), font=small)


def panel(x, label, img, scale_to):
    d.rounded_rectangle([x, 92, x + 288, 392], 10, fill=(40, 46, 58), outline=(90, 102, 120))
    d.text((x + 14, 104), label, fill=(240, 244, 248), font=small)
    img = img.copy()
    if img.width <= 64:
        img = img.resize(scale_to, Image.NEAREST)
    else:
        img.thumbnail(scale_to, Image.LANCZOS)
    im.paste(img, (x + (288 - img.width) // 2, 140 + (240 - img.height) // 2),
             img if img.mode == "RGBA" else None)


if REF.exists():
    panel(24, "reference", Image.open(REF).convert("RGBA"), (272, 240))
if OLD.exists():
    panel(336, "before (fix344)", Image.open(OLD).convert("RGBA"), (240, 240))
panel(648, "after (fix354) 64x64", tex, (240, 240))

out = ROOT / "preview_fix354_iron_scythe.png"
im.save(out, optimize=True)
print(out)
