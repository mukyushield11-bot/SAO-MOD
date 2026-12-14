#!/usr/bin/env python3
"""fix401プレビュー生成＋配線assert。冪等。
実績《ID ヒースクリフ》: 世界樹最上階の妖精王オベイロンを
倒した本人だけが解除する。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ST = (ROOT / "src/main/java/com/example/saomod/ability/SkillTree.java").read_text()

# 実績定義
assert 'ID_HEATHCLIFF("id_heathcliff", "ID ヒースクリフ",' in ST
assert '"オベイロンを倒す")' in ST
# オベイロン撃破で付与（キャラクター実体の分岐内）
assert "SaoCharacterEntity.Kind.OBERON" in ST
assert "grantAchievement(killer, Achievement.ID_HEATHCLIFF)" in ST
# 既存実績は不変
for name in ("HEATHCLIFF_DEFEATED", "YUUKI_DEFEATED", "THE_END", "CHECK_SIX"):
    assert f"Achievement.{name}" in ST

W, H = 1080, 640
sheet = Image.new("RGB", (W, H), (24, 28, 38))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 32)
    mid = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 24)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 21)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((36, 28), "fix401 実績《ID ヒースクリフ》", font=font, fill=(255, 220, 130))
d.text((36, 78), "世界樹最上階の妖精王オベイロンを倒すと解除（倒した本人だけ）",
       font=small, fill=(200, 208, 225))

# オベイロン（供給スキンの正面を切り出して拡大、改変なし）
skin = Image.open(ROOT / "src/main/resources/assets/saomod/textures/entity/oberon.png").convert("RGBA")
parts = [  # (crop box, dest x, dest y, scale)
    ((8, 8, 16, 16), 150, 150, 14),      # 頭
    ((20, 20, 28, 32), 150, 262, 14),    # 胴
    ((44, 20, 48, 32), 94, 262, 14),     # 右腕
    ((36, 52, 40, 64), 206, 262, 14),    # 左腕
    ((4, 20, 8, 32), 150, 430, 14),      # 右脚
    ((20, 52, 24, 64), 206, 430, 14),    # 左脚
]
for box, x, y, s in parts:
    part = skin.crop(box)
    part = part.resize((part.width * s, part.height * s), Image.NEAREST)
    sheet.paste(part, (x, y), part)
d.text((110, 590), "妖精王オベイロン", font=mid, fill=(220, 228, 245))

# 虹色ログの再現
x0, y0 = 420, 210
d.rounded_rectangle([x0, y0, 1030, y0 + 190], 14, fill=(12, 14, 22),
                    outline=(90, 200, 220), width=2)
d.text((x0 + 24, y0 + 24), "[SYSTEM]", font=mid, fill=(90, 220, 235))
d.text((x0 + 24, y0 + 66), "○○ が実績", font=mid, fill=(235, 238, 245))
rainbow = [(255, 90, 90), (255, 170, 60), (255, 230, 90), (120, 230, 120),
           (90, 200, 255), (170, 130, 255), (255, 120, 200)]
title = "《ID ヒースクリフ》"
tx = x0 + 24
for i, ch in enumerate(title):
    d.text((tx, y0 + 108), ch, font=font, fill=rainbow[i % len(rainbow)])
    tx += d.textlength(ch, font=font)
d.text((x0 + 24, y0 + 152), "を解除しました！", font=mid, fill=(235, 238, 245))

notes = [
    "・条件：オベイロンを倒す（ドロップは従来通り）",
    "・倒した本人だけ解除。環境死・他MOBの撃破では解除しない",
    "・虹色[SYSTEM]ログ＋音＋粒子、死亡保持、初回だけログ",
    "・プロトコル変更なし、ZIP不要",
]
for i, note in enumerate(notes):
    d.text((420, 450 + i * 38), note, font=small, fill=(200, 208, 225))

out = ROOT / "preview_fix401_id_heathcliff.png"
sheet.save(out)
print(out)
