#!/usr/bin/env python3
"""fix311 preview: angular SAO ribbon HP gauge. Normal enemy:
straight ribbon over head (silver cap, fold tab). Boss (front
reference image-88747b70.png): cursor + name over head, stacked
bars extending right, cut-off right ends completed with fold.
Asserts Java wiring. Idempotent."""
import pathlib
from PIL import Image, ImageDraw, ImageFont
ROOT = pathlib.Path(__file__).resolve().parent.parent
BAR = (ROOT / "src/main/java/com/example/saomod/client/EnemyHpBar.java").read_text()
assert "ribbonLayers" in BAR and "arcRibbon3D" not in BAR
assert "drawBossHud" in BAR and "getDisplayName" in BAR
assert "halfW * 0.78 - row * halfW * 0.10" in BAR  # staggered tips
assert "0.94, 1.35" in BAR  # folded tab completes right end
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
text((24,14),"敵HPゲージ作り直し（fix311）",F(28),fill="white")
text((W-560,22),"弧を廃止／ボスは名前＋右へ伸びる複数バー",F(18,False),fill=(0xB8,0xDC,0xF2))
def hp(f):
    if f<0.5: return (0xF0,int(0x30+(0xC5-0x30)*f/0.5),0x30)
    t=(f-0.5)/0.5; return (int(0xF5+(0x35-0xF5)*t),int(0xC5+(0xD1-0xC5)*t),0x30)
def shape(cx,cy,hw,hh,frac,color,decor=True):
    if frac<=0: return
    ct=0.88-frac*1.72; cb=0.80-frac*1.80
    poly([(cx+ct*hw,cy-hh),(cx+0.88*hw,cy-hh),(cx+0.80*hw,cy+hh),(cx+cb*hw,cy+hh)],fill=color)
    if decor:
        poly([(cx+0.82*hw,cy-0.90*hh),(cx+0.94*hw,cy-1.35*hh),(cx+1.04*hw,cy-0.95*hh),(cx+0.90*hw,cy-0.45*hh)],fill=color)
        poly([(cx+0.90*hw,cy-0.45*hh),(cx+1.04*hw,cy-0.95*hh),(cx+0.98*hw,cy-0.25*hh),(cx+0.84*hw,cy+0.05*hh)],fill=(0xAE,0xBC,0xC6,255))
        if frac>0.06:
            poly([(cx+(ct+0.10)*hw,cy-0.82*hh),(cx+0.84*hw,cy-0.82*hh),(cx+0.83*hw,cy-0.48*hh),(cx+(ct+0.07)*hw,cy-0.48*hh)],fill=(255,255,255,115))
def ribbon(cx,cy,hw,h,frac,ghost=0):
    hh=h/2
    shape(cx,cy,hw,hh*1.45,1.0,(255,255,255,242))
    shape(cx,cy,hw,hh,1.0,(0x20,0x26,0x2B,224),False)
    if ghost>frac: shape(cx,cy,hw,hh*0.88,ghost,(0xD8,0xE8,0xEC,230),False)
    shape(cx,cy,hw,hh*0.88,frac,hp(frac)+(255,))
    poly([(cx-0.84*hw,cy-hh),(cx-0.66*hw,cy-hh),(cx-0.82*hw,cy+hh),(cx-1.00*hw,cy+hh)],fill=(0xC9,0xD4,0xDC,255))
def cursor(cx,cy,s=9):
    poly([(cx,cy-s*1.7),(cx+s,cy),(cx,cy+s*1.7),(cx-s,cy)],fill=(0xE0,0x20,0x20))
    poly([(cx,cy-s*1.7),(cx+s,cy),(cx,cy),(cx-s,cy)],fill=(0xFF,0x7A,0x4A))
# boss silhouette
poly([(300,640),(330,500),(390,440),(470,500),(500,640)],fill=(0x2A,0x30,0x38))
d.ellipse([355*SS,420*SS,445*SS,505*SS],fill=(0x34,0x3C,0x46))
for ex,ey in [(382,458),(418,458),(388,480),(412,480)]:
    d.ellipse([(ex-7)*SS,(ey-5)*SS,(ex+7)*SS,(ey+5)*SS],fill=(0xFF,0x55,0x55))
cursor(400,150,11)
text((400-105,182),"The Skull Reaper",F(26),fill="white")
# 5 stacked bars extending right, staggered tips, top draining
fracs=[0.55,1,1,1,1]
for row,f in enumerate(fracs):
    cx=400+250-row*26; cy=245+row*34
    ribbon(cx,cy,250,22,f,0.72 if row==0 else 0)
text((820,205),"右端の折り返しまで補完",F(17,False),fill=(0xD8,0xEC,0xF8))
# normal enemy
d.rectangle([150*SS,560*SS,230*SS,640*SS],fill=(0x3E,0x7A,0x3A))
cursor(190,478,8); ribbon(190,515,105,17,0.45,0.62)
text((70,665),"通常敵：頭上に1本（右に残って左から減る）",F(18,False),fill="white")
text((560,665),"ボス：カーソル＋名前の下から右へ複数バー（上から減る）",F(18,False),fill="white")
img=img.resize((W,H),Image.LANCZOS)
out=ROOT/"preview_fix311_enemy_hp_bar.png"; img.save(out); print(out)
