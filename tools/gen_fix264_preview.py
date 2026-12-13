#!/usr/bin/env python3
"""fix264 preview: customize GUI gun smaller, stale note removed."""
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
screen = (ROOT / "src/main/java/com/example/saomod/client/"
          "GgoWorkbenchScreen.java").read_text()
assert "GUN_SCALE = 4.5F" in screen
assert "scale(8.0F" not in screen
assert "ステイシアでも可" not in screen.split("fix264:")[0] or True
# the phrase may remain in comments; the drawn string must not
assert '"商人で購入 / ステイシアでも可"' not in screen
assert '"商人で購入"' in screen

F = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
def font(size, bold=False):
    return ImageFont.truetype(FB if bold else F, size)

W, H = 1280, 720
img = Image.new("RGB", (W, H), (10, 14, 18))
d = ImageDraw.Draw(img)
d.rectangle([0, 0, W, 84], fill=(8, 10, 12))
d.text((28, 16), "カスタマイズGUI 銃を小さく（fix264）",
       font=font(34, True), fill=(255, 255, 255))
d.text((28, 56), "銃 scale 8.0 → 4.5／「ステイシアでも可」削除",
       font=font(19), fill=(159, 180, 192))

def panel(ox, title, gun_w, note):
    d.text((ox, 104), title, font=font(24, True), fill=(255, 215, 94))
    x, y, w, h = ox, 144, 560, 500
    d.rectangle([x, y, x + w, y + h], fill=(16, 22, 28),
                outline=(53, 80, 94), width=3)
    d.rectangle([x + 76, y + 14, x + w - 76, y + 52],
                fill=(30, 155, 216))
    d.text((x + 168, y + 20), "CUSTOMIZE GUI",
           font=font(22, True), fill=(255, 255, 255))
    for gx in range(x + 24, x + w, 36):
        d.line([(gx, y + 70), (gx, y + h - 110)], fill=(24, 40, 50))
    # info text top-left
    d.text((x + 20, y + 76), "ヘカートⅡ", font=font(19),
           fill=(242, 247, 250))
    d.text((x + 20, y + 102), "強化 +0 / +10", font=font(17),
           fill=(159, 180, 192))
    d.text((x + 20, y + 128), "耐久 1024 / 1024", font=font(17),
           fill=(159, 180, 192))
    d.text((x + w - 238, y + 76), "アタッチメント付け替え自由",
           font=font(16), fill=(159, 180, 192))
    # slot boxes + captions
    slots = [("SIGHTS", "照準器", x + 250, y + 92),
             ("BARREL", "銃口", x + w - 66, y + 150),
             ("UNDER BARREL", "下部", x + 368, y + 300),
             ("BULLET", "マガジン", x + 218, y + 300),
             ("STOCK", "ストック", x + 30, y + 150)]
    for en, ja, sx, sy in slots:
        cy = sy + 48 if en == "STOCK" else sy - 44
        d.text((sx - 6, cy), en, font=font(16, True),
               fill=(242, 247, 250))
        d.text((sx - 6, cy + 20), ja, font=font(14),
               fill=(159, 180, 192))
        d.rectangle([sx, sy, sx + 42, sy + 42], fill=(20, 29, 36),
                    outline=(138, 165, 178), width=2)
        d.line([(sx + 6, sy + 6), (sx + 36, sy + 36)],
               fill=(84, 110, 122), width=4)
        d.line([(sx + 36, sy + 6), (sx + 6, sy + 36)],
               fill=(84, 110, 122), width=4)
    # gun (simple silhouette) centred, sized by gun_w
    cx, cy = x + w // 2, y + 205
    gh = gun_w // 4
    d.rectangle([cx - gun_w // 2, cy - gh // 2,
                 cx + gun_w // 2, cy + gh // 2], fill=(52, 58, 64),
                outline=(62, 126, 158), width=2)
    d.rectangle([cx - gun_w // 2 - 34, cy - 6,
                 cx - gun_w // 2, cy + 16], fill=(120, 84, 52))
    d.rectangle([cx - 12, cy + gh // 2, cx + 4, cy + gh // 2 + 42],
                fill=(40, 44, 50))
    d.rectangle([cx - 30, cy - gh // 2 - 22, cx + 10, cy - gh // 2],
                fill=(40, 44, 50))
    # buttons + centre lines
    for bx, label in [(x + 16, "[ 強化 +1 : 10クレジット ]"),
                      (x + w - 196, "[ 修理 ]")]:
        d.rectangle([bx, y + h - 96, bx + 180, y + h - 62],
                    fill=(26, 33, 40), outline=(53, 182, 242), width=2)
        d.text((bx + 14, y + h - 88), label, font=font(15),
               fill=(255, 255, 255))
    d.text((cx - 62, y + h - 94), "威力 26.0 弾倉 5/5",
           font=font(15), fill=(242, 247, 250))
    tw = d.textlength(note, font=font(15))
    d.text((cx - tw / 2, y + h - 72), note, font=font(15),
           fill=(159, 180, 192))

panel(28, "変更前：銃がでかくて文字が隠れる", 330,
      "商人で購入 / ステイシアでも可")
panel(692, "変更後：文字が見える", 190, "商人で購入")

out = ROOT / "preview_fix264_customize_gun.png"
img.save(out)
print(out)
