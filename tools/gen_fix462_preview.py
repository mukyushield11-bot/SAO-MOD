#!/usr/bin/env python3
"""fix462 preview: combo FX elements grow with hit count. Idempotent."""
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
# wiring asserts
slash = (ROOT/"src/main/java/com/example/saomod/fx/SlashFx.java").read_text()
for m in ["public static void combo", "public static void overlay",
          "total >= 3 && hit >= 2", "total >= 5 && hit >= 3",
          "total >= 8 && hit >= 5", "geometric", "ribbon", "diamond"]:
    assert m in slash, m
am = (ROOT/"src/main/java/com/example/saomod/ability/AbilityManager.java").read_text()
assert "SlashFx.combo" in am and "dedicatedComboOverlay" in am
assert "STARBURST_HITS, finalHit" in am
saop = (ROOT/"src/main/java/com/example/saomod/ability/SaopSkills.java").read_text()
assert saop.count("SlashFx.combo") >= 2
hit = (ROOT/"src/main/java/com/example/saomod/fx/SlashHitEffect.java").read_text()
assert "5 + intensity * 7" in hit

W,H = 1500,620
img = Image.new("RGB",(W,H),(12,16,28)); d = ImageDraw.Draw(img,"RGBA")
F="/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
font=ImageFont.truetype(F,30); small=ImageFont.truetype(F,19); tiny=ImageFont.truetype(F,16)
d.text((32,20),"fix462 ソードスキル：連撃が多いほど要素が増える（A〜E全部）",fill=(235,242,255),font=font)
d.text((32,58),"A三日月=常時 / B幾何=3連2打目〜 / Cリボン=5連3打目〜 / E二色交差=8連5打目〜 / Dリング+十字=最終打・8連中盤",fill=(160,190,225),font=small)
d.text((32,86),"赤い破片は激減（16〜38個→5〜12個）。単発は静か、16連後半は全部入り。",fill=(255,180,180),font=small)

panels=[(1,"1連・単発","Aのみ"),(3,"3連 最終打","A+B+D"),(5,"5連 4打目","A+B+C"),
        (8,"8連 6打目","A+B+C+E"),(16,"16連 最終打","A+B+C+D+E全部")]
def player(cx,cy):
    d.rounded_rectangle([cx-18,cy-78,cx+18,cy-42],6,fill=(205,190,175,255))
    d.rounded_rectangle([cx-25,cy-40,cx+25,cy+45],8,fill=(35,42,58,255))
    d.rectangle([cx-23,cy+45,cx-5,cy+100],fill=(45,50,66,255))
    d.rectangle([cx+6,cy+45,cx+24,cy+100],fill=(45,50,66,255))
def glow(pts,col,w):
    global d
    layer=Image.new("RGBA",(W,H),(0,0,0,0)); ld=ImageDraw.Draw(layer)
    ld.line(pts,fill=col+(255,),width=w,joint="curve")
    img.paste(Image.alpha_composite(img.convert("RGBA"),layer.filter(ImageFilter.GaussianBlur(6))).convert("RGB"),(0,0))
    d=ImageDraw.Draw(img,"RGBA"); d.line(pts,fill=col+(255,),width=max(2,w//2),joint="curve")

for idx,(total,title,desc) in enumerate(panels):
    x0=32+idx*292; y0=125; x1=x0+272; y1=560; cx=(x0+x1)//2; cy=350
    d.rounded_rectangle([x0,y0,x1,y1],14,fill=(20,28,46,255),outline=(65,95,145,255),width=2)
    d.text((x0+16,y0+12),title,fill=(210,230,255),font=small)
    d.text((x0+16,y1-34),desc,fill=(170,220,255),font=tiny)
    player(cx,cy)
    hit = {1:1,3:3,5:4,8:6,16:16}[total]
    # A crescent
    pts=[(cx+15+math.cos(-2.2+t*3.4)*105, cy-10+math.sin(-2.2+t*3.4)*95) for t in [i/50 for i in range(51)]]
    glow(pts,(70,210,255),11); d.line(pts,fill=(245,255,255,255),width=3)
    if total>=3 and hit>=2:  # B broken arcs + diamonds
        for off,col in [(0,(255,70,200)),(26,(255,220,80))]:
            pts=[]
            for i in range(41):
                t=i/40
                if 0.42<t<0.58: continue
                a=-2.4+t*3.8; pts.append((cx+off+math.cos(a)*112,cy-5+math.sin(a)*100))
            glow(pts,col,6)
        for x,y,s,col in [(cx-105,cy-95,13,(255,70,200)),(cx+108,cy+55,10,(255,220,80))]:
            d.polygon([(x,y-s),(x+s*0.55,y),(x,y+s),(x-s*0.55,y)],outline=col+(255,),width=3)
    if total>=5 and hit>=3:  # C ribbon
        for k,col in enumerate([(90,220,255),(255,70,200)]):
            pts=[]
            for i in range(61):
                t=i/60; a=t*math.tau*1.35+k*math.pi
                pts.append((cx+math.cos(a)*(38+t*72),cy-80+t*165+math.sin(a)*13))
            glow(pts,col,6)
    if total>=8 and hit>=5:  # E dual
        pts=[(cx-20+math.cos(2.1-t*3.2)*100,cy-10+math.sin(2.1-t*3.2)*90) for t in [i/50 for i in range(51)]]
        glow(pts,(190,90,255),9); d.line(pts,fill=(250,255,255,230),width=2)
    if (total>=2 and hit==total):  # D ring+cross final
        d.ellipse([cx-112,cy+52,cx+112,cy+112],outline=(90,225,255,255),width=5)
        for dx,dy in [(92,-88),(-92,-88),(92,72),(-92,72)]:
            glow([(cx,cy-18),(cx+dx,cy-18+dy)],(90,225,255),6)
        d.ellipse([cx-7,cy-25,cx+7,cy-11],fill=(255,255,255,255))

out=ROOT/"preview_fix462_combo_fx.png"; img.save(out); print(out)
