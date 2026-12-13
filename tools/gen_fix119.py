#!/usr/bin/env python3
"""fix119: katana x8 high-detail held textures (1024), not 16x16.

User direction (2026-12-13): reference image-631cda7b.png (elegant long
katana on stands, detailed fittings) -- "16x16 ni kodawarazu ni koko wa
tsukutte hoshii". So the 8 katana added in fix118 (katana + tenka goken
+ muramasa + masamune) get unique-item grade 1024 held textures instead
of the 16x16 pixel art, drawn procedurally in sword-local (u = along
blade, v = across, +v = cutting-edge side) coordinates at 2x and
downscaled for AA:
- curved blade (sori) with spine band, ji gradient, wavy hamon
  (notare / gunome / suguha per sword), bright ha edge, kissaki tip
- habaki collar, tsuba (oval guard, rim, sukashi cutouts, motif),
  fuchi / kashira caps, tsukamaki wrap diamonds over samegawa,
  menuki ornament
- katana keeps the user-specified red handle; named swords keep their
  fix118 colour identities (muramasa blood-red hamon, mikazuki navy +
  gold crescent menuki, juzumaru teal + bead motif, ...)
Grip baked at model (6.0, 5.2) like shinki/unique swords; geometry
0..16 front/back planes (fix42 UVs) + inset extruded core via
gen_fix30.model. Display scale 1.45 TP / 1.16 FP (apparent length
~ nodachi, grip compensated onto the hand via gen_fix106.display_for).
Inventory icons regenerated from the new art at 64px (old icons were
16x16 upscales that no longer match). Recipes / skills / categories
unchanged. Idempotent (pure function of the palettes below).
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
import gen_fix30 as g  # noqa: E402
import gen_fix106 as g106  # noqa: E402
from gen_fix45 import fix42_model  # noqa: E402
from gen_fix100 import make_icon  # noqa: E402

g.CANVAS = 1024
g.GRIP_PX = (6.0 / 16 * 1024, (16 - 5.2) / 16 * 1024)

ROOT = Path(__file__).resolve().parent.parent
SS = 2                      # supersample
W = 1024 * SS
GRIP = np.array([384.0, 691.2]) * SS
# sword-local axes in image space: u toward tip (up-right), v toward edge
DU = np.array([math.sqrt(0.5), -math.sqrt(0.5)])
DV = np.array([math.sqrt(0.5), math.sqrt(0.5)])

# geometry in 1024-space px, u measured from grip centre
U_POMMEL, U_HANDLE_END = -192.0, 128.0
U_TSUBA = 142.0
U_BLADE0, U_YOKOTE, U_TIP = 168.0, 618.0, 700.0


def C(hexs):
    return np.array([int(hexs[i:i + 2], 16) for i in (0, 2, 4)], float)


# name -> palette / hamon style
# wrap, samegawa, tsuba, tsuba_rim, metal (habaki/fuchi), accent,
# blade tint (multiplier), hamon colour, hamon style
SWORDS = {
    "katana": dict(wrap="a51f26", same="e8dcc4", tsuba="2b2b31",
                   rim="8a8f99", metal="b9bec7", accent="d8b25c",
                   tint=(1.00, 1.01, 1.05), hamon="f4f7fb", style="notare"),
    "dojigiri_yasutsuna": dict(wrap="5e1f1a", same="efe3c2", tsuba="8c6a1f",
                               rim="e3c26a", metal="d8b25c", accent="f2d98c",
                               tint=(1.05, 1.02, 0.92), hamon="fdf6df",
                               style="gunome"),
    "onimaru_kunitsuna": dict(wrap="241a38", same="cfc4e4", tsuba="1d1626",
                              rim="6d4a9e", metal="9a8fb5", accent="c23b47",
                              tint=(0.97, 0.95, 1.08), hamon="efeaff",
                              style="gunome"),
    "mikazuki_munechika": dict(wrap="16294f", same="e9eef2", tsuba="a37c22",
                               rim="f0d27a", metal="d8b25c", accent="f6e3a1",
                               tint=(0.95, 1.00, 1.10), hamon="f2f8ff",
                               style="notare"),
    "odenta_mitsuyo": dict(wrap="17171c", same="d9d4c8", tsuba="101014",
                           rim="c9a227", metal="8a8f99", accent="e3c26a",
                           tint=(0.96, 0.98, 1.03), hamon="eef2f7",
                           style="suguha"),
    "juzumaru_tsunetsugu": dict(wrap="1d5c4a", same="f0ead8", tsuba="7d6234",
                                rim="d9bd7f", metal="c8a75a", accent="f4efe0",
                                tint=(0.95, 1.05, 1.00), hamon="f4fff8",
                                style="notare"),
    "muramasa": dict(wrap="1a1216", same="a52a30", tsuba="241418",
                     rim="7d1f26", metal="6e5a5e", accent="e0443a",
                     tint=(1.05, 0.94, 0.95), hamon="ffd9d4",
                     style="gunome"),
    "masamune": dict(wrap="e6e0d0", same="8fb4d8", tsuba="a37c22",
                     rim="f0d27a", metal="d8b25c", accent="7fb0dc",
                     tint=(0.97, 1.01, 1.09), hamon="ffffff",
                     style="suguha"),
}
LABELS = {
    "katana": "katana (red handle)", "dojigiri_yasutsuna": "dojigiri yasutsuna",
    "onimaru_kunitsuna": "onimaru kunitsuna",
    "mikazuki_munechika": "mikazuki munechika",
    "odenta_mitsuyo": "odenta mitsuyo",
    "juzumaru_tsunetsugu": "juzumaru tsunetsugu",
    "muramasa": "muramasa", "masamune": "masamune",
}


def smoothstep(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def shade(base, f):
    return base[None, None, :] * f[:, :, None]


def render(p):
    yy, xx = np.mgrid[0:W, 0:W].astype(np.float32)
    dx = (xx - GRIP[0]) / SS
    dy = (yy - GRIP[1]) / SS
    u = dx * DU[0] + dy * DU[1]          # along blade, grip = 0
    v = dx * DV[0] + dy * DV[1]          # across, + = edge side
    rgb = np.zeros((W, W, 3), np.float32)
    alpha = np.zeros((W, W), np.float32)

    def paint(mask, colour):
        nonlocal rgb, alpha
        m = mask & (alpha < 1.0)
        # colour may be (3,) or (W,W,3)
        c = colour if colour.ndim == 3 else np.broadcast_to(colour, rgb.shape)
        rgb = np.where(m[:, :, None], c, rgb)
        alpha = np.where(m, 1.0, alpha)

    wrap, same = C(p["wrap"]), C(p["same"])
    tsuba, rim, metal, accent = (C(p[k]) for k in
                                 ("tsuba", "rim", "metal", "accent"))
    tint = np.array(p["tint"], np.float32)

    # ---------- blade ----------
    t = np.clip((u - U_BLADE0) / (U_TIP - U_BLADE0), 0, 1)
    sori = -10.0 * np.sin(np.pi * np.power(t, 0.85))       # curve to spine
    hw = 17.5 - 4.0 * t                                    # half width
    tip_t = np.clip((u - U_YOKOTE) / (U_TIP - U_YOKOTE), 0, 1)
    hw = np.where(u > U_YOKOTE,
                  hw * (1 - 0.92 * tip_t ** 1.6), hw)      # kissaki
    vc = sori + np.where(u > U_YOKOTE, 6.0 * tip_t ** 2, 0.0)
    s = (v - vc) / np.maximum(hw, 0.5)                     # -1 spine, +1 edge
    blade = (u >= U_BLADE0) & (u <= U_TIP) & (np.abs(s) <= 1.0)
    # ji gradient + spine band + shinogi ridge highlight
    ji = 172 + 36 * np.exp(-((s + 0.05) / 0.42) ** 2) - 26 * smoothstep(0.1, 1, s)
    spine = smoothstep(-0.52, -0.78, s)                    # 1 at spine
    ji = ji * (1 - 0.42 * spine)
    ridge = np.exp(-((s + 0.52) / 0.055) ** 2)
    ji = ji + 42 * ridge
    streak = 5 * np.sin(u * 0.55 + 7 * np.sin(v * 0.35)) \
        + 4 * np.sin(u * 0.13 - v * 0.8)
    blade_rgb = np.clip((ji + streak)[:, :, None] * tint[None, None, :], 0, 255)
    # hamon: wavy boundary, bright hardened edge below it
    if p["style"] == "gunome":
        wave = 0.20 * np.abs(np.sin(u * 0.055)) - 0.10
    elif p["style"] == "suguha":
        wave = 0.035 * np.sin(u * 0.05)
    else:  # notare
        wave = 0.17 * np.sin(u * 0.021 + 1.3) + 0.06 * np.sin(u * 0.063)
    hamon_line = 0.38 + wave
    in_hamon = smoothstep(hamon_line - 0.05, hamon_line + 0.07, s)
    hamon_col = C(p["hamon"]) * (0.96 + 0.05 * np.sin(u * 0.9)[:, :, None]
                                 if False else 1.0)
    hamon_rgb = np.broadcast_to(C(p["hamon"]), rgb.shape).astype(np.float32)
    hamon_rgb = hamon_rgb * (0.94 + 0.06 * smoothstep(0.4, 1.0, s))[:, :, None]
    if p["style"] == "gunome" and (p["accent"] == "e0443a"):
        # muramasa: blood-red tint bleeding into the hamon
        hamon_rgb = hamon_rgb * 0.86 + np.array([190, 40, 38], np.float32) * 0.14
    blade_rgb = blade_rgb * (1 - in_hamon[:, :, None]) \
        + hamon_rgb * in_hamon[:, :, None]
    # yokote line + dark outline
    yokote = np.exp(-((u - U_YOKOTE) / 2.2) ** 2) * smoothstep(-0.2, 0.4, s)
    blade_rgb = blade_rgb * (1 - 0.35 * yokote[:, :, None])
    outline = smoothstep(0.90, 1.0, np.abs(s))
    blade_rgb = blade_rgb * (1 - 0.45 * outline[:, :, None])
    paint(blade, blade_rgb.astype(np.float32))

    # ---------- habaki collar ----------
    hab_hw = 17.8 - 2.2 * np.clip((u - 148) / 34, 0, 1)
    hab = (u >= 146) & (u <= U_BLADE0 + 14) & (np.abs(v) <= hab_hw)
    hab_shade = 0.72 + 0.38 * np.exp(-(v / 9.0) ** 2) \
        - 0.18 * (np.sin(u * 1.4) > 0.75)
    paint(hab, shade(metal, hab_shade))

    # ---------- tsuba (oval guard, sukashi cutouts) ----------
    eu = (u - U_TSUBA) / 18.0
    ev = v / 48.0
    e = eu ** 2 + ev ** 2
    tsuba_mask = e <= 1.0
    # cutouts: two holes above/below the blade
    for cv in (-29.0, 29.0):
        hole = ((u - U_TSUBA) / 7.5) ** 2 + ((v - cv) / 8.5) ** 2 <= 1.0
        tsuba_mask &= ~hole
    t_shade = 0.78 + 0.30 * np.exp(-((v + 14) / 30.0) ** 2) \
        + 0.12 * np.sin(np.arctan2(v, (u - U_TSUBA) * 4.4) * 12)
    paint(tsuba_mask, shade(tsuba, t_shade))
    # rim ring + inner motif ring (paint over, ignoring alpha gate)
    ring = tsuba_mask & (e > 0.80)
    rgb = np.where(ring[:, :, None], shade(rim, 0.85 + 0.25 * np.exp(-(v / 34) ** 2)), rgb)
    motif = tsuba_mask & (np.abs(np.sqrt(e) - 0.62) < 0.045) \
        & (np.sin(np.arctan2(v, (u - U_TSUBA) * 4.4) * 9) > 0.25)
    rgb = np.where(motif[:, :, None],
                   np.broadcast_to(accent, rgb.shape), rgb)

    # ---------- handle: samegawa + tsukamaki diamonds ----------
    h_hw = 16.5 - 1.6 * np.clip((u - U_POMMEL) / 320.0, 0, 1)
    handle = (u >= U_POMMEL) & (u <= U_HANDLE_END) & (np.abs(v) <= h_hw)
    # rounded pommel end
    handle &= ~((u < U_POMMEL + 14) &
                (((u - (U_POMMEL + 14)) / 14.0) ** 2 + (v / h_hw) ** 2 > 1.0))
    cyl = 0.70 + 0.42 * np.exp(-(v / 11.0) ** 2)           # cylinder shading
    # wrap cords crossing diagonally; diamonds of samegawa show through
    a = (u / 34.0 + v / 23.0) % 1.0
    b = (u / 34.0 - v / 23.0) % 1.0
    diamond = (a > 0.26) & (a < 0.76) & (b > 0.26) & (b < 0.76) \
        & (np.abs(v) < h_hw - 3.5)
    cord_edge = ((np.abs(a - 0.30) < 0.045) | (np.abs(a - 0.72) < 0.045)
                 | (np.abs(b - 0.30) < 0.045) | (np.abs(b - 0.72) < 0.045))
    handle_rgb = shade(wrap, cyl * (0.92 + 0.10 * np.sin(u * 2.1 + v)))
    same_rgb = shade(same, cyl * (0.94 + 0.08 * np.sin(u * 7.0) * np.sin(v * 7.0)))
    handle_rgb = np.where(diamond[:, :, None], same_rgb, handle_rgb)
    handle_rgb = np.where(cord_edge[:, :, None] & ~diamond[:, :, None],
                          handle_rgb * 0.62, handle_rgb)
    paint(handle, handle_rgb)

    # menuki ornaments (gold, on the wrap, two places)
    for mu in (-58.0, 52.0):
        men = ((u - mu) / 20.0) ** 2 + (v / 6.5) ** 2 <= 1.0
        if p["accent"] == "f6e3a1":   # mikazuki: crescent
            men &= ~(((u - mu - 6) / 14.0) ** 2 + (v / 7.5) ** 2 <= 1.0)
        rgb = np.where((men & (alpha > 0))[:, :, None],
                       shade(accent, 0.85 + 0.3 * np.exp(-(v / 6) ** 2)), rgb)
    # juzumaru: prayer-bead dots along the handle centre
    if p["wrap"] == "1d5c4a":
        bead = (np.abs(v) < 4.2) & (np.abs((u + 150) % 30 - 15) < 5.5) \
            & (u > U_POMMEL + 26) & (u < U_HANDLE_END - 26)
        rgb = np.where((bead & (alpha > 0))[:, :, None],
                       np.broadcast_to(C("f4efe0"), rgb.shape), rgb)

    # ---------- fuchi + kashira caps ----------
    for u0, u1 in ((U_HANDLE_END - 22, U_HANDLE_END + 2),
                   (U_POMMEL - 2, U_POMMEL + 24)):
        cap = (u >= u0) & (u <= u1) & (np.abs(v) <= h_hw + 1.6)
        cap_shade = 0.70 + 0.42 * np.exp(-(v / 10.0) ** 2) \
            - 0.22 * (np.abs(u - (u0 + u1) / 2) < 2.0)
        m = cap
        rgb = np.where(m[:, :, None], shade(metal, cap_shade), rgb)
        alpha = np.where(m, 1.0, alpha)
        # accent line on the cap
        line = cap & (np.abs(u - (u0 + 5 if u0 > 0 else u1 - 5)) < 1.6)
        rgb = np.where(line[:, :, None],
                       np.broadcast_to(accent, rgb.shape), rgb)

    out = np.dstack([np.clip(rgb, 0, 255), alpha * 255]).astype(np.uint8)
    out[alpha == 0] = 0
    im = Image.fromarray(out, "RGBA").resize((1024, 1024), Image.LANCZOS)
    return g.polish_texture(im)


def main():
    results = []
    for name, pal in SWORDS.items():
        tex = render(pal)
        a = np.array(tex)[:, :, 3]
        bb = tex.getchannel("A").getbbox()
        print(name, tex.size, "bbox", bb,
              "alpha255", round(float((a == 255).mean()), 4))
        assert tex.size == (1024, 1024)
        assert bb[0] > 4 and bb[1] > 4 and bb[2] < 1020 and bb[3] < 1020, bb
        tex.save(g.TEX / f"{name}_held.png", optimize=True)
        icon = make_icon(tex)
        icon.save(g.TEX / f"{name}.png", optimize=True)
        model = fix42_model(name, tex, g.GRIP_PX)
        # katana apparent size ~ nodachi (not shinki-huge), grip on hand
        disp = g106.display_for((6.0, 5.2), 1.45, 1.16)
        disp["ground"] = {"translation": [0, 2, 0], "scale": [0.7] * 3}
        disp["fixed"] = {"rotation": [0, 180, 0], "scale": [1.0] * 3}
        disp["gui"] = {"rotation": [30, 225, 0], "scale": [0.85] * 3}
        model["display"] = disp
        for e in model["elements"]:
            assert all(0 <= e["from"][i] < e["to"][i] <= 16
                       for i in range(3)), e
        assert model["elements"][0]["faces"]["south"]["uv"] == [0, 0, 16, 16]
        assert model["elements"][1]["faces"]["north"]["uv"] == [16, 0, 0, 16]
        (g.MODEL / f"{name}_held.json").write_text(
            json.dumps(model, indent=2) + "\n")
        print("  elements", len(model["elements"]), "icon", icon.size)
        results.append((name, tex, icon))

    # preview: 4x2 grid, checker + dark, grip marker, icon, handle zoom
    S, cell_h = 430, 500
    prev = Image.new("RGB", (S * 4, cell_h * 2 + 46), (30, 32, 38))
    d = ImageDraw.Draw(prev)
    d.text((10, 12), "fix119 katana x8 held 1024 (checker/dark alt), "
           "red = grip model (6.0,5.2), inset = icon 64 + tsuka zoom",
           fill=(255, 230, 150))
    for i, (name, tex, icon) in enumerate(results):
        x, y = (i % 4) * S, 46 + (i // 4) * cell_h
        bg = g.checker(S, S, 22) if i % 2 == 0 else Image.new(
            "RGB", (S, S), (24, 28, 44))
        t = tex.resize((S, S), Image.LANCZOS)
        bg.paste(t, (0, 0), t)
        prev.paste(bg, (x, y))
        gx, gy = x + 384 / 1024 * S, y + 691.2 / 1024 * S
        d.ellipse([gx - 8, gy - 8, gx + 8, gy + 8],
                  outline=(255, 40, 40), width=3)
        ic = icon.resize((96, 96), Image.NEAREST)
        prev.paste(ic, (x + S - 104, y + S - 104), ic)
        zoom = tex.crop((190, 520, 560, 890)).resize((150, 150), Image.LANCZOS)
        prev.paste(zoom, (x + 6, y + S - 156), zoom)
        d.rectangle([x + 6, y + S - 156, x + 156, y + S - 6],
                    outline=(255, 230, 150), width=2)
        d.text((x + 8, y + S + 8), LABELS[name], fill=(255, 255, 170))
    prev.save(ROOT / "preview_fix119_katana.png")
    print("preview saved")


if __name__ == "__main__":
    main()
