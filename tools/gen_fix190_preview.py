#!/usr/bin/env python3
"""fix190 preview: top-down layout schematics for Aincrad floors 1-6."""
from PIL import Image, ImageDraw, ImageFont
import math, pathlib
W,H=1500,1050
img=Image.new("RGB",(W,H),(18,20,28)); d=ImageDraw.Draw(img)
try:
    F=ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",26)
    f=ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",17)
    fs=ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",14)
except Exception:
    F=f=fs=ImageFont.load_default()
d.text((30,18),"fix190 Aincrad floors 1-6 : distinct town / field / dungeon layouts",fill=(240,240,240),font=F)
floors=[
 ("1F Hajimari no Machi","concentric plaza,\ncolonnade, clock tower,\nBlack Iron Palace +\nprison underground,",(120,190,90)),
 ("2F Urbus (cow)","crater ring town,\nring street + spokes,\nMarome / Taran outside,\nterraces, dojo",(210,160,90)),
 ("3F Zumfut (forest)","winding dirt paths,\nhollow-tree homes,\ngiant trees, mist,\nelf camp, spider cave",(60,160,80)),
 ("4F Rovia (water)","canal grid + bridges,\ntall canal houses,\nshipyard, Yofel Castle,\nmarsh pools",(80,160,220)),
 ("5F Karluin (ruins)","broken avenues,\nspiral village, tents,\nrubble, catacomb hall,\nsquare arena",(90,180,170)),
 ("6F Stachion (puzzle)","street grid, cube\nhouses, star lake,\nGale Castle, camels,\nsquare arena",(230,220,120)),
]
for i,(title,desc,col) in enumerate(floors):
    ox=30+(i%3)*490; oy=70+(i//3)*480
    d.rounded_rectangle([ox,oy,ox+460,oy+450],12,fill=(30,34,46),outline=col,width=3)
    d.text((ox+16,oy+12),title,fill=col,font=F)
    cx,cy,R=ox+150,oy+250,125
    d.ellipse([cx-R,cy-R,cx+R,cy+R],fill=tuple(c//3 for c in col),outline=col,width=2)
    # boss arena north
    if i in (4,5): d.rectangle([cx-34,cy-R+4,cx+34,cy-R+58],outline=(255,90,90),width=3)
    else: d.ellipse([cx-34,cy-R+2,cx+34,cy-R+62],outline=(255,90,90),width=3)
    d.text((cx-28,cy-R+22),"BOSS",fill=(255,120,120),font=fs)
    if i==0:
        for r in (28,48,68): d.ellipse([cx-r,cy-r,cx+r,cy+r],outline=(240,230,200),width=2)
        d.rectangle([cx-70,cy-92,cx+70,cy-62],fill=(70,70,90))
        for x,y in [(70,0),(55,55),(-70,40),(-55,-40)]: d.rectangle([cx+x-14,cy+y-10,cx+x+14,cy+y+10],fill=(200,120,70))
    elif i==1:
        d.ellipse([cx-78,cy-78,cx+78,cy+78],outline=(230,170,100),width=10)
        d.ellipse([cx-48,cy-48,cx+48,cy+48],outline=(240,240,240),width=3)
        for a in range(5):
            x=cx+62*math.cos(a*1.26); y=cy+62*math.sin(a*1.26)
            d.rectangle([x-12,y-9,x+12,y+9],fill=(210,160,90))
        d.rectangle([cx+82,cy+62,cx+112,cy+88],fill=(210,160,90)); d.rectangle([cx-112,cy+58,cx-82,cy+84],fill=(210,160,90))
    elif i==2:
        pts=[(cx+int(math.sin(y/28)*22),cy+y) for y in range(-110,115,8)]; d.line(pts,fill=(190,160,110),width=5)
        for x,y in [(-62,55),(62,60),(-40,-20),(45,-15),(0,85)]:
            d.ellipse([cx+x-24,cy+y-24,cx+x+24,cy+y+24],fill=(40,130,60),outline=(120,220,140))
    elif i==3:
        for line in (-58,58):
            d.line([cx+line,cy-R+8,cx+line,cy+R-8],fill=(70,170,255),width=9)
            d.line([cx-R+8,cy+line,cx+R-8,cy+line],fill=(70,170,255),width=9)
        for x,y in [(-38,-30),(38,-35),(-38,25),(38,28)]:
            d.rectangle([cx+x-11,cy+y-22,cx+x+11,cy+y+22],fill=(240,240,240))
        d.polygon([(cx+62,cy+82),(cx+102,cy+82),(cx+82,cy+58)],fill=(170,120,70))
    elif i==4:
        for a in range(0,360,30):
            x=cx+72*math.cos(math.radians(a)); y=cy+18+52*math.sin(math.radians(a))
            d.rectangle([x-13,y-10,x+13,y+10],fill=(90,190,175))
        for x,y in [(-88,-55),(-60,80),(70,75),(88,-30)]:
            d.rectangle([cx+x-7,cy+y-26,cx+x+7,cy+y+10],fill=(140,200,190))
        d.rectangle([cx-92,cy+58,cx-52,cy+92],outline=(255,220,120),width=3)
        d.text((cx-90,cy+96),"catacomb",fill=(255,220,120),font=fs)
    else:
        for line in range(-96,97,32):
            d.line([cx+line,cy-R+10,cx+line,cy+R-10],fill=(240,240,240),width=2)
            d.line([cx-R+10,cy+line,cx+R-10,cy+line],fill=(240,240,240),width=2)
        cols=[(255,255,255),(80,200,220),(240,220,80),(240,150,190),(150,230,120)]
        for j,(x,y) in enumerate([(-64,-48),(-32,-48),(48,-48),(-64,16),(48,16),(-64,80),(16,80)]):
            d.rectangle([cx+x-15,cy+y-15,cx+x+15,cy+y+15],fill=cols[j%5])
        d.ellipse([cx+48,cy+52,cx+104,cy+104],fill=(70,170,255))
    d.ellipse([cx-5,cy-5,cx+5,cy+5],fill=(255,255,120))
    for j,line in enumerate(desc.split("\n")):
        d.text((ox+286,oy+92+j*24),line,fill=(225,228,235),font=fs)
out=pathlib.Path(__file__).resolve().parent.parent/"preview_fix190_aincrad_floors.png"
img.save(out); print(out)
