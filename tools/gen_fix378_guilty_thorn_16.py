#!/usr/bin/env python3
"""fix378: ギルティソーンを16x16に。槍ではなく剣（カテゴリSWORD、
説明欄に製作者：グリセルダはJava側）。参考画像の暗赤の細身の刃＋
棘＋銀の刃縁＋桃色の縞を16x16ピクセル画に落とし込む。
アイコン／持った時とも同じ16x16。冪等。
※fix370/374の512/64版はこれで置き換え（再実行で戻さないこと）。"""
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"

PALETTE = {
    "O": (42, 13, 18, 255),      # 輪郭（暗い赤黒）
    "R": (122, 31, 43, 255),     # 刃身（暗赤）
    "P": (232, 138, 160, 255),   # 桃色の縞
    "S": (232, 232, 240, 255),   # 銀の刃縁／石突き
    "G": (176, 180, 196, 255),   # 銀の鍔
    "B": (90, 58, 34, 255),      # 茶色の柄
}

# 刃先は右上、柄は左下。棘は刃の両側の小さな張り出し。
ROWS = [
    "..............S.",
    ".............SR.",
    "............SRO.",
    "...........SRPO.",
    ".........OSRO...",
    ".........SRO....",
    "........SRPOO...",
    "......OSRO......",
    "......SROO......",
    ".....GGGG.......",
    "....OBO.........",
    "...OBO..........",
    "..OBO...........",
    ".OBO............",
    "SS..............",
    "................",
]


def guilty_thorn_16() -> Image.Image:
    assert len(ROWS) == 16
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = im.load()
    for y, row in enumerate(ROWS):
        assert len(row) == 16, (y, row)
        for x, ch in enumerate(row):
            if ch != ".":
                px[x, y] = PALETTE[ch]
    return im


if __name__ == "__main__":
    im = guilty_thorn_16()
    im.save(TEX / "guilty_thorn.png")
    im.save(TEX / "guilty_thorn_held.png")
    print("wrote guilty_thorn/guilty_thorn_held (16x16)")
