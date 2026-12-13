#!/usr/bin/env python3
"""fix192 preview: SAO UI style menu (icon rail + label + cascade)."""
from PIL import Image, ImageDraw, ImageFont
import os
W,H=960,540
img=Image.new('RGB',(W,H),(70,110,140)); d=ImageDraw.Draw(img,'RGBA')
for y in range(H): d.line([(0,y),(W,y)],fill=(50+y//6,90+y//8,120+y//10))
# fake world blobs
for x,y,r,c in [(120,420,90,(60,90,60)),(820,430,120,(55,85,55)),(760,120,60,(200,220,235))]:
    d.ellipse([x-r,y-r//2,x+r,y+r//2],fill=c)
d.rectangle([0,0,W,H],fill=(6,18,30,70))
try:
    F=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',17)
    Fs=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',13)
    Fj=ImageFont.truetype('/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc',16)
    Fjs=ImageFont.truetype('/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc',12)
except Exception:
    F=Fs=Fj=Fjs=ImageFont.load_default()
entries=[('装備','Equipment'),('ステイシアの窓','Stacia Window'),('スキル','Skills'),('GGOカスタマイズ','GGO Customize'),('ギルド','Guild'),('システム','System')]
glyphs=['bag','person','star','cross','banner','gear']
sel=2
railx=250; raily=120; D=46; gap=11
# profile
d.text((railx,raily-38),'Kirito  Lv.48',font=F,fill='white')
for r in range(8):
    inset=(7-r)//2
    d.rectangle([railx+inset,raily-18+r,railx+inset+200,raily-17+r],fill=(58,63,68))
    d.rectangle([railx+inset,raily-18+r,railx+inset+168,raily-17+r],fill=(126,211,33))
def glyph(cx,cy,kind):
    s=2
    if kind=='bag':
        d.rounded_rectangle([cx-11,cy-6,cx+11,cy+12],4,fill='white'); d.arc([cx-7,cy-14,cx+7,cy+2],180,360,fill='white',width=3)
        d.rectangle([cx-11,cy-1,cx+11,cy+2],fill=(43,47,51))
    elif kind=='person':
        d.ellipse([cx-6,cy-13,cx+6,cy-1],fill='white'); d.pieslice([cx-13,cy-2,cx+13,cy+22],180,360,fill='white')
    elif kind=='star':
        import math
        pts=[]
        for i in range(10):
            r=14 if i%2==0 else 6; a=-math.pi/2+i*math.pi/5; pts.append((cx+r*math.cos(a),cy+r*math.sin(a)))
        d.polygon(pts,fill='white')
    elif kind=='cross':
        d.ellipse([cx-12,cy-12,cx+12,cy+12],outline='white',width=3)
        d.line([cx-16,cy,cx-6,cy],fill='white',width=3); d.line([cx+6,cy,cx+16,cy],fill='white',width=3)
        d.line([cx,cy-16,cx,cy-6],fill='white',width=3); d.line([cx,cy+6,cx,cy+16],fill='white',width=3)
        d.ellipse([cx-2,cy-2,cx+2,cy+2],fill='white')
    elif kind=='banner':
        d.line([cx-9,cy-14,cx-9,cy+15],fill='white',width=3)
        d.polygon([(cx-9,cy-14),(cx+12,cy-14),(cx+12,cy+8),(cx+2,cy+2),(cx-9,cy+8)],fill='white')
    else:
        import math
        for i in range(8):
            a=i*math.pi/4; d.line([cx+8*math.cos(a),cy+8*math.sin(a),cx+14*math.cos(a),cy+14*math.sin(a)],fill='white',width=5)
        d.ellipse([cx-10,cy-10,cx+10,cy+10],fill='white'); d.ellipse([cx-4,cy-4,cx+4,cy+4],fill=(43,47,51))
for i,(lab,en) in enumerate(entries):
    y=raily+i*(D+gap); cx,cy=railx+D//2,y+D//2
    d.ellipse([cx-D//2+2,cy-D//2+4,cx+D//2+2,cy+D//2+4],fill=(0,0,0,90))
    col=(245,164,0) if i==sel else (43,47,51)
    d.ellipse([cx-D//2,cy-D//2,cx+D//2,cy+D//2],fill=col)
    if i==sel: d.ellipse([cx-D//2-4,cy-D//2-4,cx+D//2+4,cy+D//2+4],outline='white',width=2)
    glyph(cx,cy,glyphs[i])
# label pill
y=raily+sel*(D+gap); lx=railx+D+12; ly=y+5; lw=185; lh=36
d.polygon([(lx-10,ly+lh//2),(lx,ly+6),(lx,ly+lh-6)],fill=(244,244,244))
d.rectangle([lx+3,ly+3,lx+lw+3,ly+lh+3],fill=(0,0,0,80))
d.rectangle([lx,ly,lx+lw,ly+lh],fill=(244,244,244))
d.text((lx+14,ly+3),entries[sel][0],font=Fj,fill=(45,55,65))
d.text((lx+14,ly+21),entries[sel][1],font=Fs,fill=(107,118,128))
# cascade panel
px=lx+lw+20; py=y; pw=255; rh=36
d.polygon([(px-10,py+rh//2),(px,py+6),(px,py+rh-6)],fill=(245,164,0))
d.rectangle([px+3,py+3,px+pw+3,py+rh+3],fill=(0,0,0,80))
d.rectangle([px,py,px+pw,py+rh],fill=(245,164,0))
d.text((px+14,py+8),'Skills',font=F,fill='white')
by=py+rh+3; bh=95
d.rectangle([px,by,px+pw,by+bh],fill=(244,244,244))
d.text((px+14,by+10),'スキルツリーと動作別',font=Fj,fill=(45,55,65))
d.text((px+14,by+32),'ソードスキルセット、',font=Fj,fill=(45,55,65))
d.text((px+14,by+54),'ユニークスキルの進捗。',font=Fj,fill=(45,55,65))
ay=by+bh+3
d.rectangle([px,ay,px+pw,ay+rh],fill=(226,226,226))
d.text((px+pw//2-24,ay+8),'[ 開く ]',font=Fj,fill=(45,55,65))
d.text((W//2-90,H-30),'E：閉じる　↑↓：選択　Enter：開く',font=Fjs,fill=(255,255,255,200))
out=os.path.expanduser('~/workspace/minecraft-mod/preview_fix192_sao_menu.png')
img.save(out); print(out)
