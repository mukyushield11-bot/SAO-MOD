#!/usr/bin/env python3
"""fix397プレビュー生成＋配線assert。冪等。
発光するのはソードスキルがある武器だけ。神器は例外
（ラディアント／シルヴァリー形態スキル／夜空サイクロン）だけ、
そのソードスキルの溜め・発生条件・発動中だけ光る。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
WC = (ROOT / "src/main/java/com/example/saomod/WeaponCategories.java").read_text()
SG = (ROOT / "src/main/java/com/example/saomod/client/SwordGlowRenderer.java").read_text()
AM = (ROOT / "src/main/java/com/example/saomod/ability/AbilityManager.java").read_text()

# 例外3種の定義
assert "SHINKI_SWORD_SKILL_IDS" in WC
for wid in ("radiant_light", "silvary_eternity", "night_sky_sword"):
    assert f'"{wid}"' in WC
assert "isShinkiWithoutSwordSkill" in WC
# 溜め発光: ラディアント／シルヴァリー（杖除く）のみ。夜空の右長押しは武装完全支配術で光らない
assert 'shinkiPath.equals("radiant_light")' in SG
assert "SilvaryEternityItem.Form.STAFF" in SG
# 発生条件発光: 夜空はスニークのみ、他神器・オフハンド神器は光らない
assert "readyGlows(stack, hand, slot)" in SG
assert 'case "night_sky_sword" ->' in SG
assert "slot == SkillTree.MotionSlot.SNEAK" in SG
# 発動中発光: 例外はメインハンドのみ
assert "executionGlows(entity.getItemInHand(hand), hand)" in SG
assert "WeaponCategories.isShinkiSwordSkill(stack)" in SG
# サーバー側ブロードキャストでも同じマスク
assert "isShinkiWithoutSwordSkill(\n                player.getMainHandItem())" in AM
assert "isShinki(player.getOffhandItem())" in AM
# 旧判定（ラディアント以外全神器NG）が発光経路に残っていない
assert "isShinkiNoGlow" not in SG
assert "isShinkiNoGlow" not in AM

W, H = 1080, 700
sheet = Image.new("RGB", (W, H), (28, 30, 40))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    mid = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 22)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((36, 26), "fix397 発光はソードスキルがある武器だけ", font=font, fill=(255, 220, 130))
d.text((36, 70), "神器は例外3種だけ、そのソードスキルの溜め・発生条件・発動中だけ光る",
       font=small, fill=(200, 208, 225))


def load_tex(name):
    tex = ROOT / f"src/main/resources/assets/saomod/textures/item/{name}_held.png"
    img = Image.open(tex).convert("RGBA")
    img = img.crop(img.split()[3].getbbox())
    img.thumbnail((150, 240), Image.NEAREST)
    return img


def panel(x, name, label, glow_rgb, note):
    sword = load_tex(name)
    d.rounded_rectangle([x, 120, x + 240, 470], 14, fill=(40, 44, 58),
                        outline=glow_rgb if glow_rgb else (110, 116, 135), width=2)
    px, py = x + (240 - sword.width) // 2, 150
    if glow_rgb:
        halo = Image.new("RGBA", sword.size, (0, 0, 0, 0))
        alpha = sword.split()[3].point(lambda a: int(a * 0.9))
        halo.paste(Image.new("RGBA", sword.size, glow_rgb + (255,)), (0, 0), alpha)
        halo = halo.filter(ImageFilter.GaussianBlur(10))
        for _ in range(3):
            sheet.paste(halo, (px, py), halo)
        tinted = Image.blend(sword, Image.new("RGBA", sword.size, glow_rgb + (255,)), 0.45)
        tinted.putalpha(sword.split()[3])
        sheet.paste(tinted, (px, py), tinted)
    else:
        sheet.paste(sword, (px, py), sword)
    d.text((x + 18, 420), label, font=mid,
           fill=(140, 240, 210) if glow_rgb else (170, 176, 192))
    d.text((x + 18, 486), note, font=small, fill=(220, 226, 238))


panel(36, "radiant_light", "ラディアント・ライト", (255, 201, 77),
      "光る\nマザーズ・ロザリオ")
panel(300, "silvary_eternity", "シルヴァリー", (120, 220, 255),
      "光る（杖形態は除く）\n形態スキル")
panel(564, "night_sky_sword", "夜空の剣", (150, 130, 255),
      "スニーク時だけ光る\nサイクロンのみ")
panel(828, "blue_rose_sword", "他の神器11種", None,
      "光らない\nソードスキルなし\nセット技も発動不可")

d.text((36, 600), "オフハンドの神器も光らない（例外のソードスキルはメインハンド）。",
       font=small, fill=(180, 188, 205))
d.text((36, 632), "武装完全支配術・記憶解放術では光らない。威力・CD・判定・プロトコル変更なし。",
       font=small, fill=(180, 188, 205))
out = ROOT / "preview_fix397_shinki_skill_glow.png"
sheet.save(out)
print(out)
