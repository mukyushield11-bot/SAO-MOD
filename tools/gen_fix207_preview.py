#!/usr/bin/env python3
"""fix207 preview: no proficiency display; skill-PT as cascade rows."""
from PIL import Image, ImageDraw, ImageFont
import pathlib
root=pathlib.Path(__file__).resolve().parent.parent
W,H=1280,720
img=Image.new("RGB",(W,H),(126,178,222)); d=ImageDraw.Draw(img)
for i in range(0,W,64): d.rectangle([i,470,i+63,H],fill=(82,116,66) if (i//64)%2 else (98,136,78))
d.rectangle([0,400,W,470],fill=(70,110,58))
def jf(s):
 for p in ["/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc","/usr/share/fonts/truetype/noto/NotoSansCJK-Bold.ttc"]:
  try: return ImageFont.truetype(p,s)
  except Exception: pass
 return ImageFont.load_default()
F,Fs,Ft=jf(22),jf(18),jf(26)
ORANGE,PAPER,GREY,DISC=(232,163,61),(255,255,255),(136,136,136),(74,74,74)
# HP top-left
d.rectangle([18,16,150,44],fill=(40,40,40)); d.text((28,20),"Mukyu_K",font=Fs,fill=(255,255,255))
d.rectangle([154,16,640,44],fill=(40,40,40)); d.rectangle([158,20,636,40],fill=(110,210,60))
d.rectangle([390,48,640,76],fill=(60,60,60)); d.text((430,52),"20 / 20   Lv.10",font=Fs,fill=(255,255,255))
for i in range(5):
 cx,cy=110,210+i*62; act=i==0
 d.ellipse([cx-26,cy-26,cx+26,cy+26],fill=ORANGE if act else PAPER,outline=(255,255,255),width=3)
 d.ellipse([cx-8,cy-14,cx+8,cy+2],fill=(255,255,255) if act else DISC)
 d.pieslice([cx-15,cy-2,cx+15,cy+22],180,360,fill=(255,255,255) if act else DISC)
def row(x,y,label,active=False,w=230):
 d.rectangle([x+3,y+3,x+w+3,y+45],fill=(0,0,0))
 d.rectangle([x,y,x+w,y+42],fill=ORANGE if active else PAPER)
 d.ellipse([x+8,y+6,x+38,y+36],fill=DISC)
 d.text((x+50,y+9),label,font=F,fill=(255,255,255) if active else GREY)
row(170,150,"Equipment"); row(170,194,"Items"); row(170,238,"Skills",True)
row(420,238,"ソードスキル"); row(420,282,"スキルPT",True)
# cascade skill rows panel (no proficiency)
px,py,pw=700,90,520
d.rectangle([px+3,py+3,px+pw+3,py+48],fill=(0,0,0)); d.rectangle([px,py,px+pw,py+45],fill=ORANGE)
d.ellipse([px+10,py+8,px+40,py+38],fill=DISC); d.text((px+52,py+9),"スキルPT",font=Ft,fill=(255,255,255))
d.text((px+pw-130,py+12),"未使用pt: 3",font=F,fill=(255,255,255))
skills=[("戦闘系","武器防御",3),("戦闘系","索敵",2),("戦闘系","応急手当",1),("料理系","料理",2),("料理系","食材知識",0),("料理系","保存食",0),("採取系","採掘",4),("採取系","木こり",1),("採取系","採集",0),("制作系","鍛冶",2),("制作系","修理",1),("制作系","強化",0)]
for i,(g,name,rank) in enumerate(skills):
 y=py+56+i*40; hover=i==0
 d.rectangle([px+3,y+3,px+pw+3,y+39],fill=(0,0,0))
 d.rectangle([px,y,px+pw,y+36],fill=ORANGE if hover else PAPER)
 d.ellipse([px+8,y+5,px+34,y+31],fill=DISC)
 ink=(255,255,255) if hover else GREY
 d.text((px+46,y+7),g,font=Fs,fill=ink); d.text((px+130,y+7),name,font=Fs,fill=ink)
 for k in range(5):
  cx=px+360+k*20; d.ellipse([cx-6,y+12,cx+6,y+24],fill=(255,255,255) if hover and k<rank else ORANGE if k<rank else (204,204,204))
 d.ellipse([px+pw-44,y+3,px+pw-14,y+33],fill=ORANGE,outline=(255,255,255),width=2)
 d.text((px+pw-36,y+1),"+",font=Ft,fill=(255,255,255))
fy=py+56+12*40
d.rectangle([px+3,fy+3,px+pw+3,fy+39],fill=(0,0,0)); d.rectangle([px,fy,px+pw,fy+36],fill=PAPER)
d.text((px+16,fy+7),"《武器防御》 受けるダメージ -2%/ランク",font=Fs,fill=GREY)
d.text((24,H-38),"fix207: 熟練度は表示しない／スキルPTはカスケード行",font=F,fill=(255,255,255))
out=root/"preview_fix207_skillpt_cascade.png"; img.save(out); print(out)
