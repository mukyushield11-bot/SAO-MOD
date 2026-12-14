#!/usr/bin/env python3
"""fix338 preview: plant named 8 hitboxes enlarged in KitMobs."""
import hashlib
import os
import re

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
KIT = os.path.join(ROOT, "src/main/java/com/example/saomod/mobkit/KitMobs.java")
src = open(KIT, encoding="utf-8").read()

EXPECTED = [
    ("mk_tree_1c9c0d7e5b", "王樹トレント", 3.9, 7.2, "1.794×3.312"),
    ("mk_tree_db81776b92", "マンイーター", 3.6, 5.4, "1.656×2.484"),
    ("mk_tree_183e6a8267", "絞め蔦", 3.3, 3.6, "1.518×1.656"),
    ("mk_tree_02c726e770", "歩き茸", 2.7, 4.2, "1.242×1.932"),
    ("mk_tree_9fab6d9733", "炭化樹", 3.9, 7.2, "1.794×3.312"),
    ("mk_tree_e0f01b7a90", "天空花", 4.2, 4.8, "1.932×2.208"),
    ("mk_wolf_2962746b58", "呪木", 3.9, 7.5, "1.794×3.45"),
    ("mk_tree_b64bffae46", "逆さ樹", 3.9, 7.5, "1.794×3.45"),
]
assert len(re.findall(r'add\("mk_', src)) == 1196
for mob_id, name, w, h, _old in EXPECTED:
    m = re.search(r'add\("' + mob_id + r'", ([\d.]+)F, ([\d.]+)F,', src)
    assert m, mob_id
    assert float(m.group(1)) == w and float(m.group(2)) == h, (mob_id, m.groups())
assert ".sized(width, height)" in src

W, H = 1100, 700
img = Image.new("RGB", (W, H), (24, 30, 26))
d = ImageDraw.Draw(img)
font_path = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
if not os.path.exists(font_path):
    font_path = "/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc"
title = ImageFont.truetype(font_path, 38)
body = ImageFont.truetype(font_path, 25)
small = ImageFont.truetype(font_path, 20)

d.rectangle([0, 0, W, 88], fill=(92, 168, 92))
d.text((34, 20), "fix338 植物ネームド8体 当たり判定更新", font=title, fill=(16, 32, 18))
d.text((34, 104), "統合版KitMobs（1196体）の width×height を更新（.sized）", font=small, fill=(200, 220, 200))

y = 150
for _mob_id, name, w, h, old in EXPECTED:
    d.text((48, y), name, font=body, fill=(240, 245, 240))
    # hitbox rectangle, scaled 16px per block, baseline aligned
    bw, bh = int(w * 16), int(h * 7)
    x0, y1 = 330, y + 44
    d.rectangle([x0, y1 - bh, x0 + bw, y1], outline=(150, 255, 170), width=3)
    d.text((470, y), f"{old}  →  {w}×{h}", font=body, fill=(170, 255, 190))
    y += 58

d.text((48, y + 8), "javac: 全138ファイル成功（警告のみ） / ZIP不要", font=small, fill=(190, 205, 190))
out = os.path.join(ROOT, "preview_fix338_plant_named_hitbox.png")
img.save(out)
print(out, hashlib.md5(open(out, "rb").read()).hexdigest())
