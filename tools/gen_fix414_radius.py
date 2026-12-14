#!/usr/bin/env python3
"""fix414: 大剣「An Incarnate of the Radius」(ユニークアイテム) テクスチャ+モデル。

参考画像 image-b26ea9cb.png（銀の大剣、水色の宝玉、白背景
1024x1024）から、ユニーク剣の標準方式（fix100 エリュシデータと
同じ）で生成する:
- 白マット（縁に接続した近白のみ透明化、白フリンジなし）
- held 1024: 軸を45度に回し、グリップをモデル (6.0, 5.2) に焼き込み
- アイコン 64: 同じ絵をスロットいっぱいに
- heldモデル: 前後プレーン (fix42 UV) + 押し出しコア
- ベースモデル: handheld + saomod:held override（エリュシデータ同型）
冪等（同一入力で同一md5）。
"""
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
import gen_fix30 as g  # noqa: E402
from gen_fix45 import fix42_model, matte_white  # noqa: E402

g.CANVAS = 1024
g.GRIP_PX = (6.0 / 16 * 1024, (16 - 5.2) / 16 * 1024)

ROOT = Path(__file__).resolve().parent.parent
MEDIA = Path.home() / "workspace/user/media_library/image"
SPEC = {"src": "image-b26ea9cb.png", "grip_src": (215, 835),
        "pommel": (105, 975), "tip": (955, 75)}


def make_icon(tex):
    cropped = tex.crop(tex.getchannel("A").getbbox())
    icon = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    fitted = cropped.copy()
    fitted.thumbnail((62, 62), Image.LANCZOS)
    icon.alpha_composite(fitted, ((64 - fitted.width) // 2,
                                  (64 - fitted.height) // 2))
    return icon


def main():
    src = matte_white(Image.open(MEDIA / SPEC["src"]))
    tex, grip = g.build_texture(src, SPEC)
    tex = g.polish_texture(tex)
    a = np.array(tex)[:, :, 3]
    print("held", tex.size, "alpha255",
          round(float((a == 255).mean()), 4),
          "bbox", tex.getchannel("A").getbbox())
    assert tex.size == (1024, 1024)
    assert tex.getchannel("A").getbbox() is not None
    tex.save(g.TEX / "an_incarnate_of_the_radius_held.png", optimize=True)
    icon = make_icon(tex)
    icon.save(g.TEX / "an_incarnate_of_the_radius.png", optimize=True)
    print("icon", icon.size, "bbox", icon.getchannel("A").getbbox())
    model = fix42_model("an_incarnate_of_the_radius", tex, grip)
    for e in model["elements"]:
        assert all(0 <= e["from"][i] < e["to"][i] <= 16
                   for i in range(3)), e
    assert model["elements"][0]["faces"]["south"]["uv"] == [0, 0, 16, 16]
    assert model["elements"][1]["faces"]["north"]["uv"] == [16, 0, 0, 16]
    (g.MODEL / "an_incarnate_of_the_radius_held.json").write_text(
        json.dumps(model, indent=2) + "\n")
    print("held model elements", len(model["elements"]))
    # Base model: same shape as elucidator.json (icon + held override).
    base = json.loads((g.MODEL / "elucidator.json").read_text())
    base["textures"]["layer0"] = "saomod:item/an_incarnate_of_the_radius"
    base["overrides"][0]["model"] = "saomod:item/an_incarnate_of_the_radius_held"
    (g.MODEL / "an_incarnate_of_the_radius.json").write_text(
        json.dumps(base, indent=2) + "\n")
    print("base model written")


if __name__ == "__main__":
    main()
