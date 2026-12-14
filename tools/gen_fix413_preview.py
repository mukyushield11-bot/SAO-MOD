#!/usr/bin/env python3
"""fix413プレビュー生成＋配線assert。冪等。
別世界の勇者の盾（銀の盾＋緑の宝玉）を追加。"""
import json
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
saop = (ROOT / "src/main/java/com/example/saomod/"
        "ModSaopItems.java").read_text()
client = (ROOT / "src/main/java/com/example/saomod/client/"
          "ClientSetup.java").read_text()
item = (ROOT / "src/main/java/com/example/saomod/item/"
        "OtherworldHeroShieldItem.java").read_text()
ja = json.loads((ROOT / "src/main/resources/assets/saomod/lang/"
                 "ja_jp.json").read_text())
en = json.loads((ROOT / "src/main/resources/assets/saomod/lang/"
                 "en_us.json").read_text())

assert 'heroShield("otherworld_hero_shield")' in saop
assert 'CATEGORY.put(id, "SHIELD")' in saop
assert "durability(1561)" in saop
assert "extends ShieldItem" in item
assert client.count("OTHERWORLD_HERO_SHIELD") == 2  # held + blocking
assert ja["item.saomod.otherworld_hero_shield"] == "別世界の勇者の盾"
assert "tooltip.saomod.otherworld_hero_shield.gem" in ja
assert "item.saomod.otherworld_hero_shield" in en
tex = ROOT / "src/main/resources/assets/saomod/textures/item"
held = Image.open(tex / "otherworld_hero_shield_held.png")
icon = Image.open(tex / "otherworld_hero_shield.png")
assert held.size == (1024, 1024) and icon.size == (64, 64)
for suffix in ("", "_held", "_blocking"):
    model = json.loads((ROOT / "src/main/resources/assets/saomod/models/"
                        f"item/otherworld_hero_shield{suffix}.json")
                       .read_text())
    assert "liberator" not in json.dumps(model)

W, H = 1180, 560
sheet = Image.new("RGB", (W, H), (24, 28, 38))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 32)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 21)
except OSError:
    font = small = ImageFont.load_default()

d.text((36, 28), "fix413 別世界の勇者の盾", font=font,
       fill=(255, 220, 130))
d.text((36, 78), "銀の盾＋緑の宝玉（参考画像から生成、held1024）",
       font=small, fill=(200, 208, 225))

for i, (img, label) in enumerate([
        (held, "held 1024（持った時・構えた時）"),
        (icon, "アイコン 64（インベントリ）")]):
    shown = img.convert("RGBA").resize((220, 220), Image.LANCZOS)
    x = 60 + i * 300
    d.rounded_rectangle([x, 140, x + 260, 400], 12, fill=(40, 46, 62),
                        outline=(120, 140, 180), width=3)
    sheet.paste(shown, (x + 20, 160), shown)
    d.text((x, 416), label, font=small, fill=(235, 238, 245))

notes = [
    "・右長押しでガード（バニラ盾と同じ挙動）",
    "・耐久1561（仮）、盾熟練度が付く",
    "・武器タブ（SAOシリーズ）に入る",
    "・入手経路は未定（レシピ・ドロップなし）",
    "・プロトコル変更なし、テクスチャZIP 2枚必要",
]
for i, note in enumerate(notes):
    d.text((700, 170 + i * 44), note, font=small, fill=(200, 208, 225))

out = ROOT / "preview_fix413_hero_shield.png"
sheet.save(out)
print(out)
