#!/usr/bin/env python3
"""fix205 preview: proficiency / skill points in the SAO menu (mock).

White/orange cascade style of the SAO UI screenshots: circular
icon rail, white cascade rows, orange hover. No Welcome text and
no bottom-right HP bar.
"""
from PIL import Image, ImageDraw, ImageFont
import pathlib
root = pathlib.Path(__file__).resolve().parent.parent
W, H = 1280, 720
img = Image.new("RGB", (W, H), (92, 128, 74))
d = ImageDraw.Draw(img)
# simple field backdrop
for i in range(0, W, 64):
    d.rectangle([i, 470, i + 63, H], fill=(82, 116, 66) if (i // 64) % 2 else (98, 136, 78))
d.rectangle([0, 0, W, 470], fill=(126, 178, 222))
d.rectangle([0, 400, W, 470], fill=(70, 110, 58))
def jfont(size):
    for p in ["/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",
              "/usr/share/fonts/truetype/noto/NotoSansCJK-Bold.ttc",
              "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"]:
        try:
            return ImageFont.truetype(p, size)
        except Exception:
            pass
    return ImageFont.load_default()
F, Fs, Ft = jfont(22), jfont(18), jfont(26)
ORANGE, PAPER, GREY, DISC = (232, 163, 61), (255, 255, 255), (136, 136, 136), (74, 74, 74)
# HP gauge top-left only (fix187), nothing bottom-right
d.rectangle([18, 16, 150, 44], fill=(40, 40, 40))
d.text((28, 20), "Mukyu_K", font=Fs, fill=(255, 255, 255))
d.rectangle([154, 16, 640, 44], fill=(40, 40, 40))
d.rectangle([158, 20, 636, 40], fill=(110, 210, 60))
d.rectangle([390, 48, 640, 76], fill=(60, 60, 60))
d.text((430, 52), "20 / 20   Lv.10", font=Fs, fill=(255, 255, 255))
# circular icon rail
for i in range(5):
    cx, cy = 120, 210 + i * 62
    active = i == 0
    d.ellipse([cx - 26, cy - 26, cx + 26, cy + 26],
              fill=ORANGE if active else PAPER, outline=(255, 255, 255), width=3)
    d.ellipse([cx - 8, cy - 14, cx + 8, cy + 2], fill=(255, 255, 255) if active else DISC)
    d.pieslice([cx - 15, cy - 2, cx + 15, cy + 22], 180, 360,
               fill=(255, 255, 255) if active else DISC)
# cascade rows: Equipment / Items / Skills(orange) then children
def row(x, y, label, active=False, w=250):
    d.rectangle([x + 3, y + 3, x + w + 3, y + 45], fill=(0, 0, 0))
    d.rectangle([x, y, x + w, y + 42], fill=ORANGE if active else PAPER)
    d.ellipse([x + 8, y + 6, x + 38, y + 36], fill=DISC)
    d.text((x + 50, y + 9), label, font=F,
           fill=(255, 255, 255) if active else GREY)
row(180, 150, "Equipment")
row(180, 194, "Items")
row(180, 238, "Skills", active=True)
row(450, 238, "ソードスキル")
row(450, 282, "熟練度/スキルPT", active=True)
# proficiency panel (white, orange header)
px, py, pw, ph = 720, 110, 520, 520
d.rectangle([px + 4, py + 5, px + pw + 4, py + ph + 5], fill=(0, 0, 0))
d.rectangle([px, py, px + pw, py + ph], fill=PAPER)
d.rectangle([px, py, px + pw, py + 46], fill=ORANGE)
d.ellipse([px + 10, py + 8, px + 40, py + 38], fill=DISC)
d.text((px + 52, py + 10), "熟練度 / スキルPT", font=Ft, fill=(255, 255, 255))
d.text((px + pw - 130, py + 12), "未使用pt: 3", font=F, fill=(255, 255, 255))
d.text((px + 16, py + 58), "熟練度（最大2000）", font=Fs, fill=(85, 85, 85))
d.text((px + 276, py + 58), "スキル（pt割り振り）", font=Fs, fill=(85, 85, 85))
d.line([px + pw // 2, py + 56, px + pw // 2, py + ph - 36], fill=(189, 189, 189), width=2)
cats = [("片手剣",1240),("細剣",860),("両手剣",420),("短剣",300),("曲刀",510),
        ("カタナ",980),("体術",120),("二刀流",640),("槍",380),("斧",200),
        ("ハンマー",90),("鎌",150),("投擲",730),("弓",260),("盾",340)]
for i, (name, v) in enumerate(cats):
    y = py + 92 + i * 27
    if i % 2:
        d.rectangle([px + 8, y - 3, px + 252, y + 24], fill=(238, 238, 238))
    d.text((px + 14, y), name, font=Fs, fill=GREY)
    d.rectangle([px + 92, y + 5, px + 196, y + 16], fill=(221, 221, 221))
    d.rectangle([px + 92, y + 5, px + 92 + 104 * v // 2000, y + 16], fill=(122, 199, 79))
    d.text((px + 206, y), str(v), font=Fs, fill=(85, 85, 85))
skills = [("戦闘系","武器防御",3),("戦闘系","索敵",2),("戦闘系","応急手当",1),
          ("料理系","料理",2),("料理系","食材知識",0),("料理系","保存食",0),
          ("採取系","採掘",4),("採取系","木こり",1),("採取系","採集",0),
          ("制作系","鍛冶",2),("制作系","修理",1),("制作系","強化",0)]
for i, (g, name, rank) in enumerate(skills):
    y = py + 92 + i * 34
    hover = i == 0
    if hover:
        d.rectangle([px + 268, y - 4, px + pw - 8, y + 30], fill=ORANGE)
    elif i % 2:
        d.rectangle([px + 268, y - 4, px + pw - 8, y + 30], fill=(238, 238, 238))
    ink = (255, 255, 255) if hover else GREY
    d.text((px + 276, y), g, font=Fs, fill=ink)
    d.text((px + 340, y), name, font=Fs, fill=ink)
    for k in range(5):
        cx = px + 428 + k * 14
        d.ellipse([cx - 5, y + 6, cx + 5, y + 16],
                  fill=(255, 255, 255) if (hover and k < rank) else
                       ORANGE if k < rank else (204, 204, 204))
    d.ellipse([px + pw - 42, y - 2, px + pw - 12, y + 28], fill=ORANGE, outline=(255,255,255), width=2)
    d.text((px + pw - 34, y - 4), "+", font=Ft, fill=(255, 255, 255))
d.text((px + 16, py + ph - 30), "《武器防御》 受けるダメージ -2%/ランク", font=Fs, fill=GREY)
d.text((24, H - 38), "fix205: 熟練度UIはSAOメニューへ（ステイシアの窓からは削除）",
       font=F, fill=(255, 255, 255))
out = root / "preview_fix205_proficiency_menu.png"
img.save(out)
print(out)
