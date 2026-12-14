#!/usr/bin/env python3
"""fix370: ギルティソーン＋十文字槍テクスチャ。
ギルティソーンは参考画像（暗赤の長い穂先・両側の棘・銀の刃縁・
桃色の斜め縞・装飾的な根元）の感じ。十文字槍は中央の穂先＋
両側に張り出す横刃、金の金具、黒漆の柄でいい感じに。
held512／アイコン64・十文字64、硬いアルファ。冪等。"""
import math
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
SS = 4


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


class Canvas:
    """斜め軸座標 (u: 柄尻0→穂先1, v: 軸に垂直) で描く。"""

    def __init__(self, size):
        self.size = size
        self.S = size * SS
        self.im = Image.new("RGBA", (self.S, self.S), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.im, "RGBA")
        # 軸: 左下(柄尻) → 右上(穂先)
        self.ax, self.ay = 0.10 * self.S, 0.90 * self.S
        self.bx, self.by = 0.97 * self.S, 0.03 * self.S
        dx, dy = self.bx - self.ax, self.by - self.ay
        self.L = math.hypot(dx, dy)
        self.ux, self.uy = dx / self.L, dy / self.L
        self.vx, self.vy = -self.uy, self.ux  # 左上向きが正

    def P(self, u, v):
        return (self.ax + self.ux * u * self.L + self.vx * v * self.L,
                self.ay + self.uy * u * self.L + self.vy * v * self.L)

    def poly(self, pts, fill, outline=None, width=1):
        self.d.polygon([self.P(u, v) for u, v in pts], fill=fill,
                       outline=outline, width=max(1, int(width * SS)))

    def line(self, pts, fill, width=0.004):
        self.d.line([self.P(u, v) for u, v in pts], fill=fill,
                    width=max(1, int(width * self.L)), joint="curve")

    def shaft(self, u0, u1, half, base, lite, dark):
        # 円筒らしく縦に3帯
        self.poly([(u0, -half), (u1, -half), (u1, half), (u0, half)], dark)
        self.poly([(u0, -half * 0.25), (u1, -half * 0.25),
                   (u1, half), (u0, half)], base)
        self.poly([(u0, half * 0.35), (u1, half * 0.35),
                   (u1, half * 0.8), (u0, half * 0.8)], lite)

    def finish(self):
        im = self.im.resize((self.size, self.size), Image.LANCZOS)
        # 硬いアルファ
        a = im.getchannel("A").point(lambda x: 255 if x >= 110 else 0)
        im.putalpha(a)
        return im


def guilty_thorn(size):
    c = Canvas(size)
    maroon_d = (74, 26, 34, 255)
    maroon = (122, 44, 54, 255)
    maroon_l = (158, 66, 76, 255)
    pink = (196, 128, 138, 255)
    silver = (226, 230, 238, 255)
    silver_d = (140, 148, 162, 255)

    # 柄（細い茶色の巻き柄）＋尻金具。fix374で全体を細身に
    c.shaft(0.0, 0.26, 0.009, (96, 58, 34, 255), (140, 92, 54, 255),
            (58, 34, 20, 255))
    for i in range(6):
        u = 0.03 + i * 0.036
        c.line([(u, -0.009), (u + 0.013, 0.009)], (52, 30, 18, 255), 0.003)
    c.poly([(0.0, -0.012), (0.018, -0.012), (0.018, 0.012), (0.0, 0.012)],
           silver_d)
    c.poly([(0.003, -0.012), (0.010, -0.012), (0.010, 0.012),
            (0.003, 0.012)], silver)

    # 穂先の輪郭（棘付き）。根元から先端へ、片側ずつ
    # (u, 半幅) の背骨プロファイル。棘は別三角形で足す
    # fix374: 参考画像の細身な感じに幅・棘とも約半分
    prof = [(0.26, 0.012), (0.32, 0.024), (0.42, 0.021), (0.54, 0.018),
            (0.66, 0.015), (0.78, 0.012), (0.88, 0.008), (0.95, 0.004),
            (0.995, 0.0)]
    barbs = [  # (根元u, 棘先u, 張り出し)
        (0.37, 0.325, 0.044), (0.49, 0.445, 0.039), (0.60, 0.56, 0.033),
        (0.71, 0.675, 0.027), (0.80, 0.77, 0.021), (0.875, 0.85, 0.015),
    ]

    def blade_pts(scale=1.0, du=0.0):
        pts = []
        for u, w in prof:
            pts.append((u + du, w * scale))
        for u, w in reversed(prof[:-1]):
            pts.append((u + du, -w * scale))
        return pts

    def barb_pts(scale=1.0):
        out = []
        for sgn in (1, -1):
            for u0, u1, reach in barbs:
                base_w = 0.018 * scale
                out.append([(u0, sgn * base_w * 0.4),
                            (u1, sgn * reach * scale),
                            (u0 + 0.035, sgn * base_w)])
        return out

    # 銀の刃縁（少し大きく下に敷く）
    for pts in barb_pts(1.20):
        c.poly(pts, silver)
    c.poly(blade_pts(1.24), silver)
    # 本体（暗赤）。上半分明るく、下半分暗く
    for pts in barb_pts(1.0):
        c.poly(pts, maroon)
    c.poly(blade_pts(1.0), maroon)
    top = [(u, w) for u, w in prof] + [(u, 0.0) for u, w in reversed(prof)]
    c.poly(top, maroon_l)
    bot = [(u, 0.0) for u, w in prof] + [(u, -w) for u, w in reversed(prof)]
    c.poly(bot, maroon_d)
    # 桃色の斜め縞（穂先の内側だけ、軸方向に数本）
    for u0 in (0.40, 0.53, 0.66, 0.78):
        w = 0.021 - (u0 - 0.34) * 0.020
        c.poly([(u0, w * 0.92), (u0 + 0.014, w * 0.92),
                (u0 - 0.020, -w * 0.92), (u0 - 0.034, -w * 0.92)],
               (196, 128, 138, 190))
    # 中央の稜線
    c.line([(0.30, 0.0), (0.97, 0.0)], (60, 20, 28, 255), 0.0025)
    c.line([(0.30, 0.003), (0.95, 0.0015)], (210, 150, 155, 255), 0.0015)

    # 根元の装飾（小さい鍔状の暗赤＋銀縁。fix374で控えめに）
    guard = [(0.248, 0.010), (0.270, 0.026), (0.292, 0.031),
             (0.308, 0.020), (0.316, 0.0), (0.308, -0.020),
             (0.292, -0.031), (0.270, -0.026), (0.248, -0.010)]
    c.poly([(u, v * 1.16) for u, v in guard], silver)
    c.poly(guard, maroon)
    c.poly([(u, v) for u, v in guard if v >= 0] + [(0.316, 0.0)], maroon_l)
    # 根元の銀リング
    c.poly([(0.238, -0.013), (0.254, -0.013), (0.254, 0.013),
            (0.238, 0.013)], silver_d)
    c.poly([(0.243, -0.013), (0.249, -0.013), (0.249, 0.013),
            (0.243, 0.013)], silver)
    return c.finish()


def jumonji(size):
    c = Canvas(size)
    steel_d = (96, 108, 124, 255)
    steel = (168, 182, 200, 255)
    steel_l = (232, 240, 250, 255)
    gold = (196, 152, 62, 255)
    gold_l = (244, 206, 110, 255)
    gold_d = (128, 94, 36, 255)

    # 柄（黒漆）＋金の環＋尻金具
    c.shaft(0.0, 0.64, 0.011, (44, 38, 40, 255), (86, 76, 78, 255),
            (22, 18, 20, 255))
    for u in (0.06, 0.30, 0.52):
        c.poly([(u, -0.014), (u + 0.014, -0.014), (u + 0.014, 0.014),
                (u, 0.014)], gold_d)
        c.poly([(u + 0.003, -0.014), (u + 0.008, -0.014),
                (u + 0.008, 0.014), (u + 0.003, 0.014)], gold_l)
    # 柄巻き（菱形っぽい斜め線）
    for i in range(9):
        u = 0.10 + i * 0.045
        c.line([(u, -0.011), (u + 0.020, 0.011)], (120, 96, 60, 255), 0.003)
        c.line([(u, 0.011), (u + 0.020, -0.011)], (120, 96, 60, 255), 0.003)
    c.poly([(0.0, -0.015), (0.020, -0.015), (0.020, 0.015), (0.0, 0.015)],
           gold_d)
    c.poly([(0.004, -0.015), (0.011, -0.015), (0.011, 0.015),
            (0.004, 0.015)], gold_l)

    # 口金（金の筒）
    c.shaft(0.62, 0.70, 0.017, gold, gold_l, gold_d)
    c.poly([(0.685, -0.020), (0.70, -0.020), (0.70, 0.020),
            (0.685, 0.020)], gold_d)

    # 横刃（十文字の両側）。少し先端側へ反る三日月
    for sgn in (1, -1):
        pts = [(0.665, sgn * 0.012), (0.700, sgn * 0.075),
               (0.740, sgn * 0.165), (0.810, sgn * 0.225),   # 先端
               (0.740, sgn * 0.175), (0.700, sgn * 0.090),
               (0.685, sgn * 0.030), (0.690, sgn * 0.012)]
        c.poly([(u, v * 1.10) for u, v in pts], steel_d)
        c.poly(pts, steel)
        inner = [(0.685, sgn * 0.030), (0.720, sgn * 0.095),
                 (0.765, sgn * 0.180), (0.810, sgn * 0.225),
                 (0.740, sgn * 0.175), (0.700, sgn * 0.090)]
        c.poly(inner, steel_l if sgn > 0 else steel)
        # 横刃の根元の金具
        c.poly([(0.660, sgn * 0.010), (0.700, sgn * 0.045),
                (0.715, sgn * 0.030), (0.690, sgn * 0.008)], gold)

    # 中央の穂先（笹穂形）
    prof = [(0.685, 0.016), (0.740, 0.027), (0.810, 0.025),
            (0.880, 0.017), (0.945, 0.009), (0.995, 0.0)]
    pts = [(u, w) for u, w in prof] + [(u, -w) for u, w in reversed(prof[:-1])]
    c.poly([(u, v * 1.22) for u, v in pts], steel_d)
    c.poly(pts, steel)
    top = [(u, w) for u, w in prof] + [(u, 0.0) for u, w in reversed(prof)]
    c.poly(top, steel_l)
    # 刃文っぽい白い帯（刃縁側）
    for sgn in (1, -1):
        edge = [(u, sgn * w * 0.98) for u, w in prof[1:]]
        edge += [(u, sgn * w * 0.62) for u, w in reversed(prof[1:])]
        c.poly(edge, (246, 250, 255, 220))
    # 鎬（中央の稜線）
    c.line([(0.70, 0.0), (0.985, 0.0)], steel_d, 0.0035)
    c.line([(0.70, 0.0035), (0.97, 0.0015)], steel_l, 0.002)
    # 穂先根元の金の小環
    c.poly([(0.688, -0.024), (0.702, -0.024), (0.702, 0.024),
            (0.688, 0.024)], gold)
    c.poly([(0.692, -0.024), (0.697, -0.024), (0.697, 0.024),
            (0.692, 0.024)], gold_l)
    return c.finish()


def main():
    guilty_thorn(512).save(TEX / "guilty_thorn_held.png")
    guilty_thorn(64).save(TEX / "guilty_thorn.png")
    jumonji(64).save(TEX / "jumonji_yari.png")
    print("wrote guilty_thorn_held/guilty_thorn/jumonji_yari")


if __name__ == "__main__":
    main()
