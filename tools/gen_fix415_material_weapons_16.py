#!/usr/bin/env python3
"""fix415: material weapons x41 redrawn as native 16x16 pixel art.

fix410 used smooth 64x64 vector-ish icons; the user asked for 16x16 and
said the textures were misaligned. Every icon is now rasterised directly
on the 16x16 grid (no anti-aliasing, no resampling): diagonal weapons run
exactly along the anti-diagonal from butt (1,14) to tip (14,1), the round
shield is centred on (7.5,7.5), the boomerang is centred horizontally.
Ids / models / recipes / stats are unchanged; only the 41 PNGs change.
Idempotent (same md5 on re-run).
"""
import math
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/saomod"

# prefix, main, light, dark  (same palette as fix410)
MATERIALS = [
    ("wooden", (176, 138, 82), (214, 182, 120), (110, 80, 44)),
    ("stone", (128, 128, 128), (168, 168, 168), (82, 82, 82)),
    ("iron", (216, 216, 216), (248, 248, 248), (140, 140, 146)),
    ("golden", (250, 208, 64), (255, 238, 140), (196, 142, 20)),
    ("diamond", (92, 226, 214), (178, 252, 244), (38, 156, 150)),
    ("netherite", (92, 78, 84), (142, 124, 130), (48, 40, 46)),
]
KINDS = [
    ("spear", range(6)),
    ("scythe", range(6)),
    ("round_shield", range(6)),
    ("dagger", range(6)),
    ("greatsword", range(6)),
    ("boomerang", range(1, 6)),
    ("katana", range(6)),
]
HANDLE = (122, 90, 52)
HANDLE_DARK = (74, 52, 28)
OUTLINE = (26, 22, 20)


def item_id(prefix, kind):
    if prefix == "iron" and kind == "scythe":
        return "vanilla_iron_scythe"
    return f"{prefix}_{kind}"


# --- geometry on the 16x16 grid -------------------------------------------
# A shape is (role, test) where test(x, y) uses pixel centres (x+.5, y+.5).
# Roles: M main, L light, D dark, H handle, h handle-dark.
# Later shapes paint over earlier ones.

def seg(p, q, r):
    def test(x, y):
        px, py = x + 0.5, y + 0.5
        vx, vy = q[0] - p[0], q[1] - p[1]
        t = max(0.0, min(1.0, ((px - p[0]) * vx + (py - p[1]) * vy)
                         / (vx * vx + vy * vy)))
        dx, dy = px - (p[0] + t * vx), py - (p[1] + t * vy)
        return dx * dx + dy * dy <= r * r
    return test


def poly(pts):
    def test(x, y):
        px, py = x + 0.5, y + 0.5
        inside = False
        for i in range(len(pts)):
            x1, y1 = pts[i]
            x2, y2 = pts[(i + 1) % len(pts)]
            if (y1 > py) != (y2 > py):
                if px < (x2 - x1) * (py - y1) / (y2 - y1) + x1:
                    inside = not inside
        return inside
    return test


def disc(cx, cy, r):
    return lambda x, y: (x + 0.5 - cx) ** 2 + (y + 0.5 - cy) ** 2 <= r * r


def ring(cx, cy, r0, r1):
    return lambda x, y: r0 * r0 < (x + 0.5 - cx) ** 2 + (y + 0.5 - cy) ** 2 <= r1 * r1


def shapes(kind):
    if kind == "spear":
        return [
            ("H", seg((1.6, 14.4), (9.2, 6.8), 1.0)),
            ("h", seg((1.6, 14.4), (4.6, 11.4), 0.9)),
            # leaf head, tip on the anti-diagonal at (14,1)
            ("M", poly([(8.2, 7.8), (14.8, 0.8), (14.6, 5.2), (11.4, 8.2)])),
            ("D", disc(9.4, 6.6, 1.15)),          # socket
        ]
    if kind == "scythe":
        blade = [(7.2, 3.6), (10.0, 1.8), (13.0, 2.4), (14.6, 5.8), (13.4, 10.6)]
        radii = [1.45, 1.3, 1.05, 0.72]
        return ([("H", seg((2.2, 14.2), (7.4, 3.6), 1.0)),
                 ("h", seg((2.2, 14.2), (4.4, 9.8), 0.9))]
                + [("M", seg(blade[i], blade[i + 1], radii[i]))
                   for i in range(len(blade) - 1)]
                + [("D", disc(7.4, 3.6, 1.2))])
    if kind == "round_shield":
        s = [("M", disc(8, 8, 7.0)),
             ("D", ring(8, 8, 5.2, 6.2)),
             ("M", disc(8, 8, 5.2))]
        for a in range(0, 360, 45):                # rivets
            s.append(("L", disc(8 + 5.7 * math.cos(math.radians(a)),
                                8 + 5.7 * math.sin(math.radians(a)), 0.75)))
        s += [("D", disc(8, 8, 2.5)), ("L", disc(8, 8, 1.6)),
              ("M", disc(8, 8, 0.8))]
        return s
    if kind == "dagger":
        return [
            ("h", seg((1.8, 14.2), (5.2, 10.8), 0.95)),
            ("D", seg((3.6, 9.2), (6.8, 12.4), 0.8)),      # guard
            ("M", poly([(5.2, 10.4), (11.8, 3.4), (13.6, 2.4),
                        (13.2, 4.8), (8.4, 10.4)])),
            ("D", disc(1.9, 14.1, 1.0)),                    # pommel
        ]
    if kind == "greatsword":
        return [
            ("h", seg((1.6, 14.4), (4.8, 11.2), 0.95)),
            ("D", seg((2.8, 9.0), (7.2, 13.4), 0.85)),      # crossguard
            ("M", poly([(4.2, 10.2), (11.4, 1.8), (14.6, 1.2),
                        (14.2, 4.4), (7.8, 11.8)])),
            ("D", disc(1.7, 14.3, 1.05)),                   # pommel
        ]
    if kind == "boomerang":
        pts = [(2.2, 2.6), (8.0, 10.6), (13.8, 2.6)]
        return ([("M", seg(pts[i], pts[i + 1], 1.55)) for i in range(2)]
                + [("D", disc(2.2, 2.6, 1.0)), ("D", disc(13.8, 2.6, 1.0)),
                   ("D", disc(8.0, 10.4, 1.15)), ("L", disc(8.0, 10.4, 0.6))])
    if kind == "katana":
        blade = [(6.0, 10.0), (8.8, 6.6), (11.6, 3.6), (14.4, 1.2)]
        return ([("M", seg(blade[i], blade[i + 1], 1.15)) for i in range(3)]
                + [("D", disc(5.4, 10.6, 1.25)),             # tsuba
                   ("h", seg((1.8, 14.2), (5.0, 11.0), 0.95)),
                   ("W", seg((2.6, 12.2), (3.8, 13.4), 0.45)),
                   ("W", seg((3.8, 11.0), (5.0, 12.2), 0.45))])
    raise ValueError(kind)


def draw(kind, main, light, dark):
    palette = {"M": main, "L": light, "D": dark,
               "H": HANDLE, "h": HANDLE_DARK, "W": (198, 166, 112)}
    shp = shapes(kind)
    # topmost shape index per pixel
    top = [[-1] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            for i, (_, test) in enumerate(shp):
                if test(x, y):
                    top[y][x] = i
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(16):
        for x in range(16):
            i = top[y][x]
            if i < 0:
                continue
            role = shp[i][0]
            # silhouette outline: any 4-neighbour outside the icon
            edge = any(not (0 <= x + dx < 16 and 0 <= y + dy < 16)
                       or top[y + dy][x + dx] < 0
                       for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if edge and kind in ("greatsword", "boomerang", "round_shield"):
                px[x, y] = OUTLINE + (255,)
            elif edge:
                # thin pixel-art shapes: no black outline (it would eat the
                # blade); light edge top-left, dark edge bottom-right
                variants = {"M": (light, dark), "H": ((150, 112, 66), HANDLE_DARK),
                            "h": (HANDLE, (46, 32, 18)), "D": (dark, OUTLINE),
                            "L": (light, main), "W": ((198, 166, 112), HANDLE_DARK)}
                hi, lo = variants[role]
                missing_ul = top[y - 1][x] < 0 or top[y][x - 1] < 0
                px[x, y] = (hi if missing_ul else lo) + (255,)
            elif role == "M":
                # bevel: light toward top-left, dark toward bottom-right
                up_left = top[y - 1][x] != i or top[y][x - 1] != i
                down_right = top[y + 1][x] != i or top[y][x + 1] != i
                if up_left and not down_right:
                    px[x, y] = light + (255,)
                elif down_right and not up_left:
                    px[x, y] = dark + (255,)
                else:
                    px[x, y] = main + (255,)
            else:
                px[x, y] = palette[role] + (255,)
    return img


def main():
    tex_dir = ASSETS / "textures/item"
    entries = []
    for kind, rng in KINDS:
        for i in rng:
            prefix, main_c, light, dark = MATERIALS[i]
            iid = item_id(prefix, kind)
            img = draw(kind, main_c, light, dark)
            assert img.size == (16, 16)
            img.save(tex_dir / f"{iid}.png")
            entries.append(iid)
    assert len(entries) == 41, len(entries)

    # preview: enlarged nearest-neighbour (exact pixels) + labels
    cell, label_h, scale = 112, 20, 6
    prev = Image.new("RGBA", (6 * cell, 7 * (cell + label_h)), (32, 32, 38, 255))
    d = ImageDraw.Draw(prev)
    font = ImageFont.load_default()
    for r, (kind, rng) in enumerate(KINDS):
        for c in range(6):
            x, y = c * cell, r * (cell + label_h)
            d.rectangle([x + 2, y + 2, x + cell - 3, y + cell - 3],
                        fill=(52, 52, 62, 255), outline=(90, 90, 104, 255))
            if c in rng:
                iid = item_id(MATERIALS[c][0], kind)
                icon = Image.open(tex_dir / f"{iid}.png").resize(
                    (16 * scale, 16 * scale), Image.NEAREST)
                prev.alpha_composite(icon, (x + (cell - 16 * scale) // 2,
                                            y + (cell - 16 * scale) // 2))
                d.text((x + 6, y + cell + 4), iid, fill=(230, 230, 230),
                       font=font)
    prev.save(ROOT / "preview_fix415_material_weapons_16.png")
    print("fix415: 41 weapons redrawn at 16x16")


if __name__ == "__main__":
    main()
