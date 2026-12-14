#!/usr/bin/env python3
"""fix323 preview: reset wording removed from skill-set dragging.
Asserts the text is gone but reset-on-drop-outside still works."""
import pathlib
from PIL import Image, ImageDraw, ImageFont
ROOT = pathlib.Path(__file__).resolve().parent.parent
J = ROOT / "src/main/java/com/example/saomod"
panel = (J / "client/SkillSetPanel.java").read_text()
screen = (J / "client/GgoWorkbenchScreen.java").read_text()
stacia = (J / "client/StaciaScreen.java").read_text()
menu = (J / "menu/GgoWorkbenchMenu.java").read_text()
net = (J / "network/ModNetwork.java").read_text()
sao = (J / "client/SaoMenuScreen.java").read_text()
assert "class SkillSetPanel" in panel and "dragFromSlot" in panel
assert "SWORD_X" in panel and "swordStack" in panel and "preview" in panel
assert "cyclePreview" in panel and "arrowAt" in panel and "SEL_Y" in panel
assert "SEL_X" in panel and "SEL_W" in panel
assert "CHIP_ICON" in panel and "dragStatus" in panel
assert "離すとリセット" not in panel and "へ移動" in panel and "⇄移動" in panel
assert "status.isEmpty()" in panel and "boxH" in panel
assert "preview.displayName" in panel.split("String selText")[1][:300]
assert "setList.indexOf" not in panel
assert "setSlots()" in panel and "drawSkillMotion" in panel
assert "traySkillAt(mouseX" not in panel  # tray hover no longer drives centre
assert "cyclePreview" in screen and "keyCode == 262" in screen
assert 'sendSkillSet(dragFromSlot, "");' in panel
assert "sendSkillSet(target, dragSkill.id);" in panel
assert "SkillSetPanel" in screen and "skillTab" in screen
assert "TAB_SKILL_X" in screen and "ソードスキル" in screen
assert "attachmentsLocked" in menu and "canDragTo" in menu
assert "skillOnly" in net and "35-customize1" in net
assert "ソードスキルセット" in sao and "OpenGgoPacket(true)" in sao
assert "renderSkillTray" not in stacia and "dragSkill" not in stacia
assert "ソードスキルセットは Customize で" in stacia

SS = 3; W, H = 1280, 810
img = Image.new("RGB", (W*SS, H*SS), (0x05, 0x07, 0x09))
d = ImageDraw.Draw(img, "RGBA")
def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s*SS)
def text(xy, s, f, **k): d.text((xy[0]*SS, xy[1]*SS), s, font=f, **k)
def rect(x, y, w, h, **k): d.rectangle([x*SS, y*SS, (x+w)*SS, (y+h)*SS], **k)
def frame(x, y, w, h, c, wd=2):
    d.rectangle([x*SS, y*SS, (x+w)*SS, (y+h)*SS], outline=c, width=wd*SS)
def center(cx, y, s, f, fill):
    tw = d.textlength(s, font=f) / SS
    text((cx - tw/2, y), s, f, fill=fill)

rect(0, 0, W, 64, fill=(0x22, 0x22, 0x22))
text((24, 14), "「離すとリセット」の文字だけ削除（fix323）", F(28), fill="white")
text((W-520, 22), "枠の外で離すとリセットは従来通り", F(18, False), fill=(0xB8, 0xDC, 0xF2))

# Customize frame mock (380x276 scaled x2.6)
OX, OY, SC = 150, 92, 2.6
def R(x, y, w, h, **k): rect(OX+x*SC, OY+y*SC, w*SC, h*SC, **k)
def FR(x, y, w, h, c, wd=1):
    frame(OX+x*SC, OY+y*SC, w*SC, h*SC, c, wd)
def T(x, y, s, size=9, fill=(0xF2, 0xF7, 0xFA), b=False):
    text((OX+x*SC, OY+y*SC), s, F(int(size*SC), b), fill=fill)
def C(cx, y, s, size=9, fill=(0xF2, 0xF7, 0xFA)):
    center(OX+cx*SC, OY+y*SC, s, F(int(size*SC)), fill)

for i in range(276):
    t = i / 275
    R(0, i, 380, 1, fill=(int(0x14-0x0F*t), int(0x1A-0x13*t), int(0x20-0x17*t)))
FR(0, 0, 380, 276, (0x35, 0x50, 0x5E), 2)
FR(4, 4, 372, 268, (0x35, 0xB6, 0xF2), 1)
# header + tabs
R(52, 5, 276, 16, fill=(0x1E, 0x9B, 0xD8))
C(190, 7, "CUSTOMIZE GUI", 10)
R(12, 5, 44, 16, fill=(0x1A, 0x21, 0x28)); FR(12, 5, 44, 16, (0x35, 0x50, 0x5E))
C(34, 8, "銃", 9, (0x9F, 0xB4, 0xC0))
R(300, 5, 68, 16, fill=(0x1E, 0x9B, 0xD8)); FR(300, 5, 68, 16, (0x35, 0x50, 0x5E))
C(334, 8, "ソードスキル", 9)
# skill panel
R(14, 28, 352, 140, fill=(0x14, 0x1D, 0x24)); FR(14, 28, 352, 140, (0x35, 0x50, 0x5E))
T(22, 33, "SWORD SKILL SET / ソードスキルセット", 9)
T(268, 33, "アイコンをドラッグ→動作枠", 8, (0x9F, 0xB4, 0xC0))
T(330, 40, "開放 42件", 8, (0x35, 0xB6, 0xF2))
LABELS = ["通常", "走り", "空中・落下", "スニーク"]
STATES = [True, False, True, False]
for i, (lab, st) in enumerate(zip(LABELS, STATES)):
    cx = 20 + (i % 2) * 58
    cy = 44 + (i // 2) * 44
    ix = cx + 14
    R(ix, cy, 26, 26, fill=(0x14, 0x1D, 0x24))
    FR(ix, cy, 26, 26, (0xFF, 0xD7, 0x5E) if i == 0 else (0x35, 0xB6, 0xF2) if i == 2 else (0x35, 0x50, 0x5E), 2 if i in (0,2) else 1)
    if st:
        d.line([(OX+(ix+5)*SC)*SS, (OY+(cy+21)*SC)*SS,
                (OX+(ix+21)*SC)*SS, (OY+(cy+5)*SC)*SS],
               fill=(0x7F,0xD4,0xFF), width=3*SS)
        R(ix+21, cy+1, 4, 4, fill=(0xFF, 0xD7, 0x5E))
    else:
        C(ix+13, cy+8, "○", 9, (0x9F, 0xB4, 0xC0))
    if i == 2:
        R(ix, cy+16, 26, 10, fill=(0x1E,0x9B,0xD8))
        C(ix+13, cy+17, "⇄移動", 7)
    C(cx+27, cy+29, ("▶ " if i==0 else "") + lab, 8,
      (0xFF, 0xD7, 0x5E) if i == 0 else (0xF2,0xF7,0xFA) if st else (0x9F, 0xB4, 0xC0))
# centre sword box + skill image
R(140, 44, 68, 88, fill=(0x0A, 0x10, 0x16)); FR(140, 44, 68, 88, (0x35, 0x50, 0x5E))
C(174, 47, "通常", 8, (0xFF, 0xD7, 0x5E))
# sword pictogram (diagonal blade)
for t in range(30):
    R(158+t, 88-t, 4, 4, fill=(0xC8, 0xE6, 0xF5))
R(152, 90, 10, 4, fill=(0x8A, 0x6D, 0x3B))
R(148, 94, 6, 6, fill=(0x5A, 0x46, 0x28))
C(174, 94, "エリュシデータ", 8)
import math
for rr in (26, 20):
    pts=[((OX+(174+math.cos(-2.2+i*0.16)*rr)*SC)*SS,(OY+(78+math.sin(-2.2+i*0.16)*rr)*SC)*SS) for i in range(15)]
    d.line(pts, fill=(0x7F,0xD4,0xFF), width=3*SS)
C(174, 116, "《ソニックリープ》", 8, (0xFF, 0xD7, 0x5E))
C(174, 126, "片手直剣", 7, (0x9F, 0xB4, 0xC0))
# selector bar under centre box
R(94, 134, 12, 12, fill=(0x1E,0x9B,0xD8)); FR(94, 134, 12, 12, (0x35,0xB6,0xF2))
C(100, 136, "◀", 8)
R(108, 134, 132, 12, fill=(0x14,0x1D,0x24)); FR(108, 134, 132, 12, (0x35,0x50,0x5E))
C(174, 136, "通常 《ソニックリープ》", 8, (0xFF,0xD7,0x5E))
R(242, 134, 12, 12, fill=(0x14,0x1D,0x24)); FR(242, 134, 12, 12, (0x35,0x50,0x5E))
C(248, 136, "▶", 8)
COLORS = [(0x7F,0xD4,0xFF),(0xFF,0xD7,0x5E),(0xFF,0x9A,0x3D),(0xB8,0xFF,0x7F),
          (0x7F,0xFF,0xC8),(0xFF,0x7F,0xA8),(0xFF,0xC8,0x7F),(0xC8,0x7F,0xFF)]
import random
random.seed(317)
for r in range(3):
    for c in range(7):
        ix, iy = 222 + c*20, 58 + r*20
        col = COLORS[random.randrange(len(COLORS))]
        R(ix, iy, 18, 18, fill=(0x14, 0x1D, 0x24))
        FR(ix, iy, 18, 18, col)
        d.line([ (OX+(ix+4)*SC)*SS, (OY+(iy+14)*SC)*SS,
                 (OX+(ix+14)*SC)*SS, (OY+(iy+4)*SC)*SS ],
               fill=col, width=2*SS)
        if random.random() < 0.12:
            R(ix+14, iy+1, 3, 3, fill=(0xFF, 0xD7, 0x5E))
# fix323: no bottom strip while dragging outside a slot.
# Dragged icon + name-only ghost near the cursor instead.
R(286, 128, 18, 18, fill=(0x14, 0x1D, 0x24)); FR(286, 128, 18, 18, (0x7F,0xD4,0xFF))
d.line([(OX+290*SC)*SS, (OY+142*SC)*SS, (OX+300*SC)*SS, (OY+132*SC)*SS],
       fill=(0x7F,0xD4,0xFF), width=2*SS)
R(262, 147, 66, 12, fill=(0x14,0x1D,0x24)); FR(262, 147, 66, 12, (0xFF,0x6B,0x6B))
C(295, 149, "《ソニックリープ》", 7, (0xFF,0xD7,0x5E))
# equipment panel + inventory strip below
R(14, 174, 72, 90, fill=(0x1A, 0x21, 0x28)); FR(14, 174, 72, 90, (0x35, 0x50, 0x5E))
C(50, 180, "装備", 9)
R(37, 201, 26, 26, fill=(0x14, 0x1D, 0x24)); FR(37, 201, 26, 26, (0x8A, 0xA5, 0xB2))
d.line([(OX+40*SC)*SS, (OY+204*SC)*SS, (OX+60*SC)*SS, (OY+224*SC)*SS],
       fill=(0x54, 0x6E, 0x7A), width=2*SS)
d.line([(OX+60*SC)*SS, (OY+204*SC)*SS, (OX+40*SC)*SS, (OY+224*SC)*SS],
       fill=(0x54, 0x6E, 0x7A), width=2*SS)
R(100, 174, 180, 90, fill=(0x1A, 0x21, 0x28)); FR(100, 174, 180, 90, (0x35, 0x50, 0x5E))
T(102, 164, "インベントリ", 8, (0x9F, 0xB4, 0xC0))
for r in range(3):
    for c in range(9):
        R(108+c*18, 177+r*18, 17, 17, fill=(0x14, 0x1A, 0x20))
        FR(108+c*18, 177+r*18, 17, 17, (0x35, 0x50, 0x5E))
for c in range(9):
    R(108+c*18, 235, 17, 17, fill=(0x14, 0x1A, 0x20))
    FR(108+c*18, 235, 17, 17, (0x35, 0x50, 0x5E))

img = img.resize((W, H), Image.LANCZOS)
out = ROOT / "preview_fix323_no_reset_text.png"
img.save(out)
print(out)
