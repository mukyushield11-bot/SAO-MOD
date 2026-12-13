#!/usr/bin/env python3
"""fix187 preview: SAO HP gauge top-left + smaller guild bars.
No Welcome banner. Mirrors HpHud layout (scaled 3x)."""
from PIL import Image, ImageDraw, ImageFont

S = 3
W, H = 640, 300
img = Image.new("RGB", (W, H))
d = ImageDraw.Draw(img, "RGBA")
# sky / ground backdrop
for y in range(H):
    t = y / H
    d.line([(0, y), (W, y)], fill=(int(110 + 60 * t), int(170 + 30 * t),
                                   int(220 - 40 * t)))
d.rectangle([0, 225, W, H], fill=(96, 140, 84))
d.ellipse([430, 150, 700, 260], fill=(120, 160, 100))
d.ellipse([-80, 170, 220, 280], fill=(110, 150, 95))


def font(size, bold=False):
    paths = ["/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc" if bold
             else "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
             "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"]
    for p in paths:
        try:
            return ImageFont.truetype(p, size)
        except OSError:
            pass
    return ImageFont.load_default()


def plate(x, y, w, h):
    for row in range(h):
        slant = (h - 1 - row) // 3
        d.line([(x, y + row), (x + w - slant, y + row)],
               fill=(26, 34, 43, 176))
    d.line([(x, y), (x + w - h // 3, y)], fill=(184, 200, 212, 204))


def bar(x, y, w, h, frac):
    for row in range(h):
        slant = (h - 1 - row) // 2
        d.line([(x, y + row), (x + w - slant, y + row)],
               fill=(16, 20, 24, 192))
    color = (126, 211, 33) if frac > 0.5 else \
        (245, 197, 24) if frac > 0.25 else (230, 48, 48)
    fw = round((w - 2) * frac)
    if fw > 0:
        d.rectangle([x + 1, y + 1, x + fw, y + h - 2], fill=color)
        d.line([(x + 1, y + 1), (x + fw, y + 1)], fill=(255, 255, 255, 102))
    d.line([(x, y), (x + w - h // 2, y)], fill=(184, 200, 212, 204))


def scaled(fn, *args):
    fn(*[a * S if isinstance(a, (int, float)) else a for a in args])


x, y = 8 * S, 8 * S
# own bar
scaled(plate, 8, 8, 54, 13)
d.text((x + 15, y + 7), "Kirito", font=font(26), fill="white",
       stroke_width=2, stroke_fill=(0, 0, 0))
bar(64 * S, 9 * S, 150 * S, 11 * S, 0.93)
numbers = "19 / 20   Lv.11"
num_w = d.textlength(numbers, font=font(24)) + 30
plate(x + 206 * S - num_w, y + 14 * S, num_w, 11 * S)
d.text((x + 206 * S - num_w + 15, y + 14 * S + 4), numbers,
       font=font(24), fill="white", stroke_width=2, stroke_fill=(0, 0, 0))

# guild members, smaller
members = [("Asuna", 0.82, "16/20"), ("Silica", 0.45, "9/20"),
           ("Lizbet", 0.18, "4/20")]
my = 37
for name, frac, hp in members:
    scaled(plate, 20, my, 46, 10)
    d.text(((20 + 4) * S, my * S + 2), name, font=font(22),
           fill=(220, 232, 240), stroke_width=2, stroke_fill=(0, 0, 0))
    bar(68 * S, (my + 1) * S, 96 * S, 7 * S, frac)
    d.text((168 * S, my * S + 2), hp, font=font(22),
           fill=(220, 232, 240), stroke_width=2, stroke_fill=(0, 0, 0))
    my += 11

d.text((24, H - 34), "空手で空中を右クリック: HPインジケーター ON/OFF",
       font=font(20), fill="white", stroke_width=2, stroke_fill=(0, 0, 0))
img.save("preview_fix187_hp_hud.png")
print("preview_fix187_hp_hud.png")
