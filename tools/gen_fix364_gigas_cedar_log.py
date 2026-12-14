#!/usr/bin/env python3
"""fix364: ギガスシダーの原木テクスチャ描き直し。冪等。

参考画像（巨大な深緑のシダー）は雰囲気のみ参考、コピーなし。
旧は茶色4色のシンプルな丸太。悪魔の樹らしい深い青緑の樹皮に
縦の隆起、苔、光る樹液の筋を入れ、切り口は淡い年輪にする。
64x64・硬いアルファ・マイクラの範囲で少し丸く太め。
"""
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/assets/saomod/textures/item/gigas_cedar_log.png"

# 深緑〜青緑の樹皮パレット（明→暗）と切り口・発光色
BARK = [(86, 138, 96), (62, 112, 78), (44, 88, 62), (32, 66, 48),
        (22, 48, 38), (14, 34, 28)]
MOSS = [(112, 188, 92), (88, 164, 76), (64, 134, 62)]
RING = [(246, 236, 196), (232, 214, 160), (206, 182, 122), (172, 144, 92)]
SAP = (110, 255, 196)
SAP_CORE = (220, 255, 238)
OUTLINE = (10, 26, 22)

rng = random.Random(364)
im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
px = im.load()

# 丸太の胴: 中心x=32、半幅17、上端y=16（切り口楕円の下半分）、下端y=55
CX, HW, TOP, BOT = 32, 20, 17, 56
for y in range(TOP, BOT + 1):
    # 下端は少し丸める
    shrink = 0
    if y > BOT - 4:
        shrink = (y - (BOT - 4)) ** 2 // 6
    for x in range(CX - HW + shrink, CX + HW - shrink + 1):
        t = (x - (CX - HW)) / (2 * HW)          # 0=左端 1=右端
        # 円筒シェーディング: 左寄りに光、両端は暗い
        light = math.exp(-((t - 0.34) ** 2) / 0.09)
        # 縦の樹皮隆起（溝）
        ridge = 0.5 + 0.5 * math.sin(x * 1.55 + math.sin(y * 0.11) * 1.6)
        v = light * 0.75 + ridge * 0.30
        idx = max(0, min(len(BARK) - 1, int((1.0 - v) * len(BARK))))
        r, g, b = BARK[idx]
        # 決定的ノイズで樹皮のざらつき
        n = rng.randint(-9, 9)
        px[x, y] = (max(0, r + n), max(0, g + n), max(0, b + n), 255)

# 苔: 上部と左側にまだらに
for _ in range(46):
    x = rng.randint(CX - HW + 1, CX + HW - 6)
    y = rng.randint(TOP + 1, TOP + 20) if rng.random() < 0.7 \
        else rng.randint(TOP + 1, BOT - 8)
    c = MOSS[rng.randrange(len(MOSS))]
    for dy in range(rng.randint(1, 2)):
        for dx in range(rng.randint(2, 5)):
            if px[x + dx, y + dy][3] == 255:
                px[x + dx, y + dy] = c + (255,)

# 光る樹液の筋: 縦にうねる細い発光ライン2本＋きらめき
for base_x, phase in [(CX - 7, 0.0), (CX + 8, 2.1)]:
    for y in range(TOP + 6, BOT - 5):
        x = int(base_x + math.sin(y * 0.22 + phase) * 2.2)
        if rng.random() < 0.96:
            px[x, y] = SAP + (255,)
            if rng.random() < 0.35:
                px[x, y] = SAP_CORE + (255,)
for sx, sy in [(CX - 12, TOP + 12), (CX + 12, TOP + 22), (CX + 3, BOT - 12)]:
    for dx, dy in [(0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)]:
        px[sx + dx, sy + dy] = SAP_CORE + (255,)

# 切り口（上面楕円）: 年輪
EY, ERX, ERY = 15, HW, 8
for y in range(EY - ERY, EY + ERY + 1):
    for x in range(CX - ERX, CX + ERX + 1):
        d = ((x - CX) / ERX) ** 2 + ((y - EY) / ERY) ** 2
        if d <= 1.0:
            ring = int(math.sqrt(d) * 5.2 + (0.4 if (x + y) % 7 == 0 else 0))
            c = RING[min(ring, len(RING) - 1)] if ring % 2 == 0 else RING[1]
            if d > 0.86:
                c = BARK[3]
            px[x, y] = c + (255,)
# 中心の芯＋樹液のしずく
px[CX, EY] = RING[3] + (255,)
px[CX + 6, EY - 2] = SAP + (255,)
px[CX + 7, EY - 2] = SAP_CORE + (255,)

# 輪郭を締める: 透明に接する不透明ピクセルを暗く
src = im.copy()
sp = src.load()
for y in range(64):
    for x in range(64):
        if sp[x, y][3] == 0:
            continue
        for dx, dy in [(1, 0), (-1, 0), (0, 1), (0, -1)]:
            nx, ny = x + dx, y + dy
            if not (0 <= nx < 64 and 0 <= ny < 64) or sp[nx, ny][3] == 0:
                if sp[x, y][:3] not in (SAP, SAP_CORE):
                    px[x, y] = OUTLINE + (255,)
                break

im.save(OUT, optimize=True)
colors = len(im.getcolors(100000))
print("gigas_cedar_log ok colors=", colors)
assert colors > 30
