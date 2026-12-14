#!/usr/bin/env python3
"""fix375: SAコアをインベントリで動かす（暴走チートコード風）。

fix371の静止画64x64を16フレームのアニメーションテクスチャ化:
- 上下に浮遊＋わずかに回転・拡縮（核が脈打つ）
- 数フレームに1回グリッチ：横スライスがずれる、赤/シアンの
  RGB分離ゴースト、警告色（赤紫）に一瞬染まる
- 走査線（シアンの帯）が上から下へ流れる
- 周囲に火花ピクセル
64x1024の縦ストリップ＋sa_core.png.mcmeta（frametime 2）。
再実行時は先頭フレームを原画として使うので冪等。
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item/sa_core.png"
MCMETA = TEX.with_suffix(".png.mcmeta")
FRAMES = 16
GLITCH = {3, 7, 11, 14}


def load_base():
    # 原画はfix371スクリプトで毎回再生成（ストリップ化後も冪等）
    import importlib.util
    spec = importlib.util.spec_from_file_location(
        "gen_fix371", ROOT / "tools/gen_fix371_sa_core.py")
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    mod.main()
    im = Image.open(TEX).convert("RGBA")
    assert im.size == (64, 64), im.size
    return im


def hard_alpha(im):
    px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            px[x, y] = (r, g, b, 255 if a >= 110 else 0)
    return im


def frame(base, i):
    t = i / FRAMES
    # 脈動：拡縮＋回転＋浮遊
    scale = 1.0 + 0.05 * math.sin(t * math.pi * 4)
    angle = 3.0 * math.sin(t * math.pi * 2)
    size = max(8, round(64 * scale))
    im = base.resize((size, size), Image.LANCZOS)
    im = im.rotate(angle, resample=Image.BICUBIC, expand=False)
    canvas = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    dx = round(1.6 * math.sin(t * math.pi * 6))
    dy = round(2.2 * math.sin(t * math.pi * 4 + 0.7))
    if i in GLITCH:                    # グリッチ時は跳ねる
        dx += (2 if i % 2 else -2)
        dy += (-1 if i % 3 else 1)
    canvas.alpha_composite(im, ((64 - size) // 2 + dx,
                                (64 - size) // 2 + dy))

    if i in GLITCH:
        # 横スライスずれ
        rng = random.Random(3750 + i)
        for _ in range(4):
            y0 = rng.randrange(4, 56)
            h = rng.randrange(2, 6)
            shift = rng.choice([-5, -4, 4, 5])
            band = canvas.crop((0, y0, 64, y0 + h))
            canvas.paste(Image.new("RGBA", (64, h), (0, 0, 0, 0)),
                         (0, y0))
            canvas.alpha_composite(band, (shift, y0))
        # RGB分離ゴースト（赤を右、シアンを左へ）
        r, g, b, a = canvas.split()
        ghost = Image.merge("RGBA", (
            Image.new("L", (64, 64), 0), g, b, a))
        red = Image.merge("RGBA", (
            r, Image.new("L", (64, 64), 0),
            Image.new("L", (64, 64), 0), a))
        out = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        out.alpha_composite(ghost, (-2, 0))
        out.alpha_composite(red, (2, 0))
        out.alpha_composite(canvas, (0, 0))
        canvas = out
        if i == 11:                    # 警告フレーム：赤紫に染まる
            tint = Image.new("RGBA", (64, 64), (255, 40, 90, 70))
            tint.putalpha(canvas.split()[3].point(
                lambda v: 70 if v else 0))
            canvas.alpha_composite(tint)

    # 走査線（核の上だけ光る帯が流れる）
    scan_y = (i * 8) % 72 - 4
    px = canvas.load()
    for y in range(max(0, scan_y), min(64, scan_y + 3)):
        for x in range(64):
            r, g, b, a = px[x, y]
            if a:
                px[x, y] = (min(255, r + 90), min(255, g + 130),
                            255, a)
    # 火花ピクセル（暴走の放電）
    rng = random.Random(9100 + i)
    for _ in range(10 if i in GLITCH else 4):
        x, y = rng.randrange(2, 62), rng.randrange(2, 62)
        px[x, y] = rng.choice([(160, 240, 255, 255),
                               (255, 255, 255, 255),
                               (255, 70, 90, 255)])
    return hard_alpha(canvas)


def main():
    base = load_base()
    strip = Image.new("RGBA", (64, 64 * FRAMES), (0, 0, 0, 0))
    for i in range(FRAMES):
        strip.alpha_composite(frame(base, i), (0, 64 * i))
    strip.save(TEX, optimize=True)
    MCMETA.write_text(json.dumps(
        {"animation": {"frametime": 2, "interpolate": False}},
        indent=2) + "\n")
    print("wrote", TEX.name, strip.size, "frames", FRAMES)
    print("wrote", MCMETA.name)


if __name__ == "__main__":
    main()
