#!/usr/bin/env python3
"""fix17: flat-sprite large held display for swords (preview_hold2 proposal).

- Removes saomod:held 3D override from night_sky_sword / blue_rose_sword.
- Applies large handheld display to concept swords, base swords, and
  SAOP SWORD/RAPIER/DAGGER/CURVED/KATANA/KNIFE/GREATSWORD categories.
- gui display untouched (slot stays flat icon).
"""
import json
import os
import re

ROOT = os.path.join(os.path.dirname(__file__), "..",
                    "src/main/resources/assets/saomod/models/item")

CONCEPT = [
    "night_sky_sword", "blue_rose_sword", "red_rose_sword",
    "fragrant_olive_sword", "fragrant_olive_sword_transparent",
    "time_piercing_sword", "heaven_piercing_sword", "black_lily_sword",
    "radiant_light", "verduras_anima", "silvary_eternity",
]
BASE = ["elucidator", "dark_repulser", "guilty_thorn", "lambent_light",
        "sweep_saber"]
RAPIERS = {"radiant_light", "lambent_light"}

# SAOP categories from ModSaopItems.java
SAOP_JAVA = os.path.join(os.path.dirname(__file__), "..",
                         "src/main/java/com/example/saomod/ModSaopItems.java")
INCLUDE_CATS = {"SWORD", "RAPIER", "DAGGER", "CURVED", "KATANA", "KNIFE",
                "GREATSWORD"}
saop = []
for m in re.finditer(r'weapon\("([a-z0-9_]+)",\s*"([A-Z]+)"',
                     open(SAOP_JAVA).read()):
    if m.group(2) in INCLUDE_CATS:
        saop.append(m.group(1))
        if m.group(2) == "RAPIER":
            RAPIERS.add(m.group(1))

TARGETS = list(dict.fromkeys(CONCEPT + BASE + saop))


def display(rapier):
    third = 1.8 if rapier else 2.0
    first = 1.45 if rapier else 1.6
    return {
        "thirdperson_righthand": {
            "rotation": [0, -90, 55],
            "translation": [0, 5.5, 0.5],
            "scale": [third, third, third],
        },
        "thirdperson_lefthand": {
            "rotation": [0, 90, -55],
            "translation": [0, 5.5, 0.5],
            "scale": [third, third, third],
        },
        "firstperson_righthand": {
            "rotation": [0, -90, 25],
            "translation": [0.8, 2.8, 0.8],
            "scale": [first, first, first],
        },
        "firstperson_lefthand": {
            "rotation": [0, 90, -25],
            "translation": [0.8, 2.8, 0.8],
            "scale": [first, first, first],
        },
    }


changed = []
for name in TARGETS:
    path = os.path.join(ROOT, name + ".json")
    with open(path) as f:
        model = json.load(f)
    before = json.dumps(model, sort_keys=True)
    # Drop the held-3D override (night/blue); keep other overrides
    # (e.g. fragrant_olive petals_out).
    if "overrides" in model:
        kept = [o for o in model["overrides"]
                if "saomod:held" not in o.get("predicate", {})]
        if kept:
            model["overrides"] = kept
        else:
            del model["overrides"]
    disp = model.get("display", {})
    disp.update(display(name in RAPIERS))  # gui etc. preserved
    model["display"] = disp
    if json.dumps(model, sort_keys=True) != before:
        with open(path, "w") as f:
            json.dump(model, f, indent=2)
            f.write("\n")
        changed.append(name)

print(f"targets={len(TARGETS)} rapiers={sorted(RAPIERS)}")
print(f"changed={len(changed)}")
for c in changed:
    print(" ", c)
