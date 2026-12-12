#!/usr/bin/env python3
"""Generate boss entity textures matching BossModel's UV layout.

512x256, vertical colour columns (see BossModel javadoc):
  PRI x=0 w=192, SEC x=192 w=96, DARK x=288 w=64, LIGHT x=352 w=64,
  ACC x=416 w=48, MET x=464 w=48.
Each column is a material colour with subtle deterministic noise/streaks,
so any box UV sub-rectangle inside its column looks like that material.
Eyes/gems/blades get their identity from geometry + ACC/MET columns.
"""
import hashlib
import os

from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources",
                   "assets", "saomod", "textures", "entity")
COLUMNS = [(0, 192), (192, 96), (288, 64), (352, 64), (416, 48), (464, 48)]
W, H = 512, 256

# boss id -> [PRI, SEC, DARK, LIGHT, ACC, MET] as (r, g, b)
PALETTES = {
    # fix19: colours sampled from the user-supplied boss images.
    # [PRI, SEC, DARK, LIGHT, ACC, MET]
    "xrphan_white_wyrm": [(176, 190, 205), (120, 145, 170), (52, 68, 92),
                          (238, 242, 248), (255, 40, 40), (200, 215, 230)],
    "illfang_kobold_lord": [(178, 52, 44), (92, 110, 62), (110, 44, 110),
                            (190, 215, 200), (255, 255, 240), (190, 195, 200)],
    "fatal_scythe": [(98, 52, 158), (120, 24, 44), (40, 22, 66),
                     (226, 220, 205), (255, 36, 36), (190, 215, 245)],
    "incarnate_of_radius": [(168, 26, 52), (240, 225, 230), (34, 30, 44),
                            (250, 246, 248), (255, 32, 48), (222, 172, 64)],
    "skull_reaper": [(228, 214, 200), (196, 178, 160), (70, 58, 50),
                     (246, 240, 228), (255, 32, 32), (215, 205, 190)],
    "gleam_eyes": [(30, 70, 200), (24, 40, 120), (14, 20, 60),
                   (205, 180, 140), (90, 225, 255), (40, 50, 160)],
    "nicholas_renegade": [(138, 34, 52), (74, 96, 66), (74, 50, 36),
                          (240, 230, 205), (255, 120, 140), (170, 185, 200)],
    "kagachi_samurai_lord": [(86, 90, 104), (216, 196, 160), (30, 30, 40),
                             (240, 240, 238), (220, 48, 40), (205, 212, 220)],
    "abyssal_horror": [(52, 62, 92), (96, 116, 150), (12, 14, 34),
                       (215, 225, 240), (255, 140, 20), (90, 170, 255)],
    "sword_golem": [(222, 170, 52), (240, 230, 205), (140, 96, 28),
                    (250, 240, 215), (178, 64, 255), (245, 225, 170)],
}


def shade(base, x, y, seed):
    """Deterministic subtle noise: +/-6% plus occasional darker speckle."""
    h = hashlib.md5(f"{seed}:{x // 4}:{y // 4}".encode()).digest()[0]
    factor = 0.94 + (h / 255.0) * 0.12
    if h > 242:  # speckle
        factor *= 0.82
    return tuple(max(0, min(255, int(c * factor))) for c in base) + (255,)


def main():
    os.makedirs(OUT, exist_ok=True)
    for boss, palette in PALETTES.items():
        img = Image.new("RGBA", (W, H))
        px = img.load()
        for (x0, width), base in zip(COLUMNS, palette):
            for x in range(x0, x0 + width):
                for y in range(H):
                    px[x, y] = shade(base, x, y, boss)
        path = os.path.join(OUT, boss + ".png")
        img.save(path)
        print("wrote", path, img.size)


if __name__ == "__main__":
    main()
