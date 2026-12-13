#!/usr/bin/env python3
"""fix203 preview: Immortal Object dungeon walls + purple popup.

Mirrors client/ImmortalObjectHud geometry (pointed hexagon,
gloss band, honeycomb ends) over a schematic maze wall.
Idempotent.
"""
import pathlib
from PIL import Image, ImageDraw, ImageFont

W, H = 1280, 720
img = Image.new("RGB", (W, H), (24, 22, 34))
d = ImageDraw.Draw(img, "RGBA")
try:
    jp = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 17)
    jpb = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 23)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 14)
    latin = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 34)
except Exception:
    jp = jpb = small = latin = ImageFont.load_default()

# --- dungeon maze wall backdrop (stone-brick courses) ---
for row in range(9):
    y = 150 + row * 62
    off = 60 if row % 2 else 0
    for col in range(-1, 12):
        x = col * 120 + off
        shade = 96 + ((row * 7 + col * 13) % 5) * 7
        d.rectangle([x + 3, y + 3, x + 117, y + 59],
                    fill=(shade, shade, shade + 8))
        if (row + col) % 7 == 3:  # mossy patch
            d.rectangle([x + 3, y + 34, x + 60, y + 59],
                        fill=(86, 108, 74))
d.rectangle([0, 150, W, H], fill=(10, 8, 20, 90))

d.text((30, 22), "ダンジョンの壁＝破壊不能オブジェクト (fix203)",
       font=jpb, fill=(240, 238, 255))
d.text((30, 58),
       "新ブロック「ダンジョンの壁」10種（石レンガ／苔／ひび／テラコッタ／"
       "プリズマリン等、バニラ質感のまま岩盤級に破壊不能）",
       font=jp, fill=(205, 200, 230))
d.text((30, 84),
       "迷宮の壁・床・屋根・角塔・ボス部屋の壁を差し替え。装飾（旗・ランタン・"
       "チェスト等）と回廊に置いたブロックは壊せる",
       font=jp, fill=(205, 200, 230))
d.text((30, 110),
       "岩盤・エンドポータル等のバニラ破壊不能も同じ扱い。破壊しようとすると"
       "紫の Immortal Object が出る（クリエイティブは編集可）",
       font=jp, fill=(205, 200, 230))


def lerp(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def banner(cx, cy, half_w, half_h):
    # outline pass, then gradient + gloss (mirrors the HUD)
    for outline in (True, False):
        hw = half_w + (4 if outline else 0)
        hh = half_h + (4 if outline else 0)
        for dy in range(-hh, hh + 1):
            inset = abs(dy) * hh // max(1, hh)
            t = (dy + hh) / (2 * hh)
            if outline:
                colour = (91, 33, 182, 255)
            else:
                colour = lerp((179, 102, 255), (139, 61, 255), t)
                if 0.18 < t < 0.46:
                    gloss = 1 - abs(t - 0.32) / 0.14
                    colour = lerp(colour, (201, 154, 255), gloss * 0.55)
                colour = colour + (245,)
            d.line([cx - hw + inset, cy + dy, cx + hw - inset, cy + dy],
                   fill=colour)
    # honeycomb ends
    for dirx in (-1, 1):
        hx0 = cx + dirx * (half_w - 68)
        for cell in [(0, -2), (1, -1), (0, 0), (1, 1), (0, 2),
                     (-1, -1), (-1, 1), (2, 0), (-2, 0)]:
            hx = hx0 + dirx * cell[0] * 26
            hy = cy + cell[1] * 20 + (9 if cell[0] % 2 else 0)
            fade = max(0.0, 0.55 - 0.13 * abs(cell[0]))
            if fade <= 0.05:
                continue
            r = 17
            pts = [(hx - r, hy), (hx - r // 2, hy - r),
                   (hx + r // 2, hy - r), (hx + r, hy),
                   (hx + r // 2, hy + r), (hx - r // 2, hy + r)]
            d.polygon(pts, outline=(109, 40, 217, int(255 * fade)),
                      width=2)
    text = "Immortal Object"
    tw = d.textlength(text, font=latin)
    d.text((cx - tw / 2, cy - 21), text, font=latin,
           fill=(74, 30, 158, 235))


banner(W // 2, 330, 330, 76)

# crosshair under the banner, like in game
cx, cy = W // 2, 500
d.line([cx - 14, cy, cx + 14, cy], fill=(255, 255, 255), width=3)
d.line([cx, cy - 14, cx, cy + 14], fill=(255, 255, 255), width=3)
d.text((30, H - 64),
       "左クリックで殴る／掘ろうとすると表示（長押し中は出続ける、"
       "離して約1.6秒でフェード）。爆発・ピストン・ステイシア地形操作でも壊れない",
       font=small, fill=(220, 216, 240))
d.text((30, H - 38),
       "既存の層は次回訪問時に1回だけ再生成されて新ブロックに置き換わる"
       "（島上の建築は上書き注意）。ZIP不要",
       font=small, fill=(220, 216, 240))

out = pathlib.Path(__file__).resolve().parent.parent / \
    "preview_fix203_immortal_object.png"
img.save(out)
print(out)
