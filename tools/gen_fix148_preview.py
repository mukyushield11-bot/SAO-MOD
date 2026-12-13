from PIL import Image, ImageDraw
import math, random
W,H=1280,860
img=Image.new("RGB",(W,H),(24,34,28)); d=ImageDraw.Draw(img,"RGBA")
random.seed(148)
# ground blocks in perspective-ish top-down
for gy in range(18):
    for gx in range(30):
        x=gx*44-20; y=gy*48-10
        c=random.choice([(52,86,52),(60,96,58),(46,76,48),(70,104,62)])
        d.rectangle([x,y,x+43,y+47],fill=c)
cx,cy,rx,ry=640,440,560,360
blue=(50,186,255)
d.ellipse([cx-rx,cy-ry,cx+rx,cy+ry],fill=blue+(52,))
# rings (ellipse approx of ground circle)
for s,w,a in [(1.0,10,235),(.93,4,180),(.56,3,130)]:
    d.ellipse([cx-rx*s,cy-ry*s,cx+rx*s,cy+ry*s],outline=(170,230,255,a),width=w)
for i in range(36):
    a=i*math.pi/18; r0=.855 if i%3==0 else .885
    d.line([cx+rx*r0*math.cos(a),cy+ry*r0*math.sin(a),cx+rx*.925*math.cos(a),cy+ry*.925*math.sin(a)],fill=(170,230,255,190),width=4)
# title bar
tz=cy-ry*.76; half=rx*.42
d.rounded_rectangle([cx-half,tz-16,cx+half,tz+16],8,fill=(170,230,255,190))
d.rectangle([cx-half+8,tz-7,cx-half+30,tz+7],fill=blue+(255,))
d.rectangle([cx+half-30,tz-7,cx+half-8,tz+7],fill=blue+(255,))
# centre glyph
g=95
d.line([(cx,cy-g),(cx+g,cy),(cx,cy+g),(cx-g,cy),(cx,cy-g)],fill=(200,240,255,245),width=7,joint="curve")
d.ellipse([cx-30,cy-19,cx+30,cy+19],outline=(200,240,255,220),width=6)
for i in range(3):
    lz=cy+ry*(.34+i*.11); lw=rx*(.30-i*.055)
    d.rounded_rectangle([cx-lw,lz-7,cx+lw,lz+7],6,fill=(190,235,255,200))
# user marker
d.ellipse([cx-10,cy-10,cx+10,cy+10],fill=(255,255,255,255))
d.text((28,24),"fix148: ONE big system window over the whole range (radius 30m, blue rose)",fill=(255,255,255))
img.save("/home/hatch/workspace/minecraft-mod/preview_fix148_system_field.png")
print("saved")
