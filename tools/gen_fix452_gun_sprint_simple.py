#!/usr/bin/env python3
"""fix452: 銃は走行中だけ簡略表示.

通常の3Dモデルから小部品(照準・トリガー等、体積の小さい2要素)だけを
落とした *_3d_simple モデルを生成し、saomod:sprint_simple predicate
(走行中かつ手持ち) で切り替える。テクスチャ・スキン・表示位置・
シルエットの大枠は通常と同一なので見た目は大きく崩れない。
スキン variant も simple 版を用意し、走行中もスキン色を維持する。冪等。
"""
import json
import pathlib

from PIL import Image, ImageDraw

ROOT = pathlib.Path(__file__).resolve().parent.parent
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
SKINS = ["camo", "desert", "arctic", "pink", "gold", "cyber",
         "abyss", "crystal", "argent", "champion", "rogue"]


def volume(el):
    return abs((el["to"][0] - el["from"][0])
               * (el["to"][1] - el["from"][1])
               * (el["to"][2] - el["from"][2]))


def gun_ids():
    ids = []
    for f in sorted(MODELS.glob("*_3d.json")):
        if json.loads(f.read_text()).get("elements"):
            ids.append(f.name[:-len("_3d.json")])
    return ids


def main():
    ids = gun_ids()
    assert len(ids) == 67, len(ids)
    dropped = {}
    for gid in ids:
        base = json.loads((MODELS / f"{gid}_3d.json").read_text())
        elements = base["elements"]
        # 体積の小さい2要素だけ落とす(最低5要素は残す)
        order = sorted(range(len(elements)), key=lambda i: volume(elements[i]))
        drop = set(order[:min(2, len(elements) - 5)])
        dropped[gid] = len(drop)
        simple = {
            "textures": base["textures"],
            "elements": [e for i, e in enumerate(elements) if i not in drop],
            "display": base["display"],
        }
        (MODELS / f"{gid}_3d_simple.json").write_text(
            json.dumps(simple, indent=2) + "\n")
        for skin in SKINS:
            src = json.loads((MODELS / f"{gid}_3d_{skin}.json").read_text())
            variant = {"parent": f"saomod:item/{gid}_3d_simple",
                       "textures": src["textures"]}
            (MODELS / f"{gid}_3d_simple_{skin}.json").write_text(
                json.dumps(variant, indent=2) + "\n")
        # base model overrides: 既存 sprint 分を除いて末尾に追加
        model_path = MODELS / f"{gid}.json"
        model = json.loads(model_path.read_text())
        overrides = [o for o in model.get("overrides", [])
                     if "saomod:sprint_simple" not in o["predicate"]]
        overrides.append({
            "predicate": {"saomod:held": 1, "saomod:sprint_simple": 1},
            "model": f"saomod:item/{gid}_3d_simple"})
        for i, skin in enumerate(SKINS, start=1):
            overrides.append({
                "predicate": {"saomod:held": 1, "saomod:skin": i,
                              "saomod:sprint_simple": 1},
                "model": f"saomod:item/{gid}_3d_simple_{skin}"})
        model["overrides"] = overrides
        model_path.write_text(json.dumps(model, indent=2) + "\n")

    # 配線 assert
    client = (ROOT / "src/main/java/com/example/saomod/client/"
              "ClientSetup.java").read_text()
    assert "sprint_simple" in client and "isSprinting" in client
    for gid in ids:
        model = json.loads((MODELS / f"{gid}.json").read_text())
        sprint = [o for o in model["overrides"]
                  if "saomod:sprint_simple" in o["predicate"]]
        assert len(sprint) == 12, (gid, len(sprint))
        simple = json.loads((MODELS / f"{gid}_3d_simple.json").read_text())
        full = json.loads((MODELS / f"{gid}_3d.json").read_text())
        assert simple["textures"] == full["textures"]
        assert simple["display"] == full["display"]
        assert len(simple["elements"]) == len(full["elements"]) - dropped[gid]

    preview(ids, dropped)
    print(f"fix452 ok: {len(ids)} guns, dropped elements "
          f"{sum(dropped.values())} total")


def avg_color(tex_name, uv):
    im = Image.open(TEX / f"{tex_name}.png").convert("RGB")
    x0, y0, x1, y1 = [int(v) for v in uv]
    box = im.crop((x0, y0, x1, y1)).resize((1, 1))
    return box.getpixel((0, 0))


def draw_gun(draw, gid, simple, ox, oy, scale=14):
    name = f"{gid}_3d_simple" if simple else f"{gid}_3d"
    model = json.loads((MODELS / f"{name}.json").read_text())
    for el in model["elements"]:
        uv = el["faces"]["south"]["uv"]
        color = avg_color(f"{gid}_3d", uv)
        x0 = ox + el["from"][0] * scale
        x1 = ox + el["to"][0] * scale
        y1 = oy + (16 - el["from"][1]) * scale
        y0 = oy + (16 - el["to"][1]) * scale
        draw.rectangle([x0, y0, x1, y1], fill=color,
                       outline=(20, 20, 20))


def preview(ids, dropped):
    sample = ["ak47", "hecate_ii", "glock21", "scar_h"]
    W, H = 560, 150 + len(sample) * 190
    im = Image.new("RGB", (W, H), (32, 34, 40))
    d = ImageDraw.Draw(im)
    d.text((24, 18), "fix452 gun sprint-simple (running only)",
           fill=(240, 240, 240))
    d.text((24, 42), "left: normal   right: sprinting (small parts dropped)",
           fill=(180, 190, 200))
    y = 80
    for gid in sample:
        full = json.loads((MODELS / f"{gid}_3d.json").read_text())
        d.text((24, y), f"{gid}  elements {len(full['elements'])} -> "
                        f"{len(full['elements']) - dropped[gid]}",
               fill=(240, 220, 160))
        draw_gun(d, gid, False, 24, y + 24, scale=13)
        draw_gun(d, gid, True, 300, y + 24, scale=13)
        y += 190
    im.save(ROOT / "preview_fix452_gun_sprint_simple.png")


if __name__ == "__main__":
    main()
