#!/usr/bin/env python3
"""fix242: リベレイターの盾、構え時の一人称表示をもっと下へ.

User screenshot (image-d3e92b05.png): while guarding, the shield
filled the whole first-person view (fix152 raised it to FP
translation y=5.6 at scale 1.85) and nothing could be seen.

First-person blocking drops far down: y 5.6 -> -3.6, and the
first-person scale eases 1.85 -> 1.55 (the art is taller than the
screen at 1.85, so lowering alone still covered the crosshair;
1.55 is still larger than the idle 1.25, per fix152). Third
person is unchanged (shield stays centred on the body).

Idempotent; no texture change.
"""
import copy
import json
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"

OLD_FP_Y = 5.6
NEW_FP_Y = -3.6
NEW_FP_SCALE = 1.55

BLOCKING_DISPLAY = {
    "thirdperson_righthand": {
        "rotation": [0, -90, 0],
        "translation": [0, 2.6, 0.7],
        "scale": [2.55, 2.55, 2.55],
    },
    "thirdperson_lefthand": {
        "rotation": [0, 90, 0],
        "translation": [0, 2.6, 0.7],
        "scale": [2.55, 2.55, 2.55],
    },
    "firstperson_righthand": {
        "rotation": [0, -90, 0],
        "translation": [0, NEW_FP_Y, -2.0],
        "scale": [NEW_FP_SCALE, NEW_FP_SCALE, NEW_FP_SCALE],
    },
    "firstperson_lefthand": {
        "rotation": [0, 90, 0],
        "translation": [0, NEW_FP_Y, -2.0],
        "scale": [NEW_FP_SCALE, NEW_FP_SCALE, NEW_FP_SCALE],
    },
}


def main():
    held = json.loads((MODEL / "liberator_shield_held.json").read_text())

    blocking = copy.deepcopy(held)
    blocking["display"].update(copy.deepcopy(BLOCKING_DISPLAY))
    (MODEL / "liberator_shield_blocking.json").write_text(
        json.dumps(blocking, indent=2) + "\n")

    # Preview: schematic first-person view, before vs after.
    # Shield height/position are illustrative: before it covers the
    # whole screen (as in the user screenshot), after the same-size
    # shield sits low so the upper view and crosshair are clear.
    art = Image.open(TEX / "liberator_shield_held.png").convert("RGBA")
    art = art.crop(art.getchannel("A").getbbox())
    W, H = 1280, 640
    img = Image.new("RGB", (W, H), (24, 26, 34))
    d = ImageDraw.Draw(img)
    panels = [
        ("BEFORE  FP blocking y=5.6 scale 1.85 (fix152)", 0.46),
        ("AFTER  FP blocking y=-3.6 scale 1.55 (fix242)", 0.98),
    ]
    pw = W // 2
    for i, (label, cy_frac) in enumerate(panels):
        x0 = i * pw
        # simple landscape backdrop so visibility is obvious
        d.rectangle([x0 + 24, 54, x0 + pw - 24, 54 + 240],
                    fill=(96, 140, 180))
        d.rectangle([x0 + 24, 54 + 240, x0 + pw - 24, H - 60],
                    fill=(84, 120, 66))
        d.ellipse([x0 + pw - 150, 84, x0 + pw - 90, 144],
                  fill=(240, 220, 130))
        d.rectangle([x0 + 24, 54, x0 + pw - 24, H - 60],
                    outline=(120, 130, 150), width=2)
        cx = x0 + pw // 2
        cyy = 54 + (H - 114) * cy_frac
        h = 560 if i == 0 else 470
        w = int(h * art.width / art.height)
        spr = art.resize((w, h), Image.LANCZOS)
        img.paste(spr, (int(cx - w / 2 + 40), int(cyy - h / 2)), spr)
        # crosshair on top
        my = 54 + (H - 114) // 2
        d.line([cx - 14, my, cx + 14, my], fill=(255, 255, 255), width=2)
        d.line([cx, my - 14, cx, my + 14], fill=(255, 255, 255), width=2)
        # hotbar strip
        d.rectangle([cx - 180, H - 52, cx + 180, H - 16],
                    outline=(200, 200, 200), width=2)
        d.text((x0 + 32, 18), label, fill=(230, 235, 245))
    img.save(ROOT / "preview_fix242_liberator_shield_lower.png")
    print("FP blocking shield lowered (y 5.6 -> -3.6, scale 1.85 -> 1.55) + preview")


if __name__ == "__main__":
    main()
