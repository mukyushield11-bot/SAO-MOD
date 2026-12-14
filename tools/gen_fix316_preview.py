#!/usr/bin/env python3
"""fix316 preview: Stacia motion chips -- click セット中 or drag it
out to reset, drag to another chip to move. Asserts Java wiring."""
import pathlib
from PIL import Image, ImageDraw, ImageFont
ROOT = pathlib.Path(__file__).resolve().parent.parent
S = (ROOT / "src/main/java/com/example/saomod/client/StaciaScreen.java").read_text()
assert "dragFromSlot" in S and "dragMoved" in S
assert 'if (!dragMoved && target == dragFromSlot)' in S
assert 'sendSkillSet(dragFromSlot, "");' in S
assert "sendSkillSet(target, dragSkill.id);" in S
assert "slot == dragFromSlot && dragMoved" in S  # 空き preview
SS = 3; W, H = 1280, 810
img = Image.new("RGB", (W*SS, H*SS), (0x14, 0x08, 0x26))
d = ImageDraw.Draw(img, "RGBA")
def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s*SS)
def text(xy, s, f, **k): d.text((xy[0]*SS, xy[1]*SS), s, font=f, **k)
def rect(x, y, w, h, **k): d.rectangle([x*SS, y*SS, (x+w)*SS, (y+h)*SS], **k)
def line(pts, **k): d.line([(x*SS, y*SS) for x, y in pts], **k)
for y in range(0, H, 4):
    t = y / H
    rect(0, y, W, 4, fill=(int(0x2A-0x16*t), int(0x11-0x09*t), int(0x45-0x1F*t)))
rect(0, 0, W, 64, fill=(0x22, 0x22, 0x22))
text((24, 14), "ステイシア 動作枠リセット／移動（fix316）", F(28), fill="white")
text((W-470, 22), "クリック・外へドラッグ＝リセット", F(18, False), fill=(0xB8, 0xDC, 0xF2))

LABELS = ["通常", "走り", "空中・落下", "スニーク"]
def chips(x, y, states, hl=-1):
    # states: list of bool set; hl: highlighted index
    for i, (lab, st) in enumerate(zip(LABELS, states)):
        cx = x + i * 186
        rect(cx, y, 180, 78, fill=(0x3B, 0x2E, 0x8F, 216) if i == hl else (0x4A, 0x16, 0x68, 170))
        d.rectangle([cx*SS, y*SS, (cx+180)*SS, (y+78)*SS],
                    outline=(0x35, 0xD6, 0xF2) if i == hl else (0x8E, 0x2F, 0xA8), width=2*SS)
        tw = d.textlength(lab, font=F(24)) / SS
        text((cx + 90 - tw/2, y + 8), lab, F(24), fill=(0xF6, 0xE9, 0xFF))
        s2 = "● セット中" if st else "○ 空き"
        tw = d.textlength(s2, font=F(22)) / SS
        text((cx + 90 - tw/2, y + 42), s2, F(22),
             fill=(0xFF, 0xD7, 0x5E) if st else (0x8A, 0x73, 0x9E))

def cursor(x, y):
    d.polygon([(x*SS, y*SS), ((x+16)*SS, (y+26)*SS), ((x+7)*SS, (y+24)*SS),
               ((x+11)*SS, (y+38)*SS), ((x+5)*SS, (y+40)*SS), ((x+1)*SS, (y+27)*SS),
               ((x-6)*SS, (y+34)*SS)], fill="white", outline="black")

def ghost(x, y, name):
    rect(x, y, 54, 54, fill=(0x3B, 0x2E, 0x8F, 220))
    d.rectangle([x*SS, y*SS, (x+54)*SS, (y+54)*SS], outline=(0x35, 0xD6, 0xF2), width=2*SS)
    line([(x+12, y+42), (x+42, y+12)], fill=(0x7F, 0xD4, 0xFF), width=3*SS)
    tw = d.textlength(name, font=F(18)) / SS
    rect(x + 27 - tw/2 - 6, y + 58, tw + 12, 30, fill=(0x2E, 0x0D, 0x47, 230))
    text((x + 27 - tw/2, y + 62), name, F(18), fill=(0xFF, 0xD7, 0x5E))

# 1: click セット中 -> reset
text((70, 92), "①「セット中」をクリック → リセット", F(22), fill="white")
chips(70, 132, [True, False, True, False])
cursor(160, 178)
text((850, 150), "→", F(40), fill=(0x35, 0xD6, 0xF2))
chips(70, 240, [False, False, True, False])
# 2: drag out -> reset (source previews 空き)
text((70, 348), "② セット中を外へドラッグして離す → リセット（元枠は空き表示）", F(22), fill="white")
chips(70, 388, [False, False, True, False])
line([(160, 427), (300, 520), (430, 545)], fill=(0x35, 0xD6, 0xF2), width=3*SS)
ghost(430, 520, "《ソニックリープ》")
cursor(465, 555)
# 3: drag to another chip -> move
text((70, 612), "③ 他の動作枠へドラッグ → 移動（元の枠は空きに）", F(22), fill="white")
chips(70, 650, [False, False, True, True], hl=3)
line([(160, 689), (420, 640), (700, 675)], fill=(0xFF, 0xD7, 0x5E), width=3*SS)
ghost(700, 640, "《ソニックリープ》")

img = img.resize((W, H), Image.LANCZOS)
out = ROOT / "preview_fix316_stacia_reset.png"
img.save(out)
print(out)
