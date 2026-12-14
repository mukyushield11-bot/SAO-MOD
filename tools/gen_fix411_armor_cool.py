#!/usr/bin/env python3
"""fix411: redesign the fix409 8 armor sets as detailed plate armor.

User: armor (not coat-like), cooler, more detailed graphics.
Same item ids / stats; only textures change. Icons 64x64 and worn
layers 128x64 are drawn supersampled (x4 / x2) with segmented plates,
layered pauldrons, rivets, trim piping, central ridges, faulds,
poleyns and sabatons, in each set's colours. Idempotent.
"""
import pathlib
from PIL import Image, ImageDraw

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources/assets/saomod"

# id, main, dark, accent, light, emblem  (same identity colours as fix409)
SETS = [
    ("fuurinkazan",     (168, 38, 42),  (38, 30, 34),   (232, 184, 92),  (226, 214, 196), "flame"),
    ("holy_dragon",     (214, 222, 234),(52, 84, 140),  (92, 156, 232),  (255, 255, 255), "dragon"),
    ("laughing_coffin", (52, 44, 70),   (16, 14, 24),   (150, 84, 196),  (196, 188, 216), "coffin"),
    ("sylph",           (64, 156, 92),  (28, 84, 52),   (188, 232, 150), (232, 248, 220), "leaf"),
    ("salamander",      (196, 64, 36),  (96, 32, 24),   (252, 176, 64),  (255, 226, 170), "flame"),
    ("undine",          (64, 140, 196), (28, 72, 116),  (150, 226, 240), (236, 250, 255), "wave"),
    ("spriggan",        (58, 68, 78),   (20, 24, 30),   (64, 208, 188),  (196, 228, 224), "eye"),
    ("cait_sith",       (216, 132, 56), (110, 66, 32),  (252, 220, 150), (255, 240, 214), "cat"),
]
PARTS = ["helmet", "chestplate", "leggings", "boots"]


def mix(a, b, t):
    return tuple(int(a[i] * (1 - t) + b[i] * t) for i in range(3))


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c) + (255,)


class Pal:
    """Plate-metal palette derived from a set's identity colours."""

    def __init__(self, main, dark, accent, light):
        steel = (150, 158, 170)
        self.plate = mix(main, steel, 0.38)          # tinted plate
        self.plate_hi = mix(self.plate, (255, 255, 255), 0.38)
        self.plate_lo = mix(self.plate, (8, 10, 16), 0.45)
        self.main = main
        self.dark = dark
        self.accent = accent
        self.light = light
        self.outline = mix(dark, (0, 0, 0), 0.45)
        self.leather = (92, 64, 47)


def emblem(d, kind, cx, cy, s, accent, light):
    a, l = accent + (255,), light + (255,)
    if kind == "flame":
        d.polygon([(cx, cy - s), (cx + s * 0.7, cy + s * 0.4), (cx + s * 0.3, cy + s),
                   (cx - s * 0.3, cy + s), (cx - s * 0.7, cy + s * 0.4)], fill=a)
        d.ellipse([cx - s * 0.3, cy, cx + s * 0.3, cy + s * 0.8], fill=l)
    elif kind == "dragon":
        d.polygon([(cx - s, cy + s * 0.6), (cx - s * 0.2, cy - s * 0.2), (cx + s * 0.4, cy - s),
                   (cx + s, cy - s * 0.4), (cx + s * 0.3, cy + s * 0.2), (cx + s * 0.7, cy + s),
                   (cx - s * 0.1, cy + s * 0.6)], fill=a)
    elif kind == "coffin":
        d.polygon([(cx - s * 0.55, cy - s), (cx + s * 0.55, cy - s), (cx + s * 0.8, cy - s * 0.2),
                   (cx + s * 0.45, cy + s), (cx - s * 0.45, cy + s), (cx - s * 0.8, cy - s * 0.2)],
                  outline=a, width=max(2, int(s * 0.28)))
        d.line([cx - s * 0.45, cy - s * 0.1, cx + s * 0.45, cy - s * 0.1], fill=l,
               width=max(2, int(s * 0.22)))
    elif kind == "leaf":
        d.polygon([(cx, cy - s), (cx + s * 0.8, cy), (cx, cy + s), (cx - s * 0.8, cy)], fill=a)
        d.line([cx, cy - s, cx, cy + s], fill=l, width=max(2, int(s * 0.2)))
    elif kind == "wave":
        for i, dy in enumerate((-0.55, 0.0, 0.55)):
            y = cy + dy * s
            pts = [(cx - s + j * s / 4, y + (s * 0.22 if j % 2 else -s * 0.22)) for j in range(9)]
            d.line(pts, fill=a if i != 1 else l, width=max(2, int(s * 0.24)))
    elif kind == "eye":
        d.polygon([(cx - s, cy), (cx, cy - s * 0.7), (cx + s, cy), (cx, cy + s * 0.7)],
                  outline=a, width=max(2, int(s * 0.26)))
        d.ellipse([cx - s * 0.3, cy - s * 0.3, cx + s * 0.3, cy + s * 0.3], fill=l)
    elif kind == "cat":
        d.polygon([(cx - s * 0.8, cy - s * 0.2), (cx - s * 0.85, cy - s), (cx - s * 0.2, cy - s * 0.55)], fill=a)
        d.polygon([(cx + s * 0.8, cy - s * 0.2), (cx + s * 0.85, cy - s), (cx + s * 0.2, cy - s * 0.55)], fill=a)
        d.ellipse([cx - s * 0.75, cy - s * 0.6, cx + s * 0.75, cy + s * 0.8], fill=a)
        d.ellipse([cx - s * 0.42, cy - s * 0.15, cx - s * 0.14, cy + s * 0.2], fill=l)
        d.ellipse([cx + s * 0.14, cy - s * 0.15, cx + s * 0.42, cy + s * 0.2], fill=l)


def plate(d, pts, pal, f=1.0, w=3):
    """Filled plate polygon with outline + top highlight edge."""
    d.polygon(pts, fill=shade(pal.plate, f), outline=shade(pal.outline, 1.0), width=w)
    d.line([pts[0], pts[1]], fill=shade(pal.plate_hi, f), width=max(2, w - 1))


def rivets(d, pts, pal, r=2.2):
    for x, y in pts:
        d.ellipse([x - r, y - r, x + r, y + r], fill=shade(pal.accent, 1.0),
                  outline=shade(pal.outline, 1.0), width=1)


def icon(sid, part, pal, kind):
    SS = 4
    img = Image.new("RGBA", (64 * SS, 64 * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    S = lambda v: v * SS
    P = lambda pts: [(x * SS, y * SS) for x, y in pts]
    o = shade(pal.outline, 1.0)
    if part == "helmet":
        # crest plume / cat ears
        if kind == "cat":
            plate(d, P([(15, 18), (16, 3), (27, 13)]), pal, 1.0, S(1))
            plate(d, P([(49, 18), (48, 3), (37, 13)]), pal, 0.9, S(1))
            d.polygon(P([(17.5, 15), (18, 7), (24, 13)]), fill=shade(pal.accent, 1.0))
            d.polygon(P([(46.5, 15), (46, 7), (40, 13)]), fill=shade(pal.accent, 1.0))
        else:
            for i in range(7):  # plume fan, taller than the dome so it shows
                x = 17 + i * 4.6
                d.polygon(P([(x, 16), (x + 2.3, 1 + abs(i - 3) * 1.8), (x + 4.6, 16)]),
                          fill=shade(pal.accent, 0.98 - abs(i - 3) * 0.1), outline=o, width=S(1))
        # dome with centre ridge
        d.pieslice([S(13), S(8), S(51), S(50)], 180, 360, fill=shade(pal.plate, 1.02), outline=o, width=S(1))
        d.polygon(P([(29, 9), (35, 9), (36, 30), (28, 30)]), fill=shade(pal.plate_hi, 1.0))
        d.arc([S(16), S(11), S(48), S(48)], 195, 345, fill=shade(pal.plate_hi, 1.0), width=S(1))
        # brow plate + emblem
        plate(d, P([(13, 27), (51, 27), (50, 33), (14, 33)]), pal, 0.88, S(1))
        d.line(P([(14, 33), (50, 33)]), fill=shade(pal.accent, 1.0), width=S(1))
        emblem(d, kind, S(32), S(19), S(5.5), pal.accent, pal.light)
        # visor: dark slit + breath holes
        d.polygon(P([(17, 34), (47, 34), (45, 46), (19, 46)]), fill=shade(pal.dark, 0.7), outline=o, width=S(1))
        d.rectangle([S(20), S(36.5), S(44), S(39)], fill=(5, 6, 10, 255))
        d.line(P([(32, 34), (32, 46)]), fill=shade(pal.plate, 0.9), width=S(2))
        for x in (24, 27.5, 36.5, 40):
            for y in (42, 44.5):
                d.ellipse([S(x - 0.8), S(y - 0.8), S(x + 0.8), S(y + 0.8)], fill=(5, 6, 10, 255))
        # cheek guards / gorget lames
        plate(d, P([(13, 33), (19, 34), (19, 50), (14, 54)]), pal, 0.8, S(1))
        plate(d, P([(51, 33), (45, 34), (45, 50), (50, 54)]), pal, 0.72, S(1))
        for i, y in enumerate((50, 54, 58)):
            plate(d, P([(16 - i, y), (48 + i, y), (46 + i, y + 4), (18 - i, y + 4)]),
                  pal, 0.95 - i * 0.12, S(1))
        rivets(d, P([(17, 30), (47, 30), (20, 52), (44, 52)]), pal, S(0.9))
    elif part == "chestplate":
        # layered pauldrons (3 lames each side)
        for side in (-1, 1):
            cx = 32 + side * 19
            for i in range(3):
                y = 10 + i * 6
                wdt = 13 - i * 1.5
                plate(d, P([(cx - wdt, y + 6), (cx - wdt + 3, y), (cx + wdt - 3, y),
                            (cx + wdt, y + 6), (cx + wdt - 4, y + 9), (cx - wdt + 4, y + 9)]),
                      pal, (1.05 - i * 0.13) * (1.0 if side < 0 else 0.88), S(1))
            rivets(d, P([(cx, 13), (cx - side * 7, 19), (cx + side * 7, 19)]), pal, S(0.9))
        # breastplate body
        plate(d, P([(20, 10), (44, 10), (47, 22), (45, 42), (19, 42), (17, 22)]), pal, 1.0, S(1))
        # gorget collar
        d.polygon(P([(24, 8), (40, 8), (38, 14), (26, 14)]), fill=shade(pal.plate_lo, 1.0), outline=o, width=S(1))
        d.line(P([(26, 14), (38, 14)]), fill=shade(pal.accent, 1.0), width=S(1))
        # pectoral plates + central ridge
        d.polygon(P([(21, 16), (31, 15), (31, 30), (23, 33), (19, 24)]), fill=shade(pal.plate, 1.12))
        d.polygon(P([(43, 16), (33, 15), (33, 30), (41, 33), (45, 24)]), fill=shade(pal.plate, 0.92))
        d.polygon(P([(30.4, 14), (33.6, 14), (33.2, 42), (30.8, 42)]), fill=shade(pal.plate_hi, 1.0))
        d.arc([S(20), S(15), S(32), S(34)], 300, 80, fill=shade(pal.plate_lo, 1.0), width=S(1))
        d.arc([S(32), S(15), S(44), S(34)], 100, 240, fill=shade(pal.plate_lo, 1.0), width=S(1))
        # emblem medallion
        d.ellipse([S(26.5), S(18.5), S(37.5), S(29.5)], fill=shade(pal.dark, 1.0),
                  outline=shade(pal.accent, 1.0), width=S(1))
        emblem(d, kind, S(32), S(24), S(4.2), pal.accent, pal.light)
        # abdominal lames
        for i, y in enumerate((34, 38)):
            plate(d, P([(20, y), (44, y), (44.5, y + 4), (19.5, y + 4)]), pal, 0.94 - i * 0.1, S(1))
            d.line(P([(32, y), (32, y + 4)]), fill=shade(pal.plate_lo, 1.0), width=S(1))
        # belt + buckle
        d.rectangle([S(18), S(42), S(46), S(46.5)], fill=shade(pal.leather, 1.0), outline=o, width=S(1))
        d.rectangle([S(28.5), S(41.5), S(35.5), S(47)], fill=shade(pal.accent, 1.0), outline=o, width=S(1))
        d.rectangle([S(30.5), S(43.5), S(33.5), S(45.5)], fill=shade(pal.dark, 1.0))
        # faulds (skirt lames)
        for i, y in enumerate((47, 51, 55)):
            plate(d, P([(18 - i * 1.5, y), (46 + i * 1.5, y), (47 + i * 1.5, y + 4.5),
                        (17 - i * 1.5, y + 4.5)]), pal, 0.9 - i * 0.11, S(1))
            for x in (24, 32, 40):
                d.line(P([(x, y + 0.5), (x, y + 4)]), fill=shade(pal.plate_lo, 1.0), width=S(1))
        rivets(d, P([(22, 18), (42, 18), (21, 40), (43, 40), (20, 57), (44, 57)]), pal, S(0.9))
    elif part == "leggings":
        # fauld waist lames
        for i, y in enumerate((6, 10)):
            plate(d, P([(15 - i, y), (49 + i, y), (50 + i, y + 4.5), (14 - i, y + 4.5)]),
                  pal, 1.0 - i * 0.1, S(1))
        d.rectangle([S(15), S(14.5), S(49), S(18)], fill=shade(pal.leather, 1.0), outline=o, width=S(1))
        d.rectangle([S(29), S(14), S(35), S(18.5)], fill=shade(pal.accent, 1.0), outline=o, width=S(1))
        for side, x in enumerate((16, 34)):
            f = 1.0 if side == 0 else 0.86
            # cuisse (thigh plate) with ridge + fluting
            plate(d, P([(x, 18), (x + 14, 18), (x + 13, 38), (x + 1, 38)]), pal, f, S(1))
            d.polygon(P([(x + 5.8, 19), (x + 8.2, 19), (x + 7.8, 38), (x + 6.2, 38)]),
                      fill=shade(pal.plate_hi, f))
            for dx in (3, 11):
                d.line(P([(x + dx, 20), (x + dx, 37)]), fill=shade(pal.plate_lo, f), width=S(1))
            d.line(P([(x + 1, 27), (x + 13, 27)]), fill=shade(pal.accent, 0.9), width=S(1))
            # poleyn (knee) diamond
            plate(d, P([(x + 7, 36), (x + 13.5, 42), (x + 7, 48), (x + 0.5, 42)]), pal, f * 1.08, S(1))
            d.ellipse([S(x + 5), S(40), S(x + 9), S(44)], fill=shade(pal.accent, 1.0), outline=o, width=S(1))
            # greave (shin) tapering
            plate(d, P([(x + 1.5, 47), (x + 12.5, 47), (x + 11, 61), (x + 3, 61)]), pal, f * 0.94, S(1))
            d.line(P([(x + 7, 48), (x + 7, 60)]), fill=shade(pal.plate_hi, f), width=S(1))
            rivets(d, P([(x + 3, 21), (x + 11, 21), (x + 3.5, 58), (x + 10.5, 58)]), pal, S(0.8))
        emblem(d, kind, S(32), S(8.5), S(3.4), pal.accent, pal.light)
    else:  # boots: sabatons + greaves
        for side, x in enumerate((9, 35)):
            f = 1.0 if side == 0 else 0.86
            # cuff lames
            for i, y in enumerate((6, 10.5)):
                plate(d, P([(x - i, y), (x + 17 + i, y), (x + 16 + i, y + 4.5), (x - 1 + i, y + 4.5)]),
                      pal, f * (1.02 - i * 0.1), S(1))
            # greave front with ridge + fluting
            plate(d, P([(x, 15), (x + 17, 15), (x + 15.5, 42), (x + 1.5, 42)]), pal, f, S(1))
            d.polygon(P([(x + 7.3, 16), (x + 9.7, 16), (x + 9.3, 42), (x + 7.7, 42)]),
                      fill=shade(pal.plate_hi, f))
            for dx in (4, 13):
                d.line(P([(x + dx, 17), (x + dx, 41)]), fill=shade(pal.plate_lo, f), width=S(1))
            # straps + buckles
            for y in (24, 34):
                d.rectangle([S(x), S(y), S(x + 17), S(y + 3)], fill=shade(pal.leather, 1.0), outline=o, width=S(1))
                d.rectangle([S(x + 6.5), S(y - 0.5), S(x + 10.5), S(y + 3.5)],
                            fill=shade(pal.accent, 1.0), outline=o, width=S(1))
            # sabaton: segmented pointed toe
            for i in range(3):
                y = 42 + i * 4.5
                plate(d, P([(x + 1 - i * 0.5, y), (x + 16 + i * 0.5, y),
                            (x + 17.5 + i * 1.2, y + 4.5), (x - 0.5 - i * 1.2, y + 4.5)]),
                      pal, f * (0.96 - i * 0.08), S(1))
            d.polygon(P([(x - 3.5, 55.5), (x + 20.5, 55.5), (x + 22, 59), (x - 5, 59)]),
                      fill=shade(pal.plate_lo, f), outline=o, width=S(1))
            d.rectangle([S(x - 5), S(59), S(x + 22), S(61.5)], fill=shade(pal.dark, 0.8), outline=o, width=S(1))
            rivets(d, P([(x + 3, 18), (x + 14, 18)]), pal, S(0.8))
        emblem(d, kind, S(17.5), S(19.5), S(3.2), pal.accent, pal.light)
    img = img.resize((64, 64), Image.LANCZOS)
    out = RES / f"textures/item/{sid}_{part}.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    img.save(out)
    return out


def worn_layer(sid, pal, kind, layer):
    """128x64 worn plate texture (drawn x2). L1 helmet/torso/arms/boots, L2 leggings."""
    SS = 2
    img = Image.new("RGBA", (128 * SS, 64 * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    S = lambda v: v * SS

    def rect(box, c):
        d.rectangle([S(box[0]), S(box[1]), S(box[2]), S(box[3])], fill=c)

    def face(x, w, y0, y1, f):
        rect([x, y0, x + w - 1, y1], shade(pal.plate, f))
        rect([x, y0, x + w - 1, y0 + 1], shade(pal.plate_hi, f))
        rect([x + w - 2, y0, x + w - 1, y1], shade(pal.plate_lo, f))

    if layer == 1:
        # helmet
        rect([16, 0, 31, 15], shade(pal.plate, 1.1))
        rect([22, 0, 25, 15], shade(pal.accent, 0.95))       # crest ridge on top
        rect([32, 0, 47, 15], shade(pal.dark, 0.9))
        for x, f in ((0, 0.82), (16, 1.0), (32, 0.82), (48, 0.68)):
            face(x, 16, 16, 31, f)
            rect([x, 16, x + 15, 19], shade(pal.plate, f * 1.12))   # brow plate
            rect([x, 20, x + 15, 20], shade(pal.accent, 0.95))
            rect([x, 29, x + 15, 31], shade(pal.plate_lo, f))       # gorget rim
        rect([19, 22, 28, 24], (5, 6, 10, 255))              # visor slit (front)
        rect([23, 22, 24, 28], shade(pal.plate, 0.95))       # nasal guard
        for bx in (20, 26):
            for by in (26, 28):
                rect([bx, by, bx, by], (5, 6, 10, 255))      # breath holes
        emblem(d, kind, S(24), S(17.5), S(3.0), pal.accent, pal.light)
        if kind == "cat":
            d.polygon([(S(17), S(14)), (S(19), S(3)), (S(23), S(12))], fill=shade(pal.plate, 1.0))
            d.polygon([(S(31), S(14)), (S(29), S(3)), (S(25), S(12))], fill=shade(pal.plate, 1.0))
        # torso breastplate
        rect([40, 32, 55, 39], shade(pal.plate, 1.05))
        rect([56, 32, 71, 39], shade(pal.dark, 0.9))
        for x, w, f in ((32, 8, 0.8), (40, 16, 1.0), (56, 8, 0.8), (64, 16, 0.66)):
            face(x, w, 40, 63, f)
            rect([x, 40, x + w - 1, 42], shade(pal.plate_lo, f))    # gorget
            rect([x, 43, x + w - 1, 43], shade(pal.accent, 0.9))
            for y in (52, 55):                                       # abdominal lames
                rect([x, y, x + w - 1, y], shade(pal.plate_lo, f))
                rect([x, y + 1, x + w - 1, y + 1], shade(pal.plate_hi, f * 0.9))
            rect([x, 58, x + w - 1, 60], shade(pal.leather, f))     # belt
            rect([x, 61, x + w - 1, 63], shade(pal.plate, f * 0.85))  # fauld
        # front: pectorals, ridge, medallion, buckle
        d.polygon([(S(41), S(45)), (S(47), S(44)), (S(47), S(51)), (S(42), S(52))],
                  fill=shade(pal.plate, 1.14))
        d.polygon([(S(54), S(45)), (S(48), S(44)), (S(48), S(51)), (S(53), S(52))],
                  fill=shade(pal.plate, 0.92))
        rect([47, 44, 48, 57], shade(pal.plate_hi, 1.0))
        d.ellipse([S(44.5), S(45.5), S(51.5), S(52.5)], fill=shade(pal.dark, 1.0),
                  outline=shade(pal.accent, 1.0), width=S(1))
        emblem(d, kind, S(48), S(49), S(2.6), pal.accent, pal.light)
        rect([46, 58, 49, 60], shade(pal.accent, 1.0))
        emblem(d, kind, S(72), S(49), S(3.2), pal.accent, pal.light)  # back
        rect([71, 44, 72, 57], shade(pal.plate_hi, 0.66))
        # arms: layered pauldrons + vambrace
        rect([88, 32, 95, 39], shade(pal.plate, 1.05))
        rect([96, 32, 103, 39], shade(pal.dark, 0.9))
        for x, f in ((80, 0.8), (88, 1.0), (96, 0.8), (104, 0.66)):
            face(x, 8, 40, 63, f)
            for i, y in enumerate((40, 44, 48)):                     # pauldron lames
                rect([x, y, x + 7, y + 2], shade(pal.plate, f * (1.12 - i * 0.12)))
                rect([x, y + 3, x + 7, y + 3], shade(pal.accent if i == 0 else pal.plate_lo, f))
            rect([x, 55, x + 7, 56], shade(pal.leather, f))         # strap
            rect([x, 60, x + 7, 63], shade(pal.plate_lo, f))        # cuff
        # boots (leg box, bottom rows)
        rect([16, 32, 23, 39], shade(pal.dark, 0.9))
        rect([24, 32, 31, 39], shade(pal.dark, 0.8))
        for x, f in ((8, 0.8), (16, 1.0), (24, 0.8), (32, 0.66)):
            face(x, 8, 40, 63, f)
            rect([x, 40, x + 7, 51], shade(pal.dark, f))            # under legging
            rect([x, 52, x + 7, 54], shade(pal.plate, f * 1.1))     # cuff lame
            rect([x, 55, x + 7, 55], shade(pal.accent, 0.9))
            rect([x + 3, 56, x + 4, 60], shade(pal.plate_hi, f))    # greave ridge
            rect([x, 59, x + 7, 59], shade(pal.leather, f))         # strap
            rect([x, 61, x + 7, 63], shade(pal.dark, 0.75))         # sole
    else:
        # leggings: cuisse + poleyn + greave
        rect([16, 32, 23, 39], shade(pal.plate, 1.05))
        rect([24, 32, 31, 39], shade(pal.dark, 0.9))
        for x, f in ((8, 0.8), (16, 1.0), (24, 0.8), (32, 0.66)):
            face(x, 8, 40, 63, f)
            rect([x, 40, x + 7, 43], shade(pal.plate, f * 1.08))    # fauld lame
            rect([x, 44, x + 7, 44], shade(pal.accent, 0.9))
            rect([x + 3, 45, x + 4, 63], shade(pal.plate_hi, f))    # ridge
            rect([x, 50, x + 7, 50], shade(pal.plate_lo, f))        # fluting line
            d.polygon([(S(x + 4), S(52)), (S(x + 7.5), S(55)), (S(x + 4), S(58)),
                       (S(x + 0.5), S(55))], fill=shade(pal.plate, f * 1.12))  # poleyn
            rect([x + 3, 54, x + 4, 56], shade(pal.accent, 1.0))
            rect([x, 60, x + 7, 61], shade(pal.leather, f))         # strap
    img = img.resize((128, 64), Image.LANCZOS)
    out = RES / f"textures/models/armor/{sid}_layer_{layer}.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    img.save(out)
    return out


def main():
    made = []
    for sid, main_c, dark, accent, light, kind in SETS:
        pal = Pal(main_c, dark, accent, light)
        for layer in (1, 2):
            made.append(worn_layer(sid, pal, kind, layer))
        for part in PARTS:
            made.append(icon(sid, part, pal, kind))
    print(f"{len(made)} files")
    for p in made:
        print(p.relative_to(ROOT))


if __name__ == "__main__":
    main()
