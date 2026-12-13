#!/usr/bin/env python3
"""fix254 preview: Stacia window without the gun-customize row."""
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
menu = (ROOT / "src/main/java/com/example/saomod/menu/StaciaMenu.java").read_text()
screen = (ROOT / "src/main/java/com/example/saomod/client/StaciaScreen.java").read_text()
workbench = (ROOT / "src/main/java/com/example/saomod/menu/GgoWorkbenchMenu.java").read_text()
assert "ATTACH_X" not in menu and "attachmentSlot" not in menu
assert "SIGHTS" not in screen and "ATTACH_X" not in screen
assert "attachmentSlot" in workbench  # customize itself stays

F = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
def font(size, bold=False):
    return ImageFont.truetype(FB if bold else F, size)

W, H = 1280, 720
img = Image.new("RGB", (W, H), (18, 6, 34))
d = ImageDraw.Draw(img)
for gx in range(0, W, 32):
    d.line([(gx, 0), (gx, H)], fill=(42, 17, 69))
for gy in range(0, H, 32):
    d.line([(0, gy), (W, gy)], fill=(42, 17, 69))

d.rectangle([0, 0, W, 84], fill=(10, 10, 12))
d.text((28, 16), "ステイシアの窓から銃カスタム枠を削除（fix254）",
       font=font(34, True), fill=(255, 255, 255))
d.text((28, 56), "SIGHTS / BARREL / UNDER / BULLET / STOCK の5枠＋ラベルを削除",
       font=font(19), fill=(201, 166, 232))

def window(ox, title, with_row):
    d.text((ox, 104), title, font=font(24, True), fill=(255, 215, 94))
    x, y, w, h = ox, 144, 560, 470
    d.rectangle([x, y, x + w, y + h], fill=(32, 10, 56),
                outline=(225, 79, 216), width=3)
    d.rectangle([x + 16, y + 14, x + w - 16, y + 52], fill=(74, 22, 104),
                outline=(225, 79, 216), width=2)
    d.text((x + 28, y + 20), "STACIA SYSTEM WINDOW",
           font=font(20, True), fill=(246, 233, 255))
    # unit card
    d.rectangle([x + 16, y + 68, x + 150, y + 252], fill=(122, 20, 110),
                outline=(225, 79, 216), width=2)
    d.rectangle([x + 58, y + 130, x + 108, y + 180], fill=(58, 20, 84),
                outline=(240, 230, 255), width=3)
    d.text((x + 40, y + 82), "UNIT ID:", font=font(17), fill=(246, 233, 255))
    # stat boxes
    for i, label in enumerate(["NONE", "- / -", "ATK/SPD"]):
        by = y + 68 + i * 62
        d.rectangle([x + 164, by, x + 244, by + 52], fill=(59, 46, 143),
                    outline=(110, 92, 255), width=2)
        d.text((x + 176, by + 14), label, font=font(16), fill=(246, 233, 255))
    # right panels
    for i, label in enumerate(["CLASS", "DURABILITY",
                               "スロットにアイテムを1個置くと…"]):
        py = y + 68 + i * 62
        d.rectangle([x + 258, py, x + w - 16, py + 52], fill=(46, 13, 71),
                    outline=(225, 79, 216), width=2)
        d.text((x + 270, py + 8), label, font=font(15 if i == 2 else 18),
               fill=(246, 233, 255))
    if with_row:
        labels = ["SIGHTS", "BARREL", "UNDER", "BULLET", "STOCK"]
        for i, label in enumerate(labels):
            ax = x + 258 + i * 58
            ay = y + 282
            d.text((ax - 4, ay - 24), label, font=font(13),
                   fill=(160, 140, 170))
            d.rectangle([ax, ay, ax + 44, ay + 44], fill=(20, 29, 36),
                        outline=(53, 80, 94), width=2)
            d.line([(ax + 6, ay + 6), (ax + 38, ay + 38)],
                   fill=(84, 110, 122), width=5)
            d.line([(ax + 38, ay + 6), (ax + 6, ay + 38)],
                   fill=(84, 110, 122), width=5)
        d.line([(x + 248, y + 250), (x + w - 8, y + 338)],
               fill=(255, 70, 70), width=7)
        d.line([(x + 248, y + 338), (x + w - 8, y + 250)],
               fill=(255, 70, 70), width=7)
    else:
        d.text((x + 258, y + 272), "← この行がまるごと消える",
               font=font(19, True), fill=(120, 255, 160))
        d.text((x + 258, y + 300), "詳細パネルと重なっていたラベルもなし",
               font=font(16), fill=(201, 166, 232))
    # wings + inventory
    d.rectangle([x + 16, y + 348, x + 150, y + h - 16], fill=(46, 13, 71),
                outline=(225, 79, 216), width=2)
    d.text((x + 28, y + 358), "WINGS", font=font(17), fill=(246, 233, 255))
    for r in range(3):
        for c in range(9):
            sx, sy = x + 164 + c * 40, y + 348 + r * 34
            d.rectangle([sx, sy, sx + 34, sy + 30], fill=(58, 20, 84),
                        outline=(142, 47, 168), width=2)

window(28, "変更前（スクショの状態）", True)
window(664, "変更後", False)
d.text((28, H - 44),
       "銃カスタム自体は残る：SAOメニュー Items／インベントリGタブ／総督府の作業台",
       font=font(20, True), fill=(255, 255, 255))
out = ROOT / "preview_fix254_stacia_no_gun_custom.png"
img.save(out)
print(out)
