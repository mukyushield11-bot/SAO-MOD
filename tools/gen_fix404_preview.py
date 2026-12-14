#!/usr/bin/env python3
"""fix404プレビュー生成＋配線assert。冪等。
ヒースクリフの心意ガード訂正: HP1でなくHP半分+1で止まる
(黄色ゲージにならないよう半分より少し上)。オベイロンはHP1のまま。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ent = (ROOT / "src/main/java/com/example/saomod/entity/"
       "SaoCharacterEntity.java").read_text()

# 下限: ヒースクリフ=最大HPの半分+1、オベイロン=1
assert "getMaxHealth() * 0.5F + 1.0F : 1.0F" in ent
assert "kind == Kind.HEATHCLIFF" in ent
# 心意でない攻撃は下限から下へ削れない(スケール/完全ブロック)
assert "afterArmor >= getHealth() - floor" in ent
assert "amount *= (getHealth() - floor) / afterArmor;" in ent
assert "getHealth() <= floor + 0.01F" in ent
# 旧HP1固定の式が残っていない
assert "(getHealth() - 1.0F) / afterArmor" not in ent
# 心意/クリエイティブ//kill例外は維持
assert "AbilityManager.isIncarnationActive(player)" in ent
assert "BYPASSES_INVULNERABILITY" in ent
# 案内文
assert "ヒースクリフは心意状態でなければHP半分以下に削れない" in ent
assert "オベイロンは心意状態でなければ倒せない" in ent

W, H = 1180, 600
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

d.text((36, 28), "fix404 ヒースクリフ心意ガード訂正",
       font=font, fill=(255, 220, 130))
d.text((36, 78), "HP1ではなくHP半分で止まる（黄色ゲージにならない）",
       font=small, fill=(200, 208, 225))


def hp_bar(y, label, ratio, color, note):
    d.text((60, y), label, font=mid, fill=(235, 238, 245))
    x0, x1 = 60, 820
    d.rounded_rectangle([x0, y + 42, x1, y + 78], 8, fill=(50, 56, 72))
    d.rounded_rectangle([x0, y + 42, x0 + int((x1 - x0) * ratio), y + 78],
                        8, fill=color)
    # 半分の位置に線
    mx = x0 + (x1 - x0) // 2
    d.line([mx, y + 34, mx, y + 86], fill=(255, 255, 255), width=3)
    d.text((mx - 30, y + 92), "半分", font=small, fill=(200, 208, 225))
    d.text((850, y + 42), note, font=small, fill=(200, 208, 225))


# 旧: HP1まで削れて真っ赤
hp_bar(140, "旧（fix381）", 1 / 600, (230, 60, 50), "HP 1 / 600")
# 新: 半分+1で止まり緑のまま
hp_bar(300, "新（fix404）", 301 / 600, (90, 220, 90), "HP 301 / 600")

notes = [
    "・心意でない攻撃ではHP半分+1から下へ削れない（案内表示）",
    "・心意状態の攻撃なら半分以下も削れて倒せる",
    "・オベイロンは従来通りHP1で止まる。プロトコル変更なし、ZIP不要",
]
for i, note in enumerate(notes):
    d.text((60, 490 + i * 34), note, font=small, fill=(200, 208, 225))

out = ROOT / "preview_fix404_heathcliff_half_hp.png"
sheet.save(out)
print(out)
