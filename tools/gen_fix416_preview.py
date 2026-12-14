#!/usr/bin/env python3
"""fix416プレビュー生成＋配線assert。冪等。
An Incarnate of the Radius: オブジェクト・イレイサー・ツールと
同じ消去効果、サバイバル可、アインクラッドのボスモンスターのみ
（ヒースクリフ/ユウキ/オベイロン/デスガン等は除外）。"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
J = ROOT / "src/main/java/com/example/saomod"
RES = ROOT / "src/main/resources/assets/saomod"

item = (J / "item/RadiusIncarnateItem.java").read_text()
# 対象はアインクラッド内のボスモンスターだけ
assert "Aincrad.isAincrad(target.level())" in item
assert "target instanceof BossEntity boss" in item
assert "!boss.isAlliedSummon()" in item
assert "target instanceof KitMobs.Creature kit && kit.isFloorBoss()" in item
# キャラクター/NPCは対象型に入っていない
for excluded in ("SaoCharacterEntity", "SaoNpcEntity", "Player target"):
    assert excluded not in item, excluded
# サバイバルでも使える（クリエイティブ判定なし）
assert "isCreative" not in item
assert "instanceof RadiusIncarnateItem" in item
assert "ObjectEraserToolItem.eraseTarget(player, target)" in item
assert "super(tier, 12, -2.8F, properties)" in item

eraser = (J / "item/ObjectEraserToolItem.java").read_text()
assert "static void eraseTarget(ServerPlayer player, LivingEntity target)" in eraser
assert "eraseTarget(player, target);" in eraser
assert "!player.isCreative()" in eraser  # ツール側は従来通りクリエ限定

items = (J / "ModSaopItems.java").read_text()
assert "AN_INCARNATE_OF_THE_RADIUS =\n            radiusIncarnate();" in items
assert 'CATEGORY.put("an_incarnate_of_the_radius", "GREATSWORD")' in items
assert "new RadiusIncarnateItem(tier()," in items
assert 'weapon("an_incarnate_of_the_radius"' not in items

stacia = (J / "client/StaciaScreen.java").read_text()
assert "アインクラッドのボスモンスターを殴ると消し去る" in stacia
assert "ヒースクリフ・ユウキ・オベイロン・デスガン等は除外" in stacia

held = Image.open(RES / "textures/item/an_incarnate_of_the_radius_held.png")
assert held.size == (1024, 1024)

W, H = 1280, 640
sheet = Image.new("RGB", (W, H), (28, 30, 40))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    mid = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 22)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((36, 26), "fix416 An Incarnate of the Radius 消去効果",
       font=font, fill=(255, 220, 130))
d.text((36, 70), "ユニークアイテム大剣・サバイバルでも使える",
       font=small, fill=(200, 208, 225))

S = 420
x = 36
bg = Image.new("RGB", (S, S), (20, 24, 60))
t = held.resize((S, S), Image.LANCZOS)
bg.paste(t, (0, 0), t)
sheet.paste(bg, (x, 120))
d.text((x, 120 + S + 10), "held 1024（fix414のまま）",
       font=small, fill=(200, 208, 225))

x = 520
lines = [
    "通常攻撃で殴ると消し去る",
    "（オブジェクト・イレイサー・",
    "　ツールと同じ効果・演出）",
    "対象：アインクラッドの",
    "　ボスモンスターのみ",
    "　正史ボス＋階層ボス100体",
    "除外：ヒースクリフ／ユウキ／",
    "　オベイロン／デスガン等",
    "　通常MOB・プレイヤーも除外",
    "それ以外は通常の大剣",
    "右長押し＝アバランシュ",
]
for i, line in enumerate(lines):
    d.text((x, 130 + i * 38), "・" + line if not line.startswith("　")
           else line, font=mid, fill=(235, 238, 245))

sheet.save(ROOT / "preview_fix416_radius_erase.png")
print("preview saved")
