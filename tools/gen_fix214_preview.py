#!/usr/bin/env python3
"""fix214 preview: normal skill names in 木材伐採強化Ⅰ style
(target + 強化/軽減 + rank roman numeral). Names parsed from
SkillTree.java so the preview cannot drift."""
from PIL import Image, ImageDraw, ImageFont
import pathlib, re

root = pathlib.Path(__file__).resolve().parent.parent
src = (root / "src/main/java/com/example/saomod/ability/SkillTree.java").read_text()
enum = src.split("public enum NormalSkill {", 1)[1].split("public final String id;", 1)[0]
skills = re.findall(r'\("([a-z_]+)", "([^"]+)", "(戦闘|料理|採取|制作)"', enum)
groups = ["戦闘", "料理", "採取", "制作"]
by_group = {g: [name for _id, name, grp in skills if grp == g] for g in groups}
assert len(skills) == 40, len(skills)
assert all(len(v) == 10 for v in by_group.values())
assert all(name.endswith(("強化", "軽減")) for _i, name, _g in skills)
assert "木材伐採強化" in by_group["採取"]
ROMAN = ["Ⅰ", "Ⅱ", "Ⅲ", "Ⅳ", "Ⅴ"]

W, H = 1280, 720
img = Image.new("RGB", (W, H), (126, 178, 222))
d = ImageDraw.Draw(img)
for i in range(0, W, 64):
    d.rectangle([i, 560, i + 63, H], fill=(82, 116, 66) if (i // 64) % 2 else (98, 136, 78))
d.rectangle([0, 500, W, 560], fill=(70, 110, 58))

def jf(s):
    for p in ["/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",
              "/usr/share/fonts/truetype/noto/NotoSansCJK-Bold.ttc"]:
        try:
            return ImageFont.truetype(p, s)
        except Exception:
            pass
    return ImageFont.load_default()

F, Fs, Ft = jf(19), jf(15), jf(25)
ORANGE, PAPER, GREY, DISC, LOCK = (232, 163, 61), (255, 255, 255), (136, 136, 136), (74, 74, 74), (217, 217, 217)

d.rectangle([18, 14, 150, 42], fill=(40, 40, 40))
d.text((28, 18), "Mukyu_K", font=Fs, fill=(255, 255, 255))
d.rectangle([154, 14, 640, 42], fill=(40, 40, 40))
d.rectangle([158, 18, 636, 38], fill=(110, 210, 60))
d.rectangle([390, 46, 640, 74], fill=(60, 60, 60))
d.text((430, 50), "20 / 20   Lv.10", font=Fs, fill=(255, 255, 255))

def row(x, y, label, active=False, w=200, right=None, locked=False, h=34):
    d.rectangle([x + 3, y + 3, x + w + 3, y + h + 3], fill=(0, 0, 0))
    d.rectangle([x, y, x + w, y + h], fill=LOCK if locked else ORANGE if active else PAPER)
    d.ellipse([x + 6, y + 5, x + 30, y + h - 5], fill=(154, 154, 154) if locked else DISC)
    ink = (119, 119, 119) if locked else (255, 255, 255) if active else GREY
    d.text((x + 38, y + 6), label, font=F, fill=ink)
    if right:
        d.text((x + w - 8 - d.textlength(right, font=Fs), y + 8), right, font=Fs, fill=ink)

for i in range(5):
    cx, cy = 56, 190 + i * 56
    act = i == 0
    d.ellipse([cx - 23, cy - 23, cx + 23, cy + 23], fill=ORANGE if act else PAPER,
              outline=(255, 255, 255), width=3)
    d.ellipse([cx - 7, cy - 12, cx + 7, cy], fill=(255, 255, 255) if act else DISC)
    d.pieslice([cx - 13, cy, cx + 13, cy + 19], 180, 360, fill=(255, 255, 255) if act else DISC)
row(100, 130, "Equipment", w=180)
row(100, 168, "Items", w=180)
row(100, 206, "Skills", True, w=180)
row(296, 206, "ソードスキル", w=205, right="熟練度")
row(296, 244, "通常スキル", True, w=205, right="SP 3")
for i, g in enumerate(groups):
    row(296, 296 + i * 38, g, active=(g == "採取"), w=190,
        right=f"{3 if g == '採取' else 0}/10 ›")

# right panel: 採取, name + roman numeral by rank (locked = Ⅰ)
px, py, pw = 520, 92, 720
d.rectangle([px + 3, py + 3, px + pw + 3, py + 45], fill=(0, 0, 0))
d.rectangle([px, py, px + pw, py + 42], fill=ORANGE)
d.ellipse([px + 8, py + 7, px + 36, py + 35], fill=DISC)
d.text((px + 46, py + 8), "採取", font=Ft, fill=(255, 255, 255))
d.text((px + pw - 150, py + 11), "未使用SP: 3", font=Fs, fill=(255, 255, 255))
ranks = [4, 1, 0, 0, 0, 0, 0, 0, 0, 0]  # display order: mining, lumber, gathering...
for i, name in enumerate(by_group["採取"]):
    y = py + 50 + i * 38
    locked = ranks[i] == 0
    label = name + ROMAN[max(1, ranks[i]) - 1]
    row(px, y, label, active=(i == 1), w=pw, locked=locked,
        right="1 SP" if locked else "")
    for p in range(5):
        cx = px + pw - 150 + p * 18
        d.ellipse([cx - 6, y + 11, cx + 6, y + 23],
                  fill=(255, 255, 255) if i == 1 and p < ranks[i]
                  else ORANGE if p < ranks[i] else (187, 187, 187))
    if locked:
        lx, ly = px + pw - 78, y + 17
        d.arc([lx - 6, ly - 12, lx + 6, ly + 2], 180, 360, fill=(120, 120, 120), width=3)
        d.rectangle([lx - 8, ly - 2, lx + 8, ly + 10], fill=(232, 163, 61))
        d.ellipse([lx - 2, ly + 1, lx + 2, ly + 5], fill=(74, 74, 74))

fy = py + 50 + 10 * 38
d.rectangle([px + 3, fy + 3, px + pw + 3, fy + 41], fill=(0, 0, 0))
d.rectangle([px, fy, px + pw, fy + 38], fill=PAPER)
d.text((px + 14, fy + 8), "《木材伐採強化Ⅰ》 斧で原木を切る速度 +15%/ランク／Bキー: 効率強化バフ",
       font=Fs, fill=GREY)

for i, g in enumerate(["戦闘", "料理", "制作"]):
    x = 24 + i * 420
    d.rectangle([x, 560, x + 400, 592], fill=ORANGE)
    d.text((x + 12, 565), f"{g} 10個", font=F, fill=(255, 255, 255))
    d.rectangle([x, 592, x + 400, 690], fill=PAPER)
    names = by_group[g]
    for j in range(5):
        d.text((x + 12, 598 + j * 18),
               "・".join(n + "Ⅰ" for n in names[j * 2:j * 2 + 2]), font=Fs, fill=GREY)

d.text((24, 462), "fix214: スキル名は木材伐採強化Ⅰ形式", font=Ft, fill=(255, 255, 255))
out = root / "preview_fix214_skill_names.png"
img.save(out)
print(out, len(skills))
