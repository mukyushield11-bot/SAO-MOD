#!/usr/bin/env python3
"""fix350 preview: Untouchable! mini-game schematic + wiring asserts."""
import hashlib
import pathlib
from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / "preview_fix350_untouchable.png"


def read(rel):
    return (ROOT / rel).read_text(encoding="utf-8")


def main():
    gunman = read("src/main/java/com/example/saomod/entity/"
                  "UntouchableGunmanEntity.java")
    arena = read("src/main/java/com/example/saomod/ggo/"
                 "UntouchableArena.java")
    entities = read("src/main/java/com/example/saomod/ModEntities.java")
    client = read("src/main/java/com/example/saomod/client/"
                  "ClientSetup.java")
    placement = read("src/main/java/com/example/saomod/npc/"
                     "SaoNpcPlacement.java")
    assert "INITIAL_POOL = 2000" in gunman
    assert "ENTRY_FEE = 200" in gunman
    assert "LANE_LENGTH = 24" in gunman
    assert "drawPredictionLine" in gunman
    assert "SPEED_LINES" in gunman and "FINAL_LINE" in gunman
    assert "pool = INITIAL_POOL" in gunman
    assert "UntouchableArena.ensure" in placement
    assert "UNTOUCHABLE_GUNMAN" in entities
    assert "UntouchableGunmanRenderer::new" in client
    assert "WELCOME" in arena and "NEW CHALLENGER!" in arena
    tex = ROOT / ("src/main/resources/assets/saomod/textures/entity/"
                  "untouchable_gunman.png")
    assert tex.exists()
    skin = Image.open(tex)
    assert skin.size == (64, 64)

    img = Image.new("RGB", (1100, 620), (24, 28, 38))
    d = ImageDraw.Draw(img)
    try:
        title = ImageFont.truetype(
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 34)
        font = ImageFont.truetype(
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 19)
        small = ImageFont.truetype(
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 16)
    except OSError:
        title = font = small = ImageFont.load_default()
    d.text((30, 18), "fix350  Untouchable!  (SBC Glocken mini-game)",
           fill=(255, 210, 90), font=title)

    # Lane, top-down schematic.
    x0, y0, x1, y1 = 120, 150, 880, 330
    d.rectangle([x0, y0, x1, y1], fill=(150, 116, 78),
                outline=(90, 64, 40), width=4)
    for i in range(1, 24):
        x = x0 + (x1 - x0) * i // 24
        d.line([x, y0, x, y1], fill=(120, 90, 58), width=2)
    for blocks in (4, 8, 12, 16, 20):
        x = x0 + int((x1 - x0) * blocks / 24)
        d.line([x, y0 + 8, x, y1 - 8], fill=(190, 90, 255), width=5)
    x = x0 + int((x1 - x0) * 22 / 24)
    d.line([x, y0 + 8, x, y1 - 8], fill=(255, 60, 60), width=6)
    # Fences.
    for yy in (y0 - 12, y1 + 12):
        for i in range(28):
            x = x0 - 10 + i * 31
            d.rectangle([x, yy - 5, x + 8, yy + 5], fill=(110, 80, 50))
    # Entrance arch + sign.
    d.rectangle([x0 - 26, y0 - 30, x0 - 8, y1 + 30],
                outline=(80, 56, 34), width=8)
    d.rectangle([x0 - 70, y0 + 55, x0 + 6, y0 + 125],
                fill=(170, 132, 88), outline=(80, 56, 34), width=3)
    d.text((x0 - 64, y0 + 62), "Untouchable!", fill=(40, 28, 16),
           font=small)
    d.text((x0 - 64, y0 + 84), "WELCOME", fill=(40, 28, 16), font=small)
    d.text((x0 - 64, y0 + 104), "NEW CHALLENGER!", fill=(40, 28, 16),
           font=small)
    # Runner, prediction line, gunman platform + hut.
    rx, ry = x0 + 250, (y0 + y1) // 2 + 34
    gx, gy = x1 + 55, (y0 + y1) // 2
    d.rectangle([x1, y0 - 20, x1 + 110, y1 + 20], fill=(130, 100, 66),
                outline=(90, 64, 40), width=4)
    d.rectangle([x1 + 110, y0 - 30, x1 + 150, y1 + 30],
                fill=(150, 84, 70), outline=(90, 50, 40), width=3)
    d.line([gx, gy, rx, ry], fill=(255, 60, 60), width=3)
    for i in range(18):
        t = i / 17
        px, py = gx + (rx - gx) * t, gy + (ry - gy) * t
        d.ellipse([px - 4, py - 4, px + 4, py + 4], fill=(255, 90, 90))
    d.ellipse([rx - 14, ry - 14, rx + 14, ry + 14], fill=(70, 160, 255),
              outline=(255, 255, 255), width=3)
    d.text((rx - 34, ry + 22), "runner", fill=(200, 225, 255), font=small)
    # Gunman skin front (head + torso crops, nearest-neighbour).
    head = skin.crop((8, 8, 16, 16)).resize((56, 56), Image.NEAREST)
    torso = skin.crop((20, 20, 28, 32)).resize((56, 84), Image.NEAREST)
    img.paste(head, (gx - 28, gy - 92), head)
    img.paste(torso, (gx - 28, gy - 36), torso)
    d.text((gx - 40, gy + 58), "gunman", fill=(255, 220, 180), font=small)
    # Lanterns + barrels.
    for i, lx in enumerate(range(x0 + 90, x1 - 40, 150)):
        for ly in (y0 - 44, y1 + 44):
            d.line([lx, ly, lx, ly + (26 if ly < y0 else -26)],
                   fill=(110, 80, 50), width=4)
            d.ellipse([lx - 11, ly - 11, lx + 11, ly + 11],
                      fill=(255, 240, 200), outline=(180, 150, 90))
    for bx, by in ((x0 + 10, y1 + 52), (x1 - 20, y0 - 66)):
        d.rectangle([bx, by, bx + 34, by + 40], fill=(140, 102, 62),
                    outline=(90, 64, 40), width=3)

    lines = [
        "Lane auto-built near the Glocken merchants (existing worlds too)",
        "Sneak in the start zone: entry 200 credits, countdown, then GO",
        "Red prediction line telegraphs each shot - strafe / jump / sneak",
        "Each purple line stepped on makes him shoot faster",
        "Last (red) line: quick-draw barrage, NO prediction line",
        "Touch the gunman to clear. Prize pool starts at 2000 credits,",
        "entry fees pile into the pool, clear pays it all and resets",
        "Hit / out of lane / timeout = back to the entrance",
    ]
    for i, line in enumerate(lines):
        d.text((60, 420 + i * 30), line, fill=(225, 232, 242), font=font)
    img.save(OUT)
    print(OUT, hashlib.md5(OUT.read_bytes()).hexdigest())


if __name__ == "__main__":
    main()
