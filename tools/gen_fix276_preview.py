#!/usr/bin/env python3
"""fix276 preview: slime family 28 (27 new + aqua existing).
Draws each slime front view from the same stacked-cube plan and
8x8 tile atlas SlimeMobRenderer uses. Idempotent."""
import hashlib
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
ENTITY = (ROOT / "src/main/java/com/example/saomod/entity"
          "/SlimeMobEntity.java").read_text()
RENDERER = (ROOT / "src/main/java/com/example/saomod/client"
            "/SlimeMobRenderer.java").read_text()
AINCRAD = (ROOT / "src/main/java/com/example/saomod/aincrad"
           "/Aincrad.java").read_text()
assert ENTITY.count("_SLIME(\"") == 27, ENTITY.count("_SLIME(\"")
assert "LORD_BY_THEME" in AINCRAD and "0.02F" in AINCRAD
assert "buildCubes" in RENDERER and "hasTexture" in RENDERER
for kind in ("POISON_SLIME", "BOG_LORD_SLIME", "SKY_LORD_SLIME"):
    assert kind in ENTITY and kind in AINCRAD

# (id, japanese, decor) in zip order; aqua is the existing mob.
SLIMES = [
    ("aqua_slime", "アクア（既存）", "NONE"),
    ("poison_slime", "ポイズン", "PUFF"),
    ("metal_slime", "メタル", "PLATE"),
    ("crystal_slime", "クリスタル", "SHARD"),
    ("sludge_slime", "スラッジ", "PUFF"),
    ("mire_slime", "マイア", "PUFF"),
    ("static_sludge_slime", "スタティック・スラッジ", "PLATE"),
    ("bog_lord_slime", "《泥沼の主》ボグロード", "CROWN"),
    ("salt_slime", "ソルト", "SHARD"),
    ("brine_slime", "ブライン", "PUFF"),
    ("static_salt_slime", "スタティック・ソルト", "PLATE"),
    ("salt_lord_slime", "《塩湖の主》ソルトロード", "CROWN"),
    ("geode_slime", "ジオード", "SHARD"),
    ("amethyst_slime", "アメジスト", "SHARD"),
    ("armored_geode_slime", "アーマード・ジオード", "PLATE"),
    ("cavern_lord_slime", "《洞窟の主》キャヴァーンロード", "CROWN"),
    ("ice_slime", "アイス", "SHARD"),
    ("thin_ice_slime", "シンアイス", "SHARD"),
    ("static_ice_slime", "スタティック・アイス", "PLATE"),
    ("glacier_lord_slime", "《氷河の主》グレイシャーロード", "CROWN"),
    ("magma_slime", "マグマ", "PUFF"),
    ("lava_slime", "ラヴァ", "PUFF"),
    ("armored_magma_slime", "アーマード・マグマ", "PLATE"),
    ("caldera_lord_slime", "《火口の主》カルデラロード", "CROWN"),
    ("cloud_slime", "クラウド", "PUFF"),
    ("cumulus_slime", "キュムラス", "PUFF"),
    ("armored_cloud_slime", "アーマード・クラウド", "PLATE"),
    ("sky_lord_slime", "《天空の主》スカイロード", "CROWN"),
]

# Front-view cubes (x, y, sx, sy, tile), pixel units, y up.
# Mirrors SlimeMobRenderer.buildCubes front faces.
BASE = [
    (-8, 0, 16, 2, 0), (-7.5, 1.5, 15, 4, 1), (-6.5, 4, 13, 4, 2),
    (-5.5, 7, 11, 3, 3), (-4, 9.25, 8, 1.5, 4),
    (-4.2, 5.7, 3.7, 1.9, 6), (-2.9, 6.0, 1.1, 1.3, 9),
    (0.5, 5.7, 3.7, 1.9, 6), (1.8, 6.0, 1.1, 1.3, 9),
    (-6.9, 2.8, 0.9, 1.7, 7), (6.0, 2.8, 0.9, 1.7, 8),
    (-1.5, 1.9, 3, 3, 14), (-1.2, 2.2, 2.4, 2.4, 10),
    (-1.8, 10.05, 3.6, 1.9, 5), (-1.45, 11.3, 2.9, 1.6, 3),
    (-1.1, 12.7, 2.2, 1.36, 5),
]
DECOR = {
    "NONE": [],
    "PLATE": [(-8.35, 2.5, 0.7, 5, 15), (7.65, 2.5, 0.7, 5, 16),
              (-4.5, 10.4, 9, 0.8, 18)],
    "SHARD": [(-6.4, 9.6, 1.6, 4.2, 15), (4.8, 9.6, 1.6, 4.2, 16),
              (-0.9, 10.2, 1.8, 4.8, 17)],
    "PUFF": [(-9.2, 0.4, 3.4, 2.8, 15), (5.8, 0.4, 3.4, 2.8, 16),
             (-4.6, 9.8, 2.6, 2.2, 19), (2.0, 9.8, 2.6, 2.2, 20)],
    "CROWN": [(-5.2, 10.5, 10.4, 1.1, 15), (-5.2, 11.6, 1.8, 3.4, 16),
              (3.4, 11.6, 1.8, 3.4, 17), (-0.9, 11.6, 1.8, 4.2, 19),
              (-8.35, 2.5, 0.7, 5, 20), (7.65, 2.5, 0.7, 5, 21)],
}


def draw_slime(tex, decor, scale=6):
    tiles = sum(1 for i in range(256)
                if tex.crop(((i % 16) * 8, (i // 16) * 8,
                             (i % 16) * 8 + 8,
                             (i // 16) * 8 + 8)).getbbox())
    canvas = Image.new("RGBA", (24 * scale, 18 * scale), (0, 0, 0, 0))
    for (x, y, sx, sy, tile) in BASE + DECOR[decor]:
        tile %= tiles
        t = tex.crop(((tile % 16) * 8, (tile // 16) * 8,
                      (tile % 16) * 8 + 8, (tile // 16) * 8 + 8))
        w, h = max(1, round(sx * scale)), max(1, round(sy * scale))
        t = t.resize((w, h), Image.NEAREST)
        px = round((x + 12) * scale)
        py = round((17 - y - sy) * scale)
        canvas.alpha_composite(t, (px, py))
    return canvas


W, H = 1280, 860
img = Image.new("RGB", (W, H), (0x2B, 0x3A, 0x42))
d = ImageDraw.Draw(img, "RGBA")
title = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 15)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
d.rectangle([0, 0, W, 64], fill=(0x16, 0x1C, 0x20))
d.text((24, 14), "スライム系統 敵MOB 28種 (fix276)",
       font=title, fill=(255, 255, 255))
d.text((24, H - 38),
       "6系統×4段階＋単独3種／ロードはテーマ一致で2%稀少出現／"
       "数値は仮置き",
       font=small, fill=(0xCF, 0xE8, 0xF2))

cols, rows = 7, 4
cw, ch = W // cols, (H - 110) // rows
for i, (sid, name, decor) in enumerate(SLIMES):
    tex_path = (ROOT / "src/main/resources/assets/saomod/textures"
                f"/entity/{sid}.png")
    tex = Image.open(tex_path).convert("RGBA")
    assert tex.size == (128, 128), (sid, tex.size)
    cx, cy = (i % cols) * cw, 72 + (i // cols) * ch
    d.rectangle([cx + 6, cy + 4, cx + cw - 6, cy + ch - 6],
                fill=(0x3D, 0x52, 0x5E))
    sprite = draw_slime(tex, decor)
    img.paste(sprite, (cx + (cw - sprite.width) // 2, cy + 8), sprite)
    tw = d.textlength(name, font=font)
    d.text((cx + (cw - tw) / 2, cy + ch - 30), name,
           font=font, fill=(255, 255, 255))

out = ROOT / "preview_fix276_slimes.png"
img.save(out)
print(out, hashlib.md5(out.read_bytes()).hexdigest())
