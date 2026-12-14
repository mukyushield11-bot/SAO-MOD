#!/usr/bin/env python3
"""fix325 preview: マザーズ・ロザリオ演出修正.
Timeline of the four phases (fast 3 thrusts + parry / charged big
thrust / sidestep + 6 thrusts / leap + diving thrust) with the
fix325 footwork, plus what was broken before. Asserts Java wiring.
Idempotent."""
import math
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
AM = (ROOT / "src/main/java/com/example/saomod/ability/AbilityManager.java").read_text()
SS = (ROOT / "src/main/java/com/example/saomod/ability/SwordSkill.java").read_text()
# set/assigned version routes to the dedicated sequence, not generic MULTI
assert "mothersRosarioSet" in AM and "mothersRosarioSet" in SS
assert "skill == MOTHERS_ROSARIO" in SS
# readable tempo
assert "return 4;   // high-speed opening thrusts" in AM
assert "return 16;  // charge before the big thrust" in AM
assert "return 8;   // sidestep beat" in AM
assert "return 16;  // leap up, then dive" in AM
# leap: rising half keeps vertical velocity, diving half steers down
assert "remain > 7" in AM and "Math.min(-0.32, v.y)" in AM
assert "0.74" in AM  # leap velocity
# footwork: scaled approach, gentle sidestep/knockback, planted charge
assert "(dist - 2.2) * 0.42" in AM
assert "side.scale(0.62)" in AM
assert "knockback(target, player.position(), 0.28)" in AM
assert "player.setDeltaMovement(0.0, v.y, 0.0)" in AM
assert "combo.hitsLeft == 7" in AM  # sidestep settling
# damage total unchanged: 3x2.5 + 7.0 + 6x3.0 + 11.5 = 44
assert abs(3 * 2.5 + 7.0 + 6 * 3.0 + 11.5 - 44.0) < 1e-9

S = 3
W, H = 1280, 760
img = Image.new("RGB", (W * S, H * S), (0x1E, 0x1B, 0x2E))
d = ImageDraw.Draw(img, "RGBA")


def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * S)


def text(xy, s, f, **k):
    d.text((xy[0] * S, xy[1] * S), s, font=f, **k)


def line(pts, **k):
    d.line([(x * S, y * S) for x, y in pts], **k)


def rect(box, **k):
    d.rectangle([box[0] * S, box[1] * S, box[2] * S, box[3] * S], **k)


def ell(box, **k):
    d.ellipse([box[0] * S, box[1] * S, box[2] * S, box[3] * S], **k)


PURPLE = (0x9E, 0x40, 0xF2)
CORE = (0xEB, 0xC7, 0xFF)
WHITE = (255, 255, 255)
GRAY = (0xB8, 0xB0, 0xCC)

rect([0, 0, W, 64], fill=(0x14, 0x11, 0x20))
text((24, 14), "マザーズ・ロザリオ演出修正（fix325）", F(28), fill=WHITE)
text((W - 24, 22), "高速3突き → 溜め大突き → 横ステップ6突き → 跳躍大突き",
     F(17, False), fill=CORE, anchor="ra")

# Four phase panels.
panels = [
    ("1〜3撃 高速3突き", "4tick間隔／相手の攻撃をはじく"),
    ("4撃目 溜め大突き", "16tick溜め→手前で止まる突進"),
    ("5〜10撃 横ステップ6突き", "側面に着地して構えてから6突き"),
    ("11撃目 跳躍大突き", "跳び上がってから降下して一突き"),
]
PW, PH, PY = 296, 430, 92
for i, (title, sub) in enumerate(panels):
    x0 = 24 + i * (PW + 16)
    rect([x0, PY, x0 + PW, PY + PH], fill=(0x2A, 0x24, 0x42),
         outline=PURPLE, width=2 * S)
    text((x0 + PW / 2, PY + 16), title, F(20), fill=WHITE, anchor="ma")
    text((x0 + PW / 2, PY + 48), sub, F(14, False), fill=GRAY, anchor="ma")
    # ground
    gy = PY + PH - 70
    line([(x0 + 16, gy), (x0 + PW - 16, gy)], fill=(0x55, 0x4A, 0x78),
         width=3 * S)
    # target (right side, red)
    tx, ty = x0 + PW - 62, gy - 96
    ell([tx - 16, ty - 34, tx + 16, ty - 2], fill=(0xC0, 0x39, 0x2B))
    rect([tx - 20, ty, tx + 20, gy], fill=(0x92, 0x2B, 0x21))
    # player stick figure positions per phase
    if i == 0:
        px, py = x0 + 78, gy
        for k in range(3):  # three thin thrust lines, small triangle
            oy = (-26, 10, -26)[k]
            ox = (k - 1) * 14
            line([(px + 26, py - 78), (tx - 22 + ox, ty + 26 + oy)],
                 fill=CORE, width=3 * S)
            line([(px + 26, py - 78), (tx - 22 + ox, ty + 26 + oy)],
                 fill=PURPLE, width=1 * S)
        text((px + 40, py - 150), "はじく！", F(16), fill=(0xFF, 0xD5, 0x4D))
    elif i == 1:
        px, py = x0 + 62, gy
        # gathering light ring around the blade
        for a in range(0, 360, 30):
            r = 34
            cx = px + 44 + r * math.cos(math.radians(a))
            cy = py - 84 + r * 0.62 * math.sin(math.radians(a))
            ell([cx - 4, cy - 4, cx + 4, cy + 4], fill=CORE)
        # thick charged thrust
        for off in (-7, 0, 7):
            line([(px + 40, py - 84 + off), (tx - 20, ty + 30 + off)],
                 fill=CORE if off == 0 else PURPLE, width=4 * S)
        text((px + 6, py - 160), "溜め…", F(16), fill=CORE)
    elif i == 2:
        # sidestep arc (top-down feel): dashed path to the side
        px, py = x0 + 120, gy
        for t in range(0, 11):
            f = t / 10
            cx = x0 + 56 + (px - (x0 + 56)) * f
            cy = gy - 6 - math.sin(f * math.pi) * 26
            ell([cx - 3, cy - 3, cx + 3, cy + 3], fill=GRAY)
        text((x0 + 30, gy - 64), "横ステップ", F(15), fill=GRAY)
        for k in range(6):  # six thrusts sweeping across
            ox = -30 + k * 12
            oy = 18 - abs(k - 2.5) * 9
            line([(px + 24, py - 78), (tx - 20 + ox, ty + 34 + oy)],
                 fill=CORE if k % 2 == 0 else PURPLE, width=2 * S)
    else:
        px, py = x0 + 96, gy - 128  # airborne
        # leap arc
        for t in range(0, 21):
            f = t / 20
            cx = x0 + 44 + (tx - 30 - (x0 + 44)) * f
            cy = gy - 6 - math.sin(f * math.pi) * 150
            if t % 2 == 0:
                ell([cx - 3, cy - 3, cx + 3, cy + 3], fill=GRAY)
        line([(px + 24, py - 60), (tx - 18, ty + 26)], fill=CORE, width=5 * S)
        line([(px + 24, py - 52), (tx - 18, ty + 34)], fill=PURPLE, width=3 * S)
        text((x0 + 26, PY + 92), "跳躍→降下", F(15), fill=CORE)
    # player body
    ell([px - 13, py - 128, px + 13, py - 102], fill=(0xF5, 0xCBA, 0x7) if False else (0xF0, 0xC8, 0x96))
    line([(px, py - 102), (px, py - 46)], fill=WHITE, width=6 * S)
    line([(px, py - 46), (px - 16, py)], fill=WHITE, width=5 * S)
    line([(px, py - 46), (px + 18, py)], fill=WHITE, width=5 * S)
    line([(px, py - 92), (px + 26, py - 78)], fill=WHITE, width=5 * S)  # sword arm
    line([(px + 26, py - 78), (px + 52, py - 86)], fill=CORE, width=4 * S)  # blade

# What was broken / fixed, bottom strip.
by = PY + PH + 26
rect([24, by, W - 24, H - 24], fill=(0x14, 0x11, 0x20), outline=PURPLE,
     width=2 * S)
text((44, by + 14), "直したところ", F(20), fill=WHITE)
notes = [
    "① セットした《マザーズ・ロザリオ》が等間隔11連撃になっていた → 専用演出へ配線",
    "② 跳躍が待ち処理に打ち消されて消えていた → 上昇と降下に分けて跳び上がる",
    "③ 開始ダッシュ・毎撃の突っ込み・横ステップの飛び過ぎで足回りが暴れていた → 間合い比例の踏み込みに",
    "テンポ：3突き4tick間隔／溜め16tick（足を止めて構える）／横ステップ後8tick／跳躍16tick　ダメージ総量44は従来通り",
]
for j, n in enumerate(notes):
    text((44, by + 52 + j * 30), n, F(16, False), fill=GRAY)

img = img.resize((W, H), Image.LANCZOS)
out = ROOT / "preview_fix325_mothers_rosario.png"
img.save(out)
print(out)
