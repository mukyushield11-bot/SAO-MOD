#!/usr/bin/env python3
"""fix230 preview: 戦闘10種×5段階=50枠 + バトルヒーリングスキル改名。
SkillTree.java / SaoMenuScreen.java / ModNetwork.java から読み取り、
ずれを assert する。"""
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
combat = [e for e in entries if e[2] == "戦闘"]
assert len(combat) == 10, [e[1] for e in combat]
assert combat[-1][1] == "バトルヒーリングスキル", combat[-1]
assert "COMBAT_SKILL_TOTAL" in src and "targetStage" in src
assert "COMBAT_SKILL_TOTAL" in menu and "normalStageAt" in menu
assert "28-combattree50-1" in net

W, H = 1600, 1080
img = Image.new("RGB", (W, H), (240, 244, 248))
d = ImageDraw.Draw(img)


def jf(s, bold=False):
    name = "NotoSansCJK-Bold.ttc" if bold else "NotoSansCJK-Regular.ttc"
    try:
        return ImageFont.truetype(
            f"/usr/share/fonts/opentype/noto/{name}", s)
    except Exception:
        return ImageFont.load_default()


d.rectangle([0, 0, W, 84], fill=(232, 163, 61))
d.text((36, 22), "戦闘スキル 10種×5段階＝合計50枠（fix230）",
       font=jf(34, True), fill=(255, 255, 255))
d.text((36, 96),
       "各種は段階1→2→3→4→5の連鎖（各1SP・各種最大5）／"
       "治癒→バトルヒーリングスキルに改名",
       font=jf(22), fill=(90, 90, 90))

# 10種を行、5段階を列に描く
x0, y0 = 36, 150
col_w = [300, 240, 240, 240, 240, 240]
headers = ["種類", "段階1", "段階2", "段階3", "段階4", "段階5"]
x = x0
for i, h in enumerate(headers):
    d.rectangle([x, y0, x + col_w[i] - 8, y0 + 44],
                fill=(70, 80, 95))
    d.text((x + 14, y0 + 8), h, font=jf(22, True),
           fill=(255, 255, 255))
    x += col_w[i]

for r, e in enumerate(combat):
    y = y0 + 56 + r * 74
    x = x0
    # 種類と効果
    d.rectangle([x, y, x + col_w[0] - 8, y + 62],
                fill=(255, 255, 255), outline=(200, 208, 218))
    d.text((x + 14, y + 6), e[1], font=jf(23, True),
           fill=(40, 45, 55))
    desc = e[3].split("／")[0]
    d.text((x + 14, y + 36), desc[:20], font=jf(16),
           fill=(110, 118, 130))
    x += col_w[0]
    for stage in range(1, 6):
        d.rectangle([x, y, x + col_w[stage] - 8, y + 62],
                    fill=(255, 248, 235), outline=(232, 190, 130))
        label = f"{e[1]}{stage}"
        d.text((x + 14, y + 8), label,
               font=jf(21 if len(label) <= 6 else 16, True),
               fill=(60, 50, 35))
        d.text((x + 14, y + 38),
               "1 SP" if stage == 1 else f"前提 {e[1]}{stage-1}",
               font=jf(15 if len(e[1]) <= 4 else 12),
               fill=(150, 120, 80))
        if stage < 5:
            d.text((x + col_w[stage] - 22, y + 18), "›",
                   font=jf(28, True), fill=(232, 163, 61))
        x += col_w[stage]

d.text((36, H - 64),
       "既存ランク＝解放済み段階数としてそのまま移行（SP返却なし）／"
       "カテゴリ表示は解放段階数／50",
       font=jf(20), fill=(90, 90, 90))

out = root / "preview_fix230_combat_50.png"
img.save(out)
print(out, len(combat), "types x 5 =", len(combat) * 5)
