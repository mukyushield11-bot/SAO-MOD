#!/usr/bin/env python3
"""fix226: 料理22品のレシピ/モデル/lang/テクスチャ/プレビュー生成。

基本2品は誰でも作れ、料理スキル10種はランク1と3で1品ずつ
作れる料理が増える（解放判定は SlotMixin + DishItem）。
id の並びは ModFoodItems.java と一致することを assert する。
テクスチャは16x16で描いて64x64へ最近傍拡大（ZIPで渡す）。
"""
import json
import pathlib
import re
import zipfile
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"

# id, 日本語名, 英語名, 解放スキル表示, 素材, 効果メモ, 器, 主色, 副色
DISHES = [
    ("rice_ball", "おにぎり", "Rice Ball", "基本",
     ["minecraft:dried_kelp", "minecraft:wheat"], "満腹6",
     "onigiri", (245, 245, 240), (40, 70, 45)),
    ("vegetable_soup", "野菜スープ", "Vegetable Soup", "基本",
     ["minecraft:carrot", "minecraft:potato", "minecraft:bowl"], "満腹7",
     "bowl", (230, 150, 60), (90, 170, 70)),
    ("steak_bowl", "ステーキ丼", "Steak Bowl", "満腹1",
     ["minecraft:cooked_beef", "minecraft:wheat", "minecraft:bowl"],
     "満腹12", "bowl", (150, 85, 50), (245, 240, 225)),
    ("hearty_plate", "満腹プレート", "Hearty Plate", "満腹3",
     ["minecraft:cooked_beef", "minecraft:cooked_porkchop",
      "minecraft:baked_potato", "minecraft:bread"],
     "満腹16＋満腹度回復", "plate", (160, 90, 55), (235, 190, 110)),
    ("medicinal_soup", "薬膳スープ", "Medicinal Soup", "回復1",
     ["minecraft:brown_mushroom", "minecraft:red_mushroom",
      "minecraft:bowl"], "再生I 10秒", "bowl", (170, 120, 70),
     (200, 60, 50)),
    ("recovery_potaufeu", "回復ポトフ", "Recovery Pot-au-feu", "回復3",
     ["minecraft:cooked_chicken", "minecraft:carrot",
      "minecraft:potato", "minecraft:bowl"], "再生II 8秒",
     "bowl", (240, 200, 130), (235, 130, 50)),
    ("dried_meat", "干し肉", "Dried Meat", "保存1",
     ["minecraft:cooked_porkchop", "minecraft:sugar"], "速く食べられる",
     "strips", (140, 70, 45), (190, 110, 70)),
    ("preserved_rations", "保存食セット", "Preserved Rations", "保存3",
     ["saomod:dried_meat", "minecraft:bread", "minecraft:cookie"],
     "満腹14・速く食べられる", "box", (200, 160, 100), (140, 70, 45)),
    ("nutrition_salad", "栄養サラダ", "Nutrition Salad", "栄養1",
     ["minecraft:carrot", "minecraft:beetroot", "minecraft:apple",
      "minecraft:bowl"], "追加体力I 30秒", "bowl", (90, 180, 80),
     (220, 70, 60)),
    ("nutrition_set_meal", "栄養満点定食", "Nutrition Set Meal", "栄養3",
     ["minecraft:cooked_salmon", "minecraft:carrot",
      "minecraft:baked_potato", "minecraft:bowl"], "追加体力II 60秒",
     "plate", (240, 150, 110), (90, 180, 80)),
    ("berry_tart", "ベリータルト", "Berry Tart", "甘味1",
     ["minecraft:sweet_berries", "minecraft:wheat", "minecraft:sugar"],
     "移動速度I 30秒", "tart", (200, 50, 70), (235, 200, 140)),
    ("honey_cake", "ハニーケーキ", "Honey Cake", "甘味3",
     ["minecraft:honey_bottle", "minecraft:wheat", "minecraft:egg",
      "minecraft:sugar"], "移動速度I 60秒", "cake", (240, 180, 60),
     (250, 240, 210)),
    ("spiced_meat", "スパイス焼き肉", "Spiced Meat", "調味1",
     ["minecraft:cooked_mutton", "minecraft:blaze_powder"],
     "攻撃力I 30秒", "plate", (170, 90, 50), (250, 170, 40)),
    ("spicy_stew", "激辛シチュー", "Spicy Stew", "調味3",
     ["minecraft:cooked_beef", "minecraft:blaze_powder",
      "minecraft:carrot", "minecraft:bowl"], "攻撃力I 60秒",
     "bowl", (200, 60, 35), (250, 170, 40)),
    ("portable_sandwich", "携帯サンド", "Portable Sandwich", "携帯1",
     ["minecraft:bread", "minecraft:cooked_chicken"],
     "速く食べられる", "sandwich", (240, 215, 160), (90, 180, 80)),
    ("portable_bento", "携帯弁当", "Portable Bento", "携帯3",
     ["minecraft:bread", "minecraft:cooked_beef",
      "minecraft:baked_potato", "minecraft:apple"],
     "満腹14・速く食べられる", "box", (90, 90, 110), (220, 80, 60)),
    ("antidote_soup", "解毒スープ", "Antidote Soup", "毒味1",
     ["minecraft:milk_bucket", "minecraft:brown_mushroom",
      "minecraft:bowl"], "毒・空腹・吐き気が消える", "bowl",
     (240, 240, 235), (120, 190, 120)),
    ("universal_medicine_soup", "万能薬膳", "Universal Medicine Soup",
     "毒味3",
     ["minecraft:golden_carrot", "minecraft:milk_bucket",
      "minecraft:brown_mushroom", "minecraft:bowl"],
     "悪効果が全部消える＋再生", "bowl", (250, 220, 120),
     (120, 190, 120)),
    ("meat_plate", "肉盛りプレート", "Meat Plate", "肉食1",
     ["minecraft:cooked_beef", "minecraft:cooked_porkchop",
      "minecraft:cooked_chicken"], "満腹14＋攻撃力I 45秒",
     "plate", (155, 80, 45), (205, 130, 85)),
    ("prime_steak", "極上ステーキ", "Prime Steak", "肉食3",
     ["minecraft:cooked_beef", "minecraft:cooked_beef",
      "minecraft:golden_carrot"], "満腹16＋攻撃力I 90秒",
     "plate", (130, 60, 40), (250, 200, 70)),
    ("grilled_fish_set", "焼き魚定食", "Grilled Fish Set", "魚食1",
     ["minecraft:cooked_cod", "minecraft:wheat", "minecraft:bowl"],
     "水中呼吸60秒", "plate", (215, 200, 170), (245, 240, 225)),
    ("seafood_bowl", "海鮮丼", "Seafood Bowl", "魚食3",
     ["minecraft:cooked_salmon", "minecraft:cooked_cod",
      "minecraft:dried_kelp", "minecraft:bowl"], "水中呼吸180秒",
     "bowl", (245, 150, 110), (60, 110, 70)),
]
assert len(DISHES) == 22

java = (ROOT / "src/main/java/com/example/saomod/ModFoodItems.java"
        ).read_text()
java_ids = re.findall(r'dish\(\s*"?\s*"?([a-z_]+)"', java)
# dish( の次行に id がある形も拾う
java_ids = re.findall(r'"([a-z_]+)",\s*(?:null|NormalSkill)', java)
assert java_ids == [d[0] for d in DISHES], (java_ids,
                                            [d[0] for d in DISHES])


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text)


for dish_id, ja, en, unlock, ingredients, note, vessel, main, sub \
        in DISHES:
    recipe = {
        "type": "minecraft:crafting_shapeless",
        "ingredients": [{"item": i} for i in ingredients],
        "result": {"item": f"saomod:{dish_id}", "count": 1},
    }
    write(RES / f"data/saomod/recipes/{dish_id}.json",
          json.dumps(recipe, indent=2) + "\n")
    model = {"parent": "minecraft:item/generated",
             "textures": {"layer0": f"saomod:item/{dish_id}"}}
    write(RES / f"assets/saomod/models/item/{dish_id}.json",
          json.dumps(model, indent=2) + "\n")


def add_lang(file, entries):
    path = RES / f"assets/saomod/lang/{file}"
    text = path.read_text()
    for key, value in entries:
        line = f'  "{key}": {json.dumps(value, ensure_ascii=False)}'
        if f'"{key}"' in text:
            text = re.sub(rf'^  "{re.escape(key)}": (.*)$',
                          lambda m: line + ("," if m.group(1).rstrip()
                                            .endswith(",") else ""),
                          text, flags=re.M)
        else:
            assert text.rstrip().endswith("}")
            body = text.rstrip()[:-1].rstrip()
            if not body.endswith(","):
                body += ","
            text = body + "\n" + line + "\n}\n"
    path.write_text(text)
    json.loads(path.read_text())  # 妥当性確認


add_lang("ja_jp.json",
         [(f"item.saomod.{d[0]}", d[1]) for d in DISHES])
add_lang("en_us.json",
         [(f"item.saomod.{d[0]}", d[2]) for d in DISHES])


# ---- テクスチャ（16x16 → 64x64） ----
def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c) + (255,)


def texture(vessel, main, sub):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    dark, light = shade(main, 0.55), shade(main, 1.25)
    m, s = main + (255,), sub + (255,)
    if vessel == "onigiri":
        d.polygon([(8, 2), (14, 13), (2, 13)], fill=m, outline=dark)
        d.rectangle([6, 9, 9, 13], fill=s)
        d.point([(7, 5), (9, 7), (6, 8)], fill=light)
    elif vessel == "bowl":
        d.ellipse([2, 4, 13, 9], fill=m, outline=dark)
        d.ellipse([4, 5, 11, 8], fill=light)
        d.point([(5, 6), (8, 7), (10, 6), (7, 5)], fill=s)
        d.polygon([(3, 8), (12, 8), (10, 13), (5, 13)],
                  fill=(150, 95, 55, 255), outline=(90, 55, 30, 255))
        d.line([(11, 2), (13, 6)], fill=(120, 80, 45, 255))
    elif vessel == "plate":
        d.ellipse([1, 6, 14, 13], fill=(235, 235, 240, 255),
                  outline=(150, 150, 165, 255))
        d.ellipse([3, 5, 12, 11], fill=m, outline=dark)
        d.ellipse([5, 6, 9, 9], fill=light)
        d.point([(6, 7), (10, 8), (8, 6)], fill=s)
    elif vessel == "strips":
        for i, x in enumerate((3, 6, 9)):
            d.rectangle([x, 3 + i, x + 2, 12], fill=m, outline=dark)
            d.line([(x + 1, 4 + i), (x + 1, 11)], fill=s)
    elif vessel == "box":
        d.rectangle([2, 5, 13, 13], fill=m, outline=dark)
        d.rectangle([2, 5, 13, 7], fill=light)
        d.rectangle([4, 9, 7, 11], fill=s)
        d.rectangle([9, 9, 11, 11], fill=(245, 240, 225, 255))
    elif vessel == "tart":
        d.polygon([(2, 12), (13, 12), (11, 7), (4, 7)],
                  fill=s, outline=shade(sub, 0.6))
        d.ellipse([3, 4, 12, 9], fill=m, outline=dark)
        d.point([(5, 6), (8, 5), (10, 7)], fill=(255, 200, 210, 255))
    elif vessel == "cake":
        d.rectangle([3, 7, 12, 13], fill=s, outline=shade(sub, 0.7))
        d.rectangle([3, 7, 12, 9], fill=m, outline=dark)
        d.rectangle([7, 4, 8, 7], fill=(220, 60, 60, 255))
        d.point([(5, 11), (10, 11)], fill=m)
    elif vessel == "sandwich":
        d.polygon([(2, 11), (13, 11), (13, 8), (2, 8)],
                  fill=m, outline=dark)
        d.rectangle([2, 9, 13, 10], fill=s)
        d.polygon([(2, 8), (13, 8), (11, 5), (4, 5)],
                  fill=light, outline=dark)
    return img.resize((64, 64), Image.NEAREST)


tex_dir = RES / "assets/saomod/textures/item"
tex_dir.mkdir(parents=True, exist_ok=True)
icons = {}
for dish_id, ja, en, unlock, ing, note, vessel, main, sub in DISHES:
    icon = texture(vessel, main, sub)
    icons[dish_id] = icon
    icon.save(tex_dir / f"{dish_id}.png")

zip_path = ROOT.parent / "sao-mod-fix226-textures.zip"
with zipfile.ZipFile(zip_path, "w", zipfile.ZIP_DEFLATED) as z:
    for d in DISHES:
        z.write(tex_dir / f"{d[0]}.png",
                f"src/main/resources/assets/saomod/textures/item/"
                f"{d[0]}.png")
assert len(zipfile.ZipFile(zip_path).namelist()) == 22

# ---- プレビュー ----
def jf(size):
    for p in ["/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",
              "/usr/share/fonts/truetype/noto/NotoSansCJK-Bold.ttc"]:
        try:
            return ImageFont.truetype(p, size)
        except Exception:
            pass
    return ImageFont.load_default()


rows = [("基本", DISHES[0:2])]
for i in range(2, 22, 2):
    rows.append((DISHES[i][3][:-1], DISHES[i:i + 2]))
W, H = 1500, 150 + len(rows) * 96
img = Image.new("RGB", (W, H), (126, 178, 222))
d = ImageDraw.Draw(img)
for i in range(0, W, 64):
    d.rectangle([i, H - 56, i + 63, H],
                fill=(82, 116, 66) if (i // 64) % 2 else (98, 136, 78))
d.rectangle([24, 18, 980, 70], fill=(40, 40, 40))
d.text((40, 27), "料理は作れる種類が増える（fix226）",
       font=jf(30), fill=(255, 255, 255))
d.text((1000, 30), "ランク1・3で1品ずつ解放／ランク5で2個作れる",
       font=jf(17), fill=(255, 255, 255))
ORANGE, PAPER, GREY = (232, 163, 61), (255, 255, 255), (110, 110, 110)
y = 88
for label, pair in rows:
    d.rectangle([24, y, 210, y + 84], fill=PAPER)
    d.ellipse([36, y + 22, 76, y + 62], fill=(74, 74, 74))
    d.text((86, y + 28), label, font=jf(20), fill=(60, 60, 60))
    x = 226
    for dish_id, ja, en, unlock, ing, note, vessel, main, sub in pair:
        d.rectangle([x, y, x + 610, y + 84], fill=PAPER)
        d.rectangle([x, y, x + 610, y + 84], outline=(200, 200, 200))
        img.paste(icons[dish_id], (x + 10, y + 10), icons[dish_id])
        d.rectangle([x + 84, y + 10, x + 84 + 34 + len(unlock) * 13,
                     y + 38], fill=ORANGE)
        d.text((x + 94, y + 13), unlock, font=jf(17),
               fill=(255, 255, 255))
        d.text((x + 190, y + 10), ja, font=jf(21), fill=(50, 50, 50))
        mats = "＋".join(i.split(":")[1] for i in ing)
        d.text((x + 90, y + 44), mats, font=jf(14), fill=GREY)
        d.text((x + 90, y + 64), note, font=jf(14), fill=GREY)
        x += 626
    y += 96
img.save(ROOT / "preview_fix226_cooking.png")
print("dishes", len(DISHES), "zip", zip_path)
