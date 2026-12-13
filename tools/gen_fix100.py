#!/usr/bin/env python3
"""fix100: elucidator / dark repulser full-view art, implemented correctly.

Root cause of "not implemented correctly" in game: the repository still
held the old 512px fix18 held textures (blob SHAs 2ab2a399 / 0cee704c),
while fix45's 1024 textures (local bc4cb65f / d32fb5a7) were never
uploaded, so the 1024 held models were textured with the old design and
the grip did not line up. The inventory icons were also the old small
pixel icons, unrelated in size/design to the full-view art.

fix100 regenerates both from the supplied full-view images
(image-485b0c37.png = elucidator black, image-0cbab09a.png = dark
repulser light cyan; both 1024x1024 opaque white background):
- white matte as fix45 (edge-connected near-white only, so the light
  cyan blade / silver edges stay opaque, no white fringe)
- shinki method at unique-item 1024: axis rotated to 45deg, grip baked
  at model (6.0, 5.2), geometry strictly 0..16 front/back planes
  (fix42 UVs: south [0,0,16,16], north [16,0,0,16]) + inset extruded
  core, left-hand translation = right-hand
- inventory icon regenerated from the same art at 64px (like fix91),
  filling the slot instead of the old small pixel icon
Star Burst Stream / skills are code-side and unchanged.
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
import gen_fix30 as g  # noqa: E402
from gen_fix45 import fix42_model, matte_white  # noqa: E402

g.CANVAS = 1024
g.GRIP_PX = (6.0 / 16 * 1024, (16 - 5.2) / 16 * 1024)

ROOT = Path(__file__).resolve().parent.parent
MEDIA = Path.home() / "workspace/user/media_library/image"
SWORDS = {
    "elucidator": {"src": "image-485b0c37.png", "grip_src": (143, 868),
                   "pommel": (60, 957), "tip": (971, 52)},
    "dark_repulser": {"src": "image-0cbab09a.png", "grip_src": (138, 885),
                      "pommel": (20, 997), "tip": (1012, 10)},
}


def make_icon(tex):
    cropped = tex.crop(tex.getchannel("A").getbbox())
    icon = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    fitted = cropped.copy()
    fitted.thumbnail((62, 62), Image.LANCZOS)
    icon.alpha_composite(fitted, ((64 - fitted.width) // 2,
                                  (64 - fitted.height) // 2))
    return icon


def main():
    results = []
    for name, spec in SWORDS.items():
        print(name)
        src = matte_white(Image.open(MEDIA / spec["src"]))
        tex, grip = g.build_texture(src, spec)
        tex = g.polish_texture(tex)
        a = np.array(tex)[:, :, 3]
        print("  size", tex.size, "alpha255",
              round(float((a == 255).mean()), 4),
              "mid", round(float(((a > 0) & (a < 255)).mean()), 4),
              "bbox", tex.getchannel("A").getbbox())
        assert tex.size == (1024, 1024)
        tex.save(g.TEX / f"{name}_held.png", optimize=True)
        icon = make_icon(tex)
        icon.save(g.TEX / f"{name}.png", optimize=True)
        print("  icon", icon.size, "bbox",
              icon.getchannel("A").getbbox())
        model = fix42_model(name, tex, grip)
        for e in model["elements"]:
            assert all(0 <= e["from"][i] < e["to"][i] <= 16
                       for i in range(3)), e
        assert model["elements"][0]["faces"]["south"]["uv"] == [0, 0, 16, 16]
        assert model["elements"][1]["faces"]["north"]["uv"] == [16, 0, 0, 16]
        (g.MODEL / f"{name}_held.json").write_text(
            json.dumps(model, indent=2) + "\n")
        print("  elements", len(model["elements"]))
        results.append((name, tex, icon))

    S = 460
    prev = Image.new("RGB", (S * 3, S * 2 + 60), (30, 30, 30))
    d = ImageDraw.Draw(prev)
    for row, (name, tex, icon) in enumerate(results):
        t = tex.resize((S, S), Image.LANCZOS)
        y0 = 30 + row * (S + 30)
        for col, bgc in enumerate([(20, 24, 60), (235, 235, 235), None]):
            bg = g.checker(S, S) if bgc is None else Image.new(
                "RGB", (S, S), bgc)
            bg.paste(t, (0, 0), t)
            prev.paste(bg, (col * S, y0))
        d.text((6, y0 - 22),
               f"{name} held 1024: dark / light / checker",
               fill=(255, 255, 0))
        gx = 2 * S + g.GRIP_PX[0] / 1024 * S
        gy = y0 + g.GRIP_PX[1] / 1024 * S
        d.ellipse([gx - 9, gy - 9, gx + 9, gy + 9],
                  outline=(255, 0, 0), width=3)
        d.text((gx + 12, gy - 6), "grip -> model (6.0,5.2)",
               fill=(255, 0, 0))
        ic = icon.resize((128, 128), Image.NEAREST)
        prev.paste(ic, (6, y0 + S - 140), ic)
        d.text((6, y0 + S - 158), "icon 64 (x2, regenerated)",
               fill=(255, 255, 0))
    prev.save(ROOT / "preview_fix100_elucidator_darkrepulser.png")
    print("preview saved")


if __name__ == "__main__":
    main()
