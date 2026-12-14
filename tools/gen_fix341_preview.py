#!/usr/bin/env python3
"""fix341 preview: per-weapon sheath textures + sprint carry schematic.

Asserts the wiring (SheathLayer kinds, layer registration, texture
files for every sheathed weapon) and draws preview_fix341_sheath.png:
back-view schematics (single sword / dual crossed / katana waist)
using the real generated sheath textures, plus a texture strip.
"""
import os

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SHEATH = os.path.join(ROOT, "src/main/resources/assets/saomod/textures/item/sheath")

layer = open(os.path.join(
    ROOT, "src/main/java/com/example/saomod/client/SheathLayer.java"),
    encoding="utf-8").read()
setup = open(os.path.join(
    ROOT, "src/main/java/com/example/saomod/client/ClientSetup.java"),
    encoding="utf-8").read()
assert "new SheathLayer(playerRenderer)" in setup
assert "textures/item/sheath/" in layer
assert '"KATANA" ->' in layer and "WAIST" in layer
assert "isSprinting" in layer and "RenderHandEvent" in layer

import importlib.util
spec = importlib.util.spec_from_file_location(
    "gen_sheath", os.path.join(ROOT, "tools/gen_sheath_textures.py"))
gen = importlib.util.module_from_spec(spec)
spec.loader.exec_module(gen)
missing = [i for i in gen.WEAPONS
           if not os.path.exists(os.path.join(SHEATH, i + "_sheath.png"))]
assert not missing, missing
assert len(gen.WEAPONS) == 71, len(gen.WEAPONS)

W, H = 1180, 640
im = Image.new("RGBA", (W, H), (34, 34, 42, 255))
d = ImageDraw.Draw(im)
d.text((24, 16), "fix341 sheath textures: sprint = sword on back / katana saya at waist",
       fill=(240, 240, 240))
d.text((24, 38), "71 weapons, per-weapon texture (icon palette + category shape)",
       fill=(180, 185, 200))


def player(cx, top):
    """Simple back-view player silhouette."""
    skin, shirt, pants = (198, 150, 110), (52, 92, 110), (44, 52, 84)
    d.rectangle([cx - 26, top, cx + 26, top + 52], fill=skin)          # head
    d.rectangle([cx - 26, top, cx + 26, top + 14], fill=(30, 26, 24))  # hair
    d.rectangle([cx - 34, top + 54, cx + 34, top + 168], fill=shirt)   # torso
    d.rectangle([cx - 58, top + 56, cx - 36, top + 160], fill=shirt)   # arms
    d.rectangle([cx + 36, top + 56, cx + 58, top + 160], fill=shirt)
    d.rectangle([cx - 32, top + 170, cx - 3, top + 300], fill=pants)   # legs
    d.rectangle([cx + 3, top + 170, cx + 32, top + 300], fill=pants)


def paste_sheath(name, cx, cy, height, angle, ratio=0.55):
    tex = Image.open(os.path.join(SHEATH, name + "_sheath.png"))
    w = int(height * ratio)
    tex = tex.resize((w, height), Image.LANCZOS)
    tex = tex.rotate(angle, expand=True, resample=Image.BICUBIC)
    im.alpha_composite(tex, (int(cx - tex.width / 2), int(cy - tex.height / 2)))


# 1: single sword on the back (elucidator), hilt over right shoulder
player(180, 90)
paste_sheath("elucidator", 180, 205, 300, -30)
d.text((96, 420), "sword: back diagonal", fill=(220, 220, 220))
# 2: dual wield crossed (elucidator + dark repulser)
player(470, 90)
paste_sheath("dark_repulser", 470, 205, 300, 30)
paste_sheath("elucidator", 470, 205, 300, -30)
d.text((386, 420), "dual: crossed pair", fill=(220, 220, 220))
# 3: katana saya at the left waist
player(760, 90)
paste_sheath("katana", 760, 262, 240, 78, ratio=0.59)
d.text((676, 420), "katana: saya at waist", fill=(220, 220, 220))
# 4: rapier on the back (lambent light)
player(1040, 90)
paste_sheath("lambent_light", 1040, 205, 290, -30, ratio=0.50)
d.text((968, 420), "rapier: back, thin", fill=(220, 220, 220))

# texture strip
strip = ["elucidator", "dark_repulser", "night_sky_sword", "blue_rose_sword",
         "red_rose_sword", "fragrant_olive_sword", "lambent_light",
         "radiant_light", "katana", "muramasa", "masamune", "greatsword",
         "scimitar", "mate_chopper", "diamond_sword", "silvary_eternity"]
d.text((24, 462), "sheath textures (sample of 71):", fill=(180, 185, 200))
for i, name in enumerate(strip):
    tex = Image.open(os.path.join(SHEATH, name + "_sheath.png"))
    im.alpha_composite(tex.resize((64, 64)), (24 + i * 72, 490))
    d.text((24 + i * 72, 560), name[:11], fill=(200, 200, 205))
d.text((24, 596), "first person: hand item hidden while sheathed / "
       "third-person hand hiding = Arc Strike scabbard",
       fill=(150, 155, 170))

out = os.path.join(ROOT, "preview_fix341_sheath.png")
im.save(out)
print("wrote", out)
