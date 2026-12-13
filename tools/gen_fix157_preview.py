#!/usr/bin/env python3
"""fix157 preview: top-left target HUD restyled after image-6912efc7
(main magenta icon card + vertical 3 blue boxes + right 3 panels),
3 examples at 3x. Mirrors TargetInfoHud layout constants."""
from PIL import Image, ImageDraw, ImageFont

S = 3
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
font = ImageFont.truetype(FONT, 9 * S)
font_small = ImageFont.truetype(FONT, 8 * S)

FRAME = (225, 79, 216, 255)
FRAME_DIM = (142, 47, 168, 255)
PANEL_DARK = (46, 13, 71, 216)
BOX_BLUE = (59, 46, 143, 216)
BOX_EDGE = (110, 92, 255, 255)
SLOT = (58, 20, 84, 200)
TEXT = (246, 233, 255, 255)
DIM = (201, 166, 232, 255)
CYAN = (53, 214, 242, 255)
GREEN = (92, 242, 138, 255)

W, H = 262, 92
CARD_X, CARD_W = 4, 60
BOX_X, BOX_W = 68, 44
RIGHT_X, RIGHT_W = 116, 142
ROW_Y, ROW_H, ROW_GAP = 4, 26, 3


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(4))


def gradient(d, x, y, w, h, top, bottom):
    for i in range(h):
        d.line([(x, y + i), (x + w, y + i)],
               fill=lerp(top, bottom, i / max(1, h - 1)))


def frame(d, x, y, w, h, color):
    d.rectangle([x, y, x + w, y + h], outline=color, width=S)


def centered(d, text, cx, y, fnt=font, color=TEXT):
    tw = d.textlength(text, font=fnt)
    d.text((cx - tw / 2, y), text, font=fnt, fill=color)


def right_aligned(d, text, rx, y, fnt=font, color=TEXT):
    tw = d.textlength(text, font=fnt)
    d.text((rx - tw, y), text, font=fnt, fill=color)


def panel(d, ox, oy, x, y):
    px, py = ox + x * S, oy + y * S
    d.rectangle([px, py, px + RIGHT_W * S, py + ROW_H * S],
                fill=PANEL_DARK)
    frame(d, px, py, RIGHT_W * S, ROW_H * S, FRAME)
    d.rectangle([px, py, px + 12 * S, py + 3 * S], fill=FRAME)
    for ty in range(4, ROW_H - 3, 6):
        d.rectangle([px + (RIGHT_W - 6) * S, py + ty * S,
                     px + (RIGHT_W - 3) * S, py + (ty + 3) * S],
                    fill=FRAME_DIM)


def stat_box(d, ox, oy, y):
    px, py = ox + BOX_X * S, oy + y * S
    d.rectangle([px, py, px + BOX_W * S, py + ROW_H * S], fill=BOX_BLUE)
    frame(d, px, py, BOX_W * S, ROW_H * S, BOX_EDGE)
    d.rectangle([px, py, px + 12 * S, py + 3 * S], fill=BOX_EDGE)


def hud(img, ox, oy, ex, icon_draw):
    d = ImageDraw.Draw(img, "RGBA")
    gradient(d, ox, oy, W * S, H * S, (42, 17, 69, 224),
             (20, 8, 38, 224))
    for gx in range(16, W, 16):
        d.line([(ox + gx * S, oy + 3 * S), (ox + gx * S, oy + (H - 3) * S)],
               fill=(225, 79, 216, 20), width=S)
    for gy in range(16, H, 16):
        d.line([(ox + 3 * S, oy + gy * S), (ox + (W - 3) * S, oy + gy * S)],
               fill=(225, 79, 216, 20), width=S)
    frame(d, ox, oy, W * S, H * S, FRAME_DIM)
    frame(d, ox + 2 * S, oy + 2 * S, (W - 4) * S, (H - 4) * S, FRAME)

    # Left magenta main card.
    cx, cy = ox + CARD_X * S, oy + ROW_Y * S
    card_h = H - ROW_Y * 2
    gradient(d, cx, cy, CARD_W * S, card_h * S, (168, 30, 158, 232),
             (58, 13, 84, 232))
    frame(d, cx, cy, CARD_W * S, card_h * S, FRAME)
    d.rectangle([cx, cy, cx + CARD_W * S, cy + 3 * S],
                fill=(255, 183, 247, 136))
    center = cx + CARD_W * S // 2
    centered(d, "UNIT ID:", center, cy + 4 * S)
    centered(d, "[" + ex["unit"] + "]", center, cy + 13 * S,
             font_small)
    slot = 38
    sx, sy = center - slot * S // 2, cy + 23 * S
    d.rectangle([sx - 2 * S, sy - 2 * S, sx + (slot + 2) * S,
                 sy + (slot + 2) * S], fill=(185, 168, 201, 216))
    frame(d, sx - 2 * S, sy - 2 * S, (slot + 4) * S, (slot + 4) * S,
          (240, 230, 255, 255))
    d.rectangle([sx, sy, sx + slot * S, sy + slot * S], fill=SLOT)
    icon_draw(d, sx, sy)
    centered(d, ex["name"], center, sy + (slot + 3) * S, font_small)
    seed = hash(ex["unit"]) & 0x7FFFFFFF
    mid = cy + (card_h - 5) * S
    for i in range((CARD_W - 16) // 3):
        seed = (seed * 1103515245 + 12345) & 0x7FFFFFFF
        amp = ((seed >> 16) % 5) - 2
        px = cx + (8 + i * 3) * S
        d.rectangle([px, mid + amp * S, px + 2 * S,
                     mid + (amp + 2) * S], fill=(232, 216, 255, 255))

    # Middle vertical 3 blue boxes.
    bc = ox + (BOX_X + BOX_W // 2) * S
    stat_box(d, ox, oy, ROW_Y)
    centered(d, ex["category"], bc, oy + (ROW_Y + ROW_H // 2 - 4) * S)
    y2 = ROW_Y + ROW_H + ROW_GAP
    stat_box(d, ox, oy, y2)
    centered(d, ex["mid_top"], bc, oy + (y2 + 3) * S)
    d.line([(ox + (BOX_X + 8) * S, oy + (y2 + 13) * S),
            (ox + (BOX_X + BOX_W - 8) * S, oy + (y2 + 13) * S)],
           fill=DIM, width=S)
    centered(d, ex["mid_bottom"], bc, oy + (y2 + 15) * S)
    y3 = y2 + ROW_H + ROW_GAP
    stat_box(d, ox, oy, y3)
    centered(d, ex["box3_label"], bc, oy + (y3 + 3) * S, font, DIM)
    centered(d, ex["box3_value"], bc, oy + (y3 + 14) * S, font_small)

    # Right 3 panels.
    rx = ox + RIGHT_X * S
    panel(d, ox, oy, RIGHT_X, ROW_Y)
    d.text((rx + 6 * S, oy + (ROW_Y + 3) * S), "CLASS", font=font,
           fill=TEXT)
    right_aligned(d, "[ OBJECT LEVEL: " + ex["obj"] + " ]",
                  rx + (RIGHT_W - 8) * S, oy + (ROW_Y + 3) * S,
                  font_small, DIM)
    d.text((rx + 6 * S, oy + (ROW_Y + 14) * S),
           "[ CLASS: " + ex["class"] + " ]", font=font, fill=TEXT)
    right_aligned(d, "[ AUTHORITY: " + ex["class"] + " ]",
                  rx + (RIGHT_W - 8) * S, oy + (ROW_Y + 14) * S,
                  font_small, DIM)
    panel(d, ox, oy, RIGHT_X, y2)
    d.text((rx + 6 * S, oy + (y2 + 3) * S), "DURABILITY", font=font,
           fill=TEXT)
    right_aligned(d, ex["dur"], rx + (RIGHT_W - 8) * S,
                  oy + (y2 + 3) * S)
    bar_x, bar_y, bar_w = rx + 6 * S, oy + (y2 + 16) * S, (RIGHT_W - 16) * S
    seg_w = bar_w // 16
    for i in range(16):
        bx = bar_x + i * seg_w
        filled = (i + 0.5) / 16 <= ex["frac"]
        color = lerp(FRAME, CYAN, i / 15) if filled else (74, 22, 104, 102)
        d.rectangle([bx + S, bar_y, bx + seg_w - S, bar_y + 5 * S],
                    fill=color)
        d.rectangle([bx + seg_w // 2, bar_y - 2 * S,
                     bx + seg_w // 2 + S, bar_y + 7 * S], fill=color)
    panel(d, ox, oy, RIGHT_X, y3)
    d.text((rx + 6 * S, oy + (y3 + 3) * S), ex["detail1"], font=font,
           fill=TEXT)
    d.text((rx + 6 * S, oy + (y3 + 14) * S), ex["detail2"],
           font=font_small, fill=ex.get("detail_color", TEXT))


def obsidian_icon(d, sx, sy):
    for yy in range(4):
        for xx in range(4):
            shade = 28 + ((xx * 7 + yy * 13) % 5) * 9
            d.rectangle([sx + (3 + xx * 8) * S, sy + (3 + yy * 8) * S,
                         sx + (11 + xx * 8) * S, sy + (11 + yy * 8) * S],
                        fill=(shade, shade // 2, shade + 22, 255))


def egg_icon(d, sx, sy):
    d.ellipse([sx + 10 * S, sy + 5 * S, sx + 28 * S, sy + 33 * S],
              fill=(51, 51, 51, 255))
    for px, py in [(15, 13), (22, 19), (16, 25), (23, 10)]:
        d.ellipse([sx + px * S, sy + py * S, sx + (px + 4) * S,
                   sy + (py + 4) * S], fill=(204, 34, 34, 255))


def sword_icon(d, sx, sy):
    d.line([(sx + 9 * S, sy + 29 * S), (sx + 28 * S, sy + 8 * S)],
           fill=(30, 30, 38, 255), width=4 * S)
    d.line([(sx + 11 * S, sy + 27 * S), (sx + 28 * S, sy + 10 * S)],
           fill=(170, 180, 200, 255), width=S)
    d.line([(sx + 8 * S, sy + 23 * S), (sx + 15 * S, sy + 30 * S)],
           fill=(120, 90, 40, 255), width=3 * S)


examples = [
    ("黒曜石を見たとき（ダイヤツルハシ所持）", obsidian_icon, dict(
        name="黒曜石", unit="FBR48151623", category="OBJECT",
        mid_top="50", mid_bottom="Lv.3", box3_label="TOOL",
        box3_value="ダイヤ以上", **{"class": "38"},
        obj="3", dur="50", frac=1.0, detail1="黒曜石",
        detail2="Lv.3 ダイヤ以上ツルハシ ●可",
        detail_color=GREEN)),
    ("ボスを見たとき", egg_icon, dict(
        name="フェイタルサイズ", unit="FBR10293847", category="BOSS",
        mid_top="412", mid_bottom="600", box3_label="THREAT",
        box3_value="Lv.6", **{"class": "38"}, obj="6",
        dur="412 / 600", frac=412 / 600, detail1="ザ・フェイタルサイズ",
        detail2="ボス / Lv.6")),
    ("落ちてるユニーク武器を見たとき", sword_icon, dict(
        name="エリュシデータ", unit="FBR79821500", category="UNIQUE",
        mid_top="8", mid_bottom="1.6", box3_label="ATK/SPD",
        box3_value="ENCH 0", **{"class": "36"}, obj="36",
        dur="1561 / 1561", frac=1.0, detail1="エリュシデータ",
        detail2="ユニークアイテム / Lv.36")),
]

img_w = 16 + W * S + 16
img_h = 48 + len(examples) * (30 + H * S + 18)
img = Image.new("RGB", (img_w, img_h), (24, 20, 34))
d = ImageDraw.Draw(img)
for yy in range(img_h):
    t = yy / img_h
    d.line([(0, yy), (img_w, yy)],
           fill=(int(44 - 26 * t), int(36 - 18 * t), int(58 - 30 * t)))
d.text((16, 10), "fix157 左上ターゲット表示（メインアイコン＋縦3情報、3倍）",
       font=font, fill=TEXT)
yy = 48
for caption, icon, ex in examples:
    d.text((16, yy), caption, font=font_small, fill=DIM)
    hud(img, 16, yy + 30, ex, icon)
    yy += 30 + H * S + 18

img.save("preview_fix157_target_hud.png")
print("preview_fix157_target_hud.png")
