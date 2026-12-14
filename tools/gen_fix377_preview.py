#!/usr/bin/env python3
"""fix377プレビュー: リズベット金床加工を素材グレードで分ける。
かけだし=木／いっぱし=石／うできき=鉄・金／
たつじん=ダイヤ・ネザライト／マスタースミス=すべて。
配線assert付き・冪等。"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/com/example/saomod"

menu = (JAVA / "menu/LisbethAnvilMenu.java").read_text()
block = (JAVA / "block/LisbethAnvilBlock.java").read_text()
be = (JAVA / "block/LisbethAnvilBlockEntity.java").read_text()
screen = (JAVA / "client/LisbethAnvilScreen.java").read_text()
skill = (JAVA / "ability/SkillTree.java").read_text()

# 素材グレード→必要段階（素材の最高グレードで判定）
for result, stage in [
        ("GIGAS_CEDAR_INGOT", 1),      # 原木=木
        ("LARGE_MIRROR_INGOT", 4),     # ダイヤ
        ("BLACK_IRON_INGOT", 3),       # 鉄
        ("FRAGRANT_OLIVE_SWORD", 3),   # 金
        ("RADIANT_LIGHT", 5),          # SAコア=グレード外
        ("ANNIHILATE_RAY", 5),
        ("VERDURAS_ANIMA", 5)]:
    assert f"ModItems.{result}.get(), {stage})" in menu, result
assert "かけだし=木、いっぱし=石、うできき=鉄・金" in menu
assert "たつじん=ダイヤ・ネザライト、マスタースミス=すべて" in menu
# マスタースミスはすべて使用可能（明示バイパス）＋段階判定
assert "SkillTree.isMasterSmith(player)" in menu
assert "SkillTree.craftStage(player) >= required.getAsInt()" in menu
# スキル説明にグレード対応
for text in ["木素材の加工可", "石素材の加工可", "鉄・金素材の加工可",
             "ダイヤ・ネザライト素材の加工可",
             "リズベットの金床の加工すべて使用可能"]:
    assert text in skill, text
# 案内・毎tick再検証・UI表示はfix372のまま流用
assert "鍛冶スキル不足：" in block
assert "この加工には" in block
assert "LisbethAnvilMenu.canForge(striker," in be
assert "鍛冶スキル不足" in screen and "menu.requiredStageName()" in screen

ROWS = [
    ("1", "制作かけだし", "木", "ギガスシダーインゴット（原木）",
     (150, 205, 140)),
    ("2", "制作いっぱし", "石", "（石素材の加工は現状なし）",
     (175, 185, 195)),
    ("3", "制作うできき", "鉄・金",
     "黒鉄インゴット（鉄）／金木犀の剣（金）", (215, 200, 160)),
    ("4", "制作たつじん", "ダイヤ・ネザライト",
     "大鏡インゴット（ダイヤ）", (140, 220, 225)),
    ("5", "マスタースミス", "すべて",
     "SAコア神器化3種（ラディアント等）", (255, 190, 90)),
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
d.text((28, 20), "fix377 金床加工は素材グレードで分ける",
       fill=(238, 248, 255), font=font)
d.text((28, 62), "素材の最高グレードに対応する制作段階が必要。"
       "マスタースミスはすべて使用可能",
       fill=(168, 196, 214), font=small)

y = 112
for stage, name, grade, items, color in ROWS:
    d.rounded_rectangle([28, y, 932, y + 62], 10, fill=(34, 44, 58),
                        outline=color, width=2)
    d.ellipse([46, y + 11, 86, y + 51], fill=color)
    d.text((58, y + 18), stage, fill=(24, 30, 40), font=small)
    d.text((104, y + 8), name, fill=(238, 248, 255), font=small)
    d.text((104, y + 36), "素材：" + grade, fill=color, font=tiny)
    d.text((330, y + 18), items, fill=color, font=small)
    y += 76

d.rounded_rectangle([28, y + 6, 932, y + 108], 10, fill=(34, 44, 58),
                    outline=(84, 120, 150))
d.text((48, y + 20), "スキル不足のとき：結果プレビューは見えるが、"
       "ハンマーで叩いても加工できない（消費なし）",
       fill=(238, 248, 255), font=tiny)
d.text((48, y + 48), "案内：「鍛冶スキル不足：制作うでききが必要"
       "（現在：制作かけだし）」／UIにも必要・現在を表示",
       fill=(168, 196, 214), font=tiny)
d.text((48, y + 76), "クリエイティブはテスト用に免除。プロトコル変更なし",
       fill=(150, 176, 194), font=tiny)

out = ROOT / "preview_fix377_anvil_material_grade.png"
im.save(out)
print(out)
