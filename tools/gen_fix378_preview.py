#!/usr/bin/env python3
"""fix378プレビュー生成＋配線assert。冪等。"""
import json
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"
JAVA = ROOT / "src/main/java/com/example/saomod"

for name in ("guilty_thorn", "guilty_thorn_held"):
    im = Image.open(TEX / f"{name}.png").convert("RGBA")
    assert im.size == (16, 16), (name, im.size)
    alphas = set(im.getchannel("A").getdata())
    assert alphas <= {0, 255}, (name, alphas)
    assert im.getchannel("A").getbbox() is not None

for model, tex in [("guilty_thorn", "guilty_thorn"),
                   ("guilty_thorn_held", "guilty_thorn_held")]:
    m = json.loads((MODELS / f"{model}.json").read_text())
    assert m["textures"]["layer0"] == f"saomod:item/{tex}", model

items = (JAVA / "ModSaopItems.java").read_text()
assert 'weapon("guilty_thorn", "SWORD", 8.0F, -2.4F)' in items
assert 'weapon("guilty_thorn", "LANCE"' not in items
tooltip = (JAVA / "item/AbilitySwordItem.java").read_text()
assert "製作者：グリセルダ" in tooltip
stacia = (JAVA / "client/StaciaScreen.java").read_text()
assert "剣。製作者：グリセルダ" in stacia
skills = (JAVA / "ability/SaopSkills.java").read_text()
assert 'case "guilty_thorn" -> "REVOVE_ARTS";' in skills

W, H = 900, 640
sheet = Image.new("RGBA", (W, H), (32, 32, 42, 255))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 22)
except OSError:
    font = small = ImageFont.load_default()
d.text((30, 24), "fix378  ギルティソーンは剣・16×16", font=font,
       fill=(255, 255, 255))

cells = [("guilty_thorn", "16×16（拡大表示）", 420),
         ("guilty_thorn_held", "持った時も16×16", 320)]
x = 30
for name, label, s in cells:
    im = Image.open(TEX / f"{name}.png").convert("RGBA")
    im2 = im.resize((s, s), Image.NEAREST)
    d.rounded_rectangle([x, 90, x + s, 90 + s], 12, fill=(44, 44, 58, 255))
    sheet.alpha_composite(im2, (x, 90))
    d.text((x, 100 + s), label, font=small, fill=(230, 230, 240))
    x += s + 30

notes = [
    "槍ではなく剣（カテゴリSWORD・片手剣熟練度・二刀流可、攻撃速度-2.4）",
    "説明欄に「製作者：グリセルダ」（ツールチップ／ステイシアの窓）",
    "専用スキル「リヴォーブ・アーツ」は維持。テクスチャ2枚はZIPアップロードが必要",
]
y = 548
for n in notes:
    d.text((30, y), n, font=small, fill=(200, 200, 215))
    y += 28

sheet.convert("RGB").save(ROOT / "preview_fix378_guilty_thorn_sword.png")
print("wrote preview_fix378_guilty_thorn_sword.png")
