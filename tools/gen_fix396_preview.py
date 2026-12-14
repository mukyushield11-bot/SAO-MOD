#!/usr/bin/env python3
"""fix396プレビュー生成＋配線assert。冪等。
世界樹ダンジョン最上階ボスを妖精王オベイロンに（供給スキンそのまま）。"""
import hashlib
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/com/example/saomod"
char = (JAVA / "entity/SaoCharacterEntity.java").read_text()
entities = (JAVA / "ModEntities.java").read_text()
renderer = (JAVA / "client/SaoCharacterRenderer.java").read_text()
setup = (JAVA / "client/ClientSetup.java").read_text()
tree = (JAVA / "worldtree/WorldTree.java").read_text()
lang = (ROOT / "src/main/resources/assets/saomod/lang/ja_jp.json").read_text()
skin_path = ROOT / "src/main/resources/assets/saomod/textures/entity/oberon.png"

# 配線assert
assert "enum Kind { HEATHCLIFF, YUUKI, OBERON }" in char
assert "case OBERON -> 1200.0" in char and "case OBERON -> 20.0" in char
assert "kind == Kind.OBERON" in char and "重力魔法" in char
assert "妖精王の大剣" in char and "ModItems.SA_CORE" in char
assert "ModSaopItems.GREATSWORD" in char
assert 'registerCharacter("oberon"' in entities and "0.84F, 2.52F" in entities
assert "textures/entity/oberon.png" in renderer and "scale(1.4F" in renderer
assert "ModEntities.OBERON.get()" in setup
assert "ModEntities.OBERON.get().create(level)" in tree
assert "妖精王オベイロン》が出現した" in tree
assert "bossForFloor(3)" not in tree, "old guardian spawn removed"
assert "e.discard()" in tree, "existing-world old guardian replaced"
assert '"entity.saomod.oberon": "妖精王オベイロン"' in lang
# 供給スキン改変なし (Oberon.png と同一md5)
assert hashlib.md5(skin_path.read_bytes()).hexdigest() == \
    "a1518422d6c9690d5eed55bcf3177b00", "supplied skin unmodified"
skin = Image.open(skin_path).convert("RGBA")
assert skin.size == (64, 64)

W, H = 1080, 640
sheet = Image.new("RGB", (W, H), (22, 30, 26))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    mid = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 23)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((36, 26), "fix396 世界樹最上階ボス：妖精王オベイロン",
       font=font, fill=(190, 235, 190))

# 左: ボス部屋の模式背景 + スキン正面組み立て
d.rounded_rectangle([36, 90, 470, 560], 18, fill=(38, 52, 44),
                    outline=(120, 170, 130), width=3)
for i in range(7):  # 幹の壁の縦筋
    x = 70 + i * 62
    d.line([(x, 100), (x - 24, 550)], fill=(52, 70, 58), width=10)
d.ellipse([90, 470, 420, 545], fill=(58, 78, 62))  # 床
d.text((60, 104), "ボス部屋（頂上+120）", font=small, fill=(200, 225, 200))


def face(box, scale):
    part = skin.crop(box)
    return part.resize((part.width * scale, part.height * scale),
                       Image.NEAREST)


S = 11
cx, top = 253, 150
parts = [
    # (box, x_off_px, y_off_px) スキン正面 + オーバーレイ
    ((44, 20, 48, 32), -8, 8),    # 右腕
    ((36, 52, 40, 64), 4, 8),     # 左腕
    ((4, 20, 8, 32), -4, 20),     # 右脚
    ((20, 52, 24, 64), 0, 20),    # 左脚
    ((20, 20, 28, 32), -4, 8),    # 胴
    ((8, 8, 16, 16), -4, 0),      # 頭
    ((44, 36, 48, 48), -8, 8),    # 右腕オーバーレイ
    ((52, 52, 56, 64), 4, 8),     # 左腕オーバーレイ
    ((4, 36, 8, 48), -4, 20),     # 右脚オーバーレイ
    ((4, 52, 8, 64), 0, 20),      # 左脚オーバーレイ
    ((20, 36, 28, 48), -4, 8),    # 胴オーバーレイ
    ((40, 8, 48, 16), -4, 0),     # 頭オーバーレイ
]
for box, ox, oy in parts:
    img = face(box, S)
    sheet.paste(img, (cx + ox * S, top + oy * S), img)
# 大剣（模式）
d.line([(cx - 95, top + 150), (cx - 150, top + 330)],
       fill=(200, 205, 215), width=13)
d.line([(cx - 95, top + 150), (cx - 150, top + 330)],
       fill=(240, 245, 250), width=5)
d.line([(cx - 118, top + 128), (cx - 72, top + 172)],
       fill=(216, 200, 106), width=8)
d.text((150, 512), "妖精王オベイロン（1.4倍）", font=mid,
       fill=(255, 240, 190))

# 右: 仕様
lines = [
    ("旧ボス《千枝の老王オルム》→ オベイロン", (255, 210, 150)),
    ("供給スキン Oberon.png そのまま使用", None),
    ("敵対ボス：入室すると出現、常時プレイヤーを狙う", None),
    ("HP1200 / 攻撃20 / 防御10（仮）", None),
    ("大剣を構える（ドロップなし）", None),
    ("", None),
    ("《重力魔法》周囲16mを引き寄せ＋鈍足＋6ダメージ", (190, 220, 255)),
    ("《妖精王の大剣》踏み込んで24ダメージ＋吹き飛ばし", (190, 220, 255)),
    ("交互に使用、HP半分以下で間隔短縮", None),
    ("", None),
    ("倒すとSAコアをドロップ、20分後に再出現", None),
    ("既存ワールドの旧オルムは入室時に差し替え", None),
    ("スポーンエッグ追加（クリエイティブ確認用）", None),
]
y = 110
for text, col in lines:
    if text:
        d.text((510, y), text, font=small, fill=col or (225, 235, 225))
    y += 34
d.text((510, 580), "数値は仮。テクスチャZIP 1枚（oberon.png）",
       font=small, fill=(170, 200, 170))

out = ROOT / "preview_fix396_oberon.png"
sheet.save(out)
print(out, hashlib.md5(out.read_bytes()).hexdigest())
