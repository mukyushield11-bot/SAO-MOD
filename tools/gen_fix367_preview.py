#!/usr/bin/env python3
"""fix367プレビュー: 転移（青）／回復（桃）／解毒（緑）結晶。
配線assert付き・冪等。"""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
ITEMS = [("transfer_crystal", "転移結晶", "現在層の転移門へ転移"),
         ("healing_crystal", "回復結晶", "HP全回復"),
         ("antidote_crystal", "解毒結晶", "毒・衰弱を解除")]

texes = {}
for name, _, _ in ITEMS + [("transfer_crystal_100", "", "")]:
    im = Image.open(TEX / f"{name}.png").convert("RGBA")
    assert im.size == (64, 64), name
    arr = np.array(im)
    assert set(np.unique(arr[:, :, 3])) <= {0, 255}, name
    assert len(im.getcolors(100000)) > 200, name
    texes[name] = im
# 色違い: 中央部の平均色が青／桃／緑に寄っている
def mean_rgb(im):
    a = np.array(im)
    m = a[:, :, 3] > 0
    return a[:, :, :3][m].mean(axis=0)
b, pk, g = (mean_rgb(texes[n]) for n, _, _ in ITEMS)
assert b[2] > b[0] + 30, b
assert pk[0] > pk[2] + 30, pk
assert g[1] > g[0] + 20, g

for name, _, _ in ITEMS:
    model = json.loads((ROOT / "src/main/resources/assets/saomod/"
                        f"models/item/{name}.json").read_text())
    assert model["textures"]["layer0"] == f"saomod:item/{name}"

java = (ROOT / "src/main/java/com/example/saomod/item/"
        "CrystalItem.java").read_text()
for token in ("case TRANSFER", "case HEALING", "case ANTIDOTE",
              "returnToGate", "MobEffects.POISON",
              "MobEffects.WITHER", "getMaxHealth"):
    assert token in java, token
mod_items = (ROOT / "src/main/java/com/example/saomod/"
             "ModItems.java").read_text()
for name, _, _ in ITEMS:
    assert f'"{name}"' in mod_items, name
tabs = (ROOT / "src/main/java/com/example/saomod/"
        "ModCreativeTabs.java").read_text()
for field in ("TRANSFER_CRYSTAL", "HEALING_CRYSTAL",
              "ANTIDOTE_CRYSTAL"):
    assert field in tabs, field
glow = (ROOT / "src/main/java/com/example/saomod/client/"
        "InventoryGlow.java").read_text()
for field in ("TRANSFER_CRYSTAL", "HEALING_CRYSTAL",
              "ANTIDOTE_CRYSTAL"):
    assert field in glow, field
ja = json.loads((ROOT / "src/main/resources/assets/saomod/lang/"
                 "ja_jp.json").read_text())
for name, label, _ in ITEMS:
    assert ja[f"item.saomod.{name}"] == label
    assert f"tooltip.saomod.{name}" in ja

W, H = 1080, 600
im = Image.new("RGB", (W, H), (24, 30, 38))
d = ImageDraw.Draw(im)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 32)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
d.text((30, 22), "fix367 転移／回復／解毒結晶",
       fill=(240, 248, 255), font=font)
d.text((30, 68), "角柱の結晶＋銀の装飾、色違い3種。右クリックで1個消費",
       fill=(168, 188, 204), font=small)

for i, (name, label, desc) in enumerate(ITEMS):
    x = 30 + i * 350
    d.rounded_rectangle([x, 120, x + 330, 520], 14,
                        fill=(34, 44, 54), outline=(92, 116, 134))
    big = texes[name].resize((256, 256), Image.NEAREST)
    im.paste(big, (x + 37, 140), big)
    d.text((x + 24, 416), label, fill=(240, 248, 255), font=font)
    d.text((x + 24, 462), desc, fill=(178, 198, 214), font=small)
    # インベントリ実寸相当
    d.rectangle([x + 256, 452, x + 256 + 52, 452 + 52],
                fill=(58, 58, 58), outline=(20, 20, 20), width=3)
    icon = texes[name].resize((48, 48), Image.NEAREST)
    im.paste(icon, (x + 258, 454), icon)

d.text((30, 544), "100層への転移結晶も同系統の青に描き直し。"
                   "テクスチャ4枚はZIPアップロード",
       fill=(152, 172, 188), font=small)
out = ROOT / "preview_fix367_crystals.png"
im.save(out, optimize=True)
print("preview ok", out.name)
