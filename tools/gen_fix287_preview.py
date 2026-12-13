# fix287 preview: quadrant gates + random quadrant themes expanded
# to floors 11-20 (radius 160 like floors 1-10), plus aqua slime
# replacement check. Replicates java.util.Random exactly so the
# themes / gate spots drawn here are the ones the game generates.
from PIL import Image, ImageDraw, ImageFont
import hashlib, io, math, pathlib, re, zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
src = (ROOT / "src/main/java/com/example/saomod/aincrad/Aincrad.java").read_text()
m = re.search(r"BAND_NAMES = \{(.*?)\};", src, re.S)
assert m, "BAND_NAMES missing"
NAMES = re.findall(r'"([^"]+)"', m.group(1))
assert len(NAMES) == 10, NAMES
for token in ["floor >= 1 && floor <= 20",          # quadrantGateFloor
              "return floor <= 20 ? RADIUS * 2 : RADIUS",
              "floor >= 2 && floor <= 20",           # settlements / boss hall
              "floor <= 1 || floor > 20",            # quadrant mob pool
              "QUADRANT_GATE_SAFE_RADIUS = 20",
              "carpets[(floor - 2) % carpets.length]"]:
    assert token in src, token

# --- aqua slime replacement check (fix286/fix287) ---
aqua = ROOT / "src/main/resources/assets/saomod/textures/entity/aqua_slime.png"
aqua_bytes = aqua.read_bytes()
aqua_md5 = hashlib.md5(aqua_bytes).hexdigest()
assert Image.open(io.BytesIO(aqua_bytes)).size == (128, 128)
supplied = ROOT.parent / "user/files/SAOMOD-Slimes28-PNG.zip"
if supplied.exists():
    with zipfile.ZipFile(supplied) as z:
        entry = z.read("assets/saomod/textures/entity/aqua_slime.png")
    assert hashlib.md5(entry).hexdigest() == aqua_md5, "aqua != supplied"
fix286_zip = ROOT.parent / "sao-mod-fix286-textures.zip"
if fix286_zip.exists():
    with zipfile.ZipFile(fix286_zip) as z:
        names = z.namelist()
        assert names == ["src/main/resources/assets/saomod/textures/"
                         "entity/aqua_slime.png"], names
        assert hashlib.md5(z.read(names[0])).hexdigest() == aqua_md5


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


def landmark_spots(floor):
    """Field-quadrant theme landmark spots (fix287 scaled)."""
    roles = quadrant_roles(floor)
    spots = []
    for variant in range(2):
        sign = SIGNS[roles[2 + variant]]
        swap = (floor + variant) % 2 == 0
        spots.append((sign[0] * (54 if swap else 30) * 2,
                      sign[1] * (30 if swap else 54) * 2))
    return spots


def gate_offset(floor, q):
    sign = SIGNS[q]
    roles = quadrant_roles(floor)
    ds, ls = SIGNS[roles[0]], SIGNS[roles[1]]
    arena = (ds[0] * 84, ds[1] * 84)
    feature = (ls[0] * 92, ls[1] * 92)
    settlements = [(ls[0] * 70, ls[1] * 34), (ls[0] * 34, ls[1] * 70)]
    settlements += landmark_spots(floor)  # fix287 avoidance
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
        # gate + 20-block safe circle stays on the radius-160 island
        assert math.hypot(dx, dz) + 20 <= 160
        return dx, dz
    raise AssertionError(f"fallback gate floor={floor} q={q}")


COLORS = [
    (0x6E, 0x9E, 0x52), (0x7F, 0xA8, 0x5C), (0x4E, 0x7A, 0x3E),
    (0x5E, 0x9E, 0x8E), (0x8A, 0x8A, 0x82), (0x7A, 0x7A, 0x7A),
    (0x7E, 0xB8, 0x5E), (0x5E, 0x7A, 0x46), (0xC8, 0x7A, 0x4E),
    (0x3A, 0x3A, 0x40),
]
QNAME = ["北東", "北西", "南東", "南西"]
FLOOR_NOTE = {11: "タフト", 19: "ラーベルグ", 20: "ひだまりの森"}

W, H = 1500, 1180
img = Image.new("RGB", (W, H), (0x8E, 0xC8, 0xE8))
d = ImageDraw.Draw(img, "RGBA")
font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
mid = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 20)
small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 16)
tiny = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 14)

d.rectangle([0, 0, W, 64], fill=(0x22, 0x22, 0x22))
d.text((24, 14), "アインクラッド 11〜20層 区画門・ランダムテーマ（fix287）",
       font=font, fill="white")
d.text((W - 560, 20), "赤丸=転移門／周り20ブロック圏内／他はダンジョン",
       font=small, fill=(0xB8, 0xDC, 0xF2))

cols, rows = 5, 2
pw, ph = (W - 48) // cols, 440
for floor in range(11, 21):
    themes = quadrant_themes(floor)
    unified = len(set(themes)) == 1
    i = floor - 11
    x0 = 24 + (i % cols) * pw
    y0 = 84 + (i // cols) * (ph + 16)
    d.rectangle([x0, y0, x0 + pw - 12, y0 + ph], fill=(255, 255, 255, 240),
                outline=(0x22, 0x22, 0x22), width=2)
    d.text((x0 + 14, y0 + 10), f"第{floor}層", font=mid, fill=(0x14, 0x2A, 0x3A))
    note = FLOOR_NOTE.get(floor, "")
    d.text((x0 + 90, y0 + 14),
           note if note else
           ("全区画 " + NAMES[themes[0]] if unified else "区画ごとに別テーマ"),
           font=small, fill=(0x66, 0x66, 0x66))
    cx, cy, r = x0 + (pw - 12) // 2, y0 + 215, 128
    scale = r / 160.0
    for q in range(4):
        start = {0: -90, 1: 180, 2: 0, 3: 90}[q]
        d.pieslice([cx - r, cy - r, cx + r, cy + r], start, start + 90,
                   fill=COLORS[themes[q]], outline=(0x33, 0x33, 0x33))
    d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=(0x33, 0x33, 0x33), width=3)
    d.line([cx - r, cy, cx + r, cy], fill=(0x44, 0x44, 0x44), width=3)
    d.line([cx, cy - r, cx, cy + r], fill=(0x44, 0x44, 0x44), width=3)
    tr = int(28 * scale)
    d.ellipse([cx - tr, cy - tr, cx + tr, cy + tr], fill=(0xE8, 0xE2, 0xD2),
              outline=(0x88, 0x88, 0x88), width=2)
    d.text((cx - 16, cy - 9), "町・門", font=tiny, fill=(0x44, 0x44, 0x44))
    # dungeon quadrant marker (boss labyrinth)
    roles = quadrant_roles(floor)
    ds = SIGNS[roles[0]]
    ax, ay = cx + ds[0] * 84 * scale, cy + ds[1] * 84 * scale
    d.rectangle([ax - 26, ay - 26, ax + 26, ay + 26],
                outline=(0x22, 0x22, 0x22), width=3)
    d.text((ax - 20, ay - 9), "迷宮", font=tiny, fill=(0x22, 0x22, 0x22))
    for q in range(4):
        dx, dz = gate_offset(floor, q)
        gx, gy = cx + dx * scale, cy + dz * scale
        sr = 20 * scale
        d.ellipse([gx - sr, gy - sr, gx + sr, gy + sr],
                  fill=(255, 255, 255, 90), outline=(0xC8, 0x1E, 0x1E), width=2)
        d.ellipse([gx - 6, gy - 6, gx + 6, gy + 6], fill=(0xE8, 0x1E, 0x1E),
                  outline="white", width=2)
    ly = y0 + ph - 92
    for q in range(4):
        d.rectangle([x0 + 14, ly + q * 21, x0 + 28, ly + q * 21 + 14],
                    fill=COLORS[themes[q]], outline=(0x55, 0x55, 0x55))
        d.text((x0 + 34, ly + q * 21 - 2), f"{QNAME[q]} {NAMES[themes[q]]}",
               font=tiny, fill=(0x14, 0x2A, 0x3A))

# footer: aqua replacement + notes
fy = 84 + 2 * (ph + 16) + 4
d.rectangle([24, fy, W - 24, H - 20], fill=(255, 255, 255, 240),
            outline=(0x22, 0x22, 0x22), width=2)
aqua_img = Image.open(io.BytesIO(aqua_bytes)).convert("RGBA")
aqua_img = aqua_img.resize((110, 110), Image.NEAREST)
d.rectangle([44, fy + 14, 154, fy + 124], fill=(0x2A, 0x3A, 0x44),
            outline=(0x88, 0x88, 0x88))
img.paste(aqua_img, (44, fy + 14), aqua_img)
d.text((170, fy + 16),
       f"アクアスライム置換確認: ローカル新版128×128 md5 {aqua_md5[:12]}…"
       "＝供給ZIPと一致（改変なし）",
       font=small, fill=(0x14, 0x2A, 0x3A))
d.text((170, fy + 44),
       "リポジトリ側は旧版のまま＝fix287 ZIP（1ファイル）アップロードで置換。"
       "11〜20層は半径160・区画門4つ・門20ブロック圏内・外周集落・テーマ別ランドマーク/敵プール。",
       font=small, fill=(0x44, 0x44, 0x44))
d.text((170, fy + 72),
       "生成済みの11〜20層は再生成されない（未訪問層／新規ワールドから反映）。21層以降は従来通り半径80・帯テーマ。",
       font=small, fill=(0x44, 0x44, 0x44))

out = ROOT / "preview_fix287_floors11_20.png"
img.save(out)
print(out)
print("aqua md5", aqua_md5)
for floor in range(11, 21):
    print(floor, [NAMES[t] for t in quadrant_themes(floor)],
          [gate_offset(floor, q) for q in range(4)])
