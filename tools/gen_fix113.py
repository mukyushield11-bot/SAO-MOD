"""fix113: sweep_saber icon regenerated from the held texture.

Repo check (blob SHA) showed all 14 unique-item icon/held PNGs already
uploaded and matching local. But sweep_saber.png itself was still the old
sheet icon (chunky green/gold pixel sword, fix92 kept it), unrelated to
the fix92 full-view held artwork. Same icon method as fix91: crop held
bbox, fit into 62x62, centre on 64x64.
"""
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
NAME = "sweep_saber"


def main():
    old = Image.open(TEX / f"{NAME}.png").convert("RGBA")
    held = Image.open(TEX / f"{NAME}_held.png").convert("RGBA")
    cropped = held.crop(held.getchannel("A").getbbox())
    icon = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    fitted = cropped.copy()
    fitted.thumbnail((62, 62), Image.LANCZOS)
    icon.alpha_composite(fitted, ((64 - fitted.width) // 2,
                                  (64 - fitted.height) // 2))
    icon.save(TEX / f"{NAME}.png", optimize=True)
    print("icon", icon.size, "bbox", icon.getchannel("A").getbbox())

    S = 320
    prev = Image.new("RGB", (S * 3, S + 40), (30, 30, 30))
    d = ImageDraw.Draw(prev)
    prev.paste(old.resize((S, S), Image.NEAREST), (0, 40),
               old.resize((S, S), Image.NEAREST))
    prev.paste(icon.resize((S, S), Image.NEAREST), (S, 40),
               icon.resize((S, S), Image.NEAREST))
    h = held.copy()
    h.thumbnail((S, S), Image.LANCZOS)
    prev.paste(h, (S * 2 + (S - h.width) // 2, 40 + (S - h.height) // 2), h)
    for i, label in enumerate(["old icon", "new icon", "held"]):
        d.text((i * S + 8, 12), label, fill=(255, 255, 0))
    prev.save(ROOT / "preview_fix113_sweep_icon.png")
    print("preview saved")


if __name__ == "__main__":
    main()
