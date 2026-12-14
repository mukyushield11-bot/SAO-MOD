#!/usr/bin/env python3
"""fix420プレビュー生成＋配線assert。冪等。
供給Material-Update-23.zip（素材武器テクスチャ23枚）無改変統合。
槍6・大鎌6・ブーメラン5・刀6。丸盾/ダガー/大剣は未収録（fix410のまま）。"""
import hashlib
import json
import zipfile
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
J = ROOT / "src/main/java/com/example/saomod"
RES = ROOT / "src/main/resources/assets/saomod"
MATS = ("wooden", "stone", "iron", "golden", "diamond", "netherite")
ROWS = (("spear", "槍", MATS),
        ("scythe", "大鎌", MATS),
        ("boomerang", "ブーメラン", MATS[1:]),
        ("katana", "刀", MATS))


def item_id(mat, kind):
    # 鉄の大鎌だけ既存アイアン・サイズと衝突するため vanilla_ 接頭辞
    return "vanilla_iron_scythe" if (mat, kind) == ("iron", "scythe") \
        else f"{mat}_{kind}"


ids = [item_id(m, k) for k, _, mats in ROWS for m in mats]
assert len(ids) == 23

supplied = zipfile.ZipFile(
    Path.home() / "workspace/user/files/Material-Update-23.zip")
assert sorted(supplied.namelist()) == sorted(
    f"assets/saomod/textures/item/{i}.png" for i in ids)
java = (J / "ModSaopItems.java").read_text()
for name in supplied.namelist():
    local = ROOT / "src/main/resources" / name
    assert hashlib.md5(local.read_bytes()).hexdigest() == \
        hashlib.md5(supplied.read(name)).hexdigest(), name
for i in ids:
    assert f'"{i}"' in java, i
    model = json.loads((RES / f"models/item/{i}.json").read_text())
    assert model["textures"]["layer0"] == f"saomod:item/{i}", i
    assert Image.open(RES / f"textures/item/{i}.png").size == (64, 64), i

W, H = 1280, 920
sheet = Image.new("RGB", (W, H), (28, 30, 40))
d = ImageDraw.Draw(sheet)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    mid = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 22)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 18)
except OSError:
    font = mid = small = ImageFont.load_default()

d.text((36, 26), "fix420 素材武器テクスチャ差し替え（23枚）", font=font,
       fill=(255, 220, 130))
d.text((36, 70), "供給Material-Update-23.zip統合・テクスチャ無改変（md5一致）・64x64",
       font=small, fill=(200, 208, 225))

for row, (kind, ja, mats) in enumerate(ROWS):
    y = 120 + row * 168
    d.text((36, y + 52), ja, font=mid, fill=(235, 238, 245))
    for col, mat in enumerate(mats):
        x = 190 + col * 176
        if kind == "boomerang":
            x += 176  # 木段なし
        bg = Image.new("RGB", (152, 152), (60, 64, 80))
        icon = Image.open(RES / f"textures/item/{item_id(mat, kind)}.png") \
            .resize((144, 144), Image.NEAREST)
        bg.paste(icon, (4, 4), icon)
        sheet.paste(bg, (x, y))

lines = [
    "槍6・大鎌6・ブーメラン5（石〜）・刀6 ＝ 23枚",
    "丸盾・ダガー・大剣（18枚）は未収録、fix410のまま",
    "性能・レシピ・登録は不変、プロトコル変更なし",
]
for i, line in enumerate(lines):
    d.text((36, 796 + i * 38), "・" + line, font=mid,
           fill=(235, 238, 245))

sheet.save(ROOT / "preview_fix420_material_update23.png")
print("preview saved")
