#!/usr/bin/env python3
"""fix423プレビュー生成＋配線assert。冪等。
Radius透過さらに滑らかに: held2048化＋距離場平滑化＋縁色寄せ。"""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy import ndimage

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources/assets/saomod"

gen = (ROOT / "tools/gen_fix423_radius_alpha.py").read_text()
assert "CANVAS = 2048" in gen
assert "gaussian_filter" in gen          # 距離場自体を平滑化
assert "inner = arr[idx[0], idx[1]]" in gen  # 縁色を内側色へ寄せる

held = Image.open(RES / "textures/item/an_incarnate_of_the_radius_held.png")
icon = Image.open(RES / "textures/item/an_incarnate_of_the_radius.png")
assert held.size == (2048, 2048) and icon.size == (128, 128)
a = np.array(held)[:, :, 3]
mid = int(((a > 0) & (a < 255)).sum())
lab, n = ndimage.label(a > 20)
sizes = ndimage.sum(a > 20, lab, range(1, n + 1))
assert (sizes > 20).sum() == 1, sizes    # 孤立した点なし
model = json.loads(
    (RES / "models/item/an_incarnate_of_the_radius_held.json").read_text())
for e in model["elements"]:
    assert all(0 <= e["from"][i] < e["to"][i] <= 16 for i in range(3)), e
assert model["elements"][0]["faces"]["south"]["uv"] == [0, 0, 16, 16]
assert model["elements"][1]["faces"]["north"]["uv"] == [16, 0, 0, 16]

W, H = 1280, 760
sheet = Image.new("RGB", (W, H), (28, 30, 40))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
except OSError:
    font = small = ImageFont.load_default()
d.text((36, 24), "fix423 Radius 透過さらに滑らかに",
       font=font, fill=(255, 220, 130))
d.text((36, 66), "held 1024→2048・輪郭の距離場を平滑化・縁色を内側へ",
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
    d.text((x, 110 + S + 8), ["暗背景", "明背景", "チェッカー"][col],
           font=small, fill=(200, 208, 225))

# 刀身の縁ズーム（2048等倍切り抜き）
crop = held.crop((1280, 520, 1680, 720))
bg = Image.new("RGB", (400, 200), (20, 24, 60))
bg.paste(crop, (0, 0), crop)
sheet.paste(bg, (36, 545))
d.text((36, 520), "刀身の縁（2048等倍）", font=small, fill=(200, 208, 225))
for i, line in enumerate([
        "・held 2048（神器解像度）／アイコン128",
        "・距離場をガウス平滑化→輪郭の段差なし",
        f"・半透明縁 {mid}px・孤立点なし・白フリンジ除去"]):
    d.text((470, 560 + i * 34), line, font=small, fill=(235, 238, 245))

sheet.save(ROOT / "preview_fix423_radius_alpha.png")
print("preview saved, mid", mid)
