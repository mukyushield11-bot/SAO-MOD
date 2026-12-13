#!/usr/bin/env python3
"""fix135: Lisbeth blacksmith UI background texture + preview.

Source: user image image-b995a86f.png (1344x756, no UI frame);
image-ab79de28.png is the layout reference only (banner / slots /
buttons are real UI drawn in code, not baked into the texture).
Texture is downscaled to 1024x576; screens crop the sides via UV
so the 340x224 panel keeps the image aspect.
"""
import os
from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.expanduser(
    "~/workspace/user/media_library/image/image-b995a86f.png")
TEX = os.path.join(ROOT, "src/main/resources/assets/saomod/"
                         "textures/gui/lisbeth_blacksmith.png")
PREVIEW = os.path.join(ROOT, "preview_fix135_lisbeth_ui.png")
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc"

# Panel geometry shared with LisbethUi / menus (gui units).
W, H = 340, 224
CROP_U, CROP_W = 75, 874  # of 1024x576, aspect == W/H


def make_texture():
    img = Image.open(SRC).convert("RGB").resize((1024, 576),
                                                 Image.LANCZOS)
    os.makedirs(os.path.dirname(TEX), exist_ok=True)
    img.save(TEX, optimize=True)
    return img


def panel(d, x, y, w, h, s):
    d.rectangle([x * s, y * s, (x + w) * s, (y + h) * s],
                fill=(10, 20, 32, 165), outline=(120, 140, 150, 200),
                width=s)


def slot(d, x, y, s, frame=None):
    d.rectangle([(x - 1) * s, (y - 1) * s, (x + 17) * s, (y + 17) * s],
                fill=(51, 63, 74, 190), outline=(20, 26, 32, 255),
                width=s)
    if frame:
        d.rectangle([(x - 2) * s, (y - 2) * s, (x + 18) * s,
                     (y + 18) * s], outline=frame, width=s)


def inventory(d, s, font):
    panel(d, 160, 122, 172, 96, s)
    d.text((168 * s, 124 * s), "インベントリ", font=font,
           fill=(191, 239, 230))
    for row in range(3):
        for col in range(9):
            slot(d, 168 + col * 18, 138 + row * 18, s)
    for col in range(9):
        slot(d, 168 + col * 18, 196, s)


def screen(tex, s, title, sub, accent, draw_craft):
    bg = tex.crop((CROP_U, 0, CROP_U + CROP_W, 576)).resize(
        (W * s, H * s), Image.LANCZOS).convert("RGBA")
    bg.alpha_composite(Image.new("RGBA", bg.size, (0, 0, 0, 48)))
    layer = Image.new("RGBA", bg.size, (0,0,0,0))
    d = ImageDraw.Draw(layer, "RGBA")
    # metal frame + corner plates (image2 style)
    d.rectangle([0, 0, W * s - 1, H * s - 1], outline=(58, 65, 72),
                width=3 * s)
    d.rectangle([3 * s, 3 * s, (W - 3) * s, (H - 3) * s],
                outline=accent, width=s)
    for cx, cy in [(0, 0), (W - 16, 0), (0, H - 16), (W - 16, H - 16)]:
        d.rectangle([cx * s, cy * s, (cx + 16) * s, (cy + 16) * s],
                    fill=(90, 98, 106), outline=(40, 46, 52), width=s)
        d.ellipse([(cx + 6) * s, (cy + 6) * s, (cx + 10) * s,
                   (cy + 10) * s], fill=(50, 56, 62))
    # title banner
    font_b = ImageFont.truetype(FONTB, 10 * s)
    font = ImageFont.truetype(FONT, 7 * s)
    d.rectangle([95 * s, 4 * s, 245 * s, 30 * s], fill=(52, 58, 64, 235),
                outline=(140, 150, 158), width=s)
    d.text((170 * s, 7 * s), title, font=font_b, fill=(255, 255, 255),
           anchor="ma")
    d.text((170 * s, 19 * s), sub, font=font, fill=accent, anchor="ma")
    draw_craft(d, s, font)
    inventory(d, s, font)
    bg.alpha_composite(layer)
    return bg


def anvil(d, s, font):
    panel(d, 12, 82, 144, 96, s)
    slot(d, 20, 96, s)
    slot(d, 62, 96, s)
    slot(d, 116, 96, s, frame=(46, 230, 200))
    slot(d, 20, 128, s, frame=(255, 196, 107))
    d.text((42 * s, 100 * s), "+", font=font, fill=(232, 244, 242))
    d.text((84 * s, 100 * s), "=", font=font, fill=(232, 244, 242))
    d.text((44 * s, 132 * s), "ハンマー", font=font,
           fill=(255, 196, 107))
    d.text((20 * s, 154 * s), "素材を2つ入れる", font=font,
           fill=(160, 190, 182))


def furnace(d, s, font):
    panel(d, 12, 82, 148, 96, s)
    slot(d, 20, 96, s, frame=(255, 154, 60))
    slot(d, 20, 128, s, frame=(176, 64, 42))
    for i in range(6):
        slot(d, 94 + (i % 3) * 18, 96 + (i // 3) * 18, s)
    for y, label in [(92, "溶かす"), (116, "全部")]:
        d.rectangle([46 * s, y * s, 88 * s, (y + 18) * s],
                    fill=(110, 110, 110), outline=(0, 0, 0), width=s)
        d.text((67 * s, (y + 4) * s), label, font=font,
               fill=(255, 255, 255), anchor="ma")
    d.text((20 * s, 117 * s), "燃料", font=font, fill=(255, 196, 107))
    d.text((94 * s, 84 * s), "素材", font=font, fill=(232, 244, 242))
    d.text((20 * s, 156 * s), "溶かすアイテムを入れる", font=font,
           fill=(160, 190, 182))


def main():
    tex = make_texture()
    print("texture", tex.size, os.path.getsize(TEX), "bytes")
    s = 3
    top = screen(tex, s, "リズベットの鍛冶屋", "リズベットの金床",
                 (46, 230, 200), anvil)
    bottom = screen(tex, s, "リズベットの鍛冶屋", "リズベットの炉",
                    (255, 154, 60), furnace)
    out = Image.new("RGB", (W * s, H * s * 2 + 12), (24, 24, 28))
    out.paste(top, (0, 0))
    out.paste(bottom, (0, H * s + 12))
    out.save(PREVIEW)
    print("preview", PREVIEW, out.size)


if __name__ == "__main__":
    main()
