#!/usr/bin/env python3
"""fix343 preview: sheath removed (fix341 reverted, 「やっぱ鞘なし」).

Asserts the wiring is gone (no SheathLayer registration in
ClientSetup, no event subscriber / hand-hide / sheath texture path
in SheathLayer.java, katana icon predicate untouched) and draws
preview_fix343_no_sheath.png: sprinting player, sword stays in hand,
no sheath on back / waist.
"""
import os

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

layer = open(os.path.join(
    ROOT, "src/main/java/com/example/saomod/client/SheathLayer.java"),
    encoding="utf-8").read()
setup = open(os.path.join(
    ROOT, "src/main/java/com/example/saomod/client/ClientSetup.java"),
    encoding="utf-8").read()
assert "new SheathLayer" not in setup
assert "fix343" in setup and "fix343" in layer
assert "EventBusSubscriber" not in layer
assert "RenderHandEvent" not in layer
assert "textures/item/sheath/" not in layer
assert "extends RenderLayer" not in layer
# fix130 katana sheathed-icon switch is separate and stays.
assert "selectedPredicate" in setup
# Other layers untouched.
assert "new FairyWingLayer(playerRenderer)" in setup
assert "new CoatSkirtLayer(playerRenderer" in setup

W, H = 1180, 560
im = Image.new("RGBA", (W, H), (34, 34, 42, 255))
d = ImageDraw.Draw(im)
d.text((24, 16), "fix343: no sheath (fix341 reverted)",
       fill=(240, 240, 240))
d.text((24, 38), "sprinting: sword / katana stays in hand, "
                 "nothing on back or waist, first-person hand stays visible",
       fill=(180, 185, 200))
d.text((24, 60), "sheath texture ZIP no longer needed - do not upload",
       fill=(240, 200, 120))


def player(cx, top, lean=0):
    skin, shirt, pants = (198, 150, 110), (52, 92, 110), (44, 52, 84)
    d.rectangle([cx - 26 + lean, top, cx + 26 + lean, top + 52], fill=skin)
    d.rectangle([cx - 26 + lean, top, cx + 26 + lean, top + 14],
                fill=(30, 26, 24))
    d.rectangle([cx - 34, top + 54, cx + 34, top + 168], fill=shirt)
    d.rectangle([cx - 58, top + 56, cx - 36, top + 160], fill=shirt)
    d.rectangle([cx + 36, top + 56, cx + 58, top + 160], fill=shirt)
    # sprint legs: one forward, one back
    d.polygon([(cx - 30, top + 170), (cx - 4, top + 170),
               (cx - 44, top + 296), (cx - 66, top + 296)], fill=pants)
    d.polygon([(cx + 4, top + 170), (cx + 30, top + 170),
               (cx + 62, top + 288), (cx + 42, top + 300)], fill=pants)


def sword_in_hand(cx, top, katana=False):
    # blade from the right hand, angled down-back while sprinting
    hx, hy = cx + 47, top + 158
    blade = (210, 215, 225) if not katana else (225, 228, 235)
    d.line([(hx, hy), (hx + 96, hy + 74)], fill=blade, width=7)
    d.line([(hx - 8, hy - 8), (hx + 6, hy + 6)], fill=(60, 44, 30), width=6)
    if not katana:
        d.line([(hx - 2, hy + 12), (hx + 14, hy - 2)],
               fill=(150, 120, 60), width=5)


for cx, label, katana in [(300, "sword sprint: in hand, back empty", False),
                          (700, "katana sprint: in hand, waist empty", True)]:
    player(cx, 130)
    sword_in_hand(cx, 130, katana)
    # empty back / waist marker: small red X where the sheath was
    mx, my = cx, 235 if not katana else 300
    d.line([(mx - 14, my - 14), (mx + 14, my + 14)],
           fill=(235, 110, 110), width=4)
    d.line([(mx - 14, my + 14), (mx + 14, my - 14)],
           fill=(235, 110, 110), width=4)
    d.text((cx - 130, 470), label, fill=(220, 225, 235))

d.text((24, 515), "javac: see report / ZIP: none (fix341 sheath ZIP unnecessary)",
       fill=(190, 205, 190))

out = os.path.join(ROOT, "preview_fix343_no_sheath.png")
im.convert("RGB").save(out)
print("wrote", out)
