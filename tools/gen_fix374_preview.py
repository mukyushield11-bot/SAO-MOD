#!/usr/bin/env python3
"""fix374プレビュー生成＋配線assert。冪等。"""
import json
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"

for name, size in [("guilty_thorn_held", 512), ("guilty_thorn", 64)]:
    im = Image.open(TEX / f"{name}.png").convert("RGBA")
    assert im.size == (size, size), (name, im.size)
    alphas = set(im.getchannel("A").getdata())
    assert alphas <= {0, 255}, (name, alphas)
    assert len(set(im.getdata())) > 30, name
    assert im.getchannel("A").getbbox() is not None

# 細身化の確認: fix370版heldはalpha 26146px、新版は大幅に少ない
held = Image.open(TEX / "guilty_thorn_held.png").convert("RGBA")
alpha_px = sum(1 for x in held.getchannel("A").getdata() if x)
assert alpha_px < 18000, alpha_px

for model, tex in [("guilty_thorn", "guilty_thorn"),
                   ("guilty_thorn_held", "guilty_thorn_held")]:
    m = json.loads((MODELS / f"{model}.json").read_text())
    assert m["textures"]["layer0"] == f"saomod:item/{tex}", model

W, H = 900, 640
sheet = Image.new("RGBA", (W, H), (32, 32, 42, 255))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 22)
except OSError:
    font = small = ImageFont.load_default()
d.text((30, 24), "fix374  ギルティソーン細身化", font=font,
       fill=(255, 255, 255))

cells = [("guilty_thorn_held", "持った時 512（細身）", 420),
         ("guilty_thorn", "アイコン 64", 320)]
x = 30
for name, label, s in cells:
    im = Image.open(TEX / f"{name}.png").convert("RGBA")
    im2 = im.resize((s, s), Image.NEAREST if s == 320 else Image.LANCZOS)
    d.rounded_rectangle([x, 90, x + s, 90 + s], 12, fill=(44, 44, 58, 255))
    sheet.alpha_composite(im2, (x, 90))
    d.text((x, 100 + s), label, font=small, fill=(230, 230, 240))
    x += s + 30

notes = [
    "穂先幅・棘・鍔を約半分に、柄も細く（参考画像の細身な感じ）",
    "暗赤＋桃色の斜め縞＋銀の刃縁は維持。十文字槍は変更なし",
    "性能・レシピ・プロトコル変更なし。テクスチャ2枚はZIPアップロードが必要",
]
y = 560
for n in notes:
    d.text((30, y), n, font=small, fill=(200, 205, 220))
    y += 30

out = ROOT / "preview_fix374_guilty_thorn_slim.png"
sheet.convert("RGB").save(out)
print("wrote", out, "alpha_px", alpha_px)
