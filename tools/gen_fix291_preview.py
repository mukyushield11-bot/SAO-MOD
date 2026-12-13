#!/usr/bin/env python3
"""fix291 preview: mammals 252 (240 new + fix277/279 wolf/boar/rabbit 12).
Asserts supplied textures byte-identical, registration wiring."""
import hashlib, io, json, pathlib, re, zipfile
from PIL import Image, ImageDraw, ImageFont
ROOT = pathlib.Path(__file__).resolve().parent.parent
PACK = pathlib.Path.home() / "workspace/user/files/SAO_MOD_Mammals_252.zip"
with zipfile.ZipFile(PACK) as z:
    manifest = json.loads(z.read("manifest_252.json"))
    assert len(manifest) == 252
    new = manifest[12:]
    assert len(new) == 240
    for x in new:
        eid = re.sub(r"^\d+_", "", x["english_id"])
        supplied = z.read(x["file"])
        local = (ROOT / f"src/main/resources/assets/saomod/textures/entity/{eid}.png").read_bytes()
        assert hashlib.md5(supplied).hexdigest() == hashlib.md5(local).hexdigest(), eid
        assert (ROOT / f"src/main/resources/assets/saomod/models/item/{eid}_spawn_egg.json").exists()
    samples = [new[i] for i in (0, 4, 24, 60, 100, 140, 180, 236)]
    imgs = [(x, Image.open(io.BytesIO(z.read(x["file"]))).convert("RGBA")) for x in samples]
src = (ROOT / "src/main/java/com/example/saomod/entity/MammalMobEntity.java").read_text()
assert src.count('Template.') >= 240 and "enum Kind" in src
for f, needle in [("ModEntities.java", "MAMMALS"), ("ModBossItems.java", "MAMMAL_EGGS"),
                  ("client/ClientSetup.java", "MammalMobRenderer"),
                  ("aincrad/Aincrad.java", "MammalMobEntity")]:
    assert needle in (ROOT / f"src/main/java/com/example/saomod/{f}").read_text(), f
lang = json.loads((ROOT / "src/main/resources/assets/saomod/lang/ja_jp.json").read_text())
for x in new:
    eid = re.sub(r"^\d+_", "", x["english_id"])
    assert lang[f"entity.saomod.{eid}"] == x["name"]
W, H = 1280, 620
img = Image.new("RGB", (W, H), (24, 34, 48)); draw = ImageDraw.Draw(img)
try:
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
except OSError:
    font = small = ImageFont.load_default()
draw.text((32, 22), "fix291 獣・哺乳類 252種 (新規240+狼・猪・兎12)", fill=(240, 244, 248), font=font)
draw.text((32, 64), "63系統×4段階 / 供給毛皮テクスチャそのまま・目追加なし / 四足モデル / 階層プール出現・主は稀少 / スポーンエッグ全種",
          fill=(180, 200, 220), font=small)
for i, (x, tex) in enumerate(imgs):
    cx, cy = 32 + (i % 4) * 312, 110 + (i // 4) * 250
    # fur sheet (opaque 64x48) enlarged as-is
    fur = tex.crop((0, 0, 64, 48)).resize((256, 192), Image.NEAREST)
    img.paste(fur, (cx + 20, cy), fur)
    draw.text((cx, cy + 205), f"{x['floor']}層 {x['name']} ({x['template_kind']})",
              fill=(240, 244, 248), font=small)
img.save(ROOT / "preview_fix291_mammals.png")
print("ok 252 (240 new)")
