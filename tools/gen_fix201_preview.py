#!/usr/bin/env python3
"""fix201 preview: proficiency list + skill point allocation (mock)."""
from PIL import Image, ImageDraw, ImageFont
import pathlib
root = pathlib.Path(__file__).resolve().parent.parent
W, H = 1140, 640
img = Image.new("RGB", (W, H), (26, 10, 45))
d = ImageDraw.Draw(img)
def font(size):
    for p in ["/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
              "/usr/share/fonts/truetype/noto/NotoSansCJK-Bold.ttc"]:
        try: return ImageFont.truetype(p, size)
        except Exception: pass
    return ImageFont.load_default()
# try CJK first for Japanese
def jfont(size):
    for p in ["/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",
              "/usr/share/fonts/truetype/noto/NotoSansCJK-Bold.ttc",
              "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"]:
        try: return ImageFont.truetype(p, size)
        except Exception: pass
    return ImageFont.load_default()
F, Fs, Ft = jfont(26), jfont(19), jfont(32)
d.rectangle([8,8,W-8,H-8], outline=(225,79,216), width=3)
d.rectangle([30,24,760,76], fill=(74,22,104), outline=(225,79,216), width=2)
d.text((48,28), "熟練度 / スキルPT", font=Fs, fill=(246,233,255))
d.text((300,38), "熟練度は最大2000。神器・銃にはない", font=Fs, fill=(201,166,232))
d.rectangle([790,24,1110,76], fill=(59,46,143), outline=(53,214,242), width=2)
d.text((880,38), "ソードスキル", font=F, fill=(255,255,255))
# left proficiency
d.rectangle([30,96,540,600], fill=(46,13,71), outline=(142,47,168), width=2)
d.text((48,108), "熟練度（プレイヤー依存）", font=F, fill=(246,233,255))
cats=[("片手剣",1240),("細剣",860),("両手剣",420),("短剣",300),("曲刀",510),
("カタナ",980),("体術",120),("二刀流",640),("槍",380),("斧",200),
("ハンマー",90),("鎌",150),("投擲",730),("弓",260),("盾",340)]
for i,(name,v) in enumerate(cats):
    y=144+i*28
    d.text((48,y), name, font=Fs, fill=(246,233,255))
    d.rectangle([170,y+3,380,y+17], fill=(74,22,104))
    d.rectangle([170,y+3,170+210*v//2000,y+17], fill=(53,214,242))
    d.text((470,y), str(v), font=Fs, fill=(255,255,255))
d.text((48,572), "神器・銃は上がらない／投擲は当てると上昇", font=Fs, fill=(201,166,232))
# right normal skills
d.rectangle([570,96,1110,600], fill=(46,13,71), outline=(142,47,168), width=2)
d.text((590,108), "スキル（pt割り振り）", font=F, fill=(246,233,255))
d.text((940,108), "未使用pt: 3", font=F, fill=(255,215,94))
skills=[("戦闘系","武器防御",3),("戦闘系","索敵",2),("戦闘系","応急手当",1),
("料理系","料理",2),("料理系","食材知識",0),("料理系","保存食",0),
("採取系","採掘",4),("採取系","木こり",1),("採取系","採集",0),
("制作系","鍛冶",2),("制作系","修理",1),("制作系","強化",0)]
for i,(g,name,rank) in enumerate(skills):
    y=150+i*36
    d.text((590,y), g, font=Fs, fill=(201,166,232))
    d.text((680,y), name, font=Fs, fill=(246,233,255))
    d.text((830,y), "●"*rank+"○"*(5-rank), font=Fs, fill=(85,255,85) if rank else (201,166,232))
    d.rectangle([1040,y-3,1084,y+25], fill=(59,46,143), outline=(53,214,242), width=2)
    d.text((1054,y-2), "+", font=F, fill=(255,255,255))
d.text((590,572), "レベルアップで1pt。+で割り振り", font=Fs, fill=(201,166,232))
out=root/"preview_fix201_proficiency.png"
img.save(out); print(out)
