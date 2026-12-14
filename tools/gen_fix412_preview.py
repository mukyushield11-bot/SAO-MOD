#!/usr/bin/env python3
"""fix412プレビュー生成＋配線assert。冪等。
訂正: イルファング(1層)はコート・オブ・ミッドナイトのみ、
カタナはカガチ・ザ・サムライロード(10層)確定ドロップ。"""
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
# イルファング→コートのみ / カガチ→カタナ（switchの固有ドロップ）
assert "case ILLFANG -> new ItemStack(" in loot
assert "ModArmorItems.COAT_OF_MIDNIGHT.get());" in loot
assert "case KAGACHI -> new ItemStack(" in loot
assert "ModSaopItems.KATANA.get());" in loot
# fix408のイルファング追加ドロップは消滅
assert "if (kind == Kind.ILLFANG)" not in loot
assert "fix408" not in loot
# 確率判定なし（確定1個、Looting影響なし）
assert "random.nextFloat" not in loot and "nextBoolean" not in loot
# アイテム実在
assert 'KATANA = weapon("katana", "KATANA", 7.0F, -2.2F);' in saop
assert 'new Piece("coat_of_midnight", ArmorItem.Type.CHESTPLATE, 7, 480' in armor
# 1層=イルファング / 10層=カガチ
assert "case 1 -> ModEntities.ILLFANG_KOBOLD_LORD;" in aincrad
assert "case 10 -> ModEntities.KAGACHI_SAMURAI_LORD;" in aincrad

W, H = 1180, 560
sheet = Image.new("RGB", (W, H), (24, 28, 38))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 32)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 21)
except OSError:
    font = small = ImageFont.load_default()

d.text((36, 28), "fix412 ボス確定ドロップ訂正",
       font=font, fill=(255, 220, 130))
d.text((36, 78), "イルファング(1層)=コートのみ / カガチ(10層)=カタナ",
       font=small, fill=(200, 208, 225))

tex = ROOT / "src/main/resources/assets/saomod/textures/item"
for i, (name, label) in enumerate([
        ("coat_of_midnight.png",
         "1層イルファング → コート・オブ・ミッドナイト"),
        ("katana.png", "10層カガチ → カタナ（刀・攻撃力7）")]):
    icon = Image.open(tex / name).convert("RGBA")
    icon = icon.resize((220, 220), Image.NEAREST)
    x = 60 + i * 320
    d.rounded_rectangle([x, 140, x + 280, 400], 12, fill=(40, 46, 62),
                        outline=(120, 140, 180), width=3)
    sheet.paste(icon, (x + 30, 160), icon)
    d.text((x, 416), label, font=small, fill=(235, 238, 245))

notes = [
    "・どちらも必ず1個（確率なし）",
    "・ドロップ増加（Looting）の影響なし",
    "・イルファングからカタナは出ない",
    "・クレジットのドロップは従来通り",
    "・再戦でも毎回確定、ZIP不要",
]
for i, note in enumerate(notes):
    d.text((730, 170 + i * 44), note, font=small, fill=(200, 208, 225))

out = ROOT / "preview_fix412_illfang_kagachi_drop.png"
sheet.save(out)
print(out)
