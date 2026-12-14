#!/usr/bin/env python3
"""fix369: 大鏡インゴットを透明のようなインゴットに。

形はfix363のインゴット形状（16グリッド）そのまま、質感だけガラス化:
本体は淡シアンの半透明（階調ごとにalpha 80〜210）、輪郭は銀シアンの
縁取り（不透明）、斜めの映り込み帯ときらめきを入れる。64x64・冪等。
"""
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"

# fix363と同じ16x16グリッド（. = 透明、0=最明 … 7=最暗）
GRID = [
    "................",
    "................",
    "..........66....",
    ".......666336...",
    "....6662222226..",
    ".66632222222237.",
    "6122222222221127",
    "6312222221112537",
    "6321221112455537",
    "6323012455554337",
    "642324555543377.",
    ".643245544777...",
    "..64344777......",
    "...6677.........",
    "................",
    "................",
]

# 階調ごとの (RGB, alpha)。明るい面ほど透け、暗い面は少し濃くして立体感を残す
SHADES = [
    ((255, 255, 255), 225),
    ((246, 252, 255), 170),
    ((230, 246, 252), 130),
    ((210, 236, 248), 120),
    ((186, 222, 240), 130),
    ((156, 204, 228), 150),
    ((122, 178, 208), 185),
    ((86, 140, 176), 220),
]
RIM = (232, 248, 255, 255)      # 輪郭の銀シアン縁取り
RIM_DARK = (120, 172, 198, 255)  # 下側の縁取り（少し濃く）


def cell(gx, gy):
    if 0 <= gx < 16 and 0 <= gy < 16:
        return GRID[gy][gx]
    return "."


im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
px = im.load()
for gy, row in enumerate(GRID):
    assert len(row) == 16, row
    for gx, ch in enumerate(row):
        if ch == ".":
            continue
        (r, g, b), a = SHADES[int(ch)]
        # 輪郭セル（隣が透明）は縁取り。下半分は濃い縁でガラスの厚みを出す
        edge = any(cell(gx + dx, gy + dy) == "."
                   for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        for dy in range(4):
            for dx in range(4):
                x, y = gx * 4 + dx, gy * 4 + dy
                if edge and (dx in (0, 3) or dy in (0, 3)):
                    # セルの外周だけ縁取り、内側は半透明のまま
                    outer = ((dx == 0 and cell(gx - 1, gy) == ".") or
                             (dx == 3 and cell(gx + 1, gy) == ".") or
                             (dy == 0 and cell(gx, gy - 1) == ".") or
                             (dy == 3 and cell(gx, gy + 1) == "."))
                    if outer:
                        px[x, y] = RIM_DARK if gy >= 9 else RIM
                        continue
                rr, gg, bb, aa = r, g, b, a
                # 斜めの映り込み帯（2本）: 白く・少し不透明に
                band = (x + y) % 64
                if band in range(19, 23) or band in range(45, 48):
                    rr, gg, bb = 255, 255, 255
                    aa = min(255, aa + 45)
                px[x, y] = (rr, gg, bb, aa)

# きらめき（左上の明るい面に十字）
for cx, cy in ((20, 22), (46, 30)):
    for dx, dy in ((0, 0), (1, 0), (-1, 0), (2, 0), (-2, 0),
                   (0, 1), (0, -1), (0, 2), (0, -2)):
        if im.getpixel((cx + dx, cy + dy))[3] > 0:
            im.putpixel((cx + dx, cy + dy), (255, 255, 255, 255))

im.save(TEX / "large_mirror_ingot.png", optimize=True)
print("large_mirror_ingot ok")
