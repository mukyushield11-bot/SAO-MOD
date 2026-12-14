#!/usr/bin/env python3
"""fix371: SAコアをかっこよく描き直す。

旧は青い同心円＋金の突起だけの6色シンプル絵。
新は黒金属の破断リングに守られたシアン結晶コア：
- 縦長の六角結晶（多面ファセット、中心は白く発光する菱形核）
- 周囲を回る黒鉄リング（4つの弧、金のリベットとシアンの回路ドット）
- 対角に浮遊する小シャード4つ＋きらめき
64x64、硬いアルファ。冪等。
"""
import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/saomod/textures/item/sa_core.png"

S = 8                      # supersample
N = 64 * S
CX = CY = 32 * S


def P(x, y):
    return (x * S, y * S)


def poly(d, pts, fill, outline=None, width=1):
    d.polygon([P(x, y) for x, y in pts], fill=fill)
    if outline:
        d.line([P(x, y) for x, y in pts] + [P(*pts[0])],
               fill=outline, width=max(1, int(width * S)), joint="curve")


def line(d, pts, fill, width=1):
    d.line([P(x, y) for x, y in pts], fill=fill,
           width=max(1, int(width * S)), joint="curve")


def dot(d, x, y, r, fill):
    d.ellipse([P(x - r, y - r), P(x + r, y + r)], fill=fill)


def arc_band(d, r_out, r_in, a0, a1, fill):
    """中心(CX,CY)の円弧バンド（角度は度、0=右、時計回り）。"""
    steps = max(8, int(abs(a1 - a0) / 3))
    outer = []
    inner = []
    for i in range(steps + 1):
        a = math.radians(a0 + (a1 - a0) * i / steps)
        outer.append((32 + r_out * math.cos(a), 32 + r_out * math.sin(a)))
        inner.append((32 + r_in * math.cos(a), 32 + r_in * math.sin(a)))
    poly(d, outer + inner[::-1], fill)


def main():
    im = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)

    # ---- 発光ハロー（結晶の後ろ、柔らかいシアン） ----
    glow = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([P(13, 8), P(51, 56)], fill=(40, 190, 255, 90))
    glow = glow.filter(ImageFilter.GaussianBlur(3.2 * S))
    im.alpha_composite(glow)
    d = ImageDraw.Draw(im)

    # ---- 黒鉄リング（4つの弧、隙間あり） ----
    # 影 → 本体 → 上面ハイライト の3層で立体感
    arcs = [(-168, -102), (-78, -12), (12, 78), (102, 168)]
    for a0, a1 in arcs:
        arc_band(d, 27.5, 22.0, a0, a1, (12, 16, 26, 255))       # 輪郭/影
    for a0, a1 in arcs:
        arc_band(d, 26.6, 22.9, a0 + 1.5, a1 - 1.5, (62, 78, 104, 255))
    for a0, a1 in arcs:
        # 外周寄りの明るい面
        arc_band(d, 26.6, 25.2, a0 + 2, a1 - 2, (138, 160, 192, 255))
        # 内周寄りの暗い面
        arc_band(d, 23.9, 22.9, a0 + 2, a1 - 2, (34, 44, 62, 255))
    # リングの刻み（セグメント線）
    for a0, a1 in arcs:
        a = a0 + 16
        while a < a1 - 8:
            r = math.radians(a)
            line(d, [(32 + 23.1 * math.cos(r), 32 + 23.1 * math.sin(r)),
                     (32 + 26.4 * math.cos(r), 32 + 26.4 * math.sin(r))],
                 (14, 19, 30, 255), 0.55)
            a += 16
    # 金リベット＋シアン回路ドット（弧の中央）
    for a0, a1 in arcs:
        mid = math.radians((a0 + a1) / 2)
        x, y = 32 + 24.75 * math.cos(mid), 32 + 24.75 * math.sin(mid)
        dot(d, x, y, 1.8, (120, 82, 20, 255))
        dot(d, x, y, 1.35, (245, 196, 84, 255))
        dot(d, x - 0.35, y - 0.35, 0.45, (255, 240, 190, 255))
        for da in (-24, 24):
            r = math.radians((a0 + a1) / 2 + da)
            dot(d, 32 + 24.75 * math.cos(r), 32 + 24.75 * math.sin(r),
                0.62, (90, 225, 255, 255))

    # ---- 浮遊シャード（対角4つ、リングの隙間方向） ----
    shards = [(8.5, 8.5, -1, -1), (55.5, 8.5, 1, -1),
              (8.5, 55.5, -1, 1), (55.5, 55.5, 1, 1)]
    for x, y, sx, sy in shards:
        # 中心を向く細い菱形結晶
        tip = (x - sx * 3.4, y - sy * 3.4)      # 中心側の尖端
        tail = (x + sx * 2.6, y + sy * 2.6)     # 外側
        side1 = (x - sy * 1.7, y + sx * 1.7)
        side2 = (x + sy * 1.7, y - sx * 1.7)
        poly(d, [tip, side1, tail, side2], (16, 90, 150, 255),
             outline=(8, 30, 52, 255), width=0.7)
        poly(d, [tip, side1, (x, y)], (120, 225, 255, 255))
        poly(d, [tip, (x, y), side2], (46, 160, 235, 255))
        dot(d, x, y, 0.55, (235, 252, 255, 255))

    # ---- 中央結晶（縦長六角） ----
    # 輪郭（少し大きい暗色）
    outline_pts = [(32, 5.5), (42.5, 15), (44, 34), (38, 51),
                   (32, 58.5), (26, 51), (20, 34), (21.5, 15)]
    poly(d, outline_pts, (7, 26, 48, 255))
    # ファセット：左明 / 中央 / 右暗、下部は深い青
    # 上部
    poly(d, [(32, 7), (41, 15.5), (32, 24), (23, 15.5)],
         (140, 228, 255, 255))
    poly(d, [(32, 7), (32, 24), (23, 15.5)], (196, 246, 255, 255))
    poly(d, [(32, 7), (41, 15.5), (32, 24)], (84, 190, 245, 255))
    # 中段
    poly(d, [(23, 15.5), (32, 24), (32, 42), (21.5, 34)],
         (56, 170, 240, 255))
    poly(d, [(41, 15.5), (42.5, 34), (32, 42), (32, 24)],
         (24, 110, 205, 255))
    # 下部
    poly(d, [(21.5, 34), (32, 42), (32, 56.5), (26.5, 50)],
         (30, 130, 220, 255))
    poly(d, [(42.5, 34), (37.5, 50), (32, 56.5), (32, 42)],
         (14, 76, 165, 255))
    # ファセット境界線
    for pts in [[(32, 7), (32, 56.5)],
                [(23, 15.5), (32, 24), (41, 15.5)],
                [(21.5, 34), (32, 42), (42.5, 34)]]:
        line(d, pts, (10, 60, 115, 160), 0.5)
    # 左面の斜めハイライト帯
    poly(d, [(25.5, 18), (29, 21), (25, 40), (22.8, 35)],
         (225, 250, 255, 170))

    # ---- 核（白く光る菱形） ----
    core_glow = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    cg = ImageDraw.Draw(core_glow)
    cg.ellipse([P(24, 24), P(40, 44)], fill=(150, 235, 255, 150))
    core_glow = core_glow.filter(ImageFilter.GaussianBlur(2.0 * S))
    im.alpha_composite(core_glow)
    d = ImageDraw.Draw(im)
    poly(d, [(32, 25), (37.5, 34), (32, 43), (26.5, 34)],
         (120, 225, 255, 255), outline=(20, 110, 180, 255), width=0.6)
    poly(d, [(32, 27.5), (35.5, 34), (32, 40.5), (28.5, 34)],
         (240, 253, 255, 255))
    dot(d, 32, 34, 1.1, (255, 255, 255, 255))

    # ---- 金の爪（結晶を上下から挟む） ----
    for sgn in (-1, 1):
        yb = 32 + sgn * 25.5          # リング内側
        yt = 32 + sgn * 19.5          # 結晶へ伸びる先端
        poly(d, [(28.6, yb), (35.4, yb), (33.4, yt), (32, yt - sgn * 2.2),
                 (30.6, yt)],
             (160, 112, 32, 255), outline=(80, 54, 12, 255), width=0.6)
        poly(d, [(30.2, yb - sgn * 0.6), (32, yb - sgn * 0.6),
                 (32, yt - sgn * 1.6), (31.2, yt)],
             (250, 210, 110, 255))

    # ---- きらめき ----
    for x, y, r in [(14, 22, 2.2), (50, 20, 1.7), (48, 46, 2.0),
                    (15, 44, 1.5)]:
        poly(d, [(x, y - r), (x + r * 0.32, y - r * 0.32),
                 (x + r, y), (x + r * 0.32, y + r * 0.32),
                 (x, y + r), (x - r * 0.32, y + r * 0.32),
                 (x - r, y), (x - r * 0.32, y - r * 0.32)],
             (235, 252, 255, 235))

    # ダウンスケール＋硬いアルファ
    small = im.resize((64, 64), Image.LANCZOS)
    px = small.load()
    for yy in range(64):
        for xx in range(64):
            r, g, b, a = px[xx, yy]
            px[xx, yy] = (r, g, b, 255 if a >= 110 else 0)
    small.save(OUT, optimize=True)
    print("wrote", OUT.name)


if __name__ == "__main__":
    main()
