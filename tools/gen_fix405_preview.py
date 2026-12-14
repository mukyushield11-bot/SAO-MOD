#!/usr/bin/env python3
"""fix405プレビュー生成＋配線assert。冪等。
SAコアをボスドロップから削除（作る方法は別で考える）。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
boss = (ROOT / "src/main/java/com/example/saomod/entity/"
        "BossEntity.java").read_text()
char = (ROOT / "src/main/java/com/example/saomod/entity/"
        "SaoCharacterEntity.java").read_text()
kit = (ROOT / "src/main/java/com/example/saomod/mobkit/"
       "KitMobs.java").read_text()
gen = (ROOT / "tools/gen_fix330_kitmobs.py").read_text()

# ボス死亡ドロップ3経路からSAコアが消えている
for src in (boss, char, kit, gen):
    assert "ModItems.SA_CORE" not in src
# 固有ドロップ・他報酬は維持
assert "CRYSTALLITE_INGOT" in boss and "SILVARY_ETERNITY" in boss
assert "REVIVAL_CRYSTAL" in boss and "ModItems.CREDIT" in boss
assert "EXCALIBUR" in char and "LIBERATOR_SWORD" in char
assert "MACUAHUITL" in char
assert "ModItems.CREDIT" in kit and "Items.DIAMOND" in kit
assert "Items.NETHERITE_SCRAP" in kit
# SAコア自体・用途は削除していない
items = (ROOT / "src/main/java/com/example/saomod/ModItems.java").read_text()
assert "SA_CORE" in items

W, H = 1180, 620
sheet = Image.new("RGB", (W, H), (24, 28, 38))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 32)
    mid = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 24)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 21)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((36, 28), "fix405 SAコアをボスドロップから削除",
       font=font, fill=(255, 220, 130))
d.text((36, 78), "作る方法は別で考える。他のドロップはそのまま",
       font=small, fill=(200, 208, 225))

rows = [
    ("正史ボス10体", "SAコア ×", "固有ドロップ＋クレジット"),
    ("階層ボス100体", "SAコア ×", "クレジット＋ダイヤ（60層〜ネザライト片）"),
    ("オベイロン", "SAコア ×", "エクスキャリバーのみ"),
]
y = 150
for name, removed, kept in rows:
    d.rounded_rectangle([50, y, 1130, y + 92], 12, fill=(38, 44, 60))
    d.text((75, y + 14), name, font=mid, fill=(235, 238, 245))
    d.text((430, y + 14), removed, font=mid, fill=(255, 110, 110))
    d.text((620, y + 14), kept, font=small, fill=(190, 230, 190))
    d.text((75, y + 52), "倒してもSAコアは落ちない", font=small,
           fill=(170, 180, 200))
    y += 112

notes = [
    "・SAコア自体と用途（神器化・ミョルニル等）は削除していない",
    "・宝箱のSAコアは今回の対象外（ボスドロップのみ削除）",
    "・プロトコル変更なし、ZIP不要",
]
for i, note in enumerate(notes):
    d.text((60, 500 + i * 34), note, font=small, fill=(200, 208, 225))

out = ROOT / "preview_fix405_no_sa_core_boss_drop.png"
sheet.save(out)
print(out)
