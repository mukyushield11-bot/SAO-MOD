#!/usr/bin/env python3
"""fix354: アイアン・サイズを参考画像（長い黒鉄の柄＋垂れる大鎌刃）の感じに
描き直す。64x64、アイコン兼用（held上書きなし）。

参考: 柄は長く細い黒鉄で、要所に滑り止めのリング溝。刃は柄の先から
直角気味に垂れて大きく湾曲し、内側の刃に細かい鋸歯、刃身は暗い青灰。
テクスチャ内では持った時の向き（柄尻=左下、穂先=右上）に合わせて
参考を180度回した配置にする。硬い暗色輪郭・多階調はfix344の64px調。冪等。
"""
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
SS = 4


def shade(c, f):
    return tuple(max(0, min(255, round(x * f))) for x in c) + (255,)


def mix(c, d, f):
    return tuple(round(x + (y - x) * f) for x, y in zip(c, d)) + (255,)


def finish(im):
    im = im.resize((64, 64), Image.BOX)
    a = np.array(im).astype(np.int16)
    mask = a[:, :, 3] >= 110
    yy, xx = np.mgrid[0:64, 0:64]
    noise = ((xx * 37 + yy * 17) % 7 - 3) * 2
    for c in range(3):
        a[:, :, c] = np.clip(a[:, :, c] + noise, 0, 255)
    er = mask.copy()
    er[1:, :] &= mask[:-1, :]; er[:-1, :] &= mask[1:, :]
    er[:, 1:] &= mask[:, :-1]; er[:, :-1] &= mask[:, 1:]
    edge = mask & ~er
    dark = np.array([18, 22, 30])
    a[edge, :3] = (a[edge, :3] * 0.32 + dark * 0.68).astype(np.int16)
    out = np.zeros((64, 64, 4), dtype=np.uint8)
    out[mask, :3] = a[mask, :3].astype(np.uint8)
    out[mask, 3] = 255
    return Image.fromarray(out, "RGBA")


def draw_scythe():
    im = Image.new("RGBA", (64 * SS, 64 * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)

    def P(pts):
        return [(x * SS, y * SS) for x, y in pts]

    def poly(pts, fill):
        d.polygon(P(pts), fill=fill)

    def line(pts, fill, w=1.0):
        d.line(P(pts), fill=fill, width=max(1, round(w * SS)), joint="curve")

    iron = (68, 74, 82)        # 黒鉄の柄
    blade = (96, 114, 118)       # 暗い青灰の刃身

    # --- 刃（先に描いて柄の付け根に隠す） ---
    # 背（外側）: 付け根(57,34)から上へ湾曲して切っ先(39,2)
    outer = [(57, 35), (58.5, 27), (57.5, 18), (54, 10), (48.5, 4.5),
             (42, 1.8), (38.5, 1.5)]
    # 刃（内側）: 切っ先から付け根へ戻る。幅は付け根で約8px
    inner = [(42.5, 8), (46.5, 16), (48.5, 24), (48.5, 32), (47.5, 36)]
    poly(outer + inner, shade(blade, 1.0))
    # 刃身の陰影: 背側を暗く、刃側を明るく
    poly([(57, 35), (58.5, 27), (57.5, 18), (54, 10), (50, 6),
          (53.5, 14), (54.5, 24), (53.5, 34)], shade(blade, 0.68))
    poly([(42.5, 8), (46.5, 16), (48.5, 24), (48.5, 32), (47.5, 36),
          (52, 35), (52.5, 25), (50.5, 15), (46.5, 7.5)],
         mix(blade, (255, 255, 255), 0.28))
    # 背のハイライトと刃の光
    line(outer[1:], mix(blade, (255, 255, 255), 0.45), 0.9)
    line([(41, 3.2)] + inner, mix(blade, (255, 255, 255), 0.72), 1.0)
    # 内側の鋸歯（参考の細かい歯）
    for k in range(7):
        t = k / 7
        x = 43.5 + 5.2 * t
        y = 11 + 20 * t
        poly([(x, y), (x + 2.6, y + 1.2), (x + 0.4, y + 2.8)],
             shade(blade, 0.55))

    # --- 長い柄: 尻(4,59) -> 頭(56,34) ---
    A, B = np.array([4.0, 59.0]), np.array([56.0, 34.0])
    axis = (B - A) / np.linalg.norm(B - A)
    perp = np.array([-axis[1], axis[0]])

    def shaft_poly(t0, t1, half):
        p0, p1 = A + (B - A) * t0, A + (B - A) * t1
        return [tuple(p0 + perp * half), tuple(p1 + perp * half),
                tuple(p1 - perp * half), tuple(p0 - perp * half)]

    # 柄本体（縦の陰影3帯）
    poly(shaft_poly(0.0, 1.0, 1.7), shade(iron, 0.92))
    poly(shaft_poly(0.0, 1.0, 1.7)[:2] +
         [tuple(A + (B - A) * 1.0 - perp * 0.2),
          tuple(A - perp * 0.2)], mix(iron, (255, 255, 255), 0.30))
    poly([tuple(A + perp * 0.7), tuple(B + perp * 0.7),
          tuple(B + perp * 1.7), tuple(A + perp * 1.7)], shade(iron, 0.55))
    # 滑り止めリング溝（参考: 両端と中間のグループ）
    for t0 in (0.03, 0.30, 0.55, 0.82):
        for k in range(4):
            t = t0 + k * 0.022
            poly(shaft_poly(t, t + 0.012, 1.95), shade(iron, 1.35))
            poly(shaft_poly(t + 0.012, t + 0.02, 1.95), shade(iron, 0.45))
    # 尻のキャップと頭のソケット
    poly(shaft_poly(-0.015, 0.03, 2.1), shade(iron, 1.25))
    poly(shaft_poly(0.94, 1.005, 2.5), shade(iron, 1.18))
    poly(shaft_poly(0.94, 0.965, 2.5), shade(iron, 0.6))
    # 刃の付け根の金具（柄から刃へ）
    poly([(50, 31), (58, 31.5), (58.5, 36), (50.5, 37)], shade(iron, 1.3))
    poly([(50, 31), (58, 31.5), (58.2, 33.4), (50.2, 33)], shade(iron, 0.65))
    return finish(im)


def main():
    tex = draw_scythe()
    assert tex.size == (64, 64)
    assert set(np.unique(np.array(tex)[:, :, 3])) <= {0, 255}
    tex.save(TEX / "iron_scythe.png", optimize=True)
    print("iron_scythe redrawn 64x64 (long iron shaft + hanging blade)")


if __name__ == "__main__":
    main()
