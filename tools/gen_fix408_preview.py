#!/usr/bin/env python3
"""fix408プレビュー生成＋配線assert。冪等。
イルファング・ザ・コボルドロード(1層ボス)は
コート・オブ・ミッドナイト(fix406)に加えてカタナも確定ドロップ。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
boss = (ROOT / "src/main/java/com/example/saomod/entity/"
        "BossEntity.java").read_text()
saop = (ROOT / "src/main/java/com/example/saomod/"
        "ModSaopItems.java").read_text()
armor = (ROOT / "src/main/java/com/example/saomod/"
         "ModArmorItems.java").read_text()
aincrad = (ROOT / "src/main/java/com/example/saomod/aincrad/"
           "Aincrad.java").read_text()

loot = boss[boss.index("dropCustomDeathLoot"):]
# コート確定(fix406)が残っていること
assert "ModArmorItems.COAT_OF_MIDNIGHT.get());" in loot
# カタナ確定: ILLFANG判定で無条件spawn(確率判定なし、1個)
assert "if (kind == Kind.ILLFANG)" in loot
assert "ModSaopItems.KATANA.get()));" in loot
assert "random.nextFloat" not in loot and "nextBoolean" not in loot
# アイテム実在: カタナは刀カテゴリで登録済み
assert 'KATANA = weapon("katana", "KATANA", 7.0F, -2.2F);' in saop
assert 'new Piece("coat_of_midnight", ArmorItem.Type.CHESTPLATE, 7, 480' in armor
# 1層ボスがイルファングであること
assert "case 1 -> ModEntities.ILLFANG_KOBOLD_LORD;" in aincrad

W, H = 1180, 560
sheet = Image.new("RGB", (W, H), (24, 28, 38))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 32)
    mid = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 24)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 21)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((36, 28), "fix408 イルファング確定ドロップ",
       font=font, fill=(255, 220, 130))
d.text((36, 78), "1層ボス イルファング・ザ・コボルドロード → "
       "コート・オブ・ミッドナイト＋カタナ確定",
       font=small, fill=(200, 208, 225))

tex = ROOT / "src/main/resources/assets/saomod/textures/item"
for i, (name, label) in enumerate([
        ("coat_of_midnight.png", "コート・オブ・ミッドナイト（胸防具・防御7）"),
        ("katana.png", "カタナ（刀・攻撃力7）")]):
    icon = Image.open(tex / name).convert("RGBA")
    icon = icon.resize((220, 220), Image.NEAREST)
    x = 60 + i * 300
    d.rounded_rectangle([x, 140, x + 260, 400], 12, fill=(40, 46, 62),
                        outline=(120, 140, 180), width=3)
    sheet.paste(icon, (x + 20, 160), icon)
    d.text((x, 416), label, font=small, fill=(235, 238, 245))

notes = [
    "・倒すと両方必ず1個ずつ（確率なし）",
    "・ドロップ増加（Looting）の影響なし",
    "・クレジットのドロップは従来通り",
    "・再戦（階層移動で再湧き）でも毎回確定",
    "・プロトコル変更なし、ZIP不要",
]
for i, note in enumerate(notes):
    d.text((700, 170 + i * 44), note, font=small, fill=(200, 208, 225))

out = ROOT / "preview_fix408_illfang_katana_drop.png"
sheet.save(out)
print(out)
