#!/usr/bin/env python3
"""fix262 preview: own HP bar after image-5a4e1dee (silver angular
frame, date/time, name left, lime slanted bar, HP/Lv plates below
right), smaller than fix187 (206 -> 164 wide). Idempotent."""
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
JAVA = (ROOT / "src/main/java/com/example/saomod/client/HpHud.java").read_text()
assert "BAR_W = 164" in JAVA and "yyyy-MM-dd HH:mm" in JAVA
assert "0xFF9BE815" in JAVA and "frame(g, x, fy, BAR_W, 15)" in JAVA

S = 4  # gui scale
W, H = 1100, 560
img = Image.new("RGB", (W, H), (0x7E, 0xB8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
title = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "自分のHPバー画像風・小さめ（fix262）", font=title, fill="white")
d.text((W - 430, 20), "幅206→164／銀フレーム", font=small, fill=(0xB8, 0xDC, 0xF2))
# grass
d.rectangle([0, H - 120, W, H], fill=(0x5C, 0x9A, 0x3C))


def font(px):
    return ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", px)


def frame(x, y, w, h):
    for row in range(h):
        left = 10 - row * 3 if row < 3 else 0
        right = (row - (h - 4)) * 2 if row > h - 4 else 0
        d.rectangle([x + left * S, y + row * S, x + (w - right) * S - 1,
                     y + (row + 1) * S - 1], fill=(0xC9, 0xD2, 0xD8, 0xE6))
    d.rectangle([x + 10 * S, y, x + w * S, y + S], fill=(0xF2, 0xF6, 0xF8))


def plate(x, y, w, h):
    for row in range(h):
        slant = 2 - row if row < 2 else 0
        d.rectangle([x + slant * S, y + row * S, x + w * S - 1,
                     y + (row + 1) * S - 1], fill=(0xC9, 0xD2, 0xD8, 0xE6))


def bar(x, y, w, h, frac, color):
    d.rectangle([x, y, x + w * S, y + h * S], fill=(0x4A, 0x54, 0x50, 0xC0))
    fill = round((w - 2) * frac)
    for row in range(1, h - 1):
        tip = min(fill, (h - 1 - row) // 2)
        d.rectangle([x + (1 + tip) * S, y + row * S, x + (1 + fill) * S,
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
d.text((760, 150), "満タン", font=small, fill="white")
d.text((760, 350), "減ると黄→赤", font=small, fill="white")
out = ROOT / "preview_fix262_own_hp_bar.png"
img.save(out)
print(out)
