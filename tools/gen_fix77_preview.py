#!/usr/bin/env python3
"""fix77 preview: sword golem before/after, body + face."""
import os, importlib.util
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(__file__)
ROOT = os.path.join(HERE, '..')
spec = importlib.util.spec_from_file_location(
    'cur', os.path.join(HERE, 'gen_current_xrphan_golem_preview.py'))
# reuse render/polys without running its sheet: exec only up to ROWS
src = open(os.path.join(HERE, 'gen_current_xrphan_golem_preview.py')).read()
src = src.split('# (rig, label')[0]
ns = {'__file__': os.path.join(HERE, 'gen_current_xrphan_golem_preview.py')}
exec(src, ns)
render, polys, g = ns['render'], ns['polys'], ns['g']

OLD = os.path.join(HERE, 'rig_fix76', 'sword_golem.rig')
NEW = os.path.join(ROOT, 'src/main/resources/assets/saomod/rig/sword_golem.rig')
PANELS = [('現行 全身', OLD, 10, (0.0, 5.9), 6.4),
          ('fix77 正面 全身', NEW, 8, (0.0, 5.6), 7.6),
          ('fix77 斜め 全身', NEW, 38, (0.0, 5.6), 7.6),
          ('fix77 顔アップ', NEW, 8, (0.0, 9.35), 2.2)]
CW, CH, LABEL = 560, 560, 96
W, H = CW * 4, CH + LABEL + 64
sheet = Image.new('RGB', (W, H), (9, 11, 17))
dr = ImageDraw.Draw(sheet)
fb = ImageFont.truetype(g.FONTB, 34); fs = ImageFont.truetype(g.FONT, 27)
dr.text((24, 12), 'fix77 ソードゴーレム：金色・巨大剣腕4本・肋骨胴・剣脚・紫菱形目',
        font=fb, fill=(235, 232, 245))
dr.text((20, 64 + 8), 'ソードゴーレム', font=fb, fill=(235, 232, 245))
dr.text((20, 64 + 52), '参考：金色の浮遊ゴーレム（image-4280fee5）／紫菱形目は維持',
        font=fs, fill=(255, 205, 140))
for c, (cap, path, yaw, centre, crop) in enumerate(PANELS):
    img = render(polys(path, yaw_deg=yaw), centre, crop, CW, CH)
    sheet.paste(img, (c * CW, 64 + LABEL))
    dr.text((c * CW + 16, 64 + LABEL + 10), cap, font=fs, fill=(200, 200, 215))
out = os.path.join(ROOT, 'preview_fix77_sword_golem.png')
sheet.save(out)
print('saved', out, sheet.size)
