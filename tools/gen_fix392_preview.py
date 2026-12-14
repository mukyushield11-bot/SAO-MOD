#!/usr/bin/env python3
"""fix392プレビュー生成＋配線assert。冪等。
回転の動きは上位のソードスキル（スターバーストストリームとか）だけに。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
AM = (ROOT / "src/main/java/com/example/saomod/ability/AbilityManager.java").read_text()

# 配線assert
assert "private static final int UPPER_SKILL_MIN_HITS = 8;" in AM
# 単発技: 斬撃弧のみ、宙返りパケットなし
flourish = AM.split("private static void skillFlourish")[1].split("comboSlashArc")[0]
assert "new ModNetwork.StarburstSpinPacket" not in flourish, "single-hit must not rotate"
assert "setDeltaMovement" not in flourish, "single-hit must not leap"
# 連撃回転: 8連未満は即return、8連以上は3打目宙返り+中盤ターン
spin = AM.split("private static void maybeComboSpin")[1].split("tickComboSpin")[0]
assert "combo.totalHits < UPPER_SKILL_MIN_HITS" in spin
assert "hitIndex == 1" in spin and "combo.totalHits / 2 - 1" in spin
assert "ComboStyle.MOTHERS_ROSARIO" in spin
# 発光時間の+24も上位のみ
assert "hits >= UPPER_SKILL_MIN_HITS ? 24 : 0" in AM
# 足運び・斬撃弧・最終打は全連撃に残る
assert "comboFootwork(player, target, hitIndex" in AM
assert "comboSlashArc(player, target, hitIndex" in AM
# 専用回転（スターバースト/光剣回転突入/光剣+ピストル）は不変
assert AM.count("new ModNetwork.StarburstSpinPacket") >= 3

W, H = 1080, 640
sheet = Image.new("RGB", (W, H), (28, 30, 40))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    mid = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 23)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((36, 28), "fix392 回転は上位ソードスキルだけ", font=font, fill=(255, 220, 130))
rows = [
    ("回転する（上位）", (140, 230, 160), [
        "スターバーストストリーム 16連（専用・従来通り）",
        "マザーズ・ロザリオ 11連（専用跳躍・従来通り）",
        "8連以上: スター・スプラッシュ / ハウリング・オクターブ",
        "        ノヴァ・アセンション10 / ジ・イクリプス27 など",
        "  → 3打目へ宙返り＋中盤で水平ターン",
    ]),
    ("回転しない（下位・中位）", (150, 190, 255), [
        "単発技: ソニックリープ / ヴォーパル / リニアー / 刀・槍・大剣など",
        "  → 宙返りなし。大きな斬撃弧＋発光だけ",
        "2〜7連: バーチカル・アーク2 / シャープネイル3 / スクエア4",
        "        ニュートロン5 / ラピッドバイト5 など",
        "  → 周回足運び＋斬撃弧＋最終打吹き飛ばしは残る",
    ]),
]
y = 100
for title, color, lines in rows:
    d.rounded_rectangle([36, y, W - 36, y + 52 + len(lines) * 34], 14,
                        fill=(40, 44, 58), outline=color, width=2)
    d.text((60, y + 14), title, font=mid, fill=color)
    for i, line in enumerate(lines):
        d.text((60, y + 56 + i * 34), line, font=small, fill=(235, 238, 245))
    y += 76 + len(lines) * 34
d.text((36, y + 6), "光剣回転突入・光剣+ピストル・ローリングは技の個性として従来通り。威力/CD/判定・プロトコル変更なし",
       font=small, fill=(180, 188, 205))
out = ROOT / "preview_fix392_upper_skill_spin.png"
sheet.save(out)
print(out)
