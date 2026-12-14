#!/usr/bin/env python3
"""fix366: 大鏡テクスチャ。参考画像（銀の楕円装飾枠・放射状の刻み）の
感じで、真ん中は鏡面（淡いシアンのグラデーション＋斜めの映り込み）。
64x64・硬いアルファ。冪等。"""
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/saomod/textures/item/large_mirror.png"
SS = 8
S = 64 * SS
CX, CY = 32 * SS, 32 * SS


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
px = np.zeros((S, S, 4), dtype=np.uint8)
yy, xx = np.mgrid[0:S, 0:S]
dx = (xx - CX) / SS
dy = (yy - CY) / SS

# 外枠楕円（放射刻み分だけ少し小さめ）と鏡面楕円
outer = (dx / 18.5) ** 2 + (dy / 27.0) ** 2
inner = (dx / 13.0) ** 2 + (dy / 21.5) ** 2
bevel = (dx / 14.6) ** 2 + (dy / 23.2) ** 2

# --- 銀枠: 左上から光、右下へ陰影。放射状の刻み線 ---
ang = np.arctan2(dy / 27.0, dx / 18.5)
light = np.clip(0.62 - 0.028 * dx - 0.014 * dy, 0.0, 1.0)
groove = 0.5 + 0.5 * np.sin(ang * 44)          # 放射刻み
frame_mask = (outer <= 1.0) & (bevel > 1.0)
shade = np.clip(light - 0.16 * groove + 0.10 * (1 - np.sqrt(np.clip(outer, 0, 1))), 0, 1)
silver_dark = np.array([88, 96, 108], float)
silver_lite = np.array([236, 242, 248], float)
for c in range(3):
    px[:, :, c] = np.where(frame_mask,
                           silver_dark[c] + (silver_lite[c] - silver_dark[c]) * shade,
                           px[:, :, c])
px[:, :, 3] = np.where(frame_mask, 255, px[:, :, 3])

# 内側ベベル（鏡を留める銀の縁、明るい上・暗い下）
bev_mask = (bevel <= 1.0) & (inner > 1.0)
bev_shade = np.clip(0.78 - 0.03 * dy, 0.15, 1.0)
for c in range(3):
    px[:, :, c] = np.where(bev_mask,
                           silver_dark[c] + (silver_lite[c] - silver_dark[c]) * bev_shade,
                           px[:, :, c])
px[:, :, 3] = np.where(bev_mask, 255, px[:, :, 3])

# --- 鏡面: 淡シアン→青灰の斜めグラデーション＋映り込み帯 ---
mir_mask = inner <= 1.0
t = np.clip(0.5 + (dx * 0.55 + dy * 0.85) / 34.0, 0, 1)
mir_top = np.array([224, 248, 252], float)
mir_bot = np.array([108, 168, 196], float)
band = (dx * 0.72 - dy * 0.69)               # 斜め座標
shine = (np.exp(-((band + 6.5) / 2.6) ** 2) * 0.85
         + np.exp(-((band - 3.5) / 1.5) ** 2) * 0.55
         + np.exp(-((band - 9.0) / 3.2) ** 2) * 0.28)
rim = np.clip((np.sqrt(np.clip(inner, 0, 1)) - 0.82) / 0.18, 0, 1)
for c in range(3):
    base = mir_top[c] + (mir_bot[c] - mir_top[c]) * t
    col = base + (255 - base) * np.clip(shine, 0, 1)
    col = col * (1 - 0.22 * rim)
    px[:, :, c] = np.where(mir_mask, np.clip(col, 0, 255), px[:, :, c])
px[:, :, 3] = np.where(mir_mask, 255, px[:, :, 3])

im = Image.fromarray(px, "RGBA")
d = ImageDraw.Draw(im)

# 外周の放射ティック（参考の太陽光線状の刻み）
for i in range(56):
    a = i / 56 * math.tau
    r1x, r1y = 18.5 * math.cos(a), 27.0 * math.sin(a)
    r2x, r2y = 20.3 * math.cos(a), 29.2 * math.sin(a)
    col = (150, 160, 172, 255) if i % 2 else (205, 214, 224, 255)
    d.line([(CX + r1x * SS, CY + r1y * SS), (CX + r2x * SS, CY + r2y * SS)],
           fill=col, width=SS)

# 枠のビーズ（上下左右＋斜めの小粒）
for deg in range(0, 360, 30):
    a = math.radians(deg)
    bx = CX + 16.6 * math.cos(a) * SS
    by = CY + 25.2 * math.sin(a) * SS
    r = 1.15 * SS
    d.ellipse([bx - r, by - r, bx + r, by + r], fill=(196, 206, 218, 255),
              outline=(92, 102, 116, 255), width=SS // 2)
    d.ellipse([bx - r * 0.45, by - r * 0.55, bx, by - r * 0.05],
              fill=(250, 253, 255, 255))

# 上部の太陽紋（参考の上部モチーフを簡略化、鏡面の上端に重ねる）
sx, sy = CX, CY - 24.6 * SS
for i in range(12):
    a = i / 12 * math.tau
    d.line([(sx + 2.2 * SS * math.cos(a), sy + 2.2 * SS * math.sin(a)),
            (sx + 3.4 * SS * math.cos(a), sy + 3.4 * SS * math.sin(a))],
           fill=(214, 224, 234, 255), width=SS // 2)
d.ellipse([sx - 2.1 * SS, sy - 2.1 * SS, sx + 2.1 * SS, sy + 2.1 * SS],
          fill=(228, 236, 244, 255), outline=(96, 106, 120, 255), width=SS // 2)
d.ellipse([sx - 0.9 * SS, sy - 0.9 * SS, sx + 0.9 * SS, sy + 0.9 * SS],
          fill=(168, 220, 238, 255))

# 下部の菱形飾り
bx, by = CX, CY + 25.4 * SS
d.polygon([(bx, by - 2.6 * SS), (bx + 1.8 * SS, by), (bx, by + 2.6 * SS),
           (bx - 1.8 * SS, by)], fill=(206, 216, 228, 255),
          outline=(92, 102, 116, 255))
d.polygon([(bx, by - 1.3 * SS), (bx + 0.9 * SS, by), (bx, by + 1.3 * SS),
           (bx - 0.9 * SS, by)], fill=(150, 208, 232, 255))

# 鏡面のきらめき
for gx, gy, gr in [(24.5, 17.5, 2.6), (39.5, 38.0, 1.7)]:
    gx, gy = gx * SS, gy * SS
    d.polygon([(gx, gy - gr * SS), (gx + gr * 0.28 * SS, gy - gr * 0.28 * SS),
               (gx + gr * SS, gy), (gx + gr * 0.28 * SS, gy + gr * 0.28 * SS),
               (gx, gy + gr * SS), (gx - gr * 0.28 * SS, gy + gr * 0.28 * SS),
               (gx - gr * SS, gy), (gx - gr * 0.28 * SS, gy - gr * 0.28 * SS)],
              fill=(255, 255, 255, 235))

# 縮小＋硬いアルファ
small = im.resize((64, 64), Image.LANCZOS)
arr = np.array(small)
arr[:, :, 3] = np.where(arr[:, :, 3] >= 110, 255, 0)
arr[arr[:, :, 3] == 0] = 0
out = Image.fromarray(arr, "RGBA")
out.save(OUT, optimize=True)
print("wrote", OUT, out.size, "colors", len(out.getcolors(100000)))
