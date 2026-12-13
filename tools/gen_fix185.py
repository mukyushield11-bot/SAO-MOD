#!/usr/bin/env python3
"""fix185: オブジェクト・イレイザー・ツール (object_eraser_tool).

Source image-807b0966.png (1024x1024, transparent with speckles,
red flame greatsword, pommel bottom-left, tip top-right).
Same method as fix134 (variable_sickle) at 1024: grip baked at
model (6.0,5.2), geometry 0..16 front/back planes (fix42 UVs) +
inset extruded core. Icon: 64x64 from held texture.
Measured extremes: pommel (57,961), tip (972,52); grip midpoint
of the wrapped handle (185,830).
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
NAME = "object_eraser_tool"
SPEC = {"src": "image-807b0966.png", "grip_src": (185, 830),
        "pommel": (57, 961), "tip": (972, 52)}


def main():
    src = Image.open(MEDIA / SPEC["src"]).convert("RGBA")
    tex, grip = g.build_texture(src, SPEC)
    tex = g.polish_texture(tex)
    a = np.array(tex)[:, :, 3]
    print("size", tex.size, "alpha255", round(float((a == 255).mean()), 4),
          "mid", round(float(((a > 0) & (a < 255)).mean()), 4),
          "bbox", tex.getchannel("A").getbbox())
    tex.save(g.TEX / f"{NAME}_held.png", optimize=True)
    cropped = tex.crop(tex.getchannel("A").getbbox())
    icon = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    fitted = cropped.copy()
    fitted.thumbnail((62, 62), Image.LANCZOS)
    icon.alpha_composite(fitted, ((64 - fitted.width) // 2,
                                  (64 - fitted.height) // 2))
    icon.save(g.TEX / f"{NAME}.png", optimize=True)
    (g.MODEL / f"{NAME}_held.json").write_text(
        json.dumps(fix42_model(NAME, tex, grip), indent=2) + "\n")
    base = json.loads((g.MODEL / "macuahuitl.json").read_text())
    base["textures"]["layer0"] = f"saomod:item/{NAME}"
    base["overrides"][0]["model"] = f"saomod:item/{NAME}_held"
    (g.MODEL / f"{NAME}.json").write_text(json.dumps(base, indent=2) + "\n")

    S = 460
    prev = Image.new("RGB", (S * 3, S + 60), (30, 30, 30))
    d = ImageDraw.Draw(prev)
    t = tex.resize((S, S), Image.LANCZOS)
    for col, bgc in enumerate([(20, 24, 60), (235, 235, 235), None]):
        bg = g.checker(S, S) if bgc is None else Image.new(
            "RGB", (S, S), bgc)
        bg.paste(t, (0, 0), t)
        prev.paste(bg, (col * S, 30))
    d.text((6, 8), "object_eraser_tool held 1024: dark / light / checker",
           fill=(255, 255, 0))
    gx = 2 * S + g.GRIP_PX[0] / 1024 * S
    gy = 30 + g.GRIP_PX[1] / 1024 * S
    d.ellipse([gx - 9, gy - 9, gx + 9, gy + 9], outline=(255, 0, 0), width=3)
    d.text((gx + 12, gy - 6), "grip -> model (6.0,5.2)", fill=(255, 0, 0))
    ic = icon.resize((128, 128), Image.NEAREST)
    prev.paste(ic, (6, S - 100), ic)
    d.text((6, S - 118), "icon 64 (x2)", fill=(255, 255, 0))
    prev.save(ROOT / "preview_fix185_object_eraser_tool.png")
    print("preview saved")


if __name__ == "__main__":
    main()
