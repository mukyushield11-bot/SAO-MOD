#!/usr/bin/env python3
"""fix373: 雷槌ミョルニル 64x64 テクスチャ。

参考画像（金の大槌頭・縦溝・雷の紋章・長い柄・青いグリップ・
金の石突き、雰囲気のみ参考で自作）:
- 左上に大きな金の槌頭（横溝3本＋雷の紋章、面取りした打撃面）
- 右下へ長い柄（金茶のシャフト、青いグリップ巻き）
- 柄尻は金の石突き（小さな棘）
- 槌頭の周りに小さな雷のきらめき
64x64、硬いアルファ。冪等。
"""
import math
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/saomod/textures/item/mjolnir.png"

S = 8
N = 64 * S


def P(x, y):
    return (x * S, y * S)


def poly(d, pts, fill, outline=None, width=1.0):
    d.polygon([P(x, y) for x, y in pts], fill=fill)
    if outline:
        d.line([P(x, y) for x, y in pts] + [P(*pts[0])],
               fill=outline, width=max(1, int(width * S)), joint="curve")


def line(d, pts, fill, width=1.0):
    d.line([P(x, y) for x, y in pts], fill=fill,
           width=max(1, int(width * S)), joint="curve")


def main():
    im = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)

    # 柄の軸: 槌頭中心 (22,20) から柄尻 (54,54) へ
    ax, ay = 22.0, 20.0
    bx, by = 54.0, 54.0
    dx, dy = bx - ax, by - ay
    length = math.hypot(dx, dy)
    ux, uy = dx / length, dy / length      # 軸方向
    vx, vy = -uy, ux                        # 垂直方向

    def along(t, off=0.0):
        return (ax + ux * t + vx * off, ay + uy * t + vy * off)

    # ---- 柄（シャフト） ----
    # 金茶のシャフト t=6..34、青グリップ t=34..45
    for t0, t1, w, col in [(6, 34, 2.6, (146, 104, 52, 255)),
                           (34, 45, 3.0, (38, 84, 150, 255))]:
        poly(d, [along(t0, -w), along(t1, -w), along(t1, w), along(t0, w)],
             col)
    # シャフトの光沢帯
    line(d, [along(7, -1.2), along(33, -1.2)], (214, 172, 96, 255), 1.1)
    line(d, [along(7, 1.6), along(33, 1.6)], (96, 64, 28, 255), 1.0)
    # グリップの巻き目
    for t in range(36, 45, 2):
        line(d, [along(t, -3.0), along(t + 1.2, 3.0)],
             (20, 48, 96, 255), 0.9)
    line(d, [along(34.5, -1.4), along(44.5, -1.4)],
         (96, 160, 220, 255), 1.0)
    # 金の鍔リング（グリップ両端）
    for t in (33.2, 45.2):
        poly(d, [along(t, -3.6), along(t + 1.8, -3.6),
                 along(t + 1.8, 3.6), along(t, 3.6)], (232, 184, 64, 255),
             outline=(120, 82, 16, 255), width=0.7)
    # 石突き（金の棘）
    poly(d, [along(47, -2.6), along(47, 2.6), along(52, 0)],
         (240, 196, 72, 255), outline=(120, 82, 16, 255), width=0.8)
    poly(d, [along(47, -2.6), along(50.5, -3.4), along(49, 0)],
         (196, 142, 40, 255))

    # ---- 槌頭（金の大槌、軸に垂直な長方形を斜めに） ----
    # 中心 (22,20)、長さ方向=垂直 v で ±13、厚み方向 u で ±8
    def head(s, t):
        return (ax + vx * s + ux * t, ay + vy * s + uy * t)

    # 本体
    poly(d, [head(-13, -8), head(13, -8), head(13, 8), head(-13, 8)],
         (226, 172, 56, 255), outline=(110, 74, 14, 255), width=1.0)
    # 上面（明るい面、t=-8..-4.5）
    poly(d, [head(-13, -8), head(13, -8), head(13, -4.5), head(-13, -4.5)],
         (250, 216, 110, 255))
    # 下面の影（t=5..8）
    poly(d, [head(-13, 5), head(13, 5), head(13, 8), head(-13, 8)],
         (168, 116, 30, 255))
    # 打撃面（両端の面取り、s=±13 側）
    poly(d, [head(-13, -8), head(-10.5, -8), head(-10.5, 8), head(-13, 8)],
         (244, 200, 84, 255))
    poly(d, [head(10.5, -8), head(13, -8), head(13, 8), head(10.5, 8)],
         (188, 134, 38, 255))
    # 横溝3本（参考画像の縦溝を槌頭の長さ方向に）
    for s in (-6.5, 0.0, 6.5):
        if s == 0.0:
            continue  # 中央は雷紋章
        line(d, [head(s, -7.6), head(s, 7.6)], (140, 94, 22, 255), 1.3)
        line(d, [head(s + 1.1, -7.6), head(s + 1.1, 7.6)],
             (252, 226, 140, 255), 0.8)
    # 中央バンド
    poly(d, [head(-3.4, -8), head(3.4, -8), head(3.4, 8), head(-3.4, 8)],
         (206, 150, 42, 255))
    line(d, [head(-3.4, -8), head(-3.4, 8)], (110, 74, 14, 255), 0.9)
    line(d, [head(3.4, -8), head(3.4, 8)], (110, 74, 14, 255), 0.9)
    # 雷の紋章（中央、白く光る稲妻）
    bolt = [head(1.6, -5.5), head(-1.8, 0.6), head(0.2, 0.6),
            head(-1.6, 5.5), head(1.9, -0.8), head(-0.1, -0.8)]
    poly(d, bolt, (255, 246, 190, 255), outline=(150, 100, 16, 255),
         width=0.7)
    # 槌頭の光沢
    line(d, [head(-12, -6.2), head(12, -6.2)], (255, 240, 180, 255), 1.2)

    # ---- 雷のきらめき ----
    for cx, cy, r in [(8, 6, 3.2), (38, 8, 2.6), (12, 38, 2.4),
                      (44, 30, 2.0)]:
        pts = []
        for i in range(8):
            ang = math.pi * i / 4
            rad = r if i % 2 == 0 else r * 0.32
            pts.append((cx + rad * math.cos(ang), cy + rad * math.sin(ang)))
        poly(d, pts, (255, 232, 140, 255))

    im = im.resize((64, 64), Image.LANCZOS)
    # 硬いアルファに
    px = im.load()
    for y in range(64):
        for x in range(64):
            r, g, b, a = px[x, y]
            px[x, y] = (r, g, b, 255 if a >= 110 else 0)
    OUT.parent.mkdir(parents=True, exist_ok=True)
    im.save(OUT)
    print("wrote", OUT)


if __name__ == "__main__":
    main()
