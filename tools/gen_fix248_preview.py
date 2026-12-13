# fix248 preview: inventory pulsing glow (option D), shinki/unique only.
from PIL import Image, ImageDraw, ImageFont
import math, pathlib
ROOT = pathlib.Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
items = [("night_sky_sword", (0x8A,0x5C,0xFF), "夜空（神器）"),
         ("blue_rose_sword", (0x4D,0xC8,0xFF), "青薔薇（神器）"),
         ("radiant_light", (0xFF,0xC9,0x4D), "ラディアント"),
         ("elucidator", (0x6A,0x3D,0xF0), "エリュシデータ"),
         ("dark_repulser", (0x2E,0xE6,0xC8), "ダークリパルサー"),
         ("lambent_light", (0x7D,0xFF,0xB0), "ランベントライト")]
S = 6; SLOT = 18*S; W = SLOT*6 + 70; H = 460
img = Image.new("RGB", (W, H), (0x8E,0xC8,0xE8))
d = ImageDraw.Draw(img, "RGBA")
try:
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
except Exception:
    font = small = ImageFont.load_default()
d.rectangle([0,0,W,64], fill=(0x22,0x22,0x22))
d.text((24,14), "インベントリ脈動グロー（fix248・案D）", font=font, fill="white")
d.text((W-380,20), "神器・ユニークだけ／色は武器ごと", font=small, fill=(0xB8,0xDC,0xF2))
for row, pulse in enumerate((0.15, 1.0)):
    y0 = 100 + row*180
    d.text((24, y0-34), "脈動 弱" if row==0 else "脈動 強（約1.8秒周期で呼吸）", font=small, fill=(0x22,0x33,0x44))
    for i,(name,rgb,label) in enumerate(items):
        x0 = 30 + i*(SLOT+8); cx, cy = x0+SLOT//2, y0+SLOT//2
        d.rectangle([x0,y0,x0+SLOT,y0+SLOT], fill=(0x8B,0x8B,0x8B), outline=(0x37,0x37,0x37), width=3)
        radius = (11+3*pulse)*S; maxa = int(70+80*pulse)
        glow = Image.new("RGBA", (W,H), (0,0,0,0)); gd = ImageDraw.Draw(glow)
        for dy in range(-int(radius), int(radius)+1, 3):
            dyn = dy/radius
            if dyn*dyn >= 1: continue
            half = radius*math.sqrt(1-dyn*dyn)
            fall = max(0.0, 1-abs(dyn))
            gd.line([cx-half, cy+dy, cx+half, cy+dy], fill=rgb+(int(maxa*fall*fall*0.55),), width=3)
        img.paste(Image.alpha_composite(img.convert("RGBA"), glow).convert("RGB"), (0,0))
        d = ImageDraw.Draw(img, "RGBA")
        icon = Image.open(TEX/f"{name}.png").convert("RGBA").resize((16*S,16*S), Image.NEAREST)
        img.paste(icon, (cx-8*S, cy-8*S), icon)
        d = ImageDraw.Draw(img, "RGBA")
        tw = d.textlength(label, font=small)
        d.text((cx-tw/2, y0+SLOT+8), label, font=small, fill=(0x22,0x33,0x44))
img.save(ROOT/"preview_fix248_inventory_glow.png")
print("ok")
