#!/usr/bin/env python3
"""fix483: Liberator sword icon + held texture/model from user art (plan A).

User picked A from preview_liberator_icon_held2.png (second supplied
image, ~/workspace/user/media_library/image/image-5967af6d.png,
2048x2048): same in-hand length and grip as before, new art unmodified,
Liberator shield untouched.

- Icon: 64x64 median extraction of the 2048 source (93.1% colour
  reconstruction; the silhouette is a 32 grid with diagonal shading, so
  32x32 would crush the red diagonal cross at 86.2%). Replaces
  liberator_sword.png (also 64x64, model JSON unchanged).
- Held texture: the extracted 64 art nearest-upscaled x16 to 1024x1024
  (uniform pixels, no redraw), replacing liberator_sword_held.png.
- Held model: edge/thickness elements regenerated from the new 64-grid
  alpha boundary (241 cells) instead of the old silhouette. The ~0.666
  scale + grip alignment from the preview is baked into the element
  coordinates (canvas 10.659 of 16 units, offset so the grip point
  coincides with the old art's grip), visually identical to display
  scale x0.666 + translation but also keeping ground/fixed/gui and the
  sword-skill glow re-render consistent. Display transforms unchanged.
  Thickness scales by the same factor (z 7.83..8.17 vs old 7.75..8.25).
- Idempotent: deterministic from the supplied source image.

Remote HEAD before this fix is 6ade7a7 (Radius mane pink fix on user
uploads fdbca7f/22564f4 + fix482 5dcd302); liberator icon/held/model
blobs were verified identical remote vs local before the first run.
Both PNGs are binary, so they ship as a user-upload ZIP; the model
JSON + this script + ABILITIES section are pushed as text. Until the
ZIP is uploaded the new model samples the old held texture (same
1024x1024 size, wrong silhouette), so upload before testing.
"""
import hashlib
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SRC = Path.home() / "workspace/user/media_library/image/image-5967af6d.png"
BASE = ROOT / "src/main/resources/assets/saomod"
ICON = BASE / "textures/item/liberator_sword.png"
HELD = BASE / "textures/item/liberator_sword_held.png"
MODEL = BASE / "models/item/liberator_sword.json"
HELD_MODEL = BASE / "models/item/liberator_sword_held.json"
SHIELD_FILES = [
    BASE / "textures/item/liberator_shield.png",
    BASE / "textures/item/liberator_shield_held.png",
    BASE / "models/item/liberator_shield.json",
    BASE / "models/item/liberator_shield_held.json",
    BASE / "models/item/liberator_shield_blocking.json",
]
OUT = ROOT / "preview_fix483_liberator_icon_held_a.png"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"

# Measured on the old 1024 held art / new 64 art (preview script).
OLD_DIAG_FRAC = 919.3954535454262 / 1024  # sword diagonal / canvas
GRIP_OLD = (0.381, 0.645)                 # grip point, canvas fraction (y down)
GRIP_NEW = (0.155, 0.845)


def md5(p: Path) -> str:
    return hashlib.md5(p.read_bytes()).hexdigest()


def r3(v):
    return round(float(v), 3)


def extract64():
    im = np.array(Image.open(SRC).convert("RGBA")).astype(np.int32)
    assert im.shape == (2048, 2048, 4), im.shape
    s = 2048 // 64
    out = np.median(im.reshape(64, s, 64, s, 4), axis=(1, 3)).astype(np.uint8)
    up = np.repeat(np.repeat(out, s, axis=0), s, axis=1).astype(np.int32)
    opaque = im[:, :, 3] > 128
    close = (np.abs(up[:, :, :3] - im[:, :, :3]).max(axis=2) <= 24) & opaque
    frac = float(close.sum() / opaque.sum())
    alpha_ok = float(((up[:, :, 3] > 128) == opaque).mean())
    assert frac > 0.92 and alpha_ok > 0.999, (frac, alpha_ok)
    assert set(np.unique(out[:, :, 3])) <= {0, 255}
    return Image.fromarray(out), frac


def main():
    shield_before = {p: md5(p) for p in SHIELD_FILES}

    # Wiring assertions.
    model = json.loads(MODEL.read_text())
    assert model["textures"]["layer0"] == "saomod:item/liberator_sword"
    assert model["overrides"][0]["model"] == "saomod:item/liberator_sword_held"
    old = json.loads(HELD_MODEL.read_text())
    assert old["textures"]["all"] == "saomod:item/liberator_sword_held"
    display = old["display"]  # unchanged

    icon, match = extract64()
    im = np.array(icon)
    mask = im[:, :, 3] > 128
    ys, xs = np.where(mask)
    icon_diag = float(np.hypot(xs.max() - xs.min(), ys.max() - ys.min()))
    s = OLD_DIAG_FRAC / (icon_diag / 64)
    assert 0.65 < s < 0.68, s
    canvas = 16 * s
    x0 = GRIP_OLD[0] * 16 - GRIP_NEW[0] * canvas
    y0 = (1 - GRIP_OLD[1]) * 16 - (1 - GRIP_NEW[1]) * canvas  # bottom
    cell = canvas / 64
    print(f"extract64 match={match:.4f} scale={s:.4f} canvas={canvas:.3f} "
          f"offset=({x0:.3f},{y0:.3f}) cell={cell:.4f}")

    # Icon + held texture (64 art x16 nearest, no redraw).
    icon.save(ICON)
    held_new = icon.resize((1024, 1024), Image.NEAREST)
    held_new.save(HELD)
    shipped_icon = Image.open(ICON).convert("RGBA")
    shipped = Image.open(HELD).convert("RGBA")
    assert shipped_icon.size == (64, 64) and shipped.size == (1024, 1024)
    assert np.array_equal(np.array(shipped_icon), im)
    assert np.array_equal(np.array(shipped), np.array(held_new))
    # Downscaling the shipped held texture by 16 returns the icon exactly.
    assert np.array_equal(
        np.array(shipped.resize((64, 64), Image.NEAREST)), im)
    print(f"icon {ICON.name} 64x64 md5={md5(ICON)} "
          f"held {HELD.name} 1024x1024 md5={md5(HELD)}")

    # Model: 2 full faces + boundary-cell edge cubes (exposed sides only).
    pad = np.pad(mask, 1)
    boundary = mask & (~pad[:-2, 1:-1] | ~pad[2:, 1:-1]
                       | ~pad[1:-1, :-2] | ~pad[1:-1, 2:])
    n_boundary = int(boundary.sum())
    assert n_boundary == 241, n_boundary

    elements = [
        {"from": [r3(x0), r3(y0), r3(8 + 0.28 * s)],
         "to": [r3(x0 + canvas), r3(y0 + canvas), r3(8 + 0.32 * s)],
         "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#all"}}},
        {"from": [r3(x0), r3(y0), r3(8 - 0.32 * s)],
         "to": [r3(x0 + canvas), r3(y0 + canvas), r3(8 - 0.28 * s)],
         "faces": {"north": {"uv": [16, 0, 0, 16], "texture": "#all"}}},
    ]
    z_lo, z_hi = r3(8 - 0.25 * s), r3(8 + 0.25 * s)
    for cy in range(64):
        for cx in range(64):
            if not boundary[cy, cx]:
                continue
            u_c = (cx + 0.5) / 64 * 16
            v_c = (cy + 0.5) / 64 * 16
            uv = [round(u_c - 0.03, 4), round(v_c - 0.03, 4),
                  round(u_c + 0.03, 4), round(v_c + 0.03, 4)]
            faces = {}
            if cx == 0 or not mask[cy, cx - 1]:
                faces["west"] = {"uv": uv, "texture": "#all"}
            if cx == 63 or not mask[cy, cx + 1]:
                faces["east"] = {"uv": uv, "texture": "#all"}
            if cy == 0 or not mask[cy - 1, cx]:
                faces["up"] = {"uv": uv, "texture": "#all"}
            if cy == 63 or not mask[cy + 1, cx]:
                faces["down"] = {"uv": uv, "texture": "#all"}
            assert faces
            ex = x0 + cx * cell
            ey = y0 + (63 - cy) * cell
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
    assert m["display"] == display and len(m["elements"]) == 243
    for e in m["elements"]:
        assert all(-16 <= v <= 32 for v in e["from"] + e["to"])
        assert all(e["from"][i] < e["to"][i] for i in range(3))
    grip_model = (x0 + GRIP_NEW[0] * canvas, y0 + (1 - GRIP_NEW[1]) * canvas)
    assert abs(grip_model[0] - GRIP_OLD[0] * 16) < 1e-9
    assert abs(grip_model[1] - (1 - GRIP_OLD[1]) * 16) < 1e-9
    length_model = icon_diag / 64 * canvas
    assert abs(length_model - OLD_DIAG_FRAC * 16) < 1e-9
    assert all(md5(p) == v for p, v in shield_before.items()), "shield untouched"
    print(f"model elements={len(elements)} grip={grip_model} "
          f"sword length={length_model:.3f} units (old {OLD_DIAG_FRAC * 16:.3f})")

    # Preview from packaged files.
    W, H = 1440, 900
    img = Image.new("RGBA", (W, H), (24, 27, 34, 255))
    d = ImageDraw.Draw(img)
    title = ImageFont.truetype(FONTB, 42)
    font = ImageFont.truetype(FONT, 26)
    fontb = ImageFont.truetype(FONTB, 30)
    d.text((56, 40), "fix483 リベレイター アイコン＋持った時A案",
           font=title, fill=(245, 245, 245))
    d.text((56, 100), "64ドットそのまま・持った時は1024×1024・厚みは新輪郭241セルで再生成・長さと握りは現行維持。盾は変更なし。",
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

    # Right: shipped held texture full frame + icon slot + facts.
    checker(790, 170, 480)
    img.alpha_composite(shipped.resize((480, 480), Image.NEAREST), (790, 170))
    d.rectangle([790, 170, 1270, 650], outline=(255, 196, 64), width=4)
    d.text((1030, 668), "持った時テクスチャ 1024×1024（64ドット×16）",
           font=fontb, fill=(240, 240, 240), anchor="ma")
    d.text((790, 716), "要素243（面2＋縁241）／表示は不変／アイコン64×64",
           font=font, fill=(190, 200, 212))
    d.text((790, 756), "ZIPを上げるまでは旧テクスチャ描画（先に上げてね）",
           font=font, fill=(255, 170, 170))

    img.convert("RGB").save(OUT)
    print(OUT, md5(OUT))


if __name__ == "__main__":
    main()
