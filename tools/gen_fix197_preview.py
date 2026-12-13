#!/usr/bin/env python3
"""fix197 preview: centre town + per-floor random quadrants, floors 1-10 4x area."""
from PIL import Image, ImageDraw, ImageFont
import math, pathlib

W, H = 1280, 720
img = Image.new("RGB", (W, H), (135, 190, 225))
d = ImageDraw.Draw(img, "RGBA")
try:
    jp = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 17)
    jpb = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 22)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 14)
except Exception:
    jp = jpb = small = ImageFont.load_default()

# Java Random replication (same seed/shuffle as Aincrad.quadrantRoles)
class JR:
    def __init__(self, seed):
        self.s = (seed ^ 0x5DEECE66D) & ((1 << 48) - 1)
    def nxt(self, bits):
        self.s = (self.s * 0x5DEECE66D + 0xB) & ((1 << 48) - 1)
        return self.s >> (48 - bits)
    def next_int(self, n):
        if n & (n - 1) == 0:
            return (n * self.nxt(31)) >> 31
        return self.nxt(31) % n

def roles(floor):
    r = JR(0x51A0C4AD + floor * 104729)
    o = [0, 1, 2, 3]  # NE NW SE SW
    for i in (3, 2, 1):
        j = r.next_int(i + 1)
        o[i], o[j] = o[j], o[i]
    return o  # [dungeon, landmark, field, field]

SIGNS = [(1, -1), (-1, -1), (1, 1), (-1, 1)]
ROLE_STYLE = {
    "dungeon": ((90, 80, 110), "ダンジョン\n(ボス)"),
    "landmark": ((240, 200, 120), "ランドマーク\n+建造物"),
    "field": ((120, 200, 110), "簡単な敵\nフィールド"),
}

d.text((30, 18), "アインクラッド4分割・階層ごとランダム配置 (fix197)", font=jpb, fill=(30, 40, 60))
d.text((30, 50), "中心=町+転移門 / 1〜10層は面積4倍（半径160）、11層〜半径80 / 十字の壁+門の開口、斜め街道",
       font=jp, fill=(40, 55, 75))

for idx, floor in enumerate((1, 2, 3)):
    cx, cy, R = 230 + idx * 410, 400, 185
    o = roles(floor)
    role_of = {o[0]: "dungeon", o[1]: "landmark", o[2]: "field", o[3]: "field"}
    # quadrants as pie slices
    for q in range(4):
        sx, sy = SIGNS[q]
        start = math.degrees(math.atan2(sy, sx)) - 45
        # draw quadrant wedge via pieslice bounds per quadrant
        bounds = {(1, -1): (270, 360), (-1, -1): (180, 270),
                  (1, 1): (0, 90), (-1, 1): (90, 180)}[(sx, sy)]
        d.pieslice([cx - R, cy - R, cx + R, cy + R], bounds[0], bounds[1],
                   fill=ROLE_STYLE[role_of[q]][0], outline=(60, 80, 60), width=2)
        lx, ly = cx + sx * R * 0.55, cy + sy * R * 0.55
        label = ROLE_STYLE[role_of[q]][1]
        for k, line in enumerate(label.split("\n")):
            tw = d.textlength(line, font=small)
            d.text((lx - tw / 2, ly - 16 + k * 18), line, font=small,
                   fill=(35, 35, 45))
        if role_of[q] == "dungeon":
            d.ellipse([lx - 16, ly + 22, lx + 16, ly + 54],
                      outline=(200, 60, 60), width=4)
        if role_of[q] == "landmark":
            for bx, by in ((-26, 26), (8, 34), (-8, 52)):
                d.rectangle([lx + bx, ly + by, lx + bx + 16, ly + by + 13],
                            fill=(180, 90, 60), outline=(90, 50, 30))
    # cross walls (beyond town) with gate gaps
    for sgn in (-1, 1):
        d.line([cx, cy + sgn * 34, cx, cy + sgn * R], fill=(70, 70, 80), width=5)
        d.line([cx + sgn * 34, cy, cx + sgn * R, cy], fill=(70, 70, 80), width=5)
        # diagonal avenues
        for sx, sy in SIGNS:
            d.line([cx + sx * 24, cy + sy * 24, cx + sx * R * 0.62, cy + sy * R * 0.62],
                   fill=(225, 215, 190), width=5)
    # centre town + gate plaza
    d.ellipse([cx - 34, cy - 34, cx + 34, cy + 34], fill=(245, 240, 225),
              outline=(150, 130, 90), width=3)
    d.ellipse([cx - 15, cy - 15, cx + 15, cy + 15], outline=(120, 110, 90), width=2)
    d.rectangle([cx - 6, cy - 10, cx + 6, cy + 6], fill=(80, 180, 230),
                outline=(40, 90, 140), width=2)
    tw = d.textlength("町+転移門", font=small)
    d.text((cx - tw / 2, cy + 38), "町+転移門", font=small, fill=(35, 35, 45))
    title = f"第{floor}層 (半径160)"
    tw = d.textlength(title, font=jpb)
    d.text((cx - tw / 2, cy - R - 42), title, font=jpb, fill=(30, 40, 60))

d.text((30, H - 38),
       "敵は簡単な敵フィールド2区画のみ出現（弱めスケーリング）。町・ダンジョン・ランドマーク区画は安全。",
       font=jp, fill=(40, 55, 75))
out = pathlib.Path(__file__).resolve().parent.parent / "preview_fix197_quadrants.png"
img.save(out)
print(out)
