#!/usr/bin/env python3
"""fix200 preview: stronghold maze dungeon + gate embedded in black wall."""
from PIL import Image, ImageDraw, ImageFont
import math, pathlib, random

W, H = 1280, 720
img = Image.new("RGB", (W, H), (135, 190, 225))
d = ImageDraw.Draw(img, "RGBA")
try:
    jp = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 17)
    jpb = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 22)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 14)
except Exception:
    jp = jpb = small = ImageFont.load_default()

d.text((30, 18), "ダンジョン迷宮化＋転移門埋め込み (fix200)", font=jpb, fill=(30, 40, 60))
d.text((30, 50), "全層: 要塞型の格子迷宮（屋根付き回廊・行き止まり・鉄格子窓）→ 奥のボス部屋 / 1〜10層は14×14セル、他は9×9セル",
       font=jp, fill=(40, 55, 75))

# ---- left: top-down maze (floor 1, dungeon quadrant NW) ----
# geometry mirrors Aincrad.dungeonGeom for floor 1 (scale 2, signs -1,-1)
n, pitch = 14, 5
ax = az = -84
rcx = rcz = -84 + 22
x0 = rcx - n * pitch // 2
z0 = rcz - n * pitch // 2
blocked = [[math.hypot(x0 + i * pitch + 2.5 - ax, z0 + j * pitch + 2.5 - az) < 15.5
            for j in range(n)] for i in range(n)]
ei = ej = n - 1  # entry corner faces town (SE of the maze here)
ex, ez = ax + 12, az + 12
xi = max(0, min(n - 1, (ex - x0) // pitch))
xj = max(0, min(n - 1, (ez - z0) // pitch))
blocked[ei][ej] = blocked[xi][xj] = False
rnd = random.Random(0xD06E04 + 31337)
east = [[False] * n for _ in range(n)]
south = [[False] * n for _ in range(n)]
visited = [[False] * n for _ in range(n)]
stack = [(ei, ej)]
visited[ei][ej] = True
while stack:
    i, j = stack[-1]
    nxt = [(i + di, j + dj) for di, dj in [(1, 0), (-1, 0), (0, 1), (0, -1)]
           if 0 <= i + di < n and 0 <= j + dj < n
           and not blocked[i + di][j + dj] and not visited[i + di][j + dj]]
    if not nxt:
        stack.pop()
        continue
    ni, nj = rnd.choice(nxt)
    if ni == i + 1:
        east[i][j] = True
    elif ni == i - 1:
        east[ni][nj] = True
    elif nj == j + 1:
        south[i][j] = True
    else:
        south[ni][nj] = True
    visited[ni][nj] = True
    stack.append((ni, nj))
for i in range(n):
    for j in range(n):
        if blocked[i][j]:
            continue
        if i + 1 < n and not blocked[i + 1][j] and rnd.random() < 0.12:
            east[i][j] = True
        if j + 1 < n and not blocked[i][j + 1] and rnd.random() < 0.12:
            south[i][j] = True

# draw maze panel
mx, my, cell = 60, 110, 38
d.rounded_rectangle([mx - 18, my - 34, mx + n * cell + 18, my + n * cell + 44],
                    14, fill=(245, 248, 250), outline=(90, 110, 130), width=2)
d.text((mx, my - 28), "1層ダンジョン（上から・屋根を外した図）", font=jp, fill=(30, 40, 60))
for i in range(n):
    for j in range(n):
        px, py = mx + i * cell, my + j * cell
        if blocked[i][j]:
            d.rectangle([px, py, px + cell, py + cell], fill=(70, 60, 85))
        else:
            d.rectangle([px, py, px + cell, py + cell], fill=(205, 200, 185))
# boss room disc
bcx = mx + (ax - x0) / pitch * cell
bcy = my + (az - z0) / pitch * cell
br = 13 / pitch * cell
d.ellipse([bcx - br, bcy - br, bcx + br, bcy + br],
          fill=(45, 38, 60), outline=(200, 60, 60), width=3)
d.text((bcx - 28, bcy - 10), "ボス部屋", font=small, fill=(255, 220, 220))
# walls
for i in range(n):
    for j in range(n):
        px, py = mx + i * cell, my + j * cell
        if i == 0 or blocked[i][j] or blocked[i - 1][j] or not east[i - 1][j]:
            if not (i == 0 and j == ej):
                d.line([px, py, px, py + cell], fill=(60, 58, 66), width=4)
        if j == 0 or blocked[i][j] or blocked[i][j - 1] or not south[i][j - 1]:
            if not (j == 0 and i == ei):
                d.line([px, py, px + cell, py], fill=(60, 58, 66), width=4)
        if i == n - 1 and j != ej:
            d.line([px + cell, py, px + cell, py + cell], fill=(60, 58, 66), width=4)
        if j == n - 1 and i != ei:
            d.line([px, py + cell, px + cell, py + cell], fill=(60, 58, 66), width=4)
# entrance / exit markers
d.ellipse([mx + ei * cell + 8, my + ej * cell + 8,
           mx + ei * cell + cell - 8, my + ej * cell + cell - 8],
          fill=(60, 190, 90), outline=(255, 255, 255), width=2)
d.text((mx + ei * cell - 118, my + ej * cell + cell + 4), "入口（町からの街道）",
       font=small, fill=(30, 90, 50))
d.ellipse([mx + xi * cell + 10, my + xj * cell + 10,
           mx + xi * cell + cell - 10, my + xj * cell + cell - 10],
          fill=(230, 60, 60), outline=(255, 255, 255), width=2)
d.text((mx + 4, my + n * cell + 22), "赤=ボス門（迷宮の最奥）／迷宮内にも階層の魔物が出現",
       font=small, fill=(90, 50, 50))

# ---- right: transfer gate monument front view (reference shot) ----
gx, gy = 760, 150
d.rounded_rectangle([gx - 30, gy - 44, gx + 430, gy + 470], 14,
                    fill=(245, 248, 250), outline=(90, 110, 130), width=2)
d.text((gx, gy - 36), "転移門（到着地点から見た正面）", font=jp, fill=(30, 40, 60))
# plaza paving
d.rectangle([gx, gy + 330, gx + 400, gy + 420], fill=(150, 150, 155))
for k in range(6):
    d.line([gx, gy + 330 + k * 16, gx + 400, gy + 330 + k * 16], fill=(120, 120, 128), width=2)
for k in range(9):
    d.line([gx + k * 50, gy + 330, gx + k * 50, gy + 420], fill=(120, 120, 128), width=2)
# colonnade pillars at the sides
for px in (gx + 6, gx + 356):
    d.rectangle([px, gy + 60, px + 38, gy + 330], fill=(205, 190, 160), outline=(150, 135, 110), width=2)
    d.rectangle([px - 6, gy + 40, px + 50, gy + 62], fill=(215, 200, 170), outline=(150, 135, 110), width=2)
# monument: side walls, roof, cap, black wall with gate flush
d.rectangle([gx + 70, gy + 96, gx + 330, gy + 330], fill=(215, 200, 170))
d.polygon([(gx + 58, gy + 96), (gx + 342, gy + 96), (gx + 300, gy + 46), (gx + 100, gy + 46)],
          fill=(70, 72, 85))
d.rectangle([gx + 190, gy + 18, gx + 210, gy + 48], fill=(70, 72, 85))
d.ellipse([gx + 192, gy + 2, gx + 208, gy + 20], fill=(120, 230, 255))
# pale cap band
d.rectangle([gx + 82, gy + 150, gx + 318, gy + 186], fill=(238, 232, 220), outline=(190, 180, 160), width=2)
# wide black wall 7x3
bw, bh = 224, 144
bx, by = gx + 88, gy + 186
d.rectangle([bx, by, bx + bw, by + bh], fill=(38, 36, 44), outline=(20, 19, 26), width=3)
for k in range(1, 7):
    d.line([bx + k * bw // 7, by, bx + k * bw // 7, by + bh], fill=(58, 55, 68), width=2)
for k in range(1, 3):
    d.line([bx, by + k * bh // 3, bx + bw, by + k * bh // 3], fill=(58, 55, 68), width=2)
# gate block embedded flush in the centre
cellw = bw // 7
cellh = bh // 3
ex0 = bx + 3 * cellw
ey0 = by + 2 * cellh
d.rectangle([ex0, ey0, ex0 + cellw, ey0 + cellh], fill=(16, 42, 92),
            outline=(90, 220, 240), width=3)
for r in (13, 8, 3):
    d.ellipse([ex0 + cellw // 2 - r, ey0 + cellh // 2 - r,
               ex0 + cellw // 2 + r, ey0 + cellh // 2 + r],
              outline=(90, 220, 240), width=2)
# floating transfer crystal in front / above the gate
cxp, cyp = ex0 + cellw // 2, ey0 - 26
d.polygon([(cxp, cyp - 18), (cxp + 12, cyp), (cxp, cyp + 18), (cxp - 12, cyp)],
          fill=(150, 235, 255), outline=(60, 170, 220))
d.text((gx + 40, gy + 432), "黒い壁の真ん中に転移門を面一で埋め込み、上に白い帯",
       font=small, fill=(50, 60, 80))
d.text((gx + 40, gy + 452), "結晶は門の前に浮遊／右クリックで階層選択（従来通り）",
       font=small, fill=(50, 60, 80))

out = pathlib.Path(__file__).resolve().parent.parent / "preview_fix200_dungeon_maze.png"
img.save(out)
print(out)
