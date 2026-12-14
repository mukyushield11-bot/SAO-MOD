#!/usr/bin/env python3
"""fix393プレビュー生成＋配線assert。冪等。
剣で切ったときの赤い斬撃・飛沫エフェクト（参考画像のSAO風）。"""
import random
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SRC = (ROOT / "src/main/java/com/example/saomod/fx/SlashHitEffect.java").read_text()

# 配線assert
assert "LivingDamageEvent" in SRC, "real damage only (shield block excluded)"
assert "EventPriority.LOWEST" in SRC
assert "DualWield.isSwordLike" in SRC, "sword-like weapons only"
assert "getDirectEntity() != attacker" in SRC, "projectiles/guns excluded"
assert "MAX_RANGE_SQR = 6.0 * 6.0" in SRC, "nearby hits only"
assert "SLASH_CORE" in SRC and "SHARD_DARK" in SRC and "DROP_PALE" in SRC
assert "killingBlow" in SRC and "intensity" in SRC
assert "@Mod.EventBusSubscriber" in SRC

W, H = 1080, 640
sheet = Image.new("RGB", (W, H), (26, 24, 34))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    mid = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 23)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((36, 26), "fix393 剣で切ったときの赤い斬撃エフェクト", font=font, fill=(255, 150, 140))

# 左: 敵シルエット＋赤い斬撃線・破片の模式図（決定的乱数）
random.seed(393)
cx, cy = 300, 360
# 体
d.rounded_rectangle([cx - 70, cy - 190, cx + 70, cy + 40], 18, fill=(70, 62, 78))
d.rounded_rectangle([cx - 48, cy - 268, cx + 48, cy - 178], 14, fill=(88, 78, 92))
d.rectangle([cx - 62, cy + 40, cx - 14, cy + 190], fill=(58, 52, 68))
d.rectangle([cx + 14, cy + 40, cx + 62, cy + 190], fill=(58, 52, 68))
d.rectangle([cx - 118, cy - 180, cx - 74, cy + 30], fill=(64, 57, 72))
d.rectangle([cx + 74, cy - 180, cx + 118, cy + 30], fill=(64, 57, 72))
# 破片（暗赤の塊）
for _ in range(90):
    x = cx + random.gauss(0, 95)
    y = cy - 80 + random.gauss(0, 105)
    r = random.uniform(4, 17)
    col = random.choice([(122, 5, 13), (176, 10, 18), (209, 13, 18), (255, 70, 60)])
    d.polygon([(x - r, y), (x, y - r * 0.8), (x + r, y + r * 0.3), (x + r * 0.2, y + r)],
              fill=col)
# 斬撃線（斜めの明るい赤）
for wdt, col in [(16, (160, 8, 14)), (9, (235, 28, 24)), (4, (255, 110, 95))]:
    d.line([(cx - 150, cy - 190), (cx + 155, cy + 30)], fill=col, width=wdt)
# 垂れる飛沫
for _ in range(26):
    f = random.uniform(-0.5, 0.5)
    x = cx + f * 280
    y = cy - 80 + f * 200 + random.uniform(10, 90)
    r = random.uniform(2.5, 6)
    d.ellipse([x - r, y - r, x + r, y + r],
              fill=random.choice([(122, 5, 13), (255, 97, 87)]))
d.text((cx - 150, cy + 215), "胴体の斜め斬撃線＋暗赤の破片・飛沫", font=small, fill=(200, 205, 220))

lines = [
    ("出る", (140, 230, 160), [
        "剣・刀・レイピア・短剣・曲刀・大剣・光剣",
        "通常攻撃／二刀流／ソードスキル（近距離）共通",
        "剣を持つMOB（ユウキ等）の斬撃でも出る",
        "大ダメージ・トドメほど破片が多く派手",
        "斬撃線の向きは毎回ランダム",
    ]),
    ("出ない", (150, 190, 255), [
        "銃・弓・投擲・鞭・斧・ハンマー・槍・鎌",
        "盾で完全に防がれた／無効化された攻撃",
        "攻撃者から6mより遠い範囲ダメージ",
        "防具スタンド・透明化中の対象",
    ]),
]
y = 100
for title, color, rows in lines:
    x0 = 560
    d.rounded_rectangle([x0, y, W - 36, y + 52 + len(rows) * 33], 14,
                        fill=(40, 42, 56), outline=color, width=2)
    d.text((x0 + 24, y + 14), title, font=mid, fill=color)
    for i, line in enumerate(rows):
        d.text((x0 + 24, y + 56 + i * 33), line, font=small, fill=(235, 238, 245))
    y += 76 + len(rows) * 33
d.text((560, y + 4), "全員に見える。威力・判定・プロトコル変更なし",
       font=small, fill=(180, 188, 205))

out = ROOT / "preview_fix393_slash_hit_effect.png"
sheet.save(out)
print(out)
