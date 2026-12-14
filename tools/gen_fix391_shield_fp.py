#!/usr/bin/env python3
"""fix391: Liberator shield first-person idle pose.

User screenshot (image-2efd0274.png): shield tucked small in the
lower-left of the first-person view instead of the big side plate
at mid-left. Idle held model FP scale 1.25 -> 0.72, pushed
outward (+x in display space mirrors to the holding side) and
down (y 1.0 -> -3.8). Blocking model unchanged (fix242 raised
pose), third person / GUI / ground unchanged.
Idempotent: rewrites only the two FP display entries of the base
and held models, preserving everything else byte-for-byte apart
from JSON formatting of those entries via targeted text replace.
"""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MODELS = [
    ROOT / "src/main/resources/assets/saomod/models/item/liberator_shield.json",
    ROOT / "src/main/resources/assets/saomod/models/item/liberator_shield_held.json",
]
BLOCKING = ROOT / "src/main/resources/assets/saomod/models/item/liberator_shield_blocking.json"

NEW = {
    "firstperson_righthand": {
        "rotation": [0, -90, 0],
        "translation": [1.8, -3.8, 0.5],
        "scale": [0.72, 0.72, 0.72],
    },
    "firstperson_lefthand": {
        "rotation": [0, 90, 0],
        "translation": [1.8, -3.8, 0.5],
        "scale": [0.72, 0.72, 0.72],
    },
}


def fmt(entry):
    rot = ", ".join(str(v) for v in entry["rotation"])
    tra = ", ".join(str(v) for v in entry["translation"])
    sca = ", ".join(str(v) for v in entry["scale"])
    return ('{\n      "rotation": [%s],\n      "translation": [%s],\n'
            '      "scale": [%s]\n    }' % (rot, tra, sca))


def patch(path):
    text = path.read_text(encoding="utf-8")
    for key, entry in NEW.items():
        # Replace the whole object for this display key. Display
        # entries contain no nested objects, so [^{}]* is safe.
        pattern = re.compile(r'("%s"\s*:\s*)\{[^{}]*\}' % key)
        text, n = pattern.subn(lambda m: m.group(1) + fmt(entry), text, count=1)
        assert n == 1, (path, key)
    path.write_text(text, encoding="utf-8")
    data = json.loads(path.read_text(encoding="utf-8"))
    for key, entry in NEW.items():
        got = data["display"][key]
        assert got["rotation"] == entry["rotation"], (path, key, got)
        assert got["translation"] == entry["translation"], (path, key, got)
        assert got["scale"] == entry["scale"], (path, key, got)
    # Third person untouched.
    assert data["display"]["thirdperson_lefthand"]["scale"] == [1.9, 1.9, 1.9]
    assert data["display"]["gui"]["scale"] == [1.0, 1.0, 1.0]


def main():
    for path in MODELS:
        patch(path)
    # Blocking pose (fix242) must stay raised/larger than idle.
    blocking = json.loads(BLOCKING.read_text(encoding="utf-8"))
    fp = blocking["display"]["firstperson_lefthand"]
    assert fp["scale"] == [1.55, 1.55, 1.55], fp
    assert fp["translation"] == [0, -3.6, -2.0], fp
    print("fix391 shield FP pose applied:", [p.name for p in MODELS])


if __name__ == "__main__":
    main()
