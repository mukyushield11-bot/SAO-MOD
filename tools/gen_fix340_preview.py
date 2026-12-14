#!/usr/bin/env python3
"""fix340 preview: THE END gun-kill drops Hecate II."""
import hashlib, os
from PIL import Image, ImageDraw, ImageFont
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
skill = open(os.path.join(ROOT, "src/main/java/com/example/saomod/ability/SkillTree.java"), encoding="utf-8").read()
gun = open(os.path.join(ROOT, "src/main/java/com/example/saomod/item/GunItem.java"), encoding="utf-8").read()
assert "spawnAtLocation(new ItemStack(ModItems.HECATE_II.get()))" in skill
assert "grantAchievement(player, Achievement.THE_END)" in skill
assert "ヘカートⅡドロップ" in skill
assert "boolean wasAlive = dragon.getHealth() > 0.0F" in gun
assert "if (wasAlive && dragon.getHealth() <= 0.0F)" in gun
W, H = 960, 540
img = Image.new("RGB", (W, H), (24, 28, 36)); d = ImageDraw.Draw(img)
fp = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
if not os.path.exists(fp): fp = "/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc"
title = ImageFont.truetype(fp, 38); body = ImageFont.truetype(fp, 25); small = ImageFont.truetype(fp, 20)
d.rectangle([0, 0, W, 92], fill=(232, 163, 61))
d.text((36, 24), "fix340 THE END → ヘカートⅡドロップ", font=title, fill=(30, 24, 12))
lines = [
    ("《THE END》解放条件＝銃でエンダードラゴンを倒す", (150,255,170), body),
    ("　条件を満たすたびにヘカートⅡを1個ドロップ", (235,235,235), body),
    ("　実績解除済みでも再召喚ドラゴンの銃撃破で再度ドロップ", (190,200,215), small),
    ("", None, body),
    ("ドロップ位置：倒したプレイヤーの足元", (235,235,235), body),
    ("　（空中／奈落で拾い損ねないため）", (190,200,215), small),
    ("散弾の後続ヒットで多重ドロップしない", (235,235,235), small),
    ("剣・弓・ソードスキルのとどめではドロップなし", (235,235,235), small),
]
y = 122
for text, color, font in lines:
    if text: d.text((48, y), text, font=font, fill=color)
    y += 42
out = os.path.join(ROOT, "preview_fix340_the_end_hecate_drop.png")
img.save(out); print(out, hashlib.md5(open(out, "rb").read()).hexdigest())
