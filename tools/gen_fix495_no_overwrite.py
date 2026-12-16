#!/usr/bin/env python3
"""fix495: no-overwrite-after-first-generation wiring asserts + preview.

User (2026-12-16): fresh world, after first generation never
overwrite player builds. Asserts against the fix495 tree
(.fix495-scratch/tree, remote-based) when present, else src/.
Idempotent.
"""
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
TREE = ROOT / ".fix495-scratch/tree/src"
BASE = TREE if TREE.exists() else ROOT / "src"


def read(p):
    return (BASE / p).read_text()


aincrad = read("main/java/com/example/saomod/aincrad/Aincrad.java")
assert "regenerate427" not in aincrad
assert "retrofitPeripheralLayout" not in aincrad
assert "ensureDungeonEntrance" not in aincrad
assert "ENTRANCE_REPAIRED" not in aincrad
assert "frozen as-is (fix495)" in aincrad
assert "data.sealGenerated(floor)" in aincrad
assert "looksLikePartialIsland" in aincrad
assert aincrad.count("|| data.isGenerated(floor)) { // fix495") == 6
assert "never build onto a generated floor" in aincrad
assert "seal into air only" in aincrad
assert "ImmortalObject.isImmortal" in aincrad
assert "cur.is(Blocks.SPRUCE_LEAVES)" in aincrad

floor_data = read("main/java/com/example/saomod/aincrad/AincradFloorData.java")
assert "GENERATION_VERSION = 495" in floor_data
assert "sealGenerated" in floor_data
assert "generation_version" in floor_data

world_tree = read("main/java/com/example/saomod/worldtree/WorldTree.java")
assert "pristine natural ground" in world_tree
assert "isNaturalGround" in world_tree

col = read("main/java/com/example/saomod/currency/ColManager.java")
assert "never replaced" in col
assert "KNOWN_MACHINES" not in col
assert "ColExchangeData" in col
read("main/java/com/example/saomod/currency/ColExchangeData.java")

arena = read("main/java/com/example/saomod/ggo/UntouchableArena.java")
assert "score() == 0" in arena
assert "best.score() <= 40" not in arena
assert "spawnGunman" in arena
assert "STONE_BRICKS" not in arena.split("isNaturalOrStreet")[1].split("}")[0]
read("main/java/com/example/saomod/ggo/UntouchableData.java")

camp = (ROOT / "src/main/java/com/example/saomod/ggo/ArmedGroupCamp.java").read_text()
assert "isNaturalGround(groundState)" in camp  # already compliant

W, H = 1920, 1080
img = Image.new("RGB", (W, H), (10, 14, 22))
d = ImageDraw.Draw(img)
FB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
FR = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
f = lambda sz, b=False: ImageFont.truetype(FB if b else FR, sz)
d.text((40, 30), "fix495 初回生成後は上書き禁止", font=f(46, True), fill=(235, 242, 248))
d.text((40, 95), "生成済みは固定。新要素は未生成の層・チャンクだけに反映", font=f(27, True), fill=(255, 190, 80))
rows = [
    ("アインクラッド", "生成済み層は再生成・後付け・入口修復なしで即return。生成版495を記録"),
    ("未生成層", "マーカーあり／プレイヤー建築ありは現状のまま固定。中断した初回生成だけ再開"),
    ("世界樹", "全面が自然地形＋空き（葉・原木のみ）＋ブロックエンティティ無しの場合だけ設置"),
    ("両替機", "商人ごとに1回だけ設置。壊されても二度と復活しない（記録はSavedData）"),
    ("Untouchable!", "自然地形の無傷な帯だけに1回だけ建設。以後はガンマンだけ再出現"),
    ("武装集団キャンプ", "従来通り自然地面＋空き確認（変更なし）"),
    ("仕掛けの例外", "ボス封鎖は空気マスだけ／昇天路は不滅壁だけ／迷いの森は自分の葉と空気の交換だけ"),
    ("確認", "javac 203ファイル成功（警告76・既存）。緑ビルド・実機未確認"),
]
y = 170
for title, body in rows:
    d.rounded_rectangle([40, y, W - 40, y + 92], 14, fill=(17, 24, 38), outline=(0, 200, 190), width=2)
    d.text((64, y + 12), title, font=f(28, True), fill=(64, 224, 208))
    d.text((64, y + 50), body, font=f(23), fill=(235, 242, 248))
    y += 108
out = ROOT / "preview_fix495_no_overwrite.png"
img.save(out)
print("wrote", out)
