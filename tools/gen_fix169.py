#!/usr/bin/env python3
"""fix169: Skull Reaper head looked missing from above.

The head geometry (joint 50) was present in the rig and in the repo
(blob e5d1f4ac, same as local), and the face/eyes render from the
front. But the cranium top is a dark, inward-shaded dome: from a
high camera (the user's screenshot, hurt-flash red) it reads as a
hollow disc with no head on the torso.

Fix: bake a solid bone-coloured cranium cap into joint 50 -- an
ellipsoid dome with outward normals covering the top/back of the
skull. It sits behind the face plate (eyes at z~5.7 stay in front)
so the approved front face (round four eyes, no head spikes, no
between-eyes spike) is unchanged, while top / side / back views
now clearly show a skull.

Idempotent: the pre-fix rig is backed up to tools/rig_fix169/ on
first run and always read from there.
Also renders preview_fix169_skull_reaper.png (before/after:
front, above-front like the screenshot, top, and hurt-red above).
"""
import struct, math, os, shutil, hashlib
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.join(os.path.dirname(__file__), '..')
RIG = os.path.join(ROOT, 'src/main/resources/assets/saomod/rig/skull_reaper.rig')
BACKUP_DIR = os.path.join(os.path.dirname(__file__), 'rig_fix169')
BACKUP = os.path.join(BACKUP_DIR, 'skull_reaper.rig')
FONT = '/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc'
FONTB = '/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc'

HEAD_JOINT = 50
# Cranium cap ellipsoid (rig units). Head bbox before fix:
# x +-1.20, y 7.80..11.02, z 2.81..5.92; eyes z~5.68, teeth z~5.7.
CENTRE = (0.0, 9.85, 4.10)
RADII = (1.08, 1.12, 1.50)
# Only the upper shell (phi from top pole down past the equator a
# little at the back/sides); the front-lower part is left open so
# the face plate, eyes and teeth are never covered.
PHI_MAX = math.radians(118)          # from +Y pole
FRONT_PHI_MAX = math.radians(82)     # shallower toward the face (+Z)


def load(path):
    d = open(path, 'rb').read(); o = [0]
    def f():
        v = struct.unpack_from('>f', d, o[0])[0]; o[0] += 4; return v
    def i():
        v = struct.unpack_from('>i', d, o[0])[0]; o[0] += 4; return v
    scale = f(); joints = []
    for _ in range(i()):
        parent, typ = i(), i()
        side, phase, x, y, z = f(), f(), f(), f(), f()
        quads = []
        for _ in range(i()):
            ink = i(); pts = [f() for _ in range(15)]
            quads.append([ink, pts])
        joints.append(dict(parent=parent, type=typ, side=side,
                           phase=phase, pivot=[x, y, z], quads=quads))
    assert o[0] == len(d), (path, o[0], len(d))
    return scale, joints


def save(path, scale, joints):
    out = [struct.pack('>f', scale), struct.pack('>i', len(joints))]
    for j in joints:
        out.append(struct.pack('>ii', j['parent'], j['type']))
        out.append(struct.pack('>fffff', j['side'], j['phase'], *j['pivot']))
        out.append(struct.pack('>i', len(j['quads'])))
        for ink, pts in j['quads']:
            out.append(struct.pack('>i', ink))
            out.append(struct.pack('>15f', *pts))
    open(path, 'wb').write(b''.join(out))


def hash01(*vals):
    h = hashlib.md5(repr(vals).encode()).digest()
    return int.from_bytes(h[:4], 'big') / 2**32


def cap_point(phi, theta):
    """phi from +Y pole, theta around Y (0 = +Z front)."""
    cx, cy, cz = CENTRE
    rx, ry, rz = RADII
    return [cx + rx * math.sin(phi) * math.sin(theta),
            cy + ry * math.cos(phi),
            cz + rz * math.sin(phi) * math.cos(theta)]


def cap_quads():
    rows, cols = 14, 28
    quads = []
    bone = (226, 216, 192)
    for r in range(rows):
        for c in range(cols):
            theta0 = -math.pi + 2 * math.pi * c / cols
            theta1 = -math.pi + 2 * math.pi * (c + 1) / cols
            # front (+Z, theta~0) gets a shallower shell
            frontness = max(0.0, math.cos((theta0 + theta1) / 2))
            phi_max = PHI_MAX - (PHI_MAX - FRONT_PHI_MAX) * frontness ** 2
            phi0 = phi_max * r / rows
            phi1 = phi_max * (r + 1) / rows
            corners = [cap_point(phi0, theta0), cap_point(phi0, theta1),
                       cap_point(phi1, theta1), cap_point(phi1, theta0)]
            # outward normal from winding; flip if it points inward
            a = [corners[1][i] - corners[0][i] for i in range(3)]
            b = [corners[3][i] - corners[0][i] for i in range(3)]
            cr = [a[1] * b[2] - a[2] * b[1],
                  a[2] * b[0] - a[0] * b[2],
                  a[0] * b[1] - a[1] * b[0]]
            ln = math.sqrt(sum(v * v for v in cr))
            if ln < 1e-9:
                continue
            centre = [sum(p[i] for p in corners) / 4 for i in range(3)]
            outward = [centre[i] - CENTRE[i] for i in range(3)]
            if sum(cr[i] * outward[i] for i in range(3)) < 0:
                corners = [corners[0], corners[3], corners[2], corners[1]]
                cr = [-v for v in cr]
            normal = [v / ln for v in cr]
            # slight per-facet bone tint variation, darker low/back
            f = 0.88 + 0.18 * hash01('cap', r, c)
            ink = 0
            for ch in bone:
                ink = (ink << 8) | max(0, min(255, int(ch * f)))
            pts = normal + [v for p in corners for v in p]
            quads.append([ink, [float(v) for v in pts]])
    return quads


# ---------- preview rendering (same shading family as BossRenderer) ----------
def shade(ink, n, hurt=False):
    emissive = ((ink >> 24) & 255) == 1
    r, g, b = (ink >> 16) & 255, (ink >> 8) & 255, ink & 255
    def curve(v):
        v = 255.0 * (v / 255.0) ** 1.45
        return max(0.0, min(255.0, (v - 110) * 1.30 + 110))
    r, g, b = curve(r), curve(g), curve(b)
    mean = (r + g + b) / 3
    r, g, b = [max(0.0, min(255.0, mean + (v - mean) * 1.5)) for v in (r, g, b)]
    if emissive:
        mx = max(r, g, b, 1.0)
        r, g, b = [min(255.0, v / mx * 255.0) for v in (r, g, b)]
    else:
        dot = max(0.0, n[0] * -0.35 + n[1] * 0.82 + n[2] * 0.45)
        f = 0.34 + 0.85 * dot
        rim = max(0.0, abs(n[0]) - 0.55) * 0.55
        r = min(255.0, r * f + 90 * rim)
        g = min(255.0, g * f + 110 * rim)
        b = min(255.0, b * f + 150 * rim)
    if hurt:
        g, b = g * 110 / 255, b * 110 / 255
    return (int(r), int(g), int(b))


def render(joints, cam, target, crop, W, H, hurt=False):
    f = [target[i] - cam[i] for i in range(3)]
    ln = math.sqrt(sum(v * v for v in f)); f = [v / ln for v in f]
    # right = f x up(0,1,0) = (-f[2], 0, f[0])
    r = [-f[2], 0.0, f[0]]
    ln = math.sqrt(sum(v * v for v in r)) or 1.0
    r = [v / ln for v in r]
    u = [r[1] * f[2] - r[2] * f[1],
         r[2] * f[0] - r[0] * f[2],
         r[0] * f[1] - r[1] * f[0]]
    polys = []
    for j in joints:
        for ink, pts in j['quads']:
            vs = []
            for k in range(4):
                v = pts[3 + k * 3:6 + k * 3]
                d = [v[i] - target[i] for i in range(3)]
                vs.append((sum(d[i] * r[i] for i in range(3)),
                           sum(d[i] * u[i] for i in range(3)),
                           sum(d[i] * f[i] for i in range(3))))
            polys.append((sum(v[2] for v in vs) / 4, vs,
                          shade(ink, pts[0:3], hurt)))
    img = Image.new('RGB', (W, H), (13, 15, 22))
    dr = ImageDraw.Draw(img)
    s = min(W, H) / (crop * 2)
    for _, vs, col in sorted(polys, key=lambda t: -t[0]):
        dr.polygon([(W / 2 + v[0] * s, H / 2 - v[1] * s) for v in vs],
                   fill=col)
    return img


def preview(before, after):
    CW, CH, LABEL = 600, 600, 40
    views = [
        ('front face', (3, 9.5, 18), (0, 9.2, 4.3), 2.6, False),
        ('above-front whole (screenshot-like, hurt red)',
         (7, 20, 15), (0, 4.5, -1), 8.5, True),
        ('above-front head close (hurt red)',
         (4, 17, 13), (0, 8.8, 4.2), 3.4, True),
        ('top head', (0.01, 26, 4.3), (0, 9, 4.3), 2.6, False),
    ]
    W, H = CW * 2, len(views) * (CH + LABEL) + 50
    sheet = Image.new('RGB', (W, H), (9, 11, 17))
    dr = ImageDraw.Draw(sheet)
    fb = ImageFont.truetype(FONTB, 30)
    fs = ImageFont.truetype(FONT, 26)
    dr.text((20, 10), 'fix169 skull reaper cranium cap before/after',
            font=fb, fill=(235, 232, 245))
    for idx, (label, cam, target, crop, hurt) in enumerate(views):
        y0 = 50 + idx * (CH + LABEL)
        dr.text((20, y0 + 5), label, font=fb, fill=(235, 232, 245))
        for c, (cap, joints) in enumerate([('before', before),
                                           ('after', after)]):
            sheet.paste(render(joints, cam, target, crop, CW, CH, hurt),
                        (c * CW, y0 + LABEL))
            dr.text((c * CW + 14, y0 + LABEL + 10), cap, font=fs,
                    fill=(200, 200, 215) if c == 0 else (255, 220, 160))
    out = os.path.join(ROOT, 'preview_fix169_skull_reaper.png')
    sheet.save(out)
    print('saved', out, sheet.size)


def main():
    os.makedirs(BACKUP_DIR, exist_ok=True)
    if not os.path.exists(BACKUP):
        shutil.copyfile(RIG, BACKUP)
        print('backed up pre-fix rig to', BACKUP)
    scale, before = load(BACKUP)
    scale2, after = load(BACKUP)
    head = after[HEAD_JOINT]
    n0 = len(head['quads'])
    cap = cap_quads()
    head['quads'] = head['quads'] + cap
    save(RIG, scale2, after)
    print(f'head joint {HEAD_JOINT}: {n0} -> {len(head["quads"])} quads '
          f'(+{len(cap)} cranium cap), scale {scale2}')
    # sanity: cap must not cover the eyes (z~5.68) or teeth
    cap_z = max(p[5 + k * 3] for _, p in cap for k in range(4)
                if p[4 + k * 3] < 10.4)
    print('cap max z below y=10.4:', round(cap_z, 2), '(eyes at z~5.68)')
    preview(before, after)


if __name__ == '__main__':
    main()
