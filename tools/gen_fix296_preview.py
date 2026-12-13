#!/usr/bin/env python3
"""fix296 preview: customize gun really 3D + no enhance/repair.
Root cause was the gun _3d override models not being registered
as additional models, so getModel() returned missing and the
screen fell back to the flat diagonal icon. Asserts the
registration, the button removal, and projects the real
hecate_ii_3d.json elements into the gun window. Idempotent."""
import json, math, pathlib, re
from PIL import Image, ImageDraw, ImageFont
ROOT = pathlib.Path(__file__).resolve().parent.parent
client = (ROOT/"src/main/java/com/example/saomod/client/ClientSetup.java").read_text()
screen = (ROOT/"src/main/java/com/example/saomod/client/GgoWorkbenchScreen.java").read_text()
menu = (ROOT/"src/main/java/com/example/saomod/menu/GgoWorkbenchMenu.java").read_text()
guns = (ROOT/"src/main/java/com/example/saomod/ModGunItems.java").read_text()
assert 'path + "_3d", "inventory"' in client
assert '"hecate_ii_3d", "inventory"' in client
assert "muramasa_f9_pink" in client and "nosada_n2" in client
ids = re.findall(r'gun\("([a-z0-9_]+)"', guns)
models = {p.name[:-8] for p in (ROOT/"src/main/resources/assets/saomod/models/item").glob("*_3d.json")}
registered = [i for i in ids if i not in ("muramasa_f9_pink","nosada_n2")] + ["hecate_ii"]
assert all(i in models for i in registered), [i for i in registered if i not in models]
assert len(registered) == 67, len(registered)
for gone in ("BUTTON_ENHANCE","BUTTON_REPAIR","BTN_Y","clickMenuButton","[ 最大強化 ]","[ 修理"):
    assert gone not in screen and gone not in menu, gone
F="/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FB="/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
def font(n,b=False): return ImageFont.truetype(FB if b else F,n)
S=2; W,H=380*S,300*S
img=Image.new("RGB",(W,H),(10,14,18)); d=ImageDraw.Draw(img)
def R(x,y,w,h,c,outline=None):
    d.rectangle([x*S,y*S,(x+w)*S-1,(y+h)*S-1],fill=c,outline=outline,width=S)
R(0,0,380,276,(16,22,28),(53,182,242))
R(52,5,276,16,(30,155,216))
d.text((190*S,13*S),"CUSTOMIZE GUI",font=font(15,True),fill=(242,247,250),anchor="mm")
d.text((14*S,26*S),"ヘカートⅡ",font=font(13),fill=(242,247,250))
d.text((366*S,26*S),"耐久 1024/1024  付け替え自由",font=font(13),fill=(159,180,192),anchor="ra")
# gun window + grid
R(104,48,172,96,(10,16,22),(53,80,94))
for gx in range(125,276,21): d.line([gx*S,50*S,gx*S,142*S],fill=(20,45,60),width=S)
for gy in range(67,144,19): d.line([106*S,gy*S,274*S,gy*S],fill=(20,45,60),width=S)
d.text((109*S,52*S),"GUN / 銃",font=font(13),fill=(159,180,192))
# project hecate 3d elements (same pose as screen: yaw -14, roll 12, scale 104)
model=json.loads((ROOT/"src/main/resources/assets/saomod/models/item/hecate_ii_3d.json").read_text())
tex=Image.open(ROOT/"src/main/resources/assets/saomod/textures/item/hecate_ii_3d.png").convert("RGBA")
def face_color(uv):
    x0,y0,x1,y1=[int(v) for v in uv]
    px=[tex.getpixel((x,y)) for x in range(x0,max(x1,x0+1)) for y in range(y0,max(y1,y0+1))]
    px=[p for p in px if p[3]>40] or [(120,120,120,255)]
    return tuple(sum(p[i] for p in px)//len(px) for i in range(3))
def corners(e,face):
    (x0,y0,z0),(x1,y1,z1)=e["from"],e["to"]
    return {"south":[(x0,y0,z1),(x1,y0,z1),(x1,y1,z1),(x0,y1,z1)],
            "east":[(x1,y0,z1),(x1,y0,z0),(x1,y1,z0),(x1,y1,z1)],
            "up":[(x0,y1,z1),(x1,y1,z1),(x1,y1,z0),(x0,y1,z0)]}[face]
SHADE={"south":1.0,"east":0.8,"up":1.12}
def project(pt):
    x,y,z=(pt[0]-8)/16,(pt[1]-8)/16,(pt[2]-8)/16
    r=math.radians(12); y,z=y*math.cos(r)-z*math.sin(r),y*math.sin(r)+z*math.cos(r)
    r=math.radians(-14); x,z=x*math.cos(r)+z*math.sin(r),-x*math.sin(r)+z*math.cos(r)
    return ((190+x*104*0.95)*S,(94-y*104*0.95)*S,z)
faces=[]
for e in model["elements"]:
    for face in ("south","east","up"):
        if face not in e["faces"]: continue
        pts=[project(p) for p in corners(e,face)]
        c=face_color(e["faces"][face]["uv"])
        c=tuple(min(255,int(v*SHADE[face])) for v in c)
        faces.append((sum(p[2] for p in pts),[(p[0],p[1]) for p in pts],c))
for _,pts,c in sorted(faces): d.polygon(pts,fill=c,outline=(20,24,28))
d.text((190*S,132*S),"対物ライフル 威力 39.0 弾倉 5/5",font=font(13),fill=(242,247,250),anchor="ma")
# attachment slots with X
slots=[(182,26,"SIGHTS 照準器"),(316,88,"BARREL 銃口"),(238,146,"UNDER 下部"),(48,108,"BULLET マガジン"),(48,62,"STOCK ストック")]
for x,y,label in slots:
    R(x-5,y-5,26,26,(20,29,36),(138,165,178))
    d.line([(x-2)*S,(y-2)*S,(x+18)*S,(y+18)*S],fill=(84,110,122),width=2*S)
    d.line([(x+18)*S,(y-2)*S,(x-2)*S,(y+18)*S],fill=(84,110,122),width=2*S)
    if label.startswith("SIGHTS"):
        d.text(((x-10)*S,(y+8)*S),label,font=font(12),fill=(242,247,250),anchor="rm")
    elif label.startswith("UNDER"):
        d.text(((x+8)*S,(y+20)*S),label,font=font(12),fill=(242,247,250),anchor="ma")
    else:
        d.text(((x+8)*S,(y-16)*S),label,font=font(12),fill=(242,247,250),anchor="ma")
# inventory strip, no buttons beside it
R(100,174,180,90,(26,33,40),(53,80,94))
d.text((102*S,164*S),"インベントリ",font=font(13),fill=(159,180,192))
for row in range(3):
    for col in range(9): R(109+col*18,178+row*18,16,16,(20,26,32),(53,80,94))
for col in range(9): R(109+col*18,236,16,16,(20,26,32),(53,80,94))
d.text((190*S,282*S),"fix296: 銃は3Dモデル表示（_3dモデル67種を登録）／強化・修理ボタン削除",
       font=font(15,True),fill=(242,247,250),anchor="ma")
out=ROOT/"preview_fix296_customize_3d.png"; img.save(out); print(out)
