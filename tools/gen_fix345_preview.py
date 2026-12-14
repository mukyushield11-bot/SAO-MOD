#!/usr/bin/env python3
"""fix345 preview: object_eraser_tool removed, object_eraser kept."""
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent

def read(p):
    return (ROOT / p).read_text()

saop = read("src/main/java/com/example/saomod/ModSaopItems.java")
cats = read("src/main/java/com/example/saomod/WeaponCategories.java")
ja = read("src/main/resources/assets/saomod/lang/ja_jp.json")
en = read("src/main/resources/assets/saomod/lang/en_us.json")
tool = read("src/main/java/com/example/saomod/item/ObjectEraserToolItem.java")

# wiring asserts
assert "object_eraser_tool" not in saop and "OBJECT_ERASER_TOOL" not in saop
assert "ObjectEraserToolItem" not in saop
assert "object_eraser_tool" not in cats
assert "object_eraser_tool" not in ja and "object_eraser_tool" not in en
assert "プレースホルダ" in tool and "extends" not in tool
# greatsword kept
assert 'weapon("object_eraser", "GREATSWORD"' in saop
assert '"object_eraser");' in cats
assert "オブジェクト・イレイサー\"" in ja

W, H = 960, 640
img = Image.new("RGB", (W, H), (24, 26, 34))
d = ImageDraw.Draw(img)
def font(size):
    for p in ["/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
              "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"]:
        try:
            return ImageFont.truetype(p, size)
        except Exception:
            pass
    return ImageFont.load_default()

# try CJK font for Japanese
def jfont(size):
    import glob
    for p in glob.glob("/usr/share/fonts/**/NotoSansCJK*.ttc", recursive=True) + \
             glob.glob("/usr/share/fonts/**/NotoSansJP*.otf", recursive=True):
        try:
            return ImageFont.truetype(p, size)
        except Exception:
            pass
    return font(size)

d.text((32, 28), "fix345 オブジェクト・イレイザー・ツール削除", font=jfont(30), fill=(240, 240, 245))
rows = [
    ("削除", "object_eraser_tool（クリエイティブ専用ツール）", (235, 90, 90)),
    ("", "登録・言語名・大剣枠IDを削除、クリエイティブタブから消える", (200, 205, 215)),
    ("", "ObjectEraserToolItem.java はプレースホルダ残置（ファイル削除不可）", (200, 205, 215)),
    ("残す", "object_eraser（大剣オブジェクト・イレイサー）", (110, 220, 140)),
    ("", "アバランシュ・レシピ・大剣枠は従来通り", (200, 205, 215)),
]
y = 110
for tag, text, color in rows:
    if tag:
        d.rounded_rectangle([32, y, 110, y + 36], 8, fill=color)
        d.text((48, y + 5), tag, font=jfont(20), fill=(20, 20, 24))
    d.text((130, y + 5), text, font=jfont(21), fill=color if tag else (200, 205, 215))
    y += 56

# icons: tool crossed out, greatsword kept
def paste_icon(name, x, y, size=150):
    p = ROOT / f"src/main/resources/assets/saomod/textures/item/{name}.png"
    if p.exists():
        ic = Image.open(p).convert("RGBA").resize((size, size), Image.NEAREST)
        img.paste(ic, (x, y), ic)
    d.rectangle([x, y, x + size, y + size], outline=(90, 95, 110), width=2)

paste_icon("object_eraser_tool", 130, 410)
d.line([130, 410, 280, 560], fill=(235, 90, 90), width=8)
d.line([280, 410, 130, 560], fill=(235, 90, 90), width=8)
paste_icon("object_eraser", 380, 410)
d.text((130, 575), "ツール: 削除", font=jfont(18), fill=(235, 90, 90))
d.text((380, 575), "大剣: 残す", font=jfont(18), fill=(110, 220, 140))
d.text((600, 575), "ZIP: none", font=jfont(18), fill=(160, 165, 180))

out = ROOT / "preview_fix345_remove_object_eraser_tool.png"
img.save(out)
print(out)
