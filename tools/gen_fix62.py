#!/usr/bin/env python3
"""fix62: Xrphan rebuilt from scratch as a light-blue Ender Dragon.

User: start Xrphan over, like a light-blue Ender Dragon. The old
geometry (patched quadruped) is discarded entirely; only the joint
skeleton (parents / animation types / side / phase) is kept so the
existing walk / wing-flap / tail-wave animation still drives it.
New body plan follows the Ender Dragon: long horizontal torso,
segmented neck rising to a boxy head with a long snout and jaw,
swept-back horns, big bat wings with finger struts and scalloped
membranes, four legs with claws, and a long segmented tail with a
spade fin -- all in pale ice blue / white. Eyes stay on the sides
of the skull (light-blue rectangle + black square centre).

Radius (incarnate) fix62 change lives in gen_fix59.py: the black
surround plates around every rectangular eye are no longer added.

Idempotent: skeleton read from tools/rig_fix61/xrphan.rig (backed
up before fix62), geometry generated fresh each run. Run order:
gen_fix59.py first (Radius eyes), then gen_fix62.py (Xrphan) --
gen_fix59 alone would restore the old Xrphan.
"""
import math, os, importlib.util

HERE = os.path.dirname(__file__)
ROOT = os.path.join(HERE, '..')
RIGDIR = os.path.join(ROOT, 'src/main/resources/assets/saomod/rig')
BACKUP = os.path.join(HERE, 'rig_fix61')

spec = importlib.util.spec_from_file_location(
    'g52', os.path.join(HERE, 'gen_fix50_52.py'))
g52 = importlib.util.module_from_spec(spec); spec.loader.exec_module(g52)
load, save, ink_of = g52.load, g52.save, g52.ink_of

# palette: ice blue / white Ender Dragon
TOP = (228, 244, 253)      # back / top faces
SIDE = (188, 222, 244)     # flanks
BELLY = (232, 244, 252)    # underside
DARK = (138, 188, 226)      # ridges, horns shadow side
MEMBRANE = (238, 249, 255)
MEMBRANE_SH = (205, 233, 250)
BONE = (250, 248, 240)
EYE = (135, 228, 255)
MOUTH = (40, 26, 44)


def vsub(a, b): return [a[i] - b[i] for i in range(3)]
def vadd(a, b): return [a[i] + b[i] for i in range(3)]
def vmul(a, s): return [a[i] * s for i in range(3)]
def vcross(a, b):
    return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2],
            a[0] * b[1] - a[1] * b[0]]
def vnorm(a):
    ln = math.sqrt(sum(c * c for c in a)) or 1.0
    return [c / ln for c in a]


def quad(quads, pts, rgb, em=False, double=False):
    n = g52.normal_of(pts[0], pts[1], pts[2])
    quads.append([ink_of(rgb, em),
                  list(n) + [v for p in pts for v in p]])
    if double:
        # back face so thin plates read from both sides (solid prism
        # faces must NOT get one: coplanar darker copy z-fights)
        rev = [pts[0], pts[3], pts[2], pts[1]]
        quads.append([ink_of(tuple(int(c * 0.72) for c in rgb), em),
                      [-c for c in n] + [v for p in rev for v in p]])


def tri(quads, a, b, c, rgb, em=False, double=True):
    quad(quads, [a, b, c, c], rgb, em, double=double)


def prism(quads, p0, p1, w0, h0, w1, h1, top=TOP, side=SIDE, belly=BELLY):
    """Tapered box from p0 to p1 (Ender Dragon segment)."""
    axis = vnorm(vsub(p1, p0))
    up_hint = [0, 1, 0] if abs(axis[1]) < 0.9 else [0, 0, 1]
    right = vnorm(vcross(up_hint, axis))
    up = vnorm(vcross(axis, right))
    def corners(p, w, h):
        r, u = vmul(right, w / 2), vmul(up, h / 2)
        return [vadd(vadd(p, r), u), vadd(vsub(p, r), u),
                vsub(vsub(p, r), u), vsub(vadd(p, r), u)]  # TR TL BL BR
    a, b = corners(p0, w0, h0), corners(p1, w1, h1)
    quad(quads, [a[0], a[1], b[1], b[0]], top)          # top
    quad(quads, [a[2], a[3], b[3], b[2]], belly)        # bottom
    quad(quads, [a[3], a[0], b[0], b[3]], side)         # right
    quad(quads, [a[1], a[2], b[2], b[1]], side)         # left
    quad(quads, [a[1], a[0], a[3], a[2]], side)         # back cap
    quad(quads, [b[0], b[1], b[2], b[3]], side)         # front cap


def spike(quads, base, tip, w, rgb=DARK):
    """Four-sided pyramid spike (back spines, horns, claws, teeth)."""
    axis = vnorm(vsub(tip, base))
    up_hint = [0, 1, 0] if abs(axis[1]) < 0.9 else [0, 0, 1]
    right = vnorm(vcross(up_hint, axis))
    up = vnorm(vcross(axis, right))
    r, u = vmul(right, w / 2), vmul(up, w / 2)
    cs = [vadd(vadd(base, r), u), vadd(vsub(base, r), u),
          vsub(vsub(base, r), u), vsub(vadd(base, r), u)]
    for i in range(4):
        tri(quads, cs[i], cs[(i + 1) % 4], tip, rgb, double=False)
    quad(quads, [cs[1], cs[0], cs[3], cs[2]], rgb)


def plate_yz(quads, x, cy, cz, hh, zw, rgb, em=False):
    quad(quads, [[x, cy - hh / 2, cz - zw / 2], [x, cy - hh / 2, cz + zw / 2],
                 [x, cy + hh / 2, cz + zw / 2], [x, cy + hh / 2, cz - zw / 2]],
         rgb, em, double=True)


def xrphan():
    scale, joints = load(os.path.join(BACKUP, 'xrphan.rig'))
    for j in joints:
        j['quads'] = []
    Q = [j['quads'] for j in joints]
    pivots = {
        0: [0, 5.4, 0], 1: [0, 6.3, 2.5],
        2: [-1.3, 6.9, -0.3], 5: [1.3, 6.9, -0.3],
        3: [-1.15, 4.7, -1.8], 6: [1.15, 4.7, -1.8],
        4: [-1.05, 4.8, 1.5], 7: [1.05, 4.8, 1.5],
        8: [0, 5.8, -2.4], 9: [0, 5.75, -3.9], 10: [0, 5.6, -5.4],
        11: [0, 5.4, -6.9], 12: [0, 5.15, -8.4], 13: [0, 4.9, -9.9],
        14: [0, 4.65, -11.4],
    }
    for i, p in pivots.items():
        joints[i]['pivot'] = [float(v) for v in p]

    # ---- torso (joint 0): long horizontal body, chest to hips
    body = Q[0]
    prism(body, [0, 5.9, 2.7], [0, 6.0, 1.2], 1.9, 2.3, 2.7, 2.9)
    prism(body, [0, 6.0, 1.2], [0, 6.05, -1.2], 2.7, 2.9, 2.5, 2.7)
    prism(body, [0, 6.05, -1.2], [0, 5.85, -2.6], 2.5, 2.7, 1.7, 2.0)
    # belly plates
    for z in (1.9, 1.0, 0.1, -0.8, -1.7):
        prism(body, [0, 4.62, z + 0.42], [0, 4.62, z - 0.42],
              1.7, 0.34, 1.7, 0.34, top=BELLY, side=BELLY, belly=BELLY)
    # back spines, Ender Dragon style, shrinking toward the tail
    for z, y, h in [(2.3, 7.15, 0.85), (1.5, 7.45, 1.15), (0.6, 7.5, 1.3),
                    (-0.3, 7.45, 1.25), (-1.2, 7.35, 1.05), (-2.0, 7.0, 0.85)]:
        spike(body, [0, y, z], [0, y + h, z - 0.28], 0.42)
    # shoulder / hip humps where wings and legs attach
    for s in (-1, 1):
        prism(body, [s * 1.05, 6.9, 0.35], [s * 1.45, 6.95, -0.75],
              0.95, 1.15, 0.8, 1.0)
        prism(body, [s * 1.0, 5.6, -1.35], [s * 1.3, 5.2, -2.2],
              0.95, 1.5, 0.8, 1.2)

    # ---- neck + head (joint 1)
    head = Q[1]
    prism(head, [0, 6.05, 2.3], [0, 6.55, 3.6], 1.75, 2.1, 1.45, 1.8)
    prism(head, [0, 6.55, 3.6], [0, 7.15, 4.8], 1.45, 1.8, 1.25, 1.55)
    for z, y, h in [(2.9, 7.35, 0.7), (3.8, 7.75, 0.65), (4.6, 8.05, 0.55)]:
        spike(head, [0, y, z], [0, y + h, z - 0.35], 0.34)
    # skull + long snout + dropped jaw (Ender Dragon head)
    prism(head, [0, 7.35, 4.7], [0, 7.45, 6.1], 1.55, 1.5, 1.35, 1.3)
    prism(head, [0, 7.3, 6.1], [0, 7.12, 7.95], 1.3, 1.05, 0.92, 0.78)
    prism(head, [0, 6.52, 5.0], [0, 6.34, 7.8], 1.15, 0.5, 0.8, 0.38,
          top=MOUTH, side=SIDE, belly=BELLY)
    # mouth interior + tongue
    quad(head, [[-0.42, 6.86, 7.9], [0.42, 6.86, 7.9],
                [0.42, 6.52, 7.9], [-0.42, 6.52, 7.9]], MOUTH, double=True)
    prism(head, [0, 6.58, 6.9], [0, 6.56, 7.85], 0.5, 0.14, 0.42, 0.12,
          top=(190, 110, 150), side=(190, 110, 150), belly=(190, 110, 150))
    for s in (-1, 1):
        # swept-back horns + ear fins
        spike(head, [s * 0.52, 8.15, 5.15], [s * 0.95, 9.15, 3.55], 0.4,
              rgb=(226, 242, 252))
        spike(head, [s * 0.72, 7.85, 5.0], [s * 1.55, 8.35, 4.1], 0.3,
              rgb=MEMBRANE_SH)
        tri(head, [s * 0.78, 7.55, 5.2], [s * 1.75, 7.75, 4.35],
            [s * 0.8, 6.95, 5.15], MEMBRANE_SH)
        # eye on the side of the skull: light-blue rectangle + black square
        plate_yz(head, s * 0.79, 7.68, 5.72, 0.44, 0.72, (24, 52, 78))
        plate_yz(head, s * 0.83, 7.68, 5.72, 0.34, 0.6, EYE, em=True)
        plate_yz(head, s * 0.87, 7.68, 5.72, 0.17, 0.17, (4, 6, 10))
        # brow ridge above the eye
        prism(head, [s * 0.72, 7.98, 5.25], [s * 0.7, 7.95, 6.25],
              0.34, 0.3, 0.3, 0.26, top=DARK, side=DARK, belly=DARK)
        # nostril on the snout
        plate_yz(head, s * 0.47, 7.42, 7.55, 0.14, 0.3, (52, 84, 112))
        # upper teeth along the jaw line + front fangs
        for tz in (6.35, 6.85, 7.3):
            spike(head, [s * 0.5, 6.82, tz], [s * 0.5, 6.42, tz], 0.16,
                  rgb=BONE)
        spike(head, [s * 0.36, 6.8, 7.82], [s * 0.36, 6.3, 7.82], 0.18,
              rgb=BONE)
        spike(head, [s * 0.34, 6.5, 7.7], [s * 0.34, 6.92, 7.7], 0.15,
              rgb=BONE)
    spike(head, [0, 8.2, 5.5], [0, 8.95, 4.85], 0.36, rgb=(226, 242, 252))
    spike(head, [0, 6.3, 7.55], [0, 5.9, 7.3], 0.26, rgb=MEMBRANE_SH)

    # ---- wings (joints 2 / 5): arm + finger struts + scalloped membrane
    for ji, s in ((2, -1), (5, 1)):
        w = Q[ji]
        shoulder = [s * 1.3, 6.9, -0.3]
        elbow = [s * 5.6, 9.5, -1.1]
        wrist = [s * 10.6, 10.7, -1.9]
        tip = [s * 15.0, 9.7, -3.6]
        prism(w, shoulder, elbow, 0.85, 0.85, 0.6, 0.6)
        prism(w, elbow, wrist, 0.6, 0.6, 0.42, 0.42)
        prism(w, wrist, tip, 0.42, 0.42, 0.2, 0.2)
        spike(w, elbow, [s * 6.1, 10.45, -1.55], 0.34)      # elbow claw
        spike(w, wrist, [s * 11.0, 11.55, -2.3], 0.3)       # wrist claw
        trail = [[s * 13.4, 6.6, -5.0], [s * 10.2, 5.5, -4.7],
                 [s * 6.8, 4.9, -3.9], [s * 3.4, 4.85, -3.0],
                 [s * 1.5, 5.1, -2.3]]
        # membrane fan: leading edge shoulder-elbow-wrist-tip, then trail
        lead = [shoulder, elbow, wrist, tip]
        fan = lead + trail
        for i in range(1, len(fan) - 1):
            tri(w, fan[0], fan[i], fan[i + 1],
                MEMBRANE if i % 2 else MEMBRANE_SH)
        # finger struts from the wrist to each trailing point
        for tp in trail[:3]:
            prism(w, wrist, tp, 0.2, 0.2, 0.1, 0.1,
                  top=DARK, side=DARK, belly=DARK)
        prism(w, elbow, trail[3], 0.18, 0.18, 0.1, 0.1,
              top=DARK, side=DARK, belly=DARK)

    # ---- legs: fore (4 / 7) and hind (3 / 6), Ender Dragon stance
    for ji, s, hip, knee, ankle, foot in [
            (4, -1, [-1.05, 4.8, 1.5], [-1.35, 2.9, 1.75],
             [-1.3, 0.85, 1.45], [-1.3, 0.32, 1.95]),
            (7, 1, [1.05, 4.8, 1.5], [1.35, 2.9, 1.75],
             [1.3, 0.85, 1.45], [1.3, 0.32, 1.95]),
            (3, -1, [-1.15, 4.7, -1.8], [-1.55, 3.0, -2.25],
             [-1.45, 0.85, -1.75], [-1.45, 0.32, -1.3]),
            (6, 1, [1.15, 4.7, -1.8], [1.55, 3.0, -2.25],
             [1.45, 0.85, -1.75], [1.45, 0.32, -1.3])]:
        leg = Q[ji]
        prism(leg, hip, knee, 1.05, 1.25, 0.72, 0.85)
        prism(leg, knee, ankle, 0.68, 0.78, 0.5, 0.58)
        prism(leg, ankle, foot, 0.55, 0.5, 0.72, 0.42)
        for dx in (-0.3, 0.0, 0.3):
            spike(leg, [foot[0] + dx, 0.3, foot[2] + 0.28],
                  [foot[0] + dx * 1.25, 0.1, foot[2] + 0.95], 0.2, rgb=BONE)

    # ---- tail (joints 8..14): segmented, tapering, spade fin at the end
    tail_pts = [[0, 5.85, -2.5], [0, 5.78, -4.0], [0, 5.62, -5.5],
                [0, 5.42, -7.0], [0, 5.18, -8.5], [0, 4.92, -10.0],
                [0, 4.68, -11.5], [0, 4.5, -12.9]]
    tail_w = [1.55, 1.3, 1.08, 0.88, 0.7, 0.54, 0.4, 0.26]
    for i in range(7):
        seg = Q[8 + i]
        prism(seg, tail_pts[i], tail_pts[i + 1],
              tail_w[i], tail_w[i] * 1.12, tail_w[i + 1], tail_w[i + 1] * 1.12)
        mid = vmul(vadd(tail_pts[i], tail_pts[i + 1]), 0.5)
        spike(seg, [0, mid[1] + tail_w[i] * 0.52, mid[2]],
              [0, mid[1] + tail_w[i] * 0.52 + 0.62 - i * 0.06, mid[2] - 0.3],
              0.3 - i * 0.02)
    fin = Q[14]
    for s in (-1, 1):
        tri(fin, [0, 4.55, -12.55], [s * 1.25, 5.35, -13.9],
            [s * 0.35, 4.35, -13.55], MEMBRANE_SH)
        tri(fin, [0, 4.45, -12.55], [s * 1.05, 3.75, -13.8],
            [s * 0.3, 4.3, -13.5], MEMBRANE)
    spike(fin, [0, 4.5, -12.8], [0, 4.45, -14.15], 0.3, rgb=BONE)

    save(os.path.join(RIGDIR, 'xrphan.rig'), scale, joints)
    return sum(len(j['quads']) for j in joints)


if __name__ == '__main__':
    print('xrphan rebuilt', xrphan())
