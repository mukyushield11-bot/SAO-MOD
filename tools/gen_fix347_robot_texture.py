#!/usr/bin/env python3
"""fix347: お手伝いロボット skin (64x64 player layout).

White shell + teal apron helper robot: dark visor face with cyan
eyes, glowing core on the chest, teal cuffs, dark legs with white
shoes. Idempotent: same output bytes every run.
"""
from PIL import Image, ImageDraw
import hashlib
import pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = (ROOT / "src/main/resources/assets/saomod/textures/entity"
       / "ggo_helper_robot.png")

WHITE = (232, 238, 242, 255)
WHITE_SH = (196, 208, 216, 255)
TEAL = (46, 196, 182, 255)
TEAL_DK = (28, 140, 132, 255)
DARK = (44, 56, 68, 255)
DARKER = (28, 36, 46, 255)
CYAN = (120, 240, 255, 255)
PINK = (255, 170, 190, 255)
ORANGE = (255, 170, 60, 255)


def main():
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)

    def rect(x, y, w, h, c):
        d.rectangle([x, y, x + w - 1, y + h - 1], fill=c)

    # ---- base fills (whole part regions) ----
    rect(0, 0, 32, 16, WHITE)          # head
    rect(16, 16, 24, 16, WHITE)        # torso
    rect(40, 16, 16, 16, WHITE)        # right arm
    rect(0, 16, 16, 16, DARK)          # right leg
    rect(16, 48, 16, 16, DARK)         # left leg
    rect(32, 48, 16, 16, WHITE)        # left arm

    # shading on sides / backs
    rect(0, 8, 8, 8, WHITE_SH)         # head right
    rect(24, 8, 8, 8, WHITE_SH)        # head back
    rect(16, 20, 4, 12, WHITE_SH)      # torso right
    rect(32, 20, 8, 12, WHITE_SH)      # torso back
    rect(40, 20, 4, 12, WHITE_SH)      # r arm right
    rect(52, 20, 4, 12, WHITE_SH)      # r arm back
    rect(32, 52, 4, 12, WHITE_SH)      # l arm right
    rect(44, 52, 4, 12, WHITE_SH)      # l arm back

    # ---- head front (8,8)-(16,16): visor face ----
    rect(8, 8, 8, 2, TEAL)             # headband
    rect(11, 8, 2, 2, ORANGE)          # headband lamp
    rect(9, 10, 6, 4, DARKER)          # visor
    rect(10, 11, 1, 2, CYAN)           # eyes
    rect(13, 11, 1, 2, CYAN)
    rect(11, 13, 2, 1, CYAN)           # mouth
    rect(8, 13, 1, 1, PINK)            # cheeks
    rect(15, 13, 1, 1, PINK)
    rect(8, 15, 8, 1, WHITE_SH)        # chin shade
    # ear caps on sides
    rect(3, 11, 2, 3, TEAL)
    rect(19, 11, 2, 3, TEAL)
    # back panel
    rect(26, 10, 4, 4, DARK)
    rect(27, 11, 2, 2, TEAL)
    # top: antenna base plate
    rect(10, 2, 4, 4, TEAL_DK)
    rect(11, 3, 2, 2, ORANGE)

    # ---- torso front (20,20)-(28,32): apron + core ----
    rect(20, 20, 8, 2, TEAL_DK)        # collar
    rect(21, 22, 6, 9, TEAL)           # apron
    rect(21, 22, 6, 1, TEAL_DK)
    rect(23, 24, 2, 2, CYAN)           # glowing core
    rect(22, 28, 4, 2, WHITE)          # apron pocket
    rect(20, 31, 8, 1, DARK)           # waist belt
    # torso back: battery pack
    rect(34, 22, 4, 7, DARK)
    rect(35, 24, 2, 3, TEAL)
    rect(32, 31, 8, 1, DARK)

    # ---- arms: teal cuffs + dark hands (fronts 44,20 / 36,52) ----
    for fx, fy in [(44, 20), (36, 52)]:
        rect(fx, fy + 8, 4, 2, TEAL)   # cuff
        rect(fx, fy + 10, 4, 2, DARK)  # hand
    # arm sides cuffs
    for sx, sy in [(40, 20), (48, 20), (52, 20),
                   (32, 52), (40, 52), (44, 52)]:
        rect(sx, sy + 8, 4, 2, TEAL_DK)
        rect(sx, sy + 10, 4, 2, DARK)

    # ---- legs: white shoes (fronts 4,20 / 20,52) ----
    for fx, fy in [(4, 20), (20, 52)]:
        rect(fx, fy + 9, 4, 3, WHITE)  # shoe
        rect(fx, fy + 11, 4, 1, TEAL)  # sole stripe
    for sx, sy in [(0, 20), (8, 20), (12, 20),
                   (16, 52), (24, 52), (28, 52)]:
        rect(sx, sy + 9, 4, 3, WHITE_SH)

    # ---- overlay: headband rim + apron frill ----
    rect(40, 8, 8, 1, TEAL_DK)         # hat overlay front rim
    rect(32, 8, 8, 1, TEAL_DK)
    rect(48, 8, 8, 1, TEAL_DK)
    rect(56, 8, 8, 1, TEAL_DK)
    rect(20, 36, 8, 1, WHITE)          # jacket overlay apron frill

    OUT.parent.mkdir(parents=True, exist_ok=True)
    im.save(OUT)
    print(OUT, im.size,
          hashlib.md5(OUT.read_bytes()).hexdigest())


if __name__ == "__main__":
    main()
