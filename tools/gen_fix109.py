#!/usr/bin/env python3
"""fix109: icon transparency (annihilate ray / silvary) + elucidator white fringe.

fix101 removed enclosed black background from the held textures but
skipped it for the 64px icons, so the bow grip disc and the silvary
guard oval stayed solid black in the inventory. Elucidator was matted
from white: semi edge pixels store white-blended RGB and transparent
pixels store white, showing as a white halo.
"""
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy import ndimage

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"


def bleed(a, band_px):
    alpha = a[:, :, 3]
    opaque = alpha > 200
    if not opaque.any():
        return a
    dist, idx = ndimage.distance_transform_edt(~opaque, return_indices=True)
    band = (alpha == 0) & (dist <= band_px)
    for ch in range(3):
        a[:, :, ch] = np.where(band, a[:, :, ch][idx[0], idx[1]], a[:, :, ch])
    a[(alpha == 0) & ~band] = 0
    return a


def clean_black_icon(im, dark_th, dark_min):
    a = np.array(im.convert("RGBA")).astype(np.float32)
    alpha, mx = a[:, :, 3], a[:, :, :3].max(axis=2)
    # enclosed black background (grip disc / guard oval)
    dark = (alpha > 120) & (mx < dark_th)
    lab, n = ndimage.label(dark)
    big = []
    if n:
        sizes = ndimage.sum(dark, lab, range(1, n + 1))
        big = [i + 1 for i, s in enumerate(sizes) if s >= dark_min]
    if not big:
        return im.convert("RGBA")  # already cleaned: stay idempotent
    if True:
        if big:
            bg = np.isin(lab, big)
            near = ndimage.binary_dilation(bg, iterations=2)
            ramp = np.clip((mx - 10) / 60.0, 0, 1) * 255
            alpha = np.where(near, np.minimum(alpha, ramp), alpha)
            alpha[bg] = 0
    # un-premultiply black-matted edge, steepen, drop leftover dark semi
    cov = np.clip(alpha / 255.0, 0.22, 1.0)
    semi = (alpha > 0) & (alpha < 250)
    for ch in range(3):
        a[:, :, ch] = np.where(semi, np.clip(a[:, :, ch] / cov, 0, 255), a[:, :, ch])
    alpha = np.clip((alpha - 30) / 185.0, 0, 1) * 255
    mx = a[:, :, :3].max(axis=2)
    alpha[(alpha > 0) & (alpha < 255) & (mx < 36)] = 0
    alpha = np.array(Image.fromarray(alpha.astype(np.uint8)).filter(
        ImageFilter.GaussianBlur(0.5))).astype(np.float32)
    alpha[alpha < 14] = 0
    alpha[alpha > 240] = 255
    a[:, :, 3] = alpha
    return Image.fromarray(bleed(a, 3).astype(np.uint8), "RGBA")


def clean_white(im, icon):
    a = np.array(im.convert("RGBA")).astype(np.float32)
    alpha = a[:, :, 3]
    # enclosed white background: the guard eye hole is the largest
    # near-white opaque blob fully ringed by opaque pixels (blade
    # highlights touch transparency, so their ring is not full)
    white = (alpha > 180) & (a[:, :, :3].min(axis=2) > 195)
    lab, n = ndimage.label(white)
    hole = None
    if n:
        sizes = ndimage.sum(white, lab, range(1, n + 1))
        for i, s in sorted(enumerate(sizes, 1), key=lambda t: -t[1]):
            if s < (3 if icon else 100):
                break
            comp = lab == i
            ring = ndimage.binary_dilation(comp, iterations=2) & ~comp
            if ring.any() and (alpha[ring] > 180).mean() >= 0.98:
                hole = comp
                break
    if hole is None:
        return im.convert("RGBA")  # already cleaned: stay idempotent
    near = ndimage.binary_dilation(hole, iterations=2 if icon else 6)
    mn0 = a[:, :, :3].min(axis=2)
    ramp = np.clip((215 - mn0) / 90.0, 0, 1) * 255
    alpha = np.where(near, np.minimum(alpha, ramp), alpha)
    alpha[hole] = 0
    a[:, :, 3] = alpha
    cov = np.clip(alpha / 255.0, 0.18, 1.0)
    semi = (alpha > 0) & (alpha < 250)
    # un-blend white background from semi edge pixels
    for ch in range(3):
        un = (a[:, :, ch] - (1 - cov) * 255.0) / cov
        a[:, :, ch] = np.where(semi, np.clip(un, 0, 255), a[:, :, ch])
    alpha = np.clip((alpha - (26 if icon else 34)) /
                    (190.0 if icon else 180.0), 0, 1) * 255
    mn = a[:, :, :3].min(axis=2)
    # leftover white background: still semi and near-white
    alpha[(alpha > 0) & (alpha < 255) & (mn > 222)] = 0
    alpha = np.array(Image.fromarray(alpha.astype(np.uint8)).filter(
        ImageFilter.GaussianBlur(0.5 if icon else 0.7))).astype(np.float32)
    alpha[alpha < 14] = 0
    alpha[alpha > 240] = 255
    a[:, :, 3] = alpha
    return Image.fromarray(bleed(a, 3 if icon else 16).astype(np.uint8), "RGBA")


def stats(name, im):
    a = np.array(im).astype(int)
    alpha = a[:, :, 3]
    print(f"  {name}: size={im.size} bbox={im.getchannel('A').getbbox()} "
          f"semi={int(((alpha > 0) & (alpha < 255)).sum())}")


def main():
    jobs = [
        ("annihilate_ray", lambda im: clean_black_icon(im, 65, 15)),
        ("silvary_eternity", lambda im: clean_black_icon(im, 45, 10)),
        ("elucidator", lambda im: clean_white(im, icon=True)),
        ("elucidator_held", lambda im: clean_white(im, icon=False)),
    ]
    outs = {}
    for name, fn in jobs:
        out = fn(Image.open(TEX / f"{name}.png"))
        stats(name, out)
        out.save(TEX / f"{name}.png", optimize=True)
        outs[name] = out

    # preview: before (/tmp backup if present) vs after, slot gray + magenta
    before_dir = Path("/tmp/fix109_before")
    names = ["annihilate_ray", "silvary_eternity", "elucidator"]
    S, lab = 300, 30
    prev = Image.new("RGB", (S * 3, (S + lab) * 2), (40, 40, 40))
    d = ImageDraw.Draw(prev)
    for row, (tag, get) in enumerate([
            ("before", lambda n: Image.open(before_dir / f"{n}.png")
             if (before_dir / f"{n}.png").exists() else outs[n]),
            ("after", lambda n: outs[n])]):
        for i, n in enumerate(names):
            x, y = i * S, row * (S + lab)
            bg = Image.new("RGB", (S, S), (139, 139, 139) if row == 0
                           else (255, 0, 255))
            t = get(n).convert("RGBA").resize((S, S), Image.NEAREST)
            bg.paste(t, (0, 0), t)
            prev.paste(bg, (x, y + lab))
            d.text((x + 6, y + 8), f"{tag} {n}", fill=(255, 255, 0))
    prev.save(ROOT / "preview_fix109_icons.png")
    print("preview saved")


if __name__ == "__main__":
    main()
