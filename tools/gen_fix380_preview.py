#!/usr/bin/env python3
"""fix380プレビュー: 妖精の森に世界樹ダンジョン。
螺旋にねじれた幹の中を螺旋坂で登り、頂上にボス部屋。
形状シミュレーション（入口→ボスフロア経路探索）＋配線assert付き・冪等。"""
import math
from collections import deque
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/com/example/saomod"
wt = (JAVA / "worldtree/WorldTree.java").read_text()
data = (JAVA / "worldtree/WorldTreeData.java").read_text()
debug = (JAVA / "DebugCommands.java").read_text()

# ---- 配線assert ----
for text in ["fairy_forest", "世界樹の守護者《千枝の老王オルム》",
             "bossForFloor(3)", "BOSS_FLOOR_Y = 120",
             "LANDINGS = {30, 60, 90}", "STEP_DA = 0.34",
             "TWIST = 0.11", "fairy_village",
             "トレント", "マンイーター", "絞め蔦", "歩き茸",
             "天空花", "呪木", "24000L"]:
    assert text in wt, text
assert "saomod_world_tree" in data
assert "world_tree" in debug and "tpWorldTree" in debug

# ---- 形状シミュレーション（Javaと同一式） ----
PROFILE = [(0, 15.0), (8, 12.0), (20, 10.0), (60, 8.6), (110, 8.0),
           (118, 9.0), (124, 13.5), (136, 13.5), (142, 10.0),
           (150, 6.0), (158, 3.2)]
BOSS_FLOOR_Y = 120
LANDINGS = [30, 60, 90]
STEP_DA, STEP_A0, TWIST, LOBE = 0.34, math.pi / 2, 0.11, 0.16


def radius(y):
    if y <= PROFILE[0][0]:
        return PROFILE[0][1]
    for (y0, r0), (y1, r1) in zip(PROFILE, PROFILE[1:]):
        if y <= y1:
            return r0 + (r1 - r0) * (y - y0) / (y1 - y0)
    return PROFILE[-1][1]


def inner_r(y):
    r = radius(y)
    return min(r - 2.4, 0.82 * r - 1.0)


def step_y(i):
    return 1 + i // 2


def step_a(i):
    return STEP_A0 + i * STEP_DA


I_TOP = next(i for i in range(1000) if step_y(i) >= BOSS_FLOOR_Y)
vox = {}
for y in range(0, 159):
    ir = inner_r(y)
    ext = int(radius(y) * 1.2) + 2
    for x in range(-ext, ext + 1):
        for z in range(-ext, ext + 1):
            r = math.hypot(x, z)
            th = math.atan2(z, x)
            if ir <= r <= radius(y) * (1 + LOBE * math.cos(
                    3 * th - TWIST * y)):
                dth = abs((th - math.pi / 2 + math.pi)
                          % (2 * math.pi) - math.pi)
                arch = 0.30 if y < 5 else 0.30 - (y - 4) * 0.07
                if y < 8 and dth < arch:
                    continue
                vox[(x, y, z)] = 'wall'
for x in range(-16, 17):
    for z in range(-16, 17):
        if math.hypot(x, z) < inner_r(0) + 0.5:
            vox[(x, 0, z)] = 'floor'
for z in range(10, 30):
    for x in range(-2, 3):
        vox[(x, 0, z)] = 'path'
for i in range(I_TOP + 1):
    y, a, ir = step_y(i), step_a(i), inner_r(step_y(i))
    ext = int(ir) + 2
    for x in range(-ext, ext + 1):
        for z in range(-ext, ext + 1):
            r = math.hypot(x, z)
            th = math.atan2(z, x)
            dth = abs((th - a + math.pi) % (2 * math.pi) - math.pi)
            if ir - 3.7 <= r <= ir + 0.4 and dth <= 0.19:
                vox[(x, y, z)] = 'step'
for L in LANDINGS:
    iL = next(i for i in range(I_TOP) if step_y(i) >= L)
    aL, ir = step_a(iL), inner_r(L)
    ext = int(ir) + 2
    for x in range(-ext, ext + 1):
        for z in range(-ext, ext + 1):
            r = math.hypot(x, z)
            rel = (math.atan2(z, x) - aL) % (2 * math.pi)
            if r <= ir - 2.6 and (rel >= 2 * math.pi - 2.4
                                  or rel <= 0.2):
                vox[(x, L, z)] = 'floor'
a_top, irB = step_a(I_TOP), inner_r(BOSS_FLOOR_Y)
for x in range(-int(irB) - 2, int(irB) + 3):
    for z in range(-int(irB) - 2, int(irB) + 3):
        r = math.hypot(x, z)
        rel = (math.atan2(z, x) - a_top) % (2 * math.pi)
        hole = (rel >= 2 * math.pi - 2.0 or rel <= 0.35) \
            and r >= irB - 3.7
        if r <= irB + 0.3 and not hole:
            vox[(x, BOSS_FLOOR_Y, z)] = 'floor'


def standable(x, y, z):
    return (x, y - 1, z) in vox and (x, y, z) not in vox \
        and (x, y + 1, z) not in vox


start = (0, 1, 28)
assert standable(*start)
seen, q = {start}, deque([start])
while q:
    x, y, z = q.popleft()
    for dx, dz in [(1, 0), (-1, 0), (0, 1), (0, -1)]:
        for dy in (1, 0, -1, -2, -3):
            n = (x + dx, y + dy, z + dz)
            if n not in seen and standable(*n):
                seen.add(n)
                q.append(n)
boss_cells = sum(1 for c in seen if c[1] == BOSS_FLOOR_Y + 1)
assert boss_cells > 100, boss_cells
for L in LANDINGS:
    assert sum(1 for c in seen if c[1] == L + 1) > 10, L
print(f"path ok: reachable={len(seen)} boss_cells={boss_cells} "
      f"steps={I_TOP} turns={I_TOP * STEP_DA / 2 / math.pi:.1f}")

# ---- 描画 ----
W, H = 1280, 860
im = Image.new("RGB", (W, H), (18, 28, 44))
d = ImageDraw.Draw(im)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
tiny = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 16)
d.text((36, 22), "fix380 世界樹ダンジョン（妖精の森）",
       fill=(238, 248, 255), font=font)
d.text((36, 62), "螺旋にねじれた幹の中を螺旋坂で登る／頂上にボス部屋",
       fill=(168, 196, 214), font=small)

# 左: 外観シルエット（螺旋リボンの陰影）
ox, oy, sc = 250, 800, 3.55
for y in range(0, 159):
    py = oy - y * sc
    for px_i in range(-46, 47):
        x = px_i / 2.6
        th = 0.0 if x >= 0 else math.pi
        if abs(x) <= radius(y) * (1 + LOBE * math.cos(
                3 * th - TWIST * y)):
            phase = math.cos(3 * th - TWIST * y
                             + x * 0.16)
            if phase > 0.55:
                col = (232, 222, 198)
            elif phase > 0.10:
                col = (214, 202, 178)
            elif phase > -0.55:
                col = (188, 178, 160)
            elif phase > -0.88:
                col = (158, 148, 132)
            else:
                col = (122, 106, 88)
            if y < 14:
                col = tuple(int(v * 0.82) for v in col)
            d.rectangle([ox + px_i * 1.55, py - sc,
                         ox + px_i * 1.55 + 2, py], fill=col)
# 根
for k in range(6):
    a = k * math.pi / 3.0
    for s in range(27):
        t = s / 26.0
        dist = 9 + t * 17
        x = math.cos(a) * dist
        y = 6 * (1 - t) ** 2 - 1
        tube = 3.2 * (1 - t) + 0.7
        d.ellipse([ox + (x - tube) * 4.0, oy - (y + tube) * sc,
                   ox + (x + tube) * 4.0, oy - (y - tube) * sc],
                  fill=(206, 194, 168))
# 樹冠
import random
rng = random.Random(380)
for cx, cy, rx, ry in [(0, 160, 12, 6), (0, 168, 8, 5)] + [
        (math.cos(k * 2 * math.pi / 7 + 0.3) * 26,
         150 + (k % 3) * 5, 7, 4) for k in range(7)]:
    for _ in range(260):
        gx = rng.gauss(0, rx / 2.2)
        gy = rng.gauss(0, ry / 2.2)
        col = rng.choice([(86, 150, 96), (110, 175, 110),
                          (196, 150, 170), (140, 195, 140)])
        px, py = ox + (cx + gx) * 4.0, oy - (cy + gy) * sc
        d.ellipse([px - 5, py - 4, px + 5, py + 4], fill=col)
d.line([ox - 130, oy, ox + 130, oy], fill=(90, 130, 90), width=3)
d.text((ox - 120, oy + 8), "外観：螺旋リボンの幹＋根＋樹冠（高さ約175）",
       fill=(200, 220, 235), font=tiny)

# 右: 内部断面（螺旋坂の投影）
ox2 = 760
for y in range(0, 145):
    py = oy - y * sc
    ir, rr = inner_r(y), radius(y)
    d.rectangle([ox2 - rr * 4.0, py - sc, ox2 - ir * 4.0, py],
                fill=(150, 134, 110))
    d.rectangle([ox2 + ir * 4.0, py - sc, ox2 + rr * 4.0, py],
                fill=(150, 134, 110))
for i in range(I_TOP + 1):
    y, a = step_y(i), step_a(i)
    r_mid = inner_r(y) - 1.7
    px = ox2 + math.cos(a) * r_mid * 4.0
    py = oy - y * sc
    front = math.sin(a) > 0
    col = (255, 214, 120) if front else (150, 120, 70)
    d.ellipse([px - 4, py - 3, px + 4, py + 3], fill=col)
for L in LANDINGS:
    py = oy - L * sc
    d.line([ox2 - inner_r(L) * 4.0, py, ox2 + inner_r(L) * 4.0, py],
           fill=(120, 220, 160), width=3)
    d.text((ox2 + 78, py - 10), f"踊り場 +{L} 宝箱/スポナー",
           fill=(170, 235, 195), font=tiny)
py = oy - BOSS_FLOOR_Y * sc
d.line([ox2 - irB * 4.0, py, ox2 + irB * 4.0, py],
       fill=(255, 120, 120), width=4)
d.text((ox2 + 78, py - 12), "ボス部屋 +120 守護者オルム",
       fill=(255, 190, 190), font=tiny)
d.text((ox2 - 60, oy - 8 * sc), "入口（南）", fill=(255, 230, 170),
       font=tiny)
d.text((ox2 - 130, oy + 8), "内部：螺旋坂 約13周／踊り場3／ボス部屋",
       fill=(200, 220, 235), font=tiny)
d.text((36, 96), "妖精の森に入ると平地に一度だけ設置（座標通知）。"
       "村・水・ブロックエンティティ回避。/saomod tp world_tree",
       fill=(150, 175, 195), font=tiny)

out = ROOT / "preview_fix380_world_tree.png"
im.save(out)
print(out)
