#!/usr/bin/env python3
"""fix170 preview: top-left target HUD before (262x92, opaque) vs
after (0.76x = about 199x70, ~60% alpha panels, opaque shadowed
text) over bright scenery, so translucency/readability can be judged.
Mirrors TargetInfoHud constants."""
from PIL import Image, ImageDraw, ImageFont

FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
SS = 3  # supersample for the HUD overlay


def font(size):
    return ImageFont.truetype(FONT, int(size * SS))


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(4))


def hud(scale, alpha):
    """Render the HUD on a transparent overlay at SS, then shrink."""
    W, H = 262, 92
    img = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(img, "RGBA")
    frame = (225, 79, 216, min(255, alpha + 51))
    frame_dim = (142, 47, 168, min(255, alpha + 17))
    panel = (46, 13, 71, alpha)
    box = (59, 46, 143, alpha)
    box_edge = (110, 92, 255, min(255, alpha + 51))
    text = (246, 233, 255, 255)
    dim = (201, 166, 232, 255)
    cyan = (53, 214, 242, 255)
    green = (92, 242, 138, 255)

    def rect(x, y, w, h, fill=None, outline=None):
        d.rectangle([x * SS, y * SS, (x + w) * SS, (y + h) * SS],
                    fill=fill, outline=outline, width=SS)

    def grad(x, y, w, h, top, bottom):
        for i in range(h * SS):
            d.line([(x * SS, y * SS + i), ((x + w) * SS, y * SS + i)],
                   fill=lerp(top, bottom, i / max(1, h * SS - 1)))

    def txt(s, x, y, size=9, color=text, anchor="la"):
        # shadow, as in game after fix170
        d.text(((x + 0.7) * SS, (y + 0.7) * SS), s, font=font(size),
               fill=(20, 8, 32, 200), anchor=anchor)
        d.text((x * SS, y * SS), s, font=font(size), fill=color,
               anchor=anchor)

    grad(0, 0, W, H, (42, 17, 69, alpha), (20, 8, 38, alpha))
    rect(0, 0, W, H, outline=frame_dim)
    rect(2, 2, W - 4, H - 4, outline=frame)

    # main card
    grad(4, 4, 60, 84, (168, 30, 158, alpha), (58, 13, 84, alpha))
    rect(4, 4, 60, 84, outline=frame)
    txt("UNIT ID:", 34, 8, 9, text, "ma")
    txt("[FBR48151623]", 34, 17, 7.5, text, "ma")
    rect(13, 25, 42, 42, fill=(185, 168, 201, alpha),
         outline=(240, 230, 255, min(255, alpha + 51)))
    rect(15, 27, 38, 38, fill=(58, 20, 84, alpha))
    for yy in range(4):
        for xx in range(4):
            shade = 28 + ((xx * 7 + yy * 13) % 5) * 9
            rect(18 + xx * 8, 30 + yy * 8, 8, 8,
                 fill=(shade, shade // 2, shade + 22, 255))
    txt("黒曜石", 34, 68, 8, text, "ma")

    # middle 3 boxes
    for i, (a, b) in enumerate([("OBJECT", None), ("50", "Lv.3"),
                                ("TOOL", "ダイヤ以上")]):
        y = 4 + i * 29
        rect(68, y, 44, 26, fill=box, outline=box_edge)
        rect(68, y, 12, 3, fill=box_edge)
        if b is None:
            txt(a, 90, y + 9, 9, text, "ma")
        else:
            txt(a, 90, y + 3, 9, dim if i == 2 else text, "ma")
            txt(b, 90, y + 15, 8, text, "ma")

    # right 3 panels
    rows = [("CLASS", "[ OBJECT LEVEL: 3 ]", "[ CLASS: 38 ]",
             "[ AUTHORITY: 38 ]"),
            ("DURABILITY", "50", None, None),
            ("黒曜石", None, "Lv.3 ダイヤ以上ツルハシ ●可", None)]
    for i, (a, b, c, e) in enumerate(rows):
        y = 4 + i * 29
        rect(116, y, 142, 26, fill=panel, outline=frame)
        rect(116, y, 12, 3, fill=frame)
        txt(a, 122, y + 3, 9)
        if b:
            txt(b, 250, y + 3, 8, dim, "ra")
        if c and i == 0:
            txt(c, 122, y + 14, 9)
            txt(e, 250, y + 14, 8, dim, "ra")
        elif c:
            txt(c, 122, y + 14, 8, green)
        if i == 1:
            for sgi in range(16):
                bx = 122 + sgi * 7.8
                rect(bx, y + 16, 6, 5,
                     fill=lerp(frame, cyan, sgi / 15))

    out_w, out_h = int(W * scale * 2), int(H * scale * 2)
    return img.resize((out_w, out_h), Image.LANCZOS)


def scenery(w, h):
    img = Image.new("RGB", (w, h))
    d = ImageDraw.Draw(img)
    for y in range(h):
        t = y / h
        if t < 0.55:  # bright sky
            c = (int(150 + 70 * t), int(200 + 40 * t), 245)
        else:         # grass / sand
            c = (int(120 - 40 * t), int(190 - 60 * t), 90)
        d.line([(0, y), (w, y)], fill=c)
    d.ellipse([w - 130, 18, w - 60, 88], fill=(255, 240, 170))  # sun
    for x in range(0, w, 46):  # blocky ground detail
        d.rectangle([x, h - 46, x + 44, h - 4],
                    outline=(90, 140, 70), width=2)
    return img


PW, PH = 620, 300
img = Image.new("RGB", (PW, PH * 2 + 70), (24, 20, 34))
d = ImageDraw.Draw(img)
title = ImageFont.truetype(FONT, 20)
cap = ImageFont.truetype(FONT, 16)
d.text((16, 12), "fix170 左上ステイシア窓：小さく＋半透明（明るい背景で確認）",
       font=title, fill=(246, 233, 255))

for i, (label, scale, alpha) in enumerate([
        ("変更前 262×92・ほぼ不透明", 1.0, 224),
        ("変更後 約199×70（0.76倍）・パネル約60%透過、文字は不透明＋影",
         0.76, 153)]):
    oy = 48 + i * (PH + 22)
    d.text((16, oy), label, font=cap, fill=(201, 166, 232))
    scene = scenery(PW - 32, PH - 26)
    over = hud(scale, alpha)
    scene.paste(over, (16, 16), over)
    img.paste(scene, (16, oy + 24))

img.save("preview_fix170_target_hud.png")
print("preview_fix170_target_hud.png")
