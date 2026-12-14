#!/usr/bin/env python3
"""fix299 preview: ヴァリアブル・シックル blade-only extension.

Draws the actual held-texture crops used by the handle/blade models
(handle crop 130,360-730,870; blade L-crop 630,200-1024,445 +
830,445-1024,870) so the preview shows the real in-game pieces.
Asserts the wiring in code/models. Idempotent.
"""
import json
import math
import pathlib

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
JAVA = ROOT / "src/main/java/com/example/saomod"
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"

throwing = (JAVA / "item/ThrowingWeaponItem.java").read_text()
entity = (JAVA / "entity/ThrownWeaponEntity.java").read_text()
renderer = (JAVA / "client/ThrownWeaponRenderer.java").read_text()
client = (JAVA / "client/ClientSetup.java").read_text()
assert "isVariableSickle" in throwing and "bladeDirection" in throwing
assert "BLADE_OUT_TAG" in throwing and "setBladeOnly(true)" in throwing
assert "DATA_BLADE_ONLY" in entity and "clearBladeOutFlag" in entity
assert "renderSickleBlade" in renderer and "renderChain" in renderer
assert '"variable_sickle_blade", "inventory"' in client
assert '"blade_out"' in client
base = json.loads((MODELS / "variable_sickle.json").read_text())
assert base["overrides"][-1]["model"] == \
    "saomod:item/variable_sickle_handle"
assert base["overrides"][-1]["predicate"] == \
    {"saomod:held": 1, "saomod:blade_out": 1}
blade_model = json.loads((MODELS / "variable_sickle_blade.json").read_text())
assert len(blade_model["elements"]) == 4  # L-crop, south+north x2
handle_model = json.loads(
    (MODELS / "variable_sickle_handle.json").read_text())
assert len(handle_model["elements"]) == 2
held = json.loads((MODELS / "variable_sickle_held.json").read_text())
assert handle_model["display"] == held["display"]  # handle does not jump

tex = Image.open(ROOT / "src/main/resources/assets/saomod/textures/item"
                 / "variable_sickle_held.png").convert("RGBA")
handle_crop = tex.crop((130, 360, 730, 870))
blade_top = tex.crop((630, 200, 1024, 445))
blade_low = tex.crop((830, 445, 1024, 870))
blade = Image.new("RGBA", (394, 670), (0, 0, 0, 0))
blade.alpha_composite(blade_top, (0, 0))
blade.alpha_composite(blade_low, (200, 245))
assert handle_crop.getbbox() and blade.getbbox()

W, H = 1280, 640
img = Image.new("RGB", (W, H), (0x87, 0xB5, 0xD6))
d = ImageDraw.Draw(img)
try:
    jp = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 22)
    jps = ImageFont.truetype(
        "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 16)
except OSError:
    jp = jps = ImageFont.load_default()

# Ground + distant hills
d.rectangle([0, 500, W, H], fill=(0x5A, 0x7A, 0x3A))
d.rectangle([0, 492, W, 500], fill=(0x6E, 0x94, 0x48))
for x, r in [(180, 150), (560, 190), (1020, 170)]:
    d.ellipse([x - r, 500 - r // 2, x + r, 500 + r // 2],
              fill=(0x74, 0x9E, 0x58))

d.rectangle([0, 0, W, 54], fill=(20, 20, 20))
d.text((18, 13), "fix299  ヴァリアブル・シックル：刀身だけ敵に向かって伸びる",
       font=jp, fill=(255, 255, 255))
d.text((18, 64), "柄は手元に残る（柄だけモデル）／刀身の頭部だけが鎖で伸びて貫通→巻き戻る",
       font=jps, fill=(20, 20, 20))

# Player (simple blocky figure) at left, arm extended right.
px, py = 150, 500
d.rectangle([px - 16, py - 150, px + 16, py - 92], fill=(0x3A, 0x6E, 0xA8))
d.rectangle([px - 14, py - 92, px - 2, py], fill=(0x2E, 0x2E, 0x5E))
d.rectangle([px + 2, py - 92, px + 14, py], fill=(0x2E, 0x2E, 0x5E))
d.rectangle([px - 15, py - 182, px + 15, py - 150], fill=(0xD8, 0xA8, 0x78))
d.rectangle([px - 15, py - 182, px + 15, py - 168], fill=(0x4A, 0x32, 0x1E))
hand = (px + 78, py - 128)
d.line([px + 14, py - 140, hand[0], hand[1]], fill=(0x3A, 0x6E, 0xA8),
       width=13)
d.ellipse([hand[0] - 8, hand[1] - 8, hand[0] + 8, hand[1] + 8],
          fill=(0xD8, 0xA8, 0x78))

# Handle/shaft only (real crop; grip point of the crop at the hand).
handle_img = handle_crop.resize((330, 281), Image.LANCZOS)
grip = (94, 220)          # grip inside the scaled crop
paste_at = (hand[0] - grip[0], hand[1] - grip[1])
img.paste(handle_img, paste_at, handle_img)
socket = (paste_at[0] + 313, paste_at[1] + 47)  # shaft top / socket

# Enemy at right.
ex, ey = 1140, 500
d.rectangle([ex - 20, ey - 120, ex + 20, ey - 70], fill=(0x4E, 0x7A, 0x3A))
d.rectangle([ex - 17, ey - 70, ex - 3, ey], fill=(0x3A, 0x3A, 0x6E))
d.rectangle([ex + 3, ey - 70, ex + 17, ey], fill=(0x3A, 0x3A, 0x6E))
d.rectangle([ex - 18, ey - 152, ex + 18, ey - 120], fill=(0x6E, 0x9E, 0x4E))
d.rectangle([ex - 11, ey - 140, ex - 4, ey - 132], fill=(20, 20, 20))
d.rectangle([ex + 4, ey - 140, ex + 11, ey - 132], fill=(20, 20, 20))
d.text((ex - 28, ey - 182), "敵", font=jps, fill=(20, 20, 20))

# Extended blade head near the enemy (real L-crop), joint trailing left.
blade_img = blade.resize((236, 402), Image.LANCZOS)
bx, by = 815, 105
img.paste(blade_img, (bx, by), blade_img)
joint = (bx + 70, by + 125)  # joint inside the scaled blade crop

# Chain: sagging core polyline + alternating link beads.
steps = 26
points = []
for i in range(steps + 1):
    t = i / steps
    points.append((socket[0] + (joint[0] - socket[0]) * t,
                   socket[1] + (joint[1] - socket[1]) * t
                   + math.sin(t * math.pi) * 16))
d.line(points, fill=(38, 38, 46), width=3)
for i in range(1, steps):
    cx, cy = points[i]
    r = 5 if i % 2 == 0 else 3
    d.ellipse([cx - r, cy - r, cx + r, cy + r],
              outline=(52, 52, 64), width=2)

# Motion arrows / labels
d.line([560, 205, 700, 180], fill=(255, 255, 255), width=4)
d.polygon([(700, 180), (678, 168), (682, 192)], fill=(255, 255, 255))
d.text((520, 150), "刀身だけ伸びる", font=jps, fill=(20, 20, 20))
d.text((96, 292), "柄は手元", font=jps, fill=(20, 20, 20))
d.text((18, H - 40),
       "右長押し溜め→離す／照準近くの敵へ伸び貫通3体→鎖で巻き戻り柄に収まる。"
       "アイテムは手から離れない。ZIP不要。",
       font=jps, fill=(255, 255, 255))

out = ROOT / "preview_fix299_variable_sickle.png"
img.save(out)
print(out)
