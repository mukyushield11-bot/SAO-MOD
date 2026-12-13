#!/usr/bin/env python3
"""fix55 preview: Fatal Scythe volumetric dentition, rendered from the
actual rig at front / diagonal / profile angles (+ mouth close-up).
Rotation is about the head's vertical axis so the U-shaped dental
arch wrapping back along the jaw can be judged from the side."""
import os, struct, math, importlib.util
from PIL import Image, ImageDraw, ImageFont, ImageFilter

HERE = os.path.dirname(__file__)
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
        i(); i(); [f() for _ in range(5)]
        quads = []
        for _ in range(i()):
            ink = i(); quads.append((ink, [f() for _ in range(15)]))
        joints.append(quads)
    return joints

# head axis / face centre in transformed rig coords
AXIS = (0.25, 2.85)          # (x, z) of the vertical head axis
FACE = (0.30, 10.35)         # (x, y) screen centre for face shots
MOUTH = (0.28, 9.45)

def render(path, W, H, centre, half, yaw_deg):
    yaw = math.radians(yaw_deg); cy, sy = math.cos(yaw), math.sin(yaw)
    polys = []
    for quads in load_path(path):
        for ink, p in quads:
            verts = []
            for k in range(4):
                x, y, z = p[3+k*3:6+k*3]
                dx, dz = x - AXIS[0], z - AXIS[1]
                verts.append((AXIS[0] + dx * cy + dz * sy, y,
                              -dx * sy + dz * cy))
            n = p[0:3]
            rn = (n[0] * cy + n[2] * sy, n[1], -n[0] * sy + n[2] * cy)
            if rn[2] < -0.02:  # backface cull, like the game renderer
                continue
            rgb, em = g.shade(ink, list(rn), True)
            if not em:  # fix55 renderer value lift for Fatal
                rgb = tuple(min(255, int(c * 1.30 + d)) for c, d in zip(rgb, (26, 26, 34)))
            polys.append((sum(v[2] for v in verts) / 4,
                          [(v[0], v[1]) for v in verts], rgb))
    polys.sort(key=lambda t: t[0])
    img = Image.new('RGB', (W, H), (10, 9, 18))
    dr = ImageDraw.Draw(img)
    s = min(W, H) / (2 * half)
    def px(v):
        return (W/2 + (v[0]-centre[0])*s, H/2 - (v[1]-centre[1])*s)
    for _, pts, rgb in polys:
        dr.polygon([px(v) for v in pts], fill=rgb)
    glow = img.filter(ImageFilter.GaussianBlur(6))
    return Image.blend(img, Image.blend(img, glow, 0.5), 0.35)

rig = os.path.join(g.RIGDIR, 'fatal_scythe.rig')
before = '/tmp/fatal_before56.rig'
W, H = 700, 700
panels = [
    ('正面・前', render(before, W, H, FACE, 2.7, 0)),
    ('正面・後', render(rig, W, H, FACE, 2.7, 0)),
    ('顔アップ・後', render(rig, W, H, FACE, 1.5, 12)),
    ('斜め35°・後', render(rig, W, H, FACE, 2.7, 35)),
]
out = Image.new('RGB', (W*4, H+64), (16, 14, 26))
dr = ImageDraw.Draw(out)
fb = ImageFont.truetype(g.FONTB, 34)
for i, (label, img) in enumerate(panels):
    out.paste(img, (i*W, 64))
    dr.text((i*W+24, 14), label, font=fb, fill=(235, 232, 245))
out.save(os.path.join(HERE, '..', 'preview_fix56_fatal.png'))
print('saved preview_fix56_fatal.png', out.size)
