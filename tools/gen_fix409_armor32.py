#!/usr/bin/env python3
"""fix409: 8 armor sets x 4 parts (helmet/chestplate/leggings/boots) = 32.

Original programmatic textures: worn layers 128x64 (vanilla armor UV x2),
item icons 64x64. Idempotent (same md5 on re-run).
Sets: Fuurinkazan / Holy Dragon Alliance / Laughing Coffin (SAO guilds)
and Sylph / Salamander / Undine / Spriggan / Cait Sith (ALO races).
"""
import json
import pathlib
from PIL import Image, ImageDraw

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources/assets/saomod"

# id, main, dark, accent, light, emblem
SETS = [
    ("fuurinkazan",     (168, 38, 42),  (38, 30, 34),   (232, 184, 92),  (226, 214, 196), "flame"),
    ("holy_dragon",     (232, 236, 242),(52, 84, 140),  (92, 156, 232),  (255, 255, 255), "dragon"),
    ("laughing_coffin", (34, 30, 44),   (16, 14, 24),   (150, 84, 196),  (196, 188, 216), "coffin"),
    ("sylph",           (64, 156, 92),  (28, 84, 52),   (188, 232, 150), (232, 248, 220), "leaf"),
    ("salamander",      (196, 64, 36),  (96, 32, 24),   (252, 176, 64),  (255, 226, 170), "flame"),
    ("undine",          (64, 140, 196), (28, 72, 116),  (150, 226, 240), (236, 250, 255), "wave"),
    ("spriggan",        (44, 52, 60),   (20, 24, 30),   (64, 208, 188),  (196, 228, 224), "eye"),
    ("cait_sith",       (216, 132, 56), (110, 66, 32),  (252, 220, 150), (255, 240, 214), "cat"),
]
PARTS = ["helmet", "chestplate", "leggings", "boots"]


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c) + (255,)


def rect(d, box, c):
    d.rectangle(box, fill=c if len(c) == 4 else c + (255,))


def emblem(d, kind, cx, cy, s, accent, light):
    """Small chest/helmet emblem centred at (cx, cy), half-size s."""
    a = accent + (255,)
    l = light + (255,)
    if kind == "flame":
        d.polygon([(cx, cy - s), (cx + s * 0.7, cy + s * 0.4),
                   (cx + s * 0.3, cy + s), (cx - s * 0.3, cy + s),
                   (cx - s * 0.7, cy + s * 0.4)], fill=a)
        d.ellipse([cx - s * 0.3, cy, cx + s * 0.3, cy + s * 0.8], fill=l)
    elif kind == "dragon":
        d.polygon([(cx - s, cy + s * 0.6), (cx - s * 0.2, cy - s * 0.2),
                   (cx + s * 0.4, cy - s), (cx + s, cy - s * 0.4),
                   (cx + s * 0.3, cy + s * 0.2), (cx + s * 0.7, cy + s),
                   (cx - s * 0.1, cy + s * 0.6)], fill=a)
    elif kind == "coffin":
        d.polygon([(cx - s * 0.55, cy - s), (cx + s * 0.55, cy - s),
                   (cx + s * 0.8, cy - s * 0.2), (cx + s * 0.45, cy + s),
                   (cx - s * 0.45, cy + s), (cx - s * 0.8, cy - s * 0.2)],
                  outline=a, width=max(2, int(s * 0.28)))
        d.line([cx - s * 0.45, cy - s * 0.1, cx + s * 0.45, cy - s * 0.1],
               fill=l, width=max(2, int(s * 0.22)))
    elif kind == "leaf":
        d.polygon([(cx, cy - s), (cx + s * 0.8, cy), (cx, cy + s),
                   (cx - s * 0.8, cy)], fill=a)
        d.line([cx, cy - s, cx, cy + s], fill=l, width=max(2, int(s * 0.2)))
    elif kind == "wave":
        for i, dy in enumerate((-0.55, 0.0, 0.55)):
            y = cy + dy * s
            pts = [(cx - s + j * s / 4, y + (s * 0.22 if j % 2 else -s * 0.22))
                   for j in range(9)]
            d.line(pts, fill=a if i != 1 else l, width=max(2, int(s * 0.24)))
    elif kind == "eye":
        d.polygon([(cx - s, cy), (cx, cy - s * 0.7), (cx + s, cy),
                   (cx, cy + s * 0.7)], outline=a, width=max(2, int(s * 0.26)))
        d.ellipse([cx - s * 0.3, cy - s * 0.3, cx + s * 0.3, cy + s * 0.3], fill=l)
    elif kind == "cat":
        d.polygon([(cx - s * 0.8, cy - s * 0.2), (cx - s * 0.85, cy - s),
                   (cx - s * 0.2, cy - s * 0.55)], fill=a)
        d.polygon([(cx + s * 0.8, cy - s * 0.2), (cx + s * 0.85, cy - s),
                   (cx + s * 0.2, cy - s * 0.55)], fill=a)
        d.ellipse([cx - s * 0.75, cy - s * 0.6, cx + s * 0.75, cy + s * 0.8], fill=a)
        d.ellipse([cx - s * 0.42, cy - s * 0.15, cx - s * 0.14, cy + s * 0.2], fill=l)
        d.ellipse([cx + s * 0.14, cy - s * 0.15, cx + s * 0.42, cy + s * 0.2], fill=l)


def worn_layer(sid, main, dark, accent, light, kind, layer):
    """128x64 worn texture. Layer1: helmet+torso+arms+boots. Layer2: leggings."""
    img = Image.new("RGBA", (128, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    M, D, A, L = main, dark, accent, light
    if layer == 1:
        # --- helmet (head box, faces y16-32) ---
        rect(d, [16, 0, 31, 15], shade(M, 1.08))          # top
        rect(d, [32, 0, 47, 15], shade(D, 0.9))           # bottom
        for x, f in ((0, 0.82), (16, 1.0), (32, 0.82), (48, 0.68)):
            rect(d, [x, 16, x + 15, 31], shade(M, f))
            rect(d, [x, 16, x + 15, 19], shade(A, 0.95))  # brow band
            rect(d, [x, 29, x + 15, 31], shade(D, 1.0))   # rim
        # face opening (front x16-31): leave eyes/mouth area dark-trimmed
        rect(d, [18, 21, 29, 28], shade(D, 0.75))
        rect(d, [18, 21, 29, 22], shade(A, 1.0))
        emblem(d, kind, 24, 17.5, 3.2, A, L)
        if kind == "cat":  # cat ears on top face corners
            d.polygon([(17, 14), (19, 4), (23, 12)], fill=shade(M, 1.0))
            d.polygon([(31, 14), (29, 4), (25, 12)], fill=shade(M, 1.0))
        # --- torso (origin 32,32; faces y40-63) ---
        rect(d, [40, 32, 55, 39], shade(M, 1.05))         # top
        rect(d, [56, 32, 71, 39], shade(D, 0.9))          # bottom
        for x, w, f in ((32, 8, 0.8), (40, 16, 1.0), (56, 8, 0.8), (64, 16, 0.66)):
            rect(d, [x, 40, x + w - 1, 63], shade(M, f))
            rect(d, [x, 40, x + w - 1, 43], shade(D, 1.05))   # collar
            rect(d, [x, 58, x + w - 1, 63], shade(D, 1.0))    # hem / belt
            rect(d, [x, 56, x + w - 1, 57], shade(A, 0.9))    # trim line
        # chest plate shaping + emblem (front x40-55)
        d.polygon([(40, 44), (55, 44), (52, 54), (43, 54)], fill=shade(M, 1.14))
        d.line([47.5, 44, 47.5, 56], fill=shade(D, 1.1), width=2)
        emblem(d, kind, 48, 49, 4.6, A, L)
        # back emblem smaller (x64-79)
        emblem(d, kind, 72, 49, 3.6, A, L)
        # --- right arm (origin 80,32; faces y40-63, mirrored for left) ---
        rect(d, [88, 32, 95, 39], shade(M, 1.05))
        rect(d, [96, 32, 103, 39], shade(D, 0.9))
        for x, f in ((80, 0.8), (88, 1.0), (96, 0.8), (104, 0.66)):
            rect(d, [x, 40, x + 7, 63], shade(M, f))
            rect(d, [x, 40, x + 7, 46], shade(D, 1.05))   # pauldron
            rect(d, [x, 46, x + 7, 47], shade(A, 0.95))
            rect(d, [x, 59, x + 7, 63], shade(D, 1.0))    # cuff
        # --- boots (leg box origin 8,32; only bottom rows show) ---
        rect(d, [16, 32, 23, 39], shade(D, 0.9))
        rect(d, [24, 32, 31, 39], shade(D, 0.8))
        for x, f in ((8, 0.8), (16, 1.0), (24, 0.8), (32, 0.66)):
            rect(d, [x, 40, x + 7, 63], shade(D, 1.0))
            rect(d, [x, 52, x + 7, 63], shade(M, f))      # boot shaft
            rect(d, [x, 52, x + 7, 53], shade(A, 0.95))   # boot trim
            rect(d, [x, 61, x + 7, 63], shade(D, 0.75))   # sole
    else:
        # --- leggings (leg box) + waist band on torso region is unused ---
        rect(d, [16, 32, 23, 39], shade(M, 1.05))
        rect(d, [24, 32, 31, 39], shade(D, 0.9))
        for x, f in ((8, 0.8), (16, 1.0), (24, 0.8), (32, 0.66)):
            rect(d, [x, 40, x + 7, 63], shade(M, f))
            rect(d, [x, 40, x + 7, 44], shade(D, 1.05))   # waistband
            rect(d, [x, 44, x + 7, 45], shade(A, 0.9))
            rect(d, [x, 52, x + 7, 55], shade(D, 1.0))    # knee guard
            rect(d, [x + 3, 46, x + 4, 63], shade(A, 0.75))  # side stripe
    out = RES / f"textures/models/armor/{sid}_layer_{layer}.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    img.save(out)
    return out


def icon(sid, part, main, dark, accent, light, kind):
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    M, D, A, L = main, dark, accent, light
    o = shade(D, 0.55)  # outline
    if part == "helmet":
        d.pieslice([12, 6, 52, 52], 180, 360, fill=shade(M, 1.0), outline=o, width=3)
        rect(d, [12, 28, 51, 46], shade(M, 0.92))
        d.rectangle([12, 28, 51, 46], outline=o, width=3)
        rect(d, [12, 24, 51, 29], shade(A, 0.95))         # brow band
        rect(d, [19, 33, 44, 43], shade(D, 0.75))         # face opening
        rect(d, [12, 46, 51, 51], shade(D, 1.0))          # rim
        if kind == "cat":
            d.polygon([(14, 16), (16, 2), (26, 12)], fill=shade(M, 1.0), outline=o)
            d.polygon([(50, 16), (48, 2), (38, 12)], fill=shade(M, 1.0), outline=o)
        emblem(d, kind, 32, 15, 6.5, A, L)
    elif part == "chestplate":
        d.polygon([(22, 8), (42, 8), (50, 16), (46, 52), (18, 52), (14, 16)],
                  fill=shade(M, 1.0), outline=o, width=3)
        d.polygon([(8, 12), (20, 10), (18, 26), (8, 24)], fill=shade(D, 1.1), outline=o, width=2)
        d.polygon([(56, 12), (44, 10), (46, 26), (56, 24)], fill=shade(D, 1.1), outline=o, width=2)
        d.polygon([(22, 14), (42, 14), (44, 38), (20, 38)], fill=shade(M, 1.14))
        rect(d, [18, 46, 45, 51], shade(D, 1.0))
        rect(d, [18, 43, 45, 45], shade(A, 0.9))
        d.line([32, 14, 32, 43], fill=shade(D, 1.1), width=3)
        emblem(d, kind, 32, 27, 9, A, L)
    elif part == "leggings":
        rect(d, [16, 8, 47, 18], shade(D, 1.05))
        d.rectangle([16, 8, 47, 18], outline=o, width=3)
        rect(d, [16, 18, 47, 20], shade(A, 0.9))
        for x in (17, 34):
            d.polygon([(x, 20), (x + 13, 20), (x + 12, 54), (x + 1, 54)],
                      fill=shade(M, 1.0 if x == 17 else 0.85), outline=o, width=3)
            rect(d, [x + 1, 36, x + 12, 41], shade(D, 1.0))   # knee
            rect(d, [x + 5, 21, x + 7, 53], shade(A, 0.7))    # stripe
        emblem(d, kind, 32, 13, 4.2, A, L)
    else:  # boots
        for x, f in ((10, 1.0), (36, 0.85)):
            d.polygon([(x, 10), (x + 16, 10), (x + 16, 44), (x + 20, 50),
                       (x + 20, 56), (x, 56)], fill=shade(M, f), outline=o, width=3)
            rect(d, [x, 10, x + 16, 15], shade(A, 0.95))      # trim
            rect(d, [x, 51, x + 20, 56], shade(D, 0.8))       # sole
            d.line([x + 8, 18, x + 8, 48], fill=shade(D, 1.1), width=2)
        emblem(d, kind, 18, 32, 5, A, L)
    out = RES / f"textures/item/{sid}_{part}.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    img.save(out)
    return out


def main():
    made = []
    for sid, main_c, dark, accent, light, kind in SETS:
        for layer in (1, 2):
            made.append(worn_layer(sid, main_c, dark, accent, light, kind, layer))
        for part in PARTS:
            made.append(icon(sid, part, main_c, dark, accent, light, kind))
            model = {"parent": "minecraft:item/generated",
                     "textures": {"layer0": f"saomod:item/{sid}_{part}"}}
            mp = RES / f"models/item/{sid}_{part}.json"
            mp.parent.mkdir(parents=True, exist_ok=True)
            mp.write_text(json.dumps(model, indent=2) + "\n")
            made.append(mp)
    print(f"{len(made)} files")
    for p in made:
        print(p.relative_to(ROOT))


if __name__ == "__main__":
    main()
