#!/usr/bin/env python3
"""fix414プレビュー生成＋配線assert。冪等。
大剣「An Incarnate of the Radius」（ユニークアイテム）:
両手剣枠、攻撃力12、アバランシュ、淡い水色発光。"""
import json
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
J = ROOT / "src/main/java/com/example/saomod"
RES = ROOT / "src/main/resources/assets/saomod"

items = (J / "ModSaopItems.java").read_text()
assert 'weapon("an_incarnate_of_the_radius", "GREATSWORD", 12.0F, -2.8F)' in items
wc = (J / "WeaponCategories.java").read_text()
assert wc.count('"an_incarnate_of_the_radius"') == 2  # ユニーク+両手剣枠
assert '"an_incarnate_of_the_radius" -> "AVALANCHE"' in \
    (J / "ability/SaopSkills.java").read_text()
assert '"an_incarnate_of_the_radius"' in \
    (J / "ability/SkillTree.java").read_text()
assert "AN_INCARNATE_OF_THE_RADIUS" in \
    (J / "ModCreativeTabs.java").read_text()
assert 'Map.entry("an_incarnate_of_the_radius", 0xBFEFFF)' in \
    (J / "client/SwordGlowRenderer.java").read_text()
for lang in ("ja_jp", "en_us"):
    assert '"item.saomod.an_incarnate_of_the_radius": ' \
        '"An Incarnate of the Radius"' in \
        (RES / f"lang/{lang}.json").read_text()
assert 'case "an_incarnate_of_the_radius"' in \
    (J / "client/StaciaScreen.java").read_text()
# レシピなし（入手経路未定）
assert not (ROOT / "src/main/resources/data/saomod/recipes"
            / "an_incarnate_of_the_radius.json").exists()

held = Image.open(RES / "textures/item/an_incarnate_of_the_radius_held.png")
icon = Image.open(RES / "textures/item/an_incarnate_of_the_radius.png")
assert held.size == (1024, 1024) and icon.size == (64, 64)
assert held.getchannel("A").getbbox() is not None
base = json.loads((RES / "models/item/an_incarnate_of_the_radius.json").read_text())
assert base["textures"]["layer0"] == "saomod:item/an_incarnate_of_the_radius"
assert base["overrides"][0]["model"] == "saomod:item/an_incarnate_of_the_radius_held"
held_model = json.loads((RES / "models/item/an_incarnate_of_the_radius_held.json").read_text())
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

d.text((36, 26), "fix414 An Incarnate of the Radius",
       font=font, fill=(255, 220, 130))
d.text((36, 70), "大剣・ユニークアイテム（入手経路未定）",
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
    "攻撃力 12（仮）・速度-2.8",
    "右長押し＝アバランシュ",
    "ユニーク：淡い水色発光",
    "両手剣枠・オフハンド不可",
    "両手剣熟練度・レシピなし",
]
for i, line in enumerate(lines):
    d.text((x, 320 + i * 34), "・" + line, font=mid,
           fill=(235, 238, 245))

sheet.save(ROOT / "preview_fix414_radius.png")
print("preview saved")
