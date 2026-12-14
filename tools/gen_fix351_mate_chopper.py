#!/usr/bin/env python3
"""fix351: メイトチョッパーを参考画像の感じに描き直す。

参考: 幅広の矩形鉈、背側の黒い波模様（雲状の境界）、黒地に穴5つ、
刃側は淡いラベンダー白で刃先が白く光る。柄は背側寄り＋真鍮色の
曲がった鍔。held とインベントリアイコン両方 64x64。
heldモデル要素はアルファから再生成し、成長 g1-g7 も同期（表示スケール維持）。
冪等。
"""
import importlib.util
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"
SS = 8
SQ = math.sqrt(0.5)
ORIGIN = (9.0, 55.0)

spec = importlib.util.spec_from_file_location(
    "gen_fix344", ROOT / "tools/gen_fix344_textures.py")
fix344 = importlib.util.module_from_spec(spec)
spec.loader.exec_module(fix344)


def P(s, t):
    return ((ORIGIN[0] + (s + t) * SQ) * SS,
            (ORIGIN[1] + (-s + t) * SQ) * SS)


def draw():
    im = Image.new("RGBA", (64 * SS, 64 * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)

    def poly(pts, fill):
        d.polygon([P(s, t) for s, t in pts], fill=fill + (255,))

    def line(pts, fill, w=1.0):
        d.line([P(s, t) for s, t in pts], fill=fill + (255,),
               width=max(1, round(w * SS)), joint="curve")

    # --- blade body: wide rectangle, spine t=-14, edge t=+12 ---
    s0, s1 = 15.0, 59.0
    # pale lavender-white, brighter toward the edge (bands along t)
    bands = [(-14, -6, (196, 198, 214)), (-6, 0, (210, 212, 228)),
             (0, 5, (224, 226, 240)), (5, 9, (236, 238, 248)),
             (9, 12, (252, 253, 255))]
    for t0, t1, c in bands:
        poly([(s0, t0), (s1, t0), (s1, t1), (s0, t1)], c)
    # slight lengthwise shading near tip
    poly([(52, -14), (59, -14), (59, 12), (52, 12)], (228, 230, 242))
    poly([(56.5, -14), (59, -14), (59, 12), (56.5, 12)], (244, 246, 252))

    # --- black wavy pattern on the spine side (cloud-like boundary) ---
    wave = []
    for i in range(45):
        s = s0 + (s1 - s0) * i / 44
        t = (-1.0 + 2.3 * math.sin((s - s0) * 0.27)
             + 1.2 * math.sin((s - s0) * 0.58 + 1.3)
             + (2.0 if s < 20 else 0.0) - (3.5 if s > 54 else 0.0))
        wave.append((s, t))
    poly([(s0, -14), (s1, -14)] + list(reversed(wave)), (38, 40, 46))
    # inner shading of the black area
    wave2 = [(s, t - 4.5) for s, t in wave]
    poly([(s0, -14), (s1, -14)] + list(reversed(wave2)), (52, 54, 60))
    # spine highlight
    line([(s0, -13.2), (s1, -13.2)], (232, 236, 244), 0.9)
    line([(s0, -12.2), (s1, -12.2)], (96, 100, 110), 0.7)

    # --- five holes in the black area (transparent, dark rim) ---
    holes = [(20.5, -5.0), (29.5, -8.5), (38.5, -7.5),
             (47.5, -10.0), (54.5, -9.5)]
    for cs, ct in holes:
        rim = [(cs + 2.0 * math.cos(a), ct + 2.0 * math.sin(a))
               for a in [i * math.pi / 20 for i in range(40)]]
        poly(rim, (16, 17, 22))
        hole = [(cs + 1.55 * math.cos(a), ct + 1.55 * math.sin(a))
                for a in [i * math.pi / 20 for i in range(40)]]
        d.polygon([P(s, t) for s, t in hole], fill=(0, 0, 0, 0))

    # --- glowing edge ---
    line([(s0 + 0.5, 10.6), (s1 - 0.3, 10.6)], (255, 255, 255), 1.6)
    line([(s1 - 0.6, -13.5), (s1 - 0.6, 11.5)], (255, 255, 255), 1.2)
    line([(s0 + 0.5, 8.6), (s1 - 0.3, 8.6)], (214, 226, 248), 0.8)

    # --- brass curved guard hook at the spine-side base ---
    line([(13.5, -8), (17, -9.5), (20, -11), (21.5, -13.5),
          (20.5, -15.5)], (150, 128, 84), 2.2)
    line([(13.5, -8), (17, -9.5), (20, -11), (21.5, -13.5)],
         (196, 172, 116), 1.0)
    poly([(12.6, -11.2), (15.2, -11.2), (15.2, -4.8), (12.6, -4.8)],
         (104, 88, 58))
    line([(13.9, -11), (13.9, -5)], (196, 172, 116), 0.8)

    # --- grip (spine-side offset, dark with wrap bands) ---
    for i in range(6):
        a, b = i * 2.2, (i + 1) * 2.2
        c = (44, 40, 40) if i % 2 == 0 else (62, 56, 52)
        poly([(a, -10.6), (b, -10.6), (b, -5.4), (a, -5.4)], c)
    line([(0.4, -9.6), (12.8, -9.6)], (128, 118, 108), 0.8)
    poly([(-0.8, -11.2), (1.2, -11.2), (1.2, -4.8), (-0.8, -4.8)],
         (84, 72, 52))  # pommel cap

    # --- downscale, hard alpha, dark silhouette outline ---
    small = im.resize((64, 64), Image.BOX)
    a = np.array(small).astype(np.int16)
    mask = a[:, :, 3] >= 110
    yy, xx = np.mgrid[0:64, 0:64]
    noise = ((xx * 37 + yy * 17) % 7 - 3) * 2
    for c in range(3):
        a[:, :, c] = np.clip(a[:, :, c] + noise, 0, 255)
    er = mask.copy()
    er[1:, :] &= mask[:-1, :]; er[:-1, :] &= mask[1:, :]
    er[:, 1:] &= mask[:, :-1]; er[:, :-1] &= mask[:, 1:]
    edge = mask & ~er
    dark = np.array([20, 22, 30])
    a[edge, :3] = (a[edge, :3] * 0.45 + dark * 0.55).astype(np.int16)
    out = np.zeros((64, 64, 4), dtype=np.uint8)
    out[mask, :3] = a[mask, :3].astype(np.uint8)
    out[mask, 3] = 255
    tex = Image.fromarray(out, "RGBA")
    # grip centre in px (s=6.5, t=-8) for display compensation
    grip_px = (ORIGIN[0] + (6.5 - 8) * SQ, ORIGIN[1] + (-6.5 - 8) * SQ)
    return tex, grip_px, holes


def main():
    tex, grip_px, holes = draw()
    assert tex.size == (64, 64)
    assert set(np.unique(np.array(tex)[:, :, 3])) <= {0, 255}
    assert len(holes) == 5
    tex.save(TEX / "mate_chopper_held.png", optimize=True)
    tex.save(TEX / "mate_chopper.png", optimize=True)
    n = fix344.update_model(MODEL / "mate_chopper_held.json", tex, grip_px)
    for g in range(1, 8):
        fix344.update_model(MODEL / f"mate_chopper_held_g{g}.json",
                            tex, grip_px)
    print(f"mate_chopper redrawn, held elements={n} +g1-g7, grip_px={grip_px}")


if __name__ == "__main__":
    main()
