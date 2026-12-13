#!/usr/bin/env python3
"""fix182 preview: ステイシアの窓 SKILL page mock + acquisition logs."""
from PIL import Image, ImageDraw, ImageFont

S = 2
W, H = 380 * S, (276 + 46) * S
img = Image.new("RGB", (W, H), (18, 8, 34))
d = ImageDraw.Draw(img, "RGBA")
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
def f(size): return ImageFont.truetype(FONT, size * S)
def rect(x, y, w, h, fill, outline=None):
    d.rectangle([x*S, y*S, (x+w)*S-1, (y+h)*S-1], fill=fill, outline=outline, width=S)
def text(x, y, s, color=(246, 233, 255), size=9, anchor="la"):
    d.text((x*S, y*S), s, font=f(size), fill=color, anchor=anchor)

# background gradient + frame
for i in range(276):
    t = i / 275
    d.line([(0, i*S), (380*S, i*S)], fill=(int(42-22*t), int(17-9*t), int(69-31*t)))
rect(0, 0, 380, 276, None, (142, 47, 168))
rect(4, 4, 372, 268, None, (225, 79, 216))
# back button + header
rect(14, 8, 34, 22, (110, 92, 126), (225, 79, 216))
text(31, 13, "ITEM", size=9, anchor="ma")
rect(52, 8, 216, 26, (74, 22, 104), (225, 79, 216))
text(62, 10, "SKILL TREE", size=10)
text(62, 21, "動作にソードスキルをセット（右長押しで発動）", (201, 166, 232), 8)

def panel(x, y, w, h):
    rect(x, y, w, h, (46, 13, 71), (225, 79, 216))
    rect(x, y, 14, 3, (225, 79, 216))

# motion slots
panel(14, 38, 150, 112)
text(22, 41, "MOTION SET", size=9)
slots = [("通常", "《バーチカル・アーク》", True), ("走り", "《レイジスパイク》", False),
         ("ジャンプ・空中", "《シャープネイル》", False), ("スニーク", "（武器割当）", False),
         ("落下中", "（武器割当）", False)]
for i, (label, set_name, sel) in enumerate(slots):
    ry = 54 + i * 16
    rect(18, ry, 142, 15, (59, 46, 143) if sel else (74, 22, 104, 110),
         (53, 214, 242) if sel else None)
    text(22, ry + 3, label, size=8)
    text(156, ry + 3, set_name, (255, 215, 94) if "武器" not in set_name else (201, 166, 232), 8, "ra")
rect(24, 136, 130, 12, (110, 92, 126), (142, 47, 168))
text(89, 137, "[ セット解除 ]", size=8, anchor="ma")

# unique skills
panel(14, 156, 150, 108)
text(22, 159, "UNIQUE SKILL", size=9)
rainbow = [(255,85,85),(255,170,0),(255,255,85),(85,255,85),(85,255,255),(85,85,255),(255,85,255)]
uniques = [("《二刀流》", "解放済", True), ("《神聖剣》", "23 / 50", False),
           ("《暗黒剣》", "0 / 1", False), ("《手裏剣術》", "41 / 100", False),
           ("《抜刀術》", "12 / 100", False), ("《無限槍》", "3 / 100", False)]
for i, (name, prog, unlocked) in enumerate(uniques):
    ry = 172 + i * 14
    if unlocked:
        cx = 22
        for j, ch in enumerate(name):
            text(cx, ry, ch, rainbow[j % len(rainbow)], 9)
            cx += d.textlength(ch, font=f(9)) / S
    else:
        text(22, ry, name, (201, 166, 232), 9)
    text(156, ry, prog, (85, 255, 85) if unlocked else (246, 233, 255), 9, "ra")

# category tabs
cats = ["片手剣","細剣","両手剣","短剣","曲刀","カタナ","体術","二刀流","OSS","その他"]
for i, cat in enumerate(cats):
    tx, ty = 172 + (i % 5) * 39, 38 + (i // 5) * 16
    sel = i == 0
    rect(tx, ty, 38, 14, (59, 46, 143) if sel else (74, 22, 104, 110),
         (53, 214, 242) if sel else (142, 47, 168))
    text(tx + 19, ty + 2, cat, (246,233,255) if sel else (201,166,232), 8, "ma")

# skill list
panel(172, 72, 194, 164)
skills = [("1. スラント", "習得済", (85,255,85)), ("2. ホリゾンタル", "習得済", (85,255,85)),
          ("3. ホリゾンタル・アーク 2連撃", "習得済", (85,255,85)),
          ("4. ホリゾンタル・スクエア 4連撃", "習得済", (85,255,85)),
          ("5. バーチカル", "習得済", (85,255,85)),
          ("6. バーチカル・アーク 2連撃", "セット中", (53,214,242)),
          ("7. バーチカル・スクエア 4連撃", "習得済", (85,255,85)),
          ("8. レイジスパイク", "習得済", (85,255,85)),
          ("9. ソニックリープ", "熟練 145/160", (201,166,232)),
          ("10. ヴォーパル・ストライク", "熟練 145/190", (201,166,232))]
for i, (label, status, color) in enumerate(skills):
    ry = 76 + i * 15
    if status == "セット中":
        rect(176, ry, 186, 14, (53, 214, 242, 70))
    learned = status in ("習得済", "セット中")
    text(180, ry + 2, label, (246,233,255) if learned else (138,115,158), 8)
    text(358, ry + 2, status, color, 8, "ra")
text(358, 224, "▼ ホイール 1/2", (201,166,232), 8, "ra")
text(174, 239, "片手剣 熟練度: 145（敵撃破で上昇）", size=8)
text(174, 251, "左の動作を選んで、習得済みの技をクリックでセット", (201,166,232), 8)

# acquisition log strip
rect(0, 276, 380, 46, (10, 10, 16))
text(8, 282, "[SYSTEM] ", (85,255,255), 9)
x = 8 + d.textlength("[SYSTEM] ", font=f(9)) / S
text(x, 282, "Hashimoto がソードスキル《シャープネイル》を習得しました", (220,220,220), 9)
text(8, 298, "[SYSTEM] ", (85,255,255), 9)
x = 8 + d.textlength("[SYSTEM] ", font=f(9)) / S
text(x, 298, "Hashimoto がユニークスキル ", (220,220,220), 9)
x += d.textlength("Hashimoto がユニークスキル ", font=f(9)) / S
for j, ch in enumerate("《二刀流》"):
    text(x, 298, ch, rainbow[j % len(rainbow)], 9)
    x += d.textlength(ch, font=f(9)) / S
text(x, 298, " を習得しました！", (220,220,220), 9)

img.save("preview_fix182_skill_tree.png")
print("saved preview_fix182_skill_tree.png", img.size)
