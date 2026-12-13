#!/usr/bin/env python3
"""fix53 preview: Fatal Scythe mouth before/after, rendered from the
actual rig files (before = /tmp/fatal_before.rig saved pre-change)."""
import os, struct, importlib.util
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

def render(path, W, H, centre, half):
    polys = []
    for quads in load_path(path):
        for ink, p in quads:
            verts = [g.proj(list(p[3+k*3:6+k*3])) for k in range(4)]
            rgb, em = g.shade(ink, p[0:3], True)
            polys.append((sum(v[2] for v in verts)/4,
                          [(v[0], v[1]) for v in verts], rgb, em))
    polys.sort(key=lambda t: t[0])
    img = Image.new('RGB', (W, H), (10, 9, 18))
    dr = ImageDraw.Draw(img)
    s = min(W, H) / (2 * half)
    def px(v):
        return (W/2 + (v[0]-centre[0])*s, H/2 - (v[1]-centre[1])*s)
    for _, pts, rgb, em in polys:
        dr.polygon([px(v) for v in pts], fill=rgb)
    glow = img.filter(ImageFilter.GaussianBlur(6))
    return Image.blend(img, Image.blend(img, glow, 0.5), 0.35)

# face centre in transformed rig coords (pre x~0.02,y~8.6 -> x1.38/1.22)
centre = (0.45, 10.45)
W, H = 760, 760
before = render('/tmp/fatal_before.rig', W, H, centre, 2.6)
after = render(os.path.join(g.RIGDIR, 'fatal_scythe.rig'), W, H, centre, 2.6)
mouth = render(os.path.join(g.RIGDIR, 'fatal_scythe.rig'), W, H,
               (0.42, 9.55), 1.25)
out = Image.new('RGB', (W*3, H+64), (16, 14, 26))
out.paste(before, (0, 64)); out.paste(after, (W, 64)); out.paste(mouth, (W*2, 64))
dr = ImageDraw.Draw(out)
fb = ImageFont.truetype(g.FONTB, 34)
for i, t in enumerate(['現行: 不揃い・欠けた歯', 'fix53: 揃った歯列の不気味な笑み', '口アップ']):
    dr.text((i*W+24, 14), t, font=fb, fill=(235, 232, 245))
out.save(os.path.join(HERE, '..', 'preview_fix53_fatal_mouth.png'))
print('saved preview_fix53_fatal_mouth.png', out.size)
