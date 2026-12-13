# fix257 preview: quadrant transfer gates + random quadrant themes,
# floors 1-10 first. Replicates java.util.Random exactly so the
# themes / gate spots drawn here are the ones the game generates.
from PIL import Image, ImageDraw, ImageFont
import math, pathlib, re

ROOT = pathlib.Path(__file__).resolve().parent.parent
src = (ROOT / "src/main/java/com/example/saomod/aincrad/Aincrad.java").read_text()
m = re.search(r"BAND_NAMES = \{(.*?) \};", src, re.S) or \
    re.search(r"BAND_NAMES = \{(.*?)\};", src, re.S)
assert m, "BAND_NAMES missing"
NAMES = re.findall(r'"([^"]+)"', m.group(1))
assert len(NAMES) == 10, NAMES
for token in ["buildQuadrantGates", "quadrantGateOffset", "quadrantThemes",
              "QUADRANT_GATE_SAFE_RADIUS = 20", "mobTypesForQuadrant"]:
    assert token in src, token


class JavaRandom:
    MASK = (1 << 48) - 1

    def __init__(self, seed):
        self.seed = (seed ^ 0x5DEECE66D) & self.MASK

    def next(self, bits):
        self.seed = (self.seed * 0x5DEECE66D + 0xB) & self.MASK
        return self.seed >> (48 - bits)

    def next_int(self, bound):
        if bound & (bound - 1) == 0:
            return (bound * self.next(31)) >> 31
        while True:
            bits = self.next(31)
            val = bits % bound
            # Java int overflow in bits - val + (bound - 1)
            check = (bits - val + bound - 1) & 0xFFFFFFFF
            if check >= 0x80000000:
                check -= 1 << 32
            if check >= 0:
                return val


SIGNS = [(1, -1), (-1, -1), (1, 1), (-1, 1)]  # NE NW SE SW


def quadrant_roles(floor):
    order = [0, 1, 2, 3]
    r = JavaRandom(0x51A0C4AD + floor * 104729)
    for i in range(3, 0, -1):
        j = r.next_int(i + 1)
        order[i], order[j] = order[j], order[i]
    return order  # [dungeon, landmark, field, field]


def quadrant_themes(floor):
    r = JavaRandom(0x51A0F257 + floor * 15485863)
    if r.next_int(100) < 40:
        t = r.next_int(10)
        return [t, t, t, t]
    pool = list(range(10))
    for i in range(9, 0, -1):
        j = r.next_int(i + 1)
        pool[i], pool[j] = pool[j], pool[i]
    return pool[:4]


def gate_offset(floor, q):
    sign = SIGNS[q]
    roles = quadrant_roles(floor)
    ds, ls = SIGNS[roles[0]], SIGNS[roles[1]]
    arena = (ds[0] * 84, ds[1] * 84)
    feature = (ls[0] * 92, ls[1] * 92)
    settlements = [(ls[0] * 70, ls[1] * 34), (ls[0] * 34, ls[1] * 70)]
    # maze rect: centre sign*62, n=14 cells * 5 = 70 wide
    mx0, mz0 = ds[0] * 62 - 35, ds[1] * 62 - 35
    r = JavaRandom(0x6A7EF257 + floor * 32452843 + q * 49979687)
    for _ in range(200):
        dx = sign[0] * (38 + r.next_int(88))
        dz = sign[1] * (38 + r.next_int(88))
        if not (62 <= math.hypot(dx, dz) <= 138):
            continue
        if math.hypot(dx - arena[0], dz - arena[1]) < 30:
            continue
        if math.hypot(dx - feature[0], dz - feature[1]) < 30:
            continue
        if any(math.hypot(dx - sx, dz - sz) < 30
               for sx, sz in settlements):
            continue
        if mx0 - 10 <= dx <= mx0 + 70 + 10 and \
                mz0 - 10 <= dz <= mz0 + 70 + 10:
            continue
        return dx, dz
    raise AssertionError(f"fallback gate floor={floor} q={q}")


COLORS = [  # per theme ground colour
    (0x6E, 0x9E, 0x52), (0x7F, 0xA8, 0x5C), (0x4E, 0x7A, 0x3E),
    (0x5E, 0x9E, 0x8E), (0x8A, 0x8A, 0x82), (0x7A, 0x7A, 0x7A),
    (0x7E, 0xB8, 0x5E), (0x5E, 0x7A, 0x46), (0xC8, 0x7A, 0x4E),
    (0x3A, 0x3A, 0x40),
]
QNAME = ["北東", "北西", "南東", "南西"]

W, H = 1500, 1040
img = Image.new("RGB", (W, H), (0x8E, 0xC8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
mid = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 20)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 16)
tiny = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 14)

d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "アインクラッド 区画ごとの転移門（fix257・まず1〜10層）",
       font=font, fill="white")
d.text((W - 560, 20), "赤丸=転移門／周り20ブロック圏内／他はダンジョン",
       font=small, fill=(0xB8, 0xDC, 0xF2))

cols, rows = 5, 2
pw, ph = (W - 48) // cols, 440
for floor in range(1, 11):
    themes = quadrant_themes(floor)
    unified = len(set(themes)) == 1
    i = floor - 1
    x0 = 24 + (i % cols) * pw
    y0 = 84 + (i // cols) * (ph + 16)
    d.rectangle([x0, y0, x0 + pw - 12, y0 + ph], fill=(255, 255, 255, 240),
                outline=(0x22, 0x22, 0x22), width=2)
    d.text((x0 + 14, y0 + 10), f"第{floor}層", font=mid, fill=(0x14, 0x2A, 0x3A))
    d.text((x0 + 90, y0 + 14),
           "全区画 " + NAMES[themes[0]] if unified else "区画ごとに別テーマ",
           font=small, fill=(0x66, 0x66, 0x66))
    cx, cy, r = x0 + (pw - 12) // 2, y0 + 215, 128
    scale = r / 160.0
    # quadrant discs (clip by drawing pie slices)
    for q in range(4):
        sx, sz = SIGNS[q]
        start = {0: -90, 1: 180, 2: 0, 3: 90}[q]
        d.pieslice([cx - r, cy - r, cx + r, cy + r], start, start + 90,
                   fill=COLORS[themes[q]], outline=(0x33, 0x33, 0x33))
    d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=(0x33, 0x33, 0x33), width=3)
    d.line([cx - r, cy, cx + r, cy], fill=(0x44, 0x44, 0x44), width=3)
    d.line([cx, cy - r, cx, cy + r], fill=(0x44, 0x44, 0x44), width=3)
    # centre town
    tr = int(28 * scale)
    d.ellipse([cx - tr, cy - tr, cx + tr, cy + tr], fill=(0xE8, 0xE2, 0xD2),
              outline=(0x88, 0x88, 0x88), width=2)
    d.text((cx - 16, cy - 9), "町・門", font=tiny, fill=(0x44, 0x44, 0x44))
    # gates + 20-block safe circles
    for q in range(4):
        dx, dz = gate_offset(floor, q)
        gx, gy = cx + dx * scale, cy + dz * scale
        sr = 20 * scale
        d.ellipse([gx - sr, gy - sr, gx + sr, gy + sr],
                  fill=(255, 255, 255, 90), outline=(0xC8, 0x1E, 0x1E), width=2)
        d.ellipse([gx - 6, gy - 6, gx + 6, gy + 6], fill=(0xE8, 0x1E, 0x1E),
                  outline="white", width=2)
    # theme labels per quadrant
    ly = y0 + ph - 92
    for q in range(4):
        d.rectangle([x0 + 14, ly + q * 21, x0 + 28, ly + q * 21 + 14],
                    fill=COLORS[themes[q]], outline=(0x55, 0x55, 0x55))
        d.text((x0 + 34, ly + q * 21 - 2), f"{QNAME[q]} {NAMES[themes[q]]}",
               font=tiny, fill=(0x14, 0x2A, 0x3A))

out = ROOT / "preview_fix257_quadrant_gates.png"
img.save(out)
print(out)
for floor in range(1, 11):
    print(floor, [NAMES[t] for t in quadrant_themes(floor)],
          [gate_offset(floor, q) for q in range(4)])
