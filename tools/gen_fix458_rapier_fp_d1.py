#!/usr/bin/env python3
"""fix458: rapier first-person hold = D1 (tip toward the crosshair).

User (2026-12-15): D1 is close, but the grip and tip textures must
not be misaligned.  So this is ONE rigid display transform of the
whole held model -- no separate grip/blade drawing, no texture edit,
elements/UVs untouched, so grip, guard and tip stay in their exact
texture positions relative to each other.

Old FP rotation [0,-90,25] put the grip->tip axis at
(-0.30,+0.64,+0.71) in hand space: tip toward the camera, which is
why the extruded side faces loomed over the crosshair as dark slabs
(screenshot image-fabc3173.png), worst on the 13 SAO rapiers whose
FP translation was also far closer/higher than lambent_light's.

New FP rotation [0,+90,55] (right hand) mirrors the model in depth
(the same trick fix456 used for scythes): the axis becomes
(-0.58,+0.41,-0.71) -- screen direction still up-left from a
bottom-right grip, but the tip now points AWAY toward the crosshair
(D1), foreshortened instead of looming.  Left hand is the mirrored
pair [0,-90,-55] with the same translation, as elsewhere in this
project.  Translations are solved so each model's grip point lands
on the same hand point; scale is slightly smaller than before
(13 rapiers 1.031 -> 0.78, lambent_light 1.007 -> 0.76).

Scope: the 13 SAO rapier held models + lambent_light_held (the
rapier the D1 mock was based on).  Radiant Light / Silvary Eternity
are concept weapons and are not touched.  Third person, gui,
ground, fixed, base models, textures and elements are unchanged.
Idempotent: display values are absolute.
"""
import copy
import json
import math
import pathlib

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MEDIA = ROOT.parent / "user/media_library/image"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"


def rot_matrix(rx, ry, rz):
    ax, ay, az = [math.radians(a) for a in (rx, ry, rz)]
    Rx = [[1, 0, 0], [0, math.cos(ax), -math.sin(ax)],
          [0, math.sin(ax), math.cos(ax)]]
    Ry = [[math.cos(ay), 0, math.sin(ay)], [0, 1, 0],
          [-math.sin(ay), 0, math.cos(ay)]]
    Rz = [[math.cos(az), -math.sin(az), 0],
          [math.sin(az), math.cos(az), 0], [0, 0, 1]]

    def mul(A, B):
        return [[sum(A[i][k] * B[k][j] for k in range(3))
                 for j in range(3)] for i in range(3)]

    return mul(Rz, mul(Ry, Rx))


def mv(A, v):
    return [sum(A[i][k] * v[k] for k in range(3)) for i in range(3)]


def hand_pos(rot, trans, scale, point):
    """Model point (x,y in 0..16) in hand space."""
    v = [scale * (point[0] - 8), scale * (point[1] - 8), 0.0]
    r = mv(rot_matrix(*rot), v)
    return [trans[i] + r[i] for i in range(3)]


def solve_trans(rot, scale, grip, target):
    v = [scale * (grip[0] - 8), scale * (grip[1] - 8), 0.0]
    r = mv(rot_matrix(*rot), v)
    return [round(target[i] - r[i], 3) for i in range(3)]


# grip/tip in model coords (texture diagonal, grip bottom-left,
# tip top-right; measured on the held textures)
RAPIERS13 = ["plain_rapier", "iron_rapier", "steel_rapier",
             "guards_rapier", "wind_fleuret", "taran_village_rapier",
             "chivalric_rapier", "wintry_stroke", "wooden_rapier",
             "stone_rapier", "vanilla_iron_rapier", "diamond_rapier",
             "netherite_rapier"]
JOBS = {name: {"grip": (2.6, 2.8), "tip": (14.5, 14.5), "scale": 0.78}
        for name in RAPIERS13}
JOBS["lambent_light"] = {"grip": (5.3, 5.06), "tip": (14.77, 13.81),
                         "scale": 0.76}

ROT_R = [0, 90, 55]
ROT_L = [0, -90, -55]
# shared hand point for the grip: right/bottom, near the hand
# (lambent's old grip sat at ~(2.14,1.04,-1.18); D1 puts the
# grip further right/down, toward the bottom-right corner)
TARGET = [3.4, -0.1, -1.0]

# axis check: grip->tip must point up-left and AWAY (-z)
axis = mv(rot_matrix(*ROT_R), [math.sqrt(0.5), math.sqrt(0.5), 0])
assert axis[0] < 0 and axis[1] > 0 and axis[2] < -0.6, axis

changed = []
for name, job in sorted(JOBS.items()):
    path = MODELS / f"{name}_held.json"
    model = json.loads(path.read_text())
    before = copy.deepcopy(model)
    trans = solve_trans(ROT_R, job["scale"], job["grip"], TARGET)
    display = dict(model.get("display", {}))
    display["firstperson_righthand"] = {
        "rotation": ROT_R, "translation": trans,
        "scale": [job["scale"]] * 3}
    display["firstperson_lefthand"] = {
        "rotation": ROT_L, "translation": trans,
        "scale": [job["scale"]] * 3}
    model["display"] = display
    # only the two first-person entries may differ: elements, UVs,
    # textures, third person and icon contexts are byte-identical
    # in value, so grip/guard/tip texture alignment cannot shift.
    check = copy.deepcopy(model)
    check["display"] = before["display"]
    assert check == before, name
    for ctx in ("thirdperson_righthand", "thirdperson_lefthand",
                "gui", "ground", "fixed"):
        assert display.get(ctx) == before["display"].get(ctx), (name, ctx)
    # grip lands on the shared hand point; tip is far away (-z)
    grip_h = hand_pos(ROT_R, trans, job["scale"], job["grip"])
    tip_h = hand_pos(ROT_R, trans, job["scale"], job["tip"])
    assert all(abs(grip_h[i] - TARGET[i]) < 0.01 for i in range(3)), name
    assert tip_h[2] < grip_h[2] - 6, (name, tip_h)
    assert tip_h[0] < grip_h[0] and tip_h[1] > grip_h[1], (name, tip_h)
    if model != before:
        path.write_text(json.dumps(model, indent=2) + "\n")
        changed.append(name)

# wiring asserts on the landed files
for name, job in sorted(JOBS.items()):
    m = json.loads((MODELS / f"{name}_held.json").read_text())
    fp = m["display"]["firstperson_righthand"]
    assert fp["rotation"] == ROT_R and fp["scale"] == [job["scale"]] * 3
    assert m["display"]["firstperson_lefthand"]["rotation"] == ROT_L
    assert m["textures"]["all"] == f"saomod:item/{name}_held"
print("changed:", changed)

# --- preview ---------------------------------------------------------
# Project the ACTUAL held texture as one rigid plane through the new
# display transform (perspective), so the preview shows the same
# grip/guard/tip alignment the game will render.  Schematic camera,
# not an exact in-game framing.
PW, PH, HEAD = 560, 420, 78


def font(size):
    return ImageFont.truetype(FONT, size)


def bg():
    shot = Image.open(MEDIA / "image-fabc3173.png").convert("RGB")
    return shot.crop((0, 120, 560, 900)).resize((PW, PH), Image.NEAREST)


def project(point, rot, trans, scale):
    x, y, z = hand_pos(rot, trans, scale, point)
    depth = 14.0 - z            # camera 14 units in front of hand origin
    return (PW / 2 + 620 * x / depth, PH / 2 - 620 * (y - 3.4) / depth)


def warp_texture(base, tex_name, grip, tip, scale):
    """Project every opaque texture pixel through the display
    transform: one rigid plane, so grip/guard/tip cannot drift."""
    tex = Image.open(TEX / tex_name).convert("RGBA")
    if tex.width > 256:
        tex = tex.resize((256, 256), Image.NEAREST)
    trans = solve_trans(ROT_R, scale, grip, TARGET)
    out = base.convert("RGBA")
    d = ImageDraw.Draw(out)
    W, H = tex.size
    px = tex.load()
    cells = []
    for py in range(H):
        for pxx in range(W):
            r, g, b, a = px[pxx, py]
            if a < 40:
                continue
            mx = (pxx + 0.5) / W * 16
            my = 16 - (py + 0.5) / H * 16
            x, y, z = hand_pos(ROT_R, trans, scale, (mx, my))
            cells.append((z, x, y, (r, g, b, a)))
    for z, x, y, col in sorted(cells):  # far first
        depth = 14.0 - z
        sx = PW / 2 + 620 * x / depth
        sy = PH / 2 - 620 * (y - 3.4) / depth
        rad = max(1.2, 620 * (16 / W * scale) / depth * 1.7)
        d.ellipse([sx - rad, sy - rad, sx + rad, sy + rad], fill=col)
    gx, gy = project(grip, ROT_R, trans, scale)
    tx, ty = project(tip, ROT_R, trans, scale)
    d.ellipse([gx - 6, gy - 6, gx + 6, gy + 6], outline=(255, 80, 80),
              width=3)
    d.ellipse([tx - 6, ty - 6, tx + 6, ty + 6], outline=(80, 255, 160),
              width=3)
    return out.convert("RGB"), (gx, gy), (tx, ty)


def panel(label, sub, im):
    p = Image.new("RGB", (PW, PH + HEAD), (24, 24, 28))
    p.paste(im, (0, HEAD))
    d = ImageDraw.Draw(p)
    d.text((16, 8), label, font=font(27), fill=(255, 255, 255))
    d.text((16, 44), sub, font=font(19), fill=(190, 200, 215))
    cx, cy = PW // 2, HEAD + PH // 2
    d.line([(cx - 12, cy), (cx + 12, cy)], fill=(255, 255, 255), width=3)
    d.line([(cx, cy - 12), (cx, cy + 12)], fill=(255, 255, 255), width=3)
    return p


shot = Image.open(MEDIA / "image-fabc3173.png").convert("RGB")
current = shot.crop((560, 120, 1400, 900)).resize((PW, PH), Image.NEAREST)
plain, pg, pt = warp_texture(bg(), "plain_rapier_held.png",
                             JOBS["plain_rapier"]["grip"],
                             JOBS["plain_rapier"]["tip"], 0.78)
lamb, lg, lt = warp_texture(bg(), "lambent_light_held.png",
                            JOBS["lambent_light"]["grip"],
                            JOBS["lambent_light"]["tip"], 0.76)
panels = [
    panel("現状", "切先が手前・暗い板が中央を占有", current),
    panel("fix458 D1（通常レイピア）",
          "実テクスチャ一体投影・赤=柄 緑=切先", plain),
    panel("fix458 D1（ランベントライト）",
          "柄右下・切先は照準方向へ奥向き", lamb),
]
out = Image.new("RGB", (PW * 3 + 16, PH + HEAD), (10, 10, 12))
for i, p in enumerate(panels):
    out.paste(p, (i * (PW + 8), 0))
out.save(ROOT / "preview_fix458_rapier_fp_d1.png")
print("wrote", ROOT / "preview_fix458_rapier_fp_d1.png", out.size,
      "plain grip/tip px", [round(v) for v in pg + pt],
      "lambent", [round(v) for v in lg + lt])
