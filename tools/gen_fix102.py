#!/usr/bin/env python3
"""fix102: リベレイターの盾をバニラ盾と同じ挙動・持ち方に.

Behaviour (Java, not here): plain right-hold raises the offhand shield
to block even with an ability sword in the main hand (sneak + right-hold
still charges the sword skill); 神聖剣 activates after holding the
guard past the charge threshold; minecraft:blocking predicate
registered in ClientSetup like the vanilla shield.

This script: model side. Adds the held+blocking override to
liberator_shield.json and writes liberator_shield_blocking.json =
held model with vanilla-style blocking display (third person identical
to the held model -- the BLOCK arm pose does the raising, exactly like
vanilla shield/shield_blocking -- first person raised toward the centre
of the screen). Idempotent; no texture change.
"""
import copy
import json
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"


def main():
    held = json.loads((MODEL / "liberator_shield_held.json").read_text())

    blocking = copy.deepcopy(held)
    for hand in ("firstperson_righthand", "firstperson_lefthand"):
        # Vanilla shield_blocking first person: raised + pulled toward
        # screen centre vs the idle shield. Same idea in our display
        # units: y 2.0 -> 5.0, scale 1.25 -> 1.4, z 0 -> -1.5 (forward).
        blocking["display"][hand] = {
            "rotation": [0, 0, 0],
            "translation": [0, 5.0, -1.5],
            "scale": [1.4, 1.4, 1.4],
        }
    (MODEL / "liberator_shield_blocking.json").write_text(
        json.dumps(blocking, indent=2) + "\n")

    base = json.loads((MODEL / "liberator_shield.json").read_text())
    overrides = [
        {"predicate": {"saomod:held": 1},
         "model": "saomod:item/liberator_shield_held"},
        {"predicate": {"saomod:held": 1, "minecraft:blocking": 1},
         "model": "saomod:item/liberator_shield_blocking"},
    ]
    base["overrides"] = overrides
    (MODEL / "liberator_shield.json").write_text(
        json.dumps(base, indent=2) + "\n")

    # Preview: first-person schematic, idle vs blocking position/scale.
    art = Image.open(TEX / "liberator_shield_held.png").convert("RGBA")
    art = art.crop(art.getchannel("A").getbbox())
    W, H = 1280, 560
    img = Image.new("RGB", (W, H), (24, 26, 34))
    d = ImageDraw.Draw(img)
    for i, (label, scale, cy) in enumerate([
            ("first person idle (offhand)", 1.25, 0.62),
            ("first person blocking (right-hold)", 1.4, 0.46)]):
        x0 = i * (W // 2)
        d.rectangle([x0 + 30, 50, x0 + W // 2 - 30, H - 40],
                    outline=(120, 130, 150), width=2)
        cx, cyy = x0 + W // 4, 50 + (H - 90) * cy
        d.line([cx - 14, H // 2, cx + 14, H // 2], fill=(255, 255, 255))
        d.line([cx, H // 2 - 14, cx, H // 2 + 14], fill=(255, 255, 255))
        h = int(300 * scale / 1.25)
        w = int(h * art.width / art.height)
        spr = art.resize((w, h), Image.LANCZOS)
        img.paste(spr, (int(cx - w / 2 - 90), int(cyy - h / 2)), spr)
        d.text((x0 + 40, 18), label, fill=(230, 235, 245))
    img.save(ROOT / "preview_fix102_liberator_shield.png")
    print("blocking model + overrides + preview written")


if __name__ == "__main__":
    main()
