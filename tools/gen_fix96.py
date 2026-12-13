#!/usr/bin/env python3
"""fix96: SAO-series swords (non-shinki / non-unique) -> Minecraft-style
pixel art held textures + grip alignment for every sword.

User direction (2026-12-13): no realistic texture here; modern-Minecraft
like swords, pixel-art leaning. Also: some swords are not gripped by the
handle, fix grip position for ALL swords to match the hand.

Diagnosis:
- Shinki (2048) and unique (1024) held models already bake the handle
  centre at model (6.0, 5.2) and use display translations compensated so
  that point lands on the hand (verified: marker overlay on every held
  texture sits on the handle; user confirmed grip for night sky sword).
  Exceptions found: silvary_eternity spear/scythe (rapier/staff forms)
  still had pre-fix42 left-hand translations. Fixed to left == right.
- SAO-series swords used a flat minecraft:item/handheld model, scale 2.0
  (rapier 1.8) with translation [0,5.5,0.5]. The handle centre in the
  texture is at model ~(2.9,3.1), far from the model centre, so at
  scale 2.0 the grip is displaced well away from the hand. The 512px
  held texture was also a smoothed upscale (blurry, not pixel art).
- Light blades (muramasa_f9_pink / nosada_n2) had no held model at all
  and fell back to the vanilla handheld display at scale 0.85.

Fix:
- Held texture regenerated from the 64x64 icon as crisp pixel art:
  hard alpha (no semi-transparent fringe), palette reduced to <=36
  colours, 1px dark outline around the silhouette (modern Minecraft
  sword look), nearest-neighbour upscale x4 onto a 256 canvas with the
  handle centre placed at model (4.0, 3.125). Inventory icon unchanged.
- Held model rebuilt like the shinki/unique ones: front/back full
  texture planes (fix42 UV: south [0,0,16,16], north [16,0,0,16]) plus
  an inset extruded core (side faces only), geometry strictly 0..16.
- Display translations compensated with the same formula as gen_fix29
  so the handle centre lands on exactly the same hand position as the
  shinki reference (grip (6,5.2), tp scale 2.215 / fp scale 1.119),
  for both hands and both perspectives. Category scales kept as before
  (sword/dagger/curved/katana/greatsword tp 2.0 fp 1.6, rapier tp 1.8
  fp 1.45, light blade tp 1.9 fp 1.35) so apparent sizes do not change.
- Base (icon) model display updated with the same compensation for the
  icon's own handle centre, so the grip is right even if the held
  override does not apply. Light blades gain the held override.
"""
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item"

# category -> (ids, grip px in 64 icon, tp scale, fp scale, place x)
CATS = {
    "sword": ("small_sword short_sword bronze_sword steel_blade "
              "anneal_blade elven_stout_sword sword_of_eventide "
              "sword_of_volupta queens_knightsword stout_brand "
              "zanbatou").split(),
    "rapier": ("plain_rapier iron_rapier steel_rapier guards_rapier "
               "wind_fleuret taran_village_rapier chivalric_rapier "
               "wintry_stroke").split(),
    "dagger": ("table_knife nam_dagger dirk_of_agony ebon_dagger "
               "mate_chopper sword_breaker kitchen_knife "
               "incisive_kitchen_knife").split(),
    "curved": "scimitar saber_of_santaram_knights cutlass talwar pale_edge".split(),
    "great": "nodachi greatsword object_eraser".split(),
    "light": "muramasa_f9_pink nosada_n2".split(),
}
GRIP_ICON = {  # handle centre, px in the 64x64 icon (x, y from top)
    "sword": (11.5, 51.5), "rapier": (11.0, 52.0), "dagger": (10.5, 52.5),
    "curved": (11.5, 51.5), "great": (11.5, 51.5), "light": (11.0, 53.0),
}
SCALE = {  # (thirdperson, firstperson)
    "sword": (2.0, 1.6), "rapier": (1.8, 1.45), "dagger": (2.0, 1.6),
    "curved": (2.0, 1.6), "great": (2.0, 1.6), "light": (1.9, 1.35),
}
PLACE = {"light": 3}  # nearest upscale factor; default 4
CANVAS = 256
GRIP_MODEL = (4.0, 2.875)  # handle centre in held canvas, model units
GRID = 128  # extruded-core mask resolution

# shinki reference: grip (6,5.2) lands on the hand with these displays
REF_GRIP = (6.0, 5.2)
REF = {  # context -> (rotation, translation, scale)
    "tp": ([0, -90, 55], [-0.953, 4.667, 1.331], 2.215),
    "fp": ([0, -90, 25], [0.753, 4.009, 1.768], 1.119),
}


def rot_matrix(rx, ry, rz):
    ax, ay, az = [math.radians(a) for a in (rx, ry, rz)]
    Rx = np.array([[1, 0, 0], [0, math.cos(ax), -math.sin(ax)],
                   [0, math.sin(ax), math.cos(ax)]])
    Ry = np.array([[math.cos(ay), 0, math.sin(ay)], [0, 1, 0],
                   [-math.sin(ay), 0, math.cos(ay)]])
    Rz = np.array([[math.cos(az), -math.sin(az), 0],
                   [math.sin(az), math.cos(az), 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def hand_point(ctx):
    rot, t, s = REF[ctx]
    v = np.array([REF_GRIP[0] - 8, REF_GRIP[1] - 8, 0.0])
    return np.array(t, float) + rot_matrix(*rot) @ (s * v)


HAND = {ctx: hand_point(ctx) for ctx in REF}


def display_for(grip_model, tp_s, fp_s):
    """Display block whose grip point lands on the shinki hand point."""
    out = {}
    for ctx, s, names in (
            ("tp", tp_s, ("thirdperson_righthand", "thirdperson_lefthand")),
            ("fp", fp_s, ("firstperson_righthand", "firstperson_lefthand"))):
        rot = REF[ctx][0]
        v = np.array([grip_model[0] - 8, grip_model[1] - 8, 0.0])
        t = HAND[ctx] - rot_matrix(*rot) @ (s * v)
        t = [round(float(x), 3) for x in t]
        out[names[0]] = {"rotation": rot, "translation": t,
                         "scale": [s] * 3}
        # fix42 convention: left hand mirrors rotation, same translation
        out[names[1]] = {"rotation": [rot[0], -rot[1], -rot[2]],
                         "translation": t, "scale": [s] * 3}
    return out


def pixel_clean(icon, colors=36):
    """Hard alpha, reduced palette, dark outline: Minecraft pixel look."""
    a = np.array(icon.convert("RGBA"))
    alpha = a[:, :, 3] >= 128
    rgb = Image.fromarray(a[:, :, :3]).quantize(
        colors=colors, method=Image.MEDIANCUT).convert("RGB")
    out = np.dstack([np.array(rgb),
                     np.where(alpha, 255, 0).astype(np.uint8)])
    ring = ndimage.binary_dilation(alpha, iterations=1) & ~alpha
    out[ring] = [24, 26, 34, 255]
    return Image.fromarray(out, "RGBA")


def held_texture(name, cat):
    icon = Image.open(TEX / f"{name}.png")
    assert icon.size == (64, 64), (name, icon.size)
    clean = pixel_clean(icon)
    k = PLACE.get(cat, 4)
    big = clean.resize((64 * k, 64 * k), Image.NEAREST)
    gx, gy = GRIP_ICON[cat]
    # place so handle centre lands at GRIP_MODEL on the canvas
    ox = round(GRIP_MODEL[0] / 16 * CANVAS - gx * k)
    oy = round((16 - GRIP_MODEL[1]) / 16 * CANVAS - gy * k)
    canvas = Image.new("RGBA", (CANVAS, CANVAS), (0, 0, 0, 0))
    canvas.alpha_composite(big, (ox, oy))
    # nothing may be clipped by the canvas edge
    alpha = np.array(canvas)[:, :, 3]
    ys, xs = np.where(alpha > 0)
    assert xs.min() > 0 and xs.max() < CANVAS - 1, (name, "x clip")
    assert ys.min() > 0 and ys.max() < CANVAS - 1, (name, "y clip")
    return canvas


def greedy_rects(mask):
    used = np.zeros_like(mask)
    rects = []
    h, w = mask.shape
    for r in range(h):
        for c in range(w):
            if not mask[r, c] or used[r, c]:
                continue
            c2 = c
            while c2 + 1 < w and mask[r, c2 + 1] and not used[r, c2 + 1]:
                c2 += 1
            r2 = r
            while (r2 + 1 < h and mask[r2 + 1, c:c2 + 1].all()
                   and not used[r2 + 1, c:c2 + 1].any()):
                r2 += 1
            used[r:r2 + 1, c:c2 + 1] = True
            rects.append((c, r, c2, r2))
    return rects


def held_model(name, tex, cat):
    alpha = np.array(tex)[:, :, 3]
    elements = [
        {"from": [0, 0, 8.28], "to": [16, 16, 8.32],
         "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#all"}}},
        {"from": [0, 0, 7.68], "to": [16, 16, 7.72],
         "faces": {"north": {"uv": [16, 0, 0, 16], "texture": "#all"}}},
    ]
    small = np.array(Image.fromarray(alpha).resize((GRID, GRID),
                                                    Image.BOX))
    mask = ndimage.binary_erosion(small > 110, iterations=1)
    cell = 16.0 / GRID
    for c0, r0, c1, r1 in greedy_rects(mask):
        x0, x1 = c0 * cell, (c1 + 1) * cell
        y1, y0 = 16 - r0 * cell, 16 - (r1 + 1) * cell
        u0, u1 = c0 / GRID * 16, (c1 + 1) / GRID * 16
        v0, v1 = r0 / GRID * 16, (r1 + 1) / GRID * 16
        faces = {
            "west": {"uv": [round(u0, 3), round(v0, 3),
                            round(min(u0 + 0.3, 16), 3), round(v1, 3)],
                     "texture": "#all"},
            "east": {"uv": [round(max(u1 - 0.3, 0), 3), round(v0, 3),
                            round(u1, 3), round(v1, 3)], "texture": "#all"},
            "up": {"uv": [round(u0, 3), round(v0, 3), round(u1, 3),
                          round(min(v0 + 0.3, 16), 3)], "texture": "#all"},
            "down": {"uv": [round(u0, 3), round(max(v1 - 0.3, 0), 3),
                            round(u1, 3), round(v1, 3)], "texture": "#all"},
        }
        elements.append({"from": [round(x0, 3), round(y0, 3), 7.75],
                         "to": [round(x1, 3), round(y1, 3), 8.25],
                         "faces": faces})
    for e in elements:
        assert all(0 <= e["from"][i] < e["to"][i] <= 16 for i in range(3))
    tp_s, fp_s = SCALE[cat]
    disp = display_for(GRIP_MODEL, tp_s, fp_s)
    disp["ground"] = {"translation": [0, 2, 0], "scale": [0.7] * 3}
    disp["fixed"] = {"rotation": [0, 180, 0], "scale": [1.0] * 3}
    disp["gui"] = {"rotation": [30, 225, 0], "scale": [0.85] * 3}
    return {"textures": {"all": f"saomod:item/{name}_held",
                         "particle": f"saomod:item/{name}_held"},
            "elements": elements, "display": disp}


def update_base_model(name, cat):
    """Icon model: grip-correct display; add held override if missing."""
    path = MODEL / f"{name}.json"
    j = json.loads(path.read_text())
    gx, gy = GRIP_ICON[cat]
    grip_icon_model = (gx / 64 * 16, 16 - gy / 64 * 16)
    tp_s, fp_s = SCALE[cat]
    j["display"] = display_for(grip_icon_model, tp_s, fp_s)
    overrides = j.get("overrides", [])
    if not any(o.get("model") == f"saomod:item/{name}_held"
               for o in overrides):
        overrides.append({"predicate": {"saomod:held": 1},
                          "model": f"saomod:item/{name}_held"})
        j["overrides"] = overrides
    path.write_text(json.dumps(j, indent=2) + "\n")


def fix_silvary_left_hand():
    """Rapier/staff forms still had pre-fix42 left-hand translations."""
    for name in ("silvary_eternity_spear_held",
                 "silvary_eternity_scythe_held"):
        path = MODEL / f"{name}.json"
        j = json.loads(path.read_text())
        d = j["display"]
        for left, right in (("thirdperson_lefthand",
                             "thirdperson_righthand"),
                            ("firstperson_lefthand",
                             "firstperson_righthand")):
            d[left]["translation"] = d[right]["translation"]
        path.write_text(json.dumps(j, indent=2) + "\n")
        print(f"{name}: left-hand translation unified")


def fix_twin_wing():
    """Twin wing blade: hand point is the bar above the ring handle,
    model ~(4.8,4.6); its old display left that point off the hand
    (tp deviation 1.4 / fp 3.5 model units from the shinki reference).
    Keep its scales, compensate translations only."""
    disp = display_for((4.8, 4.6), 1.6, 1.35)
    for name in ("twin_wing_blade_held", "twin_wing_blade"):
        path = MODEL / f"{name}.json"
        j = json.loads(path.read_text())
        for k, v in disp.items():
            j["display"][k] = v
        path.write_text(json.dumps(j, indent=2) + "\n")
    print("twin_wing_blade: grip translations compensated")


def preview(results):
    cols = 7
    rows = math.ceil(len(results) / cols)
    cell = 210
    im = Image.new("RGB", (cols * cell, rows * (cell + 24) + 40),
                   (34, 38, 46))
    d = ImageDraw.Draw(im)
    d.text((10, 10), "fix96 SAO swords pixel-art held + grip marker "
           "(red = handle centre placed on hand)", fill=(255, 230, 150))
    for i, (name, cat, tex) in enumerate(results):
        x = (i % cols) * cell + 5
        y = 40 + (i // cols) * (cell + 24) + 5
        # checker background to show transparency
        for cy in range(0, cell - 10, 20):
            for cx in range(0, cell - 10, 20):
                if (cx // 20 + cy // 20) % 2:
                    d.rectangle([x + cx, y + cy, x + cx + 19, y + cy + 19],
                                fill=(52, 56, 66))
        t = tex.resize((cell - 10, cell - 10), Image.NEAREST)
        im.paste(t, (x, y), t)
        mx = x + (cell - 10) * GRIP_MODEL[0] / 16
        my = y + (cell - 10) * (16 - GRIP_MODEL[1]) / 16
        d.ellipse([mx - 8, my - 8, mx + 8, my + 8],
                  outline=(255, 40, 40), width=3)
        d.text((x, y + cell - 6), f"{name} ({cat})",
               fill=(255, 255, 160))
    im.save(ROOT / "preview_fix96_sao_pixel_grip.png")
    print("preview saved")


def main():
    results = []
    for cat, names in CATS.items():
        for name in names:
            tex = held_texture(name, cat)
            tex.save(TEX / f"{name}_held.png", optimize=True)
            model = held_model(name, tex, cat)
            (MODEL / f"{name}_held.json").write_text(
                json.dumps(model, indent=2) + "\n")
            update_base_model(name, cat)
            results.append((name, cat, tex))
            a = np.array(tex)[:, :, 3]
            semi = int(((a > 0) & (a < 255)).sum())
            print(f"{name} ({cat}) elements={len(model['elements'])} "
                  f"semi-alpha={semi}")
    fix_silvary_left_hand()
    fix_twin_wing()
    preview(results)
    print(f"total {len(results)} swords")


if __name__ == "__main__":
    main()
