#!/usr/bin/env python3
"""fix103: audit every model texture reference against local files.

Local check only (no network): every `saomod:` texture referenced from a
model JSON must exist under assets/saomod/textures/, and every registered
item id found in Mod*Items sources must have an item model and a ja_jp
lang entry. Repository-side comparison (which files are still missing on
GitHub and therefore need a user-uploaded ZIP) is done separately via the
GitHub connector directory listings.

Result on 2026-12-13: 310 texture refs, 0 missing locally.
Missing on GitHub were only the two held textures added in fix96
(nosada_n2_held.png, muramasa_f9_pink_held.png); the other 35 fix96 held
textures existed on GitHub as the old 512px versions, so the fix103
supplement ZIPs carry all 37 fix96 held textures (19 + 18 files).
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"


def main() -> int:
    refs = set()
    for path in (RES / "assets/saomod/models").rglob("*.json"):
        data = json.loads(path.read_text())

        def walk(obj):
            if isinstance(obj, dict):
                for key, val in obj.items():
                    if key == "textures" and isinstance(val, dict):
                        for tex in val.values():
                            if isinstance(tex, str) and tex.startswith("saomod:"):
                                refs.add(tex)
                    else:
                        walk(val)
            elif isinstance(obj, list):
                for item in obj:
                    walk(item)

        walk(data)

    missing = [
        ref
        for ref in sorted(refs)
        if not (RES / "assets/saomod/textures" / (ref.split(":", 1)[1] + ".png")).exists()
    ]
    print(f"texture refs: {len(refs)}, missing locally: {len(missing)}")
    for ref in missing:
        print("MISSING", ref)

    ids = set()
    for path in (ROOT / "src/main/java").rglob("*.java"):
        if "Items" in path.name:
            ids.update(
                re.findall(
                    r'\b(?:gun|weapon|item|register|sword|rapier|dagger|bow|ammo)'
                    r'\("([a-z0-9_]+)"',
                    path.read_text(errors="ignore"),
                )
            )
    models = {p.stem for p in (RES / "assets/saomod/models/item").glob("*.json")}
    ja = json.loads((RES / "assets/saomod/lang/ja_jp.json").read_text())
    no_model = [i for i in sorted(ids) if i not in models]
    no_lang = [
        i
        for i in sorted(ids)
        if f"item.saomod.{i}" not in ja and f"block.saomod.{i}" not in ja
    ]
    print(f"registered ids: {len(ids)}, without model: {no_model}, without ja lang: {no_lang}")
    return 1 if (missing or no_model or no_lang) else 0


if __name__ == "__main__":
    sys.exit(main())
