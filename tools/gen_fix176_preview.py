#!/usr/bin/env python3
"""fix176 preview: CUSTOMIZE GUI black/green, no white centre panel."""
from PIL import Image, ImageDraw, ImageFont
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
S = 2
W, H = 380 * S, 276 * S
img = Image.new("RGB", (W, H), (3, 8, 5))
d = ImageDraw.Draw(img, "RGBA")

def C(hexv):
    return tuple(int(hexv[i:i+2], 16) for i in (0, 2, 4))

BG_TOP, BG_BOT = C("0A1710"), C("030805")
FRAME, DIM = C("3CE88A"), C("1E7A4C")
TEXT, TDIM = C("DFF5E4"), C("8FB89C")
SLOT, EMPTYX, WIRE = C("0A1F12"), C("2E7A4C"), C("7DE86B")
GOLD = C("F0C850")

for i in range(H):
    t = i / (H - 1)
    col = tuple(int(BG_TOP[k] + (BG_BOT[k] - BG_TOP[k]) * t) for k in range(3))
    d.line([(0, i), (W, i)], fill=col)

def rect(x, y, w, h, outline=None, fill=None, width=1):
    d.rectangle([x*S, y*S, (x+w)*S-1, (y+h)*S-1], outline=outline, fill=fill, width=width*S)

def font(sz):
    for p in ("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
              "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"):
        if os.path.exists(p):
            return ImageFont.truetype(p, sz*S)
    return ImageFont.load_default()

def text(s, x, y, col=TEXT, sz=8, center=False):
    f = font(sz)
    if center:
        x -= d.textlength(s, font=f) / S / 2
    d.text((x*S, y*S), s, font=f, fill=col)

rect(0, 0, 380, 276, outline=DIM, width=2)
rect(4, 4, 372, 268, outline=FRAME)
rect(52, 8, 276, 26, outline=FRAME, fill=C("0C1F14"))
text("CUSTOMIZE GUI", 190, 11, TEXT, 13, center=True)
text("GGO EQUIPMENT WORKBENCH", 190, 25, TDIM, 6, center=True)

# faint grid + corner brackets, no panel
for gx in range(38, 366, 24):
    d.line([(gx*S, 44*S), (gx*S, 170*S)], fill=(60, 232, 138, 20), width=S)
for gy in range(66, 172, 24):
    d.line([(16*S, gy*S), (364*S, gy*S)], fill=(60, 232, 138, 20), width=S)
for cx, cy, dx, dy in [(14,42,1,1),(366,42,-1,1),(14,172,1,-1),(366,172,-1,-1)]:
    d.line([(cx*S, cy*S), ((cx+14*dx)*S, cy*S)], fill=FRAME, width=2*S)
    d.line([(cx*S, cy*S), (cx*S, (cy+14*dy)*S)], fill=FRAME, width=2*S)

# wireframe
cy = 96
rect(126, cy-8, 150, 14, outline=WIRE, width=1)
for pts in [[(126,cy-8),(88,cy-2),(88,cy+12),(126,cy+6)],
            [(268,cy-8),(268,cy-18)], [(174,cy-8),(174,cy-16)],
            [(172,cy+6),(180,cy+34),(164,cy+36),(156,cy+6)],
            [(142,cy+6),(148,cy+26),(136,cy+28),(132,cy+6)]]:
    d.line([(x*S, y*S) for x, y in pts], fill=WIRE, width=S)

# gun icon rotated horizontal
gun = Image.open(os.path.join(ROOT, "src/main/resources/assets/saomod/textures/item/ak47.png")).convert("RGBA")
gun = gun.rotate(-45, expand=True, resample=Image.NEAREST)
gun = gun.crop(gun.getbbox())
gun = gun.resize((150*S, int(150*gun.height/gun.width)*S), Image.NEAREST)
img.paste(gun, ((190-75)*S, (96-gun.height//S//2)*S), gun)
d = ImageDraw.Draw(img, "RGBA")

slots = [("SIGHTS", 182, 58, (182, 80), True),
         ("BARREL", 330, 92, (276, 92), True),
         ("UNDER BARREL", 262, 132, (240, 106), False),
         ("BULLET", 182, 132, (176, 110), False),
         ("STOCK", 44, 92, (112, 92), True)]
for name, cx, cyy, to, filled in slots:
    d.line([(cx*S, cyy*S), (to[0]*S, to[1]*S)], fill=FRAME, width=2*S)
    rect(cx-13, cyy-13, 26, 26, outline=FRAME, fill=SLOT)
    rect(cx-14, cyy-14, 28, 28, outline=DIM)
    if not filled:
        d.line([((cx-9)*S, (cyy-9)*S), ((cx+9)*S, (cyy+9)*S)], fill=EMPTYX, width=2*S)
        d.line([((cx+9)*S, (cyy-9)*S), ((cx-9)*S, (cyy+9)*S)], fill=EMPTYX, width=2*S)
    ly = cyy + 16 if name == "STOCK" else cyy - 24
    text(name, cx, ly, TEXT, 7, center=True)

text("AK-47", 22, 48, TEXT, 8)
text("+3 / +10", 22, 60, GOLD, 7)
for i in range(10):
    rect(22 + i*7, 71, 5, 3, fill=GOLD if i < 3 else C("2E5A3E"))
text("ATK 12.0  MAG 30/30", 190, 151, TEXT, 7, center=True)
text("merchant / Stacia", 190, 161, TDIM, 6, center=True)
for bx, label in [(14, "[ +4 : 40 ]"), (248, "[ REPAIR ]")]:
    rect(bx, 150, 118, 18, outline=FRAME, fill=C("1E5C38"))
    text(label, bx+59, 155, TEXT, 8, center=True)
for r in range(3):
    for c in range(9):
        rect(109 + c*18, 184 + r*18, 18, 18, outline=DIM, fill=C("08140D"))
for c in range(9):
    rect(109 + c*18, 242, 18, 18, outline=DIM, fill=C("08140D"))

out = os.path.join(ROOT, "preview_fix176_customize_gui.png")
img.save(out)
print(out)
