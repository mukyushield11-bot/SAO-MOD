#!/usr/bin/env python3
"""fix337 preview: two achievements (THE END / check six)."""
import hashlib, os
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
skill = open(os.path.join(ROOT, "src/main/java/com/example/saomod/ability/SkillTree.java"), encoding="utf-8").read()
gun = open(os.path.join(ROOT, "src/main/java/com/example/saomod/item/GunItem.java"), encoding="utf-8").read()
assert 'THE_END("the_end", "THE END"' in skill
assert 'CHECK_SIX("check_six", "どんな時もチェックシックスよ"' in skill
assert "onGunKillEnderDragon" in skill and "SkillTree.onGunKillEnderDragon(player)" in gun
assert "dragon.getHealth() <= 0.0F" in gun
assert "turned >= 150.0F" in skill and "now + 40" in skill
assert "behind >= 120.0F" in skill and "checkCheckSix(killer, victim)" in skill
assert "trackCheckSixTurn(player, now)" in skill

W, H = 960, 540
img = Image.new("RGB", (W, H), (24, 28, 36))
d = ImageDraw.Draw(img)
fp = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
if not os.path.exists(fp):
    fp = "/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc"
title = ImageFont.truetype(fp, 38); body = ImageFont.truetype(fp, 25); small = ImageFont.truetype(fp, 20)
d.rectangle([0, 0, W, 92], fill=(232, 163, 61))
d.text((36, 24), "fix337 実績2種追加", font=title, fill=(30, 24, 12))
lines = [
    ("《THE END》", (150, 255, 170), body),
    ("　エンダードラゴンを銃で倒す（銃のとどめで解除）", (235,235,235), body),
    ("　二丁拳銃・グレネード・ヘカートⅡも可／光剣・弓は不可", (190,200,215), small),
    ("", None, body),
    ("《どんな時もチェックシックスよ》", (150, 255, 170), body),
    ("　180度振り向いて後ろの敵を倒す", (235,235,235), body),
    ("　0.5秒で150度以上フリック→2秒以内に後ろの敵を撃破", (190,200,215), small),
    ("", None, body),
    ("虹色[SYSTEM]ログ＋音＋粒子、死亡保持、本人だけ解除", (235,235,235), small),
]
y = 122
for text, color, font in lines:
    if text: d.text((48, y), text, font=font, fill=color)
    y += 42
out = os.path.join(ROOT, "preview_fix337_achievements.png")
img.save(out)
print(out, hashlib.md5(open(out, "rb").read()).hexdigest())
