#!/usr/bin/env python3
"""fix394プレビュー生成＋配線assert。冪等。
走ってる時とかソードスキルの発生条件を満たしたら剣が発光（ready glow）。"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
SG = (ROOT / "src/main/java/com/example/saomod/client/SwordGlowRenderer.java").read_text()

# 配線assert
assert "readyIntensity(mc, entity, hand)" in SG
assert "SkillTree.motionOf(player)" in SG
assert "slot == SkillTree.MotionSlot.NORMAL" in SG  # 通常時は光らない
assert "localRouteExists(mc, slot)" in SG  # 自分は左クリック判定と同一条件
assert "DualWield.isDualWielding(player)" in SG  # 二刀流は両刃
assert "RUNUP_RAPIERS" in SG and "RUNUP_REQUIRED = 8.0" in SG
assert "trackRunup(player)" in SG
assert "0.30F + 0.70F * ratio" in SG  # 助走で発光が強まる
assert "otherPlayerReady(player, slot)" in SG  # 他プレイヤーも近似表示
# 実行・溜め発光が優先（max）で、プロトコル追加なし
assert "best = Math.max(best, readyIntensity(mc, entity, hand));" in SG

W, H = 1080, 680
sheet = Image.new("RGB", (W, H), (28, 30, 40))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    mid = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 23)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 20)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((36, 26), "fix394 発生条件を満たしたら剣が発光", font=font, fill=(255, 220, 130))
d.text((36, 70), "左クリックでソードスキルが出る状態（走り／空中・落下／スニーク）で刀身が脈動発光",
       font=small, fill=(200, 208, 225))

tex = ROOT / "src/main/resources/assets/saomod/textures/item/dark_repulser_held.png"
sword = Image.open(tex).convert("RGBA")
sword = sword.crop(sword.split()[3].getbbox())
sword.thumbnail((170, 260), Image.NEAREST)


def panel(x, label, glow, note):
    d.rounded_rectangle([x, 120, x + 240, 470], 14, fill=(40, 44, 58),
                        outline=(120, 220, 200) if glow else (110, 116, 135), width=2)
    if glow:
        halo = Image.new("RGBA", sword.size, (0, 0, 0, 0))
        alpha = sword.split()[3].point(lambda a: int(a * glow))
        halo.paste(Image.new("RGBA", sword.size, (46, 230, 200, 255)), (0, 0), alpha)
        halo = halo.filter(ImageFilter.GaussianBlur(10))
        for _ in range(3):
            sheet.paste(halo, (x + (240 - sword.width) // 2, 165), halo)
        tinted = Image.blend(sword, Image.new("RGBA", sword.size, (46, 230, 200, 255)),
                             glow * 0.55)
        tinted.putalpha(sword.split()[3])
        sheet.paste(tinted, (x + (240 - sword.width) // 2, 165), tinted)
    else:
        sheet.paste(sword, (x + (240 - sword.width) // 2, 165), sword)
    d.text((x + 20, 420), label, font=mid,
           fill=(140, 240, 210) if glow else (170, 176, 192))
    d.text((x + 20, 486), note, font=small, fill=(220, 226, 238))


panel(36, "通常（停止・歩行）", 0.0, "光らない\n右長押し溜めは従来通り")
panel(300, "走り", 0.85, "脈動発光\n左クリックで発動")
panel(564, "空中・落下／スニーク", 0.85, "脈動発光\n左クリックで発動")
panel(828, "助走技（細剣最上位）", 0.45, "助走8mで最大発光\n疾走距離で強まる")

d.text((36, 590), "二刀流は両刃とも発光。他プレイヤーの剣も見える（セット技・CDは未同期のため近似）。",
       font=small, fill=(180, 188, 205))
d.text((36, 622), "神器は従来通りラディアント・ライトのみ。威力・CD・判定・プロトコル変更なし。",
       font=small, fill=(180, 188, 205))
out = ROOT / "preview_fix394_ready_glow.png"
sheet.save(out)
print(out)
