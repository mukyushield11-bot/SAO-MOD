#!/usr/bin/env python3
"""fix85: Xrphan rebuilt as the white giant dragon (reference
image-b644d593.png): bipedal, muscular, huge wing membranes, long
upright neck, swept horns, open jaw. fix84 (vanilla Ender Dragon
renderer) was reverted first; this replaces the fix62/83 quadruped
rig geometry, keeping the joint skeleton so walk / wing-flap /
tail-wave animation still drives it. Fore-leg joints (4/7) become
raised arms with clawed hands, hind-leg joints (3/6) become the
massive thighs.

Idempotent: skeleton read from tools/rig_fix83/xrphan.rig (backed
up before fix85), geometry generated fresh each run.
"""
import math, os, importlib.util

HERE = os.path.dirname(__file__)
ROOT = os.path.join(HERE, '..')
RIGDIR = os.path.join(ROOT, 'src/main/resources/assets/saomod/rig')
BACKUP = os.path.join(HERE, 'rig_fix83')

spec = importlib.util.spec_from_file_location(
    'g62', os.path.join(HERE, 'gen_fix62.py'))
g62 = importlib.util.module_from_spec(spec); spec.loader.exec_module(g62)
load, save = g62.load, g62.save
quad, tri, prism, spike, plate_yz = (g62.quad, g62.tri, g62.prism,
                                     g62.spike, g62.plate_yz)

# palette: white / pale grey-blue giant dragon
g62.TOP = TOP = (238, 243, 250)
g62.SIDE = SIDE = (198, 211, 227)
g62.BELLY = BELLY = (242, 246, 251)
g62.DARK = DARK = (138, 158, 184)
MEMBRANE = (220, 232, 244)
MEMBRANE_SH = (188, 206, 226)
BONE = (250, 248, 240)
EYE = (255, 90, 90)
MOUTH = (52, 30, 40)


def xrphan():
    scale, joints = load(os.path.join(BACKUP, 'xrphan.rig'))
    for j in joints:
        j['quads'] = []
    Q = [j['quads'] for j in joints]
    pivots = {
        0: [0, 5.0, 0], 1: [0, 8.2, 0.4],
        2: [-1.6, 8.6, -0.9], 5: [1.6, 8.6, -0.9],
        3: [-1.5, 4.2, 0], 6: [1.5, 4.2, 0],
        4: [-2.2, 7.6, 0.5], 7: [2.2, 7.6, 0.5],
        8: [0, 3.6, -1.8], 9: [0, 3.0, -3.4], 10: [0, 2.5, -5.0],
        11: [0, 2.1, -6.6], 12: [0, 1.8, -8.2], 13: [0, 1.6, -9.8],
        14: [0, 1.5, -11.4],
    }
    for i, p in pivots.items():
        joints[i]['pivot'] = [float(v) for v in p]

    # ---- torso (joint 0): upright, muscular chest + big belly
    body = Q[0]
    prism(body, [0, 2.6, -0.2], [0, 4.6, 0.1], 3.4, 2.6, 4.0, 3.1)
    prism(body, [0, 4.6, 0.1], [0, 6.6, 0.35], 4.0, 3.1, 4.3, 3.2)
    prism(body, [0, 6.6, 0.35], [0, 8.4, 0.3], 4.3, 3.2, 3.5, 2.7)
    # belly plates (front, +z)
    for y in (3.4, 4.4, 5.4, 6.4, 7.4):
        prism(body, [0, y - 0.42, 1.62], [0, y + 0.42, 1.62],
              2.5, 0.5, 2.5, 0.5, top=BELLY, side=BELLY, belly=BELLY)
    # pecs / shoulder masses
    for s in (-1, 1):
        prism(body, [s * 1.35, 7.9, 1.15], [s * 1.9, 6.9, 1.35],
              1.7, 0.9, 1.5, 0.8)
        prism(body, [s * 2.0, 8.5, -0.2], [s * 2.45, 7.5, 0.2],
              1.25, 1.5, 1.05, 1.25)
        # hip mass
        prism(body, [s * 1.7, 4.3, -0.1], [s * 2.1, 3.2, 0.1],
              1.5, 1.9, 1.3, 1.6)
    # back spines down the upright spine
    for y, h in [(8.3, 0.8), (7.3, 0.95), (6.2, 1.0), (5.1, 0.9),
                 (4.1, 0.8)]:
        spike(body, [0, y, -1.55], [0, y + h * 0.55, -2.35], 0.4)

    # ---- neck + head (joint 1): long upright neck, head held high
    head = Q[1]
    prism(head, [0, 8.1, 0.25], [0, 9.7, 0.55], 2.1, 2.2, 1.65, 1.85)
    prism(head, [0, 9.7, 0.55], [0, 11.15, 0.95], 1.65, 1.85, 1.35, 1.55)
    # throat plates
    for y, z in [(8.9, 1.5), (9.9, 1.62), (10.8, 1.78)]:
        prism(head, [0, y - 0.4, z], [0, y + 0.4, z],
              1.35, 0.42, 1.35, 0.42, top=BELLY, side=BELLY, belly=BELLY)
    # mane spikes along the back of the neck
    for y, z, h in [(8.8, -0.85, 0.85), (9.9, -0.55, 0.95),
                    (10.9, -0.1, 0.9), (11.7, 0.35, 0.8)]:
        spike(head, [0, y, z], [0, y + h * 0.6, z - 0.95], 0.38)
    # skull + snout, tilted down toward the viewer, open jaw
    prism(head, [0, 11.25, 0.85], [0, 11.75, 2.05], 1.5, 1.55, 1.25, 1.3)
    prism(head, [0, 11.62, 2.05], [0, 11.3, 3.55], 1.22, 1.05, 0.85, 0.75)
    prism(head, [0, 10.78, 1.15], [0, 10.35, 3.3], 1.05, 0.48, 0.72, 0.36,
          top=MOUTH, side=SIDE, belly=BELLY)
    quad(head, [[-0.4, 11.15, 3.5], [0.4, 11.15, 3.5],
                [0.4, 10.5, 3.5], [-0.4, 10.5, 3.5]], MOUTH, double=True)
    prism(head, [0, 10.55, 2.4], [0, 10.48, 3.42], 0.48, 0.14, 0.4, 0.12,
          top=(190, 110, 150), side=(190, 110, 150), belly=(190, 110, 150))
    for s in (-1, 1):
        # big swept horns + smaller side horns + ear fins
        spike(head, [s * 0.5, 12.45, 1.25], [s * 1.05, 13.9, -0.55], 0.42,
              rgb=BONE)
        spike(head, [s * 0.72, 12.05, 1.1], [s * 1.7, 12.7, 0.05], 0.3,
              rgb=MEMBRANE_SH)
        tri(head, [s * 0.75, 11.7, 1.3], [s * 1.85, 12.15, 0.45],
            [s * 0.78, 11.05, 1.25], MEMBRANE_SH)
        # eye on the side of the skull: red, like the reference
        plate_yz(head, s * 0.71, 11.95, 1.95, 0.4, 0.62, (40, 44, 60))
        plate_yz(head, s * 0.75, 11.95, 1.95, 0.3, 0.5, EYE, em=True)
        plate_yz(head, s * 0.79, 11.95, 1.95, 0.15, 0.15, (10, 6, 8))
        prism(head, [s * 0.66, 12.28, 1.55], [s * 0.64, 12.22, 2.45],
              0.32, 0.28, 0.28, 0.24, top=DARK, side=DARK, belly=DARK)
        plate_yz(head, s * 0.44, 11.62, 3.25, 0.13, 0.26, (90, 110, 135))
        for tz in (2.35, 2.8, 3.2):
            spike(head, [s * 0.46, 11.08, tz], [s * 0.46, 10.68, tz],
                  0.15, rgb=BONE)
        spike(head, [s * 0.33, 11.05, 3.45], [s * 0.33, 10.5, 3.45],
              0.17, rgb=BONE)
        spike(head, [s * 0.31, 10.52, 3.32], [s * 0.31, 10.95, 3.32],
              0.14, rgb=BONE)
    spike(head, [0, 12.55, 1.6], [0, 13.5, 0.85], 0.36, rgb=BONE)
    spike(head, [0, 10.32, 3.15], [0, 9.85, 2.9], 0.24, rgb=MEMBRANE_SH)

    # ---- wings (joints 2 / 5): huge membranes raised behind the back
    for ji, s in ((2, -1), (5, 1)):
        w = Q[ji]
        shoulder = [s * 1.6, 8.6, -0.9]
        elbow = [s * 6.2, 12.6, -1.7]
        wrist = [s * 10.8, 13.6, -2.3]
        tip = [s * 14.6, 11.9, -3.2]
        prism(w, shoulder, elbow, 0.95, 0.95, 0.62, 0.62)
        prism(w, elbow, wrist, 0.62, 0.62, 0.44, 0.44)
        prism(w, wrist, tip, 0.44, 0.44, 0.2, 0.2)
        spike(w, elbow, [s * 6.7, 13.55, -2.1], 0.36)
        spike(w, wrist, [s * 11.3, 14.5, -2.7], 0.32)
        trail = [[s * 13.2, 7.6, -4.2], [s * 10.4, 5.9, -4.0],
                 [s * 7.2, 4.9, -3.4], [s * 3.9, 4.7, -2.7],
                 [s * 1.8, 5.3, -2.0]]
        lead = [shoulder, elbow, wrist, tip]
        fan = lead + trail
        for i in range(1, len(fan) - 1):
            tri(w, fan[0], fan[i], fan[i + 1],
                MEMBRANE if i % 2 else MEMBRANE_SH)
        for tp in trail[:3]:
            prism(w, wrist, tp, 0.2, 0.2, 0.1, 0.1,
                  top=DARK, side=DARK, belly=DARK)
        prism(w, elbow, trail[3], 0.18, 0.18, 0.1, 0.1,
              top=DARK, side=DARK, belly=DARK)

    # ---- arms (fore joints 4 / 7): raised, clawed hands
    for ji, s in ((4, -1), (7, 1)):
        arm = Q[ji]
        shoulder = [s * 2.2, 7.6, 0.5]
        elbow = [s * 3.35, 6.15, 0.95]
        wrist = [s * 3.15, 7.15, 1.75]
        prism(arm, shoulder, elbow, 1.05, 1.15, 0.78, 0.85)
        prism(arm, elbow, wrist, 0.72, 0.78, 0.52, 0.56)
        # hand + spread claws
        prism(arm, wrist, [s * 3.2, 7.75, 2.15], 0.62, 0.5, 0.7, 0.42)
        for dx, dy in [(-0.34, 0.55), (-0.12, 0.8), (0.12, 0.8),
                       (0.34, 0.5)]:
            spike(arm, [s * 3.2 + dx, 7.8, 2.2],
                  [s * 3.2 + dx * 1.7, 7.8 + dy, 2.75], 0.17, rgb=BONE)

    # ---- legs (hind joints 3 / 6): massive thighs, bipedal stance
    for ji, s in ((3, -1), (6, 1)):
        leg = Q[ji]
        hip = [s * 1.5, 4.2, 0]
        knee = [s * 2.05, 2.45, 0.55]
        ankle = [s * 1.95, 0.8, 0.1]
        foot = [s * 1.95, 0.34, 0.75]
        prism(leg, hip, knee, 1.85, 2.1, 1.25, 1.4)
        prism(leg, knee, ankle, 1.05, 1.15, 0.72, 0.8)
        prism(leg, ankle, foot, 0.78, 0.62, 0.95, 0.48)
        for dx in (-0.38, 0.0, 0.38):
            spike(leg, [foot[0] + dx, 0.32, foot[2] + 0.35],
                  [foot[0] + dx * 1.3, 0.1, foot[2] + 1.15], 0.24,
                  rgb=BONE)

    # ---- tail (joints 8..14): low behind, tapering, spade fin
    tail_pts = [[0, 3.7, -1.7], [0, 3.05, -3.4], [0, 2.55, -5.0],
                [0, 2.15, -6.6], [0, 1.85, -8.2], [0, 1.65, -9.8],
                [0, 1.52, -11.4], [0, 1.45, -12.9]]
    tail_w = [1.9, 1.6, 1.32, 1.06, 0.84, 0.64, 0.46, 0.3]
    for i in range(7):
        seg = Q[8 + i]
        prism(seg, tail_pts[i], tail_pts[i + 1],
              tail_w[i], tail_w[i] * 1.12, tail_w[i + 1],
              tail_w[i + 1] * 1.12)
        mid = [(tail_pts[i][k] + tail_pts[i + 1][k]) / 2 for k in range(3)]
        spike(seg, [0, mid[1] + tail_w[i] * 0.52, mid[2]],
              [0, mid[1] + tail_w[i] * 0.52 + 0.66 - i * 0.06,
               mid[2] - 0.3], 0.32 - i * 0.02)
    fin = Q[14]
    for s in (-1, 1):
        tri(fin, [0, 1.52, -12.55], [s * 1.35, 2.4, -13.9],
            [s * 0.38, 1.4, -13.55], MEMBRANE_SH)
        tri(fin, [0, 1.42, -12.55], [s * 1.15, 0.72, -13.8],
            [s * 0.32, 1.35, -13.5], MEMBRANE)
    spike(fin, [0, 1.47, -12.8], [0, 1.42, -14.2], 0.32, rgb=BONE)

    save(os.path.join(RIGDIR, 'xrphan.rig'), scale, joints)
    return sum(len(j['quads']) for j in joints)


if __name__ == '__main__':
    print('xrphan rebuilt (white giant dragon)', xrphan())
