#!/usr/bin/env python3
"""fix395 preview: vanilla shield = Liberator design, front stance."""
import json
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SAO = ROOT / "src/main/resources/assets/saomod/models/item"
MC = ROOT / "src/main/resources/assets/minecraft/models/item"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"

base = json.loads((SAO / "liberator_shield.json").read_text())
held = json.loads((SAO / "liberator_shield_held.json").read_text())
blocking = json.loads((SAO / "liberator_shield_blocking.json").read_text())
vanilla = json.loads((MC / "shield.json").read_text())
assert vanilla == base
assert base["textures"]["layer0"] == "saomod:item/liberator_shield"
assert [o["model"] for o in vanilla["overrides"]] == [
    "saomod:item/liberator_shield_held",
    "saomod:item/liberator_shield_blocking"]
for d in (base, held):
    assert d["display"]["firstperson_lefthand"]["translation"] == [0, -3.2, 0]
    assert d["display"]["firstperson_lefthand"]["scale"] == [0.95] * 3
    assert d["display"]["thirdperson_lefthand"]["translation"] == [0, 2.4, 1.2]
assert blocking["display"]["firstperson_lefthand"]["scale"] == [1.45] * 3
assert blocking["display"]["thirdperson_lefthand"]["translation"] == [0, 2.6, 1.4]
client = (ROOT / "src/main/java/com/example/saomod/client/ClientSetup.java").read_text()
assert "ItemProperties.register(Items.SHIELD, held" in client

W, H = 960, 540
img = Image.new("RGB", (W, H), (24, 28, 38))
dr = ImageDraw.Draw(img)
try:
    font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 26)
    small = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 19)
except Exception:
    font = small = ImageFont.load_default()
dr.text((28, 22), "fix395  shield: vanilla = Liberator design, front stance",
        fill=(255, 255, 255), font=font)

shield = Image.open(TEX / "liberator_shield_held.png").convert("RGBA")
icon = Image.open(TEX / "liberator_shield.png").convert("RGBA")
# Schematic player (front view) with shield centred in front.
cx, ground = 250, 470
dr.ellipse([cx - 34, 150, cx + 34, 218], fill=(222, 184, 150))
dr.rectangle([cx - 52, 218, cx + 52, 360], fill=(52, 120, 130))
dr.rectangle([cx - 52, 360, cx - 8, ground], fill=(60, 62, 90))
dr.rectangle([cx + 8, 360, cx + 52, ground], fill=(60, 62, 90))
s = shield.resize((300, 300), Image.LANCZOS)
img.paste(s, (cx - 150, 170), s)
dr.text((cx - 150, 492), "third person: face front, pushed forward",
        fill=(200, 215, 230), font=small)
# First-person schematic: shield centred low, crosshair clear.
x0, y0, x1, y1 = 560, 110, 920, 470
dr.rectangle([x0, y0, x1, y1], outline=(120, 140, 165), width=3)
dr.line([(x0 + x1) // 2 - 14, (y0 + y1) // 2, (x0 + x1) // 2 + 14, (y0 + y1) // 2],
        fill=(255, 255, 255), width=3)
dr.line([(x0 + x1) // 2, (y0 + y1) // 2 - 14, (x0 + x1) // 2, (y0 + y1) // 2 + 14],
        fill=(255, 255, 255), width=3)
s2 = shield.resize((220, 220), Image.LANCZOS)
img.paste(s2, ((x0 + x1) // 2 - 110, y1 - 205), s2)
dr.line([(x0 + x1) // 2 - 14, (y0 + y1) // 2, (x0 + x1) // 2 + 14, (y0 + y1) // 2],
        fill=(255, 255, 255), width=3)
dr.line([(x0 + x1) // 2, (y0 + y1) // 2 - 14, (x0 + x1) // 2, (y0 + y1) // 2 + 14],
        fill=(255, 255, 255), width=3)
dr.text((x0, 492), "first person: centred low, crosshair clear",
        fill=(200, 215, 230), font=small)
# Inventory icon inset.
ic = icon.resize((72, 72), Image.NEAREST)
img.paste(ic, (452, 120), ic)
dr.rectangle([448, 116, 528, 196], outline=(150, 165, 185), width=2)
dr.text((440, 202), "icon", fill=(200, 215, 230), font=small)
out = ROOT / "preview_fix395_shield_front.png"
img.save(out)
print("preview", out)
