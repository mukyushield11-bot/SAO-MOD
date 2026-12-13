#!/usr/bin/env python3
"""fix274 preview: シノン supplied skin, friendly mob at the
総督府 holding ヘカートⅡ, no drop on defeat. Idempotent."""
import hashlib
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
ENTITY = (ROOT / "src/main/java/com/example/saomod/entity"
          "/SinonEntity.java").read_text()
assert "HECATE_II" in ENTITY
assert "setInvulnerable(true)" not in ENTITY
assert "setInvulnerable(false)" in ENTITY  # fix269 NBT migration
assert "setDropChance(slot, 0.0F)" in ENTITY
assert "dropCustomDeathLoot" in ENTITY
assert "new MeleeAttackGoal" not in ENTITY
assert "new HurtByTargetGoal" not in ENTITY
GGO = (ROOT / "src/main/java/com/example/saomod/ggo"
       "/GgoCustomize.java").read_text()
assert "SinonEntity" in GGO and "GgoMerchantEntity" in GGO

SKIN_PATH = (ROOT / "src/main/resources/assets/saomod/textures"
             "/entity/sinon.png")
skin = Image.open(SKIN_PATH).convert("RGBA")
assert skin.size == (64, 64), skin.size
print("skin md5", hashlib.md5(SKIN_PATH.read_bytes()).hexdigest())

def front(armw=3):  # slim arms, as SinonRenderer uses
    canvas = Image.new("RGBA", (16, 32), (0, 0, 0, 0))
    def paste(box, xy):
        canvas.alpha_composite(skin.crop(box), xy)
    paste((8, 8, 16, 16), (4, 0)); paste((40, 8, 48, 16), (4, 0))
    paste((20, 20, 28, 32), (4, 8)); paste((20, 36, 28, 48), (4, 8))
    paste((44, 20, 44 + armw, 32), (4 - armw, 8))
    paste((44, 36, 44 + armw, 48), (4 - armw, 8))
    paste((36, 52, 36 + armw, 64), (12, 8))
    paste((52, 52, 52 + armw, 64), (12, 8))
    paste((4, 20, 8, 32), (4, 20)); paste((4, 36, 8, 48), (4, 20))
    paste((20, 52, 24, 64), (8, 20)); paste((4, 52, 8, 64), (8, 20))
    return canvas

W, H = 1100, 560
img = Image.new("RGB", (W, H), (0x2B, 0x3A, 0x42))
d = ImageDraw.Draw(img, "RGBA")
title = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
font = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 23)
small = ImageFont.truetype(
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
d.rectangle([0, 0, W, 64], fill=(0x16, 0x1C, 0x20))
d.text((24, 14), "シノン 供給スキン・友好モブ (fix274)",
       font=title, fill=(255, 255, 255))

# front render of the supplied skin (nearest-neighbour)
scale = 12
body = front().resize((16 * scale, 32 * scale), Image.NEAREST)
d.rectangle([70, 84, 70 + 16 * scale + 24, 84 + 32 * scale + 24],
            fill=(0x3D, 0x52, 0x5E))
img.paste(body, (82, 96), body)
d.text((82, 96 + 32 * scale + 34), "正面（細身モデル）",
       font=small, fill=(220, 230, 235))
# raw 64x64 sheet
sheet = skin.resize((64 * 4, 64 * 4), Image.NEAREST)
d.rectangle([360, 84, 360 + 256 + 24, 84 + 256 + 24],
            fill=(0x3D, 0x52, 0x5E))
img.paste(sheet, (372, 96), sheet)
d.text((372, 96 + 256 + 34), "供給スキン 64×64 そのまま",
       font=small, fill=(220, 230, 235))

lines = [
    "・総督府の商人のそばにいる",
    "・ヘカートⅡを持っている",
    "・友好モブ（攻撃も反撃もしない）",
    "・無敵は廃止、倒せる",
    "・倒してもヘカートⅡは",
    "　ドロップしない",
    "・話しかけるとGGOカスタマイズ開放",
    "　（倒されても再び現れる）",
]
y = 110
for line in lines:
    d.text((680, y), line, font=font, fill=(240, 245, 248))
    y += 42
img.save(ROOT / "preview_fix274_sinon.png")
print("saved")
