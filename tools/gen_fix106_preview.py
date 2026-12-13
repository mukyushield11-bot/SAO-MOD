#!/usr/bin/env python3
"""fix106 preview only: 16x16 versions close to the fix96 designs.

User direction: 16x16, but based on the fix96 sheet (each sword's own
colour / shape / category differences), not generic templates.
Implementation is on hold; this only renders a preview sheet.

Method: take each fix96 held texture (pixel-cleaned icon, dark outline),
crop to its silhouette, fit into a 15x15 box preserving aspect ratio
(handle anchored bottom-left, tip top-right, vanilla-item style),
alpha-weighted area downscale, hard alpha, per-sword palette snap so
the result reads as true 16x16 pixel art.
"""
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"

CATS = {
    "sword": ("small_sword short_sword bronze_sword steel_blade "
              "anneal_blade elven_stout_sword sword_of_eventide "
              "sword_of_volupta queens_knightsword stout_brand "
              "zanbatou").split(),
    "rapier": ("plain_rapier iron_rapier steel_rapier guards_rapier "
               "wind_fleuret taran_village_rapier chivalric_rapier "
               "wintry_stroke").split(),
    "dagger": ("table_knife nam_dagger dirk_of_agony ebon_dagger "
               "mate_chopper sword_breaker kitchen_knife "
               "incisive_kitchen_knife").split(),
    "curved": "scimitar saber_of_santaram_knights cutlass talwar pale_edge".split(),
    "great": "nodachi greatsword object_eraser".split(),
    "light": "muramasa_f9_pink nosada_n2".split(),
}
FIT = {"sword": 15, "rapier": 16, "dagger": 13, "curved": 15,
       "great": 16, "light": 16}  # per-category length in the 16x16 canvas
ALPHA_T = 85     # hard-alpha threshold after area downscale
COLORS = 9        # palette size per sword


def to_16(name, cat):
    src = Image.open(TEX / f"{name}_held.png").convert("RGBA")
    a = np.array(src).astype(np.float64)
    alpha = a[:, :, 3]
    ys, xs = np.where(alpha >= 128)
    x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    crop = a[y0:y1, x0:x1]
    h, w = crop.shape[:2]
    scale = FIT[cat] / max(w, h)
    nw, nh = max(1, round(w * scale)), max(1, round(h * scale))

    # premultiplied area-average downscale via PIL BOX on float planes
    prem = crop.copy()
    prem[:, :, :3] *= (crop[:, :, 3:4] / 255.0)
    planes = []
    for c in range(4):
        plane = Image.fromarray(prem[:, :, c].astype(np.float32), mode="F")
        planes.append(np.array(plane.resize((nw, nh), Image.BOX),
                               dtype=np.float64))
    small = np.dstack(planes)
    salpha = small[:, :, 3]
    rgb = np.zeros((nh, nw, 3))
    nz = salpha > 1
    rgb[nz] = small[nz, :3] * 255.0 / salpha[nz][:, None]
    mask = salpha >= ALPHA_T

    # keep only the largest connected component (drop downscale specks),
    # but keep components touching it diagonally (thin guards etc.)
    lab, n = ndimage.label(mask, structure=np.ones((3, 3)))
    if n > 1:
        sizes = ndimage.sum(mask, lab, range(1, n + 1))
        keep = lab == (1 + int(np.argmax(sizes)))
        # re-add small parts within 1px of the main body (guard details)
        near = ndimage.binary_dilation(keep, structure=np.ones((3, 3)))
        mask = keep | (mask & near)

    # slight saturation/contrast lift so colours survive at 16px
    grey = rgb.mean(axis=2, keepdims=True)
    rgb = np.clip(grey + (rgb - grey) * 1.18, 0, 255)
    rgb = np.clip((rgb - 128) * 1.08 + 128, 0, 255)

    # darken silhouette edge pixels: vanilla-style dark outline
    if cat not in ("rapier", "light"):
        cross = np.array([[0, 1, 0], [1, 1, 1], [0, 1, 0]])
        eroded = ndimage.binary_erosion(mask, structure=cross)
        edge = mask & ~eroded
        rgb[edge] = rgb[edge] * 0.55 + np.array([30, 34, 44]) * 0.45

    # palette snap (median cut on opaque pixels only)
    px = rgb[mask].astype(np.uint8)
    if len(px) > COLORS:
        strip = Image.fromarray(px.reshape(1, -1, 3))
        q = strip.quantize(colors=COLORS, method=Image.MEDIANCUT)
        pal = np.array(q.getpalette()[:COLORS * 3]).reshape(-1, 3)
        idx = np.array(q).reshape(-1)
        rgb[mask] = pal[idx]

    out = np.zeros((16, 16, 4), dtype=np.uint8)
    # anchor: handle bottom-left (1px margin left/bottom when it fits)
    ox = 0 if nw >= 16 else 1
    oy = 16 - nh
    if oy > 0:
        oy = max(0, oy - 0)  # tip side keeps the empty space at top
    sub = np.dstack([rgb, np.where(mask, 255, 0)]).astype(np.uint8)
    out[oy:oy + nh, ox:ox + nw] = sub
    return Image.fromarray(out, "RGBA"), src


def preview():
    items = [(n, c) for c, names in CATS.items() for n in names]
    cols = 7
    rows = math.ceil(len(items) / cols)
    cell = 230
    im = Image.new("RGB", (cols * cell, rows * (cell + 26) + 46),
                   (34, 38, 46))
    d = ImageDraw.Draw(im)
    d.text((10, 10), "fix106 preview: 16x16 based on fix96 designs "
           "(big = x12, top-right = actual 16x16, bottom-right = fix96)",
           fill=(255, 230, 150))
    for i, (name, cat) in enumerate(items):
        tex16, src = to_16(name, cat)
        x = (i % cols) * cell + 6
        y = 46 + (i // cols) * (cell + 26) + 6
        for cy in range(0, cell - 12, 18):
            for cx in range(0, cell - 12, 18):
                if (cx // 18 + cy // 18) % 2:
                    d.rectangle([x + cx, y + cy, x + cx + 17, y + cy + 17],
                                fill=(52, 56, 66))
        big = tex16.resize((192, 192), Image.NEAREST)
        im.paste(big, (x + 8, y + 8), big)
        # actual size, on a light patch so it reads at 1x
        d.rectangle([x + cell - 42, y + 4, x + cell - 18, y + 28],
                    fill=(200, 204, 212))
        im.paste(tex16, (x + cell - 38, y + 8), tex16)
        # fix96 source thumbnail for comparison
        thumb = src.resize((54, 54), Image.NEAREST)
        d.rectangle([x + cell - 66, y + cell - 72, x + cell - 10,
                     y + cell - 16], outline=(120, 126, 140))
        im.paste(thumb, (x + cell - 65, y + cell - 71), thumb)
        d.text((x, y + cell - 8), f"{name} ({cat})",
               fill=(255, 255, 160))
        cols_used = len({tuple(p) for p in
                         np.array(tex16).reshape(-1, 4) if p[3] > 0})
        print(f"{name} ({cat}) colours={cols_used}")
    path = ROOT / "preview_fix106_16x16_from_fix96.png"
    im.save(path)
    print("saved", path, im.size)


if __name__ == "__main__":
    preview()
