#!/usr/bin/env python3
"""fix266 preview: learned-skill icons in bottom-right tray,
dragged onto motion chips. Idempotent."""
import pathlib, math
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
JAVA = (ROOT / "src/main/java/com/example/saomod/client/StaciaScreen.java").read_text()
for token in ("TRAY_X = 276, TRAY_Y = 176", "dragSkill", "mouseReleased",
              "drawSkillIcon", "開放スキル", "● セット中"):
    assert token in JAVA, token
assert "renderSkillPicker" not in JAVA

S = 3
W, H = 380 * S, 276 * S + 70
img = Image.new("RGB", (W, H), (0x2A, 0x11, 0x45))
d = ImageDraw.Draw(img, "RGBA")
B = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
R = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
title = ImageFont.truetype(B, 30); small = ImageFont.truetype(R, 19)
f = ImageFont.truetype(B, 24); fs = ImageFont.truetype(R, 22)

def rect(x, y, w, h, fill, outline=None, width=2):
    d.rectangle([x*S, 70+y*S, (x+w)*S-1, 70+(y+h)*S-1], fill=fill,
                outline=outline, width=width if outline else 1)
def text(x, y, s, font=fs, fill=(246,233,255), center=None):
    if center is not None:
        x = center - d.textlength(s, font=font)/S/2
    d.text((x*S, 70+y*S), s, font=font, fill=fill)
def line(x1,y1,x2,y2,fill,w=5):
    d.line([x1*S,70+y1*S,x2*S,70+y2*S], fill=fill, width=w)

d.rectangle([0,0,W,64], fill=(0x22,0x22,0x22))
d.text((24,14), "ステイシアの窓 ソードスキル設定（fix266）", font=title, fill="white")
d.text((W-470,20), "右下アイコンをドラッグ→動作枠", font=small, fill=(0xB8,0xDC,0xF2))
FRAME=(225,79,216); DIM=(142,47,168); PANEL=(46,13,71); TEXTD=(201,166,232)
CYAN=(53,214,242); GOLD=(255,215,94)
rect(0,0,380,276,(26,10,46),FRAME)
rect(14,8,324,26,(74,22,104),FRAME)
text(24,11,"STACIA SYSTEM WINDOW",f); text(24,22,"UNIT TYPE: OBJECT / WEAPON",fs,TEXTD)
rect(14,42,92,124,(120,20,110),FRAME); text(0,50,"UNIT ID:",fs,center=60)
rect(43,85,34,34,(58,20,84),(240,230,255)); text(0,126,"エリュシデータ",fs,center=60)
for i,lab in enumerate(["UNIQUE","9 — 1.6","ATK/SPD"]):
    rect(114,42+i*40,56,34,(59,46,143),(110,92,255)); text(0,52+i*40,lab,fs,center=142)
for i,lab in enumerate(["CLASS  [ CLASS: 36 ]","DURABILITY  ∞","詳細…"]):
    rect(178,42+i*40,188,34 if i<2 else 24,PANEL,FRAME); text(186,47+i*40,lab,fs)
rect(14,172,92,88,PANEL,FRAME); text(22,177,"WINGS",f); text(0,202,"羽なし",fs,TEXTD,center=60)

# motion chips
rect(114,148,252,26,PANEL,FRAME)
chips=[("通常",True),("走り",True),("空中",False),("スニーク",False),("落下",True)]
for i,(lab,is_set) in enumerate(chips):
    cx=116+i*50
    hl = i==1
    rect(cx,150,48,22,(59,46,143) if hl else (58,20,84), CYAN if hl else DIM, 4 if hl else 2)
    text(0,151,lab,fs,center=cx+24)
    text(0,161,"● セット中" if is_set else "○ 空き",fs,GOLD if is_set else (138,115,158),center=cx+24)

# inventory
for r in range(3):
    for c in range(9):
        rect(109+c*18,178+r*18,18,18,(58,20,84),DIM,1)
for c in range(9):
    rect(109+c*18,236,18,18,(58,20,84),DIM,1)

# tray
rect(276,176,90,88,PANEL,FRAME)
text(282,181,"開放スキル",fs); text(340,181,"14件",fs,CYAN)
colors=[(127,212,255),(255,215,94),(255,154,61),(184,255,127),(127,255,200),
        (255,127,168),(255,200,127),(200,127,255),(255,255,255),(154,209,255),
        (127,212,255),(255,215,94)]
kinds=["slash","thrust","multi","dash","aoe","defense","taunt","ranged","disarm","stun","slash","multi"]
def icon(ix,iy,color,kind,selected=False,setdot=False):
    rect(ix,iy,18,18,(59,46,143) if selected else (58,20,84), CYAN if selected else color, 4 if selected else 2)
    cx,cy=ix+9,iy+9
    if kind=="slash": line(cx-5,cy+5,cx+5,cy-5,color)
    elif kind=="thrust":
        line(cx-6,cy,cx+4,cy,color); line(cx+1,cy-3,cx+5,cy,color); line(cx+1,cy+3,cx+5,cy,color)
    elif kind=="multi":
        line(cx-6,cy+4,cx+2,cy-4,color); line(cx-3,cy+6,cx+5,cy-2,color); line(cx-6,cy-1,cx-1,cy-6,color)
    elif kind=="dash":
        for dy in (-4,0,4): line(cx-6,cy+dy,cx-1,cy+dy,color)
        line(cx+1,cy-4,cx+6,cy,color); line(cx+1,cy+4,cx+6,cy,color)
    elif kind=="aoe":
        line(cx,cy-6,cx,cy+6,color); line(cx-6,cy,cx+6,cy,color)
        line(cx-4,cy-4,cx+4,cy+4,color); line(cx-4,cy+4,cx+4,cy-4,color)
    elif kind=="defense":
        rect(cx-5,cy-6,11,10,None,color,4); line(cx-5,cy+4,cx,cy+7,color); line(cx+5,cy+4,cx,cy+7,color)
    elif kind=="taunt":
        line(cx-5,cy-2,cx+3,cy-6,color); line(cx-5,cy+2,cx+3,cy+6,color); line(cx+3,cy-6,cx+3,cy+6,color)
    elif kind=="ranged":
        line(cx-3,cy-6,cx-6,cy,color); line(cx-6,cy,cx-3,cy+6,color); line(cx-4,cy,cx+6,cy,color)
    elif kind=="disarm":
        line(cx-5,cy+5,cx+5,cy-5,color); line(cx-5,cy-5,cx+5,cy+5,(255,85,85))
    elif kind=="stun":
        for i in range(6):
            a=i*math.pi/3; px=cx+round(math.cos(a)*5); py=cy+round(math.sin(a)*5)
            rect(px-1,py-1,2,2,color)
    if setdot: rect(ix+14,iy+1,3,3,GOLD)
for i,(c,k) in enumerate(zip(colors,kinds)):
    icon(281+(i%4)*20, 194+(i//4)*20, c, k, selected=(i==1), setdot=i in (0,2,10))
text(0,253,"ドラッグ→動作枠 ▼1/2",fs,TEXTD,center=321)

# drag ghost + arrow to 走り chip
icon(228,196,(255,215,94),"thrust",selected=True)
rect(196,216,82,12,(46,13,71),None)
text(0,217,"《リニアー》",fs,GOLD,center=237)
line(232,196,196,176,CYAN,4); line(196,176,206,178,CYAN,4); line(196,176,198,186,CYAN,4)

out = ROOT/"preview_fix266_skill_tray_drag.png"
img.save(out); print(out)
