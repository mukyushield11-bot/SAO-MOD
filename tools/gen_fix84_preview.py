#!/usr/bin/env python3
"""fix84 preview: Xrphan reset to vanilla Ender Dragon.

Left: current blue rig dragon (crop of preview_current_xrphan_golem.png).
Right: schematic of the vanilla Ender Dragon that now renders in game
(vanilla EnderDragonRenderer + dragon.png, no custom model/texture).
The right panel is a labelled diagram, not a screenshot: the real
in-game look is exactly the vanilla dragon.
"""
from PIL import Image, ImageDraw, ImageFont

W, H = 1920, 900
img = Image.new("RGB", (W, H), (16, 14, 24))
d = ImageDraw.Draw(img)

def font(size):
    for p in ("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
              "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"):
        try:
            return ImageFont.truetype(p, size)
        except OSError:
            pass
    return ImageFont.load_default()

# Left: current rig dragon crop (top row, second panel = side view).
src = Image.open("/home/hatch/workspace/minecraft-mod/preview_current_xrphan_golem.png")
crop = src.crop((545, 320, 1135, 675)).resize((840, 505))
img.paste(crop, (40, 230))
d.rectangle([40, 100, 880, 860], outline=(90, 90, 110), width=3)
d.text((40, 30), "BEFORE: custom blue rig dragon (fix62)", font=font(34), fill=(200, 210, 230))

# Right: vanilla dragon schematic (front view, wings spread).
cx, cy = 1400, 470
black, dark, purple, grey = (24, 22, 30), (44, 42, 54), (196, 92, 255), (120, 118, 132)
# wings
for s in (-1, 1):
    wing = [(cx + s * 60, cy - 120), (cx + s * 430, cy - 300),
            (cx + s * 460, cy - 90), (cx + s * 330, cy - 130),
            (cx + s * 300, cy + 10), (cx + s * 170, cy - 60),
            (cx + s * 120, cy + 40), (cx + s * 60, cy - 20)]
    d.polygon(wing, fill=dark, outline=grey, width=3)
    for i in range(1, 5):  # wing finger bones
        d.line([cx + s * 60, cy - 110,
                cx + s * (120 + i * 80), cy - 300 + abs(i - 2) * 55],
               fill=grey, width=5)
# tail
d.polygon([(cx - 26, cy + 190), (cx + 26, cy + 190), (cx + 90, cy + 360),
           (cx + 40, cy + 360), (cx, cy + 250)], fill=black, outline=grey, width=3)
# body + neck + head
d.polygon([(cx - 70, cy - 140), (cx + 70, cy - 140), (cx + 46, cy + 210),
           (cx - 46, cy + 210)], fill=black, outline=grey, width=3)
for i in range(6):  # back spines
    y = cy - 120 + i * 55
    d.polygon([(cx - 16, y), (cx + 16, y), (cx, y - 46)], fill=grey)
d.polygon([(cx - 34, cy - 140), (cx + 34, cy - 140), (cx + 26, cy - 250),
           (cx - 26, cy - 250)], fill=black, outline=grey, width=3)
d.polygon([(cx - 52, cy - 250), (cx + 52, cy - 250), (cx + 34, cy - 330),
           (cx - 34, cy - 330)], fill=black, outline=grey, width=3)
for s in (-1, 1):  # horns + purple eyes + jaw teeth
    d.polygon([(cx + s * 40, cy - 325), (cx + s * 95, cy - 395),
               (cx + s * 58, cy - 300)], fill=grey)
    d.ellipse([cx + s * 34 - 11, cy - 302, cx + s * 34 + 11, cy - 280], fill=purple)
    for i in range(4):
        x = cx + s * (8 + i * 13)
        d.polygon([(x - 5, cy - 252), (x + 5, cy - 252), (x, cy - 232)], fill=(230, 230, 235))
# legs
for s in (-1, 1):
    d.polygon([(cx + s * 55, cy + 120), (cx + s * 105, cy + 120),
               (cx + s * 95, cy + 260), (cx + s * 60, cy + 260)],
              fill=black, outline=grey, width=3)
d.rectangle([960, 100, 1880, 860], outline=(90, 90, 110), width=3)
d.text((960, 30), "AFTER: vanilla Ender Dragon (fix84)", font=font(34), fill=(220, 200, 255))
d.text((985, 800), "schematic - in game: vanilla model + dragon.png, wing flap /",
       font=font(26), fill=(170, 170, 190))
d.text((985, 832), "neck-tail curve / hurt flash / death dissolve all vanilla",
       font=font(26), fill=(170, 170, 190))

img.save("/home/hatch/workspace/minecraft-mod/preview_fix84_xrphan_dragon.png")
print("saved preview_fix84_xrphan_dragon.png")
