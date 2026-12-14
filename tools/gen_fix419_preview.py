#!/usr/bin/env python3
"""fix419プレビュー生成＋配線assert。冪等。
An Incarnate of the Radius 透過の荒さ修正:
4xスーパーサンプリング＋距離ベースalpha＋白フリンジ除去。"""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy import ndimage

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources/assets/saomod"

gen = (ROOT / "tools/gen_fix419_radius_alpha.py").read_text()
assert "mn >= 235" in gen          # 発光ハローを背景扱い
assert "distance_transform_edt" in gen
assert "downsample_premul" in gen
assert "despeckle" in gen

held = Image.open(RES / "textures/item/an_incarnate_of_the_radius_held.png")
icon = Image.open(RES / "textures/item/an_incarnate_of_the_radius.png")
assert held.size == (1024, 1024) and icon.size == (64, 64)
a = np.array(held)[:, :, 3]
mid = int(((a > 0) & (a < 255)).sum())
assert 0 < mid < 8000, mid          # fix414は12738（荒い半透明縁）
lab, n = ndimage.label(a > 20)
sizes = ndimage.sum(a > 20, lab, range(1, n + 1))
assert (sizes > 20).sum() == 1, sizes  # 孤立した点なし
model = json.loads(
    (RES / "models/item/an_incarnate_of_the_radius_held.json").read_text())
for e in model["elements"]:
    assert all(0 <= e["from"][i] < e["to"][i] <= 16 for i in range(3)), e
assert model["elements"][0]["faces"]["south"]["uv"] == [0, 0, 16, 16]
assert model["elements"][1]["faces"]["north"]["uv"] == [16, 0, 0, 16]

W, H = 1280, 700
sheet = Image.new("RGB", (W, H), (28, 30, 40))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
except OSError:
    font = small = ImageFont.load_default()
d.text((36, 24), "fix419 Radius 透過修正", font=font, fill=(255, 220, 130))
d.text((36, 66), "白いギザギザ縁→滑らかな輪郭（4x切り直し）",
       font=small, fill=(200, 208, 225))

S = 380
for col, bgc in enumerate([(20, 24, 60), (235, 235, 235), None]):
    x = 36 + col * (S + 20)
    if bgc is None:
        bg = Image.new("RGB", (S, S), (255, 255, 255))
        bd = ImageDraw.Draw(bg)
        for yy in range(0, S, 19):
            for xx in range(0, S, 19):
                if (xx // 19 + yy // 19) % 2:
                    bd.rectangle([xx, yy, xx + 18, yy + 18],
                                 fill=(185, 185, 185))
    else:
        bg = Image.new("RGB", (S, S), bgc)
    t = held.resize((S, S), Image.LANCZOS)
    bg.paste(t, (0, 0), t)
    sheet.paste(bg, (x, 110))
    d.text((x, 110 + S + 8),
           ["暗背景", "明背景", "チェッカー"][col],
           font=small, fill=(200, 208, 225))

# 刀身の縁ズーム（等倍切り抜き）
crop = held.crop((560, 220, 860, 520))
bg = Image.new("RGB", (300, 160), (20, 24, 60))
bg.paste(crop.resize((300, 300), Image.NEAREST), (0, -70),
         crop.resize((300, 300), Image.NEAREST))
sheet.paste(bg, (36, 545))
d.text((350, 560), "・発光ハローを背景として除去", font=small,
       fill=(235, 238, 245))
d.text((350, 592), "・距離ベースalphaで輪郭を滑らかに", font=small,
       fill=(235, 238, 245))
d.text((350, 624), f"・半透明縁 {mid}px（旧12738px）・孤立点なし",
       font=small, fill=(235, 238, 245))
d.text((36, 525), "刀身の縁（等倍）", font=small, fill=(200, 208, 225))

sheet.save(ROOT / "preview_fix419_radius_alpha.png")
print("preview saved, mid", mid)
