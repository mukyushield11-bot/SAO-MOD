#!/usr/bin/env python3
"""fix407プレビュー生成＋配線assert。冪等。
ギルティソーンもユニークアイテムに（エリュシデータは従来通り）。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
java = ROOT / "src/main/java/com/example/saomod"
wc = (java / "WeaponCategories.java").read_text()
tabs = (java / "ModCreativeTabs.java").read_text()
skill = (java / "ability/SkillTree.java").read_text()
stacia = (java / "client/StaciaScreen.java").read_text()
glow = (java / "client/SwordGlowRenderer.java").read_text()
inv = (java / "client/InventoryGlow.java").read_text()

# ユニーク分類: エリュシデータ(従来) + ギルティソーン(fix407) 含む9種
unique_block = wc[wc.index("UNIQUE_ITEM_IDS"):wc.index("SHINKI_NO_GLOW_IDS")]
for item in ["elucidator", "dark_repulser", "lambent_light",
             "sweep_saber", "liberator_sword", "macuahuitl",
             "variable_sickle", "excalibur", "guilty_thorn"]:
    assert f'"{item}"' in unique_block, item
assert unique_block.count('"') // 2 == 9

# クリエイティブ武器タブのユニーク枠に明示（下の走査で除外されるため）
assert "output.accept(ModSaopItems.GUILTY_THORN.get());" in tabs
assert "output.accept(ModSaopItems.EXCALIBUR.get());" in tabs
assert "output.accept(ModSaopItems.ELUCIDATOR.get());" in tabs

# 熟練度は片手剣へ割り振り直し
assert '"guilty_thorn" ->' in skill
assert '"elucidator", "dark_repulser", "macuahuitl",' in skill

# ステイシアの窓: ユニーク説明に製作者と専用技
assert 'case "guilty_thorn" ->' in stacia
assert "製作者：グリセルダ" in stacia
assert "リヴォーブ・アーツ" in stacia

# 発光: 暗赤色 + ユニーク連動（インベントリ脈動・刀身テクスチャ保持）
assert 'Map.entry("guilty_thorn", 0xC72C4A)' in glow
assert "WeaponCategories.isUniqueItem(stack)" in glow
assert "WeaponCategories.isUniqueItem(stack)" in inv

W, H = 1180, 560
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

d.text((36, 28), "fix407 ギルティソーンもユニークアイテムに",
       font=font, fill=(255, 220, 130))
d.text((36, 78), "エリュシデータは従来通りユニーク。ユニークは全9種に",
       font=small, fill=(200, 208, 225))

tex = ROOT / "src/main/resources/assets/saomod/textures/item"
for i, (name, label) in enumerate([
        ("guilty_thorn", "ギルティソーン（新規ユニーク）"),
        ("elucidator", "エリュシデータ（従来通り）")]):
    icon = Image.open(tex / f"{name}.png").convert("RGBA")
    icon = icon.resize((220, 220), Image.NEAREST)
    x = 60 + i * 300
    d.rounded_rectangle([x, 140, x + 260, 400], 12, fill=(40, 46, 62),
                        outline=(255, 201, 62), width=3)
    sheet.paste(icon, (x + 20, 160), icon)
    d.text((x, 414), label, font=mid, fill=(235, 238, 245))
    d.text((x, 448), "ユニークアイテム", font=small, fill=(255, 201, 62))

notes = [
    "・金色「ユニークアイテム」表示（説明欄／ステイシア）",
    "・UNIQUE・クラス36、インベントリ脈動発光（暗赤）",
    "・武器タブのユニーク枠に並ぶ",
    "・熟練度は片手剣、技・製作者表示は不変",
    "・プロトコル変更なし、ZIP不要",
]
for i, note in enumerate(notes):
    d.text((700, 170 + i * 44), note, font=small, fill=(200, 208, 225))

out = ROOT / "preview_fix407_guilty_thorn_unique.png"
sheet.save(out)
print(out)
