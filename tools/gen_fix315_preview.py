#!/usr/bin/env python3
"""fix315 preview: enemy HP bar as a semicircular arc band
(reference image-140446bd.png), stepped thinner right tip,
right-anchored drain kept. Asserts Java wiring. Idempotent."""
import math, pathlib
from PIL import Image, ImageDraw, ImageFont
ROOT = pathlib.Path(__file__).resolve().parent.parent
BAR = (ROOT / "src/main/java/com/example/saomod/client/EnemyHpBar.java").read_text()
assert "arcLayers" in BAR and "arcBand" in BAR and "arcPoint" in BAR
assert "Math.PI + s * Math.PI" in BAR          # semicircle sweep
assert "double start = 1.0 - Math.min(1.0F, frac)" in BAR  # right anchor
assert "s > 0.88 ? band * 0.55 : band" in BAR  # stepped right tip
assert "ribbonShape" not in BAR and "clipRight" not in BAR  # straight ribbon gone
assert "bossBaseLift" in BAR and "normalRadiusY" in BAR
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
text((24,14),"敵HPバー 半円（fix315）",F(28),fill="white")
text((W-560,22),"半円の弧／右端は段差／右に残って左から減る",F(18,False),fill=(0xB8,0xDC,0xF2))
def hp(f):
    if f<0.5: return (0xF0,int(0x30+(0xC5-0x30)*f/0.5),0x30)
    t=(f-0.5)/0.5; return (int(0xF5+(0x35-0xF5)*t),int(0xC5+(0xD1-0xC5)*t),0x30)
def arc_pt(cx,cy,rx,ry,s,inset):
    a=math.pi+s*math.pi
    return (cx+math.cos(a)*max(1,rx-inset), cy-math.sin(a)*max(1,ry-inset))
def band_at(s,band): return band*0.55 if s>0.88 else band
def arc_band(cx,cy,rx,ry,band,frac,color,gloss=False):
    if frac<=0: return
    start=1.0-min(1.0,frac); seg=44
    for i in range(seg):
        s0=max(start,i/seg); s1=(i+1)/seg
        if s1<=start: continue
        poly([arc_pt(cx,cy,rx,ry,s0,0),arc_pt(cx,cy,rx,ry,s1,0),
              arc_pt(cx,cy,rx,ry,s1,band_at(s1,band)),
              arc_pt(cx,cy,rx,ry,s0,band_at(s0,band))],fill=color)
        if gloss:
            poly([arc_pt(cx,cy,rx,ry,s0,band*0.10),arc_pt(cx,cy,rx,ry,s1,band*0.10),
                  arc_pt(cx,cy,rx,ry,s1,band*0.42),arc_pt(cx,cy,rx,ry,s0,band*0.42)],
                 fill=(255,255,255,102))
def gauge(cx,cy,rx,ry,band,frac,ghost=0):
    arc_band(cx,cy,rx+3,ry+3,band+6,1.0,(255,255,255,242))
    arc_band(cx,cy,rx,ry,band,1.0,(0x20,0x26,0x2B,224))
    if ghost>frac: arc_band(cx,cy,rx,ry,band*0.82,ghost,(0xD8,0xE8,0xEC,230))
    arc_band(cx,cy,rx,ry,band*0.82,frac,hp(frac)+(255,),gloss=True)
def cursor(cx,cy,s=9):
    poly([(cx,cy-s*1.7),(cx+s,cy),(cx,cy+s*1.7),(cx-s,cy)],fill=(0xE0,0x20,0x20))
    poly([(cx,cy-s*1.7),(cx+s,cy),(cx,cy),(cx-s,cy)],fill=(0xFF,0x7A,0x4A))
# enlarged single gauge, full / half / low
text((70,74),"拡大：満タン",F(18),fill="white"); gauge(430,110,300,120,34,1.0)
text((70,252),"拡大：半分（ゴースト付き）",F(18),fill="white"); gauge(430,288,300,120,34,0.5,0.68)
text((70,432),"拡大：瀕死（右端だけ残る）",F(18),fill="white"); gauge(430,468,300,120,34,0.16,0.3)
# boss stacked semicircle bars
poly([(930,640),(960,520),(1020,465),(1080,520),(1100,640)],fill=(0x2A,0x30,0x38))
d.ellipse([985*SS,445*SS,1075*SS,530*SS],fill=(0x34,0x3C,0x46))
for ex,ey in [(1012,483),(1048,483),(1018,505),(1042,505)]:
    d.ellipse([(ex-7)*SS,(ey-5)*SS,(ex+7)*SS,(ey+5)*SS],fill=(0xFF,0x55,0x55))
cursor(1030,105,11)
text((1030-105,137),"The Skull Reaper",F(26),fill="white")
for row,f in enumerate([0.55,1,1,1,1]):
    gauge(1030-row*16,190+row*42,185,58,15,f,0.72 if row==0 else 0)
text((70,665),"通常敵：頭上に半円1本（左の先から減る）",F(18,False),fill="white")
text((560,665),"ボス：名前の下に半円バー複数（上から減る）",F(18,False),fill="white")
img=img.resize((W,H),Image.LANCZOS)
out=ROOT/"preview_fix315_enemy_hp_bar.png"; img.save(out); print(out)
