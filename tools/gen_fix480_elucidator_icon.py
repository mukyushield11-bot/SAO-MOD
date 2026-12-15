#!/usr/bin/env python3
"""fix480: Elucidator inventory icon -> user-supplied 48x48 pixel art.

User picked the recommended plan from preview_elucidator_icon.png:
extract the exact 48x48 grid from the supplied 2048x2048 image
(erishu.webp) by per-cell median, no redraw/resample, and replace
ONLY textures/item/elucidator.png. The held texture
(elucidator_held.png, 1024x1024) and both model JSONs are untouched;
wiring is asserted. Idempotent: re-running produces the same icon
bytes and the same preview md5.

Remote HEAD before this fix is fix479 (482330b); elucidator.png
(blob 9575138a...), elucidator_held.png (7262526e...) and
elucidator.json (e94df148...) were verified identical between the
remote and the local tree before this script was first run. The PNG
is binary, so it ships as a user-upload ZIP (GitHub connector cannot
push binary).
"""
import hashlib
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SRC = Path.home() / "workspace/user/media_library/image/erishu.webp"
ICON = ROOT / "src/main/resources/assets/saomod/textures/item/elucidator.png"
HELD = ROOT / "src/main/resources/assets/saomod/textures/item/elucidator_held.png"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item/elucidator.json"
HELD_MODEL = ROOT / "src/main/resources/assets/saomod/models/item/elucidator_held.json"
OUT = ROOT / "preview_fix480_elucidator_icon.png"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
# Remote HEAD fix479 held texture; must never change in this fix.
HELD_MD5 = "e5bdeb3e693a048d3603fa706577e06b"


def md5(p: Path) -> str:
    return hashlib.md5(p.read_bytes()).hexdigest()


def extract48() -> Image.Image:
    im = np.array(Image.open(SRC).convert("RGBA")).astype(np.int32)
    assert im.shape == (2048, 2048, 4), im.shape
    bounds = [round(k * 2048 / 48) for k in range(49)]
    out = np.zeros((48, 48, 4), dtype=np.uint8)
    for y in range(48):
        for x in range(48):
            cell = im[bounds[y]:bounds[y + 1], bounds[x]:bounds[x + 1]]
            out[y, x] = np.median(cell.reshape(-1, 4), axis=0).astype(np.uint8)
    up = np.array(Image.fromarray(out).resize((2048, 2048), Image.NEAREST)).astype(np.int32)
    opaque = im[:, :, 3] > 128
    close = (np.abs(up[:, :, :3] - im[:, :, :3]).max(axis=2) <= 24) & opaque
    frac = close.sum() / opaque.sum()
    assert frac > 0.97, f"48-grid reconstruction only {frac:.3f}"
    assert (out[:, :, 3] > 128).sum() > 300
    print(f"48x48 extracted, opaque cells={(out[:, :, 3] > 128).sum()}, "
          f"reconstruction match={frac:.4f}")
    return Image.fromarray(out)


def main():
    # Wiring: icon model -> elucidator, held override -> elucidator_held.
    model = json.loads(MODEL.read_text())
    assert model["textures"]["layer0"] == "saomod:item/elucidator"
    assert model["overrides"][0]["model"] == "saomod:item/elucidator_held"
    held_model = json.loads(HELD_MODEL.read_text())
    assert held_model["textures"]["all"] == "saomod:item/elucidator_held"
    assert md5(HELD) == HELD_MD5, "held texture changed; refusing"

    new48 = extract48()
    new48.save(ICON)
    # Packaged-file verification: reload what will ship.
    shipped = Image.open(ICON).convert("RGBA")
    assert shipped.size == (48, 48)
    assert np.array_equal(np.array(shipped), np.array(new48))
    assert md5(HELD) == HELD_MD5
    print(f"icon {ICON.name} 48x48 md5={md5(ICON)} held unchanged md5={md5(HELD)}")

    # Preview from packaged files: slot view + big view + held (unchanged).
    held = Image.open(HELD).convert("RGBA")
    W, H = 1440, 900
    img = Image.new("RGBA", (W, H), (24, 27, 34, 255))
    d = ImageDraw.Draw(img)
    title = ImageFont.truetype(FONTB, 42)
    font = ImageFont.truetype(FONT, 26)
    fontb = ImageFont.truetype(FONTB, 30)
    d.text((56, 40), "fix480 エリュシデータ アイコン48×48（おすすめ案）",
           font=title, fill=(245, 245, 245))
    d.text((56, 100), "元絵のドットをそのまま切り出し・改変なし。持った時（1024×1024）は変更なし。",
           font=font, fill=(190, 200, 212))

    def checker(x, y, s, cell=24):
        for yy in range(y, y + s, cell):
            for xx in range(x, x + s, cell):
                c = (58, 62, 72) if ((xx - x) // cell + (yy - y) // cell) % 2 else (42, 46, 56)
                d.rectangle([xx, yy, min(xx + cell, x + s) - 1, min(yy + cell, y + s) - 1], fill=c)

    checker(90, 170, 480)
    img.alpha_composite(shipped.resize((480, 480), Image.NEAREST), (90, 170))
    d.rectangle([90, 170, 570, 650], outline=(255, 196, 64), width=4)
    d.text((330, 668), "新アイコン 48×48", font=fontb, fill=(255, 214, 110), anchor="ma")

    checker(660, 170, 480)
    img.alpha_composite(held.resize((480, 480), Image.NEAREST), (660, 170))
    d.text((900, 668), "持った時 1024×1024（変更なし）", font=fontb,
           fill=(240, 240, 240), anchor="ma")

    # Slot-size feel (GUI ~3x) at right.
    cx, cy, px = 1300, 410, 144
    s = px + 36
    x0, y0 = cx - s // 2, cy - s // 2
    d.rectangle([x0, y0, x0 + s, y0 + s], fill=(139, 139, 139), outline=(55, 55, 55), width=3)
    d.rectangle([x0 + 5, y0 + 5, x0 + s - 5, y0 + s - 5], fill=(198, 198, 198))
    d.rectangle([x0 + 10, y0 + 10, x0 + s - 10, y0 + s - 10], fill=(139, 139, 139))
    img.alpha_composite(shipped.resize((px, px), Image.NEAREST), (cx - px // 2, cy - px // 2))
    d.text((cx, y0 + s + 16), "スロット表示", font=fontb, fill=(240, 240, 240), anchor="ma")

    img.convert("RGB").save(OUT)
    print(OUT, md5(OUT))


if __name__ == "__main__":
    main()
