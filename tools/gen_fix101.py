#!/usr/bin/env python3
"""fix101: annihilate ray + silvary eternity black fringe removal.

Both were matted from black backgrounds, so semi-transparent edge
pixels store black-darkened (premultiplied) RGB, and fully transparent
pixels store pure black. In game that shows as a black fringe, made
worse by mipmaps averaging the black transparent RGB into the edge.

Fix, in place (placement/grip/model geometry untouched):
  1. un-premultiply semi pixels (divide RGB by coverage) to restore
     the true edge colour;
  2. steepen the alpha ramp and drop remaining near-black semi pixels
     (the leftover background), keeping thin parts (bow string);
  3. bleed opaque colour into the transparent band around the shape
     (alpha stays 0) so mipmaps no longer pull black into the edge.
Icons (64px) get a gentler version of the same treatment.
"""
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy import ndimage

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"

HELD = [
    "annihilate_ray_held", "annihilate_ray_pulling_0",
    "annihilate_ray_pulling_1", "annihilate_ray_pulling_2",
    "silvary_eternity_held", "silvary_eternity_katana_held",
    "silvary_eternity_spear_held", "silvary_eternity_scythe_held",
]
ICONS = ["annihilate_ray", "silvary_eternity"]


def clean(im, icon=False, dark_th=45, dark_min=300):
    a = np.array(im.convert("RGBA")).astype(np.float32)
    alpha = a[:, :, 3]
    if not icon:
        # enclosed background left inside the bow grip oval / guard:
        # large near-black opaque blobs are background, not shading
        # (real dark details are <~150px at 2048 in these textures)
        mx0 = a[:, :, :3].max(axis=2)
        dark = (alpha > 120) & (mx0 < dark_th)
        lab, n = ndimage.label(dark)
        if n:
            sizes = ndimage.sum(dark, lab, range(1, n + 1))
            big = [i + 1 for i, s in enumerate(sizes) if s >= dark_min]
            if big:
                bg = np.isin(lab, big)
                near = ndimage.binary_dilation(bg, iterations=4)
                ramp = np.clip((mx0 - 12) / 70.0, 0, 1) * 255
                alpha = np.where(near, np.minimum(alpha, ramp), alpha)
                alpha[bg] = 0
                a[:, :, 3] = alpha
    cov = np.clip(alpha / 255.0, 0.22, 1.0)
    semi = (alpha > 0) & (alpha < 250)
    for ch in range(3):
        a[:, :, ch] = np.where(semi, np.clip(a[:, :, ch] / cov, 0, 255),
                               a[:, :, ch])
    if icon:
        alpha = np.clip((alpha - 18) / 205.0, 0, 1) * 255
    else:
        alpha = np.clip((alpha - 38) / 172.0, 0, 1) * 255
    # leftover background: still semi-transparent and near-black
    mx = a[:, :, :3].max(axis=2)
    alpha[(alpha > 0) & (alpha < 255) & (mx < 32)] = 0
    # light AA, then hard floor/ceiling
    blur = 0.5 if icon else 0.7
    alpha = np.array(Image.fromarray(alpha.astype(np.uint8)).filter(
        ImageFilter.GaussianBlur(blur))).astype(np.float32)
    alpha[alpha < 12] = 0
    alpha[alpha > 242] = 255
    a[:, :, 3] = alpha
    # colour bleed into transparent band (mipmap black-halo guard)
    opaque = alpha > 200
    _, idx = ndimage.distance_transform_edt(~opaque, return_indices=True)
    dist = ndimage.distance_transform_edt(~opaque)
    band = (alpha == 0) & (dist <= (3 if icon else 24))
    for ch in range(3):
        a[:, :, ch] = np.where(band, a[:, :, ch][idx[0], idx[1]],
                               a[:, :, ch])
    a[(alpha == 0) & ~band] = 0
    return Image.fromarray(a.astype(np.uint8), "RGBA")


def checker(w, h, cell=16):
    bg = Image.new("RGB", (w, h), (255, 255, 255))
    d = ImageDraw.Draw(bg)
    for y in range(0, h, cell):
        for x in range(0, w, cell):
            if (x // cell + y // cell) % 2:
                d.rectangle([x, y, x + cell - 1, y + cell - 1],
                            fill=(190, 190, 190))
    return bg


def stats(name, im):
    a = np.array(im).astype(int)
    alpha, mx = a[:, :, 3], a[:, :, :3].max(axis=2)
    edge = (alpha > 0) & ~ndimage.binary_erosion(alpha > 0, iterations=3)
    print(f"  {name}: bbox={im.getchannel('A').getbbox()} "
          f"semi={int(((alpha > 0) & (alpha < 255)).sum())} "
          f"edge_dark_semi={int((edge & (alpha < 250) & (mx < 40)).sum())}")


def main():
    results = []
    for name in HELD + ICONS:
        im = Image.open(TEX / f"{name}.png")
        # bow frame pockets are gradient-black (up to ~65); silvary
        # shading is darker-edged, so keep its threshold strict
        if name.startswith("annihilate"):
            out = clean(im, icon=name in ICONS, dark_th=65, dark_min=150)
        else:
            out = clean(im, icon=name in ICONS)
        stats(name, out)
        out.save(TEX / f"{name}.png", optimize=True)
        if name in HELD:
            results.append((name, out))
    S = 380
    prev = Image.new("RGB", (S * 4, (S + 34) * 2), (40, 40, 40))
    d = ImageDraw.Draw(prev)
    for i, (name, tex) in enumerate(results):
        x, y = (i % 4) * S, (i // 4) * (S + 34)
        bg = checker(S, S) if i % 2 else Image.new("RGB", (S, S),
                                                   (255, 255, 255))
        t = tex.resize((S, S), Image.LANCZOS)
        bg.paste(t, (0, 0), t)
        prev.paste(bg, (x, y + 34))
        d.text((x + 6, y + 10), name, fill=(255, 255, 0))
    prev.save(ROOT / "preview_fix101_transparency.png")
    print("preview saved")


if __name__ == "__main__":
    main()
