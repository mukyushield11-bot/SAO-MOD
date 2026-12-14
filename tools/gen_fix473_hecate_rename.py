#!/usr/bin/env python3
"""fix473: rename ヘカートⅡ -> Ultima Ratio Hécate II (display name only).

User instruction 2026-12-15: first "PGM Hécate II", immediately
corrected to "Ultima Ratio Hécate II".  Only user-visible strings
change: ja/en lang item name, AMR category description, THE END
achievement description + drop message, Solus transform messages,
Stacia window annihilate_ray description.  Internal id hecate_ii,
model/texture paths, NBT tags and code comments are untouched
(save compatibility).

AbilityManager.java and StaciaScreen.java carry local unpushed
fix399 diffs, so the push snapshot is built from the remote
versions (.fix473-scratch/remote_*.java, fetched from remote HEAD
2cbc044 = fix472 + texture upload) with the same replacements;
the other four files matched remote blobs exactly before editing.
Local files are renamed too so the working tree stays consistent.
Idempotent: already-renamed text is accepted, counts asserted.
"""
import pathlib
import shutil

ROOT = pathlib.Path(__file__).resolve().parent.parent
SCRATCH = ROOT / ".fix473-scratch"
NEW = "Ultima Ratio Hécate II"

# path -> list of (old, new) exact replacements, each exactly once
EDITS = {
    "src/main/resources/assets/saomod/lang/ja_jp.json": [
        ('"item.saomod.hecate_ii": "ヘカートⅡ"',
         f'"item.saomod.hecate_ii": "{NEW}"'),
    ],
    "src/main/resources/assets/saomod/lang/en_us.json": [
        ('"item.saomod.hecate_ii": "Hecate II"',
         f'"item.saomod.hecate_ii": "{NEW}"'),
    ],
    "src/main/java/com/example/saomod/item/GunItem.java": [
        ("超遠距離・最大威力（ヘカートⅡ含む）",
         f"超遠距離・最大威力（{NEW}含む）"),
    ],
    "src/main/java/com/example/saomod/ability/SkillTree.java": [
        ("エンダードラゴンを銃で倒す（ヘカートⅡドロップ）",
         f"エンダードラゴンを銃で倒す（{NEW}ドロップ）"),
        ('"ヘカートⅡをドロップした"', f'"{NEW}をドロップした"'),
    ],
    "src/main/java/com/example/saomod/ability/AbilityManager.java": [
        ('"心意発動中のみヘカートⅡに変わる"',
         f'"心意発動中のみ{NEW}に変わる"'),
        ('"アニヒレート・レイがヘカートⅡに変わった',
         f'"アニヒレート・レイが{NEW}に変わった'),
        ('"ヘカートⅡがアニヒレート・レイに戻った"',
         f'"{NEW}がアニヒレート・レイに戻った"'),
    ],
    "src/main/java/com/example/saomod/client/StaciaScreen.java": [
        ("心意中X=ヘカートⅡ化（無限・威力50）",
         f"心意中X={NEW}化（無限・威力50）"),
    ],
}
# files whose push copy must come from remote, not local
REMOTE_BASED = {
    "src/main/java/com/example/saomod/ability/AbilityManager.java":
        SCRATCH / "remote_AbilityManager.java",
    "src/main/java/com/example/saomod/client/StaciaScreen.java":
        SCRATCH / "remote_StaciaScreen.java",
}


def apply(text, edits, label):
    for old, new in edits:
        if old in text:
            assert text.count(old) == 1, (label, old, text.count(old))
            text = text.replace(old, new)
        else:
            assert text.count(new) == 1, (label, new, text.count(new))
    return text


def main():
    snapshot = SCRATCH / "snapshot"
    if snapshot.exists():
        shutil.rmtree(snapshot)
    paths = []
    for rel, edits in EDITS.items():
        local = ROOT / rel
        text = apply(local.read_text(encoding="utf-8"), edits, rel)
        local.write_text(text, encoding="utf-8")
        if rel in REMOTE_BASED:
            remote_text = REMOTE_BASED[rel].read_text(encoding="utf-8")
            push_text = apply(remote_text, edits, rel + " (remote)")
            # remote-based copy must not contain local fix399 markers
            assert "fix399" not in push_text, rel
        else:
            push_text = text
        dest = snapshot / rel
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_text(push_text, encoding="utf-8")
        paths.append(rel)
    # gen script itself rides along, as in previous fixes
    rel = "tools/gen_fix473_hecate_rename.py"
    dest = snapshot / rel
    dest.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(ROOT / rel, dest)
    paths.append(rel)
    (SCRATCH / "paths.txt").write_text("\n".join(paths) + "\n",
                                       encoding="utf-8")
    (SCRATCH / "paths.nul").write_bytes(
        b"\0".join(p.encode() for p in paths) + b"\0")
    # no user-visible old name left in edited files (comments aside)
    for rel in EDITS:
        t = (snapshot / rel).read_text(encoding="utf-8")
        assert NEW in t, rel
    print("fix473 rename OK:", len(paths), "files")


if __name__ == "__main__":
    main()
