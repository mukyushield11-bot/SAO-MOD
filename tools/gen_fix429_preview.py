#!/usr/bin/env python3
"""fix429プレビュー生成＋配線assert。冪等。
An Incarnate of the Radius は片手剣カテゴリのまま
オフハンド不可・二刀流不可（メインハンド専用）。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
J = ROOT / "src/main/java/com/example/saomod"
wc = (J / "WeaponCategories.java").read_text()
gh = (J / "ability/GreatswordHands.java").read_text()
dw = (J / "ability/DualWield.java").read_text()
asi = (J / "item/AbilitySwordItem.java").read_text()
st = (J / "client/StaciaScreen.java").read_text()
ms = (J / "ModSaopItems.java").read_text()

# メインハンド専用セットはRadiusだけ、大剣枠には入っていない
assert "MAIN_HAND_ONLY_IDS = Set.of(" in wc
assert wc.count('"an_incarnate_of_the_radius"') >= 2  # unique + main-only
great = wc.split("GREATSWORD_IDS = Set.of(")[1].split(");")[0]
assert "an_incarnate_of_the_radius" not in great
assert "片手剣：オフハンド不可／二刀流不可" in wc
# カテゴリは片手剣のまま
assert 'CATEGORY.put("an_incarnate_of_the_radius", "SWORD")' in ms
# オフハンドのRadiusと、Radius装備中のオフハンド剣を弾く
assert "isMainHandOnly(\n                player.getOffhandItem())" in gh \
    or "isMainHandOnly(player.getOffhandItem())" in gh
assert "DualWield.isSwordLike(player.getOffhandItem())" in gh
assert "二刀流不可" in gh
# 両手剣のオフハンド無効には混ぜていない（盾は使える）
off_dis = gh.split("public static boolean offhandDisabled")[1].split("}")[0]
assert "isGreatsword" in off_dis and "isMainHandOnly" not in off_dis
# 二刀流判定からも除外
dual = dw.split("public static boolean isDualWielding")[1].split("}")[0]
assert dual.count("isMainHandOnly") == 2
# 表示
assert "mainHandOnlyLine()" in asi
assert "オフハンド・二刀流不可" in st
assert "二刀流可）。右長押し=ソードスキル「アバランシュ」" not in st

W, H = 1280, 760
sheet = Image.new("RGB", (W, H), (28, 30, 40))
dr = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 32)
    mid = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 23)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
except OSError:
    font = mid = small = ImageFont.load_default()

dr.text((36, 28), "fix429 Radiusは片手剣のままオフハンド・二刀流不可",
        font=font, fill=(255, 220, 130))
dr.text((36, 78), "An Incarnate of the Radius（ユニークアイテム）",
        font=mid, fill=(200, 225, 255))

icon_path = (ROOT / "src/main/resources/assets/saomod/textures/item"
             / "an_incarnate_of_the_radius.png")
box = (60, 150, 460, 550)
dr.rounded_rectangle(box, radius=18, fill=(42, 46, 60),
                     outline=(110, 130, 160), width=3)
if icon_path.exists():
    icon = Image.open(icon_path).convert("RGBA")
    icon = icon.resize((340, 340), Image.NEAREST)
    sheet.paste(icon, (90, 180), icon)
dr.text((92, 580), "片手剣カテゴリ・片手剣熟練度は維持",
        font=small, fill=(200, 208, 225))

lines = [
    "・カテゴリSWORD／アバランシュ／ボス消去効果は不変",
    "・オフハンドに入れるとインベントリへ戻される",
    "・メインハンド装備中、オフハンドの剣系武器も戻される",
    "　→ 二刀流の交互攻撃・二刀流セット技は発動しない",
    "・両手剣枠ではないので、オフハンドの盾などは使える",
    "・ツールチップ／ステイシアの窓に制限を表示",
    "・プロトコル変更なし、ZIP不要",
]
y = 170
for line in lines:
    dr.text((520, y), line, font=mid, fill=(225, 230, 240))
    y += 52

out = ROOT / "preview_fix429_radius_main_hand_only.png"
sheet.save(out)
print(out)
