#!/usr/bin/env python3
"""fix359: 武装集団 skins (3 roles, 64x64 player layout) +
銃スキン ticket icon (64x64). Idempotent (seeded)."""
import random
from PIL import Image, ImageDraw

ROOT = "src/main/resources/assets/saomod/textures"


def skin(path, base, vest, pants, mask, accent, seed):
    rng = random.Random(seed)
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    skin_tone = (198, 152, 112, 255)

    def box(x, y, w, h, color):
        d.rectangle([x, y, x + w - 1, y + h - 1], fill=color)

    # Head (8,8) face, sides/top/back around it.
    box(8, 0, 8, 8, mask)          # top (cap)
    box(16, 0, 8, 8, mask)         # bottom
    box(0, 8, 8, 8, skin_tone)     # right side
    box(8, 8, 8, 8, skin_tone)     # face
    box(16, 8, 8, 8, skin_tone)    # left side
    box(24, 8, 8, 8, mask)         # back
    box(8, 5, 8, 3, mask)          # cap brim band on face top
    # Eyes + mask over the lower face.
    box(9, 11, 2, 1, (30, 26, 24, 255))
    box(13, 11, 2, 1, (30, 26, 24, 255))
    box(8, 13, 8, 3, mask)
    box(0, 13, 8, 3, mask)
    box(16, 13, 8, 3, mask)
    # Torso (20,20) front 8x12, back (32,20), sides.
    box(20, 16, 8, 4, vest)
    box(28, 16, 8, 4, vest)
    box(16, 20, 4, 12, base)
    box(20, 20, 8, 12, vest)
    box(28, 20, 4, 12, base)
    box(32, 20, 8, 12, vest)
    # Chest rig straps + pouches + accent patch.
    box(21, 20, 1, 12, accent)
    box(26, 20, 1, 12, accent)
    box(20, 26, 8, 2, accent)
    box(22, 22, 4, 3, base)
    # Arms: right (44,20) front 4x12, left (36,52).
    for ax, ay in [(44, 20), (36, 52)]:
        box(ax - 4, ay, 4, 12, base)
        box(ax, ay, 4, 12, base)
        box(ax + 4, ay, 4, 12, base)
        box(ax + 8, ay, 4, 12, base)
        box(ax, ay + 9, 4, 3, skin_tone)   # hands
        box(ax, ay, 4, 2, vest)            # shoulder pad
    # Legs: right (4,20), left (20,52).
    for lx, ly in [(4, 20), (20, 52)]:
        box(lx - 4, ly, 4, 12, pants)
        box(lx, ly, 4, 12, pants)
        box(lx + 4, ly, 4, 12, pants)
        box(lx + 8, ly, 4, 12, pants)
        box(lx, ly + 9, 4, 3, (40, 34, 28, 255))  # boots
    # Camo blotches over clothes.
    for _ in range(260):
        x = rng.randrange(64)
        y = rng.randrange(16, 64)
        if img.getpixel((x, y))[3] == 0:
            continue
        c = rng.choice([base, vest, pants, accent])
        d.point((x, y), fill=c)
    # Hat overlay (40,8): cap top + brim.
    box(40, 0, 8, 8, mask)
    box(40, 8, 8, 2, mask)
    box(32, 8, 8, 2, mask)
    box(48, 8, 8, 2, mask)
    box(56, 8, 8, 2, mask)
    img.save(path)
    print(path)


def ticket(path):
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # Card.
    d.rounded_rectangle([6, 14, 58, 50], 4,
                        fill=(238, 242, 240, 255),
                        outline=(40, 46, 52, 255), width=3)
    # Teal header band like the robot shop cards.
    d.rectangle([9, 17, 55, 24], fill=(24, 190, 170, 255))
    # Gun silhouette.
    gun = (44, 50, 56, 255)
    d.rectangle([14, 32, 46, 36], fill=gun)          # body
    d.rectangle([46, 33, 54, 35], fill=gun)          # barrel
    d.rectangle([30, 28, 38, 32], fill=gun)          # sight
    d.polygon([(20, 36), (26, 36), (24, 44), (18, 44)], fill=gun)
    d.polygon([(36, 36), (41, 36), (40, 43), (36, 43)], fill=gun)
    # Skin colour stripes along the bottom.
    stripes = [(74, 93, 58), (194, 160, 107), (221, 229, 234),
               (242, 139, 180), (217, 166, 46), (53, 182, 242)]
    for i, c in enumerate(stripes):
        x = 10 + i * 8
        d.rectangle([x, 45, x + 6, 48], fill=c + (255,))
    img.save(path)
    print(path)


if __name__ == "__main__":
    skin(f"{ROOT}/entity/armed_rifleman.png",
         (74, 93, 58, 255), (52, 66, 42, 255), (62, 72, 50, 255),
         (44, 54, 38, 255), (36, 42, 30, 255), 3591)
    skin(f"{ROOT}/entity/armed_shotgunner.png",
         (52, 54, 60, 255), (34, 36, 42, 255), (44, 44, 50, 255),
         (24, 25, 30, 255), (120, 40, 36, 255), 3592)
    skin(f"{ROOT}/entity/armed_leader.png",
         (70, 58, 48, 255), (46, 38, 32, 255), (54, 48, 42, 255),
         (150, 30, 30, 255), (190, 40, 36, 255), 3593)
    ticket(f"{ROOT}/item/gun_skin_ticket.png")
