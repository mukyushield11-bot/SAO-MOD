#!/usr/bin/env python3
"""fix263 preview: Stacia window sword-skill set chips in the strip
freed by fix254 + learned-skill picker overlay. Idempotent."""
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
JAVA = (ROOT / "src/main/java/com/example/saomod/client/StaciaScreen.java").read_text()
for token in ("SET_X = 114, SET_Y = 148", "CHIP_W = 48",
              "renderSkillPicker", "pickerClicked", "空きにする"):
    assert token in JAVA, token

S = 3
W, H = 380 * S, 276 * S + 70
img = Image.new("RGB", (W, H), (0x2A, 0x11, 0x45))
d = ImageDraw.Draw(img, "RGBA")
B = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
R = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
title = ImageFont.truetype(B, 30)
small = ImageFont.truetype(R, 19)
f = ImageFont.truetype(B, 24)
fs = ImageFont.truetype(R, 22)


def rect(x, y, w, h, fill, outline=None):
    d.rectangle([x * S, 70 + y * S, (x + w) * S - 1, 70 + (y + h) * S - 1],
                fill=fill, outline=outline, width=2 if outline else 1)


def text(x, y, s, font=fs, fill=(246, 233, 255), center=None):
    if center is not None:
        w = d.textlength(s, font=font)
        x = center - w / S / 2
    d.text((x * S, 70 + y * S), s, font=font, fill=fill)


d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "ステイシアの窓 ソードスキル設定（fix263）", font=title, fill="white")
d.text((W - 470, 20), "空いた帯に動作5枠＋ピッカー", font=small,
       fill=(0xB8, 0xDC, 0xF2))

FRAME = (225, 79, 216)
DIM = (142, 47, 168)
PANEL = (46, 13, 71)
TEXTD = (201, 166, 232)
CYAN = (53, 214, 242)
GOLD = (255, 215, 94)

# window frame + header + card + boxes + right panels (schematic)
rect(0, 0, 380, 276, (26, 10, 46), FRAME)
rect(14, 8, 324, 26, (74, 22, 104), FRAME)
text(24, 11, "STACIA SYSTEM WINDOW", f)
text(24, 22, "UNIT TYPE: OBJECT / WEAPON", fs, TEXTD)
rect(14, 42, 92, 124, (120, 20, 110), FRAME)
text(0, 50, "UNIT ID:", fs, center=60)
rect(43, 85, 34, 34, (58, 20, 84), (240, 230, 255))
text(0, 126, "エリュシデータ", fs, center=60)
for i, lab in enumerate(["UNIQUE", "9 — 1.6", "ATK/SPD"]):
    rect(114, 42 + i * 40, 56, 34, (59, 46, 143), (110, 92, 255))
    text(0, 52 + i * 40, lab, fs, center=142)
for i, lab in enumerate(["CLASS  [ CLASS: 36 ]", "DURABILITY  1450/1500",
                         "詳細（ホイールでスクロール）"]):
    rect(178, 42 + i * 40, 188, 34 if i < 2 else 24, PANEL, FRAME)
    text(186, 47 + i * 40, lab, fs)
rect(14, 172, 92, 88, PANEL, FRAME)
text(22, 177, "WINGS", fs)
text(0, 202, "羽なし", fs, TEXTD, center=60)

# inventory
for r in range(3):
    for c in range(9):
        rect(109 + c * 18, 178 + r * 18, 18, 18, (58, 20, 84), DIM)
for c in range(9):
    rect(109 + c * 18, 236, 18, 18, (58, 20, 84), DIM)

# fix263 set chips strip
rect(114, 148, 252, 26, PANEL, FRAME)
chips = [("通常", "ヴォーパル…", True), ("走り", "ソニック…", False),
         ("ジャンプ・空中", "空き", False), ("スニーク", "空き", False),
         ("落下中", "レイジ…", False)]
for i, (label, name, open_) in enumerate(chips):
    cx = 114 + 2 + i * 50
    rect(cx, 150, 48, 22, (59, 46, 143) if open_ else (74, 22, 104),
         CYAN if open_ else DIM)
    text(0, 151, label, fs, TEXTD, center=cx + 24)
    text(0, 161, name, fs, (138, 115, 158) if name == "空き" else GOLD,
         center=cx + 24)

# picker overlay
rect(114, 42, 252, 104, (46, 13, 71), FRAME)
text(122, 46, "《通常》にセットするソードスキル", f)
rows = [("空きにする（武器の割当スキル）", "", TEXTD),
        ("《スラント》", "片手剣", (246, 233, 255)),
        ("《ホリゾンタル・アーク》 2連撃", "片手剣", (246, 233, 255)),
        ("《ヴォーパル・ストライク》", "片手剣", GOLD),
        ("《シャープネイル》 3連撃", "片手剣", (246, 233, 255)),
        ("《リニアー》", "細剣", (246, 233, 255))]
for i, (label, cat, col) in enumerate(rows):
    ry = 58 + i * 13
    if i == 3:
        rect(118, ry, 244, 12, (53, 214, 242, 60))
    text(122, ry + 2, label, fs, col)
    if cat:
        w = d.textlength(cat, font=fs)
        text(358 - w / S, ry + 2, cat, fs, TEXTD)
text(300, 135, "▼ ホイール 1/3", fs, TEXTD)

out = ROOT / "preview_fix263_stacia_skill_set.png"
img.save(out)
print(out)
