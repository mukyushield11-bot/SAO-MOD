#!/usr/bin/env python3
"""fix59: Xrphan blue dragon + Radius reference redesign + Skull Reaper
no head spikes, baked into rigs.

- Xrphan: pale blue/white quadruped dragon (user reference lower
  image): huge pale wing membranes, head low/forward, open mouth
  with fangs, swept-back horns, back spikes, light-blue rectangular eyes with black square centres.
- Radius (incarnate): reference image-c22ec8d6 -- a large human-like
  figure with two arms holding spears, flashy white hair/tentacle
  decoration behind, multiple red eyes in the hair, small pale face,
  red/black robe with gold trim. Side appendage joints are recoloured
  as white hair decoration (not extra arms); only the two arm joints
  keep hands/spears, with red spear blades.
- Skull Reaper: head spikes removed, smooth skull cap (approved).

Idempotent: reads fix58 rigs from tools/rig_fix58/ (backed up on
first run), writes to the rig resource dir. Other bosses untouched.
Added plates are extruded for thickness and attached to the joint
that animates that part.
"""
import math, os, shutil, importlib.util

HERE = os.path.dirname(__file__)
ROOT = os.path.join(HERE, '..')
RIGDIR = os.path.join(ROOT, 'src/main/resources/assets/saomod/rig')
BACKUP = os.path.join(HERE, 'rig_fix58')

spec = importlib.util.spec_from_file_location(
    'g52', os.path.join(HERE, 'gen_fix50_52.py'))
g52 = importlib.util.module_from_spec(spec); spec.loader.exec_module(g52)
load, save, ink_of, add_plate = g52.load, g52.save, g52.ink_of, g52.add_plate
g = g52.g  # preview helpers (eye_shape_pts etc.)


def rgb_of(ink):
    return tuple((ink >> s) & 255 for s in (16, 8, 0)), ((ink >> 24) & 255) == 1


def disc(quads, cx, cy, d, z, rgb, em=False, thick=0.10, h=None):
    add_plate(quads, g.eye_shape_pts('round', cx, cy, d, h or d, 1),
              z, rgb, emissive=em, thick=thick)


def tri(quads, a, b, c, z, rgb, thick=0.14):
    add_plate(quads, [a, b, c], z, rgb, thick=thick)


def plate3(quads, pts, rgb, em=False):
    """Single-sided 3D polygon (fan), for side-of-head plates."""
    ink = ink_of(rgb, em)
    n = g52.normal_of(pts[0], pts[1], pts[2])
    for i in range(1, len(pts) - 1):
        tri_pts = [pts[0], pts[i], pts[i + 1]]
        quads.append([ink, list(n) + [v for p in tri_pts for v in p]
                      + list(tri_pts[2])])
        tri_b = [pts[0], pts[i + 1], pts[i]]
        quads.append([ink, [-c for c in n]
                      + [v for p in tri_b for v in p] + list(tri_b[2])])


def square(quads, cx, cy, w, z, rgb, em=False, thick=0.08, h=None):
    """fix60: square eye plate (Radius eyes are square, hair unchanged)."""
    hh = h or w
    add_plate(quads, [(cx - w / 2, cy - hh / 2), (cx + w / 2, cy - hh / 2),
                      (cx + w / 2, cy + hh / 2), (cx - w / 2, cy + hh / 2)],
              z, rgb, emissive=em, thick=thick)


# ---------------------------------------------------------------- Xrphan
def xr_transform(ji, v):
    x, y, z = v
    if ji in (2, 5):      # wings wider, tips raised
        x *= 1.28; y = 5.4 + (y - 5.4) * 1.12 + max(0, abs(x) - 6) * 0.10
    elif ji == 1:         # head low & forward
        y -= 1.15; z += 0.9; x *= 1.12
    elif ji == 0:         # body lower
        y = 2.0 + (y - 2.0) * 0.82
    elif ji in (3, 6):    # legs spread
        x *= 1.25
    elif ji in (4, 7):    # arms -> forelegs down
        y = min(y, 3.2 + (y - 3.2) * 0.35); x *= 1.15
    elif ji >= 8:         # tail raised
        y += 1.1
    return [x, y, z]


def xr_recolor(ji, rgb):
    r, gg, b = rgb
    lum = (r + gg + b) / 3
    if ji in (2, 5):
        t = max(0.0, min(1.0, lum / 200))
        return (int(165 + 70 * t), int(205 + 40 * t), int(235 + 20 * t))
    if lum > 150:
        return (min(255, int(r * 0.92 + 25)), min(255, int(gg * 0.97 + 22)), 255)
    return (int(70 + lum * 0.45), int(120 + lum * 0.55), int(175 + lum * 0.45))


def xrphan():
    scale, joints = load(os.path.join(BACKUP, 'xrphan.rig'))
    for ji, j in enumerate(joints):
        j['pivot'] = xr_transform(ji, list(j['pivot']))
        new = []
        for ink, p in j['quads']:
            rgb, em = rgb_of(ink)
            if ji == 1 and (em or rgb in ((10, 8, 14), (4, 3, 6))):
                continue          # old round eyes + sockets dropped
            elif not em:
                rgb = xr_recolor(ji, rgb)
            q = list(p)
            for k in range(4):
                q[3 + k * 3:6 + k * 3] = xr_transform(
                    ji, list(p[3 + k * 3:6 + k * 3]))
            new.append([ink_of(rgb, em), q])
        j['quads'] = new

    # huge pale wing membranes on the wing joints (flap with wings)
    for ji, s in ((2, -1), (5, 1)):
        w = joints[ji]['quads']
        add_plate(w, [(s * 1.2, 7.6), (s * 8.5, 10.6), (s * 14.5, 9.8),
                      (s * 13.2, 5.2), (s * 9.5, 6.4), (s * 5.5, 4.6),
                      (s * 1.6, 5.2)], -2.6, (208, 234, 248), thick=0.10)
        add_plate(w, [(s * 1.2, 7.6), (s * 8.5, 10.6), (s * 9.5, 6.4),
                      (s * 5.5, 4.6)], -2.48, (202, 236, 250), thick=0.08)
        for tx, ty in [(14.5, 9.8), (13.2, 5.2), (9.5, 6.4)]:
            tri(w, (s * 1.4, 7.4), (s * tx, ty), (s * 1.8, 7.0),
                -2.38, (130, 182, 218), thick=0.10)
    # back spikes (body joint)
    body = joints[0]['quads']
    for sx, sy, h in [(0, 8.9, 1.5), (0, 8.2, 1.3), (0, 7.5, 1.1)]:
        tri(body, (sx - 0.28, sy), (sx + 0.28, sy), (sx, sy + h),
            -0.6, (70, 125, 180), thick=0.22)
    # fix60: Ender-Dragon-like head (user: gag face no, ender dragon
    # face yes). Reshape the original head geometry itself: long
    # tapering snout pushed forward, jaw dropped open, then small
    # side-set eyes (light-blue rectangle + black square kept),
    # swept-back horns, teeth along the jaw. No huge front eyes,
    # no boxy front snout, no cheek spikes.
    head = joints[1]['quads']
    for ink, p in head:
        for k in range(4):
            x, y, z = p[3 + k * 3:6 + k * 3]
            t = max(0.0, min(1.0, (z - 2.6) / 2.4))
            z += 1.7 * t * t
            x *= 1.0 - 0.44 * t
            if abs(x) > 1.2:  # tame the original side spikes
                x = (1 if x > 0 else -1) * (1.2 + (abs(x) - 1.2) * 0.55)
            if y < 6.9:
                y -= 0.32 * t                      # jaw hangs open
            else:
                y = 7.85 + (y - 7.85) * (1.0 - 0.16 * t)
            p[3 + k * 3:6 + k * 3] = [x, y, z]
        # recompute the stored normal after reshaping (lighting)
        pts = [p[3 + k * 3:6 + k * 3] for k in range(4)]
        if max(pts[k][2] for k in range(4)) > 2.6:
            p[0:3] = g52.normal_of(pts[0], pts[1], pts[2])
    for s in (-1, 1):
        # swept-back horns + ear fin, set at the back of the skull
        tri(head, (s * 0.45, 9.05), (s * 2.05, 10.35), (s * 0.90, 8.60),
            3.75, (225, 240, 250), thick=0.20)
        tri(head, (s * 0.80, 8.65), (s * 2.30, 9.30), (s * 1.00, 8.20),
            3.70, (185, 215, 238), thick=0.18)
        tri(head, (s * 0.85, 8.15), (s * 2.15, 8.55), (s * 0.95, 7.45),
            3.65, (170, 208, 236), thick=0.14)     # ear fin
        # fix61: eye on the SIDE of the head, like a real lizard
        # (user: not on the front face). Light-blue rectangle +
        # black square centre, in the YZ plane on the skull side,
        # under a brow ridge. Nothing on the front of the face.
        ez, ey = 4.78, 8.34
        for (xo, zw, hh, rgb, em) in [(1.00, 0.78, 0.46, (20, 44, 68), False),
                                      (1.05, 0.68, 0.37, (135, 228, 255), True),
                                      (1.09, 0.20, 0.20, (4, 6, 10), False)]:
            plate3(head, [(s * xo, ey - hh / 2, ez - zw / 2),
                          (s * xo, ey - hh / 2, ez + zw / 2),
                          (s * xo, ey + hh / 2, ez + zw / 2),
                          (s * xo, ey + hh / 2, ez - zw / 2)], rgb, em=em)
        # brow ridge over the side eye + cheek ridge under it
        plate3(head, [(s * 0.96, ey + 0.24, ez - 0.52),
                      (s * 0.96, ey + 0.24, ez + 0.52),
                      (s * 1.10, ey + 0.38, ez + 0.30),
                      (s * 1.10, ey + 0.38, ez - 0.30)], (150, 198, 228))
        plate3(head, [(s * 0.96, ey - 0.26, ez - 0.46),
                      (s * 1.08, ey - 0.36, ez - 0.24),
                      (s * 1.08, ey - 0.36, ez + 0.24),
                      (s * 0.96, ey - 0.26, ez + 0.46)], (120, 172, 212))
        # teeth along the side of the upper jaw
        for tz in (5.15, 5.65, 6.12):
            plate3(head, [(s * 0.52, 6.92, tz), (s * 0.50, 6.92, tz + 0.34),
                          (s * 0.51, 6.52, tz + 0.17)],
                   (250, 248, 240))
        # lower fang at the front corner of the jaw
        tri(head, (s * 0.34, 6.02), (s * 0.56, 6.06), (s * 0.46, 6.62),
            6.45, (245, 243, 235), thick=0.12)
        # nostril on top of the snout tip
        add_plate(head, [(s * 0.18 - 0.055, 7.62), (s * 0.18 + 0.055, 7.62),
                         (s * 0.18 + 0.055, 7.52), (s * 0.18 - 0.055, 7.52)],
                  6.62, (52, 84, 112), thick=0.06)
    # snout top ridge running to the tip
    plate3(head, [(-0.20, 8.30, 4.45), (0.20, 8.30, 4.45),
                  (0.13, 7.80, 6.58), (-0.13, 7.80, 6.58)],
           (120, 175, 215))
    # open mouth at the snout tip: dark interior + tongue + tooth row
    add_plate(head, [(-0.40, 7.00), (0.40, 7.00), (0.34, 6.28),
                     (-0.34, 6.28)], 6.55, (28, 10, 18), thick=0.14)
    add_plate(head, [(-0.30, 6.45), (0.30, 6.45), (0.20, 6.24),
                     (-0.20, 6.24)], 6.62, (165, 55, 75), thick=0.10)
    for tx in (-0.28, -0.14, 0.0, 0.14, 0.28):
        tri(head, (tx - 0.075, 7.04), (tx + 0.075, 7.04), (tx, 6.68),
            6.66, (250, 248, 240), thick=0.10)
    tri(head, (-0.15, 6.05), (0.15, 6.05), (0, 5.68),
        6.25, (170, 210, 238), thick=0.14)          # chin spike
    save(os.path.join(RIGDIR, 'xrphan.rig'), scale, joints)
    return sum(len(j['quads']) for j in joints)


# ---------------------------------------------------------------- Radius
HAIR = (246, 249, 247); HAIR_MID = (222, 239, 237); HAIR_SH = (120, 165, 165)
HAIR_DK = (52, 96, 100); FACE = (240, 234, 228)
RED = (255, 32, 52); RED_DK = (140, 16, 34); GOLD = (232, 176, 64)


def radius_recolor(ji, rgb, em):
    r, gg, b = rgb
    lum = (r + gg + b) / 3
    if ji in (1, 2, 3, 5, 6, 7):
        # side appendages -> white hair decoration behind the figure
        if em:
            return rgb, True            # red eye spots stay
        if lum < 45:
            return HAIR_DK, False
        t = min(1.0, lum / 210)
        return (int(168 + 72 * t), int(205 + 38 * t), int(200 + 40 * t)), False
    if ji == 9:
        # head mane -> white/grey hair; old eyes muted (new ones added)
        if em:
            return HAIR_MID, False
        if lum < 40:
            return (34, 44, 50), False
        t = min(1.0, lum / 200)
        return (int(175 + 65 * t), int(205 + 38 * t), int(205 + 36 * t)), False
    if ji == 0:
        # robe: brown/orange -> deep red, gold trim kept, dark stays
        if em:
            return rgb, True
        if r > 150 and gg > 100 and b < 90:
            return GOLD, False                    # gold trim
        if r > gg + 18 and r > 55:
            return (min(255, int(r * 1.25)), int(gg * 0.38),
                    int(b * 0.45)), False         # deep red robe
        if lum > 170:
            return FACE, False                    # pale chest
        return rgb, False
    # arms (4, 8): white sleeves / red kept as-is
    return rgb, em


def incarnate():
    scale, joints = load(os.path.join(BACKUP, 'incarnate.rig'))
    for ji, j in enumerate(joints):
        new = []
        for ink, p in j['quads']:
            rgb, em = rgb_of(ink)
            rgb, em = radius_recolor(ji, rgb, em)
            new.append([ink_of(rgb, em), list(p)])
        j['quads'] = new

    # fix69: remove the flower/petal-like decoration around the face
    # (original pale collar geometry beside/below the cheeks, front
    # layer only; back hair at z<=1.0 and the mane fan added below
    # are kept).
    def petal(ink, p):
        rgb, em = rgb_of(ink)
        cc = [sum(p[3 + k * 3 + a] for k in range(4)) / 4 for a in range(3)]
        return (not em and sum(rgb) / 3 > 110 and abs(cc[0]) > 0.62
                and 6.4 < cc[1] < 9.65 and cc[2] > 1.0)
    joints[9]['quads'] = [[ink, p] for ink, p in joints[9]['quads']
                          if not petal(ink, p)]
    head = joints[9]['quads']; body = joints[0]['quads']
    for q in head:
        ink, p = q
        rgb, em = rgb_of(ink)
        cc = [sum(p[3 + k * 3 + a] for k in range(4)) / 4 for a in range(3)]
        if (not em and sum(rgb) / 3 < 45 and abs(cc[0]) < 1.45
                and 7.3 < cc[1] < 9.9 and cc[2] > 1.9):
            q[0] = ink_of(HAIR_MID)

    # --- flashy back-hair decoration: big white mane fan behind head
    # (head joint, z behind face) + long strands down both sides
    add_plate(head, [(-3.9, 9.4), (-3.2, 11.3), (-2.2, 10.9), (-1.5, 12.3),
                     (-0.6, 11.5), (0, 12.45), (0.6, 11.5), (1.5, 12.3),
                     (2.2, 10.9), (3.2, 11.3), (3.9, 9.4), (3.0, 8.4),
                     (1.5, 9.1), (-1.5, 9.1), (-3.0, 8.4)],
              0.55, HAIR_MID, thick=0.30)
    for s in (-1, 1):  # teal shadow wedges in the mane fan
        tri(head, (s * 0.4, 9.6), (s * 2.9, 11.0), (s * 1.7, 9.3),
            0.72, HAIR_SH, thick=0.16)
        tri(head, (s * 1.6, 9.4), (s * 3.7, 9.7), (s * 2.8, 8.6),
            0.72, HAIR_DK, thick=0.16)
    add_plate(head, [(-2.6, 11.2), (-1.0, 12.2), (0.9, 12.25), (2.6, 11.2),
                     (2.2, 10.1), (0, 10.7), (-2.2, 10.1)],
              0.85, HAIR, thick=0.24)
    for s in (-1, 1):
        # crown hair spikes sweeping out/up
        for (bx, by, tx, ty, w) in [(0.7, 11.3, 2.5, 12.3, 0.34),
                                    (1.5, 10.8, 3.6, 11.5, 0.36),
                                    (2.1, 10.0, 4.15, 10.2, 0.34),
                                    (2.3, 9.1, 4.25, 8.9, 0.32)]:
            tri(head, (s * bx, by - w), (s * bx, by + w), (s * tx, ty),
                0.95, HAIR, thick=0.22)
            tri(head, (s * bx, by - w), (s * tx, ty),
                (s * (bx + 0.25), by - w - 0.18), 0.90, HAIR_SH, thick=0.18)
        # long hair strands framing the face, down past the shoulders
        for i, (tx, ty, bx, by, w) in enumerate([
                (1.05, 10.3, 1.55, 6.1, 0.30), (1.55, 10.0, 2.25, 6.5, 0.34),
                (2.05, 9.6, 2.95, 7.0, 0.36), (0.62, 10.15, 0.95, 6.9, 0.22)]):
            add_plate(head, [(s * (tx - w), ty), (s * (tx + w), ty),
                             (s * bx, by)], 1.55 - i * 0.18,
                      HAIR if i % 2 == 0 else HAIR_MID, thick=0.20)
            add_plate(head, [(s * (tx + w), ty), (s * (tx + w + 0.12), ty),
                             (s * (bx + 0.10), by)], 1.53 - i * 0.18,
                      HAIR_SH, thick=0.16)
    # --- fix63: face like reference image-06d525ae -- white face,
    # red upturned (tsuri) eyes, red forehead/cheek markings, tiny
    # mouth; round red eyes in the hair, no black surrounds.
    # fix71: face outline is a rectangle (same bounds as before);
    # eyes/markings/mouth/hair unchanged.
    add_plate(head, [(-0.58, 9.18), (0.58, 9.18), (0.58, 7.52),
                     (-0.58, 7.52)],
              2.52, (250, 243, 240), thick=0.22)
    # fix69: fringe/petal spikes over the forehead removed.
    for s in (-1, 1):
        # fix73: eye is a sharp horizontal diamond (no rounding,
        # user sketch image-72778c33), outer corner slightly
        # raised. fix74: no diagonal lines inside the eye and
        # no brow line above it (removed per user).
        cx, cy, w, h = s * 0.27, 8.46, 0.205, 0.095
        pts = [(cx - s * w, cy - 0.012), (cx, cy + h),
               (cx + s * w, cy + 0.030), (cx, cy - h)]
        add_plate(head, pts, 2.62, RED, emissive=True, thick=0.06)
        # fix76: only the red diamond outline remains -- the
        # inside of the eye is filled white (smaller white
        # diamond plate in front of the red one).
        gx = sum(p[0] for p in pts) / 4; gy = sum(p[1] for p in pts) / 4
        inner = [(gx + (x - gx) * 0.68, gy + (y - gy) * 0.68)
                 for x, y in pts]
        add_plate(head, inner, 2.65, (255, 255, 255), thick=0.04)
        # fix75: diagonal forehead side slashes (sketch
        # image-5ab2dc5c: long slanted lines either side of
        # the crescents, upper-outer to lower-inner)
        add_plate(head, [(s * 0.50, 9.14), (s * 0.54, 9.12),
                         (s * 0.34, 8.82), (s * 0.30, 8.84)],
                  2.60, RED, emissive=True, thick=0.05)
        add_plate(head, [(s * 0.42, 9.16), (s * 0.45, 9.15),
                         (s * 0.30, 8.94), (s * 0.27, 8.95)],
                  2.60, RED, emissive=True, thick=0.05)
    # fix75: central forehead marking is two facing crescents
    # (sketch image-5ab2dc5c), tips pointing up/down, convex
    # sides outward, concave sides facing each other.
    import math as _math
    for s in (-1, 1):
        cx, cy, hh, w = s * 0.11, 8.90, 0.21, 0.075
        outer, inner = [], []
        for i in range(9):
            t = -1 + i * 0.25
            bulge = _math.cos(t * _math.pi / 2)
            outer.append((cx + s * w * bulge, cy + t * hh))
            inner.append((cx + s * w * 0.45 * bulge, cy + t * hh * 0.92))
        for i in range(len(outer) - 1):
            add_plate(head, [outer[i], outer[i + 1], inner[i + 1],
                             inner[i]], 2.62, RED, emissive=True,
                      thick=0.05)
    # fix65: no red slash on the left cheek (removed per user).
    # fix68: nose/mouth like the user's sketch image-cf561c2a
    # (nose vertical line, mouth horizontal line) but much
    # smaller -- barely visible unless zoomed in.
    # fix69: nose/mouth smaller and paler/thinner, like the
    # reference -- only really visible when zoomed in.
    LINE = (168, 140, 146)
    # fix70: no nose vertical line (removed per user).
    # fix72: red vertical line on the face below each eye, from
    # under the centre of each eye downward (user sketch
    # image-3e2b7fcf -- not inside the eyes, not face centre).
    for s in (-1, 1):
        add_plate(head, [(s * 0.27 - 0.016, 8.34), (s * 0.27 + 0.016, 8.34),
                         (s * 0.27 + 0.016, 7.90), (s * 0.27 - 0.016, 7.90)],
                  2.62, RED, emissive=True, thick=0.04)
    # mouth: tiny thin horizontal line, pale
    add_plate(head, [(-0.042, 7.84), (0.042, 7.84), (0.042, 7.83),
                     (-0.042, 7.83)], 2.62, LINE, thick=0.03)
    # --- round red eyes in the hair (reference), no black surround
    for (ex, ey, d, z) in [(0, 10.72, 0.42, 2.05), (-0.92, 10.42, 0.50, 2.20),
                           (0.92, 10.42, 0.50, 2.20), (-1.62, 9.72, 0.54, 2.35),
                           (1.62, 9.72, 0.54, 2.35)]:
        disc(head, ex, ey, d, z + 0.04, (215, 18, 32), em=True, thick=0.10)
        disc(head, ex - d * 0.14, ey + d * 0.16, d * 0.30, z + 0.12,
             (255, 225, 215), em=True, thick=0.05)

    # --- body: white chest, gold V trim, red shoulders, robe panel
    add_plate(body, [(-0.78, 8.05), (0.78, 8.05), (0.45, 6.55),
                     (0, 6.15), (-0.45, 6.55)], 1.72, FACE, thick=0.20)
    for s in (-1, 1):
        add_plate(body, [(s * 0.80, 8.10), (s * 0.95, 7.95),
                         (s * 0.10, 6.05), (s * 0.02, 6.28)],
                  1.80, GOLD, thick=0.12)                       # gold V
        add_plate(body, [(s * 1.05, 8.25), (s * 2.35, 7.95),
                         (s * 2.15, 6.85), (s * 1.10, 6.95)],
                  1.45, (168, 24, 40), thick=0.28)              # red shoulder
        add_plate(body, [(s * 1.05, 8.25), (s * 2.35, 7.95),
                         (s * 2.28, 7.72), (s * 1.08, 8.0)],
                  1.52, GOLD, thick=0.14)                       # shoulder trim
        # long white hair strands over the robe sides (body joint)
        for i, (tx, bx, by) in enumerate([(1.35, 1.75, 3.4),
                                          (1.85, 2.45, 4.1)]):
            add_plate(body, [(s * (tx - 0.26), 7.6), (s * (tx + 0.26), 7.6),
                             (s * bx, by)], 1.30 - i * 0.15,
                      HAIR if i == 0 else HAIR_MID, thick=0.18)
    # black robe front panel + red lines + gold hem tip
    add_plate(body, [(-1.18, 5.45), (1.18, 5.45), (1.42, 0.75),
                     (0.45, 0.42), (-0.45, 0.42), (-1.42, 0.75)],
              1.96, (22, 20, 34), thick=0.18)
    for s in (-1, 1):
        add_plate(body, [(s * 0.42, 5.35), (s * 0.56, 5.35),
                         (s * 0.72, 1.15), (s * 0.56, 1.15)],
                  2.04, RED_DK, thick=0.08)
    tri(body, (-0.42, 1.25), (0.42, 1.25), (0, 0.38), 2.04, GOLD, thick=0.10)

    # --- hair-decoration eye spots on the side appendages
    for ji, s, ey in [(1, -1, 8.85), (2, -1, 6.45), (3, -1, 4.35),
                      (5, 1, 8.85), (6, 1, 6.45), (7, 1, 4.35)]:
        q = joints[ji]['quads']
        # fix63: round red eye in the hair decoration, no black surround
        disc(q, s * 4.35, ey, 0.46, 1.02, (215, 18, 32), em=True, thick=0.10)
        disc(q, s * 4.35 - 0.07, ey + 0.08, 0.14, 1.10, (255, 225, 215),
             em=True, thick=0.05)

    # --- two arms only: red spear blades at the shaft tips
    # shaft runs diagonally out/up to (|x|~7.14, y~7.18, z~1.37)
    for ji, s in ((4, -1), (8, 1)):
        q = joints[ji]['quads']
        # blade: elongated leaf along the shaft direction
        add_plate(q, [(s * 5.85, 6.05), (s * 6.55, 6.95), (s * 7.85, 7.95),
                      (s * 7.30, 6.80), (s * 6.35, 5.90)],
                  1.52, (205, 28, 44), thick=0.16)
        add_plate(q, [(s * 6.35, 6.35), (s * 7.85, 7.95), (s * 7.05, 6.75)],
                  1.60, (255, 84, 92), thick=0.10)
        disc(q, s * 5.95, 6.12, 0.42, 1.58, GOLD, thick=0.14)  # guard
    save(os.path.join(RIGDIR, 'incarnate.rig'), scale, joints)
    return sum(len(j['quads']) for j in joints)


# ---------------------------------------------------------------- Skull
def skull_reaper():
    scale, joints = load(os.path.join(BACKUP, 'skull_reaper.rig'))
    head = joints[50]
    def centre_spike(p):
        # fix61: the bone spike between the four eyes (narrow centre
        # ridge, |x|<=0.19, y 8.7..10.2, front z>=5.2) -- remove it
        pts = [p[3 + k * 3:6 + k * 3] for k in range(4)]
        return (all(abs(q[0]) <= 0.19 for q in pts)
                and all(8.7 <= q[1] <= 10.2 for q in pts)
                and all(q[2] >= 5.2 for q in pts))
    head['quads'] = [
        [ink, p] for ink, p in head['quads']
        if not centre_spike(p)
        and max(p[3 + k * 3 + 1] for k in range(4)) <= 10.85
        # fix60: strip the square brow bars over the eyes
        # (fix50 brow plate colours, front of the eye sockets)
        and (ink & 0xffffff) not in (0x877861, 0x3c362b)]
    q = head['quads']
    # flat bone fill where the centre spike was, so no hole remains
    add_plate(q, [(-0.21, 10.08), (0.21, 10.08), (0.17, 8.82),
                  (-0.17, 8.82)], 5.52, (206, 198, 182), thick=0.16)
    add_plate(q, [(-1.02, 10.05), (-0.72, 10.72), (-0.3, 11.02),
                  (0.3, 11.02), (0.72, 10.72), (1.02, 10.05),
                  (0.78, 9.82), (-0.78, 9.82)], 5.30, (212, 205, 192),
              thick=0.30)
    add_plate(q, [(-0.72, 10.72), (-0.3, 11.02), (0.3, 11.02),
                  (0.72, 10.72), (0.45, 10.45), (-0.45, 10.45)],
              5.42, (232, 226, 212), thick=0.20)
    save(os.path.join(RIGDIR, 'skull_reaper.rig'), scale, joints)
    return sum(len(j['quads']) for j in joints)


def main():
    os.makedirs(BACKUP, exist_ok=True)
    for fn in ('xrphan.rig', 'incarnate.rig', 'skull_reaper.rig'):
        if not os.path.exists(os.path.join(BACKUP, fn)):
            shutil.copy(os.path.join(RIGDIR, fn), os.path.join(BACKUP, fn))
    print('xrphan', xrphan())
    print('incarnate', incarnate())
    print('skull_reaper', skull_reaper())
    print('other bosses untouched')


if __name__ == '__main__':
    main()
