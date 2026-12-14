#!/usr/bin/env python3
"""fix406プレビュー生成＋配線assert。冪等。
イルファング・ザ・コボルドロード(1層ボス)は
コート・オブ・ミッドナイト確定ドロップ。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
boss = (ROOT / "src/main/java/com/example/saomod/entity/"
        "BossEntity.java").read_text()
armor = (ROOT / "src/main/java/com/example/saomod/"
         "ModArmorItems.java").read_text()
aincrad = (ROOT / "src/main/java/com/example/saomod/aincrad/"
           "Aincrad.java").read_text()

# 確定ドロップ配線: ILLFANG -> COAT_OF_MIDNIGHT 1個(個数指定なし=1)
assert "case ILLFANG -> new ItemStack(\n" in boss
assert "ModArmorItems.COAT_OF_MIDNIGHT.get());" in boss
# ドロップはdropCustomDeathLoot内で無条件spawn(確率判定なし)
loot = boss[boss.index("dropCustomDeathLoot"):]
assert "COAT_OF_MIDNIGHT" in loot
assert "random.nextFloat" not in loot and "nextBoolean" not in loot
# アイテム実在: 胸防具として登録済み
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

d.text((36, 28), "fix406 イルファング確定ドロップ",
       font=font, fill=(255, 220, 130))
d.text((36, 78), "1層ボス イルファング・ザ・コボルドロード → "
       "コート・オブ・ミッドナイト確定",
       font=small, fill=(200, 208, 225))

# コートのアイコンを大きく表示
icon_path = (ROOT / "src/main/resources/assets/saomod/textures/item/"
             "coat_of_midnight.png")
icon = Image.open(icon_path).convert("RGBA")
icon = icon.resize((256, 256), Image.NEAREST)
d.rounded_rectangle([60, 140, 356, 436], 12, fill=(40, 46, 62),
                    outline=(120, 140, 180), width=3)
sheet.paste(icon, (80, 160), icon)
d.text((60, 452), "コート・オブ・ミッドナイト（胸防具・防御7）",
       font=mid, fill=(235, 238, 245))

notes = [
    "・倒すと必ず1個ドロップ（確率なし）",
    "・ドロップ増加（Looting）の影響なし",
    "・クレジットのドロップは従来通り",
    "・再戦（階層移動で再湧き）でも毎回確定",
    "・プロトコル変更なし、ZIP不要",
]
for i, note in enumerate(notes):
    d.text((420, 170 + i * 44), note, font=small, fill=(200, 208, 225))

out = ROOT / "preview_fix406_illfang_coat_drop.png"
sheet.save(out)
print(out)
