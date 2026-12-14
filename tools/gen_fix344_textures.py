#!/usr/bin/env python3
"""fix344: SAO武器一覧1枚目（片手剣9/細剣13/短剣8）のheldテクスチャと
アイアン・サイズ／ハーシュ・ハチェットを、周り（槍・ハンマー・投擲の
64pxアイコン調＝硬い暗色輪郭・多階調シェーディング・ハイライト）に
合わせて作り直す。

- 1枚目30種: held 16pxドット絵 -> 64x64。インベントリアイコンは不変
  （従来ルール: 高解像度は持った時だけ）。
- アイアン・サイズ: 2色の平板な絵 -> 64px調に描き直し（アイコン兼用）。
- ハーシュ・ハチェット: 小さく平板 -> 枠いっぱいの64px調（アイコン兼用）。
- heldモデル: 32グリッドのアルファから押し出し要素を再生成。
  握り位置は表示変換を補正して従来の手の位置を維持。
  メイトチョッパー成長モデル g1-g7 も要素同期（表示スケール維持）。
色は各武器の従来色（刃/鍔/柄）を踏襲。冪等。
"""
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"
SS = 4  # supersample
SQ = math.sqrt(0.5)

# id: (cat, blade, guard, grip)
W = {
    # 片手剣9
    "small_sword": ("sword_s", (168, 186, 200), (70, 78, 92), (52, 56, 66)),
    "short_sword": ("sword", (176, 196, 210), (60, 66, 80), (44, 48, 58)),
    "bronze_sword": ("sword", (216, 150, 74), (122, 78, 40), (92, 60, 36)),
    "steel_blade": ("sword", (188, 206, 220), (74, 96, 104), (52, 72, 76)),
    "anneal_blade": ("sword", (196, 210, 216), (110, 108, 88), (84, 80, 62)),
    "elven_stout_sword": ("sword", (110, 214, 140), (52, 110, 70), (40, 74, 50)),
    "sword_of_eventide": ("sword", (176, 150, 216), (96, 74, 110), (84, 62, 52)),
    "sword_of_volupta": ("sword", (104, 170, 230), (52, 92, 140), (44, 66, 96)),
    "queens_knightsword": ("sword", (240, 196, 84), (150, 110, 44), (96, 76, 40)),
    # 細剣13
    "plain_rapier": ("rapier", (120, 160, 210), (84, 110, 150), (62, 80, 104)),
    "iron_rapier": ("rapier", (150, 168, 186), (96, 112, 130), (70, 84, 100)),
    "steel_rapier": ("rapier", (128, 158, 196), (70, 100, 146), (54, 76, 110)),
    "guards_rapier": ("rapier_cup", (226, 188, 96), (176, 138, 60), (110, 84, 44)),
    "wind_fleuret": ("rapier", (84, 178, 196), (66, 140, 110), (50, 96, 84)),
    "taran_village_rapier": ("rapier", (206, 140, 78), (146, 96, 52), (104, 68, 40)),
    "chivalric_rapier": ("rapier_cup", (110, 164, 226), (206, 170, 84), (74, 96, 130)),
    "wintry_stroke": ("rapier_cup", (140, 220, 240), (110, 190, 220), (70, 120, 150)),
    "wooden_rapier": ("rapier", (196, 140, 84), (140, 96, 54), (104, 68, 38)),
    "stone_rapier": ("rapier", (168, 164, 156), (120, 112, 96), (92, 70, 48)),
    "vanilla_iron_rapier": ("rapier", (222, 226, 230), (232, 188, 64), (96, 64, 36)),
    "diamond_rapier": ("rapier", (110, 232, 224), (232, 188, 64), (96, 64, 36)),
    "netherite_rapier": ("rapier", (120, 96, 92), (232, 188, 64), (70, 48, 40)),
    # 短剣・ナイフ8
    "table_knife": ("dagger", (186, 202, 214), (96, 100, 110), (104, 80, 58)),
    "nam_dagger": ("dagger_leaf", (104, 204, 128), (54, 116, 72), (44, 84, 54)),
    "dirk_of_agony": ("dagger_leaf", (178, 152, 220), (100, 78, 128), (66, 54, 92)),
    "ebon_dagger": ("dagger", (96, 124, 160), (46, 60, 84), (38, 48, 66)),
    "mate_chopper": ("cleaver", (172, 188, 198), (70, 78, 88), (56, 60, 68)),
    "sword_breaker": ("dagger", (200, 216, 228), (84, 96, 112), (76, 66, 54)),
    "kitchen_knife": ("kitchen", (196, 216, 230), (90, 98, 110), (58, 58, 64)),
    "incisive_kitchen_knife": ("kitchen", (206, 226, 238), (96, 104, 116), (64, 60, 62)),
}

GEOM = {  # origin(pommel), guard_s, tip_s, blade halfwidth
    "sword": ((7, 57), 17, 72, 4.6),
    "sword_s": ((9, 55), 15, 60, 4.2),
    "rapier": ((5, 59), 16, 76, 1.8),
    "rapier_cup": ((5, 59), 16, 76, 1.8),
    "dagger": ((9, 55), 14, 58, 4.6),
    "dagger_leaf": ((9, 55), 14, 58, 5.2),
    "cleaver": ((9, 55), 14, 58, 7.0),
    "kitchen": ((9, 55), 14, 58, 5.4),
}


def shade(c, f):
    return tuple(max(0, min(255, round(x * f))) for x in c) + (255,)


def mix(c, d, f):
    return tuple(round(x + (y - x) * f) for x, y in zip(c, d)) + (255,)


class Canvas:
    def __init__(self, origin):
        self.im = Image.new("RGBA", (64 * SS, 64 * SS), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.im)
        self.o = origin

    def P(self, s, t):
        x = self.o[0] + (s + t) * SQ
        y = self.o[1] + (-s + t) * SQ
        return (x * SS, y * SS)

    def poly_st(self, pts, fill):
        self.d.polygon([self.P(s, t) for s, t in pts], fill=fill)

    def poly_xy(self, pts, fill):
        self.d.polygon([(x * SS, y * SS) for x, y in pts], fill=fill)

    def line_st(self, pts, fill, w=1.0):
        self.d.line([self.P(s, t) for s, t in pts], fill=fill,
                    width=max(1, round(w * SS)), joint="curve")

    def line_xy(self, pts, fill, w=1.0):
        self.d.line([(x * SS, y * SS) for x, y in pts], fill=fill,
                    width=max(1, round(w * SS)), joint="curve")

    def ellipse_st(self, cs, ct, rs, rt, fill):
        pts = [(cs + rs * math.cos(a), ct + rt * math.sin(a))
               for a in [i * math.pi / 24 for i in range(48)]]
        self.poly_st(pts, fill)


def blade_bands(cv, profile, base, fuller=True):
    """profile: [(s, halfwidth)]; longitudinal shading bands."""
    bands = [(-1.0, -0.62, 1.38), (-0.62, -0.28, 1.16), (-0.28, 0.05, 1.0),
             (0.05, 0.42, 0.84), (0.42, 0.75, 0.68), (0.75, 1.0, 0.52)]
    for t0, t1, f in bands:
        pts = [(s, t0 * w) for s, w in profile]
        pts += [(s, t1 * w) for s, w in reversed(profile)]
        cv.poly_st(pts, shade(base, f))
    # edge highlight (upper-left edge) + fuller
    cv.line_st([(s, -w + 0.55) for s, w in profile if w > 1.2],
               mix(base, (255, 255, 255), 0.75), 0.9)
    if fuller:
        mid = [(s, 0) for s, w in profile if w > 2.0]
        if len(mid) > 1:
            cv.line_st(mid, shade(base, 0.62), 1.1)
            cv.line_st([(s, 0.9) for s, _ in mid],
                       mix(base, (255, 255, 255), 0.35), 0.7)


def grip_and_guard(cv, cat, guard_s, guard_c, grip_c, blade_c):
    # grip with wrap bands
    gw = 1.9 if cat.startswith("rapier") else 2.4
    s = 1.0
    i = 0
    while s < guard_s - 1:
        s2 = min(s + 2.6, guard_s - 1)
        f = 1.0 if i % 2 == 0 else 0.72
        cv.poly_st([(s, -gw), (s2, -gw), (s2, gw), (s, gw)], shade(grip_c, f))
        cv.line_st([(s, -gw), (s + 1.6, gw)], shade(grip_c, 0.5), 0.8)
        s, i = s2, i + 1
    # highlight on grip upper edge
    cv.line_st([(1, -gw + 0.5), (guard_s - 1, -gw + 0.5)],
               mix(grip_c, (255, 255, 255), 0.4), 0.8)
    # pommel
    cv.ellipse_st(0, 0, 3.0, 3.0, shade(guard_c, 1.05))
    cv.ellipse_st(-0.7, -0.7, 1.4, 1.4, mix(guard_c, (255, 255, 255), 0.45))
    # guard
    if cat == "rapier_cup":
        # cup guard: half-disc bulging toward grip + rim + quillons
        pts = []
        for k in range(25):
            a = math.pi / 2 + k * math.pi / 24  # s<=guard side
            pts.append((guard_s + 5.4 * math.cos(a), 9.8 * math.sin(a)))
        cv.poly_st(pts, shade(guard_c, 0.92))
        rim = [(guard_s + 5.4 * math.cos(math.pi / 2 + k * math.pi / 24),
                9.8 * math.sin(math.pi / 2 + k * math.pi / 24))
               for k in range(25)]
        cv.line_st(rim, mix(guard_c, (255, 255, 255), 0.5), 1.1)
        cv.ellipse_st(guard_s, 0, 2.4, 3.2, shade(guard_c, 1.12))
    elif cat.startswith("rapier"):
        cv.ellipse_st(guard_s, 0, 2.0, 8.0, shade(guard_c, 1.0))
        cv.ellipse_st(guard_s, -7.6, 1.7, 1.7, shade(guard_c, 1.15))
        cv.ellipse_st(guard_s, 7.6, 1.7, 1.7, shade(guard_c, 0.8))
        cv.ellipse_st(guard_s, 0, 2.2, 3.0, shade(guard_c, 1.14))
    elif cat in ("kitchen", "cleaver"):
        cv.ellipse_st(guard_s, 0, 2.0, 3.4, shade(guard_c, 1.0))
    else:
        half = 8.0 if cat.startswith("sword") else 6.2
        cv.ellipse_st(guard_s, 0, 2.3, half, shade(guard_c, 1.0))
        cv.ellipse_st(guard_s, -half + 0.4, 1.9, 1.9, shade(guard_c, 1.16))
        cv.ellipse_st(guard_s, half - 0.4, 1.9, 1.9, shade(guard_c, 0.78))
        cv.ellipse_st(guard_s, 0, 2.6, 3.4, shade(guard_c, 1.14))
        cv.ellipse_st(guard_s, 0, 1.2, 1.6, mix(blade_c, (255, 255, 255), 0.3))


def finish(cv):
    im = cv.im.resize((64, 64), Image.BOX)
    a = np.array(im).astype(np.int16)
    mask = a[:, :, 3] >= 110
    # subtle deterministic dither for many-shade pixel feel
    yy, xx = np.mgrid[0:64, 0:64]
    noise = ((xx * 37 + yy * 17) % 7 - 3) * 2
    for c in range(3):
        a[:, :, c] = np.clip(a[:, :, c] + noise, 0, 255)
    # dark outline on silhouette edge (surrounding 64px style)
    er = mask.copy()
    er[1:, :] &= mask[:-1, :]; er[:-1, :] &= mask[1:, :]
    er[:, 1:] &= mask[:, :-1]; er[:, :-1] &= mask[:, 1:]
    edge = mask & ~er
    dark = np.array([22, 27, 38])
    a[edge, :3] = (a[edge, :3] * 0.32 + dark * 0.68).astype(np.int16)
    out = np.zeros((64, 64, 4), dtype=np.uint8)
    out[mask, :3] = a[mask, :3].astype(np.uint8)
    out[mask, 3] = 255
    return Image.fromarray(out, "RGBA")


def draw_weapon(name, cat, blade, guard, grip):
    origin, guard_s, tip_s, hw = GEOM[cat]
    cv = Canvas(origin)
    L = tip_s - guard_s
    if cat == "cleaver":
        prof = [(guard_s, 2.0), (guard_s + 4, 6.4), (guard_s + L * 0.55, 7.0),
                (tip_s - 5, 6.6), (tip_s, 3.4)]
        blade_bands(cv, prof, blade, fuller=False)
        # cleaver hole near tip
        cv.ellipse_st(tip_s - 9, -3.2, 1.3, 1.3, (0, 0, 0, 0))
    elif cat == "kitchen":
        prof = [(guard_s, 2.2), (guard_s + 5, 5.2), (guard_s + L * 0.6, 5.4),
                (tip_s - 7, 4.2), (tip_s, 0.4)]
        blade_bands(cv, prof, blade, fuller=False)
        cv.line_st([(guard_s + 3, 4.4), (tip_s - 8, 3.4)],
                   mix(blade, (255, 255, 255), 0.65), 0.9)
    elif cat == "dagger_leaf":
        prof = [(guard_s, 2.4), (guard_s + L * 0.3, hw),
                (guard_s + L * 0.62, hw * 0.82), (tip_s - 6, 2.2),
                (tip_s, 0.2)]
        blade_bands(cv, prof, blade)
    elif cat.startswith("rapier"):
        prof = [(guard_s, hw), (guard_s + L * 0.5, hw * 0.82),
                (tip_s - 8, hw * 0.55), (tip_s, 0.15)]
        blade_bands(cv, prof, blade, fuller=False)
        cv.line_st([(guard_s + 2, 0), (tip_s - 6, 0)],
                   mix(blade, (255, 255, 255), 0.45), 0.8)
    else:
        prof = [(guard_s, hw), (guard_s + L * 0.35, hw * 0.94),
                (guard_s + L * 0.72, hw * 0.74), (tip_s - 6, hw * 0.42),
                (tip_s, 0.2)]
        blade_bands(cv, prof, blade)
        if name == "sword_breaker":
            for k in range(5):  # serration notches on upper edge
                s = guard_s + 9 + k * 6
                cv.poly_st([(s, -hw), (s + 3.4, -hw), (s + 1.7, -hw + 2.6)],
                           (0, 0, 0, 0))
    grip_and_guard(cv, cat, guard_s, guard, grip, blade)
    tex = finish(cv)
    # grip centre (px) for display compensation
    gs = guard_s / 2
    grip_px = (origin[0] + gs * SQ, origin[1] - gs * SQ)
    return tex, grip_px


def draw_scythe():
    cv = Canvas((10, 58))
    wood, steel = (122, 82, 48), (178, 194, 206)
    # shaft: bands along axis to (36,16)-ish
    for i in range(9):
        s0, s1 = i * 6.4, (i + 1) * 6.4
        f = 1.0 if i % 2 == 0 else 0.8
        cv.poly_st([(s0, -2.1), (s1, -2.1), (s1, 2.1), (s0, 2.1)],
                   shade(wood, f))
    cv.line_st([(0, -1.4), (57, -1.4)], mix(wood, (255, 255, 255), 0.35), 0.9)
    cv.ellipse_st(0, 0, 2.8, 2.8, shade(wood, 0.7))
    # ferrule bands near head
    for s in (50, 54.5):
        cv.poly_st([(s, -2.7), (s + 2.6, -2.7), (s + 2.6, 2.7),
                    (s, 2.7)], shade((96, 104, 116), 1.0))
    # crescent blade (image coords): outer arc -> tip -> inner arc
    outer = [(34, 22), (38, 12), (46, 6), (56, 5), (63, 9)]
    inner = [(58, 13), (50, 12), (43, 15), (38, 21), (36, 26)]
    cv.poly_xy(outer + inner, shade(steel, 1.02))
    # shading: lower band + edge highlight
    cv.poly_xy([(38, 21), (43, 15), (50, 12), (58, 13), (54, 16),
                (46, 17), (40, 24)], shade(steel, 0.66))
    cv.line_xy(outer, mix(steel, (255, 255, 255), 0.7), 1.1)
    cv.line_xy([(40, 17), (47, 11), (56, 10)],
               mix(steel, (255, 255, 255), 0.4), 0.9)
    return finish(cv)


def draw_hatchet():
    cv = Canvas((9, 57))
    wood, steel = (140, 96, 56), (138, 154, 168)
    for i in range(8):
        s0, s1 = i * 6.0, (i + 1) * 6.0
        f = 1.0 if i % 2 == 0 else 0.82
        cv.poly_st([(s0, -2.3), (s1, -2.3), (s1, 2.3), (s0, 2.3)],
                   shade(wood, f))
    cv.line_st([(0, -1.5), (48, -1.5)], mix(wood, (255, 255, 255), 0.35), 0.9)
    cv.ellipse_st(0, 0, 3.0, 3.0, shade(wood, 0.68))
    # head: poll left of handle top, wedge blade to the right (image coords)
    head = [(28, 31), (30, 17), (37, 10), (50, 9), (59, 15), (58, 28),
            (52, 37), (44, 33), (37, 33)]
    cv.poly_xy(head, shade(steel, 1.08))
    cv.poly_xy([(37, 33), (44, 33), (52, 37), (58, 28), (56, 22),
                (45, 27), (37, 27)], shade(steel, 0.62))   # lower shade
    cv.poly_xy([(50, 9), (59, 15), (58, 28), (52, 37), (50, 30),
                (52, 18)], mix(steel, (255, 255, 255), 0.55))  # edge
    cv.poly_xy([(28, 31), (30, 17), (36, 12), (36, 32)],
               shade(steel, 0.76))                            # poll
    cv.line_xy([(32, 15), (43, 11), (51, 11)],
               mix(steel, (255, 255, 255), 0.6), 1.0)
    # eye wedge where handle meets head
    cv.poly_xy([(33, 28), (38, 22), (41, 27), (36, 32)], shade(wood, 0.72))
    return finish(cv)


# --- held model regeneration (display grip compensation, cf. gen_fix106) ---
REF_GRIP = (6.0, 5.2)
REF = {"tp": ([0, -90, 55], [-0.953, 4.667, 1.331], 2.215),
       "fp": ([0, -90, 25], [0.753, 4.009, 1.768], 1.119)}


def rot_matrix(rx, ry, rz):
    ax, ay, az = [math.radians(a) for a in (rx, ry, rz)]
    Rx = np.array([[1, 0, 0], [0, math.cos(ax), -math.sin(ax)],
                   [0, math.sin(ax), math.cos(ax)]])
    Ry = np.array([[math.cos(ay), 0, math.sin(ay)], [0, 1, 0],
                   [-math.sin(ay), 0, math.cos(ay)]])
    Rz = np.array([[math.cos(az), -math.sin(az), 0],
                   [math.sin(az), math.cos(az), 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def hand_point(ctx):
    rot, t, s = REF[ctx]
    v = np.array([REF_GRIP[0] - 8, REF_GRIP[1] - 8, 0.0])
    return np.array(t, float) + rot_matrix(*rot) @ (s * v)


HAND = {c: hand_point(c) for c in REF}


def greedy_rects(mask):
    used = np.zeros_like(mask)
    rects = []
    h, w = mask.shape
    for r in range(h):
        for c in range(w):
            if not mask[r, c] or used[r, c]:
                continue
            c2 = c
            while c2 + 1 < w and mask[r, c2 + 1] and not used[r, c2 + 1]:
                c2 += 1
            r2 = r
            while (r2 + 1 < h and mask[r2 + 1, c:c2 + 1].all()
                   and not used[r2 + 1, c:c2 + 1].any()):
                r2 += 1
            used[r:r2 + 1, c:c2 + 1] = True
            rects.append((c, r, c2, r2))
    return rects


def elements_for(tex):
    a = np.array(tex)[:, :, 3] > 0
    mask = a.reshape(32, 2, 32, 2).any(axis=(1, 3))  # 32 grid
    elements = [
        {"from": [0, 0, 8.14], "to": [16, 16, 8.18],
         "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#all"}}},
        {"from": [0, 0, 7.82], "to": [16, 16, 7.86],
         "faces": {"north": {"uv": [16, 0, 0, 16], "texture": "#all"}}},
    ]
    for c0, r0, c1, r1 in greedy_rects(mask):
        x0, x1 = c0 / 2, (c1 + 1) / 2
        y1, y0 = 16 - r0 / 2, 16 - (r1 + 1) / 2
        faces = {
            "west": {"uv": [x0, r0 / 2, min(x0 + 0.3, 16), (r1 + 1) / 2],
                     "texture": "#all"},
            "east": {"uv": [max(x1 - 0.3, 0), r0 / 2, x1, (r1 + 1) / 2],
                     "texture": "#all"},
            "up": {"uv": [x0, r0 / 2, x1, min(r0 / 2 + 0.3, 16)],
                   "texture": "#all"},
            "down": {"uv": [x0, max((r1 + 1) / 2 - 0.3, 0), x1, (r1 + 1) / 2],
                     "texture": "#all"},
        }
        elements.append({"from": [x0, y0, 7.9], "to": [x1, y1, 8.1],
                         "faces": faces})
    return elements


def update_model(path, tex, grip_px):
    model = json.loads(path.read_text())
    model["elements"] = elements_for(tex)
    grip_model = (grip_px[0] / 4, 16 - grip_px[1] / 4)
    for ctx, names in (("tp", ("thirdperson_righthand",
                                "thirdperson_lefthand")),
                       ("fp", ("firstperson_righthand",
                               "firstperson_lefthand"))):
        s = model["display"][names[0]]["scale"][0]
        rot = REF[ctx][0]
        v = np.array([grip_model[0] - 8, grip_model[1] - 8, 0.0])
        t = [round(float(x), 3)
             for x in HAND[ctx] - rot_matrix(*rot) @ (s * v)]
        model["display"][names[0]] = {"rotation": rot, "translation": t,
                                      "scale": [s] * 3}
        model["display"][names[1]] = {
            "rotation": [rot[0], -rot[1], -rot[2]], "translation": t,
            "scale": [s] * 3}
    path.write_text(json.dumps(model, indent=2) + "\n")
    return len(model["elements"])


def main():
    assert len(W) == 30
    for name, (cat, blade, guard, grip) in W.items():
        tex, grip_px = draw_weapon(name, cat, blade, guard, grip)
        assert tex.size == (64, 64)
        assert set(np.unique(np.array(tex)[:, :, 3])) <= {0, 255}, name
        tex.save(TEX / f"{name}_held.png", optimize=True)
        n = update_model(MODEL / f"{name}_held.json", tex, grip_px)
        extra = ""
        if name == "mate_chopper":
            for g in range(1, 8):
                update_model(MODEL / f"mate_chopper_held_g{g}.json",
                             tex, grip_px)
            extra = " +g1-g7"
        print(f"{name} ({cat}) elements={n}{extra}")
    for name, fn in (("iron_scythe", draw_scythe),
                     ("harsh_hatchet", draw_hatchet)):
        tex = fn()
        assert tex.size == (64, 64)
        tex.save(TEX / f"{name}.png", optimize=True)
        print(f"{name} icon redrawn 64x64")
    print("total 32 textures")


if __name__ == "__main__":
    main()
