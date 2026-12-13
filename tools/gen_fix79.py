#!/usr/bin/env python3
"""fix79: Sword Golem gold decoration on the black face.
Eyes (thin diagonal diamonds) and body unchanged from fix78;
adds gold filigree on the dark face plate only (head joint 1).
Idempotent: reads tools/rig_fix78/sword_golem.rig."""
import math, os, importlib.util

HERE = os.path.dirname(__file__)
ROOT = os.path.join(HERE, '..')
RIGDIR = os.path.join(ROOT, 'src/main/resources/assets/saomod/rig')
BACKUP = os.path.join(HERE, 'rig_fix78')

spec = importlib.util.spec_from_file_location(
    'g62', os.path.join(HERE, 'gen_fix62.py'))
g62 = importlib.util.module_from_spec(spec); spec.loader.exec_module(g62)
g52 = g62.g52
load, save, add_plate = g52.load, g52.save, g52.add_plate

GOLD = (216, 150, 34)
GOLD_L = (248, 202, 88)
GOLD_D = (150, 100, 22)
Z = 1.135  # just in front of dark face plate (front z=1.10)


def strip(quads, p1, p2, w, c=GOLD, z=Z):
    dx, dy = p2[0] - p1[0], p2[1] - p1[1]
    n = math.hypot(dx, dy) or 1.0
    nx, ny = -dy / n * w / 2, dx / n * w / 2
    add_plate(quads, [(p1[0] + nx, p1[1] + ny), (p2[0] + nx, p2[1] + ny),
                      (p2[0] - nx, p2[1] - ny), (p1[0] - nx, p1[1] - ny)],
              z, c, thick=0.05)


def diamond(quads, cx, cy, w, h, c=GOLD_L, z=Z):
    add_plate(quads, [(cx, cy + h / 2), (cx + w / 2, cy),
                      (cx, cy - h / 2), (cx - w / 2, cy)],
              z, c, thick=0.05)


def golem():
    scale, joints = load(os.path.join(BACKUP, 'sword_golem.rig'))
    hd = joints[1]['quads']

    # jaw frame: inset outline of the dark face plate
    outline = [(-0.38, 8.96), (-0.28, 8.20), (0.0, 7.98),
               (0.28, 8.20), (0.38, 8.96)]
    for a, b in zip(outline, outline[1:]):
        strip(hd, a, b, 0.045, GOLD_D)
    # centre ridge: nose bridge down to chin diamond
    strip(hd, (0, 8.82), (0, 8.34), 0.055, GOLD_L)
    diamond(hd, 0, 8.88, 0.11, 0.20, GOLD_L)
    # mouth grill: three horizontal gold bars
    for i, y in enumerate((8.28, 8.20, 8.12)):
        w = 0.30 - i * 0.05
        strip(hd, (-w / 2, y), (w / 2, y), 0.035, GOLD)
    diamond(hd, 0, 8.02, 0.10, 0.16, GOLD_L)
    for s in (-1, 1):
        # filigree under each eye sweeping to the jaw
        strip(hd, (s * 0.10, 8.36), (s * 0.34, 8.30), 0.04, GOLD)
        strip(hd, (s * 0.34, 8.30), (s * 0.26, 8.08), 0.04, GOLD)
        strip(hd, (s * 0.13, 8.44), (s * 0.38, 8.44), 0.03, GOLD_D)
        # temple curl diamond + connector to brow
        diamond(hd, s * 0.40, 8.78, 0.09, 0.15, GOLD_L)
        strip(hd, (s * 0.36, 8.86), (s * 0.16, 8.96), 0.035, GOLD)
        # forehead lines from brow up to forehead diamond frame
        strip(hd, (s * 0.08, 8.94), (s * 0.13, 9.16), 0.04, GOLD)
        # cheek rivets
        diamond(hd, s * 0.30, 8.18, 0.07, 0.11, GOLD_L)

    save(os.path.join(RIGDIR, 'sword_golem.rig'), scale, joints)
    return sum(len(j['quads']) for j in joints)


if __name__ == '__main__':
    print('sword_golem fix79', golem())
