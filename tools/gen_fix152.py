#!/usr/bin/env python3
"""fix152: リベレイターの盾を構えた時だけ大きく表示する.

The idle held model is unchanged. Only the held+blocking override
model gets a larger display transform, in both first and third
person, so raising the shield reads as a proper guard. The sword
side of fix152 is Java-only (Liberator alone uses ヴォーパル・
ストライク; sword + shield keeps 神聖剣).

Idempotent; no texture change.
"""
import copy
import json
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"

# fix102 blocking was FP scale 1.4 / TP scale 1.9 (same as idle).
# fix152: roughly +35% while blocking, raised a touch so the larger
# shield stays centred on the guard instead of sinking.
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
        "translation": [0, -3.6, -2.0],  # fix242: lowered, was 5.6 (filled the FP view)
        "scale": [1.55, 1.55, 1.55],  # fix242: was 1.85
    },
    "firstperson_lefthand": {
        "rotation": [0, 90, 0],
        "translation": [0, -3.6, -2.0],  # fix242: lowered, was 5.6 (filled the FP view)
        "scale": [1.55, 1.55, 1.55],  # fix242: was 1.85
    },
}


def main():
    held = json.loads((MODEL / "liberator_shield_held.json").read_text())

    blocking = copy.deepcopy(held)
    blocking["display"].update(copy.deepcopy(BLOCKING_DISPLAY))
    (MODEL / "liberator_shield_blocking.json").write_text(
        json.dumps(blocking, indent=2) + "\n")

    # The held+blocking override itself is from fix102; keep it exact
    # so re-running this script cannot drift the base model.
    base = json.loads((MODEL / "liberator_shield.json").read_text())
    base["overrides"] = [
        {"predicate": {"saomod:held": 1},
         "model": "saomod:item/liberator_shield_held"},
        {"predicate": {"saomod:held": 1, "minecraft:blocking": 1},
         "model": "saomod:item/liberator_shield_blocking"},
    ]
    (MODEL / "liberator_shield.json").write_text(
        json.dumps(base, indent=2) + "\n")

    # Preview: schematic size comparison, idle vs blocking, both views.
    art = Image.open(TEX / "liberator_shield_held.png").convert("RGBA")
    art = art.crop(art.getchannel("A").getbbox())
    W, H = 1280, 620
    img = Image.new("RGB", (W, H), (24, 26, 34))
    d = ImageDraw.Draw(img)
    panels = [
        ("first person idle  scale 1.25", 1.25, 0.60),
        ("first person BLOCKING  scale 1.85 (fix152)", 1.85, 0.47),
        ("third person idle  scale 1.90", 1.90, 0.55),
        ("third person BLOCKING  scale 2.55 (fix152)", 2.55, 0.48),
    ]
    pw = W // 2
    ph = H // 2
    for i, (label, scale, cy) in enumerate(panels):
        x0 = (i % 2) * pw
        y0 = (i // 2) * ph
        d.rectangle([x0 + 24, y0 + 38, x0 + pw - 24, y0 + ph - 22],
                    outline=(120, 130, 150), width=2)
        cx = x0 + pw // 2
        cyy = y0 + 38 + (ph - 60) * cy
        d.line([cx - 14, y0 + ph // 2, cx + 14, y0 + ph // 2],
               fill=(255, 255, 255))
        d.line([cx, y0 + ph // 2 - 14, cx, y0 + ph // 2 + 14],
               fill=(255, 255, 255))
        h = int(118 * scale / 1.25)
        w = int(h * art.width / art.height)
        spr = art.resize((w, h), Image.LANCZOS)
        # Shield sits on the offhand (left) side of the view.
        img.paste(spr, (int(cx - w / 2 - 70), int(cyy - h / 2)), spr)
        d.text((x0 + 32, y0 + 14), label, fill=(230, 235, 245))
    img.save(ROOT / "preview_fix152_liberator_shield.png")
    print("blocking display enlarged + preview written")


if __name__ == "__main__":
    main()
