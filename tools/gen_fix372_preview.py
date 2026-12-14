#!/usr/bin/env python3
"""fix372プレビュー: リズベットの金床の加工を鍛冶（制作）段階で分ける。
配線assert付き・冪等。マスタースミスはすべて使用可能。"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/com/example/saomod"

menu = (JAVA / "menu/LisbethAnvilMenu.java").read_text()
block = (JAVA / "block/LisbethAnvilBlock.java").read_text()
be = (JAVA / "block/LisbethAnvilBlockEntity.java").read_text()
screen = (JAVA / "client/LisbethAnvilScreen.java").read_text()
skill = (JAVA / "ability/SkillTree.java").read_text()

# レシピ7件の必要段階（fix377で素材グレード制に変更:
# 木1／鉄・金3／ダイヤ4／SAコア5）
for result, stage in [
        ("GIGAS_CEDAR_INGOT", 1), ("LARGE_MIRROR_INGOT", 4),
        ("BLACK_IRON_INGOT", 3), ("FRAGRANT_OLIVE_SWORD", 3),
        ("RADIANT_LIGHT", 5), ("ANNIHILATE_RAY", 5),
        ("VERDURAS_ANIMA", 5)]:
    assert f"ModItems.{result}.get(), {stage})" in menu, result
# マスタースミスはすべて使用可能（明示バイパス）＋段階判定
assert "SkillTree.isMasterSmith(player)" in menu
assert "SkillTree.craftStage(player) >= required.getAsInt()" in menu
assert "public static int craftStage(Player player)" in skill
assert "public static boolean isMasterSmith(Player player)" in skill
assert "リズベットの金床の加工すべて使用可能" in skill
# 叩く前の案内・置いた時点の案内・毎tick再検証・UI表示
assert "鍛冶スキル不足：" in block
assert "この加工には" in block
assert "LisbethAnvilMenu.canForge(striker," in be
assert "鍛冶スキル不足" in screen and "menu.requiredStageName()" in screen

ROWS = [
    ("1", "制作かけだし", "ギガスシダーインゴット", (120, 200, 140)),
    ("2", "制作いっぱし", "大鏡インゴット", (140, 210, 220)),
    ("3", "制作うできき", "黒鉄インゴット", (190, 170, 230)),
    ("4", "制作たつじん", "金木犀の剣", (240, 210, 120)),
    ("5", "マスタースミス", "ラディアント・ライト／アニヒレート・レイ／"
     "ヴァーデュラス・アニマ", (255, 190, 90)),
]

W, H = 960, 620
im = Image.new("RGB", (W, H), (24, 30, 40))
d = ImageDraw.Draw(im)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
tiny = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 17)
d.text((28, 20), "fix372 金床加工を鍛冶スキルで分ける",
       fill=(238, 248, 255), font=font)
d.text((28, 62), "制作段階（かけだし→マスタースミス）で加工できる物が増える。"
       "マスタースミスはすべて使用可能",
       fill=(168, 196, 214), font=small)

y = 112
for stage, name, items, color in ROWS:
    d.rounded_rectangle([28, y, 932, y + 62], 10, fill=(34, 44, 58),
                        outline=color, width=2)
    d.ellipse([46, y + 11, 86, y + 51], fill=color)
    d.text((58, y + 18), stage, fill=(24, 30, 40), font=small)
    d.text((104, y + 18), name, fill=(238, 248, 255), font=small)
    d.text((300, y + 18), items, fill=color, font=small)
    if stage == "5":
        d.text((104, y + 40), "＝ 全7加工 使用可能",
               fill=(255, 220, 160), font=tiny)
    y += 76

d.rounded_rectangle([28, y + 6, 932, y + 108], 10, fill=(34, 44, 58),
                    outline=(84, 120, 150))
d.text((48, y + 20), "スキル不足のとき：結果プレビューは見えるが、"
       "ハンマーで叩いても加工できない（消費なし）",
       fill=(238, 248, 255), font=tiny)
d.text((48, y + 48), "案内：「鍛冶スキル不足：制作たつじんが必要"
       "（現在：制作いっぱし）」／UIにも必要・現在を表示",
       fill=(168, 196, 214), font=tiny)
d.text((48, y + 76), "クリエイティブはテスト用に免除。プロトコル変更なし",
       fill=(150, 176, 194), font=tiny)

out = ROOT / "preview_fix372_anvil_smithing_gate.png"
im.save(out)
print(out)
