#!/usr/bin/env python3
"""fix208 preview: Skills > category > individual cascade.
Sword skills separate frame, grey locked until proficiency reaches;
normal skills grey locked at rank 0, click to unlock with SP."""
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
F,Fs,Ft=jf(20),jf(17),jf(24)
ORANGE,PAPER,GREY,DISC,LOCK=(232,163,61),(255,255,255),(136,136,136),(74,74,74),(217,217,217)
d.rectangle([18,16,150,44],fill=(40,40,40)); d.text((28,20),"Mukyu_K",font=Fs,fill=(255,255,255))
d.rectangle([154,16,640,44],fill=(40,40,40)); d.rectangle([158,20,636,40],fill=(110,210,60))
d.rectangle([390,48,640,76],fill=(60,60,60)); d.text((430,52),"20 / 20   Lv.10",font=Fs,fill=(255,255,255))
for i in range(5):
 cx,cy=80,200+i*58; act=i==0
 d.ellipse([cx-24,cy-24,cx+24,cy+24],fill=ORANGE if act else PAPER,outline=(255,255,255),width=3)
 d.ellipse([cx-7,cy-13,cx+7,cy+1],fill=(255,255,255) if act else DISC)
 d.pieslice([cx-14,cy-1,cx+14,cy+20],180,360,fill=(255,255,255) if act else DISC)
def row(x,y,label,active=False,w=200,right=None,locked=False):
 d.rectangle([x+3,y+3,x+w+3,y+41],fill=(0,0,0))
 d.rectangle([x,y,x+w,y+38],fill=LOCK if locked else ORANGE if active else PAPER)
 d.ellipse([x+7,y+6,x+33,y+32],fill=(154,154,154) if locked else DISC)
 if locked: d.text((x+14,y+6),"🔒",font=Fs,fill=(255,255,255))
 ink=(119,119,119) if locked else (255,255,255) if active else GREY
 d.text((x+42,y+8),label,font=F,fill=ink)
 if right: d.text((x+w-10-d.textlength(right,font=Fs),y+10),right,font=Fs,fill=ink)
row(130,140,"Equipment"); row(130,182,"Items"); row(130,224,"Skills",True)
row(345,224,"ソードスキル",True,right="熟練度"); row(345,266,"通常スキル",right="SP 3")
# categories
cats=[("片手剣","3/20",True),("細剣","1/13",False),("両手剣","1/6",False),("短剣","1/3",False),("曲刀","1/3",False),("カタナ","1/7",False),("体術","1/5",False),("二刀流","0/4",False),("OSS","0/3",False),("その他","2/17",False)]
for i,(n,r,a) in enumerate(cats): row(560,110+i*42,n,a,w=190,right=r)
# individual sword skills grey locked
px,py,pw=770,90,470
d.rectangle([px+3,py+3,px+pw+3,py+45],fill=(0,0,0)); d.rectangle([px,py,px+pw,py+42],fill=ORANGE)
d.ellipse([px+8,py+7,px+36,py+35],fill=DISC); d.text((px+46,py+8),"片手剣",font=Ft,fill=(255,255,255))
d.text((px+pw-170,py+11),"熟練度到達で開錠",font=Fs,fill=(255,255,255))
skills=[("スラント",False),("ホリゾンタル",False),("バーチカル",False),("ソニックリープ",True),("ヴォーパルストライク",True),("バーチカル・アーク",True),("シャープネイル",True)]
for i,(n,locked) in enumerate(skills):
 row(px,py+50+i*42,n,active=(i==2),w=pw,right="ロック" if locked else "習得済",locked=locked)
fy=py+50+7*42
d.rectangle([px+3,fy+3,px+pw+3,fy+41],fill=(0,0,0)); d.rectangle([px,fy,px+pw,fy+38],fill=PAPER)
d.text((px+14,fy+8),"灰色ロックは熟練度到達で開錠（別枠）",font=Fs,fill=GREY)
d.text((24,H-70),"通常スキル: 戦闘系→武器防御（灰色ロック）クリックで1SP開錠",font=F,fill=(255,255,255))
d.text((24,H-38),"fix208: スキル→カテゴリ→個別カスケード",font=F,fill=(255,255,255))
out=root/"preview_fix208_skill_cascade.png"; img.save(out); print(out)
