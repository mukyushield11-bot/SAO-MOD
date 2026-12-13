#!/usr/bin/env python3
"""fix288 preview: Kobold_Pack 4 kinds from the supplied review
images (unmodified crops), with pack stats. Asserts the supplied
textures in the project are byte-identical to the pack ZIP."""
import hashlib
import json
import pathlib
import zipfile

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
PACK = pathlib.Path.home() / "workspace/user/files/Kobold_Pack.zip"

KINDS = [
    ("mk_knight_ed7c354b83", "コボルト・ウォリアー", "HP45/攻7 (ボス部屋)"),
    ("mk_knight_28fe77c1b5", "コボルト・アーチャー", "HP18/攻4 弓"),
    ("mk_knight_dd63623470", "コボルト・ガード", "HP30/攻5 盾"),
    ("mk_knight_e85d5b7a77", "コボルト・チーフ", "HP38/攻7"),
]

with zipfile.ZipFile(PACK) as z:
    for pack_id, _name, _stats in KINDS:
        for suffix in (".png", "_glowmask.png"):
            supplied = z.read(
                f"src/main/resources/assets/saomod/textures/entity/"
                f"{pack_id}{suffix}")
            local = (ROOT / "src/main/resources/assets/saomod/textures"
                     f"/entity/{pack_id}{suffix}").read_bytes()
            assert hashlib.md5(supplied).hexdigest() == \
                hashlib.md5(local).hexdigest(), pack_id + suffix
        geo = json.loads(z.read(
            f"src/main/resources/assets/saomod/geo/{pack_id}.geo.json"))
        bones = geo["minecraft:geometry"][0]["bones"]
        assert len(bones) == 7, pack_id
        local_geo = (ROOT / "src/main/resources/assets/saomod/geo"
                     f"/{pack_id}.geo.json").read_bytes()
        assert local_geo == z.read(
            f"src/main/resources/assets/saomod/geo/{pack_id}.geo.json")

W, H = 1280, 560
img = Image.new("RGB", (W, H), (24, 34, 48))
draw = ImageDraw.Draw(img)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    small = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 22)
except OSError:
    font = small = ImageFont.load_default()
draw.text((32, 24), "fix288 Kobold Pack", fill=(240, 244, 248), font=font)

with zipfile.ZipFile(PACK) as z:
    for i, (pack_id, name, stats) in enumerate(KINDS):
        import io
        review = Image.open(io.BytesIO(
            z.read(f"review/{pack_id}.png"))).convert("RGB")
        # Front view is the left third of the review sheet.
        front = review.crop((0, 0, review.width // 3, review.height))
        front = front.resize((280, 400), Image.NEAREST)
        x = 32 + i * 312
        img.paste(front, (x, 84))
        draw.text((x + 8, 496), name, fill=(255, 255, 255), font=small)
        draw.text((x + 8, 524), stats, fill=(170, 200, 220), font=small)

out = ROOT / "preview_fix288_kobold_pack.png"
img.save(out)
print(out, hashlib.md5(out.read_bytes()).hexdigest())
