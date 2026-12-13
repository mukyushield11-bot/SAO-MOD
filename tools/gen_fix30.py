#!/usr/bin/env python3
"""fix30: blue rose / red rose sword full-view image as held textures.

Source image-25f6741d.png (1344x756): left = blue rose, right = red
rose, transparent, grip bottom-left, tip top-right, identical pose
(axis 48.8deg, measured by PCA). Shinki series standard = night sky
sword fix28 method:
- split the two components, strict transparency (largest component,
  steep alpha ramp, colour bleed into transparent pixels for mipmaps)
- rotate axis to 45deg (vanilla diamond-sword diagonal), place into a
  2048x2048 held texture with the grip BAKED at model (6.0, 5.2) =
  px (768, 1382), sword length ~13.9 model units like fix29 night
- canonical geometry strictly 0..16 (fix29 crossed-swords fix: no
  geometry shift): front plane south face only, back plane north
  face only, inset extruded core (192 grid, eroded one cell, side
  faces only) for thickness
- display identical to fix29 night sky sword (third 2.215, first
  1.119 with compensated translations; grip-in-hand / first-person
  apparent size maintained)
Inventory icons untouched. Freeze effects etc. are code-side, unchanged.
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy import ndimage

sys.path.insert(0, str(Path(__file__).parent))
from gen_fix27 import greedy_rects  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"
SRC = Path.home() / "workspace/user/media_library/image/image-25f6741d.png"
CANVAS = 2048
GRIP_TARGET = (6.0, 5.2)
GRID = 192

# measured on source: pommel/tip extremes and grip midpoint (proj -350
# on the PCA axis from centroid), blue; red is the same pose +672 x.
SWORDS = {
    "blue_rose_sword": {"comp": 0, "grip_src": (87, 668),
                        "pommel": (30, 729), "tip": (644, 28)},
    "red_rose_sword": {"comp": 1, "grip_src": (759, 668),
                       "pommel": (702, 729), "tip": (1316, 28)},
}

# identical to fix29 night sky sword display (compensated translations)
DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, -90, 55],
                              "translation": [-0.953, 4.667, 1.331],
                              "scale": [2.215, 2.215, 2.215]},
    "thirdperson_lefthand": {"rotation": [0, 90, -55],
                             "translation": [0.953, 4.667, -0.331],
                             "scale": [2.215, 2.215, 2.215]},
    "firstperson_righthand": {"rotation": [0, -90, 25],
                              "translation": [0.753, 4.009, 1.768],
                              "scale": [1.119, 1.119, 1.119]},
    "firstperson_lefthand": {"rotation": [0, 90, -25],
                             "translation": [1.507, 4.009, 0.492],
                             "scale": [1.119, 1.119, 1.119]},
    "ground": {"translation": [0, 2, 0], "scale": [0.979, 0.979, 0.979]},
    "fixed": {"rotation": [0, 180, 0], "scale": [1.399, 1.399, 1.399]},
    "gui": {"rotation": [30, 225, 0], "scale": [1.189, 1.189, 1.189]},
}
GRIP_PX = (GRIP_TARGET[0] / 16 * CANVAS, (16 - GRIP_TARGET[1]) / 16 * CANVAS)
TARGET_LEN_UNITS = 13.9  # fix29 night sword length in model units


def split_components(im):
    """Return the two sword crops (largest alpha components, x order)."""
    a = np.array(im)[:, :, 3]
    lab, n = ndimage.label(a > 80)
    sizes = ndimage.sum(a > 80, lab, range(1, n + 1))
    order = np.argsort(sizes)[::-1][:2]
    comps = []
    for idx in order:
        ys, xs = np.where(lab == idx + 1)
        comps.append((xs.min(), idx + 1))
    comps.sort()
    out = []
    arr = np.array(im)
    for _, label in comps:
        keep = ndimage.binary_dilation(lab == label, iterations=2)
        one = arr.copy()
        one[~keep] = 0
        out.append(Image.fromarray(one, "RGBA"))
    return out


def clean(im):
    a = np.array(im).astype(np.float32)
    al = a[:, :, 3]
    lab, n = ndimage.label(al > 80)
    sizes = ndimage.sum(al > 80, lab, range(1, n + 1))
    keep = lab == (np.argmax(sizes) + 1)
    keep = ndimage.binary_dilation(keep, iterations=2)
    al[~keep] = 0
    al = np.clip((al - 40) / (200 - 40), 0, 1)
    al = al * al * (3 - 2 * al)
    a[:, :, 3] = al * 255
    a[al == 0] = 0
    return Image.fromarray(a.astype(np.uint8), "RGBA")


def build_texture(src_im, spec):
    im = clean(src_im)
    pommel, tip = spec["pommel"], spec["tip"]
    axis = math.degrees(math.atan2(pommel[1] - tip[1], tip[0] - pommel[0]))
    rot = 45.0 - axis
    print(f"  source axis {axis:.1f}deg, rotate {rot:.1f}deg")
    cx, cy = im.width / 2, im.height / 2
    im = im.rotate(rot, resample=Image.BICUBIC, expand=True)
    th = math.radians(rot)
    gx, gy = spec["grip_src"][0] - cx, spec["grip_src"][1] - cy
    rx = gx * math.cos(th) + gy * math.sin(th)
    ry = -gx * math.sin(th) + gy * math.cos(th)
    grip = [rx + im.width / 2, ry + im.height / 2]
    bbox = im.getchannel("A").getbbox()
    im = im.crop(bbox)
    grip = [grip[0] - bbox[0], grip[1] - bbox[1]]
    # place grip-anchored: sword length TARGET_LEN_UNITS, grip baked at
    # GRIP_PX (fix29 canonical; geometry stays 0..16, no model shift)
    src_len = math.hypot(tip[0] - pommel[0], tip[1] - pommel[1])
    scale = TARGET_LEN_UNITS * (CANVAS / 16) / src_len
    nw, nh = round(im.width * scale), round(im.height * scale)
    im = im.resize((nw, nh), Image.LANCZOS)
    off = (round(GRIP_PX[0] - grip[0] * scale),
           round(GRIP_PX[1] - grip[1] * scale))
    canvas = Image.new("RGBA", (CANVAS, CANVAS), (0, 0, 0, 0))
    canvas.alpha_composite(im, off)
    grip = GRIP_PX
    bb = canvas.getchannel("A").getbbox()
    print(f"  place scale {scale:.3f} bbox {bb}")
    assert bb[0] >= 0 and bb[1] >= 0 and bb[2] <= CANVAS and bb[3] <= CANVAS
    # re-steepen alpha after transforms
    arr = np.array(canvas).astype(np.float32)
    al = arr[:, :, 3] / 255.0
    lab, n = ndimage.label(al > 0.35)
    sizes = ndimage.sum(al > 0.35, lab, range(1, n + 1))
    keep = ndimage.binary_dilation(lab == (np.argmax(sizes) + 1),
                                    iterations=4)
    al[~keep] = 0
    al = np.clip((al - 0.18) / 0.64, 0, 1)
    arr[:, :, 3] = al * 255
    arr[al == 0] = 0
    tex = Image.fromarray(arr.astype(np.uint8), "RGBA")
    print(f"  grip in {CANVAS} texture:", [round(v) for v in grip])
    return tex, grip


def polish_texture(tex):
    """fix28 polish scaled to 2048: speck removal, ~2px AA edge,
    colour bleed into transparent pixels (mipmap fringe)."""
    arr = np.array(tex).astype(np.float32)
    al = arr[:, :, 3]
    lab, n = ndimage.label(al > 40)
    sizes = ndimage.sum(al > 40, lab, range(1, n + 1))
    keep = ndimage.binary_dilation(lab == (np.argmax(sizes) + 1),
                                    iterations=6)
    al[~keep] = 0
    al_im = Image.fromarray(al.astype(np.uint8)).filter(
        ImageFilter.GaussianBlur(1.8))
    al = np.array(al_im).astype(np.float32)
    al[al < 12] = 0
    al[al > 242] = 255
    arr[:, :, 3] = al
    opaque = al > 200
    _, idx = ndimage.distance_transform_edt(~opaque, return_indices=True)
    bleed = al <= 40
    for ch in range(3):
        nearest = arr[:, :, ch][idx[0], idx[1]]
        arr[:, :, ch] = np.where(bleed, nearest, arr[:, :, ch])
    return Image.fromarray(arr.astype(np.uint8), "RGBA")


def model(name, tex, grip):
    alpha = np.array(tex)[:, :, 3]
    elements = [
        # front plane: south (outward +z) face only
        # fix42/fix144: south uv [0,0,16,16], north [16,0,0,16];
        # the swapped pair mirrors planes against the core (crossed look).
        {"from": [0, 0, 8.28], "to": [16, 16, 8.32],
         "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#all"}}},
        # back plane: north (outward -z) face only
        {"from": [0, 0, 7.68], "to": [16, 16, 7.72],
         "faces": {"north": {"uv": [16, 0, 0, 16], "texture": "#all"}}},
    ]
    small = np.array(Image.fromarray(alpha).resize((GRID, GRID), Image.BOX))
    mask = ndimage.binary_erosion(small > 110, iterations=1)
    rects = greedy_rects(mask)
    cell = 16.0 / GRID
    for c0, r0, c1, r1 in rects:
        x0, x1 = c0 * cell, (c1 + 1) * cell
        y1, y0 = 16 - r0 * cell, 16 - (r1 + 1) * cell
        u0, u1 = c0 / GRID * 16, (c1 + 1) / GRID * 16
        v0, v1 = r0 / GRID * 16, (r1 + 1) / GRID * 16
        faces = {
            "west": {"uv": [u0, v0, min(u0 + 0.3, 16), v1],
                     "texture": "#all"},
            "east": {"uv": [max(u1 - 0.3, 0), v0, u1, v1],
                     "texture": "#all"},
            "up": {"uv": [u0, v0, u1, min(v0 + 0.3, 16)],
                   "texture": "#all"},
            "down": {"uv": [u0, max(v1 - 0.3, 0), u1, v1],
                     "texture": "#all"},
        }
        elements.append({"from": [round(x0, 3), round(y0, 3), 7.75],
                         "to": [round(x1, 3), round(y1, 3), 8.25],
                         "faces": faces})
    for e in elements:
        assert all(0 <= e["from"][i] < e["to"][i] <= 16 for i in range(3)), e
    print(f"  elements {len(elements)} (2 planes + {len(rects)} core), "
          "all in 0..16")
    return {"textures": {"all": f"saomod:item/{name}_held",
                         "particle": f"saomod:item/{name}_held"},
            "elements": elements, "display": DISPLAY}


def checker(w, h, s=16):
    im = Image.new("RGB", (w, h), (255, 255, 255))
    d = ImageDraw.Draw(im)
    for y in range(0, h, s):
        for x in range(0, w, s):
            if (x // s + y // s) % 2:
                d.rectangle([x, y, x + s - 1, y + s - 1],
                            fill=(190, 190, 190))
    return im


def preview(results):
    S = 460
    prev = Image.new("RGB", (S * 3, S * 2 + 60), (30, 30, 30))
    d = ImageDraw.Draw(prev)
    for row, (name, tex, grip) in enumerate(results):
        t = tex.resize((S, S), Image.LANCZOS)
        y0 = 30 + row * (S + 30)
        for col, bgc in enumerate([(20, 24, 60), (235, 235, 235), None]):
            bg = checker(S, S) if bgc is None else Image.new(
                "RGB", (S, S), bgc)
            bg.paste(t, (0, 0), t)
            prev.paste(bg, (col * S, y0))
        d.text((6, y0 - 22),
               f"{name} held {CANVAS}: dark / light / checker",
               fill=(255, 255, 0))
        gx = 2 * S + grip[0] / CANVAS * S
        gy = y0 + grip[1] / CANVAS * S
        d.ellipse([gx - 9, gy - 9, gx + 9, gy + 9],
                  outline=(255, 0, 0), width=3)
        d.text((gx + 12, gy - 6), "grip -> model (6.0,5.2)",
               fill=(255, 0, 0))
    prev.save(ROOT / "preview_fix30_roses.png")
    print("preview saved")


def main():
    src = Image.open(SRC).convert("RGBA")
    comps = split_components(src)
    results = []
    for name, spec in SWORDS.items():
        print(name)
        tex, grip = build_texture(comps[spec["comp"]], spec)
        tex = polish_texture(tex)
        a = np.array(tex)[:, :, 3]
        print("  alpha255", round(float((a == 255).mean()), 4),
              "mid", round(float(((a > 0) & (a < 255)).mean()), 4),
              "specks<=40:", int(((a > 0) & (a <= 40)).sum()))
        tex.save(TEX / f"{name}_held.png", optimize=True)
        (MODEL / f"{name}_held.json").write_text(
            json.dumps(model(name, tex, grip), indent=2) + "\n")
        results.append((name, tex, grip))
    preview(results)


if __name__ == "__main__":
    main()
