#!/usr/bin/env python3
"""fix90: リベレイター sword + shield (SAO series).

Sword image-f9f70602.png (1024, transparent, red cross guard, grip
bottom-left, tip top-right): same method as fix89 at 1024, grip baked
at model (6.0,5.2). Shield image-4ca8d5ba.png (864x1152, transparent,
upright cross shield): fitted centered on 1024 canvas, grip = center,
upright display (face forward, no diagonal sword rotation).
Icons: 64x64 downscales.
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


def icon_of(tex, name):
    cropped = tex.crop(tex.getchannel("A").getbbox())
    icon = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    fitted = cropped.copy()
    fitted.thumbnail((62, 62), Image.LANCZOS)
    icon.alpha_composite(fitted, ((64 - fitted.width) // 2,
                                  (64 - fitted.height) // 2))
    icon.save(g.TEX / f"{name}.png", optimize=True)
    return icon


def base_model(name):
    base = json.loads((g.MODEL / "elucidator.json").read_text())
    base["textures"]["layer0"] = f"saomod:item/{name}"
    base["overrides"][0]["model"] = f"saomod:item/{name}_held"
    return base


def main():
    # --- sword ---
    name = "liberator_sword"
    src = Image.open(MEDIA / "image-f9f70602.png").convert("RGBA")
    spec = {"grip_src": (175, 875), "pommel": (80, 975), "tip": (950, 70)}
    tex, grip = g.build_texture(src, spec)
    tex = g.polish_texture(tex)
    a = np.array(tex)[:, :, 3]
    print(name, tex.size, "alpha255", round(float((a == 255).mean()), 4),
          "bbox", tex.getchannel("A").getbbox())
    tex.save(g.TEX / f"{name}_held.png", optimize=True)
    sword_icon = icon_of(tex, name)
    (g.MODEL / f"{name}_held.json").write_text(
        json.dumps(fix42_model(name, tex, grip), indent=2) + "\n")
    (g.MODEL / f"{name}.json").write_text(
        json.dumps(base_model(name), indent=2) + "\n")
    sword_tex = tex

    # --- shield ---
    name = "liberator_shield"
    src = g.clean(Image.open(MEDIA / "image-4ca8d5ba.png").convert("RGBA"))
    src = src.crop(src.getchannel("A").getbbox())
    # fit height 13.5 model units (864px wide of 1024 canvas max)
    target_h = round(13.5 / 16 * 1024)
    scale = target_h / src.height
    src = src.resize((round(src.width * scale), target_h), Image.LANCZOS)
    tex = Image.new("RGBA", (1024, 1024), (0, 0, 0, 0))
    tex.alpha_composite(src, ((1024 - src.width) // 2,
                              (1024 - src.height) // 2))
    tex = g.polish_texture(tex)
    a = np.array(tex)[:, :, 3]
    print(name, tex.size, "alpha255", round(float((a == 255).mean()), 4),
          "bbox", tex.getchannel("A").getbbox())
    tex.save(g.TEX / f"{name}_held.png", optimize=True)
    shield_icon = icon_of(tex, name)
    model = fix42_model(name, tex, (512, 512))
    # upright, facing forward; grip at center
    model["display"] = {
        "thirdperson_righthand": {"rotation": [0, -90, 0],
                                  "translation": [0, 2.0, 0.5],
                                  "scale": [1.9, 1.9, 1.9]},
        "thirdperson_lefthand": {"rotation": [0, 90, 0],
                                 "translation": [0, 2.0, 0.5],
                                 "scale": [1.9, 1.9, 1.9]},
        "firstperson_righthand": {"rotation": [0, -90, 0],
                                  "translation": [0, 1.0, 0.5],
                                  "scale": [1.25, 1.25, 1.25]},
        "firstperson_lefthand": {"rotation": [0, 90, 0],
                                 "translation": [0, 1.0, 0.5],
                                 "scale": [1.25, 1.25, 1.25]},
        "ground": {"translation": [0, 2, 0], "scale": [0.9, 0.9, 0.9]},
        "fixed": {"rotation": [0, 180, 0], "scale": [1.4, 1.4, 1.4]},
        "gui": {"scale": [1.0, 1.0, 1.0]},
    }
    (g.MODEL / f"{name}_held.json").write_text(
        json.dumps(model, indent=2) + "\n")
    base = base_model(name)
    base["parent"] = "minecraft:item/generated"
    base["display"] = model["display"]
    (g.MODEL / f"{name}.json").write_text(json.dumps(base, indent=2) + "\n")

    # --- preview ---
    S = 460
    prev = Image.new("RGB", (S * 3, S * 2 + 60), (30, 30, 30))
    d = ImageDraw.Draw(prev)
    for row, (label, t1024, icon) in enumerate([
            ("liberator_sword held 1024", sword_tex, sword_icon),
            ("liberator_shield held 1024", tex, shield_icon)]):
        t = t1024.resize((S, S), Image.LANCZOS)
        y0 = 30 + row * (S + 30)
        for col, bgc in enumerate([(20, 24, 60), (235, 235, 235), None]):
            bg = g.checker(S, S) if bgc is None else Image.new(
                "RGB", (S, S), bgc)
            bg.paste(t, (0, 0), t)
            prev.paste(bg, (col * S, y0))
        d.text((6, y0 - 22), label + ": dark / light / checker",
               fill=(255, 255, 0))
        ic = icon.resize((128, 128), Image.NEAREST)
        prev.paste(ic, (6, y0 + S - 130), ic)
        d.text((6, y0 + S - 148), "icon 64 (x2)", fill=(255, 255, 0))
    prev.save(ROOT / "preview_fix90_liberator.png")
    print("preview saved")


if __name__ == "__main__":
    main()
