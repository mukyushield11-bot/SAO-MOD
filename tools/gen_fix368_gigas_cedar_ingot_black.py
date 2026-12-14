#!/usr/bin/env python3
"""fix368: ギガスシダーインゴットを真っ黒に（fix363の緑茶から変更）。

形・陰影の配置はfix363（参考画像の色違い）のまま、パレットだけ
真っ黒に差し替える。最明部も暗い灰で、全体が黒い塊に見える
範囲で陰影だけ残す。64x64、冪等。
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

# 真っ黒パレット（明→暗 8階調）。最明でも暗灰、影は純黒。
PALETTE = [
    (66, 66, 74), (52, 52, 60), (40, 40, 47), (30, 30, 36),
    (22, 22, 27), (15, 15, 19), (8, 8, 11), (0, 0, 0),
]

im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
px = im.load()
for gy, row in enumerate(GRID):
    assert len(row) == 16, row
    for gx, ch in enumerate(row):
        if ch == ".":
            continue
        r, g, b = PALETTE[int(ch)]
        for dy in range(4):
            for dx in range(4):
                px[gx * 4 + dx, gy * 4 + dy] = (r, g, b, 255)
im.save(TEX / "gigas_cedar_ingot.png", optimize=True)
print("gigas_cedar_ingot ok")
