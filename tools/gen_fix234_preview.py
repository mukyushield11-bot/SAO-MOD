#!/usr/bin/env python3
"""fix234 preview: 採取の採集〜洞窟削除、制作の強化〜防具削除。
SkillTree.java から読み取り、残る枠を assert する。"""
from PIL import Image, ImageDraw, ImageFont
import pathlib, re

root = pathlib.Path(__file__).resolve().parent.parent
src = (root / "src/main/java/com/example/saomod/ability/SkillTree.java").read_text()
menu = (root / "src/main/java/com/example/saomod/client/SaoMenuScreen.java").read_text()
net = (root / "src/main/java/com/example/saomod/network/ModNetwork.java").read_text()

enum = src.split("public enum NormalSkill {", 1)[1].split(
    "public final String id;", 1)[0]
flat = re.sub(r'"\s*\+\s*"', "", enum)
entries = re.findall(
    r'\("([a-z_]+)", "([^"]+)", "(戦闘|料理|採取|制作)",\s*"([^"]+)",\s*"([^"]+)"\)',
    flat)
by_id = {e[0]: e for e in entries}
hidden = {"mining", "lumber", "fishing"}  # fix229 移行済み
deleted = ["gathering", "hunting", "quarrying", "gem_mining", "farming",
           "herbalism", "cave_exploration", "enhance", "carpentry",
           "sewing", "jewelry", "alchemy", "armor_maintenance"]
for sid in deleted:
    assert sid not in by_id, sid
    assert f'"{sid}"' in src  # SP返却の移行リストに残る
    assert f'case "{sid}"' not in menu
assert "fix234_skill_trim" in src and "29-skilltrim1" in net

gather = [e for e in entries if e[2] == "採取" and e[0] not in hidden]
craft = [e for e in entries if e[2] == "制作"]
assert len(gather) == 16, gather
assert len(craft) == 8, craft

rows_gather = [
    ("採掘かけだし", "採掘いっぱし→うできき→たつじん→採掘マスター"
     "／石・鉱石に効率強化＋幸運（段階＝レベル、常時）"),
    ("伐採かけだし", "伐採いっぱし→うできき→たつじん→伐採マスター"
     "／木材に効率強化（段階＝レベル、常時）"),
    ("釣りかけだし", "釣りいっぱし→うできき→たつじん→釣りマスター"
     "／Bキーで入れ食い（段階＝レベル、効果1分）"),
    ("採取マスター", "前提: 採掘・伐採・釣りマスター全部"
     "／常時 効率強化5＋幸運5＋入れ食い5＋宝釣り5"),
]
rows_craft = [
    ("制作かけだし", "制作いっぱし→うできき→たつじん→マスタースミス"
     "／クラフト素材が残る確率 10%→15%→20%→25%→40%"),
    ("精錬1", "精錬2→3→4→5／かまど・リズベットの炉の経験値が"
     "確率で2倍（50%→100%）"),
    ("付与1", "付与2→3→4→5／Bキーで手持ちにランダム付与"
     "（ランクで良い物が付きやすい）"),
    ("鍛冶1", "鍛冶2→3→4→5／リズベットの金床でハンマーが"
     "減らないことがある"),
]
for name, _ in rows_gather + rows_craft:
    assert name in src, name

W, H = 1280, 760
img = Image.new("RGB", (W, H), (0x7F, 0xB3, 0xD9))
d = ImageDraw.Draw(img)
font_path = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
title_f = ImageFont.truetype(font_path, 34)
head_f = ImageFont.truetype(font_path, 26)
name_f = ImageFont.truetype(font_path, 25)
desc_f = ImageFont.truetype(font_path, 19)
small_f = ImageFont.truetype(font_path, 20)

d.rectangle([24, 24, 900, 84], fill=(0x22, 0x22, 0x22))
d.text((44, 36), "採取・制作スキルを削る（fix234）", font=title_f,
       fill=(255, 255, 255))
d.text((920, 42), "SPは返却", font=head_f, fill=(255, 255, 255))

def column(x, title, total, rows, deleted_text):
    d.rectangle([x, 110, x + 596, 162], fill=(0xF5, 0x9E, 0x2E))
    d.text((x + 20, 122), title, font=head_f, fill=(255, 255, 255))
    tw = d.textlength(total, font=head_f)
    d.text((x + 596 - 20 - tw, 122), total, font=head_f,
           fill=(255, 255, 255))
    y = 176
    for name, desc in rows:
        d.rectangle([x, y, x + 596, y + 92], fill=(255, 255, 255))
        d.ellipse([x + 18, y + 26, x + 58, y + 66], fill=(0x44, 0x44, 0x44))
        d.text((x + 74, y + 10), name, font=name_f, fill=(0x33, 0x33, 0x33))
        # 説明は2行に折る
        line, lines = "", []
        for ch in desc:
            if d.textlength(line + ch, font=desc_f) > 500:
                lines.append(line)
                line = ch
            else:
                line += ch
        lines.append(line)
        for i, ln in enumerate(lines[:2]):
            d.text((x + 74, y + 46 + i * 24), ln, font=desc_f,
                   fill=(0x66, 0x66, 0x66))
        y += 104
    d.rectangle([x, y + 4, x + 596, y + 76], fill=(0xD9, 0xD9, 0xD9))
    d.text((x + 20, y + 14), "削除: " + deleted_text, font=small_f,
           fill=(0x77, 0x77, 0x77))
    # 取り消し線
    d.line([x + 16, y + 40, x + 580, y + 40], fill=(0xC0, 0x39, 0x2B),
           width=3)

column(24, "採取", "0/16 ›", rows_gather,
       "採集・狩猟・採石・宝石・農業・薬草・洞窟")
column(660, "制作", "0/8 ›", rows_craft,
       "強化・木工・裁縫・細工・錬金・防具")

d.rectangle([0, H - 44, W, H], fill=(0x4E, 0x7A, 0x3A))
out = root / "preview_fix234_skill_trim.png"
img.save(out)
print(out)
