#!/usr/bin/env python3
"""fix350: Untouchable! gunman skin (64x64 player layout).

Cowboy from the reference image: brown hat, tan skin, moustache,
white shirt, dark vest, gun belt, blue jeans, brown boots.
Idempotent: same output bytes every run.
"""
from PIL import Image, ImageDraw
import hashlib
import pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = (ROOT / "src/main/resources/assets/saomod/textures/entity"
       / "untouchable_gunman.png")

SKIN = (198, 140, 96, 255)
SKIN_SH = (170, 116, 78, 255)
HAT = (107, 74, 42, 255)
HAT_DK = (82, 54, 30, 255)
HAIR = (58, 40, 28, 255)
SHIRT = (238, 232, 218, 255)
SHIRT_SH = (204, 196, 178, 255)
VEST = (70, 58, 48, 255)
JEANS = (52, 66, 92, 255)
JEANS_SH = (40, 52, 74, 255)
BOOT = (92, 60, 34, 255)
BELT = (60, 40, 24, 255)
GOLD = (216, 168, 64, 255)
DARK = (30, 24, 20, 255)
WHITE = (245, 245, 245, 255)
RED = (168, 48, 40, 255)


def main():
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)

    def rect(x, y, w, h, c):
        d.rectangle([x, y, x + w - 1, y + h - 1], fill=c)

    # ---- base fills ----
    rect(0, 0, 32, 16, SKIN)           # head
    rect(16, 16, 24, 16, SHIRT)        # torso
    rect(40, 16, 16, 16, SHIRT)        # right arm
    rect(0, 16, 16, 16, JEANS)         # right leg
    rect(16, 48, 16, 16, JEANS)        # left leg
    rect(32, 48, 16, 16, SHIRT)        # left arm

    # ---- head: hat crown + brim, face, moustache ----
    rect(0, 0, 32, 8, HAT)             # top / crown sides
    rect(8, 0, 8, 8, HAT_DK)           # crown top shading
    rect(0, 8, 32, 2, HAT_DK)          # brim band all round
    rect(8, 10, 8, 1, HAT)             # brim shadow over eyes
    rect(8, 11, 8, 5, SKIN)            # face
    rect(0, 10, 8, 6, HAIR)            # side hair
    rect(16, 10, 8, 6, HAIR)
    rect(24, 10, 8, 6, HAIR)           # back hair
    rect(9, 12, 1, 1, WHITE)           # eyes
    rect(10, 12, 1, 1, DARK)
    rect(13, 12, 1, 1, DARK)
    rect(14, 12, 1, 1, WHITE)
    rect(9, 11, 2, 1, HAIR)            # brows
    rect(13, 11, 2, 1, HAIR)
    rect(11, 13, 2, 1, SKIN_SH)        # nose
    rect(9, 14, 6, 1, HAIR)            # moustache
    rect(10, 15, 4, 1, SKIN_SH)        # chin
    # hat overlay (brim) on the hat layer region
    rect(32, 0, 32, 16, (0, 0, 0, 0))
    rect(40, 8, 8, 2, HAT)             # front brim overlay
    rect(32, 8, 8, 2, HAT)
    rect(48, 8, 8, 2, HAT)
    rect(56, 8, 8, 2, HAT)

    # ---- torso front (20,20)-(28,32): vest over shirt ----
    rect(20, 20, 8, 12, VEST)
    rect(23, 20, 2, 8, SHIRT)          # shirt opening
    rect(23, 20, 2, 2, RED)            # neckerchief
    rect(20, 20, 1, 12, SHIRT_SH)
    rect(27, 20, 1, 12, SHIRT_SH)
    rect(20, 29, 8, 2, BELT)           # gun belt
    rect(23, 29, 2, 2, GOLD)           # buckle
    rect(20, 31, 8, 1, JEANS)
    # torso back: vest
    rect(32, 20, 8, 12, VEST)
    rect(32, 29, 8, 2, BELT)
    # torso sides
    rect(16, 20, 4, 12, VEST)
    rect(28, 20, 4, 12, VEST)

    # ---- arms: shirt sleeves, skin hands ----
    for x, y in ((40, 16), (32, 48)):
        rect(x, y + 4, 16, 6, SHIRT)
        rect(x, y + 10, 16, 2, SHIRT_SH)   # cuff
        rect(x, y + 12, 16, 4, SKIN)       # hands

    # ---- legs: jeans, boots ----
    for x, y in ((0, 16), (16, 48)):
        rect(x, y + 4, 16, 6, JEANS)
        rect(x, y + 10, 16, 2, JEANS_SH)
        rect(x, y + 12, 16, 4, BOOT)

    OUT.parent.mkdir(parents=True, exist_ok=True)
    im.save(OUT)
    print(OUT, hashlib.md5(OUT.read_bytes()).hexdigest())


if __name__ == "__main__":
    main()
