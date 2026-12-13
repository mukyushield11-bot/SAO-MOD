#!/usr/bin/env python3
"""fix133 リズベットの炉 block textures (64x64, front/side/top).

Dark iron forge with a fire mouth and pink trim (Lisbeth's colour),
matching the anvil's 64px block texture size.
"""
import os
import random
from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main",
                   "resources", "assets", "saomod", "textures", "block")
S = 64
random.seed(133)

IRON_DARK = (43, 46, 54)
IRON = (62, 66, 76)
IRON_LIGHT = (88, 94, 106)
PINK = (232, 130, 160)
PINK_DARK = (176, 84, 116)
FIRE_CORE = (255, 214, 110)
FIRE_MID = (255, 140, 40)
FIRE_EDGE = (196, 62, 18)
MOUTH = (18, 10, 8)


def base(draw, color=IRON):
    draw.rectangle([0, 0, S - 1, S - 1], fill=color)
    # subtle noise + brick seams
    for _ in range(500):
        x, y = random.randrange(S), random.randrange(S)
        c = tuple(max(0, min(255, v + random.randint(-9, 9)))
                  for v in color)
        draw.point((x, y), fill=c)
    for y in (15, 31, 47):
        draw.line([(0, y), (S - 1, y)], fill=IRON_DARK)
    for row, y0 in enumerate((0, 16, 32, 48)):
        off = 16 if row % 2 else 0
        for x in range(off, S, 32):
            draw.line([(x, y0), (x, y0 + 15)], fill=IRON_DARK)


def frame(draw):
    draw.rectangle([0, 0, S - 1, 3], fill=IRON_DARK)
    draw.rectangle([0, S - 4, S - 1, S - 1], fill=IRON_DARK)
    draw.rectangle([0, 0, 3, S - 1], fill=IRON_DARK)
    draw.rectangle([S - 4, 0, S - 1, S - 1], fill=IRON_DARK)
    draw.rectangle([4, 4, S - 5, 5], fill=PINK_DARK)
    # corner rivets
    for cx, cy in ((7, 7), (S - 8, 7), (7, S - 8), (S - 8, S - 8)):
        draw.ellipse([cx - 2, cy - 2, cx + 2, cy + 2], fill=IRON_LIGHT)
        draw.point((cx - 1, cy - 1), fill=(200, 206, 216))


def front():
    img = Image.new("RGBA", (S, S))
    d = ImageDraw.Draw(img)
    base(d)
    frame(d)
    # arched fire mouth
    d.rounded_rectangle([14, 18, 49, 55], radius=12, fill=MOUTH,
                        outline=IRON_LIGHT, width=2)
    # fire on its own layer, clipped to the mouth shape
    fire = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    fd = ImageDraw.Draw(fire)
    for _ in range(260):
        x = random.gauss(31.5, 8)
        y = 54 - abs(random.gauss(0, 9))
        if not (16 <= x <= 47 and 22 <= y <= 54):
            continue
        t = (54 - y) / 32.0
        c = FIRE_CORE if t < 0.25 else FIRE_MID if t < 0.6 else FIRE_EDGE
        r = random.randint(2, 5)
        fd.ellipse([x - r, y - r, x + r, y + r], fill=c)
    mask = Image.new("L", (S, S), 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        [16, 20, 47, 53], radius=10, fill=255)
    img.paste(fire, (0, 0), mask)
    d = ImageDraw.Draw(img)
    # grate bars over the mouth
    for x in (22, 31, 40):
        d.rectangle([x, 24, x + 2, 54], fill=(30, 30, 36))
    d.rectangle([15, 38, 48, 40], fill=(30, 30, 36))
    # pink gem above the mouth
    d.polygon([(32, 8), (37, 13), (32, 18), (27, 13)], fill=PINK)
    d.polygon([(32, 10), (35, 13), (32, 16), (29, 13)],
              fill=(250, 180, 200))
    return img


def side():
    img = Image.new("RGBA", (S, S))
    d = ImageDraw.Draw(img)
    base(d)
    frame(d)
    # pink band + vent slits
    d.rectangle([4, 28, S - 5, 33], fill=PINK_DARK)
    d.rectangle([4, 29, S - 5, 30], fill=PINK)
    for x in range(12, 54, 10):
        d.rounded_rectangle([x, 40, x + 5, 52], radius=2, fill=MOUTH)
        d.line([(x, 52), (x + 5, 52)], fill=FIRE_EDGE)
    return img


def top():
    img = Image.new("RGBA", (S, S))
    d = ImageDraw.Draw(img)
    base(d, IRON_DARK)
    frame(d)
    # chimney ring with ember centre
    d.ellipse([14, 14, 49, 49], fill=IRON, outline=IRON_LIGHT, width=2)
    d.ellipse([21, 21, 42, 42], fill=MOUTH)
    for _ in range(90):
        x = random.gauss(31.5, 5)
        y = random.gauss(31.5, 5)
        if 23 <= x <= 40 and 23 <= y <= 40:
            d.point((x, y), fill=random.choice(
                [FIRE_CORE, FIRE_MID, FIRE_EDGE]))
    return img


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    front().save(os.path.join(OUT, "lisbeth_furnace_front.png"))
    side().save(os.path.join(OUT, "lisbeth_furnace_side.png"))
    top().save(os.path.join(OUT, "lisbeth_furnace_top.png"))
    print("wrote lisbeth_furnace_{front,side,top}.png")
