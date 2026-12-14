#!/usr/bin/env python3
"""fix381プレビュー生成＋配線assert。冪等。
ユウキ／ヒースクリフがソードスキルを使ってくる＋強化。
ヒースクリフは心意状態でなければ倒せない。"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ENTITY = (ROOT / "src/main/java/com/example/saomod/entity/"
          "SaoCharacterEntity.java").read_text()
ENTITIES = (ROOT / "src/main/java/com/example/saomod/ModEntities.java").read_text()
ABILITY = (ROOT / "src/main/java/com/example/saomod/ability/"
           "AbilityManager.java").read_text()

# 配線assert
assert "attributes(600.0, 22.0, 0.32, 16.0, 8.0, 0.8)" in ENTITIES
assert "attributes(400.0, 18.0, 0.46, 6.0, 2.0, 0.4)" in ENTITIES
assert "ROSARIO_TICKS" in ENTITY and "マザーズ・ロザリオ" in ENTITY
assert "ヴォーパルストライク" in ENTITY and "神聖剣" in ENTITY
assert "counterStanceTicks" in ENTITY
assert "isIncarnationActive" in ENTITY and "isIncarnationActive" in ABILITY
assert "心意状態でなければ倒せない" in ENTITY
assert "getHealth() - 1.0F" in ENTITY

W, H = 980, 660
sheet = Image.new("RGB", (W, H), (32, 32, 42))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    mid = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 24)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 21)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((30, 24), "fix381  ユウキ／ヒースクリフ強化", font=font,
       fill=(255, 255, 255))

# ユウキ card
d.rounded_rectangle([30, 90, 470, 400], 12, fill=(52, 40, 68))
d.text((55, 110), "ユウキ", font=mid, fill=(220, 180, 255))
lines = [
    "HP 150 → 400 / 攻撃 10 → 18",
    "速度 0.36 → 0.46（足が速い）",
    "防御 4 → 6",
    "",
    "ソードスキル《マザーズ・ロザリオ》",
    "高速3突き→溜めて重い一撃",
    "→横ステップ6突き→跳躍の一突き",
    "11連撃・クールダウン14秒",
]
y = 155
for line in lines:
    d.text((55, y), line, font=small, fill=(235, 225, 245))
    y += 30

# ヒースクリフ card
d.rounded_rectangle([510, 90, 950, 400], 12, fill=(68, 52, 40))
d.text((535, 110), "ヒースクリフ", font=mid, fill=(255, 215, 160))
lines = [
    "HP 200 → 600 / 攻撃 12 → 22",
    "防御 8 → 16（タフネス8）",
    "ノックバック耐性 0.8",
    "",
    "《神聖剣》カウンター状態6秒",
    "正面の攻撃を無効化して反撃",
    "《ヴォーパルストライク》",
    "間合いから斬り込む重い一撃",
]
y = 155
for line in lines:
    d.text((535, y), line, font=small, fill=(245, 235, 220))
    y += 30

d.rounded_rectangle([30, 425, 950, 560], 12, fill=(70, 36, 36))
d.text((55, 445), "ヒースクリフは心意状態じゃないと殺せない", font=mid,
       fill=(255, 190, 190))
notes = [
    "致命傷はHP1で止まる（案内表示あり）",
    "心意（段階1以上）のプレイヤーのトドメでのみ倒せる",
    "数値は仮。既存個体にも新ステータス反映（HP割合維持）",
]
y = 490
for line in notes:
    d.text((55, y), "・" + line, font=small, fill=(245, 225, 225))
    y += 28

d.text((30, 585), "javac: 全153ファイル成功（並行作業中のworldtree除く） / ZIP不要",
       font=small, fill=(190, 205, 190))

out = ROOT / "preview_fix381_yuuki_heathcliff.png"
sheet.save(out)
print("OK", out)
