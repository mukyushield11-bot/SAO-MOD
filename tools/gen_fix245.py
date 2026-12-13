#!/usr/bin/env python3
"""fix245: silvary staff/rapier transparency redo (black leftovers).

fix243 matte only removed enclosed pure-black blobs >500px, so the
smaller enclosed holes between the ribbons (83-479px rapier, 130px
staff) stayed as solid black patches, and the 3px / (mx-10)/60 edge
ramp left a wide dark rim around the removed holes.

Stronger matte, same sources/specs/lengths as fix243:
- background = border-connected mx<=25 PLUS enclosed mx<=25
  components >40px (next real detail component is 8px, so the dark
  medallion/grip shading is untouched)
- edge band 7px from background: alpha ramps (mx-18)/95, so dark
  shadow/outline pixels near a hole fade out instead of forming a
  black rim; bright silver (mx>113) stays opaque
- colour decontamination: rgb /= alpha (black-background unblend,
  floored at 0.35) so semi-transparent edge pixels are light silver,
  not black fringe
Then the usual shinki pipeline (build_texture + polish_texture),
grip baked at model (6.0,5.2), 2048 held, icon untouched.
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

sys.path.insert(0, str(Path(__file__).parent))
import gen_fix30  # noqa: E402
from gen_fix30 import CANVAS, GRIP_PX, MODEL, TEX, build_texture, checker, model, polish_texture  # noqa: E402
from gen_fix243 import FORMS  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
IMG = Path.home() / "workspace/user/media_library/image"


def matte_black_v2(src):
    arr = np.array(src.convert("RGB")).astype(np.float32)
    mx = arr.max(axis=2)
    lab, n = ndimage.label(mx <= 25)
    border = set(np.unique(np.concatenate(
        [lab[0], lab[-1], lab[:, 0], lab[:, -1]]))) - {0}
    sizes = ndimage.sum(mx <= 25, lab, range(1, n + 1))
    enclosed = [i for i, sz in enumerate(sizes, 1)
                if i not in border and sz > 40]
    bg = np.isin(lab, list(border) + enclosed)
    print(f"  enclosed holes removed: {len(enclosed)} "
          f"({sorted((int(sizes[i-1]) for i in enclosed), reverse=True)})")
    dist = ndimage.distance_transform_edt(~bg)
    alpha = np.full(mx.shape, 255.0, np.float32)
    ramp = np.clip((mx - 18) / 95.0, 0, 1) * 255
    alpha = np.where(dist <= 7, np.minimum(alpha, ramp), alpha)
    alpha[bg] = 0
    # decontaminate: unblend from black so edges are not black fringe
    a01 = np.clip(alpha / 255.0, 0.35, 1.0)
    rgb = np.clip(arr / a01[:, :, None], 0, 255)
    out = np.dstack([rgb, alpha]).astype(np.uint8)
    out[alpha == 0] = 0
    return Image.fromarray(out, "RGBA")


def preview(results):
    S = 460
    prev = Image.new("RGB", (S * 3, S * 2 + 90), (30, 30, 30))
    d = ImageDraw.Draw(prev)
    for row, (name, label, tex) in enumerate(results):
        t = tex.resize((S, S), Image.LANCZOS)
        y0 = 30 + row * (S + 30)
        for col, bgc in enumerate([(20, 24, 60), (235, 235, 235), None]):
            bg = checker(S, S) if bgc is None else Image.new("RGB", (S, S), bgc)
            bg.paste(t, (0, 0), t)
            prev.paste(bg, (col * S, y0))
        d.text((6, y0 - 22),
               f"fix245 silvary {label} held 2048: dark / light / checker",
               fill=(255, 255, 0))
        gx = 2 * S + GRIP_PX[0] / CANVAS * S
        gy = y0 + GRIP_PX[1] / CANVAS * S
        d.ellipse([gx - 9, gy - 9, gx + 9, gy + 9],
                  outline=(255, 0, 0), width=3)
        d.text((gx + 12, gy - 6), "grip -> model (6.0,5.2)",
               fill=(255, 0, 0))
    prev.save(ROOT / "preview_fix245_silvary.png")
    print("preview saved")


def main():
    results = []
    for name, label, src_name, spec, length in FORMS:
        print(name, label)
        gen_fix30.TARGET_LEN_UNITS = length
        src = matte_black_v2(Image.open(IMG / src_name))
        tex, grip = build_texture(src, spec)
        tex = polish_texture(tex)
        a = np.array(tex)[:, :, 3]
        dark = (np.array(tex)[:, :, :3].max(axis=2) <= 40) & (a > 200)
        print("  alpha255", round(float((a == 255).mean()), 4),
              "mid", round(float(((a > 0) & (a < 255)).mean()), 4),
              "opaque-dark px", int(dark.sum()),
              "bbox", tex.getchannel("A").getbbox())
        tex.save(TEX / f"{name}_held.png", optimize=True)
        (MODEL / f"{name}_held.json").write_text(
            json.dumps(model(name, tex, grip), indent=2) + "\n")
        results.append((name, label, tex))
    preview(results)


if __name__ == "__main__":
    main()
