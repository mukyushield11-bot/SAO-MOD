#!/usr/bin/env python3
"""fix454: 盾が一人称で何も見えない不具合の修正.

原因: 盾モデルの firstperson display rotation が剣と同じ
[0,-90,0]/[0,90,0] で、盾の板(south=正面/north=裏面)が
視線と平行(真横向き)になり、縁しか見えなかった。
translation y=-3.2 で下に沈んでいたため縁すら画面外だった。

修正: firstperson rotation を [0,180,0] にして裏面(north)を
保持者側=カメラへ正対させ、idle は y=-1.8 まで上げて
左下/右下に裏面が見えるようにする。blocking の
リベレイター/勇者は面が大きくなる分 y=-4.0 に下げて
照準を塞がない。丸盾 blocking は従来位置のまま回転だけ。
三人称・GUI・地面・額縁・テクスチャは不変。冪等。
"""
import json
import pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"
VANILLA = ROOT / "src/main/resources/assets/minecraft/models/item/shield.json"

ROUND = ["wooden", "stone", "iron", "golden", "diamond", "netherite"]
FILES = [VANILLA]
for m in ROUND:
    for suffix in ("", "_blocking", "_held", "_held_blocking"):
        FILES.append(MODELS / f"{m}_round_shield{suffix}.json")
for name in ("liberator_shield", "otherworld_hero_shield"):
    for suffix in ("", "_held", "_blocking"):
        FILES.append(MODELS / f"{name}{suffix}.json")


def is_blocking(path):
    return path.name.endswith("_blocking.json")


def is_big_blocking(path):
    return path.name in ("liberator_shield_blocking.json",
                         "otherworld_hero_shield_blocking.json")


def main():
    for path in FILES:
        model = json.loads(path.read_text())
        display = model["display"]
        # 三人称は不変であることを保証(敵側正面のまま)
        assert display["thirdperson_righthand"]["rotation"] == [0, -90, 0], path
        assert display["thirdperson_lefthand"]["rotation"] == [0, 90, 0], path
        for hand in ("firstperson_righthand", "firstperson_lefthand"):
            fp = display[hand]
            fp["rotation"] = [0, 180, 0]  # 裏面(north)がカメラに正対
            if is_big_blocking(path):
                fp["translation"][1] = -4.0
            elif not is_blocking(path):
                fp["translation"][1] = -1.8
            # 丸盾 blocking は従来 translation のまま
        path.write_text(json.dumps(model, indent=2) + "\n")

    # 検証: 全盾 firstperson が裏面正対、idle が画面内に入る高さ
    for path in FILES:
        model = json.loads(path.read_text())
        for hand in ("firstperson_righthand", "firstperson_lefthand"):
            fp = model["display"][hand]
            assert fp["rotation"] == [0, 180, 0], (path, hand)
            if not is_blocking(path):
                # 中心 y = -0.52 + ty/16, 上端 = 中心 + scale/2
                top = -0.52 + fp["translation"][1] / 16 + fp["scale"][1] / 2
                assert top > -0.25, (path, hand, top)
    print(f"fix454: {len(FILES)} shield models, firstperson back-facing OK")


if __name__ == "__main__":
    main()
