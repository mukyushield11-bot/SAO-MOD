#!/usr/bin/env python3
"""fix156 preview: Stacia target indicator (top-left), 3 examples at 3x."""
from PIL import Image, ImageDraw, ImageFont

S = 3
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
font = ImageFont.truetype(FONT, 9 * S)
font_small = ImageFont.truetype(FONT, 8 * S)

BG = (42, 17, 69, 216)
FRAME = (225, 79, 216, 255)
FRAME_DIM = (142, 47, 168, 255)
SLOT = (58, 20, 84, 200)
TEXT = (246, 233, 255, 255)
DIM = (201, 166, 232, 255)
CYAN = (53, 214, 242, 255)
GREEN = (92, 242, 138, 255)
RED = (255, 107, 107, 255)


def panel(img, ox, oy, name, class_line, dur_line, frac, obj_line,
          obj_color, icon_draw):
    d = ImageDraw.Draw(img, "RGBA")
    w, h = 208 * S, 62 * S
    d.rectangle([ox, oy, ox + w, oy + h], fill=BG)
    d.rectangle([ox, oy, ox + w, oy + h], outline=FRAME_DIM, width=S)
    d.rectangle([ox + 2 * S, oy + 2 * S, ox + w - 2 * S, oy + h - 2 * S],
                outline=FRAME, width=S)
    d.rectangle([ox, oy, ox + w, oy + 2 * S], fill=(255, 138, 242, 102))
    sx, sy = ox + 6 * S, oy + 6 * S
    d.rectangle([sx, sy, sx + 36 * S, sy + 36 * S], fill=SLOT,
                outline=FRAME_DIM, width=S)
    icon_draw(d, sx, sy)
    tx = ox + 48 * S
    d.text((tx, oy + 6 * S), name, font=font, fill=TEXT)
    d.text((tx, oy + 17 * S), class_line, font=font, fill=DIM)
    d.text((tx, oy + 28 * S), dur_line, font=font, fill=TEXT)
    bar_w = (208 - 48 - 8) * S
    seg_w = bar_w // 14
    for i in range(14):
        bx = tx + i * seg_w
        lit = (i + 0.5) / 14 <= frac
        color = (FRAME if i < 7 else CYAN) if lit else (58, 20, 84, 255)
        d.rectangle([bx, oy + 39 * S, bx + seg_w - S, oy + 43 * S],
                    fill=color)
    d.text((ox + 6 * S, oy + 47 * S), obj_line, font=font, fill=obj_color)


def obsidian_icon(d, sx, sy):
    for yy in range(4):
        for xx in range(4):
            shade = 28 + ((xx * 7 + yy * 13) % 5) * 9
            d.rectangle([sx + (2 + xx * 8) * S, sy + (2 + yy * 8) * S,
                         sx + (10 + xx * 8) * S, sy + (10 + yy * 8) * S],
                        fill=(shade, shade // 2, shade + 22, 255))


def egg_icon(d, sx, sy):
    d.ellipse([sx + 9 * S, sy + 4 * S, sx + 27 * S, sy + 32 * S],
              fill=(51, 51, 51, 255))
    for px, py in [(14, 12), (21, 18), (15, 24), (22, 9)]:
        d.ellipse([sx + px * S, sy + py * S, sx + (px + 4) * S,
                   sy + (py + 4) * S], fill=(204, 34, 34, 255))


def sword_icon(d, sx, sy):
    d.line([(sx + 8 * S, sy + 28 * S), (sx + 27 * S, sy + 7 * S)],
           fill=(30, 30, 38, 255), width=4 * S)
    d.line([(sx + 10 * S, sy + 26 * S), (sx + 27 * S, sy + 9 * S)],
           fill=(170, 180, 200, 255), width=S)
    d.line([(sx + 7 * S, sy + 22 * S), (sx + 14 * S, sy + 29 * S)],
           fill=(120, 90, 40, 255), width=3 * S)


W, H = 760, 980
img = Image.new("RGB", (W, H), (24, 20, 34))
d = ImageDraw.Draw(img)
for yy in range(H):
    t = yy / H
    d.line([(0, yy), (W, yy)],
           fill=(int(44 - 26 * t), int(36 - 18 * t), int(58 - 30 * t)))
d.text((16, 10), "fix156 左上ターゲット表示（3倍）",
       font=font, fill=TEXT)

examples = [
    ("黒曜石を見たとき（ダイヤツルハシ所持）", "黒曜石",
     "[ CLASS: 38 ] OBJECT", "耐久値（硬度） 50", 1.0,
     "オブジェクトLv.3 ダイヤ以上のツルハシ ●可", GREEN,
     obsidian_icon),
    ("黒曜石を見たとき（鉄ツルハシ所持）", "黒曜石",
     "[ CLASS: 38 ] OBJECT", "耐久値（硬度） 50", 1.0,
     "オブジェクトLv.3 ダイヤ以上のツルハシ ●不可", TEXT,
     obsidian_icon),
    ("ボスを見たとき", "ザ・フェイタルサイズ",
     "[ CLASS: 38 ] BOSS", "耐久値（HP） 412 / 600", 412 / 600,
     "オブジェクトLv.6 ボス", TEXT, egg_icon),
    ("落ちてるユニーク武器を見たとき", "エリュシデータ",
     "[ CLASS: 36 ] UNIQUE", "耐久値 1432 / 1561", 1432 / 1561,
     "オブジェクトLv.36", TEXT, sword_icon),
]
yy = 48
for caption, *args in examples:
    d.text((16, yy), caption, font=font_small, fill=DIM)
    panel(img, 16, yy + 30, *args)
    yy += 30 + 62 * S + 18

img.save("preview_fix156_target_hud.png")
print("preview_fix156_target_hud.png")
