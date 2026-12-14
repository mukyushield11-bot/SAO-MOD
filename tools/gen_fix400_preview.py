#!/usr/bin/env python3
"""fix400プレビュー生成＋配線assert。冪等。
エクスキャリバー（ユニークアイテム）: オベイロンが構え、倒すと
ドロップ。攻撃力10、ヴォーパル・ストライク、金色発光。"""
import json
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
J = ROOT / "src/main/java/com/example/saomod"
RES = ROOT / "src/main/resources/assets/saomod"

items = (J / "ModSaopItems.java").read_text()
assert 'weapon("excalibur", "SWORD", 10.0F, -2.4F)' in items
assert '"excalibur"' in (J / "WeaponCategories.java").read_text()
assert '"excalibur" ->\n                    "VORPAL_STRIKE"' in \
    (J / "ability/SaopSkills.java").read_text()
assert '"liberator_sword", "excalibur"' in \
    (J / "ability/SkillTree.java").read_text()
ent = (J / "entity/SaoCharacterEntity.java").read_text()
assert ent.count("ModSaopItems.EXCALIBUR.get()") == 2  # 装備+ドロップ
assert "《エクスキャリバー》" in ent
assert 'Map.entry("excalibur", 0xFFC93E)' in \
    (J / "client/SwordGlowRenderer.java").read_text()
assert '"item.saomod.excalibur": "エクスキャリバー"' in \
    (RES / "lang/ja_jp.json").read_text()
assert '"item.saomod.excalibur": "Excalibur"' in \
    (RES / "lang/en_us.json").read_text()
assert "case \"excalibur\"" in (J / "client/StaciaScreen.java").read_text()
# レシピなし（ドロップ入手のみ）
assert not (ROOT / "src/main/resources/data/saomod/recipes"
            / "excalibur.json").exists()

held = Image.open(RES / "textures/item/excalibur_held.png")
icon = Image.open(RES / "textures/item/excalibur.png")
assert held.size == (1024, 1024) and icon.size == (64, 64)
assert held.getchannel("A").getbbox() is not None
base = json.loads((RES / "models/item/excalibur.json").read_text())
assert base["textures"]["layer0"] == "saomod:item/excalibur"
assert base["overrides"][0]["model"] == "saomod:item/excalibur_held"
held_model = json.loads((RES / "models/item/excalibur_held.json").read_text())
assert held_model["elements"][0]["faces"]["south"]["uv"] == [0, 0, 16, 16]

W, H = 1280, 640
sheet = Image.new("RGB", (W, H), (28, 30, 40))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    mid = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 22)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((36, 26), "fix400 エクスキャリバー（ユニークアイテム）",
       font=font, fill=(255, 220, 130))
d.text((36, 70), "妖精王オベイロンが構え、倒すとドロップ（世界樹最上階）",
       font=small, fill=(200, 208, 225))

S = 420
for col, bgc in enumerate([(20, 24, 60), (235, 235, 235)]):
    x = 36 + col * (S + 24)
    bg = Image.new("RGB", (S, S), bgc)
    t = held.resize((S, S), Image.LANCZOS)
    bg.paste(t, (0, 0), t)
    sheet.paste(bg, (x, 120))
    d.text((x, 120 + S + 10),
           "held 1024（暗背景）" if col == 0 else "held 1024（明背景）",
           font=small, fill=(200, 208, 225))

x = 36 + 2 * (S + 24)
ic = icon.resize((128, 128), Image.NEAREST)
bg = Image.new("RGB", (140, 140), (60, 64, 80))
bg.paste(ic, (6, 6), ic)
sheet.paste(bg, (x, 120))
d.text((x, 120 + 150), "アイコン 64", font=small, fill=(200, 208, 225))
lines = [
    "攻撃力 10（仮）",
    "右長押し＝ヴォーパル・ストライク",
    "ユニーク：インベントリ金色発光",
    "片手剣熟練度・二刀流可",
    "レシピなし（ドロップ入手）",
]
for i, line in enumerate(lines):
    d.text((x, 320 + i * 34), "・" + line, font=mid,
           fill=(235, 238, 245))

sheet.save(ROOT / "preview_fix400_excalibur.png")
print("preview saved")
