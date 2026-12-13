#!/usr/bin/env python3
"""fix222 preview: normal skills back to 10 per category (40 total).
Names/descriptions parsed from SkillTree.java so it cannot drift."""
from PIL import Image, ImageDraw, ImageFont
import pathlib, re

root = pathlib.Path(__file__).resolve().parent.parent
src = (root / "src/main/java/com/example/saomod/ability/SkillTree.java").read_text()
enum = src.split("public enum NormalSkill {", 1)[1].split("public final String id;", 1)[0]
# Join string-concatenated description parts, then parse each entry.
flat = re.sub(r'"\s*\+\s*"', "", enum)
entries = re.findall(
    r'\("([a-z_]+)", "([^"]+)", "(戦闘|料理|採取|制作)",\s*"([^"]+)",\s*"([^"]+)"\)',
    flat)
groups = ["戦闘", "料理", "採取", "制作"]
by_group = {g: [e for e in entries if e[2] == g] for g in groups}
assert len(entries) == 40, len(entries)
assert all(len(v) == 10 for v in by_group.values()), by_group
assert all(len(name) == 2 for _i, name, _g, _d, _b in entries)
assert [e[1] for e in by_group["採取"]] == [
    "採掘", "伐採", "採集", "釣り", "狩猟",
    "採石", "宝石", "農業", "薬草", "洞窟"], by_group["採取"]

W, H = 1600, 980
img = Image.new("RGB", (W, H), (126, 178, 222))
d = ImageDraw.Draw(img)
for i in range(0, W, 64):
    d.rectangle([i, H - 70, i + 63, H],
                fill=(82, 116, 66) if (i // 64) % 2 else (98, 136, 78))


def jf(s):
    for p in ["/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",
              "/usr/share/fonts/truetype/noto/NotoSansCJK-Bold.ttc"]:
        try:
            return ImageFont.truetype(p, s)
        except Exception:
            pass
    return ImageFont.load_default()


F, Fs, Ft = jf(20), jf(15), jf(30)
ORANGE, PAPER, GREY, DISC = (232, 163, 61), (255, 255, 255), (110, 110, 110), (74, 74, 74)

d.rectangle([24, 18, 760, 66], fill=(40, 40, 40))
d.text((40, 26), "通常スキル 全カテゴリ各10個（fix222）", font=Ft, fill=(255, 255, 255))
d.text((790, 32), "名前は 伐採1・採掘1 のようにランク数字付き／Bキーでバフ発動",
       font=Fs, fill=(255, 255, 255))


def wrap(text, font, width):
    lines, cur = [], ""
    for ch in text:
        if d.textlength(cur + ch, font=font) > width and cur:
            lines.append(cur)
            cur = ch
        else:
            cur += ch
    if cur:
        lines.append(cur)
    return lines


for gi, g in enumerate(groups):
    x = 24 + gi * 394
    w = 378
    d.rectangle([x + 3, 93, x + w + 3, 137], fill=(0, 0, 0))
    d.rectangle([x, 90, x + w, 134], fill=ORANGE)
    d.ellipse([x + 10, 98, x + 38, 126], fill=DISC)
    d.text((x + 50, 95), g, font=Ft, fill=(255, 255, 255))
    d.text((x + w - 70, 104), "0/10 ›", font=Fs, fill=(255, 255, 255))
    for i, (_id, name, _g, desc, buff) in enumerate(by_group[g]):
        y = 142 + i * 76
        d.rectangle([x + 3, y + 3, x + w + 3, y + 73], fill=(0, 0, 0))
        d.rectangle([x, y, x + w, y + 70], fill=PAPER)
        d.ellipse([x + 10, y + 10, x + 38, y + 38], fill=DISC)
        d.text((x + 50, y + 8), f"{name}1", font=F, fill=GREY)
        d.text((x + w - 52, y + 12), "1 SP", font=Fs, fill=GREY)
        passive = desc.split("／Bキー")[0]
        lines = wrap(passive, Fs, w - 62)[:2]
        for li, line in enumerate(lines):
            d.text((x + 50, y + 33 + li * 17), line, font=Fs, fill=GREY)
        d.text((x + 118, y + 11), f"B:{buff}1", font=Fs,
               fill=(200, 120, 30))

out = root / "preview_fix222_all_skills_10.png"
img.save(out)
print(out, len(entries),
      {g: [e[1] for e in v] for g, v in by_group.items()})
