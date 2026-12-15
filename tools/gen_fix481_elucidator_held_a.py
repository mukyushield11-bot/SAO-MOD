#!/usr/bin/env python3
"""fix481: Elucidator held texture/model matched to new 48x48 art (plan A).

User picked A from preview_elucidator_held_match.png: same in-hand
length and grip as before, new pixel art unmodified.

- Held texture: the 48x48 icon art nearest-upscaled x20 to 960x960
  (uniform pixels, no redraw), replacing elucidator_held.png.
- Held model: edge/thickness elements regenerated from the 48x48
  alpha boundary (118 cells) instead of the old silhouette. The
  0.692 scale + grip alignment from the preview is baked into the
  element coordinates (canvas 11.07 of 16 units, offset so the grip
  point coincides with the old art's grip), which is visually
  identical to display scale x0.69 + translation but also keeps
  ground/fixed/gui and the sword-skill glow re-render consistent.
  Display transforms are unchanged. Thickness scales by the same
  factor (z 7.83..8.17 vs old 7.75..8.25).
- Icon (48x48) untouched. Idempotent: deterministic from the icon.

Remote HEAD before this fix is c9c67a0 (user upload on fix480
8ea6338); elucidator_held.json (22e2af2) and elucidator_held.png
(7262526) blobs were verified identical remote vs local before the
first run. The held PNG is binary, so it ships as a user-upload ZIP
(combined with the still-pending fix480/479/476 icon textures);
the model JSON + this script + ABILITIES section are pushed as text.
Until the ZIP is uploaded the new model samples the old 1024 held
texture, so upload before testing.
"""
import hashlib
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
ICON = TEX / "elucidator.png"
HELD = TEX / "elucidator_held.png"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item/elucidator.json"
HELD_MODEL = ROOT / "src/main/resources/assets/saomod/models/item/elucidator_held.json"
OUT = ROOT / "preview_fix481_elucidator_held_a.png"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"

# Measured on the old 1024 held art / new 48 art (preview script).
OLD_DIAG_FRAC = 898.035634 / 1024   # sword diagonal / canvas
GRIP_OLD = (0.400, 0.656)           # grip point, canvas fraction (y down)
GRIP_NEW = (0.198, 0.802)


def md5(p: Path) -> str:
    return hashlib.md5(p.read_bytes()).hexdigest()


def r3(v):
    return round(float(v), 3)


def main():
    icon = Image.open(ICON).convert("RGBA")
    assert icon.size == (48, 48), icon.size
    im = np.array(icon)
    mask = im[:, :, 3] > 128
    assert set(np.unique(im[:, :, 3])) <= {0, 255}
    ys, xs = np.where(mask)
    icon_diag = float(np.hypot(xs.max() - xs.min(), ys.max() - ys.min()))
    s = OLD_DIAG_FRAC / (icon_diag / 48)
    assert 0.68 < s < 0.70, s
    canvas = 16 * s
    x0 = GRIP_OLD[0] * 16 - GRIP_NEW[0] * canvas
    y0 = (1 - GRIP_OLD[1]) * 16 - (1 - GRIP_NEW[1]) * canvas  # bottom
    cell = canvas / 48
    print(f"scale={s:.4f} canvas={canvas:.3f} offset=({x0:.3f},{y0:.3f}) cell={cell:.4f}")

    # Wiring assertions.
    model = json.loads(MODEL.read_text())
    assert model["textures"]["layer0"] == "saomod:item/elucidator"
    assert model["overrides"][0]["model"] == "saomod:item/elucidator_held"
    old = json.loads(HELD_MODEL.read_text())
    assert old["textures"]["all"] == "saomod:item/elucidator_held"
    display = old["display"]  # unchanged

    # Held texture: 48 art x20 nearest, no redraw.
    held_new = icon.resize((960, 960), Image.NEAREST)
    held_new.save(HELD)
    shipped = Image.open(HELD).convert("RGBA")
    assert shipped.size == (960, 960)
    assert np.array_equal(np.array(shipped), np.array(held_new))
    # Downscaling the shipped texture by 20 must return the icon exactly.
    assert np.array_equal(
        np.array(shipped.resize((48, 48), Image.NEAREST)), im)
    print(f"held {HELD.name} 960x960 md5={md5(HELD)} icon unchanged md5={md5(ICON)}")

    # Model: 2 full faces + boundary-cell edge cubes (exposed sides only).
    pad = np.pad(mask, 1)
    boundary = mask & (~pad[:-2, 1:-1] | ~pad[2:, 1:-1]
                       | ~pad[1:-1, :-2] | ~pad[1:-1, 2:])
    n_boundary = int(boundary.sum())
    assert n_boundary == 118, n_boundary

    elements = [
        {"from": [r3(x0), r3(y0), r3(8 + 0.28 * s)],
         "to": [r3(x0 + canvas), r3(y0 + canvas), r3(8 + 0.32 * s)],
         "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#all"}}},
        {"from": [r3(x0), r3(y0), r3(8 - 0.32 * s)],
         "to": [r3(x0 + canvas), r3(y0 + canvas), r3(8 - 0.28 * s)],
         "faces": {"north": {"uv": [16, 0, 0, 16], "texture": "#all"}}},
    ]
    z_lo, z_hi = r3(8 - 0.25 * s), r3(8 + 0.25 * s)
    for cy in range(48):
        for cx in range(48):
            if not boundary[cy, cx]:
                continue
            u_c = (cx + 0.5) / 48 * 16
            v_c = (cy + 0.5) / 48 * 16
            uv = [round(u_c - 0.03, 4), round(v_c - 0.03, 4),
                  round(u_c + 0.03, 4), round(v_c + 0.03, 4)]
            faces = {}
            if cx == 0 or not mask[cy, cx - 1]:
                faces["west"] = {"uv": uv, "texture": "#all"}
            if cx == 47 or not mask[cy, cx + 1]:
                faces["east"] = {"uv": uv, "texture": "#all"}
            if cy == 0 or not mask[cy - 1, cx]:
                faces["up"] = {"uv": uv, "texture": "#all"}
            if cy == 47 or not mask[cy + 1, cx]:
                faces["down"] = {"uv": uv, "texture": "#all"}
            assert faces
            ex = x0 + cx * cell
            ey = y0 + (47 - cy) * cell
            elements.append({
                "from": [r3(ex), r3(ey), z_lo],
                "to": [r3(ex + cell), r3(ey + cell), z_hi],
                "faces": faces,
            })
    assert len(elements) == 2 + n_boundary

    new_model = {"textures": old["textures"], "elements": elements,
                 "display": display}
    HELD_MODEL.write_text(json.dumps(new_model, indent=2) + "\n")

    # Verify packaged model: bounds, grip/length in model space.
    m = json.loads(HELD_MODEL.read_text())
    assert m["display"] == display and len(m["elements"]) == 120
    for e in m["elements"]:
        assert all(-16 <= v <= 32 for v in e["from"] + e["to"])
        assert all(e["from"][i] < e["to"][i] for i in range(3))
    grip_model = (x0 + GRIP_NEW[0] * canvas, y0 + (1 - GRIP_NEW[1]) * canvas)
    assert abs(grip_model[0] - GRIP_OLD[0] * 16) < 1e-9
    assert abs(grip_model[1] - (1 - GRIP_OLD[1]) * 16) < 1e-9
    length_model = icon_diag / 48 * canvas
    assert abs(length_model - OLD_DIAG_FRAC * 16) < 1e-9
    print(f"model elements={len(elements)} grip={grip_model} "
          f"sword length={length_model:.3f} units (old {OLD_DIAG_FRAC * 16:.3f})")

    # Preview from packaged files.
    W, H = 1440, 900
    img = Image.new("RGBA", (W, H), (24, 27, 34, 255))
    d = ImageDraw.Draw(img)
    title = ImageFont.truetype(FONTB, 42)
    font = ImageFont.truetype(FONT, 26)
    fontb = ImageFont.truetype(FONTB, 30)
    d.text((56, 40), "fix481 エリュシデータ 持った時A案（新テクスチャ合わせ）",
           font=title, fill=(245, 245, 245))
    d.text((56, 100), "48ドットそのまま960×960・厚みは新輪郭118セルで再生成・長さと握りは現行維持。",
           font=font, fill=(190, 200, 212))

    def checker(x, y, s_, cell_=24):
        for yy in range(y, y + s_, cell_):
            for xx in range(x, x + s_, cell_):
                c = (58, 62, 72) if ((xx - x) // cell_ + (yy - y) // cell_) % 2 else (40, 44, 54)
                d.rectangle([xx, yy, min(xx + cell_, x + s_) - 1,
                             min(yy + cell_, y + s_) - 1], fill=c)

    # Left: model-space front view (16-unit canvas, art placed by offset).
    P, px, py = 560, 90, 170
    checker(px, py, P)
    d.rectangle([px, py, px + P, py + P], outline=(120, 130, 145), width=2)
    art_px = int(round(canvas / 16 * P))
    ax = px + int(round(x0 / 16 * P))
    ay = py + P - int(round((y0 + canvas) / 16 * P))
    sil = Image.new("RGBA", (art_px, art_px), (0, 0, 0, 0))
    sa = np.zeros((art_px, art_px, 4), dtype=np.uint8)
    alpha = np.array(icon.resize((art_px, art_px), Image.NEAREST))[:, :, 3] > 128
    sa[alpha] = (26, 28, 36, 255)
    sil = Image.fromarray(sa)
    for k in range(8, 0, -1):
        img.alpha_composite(sil, (ax + k, ay + k // 2))
    img.alpha_composite(icon.resize((art_px, art_px), Image.NEAREST), (ax, ay))
    gx = px + GRIP_OLD[0] * P
    gy = py + GRIP_OLD[1] * P
    d.ellipse([gx - 13, gy - 13, gx + 13, gy + 13], outline=(120, 255, 160), width=4)
    d.text((px + P // 2, py + P + 16), "モデル正面（○＝握り、現行と同じ位置）",
           font=fontb, fill=(255, 214, 110), anchor="ma")

    # Right: shipped held texture full frame + facts.
    checker(790, 170, 480)
    img.alpha_composite(shipped.resize((480, 480), Image.NEAREST), (790, 170))
    d.rectangle([790, 170, 1270, 650], outline=(255, 196, 64), width=4)
    d.text((1030, 668), "持った時テクスチャ 960×960（48ドット×20）",
           font=fontb, fill=(240, 240, 240), anchor="ma")
    d.text((790, 716), f"要素120（面2＋縁118）／表示倍率・回転は不変",
           font=font, fill=(190, 200, 212))
    d.text((790, 756), "ZIPを上げるまでは旧テクスチャ描画（先に上げてね）",
           font=font, fill=(255, 170, 170))

    img.convert("RGB").save(OUT)
    print(OUT, md5(OUT))


if __name__ == "__main__":
    main()
