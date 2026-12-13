#!/usr/bin/env python3
"""fix60 preview: fix59 backup vs new rigs, face + body (+ xrphan side)."""
import os, struct, math, importlib.util
from PIL import Image, ImageDraw, ImageFont, ImageFilter

HERE = os.path.dirname(__file__)
ROOT = os.path.join(HERE, '..')
RIGDIR = os.path.join(ROOT, 'src/main/resources/assets/saomod/rig')
BACKUP = os.path.join(HERE, 'rig_fix59')
spec = importlib.util.spec_from_file_location(
    'g50', os.path.join(HERE, 'gen_fix50_face_preview.py'))
g = importlib.util.module_from_spec(spec); spec.loader.exec_module(g)


def load_path(path):
    d = open(path, 'rb').read(); o = [0]
    def f():
        v = struct.unpack_from('>f', d, o[0])[0]; o[0] += 4; return v
    def i():
        v = struct.unpack_from('>i', d, o[0])[0]; o[0] += 4; return v
    f(); joints = []
    for _ in range(i()):
        i(); i(); f(); f(); f(); f(); f()
        quads = []
        for _ in range(i()):
            ink = i(); pts = [f() for _ in range(15)]
            quads.append((ink, pts))
        joints.append(quads)
    return joints


def polys(path, yaw_deg=10):
    yaw = math.radians(yaw_deg); cy, sy = math.cos(yaw), math.sin(yaw)
    out = []
    for quads in load_path(path):
        for ink, p in quads:
            verts = []
            for k in range(4):
                x, y, z = p[3 + k * 3:6 + k * 3]
                verts.append((x * cy + z * sy, y, -x * sy + z * cy))
            rgb, em = g.shade(ink, p[0:3], True)
            out.append((sum(v[2] for v in verts) / 4,
                        [(v[0], v[1]) for v in verts], rgb, em, cy))
    return out


def render(polys_, centre, crop, W, H):
    img = Image.new('RGB', (W, H), (11, 13, 20))
    dr = ImageDraw.Draw(img)
    s = min(W, H) / (crop * 2)
    cy = polys_[0][4] if polys_ else 1.0
    def px(v):
        return (W / 2 + (v[0] - centre[0] * cy) * s,
                H / 2 - (v[1] - centre[1]) * s)
    eye_pts = []
    for _, vs, col, em, _ in sorted(polys_, key=lambda t: t[0]):
        pts = [px(v) for v in vs]
        if all(x < -80 or x > W + 80 or y < -80 or y > H + 80
               for x, y in pts):
            continue
        dr.polygon(pts, fill=col)
        if em:
            eye_pts.append((sum(p[0] for p in pts) / len(pts),
                            sum(p[1] for p in pts) / len(pts), col))
    if eye_pts:
        glow = Image.new('RGBA', (W, H), (0, 0, 0, 0))
        gd = ImageDraw.Draw(glow)
        for ex, ey, col in eye_pts:
            if 0 <= ex < W and 0 <= ey < H:
                gd.ellipse([ex - 11, ey - 11, ex + 11, ey + 11],
                           fill=col + (80,))
        glow = glow.filter(ImageFilter.GaussianBlur(7))
        img = Image.alpha_composite(img.convert('RGBA'), glow).convert('RGB')
    return img


ROWS = [
    ('xrphan', 'ゼーファン', 'エンダードラゴン風: 細長い吻・顎・後ろへ流れる角・横の小さい水色長方形目＋黒四角',
     (0.0, 7.9), 3.1, (0.0, 5.2), 9.2),
    ('incarnate', 'ラディウス', '目を四角に（顔・髪・横の目模様）／後ろの髪は不変',
     (0.0, 9.3), 3.4, (0.0, 6.0), 7.6),
    ('skull_reaper', 'スカルリーパー', '目のところの四角い線（眉バー）を消去',
     (0.0, 9.3), 2.6, (0.0, 5.6), 7.2),
]
CW, CH, LABEL = 560, 560, 96
W, H = CW * 4, len(ROWS) * (CH + LABEL) + 64
sheet = Image.new('RGB', (W, H), (9, 11, 17))
dr = ImageDraw.Draw(sheet)
fb = ImageFont.truetype(g.FONTB, 34); fs = ImageFont.truetype(g.FONT, 27)
dr.text((24, 12), 'fix60 ボス顔修正 ゼーファン / ラディウス / スカルリーパー',
        font=fb, fill=(235, 232, 245))
for idx, (name, label, note, fc, fcr, bc, bcr) in enumerate(ROWS):
    y0 = 64 + idx * (CH + LABEL)
    dr.text((20, y0 + 8), label, font=fb, fill=(235, 232, 245))
    dr.text((20, y0 + 52), note, font=fs, fill=(255, 205, 140))
    cur = polys(os.path.join(BACKUP, name + '.rig'))
    new = polys(os.path.join(RIGDIR, name + '.rig'))
    panels = [('現行 顔', render(cur, fc, fcr, CW, CH)),
              ('修正後 顔', render(new, fc, fcr, CW, CH))]
    if name == 'xrphan':
        side = polys(os.path.join(RIGDIR, name + '.rig'), yaw_deg=72)
        panels.append(('修正後 横顔', render(side, (4.4, 7.9), 3.4, CW, CH)))
        panels.append(('修正後 全身', render(new, bc, bcr, CW, CH)))
    else:
        panels.append(('現行 全身', render(cur, bc, bcr, CW, CH)))
        panels.append(('修正後 全身', render(new, bc, bcr, CW, CH)))
    for c, (cap, img) in enumerate(panels):
        sheet.paste(img, (c * CW, y0 + LABEL))
        dr.text((c * CW + 16, y0 + LABEL + 10), cap, font=fs,
                fill=(200, 200, 215) if c % 2 == 0 else (255, 220, 160))
out = os.path.join(ROOT, 'preview_fix60_bosses.png')
sheet.save(out)
print('saved', out, sheet.size)
