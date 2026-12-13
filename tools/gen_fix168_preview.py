#!/usr/bin/env python3
"""fix168 preview: mock of SaoDeathScreen at GUI scale 2 (1280x720)."""
import math
import random

from PIL import Image, ImageDraw, ImageFont

W, H = 1280, 720
S = 2  # gui scale
img = Image.new("RGB", (W, H), (2, 4, 10))
d = ImageDraw.Draw(img, "RGBA")

# background gradient + red tint + grid
for y in range(H):
    t = y / H
    d.line([(0, y), (W, y)], fill=(int(11 - 9 * t), int(22 - 18 * t),
                                   int(38 - 28 * t)))
for y in range(H):
    a = int(28 * (1 - y / H))
    d.line([(0, y), (W, y)], fill=(90, 10, 18, a))
for x in range(0, W, 64):
    d.line([(x, 0), (x, H)], fill=(46, 230, 200, 20))
for y in range(0, H, 64):
    d.line([(0, y), (W, y)], fill=(46, 230, 200, 20))

# shards
random.seed(168168)
cx, cy = W // 2, H // 2 - 20
max_dist = max(W, H) * 0.62
for _ in range(80):
    ang = random.random() * math.pi * 2
    dist = random.random() * max_dist
    size = (2 + random.randint(0, 4)) * S
    colour = random.choice([(159, 232, 255), (46, 230, 200),
                            (90, 184, 255), (232, 251, 255)])
    prog = dist / max_dist
    alpha = int(210 * math.sin(math.pi * min(1.0, prog * 1.15)))
    if alpha <= 4:
        continue
    x = cx + math.cos(ang) * dist
    y = cy + math.sin(ang) * dist * 0.72 - prog * 52
    d.polygon([(x, y - size), (x + size, y), (x, y + size), (x - size, y)],
              fill=colour + (alpha,))

JP = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
try:
    ImageFont.truetype(JP, 20)
except Exception:
    JP = "/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc"
EN = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
ENR = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"


def font(path, size):
    return ImageFont.truetype(path, size * S)


def center(text, y, f, fill):
    d.text((cx, y * S), text, font=f, fill=fill, anchor="ma")


# panel (logical 360x178, centred with buttons below)
pw, ph = 360, 178
px, py = (640 - pw) // 2, (360 - (ph + 66)) // 2
d.rectangle([px * S, py * S, (px + pw) * S, (py + ph) * S],
            fill=(10, 20, 32, 216), outline=(46, 230, 200, 255), width=2)
d.rectangle([(px + 3) * S, (py + 3) * S, (px + pw - 3) * S,
             (py + ph - 3) * S], outline=(46, 230, 200, 110), width=2)
for (x0, y0, dx, dy) in [(px - 2, py - 2, 1, 1), (px + pw + 2, py - 2, -1, 1),
                         (px - 2, py + ph + 2, 1, -1),
                         (px + pw + 2, py + ph + 2, -1, -1)]:
    d.line([(x0 * S, y0 * S), ((x0 + dx * 16) * S, y0 * S)],
           fill=(232, 251, 255), width=4)
    d.line([(x0 * S, y0 * S), (x0 * S, (y0 + dy * 16) * S)],
           fill=(232, 251, 255), width=4)

center("S Y S T E M   W I N D O W", py + 9, font(ENR, 9), (127, 216, 204))
d.line([((px + 14) * S, (py + 21) * S), ((px + pw - 14) * S, (py + 21) * S)],
       fill=(46, 230, 200, 150), width=2)
title_f = font(EN, 21)
d.text((cx + 2, (py + 30) * S + 2), "YOU ARE DEAD", font=title_f,
       fill=(200, 30, 46), anchor="ma")
d.text((cx, (py + 30) * S), "YOU ARE DEAD", font=title_f,
       fill=(255, 255, 255), anchor="ma")
center("HPが0になりました", py + 58, font(JP, 9), (255, 154, 168))

# HP gauge
bar_x, bar_w, bar_y = px + 24, pw - 48, py + 72
d.text((bar_x * S, (bar_y - 1) * S), "HP", font=font(EN, 9),
       fill=(232, 251, 255), anchor="la")
d.text(((bar_x + bar_w) * S, (bar_y - 1) * S), "0 / 20", font=font(EN, 9),
       fill=(255, 85, 102), anchor="ra")
gx, gw = bar_x + 22, bar_w - 22 - 34 - 8
d.rectangle([(gx - 1) * S, (bar_y - 1) * S, (gx + gw + 1) * S,
             (bar_y + 8) * S], outline=(200, 30, 46), width=2)
d.rectangle([gx * S, bar_y * S, (gx + gw) * S, (bar_y + 7) * S],
            fill=(42, 5, 8))
for i in range(1, 10):
    tx = gx + gw * i // 10
    d.line([(tx * S, bar_y * S), (tx * S, (bar_y + 7) * S)],
           fill=(200, 30, 46, 140), width=2)

rows = [("プレイヤー", "Kirito"), ("死因", "Kiritoはスケルトンに射抜かれた"),
        ("スコア", "1280"), ("座標", "123 / 64 / -456")]
row_y = bar_y + 18
for label, value in rows:
    d.text(((px + 24) * S, row_y * S), label, font=font(JP, 9),
           fill=(127, 216, 204), anchor="la")
    d.text(((px + 92) * S, row_y * S), value, font=font(JP, 9),
           fill=(232, 251, 255), anchor="la")
    if label == "スコア":
        d.text(((px + 202) * S, row_y * S), "レベル", font=font(JP, 9),
               fill=(127, 216, 204), anchor="la")
        d.text(((px + 244) * S, row_y * S), "30", font=font(JP, 9),
               fill=(232, 251, 255), anchor="la")
    row_y += 13 if label != "死因" else 15

# vanilla-style buttons
for i, label in enumerate(["リスポーン", "タイトル画面へ"]):
    bw, bx = 220, (640 - 220) // 2
    by = py + ph + 12 + i * 26
    d.rectangle([bx * S, by * S, (bx + bw) * S, (by + 20) * S],
                fill=(110, 110, 110), outline=(0, 0, 0), width=2)
    d.rectangle([(bx + 1) * S, (by + 1) * S, (bx + bw - 1) * S,
                 (by + 19) * S], outline=(200, 200, 200), width=2)
    center(label, by + 5, font(JP, 9), (255, 255, 255))

img.save("preview_fix168_death_screen.png")
print("saved preview_fix168_death_screen.png")
