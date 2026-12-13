#!/usr/bin/env python3
"""fix144: silvary rapier/staff held texture cross fix.

Form2 (rapier) -> silvary_eternity_spear_held, form3 (staff) ->
silvary_eternity_scythe_held. fix47 regenerated both via gen_fix30,
whose plane template still had the pre-fix42 swapped UVs
(south [16,0,0,16], north [0,0,16,16]), so front/back planes were
mirrored against the extrusion core -> crossed double image.
Swap to the fix42 convention used by sword/katana forms:
south [0,0,16,16], north [16,0,0,16]. Idempotent.
gen_fix30.py template is patched separately so regeneration stays fixed.
"""
import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
NAMES = ["silvary_eternity_spear_held", "silvary_eternity_scythe_held"]
WANT = {"south": [0, 0, 16, 16], "north": [16, 0, 0, 16]}

for name in NAMES:
    p = MODEL / f"{name}.json"
    d = json.loads(p.read_text())
    changed = 0
    for e in d["elements"]:
        if e["from"][:2] == [0, 0] and e["to"][:2] == [16, 16]:
            for face, uv in WANT.items():
                if face in e["faces"] and e["faces"][face].get("uv") != uv:
                    e["faces"][face]["uv"] = uv
                    changed += 1
    if changed:
        p.write_text(json.dumps(d, indent=2) + "\n")
    print(name, "swapped" if changed else "already ok")

# Preview: before (mirrored plane over core silhouette = cross) vs after.
S = 420
prev = Image.new("RGB", (S * 4, S + 34), (28, 28, 34))
dr = ImageDraw.Draw(prev)
labels = ["rapier before", "rapier after", "staff before", "staff after"]
for i, name in enumerate(NAMES):
    tex = Image.open(TEX / f"{name}.png").resize((S, S), Image.LANCZOS)
    d = json.loads((MODEL / f"{name}.json").read_text())
    core = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    cd = ImageDraw.Draw(core)
    for e in d["elements"]:
        if any(f in e["faces"] for f in ("north", "south")):
            continue
        x0, x1 = e["from"][0] / 16 * S, e["to"][0] / 16 * S
        y0, y1 = (16 - e["to"][1]) / 16 * S, (16 - e["from"][1]) / 16 * S
        cd.rectangle([x0, y0, x1, y1], fill=(120, 120, 140, 255))
    for j, img in enumerate([tex.transpose(Image.FLIP_LEFT_RIGHT), tex]):
        cell = Image.new("RGBA", (S, S), (40, 44, 60, 255))
        cell.alpha_composite(core)
        cell.alpha_composite(img)
        prev.paste(cell.convert("RGB"), ((i * 2 + j) * S, 34))
        dr.text(((i * 2 + j) * S + 8, 10), labels[i * 2 + j], fill=(255, 255, 0))
prev.save(ROOT / "preview_fix144_silvary.png")
print("preview_fix144_silvary.png")
