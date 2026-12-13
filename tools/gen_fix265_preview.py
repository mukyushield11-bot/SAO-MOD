#!/usr/bin/env python3
"""fix265 preview: own HP bar, right side has no lower half --
frame and inset bar cut diagonally down-left from mid-height,
pointed right tip like image-5a4e1dee. Idempotent."""
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
JAVA = (ROOT / "src/main/java/com/example/saomod/client/HpHud.java").read_text()
assert "BAR_W = 164" in JAVA and "yyyy-MM-dd HH:mm" in JAVA
assert "0xFF9BE815" in JAVA and "frame(g, x, fy, BAR_W, 15)" in JAVA
assert "rightCut" in JAVA and "(row - cutStart) * 3" in JAVA

S = 4  # gui scale
W, H = 1100, 560
img = Image.new("RGB", (W, H), (0x7E, 0xB8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
title = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "HPバー右側は下半分なし（fix265）", font=title, fill="white")
d.text((W - 430, 20), "右端は尖って下半分が斜めに欠ける", font=small, fill=(0xB8, 0xDC, 0xF2))
# grass
d.rectangle([0, H - 120, W, H], fill=(0x5C, 0x9A, 0x3C))


def font(px):
    return ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", px)


def right_cut(row, h):
    cut_start = h // 2
    return 0 if row <= cut_start else (row - cut_start) * 3


def frame(x, y, w, h):
    for row in range(h):
        left = 10 - row * 3 if row < 3 else 0
        right = right_cut(row, h)
        d.rectangle([x + left * S, y + row * S, x + (w - right) * S - 1,
                     y + (row + 1) * S - 1], fill=(0xC9, 0xD2, 0xD8, 0xE6))
        if right > 0:
            d.rectangle([x + (w - right - 1) * S, y + row * S,
                         x + (w - right) * S - 1, y + (row + 1) * S - 1],
                        fill=(0x8A, 0x95, 0x9D))
    d.rectangle([x + 10 * S, y, x + w * S, y + S], fill=(0xF2, 0xF6, 0xF8))


def plate(x, y, w, h):
    for row in range(h):
        slant = 2 - row if row < 2 else 0
        d.rectangle([x + slant * S, y + row * S, x + w * S - 1,
                     y + (row + 1) * S - 1], fill=(0xC9, 0xD2, 0xD8, 0xE6))


def bar(x, y, w, h, frac, color):
    for row in range(h):
        d.rectangle([x, y + row * S, x + (w - right_cut(row, h)) * S,
                     y + (row + 1) * S - 1], fill=(0x4A, 0x54, 0x50, 0xC0))
    fill = round((w - 2) * frac)
    for row in range(1, h - 1):
        tip = min(fill, (h - 1 - row) // 2)
        end = min(1 + fill, w - right_cut(row, h) - 1)
        if end > 1 + tip:
            d.rectangle([x + (1 + tip) * S, y + row * S, x + end * S,
                         y + (row + 1) * S - 1], fill=color)


def own(x, y, name, hp, mx, lv, frac, color=(0x9B, 0xE8, 0x15)):
    d.text((x + 8, y), "2026-12-14 06:09", font=font(24), fill="white",
           stroke_width=2, stroke_fill=(60, 60, 60))
    fy = y + 32
    frame(x, fy, 164, 15)
    d.text((x + 20, fy + 14), name, font=font(30), fill=(0x3A, 0x44, 0x4C))
    bar(x + 48 * S, fy + 3 * S, 112, 9, frac, color)
    nums, lvl = f"{hp} / {mx}", f"Lv.{lv}"
    lv_w = int(d.textlength(lvl, font=font(28))) // S + 8
    num_w = int(d.textlength(nums, font=font(28))) // S + 8
    py = fy + 16 * S
    plate(x + (164 - lv_w) * S, py, lv_w, 11)
    d.text((x + (164 - lv_w + 4) * S, py + 6), lvl, font=font(28),
           fill=(0x3A, 0x44, 0x4C))
    plate(x + (164 - lv_w - 2 - num_w) * S, py, num_w, 11)
    d.text((x + (164 - lv_w - 2 - num_w + 4) * S, py + 6), nums,
           font=font(28), fill=(0x3A, 0x44, 0x4C))


own(40, 100, "Mukyu_K", 20, 20, 3, 1.0)
own(40, 300, "Mukyu_K", 7, 20, 3, 0.35, (0xF5, 0xC5, 0x18))
d.text((760, 150), "満タン（右下は欠ける）", font=small, fill="white")
d.text((760, 350), "減ると黄→赤", font=small, fill="white")
out = ROOT / "preview_fix265_hp_bar_cut.png"
img.save(out)
print(out)
