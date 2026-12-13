#!/usr/bin/env python3
"""fix179: NerveGear texture from the supplied product image.

Source: ~/workspace/user/media_library/image/image-d4cd186f.png
The background is a uniform dark grey (30,33,38), so the helmet is cut out
by colour distance (threshold kept low: the navy shadow side is only a few
units away from the background), keeping the largest component (drops the
corner logos / captions), filling holes (the black visor), and eroding a
couple of pixels to remove the anti-aliased fringe. The cable below the
connector plug is cut so the icon reads cleanly. Output is a 256x256 icon
(the NVG logo stays legible in the slot); transparent pixels have RGB=0 so
mipmaps cannot bleed background colour.
"""
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy import ndimage

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.expanduser("~/workspace/user/media_library/image/image-d4cd186f.png")
TEX = os.path.join(ROOT, "src/main/resources/assets/saomod/textures/item/nerve_gear.png")
PREVIEW = os.path.join(ROOT, "preview_fix179_nerve_gear.png")
SIZE = 256
PAD = 6


def cutout():
    im = Image.open(SRC).convert("RGB")
    a = np.asarray(im).astype(np.float32)
    bg = np.array([30, 33, 38], dtype=np.float32)
    dist = np.sqrt(((a - bg) ** 2).sum(axis=2))
    mask = dist > 4
    lab, n = ndimage.label(mask)
    sizes = ndimage.sum(mask, lab, range(1, n + 1))
    mask = lab == (np.argmax(sizes) + 1)          # helmet only, no logos/text
    mask = ndimage.binary_fill_holes(mask)        # keep the black visor solid
    mask = ndimage.binary_erosion(mask, iterations=2)  # kill the AA fringe
    mask[1215:, :580] = False                     # cut the cable below the plug
    # slight shadow lift so the dark navy reads on a dark inventory slot
    rgb = np.asarray(im).astype(np.float32) / 255.0
    rgb = np.clip(rgb ** 0.88 * 1.04, 0, 1)
    out = np.zeros((im.height, im.width, 4), dtype=np.uint8)
    out[..., :3] = (rgb * 255).astype(np.uint8)
    out[..., 3] = mask.astype(np.uint8) * 255
    out[~mask] = 0                                # transparent RGB = 0
    ys, xs = np.where(mask)
    crop = Image.fromarray(out, "RGBA").crop(
        (xs.min(), ys.min(), xs.max() + 1, ys.max() + 1))
    return crop


def make_icon(crop):
    icon = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    fit = crop.copy()
    fit.thumbnail((SIZE - 2 * PAD, SIZE - 2 * PAD), Image.LANCZOS)
    icon.alpha_composite(fit, ((SIZE - fit.width) // 2, (SIZE - fit.height) // 2))
    arr = np.asarray(icon).copy()
    arr[arr[..., 3] == 0] = 0
    return Image.fromarray(arr, "RGBA")


def font(sz):
    for p in ("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
              "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"):
        if os.path.exists(p):
            return ImageFont.truetype(p, sz)
    return ImageFont.load_default()


def preview(icon):
    W, H = 1080, 560
    img = Image.new("RGB", (W, H), (16, 20, 28))
    d = ImageDraw.Draw(img)
    d.text((24, 16), "fix179 NerveGear (from supplied image)", fill=(220, 235, 255), font=font(26))
    # large on checker (transparency check)
    big = icon.resize((420, 420), Image.NEAREST)
    for y in range(70, 490, 20):
        for x in range(24, 444, 20):
            if (x // 20 + y // 20) % 2:
                d.rectangle([x, y, x + 19, y + 19], fill=(110, 110, 110))
            else:
                d.rectangle([x, y, x + 19, y + 19], fill=(190, 190, 190))
    img.paste(big, (24, 70), big)
    d.text((24, 500), "256x256 / checker", fill=(170, 190, 210), font=font(20))
    # inventory slot mock, several sizes
    x = 500
    for s, label in ((160, "slot x10"), (96, "slot x6"), (64, "64px"), (32, "32px")):
        d.rectangle([x, 90, x + s + 15, 90 + s + 15], fill=(55, 55, 55), outline=(140, 140, 140), width=3)
        d.rectangle([x + 4, 94, x + s + 11, 94 + s + 11], fill=(139, 139, 139))
        small = icon.resize((s, s), Image.LANCZOS)
        img.paste(small, (x + 8, 98), small)
        d.text((x, 90 + s + 24), label, fill=(170, 190, 210), font=font(18))
        x += s + 48
    d.text((500, 330), "dark navy shell / black visor / NVG logo /", fill=(200, 215, 235), font=font(22))
    d.text((500, 362), "green+blue LEDs kept; cable cut at the plug,", fill=(200, 215, 235), font=font(22))
    d.text((500, 394), "corner logos and captions removed.", fill=(200, 215, 235), font=font(22))
    img.save(PREVIEW)


def main():
    icon = make_icon(cutout())
    os.makedirs(os.path.dirname(TEX), exist_ok=True)
    icon.save(TEX)
    preview(icon)
    arr = np.asarray(icon)
    print("texture", TEX, icon.size, icon.mode)
    print("opaque px", int((arr[..., 3] > 200).sum()),
          "semi px", int(((arr[..., 3] > 0) & (arr[..., 3] <= 200)).sum()),
          "transparent RGB nonzero", int((arr[arr[..., 3] == 0][..., :3] != 0).sum()))
    print("preview", PREVIEW)


if __name__ == "__main__":
    main()
