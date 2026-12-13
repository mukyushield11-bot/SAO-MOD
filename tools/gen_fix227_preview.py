#!/usr/bin/env python3
"""fix227 preview: 制作ツリー図 + エンチャント制限。
SkillTree.java から名前・説明を読み取り、ずれを assert する。"""
from PIL import Image, ImageDraw, ImageFont
import pathlib, re

root = pathlib.Path(__file__).resolve().parent.parent
src = (root / "src/main/java/com/example/saomod/ability/SkillTree.java").read_text()
enum = src.split("public enum NormalSkill {", 1)[1].split(
    "public final String id;", 1)[0]
flat = re.sub(r'"\s*\+\s*"', "", enum)
entries = re.findall(
    r'\("([a-z_]+)", "([^"]+)", "(戦闘|料理|採取|制作)",\s*"([^"]+)",\s*"([^"]+)"\)',
    flat)
by_id = {e[0]: e for e in entries}
craft = [e for e in entries if e[2] == "制作"]
assert len(craft) == 14, [e[1] for e in craft]
assert "repair" not in by_id
assert by_id["enchanting"][1] == "付与"
for sid, name in [("craft_novice", "制作かけだし"),
                  ("craft_journeyman", "制作いっぱし"),
                  ("craft_skilled", "制作うできき"),
                  ("craft_master", "制作たつじん"),
                  ("master_smith", "マスタースミス")]:
    assert by_id[sid][1] == name, by_id[sid]
for pct in ["10%", "15%", "20%", "25%", "40%"]:
    assert pct in src
assert "26-crafttree1" in (
    root / "src/main/java/com/example/saomod/network/ModNetwork.java"
).read_text()

W, H = 1600, 1000
img = Image.new("RGB", (W, H), (240, 244, 248))
d = ImageDraw.Draw(img)


def jf(s, bold=False):
    names = ["NotoSansCJK-Bold.ttc"] if bold else ["NotoSansCJK-Regular.ttc"]
    for n in names:
        try:
            return ImageFont.truetype(
                f"/usr/share/fonts/opentype/noto/{n}", s)
        except Exception:
            pass
    return ImageFont.load_default()


d.rectangle([0, 0, W, 84], fill=(232, 163, 61))
d.text((36, 22), "制作スキルツリー（14枠・10枠超え）＋エンチャント制限",
       font=jf(34, True), fill=(255, 255, 255))
d.text((36, 96), "主連鎖: 前提を満たしてから1SPで開放／ランクアップ。修理は削除（SP返却）",
       font=jf(22), fill=(90, 90, 90))

# 主連鎖を2段の蛇行で描く
chain = [
    ("制作かけだし", "素材残り10%"),
    ("精錬1", "経験値2倍 50%"),
    ("付与1", "弱い付与"),
    ("鍛冶1", "金床ハンマー"),
    ("制作いっぱし", "素材残り15%"),
    ("精錬2", "経験値2倍 65%"),
    ("付与2", ""),
    ("制作うできき", "素材残り20%"),
    ("精錬3", "経験値2倍 80%"),
    ("付与3", ""),
    ("制作たつじん", "素材残り25%"),
    ("精錬4", "経験値2倍 90%"),
    ("付与4", "宝物級も"),
    ("マスタースミス", "素材残り40%"),
    ("精錬5", "経験値2倍 100%"),
    ("付与5", "最大レベルまで"),
]
BW, BH, GX, GY = 168, 76, 26, 54
per_row = 8
for i, (name, sub) in enumerate(chain):
    row, col = divmod(i, per_row)
    if row % 2 == 1:
        col = per_row - 1 - col
    x = 36 + col * (BW + GX)
    y = 150 + row * (BH + GY)
    stage = "制作" in name or "マスター" in name
    fill = (255, 236, 200) if stage else (255, 255, 255)
    edge = (232, 163, 61) if stage else (120, 140, 160)
    d.rounded_rectangle([x, y, x + BW, y + BH], 10, fill=fill,
                        outline=edge, width=3)
    tw = d.textlength(name, font=jf(24, True))
    d.text((x + (BW - tw) / 2, y + 10), name, font=jf(24, True),
           fill=(60, 60, 60))
    if sub:
        tw = d.textlength(sub, font=jf(19))
        d.text((x + (BW - tw) / 2, y + 44), sub, font=jf(19),
               fill=(110, 110, 110))
    if i + 1 < len(chain):
        nrow, ncol = divmod(i + 1, per_row)
        if nrow % 2 == 1:
            ncol = per_row - 1 - ncol
        nx = 36 + ncol * (BW + GX)
        ny = 150 + nrow * (BH + GY)
        if nrow == row:
            x1 = x + BW if nx > x else x
            x2 = nx if nx > x else nx + BW
            d.line([x1, y + BH / 2, x2, y + BH / 2],
                   fill=(232, 163, 61), width=4)
            d.polygon([(x2, y + BH / 2),
                       (x2 - 10 if nx > x else x2 + 10, y + BH / 2 - 6),
                       (x2 - 10 if nx > x else x2 + 10, y + BH / 2 + 6)],
                      fill=(232, 163, 61))
        else:
            cx = x + BW / 2
            d.line([cx, y + BH, cx, ny], fill=(232, 163, 61), width=4)
            d.polygon([(cx, ny), (cx - 6, ny - 10), (cx + 6, ny - 10)],
                      fill=(232, 163, 61))

y = 150 + 2 * (BH + GY) + 26
d.text((36, y), "枝スキル（ランク1の前提）", font=jf(26, True),
       fill=(60, 60, 60))
branches = [
    "木工・裁縫 ← 制作かけだし",
    "強化・防具 ← 鍛冶1",
    "細工 ← 制作いっぱし",
    "錬金 ← 付与1",
]
for i, text in enumerate(branches):
    x = 36 + i * 388
    d.rounded_rectangle([x, y + 44, x + 364, y + 104], 10,
                        fill=(255, 255, 255), outline=(120, 140, 160),
                        width=2)
    d.text((x + 18, y + 60), text, font=jf(23), fill=(70, 70, 70))

y += 140
d.rounded_rectangle([36, y, W - 36, y + 196], 12, fill=(52, 58, 72))
d.text((60, y + 18), "エンチャント制限（付与スキルだけが入手経路）",
       font=jf(28, True), fill=(255, 255, 255))
lines = [
    "・エンチャントテーブル: クラフト不可＋設置済み（村など）も開けない",
    "・エンチャント本: レアチェスト・釣り等の全ルートから出ない／司書の取引からも削除",
    "・金床: エンチャント本の合成・エンチャント済み同士の合成は不可（素材修理・改名は可）",
    "・付与: Bキーで手持ちにランダム付与。ランクが上がるほどレア・高レベルが付きやすい（呪いなし、再使用120秒）",
]
for i, text in enumerate(lines):
    d.text((60, y + 62 + i * 34), text, font=jf(23),
           fill=(225, 232, 240))

out = root / "preview_fix227_craft_tree.png"
img.save(out)
print(out)
