#!/usr/bin/env python3
"""fix92: sweep saber (スウィープセイバー) full-view held texture.

Source image-71b8b789.png (1024x1024, transparent, black-matte specks,
grip bottom-left, tip top-right) but the blade tip is CUT OFF at the
top edge (alpha run x=992..1022 on row 0, blade still ~34px wide).
The tip is reconstructed before placement: pad the canvas, then for
each step past the truncation cross-section, copy colours from a full
blade cross-section 55px back, tapering asymmetrically (spine side
stays straighter, cutting edge curves up to the point, centreline
shifts toward the spine) so the wavy fuller lines converge into the
point. Pommel is complete inside the frame.
Then shinki method at SAO-series 1024: grip baked at model (6.0,5.2),
geometry 0..16 front/back planes (fix42 UVs) + inset extruded core,
standard sword display. Inventory icon untouched (already matches).
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
import gen_fix30 as g  # noqa: E402
from gen_fix45 import fix42_model  # noqa: E402

g.CANVAS = 1024
g.GRIP_PX = (6.0 / 16 * 1024, (16 - 5.2) / 16 * 1024)

ROOT = Path(__file__).resolve().parent.parent
MEDIA = Path.home() / "workspace/user/media_library/image"
NAME = "sweep_saber"
PAD = 180
# coordinates in the padded canvas
SPEC = {"grip_src": (155 + PAD, 855 + PAD),
        "pommel": (15 + PAD, 1010 + PAD),
        "tip": (1050 + PAD, -64 + PAD)}


def reconstruct_tip(src):
    """Extend the truncated blade tip on a padded canvas."""
    canvas = Image.new("RGBA", (src.width + 2 * PAD, src.height + 2 * PAD),
                       (0, 0, 0, 0))
    canvas.alpha_composite(src, (PAD, PAD))
    arr = np.array(canvas).astype(np.float32)
    u = np.array([0.7071, -0.7071])          # along blade, toward tip
    v = np.array([0.7071, 0.7071])           # across, toward cutting edge
    c0 = np.array([1007 + PAD, 2 + PAD], float)   # truncation centre
    sample_c = c0 - u * 55                    # full-width cross-section
    half = 17.0
    length = 95.0
    # pixel grid over the tip bounding box
    tip_pt = c0 + u * length - v * 14
    x0, x1 = int(c0[0]) - 40, int(tip_pt[0]) + 30
    y0, y1 = int(tip_pt[1]) - 30, int(c0[1]) + 40
    ys, xs = np.mgrid[y0:y1, x0:x1].astype(np.float32)
    rel_x, rel_y = xs - c0[0], ys - c0[1]
    ds = rel_x * u[0] + rel_y * u[1]
    off = rel_x * v[0] + rel_y * v[1]
    t = np.clip(ds / length, 0, 1)
    centre_shift = -14 * t * t               # toward spine
    o = off - centre_shift
    half_spine = half * (1 - t ** 2.5)
    half_edge = half * (1 - t) ** 0.65
    inside = (ds >= -2) & (ds <= length) & (o >= -half_spine) & \
        (o <= half_edge)
    # distance to the nearer boundary for a ~1.5px AA ramp
    dist = np.minimum(o + half_spine, half_edge - o)
    dist = np.minimum(dist, length - ds)
    alpha = np.clip(dist / 1.5, 0, 1) * 255
    # colour: sample the full cross-section, stretched per side
    src_off = np.where(o < 0, o * half / np.maximum(half_spine, 0.5),
                       o * half / np.maximum(half_edge, 0.5))
    src_off = np.clip(src_off, -half, half)
    sx = sample_c[0] + src_off * v[0]
    sy = sample_c[1] + src_off * v[1]
    xi = np.clip(np.round(sx).astype(int), 0, arr.shape[1] - 1)
    yi = np.clip(np.round(sy).astype(int), 0, arr.shape[0] - 1)
    col = arr[yi, xi]
    region = arr[y0:y1, x0:x1]
    m = inside & (alpha > region[:, :, 3])
    region[m, :3] = col[m, :3]
    region[m, 3] = alpha[m]
    arr[y0:y1, x0:x1] = region
    return Image.fromarray(arr.astype(np.uint8), "RGBA")


def main():
    src = reconstruct_tip(Image.open(MEDIA / "image-71b8b789.png"))
    tex, grip = g.build_texture(src, SPEC)
    tex = g.polish_texture(tex)
    a = np.array(tex)[:, :, 3]
    print("size", tex.size, "alpha255", round(float((a == 255).mean()), 4),
          "mid", round(float(((a > 0) & (a < 255)).mean()), 4),
          "bbox", tex.getchannel("A").getbbox())
    tex.save(g.TEX / f"{NAME}_held.png", optimize=True)
    model = fix42_model(NAME, tex, grip)
    (g.MODEL / f"{NAME}_held.json").write_text(
        json.dumps(model, indent=2) + "\n")
    print("elements", len(model["elements"]))

    S = 460
    prev = Image.new("RGB", (S * 3, S + 60), (30, 30, 30))
    d = ImageDraw.Draw(prev)
    t = tex.resize((S, S), Image.LANCZOS)
    for col, bgc in enumerate([(20, 24, 60), (235, 235, 235), None]):
        bg = g.checker(S, S) if bgc is None else Image.new(
            "RGB", (S, S), bgc)
        bg.paste(t, (0, 0), t)
        prev.paste(bg, (col * S, 30))
    d.text((6, 8), "sweep_saber held 1024: dark / light / checker",
           fill=(255, 255, 0))
    gx = 2 * S + g.GRIP_PX[0] / 1024 * S
    gy = 30 + g.GRIP_PX[1] / 1024 * S
    d.ellipse([gx - 9, gy - 9, gx + 9, gy + 9], outline=(255, 0, 0), width=3)
    d.text((gx + 12, gy - 6), "grip -> model (6.0,5.2)", fill=(255, 0, 0))
    # tip zoom inset (top-right of the texture) on the light panel
    bb = tex.getchannel("A").getbbox()
    zoom = tex.crop((bb[2] - 220, bb[1], bb[2], bb[1] + 220))
    zoom = zoom.resize((220, 220), Image.NEAREST)
    zb = Image.new("RGB", (220, 220), (235, 235, 235))
    zb.paste(zoom, (0, 0), zoom)
    prev.paste(zb, (S + 10, 40))
    d.rectangle([S + 10, 40, S + 230, 260], outline=(255, 0, 0), width=2)
    d.text((S + 14, 264), "reconstructed tip (x1)", fill=(255, 0, 0))
    prev.save(ROOT / "preview_fix92_sweep_saber.png")
    print("preview saved")


if __name__ == "__main__":
    main()
