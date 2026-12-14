#!/usr/bin/env python3
"""fix402プレビュー生成＋配線assert。冪等。
オベイロン調整: 攻撃・HP・防御が強く、素早さは遅い。
心意状態でないと倒せず、倒すとエクスキャリバー入手。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
J = ROOT / "src/main/java/com/example/saomod"
ent = (J / "entity/SaoCharacterEntity.java").read_text()
mod = (J / "ModEntities.java").read_text()

# ステータス（applyStatsと属性登録の両方）
for token in ("case OBERON -> 1600.0;", "case OBERON -> 28.0;",
              "case OBERON -> 0.24;", "case OBERON -> 18.0;",
              "case OBERON -> 8.0;"):
    assert token in ent, token
assert "attributes(1600.0, 28.0, 0.24, 18.0, 8.0, 1.0)" in mod
# 技ダメージも攻撃力に合わせて強化
assert "mobAttack(this), 10.0F" in ent
assert "mobAttack(this), 32.0F" in ent
# 心意状態でないと倒せない（ヒースクリフと共通ガード）
assert "(kind == Kind.HEATHCLIFF || kind == Kind.OBERON)" in ent
assert "AbilityManager.isIncarnationActive(player)" in ent
assert '"オベイロン" : "ヒースクリフ"' in ent
assert "は心意状態でなければ倒せない" in ent
# 倒すとエクスキャリバー入手（装備＋ドロップ）
assert ent.count("ModSaopItems.EXCALIBUR.get()") == 2

W, H = 1180, 640
sheet = Image.new("RGB", (W, H), (24, 28, 38))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 32)
    mid = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 24)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 21)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((36, 28), "fix402 オベイロン調整", font=font, fill=(255, 220, 130))
d.text((36, 78), "攻撃・HP・防御が強い／素早さは遅い／心意状態でないと倒せない",
       font=small, fill=(200, 208, 225))

skin = Image.open(ROOT / "src/main/resources/assets/saomod/textures/entity/oberon.png").convert("RGBA")
parts = [((8, 8, 16, 16), 150, 150, 14), ((20, 20, 28, 32), 150, 262, 14),
         ((44, 20, 48, 32), 94, 262, 14), ((36, 52, 40, 64), 206, 262, 14),
         ((4, 20, 8, 32), 150, 430, 14), ((20, 52, 24, 64), 206, 430, 14)]
for box, x, y, s in parts:
    part = skin.crop(box).resize(((box[2]-box[0])*s, (box[3]-box[1])*s), Image.NEAREST)
    sheet.paste(part, (x, y), part)
d.text((110, 590), "妖精王オベイロン", font=mid, fill=(220, 228, 245))

rows = [
    ("HP", "1200 → 1600", 1.0), ("攻撃", "20 → 28", 0.95),
    ("防御", "10 → 18（タフネス8）", 0.9), ("素早さ", "0.38 → 0.24（遅い）", 0.3),
]
y = 170
for label, value, ratio in rows:
    d.text((420, y), label, font=mid, fill=(235, 238, 245))
    d.rounded_rectangle([540, y + 4, 900, y + 28], 6, fill=(50, 56, 72))
    d.rounded_rectangle([540, y + 4, 540 + int(360 * ratio), y + 28], 6,
                        fill=(255, 170, 60) if ratio > 0.5 else (90, 200, 255))
    d.text((420, y + 36), value, font=small, fill=(200, 208, 225))
    y += 86

notes = [
    "・《重力魔法》10ダメージ／《エクスキャリバー》32ダメージ",
    "・致命傷はHP1で止まる：心意状態のトドメでのみ倒せる",
    "・倒すとエクスキャリバー＋SAコアをドロップ",
    "・数値は仮。プロトコル変更なし、ZIP不要",
]
for i, note in enumerate(notes):
    d.text((420, 520 + i * 30), note, font=small, fill=(200, 208, 225))

out = ROOT / "preview_fix402_oberon.png"
sheet.save(out)
print(out)
