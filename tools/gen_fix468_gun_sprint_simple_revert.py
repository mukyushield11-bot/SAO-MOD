#!/usr/bin/env python3
"""fix468: 銃全部を簡略化前(fix452前)に戻す.

fix452の走行中簡略表示を全銃67種で廃止する:
- baseモデルの saomod:sprint_simple override (各12件: 通常+スキン11)
  を全て除去し、走行中も通常の *_3d / スキンvariant を表示する。
- ClientSetup の sprint_simple predicate 登録と
  sprintSimplePredicate メソッドを除去する。
*_3d_simple*.json ファイル自体は参照されなくなるだけなので残す
(GitHub統合ではファイル削除ができないため)。冪等。
"""
import json
import pathlib
import sys

ROOT = (pathlib.Path(sys.argv[1]).resolve() if len(sys.argv) > 1
        else pathlib.Path(__file__).resolve().parent.parent)
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"
CLIENT = ROOT / "src/main/java/com/example/saomod/client/ClientSetup.java"

REGISTER_BLOCK = """            // fix452: 走行中だけ銃を簡略表示(小部品を落とした
            // *_3d_simple モデル)。テクスチャ/スキン/位置は通常と同一。
            ResourceLocation sprintSimple =
                    new ResourceLocation(SaoMod.MOD_ID, "sprint_simple");
            for (RegistryObject<Item> gun : ModGunItems.ALL_GUNS) {
                ItemProperties.register(gun.get(), sprintSimple,
                        ClientSetup::sprintSimplePredicate);
            }
            ItemProperties.register(ModItems.HECATE_II.get(), sprintSimple,
                    ClientSetup::sprintSimplePredicate);
"""

PREDICATE_BLOCK = """    /** fix452: 1 while the holder is sprinting with this stack in a
     *  hand (guns swap to the simplified *_3d_simple model only then). */
    private static float sprintSimplePredicate(ItemStack stack,
                                       net.minecraft.client.multiplayer.ClientLevel level,
                                       LivingEntity entity, int seed) {
        if (renderingGui) {
            return 0.0F;
        }
        return entity != null && entity.isSprinting()
                && (entity.getMainHandItem() == stack
                        || entity.getOffhandItem() == stack)
                ? 1.0F : 0.0F;
    }

"""


def gun_ids():
    ids = []
    for f in sorted(MODELS.glob("*_3d.json")):
        if json.loads(f.read_text()).get("elements"):
            ids.append(f.name[:-len("_3d.json")])
    return ids


def main():
    ids = gun_ids()
    assert len(ids) == 67, len(ids)
    removed = 0
    changed = 0
    for gid in ids:
        path = MODELS / f"{gid}.json"
        model = json.loads(path.read_text())
        overrides = model.get("overrides", [])
        kept = [o for o in overrides
                if "saomod:sprint_simple" not in o["predicate"]]
        removed += len(overrides) - len(kept)
        # 簡略化前と同じ: held通常1 + スキン11 = 12 override
        assert len(kept) == 12, (gid, len(kept))
        assert all("_3d_simple" not in o["model"] for o in kept), gid
        if kept != overrides:
            model["overrides"] = kept
            path.write_text(json.dumps(model, indent=2) + "\n")
            changed += 1

    client = CLIENT.read_text()
    if REGISTER_BLOCK in client:
        client = client.replace(REGISTER_BLOCK, "", 1)
        changed += 1
    if PREDICATE_BLOCK in client:
        client = client.replace(PREDICATE_BLOCK, "", 1)
        changed += 1
    CLIENT.write_text(client)

    # 配線 assert: sprint_simple がどこにも残っていない
    assert "sprint_simple" not in CLIENT.read_text()
    assert "sprintSimplePredicate" not in CLIENT.read_text()
    for gid in ids:
        model = json.loads((MODELS / f"{gid}.json").read_text())
        assert all("saomod:sprint_simple" not in o["predicate"]
                   for o in model["overrides"]), gid
    print(f"fix468 ok: {len(ids)} guns, removed {removed} sprint_simple "
          f"overrides, changed files {changed}")


if __name__ == "__main__":
    main()
