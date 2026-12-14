#!/usr/bin/env python3
"""fix365: 弾の形状は口径ごとに保持（7.62は長く太く、12ゲージは太いシェル等）、
見た目はfix362のリアル寄り＋ある程度かわいい質感のまま。

64x64。参考画像は質感（真鍮薬莢の円筒グラデーション・光沢・弾頭の丸み）の
参考のみでコピーしない。ちびっと丸いプロポーション＋つやハイライト＋
小さなきらめきで「ある程度かわいく」。顔は付けない（マイクラの範囲）。
口径ごとに実物の形の違い（瓶首・テーパー・ショットシェル等）を付ける。
4倍スーパーサンプルで描いて縮小、アルファは硬くする。冪等。
"""
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
TEXDIR = ROOT / "src/main/resources/assets/saomod/textures/item"
S = 4            # supersample
N = 64 * S

# kind: (全長, 最大半径, 薬莢長比, 弾頭長比, 薬莢色, 弾頭色, 形)
# 形: pistol=丸頭 / rifle=瓶首＋尖頭 / shell=ショットシェル / grenade / rare
BRASS = (196, 150, 62)
BRASS_D = (150, 108, 44)
COPPER = (198, 110, 66)
GOLD = (224, 176, 84)
STEEL = (150, 158, 168)
OLIVE = (104, 116, 66)

# 実寸比を圧縮して保持: 全長・太さ・薬莢テーパー・首径・肩の長さが口径ごとに違う
# (len, rad, caseR, tipR, case, tip, shape, taper, neckR, shoulderW)
AMMO = {
    "ammo_9mm":      (36, 7.4, .64, .36, BRASS,   GOLD,   "pistol", .96, .97, .10),
    "ammo_45acp":    (38, 8.8, .68, .32, BRASS,   COPPER, "pistol", .97, .97, .10),
    "ammo_57":       (44, 5.6, .70, .30, BRASS_D, COPPER, "rifle",  .92, .58, .10),
    "ammo_46":       (42, 5.9, .68, .32, STEEL,   COPPER, "rifle",  .93, .60, .10),
    "ammo_556":      (52, 6.9, .66, .34, BRASS,   COPPER, "rifle",  .94, .62, .11),
    "ammo_545":      (53, 7.1, .68, .32, (172,128,70), COPPER, "rifle", .90, .60, .12),
    "ammo_762x39":   (50, 8.4, .64, .36, (178,132,66), COPPER, "rifle", .82, .64, .14),
    "ammo_762_nato": (56, 8.7, .68, .32, BRASS,   COPPER, "rifle",  .94, .66, .11),
    "ammo_338":      (58,10.6, .70, .30, BRASS_D, GOLD,   "rifle",  .95, .64, .10),
    "ammo_50bmg":    (60,12.2, .68, .32, BRASS,   COPPER, "rifle",  .95, .66, .10),
    "ammo_12gauge":  (52,11.6, 1.0, 0.0, (196,52,48), BRASS, "shell", 1.0, 1.0, .10),
    "ammo_40mm":     (54,14.2, .55, .45, BRASS_D, OLIVE,  "grenade", .98, .98, .10),
    "ammo_rare":     (52, 9.0, .60, .40, (92,78,128), (168,120,232), "rare", .92, .58, .12),
}


def shade(base, t):
    """円筒シェーディング: t=-1..1（断面位置）。左上光源のつや。"""
    # 基本グラデーション（暗い縁→明るい中央寄り→やや暗い反対側）
    lum = 0.52 + 0.62 * np.exp(-((t + 0.28) ** 2) / 0.34) + 0.10 * np.exp(-((t - 0.75) ** 2) / 0.08)
    spec = np.exp(-((t + 0.42) ** 2) / 0.012) * 0.55   # 細い光沢帯
    col = np.zeros(t.shape + (3,))
    for i in range(3):
        col[..., i] = base[i] * lum + 255 * spec * (0.55 + 0.45 * base[i] / 255)
    return np.clip(col, 0, 255)


def profile(u, case_r, tip_r, shape, taper=1.0, neck_r=0.66, shoulder_w=0.13):
    """u=0(底)..1(先端) の半径比と部位(0薬莢/1弾頭/2リム等)。"""
    r = np.zeros_like(u)
    part = np.full(u.shape, -1)
    rim_end = 0.055
    groove_end = 0.11
    if shape == "shell":
        # 真鍮ベース(0-.24)＋赤いチューブ＋先端クリンプ
        r = np.where(u < rim_end, 1.06, r)
        r = np.where((u >= rim_end) & (u < 0.24), 1.0, r)
        r = np.where((u >= 0.24) & (u < 0.93), 0.97, r)
        taper = 1 - 0.55 * np.clip((u - 0.93) / 0.07, 0, 1) ** 1.5
        r = np.where(u >= 0.93, 0.97 * taper, r)
        part = np.where(u < 0.24, 1, 0)          # 1=真鍮色を使う
        part = np.where(u < rim_end, 2, part)
        return r, part
    if shape == "grenade":
        r = np.where(u < rim_end, 1.05, r)
        r = np.where((u >= rim_end) & (u < case_r), 1.0, r)
        # 弾頭: 太いまま丸く閉じる
        x = np.clip((u - case_r) / max(tip_r, 1e-6), 0, 1)
        r = np.where(u >= case_r, 0.98 * np.sqrt(np.clip(1 - (x ** 2.6) * 0.92, 0, 1)) + 0.02, r)
        r = np.where(u > 0.985, 0.30, r)          # 信管の平らな頭
        part = np.where(u < case_r, 0, 1)
        part = np.where(u < rim_end, 2, part)
        return r, part
    # 通常弾
    r = np.where(u < rim_end, 1.07, r)                       # リム
    r = np.where((u >= rim_end) & (u < groove_end), 0.90, r)  # 抽筒溝
    if shape == "pistol":
        body_end = case_r
        tx = np.clip((u - groove_end) / max(body_end - groove_end, 1e-6), 0, 1)
        r = np.where((u >= groove_end) & (u < body_end), 1.0 - (1.0 - taper) * tx, r)
        x = np.clip((u - body_end) / max(tip_r, 1e-6), 0, 1)
        # 丸頭（かわいく丸め）
        r = np.where(u >= body_end, taper * 0.97 * np.sqrt(np.clip(1 - x ** 2.2, 0, 1)) + 0.015, r)
    else:  # rifle / rare: 瓶首
        shoulder0 = case_r - shoulder_w
        tx = np.clip((u - groove_end) / max(shoulder0 - groove_end, 1e-6), 0, 1)
        r = np.where((u >= groove_end) & (u < shoulder0), 1.0 - (1.0 - taper) * tx, r)
        sx = np.clip((u - shoulder0) / shoulder_w, 0, 1)
        r = np.where((u >= shoulder0) & (u < case_r),
                     taper - (taper - neck_r) * (sx * sx * (3 - 2 * sx)), r)
        x = np.clip((u - case_r) / max(tip_r, 1e-6), 0, 1)
        if shape == "rare":   # 結晶っぽく少し角ばった先端
            tip = neck_r * (1 - x ** 1.35) + 0.015
        else:                 # 尖頭だが先は丸め（かわいさ）
            tip = neck_r * np.sqrt(np.clip(1 - x ** 2.9, 0, 1)) + 0.015
        r = np.where(u >= case_r, tip, r)
    part = np.where(u < case_r, 0, 1)
    part = np.where(u < rim_end, 2, part)
    part = np.where((u >= rim_end) & (u < groove_end), 3, part)
    return r, part


def render(name, spec):
    length, rad, case_r, tip_r, case_c, tip_c, shape, taper, neck_r, shoulder_w = spec
    yy, xx = np.mgrid[0:N, 0:N].astype(float)
    # 斜め配置: 底=左下、先端=右上（参考画像の向き）
    cx = cy = N / 2
    ang = np.deg2rad(-42)
    dx, dy = np.cos(ang), np.sin(ang)
    px, py = (xx - cx) / S, (yy - cy) / S
    along = px * dx + py * dy            # 軸方向 -L/2..L/2
    perp = -px * dy + py * dx            # 断面方向
    u = along / length + 0.5
    r_ratio, part = profile(u, case_r, tip_r, shape, taper, neck_r, shoulder_w)
    radius = r_ratio * rad
    inside = (u >= 0) & (u <= 1) & (np.abs(perp) <= radius) & (radius > 0.2)
    t = np.where(radius > 0, perp / np.maximum(radius, 1e-6), 0)

    img = np.zeros((N, N, 4), dtype=float)
    colors = {0: case_c, 1: tip_c,
              2: tuple(int(c * 0.82) for c in case_c),
              3: tuple(int(c * 0.62) for c in case_c)}
    if shape == "shell":
        colors = {0: case_c, 1: tip_c, 2: tuple(int(c * 0.85) for c in tip_c)}
    for p, base in colors.items():
        m = inside & (part == p)
        if m.any():
            img[m, :3] = shade(np.array(base, float), t[m])
            img[m, 3] = 255
    # 薬莢と弾頭の境目の細い影ライン
    seam = inside & (np.abs(u - case_r) < 0.006) & (shape != "shell")
    img[seam, :3] *= 0.55
    if shape == "shell":  # チューブの縦リブ感
        rib = inside & (part == 0) & (np.sin(u * 160) > 0.72)
        img[rib, :3] *= 0.88
    if shape == "grenade":  # 弾頭の帯
        band = inside & (part == 1) & (np.abs(u - (case_r + 0.05)) < 0.012)
        img[band, :3] = shade(np.array((196, 168, 84), float), t[band])
    if shape == "rare":  # 結晶の発光面
        glow = inside & (part == 1) & (t < -0.15)
        img[glow, :3] = np.clip(img[glow, :3] * 1.25 + (30, 10, 50), 0, 255)

    out = Image.fromarray(img.astype(np.uint8), "RGBA").resize((64, 64), Image.LANCZOS)
    a = np.array(out)
    a[:, :, 3] = np.where(a[:, :, 3] >= 110, 255, 0)   # 硬いアルファ
    # 輪郭を少し締める（マイクラらしく）: 縁ピクセルを暗く
    alpha = a[:, :, 3] > 0
    edge = alpha.copy()
    edge[1:-1, 1:-1] = alpha[1:-1, 1:-1] & ~(alpha[:-2, 1:-1] & alpha[2:, 1:-1]
                                              & alpha[1:-1, :-2] & alpha[1:-1, 2:])
    a[edge, :3] = (a[edge, :3] * 0.62).astype(np.uint8)
    out = Image.fromarray(a, "RGBA")
    # 小さなきらめき（かわいさ）: 弾頭の光沢の近くに4方向スター
    d = ImageDraw.Draw(out)
    along_s = length / 2 - 5
    sx = int(round(32 + along_s * dx + rad * 0.55 * dy))
    sy = int(round(32 + along_s * dy - rad * 0.55 * dx))
    for ox, oy in ((0, -2), (0, 2), (-2, 0), (2, 0)):
        d.point((sx + ox, sy + oy), fill=(255, 244, 196, 255))
    d.point((sx, sy), fill=(255, 255, 255, 255))
    return out


def main():
    for name, spec in AMMO.items():
        im = render(name, spec)
        assert im.size == (64, 64)
        im.save(TEXDIR / f"{name}.png", optimize=True)
        print(name)


if __name__ == "__main__":
    main()
