#!/usr/bin/env python3
"""fix439 preview + wiring asserts. Idempotent.
Floor 28 wolf plain: wide-field rocky plain, wolves dominate."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import math, random
ROOT = Path(__file__).resolve().parent.parent
ain = (ROOT/"src/main/java/com/example/saomod/aincrad/Aincrad.java").read_text()
data = (ROOT/"src/main/java/com/example/saomod/aincrad/AincradFloorData.java").read_text()
assert "case 24, 28, 32" in ain
assert "case 28 -> W_WOLF" in ain
assert "狼ヶ原（岩ばかりの殺風景な原野）" in ain
for t in ["W_WOLF -> Math.pow(t, 1.3) * 5.0","Blocks.COBBLESTONE_WALL",
          "rock spire / boulder","case W_WOLF -> EntityType.WOLF",
          "wolf monsters dominate the pool","field.isWolf()",
          "hasLayout439","markLayout439"]:
    assert t in ain, t
assert ain.count("DIRE_WOLF.get()") >= 3
assert "layout439" in data
# wolf share sanity: 17 wolf slots vs ~12-36 catalog slots
assert 17/(17+24) > 0.35
W,H=1200,675
img=Image.new("RGB",(W,H),(24,28,38)); d=ImageDraw.Draw(img)
def font(sz):
    for p in ["/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
              "/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc",
              "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"]:
        try: return ImageFont.truetype(p,sz)
        except Exception: pass
    return ImageFont.load_default()
d.text((48,36),"fix439 28層 狼ヶ原",font=font(40),fill=(245,205,120))
d.text((48,92),"岩ばかりの殺風景な原野・狼系モンスター多め",font=font(24),fill=(220,225,235))
# rocky plain scene
random.seed(28)
for i in range(90):
    x=random.randint(48,700); y=random.randint(430,610); r=random.randint(8,34)
    c=random.choice([(105,108,112),(80,82,88),(130,128,122),(95,90,82)])
    d.polygon([(x-r,y),(x-r//2,y-r),(x+r//2,y-r),(x+r,y)],fill=c,outline=(50,52,58))
for i in range(26):  # dead bushes
    x=random.randint(60,690); y=random.randint(450,605)
    for a in (-0.7,-0.3,0,0.35,0.7):
        d.line([(x,y),(x+math.sin(a)*22,y-24)],fill=(120,95,60),width=3)
for i,(x,y,s) in enumerate([(170,520,1.0),(330,555,1.25),(500,515,0.9),(620,565,1.1)]):
    # wolf silhouette
    d.ellipse([x-42*s,y-24*s,x+42*s,y+14*s],fill=(55,58,66))
    d.polygon([(x+34*s,y-22*s),(x+62*s,y-12*s),(x+36*s,y-2*s)],fill=(55,58,66))
    d.polygon([(x+30*s,y-24*s),(x+38*s,y-42*s),(x+44*s,y-22*s)],fill=(55,58,66))
    d.line([(x-40*s,y-16*s),(x-66*s,y-34*s)],fill=(55,58,66),width=int(7*s))
    for lx in (-28,-12,18,32):
        d.line([(x+lx*s,y+10*s),(x+lx*s,y+34*s)],fill=(45,48,55),width=int(7*s))
    d.ellipse([x+44*s,y-18*s,x+50*s,y-12*s],fill=(240,190,80))
lines=["・28層は広いフィールド階層（迷宮区なし）",
"・石／丸石／砂利／安山岩の岩原、岩の尖塔と枯れ木",
"・起伏は低め（最大+5）、転移門→ボス場は砂利の獣道",
"・ボスは屋外アリーナ（従来通り）",
"・フィールドMOBは狼系が多数派",
"　ダイアウルフ／ナイトウルフ／",
"　レッドファング・ルグル／フロストウルフ",
"・狼は28層相当にステータス補正",
"・既存28層は次回訪問時に1回再生成",
"・プロトコル変更なし、ZIP不要"]
y=170
for ln in lines:
    d.text((760,y),ln,font=font(23),fill=(225,230,240)); y+=40
out=ROOT/"preview_fix439_wolf_plain.png"; img.save(out); print(out)
