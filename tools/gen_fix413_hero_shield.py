#!/usr/bin/env python3
"""fix413: 別世界の勇者の盾 テクスチャ+モデル。

参考画像 image-d1dfad62.png（銀の盾＋緑の宝玉、白背景1024x1024）
から生成する:
- 白マット（縁に接続した近白のみ透明化、gen_fix45.matte_white）
- held 1024: 盾を正面向きのままキャンバスいっぱいに
- アイコン 64: 同じ絵をスロットいっぱいに
- モデル: リベレイターの盾と同型（held/blocking の前後プレーン+
  押し出しコア、ベースは held/blocking override）
冪等（同一入力で同一md5）。
"""
import json
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from gen_fix45 import matte_white  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
MEDIA = Path.home() / "workspace/user/media_library/image"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"
ID = "otherworld_hero_shield"


def fit(tex, size, pad):
    cropped = tex.crop(tex.getchannel("A").getbbox())
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    fitted = cropped.copy()
    fitted.thumbnail((size - pad * 2, size - pad * 2), Image.LANCZOS)
    out.alpha_composite(fitted, ((size - fitted.width) // 2,
                                 (size - fitted.height) // 2))
    return out


def main():
    src = matte_white(Image.open(MEDIA / "image-d1dfad62.png"))
    held = fit(src, 1024, 24)
    assert held.size == (1024, 1024)
    bbox = held.getchannel("A").getbbox()
    assert bbox is not None and bbox[2] - bbox[0] > 600, bbox
    held.save(TEX / f"{ID}_held.png", optimize=True)
    icon = fit(src, 64, 1)
    icon.save(TEX / f"{ID}.png", optimize=True)
    print("held", held.size, bbox, "icon", icon.size,
          icon.getchannel("A").getbbox())
    # Models: same shape as liberator_shield, texture/id renamed.
    for suffix in ("", "_held", "_blocking"):
        model = json.loads(
            (MODEL / f"liberator_shield{suffix}.json").read_text())
        text = json.dumps(model, indent=2).replace(
            "liberator_shield", ID) + "\n"
        (MODEL / f"{ID}{suffix}.json").write_text(text)
        print("model", f"{ID}{suffix}.json")


if __name__ == "__main__":
    main()
