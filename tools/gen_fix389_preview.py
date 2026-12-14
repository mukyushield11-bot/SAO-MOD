#!/usr/bin/env python3
"""fix389プレビュー生成＋配線assert。冪等。
他のソードスキルもスターバーストストリームくらい動きをかっこよく。"""
import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
AM = (ROOT / "src/main/java/com/example/saomod/ability/AbilityManager.java").read_text()

# 配線assert
assert "fix389/fix392: single-hit melee skills" in AM  # fix392で回転は上位のみに
assert "skillFlourish(player, lunge, requireDualWield)" in AM
assert "skillFlourish(p, true, requireDualWield)" in AM
# 単発: 遠距離/防御・スターバースト・コンボ開始・光剣ダイブは除外
assert "if (!lunge || requireDualWield" in AM
assert "LIGHTBLADE_SPIN_DIVES.containsKey" in AM
# コンボ回転: fix392で上位(8連以上)のみ=宙返り→中盤ターン、ロザリオ除外
assert "combo.totalHits < UPPER_SKILL_MIN_HITS" in AM
assert "hitIndex == combo.totalHits / 2 - 1" in AM
assert "combo.style == ComboStyle.MOTHERS_ROSARIO" in AM
assert "tickComboSpin(player, target, combo, now)" in AM
# 足運び・斬撃弧・最終打ノックバック
assert "comboFootwork(player, target, hitIndex" in AM
assert "comboSlashArc(player, target, hitIndex" in AM
assert "isBoss(target) ? 0.2 : 0.55" in AM
# 既存スピンパケット再利用=プロトコル変更なし
assert AM.count("new ModNetwork.StarburstSpinPacket") >= 4

W, H = 1080, 680
sheet = Image.new("RGB", (W, H), (28, 30, 40))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    mid = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 23)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((30, 22), "fix389  他のソードスキルもスターバースト級の動きに",
       font=font, fill=(255, 255, 255))


def stick(cx, cy, flip=0.0, sword=(120, 230, 220)):
    """flip: 0..1 宙返り角度。簡易スティックマン＋剣。"""
    a = flip * math.pi * 2
    ca, sa = math.cos(a), math.sin(a)
    def rot(x, y):
        return (cx + x * ca - y * sa, cy + x * sa + y * ca)
    head = rot(0, -52)
    hip = rot(0, 0)
    d.line([head, hip], fill=(235, 235, 240), width=6)
    d.ellipse([head[0] - 13, head[1] - 13, head[0] + 13, head[1] + 13],
              outline=(235, 235, 240), width=5)
    for sx, sy in ((-26, 48), (30, 42)):
        d.line([hip, rot(sx, sy)], fill=(235, 235, 240), width=6)
    hand = rot(34, -34)
    d.line([rot(0, -38), hand], fill=(235, 235, 240), width=6)
    tip = rot(96, -78)
    d.line([hand, tip], fill=sword, width=7)
    d.line([rot(0, -38), rot(-30, -8)], fill=(235, 235, 240), width=6)


def arc(cx, cy, r, a0, a1, color):
    pts = [(cx + r * math.cos(math.radians(t)),
            cy + r * math.sin(math.radians(t)))
           for t in range(a0, a1 + 1, 4)]
    d.line(pts, fill=color, width=6)


# 左: 単発技の宙返り斬り
d.rounded_rectangle([30, 85, 350, 470], 12, fill=(40, 48, 64))
d.text((52, 102), "単発技（近接）", font=mid, fill=(170, 225, 255))
for i, f in enumerate((0.0, 0.3, 0.62)):
    stick(105 + i * 88, 265 - int(math.sin(f * math.pi) * 55), f)
arc(190, 250, 118, -160, -15, (120, 230, 220))
for i, line in enumerate(["着弾と同時に前宙返り", "大きな斜め斬撃弧＋発光",
                          "遠距離・防御技は対象外"]):
    d.text((52, 368 + i * 32), line, font=small, fill=(228, 238, 248))

# 中: 連撃の足運び＋回転
d.rounded_rectangle([375, 85, 705, 470], 12, fill=(52, 42, 66))
d.text((397, 102), "連撃（3連以上）", font=mid, fill=(225, 190, 255))
# 上から見た周回足運び
cx, cy = 540, 258
d.ellipse([cx - 95, cy - 80, cx + 95, cy + 80],
          outline=(150, 130, 200), width=3)
d.ellipse([cx - 22, cy - 22, cx + 22, cy + 22], fill=(220, 90, 90))
d.text((cx - 18, cy - 13), "敵", font=small, fill=(255, 255, 255))
for i in range(6):
    t = math.radians(-90 + i * 52)
    x, y = cx + 95 * math.cos(t), cy + 80 * math.sin(t)
    d.ellipse([x - 13, y - 13, x + 13, y + 13], fill=(120, 230, 220))
    d.text((x - 6, y - 11), str(i + 1), font=small, fill=(20, 30, 40))
for i, line in enumerate(["左右交互のサイドステップで周回",
                          "3〜5連: 最終打へ宙返り",
                          "6連以上: 宙返り＋中盤ターン"]):
    d.text((397, 368 + i * 32), line, font=small, fill=(240, 232, 250))

# 右: 最終打
d.rounded_rectangle([730, 85, 1050, 470], 12, fill=(64, 46, 40))
d.text((752, 102), "最終打", font=mid, fill=(255, 205, 160))
stick(845, 270, 0.08, sword=(255, 190, 110))
arc(905, 245, 92, -150, 5, (255, 190, 110))
arc(905, 245, 92, -35, 120, (255, 140, 90))
d.polygon([(985, 300), (1025, 322), (982, 338)], fill=(255, 120, 90))
for i, line in enumerate(["交差する二重斬撃弧", "踏み込んで吹き飛ばし",
                          "威力・CDは従来通り"]):
    d.text((752, 368 + i * 32), line, font=small, fill=(250, 238, 228))

d.rounded_rectangle([30, 495, 1050, 640], 12, fill=(42, 44, 56))
lines = [
    "対象: 武器別ソードスキル／セット技／汎用連撃（バーチカル系・レイピア・刀・曲刀・大剣・槍・鎌・短剣など）",
    "マザーズロザリオ・スターバースト・光剣回転突入は専用演出のまま（プロトコル変更なし）",
    "Arc Strike併用時は腕の演出が上に重なる（本体の回転・足運びはSAO側）",
]
for i, line in enumerate(lines):
    d.text((52, 518 + i * 38), line, font=small, fill=(232, 234, 242))

out = ROOT / "preview_fix389_skill_motion.png"
sheet.save(out)
print(out)
