#!/usr/bin/env python3
"""fix367: 転移結晶（青）／回復結晶（桃）／解毒結晶（緑）の
64x64テクスチャ。参考画像（角柱の結晶＋下部の銀の装飾）の
雰囲気のみ参考に自作。100層への転移結晶も同系統の青に揃える。
硬いアルファ。冪等。"""
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
SS = 8
S = 64 * SS

# (暗, 中, 明, 淡, 縁)
PALETTES = {
    "transfer_crystal": ((10, 58, 150), (20, 116, 224),
                         (72, 186, 255), (196, 238, 255),
                         (8, 34, 96)),
    "healing_crystal": ((150, 24, 62), (224, 62, 108),
                        (255, 128, 164), (255, 214, 228),
                        (96, 12, 44)),
    "antidote_crystal": ((10, 104, 62), (28, 176, 104),
                         (96, 232, 164), (204, 255, 228),
                         (8, 64, 42)),
}
SILVER_D = (92, 102, 116)
SILVER_M = (176, 188, 202)
SILVER_L = (238, 244, 250)


def P(x, y):
    return (x * SS, y * SS)


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def crystal(pal):
    dark, mid, lite, pale, edge = pal
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im, "RGBA")

    # 角柱: 上面 / 左面 / 正面（参考の縦長プリズム）
    top = [P(19, 12), P(39, 6), P(51, 15), P(31, 21)]
    left = [P(19, 12), P(31, 21), P(31, 54), P(19, 48)]
    front = [P(31, 21), P(51, 15), P(51, 50), P(31, 54)]

    # 面ごとの縦グラデーション（帯状に重ねる）
    def face(poly, c_top, c_bot):
        ys = [p[1] for p in poly]
        y0, y1 = min(ys), max(ys)
        mask = Image.new("L", (S, S), 0)
        ImageDraw.Draw(mask).polygon(poly, fill=255)
        grad = np.zeros((S, S, 4), dtype=np.uint8)
        t = np.clip((np.arange(S)[:, None] - y0) / max(1, y1 - y0), 0, 1)
        for c in range(3):
            grad[:, :, c] = (c_top[c] + (c_bot[c] - c_top[c]) * t)
        grad[:, :, 3] = 255
        im.paste(Image.fromarray(grad, "RGBA"), (0, 0), mask)

    face(front, lite, mid)
    face(left, mid, dark)
    face(top, pale, lite)

    # ファセット（面内の三角の明暗、参考のカット面）
    facets = [
        ([P(31, 21), P(51, 15), P(41, 31)], pale, 120),
        ([P(41, 31), P(51, 15), P(51, 35)], lite, 90),
        ([P(31, 35), P(41, 31), P(38, 49), P(31, 54)], dark, 70),
        ([P(38, 49), P(41, 31), P(51, 35), P(51, 50)], mid, 80),
        ([P(19, 12), P(31, 21), P(25, 35), P(19, 31)], lite, 80),
        ([P(25, 35), P(31, 21), P(31, 41)], dark, 60),
        ([P(19, 12), P(39, 6), P(35, 14), P(31, 21)], pale, 110),
    ]
    overlay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    od = ImageDraw.Draw(overlay)
    for poly, col, alpha in facets:
        od.polygon(poly, fill=col + (alpha,))

    # 斜めの映り込み帯＋縦の光沢
    od.polygon([P(35, 20), P(42, 18), P(36, 53), P(31, 54)],
              fill=(255, 255, 255, 90))
    od.polygon([P(47, 16), P(50, 15.4), P(50, 49), P(47.5, 50)],
              fill=(255, 255, 255, 70))
    od.line([P(20.5, 14), P(20.5, 46)], fill=pale + (160,), width=SS)
    im.alpha_composite(overlay)
    d = ImageDraw.Draw(im)

    # 輪郭と稜線
    for poly in (top, left, front):
        d.line(poly + [poly[0]], fill=edge + (255,), width=SS)
    d.line([P(31, 21), P(31, 54)], fill=edge + (255,), width=SS // 2)

    # --- 銀の装飾（参考の下部フィリグリーを簡略化） ---
    # 左下の渦巻き飾り
    for r, col, w in [(7.5, SILVER_D, 1.5), (7.5, SILVER_L, 0.9),
                      (4.8, SILVER_M, 1.1), (2.4, SILVER_L, 0.9)]:
        cx, cy = 25.5, 45.5
        d.arc([P(cx - r, cy - r * 1.25), P(cx + r, cy + r * 1.25)],
              start=95, end=430, fill=col + (255,),
              width=max(2, int(w * SS)))
    # 上へ伸びる蔓
    for off, col, w in [(0, SILVER_D, 1.3), (0, SILVER_L, 0.7)]:
        pts = []
        for i in range(41):
            t = i / 40
            x = 25.5 + 3.2 * math.sin(t * math.tau * 1.15) + off
            y = 45.5 - 16.5 * t
            pts.append(P(x, y))
        d.line(pts, fill=col + (255,), width=max(2, int(w * SS)))
    d.ellipse([P(24.2, 25.6), P(27.4, 29.6)],
              outline=SILVER_L + (255,), width=SS // 2)
    # 右下のアーチ飾り
    for r, col, w in [(6.8, SILVER_D, 1.4), (6.8, SILVER_L, 0.8),
                      (4.4, SILVER_M, 0.9)]:
        d.arc([P(43 - r, 53 - r), P(43 + r, 53 + r)],
              start=180, end=360, fill=col + (255,),
              width=max(2, int(w * SS)))
    for deg in (200, 235, 270, 305, 340):
        a = math.radians(deg)
        d.line([P(43 + 4.4 * math.cos(a), 53 + 4.4 * math.sin(a)),
                P(43 + 6.8 * math.cos(a), 53 + 6.8 * math.sin(a))],
               fill=SILVER_M + (255,), width=SS // 2)
    # 台座の帯
    d.polygon([P(18, 53.5), P(31, 57), P(52, 53), P(52, 56),
               P(31, 60), P(18, 56.5)], fill=SILVER_M + (255,),
              outline=SILVER_D + (255,))
    d.line([P(19, 54.6), P(31, 57.8), P(51, 54.2)],
           fill=SILVER_L + (255,), width=SS // 2)

    # きらめき
    for gx, gy, gr in [(43, 22, 2.4), (28, 33, 1.5)]:
        d.polygon([P(gx, gy - gr), P(gx + gr * 0.28, gy - gr * 0.28),
                   P(gx + gr, gy), P(gx + gr * 0.28, gy + gr * 0.28),
                   P(gx, gy + gr), P(gx - gr * 0.28, gy + gr * 0.28),
                   P(gx - gr, gy), P(gx - gr * 0.28, gy - gr * 0.28)],
                  fill=(255, 255, 255, 255))

    small = im.resize((64, 64), Image.LANCZOS)
    arr = np.array(small)
    arr[:, :, 3] = np.where(arr[:, :, 3] >= 110, 255, 0)
    arr[arr[:, :, 3] == 0] = 0
    return Image.fromarray(arr, "RGBA")


def main():
    for name, pal in PALETTES.items():
        out = crystal(pal)
        path = TEX / f"{name}.png"
        out.save(path, optimize=True)
        print("wrote", path.name, out.size,
              "colors", len(out.getcolors(100000)))
    # 100層への転移結晶も同系統の青（召喚用・性能は従来通り）
    out = crystal(PALETTES["transfer_crystal"])
    path = TEX / "transfer_crystal_100.png"
    out.save(path, optimize=True)
    print("wrote", path.name, out.size,
          "colors", len(out.getcolors(100000)))


if __name__ == "__main__":
    main()
