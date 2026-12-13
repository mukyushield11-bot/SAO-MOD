#!/usr/bin/env python3
"""fix124: katana x8 inventory icons = katana + saya (reference
image-8e5b87e7.png: unsheathed katana on top, sheathed sword / saya
below, reversed). Held textures unchanged, except onimaru_kunitsuna
which is re-coloured to image-86ddb8da.png (blue handle, gold tsuba,
red saya, green flame) in both held and icon.

Icons drawn procedurally at 8x and downscaled to 64px, colours taken
from the fix119 palettes so each sword keeps its identity:
- upper row: handle (wrap colour + samegawa diamonds) left, tsuba,
  curved silver blade to the right with hamon tint
- lower row: saya (lacquer colour per sword, onimaru red) sweeping
  left, tsuba + wrapped handle on the right, sageo cord accent
- onimaru: green flame wisps around both tsuba
"""
import hashlib
import json
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
import gen_fix30 as g  # noqa: E402
import gen_fix106 as g106  # noqa: E402
import gen_fix119 as g119  # noqa: E402
from gen_fix45 import fix42_model  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
SS = 8
W = 64 * SS

# onimaru per image-86ddb8da: blue handle, gold tsuba, green flame
ONIMARU = dict(wrap="24479e", same="d8e2f2", tsuba="a37c22",
               rim="f0d27a", metal="d8b25c", accent="39e6a3",
               tint=(0.98, 1.02, 1.04), hamon="eafff2", style="gunome")
g119.SWORDS["onimaru_kunitsuna"] = ONIMARU

# saya lacquer per sword (onimaru red per reference)
SAYA = {
    "katana": "1c1c22", "dojigiri_yasutsuna": "3a2415",
    "onimaru_kunitsuna": "b0202a", "mikazuki_munechika": "14264a",
    "odenta_mitsuyo": "101014", "juzumaru_tsunetsugu": "123c30",
    "muramasa": "2a0f14", "masamune": "2c3e55",
}
LABELS = g119.LABELS


def C(hexs, a=255):
    return tuple(int(hexs[i:i + 2], 16) for i in (0, 2, 4)) + (a,)


def mix(c1, c2, t):
    return tuple(round(c1[i] + (c2[i] - c1[i]) * t) for i in range(3)) + (255,)


def blade_poly(x0, x1, y, h, curve, flip=False):
    """Curved blade polygon from x0 (base) to x1 (tip)."""
    top, bot = [], []
    for i in range(41):
        t = i / 40
        x = x0 + (x1 - x0) * t
        cy = y - curve * math.sin(t * math.pi * 0.72)
        hh = h * (1 - 0.55 * t ** 3)
        if t > 0.92:
            hh *= max(0.05, (1 - t) / 0.08)
        top.append((x * SS, (cy - hh) * SS))
        bot.append((x * SS, (cy + hh) * SS))
    return top + bot[::-1]


def draw_handle(d, x0, x1, y, pal, flip=False):
    """Wrapped handle between x0..x1 (64-space), centre y."""
    h = 2.7
    d.rounded_rectangle([x0 * SS, (y - h) * SS, x1 * SS, (y + h) * SS],
                        radius=2.4 * SS, fill=C(pal["wrap"]),
                        outline=(10, 10, 14, 255), width=SS // 2)
    # samegawa diamonds
    n = max(3, int((x1 - x0) / 4.2))
    for i in range(n):
        cx = x0 + (i + 0.5) * (x1 - x0) / n
        d.polygon([(cx * SS, (y - 1.35) * SS), ((cx + 1.5) * SS, y * SS),
                   (cx * SS, (y + 1.35) * SS), ((cx - 1.5) * SS, y * SS)],
                  fill=C(pal["same"]))
    # menuki accent
    cx = (x0 + x1) / 2
    d.ellipse([(cx - 1.3) * SS, (y - 1.1) * SS, (cx + 1.3) * SS,
               (y + 1.1) * SS], fill=C(pal["accent"]))
    # kashira cap at outer end
    cap_x = x0 if not flip else x1
    d.rounded_rectangle([(cap_x - 1.6) * SS, (y - h - 0.4) * SS,
                         (cap_x + 1.6) * SS, (y + h + 0.4) * SS],
                        radius=1.2 * SS, fill=C(pal["metal"]),
                        outline=(10, 10, 14, 255), width=SS // 2)


def draw_tsuba(d, x, y, pal, r=5.1):
    d.ellipse([(x - 2.0) * SS, (y - r) * SS, (x + 2.0) * SS, (y + r) * SS],
              fill=C(pal["tsuba"]), outline=C(pal["rim"]), width=SS)
    d.ellipse([(x - 1.0) * SS, (y - r + 1.6) * SS, (x + 1.0) * SS,
               (y + r - 1.6) * SS], outline=C(pal["accent"]), width=SS // 2)


def flame(d, x, y):
    for dx, dy, s in ((-3, -6, 3.2), (2.5, -7, 2.6), (0, 6.5, 2.8),
                      (-4, 4, 2.2), (4, 4.5, 2.0)):
        pts = [((x + dx) * SS, (y + dy - s) * SS),
               ((x + dx + s * 0.62) * SS, (y + dy + s * 0.7) * SS),
               ((x + dx) * SS, (y + dy + s * 0.25) * SS),
               ((x + dx - s * 0.62) * SS, (y + dy + s * 0.7) * SS)]
        d.polygon(pts, fill=(57, 230, 163, 235))
        d.polygon([(px, py + s * 0.35 * SS) for px, py in pts],
                  fill=(190, 255, 225, 220))


def make_icon(name, pal):
    im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    onimaru = name == "onimaru_kunitsuna"

    # ---- upper: unsheathed katana, handle left, blade right ----
    y = 19.0
    if onimaru:
        flame(d, 21.5, y)
    blade = blade_poly(23.5, 61.5, y, 2.7, 2.4)
    d.polygon(blade, fill=(178, 188, 200, 255),
              outline=(52, 58, 68, 255))
    # hamon band along edge
    edge = []
    for i in range(41):
        t = i / 40
        x = 23.5 + 38 * t
        cy = y - 2.4 * math.sin(t * math.pi * 0.72)
        hh = 2.7 * (1 - 0.55 * t ** 3)
        wob = 0.7 * math.sin(t * 22)
        edge.append((x * SS, (cy + hh - 1.15 + wob * 0.4) * SS))
    d.line(edge, fill=C(pal["hamon"]), width=SS)
    # spine shading
    spine = [(23.5 * SS, (y - 2.9) * SS), (44 * SS, (y - 5.4) * SS),
             (58 * SS, (y - 4.6) * SS)]
    d.line(spine, fill=(96, 106, 122, 255), width=2 * SS)
    draw_handle(d, 3.0, 19.0, y, pal)
    draw_tsuba(d, 21.0, y, pal)

    # ---- lower: saya sweeping left, handle right (sheathed) ----
    y2 = 45.0
    if onimaru:
        flame(d, 42.5, y2)
    saya = blade_poly(43.0, 2.5, y2, 3.2, -2.2)
    base = C(SAYA[name])
    d.polygon(saya, fill=base, outline=(8, 8, 12, 255))
    # lacquer highlight + accent stripe
    hl = []
    for i in range(41):
        t = i / 40
        x = 43.0 - 40.5 * t
        cy = y2 + 2.2 * math.sin(t * math.pi * 0.72)
        hl.append((x * SS, (cy - 2.1) * SS))
    d.line(hl, fill=mix(base, (255, 255, 255), 0.38), width=SS)
    st = [(px, py + 4.6 * SS) for px, py in hl]
    d.line(st, fill=C(pal["accent"]), width=SS // 2)
    # kojiri cap at saya tip (left)
    d.rounded_rectangle([1.2 * SS, (y2 - 0.6) * SS, 4.6 * SS,
                         (y2 + 6.4) * SS], radius=1.4 * SS,
                        fill=C(pal["metal"]), outline=(8, 8, 12, 255),
                        width=SS // 2)
    # sageo cord loop near mouth
    d.arc([33 * SS, (y2 + 2) * SS, 41 * SS, (y2 + 11) * SS],
          start=300, end=190, fill=C(pal["wrap"]), width=SS)
    draw_handle(d, 45.0, 61.0, y2, pal, flip=True)
    draw_tsuba(d, 43.0, y2, pal)

    return im.resize((64, 64), Image.LANCZOS)


def md5(p):
    return hashlib.md5(Path(p).read_bytes()).hexdigest()


def main():
    held_before = {n: md5(TEX / f"{n}_held.png") for n in g119.SWORDS}

    # onimaru held re-colour (blue handle / gold tsuba / green accent)
    tex = g119.render(ONIMARU)
    # green flame wisps around the tsuba (image-86ddb8da)
    fd = ImageDraw.Draw(tex)
    tx, ty = 484, 591
    for dx, dy, sz in ((-34, -22, 26), (24, -38, 22), (-42, 18, 20),
                       (34, 24, 18), (0, -48, 20)):
        pts = [(tx + dx, ty + dy - sz), (tx + dx + sz * 0.55, ty + dy + sz * 0.7),
               (tx + dx, ty + dy + sz * 0.2), (tx + dx - sz * 0.55, ty + dy + sz * 0.7)]
        fd.polygon(pts, fill=(57, 230, 163, 175))
        fd.polygon([(px, py + sz * 0.38) for px, py in pts],
                   fill=(200, 255, 232, 200))
    tex.save(TEX / "onimaru_kunitsuna_held.png", optimize=True)
    model = fix42_model("onimaru_kunitsuna", tex, g.GRIP_PX)
    disp = g106.display_for((6.0, 5.2), 1.45, 1.16)
    disp["ground"] = {"translation": [0, 2, 0], "scale": [0.7] * 3}
    disp["fixed"] = {"rotation": [0, 180, 0], "scale": [1.0] * 3}
    disp["gui"] = {"rotation": [30, 225, 0], "scale": [0.85] * 3}
    model["display"] = disp
    for e in model["elements"]:
        assert all(0 <= e["from"][i] < e["to"][i] <= 16 for i in range(3))
    (g.MODEL / "onimaru_kunitsuna_held.json").write_text(
        json.dumps(model, indent=2) + "\n")
    print("onimaru held regenerated, elements", len(model["elements"]))

    rows = []
    for name, pal in g119.SWORDS.items():
        icon = make_icon(name, pal)
        icon.save(TEX / f"{name}.png", optimize=True)
        bb = icon.getchannel("A").getbbox()
        print(name, "icon", icon.size, "bbox", bb)
        assert bb[0] >= 0 and bb[1] >= 2 and bb[2] <= 64 and bb[3] <= 62
        rows.append((name, icon))

    for n, h in held_before.items():
        if n != "onimaru_kunitsuna":
            assert md5(TEX / f"{n}_held.png") == h, n
    print("other held textures unchanged")

    S = 300
    prev = Image.new("RGB", (S * 4, (S + 36) * 2 + 40), (30, 32, 38))
    d = ImageDraw.Draw(prev)
    d.text((10, 12), "fix124 katana icons: katana + saya, onimaru blue handle /"
           " gold tsuba / red saya / green flame",
           fill=(255, 230, 150))
    for i, (name, icon) in enumerate(rows):
        x, y = (i % 4) * S, 40 + (i // 4) * (S + 36)
        for yy in range(y, y + S, 24):
            for xx in range(x, x + S, 24):
                if ((xx - x) // 24 + (yy - y) // 24) % 2 == 0:
                    d.rectangle([xx, yy, xx + 23, yy + 23], fill=(52, 56, 66))
        big = icon.resize((S, S), Image.NEAREST)
        prev.paste(big, (x, y), big)
        o = icon.resize((72, 72), Image.NEAREST)
        prev.paste(o, (x + 6, y + 6), o)
        d.rectangle([x + 6, y + 6, x + 78, y + 78],
                    outline=(255, 230, 150), width=2)
        d.text((x + 8, y + S + 8), LABELS[name], fill=(255, 255, 170))
    prev.save(ROOT / "preview_fix124_katana_icons.png")
    print("preview saved")


if __name__ == "__main__":
    main()
