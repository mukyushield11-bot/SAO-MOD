#!/usr/bin/env python3
"""fix415プレビュー生成＋配線assert。冪等。
素材武器41種を16x16ピクセル絵に描き直し（fix410の64x64・ズレ訂正）。"""
import json
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))
from gen_fix415_material_weapons_16 import KINDS, MATERIALS, item_id

TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"

entries = []
for kind, rng in KINDS:
    for i in rng:
        iid = item_id(MATERIALS[i][0], kind)
        img = Image.open(TEX / f"{iid}.png")
        assert img.size == (16, 16), (iid, img.size)
        alpha = {p[3] for p in img.convert("RGBA").getdata()}
        assert alpha <= {0, 255}, (iid, alpha)  # no anti-aliasing
        bbox = img.getbbox()
        assert bbox is not None and bbox[0] >= 0 and bbox[2] <= 16
        if kind in ("spear", "greatsword", "katana"):
            # butt bottom-left, tip top-right, centred on the anti-diagonal
            assert bbox[0] <= 1 and bbox[1] <= 1, (iid, bbox)
            assert bbox[2] >= 15 and bbox[3] >= 15, (iid, bbox)
        if kind in ("round_shield", "boomerang"):
            mask = img.convert("RGBA").split()[3]
            flipped = mask.transpose(Image.FLIP_LEFT_RIGHT)
            assert list(mask.getdata()) == list(flipped.getdata()), iid
        model = json.loads((MODELS / f"{iid}.json").read_text())
        assert model["textures"]["layer0"] == f"saomod:item/{iid}"
        entries.append((kind, i, iid, img))
assert len(entries) == 41, len(entries)

cell, label_h, header = 138, 22, 118
W, H = 6 * cell + 340, header + 7 * (cell + label_h) + 24
sheet = Image.new("RGB", (W, H), (24, 28, 38))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 34)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 21)
    tiny = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 13)
except OSError:
    font = small = tiny = ImageFont.load_default()

d.text((36, 26), "fix415 素材武器41種 16×16", font=font,
       fill=(255, 220, 130))
d.text((36, 72), "fix410の64×64を16×16ピクセル絵に描き直し・ズレ修正",
       font=small, fill=(200, 208, 225))

for kind, i, iid, img in entries:
    r = [k for k, _ in KINDS].index(kind)
    x, y = 24 + i * cell, header + r * (cell + label_h)
    d.rounded_rectangle([x, y, x + cell - 10, y + cell - 10], 10,
                        fill=(40, 46, 62), outline=(90, 100, 130), width=2)
    shown = img.resize((112, 112), Image.NEAREST)
    sheet.paste(shown, (x + 8, y + 8), shown)
    d.text((x + 2, y + cell - 6), iid, font=tiny, fill=(210, 218, 235))

notes = [
    "・全41種 16×16",
    "・アンチエイリアスなし",
    "・斜め武器は左下〜右上の",
    "　対角線に揃えた",
    "・丸盾／ブーメランは",
    "　左右対称・中央揃え",
    "・細い刃は黒輪郭なし、",
    "　明暗ベベルで表現",
    "・ID・性能・レシピ不変",
    "・プロトコル変更なし",
    "",
    "ZIP必要：テクスチャ41枚",
    "（fix410のZIPより新しい）",
]
for j, line in enumerate(notes):
    d.text((6 * cell + 36, header + 10 + j * 34), line, font=small,
           fill=(200, 208, 225))

sheet.save(ROOT / "preview_fix415_material_weapons_16.png")
print("fix415 preview ok: 41 icons at 16x16")
