#!/usr/bin/env python3
"""fix395: conventional (vanilla) shield gets the Liberator design,
held facing front.

User: reference image (white/silver shield, red cross) --
"change the conventional shield to this too, held facing front".
- assets/minecraft/models/item/shield.json overrides the vanilla
  shield model: inventory icon = liberator_shield (64px, same
  design), held = liberator_shield_held (1024), blocking =
  liberator_shield_blocking. Banner-pattern rendering is replaced
  by the fixed design, as requested.
- Front stance display transforms on base/held/blocking (shared by
  Liberator + vanilla): third person pushed forward off the body
  and slightly larger so the face reads from the front; first
  person idle centred low in front (scale 0.95, was the fix391
  lower-left tuck 0.72 -- superseded by the front-stance request),
  blocking centred low and larger, crosshair area kept clear.
Idempotent.
"""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SAO = ROOT / "src/main/resources/assets/saomod/models/item"
MC = ROOT / "src/main/resources/assets/minecraft/models/item"

IDLE = {
    "thirdperson_righthand": {"rotation": [0, -90, 0],
                              "translation": [0, 2.4, 1.2],
                              "scale": [2.15, 2.15, 2.15]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0],
                             "translation": [0, 2.4, 1.2],
                             "scale": [2.15, 2.15, 2.15]},
    "firstperson_righthand": {"rotation": [0, -90, 0],
                              "translation": [0, -3.2, 0],
                              "scale": [0.95, 0.95, 0.95]},
    "firstperson_lefthand": {"rotation": [0, 90, 0],
                             "translation": [0, -3.2, 0],
                             "scale": [0.95, 0.95, 0.95]},
}
BLOCKING = {
    "thirdperson_righthand": {"rotation": [0, -90, 0],
                              "translation": [0, 2.6, 1.4],
                              "scale": [2.55, 2.55, 2.55]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0],
                             "translation": [0, 2.6, 1.4],
                             "scale": [2.55, 2.55, 2.55]},
    "firstperson_righthand": {"rotation": [0, -90, 0],
                              "translation": [0, -3.4, -1.5],
                              "scale": [1.45, 1.45, 1.45]},
    "firstperson_lefthand": {"rotation": [0, 90, 0],
                             "translation": [0, -3.4, -1.5],
                             "scale": [1.45, 1.45, 1.45]},
}


def fmt(entry):
    rot = ", ".join(str(v) for v in entry["rotation"])
    tra = ", ".join(str(v) for v in entry["translation"])
    sca = ", ".join(str(v) for v in entry["scale"])
    return ('{\n      "rotation": [%s],\n      "translation": [%s],\n'
            '      "scale": [%s]\n    }' % (rot, tra, sca))


def patch(path, entries):
    text = path.read_text(encoding="utf-8")
    for key, entry in entries.items():
        pattern = re.compile(r'("%s"\s*:\s*)\{[^{}]*\}' % key)
        text, n = pattern.subn(lambda m: m.group(1) + fmt(entry), text, count=1)
        assert n == 1, (path, key)
    path.write_text(text, encoding="utf-8")
    data = json.loads(path.read_text(encoding="utf-8"))
    for key, entry in entries.items():
        got = data["display"][key]
        assert got == entry, (path, key, got)


def main():
    patch(SAO / "liberator_shield.json", IDLE)
    patch(SAO / "liberator_shield_held.json", IDLE)
    patch(SAO / "liberator_shield_blocking.json", BLOCKING)
    # Vanilla shield: same base model content as Liberator shield.
    MC.mkdir(parents=True, exist_ok=True)
    base = (SAO / "liberator_shield.json").read_text(encoding="utf-8")
    (MC / "shield.json").write_text(base, encoding="utf-8")
    data = json.loads(base)
    assert data["textures"]["layer0"] == "saomod:item/liberator_shield"
    models = [o["model"] for o in data["overrides"]]
    assert models == ["saomod:item/liberator_shield_held",
                      "saomod:item/liberator_shield_blocking"], models
    print("fix395 shield front stance applied; vanilla shield overridden")


if __name__ == "__main__":
    main()
