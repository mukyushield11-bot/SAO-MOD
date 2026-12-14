#!/usr/bin/env python3
"""fix469: shield first-person "C no C" + vanilla shield back to default.

User picked C from preview_shield_fp_bigger_vanilla.png and then said
"C no C", i.e. one step past plan C.  Preview steps were
idle 1.25 -> A 1.45 -> B 1.65 -> C 1.85 (+0.20/step) and
blocking 1.55 -> A 1.80 -> B 2.05 -> C 2.30 (+0.25/step), so the
next step is idle 2.05 / blocking 2.55.

SAO shields (round 6 + liberator + hero, 30 models): only the
first-person scale changes; blocking stays centred on the crosshair
(translation [-9, 8, -6] from fix461), back-facing FP, third-person
front, gui/ground/fixed, elements, UVs and textures unchanged.

Vanilla minecraft:shield: the Liberator override (fix395) is removed.
assets/minecraft/models/item/shield.json becomes the vanilla 1.20.1
default model (parent builtin/entity, particle dark_oak_planks,
blocking override to item/shield_blocking) with only the FP scale
raised to 2.05, and a new shield_blocking.json carries the vanilla
blocking model with FP scale 2.55, so the default wooden/iron shield
(and banner patterns) render as vanilla in gui, third person and
first person, just bigger in first person.  Vanilla rotations and
translations are kept exactly.  The saomod:held predicate registered
for Items.SHIELD in ClientSetup becomes unused by the model (harmless).
Idempotent: all written values are absolute.
"""
import json
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
MODELS = ROOT / "src/main/resources/assets/saomod/models/item"
MC_MODELS = ROOT / "src/main/resources/assets/minecraft/models/item"
OUT = ROOT / "preview_fix469_shield_cc_vanilla.png"
FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
FONTB = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
VANILLA_ATLAS = Path.home() / "workspace/user/media_library/image/reply-1332313366.png"

IDLE_SCALE = 2.05    # C(1.85) の次段 (+0.20)
BLOCK_SCALE = 2.55   # C(2.30) の次段 (+0.25)
BLOCK_TRANSLATION = [-9, 8, -6]

FILES = []
for m in ("wooden", "stone", "iron", "golden", "diamond", "netherite"):
    for suffix in ("", "_blocking", "_held", "_held_blocking"):
        FILES.append(MODELS / f"{m}_round_shield{suffix}.json")
for name in ("liberator_shield", "otherworld_hero_shield"):
    for suffix in ("", "_held", "_blocking"):
        FILES.append(MODELS / f"{name}{suffix}.json")
assert len(FILES) == 30, len(FILES)

# Vanilla 1.20.1 default shield models, verbatim except FP scale.
VANILLA_SHIELD = {
    "parent": "builtin/entity",
    "gui_light": "front",
    "textures": {"particle": "block/dark_oak_planks"},
    "display": {
        "thirdperson_righthand": {"rotation": [0, 90, 0],
                                  "translation": [10, 6, -4],
                                  "scale": [1, 1, 1]},
        "thirdperson_lefthand": {"rotation": [0, 90, 0],
                                 "translation": [10, 6, 12],
                                 "scale": [1, 1, 1]},
        "firstperson_righthand": {"rotation": [0, 180, 5],
                                  "translation": [-10, 2, -10],
                                  "scale": [IDLE_SCALE] * 3},
        "firstperson_lefthand": {"rotation": [0, 180, 5],
                                 "translation": [10, 0, -10],
                                 "scale": [IDLE_SCALE] * 3},
        "gui": {"rotation": [15, -25, -5], "translation": [2, 3, 0],
                "scale": [0.65, 0.65, 0.65]},
        "fixed": {"rotation": [0, 180, 0],
                  "translation": [-4.5, 4.5, -5],
                  "scale": [0.55, 0.55, 0.55]},
        "ground": {"rotation": [0, 0, 0], "translation": [2, 4, 2],
                   "scale": [0.25, 0.25, 0.25]},
    },
    "overrides": [{"predicate": {"blocking": 1},
                   "model": "item/shield_blocking"}],
}
VANILLA_BLOCKING = {
    "parent": "builtin/entity",
    "gui_light": "front",
    "textures": {"particle": "block/dark_oak_planks"},
    "display": {
        "thirdperson_righthand": {"rotation": [45, 135, 0],
                                  "translation": [3.51, 11, -2],
                                  "scale": [1, 1, 1]},
        "thirdperson_lefthand": {"rotation": [45, 135, 0],
                                 "translation": [13.51, 3, 5],
                                 "scale": [1, 1, 1]},
        "firstperson_righthand": {"rotation": [0, 180, -5],
                                  "translation": [-15, 5, -11],
                                  "scale": [BLOCK_SCALE] * 3},
        "firstperson_lefthand": {"rotation": [0, 180, -5],
                                 "translation": [5, 5, -11],
                                 "scale": [BLOCK_SCALE] * 3},
        "gui": {"rotation": [15, -25, -5], "translation": [2, 3, 0],
                "scale": [0.65, 0.65, 0.65]},
    },
}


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
                assert fp["translation"] == BLOCK_TRANSLATION, (path, hand)
                fp["scale"] = [BLOCK_SCALE] * 3
            else:
                assert fp["translation"] == [0, -1.8, 0], (path, hand, fp)
                fp["scale"] = [IDLE_SCALE] * 3
        path.write_text(json.dumps(model, indent=2) + "\n")

    (MC_MODELS / "shield.json").write_text(
        json.dumps(VANILLA_SHIELD, indent=2) + "\n")
    (MC_MODELS / "shield_blocking.json").write_text(
        json.dumps(VANILLA_BLOCKING, indent=2) + "\n")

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
    for name, want in (("shield.json", VANILLA_SHIELD),
                       ("shield_blocking.json", VANILLA_BLOCKING)):
        text = (MC_MODELS / name).read_text()
        assert "liberator" not in text and "saomod" not in text, name
        assert json.loads(text) == want, name
    print(f"fix469: {len(FILES)} SAO shield models idle(CnoC {IDLE_SCALE}) "
          f"x{idle} blocking(centred {BLOCK_SCALE}) x{block}; "
          f"vanilla shield default restored")

    # ---- preview (mock FP views, relative sizes) ----
    W, H = 1800, 1120
    img = Image.new("RGB", (W, H), (20, 28, 25))

    def font(sz, bold=False):
        return ImageFont.truetype(FONTB if bold else FONT, int(sz))

    d = ImageDraw.Draw(img, "RGBA")
    d.text((28, 16), "盾1人称 fix469: CのC 通常2.05／構え中央2.55＋バニラ盾デフォルト（モック）",
           font=font(32, True), fill=(255, 255, 255))
    d.text((28, 58), "上段=通常持ち（左下）／下段=構え（中央）。SAO盾は裏面表示のまま",
           font=font(23), fill=(210, 225, 218))
    shield = Image.open(ROOT / "src/main/resources/assets/saomod/textures/item/"
                        "otherworld_hero_shield_held_back.png").convert("RGBA")
    shield = shield.crop(shield.getchannel("A").getbbox())

    plans = [("現行", 1.25, 1.55), ("C案", 1.85, 2.30),
             ("CのC 採用", IDLE_SCALE, BLOCK_SCALE)]
    pw, ph = 566, 330
    for i, (label, idle_s, block_s) in enumerate(plans):
        x = 28 + i * 588
        for row, (kind, scale) in enumerate((("通常", idle_s), ("構え", block_s))):
            y = 104 + row * 356
            d = ImageDraw.Draw(img, "RGBA")
            for yy in range(y, y + ph, 28):
                for xx in range(x, x + pw, 28):
                    v = ((xx * 7 + yy * 13) % 5) * 5
                    d.rectangle([xx, yy, xx + 27, yy + 27],
                                fill=(34 + v, 82 + v, 78 + v))
            d.rectangle([x, y + ph - 118, x + pw, y + ph], fill=(124, 28, 34))
            d.rounded_rectangle([x, y, x + pw, y + ph], 10,
                                outline=(255, 255, 255, 120), width=2)
            d.text((x + 14, y + 10), f"{label} {kind} {scale:.2f}",
                   font=font(25, True), fill=(255, 214, 120))
            dist = 1.0 if row == 0 else 0.72 / 1.10
            sh_h = int(190 * scale / 1.25 * dist)
            sh_w = int(sh_h * shield.width / shield.height)
            sh = shield.resize((sh_w, sh_h), Image.LANCZOS)
            if row == 0:
                pos = (x + 18, y + ph - sh_h + 14)
            else:
                pos = (x + pw // 2 - sh_w // 2, y + ph // 2 - sh_h // 2 + 12)
            img.paste(sh, pos, sh)
            d = ImageDraw.Draw(img, "RGBA")
            cx, cy = x + pw // 2, y + ph // 2
            d.line([cx - 15, cy, cx + 15, cy], fill=(255, 255, 255), width=3)
            d.line([cx, cy - 15, cx, cy + 15], fill=(255, 255, 255), width=3)

    y = 828
    d = ImageDraw.Draw(img, "RGBA")
    d.rounded_rectangle([28, y, W - 28, H - 24], 10,
                        fill=(34, 42, 39), outline=(255, 255, 255, 110), width=2)
    d.text((48, y + 16), "マイクラの盾：リベレイター化を外し、デフォルト盾のまま（1人称だけ拡大）",
           font=font(28, True), fill=(255, 214, 120))
    atlas = Image.open(VANILLA_ATLAS).convert("RGBA")
    assert atlas.size == (64, 64), atlas.size
    front = atlas.crop((1, 1, 13, 23)).resize((84, 154), Image.NEAREST)
    back = atlas.crop((14, 1, 26, 23)).resize((84, 154), Image.NEAREST)
    for j, (face, label) in enumerate(((front, "敵側（正面）"), (back, "自分側（裏面）"))):
        fx = 70 + j * 190
        d.rectangle([fx - 10, y + 62, fx + 94, y + 226], fill=(18, 22, 20))
        img.paste(face, (fx, y + 62), face)
        d = ImageDraw.Draw(img, "RGBA")
        d.text((fx - 4, y + 234), label, font=font(20), fill=(235, 240, 238))
    d.text((500, y + 78), "・minecraft:shield はバニラ既定モデル（builtin/entity）に戻す",
           font=font(25), fill=(235, 240, 238))
    d.text((500, y + 120), "・木板＋鉄縁のデフォルト見た目・旗模様もそのまま",
           font=font(25), fill=(235, 240, 238))
    d.text((500, y + 162), f"・1人称だけ通常{IDLE_SCALE}／構え{BLOCK_SCALE}に拡大",
           font=font(25), fill=(235, 240, 238))
    d.text((500, y + 204), "※ 送ってくれた64×64画像は参考表示。実装はバニラ本体を使用",
           font=font(22), fill=(190, 205, 198))
    img.save(OUT)
    print(OUT, img.size)


if __name__ == "__main__":
    main()
