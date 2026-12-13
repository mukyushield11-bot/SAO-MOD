"""fix114: annihilate_ray / silvary_eternity icons regenerated from held art.

Repo check (blob SHA): annihilate_ray.png aa8b845 / silvary_eternity.png
1dd6f5e in the repo match local exactly, i.e. the fix109 ZIP *was*
uploaded, and annihilate_ray_held.png 2dca864 also matches. So this is
not a missing upload: like sweep_saber in fix113, the icons themselves
are still the old sheet artwork (annihilate = horizontal bow fragment,
silvary = chunky purple sword), unrelated to the full-view held art.
fix109 only removed the enclosed black background from those old icons.

Same icon method as fix91/fix113: crop held bbox, fit into 62x62,
centre on 64x64. The annihilate bow held art is vertical, so it is
rotated 45 degrees clockwise first (top tip to upper right) to fill
the slot diagonally like the sword icons instead of a thin vertical
strip. Silvary uses the sword-form held art, already diagonal.
"""
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src/main/resources/assets/saomod/textures/item"
ITEMS = [
    # (icon name, held name, rotate degrees CCW before fitting)
    ("annihilate_ray", "annihilate_ray_held", -45),
    ("silvary_eternity", "silvary_eternity_held", 0),
]


def make_icon(held, angle):
    cropped = held.crop(held.getchannel("A").getbbox())
    if angle:
        cropped = cropped.rotate(angle, expand=True,
                                 resample=Image.BICUBIC)
        cropped = cropped.crop(cropped.getchannel("A").getbbox())
    fitted = cropped.copy()
    fitted.thumbnail((62, 62), Image.LANCZOS)
    icon = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    icon.alpha_composite(fitted, ((64 - fitted.width) // 2,
                                  (64 - fitted.height) // 2))
    return icon


def main():
    rows = []
    for name, held_name, angle in ITEMS:
        old = Image.open(TEX / f"{name}.png").convert("RGBA")
        held = Image.open(TEX / f"{held_name}.png").convert("RGBA")
        icon = make_icon(held, angle)
        icon.save(TEX / f"{name}.png", optimize=True)
        print(name, "icon", icon.size,
              "bbox", icon.getchannel("A").getbbox())
        rows.append((name, old, icon, held))

    S = 320
    prev = Image.new("RGB", (S * 3, (S + 40) * len(rows)), (30, 30, 30))
    d = ImageDraw.Draw(prev)
    for r, (name, old, icon, held) in enumerate(rows):
        y = r * (S + 40)
        for i, label in enumerate([f"{name} old icon", "new icon", "held"]):
            d.text((i * S + 8, y + 12), label, fill=(255, 255, 0))
        for i, img in enumerate([old, icon]):
            big = img.resize((S, S), Image.NEAREST)
            prev.paste(big, (i * S, y + 40), big)
        h = held.copy()
        h.thumbnail((S, S), Image.LANCZOS)
        prev.paste(h, (S * 2 + (S - h.width) // 2,
                       y + 40 + (S - h.height) // 2), h)
    prev.save(ROOT / "preview_fix114_icons.png")
    print("preview saved")


if __name__ == "__main__":
    main()
