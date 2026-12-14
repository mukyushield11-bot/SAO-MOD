#!/usr/bin/env python3
"""fix376プレビュー: アタッチメント説明欄（効果・対応ジャンル・おすすめ）。
配線assert付き・冪等。"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
JAVA = ROOT / "src/main/java/com/example/saomod"

# (id, 名前, スロット, おすすめ, 効果行...)
ITEMS = [
    ("red_dot_sight", "レッドドットサイト", "照準器",
     "HG・SMG・AR・BR・SG・LMG（近〜中距離）",
     "ADSがドットサイト化、ADS中の拡散-8%",
     "SR・AMRは高倍率スコープがドットに変わる"),
    ("variable_scope", "可変倍率スコープ", "照準器",
     "SR・AMR・BR・AR（遠距離）",
     "ADSが高倍率スコープ化（円形・倍率2段階・息止め）",
     "ADS中の拡散-8%、射程+10%"),
    ("suppressor", "サプレッサー", "銃口",
     "HG・SMG・AR・BR・SR（静かに撃ちたい時）",
     "発射音が小さく、拡散-8%・反動-10%",
     "威力-3%、射程-5%"),
    ("compensator", "コンペンセイター", "銃口",
     "AR・BR・LMG・SG（反動の大きい銃）",
     "反動-30%", "拡散+5%"),
    ("vertical_grip", "バーティカルグリップ", "下部",
     "SMG・AR・LMG・SG（動きながら撃つ）",
     "反動-18%、移動中の拡散-15%（静止時-5%）",
     "バレットサークルの中心ずれ-25%"),
    ("bipod", "バイポッド", "下部",
     "SR・AMR・LMG・BR（据えて撃つ）",
     "しゃがみ・静止時の拡散-38%", "それ以外は拡散+8%"),
    ("extended_magazine", "拡張マガジン", "マガジン",
     "SMG・AR・LMG・HG（弾数が欲しい）",
     "弾倉+50%", "リロード時間+10%"),
    ("quickdraw_magazine", "クイックドローマガジン", "マガジン",
     "HG・SMG・AR・SG（回転重視）",
     "リロード時間-30%"),
    ("tactical_stock", "タクティカルストック", "ストック",
     "AR・BR・SR・AMR・LMG（精度重視）",
     "反動-15%、ADS中の拡散-6%",
     "バレットサークルの中心ずれ-15%"),
    ("lightweight_stock", "軽量ストック", "ストック",
     "HG・SMG・AR・SG（機動力重視）",
     "リロード時間-10%", "移動中の拡散-6%"),
]

mod = (JAVA / "ModAttachmentItems.java").read_text()
item_java = (JAVA / "item/GunAttachmentItem.java").read_text()
equip = (JAVA / "equipment/EquipmentData.java").read_text()
gun = (JAVA / "item/GunItem.java").read_text()
for it in ITEMS:
    assert f'"{it[0]}"' in mod, it[0]
    assert it[3] in mod, it[3]
    for line in it[4:]:
        assert line in mod, line
    assert (TEX / f"{it[0]}.png").exists(), it[0]
# 説明欄の配線: 効果・対応・おすすめ・付け替え
for s in ["効果: ", "対応: ", "おすすめ: ", "付け替え: ",
          "全ジャンル HG/SMG/AR/BR/SG/SR/AMR/LMG/GL（光剣×）"]:
    assert s in item_java, s
# 対応範囲の実態: 光剣以外すべて装着可（制限は変えていない）
assert "gun.gunClass() != GunItem.GunClass.LIGHTBLADE" in equip
# 効果数値の裏付け（GunItem側の係数）
for s in ["result *= 0.97F", "result *= 0.95", "factor *= 0.70F",
          "factor *= 0.82F", "factor *= 0.85F", "factor *= 0.90F",
          "factor *= 0.92F", "factor *= 1.05F", "? 0.62F : 1.08F",
          "? 0.85F : 0.95F", "size * 1.5", "factor *= 1.10F",
          "factor *= 0.94F", "amp *= 0.75F", "amp *= 0.85F"]:
    assert s in gun, s

W, H = 1240, 1180
im = Image.new("RGB", (W, H), (22, 26, 34))
d = ImageDraw.Draw(im)
FB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
FR = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
title = ImageFont.truetype(FB, 32)
small = ImageFont.truetype(FR, 19)
name_f = ImageFont.truetype(FB, 21)
line_f = ImageFont.truetype(FR, 18)
d.text((30, 22), "fix376 アタッチメント説明欄", fill=(240, 248, 255),
       font=title)
d.text((30, 66), "効果（数値は実装と照合）・対応ジャンル・おすすめを明記。"
                  "対応は従来通り光剣以外の全ジャンル",
       fill=(170, 198, 216), font=small)

for i, it in enumerate(ITEMS):
    col, row = i % 2, i // 2
    x, y = 30 + col * 605, 112 + row * 208
    d.rounded_rectangle([x, y, x + 585, y + 192], 10,
                        fill=(16, 14, 26), outline=(90, 70, 160), width=2)
    icon = Image.open(TEX / f"{it[0]}.png").convert("RGBA")
    icon = icon.resize((72, 72), Image.NEAREST)
    im.paste(icon, (x + 16, y + 16), icon)
    d.text((x + 100, y + 14), it[1], fill=(255, 255, 255), font=name_f)
    d.text((x + 100, y + 46), f"アタッチメント / {it[2]}スロット",
           fill=(85, 255, 255), font=line_f)
    ty = y + 78
    for j, line in enumerate(it[4:]):
        d.text((x + 100, ty), ("効果: " if j == 0 else "　　　") + line,
               fill=(235, 235, 235), font=line_f)
        ty += 26
    d.text((x + 100, ty),
           "対応: 全ジャンル HG/SMG/AR/BR/SG/SR/AMR/LMG/GL（光剣×）",
           fill=(85, 255, 85), font=ImageFont.truetype(FR, 16))
    d.text((x + 100, ty + 26), "おすすめ: " + it[3],
           fill=(255, 170, 0), font=line_f)

out = ROOT / "preview_fix376_attachment_tooltips.png"
im.save(out)
print(out)
