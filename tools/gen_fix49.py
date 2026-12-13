#!/usr/bin/env python3
"""fix49: rebuild boss rigs (all except Kagachi, the approved reference)
from their current shapes into higher-density, stronger-looking models.

Per boss:
  * scale baked into the rig header (v2 proposal x1.35-1.50)
  * proportion warp (shoulders/robe flare/head shrink/wing span/...)
  * adaptive quad subdivision (big flat faces -> 3x3/4x4) with interior
    points raised along the normal, so flat boxes gain armoured facets;
    per-subquad colour jitter breaks up flat colour areas
  * back/shoulder/wing spikes (two-segment pyramids, emissive tips on
    some bosses) attached to the source joint so animation carries them
Originals are backed up to tools/rig_orig/ on first run and always read
from there, so the script is idempotent.
Also renders preview_fix49_rebuilt_bosses.png (old vs rebuilt, same
camera scale, Kagachi unchanged on both sides).
"""
import struct, math, os, shutil, hashlib
import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.join(os.path.dirname(__file__), '..')
RIGDIR = os.path.join(ROOT, 'src/main/resources/assets/saomod/rig')
ORIG = os.path.join(os.path.dirname(__file__), 'rig_orig')
FONT = '/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc'
FONTB = '/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc'

# name, label, scale_up, aura, spike_len_m, spike_max, spike_colour(None=darken source),
# emissive_tip, warp_id
BOSSES = [
    ('xrphan',        'ゼーファン',       1.45, (70,130,200),  0.65, 22, (190,220,245), False, 'wings'),
    ('illfang',       'イルファング',     1.50, (200,60,30),   0.55, 16, None,          False, 'shoulders'),
    ('illfang2',      'イルファング刀',   1.50, (220,80,30),   0.55, 16, None,          False, 'shoulders'),
    ('fatal_scythe',  'フェイタルサイズ', 1.45, (130,60,200),  0.80, 14, (60,30,90),    True,  'robe'),
    ('skull_reaper',  'スカルリーパー',   1.40, (200,40,40),   0.70, 26, (225,215,190), False, 'spine'),
    ('gleam_eyes',    'グリームアイズ',   1.50, (40,120,230),  0.60, 18, None,          False, 'shoulders'),
    ('incarnate',     'ラディウス',       1.35, (220,50,70),   0.90, 24, (240,230,235), True,  'wide'),
    ('kagachi',       'カガチ(基準・維持)',1.00,(0,0,0),       0.0,  0,  None,          False, 'none'),
    ('abyssal_horror','アビッサルホラー', 1.40, (150,50,200),  0.60, 26, (90,40,130),   True,  'radial'),
    ('nicholas',      'ニコラス',         1.50, (190,40,50),   0.50, 12, (200,230,250), False, 'nicholas'),
    ('sword_golem',   'ソードゴーレム',   1.45, (230,170,40),  0.75, 20, (240,190,80),  True,  'golem'),
]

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

def warp_point(p, warp, ymin, ymax, cx):
    x, y, z = p
    yn = (y - ymin) / max(1e-6, ymax - ymin)
    if warp == 'wings':
        x = cx + (x - cx) * (1 + 0.10 * yn); y *= 1.05
    elif warp == 'shoulders':
        x = cx + (x - cx) * (1 + 0.13 * yn * yn); z *= 1.08
    elif warp == 'robe':
        x = cx + (x - cx) * (1 + 0.18 * (1 - yn) ** 2); y *= 1 + 0.05 * yn
    elif warp == 'spine':
        x = cx + (x - cx) * 1.06; y *= 1.10
    elif warp == 'wide':
        x = cx + (x - cx) * 1.08; y *= 1.04
    elif warp == 'radial':
        x = cx + (x - cx) * 1.09; y = ymin + (y - ymin) * 1.07
    elif warp == 'nicholas':
        x = cx + (x - cx) * (1 + 0.10 * math.sin(math.pi * min(yn / 0.72, 1.0)))
        if yn > 0.72:
            t = (yn - 0.72) / 0.28
            x = cx + (x - cx) * (1 - 0.20 * t); z *= 1 - 0.16 * t
            y72 = ymin + 0.72 * (ymax - ymin)
            y = y72 + (y - y72) * 0.86
    elif warp == 'golem':
        x = cx + (x - cx) * (1 + 0.08 * yn); y *= 1.07
    return [x, y, z]

def subdivide(ink, pts, scale, seed):
    """Adaptive subdivision; interior points raised along the normal."""
    n = np.array(pts[0:3], float)
    v = [np.array(pts[3+k*3:6+k*3], float) for k in range(4)]  # perimeter order
    edges = [np.linalg.norm(v[(k+1) % 4] - v[k]) for k in range(4)]
    max_m = max(edges) * scale
    div = 4 if max_m > 1.6 else 3 if max_m > 0.9 else 2 if max_m > 0.35 else 1
    emissive = ((ink >> 24) & 255) == 1
    if div == 1 or emissive:
        return [[ink, list(pts)]]
    amp = min(0.08, min(edges) * 0.10)
    grid = {}
    for i in range(div + 1):
        for j in range(div + 1):
            u, w = i / div, j / div
            p = ((v[0] * (1-u) + v[1] * u) * (1-w)
                 + (v[3] * (1-u) + v[2] * u) * w)
            if 0 < i < div and 0 < j < div:
                lift = amp * (0.45 + 0.55 * hash01(seed, i, j))
                # taper lift toward the border so facets read as bevels
                edge_t = min(i, j, div - i, div - j) / (div / 2)
                p = p + n * lift * min(1.0, edge_t + 0.35)
            grid[(i, j)] = p
    r0, g0, b0 = (ink >> 16) & 255, (ink >> 8) & 255, ink & 255
    out = []
    for i in range(div):
        for j in range(div):
            corners = [grid[(i, j)], grid[(i+1, j)], grid[(i+1, j+1)], grid[(i, j+1)]]
            cr = np.cross(corners[1] - corners[0], corners[3] - corners[0])
            ln = np.linalg.norm(cr)
            normal = cr / ln if ln > 1e-9 else n
            if np.dot(normal, n) < 0:
                normal = -normal
            f = 0.90 + 0.20 * hash01(seed, 'c', i, j)
            ink2 = (int(min(255, r0 * f)) << 16) | (int(min(255, g0 * f)) << 8) | int(min(255, b0 * f))
            pts2 = list(normal) + [c for corner in corners for c in corner]
            out.append([ink2, [float(x) for x in pts2]])
    return out

def spike_quads(base, direction, length, radius, colour, emissive_tip):
    d = np.array(direction, float); d /= np.linalg.norm(d)
    helper = np.array([0, 0, 1.0]) if abs(d[2]) < 0.9 else np.array([1.0, 0, 0])
    a = np.cross(d, helper); a /= np.linalg.norm(a)
    b = np.cross(d, a)
    base = np.array(base, float)
    ring0 = [base + radius * (math.cos(t) * a + math.sin(t) * b)
             for t in (0, math.pi/2, math.pi, 3*math.pi/2)]
    mid_c = base + d * length * 0.55
    ring1 = [mid_c + radius * 0.45 * (math.cos(t) * a + math.sin(t) * b)
             for t in (0, math.pi/2, math.pi, 3*math.pi/2)]
    apex = base + d * length
    dark = tuple(int(c * 0.55) for c in colour)
    ink_dark = (dark[0] << 16) | (dark[1] << 8) | dark[2]
    ink_tip = ((1 << 24) if emissive_tip else 0) | (colour[0] << 16) | (colour[1] << 8) | colour[2]
    quads = []
    for k in range(4):
        k2 = (k + 1) % 4
        for corners, ink in (([ring0[k], ring0[k2], ring1[k2], ring1[k]], ink_dark),
                             ([ring1[k], ring1[k2], apex, apex], ink_tip)):
            cr = np.cross(corners[1] - corners[0], corners[3] - corners[0])
            ln = np.linalg.norm(cr)
            normal = cr / ln if ln > 1e-9 else d
            pts = list(normal) + [c for corner in corners for c in corner]
            quads.append([ink, [float(x) for x in pts]])
    return quads

def rebuild(cfg):
    name, label, up, aura, spike_len, spike_max, spike_col, emis_tip, warp = cfg
    scale, joints = load(os.path.join(ORIG, name + '.rig'))
    if name == 'kagachi':
        return scale, joints, 0, 0
    # bounds for warp / spike placement
    allv = [q[1][3+k*3:6+k*3] for j in joints for q in j['quads'] for k in range(4)]
    ymin = min(v[1] for v in allv); ymax = max(v[1] for v in allv)
    xmin = min(v[0] for v in allv); xmax = max(v[0] for v in allv)
    cx = (xmin + xmax) / 2
    width = xmax - xmin
    # warp pivots + vertices
    for j in joints:
        j['pivot'] = warp_point(j['pivot'], warp, ymin, ymax, cx)
        for q in j['quads']:
            pts = q[1]
            for k in range(4):
                p = warp_point(pts[3+k*3:6+k*3], warp, ymin, ymax, cx)
                pts[3+k*3:6+k*3] = p
    # spike candidates from warped source quads (before subdivision)
    cands = []
    for ji, j in enumerate(joints):
        for ink, pts in j['quads']:
            if ((ink >> 24) & 255) == 1:
                continue
            n = pts[0:3]
            centre = [sum(pts[3+k*3+a] for k in range(4)) / 4 for a in range(3)]
            yn = (centre[1] - ymin) / max(1e-6, ymax - ymin)
            if warp == 'radial':
                radial = math.hypot(centre[0] - cx, centre[1] - (ymin + ymax) / 2)
                if radial < width * 0.30 or yn < 0.25:
                    continue
            elif warp == 'spine':
                if n[1] < 0.30 or yn < 0.35 or abs(centre[0] - cx) > width * 0.34:
                    continue
            elif warp == 'wings':
                if n[1] < 0.45 or yn < 0.55:
                    continue
            else:
                if n[1] < 0.55 or yn < 0.48 or abs(centre[0] - cx) > width * 0.40:
                    continue
            cands.append((yn + hash01(name, ji, centre) * 0.25, ji, ink, centre))
    cands.sort(reverse=True, key=lambda t: t[0])
    chosen = []
    min_gap = 0.55 / scale  # metres -> rig units
    for _, ji, ink, centre in cands:
        if len(chosen) >= spike_max:
            break
        if any(math.dist(centre, c[2]) < min_gap for c in chosen):
            continue
        chosen.append((ji, ink, centre))
    # subdivide everything
    old_quads = sum(len(j['quads']) for j in joints)
    for ji, j in enumerate(joints):
        new = []
        for qi, (ink, pts) in enumerate(j['quads']):
            new.extend(subdivide(ink, pts, scale, (name, ji, qi)))
        j['quads'] = new
    # attach spikes to their source joints
    for idx, (ji, ink, centre) in enumerate(chosen):
        colour = spike_col or tuple(int(((ink >> s) & 255) * 0.8) for s in (16, 8, 0))
        if warp == 'radial':
            direction = [centre[0] - cx, (centre[1] - (ymin + ymax) / 2) * 0.7 + width * 0.18,
                         centre[2] * 0.3]
        else:
            direction = [(centre[0] - cx) / max(width, 1e-6) * 1.1, 1.0, -0.30]
        length = spike_len / scale * (0.75 + 0.5 * hash01(name, 'len', idx))
        radius = 0.10 / scale
        joints[ji]['quads'].extend(
            spike_quads(centre, direction, length, radius, colour, emis_tip))
    return scale * up, joints, old_quads, len(chosen)

def main():
    os.makedirs(ORIG, exist_ok=True)
    for cfg in BOSSES:
        src = os.path.join(RIGDIR, cfg[0] + '.rig')
        dst = os.path.join(ORIG, cfg[0] + '.rig')
        if not os.path.exists(dst):
            shutil.copyfile(src, dst)
    for cfg in BOSSES:
        scale, joints, old_q, spikes = rebuild(cfg)
        if cfg[0] != 'kagachi':
            save(os.path.join(RIGDIR, cfg[0] + '.rig'), scale, joints)
        new_q = sum(len(j['quads']) for j in joints)
        print(f"{cfg[0]:15s} scale={scale:.3f} quads {old_q}->{new_q} spikes={spikes}")
    preview()

def preview():
    """Old (backup, current colours) vs rebuilt (enhanced colours)."""
    import importlib.util
    spec = importlib.util.spec_from_file_location(
        'v2', os.path.join(os.path.dirname(__file__), 'gen_fix49_v2_preview.py'))
    v2 = importlib.util.module_from_spec(spec); spec.loader.exec_module(v2)
    CW, CH, LABEL = 470, 570, 44
    rows = math.ceil(len(BOSSES) / 3)
    W, H = CW * 6, rows * (CH + LABEL) + 46
    sheet = Image.new('RGB', (W, H), (10, 12, 18))
    dr = ImageDraw.Draw(sheet)
    font = ImageFont.truetype(FONTB, 28); small = ImageFont.truetype(FONT, 22)
    dr.text((14, 8), 'ボス形状作り直し fix49: 現行(左) vs 作り直し(右)  ※同じカメラ倍率・左下は身長1.8mのプレイヤー',
            fill=(240, 242, 248), font=font)
    for idx, cfg in enumerate(BOSSES):
        name, label, up, aura = cfg[0], cfg[1], cfg[2], cfg[3]
        row, col = divmod(idx, 3)
        x0, y0 = col * CW * 2, 46 + row * (CH + LABEL)
        v2.RIGDIR = ORIG
        old = v2.project(name, False, 1.0)
        v2.RIGDIR = RIGDIR
        new = v2.project(name, name != 'kagachi', 1.0)
        xs = [v[0] for _, vs, _, _ in new for v in vs]
        ys = [v[1] for _, vs, _, _ in new for v in vs]
        s = min((CW - 26) / (max(xs) - min(xs)), (CH - 34) / (max(ys) - min(ys)))
        ground_y = CH - 16
        cx = CW / 2 - (min(xs) + max(xs)) / 2 * s
        sheet.paste(v2.render_cell(old, s, ground_y, cx, CW, CH, False, aura),
                    (x0, y0 + LABEL))
        sheet.paste(v2.render_cell(new, s, ground_y, cx, CW, CH, name != 'kagachi', aura),
                    (x0 + CW, y0 + LABEL))
        dr.text((x0 + 8, y0 + 5), label, fill=(240, 242, 248), font=font)
        note = '基準維持' if name == 'kagachi' else f'×{up:.2f} 高さ約{max(ys)-min(ys):.1f}m'
        dr.text((x0 + CW + 8, y0 + 7), f'作り直し {note}', fill=(255, 190, 90), font=small)
        dr.line([x0 + CW, y0 + LABEL, x0 + CW, y0 + LABEL + CH], fill=(70, 76, 90), width=1)
    out = os.path.join(ROOT, 'preview_fix49_rebuilt_bosses.png')
    sheet.save(out)
    print(out, sheet.size)

if __name__ == '__main__':
    main()
