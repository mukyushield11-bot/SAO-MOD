#!/usr/bin/env python3
"""fix342 preview: Lisbeth anvil forging presentation.

Asserts the wiring (block entity + renderer registration,
3-strike motion, preview-only result slot, no hammer slot) and
draws preview_fix342_lisbeth_anvil_forge.png: item + material
shown on top of the anvil, hammer right-click strikes 1-3
(items slide together), result pops out. Real item textures.
"""
import os

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAVA = os.path.join(ROOT, "src/main/java/com/example/saomod")
TEX = os.path.join(ROOT, "src/main/resources/assets/saomod/textures/item")


def read(*parts):
    with open(os.path.join(JAVA, *parts), encoding="utf-8") as f:
        return f.read()


be = read("block", "LisbethAnvilBlockEntity.java")
block = read("block", "LisbethAnvilBlock.java")
menu = read("menu", "LisbethAnvilMenu.java")
setup = read("client", "ClientSetup.java")
renderer = read("client", "LisbethAnvilRenderer.java")
assert "STRIKE_INTERVAL = 14" in be and "forgeStage++" in be
assert "作成成功" in be and "hurtAndBreak(1" in be
assert "startForging" in block and "HammerItem" in block
assert "emptySlot()" in block and "isShiftKeyDown" in block
assert "Preview only" in menu and "SLOT_HAMMER" not in menu
assert "registerBlockEntityRenderer(ModBlockEntities.LISBETH_ANVIL.get()" in renderer
assert "forgeStage()" in renderer and "ItemDisplayContext.FIXED" in renderer

W, H = 1180, 560
im = Image.new("RGBA", (W, H), (34, 34, 42, 255))
d = ImageDraw.Draw(im)
d.text((24, 16), "fix342 Lisbeth anvil: item + material on top, hammer right-click = 3 strikes",
       fill=(240, 240, 240))
d.text((24, 38), "place by right-click / UI, sneak+right-click retrieves, result pops out",
       fill=(180, 185, 200))


def tex(name, size):
    img = Image.open(os.path.join(TEX, name + ".png")).convert("RGBA")
    return img.resize((size, size), Image.NEAREST)


def anvil(cx, top):
    """Simple side-view anvil silhouette."""
    dark, mid, light = (52, 54, 62), (86, 90, 102), (150, 156, 170)
    d.rectangle([cx - 90, top, cx + 90, top + 26], fill=mid)          # top plate
    d.rectangle([cx - 90, top, cx + 90, top + 6], fill=light)
    d.polygon([(cx + 90, top), (cx + 140, top + 13), (cx + 90, top + 26)],
              fill=mid)                                                # horn
    d.rectangle([cx - 34, top + 26, cx + 34, top + 74], fill=dark)     # waist
    d.rectangle([cx - 64, top + 74, cx + 64, top + 104], fill=mid)     # base
    d.rectangle([cx - 64, top + 74, cx + 64, top + 80], fill=(46, 200, 190))


def panel(cx, label, apart, hammer_angle, sparks, result=False):
    top = 330
    anvil(cx, top)
    if result:
        img = tex("radiant_light", 110)
        im.alpha_composite(img, (cx - 55, top - 150))
        for dx, dy in [(-70, -120), (60, -140), (-40, -180), (40, -90), (0, -200)]:
            d.line([cx + dx, top + dy, cx + dx, top + dy + 14], fill=(255, 230, 120), width=3)
        d.text((cx - 52, top - 196), "SUCCESS!", fill=(255, 220, 120))
    else:
        left = tex("lambent_light", 96)
        right = tex("sa_core", 72)
        im.alpha_composite(left, (cx - apart - 48, top - 104))
        im.alpha_composite(right, (cx + apart - 36, top - 84))
        if sparks:
            for dx, dy in [(-50, -30), (0, -52), (48, -26), (-24, -64), (28, -58)]:
                d.line([cx + dx, top + dy, cx + dx * 1.4, top + dy - 16],
                       fill=(255, 190, 80), width=3)
    if hammer_angle is not None:
        hammer = tex("iron_hammer", 120).rotate(hammer_angle, expand=True,
                                                resample=Image.NEAREST)
        im.alpha_composite(hammer, (cx + 30, top - 210))
    d.text((cx - 70, top + 130), label, fill=(225, 230, 240))


panel(170, "1. placed: shown on anvil", 62, None, False)
panel(460, "2. hammer right-click: strike 1/3", 46, -38, True)
panel(750, "3. strike 2/3 -> 3/3, sliding together", 24, -18, True)
panel(1030, "4. result pops out", 0, None, False, result=True)

out = os.path.join(ROOT, "preview_fix342_lisbeth_anvil_forge.png")
im.save(out)
print(out)
