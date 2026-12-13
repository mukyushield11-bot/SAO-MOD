#!/usr/bin/env python3
"""fix63 preview: Radius face markings (reference image-06d525ae)."""
import os, struct, math, importlib.util
from PIL import Image, ImageDraw, ImageFont, ImageFilter

HERE = os.path.dirname(__file__); ROOT = os.path.join(HERE, '..')
RIG = os.path.join(ROOT, 'src/main/resources/assets/saomod/rig/incarnate.rig')
spec = importlib.util.spec_from_file_location(
    'g50', os.path.join(HERE, 'gen_fix50_face_preview.py'))
g = importlib.util.module_from_spec(spec); spec.loader.exec_module(g)


def polys(path, yaw_deg=0):
    d = open(path, 'rb').read(); o = [0]
    def f():
        v = struct.unpack_from('>f', d, o[0])[0]; o[0] += 4; return v
    def i():
        v = struct.unpack_from('>i', d, o[0])[0]; o[0] += 4; return v
    f(); out = []
    yaw = math.radians(yaw_deg); cy, sy = math.cos(yaw), math.sin(yaw)
    for _ in range(i()):
        i(); i(); f(); f(); f(); f(); f()
        for _ in range(i()):
            ink = i(); p = [f() for _ in range(15)]
            verts = []
            for k in range(4):
                x, y, z = p[3 + k * 3:6 + k * 3]
                verts.append((x * cy + z * sy, y, -x * sy + z * cy))
            rgb, em = g.shade(ink, p[0:3], True)
            out.append((sum(v[2] for v in verts) / 4,
                        [(v[0], v[1]) for v in verts], rgb, em))
    return out


def render(ps, centre, crop, W, H):
    img = Image.new('RGB', (W, H), (11, 13, 20))
    dr = ImageDraw.Draw(img); s = min(W, H) / (crop * 2)
    def px(v):
        return (W / 2 + (v[0] - centre[0]) * s, H / 2 - (v[1] - centre[1]) * s)
    glow_pts = []
    for _, vs, col, em in sorted(ps, key=lambda t: t[0]):
        pts = [px(v) for v in vs]
        if all(x < -80 or x > W + 80 or y < -80 or y > H + 80 for x, y in pts):
            continue
        dr.polygon(pts, fill=col)
        if em:
            glow_pts.append((sum(p[0] for p in pts) / 4,
                             sum(p[1] for p in pts) / 4, col))
    if glow_pts:
        glow = Image.new('RGBA', (W, H), (0, 0, 0, 0))
        gd = ImageDraw.Draw(glow)
        for ex, ey, col in glow_pts:
            if 0 <= ex < W and 0 <= ey < H:
                gd.ellipse([ex - 10, ey - 10, ex + 10, ey + 10],
                           fill=col + (70,))
        glow = glow.filter(ImageFilter.GaussianBlur(6))
        img = Image.alpha_composite(img.convert('RGBA'), glow).convert('RGB')
    return img


CW, CH, LABEL = 640, 640, 100
sheet = Image.new('RGB', (CW * 3, CH + LABEL + 64), (9, 11, 17))
dr = ImageDraw.Draw(sheet)
fb = ImageFont.truetype(g.FONTB, 34); fs = ImageFont.truetype(g.FONT, 27)
dr.text((24, 12), 'fix63 ラディウス顔紋様（白い顔・赤吊り目・額/頬の赤紋様・髪の赤丸目）',
        font=fb, fill=(235, 232, 245))
panels = [('顔アップ', render(polys(RIG), (0, 8.9), 2.6, CW, CH)),
          ('顔まわり', render(polys(RIG), (0, 9.4), 4.2, CW, CH)),
          ('全身', render(polys(RIG), (0, 6.0), 7.6, CW, CH))]
for c, (cap, img) in enumerate(panels):
    sheet.paste(img, (c * CW, 64 + LABEL))
    dr.text((c * CW + 16, 64 + 10), cap, font=fs, fill=(255, 220, 160))
out = os.path.join(ROOT, 'preview_fix63_radius.png')
sheet.save(out); print('saved', out, sheet.size)
