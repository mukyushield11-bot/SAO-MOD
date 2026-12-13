#!/usr/bin/env python3
"""fix243: silvary eternity staff/rapier new full-view art.

Sources (1024x1024, opaque on pure black):
- staff  image-f4c3b36d.png -> silvary_eternity_scythe_held
  (legacy model name; form 3 = staff)
- rapier image-633a4b28.png -> silvary_eternity_spear_held
  (legacy model name; form 2 = rapier)
Matte black (fix40 matte incl. enclosed black blobs inside the
ribbon guard), then shinki standard via gen_fix30 helpers: strict
transparency, 2048 held texture, grip baked at model (6.0,5.2),
geometry 0..16 front/back planes + inset extruded core, display
unchanged. Lengths keep fix47 values (rapier 15.0, staff 13.4).
Inventory icon untouched.
Grip: rapier = handle midpoint between pommel and guard;
staff = lower shaft, ~25% from the butt (fix40 shaft grip).
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
import gen_fix30  # noqa: E402
from gen_fix30 import CANVAS, GRIP_PX, MODEL, TEX, build_texture, checker, model, polish_texture  # noqa: E402
from gen_fix40 import matte_black  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
IMG = Path.home() / "workspace/user/media_library/image"
FORMS = [
    # model/texture base, label, source, spec, target length units
    ("silvary_eternity_spear", "rapier", "image-633a4b28.png",
     {"grip_src": (200, 830), "pommel": (69, 959), "tip": (950, 75)}, 15.0),
    ("silvary_eternity_scythe", "staff", "image-f4c3b36d.png",
     {"grip_src": (300, 727), "pommel": (57, 970), "tip": (936, 54)}, 13.4),
]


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
               f"silvary {label} held 2048: dark / light / checker",
               fill=(255, 255, 0))
        gx = 2 * S + GRIP_PX[0] / CANVAS * S
        gy = y0 + GRIP_PX[1] / CANVAS * S
        d.ellipse([gx - 9, gy - 9, gx + 9, gy + 9],
                  outline=(255, 0, 0), width=3)
        d.text((gx + 12, gy - 6), "grip -> model (6.0,5.2)",
               fill=(255, 0, 0))
    prev.save(ROOT / "preview_fix243_silvary.png")
    print("preview saved")


def main():
    results = []
    for name, label, src_name, spec, length in FORMS:
        print(name, label)
        gen_fix30.TARGET_LEN_UNITS = length
        src = matte_black(Image.open(IMG / src_name))
        tex, grip = build_texture(src, spec)
        tex = polish_texture(tex)
        a = np.array(tex)[:, :, 3]
        print("  alpha255", round(float((a == 255).mean()), 4),
              "mid", round(float(((a > 0) & (a < 255)).mean()), 4),
              "bbox", tex.getchannel("A").getbbox())
        tex.save(TEX / f"{name}_held.png", optimize=True)
        (MODEL / f"{name}_held.json").write_text(
            json.dumps(model(name, tex, grip), indent=2) + "\n")
        results.append((name, label, tex))
    preview(results)


if __name__ == "__main__":
    main()
