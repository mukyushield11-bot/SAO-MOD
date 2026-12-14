#!/usr/bin/env python3
"""fix351 preview + asserts: mate chopper reference-style texture."""
import hashlib
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
SQ = math.sqrt(0.5)


def px(s, t):
    return (round(9 + (s + t) * SQ), round(55 + (-s + t) * SQ))


def main():
    held = Image.open(TEX / "mate_chopper_held.png").convert("RGBA")
    icon = Image.open(TEX / "mate_chopper.png").convert("RGBA")
    assert held.size == icon.size == (64, 64)
    assert (TEX / "mate_chopper_held.png").read_bytes() == \
        (TEX / "mate_chopper.png").read_bytes()
    a = np.array(held)
    assert set(np.unique(a[:, :, 3])) <= {0, 255}
    # five holes: centres transparent
    for cs, ct in [(20.5, -5.0), (29.5, -8.5), (38.5, -7.5),
                   (47.5, -10.0), (54.5, -9.5)]:
        x, y = px(cs, ct)
        assert a[y, x, 3] == 0, (cs, ct, x, y)
    opaque = a[:, :, 3] > 0
    dark = opaque & (a[:, :, :3].max(axis=2) < 80)
    bright = opaque & (a[:, :, :3].min(axis=2) > 235)
    assert dark.sum() > 350, dark.sum()      # black wavy area + grip
    assert bright.sum() > 180, bright.sum()  # pale blade + glowing edge
    assert opaque.sum() > 1100, opaque.sum()  # wide cleaver silhouette
    base = json.loads((MODEL / "mate_chopper_held.json").read_text())
    assert base["textures"]["all"] == "saomod:item/mate_chopper_held"
    scales = [base["display"]["thirdperson_righthand"]["scale"][0]]
    for g in range(1, 8):
        m = json.loads((MODEL / f"mate_chopper_held_g{g}.json").read_text())
        assert m["elements"] == base["elements"], g
        scales.append(m["display"]["thirdperson_righthand"]["scale"][0])
    assert scales == sorted(scales) and scales[0] == 1.327, scales
    gen = (ROOT / "tools/gen_fix351_mate_chopper.py").read_text()
    for token in ("holes", "wave", "glowing edge", "mate_chopper_held_g"):
        assert token in gen, token

    W, H = 1180, 760
    im = Image.new("RGB", (W, H), (32, 36, 44))
    d = ImageDraw.Draw(im)
    d.text((28, 22), "fix351 メイトチョッパー 参考画像の感じに",
           font=ImageFont.truetype(FONTB, 34), fill=(255, 255, 255))
    d.text((28, 70), "幅広の矩形鉈／背側の黒い波模様／穴5つ／淡い刃＋白く光る刃先",
           font=ImageFont.truetype(FONT, 22), fill=(190, 198, 212))
    # big new texture on checker-ish panel
    d.rectangle([28, 116, 28 + 512, 116 + 512], fill=(46, 50, 62),
                outline=(84, 92, 108))
    big = held.resize((512, 512), Image.NEAREST)
    im.paste(big, (28, 116), big)
    d.text((28, 640), "held／アイコン共通 64×64（拡大表示）",
           font=ImageFont.truetype(FONT, 20), fill=(170, 178, 190))
    # actual size + growth schematic
    x0 = 590
    d.text((x0, 116), "実寸", font=ImageFont.truetype(FONTB, 24),
           fill=(255, 209, 102))
    d.rectangle([x0, 152, x0 + 128, 152 + 128], fill=(46, 50, 62),
                outline=(84, 92, 108))
    s2 = held.resize((128, 128), Image.NEAREST)
    im.paste(s2, (x0, 152), s2)
    d.text((x0 + 150, 152), "成長表示スケール（模式）",
           font=ImageFont.truetype(FONTB, 24), fill=(255, 209, 102))
    for i, sc in enumerate(scales):
        size = round(46 * sc / scales[0])
        gx = x0 + 150 + (i % 4) * 104
        gy = 196 + (i // 4) * 128
        th = held.resize((size, size), Image.NEAREST)
        im.paste(th, (gx, gy + 84 - size), th)
        d.text((gx + 4, gy + 88), f"g{i} {sc:.2f}×" if i else f"通常 {sc:.2f}×",
               font=ImageFont.truetype(FONT, 16), fill=(200, 206, 218))
    notes = [
        "・黒地の穴5つは透過（向こうが見える）",
        "・柄は背側寄り、真鍮色の曲がった鍔",
        "・heldモデル要素は新しい輪郭から再生成、",
        "　成長 g1〜g7 も同期（スケール維持）",
        "・テクスチャ2枚はZIPアップロード",
    ]
    for i, t in enumerate(notes):
        d.text((x0, 500 + i * 34), t, font=ImageFont.truetype(FONT, 21),
               fill=(220, 226, 236))
    out = ROOT / "preview_fix351_mate_chopper.png"
    im.save(out)
    print(out.name, im.size, hashlib.md5(out.read_bytes()).hexdigest()[:12],
          "dark", int(dark.sum()), "bright", int(bright.sum()),
          "opaque", int(opaque.sum()))


if __name__ == "__main__":
    main()
