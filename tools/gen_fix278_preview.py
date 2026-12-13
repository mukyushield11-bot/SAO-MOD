#!/usr/bin/env python3
"""fix278 preview: リバーカワウソ from the supplied sheet as-is.

Asserts the PNG in the tree is pixel-identical to the supplied JPEG
(format transcode only, no repaint/recolour/resize/added eyes) and
that the entity/egg/renderer wiring exists. Preview panels are
crops of the supplied pixels only.
"""
import hashlib
import pathlib

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = pathlib.Path(
    "/home/hatch/workspace/user/media_library/image/"
    "Gemini_Generated_Image_pxvo35pxvo35pxvo.jpeg")
PNG = ROOT / ("src/main/resources/assets/saomod/textures/entity/"
              "river_otter.png")

sheet = Image.open(SRC).convert("RGB")
png = Image.open(PNG).convert("RGB")
assert sheet.size == (1024, 1024) == png.size
assert np.array_equal(np.asarray(sheet), np.asarray(png)), \
    "texture pixels differ from supplied image"

for rel, needle in [
    ("src/main/java/com/example/saomod/entity/FieldMobEntity.java",
     'RIVER_OTTER("river_otter")'),
    ("src/main/java/com/example/saomod/ModEntities.java",
     "RIVER_OTTER = registerFieldMob"),
    ("src/main/java/com/example/saomod/ModBossItems.java",
     "river_otter_spawn_egg"),
    ("src/main/java/com/example/saomod/client/ClientSetup.java",
     "new RiverOtterRenderer(ctx)"),
    ("src/main/java/com/example/saomod/client/RiverOtterRenderer.java",
     "textures/entity/river_otter.png"),
    ("src/main/resources/assets/saomod/lang/ja_jp.json",
     "リバーカワウソ"),
]:
    assert needle in (ROOT / rel).read_text(), (rel, needle)

W, H = 980, 560
img = Image.new("RGB", (W, H), (32, 34, 44))
d = ImageDraw.Draw(img)
try:
    font = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 22)
    small = ImageFont.truetype(
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 16)
except Exception:
    font = small = ImageFont.load_default()

d.text((24, 16), "fix278 River Otter (supplied sheet as-is)",
       fill=(255, 255, 255), font=font)

# Front: head island crop over chest panel crop.
head = sheet.crop((48, 0, 340, 276)).convert("RGBA")
mask = Image.new("L", head.size, 0)
poly = [(128, 5), (256, 5), (258, 132), (326, 132), (332, 205),
        (302, 256), (236, 260), (228, 272), (158, 272), (150, 260),
        (82, 256), (54, 205), (58, 132), (126, 132)]
ImageDraw.Draw(mask).polygon([(x - 48, y) for x, y in poly], fill=255)
head.putalpha(mask)
head = head.resize((292, 276))
chest = sheet.crop((330, 330, 695, 640)).resize((330, 220))
img.paste(chest, (70, 320))
img.paste(head, (90, 56), head)
d.text((70, 292), "front (head + chest islands)",
       fill=(200, 210, 230), font=small)

# Side: side panel crop + leg strip, tail fur panel.
side = sheet.crop((0, 385, 257, 640)).resize((360, 250))
img.paste(side, (520, 90))
leg = sheet.crop((60, 560, 190, 638)).resize((110, 150))
img.paste(leg, (560, 350))
img.paste(leg, (760, 350))
d.text((520, 62), "side (body + legs islands)",
       fill=(200, 210, 230), font=small)
d.text((520, 512), "spawn egg only / HP36 ATK7 (placeholder)",
       fill=(200, 210, 230), font=small)

out = ROOT / "preview_fix278_river_otter.png"
img.save(out)
print(out, hashlib.md5(out.read_bytes()).hexdigest())
