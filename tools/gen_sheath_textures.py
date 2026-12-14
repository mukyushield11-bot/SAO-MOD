#!/usr/bin/env python3
"""fix341: per-weapon sheath (scabbard / saya) textures.

Every sheathed weapon gets its own 128x128 texture at
assets/saomod/textures/item/sheath/<item_id>_sheath.png :
hilt (grip + guard + pommel) at the top, sheath body below, tip cap
at the bottom, drawn vertically so the client layer can rotate the
quad onto the player's back (swords) or waist (katana).

Colours come from each weapon's existing icon palette (dominant
saturated / dark colours), with hand-picked overrides for the famous
blades. Shape differs by category: straight sword, wide greatsword,
thin rapier with cup guard, curved saber, lacquered katana saya with
sageo cord (saya only, no tsuka -- the hand rests on the hilt),
short dagger/knife. Shinki / unique blades get extra bands and a
gem emblem.

Run from the project root:  python3 tools/gen_sheath_textures.py
Idempotent: same inputs -> same PNG bytes.
"""
import colorsys
import math
import os
from collections import Counter

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ITEM_TEX = os.path.join(ROOT, "src/main/resources/assets/saomod/textures/item")
OUT_DIR = os.path.join(ITEM_TEX, "sheath")
SIZE = 128
SS = 4  # supersample factor

# ---------------------------------------------------------------- weapons
# id -> category. SAOP categories mirror ModSaopItems.CATEGORY; the
# rest mirror SheathLayer.KIND_BY_ID in the client code.
WEAPONS = {}
for _id in ("small_sword short_sword bronze_sword steel_blade anneal_blade "
            "elven_stout_sword sword_of_eventide sword_of_volupta "
            "queens_knightsword elucidator dark_repulser macuahuitl "
            "liberator_sword").split():
    WEAPONS[_id] = "SWORD"
for _id in ("stout_brand zanbatou greatsword object_eraser "
            "object_eraser_tool").split():
    WEAPONS[_id] = "GREATSWORD"
for _id in ("plain_rapier iron_rapier steel_rapier guards_rapier "
            "wind_fleuret taran_village_rapier chivalric_rapier "
            "wintry_stroke wooden_rapier stone_rapier vanilla_iron_rapier "
            "diamond_rapier netherite_rapier lambent_light "
            "radiant_light").split():
    WEAPONS[_id] = "RAPIER"
for _id in "scimitar saber_of_santaram_knights cutlass talwar pale_edge sweep_saber".split():
    WEAPONS[_id] = "CURVED"
for _id in ("nodachi katana dojigiri_yasutsuna onimaru_kunitsuna "
            "mikazuki_munechika odenta_mitsuyo juzumaru_tsunetsugu "
            "muramasa masamune").split():
    WEAPONS[_id] = "KATANA"
for _id in ("table_knife nam_dagger dirk_of_agony ebon_dagger "
            "mate_chopper sword_breaker").split():
    WEAPONS[_id] = "DAGGER"
for _id in "kitchen_knife incisive_kitchen_knife".split():
    WEAPONS[_id] = "KNIFE"
for _id in ("night_sky_sword blue_rose_sword red_rose_sword "
            "fragrant_olive_sword time_piercing_sword "
            "heaven_piercing_sword black_lily_sword verduras_anima "
            "silvary_eternity").split():
    WEAPONS[_id] = "SHINKI"
for _id in ("wooden_sword stone_sword iron_sword golden_sword "
            "diamond_sword netherite_sword").split():
    WEAPONS[_id] = "SWORD"

SHINKI = {i for i, c in WEAPONS.items() if c == "SHINKI"} | {"radiant_light"}
UNIQUE = {"elucidator", "dark_repulser", "lambent_light", "sweep_saber",
          "liberator_sword", "macuahuitl"}

# Hand-picked palettes: (body, accent/metal, grip, gem)
OVERRIDES = {
    "elucidator":        ((18, 18, 24), (170, 180, 195), (30, 30, 38), (120, 200, 255)),
    "dark_repulser":     ((232, 240, 238), (64, 190, 175), (40, 90, 88), (64, 230, 205)),
    "lambent_light":     ((240, 242, 245), (200, 60, 70), (150, 40, 48), (120, 230, 200)),
    "macuahuitl":        ((52, 40, 30), (190, 160, 90), (70, 52, 36), (90, 220, 160)),
    "liberator_sword":   ((238, 238, 242), (200, 170, 80), (120, 30, 36), (220, 60, 60)),
    "sweep_saber":       ((30, 44, 40), (150, 200, 170), (36, 36, 36), (120, 255, 190)),
    "night_sky_sword":   ((16, 14, 30), (140, 110, 220), (24, 20, 44), (170, 130, 255)),
    "blue_rose_sword":   ((24, 48, 96), (140, 210, 255), (30, 60, 110), (160, 225, 255)),
    "red_rose_sword":    ((96, 20, 28), (255, 120, 130), (70, 16, 22), (255, 90, 100)),
    "fragrant_olive_sword": ((84, 96, 40), (240, 205, 110), (70, 78, 36), (255, 220, 130)),
    "time_piercing_sword":  ((34, 40, 58), (150, 200, 235), (28, 34, 52), (170, 220, 255)),
    "heaven_piercing_sword": ((58, 44, 92), (200, 170, 255), (44, 34, 74), (215, 190, 255)),
    "black_lily_sword":  ((22, 20, 28), (190, 170, 210), (30, 26, 40), (210, 180, 255)),
    "verduras_anima":    ((30, 74, 52), (120, 230, 180), (26, 60, 44), (140, 255, 200)),
    "radiant_light":     ((246, 244, 238), (225, 185, 90), (200, 160, 80), (255, 225, 150)),
    "silvary_eternity":  ((226, 232, 240), (150, 190, 230), (90, 120, 160), (190, 225, 255)),
    "katana":            ((16, 16, 20), (205, 170, 80), (168, 36, 36), (205, 60, 50)),
    "muramasa":          ((74, 16, 20), (190, 150, 90), (40, 14, 18), (220, 60, 60)),
    "masamune":          ((28, 34, 52), (190, 200, 220), (36, 44, 70), (170, 200, 255)),
    "nodachi":           ((24, 24, 30), (170, 175, 190), (52, 40, 34), (200, 200, 215)),
    "wooden_sword":      ((110, 82, 50), (150, 118, 74), (90, 66, 40), (170, 140, 90)),
    "stone_sword":       ((96, 96, 100), (150, 150, 155), (70, 58, 44), (180, 180, 185)),
    "iron_sword":        ((52, 46, 42), (200, 205, 212), (74, 56, 40), (220, 226, 235)),
    "golden_sword":      ((120, 92, 30), (250, 215, 90), (96, 72, 28), (255, 230, 120)),
    "diamond_sword":     ((30, 80, 92), (140, 240, 235), (36, 70, 80), (170, 255, 250)),
    "netherite_sword":   ((40, 34, 38), (150, 130, 140), (30, 26, 30), (190, 160, 170)),
    "mate_chopper":      ((26, 24, 28), (150, 155, 165), (44, 36, 32), (200, 60, 60)),
    "object_eraser_tool": ((30, 26, 34), (255, 140, 60), (40, 32, 40), (255, 170, 80)),
}


def shade(rgb, f):
    return tuple(max(0, min(255, int(c * f))) for c in rgb) + (255,)


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def icon_palette(item_id):
    """(body, accent, grip, gem) from the weapon's icon colours."""
    path = os.path.join(ITEM_TEX, item_id + ".png")
    if not os.path.exists(path):
        return (44, 40, 48), (180, 185, 195), (60, 46, 36), (200, 210, 225)
    im = Image.open(path).convert("RGBA")
    px = [p[:3] for p in im.getdata() if p[3] > 200]
    if not px:
        return (44, 40, 48), (180, 185, 195), (60, 46, 36), (200, 210, 225)
    buckets = Counter()
    for r, g, b in px:
        buckets[(r // 24 * 24, g // 24 * 24, b // 24 * 24)] += 1

    def sat(c):
        return colorsys.rgb_to_hsv(c[0] / 255, c[1] / 255, c[2] / 255)[1]

    def val(c):
        return max(c) / 255

    ranked = [c for c, _ in buckets.most_common(40)]
    saturated = [c for c in ranked if sat(c) > 0.32 and val(c) > 0.18]
    dark = [c for c in ranked if val(c) < 0.42]
    bright = [c for c in ranked if val(c) > 0.72]
    # body: darkest saturated colour, else darkest common colour,
    # darkened so the sheath reads as leather/lacquer, not blade steel.
    if saturated:
        body = min(saturated, key=lambda c: val(c) + 0.4 * (1 - sat(c)))
        body = mix(body, (18, 16, 22), 0.42)
    elif dark:
        body = mix(dark[0], (18, 16, 22), 0.25)
    else:
        body = (44, 40, 48)
    # accent: brightest saturated colour, else pale steel.
    if saturated:
        accent = max(saturated, key=lambda c: val(c) * (0.5 + sat(c)))
        accent = mix(accent, (255, 255, 255), 0.18)
    elif bright:
        accent = bright[0]
    else:
        accent = (180, 185, 195)
    grip = mix(body, (58, 42, 30), 0.55)
    gem = mix(accent, (255, 255, 255), 0.35)
    return body, accent, grip, gem


def draw_sheath(item_id, category):
    body, accent, grip, gem = OVERRIDES.get(item_id) or icon_palette(item_id)
    ornate = item_id in SHINKI or item_id in UNIQUE
    S = SIZE * SS
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    cx = S // 2

    # category geometry (in 128-space, scaled by SS)
    geo = {
        #            half-width, top(hilt), throat, tip, curve
        "SWORD":      (13, 6, 34, 122, 0),
        "GREATSWORD": (19, 4, 30, 124, 0),
        "RAPIER":     (8, 8, 36, 122, 0),
        "CURVED":     (12, 6, 34, 120, 14),
        "KATANA":     (10, 8, 14, 122, 9),
        "DAGGER":     (11, 14, 40, 104, 0),
        "KNIFE":      (10, 16, 42, 100, 0),
        "SHINKI":     (13, 4, 32, 124, 0),
    }[category]
    hw, top, throat, tip, curve = [v * SS for v in geo]
    katana = category == "KATANA"

    def center_x(y):
        t = max(0.0, min(1.0, (y - throat) / max(1, tip - throat)))
        return cx + curve * math.sin(t * math.pi * 0.72)

    def half_w(y):
        t = max(0.0, min(1.0, (y - throat) / max(1, tip - throat)))
        taper = 1.0 - 0.34 * t * t
        if t > 0.93:
            taper *= max(0.18, (1.0 - t) / 0.07)
        return hw * taper

    # ---- sheath body: vertical gradient strips following the curve
    steps = 96
    for i in range(steps):
        y0 = throat + (tip - throat) * i / steps
        y1 = throat + (tip - throat) * (i + 1) / steps + SS
        t = i / steps
        base = mix(body, shade(body, 0.55)[:3], t * 0.55)
        x = center_x(y0)
        w = half_w(y0)
        d.rectangle([x - w, y0, x + w, y1], fill=base + (255,))
        # left sheen + right shade for a rounded lacquer/leather look
        d.rectangle([x - w, y0, x - w * 0.60, y1],
                    fill=mix(base, (255, 255, 255), 0.13) + (255,))
        d.rectangle([x + w * 0.38, y0, x + w, y1],
                    fill=shade(base, 0.58))
        # centre seam / fuller line
        d.rectangle([x - SS * 0.7, y0, x + SS * 0.7, y1],
                    fill=shade(base, 0.78))
    # outline
    for i in range(steps):
        y0 = throat + (tip - throat) * i / steps
        y1 = throat + (tip - throat) * (i + 1) / steps + SS
        x = center_x(y0)
        w = half_w(y0)
        d.rectangle([x - w - SS, y0, x - w, y1], fill=shade(body, 0.38))
        d.rectangle([x + w, y0, x + w + SS, y1], fill=shade(body, 0.38))

    def band(y, h, color):
        x = center_x(y)
        w = half_w(y) + SS * 1.2
        d.rectangle([x - w, y, x + w, y + h], fill=color + (255,))
        d.rectangle([x - w, y, x + w, y + SS], fill=shade(color, 1.25))
        d.rectangle([x - w, y + h - SS, x + w, y + h], fill=shade(color, 0.6))

    # throat collar (koiguchi) + rings + tip cap (kojiri)
    band(throat - 2 * SS, 6 * SS, accent)
    band(throat + (tip - throat) * 0.38, 2 * SS, shade(accent, 0.62)[:3])
    band(throat + (tip - throat) * 0.72, 2 * SS, shade(accent, 0.62)[:3])
    if ornate:
        band(throat + (tip - throat) * 0.55, SS, shade(accent, 0.75)[:3])
    band(tip - 7 * SS, 6 * SS, accent)

    # emblem: diamond gem below the throat
    ey = throat + (tip - throat) * (0.20 if ornate else 0.24)
    ex = center_x(ey)
    r = (5.5 if ornate else 4.2) * SS
    d.polygon([(ex, ey - r), (ex + r * 0.72, ey), (ex, ey + r),
               (ex - r * 0.72, ey)], fill=shade(accent, 0.75))
    r2 = r * 0.58
    d.polygon([(ex, ey - r2), (ex + r2 * 0.72, ey), (ex, ey + r2),
               (ex - r2 * 0.72, ey)], fill=gem + (255,))
    d.ellipse([ex - SS, ey - r2 * 0.55, ex + SS * 0.4, ey - r2 * 0.1],
              fill=(255, 255, 255, 220))

    if katana:
        # sageo cord: loop + knot beside the throat, in grip colour
        cord = mix(grip, accent, 0.25)
        kx = center_x(throat) + half_w(throat)
        d.arc([kx - 2 * SS, throat + 2 * SS, kx + 17 * SS, throat + 30 * SS],
              start=-70, end=120, fill=cord + (255,), width=3 * SS)
        d.arc([kx - 2 * SS, throat + 6 * SS, kx + 13 * SS, throat + 27 * SS],
              start=-70, end=120, fill=shade(cord, 0.7), width=2 * SS)
        d.ellipse([kx - 3 * SS, throat + 3 * SS, kx + 4 * SS, throat + 10 * SS],
                  fill=cord + (255,))
        d.ellipse([kx - SS, throat + 5 * SS, kx + 2 * SS, throat + 8 * SS],
                  fill=shade(cord, 1.3))
        # kurigata knob the cord ties to
        d.rectangle([kx - SS, throat + 12 * SS, kx + 4 * SS, throat + 17 * SS],
                    fill=shade(accent, 0.8))
        return im.resize((SIZE, SIZE), Image.LANCZOS)

    # ---- hilt above the throat
    guard_y = throat - 4 * SS
    grip_top = top + 5 * SS
    gw = max(6 * SS, hw * 0.52)
    # grip with diagonal wrap
    d.rectangle([cx - gw, grip_top, cx + gw, guard_y], fill=grip + (255,))
    wrap = shade(grip, 0.55)
    yy = grip_top - 6 * SS
    while yy < guard_y:
        d.line([cx - gw, yy + 5 * SS, cx + gw, yy], fill=wrap, width=2 * SS)
        yy += 5 * SS
    d.rectangle([cx - gw, grip_top, cx - gw * 0.35, guard_y],
                fill=mix(grip, (255, 255, 255), 0.16) + (255,))
    d.rectangle([cx - gw - SS, grip_top, cx - gw, guard_y], fill=shade(grip, 0.4))
    d.rectangle([cx + gw, grip_top, cx + gw + SS, guard_y], fill=shade(grip, 0.4))
    # guard
    if category == "RAPIER":
        # cup guard: half-disc bowl over the throat
        r = hw + 6 * SS
        d.pieslice([cx - r, guard_y - r * 0.72, cx + r, guard_y + r * 0.72],
                   start=0, end=180, fill=accent + (255,))
        d.pieslice([cx - r * 0.78, guard_y - r * 0.55, cx + r * 0.78,
                    guard_y + r * 0.55], start=0, end=180,
                   fill=shade(accent, 0.72))
        d.ellipse([cx - 3 * SS, guard_y - 3 * SS, cx + 3 * SS, guard_y + 3 * SS],
                  fill=gem + (255,))
    else:
        gl = hw + (9 * SS if category in ("GREATSWORD", "SHINKI") else 7 * SS)
        d.rounded_rectangle([cx - gl, guard_y - 2.5 * SS, cx + gl,
                             guard_y + 2.5 * SS], radius=2.5 * SS,
                            fill=accent + (255,))
        d.rectangle([cx - gl, guard_y - 2.5 * SS, cx + gl, guard_y - SS],
                    fill=shade(accent, 1.22))
        for sx in (-1, 1):
            d.ellipse([cx + sx * gl - 2.6 * SS, guard_y - 2.6 * SS,
                       cx + sx * gl + 2.6 * SS, guard_y + 2.6 * SS],
                      fill=shade(accent, 0.85))
    # pommel + gem
    pr = gw + 1.6 * SS
    d.ellipse([cx - pr, top - SS, cx + pr, top + 6 * SS], fill=accent + (255,))
    d.ellipse([cx - pr * 0.55, top + 0.6 * SS, cx + pr * 0.55, top + 4.6 * SS],
              fill=gem + (255,))
    d.ellipse([cx - pr * 0.3, top + SS, cx + pr * 0.05, top + 2.4 * SS],
              fill=(255, 255, 255, 230))
    return im.resize((SIZE, SIZE), Image.LANCZOS)


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    for item_id in sorted(WEAPONS):
        im = draw_sheath(item_id, WEAPONS[item_id])
        im.save(os.path.join(OUT_DIR, item_id + "_sheath.png"))
    print(f"wrote {len(WEAPONS)} sheath textures to {OUT_DIR}")


if __name__ == "__main__":
    main()
