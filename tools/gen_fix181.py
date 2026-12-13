#!/usr/bin/env python3
"""fix181: detailed gun-attachment item textures (128x128).

The fix171 attachments shipped with thin line icons that were hard to
tell apart in the inventory / CUSTOMIZE GUI.  Redraw all eleven as
shaded side-view hardware: optics with glass, muzzle devices with
ports, grips / bipod, curved magazines and stocks, each with a
slot-colour accent (optic cyan, muzzle orange, underbarrel green,
magazine amber, stock violet) so the five slots read at a glance.
Drawn at 4x and downscaled; transparent RGB is zeroed.
"""
from PIL import Image, ImageDraw, ImageFilter
import os

ROOT = os.path.join(os.path.dirname(__file__), "..")
OUT = os.path.join(ROOT, "src/main/resources/assets/saomod/textures/item")
S = 4                      # supersample
W = 128 * S

# palette ------------------------------------------------------------
INK    = (16, 18, 22, 255)
BODY   = (52, 58, 66, 255)
BODY_L = (96, 106, 118, 255)
BODY_D = (30, 34, 40, 255)
STEEL  = (150, 160, 172, 255)
STEEL_D= (92, 100, 110, 255)
RUBBER = (24, 26, 30, 255)
GLASS  = (64, 190, 220, 255)
GLASS_D= (18, 70, 110, 255)
RED    = (255, 48, 48, 255)
CYAN   = (64, 200, 235, 255)
ORANGE = (245, 140, 40, 255)
GREEN  = (70, 210, 130, 255)
AMBER  = (245, 190, 60, 255)
VIOLET = (170, 120, 245, 255)
BRASS  = (212, 160, 70, 255)


def sc(v):
    return v * S


def box(d, xy, fill, outline=INK, width=2):
    d.rounded_rectangle([sc(xy[0]), sc(xy[1]), sc(xy[2]), sc(xy[3])],
                        radius=sc(3), fill=fill, outline=outline,
                        width=sc(width))


def poly(d, pts, fill, outline=INK, width=2):
    d.polygon([(sc(x), sc(y)) for x, y in pts], fill=fill)
    d.line([(sc(x), sc(y)) for x, y in pts] + [(sc(pts[0][0]), sc(pts[0][1]))],
           fill=outline, width=sc(width), joint="curve")


def line(d, pts, fill, width=2):
    d.line([(sc(x), sc(y)) for x, y in pts], fill=fill,
           width=sc(width), joint="curve")


def circ(d, cx, cy, r, fill, outline=INK, width=2):
    d.ellipse([sc(cx - r), sc(cy - r), sc(cx + r), sc(cy + r)],
              fill=fill, outline=outline, width=sc(width))


def shade(d, xy):
    """Top highlight strip on a box."""
    box(d, (xy[0] + 2, xy[1] + 2, xy[2] - 2, xy[1] + 6),
        (255, 255, 255, 46), outline=(0, 0, 0, 0), width=1)


def rail(d, x0, x1, y):
    box(d, (x0, y, x1, y + 7), BODY_D)
    for x in range(int(x0) + 4, int(x1) - 3, 9):
        line(d, [(x, y + 1), (x, y + 6)], STEEL_D, 2)


def screw(d, cx, cy, r=4):
    circ(d, cx, cy, r, STEEL)
    line(d, [(cx - r + 1, cy), (cx + r - 1, cy)], INK, 2)


# items --------------------------------------------------------------
def red_dot_sight(d):
    rail(d, 34, 96, 104)
    box(d, (52, 88, 78, 106), BODY_D)                 # mount
    box(d, (38, 34, 92, 90), BODY)                    # housing
    shade(d, (38, 34, 92, 90))
    box(d, (46, 42, 84, 82), GLASS_D)                 # glass
    poly(d, [(50, 80), (66, 44), (76, 44), (60, 80)], (140, 225, 250, 120),
         outline=(0, 0, 0, 0), width=1)
    circ(d, 65, 62, 5, RED, outline=(120, 0, 0, 255))  # dot
    circ(d, 65, 62, 11, (255, 60, 60, 70), outline=(0, 0, 0, 0), width=1)
    box(d, (56, 24, 74, 36), BODY_D)                  # top turret
    for x in range(58, 74, 4):
        line(d, [(x, 25), (x, 35)], STEEL_D, 2)
    circ(d, 96, 62, 8, BODY_D)                        # side knob
    circ(d, 96, 62, 3, STEEL, outline=INK, width=1)
    box(d, (38, 84, 92, 90), CYAN, outline=INK, width=1)
    screw(d, 65, 97, 4)


def variable_scope(d):
    rail(d, 26, 104, 100)
    for x in (44, 82):                                # rings
        box(d, (x, 72, x + 10, 102), BODY_D)
        screw(d, x + 5, 92, 3)
    box(d, (18, 44, 112, 74), BODY)                   # tube
    shade(d, (18, 44, 112, 74))
    poly(d, [(92, 40), (114, 34), (114, 84), (92, 78)], BODY_D)  # objective bell
    box(d, (108, 38, 116, 80), GLASS_D)
    poly(d, [(110, 76), (114, 42), (116, 42), (112, 76)],
         (140, 225, 250, 130), outline=(0, 0, 0, 0), width=1)
    poly(d, [(18, 48), (6, 42), (6, 76), (18, 70)], RUBBER)      # eyepiece
    box(d, (52, 26, 72, 46), BODY_D)                  # elevation turret
    for x in range(55, 72, 4):
        line(d, [(x, 27), (x, 45)], STEEL_D, 2)
    circ(d, 62, 59, 9, BODY_D)                        # windage turret
    circ(d, 62, 59, 3, STEEL, outline=INK, width=1)
    box(d, (24, 68, 88, 74), CYAN, outline=INK, width=1)
    for i, x in enumerate(range(28, 48, 6)):          # zoom marks
        line(d, [(x, 50), (x, 56 if i % 2 else 60)], STEEL, 2)


def suppressor(d):
    box(d, (8, 52, 30, 76), STEEL_D)                  # mount / barrel stub
    for x in range(12, 30, 6):
        line(d, [(x, 53), (x, 75)], INK, 2)
    box(d, (28, 40, 112, 88), BODY)                   # can
    shade(d, (28, 40, 112, 88))
    for x in range(40, 104, 12):                      # ribs
        line(d, [(x, 42), (x, 86)], BODY_D, 4)
        line(d, [(x + 3, 42), (x + 3, 86)], BODY_L, 2)
    box(d, (104, 40, 116, 88), BODY_D)                # end cap
    circ(d, 110, 64, 9, INK)
    circ(d, 110, 64, 4, (0, 0, 0, 255), outline=STEEL_D, width=2)
    box(d, (28, 80, 104, 88), ORANGE, outline=INK, width=1)


def compensator(d):
    box(d, (6, 54, 34, 74), STEEL_D)                  # barrel
    box(d, (32, 42, 112, 86), BODY)                   # brake body
    shade(d, (32, 42, 112, 86))
    for x in (48, 66, 84):                            # top ports
        poly(d, [(x, 42), (x + 10, 42), (x + 6, 58), (x - 2, 58)], INK,
             outline=INK, width=1)
    for x in (52, 72, 92):                            # side ports
        box(d, (x, 62, x + 12, 78), INK, outline=STEEL_D, width=1)
    box(d, (104, 42, 116, 86), BODY_D)
    circ(d, 110, 64, 8, INK)
    circ(d, 110, 64, 3, (0, 0, 0, 255), outline=STEEL_D, width=2)
    box(d, (32, 42, 40, 86), ORANGE, outline=INK, width=1)
    for x in range(14, 32, 6):
        line(d, [(x, 55), (x, 73)], INK, 2)


def vertical_grip(d):
    rail(d, 30, 98, 22)
    box(d, (50, 28, 78, 42), BODY_D)                  # clamp
    screw(d, 64, 35, 4)
    poly(d, [(50, 40), (78, 40), (74, 104), (66, 114), (52, 112), (46, 100)],
         BODY)                                        # grip, slight rake
    poly(d, [(54, 44), (62, 44), (58, 106), (52, 104)], BODY_L,
         outline=(0, 0, 0, 0), width=1)
    for i, y in enumerate(range(56, 104, 11)):        # finger ribs
        line(d, [(49 - i, y), (76 - i, y + 3)], BODY_D, 4)
    box(d, (48, 106, 72, 116), RUBBER)                # cap
    box(d, (50, 40, 78, 47), GREEN, outline=INK, width=1)


def laser_sight(d):
    rail(d, 28, 84, 96)
    box(d, (34, 44, 88, 98), BODY)                    # housing
    shade(d, (34, 44, 88, 98))
    box(d, (82, 52, 96, 90), BODY_D)                  # emitter head
    circ(d, 96, 71, 10, INK)
    circ(d, 96, 71, 5, RED, outline=(120, 0, 0, 255))
    line(d, [(102, 71), (124, 71)], (255, 60, 60, 200), 3)   # beam stub
    line(d, [(102, 71), (124, 71)], (255, 170, 170, 220), 1)
    box(d, (44, 32, 66, 46), BODY_D)                  # switch / dial
    for x in range(47, 66, 5):
        line(d, [(x, 33), (x, 45)], STEEL_D, 2)
    circ(d, 52, 71, 7, BODY_D)
    circ(d, 52, 71, 3, GREEN, outline=INK, width=1)   # status LED
    box(d, (34, 90, 88, 98), GREEN, outline=INK, width=1)
    screw(d, 72, 82, 4)


def bipod(d):
    rail(d, 36, 92, 18)
    box(d, (48, 24, 80, 44), BODY_D)                  # yoke
    circ(d, 64, 40, 9, STEEL_D)
    circ(d, 64, 40, 4, INK, outline=STEEL, width=1)
    for sgn in (-1, 1):                               # legs
        hip = (64 + 10 * sgn, 42)
        knee = (64 + 26 * sgn, 80)
        foot = (64 + 38 * sgn, 112)
        line(d, [hip, knee], BODY, 11)
        line(d, [hip, knee], BODY_L, 4)
        line(d, [knee, foot], STEEL_D, 8)
        line(d, [knee, foot], STEEL, 3)
        circ(d, knee[0], knee[1], 6, BODY_D)
        poly(d, [(foot[0] - 11, 112), (foot[0] + 11, 112),
                 (foot[0] + 8, 120), (foot[0] - 8, 120)], RUBBER)
    box(d, (48, 24, 80, 31), GREEN, outline=INK, width=1)


def magazine(d, long=True):
    top = 18 if long else 30
    # curved body: stacked segments sweeping forward
    pts_l, pts_r = [], []
    n = 9
    for i in range(n + 1):
        t = i / n
        y = top + t * (104 - top)
        cx = 56 + 22 * t * t
        pts_l.append((cx - 15, y))
        pts_r.append((cx + 15, y))
    poly(d, pts_l + pts_r[::-1], BODY)
    poly(d, [(x + 3, y) for x, y in pts_l] +
         [(x + 9, y) for x, y in pts_l[::-1]],
         BODY_L, outline=(0, 0, 0, 0), width=1)
    for i in range(1, n):                             # ribs
        (lx, ly), (rx, ry) = pts_l[i], pts_r[i]
        line(d, [(lx + 2, ly), (rx - 2, ry)], BODY_D, 3)
    box(d, (38, top - 8, 74, top + 4), STEEL_D)       # feed lips
    for x in (48, 60):                                # cartridges
        poly(d, [(x, top - 8), (x + 4, top - 20), (x + 8, top - 8)], BRASS)
    bx = pts_l[-1][0]
    if long:
        poly(d, [(bx - 4, 102), (bx + 36, 102), (bx + 34, 116),
                 (bx - 2, 116)], RUBBER)              # baseplate
        box(d, (bx - 2, 108, bx + 34, 114), AMBER, outline=INK, width=1)
    else:
        poly(d, [(bx - 4, 102), (bx + 36, 102), (bx + 30, 122),
                 (bx + 2, 122)], RUBBER)              # ranger pull
        circ(d, bx + 16, 112, 6, (0, 0, 0, 0), outline=AMBER, width=4)
        poly(d, [(92, 34), (80, 58), (90, 58), (82, 82), (104, 52),
                 (93, 52), (104, 34)], AMBER)         # quick-draw bolt


def extended_magazine(d):
    magazine(d, long=True)


def quickdraw_magazine(d):
    magazine(d, long=False)


def stock(d, skeleton=False, im=None):
    box(d, (6, 52, 44, 66), STEEL_D)                  # buffer tube
    for x in range(12, 42, 8):
        line(d, [(x, 53), (x, 65)], INK, 2)
    circ(d, 42, 59, 9, BODY_D)                        # castle nut / hinge
    if skeleton:
        poly(d, [(44, 46), (104, 40), (112, 48), (112, 100), (102, 108),
                 (96, 108), (96, 62), (58, 72), (48, 84), (44, 78)], BODY)
        if im is not None:                            # lightening cutout
            mask = Image.new("L", im.size, 0)
            ImageDraw.Draw(mask).polygon(
                [(sc(x), sc(y)) for x, y in
                 [(60, 56), (94, 52), (94, 60), (64, 66)]], fill=255)
            im.paste((0, 0, 0, 0), (0, 0), mask)
            poly(d, [(60, 56), (94, 52), (94, 60), (64, 66)],
                 (0, 0, 0, 0), outline=INK, width=2)
    else:
        poly(d, [(44, 44), (96, 38), (110, 46), (110, 102), (98, 110),
                 (88, 110), (84, 74), (56, 80), (46, 90), (44, 80)], BODY)
        poly(d, [(50, 50), (92, 44), (100, 50), (86, 58), (54, 62)],
             BODY_L, outline=(0, 0, 0, 0), width=1)  # cheek riser
        for y in range(66, 100, 10):                  # grip ribs
            line(d, [(88, y), (106, y - 2)], BODY_D, 3)
        box(d, (56, 82, 78, 92), BODY_D)              # adjustment lever
    box(d, (106, 42, 118, 106), RUBBER)               # buttpad
    for y in range(50, 102, 10):
        line(d, [(108, y), (116, y)], STEEL_D, 2)
    box(d, (44, 44, 52, 80), VIOLET, outline=INK, width=1)


def tactical_stock(d):
    stock(d, skeleton=False)


def lightweight_stock(d, im=None):
    stock(d, skeleton=True, im=im)


ITEMS = [
    ("red_dot_sight", red_dot_sight, "レッドドットサイト"),
    ("variable_scope", variable_scope, "可変倍率スコープ"),
    ("suppressor", suppressor, "サプレッサー"),
    ("compensator", compensator, "コンペンセイター"),
    ("vertical_grip", vertical_grip, "バーティカルグリップ"),
    ("laser_sight", laser_sight, "レーザーサイト"),
    ("bipod", bipod, "バイポッド"),
    ("extended_magazine", extended_magazine, "拡張マガジン"),
    ("quickdraw_magazine", quickdraw_magazine, "クイックドローマガジン"),
    ("tactical_stock", tactical_stock, "タクティカルストック"),
    ("lightweight_stock", lightweight_stock, "軽量ストック"),
]


def render(fn):
    im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    try:
        fn(ImageDraw.Draw(im), im)
    except TypeError:
        fn(ImageDraw.Draw(im))
    im = im.resize((128, 128), Image.LANCZOS)
    px = im.load()
    for y in range(128):
        for x in range(128):
            r, g, b, a = px[x, y]
            if a == 0:
                px[x, y] = (0, 0, 0, 0)
    return im


def main():
    os.makedirs(OUT, exist_ok=True)
    icons = []
    for name, fn, _ja in ITEMS:
        im = render(fn)
        im.save(os.path.join(OUT, name + ".png"))
        icons.append((_ja, im))
        print(name, im.size)
    # preview: dark + light rows, slot size and enlarged
    from PIL import ImageFont
    try:
        font = ImageFont.truetype(
            "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 14)
    except Exception:
        font = ImageFont.load_default()
    cols, cell = 6, 150
    rows = (len(icons) + cols - 1) // cols
    prev = Image.new("RGBA", (cols * cell, rows * (cell + 26) + 8),
                     (24, 27, 34, 255))
    d = ImageDraw.Draw(prev)
    for i, (name, im) in enumerate(icons):
        x, y = (i % cols) * cell, (i // cols) * (cell + 26)
        d.rounded_rectangle([x + 8, y + 8, x + cell - 8, y + cell - 8],
                            radius=10, fill=(38, 44, 56, 255),
                            outline=(70, 160, 220, 255), width=2)
        prev.alpha_composite(im.resize((112, 112), Image.LANCZOS),
                             (x + 19, y + 19))
        small = im.resize((32, 32), Image.LANCZOS)    # actual slot size
        prev.alpha_composite(small, (x + cell - 44, y + cell - 44))
        d.text((x + cell // 2, y + cell + 2), name, font=font,
               fill=(225, 235, 245, 255), anchor="ma")
    prev.save(os.path.join(ROOT, "preview_fix181_attachments.png"))
    print("preview_fix181_attachments.png")


if __name__ == "__main__":
    main()
