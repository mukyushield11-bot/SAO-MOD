#!/usr/bin/env python3
"""fix78: Sword Golem body back to fix76 (fix77 rebuild reverted),
face only toward reference image-4280fee5: crowned gold helm,
swept horns, purple forehead diamond, thin diagonal diamond eyes.
Idempotent: reads tools/rig_fix76/sword_golem.rig, touches head
joint (1) only; every other joint is byte-identical to fix76."""
import math, os, importlib.util

HERE = os.path.dirname(__file__)
ROOT = os.path.join(HERE, '..')
RIGDIR = os.path.join(ROOT, 'src/main/resources/assets/saomod/rig')
BACKUP = os.path.join(HERE, 'rig_fix76')

spec = importlib.util.spec_from_file_location(
    'g62', os.path.join(HERE, 'gen_fix62.py'))
g62 = importlib.util.module_from_spec(spec); spec.loader.exec_module(g62)
g52 = g62.g52
load, save, add_plate = g52.load, g52.save, g52.add_plate
quad, prism, spike = g62.quad, g62.prism, g62.spike

GOLD = (216, 150, 34)
GOLD_L = (248, 202, 88)
GOLD_D = (150, 100, 22)
DARK = (34, 22, 40)
PURPLE = (176, 64, 255)
PURPLE_L = (232, 190, 255)
# old fix50-52 eye/forehead plate colours (incl. extruded side walls)
OLD_FACE = {0xa83cff, 0x4b1b72, 0xe8beff, 0x685572, 0xb654ff, 0xaf51f5}


def diamond(quads, cx, cy, w, h, z, c, em=False, thick=0.07):
    add_plate(quads, [(cx, cy + h / 2), (cx + w / 2, cy),
                      (cx, cy - h / 2), (cx - w / 2, cy)],
              z, c, emissive=em, thick=thick)


def thin_diagonal_eye(quads, cx, cy, side, z):
    """Thin diamond slanted like a slash: inner end low, outer end
    high (angry). Long axis 0.46, short axis 0.13."""
    ang = math.radians(38)
    ux, uy = side * math.cos(ang), math.sin(ang)   # long axis dir
    vx, vy = -uy, ux                                # short axis dir
    for length, width, c, dz in ((0.52, 0.19, (40, 16, 64), 0.0),
                                 (0.46, 0.13, PURPLE, 0.035),
                                 (0.30, 0.06, PURPLE_L, 0.06)):
        pts = [(cx + ux * length / 2, cy + uy * length / 2),
               (cx + vx * width / 2, cy + vy * width / 2),
               (cx - ux * length / 2, cy - uy * length / 2),
               (cx - vx * width / 2, cy - vy * width / 2)]
        add_plate(quads, pts, z + dz, c, emissive=True, thick=0.06)


def golem():
    scale, joints = load(os.path.join(BACKUP, 'sword_golem.rig'))
    head = joints[1]
    kept = []
    for ink, p in head['quads']:
        cy = sum(p[4 + k * 3] for k in range(4)) / 4
        cz = sum(p[5 + k * 3] for k in range(4)) / 4
        if (ink & 0xffffff) in OLD_FACE and cy < 9.35 and cz > 0.45:
            continue  # old eyes / forehead plate
        kept.append([ink, p])
    head['quads'] = kept
    hd = head['quads']

    # dark narrow face plate (pointed chin), in front of old face
    add_plate(hd, [(-0.44, 9.02), (0.44, 9.02), (0.32, 8.18),
                   (0.0, 7.90), (-0.32, 8.18)],
              1.10, DARK, thick=0.10)
    # gold brow: two slanted bars meeting low in the middle
    for s in (-1, 1):
        add_plate(hd, [(s * 0.02, 8.86), (s * 0.50, 9.10),
                       (s * 0.52, 8.94), (s * 0.04, 8.72)],
                  1.16, GOLD, thick=0.08)
        # cheek guard sweeping down/out
        add_plate(hd, [(s * 0.34, 8.62), (s * 0.58, 8.30),
                       (s * 0.44, 8.02), (s * 0.28, 8.34)],
                  1.12, GOLD_D, thick=0.08)
    # thin diagonal diamond eyes
    for s in (-1, 1):
        thin_diagonal_eye(hd, s * 0.23, 8.52, s, 1.14)
    # forehead: gold frame + purple diamond
    diamond(hd, 0, 9.30, 0.34, 0.56, 1.02, GOLD, thick=0.08)
    diamond(hd, 0, 9.30, 0.22, 0.42, 1.08, PURPLE, em=True)
    diamond(hd, 0, 9.30, 0.10, 0.20, 1.12, PURPLE_L, em=True)
    # crown spikes + swept horn blades (reference helm)
    spike(hd, [0, 9.45, 0.1], [0, 10.55, -0.15], 0.34, rgb=GOLD_L)
    for s in (-1, 1):
        spike(hd, [s * 0.34, 9.35, 0.05], [s * 0.58, 10.30, -0.2],
              0.28, rgb=GOLD)
        prism(hd, [s * 0.42, 9.05, 0.0], [s * 1.02, 9.95, -0.25],
              0.34, 0.20, 0.05, 0.05,
              top=GOLD_L, side=GOLD, belly=GOLD_D)
        prism(hd, [s * 0.48, 8.70, 0.0], [s * 1.10, 8.95, -0.2],
              0.26, 0.16, 0.04, 0.04,
              top=GOLD_L, side=GOLD, belly=GOLD_D)
    # chin spike
    spike(hd, [0, 8.05, 0.55], [0, 7.55, 0.75], 0.22, rgb=GOLD_D)

    save(os.path.join(RIGDIR, 'sword_golem.rig'), scale, joints)
    return sum(len(j['quads']) for j in joints)


if __name__ == '__main__':
    print('sword_golem fix78', golem())
