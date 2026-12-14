#!/usr/bin/env python3
"""fix355 preview: gun skins + wiring asserts."""
import glob
import json
import os

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.join(os.path.dirname(__file__), "..")
RES = os.path.join(ROOT, "src/main/resources/assets/saomod")
JAVA = os.path.join(ROOT, "src/main/java/com/example/saomod")

SKINS = [("default", "デフォルト"), ("camo", "迷彩グリーン"),
         ("desert", "デザート"), ("arctic", "アークティック"),
         ("pink", "ピンク"), ("gold", "ゴールド"),
         ("cyber", "サイバー")]

# --- wiring asserts ---
gun_skin = open(os.path.join(JAVA, "ggo/GunSkin.java")).read()
assert 'TAG = "gun_skin"' in gun_skin
for sid, label in SKINS:
    assert f'"{sid}"' in gun_skin and label in gun_skin
client = open(os.path.join(JAVA, "client/ClientSetup.java")).read()
assert '"skin"' in client and "GunSkin.of(stack).ordinal()" in client
assert "onRegisterItemColors" in client
assert "skin.modelSuffix()" in client
screen = open(os.path.join(
    JAVA, "client/GgoWorkbenchScreen.java")).read()
assert "SKIN_PANEL_X" in screen and "handleInventoryButtonClick" in screen
menu = open(os.path.join(JAVA, "menu/GgoWorkbenchMenu.java")).read()
assert "clickMenuButton" in menu and "GunSkin.apply" in menu
models = glob.glob(os.path.join(RES, "models/item/*_3d_*.json"))
assert len(models) == 402, len(models)
for sid, _ in SKINS[1:]:
    assert os.path.exists(os.path.join(
        RES, f"textures/item/skin/{sid}.png"))
base = json.load(open(os.path.join(RES, "models/item/ak47.json")))
assert len(base["overrides"]) == 7
assert base["overrides"][1]["predicate"] == {
    "saomod:held": 1, "saomod:skin": 1}

# --- draw ---
def jfont(size):
    for p in glob.glob("/usr/share/fonts/**/NotoSansCJK*.ttc",
                       recursive=True):
        try:
            return ImageFont.truetype(p, size)
        except Exception:
            pass
    return ImageFont.load_default()

W, H = 1024, 680
img = Image.new("RGB", (W, H), (16, 22, 28))
d = ImageDraw.Draw(img)
d.text((32, 24), "fix355 銃スキン変更", font=jfont(32),
       fill=(242, 247, 250))
d.text((32, 66), "カスタマイズ画面（銃タブ）右側のスキンパネルで選択。"
       "持った時の3Dモデル＋アイコン色が変わる。性能は不変。",
       font=jfont(17), fill=(159, 180, 192))

icon = Image.open(os.path.join(
    RES, "textures/item/ak47.png")).convert("RGBA")
# Upscale icon 4x for the rows.
icon_big = icon.resize((256, 256), Image.NEAREST)


def skinned_icon(sid):
    """Pattern-clipped icon: skin atlas tiled, shaded by the
    icon's own luminance (schematic of the in-game look)."""
    if sid == "default":
        return icon_big
    atlas = Image.open(os.path.join(
        RES, f"textures/item/skin/{sid}.png")).convert("RGB")
    tile = atlas.resize((128, 128), Image.NEAREST)
    pat = Image.new("RGB", (256, 256))
    for yy in range(2):
        for xx in range(2):
            pat.paste(tile, (xx * 128, yy * 128))
    out = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    ip, pp, op = icon_big.load(), pat.load(), out.load()
    for y in range(256):
        for x in range(256):
            r, g, b, a = ip[x, y]
            if a < 40:
                continue
            lum = (0.35 + 0.65 * (0.299 * r + 0.587 * g
                                  + 0.114 * b) / 160.0)
            pr, pg, pb = pp[x, y]
            op[x, y] = (min(255, int(pr * lum)),
                        min(255, int(pg * lum)),
                        min(255, int(pb * lum)), a)
    return out


y = 108
for sid, label in SKINS:
    # atlas swatch
    if sid == "default":
        d.rectangle([32, y, 32 + 64, y + 64], fill=(58, 65, 73),
                    outline=(138, 165, 178))
    else:
        atlas = Image.open(os.path.join(
            RES, f"textures/item/skin/{sid}.png")).convert("RGB")
        img.paste(atlas.resize((64, 64), Image.NEAREST), (32, y))
        d.rectangle([32, y, 32 + 64, y + 64],
                    outline=(138, 165, 178))
    gun = skinned_icon(sid).resize((192, 192), Image.NEAREST)
    # Crop to the gun's bounding box for a tighter row.
    bbox = gun.getbbox()
    if bbox:
        gun = gun.crop(bbox)
    img.paste(gun, (130, y - 6), gun)
    d.text((420, y + 18), label, font=jfont(22),
           fill=(242, 247, 250))
    y += 76

# Customize panel mock (right).
px, py = 700, 108
d.rectangle([px, py, px + 280, py + 224], fill=(26, 33, 40),
            outline=(53, 80, 94), width=2)
d.text((px + 16, py + 10), "スキン", font=jfont(20),
       fill=(242, 247, 250))
d.text((px + 280 - 16 - 110, py + 12), "迷彩グリーン",
       font=jfont(17), fill=(159, 180, 192))
swatches = [(58, 65, 73), (74, 93, 58), (194, 160, 107),
            (221, 229, 234), (242, 139, 180), (217, 166, 46),
            (20, 24, 31)]
for i, c in enumerate(swatches):
    cx = px + 20 + (i % 4) * 64
    cy = py + 52 + (i // 4) * 64
    d.rectangle([cx, cy, cx + 52, cy + 52], fill=c,
                outline=(53, 182, 242) if i == 1
                else (138, 165, 178), width=3 if i == 1 else 1)
d.text((px + 16, py + 190), "クリックで変更（即プレビュー）",
       font=jfont(16), fill=(159, 180, 192))
d.text((700, 360), "・全67種の銃に対応（光剣除く）",
       font=jfont(17), fill=(200, 214, 224))
d.text((700, 392), "・スキンは銃ごとにNBT保存",
       font=jfont(17), fill=(200, 214, 224))
d.text((700, 424), "・ツールチップにスキン名表示",
       font=jfont(17), fill=(200, 214, 224))
d.text((700, 456), "・シノン未開放では変更不可",
       font=jfont(17), fill=(200, 214, 224))
d.text((32, H - 40), "※模式図。実機の見た目は要テストプレイ確認",
       font=jfont(15), fill=(120, 138, 150))

out = os.path.join(ROOT, "preview_fix355_gun_skins.png")
img.save(out)
print(out)
