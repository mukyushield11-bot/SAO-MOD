#!/usr/bin/env python3
"""fix154: リベレイターの盾のオフハンド持ち方を直す.

The shield art is baked upright with its grip at the model centre
(8, 8), but the display rotation was [0, 0, 0] for every hand.
That leaves the shield plane sagittal (edge-on from the front):
in the offhand the decorated face points inward, toward the
holder, like holding a sign by its edge.

A shield is gripped at the centre of its back, so the decorated
face must point forward (away from the holder) and the hand sits
behind the centre.  Use the same frontal-plane convention as the
other held weapons in this MOD (swords/bows): rotation Y -90 for
the right hand, +90 for the left hand, no in-plane tilt, so the
shield stays upright with its face forward in both hands, first
and third person.  The holder then sees the back/edge, opponents
see the front.

Translations keep the centre at the hand: third person is lowered
a touch (y 3.0 -> 2.0 idle, 3.6 -> 2.6 blocking) so the hand is
behind the shield centre instead of near its lower third, and the
first-person idle gets the same z 0.5 forward offset as third
person so the forearm stays behind the plate.  Scales (including
the fix152 enlarged blocking size) are unchanged.

Idempotent; no texture change.
"""
import copy
import json
from pathlib import Path

from PIL import Image, ImageDraw, ImageEnhance

ROOT = Path(__file__).resolve().parent.parent
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"

# Frontal plane, upright: right hand Y-90 / left hand Y+90, the
# convention every other held weapon here uses (see e.g.
# elucidator_held, annihilate_ray_held).  Only rotation and the
# centre-grip translation change; scale is preserved per model.
HAND_ROTATION = {
    "thirdperson_righthand": [0, -90, 0],
    "thirdperson_lefthand": [0, 90, 0],
    "firstperson_righthand": [0, -90, 0],
    "firstperson_lefthand": [0, 90, 0],
}
IDLE_TRANSLATION = {
    "thirdperson_righthand": [0, 2.0, 0.5],
    "thirdperson_lefthand": [0, 2.0, 0.5],
    "firstperson_righthand": [0, 1.0, 0.5],
    "firstperson_lefthand": [0, 1.0, 0.5],
}
BLOCKING_TRANSLATION = {
    "thirdperson_righthand": [0, 2.6, 0.7],
    "thirdperson_lefthand": [0, 2.6, 0.7],
    "firstperson_righthand": [0, 5.6, -2.0],
    "firstperson_lefthand": [0, 5.6, -2.0],
}


def apply_display(model, translations):
    for hand, rotation in HAND_ROTATION.items():
        entry = model["display"][hand]
        entry["rotation"] = list(rotation)
        entry["translation"] = list(translations[hand])
    return model


def main():
    held = json.loads((MODEL / "liberator_shield_held.json").read_text())
    apply_display(held, IDLE_TRANSLATION)
    (MODEL / "liberator_shield_held.json").write_text(
        json.dumps(held, indent=2) + "\n")

    blocking = json.loads(
        (MODEL / "liberator_shield_blocking.json").read_text())
    # Blocking geometry is the held geometry; keep them identical
    # apart from display so the two can never drift apart.
    blocking["elements"] = copy.deepcopy(held["elements"])
    blocking["textures"] = copy.deepcopy(held["textures"])
    blocking["display"] = copy.deepcopy(held["display"])
    apply_display(blocking, BLOCKING_TRANSLATION)
    # fix152 enlarged blocking scales, preserved.
    for hand in ("thirdperson_righthand", "thirdperson_lefthand"):
        blocking["display"][hand]["scale"] = [2.55, 2.55, 2.55]
    for hand in ("firstperson_righthand", "firstperson_lefthand"):
        blocking["display"][hand]["scale"] = [1.85, 1.85, 1.85]
    (MODEL / "liberator_shield_blocking.json").write_text(
        json.dumps(blocking, indent=2) + "\n")

    base = json.loads((MODEL / "liberator_shield.json").read_text())
    base["display"] = copy.deepcopy(held["display"])
    base["overrides"] = [
        {"predicate": {"saomod:held": 1},
         "model": "saomod:item/liberator_shield_held"},
        {"predicate": {"saomod:held": 1, "minecraft:blocking": 1},
         "model": "saomod:item/liberator_shield_blocking"},
    ]
    (MODEL / "liberator_shield.json").write_text(
        json.dumps(base, indent=2) + "\n")

    # Preview: what each side sees.  Left = opponent/third-person
    # front (decorated face forward), middle = holder first person
    # (back of the shield, forearm behind the centre grip),
    # right = side schematic (hand behind centre, face forward).
    art = Image.open(TEX / "liberator_shield_held.png").convert("RGBA")
    art = art.crop(art.getchannel("A").getbbox())
    W, H = 1280, 560
    img = Image.new("RGB", (W, H), (24, 26, 34))
    d = ImageDraw.Draw(img)
    pw = W // 3
    panels = [
        "front (opponent): face forward",
        "first person offhand: back + arm",
        "side: hand behind centre grip",
    ]
    for i, label in enumerate(panels):
        x0 = i * pw
        d.rectangle([x0 + 24, 52, x0 + pw - 24, H - 32],
                    outline=(120, 130, 150), width=2)
        d.text((x0 + 32, 22), label, fill=(230, 235, 245))

    def paste_shield(cx, cy, h, back=False):
        w = int(h * art.width / art.height)
        spr = art.resize((w, h), Image.LANCZOS)
        if back:
            # Back side: same baked art on both planes (as in game),
            # only shaded a touch to mark it as the holder side.
            spr = ImageEnhance.Color(spr).enhance(0.7)
            spr = ImageEnhance.Brightness(spr).enhance(0.85)
        img.paste(spr, (int(cx - w / 2), int(cy - h / 2)), spr)
        return w

    cy = H // 2 + 10
    # Front view, arm hidden behind the plate centre.
    paste_shield(pw // 2, cy, 380)
    d.ellipse([pw // 2 - 7, cy - 7, pw // 2 + 7, cy + 7],
              outline=(255, 220, 120), width=2)
    # Holder view: back of shield on the left of the view, forearm
    # coming in behind the centre grip.
    cx2 = pw + pw // 2 - 60
    d.rectangle([cx2 - 26, cy - 10, cx2 + 26, H - 60],
                fill=(198, 150, 110))
    paste_shield(cx2, cy, 340, back=True)
    d.rectangle([cx2 - 34, cy - 14, cx2 + 34, cy + 14],
                outline=(255, 220, 120), width=3)
    d.text((cx2 - 34, cy + 24), "centre grip", fill=(255, 220, 120))
    # Side schematic.
    cx3 = 2 * pw + pw // 2
    d.line([cx3 - 130, cy, cx3 + 130, cy], fill=(90, 100, 120))
    d.polygon([(cx3 + 130, cy), (cx3 + 112, cy - 8), (cx3 + 112, cy + 8)],
              fill=(90, 100, 120))
    d.text((cx3 + 58, cy - 34), "forward", fill=(170, 180, 200))
    # Shield plate (vertical bar), decorated face on the front side.
    d.rectangle([cx3 + 18, cy - 170, cx3 + 34, cy + 170],
                fill=(220, 225, 235))
    d.rectangle([cx3 + 34, cy - 170, cx3 + 40, cy + 170],
                fill=(190, 40, 50))
    d.text((cx3 + 48, cy - 170), "front", fill=(230, 235, 245))
    # Forearm + hand behind the centre.
    d.rectangle([cx3 - 120, cy - 22, cx3 + 18, cy + 22],
                fill=(198, 150, 110))
    d.ellipse([cx3 - 6, cy - 16, cx3 + 22, cy + 16],
              fill=(198, 150, 110), outline=(255, 220, 120), width=3)
    d.text((cx3 - 120, cy + 34), "arm / hand", fill=(255, 220, 120))
    img.save(ROOT / "preview_fix154_liberator_shield.png")
    print("shield frontal + centre grip display + preview written")


if __name__ == "__main__":
    main()
