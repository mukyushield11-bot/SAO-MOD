#!/usr/bin/env python3
"""fix85 preview: current Xrphan vs white giant dragon rebuild."""
import os, importlib.util
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(__file__)
ROOT = os.path.join(HERE, '..')
src = open(os.path.join(HERE, 'gen_fix62_preview.py')).read().split('ROWS =')[0]
ns = {'__file__': os.path.join(HERE, 'gen_fix62_preview.py')}
exec(src, ns)
polys, render, g = ns['polys'], ns['render'], ns['g']

RIG = os.path.join(ROOT, 'src/main/resources/assets/saomod/rig/xrphan.rig')
OLD = os.path.join(HERE, 'rig_fix83/xrphan.rig')
CW, CH, LABEL = 620, 620, 80
sheet = Image.new('RGB', (CW * 3, CH + LABEL + 64), (9, 11, 17))
dr = ImageDraw.Draw(sheet)
fb = ImageFont.truetype(g.FONTB, 34)
fs = ImageFont.truetype(g.FONT, 27)
dr.text((24, 12), 'fix85 ゼーファン 白い巨竜（二足立ち・大きな翼膜・長い首）',
        font=fb, fill=(235, 232, 245))
new, side, old = polys(RIG), polys(RIG, yaw_deg=78), polys(OLD)
panels = [('現行 全身', render(old, (0, 6.0), 11.5, CW, CH)),
          ('修正後 全身', render(new, (0, 7.0), 11.5, CW, CH)),
          ('修正後 横全身', render(side, (0, 7.0), 11.5, CW, CH))]
for c, (cap, img) in enumerate(panels):
    sheet.paste(img, (c * CW, 64 + LABEL))
    dr.text((c * CW + 16, 64 + LABEL + 10), cap, font=fs,
            fill=(255, 220, 160) if c else (200, 200, 215))
out = os.path.join(ROOT, 'preview_fix85_xrphan.png')
sheet.save(out)
print('saved', out, sheet.size)
