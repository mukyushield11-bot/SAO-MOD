#!/usr/bin/env python3
"""fix352 preview: object_eraser_tool restored, greatsword object_eraser removed."""
import json
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent

def read(p):
    return (ROOT / p).read_text()

saop = read("src/main/java/com/example/saomod/ModSaopItems.java")
cats = read("src/main/java/com/example/saomod/WeaponCategories.java")
skills = read("src/main/java/com/example/saomod/ability/SaopSkills.java")
stacia = read("src/main/java/com/example/saomod/client/StaciaScreen.java")
ja = read("src/main/resources/assets/saomod/lang/ja_jp.json")
en = read("src/main/resources/assets/saomod/lang/en_us.json")
tool = read("src/main/java/com/example/saomod/item/ObjectEraserToolItem.java")
recipe = json.loads(read("src/main/resources/data/saomod/recipes/object_eraser.json"))

# tool restored
assert 'ITEMS.register("object_eraser_tool"' in saop
assert "OBJECT_ERASER_TOOL" in saop and "ObjectEraserToolItem" in saop
assert '"object_eraser_tool");' in cats
assert "オブジェクト・イレイザー・ツール" in ja
assert "Object Eraser Tool" in en
assert "extends AbilitySwordItem" in tool
assert "AttackEntityEvent" in tool and "ParticleTypes.FLAME" in tool
# greatsword removed
assert 'weapon("object_eraser"' not in saop
assert '"object_eraser");' not in cats
assert '"item.saomod.object_eraser":' not in ja
assert '"item.saomod.object_eraser":' not in en
# avalanche moved to tool, recipe disabled
assert 'case "object_eraser_tool" -> "AVALANCHE";' in skills
assert 'case "object_eraser" ->' not in skills
assert 'case "object_eraser_tool" ->' in stacia
assert 'case "object_eraser" ->' not in stacia
assert recipe["conditions"] == [{"type": "forge:false"}]
# lang JSON valid
json.loads(ja); json.loads(en)

W, H = 960, 640
img = Image.new("RGB", (W, H), (24, 26, 34))
d = ImageDraw.Draw(img)

def jfont(size):
    import glob
    for p in glob.glob("/usr/share/fonts/**/NotoSansCJK*.ttc", recursive=True) + \
             glob.glob("/usr/share/fonts/**/NotoSansJP*.otf", recursive=True) + \
             ["/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"]:
        try:
            return ImageFont.truetype(p, size)
        except Exception:
            pass
    return ImageFont.load_default()

d.text((32, 28), "fix352 ツール復元＋大剣削除（fix345訂正）",
       font=jfont(30), fill=(240, 240, 245))
rows = [
    ("復元", "object_eraser_tool（クリエイティブ専用ツール）", (110, 220, 140)),
    ("", "登録・言語名・大剣枠ID・本体を復元、炎の刀身／殴って消去", (200, 205, 215)),
    ("", "ソードスキル「アバランシュ」はツール側へ移管", (200, 205, 215)),
    ("削除", "object_eraser（大剣オブジェクト・イレイサー）", (235, 90, 90)),
    ("", "登録・言語名・大剣枠IDを削除、レシピは forge:false で無効化", (200, 205, 215)),
]
y = 110
for tag, text, color in rows:
    if tag:
        d.rounded_rectangle([32, y, 110, y + 36], 8, fill=color)
        d.text((48, y + 5), tag, font=jfont(20), fill=(20, 20, 24))
    d.text((130, y + 5), text, font=jfont(21),
           fill=color if tag else (200, 205, 215))
    y += 56

def paste_icon(name, x, y, size=150):
    p = ROOT / f"src/main/resources/assets/saomod/textures/item/{name}.png"
    if p.exists():
        ic = Image.open(p).convert("RGBA").resize((size, size), Image.NEAREST)
        img.paste(ic, (x, y), ic)
    d.rectangle([x, y, x + size, y + size], outline=(90, 95, 110), width=2)

paste_icon("object_eraser_tool", 130, 410)
paste_icon("object_eraser", 380, 410)
d.line([380, 410, 530, 560], fill=(235, 90, 90), width=8)
d.line([530, 410, 380, 560], fill=(235, 90, 90), width=8)
d.text((130, 575), "ツール: 復元", font=jfont(18), fill=(110, 220, 140))
d.text((380, 575), "大剣: 削除", font=jfont(18), fill=(235, 90, 90))
d.text((600, 575), "ZIP: none", font=jfont(18), fill=(160, 165, 180))

out = ROOT / "preview_fix352_restore_tool_remove_greatsword.png"
img.save(out)
print(out)
