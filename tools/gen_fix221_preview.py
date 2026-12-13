#!/usr/bin/env python3
"""fix221 preview: boss defeat opens ascension stair to next gate."""
from PIL import Image, ImageDraw, ImageFont
import os
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT=os.path.join(ROOT,"preview_fix221_ascension_gate.png")
def font(s):
    for p in ("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc","/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"):
        if os.path.exists(p):
            try: return ImageFont.truetype(p,s)
            except Exception: pass
    return ImageFont.load_default()
img=Image.new("RGB",(1280,820),(14,20,30)); d=ImageDraw.Draw(img)
d.text((30,18),"ボス討伐→上フロア転移門アクティベート (fix221)",fill=(255,255,255),font=font(34))
# side view: boss room, sealed stair, shrine
d.rectangle([60,620,760,650],fill=(90,95,105))
d.rectangle([80,380,360,620],fill=(38,44,56),outline=(220,220,230),width=3)
d.rectangle([100,560,340,620],fill=(30,110,60))
d.text((120,400),"ボス部屋（町・村の外）",fill=(255,230,170),font=font(24))
d.ellipse([180,470,260,560],fill=(150,60,50)); d.text((165,575),"フロアボス",fill=(255,200,180),font=font(20))
# seal
d.rectangle([360,500,385,620],fill=(150,90,200),outline=(255,255,255),width=2)
d.text((300,455),"封印扉",fill=(220,180,255),font=font(22))
d.text((255,425),"討伐で開く→",fill=(160,255,190),font=font(22))
# stairs
for i in range(12):
    x=385+i*24; y=620-(i+1)*24
    d.rectangle([x,y,x+24,650],fill=(235,235,240),outline=(120,125,135))
d.text((430,330),"上層への階段",fill=(200,230,255),font=font(24))
# shrine platform + gate
d.rectangle([673,300,800,330],fill=(235,235,240))
d.rectangle([760,150,800,300],fill=(60,65,80),outline=(255,215,120),width=3)
d.rectangle([730,205,760,300],fill=(30,90,160),outline=(120,230,255),width=3)
d.ellipse([718,175,748,205],fill=(120,230,255))
d.polygon([(673,150),(800,150),(736,105)],fill=(180,90,60))
d.text((640,70),"上フロアの転移門",fill=(160,240,255),font=font(24))
d.text((600,355),"右クリックでアクティベート",fill=(255,230,160),font=font(22))
d.text((60,690),"全層共通（100層除く）: 迷宮→ボス部屋→封印階段→転移門の祠",fill=(220,230,240),font=font(22))
d.text((60,730),"町の転移門はアクティベート済みの層だけ移動可（+1層先行は廃止）",fill=(220,230,240),font=font(22))
# side panel
d.rounded_rectangle([840,110,1245,740],16,fill=(28,40,52))
lines=[("流れ",26,(255,230,160)),("1. 迷宮を抜けてボス部屋へ",21,(235,240,245)),("2. フロアボスを倒す",21,(235,240,245)),("　→ 奥の封印扉が開く",20,(190,255,210)),("3. 階段を上って転移門へ",21,(235,240,245)),("4. 右クリックでアクティベート",21,(235,240,245)),("　→ 次の層が解放され移動",20,(190,255,210)),("",16,(255,255,255)),("仕様",26,(255,230,160)),("・討伐だけでは次層は開かない",20,(235,240,245)),("・解放はプレイヤーごと",20,(235,240,245)),("・飛んで封印を越えても",20,(235,240,245)),("　ボス未討伐なら起動不可",20,(235,240,245)),("・既存層は次回訪問時に",20,(235,240,245)),("　1回だけ再生成（建築上書き）",20,(255,190,170))]
y=140
for t,s,c in lines:
    d.text((870,y),t,fill=c,font=font(s)); y+=42
img.save(OUT); print(OUT)
