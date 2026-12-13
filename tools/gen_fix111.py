#!/usr/bin/env python3
"""fix111: elucidator held white residue, thorough removal (+ dark repulser check).

User: elucidator still shows white while held. fix109 un-blended semi
edge pixels and opened the guard eye hole, but opaque near-white pixels
just inside the silhouette survived: matte_white's ramp turned
mn~200-240 edge pixels semi, then the alpha steepening in
build_texture/polish made them opaque again with their white-blended
RGB intact, leaving a bright halo band along the blade/guard edge.
Dark repulser had the same issue milder (semi near-white + white RGB
in the transparent bleed band, visible as mipmap fringe).

Regenerate both from the supplied full-view art (same pose/grip/model
as fix100) with:
- wider white matte + white un-blending of semi pixels at source
- enclosed white holes (guard eye) removed at source
- post clean: bright neutral pixels in the outer 4px band are cut,
  semi near-white neutral pixels dropped, remaining opaque neutral
  near-white capped to light silver (elucidator mn<=195) so the
  blade edge reads silver, not white; dark repulser cap 215 and
  saturation guard keeps its cyan blade
- transparent band re-bled from cleaned colours, far transparent = 0
Icons regenerated from the cleaned held textures.
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy import ndimage

sys.path.insert(0, str(Path(__file__).parent))
import gen_fix30 as g  # noqa: E402
from gen_fix45 import fix42_model  # noqa: E402
from gen_fix100 import SWORDS, MEDIA, make_icon  # noqa: E402

g.CANVAS = 1024
g.GRIP_PX = (6.0 / 16 * 1024, (16 - 5.2) / 16 * 1024)
ROOT = Path(__file__).resolve().parent.parent
CAP = {"elucidator": 195, "dark_repulser": 215}


def matte_white2(src):
    arr = np.array(src.convert("RGB")).astype(np.float32)
    mn, mx = arr.min(axis=2), arr.max(axis=2)
    sat = mx - mn
    # background: edge-connected near-white neutral
    lab, _ = ndimage.label((mn >= 238) & (sat <= 18))
    border = set(np.unique(np.concatenate(
        [lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
    bg = np.isin(lab, list(border))
    # enclosed white holes (guard eye): near-white neutral blobs not
    # touching the border and fully ringed by non-white
    lab2, n2 = ndimage.label((mn >= 225) & (sat <= 22) & ~bg)
    if n2:
        sizes = ndimage.sum(np.ones_like(mn), lab2, range(1, n2 + 1))
        for i, s in enumerate(sizes, 1):
            if s < 60:
                continue
            comp = lab2 == i
            ring = ndimage.binary_dilation(comp, iterations=3) & ~comp
            if ring.any() and (mn[ring] < 225).mean() >= 0.9:
                bg |= comp
    near = ndimage.binary_dilation(bg, iterations=6)
    alpha = np.full(mn.shape, 255.0, np.float32)
    ramp = np.clip((246 - mn) / 70.0, 0, 1) * 255
    alpha = np.where(near, np.minimum(alpha, ramp), alpha)
    alpha[bg] = 0
    # un-blend white from semi pixels
    cov = np.clip(alpha / 255.0, 0.15, 1.0)
    semi = (alpha > 0) & (alpha < 250)
    for ch in range(3):
        un = (arr[:, :, ch] - (1 - cov) * 255.0) / cov
        arr[:, :, ch] = np.where(semi, np.clip(un, 0, 255), arr[:, :, ch])
    out = np.dstack([arr, alpha])
    out[alpha == 0] = 0
    return Image.fromarray(out.astype(np.uint8), "RGBA")


def clean_held(tex, cap):
    a = np.array(tex).astype(np.float32)
    alpha = a[:, :, 3]
    mn, mx = a[:, :, :3].min(axis=2), a[:, :, :3].max(axis=2)
    sat = mx - mn
    neutral_bright = (mn > 175) & (sat < 42)
    # outer band: distance from transparency
    dist = ndimage.distance_transform_edt(alpha >= 128)
    band = (alpha > 0) & (dist <= 4)
    # cut bright neutral fringe in the band (keep cyan: sat guard)
    cut = band & neutral_bright & (mn > 205)
    alpha[cut] = 0
    fade = band & neutral_bright & ~cut
    alpha[fade] *= np.clip((235 - mn[fade]) / 60.0, 0.15, 1.0)
    # semi near-white neutral anywhere -> drop
    alpha[(alpha > 0) & (alpha < 255) & (mn > 215) & (sat < 35)] = 0
    # cap remaining opaque neutral near-white to silver
    capmask = (alpha > 200) & (sat < 42) & (mn > cap)
    if capmask.any():
        scale = np.where(capmask, cap / np.maximum(mn, 1), 1.0)
        for ch in range(3):
            a[:, :, ch] *= scale
    # steepen alpha slightly, threshold
    alpha = np.array(Image.fromarray(alpha.astype(np.uint8)).filter(
        ImageFilter.GaussianBlur(0.6))).astype(np.float32)
    alpha = np.clip((alpha - 34) / 185.0, 0, 1) * 255
    # blur spreads alpha back over cut bright pixels: drop again
    mn, mx = a[:, :, :3].min(axis=2), a[:, :, :3].max(axis=2)
    alpha[(alpha > 0) & (alpha < 255) & (mn > 205) & (mx - mn < 42)] = 0
    alpha[alpha < 16] = 0
    alpha[alpha > 242] = 255
    a[:, :, 3] = alpha
    # re-bleed transparent band from cleaned opaque colours
    opaque = alpha > 200
    dist2, idx = ndimage.distance_transform_edt(~opaque,
                                                return_indices=True)
    band2 = (alpha == 0) & (dist2 <= 16)
    for ch in range(3):
        a[:, :, ch] = np.where(band2, a[:, :, ch][idx[0], idx[1]],
                               a[:, :, ch])
    a[(alpha == 0) & ~band2] = 0
    return Image.fromarray(a.astype(np.uint8), "RGBA")


def clean_icon(icon, cap):
    a = np.array(icon).astype(np.float32)
    alpha = a[:, :, 3]
    mn, mx = a[:, :, :3].min(axis=2), a[:, :, :3].max(axis=2)
    sat = mx - mn
    alpha[(alpha > 0) & (alpha < 255) & (mn > 205) & (sat < 42)] = 0
    capmask = (alpha > 200) & (sat < 42) & (mn > cap)
    if capmask.any():
        scale = np.where(capmask, cap / np.maximum(mn, 1), 1.0)
        for ch in range(3):
            a[:, :, ch] *= scale
    a[:, :, 3] = alpha
    a[alpha == 0] = 0
    return Image.fromarray(a.astype(np.uint8), "RGBA")


def stats(name, im):
    a = np.array(im).astype(int)
    al, mn = a[:, :, 3], a[:, :, :3].min(axis=2)
    sat = a[:, :, :3].max(axis=2) - mn
    print(f"  {name}: bbox={im.getchannel('A').getbbox()} "
          f"opaque_mn>220&sat<42={int(((al>200)&(mn>220)&(sat<42)).sum())} "
          f"semi_mn>215&sat<35={int(((al>0)&(al<255)&(mn>215)&(sat<35)).sum())} "
          f"semi={int(((al>0)&(al<255)).sum())}")


def main():
    results = []
    for name, spec in SWORDS.items():
        print(name)
        src = matte_white2(Image.open(MEDIA / spec["src"]))
        tex, grip = g.build_texture(src, spec)
        tex = g.polish_texture(tex)
        tex = clean_held(tex, CAP[name])
        stats(name + "_held", tex)
        tex.save(g.TEX / f"{name}_held.png", optimize=True)
        icon = clean_icon(make_icon(tex), CAP[name])
        stats(name + " icon", icon)
        icon.save(g.TEX / f"{name}.png", optimize=True)
        model = fix42_model(name, tex, grip)
        for e in model["elements"]:
            assert all(0 <= e["from"][i] < e["to"][i] <= 16
                       for i in range(3)), e
        (g.MODEL / f"{name}_held.json").write_text(
            json.dumps(model, indent=2) + "\n")
        print("  elements", len(model["elements"]))
        results.append((name, tex, icon))

    # preview: before (/tmp backup) vs after on magenta + dark, guard zoom
    before = Path("/tmp/fix111_before")
    S, lab = 440, 26
    prev = Image.new("RGB", (S * 4, S + lab), (30, 30, 30))
    d = ImageDraw.Draw(prev)
    for i, (name, tex, icon) in enumerate(results):
        old = Image.open(before / f"{name}_held.png").convert("RGBA") \
            if (before / f"{name}_held.png").exists() else tex
        for j, (tag, im, bgc) in enumerate([
                ("before magenta", old, (255, 0, 255)),
                ("after magenta", tex, (255, 0, 255))]):
            col = i * 2 + j
            bg = Image.new("RGB", (S, S), bgc)
            t = im.resize((S, S), Image.LANCZOS)
            bg.paste(t, (0, 0), t)
            # guard zoom inset (grip area) x3 nearest
            gx, gy = int(g.GRIP_PX[0]), int(g.GRIP_PX[1])
            crop = im.crop((gx - 90, gy - 190, gx + 150, gy + 50))
            crop = crop.resize((240, 240), Image.NEAREST)
            zbg = Image.new("RGB", (240, 240), (20, 24, 60))
            zbg.paste(crop, (0, 0), crop)
            bg.paste(zbg, (S - 248, S - 248))
            prev.paste(bg, (col * S, lab))
            d.text((col * S + 6, 6), f"{name} {tag} (+guard zoom)",
                   fill=(255, 255, 0))
    prev.save(ROOT / "preview_fix111_elucidator_white.png")
    print("preview saved")


if __name__ == "__main__":
    main()
