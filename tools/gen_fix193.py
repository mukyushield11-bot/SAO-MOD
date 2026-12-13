#!/usr/bin/env python3
"""fix193: Lisbeth's anvil texture = vanilla anvil iron gray + light-blue line.

Replaces the dark-steel/pink-trim placeholder. The model is the vanilla
anvil model (parent minecraft:block/anvil), so a mostly-horizontal banded
iron texture reads correctly on every face; the light-blue line sits where
the pink trim was, wrapping the waist.
"""
import hashlib
import random
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/block/lisbeth_anvil.png"
PREVIEW = ROOT / "preview_fix193_lisbeth_anvil.png"

# (row_end_exclusive, base gray) bands, top -> bottom, vanilla anvil palette
BANDS = [
    (4, 154),    # top face highlight
    (12, 125),   # top plate side
    (14, 79),    # seam
    (26, 110),   # upper body
    (27, 63),    # seam above the line
    (31, None),  # light-blue line (special-cased)
    (32, 63),    # seam below the line
    (46, 101),   # waist / lower body
    (48, 74),    # seam
    (56, 116),   # base flare
    (60, 88),
    (64, 56),    # bottom shadow
]
LINE_ROWS = {27: (191, 239, 255), 28: (111, 199, 238),
             29: (111, 199, 238), 30: (61, 159, 214)}


def make_texture() -> Image.Image:
    rng = random.Random(193)
    img = Image.new("RGBA", (64, 64))
    px = img.load()
    band_of = {}
    start = 0
    for end, gray in BANDS:
        for y in range(start, end):
            band_of[y] = gray
        start = end
    for y in range(64):
        for x in range(64):
            if y in LINE_ROWS:
                r, g, b = LINE_ROWS[y]
                n = rng.randint(-6, 6)
                px[x, y] = (r + n, g + n, b + n, 255)
            else:
                gray = band_of[y]
                n = rng.randint(-9, 9)
                if rng.random() < 0.03:  # dark iron blotch
                    n -= rng.randint(14, 26)
                if rng.random() < 0.02:  # bright fleck
                    n += rng.randint(12, 22)
                v = max(0, min(255, gray + n))
                # faint cool tint so it sits with the blue line
                px[x, y] = (v - 2, v, v + 4, 255)
    return img


def anvil_side(tex: Image.Image, w=460, h=380) -> Image.Image:
    """Side silhouette of a vanilla anvil, filled by texture rows."""
    mask = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(mask)
    # coordinates in a 16x16 block space scaled to w,h
    def X(v): return v / 16 * w
    def Y(v): return v / 16 * h
    # top plate with horn (right) and heel (left)
    d.polygon([(X(1), Y(3.2)), (X(11), Y(3.2)), (X(15.6), Y(4.6)),
               (X(11), Y(5.6)), (X(1), Y(5.6))], fill=255)
    # waist
    d.rectangle([X(5), Y(5.6), X(11), Y(10)], fill=255)
    # base flare + foot
    d.polygon([(X(4), Y(10)), (X(12), Y(10)), (X(13.4), Y(13)),
               (X(2.6), Y(13))], fill=255)
    d.rectangle([X(2.6), Y(13), X(13.4), Y(15)], fill=255)
    fill = tex.resize((w, h), Image.NEAREST).convert("RGB")
    out = Image.new("RGB", (w, h), (24, 26, 34))
    out.paste(fill, (0, 0), mask)
    # outline
    edge = ImageDraw.Draw(out)
    edge.polygon([(X(1), Y(3.2)), (X(11), Y(3.2)), (X(15.6), Y(4.6)),
                  (X(11), Y(5.6)), (X(11), Y(10)), (X(12), Y(10)),
                  (X(13.4), Y(13)), (X(13.4), Y(15)), (X(2.6), Y(15)),
                  (X(2.6), Y(13)), (X(4), Y(10)), (X(5), Y(10)),
                  (X(5), Y(5.6)), (X(1), Y(5.6))], outline=(10, 10, 14), width=3)
    return out


def make_preview(tex: Image.Image, old: Image.Image) -> Image.Image:
    W, H = 980, 540
    img = Image.new("RGB", (W, H), (24, 26, 34))
    d = ImageDraw.Draw(img)
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 26)
    small = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc", 19)
    d.text((36, 24), "リズベットの金床 fix193", font=font, fill=(235, 240, 248))
    d.text((36, 62), "普通の金床ベース（鉄グレー）＋水色ライン", font=small, fill=(170, 200, 225))
    img.paste(anvil_side(tex), (36, 120))
    d.text((36, 508), "横から見たイメージ", font=small, fill=(160, 168, 182))
    # texture enlarged
    img.paste(tex.convert("RGB").resize((256, 256), Image.NEAREST), (560, 120))
    d.rectangle([560, 120, 815, 375], outline=(90, 100, 120), width=2)
    d.text((560, 384), "テクスチャ 64×64", font=small, fill=(160, 168, 182))
    # old for comparison
    img.paste(old.convert("RGB").resize((110, 110), Image.NEAREST), (840, 120))
    d.rectangle([840, 120, 949, 229], outline=(90, 100, 120), width=2)
    d.text((840, 238), "旧テクスチャ", font=small, fill=(160, 168, 182))
    img.paste(anvil_side(old, 200, 165), (750, 300))
    d.text((750, 472), "旧：黒＋ピンク", font=small, fill=(160, 168, 182))
    return img


def old_texture() -> Image.Image:
    """The pre-fix193 placeholder (dark steel + pink trim), for comparison."""
    img = Image.new("RGBA", (64, 64), (58, 60, 72, 255))
    d = ImageDraw.Draw(img)
    for y in range(0, 64, 8):
        d.line([(0, y), (64, y)], fill=(44, 46, 56, 255), width=2)
    d.rectangle([0, 0, 63, 10], fill=(120, 126, 142, 255))
    d.rectangle([0, 26, 63, 32], fill=(232, 130, 170, 255))
    d.rectangle([0, 54, 63, 63], fill=(36, 38, 48, 255))
    return img


def main():
    old = old_texture()
    tex = make_texture()
    tex.save(TEX)
    make_preview(tex, old).save(PREVIEW)
    print("texture", TEX, hashlib.md5(TEX.read_bytes()).hexdigest())
    print("preview", PREVIEW)


if __name__ == "__main__":
    main()
