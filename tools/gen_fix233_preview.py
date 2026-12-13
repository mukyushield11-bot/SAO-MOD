#!/usr/bin/env python3
"""fix233 preview: profile panel circles = hotbar 9 slots.
Asserts SaoMenuScreen.java wiring, draws a mock panel with real
item textures from the repo."""
from PIL import Image, ImageDraw, ImageFont
import math, pathlib

root = pathlib.Path(__file__).resolve().parent.parent
menu = (root / "src/main/java/com/example/saomod/client/"
        "SaoMenuScreen.java").read_text()
assert "fix233" in menu
assert "new int[9]" in menu and "i < 9" in menu
assert "player.getInventory().getItem(i)" in menu
assert "player.getInventory().selected" in menu
assert "renderItemDecorations" in menu
assert "renderTooltip(font, hoveredStack" in menu
assert "i < 10" not in menu.split("drawProfilePanel")[1].split(
    "private static String trim")[0]

tex = root / "src/main/resources/assets/saomod/textures/item"
# slot 1..9 (None = empty slot stays a plain grey circle)
slots = ["anneal_blade.png", "bronze_hammer.png", None,
         "berry_tart.png", "credit.png", None,
         "boomerang.png", "ammo_556.png", "antidote_soup.png"]
counts = [None, None, None, "12", "64", None, None, "30", "3"]
selected = 0  # slot 1 ringed orange

W, H = 1100, 820
img = Image.new("RGB", (W, H), (240, 244, 248))
d = ImageDraw.Draw(img)


def jf(s, bold=False):
    name = ("NotoSansCJK-Bold.ttc" if bold
            else "NotoSansCJK-Regular.ttc")
    try:
        return ImageFont.truetype(
            f"/usr/share/fonts/opentype/noto/{name}", s)
    except Exception:
        return ImageFont.load_default()


d.rectangle([0, 0, W, 76], fill=(232, 163, 61))
d.text((32, 18), "プロフィールの丸＝ホットバー9枠（fix233）",
       font=jf(32, True), fill=(255, 255, 255))

# Panel mock (scaled-up profile panel, left).
px, py, pw, ph = 70, 110, 450, 640
white_h = int(ph * 0.62)
d.rectangle([px + 6, py + 8, px + pw + 6, py + ph + 8],
            fill=(190, 198, 208))
d.rectangle([px, py, px + pw, py + white_h], fill=(255, 255, 255))
d.rectangle([px, py + white_h, px + pw, py + ph],
            fill=(189, 189, 189))
name = "FunZ1114"
tw = d.textlength(name, font=jf(30))
d.text((px + (pw - tw) / 2, py + 18), name,
       font=jf(30), fill=(136, 136, 136))
cx, cy = px + pw // 2, py + 96 + (white_h - 110) // 2
ring_r, slot_r = 158, 30

# Simple player silhouette in the middle.
d.rectangle([cx - 34, cy - 108, cx + 34, cy - 40],
            fill=(205, 220, 228), outline=(120, 135, 145))
d.rectangle([cx - 40, cy - 40, cx + 40, cy + 52],
            fill=(70, 150, 165))
d.rectangle([cx - 38, cy + 52, cx - 4, cy + 128], fill=(45, 50, 70))
d.rectangle([cx + 4, cy + 52, cx + 38, cy + 128], fill=(45, 50, 70))
d.rectangle([cx - 58, cy - 36, cx - 40, cy + 40], fill=(222, 190, 160))
d.rectangle([cx + 40, cy - 36, cx + 58, cy + 40], fill=(222, 190, 160))

for i in range(9):
    ang = -math.pi / 2 + math.pi * 2 * i / 9
    sx = cx + round(math.cos(ang) * ring_r)
    sy = cy + round(math.sin(ang) * ring_r)
    d.ellipse([sx - slot_r, sy - slot_r, sx + slot_r, sy + slot_r],
              fill=(142, 142, 142), outline=(255, 255, 255), width=3)
    if slots[i]:
        icon = Image.open(tex / slots[i]).convert("RGBA")
        icon = icon.resize((48, 48), Image.NEAREST)
        img.paste(icon, (sx - 24, sy - 24), icon)
        if counts[i]:
            cw = d.textlength(counts[i], font=jf(20, True))
            d.text((sx + 22 - cw, sy + 8), counts[i],
                   font=jf(20, True), fill=(255, 255, 255),
                   stroke_width=2, stroke_fill=(60, 60, 60))
    if i == selected:
        d.ellipse([sx - slot_r - 4, sy - slot_r - 4,
                   sx + slot_r + 4, sy + slot_r + 4],
                  outline=(232, 163, 61), width=5)
    # Slot number tag (annotation only, not drawn in game).
    d.ellipse([sx + slot_r - 12, sy - slot_r - 12,
               sx + slot_r + 12, sy - slot_r + 12],
              fill=(30, 127, 224))
    label = str(i + 1)
    lw = d.textlength(label, font=jf(17, True))
    d.text((sx + slot_r - lw / 2, sy - slot_r - 11), label,
           font=jf(17, True), fill=(255, 255, 255))

ty = py + white_h + 30
for line in ["Profile", "Level: 1", "Experience: 22%",
             "Health: 20.0/20.0", "Strength: 4"]:
    d.text((px + 36, ty), line, font=jf(28), fill=(85, 85, 85))
    ty += 44

# Notes (right).
nx = 580
notes = [
    ("配置", "上＝1枠目、時計回りに2〜9枠目"),
    ("空き枠", "灰色の丸のまま"),
    ("選択中", "橙色のリングで囲む"),
    ("個数・耐久", "アイテム右下にそのまま表示"),
    ("ホバー", "アイテム名のツールチップ"),
    ("丸の数", "10個 → 9個（ホットバーに合わせた）"),
]
ny = 130
for head, body in notes:
    d.rectangle([nx, ny, W - 40, ny + 84], fill=(255, 255, 255),
                outline=(200, 208, 218))
    d.text((nx + 18, ny + 10), head, font=jf(24, True),
           fill=(40, 45, 55))
    d.text((nx + 18, ny + 46), body, font=jf(20),
           fill=(110, 118, 130))
    ny += 98

out = root / "preview_fix233_profile_hotbar.png"
img.save(out)
print(out, "slots=9 selected=1")
