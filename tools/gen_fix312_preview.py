#!/usr/bin/env python3
"""fix312 preview: enemy HP bar with own-HP stepped silhouette
(thick left, right half bottom cut away / thin), no folded tab
poking out at the right end. Asserts Java wiring. Idempotent."""
import pathlib
from PIL import Image, ImageDraw, ImageFont
ROOT = pathlib.Path(__file__).resolve().parent.parent
BAR = (ROOT / "src/main/java/com/example/saomod/client/EnemyHpBar.java").read_text()
assert "clipRight" in BAR
assert "{ 0.16, 0.20 }, { -0.02, -1 }" in BAR  # diagonal step
assert "{ 0.85, 0.20 }" in BAR  # thin right half bottom
assert "0.94, 1.35" not in BAR  # folded tab removed
SS=3; W,H=1280,820
img=Image.new("RGB",(W*SS,H*SS),(0x1C,0x22,0x2A)); d=ImageDraw.Draw(img,"RGBA")
def F(s,b=True):
    n="NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}",s*SS)
def text(xy,s,f,**k): d.text((xy[0]*SS,xy[1]*SS),s,font=f,**k)
def poly(pts,**k): d.polygon([(x*SS,y*SS) for x,y in pts],**k)
for y in range(0,640,4):
    t=y/640; d.rectangle([0,y*SS,W*SS,(y+4)*SS],fill=(int(0x24+0x18*t),int(0x2E+0x20*t),int(0x3A+0x26*t)))
d.rectangle([0,640*SS,W*SS,H*SS],fill=(0x3E,0x5C,0x34))
d.rectangle([0,0,W*SS,64*SS],fill=(0x22,0x22,0x22))
text((24,14),"敵HPバー 右半分下切れ（fix312）",F(28),fill="white")
text((W-620,22),"自分のHPバーと同じ段差／右のちょん出てるのなし",F(18,False),fill=(0xB8,0xDC,0xF2))
def hp(f):
    if f<0.5: return (0xF0,int(0x30+(0xC5-0x30)*f/0.5),0x30)
    t=(f-0.5)/0.5; return (int(0xF5+(0x35-0xF5)*t),int(0xC5+(0xD1-0xC5)*t),0x30)
def clip(pts,cut):
    out=[]
    for i,p in enumerate(pts):
        prev=pts[i-1]
        if (p[0]>=cut)!=(prev[0]>=cut):
            t=(cut-prev[0])/(p[0]-prev[0]); out.append((cut,prev[1]+t*(p[1]-prev[1])))
        if p[0]>=cut: out.append(p)
    return out
def shape(cx,cy,hw,hh,frac,color,decor=True):
    if frac<=0: return
    cut=0.88-frac*1.72
    band=[(-0.84,1),(0.88,1),(0.85,0.20),(-0.90,0.20)]
    block=[(-0.90,0.20),(0.16,0.20),(-0.02,-1),(-1.00,-1)]
    for piece in (band,block):
        pts=clip(piece,cut)
        if len(pts)>=3:
            poly([(cx+x*hw,cy-y*hh) for x,y in pts],fill=color)
    if decor and frac>0.06:
        poly([(cx+(cut+0.10)*hw,cy-0.82*hh),(cx+0.84*hw,cy-0.82*hh),(cx+0.83*hw,cy-0.48*hh),(cx+(cut+0.07)*hw,cy-0.48*hh)],fill=(255,255,255,115))
def ribbon(cx,cy,hw,h,frac,ghost=0):
    hh=h/2
    shape(cx,cy,hw*1.03,hh*1.45,1.0,(255,255,255,242),False)
    shape(cx,cy,hw,hh,1.0,(0x20,0x26,0x2B,224),False)
    if ghost>frac: shape(cx,cy,hw,hh*0.88,ghost,(0xD8,0xE8,0xEC,230),False)
    shape(cx,cy,hw,hh*0.88,frac,hp(frac)+(255,))
    poly([(cx-0.84*hw,cy-hh),(cx-0.66*hw,cy-hh),(cx-0.82*hw,cy+hh),(cx-1.00*hw,cy+hh)],fill=(0xC9,0xD4,0xDC,255))
def cursor(cx,cy,s=9):
    poly([(cx,cy-s*1.7),(cx+s,cy),(cx,cy+s*1.7),(cx-s,cy)],fill=(0xE0,0x20,0x20))
    poly([(cx,cy-s*1.7),(cx+s,cy),(cx,cy),(cx-s,cy)],fill=(0xFF,0x7A,0x4A))
# enlarged single bar, full / half / low
text((70,92),"拡大：満タン",F(18),fill="white"); ribbon(430,145,320,44,1.0)
text((70,192),"拡大：半分（ゴースト付き）",F(18),fill="white"); ribbon(430,245,320,44,0.5,0.68)
text((70,292),"拡大：瀕死（右の細い部分だけ残る）",F(18),fill="white"); ribbon(430,345,320,44,0.16,0.3)
# boss stacked bars
poly([(930,640),(960,500),(1020,440),(1080,500),(1100,640)],fill=(0x2A,0x30,0x38))
d.ellipse([985*SS,420*SS,1075*SS,505*SS],fill=(0x34,0x3C,0x46))
for ex,ey in [(1012,458),(1048,458),(1018,480),(1042,480)]:
    d.ellipse([(ex-7)*SS,(ey-5)*SS,(ex+7)*SS,(ey+5)*SS],fill=(0xFF,0x55,0x55))
cursor(1030,120,11)
text((1030-105,152),"The Skull Reaper",F(26),fill="white")
for row,f in enumerate([0.55,1,1,1,1]):
    ribbon(1030-row*18,215+row*34,190,22,f,0.72 if row==0 else 0)
# normal enemy
d.rectangle([150*SS,560*SS,230*SS,640*SS],fill=(0x3E,0x7A,0x3A))
cursor(190,478,8); ribbon(190,515,105,17,0.45,0.62)
text((70,665),"通常敵：頭上に1本（右に残って左から減る）",F(18,False),fill="white")
text((560,665),"ボス：名前の下に複数バー（上から減る）",F(18,False),fill="white")
img=img.resize((W,H),Image.LANCZOS)
out=ROOT/"preview_fix312_enemy_hp_bar.png"; img.save(out); print(out)
