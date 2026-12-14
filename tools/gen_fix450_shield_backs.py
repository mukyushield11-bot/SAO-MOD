#!/usr/bin/env python3
"""fix450/451: 盾の正面(敵側=既存)/裏面(自分側=新規)分離.

既存テクスチャはすべて敵から見た正面としてそのまま残し、裏面
(<name>_back.png) を新規作成する。裏面は正面と同一シルエット
(alpha完全一致)で、内張り・縁・中央把手・腕ベルト・リベットを描く。
モデルは south面=#all(正面) / north面=#back(裏面) に分離する。
丸盾6種は held モデルを新設し、インベントリアイコンは現行のまま。
リベレイター/勇者(バニラ盾も同じモデル使用)は held/blocking の
north面だけを裏面に差し替える。冪等。
"""
import json
import math
import pathlib

from PIL import Image, ImageChops, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"

# name -> (front texture, back texture, palette)
# palette: base, panel, rim, accent
SHIELDS = {
    "wooden_round_shield": ("wooden_round_shield", "wooden_round_shield_back",
        ((208, 144, 80), (144, 112, 48), (80, 48, 16), (240, 176, 112))),
    "stone_round_shield": ("stone_round_shield", "stone_round_shield_back",
        ((144, 144, 144), (80, 80, 80), (48, 48, 48), (176, 176, 176))),
    "iron_round_shield": ("iron_round_shield", "iron_round_shield_back",
        ((208, 208, 208), (144, 144, 144), (80, 80, 80), (240, 240, 240))),
    "golden_round_shield": ("golden_round_shield", "golden_round_shield_back",
        ((240, 176, 16), (208, 112, 16), (144, 80, 16), (240, 208, 80))),
    "diamond_round_shield": ("diamond_round_shield", "diamond_round_shield_back",
        ((48, 208, 176), (16, 144, 144), (16, 80, 80), (112, 240, 240))),
    "netherite_round_shield": ("netherite_round_shield", "netherite_round_shield_back",
        ((112, 80, 112), (80, 48, 80), (48, 16, 48), (144, 112, 144))),
    "liberator_shield": ("liberator_shield_held", "liberator_shield_held_back",
        ((208, 208, 208), (176, 176, 176), (144, 144, 144), (176, 48, 80))),
    "otherworld_hero_shield": ("otherworld_hero_shield_held",
        "otherworld_hero_shield_held_back",
        ((208, 208, 208), (176, 176, 176), (144, 144, 144), (80, 176, 112))),
}
ROUND = [k for k in SHIELDS if k.endswith("_round_shield")]


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


def make_back(front_name, palette):
    front = Image.open(TEX / f"{front_name}.png").convert("RGBA")
    w, h = front.size
    alpha = front.getchannel("A")
    base, panel, rim, accent = palette
    s = max(1, w // 64)          # 64->1 (drawn at 4x), 1024->16
    ss = 4 if w <= 64 else 1     # supersample small textures
    W, H = w * ss, h * ss
    u = W / 64.0                 # design unit (64-grid)

    img = Image.new("RGBA", (W, H), base + (255,))
    d = ImageDraw.Draw(img, "RGBA")
    # vertical panel shading: darker at the edges, light centre-left
    strip = Image.new("RGBA", (64, 1))
    for x in range(64):
        t = abs(x / 64 - 0.42) * 2
        strip.putpixel((x, 0), shade(base, 1.08 - 0.30 * t) + (255,))
    img.paste(strip.resize((W, H)), (0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    # wood grain streaks (vanilla shield back boards)
    for i in range(28):
        gx = (i * 37 % 64) * u
        gy = (i * 23 % 40) * u
        d.line([(gx, gy), (gx + 0.4 * u, gy + 18 * u)],
               fill=shade(panel, 0.82) + (110,), width=max(1, int(0.45 * u)))
    # panel seams (vertical boards / plates)
    for gx in (16, 32, 48):
        x = gx * u
        d.line([(x, 0), (x, H)], fill=shade(panel, 0.72) + (255,),
               width=max(1, int(0.7 * u)))
        d.line([(x + 0.7 * u, 0), (x + 0.7 * u, H)],
               fill=shade(base, 1.18) + (160,), width=max(1, int(0.5 * u)))

    cx, cy = W / 2, H / 2
    # forearm strap: vertical leather band left of centre
    strap_x = cx - 13 * u
    d.rounded_rectangle([strap_x - 2.6 * u, cy - 15 * u,
                         strap_x + 2.6 * u, cy + 15 * u],
                        radius=2.6 * u, fill=shade(rim, 0.9) + (255,),
                        outline=shade(rim, 0.55) + (255,), width=max(1, int(0.8 * u)))
    d.rounded_rectangle([strap_x - 1.4 * u, cy - 13.5 * u,
                         strap_x + 1.4 * u, cy + 13.5 * u],
                        radius=1.4 * u, fill=panel + (255,))
    for gy in (-10, -5, 0, 5, 10):  # strap stitching
        d.line([(strap_x - 1.4 * u, cy + gy * u),
                (strap_x + 1.4 * u, cy + gy * u)],
               fill=shade(rim, 0.7) + (255,), width=max(1, int(0.6 * u)))
    # central boss plate behind the grip
    r = 10.5 * u
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=panel + (255,),
              outline=shade(rim, 0.8) + (255,), width=max(1, int(1.0 * u)))
    r2 = 8.2 * u
    d.ellipse([cx - r2, cy - r2, cx + r2, cy + r2],
              fill=shade(panel, 1.10) + (255,),
              outline=shade(rim, 0.9) + (255,), width=max(1, int(0.7 * u)))
    # grip mounts
    for gx in (-6.5, 6.5):
        d.rounded_rectangle([cx + (gx - 1.8) * u, cy - 3.4 * u,
                             cx + (gx + 1.8) * u, cy + 3.4 * u],
                            radius=1.2 * u, fill=rim + (255,),
                            outline=shade(rim, 0.65) + (255,),
                            width=max(1, int(0.7 * u)))
    # horizontal grip bar (leather wrapped, accent end caps)
    d.rounded_rectangle([cx - 8.5 * u, cy - 2.1 * u,
                         cx + 8.5 * u, cy + 2.1 * u],
                        radius=2.1 * u, fill=shade(panel, 0.85) + (255,),
                        outline=shade(rim, 0.6) + (255,), width=max(1, int(0.8 * u)))
    d.rounded_rectangle([cx - 8.5 * u, cy - 2.1 * u,
                         cx + 8.5 * u, cy - 0.4 * u],
                        radius=1.6 * u, fill=shade(base, 1.05) + (255,))
    for gx in range(-7, 8, 2):  # wrap grooves
        d.line([(cx + gx * u, cy - 1.9 * u), (cx + gx * u, cy + 1.9 * u)],
               fill=shade(rim, 0.65) + (200,), width=max(1, int(0.55 * u)))
    for gx in (-8.5, 8.5):
        d.ellipse([cx + (gx - 1.5) * u, cy - 1.5 * u,
                   cx + (gx + 1.5) * u, cy + 1.5 * u],
                  fill=accent + (255,), outline=shade(accent, 0.6) + (255,),
                  width=max(1, int(0.6 * u)))

    if ss > 1:
        img = img.resize((w, h), Image.LANCZOS)
    # rim band: silhouette edge, from alpha erosion
    erode = max(2, w // 32)
    def eroded(a, r):
        out = a
        for dx, dy in ((r,0),(-r,0),(0,r),(0,-r),
                       (r,r),(r,-r),(-r,r),(-r,-r)):
            sh = Image.new("L", a.size, 0)
            sh.paste(a, (dx, dy))
            out = ImageChops.darker(out, sh)
        return out
    inner = eroded(alpha, erode)
    rim_img = Image.new("RGBA", (w, h), rim + (255,))
    rim_mask = Image.composite(alpha, Image.new("L", (w, h), 0),
                               alpha.point(lambda a: 255 if a > 0 else 0))
    rim_band = Image.new("L", (w, h), 0)
    rim_band.paste(alpha, (0, 0))
    rim_band = Image.composite(rim_band, Image.new("L", (w, h), 0),
                               inner.point(lambda a: 0 if a > 0 else 255))
    img.paste(rim_img, (0, 0), rim_band)
    # inner rim highlight line
    inner2 = eroded(alpha, erode * 2)
    line_band = Image.composite(inner, Image.new("L", (w, h), 0),
                                inner2.point(lambda a: 0 if a > 0 else 255))
    img.paste(Image.new("RGBA", (w, h), shade(rim, 1.35) + (255,)),
              (0, 0), line_band)
    # rivets around the rim (only where the silhouette is solid)
    d = ImageDraw.Draw(img, "RGBA")
    bbox = alpha.getbbox()
    bcx, bcy = (bbox[0] + bbox[2]) / 2, (bbox[1] + bbox[3]) / 2
    rx, ry = (bbox[2] - bbox[0]) / 2 * 0.88, (bbox[3] - bbox[1]) / 2 * 0.88
    rivet_r = max(1.2, w / 64 * 1.1)
    for i in range(12):
        a = i / 12 * 2 * math.pi
        x, y = bcx + rx * math.cos(a), bcy + ry * math.sin(a)
        if alpha.getpixel((int(x), int(y))) < 200:
            continue
        d.ellipse([x - rivet_r, y - rivet_r, x + rivet_r, y + rivet_r],
                  fill=shade(rim, 1.45) + (255,),
                  outline=shade(rim, 0.6) + (255,))
    img.putalpha(alpha)  # silhouette identical to the front
    return img


def held_model(name, front, back, display):
    """Two-face slab: south=front (enemy side), north=back (holder side),
    plus a segmented rim edge for the round shields."""
    elements = [
        {"from": [0, 0, 8.14], "to": [16, 16, 8.16],
         "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#all"}}},
        {"from": [0, 0, 7.84], "to": [16, 16, 7.86],
         "faces": {"north": {"uv": [16, 0, 0, 16], "texture": "#back"}}},
    ]
    # rim edge: 32 chord segments around the circle (bbox 3..62 of 64)
    r = 7.375
    chord = 2 * r * math.sin(math.pi / 32)
    for i in range(32):
        elements.append({
            "from": [round(8 - chord / 2, 3), round(8 + r - 0.16, 3), 7.85],
            "to": [round(8 + chord / 2, 3), round(8 + r + 0.16, 3), 8.15],
            "rotation": {"origin": [8, 8, 8], "axis": "z",
                         "angle": round(i * 11.25, 2)},
            "faces": {f: {"uv": [7.9, 0.7, 8.1, 0.9], "texture": "#all"}
                      for f in ("north", "south", "west", "east", "up", "down")},
        })
    return {"textures": {"all": f"saomod:item/{front}",
                         "back": f"saomod:item/{back}",
                         "particle": f"saomod:item/{front}"},
            "elements": elements, "display": display}


def main():
    for name, (front, back, palette) in SHIELDS.items():
        img = make_back(front, palette)
        img.save(TEX / f"{back}.png")
        front_alpha = Image.open(TEX / f"{front}.png").convert("RGBA") \
            .getchannel("A")
        assert img.getchannel("A").tobytes() == front_alpha.tobytes(), name

    # round shields: new held / held_blocking models, base icon unchanged,
    # overrides held -> held model, held+blocking -> blocking held model
    for name in ROUND:
        front, back, _ = SHIELDS[name]
        base = json.loads((MODELS / f"{name}.json").read_text())
        blocking = json.loads((MODELS / f"{name}_blocking.json").read_text())
        (MODELS / f"{name}_held.json").write_text(json.dumps(
            held_model(name, front, back, base["display"]), indent=2) + "\n")
        (MODELS / f"{name}_held_blocking.json").write_text(json.dumps(
            held_model(name, front, back, blocking["display"]), indent=2) + "\n")
        base["overrides"] = [
            {"predicate": {"saomod:held": 1},
             "model": f"saomod:item/{name}_held"},
            {"predicate": {"saomod:held": 1, "minecraft:blocking": 1},
             "model": f"saomod:item/{name}_held_blocking"},
        ]
        (MODELS / f"{name}.json").write_text(
            json.dumps(base, indent=2) + "\n")

    # liberator / hero (vanilla shield shares liberator models):
    # north face of held + blocking becomes the back texture
    for name in ("liberator_shield", "otherworld_hero_shield"):
        front, back, _ = SHIELDS[name]
        for suffix in ("_held", "_blocking"):
            p = MODELS / f"{name}{suffix}.json"
            model = json.loads(p.read_text())
            model["textures"]["back"] = f"saomod:item/{back}"
            north = [e for e in model["elements"]
                     if set(e["faces"]) == {"north"}]
            assert len(north) == 1, (name, suffix)
            north[0]["faces"]["north"]["texture"] = "#back"
            p.write_text(json.dumps(model, indent=2) + "\n")

    # wiring asserts
    cs = (ROOT / "src/main/java/com/example/saomod/client/ClientSetup.java") \
        .read_text()
    assert "fix450" in cs and "_round_shield" in cs
    for name, (front, back, _) in SHIELDS.items():
        assert (TEX / f"{back}.png").exists(), back

    # preview: front (enemy side, existing) vs back (holder side, new)
    cell, label_h = 220, 34
    img = Image.new("RGB", (cell * 4 + 50, (cell + label_h) * 4 + 90),
                    (22, 24, 32))
    d = ImageDraw.Draw(img)
    try:
        font = ImageFont.truetype(
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 26)
        small = ImageFont.truetype(
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 19)
    except OSError:
        font = small = ImageFont.load_default()
    d.text((25, 18), "fix451 shield front / back (colors matched)", fill=(240, 240, 240),
           font=font)
    d.text((25, 52), "left of each pair = front (enemy side, existing)   "
           "right = back (holder side, new)", fill=(180, 190, 205), font=small)
    names = list(SHIELDS)
    for i, name in enumerate(names):
        front, back, _ = SHIELDS[name]
        col, row = (i % 2) * 2, i // 2
        for j, tex in enumerate((front, back)):
            im = Image.open(TEX / f"{tex}.png").convert("RGBA")
            im.thumbnail((cell - 16, cell - 16), Image.NEAREST
                         if im.width <= 64 else Image.LANCZOS)
            x = 25 + (col + j) * cell + (cell - im.width) // 2
            y = 90 + row * (cell + label_h) + (cell - im.height) // 2
            img.paste(im, (x, y), im)
        d.text((25 + col * cell + 6, 90 + row * (cell + label_h) + cell + 4),
               name, fill=(220, 225, 235), font=small)
    img.save(ROOT / "preview_fix451_shield_backs.png")
    print("ok", len(SHIELDS), "shields")


if __name__ == "__main__":
    main()
