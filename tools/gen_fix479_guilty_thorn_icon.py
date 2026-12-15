#!/usr/bin/env python3
"""fix479: Guilty Thorn inventory icon -> user-supplied 48x48 pixel art.

User picked the recommended plan from preview_guilty_thorn_icon.png:
extract the exact 48x48 grid from the supplied 2048x2048 image
(image-31b78f66.png) by per-cell median, no redraw/resample, and replace
ONLY textures/item/guilty_thorn.png. The held texture
(guilty_thorn_held.png, remote 512x512) and both model JSONs are
untouched; wiring is asserted. Idempotent: re-running produces the
same icon bytes and the same preview md5.

Note: the remote icon before this fix is 64x64 (blob 3758166c...);
the local tree had a stale 16x16 copy, synced from remote HEAD
fix478 (0110ea4) before this script was first run. The PNG is binary,
so it ships as a user-upload ZIP (GitHub connector cannot push binary).
"""
import hashlib
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SRC = Path.home() / "workspace/user/media_library/image/image-31b78f66.png"
ICON = ROOT / "src/main/resources/assets/saomod/textures/item/guilty_thorn.png"
HELD = ROOT / "src/main/resources/assets/saomod/textures/item/guilty_thorn_held.png"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item/guilty_thorn.json"
HELD_MODEL = ROOT / "src/main/resources/assets/saomod/models/item/guilty_thorn_held.json"
OUT = ROOT / "preview_fix479_guilty_thorn_icon.png"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
# Remote HEAD fix478 held texture; must never change in this fix.
HELD_MD5 = "f0fc3d3ced7784957601c530c70b465f"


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
    # Wiring: icon model -> guilty_thorn, held override -> guilty_thorn_held.
    model = json.loads(MODEL.read_text())
    assert model["textures"]["layer0"] == "saomod:item/guilty_thorn"
    assert model["overrides"][0]["model"] == "saomod:item/guilty_thorn_held"
    held_model = json.loads(HELD_MODEL.read_text())
    assert held_model["textures"]["layer0"] == "saomod:item/guilty_thorn_held"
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
    d.text((56, 40), "fix479 ギルティソーン アイコン48×48（おすすめ案）",
           font=title, fill=(245, 245, 245))
    d.text((56, 100), "元絵のドットをそのまま切り出し・改変なし。持った時（512×512）は変更なし。",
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
    d.text((900, 668), "持った時 512×512（変更なし）", font=fontb,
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
