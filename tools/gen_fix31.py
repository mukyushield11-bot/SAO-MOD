#!/usr/bin/env python3
"""fix31: frost scale whip full-view image as held texture.

Source image-4b711f1e.png (1024x1024): ice whip, grip bottom-left,
coil rising to the right, transparent but with a pale low-alpha glow
and scattered noise. Shinki series standard = fix29/30 method:
- strict transparency (largest component only, steep alpha ramp kills
  the low-alpha glow, colour bleed into transparent pixels for mips)
- 2048x2048 held texture, grip BAKED at model (6.0, 5.2) =
  px (768, 1382); no rotation (pose already grip BL / coil up-right)
- canonical geometry strictly 0..16: front plane south face only,
  back plane north face only, inset extruded core (192 grid, eroded
  one cell, side faces only) for thickness
- display identical to fix29 night / fix30 roses
Held override is new for this item (was icon-only); base model gains
the saomod:held override and ClientSetup registers the predicate.
Inventory icon untouched; whip abilities are code-side, unchanged.
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

sys.path.insert(0, str(Path(__file__).parent))
from gen_fix30 import CANVAS, DISPLAY, GRIP_PX, clean, model, polish_texture  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"
SRC = Path.home() / "workspace/user/media_library/image/image-4b711f1e.png"
NAME = "frost_scale_whip"
GRIP_SRC = (170, 800)  # handle midpoint, measured on source
SCALE = 1.55           # 1024 -> 2048 canvas; coil bbox stays in frame


def build_texture():
    im = clean(Image.open(SRC).convert("RGBA"))
    nw, nh = round(im.width * SCALE), round(im.height * SCALE)
    im = im.resize((nw, nh), Image.LANCZOS)
    off = (round(GRIP_PX[0] - GRIP_SRC[0] * SCALE),
           round(GRIP_PX[1] - GRIP_SRC[1] * SCALE))
    canvas = Image.new("RGBA", (CANVAS, CANVAS), (0, 0, 0, 0))
    canvas.alpha_composite(im, off)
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
    tex = polish_texture(Image.fromarray(arr.astype(np.uint8), "RGBA"))
    bb = tex.getchannel("A").getbbox()
    print("bbox", bb, "grip px", GRIP_PX)
    assert 0 <= bb[0] and 0 <= bb[1] and bb[2] <= CANVAS and bb[3] <= CANVAS
    return tex


def preview(tex):
    S = 460
    prev = Image.new("RGB", (S * 3, S + 60), (30, 30, 30))
    d = ImageDraw.Draw(prev)
    t = tex.resize((S, S), Image.LANCZOS)
    for col, bgc in enumerate([(20, 24, 60), (235, 235, 235), None]):
        if bgc is None:
            bg = Image.new("RGB", (S, S), (255, 255, 255))
            bd = ImageDraw.Draw(bg)
            for y in range(0, S, 16):
                for x in range(0, S, 16):
                    if (x // 16 + y // 16) % 2:
                        bd.rectangle([x, y, x + 15, y + 15],
                                     fill=(190, 190, 190))
        else:
            bg = Image.new("RGB", (S, S), bgc)
        bg.paste(t, (0, 0), t)
        prev.paste(bg, (col * S, 30))
    d.text((6, 8), f"{NAME} held {CANVAS}: dark / light / checker",
           fill=(255, 255, 0))
    gx = 2 * S + GRIP_PX[0] / CANVAS * S
    gy = 30 + GRIP_PX[1] / CANVAS * S
    d.ellipse([gx - 9, gy - 9, gx + 9, gy + 9], outline=(255, 0, 0),
              width=3)
    d.text((gx + 12, gy - 6), "grip -> model (6.0,5.2)", fill=(255, 0, 0))
    prev.save(ROOT / "preview_fix31_whip.png")
    print("preview saved")


def main():
    tex = build_texture()
    a = np.array(tex)[:, :, 3]
    print("alpha255", round(float((a == 255).mean()), 4),
          "mid", round(float(((a > 0) & (a < 255)).mean()), 4),
          "specks<=40:", int(((a > 0) & (a <= 40)).sum()))
    tex.save(TEX / f"{NAME}_held.png", optimize=True)
    (MODEL / f"{NAME}_held.json").write_text(
        json.dumps(model(NAME, tex, GRIP_PX), indent=2) + "\n")
    # base model: keep icon + current display, add held override
    base_path = MODEL / f"{NAME}.json"
    base = json.loads(base_path.read_text())
    base["overrides"] = [{"predicate": {"saomod:held": 1},
                          "model": f"saomod:item/{NAME}_held"}]
    base_path.write_text(json.dumps(base, indent=2) + "\n")
    preview(tex)


if __name__ == "__main__":
    main()
