#!/usr/bin/env python3
"""fix86 preview: Codex WhiteWyrm Xrphan."""
import os
from PIL import Image, ImageDraw, ImageFont
HERE=os.path.dirname(__file__); ROOT=os.path.join(HERE,'..')
src=open(os.path.join(HERE,'gen_fix62_preview.py')).read().split('ROWS =')[0]
ns={'__file__':os.path.join(HERE,'gen_fix62_preview.py')}; exec(src,ns)
polys,render,g=ns['polys'],ns['render'],ns['g']
RIG=os.path.join(ROOT,'src/main/resources/assets/saomod/rig/xrphan.rig')
CW,CH,LABEL=620,620,80
sheet=Image.new('RGB',(CW*3,CH+LABEL+64),(9,11,17)); dr=ImageDraw.Draw(sheet)
fb=ImageFont.truetype(g.FONTB,34); fs=ImageFont.truetype(g.FONT,27)
dr.text((24,12),'fix86 ゼーファン Codex版 WhiteWyrm',font=fb,fill=(235,232,245))
panels=[('正面 全身',render(polys(RIG),(0,6.5),11.5,CW,CH)),
('横 全身',render(polys(RIG,yaw_deg=78),(0,6.5),11.5,CW,CH)),
('斜め 全身',render(polys(RIG,yaw_deg=35),(0,6.5),11.5,CW,CH))]
for c,(cap,img) in enumerate(panels):
 sheet.paste(img,(c*CW,64+LABEL)); dr.text((c*CW+16,64+LABEL+10),cap,font=fs,fill=(255,220,160))
out=os.path.join(ROOT,'preview_fix86_xrphan.png'); sheet.save(out); print('saved',out,sheet.size)
