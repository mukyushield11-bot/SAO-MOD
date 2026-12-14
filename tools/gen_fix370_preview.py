#!/usr/bin/env python3
"""fix370プレビュー生成＋配線assert。冪等。"""
import json
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"

for name, size in [("guilty_thorn_held", 512), ("guilty_thorn", 64),
                   ("jumonji_yari", 64)]:
    im = Image.open(TEX / f"{name}.png").convert("RGBA")
    assert im.size == (size, size), (name, im.size)
    alphas = set(im.getchannel("A").getdata())
    assert alphas <= {0, 255}, (name, alphas)
    colors = len(set(im.getdata()))
    assert colors > 30, (name, colors)
    assert im.getchannel("A").getbbox() is not None

for model, tex in [("guilty_thorn", "guilty_thorn"),
                   ("guilty_thorn_held", "guilty_thorn_held"),
                   ("jumonji_yari", "jumonji_yari")]:
    m = json.loads((MODELS / f"{model}.json").read_text())
    assert m["textures"]["layer0"] == f"saomod:item/{tex}", model

W, H = 1100, 620
sheet = Image.new("RGBA", (W, H), (32, 32, 42, 255))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 30)
    small = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 22)
except OSError:
    font = small = ImageFont.load_default()
d.text((30, 24), "fix370  ギルティソーン / 十文字槍", font=font, fill=(255, 255, 255))

cells = [("guilty_thorn_held", "ギルティソーン（持った時 512）", 420),
         ("guilty_thorn", "ギルティソーン（アイコン 64）", 200),
         ("jumonji_yari", "十文字槍（64）", 420)]
x = 30
for name, label, s in cells:
    im = Image.open(TEX / f"{name}.png").convert("RGBA")
    im2 = im.resize((s, s), Image.NEAREST if s == 200 else Image.LANCZOS)
    d.rounded_rectangle([x, 90, x + s, 90 + s], 12, fill=(44, 44, 58, 255))
    sheet.alpha_composite(im2, (x, 90))
    d.text((x, 100 + s), label, font=small, fill=(230, 230, 240))
    x += s + 30

notes = [
    "ギルティソーン: 暗赤の長い穂先・両側の棘・銀の刃縁・桃色の斜め縞・装飾的な根元",
    "十文字槍: 中央の笹穂＋両側の横刃・金の金具・黒漆の柄（柄巻き付き）",
    "性能・レシピ・プロトコル変更なし。テクスチャ3枚はZIPアップロードが必要",
]
y = 545
for n in notes:
    d.text((30, y), n, font=small, fill=(200, 205, 220))
    y += 30

out = ROOT / "preview_fix370_spears.png"
sheet.convert("RGB").save(out)
print("wrote", out)
