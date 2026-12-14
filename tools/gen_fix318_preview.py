#!/usr/bin/env python3
"""fix318 preview: second reference's straight-ribbon material
(image-3a855068.png) bent into a semicircle as-is
(image-3dc5e0bb.png): thick flat vivid fill flush inside a thick
white border, near-black track, pale ghost, thin highlight line,
right half stepped thin at ~55%. Asserts Java wiring. Idempotent."""
import math, pathlib
from PIL import Image, ImageDraw, ImageFont
ROOT = pathlib.Path(__file__).resolve().parent.parent
BAR = (ROOT / "src/main/java/com/example/saomod/client/EnemyHpBar.java").read_text()
assert "fix318" in BAR and "innerAt" in BAR
assert "double stepDrop = band * 0.55" in BAR
assert "clamp((s - 0.52) / 0.06, 0.0, 1.0)" in BAR   # diagonal step ~55%
assert "-0.030, band + 0.030, stepDrop" in BAR       # thick white border
assert "0.014, band - 0.014, stepDrop" in BAR        # fill flush in border
assert "0x23272C" in BAR and "0xD7E3EA" in BAR       # track / ghost
assert "band * 0.18" in BAR and "band * 0.30" in BAR # thin highlight line
assert "alpha * 0.55F" in BAR
assert "radiusX + row * halfW * 0.045" in BAR        # boss right tips aligned
assert "bandAt" not in BAR and "band * 0.82" not in BAR
assert "Math.PI + s * Math.PI" in BAR                # semicircle kept
assert "double start = 1.0 - Math.min(1.0F, frac)" in BAR  # right anchor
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
text((24,14),"敵HPバー 2枚目の質感そのまま半円（fix318）",F(28),fill="white")
text((W-470,22),"太い白縁／フラットな塗り／右半分は細い",F(18,False),fill=(0xB8,0xDC,0xF2))
def hp(f):
    if f<0.5: return (0xF2,int(0x2E+(0xC8-0x2E)*f/0.5),0x2A)
    t=(f-0.5)/0.5; return (int(0xF6+(0x2E-0xF6)*t),int(0xC8+(0xE3-0xC8)*t),0x2A)
def arc_pt(cx,cy,rx,ry,s,inset):
    a=math.pi+s*math.pi
    return (cx+math.cos(a)*max(1,rx-inset), cy-math.sin(a)*max(1,ry-inset))
def inner_at(s,inner,drop):
    t=max(0.0,min(1.0,(s-0.52)/0.06)); return inner-drop*t
def arc_band(cx,cy,rx,ry,outer,inner,drop,frac,color,gloss_band=0):
    if frac<=0: return
    start=1.0-min(1.0,frac); seg=64
    for i in range(seg):
        s0=max(start,i/seg); s1=(i+1)/seg
        if s1<=start: continue
        poly([arc_pt(cx,cy,rx,ry,s0,outer),arc_pt(cx,cy,rx,ry,s1,outer),
              arc_pt(cx,cy,rx,ry,s1,inner_at(s1,inner,drop)),
              arc_pt(cx,cy,rx,ry,s0,inner_at(s0,inner,drop))],fill=color)
        if gloss_band:
            poly([arc_pt(cx,cy,rx,ry,s0,gloss_band*0.18),arc_pt(cx,cy,rx,ry,s1,gloss_band*0.18),
                  arc_pt(cx,cy,rx,ry,s1,gloss_band*0.30),arc_pt(cx,cy,rx,ry,s0,gloss_band*0.30)],
                 fill=(255,255,255,140))
def gauge(cx,cy,rx,ry,band,frac,ghost=0):
    drop=band*0.55
    arc_band(cx,cy,rx,ry,-4,band+4,drop,1.0,(255,255,255,255))
    arc_band(cx,cy,rx,ry,0,band,drop,1.0,(0x23,0x27,0x2C,247))
    if ghost>frac: arc_band(cx,cy,rx,ry,3,band-3,drop,ghost,(0xD7,0xE3,0xEA,242))
    arc_band(cx,cy,rx,ry,3,band-3,drop,frac,hp(frac)+(255,),gloss_band=band)
def cursor(cx,cy,s=9):
    poly([(cx,cy-s*1.7),(cx+s,cy),(cx,cy+s*1.7),(cx-s,cy)],fill=(0xE0,0x20,0x20))
    poly([(cx,cy-s*1.7),(cx+s,cy),(cx,cy),(cx-s,cy)],fill=(0xFF,0x7A,0x4A))
text((70,74),"拡大：満タン",F(18),fill="white"); gauge(430,112,300,122,42,1.0)
text((70,254),"拡大：半分（ゴースト付き）",F(18),fill="white"); gauge(430,292,300,122,42,0.5,0.68)
text((70,434),"拡大：瀕死（右端だけ残る）",F(18),fill="white"); gauge(430,472,300,122,42,0.16,0.3)
# boss stacked bars: lower rows lengthen left, right tips aligned
poly([(930,640),(960,520),(1020,465),(1080,520),(1100,640)],fill=(0x2A,0x30,0x38))
d.ellipse([985*SS,445*SS,1075*SS,530*SS],fill=(0x34,0x3C,0x46))
for ex,ey in [(1012,483),(1048,483),(1018,505),(1042,505)]:
    d.ellipse([(ex-7)*SS,(ey-5)*SS,(ex+7)*SS,(ey+5)*SS],fill=(0xFF,0x55,0x55))
cursor(1030,105,11)
text((1030-105,137),"The Skull Reaper",F(26),fill="white")
for row,f in enumerate([0.55,1,1,1,1]):
    gauge(1030-row*10,192+row*48,185+row*10,62,21,f,0.72 if row==0 else 0)
text((70,665),"通常敵：頭上に半円1本（左の先から減る）",F(18,False),fill="white")
text((560,665),"ボス：名前の下に半円バー複数（上から減る・右端そろえ）",F(18,False),fill="white")
img=img.resize((W,H),Image.LANCZOS)
out=ROOT/"preview_fix318_enemy_hp_bar.png"; img.save(out); print(out)
