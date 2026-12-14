#!/usr/bin/env python3
"""fix410 preview asserts: 41 material weapons wiring."""
import json, pathlib
ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/saomod"
DATA = ROOT / "src/main/resources/data/saomod"
java = (ROOT / "src/main/java/com/example/saomod/ModSaopItems.java").read_text()
wc = (ROOT / "src/main/java/com/example/saomod/WeaponCategories.java").read_text()
cs = (ROOT / "src/main/java/com/example/saomod/client/ClientSetup.java").read_text()
ja = json.loads((ASSETS / "lang/ja_jp.json").read_text())
en = json.loads((ASSETS / "lang/en_us.json").read_text())
mats = ["wooden", "stone", "iron", "golden", "diamond", "netherite"]
kinds = ["spear", "scythe", "round_shield", "dagger", "greatsword", "katana"]
ids = []
for kind in kinds:
    for m in mats:
        ids.append("vanilla_iron_scythe" if (m, kind) == ("iron", "scythe")
                   else f"{m}_{kind}")
ids += [f"{m}_boomerang" for m in mats[1:]]
assert len(ids) == 41 and len(set(ids)) == 41
for iid in ids:
    assert f'"{iid}"' in java, iid
    assert (ASSETS / f"textures/item/{iid}.png").exists(), iid
    model = json.loads((ASSETS / f"models/item/{iid}.json").read_text())
    assert model["textures"]["layer0"] == f"saomod:item/{iid}"
    recipe = json.loads((DATA / f"recipes/{iid}.json").read_text())
    assert recipe["result"]["item"] == f"saomod:{iid}"
    assert f"item.saomod.{iid}" in ja and f"item.saomod.{iid}" in en
for m in mats:
    assert f'"{m}_greatsword"' in wc
    assert (ASSETS / f"models/item/{m}_round_shield_blocking.json").exists()
assert "_round_shield" in cs and "blocking" in cs
assert "木の槍" in ja.values() and "ネザライトの刀" in ja.values()
assert "石のブーメラン" in ja.values()
print("fix410 preview asserts OK (41 weapons)")
