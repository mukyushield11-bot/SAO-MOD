#!/usr/bin/env python3
"""fix485: Guilty Thorn held texture/model filled in from icon art (plan A).

User picked A from preview_guilty_thorn_held_fill.png: the existing
48x48 icon art (fix479) is enough, no redraw needed, and the in-hand
length and grip stay as they are.

- Held texture: the 48x48 icon art nearest-upscaled x20 to 960x960
  (uniform pixels, no redraw), replacing guilty_thorn_held.png.
- Held model: the old model was a flat minecraft:item/handheld sprite
  (vanilla-generated thin extrusion, old 512x512 art). It becomes an
  element model like the other unique weapons: 2 full faces plus
  edge/thickness elements regenerated from the 48-grid alpha boundary
  (125 cells, 127 elements, exposed sides only, edge colour sampled
  from each boundary cell; edge cubes span the full face-to-face
  depth so no open seam shows at oblique angles -- Codex review).
  The preview's x1.0231 length-match scale
  and grip alignment are baked into the element coordinates (canvas
  16.370 of 16 units, offset so the grip point coincides with the old
  art's grip; sword axis length 19.534 units, unchanged). Thickness
  follows the unique-weapon element standard scaled alike
  (z 7.672..8.328, total 0.655).
- Display: third/first-person transforms are byte-identical to the
  old model. The old parent (item/handheld -> item/generated) cannot
  be kept -- a generated root makes the baker ignore custom elements
  and regenerate a flat sprite -- so the transforms that parent chain
  supplied (ground/head/fixed) and gui_light=front are written out
  explicitly, keeping every display context semantically unchanged.
  Sword-skill glow re-renders this model, so it follows the new
  silhouette at held size (fix484).
- Icon (48x48) untouched. Idempotent: deterministic from the icon;
  the old-art measurements below are constants measured on the old
  512x512 held art before replacement (preview script), so re-running
  after generation reproduces the same files.

Remote HEAD before this fix is 47f5eca (Radius great tree mesh, on
fix484 8c3c688); guilty_thorn icon/held/model blobs were verified
identical remote vs local before the first run, and ABILITIES_CURRENT
in the push snapshot is the remote blob (8976141) plus the fix485
section only. The held PNG is binary, so it ships as a user-upload
ZIP (bundled with the still-pending fix483 Liberator 2 PNGs, per the
user's "throw it in together later"); the model JSON + this script +
ABILITIES section are pushed as text. Until the ZIP is uploaded the
new model samples the old 512 held texture (wrong silhouette), so
upload before testing. No protocol change.
"""
import hashlib
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
ICON = TEX / "guilty_thorn.png"
HELD = TEX / "guilty_thorn_held.png"
MODEL = ROOT / "src/main/resources/assets/saomod/models/item/guilty_thorn.json"
HELD_MODEL = ROOT / "src/main/resources/assets/saomod/models/item/guilty_thorn_held.json"
OUT = ROOT / "preview_fix485_guilty_thorn_held_a.png"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"

# Measured on the old 512 held art / new 48 art (preview script,
# axis = projection on the sword diagonal, grip = mean of the lowest
# 20% along that axis).
OLD_AXIS_LEN_FRAC = 1.2208640518923985   # sword axis length / canvas
GRIP_OLD = (0.18277036475506359, 0.8153206694536034)  # canvas frac, y down
GRIP_NEW = (0.15625, 0.8298611111111112)
OLD_HELD_MD5 = "f0fc3d3ced7784957601c530c70b465f"     # old 512x512 art

# Transforms the old parent chain (item/handheld -> item/generated,
# vanilla 1.20.1) supplied for the contexts the old model did not
# override; written out so removing the parent changes nothing.
INHERITED_DISPLAY = {
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0],
               "scale": [0.5, 0.5, 0.5]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7],
             "scale": [1, 1, 1]},
    "fixed": {"rotation": [0, 180, 0], "scale": [1, 1, 1]},
}


def md5(p: Path) -> str:
    return hashlib.md5(p.read_bytes()).hexdigest()


def r3(v):
    return round(float(v), 3)


def axis_stats(im: Image.Image):
    a = np.array(im)[:, :, 3] > 128
    ys, xs = np.where(a)
    proj = (xs - ys) / np.sqrt(2)
    lo, hi = proj.min(), proj.max()
    sel = proj < lo + 0.20 * (hi - lo)
    n = im.size[0]
    return (hi - lo) / n, (xs[sel].mean() / n, ys[sel].mean() / n)


def main():
    icon_md5_before = md5(ICON)
    icon = Image.open(ICON).convert("RGBA")
    assert icon.size == (48, 48), icon.size
    im = np.array(icon)
    mask = im[:, :, 3] > 128
    assert set(np.unique(im[:, :, 3])) <= {0, 255}

    # New-art measurements must match the preview constants.
    new_len_frac, grip_new = axis_stats(icon)
    assert abs(grip_new[0] - GRIP_NEW[0]) < 1e-12
    assert abs(grip_new[1] - GRIP_NEW[1]) < 1e-12
    s = OLD_AXIS_LEN_FRAC / new_len_frac  # length-match scale
    assert 1.02 < s < 1.03, s
    canvas = 16 * s
    x0 = GRIP_OLD[0] * 16 - GRIP_NEW[0] * canvas
    y0 = (1 - GRIP_OLD[1]) * 16 - (1 - GRIP_NEW[1]) * canvas  # bottom
    cell = canvas / 48
    print(f"scale={s:.4f} canvas={canvas:.3f} offset=({x0:.3f},{y0:.3f}) "
          f"cell={cell:.4f}")

    # Wiring assertions (accept the old flat model or this script's
    # own output, so the script is idempotent).
    model = json.loads(MODEL.read_text())
    assert model["textures"]["layer0"] == "saomod:item/guilty_thorn"
    assert model["overrides"][0]["model"] == "saomod:item/guilty_thorn_held"
    old = json.loads(HELD_MODEL.read_text())
    if old.get("parent") == "minecraft:item/handheld":
        assert old["textures"]["layer0"] == "saomod:item/guilty_thorn_held"
        assert not old.get("elements")
        display = dict(old["display"])  # TP/FP, kept byte-identical
        display.update(INHERITED_DISPLAY)
    else:
        assert old["textures"]["all"] == "saomod:item/guilty_thorn_held"
        assert len(old["elements"]) == 127
        display = old["display"]
    for ctx in ("thirdperson_righthand", "thirdperson_lefthand",
                "firstperson_righthand", "firstperson_lefthand"):
        assert display[ctx]["scale"] in ([2.0, 2.0, 2.0], [1.6, 1.6, 1.6])

    # Held texture: 48 art x20 nearest, no redraw. Before the first
    # run the shipped file must be the measured old 512 art.
    held_new = icon.resize((960, 960), Image.NEAREST)
    if HELD.exists() and Image.open(HELD).size == (512, 512):
        assert md5(HELD) == OLD_HELD_MD5, md5(HELD)
    held_new.save(HELD)
    shipped = Image.open(HELD).convert("RGBA")
    assert shipped.size == (960, 960)
    assert np.array_equal(np.array(shipped), np.array(held_new))
    # Downscaling the shipped texture by 20 returns the icon exactly.
    assert np.array_equal(
        np.array(shipped.resize((48, 48), Image.NEAREST)), im)
    assert md5(ICON) == icon_md5_before, "icon untouched"
    print(f"held {HELD.name} 960x960 md5={md5(HELD)} "
          f"icon unchanged md5={md5(ICON)}")

    # Model: 2 full faces + boundary-cell edge cubes (exposed sides
    # only), same construction as fix481/fix483.
    pad = np.pad(mask, 1)
    boundary = mask & (~pad[:-2, 1:-1] | ~pad[2:, 1:-1]
                       | ~pad[1:-1, :-2] | ~pad[1:-1, 2:])
    n_boundary = int(boundary.sum())
    assert n_boundary == 125, n_boundary

    elements = [
        {"from": [r3(x0), r3(y0), r3(8 + 0.28 * s)],
         "to": [r3(x0 + canvas), r3(y0 + canvas), r3(8 + 0.32 * s)],
         "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#all"}}},
        {"from": [r3(x0), r3(y0), r3(8 - 0.32 * s)],
         "to": [r3(x0 + canvas), r3(y0 + canvas), r3(8 - 0.28 * s)],
         "faces": {"north": {"uv": [16, 0, 0, 16], "texture": "#all"}}},
    ]
    # Edge cubes reach the face planes (8 -/+ 0.32*s), closing the
    # seam the fix481/fix483 construction leaves open (their edge
    # cubes stop at 8 -/+ 0.25*s); total thickness is unchanged.
    z_lo, z_hi = r3(8 - 0.32 * s), r3(8 + 0.32 * s)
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

    new_model = {
        "gui_light": "front",
        "textures": {"all": "saomod:item/guilty_thorn_held",
                     "particle": "saomod:item/guilty_thorn_held"},
        "elements": elements,
        "display": display,
    }
    HELD_MODEL.write_text(json.dumps(new_model, indent=2) + "\n")

    # Verify packaged model: bounds, grip/length in model space.
    m = json.loads(HELD_MODEL.read_text())
    assert m["display"] == display and len(m["elements"]) == 127
    assert "parent" not in m and m["gui_light"] == "front"
    for e in m["elements"]:
        assert all(-16 <= v <= 32 for v in e["from"] + e["to"])
        assert all(e["from"][i] < e["to"][i] for i in range(3))
    # No open seam: every edge cube spans face plane to face plane.
    assert all(e["from"][2] == z_lo and e["to"][2] == z_hi
               for e in m["elements"][2:])
    grip_model = (x0 + GRIP_NEW[0] * canvas, y0 + (1 - GRIP_NEW[1]) * canvas)
    assert abs(grip_model[0] - GRIP_OLD[0] * 16) < 1e-9
    assert abs(grip_model[1] - (1 - GRIP_OLD[1]) * 16) < 1e-9
    length_model = new_len_frac * canvas
    assert abs(length_model - OLD_AXIS_LEN_FRAC * 16) < 1e-9
    print(f"model elements={len(elements)} grip={grip_model} "
          f"sword axis length={length_model:.3f} units "
          f"(old {OLD_AXIS_LEN_FRAC * 16:.3f}) "
          f"z {r3(8 - 0.32 * s)}..{r3(8 + 0.32 * s)}")

    # Preview from packaged files.
    W, H = 1440, 900
    img = Image.new("RGBA", (W, H), (24, 27, 34, 255))
    d = ImageDraw.Draw(img)
    title = ImageFont.truetype(FONTB, 42)
    font = ImageFont.truetype(FONT, 26)
    fontb = ImageFont.truetype(FONTB, 30)
    d.text((56, 40), "fix485 ギルティソーン 持った時A案（アイコン絵で補完）",
           font=title, fill=(245, 245, 245))
    d.text((56, 100), "48ドットそのまま960×960・厚みは新輪郭125セルで再生成・長さと握りは現行維持。アイコン不変。",
           font=font, fill=(190, 200, 212))

    def checker(x, y, s_, cell_=24):
        for yy in range(y, y + s_, cell_):
            for xx in range(x, x + s_, cell_):
                c = (58, 62, 72) if ((xx - x) // cell_ + (yy - y) // cell_) % 2 else (40, 44, 54)
                d.rectangle([xx, yy, min(xx + cell_, x + s_) - 1,
                             min(yy + cell_, y + s_) - 1], fill=c)

    # Left: model-space front view (16-unit canvas, art placed by offset;
    # the x1.023 canvas slightly overhangs the 16-unit frame).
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

    # Right: shipped held texture full frame + facts.
    checker(790, 170, 480)
    img.alpha_composite(shipped.resize((480, 480), Image.NEAREST), (790, 170))
    d.rectangle([790, 170, 1270, 650], outline=(255, 196, 64), width=4)
    d.text((1030, 668), "持った時テクスチャ 960×960（48ドット×20）",
           font=fontb, fill=(240, 240, 240), anchor="ma")
    d.text((790, 716), "要素127（面2＋縁125）／表示不変",
           font=font, fill=(190, 200, 212))
    d.text((790, 756), "ZIPを上げるまでは旧テクスチャ描画（先に上げてね）",
           font=font, fill=(255, 170, 170))

    img.convert("RGB").save(OUT)
    print(OUT, md5(OUT))


if __name__ == "__main__":
    main()
