#!/usr/bin/env python3
"""fix391 preview: shield FP idle pose before/after (schematic)."""
import hashlib
import json
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ITEM = ROOT / "src/main/resources/assets/saomod/models/item"
TEX = ROOT / "src/main/resources/assets/saomod/textures/item/liberator_shield_held.png"
OUT = ROOT / "preview_fix391_shield_fp.png"


def font(size):
    for p in ("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
              "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"):
        if Path(p).exists():
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


def check_wiring():
    for name in ("liberator_shield.json", "liberator_shield_held.json"):
        d = json.loads((ITEM / name).read_text(encoding="utf-8"))
        for hand in ("firstperson_righthand", "firstperson_lefthand"):
            e = d["display"][hand]
            assert e["scale"] == [0.72, 0.72, 0.72], (name, hand, e)
            assert e["translation"] == [1.8, -3.8, 0.5], (name, hand, e)
        assert d["display"]["thirdperson_lefthand"]["scale"] == [1.9, 1.9, 1.9]
    b = json.loads((ITEM / "liberator_shield_blocking.json").read_text(encoding="utf-8"))
    assert b["display"]["firstperson_lefthand"]["scale"] == [1.55, 1.55, 1.55]


def screen(draw, x0, label, shield_h, cx, cy):
    w, h = 560, 420
    draw.rectangle([x0, 90, x0 + w, 90 + h * 0.55], fill=(135, 190, 235))
    draw.rectangle([x0, 90 + h * 0.55, x0 + w, 90 + h], fill=(95, 160, 70))
    draw.rectangle([x0, 90, x0 + w, 90 + h], outline=(60, 60, 70), width=3)
    mx, my = x0 + w // 2, 90 + h // 2
    draw.line([mx - 12, my, mx + 12, my], fill=(40, 40, 40), width=3)
    draw.line([mx, my - 12, mx, my + 12], fill=(40, 40, 40), width=3)
    hb_y = 90 + h - 46
    for i in range(9):
        hx = x0 + w // 2 - 180 + i * 40
        draw.rectangle([hx, hb_y, hx + 38, hb_y + 38],
                       fill=(30, 30, 34), outline=(170, 170, 170), width=2)
    draw.text((x0 + 8, 58), label, font=font(19), fill=(255, 255, 255))
    return (x0 + cx, 90 + cy, shield_h)


def paste_shield(canvas, cx, cy, height):
    tex = Image.open(TEX).convert("RGBA")
    tex = tex.crop(tex.getbbox())
    w = max(8, int(height * tex.width / tex.height * 0.42))
    img = tex.resize((w, int(height)), Image.LANCZOS)
    canvas.alpha_composite(img, (int(cx - w / 2), int(cy - height / 2)))


def main():
    check_wiring()
    canvas = Image.new("RGBA", (1220, 600), (24, 26, 34, 255))
    d = ImageDraw.Draw(canvas)
    d.text((30, 16), "fix391 Liberator shield: first-person idle pose",
           font=font(28), fill=(255, 255, 255))
    before = screen(d, 30, "before: scale 1.25, mid-left big plate", 230, 120, 215)
    after = screen(d, 630, "after: scale 0.72, small lower-left",
                   230 * 0.72 / 1.25, 62, 318)
    paste_shield(canvas, *before)
    paste_shield(canvas, *after)
    d = ImageDraw.Draw(canvas)
    d.text((30, 528), "blocking (right-hold) unchanged: raised pose scale 1.55 (fix242)",
           font=font(18), fill=(170, 220, 255))
    d.text((30, 556), "third person / GUI / icon unchanged. Schematic, not in-game.",
           font=font(18), fill=(180, 190, 205))
    canvas.convert("RGB").save(OUT)
    print(OUT.name, hashlib.md5(OUT.read_bytes()).hexdigest())


if __name__ == "__main__":
    main()
