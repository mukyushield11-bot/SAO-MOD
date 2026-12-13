#!/usr/bin/env python3
"""fix202 preview: floor-1 Illfang palace-hall boss room."""
from PIL import Image, ImageDraw, ImageFont
import math, pathlib
W,H=1280,720
img=Image.new("RGB",(W,H),(238,242,238)); d=ImageDraw.Draw(img,"RGBA")
try:
    jp=ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",17)
    jpb=ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",23)
    small=ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",14)
except Exception:
    jp=jpb=small=ImageFont.load_default()
d.text((30,16),"1層ボス イルファング・ザ・コボルト・ロード／宮殿ホール (fix202)",font=jpb,fill=(35,45,40))
d.text((30,48),"参考画像風: 白いタイル床＋白い渦模様の緑絨毯、列柱とアーチ窓、奥に玉座の壇",font=jp,fill=(70,80,75))
# perspective hall: entrance bottom, throne far
# floor trapezoid
d.polygon([(180,660),(1100,660),(860,300),(420,300)],fill=(232,228,218),outline=(170,165,150))
for i in range(9):  # tile lines converging
    x0=180+i*115; x1=420+i*55
    d.line([(x0,660),(x1,300)],fill=(205,200,188),width=2)
for j in range(7):
    t=j/6; y=660-t*360; xl=180+t*240; xr=1100-t*240
    d.line([(xl,y),(xr,y)],fill=(205,200,188),width=2)
# green carpet with white swirls
d.polygon([(520,660),(760,660),(690,300),(590,300)],fill=(38,128,92),outline=(245,245,240))
for j in range(14):
    t=j/13; y=650-t*340; cx=640; w=105-t*58
    d.line([(cx-w,y),(cx-w,y-18)],fill=(245,245,240),width=3)
    d.line([(cx+w,y),(cx+w,y-18)],fill=(245,245,240),width=3)
    sx=cx+math.sin(j*0.85)*w*0.55
    d.ellipse([sx-16,y-14,sx+16,y+8],outline=(245,245,240),width=3)
# walls / arched windows / columns
for sgn in (-1,1):
    for i in range(5):
        t=i/4; bx=640+sgn*(430-t*205); by=640-t*330; h=300-t*150; wdt=44-t*18
        d.rectangle([bx-wdt/2,by-h,bx+wdt/2,by],fill=(244,242,236),outline=(180,175,160))
        d.rectangle([bx-wdt/2,by-h,bx+wdt/2,by-h+14],fill=(212,175,55))
        # arched window between columns
        if i<4:
            wx=640+sgn*(378-t*205); wy=600-t*300
            d.rounded_rectangle([wx-20,wy-190+t*70,wx+20,wy],radius=20,fill=(150,205,215),outline=(190,185,170),width=3)
            d.polygon([(wx-13,wy-150+t*55),(wx+13,wy-150+t*55),(wx+13,wy-80+t*40),(wx,wy-62+t*40),(wx-13,wy-80+t*40)],fill=(190,45,40))
# back wall + throne dais
d.rectangle([420,120,860,300],fill=(240,238,230),outline=(180,175,160))
for x in (470,560,690,780):
    d.rounded_rectangle([x,150,x+42,285],radius=20,fill=(150,205,215),outline=(190,185,170),width=3)
d.polygon([(500,330),(780,330),(740,292),(540,292)],fill=(225,222,212),outline=(170,165,150))
d.polygon([(535,300),(745,300),(720,272),(560,272)],fill=(235,232,222),outline=(170,165,150))
d.rectangle([585,168,695,276],fill=(122,62,140),outline=(212,175,55),width=5)
d.polygon([(612,168),(668,168),(640,128)],fill=(190,45,40))
# Illfang silhouette on dais (red kobold, axe+shield)
cx,cy=640,238
d.ellipse([cx-34,cy-58,cx+34,cy+8],fill=(178,58,38))          # bulky body
d.ellipse([cx-22,cy-92,cx+22,cy-50],fill=(190,66,42))          # head
d.polygon([(cx-22,cy-86),(cx-42,cy-112),(cx-8,cy-94)],fill=(190,66,42))  # ears
d.polygon([(cx+22,cy-86),(cx+42,cy-112),(cx+8,cy-94)],fill=(190,66,42))
d.rectangle([cx-24,cy-6,cx+24,cy+26],fill=(122,62,140))         # purple loincloth
d.line([(cx-30,cy-44),(cx-66,cy-96)],fill=(150,48,32),width=15) # axe arm up
d.polygon([(cx-66,cy-96),(cx-92,cy-78),(cx-58,cy-64)],fill=(215,205,185))
d.ellipse([cx+30,cy-40,cx+78,cy+22],fill=(150,105,70),outline=(110,75,45),width=4) # shield
for ex in (-10,10):
    d.ellipse([cx+ex-4,cy-76,cx+ex+4,cy-68],fill=(255,220,80))
# chandeliers
for (x,y) in [(640,86),(470,110),(810,110)]:
    d.line([(x,40),(x,y)],fill=(120,115,100),width=3)
    for dx in (-26,0,26):
        d.ellipse([x+dx-8,y-8,x+dx+8,y+10],fill=(255,214,110),outline=(200,160,60))
d.text((30,676),"迷宮最奥の入口から緑絨毯を進むと、壇の上でイルファングが待ち構える（半分で刀に持ち替え）",font=jp,fill=(70,80,75))
out=pathlib.Path(__file__).resolve().parent.parent/"preview_fix202_illfang_hall.png"
img.save(out); print(out)
