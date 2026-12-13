#!/usr/bin/env python3
"""fix50-52: boss faces + Fatal Scythe v3 (fix55 black round socket + red centre eyes), baked into rigs.

User decisions: Fatal eye variant B (red dot glow, no black pupil);
scythe shape/grip stay current (no v3 oversized scythe, no new bone
arms) -- the whole rig incl. scythe scales uniformly so the grip is
unchanged relative to the body. Mouth (fix53): even skull dentition
in an eerie grin, corners up (Minecraft skull painting reference).
fix54: dentition is volumetric, not a flat plate -- upper/lower
teeth are individual tapered boxes following a U-shaped dental arch
that wraps back along the jaw, so the tooth row reads in 3D from
front, diagonal and profile views (skull profile reference).
Other bosses get the fix50 faces; Sword Golem purple
diamond eyes. Kagachi and Abyssal Horror rigs untouched.
fix58: every non-Golem boss eye is round like Fatal Scythe --
black round socket + smaller glowing centre in the character
colour (brows/fangs kept). Sword Golem keeps purple diamonds;
Kagachi, Abyssal Horror and Fatal Scythe unchanged.
Idempotent: reads originals from tools/rig_fix49/ (backed up on
first run), writes to the rig resource dir. Added plates are
extruded (front/back/side walls) so they have thickness from the side,
and are attached to the head/body joint so animation carries them.
"""
import struct, math, os, shutil, importlib.util
import numpy as np

HERE = os.path.dirname(__file__)
ROOT = os.path.join(HERE, '..')
RIGDIR = os.path.join(ROOT, 'src/main/resources/assets/saomod/rig')
BACKUP = os.path.join(HERE, 'rig_fix49')
spec = importlib.util.spec_from_file_location(
    'g50', os.path.join(HERE, 'gen_fix50_face_preview.py'))
g = importlib.util.module_from_spec(spec); spec.loader.exec_module(g)

HEAD = {'xrphan': 1, 'illfang': 5, 'illfang2': 5, 'fatal_scythe': 1,
        'skull_reaper': 50, 'gleam_eyes': 5, 'incarnate': 9,
        'nicholas': 5, 'sword_golem': 1}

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
        joints.append(dict(parent=parent, type=typ, side=side, phase=phase,
                           pivot=[x, y, z], quads=quads))
    assert o[0] == len(d)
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

def ink_of(rgb, emissive=False):
    r, gg, b = [max(0, min(255, int(c))) for c in rgb]
    return ((1 if emissive else 0) << 24) | (r << 16) | (gg << 8) | b

def bright(rgb, f=1.35):
    return tuple(min(255, int(c * f)) for c in rgb)

def normal_of(a, b, c):
    n = np.cross(np.array(b) - np.array(a), np.array(c) - np.array(a))
    ln = np.linalg.norm(n)
    return list(n / ln) if ln > 1e-9 else [0.0, 0.0, 1.0]

def add_plate(quads, pts2, z, rgb, emissive=False, thick=0.12):
    """Extruded polygon plate facing +z (front/back/side walls)."""
    if len(pts2) < 3:
        return
    front = [[x, y, z] for x, y in pts2]
    back = [[x, y, z - thick] for x, y in pts2]
    ink = ink_of(rgb, emissive)
    side_ink = ink_of(tuple(int(c * 0.45) for c in rgb), emissive)
    # front fan (normal +z; ensure CCW when viewed from +z)
    area = sum(pts2[i][0] * pts2[(i + 1) % len(pts2)][1]
               - pts2[(i + 1) % len(pts2)][0] * pts2[i][1]
               for i in range(len(pts2)))
    order = list(range(len(pts2))) if area > 0 else list(reversed(range(len(pts2))))
    for i in range(1, len(order) - 1):
        tri = [front[order[0]], front[order[i]], front[order[i + 1]]]
        quads.append([ink, [0, 0, 1] + [v for p in tri for v in p] + list(tri[2])])
        tri_b = [back[order[0]], back[order[i + 1]], back[order[i]]]
        quads.append([side_ink, [0, 0, -1] + [v for p in tri_b for v in p] + list(tri_b[2])])
    for i in range(len(pts2)):
        a, b = front[i], front[(i + 1) % len(pts2)]
        a2, b2 = back[i], back[(i + 1) % len(pts2)]
        quad = [a, b, b2, a2]
        quads.append([side_ink, normal_of(a, b, b2) + [v for p in quad for v in p]])

def warp_all(joints, centre, radius, factor, only_joint=None):
    for ji, j in enumerate(joints):
        if only_joint is not None and ji != only_joint:
            continue
        for ink, p in j['quads']:
            for k in range(4):
                v = g.warp_pt(list(p[3 + k * 3:6 + k * 3]), centre, radius, factor)
                p[3 + k * 3:6 + k * 3] = v


def darken_old_eyes(joints, eyes):
    """Mute pre-existing emissive eye quads near the new eye positions
    so the old eye colour does not peek out from behind the socket."""
    for j in joints:
        for q in j['quads']:
            ink, p = q
            if ((ink >> 24) & 255) != 1:
                continue
            cc = [sum(p[3 + k * 3 + a] for k in range(4)) / 4 for a in range(3)]
            for (ex, ey, ez, *_r) in eyes:
                if abs(cc[0] - ex) < 0.5 and abs(cc[1] - ey) < 0.5 and cc[2] > ez - 0.6:
                    q[0] = ink_of((18, 14, 24))
                    break

# fix58 round-eye socket diameters (rig units), tuned per boss so
# sockets neither overlap each other nor swallow the face; multi-eye
# bosses scale down with each eye's authored width.
ROUND_SOCKET = {'xrphan': 0.78, 'illfang': 0.64, 'illfang2': 0.64,
                'skull_reaper': 0.60, 'gleam_eyes': 0.66,
                'incarnate': 0.56, 'nicholas': 0.52}

def face_boss(cfg):
    name, label, centre, crop, wr, wf, eyes, eye_col, brow_col, horn_col, fangs, note = cfg
    scale, joints = load(os.path.join(BACKUP, name + '.rig'))
    head = joints[HEAD[name]]['quads']
    darken_old_eyes(joints, eyes)
    warp_all(joints, centre, wr, wf, only_joint=HEAD[name])
    max_w = max(e[4] for e in eyes)
    for (ex, ey, ez, shape, w, h) in eyes:
        side = 1 if ex >= centre[0] else -1
        wx, wy = g.warp_pt([ex, ey, ez], centre, wr, wf)[:2]
        w2, h2 = w * 1.38, h * 1.38
        # fix58: round eyes for every boss here (Fatal-style black
        # round socket + glowing centre), whatever the old shape was
        sock_d = ROUND_SOCKET[name] * (w / max_w)
        add_plate(head, g.eye_shape_pts('round', wx, wy, sock_d, sock_d, side),
                  ez + 0.05, (10, 8, 14), thick=0.10)
        by = wy + sock_d * 0.62
        brow = [(wx - side * w2 * 0.72, by - 0.05), (wx + side * w2 * 0.80, by + 0.16),
                (wx + side * w2 * 0.80, by + 0.30), (wx - side * w2 * 0.72, by + 0.08)]
        # fix60: no brow bar on Skull Reaper (user: square line over
        # the eyes, remove it); round/diamond-eye bosses get no brow
        if shape not in ('round', 'diamond'):
            add_plate(head, brow, ez + 0.07, bright(brow_col, 1.5), thick=0.14)
        add_plate(head, g.eye_shape_pts('round', wx, wy,
                                        sock_d * 0.40, sock_d * 0.40, side),
                  ez + 0.11, eye_col, emissive=True, thick=0.08)
        hi = tuple(min(255, int(c + (255 - c) * 0.55)) for c in eye_col)
        add_plate(head, g.eye_shape_pts('round', wx, wy,
                                        sock_d * 0.18, sock_d * 0.18, side),
                  ez + 0.14, hi, emissive=True, thick=0.05)
    if fangs:
        fy, spread, flen = fangs
        fz = max(e[2] for e in eyes) - 0.10
        for side in (-1, 1):
            cx = centre[0] + side * spread
            add_plate(head, [(cx - 0.13, fy), (cx + 0.13, fy),
                             (cx + side * 0.03, fy - flen)], fz,
                      (255, 250, 238), thick=0.12)
            cx2 = centre[0] + side * spread * 0.45
            add_plate(head, [(cx2 - 0.09, fy - flen * 0.72),
                             (cx2 + 0.09, fy - flen * 0.72),
                             (cx2, fy - flen * 0.72 + flen * 0.55)], fz,
                      (238, 230, 216), thick=0.10)
    save(os.path.join(RIGDIR, name + '.rig'), scale, joints)
    return sum(len(j['quads']) for j in joints)

def golem():
    cfg = [c for c in g.BOSSES if c[0] == 'sword_golem'][0]
    centre = cfg[2]
    scale, joints = load(os.path.join(BACKUP, 'sword_golem.rig'))
    head = joints[HEAD['sword_golem']]['quads']
    darken_old_eyes(joints, cfg[6])
    warp_all(joints, centre, cfg[4], cfg[5], only_joint=HEAD['sword_golem'])
    for (ex, ey, ez, *_r) in cfg[6]:
        side = 1 if ex >= centre[0] else -1
        wx, wy = g.warp_pt([ex, ey, ez], centre, cfg[4], cfg[5])[:2]
        for w, h, col, dz, em in ((0.27, 0.50, (26, 10, 44), 0.05, False),
                                  (0.22, 0.42, (168, 60, 255), 0.09, True),
                                  (0.10, 0.21, (232, 190, 255), 0.12, True)):
            tilt = -side * 0.10
            add_plate(head, [(wx + tilt, wy + h / 2), (wx + w / 2, wy + tilt * 0.4),
                             (wx - tilt, wy - h / 2), (wx - w / 2, wy - tilt * 0.4)],
                      ez + dz, col, emissive=em, thick=0.08)
    save(os.path.join(RIGDIR, 'sword_golem.rig'), scale, joints)
    return sum(len(j['quads']) for j in joints)

# ---- Fatal Scythe v3 (B eyes, current scythe/grip, jagged teeth) ----
def fatal_transform(v):
    x, y, z = v
    if y < 3.2:
        xf = 1.55 - 0.16 * y
    elif y < 6.2:
        xf = 1.18
    elif y < 8.2:
        xf = 1.38
    else:
        xf = 1.16
    x *= xf
    z += max(0.0, y - 4.5) * 0.16
    x += max(0.0, y - 4.5) * 0.045
    return [x * 1.22, y * 1.22, z * 1.22]

def fatal_clean():
    scale, joints = load(os.path.join(BACKUP, 'fatal_scythe.rig'))
    for j in joints:
        j['pivot'] = fatal_transform(j['pivot'])
        new_quads = []
        for ink, p in j['quads']:
            cc = [sum(p[3 + k * 3 + a] for k in range(4)) / 4 for a in range(3)]
            em = ((ink >> 24) & 255) == 1
            rgb = tuple((ink >> s) & 255 for s in (16, 8, 0))
            if -1.15 < cc[0] < 1.2 and 7.2 < cc[1] < 9.7 and cc[2] > 1.6:
                rgb = tuple(int(c * 0.30) for c in rgb)
            elif cc[1] < 7.0 and not em:
                rgb = tuple(int(c * 0.82) for c in rgb)
            if rgb[0] > 165 and rgb[1] > 145 and rgb[2] < 150 and 4.5 < cc[1] < 8.0:
                rgb = (128, 142, 168)
            q = list(p)
            for k in range(4):
                q[3 + k * 3:6 + k * 3] = fatal_transform(list(p[3 + k * 3:6 + k * 3]))
            new_quads.append([ink_of(rgb, em), q])
        j['quads'] = new_quads

    HOOD = (20, 17, 38); HOOD_RIM = (96, 76, 158); ROBE = (28, 22, 52)
    ROBE_RIM = (78, 60, 136)
    body = joints[0]['quads']; head = joints[1]['quads']

    def plate(quads, pts2, z, rgb, em=False, thick=0.14):
        # pts in pre-transform rig coords -> transform each vertex
        tpts = []
        for x, y in pts2:
            v = fatal_transform([x, y, z])
            tpts.append((v[0], v[1]))
        ay = sum(y for x, y in pts2) / len(pts2)
        tz = fatal_transform([0, ay, z])[2]
        add_plate(quads, tpts, tz, rgb, emissive=em, thick=thick * 1.22)

    # huge deep hood arch behind skull (head joint, follows head anim)
    arch = [(-2.15, 6.9), (-2.30, 8.6), (-1.75, 10.15), (-0.7, 10.85),
            (0.35, 10.95), (1.45, 10.45), (2.15, 9.3), (2.25, 7.6),
            (1.7, 6.7), (0.6, 7.15), (-0.8, 7.15), (-1.75, 6.75)]
    plate(head, arch, 0.9, HOOD, thick=0.30)
    plate(head, [(-2.15, 6.9), (-2.30, 8.6), (-1.75, 10.15), (-1.45, 9.95),
                 (-1.95, 8.55), (-1.85, 7.05)], 1.0, HOOD_RIM, thick=0.22)
    plate(head, [(2.15, 9.3), (2.25, 7.6), (1.95, 7.55), (1.88, 9.15)],
          1.0, (56, 44, 100), thick=0.22)
    # shoulder mantle spikes (body joint)
    for s in (-1, 1):
        for i, (bx, by, tx, ty) in enumerate([
                (1.55, 7.55, 2.85, 8.75), (1.85, 7.05, 3.25, 7.75),
                (1.95, 6.45, 3.30, 6.55)]):
            plate(body, [(s * bx, by - 0.34), (s * bx, by + 0.34), (s * tx, ty)],
                  1.15, ROBE_RIM if i == 0 else ROBE, thick=0.20)
    # tattered robe strips to the ground (body joint)
    strips = [(-2.5, 3.6, -3.15, -0.15), (-1.85, 3.9, -2.25, 0.55),
              (-1.2, 4.1, -1.35, -0.25), (-0.55, 4.2, -0.55, 0.75),
              (0.1, 4.25, 0.25, -0.3), (0.75, 4.15, 1.0, 0.6),
              (1.4, 4.0, 1.85, -0.2), (2.05, 3.7, 2.7, 0.5),
              (2.6, 3.3, 3.35, -0.1)]
    for i, (tx, ty, bx, by) in enumerate(strips):
        w = 0.34
        plate(body, [(tx - w, ty), (tx + w, ty), (bx, by)], 1.55,
              ROBE if i % 2 == 0 else (36, 28, 66), thick=0.16)
        plate(body, [(tx - w, ty), (tx - w + 0.10, ty), (bx, by)], 1.57,
              ROBE_RIM, thick=0.16)
    # chest ribs hint (body joint)
    for i in range(4):
        y = 6.55 - i * 0.42; w = 0.46 - i * 0.05
        plate(body, [(-w, y), (w, y), (w * 0.82, y - 0.2), (-w * 0.82, y - 0.2)],
              2.05, (66, 76, 104) if i % 2 else (108, 122, 152), thick=0.12)

    # ---- skull plate (fix51) with B eyes + jagged chipped teeth ----
    BONE_HI = (224, 236, 252); BONE = (192, 208, 232); BONE_MID = (160, 178, 208)
    BONE_SH = (128, 146, 182); BONE_DK = (84, 100, 136)
    SOCKET = (8, 6, 12); RED = (255, 36, 28); RED_HI = (255, 110, 70)
    TEETH = (232, 240, 252); TEETH_SH = (172, 188, 216); GUM = (34, 30, 52)
    cx = 0.02
    def circle(ccx, ccy, r, n=24):
        return [(ccx + r * math.cos(a), ccy + r * math.sin(a))
                for a in [i * 2 * math.pi / n for i in range(n)]]
    arch2 = [(cx - 1.28, 7.30), (cx - 1.34, 8.55), (cx - 1.02, 9.55),
             (cx - 0.45, 9.92), (cx + 0.10, 10.00), (cx + 0.72, 9.78),
             (cx + 1.18, 9.20), (cx + 1.34, 8.30), (cx + 1.22, 7.30),
             (cx + 0.55, 7.62), (cx - 0.55, 7.62)]
    # plate() tz grows with the plate's mean y (fatal_transform z
    # bonus), so authored z alone does not order plates: arch2's
    # higher mean y put this dark backdrop in FRONT of the skull
    # plates (front view = black face, red eyes only). Keep arch2
    # and its rim well behind the skull; cheek/chin plates (low
    # mean y) need higher authored z to stay in front of it.
    plate(head, arch2, 2.28, (22, 19, 42), thick=0.20)
    plate(head, [(cx - 1.28, 7.55), (cx - 1.34, 8.55), (cx - 1.02, 9.55),
                 (cx - 0.86, 9.42), (cx - 1.14, 8.50), (cx - 1.08, 7.60)],
          2.34, (70, 60, 118), thick=0.16)
    skull_l = [(cx, 9.48), (cx - 0.52, 9.42), (cx - 0.80, 9.05),
               (cx - 0.86, 8.55), (cx - 0.92, 8.10), (cx - 0.70, 7.82),
               (cx - 0.52, 7.45), (cx - 0.30, 7.28), (cx, 7.24)]
    skull_r = [(2 * cx - x, y) for x, y in reversed(skull_l)]
    plate(head, skull_l, 2.46, BONE, thick=0.22)
    plate(head, skull_r, 2.46, BONE_MID, thick=0.22)
    plate(head, [(cx - 0.45, 9.40), (cx + 0.05, 9.47), (cx + 0.10, 8.95),
                 (cx - 0.38, 8.92), (cx - 0.62, 9.15)], 2.48, BONE_HI, thick=0.10)
    plate(head, [(cx - 0.80, 9.05), (cx - 0.62, 9.15), (cx - 0.55, 8.60),
                 (cx - 0.84, 8.45)], 2.48, BONE_MID, thick=0.10)
    plate(head, [(cx + 0.82, 9.02), (cx + 0.62, 9.12), (cx + 0.58, 8.58),
                 (cx + 0.86, 8.42)], 2.48, BONE_SH, thick=0.10)
    plate(head, [(cx - 0.78, 8.86), (cx - 0.30, 8.98), (cx + 0.02, 8.90),
                 (cx - 0.05, 8.74), (cx - 0.55, 8.72), (cx - 0.80, 8.70)],
          2.52, BONE, thick=0.14)
    plate(head, [(cx + 0.80, 8.84), (cx + 0.34, 8.96), (cx + 0.02, 8.90),
                 (cx + 0.08, 8.72), (cx + 0.58, 8.70), (cx + 0.82, 8.68)],
          2.52, BONE_MID, thick=0.14)
    for hx, hy, hr in ((-0.38, 9.18, 0.075), (0.42, 9.22, 0.09), (0.02, 9.34, 0.055)):
        plate(head, circle(cx + hx, hy, hr, 14), 2.54, SOCKET, thick=0.06)
    for s in (-1, 1):
        plate(head, [(cx + s * 0.92, 8.12), (cx + s * 0.60, 8.22),
                     (cx + s * 0.48, 7.98), (cx + s * 0.70, 7.84)],
              2.58, BONE_HI if s < 0 else BONE, thick=0.12)
        plate(head, [(cx + s * 0.70, 7.84), (cx + s * 0.48, 7.98),
                     (cx + s * 0.40, 7.66), (cx + s * 0.60, 7.52)],
              2.60, BONE_SH, thick=0.10)
    plate(head, [(cx, 8.38), (cx - 0.13, 8.08), (cx - 0.07, 7.94),
                 (cx + 0.07, 7.94), (cx + 0.14, 8.10)], 2.54, SOCKET, thick=0.08)
    # fix54 mouth: volumetric dentition. Even skull teeth in an
    # eerie grin (fix53), but each tooth is a tapered 3D box placed
    # on a U-shaped dental arch (ellipse in plan view) that wraps
    # back along the jaw -- front teeth at the face plane, molars
    # receding toward the jaw joint, so profile/diagonal views show
    # a real tooth row with depth instead of a flat plate.
    def quad3(quads, pts, rgb, em=False):
        """One quad from 4 pre-transform 3D points."""
        t = [fatal_transform(list(v)) for v in pts]
        quads.append([ink_of(rgb, em),
                      normal_of(t[0], t[1], t[2]) + [c for v in t for c in v]])

    def tooth(quads, centre, tang, rad, y_top, y_bot, width, depth,
              col_face, col_side, taper=0.80, lean=0.02):
        """Tapered box tooth: centre=(x,z) on the arch, tang/rad are
        unit (x,z) axes along/across the arch. Biting edge (the end
        away from the gum) is narrower and leans slightly outward.
        Faces wound outward in the (tang, up, rad) frame."""
        upper = y_top > y_bot
        y_lo, y_hi = min(y_top, y_bot), max(y_top, y_bot)
        def corner(ts, rs, hi):
            bite = (not hi) if upper else hi
            w = width / 2 * (taper if bite else 1.0)
            d = depth / 2 * (taper if bite else 1.0)
            lean_r = lean if bite else 0.0
            return [centre[0] + tang[0] * ts * w + rad[0] * (rs * d + lean_r),
                    y_hi if hi else y_lo,
                    centre[1] + tang[1] * ts * w + rad[1] * (rs * d + lean_r)]
        lo = [corner(ts, rs, False) for ts, rs in ((-1,-1),(1,-1),(1,1),(-1,1))]
        hi = [corner(ts, rs, True) for ts, rs in ((-1,-1),(1,-1),(1,1),(-1,1))]
        quad3(quads, [lo[3], lo[2], hi[2], hi[3]], col_face)   # outer +rad
        quad3(quads, [lo[1], lo[0], hi[0], hi[1]], col_side)   # inner -rad
        quad3(quads, [lo[2], lo[1], hi[1], hi[2]], col_side)   # +tang side
        quad3(quads, [lo[0], lo[3], hi[3], hi[0]], col_side)   # -tang side
        quad3(quads, [hi[3], hi[2], hi[1], hi[0]], col_side)   # top
        quad3(quads, [lo[0], lo[1], lo[2], lo[3]], col_side)   # bottom

    def ribbon(quads, pts, rgb):
        """Double-sided quad (cavity/gum/jaw bands seen from any angle)."""
        quad3(quads, pts, rgb)
        quad3(quads, pts[::-1], rgb)

    # dental arch geometry (pre-transform coords; face plane z=2.72)
    ARCH_A, ARCH_B, ARCH_Z = 0.62, 0.70, 2.02   # ellipse radii / centre z
    PHI_MAX = math.radians(118)
    def arch_pt(phi, inset=0.0):
        a, b = ARCH_A - inset, ARCH_B - inset
        return (cx + a * math.sin(phi), ARCH_Z + b * math.cos(phi))
    def arch_axes(phi):
        # tangent (direction of increasing phi) and outward radial
        tx, tz = ARCH_A * math.cos(phi), -ARCH_B * math.sin(phi)
        tl = math.hypot(tx, tz); tang = (tx / tl, tz / tl)
        rx, rz = math.sin(phi) / ARCH_A, math.cos(phi) / ARCH_B
        rl = math.hypot(rx, rz); rad = (rx / rl, rz / rl)
        return tang, rad
    def bite_y(phi):
        # grin arc: front teeth low, corners/molars rise along the jaw
        t = abs(phi) / PHI_MAX
        return 7.58 + 0.38 * t ** 1.7

    # dark mouth cavity: ribbon following the arch behind the teeth
    SEG = 28
    for i in range(SEG):
        p0 = -PHI_MAX + 2 * PHI_MAX * i / SEG
        p1 = -PHI_MAX + 2 * PHI_MAX * (i + 1) / SEG
        c0, c1 = arch_pt(p0, 0.13), arch_pt(p1, 0.13)
        y0, y1 = bite_y(p0), bite_y(p1)
        ribbon(head, [[c0[0], y0 - 0.34, c0[1]], [c1[0], y1 - 0.34, c1[1]],
                      [c1[0], y1 + 0.34, c1[1]], [c0[0], y0 + 0.34, c0[1]]],
               (5, 4, 9))
        # upper gum / maxilla band hugging the arch above the teeth
        g0, g1 = arch_pt(p0, 0.03), arch_pt(p1, 0.03)
        ribbon(head, [[g0[0], y0 + 0.24, g0[1]], [g1[0], y1 + 0.24, g1[1]],
                      [g1[0], y1 + 0.44, g1[1]], [g0[0], y0 + 0.44, g0[1]]],
               BONE_MID if i % 2 else BONE_SH)
        # lower jaw band below the lower teeth, following the arch
        ribbon(head, [[g0[0], y0 - 0.44, g0[1]], [g1[0], y1 - 0.44, g1[1]],
                      [g1[0], y1 - 0.22, g1[1]], [g0[0], y0 - 0.22, g0[1]]],
               BONE_SH if i % 2 else BONE_DK)

    # jaw rami: bone struts from the molar ends up/back to the cheeks,
    # so the arch visibly connects to the skull in profile
    for s in (-1, 1):
        ex, ez = arch_pt(s * PHI_MAX, 0.02)
        ey = bite_y(s * PHI_MAX)
        ribbon(head, [[ex, ey + 0.30, ez], [cx + s * 0.80, 8.18, 1.52],
                     [cx + s * 0.84, 7.86, 1.50], [ex, ey - 0.34, ez]],
              BONE_SH)
        ribbon(head, [[ex, ey - 0.34, ez], [cx + s * 0.84, 7.86, 1.50],
                     [cx + s * 0.72, 7.42, 1.58], [cx + s * 0.52, 7.30, ez + 0.18]],
              BONE_DK)

    # corner creases running up from the mouth corners (the grin pull)
    for s in (-1, 1):
        plate(head, [(cx + s * 0.56, 7.92), (cx + s * 0.70, 8.20),
                     (cx + s * 0.74, 8.16), (cx + s * 0.60, 7.88)],
              2.70, (10, 9, 18), thick=0.06)

    # even teeth on the arch: upper row hangs to the bite line,
    # lower row (slightly inset, a touch smaller) rises to meet it
    for upper, n, h_front, h_back, depth in ((True, 18, 0.30, 0.21, 0.15),
                                             (False, 16, 0.25, 0.18, 0.13)):
        for i in range(n):
            phi = -PHI_MAX + 2 * PHI_MAX * (i + 0.5) / n
            t = abs(phi) / PHI_MAX
            centre = arch_pt(phi, 0.0 if upper else 0.045)
            tang, rad = arch_axes(phi)
            # arc step at this point -> tooth width with a dark gap
            step = math.hypot(ARCH_A * math.cos(phi),
                              ARCH_B * math.sin(phi)) * 2 * PHI_MAX / n
            width = step * 0.80
            h = h_front + (h_back - h_front) * t
            yb = bite_y(phi) + (0.012 if upper else -0.012)
            if upper:
                tooth(head, centre, tang, rad, yb + h, yb, width, depth,
                      TEETH if i % 2 == 0 else (196, 208, 228),
                      (168, 182, 210))
            else:
                tooth(head, centre, tang, rad, yb - h, yb, width, depth,
                      (198, 210, 232) if i % 2 == 0 else (182, 196, 222),
                      (146, 162, 192))
    # chin/jaw bone under the grin, following its arc
    plate(head, [(cx - 0.52, 7.42), (cx - 0.26, 7.30), (cx, 7.27),
                 (cx + 0.28, 7.30), (cx + 0.54, 7.42), (cx + 0.40, 7.16),
                 (cx - 0.38, 7.16)], 2.68, BONE_SH, thick=0.16)
    for pts in ([(cx - 0.58, 9.30), (cx - 0.48, 9.05), (cx - 0.56, 8.88)],
                [(cx + 0.66, 8.55), (cx + 0.56, 8.32), (cx + 0.64, 8.18)]):
        for a, b in zip(pts, pts[1:]):
            plate(head, [(a[0] - 0.018, a[1]), (a[0] + 0.018, a[1]),
                         (b[0] + 0.018, b[1]), (b[0] - 0.018, b[1])],
                  2.54, BONE_DK, thick=0.05)
    # fix55 eyes: black round socket + red centre (user reference
    # image-a849c7b4). fix56: socket shrunk (r 0.31 -> 0.26) so the
    # black around the eyes no longer swallows the face from the
    # front; more pale bone shows between/around the sockets.
    # fix57: red centre shrunk further (r 0.125 -> 0.085, highlight
    # 0.060 -> 0.040) at user request; black socket unchanged.
    for s in (-1, 1):
        ex, ey = cx + s * 0.37, 8.52
        plate(head, circle(ex, ey, 0.26, 28), 2.53, (4, 4, 8), thick=0.08)
        plate(head, circle(ex, ey, 0.085, 26), 2.56, RED, em=True, thick=0.06)
        plate(head, circle(ex, ey, 0.040, 22), 2.58, RED_HI, em=True, thick=0.04)
    save(os.path.join(RIGDIR, 'fatal_scythe.rig'), scale, joints)
    return sum(len(j['quads']) for j in joints)

def main():
    os.makedirs(BACKUP, exist_ok=True)
    for fn in os.listdir(RIGDIR):
        if fn.endswith('.rig') and not os.path.exists(os.path.join(BACKUP, fn)):
            shutil.copy(os.path.join(RIGDIR, fn), os.path.join(BACKUP, fn))
    for cfg in g.BOSSES:
        if cfg[0] in ('fatal_scythe', 'sword_golem'):
            continue
        print(cfg[0], face_boss(cfg))
    print('sword_golem', golem())
    print('fatal_scythe', fatal_clean())
    print('kagachi/abyssal untouched')

if __name__ == '__main__':
    main()
