#!/usr/bin/env python3
"""fix355: gun skin atlases + per-gun skin models + overrides.

Every gun _3d model maps its faces into 4 UV quadrants of a
16x16 palette texture. A skin atlas keeps that layout (64x64,
32px quadrants for pattern detail) so one shared atlas per
skin recolours every gun: each quadrant gets the skin pattern
at a different shade so body / grip / magazine / barrel parts
stay distinguishable. Per-gun skin models inherit the gun's
_3d model and only swap the texture; base models gain
held+skin overrides. Idempotent.
"""
import json
import math
import os
import random

ROOT = os.path.join(os.path.dirname(__file__), "..")
MODELS = os.path.join(ROOT, "src/main/resources/assets/saomod/models/item")
SKIN_TEX = os.path.join(
    ROOT, "src/main/resources/assets/saomod/textures/item/skin")

# skin id -> (palette [(r,g,b), ...] dark..light, pattern kind)
SKINS = {
    "camo": ([(38, 48, 32), (62, 78, 46), (92, 108, 64),
              (122, 134, 88), (52, 44, 34)], "camo"),
    "desert": ([(140, 108, 66), (178, 142, 92), (208, 172, 120),
                (232, 204, 152), (116, 88, 56)], "camo"),
    "arctic": ([(150, 166, 178), (196, 208, 216), (228, 236, 242),
                (250, 252, 254), (110, 128, 142)], "camo"),
    "pink": ([(196, 84, 130), (232, 122, 166), (248, 158, 192),
              (255, 205, 226), (255, 240, 248)], "dots"),
    "gold": ([(140, 98, 18), (196, 148, 38), (232, 186, 74),
              (255, 224, 130), (255, 246, 200)], "sparkle"),
    "cyber": ([(18, 24, 32), (32, 42, 54), (46, 60, 76),
               (64, 82, 100), (53, 182, 242)], "circuit"),
    # fix360 rare skins: fantasy / intimidating originals
    # (reference images for mood only, patterns drawn here).
    "abyss": ([(26, 10, 48), (74, 28, 122), (122, 58, 180),
               (196, 200, 214), (64, 224, 255)], "ornate"),
    "crystal": ([(10, 32, 96), (28, 84, 190), (92, 170, 255),
                 (235, 248, 255), (160, 230, 255)], "crystal"),
    "argent": ([(52, 58, 70), (128, 138, 154), (206, 214, 226),
                (255, 232, 170), (212, 164, 52)], "filigree"),
    "champion": ([(30, 26, 24), (150, 32, 28), (232, 228, 220),
                  (255, 214, 110), (255, 72, 40)], "flame"),
    "rogue": ([(8, 8, 12), (24, 24, 32), (48, 50, 60),
               (120, 128, 140), (255, 36, 36)], "rogue"),
}
# Quadrant shade factors (TL, TR, BL, BR) keep parts distinct.
QUAD_SHADE = [1.0, 0.82, 0.68, 1.12]


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def atlas(skin_id, palette, kind):
    from PIL import Image, ImageDraw
    rng = random.Random("fix355-" + skin_id)
    img = Image.new("RGB", (64, 64))
    px = img.load()
    for q in range(4):
        ox, oy = (q % 2) * 32, (q // 2) * 32
        f = QUAD_SHADE[q]
        # Vertical gradient through the palette (light top).
        for y in range(32):
            t = y / 31.0
            pos = t * (len(palette) - 2)
            i = min(len(palette) - 3, int(pos))
            frac = pos - i
            base = tuple(
                int(palette[i + 1][c] * (1 - frac)
                    + palette[i][c] * frac) for c in range(3))
            for x in range(32):
                px[ox + x, oy + y] = shade(base, f)
        d = ImageDraw.Draw(img)
        if kind == "camo":
            for _ in range(26):
                c = shade(rng.choice(palette), f)
                cx, cy = ox + rng.randrange(32), oy + rng.randrange(32)
                r = rng.randrange(3, 9)
                pts = [(cx + r * math.cos(a) * rng.uniform(0.5, 1.3),
                        cy + r * math.sin(a) * rng.uniform(0.4, 0.9))
                       for a in [i * math.pi / 4 for i in range(8)]]
                d.polygon(pts, fill=c)
        elif kind == "dots":
            for _ in range(30):
                c = shade(rng.choice(palette[3:]), f)
                cx, cy = ox + rng.randrange(32), oy + rng.randrange(32)
                r = rng.choice([1, 1, 2])
                d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=c)
        elif kind == "sparkle":
            for _ in range(46):
                c = shade(rng.choice(palette[3:]), f)
                cx, cy = ox + rng.randrange(32), oy + rng.randrange(32)
                d.point((cx, cy), fill=c)
                if rng.random() < 0.4:
                    d.line([cx - 2, cy, cx + 2, cy], fill=c)
                    d.line([cx, cy - 2, cx, cy + 2], fill=c)
        elif kind == "circuit":
            glow = shade(palette[4], f)
            for _ in range(9):
                x, y = ox + rng.randrange(32), oy + rng.randrange(32)
                for _ in range(rng.randrange(2, 5)):
                    nx = max(ox, min(ox + 31, x + rng.choice(
                        [-9, -6, 6, 9])))
                    d.line([x, y, nx, y], fill=glow, width=1)
                    x = nx
                    ny = max(oy, min(oy + 31, y + rng.choice(
                        [-8, -5, 5, 8])))
                    d.line([x, y, x, ny], fill=glow, width=1)
                    y = ny
                d.ellipse([x - 1, y - 1, x + 1, y + 1], fill=glow)
        elif kind in ("ornate", "crystal", "filigree",
                      "flame", "rogue"):
            accent = shade(palette[4], f)
            light = shade(palette[3], f)
            # Diagonal sheen band across the quadrant.
            for i in range(32):
                for j in range(32):
                    if 10 <= i + j <= 15 or 40 <= i + j <= 43:
                        px[ox + i, oy + j] = shade(
                            px[ox + i, oy + j], 1.35)
            if kind == "ornate":
                # Silver filigree arcs + cyan gem dots.
                for _ in range(7):
                    cx, cy = ox + rng.randrange(32), oy + rng.randrange(32)
                    r = rng.randrange(4, 10)
                    d.arc([cx - r, cy - r, cx + r, cy + r],
                          rng.randrange(360), rng.randrange(360),
                          fill=light, width=1)
                for _ in range(6):
                    cx, cy = ox + rng.randrange(32), oy + rng.randrange(32)
                    d.ellipse([cx - 1, cy - 1, cx + 1, cy + 1],
                              fill=accent)
                    d.point((cx, cy), fill=(255, 255, 255))
            elif kind == "crystal":
                # Facet triangles + white sparkles.
                for _ in range(12):
                    cx, cy = ox + rng.randrange(32), oy + rng.randrange(32)
                    r = rng.randrange(3, 8)
                    pts = [(cx + r * math.cos(a), cy + r * math.sin(a))
                           for a in (rng.uniform(0, 6.28),
                                     rng.uniform(0, 6.28),
                                     rng.uniform(0, 6.28))]
                    d.polygon(pts, fill=shade(rng.choice(palette[1:4]), f))
                    d.line(pts + [pts[0]], fill=light)
                for _ in range(16):
                    cx, cy = ox + rng.randrange(32), oy + rng.randrange(32)
                    d.point((cx, cy), fill=(255, 255, 255))
            elif kind == "filigree":
                # Gold scroll curves on silver.
                for _ in range(8):
                    x0, y0 = ox + rng.randrange(24), oy + rng.randrange(32)
                    pts = [(x0 + t, y0 + int(4 * math.sin(t / 3.0)))
                           for t in range(12)]
                    d.line(pts, fill=accent, width=1)
                    d.ellipse([pts[-1][0] - 1, pts[-1][1] - 1,
                               pts[-1][0] + 1, pts[-1][1] + 1],
                              fill=light)
            elif kind == "flame":
                # Red flame streaks + gold trim lines.
                for _ in range(9):
                    x0, y0 = ox + rng.randrange(20), oy + rng.randrange(32)
                    pts = [(x0 + t, y0 + int(3 * math.sin(t / 2.5)))
                           for t in range(rng.randrange(8, 14))]
                    d.line(pts, fill=accent, width=2)
                    d.line([(x, y - 2) for x, y in pts],
                           fill=light, width=1)
            else:  # rogue: black body, glowing red lines
                for _ in range(6):
                    y0 = oy + rng.randrange(32)
                    d.line([ox, y0, ox + 31, y0], fill=accent, width=1)
                    d.line([ox, y0 + 1, ox + 31, y0 + 1],
                           fill=shade(accent, 0.45), width=1)
                for _ in range(8):
                    cx, cy = ox + rng.randrange(32), oy + rng.randrange(32)
                    d.rectangle([cx, cy, cx + 3, cy + 1], fill=light)
    return img


def main():
    os.makedirs(SKIN_TEX, exist_ok=True)
    for skin_id, (palette, kind) in SKINS.items():
        atlas(skin_id, palette, kind).save(
            os.path.join(SKIN_TEX, skin_id + ".png"))

    guns = sorted(f[:-8] for f in os.listdir(MODELS)
                  if f.endswith("_3d.json")
                  and "_3d_" not in f)
    assert len(guns) == 67, len(guns)
    skin_ids = list(SKINS)
    for gun in guns:
        for idx, skin_id in enumerate(skin_ids, start=1):
            model = {
                "parent": f"saomod:item/{gun}_3d",
                "textures": {
                    "all": f"saomod:item/skin/{skin_id}",
                    "particle": f"saomod:item/skin/{skin_id}",
                },
            }
            with open(os.path.join(
                    MODELS, f"{gun}_3d_{skin_id}.json"), "w") as fh:
                json.dump(model, fh, indent=2)
                fh.write("\n")
        # Base model: held override, then held+skin overrides
        # (later overrides win in vanilla model resolution).
        path = os.path.join(MODELS, gun + ".json")
        with open(path) as fh:
            base = json.load(fh)
        overrides = [{
            "predicate": {"saomod:held": 1},
            "model": f"saomod:item/{gun}_3d",
        }]
        for idx, skin_id in enumerate(skin_ids, start=1):
            overrides.append({
                "predicate": {"saomod:held": 1,
                              "saomod:skin": idx},
                "model": f"saomod:item/{gun}_3d_{skin_id}",
            })
        base["overrides"] = overrides
        with open(path, "w") as fh:
            json.dump(base, fh, indent=2)
            fh.write("\n")
    print(f"skins {len(skin_ids)} guns {len(guns)} "
          f"models {len(guns) * len(skin_ids)}")


if __name__ == "__main__":
    main()
