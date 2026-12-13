#!/usr/bin/env python3
"""Programmatic placeholder textures for materials / base weapons / anvil block,
plus Hecate II extraction from reference/hecate2_versions.png (wood-stock version).
All output is 64x64 transparent PNG.
"""
import os
from collections import Counter
import numpy as np
from PIL import Image, ImageDraw

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ITEM_OUT = os.path.join(BASE, "src/main/resources/assets/saomod/textures/item")
BLOCK_OUT = os.path.join(BASE, "src/main/resources/assets/saomod/textures/block")
os.makedirs(ITEM_OUT, exist_ok=True)
os.makedirs(BLOCK_OUT, exist_ok=True)


def canvas():
    return Image.new("RGBA", (64, 64), (0, 0, 0, 0))


def save(img, name, block=False):
    img.save(os.path.join(BLOCK_OUT if block else ITEM_OUT, name + ".png"))
    print(name, "ok")


def ingot(name, main, light, dark):
    img = canvas(); d = ImageDraw.Draw(img)
    d.polygon([(14, 42), (24, 26), (48, 26), (54, 42)], fill=dark)
    d.polygon([(24, 26), (48, 26), (44, 34), (20, 34)], fill=light)
    d.polygon([(14, 42), (20, 34), (44, 34), (54, 42)], fill=main)
    d.line([(20, 34), (44, 34)], fill=light, width=2)
    save(img, name)


def log_item(name, bark, dark, ring):
    img = canvas(); d = ImageDraw.Draw(img)
    d.rectangle([18, 14, 46, 54], fill=bark, outline=dark, width=3)
    for x in (24, 32, 40):
        d.line([(x, 16), (x, 52)], fill=dark, width=3)
    d.ellipse([18, 6, 46, 22], fill=ring, outline=dark, width=3)
    d.ellipse([26, 10, 38, 18], outline=dark, width=2)
    save(img, name)


def sword(name, blade, edge, guard, grip, width=7, curve=0):
    img = canvas(); d = ImageDraw.Draw(img)
    # blade diagonal bottom-left -> top-right
    tip = (56, 8)
    base = (26, 38)
    perp = (width // 2, width // 2)
    pts = [(base[0] - perp[0], base[1] - perp[1]),
           (tip[0] - 6 + curve, tip[1] + 6),
           tip,
           (base[0] + perp[0], base[1] + perp[1])]
    d.polygon(pts, fill=blade, outline=(20, 20, 26, 255))
    d.line([base, (tip[0] - 3, tip[1] + 3)], fill=edge, width=2)
    # guard
    d.line([(18, 30), (34, 46)], fill=guard, width=6)
    d.ellipse([23, 35, 31, 43], fill=guard, outline=(20, 20, 26, 255))
    # grip + pommel
    d.line([(24, 40), (12, 52)], fill=grip, width=6)
    d.ellipse([6, 50, 15, 59], fill=guard, outline=(20, 20, 26, 255))
    save(img, name)


def hecate():
    src = Image.open(os.path.join(BASE, "reference", "hecate2_versions.png")).convert("RGB")
    panel = src.crop((576, 62, 576 + 512, 62 + 512))  # right panel, wood stock
    arr = np.asarray(panel)
    # 8x preview: sample centre of each 8x8 block to recover the 64x64 original.
    small = arr[4::8, 4::8]
    assert small.shape == (64, 64, 3), small.shape
    colors = Counter(map(tuple, small.reshape(-1, 3)))
    checker = [c for c, _ in colors.most_common(2)]
    alpha = np.full((64, 64), 255, dtype=np.uint8)
    for c in checker:
        alpha[np.abs(small.astype(int) - np.array(c)).sum(axis=2) < 24] = 0
    rgba = np.dstack([small, alpha])
    save(Image.fromarray(rgba, "RGBA"), "hecate_ii")


def main():
    ingot("gigas_cedar_ingot", (96, 64, 40, 255), (150, 108, 66, 255), (58, 38, 22, 255))
    ingot("large_mirror_ingot", (176, 216, 232, 255), (240, 252, 255, 255), (110, 150, 176, 255))
    ingot("black_iron_ingot", (52, 46, 66, 255), (104, 92, 128, 255), (26, 22, 36, 255))
    ingot("crystallite_ingot", (120, 220, 240, 255), (220, 252, 255, 255), (52, 140, 180, 255))
    log_item("gigas_cedar_log", (84, 58, 36, 255), (48, 32, 18, 255), (196, 160, 110, 255))
    log_item("fragrant_olive_log", (150, 116, 52, 255), (92, 66, 26, 255), (240, 204, 120, 255))

    # System clock needle
    img = canvas(); d = ImageDraw.Draw(img)
    d.line([(16, 52), (50, 14)], fill=(210, 220, 235, 255), width=4)
    d.line([(16, 52), (50, 14)], fill=(120, 200, 255, 255), width=2)
    d.ellipse([10, 44, 24, 58], outline=(212, 175, 55, 255), width=4)
    d.ellipse([15, 49, 19, 53], fill=(212, 175, 55, 255))
    save(img, "system_clock_needle")

    # Large mirror
    img = canvas(); d = ImageDraw.Draw(img)
    d.ellipse([12, 6, 52, 50], fill=(190, 226, 242, 255), outline=(212, 175, 55, 255), width=5)
    d.line([(22, 40), (38, 14)], fill=(255, 255, 255, 220), width=5)
    d.line([(30, 44), (44, 22)], fill=(255, 255, 255, 160), width=3)
    d.rectangle([29, 50, 35, 60], fill=(212, 175, 55, 255))
    save(img, "large_mirror")

    # Black lily
    img = canvas(); d = ImageDraw.Draw(img)
    d.line([(32, 34), (32, 60)], fill=(40, 90, 50, 255), width=4)
    for dx, dy in [(-16, -8), (16, -8), (-10, -18), (10, -18), (0, -22)]:
        d.ellipse([32 + dx - 7, 30 + dy - 10, 32 + dx + 7, 30 + dy + 8],
                  fill=(46, 30, 72, 255), outline=(120, 80, 170, 255), width=2)
    d.ellipse([27, 24, 37, 34], fill=(150, 90, 200, 255))
    save(img, "black_lily")

    # SA core
    img = canvas(); d = ImageDraw.Draw(img)
    d.ellipse([10, 10, 54, 54], fill=(90, 200, 255, 90))
    d.ellipse([16, 16, 48, 48], fill=(60, 140, 230, 255), outline=(200, 240, 255, 255), width=3)
    d.ellipse([24, 24, 40, 40], fill=(230, 250, 255, 255))
    d.polygon([(32, 4), (36, 16), (32, 12), (28, 16)], fill=(255, 220, 120, 255))
    save(img, "sa_core")

    # Base weapons (placeholder art; lambent light is a thin rapier)
    sword("lambent_light", (238, 240, 246, 255), (255, 255, 255, 255),
          (196, 60, 70, 255), (90, 40, 44, 255), width=4)
    sword("sweep_saber", (150, 220, 170, 255), (230, 255, 235, 255),
          (212, 175, 55, 255), (40, 80, 50, 255), width=7, curve=4)
    hecate()

    # Lisbeth's anvil block texture: vanilla anvil iron gray + light-blue
    # line (fix193; canonical generator is tools/gen_fix193.py)
    img = Image.new("RGBA", (64, 64), (108, 110, 114, 255)); d = ImageDraw.Draw(img)
    for y in range(0, 64, 8):
        d.line([(0, y), (64, y)], fill=(82, 84, 88, 255), width=2)
    d.rectangle([0, 0, 63, 10], fill=(140, 142, 146, 255))
    d.rectangle([0, 27, 63, 30], fill=(111, 199, 238, 255))
    d.rectangle([0, 54, 63, 63], fill=(70, 72, 76, 255))
    save(img, "lisbeth_anvil", block=True)


if __name__ == "__main__":
    main()
