#!/usr/bin/env python3
"""fix129: katana x8 icons, crossed (X), saya straight (fix128) and
saya-side handle/tsuba REMOVED - saya only, no handle showing on the
saya side (user request). Saya extended to the upper-right corner
with a koiguchi mouth band to keep the X balance. Katana side keeps
its handle. Onimaru colours kept. Held unchanged.
"""
import hashlib
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
import gen_fix119 as g119  # noqa: E402
import gen_fix124 as g124  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
SS, W = g124.SS, g124.W
C, mix = g124.C, g124.mix


def katana_layer(pal, onimaru):
    im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    y = 32.0
    if onimaru:
        g124.flame(d, 21.5, y)
    blade = g124.blade_poly(23.5, 62.5, y, 2.7, 2.4)
    d.polygon(blade, fill=(178, 188, 200, 255), outline=(52, 58, 68, 255))
    edge = []
    for i in range(41):
        t = i / 40
        x = 23.5 + 39 * t
        cy = y - 2.4 * math.sin(t * math.pi * 0.72)
        hh = 2.7 * (1 - 0.55 * t ** 3)
        edge.append((x * SS, (cy + hh - 1.15 + 0.28 * math.sin(t * 22)) * SS))
    d.line(edge, fill=C(pal["hamon"]), width=SS)
    d.line([(23.5 * SS, (y - 2.9) * SS), (44 * SS, (y - 5.4) * SS),
            (59 * SS, (y - 4.6) * SS)], fill=(96, 106, 122, 255), width=2 * SS)
    g124.draw_handle(d, 2.0, 19.0, y, pal)
    g124.draw_tsuba(d, 21.0, y, pal)
    return im


def saya_layer(name, pal, onimaru):
    """Straight saya: constant-width bar, centreline exactly y=32,
    blunt rounded tip (kojiri). No sori curve, no point taper."""
    im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    y = 32.0
    base = C(g124.SAYA[name])
    x_tip, x_mouth, h = 2.0, 60.0, 3.2
    # straight body, very slight even taper toward tip only
    d.polygon([(x_mouth*SS,(y-h)*SS),(x_tip*SS,(y-h+0.3)*SS),
               (x_tip*SS,(y+h-0.3)*SS),(x_mouth*SS,(y+h)*SS)],
              fill=base, outline=(8,8,12,255))
    # straight lacquer highlight + accent stripe (parallel to edges)
    d.line([(x_tip+1)*SS,(y-2.0)*SS,(x_mouth-0.5)*SS,(y-2.0)*SS],
           fill=mix(base,(255,255,255),0.38), width=SS)
    d.line([(x_tip+1)*SS,(y+2.3)*SS,(x_mouth-0.5)*SS,(y+2.3)*SS],
           fill=C(pal["accent"]), width=SS//2)
    # kojiri cap centred on the straight axis
    d.rounded_rectangle([0.6*SS,(y-h-0.2)*SS,3.8*SS,(y+h+0.2)*SS],
                        radius=1.4*SS, fill=C(pal["metal"]),
                        outline=(8,8,12,255), width=SS//2)
    # sageo cord loop near mouth
    d.arc([46*SS,(y+2)*SS,54*SS,(y+11)*SS], start=300, end=190,
          fill=C(pal["wrap"]), width=2*SS)
    # koiguchi mouth band (no handle, no tsuba on saya side)
    d.rounded_rectangle([56.2*SS,(y-h-0.3)*SS,60.4*SS,(y+h+0.3)*SS],
                        radius=1.2*SS, fill=C(pal["metal"]),
                        outline=(8,8,12,255), width=SS//2)
    d.line([58.3*SS,(y-h-0.3)*SS,58.3*SS,(y+h+0.3)*SS],
           fill=C(pal["accent"]), width=SS//2)
    return im


def place(canvas, layer, angle, scale=1.02):
    r = layer.rotate(angle, resample=Image.BICUBIC, expand=False)
    s = int(W * scale)
    r = r.resize((s, s), Image.LANCZOS)
    canvas.alpha_composite(r, ((W - s) // 2, (W - s) // 2))


def make_icon(name, pal):
    onimaru = name == "onimaru_kunitsuna"
    im = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    # saya behind: tip lower-left, mouth upper-right (saya only)
    place(im, saya_layer(name, pal, onimaru), 38)
    # katana front: tip upper-left, handle lower-right
    place(im, katana_layer(pal, onimaru), 180 - 38)
    return im.resize((64, 64), Image.LANCZOS)


def md5(p):
    return hashlib.md5(Path(p).read_bytes()).hexdigest()


def main():
    held_before = {n: md5(TEX / f"{n}_held.png") for n in g119.SWORDS}
    rows = []
    for name, pal in g119.SWORDS.items():
        icon = make_icon(name, pal)
        icon.save(TEX / f"{name}.png", optimize=True)
        bb = icon.getchannel("A").getbbox()
        print(name, "icon", icon.size, "bbox", bb)
        assert bb[0] >= 0 and bb[1] >= 0 and bb[2] <= 64 and bb[3] <= 64
        rows.append((name, icon))
    for n, h in held_before.items():
        assert md5(TEX / f"{n}_held.png") == h, n
    print("held textures unchanged")
    S = 300
    prev = Image.new("RGB", (S * 4, (S + 36) * 2 + 40), (30, 32, 38))
    d = ImageDraw.Draw(prev)
    d.text((10, 12), "fix129 katana icons: katana x saya crossed, saya straight, no saya-side handle,"
           " onimaru blue/gold/red/green flame", fill=(255, 230, 150))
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
        d.text((x + 8, y + S + 8), g124.LABELS[name], fill=(255, 255, 170))
    prev.save(ROOT / "preview_fix129_katana_icons.png")
    print("preview saved")


if __name__ == "__main__":
    main()
