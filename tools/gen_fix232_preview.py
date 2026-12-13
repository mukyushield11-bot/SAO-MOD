#!/usr/bin/env python3
"""fix232 preview: スキルツリー全カテゴリ縦1列統一。
SkillTree.java / SaoMenuScreen.java から読み取り、行数を assert する。
初期状態（何も取っていない）で各カテゴリの縦1列を表示する。"""
from PIL import Image, ImageDraw, ImageFont
import pathlib, re

root = pathlib.Path(__file__).resolve().parent.parent
src = (root / "src/main/java/com/example/saomod/ability/SkillTree.java").read_text()
menu = (root / "src/main/java/com/example/saomod/client/SaoMenuScreen.java").read_text()

assert "normalSkillRows" in menu and "normalRowLabel" in menu
assert "combatStageRows" not in menu and "normalStageAt" not in menu

enum = src.split("public enum NormalSkill {", 1)[1].split(
    "public final String id;", 1)[0]
flat = re.sub(r'"\s*\+\s*"', "", enum)
entries = re.findall(
    r'\("([a-z_]+)", "([^"]+)", "(戦闘|料理|採取|制作)",\s*"([^"]+)",\s*"([^"]+)"\)',
    flat)
by_id = {e[0]: e for e in entries}
hidden = {"mining", "lumber", "fishing"}  # fix229 移行済み

# 連鎖（1行にまとまる段階）
chains = {
    "craft_novice": ["craft_novice", "craft_journeyman", "craft_skilled",
                     "craft_master", "master_smith"],
    "mining_kakedashi": [f"mining_{s}" for s in
                         ("kakedashi", "ippashi", "udekiki", "tatsujin", "master")],
    "lumber_kakedashi": [f"lumber_{s}" for s in
                         ("kakedashi", "ippashi", "udekiki", "tatsujin", "master")],
    "fishing_kakedashi": [f"fishing_{s}" for s in
                          ("kakedashi", "ippashi", "udekiki", "tatsujin", "master")],
}
chain_members = {m for c in chains.values() for m in c}

# 表示順（normalSkillOrder の要点を再現）
order = {}
for i, sid in enumerate(["craft_novice", "smelting", "enchanting", "smithing",
                         "enhance", "carpentry", "sewing", "jewelry",
                         "alchemy", "armor_maintenance"]):
    order[sid] = i
for i, sid in enumerate(["mining_kakedashi", "lumber_kakedashi",
                         "fishing_kakedashi", "gathering", "hunting",
                         "quarrying", "gem_mining", "farming", "herbalism",
                         "cave_exploration", "gathering_master"]):
    order[sid] = i

# 初期状態で前提未達（灰色）の行
locked_initial = {"smelting", "enchanting", "smithing", "enhance",
                  "carpentry", "sewing", "jewelry", "alchemy",
                  "armor_maintenance", "gathering_master"}


def rows_for(group):
    rows = []
    visible = [e for e in entries if e[2] == group and e[0] not in hidden]
    visible.sort(key=lambda e: order.get(e[0], 100 + entries.index(e)))
    for e in visible:
        if e[0] in chains:
            rows.append(chains[e[0]])
        elif e[0] in chain_members:
            continue
        else:
            rows.append([e[0]])
    return rows


groups = ["戦闘", "料理", "採取", "制作"]
all_rows = {g: rows_for(g) for g in groups}
assert [len(all_rows[g]) for g in groups] == [10, 10, 11, 10], \
    {g: len(all_rows[g]) for g in groups}
# 最初は駆け出し（かけだし／1）だけが各連鎖で選択できる
assert by_id[all_rows["制作"][0][0]][1] == "制作かけだし"
assert by_id[all_rows["採取"][0][0]][1] == "採掘かけだし"


def label(chain):
    e = by_id[chain[0]]
    return e[1] if len(chain) > 1 or e[0] == "gathering_master" \
        else e[1] + "1"


def next_label(chain):
    if len(chain) > 1:
        return by_id[chain[1]][1]
    e = by_id[chain[0]]
    return e[1] if e[0] == "gathering_master" else e[1] + "2"


W, H = 1680, 1040
img = Image.new("RGB", (W, H), (135, 185, 225))
d = ImageDraw.Draw(img)


def jf(s, bold=False):
    name = "NotoSansCJK-Bold.ttc" if bold else "NotoSansCJK-Regular.ttc"
    try:
        return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{name}", s)
    except Exception:
        return ImageFont.load_default()


d.rectangle([0, 0, W, 84], fill=(40, 40, 40))
d.text((36, 20), "スキルツリーは全カテゴリ縦1列（fix232）",
       font=jf(34, True), fill=(255, 255, 255))
d.text((W - 620, 30), "最初は駆け出しだけ選択可 → 取ると同じ行に次が開く",
       font=jf(21), fill=(255, 255, 255))

col_w = 396
for ci, g in enumerate(groups):
    x = 28 + ci * (col_w + 16)
    d.rectangle([x, 108, x + col_w, 152], fill=(232, 163, 61))
    d.ellipse([x + 12, 116, x + 40, 144], fill=(60, 60, 60))
    d.text((x + 52, 116), g, font=jf(24, True), fill=(255, 255, 255))
    total = {"戦闘": "0/50", "料理": "0/10", "採取": "0/23", "制作": "0/14"}[g]
    d.text((x + col_w - 70, 118), total, font=jf(20), fill=(255, 255, 255))
    for ri, chain in enumerate(all_rows[g]):
        y = 160 + ri * 72
        locked = chain[0] in locked_initial
        fill = (217, 217, 217) if locked else (255, 255, 255)
        ink = (119, 119, 119) if locked else (40, 45, 55)
        d.rectangle([x, y, x + col_w, y + 64], fill=fill)
        d.ellipse([x + 12, y + 16, x + 44, y + 48],
                  fill=(154, 154, 154) if locked else (60, 60, 60))
        name = label(chain)
        d.text((x + 56, y + 8), name,
               font=jf(21 if len(name) <= 9 else 17, True), fill=ink)
        desc = by_id[chain[0]][3].split("／")[0]
        d.text((x + 56, y + 38), desc[:13], font=jf(14),
               fill=(140, 140, 140) if locked else (110, 118, 130))
        right = "前提" if locked else "1 SP"
        d.text((x + col_w - 62, y + 10), right, font=jf(18), fill=ink)
        if not locked and chain[0] != "gathering_master":
            nl = "→ " + next_label(chain)
            d.text((x + col_w - 12 - d.textlength(nl, font=jf(14)),
                    y + 38), nl, font=jf(14), fill=(200, 130, 40))

d.text((36, H - 44),
       "戦闘10行（50枠）／料理10行／採取11行（23枠）／制作10行（14枠）。"
       "灰色＝前提未達。クリックで1SP解放すると同じ行が次の段階に変わる。",
       font=jf(20), fill=(255, 255, 255))
out = root / "preview_fix232_skill_tree_column.png"
img.save(out)
print(out)
