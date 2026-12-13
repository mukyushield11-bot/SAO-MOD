#!/usr/bin/env python3
"""fix247: Skull Reaper looked bald from above (user screenshot).

Diagnosis: the fix169 cranium cap never reached the repository --
the rig blob in the repo is still the pre-fix169 one
(e5d1f4ac...), so in game the dark inward-shaded cranium dome is
what shows from a high camera: a big black smooth oval = bald.

Fix: rebuild the cap (v2) from the pre-fix169 backup rig
(tools/rig_fix169/skull_reaper.rig) and ship it again as a ZIP.
v2 is deliberately NOT a smooth egg dome (that would still read
as bald): low-facet ellipsoid, bone plate bands front-to-back,
dark cranial suture lines (transverse + sagittal), a segmented
sagittal crest ridge and temporal side ridges, matching the
segmented elongated skull in the supplied reference image.
No head spikes (approved), face/eyes/teeth untouched: the shell
stays above/behind the face plate (eyes y~9.1, z~5.89).

Idempotent: always reads the pre-fix169 backup, writes the rig,
renders preview_fix247_skull_reaper.png (before/after).
"""
import math, os, importlib.util
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.join(os.path.dirname(__file__), '..')
RIG = os.path.join(ROOT, 'src/main/resources/assets/saomod/rig/skull_reaper.rig')
BACKUP = os.path.join(os.path.dirname(__file__), 'rig_fix169', 'skull_reaper.rig')
FONT = '/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc'
FONTB = '/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc'

_spec = importlib.util.spec_from_file_location(
    'gen_fix169', os.path.join(os.path.dirname(__file__), 'gen_fix169.py'))
g169 = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(g169)
load, save, shade, render, hash01 = (g169.load, g169.save, g169.shade,
                                     g169.render, g169.hash01)

HEAD_JOINT = 50
CENTRE = (0.0, 9.82, 4.02)
RADII = (1.17, 1.24, 1.64)
PHI_MAX = math.radians(122)          # from +Y pole (back/sides)
FRONT_PHI_MAX = math.radians(80)     # shallower toward the face (+Z)
BONE = (228, 218, 196)
SUTURE_Z = (4.95, 4.18, 3.38)        # transverse cranial sutures


def ink_of(rgb, f=1.0):
    ink = 0
    for ch in rgb:
        ink = (ink << 8) | max(0, min(255, int(ch * f)))
    return ink


def quad(corners, ink, outward_ref=None):
    a = [corners[1][i] - corners[0][i] for i in range(3)]
    b = [corners[3][i] - corners[0][i] for i in range(3)]
    cr = [a[1] * b[2] - a[2] * b[1],
          a[2] * b[0] - a[0] * b[2],
          a[0] * b[1] - a[1] * b[0]]
    ln = math.sqrt(sum(v * v for v in cr))
    if ln < 1e-9:
        return None
    if outward_ref is not None:
        centre = [sum(p[i] for p in corners) / 4 for i in range(3)]
        outward = [centre[i] - outward_ref[i] for i in range(3)]
        if sum(cr[i] * outward[i] for i in range(3)) < 0:
            corners = [corners[0], corners[3], corners[2], corners[1]]
            cr = [-v for v in cr]
    normal = [v / ln for v in cr]
    pts = normal + [v for p in corners for v in p]
    return [ink, [float(v) for v in pts]]


def cap_point(phi, theta):
    cx, cy, cz = CENTRE
    rx, ry, rz = RADII
    return [cx + rx * math.sin(phi) * math.sin(theta),
            cy + ry * math.cos(phi),
            cz + rz * math.sin(phi) * math.cos(theta)]


def cap_quads():
    rows, cols = 10, 20          # low facet count: plates, not an egg
    quads = []
    for r in range(rows):
        for c in range(cols):
            theta0 = -math.pi + 2 * math.pi * c / cols
            theta1 = -math.pi + 2 * math.pi * (c + 1) / cols
            frontness = max(0.0, math.cos((theta0 + theta1) / 2))
            phi_max = PHI_MAX - (PHI_MAX - FRONT_PHI_MAX) * frontness ** 2
            phi0 = phi_max * r / rows
            phi1 = phi_max * (r + 1) / rows
            corners = [cap_point(phi0, theta0), cap_point(phi0, theta1),
                       cap_point(phi1, theta1), cap_point(phi1, theta0)]
            centre = [sum(p[i] for p in corners) / 4 for i in range(3)]
            # bone plate bands front-to-back + facet variation
            band = int((centre[2] - 2.3) / 0.46)
            f = (0.95 if band % 2 else 1.0) * (0.965 + 0.06 * hash01('cap247', r, c))
            # dark cranial sutures: transverse lines + sagittal groove
            if centre[1] > 9.9 and any(abs(centre[2] - z) < 0.085 for z in SUTURE_Z):
                f *= 0.86
            if centre[1] > 10.35 and abs(centre[0]) < 0.10:
                f *= 0.88
            if centre[1] < 9.6:      # lower shell a touch darker
                f *= 0.88
            q = quad(corners, ink_of(BONE, f), CENTRE)
            if q:
                quads.append(q)
    return quads


def top_y(x, z):
    """Ellipsoid top surface y at (x, z)."""
    cx, cy, cz = CENTRE
    rx, ry, rz = RADII
    t = 1.0 - ((x - cx) / rx) ** 2 - ((z - cz) / rz) ** 2
    return cy + ry * math.sqrt(max(0.0, t))


def wedge(cx, cz, half_w, half_l, base_y, height, ink, top_half_w=None):
    """Segmented crest plate: a low prism (not a spike)."""
    tw = half_w * 0.35 if top_half_w is None else top_half_w
    b = [[cx - half_w, base_y, cz - half_l], [cx + half_w, base_y, cz - half_l],
         [cx + half_w, base_y, cz + half_l], [cx - half_w, base_y, cz + half_l]]
    t = [[cx - tw, base_y + height, cz - half_l * 0.8],
         [cx + tw, base_y + height, cz - half_l * 0.8],
         [cx + tw, base_y + height, cz + half_l * 0.8],
         [cx - tw, base_y + height, cz + half_l * 0.8]]
    ref = [cx, base_y - 1.0, cz]
    faces = [
        [b[0], b[1], t[1], t[0]],   # back slope
        [b[2], b[3], t[3], t[2]],   # front slope
        [b[1], b[2], t[2], t[1]],   # right slope
        [b[3], b[0], t[0], t[3]],   # left slope
        [t[0], t[1], t[2], t[3]],   # top
    ]
    return [q for q in (quad(f, ink, ref) for f in faces) if q]


def crest_quads():
    quads = []
    # sagittal crest: 8 segmented plates front-to-back along the top
    for i in range(8):
        z = 5.30 - i * 0.40
        h = 0.16 + 0.13 * math.sin(math.pi * (i + 0.5) / 8)
        base = top_y(0.0, z) - 0.10
        f = 0.92 if i % 2 else 1.0
        quads += wedge(0.0, z, 0.17, 0.16, base, h, ink_of(BONE, f))
    # temporal ridges: small plates down each side of the cranium
    for side in (-1, 1):
        for i in range(6):
            z = 5.05 - i * 0.42
            x = side * 0.98
            base = top_y(x, z) - 0.12
            f = 0.88 if i % 2 else 0.96
            quads += wedge(x, z, 0.13, 0.17, base, 0.15,
                           ink_of(BONE, f), top_half_w=0.05)
    return quads


def preview(before, after):
    CW, CH, LABEL = 600, 600, 40
    views = [
        ('above whole (screenshot-like)', (8, 22, 13), (0, 4.5, -1), 8.5, False),
        ('above head close', (4.5, 18, 12), (0, 9.0, 4.2), 3.2, False),
        ('top head', (0.01, 26, 4.3), (0, 9, 4.3), 2.6, False),
        ('front face (unchanged check)', (2.5, 10.5, 18), (0, 9.2, 4.3), 2.6, False),
        ('back-above head', (-5, 17, -8), (0, 9.0, 4.0), 3.2, False),
    ]
    W, H = CW * 2, len(views) * (CH + LABEL) + 50
    sheet = Image.new('RGB', (W, H), (9, 11, 17))
    dr = ImageDraw.Draw(sheet)
    fb = ImageFont.truetype(FONTB, 30)
    fs = ImageFont.truetype(FONT, 26)
    dr.text((20, 10), 'fix247 skull reaper cranium cap v2 before/after',
            font=fb, fill=(235, 232, 245))
    for idx, (label, cam, target, crop, hurt) in enumerate(views):
        y0 = 50 + idx * (CH + LABEL)
        dr.text((20, y0 + 5), label, font=fb, fill=(235, 232, 245))
        for c, (cap, joints) in enumerate([('before (repo now)', before),
                                           ('after fix247', after)]):
            sheet.paste(render(joints, cam, target, crop, CW, CH, hurt),
                        (c * CW, y0 + LABEL))
            dr.text((c * CW + 14, y0 + LABEL + 10), cap, font=fs,
                    fill=(200, 200, 215) if c == 0 else (255, 220, 160))
    out = os.path.join(ROOT, 'preview_fix247_skull_reaper.png')
    sheet.save(out)
    print('saved', out, sheet.size)


def main():
    scale, before = load(BACKUP)
    _, after = load(BACKUP)
    head = after[HEAD_JOINT]
    n0 = len(head['quads'])
    cap = cap_quads()
    crest = crest_quads()
    head['quads'] = head['quads'] + cap + crest
    save(RIG, scale, after)
    print(f'head joint {HEAD_JOINT}: {n0} -> {len(head["quads"])} quads '
          f'(+{len(cap)} cap v2, +{len(crest)} crest/ridges), scale {scale}')
    # sanity: shell must stay above the eyes (y~9.1, z~5.89)
    low_front = [(p[4 + k * 3], p[5 + k * 3])
                 for _, p in cap + crest for k in range(4)
                 if p[5 + k * 3] > 5.55]
    print('added geometry with z>5.55: min y =',
          round(min(y for y, _ in low_front), 2) if low_front else None,
          '(eyes y~9.1)')
    ys = [p[4 + k * 3] for _, p in cap + crest for k in range(4)]
    print('cap top y =', round(max(ys), 2), '(head bbox top was 11.02)')
    preview(before, after)


if __name__ == '__main__':
    main()
