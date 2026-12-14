#!/usr/bin/env python3
"""fix461: shield first-person idle = plan B (scale 1.25),
blocking = centred on screen at plan-D size (scale 1.55).

Preview variants were current 0.95 / A 1.10 / B 1.25 / C 1.40, so the
next step D is 1.55. Blocking translation moves the shield centre to the
crosshair: FP arm anchor is (+-0.56, -0.52, -0.72); ItemTransform mirrors
translation.x for the left hand, so both hands store tx=-9 (= -0.5625
blocks). ty=8 lifts the centre to y=-0.02, tz=-6 pushes it back so the
1.55 scale does not fill more than roughly the screen height.
Third person / GUI / ground / fixed are untouched.
"""
import json
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"
OUT = ROOT / "preview_fix461_shield_b_block_center.png"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"

IDLE_SCALE = 1.25          # B案
BLOCK_SCALE = 1.55         # Dくらい (0.95/1.10/1.25/1.40 の次)
BLOCK_TRANSLATION = [-9, 8, -6]

FILES = [ROOT / "src/main/resources/assets/minecraft/models/item/shield.json"]
for m in ("wooden", "stone", "iron", "golden", "diamond", "netherite"):
    for suffix in ("", "_blocking", "_held", "_held_blocking"):
        FILES.append(MODELS / f"{m}_round_shield{suffix}.json")
for name in ("liberator_shield", "otherworld_hero_shield"):
    for suffix in ("", "_held", "_blocking"):
        FILES.append(MODELS / f"{name}{suffix}.json")
assert len(FILES) == 31, len(FILES)


def is_blocking(path):
    return path.name.endswith("_blocking.json")


def main():
    for path in FILES:
        model = json.loads(path.read_text())
        display = model["display"]
        # 三人称は不変(敵側正面のまま)
        assert display["thirdperson_righthand"]["rotation"] == [0, -90, 0], path
        assert display["thirdperson_lefthand"]["rotation"] == [0, 90, 0], path
        for hand in ("firstperson_righthand", "firstperson_lefthand"):
            fp = display[hand]
            assert fp["rotation"] == [0, 180, 0], (path, hand)  # 裏面正対
            if is_blocking(path):
                fp["translation"] = list(BLOCK_TRANSLATION)
                fp["scale"] = [BLOCK_SCALE] * 3
            else:
                assert fp["translation"] == [0, -1.8, 0], (path, hand, fp)
                fp["scale"] = [IDLE_SCALE] * 3
        path.write_text(json.dumps(model, indent=2) + "\n")

    # 検証
    idle = block = 0
    for path in FILES:
        model = json.loads(path.read_text())
        for hand in ("firstperson_righthand", "firstperson_lefthand"):
            fp = model["display"][hand]
            if is_blocking(path):
                block += 1
                assert fp["scale"] == [BLOCK_SCALE] * 3, (path, hand)
                assert fp["translation"] == BLOCK_TRANSLATION, (path, hand)
                # 中心: anchor x 0.56 + tx/16 = -0.0025, y -0.52 + ty/16 = -0.02
                assert abs(0.56 + fp["translation"][0] / 16) < 0.01
                assert abs(-0.52 + fp["translation"][1] / 16) < 0.03
            else:
                idle += 1
                assert fp["scale"] == [IDLE_SCALE] * 3, (path, hand)
    print(f"fix461: {len(FILES)} shield models, idle(B) x{idle} blocking(D, centred) x{block}")

    # ---- preview (mock FP views, relative sizes) ----
    W, H = 1800, 760
    img = Image.new("RGB", (W, H), (22, 30, 26))
    d = ImageDraw.Draw(img, "RGBA")

    def font(sz, bold=False):
        return ImageFont.truetype(FONTB if bold else FONT, int(sz))

    d.text((28, 16), "盾1人称 fix461: 通常B案1.25／構え中央・Dくらい1.55（モック）",
           font=font(32, True), fill=(255, 255, 255))
    shield = Image.open(ROOT / "src/main/resources/assets/saomod/textures/item/"
                        "otherworld_hero_shield_held_back.png").convert("RGBA")
    shield = shield.crop(shield.getchannel("A").getbbox())

    panels = [("現行 通常 0.95", 0.95, "side"), ("B案 通常 1.25", IDLE_SCALE, "side"),
              ("構え 中央 D 1.55", BLOCK_SCALE, "center")]
    for i, (label, scale, where) in enumerate(panels):
        cx, cy, pw, ph = 28 + i * 594, 76, 574, 620
        for yy in range(cy, cy + ph, 28):
            for xx in range(cx, cx + pw, 28):
                v = ((xx * 7 + yy * 13) % 5) * 5
                d.rectangle([xx, yy, xx + 27, yy + 27], fill=(38 + v, 92 + v, 84 + v))
        d.rectangle([cx, cy + ph - 130, cx + pw, cy + ph], fill=(128, 30, 34))
        d.rounded_rectangle([cx, cy, cx + pw, cy + ph], 10,
                            outline=(255, 255, 255, 110), width=2)
        d.text((cx + 14, cy + 10), label, font=font(26, True),
               fill=(255, 210, 120))
        mx, my = cx + pw // 2, cy + ph // 2
        # shield height proportional to scale (0.95 -> 250px at idle distance;
        # blocking is pushed back tz=-6, so ~0.72/1.10 of that per scale)
        dist = 1.0 if where == "side" else 0.72 / 1.10
        sh_h = int(250 * scale / 0.95 * dist)
        sh_w = int(sh_h * shield.width / shield.height)
        sh = shield.resize((sh_w, sh_h), Image.LANCZOS)
        if where == "side":
            pos = (cx + 26, cy + ph - sh_h + 18)
        else:
            pos = (mx - sh_w // 2, my - sh_h // 2)
        img.paste(sh, pos, sh)
        d = ImageDraw.Draw(img, "RGBA")
        d.line([mx - 14, my, mx + 14, my], fill=(255, 255, 255), width=3)
        d.line([mx, my - 14, mx, my + 14], fill=(255, 255, 255), width=3)
        for j in range(9):
            hx = mx - 9 * 26 + j * 52
            d.rectangle([hx, cy + ph - 52, hx + 48, cy + ph - 4],
                        fill=(20, 20, 20, 150), outline=(255, 255, 255, 160), width=2)
    img.save(OUT)
    print(OUT, img.size)


if __name__ == "__main__":
    main()
