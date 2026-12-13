#!/usr/bin/env python3
"""fix77: Sword Golem rebuilt toward the reference (image-4280fee5):
golden floating golem, four huge curved sword arms, ribcage torso
tapering to a point, sword legs, purple diamond eyes kept.
Skeleton (parents/types/side/phase) kept so animation still drives it.
Idempotent: skeleton read from tools/rig_fix76/sword_golem.rig.
"""
import math, os, importlib.util

HERE = os.path.dirname(__file__)
ROOT = os.path.join(HERE, '..')
RIGDIR = os.path.join(ROOT, 'src/main/resources/assets/saomod/rig')
BACKUP = os.path.join(HERE, 'rig_fix76')

spec = importlib.util.spec_from_file_location(
    'g62', os.path.join(HERE, 'gen_fix62.py'))
g62 = importlib.util.module_from_spec(spec); spec.loader.exec_module(g62)
g52 = g62.g52
load, save = g52.load, g52.save
quad, tri, prism, spike = g62.quad, g62.tri, g62.prism, g62.spike

GOLD = (216, 150, 34)
GOLD_L = (248, 202, 88)
GOLD_D = (168, 116, 26)
GOLD_DD = (116, 76, 18)
EDGE = (255, 232, 150)
DARK = (46, 32, 14)
PURPLE = (176, 64, 255)
PURPLE_L = (216, 150, 255)


def P(quads, p0, p1, w0, h0, w1, h1, c=GOLD):
    prism(quads, p0, p1, w0, h0, w1, h1,
          top=GOLD_L, side=c, belly=GOLD_D)


def blade(quads, pts, widths, thick=0.22, z=0.0):
    """Curved flat blade through pts [(x,y)...], extruded in z."""
    left, right = [], []
    for i, (x, y) in enumerate(pts):
        if i == 0:
            dx, dy = pts[1][0] - x, pts[1][1] - y
        elif i == len(pts) - 1:
            dx, dy = x - pts[i - 1][0], y - pts[i - 1][1]
        else:
            dx, dy = pts[i + 1][0] - pts[i - 1][0], pts[i + 1][1] - pts[i - 1][1]
        ln = math.hypot(dx, dy) or 1.0
        nx, ny = -dy / ln, dx / ln
        w = widths[i] / 2
        left.append((x + nx * w, y + ny * w))
        right.append((x - nx * w, y - ny * w))
    for i in range(len(pts) - 1):
        for zz, c in ((z + thick / 2, GOLD), (z - thick / 2, GOLD_D)):
            quad(quads, [[left[i][0], left[i][1], zz],
                         [right[i][0], right[i][1], zz],
                         [right[i + 1][0], right[i + 1][1], zz],
                         [left[i + 1][0], left[i + 1][1], zz]], c)
        # bright cutting edge (left side) + dark spine (right side)
        quad(quads, [[left[i][0], left[i][1], z + thick / 2],
                     [left[i][0], left[i][1], z - thick / 2],
                     [left[i + 1][0], left[i + 1][1], z - thick / 2],
                     [left[i + 1][0], left[i + 1][1], z + thick / 2]], EDGE)
        quad(quads, [[right[i][0], right[i][1], z - thick / 2],
                     [right[i][0], right[i][1], z + thick / 2],
                     [right[i + 1][0], right[i + 1][1], z + thick / 2],
                     [right[i + 1][0], right[i + 1][1], z - thick / 2]], GOLD_DD)
        # centre ridge line on the front face
        mx0 = (left[i][0] + right[i][0]) / 2
        my0 = (left[i][1] + right[i][1]) / 2
        mx1 = (left[i + 1][0] + right[i + 1][0]) / 2
        my1 = (left[i + 1][1] + right[i + 1][1]) / 2
        quad(quads, [[mx0 - 0.05, my0, z + thick / 2 + 0.03],
                     [mx0 + 0.05, my0, z + thick / 2 + 0.03],
                     [mx1 + 0.05, my1, z + thick / 2 + 0.03],
                     [mx1 - 0.05, my1, z + thick / 2 + 0.03]], GOLD_L)


def disc(quads, cx, cy, r, z=0.0, c=GOLD_D):
    """Shoulder disc facing front."""
    n = 10
    for i in range(n):
        a0 = 2 * math.pi * i / n
        a1 = 2 * math.pi * (i + 1) / n
        quad(quads, [[cx, cy, z + 0.16],
                     [cx + r * math.cos(a0), cy + r * math.sin(a0), z + 0.16],
                     [cx + r * math.cos(a1), cy + r * math.sin(a1), z + 0.16],
                     [cx, cy, z + 0.16]], c)
        quad(quads, [[cx + r * math.cos(a0), cy + r * math.sin(a0), z + 0.16],
                     [cx + r * math.cos(a0), cy + r * math.sin(a0), z - 0.16],
                     [cx + r * math.cos(a1), cy + r * math.sin(a1), z - 0.16],
                     [cx + r * math.cos(a1), cy + r * math.sin(a1), z + 0.16]],
             GOLD_DD)
    disc2 = r * 0.45
    for i in range(n):
        a0 = 2 * math.pi * i / n
        a1 = 2 * math.pi * (i + 1) / n
        quad(quads, [[cx, cy, z + 0.3],
                     [cx + disc2 * math.cos(a0), cy + disc2 * math.sin(a0), z + 0.3],
                     [cx + disc2 * math.cos(a1), cy + disc2 * math.sin(a1), z + 0.3],
                     [cx, cy, z + 0.3]], GOLD_L)


def diamond(quads, cx, cy, w, h, z, c, em=False):
    quad(quads, [[cx, cy + h / 2, z], [cx + w / 2, cy, z],
                 [cx, cy - h / 2, z], [cx - w / 2, cy, z]], c, em=em,
         double=True)


def golem():
    scale, joints = load(os.path.join(BACKUP, 'sword_golem.rig'))
    for j in joints:
        j['quads'] = []
    Q = [j['quads'] for j in joints]
    pivots = {0: [0, 6.2, 0], 1: [0, 8.7, 0],
              2: [-1.5, 8.3, 0], 3: [-3.3, 9.4, 0],
              8: [1.5, 8.3, 0], 9: [3.3, 9.4, 0],
              4: [-0.7, 5.3, 0], 5: [-2.7, 4.5, 0],
              10: [0.7, 5.3, 0], 11: [2.7, 4.5, 0],
              6: [-0.45, 5.0, 0], 7: [-1.5, 4.0, 0],
              12: [0.45, 5.0, 0], 13: [1.5, 4.0, 0]}
    for i, p in pivots.items():
        joints[i]['pivot'] = [float(v) for v in p]

    # ---- torso (0): ribcage tapering to a floating point
    t = Q[0]
    P(t, [0, 8.75, 0], [0, 6.4, 0], 1.15, 1.0, 0.95, 0.9)      # spine
    P(t, [0, 6.4, 0], [0, 4.6, 0], 0.95, 0.9, 0.62, 0.62)
    spike(t, [0, 4.75, 0], [0, 3.15, 0], 0.78, rgb=GOLD)       # pointed tail
    # chest plate
    P(t, [0, 8.85, 0.18], [0, 7.55, 0.3], 1.65, 0.55, 1.25, 0.55, c=GOLD_L)
    diamond(t, 0, 8.15, 0.62, 0.95, 0.62, PURPLE, em=True)     # core gem
    diamond(t, 0, 8.15, 0.3, 0.48, 0.66, PURPLE_L, em=True)
    # ribs: arcs sweeping down/out each side
    for k, (ry, rw) in enumerate([(7.7, 2.15), (7.05, 2.0), (6.45, 1.75),
                                  (5.9, 1.45), (5.4, 1.12)]):
        for s in (-1, 1):
            pts = [(s * 0.35, ry + 0.35), (s * rw * 0.72, ry + 0.18),
                   (s * rw, ry - 0.35), (s * rw * 0.82, ry - 0.95)]
            blade(t, pts, [0.34, 0.4, 0.36, 0.1], thick=0.34, z=0.38)
            blade(t, [(x, y) for x, y in pts], [0.3, 0.36, 0.32, 0.09],
                  thick=0.3, z=-0.42)
    # back spikes
    for y, h in [(8.5, 1.0), (7.7, 0.85), (6.9, 0.7), (6.1, 0.55)]:
        spike(t, [0, y, -0.5], [0, y + h * 0.55, -1.55], 0.34, rgb=GOLD_D)
    # hip discs
    for s in (-1, 1):
        disc(t, s * 0.85, 5.25, 0.52)

    # ---- head (1): small crowned helm, purple diamond eyes
    hd = Q[1]
    P(hd, [0, 8.75, 0], [0, 9.55, 0], 1.25, 1.05, 1.05, 0.95)  # skull
    P(hd, [0, 8.8, 0.42], [0, 8.25, 0.3], 0.72, 0.4, 0.3, 0.34,
      c=GOLD_D)                                                # jaw point
    quad(hd, [[-0.46, 9.42, 0.56], [0.46, 9.42, 0.56],
              [0.4, 8.78, 0.56], [-0.4, 8.78, 0.56]], DARK, double=True)
    for s in (-1, 1):
        diamond(hd, s * 0.27, 9.18, 0.3, 0.46, 0.62, PURPLE, em=True)
        diamond(hd, s * 0.27, 9.18, 0.14, 0.22, 0.66, PURPLE_L, em=True)
        # swept horn blades
        blade(hd, [(s * 0.5, 9.55), (s * 1.05, 10.25), (s * 1.7, 10.75)],
              [0.42, 0.34, 0.06], thick=0.2)
        blade(hd, [(s * 0.62, 9.1), (s * 1.25, 9.35), (s * 1.85, 9.4)],
              [0.3, 0.24, 0.05], thick=0.16)
    diamond(hd, 0, 9.68, 0.34, 0.52, 0.56, PURPLE, em=True)    # forehead
    spike(hd, [0, 9.6, 0], [0, 10.65, -0.25], 0.4, rgb=GOLD_L)  # crown spike
    for s in (-1, 1):
        spike(hd, [s * 0.38, 9.55, 0], [s * 0.62, 10.35, -0.2], 0.3,
              rgb=GOLD)

    # ---- upper sword arms (2/3, 8/9): disc shoulder + huge curved blade
    for ju, jf, s in ((2, 3, -1), (8, 9, 1)):
        up, fo = Q[ju], Q[jf]
        disc(up, s * 1.65, 8.35, 0.78)
        P(up, [s * 1.2, 8.45, 0], [s * 3.3, 9.4, 0], 0.72, 0.72, 0.55, 0.55)
        spike(up, [s * 2.3, 8.95, 0], [s * 2.75, 10.15, 0], 0.4, rgb=GOLD_L)
        blade(fo, [(s * 3.3, 9.4), (s * 4.9, 10.15), (s * 6.15, 9.55),
                   (s * 6.85, 8.15), (s * 7.05, 6.35), (s * 6.8, 4.5),
                   (s * 6.25, 2.95)],
              [0.95, 1.15, 1.25, 1.18, 0.98, 0.66, 0.08], thick=0.3)
        disc(fo, s * 3.35, 9.42, 0.5)

    # ---- lower sword legs (4/5, 10/11): big curved blades to the floor
    for ju, jf, s in ((4, 5, -1), (10, 11, 1)):
        up, fo = Q[ju], Q[jf]
        P(up, [s * 0.7, 5.3, 0], [s * 2.7, 4.5, 0], 0.85, 0.85, 0.62, 0.62)
        blade(up, [(s * 1.15, 5.55), (s * 2.15, 6.15), (s * 3.15, 6.3)],
              [0.5, 0.44, 0.06], thick=0.2)                    # knee fin
        blade(fo, [(s * 2.7, 4.5), (s * 3.85, 3.75), (s * 4.55, 2.6),
                   (s * 4.8, 1.45), (s * 4.72, 0.55)],
              [1.0, 1.12, 0.95, 0.62, 0.07], thick=0.3)
        disc(fo, s * 2.72, 4.52, 0.46)

    # ---- inner sword legs (6/7, 12/13): smaller blades
    for ju, jf, s in ((6, 7, -1), (12, 13, 1)):
        up, fo = Q[ju], Q[jf]
        P(up, [s * 0.45, 5.0, -0.15], [s * 1.5, 4.0, -0.15],
          0.6, 0.6, 0.45, 0.45, c=GOLD_D)
        blade(fo, [(s * 1.5, 4.0), (s * 2.05, 3.0), (s * 2.3, 1.95),
                   (s * 2.28, 1.05)],
              [0.72, 0.78, 0.55, 0.06], thick=0.24, z=-0.15)

    save(os.path.join(RIGDIR, 'sword_golem.rig'), scale, joints)
    return sum(len(j['quads']) for j in joints)


if __name__ == '__main__':
    print('sword_golem rebuilt', golem())
