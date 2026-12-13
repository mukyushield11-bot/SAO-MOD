#!/usr/bin/env python3
"""fix292 preview (implemented): slimes from supplied
SAOMOD-Slimes28-PNG.zip textures as-is, no eyes added.
Asserts: 28 textures byte-identical ZIP vs local tree, and
SlimeMobRenderer contains no eye cubes (tiles 6/9 face cubes)."""
import hashlib, io, pathlib, zipfile
from PIL import Image, ImageDraw, ImageFont
ROOT = pathlib.Path(__file__).resolve().parent.parent
PACK = pathlib.Path.home() / "workspace/user/files/SAOMOD-Slimes28-PNG.zip"
TEXDIR = ROOT / "src/main/resources/assets/saomod/textures/entity"
renderer = (ROOT / "src/main/java/com/example/saomod/client/SlimeMobRenderer.java").read_text()
assert "Eyes:" not in renderer and ", 6));" not in renderer and ", 9));" not in renderer, "eye cubes remain"
assert "no eyes" in renderer
with zipfile.ZipFile(PACK) as z:
    names = sorted(n.split("/")[-1][:-4] for n in z.namelist() if n.endswith(".png"))
    assert len(names) == 28, names
    tex = {}
    for n in names:
        data = z.read(f"assets/saomod/textures/entity/{n}.png")
        local = (TEXDIR / f"{n}.png").read_bytes()
        assert hashlib.md5(data).digest() == hashlib.md5(local).digest(), n
        tex[n] = Image.open(io.BytesIO(data)).convert("RGBA")
# cube plan copied from SlimeMobRenderer.buildCubes (front view, no eyes)
body = [(-8,0,16,2,0),(-7.5,1.5,15,4,1),(-6.5,4,13,4,2),(-5.5,7,11,3,3),(-4,9.25,8,1.5,4)]
cheeks = [(-6.9,2.8,0.9,1.7,7),(6.0,2.8,0.9,1.7,8)]
core = [(-1.5,1.9,3,3,14),(-1.2,2.2,2.4,2.4,10)]
drop = [(-1.8,10.05,3.6,1.9,5),(-1.45,11.3,2.9,1.6,3),(-1.1,12.7,2.2,1.36,5)]
crown = [(-5.2,10.5,10.4,1.1,15),(-5.2,11.6,1.8,3.4,16),(3.4,11.6,1.8,3.4,17),
         (-0.9,11.6,1.8,4.2,20),(-8.35,2.5,0.7,5,21),(7.65,2.5,0.7,5,22)]
def tile_img(t, idx):
    return t.crop(((idx % 16) * 8, (idx // 16) * 8, (idx % 16) * 8 + 8, (idx // 16) * 8 + 8))
def draw_slime(canvas, t, cx, base_y, scale, lord=False):
    cubes = body + cheeks + core + drop + (crown if lord else [])
    for x, y, sx, sy, idx in cubes:
        w, h = max(1, round(sx * scale)), max(1, round(sy * scale))
        im = tile_img(t, idx).resize((w, h), Image.NEAREST)
        canvas.paste(im, (round(cx + x * scale), round(base_y - (y + sy) * scale)), im)
W, H = 1280, 820
img = Image.new("RGB", (W, H), (24, 34, 48)); d = ImageDraw.Draw(img)
try:
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 30)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 17)
except OSError:
    font = small = ImageFont.load_default()
d.text((32, 20), "fix292 スライム28種（供給ZIPそのまま・目なし）", fill=(240,244,248), font=font)
d.text((32, 62), "テクスチャ改変なし（ZIPとバイト一致）／目キューブ削除済み。頬・コア・雫・装飾は従来通り", fill=(180,200,220), font=small)
for i, n in enumerate(names):
    col, row = i % 7, i // 7
    cx, base_y = 95 + col * 175, 255 + row * 160
    draw_slime(img, tex[n], cx, base_y, 6.4, lord=("lord" in n))
    d.text((cx - 62, base_y + 8), n.replace("_slime", ""), fill=(200,215,230), font=small)
img.save(ROOT / "preview_fix292_slime_no_eyes.png")
print("ok fix292 preview, 28 textures byte-identical, no eye cubes")
