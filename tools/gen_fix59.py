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
            if em and ji == 1:
                rgb, em = (90, 140, 175), False   # old red eyes muted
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
    # head plates; face front after transform is z~5.0, plates sit
    # just in front of the local surface
    head = joints[1]['quads']
    for s in (-1, 1):
        tri(head, (s * 0.55, 8.95), (s * 2.15, 10.05), (s * 0.95, 8.55),
            4.55, (225, 240, 250), thick=0.20)          # swept-back horn
        tri(head, (s * 0.85, 8.55), (s * 2.35, 9.05), (s * 1.05, 8.15),
            4.50, (185, 215, 238), thick=0.18)
        add_plate(head, [(s * 0.15, 8.62), (s * 1.45, 8.86),
                         (s * 1.5, 8.55), (s * 0.28, 8.32)],
                  5.02, (80, 135, 185), thick=0.16)     # brow ridge
        ex, ey = s * 0.82, 8.12
        add_plate(head, [(ex - 0.43, ey - 0.28), (ex + 0.43, ey - 0.28),
                         (ex + 0.43, ey + 0.28), (ex - 0.43, ey + 0.28)],
                  5.06, (18, 42, 66), thick=0.12)          # dark outline
        add_plate(head, [(ex - 0.37, ey - 0.22), (ex + 0.37, ey - 0.22),
                         (ex + 0.37, ey + 0.22), (ex - 0.37, ey + 0.22)],
                  5.14, (135, 228, 255), emissive=True, thick=0.08)
        add_plate(head, [(ex - 0.12, ey - 0.12), (ex + 0.12, ey - 0.12),
                         (ex + 0.12, ey + 0.12), (ex - 0.12, ey + 0.12)],
                  5.22, (4, 6, 10), thick=0.06)            # black square
        tri(head, (s * 1.0, 7.7), (s * 2.1, 7.95), (s * 1.05, 7.35),
            4.80, (190, 222, 244), thick=0.16)          # cheek spike
        tri(head, (s * 0.30, 7.05), (s * 0.62, 7.05), (s * 0.48, 6.28),
            5.10, (250, 248, 240), thick=0.14)          # upper fang
        tri(head, (s * 0.05, 7.02), (s * 0.26, 7.02), (s * 0.16, 6.55),
            5.10, (240, 238, 230), thick=0.12)
        tri(head, (s * 0.58, 6.05), (s * 0.86, 6.10), (s * 0.74, 6.72),
            5.06, (245, 243, 235), thick=0.14)          # lower fang
        disc(head, s * 0.24, 7.42, 0.16, 5.12, (10, 18, 28), thick=0.08)
    add_plate(head, [(-0.72, 7.08), (0.72, 7.08), (0.58, 6.02),
                     (-0.58, 6.02)], 5.00, (28, 10, 18), thick=0.14)
    add_plate(head, [(-0.34, 6.28), (0.34, 6.28), (0.22, 6.02),
                     (-0.22, 6.02)], 5.08, (165, 55, 75), thick=0.10)
    tri(head, (-0.18, 6.02), (0.18, 6.02), (0, 5.55),
        4.95, (170, 210, 238), thick=0.16)              # chin spike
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
    # --- small pale face (human-like) low in the mane
    add_plate(head, [(-0.60, 9.10), (0.60, 9.10), (0.52, 8.25),
                     (0.22, 7.62), (0, 7.50), (-0.22, 7.62), (-0.52, 8.25)],
              2.52, FACE, thick=0.22)
    # fringe spikes over the forehead
    for fx in (-0.45, -0.15, 0.15, 0.45):
        tri(head, (fx - 0.17, 9.35), (fx + 0.17, 9.35), (fx, 8.78),
            2.66, HAIR, thick=0.14)
    for s in (-1, 1):
        disc(head, s * 0.28, 8.42, 0.27, 2.68, (8, 6, 12), thick=0.08)
        disc(head, s * 0.28, 8.42, 0.15, 2.74, RED, em=True, thick=0.06)
    add_plate(head, [(-0.13, 7.92), (0.13, 7.92), (0.07, 7.80),
                     (-0.07, 7.80)], 2.68, (90, 40, 48), thick=0.06)
    # --- multiple red eyes in the hair (reference arrangement)
    for (ex, ey, d, z) in [(0, 10.72, 0.46, 2.05), (-0.92, 10.42, 0.52, 2.20),
                           (0.92, 10.42, 0.52, 2.20), (-1.62, 9.72, 0.56, 2.35),
                           (1.62, 9.72, 0.56, 2.35)]:
        disc(head, ex, ey, d, z, (10, 6, 12), thick=0.12)
        disc(head, ex, ey, d * 0.52, z + 0.08, RED, em=True, thick=0.08)
        disc(head, ex, ey, d * 0.20, z + 0.13, (255, 190, 180),
             em=True, thick=0.05)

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
        disc(q, s * 4.35, ey, 0.72, 0.98, (10, 6, 12), thick=0.12, h=0.50)
        disc(q, s * 4.35, ey, 0.42, 1.06, RED, em=True, thick=0.08, h=0.30)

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
    head['quads'] = [
        [ink, p] for ink, p in head['quads']
        if max(p[3 + k * 3 + 1] for k in range(4)) <= 10.85]
    q = head['quads']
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
