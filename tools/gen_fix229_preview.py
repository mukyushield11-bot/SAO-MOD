#!/usr/bin/env python3
"""fix229 preview: gathering skill tree (23 slots).
Names parsed from SkillTree.java so it cannot drift."""
from PIL import Image, ImageDraw, ImageFont
import pathlib, re

root = pathlib.Path(__file__).resolve().parent.parent
src = (root / "src/main/java/com/example/saomod/ability/SkillTree.java").read_text()
enum = src.split("public enum NormalSkill {", 1)[1].split("public final String id;", 1)[0]
flat = re.sub(r'"\s*\+\s*"', "", enum)
entries = re.findall(
    r'\("([a-z_]+)", "([^"]+)", "(戦闘|料理|採取|制作)",\s*"([^"]+)",\s*"([^"]+)"\)',
    flat)
gathering = [e for e in entries if e[2] == "採取"]
hidden = {"mining", "lumber", "fishing"}
visible = [e for e in gathering if e[0] not in hidden]
assert len(visible) == 23, [e[0] for e in visible]
by_id = {e[0]: e for e in entries}
for prefix, jp in [("mining", "採掘"), ("lumber", "伐採"), ("fishing", "釣り")]:
    names = [by_id[f"{prefix}_{s}"][1] for s in
             ["kakedashi", "ippashi", "udekiki", "tatsujin", "master"]]
    assert names == [jp + s for s in
                     ["かけだし", "いっぱし", "うできき", "たつじん", "マスター"]], names
assert by_id["gathering_master"][1] == "採取マスター"

W, H = 1600, 900
img = Image.new("RGB", (W, H), (126, 178, 222))
d = ImageDraw.Draw(img)
for i in range(0, W, 64):
    d.rectangle([i, H - 56, i + 63, H],
                fill=(82, 116, 66) if (i // 64) % 2 else (98, 136, 78))

def jf(s):
    for p in ["/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",
              "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"]:
        try:
            return ImageFont.truetype(p, s)
        except Exception:
            pass
    return ImageFont.load_default()

Ft, F, Fs = jf(30), jf(20), jf(15)
ORANGE, PAPER, DISC, INK = (232, 163, 61), (255, 255, 255), (74, 74, 74), (60, 60, 60)
d.rectangle([24, 18, 820, 66], fill=(40, 40, 40))
d.text((40, 26), "採取スキルツリー 23枠（fix229）", font=Ft, fill=(255, 255, 255))
d.text((850, 32), "各段階1SP・前提順／エンチャントとは大きい方だけ",
       font=Fs, fill=(255, 255, 255))

rows = [
    ("採掘", ["mining_kakedashi", "mining_ippashi", "mining_udekiki",
              "mining_tatsujin", "mining_master"],
     "石・鉱石に 効率強化＋幸運（段階＝レベル、常時）"),
    ("伐採", ["lumber_kakedashi", "lumber_ippashi", "lumber_udekiki",
              "lumber_tatsujin", "lumber_master"],
     "木材に 効率強化（段階＝レベル、常時）"),
    ("釣り", ["fishing_kakedashi", "fishing_ippashi", "fishing_udekiki",
              "fishing_tatsujin", "fishing_master"],
     "Bキーで 入れ食い（段階＝レベル、ここだけ効果1分）"),
]
y = 96
for label, ids, note in rows:
    d.rectangle([24, y, 150, y + 120], fill=PAPER)
    d.ellipse([44, y + 36, 92, y + 84], fill=DISC)
    d.text((100, y + 48), label, font=F, fill=INK)
    x = 166
    for i, sid in enumerate(ids):
        name = by_id[sid][1]
        d.rectangle([x, y, x + 262, y + 120], fill=PAPER)
        d.rectangle([x, y, x + 262, y + 34], fill=ORANGE)
        d.text((x + 12, y + 5), f"{i + 1}", font=F, fill=(255, 255, 255))
        d.text((x + 44, y + 5), name, font=F, fill=(255, 255, 255))
        d.text((x + 12, y + 48), by_id[sid][4], font=Fs, fill=INK)
        d.text((x + 12, y + 76), "1 SP" + ("" if i == 0 else "／前提: 前の段階"),
               font=Fs, fill=(120, 120, 120))
        if i < 4:
            d.text((x + 262, y + 48), "›", font=Ft, fill=(255, 255, 255))
        x += 278
    d.text((166, y + 126), note, font=Fs, fill=(255, 255, 255))
    y += 168

# remaining gathering skills + master
d.rectangle([24, y, 150, y + 92], fill=PAPER)
d.ellipse([44, y + 22, 92, y + 70], fill=DISC)
d.text((100, y + 34), "他", font=F, fill=INK)
rest = ["gathering", "hunting", "quarrying", "gem_mining",
        "farming", "herbalism", "cave_exploration"]
x = 166
for sid in rest:
    d.rectangle([x, y, x + 180, y + 92], fill=PAPER)
    d.text((x + 12, y + 12), by_id[sid][1] + "1〜5", font=F, fill=INK)
    d.text((x + 12, y + 48), by_id[sid][4], font=Fs, fill=(120, 120, 120))
    x += 196
y += 116
d.rectangle([24, y, W - 24, y + 104], fill=(40, 40, 40))
d.rectangle([24, y, W - 24, y + 38], fill=ORANGE)
d.text((40, y + 6), "採取マスター（採掘・伐採・釣りマスター全部が前提、1SP）",
       font=F, fill=(255, 255, 255))
d.text((40, y + 52),
       "常時、効率強化5＋幸運5＋入れ食い5＋宝釣り5が自分に付く（大きい方だけ）",
       font=F, fill=(255, 255, 255))
d.text((40, y + 78),
       "旧《採掘》《伐採》《釣り》のランクは同数の段階へ移行（SP返却ではなく引き継ぎ）",
       font=Fs, fill=(220, 220, 220))

out = root / "preview_fix229_gathering_tree.png"
img.save(out)
print(out, len(visible))
