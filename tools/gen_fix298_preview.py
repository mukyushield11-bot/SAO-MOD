#!/usr/bin/env python3
"""fix298 preview: Starburst spin 0.5s + vertical flip into hit 4;
Mother's Rosario reworked sequence (fast 3 + parry / charged big
thrust / sidestep 6 / leaping final thrust).

Reads constants from the Java sources and asserts them.
Idempotent: same sources -> same PNG bytes.
"""
import math
import pathlib
import re

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
ABILITY = (ROOT / "src/main/java/com/example/saomod/ability"
           / "AbilityManager.java").read_text()
NETWORK = (ROOT / "src/main/java/com/example/saomod/network"
           / "ModNetwork.java").read_text()
GLOW = (ROOT / "src/main/java/com/example/saomod/client"
        / "SwordGlowRenderer.java").read_text()

# --- asserts: starburst ---
assert "STARBURST_SPIN_TICKS = 10" in ABILITY          # 0.5 s
assert "STARBURST_FLIP_BEFORE_HIT = 4" in ABILITY
assert "STARBURST_SPIN_AFTER_HIT = 10" in ABILITY
assert "startStarburstSpin(player, target, combo, now, true)" in ABILITY
assert "startStarburstSpin(player, target, combo, now, false)" in ABILITY
assert "combo.spinVertical" in ABILITY
assert '"34-spin1"' in NETWORK                          # protocol bump
assert "buf.writeBoolean(packet.vertical)" in NETWORK
assert "Axis.of(right)" in GLOW                         # somersault axis

# --- asserts: mother's rosario ---
assert "rosarioDamageMultiplier" in ABILITY
assert "rosarioDelayAfter" in ABILITY
assert "tryRosarioParry(event)" in ABILITY
# damage total unchanged: 3x0.625 + 1.75 + 6x0.75 + 2.875 = 11 (x4.0)
assert abs(3 * 0.625 + 1.75 + 6 * 0.75 + 2.875 - 11.0) < 1e-9
for token in ("0.625F", "1.75F", "0.75F", "2.875F"):
    assert token in ABILITY, token

W, H = 1240, 700
img = Image.new("RGB", (W, H), (0x1E, 0x2A, 0x38))
d = ImageDraw.Draw(img)
try:
    jp = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 21)
    jps = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 15)
    tiny = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 12)
except OSError:
    jp = jps = tiny = ImageFont.load_default()

PAPER, TEAL, DARK, PURPLE, CORE, GOLD = (
    (255, 255, 255), (0x2E, 0xE6, 0xC8), (0x8A, 0x5C, 0xFF),
    (0x9E, 0x40, 0xF2), (0xEB, 0xC7, 0xFF), (0xFF, 0xC9, 0x4D))
GREY = (0xBD, 0xBD, 0xBD)

d.rectangle([0, 0, W, 54], fill=(14, 14, 18))
d.text((18, 14), "fix298  スターバースト回転0.5秒＋4撃目縦回転 ／ "
       "マザーズロザリオ演出変更", font=jp, fill=PAPER)

# ---------- starburst timeline ----------
d.text((18, 70), "スターバースト・ストリーム（16連撃）", font=jp, fill=TEAL)
d.text((18, 100), "回転はどちらも10tick＝0.5秒（旧: 10撃後の横回転のみ1秒）",
       font=jps, fill=GREY)
x0, y0, bw, bh = 40, 178, 58, 44
for hit in range(1, 17):
    x = x0 + (hit - 1) * (bw + 12)
    col = TEAL if hit % 2 == 1 else DARK
    d.rounded_rectangle([x, y0, x + bw, y0 + bh], 8, outline=col, width=3)
    d.text((x + bw / 2 - 8, y0 + 12), str(hit), font=jp, fill=PAPER)
# flip marker between 3 and 4 (above)
fx = x0 + 3 * (bw + 12) - 6
d.arc([fx - 34, y0 - 58, fx + 34, y0 + 10], 200, 520, fill=GOLD, width=4)
d.polygon([(fx + 30, y0 - 34), (fx + 44, y0 - 18), (fx + 20, y0 - 14)],
          fill=GOLD)
d.text((fx - 78, y0 - 84), "縦回転（前宙）0.5秒", font=jps, fill=GOLD)
d.text((fx - 70, y0 + bh + 8), "4撃目が宙返りから着弾", font=tiny, fill=GOLD)
# horizontal spin marker between 10 and 11 (below)
hx = x0 + 10 * (bw + 12) - 6
d.ellipse([hx - 36, y0 + bh + 16, hx + 36, y0 + bh + 44],
          outline=GOLD, width=4)
d.polygon([(hx + 34, y0 + bh + 22), (hx + 48, y0 + bh + 36),
           (hx + 24, y0 + bh + 38)], fill=GOLD)
d.text((hx - 82, y0 + bh + 52), "横回転 0.5秒（旧1秒）", font=jps, fill=GOLD)

# stick figure flip poses
def figure(cx, cy, angle_deg, col):
    a = math.radians(angle_deg)
    # body axis: up rotated toward facing (+x) by angle
    ux, uy = math.sin(a), -math.cos(a)
    head = (cx + ux * 26, cy + uy * 26)
    feet = (cx - ux * 26, cy - uy * 26)
    d.line([feet, head], fill=col, width=5)
    d.ellipse([head[0] - 8, head[1] - 8, head[0] + 8, head[1] + 8],
              outline=col, width=3)
    # two blades at head end sides
    px, py = math.cos(a), math.sin(a)
    for sgn, c in ((1, TEAL), (-1, DARK)):
        bx, by = cx + ux * 8 + px * 20 * sgn, cy + uy * 8 + py * 20 * sgn
        d.line([(cx + ux * 8, cy + uy * 8), (bx, by)], fill=c, width=4)

fy = 356
d.text((18, fy - 34), "縦回転の姿勢（横から）:", font=jps, fill=GREY)
for i, ang in enumerate((0, 90, 180, 270, 360)):
    cx = 180 + i * 150
    figure(cx, fy + 30, ang, PAPER)
    d.text((cx - 20, fy + 74), f"{ang}°", font=tiny, fill=GREY)
    if i < 4:
        d.text((cx + 62, fy + 20), "→", font=jp, fill=GREY)
d.text((940, fy + 8), "敵 →", font=jp, fill=(255, 110, 110))

# ---------- mother's rosario ----------
ry = 470
d.text((18, ry), "マザーズ・ロザリオ（11連撃・総ダメージ据え置き）",
       font=jp, fill=CORE)
phases = [
    ("1〜3撃", "高速突き\n相手の攻撃は\nはじく（無効化）", "各2.5", PURPLE),
    ("溜め", "14tick\n光が集まる\n（無防備）", "—", GREY),
    ("4撃目", "溜めて大きく\n一撃・突進", "7.0", GOLD),
    ("横ステップ", "右へステップ\nして回り込む", "—", GREY),
    ("5〜10撃", "6回突き\n横に薙ぐように", "各3.0", PURPLE),
    ("飛び上がる", "跳躍して\n相手へ降下", "—", GREY),
    ("11撃目", "大きく一突き\n吹き飛ばし", "11.5", GOLD),
]
x = 30
for title, body, dmg, col in phases:
    wbox = 158
    d.rounded_rectangle([x, ry + 44, x + wbox, ry + 44 + 118], 10,
                        outline=col, width=3)
    d.text((x + 10, ry + 52), title, font=jps, fill=col)
    for j, line in enumerate(body.split("\n")):
        d.text((x + 10, ry + 80 + j * 20), line, font=tiny, fill=PAPER)
    d.text((x + 10, ry + 44 + 96), dmg, font=jps, fill=TEAL)
    x += wbox + 14
    if x < W - 60:
        d.text((x - 16, ry + 92), "›", font=jp, fill=GREY)

out = ROOT / "preview_fix298_starburst_rosario.png"
img.save(out)
print("wrote", out)
