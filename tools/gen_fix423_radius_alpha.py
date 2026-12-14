#!/usr/bin/env python3
"""fix423: An Incarnate of the Radius alpha, smoother still.

fix414 used the standard white matte + alpha re-steepening at 1024,
which left a jagged dotted white fringe on this pale silver blade.
fix419 (1024) still looked rough in game: item models render cutout,
so the binary contour stair-steps. fix423:
- held texture 1024 -> 2048 (shinki resolution), icon 64 -> 128
- signed-distance field gaussian-smoothed before thresholding, so the
  contour itself (not just alpha) loses its stair steps
- wider alpha ramp (~3px at 2048) + edge colour pulled toward the
  nearest interior colour (no bright white fringe on dark bg)
- rotate/place at 4096, premultiplied downsample to held 2048
Grip/length/model unchanged from fix414. Idempotent.
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image
from scipy import ndimage

sys.path.insert(0, str(Path(__file__).parent))
import gen_fix30 as g  # noqa: E402
from gen_fix45 import fix42_model  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
MEDIA = Path.home() / "workspace/user/media_library/image"
SPEC = {"src": "image-b26ea9cb.png", "grip_src": (215, 835),
        "pommel": (105, 975), "tip": (955, 75)}
SS = 2                      # canvas supersample factor
CANVAS = 2048
GRIP_PX = (6.0 / 16 * CANVAS, (16 - 5.2) / 16 * CANVAS)


MS = 4                      # matte supersample vs source


def smooth_matte(src):
    """RGBA at MS x source size with distance-smoothed alpha."""
    big = src.convert("RGB").resize(
        (src.width * MS, src.height * MS), Image.LANCZOS)
    arr = np.array(big).astype(np.float32)
    mn = arr.min(axis=2)
    # background: edge-connected near-white
    # 235 (not 244): the source has a pale-cyan glow halo (min ~239)
    # around the blade; it must count as background or it becomes a
    # thick white fringe. The dark outline (~158) stops the flood,
    # so the near-white blade interior stays foreground.
    lab, _ = ndimage.label(mn >= 235)
    border = set(np.unique(np.concatenate(
        [lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
    bg = np.isin(lab, list(border))
    fg = ~bg
    # keep largest component (drop glow specks), fill pinholes
    lab2, n = ndimage.label(fg)
    sizes = ndimage.sum(fg, lab2, range(1, n + 1))
    fg = lab2 == (np.argmax(sizes) + 1)
    fg = ndimage.binary_closing(fg, iterations=MS)
    # signed distance (px at SS scale): + inside, - outside
    dist = (ndimage.distance_transform_edt(fg)
            - ndimage.distance_transform_edt(~fg))
    # gaussian-smooth the distance field itself: the binary cutout
    # contour in game then follows a smooth curve, no stair steps
    dist = ndimage.gaussian_filter(dist, sigma=MS * 1.1)
    # alpha ramps over ~12 MS px = 3 final px at 2048, centred inside
    # the matte edge to eat the white fringe
    alpha = np.clip((dist - 2.0) / 12.0 + 0.5, 0, 1)
    alpha = alpha * alpha * (3 - 2 * alpha)  # smoothstep
    # decontaminate: unblend white where semi-transparent
    a = np.maximum(alpha, 1e-3)[:, :, None]
    rgb = np.clip((arr - (1 - a) * 255.0) / a, 0, 255)
    # only trust unblend in the band; deep interior keeps source colour
    band = (alpha > 0) & (alpha < 0.999)
    out_rgb = np.where(band[:, :, None], rgb, arr)
    # pull band colour toward nearest deep-interior colour so the
    # edge reads as outline, not bright white, on dark backgrounds
    deep = dist > MS * 2.5
    _, idx = ndimage.distance_transform_edt(~deep, return_indices=True)
    inner = arr[idx[0], idx[1]]
    pull = np.where(band, (1 - alpha) * 0.75, 0)[:, :, None]
    out_rgb = out_rgb * (1 - pull) + inner * pull
    out = np.dstack([out_rgb, alpha * 255]).astype(np.uint8)
    out[alpha == 0] = 0
    return Image.fromarray(out, "RGBA")


def build(src_rgba):
    """Rotate axis to 45deg and place grip-anchored, all at SS scale."""
    pommel = tuple(v * MS for v in SPEC["pommel"])
    tip = tuple(v * MS for v in SPEC["tip"])
    grip_src = tuple(v * MS for v in SPEC["grip_src"])
    axis = math.degrees(math.atan2(pommel[1] - tip[1], tip[0] - pommel[0]))
    rot = 45.0 - axis
    cx, cy = src_rgba.width / 2, src_rgba.height / 2
    im = src_rgba.rotate(rot, resample=Image.BICUBIC, expand=True)
    th = math.radians(rot)
    gx, gy = grip_src[0] - cx, grip_src[1] - cy
    grip = [gx * math.cos(th) + gy * math.sin(th) + im.width / 2,
            -gx * math.sin(th) + gy * math.cos(th) + im.height / 2]
    bbox = im.getchannel("A").getbbox()
    im = im.crop(bbox)
    grip = [grip[0] - bbox[0], grip[1] - bbox[1]]
    src_len = math.hypot(tip[0] - pommel[0], tip[1] - pommel[1])
    scale = g.TARGET_LEN_UNITS * (CANVAS * SS / 16) / src_len
    im = im.resize((round(im.width * scale), round(im.height * scale)),
                   Image.LANCZOS)
    canvas = Image.new("RGBA", (CANVAS * SS, CANVAS * SS), (0, 0, 0, 0))
    off = (round(GRIP_PX[0] * SS - grip[0] * scale),
           round(GRIP_PX[1] * SS - grip[1] * scale))
    canvas.alpha_composite(im, off)
    return canvas


def downsample_premul(im, size):
    arr = np.array(im).astype(np.float32) / 255.0
    premul = np.dstack([arr[:, :, :3] * arr[:, :, 3:4], arr[:, :, 3]])
    small = np.array(Image.fromarray(
        (premul * 255).astype(np.uint8), "RGBA").resize(
            (size, size), Image.LANCZOS)).astype(np.float32) / 255.0
    a = np.clip(small[:, :, 3], 0, 1)
    rgb = np.where(a[:, :, None] > 1e-3,
                   small[:, :, :3] / np.maximum(a, 1e-3)[:, :, None], 0)
    out = np.dstack([np.clip(rgb, 0, 1), a]) * 255
    out[a == 0] = 0
    return Image.fromarray(out.astype(np.uint8), "RGBA")


def despeckle(tex):
    arr = np.array(tex)
    al = arr[:, :, 3]
    lab, n = ndimage.label(al > 20)
    sizes = ndimage.sum(al > 20, lab, range(1, n + 1))
    keep = ndimage.binary_dilation(
        lab == (np.argmax(sizes) + 1), iterations=2)
    arr[~keep] = 0
    return Image.fromarray(arr, "RGBA")


def bleed(tex):
    """Colour-bleed opaque colour into transparent px (mipmap fringe)."""
    arr = np.array(tex).astype(np.float32)
    al = arr[:, :, 3]
    opaque = al > 200
    _, idx = ndimage.distance_transform_edt(~opaque, return_indices=True)
    low = al <= 40
    for ch in range(3):
        arr[:, :, ch] = np.where(
            low, arr[:, :, ch][idx[0], idx[1]], arr[:, :, ch])
    return Image.fromarray(arr.astype(np.uint8), "RGBA")


def make_icon(tex):
    cropped = tex.crop(tex.getchannel("A").getbbox())
    icon = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    fitted = cropped.copy()
    fitted.thumbnail((124, 124), Image.LANCZOS)
    icon.alpha_composite(fitted, ((128 - fitted.width) // 2,
                                  (128 - fitted.height) // 2))
    return icon


def main():
    src = Image.open(MEDIA / SPEC["src"])
    canvas = build(smooth_matte(src))
    tex = bleed(despeckle(downsample_premul(canvas, CANVAS)))
    a = np.array(tex)[:, :, 3]
    print("held", tex.size, "alpha255", int((a == 255).sum()),
          "mid", int(((a > 0) & (a < 255)).sum()),
          "bbox", tex.getchannel("A").getbbox())
    assert tex.size == (2048, 2048)
    assert tex.getchannel("A").getbbox() is not None
    tex.save(g.TEX / "an_incarnate_of_the_radius_held.png", optimize=True)
    icon = make_icon(tex)
    icon.save(g.TEX / "an_incarnate_of_the_radius.png", optimize=True)
    print("icon", icon.size, "bbox", icon.getchannel("A").getbbox())
    # model unchanged in shape; regenerate core from new alpha
    g.CANVAS = CANVAS
    model = fix42_model("an_incarnate_of_the_radius", tex, GRIP_PX)
    for e in model["elements"]:
        assert all(0 <= e["from"][i] < e["to"][i] <= 16
                   for i in range(3)), e
    (g.MODEL / "an_incarnate_of_the_radius_held.json").write_text(
        json.dumps(model, indent=2) + "\n")
    print("held model elements", len(model["elements"]))


if __name__ == "__main__":
    main()
