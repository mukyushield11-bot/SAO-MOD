#!/usr/bin/env python3
"""fix411 preview: 8 armor sets redesigned as detailed plate armor."""
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources/assets/saomod"
SETS = [
    ("fuurinkazan", "風林火山"), ("holy_dragon", "聖竜連合"),
    ("laughing_coffin", "笑う棺桶"), ("sylph", "シルフ"),
    ("salamander", "サラマンダー"), ("undine", "ウンディーネ"),
    ("spriggan", "スプリガン"), ("cait_sith", "ケットシー"),
]
PARTS = ["helmet", "chestplate", "leggings", "boots"]

for sid, _ in SETS:
    for layer in (1, 2):
        p = RES / f"textures/models/armor/{sid}_layer_{layer}.png"
        assert p.exists() and Image.open(p).size == (128, 64), p
    for part in PARTS:
        p = RES / f"textures/item/{sid}_{part}.png"
        assert p.exists() and Image.open(p).size == (64, 64), p
        im = Image.open(p).convert("RGBA")
        assert sum(1 for px in im.getdata() if px[3] > 10) > 900, p
gen = (ROOT / "tools/gen_fix411_armor_cool.py").read_text()
for token in ("pauldron", "fauld", "poleyn", "sabaton", "rivets", "visor"):
    assert token in gen, token

SS = 2
W, H = 1280, 1080
img = Image.new("RGB", (W * SS, H * SS), (0x1E, 0x26, 0x33))
d = ImageDraw.Draw(img, "RGBA")


def F(s, b=True):
    n = "NotoSansCJK-Bold.ttc" if b else "NotoSansCJK-Regular.ttc"
    return ImageFont.truetype(f"/usr/share/fonts/opentype/noto/{n}", s * SS)


d.text((48 * SS, 30 * SS), "fix411 装備リデザイン：凝った鎧（プレートアーマー）", font=F(34), fill=(240, 214, 150))
d.text((48 * SS, 78 * SS),
       "fix409の8セット×4部位を鎧に全面描き直し／重ね肩当て・胸板の稜線・紋章メダリオン・腹部の段板・腰当て・膝当て・サバトン・鋲・縁取り",
       font=F(17, False), fill=(170, 190, 210))
labels = ["兜", "胴鎧", "脚鎧", "具足"]
for row, (sid, ja) in enumerate(SETS):
    y = 128 + row * 116
    d.text((48 * SS, (y + 30) * SS), ja, font=F(24), fill=(235, 240, 248))
    d.text((48 * SS, (y + 64) * SS), sid, font=F(14, False), fill=(140, 160, 180))
    for col, part in enumerate(PARTS):
        x = 250 + col * 150
        d.rounded_rectangle([x * SS, y * SS, (x + 132) * SS, (y + 104) * SS],
                            radius=12 * SS, fill=(0x2B, 0x36, 0x42), outline=(110, 135, 160), width=2 * SS)
        icon = Image.open(RES / f"textures/item/{sid}_{part}.png").convert("RGBA")
        icon = icon.resize((88 * SS, 88 * SS), Image.NEAREST)
        img.paste(icon, ((x + 22) * SS, (y + 2) * SS), icon)
        d.text(((x + 52) * SS, (y + 88) * SS), labels[col], font=F(14), fill=(200, 215, 230), anchor="ma")
    # worn torso front crop (layer_1 front face x40-55,y40-63) enlarged
    x = 250 + 4 * 150
    d.rounded_rectangle([x * SS, y * SS, (x + 132) * SS, (y + 104) * SS],
                        radius=12 * SS, fill=(0x2B, 0x36, 0x42), outline=(110, 135, 160), width=2 * SS)
    layer = Image.open(RES / f"textures/models/armor/{sid}_layer_1.png").convert("RGBA")
    front = layer.crop((40, 40, 56, 64)).resize((56 * SS, 84 * SS), Image.NEAREST)
    img.paste(front, ((x + 38) * SS, (y + 4) * SS), front)
    d.text(((x + 66) * SS, (y + 88) * SS), "着用・胴前面", font=F(14), fill=(200, 215, 230), anchor="ma")

img = img.resize((W, H), Image.LANCZOS)
out = ROOT / "preview_fix411_armor_cool.png"
img.save(out)
print(out)
