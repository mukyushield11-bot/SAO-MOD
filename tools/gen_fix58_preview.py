#!/usr/bin/env python3
"""fix58 preview: round eyes on all non-Golem bosses.
Renders the actual rigs (before = /tmp/fix58_before, after = current
resource dir) cropped to the face, near-front camera like fix50."""
import os, math, importlib.util
from PIL import Image, ImageDraw, ImageFont, ImageFilter

HERE = os.path.dirname(__file__)
spec = importlib.util.spec_from_file_location(
    'g50', os.path.join(HERE, 'gen_fix50_face_preview.py'))
g = importlib.util.module_from_spec(spec); spec.loader.exec_module(g)

TARGETS = ['xrphan', 'illfang', 'illfang2', 'skull_reaper',
           'gleam_eyes', 'incarnate', 'nicholas']

def render(path, centre, crop, W, H):
    import struct
    d = open(path, 'rb').read(); o = [0]
    def f():
        v = struct.unpack_from('>f', d, o[0])[0]; o[0] += 4; return v
    def i():
        v = struct.unpack_from('>i', d, o[0])[0]; o[0] += 4; return v
    f(); polys = []
    for _ in range(i()):
        i(); i(); [f() for _ in range(5)]
        for _ in range(i()):
            ink = i(); p = [f() for _ in range(15)]
            verts = [g.proj(list(p[3+k*3:6+k*3])) for k in range(4)]
            rgb, em = g.shade(ink, p[0:3], True)
            polys.append((sum(v[2] for v in verts) / 4,
                          [(v[0], v[1]) for v in verts], rgb, em))
    polys.sort(key=lambda t: t[0])
    img = Image.new('RGB', (W, H), (11, 13, 20))
    dr = ImageDraw.Draw(img)
    s = W / (crop * 2)
    def px(v):
        return (W/2 + (v[0] - centre[0] * g.CY) * s,
                H/2 - (v[1] - centre[1]) * s)
    eye_pts = []
    for _, vs, col, em in polys:
        pts = [px(v) for v in vs]
        if all(x < -60 or x > W+60 or y < -60 or y > H+60 for x, y in pts):
            continue
        dr.polygon(pts, fill=col)
        if em:
            eye_pts.append((sum(p[0] for p in pts)/len(pts),
                            sum(p[1] for p in pts)/len(pts), col))
    if eye_pts:
        glow = Image.new('RGBA', (W, H), (0, 0, 0, 0))
        gd = ImageDraw.Draw(glow)
        for ex, ey, col in eye_pts:
            if 0 <= ex < W and 0 <= ey < H:
                gd.ellipse([ex-14, ey-14, ex+14, ey+14], fill=col + (100,))
        glow = glow.filter(ImageFilter.GaussianBlur(8))
        img = Image.alpha_composite(img.convert('RGBA'), glow).convert('RGB')
    return img

CW, CH, LABEL = 520, 520, 52
cols = 4  # boss pairs per row (before/after)
rows = math.ceil(len(TARGETS) / cols)
W, H = CW * 2 * cols, rows * (CH + LABEL) + 64
sheet = Image.new('RGB', (W, H), (9, 11, 17))
dr = ImageDraw.Draw(sheet)
fb = ImageFont.truetype(g.FONTB, 36)
fs = ImageFont.truetype(g.FONT, 30)
dr.text((24, 12), 'fix58 他ボスの目を丸く（左:前 / 右:後）　ゴーレム紫菱形・カガチ・アビッサル・フェイタルは維持',
        font=fb, fill=(235, 232, 245))
cfgs = {c[0]: c for c in g.BOSSES}
for idx, name in enumerate(TARGETS):
    cfg = cfgs[name]
    label, centre, crop = cfg[1], cfg[2], cfg[3]
    r, c = divmod(idx, cols)
    x0, y0 = c * CW * 2, 64 + r * (CH + LABEL)
    dr.text((x0 + 16, y0 + 6), label, font=fb, fill=(235, 232, 245))
    before = render(os.path.join('/tmp/fix58_before', name + '.rig'),
                    centre, crop, CW, CH)
    after = render(os.path.join(g.RIGDIR, name + '.rig'),
                   centre, crop, CW, CH)
    sheet.paste(before, (x0, y0 + LABEL))
    sheet.paste(after, (x0 + CW, y0 + LABEL))
    dr.text((x0 + 16, y0 + LABEL + 10), '前', font=fs, fill=(200, 200, 215))
    dr.text((x0 + CW + 16, y0 + LABEL + 10), '後', font=fs, fill=(255, 220, 160))
out = os.path.join(HERE, '..', 'preview_fix58_round_eyes.png')
sheet.save(out)
print('saved', out, sheet.size)
