#!/usr/bin/env python3
"""fix444 preview + wiring asserts. Idempotent.
Valley scenery: terraces / half-timber / floating islets /
snow cabins / red ruins on Aincrad fields."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
ROOT = Path(__file__).resolve().parent.parent
ain = (ROOT/"src/main/java/com/example/saomod/aincrad/Aincrad.java").read_text()
data = (ROOT/"src/main/java/com/example/saomod/aincrad/AincradFloorData.java").read_text()
assert ain.count("ensureValley444(level, floor, data);") == 3
for name in ["buildTerrace444","buildHalfTimber444","buildFloatingIslet444",
             "buildSnowCabin444","buildRedRuin444","valleyMotifs444",
             "valleyPlotClear444","CHERRY_LEAVES","PINK_PETALS",
             "WHITE_CONCRETE","RED_TERRACOTTA","SNOW_BLOCK",
             "CHISELED_SANDSTONE","wholeDungeonFloor(floor) || floor == 100"]:
    assert name in ain, name
for t in ["hasDecor444","markDecor444","decor444"]:
    assert t in data, t
W,H=1400,900
img=Image.new("RGB",(W,H),(24,34,40)); d=ImageDraw.Draw(img)
def font(sz):
    for p in ["/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
              "/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc",
              "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"]:
        try: return ImageFont.truetype(p,sz)
        except Exception: pass
    return ImageFont.load_default()
d.text((48,32),"fix444 アインクラッドに谷の世界観",font=font(40),fill=(245,220,150))
d.text((48,88),"動画valleyの建築を各階層フィールドへ（1回だけ後付け・空き地のみ）",font=font(24),fill=(220,230,235))
# sky / hills backdrop
d.rectangle([48,140,1352,560],fill=(120,185,225))
for i,(x,y,r,c) in enumerate([(200,520,260,(90,170,90)),(560,540,320,(70,155,80)),
                              (950,520,300,(95,175,95)),(1280,545,260,(75,160,85))]):
    d.ellipse([x-r,y-r//2,x+r,y+r//2],fill=c)
# terraces
for i in range(4):
    d.rectangle([90+i*36,500-i*34,430-i*36,530-i*34],fill=(120+i*18,195,95),outline=(80,140,70))
# cherry trees
for x,y in [(260,360),(1120,350),(700,300)]:
    d.rectangle([x-5,y,x+5,y+90],fill=(110,75,55))
    d.ellipse([x-55,y-70,x+55,y+25],fill=(250,175,205))
# conifers
for x,y in [(520,400),(860,410),(1240,430)]:
    d.rectangle([x-4,y+60,x+4,y+105],fill=(90,65,45))
    d.polygon([(x,y-70),(x-42,y+65),(x+42,y+65)],fill=(35,105,70))
# half-timber house
d.rectangle([600,420,760,530],fill=(245,242,235),outline=(60,45,35),width=4)
for x in [600,653,707,760]: d.line([x,420,x,530],fill=(70,50,35),width=7)
d.line([600,475,760,475],fill=(70,50,35),width=7)
d.polygon([(585,425),(680,340),(775,425)],fill=(190,65,50))
d.rectangle([665,480,695,530],fill=(80,55,40))
# floating islet
d.polygon([(980,300),(1120,300),(1050,390)],fill=(120,95,70))
d.ellipse([975,275,1125,315],fill=(95,180,95))
d.rectangle([1035,225,1065,280],fill=(245,242,235))
d.polygon([(1025,228),(1050,200),(1075,228)],fill=(190,65,50))
# snow cabin + peak
d.polygon([(90,560),(210,390),(330,560)],fill=(235,242,248))
d.rectangle([150,480,270,555],fill=(125,90,60))
d.polygon([(140,485),(210,430),(280,485)],fill=(250,250,252))
# red ruin pillars
for x,h in [(1160,120),(1215,85),(1270,140)]:
    d.rectangle([x,560-h,x+28,560],fill=(215,175,130),outline=(170,120,85))
d.rectangle([1150,425,1310,445],fill=(225,185,140))
rows=[
 ("段々畑の緑丘陵","作物テラス＋水路＋桜／ピンク木＋針葉樹"),
 ("赤屋根ハーフティンバー家","白壁・黒梁・赤瓦の急勾配屋根・煙突"),
 ("浮島","逆円錐の島＋桜＋小さな祠＋吊りランタン"),
 ("雪原小屋","雪峰・針葉樹・雪屋根の丸太小屋"),
 ("赤い荒野と遺跡柱","赤土・崩れた柱列・残った梁・祭壇"),
]
y=590
for a,b in rows:
    d.rounded_rectangle([48,y,1352,y+40],8,fill=(34,46,54),outline=(80,105,115))
    d.text((64,y+7),a,font=font(22),fill=(250,225,175))
    d.text((560,y+7),b,font=font(22),fill=(225,235,240))
    y+=47
d.text((48,y+4),"階層の世界観でモチーフ配分（雪=小屋／赤=遺跡／緑=段々畑）。全体迷宮と100層は除く。ZIP不要。",font=font(21),fill=(185,210,220))
out=ROOT/"preview_fix444_valley_scenery.png"; img.save(out); print(out)
